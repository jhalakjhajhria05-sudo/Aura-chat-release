package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Gavel
import androidx.compose.material.icons.outlined.Lightbulb
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Send
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.BlindSpotReport
import com.example.core.BreakthroughRebuild
import com.example.core.FirstPrinciplesReport
import com.example.core.NegotiationDojoReport
import com.example.ui.theme.AuraThemeTokens
import com.example.ui.theme.MonoFontFamily

private fun copyScript(context: Context, label: String, text: String) {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
    cm?.setPrimaryClip(ClipData.newPlainText(label, text))
    Toast.makeText(context, "$label copied", Toast.LENGTH_SHORT).show()
}

// ---------------------------------------------------------------------------
// 1. NEGOTIATION DOJO SECTION
// ---------------------------------------------------------------------------

@Composable
internal fun NegotiationDojoSection(
    report: NegotiationDojoReport?,
    isRunning: Boolean,
    error: String?,
    onRun: (String) -> Unit,
    onSendToChat: (String) -> Unit
) {
    val sem = AuraThemeTokens.semantic
    val context = LocalContext.current
    var input by rememberSaveable { mutableStateOf("") }
    val presets = listOf(
        "Freelance client wants my ₹40k app project for ₹20k",
        "Asking manager for a 25% salary hike after shipping v2",
        "Landlord raised rent by 18% without repairs"
    )

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = sem.ochreWash.copy(alpha = 0.5f),
                border = BorderStroke(1.dp, sem.ochreInk.copy(alpha = 0.25f))
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Outlined.Gavel, contentDescription = null, tint = sem.ochreInk, modifier = Modifier.size(20.dp))
                        Text("Negotiation Dojo", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = sem.ochreInk)
                    }
                    Text(
                        "Exposes opponent's hidden BATNA, maps concession traps, and generates 3 counter-scripts before you reply.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        presets.forEachIndexed { idx, p ->
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, sem.hairline),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clip(RoundedCornerShape(50))
                                    .clickable { input = p }
                                    .testTag("dojo_preset_$idx")
                            ) {
                                Text(p.take(28) + "…", style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp))
                            }
                        }
                    }
                    OutlinedTextField(
                        value = input,
                        onValueChange = { input = it },
                        placeholder = { Text("Describe the deal, offer, or pushback…") },
                        minLines = 3,
                        modifier = Modifier.fillMaxWidth().testTag("dojo_input")
                    )
                    Button(
                        onClick = { onRun(input) },
                        enabled = !isRunning && input.isNotBlank(),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("dojo_run_btn")
                    ) {
                        if (isRunning) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                            Spacer(Modifier.size(8.dp))
                            Text("Simulating Opponent…")
                        } else {
                            Text("Simulate Deal & Scripts")
                        }
                    }
                    if (!error.isNullOrBlank()) {
                        Text(error, style = MaterialTheme.typography.bodySmall, color = sem.terracottaInk)
                    }
                }
            }
        }

        if (report != null) {
            item {
                val gaugeColor = if (report.leverageScore >= 68) sem.sageInk else if (report.leverageScore >= 40) sem.ochreInk else sem.terracottaInk
                val frac by animateFloatAsState(report.leverageScore / 100f, tween(700, easing = FastOutSlowInEasing), label = "lev")
                Surface(shape = RoundedCornerShape(18.dp), color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, sem.hairline)) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Your Leverage", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold))
                            Text("${report.leverageScore}/100", style = MaterialTheme.typography.labelLarge.copy(fontFamily = MonoFontFamily, fontWeight = FontWeight.Bold), color = gaugeColor)
                        }
                        Box(modifier = Modifier.fillMaxWidth().height(9.dp).clip(CircleShape).background(gaugeColor.copy(alpha = 0.14f))) {
                            Box(modifier = Modifier.fillMaxWidth(frac.coerceIn(0.03f, 1f)).height(9.dp).clip(CircleShape).background(gaugeColor))
                        }
                        Text("Opponent: ${report.opponentArchetype}", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold), color = sem.ochreInk)
                        Text("Hidden BATNA: ${report.opponentHiddenBatna}", style = MaterialTheme.typography.bodySmall)
                        Text("Anchor Move: ${report.anchorAdvice}", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium)
                        Surface(shape = RoundedCornerShape(10.dp), color = sem.sageWash) {
                            Text("Est. Upside: ${report.expectedUpside}", style = MaterialTheme.typography.labelMedium.copy(fontFamily = MonoFontFamily, fontWeight = FontWeight.Bold), color = sem.sageInk, modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp))
                        }
                    }
                }
            }

            if (report.traps.isNotEmpty()) {
                item {
                    Surface(shape = RoundedCornerShape(18.dp), color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, sem.terracottaInk.copy(alpha = 0.25f))) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Concession Traps (Don't Say First)", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold), color = sem.terracottaInk)
                            report.traps.forEach { t ->
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text("✗ \"${t.trapPhrase}\"", style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold), color = sem.terracottaInk)
                                    Text(t.whyItHurts, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Text("✓ Say: \"${t.sayInstead}\"", style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium), color = sem.sageInk)
                                }
                                HorizontalDivider(color = sem.hairline)
                            }
                        }
                    }
                }
            }

            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    ScriptCopyCard("Soft Win-Win", report.scriptSoft, sem.sageInk) { copyScript(context, "Soft Script", report.scriptSoft) }
                    ScriptCopyCard("Firm Anchor", report.scriptFirm, sem.ochreInk) { copyScript(context, "Firm Script", report.scriptFirm) }
                    ScriptCopyCard("Walk-Away Leverage", report.scriptWalkAway, sem.terracottaInk) { copyScript(context, "Walk-Away Script", report.scriptWalkAway) }
                    OutlinedButton(
                        onClick = { onSendToChat(report.toMarkdownReport()) },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("dojo_send_chat")
                    ) {
                        Icon(Icons.Outlined.Send, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.size(6.dp))
                        Text("Send Full Analysis to Chat")
                    }
                }
            }
        }
    }
}

