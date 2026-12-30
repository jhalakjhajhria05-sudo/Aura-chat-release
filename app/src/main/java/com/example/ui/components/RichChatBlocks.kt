package com.example.ui.components

import android.content.Intent
import android.net.Uri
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
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.AuraThemeTokens
import com.example.ui.theme.MonoFontFamily
import kotlinx.coroutines.delay
import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

// ---------------------------------------------------------------------------
// Data models for structured chat blocks
// ---------------------------------------------------------------------------

internal sealed interface RichBlock {
    data class Heading(val level: Int, val text: String) : RichBlock
    data class Paragraph(val text: String) : RichBlock
    data class BulletItem(val text: String, val indentLevel: Int, val checked: Boolean?) : RichBlock
    data class NumberedItem(val number: String, val text: String, val indentLevel: Int) : RichBlock
    data class BlockQuote(val tone: String, val title: String?, val body: String) : RichBlock
    data object Divider : RichBlock
    data class Table(val headers: List<String>, val rows: List<List<String>>) : RichBlock
    data class CodeBlock(val language: String, val code: String) : RichBlock
    data class Tiles(val title: String?, val items: List<TileItem>) : RichBlock
    data class Chart(val spec: ChartSpec) : RichBlock
    data class Timeline(val title: String?, val subtitle: String?, val items: List<TimelineEntry>) : RichBlock
    data class Flow(val title: String?, val nodes: List<FlowNode>) : RichBlock
    data class Progress(val title: String?, val items: List<ProgressEntry>) : RichBlock
    data class Compare(val title: String?, val left: CompareSide, val right: CompareSide, val verdict: String?) : RichBlock
    data class Quiz(val title: String?, val questions: List<QuizQuestion>) : RichBlock
    data class Flashcards(val title: String?, val cards: List<FlashcardItem>) : RichBlock
    data class Checklist(val title: String?, val items: List<ChecklistEntry>) : RichBlock
    data class Kanban(val title: String?, val tasks: List<KanbanTask>) : RichBlock
    data class Calc(val spec: CalcSpec) : RichBlock
    data class Scorecard(val title: String, val overall: Int, val grade: String, val summary: String?, val items: List<ScoreDimension>) : RichBlock
    data class PendingVisual(val kind: String) : RichBlock
    data object Blank : RichBlock
}

internal data class TileItem(
    val label: String,
    val value: String,
    val subtitle: String? = null,
    val delta: String? = null,
    val trend: String? = null,
    val tone: String? = null
)

internal data class ChartSeries(
    val name: String,
    val values: List<Float>
)

internal data class ChartSpec(
    val type: String, // bar, hbar, line, area, donut, pie
    val title: String,
    val subtitle: String? = null,
    val unit: String = "",
    val xLabel: String? = null,
    val yLabel: String? = null,
    val labels: List<String>,
    val series: List<ChartSeries>
)

// ---------------------------------------------------------------------------
// Safe Markdown + Rich JSON Block Parser
// ---------------------------------------------------------------------------

internal fun normalizeSpecialChars(raw: String, unescapeControls: Boolean = true): String {
    if (raw.isEmpty()) return raw
    var s = raw
    // 1. Decode accidental double-escaped \uXXXX sequences (including UTF-16 surrogate pairs)
    if ("\\u" in s) {
        s = decodeUnicodeEscapes(s)
    }
    // 2. Decode accidental literal \n, \r\n, \t emitted by JSON/CoT wrappers outside code blocks
    if (unescapeControls) {
        if ("\\r\\n" in s) s = s.replace("\\r\\n", "\n")
        if ("\\n" in s) s = s.replace("\\n", "\n")
        if ("\\t" in s) s = s.replace("\\t", "    ")
        if ("\\\"" in s) s = s.replace("\\\"", "\"")
    }
    // 3. Decode HTML named and numeric/hex entities (&amp;, &mdash;, &#39;, &#x20B9;, etc.)
    if ('&' in s && ';' in s) {
        s = decodeHtmlEntities(s)
    }
    // 4. Normalize common LaTeX math symbols & fractions into crisp Unicode characters
    if ('\\' in s || '$' in s || '^' in s) {
        s = normalizeLatexMath(s)
    }
    return s
}

private val UNICODE_ESCAPE_REGEX = Regex("""\\u([0-9a-fA-F]{4})""")
private fun decodeUnicodeEscapes(input: String): String {
    return UNICODE_ESCAPE_REGEX.replace(input) { match ->
        val code = match.groupValues[1].toIntOrNull(16) ?: return@replace match.value
        code.toChar().toString()
    }
}

private val NAMED_HTML_ENTITIES = mapOf(
    "amp" to "&", "lt" to "<", "gt" to ">", "quot" to "\"", "apos" to "'",
    "nbsp" to " ", "ensp" to " ", "emsp" to " ", "thinsp" to " ",
    "mdash" to "—", "ndash" to "–", "minus" to "−", "hellip" to "…",
    "lsquo" to "‘", "rsquo" to "’", "ldquo" to "“", "rdquo" to "”",
    "bull" to "•", "middot" to "·", "copy" to "©", "reg" to "®", "trade" to "™",
    "deg" to "°", "times" to "×", "divide" to "÷", "plusmn" to "±",
    "le" to "≤", "ge" to "≥", "ne" to "≠", "asymp" to "≈", "equiv" to "≡",
    "rarr" to "→", "larr" to "←", "harr" to "↔", "uarr" to "↑", "darr" to "↓",
    "rArr" to "⇒", "lArr" to "⇐", "hArr" to "⇔",
    "infin" to "∞", "pi" to "π", "alpha" to "α", "beta" to "β", "gamma" to "γ",
    "delta" to "δ", "Delta" to "Δ", "theta" to "θ", "lambda" to "λ", "mu" to "μ",
    "sigma" to "σ", "omega" to "ω", "Omega" to "Ω", "sum" to "∑", "prod" to "∏",
    "radic" to "√", "int" to "∫", "part" to "∂", "euro" to "€", "pound" to "£",
    "yen" to "¥", "cent" to "¢", "sect" to "§", "para" to "¶", "frac12" to "½",
    "frac14" to "¼", "frac34" to "¾", "sup2" to "²", "sup3" to "³", "sup1" to "¹",
    "check" to "✓", "cross" to "✗", "star" to "★", "hearts" to "♥", "spades" to "♠"
)

private val HTML_ENTITY_REGEX = Regex("""&(#x[0-9a-fA-F]+|#[0-9]+|[a-zA-Z][a-zA-Z0-9]+);""")
private fun decodeHtmlEntities(input: String): String {
    return HTML_ENTITY_REGEX.replace(input) { match ->
        val token = match.groupValues[1]
        when {
            token.startsWith("#x", ignoreCase = true) -> {
                val cp = token.drop(2).toIntOrNull(16) ?: return@replace match.value
                if (Character.isValidCodePoint(cp)) String(Character.toChars(cp)) else match.value
            }
            token.startsWith("#") -> {
                val cp = token.drop(1).toIntOrNull() ?: return@replace match.value
                if (Character.isValidCodePoint(cp)) String(Character.toChars(cp)) else match.value
            }
            else -> NAMED_HTML_ENTITIES[token] ?: match.value
        }
    }
}

private val LATEX_INLINE_DOLLAR_REGEX = Regex("""\$\$([\s\S]+?)\$\$|\$([^\$\n]{1,120})\$""")
private val LATEX_FRAC_REGEX = Regex("""\\(?:d|t)?frac\{([^{}]+)\}\{([^{}]+)\}""")
private val LATEX_SQRT_REGEX = Regex("""\\sqrt\{([^{}]+)\}""")
private val LATEX_TEXT_REGEX = Regex("""\\(?:text|mathrm|mathbf|textit|operatorname)\{([^{}]+)\}""")
private val LATEX_SUP_REGEX = Regex("""\^(\{([0-9+\-()n]+)\}|([0-9]))""")
private val LATEX_SUB_REGEX = Regex("""_(\{([0-9+\-()]+)\})""")

