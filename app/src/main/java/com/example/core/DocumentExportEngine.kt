package com.example.core

import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import androidx.core.content.FileProvider
import androidx.core.content.res.ResourcesCompat
import com.example.R
import java.io.File
import java.io.FileOutputStream
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

data class ExportedDocument(
    val relativePath: String,
    val file: File,
    val format: String,
    val sizeBytes: Long,
    val mimeType: String,
    val embeddedImageCount: Int = 0,
    val pageCount: Int = 0
)

/**
 * Pure-Kotlin real binary document generator (PDF, PPTX, DOCX, CSV, MD, TXT).
 * Features:
 *  - Default minimum 10 pages/slides for PDF & PPTX (unless user specifies a custom count)
 *  - Direct IN-MEMORY web image embedding (zero downloaded image files saved to workspace!)
 *  - Real bundled custom font pairing for PDF (res/font TTF fonts) + curated OOXML font schemes for PPTX
 *  - 5 curated themes (obsidian, midnight, emerald, terracotta, royal)
 *  - Native cover/closing pages, KPI cards, bar charts, tables, alternating image+text splits & showcase layouts
 */
object DocumentExportEngine {

    const val DEFAULT_MIN_PAGES = 10

    val CODE_EXTENSIONS: Set<String> = setOf(
        "py", "kt", "kts", "java", "js", "mjs", "cjs", "ts", "tsx", "jsx",
        "html", "htm", "css", "scss", "sql", "json", "xml", "yaml", "yml",
        "toml", "sh", "bash", "c", "h", "cpp", "hpp", "cc", "cs", "go",
        "rs", "php", "rb", "swift", "dart", "r", "gradle", "properties", "ini"
    )

    fun isCodeFormat(rawFormat: String): Boolean =
        rawFormat.lowercase(Locale.ROOT).trim().removePrefix(".") in CODE_EXTENSIONS

    /**
     * Strips accidental outer markdown fences (```python ... ```) so saved code files
     * contain strictly runnable raw source code.
     */
    fun stripCodeFences(raw: String): String {
        val trimmed = raw.trim()
        if (!trimmed.startsWith("```")) return raw
        val firstNewline = trimmed.indexOf('\n')
        if (firstNewline < 0) return raw
        val body = trimmed.substring(firstNewline + 1)
        val closing = body.lastIndexOf("```")
        return if (closing >= 0 && body.substring(closing + 3).isBlank()) {
            body.substring(0, closing).trimEnd()
        } else {
            raw
        }
    }

    private data class DeckTheme(
        val id: String,
        val coverBg: String,
        val slideBg: String,
        val cardBg: String,
        val cardBorder: String,
        val primary: String,
        val accent: String,
        val coverTitle: String,
        val coverSub: String,
        val slideTitle: String,
        val body: String,
        val muted: String,
        val pdfHeadingFontRes: Int,
        val pdfBodyFontRes: Int,
        val pdfMonoFontRes: Int = R.font.jetbrains_mono,
        val pptxHeadingFont: String,
        val pptxBodyFont: String
    )

    private val DECK_THEMES = mapOf(
        "obsidian" to DeckTheme(
            id = "obsidian",
            coverBg = "0D111C", slideBg = "F7F8FC", cardBg = "FFFFFF", cardBorder = "E2E6F0",
            primary = "4F46E5", accent = "0EA5E9",
            coverTitle = "FFFFFF", coverSub = "CBD5E1",
            slideTitle = "0F172A", body = "334155", muted = "64748B",
            pdfHeadingFontRes = R.font.space_grotesk,
            pdfBodyFontRes = R.font.plus_jakarta_sans,
            pptxHeadingFont = "Space Grotesk",
            pptxBodyFont = "Plus Jakarta Sans"
        ),
        "midnight" to DeckTheme(
            id = "midnight",
            coverBg = "080B16", slideBg = "0F1526", cardBg = "18213A", cardBorder = "2B3A61",
            primary = "8B5CF6", accent = "38BDF8",
            coverTitle = "F8FAFC", coverSub = "CBD5E1",
            slideTitle = "F1F5F9", body = "CBD5E1", muted = "94A3B8",
            pdfHeadingFontRes = R.font.sora,
            pdfBodyFontRes = R.font.inter,
            pptxHeadingFont = "Sora",
            pptxBodyFont = "Inter"
        ),
        "emerald" to DeckTheme(
            id = "emerald",
            coverBg = "064E3B", slideBg = "F3FBF7", cardBg = "FFFFFF", cardBorder = "CBE9DC",
            primary = "059669", accent = "F59E0B",
            coverTitle = "FFFFFF", coverSub = "D1FAE5",
            slideTitle = "064E3B", body = "1F2937", muted = "4B5563",
            pdfHeadingFontRes = R.font.outfit,
            pdfBodyFontRes = R.font.plus_jakarta_sans,
            pptxHeadingFont = "Outfit",
            pptxBodyFont = "Plus Jakarta Sans"
        ),
        "terracotta" to DeckTheme(
            id = "terracotta",
            coverBg = "1C1917", slideBg = "FFFBF5", cardBg = "FFFFFF", cardBorder = "EDE0D4",
            primary = "EA580C", accent = "0D9488",
            coverTitle = "FFFFFF", coverSub = "FED7AA",
            slideTitle = "1C1917", body = "44403C", muted = "78716C",
            pdfHeadingFontRes = R.font.newsreader,
            pdfBodyFontRes = R.font.plus_jakarta_sans,
            pptxHeadingFont = "Georgia",
            pptxBodyFont = "Calibri"
        ),
        "royal" to DeckTheme(
            id = "royal",
            coverBg = "0F172A", slideBg = "F8FAFC", cardBg = "FFFFFF", cardBorder = "DCE5F2",
            primary = "2563EB", accent = "14B8A6",
            coverTitle = "FFFFFF", coverSub = "BFDBFE",
            slideTitle = "0F172A", body = "334155", muted = "64748B",
            pdfHeadingFontRes = R.font.outfit,
            pdfBodyFontRes = R.font.inter,
            pptxHeadingFont = "Segoe UI",
            pptxBodyFont = "Inter"
        )
    )

    /**
     * Parses an explicit requested page/slide count from user text (English/Hinglish),
     * e.g. "5 slides", "3 page pdf", "12-slide deck", "7 pages". Returns null if not specified.
     */
    fun detectRequestedPageCount(text: String): Int? {
        val m = Regex(
            """\b(\d{1,2})\s*[- ]?\s*(?:pages?|pgs?|slides?|slid|panno|panna|page\s+ka|slide\s+ka)\b""",
            RegexOption.IGNORE_CASE
        ).find(text) ?: return null
        return m.groupValues[1].toIntOrNull()?.coerceIn(1, 50)
    }

    private fun pickTheme(requested: String?, title: String, content: String): DeckTheme {
        requested?.trim()?.lowercase(Locale.ROOT)?.let { r ->
            DECK_THEMES[r]?.let { return it }
            if (r.contains("dark") || r.contains("gojo") || r.contains("space") || r.contains("ai") || r.contains("cyber")) {
                return DECK_THEMES.getValue("midnight")
            }
            if (r.contains("nature") || r.contains("bio") || r.contains("green") || r.contains("eco") || r.contains("health")) {
                return DECK_THEMES.getValue("emerald")
            }
            if (r.contains("warm") || r.contains("history") || r.contains("brand") || r.contains("food") || r.contains("art")) {
                return DECK_THEMES.getValue("terracotta")
            }
            if (r.contains("corp") || r.contains("biz") || r.contains("finance") || r.contains("blue")) {
                return DECK_THEMES.getValue("royal")
            }
        }
        val combined = "$title ${content.take(500)}".lowercase(Locale.ROOT)
        return when {
            listOf("space", "ai ", "quantum", "gojo", "cyber", "tech", "neural", "future").any { combined.contains(it) } -> DECK_THEMES.getValue("midnight")
            listOf("nature", "climate", "eco", "biology", "green", "plant", "health", "forest").any { combined.contains(it) } -> DECK_THEMES.getValue("emerald")
            listOf("history", "culture", "food", "india", "art", "design", "startup", "pitch", "editorial").any { combined.contains(it) } -> DECK_THEMES.getValue("terracotta")
            listOf("finance", "business", "market", "corporate", "report", "sales").any { combined.contains(it) } -> DECK_THEMES.getValue("royal")
            else -> DECK_THEMES.getValue("obsidian")
        }
    }

    private fun loadBundledFont(context: Context?, resId: Int, style: Int): Typeface {
        val base = context?.let {
            runCatching { ResourcesCompat.getFont(it, resId) }.getOrNull()
        }
        return if (base != null) {
            Typeface.create(base, style)
        } else {
            Typeface.create(Typeface.SANS_SERIF, style)
        }
    }

    fun createDocument(
        workspace: LocalWorkspaceManager,
        rawFileName: String,
        rawFormat: String,
        title: String,
        content: String,
        attachedImages: List<DeckImageAsset> = emptyList(),
        context: Context? = null,
        minPages: Int = DEFAULT_MIN_PAGES
    ): Result<ExportedDocument> = runCatching {
        val format = normalizeFormat(rawFormat)
        val safeBase = rawFileName
            .substringAfterLast('/')
            .substringBeforeLast('.')
            .replace(Regex("""[^a-zA-Z0-9._\- ]"""), "_")
            .replace(Regex("_+"), "_")
            .trim('_', ' ')
            .ifBlank { title.replace(Regex("""[^a-zA-Z0-9_\-]"""), "_").replace(Regex("_+"), "_").trim('_').take(36).ifBlank { "aura_doc" } }

        val exportDir = File(workspace.workspaceDir, "exports").apply { mkdirs() }
        val fileName = "$safeBase.$format"
        val outFile = File(exportDir, fileName)
        val relPath = "exports/$fileName"

        val cleanTitle = title.ifBlank { safeBase.replace('_', ' ') }
        val targetMin = minPages.coerceIn(1, 30)
        var embeddedCount = 0
        var pageCount = 0
        val mime = when (format) {
            "pdf" -> {
                val stats = writePdf(outFile, workspace, cleanTitle, content, attachedImages, context, targetMin)
                embeddedCount = stats.first
                pageCount = stats.second
                "application/pdf"
            }
            "pptx" -> {
                val stats = writePptx(outFile, workspace, cleanTitle, content, attachedImages, targetMin)
                embeddedCount = stats.first
                pageCount = stats.second
                "application/vnd.openxmlformats-officedocument.presentationml.presentation"
            }
            "docx" -> {
                writeDocx(outFile, cleanTitle, content)
                "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
            }
            "csv" -> {
                writeCsv(outFile, content)
                "text/csv"
            }
            "md" -> {
                outFile.writeText(content, Charsets.UTF_8)
                "text/markdown"
            }
            "txt" -> {
                outFile.writeText(content, Charsets.UTF_8)
                "text/plain"
            }
            else -> {
                val cleanCode = if (isCodeFormat(format)) stripCodeFences(content) else content
                outFile.writeText(cleanCode, Charsets.UTF_8)
                mimeForCodeFormat(format)
            }
        }

        ExportedDocument(
            relativePath = relPath,
            file = outFile,
            format = format,
            sizeBytes = outFile.length(),
            mimeType = mime,
            embeddedImageCount = embeddedCount,
            pageCount = pageCount
        )
    }

