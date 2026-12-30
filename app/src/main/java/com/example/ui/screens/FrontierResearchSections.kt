package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Psychology
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.Timeline
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.AuraReleaseManifest
import com.example.core.BacktrackReport
import com.example.core.PreMortemNode
import com.example.core.PreMortemReport
import com.example.core.RedTeamSession
import com.example.ui.components.SkyGlassCard
import com.example.ui.theme.AuraThemeTokens
import com.example.ui.theme.MonoFontFamily
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin

// ---------------------------------------------------------------------------
// 1. RED-TEAM ARENA — Adversarial Self-Play Attack & Harden
// ---------------------------------------------------------------------------

@Composable
fun RedTeamSection(
    session: RedTeamSession?,
    isRunning: Boolean,
    error: String?,
    onRun: (String, String) -> Unit,
    onSendToChat: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val sem = AuraThemeTokens.semantic
    val focuses = remember { listOf("General", "Code/Security", "Business/Pitch", "Contract/Legal", "Exam/Essay") }
    var target by remember { mutableStateOf(session?.target.orEmpty()) }
    var focus by remember { mutableStateOf(session?.focus ?: "General") }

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
                            modifier = Modifier
                                .size(36.dp)
                                .clip(RoundedCornerShape(11.dp))
                                .background(sem.terracottaWash),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Outlined.Shield, contentDescription = "Red-Team Arena", tint = sem.terracottaInk, modifier = Modifier.size(19.dp))
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Red-Team Arena", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold))
                            Text(
                                "AI attacks your idea/code first, patches flaws, then scores before vs after.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        focuses.forEach { label ->
                            FilterChip(
                                selected = focus == label,
                                onClick = { focus = label },
                                label = { Text(label, style = MaterialTheme.typography.labelSmall) },
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("red_team_focus_${label.lowercase().replace("/", "_")}")
                            )
                        }
                    }

                    OutlinedTextField(
                        value = target,
                        onValueChange = { target = it },
                        label = { Text("Paste idea, pitch, code, or contract") },
                        placeholder = { Text("e.g. Launch a ₹99/mo study app for JEE students using...") },
                        minLines = 3,
                        maxLines = 6,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth().testTag("red_team_input")
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Button(
                            onClick = { if (target.isNotBlank()) onRun(target.trim(), focus) },
                            enabled = !isRunning && target.isNotBlank(),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("red_team_run_button")
                        ) {
                            if (isRunning) {
                                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                                Spacer(Modifier.width(8.dp))
                                Text("Attacking & patching…")
                            } else {
                                Icon(Icons.Outlined.Security, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Launch Red-Team Duel")
                            }
                        }
                    }

                    if (!error.isNullOrBlank()) {
                        Text(error, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }

        if (session != null) {
            item {
                val beforeAnim by animateFloatAsState(session.robustnessBefore / 100f, tween(500), label = "rtBefore")
                val afterAnim by animateFloatAsState(session.robustnessAfter / 100f, tween(700), label = "rtAfter")
                SkyGlassCard(cornerRadius = 20.dp) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("ROBUSTNESS SCORE", style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily, letterSpacing = 0.8.sp), color = MaterialTheme.colorScheme.onSurfaceVariant)
                        ScoreBarRow("Before attack", session.robustnessBefore, beforeAnim, sem.terracottaInk)
                        ScoreBarRow("After patching", session.robustnessAfter, afterAnim, sem.sageInk)
                        HorizontalDivider(color = sem.hairline)
                        Text(session.judgeVerdict, style = MaterialTheme.typography.bodyMedium)
                        OutlinedButton(
                            onClick = { onSendToChat(session.toMarkdownReport()) },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("red_team_send_chat")
                        ) {
                            Icon(Icons.AutoMirrored.Outlined.Send, contentDescription = null, modifier = Modifier.size(15.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Send Report to Chat")
                        }
                    }
                }
            }

            items(session.clashes) { clash ->
                val sevTint = when (clash.severity) {
                    "CRITICAL" -> sem.terracottaInk
                    "HIGH" -> sem.ochreInk
                    else -> sem.accentCyan
                }
                val sevWash = when (clash.severity) {
                    "CRITICAL" -> sem.terracottaWash
                    "HIGH" -> sem.ochreWash
                    else -> sem.accentCyan.copy(alpha = 0.14f)
                }
                SkyGlassCard(cornerRadius = 18.dp) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Surface(shape = RoundedCornerShape(50), color = sevWash) {
                                Text(
                                    "R${clash.round} · ${clash.severity}",
                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily, fontWeight = FontWeight.SemiBold),
                                    color = sevTint,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                            Text(clash.exploitTitle, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold), modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(clash.status, style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily), color = sem.sageInk)
                        }
                        Text("⚔ Attack: ${clash.attack}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface)
                        Surface(shape = RoundedCornerShape(12.dp), color = sem.sageWash.copy(alpha = 0.55f)) {
                            Text(
                                "🛡 Patch: ${clash.defensePatch}",
                                style = MaterialTheme.typography.bodySmall,
                                color = sem.sageInk,
                                modifier = Modifier.fillMaxWidth().padding(10.dp)
                            )
                        }
                    }
                }
            }

            if (session.hardenedVersion.isNotBlank()) {
                item {
                    SkyGlassCard(cornerRadius = 18.dp) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("BATTLE-TESTED VERSION", style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily, letterSpacing = 0.8.sp), color = sem.sageInk)
                            Text(session.hardenedVersion, style = MaterialTheme.typography.bodyMedium)
                            if (session.remainingBlindSpots.isNotEmpty()) {
                                Spacer(Modifier.height(4.dp))
                                Text("Still watch out for:", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold), color = sem.ochreInk)
                                session.remainingBlindSpots.forEach {
                                    Text("• $it", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------
// 2. PRE-MORTEM X-RAY — Reverse Causal Failure Graph & Tripwires
// ---------------------------------------------------------------------------

@Composable
fun PreMortemSection(
    report: PreMortemReport?,
    isRunning: Boolean,
    error: String?,
    onRun: (String, String) -> Unit,
    onSendToChat: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val sem = AuraThemeTokens.semantic
    val horizons = remember { listOf("30 Days", "6 Months", "1 Year", "3 Years") }
    var plan by remember { mutableStateOf(report?.plan.orEmpty()) }
    var horizon by remember { mutableStateOf(report?.horizon ?: "6 Months") }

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
                            modifier = Modifier
                                .size(36.dp)
                                .clip(RoundedCornerShape(11.dp))
                                .background(sem.ochreWash),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Outlined.WarningAmber, contentDescription = "Pre-Mortem X-Ray", tint = sem.ochreInk, modifier = Modifier.size(19.dp))
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Pre-Mortem X-Ray", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold))
                            Text(
                                "Assumes your plan already failed in the future & traces the causal chain back to today.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        horizons.forEach { label ->
                            FilterChip(
                                selected = horizon == label,
                                onClick = { horizon = label },
                                label = { Text(label, style = MaterialTheme.typography.labelSmall) },
                                modifier = Modifier.heightIn(min = 48.dp).testTag("premortem_horizon_${label.lowercase().replace(" ", "_")}")
                            )
                        }
                    }

                    OutlinedTextField(
                        value = plan,
                        onValueChange = { plan = it },
                        label = { Text("Describe your plan, launch, exam prep, or goal") },
                        placeholder = { Text("e.g. Quit my coaching and self-study for NEET with YouTube...") },
                        minLines = 3,
                        maxLines = 6,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth().testTag("premortem_input")
                    )

                    Button(
                        onClick = { if (plan.isNotBlank()) onRun(plan.trim(), horizon) },
                        enabled = !isRunning && plan.isNotBlank(),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("premortem_run_button")
                    ) {
                        if (isRunning) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                            Spacer(Modifier.width(8.dp))
                            Text("Running failure autopsy…")
                        } else {
                            Icon(Icons.Outlined.Timeline, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Simulate Failure & Map Causes")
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
                val riskAnim by animateFloatAsState(report.failureProbability / 100f, tween(650), label = "pmRisk")
                SkyGlassCard(cornerRadius = 20.dp) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("FAILURE AUTOPSY · ${report.horizon.uppercase()}", style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily, letterSpacing = 0.8.sp), color = sem.terracottaInk)
                        ScoreBarRow("Estimated failure risk", report.failureProbability, riskAnim, sem.terracottaInk)
                        Text(report.autopsyHeadline, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium))

                        if (report.nodes.size >= 2) {
                            CausalFailureGraphCanvas(
                                nodes = report.nodes,
                                links = report.links.map { it.fromId to it.toId },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(148.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f))
                            )
                        }

                        if (report.immediateFix.isNotBlank()) {
                            Surface(shape = RoundedCornerShape(12.dp), color = sem.sageWash.copy(alpha = 0.55f)) {
                                Text(
                                    "Do this today: ${report.immediateFix}",
                                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                                    color = sem.sageInk,
                                    modifier = Modifier.fillMaxWidth().padding(10.dp)
                                )
                            }
                        }

                        OutlinedButton(
                            onClick = { onSendToChat(report.toMarkdownReport()) },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("premortem_send_chat")
                        ) {
                            Icon(Icons.AutoMirrored.Outlined.Send, contentDescription = null, modifier = Modifier.size(15.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Send Autopsy to Chat")
                        }
                    }
                }
            }

            items(report.nodes, key = { it.id }) { node ->
                val catTint = when (node.category) {
                    "Fatal" -> sem.terracottaInk
                    "Root" -> sem.ochreInk
                    else -> sem.accentCyan
                }
                SkyGlassCard(cornerRadius = 18.dp) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                            Text(node.label, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold), modifier = Modifier.weight(1f))
                            Text("${node.category.uppercase()} · ${node.probability}%", style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily, fontWeight = FontWeight.SemiBold), color = catTint)
                        }
                        if (node.symptom.isNotBlank()) {
                            Text(node.symptom, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Text("Tripwire: ${node.tripwire}", style = MaterialTheme.typography.bodySmall, color = sem.ochreInk)
                        Text("Kill-switch: ${node.killSwitch}", style = MaterialTheme.typography.bodySmall, color = sem.sageInk)
                    }
                }
            }
        }
    }
}

