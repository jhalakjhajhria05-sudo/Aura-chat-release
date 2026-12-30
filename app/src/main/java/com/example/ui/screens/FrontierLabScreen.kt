package com.example.ui.screens

import android.app.Activity
import android.app.KeyguardManager
import android.content.Context
import android.content.ContextWrapper
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.view.WindowManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.DeviceContextSnapshot
import com.example.core.LearnedShortcut
import com.example.core.OfflineOptimizerStats
import com.example.core.OptimizationReport
import com.example.core.ProactiveContextEngine
import com.example.core.ProactiveIntentSuggestion
import com.example.core.SwarmRunState
import com.example.core.SwarmStepStatus
import com.example.core.SwarmWorkflowTemplate
import com.example.core.VaultCategory
import com.example.core.VaultEntry
import com.example.core.VaultStatus
import com.example.ui.AuraTab
import com.example.ui.components.AuraIconBadge
import com.example.ui.components.AuraIcons
import com.example.ui.components.SkyBackdrop
import com.example.ui.components.SkyGlassCard
import com.example.ui.theme.AuraThemeTokens
import com.example.ui.theme.MonoFontFamily
import kotlin.math.abs
import kotlin.math.sqrt

import com.example.core.ChronosSimulation
import com.example.core.EgressEntry
import com.example.core.EgressSummary
import com.example.core.ExportedDocument
import com.example.core.AuraReleaseManifest
import com.example.core.BacktrackReport
import com.example.core.BiasMirrorReport
import com.example.core.ButterflyReport
import com.example.core.ChaosLabReport
import com.example.core.GameTheoryReport
import com.example.core.LocalUsageMetrics
import com.example.core.ManipulationRadarReport
import com.example.core.PantheonPersona
import com.example.core.PantheonSession
import com.example.core.PreMortemReport
import com.example.core.RedTeamSession
import com.example.core.SynapseGraph
import com.example.core.BlindSpotReport
import com.example.core.BloxFruitCastReport
import com.example.core.BloxFruitSpec
import com.example.core.FirstPrinciplesReport
import com.example.core.MentalModelsReport
import com.example.core.NegotiationDojoReport
import com.example.core.PitchRoastReport
import com.example.core.SunkCostReport
import com.example.core.TimeMachineReport
import com.example.data.ChatMessageUiModel
import com.example.data.ChatThreadSummary

enum class LabSection(val label: String) {
    PANTHEON("4-Mind Debate"),
    MENTAL_MODELS("4 Lenses"),
    SUNK_COST_BREAKER("Sunk Cost"),
    PITCH_ROASTER("Pitch Roast"),
    BLOX_FRUITS("Fruit Lab"),
    NEGOTIATION_DOJO("Deal Dojo"),
    FIRST_PRINCIPLES("1st Principles"),
    BLIND_SPOT("Blind Spots"),
    TIME_MACHINE("Time Machine"),
    MANIPULATION_RADAR("Lie Radar"),
    CHAOS_LAB("Chaos Lab"),
    BIAS_MIRROR("Bias Mirror"),
    BUTTERFLY("Butterfly"),
    GAME_THEORY("Game Theory"),
    RED_TEAM("Red-Team"),
    PRE_MORTEM("Pre-Mortem"),
    BACKTRACK("Logic Check"),
    CHRONOS("Future Sim"),
    SYNAPSE("Mind Map"),
    POWER_TOOLS("Power Tools"),
    VISION("OCR & Pixels"),
    SWARM("Team Bots"),
    FIREWALL("Privacy Log"),
    DIFF("Compare"),
    EXPORT("Export"),
    INTENT("Smart Tips"),
    SPATIAL("3D View"),
    OFFLINE("Offline Mode"),
    VAULT("Safe Vault")
}

