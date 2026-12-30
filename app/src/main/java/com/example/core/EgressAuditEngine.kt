package com.example.core

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

data class EgressEntry(
    val id: String,
    val timestamp: Long,
    val service: String,
    val host: String,
    val bytesSent: Int,
    val estimatedTokens: Int,
    val redactedCount: Int,
    val sha256: String,
    val blocked: Boolean,
    val preview: String
)

data class EgressSummary(
    val totalRequests: Int = 0,
    val blockedCount: Int = 0,
    val totalBytes: Long = 0L,
    val totalTokensEst: Long = 0L,
    val totalRedacted: Int = 0,
    val airGapEnabled: Boolean = false
)

/**
 * Real Zero-Telemetry Egress Firewall & Air-Gap Ledger.
 *
 * Tracks every outbound AI, Web Search, and Connector payload made inside Aura with
 * exact UTF-8 byte size, estimated tokens, PII redactions, destination host, and SHA-256 hash.
 * Stored strictly inside `noBackupFilesDir` (never synced to Google Cloud Auto Backup).
 * When Air-Gap Mode is enabled, outbound AI, Web, and Connector calls are hard-blocked locally.
 */
class EgressAuditEngine(context: Context) {

    private val prefs = context.getSharedPreferences("aura_sovereign_prefs", Context.MODE_PRIVATE)
    private val ledgerFile = File(context.noBackupFilesDir, "egress_audit_ledger.json")
    private val maxEntries = 200

    private val _entries = MutableStateFlow<List<EgressEntry>>(emptyList())
    val entries: StateFlow<List<EgressEntry>> = _entries.asStateFlow()

    private val _airGapEnabled = MutableStateFlow(prefs.getBoolean(KEY_AIR_GAP, false))
    val airGapEnabled: StateFlow<Boolean> = _airGapEnabled.asStateFlow()

    private val _summary = MutableStateFlow(EgressSummary(airGapEnabled = _airGapEnabled.value))
    val summary: StateFlow<EgressSummary> = _summary.asStateFlow()

    init {
        loadFromDisk()
    }

    fun isAirGapActive(): Boolean = _airGapEnabled.value

    fun setAirGap(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_AIR_GAP, enabled).apply()
        _airGapEnabled.value = enabled
        recomputeSummary()
    }

    fun record(
        service: String,
        host: String,
        payload: String,
        redactedCount: Int = 0,
        blocked: Boolean = false
    ) {
        val bytes = payload.toByteArray(Charsets.UTF_8)
        val hash = sha256Hex(bytes)
        val tokensEst = if (payload.isBlank()) 0 else ((payload.length + 3) / 4).coerceAtLeast(1)
        val cleanPreview = payload
            .replace(Regex("""\s+"""), " ")
            .trim()
            .take(140)
            .ifBlank { "(empty payload)" }

        val entry = EgressEntry(
            id = UUID.randomUUID().toString(),
            timestamp = System.currentTimeMillis(),
            service = service,
            host = host,
            bytesSent = if (blocked) 0 else bytes.size,
            estimatedTokens = if (blocked) 0 else tokensEst,
            redactedCount = redactedCount,
            sha256 = hash,
            blocked = blocked,
            preview = cleanPreview
        )

        synchronized(this) {
            val updated = (listOf(entry) + _entries.value).take(maxEntries)
            _entries.value = updated
            saveToDisk(updated)
            recomputeSummary()
        }
    }

    fun clearLedger() {
        synchronized(this) {
            _entries.value = emptyList()
            if (ledgerFile.exists()) ledgerFile.delete()
            recomputeSummary()
        }
    }

    fun exportAuditCsv(workspace: LocalWorkspaceManager): Result<ExportedDocument> {
        val fmt = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US)
        val sb = StringBuilder()
        sb.appendLine("| Timestamp | Service | Host | Status | Bytes | Est Tokens | PII Redacted | SHA-256 |")
        sb.appendLine("| --- | --- | --- | --- | --- | --- | --- | --- |")
        _entries.value.forEach { e ->
            val status = if (e.blocked) "BLOCKED" else "SENT"
            sb.appendLine(
                "| ${fmt.format(Date(e.timestamp))} | ${e.service.replace("|", "/")} | ${e.host} | $status | ${e.bytesSent} | ${e.estimatedTokens} | ${e.redactedCount} | ${e.sha256.take(16)} |"
            )
        }
        if (_entries.value.isEmpty()) {
            sb.appendLine("| - | No outbound traffic recorded | - | CLEAN | 0 | 0 | 0 | - |")
        }
        val stamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date())
        return DocumentExportEngine.createDocument(
            workspace = workspace,
            rawFileName = "aura_egress_audit_$stamp",
            rawFormat = "csv",
            title = "Aura Egress Firewall Audit",
            content = sb.toString()
        )
    }

    private fun recomputeSummary() {
        val list = _entries.value
        _summary.value = EgressSummary(
            totalRequests = list.count { !it.blocked },
            blockedCount = list.count { it.blocked },
            totalBytes = list.sumOf { it.bytesSent.toLong() },
            totalTokensEst = list.sumOf { it.estimatedTokens.toLong() },
            totalRedacted = list.sumOf { it.redactedCount },
            airGapEnabled = _airGapEnabled.value
        )
    }

    private fun loadFromDisk() {
        if (!ledgerFile.exists()) {
            recomputeSummary()
            return
        }
        val loaded = runCatching {
            val arr = JSONArray(ledgerFile.readText(Charsets.UTF_8))
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    add(
                        EgressEntry(
                            id = o.optString("id"),
                            timestamp = o.optLong("timestamp"),
                            service = o.optString("service"),
                            host = o.optString("host"),
                            bytesSent = o.optInt("bytesSent"),
                            estimatedTokens = o.optInt("estimatedTokens"),
                            redactedCount = o.optInt("redactedCount"),
                            sha256 = o.optString("sha256"),
                            blocked = o.optBoolean("blocked"),
                            preview = o.optString("preview")
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
        _entries.value = loaded
        recomputeSummary()
    }

    private fun saveToDisk(list: List<EgressEntry>) {
        runCatching {
            val arr = JSONArray()
            list.forEach { e ->
                arr.put(
                    JSONObject().apply {
                        put("id", e.id)
                        put("timestamp", e.timestamp)
                        put("service", e.service)
                        put("host", e.host)
                        put("bytesSent", e.bytesSent)
                        put("estimatedTokens", e.estimatedTokens)
                        put("redactedCount", e.redactedCount)
                        put("sha256", e.sha256)
                        put("blocked", e.blocked)
                        put("preview", e.preview)
                    }
                )
            }
            ledgerFile.writeText(arr.toString(), Charsets.UTF_8)
        }
    }

    private fun sha256Hex(bytes: ByteArray): String = runCatching {
        val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
        digest.joinToString("") { "%02x".format(it) }
    }.getOrDefault("unavailable")

    companion object {
        private const val KEY_AIR_GAP = "air_gap_kill_switch"
    }
}