@Composable
private fun ScriptCopyCard(title: String, body: String, tint: Color, onCopy: () -> Unit) {
    val sem = AuraThemeTokens.semantic
    Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, tint.copy(alpha = 0.28f))) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(title, style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold), color = tint)
                Surface(
                    shape = RoundedCornerShape(50),
                    color = tint.copy(alpha = 0.12f),
                    modifier = Modifier.minimumInteractiveComponentSize().clip(RoundedCornerShape(50)).clickable(onClick = onCopy)
                ) {
                    Row(modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Icon(Icons.Outlined.ContentCopy, contentDescription = "Copy $title", tint = tint, modifier = Modifier.size(13.dp))
                        Text("Copy", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold), color = tint)
                    }
                }
            }
            Text(body, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface)
            if (body.isBlank()) Text("—", style = MaterialTheme.typography.labelSmall, color = sem.hairline)
        }
    }
}

// ---------------------------------------------------------------------------
// 2. FIRST-PRINCIPLES DECOMPOSER SECTION
// ---------------------------------------------------------------------------

@Composable
internal fun FirstPrinciplesSection(
    report: FirstPrinciplesReport?,
    isRunning: Boolean,
    error: String?,
    onRun: (String) -> Unit,
    onSendToChat: (String) -> Unit
) {
    val sem = AuraThemeTokens.semantic
    var input by rememberSaveable { mutableStateOf("") }
    val presets = listOf(
        "Why do Indian college exams take 3 hours on paper?",
        "Make an AI tutor app 10x cheaper than private coaching",
        "Cut food delivery fees in half for tier-2 cities"
    )

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = sem.accentCyan.copy(alpha = 0.12f),
                border = BorderStroke(1.dp, sem.accentCyan.copy(alpha = 0.28f))
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Outlined.Lightbulb, contentDescription = null, tint = sem.accentCyan, modifier = Modifier.size(20.dp))
                        Text("First-Principles Decomposer", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = sem.accentCyan)
                    }
                    Text("Strips fake habits, extracts atomic truths, and plots 3 breakthrough rebuilds on a Feasibility × Moat matrix.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        presets.forEachIndexed { idx, p ->
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, sem.hairline),
                                modifier = Modifier.minimumInteractiveComponentSize().clip(RoundedCornerShape(50)).clickable { input = p }.testTag("fp_preset_$idx")
                            ) {
                                Text(p.take(28) + "…", style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp))
                            }
                        }
                    }
                    OutlinedTextField(
                        value = input,
                        onValueChange = { input = it },
                        placeholder = { Text("Enter any product, rule, or expensive problem…") },
                        minLines = 3,
                        modifier = Modifier.fillMaxWidth().testTag("fp_input")
                    )
                    Button(
                        onClick = { onRun(input) },
                        enabled = !isRunning && input.isNotBlank(),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("fp_run_btn")
                    ) {
                        if (isRunning) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                            Spacer(Modifier.size(8.dp))
                            Text("Decomposing to Atoms…")
                        } else {
                            Text("Break Down & Rebuild 10x")
                        }
                    }
                    if (!error.isNullOrBlank()) Text(error, style = MaterialTheme.typography.bodySmall, color = sem.terracottaInk)
                }
            }
        }

        if (report != null) {
            item {
                Surface(shape = RoundedCornerShape(18.dp), color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, sem.hairline)) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Analogy Trap", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold), color = sem.terracottaInk)
                        Text(report.analogyTrap, style = MaterialTheme.typography.bodySmall)
                        HorizontalDivider(color = sem.hairline)
                        Text("Irreducible Atomic Facts", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold), color = sem.sageInk)
                        report.atomicFacts.forEach { f ->
                            Text("• $f", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }

            if (report.assumptions.isNotEmpty()) {
                item {
                    Surface(shape = RoundedCornerShape(18.dp), color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, sem.hairline)) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Fake Assumptions Exposed", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold))
                            report.assumptions.forEach { a ->
                                val c = when (a.action) { "DELETE" -> sem.terracottaInk; "INVERT" -> sem.accentCyan; else -> sem.ochreInk }
                                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                        Text(a.assumption, style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold), modifier = Modifier.weight(1f))
                                        Surface(shape = RoundedCornerShape(50), color = c.copy(alpha = 0.14f)) {
                                            Text("${a.action} · ${a.fakePct}%", style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily, fontSize = 9.5.sp, fontWeight = FontWeight.Bold), color = c, modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp))
                                        }
                                    }
                                    Text(a.reason, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                }
            }

            if (report.rebuilds.isNotEmpty()) {
                item {
                    RebuildQuadrantCard(report.rebuilds)
                }
            }

            item {
                Surface(shape = RoundedCornerShape(18.dp), color = sem.sageWash.copy(alpha = 0.55f), border = BorderStroke(1.dp, sem.sageBorder)) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Best 24-Hour First Experiment", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold), color = sem.sageInk)
                        Text(report.bestFirstExperiment, style = MaterialTheme.typography.bodySmall)
                        Spacer(Modifier.height(4.dp))
                        OutlinedButton(onClick = { onSendToChat(report.toMarkdownReport()) }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("fp_send_chat")) {
                            Icon(Icons.Outlined.Send, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.size(6.dp))
                            Text("Send Full Breakdown to Chat")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RebuildQuadrantCard(rebuilds: List<BreakthroughRebuild>) {
    val sem = AuraThemeTokens.semantic
    val dotColors = listOf(sem.accentCyan, sem.sageInk, sem.ochreInk)
    val gridColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
    Surface(shape = RoundedCornerShape(18.dp), color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, sem.hairline)) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Feasibility × Moat Matrix", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold))
                Text("Top-Right = Goldmine", style = MaterialTheme.typography.labelSmall, color = sem.sageInk)
            }
            Canvas(modifier = Modifier.fillMaxWidth().height(150.dp).clip(RoundedCornerShape(12.dp)).background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f))) {
                drawLine(gridColor, Offset(size.width / 2f, 0f), Offset(size.width / 2f, size.height), strokeWidth = 2f)
                drawLine(gridColor, Offset(0f, size.height / 2f), Offset(size.width, size.height / 2f), strokeWidth = 2f)
                rebuilds.forEachIndexed { idx, r ->
                    val x = (r.feasibility / 100f).coerceIn(0.08f, 0.92f) * size.width
                    val y = (1f - (r.moat / 100f).coerceIn(0.08f, 0.92f)) * size.height
                    val c = dotColors[idx % dotColors.size]
                    drawCircle(c.copy(alpha = 0.22f), radius = 24f, center = Offset(x, y))
                    drawCircle(c, radius = 10f, center = Offset(x, y))
                }
            }
            rebuilds.forEachIndexed { idx, r ->
                val c = dotColors[idx % dotColors.size]
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Top) {
                    Box(modifier = Modifier.padding(top = 5.dp).size(10.dp).clip(CircleShape).background(c))
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text("${r.name}  (F:${r.feasibility} · M:${r.moat})", style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold))
                        Text(r.coreMechanism, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        if (r.costDropNote.isNotBlank()) Text("Edge: ${r.costDropNote}", style = MaterialTheme.typography.labelSmall, color = c)
                    }
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------
// 3. BLIND-SPOT INTERROGATOR SECTION
// ---------------------------------------------------------------------------

