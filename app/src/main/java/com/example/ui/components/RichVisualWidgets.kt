package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.AuraThemeTokens
import com.example.ui.theme.MonoFontFamily
import org.json.JSONArray
import org.json.JSONObject

// ---------------------------------------------------------------------------
// Data models for extended rich inline chat visuals
// ---------------------------------------------------------------------------

internal data class TimelineEntry(
    val date: String,
    val title: String,
    val detail: String,
    val tag: String? = null,
    val status: String = "neutral" // done, active, upcoming, risk, neutral
)

internal data class FlowNode(
    val title: String,
    val detail: String? = null,
    val edgeLabel: String? = null, // label on arrow going OUT to next node
    val kind: String = "process" // start, process, decision, success, warning, end
)

internal data class ProgressEntry(
    val label: String,
    val value: Float,
    val max: Float = 100f,
    val unit: String = "%",
    val note: String? = null,
    val tone: String? = null
)

internal data class CompareSide(
    val title: String,
    val badge: String? = null,
    val points: List<String>,
    val tone: String = "neutral" // sage, terracotta, ochre, teal, neutral
)

internal data class QuizQuestion(
    val question: String,
    val options: List<String>,
    val answerIndex: Int,
    val explanation: String? = null
)

// ---------------------------------------------------------------------------
// Resilient JSON parsers for ```timeline, ```flow, ```progress, ```compare, ```quiz
// ---------------------------------------------------------------------------

internal fun parseTimelineJson(raw: String): RichBlock.Timeline? = runCatching {
    val trimmed = raw.trim()
    val title: String?
    val subtitle: String?
    val arr: JSONArray
    if (trimmed.startsWith("[")) {
        title = null
        subtitle = null
        arr = JSONArray(trimmed)
    } else {
        val obj = JSONObject(trimmed)
        title = obj.optString("title").takeIf { it.isNotBlank() }
        subtitle = obj.optString("subtitle").ifBlank { obj.optString("note") }.takeIf { it.isNotBlank() }
        arr = obj.optJSONArray("events")
            ?: obj.optJSONArray("items")
            ?: obj.optJSONArray("steps")
            ?: obj.optJSONArray("milestones")
            ?: return null
    }
    val items = buildList {
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val t = o.optString("title").ifBlank { o.optString("event") }.ifBlank { o.optString("label") }.trim()
            val d = o.optString("date").ifBlank { o.optString("time") }.ifBlank { o.optString("phase") }.ifBlank { o.optString("year") }.trim()
            val desc = o.optString("detail").ifBlank { o.optString("description") }.ifBlank { o.optString("desc") }.ifBlank { o.optString("body") }.trim()
            if (t.isBlank() && desc.isBlank()) continue
            add(
                TimelineEntry(
                    date = d.ifBlank { "Step ${i + 1}" },
                    title = t.ifBlank { desc.take(40) },
                    detail = desc,
                    tag = o.optString("tag").ifBlank { o.optString("badge") }.takeIf { it.isNotBlank() },
                    status = o.optString("status", o.optString("tone", "neutral")).lowercase().trim()
                )
            )
        }
    }
    if (items.isEmpty()) null else RichBlock.Timeline(title, subtitle, items)
}.getOrNull()

internal fun parseFlowJson(raw: String): RichBlock.Flow? = runCatching {
    val trimmed = raw.trim()
    val title: String?
    val arr: JSONArray
    if (trimmed.startsWith("[")) {
        title = null
        arr = JSONArray(trimmed)
    } else {
        val obj = JSONObject(trimmed)
        title = obj.optString("title").takeIf { it.isNotBlank() }
        arr = obj.optJSONArray("nodes")
            ?: obj.optJSONArray("steps")
            ?: obj.optJSONArray("items")
            ?: return null
    }
    val nodes = buildList {
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i)
            if (o != null) {
                val label = o.optString("title").ifBlank { o.optString("label") }.ifBlank { o.optString("text") }.trim()
                if (label.isBlank()) continue
                add(
                    FlowNode(
                        title = label,
                        detail = o.optString("detail").ifBlank { o.optString("sub") }.ifBlank { o.optString("desc") }.takeIf { it.isNotBlank() },
                        edgeLabel = o.optString("edge").ifBlank { o.optString("arrow") }.ifBlank { o.optString("next_label") }.takeIf { it.isNotBlank() },
                        kind = o.optString("kind", o.optString("type", "process")).lowercase().trim()
                    )
                )
            } else {
                val s = arr.optString(i).trim()
                if (s.isNotBlank()) add(FlowNode(title = s))
            }
        }
    }
    if (nodes.isEmpty()) null else RichBlock.Flow(title, nodes)
}.getOrNull()

