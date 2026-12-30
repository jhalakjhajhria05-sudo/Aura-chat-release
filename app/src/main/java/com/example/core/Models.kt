package com.example.core

import com.example.ui.theme.ThemePreference
import org.json.JSONArray
import org.json.JSONObject

enum class EngineMode(val label: String, val subtitle: String) {
    FIREBASE("Firebase AI Logic", "Powered by Gemini Flash-Lite via App Check"),
    OFFLINE_PARSER("Offline Shortcuts", "Instant zero-network Android rules")
}

enum class ReasoningEffort(val label: String) {
    FAST("Fast"),
    THINK("Reason")
}

enum class RiskLevel(val label: String) {
    LOW("LOW"),
    MEDIUM("MEDIUM"),
    HIGH("HIGH")
}

enum class ApprovalStatus(val label: String) {
    AUTO_APPROVED("Auto-approved"),
    PENDING_USER("Needs approval"),
    USER_APPROVED("Approved"),
    USER_SKIPPED("Skipped"),
    POLICY_BLOCKED("Blocked")
}

enum class ExecutionStatus(val label: String) {
    PENDING("Pending"),
    RUNNING("Running"),
    DONE("Done"),
    SKIPPED("Skipped"),
    BLOCKED("Blocked"),
    ERROR("Error"),
    UNDONE("Undone")
}

enum class FileOperation(val wireName: String) {
    READ("read"),
    WRITE("write"),
    APPEND("append"),
    DELETE("delete"),
    MOVE("move"),
    COPY("copy"),
    RENAME("rename"),
    LIST("list"),
    MKDIR("mkdir"),
    SEARCH("search");

    companion object {
        fun fromWire(value: String): FileOperation =
            entries.firstOrNull { it.wireName.equals(value.trim(), ignoreCase = true) } ?: LIST
    }
}

enum class DeviceSettingType(val wireName: String, val label: String) {
    GENERAL("general", "Settings"),
    WIFI("wifi", "Wi-Fi"),
    BLUETOOTH("bluetooth", "Bluetooth"),
    DISPLAY("display", "Display"),
    SOUND("sound", "Sound"),
    BATTERY("battery", "Battery"),
    STORAGE("storage", "Storage"),
    APPS("apps", "Apps");

    companion object {
        fun fromWire(value: String): DeviceSettingType =
            entries.firstOrNull { it.wireName.equals(value.trim(), ignoreCase = true) } ?: GENERAL
    }
}

/**
 * Strictly Android-only action schema. Zero desktop/shell execution primitives.
 */
sealed interface AgentAction {
    val typeName: String

    fun summary(): String
    fun toJsonObject(): JSONObject
    fun toPrettyJson(): String = toJsonObject().toString(2)

    data class FileOp(
        val operation: FileOperation,
        val path: String,
        val destination: String? = null,
        val content: String? = null,
        val query: String? = null
    ) : AgentAction {
        override val typeName = "file_op"
        override fun summary(): String = when (operation) {
            FileOperation.READ -> "Read $path"
            FileOperation.WRITE -> "Write $path"
            FileOperation.APPEND -> "Append to $path"
            FileOperation.DELETE -> "Delete $path"
            FileOperation.MOVE -> "Move $path -> ${destination ?: "?"}"
            FileOperation.COPY -> "Copy $path -> ${destination ?: "?"}"
            FileOperation.RENAME -> "Rename $path -> ${destination ?: "?"}"
            FileOperation.LIST -> "List ${path.ifBlank { "workspace root" }}"
            FileOperation.MKDIR -> "Create folder $path"
            FileOperation.SEARCH -> "Search '${query.orEmpty()}' in ${path.ifBlank { "workspace" }}"
        }

        override fun toJsonObject(): JSONObject = JSONObject().apply {
            put("type", typeName)
            put("operation", operation.wireName)
            put("path", path)
            if (!destination.isNullOrBlank()) put("destination", destination)
            if (content != null) put("content", content)
            if (!query.isNullOrBlank()) put("query", query)
        }
    }

    data class OpenApp(
        val appName: String
    ) : AgentAction {
        override val typeName = "open_app"
        override fun summary(): String = "Open $appName"

        override fun toJsonObject(): JSONObject = JSONObject().apply {
            put("type", typeName)
            put("app_name", appName)
        }
    }

