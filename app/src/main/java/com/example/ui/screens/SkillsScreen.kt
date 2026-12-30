package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DataObject
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.AuraSkill
import com.example.core.LimitlessTechnique
import com.example.core.SkillVirtualFile
import com.example.ui.components.AuraIconBadge
import com.example.ui.components.AuraIcons
import com.example.ui.components.LimitlessTechniqueBadge
import com.example.ui.components.SkyBackdrop
import com.example.ui.theme.AuraThemeTokens
import com.example.ui.theme.MonoFontFamily

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SkillsScreen(
    skills: List<AuraSkill>,
    onOpenDrawer: () -> Unit,
    onCreateSkill: (name: String, description: String, category: String, body: String) -> Unit,
    onCloneSkill: (AuraSkill) -> Unit,
    onDeleteSkill: (String) -> Unit,
    onUseSkillInChat: (AuraSkill) -> Unit,
    onCreateSkillWithChat: () -> Unit,
    onOpenPlainText: (title: String, content: String) -> Unit,
    limitlessAnimationsEnabled: Boolean = true,
    onCastLimitless: (LimitlessTechnique) -> Unit = {},
    onOpenLimitlessEngine: (LimitlessTechnique) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val sem = AuraThemeTokens.semantic
    val context = LocalContext.current

    var selectedTab by remember { mutableIntStateOf(0) } // 0 = All, 1 = Limitless, 2 = Created by me
    var searchQuery by remember { mutableStateOf("") }
    var viewingSkill by remember { mutableStateOf<AuraSkill?>(null) }
    var viewingFile by remember { mutableStateOf<SkillVirtualFile?>(null) }
    var viewingFolder by remember { mutableStateOf<String?>(null) }
    var showEditorSheet by remember { mutableStateOf(false) }
    var editorName by remember { mutableStateOf("") }
    var editorDesc by remember { mutableStateOf("") }
    var editorCategory by remember { mutableStateOf("Custom") }
    var editorBody by remember { mutableStateOf("") }
    var deleteConfirmId by remember { mutableStateOf<String?>(null) }

    // Upload a .md or .txt skill file directly from Android storage (zero broad storage permissions)
    val uploadLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) {
            runCatching {
                val text = context.contentResolver.openInputStream(uri)?.bufferedReader()?.readText().orEmpty()
                val suggestedName = uri.lastPathSegment?.substringAfterLast('/')?.substringBeforeLast('.') ?: "uploaded-skill"
                editorName = suggestedName.lowercase().replace(Regex("[^a-z0-9]+"), "-").trim('-')
                editorDesc = text.lines().firstOrNull { it.isNotBlank() && !it.startsWith("#") && !it.startsWith("---") }?.take(120).orEmpty()
                editorCategory = "Custom"
                editorBody = text
                showEditorSheet = true
            }
        }
    }

    BackHandler(enabled = viewingSkill != null || viewingFile != null || viewingFolder != null) {
        when {
            viewingFile != null -> viewingFile = null
            viewingFolder != null -> viewingFolder = null
            else -> viewingSkill = null
        }
    }

    val displayedSkills = remember(skills, selectedTab, searchQuery) {
        val base = when (selectedTab) {
            1 -> skills.filter { it.category.equals("Limitless", ignoreCase = true) }
            2 -> skills.filter { !it.isBuiltIn }
            else -> skills
        }
        val q = searchQuery.trim().lowercase()
        if (q.isBlank()) base
        else base.filter {
            it.name.lowercase().contains(q) || it.description.lowercase().contains(q) || it.category.lowercase().contains(q)
        }
    }

    SkyBackdrop(modifier = modifier.fillMaxSize()) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
            AnimatedContent(
                targetState = Triple(viewingSkill, viewingFolder, viewingFile),
                transitionSpec = { fadeIn() togetherWith fadeOut() },
                label = "skills_nav_transition"
            ) { (skill, folder, file) ->
                when {
                    file != null -> {
                        SkillFileViewer(
                            title = file.name,
                            content = file.content,
                            onBack = { viewingFile = null },
                            onOpenPlain = { onOpenPlainText(file.name, file.content) }
                        )
                    }

                    skill != null -> {
                        val currentFolderItems = when (folder) {
                            "references" -> skill.references
                            "scripts" -> skill.scripts
                            else -> skill.fileEntries()
                        }
                        SkillDetailView(
                            skill = skill,
                            folderName = folder,
                            entries = currentFolderItems,
                            onBack = {
                                if (folder != null) viewingFolder = null else viewingSkill = null
                            },
                            onOpenEntry = { entry ->
                                if (entry.isFolder) viewingFolder = entry.name else viewingFile = entry
                            },
                            onClone = {
                                onCloneSkill(skill)
                                viewingSkill = null
                                selectedTab = 2
                            },
                            onEdit = {
                                editorName = skill.name
                                editorDesc = skill.description
                                editorCategory = skill.category
                                editorBody = skill.skillMd
                                showEditorSheet = true
                            },
                            onDelete = { deleteConfirmId = skill.id },
                            onUseInChat = { onUseSkillInChat(skill) }
                        )
                    }

                    else -> {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .widthIn(max = 740.dp)
                        ) {
                            // Header
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 8.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    IconButton(onClick = onOpenDrawer, modifier = Modifier.testTag("skills_menu_button")) {
                                        Icon(AuraIcons.Menu, contentDescription = "Open menu", modifier = Modifier.size(22.dp))
                                    }
                                    Column {
                                        Text(
                                            text = "Skills",
                                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold)
                                        )
                                        Text(
                                            text = "${skills.size} playbooks · auto-loaded in reasoning",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                IconButton(
                                    onClick = {
                                        editorName = ""
                                        editorDesc = ""
                                        editorCategory = "Custom"
                                        editorBody = "# My Custom Skill\n\n1. Step one...\n2. Step two..."
                                        showEditorSheet = true
                                    },
                                    modifier = Modifier.testTag("skills_add_button")
                                ) {
                                    Icon(AuraIcons.Plus, contentDescription = "Create new skill", modifier = Modifier.size(20.dp))
                                }
                            }

                            // Clean Segmented Pill Toggle: All | Created by me
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 6.dp),
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f)
                            ) {
                                Row(
                                    modifier = Modifier.padding(4.dp),
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    listOf(
                                        "All (${skills.size})",
                                        "Limitless (${LimitlessTechnique.entries.size})",
                                        "Created (${skills.count { !it.isBuiltIn }})"
                                    ).forEachIndexed { idx, label ->
                                        val active = selectedTab == idx
                                        Surface(
                                            modifier = Modifier
                                                .weight(1f)
                                                .clip(RoundedCornerShape(11.dp))
                                                .clickable { selectedTab = idx }
                                                .heightIn(min = 48.dp)
                                                .testTag("skills_tab_$idx"),
                                            shape = RoundedCornerShape(11.dp),
                                            color = if (active) MaterialTheme.colorScheme.surface else Color.Transparent,
                                            shadowElevation = if (active) 1.dp else 0.dp
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Text(
                                                    text = label,
                                                    style = MaterialTheme.typography.labelLarge.copy(
                                                        fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium
                                                    ),
                                                    color = if (active) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            // Search bar
                            OutlinedTextField(
                                value = searchQuery,
                                onValueChange = { searchQuery = it },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 8.dp)
                                    .testTag("skills_search_input"),
                                placeholder = { Text("Search skills, forensics, security, Indic…") },
                                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                                singleLine = true,
                                shape = RoundedCornerShape(16.dp)
                            )

                            LazyColumn(
                                modifier = Modifier.weight(1f),
                                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                if (selectedTab == 0 && searchQuery.isBlank()) {
                                    item(key = "limitless_quick_strip") {
                                        LimitlessQuickStrip(
                                            animationsEnabled = limitlessAnimationsEnabled,
                                            onCastTechnique = onCastLimitless,
                                            onViewAll = { selectedTab = 1 }
                                        )
                                        Spacer(Modifier.height(6.dp))
                                    }
                                }

                                if (selectedTab == 2) {
                                    item {
                                        TeachSkillsCard(
                                            onCreateWithChat = onCreateSkillWithChat,
                                            onUploadFile = {
                                                uploadLauncher.launch(arrayOf("text/markdown", "text/plain", "*/*"))
                                            },
                                            onWriteManually = {
                                                editorName = ""
                                                editorDesc = ""
                                                editorCategory = "Custom"
                                                editorBody = "# Custom Skill\n\nWhen asked about ..., follow these steps:\n1. "
                                                showEditorSheet = true
                                            }
                                        )
                                    }
                                }

                                if (selectedTab == 1) {
                                    val filteredTechs = LimitlessTechnique.entries.filter { tech ->
                                        val q = searchQuery.trim().lowercase()
                                        q.isBlank() || tech.title.lowercase().contains(q) || tech.tagline.lowercase().contains(q) ||
                                            tech.engineSummary.lowercase().contains(q) || tech.japaneseTag.lowercase().contains(q)
                                    }
                                    items(filteredTechs, key = { "hub_${it.skillId}" }) { tech ->
                                        val backingSkill = skills.firstOrNull { it.id == tech.skillId }
                                        LimitlessTechniqueCard(
                                            technique = tech,
                                            animationsEnabled = limitlessAnimationsEnabled,
                                            onCastInChat = { onCastLimitless(tech) },
                                            onOpenEngine = { onOpenLimitlessEngine(tech) },
                                            onInspectSkill = {
                                                if (backingSkill != null) {
                                                    viewingSkill = backingSkill
                                                    viewingFolder = null
                                                    viewingFile = null
                                                }
                                            }
                                        )
                                    }
                                } else {
                                items(displayedSkills, key = { "${it.isBuiltIn}_${it.id}" }) { item ->
                                    val limitlessMatch = LimitlessTechnique.fromSkillId(item.id)
                                    val (icon, tint) = skillVisual(item.category, sem, MaterialTheme.colorScheme.primary)
                                    Surface(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(18.dp))
                                            .clickable {
                                                viewingSkill = item
                                                viewingFolder = null
                                                viewingFile = null
                                            }
                                            .testTag("skill_row_${item.id}"),
                                        shape = RoundedCornerShape(18.dp),
                                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
                                        border = BorderStroke(1.dp, sem.hairline)
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(14.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                                        ) {
                                            if (limitlessMatch != null) {
                                                LimitlessTechniqueBadge(
                                                    technique = limitlessMatch,
                                                    size = 40.dp,
                                                    animated = limitlessAnimationsEnabled
                                                )
                                            } else {
                                                AuraIconBadge(
                                                    icon = icon,
                                                    tint = tint,
                                                    size = 40.dp,
                                                    iconSize = 20.dp,
                                                    cornerRadius = 12.dp
                                                )
                                            }
                                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                                ) {
                                                    Text(
                                                        text = item.name,
                                                        style = MaterialTheme.typography.titleSmall.copy(
                                                            fontFamily = MonoFontFamily,
                                                            fontWeight = FontWeight.SemiBold,
                                                            fontSize = 13.sp
                                                        ),
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                    if (!item.isBuiltIn) {
                                                        Box(
                                                            modifier = Modifier
                                                                .clip(RoundedCornerShape(6.dp))
                                                                .background(sem.accentCyan.copy(alpha = 0.16f))
                                                                .padding(horizontal = 6.dp, vertical = 1.dp)
                                                        ) {
                                                            Text(
                                                                "CUSTOM",
                                                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, fontWeight = FontWeight.Bold),
                                                                color = sem.accentCyan
                                                            )
                                                        }
                                                    }
                                                }
                                                Text(
                                                    text = item.description,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    maxLines = 2,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                            Icon(
                                                Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant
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
    }

    if (showEditorSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showEditorSheet = false },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("Save Skill Playbook", style = MaterialTheme.typography.headlineSmall)
                OutlinedTextField(
                    value = editorName,
                    onValueChange = { editorName = it },
                    label = { Text("Skill ID (kebab-case)") },
                    placeholder = { Text("e.g. cbse-exam-notes") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = editorDesc,
                    onValueChange = { editorDesc = it },
                    label = { Text("When should Aura use this skill?") },
                    placeholder = { Text("Short description for automatic matching") },
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = editorCategory,
                    onValueChange = { editorCategory = it },
                    label = { Text("Category") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = editorBody,
                    onValueChange = { editorBody = it },
                    label = { Text("SKILL.md Instructions") },
                    minLines = 7,
                    modifier = Modifier.fillMaxWidth(),
                    textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = MonoFontFamily)
                )
                Button(
                    onClick = {
                        if (editorName.isNotBlank()) {
                            onCreateSkill(editorName, editorDesc, editorCategory, editorBody)
                            showEditorSheet = false
                            selectedTab = 2
                            viewingSkill = null
                        }
                    },
                    enabled = editorName.isNotBlank(),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text("Save SKILL.md")
                }
            }
        }
    }

    deleteConfirmId?.let { id ->
        AlertDialog(
            onDismissRequest = { deleteConfirmId = null },
            title = { Text("Delete skill?") },
            text = { Text("Remove '$id' from your workspace skills folder?") },
            confirmButton = {
                TextButton(onClick = {
                    onDeleteSkill(id)
                    deleteConfirmId = null
                    viewingSkill = null
                }) { Text("Delete", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { deleteConfirmId = null }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun TeachSkillsCard(
    onCreateWithChat: () -> Unit,
    onUploadFile: () -> Unit,
    onWriteManually: () -> Unit
) {
    val sem = AuraThemeTokens.semantic
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
        border = BorderStroke(1.dp, sem.accentCyan.copy(alpha = 0.42f))
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            AuraIconBadge(
                icon = Icons.Rounded.Layers,
                tint = sem.accentCyan,
                size = 46.dp,
                iconSize = 24.dp,
                cornerRadius = 14.dp
            )
            Text("Teach Aura new skills", style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold))
            Text(
                "Create reusable SKILL.md instructions that Aura automatically loads inside its CoT timeline.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(2.dp))
            SkillCreateOptionRow(Icons.Rounded.ChatBubbleOutline, "Create with Chat", MaterialTheme.colorScheme.primary, onCreateWithChat)
            SkillCreateOptionRow(Icons.Rounded.UploadFile, "Upload a .md / .txt file", sem.accentCyan, onUploadFile)
            SkillCreateOptionRow(Icons.Rounded.Edit, "Write manually", sem.sageInk, onWriteManually)
        }
    }
}

@Composable
private fun SkillCreateOptionRow(icon: ImageVector, label: String, tint: Color, onClick: () -> Unit) {
    val sem = AuraThemeTokens.semantic
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .heightIn(min = 48.dp),
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.background.copy(alpha = 0.8f),
        border = BorderStroke(1.dp, sem.hairline)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(20.dp))
            Text(label, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun SkillDetailView(
    skill: AuraSkill,
    folderName: String?,
    entries: List<SkillVirtualFile>,
    onBack: () -> Unit,
    onOpenEntry: (SkillVirtualFile) -> Unit,
    onClone: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onUseInChat: () -> Unit
) {
    val sem = AuraThemeTokens.semantic
    Column(
        modifier = Modifier
            .fillMaxSize()
            .widthIn(max = 740.dp)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
            }
            Text(
                text = if (folderName != null) "${skill.name} / $folderName" else skill.name,
                style = MaterialTheme.typography.titleMedium.copy(fontFamily = MonoFontFamily, fontWeight = FontWeight.Bold),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            if (skill.isBuiltIn) {
                Surface(shape = RoundedCornerShape(50), color = MaterialTheme.colorScheme.surfaceVariant) {
                    Row(modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Icon(Icons.Rounded.Lock, contentDescription = null, modifier = Modifier.size(13.dp))
                        Text("Read-only", style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        }

        Text(skill.description, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)

        Text("Files", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
            border = BorderStroke(1.dp, sem.hairline)
        ) {
            Column {
                entries.forEach { entry ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onOpenEntry(entry) }
                            .heightIn(min = 52.dp)
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = if (entry.isFolder) Icons.Rounded.Folder else Icons.Rounded.Description,
                            contentDescription = null,
                            tint = if (entry.isFolder) sem.ochreInk else sem.accentCyan
                        )
                        Text(
                            entry.name,
                            style = MaterialTheme.typography.bodyMedium.copy(fontFamily = MonoFontFamily),
                            modifier = Modifier.weight(1f)
                        )
                        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            Button(
                onClick = onUseInChat,
                modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                shape = RoundedCornerShape(14.dp)
            ) {
                Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Use in Chat")
            }
            if (skill.isBuiltIn) {
                OutlinedButton(
                    onClick = onClone,
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Clone & Edit")
                }
            } else {
                OutlinedButton(
                    onClick = onEdit,
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Edit")
                }
                IconButton(onClick = onDelete) {
                    Icon(AuraIcons.Trash, contentDescription = "Delete skill", tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(19.dp))
                }
            }
        }
        Text(
            text = "Author: ${skill.author} • Category: ${skill.category}",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun SkillFileViewer(title: String, content: String, onBack: () -> Unit, onOpenPlain: () -> Unit) {
    val sem = AuraThemeTokens.semantic
    Column(
        modifier = Modifier
            .fillMaxSize()
            .widthIn(max = 740.dp)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
            }
            Text(title, style = MaterialTheme.typography.titleMedium.copy(fontFamily = MonoFontFamily, fontWeight = FontWeight.Bold), modifier = Modifier.weight(1f))
            TextButton(onClick = onOpenPlain) { Text("Plain Window") }
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .clip(RoundedCornerShape(16.dp))
                .background(sem.codeSurface)
                .border(1.dp, sem.hairline, RoundedCornerShape(16.dp))
                .verticalScroll(rememberScrollState())
                .padding(14.dp)
        ) {
            Text(
                text = content,
                style = MaterialTheme.typography.bodySmall.copy(fontFamily = MonoFontFamily, lineHeight = 19.sp),
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

private fun skillVisual(category: String, sem: com.example.ui.theme.AuraSemanticColors, primary: Color): Pair<ImageVector, Color> =
    when (category.lowercase()) {
        "limitless" -> Icons.Rounded.AutoAwesome to sem.accentCyan
        "forensics" -> AuraIcons.Terminal to sem.ochreInk
        "security" -> AuraIcons.Shield to sem.sageInk
        "protection" -> Icons.Rounded.Security to sem.coralGlow
        "privacy" -> Icons.Rounded.Lock to sem.sageInk
        "strategy" -> Icons.Rounded.Psychology to primary
        "finance" -> Icons.Rounded.DataObject to sem.ochreInk
        "indic" -> AuraIcons.Globe to sem.accentCyan
        "dev" -> Icons.Rounded.Code to primary
        "data" -> Icons.Rounded.DataObject to sem.accentCyan
        "research" -> AuraIcons.DeepSolve to primary
        "design" -> Icons.Rounded.Palette to sem.coralGlow
        "meta" -> AuraIcons.Skills to sem.sageInk
        else -> AuraIcons.SparkTools to sem.accentCyan
    }