@Composable
private fun CausalFailureGraphCanvas(
    nodes: List<PreMortemNode>,
    links: List<Pair<String, String>>,
    modifier: Modifier = Modifier
) {
    val sem = AuraThemeTokens.semantic
    val lineColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f)
    val labelColor = MaterialTheme.colorScheme.surface
    Box(modifier = modifier) {
        Canvas(modifier = Modifier.matchParentSize()) {
            if (nodes.isEmpty()) return@Canvas
            val padX = 48f
            val stepX = if (nodes.size > 1) (size.width - padX * 2f) / (nodes.size - 1) else 0f
            val positions = nodes.mapIndexed { idx, n ->
                val yRatio = when (n.category) {
                    "Root" -> 0.34f
                    "Fatal" -> 0.68f
                    else -> if (idx % 2 == 0) 0.58f else 0.38f
                }
                n.id to Offset(padX + idx * stepX, size.height * yRatio)
            }.toMap()

            links.forEach { (from, to) ->
                val a = positions[from] ?: return@forEach
                val b = positions[to] ?: return@forEach
                drawLine(lineColor, a, b, strokeWidth = 4f, cap = StrokeCap.Round)
                val angle = atan2((b.y - a.y).toDouble(), (b.x - a.x).toDouble())
                val tip = Offset(b.x - cos(angle).toFloat() * 24f, b.y - sin(angle).toFloat() * 24f)
                val path = Path().apply {
                    moveTo(tip.x, tip.y)
                    lineTo(tip.x - cos(angle - 0.55).toFloat() * 14f, tip.y - sin(angle - 0.55).toFloat() * 14f)
                    lineTo(tip.x - cos(angle + 0.55).toFloat() * 14f, tip.y - sin(angle + 0.55).toFloat() * 14f)
                    close()
                }
                drawPath(path, lineColor)
            }

            nodes.forEach { n ->
                val center = positions[n.id] ?: return@forEach
                val fill = when (n.category) {
                    "Fatal" -> sem.terracottaInk
                    "Root" -> sem.ochreInk
                    else -> sem.accentCyan
                }
                drawCircle(color = fill, radius = 22f, center = center)
                drawCircle(color = labelColor, radius = 22f, center = center, style = Stroke(width = 3f))
            }
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomCenter)
                .padding(horizontal = 8.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            nodes.forEachIndexed { idx, n ->
                Text(
                    text = "${idx + 1}. ${n.label.take(10)}",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp, fontFamily = MonoFontFamily),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
            }
        }
    }
}

