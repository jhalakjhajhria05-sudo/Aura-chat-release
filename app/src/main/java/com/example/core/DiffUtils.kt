package com.example.core

object DiffUtils {
    fun unifiedDiff(
        path: String,
        before: String?,
        after: String?
    ): String {
        val label = path.ifBlank { "file" }
        val oldLines = before?.lines().orEmpty()
        val newLines = after?.lines().orEmpty()

        val sb = StringBuilder()
        sb.appendLine("--- before/$label")
        sb.appendLine("+++ after/$label")

        if (before == null && after != null) {
            newLines.forEach { sb.appendLine("+ $it") }
            return sb.toString().trimEnd()
        }
        if (before != null && after == null) {
            oldLines.forEach { sb.appendLine("- $it") }
            return sb.toString().trimEnd()
        }
        if (before == after) {
            sb.appendLine("  (no content change)")
            return sb.toString().trimEnd()
        }

        val maxLen = maxOf(oldLines.size, newLines.size)
        for (i in 0 until maxLen) {
            val oldLine = oldLines.getOrNull(i)
            val newLine = newLines.getOrNull(i)
            when {
                oldLine == newLine -> {
                    if (oldLine != null) sb.appendLine("  $oldLine")
                }
                oldLine != null && newLine != null -> {
                    sb.appendLine("- $oldLine")
                    sb.appendLine("+ $newLine")
                }
                oldLine != null -> sb.appendLine("- $oldLine")
                newLine != null -> sb.appendLine("+ $newLine")
            }
        }
        return sb.toString().trimEnd()
    }

    fun renameDiff(oldPath: String, newPath: String): String =
        buildString {
            appendLine("--- before/$oldPath")
            appendLine("+++ after/$newPath")
            appendLine("- path: $oldPath")
            append("+ path: $newPath")
        }
}
