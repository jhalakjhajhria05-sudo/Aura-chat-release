package com.example.core

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.ClipData
import android.content.ClipboardManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Path
import android.graphics.Rect
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.util.DisplayMetrics
import android.util.Log
import android.view.Display
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.view.accessibility.AccessibilityWindowInfo
import androidx.annotation.RequiresApi
import androidx.core.app.NotificationCompat
import com.example.MainActivity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.coroutines.resume

private const val TAG = "AuraAccessibility"
private const val CONTROL_CHANNEL_ID = "aura_ui_control"
private const val CONTROL_NOTIF_ID = 4409
private const val MAX_UI_NODES = 120
private const val MAX_SCREENSHOT_DIM = 1024

data class AuraUiAutomationState(
    val isServiceConnected: Boolean = false,
    val isControlling: Boolean = false,
    val currentGoal: String = "",
    val currentStep: Int = 0,
    val maxSteps: Int = 0,
    val lastActionSummary: String = ""
)

data class UiNodeInfo(
    val index: Int,
    val className: String,
    val text: String,
    val contentDesc: String,
    val hintText: String,
    val resourceId: String,
    val bounds: Rect,
    val normCenterX: Int,
    val normCenterY: Int,
    val clickable: Boolean,
    val editable: Boolean,
    val scrollable: Boolean,
    val checked: Boolean?,
    val focused: Boolean
)

data class ScreenSnapshot(
    val packageName: String,
    val screenWidth: Int,
    val screenHeight: Int,
    val nodes: List<UiNodeInfo>,
    val nodeRefs: Map<Int, AccessibilityNodeInfo>,
    val bitmap: Bitmap?
) {
    fun formattedTreeText(): String = buildString {
        appendLine("Active App Package: ${packageName.ifBlank { "unknown" }} (${screenWidth}x${screenHeight})")
        if (nodes.isEmpty()) {
            appendLine("[No interactive accessibility nodes exposed — rely on screenshot coordinates (0..1000)]")
        } else {
            appendLine("Interactive & Visible UI Elements (tap coordinates are normalized 0..1000):")
            nodes.forEach { n ->
                val parts = mutableListOf<String>()
                parts += "[${n.index}] ${n.className}"
                if (n.text.isNotBlank()) parts += "text=\"${n.text.take(64)}\""
                if (n.contentDesc.isNotBlank()) parts += "desc=\"${n.contentDesc.take(64)}\""
                if (n.hintText.isNotBlank()) parts += "hint=\"${n.hintText.take(40)}\""
                if (n.resourceId.isNotBlank()) parts += "id=\"${n.resourceId}\""
                parts += "tap=(${n.normCenterX},${n.normCenterY})"
                val flags = buildList {
                    if (n.clickable) add("clickable")
                    if (n.editable) add("editable")
                    if (n.scrollable) add("scrollable")
                    if (n.focused) add("focused")
                    if (n.checked != null) add(if (n.checked) "checked=true" else "checked=false")
                }
                if (flags.isNotEmpty()) parts += flags.joinToString(",")
                appendLine(parts.joinToString(" | "))
            }
        }
    }
}

sealed interface UiControlStepAction {
    data class ClickElement(val index: Int) : UiControlStepAction
    data class Tap(val normX: Int, val normY: Int) : UiControlStepAction
    data class LongPress(val normX: Int, val normY: Int) : UiControlStepAction
    data class TypeText(val index: Int?, val text: String, val submit: Boolean) : UiControlStepAction
    data class Scroll(val direction: String) : UiControlStepAction
    data class OpenApp(val appName: String) : UiControlStepAction
    data object Back : UiControlStepAction
    data object Home : UiControlStepAction
    data object Recents : UiControlStepAction
    data class Wait(val ms: Long) : UiControlStepAction
}

object AuraAccessibilityBridge {
    private val _state = MutableStateFlow(AuraUiAutomationState())
    val state: StateFlow<AuraUiAutomationState> = _state.asStateFlow()

    private val _stopRequestedEvents = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    val stopRequestedEvents: SharedFlow<Unit> = _stopRequestedEvents.asSharedFlow()

    @Volatile
    internal var serviceInstance: AuraAccessibilityService? = null

    fun isServiceReady(): Boolean = serviceInstance != null