    data class OpenUrl(
        val url: String
    ) : AgentAction {
        override val typeName = "open_url"
        override fun summary(): String = "Open link $url"

        override fun toJsonObject(): JSONObject = JSONObject().apply {
            put("type", typeName)
            put("url", url)
        }
    }

    data class OpenSetting(
        val setting: DeviceSettingType
    ) : AgentAction {
        override val typeName = "open_setting"
        override fun summary(): String = "Open ${setting.label} settings"

        override fun toJsonObject(): JSONObject = JSONObject().apply {
            put("type", typeName)
            put("setting", setting.wireName)
        }
    }

    data class CopyText(
        val text: String
    ) : AgentAction {
        override val typeName = "copy_text"
        override fun summary(): String = "Copy text: \"${text.take(40)}\""

        override fun toJsonObject(): JSONObject = JSONObject().apply {
            put("type", typeName)
            put("text", text)
        }
    }

    data class ShareText(
        val text: String,
        val title: String? = null
    ) : AgentAction {
        override val typeName = "share_text"
        override fun summary(): String =
            if (!title.isNullOrBlank()) "Share \"$title\"" else "Share text via Android sheet"

        override fun toJsonObject(): JSONObject = JSONObject().apply {
            put("type", typeName)
            put("text", text)
            if (!title.isNullOrBlank()) put("title", title)
        }
    }

    data class SetTimer(
        val seconds: Int,
        val label: String? = null
    ) : AgentAction {
        override val typeName = "set_timer"
        override fun summary(): String {
            val mins = seconds / 60
            val secs = seconds % 60
            val duration = if (mins > 0 && secs == 0) "$mins min" else if (mins > 0) "${mins}m ${secs}s" else "${secs}s"
            return if (!label.isNullOrBlank()) "Set $duration timer \"$label\"" else "Set $duration timer"
        }

        override fun toJsonObject(): JSONObject = JSONObject().apply {
            put("type", typeName)
            put("seconds", seconds)
            if (!label.isNullOrBlank()) put("label", label)
        }
    }

    data class CreateAlarm(
        val hour: Int,
        val minute: Int,
        val label: String? = null
    ) : AgentAction {
        override val typeName = "create_alarm"
        override fun summary(): String {
            val hh = hour.coerceIn(0, 23).toString().padStart(2, '0')
            val mm = minute.coerceIn(0, 59).toString().padStart(2, '0')
            return if (!label.isNullOrBlank()) "Set alarm $hh:$mm \"$label\"" else "Set alarm for $hh:$mm"
        }

        override fun toJsonObject(): JSONObject = JSONObject().apply {
            put("type", typeName)
            put("hour", hour.coerceIn(0, 23))
            put("minute", minute.coerceIn(0, 59))
            if (!label.isNullOrBlank()) put("label", label)
        }
    }

    data class InspectScreen(
        val appName: String? = null,
        val question: String = "Describe what is visible on this screen and highlight key details or actions."
    ) : AgentAction {
        override val typeName = "inspect_screen"
        override fun summary(): String =
            if (!appName.isNullOrBlank()) "Open $appName & read screen" else "Read current screen"

        override fun toJsonObject(): JSONObject = JSONObject().apply {
            put("type", typeName)
            if (!appName.isNullOrBlank()) put("app_name", appName)
            put("question", question)
        }
    }

    data class ControlUi(
        val goal: String,
        val appName: String? = null
    ) : AgentAction {
        override val typeName = "control_ui"
        override fun summary(): String =
            if (!appName.isNullOrBlank()) "Control $appName UI: ${goal.take(54)}" else "Control screen UI: ${goal.take(54)}"

        override fun toJsonObject(): JSONObject = JSONObject().apply {
            put("type", typeName)
            put("goal", goal)
            if (!appName.isNullOrBlank()) put("app_name", appName)
        }
    }

    data class RunCommand(
        val command: String
    ) : AgentAction {
        override val typeName = "run_command"
        override fun summary(): String = "Run CMD: ${command.take(58)}"

        override fun toJsonObject(): JSONObject = JSONObject().apply {
            put("type", typeName)
            put("command", command)
        }
    }

