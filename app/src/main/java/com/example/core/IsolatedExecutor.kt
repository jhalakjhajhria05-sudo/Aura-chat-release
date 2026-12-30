package com.example.core

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.AlarmClock
import android.provider.Settings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Isolated Android-Only Executor: contains ZERO AI logic.
 * Accepts ONLY ApprovedAction instances issued by GuardEngine.
 */
class IsolatedExecutor(
    private val context: Context,
    private val workspace: LocalWorkspaceManager,
    private val terminalEngine: AuraTerminalEngine? = null,
    private val connectorsManager: AuraConnectorsManager? = null,
    private val sarvamToolsEngine: SarvamToolsEngine? = null,
    private val egressAudit: EgressAuditEngine? = null,
    private val onTerminalOutput: ((command: String, result: CommandExecutionResult) -> Unit)? = null,
    private val codeVerifier: (suspend (fileName: String, format: String, draftCode: String, title: String) -> String)? = null
) {
    suspend fun execute(approved: ApprovedAction): ExecutionResult = when (val action = approved.action) {
        is AgentAction.FileOp -> withContext(Dispatchers.IO) { workspace.executeFileOp(action) }
        is AgentAction.OpenApp -> withContext(Dispatchers.Main) { launchAndroidApp(action.appName) }
        is AgentAction.OpenUrl -> withContext(Dispatchers.Main) { openUrl(action.url) }
        is AgentAction.OpenSetting -> withContext(Dispatchers.Main) { openSetting(action.setting) }
        is AgentAction.CopyText -> withContext(Dispatchers.Main) { copyText(action.text) }
        is AgentAction.ShareText -> withContext(Dispatchers.Main) { shareText(action.text, action.title) }
        is AgentAction.SetTimer -> withContext(Dispatchers.Main) { setTimer(action.seconds, action.label) }
        is AgentAction.CreateAlarm -> withContext(Dispatchers.Main) { createAlarm(action.hour, action.minute, action.label) }
        is AgentAction.InspectScreen -> withContext(Dispatchers.Main) {
            if (!action.appName.isNullOrBlank()) {
                InstalledAppsHelper.launchApp(context, action.appName).fold(
                    onSuccess = { ExecutionResult(ExecutionStatus.DONE, "Launched $it for Screen Vision.") },
                    onFailure = { ExecutionResult(ExecutionStatus.ERROR, it.localizedMessage ?: "Could not launch ${action.appName}.") }
                )
            } else {
                ExecutionResult(ExecutionStatus.DONE, "Prepared current screen for Firebase Vision.")
            }
        }
        is AgentAction.ControlUi -> ExecutionResult(
            ExecutionStatus.DONE,
            "Handed off UI Control task: ${action.goal}"
        )
        is AgentAction.RunCommand -> {
            val engine = terminalEngine ?: return@execute ExecutionResult(ExecutionStatus.ERROR, "Terminal engine unavailable.")
            val res = engine.run(action.command)
            onTerminalOutput?.invoke(action.command, res)
            ExecutionResult(
                status = if (res.isError) ExecutionStatus.ERROR else ExecutionStatus.DONE,
                output = res.output.ifBlank { "(exit ${res.exitCode})" }
            )
        }
        is AgentAction.ConnectorOp -> {
            val manager = connectorsManager ?: return@execute ExecutionResult(ExecutionStatus.ERROR, "Connectors manager unavailable.")
            val res = manager.executeAction(action.connectorId, action.action, action.payloadJson)
            ExecutionResult(
                status = if (res.success) ExecutionStatus.DONE else ExecutionStatus.ERROR,
                output = buildString {
                    appendLine(res.summary)
                    if (res.rawOutput.isNotBlank()) append(res.rawOutput.take(4000))
                }.trim()
            )
        }
        is AgentAction.SarvamTool -> {
            val engine = sarvamToolsEngine ?: return@execute ExecutionResult(ExecutionStatus.ERROR, "Sarvam tools engine unavailable.")
            val res = engine.execute(action.toolId, action.input, action.targetLang, action.mode)
            ExecutionResult(
                status = if (res.success) ExecutionStatus.DONE else ExecutionStatus.ERROR,
                output = res.output.take(4000)
            )
        }
        is AgentAction.CreateDocument -> withContext(Dispatchers.IO) {
            val isCode = DocumentExportEngine.isCodeFormat(action.format)
            val finalContent = if (isCode && codeVerifier != null) {
                codeVerifier.invoke(action.fileName, action.format, action.content, action.title)
            } else {
                action.content
            }
            DocumentExportEngine.createDocumentWithMedia(
                workspace = workspace,
                egressAudit = egressAudit,
                rawFileName = action.fileName,
                rawFormat = action.format,
                title = action.title,
                content = finalContent,
                userImagePaths = action.imagePaths,
                context = context,
                minPages = action.minPages
            ).fold(
                onSuccess = { doc ->
                    val kb = ((doc.sizeBytes + 512L) / 1024L).coerceAtLeast(1L)
                    val pgNote = if (doc.pageCount > 0) " · ${doc.pageCount} ${if (doc.format == "pptx") "slides" else "pages"}" else ""
                    val imgNote = if (doc.embeddedImageCount > 0) " · ${doc.embeddedImageCount} embedded photo(s)" else ""
                    val codeBadge = if (isCode) " · verified" else ""
                    ExecutionResult(
                        status = ExecutionStatus.DONE,
                        output = "Created real ${doc.format.uppercase()} file: ${doc.relativePath} ($kb KB$pgNote$imgNote$codeBadge). Tap Open below or open ⋮ → View Export Files."
                    )
                },
                onFailure = { err ->
                    ExecutionResult(
                        status = ExecutionStatus.ERROR,
                        output = "Failed to generate ${action.format.uppercase()} file: ${err.localizedMessage ?: "unknown error"}"
                    )
                }
            )
        }
    }

    suspend fun undo(undoMeta: UndoMetadata): Result<String> = withContext(Dispatchers.IO) {
        workspace.undo(undoMeta)
    }

    private fun launchAndroidApp(appName: String): ExecutionResult =
        InstalledAppsHelper.launchApp(context, appName).fold(
            onSuccess = { label -> ExecutionResult(ExecutionStatus.DONE, "Launched $label") },
            onFailure = { err -> ExecutionResult(ExecutionStatus.ERROR, err.localizedMessage ?: "Failed to open $appName.") }
        )

    private fun openUrl(url: String): ExecutionResult = try {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
        ExecutionResult(ExecutionStatus.DONE, "Opened $url")
    } catch (e: Exception) {
        ExecutionResult(ExecutionStatus.ERROR, "No browser available for $url (${e.localizedMessage})")
    }

    private fun openSetting(setting: DeviceSettingType): ExecutionResult {
        val action = when (setting) {
            DeviceSettingType.WIFI -> Settings.ACTION_WIFI_SETTINGS
            DeviceSettingType.BLUETOOTH -> Settings.ACTION_BLUETOOTH_SETTINGS
            DeviceSettingType.DISPLAY -> Settings.ACTION_DISPLAY_SETTINGS
            DeviceSettingType.SOUND -> Settings.ACTION_SOUND_SETTINGS
            DeviceSettingType.BATTERY -> Settings.ACTION_BATTERY_SAVER_SETTINGS
            DeviceSettingType.STORAGE -> Settings.ACTION_INTERNAL_STORAGE_SETTINGS
            DeviceSettingType.APPS -> Settings.ACTION_APPLICATION_SETTINGS
            DeviceSettingType.GENERAL -> Settings.ACTION_SETTINGS
        }
        return try {
            val intent = Intent(action).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
            ExecutionResult(ExecutionStatus.DONE, "Opened Android ${setting.label} settings.")
        } catch (e: Exception) {
            ExecutionResult(ExecutionStatus.ERROR, "Could not open ${setting.label} settings.")
        }
    }

    private fun copyText(text: String): ExecutionResult = try {
        val cb = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cb.setPrimaryClip(ClipData.newPlainText("Aura Agent", text))
        ExecutionResult(ExecutionStatus.DONE, "Copied ${text.length} character(s) to clipboard.")
    } catch (e: Exception) {
        ExecutionResult(ExecutionStatus.ERROR, "Failed to copy text.")
    }

    private fun shareText(text: String, title: String?): ExecutionResult = try {
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, text)
            if (!title.isNullOrBlank()) putExtra(Intent.EXTRA_SUBJECT, title)
        }
        val chooser = Intent.createChooser(send, title ?: "Share from Aura Agent")
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(chooser)
        ExecutionResult(ExecutionStatus.DONE, "Opened Android share sheet.")
    } catch (e: Exception) {
        ExecutionResult(ExecutionStatus.ERROR, "Failed to open share sheet.")
    }

    private fun setTimer(seconds: Int, label: String?): ExecutionResult = try {
        val intent = Intent(AlarmClock.ACTION_SET_TIMER).apply {
            putExtra(AlarmClock.EXTRA_LENGTH, seconds.coerceAtLeast(1))
            if (!label.isNullOrBlank()) putExtra(AlarmClock.EXTRA_MESSAGE, label)
            putExtra(AlarmClock.EXTRA_SKIP_UI, false)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
        ExecutionResult(ExecutionStatus.DONE, "Requested ${seconds}s timer in Clock app.")
    } catch (e: Exception) {
        ExecutionResult(ExecutionStatus.ERROR, "No Clock app handled timer intent.")
    }

    private fun createAlarm(hour: Int, minute: Int, label: String?): ExecutionResult = try {
        val intent = Intent(AlarmClock.ACTION_SET_ALARM).apply {
            putExtra(AlarmClock.EXTRA_HOUR, hour.coerceIn(0, 23))
            putExtra(AlarmClock.EXTRA_MINUTES, minute.coerceIn(0, 59))
            if (!label.isNullOrBlank()) putExtra(AlarmClock.EXTRA_MESSAGE, label)
            putExtra(AlarmClock.EXTRA_SKIP_UI, false)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
        val hh = hour.coerceIn(0, 23).toString().padStart(2, '0')
        val mm = minute.coerceIn(0, 59).toString().padStart(2, '0')
        ExecutionResult(ExecutionStatus.DONE, "Requested alarm for $hh:$mm in Clock app.")
    } catch (e: Exception) {
        ExecutionResult(ExecutionStatus.ERROR, "No Clock app handled alarm intent.")
    }
}