private val LATEX_SYMBOLS = listOf(
    "\\Longleftrightarrow" to "⟺",
    "\\longrightarrow" to "⟶",
    "\\longleftarrow" to "⟵",
    "\\Leftrightarrow" to "⇔",
    "\\Rightarrow" to "⇒",
    "\\Leftarrow" to "⇐",
    "\\rightarrow" to "→",
    "\\leftarrow" to "←",
    "\\leftrightarrow" to "↔",
    "\\uparrow" to "↑",
    "\\downarrow" to "↓",
    "\\approx" to "≈",
    "\\equiv" to "≡",
    "\\propto" to "∝",
    "\\times" to "×",
    "\\cdot" to "·",
    "\\div" to "÷",
    "\\pm" to "±",
    "\\mp" to "∓",
    "\\leq" to "≤",
    "\\geq" to "≥",
    "\\neq" to "≠",
    "\\le" to "≤",
    "\\ge" to "≥",
    "\\ne" to "≠",
    "\\infty" to "∞",
    "\\degree" to "°",
    "\\circ" to "°",
    "\\partial" to "∂",
    "\\nabla" to "∇",
    "\\forall" to "∀",
    "\\exists" to "∃",
    "\\notin" to "∉",
    "\\in" to "∈",
    "\\subseteq" to "⊆",
    "\\subset" to "⊂",
    "\\supseteq" to "⊇",
    "\\supset" to "⊃",
    "\\cup" to "∪",
    "\\cap" to "∩",
    "\\emptyset" to "∅",
    "\\sum" to "∑",
    "\\prod" to "∏",
    "\\int" to "∫",
    "\\sqrt" to "√",
    "\\alpha" to "α",
    "\\beta" to "β",
    "\\gamma" to "γ",
    "\\delta" to "δ",
    "\\Delta" to "Δ",
    "\\epsilon" to "ε",
    "\\varepsilon" to "ε",
    "\\theta" to "θ",
    "\\Theta" to "Θ",
    "\\lambda" to "λ",
    "\\Lambda" to "Λ",
    "\\mu" to "μ",
    "\\pi" to "π",
    "\\Pi" to "Π",
    "\\rho" to "ρ",
    "\\sigma" to "σ",
    "\\Sigma" to "Σ",
    "\\tau" to "τ",
    "\\phi" to "φ",
    "\\Phi" to "Φ",
    "\\psi" to "ψ",
    "\\omega" to "ω",
    "\\Omega" to "Ω",
    "\\to" to "→",
    "\\dots" to "…",
    "\\ldots" to "…",
    "\\cdots" to "⋯",
    "\\angle" to "∠",
    "\\perp" to "⊥",
    "\\parallel" to "∥",
    "\\because" to "∵",
    "\\therefore" to "∴",
    "\\left" to "",
    "\\right" to ""
)

private val SUPERSCRIPT_MAP = mapOf(
    '0' to '⁰', '1' to '¹', '2' to '²', '3' to '³', '4' to '⁴',
    '5' to '⁵', '6' to '⁶', '7' to '⁷', '8' to '⁸', '9' to '⁹',
    '+' to '⁺', '-' to '⁻', '(' to '⁽', ')' to '⁾', 'n' to 'ⁿ'
)
private val SUBSCRIPT_MAP = mapOf(
    '0' to '₀', '1' to '₁', '2' to '₂', '3' to '₃', '4' to '₄',
    '5' to '₅', '6' to '₆', '7' to '₇', '8' to '₈', '9' to '₉',
    '+' to '₊', '-' to '₋', '(' to '₍', ')' to '₎'
)

private fun convertMathExpr(expr: String): String {
    var out = expr
    out = LATEX_TEXT_REGEX.replace(out) { it.groupValues[1] }
    var prev: String
    var guard = 0
    do {
        prev = out
        out = LATEX_FRAC_REGEX.replace(out) { "(${it.groupValues[1]})/(${it.groupValues[2]})" }
        out = LATEX_SQRT_REGEX.replace(out) { "√(${it.groupValues[1]})" }
        guard++
    } while (out != prev && guard < 4)

    for ((latex, unicode) in LATEX_SYMBOLS) {
        if (latex in out) {
            out = if (latex.all { it.isLetter() || it == '\\' }) {
                out.replace(Regex(Regex.escape(latex) + """(?![a-zA-Z])"""), unicode)
            } else {
                out.replace(latex, unicode)
            }
        }
    }
    out = LATEX_SUP_REGEX.replace(out) { m ->
        val raw = m.groupValues[2].ifEmpty { m.groupValues[3] }
        raw.map { SUPERSCRIPT_MAP[it] ?: it }.joinToString("")
    }
    out = LATEX_SUB_REGEX.replace(out) { m ->
        m.groupValues[2].map { SUBSCRIPT_MAP[it] ?: it }.joinToString("")
    }
    return out
}

private fun normalizeLatexMath(input: String): String {
    var out = input
    // Unwrap $$...$$ and genuine inline $math$ (skip pure currency like "$10 and $20")
    out = LATEX_INLINE_DOLLAR_REGEX.replace(out) { m ->
        val block = m.groupValues[1]
        val inline = m.groupValues[2]
        if (block.isNotEmpty()) {
            convertMathExpr(block.trim())
        } else {
            val looksLikeCurrency = inline.firstOrNull()?.isDigit() == true &&
                !inline.contains('\\') && !inline.contains('^') && !inline.contains('_') && !inline.contains('=')
            if (looksLikeCurrency) m.value else convertMathExpr(inline.trim())
        }
    }
    if ('\\' in out) {
        out = convertMathExpr(out)
    }
    return out
}