    /**
     * Async-aware wrapper used by IsolatedExecutor & Quick Export:
     *  1) Resolves user-attached images & local workspace images
     *  2) Streams topic-related web photos DIRECTLY INTO MEMORY for IMAGE_QUERY: tags AND
     *     auto-fills up to 5 relevant visual assets when creating PDF/PPTX (zero files saved to disk!)
     *  3) Applies bundled fonts & enforces minimum page/slide target (default 10 unless specified)
     */
    suspend fun createDocumentWithMedia(
        workspace: LocalWorkspaceManager,
        egressAudit: EgressAuditEngine?,
        rawFileName: String,
        rawFormat: String,
        title: String,
        content: String,
        userImagePaths: List<String> = emptyList(),
        context: Context? = null,
        minPages: Int = DEFAULT_MIN_PAGES
    ): Result<ExportedDocument> {
        val format = normalizeFormat(rawFormat)
        val resolvedImages = userImagePaths.mapNotNull { path ->
            DeckMediaManager.loadWorkspaceImage(workspace, path, caption = "Attached photo")
        }.toMutableList()

        val isPresentation = format == "pptx"
        val hasExplicitImageTag = Regex("""(?im)^(?:IMAGE_QUERY|IMG_QUERY|IMAGE|PHOTO_QUERY)\s*:""").containsMatchIn(content) ||
            Regex("""!\[[^\]]*\]\([^)]+\)""").containsMatchIn(content)
        val shouldResolveMedia = isPresentation || hasExplicitImageTag
        val updatedContent = if (shouldResolveMedia) {
            resolveImageQueriesInMemory(
                workspace = workspace,
                egressAudit = egressAudit,
                content = content,
                resolvedAssets = resolvedImages,
                deckTitle = title,
                desiredWebImages = if (!isPresentation) 0 else if (resolvedImages.isEmpty()) 5 else 3
            )
        } else content

        return createDocument(
            workspace = workspace,
            rawFileName = rawFileName,
            rawFormat = rawFormat,
            title = title,
            content = updatedContent,
            attachedImages = resolvedImages,
            context = context,
            minPages = minPages
        )
    }

    private fun normalizeFormat(rawFormat: String): String =
        rawFormat.lowercase(Locale.ROOT).trim().removePrefix(".").let {
            when (it) {
                "ppt", "powerpoint", "slides" -> "pptx"
                "doc", "word" -> "docx"
                "excel", "sheet", "spreadsheet" -> "csv"
                "python" -> "py"
                "kotlin" -> "kt"
                "javascript" -> "js"
                "typescript" -> "ts"
                "shell" -> "sh"
                "markdown" -> "md"
                "text", "plain" -> "txt"
                "pdf", "pptx", "docx", "csv", "md", "txt" -> it
                in CODE_EXTENSIONS -> it
                else -> "txt"
            }
        }

    private fun mimeForCodeFormat(format: String): String = when (format.lowercase(Locale.ROOT)) {
        "html", "htm" -> "text/html"
        "css", "scss" -> "text/css"
        "json" -> "application/json"
        "xml" -> "application/xml"
        "js", "mjs", "cjs" -> "text/javascript"
        "py" -> "text/x-python"
        "java" -> "text/x-java-source"
        "kt", "kts" -> "text/x-kotlin"
        "sql" -> "application/sql"
        "sh", "bash" -> "text/x-shellscript"
        "yaml", "yml" -> "application/x-yaml"
        else -> "text/plain"
    }

    /**
     * Streams topic-related web photos straight into memory (`mem://...`) without saving image files to workspace.
     */
    private suspend fun resolveImageQueriesInMemory(
        workspace: LocalWorkspaceManager,
        egressAudit: EgressAuditEngine?,
        content: String,
        resolvedAssets: MutableList<DeckImageAsset>,
        deckTitle: String,
        desiredWebImages: Int
    ): String {
        val queryRegex = Regex("""(?im)^(?:IMAGE_QUERY|IMG_QUERY|IMAGE|PHOTO_QUERY)\s*:\s*(.+)$""")
        val seenUrls = mutableSetOf<String>()
        val matches = queryRegex.findAll(content).toList()

        val out = StringBuilder()
        var cursor = 0
        var fetchedCount = 0

        for (match in matches) {
            out.append(content.substring(cursor, match.range.first))
            val query = match.groupValues[1].trim()
            val asset = if (query.startsWith("http")) {
                null
            } else {
                DeckMediaManager.loadWorkspaceImage(workspace, query)
                    ?: DeckMediaManager.fetchWebImageInMemory(egressAudit, query, seenUrls)
                        ?.also { fetchedCount++ }
            }
            if (asset != null) {
                out.append("![$query](${asset.relativePath})")
                resolvedAssets += asset
            }
            cursor = match.range.last + 1
        }
        out.append(content.substring(cursor))

        // Top up with topic-relevant in-memory web images derived from title + section headings
        if (egressAudit?.isAirGapActive() != true && resolvedAssets.size < desiredWebImages) {
            val headingQueries = content.lines()
                .map { it.trim() }
                .filter { it.startsWith("#") }
                .map { it.dropWhile { ch -> ch == '#' }.trim().replace("**", "").replace(Regex("""^\d+[\.\)]\s*"""), "") }
                .filter { q ->
                    q.length in 4..50 &&
                        listOf("thank", "conclusion", "summary", "agenda", "index", "contents", "reference", "overview", "appendix", "key takeaway").none {
                            q.lowercase(Locale.ROOT).contains(it)
                        }
                }
            val cleanDeckTopic = deckTitle.replace(Regex("""[^a-zA-Z0-9\s\-&]"""), " ").trim()
            val candidates = (
                listOf(cleanDeckTopic) +
                    headingQueries.map { "$cleanDeckTopic $it".take(60) } +
                    headingQueries
                )
                .map { it.trim() }
                .filter { it.length >= 4 }
                .distinct()

            for (q in candidates) {
                if (resolvedAssets.size >= desiredWebImages || fetchedCount >= 5) break
                val img = DeckMediaManager.fetchWebImageInMemory(egressAudit, q, seenUrls)
                if (img != null) {
                    resolvedAssets += img
                    fetchedCount++
                }
            }
        }
        return out.toString()
    }

    fun openExportedFile(context: Context, doc: ExportedDocument): Boolean = openFilePath(
        context = context,
        file = doc.file,
        mimeType = doc.mimeType
    )

    fun openFilePath(context: Context, file: File, mimeType: String? = null): Boolean = runCatching {
        if (!file.exists()) return@runCatching false
        val resolvedMime = mimeType ?: mimeForFile(file)
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, resolvedMime)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(Intent.createChooser(intent, "Open ${file.name}").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        true
    }.getOrDefault(false)

    fun shareFilePath(context: Context, file: File, mimeType: String? = null): Boolean = runCatching {
        if (!file.exists()) return@runCatching false
        val resolvedMime = mimeType ?: mimeForFile(file)
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = resolvedMime
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, file.name)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(Intent.createChooser(intent, "Share ${file.name}").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        true
    }.getOrDefault(false)

    fun mimeForFile(file: File): String = when (file.extension.lowercase(Locale.ROOT)) {
        "pdf" -> "application/pdf"
        "pptx", "ppt" -> "application/vnd.openxmlformats-officedocument.presentationml.presentation"
        "docx", "doc" -> "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
        "csv" -> "text/csv"
        "md" -> "text/markdown"
        "jpg", "jpeg" -> "image/jpeg"
        "png" -> "image/png"
        else -> "text/plain"
    }

    // -----------------------------------------------------------------------
    // SHARED DECK / DOCUMENT PARSER (used by BOTH PPTX & PDF!)
    // -----------------------------------------------------------------------
    private data class SlideSpec(
        val title: String,
        val subtitle: String = "",
        val bullets: List<String> = emptyList(),
        val kpis: List<Pair<String, String>> = emptyList(),
        val chartBars: List<Pair<String, Float>> = emptyList(),
        val tableHeaders: List<String> = emptyList(),
        val tableRows: List<List<String>> = emptyList(),
        val image: DeckImageAsset? = null,
        val imageCaption: String = ""
    )

    private data class ParsedDeck(
        val theme: DeckTheme,
        val slides: List<SlideSpec>,
        val subtitle: String
    )

    private val CHAT_FILLER_REGEX = Regex(
        """^(?:sure|certainly|absolutely|of course|here(?:'s| is| are)|great|awesome|no problem|happy to|i(?:'ve| have| can| will|'ll) (?:created|generated|made|built|prepared|updated|put together)|haan\s+bro|ha\s+bro|ye\s+lo|yahan\s+(?:hai|h)|maine\s+.*banaya|aapka\s+ppt|tera\s+ppt|hope this helps|let me know|feel free|if you(?:'d| would) like|want me to|would you like|as requested|in this chat|according to our chat|below is the|above is the|generated by|aura chat can|tap open below)""",
        RegexOption.IGNORE_CASE
    )

    private val RAW_JSON_LINE_REGEX = Regex("""^[\{\}\[\]]+\s*,?$|^"[a-zA-Z0-9_\-]+"\s*:\s*.+$""")
    private val MD_LINK_REGEX = Regex("""\[([^\]]+)\]\((https?://[^)]+)\)""")
    private val RAW_URL_REGEX = Regex("""https?://\S+""")
    private val CALLOUT_TAG_REGEX = Regex("""^>\s*\[!(?:NOTE|TIP|WARNING|IMPORTANT|CAUTION)\]\s*$""", RegexOption.IGNORE_CASE)
    private val IMAGE_DIRECTIVE_REGEX = Regex("""^(?:IMAGE_QUERY|IMG_QUERY|IMAGE|PHOTO_QUERY)\s*:.*$""", RegexOption.IGNORE_CASE)

    /**
     * Converts a raw chat/markdown line into clean presentation text, or returns null
     * if it is conversational filler, raw JSON, or non-slide metadata.
     */
    private fun sanitizeSlideText(raw: String): String? {
        var s = raw.trim()
        if (s.isBlank()) return null
        if (CALLOUT_TAG_REGEX.matches(s)) return null
        if (IMAGE_DIRECTIVE_REGEX.matches(s)) return null
        if (RAW_JSON_LINE_REGEX.matches(s)) return null
        if (s.startsWith(">")) s = s.removePrefix(">").trim()
        s = s.removePrefix("- [x] ").removePrefix("- [X] ").removePrefix("- [ ] ")
            .removePrefix("- ").removePrefix("* ").removePrefix("• ").removePrefix("▸ ")
            .trim()
        s = MD_LINK_REGEX.replace(s, "$1")
        s = RAW_URL_REGEX.replace(s, "").trim()
        s = s.replace("**", "").replace("__", "").replace("`", "")
            .replace(Regex("""\s+"""), " ")
            .trim()
        // Drop trailing empty brackets or punctuation left after URL removal
        s = s.removeSuffix("()").removeSuffix("[]").trim()
        if (s.isEmpty()) return null
        if (s.matches(Regex("""^[-=*_~]{3,}$"""))) return null
        if (CHAT_FILLER_REGEX.containsMatchIn(s)) return null
        // Drop lines that are still predominantly JSON punctuation
        val jsonPunctCount = s.count { it == '{' || it == '}' || it == '"' }
        if (jsonPunctCount >= 4 && s.contains(':')) return null
        return s
    }

