package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.outlined.Psychology
import androidx.compose.material.icons.outlined.Science
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material.icons.outlined.Terminal
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.AuraThemeTokens
import com.example.ui.theme.MonoFontFamily
import java.util.Locale

enum class CoTNodeKind {
    THINK,
    CMD,
    TOOL,
    SKILL,
    CONNECTOR,
    LAB,
    WEB,
    SHIELD,
    FINAL
}

data class CoTTimelineNode(
    val id: String,
    val stepNumber: Int,
    val kind: CoTNodeKind,
    val title: String,
    val thought: String,
    val actionLabel: String? = null,
    val actionMeta: String? = null,
    val output: String? = null
)

/**
 * Parses HybridPlanner's structured CoT trace string (and live partial traces)
 * into clean typed timeline nodes across Terminal, Skills, 105B Tools, Connectors, Lab & Web.
 */
fun parseCoTTimeline(raw: String, isLive: Boolean = false): List<CoTTimelineNode> {
    val text = raw.trim()
    if (text.isBlank()) return emptyList()

    val lines = text.lines()
    val stepHeaderRegex = Regex("""^Step\s+(\d+)\s*[·•:\-]\s*(?:Thought:\s*)?(.*)$""", RegexOption.IGNORE_CASE)
    val nodes = mutableListOf<CoTTimelineNode>()

    var shieldNote: String? = null
    var currentStepNum = 0
    var currentThought = StringBuilder()
    var currentActionKind: CoTNodeKind? = null
    var currentActionLabel: String? = null
    var currentActionMeta: String? = null
    val currentOutput = StringBuilder()
    var hasStartedStep = false

    fun flushCurrent() {
        if (!hasStartedStep) return
        val thoughtStr = currentThought.toString().trim()
        val outStr = currentOutput.toString().trim().takeIf { it.isNotBlank() }
        val kind = currentActionKind ?: CoTNodeKind.THINK
        val title = when (kind) {
            CoTNodeKind.CMD -> {
                val verb = currentActionLabel.orEmpty().trim().substringBefore(' ').lowercase()
                when (verb) {
                    "meta", "exif", "file" -> "Inspect file metadata"
                    "stat" -> "Read file stats & hash"
                    "unzip" -> "List archive contents"
                    "strings" -> "Extract strings"
                    "xxd", "hexdump" -> "Inspect hex bytes"
                    "dig", "nslookup" -> "DNS lookup"
                    "headers" -> "Check HTTPS headers"
                    "jwt" -> "Decode JWT"
                    "grep" -> "Search text"
                    "cat", "type", "head", "tail" -> "Read file"
                    "ls", "ll", "dir", "tree" -> "List workspace"
                    "calc" -> "Calculate"
                    "hf" -> "Search Hugging Face"
                    "skills" -> "List skills"
                    else -> "Terminal command"
                }
            }
            CoTNodeKind.SKILL -> {
                val idPart = currentActionLabel?.trim().orEmpty()
                if (idPart.isNotBlank()) "Skill · $idPart" else "Loaded skill"
            }
            CoTNodeKind.CONNECTOR -> {
                val label = currentActionLabel?.trim().orEmpty()
                if (label.isNotBlank()) "Connector · $label" else "Connector read"
            }
            CoTNodeKind.LAB -> {
                val label = currentActionLabel?.substringBefore(" · ")?.trim().orEmpty()
                when (label.lowercase()) {
                    "pantheon" -> "4-Mind Debate"
                    "chronos" -> "Future Simulator"
                    "synapse" -> "Idea Mind Map"
                    "swarm" -> "Team Bots"
                    "device_context", "intent" -> "Device Info"
                    "firewall_status", "firewall", "egress" -> "Privacy Log"
                    "offline_stats", "offline" -> "Offline Mode"
                    "dark_pattern_scan", "xray" -> "Scam Check"
                    "ui_inspect" -> "Screen Check"
                    "vault_status", "vault" -> "Safe Vault"
                    else -> if (label.isNotBlank()) "Tool · $label" else "Aura Tool"
                }
            }
            CoTNodeKind.WEB -> "Web search"
            CoTNodeKind.TOOL -> {
                val idPart = currentActionLabel?.substringBefore('(')?.trim().orEmpty()
                if (idPart.isNotBlank()) {
                    idPart.replace("sarvam_", "")
                        .replace('_', ' ')
                        .replaceFirstChar { it.uppercase() }
                } else {
                    "105B tool"
                }
            }
            CoTNodeKind.SHIELD -> "Privacy shield"
            CoTNodeKind.FINAL -> "Conclusion"
            CoTNodeKind.THINK -> "Thought"
        }
        nodes += CoTTimelineNode(
            id = "step_${currentStepNum}_${nodes.size}",
            stepNumber = currentStepNum.coerceAtLeast(nodes.size + 1),
            kind = kind,
            title = title,
            thought = thoughtStr,
            actionLabel = currentActionLabel,
            actionMeta = currentActionMeta,
            output = outStr
        )
        currentThought = StringBuilder()
        currentActionKind = null
        currentActionLabel = null
        currentActionMeta = null
        currentOutput.setLength(0)
    }

    for (line in lines) {
        val trimmed = line.trim()
        if (trimmed.isEmpty()) {
            if (currentOutput.isNotEmpty()) currentOutput.append('\n')
            continue
        }
        if (!hasStartedStep && (trimmed.startsWith("Masked ", true) || trimmed.startsWith("Shielded ", true) || trimmed.startsWith("Zero-Knowledge", true))) {
            shieldNote = listOfNotNull(shieldNote, trimmed).joinToString(" · ")
            continue
        }
        val headerMatch = stepHeaderRegex.matchEntire(trimmed)
        if (headerMatch != null) {
            flushCurrent()
            hasStartedStep = true
            currentStepNum = headerMatch.groupValues[1].toIntOrNull() ?: (nodes.size + 1)
            val firstThought = headerMatch.groupValues[2].trim()
            if (firstThought.isNotBlank()) currentThought.append(firstThought)
            continue
        }
        if (hasStartedStep) {
            when {
                currentActionKind == null && trimmed.startsWith("$ ") -> {
                    currentActionKind = CoTNodeKind.CMD
                    currentActionLabel = trimmed.removePrefix("$ ").trim()
                }
                currentActionKind == null && trimmed.startsWith("◆ ") -> {
                    currentActionKind = CoTNodeKind.SKILL
                    val rawSkill = trimmed.removePrefix("◆ ").trim()
                    val metaStart = rawSkill.lastIndexOf(" [")
                    if (metaStart > 0 && rawSkill.endsWith("]")) {
                        currentActionLabel = rawSkill.substring(0, metaStart).trim()
                        currentActionMeta = rawSkill.substring(metaStart + 2, rawSkill.length - 1).trim()
                    } else {
                        currentActionLabel = rawSkill
                    }
                }
                currentActionKind == null && trimmed.startsWith("⇄ ") -> {
                    currentActionKind = CoTNodeKind.CONNECTOR
                    currentActionLabel = trimmed.removePrefix("⇄ ").trim()
                }
                currentActionKind == null && trimmed.startsWith("◈ ") -> {
                    currentActionKind = CoTNodeKind.LAB
                    currentActionLabel = trimmed.removePrefix("◈ ").trim()
                }
                currentActionKind == null && trimmed.startsWith("◎ ") -> {
                    currentActionKind = CoTNodeKind.WEB
                    currentActionLabel = trimmed.removePrefix("◎ ").trim()
                }
                currentActionKind == null && trimmed.startsWith("⚙ ") -> {
                    currentActionKind = CoTNodeKind.TOOL
                    val rawTool = trimmed.removePrefix("⚙ ").trim()
                    val metaStart = rawTool.lastIndexOf(" [")
                    if (metaStart > 0 && rawTool.endsWith("]")) {
                        currentActionLabel = rawTool.substring(0, metaStart).trim()
                        currentActionMeta = rawTool.substring(metaStart + 2, rawTool.length - 1).trim()
                    } else {
                        currentActionLabel = rawTool
                    }
                }
                currentActionKind != null -> {
                    if (currentOutput.isNotEmpty()) currentOutput.append('\n')
                    currentOutput.append(line)
                }
                else -> {
                    if (currentThought.isNotEmpty()) currentThought.append(' ')
                    currentThought.append(trimmed)
                }
            }
        }
    }
    flushCurrent()

    if (nodes.isEmpty()) {
        val fallbackLines = text.lines().map { it.trim() }.filter { it.isNotBlank() }
        val fallbackKind = when {
            fallbackLines.any { it.startsWith("⇄ ") } -> CoTNodeKind.CONNECTOR
            fallbackLines.any { it.startsWith("◈ ") } -> CoTNodeKind.LAB
            fallbackLines.any { it.startsWith("◎ ") } -> CoTNodeKind.WEB
            fallbackLines.any { it.startsWith("⚙ ") } -> CoTNodeKind.TOOL
            fallbackLines.any { it.startsWith("$ ") } -> CoTNodeKind.CMD
            else -> CoTNodeKind.THINK
        }
        return listOf(
            CoTTimelineNode(
                id = "single_0",
                stepNumber = 1,
                kind = fallbackKind,
                title = "Thought",
                thought = text.take(600)
            )
        )
    }

    val result = mutableListOf<CoTTimelineNode>()
    if (!shieldNote.isNullOrBlank()) {
        result += CoTTimelineNode(
            id = "shield_0",
            stepNumber = 0,
            kind = CoTNodeKind.SHIELD,
            title = "Privacy shield",
            thought = shieldNote
        )
    }
    val markedNodes = nodes.mapIndexed { idx, node ->
        if (!isLive && nodes.size > 1 && idx == nodes.lastIndex && node.kind == CoTNodeKind.THINK) {
            node.copy(kind = CoTNodeKind.FINAL, title = "Conclusion")
        } else {
            node
        }
    }
    result.addAll(markedNodes)
    return result
}

