package com.example.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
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
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Full-screen 2-second Goku-style stickman aura power-up splash loader.
 * Tapping anywhere skips immediately.
 */
@Composable
fun AuraPowerUpSplashOverlay(
    onFinished: () -> Unit,
    modifier: Modifier = Modifier
) {
    val powerProgress = remember { Animatable(0f) }
    val exitAlpha = remember { Animatable(1f) }
    val exitScale = remember { Animatable(1f) }

    val infinite = rememberInfiniteTransition(label = "aura_splash_fx")
    val flicker by infinite.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 480, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "aura_flicker"
    )

    LaunchedEffect(Unit) {
        // Charge from 0 -> 1 in ~1.65s, then crisp zoom-fade exit in 0.35s (~2.0s total).
        powerProgress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 1650, easing = FastOutSlowInEasing)
        )
        val fadeJob = launch {
            exitAlpha.animateTo(0f, animationSpec = tween(durationMillis = 350, easing = LinearEasing))
        }
        val scaleJob = launch {
            exitScale.animateTo(1.10f, animationSpec = tween(durationMillis = 350, easing = FastOutSlowInEasing))
        }
        fadeJob.join()
        scaleJob.join()
        onFinished()
    }

    val p = powerProgress.value
    val isSuperAura = p >= 0.62f
    val statusLabel = when {
        p >= 0.90f -> "MAX AURA"
        p >= 0.62f -> "SUPER AURA UNLEASHED"
        p >= 0.30f -> "CHARGING ENERGY…"
        else -> "AWAKENING AURA…"
    }
    val accent = if (isSuperAura) Color(0xFFFFD166) else Color(0xFF4AD8FF)
    val powerPercent = (p * 100f).toInt().coerceIn(0, 100)

    Box(
        modifier = modifier
            .fillMaxSize()
            .graphicsLayer {
                alpha = exitAlpha.value
                scaleX = exitScale.value
                scaleY = exitScale.value
            }
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        Color(0xFF040914),
                        Color(0xFF07142A),
                        Color(0xFF050B18)
                    )
                )
            )
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onFinished
            ),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawSpeedLines(progress = p, flicker = flicker, isSuper = isSuperAura)
            drawGokuStickmanWithAura(
                center = Offset(size.width * 0.5f, size.height * 0.49f),
                figureHeight = (size.minDimension * 0.42f).coerceIn(180f, 340f),
                progress = p,
                flicker = flicker,
                fullScreen = true
            )
        }

        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(horizontal = 36.dp, vertical = 68.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "AURA",
                    style = MaterialTheme.typography.displaySmall.copy(
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 6.sp
                    ),
                    color = Color.White
                )
                Surface(
                    shape = RoundedCornerShape(50),
                    color = accent.copy(alpha = 0.20f),
                    border = BorderStroke(1.dp, accent.copy(alpha = 0.7f))
                ) {
                    Text(
                        text = "$powerPercent%",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = accent,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            Text(
                text = statusLabel,
                style = MaterialTheme.typography.labelMedium.copy(
                    letterSpacing = 2.4.sp,
                    fontWeight = FontWeight.SemiBold
                ),
                color = accent.copy(alpha = 0.92f)
            )

            // Glowing power bar
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(7.dp)
                    .clip(RoundedCornerShape(50))
                    .background(Color.White.copy(alpha = 0.14f))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(p.coerceIn(0.03f, 1f))
                        .height(7.dp)
                        .clip(RoundedCornerShape(50))
                        .background(
                            Brush.horizontalGradient(
                                colors = if (isSuperAura) {
                                    listOf(Color(0xFF0099E5), Color(0xFF4AD8FF), Color(0xFFFFD166))
                                } else {
                                    listOf(Color(0xFF0B63CE), Color(0xFF4AD8FF))
                                }
                            )
                        )
                )
            }

            Spacer(Modifier.height(2.dp))
            Text(
                text = "Tap to skip",
                style = MaterialTheme.typography.labelSmall,
                color = Color.White.copy(alpha = 0.42f)
            )
        }
    }
}