    fun isEnabledInSettings(context: Context): Boolean {
        if (serviceInstance != null) return true
        val expected = ComponentName(context, AuraAccessibilityService::class.java).flattenToString()
        val enabled = Settings.Secure.getString(
            context.contentResolver,
            Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
        ).orEmpty()
        return enabled.split(':').any { it.equals(expected, ignoreCase = true) }
    }

    fun openAccessibilitySettings(context: Context) {
        val intent = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
    }

    internal fun onServiceConnected(service: AuraAccessibilityService) {
        serviceInstance = service
        _state.value = _state.value.copy(isServiceConnected = true)
    }

    internal fun onServiceDisconnected() {
        serviceInstance = null
        _state.value = _state.value.copy(
            isServiceConnected = false,
            isControlling = false,
            lastActionSummary = ""
        )
    }

    fun updateAutomationProgress(
        context: Context,
        controlling: Boolean,
        goal: String = "",
        step: Int = 0,
        maxSteps: Int = 0,
        summary: String = ""
    ) {
        _state.value = _state.value.copy(
            isServiceConnected = serviceInstance != null,
            isControlling = controlling,
            currentGoal = goal,
            currentStep = step,
            maxSteps = maxSteps,
            lastActionSummary = summary
        )
        if (controlling) {
            showControlNotification(context, goal, step, maxSteps, summary)
        } else {
            cancelControlNotification(context)
        }
    }

    fun requestStopFromUser(context: Context) {
        cancelControlNotification(context)
        _state.value = _state.value.copy(
            isControlling = false,
            lastActionSummary = "Stopped by user"
        )
        _stopRequestedEvents.tryEmit(Unit)
    }

    fun disableControlService(context: Context): Boolean {
        cancelControlNotification(context)
        val service = serviceInstance
        serviceInstance = null
        _state.value = AuraUiAutomationState(
            isServiceConnected = false,
            isControlling = false,
            currentGoal = "",
            currentStep = 0,
            lastActionSummary = ""
        )
        _stopRequestedEvents.tryEmit(Unit)
        return if (service != null) {
            runCatching { service.disableSelf() }.isSuccess
        } else {
            false
        }
    }

    suspend fun waitForForegroundApp(
        selfPackage: String,
        targetPackage: String?,
        timeoutMs: Long = 4500L
    ): String {
        val started = System.currentTimeMillis()
        var lastPkg = ""
        while (System.currentTimeMillis() - started < timeoutMs) {
            val service = serviceInstance ?: break
            val pkg = withContext(Dispatchers.Main) {
                service.getForegroundPackage(excludePackage = selfPackage)
            }
            if (pkg.isNotBlank()) {
                lastPkg = pkg
                val matchedTarget = targetPackage.isNullOrBlank() || pkg == targetPackage
                val leftSelf = pkg != selfPackage && pkg != "com.android.systemui"
                if (matchedTarget && leftSelf) {
                    delay(450L)
                    return pkg
                }
            }
            delay(300L)
        }
        return lastPkg
    }