/**
 * Classic, calm, editorial Chain-of-Thought accordion.
 * ALWAYS starts collapsed (even while the model is actively working),
 * with a clean right-side chevron arrow to expand/collapse on demand.
 */
@Composable
fun ClassicCoTAccordion(
    headerLabel: String,
    nodes: List<CoTTimelineNode>,
    isLive: Boolean,
    modifier: Modifier = Modifier,
    metaSuffix: String? = null,
    resetKey: Any? = Unit,
    footer: (@Composable () -> Unit)? = null
) {
    val sem = AuraThemeTokens.semantic
    var expanded by remember(resetKey) { mutableStateOf(false) }
    val hasExpandableBody = nodes.isNotEmpty() || footer != null

    val arrowRotation by animateFloatAsState(
        targetValue = if (expanded) 90f else 0f,
        animationSpec = spring(dampingRatio = 0.8f, stiffness = 420f),
        label = "classic_cot_arrow"
    )

    val livePulse = if (isLive) {
        val infinite = rememberInfiniteTransition(label = "classic_cot_pulse")
        infinite.animateFloat(
            initialValue = 0.35f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 900, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "classic_cot_alpha"
        ).value
    } else 1f

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("classic_cot_accordion")
    ) {
        // Minimal classic header bar — collapsed by default with arrow on the side
        Surface(
            modifier = Modifier
                .clip(RoundedCornerShape(10.dp))
                .then(
                    if (hasExpandableBody) {
                        Modifier.clickable { expanded = !expanded }
                    } else Modifier
                )
                .heightIn(min = 48.dp)
                .testTag("cot_timeline_toggle"),
            shape = RoundedCornerShape(10.dp),
            color = if (expanded) {
                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
            } else {
                Color.Transparent
            }
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (isLive) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .graphicsLayer { alpha = livePulse }
                            .background(MaterialTheme.colorScheme.primary, CircleShape)
                    )
                } else {
                    Icon(
                        imageVector = Icons.Outlined.Psychology,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp)
                    )
                }

                Text(
                    text = headerLabel,
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontWeight = FontWeight.Medium,
                        fontSize = 13.sp,
                        letterSpacing = (-0.1).sp
                    ),
                    color = if (isLive) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )

                if (!metaSuffix.isNullOrBlank()) {
                    Text(
                        text = metaSuffix,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = MonoFontFamily,
                            fontSize = 11.sp
                        ),
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (hasExpandableBody) {
                    Icon(
                        imageVector = Icons.Rounded.ChevronRight,
                        contentDescription = if (expanded) "Collapse thought process" else "Expand thought process",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.85f),
                        modifier = Modifier
                            .size(18.dp)
                            .rotate(arrowRotation)
                    )
                }
            }
        }

        AnimatedVisibility(
            visible = expanded && hasExpandableBody,
            enter = expandVertically(spring(dampingRatio = 0.86f, stiffness = 360f)) + fadeIn(tween(180)),
            exit = shrinkVertically(tween(160)) + fadeOut(tween(120))
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 10.dp, top = 4.dp, bottom = 6.dp)
                    .border(
                        width = 0.dp,
                        color = Color.Transparent,
                        shape = RoundedCornerShape(12.dp)
                    ),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                CoTTimeline(
                    nodes = nodes,
                    isLive = isLive
                )
                if (footer != null) {
                    Spacer(Modifier.height(4.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(
                                width = 0.dp,
                                color = Color.Transparent
                            )
                            .padding(start = 26.dp, top = 2.dp)
                    ) {
                        footer()
                    }
                }
            }
        }
    }
}

