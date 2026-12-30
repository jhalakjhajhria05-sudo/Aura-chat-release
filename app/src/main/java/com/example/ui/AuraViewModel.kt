package com.example.ui

import android.app.Application
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.speech.tts.TextToSpeech
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.AgentAction
import com.example.core.AgentSettings
import com.example.core.AgenticSwarmEngine
import com.example.core.ApprovalStatus
import com.example.core.AstraProblemSolver
import com.example.core.AstraSolveReport
import com.example.core.AuraAccessibilityBridge
import com.example.core.AuraConnectorsManager
import com.example.core.AuraSkill
import com.example.core.AuraSkillsManager
import com.example.core.AuraTerminalEngine
import com.example.core.AuraUiAutomationState
import com.example.core.ChatTurnContext
import com.example.core.CommandExecutionResult
import com.example.core.ConnectorCallResult
import com.example.core.ConnectorSpec
import com.example.core.ChatPortabilityEngine
import com.example.core.DarkPatternAuditReport
import com.example.core.DeckMediaManager
import com.example.core.DocumentExportEngine
import com.example.core.DocumentTextExtractor
import com.example.core.EgressAuditEngine
import com.example.core.EgressEntry
import com.example.core.EgressSummary
import com.example.core.EngineMode
import com.example.core.ExecutionStatus
import com.example.core.ExportedDocument
import com.example.core.FileOperation
import com.example.core.BacktrackReport
import com.example.core.BiasMirrorReport
import com.example.core.ButterflyReport
import com.example.core.ChaosLabReport
import com.example.core.ApexAgenticEngine
import com.example.core.BlindSpotReport
import com.example.core.BloxFruitCastReport
import com.example.core.BloxFruitCatalog
import com.example.core.BloxFruitLabEngine
import com.example.core.BloxFruitSpec
import com.example.core.ExtremeLabEngine
import com.example.core.FirstPrinciplesReport
import com.example.core.MentalModelsReport
import com.example.core.NegotiationDojoReport
import com.example.core.PitchRoastReport
import com.example.core.SunkCostReport
import com.example.core.TitanBlindSpotEngine
import com.example.core.FrontierResearchEngine
import com.example.core.GameTheoryReport
import com.example.core.GoogleWorkspaceAuthHelper
import com.example.core.GuardEngine
import com.example.core.HybridPlanner
import com.example.core.ManipulationRadarReport
import com.example.core.PreMortemReport
import com.example.core.RadicalCognitionEngine
import com.example.core.RedTeamSession
import com.example.core.TimeMachineReport
import com.example.core.InstalledAppsHelper
import com.example.core.IsolatedExecutor
import com.example.core.LaunchableApp
import com.example.core.LearnedShortcut
import com.example.core.LimitlessDestination
import com.example.core.LimitlessTechnique
import com.example.core.LocalPrivacyScrubber
import com.example.ui.screens.LabSection
import com.example.core.LocalWorkspaceManager
import com.example.core.ChronosSimulation
import com.example.core.MindOSFrontierEngine
import com.example.core.OfflineDarkPatternScanner
import com.example.core.OfflineOptimizerStats
import com.example.core.OfflineSelfOptimizer
import com.example.core.OptimizationReport
import com.example.core.PantheonPersona
import com.example.core.PantheonSession
import com.example.core.ProactiveContextEngine
import com.example.core.ReasoningEffort
import com.example.core.SynapseGraph
import com.example.core.SarvamToolResult
import com.example.core.SarvamToolsEngine
import com.example.core.ScreenCaptureBridge
import com.example.core.ScreenVisionService
import com.example.core.ScreenVisionUiState
import com.example.core.ShieldReceipt
import com.example.core.StepUiModel
import com.example.core.SwarmRunState
import com.example.core.SwarmWorkflowTemplate
import com.example.core.TerminalEntry
import com.example.core.TerminalLineKind
import com.example.core.TerminalProfile
import com.example.core.UiControlStepAction
import com.example.core.VaultCategory
import com.example.core.VaultEntry
import com.example.core.VaultStatus
import com.example.core.WebSearchClient
import com.example.core.WebSource
import com.example.core.WorkspaceFile
import com.example.core.ZeroTraceVaultManager
import com.example.data.AuraDatabase
import com.example.data.AuraRepository
import com.example.data.ChatMessageUiModel
import com.example.data.ChatThreadSummary
import com.example.data.TaskRunWithSteps
import com.example.ui.theme.ThemePreference
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale

enum class AuraTab(val label: String) {
    CHAT("Chat"),
    LAB("Lab"),
    SKILLS("Skills"),
    SARVAM_TOOLS("Tools"),
    CONNECTORS("Connect"),
    TERMINAL("CMD"),
    SHIELD("Shield"),
    FILES("Files"),
    HISTORY("History"),
    SETTINGS("Settings")
}

data class FileViewerState(
    val relativePath: String,
    val content: String,
    val isEditing: Boolean = false,
    val isEditable: Boolean = true,
    val isPdf: Boolean = false,
    val pdfPageCount: Int = 0,
    val currentPdfPage: Int = 0,
    val pdfPreviewBitmap: Bitmap? = null,
    val showPdfTextFallback: Boolean = false,
    val isImage: Boolean = false,
    val imageBitmap: Bitmap? = null
)

private data class PendingVisionRequest(
    val appName: String?,
    val question: String,
    val insertUserBubble: Boolean
)

private data class PendingControlRequest(
    val appName: String?,
    val goal: String,
    val insertUserBubble: Boolean
)

@OptIn(ExperimentalCoroutinesApi::class)
class AuraViewModel(application: Application) : AndroidViewModel(application), TextToSpeech.OnInitListener {
    private val database = AuraDatabase.getInstance(application)
    private val repository = AuraRepository(database.auraDao())
    private val workspace = LocalWorkspaceManager(application)
    private val skillsManager = AuraSkillsManager(workspace)
    private val connectorsManager = AuraConnectorsManager(application)
    private val terminalEngine = AuraTerminalEngine(workspace, connectorsManager, skillsManager)
    private val sarvamToolsEngine = SarvamToolsEngine(workspace, terminalEngine)
    private val vaultManager = ZeroTraceVaultManager(application)
    private val offlineOptimizer = OfflineSelfOptimizer(application)
    private val egressAudit = EgressAuditEngine(application)
    private val swarmEngine = AgenticSwarmEngine(workspace, terminalEngine, connectorsManager, sarvamToolsEngine)
    private val astraSolver = AstraProblemSolver(
        terminalEngine = terminalEngine,
        onTerminalLog = { cmd, res -> appendAgentTerminalLog(cmd, res) }
    )
    private val planner = HybridPlanner()
    private var nextTerminalId = 1L
    private val executor = IsolatedExecutor(
        context = application,
        workspace = workspace,
        terminalEngine = terminalEngine,
        connectorsManager = connectorsManager,
        sarvamToolsEngine = sarvamToolsEngine,
        egressAudit = egressAudit,
        onTerminalOutput = { cmd, res -> appendAgentTerminalLog(cmd, res) },
        codeVerifier = { fileName, format, draftCode, title ->
            if (egressAudit.isAirGapActive()) {
                DocumentExportEngine.stripCodeFences(draftCode)
            } else {
                planner.verifyAndPolishCode(fileName, format, draftCode, title)
            }
        }
    )

    private var tts: TextToSpeech? = TextToSpeech(application, this)
    private var ttsReady = false
    private var activeGenerationJob: Job? = null

    private val _activeTab = MutableStateFlow(AuraTab.CHAT)
    val activeTab: StateFlow<AuraTab> = _activeTab.asStateFlow()

    private val _activeThreadId = MutableStateFlow<Long?>(null)
    val activeThreadId: StateFlow<Long?> = _activeThreadId.asStateFlow()

    private val _composerInput = MutableStateFlow("")
    val composerInput: StateFlow<String> = _composerInput.asStateFlow()

    private val _attachedFilePath = MutableStateFlow<String?>(null)
    val attachedFilePath: StateFlow<String?> = _attachedFilePath.asStateFlow()

    private val _attachedImagePaths = MutableStateFlow<List<String>>(emptyList())
    val attachedImagePaths: StateFlow<List<String>> = _attachedImagePaths.asStateFlow()

    private val _forceOfflineTurn = MutableStateFlow(false)
    val forceOfflineTurn: StateFlow<Boolean> = _forceOfflineTurn.asStateFlow()

    private val _webSearchTurn = MutableStateFlow(false)
    val webSearchTurn: StateFlow<Boolean> = _webSearchTurn.asStateFlow()

    private val _thinkingStatus = MutableStateFlow("")
    val thinkingStatus: StateFlow<String> = _thinkingStatus.asStateFlow()

    private val _isThinking = MutableStateFlow(false)
    val isThinking: StateFlow<Boolean> = _isThinking.asStateFlow()

    private val _streamingReply = MutableStateFlow("")
    val streamingReply: StateFlow<String> = _streamingReply.asStateFlow()

    private val _speakingMessageId = MutableStateFlow<Long?>(null)
    val speakingMessageId: StateFlow<Long?> = _speakingMessageId.asStateFlow()

    private val _executingRunId = MutableStateFlow<Long?>(null)
    val executingRunId: StateFlow<Long?> = _executingRunId.asStateFlow()

    val threads: StateFlow<List<ChatThreadSummary>> = repository.threadSummaries
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val activeMessages: StateFlow<List<ChatMessageUiModel>> = _activeThreadId
        .flatMapLatest { id ->
            if (id == null) flowOf(emptyList()) else repository.observeThreadMessages(id)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Files browser state (strictly scoped to user-accessible exports/ and imports/)
    private val _currentFolder = MutableStateFlow("exports")
    val currentFolder: StateFlow<String> = _currentFolder.asStateFlow()

    private val _fileSearchQuery = MutableStateFlow("")
    val fileSearchQuery: StateFlow<String> = _fileSearchQuery.asStateFlow()

    private val _workspaceFiles = MutableStateFlow<List<WorkspaceFile>>(emptyList())
    val workspaceFiles: StateFlow<List<WorkspaceFile>> = _workspaceFiles.asStateFlow()

    private val _allWorkspaceFiles = MutableStateFlow<List<WorkspaceFile>>(emptyList())
    val allWorkspaceFiles: StateFlow<List<WorkspaceFile>> = _allWorkspaceFiles.asStateFlow()

    private val _openFile = MutableStateFlow<FileViewerState?>(null)
    val openFile: StateFlow<FileViewerState?> = _openFile.asStateFlow()

    // Modals
    private val _activeDiff = MutableStateFlow<Pair<String, String>?>(null)
    val activeDiff: StateFlow<Pair<String, String>?> = _activeDiff.asStateFlow()

    private val _showAboutSheet = MutableStateFlow(false)
    val showAboutSheet: StateFlow<Boolean> = _showAboutSheet.asStateFlow()

    // History & Settings from Room
    val history: StateFlow<List<TaskRunWithSteps>> = repository.history
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val settings: StateFlow<AgentSettings> = repository.settings
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AgentSettings())

    val visionState: StateFlow<ScreenVisionUiState> = ScreenCaptureBridge.state
    val uiControlState: StateFlow<AuraUiAutomationState> = AuraAccessibilityBridge.state

    // Aura Shield (Zero-Knowledge local PII scrubbing + Dark-Pattern X-Ray)
    private val shieldPrefs = application.getSharedPreferences("aura_shield_prefs", Context.MODE_PRIVATE)
    private val _zeroKnowledgeEnabled = MutableStateFlow(shieldPrefs.getBoolean("zk_enabled", true))
    val zeroKnowledgeEnabled: StateFlow<Boolean> = _zeroKnowledgeEnabled.asStateFlow()

    private val _totalItemsMasked = MutableStateFlow(shieldPrefs.getInt("zk_total_masked", 0))
    val totalItemsMasked: StateFlow<Int> = _totalItemsMasked.asStateFlow()

    private val _lastShieldReceipt = MutableStateFlow<ShieldReceipt?>(null)
    val lastShieldReceipt: StateFlow<ShieldReceipt?> = _lastShieldReceipt.asStateFlow()

    private val _isAnalyzingXRay = MutableStateFlow(false)
    val isAnalyzingXRay: StateFlow<Boolean> = _isAnalyzingXRay.asStateFlow()

    private val _latestXRayReport = MutableStateFlow<DarkPatternAuditReport?>(null)
    val latestXRayReport: StateFlow<DarkPatternAuditReport?> = _latestXRayReport.asStateFlow()

    private val _xRayError = MutableStateFlow<String?>(null)
    val xRayError: StateFlow<String?> = _xRayError.asStateFlow()

    // Plain Text Windows
    private val _plainTextMode = MutableStateFlow(false)
    val plainTextMode: StateFlow<Boolean> = _plainTextMode.asStateFlow()

    private val _plainTextWindow = MutableStateFlow<Pair<String, String>?>(null)
    val plainTextWindow: StateFlow<Pair<String, String>?> = _plainTextWindow.asStateFlow()

    // Connectors Hub
    private val _connectors = MutableStateFlow(connectorsManager.listConnectors())
    val connectors: StateFlow<List<ConnectorSpec>> = _connectors.asStateFlow()

    private val _isTestingConnector = MutableStateFlow(false)
    val isTestingConnector: StateFlow<Boolean> = _isTestingConnector.asStateFlow()

    private val _lastConnectorResult = MutableStateFlow<Pair<String, ConnectorCallResult>?>(null)
    val lastConnectorResult: StateFlow<Pair<String, ConnectorCallResult>?> = _lastConnectorResult.asStateFlow()

    private val _isAuthorizingGoogle = MutableStateFlow(false)
    val isAuthorizingGoogle: StateFlow<Boolean> = _isAuthorizingGoogle.asStateFlow()

    // Sarvam-105B Agentic & Standard Tools
    private val _autoSarvamToolsEnabled = MutableStateFlow(shieldPrefs.getBoolean("auto_sarvam_tools", true))
    val autoSarvamToolsEnabled: StateFlow<Boolean> = _autoSarvamToolsEnabled.asStateFlow()

    // Limitless Protocol (Gojo-inspired real skills + animations)
    private val _limitlessAnimationsEnabled = MutableStateFlow(shieldPrefs.getBoolean("limitless_animations_enabled", true))
    val limitlessAnimationsEnabled: StateFlow<Boolean> = _limitlessAnimationsEnabled.asStateFlow()

    private val _activeLimitlessTechnique = MutableStateFlow<LimitlessTechnique?>(null)
    val activeLimitlessTechnique: StateFlow<LimitlessTechnique?> = _activeLimitlessTechnique.asStateFlow()

    private val _castOverlayEvent = MutableStateFlow<Pair<LimitlessTechnique, Int>?>(null)
    val castOverlayEvent: StateFlow<Pair<LimitlessTechnique, Int>?> = _castOverlayEvent.asStateFlow()

    private val _requestedLabSection = MutableStateFlow(LabSection.PANTHEON to 0)
    val requestedLabSection: StateFlow<Pair<LabSection, Int>> = _requestedLabSection.asStateFlow()

    // MindOS Frontier Lab Engines (Pantheon, Chronos, SynapseWeave)
    private val frontierEngine = MindOSFrontierEngine()
    private val _pantheonSession = MutableStateFlow<PantheonSession?>(null)
    val pantheonSession: StateFlow<PantheonSession?> = _pantheonSession.asStateFlow()
    private val _isPantheonRunning = MutableStateFlow(false)
    val isPantheonRunning: StateFlow<Boolean> = _isPantheonRunning.asStateFlow()
    private val _pantheonError = MutableStateFlow<String?>(null)
    val pantheonError: StateFlow<String?> = _pantheonError.asStateFlow()

    private val _chronosSimulation = MutableStateFlow<ChronosSimulation?>(null)
    val chronosSimulation: StateFlow<ChronosSimulation?> = _chronosSimulation.asStateFlow()
    private val _isChronosRunning = MutableStateFlow(false)
    val isChronosRunning: StateFlow<Boolean> = _isChronosRunning.asStateFlow()
    private val _chronosError = MutableStateFlow<String?>(null)
    val chronosError: StateFlow<String?> = _chronosError.asStateFlow()

    private val _synapseGraph = MutableStateFlow<SynapseGraph?>(null)
    val synapseGraph: StateFlow<SynapseGraph?> = _synapseGraph.asStateFlow()
    private val _isSynapseRunning = MutableStateFlow(false)
    val isSynapseRunning: StateFlow<Boolean> = _isSynapseRunning.asStateFlow()
    private val _isSynapseDrilling = MutableStateFlow(false)
    val isSynapseDrilling: StateFlow<Boolean> = _isSynapseDrilling.asStateFlow()
    private val _synapseError = MutableStateFlow<String?>(null)
    val synapseError: StateFlow<String?> = _synapseError.asStateFlow()

    // Frontier Research Lab Engines (Red-Team Arena, Pre-Mortem X-Ray, Logic Backtrack Lab)
    private val frontierResearchEngine = FrontierResearchEngine()
    private val _redTeamSession = MutableStateFlow<RedTeamSession?>(null)
    val redTeamSession: StateFlow<RedTeamSession?> = _redTeamSession.asStateFlow()
    private val _isRedTeamRunning = MutableStateFlow(false)
    val isRedTeamRunning: StateFlow<Boolean> = _isRedTeamRunning.asStateFlow()
    private val _redTeamError = MutableStateFlow<String?>(null)
    val redTeamError: StateFlow<String?> = _redTeamError.asStateFlow()

    private val _preMortemReport = MutableStateFlow<PreMortemReport?>(null)
    val preMortemReport: StateFlow<PreMortemReport?> = _preMortemReport.asStateFlow()
    private val _isPreMortemRunning = MutableStateFlow(false)
    val isPreMortemRunning: StateFlow<Boolean> = _isPreMortemRunning.asStateFlow()
    private val _preMortemError = MutableStateFlow<String?>(null)
    val preMortemError: StateFlow<String?> = _preMortemError.asStateFlow()

    private val _backtrackReport = MutableStateFlow<BacktrackReport?>(null)
    val backtrackReport: StateFlow<BacktrackReport?> = _backtrackReport.asStateFlow()
    private val _isBacktrackRunning = MutableStateFlow(false)
    val isBacktrackRunning: StateFlow<Boolean> = _isBacktrackRunning.asStateFlow()
    private val _backtrackError = MutableStateFlow<String?>(null)
    val backtrackError: StateFlow<String?> = _backtrackError.asStateFlow()

    // Radical Cognition Lab Engines (Steelman & Bias Mirror, Butterfly Effect, Game-Theory Matrix)
    private val radicalCognitionEngine = RadicalCognitionEngine()
    private val _biasMirrorReport = MutableStateFlow<BiasMirrorReport?>(null)
    val biasMirrorReport: StateFlow<BiasMirrorReport?> = _biasMirrorReport.asStateFlow()
    private val _isBiasMirrorRunning = MutableStateFlow(false)
    val isBiasMirrorRunning: StateFlow<Boolean> = _isBiasMirrorRunning.asStateFlow()
    private val _biasMirrorError = MutableStateFlow<String?>(null)
    val biasMirrorError: StateFlow<String?> = _biasMirrorError.asStateFlow()

    private val _butterflyReport = MutableStateFlow<ButterflyReport?>(null)
    val butterflyReport: StateFlow<ButterflyReport?> = _butterflyReport.asStateFlow()
    private val _isButterflyRunning = MutableStateFlow(false)
    val isButterflyRunning: StateFlow<Boolean> = _isButterflyRunning.asStateFlow()
    private val _butterflyError = MutableStateFlow<String?>(null)
    val butterflyError: StateFlow<String?> = _butterflyError.asStateFlow()

    private val _gameTheoryReport = MutableStateFlow<GameTheoryReport?>(null)
    val gameTheoryReport: StateFlow<GameTheoryReport?> = _gameTheoryReport.asStateFlow()
    private val _isGameTheoryRunning = MutableStateFlow(false)
    val isGameTheoryRunning: StateFlow<Boolean> = _isGameTheoryRunning.asStateFlow()
    private val _gameTheoryError = MutableStateFlow<String?>(null)
    val gameTheoryError: StateFlow<String?> = _gameTheoryError.asStateFlow()

    // Extreme Lab Engines (Counter-Factual Time Machine, Lie & Manipulation Radar, Inversion & Chaos Architect)
    private val extremeLabEngine = ExtremeLabEngine()
    private val _timeMachineReport = MutableStateFlow<TimeMachineReport?>(null)
    val timeMachineReport: StateFlow<TimeMachineReport?> = _timeMachineReport.asStateFlow()
    private val _isTimeMachineRunning = MutableStateFlow(false)
    val isTimeMachineRunning: StateFlow<Boolean> = _isTimeMachineRunning.asStateFlow()
    private val _timeMachineError = MutableStateFlow<String?>(null)
    val timeMachineError: StateFlow<String?> = _timeMachineError.asStateFlow()

    private val _radarReport = MutableStateFlow<ManipulationRadarReport?>(null)
    val radarReport: StateFlow<ManipulationRadarReport?> = _radarReport.asStateFlow()
    private val _isRadarRunning = MutableStateFlow(false)
    val isRadarRunning: StateFlow<Boolean> = _isRadarRunning.asStateFlow()
    private val _radarError = MutableStateFlow<String?>(null)
    val radarError: StateFlow<String?> = _radarError.asStateFlow()

    private val _chaosReport = MutableStateFlow<ChaosLabReport?>(null)
    val chaosReport: StateFlow<ChaosLabReport?> = _chaosReport.asStateFlow()
    private val _isChaosRunning = MutableStateFlow(false)
    val isChaosRunning: StateFlow<Boolean> = _isChaosRunning.asStateFlow()
    private val _chaosError = MutableStateFlow<String?>(null)
    val chaosError: StateFlow<String?> = _chaosError.asStateFlow()

