package com.example.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.outlined.Balance
import androidx.compose.material.icons.outlined.BubbleChart
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Lightbulb
import androidx.compose.material.icons.outlined.PsychologyAlt
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.BiasMirrorReport
import com.example.core.ButterflyReport
import com.example.core.ButterflyWave
import com.example.core.GameTheoryReport
import com.example.ui.components.SkyGlassCard
import com.example.ui.theme.AuraThemeTokens
import com.example.ui.theme.MonoFontFamily

// ---------------------------------------------------------------------------
// 1. STEELMAN & BIAS MIRROR
// ---------------------------------------------------------------------------

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BiasMirrorSection(
    report: BiasMirrorReport?,
    isRunning: Boolean,
    error: String?,
    onRun: (String) -> Unit,
    onSendToChat: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val sem = AuraThemeTokens.semantic
    var statement by remember { mutableStateOf(report?.statement.orEmpty()) }

    LazyColumn(
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SkyGlassCard(cornerRadius = 22.dp) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Box(
                            modifier = Modifier.size(36.dp).clip(RoundedCornerShape(11.dp)).background(sem.terracottaWash),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Outlined.PsychologyAlt, contentDescription = "Steelman & Bias Mirror", tint = sem.terracottaInk, modifier = Modifier.size(19.dp))
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Steelman & Bias Mirror", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold))
                            Text(
                                "Zero flattery: spots biases in your thinking, builds the strongest counter-case & shows what you don't know.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    OutlinedTextField(
                        value = statement,
                        onValueChange = { statement = it },
                        label = { Text("Enter any belief, opinion, or big choice") },
                        placeholder = { Text("e.g. Everyone in India should skip college and learn AI from YouTube...") },
                        minLines = 3,
                        maxLines = 6,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth().testTag("bias_mirror_input")
                    )

                    Button(
                        onClick = { if (statement.isNotBlank()) onRun(statement.trim()) },
                        enabled = !isRunning && statement.isNotBlank(),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("bias_mirror_run_button")
                    ) {
                        if (isRunning) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                            Spacer(Modifier.width(8.dp))
                            Text("Scanning biases & steelmanning…")
                        } else {
                            Icon(Icons.Outlined.Balance, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Challenge My Thinking")
                        }
                    }
                    if (!error.isNullOrBlank()) {
                        Text(error, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }

        if (report != null) {
            item {
                SkyGlassCard(cornerRadius = 20.dp) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("EPISTEMIC CALIBRATION", style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily, letterSpacing = 0.8.sp), color = MaterialTheme.colorScheme.primary)
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Confidence Band", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text("${report.confidenceLow}% – ${report.confidenceHigh}%", style = MaterialTheme.typography.labelMedium.copy(fontFamily = MonoFontFamily, fontWeight = FontWeight.Bold), color = sem.sageInk)
                        }
                        Box(modifier = Modifier.fillMaxWidth().height(10.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceVariant)) {
                            val startFrac = (report.confidenceLow / 100f).coerceIn(0f, 0.95f)
                            val widthFrac = ((report.confidenceHigh - report.confidenceLow) / 100f).coerceIn(0.05f, 1f - startFrac)
                            Row(modifier = Modifier.fillMaxWidth()) {
                                if (startFrac > 0.01f) Spacer(Modifier.weight(startFrac))
                                Box(modifier = Modifier.weight(widthFrac).height(10.dp).clip(CircleShape).background(sem.sageInk))
                                val tail = (1f - startFrac - widthFrac).coerceAtLeast(0f)
                                if (tail > 0.01f) Spacer(Modifier.weight(tail))
                            }
                        }
                        if (report.calibratedTake.isNotBlank()) {
                            Text(report.calibratedTake, style = MaterialTheme.typography.bodyMedium)
                        }
                        if (report.biases.isNotEmpty()) {
                            HorizontalDivider(color = sem.hairline)
                            Text("BIASES DETECTED (LOAD ${report.biasLoadPct}/100)", style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily), color = sem.terracottaInk)
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                report.biases.forEach { b ->
                                    Surface(shape = RoundedCornerShape(50), color = sem.terracottaWash) {
                                        Text("${b.name} · ${b.severityPct}%", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold), color = sem.terracottaInk, modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp))
                                    }
                                }
                            }
                            report.biases.forEach { b ->
                                Text("• ${b.name}: ${b.whyItWarps}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        OutlinedButton(
                            onClick = { onSendToChat(report.toMarkdownReport()) },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("bias_mirror_send_chat")
                        ) {
                            Icon(Icons.AutoMirrored.Outlined.Send, contentDescription = null, modifier = Modifier.size(15.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Send Audit to Chat")
                        }
                    }
                }
            }

            item {
                SkyGlassCard(cornerRadius = 18.dp) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("STRONGEST STEELMAN AGAINST YOU", style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily, letterSpacing = 0.7.sp), color = sem.ochreInk)
                        Text(report.steelmanTitle, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold))
                        Text(report.steelmanArgument, style = MaterialTheme.typography.bodySmall)
                        report.steelmanPoints.forEach { pt ->
                            Text("• $pt", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }

            item {
                SkyGlassCard(cornerRadius = 18.dp) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("ACTIVE IGNORANCE & FALSIFICATION", style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily, letterSpacing = 0.7.sp), color = sem.accentCyan)
                        report.activeUnknowns.forEach { u ->
                            Text("? $u", style = MaterialTheme.typography.bodySmall)
                        }
                        if (report.falsificationTest.isNotBlank()) {
                            Surface(shape = RoundedCornerShape(10.dp), color = sem.sageWash.copy(alpha = 0.5f)) {
                                Text("Proves you wrong if: ${report.falsificationTest}", style = MaterialTheme.typography.bodySmall, color = sem.sageInk, modifier = Modifier.fillMaxWidth().padding(10.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------
// 2. BUTTERFLY EFFECT SIMULATOR — 3-Order Ripple Waves + Goodhart Check
// ---------------------------------------------------------------------------

@Composable
fun ButterflySection(
    report: ButterflyReport?,
    isRunning: Boolean,
    error: String?,
    onRun: (String, String) -> Unit,
    onSendToChat: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val sem = AuraThemeTokens.semantic
    val domains = remember { listOf("Personal", "Startup/Money", "Tech/Product", "Study/Career", "Policy/Life") }
    var action by remember { mutableStateOf(report?.action.orEmpty()) }
    var domain by remember { mutableStateOf(report?.domain ?: "Personal") }

    LazyColumn(
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SkyGlassCard(cornerRadius = 22.dp) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Box(
                            modifier = Modifier.size(36.dp).clip(RoundedCornerShape(11.dp)).background(sem.accentCyan.copy(alpha = 0.14f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Outlined.BubbleChart, contentDescription = "Butterfly Effect", tint = sem.accentCyan, modifier = Modifier.size(19.dp))
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Butterfly Effect Simulator", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold))
                            Text(
                                "Projects 1st, 2nd & 3rd-order ripples across 3 years + catches Goodhart's Law traps.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        domains.forEach { d ->
                            FilterChip(
                                selected = domain == d,
                                onClick = { domain = d },
                                label = { Text(d, style = MaterialTheme.typography.labelSmall) },
                                modifier = Modifier.heightIn(min = 48.dp).testTag("butterfly_domain_${d.lowercase().replace("/", "_")}")
                            )
                        }
                    }

                    OutlinedTextField(
                        value = action,
                        onValueChange = { action = it },
                        label = { Text("Enter any decision or change") },
                        placeholder = { Text("e.g. Raise my app subscription from ₹99 to ₹299/month...") },
                        minLines = 3,
                        maxLines = 5,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth().testTag("butterfly_input")
                    )

                    Button(
                        onClick = { if (action.isNotBlank()) onRun(action.trim(), domain) },
                        enabled = !isRunning && action.isNotBlank(),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("butterfly_run_button")
                    ) {
                        if (isRunning) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                            Spacer(Modifier.width(8.dp))
                            Text("Simulating 3-order ripples…")
                        } else {
                            Icon(Icons.Outlined.Visibility, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Trace Ripple Effects")
                        }
                    }
                    if (!error.isNullOrBlank()) {
                        Text(error, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }

        if (report != null) {
            item {
                val resAnim by animateFloatAsState(report.resilienceScore / 100f, tween(600), label = "bfRes")
                SkyGlassCard(cornerRadius = 20.dp) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("RIPPLE WAVES · ${report.domain.uppercase()}", style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily, letterSpacing = 0.8.sp), color = sem.accentCyan)
                        Text(report.headline, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium))
                        ButterflyRippleCanvas(
                            waves = report.waves,
                            modifier = Modifier.fillMaxWidth().height(132.dp).clip(RoundedCornerShape(14.dp)).background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f))
                        )
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Long-term resilience", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text("${report.resilienceScore}/100", style = MaterialTheme.typography.labelMedium.copy(fontFamily = MonoFontFamily, fontWeight = FontWeight.Bold), color = sem.sageInk)
                        }
                        Box(modifier = Modifier.fillMaxWidth().height(8.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceVariant)) {
                            Box(modifier = Modifier.fillMaxWidth(resAnim.coerceIn(0.03f, 1f)).height(8.dp).clip(CircleShape).background(if (report.resilienceScore >= 65) sem.sageInk else sem.ochreInk))
                        }
                        OutlinedButton(
                            onClick = { onSendToChat(report.toMarkdownReport()) },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("butterfly_send_chat")
                        ) {
                            Icon(Icons.AutoMirrored.Outlined.Send, contentDescription = null, modifier = Modifier.size(15.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Send Ripples to Chat")
                        }
                    }
                }
            }

            items(report.waves, key = { it.order }) { w ->
                val tint = when (w.sentiment) {
                    "POSITIVE" -> sem.sageInk
                    "RISK" -> sem.terracottaInk
                    else -> sem.ochreInk
                }
                SkyGlassCard(cornerRadius = 18.dp) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("ORDER ${w.order} · ${w.horizon}", style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily, fontWeight = FontWeight.SemiBold), color = tint)
                            Text("${w.sentiment} · ${w.magnitudePct}%", style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily), color = tint)
                        }
                        Text(w.title, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold))
                        Text(w.effect, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }

            item {
                SkyGlassCard(cornerRadius = 18.dp) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (report.goodhartTrap.isNotBlank()) {
                            Text("GOODHART'S LAW TRAP", style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily), color = sem.terracottaInk)
                            Text(report.goodhartTrap, style = MaterialTheme.typography.bodySmall)
                        }
                        if (report.antiFragilePivot.isNotBlank()) {
                            Surface(shape = RoundedCornerShape(12.dp), color = sem.sageWash.copy(alpha = 0.55f)) {
                                Text("Anti-fragile pivot: ${report.antiFragilePivot}", style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium), color = sem.sageInk, modifier = Modifier.fillMaxWidth().padding(10.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ButterflyRippleCanvas(
    waves: List<ButterflyWave>,
    modifier: Modifier = Modifier
) {
    val sem = AuraThemeTokens.semantic
    val centerDot = MaterialTheme.colorScheme.primary
    Box(modifier = modifier) {
        Canvas(modifier = Modifier.matchParentSize()) {
            val center = Offset(size.width / 2f, size.height / 2f)
            val maxR = minOf(size.width, size.height) * 0.44f
            waves.sortedByDescending { it.order }.forEach { w ->
                val ringColor = when (w.sentiment) {
                    "POSITIVE" -> sem.sageInk
                    "RISK" -> sem.terracottaInk
                    else -> sem.ochreInk
                }
                val r = maxR * (w.order / 3f)
                drawCircle(color = ringColor.copy(alpha = 0.12f), radius = r, center = center)
                drawCircle(color = ringColor.copy(alpha = 0.65f), radius = r, center = center, style = Stroke(width = 3.5f))
            }
            drawCircle(color = centerDot, radius = 10f, center = center)
        }
        Row(
            modifier = Modifier.fillMaxWidth().align(Alignment.BottomCenter).padding(horizontal = 10.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            waves.forEach { w ->
                Text("O${w.order}: ${w.horizon}", style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily, fontSize = 9.5.sp), color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

// ---------------------------------------------------------------------------
// 3. GAME-THEORY & INCENTIVE MATRIX
// ---------------------------------------------------------------------------

@Composable
fun GameTheorySection(
    report: GameTheoryReport?,
    isRunning: Boolean,
    error: String?,
    onRun: (String) -> Unit,
    onSendToChat: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val sem = AuraThemeTokens.semantic
    var scenario by remember { mutableStateOf(report?.scenario.orEmpty()) }

    LazyColumn(
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SkyGlassCard(cornerRadius = 22.dp) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Box(
                            modifier = Modifier.size(36.dp).clip(RoundedCornerShape(11.dp)).background(sem.ochreWash),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Outlined.GridView, contentDescription = "Game-Theory Matrix", tint = sem.ochreInk, modifier = Modifier.size(19.dp))
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Game-Theory Matrix", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold))
                            Text(
                                "Decodes what players say vs really want, spots bluffs & finds the Nash Equilibrium move.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    OutlinedTextField(
                        value = scenario,
                        onValueChange = { scenario = it },
                        label = { Text("Describe any deal, conflict, or pricing move") },
                        placeholder = { Text("e.g. Competitor cut prices 40% before exam season. Should I match them or add coaching?") },
                        minLines = 3,
                        maxLines = 6,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth().testTag("game_theory_input")
                    )

                    Button(
                        onClick = { if (scenario.isNotBlank()) onRun(scenario.trim()) },
                        enabled = !isRunning && scenario.isNotBlank(),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("game_theory_run_button")
                    ) {
                        if (isRunning) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                            Spacer(Modifier.width(8.dp))
                            Text("Solving Nash Equilibrium…")
                        } else {
                            Icon(Icons.Outlined.Lightbulb, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Map Incentives & Best Move")
                        }
                    }
                    if (!error.isNullOrBlank()) {
                        Text(error, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }

        if (report != null) {
            item {
                SkyGlassCard(cornerRadius = 20.dp) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("NASH EQUILIBRIUM", style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily, letterSpacing = 0.8.sp), color = sem.ochreInk)
                        Text(report.equilibriumLabel, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold))
                        Text("Leverage: ${report.leverageOwner}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Surface(shape = RoundedCornerShape(12.dp), color = sem.sageWash.copy(alpha = 0.55f)) {
                            Text("Dominant move: ${report.dominantStrategy}", style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium), color = sem.sageInk, modifier = Modifier.fillMaxWidth().padding(10.dp))
                        }
                        if (report.avoidTrap.isNotBlank()) {
                            Text("Avoid: ${report.avoidTrap}", style = MaterialTheme.typography.bodySmall, color = sem.terracottaInk)
                        }
                        OutlinedButton(
                            onClick = { onSendToChat(report.toMarkdownReport()) },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("game_theory_send_chat")
                        ) {
                            Icon(Icons.AutoMirrored.Outlined.Send, contentDescription = null, modifier = Modifier.size(15.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Send Matrix to Chat")
                        }
                    }
                }
            }

            if (report.matrixCells.isNotEmpty()) {
                item {
                    SkyGlassCard(cornerRadius = 18.dp) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("2×2 PAYOFF MATRIX", style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily), color = MaterialTheme.colorScheme.onSurfaceVariant)
                            report.matrixCells.chunked(2).forEach { row ->
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    row.forEach { cell ->
                                        Surface(
                                            shape = RoundedCornerShape(12.dp),
                                            color = if (cell.isNash) sem.sageWash.copy(alpha = 0.6f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                                            border = BorderStroke(1.dp, if (cell.isNash) sem.sageInk else sem.hairline),
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                                Text(cell.label, style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold), maxLines = 2, overflow = TextOverflow.Ellipsis)
                                                Text(
                                                    "You ${if (cell.youScore > 0) "+" else ""}${cell.youScore} · Them ${if (cell.themScore > 0) "+" else ""}${cell.themScore}",
                                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily, fontWeight = FontWeight.Bold),
                                                    color = if (cell.isNash) sem.sageInk else MaterialTheme.colorScheme.primary
                                                )
                                                if (cell.isNash) {
                                                    Text("NASH EQUILIBRIUM", style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.5.sp, fontFamily = MonoFontFamily), color = sem.sageInk)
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

            items(report.players) { p ->
                SkyGlassCard(cornerRadius = 18.dp) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(p.name, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold))
                            Text("Leverage ${p.leverageScore}%", style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily), color = sem.ochreInk)
                        }
                        Text("Says: ${p.publicClaim}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("Actually wants: ${p.hiddenIncentive}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface)
                        if (p.bluffWarning.isNotBlank()) {
                            Text("Bluff risk: ${p.bluffWarning}", style = MaterialTheme.typography.bodySmall, color = sem.terracottaInk)
                        }
                    }
                }
            }
        }
    }
}