@Composable
fun FrontierLabScreen(
    swarmTemplates: List<SwarmWorkflowTemplate>,
    swarmRun: SwarmRunState,
    onRunSwarm: (SwarmWorkflowTemplate) -> Unit,
    onSendSwarmSummaryToChat: (String) -> Unit,
    threadsCount: Int,
    recentTopic: String?,
    workspaceFileCount: Int,
    skillsCount: Int,
    googleConnectedCount: Int,
    onLaunchPrompt: (String) -> Unit,
    onLaunchTab: (AuraTab) -> Unit,
    offlineStats: OfflineOptimizerStats,
    learnedShortcuts: List<LearnedShortcut>,
    lastOptimizationReport: OptimizationReport?,
    onAddShortcut: (String, String) -> Unit,
    onDeleteShortcut: (String) -> Unit,
    onOptimizeOffline: () -> Unit,
    vaultStatus: VaultStatus,
    vaultUnlocked: Boolean,
    vaultEntries: List<VaultEntry>,
    onUnlockVault: () -> Unit,
    onLockVault: () -> Unit,
    onAddVaultEntry: (String, VaultCategory, String) -> Unit,
    onDeleteVaultEntry: (String) -> Unit,
    onShredVault: () -> Unit,
    egressSummary: EgressSummary,
    egressEntries: List<EgressEntry>,
    onToggleAirGap: (Boolean) -> Unit,
    onExportEgressCsv: () -> Unit,
    onClearEgressLedger: () -> Unit,
    assistantMessages: List<ChatMessageUiModel>,
    threads: List<ChatThreadSummary>,
    usageMetrics: LocalUsageMetrics,
    lastExportedDocument: ExportedDocument?,
    isExportingThread: Boolean,
    onExportThread: (Long, String) -> Unit,
    onOpenDrawer: () -> Unit,
    pantheonSession: PantheonSession? = null,
    isPantheonRunning: Boolean = false,
    pantheonError: String? = null,
    onRunPantheon: (String, List<PantheonPersona>, Boolean) -> Unit = { _, _, _ -> },
    chronosSimulation: ChronosSimulation? = null,
    isChronosRunning: Boolean = false,
    chronosError: String? = null,
    onRunChronos: (String, String, String?) -> Unit = { _, _, _ -> },
    synapseGraph: SynapseGraph? = null,
    isSynapseRunning: Boolean = false,
    isSynapseDrilling: Boolean = false,
    synapseError: String? = null,
    onCrystallizeSynapse: (String) -> Unit = {},
    onDrillSynapseNode: (String) -> Unit = {},
    onBuildFrontierPptx: (String, String) -> Unit = { _, _ -> },
    redTeamSession: RedTeamSession? = null,
    isRedTeamRunning: Boolean = false,
    redTeamError: String? = null,
    onRunRedTeam: (String, String) -> Unit = { _, _ -> },
    preMortemReport: PreMortemReport? = null,
    isPreMortemRunning: Boolean = false,
    preMortemError: String? = null,
    onRunPreMortem: (String, String) -> Unit = { _, _ -> },
    backtrackReport: BacktrackReport? = null,
    isBacktrackRunning: Boolean = false,
    backtrackError: String? = null,
    onRunBacktrack: (String) -> Unit = {},
    biasMirrorReport: BiasMirrorReport? = null,
    isBiasMirrorRunning: Boolean = false,
    biasMirrorError: String? = null,
    onRunBiasMirror: (String) -> Unit = {},
    butterflyReport: ButterflyReport? = null,
    isButterflyRunning: Boolean = false,
    butterflyError: String? = null,
    onRunButterfly: (String, String) -> Unit = { _, _ -> },
    gameTheoryReport: GameTheoryReport? = null,
    isGameTheoryRunning: Boolean = false,
    gameTheoryError: String? = null,
    onRunGameTheory: (String) -> Unit = {},
    timeMachineReport: TimeMachineReport? = null,
    isTimeMachineRunning: Boolean = false,
    timeMachineError: String? = null,
    onRunTimeMachine: (String) -> Unit = {},
    radarReport: ManipulationRadarReport? = null,
    isRadarRunning: Boolean = false,
    radarError: String? = null,
    onRunRadar: (String) -> Unit = {},
    chaosReport: ChaosLabReport? = null,
    isChaosRunning: Boolean = false,
    chaosError: String? = null,
    onRunChaos: (String) -> Unit = {},
    dojoReport: NegotiationDojoReport? = null,
    isDojoRunning: Boolean = false,
    dojoError: String? = null,
    onRunDojo: (String) -> Unit = {},
    firstPrinciplesReport: FirstPrinciplesReport? = null,
    isFirstPrinciplesRunning: Boolean = false,
    firstPrinciplesError: String? = null,
    onRunFirstPrinciples: (String) -> Unit = {},
    blindSpotReport: BlindSpotReport? = null,
    isBlindSpotRunning: Boolean = false,
    blindSpotError: String? = null,
    onRunBlindSpot: (String) -> Unit = {},
    bloxFruitReport: BloxFruitCastReport? = null,
    isBloxFruitRunning: Boolean = false,
    bloxFruitError: String? = null,
    onCastBloxFruit: (BloxFruitSpec, BloxFruitSpec?, String) -> Unit = { _, _, _ -> },
    mentalModelsReport: MentalModelsReport? = null,
    isMentalModelsRunning: Boolean = false,
    mentalModelsError: String? = null,
    onRunMentalModels: (String) -> Unit = {},
    sunkCostReport: SunkCostReport? = null,
    isSunkCostRunning: Boolean = false,
    sunkCostError: String? = null,
    onRunSunkCost: (String) -> Unit = {},
    pitchRoastReport: PitchRoastReport? = null,
    isPitchRoastRunning: Boolean = false,
    pitchRoastError: String? = null,
    onRunPitchRoast: (String) -> Unit = {},
    initialSection: LabSection = LabSection.PANTHEON,
    initialSectionRequestKey: Int = 0,
    modifier: Modifier = Modifier
) {
    val sem = AuraThemeTokens.semantic
    val context = LocalContext.current
    var activeSection by remember { mutableStateOf(initialSection) }
    var showWhatsNewSheet by remember { mutableStateOf(false) }
    val tabRowState = rememberLazyListState()
    androidx.compose.runtime.LaunchedEffect(initialSectionRequestKey) {
        if (initialSectionRequestKey > 0) {
            activeSection = initialSection
        }
    }
    androidx.compose.runtime.LaunchedEffect(activeSection) {
        val idx = LabSection.entries.indexOf(activeSection)
        if (idx >= 0) {
            tabRowState.animateScrollToItem((idx - 1).coerceAtLeast(0))
        }
    }
    val activeSubtitle = remember(activeSection) {
        when (activeSection) {
            LabSection.PANTHEON -> "4 experts debate your exact question"
            LabSection.MENTAL_MODELS -> "Feynman, Chanakya, Taleb & Jobs decode 1 dilemma"
            LabSection.SUNK_COST_BREAKER -> "Bezos 80-yr regret test: Quit, Pivot or Double-Down"
            LabSection.PITCH_ROASTER -> "VC, Bored User & Strict Reviewer roast your pitch"
            LabSection.BLOX_FRUITS -> "12 Blox Fruits–inspired powers + 2-Fruit Fusion"
            LabSection.NEGOTIATION_DOJO -> "Opponent BATNA, traps & 3 counter-scripts"
            LabSection.FIRST_PRINCIPLES -> "Strip fake habits & rebuild 10x from atoms"
            LabSection.BLIND_SPOT -> "Find the unknown questions you forgot to ask"
            LabSection.TIME_MACHINE -> "Fork 3 alternate timelines of a past choice"
            LabSection.MANIPULATION_RADAR -> "5-axis guilt, urgency & bluff scanner"
            LabSection.CHAOS_LAB -> "Invert any goal & hit it with chaos shocks"
            LabSection.BIAS_MIRROR -> "Bias linter, confidence band & steelman view"
            LabSection.BUTTERFLY -> "1st, 2nd & 3rd-order ripples across time"
            LabSection.GAME_THEORY -> "Hidden incentives & 2×2 Nash matrix"
            LabSection.RED_TEAM -> "Attacks flaws first, then hardens your idea"
            LabSection.PRE_MORTEM -> "Traces how a plan could fail + early tripwires"
            LabSection.BACKTRACK -> "Scores each step & fixes where logic breaks"
            LabSection.CHRONOS -> "Compare 4 possible futures before deciding"
            LabSection.SYNAPSE -> "Turn rough notes into a clear mind map"
            LabSection.POWER_TOOLS -> "17 rare checks for traps, bias & strategy"
            LabSection.VISION -> "Read text & analyze images on-device"
            LabSection.SWARM -> "Run multi-step helper workflows"
            LabSection.FIREWALL -> "Live privacy log & Air-Gap toggle"
            LabSection.DIFF -> "Compare two replies side by side"
            LabSection.EXPORT -> "Save chats as clean reports & files"
            LabSection.INTENT -> "Smart tips based on live phone context"
            LabSection.SPATIAL -> "3D overview of your Aura workspace"
            LabSection.OFFLINE -> "Fast local shortcuts with zero internet"
            LabSection.VAULT -> "Locked encrypted vault for private notes"
        }
    }
    var motionState by remember { mutableStateOf("Stationary") }
    var contextTick by remember { mutableStateOf(0) }

    // Apply FLAG_SECURE while viewing the Zero-Trace Vault section to block screenshots & recordings
    DisposableEffect(activeSection) {
        val window = context.findHostActivity()?.window
        if (activeSection == LabSection.VAULT && window != null) {
            window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        }
        onDispose {
            if (activeSection == LabSection.VAULT && window != null) {
                window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
            }
        }
    }

    // Real foreground accelerometer motion classification when on Intent section
    DisposableEffect(activeSection) {
        if (activeSection != LabSection.INTENT) return@DisposableEffect onDispose {}
        val sm = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        val accel = sm?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        if (sm == null || accel == null) {
            motionState = "Sensor N/A"
            return@DisposableEffect onDispose {}
        }
        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                val x = event.values.getOrElse(0) { 0f }
                val y = event.values.getOrElse(1) { 0f }
                val z = event.values.getOrElse(2) { 0f }
                val mag = sqrt(x * x + y * y + z * z)
                val delta = abs(mag - SensorManager.GRAVITY_EARTH)
                motionState = when {
                    delta < 0.7f -> "Stationary"
                    delta < 2.2f -> "Handling"
                    else -> "Moving"
                }
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }
        sm.registerListener(listener, accel, SensorManager.SENSOR_DELAY_NORMAL)
        onDispose { sm.unregisterListener(listener) }
    }

    val snapshot = remember(contextTick, motionState, workspaceFileCount, googleConnectedCount, recentTopic) {
        ProactiveContextEngine.collectSnapshot(
            context = context,
            motionState = motionState,
            workspaceFileCount = workspaceFileCount,
            googleConnectedCount = googleConnectedCount,
            recentTopic = recentTopic
        )
    }
    val intentSuggestions = remember(snapshot) { ProactiveContextEngine.buildSuggestions(snapshot) }

    SkyBackdrop(modifier = modifier) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Top bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                IconButton(
                    onClick = onOpenDrawer,
                    modifier = Modifier.testTag("lab_menu_button")
                ) {
                    Icon(AuraIcons.Menu, contentDescription = "Open menu", modifier = Modifier.size(22.dp))
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Aura Tools",
                        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.SemiBold)
                    )
                    Text(
                        text = activeSubtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Surface(
                    shape = RoundedCornerShape(50),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(50))
                        .clickable { showWhatsNewSheet = true }
                        .testTag("lab_whats_new_chip")
                ) {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 12.dp)) {
                        Text(
                            text = "v${AuraReleaseManifest.CURRENT_VERSION} · NEW",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold, fontSize = 10.sp),
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            // Optimized virtualized section switcher pills with auto-scroll & NEW dot
            LazyRow(
                state = tabRowState,
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(LabSection.entries, key = { it.name }) { section ->
                    val selected = section == activeSection
                    val isNewEngine = section == LabSection.MENTAL_MODELS ||
                        section == LabSection.SUNK_COST_BREAKER ||
                        section == LabSection.PITCH_ROASTER ||
                        section == LabSection.BLOX_FRUITS ||
                        section == LabSection.NEGOTIATION_DOJO ||
                        section == LabSection.FIRST_PRINCIPLES ||
                        section == LabSection.BLIND_SPOT ||
                        section == LabSection.TIME_MACHINE ||
                        section == LabSection.MANIPULATION_RADAR ||
                        section == LabSection.CHAOS_LAB ||
                        section == LabSection.BIAS_MIRROR ||
                        section == LabSection.BUTTERFLY ||
                        section == LabSection.GAME_THEORY
                    Surface(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .clickable { activeSection = section }
                            .heightIn(min = 48.dp)
                            .testTag("lab_tab_${section.name.lowercase()}"),
                        shape = RoundedCornerShape(50),
                        color = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.surface.copy(alpha = 0.88f),
                        border = BorderStroke(1.dp, if (selected) MaterialTheme.colorScheme.onSurface else sem.hairline)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.padding(horizontal = 16.dp)
                        ) {
                            if (isNewEngine) {
                                Box(
                                    modifier = Modifier
                                        .size(6.dp)
                                        .clip(CircleShape)
                                        .background(if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.primary)
                                )
                            }
                            Text(
                                text = section.label,
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                                ),
                                color = if (selected) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            when (activeSection) {
                LabSection.PANTHEON -> PantheonSection(
                    session = pantheonSession,
                    isRunning = isPantheonRunning,
                    error = pantheonError,
                    onStartDebate = onRunPantheon,
                    onSendToChat = onSendSwarmSummaryToChat,
                    onBuildPptx = onBuildFrontierPptx,
                    modifier = Modifier.weight(1f)
                )
                LabSection.MENTAL_MODELS -> Box(modifier = Modifier.weight(1f)) {
                    MentalModelsSection(
                        report = mentalModelsReport,
                        isRunning = isMentalModelsRunning,
                        error = mentalModelsError,
                        onRun = onRunMentalModels,
                        onSendToChat = onSendSwarmSummaryToChat
                    )
                }
                LabSection.SUNK_COST_BREAKER -> Box(modifier = Modifier.weight(1f)) {
                    SunkCostSection(
                        report = sunkCostReport,
                        isRunning = isSunkCostRunning,
                        error = sunkCostError,
                        onRun = onRunSunkCost,
                        onSendToChat = onSendSwarmSummaryToChat
                    )
                }
                LabSection.PITCH_ROASTER -> Box(modifier = Modifier.weight(1f)) {
                    PitchRoasterSection(
                        report = pitchRoastReport,
                        isRunning = isPitchRoastRunning,
                        error = pitchRoastError,
                        onRun = onRunPitchRoast,
                        onSendToChat = onSendSwarmSummaryToChat
                    )
                }
                LabSection.BLOX_FRUITS -> Box(modifier = Modifier.weight(1f)) {
                    BloxFruitLabSection(
                        report = bloxFruitReport,
                        isRunning = isBloxFruitRunning,
                        error = bloxFruitError,
                        onCast = onCastBloxFruit,
                        onSendToChat = onSendSwarmSummaryToChat
                    )
                }
                LabSection.NEGOTIATION_DOJO -> Box(modifier = Modifier.weight(1f)) {
                    NegotiationDojoSection(
                        report = dojoReport,
                        isRunning = isDojoRunning,
                        error = dojoError,
                        onRun = onRunDojo,
                        onSendToChat = onSendSwarmSummaryToChat
                    )
                }
                LabSection.FIRST_PRINCIPLES -> Box(modifier = Modifier.weight(1f)) {
                    FirstPrinciplesSection(
                        report = firstPrinciplesReport,
                        isRunning = isFirstPrinciplesRunning,
                        error = firstPrinciplesError,
                        onRun = onRunFirstPrinciples,
                        onSendToChat = onSendSwarmSummaryToChat
                    )
                }
                LabSection.BLIND_SPOT -> Box(modifier = Modifier.weight(1f)) {
                    BlindSpotSection(
                        report = blindSpotReport,
                        isRunning = isBlindSpotRunning,
                        error = blindSpotError,
                        onRun = onRunBlindSpot,
                        onSendToChat = onSendSwarmSummaryToChat
                    )
                }
                LabSection.TIME_MACHINE -> TimeMachineSection(
                    report = timeMachineReport,
                    isRunning = isTimeMachineRunning,
                    error = timeMachineError,
                    onRun = onRunTimeMachine,
                    onSendToChat = onSendSwarmSummaryToChat,
                    modifier = Modifier.weight(1f)
                )
                LabSection.MANIPULATION_RADAR -> ManipulationRadarSection(
                    report = radarReport,
                    isRunning = isRadarRunning,
                    error = radarError,
                    onRun = onRunRadar,
                    onSendToChat = onSendSwarmSummaryToChat,
                    modifier = Modifier.weight(1f)
                )
                LabSection.CHAOS_LAB -> ChaosLabSection(
                    report = chaosReport,
                    isRunning = isChaosRunning,
                    error = chaosError,
                    onRun = onRunChaos,
                    onSendToChat = onSendSwarmSummaryToChat,
                    modifier = Modifier.weight(1f)
                )
                LabSection.BIAS_MIRROR -> BiasMirrorSection(
                    report = biasMirrorReport,
                    isRunning = isBiasMirrorRunning,
                    error = biasMirrorError,
                    onRun = onRunBiasMirror,
                    onSendToChat = onSendSwarmSummaryToChat,
                    modifier = Modifier.weight(1f)
                )
                LabSection.BUTTERFLY -> ButterflySection(
                    report = butterflyReport,
                    isRunning = isButterflyRunning,
                    error = butterflyError,
                    onRun = onRunButterfly,
                    onSendToChat = onSendSwarmSummaryToChat,
                    modifier = Modifier.weight(1f)
                )
                LabSection.GAME_THEORY -> GameTheorySection(
                    report = gameTheoryReport,
                    isRunning = isGameTheoryRunning,
                    error = gameTheoryError,
                    onRun = onRunGameTheory,
                    onSendToChat = onSendSwarmSummaryToChat,
                    modifier = Modifier.weight(1f)
                )
                LabSection.RED_TEAM -> RedTeamSection(
                    session = redTeamSession,
                    isRunning = isRedTeamRunning,
                    error = redTeamError,
                    onRun = onRunRedTeam,
                    onSendToChat = onSendSwarmSummaryToChat,
                    modifier = Modifier.weight(1f)
                )
                LabSection.PRE_MORTEM -> PreMortemSection(
                    report = preMortemReport,
                    isRunning = isPreMortemRunning,
                    error = preMortemError,
                    onRun = onRunPreMortem,
                    onSendToChat = onSendSwarmSummaryToChat,
                    modifier = Modifier.weight(1f)
                )
                LabSection.BACKTRACK -> BacktrackSection(
                    report = backtrackReport,
                    isRunning = isBacktrackRunning,
                    error = backtrackError,
                    onRun = onRunBacktrack,
                    onSendToChat = onSendSwarmSummaryToChat,
                    modifier = Modifier.weight(1f)
                )
                LabSection.CHRONOS -> ChronosSection(
                    simulation = chronosSimulation,
                    isRunning = isChronosRunning,
                    error = chronosError,
                    onSimulate = onRunChronos,
                    onSendToChat = onSendSwarmSummaryToChat,
                    onBuildPptx = onBuildFrontierPptx,
                    modifier = Modifier.weight(1f)
                )
                LabSection.SYNAPSE -> SynapseSection(
                    graph = synapseGraph,
                    isRunning = isSynapseRunning,
                    isDrilling = isSynapseDrilling,
                    error = synapseError,
                    onCrystallize = onCrystallizeSynapse,
                    onDrillNode = onDrillSynapseNode,
                    onSendToChat = onSendSwarmSummaryToChat,
                    modifier = Modifier.weight(1f)
                )
                LabSection.POWER_TOOLS -> PowerToolsSection(
                    onLaunchPrompt = onLaunchPrompt,
                    modifier = Modifier.weight(1f)
                )
                LabSection.VISION -> VisionOcrSection(
                    onSendToChat = onSendSwarmSummaryToChat,
                    modifier = Modifier.weight(1f)
                )
                LabSection.SWARM -> SwarmSection(
                    templates = swarmTemplates,
                    swarmRun = swarmRun,
                    onRunSwarm = onRunSwarm,
                    onSendSummaryToChat = onSendSwarmSummaryToChat
                )
                LabSection.FIREWALL -> FirewallSection(
                    summary = egressSummary,
                    entries = egressEntries,
                    onToggleAirGap = onToggleAirGap,
                    onExportCsv = onExportEgressCsv,
                    onClearLedger = onClearEgressLedger,
                    modifier = Modifier.weight(1f)
                )
                LabSection.DIFF -> DiffSection(
                    assistantMessages = assistantMessages,
                    modifier = Modifier.weight(1f)
                )
                LabSection.EXPORT -> ExportSection(
                    threads = threads,
                    metrics = usageMetrics,
                    lastExport = lastExportedDocument,
                    isExporting = isExportingThread,
                    onExportThread = onExportThread,
                    modifier = Modifier.weight(1f)
                )
                LabSection.INTENT -> IntentSection(
                    snapshot = snapshot,
                    suggestions = intentSuggestions,
                    onRefresh = { contextTick++ },
                    onLaunchPrompt = onLaunchPrompt
                )
                LabSection.SPATIAL -> LazyColumn(
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item {
                        SpatialWorkspaceView(
                            threadsCount = threadsCount,
                            filesCount = workspaceFileCount,
                            skillsCount = skillsCount,
                            connectorsConnectedCount = googleConnectedCount,
                            vaultEntryCount = vaultStatus.entryCount,
                            onLaunchTab = onLaunchTab,
                            onJumpToVault = { activeSection = LabSection.VAULT }
                        )
                    }
                }
                LabSection.OFFLINE -> OfflineSection(
                    stats = offlineStats,
                    shortcuts = learnedShortcuts,
                    lastReport = lastOptimizationReport,
                    onAddShortcut = onAddShortcut,
                    onDeleteShortcut = onDeleteShortcut,
                    onOptimize = onOptimizeOffline,
                    onRunShortcut = onLaunchPrompt
                )
                LabSection.VAULT -> VaultSection(
                    status = vaultStatus,
                    unlocked = vaultUnlocked,
                    entries = vaultEntries,
                    onUnlock = onUnlockVault,
                    onLock = onLockVault,
                    onAddEntry = onAddVaultEntry,
                    onDeleteEntry = onDeleteVaultEntry,
                    onShred = onShredVault
                )
            }
        }
    }

    if (showWhatsNewSheet) {
        AuraWhatsNewSheet(onDismiss = { showWhatsNewSheet = false })
    }
}

// ---------------------------------------------------------------------------
// 1. Cross-App Agentic Swarm Section
// ---------------------------------------------------------------------------

@Composable
private fun SwarmSection(
    templates: List<SwarmWorkflowTemplate>,
    swarmRun: SwarmRunState,
    onRunSwarm: (SwarmWorkflowTemplate) -> Unit,
    onSendSummaryToChat: (String) -> Unit
) {
    val sem = AuraThemeTokens.semantic
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            SkyGlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 20.dp) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "Multi-Agent Swarm Studio",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold)
                    )
                    Text(
                        text = "Runs safe read-only steps across Workspace, Terminal, Connectors & 105B-Inspired Tools in parallel — and pauses external/mutating steps for your approval.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        items(templates, key = { it.id }) { tpl ->
            val isActive = swarmRun.workflowId == tpl.id
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
                border = BorderStroke(1.dp, if (isActive) MaterialTheme.colorScheme.primary.copy(alpha = 0.45f) else sem.hairline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        AuraIconBadge(
                            icon = AuraIcons.Connectors,
                            tint = MaterialTheme.colorScheme.primary,
                            selected = isActive
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = tpl.title,
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
                            )
                            Text(
                                text = tpl.subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = sem.sageWash
                        ) {
                            Text(
                                text = tpl.badge,
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp, fontWeight = FontWeight.SemiBold),
                                color = sem.sageInk,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                            )
                        }
                    }

                    Button(
                        onClick = { onRunSwarm(tpl) },
                        enabled = !swarmRun.isRunning,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.onSurface,
                            contentColor = MaterialTheme.colorScheme.surface
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("run_swarm_${tpl.id}")
                    ) {
                        if (isActive && swarmRun.isRunning) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.surface
                            )
                            Spacer(Modifier.width(8.dp))
                            Text("Running parallel agents…")
                        } else {
                            Icon(Icons.Outlined.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(if (isActive) "Re-run Swarm" else "Run Swarm")
                        }
                    }
                }
            }
        }

        if (swarmRun.steps.isNotEmpty()) {
            item {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
                    border = BorderStroke(1.dp, sem.hairline),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Live Execution: ${swarmRun.workflowTitle}",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
                        )
                        swarmRun.steps.forEach { step ->
                            val (bg, ink) = when (step.status) {
                                SwarmStepStatus.DONE -> sem.sageWash to sem.sageInk
                                SwarmStepStatus.RUNNING -> MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.primary
                                SwarmStepStatus.NEEDS_APPROVAL -> sem.ochreWash to sem.ochreInk
                                SwarmStepStatus.FAILED -> sem.terracottaWash to sem.terracottaInk
                                SwarmStepStatus.IDLE -> MaterialTheme.colorScheme.surfaceVariant to MaterialTheme.colorScheme.onSurfaceVariant
                            }
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.38f))
                                    .padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = "${step.agentRole} · ${step.label}",
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                        modifier = Modifier.weight(1f)
                                    )
                                    Surface(shape = RoundedCornerShape(50), color = bg) {
                                        Text(
                                            text = if (step.durationMs > 0L) "${step.status.name} · ${step.durationMs}ms" else step.status.name,
                                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp, fontWeight = FontWeight.SemiBold),
                                            color = ink,
                                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                                if (step.outputPreview.isNotBlank()) {
                                    Text(
                                        text = step.outputPreview,
                                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = MonoFontFamily, fontSize = 11.sp),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 4,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }

                        if (swarmRun.summaryMarkdown.isNotBlank() && !swarmRun.isRunning) {
                            OutlinedButton(
                                onClick = { onSendSummaryToChat(swarmRun.summaryMarkdown) },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                            ) {
                                Icon(AuraIcons.SparkTools, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Open Rich Report in Chat")
                            }
                        }
                    }
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------
// 2. Context-Aware Proactive Intent Engine Section
// ---------------------------------------------------------------------------

@Composable
private fun IntentSection(
    snapshot: DeviceContextSnapshot,
    suggestions: List<ProactiveIntentSuggestion>,
    onRefresh: () -> Unit,
    onLaunchPrompt: (String) -> Unit
) {
    val sem = AuraThemeTokens.semantic
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            SkyGlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 20.dp) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Live Device Context",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold)
                            )
                            Text(
                                text = "Real Android signals surface your likely next task before typing.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(onClick = onRefresh) {
                            Icon(AuraIcons.Refresh, contentDescription = "Refresh context", modifier = Modifier.size(18.dp))
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ContextStatTile("Battery", if (snapshot.batteryPercent >= 0) "${snapshot.batteryPercent}%" else "—", if (snapshot.isCharging) "Charging" else "Unplugged", Modifier.weight(1f))
                        ContextStatTile("Network", snapshot.networkLabel, if (snapshot.isOnline) "Ready" else "Offline", Modifier.weight(1f))
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ContextStatTile("Free RAM", "${snapshot.availableRamMb} MB", "of ${snapshot.totalRamMb} MB", Modifier.weight(1f))
                        ContextStatTile("Motion", snapshot.motionState, snapshot.periodLabel, Modifier.weight(1f))
                    }
                }
            }
        }

        items(suggestions, key = { it.id }) { sug ->
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .clickable { onLaunchPrompt(sug.promptToRun) }
                    .testTag("intent_card_${sug.id}"),
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
                border = BorderStroke(1.dp, sem.hairline)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    AuraIconBadge(icon = AuraIcons.Bolt, tint = MaterialTheme.colorScheme.primary)
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = sug.title,
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f)
                            ) {
                                Text(
                                    text = sug.badge,
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp, fontWeight = FontWeight.SemiBold),
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                        Text(
                            text = sug.reason,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Icon(AuraIcons.ArrowUpRight, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

@Composable
private fun ContextStatTile(label: String, value: String, sub: String, modifier: Modifier = Modifier) {
    val sem = AuraThemeTokens.semantic
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
        border = BorderStroke(1.dp, sem.hairline),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(label.uppercase(), style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp), color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(value, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold, fontFeatureSettings = "tnum"))
            Text(sub, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

// ---------------------------------------------------------------------------
// 3. Adaptive Offline AI & Self-Optimizer Section
// ---------------------------------------------------------------------------

@Composable
private fun OfflineSection(
    stats: OfflineOptimizerStats,
    shortcuts: List<LearnedShortcut>,
    lastReport: OptimizationReport?,
    onAddShortcut: (String, String) -> Unit,
    onDeleteShortcut: (String) -> Unit,
    onOptimize: () -> Unit,
    onRunShortcut: (String) -> Unit
) {
    val sem = AuraThemeTokens.semantic
    var triggerInput by remember { mutableStateOf("") }
    var actionInput by remember { mutableStateOf("") }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            SkyGlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 20.dp) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Adaptive Offline Engine", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold))
                            Text(
                                "Learns local shortcuts & keyword indexes strictly on-device with zero internet.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = if (stats.healthLabel == "Optimized") sem.sageWash else sem.ochreWash
                        ) {
                            Text(
                                stats.healthLabel,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = if (stats.healthLabel == "Optimized") sem.sageInk else sem.ochreInk,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ContextStatTile("Shortcuts", "${stats.shortcutCount}", "${stats.indexedKeywordCount} keywords", Modifier.weight(1f))
                        ContextStatTile("Local Index", "${stats.memoryFileBytes / 1024} KB", "${stats.availableRamMb} MB RAM free", Modifier.weight(1f))
                    }

                    Button(
                        onClick = onOptimize,
                        shape = RoundedCornerShape(13.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.onSurface,
                            contentColor = MaterialTheme.colorScheme.surface
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("optimize_offline_button")
                    ) {
                        Icon(AuraIcons.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Optimize & Self-Heal Index")
                    }

                    if (lastReport != null) {
                        Text(
                            text = "Last pass: removed ${lastReport.removedDuplicates} dupes, pruned ${lastReport.prunedStaleEntries} stale logs, indexed ${lastReport.rebuiltKeywords} keywords.",
                            style = MaterialTheme.typography.labelSmall,
                            color = sem.sageInk
                        )
                    }
                }
            }
        }

        // Train custom offline shortcut
        item {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
                border = BorderStroke(1.dp, sem.hairline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Teach Offline Shortcut", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold))
                    OutlinedTextField(
                        value = triggerInput,
                        onValueChange = { triggerInput = it },
                        label = { Text("Trigger phrase (e.g. morning check)") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = actionInput,
                        onValueChange = { actionInput = it },
                        label = { Text("Command or prompt to run") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Button(
                        onClick = {
                            if (triggerInput.isNotBlank() && actionInput.isNotBlank()) {
                                onAddShortcut(triggerInput, actionInput)
                                triggerInput = ""
                                actionInput = ""
                            }
                        },
                        enabled = triggerInput.isNotBlank() && actionInput.isNotBlank(),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                    ) {
                        Icon(AuraIcons.Plus, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Save Local Shortcut")
                    }
                }
            }
        }

        items(shortcuts, key = { it.id }) { sc ->
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
                border = BorderStroke(1.dp, sem.hairline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onRunShortcut(sc.responseOrCommand) }
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(sc.triggerPhrase, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold))
                        Text(
                            "${sc.responseOrCommand} · ${sc.hitCount} uses",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    IconButton(onClick = { onDeleteShortcut(sc.id) }) {
                        Icon(AuraIcons.Trash, contentDescription = "Delete shortcut", tint = sem.terracottaInk, modifier = Modifier.size(18.dp))
                    }
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------
// 4. Hardware-Backed Zero-Trace Vault Section
// ---------------------------------------------------------------------------

@Composable
private fun VaultSection(
    status: VaultStatus,
    unlocked: Boolean,
    entries: List<VaultEntry>,
    onUnlock: () -> Unit,
    onLock: () -> Unit,
    onAddEntry: (String, VaultCategory, String) -> Unit,
    onDeleteEntry: (String) -> Unit,
    onShred: () -> Unit
) {
    val sem = AuraThemeTokens.semantic
    val context = LocalContext.current
    var showShredDialog by remember { mutableStateOf(false) }
    var titleInput by remember { mutableStateOf("") }
    var contentInput by remember { mutableStateOf("") }
    var selectedCat by remember { mutableStateOf(VaultCategory.NOTE) }

    val authLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { res ->
        if (res.resultCode == Activity.RESULT_OK) {
            onUnlock()
        }
    }

    fun triggerUnlock() {
        val km = context.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
        @Suppress("DEPRECATION")
        val intent = if (km?.isDeviceSecure == true) {
            km.createConfirmDeviceCredentialIntent("Unlock Zero-Trace Vault", "Verify device lock to decrypt local secrets")
        } else null
        if (intent != null) {
            runCatching { authLauncher.launch(intent) }.onFailure { onUnlock() }
        } else {
            onUnlock()
        }
    }

    if (showShredDialog) {
        AlertDialog(
            onDismissRequest = { showShredDialog = false },
            title = { Text("Zero-Trace Cryptographic Shred?") },
            text = { Text("This deletes the Android Keystore master key and overwrites the encrypted vault file. Stored secrets cannot be recovered.") },
            confirmButton = {
                Button(
                    onClick = {
                        showShredDialog = false
                        onShred()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = sem.terracottaInk, contentColor = Color.White)
                ) {
                    Text("Shred Permanently")
                }
            },
            dismissButton = {
                TextButton(onClick = { showShredDialog = false }) { Text("Cancel") }
            }
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            SkyGlassCard(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = 20.dp,
                borderColor = if (unlocked) sem.sageBorder else sem.hairline
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        AuraIconBadge(
                            icon = AuraIcons.Shield,
                            tint = if (unlocked) sem.sageInk else MaterialTheme.colorScheme.primary,
                            selected = unlocked
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Zero-Trace Vault", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold))
                            Text(
                                "${status.algorithm} · ${status.hardwareBacking} · Screenshot Blocked",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Text(
                        text = "Stored only in app-private noBackupFilesDir — never synced to cloud backup and never sent to any AI model.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = { if (unlocked) onLock() else triggerUnlock() },
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.onSurface,
                                contentColor = MaterialTheme.colorScheme.surface
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("vault_lock_toggle_button")
                        ) {
                            Text(if (unlocked) "Lock Vault" else "Unlock (${status.entryCount})")
                        }
                        OutlinedButton(
                            onClick = { showShredDialog = true },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Text("Shred", color = sem.terracottaInk)
                        }
                    }
                }
            }
        }

        if (unlocked) {
            item {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
                    border = BorderStroke(1.dp, sem.hairline),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Add Encrypted Secret", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            VaultCategory.entries.forEach { cat ->
                                val active = cat == selectedCat
                                Surface(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(50))
                                        .clickable { selectedCat = cat }
                                        .heightIn(min = 48.dp),
                                    shape = RoundedCornerShape(50),
                                    color = if (active) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant
                                ) {
                                    Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 12.dp)) {
                                        Text(
                                            cat.label,
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                            color = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                        OutlinedTextField(
                            value = titleInput,
                            onValueChange = { titleInput = it },
                            label = { Text("Title (e.g. HDFC Savings, Recovery Key)") },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = contentInput,
                            onValueChange = { contentInput = it },
                            label = { Text("Secret value (encrypted with AES-256-GCM)") },
                            visualTransformation = PasswordVisualTransformation(),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        )
                        Button(
                            onClick = {
                                if (titleInput.isNotBlank() && contentInput.isNotBlank()) {
                                    onAddEntry(titleInput, selectedCat, contentInput)
                                    titleInput = ""
                                    contentInput = ""
                                }
                            },
                            enabled = titleInput.isNotBlank() && contentInput.isNotBlank(),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                        ) {
                            Text("Encrypt & Store Locally")
                        }
                    }
                }
            }

            if (entries.isEmpty()) {
                item {
                    Text(
                        text = "Vault is empty. Add your first encrypted note above.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 6.dp)
                    )
                }
            } else {
                items(entries, key = { it.id }) { entry ->
                    var reveal by remember(entry.id) { mutableStateOf(false) }
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
                        border = BorderStroke(1.dp, sem.sageBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(entry.title, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold))
                                    Text(entry.category.label, style = MaterialTheme.typography.labelSmall, color = sem.sageInk)
                                }
                                IconButton(onClick = { onDeleteEntry(entry.id) }) {
                                    Icon(AuraIcons.Trash, contentDescription = "Delete secret", tint = sem.terracottaInk, modifier = Modifier.size(18.dp))
                                }
                            }
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = sem.codeSurface,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { reveal = !reveal }
                                    .heightIn(min = 48.dp)
                            ) {
                                Box(
                                    contentAlignment = Alignment.CenterStart,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                                ) {
                                    Text(
                                        text = if (reveal) entry.content else "••••••••••••  (tap to reveal)",
                                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = MonoFontFamily),
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private data class LabPowerToolSpec(
    val id: String,
    val tag: String,
    val title: String,
    val simpleDesc: String,
    val inputHint: String,
    val examplePrompt: String,
    val promptPrefix: String
)

@Composable
private fun PowerToolsSection(
    onLaunchPrompt: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val sem = AuraThemeTokens.semantic
    val primary = MaterialTheme.colorScheme.primary

    val tools = remember {
        listOf(
            LabPowerToolSpec(
                id = "adversarial-negotiator",
                tag = "MONEY & DEALS",
                title = "Salary & Deal Negotiator",
                simpleDesc = "Helps you ask for higher salary, lower rent, or better client rates with ready-to-send WhatsApp & email replies.",
                inputHint = "Paste your current offer, rent quote, or client price...",
                examplePrompt = "Use adversarial-negotiator skill: I got a job offer of ₹12 LPA, I want ₹15 LPA. Give me step-by-step counter moves and a polite firm email + WhatsApp script.",
                promptPrefix = "Use adversarial-negotiator skill on this deal/offer and give me counter-moves + ready-to-send scripts:\n"
            ),
            LabPowerToolSpec(
                id = "contract-loophole-hunter",
                tag = "LEGAL CHECK",
                title = "Contract & Offer Trap Finder",
                simpleDesc = "Reads job offers, rent agreements, and terms to spot hidden fees, unfair rules, and risky fine print.",
                inputHint = "Paste any agreement text or describe what you are signing...",
                examplePrompt = "Use contract-loophole-hunter skill: Check common hidden traps in a startup employment offer (non-compete, IP clause, notice period, variable pay) and write safer replacement lines.",
                promptPrefix = "Use contract-loophole-hunter skill to find hidden traps and unfair rules in this text:\n"
            ),
            LabPowerToolSpec(
                id = "forensic-deepfake-lie-detector",
                tag = "FAKE CHECK",
                title = "Fake Screenshot & Scam Checker",
                simpleDesc = "Checks if a screenshot, receipt, PDF, or viral claim is edited, AI-made, or fake using file & web checks.",
                inputHint = "Paste the suspicious message, link, or filename in workspace...",
                examplePrompt = "Use forensic-deepfake-lie-detector skill: Someone sent me an urgent UPI/bank receipt claiming payment succeeded. Explain what clues & file metadata to check right now.",
                promptPrefix = "Use forensic-deepfake-lie-detector skill to verify if this is real or fake:\n"
            ),
            LabPowerToolSpec(
                id = "osint-surface-mapper",
                tag = "SITE SAFETY",
                title = "Website & Company Safety Check",
                simpleDesc = "Checks any website's real security, SSL lock, and fake-email risk in seconds before you trust or pay it.",
                inputHint = "Enter domain name (e.g., example.com)...",
                examplePrompt = "Use osint-surface-mapper skill: Run passive DNS, headers, and SSL safety checks on cloudflare.com and show the security report in simple language.",
                promptPrefix = "Use osint-surface-mapper skill to check the safety and email-spoof risk of this website/domain:\n"
            ),
            LabPowerToolSpec(
                id = "dark-ux-subscription-escape",
                tag = "REFUND HELP",
                title = "Cancel Stuck Subscriptions & Refunds",
                simpleDesc = "Finds hidden cancel pages and writes strong refund or bank-dispute emails when apps keep charging you.",
                inputHint = "Enter app/service name & what they charged you...",
                examplePrompt = "Use dark-ux-subscription-escape skill: An app auto-renewed my ₹1,499 subscription without clear warning and won't show a cancel button. Find the cancellation route and draft a strong refund email.",
                promptPrefix = "Use dark-ux-subscription-escape skill to help me cancel and claim a refund for:\n"
            ),
            LabPowerToolSpec(
                id = "salary-equity-tax-architect",
                tag = "IN-HAND CASH",
                title = "Real In-Hand Salary & Tax Calculator",
                simpleDesc = "Turns confusing CTC packages into exact monthly cash in hand, checks ESOP traps, and compares Old vs New tax.",
                inputHint = "Enter CTC, base pay, bonus, or ESOP details...",
                examplePrompt = "Use salary-equity-tax-architect skill: Break down an ₹18 LPA CTC (₹13L base + ₹2L variable + ₹3L ESOP) into real monthly take-home pay under Old vs New tax regime.",
                promptPrefix = "Use salary-equity-tax-architect skill to calculate real monthly cash & tax for:\n"
            ),
            LabPowerToolSpec(
                id = "reverse-prompt-anti-slop",
                tag = "REALITY CHECK",
                title = "Plan & Idea Reality Check",
                simpleDesc = "Stress-tests your business, app, or career plan to find what could fail in 6 months — zero sugarcoating.",
                inputHint = "Describe your idea, business, or big decision...",
                examplePrompt = "Use reverse-prompt-anti-slop skill: Reality-check my plan to start a local tiffin & diet meal delivery app in a tier-2 Indian city. Show 4 ways it could fail and exact break-even numbers.",
                promptPrefix = "Use reverse-prompt-anti-slop skill to run a brutal reality check on this plan:\n"
            ),
            LabPowerToolSpec(
                id = "ghost-footprint-eraser",
                tag = "PRIVACY",
                title = "Online Privacy & Data Cleaner",
                simpleDesc = "Spots hidden tracking links, risky app permissions, and writes emails to delete your personal data from websites.",
                inputHint = "Paste suspicious link/token or name the site holding your data...",
                examplePrompt = "Use ghost-footprint-eraser skill: Audit common tracking links & file metadata risks, and write a clean data-deletion email I can send to spammy data brokers.",
                promptPrefix = "Use ghost-footprint-eraser skill to clean up privacy & write a data deletion request for:\n"
            ),
            LabPowerToolSpec(
                id = "epistemic-humility-auditor",
                tag = "TRUTH CHECK",
                title = "Confidence & Unknowns Auditor",
                simpleDesc = "Shows a calibrated confidence range, lists what you don't know yet, and gives one test to prove your belief wrong.",
                inputHint = "Paste any claim, prediction, or decision belief...",
                examplePrompt = "Use epistemic-humility-auditor skill: I think learning AI automation agents will replace 80% of junior dev jobs in 18 months. Audit my confidence band, unknowns, and falsification test.",
                promptPrefix = "Use epistemic-humility-auditor skill to audit confidence and unknowns in:\n"
            ),
            LabPowerToolSpec(
                id = "steelman-opponent",
                tag = "COUNTER-VIEW",
                title = "Bulletproof Steelman Against Me",
                simpleDesc = "Builds the smartest, strongest argument against your favorite choice — zero weak strawmen, pure clarity.",
                inputHint = "State your opinion, choice, or strategy...",
                examplePrompt = "Use steelman-opponent skill: I want to drop my safe backup plan and go all-in on one niche mobile app. Give me the strongest possible counter-argument.",
                promptPrefix = "Use steelman-opponent skill to build the strongest counter-argument against:\n"
            ),
            LabPowerToolSpec(
                id = "cognitive-bias-linter",
                tag = "BIAS LINT",
                title = "Cognitive Bias Code Linter",
                simpleDesc = "Flags hidden mental traps (sunk cost, anchoring, confirmation bias) in your text and rewrites it objectively.",
                inputHint = "Paste a message, excuse, or reasoning paragraph...",
                examplePrompt = "Use cognitive-bias-linter skill: We already spent 6 months and ₹2 lakh on this idea so we can't quit now, and my 3 friends love it. Lint my biases and rewrite objectively.",
                promptPrefix = "Use cognitive-bias-linter skill to lint hidden biases in:\n"
            ),
            LabPowerToolSpec(
                id = "game-theory-nash-mapper",
                tag = "STRATEGY",
                title = "Incentive & Nash Equilibrium Map",
                simpleDesc = "Decodes what players actually want vs say, spots bluffs, builds a 2×2 payoff grid, and picks the dominant move.",
                inputHint = "Describe the negotiation, rivalry, or multi-party scenario...",
                examplePrompt = "Use game-theory-nash-mapper skill: Two competing local coaching centers are debating cutting prices by 40%. Map hidden incentives, 2x2 Nash equilibrium, and the dominant move.",
                promptPrefix = "Use game-theory-nash-mapper skill to decode incentives and Nash equilibrium for:\n"
            ),
            LabPowerToolSpec(
                id = "butterfly-second-order",
                tag = "RIPPLES",
                title = "Butterfly 3-Order Ripple Sim",
                simpleDesc = "Forecasts Day 1–30, Month 2–6, and Year 1–3 ripple waves plus Goodhart's Law traps before you act.",
                inputHint = "Enter an action, rule change, or life move...",
                examplePrompt = "Use butterfly-second-order skill: What are the 1st, 2nd, and 3rd-order ripples if a startup pays engineers strictly by lines of code written?",
                promptPrefix = "Use butterfly-second-order skill to simulate 1st/2nd/3rd-order ripples for:\n"
            ),
            LabPowerToolSpec(
                id = "fermi-back-of-envelope",
                tag = "ESTIMATOR",
                title = "Fermi Math Estimator",
                simpleDesc = "Breaks wild questions into Low/Base/High factors verified by the sandbox calculator and spots the key bottleneck.",
                inputHint = "Ask any size, cost, market, or capacity question...",
                examplePrompt = "Use fermi-back-of-envelope skill: Estimate how many cups of chai are sold daily across Delhi NCR with Low/Base/High bounds and exact math.",
                promptPrefix = "Use fermi-back-of-envelope skill to estimate with verified bounds:\n"
            ),
            LabPowerToolSpec(
                id = "counterfactual-time-machine",
                tag = "TIME FORK",
                title = "Counter-Factual Time Machine",
                simpleDesc = "Forks 3 alternate timelines of a past choice, exposes hidden costs, and turns regret into today's best move.",
                inputHint = "Describe a past decision, mistake, or missed chance...",
                examplePrompt = "Use counterfactual-time-machine skill: I skipped launching my side project last year to stay safe. Fork 3 alternate timelines with hidden costs and today's move.",
                promptPrefix = "Use counterfactual-time-machine skill to fork 3 alternate timelines for:\n"
            ),
            LabPowerToolSpec(
                id = "manipulation-radar",
                tag = "LIE RADAR",
                title = "Lie & Manipulation Radar",
                simpleDesc = "Scores any DM, email, pitch, or forward on 5 pressure axes (urgency, guilt, bait, vague proof, hidden ask) + drafts 3 replies.",
                inputHint = "Paste the suspicious message, email, or sales pitch...",
                examplePrompt = "Use manipulation-radar skill: Scan this pitch — 'Only 2 seats left tonight! If you were serious about your career you wouldn't overthink ₹9,999. Pay in 15 mins.'",
                promptPrefix = "Use manipulation-radar skill to decode hidden manipulation and draft 3 replies for:\n"
            ),
            LabPowerToolSpec(
                id = "munger-inversion-chaos",
                tag = "CHAOS LAB",
                title = "Inversion & Chaos Stress-Test",
                simpleDesc = "Solves goals backwards (5 guaranteed ways to fail), converts them to hard rules, and runs 4 brutal chaos shocks.",
                inputHint = "Enter a big goal you want to bulletproof...",
                examplePrompt = "Use munger-inversion-chaos skill: Invert my goal of hitting 10,000 real monthly users on my Android app with zero ad spend in 6 months.",
                promptPrefix = "Use munger-inversion-chaos skill to invert and chaos-test this goal:\n"
            )
        )
    }

    var expandedId by remember { mutableStateOf<String?>(tools.first().id) }
    var draftInputs by remember { mutableStateOf<Map<String, String>>(emptyMap()) }

    LazyColumn(
        modifier = modifier,
        contentPadding = PaddingValues(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            SkyGlassCard(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = 20.dp,
                borderColor = sem.sageBorder
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "Rare Power Tools",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Practical real-world tools ordinary chatbots can't do — tap any card below, type your details (or try an example), and run it directly in Chat.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        items(tools, key = { it.id }) { tool ->
            val expanded = expandedId == tool.id
            val inputVal = draftInputs[tool.id].orEmpty()
            val (tint, wash) = when (tool.tag) {
                "MONEY & DEALS", "IN-HAND CASH" -> sem.ochreInk to sem.ochreWash
                "LEGAL CHECK", "REFUND HELP" -> sem.terracottaInk to sem.terracottaWash
                "SITE SAFETY", "PRIVACY" -> sem.sageInk to sem.sageWash
                "FAKE CHECK" -> sem.accentCyan to sem.accentCyan.copy(alpha = 0.14f)
                else -> primary to primary.copy(alpha = 0.12f)
            }
            val icon = when (tool.tag) {
                "LEGAL CHECK", "SITE SAFETY", "PRIVACY" -> AuraIcons.Shield
                "FAKE CHECK" -> AuraIcons.DeepSolve
                "MONEY & DEALS", "IN-HAND CASH" -> AuraIcons.Bolt
                "REFUND HELP" -> AuraIcons.Connectors
                else -> AuraIcons.SparkTools
            }

            SkyGlassCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .clickable { expandedId = if (expanded) null else tool.id }
                    .testTag("lab_power_tool_${tool.id}"),
                cornerRadius = 18.dp,
                borderColor = if (expanded) tint.copy(alpha = 0.55f) else sem.hairline
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(11.dp))
                                .background(wash),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = icon,
                                contentDescription = tool.title,
                                tint = tint,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(7.dp)
                            ) {
                                Text(
                                    text = tool.title,
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                                Surface(shape = RoundedCornerShape(50), color = wash) {
                                    Text(
                                        text = tool.tag,
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontFamily = MonoFontFamily,
                                            fontSize = 9.sp,
                                            fontWeight = FontWeight.SemiBold
                                        ),
                                        color = tint,
                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                    )
                                }
                            }
                            Text(
                                text = tool.simpleDesc,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    if (expanded) {
                        OutlinedTextField(
                            value = inputVal,
                            onValueChange = { next ->
                                draftInputs = draftInputs + (tool.id to next)
                            },
                            placeholder = { Text(tool.inputHint, style = MaterialTheme.typography.bodySmall) },
                            minLines = 2,
                            maxLines = 4,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = {
                                    val prompt = if (inputVal.isNotBlank()) {
                                        "${tool.promptPrefix}${inputVal.trim()}"
                                    } else {
                                        tool.examplePrompt
                                    }
                                    onLaunchPrompt(prompt)
                                },
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.onSurface,
                                    contentColor = MaterialTheme.colorScheme.surface
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("launch_power_tool_${tool.id}")
                            ) {
                                Icon(Icons.Outlined.PlayArrow, contentDescription = null, modifier = Modifier.size(17.dp))
                                Spacer(Modifier.width(5.dp))
                                Text(if (inputVal.isNotBlank()) "Run in Chat" else "Try Example")
                            }
                            if (inputVal.isNotBlank()) {
                                OutlinedButton(
                                    onClick = { onLaunchPrompt(tool.examplePrompt) },
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.heightIn(min = 48.dp)
                                ) {
                                    Text("Example")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private tailrec fun Context.findHostActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findHostActivity()
    else -> null
}