// ---------------------------------------------------------------------------
// 3. LOGIC BACKTRACK LAB — Step-Level Process Reward & ASTRO Backtracking
// ---------------------------------------------------------------------------

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BacktrackSection(
    report: BacktrackReport?,
    isRunning: Boolean,
    error: String?,
    onRun: (String) -> Unit,
    onSendToChat: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val sem = AuraThemeTokens.semantic
    var input by remember { mutableStateOf(report?.prompt.orEmpty()) }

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
                            modifier = Modifier
                                .size(36.dp)
                                .clip(RoundedCornerShape(11.dp))
                                .background(sem.sageWash),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Outlined.Psychology, contentDescription = "Logic Backtrack Lab", tint = sem.sageInk, modifier = Modifier.size(19.dp))
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Logic Backtrack Lab", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold))
                            Text(
                                "Scores every reasoning step (0–100%), catches the first broken link & rebuilds a verified path.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    OutlinedTextField(
                        value = input,
                        onValueChange = { input = it },
                        label = { Text("Paste any claim, math/logic proof, or strategy") },
                        placeholder = { Text("e.g. Since everyone is buying X, price must double in 3 months...") },
                        minLines = 3,
                        maxLines = 6,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth().testTag("backtrack_input")
                    )

                    Button(
                        onClick = { if (input.isNotBlank()) onRun(input.trim()) },
                        enabled = !isRunning && input.isNotBlank(),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("backtrack_run_button")
                    ) {
                        if (isRunning) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                            Spacer(Modifier.width(8.dp))
                            Text("Verifying steps…")
                        } else {
                            Icon(Icons.Outlined.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Audit & Backtrack Logic")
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
                val confAnim by animateFloatAsState(report.overallConfidence / 100f, tween(600), label = "btConf")
                SkyGlassCard(cornerRadius = 20.dp) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        val breakText = if (report.firstBreakStep > 0) "First break at Step #${report.firstBreakStep}" else "All steps solid"
                        Text("PROCESS REWARD AUDIT · ${breakText.uppercase()}", style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily, letterSpacing = 0.7.sp), color = if (report.firstBreakStep > 0) sem.terracottaInk else sem.sageInk)
                        ScoreBarRow("Overall reasoning score", report.overallConfidence, confAnim, if (report.overallConfidence >= 75) sem.sageInk else sem.ochreInk)
                        if (report.hiddenAssumptions.isNotEmpty()) {
                            Text("Hidden assumptions:", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold))
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                report.hiddenAssumptions.forEach { a ->
                                    Surface(shape = RoundedCornerShape(50), color = sem.ochreWash) {
                                        Text(a, style = MaterialTheme.typography.labelSmall, color = sem.ochreInk, modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp))
                                    }
                                }
                            }
                        }
                        OutlinedButton(
                            onClick = { onSendToChat(report.toMarkdownReport()) },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("backtrack_send_chat")
                        ) {
                            Icon(Icons.AutoMirrored.Outlined.Send, contentDescription = null, modifier = Modifier.size(15.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Send Audit to Chat")
                        }
                    }
                }
            }

            items(report.steps, key = { it.stepNumber }) { step ->
                val tint = when (step.status) {
                    "SOLID" -> sem.sageInk
                    "SHAKY" -> sem.ochreInk
                    else -> sem.terracottaInk
                }
                val icon = when (step.status) {
                    "SOLID" -> Icons.Outlined.CheckCircle
                    "SHAKY" -> Icons.Outlined.WarningAmber
                    else -> Icons.Outlined.ErrorOutline
                }
                val barAnim by animateFloatAsState(step.rewardScore / 100f, tween(500), label = "step_${step.stepNumber}")
                SkyGlassCard(cornerRadius = 18.dp) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(icon, contentDescription = step.status, tint = tint, modifier = Modifier.size(18.dp))
                            Text(
                                "Step ${step.stepNumber} · ${step.status}",
                                style = MaterialTheme.typography.labelMedium.copy(fontFamily = MonoFontFamily, fontWeight = FontWeight.SemiBold),
                                color = tint,
                                modifier = Modifier.weight(1f)
                            )
                            Text("${step.rewardScore}%", style = MaterialTheme.typography.labelMedium.copy(fontFamily = MonoFontFamily, fontWeight = FontWeight.Bold), color = tint)
                        }
                        Box(modifier = Modifier.fillMaxWidth().height(6.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceVariant)) {
                            Box(modifier = Modifier.fillMaxWidth(barAnim.coerceIn(0.02f, 1f)).height(6.dp).clip(CircleShape).background(tint))
                        }
                        Text(step.claim, style = MaterialTheme.typography.bodyMedium)
                        if (step.critique.isNotBlank()) {
                            Text(step.critique, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }

            if (report.backtrackCorrection.isNotBlank() || report.verifiedPath.isNotBlank()) {
                item {
                    SkyGlassCard(cornerRadius = 18.dp) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            if (report.backtrackCorrection.isNotBlank()) {
                                Text("BACKTRACK CORRECTION", style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily, letterSpacing = 0.8.sp), color = sem.ochreInk)
                                Text(report.backtrackCorrection, style = MaterialTheme.typography.bodySmall)
                            }
                            if (report.verifiedPath.isNotBlank()) {
                                Spacer(Modifier.height(4.dp))
                                Text("VERIFIED PATH", style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily, letterSpacing = 0.8.sp), color = sem.sageInk)
                                Text(report.verifiedPath, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ScoreBarRow(label: String, score: Int, progress: Float, tint: Color) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text("$score / 100", style = MaterialTheme.typography.labelMedium.copy(fontFamily = MonoFontFamily, fontWeight = FontWeight.Bold), color = tint)
        }
        Box(modifier = Modifier.fillMaxWidth().height(8.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceVariant)) {
            Box(modifier = Modifier.fillMaxWidth(progress.coerceIn(0.02f, 1f)).height(8.dp).clip(CircleShape).background(tint))
        }
    }
}

