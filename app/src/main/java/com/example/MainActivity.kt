package com.example

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.pm.PackageManager
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddComment
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.ChatBubble
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Hub
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.outlined.TouchApp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.core.configureAppCheck
import com.example.ui.AuraTab
import com.example.ui.AuraViewModel
import com.example.ui.components.AboutAuraModal
import com.example.ui.components.AstraSolveModal
import com.example.ui.components.AuraIconBadge
import com.example.ui.components.AuraIcons
import com.example.ui.components.AuraLogoMark
import com.example.ui.components.AuraPowerUpSplashOverlay
import com.example.ui.components.DiffViewerModal
import com.example.ui.components.LimitlessCastOverlay
import com.example.ui.components.PlainTextWindowModal
import com.example.ui.screens.ChatScreen
import com.example.ui.screens.ConnectorsScreen
import com.example.ui.screens.FilesScreen
import com.example.ui.screens.FrontierLabScreen
import com.example.ui.screens.HistoryScreen
import com.example.ui.screens.SarvamToolsScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.ShieldScreen
import com.example.ui.screens.SkillsScreen
import com.example.ui.screens.TerminalScreen
import com.example.ui.theme.AuraAgentTheme
import com.example.ui.theme.AuraThemeTokens
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1: Configure Firebase App Check with launch intent before any UI or ViewModels.
        configureAppCheck(this, intent)

        enableEdgeToEdge()

        setContent {
            AuraAgentApp()
        }
    }

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        if (level >= android.content.ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN) {
            com.example.core.AuraRuntimePool.trimMemory()
        }
    }
}

private data class NavDestination(
    val tab: AuraTab,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
)