    // Apex Agentic Engines (Negotiation Dojo, First-Principles Decomposer, Blind-Spot Interrogator)
    private val apexAgenticEngine = ApexAgenticEngine()
    private val _dojoReport = MutableStateFlow<NegotiationDojoReport?>(null)
    val dojoReport: StateFlow<NegotiationDojoReport?> = _dojoReport.asStateFlow()
    private val _isDojoRunning = MutableStateFlow(false)
    val isDojoRunning: StateFlow<Boolean> = _isDojoRunning.asStateFlow()
    private val _dojoError = MutableStateFlow<String?>(null)
    val dojoError: StateFlow<String?> = _dojoError.asStateFlow()

    private val _firstPrinciplesReport = MutableStateFlow<FirstPrinciplesReport?>(null)
    val firstPrinciplesReport: StateFlow<FirstPrinciplesReport?> = _firstPrinciplesReport.asStateFlow()
    private val _isFirstPrinciplesRunning = MutableStateFlow(false)
    val isFirstPrinciplesRunning: StateFlow<Boolean> = _isFirstPrinciplesRunning.asStateFlow()
    private val _firstPrinciplesError = MutableStateFlow<String?>(null)
    val firstPrinciplesError: StateFlow<String?> = _firstPrinciplesError.asStateFlow()

    private val _blindSpotReport = MutableStateFlow<BlindSpotReport?>(null)
    val blindSpotReport: StateFlow<BlindSpotReport?> = _blindSpotReport.asStateFlow()
    private val _isBlindSpotRunning = MutableStateFlow(false)
    val isBlindSpotRunning: StateFlow<Boolean> = _isBlindSpotRunning.asStateFlow()
    private val _blindSpotError = MutableStateFlow<String?>(null)
    val blindSpotError: StateFlow<String?> = _blindSpotError.asStateFlow()

    // Blox Fruits–Inspired Power Lab Engine
    private val bloxFruitEngine = BloxFruitLabEngine()
    private val _bloxFruitReport = MutableStateFlow<BloxFruitCastReport?>(null)
    val bloxFruitReport: StateFlow<BloxFruitCastReport?> = _bloxFruitReport.asStateFlow()
    private val _isBloxFruitRunning = MutableStateFlow(false)
    val isBloxFruitRunning: StateFlow<Boolean> = _isBloxFruitRunning.asStateFlow()
    private val _bloxFruitError = MutableStateFlow<String?>(null)
    val bloxFruitError: StateFlow<String?> = _bloxFruitError.asStateFlow()

    // Titan Blind-Spot Engines (Mental Models, Sunk-Cost Breaker, Pitch Roaster)
    private val titanBlindSpotEngine = TitanBlindSpotEngine()
    private val _mentalModelsReport = MutableStateFlow<MentalModelsReport?>(null)
    val mentalModelsReport: StateFlow<MentalModelsReport?> = _mentalModelsReport.asStateFlow()
    private val _isMentalModelsRunning = MutableStateFlow(false)
    val isMentalModelsRunning: StateFlow<Boolean> = _isMentalModelsRunning.asStateFlow()
    private val _mentalModelsError = MutableStateFlow<String?>(null)
    val mentalModelsError: StateFlow<String?> = _mentalModelsError.asStateFlow()

    private val _sunkCostReport = MutableStateFlow<SunkCostReport?>(null)
    val sunkCostReport: StateFlow<SunkCostReport?> = _sunkCostReport.asStateFlow()
    private val _isSunkCostRunning = MutableStateFlow(false)
    val isSunkCostRunning: StateFlow<Boolean> = _isSunkCostRunning.asStateFlow()
    private val _sunkCostError = MutableStateFlow<String?>(null)
    val sunkCostError: StateFlow<String?> = _sunkCostError.asStateFlow()

    private val _pitchRoastReport = MutableStateFlow<PitchRoastReport?>(null)
    val pitchRoastReport: StateFlow<PitchRoastReport?> = _pitchRoastReport.asStateFlow()
    private val _isPitchRoastRunning = MutableStateFlow(false)
    val isPitchRoastRunning: StateFlow<Boolean> = _isPitchRoastRunning.asStateFlow()
    private val _pitchRoastError = MutableStateFlow<String?>(null)
    val pitchRoastError: StateFlow<String?> = _pitchRoastError.asStateFlow()

    private val _uiControlSheetRequestKey = MutableStateFlow(0)
    val uiControlSheetRequestKey: StateFlow<Int> = _uiControlSheetRequestKey.asStateFlow()

    private var castOverlayNonce = 0

    private val _isRunningSarvamTool = MutableStateFlow(false)
    val isRunningSarvamTool: StateFlow<Boolean> = _isRunningSarvamTool.asStateFlow()

    private val _lastSarvamToolResult = MutableStateFlow<SarvamToolResult?>(null)
    val lastSarvamToolResult: StateFlow<SarvamToolResult?> = _lastSarvamToolResult.asStateFlow()

    // Built-in CMD Terminal
    private val _terminalEntries = MutableStateFlow(
        listOf(
            TerminalEntry(nextTerminalId++, TerminalLineKind.SYSTEM, "Aura CMD Terminal v1.0 — Sandboxed Android Workspace"),
            TerminalEntry(nextTerminalId++, TerminalLineKind.SYSTEM, "Type 'help' for commands, 'hf <query>' for Hugging Face, 'solve <problem>' for Astra Deep-Solve.")
        )
    )
    val terminalEntries: StateFlow<List<TerminalEntry>> = _terminalEntries.asStateFlow()

    private val _terminalHistory = MutableStateFlow<List<String>>(emptyList())
    val terminalHistory: StateFlow<List<String>> = _terminalHistory.asStateFlow()

    private val _terminalProfile = MutableStateFlow(TerminalProfile.AURA)
    val terminalProfile: StateFlow<TerminalProfile> = _terminalProfile.asStateFlow()

    private val _terminalPrompt = MutableStateFlow(terminalEngine.promptPrefix())
    val terminalPrompt: StateFlow<String> = _terminalPrompt.asStateFlow()

    private val _isTerminalRunning = MutableStateFlow(false)
    val isTerminalRunning: StateFlow<Boolean> = _isTerminalRunning.asStateFlow()

    // Aura Skills System (built-in read-only + custom persistent SKILL.md playbooks)
    private val _skills = MutableStateFlow<List<AuraSkill>>(emptyList())
    val skills: StateFlow<List<AuraSkill>> = _skills.asStateFlow()

    // Aura Lab (Swarm, Adaptive Offline AI, Zero-Trace Vault)
    val swarmTemplates: List<SwarmWorkflowTemplate> = swarmEngine.getTemplates()
    private val _swarmRun = MutableStateFlow(SwarmRunState())
    val swarmRun: StateFlow<SwarmRunState> = _swarmRun.asStateFlow()

    private val _offlineStats = MutableStateFlow(offlineOptimizer.getStats())
    val offlineStats: StateFlow<OfflineOptimizerStats> = _offlineStats.asStateFlow()

    private val _learnedShortcuts = MutableStateFlow(offlineOptimizer.loadShortcuts())
    val learnedShortcuts: StateFlow<List<LearnedShortcut>> = _learnedShortcuts.asStateFlow()

    private val _lastOptimizationReport = MutableStateFlow<OptimizationReport?>(null)
    val lastOptimizationReport: StateFlow<OptimizationReport?> = _lastOptimizationReport.asStateFlow()

    private val _vaultStatus = MutableStateFlow(vaultManager.getStatus())
    val vaultStatus: StateFlow<VaultStatus> = _vaultStatus.asStateFlow()

    private val _vaultUnlocked = MutableStateFlow(false)
    val vaultUnlocked: StateFlow<Boolean> = _vaultUnlocked.asStateFlow()

    private val _vaultEntries = MutableStateFlow<List<VaultEntry>>(emptyList())
    val vaultEntries: StateFlow<List<VaultEntry>> = _vaultEntries.asStateFlow()

    // Astra 5-Stage Deep Problem Solver
    private val _showAstraModal = MutableStateFlow(false)
    val showAstraModal: StateFlow<Boolean> = _showAstraModal.asStateFlow()

    private val _astraInitialProblem = MutableStateFlow("")
    val astraInitialProblem: StateFlow<String> = _astraInitialProblem.asStateFlow()

    private val _isAstraSolving = MutableStateFlow(false)
    val isAstraSolving: StateFlow<Boolean> = _isAstraSolving.asStateFlow()

    private val _astraStageIndex = MutableStateFlow(0)
    val astraStageIndex: StateFlow<Int> = _astraStageIndex.asStateFlow()

    private val _astraStageStatus = MutableStateFlow("")
    val astraStageStatus: StateFlow<String> = _astraStageStatus.asStateFlow()

    private val _astraReport = MutableStateFlow<AstraSolveReport?>(null)
    val astraReport: StateFlow<AstraSolveReport?> = _astraReport.asStateFlow()

    private val _astraError = MutableStateFlow<String?>(null)
    val astraError: StateFlow<String?> = _astraError.asStateFlow()

    private val _toastEvents = MutableSharedFlow<String>()
    val toastEvents: SharedFlow<String> = _toastEvents.asSharedFlow()

    // Sovereign Firewall, Air-Gap & Local Export
    val egressEntries: StateFlow<List<EgressEntry>> = egressAudit.entries
    val egressSummary: StateFlow<EgressSummary> = egressAudit.summary
    val airGapEnabled: StateFlow<Boolean> = egressAudit.airGapEnabled

    private val _lastExportedDocument = MutableStateFlow<ExportedDocument?>(null)
    val lastExportedDocument: StateFlow<ExportedDocument?> = _lastExportedDocument.asStateFlow()

    private val _isExportingThread = MutableStateFlow(false)
    val isExportingThread: StateFlow<Boolean> = _isExportingThread.asStateFlow()

    private val _requestScreenCaptureEvents = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    val requestScreenCaptureEvents: SharedFlow<Unit> = _requestScreenCaptureEvents.asSharedFlow()

    private val _requestAccessibilityEvents = MutableSharedFlow<String>(extraBufferCapacity = 1)
    val requestAccessibilityEvents: SharedFlow<String> = _requestAccessibilityEvents.asSharedFlow()

    private var pendingVisionRequest: PendingVisionRequest? = null
    private var pendingControlRequest: PendingControlRequest? = null
    private var activeUiControlJob: Job? = null