    data class ConnectorOp(
        val connectorId: String,
        val action: String,
        val payloadJson: String = "{}"
    ) : AgentAction {
        override val typeName = "connector_op"
        override fun summary(): String = "Connector $connectorId · $action"

        override fun toJsonObject(): JSONObject = JSONObject().apply {
            put("type", typeName)
            put("connector_id", connectorId)
            put("connector_action", action)
            if (payloadJson.isNotBlank()) put("payload_json", payloadJson)
        }
    }

    data class SarvamTool(
        val toolId: String,
        val input: String,
        val targetLang: String? = null,
        val mode: String? = null
    ) : AgentAction {
        override val typeName = "sarvam_tool"
        override fun summary(): String = "Sarvam Tool: $toolId" +
            if (!targetLang.isNullOrBlank()) " ($targetLang)" else ""

        override fun toJsonObject(): JSONObject = JSONObject().apply {
            put("type", typeName)
            put("tool_id", toolId)
            put("input", input)
            if (!targetLang.isNullOrBlank()) put("target_lang", targetLang)
            if (!mode.isNullOrBlank()) put("mode", mode)
        }
    }

    data class CreateDocument(
        val fileName: String,
        val format: String,
        val title: String,
        val content: String,
        val imagePaths: List<String> = emptyList(),
        val minPages: Int = DocumentExportEngine.DEFAULT_MIN_PAGES
    ) : AgentAction {
        override val typeName = "create_doc"
        private val cleanExt: String
            get() = format.lowercase().trim().removePrefix(".").let {
                when (it) {
                    "ppt", "powerpoint", "slides" -> "pptx"
                    "doc", "word" -> "docx"
                    "excel", "sheet", "spreadsheet" -> "csv"
                    "pdf", "pptx", "docx", "csv", "md", "txt" -> it
                    else -> "pdf"
                }
            }

        override fun summary(): String = "Create ${fileName.substringBeforeLast('.')}.$cleanExt (${cleanExt.uppercase()})"

        override fun toJsonObject(): JSONObject = JSONObject().apply {
            put("type", typeName)
            put("file_name", fileName)
            put("format", cleanExt)
            put("doc_title", title)
            put("content", content)
            put("min_pages", minPages)
            if (imagePaths.isNotEmpty()) {
                val arr = JSONArray()
                imagePaths.forEach { arr.put(it) }
                put("image_paths", arr)
            }
        }
    }

