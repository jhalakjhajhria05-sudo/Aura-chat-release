package com.example.core

import com.example.data.ChatMessageUiModel
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class LocalUsageMetrics(
    val threadCount: Int = 0,
    val messageCount: Int = 0,
    val userMessages: Int = 0,
    val assistantMessages: Int = 0,
    val totalWords: Int = 0,
    val estimatedTokens: Long = 0L,
    val avgLatencyMs: Long = 0L,
    val egressBytesSent: Long = 0L,
    val piiRedactedTotal: Int = 0
)

/**
 * Sovereign Local Data Portability & Telemetry Engine.
 * Converts real chat history stored in SQLite into genuine openable PDF, Markdown, JSON,
 * or TXT files inside `aura_workspace/exports/` with zero cloud round-trips.
 */
object ChatPortabilityEngine {

    fun exportThread(
        workspace: LocalWorkspaceManager,
        threadTitle: String,
        messages: List<ChatMessageUiModel>,
        rawFormat: String
    ): Result<ExportedDocument> {
        val fmt = rawFormat.lowercase(Locale.ROOT).trim().removePrefix(".")
        val dateFmt = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault())
        val stamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date())
        val slug = threadTitle
            .replace(Regex("""[^a-zA-Z0-9_\-]"""), "_")
            .trim('_')
            .take(28)
            .ifBlank { "aura_chat" }

        if (fmt == "json") {
            return runCatching {
                val exportDir = File(workspace.workspaceDir, "exports").apply { mkdirs() }
                val fileName = "${slug}_$stamp.json"
                val outFile = File(exportDir, fileName)
                val arr = JSONArray()
                messages.forEach { m ->
                    arr.put(
                        JSONObject().apply {
                            put("role", m.role)
                            put("content", m.content)
                            put("createdAt", m.createdAt)
                            put("engineUsed", m.engineUsed.orEmpty())
                            put("latencyMs", m.latencyMs)
                            if (!m.thoughtSummary.isNullOrBlank()) put("thought", m.thoughtSummary)
                        }
                    )
                }
                val root = JSONObject().apply {
                    put("title", threadTitle)
                    put("exportedAt", System.currentTimeMillis())
                    put("messageCount", messages.size)
                    put("messages", arr)
                }
                val bytes = root.toString(2).toByteArray(Charsets.UTF_8)
                outFile.writeBytes(bytes)
                ExportedDocument(
                    relativePath = "exports/$fileName",
                    file = outFile,
                    format = "json",
                    sizeBytes = outFile.length(),
                    mimeType = "application/json"
                )
            }
        }

        val markdown = buildString {
            appendLine("# $threadTitle")
            appendLine("Exported locally from Aura on ${dateFmt.format(Date())} · ${messages.size} messages")
            appendLine()
            messages.forEach { msg ->
                val speaker = if (msg.role == "user") "You" else "Aura"
                val meta = buildList {
                    add(dateFmt.format(Date(msg.createdAt)))
                    if (msg.role != "user" && !msg.engineUsed.isNullOrBlank()) add(msg.engineUsed)
                    if (msg.latencyMs > 0) add("${msg.latencyMs} ms")
                }.joinToString(" · ")
                appendLine("## $speaker ($meta)")
                appendLine(msg.content.trim())
                if (!msg.thoughtSummary.isNullOrBlank()) {
                    appendLine()
                    appendLine("> Reasoning Trace: ${msg.thoughtSummary.replace("\n", " ").take(420)}")
                }
                appendLine()
                appendLine("---")
                appendLine()
            }
        }.trim()

        return DocumentExportEngine.createDocument(
            workspace = workspace,
            rawFileName = "${slug}_$stamp",
            rawFormat = if (fmt in setOf("pdf", "md", "txt")) fmt else "md",
            title = threadTitle,
            content = markdown
        )
    }

    fun computeMetrics(
        threadCount: Int,
        messages: List<ChatMessageUiModel>,
        egressSummary: EgressSummary
    ): LocalUsageMetrics {
        val totalWords = messages.sumOf { msg ->
            msg.content.trim().split(Regex("""\s+""")).count { it.isNotBlank() }
        }
        val totalChars = messages.sumOf { it.content.length.toLong() }
        val latencies = messages.filter { it.role != "user" && it.latencyMs > 0 }.map { it.latencyMs }
        val avgLatency = if (latencies.isNotEmpty()) latencies.average().toLong() else 0L
        return LocalUsageMetrics(
            threadCount = threadCount,
            messageCount = messages.size,
            userMessages = messages.count { it.role == "user" },
            assistantMessages = messages.count { it.role != "user" },
            totalWords = totalWords,
            estimatedTokens = (totalChars + 3L) / 4L,
            avgLatencyMs = avgLatency,
            egressBytesSent = egressSummary.totalBytes,
            piiRedactedTotal = egressSummary.totalRedacted
        )
    }
}