    init {
        refreshWorkspaceFiles()
        refreshSkills()
        connectorsManager.onGoogleTokenExpired = { _ ->
            refreshConnectors()
            viewModelScope.launch {
                _toastEvents.emit("Google session expired. Tap Connect Google Apps to refresh.")
            }
        }
        viewModelScope.launch {
            val saved = repository.getSettingsOnce()
            _webSearchTurn.value = saved.webSearchDefault
            repository.threadSummaries.collect { list ->
                if (_activeThreadId.value == null && list.isNotEmpty()) {
                    _activeThreadId.value = list.first().id
                }
            }
        }
        viewModelScope.launch {
            AuraAccessibilityBridge.stopRequestedEvents.collect {
                stopUiControl(fromBridge = true)
            }
        }
    }

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            val res = tts?.setLanguage(Locale.getDefault())
            ttsReady = res != TextToSpeech.LANG_MISSING_DATA && res != TextToSpeech.LANG_NOT_SUPPORTED
        }
    }

    override fun onCleared() {
        tts?.stop()
        tts?.shutdown()
        tts = null
        super.onCleared()
    }

    private fun isUserAccessiblePath(relativePath: String): Boolean {
        val clean = relativePath.trim().replace('\\', '/').trim('/')
        return clean == "exports" || clean.startsWith("exports/") ||
            clean == "imports" || clean.startsWith("imports/")
    }

    fun selectTab(tab: AuraTab) {
        _activeTab.value = tab
        if (tab == AuraTab.FILES) {
            if (!isUserAccessiblePath(_currentFolder.value)) {
                _currentFolder.value = "exports"
            }
            refreshWorkspaceFiles()
        }
        if (tab == AuraTab.SKILLS) refreshSkills()
        if (tab == AuraTab.LAB) refreshLabState()
    }

    fun openExportFiles() {
        _openFile.value = null
        _fileSearchQuery.value = ""
        _currentFolder.value = "exports"
        _activeTab.value = AuraTab.FILES
        refreshWorkspaceFiles()
    }

    fun openImportFiles() {
        _openFile.value = null
        _fileSearchQuery.value = ""
        _currentFolder.value = "imports"
        _activeTab.value = AuraTab.FILES
        refreshWorkspaceFiles()
    }

    fun renameActiveThread(newTopic: String) {
        val clean = newTopic.trim().replace(Regex("\\s+"), " ").take(48)
        if (clean.isBlank()) {
            viewModelScope.launch { _toastEvents.emit("Chat name cannot be empty.") }
            return
        }
        viewModelScope.launch {
            val id = _activeThreadId.value ?: repository.createThread(clean).also {
                _activeThreadId.value = it
            }
            repository.renameThreadTopic(id, clean)
            _toastEvents.emit("Chat renamed to \"$clean\"")
        }
    }

    private fun refreshLabState() {
        _offlineStats.value = offlineOptimizer.getStats()
        _learnedShortcuts.value = offlineOptimizer.loadShortcuts()
        _vaultStatus.value = vaultManager.getStatus()
    }

    // --- Aura Lab: Multi-Agent Swarm ---
    fun runSwarmWorkflow(template: SwarmWorkflowTemplate) {
        if (_swarmRun.value.isRunning) return
        viewModelScope.launch {
            swarmEngine.runWorkflow(template) { updated ->
                _swarmRun.value = updated
            }
            _toastEvents.emit("Swarm '${template.title}' finished.")
        }
    }

    fun sendSwarmReportToChat(summaryMarkdown: String) {
        viewModelScope.launch {
            val threadId = _activeThreadId.value ?: repository.createThread("Swarm Report").also {
                _activeThreadId.value = it
            }
            repository.addMessage(
                threadId = threadId,
                role = "assistant",
                content = summaryMarkdown,
                thoughtSummary = "Compiled live from Aura Multi-Agent Swarm.",
                engineUsed = "Aura Swarm"
            )
            _activeTab.value = AuraTab.CHAT
        }
    }

    // --- Aura Lab: Adaptive Offline Engine ---
    fun addOfflineShortcut(triggerPhrase: String, responseOrCommand: String) {
        offlineOptimizer.addShortcut(triggerPhrase, responseOrCommand)
        refreshLabState()
        viewModelScope.launch { _toastEvents.emit("Saved offline shortcut '$triggerPhrase'.") }
    }

    fun deleteOfflineShortcut(id: String) {
        offlineOptimizer.deleteShortcut(id)
        refreshLabState()
    }

    fun optimizeOfflineEngine() {
        viewModelScope.launch {
            val report = offlineOptimizer.optimizeAndSelfHeal()
            _lastOptimizationReport.value = report
            refreshLabState()
            _toastEvents.emit("Index optimized: ${report.rebuiltKeywords} keywords ready.")
        }
    }

    // --- Aura Lab: Sovereign Firewall, Air-Gap & Local Data Export ---
    fun setAirGapMode(enabled: Boolean) {
        egressAudit.setAirGap(enabled)
        if (enabled) {
            _forceOfflineTurn.value = true
            _webSearchTurn.value = false
        }
        viewModelScope.launch {
            _toastEvents.emit(
                if (enabled) "Air-Gap ON: all outbound AI, Web & Connector traffic blocked locally."
                else "Air-Gap OFF: outbound firewall logging remains active."
            )
        }
    }

    fun exportEgressAuditCsv() {
        viewModelScope.launch {
            val res = withContext(Dispatchers.IO) { egressAudit.exportAuditCsv(workspace) }
            res.onSuccess { doc ->
                _lastExportedDocument.value = doc
                refreshWorkspaceFiles()
                _toastEvents.emit("Saved audit ledger to ${doc.relativePath}")
            }.onFailure { err ->
                _toastEvents.emit(err.localizedMessage ?: "Failed to export audit CSV.")
            }
        }
    }

    fun clearEgressLedger() {
        egressAudit.clearLedger()
        viewModelScope.launch { _toastEvents.emit("Egress audit ledger cleared.") }
    }

    fun exportChatThread(threadId: Long, format: String) {
        if (_isExportingThread.value) return
        viewModelScope.launch {
            _isExportingThread.value = true
            try {
                val threadTitle = threads.value.firstOrNull { it.id == threadId }?.title ?: "Aura Chat"
                val entities = repository.getHistoryMessages(threadId)
                val uiMsgs = entities.map { e ->
                    ChatMessageUiModel(
                        id = e.id,
                        threadId = e.threadId,
                        role = e.role,
                        content = e.content,
                        thoughtSummary = e.thoughtSummary,
                        engineUsed = e.engineUsed,
                        latencyMs = e.latencyMs,
                        isError = e.isError,
                        imagePath = e.imagePath,
                        createdAt = e.createdAt
                    )
                }
                val res = withContext(Dispatchers.IO) {
                    ChatPortabilityEngine.exportThread(workspace, threadTitle, uiMsgs, format)
                }
                res.onSuccess { doc ->
                    _lastExportedDocument.value = doc
                    refreshWorkspaceFiles()
                    _toastEvents.emit("Exported real ${doc.format.uppercase()} to ${doc.relativePath}")
                }.onFailure { err ->
                    _toastEvents.emit(err.localizedMessage ?: "Export failed.")
                }
            } finally {
                _isExportingThread.value = false
            }
        }
    }

    // --- Aura Lab: Hardware-Backed Zero-Trace Vault ---
    fun unlockVault() {
        vaultManager.loadEntries().onSuccess { list ->
            _vaultEntries.value = list
            _vaultUnlocked.value = true
            _vaultStatus.value = vaultManager.getStatus()
        }.onFailure { ex ->
            viewModelScope.launch { _toastEvents.emit(ex.localizedMessage ?: "Failed to decrypt vault.") }
        }
    }

    fun lockVault() {
        // Wipe decrypted entries from memory immediately
        _vaultEntries.value = emptyList()
        _vaultUnlocked.value = false
        _vaultStatus.value = vaultManager.getStatus()
    }

    fun addVaultEntry(title: String, category: VaultCategory, content: String) {
        vaultManager.saveEntry(_vaultEntries.value, title, category, content).onSuccess { updated ->
            _vaultEntries.value = updated
            _vaultStatus.value = vaultManager.getStatus()
            viewModelScope.launch { _toastEvents.emit("Encrypted & stored locally with AES-256-GCM.") }
        }.onFailure { ex ->
            viewModelScope.launch { _toastEvents.emit(ex.localizedMessage ?: "Failed to save secret.") }
        }
    }

    fun deleteVaultEntry(id: String) {
        vaultManager.deleteEntry(_vaultEntries.value, id).onSuccess { updated ->
            _vaultEntries.value = updated
            _vaultStatus.value = vaultManager.getStatus()
        }
    }

    fun shredVault() {
        vaultManager.cryptographicShred().onSuccess {
            _vaultEntries.value = emptyList()
            _vaultUnlocked.value = false
            _vaultStatus.value = vaultManager.getStatus()
            viewModelScope.launch { _toastEvents.emit("Zero-Trace Vault shredded permanently.") }
        }.onFailure { ex ->
            viewModelScope.launch { _toastEvents.emit(ex.localizedMessage ?: "Shred failed.") }
        }
    }

    fun setShowAboutSheet(visible: Boolean) {
        _showAboutSheet.value = visible
    }

    fun updateComposer(value: String) {
        _composerInput.value = value
    }

    fun appendVoiceDictation(spoken: String) {
        val current = _composerInput.value
        _composerInput.value = if (current.isBlank()) spoken else "${current.trimEnd()} $spoken"
    }

    fun attachWorkspaceFile(relativePath: String?) {
        _attachedFilePath.value = relativePath
    }

    fun attachDeckImages(uris: List<Uri>) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            val ctx = getApplication<Application>()
            val added = mutableListOf<String>()
            uris.forEachIndexed { idx, uri ->
                DeckMediaManager.importUriToWorkspaceMedia(ctx, workspace, uri, idx)
                    .onSuccess { asset -> added += asset.relativePath }
            }
            if (added.isNotEmpty()) {
                _attachedImagePaths.value = (_attachedImagePaths.value + added).distinct()
                refreshWorkspaceFiles()
                _toastEvents.emit("Attached ${added.size} photo(s) — Aura will inspect them directly.")
            } else {
                _toastEvents.emit("Could not read selected image(s).")
            }
        }
    }

    fun removeAttachedImage(relativePath: String) {
        _attachedImagePaths.value = _attachedImagePaths.value.filterNot { it == relativePath }
    }

    fun openExportedFile(relativePath: String) {
        val file = workspace.resolveSafe(relativePath.trim().removePrefix("/"))
        if (file == null || !file.exists()) {
            viewModelScope.launch { _toastEvents.emit("File not found.") }
            return
        }
        val ok = DocumentExportEngine.openFilePath(getApplication(), file)
        if (!ok) {
            viewModelScope.launch {
                _toastEvents.emit("No viewer app found for ${file.name}. Share or install PowerPoint/PDF viewer.")
            }
        }
    }

    fun shareExportedFile(relativePath: String) {
        val file = workspace.resolveSafe(relativePath.trim().removePrefix("/"))
        if (file == null || !file.exists()) {
            viewModelScope.launch { _toastEvents.emit("File not found.") }
            return
        }
        val ok = DocumentExportEngine.shareFilePath(getApplication(), file)
        if (!ok) {
            viewModelScope.launch {
                _toastEvents.emit("Could not share ${file.name}.")
            }
        }
    }

    fun quickExportMessage(content: String, format: String) {
        val cleanFormat = format.lowercase().trim().removePrefix(".")
        val trimmed = content.trim()
        if (trimmed.isBlank()) {
            viewModelScope.launch { _toastEvents.emit("Nothing to export.") }
            return
        }
        viewModelScope.launch {
            val isPdf = cleanFormat == "pdf"
            val isVisualDeck = cleanFormat == "pptx" || isPdf
            val requestedCount = DocumentExportEngine.detectRequestedPageCount(trimmed)
                ?: if (isPdf) 1 else DocumentExportEngine.DEFAULT_MIN_PAGES
            val firstLine = trimmed.lineSequence()
                .map { it.trim().removePrefix("#").trim().replace(Regex("[*_`]+"), "") }
                .firstOrNull { line ->
                    line.length >= 3 &&
                        !line.startsWith("```") &&
                        !line.startsWith("{") &&
                        !line.startsWith(">") &&
                        !Regex("""^(?:sure|here(?:'s| is)|haan\s+bro|ye\s+lo|certainly|absolutely)""", RegexOption.IGNORE_CASE).containsMatchIn(line)
                }
                ?.take(60)
                ?: if (isPdf) "Aura Document" else "Executive Presentation"
            val slug = firstLine.lowercase(Locale.US)
                .replace(Regex("[^a-z0-9]+"), "_")
                .trim('_')
                .ifBlank { "aura_doc" }
                .take(40)
            val stamp = (System.currentTimeMillis() / 1000L) % 10000L
            val fileName = "${slug}_$stamp.$cleanFormat"

            val deckContent = if (isVisualDeck && !_forceOfflineTurn.value && !egressAudit.isAirGapActive()) {
                _toastEvents.emit(
                    if (isPdf) "Architecting accurate PDF…"
                    else "Architecting strict $requestedCount-slide PPTX…"
                )
                planner.generateStructuredDeckContent(
                    topic = firstLine,
                    format = cleanFormat,
                    targetSlides = requestedCount,
                    userRequest = if (isPdf) {
                        "Create a factually accurate, cleanly formatted PDF preserving all real answers, details, and structure from the reference material without invented filler."
                    } else {
                        "Create a clean, executive, strictly structured $cleanFormat presentation covering the factual topic and key points from the reference material."
                    },
                    referenceFacts = trimmed,
                    webSources = emptyList(),
                    pageExcerpts = emptyList(),
                    attachedImagePaths = emptyList(),
                    assistantReply = if (isPdf) trimmed else ""
                ).getOrElse { trimmed }
            } else {
                _toastEvents.emit(
                    if (cleanFormat == "pptx") "Building designer PPTX deck…"
                    else "Generating ${cleanFormat.uppercase(Locale.US)} document…"
                )
                trimmed
            }

            val result = withContext(Dispatchers.IO) {
                DocumentExportEngine.createDocumentWithMedia(
                    workspace = workspace,
                    egressAudit = egressAudit,
                    rawFileName = fileName,
                    rawFormat = cleanFormat,
                    title = firstLine,
                    content = deckContent,
                    userImagePaths = emptyList(),
                    context = getApplication(),
                    minPages = requestedCount
                )
            }
            result.onSuccess { doc ->
                refreshWorkspaceFiles()
                val pgNote = if (doc.pageCount > 0) " · ${doc.pageCount} ${if (doc.format == "pptx") "slides" else "pages"}" else ""
                val imgNote = if (doc.embeddedImageCount > 0) " · ${doc.embeddedImageCount} photos" else ""
                _toastEvents.emit("Saved ${doc.relativePath}$pgNote$imgNote")
                openExportedFile(doc.relativePath)
            }.onFailure { err ->
                _toastEvents.emit("Export failed: ${err.localizedMessage ?: "unknown error"}")
            }
        }
    }

    fun toggleForceOffline() {
        _forceOfflineTurn.value = !_forceOfflineTurn.value
    }

    fun toggleWebSearch() {
        _webSearchTurn.value = !_webSearchTurn.value
    }

    fun togglePlainTextMode() {
        val next = !_plainTextMode.value
        _plainTextMode.value = next
        viewModelScope.launch {
            _toastEvents.emit(
                if (next) "Plain Text Window mode ON — replies show as clean selectable text."
                else "Plain Text Window mode OFF — rich formatting restored."
            )
        }
    }

    fun openPlainTextWindow(title: String, content: String) {
        _plainTextWindow.value = title to content
    }

    fun dismissPlainTextWindow() {
        _plainTextWindow.value = null
    }

    fun savePlainTextToWorkspace(fileName: String, content: String) {
        val safeName = fileName.trim().ifBlank { "note_${System.currentTimeMillis() % 100_000}.txt" }
        val targetPath = if (safeName.contains('/')) safeName else "notes/$safeName"
        viewModelScope.launch {
            val res = withContext(Dispatchers.IO) {
                workspace.executeFileOp(
                    AgentAction.FileOp(
                        operation = FileOperation.WRITE,
                        path = targetPath,
                        content = content
                    )
                )
            }
            refreshWorkspaceFiles()
            _toastEvents.emit(res.output)
        }
    }

    // --- Connectors Hub ---
    fun refreshConnectors() {
        _connectors.value = connectorsManager.listConnectors()
    }

    fun saveConnectorToken(id: String, token: String) {
        connectorsManager.saveToken(id, token)
        refreshConnectors()
        viewModelScope.launch {
            _toastEvents.emit("Saved token securely for $id on device.")
        }
    }

    fun clearConnectorToken(id: String) {
        connectorsManager.clearToken(id)
        refreshConnectors()
        viewModelScope.launch {
            _toastEvents.emit("Removed token for $id.")
        }
    }

    fun setAuthorizingGoogle(authorizing: Boolean) {
        _isAuthorizingGoogle.value = authorizing
    }

    fun onGoogleAuthSuccess(connectorIds: List<String>, accessToken: String) {
        _isAuthorizingGoogle.value = false
        connectorsManager.setGoogleOAuthSession(connectorIds, accessToken)
        refreshConnectors()
        viewModelScope.launch {
            val label = if (connectorIds.size >= GoogleWorkspaceAuthHelper.ALL_WORKSPACE_CONNECTORS.size) {
                "Connected all Google Workspace apps!"
            } else {
                "Connected ${connectorIds.joinToString(", ")} via Google Sign-In!"
            }
            _toastEvents.emit(label)
        }
    }

    fun tryRestoreGoogleOAuthSession(activity: android.app.Activity) {
        if (!connectorsManager.hasSavedGoogleOAuthSession()) return
        if (connectorsManager.getAnyGoogleOAuthToken().isNotBlank()) return
        val savedIds = connectorsManager.getSavedGoogleOAuthConnectors()
        if (savedIds.isEmpty()) return
        val scopes = GoogleWorkspaceAuthHelper.scopesForConnectors(savedIds)
            .ifEmpty { GoogleWorkspaceAuthHelper.ALL_WORKSPACE_SCOPES }
        GoogleWorkspaceAuthHelper.trySilentAuthorize(
            activity = activity,
            scopeUrls = scopes,
            onAuthorized = { token, grantedScopes ->
                val missing = GoogleWorkspaceAuthHelper.missingPermissionsForConnectors(savedIds, grantedScopes)
                val readyIds = if (missing.isEmpty()) {
                    savedIds
                } else {
                    savedIds.filter { id ->
                        GoogleWorkspaceAuthHelper.missingPermissionsForConnectors(listOf(id), grantedScopes).isEmpty()
                    }
                }
                if (readyIds.isNotEmpty()) {
                    connectorsManager.setGoogleOAuthSession(readyIds, token)
                    refreshConnectors()
                }
            }
        )
    }

    fun clearGoogleOAuthSession(onDone: (() -> Unit)? = null) {
        connectorsManager.clearGoogleOAuthSession(onDone = onDone)
        refreshConnectors()
        if (onDone == null) {
            viewModelScope.launch {
                _toastEvents.emit("Disconnected Google Workspace session.")
            }
        }
    }

    fun onGoogleAuthError(message: String) {
        _isAuthorizingGoogle.value = false
        viewModelScope.launch {
            _toastEvents.emit(message)
        }
    }

    fun saveConnectorZohoDc(id: String, dc: String) {
        connectorsManager.saveZohoDc(id, dc)
        refreshConnectors()
    }

    fun testConnector(id: String) {
        if (_isTestingConnector.value) return
        if (egressAudit.isAirGapActive()) {
            egressAudit.record("Connector: $id (test)", "blocked.local", "test:$id", blocked = true)
            _lastConnectorResult.value = id to ConnectorCallResult(false, "Blocked by Air-Gap Mode", "Turn off Air-Gap in Lab → Firewall to make network calls.")
            viewModelScope.launch { _toastEvents.emit("Blocked by Air-Gap Mode.") }
            return
        }
        viewModelScope.launch {
            _isTestingConnector.value = true
            try {
                egressAudit.record("Connector: $id (test)", "$id.api", "connectivity_check:$id")
                val res = connectorsManager.testConnector(id)
                _lastConnectorResult.value = id to res
            } finally {
                _isTestingConnector.value = false
            }
        }
    }

    fun runConnectorAction(id: String, action: String, payloadJson: String) {
        if (_isTestingConnector.value) return
        if (egressAudit.isAirGapActive()) {
            egressAudit.record("Connector: $id ($action)", "blocked.local", payloadJson, blocked = true)
            _lastConnectorResult.value = id to ConnectorCallResult(false, "Blocked by Air-Gap Mode", "Turn off Air-Gap in Lab → Firewall to call $id.")
            viewModelScope.launch { _toastEvents.emit("Blocked by Air-Gap Mode.") }
            return
        }
        viewModelScope.launch {
            _isTestingConnector.value = true
            try {
                egressAudit.record("Connector: $id ($action)", "$id.api", payloadJson)
                val res = connectorsManager.executeAction(id, action, payloadJson)
                _lastConnectorResult.value = id to res
            } finally {
                _isTestingConnector.value = false
            }
        }
    }

    fun startChatWithConnectorPrompt(prompt: String) {
        _composerInput.value = prompt
        _activeTab.value = AuraTab.CHAT
    }

    // --- Sarvam-105B Agentic & Standard Tools ---
    fun runSarvamTool(toolId: String, input: String, targetLang: String?, mode: String?) {
        if (_isRunningSarvamTool.value) return
        viewModelScope.launch {
            _isRunningSarvamTool.value = true
            try {
                val res = sarvamToolsEngine.execute(toolId, input, targetLang, mode)
                _lastSarvamToolResult.value = res
                if (toolId == "sarvam_reasoning_mode" && mode != null) {
                    val saved = repository.getSettingsOnce()
                    val effort = when (mode.lowercase()) {
                        "fast", "off" -> ReasoningEffort.FAST
                        else -> ReasoningEffort.THINK
                    }
                    repository.saveSettings(saved.copy(reasoningEffort = effort))
                    _toastEvents.emit("Updated Aura reasoning effort to ${effort.label}.")
                }
            } finally {
                _isRunningSarvamTool.value = false
            }
        }
    }

    fun clearSarvamToolResult() {
        _lastSarvamToolResult.value = null
    }

    fun toggleAutoSarvamTools() {
        val next = !_autoSarvamToolsEnabled.value
        _autoSarvamToolsEnabled.value = next
        shieldPrefs.edit().putBoolean("auto_sarvam_tools", next).apply()
        viewModelScope.launch {
            _toastEvents.emit(
                if (next) "Auto 105B Tools ON — model will pick & run tools when needed."
                else "Auto 105B Tools OFF — tools run only when you launch them."
            )
        }
    }

    fun speakWithOptions(text: String, localeTag: String, rate: Float, pitch: Float) {
        val engine = tts
        if (engine == null || !ttsReady) {
            viewModelScope.launch { _toastEvents.emit("Text-to-Speech is not ready on this device.") }
            return
        }
        runCatching {
            val loc = Locale.forLanguageTag(localeTag)
            engine.language = loc
            engine.setSpeechRate(rate.coerceIn(0.6f, 1.8f))
            engine.setPitch(pitch.coerceIn(0.6f, 1.6f))
            engine.speak(text.take(3000), TextToSpeech.QUEUE_FLUSH, null, "aura_tts_${System.currentTimeMillis()}")
        }.onFailure {
            viewModelScope.launch { _toastEvents.emit("Could not play TTS for $localeTag.") }
        }
    }

    fun showToast(message: String) {
        viewModelScope.launch { _toastEvents.emit(message) }
    }

    // --- Built-in CMD Terminal ---
    private fun appendAgentTerminalLog(command: String, res: CommandExecutionResult) {
        val added = buildList {
            add(TerminalEntry(nextTerminalId++, TerminalLineKind.PROMPT, "${terminalEngine.promptPrefix()}$command  [agent]"))
            if (res.output.isNotBlank()) {
                add(TerminalEntry(nextTerminalId++, if (res.isError) TerminalLineKind.STDERR else TerminalLineKind.STDOUT, res.output))
            }
        }
        _terminalEntries.value = (_terminalEntries.value + added).takeLast(300)
        _terminalPrompt.value = terminalEngine.promptPrefix()
    }

    fun runTerminalCommand(rawCommand: String) {
        val cmd = rawCommand.trim()
        if (cmd.isEmpty() || _isTerminalRunning.value) return
        viewModelScope.launch {
            _isTerminalRunning.value = true
            val promptLine = "${terminalEngine.promptPrefix()}$cmd"
            _terminalHistory.value = (_terminalHistory.value + cmd).takeLast(50)
            _terminalEntries.value = (_terminalEntries.value + TerminalEntry(nextTerminalId++, TerminalLineKind.PROMPT, promptLine)).takeLast(300)
            try {
                val res = terminalEngine.run(cmd)
                if (res.cleared) {
                    _terminalEntries.value = listOf(
                        TerminalEntry(nextTerminalId++, TerminalLineKind.SYSTEM, "Terminal cleared.")
                    )
                } else if (res.output.isNotBlank()) {
                    val kind = if (res.isError) TerminalLineKind.STDERR else TerminalLineKind.STDOUT
                    _terminalEntries.value = (_terminalEntries.value + TerminalEntry(nextTerminalId++, kind, res.output)).takeLast(300)
                }
                _terminalPrompt.value = terminalEngine.promptPrefix()
                refreshWorkspaceFiles()
            } finally {
                _isTerminalRunning.value = false
            }
        }
    }

    fun clearTerminal() {
        val label = if (_terminalProfile.value == TerminalProfile.KALI) {
            "Kali Sandbox (Safe Defensive Mode) cleared. Type 'kali-tools' to inspect tools."
        } else {
            "Aura CMD Terminal cleared. Type 'help' to list commands."
        }
        _terminalEntries.value = listOf(
            TerminalEntry(nextTerminalId++, TerminalLineKind.SYSTEM, label)
        )
    }

    fun selectTerminalProfile(profile: TerminalProfile) {
        if (_terminalProfile.value == profile) return
        _terminalProfile.value = profile
        terminalEngine.profile = profile
        _terminalPrompt.value = terminalEngine.promptPrefix()
        val banner = if (profile == TerminalProfile.KALI) {
            "Switched to Kali Linux Sandbox (Safe Defensive Mode) — forensics, DNS-over-HTTPS, headers, JWT, hex/strings & skills ready."
        } else {
            "Switched to Aura Shell — workspace, connectors, files & Sarvam tools ready."
        }
        _terminalEntries.value = (_terminalEntries.value + TerminalEntry(nextTerminalId++, TerminalLineKind.SYSTEM, banner)).takeLast(300)
    }

    // --- Aura Skills System ---
    fun refreshSkills() {
        viewModelScope.launch {
            _skills.value = skillsManager.listAllSkills()
        }
    }

    fun saveCustomSkill(name: String, description: String, category: String, body: String) {
        viewModelScope.launch {
            skillsManager.saveCustomSkill(
                rawIdOrName = name,
                description = description,
                category = category,
                skillMdBody = body
            ).onSuccess { saved ->
                _skills.value = skillsManager.listAllSkills()
                refreshWorkspaceFiles()
                _toastEvents.emit("Saved skill '${saved.id}'.")
            }.onFailure { err ->
                _toastEvents.emit(err.message ?: "Could not save skill.")
            }
        }
    }

    fun cloneSkill(skill: AuraSkill) {
        viewModelScope.launch {
            skillsManager.cloneBuiltInSkill(skill).onSuccess { cloned ->
                _skills.value = skillsManager.listAllSkills()
                refreshWorkspaceFiles()
                _toastEvents.emit("Cloned as '${cloned.id}'. Edit anytime.")
            }.onFailure { err ->
                _toastEvents.emit(err.message ?: "Could not clone skill.")
            }
        }
    }

    fun deleteSkill(id: String) {
        viewModelScope.launch {
            val ok = skillsManager.deleteCustomSkill(id)
            _skills.value = skillsManager.listAllSkills()
            refreshWorkspaceFiles()
            _toastEvents.emit(if (ok) "Deleted skill '$id'." else "Built-in skills cannot be deleted.")
        }
    }

    fun toggleLimitlessAnimations() {
        val next = !_limitlessAnimationsEnabled.value
        _limitlessAnimationsEnabled.value = next
        shieldPrefs.edit().putBoolean("limitless_animations_enabled", next).apply()
        if (!next) _castOverlayEvent.value = null
    }

    fun dismissCastOverlay() {
        _castOverlayEvent.value = null
    }

    fun clearActiveLimitlessTechnique() {
        _activeLimitlessTechnique.value = null
    }

    fun castLimitlessTechnique(technique: LimitlessTechnique, prefillComposer: Boolean = true) {
        _activeLimitlessTechnique.value = technique
        if (_limitlessAnimationsEnabled.value) {
            castOverlayNonce += 1
            _castOverlayEvent.value = technique to castOverlayNonce
        }
        if (prefillComposer) {
            _composerInput.value = technique.starterPrompt
        }
        _activeTab.value = AuraTab.CHAT
    }

    fun openLimitlessEngine(technique: LimitlessTechnique) {
        when (val dest = technique.destination) {
            is LimitlessDestination.Tab -> _activeTab.value = dest.tab
            is LimitlessDestination.Lab -> {
                val nextKey = _requestedLabSection.value.second + 1
                _requestedLabSection.value = dest.section to nextKey
                _activeTab.value = AuraTab.LAB
            }
            LimitlessDestination.OpenUiControl -> {
                _activeTab.value = AuraTab.CHAT
                _uiControlSheetRequestKey.value = _uiControlSheetRequestKey.value + 1
            }
        }
    }

    fun openLabSection(section: LabSection) {
        val nextKey = _requestedLabSection.value.second + 1
        _requestedLabSection.value = section to nextKey
        _activeTab.value = AuraTab.LAB
    }

    fun useSkillInChat(skill: AuraSkill) {
        val limitless = LimitlessTechnique.fromSkillId(skill.id)
        if (limitless != null) {
            castLimitlessTechnique(limitless, prefillComposer = true)
            return
        }
        _composerInput.value = "Use the '${skill.id}' skill to help me with: "
        _activeTab.value = AuraTab.CHAT
    }

    fun createSkillWithChat() {
        _composerInput.value = "Use the 'skill-creator' skill to help me design a reusable Aura SKILL.md for: "
        _activeTab.value = AuraTab.CHAT
    }

    // --- Astra 5-Stage Deep-Solve ---
    fun openAstraSolver(initialProblem: String = "") {
        _astraInitialProblem.value = initialProblem
        _astraError.value = null
        _showAstraModal.value = true
    }

    fun dismissAstraSolver() {
        _showAstraModal.value = false
    }

    fun runAstraDeepSolve(problem: String) {
        val trimmed = problem.trim()
        if (trimmed.isBlank() || _isAstraSolving.value) return
        viewModelScope.launch {
            _isAstraSolving.value = true
            _astraError.value = null
            _astraReport.value = null
            _astraStageIndex.value = 1
            _astraStageStatus.value = "1/5 Decomposing problem…"
            try {
                val res = astraSolver.solve(trimmed) { idx, status ->
                    _astraStageIndex.value = idx
                    _astraStageStatus.value = status
                }
                res.onSuccess { report ->
                    _astraReport.value = report
                }.onFailure { err ->
                    _astraError.value = err.localizedMessage ?: "Astra Deep-Solve failed."
                }
            } finally {
                _isAstraSolving.value = false
            }
        }
    }

    fun sendAstraResultToChat(finalAnswer: String) {
        val text = finalAnswer.trim()
        if (text.isBlank()) return
        viewModelScope.launch {
            val threadId = _activeThreadId.value ?: repository.createThread("Astra Solve").also {
                _activeThreadId.value = it
            }
            repository.addMessage(
                threadId = threadId,
                role = "assistant",
                content = text,
                thoughtSummary = "Verified via Astra 5-Stage Deep-Solve (Decompose -> Multi-Path -> Verify -> Red-Team -> Synthesize).",
                engineUsed = "Astra Deep-Solve"
            )
            _activeTab.value = AuraTab.CHAT
        }
    }

    fun setZeroKnowledgeEnabled(enabled: Boolean) {
        _zeroKnowledgeEnabled.value = enabled
        shieldPrefs.edit().putBoolean("zk_enabled", enabled).apply()
    }

    fun toggleZeroKnowledge() {
        val next = !_zeroKnowledgeEnabled.value
        setZeroKnowledgeEnabled(next)
        viewModelScope.launch {
            _toastEvents.emit(
                if (next) "Zero-Knowledge Shield ON — PII masked locally before AI."
                else "Zero-Knowledge Shield paused."
            )
        }
    }

    private fun recordMaskedCount(delta: Int) {
        if (delta <= 0) return
        val total = _totalItemsMasked.value + delta
        _totalItemsMasked.value = total
        shieldPrefs.edit().putInt("zk_total_masked", total).apply()
    }

    fun scanFinePrintText(rawText: String, sourceLabel: String = "Pasted Fine Print") {
        val trimmed = rawText.trim()
        if (trimmed.length < 15 || _isAnalyzingXRay.value) return
        viewModelScope.launch {
            _isAnalyzingXRay.value = true
            _xRayError.value = null
            try {
                val useZk = _zeroKnowledgeEnabled.value
                val scrubRes = if (useZk) LocalPrivacyScrubber.scrub(trimmed) else null
                val payload = scrubRes?.scrubbedText ?: trimmed
                val masked = scrubRes?.count ?: 0
                if (scrubRes != null && masked > 0) {
                    recordMaskedCount(masked)
                    _lastShieldReceipt.value = ShieldReceipt(
                        timestamp = System.currentTimeMillis(),
                        scrubbedCount = masked,
                        categoryCounts = scrubRes.categoryBreakdown(),
                        diffText = scrubRes.buildAuditDiff(),
                        cloudPreview = payload.take(220)
                    )
                }
                val result = if (_forceOfflineTurn.value) {
                    Result.success(OfflineDarkPatternScanner.scan(payload, sourceLabel, masked))
                } else {
                    planner.analyzeDarkPatterns(
                        text = payload,
                        bitmap = null,
                        sourceLabel = sourceLabel,
                        scrubbedCount = masked
                    )
                }
                result.onSuccess { report ->
                    val restoredReport = if (scrubRes != null) {
                        report.copy(
                            tldr = scrubRes.restore(report.tldr),
                            pushbackEmailBody = scrubRes.restore(report.pushbackEmailBody)
                        )
                    } else report
                    _latestXRayReport.value = restoredReport
                }.onFailure { err ->
                    _xRayError.value = err.localizedMessage ?: "X-Ray scan failed."
                }
            } finally {
                _isAnalyzingXRay.value = false
            }
        }
    }

    fun scanFinePrintScreenshot(uri: Uri) {
        if (_isAnalyzingXRay.value) return
        viewModelScope.launch {
            _isAnalyzingXRay.value = true
            _xRayError.value = null
            try {
                val app = getApplication<Application>()
                val bitmap = withContext(Dispatchers.IO) {
                    val decoded = com.example.core.AuraRuntimePool.decodeSampledBitmapFromUri(
                        context = app,
                        uri = uri,
                        maxDimensionPx = 1024,
                        useRgb565 = false
                    ) ?: return@withContext null
                    ScreenCaptureBridge.downscaleIfNeeded(decoded, 1024)
                }
                if (bitmap == null) {
                    _xRayError.value = "Could not open that screenshot. Try another image."
                    return@launch
                }
                planner.analyzeDarkPatterns(
                    text = null,
                    bitmap = bitmap,
                    sourceLabel = "Screenshot",
                    scrubbedCount = 0
                ).onSuccess { report ->
                    _latestXRayReport.value = report
                }.onFailure { err ->
                    _xRayError.value = err.localizedMessage ?: "Screenshot X-Ray failed."
                }
            } finally {
                _isAnalyzingXRay.value = false
            }
        }
    }

    fun scanWorkspaceFileForDarkPatterns(relativePath: String) {
        if (_isAnalyzingXRay.value) return
        viewModelScope.launch {
            _isAnalyzingXRay.value = true
            _xRayError.value = null
            try {
                val extracted = withContext(Dispatchers.IO) {
                    workspace.resolveSafe(relativePath)
                        ?.takeIf { it.exists() && it.isFile }
                        ?.let { workspace.getIndexedOrExtractedText(it) }
                        ?.takeIf { it.isNotBlank() }
                        ?: workspace.readFileText(relativePath).getOrNull()
                }
                if (extracted.isNullOrBlank()) {
                    _xRayError.value = "No readable text found in $relativePath. Try taking a screenshot of the key page instead."
                    return@launch
                }
                _isAnalyzingXRay.value = false
                scanFinePrintText(extracted, sourceLabel = relativePath)
            } catch (e: CancellationException) {
                _isAnalyzingXRay.value = false
                throw e
            } catch (e: Exception) {
                _xRayError.value = e.localizedMessage ?: "Could not scan $relativePath."
                _isAnalyzingXRay.value = false
            }
        }
    }

    fun renameThread(threadId: Long, newTopic: String) {
        viewModelScope.launch {
            repository.renameThreadTopic(threadId, newTopic)
        }
    }

    fun toggleReasoningEffort() {
        viewModelScope.launch {
            val current = repository.getSettingsOnce()
            val next = if (current.reasoningEffort == ReasoningEffort.FAST) {
                ReasoningEffort.THINK
            } else {
                ReasoningEffort.FAST
            }
            repository.saveSettings(current.copy(reasoningEffort = next))
        }
    }

    fun selectEngineMode(mode: EngineMode) {
        viewModelScope.launch {
            val current = repository.getSettingsOnce()
            repository.saveSettings(current.copy(engineMode = mode))
        }
    }

    fun setThemePreference(pref: ThemePreference) {
        viewModelScope.launch {
            val current = repository.getSettingsOnce()
            repository.saveSettings(current.copy(themePreference = pref))
        }
    }

    // --- Screen Vision & Autonomous UI Control (Accessibility + Firebase AI Logic) ---
    fun getInstalledApps(): List<LaunchableApp> =
        InstalledAppsHelper.listLaunchableApps(getApplication())

    fun isAccessibilityEnabled(): Boolean =
        AuraAccessibilityBridge.isEnabledInSettings(getApplication())

    fun openAccessibilitySettings() {
        AuraAccessibilityBridge.openAccessibilitySettings(getApplication())
    }

    fun clearPendingUiControlRequest() {
        pendingControlRequest = null
    }

    fun resumePendingUiControlIfReady() {
        val pending = pendingControlRequest ?: return
        val app = getApplication<Application>()
        if (AuraAccessibilityBridge.isServiceReady()) {
            pendingControlRequest = null
            startUiControlTask(
                appName = pending.appName,
                goal = pending.goal,
                insertUserBubble = pending.insertUserBubble
            )
            return
        }
        // When returning from Accessibility Settings, onServiceConnected() can arrive slightly after ON_RESUME.
        if (AuraAccessibilityBridge.isEnabledInSettings(app)) {
            viewModelScope.launch {
                repeat(15) {
                    delay(120L)
                    if (AuraAccessibilityBridge.isServiceReady()) {
                        val activePending = pendingControlRequest ?: return@launch
                        pendingControlRequest = null
                        startUiControlTask(
                            appName = activePending.appName,
                            goal = activePending.goal,
                            insertUserBubble = activePending.insertUserBubble
                        )
                        return@launch
                    }
                }
            }
        }
    }

    fun stopUiControl(fromBridge: Boolean = false) {
        pendingControlRequest = null
        val hadJob = activeUiControlJob?.isActive == true
        activeUiControlJob?.cancel()
        activeUiControlJob = null
        if (!fromBridge) {
            AuraAccessibilityBridge.updateAutomationProgress(getApplication(), controlling = false)
        }
        _isThinking.value = false
        _thinkingStatus.value = ""
        if (hadJob) {
            viewModelScope.launch {
                _toastEvents.emit("UI Control stopped.")
            }
        }
    }

    fun disableUiControl() {
        val app = getApplication<Application>()
        pendingControlRequest = null
        activeUiControlJob?.cancel()
        activeUiControlJob = null
        _isThinking.value = false
        _thinkingStatus.value = ""
        _streamingReply.value = ""
        val disabledDirectly = AuraAccessibilityBridge.disableControlService(app)
        if (!disabledDirectly && AuraAccessibilityBridge.isEnabledInSettings(app)) {
            AuraAccessibilityBridge.openAccessibilitySettings(app)
            viewModelScope.launch {
                _toastEvents.emit("Turn off Aura Chat in Accessibility Settings.")
            }
        } else {
            viewModelScope.launch {
                _toastEvents.emit("UI Control turned off.")
            }
        }
    }

    private fun detectAppNameFromUiGoal(goal: String): String? {
        val lower = goal.lowercase(Locale.ROOT)
        val apps = getInstalledApps()
        if (apps.isEmpty()) return null
        // Prefer longest matching app label to avoid matching "Phone" inside "PhonePe"
        return apps
            .sortedByDescending { it.label.length }
            .firstOrNull { app ->
                val label = app.label.trim().lowercase(Locale.ROOT)
                if (label.length < 3) return@firstOrNull false
                Regex("""\b${Regex.escape(label)}\b""").containsMatchIn(lower)
            }?.label
    }

    private fun looksLikeInAppControlRequest(prompt: String): Boolean {
        val lower = prompt.lowercase(Locale.ROOT)
        val actionVerbs = listOf(
            "search", "find", "play", "pause", "type", "click", "tap", "scroll",
            "send", "message", "msg", "dm", "reply", "call", "toggle", "turn on",
            "turn off", "enable", "disable", "press", "select", "open and",
            "khol ke", "kholke", "open karke", "baja", "chala", "likh", "dhoond",
            "kar de", "karde", "bhej", "like kar", "subscribe", "add to cart", "order"
        )
        return actionVerbs.any { it in lower }
    }

    private suspend fun executeLabToolForCoT(labId: String, input: String): Pair<Boolean, String> {
        val app = getApplication<Application>()
        return when (labId.trim().lowercase(Locale.ROOT)) {
            "swarm" -> {
                val targetId = input.trim().lowercase(Locale.ROOT).ifBlank { "workspace_audit" }
                val template = swarmTemplates.firstOrNull { it.id == targetId }
                    ?: swarmTemplates.firstOrNull { targetId in it.id || targetId in it.title.lowercase(Locale.ROOT) }
                    ?: swarmTemplates.firstOrNull()
                    ?: return false to "No Swarm template found."
                val runResult = swarmEngine.runWorkflow(template) { updated ->
                    _swarmRun.value = updated
                }
                val summary = buildString {
                    appendLine("Swarm Completed: ${runResult.workflowTitle}")
                    runResult.steps.forEach { st ->
                        appendLine("- [${st.status}] ${st.agentRole} · ${st.label}: ${st.outputPreview.take(260)}")
                    }
                    if (runResult.summaryMarkdown.isNotBlank()) {
                        appendLine()
                        appendLine(runResult.summaryMarkdown.take(1500))
                    }
                }.trim()
                true to summary
            }
            "device_context", "intent" -> {
                val snapshot = ProactiveContextEngine.collectSnapshot(
                    context = app,
                    motionState = "Live",
                    workspaceFileCount = _workspaceFiles.value.count { !it.isDirectory },
                    googleConnectedCount = _connectors.value.count { it.googleOAuthConnected },
                    recentTopic = threads.value.firstOrNull()?.title
                )
                val suggestions = ProactiveContextEngine.buildSuggestions(snapshot)
                val out = buildString {
                    appendLine("Device Context: battery=${snapshot.batteryPercent}% (charging=${snapshot.isCharging}), network=${snapshot.networkLabel} (online=${snapshot.isOnline}), freeRAM=${snapshot.availableRamMb}/${snapshot.totalRamMb} MB, period=${snapshot.periodLabel}")
                    if (suggestions.isNotEmpty()) {
                        appendLine("Proactive Suggestions:")
                        suggestions.take(4).forEach { s ->
                            appendLine("- ${s.title}: ${s.reason}")
                        }
                    }
                }.trim()
                true to out
            }
            "firewall_status", "firewall", "egress" -> {
                val s = egressAudit.summary.value
                val recent = egressAudit.entries.value.take(6)
                val out = buildString {
                    appendLine("Firewall Status: airGap=${s.airGapEnabled}, totalLogged=${s.totalRequests}, blocked=${s.blockedCount}, redactedItems=${s.totalRedacted}, totalBytes=${s.totalBytes}B")
                    recent.forEach { e ->
                        appendLine("- [${if (e.blocked) "BLOCKED" else "ALLOWED"}] ${e.service} -> ${e.host} (${e.bytesSent}B, masked=${e.redactedCount})")
                    }
                }.trim()
                true to out
            }
            "offline_stats", "offline" -> {
                val st = offlineOptimizer.getStats()
                val sc = offlineOptimizer.loadShortcuts()
                val out = buildString {
                    appendLine("Offline Engine: health=${st.healthLabel}, shortcuts=${st.shortcutCount}, keywords=${st.indexedKeywordCount}, indexBytes=${st.memoryFileBytes}, freeRamMb=${st.availableRamMb}")
                    sc.take(6).forEach { appendLine("- '${it.triggerPhrase}' -> ${it.responseOrCommand.take(80)} (${it.hitCount} uses)") }
                }.trim()
                true to out
            }
            "dark_pattern_scan", "xray" -> {
                val textToScan = input.trim()
                if (textToScan.isBlank()) {
                    false to "Provide raw terms/conditions or fine-print text in `input` to scan."
                } else {
                    val report = OfflineDarkPatternScanner.scan(textToScan, "CoT Scan", 0)
                    val out = buildString {
                        appendLine("Dark Pattern X-Ray: risk=${report.verdict} (score ${report.manipulationScore}/100), findings=${report.findings.size}")
                        report.findings.take(6).forEach { f ->
                            appendLine("- [${f.severity}] ${f.patternName}: ${f.whyItHurts}")
                        }
                    }.trim()
                    true to out
                }
            }
            "ui_inspect" -> {
                if (!AuraAccessibilityBridge.isServiceReady()) {
                    false to "Aura UI Control Accessibility Service is not enabled. Ask user to enable it in the UI Control tab."
                } else {
                    val snap = AuraAccessibilityBridge.captureScreenSnapshot(excludePackage = app.packageName)
                    if (snap == null) {
                        false to "Could not read screen snapshot."
                    } else {
                        true to snap.formattedTreeText().take(2400)
                    }
                }
            }
            "pantheon" -> {
                val dilemma = input.trim().ifBlank { return false to "Provide a dilemma/question in `input` for The Pantheon." }
                val res = frontierEngine.runPantheonDebate(dilemma, emptyList(), ruthless = true, autoSelectExperts = true)
                res.fold(
                    onSuccess = { s ->
                        _pantheonSession.value = s
                        true to s.toCoTTraceSummary().take(2600)
                    },
                    onFailure = { e -> false to "Pantheon debate failed: ${e.localizedMessage ?: "error"}" }
                )
            }
            "chronos" -> {
                val decision = input.trim().ifBlank { return false to "Provide a fork-in-the-road decision in `input` for Chronos." }
                val res = frontierEngine.simulateChronos(decision, horizon = "1 Year", twist = null)
                res.fold(
                    onSuccess = { sim ->
                        _chronosSimulation.value = sim
                        true to sim.toMarkdownReport().take(2400)
                    },
                    onFailure = { e -> false to "Chronos simulation failed: ${e.localizedMessage ?: "error"}" }
                )
            }
            "synapse" -> {
                val notes = input.trim().ifBlank { return false to "Provide notes/topic in `input` for SynapseWeave." }
                val res = frontierEngine.crystallizeSynapse(notes)
                res.fold(
                    onSuccess = { g ->
                        _synapseGraph.value = g
                        true to g.toMarkdownReport().take(2400)
                    },
                    onFailure = { e -> false to "SynapseWeave failed: ${e.localizedMessage ?: "error"}" }
                )
            }
            "red_team" -> {
                val target = input.trim().ifBlank { return false to "Provide an idea, code snippet, or contract in `input` for Red-Team Arena." }
                val res = frontierResearchEngine.runRedTeamArena(target, focus = "General")
                res.fold(
                    onSuccess = { s ->
                        _redTeamSession.value = s
                        true to s.toCoTTraceSummary().take(2400)
                    },
                    onFailure = { e -> false to "Red-Team Arena failed: ${e.localizedMessage ?: "error"}" }
                )
            }
            "pre_mortem" -> {
                val plan = input.trim().ifBlank { return false to "Provide a plan or goal in `input` for Pre-Mortem X-Ray." }
                val res = frontierResearchEngine.runPreMortemXRay(plan, horizon = "6 Months")
                res.fold(
                    onSuccess = { r ->
                        _preMortemReport.value = r
                        true to r.toCoTTraceSummary().take(2400)
                    },
                    onFailure = { e -> false to "Pre-Mortem X-Ray failed: ${e.localizedMessage ?: "error"}" }
                )
            }
            "backtrack" -> {
                val arg = input.trim().ifBlank { return false to "Provide a claim or reasoning chain in `input` for Logic Backtrack Lab." }
                val res = frontierResearchEngine.runLogicBacktrack(arg)
                res.fold(
                    onSuccess = { r ->
                        _backtrackReport.value = r
                        true to r.toCoTTraceSummary().take(2400)
                    },
                    onFailure = { e -> false to "Logic Backtrack failed: ${e.localizedMessage ?: "error"}" }
                )
            }
            "bias_mirror" -> {
                val statement = input.trim().ifBlank { return false to "Provide a belief, claim, or decision in `input` for Steelman & Bias Mirror." }
                val res = radicalCognitionEngine.runBiasMirror(statement)
                res.fold(
                    onSuccess = { r ->
                        _biasMirrorReport.value = r
                        true to r.toCoTTraceSummary().take(2400)
                    },
                    onFailure = { e -> false to "Steelman & Bias Mirror failed: ${e.localizedMessage ?: "error"}" }
                )
            }
            "butterfly" -> {
                val action = input.trim().ifBlank { return false to "Provide an action or policy change in `input` for Butterfly Effect Simulator." }
                val res = radicalCognitionEngine.runButterflySim(action)
                res.fold(
                    onSuccess = { r ->
                        _butterflyReport.value = r
                        true to r.toCoTTraceSummary().take(2400)
                    },
                    onFailure = { e -> false to "Butterfly Effect Simulator failed: ${e.localizedMessage ?: "error"}" }
                )
            }
            "game_theory" -> {
                val scenario = input.trim().ifBlank { return false to "Provide a negotiation or multi-party scenario in `input` for Game-Theory Matrix." }
                val res = radicalCognitionEngine.runGameTheoryMatrix(scenario)
                res.fold(
                    onSuccess = { r ->
                        _gameTheoryReport.value = r
                        true to r.toCoTTraceSummary().take(2400)
                    },
                    onFailure = { e -> false to "Game-Theory Matrix failed: ${e.localizedMessage ?: "error"}" }
                )
            }
            "time_machine" -> {
                val moment = input.trim().ifBlank { return false to "Provide a past decision or missed chance in `input` for Counter-Factual Time Machine." }
                val res = extremeLabEngine.runTimeMachine(moment)
                res.fold(
                    onSuccess = { r ->
                        _timeMachineReport.value = r
                        true to r.toCoTTraceSummary().take(2400)
                    },
                    onFailure = { e -> false to "Time Machine failed: ${e.localizedMessage ?: "error"}" }
                )
            }
            "manipulation_radar" -> {
                val msg = input.trim().ifBlank { return false to "Provide a message, email, or pitch in `input` for Lie & Manipulation Radar." }
                val res = extremeLabEngine.runManipulationRadar(msg)
                res.fold(
                    onSuccess = { r ->
                        _radarReport.value = r
                        true to r.toCoTTraceSummary().take(2400)
                    },
                    onFailure = { e -> false to "Manipulation Radar failed: ${e.localizedMessage ?: "error"}" }
                )
            }
            "chaos_lab" -> {
                val goal = input.trim().ifBlank { return false to "Provide a goal in `input` for Inversion & Chaos Architect." }
                val res = extremeLabEngine.runChaosLab(goal)
                res.fold(
                    onSuccess = { r ->
                        _chaosReport.value = r
                        true to r.toCoTTraceSummary().take(2400)
                    },
                    onFailure = { e -> false to "Chaos Lab failed: ${e.localizedMessage ?: "error"}" }
                )
            }
            "negotiation_dojo" -> {
                val deal = input.trim().ifBlank { return false to "Provide a deal or offer in `input` for Negotiation Dojo." }
                val res = apexAgenticEngine.runNegotiationDojo(deal)
                res.fold(
                    onSuccess = { r ->
                        _dojoReport.value = r
                        true to r.toCoTTraceSummary().take(2400)
                    },
                    onFailure = { e -> false to "Negotiation Dojo failed: ${e.localizedMessage ?: "error"}" }
                )
            }
            "first_principles" -> {
                val prob = input.trim().ifBlank { return false to "Provide a problem or rule in `input` for First-Principles Decomposer." }
                val res = apexAgenticEngine.runFirstPrinciples(prob)
                res.fold(
                    onSuccess = { r ->
                        _firstPrinciplesReport.value = r
                        true to r.toCoTTraceSummary().take(2400)
                    },
                    onFailure = { e -> false to "First-Principles Decomposer failed: ${e.localizedMessage ?: "error"}" }
                )
            }
            "blind_spot" -> {
                val plan = input.trim().ifBlank { return false to "Provide a plan or purchase in `input` for Blind-Spot Interrogator." }
                val res = apexAgenticEngine.runBlindSpotInterrogator(plan)
                res.fold(
                    onSuccess = { r ->
                        _blindSpotReport.value = r
                        true to r.toCoTTraceSummary().take(2400)
                    },
                    onFailure = { e -> false to "Blind-Spot Interrogator failed: ${e.localizedMessage ?: "error"}" }
                )
            }
            "blox_fruit" -> {
                val raw = input.trim()
                val header = raw.substringBefore(":", "").trim()
                val body = raw.substringAfter(":", raw).trim().ifBlank { return false to "Provide a goal after ':' e.g. 'kitsune+buddha: study physics'." }
                val parts = header.split("+", "/", ",").map { it.trim() }.filter { it.isNotBlank() }
                val primary = parts.firstOrNull()?.let { BloxFruitCatalog.findById(it) } ?: BloxFruitCatalog.fruits.first()
                val fused = parts.getOrNull(1)?.let { BloxFruitCatalog.findById(it) }?.takeIf { it.id != primary.id }
                val res = bloxFruitEngine.castFruit(primary, fused, body)
                res.fold(
                    onSuccess = { r ->
                        _bloxFruitReport.value = r
                        true to r.toCoTTraceSummary().take(2400)
                    },
                    onFailure = { e -> false to "Blox Fruit Lab failed: ${e.localizedMessage ?: "error"}" }
                )
            }
            "mental_models" -> {
                val dilemma = input.trim().ifBlank { return false to "Provide a dilemma in `input` for Mental Model Switchboard." }
                val res = titanBlindSpotEngine.runMentalModels(dilemma)
                res.fold(
                    onSuccess = { r ->
                        _mentalModelsReport.value = r
                        true to r.toCoTTraceSummary().take(2400)
                    },
                    onFailure = { e -> false to "Mental Model Switchboard failed: ${e.localizedMessage ?: "error"}" }
                )
            }
            "sunk_cost" -> {
                val situation = input.trim().ifBlank { return false to "Provide the project, habit, or situation in `input` for Sunk-Cost Breaker." }
                val res = titanBlindSpotEngine.runSunkCostBreaker(situation)
                res.fold(
                    onSuccess = { r ->
                        _sunkCostReport.value = r
                        true to r.toCoTTraceSummary().take(2400)
                    },
                    onFailure = { e -> false to "Sunk-Cost Breaker failed: ${e.localizedMessage ?: "error"}" }
                )
            }
            "pitch_roaster" -> {
                val pitch = input.trim().ifBlank { return false to "Provide a pitch, hook, or idea in `input` for Tough Panel Pitch Roaster." }
                val res = titanBlindSpotEngine.runPitchRoaster(pitch)
                res.fold(
                    onSuccess = { r ->
                        _pitchRoastReport.value = r
                        true to r.toCoTTraceSummary().take(2400)
                    },
                    onFailure = { e -> false to "Pitch Roaster failed: ${e.localizedMessage ?: "error"}" }
                )
            }
            "vault_status", "vault" -> {
                val st = vaultManager.getStatus()
                true to "Zero-Trace Vault (metadata only — secrets never leave device): entries=${st.entryCount}, algorithm=${st.algorithm}, backing=${st.hardwareBacking}, unlocked=${_vaultUnlocked.value}"
            }
            else -> false to "Unknown Lab tool '$labId'. Supported: pantheon, blox_fruit, mental_models, sunk_cost, pitch_roaster, negotiation_dojo, first_principles, blind_spot, time_machine, manipulation_radar, chaos_lab, chronos, synapse, red_team, pre_mortem, backtrack, bias_mirror, butterfly, game_theory, swarm, device_context, firewall_status, offline_stats, dark_pattern_scan, ui_inspect, vault_status."
        }
    }

    fun runPantheonDebate(dilemma: String, personas: List<PantheonPersona>, ruthless: Boolean) {
        if (_isPantheonRunning.value || dilemma.isBlank()) return
        viewModelScope.launch {
            _isPantheonRunning.value = true
            _pantheonError.value = null
            try {
                if (egressAudit.isAirGapActive()) {
                    _pantheonError.value = "Air-Gap Mode is active. Disable Firewall Air-Gap to run The Pantheon."
                    return@launch
                }
                egressAudit.record("The Pantheon War Room", "firebasevertexai.googleapis.com", dilemma)
                frontierEngine.runPantheonDebate(
                    dilemma = dilemma,
                    selectedPersonas = personas,
                    ruthless = ruthless,
                    autoSelectExperts = personas.isEmpty()
                )
                    .onSuccess { _pantheonSession.value = it }
                    .onFailure { _pantheonError.value = it.localizedMessage ?: "Debate failed." }
            } finally {
                _isPantheonRunning.value = false
            }
        }
    }

    fun runChronosSimulation(decision: String, horizon: String, twist: String?) {
        if (_isChronosRunning.value || decision.isBlank()) return
        viewModelScope.launch {
            _isChronosRunning.value = true
            _chronosError.value = null
            try {
                if (egressAudit.isAirGapActive()) {
                    _chronosError.value = "Air-Gap Mode is active. Disable Firewall Air-Gap to run Chronos."
                    return@launch
                }
                egressAudit.record("Chronos Multiverse", "firebasevertexai.googleapis.com", decision + twist.orEmpty())
                frontierEngine.simulateChronos(decision, horizon, twist)
                    .onSuccess { _chronosSimulation.value = it }
                    .onFailure { _chronosError.value = it.localizedMessage ?: "Simulation failed." }
            } finally {
                _isChronosRunning.value = false
            }
        }
    }

    fun crystallizeSynapse(rawInput: String) {
        if (_isSynapseRunning.value || rawInput.isBlank()) return
        viewModelScope.launch {
            _isSynapseRunning.value = true
            _synapseError.value = null
            try {
                if (egressAudit.isAirGapActive()) {
                    _synapseError.value = "Air-Gap Mode is active. Disable Firewall Air-Gap to run SynapseWeave."
                    return@launch
                }
                egressAudit.record("SynapseWeave Graph", "firebasevertexai.googleapis.com", rawInput)
                frontierEngine.crystallizeSynapse(rawInput)
                    .onSuccess { _synapseGraph.value = it }
                    .onFailure { _synapseError.value = it.localizedMessage ?: "Graph crystallization failed." }
            } finally {
                _isSynapseRunning.value = false
            }
        }
    }

    fun drillSynapseNode(nodeId: String) {
        val current = _synapseGraph.value ?: return
        if (_isSynapseDrilling.value) return
        viewModelScope.launch {
            _isSynapseDrilling.value = true
            _synapseError.value = null
            try {
                frontierEngine.drillSynapseNode(current, nodeId)
                    .onSuccess { _synapseGraph.value = it }
                    .onFailure { _synapseError.value = it.localizedMessage ?: "Could not expand node." }
            } finally {
                _isSynapseDrilling.value = false
            }
        }
    }

    fun buildFrontierPptx(title: String, markdownReport: String) {
        quickExportMessage("# $title\n\n$markdownReport", "pptx")
    }

    fun runRedTeamArena(target: String, focus: String) {
        if (_isRedTeamRunning.value || target.isBlank()) return
        viewModelScope.launch {
            _isRedTeamRunning.value = true
            _redTeamError.value = null
            try {
                if (egressAudit.isAirGapActive()) {
                    _redTeamError.value = "Air-Gap Mode is active. Disable Firewall Air-Gap to run Red-Team Arena."
                    return@launch
                }
                egressAudit.record("Red-Team Arena", "firebasevertexai.googleapis.com", target)
                frontierResearchEngine.runRedTeamArena(target, focus)
                    .onSuccess { _redTeamSession.value = it }
                    .onFailure { _redTeamError.value = it.localizedMessage ?: "Red-Team duel failed." }
            } finally {
                _isRedTeamRunning.value = false
            }
        }
    }

    fun runPreMortemXRay(plan: String, horizon: String) {
        if (_isPreMortemRunning.value || plan.isBlank()) return
        viewModelScope.launch {
            _isPreMortemRunning.value = true
            _preMortemError.value = null
            try {
                if (egressAudit.isAirGapActive()) {
                    _preMortemError.value = "Air-Gap Mode is active. Disable Firewall Air-Gap to run Pre-Mortem X-Ray."
                    return@launch
                }
                egressAudit.record("Pre-Mortem X-Ray", "firebasevertexai.googleapis.com", plan)
                frontierResearchEngine.runPreMortemXRay(plan, horizon)
                    .onSuccess { _preMortemReport.value = it }
                    .onFailure { _preMortemError.value = it.localizedMessage ?: "Pre-Mortem failed." }
            } finally {
                _isPreMortemRunning.value = false
            }
        }
    }

    fun runLogicBacktrack(argument: String) {
        if (_isBacktrackRunning.value || argument.isBlank()) return
        viewModelScope.launch {
            _isBacktrackRunning.value = true
            _backtrackError.value = null
            try {
                if (egressAudit.isAirGapActive()) {
                    _backtrackError.value = "Air-Gap Mode is active. Disable Firewall Air-Gap to run Logic Backtrack Lab."
                    return@launch
                }
                egressAudit.record("Logic Backtrack Lab", "firebasevertexai.googleapis.com", argument)
                frontierResearchEngine.runLogicBacktrack(argument)
                    .onSuccess { _backtrackReport.value = it }
                    .onFailure { _backtrackError.value = it.localizedMessage ?: "Logic Backtrack failed." }
            } finally {
                _isBacktrackRunning.value = false
            }
        }
    }

    fun runBiasMirror(statement: String) {
        if (_isBiasMirrorRunning.value || statement.isBlank()) return
        viewModelScope.launch {
            _isBiasMirrorRunning.value = true
            _biasMirrorError.value = null
            try {
                if (egressAudit.isAirGapActive()) {
                    _biasMirrorError.value = "Air-Gap Mode is active. Disable Firewall Air-Gap to run Steelman & Bias Mirror."
                    return@launch
                }
                egressAudit.record("Steelman & Bias Mirror", "firebasevertexai.googleapis.com", statement)
                radicalCognitionEngine.runBiasMirror(statement)
                    .onSuccess { _biasMirrorReport.value = it }
                    .onFailure { _biasMirrorError.value = it.localizedMessage ?: "Bias Mirror audit failed." }
            } finally {
                _isBiasMirrorRunning.value = false
            }
        }
    }

    fun runButterflySim(action: String, domain: String) {
        if (_isButterflyRunning.value || action.isBlank()) return
        viewModelScope.launch {
            _isButterflyRunning.value = true
            _butterflyError.value = null
            try {
                if (egressAudit.isAirGapActive()) {
                    _butterflyError.value = "Air-Gap Mode is active. Disable Firewall Air-Gap to run Butterfly Effect Simulator."
                    return@launch
                }
                egressAudit.record("Butterfly Effect Simulator", "firebasevertexai.googleapis.com", "$domain: $action")
                radicalCognitionEngine.runButterflySim(action, domain)
                    .onSuccess { _butterflyReport.value = it }
                    .onFailure { _butterflyError.value = it.localizedMessage ?: "Butterfly simulation failed." }
            } finally {
                _isButterflyRunning.value = false
            }
        }
    }

    fun runGameTheoryMatrix(scenario: String) {
        if (_isGameTheoryRunning.value || scenario.isBlank()) return
        viewModelScope.launch {
            _isGameTheoryRunning.value = true
            _gameTheoryError.value = null
            try {
                if (egressAudit.isAirGapActive()) {
                    _gameTheoryError.value = "Air-Gap Mode is active. Disable Firewall Air-Gap to run Game-Theory Matrix."
                    return@launch
                }
                egressAudit.record("Game-Theory & Incentive Matrix", "firebasevertexai.googleapis.com", scenario)
                radicalCognitionEngine.runGameTheoryMatrix(scenario)
                    .onSuccess { _gameTheoryReport.value = it }
                    .onFailure { _gameTheoryError.value = it.localizedMessage ?: "Game-Theory mapping failed." }
            } finally {
                _isGameTheoryRunning.value = false
            }
        }
    }

    fun runTimeMachine(moment: String) {
        if (_isTimeMachineRunning.value || moment.isBlank()) return
        viewModelScope.launch {
            _isTimeMachineRunning.value = true
            _timeMachineError.value = null
            try {
                if (egressAudit.isAirGapActive()) {
                    _timeMachineError.value = "Air-Gap Mode is active. Disable Firewall Air-Gap to run Time Machine."
                    return@launch
                }
                egressAudit.record("Counter-Factual Time Machine", "firebasevertexai.googleapis.com", moment)
                extremeLabEngine.runTimeMachine(moment)
                    .onSuccess { _timeMachineReport.value = it }
                    .onFailure { _timeMachineError.value = it.localizedMessage ?: "Time Machine failed." }
            } finally {
                _isTimeMachineRunning.value = false
            }
        }
    }

    fun runManipulationRadar(text: String) {
        if (_isRadarRunning.value || text.isBlank()) return
        viewModelScope.launch {
            _isRadarRunning.value = true
            _radarError.value = null
            try {
                if (egressAudit.isAirGapActive()) {
                    _radarError.value = "Air-Gap Mode is active. Disable Firewall Air-Gap to run Manipulation Radar."
                    return@launch
                }
                egressAudit.record("Lie & Manipulation Radar", "firebasevertexai.googleapis.com", text)
                extremeLabEngine.runManipulationRadar(text)
                    .onSuccess { _radarReport.value = it }
                    .onFailure { _radarError.value = it.localizedMessage ?: "Manipulation scan failed." }
            } finally {
                _isRadarRunning.value = false
            }
        }
    }

    fun runChaosLab(goal: String) {
        if (_isChaosRunning.value || goal.isBlank()) return
        viewModelScope.launch {
            _isChaosRunning.value = true
            _chaosError.value = null
            try {
                if (egressAudit.isAirGapActive()) {
                    _chaosError.value = "Air-Gap Mode is active. Disable Firewall Air-Gap to run Chaos Lab."
                    return@launch
                }
                egressAudit.record("Inversion & Chaos Architect", "firebasevertexai.googleapis.com", goal)
                extremeLabEngine.runChaosLab(goal)
                    .onSuccess { _chaosReport.value = it }
                    .onFailure { _chaosError.value = it.localizedMessage ?: "Chaos Lab failed." }
            } finally {
                _isChaosRunning.value = false
            }
        }
    }

    fun runNegotiationDojo(scenario: String) {
        if (_isDojoRunning.value || scenario.isBlank()) return
        viewModelScope.launch {
            _isDojoRunning.value = true
            _dojoError.value = null
            try {
                if (egressAudit.isAirGapActive()) {
                    _dojoError.value = "Air-Gap Mode is active. Disable Firewall Air-Gap to run Negotiation Dojo."
                    return@launch
                }
                egressAudit.record("Negotiation Dojo", "firebasevertexai.googleapis.com", scenario)
                apexAgenticEngine.runNegotiationDojo(scenario)
                    .onSuccess { _dojoReport.value = it }
                    .onFailure { _dojoError.value = it.localizedMessage ?: "Negotiation Dojo failed." }
            } finally {
                _isDojoRunning.value = false
            }
        }
    }

    fun runFirstPrinciples(problem: String) {
        if (_isFirstPrinciplesRunning.value || problem.isBlank()) return
        viewModelScope.launch {
            _isFirstPrinciplesRunning.value = true
            _firstPrinciplesError.value = null
            try {
                if (egressAudit.isAirGapActive()) {
                    _firstPrinciplesError.value = "Air-Gap Mode is active. Disable Firewall Air-Gap to run First-Principles."
                    return@launch
                }
                egressAudit.record("First-Principles Decomposer", "firebasevertexai.googleapis.com", problem)
                apexAgenticEngine.runFirstPrinciples(problem)
                    .onSuccess { _firstPrinciplesReport.value = it }
                    .onFailure { _firstPrinciplesError.value = it.localizedMessage ?: "First-Principles analysis failed." }
            } finally {
                _isFirstPrinciplesRunning.value = false
            }
        }
    }

    fun runBlindSpotInterrogator(plan: String) {
        if (_isBlindSpotRunning.value || plan.isBlank()) return
        viewModelScope.launch {
            _isBlindSpotRunning.value = true
            _blindSpotError.value = null
            try {
                if (egressAudit.isAirGapActive()) {
                    _blindSpotError.value = "Air-Gap Mode is active. Disable Firewall Air-Gap to run Blind-Spot Interrogator."
                    return@launch
                }
                egressAudit.record("Blind-Spot Interrogator", "firebasevertexai.googleapis.com", plan)
                apexAgenticEngine.runBlindSpotInterrogator(plan)
                    .onSuccess { _blindSpotReport.value = it }
                    .onFailure { _blindSpotError.value = it.localizedMessage ?: "Blind-Spot interrogation failed." }
            } finally {
                _isBlindSpotRunning.value = false
            }
        }
    }

    fun castBloxFruit(primary: BloxFruitSpec, fused: BloxFruitSpec?, userInput: String) {
        if (_isBloxFruitRunning.value || userInput.isBlank()) return
        viewModelScope.launch {
            _isBloxFruitRunning.value = true
            _bloxFruitError.value = null
            try {
                if (egressAudit.isAirGapActive()) {
                    _bloxFruitError.value = "Air-Gap Mode is active. Disable Firewall Air-Gap to cast Fruit Powers."
                    return@launch
                }
                egressAudit.record("Blox Fruits Power Lab", "firebasevertexai.googleapis.com", userInput)
                bloxFruitEngine.castFruit(primary, fused, userInput)
                    .onSuccess { _bloxFruitReport.value = it }
                    .onFailure { _bloxFruitError.value = it.localizedMessage ?: "Fruit awakening failed." }
            } finally {
                _isBloxFruitRunning.value = false
            }
        }
    }

    fun runMentalModels(dilemma: String) {
        if (_isMentalModelsRunning.value || dilemma.isBlank()) return
        viewModelScope.launch {
            _isMentalModelsRunning.value = true
            _mentalModelsError.value = null
            try {
                if (egressAudit.isAirGapActive()) {
                    _mentalModelsError.value = "Air-Gap Mode is active. Disable Firewall Air-Gap to run Mental Model Switchboard."
                    return@launch
                }
                egressAudit.record("Mental Model Switchboard", "firebasevertexai.googleapis.com", dilemma)
                titanBlindSpotEngine.runMentalModels(dilemma)
                    .onSuccess { _mentalModelsReport.value = it }
                    .onFailure { _mentalModelsError.value = it.localizedMessage ?: "Mental model analysis failed." }
            } finally {
                _isMentalModelsRunning.value = false
            }
        }
    }

    fun runSunkCostBreaker(situation: String) {
        if (_isSunkCostRunning.value || situation.isBlank()) return
        viewModelScope.launch {
            _isSunkCostRunning.value = true
            _sunkCostError.value = null
            try {
                if (egressAudit.isAirGapActive()) {
                    _sunkCostError.value = "Air-Gap Mode is active. Disable Firewall Air-Gap to run Sunk-Cost Breaker."
                    return@launch
                }
                egressAudit.record("Sunk-Cost Breaker", "firebasevertexai.googleapis.com", situation)
                titanBlindSpotEngine.runSunkCostBreaker(situation)
                    .onSuccess { _sunkCostReport.value = it }
                    .onFailure { _sunkCostError.value = it.localizedMessage ?: "Sunk-cost check failed." }
            } finally {
                _isSunkCostRunning.value = false
            }
        }
    }

    fun runPitchRoaster(pitch: String) {
        if (_isPitchRoastRunning.value || pitch.isBlank()) return
        viewModelScope.launch {
            _isPitchRoastRunning.value = true
            _pitchRoastError.value = null
            try {
                if (egressAudit.isAirGapActive()) {
                    _pitchRoastError.value = "Air-Gap Mode is active. Disable Firewall Air-Gap to run Pitch Roaster."
                    return@launch
                }
                egressAudit.record("Tough Panel Pitch Roaster", "firebasevertexai.googleapis.com", pitch)
                titanBlindSpotEngine.runPitchRoaster(pitch)
                    .onSuccess { _pitchRoastReport.value = it }
                    .onFailure { _pitchRoastError.value = it.localizedMessage ?: "Pitch roast failed." }
            } finally {
                _isPitchRoastRunning.value = false
            }
        }
    }

    fun startUiControlTask(
        appName: String?,
        goal: String,
        insertUserBubble: Boolean = true
    ) {
        val trimmedGoal = goal.trim().ifBlank { "Explore this screen and complete the task." }
        val cleanApp = appName?.trim()?.takeIf { it.isNotBlank() }
            ?: detectAppNameFromUiGoal(trimmedGoal)

        if (!AuraAccessibilityBridge.isServiceReady()) {
            pendingControlRequest = PendingControlRequest(
                appName = cleanApp,
                goal = trimmedGoal,
                insertUserBubble = insertUserBubble
            )
            _requestAccessibilityEvents.tryEmit(trimmedGoal)
            return
        }

        activeGenerationJob?.cancel()
        activeUiControlJob?.cancel()
        activeUiControlJob = viewModelScope.launch {
            runUiControlLoop(
                appName = cleanApp,
                goal = trimmedGoal,
                insertUserBubble = insertUserBubble
            )
        }
    }

    private suspend fun runUiControlLoop(
        appName: String?,
        goal: String,
        insertUserBubble: Boolean
    ) {
        val app = getApplication<Application>()
        val dynamicStepMode = 0 // 0 = run dynamically until goal completes, user stops, or stuck-loop guard trips
        val stepLog = mutableListOf<String>()
        var lastBitmap: Bitmap? = null
        var lastEngineLabel = "Firebase • UI Control"

        val threadId = _activeThreadId.value ?: repository.createThread(
            if (!appName.isNullOrBlank()) "Control · $appName" else "UI Control"
        ).also { _activeThreadId.value = it }

        if (insertUserBubble) {
            val isFirstTurn = repository.getHistoryMessages(threadId).isEmpty()
            val tag = if (!appName.isNullOrBlank()) "UI Control · $appName" else "UI Control"
            repository.addMessage(
                threadId = threadId,
                role = "user",
                content = "[$tag]\n$goal"
            )
            if (isFirstTurn) {
                repository.renameThreadTopic(threadId, tag)
            }
        }

        _isThinking.value = true
        _streamingReply.value = ""
        _thinkingStatus.value = if (!appName.isNullOrBlank()) "Opening $appName…" else "Starting UI Control…"
        AuraAccessibilityBridge.updateAutomationProgress(
            context = app,
            controlling = true,
            goal = goal,
            step = 0,
            maxSteps = dynamicStepMode,
            summary = _thinkingStatus.value
        )

        try {
            val selfPackage = app.packageName
            var expectedTargetPackage: String? = null
            if (!appName.isNullOrBlank()) {
                expectedTargetPackage = InstalledAppsHelper.resolveLaunchablePackage(app, appName)?.packageName
                val launched = withContext(Dispatchers.Main) {
                    InstalledAppsHelper.launchApp(app, appName)
                }
                val label = launched.getOrElse { err ->
                    repository.addMessage(
                        threadId = threadId,
                        role = "assistant",
                        content = err.localizedMessage ?: "Could not open $appName.",
                        isError = true
                    )
                    return
                }
                stepLog += "Opened $label"
                AuraAccessibilityBridge.waitForForegroundApp(
                    selfPackage = selfPackage,
                    targetPackage = expectedTargetPackage,
                    timeoutMs = 5000L
                )
            }

            var finalSummary: String? = null
            var needsUserInput = false
            var endedWithError = false
            var consecutivePlanFailures = 0
            var didActInsideTarget = false
            var nudgedPrematureDone = false
            var lastActionSignature = ""
            var repeatedSignatureCount = 0
            var step = 0

            while (true) {
                step++
                currentCoroutineContext().ensureActive()
                _thinkingStatus.value = "UI Control · Step $step: Reading UI…"
                AuraAccessibilityBridge.updateAutomationProgress(
                    context = app,
                    controlling = true,
                    goal = goal,
                    step = step,
                    maxSteps = dynamicStepMode,
                    summary = "Inspecting screen…"
                )

                val excludeSelf = if (!expectedTargetPackage.isNullOrBlank()) selfPackage else null
                val snapshot = AuraAccessibilityBridge.captureScreenSnapshot(excludePackage = excludeSelf)
                if (snapshot == null) {
                    endedWithError = true
                    finalSummary = "Lost Accessibility connection before finishing. Please re-enable Aura UI Control in Settings."
                    break
                }
                if (snapshot.bitmap != null) {
                    lastBitmap = snapshot.bitmap
                }

                // If step 1 still caught Aura's own window right after launching another app, wait and re-capture once.
                val activeSnapshot = if (step == 1 && !expectedTargetPackage.isNullOrBlank() && snapshot.packageName == selfPackage) {
                    AuraAccessibilityBridge.waitForForegroundApp(
                        selfPackage = selfPackage,
                        targetPackage = expectedTargetPackage,
                        timeoutMs = 3000L
                    )
                    AuraAccessibilityBridge.captureScreenSnapshot(excludePackage = selfPackage) ?: snapshot
                } else {
                    snapshot
                }
                if (activeSnapshot.bitmap != null) {
                    lastBitmap = activeSnapshot.bitmap
                }

                val planRes = planner.planNextUiStep(
                    goal = goal,
                    stepNumber = step,
                    maxSteps = dynamicStepMode,
                    previousSteps = stepLog,
                    snapshot = activeSnapshot
                )

                val (decision, engineLabel) = planRes.getOrElse { err ->
                    consecutivePlanFailures++
                    if (consecutivePlanFailures <= 3) {
                        stepLog += "Step $step: Transient AI error — retrying with fresh screen snapshot"
                        delay(1000L)
                        continue
                    }
                    endedWithError = true
                    finalSummary = "UI Control paused at step $step: ${err.localizedMessage ?: "Planning error"}"
                    break
                }
                consecutivePlanFailures = 0
                lastEngineLabel = engineLabel

                val actionSummary = decision.summary.ifBlank { decision.actionType }
                _thinkingStatus.value = "UI Control · Step $step: $actionSummary"
                _streamingReply.value = buildString {
                    stepLog.forEachIndexed { idx, line ->
                        appendLine("Step ${idx + 1} · Thought: $line")
                        appendLine()
                    }
                    appendLine("Step $step · Thought: $actionSummary")
                }.trim()
                AuraAccessibilityBridge.updateAutomationProgress(
                    context = app,
                    controlling = true,
                    goal = goal,
                    step = step,
                    maxSteps = dynamicStepMode,
                    summary = actionSummary
                )

                when (decision.actionType) {
                    "done" -> {
                        // Guard against bailing right after opening an app without actually controlling it.
                        if (!appName.isNullOrBlank() && !didActInsideTarget && !nudgedPrematureDone) {
                            nudgedPrematureDone = true
                            stepLog += "App is now open — perform the next on-screen action (tap, type, or scroll) for: $goal"
                            delay(500L)
                            continue
                        }
                        finalSummary = decision.summary.ifBlank { "Completed UI task on screen." }
                        break
                    }
                    "ask_user" -> {
                        needsUserInput = true
                        finalSummary = decision.summary.ifBlank { "Please complete this sensitive or confirmation step on screen." }
                        break
                    }
                    else -> {
                        val sig = "${decision.actionType}|${decision.elementIndex}|${decision.x}|${decision.y}|${decision.text}|${decision.direction}|${activeSnapshot.packageName}|${activeSnapshot.nodes.size}"
                        if (sig == lastActionSignature) {
                            repeatedSignatureCount++
                        } else {
                            lastActionSignature = sig
                            repeatedSignatureCount = 1
                        }
                        if (repeatedSignatureCount >= 5) {
                            endedWithError = true
                            finalSummary = "Paused at step $step because the same screen action ($actionSummary) repeated 5 times with no visible UI change. Try guiding the next step."
                            break
                        }

                        val uiAction = decision.toUiAction()
                        if (uiAction == null) {
                            stepLog += "Step $step: Ignored incomplete action (${decision.actionType})"
                            delay(600L)
                            continue
                        }
                        val execRes = AuraAccessibilityBridge.performAction(uiAction, activeSnapshot)
                        val outcome = execRes.fold(
                            onSuccess = {
                                if (uiAction !is UiControlStepAction.Wait) {
                                    didActInsideTarget = true
                                }
                                it
                            },
                            onFailure = { "Failed: ${it.localizedMessage}" }
                        )
                        stepLog += "Step $step: $actionSummary ($outcome)"
                        if (uiAction is UiControlStepAction.OpenApp) {
                            val nextPkg = InstalledAppsHelper.resolveLaunchablePackage(app, uiAction.appName)?.packageName
                            if (!nextPkg.isNullOrBlank()) expectedTargetPackage = nextPkg
                            AuraAccessibilityBridge.waitForForegroundApp(selfPackage, nextPkg, timeoutMs = 4500L)
                        } else {
                            delay(1200L)
                        }
                    }
                }
            }

            if (finalSummary == null) {
                finalSummary = "UI Control finished after $step step(s)."
            }

            val savedThumb = lastBitmap?.let { bmp ->
                withContext(Dispatchers.IO) {
                    ScreenCaptureBridge.saveCaptureThumbnail(app, bmp)
                }
            }

            val formattedReply = buildString {
                appendLine(finalSummary)
                if (stepLog.isNotEmpty()) {
                    appendLine()
                    appendLine("### Actions Performed")
                    stepLog.forEach { appendLine("- $it") }
                }
            }.trim()

            val uiThoughtTrace = buildString {
                stepLog.forEachIndexed { idx, line ->
                    appendLine("Step ${idx + 1} · Thought: $line")
                    appendLine()
                }
            }.trim().ifBlank { "Autonomous UI Control loop (${stepLog.size} action steps)" }

            repository.addMessage(
                threadId = threadId,
                role = "assistant",
                content = formattedReply,
                thoughtSummary = uiThoughtTrace,
                engineUsed = lastEngineLabel,
                imagePath = savedThumb,
                isError = endedWithError
            )

            val notifTitle = when {
                endedWithError -> "Aura UI Control paused"
                needsUserInput -> "Aura needs your input"
                else -> "Aura UI Control finished"
            }
            ScreenCaptureBridge.showAnalysisReadyNotification(app, notifTitle, finalSummary)
        } catch (e: CancellationException) {
            if (stepLog.isNotEmpty()) {
                val savedThumb = lastBitmap?.let { bmp ->
                    withContext(Dispatchers.IO) {
                        ScreenCaptureBridge.saveCaptureThumbnail(app, bmp)
                    }
                }
                repository.addMessage(
                    threadId = threadId,
                    role = "assistant",
                    content = buildString {
                        appendLine("UI Control stopped by user.")
                        appendLine()
                        appendLine("### Completed Before Stop")
                        stepLog.forEach { appendLine("- $it") }
                    }.trim(),
                    engineUsed = lastEngineLabel,
                    imagePath = savedThumb
                )
            }
            throw e
        } catch (e: Exception) {
            repository.addMessage(
                threadId = threadId,
                role = "assistant",
                content = e.localizedMessage ?: "UI Control encountered an error.",
                isError = true
            )
        } finally {
            AuraAccessibilityBridge.updateAutomationProgress(app, controlling = false)
            _isThinking.value = false
            _thinkingStatus.value = ""
            _streamingReply.value = ""
        }
    }

    fun clearPendingVisionRequest() {
        pendingVisionRequest = null
    }

    fun onScreenCaptureGranted(resultCode: Int, data: Intent) {
        val app = getApplication<Application>()
        ScreenVisionService.start(app, resultCode, data)
        val pending = pendingVisionRequest
        pendingVisionRequest = null
        viewModelScope.launch {
            if (pending != null) {
                repeat(40) {
                    if (ScreenCaptureBridge.state.value.isActive) return@repeat
                    delay(50L)
                }
                if (ScreenCaptureBridge.state.value.isActive) {
                    executeVisionInspection(
                        appName = pending.appName,
                        question = pending.question,
                        insertUserBubble = pending.insertUserBubble
                    )
                    return@launch
                }
            }
            _toastEvents.emit("Live Screen Vision enabled. Tap Vision to open & read any app.")
        }
    }

    fun stopScreenVision() {
        pendingVisionRequest = null
        if (ScreenCaptureBridge.state.value.isCapturing ||
            _thinkingStatus.value.contains("screen", ignoreCase = true) ||
            _thinkingStatus.value.contains("Vision", ignoreCase = true)
        ) {
            activeGenerationJob?.cancel()
            activeGenerationJob = null
            _isThinking.value = false
            _thinkingStatus.value = ""
            _streamingReply.value = ""
        }
        ScreenVisionService.stop(getApplication())
        viewModelScope.launch {
            _toastEvents.emit("Screen Vision stopped.")
        }
    }

    fun launchAndInspectScreen(appName: String?, question: String) {
        val trimmedQuestion = question.trim().ifBlank {
            "What is on this screen? Summarize key details and suggest next steps."
        }
        val cleanApp = appName?.trim()?.takeIf { it.isNotBlank() }

        if (!ScreenCaptureBridge.state.value.isActive) {
            pendingVisionRequest = PendingVisionRequest(
                appName = cleanApp,
                question = trimmedQuestion,
                insertUserBubble = true
            )
            _requestScreenCaptureEvents.tryEmit(Unit)
            return
        }

        executeVisionInspection(cleanApp, trimmedQuestion, insertUserBubble = true)
    }

    private fun executeVisionInspection(
        appName: String?,
        question: String,
        insertUserBubble: Boolean
    ) {
        val cleanApp = appName?.trim()?.takeIf { it.isNotBlank() }
        val app = getApplication<Application>()
        activeGenerationJob?.cancel()
        activeGenerationJob = viewModelScope.launch {
            var launchedLabel: String? = null
            if (cleanApp != null) {
                val targetPkg = InstalledAppsHelper.resolveLaunchablePackage(app, cleanApp)?.packageName
                val launchRes = withContext(Dispatchers.Main) {
                    InstalledAppsHelper.launchApp(app, cleanApp)
                }
                launchedLabel = launchRes.getOrElse { err ->
                    _toastEvents.emit(err.localizedMessage ?: "Unable to open $cleanApp.")
                    return@launch
                }
                if (AuraAccessibilityBridge.isServiceReady()) {
                    AuraAccessibilityBridge.waitForForegroundApp(app.packageName, targetPkg, timeoutMs = 4500L)
                }
            }
            captureAndAnalyzeScreenInternal(
                appLabel = launchedLabel,
                question = question,
                waitMs = if (launchedLabel != null && !AuraAccessibilityBridge.isServiceReady()) 2600L else 550L,
                insertUserBubble = insertUserBubble
            )
        }
    }

    fun analyzePickedScreenshot(uri: Uri, question: String) {
        val trimmedQuestion = question.trim().ifBlank {
            "What is on this screen? Summarize key details and suggest next steps."
        }
        activeGenerationJob?.cancel()
        activeGenerationJob = viewModelScope.launch {
            _isThinking.value = true
            _thinkingStatus.value = "Reading screenshot…"
            _streamingReply.value = ""
            try {
                val app = getApplication<Application>()
                val bitmap = withContext(Dispatchers.IO) {
                    val decoded = com.example.core.AuraRuntimePool.decodeSampledBitmapFromUri(
                        context = app,
                        uri = uri,
                        maxDimensionPx = 1280,
                        useRgb565 = false
                    ) ?: return@withContext null
                    ScreenCaptureBridge.downscaleIfNeeded(decoded, 1280)
                }
                if (bitmap == null) {
                    _toastEvents.emit("Could not read that image. Please choose another screenshot.")
                    return@launch
                }
                val savedPath = withContext(Dispatchers.IO) {
                    ScreenCaptureBridge.saveCaptureThumbnail(app, bitmap)
                }
                val threadId = _activeThreadId.value ?: repository.createThread("Screen Vision").also {
                    _activeThreadId.value = it
                }
                val isFirstTurn = repository.getHistoryMessages(threadId).isEmpty()
                repository.addMessage(
                    threadId = threadId,
                    role = "user",
                    content = "[Screen Vision · Screenshot]\n$trimmedQuestion",
                    imagePath = savedPath
                )
                if (isFirstTurn) {
                    repository.renameThreadTopic(threadId, "Screen Vision")
                }
                runVisionModelAndPersist(
                    threadId = threadId,
                    bitmap = bitmap,
                    savedPath = savedPath,
                    appLabel = null,
                    question = trimmedQuestion,
                    notifyUser = false
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _toastEvents.emit(e.localizedMessage ?: "Screenshot analysis failed.")
            } finally {
                _isThinking.value = false
                _thinkingStatus.value = ""
                _streamingReply.value = ""
            }
        }
    }

    private suspend fun captureAndAnalyzeScreenInternal(
        appLabel: String?,
        question: String,
        waitMs: Long,
        insertUserBubble: Boolean
    ) {
        val app = getApplication<Application>()
        _isThinking.value = true
        _thinkingStatus.value = if (!appLabel.isNullOrBlank()) {
            "Opening $appLabel & capturing screen…"
        } else {
            "Capturing current screen…"
        }
        _streamingReply.value = ""
        ScreenCaptureBridge.markCapturing(true, _thinkingStatus.value)
        try {
            val threadId = _activeThreadId.value ?: repository.createThread(
                if (!appLabel.isNullOrBlank()) "Vision · $appLabel" else "Screen Vision"
            ).also { _activeThreadId.value = it }

            var bitmap = ScreenCaptureBridge.captureLatestFrame(
                waitMs = waitMs,
                clearPreviousCache = !appLabel.isNullOrBlank()
            )
            if (bitmap == null && AuraAccessibilityBridge.isServiceReady()) {
                bitmap = AuraAccessibilityBridge.captureScreenshotOnly()
            }
            if (bitmap == null) {
                repository.addMessage(
                    threadId = threadId,
                    role = "assistant",
                    content = "I couldn't grab a screen frame yet. Make sure Live Screen Capture is active, or use **Pick Screenshot** inside the Vision sheet.",
                    isError = true
                )
                return
            }

            val savedPath = withContext(Dispatchers.IO) {
                ScreenCaptureBridge.saveCaptureThumbnail(app, bitmap)
            }

            if (insertUserBubble) {
                val isFirstTurn = repository.getHistoryMessages(threadId).isEmpty()
                val tag = if (!appLabel.isNullOrBlank()) "Screen Vision · $appLabel" else "Screen Vision"
                repository.addMessage(
                    threadId = threadId,
                    role = "user",
                    content = "[$tag]\n$question",
                    imagePath = savedPath
                )
                if (isFirstTurn) {
                    repository.renameThreadTopic(threadId, tag)
                }
            }

            runVisionModelAndPersist(
                threadId = threadId,
                bitmap = bitmap,
                savedPath = savedPath,
                appLabel = appLabel,
                question = question,
                notifyUser = !appLabel.isNullOrBlank()
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val id = _activeThreadId.value
            if (id != null) {
                repository.addMessage(
                    threadId = id,
                    role = "assistant",
                    content = e.localizedMessage ?: "Screen Vision failed.",
                    isError = true
                )
            }
        } finally {
            ScreenCaptureBridge.markCapturing(false, if (ScreenCaptureBridge.state.value.isActive) "Live screen capture ready" else "")
            _isThinking.value = false
            _thinkingStatus.value = ""
            _streamingReply.value = ""
        }
    }

    private suspend fun runVisionModelAndPersist(
        threadId: Long,
        bitmap: Bitmap,
        savedPath: String?,
        appLabel: String?,
        question: String,
        notifyUser: Boolean
    ) {
        _thinkingStatus.value = "Analyzing screen with Firebase Vision…"
        val result = planner.analyzeScreenImage(
            bitmap = bitmap,
            question = question,
            appLabel = appLabel,
            onPartialReply = { partial -> _streamingReply.value = partial }
        )
        result.onSuccess { turn ->
            repository.addMessage(
                threadId = threadId,
                role = "assistant",
                content = turn.reply,
                thoughtSummary = turn.thought.takeIf { it.isNotBlank() },
                engineUsed = turn.engineUsed,
                latencyMs = turn.latencyMs,
                imagePath = savedPath
            )
            if (notifyUser) {
                val title = if (!appLabel.isNullOrBlank()) "Aura read $appLabel" else "Aura Screen Vision ready"
                ScreenCaptureBridge.showAnalysisReadyNotification(getApplication(), title, turn.reply)
            }
        }.onFailure { err ->
            repository.addMessage(
                threadId = threadId,
                role = "assistant",
                content = err.localizedMessage ?: "Firebase Vision could not analyze the screen.",
                imagePath = savedPath,
                isError = true
            )
        }
    }

    fun startNewChat() {
        stopGeneration()
        _activeThreadId.value = null
        _composerInput.value = ""
        _attachedFilePath.value = null
        _attachedImagePaths.value = emptyList()
        _activeLimitlessTechnique.value = null
        _activeTab.value = AuraTab.CHAT
    }

    fun openThread(threadId: Long) {
        stopGeneration()
        _activeThreadId.value = threadId
        _activeTab.value = AuraTab.CHAT
    }

    fun deleteThread(threadId: Long) {
        viewModelScope.launch {
            repository.deleteThread(threadId)
            if (_activeThreadId.value == threadId) {
                _activeThreadId.value = null
            }
        }
    }

    fun prefillChatWithFolder(folder: String) {
        val label = if (isUserAccessiblePath(folder)) folder else "exports"
        _composerInput.value = "Summarize or list the files inside $label"
        _activeTab.value = AuraTab.CHAT
    }

    fun showDiff(title: String, diffText: String) {
        _activeDiff.value = title to diffText
    }

    fun dismissDiff() {
        _activeDiff.value = null
    }

    fun stopGeneration() {
        activeGenerationJob?.cancel()
        activeGenerationJob = null
        activeUiControlJob?.cancel()
        activeUiControlJob = null
        AuraAccessibilityBridge.updateAutomationProgress(getApplication(), controlling = false)
        _isThinking.value = false
        _thinkingStatus.value = ""
        _streamingReply.value = ""
    }

    fun speakOrStop(message: ChatMessageUiModel) {
        if (_speakingMessageId.value == message.id) {
            tts?.stop()
            _speakingMessageId.value = null
            return
        }
        if (!ttsReady || tts == null) {
            viewModelScope.launch { _toastEvents.emit("Voice playback is initializing or unavailable on this device.") }
            return
        }
        tts?.stop()
        _speakingMessageId.value = message.id
        tts?.speak(message.content.take(3500), TextToSpeech.QUEUE_FLUSH, null, "msg_${message.id}")
    }

    fun copyMessage(text: String) {
        val app = getApplication<Application>()
        val cb = app.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cb.setPrimaryClip(ClipData.newPlainText("Aura reply", text))
        viewModelScope.launch { _toastEvents.emit("Copied response to clipboard.") }
    }

    fun shareMessage(text: String) {
        val app = getApplication<Application>()
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, text)
        }
        val chooser = Intent.createChooser(intent, "Share Aura response")
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        app.startActivity(chooser)
    }

    fun regenerateMessage(assistantMessage: ChatMessageUiModel) {
        val list = activeMessages.value
        val prevUser = list.lastOrNull { it.role == "user" && it.id < assistantMessage.id } ?: return
        viewModelScope.launch {
            repository.deleteMessage(assistantMessage.id)
            sendMessage(overrideText = prevUser.content, forceOffline = null, skipInsertingUser = true)
        }
    }

    fun sendMessage(
        overrideText: String? = null,
        forceOffline: Boolean? = null,
        skipInsertingUser: Boolean = false
    ) {
        val text = (overrideText ?: _composerInput.value).trim()
        if (text.isBlank() || _isThinking.value) return
        offlineOptimizer.recordPrompt(text)

        LimitlessTechnique.detectFromText(text)?.let { detected ->
            _activeLimitlessTechnique.value = detected
            if (_limitlessAnimationsEnabled.value) {
                castOverlayNonce += 1
                _castOverlayEvent.value = detected to castOverlayNonce
            }
        }

        val airGapOn = egressAudit.isAirGapActive()
        val requestedOffline = forceOffline ?: _forceOfflineTurn.value
        val useOffline = airGapOn || requestedOffline
        val useWebSearch = !useOffline && _webSearchTurn.value
        if (airGapOn && !requestedOffline) {
            egressAudit.record("Firebase AI Logic", "firebasevertexai.googleapis.com", text, blocked = true)
        }
        val attached = _attachedFilePath.value
        val attachedImgs = _attachedImagePaths.value
        if (overrideText == null) {
            _composerInput.value = ""
            _attachedFilePath.value = null
            _attachedImagePaths.value = emptyList()
        }

        if (useOffline) {
            val matchedShortcut = offlineOptimizer.matchOfflineShortcut(text)
            if (matchedShortcut != null && matchedShortcut.responseOrCommand.lowercase() != text.lowercase()) {
                _offlineStats.value = offlineOptimizer.getStats()
                _learnedShortcuts.value = offlineOptimizer.loadShortcuts()
                sendMessage(overrideText = matchedShortcut.responseOrCommand, forceOffline = true, skipInsertingUser = skipInsertingUser)
                return
            }
        }

        activeGenerationJob = viewModelScope.launch {
            _isThinking.value = true
            _thinkingStatus.value = if (useOffline) "Checking offline rules…" else "Thinking…"
            _streamingReply.value = ""
            try {
                val threadId = _activeThreadId.value ?: repository.createThread("New Topic").also {
                    _activeThreadId.value = it
                }

                val priorMessages = repository.getHistoryMessages(threadId)
                val isFirstTurn = priorMessages.isEmpty()

                val turnContext = priorMessages.map {
                    ChatTurnContext(role = it.role, content = it.content)
                }

                if (!skipInsertingUser) {
                    val displayPrompt = buildString {
                        if (attached != null) appendLine("[Attached: $attached]")
                        if (attachedImgs.isNotEmpty()) appendLine("[Attached ${attachedImgs.size} photo(s): ${attachedImgs.joinToString(", ")}]")
                        append(text)
                    }
                    repository.addMessage(threadId = threadId, role = "user", content = displayPrompt)
                    if (isFirstTurn) {
                        repository.renameThreadIfDefault(threadId, text)
                    }
                }

                val baseSettings = repository.getSettingsOnce()
                val effectiveSettings = if (useOffline) {
                    baseSettings.copy(engineMode = EngineMode.OFFLINE_PARSER)
                } else {
                    baseSettings
                }

                val workspaceEntries = withContext(Dispatchers.IO) {
                    val topDirs = (workspace.listEntries("imports") + workspace.listEntries("exports"))
                        .filter { it.isDirectory }
                        .map { "${it.relativePath}/" }
                    val accessibleFiles = workspace.listAllFiles()
                        .filter { isUserAccessiblePath(it.relativePath) }
                        .map { it.relativePath }
                    (topDirs + accessibleFiles).distinct()
                }
                val mentionedSkillBlocks = rememberMentionedSkills(text)
                val hasExplicitFileRequest = attached != null ||
                    Regex("""#([a-zA-Z0-9_.\-/]+)""").containsMatchIn(text) ||
                    listOf(".pdf", ".docx", ".pptx", ".xlsx", ".csv", ".txt").any { text.lowercase(Locale.ROOT).contains(it) }
                val resolvedAttached = attached ?: if (attachedImgs.isNotEmpty() && !hasExplicitFileRequest) {
                    // Never hijack a photo question (e.g. handwritten notes) with an unrelated file from imports/!
                    null
                } else withContext(Dispatchers.IO) {
                    val lowerMsg = text.lowercase(Locale.ROOT)
                    val hashTokens = Regex("""#([a-zA-Z0-9_.\-/]+)""")
                        .findAll(text)
                        .map { it.groupValues[1].lowercase(Locale.ROOT) }
                        .toList()
                    val readableExts = setOf(
                        "pdf", "txt", "md", "docx", "pptx", "xlsx", "csv", "json", "log", "xml", "html", "htm"
                    ) + DocumentExportEngine.CODE_EXTENSIONS
                    val accessible = workspace.listAllFiles()
                        .filter { isUserAccessiblePath(it.relativePath) }
                        .filter { it.relativePath.substringAfterLast('.', "").lowercase(Locale.ROOT) in readableExts }
                        .map { it.relativePath }
                    // 0. Explicit #filename mention from chat composer popup
                    accessible.firstOrNull { entry ->
                        val fName = entry.substringAfterLast('/').lowercase(Locale.ROOT)
                        val relLower = entry.lowercase(Locale.ROOT)
                        hashTokens.any { tok -> fName == tok || relLower == tok || fName.substringBeforeLast('.') == tok }
                    } ?: accessible.firstOrNull { entry ->
                        // 1. Exact relative path or filename match (any readable doc/code type, >= 4 chars)
                        val fName = entry.substringAfterLast('/').lowercase(Locale.ROOT)
                        fName.length >= 4 && (lowerMsg.contains(fName) || lowerMsg.contains(entry.lowercase(Locale.ROOT)))
                    } ?: accessible.firstOrNull { entry ->
                        // 2. Basename without extension (only when user mentions reading/content/file)
                        val fName = entry.substringAfterLast('/').lowercase(Locale.ROOT)
                        val base = fName.substringBeforeLast('.')
                        val asksAboutFile = listOf("content", "kya hai", "kya h", "padho", "padh", "read", "summarize", "summary", "explain", "samjhao", "inside", "pdf", "file", "doc").any { lowerMsg.contains(it) }
                        asksAboutFile && base.length >= 4 && lowerMsg.contains(base)
                    }
                }
                val isPdfAttached = resolvedAttached != null && resolvedAttached.lowercase(Locale.ROOT).endsWith(".pdf")
                val attachedPdfBytes = if (resolvedAttached != null && isPdfAttached) {
                    withContext(Dispatchers.IO) {
                        val safePdf = workspace.resolveSafe(resolvedAttached)
                        // Inline-attach PDFs up to MAX_IMPORT_BYTES (100 MB)
                        if (safePdf != null && safePdf.exists() && safePdf.length() <= DocumentTextExtractor.MAX_IMPORT_BYTES) {
                            workspace.readPdfBytes(resolvedAttached)
                        } else null
                    }
                } else null
                val resolvedTextPath = attached ?: resolvedAttached
                val attachedContent = if (resolvedTextPath != null && attachedPdfBytes == null) {
                    withContext(Dispatchers.IO) {
                        val safeFile = workspace.resolveSafe(resolvedTextPath)
                        val extracted = if (safeFile != null && safeFile.exists() && safeFile.extension.equals("pdf", true)) {
                            val cached = workspace.getIndexedOrExtractedText(safeFile).trim()
                            if (cached.length >= 120 && DocumentTextExtractor.isReadableCleanText(cached)) {
                                cached
                            } else {
                                DocumentTextExtractor.extractPdfTextWithAi(safeFile).getOrNull()?.also { clean ->
                                    workspace.saveIndexText(safeFile, clean)
                                } ?: cached.ifBlank { null }
                            }
                        } else {
                            workspace.readFileText(resolvedTextPath).getOrNull()
                        }
                        extracted?.take(12000)?.let {
                            "File: $resolvedTextPath\n$it"
                        }
                    }
                } else null
                val personalSnippets = if (!useOffline && resolvedAttached == null && (attachedImgs.isEmpty() || hasExplicitFileRequest)) {
                    withContext(Dispatchers.IO) {
                        workspace.findRelevantPersonalDocSnippets(text)
                    }
                } else emptyList()

                val deepSearch = if (useWebSearch) {
                    _thinkingStatus.value = "Deep-searching web & verifying sources…"
                    egressAudit.record("Deep Multi-Source Search", "duckduckgo.com + wikipedia.org", text)
                    WebSearchClient.searchDeep(text, maxSources = 18, readTopPages = 2)
                } else null
                val webSources: List<WebSource> = deepSearch?.sources.orEmpty()
                val pageExcerpts = deepSearch?.pageExcerpts.orEmpty()

                val useZk = !useOffline && _zeroKnowledgeEnabled.value
                val vault = if (useZk) LocalPrivacyScrubber.createSessionVault() else null

                val safeUserText = vault?.scrub(text) ?: text
                val safeTurnContext = if (vault != null) {
                    turnContext.map { turn -> turn.copy(content = vault.scrub(turn.content)) }
                } else {
                    turnContext
                }
                val safeAttachedContent = buildString {
                    if (!attachedContent.isNullOrBlank()) appendLine(vault?.scrub(attachedContent) ?: attachedContent)
                    if (mentionedSkillBlocks.isNotEmpty()) {
                        appendLine("EXPLICITLY MENTIONED @SKILLS (follow their instructions carefully):")
                        mentionedSkillBlocks.forEach { appendLine(it) }
                    }
                    if (attachedImgs.isNotEmpty()) {
                        appendLine("ATTACHED USER PHOTO(S) (sent inline as real images — inspect pixels/handwriting directly first; also available for PPTX/PDF via ![Caption](path)):")
                        attachedImgs.forEachIndexed { idx, rel ->
                            appendLine("- Photo ${idx + 1}: $rel")
                        }
                    }
                }.trim().ifBlank { null }
                val safePersonalSnippets = if (vault != null) {
                    personalSnippets.map { vault.scrub(it) }
                } else {
                    personalSnippets
                }

                if (vault != null && vault.totalRedactions > 0) {
                    recordMaskedCount(vault.totalRedactions)
                    _lastShieldReceipt.value = vault.buildReceipt(text, safeUserText)
                }

                val attachedImageBitmaps: List<Bitmap> = if (!useOffline && attachedImgs.isNotEmpty()) {
                    _thinkingStatus.value = "Reading attached photo(s) & handwriting…"
                    withContext(Dispatchers.IO) {
                        attachedImgs.take(4).mapNotNull { rel ->
                            DeckMediaManager.loadWorkspaceImage(workspace, rel)?.decodeBitmap(1920)
                        }
                    }
                } else emptyList()

                _thinkingStatus.value = when {
                    useOffline -> "Running offline Android shortcuts…"
                    attachedImageBitmaps.isNotEmpty() -> "Reading photo & handwriting with Gemini Vision…"
                    attachedPdfBytes != null -> "Reading PDF with Firebase AI…"
                    webSources.isNotEmpty() -> "Synthesizing ${webSources.size} web sources…"
                    vault != null && vault.totalRedactions > 0 -> "Shielded ${vault.totalRedactions} item(s) • Drafting…"
                    personalSnippets.isNotEmpty() -> "Searching personal files + drafting…"
                    effectiveSettings.reasoningEffort == ReasoningEffort.THINK -> "Reasoning with Firebase AI…"
                    else -> "Drafting with Firebase AI…"
                }

                if (!useOffline) {
                    egressAudit.record(
                        service = if (attachedPdfBytes != null || attachedImageBitmaps.isNotEmpty()) "Firebase AI Vision/PDF" else "Firebase AI Logic",
                        host = "firebasevertexai.googleapis.com",
                        payload = safeUserText + safeAttachedContent.orEmpty(),
                        redactedCount = vault?.totalRedactions ?: 0
                    )
                }

                val result = try {
                    if (!useOffline && attachedPdfBytes == null && attachedImageBitmaps.isEmpty()) {
                        planner.respondWithTerminalCoT(
                        userMessage = safeUserText,
                        history = safeTurnContext,
                        workspaceContext = workspaceEntries,
                        attachedFileText = safeAttachedContent,
                        webSources = webSources,
                        pageExcerpts = pageExcerpts,
                        personalDocSnippets = safePersonalSnippets,
                        attachedPdfBytes = attachedPdfBytes,
                        attachedPdfName = null,
                        connectorsSummary = connectorsManager.summaryForPrompt(),
                        skillsSummary = skillsManager.buildCompactPromptIndex(),
                        plainTextMode = _plainTextMode.value,
                        autoSarvamToolsEnabled = _autoSarvamToolsEnabled.value,
                        settings = effectiveSettings,
                        maxCotSteps = 24,
                        onLoadSkill = { skillId -> skillsManager.getSkillById(skillId) },
                        onExecuteLabTool = { labId, input -> executeLabToolForCoT(labId, input) },
                        onExecuteWebSearch = { q ->
                            egressAudit.record("CoT Deep Web Search", "duckduckgo.com + wikipedia.org", q)
                            WebSearchClient.searchDeep(q, maxSources = 12, readTopPages = 2)
                        },
                        onExecuteReadOnlyConnector = { connId, act, payload ->
                            if (!connectorsManager.isReadOnlyAction(act)) {
                                com.example.core.ConnectorCallResult(
                                    success = false,
                                    summary = "Write action blocked in CoT",
                                    rawOutput = "Emit '$act' on $connId inside final 'actions' so Aura Guard can ask user approval."
                                )
                            } else {
                                connectorsManager.executeAction(connId, act, payload)
                            }
                        },
                        onExecuteReadOnlyCmd = { cmd ->
                            val cleanCmd = cmd.trim()
                            when {
                                terminalEngine.isCommandBlocked(cleanCmd) -> {
                                    CommandExecutionResult(
                                        output = "BLOCKED by Aura Guard: unsafe command not permitted inside CoT.",
                                        exitCode = 126,
                                        isError = true
                                    )
                                }
                                !terminalEngine.isReadOnlyCommand(cleanCmd) -> {
                                    CommandExecutionResult(
                                        output = "SKIPPED in autonomous CoT: mutating commands must be emitted in \"actions\" for user approval.",
                                        exitCode = 126,
                                        isError = true
                                    )
                                }
                                else -> {
                                    val res = terminalEngine.run(cleanCmd)
                                    appendAgentTerminalLog(cleanCmd, res)
                                    res
                                }
                            }
                        },
                        onExecuteSarvamTool = { toolId, input, targetLang, mode ->
                            val res = sarvamToolsEngine.execute(toolId, input, targetLang, mode)
                            _lastSarvamToolResult.value = res
                            res
                        },
                        onStageUpdate = { status, partialTrace ->
                            _thinkingStatus.value = status
                            if (partialTrace.isNotBlank()) {
                                _streamingReply.value = vault?.restore(partialTrace) ?: partialTrace
                            }
                        }
                    )
                } else {
                    planner.respond(
                        userMessage = safeUserText,
                        history = safeTurnContext,
                        workspaceContext = if (attachedImageBitmaps.isNotEmpty() && !hasExplicitFileRequest) emptyList() else workspaceEntries,
                        attachedFileText = safeAttachedContent,
                        webSources = webSources,
                        pageExcerpts = pageExcerpts,
                        personalDocSnippets = safePersonalSnippets,
                        attachedPdfBytes = attachedPdfBytes,
                        attachedPdfName = if (attachedPdfBytes != null) resolvedAttached else null,
                        attachedImageBitmaps = attachedImageBitmaps,
                        connectorsSummary = connectorsManager.summaryForPrompt(),
                        plainTextMode = _plainTextMode.value,
                        settings = effectiveSettings,
                        onPartialReply = { partial ->
                            _streamingReply.value = vault?.restore(partial) ?: partial
                        }
                    )
                    }
                } finally {
                    attachedImageBitmaps.forEach { bmp ->
                        if (!bmp.isRecycled) runCatching { bmp.recycle() }
                    }
                }

                val rawTurn = result.getOrElse { err ->
                    repository.addMessage(
                        threadId = threadId,
                        role = "assistant",
                        content = err.localizedMessage ?: "I couldn't complete that request.",
                        sources = webSources,
                        isError = true
                    )
                    return@launch
                }

                val turn = if (vault != null && vault.totalRedactions > 0) {
                    rawTurn.copy(
                        reply = vault.restore(rawTurn.reply),
                        thought = buildString {
                            vault.summaryTag()?.let { appendLine(it) }
                            val restoredThought = vault.restore(rawTurn.thought)
                            if (restoredThought.isNotBlank()) append(restoredThought)
                        }.trim(),
                        engineUsed = "${rawTurn.engineUsed} • Shield"
                    )
                } else {
                    rawTurn
                }

                // Prefer concise LLM-generated topic name on first turn
                if (isFirstTurn && !turn.topicTitle.isNullOrBlank()) {
                    repository.renameThreadTopic(threadId, turn.topicTitle)
                }

                var linkedRunId: Long? = null
                var persistedSteps: List<StepUiModel> = emptyList()

                if (turn.actions.isNotEmpty()) {
                    val explicitRequestedPages = DocumentExportEngine.detectRequestedPageCount(text)
                    // Attach user-picked photos, run accuracy-first PDF Architect or strict 10-slide PPTX Architect,
                    // passing full attachedPdfBytes & turn.reply so Q&A/answer PDFs are never corrupted,
                    // and auto-upgrade bare open_app when action verbs indicate UI automation.
                    val hasControlAction = turn.actions.any { it is AgentAction.ControlUi }
                    val enrichedActions = mutableListOf<AgentAction>()
                    for (action in turn.actions) {
                        val enriched = when {
                            action is AgentAction.CreateDocument -> {
                                val fmt = action.format.lowercase(Locale.ROOT).trim().removePrefix(".")
                                val isPdf = fmt == "pdf"
                                val isPptx = fmt in setOf("pptx", "ppt", "powerpoint", "slides")
                                val isVisualDoc = isPptx || isPdf
                                val targetPages = explicitRequestedPages ?: if (isPdf) 1 else DocumentExportEngine.DEFAULT_MIN_PAGES
                                val allImgs = if (attachedImgs.isNotEmpty()) (action.imagePaths + attachedImgs).distinct() else action.imagePaths
                                val strictContent = if (isVisualDoc && !useOffline && !egressAudit.isAirGapActive()) {
                                    _thinkingStatus.value = if (isPdf) {
                                        "Formatting accurate PDF document…"
                                    } else {
                                        "Architecting strict $targetPages-slide PPTX…"
                                    }
                                    val refs = buildString {
                                        if (!safeAttachedContent.isNullOrBlank()) {
                                            appendLine("ATTACHED SOURCE CONTEXT:")
                                            appendLine(safeAttachedContent.take(if (isPdf) 8000 else 2500))
                                        }
                                        if (safePersonalSnippets.isNotEmpty()) {
                                            appendLine("WORKSPACE DOCUMENT SNIPPETS:")
                                            safePersonalSnippets.forEach { appendLine("- $it") }
                                        }
                                    }.trim()
                                    val safeReplyForDoc = if (isPdf) {
                                        if (vault != null && vault.totalRedactions > 0) vault.scrub(turn.reply) else turn.reply
                                    } else ""
                                    val arch = planner.generateStructuredDeckContent(
                                        topic = action.title.ifBlank { turn.topicTitle.orEmpty() },
                                        format = if (isPdf) "pdf" else "pptx",
                                        targetSlides = targetPages,
                                        userRequest = safeUserText,
                                        referenceFacts = refs,
                                        webSources = if (turn.sources.isNotEmpty()) turn.sources else webSources,
                                        pageExcerpts = pageExcerpts,
                                        attachedImagePaths = allImgs,
                                        draftOutline = action.content,
                                        attachedPdfBytes = if (isPdf) attachedPdfBytes else null,
                                        assistantReply = safeReplyForDoc
                                    )
                                    val built = arch.getOrNull()
                                    if (!built.isNullOrBlank()) {
                                        if (vault != null && vault.totalRedactions > 0) vault.restore(built) else built
                                    } else {
                                        action.content
                                    }
                                } else {
                                    action.content
                                }
                                action.copy(
                                    content = strictContent,
                                    imagePaths = allImgs,
                                    minPages = targetPages
                                )
                            }
                            action is AgentAction.OpenApp && !hasControlAction && looksLikeInAppControlRequest(text) -> {
                                AgentAction.ControlUi(
                                    appName = action.appName,
                                    goal = text
                                )
                            }
                            else -> action
                        }
                        enrichedActions += enriched
                    }
                    val evaluated = GuardEngine.evaluateActions(enrichedActions, effectiveSettings)
                    val (runId, saved) = repository.createRun(
                        prompt = text,
                        thought = turn.thought.ifBlank { "Guarded Android action plan." },
                        engineUsed = turn.engineUsed,
                        steps = evaluated
                    )
                    linkedRunId = runId
                    persistedSteps = saved
                }

                repository.addMessage(
                    threadId = threadId,
                    role = "assistant",
                    content = turn.reply,
                    thoughtSummary = turn.thought.takeIf { it.isNotBlank() },
                    engineUsed = turn.engineUsed,
                    latencyMs = turn.latencyMs,
                    sources = turn.sources,
                    followUps = turn.followUps,
                    runId = linkedRunId
                )

                if (linkedRunId != null && persistedSteps.any { it.verdict.status == ApprovalStatus.AUTO_APPROVED && !it.verdict.blocked }) {
                    executeReadySteps(linkedRunId, persistedSteps)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val id = _activeThreadId.value
                if (id != null) {
                    repository.addMessage(
                        threadId = id,
                        role = "assistant",
                        content = e.localizedMessage ?: "Unexpected error.",
                        isError = true
                    )
                }
            } finally {
                _isThinking.value = false
                _thinkingStatus.value = ""
                _streamingReply.value = ""
            }
        }
    }

    fun approveStep(step: StepUiModel) {
        if (step.verdict.blocked || step.id == 0L) return
        viewModelScope.launch {
            repository.updateStepApproval(step.id, ApprovalStatus.USER_APPROVED)
            val approvedStep = step.copy(
                verdict = step.verdict.copy(status = ApprovalStatus.USER_APPROVED)
            )
            // Execute immediately on approval so tapping Approve actually creates the PPTX/file right away!
            val parentRun = history.value.firstOrNull { r -> r.steps.any { it.id == step.id } }
            if (parentRun != null) {
                val mergedSteps = parentRun.steps.map { if (it.id == step.id) approvedStep else it }
                executeReadySteps(parentRun.run.id, mergedSteps)
            } else {
                val approved = GuardEngine.issueApprovedAction(approvedStep) ?: return@launch
                repository.updateStep(approvedStep.copy(executionStatus = ExecutionStatus.RUNNING))
                val res = executor.execute(approved)
                repository.updateStep(
                    approvedStep.copy(
                        executionStatus = res.status,
                        output = res.output,
                        diffText = res.diffText,
                        undoMetadata = res.undoMetadata,
                        isReversible = res.undoMetadata != null
                    )
                )
                refreshWorkspaceFiles()
                _toastEvents.emit(res.output.take(120))
            }
        }
    }

    fun skipStep(step: StepUiModel) {
        if (step.verdict.blocked || step.id == 0L) return
        viewModelScope.launch {
            repository.updateStep(
                step.copy(
                    verdict = step.verdict.copy(status = ApprovalStatus.USER_SKIPPED),
                    executionStatus = ExecutionStatus.SKIPPED,
                    output = "Skipped by user."
                )
            )
        }
    }

    fun approveAllPending(run: TaskRunWithSteps) {
        viewModelScope.launch {
            val updatedSteps = run.steps.map { step ->
                if (!step.verdict.blocked &&
                    step.verdict.status == ApprovalStatus.PENDING_USER &&
                    step.executionStatus == ExecutionStatus.PENDING
                ) {
                    repository.updateStepApproval(step.id, ApprovalStatus.USER_APPROVED)
                    step.copy(verdict = step.verdict.copy(status = ApprovalStatus.USER_APPROVED))
                } else {
                    step
                }
            }
            executeReadySteps(run.run.id, updatedSteps)
        }
    }

    fun runApprovedInRun(run: TaskRunWithSteps) {
        viewModelScope.launch {
            executeReadySteps(run.run.id, run.steps)
        }
    }

    private suspend fun executeReadySteps(runId: Long, steps: List<StepUiModel>) {
        if (_executingRunId.value != null) return
        _executingRunId.value = runId
        try {
            val working = steps.toMutableList()
            var anyExecuted = false
            var pendingVision: AgentAction.InspectScreen? = null
            var pendingControl: AgentAction.ControlUi? = null

            val hasPendingControlForApp: Set<String> = working
                .mapNotNull { (it.action as? AgentAction.ControlUi)?.appName?.trim()?.lowercase(Locale.ROOT) }
                .toSet()

            for (i in working.indices) {
                val step = working[i]
                if (step.executionStatus == ExecutionStatus.DONE ||
                    step.executionStatus == ExecutionStatus.UNDONE ||
                    step.verdict.blocked
                ) {
                    continue
                }
                val approved = GuardEngine.issueApprovedAction(step) ?: continue
                anyExecuted = true

                val running = step.copy(executionStatus = ExecutionStatus.RUNNING)
                working[i] = running
                repository.updateStep(running)

                // Avoid double-launching an app when a ControlUi step for that same app is queued in the same run.
                if (approved.action is AgentAction.OpenApp &&
                    approved.action.appName.trim().lowercase(Locale.ROOT) in hasPendingControlForApp
                ) {
                    val skipped = step.copy(
                        executionStatus = ExecutionStatus.DONE,
                        output = "Handed off launch of ${approved.action.appName} to UI Control."
                    )
                    working[i] = skipped
                    repository.updateStep(skipped)
                    continue
                }

                if (approved.action is AgentAction.InspectScreen && !ScreenCaptureBridge.state.value.isActive) {
                    val finished = step.copy(
                        executionStatus = ExecutionStatus.DONE,
                        output = "Requested Android Screen Capture permission to inspect ${approved.action.appName ?: "the screen"}."
                    )
                    working[i] = finished
                    repository.updateStep(finished)
                    pendingVision = approved.action
                    continue
                }

                if (approved.action is AgentAction.ControlUi) {
                    val finished = step.copy(
                        executionStatus = ExecutionStatus.DONE,
                        output = "Queued UI Control task: ${approved.action.goal}"
                    )
                    working[i] = finished
                    repository.updateStep(finished)
                    pendingControl = approved.action
                    continue
                }

                val result = executor.execute(approved)
                val finished = step.copy(
                    executionStatus = result.status,
                    output = result.output,
                    diffText = result.diffText,
                    undoMetadata = result.undoMetadata,
                    isReversible = result.undoMetadata != null
                )
                working[i] = finished
                repository.updateStep(finished)

                if (result.status == ExecutionStatus.DONE && approved.action is AgentAction.CreateDocument) {
                    _toastEvents.emit("Ready: ${approved.action.summary()} — tap Open File!")
                }
                if (result.status == ExecutionStatus.DONE && approved.action is AgentAction.InspectScreen) {
                    pendingVision = approved.action
                }
            }

            repository.updateRunStatus(runId, computeRunStatus(working))
            if (anyExecuted) refreshWorkspaceFiles()

            if (pendingControl != null) {
                startUiControlTask(
                    appName = pendingControl.appName,
                    goal = pendingControl.goal,
                    insertUserBubble = false
                )
            } else {
                pendingVision?.let { visionAction ->
                    if (ScreenCaptureBridge.state.value.isActive) {
                        captureAndAnalyzeScreenInternal(
                            appLabel = visionAction.appName?.takeIf { it.isNotBlank() },
                            question = visionAction.question,
                            waitMs = if (!visionAction.appName.isNullOrBlank()) 2500L else 450L,
                            insertUserBubble = false
                        )
                    } else {
                        pendingVisionRequest = PendingVisionRequest(
                            appName = visionAction.appName?.takeIf { it.isNotBlank() },
                            question = visionAction.question,
                            insertUserBubble = false
                        )
                        _requestScreenCaptureEvents.tryEmit(Unit)
                    }
                }
            }
        } finally {
            _executingRunId.value = null
        }
    }

    fun undoStep(step: StepUiModel) {
        val meta = step.undoMetadata ?: return
        if (step.isUndone || step.id == 0L) return

        viewModelScope.launch {
            executor.undo(meta).onSuccess { message ->
                repository.markStepUndone(step.id, "Undone: $message")
                refreshWorkspaceFiles()
                _toastEvents.emit("Undone: $message")
            }.onFailure { err ->
                _toastEvents.emit(err.localizedMessage ?: "Undo failed.")
            }
        }
    }

    fun undoRun(runWithSteps: TaskRunWithSteps) {
        val reversible = runWithSteps.steps
            .filter { it.isReversible && !it.isUndone }
            .sortedByDescending { it.stepIndex }
        if (reversible.isEmpty()) return

        viewModelScope.launch {
            var count = 0
            for (step in reversible) {
                val meta = step.undoMetadata ?: continue
                val res = executor.undo(meta)
                if (res.isSuccess) {
                    repository.markStepUndone(step.id, "Undone: ${res.getOrNull().orEmpty()}")
                    count++
                }
            }
            if (count > 0) {
                repository.updateRunStatus(runWithSteps.run.id, "UNDONE")
                refreshWorkspaceFiles()
                _toastEvents.emit("Rolled back $count change(s).")
            } else {
                _toastEvents.emit("Could not roll back steps.")
            }
        }
    }

    // --- Files Tab Operations (Strictly scoped to imports/ and exports/ only; other workspace folders remain secret) ---
    fun navigateFolder(relativePath: String) {
        if (!isUserAccessiblePath(relativePath)) {
            viewModelScope.launch { _toastEvents.emit("Only Import and Export files are accessible.") }
            return
        }
        _currentFolder.value = relativePath.trim().trim('/')
        refreshWorkspaceFiles()
    }

    fun navigateUpFolder() {
        val current = _currentFolder.value.trim().trim('/')
        if (current.isBlank() || current == "exports" || current == "imports") {
            _openFile.value = null
            _fileSearchQuery.value = ""
            _activeTab.value = AuraTab.CHAT
            return
        }
        val parent = current.substringBeforeLast('/', "")
        if (isUserAccessiblePath(parent)) {
            _currentFolder.value = parent
            refreshWorkspaceFiles()
        } else {
            _openFile.value = null
            _fileSearchQuery.value = ""
            _activeTab.value = AuraTab.CHAT
        }
    }

    fun updateFileSearch(query: String) {
        _fileSearchQuery.value = query
        refreshWorkspaceFiles()
    }

    fun refreshWorkspaceFiles() {
        val rawFolder = _currentFolder.value.trim().trim('/')
        val folder = if (isUserAccessiblePath(rawFolder)) rawFolder else "exports"
        if (folder != _currentFolder.value) {
            _currentFolder.value = folder
        }
        val query = _fileSearchQuery.value
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                workspace.resolveSafe("exports")?.mkdirs()
                workspace.resolveSafe("imports")?.mkdirs()
            }
            val list = withContext(Dispatchers.IO) {
                val rawList = if (query.isBlank()) workspace.listEntries(folder)
                else workspace.search(query, folder)
                rawList.filter { isUserAccessiblePath(it.relativePath) }
            }
            val flatFiles = withContext(Dispatchers.IO) {
                workspace.listAllFiles().filter { isUserAccessiblePath(it.relativePath) }
            }
            _workspaceFiles.value = list
            _allWorkspaceFiles.value = flatFiles
        }
    }

    fun openWorkspaceFile(file: WorkspaceFile) {
        if (!isUserAccessiblePath(file.relativePath)) {
            viewModelScope.launch { _toastEvents.emit("Secret folder files cannot be opened.") }
            return
        }
        if (file.isDirectory) {
            navigateFolder(file.relativePath)
            return
        }
        viewModelScope.launch {
            val resolved = workspace.resolveSafe(file.relativePath)
            if (resolved == null || !resolved.exists()) {
                _toastEvents.emit("File not found.")
                return@launch
            }
            val ext = resolved.extension.lowercase(Locale.US)
            val isImage = ext in setOf("jpg", "jpeg", "png", "webp", "heic", "heif", "avif", "bmp", "gif")
            if (isImage) {
                val bmp = withContext(Dispatchers.IO) {
                    com.example.core.AuraRuntimePool.decodeSampledBitmapFromFile(
                        file = resolved,
                        maxDimensionPx = 1440,
                        useRgb565 = false
                    )
                }
                if (bmp == null) {
                    _toastEvents.emit("Could not decode image preview.")
                    return@launch
                }
                _openFile.value = FileViewerState(
                    relativePath = file.relativePath,
                    content = "${resolved.name} · ${bmp.width}×${bmp.height} · ${LocalWorkspaceManager.formatBytes(resolved.length())}",
                    isEditing = false,
                    isEditable = false,
                    isImage = true,
                    imageBitmap = bmp
                )
                return@launch
            }
            val editable = com.example.core.DocumentTextExtractor.isEditableTextFile(resolved)
            val isPdf = com.example.core.DocumentTextExtractor.isPdf(resolved)
            val textRes = withContext(Dispatchers.IO) {
                workspace.readFileText(file.relativePath)
            }
            val pageCount = if (isPdf) {
                withContext(Dispatchers.IO) { com.example.core.DocumentTextExtractor.getPdfPageCount(resolved) }
            } else 0
            val firstPageBmp = if (isPdf && pageCount > 0) {
                withContext(Dispatchers.IO) { com.example.core.DocumentTextExtractor.renderPdfPageBitmap(resolved, 0) }
            } else null

            textRes.onSuccess {
                _openFile.value = FileViewerState(
                    relativePath = file.relativePath,
                    content = it,
                    isEditing = false,
                    isEditable = editable,
                    isPdf = isPdf,
                    pdfPageCount = pageCount,
                    currentPdfPage = 0,
                    pdfPreviewBitmap = firstPageBmp,
                    showPdfTextFallback = isPdf && firstPageBmp == null
                )
            }.onFailure {
                _toastEvents.emit(it.localizedMessage ?: "Cannot open file.")
            }
        }
    }

    fun deleteWorkspaceFile(relativePath: String) {
        if (!isUserAccessiblePath(relativePath)) {
            viewModelScope.launch { _toastEvents.emit("Secret folder files cannot be modified.") }
            return
        }
        viewModelScope.launch {
            val target = workspace.resolveSafe(relativePath)
            if (target == null || !target.exists()) {
                _toastEvents.emit("File not found.")
                return@launch
            }
            val deleted = withContext(Dispatchers.IO) {
                if (target.isDirectory) target.deleteRecursively() else target.delete()
            }
            if (deleted) {
                if (_openFile.value?.relativePath == relativePath) {
                    _openFile.value = null
                }
                _attachedImagePaths.value = _attachedImagePaths.value.filterNot { it == relativePath }
                if (_attachedFilePath.value == relativePath) {
                    _attachedFilePath.value = null
                }
                refreshWorkspaceFiles()
                _toastEvents.emit("Deleted ${target.name}")
            } else {
                _toastEvents.emit("Could not delete ${target.name}.")
            }
        }
    }

    fun selectPdfPage(pageIndex: Int) {
        val current = _openFile.value ?: return
        if (!current.isPdf || current.pdfPageCount <= 0) return
        val safePage = pageIndex.coerceIn(0, current.pdfPageCount - 1)
        viewModelScope.launch {
            val file = workspace.resolveSafe(current.relativePath) ?: return@launch
            val bmp = withContext(Dispatchers.IO) {
                com.example.core.DocumentTextExtractor.renderPdfPageBitmap(file, safePage)
            }
            _openFile.value = _openFile.value?.copy(
                currentPdfPage = safePage,
                pdfPreviewBitmap = bmp ?: current.pdfPreviewBitmap,
                showPdfTextFallback = false
            )
        }
    }

    fun togglePdfTextMode() {
        val current = _openFile.value ?: return
        val nextFallback = !current.showPdfTextFallback
        _openFile.value = current.copy(showPdfTextFallback = nextFallback)
        if (!nextFallback || !current.isPdf) return

        val needsCleanExtraction = current.content.isBlank() ||
            current.content.startsWith("PDF Document:") ||
            current.content.contains("No plain text preview extracted.") ||
            !com.example.core.DocumentTextExtractor.isReadableCleanText(current.content)
        if (!needsCleanExtraction) return

        val targetPath = current.relativePath
        _openFile.value = current.copy(
            showPdfTextFallback = true,
            content = "Extracting clean readable text from PDF (supports English/Hindi & scanned pages)…"
        )
        viewModelScope.launch {
            val file = workspace.resolveSafe(targetPath) ?: return@launch
            val cached = withContext(Dispatchers.IO) { workspace.getIndexedOrExtractedText(file) }
            val resultText = if (cached.length >= 40 && com.example.core.DocumentTextExtractor.isReadableCleanText(cached)) {
                cached
            } else {
                com.example.core.DocumentTextExtractor.extractPdfTextWithAi(file)
                    .onSuccess { clean ->
                        withContext(Dispatchers.IO) { workspace.saveIndexText(file, clean) }
                    }
                    .getOrElse { err ->
                        "Could not extract clean text automatically (${err.localizedMessage ?: "error"}).\nTap \"Ask in Chat\" to read this PDF directly."
                    }
            }
            if (_openFile.value?.relativePath == targetPath) {
                _openFile.value = _openFile.value?.copy(content = resultText)
            }
        }
    }

    private fun rememberMentionedSkills(text: String): List<String> {
        val tokens = Regex("""@([a-zA-Z0-9_\-]+)""")
            .findAll(text)
            .map { it.groupValues[1].lowercase(Locale.ROOT) }
            .distinct()
            .toList()
        if (tokens.isEmpty()) return emptyList()
        val loaded = _skills.value
        return tokens.mapNotNull { tok ->
            val match = loaded.firstOrNull {
                it.id.lowercase(Locale.ROOT) == tok ||
                    it.name.lowercase(Locale.ROOT).replace(' ', '-') == tok
            } ?: return@mapNotNull null
            "### Skill @${match.id} (${match.name})\n${match.skillMd.take(2400)}"
        }.take(3)
    }

    fun importDocumentsAndAttach(uris: List<Uri>) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            val app = getApplication<Application>()
            var firstAttached: String? = null
            var importedCount = 0
            var firstError: String? = null
            withContext(Dispatchers.IO) {
                uris.forEach { uri ->
                    workspace.importDocument(app, uri, "imports")
                        .onSuccess { wf ->
                            importedCount++
                            if (firstAttached == null) firstAttached = wf.relativePath
                        }
                        .onFailure { err ->
                            if (firstError == null) firstError = err.localizedMessage
                        }
                }
            }
            refreshWorkspaceFiles()
            if (firstAttached != null) {
                _attachedFilePath.value = firstAttached
                _toastEvents.emit(
                    if (importedCount == 1) "Attached ${firstAttached!!.substringAfterLast('/')}"
                    else "Imported $importedCount files & attached ${firstAttached!!.substringAfterLast('/')}"
                )
            } else {
                _toastEvents.emit(firstError ?: "Could not import selected file(s).")
            }
        }
    }

    fun saveAndAttachArtifact(rawName: String, content: String) {
        val cleanContent = content.trim()
        if (cleanContent.isBlank()) return
        viewModelScope.launch {
            val safeName = rawName.trim()
                .substringAfterLast('/')
                .replace(Regex("""[^a-zA-Z0-9._\-]"""), "_")
                .trim('_')
                .ifBlank { "artifact_${System.currentTimeMillis() % 10000}.txt" }
            val finalName = if ('.' in safeName) safeName else "$safeName.txt"
            val relPath = "imports/$finalName"
            val saved = withContext(Dispatchers.IO) {
                workspace.executeFileOp(
                    AgentAction.FileOp(
                        operation = FileOperation.WRITE,
                        path = relPath,
                        content = cleanContent
                    )
                )
            }
            if (saved.status == ExecutionStatus.DONE) {
                refreshWorkspaceFiles()
                _attachedFilePath.value = relPath
                _toastEvents.emit("Artifact attached: $finalName")
            } else {
                _toastEvents.emit("Could not save artifact: ${saved.output}")
            }
        }
    }

    fun importDocumentsFromPhone(uris: List<Uri>) {
        if (uris.isEmpty()) return
        val current = _currentFolder.value.trim().trim('/')
        val targetFolder = if (current == "imports" || current.startsWith("imports/")) current else "imports"
        viewModelScope.launch {
            var importedCount = 0
            var lastName = ""
            var firstError: String? = null
            val app = getApplication<Application>()
            withContext(Dispatchers.IO) {
                uris.forEach { uri ->
                    workspace.importDocument(app, uri, targetFolder)
                        .onSuccess { wf ->
                            importedCount++
                            lastName = wf.name
                        }
                        .onFailure { err ->
                            if (firstError == null) firstError = err.localizedMessage
                        }
                }
            }
            refreshWorkspaceFiles()
            when {
                importedCount == 1 && firstError == null ->
                    _toastEvents.emit("Imported $lastName into $targetFolder/ (searchable by Aura)")
                importedCount > 1 && firstError == null ->
                    _toastEvents.emit("Imported $importedCount files into $targetFolder/")
                importedCount > 0 && firstError != null ->
                    _toastEvents.emit("Imported $importedCount file(s). Skipped one: $firstError")
                else ->
                    _toastEvents.emit(firstError ?: "Could not import selected file(s).")
            }
        }
    }

    fun askAuraAboutFile(relativePath: String) {
        _openFile.value = null
        _attachedFilePath.value = relativePath
        val name = relativePath.substringAfterLast('/')
        _composerInput.value = "Summarize the key points from $name and list any important dates, numbers, or action items."
        _activeTab.value = AuraTab.CHAT
    }

    fun openWorkspaceFileExternally(relativePath: String) {
        val file = workspace.resolveSafe(relativePath)
        if (file == null || !file.exists()) {
            viewModelScope.launch { _toastEvents.emit("File not found.") }
            return
        }
        com.example.core.DocumentTextExtractor.openFileExternally(getApplication(), file)
            .onFailure {
                viewModelScope.launch {
                    _toastEvents.emit("No compatible app found to open ${file.name}.")
                }
            }
    }

    fun closeOpenFile() {
        _openFile.value = null
    }

    fun setOpenFileEditing(editing: Boolean) {
        _openFile.value = _openFile.value?.copy(isEditing = editing)
    }

    fun updateOpenFileContent(content: String) {
        _openFile.value = _openFile.value?.copy(content = content)
    }

    fun saveOpenFile() {
        val state = _openFile.value ?: return
        viewModelScope.launch {
            val action = AgentAction.FileOp(
                operation = FileOperation.WRITE,
                path = state.relativePath,
                content = state.content
            )
            val currentSettings = repository.getSettingsOnce()
            val verdict = GuardEngine.evaluate(action, currentSettings.copy(autoApproveMedium = true))
            val step = StepUiModel(0, 1, action, action.toPrettyJson(), verdict)
            val approved = GuardEngine.issueApprovedAction(step) ?: return@launch
            val result = executor.execute(approved)
            if (result.status == ExecutionStatus.DONE) {
                val (_, persisted) = repository.createRun(
                    prompt = "Edit ${state.relativePath}",
                    thought = "Manual edit inside Aura Workspace.",
                    engineUsed = "Workspace Editor",
                    steps = listOf(
                        step.copy(
                            executionStatus = result.status,
                            output = result.output,
                            diffText = result.diffText,
                            undoMetadata = result.undoMetadata,
                            isReversible = result.undoMetadata != null
                        )
                    )
                )
                persisted.firstOrNull()?.let { repository.updateStep(it) }
                _openFile.value = state.copy(isEditing = false)
                refreshWorkspaceFiles()
                _toastEvents.emit("Saved ${state.relativePath} (Undo snapshot created).")
            } else {
                _toastEvents.emit(result.output)
            }
        }
    }

    fun createWorkspaceItem(name: String, isFolder: Boolean, initialContent: String = "") {
        val trimmed = name.trim()
        if (trimmed.isBlank()) return
        val current = _currentFolder.value.trim().trim('/')
        val base = if (isUserAccessiblePath(current)) current else "imports"
        val fullPath = "$base/$trimmed"
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                workspace.executeFileOp(
                    AgentAction.FileOp(
                        operation = if (isFolder) FileOperation.MKDIR else FileOperation.WRITE,
                        path = fullPath,
                        content = if (isFolder) null else initialContent
                    )
                )
            }
            refreshWorkspaceFiles()
            _toastEvents.emit(result.output)
        }
    }

    // --- Settings Operations ---
    fun saveSettings(updated: AgentSettings) {
        viewModelScope.launch {
            repository.saveSettings(updated)
            _toastEvents.emit("Settings saved.")
        }
    }

    private fun computeRunStatus(steps: List<StepUiModel>): String = when {
        steps.all {
            it.executionStatus == ExecutionStatus.DONE ||
                it.executionStatus == ExecutionStatus.SKIPPED ||
                it.executionStatus == ExecutionStatus.BLOCKED
        } -> "COMPLETED"
        steps.any { it.executionStatus == ExecutionStatus.PENDING } -> "AWAITING_APPROVAL"
        steps.any { it.executionStatus == ExecutionStatus.ERROR } -> "PARTIAL_ERROR"
        else -> "PLANNED"
    }
}