    companion object {
        fun fromJsonObject(obj: JSONObject): AgentAction? {
            return when (obj.optString("type").trim().lowercase()) {
                "file_op" -> {
                    val op = FileOperation.fromWire(obj.optString("operation", "list"))
                    val path = obj.optString("path", "").trim()
                    val dest = obj.optString("destination").takeIf { it.isNotBlank() && it != "null" }
                    val content = if (obj.has("content") && !obj.isNull("content")) obj.optString("content") else null
                    val query = obj.optString("query").takeIf { it.isNotBlank() && it != "null" }
                    FileOp(op, path, dest, content, query)
                }

                "open_app" -> {
                    val name = obj.optString("app_name").ifBlank { obj.optString("appName") }.trim()
                    if (name.isBlank()) null else OpenApp(name)
                }

                "open_url" -> {
                    val raw = obj.optString("url").trim()
                    if (raw.isBlank()) null else OpenUrl(if (raw.startsWith("http")) raw else "https://$raw")
                }

                "open_setting" -> {
                    val setting = DeviceSettingType.fromWire(obj.optString("setting", "general"))
                    OpenSetting(setting)
                }

                "copy_text" -> {
                    val text = obj.optString("text")
                    if (text.isBlank()) null else CopyText(text)
                }

                "share_text" -> {
                    val text = obj.optString("text")
                    val title = obj.optString("title").takeIf { it.isNotBlank() && it != "null" }
                    if (text.isBlank()) null else ShareText(text, title)
                }

                "set_timer" -> {
                    val seconds = obj.optInt("seconds", 0).coerceAtLeast(1)
                    val label = obj.optString("label").takeIf { it.isNotBlank() && it != "null" }
                    SetTimer(seconds, label)
                }

                "create_alarm" -> {
                    val hour = obj.optInt("hour", 7).coerceIn(0, 23)
                    val minute = obj.optInt("minute", 0).coerceIn(0, 59)
                    val label = obj.optString("label").takeIf { it.isNotBlank() && it != "null" }
                    CreateAlarm(hour, minute, label)
                }

                "inspect_screen" -> {
                    val appName = obj.optString("app_name").ifBlank { obj.optString("appName") }
                        .takeIf { it.isNotBlank() && it != "null" }
                    val question = obj.optString("question")
                        .ifBlank { "Describe what is visible on this screen and highlight key details or actions." }
                    InspectScreen(appName = appName, question = question)
                }

                "control_ui" -> {
                    val appName = obj.optString("app_name").ifBlank { obj.optString("appName") }
                        .takeIf { it.isNotBlank() && it != "null" }
                    val goal = obj.optString("goal").ifBlank { obj.optString("task") }.trim()
                    if (goal.isBlank()) null else ControlUi(goal = goal, appName = appName)
                }

                "run_command" -> {
                    val cmd = obj.optString("command").ifBlank { obj.optString("cmd") }.trim()
                    if (cmd.isBlank()) null else RunCommand(cmd)
                }

                "connector_op" -> {
                    val cid = obj.optString("connector_id").ifBlank { obj.optString("connector") }.trim()
                    val act = obj.optString("connector_action").ifBlank { obj.optString("action", "list") }.trim()
                    val rawPayloadObj = obj.optJSONObject("payload_json") ?: obj.optJSONObject("payload")
                    val payload = when {
                        rawPayloadObj != null -> rawPayloadObj.toString()
                        else -> {
                            val str = obj.optString("payload_json").ifBlank { obj.optString("payload") }.trim()
                            if (str.isNotBlank() && str != "null" && str != "{}") {
                                str
                            } else {
                                // Fallback: capture top-level email/action keys if the LLM omitted payload_json wrapper
                                val fallback = JSONObject()
                                listOf(
                                    "to", "recipient", "email", "to_email", "recipient_email",
                                    "cc", "bcc", "subject", "title", "body", "text", "message", "content",
                                    "message_id", "thread_id", "in_reply_to", "query", "id", "name",
                                    "start", "end", "description", "location", "spreadsheet_id", "range"
                                ).forEach { k ->
                                    if (obj.has(k) && !obj.isNull(k)) {
                                        val v = obj.optString(k).trim()
                                        if (v.isNotBlank()) fallback.put(k, v)
                                    }
                                }
                                fallback.toString()
                            }
                        }
                    }
                    if (cid.isBlank()) null else ConnectorOp(cid, act, payload)
                }

                "sarvam_tool" -> {
                    val tid = obj.optString("tool_id").ifBlank { obj.optString("tool") }.trim()
                    val input = obj.optString("input").ifBlank { obj.optString("text") }.trim()
                    val lang = obj.optString("target_lang").takeIf { it.isNotBlank() && it != "null" }
                    val mode = obj.optString("mode").takeIf { it.isNotBlank() && it != "null" }
                    if (tid.isBlank()) null else SarvamTool(tid, input, lang, mode)
                }

                "create_doc" -> {
                    val fmt = obj.optString("format").ifBlank { "pdf" }.trim().lowercase()
                    val title = obj.optString("doc_title")
                        .ifBlank { obj.optString("title") }
                        .ifBlank { "Aura Document" }
                        .trim()
                    val fileName = obj.optString("file_name")
                        .ifBlank { obj.optString("filename") }
                        .ifBlank { obj.optString("path") }
                        .ifBlank { title.replace(Regex("""[^a-zA-Z0-9_\-]"""), "_").take(36) }
                        .trim()
                    val content = obj.optString("content").ifBlank { obj.optString("text") }
                    val imgs = mutableListOf<String>()
                    obj.optJSONArray("image_paths")?.let { arr ->
                        for (i in 0 until arr.length()) {
                            arr.optString(i).takeIf { it.isNotBlank() }?.let { imgs += it }
                        }
                    }
                    val minPages = obj.optInt("min_pages", DocumentExportEngine.DEFAULT_MIN_PAGES).coerceIn(1, 30)
                    if (content.isBlank()) null else CreateDocument(fileName, fmt, title, content, imgs, minPages)
                }

                else -> null
            }
        }
    }
}