    suspend fun captureScreenshotOnly(): Bitmap? {
        val service = serviceInstance ?: return null
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val first = service.captureAccessibilityScreenshot()
            if (first != null) return first
            delay(750L)
            return service.captureAccessibilityScreenshot()
        }
        return null
    }

    suspend fun captureScreenSnapshot(excludePackage: String? = null): ScreenSnapshot? {
        val service = serviceInstance ?: return null
        val (screenW, screenH) = service.getScreenDimensions()

        var treeData = withContext(Dispatchers.Main) {
            service.extractUiTree(screenW, screenH, excludePackage = excludePackage)
        }
        // If the window just switched or is animating/loading, retry briefly up to 3 times.
        var retries = 0
        while (treeData.nodes.isEmpty() && retries < 3) {
            retries++
            delay(450L)
            treeData = withContext(Dispatchers.Main) {
                service.extractUiTree(screenW, screenH, excludePackage = excludePackage)
            }
        }

        var bitmap: Bitmap? = null
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            bitmap = service.captureAccessibilityScreenshot()
            if (bitmap == null) {
                delay(750L)
                bitmap = service.captureAccessibilityScreenshot()
            }
        }
        if (bitmap == null && ScreenCaptureBridge.state.value.isActive) {
            bitmap = ScreenCaptureBridge.captureLatestFrame(waitMs = 0L)
        }

        return ScreenSnapshot(
            packageName = treeData.packageName,
            screenWidth = screenW,
            screenHeight = screenH,
            nodes = treeData.nodes,
            nodeRefs = treeData.refs,
            bitmap = bitmap
        )
    }

    suspend fun performAction(
        action: UiControlStepAction,
        snapshot: ScreenSnapshot?
    ): Result<String> {
        val service = serviceInstance
            ?: return Result.failure(IllegalStateException("Aura UI Control Accessibility Service is not enabled."))

        val (screenW, screenH) = service.getScreenDimensions()

        return when (action) {
            is UiControlStepAction.ClickElement -> withContext(Dispatchers.Main) {
                val nodeInfo = snapshot?.nodes?.firstOrNull { it.index == action.index }
                val storedRef = snapshot?.nodeRefs?.get(action.index)
                // Always refresh cached node reference; Gemini round-trips take 0.5-3s and nodes go stale.
                val freshRef = when {
                    storedRef != null && runCatching { storedRef.refresh() }.getOrDefault(false) -> storedRef
                    nodeInfo != null -> findLiveNodeBySignature(service, nodeInfo)
                    else -> null
                }
                if (freshRef != null) {
                    val clicked = performClickWithParentFallback(freshRef)
                    if (clicked) {
                        val label = nodeInfo?.text?.ifBlank { nodeInfo.contentDesc }
                            ?.ifBlank { nodeInfo.className } ?: "#${action.index}"
                        return@withContext Result.success("Clicked [$label]")
                    }
                    // Try focusing + clicking bounds center if ACTION_CLICK returned false
                    val liveBounds = Rect().also { freshRef.getBoundsInScreen(it) }
                    if (liveBounds.width() > 4 && liveBounds.height() > 4) {
                        val ok = service.dispatchTapPx(liveBounds.exactCenterX(), liveBounds.exactCenterY())
                        if (ok) {
                            val label = nodeInfo?.text?.ifBlank { nodeInfo.contentDesc }
                                ?.ifBlank { nodeInfo.className } ?: "#${action.index}"
                            return@withContext Result.success("Tapped [$label]")
                        }
                    }
                }
                if (nodeInfo != null) {
                    val ok = service.dispatchTapPx(
                        nodeInfo.bounds.centerX().toFloat(),
                        nodeInfo.bounds.centerY().toFloat()
                    )
                    if (ok) {
                        val label = nodeInfo.text.ifBlank { nodeInfo.contentDesc }.ifBlank { nodeInfo.className }
                        Result.success("Tapped [$label]")
                    } else {
                        Result.failure(IllegalStateException("Failed tapping element #${action.index}"))
                    }
                } else {
                    Result.failure(IllegalStateException("Element #${action.index} no longer on screen."))
                }
            }

            is UiControlStepAction.Tap -> withContext(Dispatchers.Main) {
                val px = (action.normX.coerceIn(5, 995) / 1000f) * screenW
                val py = (action.normY.coerceIn(5, 995) / 1000f) * screenH
                val ok = service.dispatchTapPx(px, py)
                if (ok) Result.success("Tapped (${action.normX}, ${action.normY})")
                else Result.failure(IllegalStateException("Gesture tap rejected by OS."))
            }

            is UiControlStepAction.LongPress -> withContext(Dispatchers.Main) {
                val px = (action.normX.coerceIn(5, 995) / 1000f) * screenW
                val py = (action.normY.coerceIn(5, 995) / 1000f) * screenH
                val ok = service.dispatchLongPressPx(px, py)
                if (ok) Result.success("Long-pressed (${action.normX}, ${action.normY})")
                else Result.failure(IllegalStateException("Long-press gesture failed."))
            }

            is UiControlStepAction.TypeText -> {
                val targetInfo = action.index?.let { idx -> snapshot?.nodes?.firstOrNull { it.index == idx } }
                val storedNode = action.index?.let { idx -> snapshot?.nodeRefs?.get(idx) }

                withContext(Dispatchers.Main) {
                    val liveTarget = when {
                        storedNode != null && runCatching { storedNode.refresh() }.getOrDefault(false) -> storedNode
                        targetInfo != null -> findLiveNodeBySignature(service, targetInfo)
                        else -> null
                    }
                    if (liveTarget != null) {
                        val clicked = performClickWithParentFallback(liveTarget)
                        liveTarget.performAction(AccessibilityNodeInfo.ACTION_FOCUS)
                        if (!clicked && targetInfo != null) {
                            service.dispatchTapPx(targetInfo.bounds.centerX().toFloat(), targetInfo.bounds.centerY().toFloat())
                        }
                    } else if (targetInfo != null) {
                        service.dispatchTapPx(targetInfo.bounds.centerX().toFloat(), targetInfo.bounds.centerY().toFloat())
                    }
                }

                // Poll up to ~1s for a search/input EditText to appear & focus (apps like YouTube/Chrome spawn one after click).
                var editableNode: AccessibilityNodeInfo? = null
                repeat(4) { attempt ->
                    delay(if (attempt == 0) 320L else 220L)
                    editableNode = withContext(Dispatchers.Main) {
                        val allRoots = collectLiveRoots(service)
                        val refreshedPref = if (storedNode != null && runCatching { storedNode.refresh() }.getOrDefault(false)) {
                            storedNode
                        } else null
                        findEditableNode(refreshedPref, allRoots)
                    }
                    if (editableNode != null) return@repeat
                }

                withContext(Dispatchers.Main) {
                    val node = editableNode
                    if (node == null) {
                        return@withContext Result.failure<String>(
                            IllegalStateException("Could not find an editable text box. Try tapping the search icon or input field first.")
                        )
                    }

                    val args = Bundle().apply {
                        putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, action.text)
                    }
                    var typed = node.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)
                    if (!typed) {
                        node.performAction(AccessibilityNodeInfo.ACTION_FOCUS)
                        val cb = service.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        cb.setPrimaryClip(ClipData.newPlainText("Aura Input", action.text))
                        typed = node.performAction(AccessibilityNodeInfo.ACTION_PASTE)
                    }

                    if (!typed) {
                        return@withContext Result.failure<String>(
                            IllegalStateException("Input box did not accept text input.")
                        )
                    }

                    if (action.submit) {
                        var submitted = false
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                            submitted = node.performAction(
                                AccessibilityNodeInfo.AccessibilityAction.ACTION_IME_ENTER.id
                            )
                        }
                        if (!submitted) {
                            val roots = collectLiveRoots(service)
                            val submitBtn = roots.firstNotNullOfOrNull { findSubmitButton(it) }
                            submitted = submitBtn?.performAction(AccessibilityNodeInfo.ACTION_CLICK) == true
                        }
                    }

                    Result.success("Typed \"${action.text.take(40)}\"${if (action.submit) " & submitted" else ""}")
                }
            }

            is UiControlStepAction.Scroll -> withContext(Dispatchers.Main) {
                val (sx, sy, ex, ey) = when (action.direction.trim().lowercase()) {
                    "up" -> listOf(screenW * 0.5f, screenH * 0.28f, screenW * 0.5f, screenH * 0.78f)
                    "left" -> listOf(screenW * 0.22f, screenH * 0.5f, screenW * 0.82f, screenH * 0.5f)
                    "right" -> listOf(screenW * 0.82f, screenH * 0.5f, screenW * 0.22f, screenH * 0.5f)
                    else -> listOf(screenW * 0.5f, screenH * 0.76f, screenW * 0.5f, screenH * 0.26f)
                }
                val ok = service.dispatchSwipePx(sx, sy, ex, ey)
                if (ok) Result.success("Scrolled ${action.direction}")
                else Result.failure(IllegalStateException("Scroll gesture failed."))
            }

            is UiControlStepAction.OpenApp -> withContext(Dispatchers.Main) {
                val target = InstalledAppsHelper.resolveLaunchablePackage(service, action.appName)
                val currentPkg = service.getForegroundPackage(excludePackage = service.packageName)
                if (target != null && target.packageName == currentPkg) {
                    Result.success("${target.label} is already open on screen — perform the next tap/type/scroll action instead of reopening")
                } else {
                    InstalledAppsHelper.launchApp(service, action.appName).map { "Opened $it" }
                }
            }

            is UiControlStepAction.Back -> withContext(Dispatchers.Main) {
                val ok = service.performGlobalAction(AccessibilityService.GLOBAL_ACTION_BACK)
                if (ok) Result.success("Pressed Back") else Result.failure(IllegalStateException("Back action failed"))
            }

            is UiControlStepAction.Home -> withContext(Dispatchers.Main) {
                val ok = service.performGlobalAction(AccessibilityService.GLOBAL_ACTION_HOME)
                if (ok) Result.success("Went Home") else Result.failure(IllegalStateException("Home action failed"))
            }

            is UiControlStepAction.Recents -> withContext(Dispatchers.Main) {
                val ok = service.performGlobalAction(AccessibilityService.GLOBAL_ACTION_RECENTS)
                if (ok) Result.success("Opened Recents") else Result.failure(IllegalStateException("Recents action failed"))
            }

            is UiControlStepAction.Wait -> {
                delay(action.ms.coerceIn(200L, 4000L))
                Result.success("Waited ${action.ms}ms")
            }
        }
    }

    private fun collectLiveRoots(service: AuraAccessibilityService): List<AccessibilityNodeInfo> = buildList {
        service.rootInActiveWindow?.let(::add)
        service.windows?.forEach { win ->
            if (win.type == AccessibilityWindowInfo.TYPE_APPLICATION) {
                win.root?.let { root ->
                    if (none { it == root }) add(root)
                }
            }
        }
    }

    private fun findLiveNodeBySignature(
        service: AuraAccessibilityService,
        target: UiNodeInfo
    ): AccessibilityNodeInfo? {
        val roots = collectLiveRoots(service)
        val queue = ArrayDeque<AccessibilityNodeInfo>()
        roots.forEach(queue::addLast)
        var fallbackByBounds: AccessibilityNodeInfo? = null
        val rect = Rect()
        while (queue.isNotEmpty()) {
            val node = queue.removeFirst()
            if (node.isVisibleToUser) {
                val text = node.text?.toString()?.trim().orEmpty()
                val desc = node.contentDescription?.toString()?.trim().orEmpty()
                val resId = node.viewIdResourceName?.substringAfterLast('/')?.trim().orEmpty()
                val matchesText = target.text.isNotBlank() && text.equals(target.text, ignoreCase = true)
                val matchesDesc = target.contentDesc.isNotBlank() && desc.equals(target.contentDesc, ignoreCase = true)
                val matchesId = target.resourceId.isNotBlank() && resId.equals(target.resourceId, ignoreCase = true)
                if ((matchesText || matchesDesc) && (matchesId || target.resourceId.isBlank())) {
                    return node
                }
                if (fallbackByBounds == null && (matchesId || (target.clickable && node.isClickable))) {
                    node.getBoundsInScreen(rect)
                    val dx = kotlin.math.abs(rect.centerX() - target.bounds.centerX())
                    val dy = kotlin.math.abs(rect.centerY() - target.bounds.centerY())
                    if (dx <= 28 && dy <= 28) fallbackByBounds = node
                }
            }
            for (i in 0 until node.childCount) {
                node.getChild(i)?.let(queue::addLast)
            }
        }
        return fallbackByBounds
    }

    private fun performClickWithParentFallback(node: AccessibilityNodeInfo): Boolean {
        var current: AccessibilityNodeInfo? = node
        repeat(5) {
            val cur = current ?: return false
            val supportsClick = cur.isClickable ||
                cur.actionList.any { it.id == AccessibilityNodeInfo.ACTION_CLICK }
            if (supportsClick && cur.performAction(AccessibilityNodeInfo.ACTION_CLICK)) {
                return true
            }
            current = cur.parent
        }
        return false
    }

    private fun findEditableNode(
        preferred: AccessibilityNodeInfo?,
        roots: List<AccessibilityNodeInfo>
    ): AccessibilityNodeInfo? {
        if (preferred != null && preferred.isEditable) return preferred
        var firstEditable: AccessibilityNodeInfo? = null
        val queue = ArrayDeque<AccessibilityNodeInfo>()
        roots.forEach(queue::addLast)
        while (queue.isNotEmpty()) {
            val node = queue.removeFirst()
            if (node.isVisibleToUser && (node.isEditable || node.className?.toString()?.contains("EditText", true) == true)) {
                if (node.isFocused) return node
                if (firstEditable == null) firstEditable = node
            }
            for (i in 0 until node.childCount) {
                node.getChild(i)?.let(queue::addLast)
            }
        }
        return firstEditable
    }

    private fun findSubmitButton(root: AccessibilityNodeInfo?): AccessibilityNodeInfo? {
        if (root == null) return null
        val keywords = listOf("search", "send", "go", "submit", "done", "next")
        val queue = ArrayDeque<AccessibilityNodeInfo>()
        queue.add(root)
        while (queue.isNotEmpty()) {
            val node = queue.removeFirst()
            if (node.isClickable && node.isVisibleToUser) {
                val combined = "${node.text?.toString().orEmpty()} ${node.contentDescription?.toString().orEmpty()} ${node.viewIdResourceName.orEmpty()}".lowercase()
                if (keywords.any { it in combined }) return node
            }
            for (i in 0 until node.childCount) {
                node.getChild(i)?.let(queue::addLast)
            }
        }
        return null
    }

    private fun showControlNotification(
        context: Context,
        goal: String,
        step: Int,
        maxSteps: Int,
        summary: String
    ) {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val ch = NotificationChannel(
                CONTROL_CHANNEL_ID,
                "Aura UI Control",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Active status and Stop control while Aura operates the screen."
            }
            nm.createNotificationChannel(ch)
        }

        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val openPi = PendingIntent.getActivity(
            context,
            CONTROL_NOTIF_ID,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val stopIntent = Intent(context, AuraAccessibilityService::class.java).apply {
            action = AuraAccessibilityService.ACTION_STOP_CONTROL
        }
        val stopPi = PendingIntent.getService(
            context,
            CONTROL_NOTIF_ID + 1,
            stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val title = when {
            step > 0 && maxSteps > 0 -> "Aura UI Control ($step/$maxSteps)"
            step > 0 -> "Aura UI Control (Step $step)"
            else -> "Aura UI Control active"
        }
        val body = summary.ifBlank { goal.take(90) }
        val notif = NotificationCompat.Builder(context, CONTROL_CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_menu_manage)
            .setContentTitle(title)
            .setContentText(body)
            .setOngoing(true)
            .setSilent(true)
            .setContentIntent(openPi)
            .addAction(android.R.drawable.ic_menu_close_clear_cancel, "Stop Control", stopPi)
            .build()

        try {
            nm.notify(CONTROL_NOTIF_ID, notif)
        } catch (e: SecurityException) {
            Log.w(TAG, "POST_NOTIFICATIONS not granted; cannot show UI Control banner", e)
        }
    }

    private fun cancelControlNotification(context: Context) {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.cancel(CONTROL_NOTIF_ID)
    }
}

