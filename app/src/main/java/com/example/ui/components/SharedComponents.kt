package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Undo
import androidx.compose.material.icons.outlined.Alarm
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Difference
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Hub
import androidx.compose.material.icons.outlined.Terminal
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material.icons.outlined.TouchApp
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.AgentAction
import com.example.core.ApprovalStatus
import com.example.core.ExecutionStatus
import com.example.core.RiskLevel
import com.example.core.StepUiModel
import com.example.ui.theme.AuraThemeTokens
import com.example.ui.theme.MonoFontFamily
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Original Aura emblem crafted with 8-fold rotational symmetry (inspired by
 * interlocking ribbon loops & sacred radial geometry) around a crisp
 * negative-space octagonal starburst core.
 */
@Composable
fun AuraLogoMark(
    size: Dp = 36.dp,
    cornerRadius: Dp = 10.dp,
    animateRotation: Boolean = false,
    modifier: Modifier = Modifier
) {
    val sem = AuraThemeTokens.semantic
    val shape = RoundedCornerShape(cornerRadius)
    val rotationDeg = if (animateRotation) {
        val inf = rememberInfiniteTransition(label = "aura_logo_spin")
        val deg by inf.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 28_000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "aura_logo_deg"
        )
        deg
    } else {
        0f
    }

    val aquaHighlight = Color(0xFF83F2E7)
    val irisPrimary = Color(0xFF6B8BFF)
    val royalSapphire = Color(0xFF2D48CF)
    val deepVelvet = Color(0xFF0A0D18)
    val coreWhite = Color(0xFFF9FAFF)

    Box(
        modifier = modifier
            .size(size)
            .clip(shape)
            .background(
                Brush.radialGradient(
                    colors = listOf(Color(0xFF17203F), deepVelvet)
                )
            )
            .border(0.8.dp, Color.White.copy(alpha = 0.14f), shape)
            .semantics { contentDescription = "Aura logo" },
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val cx = this.size.width / 2f
            val cy = this.size.height / 2f
            val r = this.size.minDimension * 0.41f
            val center = Offset(cx, cy)
            val strokePx = (this.size.minDimension * 0.064f).coerceAtLeast(1.3f)

            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(irisPrimary.copy(alpha = 0.28f), Color.Transparent),
                    center = center,
                    radius = r * 1.15f
                ),
                radius = r * 1.15f,
                center = center
            )

            rotate(degrees = rotationDeg, pivot = center) {
                val petalPath = Path().apply {
                    moveTo(cx, cy - r * 0.30f)
                    cubicTo(
                        cx + r * 0.38f, cy - r * 0.36f,
                        cx + r * 0.42f, cy - r * 0.80f,
                        cx, cy - r * 0.96f
                    )
                    cubicTo(
                        cx - r * 0.42f, cy - r * 0.80f,
                        cx - r * 0.38f, cy - r * 0.36f,
                        cx, cy - r * 0.30f
                    )
                    close()
                }

                for (i in 0 until 8) {
                    if (i % 2 == 1) {
                        rotate(degrees = i * 45f, pivot = center) {
                            drawPath(
                                path = petalPath,
                                brush = Brush.linearGradient(
                                    colors = listOf(royalSapphire, irisPrimary.copy(alpha = 0.90f)),
                                    start = Offset(cx - r * 0.28f, cy - r * 0.95f),
                                    end = Offset(cx + r * 0.28f, cy - r * 0.28f)
                                ),
                                style = Stroke(
                                    width = strokePx,
                                    cap = StrokeCap.Round,
                                    join = StrokeJoin.Round
                                )
                            )
                        }
                    }
                }

                for (i in 0 until 8) {
                    if (i % 2 == 0) {
                        rotate(degrees = i * 45f, pivot = center) {
                            drawPath(
                                path = petalPath,
                                brush = Brush.linearGradient(
                                    colors = listOf(aquaHighlight, irisPrimary, royalSapphire),
                                    start = Offset(cx, cy - r * 0.98f),
                                    end = Offset(cx + r * 0.2f, cy - r * 0.28f)
                                ),
                                style = Stroke(
                                    width = strokePx * 1.04f,
                                    cap = StrokeCap.Round,
                                    join = StrokeJoin.Round
                                )
                            )
                        }
                    }
                }

                val starPath = Path()
                val outerCore = r * 0.29f
                val innerCore = r * 0.12f
                for (i in 0 until 16) {
                    val angle = (i * 22.5 - 90.0) * (PI / 180.0)
                    val rad = if (i % 2 == 0) outerCore else innerCore
                    val px = cx + (rad * cos(angle)).toFloat()
                    val py = cy + (rad * sin(angle)).toFloat()
                    if (i == 0) starPath.moveTo(px, py) else starPath.lineTo(px, py)
                }
                starPath.close()
                drawPath(path = starPath, color = coreWhite)
            }
        }
    }
}