internal fun parseProgressJson(raw: String): RichBlock.Progress? = runCatching {
    val trimmed = raw.trim()
    val title: String?
    val arr: JSONArray
    if (trimmed.startsWith("[")) {
        title = null
        arr = JSONArray(trimmed)
    } else {
        val obj = JSONObject(trimmed)
        title = obj.optString("title").takeIf { it.isNotBlank() }
        arr = obj.optJSONArray("items") ?: obj.optJSONArray("bars") ?: obj.optJSONArray("metrics") ?: return null
    }
    val items = buildList {
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val label = o.optString("label").ifBlank { o.optString("title") }.trim()
            if (label.isBlank()) continue
            val value = o.optDouble("value", o.optDouble("current", 0.0)).toFloat().coerceAtLeast(0f)
            val max = o.optDouble("max", o.optDouble("target", 100.0)).toFloat().coerceAtLeast(1f)
            add(
                ProgressEntry(
                    label = label,
                    value = value,
                    max = max,
                    unit = o.optString("unit", if (max == 100f) "%" else "").trim(),
                    note = o.optString("note").ifBlank { o.optString("sub") }.takeIf { it.isNotBlank() },
                    tone = o.optString("tone").ifBlank { o.optString("color") }.takeIf { it.isNotBlank() }
                )
            )
        }
    }
    if (items.isEmpty()) null else RichBlock.Progress(title, items)
}.getOrNull()

internal fun parseCompareJson(raw: String): RichBlock.Compare? = runCatching {
    val obj = JSONObject(raw.trim())
    val title = obj.optString("title").takeIf { it.isNotBlank() }
    val leftObj = obj.optJSONObject("left") ?: obj.optJSONObject("pros") ?: obj.optJSONObject("a") ?: return null
    val rightObj = obj.optJSONObject("right") ?: obj.optJSONObject("cons") ?: obj.optJSONObject("b") ?: return null
    fun parseSide(o: JSONObject, fallbackTitle: String, fallbackTone: String): CompareSide {
        val ptsArr = o.optJSONArray("points") ?: o.optJSONArray("items") ?: JSONArray()
        val pts = buildList {
            for (i in 0 until ptsArr.length()) {
                val p = ptsArr.optString(i).trim()
                if (p.isNotEmpty()) add(p)
            }
        }
        return CompareSide(
            title = o.optString("title", fallbackTitle),
            badge = o.optString("badge").ifBlank { o.optString("score") }.takeIf { it.isNotBlank() },
            points = pts,
            tone = o.optString("tone", fallbackTone).lowercase().trim()
        )
    }
    val left = parseSide(leftObj, "Pros / Option A", "sage")
    val right = parseSide(rightObj, "Cons / Option B", "terracotta")
    if (left.points.isEmpty() && right.points.isEmpty()) return null
    RichBlock.Compare(
        title = title,
        left = left,
        right = right,
        verdict = obj.optString("verdict").takeIf { it.isNotBlank() }
    )
}.getOrNull()

internal fun parseQuizJson(raw: String): RichBlock.Quiz? = runCatching {
    val trimmed = raw.trim()
    val title: String?
    val arr: JSONArray
    if (trimmed.startsWith("[")) {
        title = null
        arr = JSONArray(trimmed)
    } else {
        val obj = JSONObject(trimmed)
        title = obj.optString("title").takeIf { it.isNotBlank() }
        arr = obj.optJSONArray("questions") ?: obj.optJSONArray("items") ?: return null
    }
    val qs = buildList {
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val q = o.optString("q").ifBlank { o.optString("question") }.trim()
            val optsArr = o.optJSONArray("options") ?: o.optJSONArray("choices") ?: continue
            val opts = buildList {
                for (k in 0 until optsArr.length()) {
                    val s = optsArr.optString(k).trim()
                    if (s.isNotEmpty()) add(s)
                }
            }
            if (q.isBlank() || opts.size < 2) continue
            val ans = o.optInt("answer", o.optInt("answer_index", o.optInt("correct", 0)))
                .coerceIn(0, opts.lastIndex)
            add(
                QuizQuestion(
                    question = q,
                    options = opts,
                    answerIndex = ans,
                    explanation = o.optString("explain").ifBlank { o.optString("explanation") }.takeIf { it.isNotBlank() }
                )
            )
        }
    }
    if (qs.isEmpty()) null else RichBlock.Quiz(title, qs)
}.getOrNull()

