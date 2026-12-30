package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.AuraThemeTokens
import com.example.ui.theme.MonoFontFamily
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale
import kotlin.math.pow

// ---------------------------------------------------------------------------
// Data models for next-gen interactive in-chat widgets
// ---------------------------------------------------------------------------

internal data class FlashcardItem(
    val front: String,
    val back: String,
    val hint: String? = null
)

internal data class ChecklistEntry(
    val text: String,
    val done: Boolean = false,
    val tag: String? = null
)

internal data class KanbanTask(
    val title: String,
    val column: Int, // 0=To Do, 1=Doing, 2=Done
    val tag: String? = null
)

internal data class CalcSlider(
    val label: String,
    val min: Float,
    val max: Float,
    val default: Float,
    val step: Float = 1f,
    val unit: String = ""
)

internal data class CalcSpec(
    val title: String,
    val mode: String, // sip, emi, compound, pct, multiply, sum
    val resultLabel: String,
    val unit: String,
    val sliders: List<CalcSlider>
)

internal data class ScoreDimension(
    val label: String,
    val score: Int, // 0..100
    val note: String? = null
)

// ---------------------------------------------------------------------------
// JSON parsers for ```flashcards, ```checklist, ```kanban, ```calc, ```scorecard
// ---------------------------------------------------------------------------

internal fun parseFlashcardsJson(raw: String): RichBlock.Flashcards? = runCatching {
    val trimmed = raw.trim()
    val title: String?
    val arr: JSONArray
    if (trimmed.startsWith("[")) {
        title = null
        arr = JSONArray(trimmed)
    } else {
        val obj = JSONObject(trimmed)
        title = obj.optString("title").takeIf { it.isNotBlank() }
        arr = obj.optJSONArray("cards") ?: obj.optJSONArray("items") ?: return null
    }
    val cards = buildList {
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val front = o.optString("front").ifBlank { o.optString("q").ifBlank { o.optString("term") } }.trim()
            val back = o.optString("back").ifBlank { o.optString("a").ifBlank { o.optString("def") } }.trim()
            if (front.isBlank() || back.isBlank()) continue
            add(FlashcardItem(front, back, o.optString("hint").takeIf { it.isNotBlank() }))
        }
    }
    if (cards.isEmpty()) null else RichBlock.Flashcards(title, cards)
}.getOrNull()

internal fun parseChecklistJson(raw: String): RichBlock.Checklist? = runCatching {
    val trimmed = raw.trim()
    val title: String?
    val arr: JSONArray
    if (trimmed.startsWith("[")) {
        title = null
        arr = JSONArray(trimmed)
    } else {
        val obj = JSONObject(trimmed)
        title = obj.optString("title").takeIf { it.isNotBlank() }
        arr = obj.optJSONArray("items") ?: obj.optJSONArray("tasks") ?: return null
    }
    val items = buildList {
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i)
            if (o != null) {
                val txt = o.optString("text").ifBlank { o.optString("title").ifBlank { o.optString("label") } }.trim()
                if (txt.isNotBlank()) add(ChecklistEntry(txt, o.optBoolean("done", false), o.optString("tag").takeIf { it.isNotBlank() }))
            } else {
                val s = arr.optString(i).trim()
                if (s.isNotBlank()) add(ChecklistEntry(s))
            }
        }
    }
    if (items.isEmpty()) null else RichBlock.Checklist(title, items)
}.getOrNull()

internal fun parseKanbanJson(raw: String): RichBlock.Kanban? = runCatching {
    val obj = JSONObject(raw.trim())
    val title = obj.optString("title").takeIf { it.isNotBlank() }
    val tasks = mutableListOf<KanbanTask>()
    fun ingest(key: String, colIdx: Int) {
        val arr = obj.optJSONArray(key) ?: return
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i)
            if (o != null) {
                val t = o.optString("title").ifBlank { o.optString("text") }.trim()
                if (t.isNotBlank()) tasks += KanbanTask(t, colIdx, o.optString("tag").takeIf { it.isNotBlank() })
            } else {
                val s = arr.optString(i).trim()
                if (s.isNotBlank()) tasks += KanbanTask(s, colIdx)
            }
        }
    }
    ingest("todo", 0)
    ingest("doing", 1)
    ingest("done", 2)
    val itemsArr = obj.optJSONArray("items")
    if (itemsArr != null) {
        for (i in 0 until itemsArr.length()) {
            val o = itemsArr.optJSONObject(i) ?: continue
            val t = o.optString("title").ifBlank { o.optString("text") }.trim()
            val st = o.optString("status", "todo").lowercase()
            val col = when (st) { "doing", "active", "in_progress" -> 1; "done", "completed" -> 2; else -> 0 }
            if (t.isNotBlank()) tasks += KanbanTask(t, col, o.optString("tag").takeIf { it.isNotBlank() })
        }
    }
    if (tasks.isEmpty()) null else RichBlock.Kanban(title, tasks)
}.getOrNull()

