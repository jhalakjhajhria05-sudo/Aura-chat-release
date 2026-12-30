package com.example.ui.screens

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.outlined.Balance
import androidx.compose.material.icons.outlined.Psychology
import androidx.compose.material.icons.outlined.Whatshot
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.MentalModelsReport
import com.example.core.PitchRoastReport
import com.example.core.SunkCostReport
import com.example.ui.theme.AuraThemeTokens
import com.example.ui.theme.MonoFontFamily

// ---------------------------------------------------------------------------
// 1. MENTAL MODEL SWITCHBOARD SECTION
// ---------------------------------------------------------------------------

@Composable
internal fun MentalModelsSection(
    report: MentalModelsReport?,
    isRunning: Boolean,
    error: String?,
    onRun: (String) -> Unit,
    onSendToChat: (String) -> Unit
) {
    val sem = AuraThemeTokens.semantic
    val primary = MaterialTheme.colorScheme.primary
    var input by rememberSaveable { mutableStateOf("") }
    val presets = listOf(
        "Should I open-source my AI app or keep it closed?",
        "Focus on YouTube content vs building my Android app first",
        "Stay safe with exams vs spend weekends shipping products"
    )

    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Surface(shape = RoundedCornerShape(20.dp), color = primary.copy(alpha = 0.09f), border = BorderStroke(1.dp, primary.copy(alpha = 0.25f))) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Outlined.Psychology, contentDescription = null, tint = primary, modifier = Modifier.size(20.dp))
                        Text("Mental Model Switchboard", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = primary)
                    }
                    Text("Runs your dilemma through Feynman, Chanakya, Taleb & Jobs — exposes where they clash and finds the Golden Move.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        presets.forEachIndexed { i, p ->
                            Surface(
                                shape = RoundedCornerShape(50), color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, sem.hairline),
                                modifier = Modifier.minimumInteractiveComponentSize().clip(RoundedCornerShape(50)).clickable { input = p }.testTag("mm_preset_$i")
                            ) { Text(p.take(26) + "…", style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)) }
                        }
                    }
                    OutlinedTextField(value = input, onValueChange = { input = it }, placeholder = { Text("Enter any dilemma or hard choice…") }, minLines = 3, modifier = Modifier.fillMaxWidth().testTag("mm_input"))
                    Button(onClick = { onRun(input) }, enabled = !isRunning && input.isNotBlank(), modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("mm_run_btn")) {
                        if (isRunning) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                            Spacer(Modifier.size(8.dp)); Text("Consulting 4 Lenses…")
                        } else Text("Switch Across 4 Genius Lenses")
                    }
                    if (!error.isNullOrBlank()) Text(error, style = MaterialTheme.typography.bodySmall, color = sem.terracottaInk)
                }
            }
        }
        if (report != null) {
            val colors = listOf(sem.accentCyan, sem.ochreInk, sem.terracottaInk, primary)
            report.lenses.forEachIndexed { idx, l ->
                val c = colors[idx % colors.size]
                item {
                    val frac by animateFloatAsState(l.convictionPct / 100f, tween(650, easing = FastOutSlowInEasing), label = "mm_$idx")
                    Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, c.copy(alpha = 0.25f))) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("${l.thinker} · ${l.lensName}", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = c)
                                Text("${l.convictionPct}%", style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily, fontWeight = FontWeight.Bold), color = c)
                            }
                            Box(modifier = Modifier.fillMaxWidth().height(5.dp).clip(CircleShape).background(c.copy(alpha = 0.14f))) {
                                Box(modifier = Modifier.fillMaxWidth(frac.coerceIn(0.05f, 1f)).height(5.dp).clip(CircleShape).background(c))
                            }
                            Text(l.take, style = MaterialTheme.typography.bodySmall)
                            Text("→ ${l.keyAction}", style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold), color = c)
                        }
                    }
                }
            }
            item {
                Surface(shape = RoundedCornerShape(18.dp), color = sem.sageWash.copy(alpha = 0.55f), border = BorderStroke(1.dp, sem.sageBorder)) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Biggest Clash", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold), color = sem.terracottaInk)
                        Text(report.biggestClash, style = MaterialTheme.typography.bodySmall)
                        HorizontalDivider(color = sem.hairline)
                        Text("Golden Intersection Move", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold), color = sem.sageInk)
                        Text(report.goldenIntersection, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium)
                        Spacer(Modifier.height(4.dp))
                        OutlinedButton(onClick = { onSendToChat(report.toMarkdownReport()) }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                            Icon(Icons.AutoMirrored.Outlined.Send, contentDescription = null, modifier = Modifier.size(16.dp)); Spacer(Modifier.size(6.dp)); Text("Send Lenses to Chat")
                        }
                    }
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------
// 2. SUNK-COST BREAKER SECTION
// ---------------------------------------------------------------------------

