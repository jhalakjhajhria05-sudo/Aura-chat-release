package com.example.core

import android.net.Uri
import android.os.Build
import android.text.Html
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.net.InetAddress
import java.net.URLEncoder
import java.util.Locale
import java.util.concurrent.TimeUnit

data class WebSource(
    val title: String,
    val url: String,
    val snippet: String,
    val domain: String = extractDomain(url),
    val score: Double = 0.0,
    val origin: String = "web"
) {
    companion object {
        fun extractDomain(rawUrl: String): String = try {
            Uri.parse(rawUrl).host.orEmpty().removePrefix("www.")
        } catch (_: Exception) {
            rawUrl
        }
    }
}

data class PageExcerpt(
    val title: String,
    val url: String,
    val domain: String,
    val excerpt: String
)

data class DeepSearchResult(
    val sources: List<WebSource>,
    val pageExcerpts: List<PageExcerpt>,
    val expandedQueries: List<String>
)

/**
 * High-accuracy multi-source live web search & deep page reader (keyless).
 * Combines:
 *  - DuckDuckGo HTML organic search (dynamic pagination + query expansion)
 *  - Wikipedia REST/MediaWiki search API (encyclopedic / factual verification)
 *  - DuckDuckGo Instant Answer JSON fallback
 * Applies URL canonicalization, cross-source deduplication, relevance + authority reranking,
 * and safe SSRF-guarded top-page reading for grounded agent answers.
 */
object WebSearchClient {
    private const val USER_AGENT =
        "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"
    private const val WIKI_USER_AGENT = "AuraChatAndroid/1.0 (https://example.invalid; research-client)"
    private const val MAX_PAGE_BYTES = 1_500_000L

    private val client = AuraRuntimePool.httpClientBuilder()
        .connectTimeout(7, TimeUnit.SECONDS)
        .readTimeout(12, TimeUnit.SECONDS)
        .build()