@Composable
internal fun BlindSpotSection(
    report: BlindSpotReport?,
    isRunning: Boolean,
    error: String?,
    onRun: (String) -> Unit,
    onSendToChat: (String) -> Unit
) {
    val sem = AuraThemeTokens.semantic
    var input by rememberSaveable { mutableStateOf("") }
    val presets = listOf(
        "Should I spend ₹80k on a bootcamp to get a dev job?",
        "Buying a used iPhone from an OLX seller tomorrow",
        "Launching a SaaS with my college friend 50-50 equity"
    )

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = sem.terracottaWash.copy(alpha = 0.55f),
                border = BorderStroke(1.dp, sem.terracottaInk.copy(alpha = 0.28f))
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Outlined.Search, contentDescription = null, tint = sem.terracottaInk, modifier = Modifier.size(20.dp))
                        Text("Blind-Spot Interrogator", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = sem.terracottaInk)
                    }
                    Text("Finds the unknown questions you forgot to ask before committing money, time, or trust.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        presets.forEachIndexed { idx, p ->
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, sem.hairline),
                                modifier = Modifier.minimumInteractiveComponentSize().clip(RoundedCornerShape(50)).clickable { input = p }.testTag("bs_preset_$idx")
                            ) {
                                Text(p.take(28) + "…", style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp))
                            }
                        }
                    }
                    OutlinedTextField(
                        value = input,
                        onValueChange = { input = it },
                        placeholder = { Text("Describe the plan, purchase, or commitment…") },
                        minLines = 3,
                        modifier = Modifier.fillMaxWidth().testTag("bs_input")
                    )
                    Button(
                        onClick = { onRun(input) },
                        enabled = !isRunning && input.isNotBlank(),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("bs_run_btn")
                    ) {
                        if (isRunning) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                            Spacer(Modifier.size(8.dp))
                            Text("Hunting Blind Spots…")
                        } else {
                            Text("Find What I Forgot to Ask")
                        }
                    }
                    if (!error.isNullOrBlank()) Text(error, style = MaterialTheme.typography.bodySmall, color = sem.terracottaInk)
                }
            }
        }

        if (report != null) {
            item {
                var started by remember(report.dealBreakerScore) { mutableStateOf(false) }
                LaunchedEffect(report.dealBreakerScore) { started = true }
                val ringColor = if (report.dealBreakerScore >= 70) sem.terracottaInk else if (report.dealBreakerScore >= 40) sem.ochreInk else sem.sageInk
                val sweep by animateFloatAsState(if (started) (report.dealBreakerScore / 100f) * 360f else 0f, tween(750, easing = FastOutSlowInEasing), label = "bs_ring")

                Surface(shape = RoundedCornerShape(18.dp), color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, ringColor.copy(alpha = 0.28f))) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                            Box(modifier = Modifier.size(68.dp), contentAlignment = Alignment.Center) {
                                Canvas(modifier = Modifier.size(64.dp)) {
                                    drawArc(ringColor.copy(alpha = 0.14f), 0f, 360f, false, style = Stroke(10f, cap = StrokeCap.Round))
                                    drawArc(ringColor, -90f, sweep, false, style = Stroke(10f, cap = StrokeCap.Round))
                                }
                                Text("${report.dealBreakerScore}", style = MaterialTheme.typography.titleMedium.copy(fontFamily = MonoFontFamily, fontWeight = FontWeight.Bold), color = ringColor)
                            }
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(report.verdict.replace('_', ' '), style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold), color = ringColor)
                                Text(report.wrongQuestionWarning, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }
            }

            if (report.gaps.isNotEmpty()) {
                item {
                    Surface(shape = RoundedCornerShape(18.dp), color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, sem.hairline)) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Missing Info Gaps", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold))
                            report.gaps.forEach { g ->
                                val c = when (g.severity) { "CRITICAL" -> sem.terracottaInk; "HIGH" -> sem.ochreInk; else -> sem.sageInk }
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                        Surface(shape = RoundedCornerShape(50), color = c.copy(alpha = 0.14f)) {
                                            Text(g.severity, style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, fontWeight = FontWeight.Bold, fontFamily = MonoFontFamily), color = c, modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp))
                                        }
                                        Text(g.gap, style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold), modifier = Modifier.weight(1f))
                                    }
                                    Text("Cost if wrong: ${g.costIfWrong}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                }
            }

            if (report.checks.isNotEmpty()) {
                item {
                    Surface(shape = RoundedCornerShape(18.dp), color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, sem.hairline)) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Icon(Icons.Outlined.AutoAwesome, contentDescription = null, tint = sem.ochreInk, modifier = Modifier.size(16.dp))
                                Text("Brutal Self-Check Questions", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold))
                            }
                            report.checks.forEach { ck ->
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text("Q: ${ck.question}", style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold))
                                    Text("✓ Good: ${ck.goodSign}", style = MaterialTheme.typography.labelSmall, color = sem.sageInk)
                                    Text("✗ Red Flag: ${ck.redFlag}", style = MaterialTheme.typography.labelSmall, color = sem.terracottaInk)
                                }
                                HorizontalDivider(color = sem.hairline)
                            }
                        }
                    }
                }
            }

            item {
                Surface(shape = RoundedCornerShape(18.dp), color = sem.sageWash.copy(alpha = 0.55f), border = BorderStroke(1.dp, sem.sageBorder)) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Check This in the Next 15 Min", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold), color = sem.sageInk)
                        Text(report.verifyIn15Min, style = MaterialTheme.typography.bodySmall)
                        Spacer(Modifier.height(4.dp))
                        OutlinedButton(onClick = { onSendToChat(report.toMarkdownReport()) }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("bs_send_chat")) {
                            Icon(Icons.Outlined.Send, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.size(6.dp))
                            Text("Send Full Interrogation to Chat")
                        }
                    }
                }
            }
        }
    }
}