internal fun parseCalcJson(raw: String): RichBlock.Calc? = runCatching {
    val obj = JSONObject(raw.trim())
    val title = obj.optString("title", "Interactive Calculator").ifBlank { "Interactive Calculator" }
    val mode = obj.optString("mode", obj.optString("formula", "multiply")).lowercase().trim()
    val resultLabel = obj.optString("result_label", "Result").ifBlank { "Result" }
    val unit = obj.optString("unit", "").trim()
    val arr = obj.optJSONArray("sliders") ?: obj.optJSONArray("inputs") ?: return null
    val sliders = buildList {
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val min = o.optDouble("min", 0.0).toFloat()
            val max = o.optDouble("max", 100.0).toFloat().coerceAtLeast(min + 1f)
            val def = o.optDouble("default", o.optDouble("value", ((min + max) / 2f).toDouble())).toFloat().coerceIn(min, max)
            add(
                CalcSlider(
                    label = o.optString("label", "Input ${i + 1}"),
                    min = min,
                    max = max,
                    default = def,
                    step = o.optDouble("step", 1.0).toFloat().coerceAtLeast(0.1f),
                    unit = o.optString("unit", "").trim()
                )
            )
        }
    }
    if (sliders.isEmpty()) null else RichBlock.Calc(CalcSpec(title, mode, resultLabel, unit, sliders.take(4)))
}.getOrNull()

internal fun parseScorecardJson(raw: String): RichBlock.Scorecard? = runCatching {
    val obj = JSONObject(raw.trim())
    val title = obj.optString("title", "Scorecard").ifBlank { "Scorecard" }
    val arr = obj.optJSONArray("items") ?: obj.optJSONArray("dimensions") ?: obj.optJSONArray("metrics") ?: return null
    val dims = buildList {
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val label = o.optString("label").ifBlank { o.optString("name") }.trim()
            if (label.isBlank()) continue
            add(
                ScoreDimension(
                    label = label,
                    score = o.optInt("score", o.optInt("value", 70)).coerceIn(0, 100),
                    note = o.optString("note").takeIf { it.isNotBlank() }
                )
            )
        }
    }
    if (dims.isEmpty()) null else {
        val avg = dims.map { it.score }.average().toInt()
        val overall = obj.optInt("overall", avg).coerceIn(0, 100)
        val grade = obj.optString("grade").ifBlank {
            when {
                overall >= 90 -> "A+"
                overall >= 80 -> "A"
                overall >= 70 -> "B+"
                overall >= 60 -> "B"
                overall >= 50 -> "C"
                else -> "D"
            }
        }
        RichBlock.Scorecard(title, overall, grade, obj.optString("summary").takeIf { it.isNotBlank() }, dims)
    }
}.getOrNull()

// ---------------------------------------------------------------------------
// 1. FLIP-TO-REVEAL FLASHCARDS DECK
// ---------------------------------------------------------------------------