    private val linkRegex = Regex(
        """<a[^>]*class="[^"]*result__a[^"]*"[^>]*href="([^"]+)"[^>]*>(.*?)</a>""",
        setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
    )
    private val snippetRegex = Regex(
        """class="[^"]*result__snippet[^"]*"[^>]*>(.*?)</(?:a|div|span)>""",
        setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
    )
    private val tagRegex = Regex("<[^>]+>")
    private val noiseBlockRegex = Regex(
        """<(script|style|noscript|svg|nav|footer|header|aside|form)[^>]*>.*?</\1>""",
        setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
    )
    private val titleTagRegex = Regex("""<title[^>]*>(.*?)</title>""", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))

    private val DEEP_QUERY_HINTS = setOf(
        "all", "list", "compare", "comparison", "research", "detailed", "comprehensive",
        "sources", "best", "top", "alternatives", "review", "latest", "news", "full",
        "sab", "sabhi", "puri", "detail", "explain", "difference", "vs", "report",
        "analysis", "guide", "tutorial", "ppt", "presentation", "pdf", "stats", "data"
    )

    private val STOP_WORDS = setOf(
        "the", "and", "for", "with", "that", "this", "from", "are", "was", "were", "have",
        "has", "had", "what", "when", "where", "which", "who", "how", "why", "into", "about",
        "your", "our", "can", "will", "not", "but", "all", "any", "more", "than",
        "kya", "hai", "hain", "aur", "mein", "me", "ke", "ki", "ka", "ko", "se", "par",
        "batao", "karo", "banao", "wala", "wali", "wale", "mujhe", "mera", "meri", "yeh",
        "woh", "ek", "bhi", "nahi", "please", "give", "make", "tell", "show", "find"
    )

    private val HINGLISH_STRIP = setOf(
        "mujhe", "batao", "bata", "karo", "kar", "kardo", "banao", "banado", "dekho",
        "search", "chahiye", "ke", "bare", "me", "mein", "pe", "par", "ka", "ki", "ko",
        "se", "hai", "kya", "iska", "uska", "please", "aur", "sab", "puri", "detail"
    )

    private val HIGH_AUTHORITY_DOMAINS = setOf(
        "wikipedia.org", "britannica.com", "arxiv.org", "nature.com", "science.org",
        "developer.android.com", "docs.oracle.com", "kotlinlang.org", "github.com",
        "stackoverflow.com", "mdn", "developer.mozilla.org", "w3.org", "ietf.org",
        "reuters.com", "apnews.com", "bbc.com", "bbc.co.uk", "thehindu.com",
        "indianexpress.com", "economictimes.indiatimes.com", "who.int", "cdc.gov",
        "nih.gov", "nasa.gov", "un.org", "worldbank.org", "imf.org", "rbi.org.in",
        "gov.in", "edu", "ac.in", "ieee.org", "acm.org", "scholar.google.com",
        "microsoft.com", "cloud.google.com", "firebase.google.com", "openai.com",
        "anthropic.com", "huggingface.co", "techcrunch.com", "theverge.com", "arstechnica.com"
    )

    private val LOW_SIGNAL_DOMAINS = setOf(
        "pinterest.com", "pinterest.in", "quora.com", "facebook.com", "instagram.com",
        "tiktok.com", "x.com", "twitter.com"
    )

    /**
     * Multi-query, multi-source ranked search with canonical deduplication.
     * Preserves backwards compatibility with all existing callers.
     */
    suspend fun search(
        query: String,
        maxResults: Int? = null
    ): List<WebSource> = withContext(Dispatchers.IO) {
        val trimmed = query.trim()
        if (trimmed.isBlank()) return@withContext emptyList()

        val expanded = expandQueries(trimmed)
        val lower = trimmed.lowercase(Locale.ROOT)
        val wantsDeep = isDeepQuery(lower)
        val pageTarget = when {
            maxResults != null && maxResults <= 8 -> 1
            wantsDeep -> 3
            else -> 2
        }

        val combined = coroutineScope {
            val ddgJobs = expanded.mapIndexed { idx, q ->
                async {
                    val pages = if (idx == 0) pageTarget else 1
                    searchDuckDuckGoHtml(q, pages, if (idx == 0) maxResults else 12)
                }
            }
            val wikiJob = async {
                if (expanded.firstOrNull().orEmpty().length >= 3) {
                    searchWikipedia(expanded.last(), limit = 5)
                } else emptyList()
            }
            val out = mutableListOf<WebSource>()
            ddgJobs.forEach { out.addAll(it.await()) }
            out.addAll(wikiJob.await())
            out
        }

        val ranked = deduplicateAndRank(trimmed, expanded.last(), combined)
        if (ranked.isNotEmpty()) {
            return@withContext if (maxResults != null) ranked.take(maxResults) else ranked
        }

        // Fallback: DuckDuckGo Instant Answer JSON
        val fallback = searchDuckDuckGoInstant(trimmed, maxResults)
        val rankedFallback = deduplicateAndRank(trimmed, expanded.last(), fallback)
        if (maxResults != null) rankedFallback.take(maxResults) else rankedFallback
    }

    /**
     * Full beast-mode research search:
     * Runs multi-source ranked search AND safely extracts clean article text from the top
     * authoritative results so the AI can cross-check claims instead of relying on tiny snippets.
     */
    suspend fun searchDeep(
        query: String,
        maxSources: Int = 18,
        readTopPages: Int = 2
    ): DeepSearchResult = withContext(Dispatchers.IO) {
        val trimmed = query.trim()
        if (trimmed.isBlank()) return@withContext DeepSearchResult(emptyList(), emptyList(), emptyList())

        val expanded = expandQueries(trimmed)
        val sources = search(trimmed, maxResults = maxSources)
        val pageCandidates = sources
            .filter { src ->
                val d = src.domain.lowercase(Locale.ROOT)
                src.url.startsWith("https://") &&
                    !d.endsWith(".pdf") &&
                    !src.url.lowercase(Locale.ROOT).endsWith(".pdf") &&
                    LOW_SIGNAL_DOMAINS.none { d.contains(it) } &&
                    !d.contains("youtube.com") &&
                    !d.contains("youtu.be")
            }
            .distinctBy { it.domain.lowercase(Locale.ROOT) }
            .take(readTopPages.coerceIn(0, 3))

        val excerpts = coroutineScope {
            pageCandidates.map { src ->
                async {
                    val text = fetchPageText(src.url, maxChars = 1600)
                    if (text.length >= 160) {
                        PageExcerpt(
                            title = src.title,
                            url = src.url,
                            domain = src.domain,
                            excerpt = text
                        )
                    } else null
                }
            }.mapNotNull { it.await() }
        }

        DeepSearchResult(
            sources = sources,
            pageExcerpts = excerpts,
            expandedQueries = expanded
        )
    }

    /**
     * Safely downloads and extracts readable body text from an HTTP/HTTPS webpage.
     * Blocks localhost/private IP SSRF targets and strips script/style/nav chrome.
     */
    suspend fun fetchPageText(rawUrl: String, maxChars: Int = 2400): String = withContext(Dispatchers.IO) {
        val url = rawUrl.trim()
        if (!isSafePublicUrl(url)) return@withContext ""
        runCatching {
            val req = Request.Builder()
                .url(url)
                .header("User-Agent", USER_AGENT)
                .header("Accept", "text/html,application/xhtml+xml,text/plain;q=0.9")
                .header("Accept-Language", "en-US,en;q=0.9,hi;q=0.8")
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use ""
                val contentType = resp.header("Content-Type").orEmpty().lowercase(Locale.ROOT)
                if (contentType.isNotBlank() &&
                    !contentType.contains("text/") &&
                    !contentType.contains("xml") &&
                    !contentType.contains("json")
                ) {
                    return@use ""
                }
                val contentLength = resp.body?.contentLength() ?: -1L
                if (contentLength > MAX_PAGE_BYTES) return@use ""
                val rawBody = resp.body?.source()?.let { src ->
                    val limited = src.buffer
                    src.request(MAX_PAGE_BYTES)
                    val len = limited.size.coerceAtMost(MAX_PAGE_BYTES)
                    limited.readUtf8(len)
                }.orEmpty()
                if (rawBody.isBlank()) return@use ""
                if (contentType.contains("text/plain") || contentType.contains("application/json")) {
                    return@use rawBody.replace(Regex("\\s+"), " ").trim().take(maxChars)
                }
                extractReadableHtml(rawBody, maxChars)
            }
        }.getOrDefault("")
    }

    private fun extractReadableHtml(html: String, maxChars: Int): String {
        val title = titleTagRegex.find(html)?.groupValues?.getOrNull(1)?.let(::cleanText).orEmpty()
        var body = noiseBlockRegex.replace(html, " ")
        body = body.replace(Regex("""</(p|div|li|h[1-6]|tr|br|article|section)>""", RegexOption.IGNORE_CASE), "\n")
        body = tagRegex.replace(body, " ")
        val decoded = decodeHtml(body)
        val lines = decoded.lines()
            .map { it.replace(Regex("\\s+"), " ").trim() }
            .filter { line ->
                line.length >= 28 &&
                    !line.startsWith("©") &&
                    !line.lowercase(Locale.ROOT).contains("cookie policy") &&
                    !line.lowercase(Locale.ROOT).contains("accept all cookies")
            }
        val merged = buildString {
            if (title.isNotBlank()) appendLine(title)
            var count = 0
            for (line in lines) {
                if (length + line.length + 1 > maxChars) {
                    val rem = maxChars - length - 1
                    if (rem > 60) append(line.take(rem))
                    break
                }
                appendLine(line)
                count++
                if (count >= 40) break
            }
        }.trim()
        return merged.take(maxChars)
    }

    private fun isSafePublicUrl(rawUrl: String): Boolean = runCatching {
        val uri = Uri.parse(rawUrl)
        val scheme = uri.scheme?.lowercase(Locale.ROOT).orEmpty()
        if (scheme != "https" && scheme != "http") return false
        val host = uri.host?.lowercase(Locale.ROOT).orEmpty()
        if (host.isBlank() || host == "localhost" || host.endsWith(".local") || host.endsWith(".internal")) return false
        val addr = InetAddress.getByName(host)
        !(addr.isLoopbackAddress || addr.isLinkLocalAddress || addr.isSiteLocalAddress || addr.isAnyLocalAddress)
    }.getOrDefault(false)

    private fun isDeepQuery(lower: String): Boolean =
        DEEP_QUERY_HINTS.any { hint ->
            Regex("""\b${Regex.escape(hint)}\b""").containsMatchIn(lower)
        } || lower.split(Regex("\\s+")).size >= 6

    private fun expandQueries(raw: String): List<String> {
        val clean = raw.replace(Regex("\\s+"), " ").trim()
        val lower = clean.lowercase(Locale.ROOT)
        val keywordsOnly = lower.split(Regex("""[^\p{L}\p{N}\-+.#]+"""))
            .filter { it.length >= 2 && it !in HINGLISH_STRIP }
            .distinct()
            .joinToString(" ")
            .trim()
        val out = mutableListOf(clean)
        if (keywordsOnly.isNotBlank() && keywordsOnly != lower && keywordsOnly.length >= 4) {
            out += keywordsOnly
        }
        return out.distinct().take(2)
    }

    private fun searchDuckDuckGoHtml(
        query: String,
        pageTarget: Int,
        maxResults: Int?
    ): List<WebSource> {
        val encoded = URLEncoder.encode(query, "UTF-8")
        val collected = mutableListOf<WebSource>()
        val seenUrls = mutableSetOf<String>()

        for (page in 0 until pageTarget) {
            val offset = page * 30
            val url = if (page == 0) {
                "https://html.duckduckgo.com/html/?q=$encoded"
            } else {
                "https://html.duckduckgo.com/html/?q=$encoded&s=$offset&dc=${offset + 1}"
            }
            val pageResults = runCatching {
                val req = Request.Builder()
                    .url(url)
                    .header("User-Agent", USER_AGENT)
                    .header("Accept-Language", "en-US,en;q=0.9,hi;q=0.8")
                    .build()
                client.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) return@use emptyList()
                    parseHtml(resp.body?.string().orEmpty(), seenUrls, maxResults?.minus(collected.size))
                }
            }.getOrDefault(emptyList())

            if (pageResults.isEmpty()) break
            collected.addAll(pageResults)
            if (maxResults != null && collected.size >= maxResults) break
            if (page == 0 && pageTarget <= 2 && collected.size >= 15) break
        }
        return collected
    }

    private fun searchWikipedia(query: String, limit: Int = 5): List<WebSource> = runCatching {
        val clean = query.take(120)
        val encoded = URLEncoder.encode(clean, "UTF-8")
        val url = "https://en.wikipedia.org/w/api.php?action=query&list=search&srsearch=$encoded" +
            "&srlimit=$limit&utf8=1&format=json"
        val req = Request.Builder()
            .url(url)
            .header("User-Agent", WIKI_USER_AGENT)
            .build()
        client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return@use emptyList()
            val arr = JSONObject(resp.body?.string().orEmpty())
                .optJSONObject("query")
                ?.optJSONArray("search")
                ?: return@use emptyList()
            val out = mutableListOf<WebSource>()
            for (i in 0 until arr.length()) {
                val item = arr.optJSONObject(i) ?: continue
                val title = item.optString("title").trim()
                val snippet = cleanText(item.optString("snippet"))
                if (title.isBlank()) continue
                val wikiUrl = "https://en.wikipedia.org/wiki/" + URLEncoder.encode(title.replace(' ', '_'), "UTF-8")
                out += WebSource(
                    title = "$title — Wikipedia",
                    url = wikiUrl,
                    snippet = snippet,
                    domain = "en.wikipedia.org",
                    origin = "wikipedia"
                )
            }
            out
        }
    }.getOrDefault(emptyList())

    private fun searchDuckDuckGoInstant(query: String, maxResults: Int?): List<WebSource> = runCatching {
        val encoded = URLEncoder.encode(query, "UTF-8")
        val seenUrls = mutableSetOf<String>()
        val req = Request.Builder()
            .url("https://api.duckduckgo.com/?q=$encoded&format=json&no_html=1&skip_disambig=1")
            .header("User-Agent", USER_AGENT)
            .build()
        client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return@use emptyList()
            val obj = JSONObject(resp.body?.string().orEmpty())
            val out = mutableListOf<WebSource>()
            val abstract = obj.optString("AbstractText").trim()
            val abstractUrl = obj.optString("AbstractURL").trim()
            if (abstract.isNotBlank() && abstractUrl.isNotBlank()) {
                seenUrls += abstractUrl
                out.add(
                    WebSource(
                        title = decodeHtml(obj.optString("Heading").ifBlank { query }),
                        url = abstractUrl,
                        snippet = decodeHtml(abstract),
                        origin = "instant"
                    )
                )
            }
            obj.optJSONArray("RelatedTopics")?.let { topics ->
                collectTopicsRecursive(topics, out, seenUrls, maxResults)
            }
            out
        }
    }.getOrDefault(emptyList())

    private fun deduplicateAndRank(
        rawQuery: String,
        cleanedQuery: String,
        candidates: List<WebSource>
    ): List<WebSource> {
        if (candidates.isEmpty()) return emptyList()
        val phraseLower = cleanedQuery.lowercase(Locale.ROOT).trim()
        val tokens = tokenize(rawQuery + " " + cleanedQuery)

        // Canonical URL dedup preserving richest snippet
        val byCanonical = linkedMapOf<String, WebSource>()
        for (src in candidates) {
            val key = canonicalUrl(src.url)
            val existing = byCanonical[key]
            if (existing == null || src.snippet.length > existing.snippet.length) {
                byCanonical[key] = src
            }
        }

        val scored = byCanonical.values.mapIndexed { idx, src ->
            val titleL = src.title.lowercase(Locale.ROOT)
            val snipL = src.snippet.lowercase(Locale.ROOT)
            val domL = src.domain.lowercase(Locale.ROOT)

            var score = 10.0 / (idx + 6.0) // RRF-style base rank prior
            var titleHits = 0
            var snipHits = 0
            for (tok in tokens) {
                if (titleL.contains(tok)) titleHits++
                if (snipL.contains(tok)) snipHits++
                if (domL.contains(tok)) score += 0.35
            }
            if (tokens.isNotEmpty()) {
                score += (titleHits.toDouble() / tokens.size) * 3.8
                score += (snipHits.toDouble() / tokens.size) * 2.1
            }
            if (phraseLower.length >= 5) {
                if (titleL.contains(phraseLower)) score += 2.0
                if (snipL.contains(phraseLower)) score += 1.2
            }
            if (HIGH_AUTHORITY_DOMAINS.any { domL == it || domL.endsWith(".$it") }) {
                score += 1.4
            }
            if (LOW_SIGNAL_DOMAINS.any { domL.contains(it) }) {
                score -= 1.8
            }
            if (src.snippet.length >= 90) score += 0.4
            if (src.origin == "wikipedia" && titleHits > 0) score += 0.9
            src.copy(score = score)
        }

        // Rank by score while mildly promoting domain diversity in the top 10
        val sorted = scored.sortedByDescending { it.score }
        val domainCount = mutableMapOf<String, Int>()
        val diversified = mutableListOf<WebSource>()
        val deferred = mutableListOf<WebSource>()
        for (src in sorted) {
            val d = src.domain.lowercase(Locale.ROOT)
            val count = domainCount.getOrDefault(d, 0)
            if (count < 2 || diversified.size >= 12) {
                diversified += src
                domainCount[d] = count + 1
            } else {
                deferred += src
            }
        }
        return diversified + deferred
    }

    private fun tokenize(text: String): List<String> = text
        .lowercase(Locale.ROOT)
        .split(Regex("""[^\p{L}\p{N}]+"""))
        .filter { it.length >= 2 && it !in STOP_WORDS }
        .distinct()
        .take(12)

    private fun canonicalUrl(rawUrl: String): String = runCatching {
        val uri = Uri.parse(rawUrl)
        val host = uri.host.orEmpty().lowercase(Locale.ROOT).removePrefix("www.")
        val path = uri.path.orEmpty().trimEnd('/')
        val keepParams = uri.queryParameterNames
            .filterNot { name ->
                val n = name.lowercase(Locale.ROOT)
                n.startsWith("utm_") || n in setOf("fbclid", "gclid", "ref", "source", "mc_cid", "mc_eid")
            }
            .sorted()
            .mapNotNull { name -> uri.getQueryParameter(name)?.let { "$name=$it" } }
            .joinToString("&")
        if (keepParams.isBlank()) "$host$path" else "$host$path?$keepParams"
    }.getOrElse { rawUrl.lowercase(Locale.ROOT).substringBefore('#').trimEnd('/') }

    private fun collectTopicsRecursive(
        topics: JSONArray,
        out: MutableList<WebSource>,
        seenUrls: MutableSet<String>,
        maxResults: Int?
    ) {
        for (i in 0 until topics.length()) {
            if (maxResults != null && out.size >= maxResults) return
            val item = topics.optJSONObject(i) ?: continue
            val nested = item.optJSONArray("Topics")
            if (nested != null) {
                collectTopicsRecursive(nested, out, seenUrls, maxResults)
                continue
            }
            val firstUrl = item.optString("FirstURL").trim()
            val text = decodeHtml(item.optString("Text").trim())
            if (firstUrl.isNotBlank() && text.isNotBlank() && seenUrls.add(firstUrl)) {
                out.add(
                    WebSource(
                        title = text.substringBefore(" - ").take(96),
                        url = firstUrl,
                        snippet = text,
                        origin = "instant"
                    )
                )
            }
        }
    }

    private fun parseHtml(
        html: String,
        seen: MutableSet<String>,
        remainingLimit: Int?
    ): List<WebSource> {
        val links = linkRegex.findAll(html).toList()
        val snippets = snippetRegex.findAll(html).toList()
        val results = mutableListOf<WebSource>()

        for (i in links.indices) {
            if (remainingLimit != null && results.size >= remainingLimit) break
            val rawHref = decodeHtml(links[i].groupValues[1])
            val resolvedUrl = unwrapDuckDuckGoUrl(rawHref)
            if (resolvedUrl.isBlank() || resolvedUrl.contains("duckduckgo.com/y.js") || !seen.add(canonicalUrl(resolvedUrl))) {
                continue
            }
            val title = cleanText(links[i].groupValues[2])
            val snippet = snippets.getOrNull(i)?.groupValues?.get(1)?.let(::cleanText).orEmpty()
            if (title.isNotBlank()) {
                results.add(WebSource(title = title, url = resolvedUrl, snippet = snippet, origin = "ddg"))
            }
        }
        return results
    }

    private fun unwrapDuckDuckGoUrl(raw: String): String {
        val normalized = if (raw.startsWith("//")) "https:$raw" else raw
        return try {
            val uri = Uri.parse(normalized)
            if (uri.host?.contains("duckduckgo.com") == true && uri.path?.startsWith("/l/") == true) {
                uri.getQueryParameter("uddg") ?: normalized
            } else {
                normalized
            }
        } catch (_: Exception) {
            normalized
        }
    }

    private fun cleanText(raw: String): String =
        decodeHtml(tagRegex.replace(raw, "")).replace(Regex("\\s+"), " ").trim()

    private fun decodeHtml(input: String): String {
        if (!input.contains('&')) return input
        return runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                Html.fromHtml(input, Html.FROM_HTML_MODE_LEGACY).toString()
            } else {
                @Suppress("DEPRECATION")
                Html.fromHtml(input).toString()
            }
        }.getOrElse {
            input
                .replace("&amp;", "&")
                .replace("&quot;", "\"")
                .replace("&#x27;", "'")
                .replace("&#39;", "'")
                .replace("&lt;", "<")
                .replace("&gt;", ">")
                .replace("&nbsp;", " ")
        }
    }
}
