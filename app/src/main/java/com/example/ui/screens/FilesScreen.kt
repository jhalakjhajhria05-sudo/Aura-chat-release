package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.NavigateBefore
import androidx.compose.material.icons.automirrored.outlined.NavigateNext
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AutoFixHigh
import androidx.compose.material.icons.outlined.CreateNewFolder
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.OpenInNew
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Slideshow
import androidx.compose.material.icons.outlined.TableChart
import androidx.compose.material.icons.outlined.UploadFile
import androidx.compose.foundation.horizontalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.DocumentTextExtractor
import com.example.core.LocalWorkspaceManager
import com.example.core.WorkspaceFile
import com.example.ui.FileViewerState
import com.example.ui.theme.AuraThemeTokens
import com.example.ui.theme.MonoFontFamily

@Composable
fun FilesScreen(
    currentFolder: String,
    searchQuery: String,
    files: List<WorkspaceFile>,
    openFile: FileViewerState?,
    onSearchChange: (String) -> Unit,
    onNavigateUp: () -> Unit,
    onOpenEntry: (WorkspaceFile) -> Unit,
    onCloseFile: () -> Unit,
    onSetEditing: (Boolean) -> Unit,
    onEditContent: (String) -> Unit,
    onSaveFile: () -> Unit,
    onCreateItem: (String, Boolean, String) -> Unit,
    onImportDocuments: (List<Uri>) -> Unit,
    onAskAboutFolder: (String) -> Unit,
    onAskAboutFile: (String) -> Unit,
    onOpenFileExternally: (String) -> Unit,
    onSelectPdfPage: (Int) -> Unit,
    onTogglePdfTextMode: () -> Unit,
    onShareFile: (String) -> Unit = {},
    onDeleteFile: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val sem = AuraThemeTokens.semantic
    var showCreateDialog by remember { mutableStateOf<Boolean?>(null) } // true=folder, false=file
    var activeFilter by remember { mutableStateOf("All") }

    val documentPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        if (uris.isNotEmpty()) {
            onImportDocuments(uris)
        }
    }

    val launchDocumentPicker = {
        documentPickerLauncher.launch(DocumentTextExtractor.SUPPORTED_PICKER_MIMES)
    }

    if (openFile != null) {
        BackHandler { onCloseFile() }
        FileViewerPane(
            file = openFile,
            onBack = onCloseFile,
            onSetEditing = onSetEditing,
            onEditContent = onEditContent,
            onSave = onSaveFile,
            onAskAura = { onAskAboutFile(openFile.relativePath) },
            onOpenExternal = { onOpenFileExternally(openFile.relativePath) },
            onShare = { onShareFile(openFile.relativePath) },
            onDelete = { onDeleteFile(openFile.relativePath) },
            onSelectPdfPage = onSelectPdfPage,
            onTogglePdfTextMode = onTogglePdfTextMode,
            modifier = modifier
        )
        return
    }

    val isExportsScope = currentFolder == "exports" || currentFolder.startsWith("exports/")
    val isImportsScope = currentFolder == "imports" || currentFolder.startsWith("imports/")

    val filteredFiles = remember(files, activeFilter) {
        when (activeFilter) {
            "Decks" -> files.filter { entry ->
                val ext = entry.name.substringAfterLast('.', "").lowercase()
                !entry.isDirectory && ext in setOf("pptx", "ppt", "pdf", "docx", "csv", "xlsx")
            }
            "Media" -> files.filter { entry ->
                val ext = entry.name.substringAfterLast('.', "").lowercase()
                !entry.isDirectory && ext in setOf("jpg", "jpeg", "png", "webp", "heic", "heif", "avif", "bmp", "gif")
            }
            "Notes" -> files.filter { entry ->
                val ext = entry.name.substringAfterLast('.', "").lowercase()
                !entry.isDirectory && ext in setOf("md", "txt", "json", "kt", "py", "js", "html", "xml", "yaml", "yml", "log")
            }
            else -> files
        }
    }

    BackHandler { onNavigateUp() }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp)
                .padding(horizontal = 20.dp, vertical = 18.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    IconButton(
                        onClick = onNavigateUp,
                        modifier = Modifier.testTag("files_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                            contentDescription = "Back"
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = when {
                                isExportsScope -> "Export Files"
                                isImportsScope -> "Import Files"
                                else -> "Files"
                            },
                            style = MaterialTheme.typography.displaySmall,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = when {
                                isExportsScope -> "Files generated for you by Aura AI"
                                isImportsScope -> "Files imported from your phone"
                                else -> currentFolder
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                if (isImportsScope) {
                    Row {
                        IconButton(
                            onClick = launchDocumentPicker,
                            modifier = Modifier.testTag("import_documents_button")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.UploadFile,
                                contentDescription = "Import files from phone",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(12.dp))

            if (isImportsScope) {
                // Prominent zero-permission phone importer card (shown in Import Files view)
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(onClick = launchDocumentPicker)
                        .testTag("import_banner_card"),
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.UploadFile,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(22.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Add PDF, PPTX, DOCX or Notes from Phone",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            Text(
                                text = "Auto-indexed so Aura can search & answer from your imported files",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                            )
                        }
                    }
                }

                Spacer(Modifier.height(12.dp))
            }

            OutlinedTextField(
                value = searchQuery,
                onValueChange = onSearchChange,
                placeholder = {
                    Text(
                        "Search PDFs, PPTs, DOCX, notes & inside text…",
                        style = MaterialTheme.typography.bodyMedium
                    )
                },
                leadingIcon = {
                    Icon(Icons.Outlined.Search, contentDescription = "Search files")
                },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("workspace_search_input"),
                shape = MaterialTheme.shapes.medium,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                    unfocusedBorderColor = sem.hairline,
                    focusedContainerColor = MaterialTheme.colorScheme.surface,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surface
                )
            )

            Spacer(Modifier.height(8.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf("All", "Decks", "Media", "Notes").forEach { label ->
                    val selected = activeFilter == label
                    FilterChip(
                        selected = selected,
                        onClick = { activeFilter = label },
                        label = { Text(label) },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("files_filter_${label.lowercase()}"),
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    )
                }
            }

            Spacer(Modifier.height(4.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                if (searchQuery.isBlank() && currentFolder != "exports" && currentFolder != "imports") {
                    TextButton(
                        onClick = onNavigateUp,
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Back")
                    }
                } else {
                    Text(
                        text = if (searchQuery.isBlank()) "${filteredFiles.size} file(s)" else "${filteredFiles.size} search match(es)",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                TextButton(
                    onClick = { onAskAboutFolder(currentFolder) },
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("ask_about_folder_button")
                ) {
                    Icon(Icons.Outlined.AutoFixHigh, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Ask Aura")
                }
            }

            Spacer(Modifier.height(6.dp))

            if (filteredFiles.isEmpty()) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, sem.hairline)
                ) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Folder,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(28.dp)
                        )
                        Text(
                            text = when {
                                searchQuery.isNotBlank() -> "No matching files found"
                                isExportsScope -> "No exported files yet"
                                else -> "No imported files yet"
                            },
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            text = if (isExportsScope) {
                                "Files created by Aura (PDF, PPTX, DOCX, CSV) will appear here."
                            } else {
                                "Import PDFs, PPTX, DOCX, or text files from your phone to chat with them."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (isImportsScope) {
                            Spacer(Modifier.height(2.dp))
                            Button(
                                onClick = launchDocumentPicker,
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("empty_state_import_button"),
                                shape = MaterialTheme.shapes.small
                            ) {
                                Icon(Icons.Outlined.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Import from Phone")
                            }
                        }
                    }
                }
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(bottom = 20.dp)
                ) {
                    items(filteredFiles, key = { it.relativePath }) { entry ->
                        val ext = entry.name.substringAfterLast('.', "").lowercase()
                        val isImgEntry = !entry.isDirectory && ext in setOf("jpg", "jpeg", "png", "webp", "heic", "heif", "avif", "bmp", "gif")
                        val badge = when {
                            entry.isDirectory -> null
                            isImgEntry -> "IMG"
                            else -> DocumentTextExtractor.documentBadge(entry.name)
                        }
                        val icon = when (badge) {
                            null -> Icons.Outlined.Folder
                            "IMG" -> Icons.Outlined.Image
                            "PDF" -> Icons.Outlined.PictureAsPdf
                            "PPT" -> Icons.Outlined.Slideshow
                            "XLS", "CSV" -> Icons.Outlined.TableChart
                            else -> Icons.Outlined.Description
                        }
                        val iconTint = when (badge) {
                            null -> MaterialTheme.colorScheme.primary
                            "IMG" -> sem.accentCyan
                            "PDF" -> sem.terracottaInk
                            "PPT" -> sem.ochreInk
                            "DOC" -> MaterialTheme.colorScheme.primary
                            "XLS", "CSV" -> sem.sageInk
                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                        }

                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onOpenEntry(entry) }
                                .testTag("file_row_${entry.name}"),
                            shape = MaterialTheme.shapes.medium,
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, sem.hairline)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Icon(
                                    imageVector = icon,
                                    contentDescription = if (entry.isDirectory) "Folder" else "$badge file",
                                    tint = iconTint,
                                    modifier = Modifier.size(22.dp)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = if (searchQuery.isBlank()) entry.name else entry.relativePath,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    val sub = entry.matchedSnippet
                                        ?: if (entry.isDirectory) "Folder" else LocalWorkspaceManager.formatBytes(entry.sizeBytes)
                                    Text(
                                        text = sub,
                                        style = if (entry.matchedSnippet != null)
                                            MaterialTheme.typography.bodySmall.copy(fontFamily = MonoFontFamily)
                                        else MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                if (badge != null) {
                                    Surface(
                                        shape = RoundedCornerShape(6.dp),
                                        color = MaterialTheme.colorScheme.surfaceVariant,
                                        border = BorderStroke(1.dp, sem.hairline)
                                    ) {
                                        Text(
                                            text = badge,
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                            color = iconTint,
                                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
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

    if (showCreateDialog != null) {
        val isFolder = showCreateDialog == true
        var name by remember { mutableStateOf("") }
        var body by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showCreateDialog = null },
            containerColor = MaterialTheme.colorScheme.surface,
            title = {
                Text(
                    if (isFolder) "New Folder" else "New File",
                    style = MaterialTheme.typography.headlineMedium
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text(if (isFolder) "Folder name" else "File name (e.g. memo.txt)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (!isFolder) {
                        OutlinedTextField(
                            value = body,
                            onValueChange = { body = it },
                            label = { Text("Content") },
                            minLines = 3,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onCreateItem(name, isFolder, body)
                        showCreateDialog = null
                    },
                    enabled = name.isNotBlank()
                ) {
                    Text("Create")
                }
            },
            dismissButton = {
                TextButton(onClick = { showCreateDialog = null }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun FileViewerPane(
    file: FileViewerState,
    onBack: () -> Unit,
    onSetEditing: (Boolean) -> Unit,
    onEditContent: (String) -> Unit,
    onSave: () -> Unit,
    onAskAura: () -> Unit,
    onOpenExternal: () -> Unit,
    onShare: () -> Unit,
    onDelete: () -> Unit,
    onSelectPdfPage: (Int) -> Unit,
    onTogglePdfTextMode: () -> Unit,
    modifier: Modifier = Modifier
) {
    val sem = AuraThemeTokens.semantic
    var showDeleteConfirm by remember(file.relativePath) { mutableStateOf(false) }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("Delete file?") },
            text = {
                Text("Remove ${file.relativePath.substringAfterLast('/')} from your local Aura workspace? This cannot be undone.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteConfirm = false
                        onDelete()
                    },
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("confirm_delete_file_button")
                ) {
                    Text("Delete")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showDeleteConfirm = false },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text("Cancel")
                }
            }
        )
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp, vertical = 14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back to workspace")
                }
                Text(
                    text = file.relativePath,
                    style = MaterialTheme.typography.titleMedium.copy(fontFamily = MonoFontFamily),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (file.isEditing) {
                    Button(
                        onClick = onSave,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("save_file_button"),
                        shape = MaterialTheme.shapes.small
                    ) {
                        Icon(Icons.Outlined.Save, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Save")
                    }
                } else {
                    if (file.isEditable) {
                        OutlinedButton(
                            onClick = { onSetEditing(true) },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("edit_file_button"),
                            shape = MaterialTheme.shapes.small
                        ) {
                            Icon(Icons.Outlined.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Edit")
                        }
                    }
                    IconButton(
                        onClick = { showDeleteConfirm = true },
                        modifier = Modifier.testTag("viewer_delete_file_button")
                    ) {
                        Icon(
                            Icons.Outlined.Delete,
                            contentDescription = "Delete file",
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }
        }

        if (!file.isEditing) {
            Spacer(Modifier.height(6.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (!file.isImage) {
                    Button(
                        onClick = onAskAura,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("viewer_ask_aura_button"),
                        shape = MaterialTheme.shapes.small
                    ) {
                        Icon(Icons.Outlined.AutoFixHigh, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Ask Aura")
                    }
                }
                OutlinedButton(
                    onClick = onOpenExternal,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("viewer_open_external_button"),
                    shape = MaterialTheme.shapes.small
                ) {
                    Icon(Icons.Outlined.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Open")
                }
                OutlinedButton(
                    onClick = onShare,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("viewer_share_file_button"),
                    shape = MaterialTheme.shapes.small
                ) {
                    Icon(Icons.Outlined.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Share")
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        if (file.isEditing) {
            OutlinedTextField(
                value = file.content,
                onValueChange = onEditContent,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                textStyle = MaterialTheme.typography.bodyMedium.copy(
                    fontFamily = MonoFontFamily,
                    fontSize = 13.sp,
                    lineHeight = 20.sp
                ),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                    unfocusedBorderColor = sem.hairline,
                    focusedContainerColor = MaterialTheme.colorScheme.surface,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surface
                )
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = "Saving records a before/after diff and backup snapshot for one-tap Undo.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else if (file.isImage && file.imageBitmap != null) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, sem.hairline)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(12.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Image(
                        bitmap = file.imageBitmap.asImageBitmap(),
                        contentDescription = file.relativePath.substringAfterLast('/'),
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            Text(
                text = file.content,
                style = MaterialTheme.typography.bodySmall.copy(fontFamily = MonoFontFamily),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else if (file.isPdf && !file.showPdfTextFallback && file.pdfPreviewBitmap != null) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, sem.hairline)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(10.dp),
                    contentAlignment = Alignment.TopCenter
                ) {
                    Image(
                        bitmap = file.pdfPreviewBitmap.asImageBitmap(),
                        contentDescription = "PDF page ${file.currentPdfPage + 1}",
                        contentScale = ContentScale.FillWidth,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = { onSelectPdfPage(file.currentPdfPage - 1) },
                        enabled = file.currentPdfPage > 0,
                        modifier = Modifier.testTag("pdf_prev_page_button")
                    ) {
                        Icon(Icons.AutoMirrored.Outlined.NavigateBefore, contentDescription = "Previous page")
                    }
                    Text(
                        text = "Page ${file.currentPdfPage + 1} / ${file.pdfPageCount}",
                        style = MaterialTheme.typography.labelLarge
                    )
                    IconButton(
                        onClick = { onSelectPdfPage(file.currentPdfPage + 1) },
                        enabled = file.currentPdfPage < file.pdfPageCount - 1,
                        modifier = Modifier.testTag("pdf_next_page_button")
                    ) {
                        Icon(Icons.AutoMirrored.Outlined.NavigateNext, contentDescription = "Next page")
                    }
                }
                TextButton(
                    onClick = onTogglePdfTextMode,
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text("Extracted Text")
                }
            }
        } else {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, sem.hairline)
            ) {
                Text(
                    text = file.content.ifEmpty { "(empty file)" },
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontFamily = MonoFontFamily,
                        fontSize = 12.5.sp,
                        lineHeight = 20.sp
                    ),
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier
                        .verticalScroll(rememberScrollState())
                        .padding(16.dp)
                )
            }
            if (file.isPdf && file.pdfPreviewBitmap != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(
                        onClick = onTogglePdfTextMode,
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Text("View PDF Pages")
                    }
                }
            }
        }
    }
}