@Composable
internal fun RichFlashcardsCard(title: String?, cards: List<FlashcardItem>) {
    val sem = AuraThemeTokens.semantic
    var index by remember(cards) { mutableIntStateOf(0) }
    var flipped by remember(cards) { mutableStateOf(false) }
    val mastered = remember(cards) { mutableStateMapOf<Int, Boolean>() }
    val safeIndex = index.coerceIn(0, cards.lastIndex)
    val card = cards[safeIndex]

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
        border = BorderStroke(1.dp, sem.hairline),
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp).testTag("rich_flashcards_card")
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(title ?: "Study Flashcards", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold))
                Text(
                    "${mastered.values.count { it }}/${cards.size} mastered · ${safeIndex + 1}/${cards.size}",
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                    color = sem.sageInk
                )
            }

            Surface(
                shape = RoundedCornerShape(16.dp),
                color = if (flipped) sem.sageWash.copy(alpha = 0.7f) else MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                border = BorderStroke(1.2.dp, if (flipped) sem.sageBorder else MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 120.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .clickable { flipped = !flipped }
                    .testTag("flashcard_flip_surface")
            ) {
                Box(modifier = Modifier.padding(16.dp), contentAlignment = Alignment.Center) {
                    AnimatedContent(targetState = flipped, label = "card_flip") { isBack ->
                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                if (isBack) "ANSWER" else "TAP TO FLIP",
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily, fontSize = 9.5.sp, letterSpacing = 0.8.sp),
                                color = if (isBack) sem.sageInk else MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = if (isBack) card.back else card.front,
                                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                                textAlign = TextAlign.Center,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            if (!isBack && !card.hint.isNullOrBlank()) {
                                Text("Hint: ${card.hint}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
                            }
                        }
                    }
                }
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = { index = (safeIndex - 1 + cards.size) % cards.size; flipped = false },
                    modifier = Modifier.heightIn(min = 48.dp).testTag("flashcard_prev"),
                    shape = RoundedCornerShape(12.dp)
                ) { Text("Prev") }
                OutlinedButton(
                    onClick = {
                        mastered[safeIndex] = !(mastered[safeIndex] ?: false)
                        if (mastered[safeIndex] == true && safeIndex < cards.lastIndex) {
                            index = safeIndex + 1
                            flipped = false
                        }
                    },
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("flashcard_got_it"),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text(if (mastered[safeIndex] == true) "Mastered ✓" else "Got It")
                }
                OutlinedButton(
                    onClick = { index = (safeIndex + 1) % cards.size; flipped = false },
                    modifier = Modifier.heightIn(min = 48.dp).testTag("flashcard_next"),
                    shape = RoundedCornerShape(12.dp)
                ) { Text("Next") }
            }
        }
    }
}

// ---------------------------------------------------------------------------
// 2. INTERACTIVE CHECKLIST (Tappable + Live Completion Bar)
// ---------------------------------------------------------------------------