internal fun parseRichBlocks(text: String): List<RichBlock> {
    // Only unescape literal \n outside code fences so code snippets stay completely intact
    val lines = text.lines()
    val out = mutableListOf<RichBlock>()
    var i = 0

    while (i < lines.size) {
        val rawLine = lines[i]
        val trimmed = rawLine.trim()

        // 1. Fenced blocks (```tiles, ```chart, ```callout, ```code)
        if (trimmed.startsWith("```")) {
            val lang = trimmed.removePrefix("```").trim().lowercase()
            val fenceLines = mutableListOf<String>()
            var j = i + 1
            var closed = false
            while (j < lines.size) {
                if (lines[j].trim() == "```") {
                    closed = true
                    j++
                    break
                }
                fenceLines += lines[j]
                j++
            }
            val body = fenceLines.joinToString("\n").trim()
            val isVisualLang = lang in setOf(
                "tiles", "ui-tiles", "cards", "kpi",
                "chart", "graph", "plot",
                "callout", "note", "tip",
                "timeline", "roadmap", "history", "milestones",
                "flow", "flowchart", "diagram", "pipeline", "process",
                "progress", "bars", "goals",
                "compare", "versus", "vs", "proscons",
                "quiz", "mcq",
                "flashcards", "flashcard", "deck",
                "checklist", "todo", "tasks",
                "kanban", "board",
                "calc", "calculator", "slider",
                "scorecard", "rating", "rubric"
            )
            if (!closed && isVisualLang) {
                val label = when (lang) {
                    "chart", "graph", "plot" -> "Building chart…"
                    "callout", "note", "tip" -> "Formatting callout…"
                    "timeline", "roadmap", "history", "milestones" -> "Building timeline…"
                    "flow", "flowchart", "diagram", "pipeline", "process" -> "Drawing flowchart…"
                    "progress", "bars", "goals" -> "Building progress bars…"
                    "compare", "versus", "vs", "proscons" -> "Building comparison card…"
                    "quiz", "mcq" -> "Preparing interactive quiz…"
                    "flashcards", "flashcard", "deck" -> "Building flashcard deck…"
                    "checklist", "todo", "tasks" -> "Creating interactive checklist…"
                    "kanban", "board" -> "Setting up Kanban board…"
                    "calc", "calculator", "slider" -> "Building live calculator…"
                    "scorecard", "rating", "rubric" -> "Rendering scorecard…"
                    else -> "Building UI tiles…"
                }
                out += RichBlock.PendingVisual(label)
                i = j
                continue
            }

            when (lang) {
                "tiles", "ui-tiles", "cards", "kpi" -> {
                    val parsed = parseTilesJson(body)
                    out += parsed ?: RichBlock.CodeBlock(lang, body)
                }
                "chart", "graph", "plot" -> {
                    val parsed = parseChartJson(body)
                    out += parsed ?: RichBlock.CodeBlock(lang, body)
                }
                "timeline", "roadmap", "history", "milestones" -> {
                    val parsed = parseTimelineJson(body)
                    out += parsed ?: RichBlock.CodeBlock(lang, body)
                }
                "flow", "flowchart", "diagram", "pipeline", "process" -> {
                    val parsed = parseFlowJson(body)
                    out += parsed ?: RichBlock.CodeBlock(lang, body)
                }
                "progress", "bars", "goals" -> {
                    val parsed = parseProgressJson(body)
                    out += parsed ?: RichBlock.CodeBlock(lang, body)
                }
                "compare", "versus", "vs", "proscons" -> {
                    val parsed = parseCompareJson(body)
                    out += parsed ?: RichBlock.CodeBlock(lang, body)
                }
                "quiz", "mcq" -> {
                    val parsed = parseQuizJson(body)
                    out += parsed ?: RichBlock.CodeBlock(lang, body)
                }
                "flashcards", "flashcard", "deck" -> {
                    val parsed = parseFlashcardsJson(body)
                    out += parsed ?: RichBlock.CodeBlock(lang, body)
                }
                "checklist", "todo", "tasks" -> {
                    val parsed = parseChecklistJson(body)
                    out += parsed ?: RichBlock.CodeBlock(lang, body)
                }
                "kanban", "board" -> {
                    val parsed = parseKanbanJson(body)
                    out += parsed ?: RichBlock.CodeBlock(lang, body)
                }
                "calc", "calculator", "slider" -> {
                    val parsed = parseCalcJson(body)
                    out += parsed ?: RichBlock.CodeBlock(lang, body)
                }
                "scorecard", "rating", "rubric" -> {
                    val parsed = parseScorecardJson(body)
                    out += parsed ?: RichBlock.CodeBlock(lang, body)
                }
                "callout", "note", "tip", "warning" -> {
                    val parsed = parseCalloutBlock(lang, body)
                    out += parsed
                }
                else -> out += RichBlock.CodeBlock(lang, body)
            }
            i = j
            continue
        }

        // 2. Markdown table (pipe row followed by separator)
        val next = lines.getOrNull(i + 1)?.trim().orEmpty()
        val isSeparator = next.startsWith("|") && next.contains("---") && next.all { it in "|:- \t" }
        if (trimmed.startsWith("|") && trimmed.endsWith("|") && isSeparator) {
            val headers = splitPipeRow(trimmed)
            val rows = mutableListOf<List<String>>()
            var j = i + 2
            while (j < lines.size) {
                val r = lines[j].trim()
                if (!r.startsWith("|") || !r.contains("|")) break
                rows += splitPipeRow(r)
                j++
            }
            out += RichBlock.Table(headers, rows)
            i = j
            continue
        }

        // 3. Horizontal rule
        if (trimmed == "---" || trimmed == "***" || trimmed == "___") {
            out += RichBlock.Divider
            i++
            continue
        }

        // 4. Headings
        if (trimmed.startsWith("### ") || trimmed.startsWith("## ") || trimmed.startsWith("# ")) {
            val level = trimmed.takeWhile { it == '#' }.length.coerceIn(1, 3)
            val heading = trimmed.drop(level).trim()
            out += RichBlock.Heading(level, heading)
            i++
            continue
        }

        // 5. Blockquote / GitHub-style callout (> [!TIP] ...)
        if (trimmed.startsWith(">")) {
            val quoteLines = mutableListOf<String>()
            var j = i
            while (j < lines.size && lines[j].trim().startsWith(">")) {
                quoteLines += lines[j].trim().removePrefix(">").trimStart()
                j++
            }
            val first = quoteLines.firstOrNull().orEmpty()
            val alertMatch = Regex("""^\[!(TIP|INFO|NOTE|WARNING|WARN|SUCCESS|IMPORTANT)]\s*(.*)$""", RegexOption.IGNORE_CASE).find(first)
            if (alertMatch != null) {
                val tag = alertMatch.groupValues[1].uppercase()
                val titleFromFirst = alertMatch.groupValues[2].trim().ifBlank {
                    when (tag) {
                        "TIP" -> "Tip"
                        "WARNING", "WARN" -> "Heads up"
                        "SUCCESS" -> "Done"
                        "IMPORTANT" -> "Important"
                        else -> "Note"
                    }
                }
                val tone = when (tag) {
                    "TIP", "SUCCESS" -> "sage"
                    "WARNING", "WARN" -> "ochre"
                    "IMPORTANT" -> "terracotta"
                    else -> "info"
                }
                val bodyText = quoteLines.drop(1).joinToString("\n").trim()
                out += RichBlock.BlockQuote(tone, titleFromFirst, bodyText)
            } else {
                out += RichBlock.BlockQuote("info", null, quoteLines.joinToString("\n").trim())
            }
            i = j
            continue
        }

        // 6. Bullet & checklist items (supports nesting by leading spaces)
        val leadingSpaces = rawLine.takeWhile { it == ' ' || it == '\t' }.sumOf { if (it == '\t') 2 else 1 }
        val indentLevel = (leadingSpaces / 2).coerceIn(0, 3)
        when {
            trimmed.startsWith("- [x] ") || trimmed.startsWith("- [X] ") || trimmed.startsWith("* [x] ") -> {
                out += RichBlock.BulletItem(trimmed.drop(6).trim(), indentLevel, checked = true)
            }
            trimmed.startsWith("- [ ] ") || trimmed.startsWith("* [ ] ") -> {
                out += RichBlock.BulletItem(trimmed.drop(6).trim(), indentLevel, checked = false)
            }
            trimmed.startsWith("- ") || trimmed.startsWith("* ") || trimmed.startsWith("• ") -> {
                out += RichBlock.BulletItem(trimmed.drop(2).trim(), indentLevel, checked = null)
            }
            else -> {
                // 7. Numbered list item (e.g. "1. foo")
                val numMatch = Regex("""^(\d{1,3})[.)]\s+(.+)$""").find(trimmed)
                if (numMatch != null) {
                    out += RichBlock.NumberedItem(numMatch.groupValues[1], numMatch.groupValues[2], indentLevel)
                } else if (trimmed.isBlank()) {
                    out += RichBlock.Blank
                } else {
                    out += RichBlock.Paragraph(rawLine)
                }
            }
        }
        i++
    }

    return out
}

private fun splitPipeRow(line: String): List<String> =
    line.trim().removePrefix("|").removeSuffix("|").split("|").map { it.trim() }

private fun parseTilesJson(raw: String): RichBlock.Tiles? = runCatching {
    val trimmed = raw.trim()
    val title: String?
    val arr: JSONArray
    if (trimmed.startsWith("[")) {
        title = null
        arr = JSONArray(trimmed)
    } else {
        val obj = JSONObject(trimmed)
        title = obj.optString("title").takeIf { it.isNotBlank() }
        arr = obj.optJSONArray("items")
            ?: obj.optJSONArray("tiles")
            ?: obj.optJSONArray("cards")
            ?: return null
    }
    val items = buildList {
        for (idx in 0 until arr.length()) {
            val o = arr.optJSONObject(idx) ?: continue
            val label = o.optString("label").ifBlank { o.optString("title") }.trim()
            val value = o.optString("value").ifBlank { o.optString("metric") }.trim()
            if (label.isBlank() && value.isBlank()) continue
            add(
                TileItem(
                    label = label,
                    value = value,
                    subtitle = o.optString("sub").ifBlank { o.optString("subtitle").ifBlank { o.optString("note") } }.takeIf { it.isNotBlank() },
                    delta = o.optString("delta").ifBlank { o.optString("change").ifBlank { o.optString("badge") } }.takeIf { it.isNotBlank() },
                    trend = o.optString("trend").takeIf { it.isNotBlank() },
                    tone = o.optString("tone").ifBlank { o.optString("color") }.takeIf { it.isNotBlank() }
                )
            )
        }
    }
    if (items.isEmpty()) null else RichBlock.Tiles(title, items)
}.getOrNull()

private fun parseChartJson(raw: String): RichBlock.Chart? = runCatching {
    val obj = JSONObject(raw.trim())
    val rawType = obj.optString("type", "bar").lowercase().trim()
    val type = when (rawType) {
        "horizontal_bar", "horizontal", "hbar", "ranking" -> "hbar"
        "line", "sparkline", "trend" -> "line"
        "area", "spline" -> "area"
        "donut", "doughnut", "ring" -> "donut"
        "pie" -> "pie"
        else -> "bar"
    }
    val title = obj.optString("title", "Chart").trim().ifBlank { "Chart" }
    val subtitle = obj.optString("subtitle").ifBlank { obj.optString("note") }.takeIf { it.isNotBlank() }
    val unit = obj.optString("unit", "").trim()

    val labels = mutableListOf<String>()
    val series = mutableListOf<ChartSeries>()

    val labelsArr = obj.optJSONArray("labels")
    if (labelsArr != null) {
        for (i in 0 until labelsArr.length()) {
            labels += labelsArr.optString(i)
        }
    }

    val seriesArr = obj.optJSONArray("series")
    if (seriesArr != null && seriesArr.length() > 0) {
        for (sIdx in 0 until seriesArr.length()) {
            val sObj = seriesArr.optJSONObject(sIdx) ?: continue
            val name = sObj.optString("name", "Series ${sIdx + 1}")
            val valsArr = sObj.optJSONArray("values") ?: sObj.optJSONArray("data") ?: continue
            val vals = buildList {
                for (vIdx in 0 until valsArr.length()) {
                    add(valsArr.optDouble(vIdx, 0.0).toFloat())
                }
            }
            if (vals.isNotEmpty()) series += ChartSeries(name, vals)
        }
    } else {
        val valuesArr = obj.optJSONArray("values")
        if (valuesArr != null && valuesArr.length() > 0) {
            val vals = buildList {
                for (vIdx in 0 until valuesArr.length()) {
                    add(valuesArr.optDouble(vIdx, 0.0).toFloat())
                }
            }
            series += ChartSeries(obj.optString("series_name", title), vals)
        } else {
            val dataArr = obj.optJSONArray("data")
            if (dataArr != null && dataArr.length() > 0) {
                val vals = mutableListOf<Float>()
                for (dIdx in 0 until dataArr.length()) {
                    val item = dataArr.optJSONObject(dIdx)
                    if (item != null) {
                        if (labels.size <= dIdx) {
                            labels += item.optString("label", item.optString("name", "${dIdx + 1}"))
                        }
                        vals += item.optDouble("value", 0.0).toFloat()
                    } else {
                        vals += dataArr.optDouble(dIdx, 0.0).toFloat()
                    }
                }
                if (vals.isNotEmpty()) series += ChartSeries(title, vals)
            }
        }
    }

    if (series.isEmpty()) return null
    val maxLen = series.maxOf { it.values.size }
    while (labels.size < maxLen) labels += "${labels.size + 1}"

    val xLabel = obj.optString("x_label").ifBlank { obj.optString("xLabel") }.takeIf { it.isNotBlank() }
    val yLabel = obj.optString("y_label").ifBlank { obj.optString("yLabel") }.takeIf { it.isNotBlank() }

    RichBlock.Chart(
        ChartSpec(
            type = type,
            title = title,
            subtitle = subtitle,
            unit = unit,
            xLabel = xLabel,
            yLabel = yLabel,
            labels = labels.take(maxLen),
            series = series
        )
    )
}.getOrNull()