// ---------------------------------------------------------------------------
// 1. INTERACTIVE TIMELINE CARD
// ---------------------------------------------------------------------------

@Composable
internal fun RichTimelineCard(
    title: String?,
    subtitle: String?,
    entries: List<TimelineEntry>,
    codeBg: Color,
    accent: Color
) {
    val sem = AuraThemeTokens.semantic
    val expanded = remember { mutableStateMapOf<Int, Boolean>() }

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
        border = BorderStroke(1.dp, sem.hairline),
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
            .testTag("rich_timeline_card")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (!title.isNullOrBlank()) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (!title.isNullOrBlank() || !subtitle.isNullOrBlank()) {
                Spacer(Modifier.height(4.dp))
            }

            entries.forEachIndexed { idx, entry ->
                val isLast = idx == entries.lastIndex
                val dotColor = when (entry.status) {
                    "done", "sage", "green", "complete", "completed" -> sem.sageInk
                    "active", "current", "now", "teal", "cyan" -> sem.accentCyan
                    "risk", "warn", "warning", "terracotta", "red", "blocked" -> sem.terracottaInk
                    "upcoming", "ochre", "amber", "pending" -> sem.ochreInk
                    else -> MaterialTheme.colorScheme.primary
                }
                val isExpanded = expanded[idx] ?: true
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { expanded[idx] = !isExpanded },
                    verticalAlignment = Alignment.Top
                ) {
                    // Left rail + dot
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.width(26.dp)
                    ) {
                        Spacer(Modifier.height(5.dp))
                        Box(
                            modifier = Modifier
                                .size(if (entry.status == "active" || entry.status == "current") 13.dp else 10.dp)
                                .clip(CircleShape)
                                .background(dotColor)
                                .border(
                                    width = if (entry.status == "active" || entry.status == "current") 3.dp else 0.dp,
                                    color = dotColor.copy(alpha = 0.25f),
                                    shape = CircleShape
                                )
                        )
                        if (!isLast) {
                            Box(
                                modifier = Modifier
                                    .width(2.dp)
                                    .height(if (isExpanded && entry.detail.isNotBlank()) 52.dp else 28.dp)
                                    .background(dotColor.copy(alpha = 0.28f))
                            )
                        }
                    }
                    Spacer(Modifier.width(8.dp))
                    // Right milestone card
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(bottom = if (isLast) 2.dp else 12.dp),
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = dotColor.copy(alpha = 0.13f)
                            ) {
                                Text(
                                    text = entry.date,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontFamily = MonoFontFamily,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 10.sp
                                    ),
                                    color = dotColor,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                            if (!entry.tag.isNullOrBlank()) {
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f)
                                ) {
                                    Text(
                                        text = entry.tag,
                                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        }
                        Text(
                            text = entry.title,
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        AnimatedVisibility(visible = isExpanded && entry.detail.isNotBlank()) {
                            RichInlineText(
                                text = entry.detail,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                codeBg = codeBg,
                                accent = accent,
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------
// 2. FLOWCHART / PROCESS DIAGRAM CARD
// ---------------------------------------------------------------------------

@Composable
internal fun RichFlowDiagramCard(
    title: String?,
    nodes: List<FlowNode>
) {
    val sem = AuraThemeTokens.semantic
    val arrowColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f)

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
        border = BorderStroke(1.dp, sem.hairline),
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
            .testTag("rich_flow_card")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            if (!title.isNullOrBlank()) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 12.dp)
                )
            }
            nodes.forEachIndexed { idx, node ->
                val (bg, border, ink) = when (node.kind) {
                    "start", "teal" -> Triple(sem.accentCyan.copy(alpha = 0.12f), sem.accentCyan.copy(alpha = 0.45f), sem.accentCyan)
                    "success", "end", "done", "sage" -> Triple(sem.sageWash, sem.sageBorder, sem.sageInk)
                    "decision", "ochre" -> Triple(sem.ochreWash, sem.ochreBorder, sem.ochreInk)
                    "warning", "risk", "error", "terracotta" -> Triple(sem.terracottaWash, sem.terracottaBorder, sem.terracottaInk)
                    else -> Triple(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f), sem.hairline, MaterialTheme.colorScheme.primary)
                }
                val shape = if (node.kind == "start" || node.kind == "end") {
                    RoundedCornerShape(50)
                } else {
                    RoundedCornerShape(14.dp)
                }

                Surface(
                    shape = shape,
                    color = bg,
                    border = BorderStroke(1.2.dp, border),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(22.dp)
                                .clip(CircleShape)
                                .background(ink.copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "${idx + 1}",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = MonoFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 10.sp
                                ),
                                color = ink
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = node.title,
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            if (!node.detail.isNullOrBlank()) {
                                Text(
                                    text = node.detail,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                if (idx < nodes.lastIndex) {
                    Box(
                        modifier = Modifier.height(28.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Canvas(modifier = Modifier.width(20.dp).height(28.dp)) {
                            val cx = size.width / 2f
                            drawLine(
                                color = arrowColor,
                                start = Offset(cx, 2f),
                                end = Offset(cx, size.height - 5f),
                                strokeWidth = 3f,
                                cap = StrokeCap.Round
                            )
                            val head = Path().apply {
                                moveTo(cx - 6f, size.height - 11f)
                                lineTo(cx, size.height - 3f)
                                lineTo(cx + 6f, size.height - 11f)
                            }
                            drawPath(head, color = arrowColor)
                        }
                        if (!node.edgeLabel.isNullOrBlank()) {
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, sem.hairline),
                                modifier = Modifier.padding(start = 46.dp)
                            ) {
                                Text(
                                    text = node.edgeLabel,
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------
// 3. ANIMATED PROGRESS & GOAL BARS
// ---------------------------------------------------------------------------

@Composable
internal fun RichProgressCard(
    title: String?,
    items: List<ProgressEntry>
) {
    val sem = AuraThemeTokens.semantic
    var started by remember(items) { mutableStateOf(false) }
    LaunchedEffect(items) { started = true }

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
        border = BorderStroke(1.dp, sem.hairline),
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
            .testTag("rich_progress_card")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (!title.isNullOrBlank()) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            items.forEach { item ->
                val targetFrac = (item.value / item.max).coerceIn(0f, 1f)
                val animatedFrac by animateFloatAsState(
                    targetValue = if (started) targetFrac else 0f,
                    animationSpec = tween(durationMillis = 650, easing = FastOutSlowInEasing),
                    label = "progress_anim"
                )
                val barColor = when (item.tone?.lowercase()) {
                    "sage", "green", "positive" -> sem.sageInk
                    "ochre", "amber", "warning" -> sem.ochreInk
                    "terracotta", "red", "negative" -> sem.terracottaInk
                    "teal", "cyan" -> sem.accentCyan
                    else -> MaterialTheme.colorScheme.primary
                }
                val displayVal = if (item.max == 100f && item.unit == "%") {
                    "${item.value.toInt()}%"
                } else {
                    val vStr = if (item.value % 1f == 0f) item.value.toInt().toString() else String.format(java.util.Locale.US, "%.1f", item.value)
                    val mStr = if (item.max % 1f == 0f) item.max.toInt().toString() else String.format(java.util.Locale.US, "%.1f", item.max)
                    "$vStr / $mStr ${item.unit}".trim()
                }
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = item.label,
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = displayVal,
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontFamily = MonoFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontFeatureSettings = "tnum"
                            ),
                            color = barColor
                        )
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(9.dp)
                            .clip(CircleShape)
                            .background(barColor.copy(alpha = 0.14f))
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(animatedFrac.coerceAtLeast(0.02f))
                                .height(9.dp)
                                .clip(CircleShape)
                                .background(barColor)
                        )
                    }
                    if (!item.note.isNullOrBlank()) {
                        Text(
                            text = item.note,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------
// 4. SIDE-BY-SIDE COMPARE / PROS-CONS CARD
// ---------------------------------------------------------------------------

@Composable
internal fun RichCompareCard(
    title: String?,
    left: CompareSide,
    right: CompareSide,
    verdict: String?
) {
    val sem = AuraThemeTokens.semantic
    @Composable
    fun SideBox(side: CompareSide, modifier: Modifier) {
        val (wash, border, ink) = when (side.tone) {
            "sage", "green", "pro", "pros" -> Triple(sem.sageWash.copy(alpha = 0.72f), sem.sageBorder, sem.sageInk)
            "terracotta", "red", "con", "cons" -> Triple(sem.terracottaWash.copy(alpha = 0.72f), sem.terracottaBorder, sem.terracottaInk)
            "ochre", "amber" -> Triple(sem.ochreWash.copy(alpha = 0.72f), sem.ochreBorder, sem.ochreInk)
            "teal", "cyan" -> Triple(sem.accentCyan.copy(alpha = 0.12f), sem.accentCyan.copy(alpha = 0.35f), sem.accentCyan)
            else -> Triple(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f), sem.hairline, MaterialTheme.colorScheme.primary)
        }
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = wash,
            border = BorderStroke(1.dp, border),
            modifier = modifier
        ) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = side.title,
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = ink,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    if (!side.badge.isNullOrBlank()) {
                        Surface(shape = RoundedCornerShape(50), color = ink.copy(alpha = 0.14f)) {
                            Text(
                                text = side.badge,
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily, fontSize = 9.5.sp),
                                color = ink,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
                side.points.forEach { pt ->
                    Text(
                        text = "• $pt",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }
    }

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
        border = BorderStroke(1.dp, sem.hairline),
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
            .testTag("rich_compare_card")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (!title.isNullOrBlank()) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SideBox(left, Modifier.weight(1f))
                SideBox(right, Modifier.weight(1f))
            }
            if (!verdict.isNullOrBlank()) {
                HorizontalDivider(color = sem.hairline)
                Text(
                    text = "Verdict: $verdict",
                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}

// ---------------------------------------------------------------------------
// 5. INTERACTIVE MINI-QUIZ CARD
// ---------------------------------------------------------------------------

@Composable
internal fun RichQuizCard(
    title: String?,
    questions: List<QuizQuestion>
) {
    val sem = AuraThemeTokens.semantic
    val picks = remember(questions) { mutableStateMapOf<Int, Int>() }
    val answeredCount = picks.size
    val correctCount = picks.entries.count { (qIdx, pick) ->
        questions.getOrNull(qIdx)?.answerIndex == pick
    }

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
        border = BorderStroke(1.dp, sem.hairline),
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
            .testTag("rich_quiz_card")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = title ?: "Quick Quiz",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface
                )
                Surface(
                    shape = RoundedCornerShape(50),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)
                ) {
                    Text(
                        text = "$correctCount/${questions.size} Score",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = MonoFontFamily,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            questions.forEachIndexed { qIdx, q ->
                val selected = picks[qIdx]
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "${qIdx + 1}. ${q.question}",
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    q.options.forEachIndexed { oIdx, opt ->
                        val isPicked = selected == oIdx
                        val isRight = oIdx == q.answerIndex
                        val (bg, border, ink) = when {
                            selected == null -> Triple(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f), sem.hairline, MaterialTheme.colorScheme.onSurface)
                            isRight -> Triple(sem.sageWash, sem.sageInk, sem.sageInk)
                            isPicked && !isRight -> Triple(sem.terracottaWash, sem.terracottaInk, sem.terracottaInk)
                            else -> Triple(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.2f), sem.hairline, MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = bg,
                            border = BorderStroke(1.dp, border),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable(enabled = selected == null) { picks[qIdx] = oIdx }
                                .testTag("quiz_q${qIdx}_opt${oIdx}")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "${'A' + oIdx}.",
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontFamily = MonoFontFamily,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = ink
                                )
                                Text(
                                    text = opt,
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        fontWeight = if (selected != null && isRight) FontWeight.SemiBold else FontWeight.Normal
                                    ),
                                    color = ink,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                    if (selected != null && !q.explanation.isNullOrBlank()) {
                        Text(
                            text = q.explanation,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(start = 4.dp, top = 2.dp)
                        )
                    }
                }
                if (qIdx < questions.lastIndex) {
                    HorizontalDivider(color = sem.hairline)
                }
            }
            if (answeredCount == questions.size) {
                Text(
                    text = if (correctCount == questions.size) "Perfect score!" else "Completed — tap any follow-up topic to revise.",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = sem.sageInk
                )
            }
        }
    }
}
