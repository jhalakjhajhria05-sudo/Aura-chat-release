package com.example.ui.screens

import android.Manifest
import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.BitmapFactory
import android.net.Uri
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.ui.draw.rotate
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AddComment
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.AttachFile
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Hub
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Notes
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AddComment
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.AttachFile
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.outlined.Menu
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Notes
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Psychology
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.Slideshow
import androidx.compose.material.icons.outlined.Stop
import androidx.compose.material.icons.outlined.Terminal
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material.icons.outlined.TouchApp
import androidx.compose.material.icons.outlined.UploadFile
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material.icons.outlined.VolumeUp
import androidx.compose.material.icons.outlined.WifiOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.core.AgentSettings
import com.example.core.ApprovalStatus
import com.example.core.AuraSkill
import com.example.core.AuraUiAutomationState
import com.example.core.EngineMode
import com.example.core.ExecutionStatus
import com.example.core.LaunchableApp
import com.example.core.LimitlessTechnique
import com.example.core.ReasoningEffort
import com.example.core.ScreenVisionUiState
import com.example.core.StepUiModel
import com.example.core.WebSource
import com.example.core.WorkspaceFile
import com.example.data.ChatMessageUiModel
import com.example.data.TaskRunWithSteps
import com.example.ui.components.ActionStepCard
import com.example.ui.components.AuraIconBadge
import com.example.ui.components.AuraIcons
import com.example.ui.components.AuraLogoMark
import com.example.ui.components.ClassicCoTAccordion
import com.example.ui.components.CoTConstellationLoader
import com.example.ui.components.CoTMiniNodeDots
import com.example.ui.components.CoTNodeKind
import com.example.ui.components.CoTTimeline
import com.example.ui.components.FormattedLlmText
import com.example.ui.components.LimitlessActivePill
import com.example.ui.components.LimitlessTechniqueBadge
import com.example.ui.components.PlainTextInlineCard
import com.example.ui.components.formatClassicCoTHeader
import com.example.ui.components.limitlessPaletteFor
import com.example.ui.components.SkyAuraOrb
import com.example.ui.components.SkyBackdrop
import com.example.ui.components.SkyGlassCard
import com.example.ui.components.StickmanAuraMiniLoader
import com.example.ui.components.parseCoTTimeline
import com.example.ui.theme.AuraThemeTokens
import com.example.ui.theme.MonoFontFamily
import java.io.File
import java.util.Calendar
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun ChatScreen(
    activeTopicTitle: String,
    messages: List<ChatMessageUiModel>,
    composerText: String,
    attachedFilePath: String?,
    allWorkspaceFiles: List<WorkspaceFile>,
    forceOffline: Boolean,
    webSearchEnabled: Boolean,
    isThinking: Boolean,
    thinkingStatus: String,
    streamingReply: String,
    speakingMessageId: Long?,
    executingRunId: Long?,
    settings: AgentSettings,
    visionState: ScreenVisionUiState,
    uiControlState: AuraUiAutomationState,
    installedApps: List<LaunchableApp>,
    onOpenSettings: () -> Unit,
    onOpenDrawer: () -> Unit,
    onShowAbout: () -> Unit,
    onSelectEngineMode: (EngineMode) -> Unit,
    onToggleReasoningEffort: () -> Unit,
    onToggleWebSearch: () -> Unit,
    zeroKnowledgeEnabled: Boolean,
    onToggleZeroKnowledge: () -> Unit,
    onOpenShield: () -> Unit,
    plainTextMode: Boolean,
    onTogglePlainTextMode: () -> Unit,
    onOpenPlainText: (title: String, content: String) -> Unit,
    onOpenAstraSolver: (String) -> Unit,
    onOpenTerminal: () -> Unit = {},
    onOpenConnectors: () -> Unit = {},
    onOpenFiles: () -> Unit = {},
    onRenameChat: (String) -> Unit = {},
    onOpenImportFiles: () -> Unit = {},
    onOpenExportFiles: () -> Unit = {},
    onOpenSkills: () -> Unit = {},
    onOpenSarvamTools: () -> Unit = {},
    onOpenLab: () -> Unit = {},
    onOpenLabSection: (com.example.ui.screens.LabSection) -> Unit = { _ -> onOpenLab() },
    onOpenWhatsSpecial: () -> Unit = {},
    autoSarvamToolsEnabled: Boolean = true,
    onToggleAutoSarvamTools: () -> Unit = {},
    activeLimitlessTechnique: LimitlessTechnique? = null,
    limitlessAnimationsEnabled: Boolean = true,
    uiControlSheetRequestKey: Int = 0,
    onCastLimitless: (LimitlessTechnique) -> Unit = {},
    onClearLimitless: () -> Unit = {},
    onComposerChange: (String) -> Unit,
    onVoiceDictation: (String) -> Unit,
    onAttachFile: (String?) -> Unit,
    skills: List<AuraSkill> = emptyList(),
    onImportFiles: (List<Uri>) -> Unit = {},
    onAddArtifact: (fileName: String, content: String) -> Unit = { _, _ -> },
    attachedImagePaths: List<String> = emptyList(),
    onAttachDeckImages: (List<Uri>) -> Unit = {},
    onRemoveAttachedImage: (String) -> Unit = {},
    onOpenExportFile: (String) -> Unit = {},
    onShareExportFile: (String) -> Unit = {},
    onQuickExportMessage: (String, String) -> Unit = { _, _ -> },
    onToggleOffline: () -> Unit,
    onSend: (String?, Boolean?) -> Unit,
    onStopGeneration: () -> Unit,
    onNewChat: () -> Unit,
    onSpeakOrStop: (ChatMessageUiModel) -> Unit,
    onCopyMessage: (String) -> Unit,
    onShareMessage: (String) -> Unit,
    onRegenerateMessage: (ChatMessageUiModel) -> Unit,
    onShowVoiceUnavailable: (String) -> Unit,
    onApproveStep: (StepUiModel) -> Unit,
    onSkipStep: (StepUiModel) -> Unit,
    onApproveAll: (TaskRunWithSteps) -> Unit,
    onRunApproved: (TaskRunWithSteps) -> Unit,
    onViewDiff: (String, String) -> Unit,
    onUndoStep: (StepUiModel) -> Unit,
    onStartScreenVision: () -> Unit,
    onStopScreenVision: () -> Unit,
    onLaunchAndInspectScreen: (String?, String) -> Unit,
    onPickScreenshotForVision: (Uri, String) -> Unit,
    onOpenAccessibilitySettings: () -> Unit,
    onStartUiControlTask: (String?, String) -> Unit,
    onStopUiControl: () -> Unit,
    onDisableUiControl: () -> Unit,
    modifier: Modifier = Modifier
) {
    val sem = AuraThemeTokens.semantic
    val context = LocalContext.current
    val listState = rememberLazyListState()
    var showEngineSheet by remember { mutableStateOf(false) }
    var showFilePickerSheet by remember { mutableStateOf(false) }
    var showVisionSheet by remember { mutableStateOf(false) }
    var showMoreMenu by remember { mutableStateOf(false) }
    var showRenameDialog by remember { mutableStateOf(false) }
    var renameDraft by remember { mutableStateOf("") }
    var composerUiControlMode by remember { mutableStateOf(false) }
    var controlTabSelected by remember { mutableStateOf(true) }
    LaunchedEffect(uiControlSheetRequestKey) {
        if (uiControlSheetRequestKey > 0) {
            controlTabSelected = true
            composerUiControlMode = true
            showVisionSheet = true
        }
    }
    var controlGoal by remember {
        mutableStateOf("")
    }
    var visionQuestion by remember {
        mutableStateOf("What is on this screen? Summarize key details and suggest next steps.")
    }
    var appSearchQuery by remember { mutableStateOf("") }

    val screenshotPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            showVisionSheet = false
            onPickScreenshotForVision(uri, visionQuestion)
        }
    }

    var showAddArtifactDialog by remember { mutableStateOf(false) }
    var artifactNameDraft by remember { mutableStateOf("") }
    var artifactContentDraft by remember { mutableStateOf("") }
    var pendingCameraUri by remember { mutableStateOf<Uri?>(null) }

    val deckPhotoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(10)
    ) { uris ->
        if (uris.isNotEmpty()) {
            onAttachDeckImages(uris)
        }
    }

    val addFileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        if (uris.isNotEmpty()) {
            onImportFiles(uris)
        }
    }

    val cameraCaptureLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        val uri = pendingCameraUri
        pendingCameraUri = null
        if (success && uri != null) {
            onAttachDeckImages(listOf(uri))
        }
    }

    fun launchCameraCapture() {
        runCatching {
            val dir = File(context.cacheDir, "camera_captures").apply { mkdirs() }
            val photoFile = File(dir, "aura_cam_${System.currentTimeMillis()}.jpg")
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                photoFile
            )
            pendingCameraUri = uri
            cameraCaptureLauncher.launch(uri)
        }.onFailure {
            pendingCameraUri = null
            onShowVoiceUnavailable("Camera could not be opened on this device.")
        }
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            launchCameraCapture()
        } else {
            onShowVoiceUnavailable("Camera permission is needed to take a photo.")
        }
    }

    val voiceLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val matches = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
            val spoken = matches?.firstOrNull()?.trim().orEmpty()
            if (spoken.isNotEmpty()) {
                onVoiceDictation(spoken)
            }
        }
    }

    val greetingText = remember {
        when (Calendar.getInstance().get(Calendar.HOUR_OF_DAY)) {
            in 0..11 -> "Good morning"
            in 12..16 -> "Good afternoon"
            else -> "Good evening"
        }
    }

    val welcomeScenes = com.example.ui.components.rememberWelcomeScenes()
    val isWelcomeVisible = messages.isEmpty() && !isThinking
    var activeSceneIndex by androidx.compose.runtime.remember(isWelcomeVisible) {
        androidx.compose.runtime.mutableIntStateOf(
            if (welcomeScenes.isNotEmpty()) kotlin.random.Random.nextInt(welcomeScenes.size) else 0
        )
    }
    LaunchedEffect(isWelcomeVisible, welcomeScenes.size) {
        if (isWelcomeVisible && welcomeScenes.size > 1) {
            while (true) {
                kotlinx.coroutines.delay(6_000L)
                activeSceneIndex = (activeSceneIndex + 1) % welcomeScenes.size
            }
        }
    }
    val currentWelcomeScene = welcomeScenes.getOrNull(activeSceneIndex.coerceIn(0, (welcomeScenes.size - 1).coerceAtLeast(0)))

    LaunchedEffect(messages.size, isThinking, streamingReply.length) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.size - 1)
        }
    }

    val engineChipLabel = remember(forceOffline, settings.engineMode) {
        when {
            forceOffline -> "Shortcuts"
            settings.engineMode == EngineMode.FIREBASE -> "Firebase"
            else -> "Shortcuts"
        }
    }

    SkyBackdrop(
        modifier = modifier.fillMaxSize(),
        accentOverride = if (isWelcomeVisible) currentWelcomeScene?.accent else null
    ) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.TopCenter
        ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 740.dp)
        ) {
            // Calm Editorial Top Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    IconButton(
                        onClick = onOpenDrawer,
                        modifier = Modifier.testTag("open_drawer_button")
                    ) {
                        Icon(
                            imageVector = AuraIcons.Menu,
                            contentDescription = "Open menu & saved topics",
                            tint = MaterialTheme.colorScheme.onBackground,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        AuraLogoMark(size = 26.dp, cornerRadius = 8.dp)
                        Text(
                            text = "Aura",
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontWeight = FontWeight.SemiBold,
                                letterSpacing = (-0.5).sp
                            ),
                            color = MaterialTheme.colorScheme.onBackground
                        )
                    }
                }

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.weight(1f)
                ) {
                    Surface(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .clickable { showEngineSheet = true }
                            .heightIn(min = 48.dp)
                            .testTag("model_switcher_pill"),
                        shape = RoundedCornerShape(50),
                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
                        border = BorderStroke(1.dp, sem.hairline)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(6.dp)
                                    .clip(CircleShape)
                                    .background(if (forceOffline) sem.ochreInk else sem.accentCyan)
                            )
                            Text(
                                text = engineChipLabel,
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Icon(
                                imageVector = AuraIcons.ChevronDown,
                                contentDescription = "Switch AI engine",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                    if (messages.isNotEmpty() && activeTopicTitle.isNotBlank()) {
                        Text(
                            text = activeTopicTitle,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(top = 2.dp)
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onNewChat,
                        modifier = Modifier.testTag("new_chat_button")
                    ) {
                        Icon(
                            imageVector = AuraIcons.NewChat,
                            contentDescription = "New chat",
                            tint = MaterialTheme.colorScheme.onBackground,
                            modifier = Modifier.size(21.dp)
                        )
                    }
                    Box {
                        IconButton(
                            onClick = { showMoreMenu = true },
                            modifier = Modifier.testTag("chat_more_options_button")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.MoreVert,
                                contentDescription = "View files & chat options",
                                tint = MaterialTheme.colorScheme.onBackground,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        DropdownMenu(
                            expanded = showMoreMenu,
                            onDismissRequest = { showMoreMenu = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text("Rename Chat") },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Outlined.Edit,
                                        contentDescription = null,
                                        modifier = Modifier.size(19.dp)
                                    )
                                },
                                onClick = {
                                    showMoreMenu = false
                                    renameDraft = activeTopicTitle.ifBlank { "New chat" }
                                    showRenameDialog = true
                                },
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("menu_rename_chat")
                            )
                            DropdownMenuItem(
                                text = { Text("View Import Files") },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Outlined.UploadFile,
                                        contentDescription = null,
                                        modifier = Modifier.size(19.dp)
                                    )
                                },
                                onClick = {
                                    showMoreMenu = false
                                    onOpenImportFiles()
                                },
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("menu_view_import_files")
                            )
                            DropdownMenuItem(
                                text = { Text("View Export Files") },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Outlined.FolderOpen,
                                        contentDescription = null,
                                        modifier = Modifier.size(19.dp)
                                    )
                                },
                                onClick = {
                                    showMoreMenu = false
                                    onOpenExportFiles()
                                },
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("menu_view_export_files")
                            )
                        }
                    }
                }
            }

            if (showRenameDialog) {
                AlertDialog(
                    onDismissRequest = { showRenameDialog = false },
                    title = { Text("Rename Chat") },
                    text = {
                        OutlinedTextField(
                            value = renameDraft,
                            onValueChange = { renameDraft = it },
                            label = { Text("Chat title") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("rename_chat_input")
                        )
                    },
                    confirmButton = {
                        Button(
                            onClick = {
                                onRenameChat(renameDraft)
                                showRenameDialog = false
                            },
                            enabled = renameDraft.trim().isNotEmpty(),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("confirm_rename_chat_button")
                        ) {
                            Text("Save")
                        }
                    },
                    dismissButton = {
                        TextButton(
                            onClick = { showRenameDialog = false },
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Text("Cancel")
                        }
                    }
                )
            }

            // Conversation stream or Aura editorial empty state
            if (messages.isEmpty() && !isThinking) {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 18.dp),
                    verticalArrangement = Arrangement.spacedBy(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    item(key = "hero_header", contentType = "hero") {
                        Spacer(Modifier.height(10.dp))
                        com.example.ui.components.DynamicWelcomeHeroHeader(
                            scenes = welcomeScenes,
                            sceneIndex = activeSceneIndex,
                            greetingText = greetingText,
                            zeroKnowledgeEnabled = zeroKnowledgeEnabled,
                            onNextScene = {
                                if (welcomeScenes.isNotEmpty()) {
                                    activeSceneIndex = (activeSceneIndex + 1) % welcomeScenes.size
                                }
                            },
                            onShowAbout = onShowAbout,
                            onOpenShield = onOpenShield,
                            onOpenWhatsSpecial = onOpenWhatsSpecial
                        )
                    }

                    // Instant Discoverability Carousel: shows new users what makes Aura unique in 2 seconds
                    item {
                        com.example.ui.components.AuraSignatureCarousel(
                            onOpenLabSection = onOpenLabSection,
                            onTryPptx = {
                                onComposerChange("Create a 10-slide presentation on The Future of AI Agents with real photos, KPIs, a chart, and comparison table")
                            },
                            onTryUiControl = {
                                composerUiControlMode = true
                            },
                            modifier = Modifier.widthIn(max = 560.dp)
                        )
                    }

                    // Dynamic 2x2 Starter Cards matched to the active rotating welcome scene
                    if (currentWelcomeScene != null) {
                        item {
                            com.example.ui.components.DynamicWelcomeStarterGrid(
                                scene = currentWelcomeScene,
                                webSearchEnabled = webSearchEnabled,
                                onToggleWebSearch = onToggleWebSearch,
                                onOpenVision = {
                                    controlTabSelected = true
                                    showVisionSheet = true
                                },
                                onOpenShield = onOpenShield,
                                onOpenLabSection = onOpenLabSection,
                                onSendPrompt = { prompt -> onSend(prompt, null) }
                            )
                        }
                    }
                }
            } else {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(horizontal = 18.dp, vertical = 18.dp),
                    verticalArrangement = Arrangement.spacedBy(22.dp)
                ) {
                    itemsIndexed(
                        items = messages,
                        key = { _, m -> m.id },
                        contentType = { _, m -> m.role }
                    ) { idx, msg ->
                        val isLatest = idx == messages.lastIndex && !isThinking
                        val prevImagePath = if (idx > 0) messages[idx - 1].imagePath else null
                        if (msg.role == "user") {
                            UserMessageBubble(text = msg.content, imagePath = msg.imagePath)
                        } else {
                            AssistantMessageBlock(
                                message = msg,
                                showImageThumbnail = msg.imagePath != null && msg.imagePath != prevImagePath,
                                showFollowUps = isLatest,
                                isSpeaking = speakingMessageId == msg.id,
                                isExecuting = msg.linkedRun != null && executingRunId == msg.linkedRun.run.id,
                                onOpenSource = { url ->
                                    runCatching {
                                        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
                                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                        context.startActivity(intent)
                                    }
                                },
                                onFollowUpClick = { prompt -> onSend(prompt, null) },
                                onRetryOffline = {
                                    val prevUser = messages.lastOrNull { it.role == "user" && it.id < msg.id }
                                    if (prevUser != null) onSend(prevUser.content, true)
                                },
                                onSpeakOrStop = { onSpeakOrStop(msg) },
                                onCopy = { onCopyMessage(msg.content) },
                                onShare = { onShareMessage(msg.content) },
                                onRegenerate = { onRegenerateMessage(msg) },
                                onApproveStep = onApproveStep,
                                onSkipStep = onSkipStep,
                                onApproveAll = onApproveAll,
                                onRunApproved = onRunApproved,
                                onViewDiff = onViewDiff,
                                onUndoStep = onUndoStep,
                                onOpenExportFile = onOpenExportFile,
                                onShareExportFile = onShareExportFile,
                                onQuickExport = { format -> onQuickExportMessage(msg.content, format) },
                                plainTextMode = plainTextMode,
                                onOpenPlainText = onOpenPlainText,
                                onOpenTerminal = onOpenTerminal,
                                onOpenSkills = onOpenSkills,
                                onOpenSarvamTools = onOpenSarvamTools,
                                onOpenLab = onOpenLab
                            )
                        }
                    }

                    if (isThinking) {
                        item {
                            StreamingAssistantBlock(
                                statusText = thinkingStatus,
                                streamingReply = streamingReply,
                                forceOffline = forceOffline,
                                reasoningEffort = settings.reasoningEffort
                            )
                        }
                    }
                }
            }

            // Active / Connected UI Control Banner with 1-tap Stop
            AnimatedVisibility(visible = uiControlState.isControlling || uiControlState.isServiceConnected) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 2.dp),
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 12.dp, end = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.TouchApp,
                            contentDescription = "UI Control active",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = when {
                                uiControlState.isControlling && uiControlState.currentStep > 0 && uiControlState.maxSteps > 0 ->
                                    "UI Control ${uiControlState.currentStep}/${uiControlState.maxSteps} · ${uiControlState.lastActionSummary}"
                                uiControlState.isControlling && uiControlState.currentStep > 0 ->
                                    "UI Control · Step ${uiControlState.currentStep} · ${uiControlState.lastActionSummary}"
                                uiControlState.isControlling ->
                                    uiControlState.lastActionSummary.ifBlank { "UI Control running…" }
                                else ->
                                    "UI Control ON · Ready to control apps"
                            },
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(
                            onClick = if (uiControlState.isControlling) onStopUiControl else onDisableUiControl,
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("stop_ui_control_banner_button")
                        ) {
                            Text(
                                text = "Stop",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = sem.terracottaInk
                            )
                        }
                    }
                }
            }

            // Active Live Screen Vision Banner with 1-tap Stop
            AnimatedVisibility(visible = visionState.isActive || visionState.isCapturing) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 2.dp),
                    shape = RoundedCornerShape(14.dp),
                    color = sem.sageWash,
                    border = BorderStroke(1.dp, sem.sageBorder)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 12.dp, end = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Visibility,
                            contentDescription = "Screen Vision active",
                            tint = sem.sageInk,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = if (visionState.isCapturing) {
                                visionState.statusText.ifBlank { "Capturing screen…" }
                            } else {
                                "Live Screen Vision ON · Tap Control to inspect any app"
                            },
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                            color = sem.sageInk,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(
                            onClick = onStopScreenVision,
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("stop_vision_banner_button")
                        ) {
                            Text(
                                text = "Stop",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = sem.terracottaInk
                            )
                        }
                    }
                }
            }

            // Active Limitless Technique Pill
            AnimatedVisibility(visible = activeLimitlessTechnique != null) {
                activeLimitlessTechnique?.let { tech ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 2.dp),
                        horizontalArrangement = Arrangement.Start
                    ) {
                        LimitlessActivePill(
                            technique = tech,
                            animationsEnabled = limitlessAnimationsEnabled,
                            onDismiss = onClearLimitless
                        )
                    }
                }
            }

            // @ Skills & # Import/Export Files Floating Mention Popup above Composer
            val atMatch = remember(composerText) {
                Regex("""(?:^|\s)@([a-zA-Z0-9_\-]*)$""").find(composerText)
            }
            val hashMatch = remember(composerText) {
                if (atMatch != null) null else Regex("""(?:^|\s)#([a-zA-Z0-9_.\-/]*)$""").find(composerText)
            }
            val filteredSkills = remember(atMatch, skills) {
                if (atMatch == null) emptyList() else {
                    val q = atMatch.groupValues[1].lowercase(Locale.ROOT)
                    if (q.isEmpty()) skills else skills.filter {
                        it.id.lowercase(Locale.ROOT).contains(q) ||
                            it.name.lowercase(Locale.ROOT).contains(q) ||
                            it.description.lowercase(Locale.ROOT).contains(q)
                    }
                }
            }
            val filteredMentionFiles = remember(hashMatch, allWorkspaceFiles) {
                if (hashMatch == null) emptyList() else {
                    val q = hashMatch.groupValues[1].lowercase(Locale.ROOT)
                    val scoped = allWorkspaceFiles.filter { f ->
                        val r = f.relativePath.lowercase(Locale.ROOT)
                        r.startsWith("imports/") || r.startsWith("exports/")
                    }
                    if (q.isEmpty()) scoped else scoped.filter {
                        it.name.lowercase(Locale.ROOT).contains(q) ||
                            it.relativePath.lowercase(Locale.ROOT).contains(q)
                    }
                }
            }

            AnimatedVisibility(
                visible = atMatch != null || hashMatch != null,
                enter = fadeIn(tween(150)) + expandVertically(spring(dampingRatio = 0.85f)),
                exit = fadeOut(tween(120)) + shrinkVertically()
            ) {
                val isSkillMode = atMatch != null
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp)
                        .padding(bottom = 2.dp)
                        .testTag(if (isSkillMode) "mention_skills_popup" else "mention_files_popup"),
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    border = BorderStroke(1.dp, sem.hairline),
                    tonalElevation = 4.dp
                ) {
                    Column(modifier = Modifier.padding(vertical = 8.dp)) {
                        Text(
                            text = if (isSkillMode) "Skills (@)" else "Import & Export Files (#)",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 4.dp)
                        )
                        if (isSkillMode) {
                            if (filteredSkills.isEmpty()) {
                                Text(
                                    text = "No matching skills found.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                                )
                            } else {
                                LazyColumn(
                                    modifier = Modifier.heightIn(max = 220.dp),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    itemsIndexed(filteredSkills, key = { _, s -> s.id }) { _, skill ->
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .heightIn(min = 48.dp)
                                                .clickable {
                                                    val tokenStart = atMatch.range.first
                                                    val prefix = composerText.substring(0, tokenStart)
                                                    val sep = if (prefix.isEmpty() || prefix.last().isWhitespace()) "" else " "
                                                    onComposerChange("$prefix$sep@${skill.id} ")
                                                }
                                                .padding(horizontal = 14.dp, vertical = 8.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            Icon(
                                                imageVector = AuraIcons.Skills,
                                                contentDescription = null,
                                                tint = sem.accentCyan,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = "${skill.name}  @${skill.id}",
                                                    style = MaterialTheme.typography.labelLarge,
                                                    color = MaterialTheme.colorScheme.onSurface,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Text(
                                                    text = skill.description,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        } else {
                            if (filteredMentionFiles.isEmpty()) {
                                Text(
                                    text = "No import or export files yet. Tap + → Add to import.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                                )
                            } else {
                                LazyColumn(
                                    modifier = Modifier.heightIn(max = 220.dp),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    itemsIndexed(filteredMentionFiles, key = { _, f -> f.relativePath }) { _, file ->
                                        val isExport = file.relativePath.lowercase(Locale.ROOT).startsWith("exports/")
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .heightIn(min = 48.dp)
                                                .clickable {
                                                    val tokenStart = hashMatch!!.range.first
                                                    val prefix = composerText.substring(0, tokenStart)
                                                    val sep = if (prefix.isEmpty() || prefix.last().isWhitespace()) "" else " "
                                                    onComposerChange("$prefix$sep#${file.name} ")
                                                    onAttachFile(file.relativePath)
                                                }
                                                .padding(horizontal = 14.dp, vertical = 8.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Outlined.Description,
                                                contentDescription = null,
                                                tint = if (isExport) sem.sageInk else MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = file.name,
                                                    style = MaterialTheme.typography.labelLarge,
                                                    color = MaterialTheme.colorScheme.onSurface,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Text(
                                                    text = file.relativePath,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                            Surface(
                                                shape = RoundedCornerShape(6.dp),
                                                color = if (isExport) sem.sageWash else MaterialTheme.colorScheme.primaryContainer
                                            ) {
                                                Text(
                                                    text = if (isExport) "EXPORT" else "IMPORT",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = if (isExport) sem.sageInk else MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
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

            // Sculpted Floating Pill Composer
            SkyGlassCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                cornerRadius = 28.dp,
                borderColor = sem.hairline
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (attachedFilePath != null) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.primaryContainer,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f))
                            ) {
                                Row(
                                    modifier = Modifier.padding(start = 10.dp, end = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Description,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Text(
                                        text = attachedFilePath,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.widthIn(max = 220.dp)
                                    )
                                    IconButton(onClick = { onAttachFile(null) }) {
                                        Icon(
                                            imageVector = Icons.Outlined.Close,
                                            contentDescription = "Remove attached file",
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (attachedImagePaths.isNotEmpty()) {
                        androidx.compose.foundation.lazy.LazyRow(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 4.dp, vertical = 2.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            itemsIndexed(attachedImagePaths, key = { _, p -> p }) { idx, imgPath ->
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = MaterialTheme.colorScheme.secondaryContainer,
                                    border = BorderStroke(1.dp, sem.accentCyan.copy(alpha = 0.45f))
                                ) {
                                    Row(
                                        modifier = Modifier.padding(start = 10.dp, end = 2.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.Image,
                                            contentDescription = null,
                                            tint = sem.accentCyan,
                                            modifier = Modifier.size(15.dp)
                                        )
                                        Text(
                                            text = "Photo ${idx + 1}",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                                            maxLines = 1
                                        )
                                        IconButton(onClick = { onRemoveAttachedImage(imgPath) }) {
                                            Icon(
                                                imageVector = Icons.Outlined.Close,
                                                contentDescription = "Remove attached photo",
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Classic inline mode tabs inside the composer box: Chat | UI Control
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Surface(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .clickable { composerUiControlMode = false }
                                .heightIn(min = 48.dp)
                                .testTag("composer_tab_chat"),
                            shape = RoundedCornerShape(50),
                            color = if (!composerUiControlMode) MaterialTheme.colorScheme.onSurface else Color.Transparent
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.padding(horizontal = 14.dp)
                            ) {
                                Text(
                                    text = "Chat",
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontWeight = if (!composerUiControlMode) FontWeight.SemiBold else FontWeight.Medium
                                    ),
                                    color = if (!composerUiControlMode) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        Surface(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .clickable { composerUiControlMode = true }
                                .heightIn(min = 48.dp)
                                .testTag("composer_tab_ui_control"),
                            shape = RoundedCornerShape(50),
                            color = if (composerUiControlMode) MaterialTheme.colorScheme.onSurface else Color.Transparent,
                            border = if (!composerUiControlMode) BorderStroke(1.dp, sem.hairline) else null
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 13.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(6.dp)
                                        .clip(CircleShape)
                                        .background(
                                            when {
                                                uiControlState.isServiceConnected -> sem.accentCyan
                                                composerUiControlMode -> sem.ochreInk
                                                else -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
                                            }
                                        )
                                )
                                Icon(
                                    imageVector = Icons.Outlined.TouchApp,
                                    contentDescription = null,
                                    tint = if (composerUiControlMode) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = "UI Control",
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontWeight = if (composerUiControlMode) FontWeight.SemiBold else FontWeight.Medium
                                    ),
                                    color = if (composerUiControlMode) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        Spacer(Modifier.weight(1f))

                        if (composerUiControlMode) {
                            Surface(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .clickable {
                                        if (uiControlState.isServiceConnected) {
                                            controlTabSelected = true
                                            showVisionSheet = true
                                        } else {
                                            onOpenAccessibilitySettings()
                                        }
                                    }
                                    .heightIn(min = 48.dp)
                                    .testTag("composer_ui_control_status_chip"),
                                shape = RoundedCornerShape(50),
                                color = if (uiControlState.isServiceConnected) sem.sageWash.copy(alpha = 0.7f) else sem.ochreWash.copy(alpha = 0.75f)
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier.padding(horizontal = 11.dp)
                                ) {
                                    Text(
                                        text = if (uiControlState.isServiceConnected) "Apps" else "Enable",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = if (uiControlState.isServiceConnected) sem.sageInk else sem.ochreInk
                                    )
                                }
                            }
                        }
                    }

                    TextField(
                        value = composerText,
                        onValueChange = onComposerChange,
                        placeholder = {
                            Text(
                                text = when {
                                    composerUiControlMode -> "e.g. Open YouTube and play lo-fi beats…"
                                    forceOffline -> "Offline shortcut (files, apps, timer)…"
                                    webSearchEnabled -> "Search the web & analyze sources…"
                                    else -> "Ask anything, @skill, or #file…"
                                },
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        },
                        maxLines = 5,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("chat_composer_input"),
                        colors = TextFieldDefaults.colors(
                            focusedContainerColor = Color.Transparent,
                            unfocusedContainerColor = Color.Transparent,
                            focusedIndicatorColor = Color.Transparent,
                            unfocusedIndicatorColor = Color.Transparent
                        )
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        val hasCustomActiveMode = webSearchEnabled || plainTextMode || forceOffline ||
                            settings.reasoningEffort == ReasoningEffort.THINK ||
                            uiControlState.isControlling || visionState.isActive
                        Box(contentAlignment = Alignment.TopEnd) {
                            IconButton(
                                onClick = { showFilePickerSheet = true },
                                modifier = Modifier.testTag("attach_file_button")
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.surfaceVariant),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = AuraIcons.Plus,
                                        contentDescription = "Open built-in tools & attach files",
                                        tint = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                            if (hasCustomActiveMode) {
                                Box(
                                    modifier = Modifier
                                        .padding(top = 8.dp, end = 8.dp)
                                        .size(7.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.primary)
                                )
                            }
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            IconButton(
                                onClick = {
                                    val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                                        putExtra(
                                            RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                                            RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
                                        )
                                        putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.getDefault())
                                        putExtra(RecognizerIntent.EXTRA_PROMPT, "Speak in English, Hindi, or Hinglish")
                                    }
                                    try {
                                        voiceLauncher.launch(intent)
                                    } catch (_: ActivityNotFoundException) {
                                        onShowVoiceUnavailable("Voice dictation service is unavailable on this device.")
                                    }
                                },
                                modifier = Modifier.testTag("voice_input_button")
                            ) {
                                Icon(
                                    imageVector = AuraIcons.Mic,
                                    contentDescription = "Voice dictation",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(20.dp)
                                )
                            }

                            if (isThinking) {
                                Surface(
                                    modifier = Modifier
                                        .size(48.dp)
                                        .clip(CircleShape)
                                        .clickable(onClick = onStopGeneration)
                                        .testTag("stop_generation_button"),
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.onBackground
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = AuraIcons.Stop,
                                            contentDescription = "Stop response",
                                            tint = MaterialTheme.colorScheme.background,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            } else {
                                val canSend = composerText.isNotBlank()
                                Surface(
                                    modifier = Modifier
                                        .size(48.dp)
                                        .clip(CircleShape)
                                        .clickable(enabled = canSend) {
                                            if (composerUiControlMode) {
                                                val goal = composerText.trim()
                                                onComposerChange("")
                                                onStartUiControlTask(null, goal)
                                            } else {
                                                onSend(null, null)
                                            }
                                        }
                                        .testTag("chat_send_button"),
                                    shape = CircleShape,
                                    color = if (canSend) MaterialTheme.colorScheme.onBackground
                                    else MaterialTheme.colorScheme.surfaceVariant
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = if (composerUiControlMode) Icons.Outlined.TouchApp else AuraIcons.ArrowUp,
                                            contentDescription = if (composerUiControlMode) "Run UI Control task" else "Send message",
                                            tint = if (canSend) MaterialTheme.colorScheme.background
                                            else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                                            modifier = Modifier.size(20.dp)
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
    }

    if (showEngineSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showEngineSheet = false },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Switch AI Engine", style = MaterialTheme.typography.headlineMedium)
                    IconButton(onClick = { showEngineSheet = false }) {
                        Icon(Icons.Outlined.Close, contentDescription = "Close engine picker")
                    }
                }

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = sem.sageWash,
                    border = BorderStroke(1.dp, sem.sageBorder)
                ) {
                    Text(
                        text = "Secured with Firebase App Check. Uses Gemini Flash-Lite — fast, efficient, and zero API keys required.",
                        style = MaterialTheme.typography.bodySmall,
                        color = sem.sageInk,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp)
                    )
                }

                Spacer(Modifier.height(2.dp))
                EngineMode.entries.forEach { mode ->
                    val selected = settings.engineMode == mode
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable {
                                onSelectEngineMode(mode)
                                showEngineSheet = false
                            },
                        shape = RoundedCornerShape(12.dp),
                        color = if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                        else MaterialTheme.colorScheme.background,
                        border = BorderStroke(
                            1.dp,
                            if (selected) MaterialTheme.colorScheme.primary else sem.hairline
                        )
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = selected,
                                onClick = {
                                    onSelectEngineMode(mode)
                                    showEngineSheet = false
                                }
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(mode.label, style = MaterialTheme.typography.titleMedium)
                                Text(
                                    mode.subtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showFilePickerSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showFilePickerSheet = false },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Add to Chat", style = MaterialTheme.typography.titleLarge)
                    IconButton(onClick = { showFilePickerSheet = false }) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close add menu")
                    }
                }

                val menuItems = listOf(
                    Triple("Add", "Import PDF, doc, code, or any file from phone", Icons.Outlined.UploadFile) to {
                        showFilePickerSheet = false
                        addFileLauncher.launch(arrayOf("*/*"))
                    },
                    Triple("Photo", "Pick up to 10 photos from gallery", Icons.Outlined.PhotoLibrary) to {
                        showFilePickerSheet = false
                        deckPhotoPickerLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    Triple("Click Photo", "Take a new photo with your camera", Icons.Outlined.PhotoCamera) to {
                        showFilePickerSheet = false
                        val granted = ContextCompat.checkSelfPermission(
                            context,
                            Manifest.permission.CAMERA
                        ) == PackageManager.PERMISSION_GRANTED
                        if (granted) launchCameraCapture()
                        else cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                    },
                    Triple("Add Artifact", "Paste code/notes or attach an import/export file", Icons.Outlined.Description) to {
                        showFilePickerSheet = false
                        showAddArtifactDialog = true
                    }
                )
                val tags = listOf(
                    "chat_plus_add_file",
                    "chat_plus_photo",
                    "chat_plus_click_photo",
                    "chat_plus_add_artifact"
                )
                menuItems.forEachIndexed { idx, (meta, action) ->
                    val (title, subtitle, icon) = meta
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .clickable(onClick = action)
                            .heightIn(min = 56.dp)
                            .testTag(tags[idx]),
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                        border = BorderStroke(1.dp, sem.hairline)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            AuraIconBadge(
                                icon = icon,
                                tint = MaterialTheme.colorScheme.primary,
                                size = 38.dp,
                                iconSize = 20.dp,
                                cornerRadius = 12.dp
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = title,
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = subtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddArtifactDialog) {
        AlertDialog(
            onDismissRequest = { showAddArtifactDialog = false },
            title = { Text("Add Artifact") },
            text = {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = artifactNameDraft,
                        onValueChange = { artifactNameDraft = it },
                        label = { Text("File name (e.g. main.py, notes.md)") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("artifact_name_input")
                    )
                    OutlinedTextField(
                        value = artifactContentDraft,
                        onValueChange = { artifactContentDraft = it },
                        label = { Text("Paste code or text content") },
                        minLines = 3,
                        maxLines = 6,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("artifact_content_input")
                    )
                    if (allWorkspaceFiles.isNotEmpty()) {
                        Text(
                            "Or attach existing file:",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        LazyColumn(
                            modifier = Modifier.heightIn(max = 140.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            itemsIndexed(allWorkspaceFiles, key = { _, f -> f.relativePath }) { _, file ->
                                Surface(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable {
                                            onAttachFile(file.relativePath)
                                            showAddArtifactDialog = false
                                        },
                                    shape = RoundedCornerShape(10.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(
                                            Icons.Outlined.Description,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp),
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                        Text(
                                            file.name,
                                            style = MaterialTheme.typography.bodySmall,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onAddArtifact(artifactNameDraft, artifactContentDraft)
                        artifactNameDraft = ""
                        artifactContentDraft = ""
                        showAddArtifactDialog = false
                    },
                    enabled = artifactContentDraft.isNotBlank(),
                    modifier = Modifier.testTag("artifact_attach_button")
                ) {
                    Text("Attach Artifact")
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddArtifactDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    if (showVisionSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        val filteredApps = remember(installedApps, appSearchQuery) {
            val q = appSearchQuery.trim().lowercase()
            if (q.isEmpty()) installedApps
            else installedApps.filter {
                it.label.lowercase().contains(q) || it.packageName.lowercase().contains(q)
            }
        }

        ModalBottomSheet(
            onDismissRequest = { showVisionSheet = false },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(11.dp))
                                .background(MaterialTheme.colorScheme.primaryContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (controlTabSelected) Icons.Outlined.TouchApp else Icons.Outlined.Visibility,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Column {
                            Text(
                                text = if (controlTabSelected) "UI Control & Vision" else "Screen Vision",
                                style = MaterialTheme.typography.headlineSmall
                            )
                            Text(
                                text = if (controlTabSelected) {
                                    "See UI nodes, tap buttons, type & scroll"
                                } else {
                                    "Firebase AI Logic multimodal sight"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    IconButton(onClick = { showVisionSheet = false }) {
                        Icon(Icons.Outlined.Close, contentDescription = "Close Vision and UI Control")
                    }
                }

                // Mode Switcher: Control UI vs Read Screen
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(
                        true to "Control UI",
                        false to "Read Screen"
                    ).forEach { (isControl, label) ->
                        val active = controlTabSelected == isControl
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { controlTabSelected = isControl }
                                .heightIn(min = 48.dp)
                                .testTag(if (isControl) "sheet_tab_control_ui" else "sheet_tab_read_screen"),
                            shape = RoundedCornerShape(12.dp),
                            color = if (active) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                            border = BorderStroke(
                                1.dp,
                                if (active) MaterialTheme.colorScheme.primary else sem.hairline
                            )
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Icon(
                                    imageVector = if (isControl) Icons.Outlined.TouchApp else Icons.Outlined.Visibility,
                                    contentDescription = null,
                                    tint = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                if (controlTabSelected) {
                    // Autonomous UI Control Panel (Accessibility Service)
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (uiControlState.isServiceConnected) sem.sageWash else MaterialTheme.colorScheme.surfaceVariant,
                        border = BorderStroke(1.dp, if (uiControlState.isServiceConnected) sem.sageBorder else sem.hairline)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = if (uiControlState.isServiceConnected) {
                                    "Aura UI Control is connected. Enter a task below and tap any app to let Aura click buttons, type text, and scroll automatically."
                                } else {
                                    "Requires Android Accessibility Service permission. Aura only reads UI nodes & performs gestures while you run a task, with a live Stop button."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = if (uiControlState.isServiceConnected) sem.sageInk else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (uiControlState.isControlling) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    OutlinedButton(
                                        onClick = onStopUiControl,
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 48.dp)
                                            .testTag("control_stop_button"),
                                        border = BorderStroke(1.dp, sem.terracottaBorder),
                                        shape = MaterialTheme.shapes.small
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.Stop,
                                            contentDescription = null,
                                            tint = sem.terracottaInk,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(Modifier.width(6.dp))
                                        Text("Stop Task", color = sem.terracottaInk)
                                    }
                                    OutlinedButton(
                                        onClick = onDisableUiControl,
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 48.dp)
                                            .testTag("control_disable_button"),
                                        border = BorderStroke(1.dp, sem.terracottaBorder),
                                        shape = MaterialTheme.shapes.small
                                    ) {
                                        Text("Turn Off", color = sem.terracottaInk)
                                    }
                                }
                            } else if (uiControlState.isServiceConnected) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    OutlinedButton(
                                        onClick = onDisableUiControl,
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 48.dp)
                                            .testTag("control_disable_button"),
                                        border = BorderStroke(1.dp, sem.terracottaBorder),
                                        shape = MaterialTheme.shapes.small
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.Stop,
                                            contentDescription = null,
                                            tint = sem.terracottaInk,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(Modifier.width(6.dp))
                                        Text("Stop Control", color = sem.terracottaInk)
                                    }
                                    Button(
                                        onClick = {
                                            val chosenGoal = controlGoal.trim()
                                                .ifBlank { "Scroll down to explore the current screen and tap the most useful main item" }
                                            showVisionSheet = false
                                            onStartUiControlTask(null, chosenGoal)
                                        },
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 48.dp)
                                            .testTag("control_current_screen_button"),
                                        shape = MaterialTheme.shapes.small
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.TouchApp,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(Modifier.width(6.dp))
                                        Text("Run Here")
                                    }
                                }
                            } else {
                                Button(
                                    onClick = onOpenAccessibilitySettings,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                        .testTag("control_enable_accessibility_button"),
                                    shape = MaterialTheme.shapes.small
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.TouchApp,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text("Enable Aura UI Control in Settings")
                                }
                            }
                        }
                    }

                    val quickControlGoals = remember {
                        listOf(
                            "Search in app" to "Tap the search bar, search for lo-fi beats, and open the top result",
                            "Scroll & check" to "Scroll down to see more content and summarize what is shown",
                            "Toggle Dark theme" to "Go to Display settings and check or toggle Dark theme"
                        )
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        quickControlGoals.forEach { (chipLabel, fullGoal) ->
                            val isSelected = controlGoal == fullGoal
                            Surface(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .clickable { controlGoal = fullGoal }
                                    .heightIn(min = 48.dp),
                                shape = RoundedCornerShape(50),
                                color = if (isSelected) MaterialTheme.colorScheme.primaryContainer
                                else MaterialTheme.colorScheme.surfaceVariant,
                                border = BorderStroke(
                                    1.dp,
                                    if (isSelected) MaterialTheme.colorScheme.primary else sem.hairline
                                )
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                                ) {
                                    Text(
                                        text = chipLabel,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (isSelected) MaterialTheme.colorScheme.primary
                                        else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }

                    OutlinedTextField(
                        value = controlGoal,
                        onValueChange = { controlGoal = it },
                        label = { Text("What should Aura do on screen?") },
                        placeholder = { Text("e.g. Tap Search, type lo-fi beats, open top result") },
                        supportingText = {
                            if (controlGoal.isBlank()) {
                                Text("Type a specific step or tap a quick chip above.")
                            }
                        },
                        maxLines = 3,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("control_goal_input")
                    )
                } else {
                    // Read-Only Screen Vision Panel (MediaProjection + Photo Picker)
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (visionState.isActive) sem.sageWash else MaterialTheme.colorScheme.surfaceVariant,
                        border = BorderStroke(1.dp, if (visionState.isActive) sem.sageBorder else sem.hairline)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = if (visionState.isActive) {
                                    "Live Screen Capture is active. Tap any app below to open it and let Aura read the screen (DRM/FLAG_SECURE apps appear blank)."
                                } else {
                                    "Uses Android's built-in screen capture permission with a visible ongoing notification and Stop control. Choose \"Entire screen\" if Android asks so Aura can read other apps."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = if (visionState.isActive) sem.sageInk else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                if (visionState.isActive || visionState.isCapturing) {
                                    OutlinedButton(
                                        onClick = onStopScreenVision,
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 48.dp)
                                            .testTag("vision_stop_capture_button"),
                                        border = BorderStroke(1.dp, sem.terracottaBorder),
                                        shape = MaterialTheme.shapes.small
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.Stop,
                                            contentDescription = null,
                                            tint = sem.terracottaInk,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(Modifier.width(6.dp))
                                        Text("Stop Vision", color = sem.terracottaInk)
                                    }
                                    Button(
                                        onClick = {
                                            showVisionSheet = false
                                            onLaunchAndInspectScreen(null, visionQuestion)
                                        },
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 48.dp)
                                            .testTag("vision_inspect_current_button"),
                                        shape = MaterialTheme.shapes.small
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.Visibility,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(Modifier.width(6.dp))
                                        Text("Read Screen")
                                    }
                                } else {
                                    Button(
                                        onClick = { onStartScreenVision() },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(min = 48.dp)
                                            .testTag("vision_enable_live_button"),
                                        shape = MaterialTheme.shapes.small
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.Visibility,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(Modifier.width(8.dp))
                                        Text("Enable Live Screen Capture")
                                    }
                                }
                            }
                            OutlinedButton(
                                onClick = {
                                    screenshotPickerLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("vision_pick_screenshot_button"),
                                border = BorderStroke(1.dp, sem.strongBorder),
                                shape = MaterialTheme.shapes.small
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.PhotoLibrary,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(8.dp))
                                Text("Pick Screenshot (No Permission)")
                            }
                        }
                    }

                    val quickVisionPrompts = remember {
                        listOf(
                            "Summarize screen" to "What is on this screen? Summarize key details and suggest next steps.",
                            "Read & translate" to "Read all text on this screen and translate or explain it simply.",
                            "Next actions" to "Look at the UI and buttons on this screen and tell me what action to take next."
                        )
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        quickVisionPrompts.forEach { (chipLabel, fullPrompt) ->
                            val isSelected = visionQuestion == fullPrompt
                            Surface(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .clickable { visionQuestion = fullPrompt }
                                    .heightIn(min = 48.dp),
                                shape = RoundedCornerShape(50),
                                color = if (isSelected) MaterialTheme.colorScheme.primaryContainer
                                else MaterialTheme.colorScheme.surfaceVariant,
                                border = BorderStroke(
                                    1.dp,
                                    if (isSelected) MaterialTheme.colorScheme.primary else sem.hairline
                                )
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                                ) {
                                    Text(
                                        text = chipLabel,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (isSelected) MaterialTheme.colorScheme.primary
                                        else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }

                    OutlinedTextField(
                        value = visionQuestion,
                        onValueChange = { visionQuestion = it },
                        label = { Text("What should Aura look for?") },
                        maxLines = 3,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("vision_question_input")
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Apps,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = if (controlTabSelected) {
                            "Open & Control Installed App (${installedApps.size})"
                        } else {
                            "Open & Read Installed App (${installedApps.size})"
                        },
                        style = MaterialTheme.typography.titleSmall
                    )
                }

                OutlinedTextField(
                    value = appSearchQuery,
                    onValueChange = { appSearchQuery = it },
                    placeholder = { Text("Filter apps…") },
                    leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("vision_app_search_input")
                )

                if (filteredApps.isEmpty()) {
                    Text(
                        text = if (installedApps.isEmpty()) "No launchable apps found." else "No apps match \"$appSearchQuery\".",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 8.dp)
                    )
                } else {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.heightIn(max = 210.dp)
                    ) {
                        itemsIndexed(filteredApps, key = { _, app -> app.packageName }) { _, app ->
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable {
                                        showVisionSheet = false
                                        if (controlTabSelected) {
                                            val chosenGoal = controlGoal.trim()
                                                .ifBlank { "Explore ${app.label}, scroll through its main screen, and open a key section or summarize what's shown" }
                                            onStartUiControlTask(app.label, chosenGoal)
                                        } else {
                                            onLaunchAndInspectScreen(app.label, visionQuestion)
                                        }
                                    }
                                    .heightIn(min = 48.dp)
                                    .testTag("vision_app_${app.packageName}"),
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.background,
                                border = BorderStroke(1.dp, sem.hairline)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Outlined.OpenInNew,
                                        contentDescription = null,
                                        tint = if ((controlTabSelected && uiControlState.isServiceConnected) || (!controlTabSelected && visionState.isActive)) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = app.label,
                                            style = MaterialTheme.typography.titleSmall,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = app.packageName,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Text(
                                        text = if (controlTabSelected) {
                                            if (uiControlState.isServiceConnected) "Control App" else "Setup & Run"
                                        } else {
                                            if (visionState.isActive) "Open & Read" else "Enable & Open"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if ((controlTabSelected && uiControlState.isServiceConnected) || (!controlTabSelected && visionState.isActive)) {
                                            sem.sageInk
                                        } else {
                                            MaterialTheme.colorScheme.primary
                                        }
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

@Composable
private fun ComposerModePill(
    label: String,
    selected: Boolean,
    icon: @Composable (Color) -> Unit,
    onClick: () -> Unit,
    testTag: String
) {
    val sem = AuraThemeTokens.semantic
    val tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
    Surface(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .clickable(onClick = onClick)
            .heightIn(min = 48.dp)
            .testTag(testTag),
        shape = RoundedCornerShape(50),
        color = if (selected) MaterialTheme.colorScheme.primaryContainer
        else MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(
            1.dp,
            if (selected) MaterialTheme.colorScheme.primary else sem.hairline
        )
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            icon(tint)
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = tint
            )
        }
    }
}

@Composable
private fun CapturedScreenThumbnail(
    imagePath: String,
    modifier: Modifier = Modifier
) {
    val sem = AuraThemeTokens.semantic
    val bitmap by androidx.compose.runtime.produceState<androidx.compose.ui.graphics.ImageBitmap?>(
        initialValue = com.example.core.AuraRuntimePool.getCachedThumbnail(imagePath),
        key1 = imagePath
    ) {
        if (value == null) {
            value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                com.example.core.AuraRuntimePool.getOrDecodeThumbnail(imagePath, maxDimensionPx = 512)
            }
        }
    }
    val readyBitmap = bitmap ?: return
    var showFullPreview by remember { mutableStateOf(false) }

    Image(
        bitmap = readyBitmap,
        contentDescription = "Captured screen image, tap to expand",
        contentScale = ContentScale.Crop,
        modifier = modifier
            .widthIn(max = 220.dp)
            .heightIn(min = 48.dp, max = 260.dp)
            .clip(RoundedCornerShape(14.dp))
            .border(1.dp, sem.hairline, RoundedCornerShape(14.dp))
            .clickable { showFullPreview = true }
    )

    if (showFullPreview) {
        Dialog(onDismissRequest = { showFullPreview = false }) {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, sem.hairline)
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    horizontalAlignment = Alignment.End
                ) {
                    IconButton(onClick = { showFullPreview = false }) {
                        Icon(
                            imageVector = Icons.Outlined.Close,
                            contentDescription = "Close screen preview"
                        )
                    }
                    Image(
                        bitmap = readyBitmap,
                        contentDescription = "Full captured screen preview",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 520.dp)
                            .clip(RoundedCornerShape(12.dp))
                    )
                }
            }
        }
    }
}

@Composable
private fun UserMessageBubble(text: String, imagePath: String? = null) {
    val sem = AuraThemeTokens.semantic
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.End
    ) {
        Column(
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (!imagePath.isNullOrBlank()) {
                CapturedScreenThumbnail(imagePath = imagePath)
            }
            Surface(
                shape = RoundedCornerShape(topStart = 20.dp, topEnd = 6.dp, bottomStart = 20.dp, bottomEnd = 20.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.86f),
                modifier = Modifier.widthIn(max = 320.dp)
            ) {
                val displayText = remember(text) {
                    com.example.ui.components.normalizeSpecialChars(text, unescapeControls = false)
                }
                Text(
                    text = displayText,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
                )
            }
        }
    }
}

@Composable
private fun StreamingAssistantBlock(
    statusText: String,
    streamingReply: String,
    forceOffline: Boolean,
    reasoningEffort: ReasoningEffort
) {
    val isLiveCoT = remember(streamingReply) {
        streamingReply.trimStart().startsWith("Step ", ignoreCase = true) ||
            streamingReply.contains("\nStep ", ignoreCase = true)
    }
    val liveNodes = remember(streamingReply, isLiveCoT) {
        if (isLiveCoT) parseCoTTimeline(streamingReply, isLive = true) else emptyList()
    }
    val headerLabel = statusText.ifBlank {
        when {
            forceOffline -> "Running offline shortcut…"
            reasoningEffort == ReasoningEffort.THINK -> "Thinking…"
            else -> "Thinking…"
        }
    }
    val metaSuffix = if (liveNodes.size > 1) "${liveNodes.size} steps" else null

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Classic CoT bar — ALWAYS collapsed by default while the AI is working, with right-side arrow
        ClassicCoTAccordion(
            headerLabel = headerLabel,
            nodes = liveNodes,
            isLive = true,
            metaSuffix = metaSuffix,
            resetKey = "live_cot"
        )

        if (streamingReply.isNotBlank() && !isLiveCoT) {
            FormattedLlmText(
                text = streamingReply,
                color = MaterialTheme.colorScheme.onBackground
            )
        }
    }
}

@Composable
private fun AssistantMessageBlock(
    message: ChatMessageUiModel,
    showImageThumbnail: Boolean,
    showFollowUps: Boolean,
    isSpeaking: Boolean,
    isExecuting: Boolean,
    onOpenSource: (String) -> Unit,
    onFollowUpClick: (String) -> Unit,
    onRetryOffline: () -> Unit,
    onSpeakOrStop: () -> Unit,
    onCopy: () -> Unit,
    onShare: () -> Unit,
    onRegenerate: () -> Unit,
    onApproveStep: (StepUiModel) -> Unit,
    onSkipStep: (StepUiModel) -> Unit,
    onApproveAll: (TaskRunWithSteps) -> Unit,
    onRunApproved: (TaskRunWithSteps) -> Unit,
    onViewDiff: (String, String) -> Unit,
    onUndoStep: (StepUiModel) -> Unit,
    onOpenExportFile: (String) -> Unit = {},
    onShareExportFile: (String) -> Unit = {},
    onQuickExport: (String) -> Unit = {},
    plainTextMode: Boolean = false,
    onOpenPlainText: (title: String, content: String) -> Unit = { _, _ -> },
    onOpenTerminal: () -> Unit = {},
    onOpenSkills: () -> Unit = {},
    onOpenSarvamTools: () -> Unit = {},
    onOpenLab: () -> Unit = {}
) {
    val sem = AuraThemeTokens.semantic

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            AuraLogoMark(size = 24.dp, cornerRadius = 7.dp)
            Text(
                text = "Aura Chat",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary
            )
            message.engineUsed?.let { engine ->
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant
                ) {
                    Text(
                        text = engine,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                    )
                }
            }
            if (message.latencyMs > 0L) {
                val secs = String.format(Locale.US, "%.1fs", message.latencyMs / 1000.0)
                Text(
                    text = secs,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        if (showImageThumbnail && !message.imagePath.isNullOrBlank()) {
            CapturedScreenThumbnail(imagePath = message.imagePath)
        }

        // Perplexity-style horizontal source citation carousel
        if (message.sources.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Sources (${message.sources.size})",
                    style = MaterialTheme.typography.labelSmall,
                    color = sem.accentCyan
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    message.sources.forEachIndexed { i, src ->
                        Surface(
                            modifier = Modifier
                                .width(196.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { onOpenSource(src.url) }
                                .heightIn(min = 60.dp),
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, sem.hairline)
                        ) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = "${i + 1} · ${src.domain}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = sem.accentCyan,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Outlined.OpenInNew,
                                        contentDescription = "Open source",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(12.dp)
                                    )
                                }
                                Text(
                                    text = src.title,
                                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }

        if (!message.thoughtSummary.isNullOrBlank()) {
            val timelineNodes = remember(message.thoughtSummary) {
                parseCoTTimeline(message.thoughtSummary, isLive = false)
            }
            val (cotLabel, cotMeta) = remember(timelineNodes, message.latencyMs) {
                formatClassicCoTHeader(timelineNodes, message.latencyMs)
            }
            val usedTerminalCoT = remember(timelineNodes) { timelineNodes.any { it.kind == CoTNodeKind.CMD } }
            val usedSkillsCoT = remember(timelineNodes) { timelineNodes.any { it.kind == CoTNodeKind.SKILL } }
            val usedToolsCoT = remember(timelineNodes) { timelineNodes.any { it.kind == CoTNodeKind.TOOL } }
            val usedLabCoT = remember(timelineNodes) { timelineNodes.any { it.kind == CoTNodeKind.LAB } }

            ClassicCoTAccordion(
                headerLabel = cotLabel,
                nodes = timelineNodes,
                isLive = false,
                metaSuffix = cotMeta,
                resetKey = message.id,
                footer = {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        if (usedSkillsCoT) {
                            TextButton(
                                onClick = onOpenSkills,
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) {
                                Text("Skills", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                        if (usedLabCoT) {
                            TextButton(
                                onClick = onOpenLab,
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) {
                                Text("Lab", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                        if (usedTerminalCoT) {
                            TextButton(
                                onClick = onOpenTerminal,
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) {
                                Text("Terminal", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                        if (usedToolsCoT) {
                            TextButton(
                                onClick = onOpenSarvamTools,
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) {
                                Text("105B Tools", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                        TextButton(
                            onClick = { onOpenPlainText("Thought process", message.thoughtSummary) },
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Text("Plain Text", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            )
        }

        if (message.isError) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(MaterialTheme.shapes.medium)
                    .background(sem.terracottaWash)
                    .border(1.dp, sem.terracottaBorder, MaterialTheme.shapes.medium)
                    .padding(12.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = message.content,
                        style = MaterialTheme.typography.bodyMedium,
                        color = sem.terracottaInk
                    )
                    OutlinedButton(
                        onClick = onRetryOffline,
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Text("Try Offline Mode")
                    }
                }
            }
        } else {
            if (plainTextMode) {
                PlainTextInlineCard(
                    text = message.content,
                    onExpand = { onOpenPlainText("Aura Plain Text", message.content) },
                    onCopy = onCopy
                )
            } else {
                FormattedLlmText(
                    text = message.content,
                    color = MaterialTheme.colorScheme.onBackground
                )
            }

            // Refined Minimal Response Toolbar with bespoke AuraIcons
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                IconButton(onClick = { onOpenPlainText("Aura Plain Text", message.content) }) {
                    Icon(
                        imageVector = AuraIcons.Notes,
                        contentDescription = "Open in plain text window",
                        tint = if (plainTextMode) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.78f),
                        modifier = Modifier.size(18.dp)
                    )
                }
                IconButton(onClick = onCopy) {
                    Icon(
                        imageVector = AuraIcons.Copy,
                        contentDescription = "Copy response",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.78f),
                        modifier = Modifier.size(17.dp)
                    )
                }
                IconButton(onClick = onSpeakOrStop) {
                    Icon(
                        imageVector = if (isSpeaking) AuraIcons.Stop else AuraIcons.Audio,
                        contentDescription = if (isSpeaking) "Stop audio" else "Listen aloud",
                        tint = if (isSpeaking) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.78f),
                        modifier = Modifier.size(18.dp)
                    )
                }
                IconButton(onClick = onShare) {
                    Icon(
                        imageVector = AuraIcons.Share,
                        contentDescription = "Share response",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.78f),
                        modifier = Modifier.size(17.dp)
                    )
                }
                IconButton(onClick = onRegenerate) {
                    Icon(
                        imageVector = AuraIcons.Refresh,
                        contentDescription = "Regenerate response",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.78f),
                        modifier = Modifier.size(17.dp)
                    )
                }
                if (message.content.length >= 120 && !message.isError) {
                    Spacer(Modifier.width(4.dp))
                    TextButton(
                        onClick = { onQuickExport("pptx") },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("export_reply_pptx_${message.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Slideshow,
                            contentDescription = "Export reply as PPTX deck",
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text("PPTX", style = MaterialTheme.typography.labelMedium)
                    }
                    TextButton(
                        onClick = { onQuickExport("pdf") },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("export_reply_pdf_${message.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.PictureAsPdf,
                            contentDescription = "Export reply as PDF",
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text("PDF", style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        }

        // Inline guarded Android action steps
        message.linkedRun?.let { run ->
            val pendingCount = run.steps.count {
                !it.verdict.blocked &&
                    it.verdict.status == ApprovalStatus.PENDING_USER &&
                    it.executionStatus == ExecutionStatus.PENDING
            }
            val readyCount = run.steps.count {
                !it.verdict.blocked &&
                    (it.verdict.status == ApprovalStatus.AUTO_APPROVED || it.verdict.status == ApprovalStatus.USER_APPROVED) &&
                    it.executionStatus == ExecutionStatus.PENDING
            }

            if (pendingCount > 0 || readyCount > 0) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (pendingCount > 0) {
                        OutlinedButton(
                            onClick = { onApproveAll(run) },
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp),
                            border = BorderStroke(1.dp, sem.strongBorder),
                            shape = MaterialTheme.shapes.small
                        ) {
                            Text("Approve & Run ($pendingCount)")
                        }
                    }
                    if (readyCount > 0) {
                        Button(
                            onClick = { onRunApproved(run) },
                            enabled = !isExecuting,
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp),
                            shape = MaterialTheme.shapes.small
                        ) {
                            Icon(Icons.Outlined.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Run Ready ($readyCount)")
                        }
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                run.steps.forEach { step ->
                    ActionStepCard(
                        step = step,
                        onApprove = { onApproveStep(step) },
                        onSkip = { onSkipStep(step) },
                        onViewDiff = onViewDiff,
                        onUndo = { onUndoStep(step) },
                        onOpenExportFile = onOpenExportFile,
                        onShareExportFile = onShareExportFile
                    )
                }
            }
        }

        // Perplexity/Gemini-style follow-up suggestion pills under the latest reply
        if (showFollowUps && message.followUps.isNotEmpty() && !message.isError) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                message.followUps.forEach { suggestion ->
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onFollowUpClick(suggestion) }
                            .heightIn(min = 48.dp),
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, sem.hairline)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = suggestion,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f)
                            )
                            Icon(
                                imageVector = Icons.AutoMirrored.Outlined.ArrowForward,
                                contentDescription = "Ask follow-up",
                                tint = sem.accentCyan,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}