private fun parseCalloutBlock(lang: String, body: String): RichBlock.BlockQuote {
    val obj = runCatching { JSONObject(body) }.getOrNull()
    if (obj != null) {
        return RichBlock.BlockQuote(
            tone = obj.optString("tone", if (lang == "tip") "sage" else if (lang == "warning") "ochre" else "info"),
            title = obj.optString("title").takeIf { it.isNotBlank() },
            body = obj.optString("body").ifBlank { obj.optString("text") }
        )
    }
    val tone = when (lang) {
        "tip" -> "sage"
        "warning" -> "ochre"
        else -> "info"
    }
    val title = when (lang) {
        "tip" -> "Tip"
        "warning" -> "Heads up"
        "note" -> "Note"
        else -> null
    }
    return RichBlock.BlockQuote(tone, title, body)
}

// ---------------------------------------------------------------------------
// Inline rich text builder (bold, italic, inline code, safe http/https links)
// ---------------------------------------------------------------------------

internal fun buildRichInlineText(
    inputRaw: String,
    codeBg: Color,
    accent: Color,
    linkColor: Color
): AnnotatedString = buildAnnotatedString {
    var pos = 0
    while (pos < inputRaw.length) {
        val codeStart = inputRaw.indexOf('`', pos)
        val codeEnd = if (codeStart >= 0) inputRaw.indexOf('`', codeStart + 1) else -1
        if (codeStart >= 0 && codeEnd > codeStart) {
            if (codeStart > pos) {
                appendNormalizedRichSegment(
                    input = normalizeSpecialChars(inputRaw.substring(pos, codeStart), unescapeControls = true),
                    accent = accent,
                    linkColor = linkColor
                )
            }
            pushStyle(
                SpanStyle(
                    fontFamily = MonoFontFamily,
                    fontSize = 13.sp,
                    background = codeBg,
                    color = accent
                )
            )
            append(" ${inputRaw.substring(codeStart + 1, codeEnd)} ")
            pop()
            pos = codeEnd + 1
        } else {
            appendNormalizedRichSegment(
                input = normalizeSpecialChars(inputRaw.substring(pos), unescapeControls = true),
                accent = accent,
                linkColor = linkColor
            )
            break
        }
    }
}

private fun AnnotatedString.Builder.appendNormalizedRichSegment(
    input: String,
    accent: Color,
    linkColor: Color
) {
    var i = 0
    while (i < input.length) {
        // Backslash-escaped special markdown characters (\*, \_, \[, \], \|, \#, \$, \\)
        if (input[i] == '\\' && i + 1 < input.length && input[i + 1] in "*_`[]()|#$\\~>-") {
            append(input[i + 1])
            i += 2
            continue
        }
        // Bold **text** or __text__
        if (i + 1 < input.length &&
            ((input[i] == '*' && input[i + 1] == '*') || (input[i] == '_' && input[i + 1] == '_'))
        ) {
            val marker = if (input[i] == '*') "**" else "__"
            val end = input.indexOf(marker, i + 2)
            if (end > i + 2) {
                pushStyle(SpanStyle(fontWeight = FontWeight.SemiBold))
                append(input.substring(i + 2, end).replace("\\*", "*").replace("\\_", "_"))
                pop()
                i = end + 2
                continue
            }
        }
        // Strikethrough ~~text~~
        if (i + 1 < input.length && input[i] == '~' && input[i + 1] == '~') {
            val end = input.indexOf("~~", i + 2)
            if (end > i + 2) {
                pushStyle(SpanStyle(textDecoration = TextDecoration.LineThrough))
                append(input.substring(i + 2, end))
                pop()
                i = end + 2
                continue
            }
        }
        // Markdown link [label](https://...)
        if (input[i] == '[') {
            val closeBracket = input.indexOf(']', i + 1)
            if (closeBracket > i + 1 && closeBracket + 1 < input.length && input[closeBracket + 1] == '(') {
                val closeParen = input.indexOf(')', closeBracket + 2)
                if (closeParen > closeBracket + 2) {
                    val label = input.substring(i + 1, closeBracket)
                    val url = input.substring(closeBracket + 2, closeParen).trim()
                    if (url.startsWith("https://") || url.startsWith("http://")) {
                        pushStringAnnotation("URL", url)
                        pushStyle(
                            SpanStyle(
                                color = linkColor,
                                textDecoration = TextDecoration.Underline,
                                fontWeight = FontWeight.Medium
                            )
                        )
                        append(label)
                        pop()
                        pop()
                        i = closeParen + 1
                        continue
                    }
                }
            }
        }
        // Italic *text*
        if (input[i] == '*' && (i + 1 < input.length && input[i + 1] != ' ' && input[i + 1] != '*')) {
            val end = input.indexOf('*', i + 1)
            if (end > i + 1 && input[end - 1] != ' ') {
                pushStyle(SpanStyle(fontStyle = FontStyle.Italic))
                append(input.substring(i + 1, end))
                pop()
                i = end + 1
                continue
            }
        }
        // Word-boundary italic _text_ (does NOT break snake_case_identifiers!)
        val prevIsWord = i > 0 && input[i - 1].isLetterOrDigit()
        if (input[i] == '_' && !prevIsWord && (i + 1 < input.length && input[i + 1] != ' ' && input[i + 1] != '_')) {
            val end = input.indexOf('_', i + 1)
            val nextIsWord = end >= 0 && end + 1 < input.length && input[end + 1].isLetterOrDigit()
            if (end > i + 1 && input[end - 1] != ' ' && !nextIsWord) {
                pushStyle(SpanStyle(fontStyle = FontStyle.Italic))
                append(input.substring(i + 1, end))
                pop()
                i = end + 1
                continue
            }
        }
        append(input[i])
        i++
    }
}

// ---------------------------------------------------------------------------
// Composables for each rich block
// ---------------------------------------------------------------------------

@Composable
internal fun RichInlineText(
    text: String,
    color: Color,
    codeBg: Color,
    accent: Color,
    style: androidx.compose.ui.text.TextStyle,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val linkColor = MaterialTheme.colorScheme.primary
    val annotated = remember(text, codeBg, accent, linkColor) {
        buildRichInlineText(text, codeBg, accent, linkColor)
    }
    val hasLink = remember(annotated) {
        annotated.getStringAnnotations("URL", 0, annotated.length).isNotEmpty()
    }
    if (hasLink) {
        @Suppress("DEPRECATION")
        androidx.compose.foundation.text.ClickableText(
            text = annotated,
            style = style.copy(color = color),
            modifier = modifier,
            onClick = { offset ->
                annotated.getStringAnnotations("URL", offset, offset).firstOrNull()?.let { ann ->
                    runCatching {
                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(ann.item)))
                    }
                }
            }
        )
    } else {
        Text(
            text = annotated,
            style = style,
            color = color,
            modifier = modifier
        )
    }
}