    /**
     * Strips full fenced code blocks (```chart ... ```, ```tiles ... ```, ```json ... ```, etc.)
     * so JSON payloads never leak onto slides or pages as bullet points.
     */
    private fun stripFencedBlocks(raw: String): String {
        val out = StringBuilder()
        var inFence = false
        raw.lines().forEach { line ->
            val trimmed = line.trim()
            if (trimmed.startsWith("```")) {
                inFence = !inFence
                return@forEach
            }
            if (!inFence) {
                out.appendLine(line)
            }
        }
        return out.toString()
    }

    private fun parseDeck(
        workspace: LocalWorkspaceManager,
        title: String,
        content: String,
        attachedImages: List<DeckImageAsset>,
        minSlides: Int,
        isPresentation: Boolean = true
    ): ParsedDeck {
        var requestedTheme: String? = null
        var deckSubtitle = ""
        val cleanedLines = mutableListOf<String>()
        stripFencedBlocks(content).lines().forEach { line ->
            val t = line.trim()
            when {
                t.startsWith("THEME:", ignoreCase = true) -> requestedTheme = t.substringAfter(':').trim()
                t.startsWith("SUBTITLE:", ignoreCase = true) && deckSubtitle.isBlank() -> {
                    sanitizeSlideText(t.substringAfter(':'))?.let { deckSubtitle = it }
                }
                IMAGE_DIRECTIVE_REGEX.matches(t) -> Unit // never print raw IMAGE_QUERY text on slides
                else -> cleanedLines += line
            }
        }
        val theme = pickTheme(requestedTheme, title, content)
        val bodyText = cleanedLines.joinToString("\n")
        val imgRegex = Regex("""!\[([^\]]*)\]\(([^)]+)\)""")

        val rawSections = bodyText.split(Regex("""\r?\n\s*---+\s*\r?\n"""))
            .map { it.trim() }
            .filter { it.isNotBlank() }

        val sections = if (rawSections.size > 1) {
            rawSections
        } else {
            val grouped = mutableListOf<String>()
            val cur = StringBuilder()
            val headingStart = Regex("""^#{1,3}\s+""")
            bodyText.lines().forEach { l ->
                val t = l.trim()
                if (headingStart.containsMatchIn(t) && cur.isNotBlank()) {
                    grouped += cur.toString().trim()
                    cur.clear()
                }
                cur.appendLine(l)
            }
            if (cur.isNotBlank()) grouped += cur.toString().trim()
            grouped.ifEmpty { listOf(bodyText) }
        }

        val usedAssetPaths = mutableSetOf<String>()
        val slides = mutableListOf<SlideSpec>()

        sections.forEach { sec ->
            var sTitle = ""
            var sSub = ""
            val bullets = mutableListOf<String>()
            val kpis = mutableListOf<Pair<String, String>>()
            val chartBars = mutableListOf<Pair<String, Float>>()
            var tableHeaders = emptyList<String>()
            val tableRows = mutableListOf<List<String>>()
            var sImage: DeckImageAsset? = null
            var sCaption = ""

            val lines = sec.lines()
            var i = 0
            while (i < lines.size) {
                val t = lines[i].trim()
                if (t.isBlank() || t.startsWith("```")) {
                    i++
                    continue
                }
                val imgMatch = imgRegex.find(t)
                if (imgMatch != null) {
                    val cap = imgMatch.groupValues[1].trim()
                    val ref = imgMatch.groupValues[2].trim()
                    val asset = attachedImages.firstOrNull {
                        it.relativePath == ref || (it.file != null && it.file.name == ref.substringAfterLast('/'))
                    } ?: if (!ref.startsWith("mem://")) DeckMediaManager.loadWorkspaceImage(workspace, ref, cap) else null
                    if (asset != null && sImage == null) {
                        sImage = asset
                        sCaption = cap
                        usedAssetPaths += asset.relativePath
                    }
                    i++
                    continue
                }
                if (t.startsWith("SUBTITLE:", true)) {
                    sanitizeSlideText(t.substringAfter(':'))?.let { sSub = it }
                    i++
                    continue
                }
                if (t.startsWith("KPI:", true) || t.startsWith("TILES:", true)) {
                    t.substringAfter(':').split("|").forEach { item ->
                        val parts = item.split("=", limit = 2)
                        if (parts.size == 2) {
                            val k = parts[0].trim().replace("**", "")
                            val v = parts[1].trim().replace("**", "")
                            if (k.isNotBlank() && v.isNotBlank()) kpis += k to v
                        }
                    }
                    i++
                    continue
                }
                if (t.startsWith("CHART:", true) || t.startsWith("BARS:", true)) {
                    t.substringAfter(':').split("|").forEach { item ->
                        val parts = item.split("=", limit = 2)
                        val v = parts.getOrNull(1)?.replace(Regex("""[^0-9.\-]"""), "")?.toFloatOrNull()
                        if (parts.size == 2 && v != null) chartBars += parts[0].trim().replace("**", "") to v
                    }
                    i++
                    continue
                }
                if (t.startsWith("|") && t.endsWith("|") && lines.getOrNull(i + 1)?.trim()?.contains("---") == true) {
                    tableHeaders = splitMdRow(t)
                    i += 2
                    while (i < lines.size && lines[i].trim().startsWith("|")) {
                        tableRows += splitMdRow(lines[i].trim())
                        i++
                    }
                    continue
                }
                if (t.startsWith("#")) {
                    val head = sanitizeSlideText(t.dropWhile { it == '#' }.trim())
                    if (head != null) {
                        if (sTitle.isBlank()) sTitle = head else if (sSub.isBlank()) sSub = head else bullets += head
                    }
                } else if (sTitle.isBlank()) {
                    val candidate = sanitizeSlideText(t)
                    if (candidate != null) {
                        // Avoid turning a long conversational sentence into a giant slide title
                        if (candidate.length <= 72 && !candidate.endsWith(".")) {
                            sTitle = candidate
                        } else {
                            bullets += candidate
                        }
                    }
                } else {
                    val cleanBullet = sanitizeSlideText(t)
                    if (cleanBullet != null) {
                        bullets += cleanBullet
                    }
                }
                i++
            }

            if (sTitle.isNotBlank() || bullets.isNotEmpty() || sImage != null || kpis.isNotEmpty() || chartBars.isNotEmpty() || tableHeaders.isNotEmpty()) {
                slides += SlideSpec(
                    title = sTitle.ifBlank { title },
                    subtitle = sSub,
                    bullets = bullets,
                    kpis = kpis.take(4),
                    chartBars = chartBars.take(8),
                    tableHeaders = tableHeaders.take(6),
                    tableRows = tableRows.take(8),
                    image = sImage,
                    imageCaption = sCaption
                )
            }
        }

        if (slides.isEmpty()) {
            slides += SlideSpec(title = title, subtitle = deckSubtitle, bullets = listOf("Created with Aura Chat"))
        }

        // Prepend sleek Cover Page/Slide only for presentations or multi-page reports (not 1-page compact docs)
        val wantsCover = isPresentation || minSlides >= 3 || slides.size >= 3
        val finalSlides = if (wantsCover && (slides.first().bullets.size > 2 || slides.first().kpis.isNotEmpty() || slides.first().tableHeaders.isNotEmpty())) {
            (listOf(
                SlideSpec(
                    title = title,
                    subtitle = deckSubtitle.ifBlank { if (isPresentation) "Presentation Deck" else "Generated Document" },
                    bullets = if (isPresentation) listOf("Curated with Aura Chat") else emptyList()
                )
            ) + slides).toMutableList()
        } else {
            val first = slides.first()
            slides.toMutableList().apply {
                this[0] = first.copy(
                    title = first.title.ifBlank { title },
                    subtitle = first.subtitle.ifBlank { deckSubtitle }
                )
            }
        }

        // Split dense slides/pages when targeting an explicit multi-slide count
        if (finalSlides.size < minSlides) {
            var idx = 1
            while (idx < finalSlides.size && finalSlides.size < minSlides) {
                val cur = finalSlides[idx]
                if (cur.bullets.size > 4 && cur.kpis.isEmpty() && cur.chartBars.isEmpty() && cur.tableHeaders.isEmpty()) {
                    val mid = (cur.bullets.size + 1) / 2
                    finalSlides[idx] = cur.copy(bullets = cur.bullets.take(mid))
                    finalSlides.add(
                        idx + 1,
                        SlideSpec(
                            title = "${cur.title} (Continued)",
                            subtitle = cur.subtitle,
                            bullets = cur.bullets.drop(mid)
                        )
                    )
                    idx += 2
                } else {
                    idx++
                }
            }
        }

        // Add structured Agenda/Contents page only for visual presentations targeting >= 5 slides
        if (isPresentation && minSlides >= 5 && finalSlides.size in 3 until minSlides) {
            val tocItems = finalSlides.drop(1)
                .map { it.title }
                .filter { it.isNotBlank() && !it.endsWith("(Continued)") }
                .distinct()
                .take(10)
                .mapIndexed { i, t -> "${i + 1}. $t" }
            if (tocItems.size >= 2) {
                finalSlides.add(
                    1,
                    SlideSpec(
                        title = "Contents & Overview",
                        subtitle = "Key sections covered in this presentation",
                        bullets = tocItems
                    )
                )
            }
        }

        // Auto-distribute ALL unused images (user photos + explicitly requested images)
        val unusedAssets = attachedImages.filter { it.relativePath !in usedAssetPaths }.toMutableList()
        for (idx in finalSlides.indices) {
            if (unusedAssets.isEmpty()) break
            if (finalSlides[idx].image == null &&
                finalSlides[idx].tableHeaders.isEmpty() &&
                finalSlides[idx].kpis.isEmpty() &&
                finalSlides[idx].chartBars.isEmpty() &&
                finalSlides[idx].title != "Contents & Overview"
            ) {
                val asset = unusedAssets.removeAt(0)
                finalSlides[idx] = finalSlides[idx].copy(image = asset, imageCaption = asset.caption)
            }
        }

        unusedAssets.forEachIndexed { idx, extra ->
            finalSlides += SlideSpec(
                title = extra.caption.ifBlank { "Visual Highlight ${idx + 1}" },
                subtitle = "Topic Illustration",
                image = extra,
                imageCaption = extra.caption
            )
        }

        // Only expand presentations (PPTX) or explicit >= 8-page report requests — never inject fake corporate text into answer sheets / PDFs!
        if (isPresentation && finalSlides.size < minSlides) {
            val keyTakeaways = finalSlides.drop(1)
                .flatMap { it.bullets.take(1) }
                .filter { it.length in 10..110 && !it.matches(Regex("""^\d+\.\s+.*""")) }
                .distinct()
                .take(5)

            if (keyTakeaways.isNotEmpty()) {
                finalSlides += SlideSpec(
                    title = "Key Takeaways",
                    subtitle = "Highlights at a glance",
                    bullets = keyTakeaways
                )
            }

            if (finalSlides.size < minSlides) {
                finalSlides += SlideSpec(
                    title = "Thank You",
                    subtitle = "Questions & Discussion",
                    bullets = listOf(title, "Generated with Aura Chat")
                )
            }
        }

        return ParsedDeck(
            theme = theme,
            slides = finalSlides,
            subtitle = deckSubtitle.ifBlank {
                if (isPresentation) "${finalSlides.size}-Slide Presentation" else "${finalSlides.size}-Page Document"
            }
        )
    }

