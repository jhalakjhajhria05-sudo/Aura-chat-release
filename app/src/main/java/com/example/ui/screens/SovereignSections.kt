package com.example.ui.screens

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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.DiffLineKind
import com.example.core.DocumentExportEngine
import com.example.core.EgressEntry
import com.example.core.EgressSummary
import com.example.core.ExportedDocument
import com.example.core.LocalUsageMetrics
import com.example.core.ResponseDiffEngine
import com.example.data.ChatMessageUiModel
import com.example.data.ChatThreadSummary
import com.example.ui.components.SkyGlassCard
import com.example.ui.theme.AuraThemeTokens
import com.example.ui.theme.MonoFontFamily
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun FirewallSection(
    summary: EgressSummary,
    entries: List<EgressEntry>,
    onToggleAirGap: (Boolean) -> Unit,
    onExportCsv: () -> Unit,
    onClearLedger: () -> Unit,
    modifier: Modifier = Modifier
) {
    val sem = AuraThemeTokens.semantic
    val timeFmt = remember { SimpleDateFormat("MMM d · HH:mm:ss", Locale.getDefault()) }

    LazyColumn(
        modifier = modifier,
        contentPadding = PaddingValues(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SkyGlassCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(9.dp)
                                        .clip(CircleShape)
                                        .background(if (summary.airGapEnabled) sem.terracottaInk else sem.sageInk)
                                )
                                Text(
                                    text = if (summary.airGapEnabled) "AIR-GAP LOCKED" else "Egress Monitor Live",
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = if (summary.airGapEnabled) sem.terracottaInk else MaterialTheme.colorScheme.onSurface
                                )
                            }
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = if (summary.airGapEnabled) {
                                    "Hard kill-switch ON. AI, Web & Connector requests are blocked locally."
                                } else {
                                    "Every outbound AI, Web & Connector call is hashed (SHA-256) and logged locally."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Switch(
                            checked = summary.airGapEnabled,
                            onCheckedChange = onToggleAirGap,
                            modifier = Modifier.testTag("air_gap_toggle"),
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = MaterialTheme.colorScheme.surface,
                                checkedTrackColor = sem.terracottaInk
                            )
                        )
                    }

                    HorizontalDivider(color = sem.hairline)

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        SovereignMiniStat(
                            label = "Sent",
                            value = "${summary.totalRequests}",
                            modifier = Modifier.weight(1f)
                        )
                        SovereignMiniStat(
                            label = "Blocked",
                            value = "${summary.blockedCount}",
                            accent = summary.blockedCount > 0,
                            modifier = Modifier.weight(1f)
                        )
                        SovereignMiniStat(
                            label = "Bytes Out",
                            value = formatBytesCompact(summary.totalBytes),
                            modifier = Modifier.weight(1f)
                        )
                        SovereignMiniStat(
                            label = "PII Masked",
                            value = "${summary.totalRedacted}",
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = onExportCsv,
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("firewall_export_csv_button"),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.onSurface,
                                contentColor = MaterialTheme.colorScheme.surface
                            )
                        ) {
                            Text("Export Audit CSV", maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        OutlinedButton(
                            onClick = onClearLedger,
                            enabled = entries.isNotEmpty(),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("firewall_clear_button")
                        ) {
                            Text("Clear")
                        }
                    }
                }
            }
        }

        if (entries.isEmpty()) {
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.8f),
                    border = BorderStroke(1.dp, sem.hairline)
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "Zero outbound packets recorded",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
                        )
                        Text(
                            text = "This ledger stays strictly inside noBackupFilesDir on your phone. Send a chat message, run web search, or call a connector to see live byte sizes and SHA-256 hashes here.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        } else {
            items(entries, key = { it.id }) { entry ->
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, if (entry.blocked) sem.terracottaBorder else sem.hairline)
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = entry.service,
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(Modifier.width(8.dp))
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = if (entry.blocked) sem.terracottaWash else sem.sageWash
                            ) {
                                Text(
                                    text = if (entry.blocked) "BLOCKED" else "SENT",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 10.sp
                                    ),
                                    color = if (entry.blocked) sem.terracottaInk else sem.sageInk,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }

                        Text(
                            text = "${entry.host} · ${timeFmt.format(Date(entry.timestamp))}",
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )

                        Text(
                            text = entry.preview,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = "${formatBytesCompact(entry.bytesSent.toLong())} · ~${entry.estimatedTokens} tok",
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (entry.redactedCount > 0) {
                                Text(
                                    text = "${entry.redactedCount} PII masked",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                                    color = sem.sageInk
                                )
                            }
                            Spacer(Modifier.weight(1f))
                            Text(
                                text = "sha:${entry.sha256.take(10)}",
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun DiffSection(
    assistantMessages: List<ChatMessageUiModel>,
    modifier: Modifier = Modifier
) {
    val sem = AuraThemeTokens.semantic
    var textA by remember { mutableStateOf("") }
    var textB by remember { mutableStateOf("") }
    var seeded by remember { mutableStateOf(false) }

    LaunchedEffect(assistantMessages.size) {
        if (!seeded && assistantMessages.size >= 2) {
            textA = assistantMessages[assistantMessages.lastIndex - 1].content
            textB = assistantMessages.last().content
            seeded = true
        } else if (!seeded && assistantMessages.size == 1) {
            textA = assistantMessages.first().content
            textB = assistantMessages.first().content
            seeded = true
        }
    }

    val diff = remember(textA, textB) {
        ResponseDiffEngine.compare(textA, textB)
    }

    LazyColumn(
        modifier = modifier,
        contentPadding = PaddingValues(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SkyGlassCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Response & Number-Drift Diff",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold)
                    )
                    Text(
                        text = "100% on-device Git-style comparison. Instantly catch dropped facts or silently changed numbers between two AI replies or drafts.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    if (assistantMessages.isNotEmpty()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            TextButton(
                                onClick = {
                                    if (assistantMessages.size >= 2) {
                                        textA = assistantMessages[assistantMessages.lastIndex - 1].content
                                        textB = assistantMessages.last().content
                                    } else {
                                        textA = assistantMessages.last().content
                                    }
                                },
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) {
                                Text("Load Last 2 Replies")
                            }
                            TextButton(
                                onClick = {
                                    val tmp = textA
                                    textA = textB
                                    textB = tmp
                                },
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) {
                                Text("Swap A ↔ B")
                            }
                            TextButton(
                                onClick = {
                                    textA = ""
                                    textB = ""
                                },
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) {
                                Text("Clear")
                            }
                        }
                    }

                    OutlinedTextField(
                        value = textA,
                        onValueChange = { textA = it },
                        label = { Text("Version A (Original)") },
                        minLines = 3,
                        maxLines = 5,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("diff_input_a")
                    )

                    OutlinedTextField(
                        value = textB,
                        onValueChange = { textB = it },
                        label = { Text("Version B (Revised)") },
                        minLines = 3,
                        maxLines = 5,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("diff_input_b")
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        SovereignMiniStat("Similarity", "${diff.similarityPercent}%", modifier = Modifier.weight(1f))
                        SovereignMiniStat("Added", "+${diff.addedCount}", modifier = Modifier.weight(1f))
                        SovereignMiniStat("Removed", "-${diff.removedCount}", accent = diff.removedCount > 0, modifier = Modifier.weight(1f))
                        SovereignMiniStat(
                            "Word Δ",
                            if (diff.wordDelta >= 0) "+${diff.wordDelta}" else "${diff.wordDelta}",
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        if (diff.numberDrift.hasDrift) {
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.medium,
                    color = sem.ochreWash,
                    border = BorderStroke(1.dp, sem.ochreBorder)
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "Numeric Drift Detected",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = sem.ochreInk
                        )
                        if (diff.numberDrift.removedNumbers.isNotEmpty()) {
                            Text(
                                text = "Dropped in B: ${diff.numberDrift.removedNumbers.joinToString(", ")}",
                                style = MaterialTheme.typography.bodySmall.copy(fontFamily = MonoFontFamily),
                                color = sem.terracottaInk
                            )
                        }
                        if (diff.numberDrift.addedNumbers.isNotEmpty()) {
                            Text(
                                text = "New in B: ${diff.numberDrift.addedNumbers.joinToString(", ")}",
                                style = MaterialTheme.typography.bodySmall.copy(fontFamily = MonoFontFamily),
                                color = sem.sageInk
                            )
                        }
                    }
                }
            }
        }

        if (textA.isNotBlank() || textB.isNotBlank()) {
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, sem.hairline)
                ) {
                    Column(modifier = Modifier.padding(vertical = 8.dp)) {
                        Text(
                            text = "UNIFIED DIFF (${diff.lines.size} lines)",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = MonoFontFamily,
                                fontWeight = FontWeight.SemiBold
                            ),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                        )
                        diff.lines.take(180).forEach { line ->
                            val bg = when (line.kind) {
                                DiffLineKind.ADDED -> sem.sageWash.copy(alpha = 0.65f)
                                DiffLineKind.REMOVED -> sem.terracottaWash.copy(alpha = 0.65f)
                                DiffLineKind.SAME -> MaterialTheme.colorScheme.surface
                            }
                            val fg = when (line.kind) {
                                DiffLineKind.ADDED -> sem.sageInk
                                DiffLineKind.REMOVED -> sem.terracottaInk
                                DiffLineKind.SAME -> MaterialTheme.colorScheme.onSurfaceVariant
                            }
                            val prefix = when (line.kind) {
                                DiffLineKind.ADDED -> "+"
                                DiffLineKind.REMOVED -> "-"
                                DiffLineKind.SAME -> " "
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(bg)
                                    .padding(horizontal = 10.dp, vertical = 2.dp),
                                verticalAlignment = Alignment.Top
                            ) {
                                Text(
                                    text = "$prefix ${line.lineNoA ?: line.lineNoB ?: " "}",
                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                                    color = fg,
                                    modifier = Modifier.width(38.dp)
                                )
                                Text(
                                    text = line.text.ifEmpty { " " },
                                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = MonoFontFamily),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ExportSection(
    threads: List<ChatThreadSummary>,
    metrics: LocalUsageMetrics,
    lastExport: ExportedDocument?,
    isExporting: Boolean,
    onExportThread: (threadId: Long, format: String) -> Unit,
    modifier: Modifier = Modifier
) {
    val sem = AuraThemeTokens.semantic
    val context = LocalContext.current
    var selectedThreadId by remember(threads) {
        mutableStateOf(threads.firstOrNull()?.id)
    }

    LazyColumn(
        modifier = modifier,
        contentPadding = PaddingValues(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SkyGlassCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Sovereign Data Portability",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold)
                    )
                    Text(
                        text = "No slow cloud Takeout requests. Export any conversation straight into real openable PDF, Markdown, JSON, or TXT files stored on your phone.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        SovereignMiniStat("Threads", "${metrics.threadCount}", modifier = Modifier.weight(1f))
                        SovereignMiniStat("Messages", "${metrics.messageCount}", modifier = Modifier.weight(1f))
                        SovereignMiniStat("Words", "${metrics.totalWords}", modifier = Modifier.weight(1f))
                        SovereignMiniStat(
                            "Avg ms",
                            if (metrics.avgLatencyMs > 0) "${metrics.avgLatencyMs}" else "-",
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        SovereignMiniStat("Est. Tokens", "${metrics.estimatedTokens}", modifier = Modifier.weight(1f))
                        SovereignMiniStat("Egress Out", formatBytesCompact(metrics.egressBytesSent), modifier = Modifier.weight(1f))
                        SovereignMiniStat("PII Shielded", "${metrics.piiRedactedTotal}", modifier = Modifier.weight(1f))
                    }
                }
            }
        }

        if (lastExport != null) {
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.medium,
                    color = sem.sageWash,
                    border = BorderStroke(1.dp, sem.sageBorder)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Saved ${lastExport.format.uppercase()} locally",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                color = sem.sageInk
                            )
                            Text(
                                text = "${lastExport.relativePath} · ${formatBytesCompact(lastExport.sizeBytes)}",
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Button(
                            onClick = { DocumentExportEngine.openExportedFile(context, lastExport) },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("export_open_last_button")
                        ) {
                            Text("Open")
                        }
                    }
                }
            }
        }

        item {
            Text(
                text = "SELECT CONVERSATION TO EXPORT",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 0.8.sp
                ),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 4.dp)
            )
        }

        if (threads.isEmpty()) {
            item {
                Text(
                    text = "No conversations saved yet.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 4.dp)
                )
            }
        } else {
            items(threads.take(20), key = { it.id }) { thread ->
                val isSelected = thread.id == selectedThreadId
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(MaterialTheme.shapes.medium)
                        .clickable { selectedThreadId = thread.id }
                        .testTag("export_thread_${thread.id}"),
                    shape = MaterialTheme.shapes.medium,
                    color = if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f) else MaterialTheme.colorScheme.surface,
                    border = BorderStroke(
                        width = if (isSelected) 1.5.dp else 1.dp,
                        color = if (isSelected) MaterialTheme.colorScheme.primary else sem.hairline
                    )
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = thread.title.ifBlank { "Untitled Chat" },
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = "${thread.messageCount} msgs",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (isSelected) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                listOf("pdf", "md", "json", "txt").forEach { fmt ->
                                    OutlinedButton(
                                        onClick = { onExportThread(thread.id, fmt) },
                                        enabled = !isExporting,
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 48.dp)
                                            .testTag("export_btn_$fmt"),
                                        contentPadding = PaddingValues(horizontal = 4.dp)
                                    ) {
                                        Text(
                                            text = fmt.uppercase(),
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                            maxLines = 1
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

@Composable
private fun SovereignMiniStat(
    label: String,
    value: String,
    accent: Boolean = false,
    modifier: Modifier = Modifier
) {
    val sem = AuraThemeTokens.semantic
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = if (accent) sem.terracottaWash.copy(alpha = 0.7f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
        border = BorderStroke(1.dp, if (accent) sem.terracottaBorder else sem.hairline)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleSmall.copy(
                    fontWeight = FontWeight.Bold,
                    fontFamily = MonoFontFamily
                ),
                color = if (accent) sem.terracottaInk else MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

private fun formatBytesCompact(bytes: Long): String = when {
    bytes >= 1_048_576L -> String.format(Locale.US, "%.1f MB", bytes / 1_048_576.0)
    bytes >= 1024L -> String.format(Locale.US, "%.1f KB", bytes / 1024.0)
    else -> "$bytes B"
}