/**
 * Calm, classic vertical reasoning timeline rendered inside an expanded CoT accordion.
 */
@Composable
fun CoTTimeline(
    nodes: List<CoTTimelineNode>,
    isLive: Boolean,
    modifier: Modifier = Modifier,
    liveStatusText: String? = null
) {
    if (nodes.isEmpty() && !isLive) return
    val sem = AuraThemeTokens.semantic

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("cot_timeline_container")
    ) {
        nodes.forEachIndexed { index, node ->
            val isLast = index == nodes.lastIndex && !isLive
            ClassicCoTRow(
                node = node,
                index = index,
                showConnectorLine = !isLast
            )
        }
        if (isLive) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier.width(20.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .background(sem.hairline, CircleShape)
                    )
                }
                Text(
                    text = liveStatusText?.takeIf { it.isNotBlank() } ?: "Working…",
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontSize = 12.sp
                    ),
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.78f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun ClassicCoTRow(
    node: CoTTimelineNode,
    index: Int,
    showConnectorLine: Boolean
) {
    val sem = AuraThemeTokens.semantic
    val hasOutput = !node.output.isNullOrBlank()
    // Step output drawers are also collapsed by default for a calm, scannable layout.
    var outputExpanded by remember(node.id) { mutableStateOf(false) }
    val chevronAngle by animateFloatAsState(
        targetValue = if (outputExpanded) 90f else 0f,
        animationSpec = spring(dampingRatio = 0.8f, stiffness = 420f),
        label = "cot_step_chevron_$index"
    )
    val clipboard = LocalClipboardManager.current

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min)
            .testTag("cot_step_card_$index"),
        verticalAlignment = Alignment.Top
    ) {
        // Quiet editorial hairline rail + subtle monochrome icon
        Column(
            modifier = Modifier
                .width(22.dp)
                .fillMaxHeight(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .padding(top = 4.dp)
                    .size(18.dp),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = nodeIcon(node.kind),
                    contentDescription = node.title,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.85f),
                    modifier = Modifier.size(14.dp)
                )
            }
            if (showConnectorLine) {
                Box(
                    modifier = Modifier
                        .padding(top = 4.dp)
                        .width(1.dp)
                        .weight(1f)
                        .background(sem.hairline)
                )
            }
        }

        Spacer(Modifier.width(8.dp))

        Column(
            modifier = Modifier
                .weight(1f)
                .padding(bottom = if (showConnectorLine) 12.dp else 4.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(6.dp))
                    .then(
                        if (hasOutput) Modifier.clickable { outputExpanded = !outputExpanded }
                        else Modifier
                    )
                    .heightIn(min = if (hasOutput) 48.dp else 24.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = node.title,
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontWeight = FontWeight.Medium,
                            fontSize = 12.5.sp
                        ),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (!node.actionLabel.isNullOrBlank()) {
                        val prefix = when (node.kind) {
                            CoTNodeKind.CMD -> "$ "
                            CoTNodeKind.CONNECTOR -> "api: "
                            CoTNodeKind.LAB -> "lab: "
                            CoTNodeKind.WEB -> "search: "
                            CoTNodeKind.SKILL -> "skill: "
                            CoTNodeKind.TOOL -> "tool: "
                            else -> ""
                        }
                        Text(
                            text = prefix + node.actionLabel,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = MonoFontFamily,
                                fontSize = 11.sp
                            ),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                if (hasOutput) {
                    Icon(
                        imageVector = Icons.Rounded.ChevronRight,
                        contentDescription = if (outputExpanded) "Hide output" else "Show output",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                        modifier = Modifier
                            .padding(start = 6.dp)
                            .size(16.dp)
                            .rotate(chevronAngle)
                    )
                }
            }

            if (node.thought.isNotBlank()) {
                Text(
                    text = node.thought,
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontSize = 12.sp,
                        lineHeight = 17.5.sp
                    ),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (hasOutput) {
                AnimatedVisibility(
                    visible = outputExpanded,
                    enter = expandVertically(tween(180)) + fadeIn(tween(150)),
                    exit = shrinkVertically(tween(150)) + fadeOut(tween(120))
                ) {
                    val parsedPantheon = remember(node.kind, node.output) {
                        if (node.kind == CoTNodeKind.LAB) parsePantheonCoTOutput(node.output.orEmpty()) else null
                    }
                    if (parsedPantheon != null) {
                        PantheonCoTBreakdownCard(
                            parsed = parsedPantheon,
                            onCopy = { clipboard.setText(AnnotatedString(node.output.orEmpty())) }
                        )
                    } else {
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 2.dp),
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                            border = BorderStroke(1.dp, sem.hairline)
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "OUTPUT",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontFamily = MonoFontFamily,
                                            fontSize = 9.5.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            letterSpacing = 0.6.sp
                                        ),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f)
                                    )
                                    Box(
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .clip(RoundedCornerShape(4.dp))
                                            .clickable {
                                                clipboard.setText(AnnotatedString(node.output.orEmpty()))
                                            }
                                            .padding(10.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.ContentCopy,
                                            contentDescription = "Copy step output",
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(14.dp)
                                        )
                                    }
                                }
                                Text(
                                    text = node.output.orEmpty(),
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        fontFamily = MonoFontFamily,
                                        fontSize = 10.8.sp,
                                        lineHeight = 15.5.sp
                                    ),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private data class ParsedPantheonMind(
    val round: String,
    val name: String,
    val stance: String,
    val conviction: String,
    val quote: String
)