/**
 * Unified 2026 LLM + agentic turn output with reasoning trace and latency.
 */
data class AgentTurnResponse(
    val reply: String,
    val thought: String,
    val engineUsed: String,
    val latencyMs: Long = 0L,
    val actions: List<AgentAction>,
    val topicTitle: String? = null,
    val followUps: List<String> = emptyList(),
    val sources: List<WebSource> = emptyList()
) {
    companion object {
        fun fromJson(
            rawJson: String,
            engineUsed: String,
            latencyMs: Long = 0L,
            sources: List<WebSource> = emptyList()
        ): AgentTurnResponse {
            val trimmed = rawJson.trim()
                .removePrefix("```json")
                .removePrefix("```")
                .removeSuffix("```")
                .trim()
            val start = trimmed.indexOf('{')
            val end = trimmed.lastIndexOf('}')
            val slice = if (start >= 0 && end > start) trimmed.substring(start, end + 1) else trimmed

            val obj = runCatching { JSONObject(slice) }.getOrNull()
                ?: return AgentTurnResponse(
                    reply = rawJson.trim(),
                    thought = "",
                    engineUsed = engineUsed,
                    latencyMs = latencyMs,
                    actions = emptyList(),
                    sources = sources
                )

            val reply = obj.optString("reply", "").ifBlank {
                obj.optString("thought", "Done.")
            }
            val thought = obj.optString("thought", "")
            val topicTitle = obj.optString("topic_title", "")
                .trim()
                .takeIf { it.isNotBlank() && it != "null" }
            val followUpsArr = obj.optJSONArray("follow_ups") ?: JSONArray()
            val followUps = buildList {
                for (i in 0 until followUpsArr.length()) {
                    val q = followUpsArr.optString(i, "").trim()
                    if (q.isNotBlank()) add(q.take(64))
                }
            }.take(3)
            val actionsArr = obj.optJSONArray("actions") ?: JSONArray()
            val actions = buildList {
                for (i in 0 until actionsArr.length()) {
                    val item = actionsArr.optJSONObject(i) ?: continue
                    AgentAction.fromJsonObject(item)?.let(::add)
                }
            }
            return AgentTurnResponse(
                reply = reply,
                thought = thought,
                engineUsed = engineUsed,
                latencyMs = latencyMs,
                actions = actions,
                topicTitle = topicTitle,
                followUps = followUps,
                sources = sources
            )
        }
    }
}

data class ChatTurnContext(
    val role: String,
    val content: String
)

data class GuardVerdict(
    val riskLevel: RiskLevel,
    val blocked: Boolean,
    val reason: String,
    val status: ApprovalStatus
)

class ApprovedAction internal constructor(
    val stepIndex: Int,
    val action: AgentAction,
    val verdict: GuardVerdict
)

data class UndoMetadata(
    val operation: String,
    val originalPath: String,
    val destinationPath: String? = null,
    val backupFileName: String? = null,
    val existedBefore: Boolean = false
) {
    fun toJson(): String = JSONObject().apply {
        put("operation", operation)
        put("originalPath", originalPath)
        if (!destinationPath.isNullOrBlank()) put("destinationPath", destinationPath)
        if (!backupFileName.isNullOrBlank()) put("backupFileName", backupFileName)
        put("existedBefore", existedBefore)
    }.toString()

    companion object {
        fun fromJson(json: String?): UndoMetadata? {
            if (json.isNullOrBlank()) return null
            return try {
                val obj = JSONObject(json)
                UndoMetadata(
                    operation = obj.getString("operation"),
                    originalPath = obj.getString("originalPath"),
                    destinationPath = obj.optString("destinationPath").takeIf { it.isNotBlank() },
                    backupFileName = obj.optString("backupFileName").takeIf { it.isNotBlank() },
                    existedBefore = obj.optBoolean("existedBefore", false)
                )
            } catch (_: Exception) {
                null
            }
        }
    }
}

data class ExecutionResult(
    val status: ExecutionStatus,
    val output: String,
    val diffText: String? = null,
    val undoMetadata: UndoMetadata? = null
)

