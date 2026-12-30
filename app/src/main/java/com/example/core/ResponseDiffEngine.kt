package com.example.core

enum class DiffLineKind {
    SAME,
    REMOVED,
    ADDED
}

data class ResponseDiffLine(
    val kind: DiffLineKind,
    val lineNoA: Int?,
    val lineNoB: Int?,
    val text: String
)

data class NumberDriftReport(
    val removedNumbers: List<String>,
    val addedNumbers: List<String>
) {
    val hasDrift: Boolean get() = removedNumbers.isNotEmpty() || addedNumbers.isNotEmpty()
}

data class ResponseDiffResult(
    val lines: List<ResponseDiffLine>,
    val addedCount: Int,
    val removedCount: Int,
    val unchangedCount: Int,
    val similarityPercent: Int,
    val wordDelta: Int,
    val numberDrift: NumberDriftReport
)

/**
 * 100% on-device Git-style response diff & numeric drift detector.
 * Zero network calls. Helps users catch subtle factual changes, hallucinated figures,
 * or dropped details when comparing two AI replies or prompt drafts.
 */
object ResponseDiffEngine {

    private val NUMBER_TOKEN_REGEX = Regex(
        """(?:₹|\$|€|£)?\b\d[\d,]*(?:\.\d+)?%?(?:\s?(?:k|K|M|B|L|Cr|ms|s|MB|GB|KB))?\b"""
    )

    fun compare(original: String, revised: String): ResponseDiffResult {
        val aLines = if (original.isEmpty()) emptyList() else original.lines()
        val bLines = if (revised.isEmpty()) emptyList() else revised.lines()

        val lcsLines = computeLcsDiff(aLines, bLines)
        val added = lcsLines.count { it.kind == DiffLineKind.ADDED }
        val removed = lcsLines.count { it.kind == DiffLineKind.REMOVED }
        val same = lcsLines.count { it.kind == DiffLineKind.SAME }

        val wordsA = countWords(original)
        val wordsB = countWords(revised)
        val similarity = computeTokenSimilarity(original, revised)

        val numsA = extractNumbers(original)
        val numsB = extractNumbers(revised)
        val removedNums = subtractMultiset(numsA, numsB)
        val addedNums = subtractMultiset(numsB, numsA)

        return ResponseDiffResult(
            lines = lcsLines,
            addedCount = added,
            removedCount = removed,
            unchangedCount = same,
            similarityPercent = similarity,
            wordDelta = wordsB - wordsA,
            numberDrift = NumberDriftReport(
                removedNumbers = removedNums.take(12),
                addedNumbers = addedNums.take(12)
            )
        )
    }

    private fun computeLcsDiff(a: List<String>, b: List<String>): List<ResponseDiffLine> {
        val n = a.size
        val m = b.size

        // Guard against huge inputs in mobile memory by falling back to index diff above 260 lines
        if (n * m > 67_600) {
            return fallbackDiff(a, b)
        }

        val dp = Array(n + 1) { IntArray(m + 1) }
        for (i in n - 1 downTo 0) {
            for (j in m - 1 downTo 0) {
                dp[i][j] = if (a[i] == b[j]) {
                    1 + dp[i + 1][j + 1]
                } else {
                    maxOf(dp[i + 1][j], dp[i][j + 1])
                }
            }
        }

        val out = mutableListOf<ResponseDiffLine>()
        var i = 0
        var j = 0
        while (i < n && j < m) {
            when {
                a[i] == b[j] -> {
                    out += ResponseDiffLine(DiffLineKind.SAME, i + 1, j + 1, a[i])
                    i++
                    j++
                }
                dp[i + 1][j] >= dp[i][j + 1] -> {
                    out += ResponseDiffLine(DiffLineKind.REMOVED, i + 1, null, a[i])
                    i++
                }
                else -> {
                    out += ResponseDiffLine(DiffLineKind.ADDED, null, j + 1, b[j])
                    j++
                }
            }
        }
        while (i < n) {
            out += ResponseDiffLine(DiffLineKind.REMOVED, i + 1, null, a[i])
            i++
        }
        while (j < m) {
            out += ResponseDiffLine(DiffLineKind.ADDED, null, j + 1, b[j])
            j++
        }
        return out
    }

    private fun fallbackDiff(a: List<String>, b: List<String>): List<ResponseDiffLine> {
        val out = mutableListOf<ResponseDiffLine>()
        val max = maxOf(a.size, b.size)
        for (idx in 0 until max) {
            val la = a.getOrNull(idx)
            val lb = b.getOrNull(idx)
            when {
                la == lb && la != null -> out += ResponseDiffLine(DiffLineKind.SAME, idx + 1, idx + 1, la)
                la != null && lb != null -> {
                    out += ResponseDiffLine(DiffLineKind.REMOVED, idx + 1, null, la)
                    out += ResponseDiffLine(DiffLineKind.ADDED, null, idx + 1, lb)
                }
                la != null -> out += ResponseDiffLine(DiffLineKind.REMOVED, idx + 1, null, la)
                lb != null -> out += ResponseDiffLine(DiffLineKind.ADDED, null, idx + 1, lb)
            }
        }
        return out
    }

    private fun countWords(text: String): Int =
        text.trim().split(Regex("""\s+""")).count { it.isNotBlank() }

    private fun computeTokenSimilarity(a: String, b: String): Int {
        if (a.isBlank() && b.isBlank()) return 100
        if (a.isBlank() || b.isBlank()) return 0
        val tokensA = a.lowercase().split(Regex("""[^\p{L}\p{N}]+""")).filter { it.isNotBlank() }.toSet()
        val tokensB = b.lowercase().split(Regex("""[^\p{L}\p{N}]+""")).filter { it.isNotBlank() }.toSet()
        if (tokensA.isEmpty() && tokensB.isEmpty()) return 100
        val union = tokensA.union(tokensB).size
        val intersect = tokensA.intersect(tokensB).size
        return ((intersect.toDouble() / union.toDouble()) * 100.0).toInt().coerceIn(0, 100)
    }

    private fun extractNumbers(text: String): List<String> =
        NUMBER_TOKEN_REGEX.findAll(text).map { it.value.trim() }.filter { it.isNotEmpty() }.toList()

    private fun subtractMultiset(source: List<String>, remove: List<String>): List<String> {
        val counts = remove.groupingBy { it }.eachCount().toMutableMap()
        val diff = mutableListOf<String>()
        source.forEach { item ->
            val rem = counts[item] ?: 0
            if (rem > 0) {
                counts[item] = rem - 1
            } else {
                diff += item
            }
        }
        return diff.distinct()
    }
}
