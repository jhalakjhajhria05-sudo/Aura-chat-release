package com.example.ui.screens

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
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountTree
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.Hub
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material.icons.outlined.Slideshow
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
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
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.ChronosSimulation
import com.example.core.SynapseEdgeKind
import com.example.core.SynapseGraph
import com.example.core.SynapseNode
import com.example.core.SynapseNodeType
import com.example.core.TimelineKind
import com.example.ui.components.SkyGlassCard
import com.example.ui.theme.AuraThemeTokens
import com.example.ui.theme.MonoFontFamily
import kotlin.math.hypot

// ---------------------------------------------------------------------------
// CHRONOS — Parallel Multiverse Decision Simulator
// ---------------------------------------------------------------------------

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ChronosSection(
    simulation: ChronosSimulation?,
    isRunning: Boolean,
    error: String?,
    onSimulate: (decision: String, horizon: String, twist: String?) -> Unit,
    onSendToChat: (String) -> Unit,
    onBuildPptx: (String, String) -> Unit,
    modifier: Modifier = Modifier
) {
    val sem = AuraThemeTokens.semantic
    var decision by remember { mutableStateOf("") }
    var horizon by remember { mutableStateOf("1 Year") }
    var twistInput by remember { mutableStateOf("") }
    var selectedKind by remember(simulation) { mutableStateOf(TimelineKind.BASE) }
    val horizons = remember { listOf("30 Days", "1 Year", "5 Years") }
    val primaryColor = MaterialTheme.colorScheme.primary

    val colorForKind: (TimelineKind) -> Color = { kind ->
        when (kind) {
            TimelineKind.BEST -> sem.sageInk
            TimelineKind.BASE -> primaryColor
            TimelineKind.WILDCARD -> sem.ochreInk
            TimelineKind.WORST -> sem.terracottaInk
        }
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
                                .background(sem.accentCyan.copy(alpha = 0.14f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Outlined.AccountTree,
                                contentDescription = "Chronos Multiverse",
                                tint = sem.accentCyan,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                "Future Simulator",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold)
                            )
                            Text(
                                "See 4 possible futures of your choice & test surprises",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    OutlinedTextField(
                        value = decision,
                        onValueChange = { decision = it },
                        placeholder = {
                            Text("Example: What if I start my own business?")
                        },
                        minLines = 2,
                        maxLines = 4,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("chronos_decision_input")
                    )

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        horizons.forEach { h ->
                            FilterChip(
                                selected = horizon == h,
                                onClick = { horizon = h },
                                label = { Text(h) },
                                modifier = Modifier.heightIn(min = 48.dp)
                            )
                        }
                    }

                    Button(
                        onClick = {
                            if (decision.isNotBlank()) {
                                onSimulate(decision.trim(), horizon, null)
                            }
                        },
                        enabled = !isRunning && decision.isNotBlank(),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.onSurface,
                            contentColor = MaterialTheme.colorScheme.surface
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("chronos_simulate_button")
                    ) {
                        if (isRunning) {
                            CircularProgressIndicator(
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.surface,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Checking futures…")
                        } else {
                            Icon(Icons.Outlined.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("See 4 Futures")
                        }
                    }

                    if (!error.isNullOrBlank()) {
                        Text(error, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }

        if (simulation != null && simulation.timelines.isNotEmpty()) {
            item {
                SkyGlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 22.dp) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                "4 POSSIBLE FUTURES · ${simulation.horizon.uppercase()}",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = MonoFontFamily,
                                    letterSpacing = 0.8.sp
                                ),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                "Easy to undo ${simulation.reversibilityScore}%",
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                                color = sem.accentCyan
                            )
                        }

                        // Custom branching tree canvas
                        Canvas(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(165.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.25f))
                        ) {
                            val startX = 28.dp.toPx()
                            val endX = size.width - 28.dp.toPx()
                            val midY = size.height / 2f
                            val laneTop = 26.dp.toPx()
                            val laneGap = (size.height - laneTop * 2) / (simulation.timelines.size - 1).coerceAtLeast(1)

                            simulation.timelines.forEachIndexed { idx, tl ->
                                val targetY = laneTop + idx * laneGap
                                val isSelected = tl.kind == selectedKind
                                val c = colorForKind(tl.kind)
                                val path = Path().apply {
                                    moveTo(startX, midY)
                                    cubicTo(
                                        startX + (endX - startX) * 0.42f, midY,
                                        startX + (endX - startX) * 0.46f, targetY,
                                        endX, targetY
                                    )
                                }
                                drawPath(
                                    path = path,
                                    color = c.copy(alpha = if (isSelected) 0.95f else 0.30f),
                                    style = Stroke(
                                        width = if (isSelected) 3.4.dp.toPx() else 1.8.dp.toPx(),
                                        cap = StrokeCap.Round
                                    )
                                )
                                drawCircle(
                                    color = c.copy(alpha = if (isSelected) 1f else 0.45f),
                                    radius = if (isSelected) 6.5.dp.toPx() else 4.dp.toPx(),
                                    center = Offset(endX, targetY)
                                )
                            }
                            drawCircle(
                                color = Color.White,
                                radius = 6.dp.toPx(),
                                center = Offset(startX, midY)
                            )
                            drawCircle(
                                color = sem.accentCyan,
                                radius = 6.dp.toPx(),
                                center = Offset(startX, midY),
                                style = Stroke(width = 2.5.dp.toPx())
                            )
                        }

                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            simulation.timelines.forEach { tl ->
                                val sel = tl.kind == selectedKind
                                val c = colorForKind(tl.kind)
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = if (sel) c.copy(alpha = 0.16f) else Color.Transparent,
                                    border = BorderStroke(1.dp, if (sel) c else sem.hairline),
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .clip(RoundedCornerShape(50))
                                        .clickable { selectedKind = tl.kind }
                                ) {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier.padding(horizontal = 12.dp)
                                    ) {
                                        Text(
                                            "${tl.kind.label} · ${tl.probabilityPct}%",
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontFamily = MonoFontFamily,
                                                fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium
                                            ),
                                            color = if (sel) c else MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }

                        if (!simulation.activeTwist.isNullOrBlank()) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = sem.ochreWash
                            ) {
                                Text(
                                    "SURPRISE ADDED: ${simulation.activeTwist}",
                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                                    color = sem.ochreInk,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                )
                            }
                        }

                        Text(
                            simulation.strategicRecommendation,
                            style = MaterialTheme.typography.bodySmall.copy(lineHeight = 19.sp),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Active timeline detail card
            val active = simulation.timelines.firstOrNull { it.kind == selectedKind } ?: simulation.timelines.first()
            item {
                val accent = colorForKind(active.kind)
                SkyGlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 22.dp) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                active.title,
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = accent,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                "Risk ${active.regretScore}/100",
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (active.headlineDispatch.isNotBlank()) {
                            Text(
                                "\"${active.headlineDispatch}\"",
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontStyle = FontStyle.Italic,
                                    fontWeight = FontWeight.Medium
                                )
                            )
                        }
                        Text(active.dayInLifeSnapshot, style = MaterialTheme.typography.bodySmall.copy(lineHeight = 19.sp))
                        HorizontalDivider(color = sem.hairline)
                        Text(
                            "What starts this: ${active.butterflyTrigger}",
                            style = MaterialTheme.typography.bodySmall
                        )
                        Text(
                            "What happens next: ${active.secondOrderRipple}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (active.milestones.isNotEmpty()) {
                            HorizontalDivider(color = sem.hairline)
                            active.milestones.forEachIndexed { idx, m ->
                                Text("${idx + 1}. $m", style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }
            }

            // Live Reality Twist Mutator
            item {
                SkyGlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 22.dp) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            "TEST A SURPRISE",
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                            color = sem.ochreInk
                        )
                        OutlinedTextField(
                            value = twistInput,
                            onValueChange = { twistInput = it },
                            placeholder = { Text("e.g. A big competitor launches it for free…") },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = {
                                    if (twistInput.isNotBlank()) {
                                        onSimulate(simulation.decision, simulation.horizon, twistInput.trim())
                                        twistInput = ""
                                    }
                                },
                                enabled = !isRunning && twistInput.isNotBlank(),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                            ) {
                                Icon(Icons.Outlined.Bolt, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Test Twist")
                            }
                            OutlinedButton(
                                onClick = { onSendToChat(simulation.toMarkdownReport()) },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) {
                                Text("Chat")
                            }
                            OutlinedButton(
                                onClick = {
                                    onBuildPptx(
                                        "Chronos: ${simulation.decision.take(36)}",
                                        simulation.toMarkdownReport()
                                    )
                                },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) {
                                Icon(Icons.Outlined.Slideshow, contentDescription = "Export PPTX", modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------
// SYNAPSEWEAVE — Living Gravity Mind-Map & Contradiction Detector
// ---------------------------------------------------------------------------

@Composable
fun SynapseSection(
    graph: SynapseGraph?,
    isRunning: Boolean,
    isDrilling: Boolean,
    error: String?,
    onCrystallize: (String) -> Unit,
    onDrillNode: (String) -> Unit,
    onSendToChat: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val sem = AuraThemeTokens.semantic
    var rawThoughts by remember { mutableStateOf("") }
    var selectedNodeId by remember(graph?.topic) { mutableStateOf<String?>(null) }
    var panX by remember { mutableFloatStateOf(0f) }
    var panY by remember { mutableFloatStateOf(0f) }
    var zoom by remember { mutableFloatStateOf(1f) }
    var canvasSize by remember { mutableStateOf(IntSize.Zero) }

    val primaryColor = MaterialTheme.colorScheme.primary
    val colorForType: (SynapseNodeType) -> Color = { type ->
        when (type) {
            SynapseNodeType.CORE -> primaryColor
            SynapseNodeType.IDEA -> sem.accentCyan
            SynapseNodeType.EVIDENCE -> sem.sageInk
            SynapseNodeType.RISK -> sem.terracottaInk
            SynapseNodeType.ACTION -> sem.ochreInk
        }
    }

    val pulseTransition = rememberInfiniteTransition(label = "synapse_pulse")
    val pulse by pulseTransition.animateFloat(
        initialValue = 0.4f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1100, easing = LinearEasing), RepeatMode.Reverse),
        label = "synapse_alpha"
    )

    LazyColumn(
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SkyGlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 22.dp) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(sem.sageWash),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Outlined.Hub,
                                contentDescription = "SynapseWeave Mind-Map",
                                tint = sem.sageInk,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                "Idea Mind Map",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold)
                            )
                            Text(
                                "Turns rough notes into a clear map & spots conflicts",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    OutlinedTextField(
                        value = rawThoughts,
                        onValueChange = { rawThoughts = it },
                        placeholder = { Text("Paste rough notes, ideas, or any topic…") },
                        minLines = 2,
                        maxLines = 5,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("synapse_thoughts_input")
                    )

                    Button(
                        onClick = {
                            if (rawThoughts.isNotBlank()) {
                                panX = 0f; panY = 0f; zoom = 1f
                                onCrystallize(rawThoughts.trim())
                            }
                        },
                        enabled = !isRunning && rawThoughts.isNotBlank(),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.onSurface,
                            contentColor = MaterialTheme.colorScheme.surface
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("synapse_crystallize_button")
                    ) {
                        if (isRunning) {
                            CircularProgressIndicator(
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.surface,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Building map…")
                        } else {
                            Icon(Icons.Outlined.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Make Mind Map")
                        }
                    }

                    if (!error.isNullOrBlank()) {
                        Text(error, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }

        if (graph != null && graph.nodes.isNotEmpty()) {
            item {
                SkyGlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 22.dp) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    graph.topic,
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    "${graph.nodes.size} nodes · ${graph.edges.size} links",
                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (graph.contradictionCount > 0) {
                                Surface(shape = RoundedCornerShape(50), color = sem.terracottaWash) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(
                                            Icons.Outlined.WarningAmber,
                                            contentDescription = null,
                                            tint = sem.terracottaInk,
                                            modifier = Modifier.size(13.dp)
                                        )
                                        Text(
                                            "${graph.contradictionCount} conflict",
                                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                                            color = sem.terracottaInk
                                        )
                                    }
                                }
                            }
                        }

                        // Interactive Pan/Zoom/Tap Canvas
                        val surfaceColor = MaterialTheme.colorScheme.surface
                        val onSurface = MaterialTheme.colorScheme.onSurface
                        val mapNode = { n: SynapseNode, w: Float, h: Float ->
                            val scale = minOf(w, h) * 0.43f * zoom
                            Offset(w / 2f + panX + n.x * scale, h / 2f + panY + n.y * scale)
                        }

                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(290.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.28f))
                                .onSizeChanged { canvasSize = it }
                                .pointerInput(graph.nodes) {
                                    detectDragGestures { change, drag ->
                                        change.consume()
                                        panX += drag.x
                                        panY += drag.y
                                    }
                                }
                                .pointerInput(graph.nodes, panX, panY, zoom, canvasSize) {
                                    detectTapGestures { tap ->
                                        val w = canvasSize.width.toFloat()
                                        val h = canvasSize.height.toFloat()
                                        val hit = graph.nodes.minByOrNull { n ->
                                            val p = mapNode(n, w, h)
                                            hypot(tap.x - p.x, tap.y - p.y)
                                        }
                                        if (hit != null) {
                                            val p = mapNode(hit, w, h)
                                            if (hypot(tap.x - p.x, tap.y - p.y) <= 36.dp.toPx()) {
                                                selectedNodeId = hit.id
                                            }
                                        }
                                    }
                                }
                        ) {
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                val w = size.width
                                val h = size.height
                                val nodeMap = graph.nodes.associateBy { it.id }

                                // Draw edges
                                graph.edges.forEach { e ->
                                    val from = nodeMap[e.fromId] ?: return@forEach
                                    val to = nodeMap[e.toId] ?: return@forEach
                                    val a = mapNode(from, w, h)
                                    val b = mapNode(to, w, h)
                                    val isHighlight = selectedNodeId == null || selectedNodeId == e.fromId || selectedNodeId == e.toId
                                    val edgeColor = when (e.kind) {
                                        SynapseEdgeKind.SUPPORTS -> sem.sageInk.copy(alpha = if (isHighlight) 0.72f else 0.14f)
                                        SynapseEdgeKind.CONTRADICTS -> sem.terracottaInk.copy(alpha = if (isHighlight) 0.5f + 0.5f * pulse else 0.18f)
                                        SynapseEdgeKind.TRIGGERS -> sem.ochreInk.copy(alpha = if (isHighlight) 0.7f else 0.14f)
                                    }
                                    drawLine(
                                        color = edgeColor,
                                        start = a,
                                        end = b,
                                        strokeWidth = if (e.kind == SynapseEdgeKind.CONTRADICTS) 2.8.dp.toPx() else 1.7.dp.toPx(),
                                        cap = StrokeCap.Round,
                                        pathEffect = when (e.kind) {
                                            SynapseEdgeKind.TRIGGERS -> PathEffect.dashPathEffect(floatArrayOf(10f, 6f))
                                            SynapseEdgeKind.CONTRADICTS -> PathEffect.dashPathEffect(floatArrayOf(6f, 4f))
                                            else -> null
                                        }
                                    )
                                }

                                // Draw nodes
                                graph.nodes.forEach { n ->
                                    val pos = mapNode(n, w, h)
                                    val c = colorForType(n.type)
                                    val isSel = selectedNodeId == n.id
                                    val radius = (11f + n.weight * 9f).dp.toPx()
                                    if (isSel) {
                                        drawCircle(c.copy(alpha = 0.25f), radius + 7.dp.toPx(), pos)
                                    }
                                    drawCircle(surfaceColor, radius, pos)
                                    drawCircle(c, radius, pos, style = Stroke(width = if (isSel) 3.dp.toPx() else 2.dp.toPx()))
                                    drawCircle(c.copy(alpha = 0.85f), radius * 0.36f, pos)
                                    if (n.type == SynapseNodeType.CORE) {
                                        drawCircle(onSurface.copy(alpha = 0.12f), radius + 12.dp.toPx(), pos, style = Stroke(1.dp.toPx()))
                                    }
                                }
                            }

                            // Zoom controls
                            Row(
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .padding(6.dp)
                            ) {
                                IconButton(onClick = { zoom = (zoom - 0.18f).coerceAtLeast(0.6f) }) {
                                    Icon(Icons.Outlined.Remove, contentDescription = "Zoom out", modifier = Modifier.size(18.dp))
                                }
                                IconButton(onClick = { zoom = (zoom + 0.18f).coerceAtMost(2.0f) }) {
                                    Icon(Icons.Outlined.Add, contentDescription = "Zoom in", modifier = Modifier.size(18.dp))
                                }
                            }
                            Text(
                                "Drag to pan · Tap any node",
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier
                                    .align(Alignment.TopStart)
                                    .padding(10.dp)
                            )
                        }

                        if (graph.keyInsight.isNotBlank()) {
                            Text(
                                graph.keyInsight,
                                style = MaterialTheme.typography.bodySmall.copy(lineHeight = 19.sp),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }

                        // Legend
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text("━━ Supports", style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily), color = sem.sageInk)
                            Text("╌╌ Conflicts", style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily), color = sem.terracottaInk)
                            Text("╌╌ Leads to", style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily), color = sem.ochreInk)
                        }
                    }
                }
            }

            // Selected node inspector with Drill Deeper!
            val selected = graph.nodes.firstOrNull { it.id == selectedNodeId } ?: graph.nodes.first()
            item {
                val accent = colorForType(selected.type)
                val relatedEdges = graph.edges.filter { it.fromId == selected.id || it.toId == selected.id }
                SkyGlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 22.dp) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                selected.label,
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                modifier = Modifier.weight(1f)
                            )
                            Surface(shape = RoundedCornerShape(50), color = accent.copy(alpha = 0.14f)) {
                                Text(
                                    selected.type.label,
                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                                    color = accent,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }
                        Text(selected.summary, style = MaterialTheme.typography.bodySmall.copy(lineHeight = 19.sp))
                        if (relatedEdges.isNotEmpty()) {
                            HorizontalDivider(color = sem.hairline)
                            relatedEdges.take(4).forEach { e ->
                                val otherId = if (e.fromId == selected.id) e.toId else e.fromId
                                val otherName = graph.nodes.firstOrNull { it.id == otherId }?.label ?: otherId
                                val edgeTint = when (e.kind) {
                                    SynapseEdgeKind.CONTRADICTS -> sem.terracottaInk
                                    SynapseEdgeKind.TRIGGERS -> sem.ochreInk
                                    SynapseEdgeKind.SUPPORTS -> sem.sageInk
                                }
                                Text(
                                    "• ${e.kind.label.uppercase()} $otherName — ${e.reason}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = edgeTint
                                )
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = { onDrillNode(selected.id) },
                                enabled = !isDrilling,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("synapse_drill_button")
                            ) {
                                if (isDrilling) {
                                    CircularProgressIndicator(
                                        strokeWidth = 2.dp,
                                        color = MaterialTheme.colorScheme.onPrimary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Adding…")
                                } else {
                                    Icon(Icons.Outlined.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Add More Ideas")
                                }
                            }
                            OutlinedButton(
                                onClick = { onSendToChat(graph.toMarkdownReport()) },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) {
                                Text("Send to Chat")
                            }
                        }
                    }
                }
            }
        }
    }
}