private data class ParsedPantheonCoT(
    val lean: String,
    val confidence: String?,
    val judgeVerdict: String,
    val flipCondition: String,
    val safeTest: String,
    val minds: List<ParsedPantheonMind>
)

private fun parsePantheonCoTOutput(raw: String): ParsedPantheonCoT? {
    val lines = raw.lines().map { it.trim() }.filter { it.isNotBlank() }
    if (lines.isEmpty()) return null

    // 1. Primary structured CoT format (LEAN: / CONFIDENCE: / JUDGE: / FLIP: / SAFE_TEST: / MIND | ...)
    var lean = ""
    var confidence: String? = null
    var judge = ""
    var flipCondition = ""
    var safeTest = ""
    val minds = mutableListOf<ParsedPantheonMind>()

    val isStructured = lines.any {
        it.startsWith("LEAN:") || it.startsWith("WINNER:") || it.startsWith("MIND |")
    }
    if (isStructured) {
        for (line in lines) {
            when {
                line.startsWith("LEAN:") -> lean = line.removePrefix("LEAN:").trim()
                line.startsWith("WINNER:") -> if (lean.isBlank()) lean = line.removePrefix("WINNER:").trim()
                line.startsWith("CONFIDENCE:") -> confidence = line.removePrefix("CONFIDENCE:").trim()
                line.startsWith("AGREEMENT:") -> if (confidence.isNullOrBlank()) confidence = line.removePrefix("AGREEMENT:").trim()
                line.startsWith("JUDGE:") -> judge = line.removePrefix("JUDGE:").trim()
                line.startsWith("FLIP:") -> flipCondition = line.removePrefix("FLIP:").trim()
                line.startsWith("SAFE_TEST:") -> safeTest = line.removePrefix("SAFE_TEST:").trim()
                line.startsWith("MIND |") -> {
                    val parts = line.split("|").map { it.trim() }
                    if (parts.size >= 6) {
                        minds += ParsedPantheonMind(
                            round = parts[1],
                            name = parts[2],
                            stance = parts[3].uppercase(Locale.ROOT),
                            conviction = parts[4],
                            quote = parts.drop(5).joinToString(" | ")
                        )
                    }
                }
            }
        }
        if (lean.isNotBlank() || judge.isNotBlank() || minds.isNotEmpty()) {
            return ParsedPantheonCoT(
                lean = lean.ifBlank { "Weighted Lean" },
                confidence = confidence,
                judgeVerdict = judge,
                flipCondition = flipCondition,
                safeTest = safeTest,
                minds = minds
            )
        }
    }

    // 2. Fallback parser for legacy markdown Pantheon reports in older chat history
    if (!raw.contains("Chief Justice", ignoreCase = true) &&
        !raw.contains("Pantheon War Room", ignoreCase = true)
    ) {
        return null
    }
    var inJudge = false
    val judgeBuf = StringBuilder()
    val turnRegex = Regex("""^-\s*\*\*(R\d+)\s*[·•]\s*([^*]+)\*\*\s*\(([^,]+),\s*([^)]+)\):\s*"?(.*?)"?$""")
    val consensusRegex = Regex("""Consensus:\*\*\s*(\d+%)""", RegexOption.IGNORE_CASE)
    consensusRegex.find(raw)?.let { confidence = it.groupValues[1] }

    for (line in lines) {
        when {
            line.startsWith("### Chief Justice", ignoreCase = true) -> {
                inJudge = true
            }
            line.startsWith("### Winning Direction:", ignoreCase = true) ||
                line.startsWith("### Current Lean:", ignoreCase = true) -> {
                inJudge = false
                lean = line.substringAfter(":").trim()
            }
            line.startsWith("**What flips this:**", ignoreCase = true) -> {
                inJudge = false
                flipCondition = line.substringAfter(":").trim()
            }
            line.startsWith("**Safe low-risk test first:**", ignoreCase = true) -> {
                inJudge = false
                safeTest = line.substringAfter(":").trim()
            }
            line.startsWith("###") -> {
                inJudge = false
            }
            inJudge -> {
                if (judgeBuf.isNotEmpty()) judgeBuf.append(' ')
                judgeBuf.append(line)
            }
            else -> {
                val m = turnRegex.matchEntire(line)
                if (m != null) {
                    minds += ParsedPantheonMind(
                        round = m.groupValues[1].trim(),
                        name = m.groupValues[2].trim(),
                        stance = m.groupValues[3].trim().uppercase(Locale.ROOT),
                        conviction = m.groupValues[4].trim(),
                        quote = m.groupValues[5].trim()
                    )
                }
            }
        }
    }
    judge = judgeBuf.toString().trim()
    return if (lean.isNotBlank() || judge.isNotBlank() || minds.isNotEmpty()) {
        ParsedPantheonCoT(
            lean = lean.ifBlank { "Weighted Lean" },
            confidence = confidence,
            judgeVerdict = judge,
            flipCondition = flipCondition,
            safeTest = safeTest,
            minds = minds
        )
    } else null
}