    // -----------------------------------------------------------------------
    // 1. REAL DESIGNER PDF (A4, Bundled Fonts, In-Memory Web Images, 10+ Pages)
    // -----------------------------------------------------------------------
    private fun writePdf(
        file: File,
        workspace: LocalWorkspaceManager,
        title: String,
        content: String,
        attachedImages: List<DeckImageAsset>,
        context: Context?,
        minPages: Int
    ): Pair<Int, Int> {
        val deck = parseDeck(workspace, title, content, attachedImages, minPages, isPresentation = false)
        val theme = deck.theme
        val slides = deck.slides
        val totalPages = slides.size

        val pageW = 595
        val pageH = 842
        val margin = 46f
        val maxW = pageW - margin * 2

        val primaryColor = Color.parseColor("#${theme.primary}")
        val accentColor = Color.parseColor("#${theme.accent}")
        val coverBgColor = Color.parseColor("#${theme.coverBg}")
        val pageBgColor = Color.parseColor("#${theme.slideBg}")
        val cardBgColor = Color.parseColor("#${theme.cardBg}")
        val borderColor = Color.parseColor("#${theme.cardBorder}")
        val slideTitleColor = Color.parseColor("#${theme.slideTitle}")
        val bodyColor = Color.parseColor("#${theme.body}")
        val mutedColor = Color.parseColor("#${theme.muted}")
        val coverTitleColor = Color.parseColor("#${theme.coverTitle}")
        val coverSubColor = Color.parseColor("#${theme.coverSub}")

        val headingBold = loadBundledFont(context, theme.pdfHeadingFontRes, Typeface.BOLD)
        val bodyRegular = loadBundledFont(context, theme.pdfBodyFontRes, Typeface.NORMAL)
        val bodyBold = loadBundledFont(context, theme.pdfBodyFontRes, Typeface.BOLD)
        val monoRegular = loadBundledFont(context, theme.pdfMonoFontRes, Typeface.NORMAL)

        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 1f
            color = borderColor
        }
        val coverTitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = coverTitleColor
            textSize = 31f
            typeface = headingBold
        }
        val coverSubPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = coverSubColor
            textSize = 14.5f
            typeface = bodyRegular
        }
        val h1Paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = slideTitleColor
            textSize = 21f
            typeface = headingBold
        }
        val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = primaryColor
            textSize = 12f
            typeface = bodyBold
        }
        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = bodyColor
            textSize = 11.8f
            typeface = bodyRegular
        }
        val kpiValuePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = primaryColor
            textSize = 22f
            typeface = headingBold
            textAlign = Paint.Align.CENTER
        }
        val kpiLabelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = mutedColor
            textSize = 9.5f
            typeface = bodyBold
            textAlign = Paint.Align.CENTER
        }
        val metaPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = mutedColor
            textSize = 9f
            typeface = monoRegular
        }

        val pdf = PdfDocument()
        var imagesDrawn = 0

        fun drawImageInRect(canvas: Canvas, asset: DeckImageAsset, rect: RectF, caption: String) {
            val bmp = asset.decodeBitmap(1280) ?: return
            // Rounded card frame
            fillPaint.color = cardBgColor
            canvas.drawRoundRect(rect, 12f, 12f, fillPaint)
            strokePaint.color = borderColor
            canvas.drawRoundRect(rect, 12f, 12f, strokePaint)

            val pad = 8f
            val innerW = rect.width() - pad * 2
            val innerH = rect.height() - pad * 2 - (if (caption.isNotBlank()) 16f else 0f)
            val ratio = bmp.width.toFloat() / bmp.height.coerceAtLeast(1).toFloat()
            val boxRatio = innerW / innerH.coerceAtLeast(1f)
            val drawW: Float
            val drawH: Float
            if (ratio > boxRatio) {
                drawW = innerW
                drawH = innerW / ratio
            } else {
                drawH = innerH
                drawW = innerH * ratio
            }
            val left = rect.left + pad + (innerW - drawW) / 2f
            val top = rect.top + pad + (innerH - drawH) / 2f
            canvas.drawBitmap(bmp, null, RectF(left, top, left + drawW, top + drawH), Paint(Paint.FILTER_BITMAP_FLAG))
            bmp.recycle()
            if (caption.isNotBlank()) {
                metaPaint.textAlign = Paint.Align.CENTER
                metaPaint.color = mutedColor
                canvas.drawText(caption.take(64), rect.centerX(), rect.bottom - 8f, metaPaint)
                metaPaint.textAlign = Paint.Align.LEFT
            }
            imagesDrawn++
        }

        fun drawHeaderFooter(canvas: Canvas, pageTitle: String, pageSubtitle: String, pageNum: Int) {
            fillPaint.color = pageBgColor
            canvas.drawRect(0f, 0f, pageW.toFloat(), pageH.toFloat(), fillPaint)

            fillPaint.color = primaryColor
            canvas.drawRect(0f, 0f, pageW * 0.72f, 7f, fillPaint)
            fillPaint.color = accentColor
            canvas.drawRect(pageW * 0.72f, 0f, pageW.toFloat(), 7f, fillPaint)

            metaPaint.color = primaryColor
            metaPaint.textAlign = Paint.Align.LEFT
            canvas.drawText("SECTION ${pageNum.toString().padStart(2, '0')}", margin, 44f, metaPaint)

            var y = 72f
            fillPaint.color = primaryColor
            canvas.drawRoundRect(RectF(margin, y - 20f, margin + 5f, y + 6f), 3f, 3f, fillPaint)
            wrapText(pageTitle, h1Paint, maxW - 18f).take(2).forEach { line ->
                canvas.drawText(line, margin + 15f, y, h1Paint)
                y += 25f
            }
            if (pageSubtitle.isNotBlank()) {
                canvas.drawText(pageSubtitle.take(76), margin + 15f, y, subPaint)
            }

            // Footer
            strokePaint.color = borderColor
            canvas.drawLine(margin, pageH - 42f, pageW - margin, pageH - 42f, strokePaint)
            metaPaint.color = mutedColor
            canvas.drawText("Aura Chat · ${theme.pptxHeadingFont}", margin, pageH - 25f, metaPaint)
            metaPaint.textAlign = Paint.Align.RIGHT
            metaPaint.color = primaryColor
            canvas.drawText("Page $pageNum", pageW - margin, pageH - 25f, metaPaint)
            metaPaint.textAlign = Paint.Align.LEFT
        }

        var actualPageNum = 0

        slides.forEachIndexed { idx, s ->
            actualPageNum++
            var page = pdf.startPage(PdfDocument.PageInfo.Builder(pageW, pageH, actualPageNum).create())
            var canvas = page.canvas

            val isCover = idx == 0 && (slides.size >= 3 || s.bullets.size <= 2 && s.tableHeaders.isEmpty() && s.kpis.isEmpty() && s.chartBars.isEmpty())
            val isClosing = idx == totalPages - 1 && totalPages >= 3 && s.title.contains("thank", true)

            if (isCover || isClosing) {
                fillPaint.color = coverBgColor
                canvas.drawRect(0f, 0f, pageW.toFloat(), pageH.toFloat(), fillPaint)

                fillPaint.color = accentColor
                canvas.drawRect(0f, 0f, pageW.toFloat(), 10f, fillPaint)

                fillPaint.color = primaryColor
                fillPaint.alpha = 52
                canvas.drawCircle(pageW - 60f, 120f, 180f, fillPaint)
                fillPaint.color = accentColor
                fillPaint.alpha = 40
                canvas.drawCircle(80f, pageH - 120f, 140f, fillPaint)
                fillPaint.alpha = 255

                fillPaint.color = accentColor
                canvas.drawRoundRect(RectF(margin, 110f, margin + 72f, 118f), 4f, 4f, fillPaint)

                var ty = 170f
                wrapText(s.title, coverTitlePaint, maxW).take(4).forEach { line ->
                    canvas.drawText(line, margin, ty, coverTitlePaint)
                    ty += 38f
                }
                if (s.subtitle.isNotBlank()) {
                    ty += 10f
                    wrapText(s.subtitle, coverSubPaint, maxW).take(3).forEach { line ->
                        canvas.drawText(line, margin, ty, coverSubPaint)
                        ty += 22f
                    }
                }
                if (isCover && s.image != null) {
                    val imgTop = (ty + 34f).coerceAtLeast(310f)
                    drawImageInRect(canvas, s.image, RectF(margin, imgTop, pageW - margin, imgTop + 310f), s.imageCaption)
                } else if (s.bullets.isNotEmpty()) {
                    ty += 26f
                    s.bullets.forEach { b ->
                        wrapText(b, coverSubPaint, maxW).forEach { line ->
                            canvas.drawText(line, margin, ty, coverSubPaint)
                            ty += 22f
                        }
                    }
                }

                metaPaint.color = accentColor
                canvas.drawText("AURA STUDIO · ${theme.pptxHeadingFont.uppercase(Locale.ROOT)}", margin, pageH - 42f, metaPaint)
                pdf.finishPage(page)
            } else {
                drawHeaderFooter(canvas, s.title, s.subtitle, actualPageNum)
                var y = if (s.subtitle.isNotBlank()) 134f else 118f

                // KPI Cards row
                if (s.kpis.isNotEmpty()) {
                    val count = s.kpis.size.coerceAtMost(4)
                    val gap = 12f
                    val cw = (maxW - gap * (count - 1)) / count
                    val colors = listOf(primaryColor, accentColor, Color.parseColor("#10B981"), Color.parseColor("#F59E0B"))
                    s.kpis.take(count).forEachIndexed { ki, (label, value) ->
                        val left = margin + ki * (cw + gap)
                        val rect = RectF(left, y, left + cw, y + 92f)
                        fillPaint.color = cardBgColor
                        canvas.drawRoundRect(rect, 10f, 10f, fillPaint)
                        strokePaint.color = borderColor
                        canvas.drawRoundRect(rect, 10f, 10f, strokePaint)
                        fillPaint.color = colors[ki % colors.size]
                        canvas.drawRoundRect(RectF(left, y, left + cw, y + 6f), 4f, 4f, fillPaint)
                        kpiValuePaint.color = colors[ki % colors.size]
                        canvas.drawText(value.take(12), rect.centerX(), y + 48f, kpiValuePaint)
                        canvas.drawText(label.take(18), rect.centerX(), y + 72f, kpiLabelPaint)
                    }
                    y += 114f
                }

                // Native horizontal bar chart card
                if (s.chartBars.isNotEmpty()) {
                    val bars = s.chartBars.take(8)
                    val maxVal = bars.maxOfOrNull { kotlin.math.abs(it.second) }?.coerceAtLeast(1f) ?: 1f
                    val chartH = (bars.size * 34f + 34f).coerceAtMost(320f)
                    val chartRect = RectF(margin, y, pageW - margin, y + chartH)
                    fillPaint.color = cardBgColor
                    canvas.drawRoundRect(chartRect, 12f, 12f, fillPaint)
                    strokePaint.color = borderColor
                    canvas.drawRoundRect(chartRect, 12f, 12f, strokePaint)
                    val palette = listOf(primaryColor, accentColor, Color.parseColor("#10B981"), Color.parseColor("#8B5CF6"), Color.parseColor("#F59E0B"))
                    var by = y + 28f
                    val barStart = margin + 126f
                    val barMaxW = maxW - 188f
                    bars.forEachIndexed { bi, (lbl, v) ->
                        bodyPaint.color = slideTitleColor
                        canvas.drawText(lbl.take(18), margin + 14f, by + 13f, bodyPaint)
                        val trackRect = RectF(barStart, by + 2f, barStart + barMaxW, by + 16f)
                        fillPaint.color = borderColor
                        fillPaint.alpha = 80
                        canvas.drawRoundRect(trackRect, 7f, 7f, fillPaint)
                        fillPaint.alpha = 255
                        val bw = (barMaxW * (kotlin.math.abs(v) / maxVal)).coerceAtLeast(12f)
                        fillPaint.color = palette[bi % palette.size]
                        canvas.drawRoundRect(RectF(barStart, by + 2f, barStart + bw, by + 16f), 7f, 7f, fillPaint)
                        val numTxt = if (v % 1f == 0f) v.toInt().toString() else String.format(Locale.US, "%.1f", v)
                        bodyPaint.color = primaryColor
                        canvas.drawText(numTxt, barStart + barMaxW + 10f, by + 13f, bodyPaint)
                        by += 32f
                    }
                    bodyPaint.color = bodyColor
                    y += chartH + 22f
                }

                // Styled Table (auto-paginates if rows exceed page bottom)
                if (s.tableHeaders.isNotEmpty()) {
                    val cols = s.tableHeaders.size.coerceAtLeast(1)
                    val colW = maxW / cols
                    fun drawTableHdr() {
                        val hdrRect = RectF(margin, y, pageW - margin, y + 28f)
                        fillPaint.color = primaryColor
                        canvas.drawRoundRect(hdrRect, 6f, 6f, fillPaint)
                        val cellPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = bodyBold; color = Color.WHITE; textSize = 10f }
                        s.tableHeaders.forEachIndexed { c, h ->
                            canvas.drawText(h.take(22), margin + c * colW + 8f, y + 18f, cellPaint)
                        }
                        y += 28f
                    }
                    drawTableHdr()
                    s.tableRows.forEachIndexed { ri, r ->
                        if (y + 24f > pageH - 60f) {
                            pdf.finishPage(page)
                            actualPageNum++
                            page = pdf.startPage(PdfDocument.PageInfo.Builder(pageW, pageH, actualPageNum).create())
                            canvas = page.canvas
                            drawHeaderFooter(canvas, "${s.title} (Cont.)", s.subtitle, actualPageNum)
                            y = if (s.subtitle.isNotBlank()) 134f else 118f
                            drawTableHdr()
                        }
                        fillPaint.color = if (ri % 2 == 0) cardBgColor else pageBgColor
                        canvas.drawRect(margin, y, pageW - margin, y + 24f, fillPaint)
                        for (c in 0 until cols) {
                            val txt = r.getOrElse(c) { "" }.replace("**", "").take(26)
                            bodyPaint.typeface = if (c == 0) bodyBold else bodyRegular
                            bodyPaint.textSize = 9.8f
                            canvas.drawText(txt, margin + c * colW + 8f, y + 16f, bodyPaint)
                        }
                        strokePaint.color = borderColor
                        canvas.drawLine(margin, y + 24f, pageW - margin, y + 24f, strokePaint)
                        y += 24f
                    }
                    bodyPaint.typeface = bodyRegular
                    bodyPaint.textSize = 11.8f
                    y += 20f
                }

                // Image embedded directly from memory / workspace
                if (s.image != null && y + 190f < pageH - 58f) {
                    val imgH = if (s.bullets.size <= 1) 380f else 245f
                    drawImageInRect(canvas, s.image, RectF(margin, y, pageW - margin, (y + imgH).coerceAtMost(pageH - 72f)), s.imageCaption)
                    y += imgH + 22f
                }

                // Content Bullets & Answers inside clean editorial cards with FULL automatic overflow pagination!
                if (s.bullets.isNotEmpty()) {
                    if (y + 56f > pageH - 60f) {
                        pdf.finishPage(page)
                        actualPageNum++
                        page = pdf.startPage(PdfDocument.PageInfo.Builder(pageW, pageH, actualPageNum).create())
                        canvas = page.canvas
                        drawHeaderFooter(canvas, "${s.title} (Cont.)", s.subtitle, actualPageNum)
                        y = if (s.subtitle.isNotBlank()) 134f else 118f
                    }
                    val rawWrapped = s.bullets.map { b -> wrapText(b, bodyPaint, maxW - 44f) }.filter { it.isNotEmpty() }
                    val maxLinesPerCard = (((pageH - 58f) - ((if (s.subtitle.isNotBlank()) 134f else 118f) + 36f)) / 18.5f).toInt().coerceAtLeast(8)
                    val bulletBlocks = mutableListOf<Pair<Boolean, List<String>>>()
                    rawWrapped.forEach { lines ->
                        if (lines.size <= maxLinesPerCard) {
                            bulletBlocks += true to lines
                        } else {
                            lines.chunked(maxLinesPerCard).forEachIndexed { chunkIdx, part ->
                                bulletBlocks += (chunkIdx == 0) to part
                            }
                        }
                    }
                    var itemIdx = 0
                    var continuedPage = false
                    while (itemIdx < bulletBlocks.size) {
                        if (continuedPage) {
                            pdf.finishPage(page)
                            actualPageNum++
                            page = pdf.startPage(PdfDocument.PageInfo.Builder(pageW, pageH, actualPageNum).create())
                            canvas = page.canvas
                            drawHeaderFooter(canvas, "${s.title} (Cont.)", s.subtitle, actualPageNum)
                            y = if (s.subtitle.isNotBlank()) 134f else 118f
                        }
                        val availBottom = pageH - 58f
                        var probeY = y + 26f
                        var fitEnd = itemIdx
                        while (fitEnd < bulletBlocks.size) {
                            val itemH = bulletBlocks[fitEnd].second.size * 18.5f + 8f
                            if (probeY + itemH > availBottom - 10f && fitEnd > itemIdx) break
                            probeY += itemH
                            fitEnd++
                        }
                        val cardBottom = probeY.coerceAtMost(availBottom)
                        val cardRect = RectF(margin, y, pageW - margin, cardBottom)
                        fillPaint.color = cardBgColor
                        canvas.drawRoundRect(cardRect, 12f, 12f, fillPaint)
                        strokePaint.color = borderColor
                        canvas.drawRoundRect(cardRect, 12f, 12f, strokePaint)

                        var by = y + 26f
                        for (k in itemIdx until fitEnd) {
                            val (drawDot, chunks) = bulletBlocks[k]
                            chunks.forEachIndexed { li, chunk ->
                                if (by <= cardBottom - 8f) {
                                    if (li == 0 && drawDot) {
                                        fillPaint.color = if (s.title == "Contents & Overview") accentColor else primaryColor
                                        canvas.drawCircle(margin + 18f, by - 4f, 3f, fillPaint)
                                    }
                                    canvas.drawText(chunk, margin + 29f, by, bodyPaint)
                                    by += 18.5f
                                }
                            }
                            by += 8f
                        }
                        itemIdx = fitEnd
                        continuedPage = true
                    }
                }
                pdf.finishPage(page)
            }
        }

        FileOutputStream(file).use { pdf.writeTo(it) }
        pdf.close()
        return imagesDrawn to actualPageNum
    }

    // -----------------------------------------------------------------------
    // 2. DESIGNER 16:9 PPTX (Themes, Fonts, In-Memory Web Images, 10+ Slides)
    // -----------------------------------------------------------------------
    private fun writePptx(
        file: File,
        workspace: LocalWorkspaceManager,
        title: String,
        content: String,
        attachedImages: List<DeckImageAsset>,
        minSlides: Int
    ): Pair<Int, Int> {
        val deck = parseDeck(workspace, title, content, attachedImages, minSlides, isPresentation = true)
        val theme = deck.theme
        val slides = deck.slides
        val n = slides.size

        val mediaMap = linkedMapOf<String, Pair<String, DeckImageAsset>>()
        slides.forEach { s ->
            val img = s.image ?: return@forEach
            if (img.exists() && img.relativePath !in mediaMap) {
                val idx = mediaMap.size + 1
                mediaMap[img.relativePath] = "image$idx.${img.extension}" to img
            }
        }

        ZipOutputStream(FileOutputStream(file)).use { zip ->
            fun putText(name: String, xml: String) {
                zip.putNextEntry(ZipEntry(name))
                zip.write(xml.toByteArray(Charsets.UTF_8))
                zip.closeEntry()
            }

            fun putBytes(name: String, bytes: ByteArray) {
                zip.putNextEntry(ZipEntry(name))
                zip.write(bytes)
                zip.closeEntry()
            }

            val slideOverrides = (1..n).joinToString("") {
                """<Override PartName="/ppt/slides/slide$it.xml" ContentType="application/vnd.openxmlformats-officedocument.presentationml.slide+xml"/>"""
            }
            putText(
                "[Content_Types].xml",
                """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
                <Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
                  <Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
                  <Default Extension="xml" ContentType="application/xml"/>
                  <Default Extension="jpg" ContentType="image/jpeg"/>
                  <Default Extension="jpeg" ContentType="image/jpeg"/>
                  <Default Extension="png" ContentType="image/png"/>
                  <Override PartName="/ppt/presentation.xml" ContentType="application/vnd.openxmlformats-officedocument.presentationml.presentation.main+xml"/>
                  <Override PartName="/ppt/slideMasters/slideMaster1.xml" ContentType="application/vnd.openxmlformats-officedocument.presentationml.slideMaster+xml"/>
                  <Override PartName="/ppt/slideLayouts/slideLayout1.xml" ContentType="application/vnd.openxmlformats-officedocument.presentationml.slideLayout+xml"/>
                  <Override PartName="/ppt/theme/theme1.xml" ContentType="application/vnd.openxmlformats-officedocument.theme+xml"/>
                  $slideOverrides
                </Types>""".trimIndent()
            )

            putText(
                "_rels/.rels",
                """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
                <Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
                  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="ppt/presentation.xml"/>
                </Relationships>""".trimIndent()
            )

            val sldIds = (1..n).joinToString("") { """<p:sldId id="${255 + it}" r:id="rId${it + 1}"/>""" }
            putText(
                "ppt/presentation.xml",
                """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
                <p:presentation xmlns:a="http://schemas.openxmlformats.org/drawingml/2006/main"
                  xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships"
                  xmlns:p="http://schemas.openxmlformats.org/presentationml/2006/main">
                  <p:sldMasterIdLst><p:sldMasterId id="2147483648" r:id="rId1"/></p:sldMasterIdLst>
                  <p:sldIdLst>$sldIds</p:sldIdLst>
                  <p:sldSz cx="12192000" cy="6858000"/>
                  <p:notesSz cx="6858000" cy="9144000"/>
                </p:presentation>""".trimIndent()
            )

            val slideRels = (1..n).joinToString("") {
                """<Relationship Id="rId${it + 1}" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/slide" Target="slides/slide$it.xml"/>"""
            }
            putText(
                "ppt/_rels/presentation.xml.rels",
                """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
                <Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
                  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/slideMaster" Target="slideMasters/slideMaster1.xml"/>
                  <Relationship Id="rId${n + 2}" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/theme" Target="theme/theme1.xml"/>
                  $slideRels
                </Relationships>""".trimIndent()
            )

            putText(
                "ppt/theme/theme1.xml",
                """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
                <a:theme xmlns:a="http://schemas.openxmlformats.org/drawingml/2006/main" name="Aura">
                  <a:themeElements>
                    <a:clrScheme name="Aura">
                      <a:dk1><a:srgbClr val="${theme.slideTitle}"/></a:dk1><a:lt1><a:srgbClr val="FFFFFF"/></a:lt1>
                      <a:dk2><a:srgbClr val="${theme.coverBg}"/></a:dk2><a:lt2><a:srgbClr val="${theme.slideBg}"/></a:lt2>
                      <a:accent1><a:srgbClr val="${theme.primary}"/></a:accent1><a:accent2><a:srgbClr val="${theme.accent}"/></a:accent2>
                      <a:accent3><a:srgbClr val="10B981"/></a:accent3><a:accent4><a:srgbClr val="F59E0B"/></a:accent4>
                      <a:accent5><a:srgbClr val="E11D48"/></a:accent5><a:accent6><a:srgbClr val="64748B"/></a:accent6>
                      <a:hlink><a:srgbClr val="${theme.primary}"/></a:hlink><a:folHlink><a:srgbClr val="${theme.accent}"/></a:folHlink>
                    </a:clrScheme>
                    <a:fontScheme name="Aura">
                      <a:majorFont><a:latin typeface="${escXml(theme.pptxHeadingFont)}"/></a:majorFont>
                      <a:minorFont><a:latin typeface="${escXml(theme.pptxBodyFont)}"/></a:minorFont>
                    </a:fontScheme>
                    <a:fmtScheme name="Aura"><a:fillStyleLst><a:solidFill><a:srgbClr val="FFFFFF"/></a:solidFill></a:fillStyleLst><a:lnStyleLst><a:ln w="9525"><a:solidFill><a:srgbClr val="${theme.primary}"/></a:solidFill></a:ln></a:lnStyleLst><a:effectStyleLst><a:effectStyle><a:effectLst/></a:effectStyle></a:effectStyleLst><a:bgFillStyleLst><a:solidFill><a:srgbClr val="${theme.slideBg}"/></a:solidFill></a:bgFillStyleLst></a:fmtScheme>
                  </a:themeElements>
                </a:theme>""".trimIndent()
            )

            putText(
                "ppt/slideMasters/slideMaster1.xml",
                """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
                <p:sldMaster xmlns:a="http://schemas.openxmlformats.org/drawingml/2006/main"
                  xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships"
                  xmlns:p="http://schemas.openxmlformats.org/presentationml/2006/main">
                  <p:cSld><p:spTree><p:nvGrpSpPr><p:cNvPr id="1" name=""/><p:cNvGrpSpPr/><p:nvPr/></p:nvGrpSpPr><p:grpSpPr/></p:spTree></p:cSld>
                  <p:clrMap bg1="lt1" tx1="dk1" bg2="lt2" tx2="dk2" accent1="accent1" accent2="accent2" accent3="accent3" accent4="accent4" accent5="accent5" accent6="accent6" hlink="hlink" folHlink="folHlink"/>
                  <p:sldLayoutIdLst><p:sldLayoutId id="2147483649" r:id="rId1"/></p:sldLayoutIdLst>
                </p:sldMaster>""".trimIndent()
            )
            putText(
                "ppt/slideMasters/_rels/slideMaster1.xml.rels",
                """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
                <Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
                  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/slideLayout" Target="../slideLayouts/slideLayout1.xml"/>
                  <Relationship Id="rId2" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/theme" Target="../theme/theme1.xml"/>
                </Relationships>""".trimIndent()
            )
            putText(
                "ppt/slideLayouts/slideLayout1.xml",
                """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
                <p:sldLayout xmlns:a="http://schemas.openxmlformats.org/drawingml/2006/main"
                  xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships"
                  xmlns:p="http://schemas.openxmlformats.org/presentationml/2006/main" type="blank">
                  <p:cSld><p:spTree><p:nvGrpSpPr><p:cNvPr id="1" name=""/><p:cNvGrpSpPr/><p:nvPr/></p:nvGrpSpPr><p:grpSpPr/></p:spTree></p:cSld>
                </p:sldLayout>""".trimIndent()
            )
            putText(
                "ppt/slideLayouts/_rels/slideLayout1.xml.rels",
                """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
                <Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
                  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/slideMaster" Target="../slideMasters/slideMaster1.xml"/>
                </Relationships>""".trimIndent()
            )

            // Store embedded images straight from memory (or user workspace file) into PPTX ZIP
            mediaMap.values.forEach { (mediaName, asset) ->
                val bytes = asset.readBytes() ?: return@forEach
                putBytes("ppt/media/$mediaName", bytes)
            }

            slides.forEachIndexed { idx, s ->
                val isCover = idx == 0
                val isClosing = idx == n - 1 && n >= 3 && s.image == null && s.tableHeaders.isEmpty() && s.chartBars.isEmpty() && s.kpis.isEmpty() &&
                    (s.title.contains("thank", true) || s.title.contains("summary", true) || s.title.contains("takeaway", true) || s.title.contains("conclusion", true))
                val mediaEntry = s.image?.let { mediaMap[it.relativePath] }
                val hasImg = mediaEntry != null

                val slideXml = when {
                    isCover -> buildCoverSlideXml(theme, s, mediaEntry?.second, if (hasImg) "rId2" else null)
                    isClosing -> buildClosingSlideXml(theme, s, idx + 1, n)
                    s.kpis.isNotEmpty() -> buildKpiSlideXml(theme, s, idx + 1, n)
                    s.chartBars.isNotEmpty() -> buildChartSlideXml(theme, s, idx + 1, n)
                    s.tableHeaders.isNotEmpty() -> buildTableSlideXml(theme, s, idx + 1, n)
                    hasImg && s.bullets.size <= 1 -> buildShowcaseImageSlideXml(theme, s, mediaEntry!!.second, "rId2", idx + 1, n)
                    hasImg -> buildSplitImageSlideXml(theme, s, mediaEntry!!.second, "rId2", idx + 1, n, imageOnRight = idx % 2 == 1)
                    s.bullets.size >= 5 -> buildTwoColumnSlideXml(theme, s, idx + 1, n)
                    else -> buildCardBulletsSlideXml(theme, s, idx + 1, n)
                }

                putText("ppt/slides/slide${idx + 1}.xml", slideXml)

                val imgRel = if (hasImg) {
                    """<Relationship Id="rId2" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/image" Target="../media/${mediaEntry!!.first}"/>"""
                } else ""
                putText(
                    "ppt/slides/_rels/slide${idx + 1}.xml.rels",
                    """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
                    <Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
                      <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/slideLayout" Target="../slideLayouts/slideLayout1.xml"/>
                      $imgRel
                    </Relationships>""".trimIndent()
                )
            }
        }
        return mediaMap.size to n
    }

    // ---- OOXML Shape Helpers (16:9 canvas = 12,192,000 x 6,858,000 EMU) ----
    private fun wrapSlide(bgHex: String, shapesXml: String): String =
        """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
        <p:sld xmlns:a="http://schemas.openxmlformats.org/drawingml/2006/main"
          xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships"
          xmlns:p="http://schemas.openxmlformats.org/presentationml/2006/main">
          <p:cSld>
            <p:bg><p:bgPr><a:solidFill><a:srgbClr val="$bgHex"/></a:solidFill></p:bgPr></p:bg>
            <p:spTree>
              <p:nvGrpSpPr><p:cNvPr id="1" name=""/><p:cNvGrpSpPr/><p:nvPr/></p:nvGrpSpPr>
              <p:grpSpPr/>
              $shapesXml
            </p:spTree>
          </p:cSld>
        </p:sld>""".trimIndent()

    private fun rectShape(
        id: Int, x: Long, y: Long, w: Long, h: Long, fillHex: String,
        geom: String = "rect", borderHex: String? = null, borderW: Long = 12700, alphaPct: Int? = null
    ): String {
        val alphaXml = alphaPct?.let { """<a:alpha val="${it * 1000}"/>""" } ?: ""
        val lnXml = if (borderHex != null) {
            """<a:ln w="$borderW"><a:solidFill><a:srgbClr val="$borderHex"/></a:solidFill></a:ln>"""
        } else {
            """<a:ln><a:noFill/></a:ln>"""
        }
        return """<p:sp>
          <p:nvSpPr><p:cNvPr id="$id" name="Shape$id"/><p:cNvSpPr/><p:nvPr/></p:nvSpPr>
          <p:spPr>
            <a:xfrm><a:off x="$x" y="$y"/><a:ext cx="$w" cy="$h"/></a:xfrm>
            <a:prstGeom prst="$geom"><a:avLst/></a:prstGeom>
            <a:solidFill><a:srgbClr val="$fillHex">$alphaXml</a:srgbClr></a:solidFill>
            $lnXml
          </p:spPr>
        </p:sp>"""
    }

    private fun textShape(
        id: Int, x: Long, y: Long, w: Long, h: Long,
        paragraphsXml: String, anchor: String = "t"
    ): String =
        """<p:sp>
          <p:nvSpPr><p:cNvPr id="$id" name="Text$id"/><p:cNvSpPr txBox="1"/><p:nvPr/></p:nvSpPr>
          <p:spPr><a:xfrm><a:off x="$x" y="$y"/><a:ext cx="$w" cy="$h"/></a:xfrm><a:prstGeom prst="rect"/></p:spPr>
          <p:txBody><a:bodyPr wrap="square" anchor="$anchor" lIns="72000" rIns="72000" tIns="45000" bIns="45000"/><a:lstStyle/>$paragraphsXml</p:txBody>
        </p:sp>"""

    private fun para(
        text: String, sizePt: Int, colorHex: String, bold: Boolean = false,
        align: String = "l", spaceAfterPt: Int = 6, fontName: String = "Calibri"
    ): String {
        val bAttr = if (bold) """ b="1"""" else ""
        val fontXml = """<a:latin typeface="${escXml(fontName)}"/>"""
        return """<a:p><a:pPr algn="$align"><a:spcAft><a:spcPts val="${spaceAfterPt * 100}"/></a:spcAft></a:pPr><a:r><a:rPr lang="en-US" sz="${sizePt * 100}"$bAttr><a:solidFill><a:srgbClr val="$colorHex"/></a:solidFill>$fontXml</a:rPr><a:t>${escXml(text)}</a:t></a:r></a:p>"""
    }

    private fun picShape(
        id: Int, rId: String, asset: DeckImageAsset,
        boxX: Long, boxY: Long, boxW: Long, boxH: Long,
        frameColorHex: String? = null
    ): String {
        val imgRatio = asset.widthPx.toDouble() / asset.heightPx.coerceAtLeast(1).toDouble()
        val boxRatio = boxW.toDouble() / boxH.coerceAtLeast(1).toDouble()
        val drawW: Long
        val drawH: Long
        if (imgRatio > boxRatio) {
            drawW = boxW
            drawH = (boxW / imgRatio).toLong()
        } else {
            drawH = boxH
            drawW = (boxH * imgRatio).toLong()
        }
        val px = boxX + (boxW - drawW) / 2L
        val py = boxY + (boxH - drawH) / 2L
        val frameXml = if (frameColorHex != null) {
            rectShape(id + 50, px - 55000, py - 55000, drawW + 110000, drawH + 110000, frameColorHex, geom = "roundRect", borderHex = frameColorHex)
        } else ""
        return frameXml + """<p:pic>
          <p:nvPicPr><p:cNvPr id="$id" name="Pic$id"/><p:cNvPicPr><a:picLocks noChangeAspect="1"/></p:cNvPicPr><p:nvPr/></p:nvPicPr>
          <p:blipFill><a:blip r:embed="$rId"/><a:stretch><a:fillRect/></a:stretch></p:blipFill>
          <p:spPr><a:xfrm><a:off x="$px" y="$py"/><a:ext cx="$drawW" cy="$drawH"/></a:xfrm><a:prstGeom prst="rect"><a:avLst/></a:prstGeom></p:spPr>
        </p:pic>"""
    }

    private fun headerFooter(t: DeckTheme, title: String, slideNum: Int, total: Int, nextId: Int = 2): String = buildString {
        append(rectShape(nextId, 0, 0, 12192000, 95000, t.primary))
        append(rectShape(nextId + 1, 9144000, 0, 3048000, 95000, t.accent))
        append(rectShape(nextId + 2, 620000, 440000, 95000, 620000, t.primary, geom = "roundRect"))
        append(textShape(nextId + 3, 820000, 400000, 10200000, 740000, para(title, 28, t.slideTitle, bold = true, spaceAfterPt = 0, fontName = t.pptxHeadingFont), anchor = "ctr"))
        append(rectShape(nextId + 4, 620000, 6260000, 10952000, 18000, t.cardBorder))
        append(textShape(nextId + 5, 620000, 6310000, 6400000, 360000, para("Aura Studio · ${t.pptxHeadingFont}", 10, t.muted, spaceAfterPt = 0, fontName = t.pptxBodyFont)))
        append(textShape(nextId + 6, 9800000, 6310000, 1772000, 360000, para("$slideNum / $total", 10, t.primary, bold = true, align = "r", spaceAfterPt = 0, fontName = t.pptxBodyFont)))
    }

    private fun buildCoverSlideXml(t: DeckTheme, s: SlideSpec, heroImg: DeckImageAsset?, imgRelId: String?): String {
        val sb = StringBuilder()
        sb.append(rectShape(2, 0, 0, 12192000, 120000, t.accent))
        sb.append(rectShape(3, 8800000, -1200000, 5200000, 5200000, t.primary, geom = "ellipse", alphaPct = 22))
        sb.append(rectShape(4, 9600000, 4400000, 3800000, 3800000, t.accent, geom = "ellipse", alphaPct = 18))
        sb.append(rectShape(5, 760000, 1700000, 960000, 85000, t.accent, geom = "roundRect"))

        val titleW = if (heroImg != null && imgRelId != null) 5600000L else 10200000L
        sb.append(textShape(6, 760000, 1980000, titleW, 2100000, para(s.title, 42, t.coverTitle, bold = true, spaceAfterPt = 8, fontName = t.pptxHeadingFont)))
        val sub = s.subtitle.ifBlank { s.bullets.firstOrNull().orEmpty() }
        if (sub.isNotBlank()) {
            sb.append(textShape(7, 760000, 4120000, titleW, 1200000, para(sub, 18, t.coverSub, spaceAfterPt = 6, fontName = t.pptxBodyFont)))
        }
        sb.append(textShape(8, 760000, 5950000, 6200000, 420000, para("Generated by Aura Chat", 12, t.accent, bold = true, fontName = t.pptxBodyFont)))

        if (heroImg != null && imgRelId != null) {
            sb.append(picShape(9, imgRelId, heroImg, 6750000, 1180000, 4750000, 4500000, frameColorHex = t.primary))
        }
        return wrapSlide(t.coverBg, sb.toString())
    }

    private fun buildSplitImageSlideXml(
        t: DeckTheme, s: SlideSpec, img: DeckImageAsset, rId: String,
        slideNum: Int, total: Int, imageOnRight: Boolean
    ): String {
        val sb = StringBuilder()
        sb.append(headerFooter(t, s.title, slideNum, total, nextId = 2))
        val textX = if (imageOnRight) 620000L else 6180000L
        val imgX = if (imageOnRight) 6260000L else 620000L

        sb.append(rectShape(10, textX, 1460000, 5360000, 4520000, t.cardBg, geom = "roundRect", borderHex = t.cardBorder))
        val paras = buildString {
            if (s.subtitle.isNotBlank()) append(para(s.subtitle, 14, t.primary, bold = true, spaceAfterPt = 10, fontName = t.pptxHeadingFont))
            s.bullets.take(8).forEach { b -> append(para("▸  $b", 15, t.body, spaceAfterPt = 12, fontName = t.pptxBodyFont)) }
        }
        sb.append(textShape(11, textX + 220000, 1700000, 4920000, 4040000, paras))
        sb.append(picShape(12, rId, img, imgX, 1480000, 5300000, 4120000, frameColorHex = t.cardBorder))
        if (s.imageCaption.isNotBlank()) {
            sb.append(textShape(13, imgX, 5660000, 5300000, 340000, para(s.imageCaption.take(72), 10, t.muted, align = "ctr", fontName = t.pptxBodyFont)))
        }
        return wrapSlide(t.slideBg, sb.toString())
    }

    private fun buildShowcaseImageSlideXml(
        t: DeckTheme, s: SlideSpec, img: DeckImageAsset, rId: String,
        slideNum: Int, total: Int
    ): String {
        val sb = StringBuilder()
        sb.append(headerFooter(t, s.title, slideNum, total, nextId = 2))
        sb.append(picShape(10, rId, img, 840000, 1340000, 10512000, 4420000, frameColorHex = t.cardBorder))
        val cap = s.bullets.firstOrNull() ?: s.imageCaption
        if (cap.isNotBlank()) {
            sb.append(textShape(11, 840000, 5820000, 10512000, 380000, para(cap.take(110), 12, t.muted, align = "ctr", fontName = t.pptxBodyFont)))
        }
        return wrapSlide(t.slideBg, sb.toString())
    }

    private fun buildKpiSlideXml(t: DeckTheme, s: SlideSpec, slideNum: Int, total: Int): String {
        val sb = StringBuilder()
        sb.append(headerFooter(t, s.title, slideNum, total, nextId = 2))
        val count = s.kpis.size.coerceAtLeast(1)
        val gap = 240000L
        val totalW = 10952000L
        val cardW = (totalW - gap * (count - 1)) / count
        val colors = listOf(t.primary, t.accent, "10B981", "F59E0B")
        s.kpis.forEachIndexed { idx, (label, value) ->
            val cx = 620000L + idx * (cardW + gap)
            val accent = colors[idx % colors.size]
            sb.append(rectShape(20 + idx * 3, cx, 1520000, cardW, 2000000, t.cardBg, geom = "roundRect", borderHex = t.cardBorder))
            sb.append(rectShape(21 + idx * 3, cx, 1520000, cardW, 95000, accent))
            sb.append(
                textShape(
                    22 + idx * 3, cx + 140000, 1780000, cardW - 280000, 1560000,
                    para(value, 34, accent, bold = true, align = "ctr", spaceAfterPt = 10, fontName = t.pptxHeadingFont) +
                        para(label, 13, t.muted, bold = true, align = "ctr", fontName = t.pptxBodyFont),
                    anchor = "ctr"
                )
            )
        }
        if (s.bullets.isNotEmpty()) {
            sb.append(rectShape(50, 620000, 3840000, 10952000, 2120000, t.cardBg, geom = "roundRect", borderHex = t.cardBorder))
            val paras = s.bullets.take(5).joinToString("") { para("▸  $it", 15, t.body, spaceAfterPt = 9, fontName = t.pptxBodyFont) }
            sb.append(textShape(51, 860000, 4040000, 10472000, 1740000, paras))
        }
        return wrapSlide(t.slideBg, sb.toString())
    }

    private fun buildChartSlideXml(t: DeckTheme, s: SlideSpec, slideNum: Int, total: Int): String {
        val sb = StringBuilder()
        sb.append(headerFooter(t, s.title, slideNum, total, nextId = 2))
        sb.append(rectShape(10, 620000, 1400000, 10952000, 4560000, t.cardBg, geom = "roundRect", borderHex = t.cardBorder))
        val bars = s.chartBars
        val maxVal = bars.maxOfOrNull { kotlin.math.abs(it.second) }?.coerceAtLeast(1f) ?: 1f
        val rowAreaTop = 1680000L
        val rowH = (3800000L / bars.size.coerceAtLeast(1)).coerceAtMost(620000L)
        val colors = listOf(t.primary, t.accent, "10B981", "8B5CF6", "F59E0B", "EC4899")
        bars.forEachIndexed { idx, (label, v) ->
            val y = rowAreaTop + idx * rowH
            val barMaxW = 6600000L
            val barW = (barMaxW * (kotlin.math.abs(v) / maxVal)).toLong().coerceAtLeast(140000L)
            sb.append(textShape(20 + idx * 4, 880000, y, 2500000, rowH - 80000, para(label.take(22), 14, t.slideTitle, bold = true, fontName = t.pptxBodyFont), anchor = "ctr"))
            sb.append(rectShape(21 + idx * 4, 3480000, y + 60000, barMaxW, (rowH - 210000).coerceAtLeast(180000), t.cardBorder, geom = "roundRect", alphaPct = 35))
            sb.append(rectShape(22 + idx * 4, 3480000, y + 60000, barW, (rowH - 210000).coerceAtLeast(180000), colors[idx % colors.size], geom = "roundRect"))
            val formatted = if (v % 1f == 0f) v.toInt().toString() else String.format(Locale.US, "%.1f", v)
            sb.append(textShape(23 + idx * 4, 10180000, y, 1180000, rowH - 80000, para(formatted, 14, t.primary, bold = true, align = "r", fontName = t.pptxHeadingFont), anchor = "ctr"))
        }
        return wrapSlide(t.slideBg, sb.toString())
    }

    private fun buildTableSlideXml(t: DeckTheme, s: SlideSpec, slideNum: Int, total: Int): String {
        val sb = StringBuilder()
        sb.append(headerFooter(t, s.title, slideNum, total, nextId = 2))
        val cols = s.tableHeaders.size.coerceAtLeast(1)
        val totalW = 10952000L
        val colW = totalW / cols
        val rowsCount = s.tableRows.size + 1
        val rowH = (4200000L / rowsCount.coerceAtLeast(1)).coerceAtMost(660000L)

        val gridCols = (0 until cols).joinToString("") { """<a:gridCol w="$colW"/>""" }
        val headerCells = s.tableHeaders.joinToString("") { h ->
            """<a:tc><a:txBody><a:bodyPr anchor="ctr"/><a:lstStyle/>${para(h.take(26), 13, "FFFFFF", bold = true, spaceAfterPt = 0, fontName = t.pptxHeadingFont)}</a:txBody><a:tcPr marL="90000" marR="90000"><a:solidFill><a:srgbClr val="${t.primary}"/></a:solidFill></a:tcPr></a:tc>"""
        }
        val bodyRows = s.tableRows.mapIndexed { rIdx, r ->
            val bg = if (rIdx % 2 == 0) t.cardBg else t.slideBg
            val cells = (0 until cols).joinToString("") { c ->
                val txt = r.getOrElse(c) { "" }.replace("**", "").take(38)
                """<a:tc><a:txBody><a:bodyPr anchor="ctr"/><a:lstStyle/>${para(txt, 12, t.body, bold = c == 0, spaceAfterPt = 0, fontName = t.pptxBodyFont)}</a:txBody><a:tcPr marL="90000" marR="90000"><a:solidFill><a:srgbClr val="$bg"/></a:solidFill></a:tcPr></a:tc>"""
            }
            """<a:tr h="$rowH">$cells</a:tr>"""
        }.joinToString("")

        sb.append(
            """<p:graphicFrame>
              <p:nvGraphicFramePr><p:cNvPr id="10" name="Table10"/><p:cNvGraphicFramePr/><p:nvPr/></p:nvGraphicFramePr>
              <p:xfrm><a:off x="620000" y="1460000"/><a:ext cx="$totalW" cy="${rowH * rowsCount}"/></p:xfrm>
              <a:graphic><a:graphicData uri="http://schemas.openxmlformats.org/drawingml/2006/table">
                <a:tbl>
                  <a:tblPr firstRow="1" bandRow="1"/>
                  <a:tblGrid>$gridCols</a:tblGrid>
                  <a:tr h="$rowH">$headerCells</a:tr>
                  $bodyRows
                </a:tbl>
              </a:graphicData></a:graphic>
            </p:graphicFrame>"""
        )
        return wrapSlide(t.slideBg, sb.toString())
    }

    private fun buildTwoColumnSlideXml(t: DeckTheme, s: SlideSpec, slideNum: Int, total: Int): String {
        val sb = StringBuilder()
        sb.append(headerFooter(t, s.title, slideNum, total, nextId = 2))
        val items = s.bullets.take(10)
        val mid = (items.size + 1) / 2
        val left = items.take(mid)
        val right = items.drop(mid)
        sb.append(rectShape(10, 620000, 1480000, 5260000, 4440000, t.cardBg, geom = "roundRect", borderHex = t.cardBorder))
        sb.append(rectShape(11, 6312000, 1480000, 5260000, 4440000, t.cardBg, geom = "roundRect", borderHex = t.cardBorder))
        sb.append(textShape(12, 860000, 1740000, 4780000, 3960000, left.joinToString("") { para("▸  $it", 16, t.body, spaceAfterPt = 12, fontName = t.pptxBodyFont) }))
        sb.append(textShape(13, 6552000, 1740000, 4780000, 3960000, right.joinToString("") { para("▸  $it", 16, t.body, spaceAfterPt = 12, fontName = t.pptxBodyFont) }))
        return wrapSlide(t.slideBg, sb.toString())
    }

    private fun buildCardBulletsSlideXml(t: DeckTheme, s: SlideSpec, slideNum: Int, total: Int): String {
        val sb = StringBuilder()
        sb.append(headerFooter(t, s.title, slideNum, total, nextId = 2))
        sb.append(rectShape(10, 620000, 1480000, 10952000, 4460000, t.cardBg, geom = "roundRect", borderHex = t.cardBorder))
        val paras = buildString {
            if (s.subtitle.isNotBlank()) append(para(s.subtitle, 16, t.primary, bold = true, spaceAfterPt = 12, fontName = t.pptxHeadingFont))
            s.bullets.take(8).forEach { b -> append(para("▸  $b", 18, t.body, spaceAfterPt = 14, fontName = t.pptxBodyFont)) }
        }
        sb.append(textShape(11, 960000, 1800000, 10272000, 3920000, paras))
        return wrapSlide(t.slideBg, sb.toString())
    }

    private fun buildClosingSlideXml(t: DeckTheme, s: SlideSpec, slideNum: Int, total: Int): String {
        val sb = StringBuilder()
        sb.append(rectShape(2, 0, 0, 12192000, 120000, t.accent))
        sb.append(rectShape(3, -1000000, 3800000, 4600000, 4600000, t.primary, geom = "ellipse", alphaPct = 20))
        sb.append(rectShape(4, 9200000, -1000000, 4200000, 4200000, t.accent, geom = "ellipse", alphaPct = 20))
        sb.append(textShape(5, 1100000, 1800000, 9992000, 1400000, para(s.title, 40, t.coverTitle, bold = true, align = "ctr", fontName = t.pptxHeadingFont)))
        val body = s.bullets.take(5).joinToString("") { para(it, 18, t.coverSub, align = "ctr", spaceAfterPt = 10, fontName = t.pptxBodyFont) }
        if (body.isNotBlank()) sb.append(textShape(6, 1500000, 3400000, 9192000, 1900000, body))
        sb.append(textShape(7, 1500000, 5880000, 9192000, 400000, para("Aura Chat · Slide $slideNum of $total", 11, t.accent, align = "ctr", fontName = t.pptxBodyFont)))
        return wrapSlide(t.coverBg, sb.toString())
    }

    // -----------------------------------------------------------------------
    // 3. REAL DOCX (Valid OOXML ZIP Word Document with theme font pairing)
    // -----------------------------------------------------------------------
    private fun writeDocx(file: File, title: String, content: String) {
        ZipOutputStream(FileOutputStream(file)).use { zip ->
            fun put(name: String, xml: String) {
                zip.putNextEntry(ZipEntry(name))
                zip.write(xml.toByteArray(Charsets.UTF_8))
                zip.closeEntry()
            }
            put(
                "[Content_Types].xml",
                """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
                <Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
                  <Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
                  <Default Extension="xml" ContentType="application/xml"/>
                  <Override PartName="/word/document.xml" ContentType="application/vnd.openxmlformats-officedocument.wordprocessingml.document.main+xml"/>
                </Types>""".trimIndent()
            )
            put(
                "_rels/.rels",
                """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
                <Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
                  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="word/document.xml"/>
                </Relationships>""".trimIndent()
            )
            val paragraphs = buildString {
                append("""<w:p><w:r><w:rPr><w:rFonts w:ascii="Plus Jakarta Sans" w:hAnsi="Plus Jakarta Sans"/><w:b/><w:sz w:val="36"/><w:color w:val="2339AD"/></w:rPr><w:t>${escXml(title)}</w:t></w:r></w:p>""")
                content.lines().forEach { raw ->
                    val t = raw.trim()
                    if (t.isBlank() || t.startsWith("```") || t.startsWith("THEME:", true) || t.startsWith("IMAGE_QUERY:", true)) return@forEach
                    if (t.startsWith("#")) {
                        val h = t.dropWhile { it == '#' }.trim().replace("**", "")
                        append("""<w:p><w:r><w:rPr><w:rFonts w:ascii="Space Grotesk" w:hAnsi="Space Grotesk"/><w:b/><w:sz w:val="26"/><w:color w:val="0F172A"/></w:rPr><w:t>${escXml(h)}</w:t></w:r></w:p>""")
                    } else {
                        val clean = t.replace("**", "").replace("`", "")
                        append("""<w:p><w:r><w:rPr><w:rFonts w:ascii="Plus Jakarta Sans" w:hAnsi="Plus Jakarta Sans"/></w:rPr><w:t xml:space="preserve">${escXml(clean)}</w:t></w:r></w:p>""")
                    }
                }
            }
            put(
                "word/document.xml",
                """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
                <w:document xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main">
                  <w:body>$paragraphs<w:sectPr/></w:body>
                </w:document>""".trimIndent()
            )
        }
    }

    // -----------------------------------------------------------------------
    // 4. REAL CSV (RFC-4180 from Markdown table or raw lines)
    // -----------------------------------------------------------------------
    private fun writeCsv(file: File, content: String) {
        val tableLines = content.lines().map { it.trim() }.filter { it.startsWith("|") && it.endsWith("|") && !it.contains("---") }
        val csv = if (tableLines.isNotEmpty()) {
            tableLines.joinToString("\n") { line ->
                splitMdRow(line).joinToString(",") { cell ->
                    val c = cell.replace("**", "").replace("\"", "\"\"")
                    if (c.contains(",") || c.contains("\"") || c.contains("\n")) "\"$c\"" else c
                }
            }
        } else {
            content.trim()
        }
        file.writeText(csv, Charsets.UTF_8)
    }

    private fun splitMdRow(line: String): List<String> =
        line.trim().removePrefix("|").removeSuffix("|").split("|").map { it.trim() }

    private fun wrapText(text: String, paint: Paint, maxWidth: Float): List<String> {
        if (text.isBlank()) return emptyList()
        val safeWidth = maxWidth.coerceAtLeast(36f)
        val rawWords = text.split(Regex("""\s+""")).filter { it.isNotEmpty() }
        val words = mutableListOf<String>()
        for (rawWord in rawWords) {
            if (paint.measureText(rawWord) <= safeWidth) {
                words += rawWord
            } else {
                var start = 0
                while (start < rawWord.length) {
                    val count = paint.breakText(rawWord, start, rawWord.length, true, safeWidth, null)
                        .coerceAtLeast(1)
                    words += rawWord.substring(start, start + count)
                    start += count
                }
            }
        }
        val out = mutableListOf<String>()
        var current = StringBuilder()
        for (word in words) {
            val candidate = if (current.isEmpty()) word else "$current $word"
            if (paint.measureText(candidate) <= safeWidth) {
                current = StringBuilder(candidate)
            } else {
                if (current.isNotEmpty()) out += current.toString()
                current = StringBuilder(word)
            }
        }
        if (current.isNotEmpty()) out += current.toString()
        return out
    }

    private fun escXml(s: String): String = s
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace("\"", "&quot;")
        .replace("'", "&apos;")
}
