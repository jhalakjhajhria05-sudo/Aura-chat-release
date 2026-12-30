package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Radar
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.AlternateTimeline
import com.example.core.ChaosLabReport
import com.example.core.ManipulationRadarReport
import com.example.core.TimeMachineReport
import com.example.ui.components.SkyGlassCard
import com.example.ui.theme.AuraThemeTokens
import com.example.ui.theme.MonoFontFamily
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

// ---------------------------------------------------------------------------
// 1. COUNTER-FACTUAL TIME MACHINE
// ---------------------------------------------------------------------------

@Composable
fun TimeMachineSection(
    report: TimeMachineReport?,
    isRunning: Boolean,
    error: String?,
    onRun: (String) -> Unit,
    onSendToChat: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val sem = AuraThemeTokens.semantic
    var moment by remember { mutableStateOf(report?.moment.orEmpty()) }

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
                            Icon(Icons.Outlined.History, contentDescription = "Time Machine", tint = sem.accentCyan, modifier = Modifier.size(19.dp))
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Counter-Factual Time Machine", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold))
                            Text(
                                "Forks 3 alternate timelines of a past choice & exposes hindsight illusions.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    OutlinedTextField(
                        value = moment,
                        onValueChange = { moment = it },
                        modifier = Modifier.fillMaxWidth().testTag("time_machine_input"),
                        placeholder = { Text("e.g. I didn't start posting my coding projects 2 years ago...") },
                        minLines = 2,
                        maxLines = 4,
                        shape = RoundedCornerShape(14.dp)
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = { onRun(moment.trim()) },
                            enabled = moment.isNotBlank() && !isRunning,
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("time_machine_run_button"),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            if (isRunning) {
                                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                                Spacer(Modifier.width(8.dp))
                                Text("Forking timelines…")
                            } else {
                                Text("Fork Timelines")
                            }
                        }
                        OutlinedButton(
                            onClick = {
                                val sample = "I played it safe with exams instead of building and launching my own app last year"
                                moment = sample
                                onRun(sample)
                            },
                            enabled = !isRunning,
                            modifier = Modifier.heightIn(min = 48.dp).testTag("time_machine_demo_button"),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Text("Demo")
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
                SkyGlassCard(cornerRadius = 22.dp) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("Timeline Divergence Map", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold))
                            Surface(shape = RoundedCornerShape(50), color = sem.ochreWash) {
                                Text(
                                    "Hindsight Bias ${report.hindsightBiasPct}%",
                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily, fontWeight = FontWeight.SemiBold),
                                    color = sem.ochreInk,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }
                        DivergenceForkCanvas(timelines = report.timelines)
                    }
                }
            }

            items(report.timelines, key = { it.id }) { t ->
                val deltaColor = if (t.netScoreDelta > 0) sem.sageInk else if (t.netScoreDelta < 0) sem.terracottaInk else sem.ochreInk
                val sign = if (t.netScoreDelta > 0) "+${t.netScoreDelta}" else "${t.netScoreDelta}"
                SkyGlassCard(cornerRadius = 18.dp) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("Branch ${t.id} · ${t.label}", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold))
                            Text(
                                "$sign net · ${t.plausibilityPct}%",
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily, fontWeight = FontWeight.SemiBold),
                                color = deltaColor
                            )
                        }
                        Text("If: ${t.divergenceMove}", style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium))
                        Text(t.outcomeSummary, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Surface(shape = RoundedCornerShape(10.dp), color = sem.terracottaWash.copy(alpha = 0.6f)) {
                            Text(
                                "Hidden Cost: ${t.hiddenCost}",
                                style = MaterialTheme.typography.labelSmall,
                                color = sem.terracottaInk,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
            }

            item {
                SkyGlassCard(cornerRadius = 20.dp, borderColor = sem.sageBorder) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (report.actualHiddenWins.isNotEmpty()) {
                            Text("Hidden Wins You Kept", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold), color = sem.sageInk)
                            report.actualHiddenWins.forEach { win ->
                                Text("• $win", style = MaterialTheme.typography.bodySmall)
                            }
                            HorizontalDivider(color = sem.hairline)
                        }
                        Text("Zero-Regret Lesson", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold))
                        Text(report.zeroRegretLesson, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        if (report.nextMoveToday.isNotBlank()) {
                            Text("Next Move Today: ${report.nextMoveToday}", style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold), color = sem.accentCyan)
                        }
                        OutlinedButton(
                            onClick = { onSendToChat(report.toMarkdownReport()) },
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("time_machine_send_chat"),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.AutoMirrored.Outlined.Send, contentDescription = "Send to Chat", modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Send Report to Chat")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DivergenceForkCanvas(timelines: List<AlternateTimeline>) {
    val sem = AuraThemeTokens.semantic
    val baseColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.55f)
    Box(
        modifier = Modifier.fillMaxWidth().height(150.dp).clip(RoundedCornerShape(14.dp)).background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f))
    ) {
        Canvas(modifier = Modifier.fillMaxWidth().height(150.dp).padding(16.dp)) {
            val start = Offset(12f, size.height / 2f)
            val endX = size.width - 14f
            // Real timeline line
            drawLine(color = baseColor, start = start, end = Offset(endX, size.height / 2f), strokeWidth = 5f, cap = StrokeCap.Round)
            drawCircle(color = baseColor, radius = 9f, center = start)

            val yTargets = listOf(size.height * 0.14f, size.height * 0.86f, size.height * 0.34f)
            timelines.take(3).forEachIndexed { idx, t ->
                val color = if (t.netScoreDelta > 0) sem.sageInk else if (t.netScoreDelta < 0) sem.terracottaInk else sem.ochreInk
                val targetY = yTargets.getOrElse(idx) { size.height * 0.5f }
                val path = Path().apply {
                    moveTo(start.x, start.y)
                    cubicTo(
                        size.width * 0.35f, start.y,
                        size.width * 0.52f, targetY,
                        endX, targetY
                    )
                }
                drawPath(path = path, color = color, style = Stroke(width = 4.5f, cap = StrokeCap.Round))
                drawCircle(color = color, radius = 8f, center = Offset(endX, targetY))
            }
        }
        Column(
            modifier = Modifier.align(Alignment.CenterStart).padding(start = 12.dp, top = 4.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text("CHOICE", style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily, fontSize = 9.sp), color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

// ---------------------------------------------------------------------------
// 2. LIE & MANIPULATION RADAR — 5-Axis Spider Chart + Ready Replies
// ---------------------------------------------------------------------------

@Composable
fun ManipulationRadarSection(
    report: ManipulationRadarReport?,
    isRunning: Boolean,
    error: String?,
    onRun: (String) -> Unit,
    onSendToChat: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val sem = AuraThemeTokens.semantic
    val clipboard = LocalClipboardManager.current
    var input by remember { mutableStateOf(report?.inputText.orEmpty()) }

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
                            modifier = Modifier.size(36.dp).clip(RoundedCornerShape(11.dp)).background(sem.coralGlow.copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Outlined.Radar, contentDescription = "Manipulation Radar", tint = sem.coralGlow, modifier = Modifier.size(19.dp))
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Lie & Manipulation Radar", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold))
                            Text(
                                "Scans DMs, boss emails, pitches & forwards for guilt, urgency, bait & bluffs.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    OutlinedTextField(
                        value = input,
                        onValueChange = { input = it },
                        modifier = Modifier.fillMaxWidth().testTag("radar_input"),
                        placeholder = { Text("Paste any suspicious message, email, or sales pitch…") },
                        minLines = 3,
                        maxLines = 5,
                        shape = RoundedCornerShape(14.dp)
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = { onRun(input.trim()) },
                            enabled = input.isNotBlank() && !isRunning,
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("radar_run_button"),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            if (isRunning) {
                                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                                Spacer(Modifier.width(8.dp))
                                Text("Scanning…")
                            } else {
                                Text("Scan Message")
                            }
                        }
                        OutlinedButton(
                            onClick = {
                                val sample = "Bro only 2 spots left tonight!! If you really cared about your future you wouldn't overthink ₹9,999. Everyone serious already joined — send screenshot in 15 mins or I give your slot away."
                                input = sample
                                onRun(sample)
                            },
                            enabled = !isRunning,
                            modifier = Modifier.heightIn(min = 48.dp).testTag("radar_demo_button"),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Text("Demo")
                        }
                    }
                    if (!error.isNullOrBlank()) {
                        Text(error, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }

        if (report != null) {
            val verdictColor = when (report.verdict) {
                "CLEAN" -> sem.sageInk
                "CAUTION" -> sem.ochreInk
                else -> sem.terracottaInk
            }
            item {
                SkyGlassCard(cornerRadius = 22.dp) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column {
                                Text("Manipulation Index", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(
                                    "${report.manipulationIndex}/100",
                                    style = MaterialTheme.typography.headlineSmall.copy(fontFamily = MonoFontFamily, fontWeight = FontWeight.Bold),
                                    color = verdictColor
                                )
                            }
                            Surface(shape = RoundedCornerShape(50), color = verdictColor.copy(alpha = 0.14f)) {
                                Text(
                                    report.verdict.replace('_', ' '),
                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily, fontWeight = FontWeight.SemiBold),
                                    color = verdictColor,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                )
                            }
                        }

                        FiveAxisRadarCanvas(axes = report.axisPairs(), fillColor = verdictColor)

                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            report.axisPairs().forEach { (label, score) ->
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text("$score", style = MaterialTheme.typography.labelMedium.copy(fontFamily = MonoFontFamily, fontWeight = FontWeight.Bold), color = verdictColor)
                                    Text(label.substringBefore(' '), style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp), color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }

                        HorizontalDivider(color = sem.hairline)
                        Text("What They Really Want: ${report.trueSummary}", style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium))
                    }
                }
            }

            items(report.flags) { f ->
                SkyGlassCard(cornerRadius = 18.dp, borderColor = sem.terracottaBorder.copy(alpha = 0.6f)) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(f.tactic, style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold), color = sem.terracottaInk)
                            Text("${f.severityPct}%", style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily), color = sem.terracottaInk)
                        }
                        if (f.quote.isNotBlank()) {
                            Text("\"${f.quote}\"", style = MaterialTheme.typography.bodySmall.copy(fontFamily = MonoFontFamily), color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Text(f.decodedIntent, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }

            item {
                SkyGlassCard(cornerRadius = 20.dp) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Ready-to-Send Replies", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold))
                        listOf(
                            "Calm & Firm" to report.replyCalmFirm,
                            "Polite Boundary" to report.replyPoliteBoundary,
                            "Expose & Verify" to report.replyExposeVerify
                        ).forEach { (tone, reply) ->
                            if (reply.isNotBlank()) {
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                                    border = BorderStroke(1.dp, sem.hairline),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(tone, style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold), color = MaterialTheme.colorScheme.primary)
                                            Text(reply, style = MaterialTheme.typography.bodySmall)
                                        }
                                        OutlinedButton(
                                            onClick = { clipboard.setText(AnnotatedString(reply)) },
                                            modifier = Modifier.heightIn(min = 48.dp).testTag("radar_copy_${tone.lowercase().replace(' ', '_')}"),
                                            contentPadding = PaddingValues(horizontal = 10.dp)
                                        ) {
                                            Icon(Icons.Outlined.ContentCopy, contentDescription = "Copy $tone reply", modifier = Modifier.size(16.dp))
                                        }
                                    }
                                }
                            }
                        }
                        OutlinedButton(
                            onClick = { onSendToChat(report.toMarkdownReport()) },
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("radar_send_chat"),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.AutoMirrored.Outlined.Send, contentDescription = "Send to Chat", modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Send Full Scan to Chat")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FiveAxisRadarCanvas(axes: List<Pair<String, Int>>, fillColor: androidx.compose.ui.graphics.Color) {
    val gridColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
    Canvas(modifier = Modifier.fillMaxWidth().height(180.dp)) {
        val center = Offset(size.width / 2f, size.height / 2f)
        val radius = minOf(size.width, size.height) * 0.42f
        val count = axes.size.coerceAtLeast(3)

        // Concentric pentagon rings
        listOf(0.33f, 0.66f, 1f).forEach { level ->
            val ring = Path().apply {
                for (i in 0 until count) {
                    val angle = (-PI / 2.0) + (2.0 * PI * i / count)
                    val px = center.x + (radius * level * cos(angle)).toFloat()
                    val py = center.y + (radius * level * sin(angle)).toFloat()
                    if (i == 0) moveTo(px, py) else lineTo(px, py)
                }
                close()
            }
            drawPath(ring, color = gridColor, style = Stroke(width = 2f))
        }

        // Spokes
        for (i in 0 until count) {
            val angle = (-PI / 2.0) + (2.0 * PI * i / count)
            val px = center.x + (radius * cos(angle)).toFloat()
            val py = center.y + (radius * sin(angle)).toFloat()
            drawLine(gridColor, start = center, end = Offset(px, py), strokeWidth = 1.5f)
        }

        // Data polygon
        val poly = Path().apply {
            axes.forEachIndexed { i, (_, score) ->
                val norm = (score.coerceIn(5, 100) / 100f)
                val angle = (-PI / 2.0) + (2.0 * PI * i / count)
                val px = center.x + (radius * norm * cos(angle)).toFloat()
                val py = center.y + (radius * norm * sin(angle)).toFloat()
                if (i == 0) moveTo(px, py) else lineTo(px, py)
            }
            close()
        }
        drawPath(poly, color = fillColor.copy(alpha = 0.22f))
        drawPath(poly, color = fillColor, style = Stroke(width = 4f))
        axes.forEachIndexed { i, (_, score) ->
            val norm = (score.coerceIn(5, 100) / 100f)
            val angle = (-PI / 2.0) + (2.0 * PI * i / count)
            val px = center.x + (radius * norm * cos(angle)).toFloat()
            val py = center.y + (radius * norm * sin(angle)).toFloat()
            drawCircle(fillColor, radius = 6f, center = Offset(px, py))
        }
    }
}