/**
 * Compact looping Goku-style stickman aura loader used inside Chat while Aura is thinking.
 */
@Composable
fun StickmanAuraMiniLoader(
    modifier: Modifier = Modifier,
    size: Dp = 46.dp,
    superMode: Boolean = false
) {
    val infinite = rememberInfiniteTransition(label = "mini_aura_stickman")
    val flicker by infinite.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 420, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "mini_flicker"
    )
    val chargeWave by infinite.animateFloat(
        initialValue = 0.48f,
        targetValue = if (superMode) 1f else 0.88f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "mini_charge"
    )

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(14.dp))
            .background(
                Brush.verticalGradient(
                    colors = listOf(Color(0xFF071327), Color(0xFF0C2040))
                )
            )
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawGokuStickmanWithAura(
                center = Offset(this.size.width * 0.5f, this.size.height * 0.56f),
                figureHeight = this.size.minDimension * 0.72f,
                progress = chargeWave,
                flicker = flicker,
                fullScreen = false
            )
        }
    }
}

private fun DrawScope.drawSpeedLines(
    progress: Float,
    flicker: Float,
    isSuper: Boolean
) {
    if (progress < 0.2f) return
    val intensity = ((progress - 0.2f) / 0.8f).coerceIn(0f, 1f)
    val count = 18
    val lineColor = if (isSuper) Color(0xFFFFD166) else Color(0xFF4AD8FF)
    for (i in 0 until count) {
        val frac = (i + 0.5f) / count
        val x = frac * size.width
        val phase = flicker * 2.2f + i * 1.7f
        val yStart = ((sin(phase) * 0.5f + 0.5f) * size.height)
        val len = size.height * (0.14f + 0.18f * ((i % 3) / 2f)) * intensity
        drawLine(
            color = lineColor.copy(alpha = 0.08f + 0.12f * intensity),
            start = Offset(x, yStart),
            end = Offset(x, yStart - len),
            strokeWidth = (1.1f + (i % 2) * 0.8f).dp.toPx(),
            cap = StrokeCap.Round
        )
    }
}