@Composable
internal fun RichChecklistCard(title: String?, items: List<ChecklistEntry>) {
    val sem = AuraThemeTokens.semantic
    val states = remember(items) {
        mutableStateMapOf<Int, Boolean>().apply {
            items.forEachIndexed { idx, it -> this[idx] = it.done }
        }
    }
    val doneCount = states.values.count { it }
    val frac by animateFloatAsState(
        targetValue = if (items.isEmpty()) 0f else doneCount.toFloat() / items.size.toFloat(),
        animationSpec = tween(350, easing = FastOutSlowInEasing),
        label = "check_prog"
    )

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
        border = BorderStroke(1.dp, sem.hairline),
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp).testTag("rich_checklist_card")
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(title ?: "Action Checklist", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold))
                Text("$doneCount/${items.size} done", style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily, fontWeight = FontWeight.SemiBold), color = sem.sageInk)
            }
            Box(modifier = Modifier.fillMaxWidth().height(6.dp).clip(CircleShape).background(sem.sageInk.copy(alpha = 0.14f))) {
                Box(modifier = Modifier.fillMaxWidth(frac).height(6.dp).clip(CircleShape).background(sem.sageInk))
            }
            items.forEachIndexed { idx, item ->
                val checked = states[idx] ?: false
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { states[idx] = !checked }
                        .padding(horizontal = 6.dp, vertical = 6.dp)
                        .testTag("checklist_item_$idx"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(20.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(if (checked) sem.sageInk else Color.Transparent)
                            .border(1.5.dp, if (checked) sem.sageInk else MaterialTheme.colorScheme.outline, RoundedCornerShape(6.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        if (checked) Text("✓", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                    Text(
                        text = item.text,
                        style = MaterialTheme.typography.bodyMedium.copy(
                            textDecoration = if (checked) TextDecoration.LineThrough else TextDecoration.None
                        ),
                        color = if (checked) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f)
                    )
                    if (!item.tag.isNullOrBlank()) {
                        Surface(shape = RoundedCornerShape(50), color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)) {
                            Text(item.tag, style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp), modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp))
                        }
                    }
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------
// 3. MINI KANBAN BOARD (Tap any task card to move To Do -> Doing -> Done)
// ---------------------------------------------------------------------------

@Composable
internal fun RichKanbanCard(title: String?, tasks: List<KanbanTask>) {
    val sem = AuraThemeTokens.semantic
    val cols = remember(tasks) {
        mutableStateMapOf<Int, Int>().apply {
            tasks.forEachIndexed { idx, t -> this[idx] = t.column.coerceIn(0, 2) }
        }
    }
    val colSpecs = listOf(
        Triple("To Do", sem.ochreInk, sem.ochreWash),
        Triple("Doing", sem.accentCyan, sem.accentCyan.copy(alpha = 0.14f)),
        Triple("Done", sem.sageInk, sem.sageWash)
    )

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
        border = BorderStroke(1.dp, sem.hairline),
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp).testTag("rich_kanban_card")
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(title ?: "Mini Task Board", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold))
                Text("Tap card to move →", style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp), color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                colSpecs.forEachIndexed { colIdx, (label, ink, wash) ->
                    val colTasks = tasks.indices.filter { (cols[it] ?: 0) == colIdx }
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = wash.copy(alpha = 0.5f),
                        border = BorderStroke(1.dp, ink.copy(alpha = 0.25f)),
                        modifier = Modifier.width(156.dp)
                    ) {
                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("$label (${colTasks.size})", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold), color = ink)
                            if (colTasks.isEmpty()) {
                                Text("Empty", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            colTasks.forEach { tIdx ->
                                val t = tasks[tIdx]
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = MaterialTheme.colorScheme.surface,
                                    border = BorderStroke(1.dp, sem.hairline),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable { cols[tIdx] = ((cols[tIdx] ?: 0) + 1) % 3 }
                                        .testTag("kanban_task_$tIdx")
                                ) {
                                    Column(modifier = Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Text(t.title, style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium), maxLines = 3, overflow = TextOverflow.Ellipsis)
                                        if (!t.tag.isNullOrBlank()) {
                                            Text(t.tag, style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, fontFamily = MonoFontFamily), color = ink)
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
}

// ---------------------------------------------------------------------------
// 4. LIVE WHAT-IF SLIDER CALCULATOR (Zero-latency local math inside Chat!)
// ---------------------------------------------------------------------------

@Composable
internal fun RichCalcCard(spec: CalcSpec) {
    val sem = AuraThemeTokens.semantic
    val values = remember(spec) {
        mutableStateMapOf<Int, Float>().apply {
            spec.sliders.forEachIndexed { i, s -> this[i] = s.default }
        }
    }
    val v0 = (values[0] ?: 0f).toDouble()
    val v1 = (values[1] ?: 0f).toDouble()
    val v2 = (values[2] ?: 1f).toDouble()

    val result = when (spec.mode) {
        "sip" -> {
            // v0 = monthly ₹, v1 = annual %, v2 = years
            val r = (v1 / 100.0) / 12.0
            val n = (v2 * 12.0).coerceAtLeast(1.0)
            if (r <= 0.0) v0 * n else v0 * (((1.0 + r).pow(n) - 1.0) / r) * (1.0 + r)
        }
        "emi" -> {
            // v0 = loan amount, v1 = annual %, v2 = years
            val r = (v1 / 100.0) / 12.0
            val n = (v2 * 12.0).coerceAtLeast(1.0)
            if (r <= 0.0) v0 / n else v0 * r * (1.0 + r).pow(n) / ((1.0 + r).pow(n) - 1.0)
        }
        "compound" -> v0 * (1.0 + (v1 / 100.0)).pow(v2)
        "pct" -> v0 * (v1 / 100.0)
        "sum" -> spec.sliders.indices.sumOf { (values[it] ?: 0f).toDouble() }
        else -> spec.sliders.indices.fold(1.0) { acc, i -> acc * (values[i] ?: 1f).toDouble() }
    }
    val formatted = when {
        result >= 10_000_000 -> String.format(Locale.US, "%.2f Cr", result / 10_000_000.0)
        result >= 100_000 && spec.unit == "₹" -> String.format(Locale.US, "%.2f L", result / 100_000.0)
        else -> String.format(Locale.US, "%,.0f", result)
    }

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
        border = BorderStroke(1.dp, sem.sageBorder.copy(alpha = 0.7f)),
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp).testTag("rich_calc_card")
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(spec.title, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold))
                    Text(spec.resultLabel, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Surface(shape = RoundedCornerShape(12.dp), color = sem.sageWash) {
                    Text(
                        text = if (spec.unit in setOf("₹", "$", "€", "£")) "${spec.unit}$formatted" else "$formatted ${spec.unit}".trim(),
                        style = MaterialTheme.typography.titleMedium.copy(fontFamily = MonoFontFamily, fontWeight = FontWeight.Bold),
                        color = sem.sageInk,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }
            }
            HorizontalDivider(color = sem.hairline)
            spec.sliders.forEachIndexed { idx, s ->
                val cur = values[idx] ?: s.default
                Column {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(s.label, style = MaterialTheme.typography.labelMedium)
                        Text(
                            "${if (cur % 1f == 0f) cur.toInt() else String.format(Locale.US, "%.1f", cur)} ${s.unit}".trim(),
                            style = MaterialTheme.typography.labelMedium.copy(fontFamily = MonoFontFamily, fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Slider(
                        value = cur,
                        onValueChange = { values[idx] = it },
                        valueRange = s.min..s.max,
                        modifier = Modifier.fillMaxWidth().testTag("calc_slider_$idx")
                    )
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------
// 5. ANIMATED MULTI-DIMENSION SCORECARD (Ring Gauge + Grade + Bars)
// ---------------------------------------------------------------------------

@Composable
internal fun RichScorecardCard(
    title: String,
    overall: Int,
    grade: String,
    summary: String?,
    items: List<ScoreDimension>
) {
    val sem = AuraThemeTokens.semantic
    var started by remember(overall) { mutableStateOf(false) }
    LaunchedEffect(overall) { started = true }
    val ringColor = when {
        overall >= 78 -> sem.sageInk
        overall >= 50 -> sem.ochreInk
        else -> sem.terracottaInk
    }
    val sweep by animateFloatAsState(
        targetValue = if (started) (overall / 100f) * 360f else 0f,
        animationSpec = tween(750, easing = FastOutSlowInEasing),
        label = "score_ring"
    )

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
        border = BorderStroke(1.dp, sem.hairline),
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp).testTag("rich_scorecard_card")
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                Box(modifier = Modifier.size(68.dp), contentAlignment = Alignment.Center) {
                    Canvas(modifier = Modifier.size(64.dp)) {
                        drawArc(color = ringColor.copy(alpha = 0.14f), startAngle = 0f, sweepAngle = 360f, useCenter = false, style = Stroke(width = 10f, cap = StrokeCap.Round))
                        drawArc(color = ringColor, startAngle = -90f, sweepAngle = sweep, useCenter = false, style = Stroke(width = 10f, cap = StrokeCap.Round))
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(grade, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = ringColor)
                        Text("$overall", style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily, fontSize = 9.5.sp), color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(title, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold))
                    if (!summary.isNullOrBlank()) {
                        Text(summary, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            HorizontalDivider(color = sem.hairline)
            items.forEach { d ->
                val c = if (d.score >= 75) sem.sageInk else if (d.score >= 50) sem.ochreInk else sem.terracottaInk
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(d.label, style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium))
                        Text("${d.score}/100", style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily, fontWeight = FontWeight.SemiBold), color = c)
                    }
                    Box(modifier = Modifier.fillMaxWidth().height(7.dp).clip(CircleShape).background(c.copy(alpha = 0.14f))) {
                        Box(modifier = Modifier.fillMaxWidth((d.score / 100f).coerceIn(0.03f, 1f)).height(7.dp).clip(CircleShape).background(c))
                    }
                    if (!d.note.isNullOrBlank()) {
                        Text(d.note, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}
