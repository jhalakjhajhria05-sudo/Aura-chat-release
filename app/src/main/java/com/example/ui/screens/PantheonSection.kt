package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Balance
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.Gavel
import androidx.compose.material.icons.outlined.Slideshow
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.MindOSFrontierEngine
import com.example.core.PantheonPersona
import com.example.core.PantheonSession
import com.example.core.PantheonTurn
import com.example.ui.components.SkyGlassCard
import com.example.ui.theme.AuraThemeTokens
import com.example.ui.theme.MonoFontFamily
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PantheonSection(
    session: PantheonSession?,
    isRunning: Boolean,
    error: String?,
    onStartDebate: (dilemma: String, personas: List<PantheonPersona>, ruthless: Boolean) -> Unit,
    onSendToChat: (String) -> Unit,
    onBuildPptx: (String, String) -> Unit,
    modifier: Modifier = Modifier
) {
    val sem = AuraThemeTokens.semantic
    val presets = MindOSFrontierEngine.PRESET_PERSONAS
    var dilemma by remember { mutableStateOf("") }
    var ruthless by remember { mutableStateOf(true) }
    var autoExperts by remember { mutableStateOf(true) }
    var selectedPersonaFilter by remember(session) { mutableStateOf<String?>(null) }
    val pickedIds = remember {
        mutableStateListOf("jobs", "marcus", "vc", "redteam")
    }

    val quickPrompts = remember {
        listOf(
            "Launch my startup MVP now vs spend 4 months polishing?",
            "Should a CS student go deep in AI agents or systems eng?",
            "Raise VC funding vs stay bootstrapped & profitable?"
        )
    }

    LazyColumn(
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SkyGlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 22.dp) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(sem.terracottaWash),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Outlined.Gavel,
                                contentDescription = "The Pantheon War Room",
                                tint = sem.terracottaInk,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                "4-Mind Debate",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold)
                            )
                            Text(
                                "4 experts debate your question & help you decide",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    OutlinedTextField(
                        value = dilemma,
                        onValueChange = { dilemma = it },
                        placeholder = {
                            Text(
                                "Ask any big decision (e.g. job vs startup, study plan)…",
                                style = MaterialTheme.typography.bodyMedium
                            )
                        },
                        minLines = 2,
                        maxLines = 4,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("pantheon_dilemma_input")
                    )

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        quickPrompts.forEach { sample ->
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                border = BorderStroke(1.dp, sem.hairline),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .clip(RoundedCornerShape(50))
                                    .clickable { dilemma = sample }
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier.padding(horizontal = 12.dp)
                                ) {
                                    Text(
                                        sample,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            if (autoExperts) "Experts: Auto-Matched to Query" else "Pick 4 Experts (${pickedIds.size}/4)",
                            style = MaterialTheme.typography.labelMedium.copy(fontFamily = MonoFontFamily),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        FilterChip(
                            selected = autoExperts,
                            onClick = { autoExperts = !autoExperts },
                            leadingIcon = {
                                Icon(
                                    Icons.Outlined.AutoAwesome,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            },
                            label = {
                                Text(if (autoExperts) "Auto AI" else "Manual")
                            },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("pantheon_auto_experts_chip")
                        )
                    }

                    if (autoExperts) {
                        Text(
                            "AI automatically picks 4 specialists tailored to your exact question (e.g. doctors for health, mentors for exams, architects for tech).",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            presets.forEach { persona ->
                                val isSelected = persona.id in pickedIds
                                FilterChip(
                                    selected = isSelected,
                                    onClick = {
                                        if (isSelected) {
                                            if (pickedIds.size > 2) pickedIds.remove(persona.id)
                                        } else {
                                            if (pickedIds.size >= 4) pickedIds.removeAt(0)
                                            pickedIds.add(persona.id)
                                        }
                                    },
                                    label = {
                                        Text(
                                            persona.name,
                                            style = MaterialTheme.typography.labelMedium
                                        )
                                    },
                                    modifier = Modifier.heightIn(min = 48.dp)
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        FilterChip(
                            selected = ruthless,
                            onClick = { ruthless = !ruthless },
                            leadingIcon = {
                                Icon(
                                    Icons.Outlined.Bolt,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            },
                            label = {
                                Text(if (ruthless) "Honest & Direct" else "Calm")
                            },
                            modifier = Modifier.heightIn(min = 48.dp)
                        )
                        Spacer(modifier = Modifier.weight(1f))
                        Button(
                            onClick = {
                                val chosen = if (autoExperts) emptyList() else presets.filter { it.id in pickedIds }
                                if (dilemma.isNotBlank() && (autoExperts || chosen.isNotEmpty())) {
                                    onStartDebate(dilemma.trim(), chosen, ruthless)
                                }
                            },
                            enabled = !isRunning && dilemma.isNotBlank(),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.onSurface,
                                contentColor = MaterialTheme.colorScheme.surface
                            ),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("pantheon_start_button")
                        ) {
                            if (isRunning) {
                                CircularProgressIndicator(
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.surface,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Debating…")
                            } else {
                                Icon(Icons.Outlined.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Start Debate")
                            }
                        }
                    }

                    if (!error.isNullOrBlank()) {
                        Text(
                            error,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }
        }

        if (session != null) {
            // Live Tension Arena Canvas
            item {
                SkyGlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 22.dp) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                "WHO AGREES & DISAGREES",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = MonoFontFamily,
                                    letterSpacing = 1.sp
                                ),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                "${session.latencyMs / 1000.0}s · ${session.turns.size} points",
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        PantheonArenaCanvas(
                            personas = session.personas,
                            turns = session.turns,
                            highlightPersonaId = selectedPersonaFilter,
                            clashColor = sem.terracottaInk,
                            allyColor = sem.sageInk,
                            neutralColor = sem.hairline,
                            ringColor = MaterialTheme.colorScheme.primary
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                "━━ Disagree",
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                                color = sem.terracottaInk
                            )
                            Text(
                                "╌╌ Agree",
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                                color = sem.sageInk
                            )
                            Spacer(modifier = Modifier.weight(1f))
                            Text(
                                "Agreement ${session.verdict.consensusScore}%",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = MonoFontFamily,
                                    fontWeight = FontWeight.SemiBold
                                ),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }

                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            FilterChip(
                                selected = selectedPersonaFilter == null,
                                onClick = { selectedPersonaFilter = null },
                                label = { Text("All") },
                                modifier = Modifier.heightIn(min = 48.dp)
                            )
                            session.personas.forEach { p ->
                                FilterChip(
                                    selected = selectedPersonaFilter == p.id,
                                    onClick = {
                                        selectedPersonaFilter = if (selectedPersonaFilter == p.id) null else p.id
                                    },
                                    label = { Text(p.monogram) },
                                    modifier = Modifier.heightIn(min = 48.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Chief Justice Verdict
            item {
                SkyGlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 22.dp) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                Icons.Outlined.Balance,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                "CHIEF JUSTICE · ${session.verdict.winnerLabel.uppercase()} (${session.verdict.consensusScore}%)",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = MonoFontFamily,
                                    fontWeight = FontWeight.SemiBold,
                                    letterSpacing = 0.6.sp
                                ),
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Text(
                            session.verdict.executiveVerdict,
                            style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 21.sp),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        if (session.verdict.flipCondition.isNotBlank()) {
                            HorizontalDivider(color = sem.hairline)
                            Text(
                                "WHAT FLIPS THIS",
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                                color = sem.ochreInk
                            )
                            Text(session.verdict.flipCondition, style = MaterialTheme.typography.bodySmall)
                        }
                        if (session.verdict.safeTest.isNotBlank()) {
                            HorizontalDivider(color = sem.hairline)
                            Text(
                                "SAFE TEST FIRST",
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                                color = sem.sageInk
                            )
                            Text(session.verdict.safeTest, style = MaterialTheme.typography.bodySmall)
                        }
                        if (session.verdict.blindSpotsCaught.isNotEmpty()) {
                            HorizontalDivider(color = sem.hairline)
                            Text(
                                "THINGS YOU MISSED",
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                                color = sem.terracottaInk
                            )
                            session.verdict.blindSpotsCaught.forEach { b ->
                                Text("• $b", style = MaterialTheme.typography.bodySmall)
                            }
                        }
                        if (session.verdict.nextActions.isNotEmpty()) {
                            HorizontalDivider(color = sem.hairline)
                            Text(
                                "WHAT TO DO NEXT",
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                                color = sem.sageInk
                            )
                            session.verdict.nextActions.forEachIndexed { idx, step ->
                                Text("${idx + 1}. $step", style = MaterialTheme.typography.bodySmall)
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = { onSendToChat(session.toMarkdownReport()) },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                            ) {
                                Text("Send to Chat", style = MaterialTheme.typography.labelMedium)
                            }
                            Button(
                                onClick = {
                                    onBuildPptx(
                                        "Debate Verdict: ${session.dilemma.take(38)}",
                                        session.toMarkdownReport()
                                    )
                                },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                            ) {
                                Icon(Icons.Outlined.Slideshow, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Make PPT", style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }
                }
            }

            // Round-by-round transcript
            val filteredTurns = session.turns.filter {
                selectedPersonaFilter == null || it.personaId == selectedPersonaFilter || it.targetPersonaId == selectedPersonaFilter
            }
            items(filteredTurns, key = { "${it.round}_${it.personaId}_${it.quote.hashCode()}" }) { turn ->
                val targetName = session.personas.firstOrNull { it.id == turn.targetPersonaId }?.name
                PantheonTurnCard(turn = turn, targetName = targetName)
            }
        }
    }
}

@Composable
private fun PantheonArenaCanvas(
    personas: List<PantheonPersona>,
    turns: List<PantheonTurn>,
    highlightPersonaId: String?,
    clashColor: Color,
    allyColor: Color,
    neutralColor: Color,
    ringColor: Color
) {
    val infinite = rememberInfiniteTransition(label = "arena_pulse")
    val phase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(2400, easing = LinearEasing), RepeatMode.Restart),
        label = "arena_phase"
    )
    val onSurface = MaterialTheme.colorScheme.onSurface
    val surface = MaterialTheme.colorScheme.surface

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(210.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.25f))
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val cx = size.width / 2f
            val cy = size.height / 2f
            val arenaR = min(size.width, size.height) * 0.34f
            val count = personas.size.coerceAtLeast(1)

            // Outer orbital guide
            drawCircle(
                color = neutralColor.copy(alpha = 0.55f),
                radius = arenaR,
                center = Offset(cx, cy),
                style = Stroke(width = 1.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f)))
            )

            val coords = personas.mapIndexed { idx, p ->
                val angle = (2.0 * PI * idx) / count - PI / 2.0 + PI / 4.0
                p.id to Offset(
                    cx + (cos(angle) * arenaR).toFloat(),
                    cy + (sin(angle) * arenaR).toFloat()
                )
            }.toMap()

            // Tension arcs
            turns.forEach { t ->
                val toId = t.targetPersonaId ?: return@forEach
                val start = coords[t.personaId] ?: return@forEach
                val end = coords[toId] ?: return@forEach
                val active = highlightPersonaId == null || highlightPersonaId == t.personaId || highlightPersonaId == toId
                val arcColor = when (t.relation) {
                    "CLASH" -> clashColor
                    "ALLY" -> allyColor
                    else -> neutralColor
                }.copy(alpha = if (active) 0.72f else 0.14f)

                val mid = Offset(
                    (start.x + end.x) / 2f + (cx - (start.x + end.x) / 2f) * 0.32f,
                    (start.y + end.y) / 2f + (cy - (start.y + end.y) / 2f) * 0.32f
                )
                val path = Path().apply {
                    moveTo(start.x, start.y)
                    quadraticTo(mid.x, mid.y, end.x, end.y)
                }
                drawPath(
                    path = path,
                    color = arcColor,
                    style = Stroke(
                        width = if (t.relation == "CLASH") 2.2.dp.toPx() else 1.6.dp.toPx(),
                        cap = StrokeCap.Round,
                        pathEffect = if (t.relation == "ALLY") PathEffect.dashPathEffect(floatArrayOf(10f, 6f), phase * 32f) else null
                    )
                )
            }

            // Persona orbs with conviction halo
            personas.forEach { p ->
                val center = coords[p.id] ?: return@forEach
                val avgConviction = turns.filter { it.personaId == p.id }
                    .map { it.conviction }.average().takeIf { !it.isNaN() }?.toFloat() ?: 70f
                val isHighlighted = highlightPersonaId == null || highlightPersonaId == p.id
                val nodeR = 20.dp.toPx()

                drawCircle(
                    color = ringColor.copy(alpha = if (isHighlighted) 0.18f else 0.05f),
                    radius = nodeR + 5.dp.toPx() + phase * 3.dp.toPx(),
                    center = center
                )
                drawCircle(
                    color = surface,
                    radius = nodeR,
                    center = center
                )
                drawCircle(
                    color = if (isHighlighted) ringColor else neutralColor,
                    radius = nodeR,
                    center = center,
                    style = Stroke(width = 2.dp.toPx())
                )
                // Conviction arc sweep
                drawArc(
                    color = onSurface.copy(alpha = if (isHighlighted) 0.85f else 0.25f),
                    startAngle = -90f,
                    sweepAngle = (avgConviction / 100f) * 360f,
                    useCenter = false,
                    topLeft = Offset(center.x - nodeR, center.y - nodeR),
                    size = androidx.compose.ui.geometry.Size(nodeR * 2, nodeR * 2),
                    style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round)
                )
            }
        }
        // Overlay crisp persona monogram labels
        val count = personas.size.coerceAtLeast(1)
        personas.forEachIndexed { idx, p ->
            val align = when (idx % 4) {
                0 -> Alignment.BottomEnd
                1 -> Alignment.BottomStart
                2 -> Alignment.TopStart
                else -> Alignment.TopEnd
            }
            Text(
                text = "${p.monogram} · ${p.name.substringBefore(' ')}",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = MonoFontFamily,
                    fontWeight = if (highlightPersonaId == p.id) FontWeight.Bold else FontWeight.Medium
                ),
                color = MaterialTheme.colorScheme.onSurface.copy(
                    alpha = if (highlightPersonaId == null || highlightPersonaId == p.id) 0.9f else 0.35f
                ),
                modifier = Modifier
                    .align(align)
                    .padding(horizontal = 12.dp, vertical = 10.dp)
            )
        }
    }
}

@Composable
private fun PantheonTurnCard(turn: PantheonTurn, targetName: String?) {
    val sem = AuraThemeTokens.semantic
    val accent = when (turn.relation) {
        "CLASH" -> sem.terracottaInk
        "ALLY" -> sem.sageInk
        else -> MaterialTheme.colorScheme.primary
    }
    SkyGlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 18.dp) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "R${turn.round} · ${turn.personaName}",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold)
                )
                Surface(
                    shape = RoundedCornerShape(50),
                    color = accent.copy(alpha = 0.14f)
                ) {
                    Text(
                        "${turn.stance} · ${turn.conviction}%",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = MonoFontFamily,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = accent,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }
            AnimatedVisibility(visible = !targetName.isNullOrBlank()) {
                Text(
                    text = "${if (turn.relation == "ALLY") "Agreed with" else "Disagreed with"} $targetName",
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                    color = accent
                )
            }
            Text(
                "\"${turn.quote}\"",
                style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 20.sp),
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}