@Composable
private fun PantheonCoTBreakdownCard(
    parsed: ParsedPantheonCoT,
    onCopy: () -> Unit
) {
    val sem = AuraThemeTokens.semantic
    val primary = MaterialTheme.colorScheme.primary

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 4.dp)
            .testTag("pantheon_cot_breakdown"),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // 1. Chief Justice Ruling (Lean + Flip Trigger + Safe Test)
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(10.dp),
            color = primary.copy(alpha = 0.08f),
            border = BorderStroke(1.dp, primary.copy(alpha = 0.35f))
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "CHIEF JUSTICE VERDICT",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = MonoFontFamily,
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.6.sp
                            ),
                            color = primary
                        )
                        if (!parsed.confidence.isNullOrBlank()) {
                            Surface(
                                shape = RoundedCornerShape(4.dp),
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, sem.hairline)
                            ) {
                                Text(
                                    text = "${parsed.confidence} confidence",
                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontSize = 9.sp,
                                        fontWeight = FontWeight.Medium
                                    ),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                    Box(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(6.dp))
                            .clickable(onClick = onCopy)
                            .padding(8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.ContentCopy,
                            contentDescription = "Copy debate summary",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(5.dp),
                        color = primary
                    ) {
                        Text(
                            text = "VERDICT",
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.5.sp
                            ),
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                    }
                    Text(
                        text = parsed.lean,
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.5.sp
                        ),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                if (parsed.judgeVerdict.isNotBlank()) {
                    Text(
                        text = parsed.judgeVerdict,
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontSize = 12.sp,
                            lineHeight = 17.sp
                        ),
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.92f)
                    )
                }

                if (parsed.flipCondition.isNotBlank()) {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(7.dp),
                        color = sem.ochreWash,
                        border = BorderStroke(0.8.dp, sem.ochreBorder)
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = "WHAT FLIPS THIS",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = MonoFontFamily,
                                    fontSize = 8.8.sp,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 0.5.sp
                                ),
                                color = sem.ochreInk
                            )
                            Text(
                                text = parsed.flipCondition,
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontSize = 11.4.sp,
                                    lineHeight = 15.5.sp
                                ),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }

                if (parsed.safeTest.isNotBlank()) {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(7.dp),
                        color = sem.sageWash,
                        border = BorderStroke(0.8.dp, sem.sageBorder)
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = "SAFE TEST FIRST",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = MonoFontFamily,
                                    fontSize = 8.8.sp,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 0.5.sp
                                ),
                                color = sem.sageInk
                            )
                            Text(
                                text = parsed.safeTest,
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontSize = 11.4.sp,
                                    lineHeight = 15.5.sp
                                ),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }
        }

        // 2. What each of the 4 minds thought
        if (parsed.minds.isNotEmpty()) {
            val rounds = parsed.minds.groupBy { it.round }
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = "WHAT EACH MIND THOUGHT",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = MonoFontFamily,
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 0.6.sp
                    ),
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
                    modifier = Modifier.padding(start = 2.dp)
                )

                rounds.forEach { (roundKey, turns) ->
                    val roundTitle = when (roundKey.uppercase(Locale.ROOT)) {
                        "R1" -> "Round 1 · First Take"
                        "R2" -> "Round 2 · Clash & Rebuttal"
                        else -> roundKey
                    }
                    if (rounds.size > 1) {
                        Text(
                            text = roundTitle,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.SemiBold
                            ),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(start = 2.dp, top = 2.dp)
                        )
                    }

                    turns.forEach { mind ->
                        val (stanceBg, stanceFg, stanceBorder) = when (mind.stance) {
                            "FOR" -> Triple(sem.sageWash, sem.sageInk, sem.sageBorder)
                            "AGAINST" -> Triple(sem.terracottaWash, sem.terracottaInk, sem.terracottaBorder)
                            "PIVOT" -> Triple(sem.ochreWash, sem.ochreInk, sem.ochreBorder)
                            else -> Triple(
                                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                                MaterialTheme.colorScheme.onSurfaceVariant,
                                sem.hairline
                            )
                        }
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.28f),
                            border = BorderStroke(1.dp, sem.hairline)
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = mind.name,
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontWeight = FontWeight.SemiBold,
                                            fontSize = 12.sp
                                        ),
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Surface(
                                        shape = RoundedCornerShape(4.dp),
                                        color = stanceBg,
                                        border = BorderStroke(0.8.dp, stanceBorder)
                                    ) {
                                        Text(
                                            text = "${mind.stance} · ${mind.conviction}",
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontFamily = MonoFontFamily,
                                                fontSize = 9.sp,
                                                fontWeight = FontWeight.SemiBold
                                            ),
                                            color = stanceFg
                                        )
                                    }
                                }
                                Text(
                                    text = mind.quote,
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        fontSize = 11.8.sp,
                                        lineHeight = 16.5.sp
                                    ),
                                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.88f)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Helper to format a classic single-line CoT summary header from parsed nodes.
 */