@Composable
private fun AuraAgentApp(viewModel: AuraViewModel = viewModel()) {
    val activeTab by viewModel.activeTab.collectAsStateWithLifecycle()
    val threads by viewModel.threads.collectAsStateWithLifecycle()
    val activeThreadId by viewModel.activeThreadId.collectAsStateWithLifecycle()
    val messages by viewModel.activeMessages.collectAsStateWithLifecycle()
    val composerText by viewModel.composerInput.collectAsStateWithLifecycle()
    val attachedFilePath by viewModel.attachedFilePath.collectAsStateWithLifecycle()
    val allWorkspaceFiles by viewModel.allWorkspaceFiles.collectAsStateWithLifecycle()
    val forceOffline by viewModel.forceOfflineTurn.collectAsStateWithLifecycle()
    val webSearchEnabled by viewModel.webSearchTurn.collectAsStateWithLifecycle()
    val thinkingStatus by viewModel.thinkingStatus.collectAsStateWithLifecycle()
    val isThinking by viewModel.isThinking.collectAsStateWithLifecycle()
    val streamingReply by viewModel.streamingReply.collectAsStateWithLifecycle()
    val speakingMessageId by viewModel.speakingMessageId.collectAsStateWithLifecycle()
    val executingRunId by viewModel.executingRunId.collectAsStateWithLifecycle()
    val currentFolder by viewModel.currentFolder.collectAsStateWithLifecycle()
    val fileSearch by viewModel.fileSearchQuery.collectAsStateWithLifecycle()
    val workspaceFiles by viewModel.workspaceFiles.collectAsStateWithLifecycle()
    val openFile by viewModel.openFile.collectAsStateWithLifecycle()
    val activeDiff by viewModel.activeDiff.collectAsStateWithLifecycle()
    val showAboutSheet by viewModel.showAboutSheet.collectAsStateWithLifecycle()
    val history by viewModel.history.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val visionState by viewModel.visionState.collectAsStateWithLifecycle()
    val uiControlState by viewModel.uiControlState.collectAsStateWithLifecycle()
    val zeroKnowledgeEnabled by viewModel.zeroKnowledgeEnabled.collectAsStateWithLifecycle()
    val totalItemsMasked by viewModel.totalItemsMasked.collectAsStateWithLifecycle()
    val lastShieldReceipt by viewModel.lastShieldReceipt.collectAsStateWithLifecycle()
    val isAnalyzingXRay by viewModel.isAnalyzingXRay.collectAsStateWithLifecycle()
    val latestXRayReport by viewModel.latestXRayReport.collectAsStateWithLifecycle()
    val xRayError by viewModel.xRayError.collectAsStateWithLifecycle()
    val plainTextMode by viewModel.plainTextMode.collectAsStateWithLifecycle()
    val plainTextWindow by viewModel.plainTextWindow.collectAsStateWithLifecycle()
    val connectors by viewModel.connectors.collectAsStateWithLifecycle()
    val isTestingConnector by viewModel.isTestingConnector.collectAsStateWithLifecycle()
    val lastConnectorResult by viewModel.lastConnectorResult.collectAsStateWithLifecycle()
    val isAuthorizingGoogle by viewModel.isAuthorizingGoogle.collectAsStateWithLifecycle()
    val autoSarvamToolsEnabled by viewModel.autoSarvamToolsEnabled.collectAsStateWithLifecycle()
    val isRunningSarvamTool by viewModel.isRunningSarvamTool.collectAsStateWithLifecycle()
    val lastSarvamToolResult by viewModel.lastSarvamToolResult.collectAsStateWithLifecycle()
    val terminalEntries by viewModel.terminalEntries.collectAsStateWithLifecycle()
    val terminalHistory by viewModel.terminalHistory.collectAsStateWithLifecycle()
    val terminalPrompt by viewModel.terminalPrompt.collectAsStateWithLifecycle()
    val terminalProfile by viewModel.terminalProfile.collectAsStateWithLifecycle()
    val isTerminalRunning by viewModel.isTerminalRunning.collectAsStateWithLifecycle()
    val skills by viewModel.skills.collectAsStateWithLifecycle()
    val swarmRun by viewModel.swarmRun.collectAsStateWithLifecycle()
    val offlineStats by viewModel.offlineStats.collectAsStateWithLifecycle()
    val learnedShortcuts by viewModel.learnedShortcuts.collectAsStateWithLifecycle()
    val lastOptimizationReport by viewModel.lastOptimizationReport.collectAsStateWithLifecycle()
    val vaultStatus by viewModel.vaultStatus.collectAsStateWithLifecycle()
    val vaultUnlocked by viewModel.vaultUnlocked.collectAsStateWithLifecycle()
    val vaultEntries by viewModel.vaultEntries.collectAsStateWithLifecycle()
    val egressSummary by viewModel.egressSummary.collectAsStateWithLifecycle()
    val egressEntries by viewModel.egressEntries.collectAsStateWithLifecycle()
    val lastExportedDocument by viewModel.lastExportedDocument.collectAsStateWithLifecycle()
    val isExportingThread by viewModel.isExportingThread.collectAsStateWithLifecycle()
    val showAstraModal by viewModel.showAstraModal.collectAsStateWithLifecycle()
    val astraInitialProblem by viewModel.astraInitialProblem.collectAsStateWithLifecycle()
    val isAstraSolving by viewModel.isAstraSolving.collectAsStateWithLifecycle()
    val astraStageIndex by viewModel.astraStageIndex.collectAsStateWithLifecycle()
    val astraStageStatus by viewModel.astraStageStatus.collectAsStateWithLifecycle()
    val astraReport by viewModel.astraReport.collectAsStateWithLifecycle()
    val astraError by viewModel.astraError.collectAsStateWithLifecycle()
    val limitlessAnimationsEnabled by viewModel.limitlessAnimationsEnabled.collectAsStateWithLifecycle()
    val activeLimitlessTechnique by viewModel.activeLimitlessTechnique.collectAsStateWithLifecycle()
    val castOverlayEvent by viewModel.castOverlayEvent.collectAsStateWithLifecycle()
    val requestedLabSection by viewModel.requestedLabSection.collectAsStateWithLifecycle()
    val uiControlSheetRequestKey by viewModel.uiControlSheetRequestKey.collectAsStateWithLifecycle()
    val attachedImagePaths by viewModel.attachedImagePaths.collectAsStateWithLifecycle()
    val pantheonSession by viewModel.pantheonSession.collectAsStateWithLifecycle()
    val isPantheonRunning by viewModel.isPantheonRunning.collectAsStateWithLifecycle()
    val pantheonError by viewModel.pantheonError.collectAsStateWithLifecycle()
    val chronosSimulation by viewModel.chronosSimulation.collectAsStateWithLifecycle()
    val isChronosRunning by viewModel.isChronosRunning.collectAsStateWithLifecycle()
    val chronosError by viewModel.chronosError.collectAsStateWithLifecycle()
    val synapseGraph by viewModel.synapseGraph.collectAsStateWithLifecycle()
    val isSynapseRunning by viewModel.isSynapseRunning.collectAsStateWithLifecycle()
    val isSynapseDrilling by viewModel.isSynapseDrilling.collectAsStateWithLifecycle()
    val synapseError by viewModel.synapseError.collectAsStateWithLifecycle()
    val redTeamSession by viewModel.redTeamSession.collectAsStateWithLifecycle()
    val isRedTeamRunning by viewModel.isRedTeamRunning.collectAsStateWithLifecycle()
    val redTeamError by viewModel.redTeamError.collectAsStateWithLifecycle()
    val preMortemReport by viewModel.preMortemReport.collectAsStateWithLifecycle()
    val isPreMortemRunning by viewModel.isPreMortemRunning.collectAsStateWithLifecycle()
    val preMortemError by viewModel.preMortemError.collectAsStateWithLifecycle()
    val backtrackReport by viewModel.backtrackReport.collectAsStateWithLifecycle()
    val isBacktrackRunning by viewModel.isBacktrackRunning.collectAsStateWithLifecycle()
    val backtrackError by viewModel.backtrackError.collectAsStateWithLifecycle()
    val biasMirrorReport by viewModel.biasMirrorReport.collectAsStateWithLifecycle()
    val isBiasMirrorRunning by viewModel.isBiasMirrorRunning.collectAsStateWithLifecycle()
    val biasMirrorError by viewModel.biasMirrorError.collectAsStateWithLifecycle()
    val butterflyReport by viewModel.butterflyReport.collectAsStateWithLifecycle()
    val isButterflyRunning by viewModel.isButterflyRunning.collectAsStateWithLifecycle()
    val butterflyError by viewModel.butterflyError.collectAsStateWithLifecycle()
    val gameTheoryReport by viewModel.gameTheoryReport.collectAsStateWithLifecycle()
    val isGameTheoryRunning by viewModel.isGameTheoryRunning.collectAsStateWithLifecycle()
    val gameTheoryError by viewModel.gameTheoryError.collectAsStateWithLifecycle()
    val timeMachineReport by viewModel.timeMachineReport.collectAsStateWithLifecycle()
    val isTimeMachineRunning by viewModel.isTimeMachineRunning.collectAsStateWithLifecycle()
    val timeMachineError by viewModel.timeMachineError.collectAsStateWithLifecycle()
    val radarReport by viewModel.radarReport.collectAsStateWithLifecycle()
    val isRadarRunning by viewModel.isRadarRunning.collectAsStateWithLifecycle()
    val radarError by viewModel.radarError.collectAsStateWithLifecycle()
    val chaosReport by viewModel.chaosReport.collectAsStateWithLifecycle()
    val isChaosRunning by viewModel.isChaosRunning.collectAsStateWithLifecycle()
    val chaosError by viewModel.chaosError.collectAsStateWithLifecycle()
    val dojoReport by viewModel.dojoReport.collectAsStateWithLifecycle()
    val isDojoRunning by viewModel.isDojoRunning.collectAsStateWithLifecycle()
    val dojoError by viewModel.dojoError.collectAsStateWithLifecycle()
    val firstPrinciplesReport by viewModel.firstPrinciplesReport.collectAsStateWithLifecycle()
    val isFirstPrinciplesRunning by viewModel.isFirstPrinciplesRunning.collectAsStateWithLifecycle()
    val firstPrinciplesError by viewModel.firstPrinciplesError.collectAsStateWithLifecycle()
    val blindSpotReport by viewModel.blindSpotReport.collectAsStateWithLifecycle()
    val isBlindSpotRunning by viewModel.isBlindSpotRunning.collectAsStateWithLifecycle()
    val blindSpotError by viewModel.blindSpotError.collectAsStateWithLifecycle()
    val bloxFruitReport by viewModel.bloxFruitReport.collectAsStateWithLifecycle()
    val isBloxFruitRunning by viewModel.isBloxFruitRunning.collectAsStateWithLifecycle()
    val bloxFruitError by viewModel.bloxFruitError.collectAsStateWithLifecycle()
    val mentalModelsReport by viewModel.mentalModelsReport.collectAsStateWithLifecycle()
    val isMentalModelsRunning by viewModel.isMentalModelsRunning.collectAsStateWithLifecycle()
    val mentalModelsError by viewModel.mentalModelsError.collectAsStateWithLifecycle()
    val sunkCostReport by viewModel.sunkCostReport.collectAsStateWithLifecycle()
    val isSunkCostRunning by viewModel.isSunkCostRunning.collectAsStateWithLifecycle()
    val sunkCostError by viewModel.sunkCostError.collectAsStateWithLifecycle()
    val pitchRoastReport by viewModel.pitchRoastReport.collectAsStateWithLifecycle()
    val isPitchRoastRunning by viewModel.isPitchRoastRunning.collectAsStateWithLifecycle()
    val pitchRoastError by viewModel.pitchRoastError.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    val dateFmt = remember { SimpleDateFormat("MMM d, HH:mm", Locale.getDefault()) }
    val context = androidx.compose.ui.platform.LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val installedApps = remember { viewModel.getInstalledApps() }
    var accessibilityPromptGoal by remember { mutableStateOf<String?>(null) }
    var showPowerUpSplash by remember { mutableStateOf(true) }
    val onboardingPrefs = remember {
        context.getSharedPreferences("aura_onboarding_prefs", android.content.Context.MODE_PRIVATE)
    }
    var showFirstLaunchGuide by remember {
        mutableStateOf(!onboardingPrefs.getBoolean("seen_frontier_guide_v2", false))
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.resumePendingUiControlIfReady()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val screenCaptureLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val data = result.data
        if (result.resultCode == Activity.RESULT_OK && data != null) {
            viewModel.onScreenCaptureGranted(result.resultCode, data)
        } else {
            viewModel.clearPendingVisionRequest()
            scope.launch {
                snackbarHostState.showSnackbar("Screen capture cancelled. You can still use Pick Screenshot.")
            }
        }
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { _ ->
        val mpm = context.getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
        screenCaptureLauncher.launch(mpm.createScreenCaptureIntent())
    }

    val startScreenVisionFlow: () -> Unit = {
        val mpm = context.getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            screenCaptureLauncher.launch(mpm.createScreenCaptureIntent())
        }
    }

    LaunchedEffect(Unit) {
        viewModel.toastEvents.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    LaunchedEffect(Unit) {
        viewModel.requestScreenCaptureEvents.collect {
            startScreenVisionFlow()
        }
    }

    LaunchedEffect(Unit) {
        val hostActivity = generateSequence(context) { (it as? android.content.ContextWrapper)?.baseContext }
            .filterIsInstance<Activity>()
            .firstOrNull()
        if (hostActivity != null) {
            viewModel.tryRestoreGoogleOAuthSession(hostActivity)
        }
        viewModel.requestAccessibilityEvents.collect { goal ->
            accessibilityPromptGoal = goal
        }
    }

    AuraAgentTheme(preference = settings.themePreference) {
        val sem = AuraThemeTokens.semantic
        val destinations = remember {
            listOf(
                NavDestination(AuraTab.CHAT, AuraIcons.Chat, AuraIcons.Chat),
                NavDestination(AuraTab.LAB, AuraIcons.DeepSolve, AuraIcons.DeepSolve),
                NavDestination(AuraTab.SKILLS, AuraIcons.Skills, AuraIcons.Skills),
                NavDestination(AuraTab.SARVAM_TOOLS, AuraIcons.SparkTools, AuraIcons.SparkTools),
                NavDestination(AuraTab.CONNECTORS, AuraIcons.Connectors, AuraIcons.Connectors),
                NavDestination(AuraTab.SHIELD, AuraIcons.Shield, AuraIcons.Shield),
                NavDestination(AuraTab.HISTORY, AuraIcons.History, AuraIcons.History),
                NavDestination(AuraTab.SETTINGS, AuraIcons.Settings, AuraIcons.Settings)
            )
        }

        if (drawerState.isOpen) {
            BackHandler {
                scope.launch { drawerState.close() }
            }
        } else if (activeTab != AuraTab.FILES && activeTab != AuraTab.CHAT && openFile == null) {
            BackHandler { viewModel.selectTab(AuraTab.CHAT) }
        }

        ModalNavigationDrawer(
            drawerState = drawerState,
            drawerContent = {
                ModalDrawerSheet(
                    drawerContainerColor = MaterialTheme.colorScheme.surface,
                    modifier = Modifier.widthIn(max = 308.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxHeight()
                            .padding(horizontal = 16.dp, vertical = 18.dp)
                    ) {
                        // Minimal Editorial Brand Header
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 4.dp, vertical = 4.dp)
                        ) {
                            AuraLogoMark(size = 38.dp, cornerRadius = 12.dp)
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                                Text(
                                    text = "Aura",
                                    style = MaterialTheme.typography.titleLarge.copy(
                                        fontWeight = FontWeight.SemiBold,
                                        letterSpacing = (-0.5).sp
                                    ),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(6.dp)
                                            .clip(CircleShape)
                                            .background(if (zeroKnowledgeEnabled) sem.sageInk else sem.ochreInk)
                                    )
                                    Text(
                                        text = if (zeroKnowledgeEnabled) "Shield active" else "Shield paused",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }

                        Spacer(Modifier.height(16.dp))

                        // Sleek High-Contrast New Chat CTA
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .clickable {
                                    viewModel.startNewChat()
                                    scope.launch { drawerState.close() }
                                }
                                .testTag("drawer_new_chat"),
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.onSurface
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Icon(
                                    imageVector = AuraIcons.NewChat,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.surface,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = "New chat",
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Medium),
                                    color = MaterialTheme.colorScheme.surface
                                )
                            }
                        }

                        Spacer(Modifier.height(14.dp))

                        // Calm Frameless Navigation Items with Bespoke Icons
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            destinations.forEach { dest ->
                                val selected = activeTab == dest.tab
                                val itemBg by animateColorAsState(
                                    targetValue = if (selected) MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.85f)
                                    else Color.Transparent,
                                    animationSpec = tween(180),
                                    label = "drawer_bg_${dest.tab.name}"
                                )
                                val itemScale by animateFloatAsState(
                                    targetValue = if (selected) 1.06f else 1f,
                                    animationSpec = spring(dampingRatio = 0.65f, stiffness = 380f),
                                    label = "drawer_icon_${dest.tab.name}"
                                )
                                Surface(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable {
                                            viewModel.selectTab(dest.tab)
                                            scope.launch { drawerState.close() }
                                        },
                                    shape = RoundedCornerShape(12.dp),
                                    color = itemBg
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 12.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        val iconColor = if (selected) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        }
                                        Icon(
                                            imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                            contentDescription = dest.tab.label,
                                            tint = iconColor,
                                            modifier = Modifier
                                                .size(20.dp)
                                                .graphicsLayer {
                                                    scaleX = itemScale
                                                    scaleY = itemScale
                                                }
                                        )
                                        Text(
                                            text = dest.tab.label,
                                            style = MaterialTheme.typography.titleSmall.copy(
                                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                                            ),
                                            color = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.weight(1f)
                                        )
                                        if (selected) {
                                            Box(
                                                modifier = Modifier
                                                    .size(6.dp)
                                                    .clip(CircleShape)
                                                    .background(MaterialTheme.colorScheme.primary)
                                            )
                                        } else if (dest.tab == AuraTab.SHIELD && zeroKnowledgeEnabled) {
                                            Box(
                                                modifier = Modifier
                                                    .size(6.dp)
                                                    .clip(CircleShape)
                                                    .background(sem.sageInk)
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        Spacer(Modifier.height(12.dp))
                        HorizontalDivider(color = sem.hairline)
                        Spacer(Modifier.height(10.dp))

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "SAVED TOPICS",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.SemiBold,
                                    letterSpacing = 0.8.sp,
                                    fontSize = 10.5.sp
                                ),
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f)
                            )
                            Text(
                                text = "${threads.size}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(Modifier.height(4.dp))

                        LazyColumn(
                            modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(vertical = 4.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            if (threads.isEmpty()) {
                                item {
                                    Text(
                                        text = "No conversations yet",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f),
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 12.dp)
                                    )
                                }
                            } else {
                                items(threads, key = { it.id }) { thread ->
                                    val isCurrent = thread.id == activeThreadId
                                    Surface(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(12.dp))
                                            .clickable {
                                                viewModel.openThread(thread.id)
                                                scope.launch { drawerState.close() }
                                            },
                                        shape = RoundedCornerShape(12.dp),
                                        color = if (isCurrent) MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.78f)
                                        else Color.Transparent
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(start = 10.dp, top = 6.dp, bottom = 6.dp, end = 2.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = thread.title,
                                                    style = MaterialTheme.typography.bodyMedium.copy(
                                                        fontWeight = if (isCurrent) FontWeight.SemiBold else FontWeight.Medium
                                                    ),
                                                    color = if (isCurrent) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Text(
                                                    text = "${dateFmt.format(Date(thread.updatedAt))} · ${thread.messageCount} msg",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                                                )
                                            }
                                            IconButton(onClick = { viewModel.deleteThread(thread.id) }) {
                                                Icon(
                                                    imageVector = AuraIcons.Trash,
                                                    contentDescription = "Delete chat",
                                                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                                                    modifier = Modifier.size(17.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        HorizontalDivider(color = sem.hairline)
                        Spacer(Modifier.height(6.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            NavigationDrawerItem(
                                selected = false,
                                onClick = {
                                    scope.launch { drawerState.close() }
                                    showPowerUpSplash = true
                                },
                                icon = { Icon(AuraIcons.Bolt, contentDescription = "Replay Power-Up", modifier = Modifier.size(18.dp)) },
                                label = { Text("Aura FX", maxLines = 1, style = MaterialTheme.typography.labelMedium) },
                                modifier = Modifier.weight(1f)
                            )
                            NavigationDrawerItem(
                                selected = false,
                                onClick = {
                                    scope.launch { drawerState.close() }
                                    viewModel.setShowAboutSheet(true)
                                },
                                icon = { Icon(AuraIcons.Info, contentDescription = "About Aura", modifier = Modifier.size(18.dp)) },
                                label = { Text("About", maxLines = 1, style = MaterialTheme.typography.labelMedium) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        ) {
            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val useRail = maxWidth >= 600.dp

                Scaffold(
                    modifier = Modifier.fillMaxSize(),
                    containerColor = MaterialTheme.colorScheme.background,
                    contentWindowInsets = WindowInsets.safeDrawing,
                    snackbarHost = { SnackbarHost(snackbarHostState) }
                ) { innerPadding ->
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                            .consumeWindowInsets(innerPadding)
                    ) {
                        if (useRail) {
                            NavigationRail(
                                containerColor = MaterialTheme.colorScheme.surface,
                                modifier = Modifier
                                    .fillMaxHeight()
                                    .windowInsetsPadding(WindowInsets.navigationBars)
                            ) {
                                destinations.forEach { dest ->
                                    val selected = activeTab == dest.tab
                                    NavigationRailItem(
                                        selected = selected,
                                        onClick = { viewModel.selectTab(dest.tab) },
                                        icon = {
                                            Icon(
                                                imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                                contentDescription = dest.tab.label
                                            )
                                        },
                                        label = { Text(dest.tab.label) }
                                    )
                                }
                            }
                            VerticalDivider(color = sem.hairline, thickness = 1.dp)
                        }

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                        ) {
                            AnimatedContent(
                                targetState = activeTab,
                                transitionSpec = {
                                    (fadeIn(tween(220)) + slideInVertically(tween(240)) { it / 28 }) togetherWith
                                        fadeOut(tween(150))
                                },
                                label = "aura_tab_switch"
                            ) { currentTab ->
                            when (currentTab) {
                                AuraTab.CHAT -> ChatScreen(
                                    activeTopicTitle = threads.firstOrNull { it.id == activeThreadId }?.title.orEmpty(),
                                    messages = messages,
                                    composerText = composerText,
                                    attachedFilePath = attachedFilePath,
                                    allWorkspaceFiles = allWorkspaceFiles,
                                    forceOffline = forceOffline,
                                    webSearchEnabled = webSearchEnabled,
                                    isThinking = isThinking,
                                    thinkingStatus = thinkingStatus,
                                    streamingReply = streamingReply,
                                    speakingMessageId = speakingMessageId,
                                    executingRunId = executingRunId,
                                    settings = settings,
                                    visionState = visionState,
                                    uiControlState = uiControlState,
                                    installedApps = installedApps,
                                    onOpenSettings = { viewModel.selectTab(AuraTab.SETTINGS) },
                                    onOpenDrawer = { scope.launch { drawerState.open() } },
                                    onShowAbout = { viewModel.setShowAboutSheet(true) },
                                    onSelectEngineMode = viewModel::selectEngineMode,
                                    onToggleReasoningEffort = viewModel::toggleReasoningEffort,
                                    onToggleWebSearch = viewModel::toggleWebSearch,
                                    zeroKnowledgeEnabled = zeroKnowledgeEnabled,
                                    onToggleZeroKnowledge = viewModel::toggleZeroKnowledge,
                                    onOpenShield = { viewModel.selectTab(AuraTab.SHIELD) },
                                    plainTextMode = plainTextMode,
                                    onTogglePlainTextMode = viewModel::togglePlainTextMode,
                                    onOpenPlainText = viewModel::openPlainTextWindow,
                                    onOpenAstraSolver = viewModel::openAstraSolver,
                                    onOpenTerminal = { viewModel.selectTab(AuraTab.TERMINAL) },
                                    onOpenConnectors = { viewModel.selectTab(AuraTab.CONNECTORS) },
                                    onOpenFiles = viewModel::openExportFiles,
                                    onRenameChat = viewModel::renameActiveThread,
                                    onOpenImportFiles = viewModel::openImportFiles,
                                    onOpenExportFiles = viewModel::openExportFiles,
                                    onOpenSkills = { viewModel.selectTab(AuraTab.SKILLS) },
                                    onOpenSarvamTools = { viewModel.selectTab(AuraTab.SARVAM_TOOLS) },
                                    onOpenLab = { viewModel.selectTab(AuraTab.LAB) },
                                    onOpenLabSection = viewModel::openLabSection,
                                    onOpenWhatsSpecial = { showFirstLaunchGuide = true },
                                    autoSarvamToolsEnabled = autoSarvamToolsEnabled,
                                    onToggleAutoSarvamTools = viewModel::toggleAutoSarvamTools,
                                    activeLimitlessTechnique = activeLimitlessTechnique,
                                    limitlessAnimationsEnabled = limitlessAnimationsEnabled,
                                    uiControlSheetRequestKey = uiControlSheetRequestKey,
                                    onCastLimitless = { tech -> viewModel.castLimitlessTechnique(tech) },
                                    onClearLimitless = viewModel::clearActiveLimitlessTechnique,
                                    onComposerChange = viewModel::updateComposer,
                                    onVoiceDictation = viewModel::appendVoiceDictation,
                                    onAttachFile = viewModel::attachWorkspaceFile,
                                    skills = skills,
                                    onImportFiles = viewModel::importDocumentsAndAttach,
                                    onAddArtifact = viewModel::saveAndAttachArtifact,
                                    attachedImagePaths = attachedImagePaths,
                                    onAttachDeckImages = viewModel::attachDeckImages,
                                    onRemoveAttachedImage = viewModel::removeAttachedImage,
                                    onOpenExportFile = viewModel::openExportedFile,
                                    onShareExportFile = viewModel::shareExportedFile,
                                    onQuickExportMessage = viewModel::quickExportMessage,
                                    onToggleOffline = viewModel::toggleForceOffline,
                                    onSend = viewModel::sendMessage,
                                    onStopGeneration = viewModel::stopGeneration,
                                    onNewChat = viewModel::startNewChat,
                                    onSpeakOrStop = viewModel::speakOrStop,
                                    onCopyMessage = viewModel::copyMessage,
                                    onShareMessage = viewModel::shareMessage,
                                    onRegenerateMessage = viewModel::regenerateMessage,
                                    onShowVoiceUnavailable = { msg ->
                                        scope.launch { snackbarHostState.showSnackbar(msg) }
                                    },
                                    onApproveStep = viewModel::approveStep,
                                    onSkipStep = viewModel::skipStep,
                                    onApproveAll = viewModel::approveAllPending,
                                    onRunApproved = viewModel::runApprovedInRun,
                                    onViewDiff = viewModel::showDiff,
                                    onUndoStep = viewModel::undoStep,
                                    onStartScreenVision = startScreenVisionFlow,
                                    onStopScreenVision = viewModel::stopScreenVision,
                                    onLaunchAndInspectScreen = viewModel::launchAndInspectScreen,
                                    onPickScreenshotForVision = viewModel::analyzePickedScreenshot,
                                    onOpenAccessibilitySettings = viewModel::openAccessibilitySettings,
                                    onStartUiControlTask = { app, goal ->
                                        viewModel.startUiControlTask(app, goal, insertUserBubble = true)
                                    },
                                    onStopUiControl = { viewModel.stopUiControl() },
                                    onDisableUiControl = viewModel::disableUiControl
                                )

                                AuraTab.LAB -> FrontierLabScreen(
                                    swarmTemplates = viewModel.swarmTemplates,
                                    swarmRun = swarmRun,
                                    onRunSwarm = viewModel::runSwarmWorkflow,
                                    onSendSwarmSummaryToChat = viewModel::sendSwarmReportToChat,
                                    threadsCount = threads.size,
                                    recentTopic = threads.firstOrNull()?.title,
                                    workspaceFileCount = allWorkspaceFiles.count { !it.isDirectory },
                                    skillsCount = skills.size,
                                    googleConnectedCount = connectors.count { it.googleOAuthConnected },
                                    onLaunchPrompt = { prompt ->
                                        viewModel.startChatWithConnectorPrompt(prompt)
                                    },
                                    onLaunchTab = viewModel::selectTab,
                                    offlineStats = offlineStats,
                                    learnedShortcuts = learnedShortcuts,
                                    lastOptimizationReport = lastOptimizationReport,
                                    onAddShortcut = viewModel::addOfflineShortcut,
                                    onDeleteShortcut = viewModel::deleteOfflineShortcut,
                                    onOptimizeOffline = viewModel::optimizeOfflineEngine,
                                    vaultStatus = vaultStatus,
                                    vaultUnlocked = vaultUnlocked,
                                    vaultEntries = vaultEntries,
                                    onUnlockVault = viewModel::unlockVault,
                                    onLockVault = viewModel::lockVault,
                                    onAddVaultEntry = viewModel::addVaultEntry,
                                    onDeleteVaultEntry = viewModel::deleteVaultEntry,
                                    onShredVault = viewModel::shredVault,
                                    egressSummary = egressSummary,
                                    egressEntries = egressEntries,
                                    onToggleAirGap = viewModel::setAirGapMode,
                                    onExportEgressCsv = viewModel::exportEgressAuditCsv,
                                    onClearEgressLedger = viewModel::clearEgressLedger,
                                    assistantMessages = remember(messages) { messages.filter { it.role != "user" && !it.isError } },
                                    threads = threads,
                                    usageMetrics = remember(threads.size, messages, egressSummary) {
                                        com.example.core.ChatPortabilityEngine.computeMetrics(threads.size, messages, egressSummary)
                                    },
                                    lastExportedDocument = lastExportedDocument,
                                    isExportingThread = isExportingThread,
                                    onExportThread = viewModel::exportChatThread,
                                    onOpenDrawer = { scope.launch { drawerState.open() } },
                                    pantheonSession = pantheonSession,
                                    isPantheonRunning = isPantheonRunning,
                                    pantheonError = pantheonError,
                                    onRunPantheon = viewModel::runPantheonDebate,
                                    chronosSimulation = chronosSimulation,
                                    isChronosRunning = isChronosRunning,
                                    chronosError = chronosError,
                                    onRunChronos = viewModel::runChronosSimulation,
                                    synapseGraph = synapseGraph,
                                    isSynapseRunning = isSynapseRunning,
                                    isSynapseDrilling = isSynapseDrilling,
                                    synapseError = synapseError,
                                    onCrystallizeSynapse = viewModel::crystallizeSynapse,
                                    onDrillSynapseNode = viewModel::drillSynapseNode,
                                    onBuildFrontierPptx = viewModel::buildFrontierPptx,
                                    redTeamSession = redTeamSession,
                                    isRedTeamRunning = isRedTeamRunning,
                                    redTeamError = redTeamError,
                                    onRunRedTeam = viewModel::runRedTeamArena,
                                    preMortemReport = preMortemReport,
                                    isPreMortemRunning = isPreMortemRunning,
                                    preMortemError = preMortemError,
                                    onRunPreMortem = viewModel::runPreMortemXRay,
                                    backtrackReport = backtrackReport,
                                    isBacktrackRunning = isBacktrackRunning,
                                    backtrackError = backtrackError,
                                    onRunBacktrack = viewModel::runLogicBacktrack,
                                    biasMirrorReport = biasMirrorReport,
                                    isBiasMirrorRunning = isBiasMirrorRunning,
                                    biasMirrorError = biasMirrorError,
                                    onRunBiasMirror = viewModel::runBiasMirror,
                                    butterflyReport = butterflyReport,
                                    isButterflyRunning = isButterflyRunning,
                                    butterflyError = butterflyError,
                                    onRunButterfly = viewModel::runButterflySim,
                                    gameTheoryReport = gameTheoryReport,
                                    isGameTheoryRunning = isGameTheoryRunning,
                                    gameTheoryError = gameTheoryError,
                                    onRunGameTheory = viewModel::runGameTheoryMatrix,
                                    timeMachineReport = timeMachineReport,
                                    isTimeMachineRunning = isTimeMachineRunning,
                                    timeMachineError = timeMachineError,
                                    onRunTimeMachine = viewModel::runTimeMachine,
                                    radarReport = radarReport,
                                    isRadarRunning = isRadarRunning,
                                    radarError = radarError,
                                    onRunRadar = viewModel::runManipulationRadar,
                                    chaosReport = chaosReport,
                                    isChaosRunning = isChaosRunning,
                                    chaosError = chaosError,
                                    onRunChaos = viewModel::runChaosLab,
                                    dojoReport = dojoReport,
                                    isDojoRunning = isDojoRunning,
                                    dojoError = dojoError,
                                    onRunDojo = viewModel::runNegotiationDojo,
                                    firstPrinciplesReport = firstPrinciplesReport,
                                    isFirstPrinciplesRunning = isFirstPrinciplesRunning,
                                    firstPrinciplesError = firstPrinciplesError,
                                    onRunFirstPrinciples = viewModel::runFirstPrinciples,
                                    blindSpotReport = blindSpotReport,
                                    isBlindSpotRunning = isBlindSpotRunning,
                                    blindSpotError = blindSpotError,
                                    onRunBlindSpot = viewModel::runBlindSpotInterrogator,
                                    bloxFruitReport = bloxFruitReport,
                                    isBloxFruitRunning = isBloxFruitRunning,
                                    bloxFruitError = bloxFruitError,
                                    onCastBloxFruit = viewModel::castBloxFruit,
                                    mentalModelsReport = mentalModelsReport,
                                    isMentalModelsRunning = isMentalModelsRunning,
                                    mentalModelsError = mentalModelsError,
                                    onRunMentalModels = viewModel::runMentalModels,
                                    sunkCostReport = sunkCostReport,
                                    isSunkCostRunning = isSunkCostRunning,
                                    sunkCostError = sunkCostError,
                                    onRunSunkCost = viewModel::runSunkCostBreaker,
                                    pitchRoastReport = pitchRoastReport,
                                    isPitchRoastRunning = isPitchRoastRunning,
                                    pitchRoastError = pitchRoastError,
                                    onRunPitchRoast = viewModel::runPitchRoaster,
                                    initialSection = requestedLabSection.first,
                                    initialSectionRequestKey = requestedLabSection.second
                                )

                                AuraTab.SKILLS -> SkillsScreen(
                                    skills = skills,
                                    onOpenDrawer = { scope.launch { drawerState.open() } },
                                    onCreateSkill = viewModel::saveCustomSkill,
                                    onCloneSkill = viewModel::cloneSkill,
                                    onDeleteSkill = viewModel::deleteSkill,
                                    onUseSkillInChat = viewModel::useSkillInChat,
                                    onCreateSkillWithChat = viewModel::createSkillWithChat,
                                    onOpenPlainText = viewModel::openPlainTextWindow,
                                    limitlessAnimationsEnabled = limitlessAnimationsEnabled,
                                    onCastLimitless = { tech -> viewModel.castLimitlessTechnique(tech) },
                                    onOpenLimitlessEngine = viewModel::openLimitlessEngine
                                )

                                AuraTab.SARVAM_TOOLS -> SarvamToolsScreen(
                                    isRunning = isRunningSarvamTool,
                                    lastResult = lastSarvamToolResult,
                                    autoToolsEnabled = autoSarvamToolsEnabled,
                                    onToggleAutoTools = viewModel::toggleAutoSarvamTools,
                                    onOpenDrawer = { scope.launch { drawerState.open() } },
                                    onRunTool = viewModel::runSarvamTool,
                                    onSpeakText = viewModel::speakWithOptions,
                                    onAskAgentWithTool = viewModel::startChatWithConnectorPrompt,
                                    onOpenPlainText = viewModel::openPlainTextWindow,
                                    onCopyText = viewModel::copyMessage,
                                    onClearResult = viewModel::clearSarvamToolResult,
                                    onShowMessage = viewModel::showToast
                                )

                                AuraTab.CONNECTORS -> ConnectorsScreen(
                                    connectors = connectors,
                                    isTestingConnector = isTestingConnector,
                                    lastConnectorResult = lastConnectorResult,
                                    isAuthorizingGoogle = isAuthorizingGoogle,
                                    onSetAuthorizingGoogle = viewModel::setAuthorizingGoogle,
                                    onGoogleAuthSuccess = viewModel::onGoogleAuthSuccess,
                                    onClearGoogleAuth = { viewModel.clearGoogleOAuthSession() },
                                    onResetGoogleAuthBeforeRetry = { onReady -> viewModel.clearGoogleOAuthSession(onReady) },
                                    onGoogleAuthError = viewModel::onGoogleAuthError,
                                    onOpenDrawer = { scope.launch { drawerState.open() } },
                                    onSaveToken = viewModel::saveConnectorToken,
                                    onClearToken = viewModel::clearConnectorToken,
                                    onSaveZohoDc = viewModel::saveConnectorZohoDc,
                                    onTestConnector = viewModel::testConnector,
                                    onRunConnectorAction = viewModel::runConnectorAction,
                                    onAskAgentWithConnector = viewModel::startChatWithConnectorPrompt,
                                    onOpenPlainText = viewModel::openPlainTextWindow
                                )

                                AuraTab.TERMINAL -> TerminalScreen(
                                    entries = terminalEntries,
                                    commandHistory = terminalHistory,
                                    promptPrefix = terminalPrompt,
                                    isRunning = isTerminalRunning,
                                    terminalProfile = terminalProfile,
                                    onSelectProfile = viewModel::selectTerminalProfile,
                                    onOpenDrawer = { scope.launch { drawerState.open() } },
                                    onBack = { viewModel.selectTab(AuraTab.CHAT) },
                                    onRunCommand = viewModel::runTerminalCommand,
                                    onClearTerminal = viewModel::clearTerminal,
                                    onCopyLog = viewModel::copyMessage,
                                    onSaveLog = viewModel::savePlainTextToWorkspace,
                                    onOpenPlainText = viewModel::openPlainTextWindow,
                                    onOpenAstraSolver = viewModel::openAstraSolver
                                )

                                AuraTab.SHIELD -> ShieldScreen(
                                    zeroKnowledgeEnabled = zeroKnowledgeEnabled,
                                    totalItemsMasked = totalItemsMasked,
                                    lastReceipt = lastShieldReceipt,
                                    isAnalyzingXRay = isAnalyzingXRay,
                                    latestReport = latestXRayReport,
                                    xRayError = xRayError,
                                    workspaceFiles = allWorkspaceFiles,
                                    onToggleZeroKnowledge = viewModel::setZeroKnowledgeEnabled,
                                    onViewDiff = viewModel::showDiff,
                                    onScanPastedText = { viewModel.scanFinePrintText(it) },
                                    onScanScreenshot = viewModel::scanFinePrintScreenshot,
                                    onScanWorkspaceFile = viewModel::scanWorkspaceFileForDarkPatterns,
                                    onCopyText = viewModel::copyMessage,
                                    onShareText = viewModel::shareMessage
                                )

                                AuraTab.FILES -> FilesScreen(
                                    currentFolder = currentFolder,
                                    searchQuery = fileSearch,
                                    files = workspaceFiles,
                                    openFile = openFile,
                                    onSearchChange = viewModel::updateFileSearch,
                                    onNavigateUp = viewModel::navigateUpFolder,
                                    onOpenEntry = viewModel::openWorkspaceFile,
                                    onCloseFile = viewModel::closeOpenFile,
                                    onSetEditing = viewModel::setOpenFileEditing,
                                    onEditContent = viewModel::updateOpenFileContent,
                                    onSaveFile = viewModel::saveOpenFile,
                                    onCreateItem = viewModel::createWorkspaceItem,
                                    onImportDocuments = viewModel::importDocumentsFromPhone,
                                    onAskAboutFolder = viewModel::prefillChatWithFolder,
                                    onAskAboutFile = viewModel::askAuraAboutFile,
                                    onOpenFileExternally = viewModel::openWorkspaceFileExternally,
                                    onSelectPdfPage = viewModel::selectPdfPage,
                                    onTogglePdfTextMode = viewModel::togglePdfTextMode,
                                    onShareFile = viewModel::shareExportedFile,
                                    onDeleteFile = viewModel::deleteWorkspaceFile
                                )

                                AuraTab.HISTORY -> HistoryScreen(
                                    runs = history,
                                    onViewDiff = viewModel::showDiff,
                                    onUndoStep = viewModel::undoStep,
                                    onUndoRun = viewModel::undoRun
                                )

                                AuraTab.SETTINGS -> SettingsScreen(
                                    savedSettings = settings,
                                    uiControlConnected = uiControlState.isServiceConnected,
                                    zeroKnowledgeEnabled = zeroKnowledgeEnabled,
                                    plainTextMode = plainTextMode,
                                    webSearchEnabled = webSearchEnabled,
                                    forceOffline = forceOffline,
                                    autoSarvamToolsEnabled = autoSarvamToolsEnabled,
                                    onToggleZeroKnowledge = viewModel::toggleZeroKnowledge,
                                    onTogglePlainTextMode = viewModel::togglePlainTextMode,
                                    onToggleWebSearch = viewModel::toggleWebSearch,
                                    onToggleOffline = viewModel::toggleForceOffline,
                                    onToggleAutoSarvamTools = viewModel::toggleAutoSarvamTools,
                                    limitlessAnimationsEnabled = limitlessAnimationsEnabled,
                                    onToggleLimitlessAnimations = viewModel::toggleLimitlessAnimations,
                                    onOpenTab = viewModel::selectTab,
                                    onOpenAstraSolver = { viewModel.openAstraSolver(composerText) },
                                    onOpenAccessibilitySettings = viewModel::openAccessibilitySettings,
                                    onDisableUiControl = viewModel::disableUiControl,
                                    onSaveSettings = viewModel::saveSettings,
                                    onThemePreferenceChange = viewModel::setThemePreference,
                                    onShowAbout = { viewModel.setShowAboutSheet(true) }
                                )
                            }
                            }
                        }
                    }
                }
            }
        }

        accessibilityPromptGoal?.let { pendingGoal ->
            AlertDialog(
                onDismissRequest = {
                    accessibilityPromptGoal = null
                    viewModel.clearPendingUiControlRequest()
                },
                icon = {
                    Icon(
                        imageVector = Icons.Outlined.TouchApp,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                },
                title = { Text("Enable Aura UI Control") },
                text = {
                    Text(
                        "To see on-screen buttons and tap, type, or scroll for \"$pendingGoal\", enable Aura Chat in Android Accessibility Settings.\n\n" +
                            "Aura only accesses the screen while you run an active task and always provides a live Stop Control button."
                    )
                },
                confirmButton = {
                    Button(
                        onClick = {
                            accessibilityPromptGoal = null
                            viewModel.openAccessibilitySettings()
                        }
                    ) {
                        Text("Open Settings")
                    }
                },
                dismissButton = {
                    TextButton(
                        onClick = {
                            accessibilityPromptGoal = null
                            viewModel.clearPendingUiControlRequest()
                        }
                    ) {
                        Text("Cancel")
                    }
                }
            )
        }

        if (showAboutSheet) {
            AboutAuraModal(
                onDismiss = { viewModel.setShowAboutSheet(false) }
            )
        }

        activeDiff?.let { (title, diffText) ->
            DiffViewerModal(
                title = title,
                diffText = diffText,
                onDismiss = viewModel::dismissDiff
            )
        }

        plainTextWindow?.let { (title, content) ->
            PlainTextWindowModal(
                title = title,
                initialContent = content,
                onDismiss = viewModel::dismissPlainTextWindow,
                onCopy = viewModel::copyMessage,
                onShare = viewModel::shareMessage,
                onSaveToWorkspace = viewModel::savePlainTextToWorkspace
            )
        }

        if (showAstraModal) {
            AstraSolveModal(
                initialProblem = astraInitialProblem,
                isSolving = isAstraSolving,
                activeStageIndex = astraStageIndex,
                activeStageStatus = astraStageStatus,
                report = astraReport,
                errorMessage = astraError,
                onStartSolve = viewModel::runAstraDeepSolve,
                onOpenPlainText = viewModel::openPlainTextWindow,
                onCopy = viewModel::copyMessage,
                onSendToChat = viewModel::sendAstraResultToChat,
                onDismiss = viewModel::dismissAstraSolver
            )
        }

        if (showPowerUpSplash) {
            AuraPowerUpSplashOverlay(
                onFinished = { showPowerUpSplash = false }
            )
        } else if (showFirstLaunchGuide) {
            com.example.ui.components.AuraFirstLaunchGuideSheet(
                onDismiss = {
                    onboardingPrefs.edit().putBoolean("seen_frontier_guide_v2", true).apply()
                    showFirstLaunchGuide = false
                },
                onOpenLabSection = viewModel::openLabSection,
                onTryPptx = {
                    viewModel.selectTab(AuraTab.CHAT)
                    viewModel.updateComposer("Create a 10-slide presentation on The Future of AI Agents with real photos, KPIs, a chart, and comparison table")
                },
                onTryUiControl = {
                    viewModel.selectTab(AuraTab.CHAT)
                    viewModel.openLimitlessEngine(com.example.core.LimitlessTechnique.WARP)
                }
            )
        }

        if (limitlessAnimationsEnabled) {
            castOverlayEvent?.let { (technique, nonce) ->
                LimitlessCastOverlay(
                    technique = technique,
                    nonce = nonce,
                    onFinished = viewModel::dismissCastOverlay
                )
            }
        }
    }
}