internal data class ExtractedUiTree(
    val packageName: String,
    val nodes: List<UiNodeInfo>,
    val refs: Map<Int, AccessibilityNodeInfo>
)

class AuraAccessibilityService : AccessibilityService() {

    override fun onServiceConnected() {
        super.onServiceConnected()
        AuraAccessibilityBridge.onServiceConnected(this)
        Log.d(TAG, "AuraAccessibilityService connected")
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP_CONTROL) {
            AuraAccessibilityBridge.requestStopFromUser(this)
        }
        return super.onStartCommand(intent, flags, startId)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        // Snapshots are pulled on demand during active control steps to keep overhead minimal.
    }

    override fun onInterrupt() {
        AuraAccessibilityBridge.requestStopFromUser(this)
    }

    override fun onDestroy() {
        AuraAccessibilityBridge.onServiceDisconnected()
        super.onDestroy()
    }

    internal fun getScreenDimensions(): Pair<Int, Int> {
        val wm = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        val dm = DisplayMetrics()
        @Suppress("DEPRECATION")
        wm.defaultDisplay.getRealMetrics(dm)
        return dm.widthPixels.coerceAtLeast(360) to dm.heightPixels.coerceAtLeast(640)
    }

    internal fun getForegroundPackage(excludePackage: String? = null): String {
        val activeRoot = rootInActiveWindow
        val activePkg = activeRoot?.packageName?.toString().orEmpty()
        if (activePkg.isNotBlank() && activePkg != excludePackage && activePkg != "com.android.systemui") {
            return activePkg
        }
        val appWindow = windows?.firstOrNull { win ->
            win.type == AccessibilityWindowInfo.TYPE_APPLICATION &&
                (win.isActive || win.isFocused) &&
                win.root?.packageName?.toString()?.let { it.isNotBlank() && it != excludePackage } == true
        } ?: windows?.firstOrNull { win ->
            win.type == AccessibilityWindowInfo.TYPE_APPLICATION &&
                win.root?.packageName?.toString()?.let { it.isNotBlank() && it != excludePackage } == true
        }
        return appWindow?.root?.packageName?.toString().orEmpty().ifBlank { activePkg }
    }

    internal fun extractUiTree(
        screenW: Int,
        screenH: Int,
        excludePackage: String? = null
    ): ExtractedUiTree {
        val appWindows = windows.orEmpty().filter {
            it.type == AccessibilityWindowInfo.TYPE_APPLICATION && it.root != null
        }
        val activeAppWindows = appWindows.filter { win ->
            val pkg = win.root?.packageName?.toString().orEmpty()
            pkg.isNotBlank() && (excludePackage.isNullOrBlank() || pkg != excludePackage)
        }
        val primaryWindows = when {
            activeAppWindows.any { it.isActive || it.isFocused } ->
                activeAppWindows.filter { it.isActive || it.isFocused }
            activeAppWindows.isNotEmpty() ->
                listOf(activeAppWindows.maxByOrNull { it.layer } ?: activeAppWindows.first())
            else -> appWindows.sortedByDescending { if (it.isActive || it.isFocused) 1 else 0 }.take(1)
        }
        val roots = buildList {
            primaryWindows.forEach { win ->
                win.root?.let(::add)
            }
            if (isEmpty()) {
                rootInActiveWindow?.let(::add)
            }
        }
        if (roots.isEmpty()) {
            return ExtractedUiTree("", emptyList(), emptyMap())
        }

        val activePkg = roots.firstOrNull()?.packageName?.toString()
            ?: rootInActiveWindow?.packageName?.toString().orEmpty()

        val list = mutableListOf<UiNodeInfo>()
        val refs = mutableMapOf<Int, AccessibilityNodeInfo>()
        val seenBounds = mutableSetOf<String>()

        fun traverse(node: AccessibilityNodeInfo) {
            if (list.size >= MAX_UI_NODES) return
            if (!node.isVisibleToUser) return

            val rect = Rect()
            node.getBoundsInScreen(rect)
            val validBounds = rect.width() > 4 && rect.height() > 4 &&
                rect.right > 0 && rect.bottom > 0 &&
                rect.left < screenW && rect.top < screenH

            val text = node.text?.toString()?.trim().orEmpty()
            val desc = node.contentDescription?.toString()?.trim().orEmpty()
            val hint = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                node.hintText?.toString()?.trim().orEmpty()
            } else ""
            val resId = node.viewIdResourceName?.substringAfterLast('/')?.trim().orEmpty()

            val isInteractive = node.isClickable || node.isEditable || node.isScrollable ||
                node.isCheckable || node.isLongClickable
            val hasMeaningfulText = text.isNotBlank() || desc.isNotBlank() || hint.isNotBlank()

            if (validBounds && (isInteractive || hasMeaningfulText)) {
                val clippedLeft = rect.left.coerceIn(0, screenW)
                val clippedTop = rect.top.coerceIn(0, screenH)
                val clippedRight = rect.right.coerceIn(0, screenW)
                val clippedBottom = rect.bottom.coerceIn(0, screenH)
                val cx = ((clippedLeft + clippedRight) / 2f / screenW * 1000f).toInt().coerceIn(0, 1000)
                val cy = ((clippedTop + clippedBottom) / 2f / screenH * 1000f).toInt().coerceIn(0, 1000)
                val key = "$cx,$cy,${text.take(20)},${desc.take(20)},${node.isClickable},${node.isEditable}"

                if (key !in seenBounds) {
                    seenBounds += key
                    val idx = list.size
                    val simpleClass = node.className?.toString()?.substringAfterLast('.') ?: "View"
                    list += UiNodeInfo(
                        index = idx,
                        className = simpleClass,
                        text = text,
                        contentDesc = desc,
                        hintText = hint,
                        resourceId = resId,
                        bounds = Rect(clippedLeft, clippedTop, clippedRight, clippedBottom),
                        normCenterX = cx,
                        normCenterY = cy,
                        clickable = node.isClickable || node.isLongClickable,
                        editable = node.isEditable,
                        scrollable = node.isScrollable,
                        checked = if (node.isCheckable) node.isChecked else null,
                        focused = node.isFocused
                    )
                    refs[idx] = node
                }
            }

            for (i in 0 until node.childCount) {
                if (list.size >= MAX_UI_NODES) break
                node.getChild(i)?.let(::traverse)
            }
        }

        // Prefer non-system-UI foreground roots first
        val sortedRoots = roots.sortedBy {
            if (it.packageName?.toString() == "com.android.systemui") 1 else 0
        }
        sortedRoots.forEach { traverse(it) }

        return ExtractedUiTree(activePkg, list, refs)
    }

    @RequiresApi(Build.VERSION_CODES.R)
    internal suspend fun captureAccessibilityScreenshot(): Bitmap? =
        withTimeoutOrNull(3_200L) {
            suspendCancellableCoroutine { cont ->
                val resumed = AtomicBoolean(false)
                try {
                    takeScreenshot(
                        Display.DEFAULT_DISPLAY,
                        mainExecutor,
                        object : TakeScreenshotCallback {
                            override fun onSuccess(screenshot: ScreenshotResult) {
                                val bmp = try {
                                    val hw = screenshot.hardwareBuffer
                                    try {
                                        val wrapped = Bitmap.wrapHardwareBuffer(hw, screenshot.colorSpace)
                                        val copy = wrapped?.copy(Bitmap.Config.ARGB_8888, false)
                                        wrapped?.recycle()
                                        copy?.let { ScreenCaptureBridge.downscaleIfNeeded(it, MAX_SCREENSHOT_DIM) }
                                    } finally {
                                        runCatching { hw.close() }
                                    }
                                } catch (e: Exception) {
                                    Log.e(TAG, "Failed converting Accessibility screenshot", e)
                                    null
                                }
                                if (resumed.compareAndSet(false, true)) cont.resume(bmp)
                            }

                            override fun onFailure(errorCode: Int) {
                                Log.w(TAG, "Accessibility takeScreenshot failed with code=$errorCode")
                                if (resumed.compareAndSet(false, true)) cont.resume(null)
                            }
                        }
                    )
                } catch (e: Exception) {
                    Log.e(TAG, "Exception calling takeScreenshot", e)
                    if (resumed.compareAndSet(false, true)) cont.resume(null)
                }
            }
        }

    internal suspend fun dispatchTapPx(x: Float, y: Float): Boolean =
        dispatchStroke(x, y, x, y, durationMs = 80L)

    internal suspend fun dispatchLongPressPx(x: Float, y: Float): Boolean =
        dispatchStroke(x, y, x, y, durationMs = 650L)

    internal suspend fun dispatchSwipePx(
        startX: Float,
        startY: Float,
        endX: Float,
        endY: Float
    ): Boolean = dispatchStroke(startX, startY, endX, endY, durationMs = 420L)

    private suspend fun dispatchStroke(
        startX: Float,
        startY: Float,
        endX: Float,
        endY: Float,
        durationMs: Long
    ): Boolean = withTimeoutOrNull(durationMs + 2_000L) {
        suspendCancellableCoroutine { cont ->
            val path = Path().apply {
                moveTo(startX.coerceAtLeast(1f), startY.coerceAtLeast(1f))
                if (startX != endX || startY != endY) {
                    lineTo(endX.coerceAtLeast(1f), endY.coerceAtLeast(1f))
                }
            }
            val stroke = GestureDescription.StrokeDescription(path, 0L, durationMs)
            val gesture = GestureDescription.Builder().addStroke(stroke).build()
            val resumed = AtomicBoolean(false)
            val accepted = dispatchGesture(
                gesture,
                object : GestureResultCallback() {
                    override fun onCompleted(gestureDescription: GestureDescription?) {
                        if (resumed.compareAndSet(false, true)) cont.resume(true)
                    }

                    override fun onCancelled(gestureDescription: GestureDescription?) {
                        if (resumed.compareAndSet(false, true)) cont.resume(false)
                    }
                },
                null
            )
            if (!accepted && resumed.compareAndSet(false, true)) {
                cont.resume(false)
            }
        }
    } ?: false

    companion object {
        const val ACTION_STOP_CONTROL = "com.example.aura.action.STOP_UI_CONTROL"
    }
}