data class StepUiModel(
    val id: Long = 0,
    val stepIndex: Int,
    val action: AgentAction,
    val actionJson: String,
    val verdict: GuardVerdict,
    val executionStatus: ExecutionStatus = ExecutionStatus.PENDING,
    val output: String? = null,
    val diffText: String? = null,
    val undoMetadata: UndoMetadata? = null,
    val isReversible: Boolean = false,
    val isUndone: Boolean = false
)

data class WorkspaceFile(
    val relativePath: String,
    val name: String,
    val isDirectory: Boolean,
    val sizeBytes: Long,
    val modifiedAt: Long,
    val matchedSnippet: String? = null
)

data class AgentSettings(
    val engineMode: EngineMode = EngineMode.FIREBASE,
    val reasoningEffort: ReasoningEffort = ReasoningEffort.FAST,
    val themePreference: ThemePreference = ThemePreference.LIGHT,
    val webSearchDefault: Boolean = false,
    val autoApproveLow: Boolean = true,
    val autoApproveMedium: Boolean = false,
    val customBlockedPaths: String = "",
    val customBlockedKeywords: String = ""
) {
    fun extraBlockedPathsList(): List<String> =
        customBlockedPaths.split(",", "\n").map { it.trim() }.filter { it.isNotEmpty() }

    fun extraBlockedKeywordsList(): List<String> =
        customBlockedKeywords.split(",", "\n").map { it.trim().lowercase() }.filter { it.isNotEmpty() }
}

data class UiControlStepDecision(
    val thought: String,
    val actionType: String,
    val elementIndex: Int? = null,
    val x: Int? = null,
    val y: Int? = null,
    val text: String? = null,
    val submit: Boolean = false,
    val direction: String? = null,
    val appName: String? = null,
    val summary: String = ""
) {
    fun toUiAction(): UiControlStepAction? = when (actionType.trim().lowercase()) {
        "click_element" -> elementIndex?.let { UiControlStepAction.ClickElement(it) }
            ?: if (x != null && y != null) UiControlStepAction.Tap(x, y) else null
        "tap" -> if (x != null && y != null) UiControlStepAction.Tap(x, y) else null
        "long_press" -> if (x != null && y != null) UiControlStepAction.LongPress(x, y) else null
        "type_text" -> text?.let { UiControlStepAction.TypeText(elementIndex, it, submit) }
        "scroll" -> UiControlStepAction.Scroll(direction?.ifBlank { "down" } ?: "down")
        "open_app" -> appName?.takeIf { it.isNotBlank() }?.let { UiControlStepAction.OpenApp(it) }
        "back" -> UiControlStepAction.Back
        "home" -> UiControlStepAction.Home
        "recents" -> UiControlStepAction.Recents
        "wait" -> UiControlStepAction.Wait(1200L)
        else -> null
    }

    companion object {
        fun fromJson(rawJson: String): UiControlStepDecision? {
            val trimmed = rawJson.trim()
                .removePrefix("```json")
                .removePrefix("```")
                .removeSuffix("```")
                .trim()
            val start = trimmed.indexOf('{')
            val end = trimmed.lastIndexOf('}')
            val slice = if (start >= 0 && end > start) trimmed.substring(start, end + 1) else trimmed
            val obj = runCatching { JSONObject(slice) }.getOrNull() ?: return null

            val actionType = obj.optString("action_type", "").trim().lowercase()
            if (actionType.isBlank()) return null

            return UiControlStepDecision(
                thought = obj.optString("thought", "").trim(),
                actionType = actionType,
                elementIndex = if (obj.has("element_index") && !obj.isNull("element_index")) obj.optInt("element_index") else null,
                x = if (obj.has("x") && !obj.isNull("x")) obj.optInt("x") else null,
                y = if (obj.has("y") && !obj.isNull("y")) obj.optInt("y") else null,
                text = obj.optString("text").takeIf { it.isNotBlank() && it != "null" },
                submit = obj.optBoolean("submit", false),
                direction = obj.optString("direction").takeIf { it.isNotBlank() && it != "null" },
                appName = obj.optString("app_name").takeIf { it.isNotBlank() && it != "null" },
                summary = obj.optString("summary", "").trim()
            )
        }
    }
}
