package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoFixHigh
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.Policy
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.DarkPatternAuditReport
import com.example.core.LocalPrivacyScrubber
import com.example.core.PiiCategory
import com.example.core.ShieldReceipt
import com.example.core.WorkspaceFile
import com.example.ui.components.SkyBackdrop
import com.example.ui.components.SkyGlassCard
import com.example.ui.components.SkyScoreGauge
import com.example.ui.theme.AuraThemeTokens

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ShieldScreen(
    zeroKnowledgeEnabled: Boolean,
    totalItemsMasked: Int,
    lastReceipt: ShieldReceipt?,
    isAnalyzingXRay: Boolean,
    latestReport: DarkPatternAuditReport?,
    xRayError: String?,
    workspaceFiles: List<WorkspaceFile>,
    onToggleZeroKnowledge: (Boolean) -> Unit,
    onViewDiff: (String, String) -> Unit,
    onScanPastedText: (String) -> Unit,
    onScanScreenshot: (Uri) -> Unit,
    onScanWorkspaceFile: (String) -> Unit,
    onCopyText: (String) -> Unit,
    onShareText: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val sem = AuraThemeTokens.semantic
    var selectedMode by remember { mutableStateOf(0) } // 0 = X-Ray, 1 = Zero-Knowledge Vault
    var sandboxText by remember { mutableStateOf("") }
    var xRayInputText by remember { mutableStateOf("") }
    var showFilePicker by remember { mutableStateOf(false) }

    val liveScrub = remember(sandboxText) { LocalPrivacyScrubber.scrub(sandboxText) }

    val screenshotLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) onScanScreenshot(uri)
    }

    val scannableFiles = remember(workspaceFiles) {
        workspaceFiles.filter { !it.isDirectory }
    }

    SkyBackdrop(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp)
                .align(Alignment.TopCenter)
        ) {
        // Sky UI Header
        Surface(
            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.86f),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(sem.sageWash)
                            .border(1.dp, sem.sageBorder, RoundedCornerShape(14.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Shield,
                            contentDescription = "Aura Shield",
                            tint = sem.sageInk,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Aura Shield",
                            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold)
                        )
                        Text(
                            text = "Features big AI platforms refuse to build",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                // Unbeatable edge compact chips
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(
                        "Blinds Cloud AI" to Icons.Outlined.Lock,
                        "Exposes Traps" to Icons.Outlined.Policy,
                        "Offline Ready" to Icons.Outlined.VerifiedUser
                    ).forEach { (label, icon) ->
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                            border = BorderStroke(1.dp, sem.accentCyan.copy(alpha = 0.28f))
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(13.dp))
                                Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ShieldModeTab(
                        title = "Dark-Pattern X-Ray",
                        selected = selectedMode == 0,
                        modifier = Modifier.weight(1f),
                        testTag = "shield_tab_xray",
                        onClick = { selectedMode = 0 }
                    )
                    ShieldModeTab(
                        title = "Zero-Knowledge",
                        selected = selectedMode == 1,
                        modifier = Modifier.weight(1f),
                        testTag = "shield_tab_vault",
                        onClick = { selectedMode = 1 }
                    )
                }
            }
        }
        HorizontalDivider(color = sem.hairline)

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            if (selectedMode == 0) {
                item {
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, sem.hairline)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Policy,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp)
                                )
                                Text(
                                    text = "Consumer Advocate X-Ray",
                                    style = MaterialTheme.typography.titleMedium
                                )
                            }
                            Text(
                                text = "Paste any Terms of Service, Privacy Policy, checkout flow, or subscription screenshot. Aura flags manipulation traps Big Tech profits from and drafts your pushback or cancellation email.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            OutlinedTextField(
                                value = xRayInputText,
                                onValueChange = { xRayInputText = it },
                                label = { Text("Paste fine print, policy, or cancellation rules") },
                                placeholder = { Text("e.g. Auto-renews monthly unless canceled by phone 30 days in advance…") },
                                minLines = 3,
                                maxLines = 7,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("shield_xray_input")
                            )
                            Button(
                                onClick = { onScanPastedText(xRayInputText) },
                                enabled = xRayInputText.trim().length >= 15 && !isAnalyzingXRay,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("shield_xray_scan_button"),
                                shape = MaterialTheme.shapes.small
                            ) {
                                if (isAnalyzingXRay) {
                                    CircularProgressIndicator(
                                        strokeWidth = 2.dp,
                                        color = MaterialTheme.colorScheme.onPrimary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text("Scanning Fine Print…")
                                } else {
                                    Icon(Icons.Outlined.AutoFixHigh, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text("Expose Hidden Traps")
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(
                                    onClick = {
                                        screenshotLauncher.launch(
                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                        )
                                    },
                                    enabled = !isAnalyzingXRay,
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("shield_xray_screenshot_button"),
                                    border = BorderStroke(1.dp, sem.strongBorder),
                                    shape = MaterialTheme.shapes.small
                                ) {
                                    Icon(Icons.Outlined.PhotoLibrary, contentDescription = null, modifier = Modifier.size(17.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Screenshot", maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                OutlinedButton(
                                    onClick = { showFilePicker = true },
                                    enabled = !isAnalyzingXRay && scannableFiles.isNotEmpty(),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("shield_xray_file_button"),
                                    border = BorderStroke(1.dp, sem.strongBorder),
                                    shape = MaterialTheme.shapes.small
                                ) {
                                    Icon(Icons.Outlined.Description, contentDescription = null, modifier = Modifier.size(17.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("PDF / Doc", maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }
                    }
                }

                if (!xRayError.isNullOrBlank()) {
                    item {
                        Surface(
                            shape = MaterialTheme.shapes.medium,
                            color = sem.terracottaWash,
                            border = BorderStroke(1.dp, sem.terracottaBorder)
                        ) {
                            Text(
                                text = xRayError,
                                style = MaterialTheme.typography.bodySmall,
                                color = sem.terracottaInk,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp)
                            )
                        }
                    }
                }

                if (latestReport != null) {
                    item {
                        AuditReportSummaryCard(report = latestReport)
                    }
                    items(latestReport.findings) { finding ->
                        val (bg, border, ink) = when (finding.severity) {
                            "high" -> Triple(sem.terracottaWash, sem.terracottaBorder, sem.terracottaInk)
                            "low" -> Triple(sem.sageWash, sem.sageBorder, sem.sageInk)
                            else -> Triple(sem.ochreWash, sem.ochreBorder, sem.ochreInk)
                        }
                        Surface(
                            shape = MaterialTheme.shapes.medium,
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, border)
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = finding.patternName,
                                        style = MaterialTheme.typography.titleSmall,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Surface(
                                        shape = RoundedCornerShape(50),
                                        color = bg,
                                        border = BorderStroke(1.dp, border)
                                    ) {
                                        Text(
                                            text = finding.severity.uppercase(),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = ink,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                        )
                                    }
                                }
                                if (finding.quote.isNotBlank()) {
                                    Text(
                                        text = "\"${finding.quote}\"",
                                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(sem.codeSurface)
                                            .padding(8.dp)
                                    )
                                }
                                Text(
                                    text = "Why it hurts: ${finding.whyItHurts}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "How to beat it: ${finding.counterMove}",
                                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                                    color = sem.sageInk
                                )
                            }
                        }
                    }

                    if (latestReport.pushbackEmailBody.isNotBlank()) {
                        item {
                            val fullDraft = "Subject: ${latestReport.pushbackEmailSubject}\n\n${latestReport.pushbackEmailBody}"
                            Surface(
                                shape = MaterialTheme.shapes.medium,
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, sem.hairline)
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = "Pushback / Cancellation Draft",
                                        style = MaterialTheme.typography.titleSmall
                                    )
                                    Text(
                                        text = "Subject: ${latestReport.pushbackEmailSubject}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Text(
                                        text = latestReport.pushbackEmailBody,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        OutlinedButton(
                                            onClick = { onCopyText(fullDraft) },
                                            modifier = Modifier
                                                .weight(1f)
                                                .heightIn(min = 48.dp)
                                                .testTag("shield_copy_email_button"),
                                            shape = MaterialTheme.shapes.small
                                        ) {
                                            Icon(Icons.Outlined.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(6.dp))
                                            Text("Copy")
                                        }
                                        Button(
                                            onClick = { onShareText(fullDraft) },
                                            modifier = Modifier
                                                .weight(1f)
                                                .heightIn(min = 48.dp)
                                                .testTag("shield_share_email_button"),
                                            shape = MaterialTheme.shapes.small
                                        ) {
                                            Icon(Icons.Outlined.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(6.dp))
                                            Text("Send / Share")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                // Zero-Knowledge Local PII Scrubber Tab
                item {
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = if (zeroKnowledgeEnabled) sem.sageWash else MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, if (zeroKnowledgeEnabled) sem.sageBorder else sem.hairline)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Lock,
                                        contentDescription = null,
                                        tint = if (zeroKnowledgeEnabled) sem.sageInk else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(22.dp)
                                    )
                                    Column {
                                        Text(
                                            text = "Zero-Knowledge PII Shield",
                                            style = MaterialTheme.typography.titleMedium
                                        )
                                        Text(
                                            text = if (zeroKnowledgeEnabled) "Active on every chat & X-Ray scan" else "Paused — raw text goes to AI",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = if (zeroKnowledgeEnabled) sem.sageInk else MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                Switch(
                                    checked = zeroKnowledgeEnabled,
                                    onCheckedChange = onToggleZeroKnowledge,
                                    modifier = Modifier.testTag("shield_zk_switch")
                                )
                            }
                            Text(
                                text = "Big cloud AI platforms depend on raw data hitting their servers. Aura masks emails, phone numbers, Luhn-valid cards, UPI IDs, Aadhaar/SSN, PAN, IFSC, IP addresses, and API keys locally in RAM first — then restores them back only on your phone.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Surface(
                                shape = RoundedCornerShape(10.dp),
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
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.VerifiedUser,
                                            contentDescription = null,
                                            tint = sem.sageInk,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Text("Private items kept on phone", style = MaterialTheme.typography.bodySmall)
                                    }
                                    Text(
                                        text = "$totalItemsMasked",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = sem.sageInk
                                    )
                                }
                            }
                        }
                    }
                }

                if (lastReceipt != null) {
                    item {
                        Surface(
                            shape = MaterialTheme.shapes.medium,
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, sem.sageBorder)
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "Last Cloud Payload Proof (${lastReceipt.scrubbedCount} masked)",
                                    style = MaterialTheme.typography.titleSmall
                                )
                                Text(
                                    text = lastReceipt.cloudPreview,
                                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(sem.codeSurface)
                                        .padding(10.dp)
                                )
                                OutlinedButton(
                                    onClick = {
                                        onViewDiff("Zero-Knowledge Cloud Proof", lastReceipt.diffText)
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                        .testTag("shield_view_receipt_diff_button"),
                                    shape = MaterialTheme.shapes.small
                                ) {
                                    Text("Inspect Exact Diff Sent to AI")
                                }
                            }
                        }
                    }
                }

                item {
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, sem.hairline)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = "Live Local Scrubber Test",
                                style = MaterialTheme.typography.titleSmall
                            )
                            Text(
                                text = "Type anything with an email, phone, UPI ID, PAN, card number, or API key. Processing happens strictly on this phone with zero network calls.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            OutlinedTextField(
                                value = sandboxText,
                                onValueChange = { sandboxText = it },
                                label = { Text("Test text (stays on device)") },
                                placeholder = { Text("e.g. Email me at name@example.com or pay name@ybl") },
                                minLines = 2,
                                maxLines = 5,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("shield_sandbox_input")
                            )
                            if (sandboxText.isNotBlank()) {
                                val counts = liveScrub.categoryBreakdown()
                                if (counts.isNotEmpty()) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        counts.forEach { (cat: PiiCategory, n: Int) ->
                                            Surface(
                                                shape = RoundedCornerShape(50),
                                                color = sem.sageWash,
                                                border = BorderStroke(1.dp, sem.sageBorder)
                                            ) {
                                                Text(
                                                    text = "$n ${cat.label}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = sem.sageInk,
                                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                                Text(
                                    text = "What cloud AI would see:",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = liveScrub.scrubbedText,
                                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(sem.codeSurface)
                                        .padding(10.dp)
                                )
                                if (liveScrub.hasRedactions) {
                                    OutlinedButton(
                                        onClick = { onViewDiff("Local Scrub Preview", liveScrub.buildAuditDiff()) },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(min = 48.dp)
                                            .testTag("shield_preview_diff_button"),
                                        shape = MaterialTheme.shapes.small
                                    ) {
                                        Text("View Local vs Cloud Diff (${liveScrub.count})")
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

    if (showFilePicker) {
        ModalBottomSheet(
            onDismissRequest = { showFilePicker = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("Select Workspace File to X-Ray", style = MaterialTheme.typography.titleMedium)
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.heightIn(max = 320.dp)
                ) {
                    items(scannableFiles, key = { it.relativePath }) { file ->
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    showFilePicker = false
                                    onScanWorkspaceFile(file.relativePath)
                                }
                                .heightIn(min = 48.dp),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, sem.hairline)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(Icons.Outlined.Description, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Text(
                                    text = file.relativePath,
                                    style = MaterialTheme.typography.bodyMedium,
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
    }
}

@Composable
private fun ShieldModeTab(
    title: String,
    selected: Boolean,
    testTag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val sem = AuraThemeTokens.semantic
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .heightIn(min = 48.dp)
            .testTag(testTag),
        shape = RoundedCornerShape(12.dp),
        color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.background,
        border = BorderStroke(1.dp, if (selected) MaterialTheme.colorScheme.primary else sem.hairline)
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge,
                color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun AuditReportSummaryCard(report: DarkPatternAuditReport) {
    val sem = AuraThemeTokens.semantic
    val (bg, border, ink) = when {
        report.manipulationScore >= 70 -> Triple(sem.terracottaWash, sem.terracottaBorder, sem.terracottaInk)
        report.manipulationScore >= 40 -> Triple(sem.ochreWash, sem.ochreBorder, sem.ochreInk)
        else -> Triple(sem.sageWash, sem.sageBorder, sem.sageInk)
    }

    SkyGlassCard(
        cornerRadius = 22.dp,
        containerColor = bg.copy(alpha = 0.92f),
        borderColor = border
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            SkyScoreGauge(
                score = report.manipulationScore,
                accentColor = ink,
                trackColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.8f),
                size = 86.dp
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = report.verdict,
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = ink,
                        modifier = Modifier.weight(1f)
                    )
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.8f),
                        border = BorderStroke(1.dp, border)
                    ) {
                        Text(
                            text = "${report.findings.size} flags",
                            style = MaterialTheme.typography.labelSmall,
                            color = ink,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
                Text(
                    text = report.tldr,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = buildString {
                        append(report.engineUsed)
                        if (report.scrubbedCount > 0) {
                            append(" • ${report.scrubbedCount} masked locally")
                        }
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