@Composable
internal fun SunkCostSection(
    report: SunkCostReport?,
    isRunning: Boolean,
    error: String?,
    onRun: (String) -> Unit,
    onSendToChat: (String) -> Unit
) {
    val sem = AuraThemeTokens.semantic
    var input by rememberSaveable { mutableStateOf("") }
    val presets = listOf(
        "Spent 4 months on a side project with zero users",
        "Paid for an online course I hate finishing",
        "Stuck grinding a game/habit that drains my study time"
    )

    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Surface(shape = RoundedCornerShape(20.dp), color = sem.ochreWash.copy(alpha = 0.5f), border = BorderStroke(1.dp, sem.ochreInk.copy(alpha = 0.25f))) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Outlined.Balance, contentDescription = null, tint = sem.ochreInk, modifier = Modifier.size(20.dp))
                        Text("Sunk-Cost Breaker", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = sem.ochreInk)
                    }
                    Text("Cuts past wasted time/money out of today's decision + runs the 80-year regret test to pick DOUBLE DOWN, PIVOT, or CUT LOSS.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        presets.forEachIndexed { i, p ->
                            Surface(
                                shape = RoundedCornerShape(50), color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, sem.hairline),
                                modifier = Modifier.minimumInteractiveComponentSize().clip(RoundedCornerShape(50)).clickable { input = p }.testTag("sc_preset_$i")
                            ) { Text(p.take(26) + "…", style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)) }
                        }
                    }
                    OutlinedTextField(value = input, onValueChange = { input = it }, placeholder = { Text("What are you debating whether to quit or keep doing?…") }, minLines = 3, modifier = Modifier.fillMaxWidth().testTag("sc_input"))
                    Button(onClick = { onRun(input) }, enabled = !isRunning && input.isNotBlank(), modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("sc_run_btn")) {
                        if (isRunning) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                            Spacer(Modifier.size(8.dp)); Text("Running Regret Test…")
                        } else Text("Break Sunk Cost & Decide")
                    }
                    if (!error.isNullOrBlank()) Text(error, style = MaterialTheme.typography.bodySmall, color = sem.terracottaInk)
                }
            }
        }
        if (report != null) {
            item {
                val vc = when (report.verdict) { "DOUBLE_DOWN" -> sem.sageInk; "CUT_LOSS" -> sem.terracottaInk; else -> sem.ochreInk }
                val quitFrac by animateFloatAsState(report.quitScore / 100f, tween(700, easing = FastOutSlowInEasing), label = "sc_bar")
                Surface(shape = RoundedCornerShape(18.dp), color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.5.dp, vc.copy(alpha = 0.35f))) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Surface(shape = RoundedCornerShape(10.dp), color = vc.copy(alpha = 0.14f)) {
                                Text(report.verdict.replace('_', ' '), style = MaterialTheme.typography.labelLarge.copy(fontFamily = MonoFontFamily, fontWeight = FontWeight.Bold), color = vc, modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp))
                            }
                            Text("Quit Signal: ${report.quitScore}%", style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily, fontWeight = FontWeight.Bold), color = vc)
                        }
                        // Tug-of-war bar: Keep vs Quit
                        Box(modifier = Modifier.fillMaxWidth().height(10.dp).clip(CircleShape).background(sem.sageInk.copy(alpha = 0.7f))) {
                            Box(modifier = Modifier.fillMaxWidth(quitFrac.coerceIn(0.05f, 0.95f)).height(10.dp).clip(CircleShape).background(sem.terracottaInk).align(Alignment.CenterEnd))
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("DOUBLE DOWN", style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, fontFamily = MonoFontFamily), color = sem.sageInk)
                            Text("CUT LOSS", style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, fontFamily = MonoFontFamily), color = sem.terracottaInk)
                        }
                        HorizontalDivider(color = sem.hairline)
                        Text("Dead Past Cost (Ignore): ${report.deadSunkCost}", style = MaterialTheme.typography.bodySmall, color = sem.terracottaInk)
                        Text("Fresh Cost Ahead: ${report.freshCostAhead}", style = MaterialTheme.typography.bodySmall)
                        Text("Opportunity Cost: ${report.opportunityCost}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        HorizontalDivider(color = sem.hairline)
                        Text("80-Year Regret Test", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold))
                        Text(report.regretAt80Test, style = MaterialTheme.typography.bodySmall)
                        Surface(shape = RoundedCornerShape(12.dp), color = sem.sageWash.copy(alpha = 0.55f)) {
                            Text("Clean Next Move: ${report.cleanNextScript}", style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium), modifier = Modifier.padding(10.dp))
                        }
                        OutlinedButton(onClick = { onSendToChat(report.toMarkdownReport()) }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                            Icon(Icons.AutoMirrored.Outlined.Send, contentDescription = null, modifier = Modifier.size(16.dp)); Spacer(Modifier.size(6.dp)); Text("Send Verdict to Chat")
                        }
                    }
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------
// 3. TOUGH PANEL PITCH ROASTER SECTION
// ---------------------------------------------------------------------------

