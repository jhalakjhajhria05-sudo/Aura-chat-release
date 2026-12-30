package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Calculate
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DataObject
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.Notes
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material.icons.rounded.TravelExplore
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.SarvamToolCategory
import com.example.core.SarvamToolResult
import com.example.core.SarvamToolScope
import com.example.core.SarvamToolSpec
import com.example.core.SarvamToolsEngine
import com.example.ui.components.AuraIconBadge
import com.example.ui.components.SkyBackdrop
import com.example.ui.theme.AuraThemeTokens
import com.example.ui.theme.MonoFontFamily

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SarvamToolsScreen(
    isRunning: Boolean,
    lastResult: SarvamToolResult?,
    autoToolsEnabled: Boolean = true,
    onToggleAutoTools: () -> Unit = {},
    onOpenDrawer: () -> Unit,
    onRunTool: (toolId: String, input: String, targetLang: String?, mode: String?) -> Unit,
    onSpeakText: (text: String, localeTag: String, rate: Float, pitch: Float) -> Unit,
    onAskAgentWithTool: (prompt: String) -> Unit,
    onOpenPlainText: (title: String, content: String) -> Unit,
    onCopyText: (String) -> Unit,
    onClearResult: () -> Unit,
    onShowMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val sem = AuraThemeTokens.semantic
    var filterCategory by remember { mutableStateOf<SarvamToolCategory?>(null) }
    var selectedTool by remember { mutableStateOf<SarvamToolSpec?>(null) }
    var toolInput by remember { mutableStateOf("") }
    var selectedLang by remember { mutableStateOf("hi-IN") }
    var selectedMode by remember { mutableStateOf<String?>(null) }

    val filteredTools = remember(filterCategory) {
        if (filterCategory == null) SarvamToolsEngine.CATALOG
        else SarvamToolsEngine.CATALOG.filter { it.category == filterCategory }
    }

    SkyBackdrop(modifier = modifier.fillMaxSize()) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.TopCenter
        ) {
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
                        IconButton(onClick = onOpenDrawer) {
                            Icon(Icons.Rounded.Menu, contentDescription = "Open menu")
                        }
                        Column {
                            Text(
                                text = "105B-Inspired Tools",
                                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                            )
                            Text(
                                text = "Sarvam-105B-inspired • Runs on Gemini 3.5 Flash-Lite",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    OutlinedButton(
                        onClick = { onRunTool("sarvam_mcp_schema", "", null, "openai_tools") },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("export_mcp_schema_button"),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, sem.strongBorder)
                    ) {
                        Icon(Icons.Rounded.Code, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(5.dp))
                        Text("MCP JSON", style = MaterialTheme.typography.labelSmall)
                    }
                }

                // Autonomous Tool-Use Banner Toggle
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                    shape = RoundedCornerShape(16.dp),
                    color = if (autoToolsEnabled) {
                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.52f)
                    } else {
                        MaterialTheme.colorScheme.surface.copy(alpha = 0.88f)
                    },
                    border = BorderStroke(
                        1.dp,
                        if (autoToolsEnabled) sem.accentCyan.copy(alpha = 0.55f) else sem.hairline
                    )
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        AuraIconBadge(
                            icon = Icons.Rounded.AutoAwesome,
                            tint = if (autoToolsEnabled) sem.accentCyan else MaterialTheme.colorScheme.onSurfaceVariant,
                            size = 34.dp,
                            iconSize = 18.dp,
                            cornerRadius = 10.dp
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Auto-Use Tools When Needed",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = if (autoToolsEnabled) {
                                    "Model automatically invokes math, translate, doc parse, JSON & web tools during thinking"
                                } else {
                                    "Paused — tools only run when you launch them manually"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = autoToolsEnabled,
                            onCheckedChange = { onToggleAutoTools() },
                            modifier = Modifier.testTag("sarvam_auto_tools_switch")
                        )
                    }
                }

                // Category filter chips
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = filterCategory == null,
                        onClick = { filterCategory = null },
                        label = { Text("All (${SarvamToolsEngine.CATALOG.size})") },
                        modifier = Modifier.heightIn(min = 48.dp)
                    )
                    FilterChip(
                        selected = filterCategory == SarvamToolCategory.AGENTIC,
                        onClick = { filterCategory = SarvamToolCategory.AGENTIC },
                        label = { Text("Agentic (6)") },
                        modifier = Modifier.heightIn(min = 48.dp)
                    )
                    FilterChip(
                        selected = filterCategory == SarvamToolCategory.STANDARD,
                        onClick = { filterCategory = SarvamToolCategory.STANDARD },
                        label = { Text("Standard (4)") },
                        modifier = Modifier.heightIn(min = 48.dp)
                    )
                }

                LazyColumn(
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(filteredTools, key = { it.id }) { tool ->
                        val (iconVec, tint) = toolVisual(tool.id, sem, MaterialTheme.colorScheme.primary)
                        val isGated = tool.scope == SarvamToolScope.STATE_GATED
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(18.dp))
                                .clickable {
                                    onClearResult()
                                    selectedTool = tool
                                    toolInput = ""
                                    selectedMode = tool.modes.firstOrNull()
                                }
                                .testTag("sarvam_tool_card_${tool.id}"),
                            shape = RoundedCornerShape(18.dp),
                            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
                            border = BorderStroke(1.dp, sem.hairline)
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.Top,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                AuraIconBadge(
                                    icon = iconVec,
                                    tint = tint,
                                    size = 42.dp,
                                    iconSize = 21.dp,
                                    cornerRadius = 12.dp
                                )
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = tool.name,
                                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                            modifier = Modifier.weight(1f),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Surface(
                                            shape = RoundedCornerShape(6.dp),
                                            color = if (isGated) sem.ochreWash else sem.sageWash,
                                            border = BorderStroke(1.dp, if (isGated) sem.ochreBorder else sem.sageBorder)
                                        ) {
                                            Text(
                                                text = tool.scope.label,
                                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp),
                                                color = if (isGated) sem.ochreInk else sem.sageInk,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                    Text(
                                        text = "${tool.moduleBadge} · ${tool.category.label}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = tint
                                    )
                                    Text(
                                        text = tool.description,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }

                    // Show quick export result card if user tapped MCP JSON directly from header
                    if (selectedTool == null && lastResult != null) {
                        item {
                            SarvamResultCard(
                                result = lastResult,
                                onCopy = { onCopyText(lastResult.output) },
                                onOpenPlainText = { onOpenPlainText(lastResult.title, lastResult.output) },
                                onSpeak = { onSpeakText(lastResult.output, "en-IN", 1.0f, 1.0f) }
                            )
                        }
                    }
                    item { Spacer(Modifier.height(16.dp)) }
                }
            }
        }
    }

    // Tool Runner Bottom Sheet
    selectedTool?.let { tool ->
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        val (iconVec, tint) = toolVisual(tool.id, sem, MaterialTheme.colorScheme.primary)
        ModalBottomSheet(
            onDismissRequest = { selectedTool = null },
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
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    AuraIconBadge(
                        icon = iconVec,
                        tint = tint,
                        size = 42.dp,
                        iconSize = 21.dp,
                        cornerRadius = 12.dp
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(tool.name, style = MaterialTheme.typography.titleLarge)
                        Text(
                            "${tool.moduleBadge} • ${tool.scope.label} • ${tool.category.label}",
                            style = MaterialTheme.typography.labelSmall,
                            color = tint
                        )
                    }
                    IconButton(onClick = { selectedTool = null }) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close tool runner")
                    }
                }

                Text(
                    text = tool.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                if (tool.supportsLanguage) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("Indic Language", style = MaterialTheme.typography.labelMedium)
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            SarvamToolsEngine.INDIC_LANGUAGES.forEach { lang ->
                                FilterChip(
                                    selected = selectedLang == lang.code,
                                    onClick = { selectedLang = lang.code },
                                    label = { Text(lang.name, maxLines = 1) },
                                    modifier = Modifier.heightIn(min = 48.dp)
                                )
                            }
                        }
                    }
                }

                if (tool.modes.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("Mode", style = MaterialTheme.typography.labelMedium)
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            tool.modes.forEach { m ->
                                FilterChip(
                                    selected = (selectedMode ?: tool.modes.first()) == m,
                                    onClick = { selectedMode = m },
                                    label = { Text(m.replace('_', ' ')) },
                                    modifier = Modifier.heightIn(min = 48.dp)
                                )
                            }
                        }
                    }
                }

                OutlinedTextField(
                    value = toolInput,
                    onValueChange = { toolInput = it },
                    label = { Text("Input") },
                    placeholder = { Text(tool.inputHint) },
                    minLines = 2,
                    maxLines = 6,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("sarvam_tool_input")
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = {
                            onRunTool(
                                tool.id,
                                toolInput,
                                if (tool.supportsLanguage) selectedLang else null,
                                selectedMode ?: tool.modes.firstOrNull()
                            )
                        },
                        enabled = !isRunning,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("sarvam_run_tool_button"),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        if (isRunning) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                                color = Color.White
                            )
                            Spacer(Modifier.width(8.dp))
                            Text("Running…")
                        } else {
                            Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Run Tool")
                        }
                    }

                    OutlinedButton(
                        onClick = {
                            val prompt = buildString {
                                append("Use sarvam_tool '${tool.id}'")
                                if (tool.supportsLanguage) append(" (target_lang=$selectedLang)")
                                val m = selectedMode ?: tool.modes.firstOrNull()
                                if (!m.isNullOrBlank()) append(" [mode=$m]")
                                if (toolInput.isNotBlank()) append(" on: $toolInput")
                            }
                            selectedTool = null
                            onAskAgentWithTool(prompt)
                        },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("sarvam_ask_agent_button"),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Ask Agent")
                    }
                }

                if (lastResult != null && lastResult.toolId == tool.id) {
                    SarvamResultCard(
                        result = lastResult,
                        onCopy = { onCopyText(lastResult.output) },
                        onOpenPlainText = { onOpenPlainText(lastResult.title, lastResult.output) },
                        onSpeak = {
                            onSpeakText(
                                lastResult.output,
                                if (tool.supportsLanguage) selectedLang else "en-IN",
                                1.0f,
                                1.0f
                            )
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun SarvamResultCard(
    result: SarvamToolResult,
    onCopy: () -> Unit,
    onOpenPlainText: () -> Unit,
    onSpeak: () -> Unit
) {
    val sem = AuraThemeTokens.semantic
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = if (result.success) sem.codeSurface else sem.terracottaWash,
        border = BorderStroke(1.dp, if (result.success) sem.accentCyan.copy(alpha = 0.35f) else sem.terracottaBorder)
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = result.title,
                        style = MaterialTheme.typography.labelLarge,
                        color = if (result.success) MaterialTheme.colorScheme.onSurface else sem.terracottaInk
                    )
                    if (result.metaLine.isNotBlank()) {
                        Text(
                            text = "${result.metaLine} · ${result.latencyMs}ms",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
            Text(
                text = result.output,
                style = MaterialTheme.typography.bodySmall.copy(
                    fontFamily = MonoFontFamily,
                    fontSize = 11.5.sp,
                    lineHeight = 17.sp
                ),
                color = MaterialTheme.colorScheme.onSurface
            )
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                TextButton(onClick = onCopy, modifier = Modifier.heightIn(min = 48.dp)) {
                    Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Copy")
                }
                TextButton(onClick = onOpenPlainText, modifier = Modifier.heightIn(min = 48.dp)) {
                    Icon(Icons.Rounded.Notes, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Plain Window")
                }
                TextButton(onClick = onSpeak, modifier = Modifier.heightIn(min = 48.dp)) {
                    Icon(Icons.Rounded.VolumeUp, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Speak")
                }
            }
        }
    }
}

private fun toolVisual(
    id: String,
    sem: com.example.ui.theme.AuraSemanticColors,
    primary: Color
): Pair<ImageVector, Color> = when (id) {
    "sarvam_math_solver" -> Icons.Rounded.Calculate to sem.accentCyan
    "sarvam_browse_fetch" -> Icons.Rounded.TravelExplore to primary
    "sarvam_json_validator" -> Icons.Rounded.DataObject to sem.ochreInk
    "sarvam_state_gate" -> Icons.Rounded.Security to sem.sageInk
    "sarvam_reasoning_mode" -> Icons.Rounded.Psychology to primary
    "sarvam_mcp_schema" -> Icons.Rounded.Code to sem.accentCyan
    "sarvam_translate" -> Icons.Rounded.Translate to primary
    "sarvam_transliterate" -> Icons.Rounded.Language to sem.accentCyan
    "sarvam_lang_id" -> Icons.Rounded.AutoAwesome to sem.sageInk
    "sarvam_doc_intel" -> Icons.Rounded.Description to sem.ochreInk
    else -> Icons.Rounded.AutoAwesome to primary
}