// ---------------------------------------------------------------------------
// 3. INVERSION & CHAOS ARCHITECT — Munger Anti-Plan + Shock Survival Bars
// ---------------------------------------------------------------------------

@Composable
fun ChaosLabSection(
    report: ChaosLabReport?,
    isRunning: Boolean,
    error: String?,
    onRun: (String) -> Unit,
    onSendToChat: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val sem = AuraThemeTokens.semantic
    var goal by remember { mutableStateOf(report?.goal.orEmpty()) }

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
                            Icon(Icons.Outlined.Bolt, contentDescription = "Chaos Lab", tint = sem.ochreInk, modifier = Modifier.size(19.dp))
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Inversion & Chaos Architect", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold))
                            Text(
                                "Solves goals backwards (how to guarantee failure) & hits them with chaos shocks.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    OutlinedTextField(
                        value = goal,
                        onValueChange = { goal = it },
                        modifier = Modifier.fillMaxWidth().testTag("chaos_input"),
                        placeholder = { Text("e.g. Grow my Android app to 10,000 real users in 6 months…") },
                        minLines = 2,
                        maxLines = 4,
                        shape = RoundedCornerShape(14.dp)
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = { onRun(goal.trim()) },
                            enabled = goal.isNotBlank() && !isRunning,
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("chaos_run_button"),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            if (isRunning) {
                                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                                Spacer(Modifier.width(8.dp))
                                Text("Stress-testing…")
                            } else {
                                Text("Invert & Stress-Test")
                            }
                        }
                        OutlinedButton(
                            onClick = {
                                val sample = "Launch my Android app and reach 10,000 real monthly active users with zero ad budget in 6 months"
                                goal = sample
                                onRun(sample)
                            },
                            enabled = !isRunning,
                            modifier = Modifier.heightIn(min = 48.dp).testTag("chaos_demo_button"),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Text("Demo")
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
                val fragColor = if (report.fragilityScore >= 65) sem.terracottaInk else if (report.fragilityScore >= 35) sem.ochreInk else sem.sageInk
                SkyGlassCard(cornerRadius = 22.dp) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("Fragility Score", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(
                                "${report.fragilityScore}/100",
                                style = MaterialTheme.typography.titleLarge.copy(fontFamily = MonoFontFamily, fontWeight = FontWeight.Bold),
                                color = fragColor
                            )
                        }
                        Text(report.inversionHeadline, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium))
                        if (report.dailyNonNegotiable.isNotBlank()) {
                            Surface(shape = RoundedCornerShape(12.dp), color = sem.sageWash) {
                                Row(modifier = Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Icon(Icons.Outlined.Shield, contentDescription = "Daily rule", tint = sem.sageInk, modifier = Modifier.size(16.dp))
                                    Text(report.dailyNonNegotiable, style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold), color = sem.sageInk)
                                }
                            }
                        }
                    }
                }
            }

            if (report.shocks.isNotEmpty()) {
                item {
                    SkyGlassCard(cornerRadius = 20.dp) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("Chaos Shock Survival", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold))
                            report.shocks.forEach { sh ->
                                val barColor = when (sh.status) {
                                    "ANTI_FRAGILE" -> sem.sageInk
                                    "BROKEN" -> sem.terracottaInk
                                    else -> sem.ochreInk
                                }
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                        Text(sh.shockName, style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold))
                                        Text("${sh.status.replace('_', ' ')} · ${sh.survivalPct}%", style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily), color = barColor)
                                    }
                                    Box(modifier = Modifier.fillMaxWidth().height(8.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceVariant)) {
                                        Box(modifier = Modifier.fillMaxWidth(sh.survivalPct.coerceIn(4, 100) / 100f).height(8.dp).clip(CircleShape).background(barColor))
                                    }
                                    Text("Pivot: ${sh.emergencyPivot}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                }
            }

            items(report.sabotages, key = { it.rank }) { s ->
                SkyGlassCard(cornerRadius = 18.dp) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Sabotage #${s.rank}", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold), color = sem.terracottaInk)
                            Text("${s.likelihoodPct}% likely", style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily), color = sem.terracottaInk)
                        }
                        Text(s.howToDestroy, style = MaterialTheme.typography.bodySmall)
                        Surface(shape = RoundedCornerShape(10.dp), color = sem.sageWash.copy(alpha = 0.7f)) {
                            Text(
                                "Hard Rule: ${s.hardGuardrail}",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = sem.sageInk,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
            }

            item {
                OutlinedButton(
                    onClick = { onSendToChat(report.toMarkdownReport()) },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("chaos_send_chat"),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.AutoMirrored.Outlined.Send, contentDescription = "Send to Chat", modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Send Inversion Plan to Chat")
                }
            }
        }
    }
}