fun formatClassicCoTHeader(nodes: List<CoTTimelineNode>, latencyMs: Long = 0L): Pair<String, String?> {
    val label = when {
        latencyMs > 0L -> "Thought for ${String.format(Locale.US, "%.1fs", latencyMs / 1000.0)}"
        nodes.size > 1 -> "Thought process"
        else -> "Thought process"
    }
    val parts = buildList {
        if (nodes.size > 1) add("${nodes.size} steps")
        val hasCmd = nodes.any { it.kind == CoTNodeKind.CMD }
        val hasTool = nodes.any { it.kind == CoTNodeKind.TOOL }
        val hasSkill = nodes.any { it.kind == CoTNodeKind.SKILL }
        val hasConn = nodes.any { it.kind == CoTNodeKind.CONNECTOR }
        val hasLab = nodes.any { it.kind == CoTNodeKind.LAB }
        val hasWeb = nodes.any { it.kind == CoTNodeKind.WEB }
        if (hasWeb) add("web")
        if (hasConn) add("api")
        if (hasLab) add("lab")
        if (hasTool) add("tools")
        if (hasCmd) add("cmd")
        if (hasSkill) add("skill")
    }
    val meta = if (parts.isNotEmpty()) parts.joinToString(" · ") else null
    return label to meta
}