// ---------------------------------------------------------------------------
// 4. LIVE "WHAT'S NEW" RELEASE SHEET (reads directly from AuraReleaseManifest)
// ---------------------------------------------------------------------------

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AuraWhatsNewSheet(onDismiss: () -> Unit) {
    val sem = AuraThemeTokens.semantic
    val primary = MaterialTheme.colorScheme.primary
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 22.dp)
                .padding(bottom = 26.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(
                    modifier = Modifier.size(40.dp).clip(RoundedCornerShape(13.dp)).background(primary.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Outlined.AutoAwesome, contentDescription = "What's New", tint = primary, modifier = Modifier.size(20.dp))
                }
                Column {
                    Text("What's New · v${AuraReleaseManifest.CURRENT_VERSION}", style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold))
                    Text("Synced live with Aura's AI memory", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }

            AuraReleaseManifest.releases.forEach { rel ->
                SkyGlassCard(cornerRadius = 18.dp) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("v${rel.version}", style = MaterialTheme.typography.labelLarge.copy(fontFamily = MonoFontFamily, fontWeight = FontWeight.Bold), color = primary)
                            Text(rel.date, style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily), color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Text(rel.headline, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold))
                        rel.features.forEach { f ->
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Top) {
                                Surface(shape = RoundedCornerShape(6.dp), color = sem.sageWash) {
                                    Text(f.tag, style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily, fontSize = 9.sp, fontWeight = FontWeight.SemiBold), color = sem.sageInk, modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp))
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(f.title, style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold))
                                    Text(f.detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                }
            }

            Button(
                onClick = onDismiss,
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.onSurface, contentColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("whats_new_close_button")
            ) {
                Text("Close")
            }
        }
    }
}