@Composable
internal fun PitchRoasterSection(
    report: PitchRoastReport?,
    isRunning: Boolean,
    error: String?,
    onRun: (String) -> Unit,
    onSendToChat: (String) -> Unit
) {
    val sem = AuraThemeTokens.semantic
    var input by rememberSaveable { mutableStateOf("") }
    val presets = listOf(
        "My app Aura is an AI Android assistant built by a 13-year-old",
        "My YouTube intro: Hey guys welcome back to my channel today...",
        "Student resume summary looking for first Android dev internship"
    )

    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Surface(shape = RoundedCornerShape(20.dp), color = sem.terracottaWash.copy(alpha = 0.55f), border = BorderStroke(1.dp, sem.terracottaInk.copy(alpha = 0.28f))) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Outlined.Whatshot, contentDescription = null, tint = sem.terracottaInk, modifier = Modifier.size(20.dp))
                        Text("Tough Panel Pitch Roaster", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = sem.terracottaInk)
                    }
                    Text("No polite flattery — Skeptical VC, Bored User & Strict Reviewer roast your pitch, rewrite the weakest line & drop 3 kill-shot questions.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        presets.forEachIndexed { i, p ->
                            Surface(
                                shape = RoundedCornerShape(50), color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, sem.hairline),
                                modifier = Modifier.minimumInteractiveComponentSize().clip(RoundedCornerShape(50)).clickable { input = p }.testTag("pr_preset_$i")
                            ) { Text(p.take(26) + "…", style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)) }
                        }
                    }
                    OutlinedTextField(value = input, onValueChange = { input = it }, placeholder = { Text("Paste your pitch, app bio, YouTube hook, or resume line…") }, minLines = 3, modifier = Modifier.fillMaxWidth().testTag("pr_input"))
                    Button(onClick = { onRun(input) }, enabled = !isRunning && input.isNotBlank(), modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("pr_run_btn")) {
                        if (isRunning) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                            Spacer(Modifier.size(8.dp)); Text("Panel Reviewing…")
                        } else Text("Roast & Upgrade My Pitch")
                    }
                    if (!error.isNullOrBlank()) Text(error, style = MaterialTheme.typography.bodySmall, color = sem.terracottaInk)
                }
            }
        }
        if (report != null) {
            item {
                val sc = if (report.overallScore >= 75) sem.sageInk else if (report.overallScore >= 50) sem.ochreInk else sem.terracottaInk
                Surface(shape = RoundedCornerShape(18.dp), color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, sem.hairline)) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("Panel Score", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                            Text("${report.overallScore}/100", style = MaterialTheme.typography.titleMedium.copy(fontFamily = MonoFontFamily, fontWeight = FontWeight.Bold), color = sc)
                        }
                        report.metrics.forEach { m ->
                            val mc = if (m.score >= 75) sem.sageInk else if (m.score >= 50) sem.ochreInk else sem.terracottaInk
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(m.label, style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(end = 4.dp))
                                Box(modifier = Modifier.weight(1f).height(6.dp).clip(CircleShape).background(mc.copy(alpha = 0.14f))) {
                                    Box(modifier = Modifier.fillMaxWidth((m.score / 100f).coerceIn(0.05f, 1f)).height(6.dp).clip(CircleShape).background(mc))
                                }
                                Text("${m.score}", style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily, fontWeight = FontWeight.Bold), color = mc)
                            }
                        }
                        HorizontalDivider(color = sem.hairline)
                        report.panel.forEach { p ->
                            val pc = when (p.verdictTag) { "PASS" -> sem.sageInk; "HARD_NO" -> sem.terracottaInk; else -> sem.ochreInk }
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Text(p.seat, style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold))
                                    Surface(shape = RoundedCornerShape(50), color = pc.copy(alpha = 0.14f)) {
                                        Text(p.verdictTag.replace('_', ' '), style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, fontFamily = MonoFontFamily, fontWeight = FontWeight.Bold), color = pc, modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp))
                                    }
                                }
                                Text(p.critique, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
            item {
                Surface(shape = RoundedCornerShape(18.dp), color = sem.sageWash.copy(alpha = 0.55f), border = BorderStroke(1.dp, sem.sageBorder)) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("✗ Weakest Line", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold), color = sem.terracottaInk)
                        Text(report.weakestLine, style = MaterialTheme.typography.bodySmall)
                        Text("✓ Upgraded Rewrite", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold), color = sem.sageInk)
                        Text(report.strongerRewrite, style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold))
                        if (report.killShotQuestions.isNotEmpty()) {
                            HorizontalDivider(color = sem.hairline)
                            Text("3 Kill-Shot Questions to Prep", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold))
                            report.killShotQuestions.forEachIndexed { idx, q -> Text("${idx + 1}. $q", style = MaterialTheme.typography.bodySmall) }
                        }
                        Spacer(Modifier.height(4.dp))
                        OutlinedButton(onClick = { onSendToChat(report.toMarkdownReport()) }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                            Icon(Icons.AutoMirrored.Outlined.Send, contentDescription = null, modifier = Modifier.size(16.dp)); Spacer(Modifier.size(6.dp)); Text("Send Roast to Chat")
                        }
                    }
                }
            }
        }
    }
}