@Composable
internal fun RichPendingVisualCard(label: String) {
    val sem = AuraThemeTokens.semantic
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
        border = BorderStroke(1.dp, sem.hairline),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = AuraIcons.SparkTools,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
internal fun RichCalloutCard(
    tone: String,
    title: String?,
    body: String,
    codeBg: Color,
    accent: Color
) {
    val sem = AuraThemeTokens.semantic
    val (bg, stripe, ink) = when (tone.lowercase()) {
        "sage", "green", "success", "tip" -> Triple(sem.sageWash, sem.sageInk, sem.sageInk)
        "ochre", "amber", "warn", "warning" -> Triple(sem.ochreWash, sem.ochreInk, sem.ochreInk)
        "terracotta", "red", "error", "danger", "important" -> Triple(sem.terracottaWash, sem.terracottaInk, sem.terracottaInk)
        else -> Triple(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f), MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.primary)
    }
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = bg,
        border = BorderStroke(1.dp, stripe.copy(alpha = 0.22f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(modifier = Modifier.fillMaxWidth()) {
            Box(
                modifier = Modifier
                    .width(4.dp)
                    .heightIn(min = 38.dp)
                    .background(stripe)
            )
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                if (!title.isNullOrBlank()) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = ink
                    )
                }
                if (body.isNotBlank()) {
                    RichInlineText(
                        text = body,
                        color = MaterialTheme.colorScheme.onSurface,
                        codeBg = codeBg,
                        accent = accent,
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }
        }
    }
}

@Composable
internal fun RichCodeBlockCard(language: String, code: String) {
    val sem = AuraThemeTokens.semantic
    val clipboard = LocalClipboardManager.current
    var copied by remember(code) { mutableStateOf(false) }

    LaunchedEffect(copied) {
        if (copied) {
            delay(1800)
            copied = false
        }
    }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = sem.codeSurface,
        border = BorderStroke(1.dp, sem.hairline),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f))
                    .padding(start = 12.dp, end = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = language.ifBlank { "code" }.uppercase(),
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = MonoFontFamily,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 0.6.sp
                    ),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                IconButton(
                    onClick = {
                        clipboard.setText(AnnotatedString(code))
                        copied = true
                    }
                ) {
                    Icon(
                        imageVector = if (copied) AuraIcons.Shield else AuraIcons.Copy,
                        contentDescription = if (copied) "Copied" else "Copy code",
                        tint = if (copied) sem.sageInk else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
            Text(
                text = code,
                style = MaterialTheme.typography.bodySmall.copy(
                    fontFamily = MonoFontFamily,
                    fontSize = 12.sp,
                    lineHeight = 18.sp
                ),
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 12.dp, vertical = 10.dp)
            )
        }
    }
}

