package com.example.core

import android.app.ActivityManager
import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID

data class LearnedShortcut(
    val id: String,
    val triggerPhrase: String,
    val responseOrCommand: String,
    val hitCount: Int = 0,
    val lastUsedAt: Long = System.currentTimeMillis()
)

data class OfflineOptimizerStats(
    val shortcutCount: Int,
    val indexedKeywordCount: Int,
    val recordedPromptsCount: Int,
    val memoryFileBytes: Long,
    val availableRamMb: Long,
    val lastOptimizedAt: Long,
    val healthLabel: String
)

data class OptimizationReport(
    val removedDuplicates: Int,
    val prunedStaleEntries: Int,
    val rebuiltKeywords: Int,
    val freedBytes: Long,
    val completedAt: Long = System.currentTimeMillis()
)

/**
 * Adaptive Offline Memory & Local Self-Optimizer.
 * Learns custom offline phrase → reply/command shortcuts and tracks local prompt
 * keyword frequencies strictly on-device (`noBackupFilesDir`). Provides a real
 * "Optimize & Self-Heal" maintenance pass that deduplicates, prunes stale logs,
 * and rebuilds the keyword lookup index with zero cloud calls.
 */
class OfflineSelfOptimizer(
    private val context: Context
) {
    private val storeFile = File(context.noBackupFilesDir, "aura_adaptive_memory.json")

    @Synchronized
    fun loadShortcuts(): List<LearnedShortcut> {
        val obj = readStore()
        val arr = obj.optJSONArray("shortcuts") ?: return emptyList()
        return buildList {
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val trigger = o.optString("trigger").trim()
                val body = o.optString("body").trim()
                if (trigger.isNotBlank() && body.isNotBlank()) {
                    add(
                        LearnedShortcut(
                            id = o.optString("id", UUID.randomUUID().toString()),
                            triggerPhrase = trigger,
                            responseOrCommand = body,
                            hitCount = o.optInt("hits", 0),
                            lastUsedAt = o.optLong("lastUsed", 0L)
                        )
                    )
                }
            }
        }.sortedWith(compareByDescending<LearnedShortcut> { it.hitCount }.thenByDescending { it.lastUsedAt })
    }

    @Synchronized
    fun addShortcut(triggerPhrase: String, responseOrCommand: String): LearnedShortcut {
        val cleanTrigger = triggerPhrase.trim()
        val cleanBody = responseOrCommand.trim()
        val obj = readStore()
        val arr = obj.optJSONArray("shortcuts") ?: JSONArray()
        val shortcut = LearnedShortcut(
            id = UUID.randomUUID().toString(),
            triggerPhrase = cleanTrigger,
            responseOrCommand = cleanBody,
            hitCount = 0,
            lastUsedAt = System.currentTimeMillis()
        )
        arr.put(
            JSONObject()
                .put("id", shortcut.id)
                .put("trigger", shortcut.triggerPhrase)
                .put("body", shortcut.responseOrCommand)
                .put("hits", 0)
                .put("lastUsed", shortcut.lastUsedAt)
        )
        obj.put("shortcuts", arr)
        rebuildKeywordIndex(obj)
        writeStore(obj)
        return shortcut
    }

    @Synchronized
    fun deleteShortcut(id: String) {
        val obj = readStore()
        val arr = obj.optJSONArray("shortcuts") ?: return
        val next = JSONArray()
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            if (o.optString("id") != id) next.put(o)
        }
        obj.put("shortcuts", next)
        rebuildKeywordIndex(obj)
        writeStore(obj)
    }

    @Synchronized
    fun recordPrompt(prompt: String) {
        val clean = prompt.trim()
        if (clean.length < 3) return
        val obj = readStore()
        val hist = obj.optJSONArray("prompts") ?: JSONArray()
        hist.put(
            JSONObject()
                .put("text", clean.take(140))
                .put("ts", System.currentTimeMillis())
        )
        // Keep last 120 prompts locally
        val trimmed = JSONArray()
        val start = (hist.length() - 120).coerceAtLeast(0)
        for (i in start until hist.length()) trimmed.put(hist.get(i))
        obj.put("prompts", trimmed)
        rebuildKeywordIndex(obj)
        writeStore(obj)
    }

    @Synchronized
    fun matchOfflineShortcut(prompt: String): LearnedShortcut? {
        val q = prompt.trim().lowercase()
        if (q.isBlank()) return null
        val obj = readStore()
        val arr = obj.optJSONArray("shortcuts") ?: return null
        var bestIdx = -1
        var bestScore = 0.0
        val qTokens = tokenize(q)

        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val trig = o.optString("trigger").lowercase()
            if (trig == q) {
                bestIdx = i
                bestScore = 100.0
                break
            }
            val tTokens = tokenize(trig)
            if (tTokens.isEmpty()) continue
            val overlap = qTokens.intersect(tTokens).size
            val ratio = overlap.toDouble() / tTokens.size.toDouble()
            if (overlap > 0 && ratio >= 0.6 && ratio > bestScore) {
                bestScore = ratio
                bestIdx = i
            }
        }
        if (bestIdx < 0) return null
        val matched = arr.getJSONObject(bestIdx)
        val newHits = matched.optInt("hits", 0) + 1
        val now = System.currentTimeMillis()
        matched.put("hits", newHits).put("lastUsed", now)
        writeStore(obj)
        return LearnedShortcut(
            id = matched.optString("id"),
            triggerPhrase = matched.optString("trigger"),
            responseOrCommand = matched.optString("body"),
            hitCount = newHits,
            lastUsedAt = now
        )
    }

    @Synchronized
    fun optimizeAndSelfHeal(): OptimizationReport {
        val beforeBytes = if (storeFile.exists()) storeFile.length() else 0L
        val obj = readStore()

        // 1. Deduplicate shortcuts (case-insensitive trigger)
        val arr = obj.optJSONArray("shortcuts") ?: JSONArray()
        val seen = mutableSetOf<String>()
        val cleanShortcuts = JSONArray()
        var removedDupes = 0
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val key = o.optString("trigger").trim().lowercase()
            if (key.isBlank() || !seen.add(key)) {
                removedDupes++
            } else {
                cleanShortcuts.put(o)
            }
        }
        obj.put("shortcuts", cleanShortcuts)

        // 2. Prune prompt entries older than 30 days
        val cutoff = System.currentTimeMillis() - (30L * 24L * 60L * 60L * 1000L)
        val prompts = obj.optJSONArray("prompts") ?: JSONArray()
        val keptPrompts = JSONArray()
        var pruned = 0
        for (i in 0 until prompts.length()) {
            val o = prompts.optJSONObject(i) ?: continue
            if (o.optLong("ts", 0L) >= cutoff) keptPrompts.put(o) else pruned++
        }
        obj.put("prompts", keptPrompts)

        // 3. Rebuild lightweight TF keyword index
        val kwCount = rebuildKeywordIndex(obj)
        val now = System.currentTimeMillis()
        obj.put("lastOptimizedAt", now)
        writeStore(obj)

        val afterBytes = if (storeFile.exists()) storeFile.length() else 0L
        return OptimizationReport(
            removedDuplicates = removedDupes,
            prunedStaleEntries = pruned,
            rebuiltKeywords = kwCount,
            freedBytes = (beforeBytes - afterBytes).coerceAtLeast(0L),
            completedAt = now
        )
    }

    fun getStats(): OfflineOptimizerStats {
        val obj = readStore()
        val shortcuts = obj.optJSONArray("shortcuts")?.length() ?: 0
        val keywords = obj.optJSONObject("keywords")?.length() ?: 0
        val prompts = obj.optJSONArray("prompts")?.length() ?: 0
        val lastOpt = obj.optLong("lastOptimizedAt", 0L)
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        val mi = ActivityManager.MemoryInfo()
        am?.getMemoryInfo(mi)
        val availMb = mi.availMem / (1024L * 1024L)
        val health = when {
            lastOpt == 0L -> "Needs First Index"
            availMb < 350L -> "Low RAM"
            else -> "Optimized"
        }
        return OfflineOptimizerStats(
            shortcutCount = shortcuts,
            indexedKeywordCount = keywords,
            recordedPromptsCount = prompts,
            memoryFileBytes = if (storeFile.exists()) storeFile.length() else 0L,
            availableRamMb = availMb,
            lastOptimizedAt = lastOpt,
            healthLabel = health
        )
    }

    private fun rebuildKeywordIndex(obj: JSONObject): Int {
        val counts = mutableMapOf<String, Int>()
        val prompts = obj.optJSONArray("prompts") ?: JSONArray()
        for (i in 0 until prompts.length()) {
            val text = prompts.optJSONObject(i)?.optString("text").orEmpty()
            tokenize(text).forEach { w -> counts[w] = (counts[w] ?: 0) + 1 }
        }
        val shortcuts = obj.optJSONArray("shortcuts") ?: JSONArray()
        for (i in 0 until shortcuts.length()) {
            val text = shortcuts.optJSONObject(i)?.optString("trigger").orEmpty()
            tokenize(text).forEach { w -> counts[w] = (counts[w] ?: 0) + 2 }
        }
        val kwObj = JSONObject()
        counts.entries.sortedByDescending { it.value }.take(200).forEach { (k, v) ->
            kwObj.put(k, v)
        }
        obj.put("keywords", kwObj)
        return kwObj.length()
    }

    private fun tokenize(text: String): Set<String> =
        text.lowercase()
            .split(Regex("""[^a-z0-9\u0900-\u097F]+"""))
            .filter { it.length >= 3 && it !in STOP_WORDS }
            .toSet()

    private fun readStore(): JSONObject = runCatching {
        if (!storeFile.exists()) JSONObject() else JSONObject(storeFile.readText(Charsets.UTF_8))
    }.getOrElse { JSONObject() }

    private fun writeStore(obj: JSONObject) {
        runCatching { storeFile.writeText(obj.toString(), Charsets.UTF_8) }
    }

    companion object {
        private val STOP_WORDS = setOf(
            "the", "and", "for", "with", "this", "that", "from", "have", "what", "when", "where", "your", "into", "mera", "meri", "mere", "karo", "kya", "hai"
        )
    }
}