private fun DrawScope.drawGokuStickmanWithAura(
    center: Offset,
    figureHeight: Float,
    progress: Float,
    flicker: Float,
    fullScreen: Boolean
) {
    val isSuper = progress >= 0.62f
    val shakeAmp = if (fullScreen && progress > 0.45f) (progress - 0.45f) * 5.dp.toPx() else 0f
    val cx = center.x + sin(flicker * 7f) * shakeAmp
    val cy = center.y + cos(flicker * 9f) * shakeAmp * 0.6f
    val footY = cy + figureHeight * 0.46f

    // Aura palette shifts from sky-blue energy into blazing golden-white Super Aura
    val outerAuraColor = if (isSuper) Color(0xFFFFB703) else Color(0xFF0B7CFF)
    val midAuraColor = if (isSuper) Color(0xFFFFE066) else Color(0xFF3FD8FF)
    val innerAuraColor = Color(0xFFFFFFFF)

    // 1. Expanding radial glow behind stickman
    val glowRadius = figureHeight * (0.55f + progress * 0.72f + sin(flicker * 2f) * 0.05f)
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                midAuraColor.copy(alpha = 0.42f * progress),
                outerAuraColor.copy(alpha = 0.18f * progress),
                Color.Transparent
            ),
            center = Offset(cx, cy - figureHeight * 0.05f),
            radius = glowRadius
        ),
        radius = glowRadius,
        center = Offset(cx, cy - figureHeight * 0.05f)
    )

    // 2. Ground shockwave rings & cracks
    val ringWidth = figureHeight * (0.65f + progress * 0.60f)
    val ringHeight = figureHeight * (0.14f + progress * 0.06f)
    drawOval(
        color = midAuraColor.copy(alpha = 0.35f + 0.35f * progress),
        topLeft = Offset(cx - ringWidth / 2f, footY - ringHeight / 2f),
        size = Size(ringWidth, ringHeight),
        style = Stroke(width = (1.5f + progress * 2.5f).dp.toPx())
    )
    if (fullScreen && progress > 0.25f) {
        val pulseFrac = ((flicker / (2f * PI.toFloat())) + progress) % 1f
        val expW = ringWidth * (0.9f + pulseFrac * 1.1f)
        val expH = ringHeight * (0.9f + pulseFrac * 1.1f)
        drawOval(
            color = outerAuraColor.copy(alpha = (1f - pulseFrac) * 0.5f),
            topLeft = Offset(cx - expW / 2f, footY - expH / 2f),
            size = Size(expW, expH),
            style = Stroke(width = 2.dp.toPx())
        )

        // Subtle ground energy cracks
        val crackAlpha = ((progress - 0.25f) / 0.75f).coerceIn(0f, 1f) * 0.55f
        for (side in listOf(-1f, 1f)) {
            val crackPath = Path().apply {
                moveTo(cx + side * figureHeight * 0.12f, footY)
                lineTo(cx + side * figureHeight * 0.32f, footY + figureHeight * 0.04f)
                lineTo(cx + side * figureHeight * 0.54f, footY + figureHeight * 0.01f)
                lineTo(cx + side * figureHeight * 0.78f, footY + figureHeight * 0.07f)
            }
            drawPath(
                path = crackPath,
                color = midAuraColor.copy(alpha = crackAlpha),
                style = Stroke(width = 1.6.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
            )
        }
    }

    // 3. Multi-layered blazing Goku aura flame plumes rising around the body
    drawAuraFlamePlume(
        cx = cx,
        footY = footY,
        width = figureHeight * (0.58f + progress * 0.42f),
        height = figureHeight * (0.95f + progress * 0.52f),
        flicker = flicker,
        color = outerAuraColor.copy(alpha = 0.50f + progress * 0.28f),
        spikes = 11
    )
    drawAuraFlamePlume(
        cx = cx,
        footY = footY,
        width = figureHeight * (0.42f + progress * 0.28f),
        height = figureHeight * (0.82f + progress * 0.42f),
        flicker = flicker + 1.4f,
        color = midAuraColor.copy(alpha = 0.65f + progress * 0.24f),
        spikes = 9
    )
    drawAuraFlamePlume(
        cx = cx,
        footY = footY,
        width = figureHeight * (0.28f + progress * 0.14f),
        height = figureHeight * (0.68f + progress * 0.28f),
        flicker = flicker + 2.8f,
        color = innerAuraColor.copy(alpha = 0.45f + progress * 0.30f),
        spikes = 7
    )

    // 4. Crackling anime lightning arcs at high aura
    if (progress > 0.55f) {
        val boltAlpha = ((progress - 0.55f) / 0.45f).coerceIn(0f, 1f)
        val boltColor = if (isSuper) Color(0xFFFFFFFF) else Color(0xFF9BE7FF)
        for (b in 0 until if (fullScreen) 4 else 2) {
            val angle = flicker * 2.5f + b * 1.9f
            val bx = cx + cos(angle) * figureHeight * 0.34f
            val by = cy - figureHeight * 0.1f + sin(angle * 1.4f) * figureHeight * 0.28f
            val bolt = Path().apply {
                moveTo(bx, by - figureHeight * 0.14f)
                lineTo(bx + sin(angle * 3f) * figureHeight * 0.08f, by - figureHeight * 0.04f)
                lineTo(bx - cos(angle * 2f) * figureHeight * 0.07f, by + figureHeight * 0.05f)
                lineTo(bx + sin(angle) * figureHeight * 0.05f, by + figureHeight * 0.16f)
            }
            drawPath(
                path = bolt,
                color = boltColor.copy(alpha = 0.78f * boltAlpha),
                style = Stroke(width = if (fullScreen) 2.2.dp.toPx() else 1.2.dp.toPx(), cap = StrokeCap.Round)
            )
        }
    }

    // 5. Rising anti-gravity rocks & energy embers
    if (fullScreen && progress > 0.20f) {
        for (i in 0 until 14) {
            val side = if (i % 2 == 0) -1f else 1f
            val dist = figureHeight * (0.28f + (i % 5) * 0.10f)
            val rise = ((flicker * 0.55f + i * 0.45f) % 1.4f) / 1.4f
            val px = cx + side * dist + sin(flicker + i) * 5.dp.toPx()
            val py = footY - rise * figureHeight * 1.15f
            val r = (1.8f + (i % 3) * 1.5f).dp.toPx()
            drawCircle(
                color = if (i % 3 == 0) Color.White.copy(alpha = (1f - rise) * 0.85f)
                else midAuraColor.copy(alpha = (1f - rise) * 0.75f),
                radius = r,
                center = Offset(px, py)
            )
        }
    }

    // 6. Goku-style martial-arts stickman silhouette with bright energy rim
    val bodyStroke = if (fullScreen) (figureHeight * 0.046f).coerceIn(5f, 13f) else (figureHeight * 0.085f).coerceIn(2.5f, 5f)
    val rimColor = if (isSuper) Color(0xFFFFF3B0) else Color(0xFF9BE7FF)
    val figureColor = Color(0xFF0A1424)

    val headRadius = figureHeight * 0.115f
    val headCenter = Offset(cx, cy - figureHeight * 0.25f)
    val neck = Offset(cx, headCenter.y + headRadius * 0.9f)
    val hip = Offset(cx, cy + figureHeight * 0.10f)

    // Power-up wide stance legs
    val leftKnee = Offset(cx - figureHeight * 0.17f, cy + figureHeight * 0.27f)
    val rightKnee = Offset(cx + figureHeight * 0.17f, cy + figureHeight * 0.27f)
    val leftFoot = Offset(cx - figureHeight * 0.24f, footY)
    val rightFoot = Offset(cx + figureHeight * 0.24f, footY)

    // Clenched arms flexed outward/back in classic power-up roar stance
    val shoulderY = neck.y + figureHeight * 0.05f
    val leftShoulder = Offset(cx - figureHeight * 0.06f, shoulderY)
    val rightShoulder = Offset(cx + figureHeight * 0.06f, shoulderY)
    val armFlare = 0.02f + progress * 0.04f
    val leftElbow = Offset(cx - figureHeight * (0.24f + armFlare), shoulderY + figureHeight * 0.11f)
    val rightElbow = Offset(cx + figureHeight * (0.24f + armFlare), shoulderY + figureHeight * 0.11f)
    val leftFist = Offset(cx - figureHeight * (0.16f + armFlare * 0.5f), shoulderY + figureHeight * 0.25f)
    val rightFist = Offset(cx + figureHeight * (0.16f + armFlare * 0.5f), shoulderY + figureHeight * 0.25f)

    fun drawLimb(a: Offset, b: Offset) {
        drawLine(rimColor.copy(alpha = 0.85f), a, b, strokeWidth = bodyStroke + (if (fullScreen) 3.5f else 1.8f), cap = StrokeCap.Round)
        drawLine(figureColor, a, b, strokeWidth = bodyStroke, cap = StrokeCap.Round)
    }

    drawLimb(hip, leftKnee)
    drawLimb(leftKnee, leftFoot)
    drawLimb(hip, rightKnee)
    drawLimb(rightKnee, rightFoot)
    drawLimb(neck, hip)
    drawLimb(leftShoulder, leftElbow)
    drawLimb(leftElbow, leftFist)
    drawLimb(rightShoulder, rightElbow)
    drawLimb(rightElbow, rightFist)

    // Clenched energy fists
    val fistRadius = bodyStroke * 0.85f
    listOf(leftFist, rightFist).forEach { fist ->
        drawCircle(rimColor, radius = fistRadius + (if (fullScreen) 2f else 1f), center = fist)
        drawCircle(figureColor, radius = fistRadius, center = fist)
    }

    // Spiky Goku-style energy hair rising as aura increases!
    val hairHeight = figureHeight * (0.10f + progress * 0.10f)
    val hairColor = if (isSuper) Color(0xFFFFD84D) else Color(0xFF102038)
    val hairOutline = if (isSuper) Color(0xFFFFFFFF) else midAuraColor
    val hairPath = Path().apply {
        val hy = headCenter.y - headRadius * 0.2f
        moveTo(headCenter.x - headRadius * 0.95f, hy)
        lineTo(headCenter.x - headRadius * 1.45f, hy - hairHeight * 0.35f)
        lineTo(headCenter.x - headRadius * 0.80f, hy - hairHeight * 0.55f)
        lineTo(headCenter.x - headRadius * 1.05f, hy - hairHeight * 1.25f)
        lineTo(headCenter.x - headRadius * 0.25f, hy - hairHeight * 0.85f)
        lineTo(headCenter.x, hy - hairHeight * 1.65f - sin(flicker * 3f) * 2.dp.toPx())
        lineTo(headCenter.x + headRadius * 0.30f, hy - hairHeight * 0.85f)
        lineTo(headCenter.x + headRadius * 1.10f, hy - hairHeight * 1.22f)
        lineTo(headCenter.x + headRadius * 0.82f, hy - hairHeight * 0.55f)
        lineTo(headCenter.x + headRadius * 1.45f, hy - hairHeight * 0.32f)
        lineTo(headCenter.x + headRadius * 0.95f, hy)
        close()
    }
    drawPath(hairPath, color = hairColor)
    drawPath(
        hairPath,
        color = hairOutline.copy(alpha = 0.88f),
        style = Stroke(width = if (fullScreen) 2.2.dp.toPx() else 1.dp.toPx(), join = StrokeJoin.Round)
    )

    // Head with glowing aura rim
    drawCircle(rimColor, radius = headRadius + (if (fullScreen) 2.5f else 1.2f), center = headCenter)
    drawCircle(figureColor, radius = headRadius, center = headCenter)

    // Glowing fierce anime eyes
    val eyeColor = if (isSuper) Color(0xFF4AD8FF) else Color(0xFFFFFFFF)
    val eyeR = headRadius * 0.16f
    drawCircle(eyeColor, radius = eyeR, center = Offset(headCenter.x - headRadius * 0.36f, headCenter.y - headRadius * 0.05f))
    drawCircle(eyeColor, radius = eyeR, center = Offset(headCenter.x + headRadius * 0.36f, headCenter.y - headRadius * 0.05f))
}

private fun DrawScope.drawAuraFlamePlume(
    cx: Float,
    footY: Float,
    width: Float,
    height: Float,
    flicker: Float,
    color: Color,
    spikes: Int
) {
    val path = Path()
    val halfW = width / 2f
    path.moveTo(cx - halfW, footY)
    val totalSteps = spikes * 2
    for (i in 0..totalSteps) {
        val frac = i.toFloat() / totalSteps
        val arch = sin(frac * PI).toFloat()
        val isTip = i % 2 == 1
        val wave = sin(flicker * 2.4f + i * 1.6f) * (width * 0.08f)
        val spikeBoost = if (isTip) 1.18f + 0.12f * sin(flicker * 3f + i) else 0.82f
        val px = cx - halfW + frac * width + wave * 0.45f
        val py = footY - (arch * height * spikeBoost)
        if (i == 0) path.lineTo(px, footY) else path.lineTo(px, py)
    }
    path.lineTo(cx + halfW, footY)
    path.close()

    drawPath(
        path = path,
        brush = Brush.verticalGradient(
            colors = listOf(
                color,
                color.copy(alpha = color.alpha * 0.72f),
                Color.Transparent
            ),
            startY = footY - height * 1.15f,
            endY = footY + 4f
        )
    )
}