@Composable
internal fun RichTilesGrid(
    title: String?,
    items: List<TileItem>
) {
    val sem = AuraThemeTokens.semantic
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (!title.isNullOrBlank()) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 2.dp)
            )
        }
        val rows = items.chunked(2)
        rows.forEach { rowItems ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                rowItems.forEach { tile ->
                    val resolvedTone = tile.tone?.lowercase()
                    val accentColor = when (resolvedTone) {
                        "sage", "green", "positive" -> sem.sageInk
                        "ochre", "amber", "warning" -> sem.ochreInk
                        "terracotta", "red", "negative" -> sem.terracottaInk
                        "teal", "cyan" -> sem.accentCyan
                        else -> MaterialTheme.colorScheme.primary
                    }
                    val washColor = when (resolvedTone) {
                        "sage", "green", "positive" -> sem.sageWash.copy(alpha = 0.65f)
                        "ochre", "amber", "warning" -> sem.ochreWash.copy(alpha = 0.65f)
                        "terracotta", "red", "negative" -> sem.terracottaWash.copy(alpha = 0.65f)
                        else -> MaterialTheme.colorScheme.surface.copy(alpha = 0.94f)
                    }
                    val deltaColor = when {
                        tile.trend.equals("up", true) -> sem.sageInk to sem.sageWash
                        tile.trend.equals("down", true) -> sem.terracottaInk to sem.terracottaWash
                        tile.delta?.startsWith("+") == true -> sem.sageInk to sem.sageWash
                        tile.delta?.startsWith("-") == true -> sem.terracottaInk to sem.terracottaWash
                        else -> accentColor to accentColor.copy(alpha = 0.12f)
                    }

                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = washColor,
                        border = BorderStroke(1.dp, if (resolvedTone != null) accentColor.copy(alpha = 0.22f) else sem.hairline),
                        modifier = Modifier.weight(1f)
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = tile.label.uppercase(),
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = FontWeight.SemiBold,
                                        letterSpacing = 0.5.sp
                                    ),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                if (!tile.delta.isNullOrBlank()) {
                                    Surface(
                                        shape = RoundedCornerShape(50),
                                        color = deltaColor.second
                                    ) {
                                        Text(
                                            text = tile.delta,
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontWeight = FontWeight.SemiBold,
                                                fontSize = 10.sp
                                            ),
                                            color = deltaColor.first,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                            }
                            Text(
                                text = tile.value,
                                style = MaterialTheme.typography.headlineSmall.copy(
                                    fontWeight = FontWeight.Bold,
                                    fontFeatureSettings = "tnum"
                                ),
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (!tile.subtitle.isNullOrBlank()) {
                                Text(
                                    text = tile.subtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
                if (rowItems.size == 1 && items.size > 2) {
                    Spacer(Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
internal fun RichMarkdownTableCard(
    headers: List<String>,
    rows: List<List<String>>,
    codeBg: Color,
    accent: Color
) {
    val sem = AuraThemeTokens.semantic
    val clipboard = LocalClipboardManager.current
    val hScroll = rememberScrollState()
    var copied by remember(headers, rows) { mutableStateOf(false) }

    LaunchedEffect(copied) {
        if (copied) {
            delay(1800)
            copied = false
        }
    }

    val numericColumns = remember(headers, rows) {
        headers.indices.map { col ->
            val values = rows.mapNotNull { it.getOrNull(col)?.trim()?.takeIf { s -> s.isNotEmpty() } }
            values.isNotEmpty() && values.all { it.matches(Regex("""^[+\-₹$€£]?\d[\d,.\s%kKmMbBxX/]*$""")) }
        }
    }

    // Compute ONE exact fixed width per column across header + every row so headings & cells align strictly.
    val columnWidths = remember(headers, rows, numericColumns) {
        headers.indices.map { col ->
            val headerLen = headers[col].replace("**", "").length
            val maxCellLen = rows.maxOfOrNull { r ->
                r.getOrNull(col).orEmpty().replace("**", "").replace("`", "").length
            } ?: 0
            val maxChars = max(headerLen, maxCellLen)
            val isNum = numericColumns.getOrElse(col) { false }
            val dpWidth = when {
                isNum -> (maxChars * 8 + 28).coerceIn(72, 132)
                else -> (maxChars * 7 + 30).coerceIn(88, 196)
            }
            dpWidth.dp
        }
    }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.98f),
        border = BorderStroke(1.dp, sem.hairline),
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
    ) {
        Column {
            // Subtle header strip with row count & copy
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f))
                    .padding(start = 12.dp, end = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "TABLE · ${rows.size} ${if (rows.size == 1) "ROW" else "ROWS"} · ${headers.size} COLS",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 0.5.sp
                    ),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                IconButton(
                    onClick = {
                        val md = buildString {
                            appendLine("| ${headers.joinToString(" | ")} |")
                            appendLine("| ${headers.joinToString(" | ") { "---" }} |")
                            rows.forEach { appendLine("| ${it.joinToString(" | ")} |") }
                        }.trim()
                        clipboard.setText(AnnotatedString(md))
                        copied = true
                    }
                ) {
                    Icon(
                        imageVector = if (copied) AuraIcons.Shield else AuraIcons.Copy,
                        contentDescription = if (copied) "Copied table" else "Copy table",
                        tint = if (copied) sem.sageInk else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
            HorizontalDivider(color = sem.hairline)
            Column(modifier = Modifier.horizontalScroll(hScroll)) {
                // Header row with exact fixed cell widths and vertical hairline dividers
                Row(
                    modifier = Modifier
                        .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.38f)),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    headers.forEachIndexed { colIdx, h ->
                        val isNum = numericColumns.getOrElse(colIdx) { false }
                        val colW = columnWidths.getOrElse(colIdx) { 104.dp }
                        Box(
                            modifier = Modifier
                                .width(colW)
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            contentAlignment = if (isNum) Alignment.CenterEnd else Alignment.CenterStart
                        ) {
                            Text(
                                text = h.replace("**", ""),
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontWeight = FontWeight.SemiBold,
                                    lineHeight = 16.sp
                                ),
                                color = MaterialTheme.colorScheme.onSurface,
                                textAlign = if (isNum) TextAlign.End else TextAlign.Start,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (colIdx < headers.lastIndex) {
                            Box(
                                modifier = Modifier
                                    .width(1.dp)
                                    .height(22.dp)
                                    .background(sem.hairline.copy(alpha = 0.7f))
                            )
                        }
                    }
                }
                HorizontalDivider(thickness = 1.2.dp, color = sem.hairline)

                rows.forEachIndexed { idx, row ->
                    if (idx > 0) {
                        HorizontalDivider(color = sem.hairline.copy(alpha = 0.6f))
                    }
                    Row(
                        modifier = Modifier
                            .background(if (idx % 2 == 1) codeBg.copy(alpha = 0.38f) else Color.Transparent),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        headers.indices.forEach { colIdx ->
                            val cell = row.getOrElse(colIdx) { "" }
                            val isNum = numericColumns.getOrElse(colIdx) { false }
                            val colW = columnWidths.getOrElse(colIdx) { 104.dp }
                            Box(
                                modifier = Modifier
                                    .width(colW)
                                    .padding(horizontal = 12.dp, vertical = 9.dp),
                                contentAlignment = if (isNum) Alignment.CenterEnd else Alignment.CenterStart
                            ) {
                                RichInlineText(
                                    text = cell,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    codeBg = codeBg,
                                    accent = accent,
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        fontSize = 12.5.sp,
                                        lineHeight = 17.5.sp,
                                        fontWeight = if (colIdx == 0) FontWeight.Medium else FontWeight.Normal,
                                        textAlign = if (isNum) TextAlign.End else TextAlign.Start,
                                        fontFeatureSettings = if (isNum) "tnum" else null
                                    )
                                )
                            }
                            if (colIdx < headers.lastIndex) {
                                Box(
                                    modifier = Modifier
                                        .width(1.dp)
                                        .height(20.dp)
                                        .background(sem.hairline.copy(alpha = 0.45f))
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
// Native Animated Canvas Charts (bar, hbar, line, area, donut, pie)
// ---------------------------------------------------------------------------

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun RichChartCard(spec: ChartSpec) {
    val sem = AuraThemeTokens.semantic
    val palette = listOf(
        MaterialTheme.colorScheme.primary,
        sem.accentCyan,
        sem.sageInk,
        sem.ochreInk,
        sem.terracottaInk,
        MaterialTheme.colorScheme.secondary
    )
    var animTarget by remember(spec) { mutableStateOf(0f) }
    LaunchedEffect(spec) { animTarget = 1f }
    val progress by animateFloatAsState(
        targetValue = animTarget,
        animationSpec = tween(durationMillis = 720, easing = FastOutSlowInEasing),
        label = "chart_anim"
    )
    var selectedIdx by remember(spec) { mutableIntStateOf(-1) }

    val primarySeries = spec.series.firstOrNull() ?: return
    val isPie = spec.type == "donut" || spec.type == "pie"

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
        border = BorderStroke(1.dp, sem.hairline),
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = spec.title,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    if (!spec.subtitle.isNullOrBlank()) {
                        Text(
                            text = spec.subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Surface(
                    shape = RoundedCornerShape(50),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
                ) {
                    Text(
                        text = spec.type.uppercase(),
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold, fontSize = 10.sp),
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }

            // Selected value chip if user tapped a datum
            if (selectedIdx in spec.labels.indices && !isPie) {
                val summary = spec.series.joinToString(" · ") { s ->
                    val v = s.values.getOrElse(selectedIdx) { 0f }
                    if (spec.series.size > 1) "${s.name}: ${formatChartNum(v, spec.unit)}"
                    else formatChartNum(v, spec.unit)
                }
                Surface(
                    shape = RoundedCornerShape(50),
                    color = sem.sageWash,
                    border = BorderStroke(1.dp, sem.sageBorder)
                ) {
                    Text(
                        text = "${spec.labels[selectedIdx]}  →  $summary",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = sem.sageInk,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            // Legend for multi-series Cartesian charts
            if (!isPie && spec.series.size > 1) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    spec.series.forEachIndexed { idx, s ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(9.dp)
                                    .clip(CircleShape)
                                    .background(palette[idx % palette.size])
                            )
                            Text(
                                text = s.name,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            when (spec.type) {
                "hbar" -> HorizontalBarChartBody(
                    labels = spec.labels,
                    values = primarySeries.values,
                    unit = spec.unit,
                    palette = palette,
                    progress = progress,
                    selectedIdx = selectedIdx,
                    onSelect = { selectedIdx = if (selectedIdx == it) -1 else it }
                )
                "line", "area" -> LineAreaChartBody(
                    labels = spec.labels,
                    series = spec.series,
                    unit = spec.unit,
                    xLabel = spec.xLabel,
                    yLabel = spec.yLabel,
                    fillArea = spec.type == "area",
                    palette = palette,
                    gridColor = sem.hairline,
                    axisColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f),
                    labelColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    progress = progress
                )
                "donut", "pie" -> DonutPieChartBody(
                    labels = spec.labels,
                    values = primarySeries.values,
                    unit = spec.unit,
                    isDonut = spec.type == "donut",
                    palette = palette,
                    progress = progress,
                    selectedIdx = selectedIdx,
                    onSelect = { selectedIdx = if (selectedIdx == it) -1 else it }
                )
                else -> VerticalBarChartBody(
                    labels = spec.labels,
                    series = spec.series,
                    unit = spec.unit,
                    xLabel = spec.xLabel,
                    yLabel = spec.yLabel,
                    palette = palette,
                    gridColor = sem.hairline,
                    axisColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f),
                    labelColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    progress = progress,
                    selectedIdx = selectedIdx,
                    onSelect = { selectedIdx = if (selectedIdx == it) -1 else it }
                )
            }

            // Interactive x-axis datum selector pills for small single/multi Cartesian charts
            if (!isPie && spec.type != "hbar" && spec.labels.size in 2..8) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    spec.labels.forEachIndexed { idx, label ->
                        val active = idx == selectedIdx
                        Surface(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .clickable { selectedIdx = if (active) -1 else idx },
                            shape = RoundedCornerShape(50),
                            color = if (active) MaterialTheme.colorScheme.primaryContainer else Color.Transparent,
                            border = BorderStroke(1.dp, if (active) MaterialTheme.colorScheme.primary else sem.hairline)
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal
                                ),
                                color = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun VerticalBarChartBody(
    labels: List<String>,
    series: List<ChartSeries>,
    unit: String,
    xLabel: String?,
    yLabel: String?,
    palette: List<Color>,
    gridColor: Color,
    axisColor: Color,
    labelColor: Color,
    progress: Float,
    selectedIdx: Int,
    onSelect: (Int) -> Unit
) {
    val allVals = series.flatMap { it.values }
    val rawMax = max(allVals.maxOrNull() ?: 1f, 0.001f)
    val niceMax = computeNiceAxisMax(rawMax)
    val yTicks = listOf(niceMax, niceMax * 0.75f, niceMax * 0.5f, niceMax * 0.25f, 0f)
    val widestTick = yTicks.maxOf { formatChartAxisTick(it, unit).length }
    val yAxisWidth = (widestTick * 6.5f + 14f).coerceIn(40f, 64f).dp
    val count = labels.size
    val chartHeight = 168.dp

    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        // Optional Y-axis title above the axis column
        if (!yLabel.isNullOrBlank()) {
            Text(
                text = yLabel,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Medium
                ),
                color = labelColor.copy(alpha = 0.85f),
                modifier = Modifier.padding(start = 2.dp, bottom = 2.dp)
            )
        }

        // Single-series value labels aligned strictly above the plot area (offset by yAxisWidth)
        if (series.size == 1 && count <= 8) {
            Row(modifier = Modifier.fillMaxWidth()) {
                Spacer(Modifier.width(yAxisWidth + 6.dp))
                Row(modifier = Modifier.weight(1f)) {
                    series.first().values.take(count).forEachIndexed { idx, v ->
                        Text(
                            text = formatChartNum(v, unit),
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 9.5.sp,
                                fontWeight = if (idx == selectedIdx) FontWeight.Bold else FontWeight.Medium,
                                fontFeatureSettings = "tnum"
                            ),
                            color = if (idx == selectedIdx) palette[0] else labelColor,
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        // Plot row: Y-axis labels column + Canvas with Y-axis, X-axis, ticks, gridlines & flush flat-bottom bars
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(chartHeight),
            verticalAlignment = Alignment.Top
        ) {
            // Y-axis tick labels aligned to the exact 0/25/50/75/100% gridlines
            Box(
                modifier = Modifier
                    .width(yAxisWidth)
                    .height(chartHeight)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(chartHeight),
                    verticalArrangement = Arrangement.SpaceBetween,
                    horizontalAlignment = Alignment.End
                ) {
                    yTicks.forEach { tick ->
                        Text(
                            text = formatChartAxisTick(tick, unit),
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 9.5.sp,
                                fontFeatureSettings = "tnum",
                                lineHeight = 11.sp
                            ),
                            color = labelColor,
                            textAlign = TextAlign.End,
                            maxLines = 1
                        )
                    }
                }
            }

            Spacer(Modifier.width(6.dp))

            Canvas(
                modifier = Modifier
                    .weight(1f)
                    .height(chartHeight)
            ) {
                val w = size.width
                val h = size.height
                val topPad = 6f
                val bottomPad = 6f
                val plotH = (h - topPad - bottomPad).coerceAtLeast(10f)
                val baselineY = topPad + plotH
                val dash = PathEffect.dashPathEffect(floatArrayOf(6f, 6f))

                // Horizontal dashed gridlines + Y-axis tick marks
                listOf(0f, 0.25f, 0.5f, 0.75f, 1f).forEach { frac ->
                    val y = topPad + plotH * frac
                    if (frac < 1f) {
                        drawLine(
                            color = gridColor.copy(alpha = 0.65f),
                            start = Offset(0f, y),
                            end = Offset(w, y),
                            strokeWidth = 1f,
                            pathEffect = dash
                        )
                    }
                    // Tiny Y-axis tick notch
                    drawLine(
                        color = axisColor,
                        start = Offset(-6f, y),
                        end = Offset(0f, y),
                        strokeWidth = 1.6f
                    )
                }

                // Draw bars anchored strictly flush to the X-axis baseline with flat bottom & rounded top
                if (count > 0) {
                    val groupW = w / count
                    val innerPad = (groupW * 0.16f).coerceIn(5f, 20f)
                    val usableW = (groupW - innerPad * 2f).coerceAtLeast(6f)
                    val sCount = series.size.coerceAtLeast(1)
                    val barGap = if (sCount > 1) 4f else 0f
                    val barW = ((usableW - barGap * (sCount - 1)) / sCount).coerceIn(8f, 48f)
                    val totalBarsW = barW * sCount + barGap * (sCount - 1)

                    for (i in 0 until count) {
                        val centerX = (i + 0.5f) * groupW
                        val startX = centerX - totalBarsW / 2f

                        // X-axis tick notch centered strictly under each group
                        drawLine(
                            color = axisColor,
                            start = Offset(centerX, baselineY),
                            end = Offset(centerX, baselineY + 6f),
                            strokeWidth = 1.5f
                        )

                        series.forEachIndexed { sIdx, s ->
                            val raw = s.values.getOrElse(i) { 0f }.coerceAtLeast(0f)
                            val barH = ((raw / niceMax) * plotH * progress).coerceIn(0f, plotH)
                            if (barH <= 0f) return@forEachIndexed
                            val left = startX + sIdx * (barW + barGap)
                            val top = baselineY - barH
                            val r = min(min(barW / 3f, barH), 9f)
                            val barPath = Path().apply {
                                moveTo(left, baselineY)
                                lineTo(left, top + r)
                                quadraticTo(left, top, left + r, top)
                                lineTo(left + barW - r, top)
                                quadraticTo(left + barW, top, left + barW, top + r)
                                lineTo(left + barW, baselineY)
                                close()
                            }
                            val baseColor = palette[(if (sCount == 1) 0 else sIdx) % palette.size]
                            val finalColor = if (selectedIdx == -1 || selectedIdx == i) baseColor else baseColor.copy(alpha = 0.30f)
                            drawPath(path = barPath, color = finalColor)
                        }
                    }
                }

                // Crisp solid Y-axis vertical line & X-axis horizontal baseline drawn on top for sharp origin corner
                drawLine(
                    color = axisColor,
                    start = Offset(0f, topPad),
                    end = Offset(0f, baselineY),
                    strokeWidth = 2f,
                    cap = StrokeCap.Square
                )
                drawLine(
                    color = axisColor,
                    start = Offset(0f, baselineY),
                    end = Offset(w, baselineY),
                    strokeWidth = 2f,
                    cap = StrokeCap.Square
                )
            }
        }

        // X-axis category labels aligned strictly under each bar group (offset by exact same yAxisWidth)
        Row(modifier = Modifier.fillMaxWidth()) {
            Spacer(Modifier.width(yAxisWidth + 6.dp))
            Row(modifier = Modifier.weight(1f)) {
                labels.forEachIndexed { idx, label ->
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 10.sp,
                            fontWeight = if (idx == selectedIdx) FontWeight.SemiBold else FontWeight.Normal,
                            lineHeight = 13.sp
                        ),
                        color = if (idx == selectedIdx) MaterialTheme.colorScheme.onSurface else labelColor,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(6.dp))
                            .clickable { onSelect(idx) }
                            .padding(horizontal = 2.dp, vertical = 2.dp)
                    )
                }
            }
        }

        // Optional X-axis title centered under the plot area
        if (!xLabel.isNullOrBlank()) {
            Row(modifier = Modifier.fillMaxWidth()) {
                Spacer(Modifier.width(yAxisWidth + 6.dp))
                Text(
                    text = xLabel,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Medium
                    ),
                    color = labelColor.copy(alpha = 0.85f),
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun HorizontalBarChartBody(
    labels: List<String>,
    values: List<Float>,
    unit: String,
    palette: List<Color>,
    progress: Float,
    selectedIdx: Int,
    onSelect: (Int) -> Unit
) {
    val maxVal = max(values.maxOrNull() ?: 1f, 0.001f)
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        labels.forEachIndexed { idx, label ->
            val raw = values.getOrElse(idx) { 0f }.coerceAtLeast(0f)
            val frac = ((raw / maxVal) * progress).coerceIn(0f, 1f)
            val barColor = palette[idx % palette.size]
            val dimmed = selectedIdx != -1 && selectedIdx != idx

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .clickable { onSelect(idx) }
                    .padding(vertical = 2.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontWeight = if (idx == selectedIdx) FontWeight.SemiBold else FontWeight.Medium
                        ),
                        color = if (dimmed) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = formatChartNum(raw, unit),
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = FontWeight.SemiBold,
                            fontFeatureSettings = "tnum"
                        ),
                        color = if (dimmed) MaterialTheme.colorScheme.onSurfaceVariant else barColor
                    )
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(10.dp)
                        .clip(RoundedCornerShape(50))
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f))
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(frac.coerceAtLeast(if (raw > 0f) 0.03f else 0f))
                            .height(10.dp)
                            .clip(RoundedCornerShape(50))
                            .background(if (dimmed) barColor.copy(alpha = 0.35f) else barColor)
                    )
                }
            }
        }
    }
}

@Composable
private fun LineAreaChartBody(
    labels: List<String>,
    series: List<ChartSeries>,
    unit: String,
    xLabel: String?,
    yLabel: String?,
    fillArea: Boolean,
    palette: List<Color>,
    gridColor: Color,
    axisColor: Color,
    labelColor: Color,
    progress: Float
) {
    val allVals = series.flatMap { it.values }
    val rawMax = max(allVals.maxOrNull() ?: 1f, 0.001f)
    val rawMin = min(allVals.minOrNull() ?: 0f, 0f)
    val niceMax = computeNiceAxisMax(rawMax)
    val span = max(niceMax - rawMin, 0.001f)
    val yTicks = listOf(niceMax, rawMin + span * 0.75f, rawMin + span * 0.5f, rawMin + span * 0.25f, rawMin)
    val widestTick = yTicks.maxOf { formatChartAxisTick(it, unit).length }
    val yAxisWidth = (widestTick * 6.5f + 14f).coerceIn(40f, 64f).dp
    val chartHeight = 168.dp

    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        if (!yLabel.isNullOrBlank()) {
            Text(
                text = yLabel,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, fontWeight = FontWeight.Medium),
                color = labelColor.copy(alpha = 0.85f),
                modifier = Modifier.padding(start = 2.dp, bottom = 2.dp)
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(chartHeight),
            verticalAlignment = Alignment.Top
        ) {
            Column(
                modifier = Modifier
                    .width(yAxisWidth)
                    .height(chartHeight),
                verticalArrangement = Arrangement.SpaceBetween,
                horizontalAlignment = Alignment.End
            ) {
                yTicks.forEach { tick ->
                    Text(
                        text = formatChartAxisTick(tick, unit),
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 9.5.sp,
                            fontFeatureSettings = "tnum",
                            lineHeight = 11.sp
                        ),
                        color = labelColor,
                        textAlign = TextAlign.End,
                        maxLines = 1
                    )
                }
            }

            Spacer(Modifier.width(6.dp))

            Canvas(
                modifier = Modifier
                    .weight(1f)
                    .height(chartHeight)
            ) {
                val w = size.width
                val h = size.height
                val topPad = 6f
                val bottomPad = 6f
                val plotH = (h - topPad - bottomPad).coerceAtLeast(10f)
                val baselineY = topPad + plotH
                val sidePad = 8f
                val plotW = (w - sidePad * 2f).coerceAtLeast(10f)
                val dash = PathEffect.dashPathEffect(floatArrayOf(6f, 6f))

                listOf(0f, 0.25f, 0.5f, 0.75f, 1f).forEach { f ->
                    val y = topPad + plotH * f
                    if (f < 1f) {
                        drawLine(
                            color = gridColor.copy(alpha = 0.65f),
                            start = Offset(0f, y),
                            end = Offset(w, y),
                            strokeWidth = 1f,
                            pathEffect = dash
                        )
                    }
                    drawLine(
                        color = axisColor,
                        start = Offset(-6f, y),
                        end = Offset(0f, y),
                        strokeWidth = 1.6f
                    )
                }

                series.forEachIndexed { sIdx, s ->
                    val vals = s.values
                    if (vals.isEmpty()) return@forEachIndexed
                    val color = palette[sIdx % palette.size]
                    val stepX = if (vals.size > 1) plotW / (vals.size - 1) else 0f
                    val points = vals.mapIndexed { idx, v ->
                        val norm = ((v - rawMin) / span).coerceIn(0f, 1f)
                        val animatedNorm = norm * progress
                        Offset(
                            x = if (vals.size > 1) sidePad + idx * stepX else sidePad + plotW / 2f,
                            y = topPad + plotH * (1f - animatedNorm)
                        )
                    }

                    // X-axis tick notches under every point (when first series)
                    if (sIdx == 0) {
                        points.forEach { pt ->
                            drawLine(
                                color = axisColor,
                                start = Offset(pt.x, baselineY),
                                end = Offset(pt.x, baselineY + 6f),
                                strokeWidth = 1.5f
                            )
                        }
                    }

                    val linePath = Path().apply {
                        moveTo(points.first().x, points.first().y)
                        for (pIdx in 1 until points.size) {
                            val prev = points[pIdx - 1]
                            val curr = points[pIdx]
                            val cx = (prev.x + curr.x) / 2f
                            cubicTo(cx, prev.y, cx, curr.y, curr.x, curr.y)
                        }
                    }

                    if (fillArea && sIdx == 0 && points.size > 1) {
                        val areaPath = Path().apply {
                            addPath(linePath)
                            lineTo(points.last().x, baselineY)
                            lineTo(points.first().x, baselineY)
                            close()
                        }
                        drawPath(
                            path = areaPath,
                            brush = Brush.verticalGradient(
                                colors = listOf(color.copy(alpha = 0.25f), color.copy(alpha = 0.02f)),
                                startY = topPad,
                                endY = baselineY
                            )
                        )
                    }

                    drawPath(
                        path = linePath,
                        color = color,
                        style = Stroke(width = 4.5f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                    )

                    points.forEach { pt ->
                        drawCircle(color = Color.White, radius = 6f, center = pt)
                        drawCircle(color = color, radius = 4f, center = pt)
                    }
                }

                // Crisp solid Y-axis & X-axis lines
                drawLine(
                    color = axisColor,
                    start = Offset(0f, topPad),
                    end = Offset(0f, baselineY),
                    strokeWidth = 2f,
                    cap = StrokeCap.Square
                )
                drawLine(
                    color = axisColor,
                    start = Offset(0f, baselineY),
                    end = Offset(w, baselineY),
                    strokeWidth = 2f,
                    cap = StrokeCap.Square
                )
            }
        }

        // X-axis labels aligned to the plot area
        Row(modifier = Modifier.fillMaxWidth()) {
            Spacer(Modifier.width(yAxisWidth + 6.dp))
            Row(modifier = Modifier.weight(1f)) {
                val step = if (labels.size > 6) 2 else 1
                labels.forEachIndexed { idx, label ->
                    Text(
                        text = if (idx % step == 0 || idx == labels.lastIndex) label else "",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                        color = labelColor,
                        textAlign = when (idx) {
                            0 -> TextAlign.Start
                            labels.lastIndex -> TextAlign.End
                            else -> TextAlign.Center
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        if (!xLabel.isNullOrBlank()) {
            Row(modifier = Modifier.fillMaxWidth()) {
                Spacer(Modifier.width(yAxisWidth + 6.dp))
                Text(
                    text = xLabel,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, fontWeight = FontWeight.Medium),
                    color = labelColor.copy(alpha = 0.85f),
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun DonutPieChartBody(
    labels: List<String>,
    values: List<Float>,
    unit: String,
    isDonut: Boolean,
    palette: List<Color>,
    progress: Float,
    selectedIdx: Int,
    onSelect: (Int) -> Unit
) {
    val cleanVals = values.map { max(it, 0f) }
    val total = max(cleanVals.sum(), 0.001f)
    val selectedLabel = labels.getOrNull(selectedIdx)
    val selectedVal = cleanVals.getOrNull(selectedIdx)

    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        val compact = maxWidth < 300.dp
        val chartContent: @Composable () -> Unit = {
            Box(
                modifier = Modifier.size(136.dp),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.size(126.dp)) {
                    var startAngle = -90f
                    val gap = if (cleanVals.size > 1) 2.5f else 0f
                    cleanVals.forEachIndexed { idx, v ->
                        val sweep = ((v / total) * 360f * progress - gap).coerceAtLeast(0f)
                        val color = palette[idx % palette.size]
                        val finalColor = if (selectedIdx == -1 || selectedIdx == idx) color else color.copy(alpha = 0.3f)
                        if (isDonut) {
                            drawArc(
                                color = finalColor,
                                startAngle = startAngle,
                                sweepAngle = sweep,
                                useCenter = false,
                                style = Stroke(width = 24f, cap = StrokeCap.Butt)
                            )
                        } else {
                            drawArc(
                                color = finalColor,
                                startAngle = startAngle,
                                sweepAngle = sweep,
                                useCenter = true
                            )
                        }
                        startAngle += (v / total) * 360f * progress
                    }
                }
                if (isDonut) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = if (selectedVal != null) formatChartNum(selectedVal, unit) else formatChartNum(total, unit),
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontWeight = FontWeight.Bold,
                                fontFeatureSettings = "tnum"
                            ),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1
                        )
                        Text(
                            text = selectedLabel ?: "Total",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.widthIn(max = 84.dp)
                        )
                    }
                }
            }
        }

        val legendContent: @Composable (Modifier) -> Unit = { mod ->
            Column(modifier = mod, verticalArrangement = Arrangement.spacedBy(7.dp)) {
                labels.forEachIndexed { idx, label ->
                    val v = cleanVals.getOrElse(idx) { 0f }
                    val pct = ((v / total) * 100f).toInt()
                    val color = palette[idx % palette.size]
                    val active = idx == selectedIdx
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (active) color.copy(alpha = 0.12f) else Color.Transparent)
                            .clickable { onSelect(idx) }
                            .padding(horizontal = 6.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(9.dp)
                                .clip(CircleShape)
                                .background(color)
                        )
                        Text(
                            text = label,
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal
                            ),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = "$pct%",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.SemiBold,
                                fontFeatureSettings = "tnum"
                            ),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        if (compact) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                chartContent()
                legendContent(Modifier.fillMaxWidth())
            }
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                chartContent()
                legendContent(Modifier.weight(1f))
            }
        }
    }
}

private fun computeNiceAxisMax(rawMax: Float): Float {
    val safe = max(rawMax, 0.001f).toDouble()
    val exp = kotlin.math.floor(kotlin.math.log10(safe))
    val base = Math.pow(10.0, exp)
    val frac = safe / base
    val niceFrac = when {
        frac <= 1.0 -> 1.0
        frac <= 1.25 -> 1.25
        frac <= 1.5 -> 1.5
        frac <= 2.0 -> 2.0
        frac <= 2.5 -> 2.5
        frac <= 3.0 -> 3.0
        frac <= 4.0 -> 4.0
        frac <= 5.0 -> 5.0
        frac <= 6.0 -> 6.0
        frac <= 8.0 -> 8.0
        else -> 10.0
    }
    return (niceFrac * base).toFloat()
}

private fun formatChartAxisTick(value: Float, unit: String): String {
    val absVal = abs(value)
    val short = when {
        absVal >= 1_000_000f -> {
            val m = value / 1_000_000f
            if (abs(m - m.toInt()) < 0.05f) "${m.toInt()}M" else String.format(java.util.Locale.US, "%.1fM", m)
        }
        absVal >= 10_000f -> {
            val k = value / 1_000f
            if (abs(k - k.toInt()) < 0.05f) "${k.toInt()}k" else String.format(java.util.Locale.US, "%.1fk", k)
        }
        abs(value - value.toInt()) < 0.01f -> value.toInt().toString()
        else -> String.format(java.util.Locale.US, "%.1f", value)
    }
    return when {
        unit.isBlank() -> short
        unit in setOf("₹", "$", "€", "£") -> "$unit$short"
        else -> "$short$unit"
    }
}

private fun formatChartNum(value: Float, unit: String): String {
    val clean = if (abs(value - value.toInt()) < 0.01f) {
        value.toInt().toString()
    } else {
        String.format(java.util.Locale.US, "%.1f", value)
    }
    return when {
        unit.isBlank() -> clean
        unit in setOf("₹", "$", "€", "£") -> "$unit$clean"
        else -> "$clean$unit"
    }
}