@Composable
fun CoTMiniNodeDots(
    nodes: List<CoTTimelineNode>,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        nodes.take(3).forEach { _ ->
            Box(
                modifier = Modifier
                    .size(5.dp)
                    .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f), CircleShape)
            )
        }
    }
}

@Composable
fun CoTConstellationLoader(modifier: Modifier = Modifier) {
    val primary = MaterialTheme.colorScheme.primary
    val infinite = rememberInfiniteTransition(label = "aura_classic_dots")
    val phase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 3f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "aura_classic_dots_phase"
    )
    Row(modifier = modifier, horizontalArrangement = Arrangement.spacedBy(3.dp), verticalAlignment = Alignment.CenterVertically) {
        for (i in 0..2) {
            val active = (1f - kotlin.math.abs(phase - i)).coerceIn(0.25f, 1f)
            Box(
                modifier = Modifier
                    .size(4.dp)
                    .graphicsLayer { alpha = active }
                    .background(primary, CircleShape)
            )
        }
    }
}

private fun nodeIcon(kind: CoTNodeKind): ImageVector = when (kind) {
    CoTNodeKind.THINK -> Icons.Outlined.Psychology
    CoTNodeKind.CMD -> Icons.Outlined.Terminal
    CoTNodeKind.TOOL -> Icons.Outlined.AutoAwesome
    CoTNodeKind.SKILL -> Icons.Outlined.Layers
    CoTNodeKind.CONNECTOR -> Icons.Outlined.SwapHoriz
    CoTNodeKind.LAB -> Icons.Outlined.Science
    CoTNodeKind.WEB -> Icons.Outlined.Language
    CoTNodeKind.SHIELD -> Icons.Outlined.Shield
    CoTNodeKind.FINAL -> Icons.Outlined.CheckCircle
}