/**
 * Refined borderless tonal icon badge with soft editorial wash and optical balance.
 */
@Composable
fun AuraIconBadge(
    icon: ImageVector,
    tint: Color,
    modifier: Modifier = Modifier,
    size: Dp = 36.dp,
    iconSize: Dp = 19.dp,
    cornerRadius: Dp = 12.dp,
    selected: Boolean = false,
    contentDescription: String? = null
) {
    val shape = RoundedCornerShape(cornerRadius)
    Box(
        modifier = modifier
            .size(size)
            .clip(shape)
            .background(
                Brush.linearGradient(
                    colors = if (selected) {
                        listOf(tint.copy(alpha = 0.22f), tint.copy(alpha = 0.11f))
                    } else {
                        listOf(tint.copy(alpha = 0.11f), tint.copy(alpha = 0.05f))
                    }
                )
            )
            .then(
                if (selected) Modifier.border(0.8.dp, tint.copy(alpha = 0.28f), shape) else Modifier
            ),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = tint,
            modifier = Modifier.size(iconSize)
        )
    }
}

@Composable
fun FormattedLlmText(
    text: String,
    color: Color = MaterialTheme.colorScheme.onBackground,
    modifier: Modifier = Modifier
) {
    val sem = AuraThemeTokens.semantic
    val codeBg = sem.codeSurface
    val accent = MaterialTheme.colorScheme.secondary
    val blocks = remember(text) { parseRichBlocks(text) }

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(7.dp)
    ) {
        blocks.forEach { block ->
            when (block) {
                is RichBlock.Table -> RichMarkdownTableCard(
                    headers = block.headers,
                    rows = block.rows,
                    codeBg = codeBg,
                    accent = accent
                )
                is RichBlock.Tiles -> RichTilesGrid(
                    title = block.title,
                    items = block.items
                )
                is RichBlock.Chart -> RichChartCard(spec = block.spec)
                is RichBlock.Timeline -> RichTimelineCard(
                    title = block.title,
                    subtitle = block.subtitle,
                    entries = block.items,
                    codeBg = codeBg,
                    accent = accent
                )
                is RichBlock.Flow -> RichFlowDiagramCard(
                    title = block.title,
                    nodes = block.nodes
                )
                is RichBlock.Progress -> RichProgressCard(
                    title = block.title,
                    items = block.items
                )
                is RichBlock.Compare -> RichCompareCard(
                    title = block.title,
                    left = block.left,
                    right = block.right,
                    verdict = block.verdict
                )
                is RichBlock.Quiz -> RichQuizCard(
                    title = block.title,
                    questions = block.questions
                )
                is RichBlock.Flashcards -> RichFlashcardsCard(
                    title = block.title,
                    cards = block.cards
                )
                is RichBlock.Checklist -> RichChecklistCard(
                    title = block.title,
                    items = block.items
                )
                is RichBlock.Kanban -> RichKanbanCard(
                    title = block.title,
                    tasks = block.tasks
                )
                is RichBlock.Calc -> RichCalcCard(spec = block.spec)
                is RichBlock.Scorecard -> RichScorecardCard(
                    title = block.title,
                    overall = block.overall,
                    grade = block.grade,
                    summary = block.summary,
                    items = block.items
                )
                is RichBlock.CodeBlock -> RichCodeBlockCard(
                    language = block.language,
                    code = block.code
                )
                is RichBlock.BlockQuote -> RichCalloutCard(
                    tone = block.tone,
                    title = block.title,
                    body = block.body,
                    codeBg = codeBg,
                    accent = accent
                )
                is RichBlock.PendingVisual -> RichPendingVisualCard(label = block.kind)
                RichBlock.Divider -> HorizontalDivider(
                    color = sem.hairline,
                    modifier = Modifier.padding(vertical = 4.dp)
                )
                RichBlock.Blank -> Spacer(Modifier.height(2.dp))
                is RichBlock.Heading -> {
                    val headingStyle = when (block.level) {
                        1 -> MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                        2 -> MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold)
                        else -> MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
                    }
                    RichInlineText(
                        text = block.text,
                        color = color,
                        codeBg = codeBg,
                        accent = accent,
                        style = headingStyle,
                        modifier = Modifier.padding(top = if (block.level <= 2) 6.dp else 3.dp)
                    )
                }
                is RichBlock.BulletItem -> {
                    val indent = (block.indentLevel * 16).dp
                    Row(
                        modifier = Modifier.padding(start = indent),
                        horizontalArrangement = Arrangement.spacedBy(9.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        when (block.checked) {
                            true -> Box(
                                modifier = Modifier
                                    .padding(top = 4.dp)
                                    .size(16.dp)
                                    .clip(RoundedCornerShape(5.dp))
                                    .background(sem.sageInk),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "✓",
                                    color = Color.White,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            false -> Box(
                                modifier = Modifier
                                    .padding(top = 4.dp)
                                    .size(16.dp)
                                    .clip(RoundedCornerShape(5.dp))
                                    .border(1.4.dp, MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f), RoundedCornerShape(5.dp))
                            )
                            null -> if (block.indentLevel == 0) {
                                Box(
                                    modifier = Modifier
                                        .padding(top = 9.dp)
                                        .size(6.dp)
                                        .clip(RoundedCornerShape(50))
                                        .background(accent)
                                )
                            } else {
                                Box(
                                    modifier = Modifier
                                        .padding(top = 9.dp)
                                        .size(5.5.dp)
                                        .clip(RoundedCornerShape(50))
                                        .border(1.4.dp, accent.copy(alpha = 0.78f), RoundedCornerShape(50))
                                )
                            }
                        }
                        RichInlineText(
                            text = block.text,
                            color = if (block.checked == true) color.copy(alpha = 0.68f) else color,
                            codeBg = codeBg,
                            accent = accent,
                            style = MaterialTheme.typography.bodyLarge,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                is RichBlock.NumberedItem -> {
                    val indent = (block.indentLevel * 16).dp
                    Row(
                        modifier = Modifier.padding(start = indent),
                        horizontalArrangement = Arrangement.spacedBy(9.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Surface(
                            shape = RoundedCornerShape(7.dp),
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                            modifier = Modifier.padding(top = 2.dp)
                        ) {
                            Text(
                                text = block.number,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.SemiBold,
                                    fontFeatureSettings = "tnum"
                                ),
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                        RichInlineText(
                            text = block.text,
                            color = color,
                            codeBg = codeBg,
                            accent = accent,
                            style = MaterialTheme.typography.bodyLarge,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                is RichBlock.Paragraph -> {
                    RichInlineText(
                        text = block.text,
                        color = color,
                        codeBg = codeBg,
                        accent = accent,
                        style = MaterialTheme.typography.bodyLarge
                    )
                }
            }
        }
    }
}

@Composable
fun RiskBadge(
    risk: RiskLevel,
    blocked: Boolean,
    modifier: Modifier = Modifier
) {
    val sem = AuraThemeTokens.semantic
    val (bg, border, ink, label) = when {
        blocked -> Quad(sem.terracottaWash, sem.terracottaBorder, sem.terracottaInk, "BLOCKED")
        risk == RiskLevel.LOW -> Quad(sem.sageWash, sem.sageBorder, sem.sageInk, "LOW")
        risk == RiskLevel.MEDIUM -> Quad(sem.ochreWash, sem.ochreBorder, sem.ochreInk, "MEDIUM")
        else -> Quad(sem.terracottaWash, sem.terracottaBorder, sem.terracottaInk, "HIGH")
    }

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(6.dp))
            .background(bg)
            .border(1.dp, border, RoundedCornerShape(6.dp))
            .padding(horizontal = 8.dp, vertical = 3.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
            color = ink
        )
    }
}

private data class Quad<A, B, C, D>(val a: A, val b: B, val c: C, val d: D)

@Composable
fun ActionStepCard(
    step: StepUiModel,
    onApprove: (() -> Unit)? = null,
    onSkip: (() -> Unit)? = null,
    onViewDiff: ((String, String) -> Unit)? = null,
    onUndo: (() -> Unit)? = null,
    onOpenExportFile: ((String) -> Unit)? = null,
    onShareExportFile: ((String) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    var showJson by remember { mutableStateOf(false) }
    val sem = AuraThemeTokens.semantic
    val icon = when (step.action) {
        is AgentAction.FileOp -> Icons.Outlined.Folder
        is AgentAction.OpenApp -> Icons.Outlined.OpenInNew
        is AgentAction.OpenUrl -> Icons.Outlined.Link
        is AgentAction.OpenSetting -> Icons.Outlined.Settings
        is AgentAction.CopyText -> Icons.Outlined.ContentCopy
        is AgentAction.ShareText -> Icons.Outlined.Share
        is AgentAction.SetTimer -> Icons.Outlined.Timer
        is AgentAction.CreateAlarm -> Icons.Outlined.Alarm
        is AgentAction.InspectScreen -> Icons.Outlined.Visibility
        is AgentAction.ControlUi -> Icons.Outlined.TouchApp
        is AgentAction.RunCommand -> Icons.Outlined.Terminal
        is AgentAction.ConnectorOp -> Icons.Outlined.Hub
        is AgentAction.SarvamTool -> Icons.Outlined.Code
        is AgentAction.CreateDocument -> Icons.Outlined.Description
    }

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            width = 1.dp,
            color = if (step.verdict.blocked) sem.terracottaBorder else sem.hairline
        ),
        tonalElevation = 0.dp
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                AuraIconBadge(
                    icon = icon,
                    tint = if (step.verdict.blocked) sem.terracottaInk else MaterialTheme.colorScheme.primary,
                    size = 36.dp,
                    iconSize = 18.dp,
                    cornerRadius = 10.dp,
                    contentDescription = step.action.typeName
                )

                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "0${step.stepIndex}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        RiskBadge(risk = step.verdict.riskLevel, blocked = step.verdict.blocked)
                        Spacer(Modifier.weight(1f))
                        ExecutionStatusChip(status = step.executionStatus)
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = step.action.summary(),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(Modifier.height(3.dp))
                    Text(
                        text = step.verdict.reason,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (step.verdict.blocked) sem.terracottaInk else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (!step.output.isNullOrBlank()) {
                Spacer(Modifier.height(10.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(sem.codeSurface)
                        .border(1.dp, sem.hairline, RoundedCornerShape(8.dp))
                        .padding(10.dp)
                ) {
                    Text(
                        text = step.output,
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontFamily = MonoFontFamily,
                            fontSize = 11.5.sp,
                            lineHeight = 16.sp
                        ),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            if (step.action is AgentAction.CreateDocument && step.executionStatus == ExecutionStatus.DONE && (onOpenExportFile != null || onShareExportFile != null)) {
                val createdRelPath = remember(step.output, step.action) {
                    Regex("""(exports/[^\s(),]+)""").find(step.output.orEmpty())?.groupValues?.getOrNull(1)
                        ?: run {
                            val ext = step.action.format.lowercase().trim().removePrefix(".").let {
                                when (it) {
                                    "ppt", "powerpoint", "slides" -> "pptx"
                                    "doc", "word" -> "docx"
                                    "excel", "sheet", "spreadsheet" -> "csv"
                                    "pdf", "pptx", "docx", "csv", "md", "txt" -> it
                                    else -> "pdf"
                                }
                            }
                            "exports/${step.action.fileName.substringAfterLast('/').substringBeforeLast('.')}.$ext"
                        }
                }
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (onOpenExportFile != null) {
                        Button(
                            onClick = { onOpenExportFile(createdRelPath) },
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("open_export_step_${step.stepIndex}"),
                            shape = MaterialTheme.shapes.small
                        ) {
                            Icon(Icons.Outlined.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Open File")
                        }
                    }
                    if (onShareExportFile != null) {
                        OutlinedButton(
                            onClick = { onShareExportFile(createdRelPath) },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("share_export_step_${step.stepIndex}"),
                            border = BorderStroke(1.dp, sem.strongBorder),
                            shape = MaterialTheme.shapes.small
                        ) {
                            Icon(Icons.Outlined.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Share")
                        }
                    }
                }
            }

            if (!step.verdict.blocked &&
                step.verdict.status == ApprovalStatus.PENDING_USER &&
                step.executionStatus == ExecutionStatus.PENDING &&
                onApprove != null &&
                onSkip != null
            ) {
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = onApprove,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("approve_step_${step.stepIndex}"),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary
                        ),
                        shape = MaterialTheme.shapes.small
                    ) {
                        Text("Approve", style = MaterialTheme.typography.labelLarge)
                    }
                    OutlinedButton(
                        onClick = onSkip,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("skip_step_${step.stepIndex}"),
                        border = BorderStroke(1.dp, sem.strongBorder),
                        shape = MaterialTheme.shapes.small
                    ) {
                        Text("Skip", style = MaterialTheme.typography.labelLarge)
                    }
                }
            }

            Spacer(Modifier.height(6.dp))
            HorizontalDivider(color = sem.hairline, thickness = 1.dp)

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                TextButton(
                    onClick = { showJson = !showJson },
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("toggle_json_${step.stepIndex}")
                ) {
                    Icon(Icons.Outlined.Code, contentDescription = "Toggle JSON", modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = if (showJson) "Hide JSON" else "JSON",
                        style = MaterialTheme.typography.labelMedium
                    )
                    Icon(
                        imageVector = if (showJson) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (!step.diffText.isNullOrBlank() && onViewDiff != null) {
                        TextButton(
                            onClick = { onViewDiff(step.action.summary(), step.diffText) },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("view_diff_${step.stepIndex}")
                        ) {
                            Icon(Icons.Outlined.Difference, contentDescription = "View diff", modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Diff", style = MaterialTheme.typography.labelMedium)
                        }
                    }

                    if (step.isReversible && !step.isUndone && onUndo != null) {
                        TextButton(
                            onClick = onUndo,
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("undo_step_${step.stepIndex}")
                        ) {
                            Icon(Icons.AutoMirrored.Outlined.Undo, contentDescription = "Undo step", modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Undo", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }

            AnimatedVisibility(
                visible = showJson,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut()
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 6.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(sem.codeSurface)
                        .border(1.dp, sem.hairline, RoundedCornerShape(8.dp))
                        .horizontalScroll(rememberScrollState())
                        .padding(10.dp)
                ) {
                    Text(
                        text = step.actionJson,
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontFamily = MonoFontFamily,
                            fontSize = 11.sp,
                            lineHeight = 16.sp
                        ),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }
    }
}

@Composable
fun ExecutionStatusChip(status: ExecutionStatus) {
    val sem = AuraThemeTokens.semantic
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        when (status) {
            ExecutionStatus.RUNNING -> CircularProgressIndicator(
                modifier = Modifier.size(12.dp),
                strokeWidth = 1.8.dp
            )
            ExecutionStatus.DONE -> Icon(
                Icons.Outlined.CheckCircle,
                contentDescription = "Done",
                tint = sem.sageInk,
                modifier = Modifier.size(14.dp)
            )
            ExecutionStatus.BLOCKED -> Icon(
                Icons.Outlined.Block,
                contentDescription = "Blocked",
                tint = sem.terracottaInk,
                modifier = Modifier.size(14.dp)
            )
            ExecutionStatus.ERROR -> Icon(
                Icons.Outlined.ErrorOutline,
                contentDescription = "Error",
                tint = sem.terracottaInk,
                modifier = Modifier.size(14.dp)
            )
            ExecutionStatus.UNDONE -> Icon(
                Icons.AutoMirrored.Outlined.Undo,
                contentDescription = "Undone",
                tint = sem.ochreInk,
                modifier = Modifier.size(14.dp)
            )
            else -> Icon(
                Icons.Outlined.Schedule,
                contentDescription = status.label,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(13.dp)
            )
        }
        Text(
            text = status.label,
            style = MaterialTheme.typography.labelSmall,
            color = when (status) {
                ExecutionStatus.DONE -> sem.sageInk
                ExecutionStatus.BLOCKED, ExecutionStatus.ERROR -> sem.terracottaInk
                ExecutionStatus.UNDONE -> sem.ochreInk
                else -> MaterialTheme.colorScheme.onSurfaceVariant
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DiffViewerModal(
    title: String,
    diffText: String,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val sem = AuraThemeTokens.semantic

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Before & After Diff",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = title,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Outlined.Close, contentDescription = "Close diff")
                }
            }
            Spacer(Modifier.height(14.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 420.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(sem.codeSurface)
                    .border(1.dp, sem.hairline, RoundedCornerShape(10.dp))
                    .verticalScroll(rememberScrollState())
                    .horizontalScroll(rememberScrollState())
                    .padding(vertical = 8.dp)
            ) {
                Column {
                    diffText.lines().forEach { line ->
                        val bg = when {
                            line.startsWith("+") && !line.startsWith("+++") -> sem.diffAddedBg
                            line.startsWith("-") && !line.startsWith("---") -> sem.diffRemovedBg
                            else -> Color.Transparent
                        }
                        val ink = when {
                            line.startsWith("+") && !line.startsWith("+++") -> sem.sageInk
                            line.startsWith("-") && !line.startsWith("---") -> sem.terracottaInk
                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                        }
                        Text(
                            text = line.ifEmpty { " " },
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontFamily = MonoFontFamily,
                                fontSize = 11.5.sp,
                                lineHeight = 18.sp
                            ),
                            color = ink,
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(bg)
                                .padding(horizontal = 12.dp, vertical = 1.dp)
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AboutAuraModal(
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val sem = AuraThemeTokens.semantic

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 22.dp)
                .padding(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                AuraLogoMark(size = 54.dp, cornerRadius = 14.dp)
                Column(modifier = Modifier.weight(1f)) {
                    Text("Aura Chat", style = MaterialTheme.typography.headlineLarge)
                    Text(
                        "Android AI Assistant • Powered by Firebase",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Outlined.Close, contentDescription = "Close about")
                }
            }

            Text(
                "Designed for Android with live Screen Vision, multilingual chat, DuckDuckGo web citations, collapsible reasoning traces, topic-named saved chats, voice input/TTS, and reversible device actions — powered exclusively by Firebase AI Logic.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface
            )

            Surface(
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surfaceVariant,
                border = BorderStroke(1.dp, sem.hairline)
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("4-Stage Guarded Execution", style = MaterialTheme.typography.titleSmall)
                    Text(
                        "1. Chat, Search & Plan — Replies naturally + outputs strict JSON actions.\n" +
                            "2. Zero-Trust Guards — Blocks protected paths and pauses risky steps.\n" +
                            "3. Isolated Executor — Runs approved Android file, app, and shortcut actions.\n" +
                            "4. Diff & Undo — Captures local snapshots for instant one-tap rollback.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Surface(
                shape = MaterialTheme.shapes.medium,
                color = sem.sageWash,
                border = BorderStroke(1.dp, sem.sageBorder)
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        "Powered by Firebase AI Logic",
                        style = MaterialTheme.typography.titleSmall,
                        color = sem.sageInk
                    )
                    Text(
                        "• Model: Gemini 3.5 Flash-Lite (Minimal for Fast, Low for Reason/Vision/UI Control)\n" +
                            "• Security: Authenticated via Firebase App Check — zero client-side API keys\n" +
                            "• Offline Shortcuts: Optional instant Android rules with zero network",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            Surface(
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surfaceVariant,
                border = BorderStroke(1.dp, sem.hairline)
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        "Core Capabilities",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        "• Frontier Lab: 4-Mind Debate, Time Machine, Lie Radar, Chaos Lab, Bias Mirror, Butterfly, Game Theory, Red-Team, Vault & 17 Power Tools\n" +
                            "• Vision & Control: Screen OCR, Pixel-grid Image Classifier & hands-free App UI Control\n" +
                            "• Connectors & Docs: Gmail, Google Workspace, Zoho, GitHub, Hugging Face, 10-slide PPTX & PDF export\n" +
                            "• Terminal & Indic AI: Sandboxed shell/network forensics & 10 Sarvam-105B-inspired Indic tools",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            val uriHandler = LocalUriHandler.current
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = sem.ochreWash,
                border = BorderStroke(1.dp, sem.ochreBorder)
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        "Creator · Jhalak Jhajhria (13 yrs, 2026)",
                        style = MaterialTheme.typography.titleSmall,
                        color = sem.ochreInk
                    )
                    Text(
                        "Built by Jhalak Jhajhria (handle: jhalakdev67dev), a 13-year-old developer and AI builder from India. This app runs on Google Gemini 3.5 Flash-Lite (via Firebase AI Logic) with Sarvam-105B-inspired helper tools — not Sarvam-2B locally. His separate open-source LoRA repos (aura-v1-lora & Aura-v1-lora-beta) are hosted on Hugging Face.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    OutlinedButton(
                        onClick = {
                            runCatching {
                                uriHandler.openUri("https://www.linkedin.com/in/jhalak-jhajhria-26857b2a3")
                            }
                        },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("about_creator_linkedin_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.OpenInNew,
                            contentDescription = "Open Jhalak Jhajhria LinkedIn profile",
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text("LinkedIn · Jhalak Jhajhria")
                    }
                    OutlinedButton(
                        onClick = {
                            runCatching {
                                uriHandler.openUri("https://huggingface.co/jhalakdev67dev")
                            }
                        },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("about_creator_huggingface_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.OpenInNew,
                            contentDescription = "Open Jhalak Jhajhria Hugging Face profile",
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text("Hugging Face · jhalakdev67dev")
                    }
                }
            }
        }
    }
}
