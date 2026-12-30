package com.example.ui.components

import android.provider.Settings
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
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.LimitlessTechnique
import com.example.ui.theme.MonoFontFamily
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin

@Immutable
data class LimitlessPalette(
    val primary: Color,
    val secondary: Color,
    val glow: Color,
    val surfaceWash: Color,
    val border: Color
)

@Composable
fun limitlessPaletteFor(technique: LimitlessTechnique): LimitlessPalette {
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.45f
    return remember(technique, isDark) {
        when (technique) {
            LimitlessTechnique.INFINITY -> LimitlessPalette(
                primary = if (isDark) Color(0xFF5CE1FF) else Color(0xFF0284C7),
                secondary = if (isDark) Color(0xFFA5B4FC) else Color(0xFF4F46E5),
                glow = if (isDark) Color(0xFF38BDF8) else Color(0xFF0EA5E9),
                surfaceWash = if (isDark) Color(0xFF0C2233) else Color(0xFFE0F2FE),
                border = if (isDark) Color(0xFF1F4F73) else Color(0xFF7DD3FC)
            )
            LimitlessTechnique.SIX_EYES -> LimitlessPalette(
                primary = if (isDark) Color(0xFF7DD3FC) else Color(0xFF0369A1),
                secondary = if (isDark) Color(0xFFE0F2FE) else Color(0xFF0EA5E9),
                glow = if (isDark) Color(0xFF38BDF8) else Color(0xFF38BDF8),
                surfaceWash = if (isDark) Color(0xFF092534) else Color(0xFFE0F7FA),
                border = if (isDark) Color(0xFF285E78) else Color(0xFF7DD3FC)
            )
            LimitlessTechnique.DOMAIN -> LimitlessPalette(
                primary = if (isDark) Color(0xFFA78BFA) else Color(0xFF4F46E5),
                secondary = if (isDark) Color(0xFF67E8F9) else Color(0xFF0284C7),
                glow = if (isDark) Color(0xFF818CF8) else Color(0xFF6366F1),
                surfaceWash = if (isDark) Color(0xFF161332) else Color(0xFFEEF2FF),
                border = if (isDark) Color(0xFF3E3A7A) else Color(0xFFA5B4FC)
            )
            LimitlessTechnique.BLUE -> LimitlessPalette(
                primary = if (isDark) Color(0xFF38BDF8) else Color(0xFF0284C7),
                secondary = if (isDark) Color(0xFF60A5FA) else Color(0xFF2563EB),
                glow = if (isDark) Color(0xFF0EA5E9) else Color(0xFF38BDF8),
                surfaceWash = if (isDark) Color(0xFF0A2036) else Color(0xFFE0F2FE),
                border = if (isDark) Color(0xFF1D4E7A) else Color(0xFF93C5FD)
            )
            LimitlessTechnique.RED -> LimitlessPalette(
                primary = if (isDark) Color(0xFFFB7185) else Color(0xFFBE123C),
                secondary = if (isDark) Color(0xFFFDA4AF) else Color(0xFFE11D48),
                glow = if (isDark) Color(0xFFE11D48) else Color(0xFFF43F5E),
                surfaceWash = if (isDark) Color(0xFF2E121B) else Color(0xFFFFF1F2),
                border = if (isDark) Color(0xFF6B283A) else Color(0xFFFECDD3)
            )
            LimitlessTechnique.HOLLOW_PURPLE -> LimitlessPalette(
                primary = if (isDark) Color(0xFFC084FC) else Color(0xFF7E22CE),
                secondary = if (isDark) Color(0xFF38BDF8) else Color(0xFFBE123C),
                glow = if (isDark) Color(0xFFA855F7) else Color(0xFF9333EA),
                surfaceWash = if (isDark) Color(0xFF221338) else Color(0xFFF3E8FF),
                border = if (isDark) Color(0xFF563487) else Color(0xFFD8B4FE)
            )
            LimitlessTechnique.RCT -> LimitlessPalette(
                primary = if (isDark) Color(0xFF34D399) else Color(0xFF047857),
                secondary = if (isDark) Color(0xFF67E8F9) else Color(0xFF0284C7),
                glow = if (isDark) Color(0xFF10B981) else Color(0xFF10B981),
                surfaceWash = if (isDark) Color(0xFF0B2720) else Color(0xFFECFDF5),
                border = if (isDark) Color(0xFF1D5B4A) else Color(0xFFA7F3D0)
            )
            LimitlessTechnique.WARP -> LimitlessPalette(
                primary = if (isDark) Color(0xFF67E8F9) else Color(0xFF0E7490),
                secondary = if (isDark) Color(0xFFC4B5FD) else Color(0xFF6D28D9),
                glow = if (isDark) Color(0xFF22D3EE) else Color(0xFF06B6D4),
                surfaceWash = if (isDark) Color(0xFF0D2330) else Color(0xFFECFEFF),
                border = if (isDark) Color(0xFF25596D) else Color(0xFFA5F3FC)
            )
        }
    }
}

@Composable
private fun systemAnimationsEnabled(): Boolean {
    val context = LocalContext.current
    return remember(context) {
        runCatching {
            val scale = Settings.Global.getFloat(
                context.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1f
            )
            scale > 0f
        }.getOrDefault(true)
    }
}

/**
 * Hardware-accelerated procedural Gojo micro-animation badge unique to each of the 8 techniques.
 */
@Composable
fun LimitlessTechniqueBadge(
    technique: LimitlessTechnique,
    modifier: Modifier = Modifier,
    size: Dp = 44.dp,
    animated: Boolean = true
) {
    val palette = limitlessPaletteFor(technique)
    val shouldAnimate = animated && systemAnimationsEnabled()
    val phase = if (shouldAnimate) {
        val transition = rememberInfiniteTransition(label = "limitless_badge_${technique.name}")
        val value by transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(
                    durationMillis = when (technique) {
                        LimitlessTechnique.WARP -> 1600
                        LimitlessTechnique.RED -> 2000
                        LimitlessTechnique.BLUE -> 2200
                        LimitlessTechnique.HOLLOW_PURPLE -> 2800
                        LimitlessTechnique.SIX_EYES -> 4200
                        else -> 3200
                    },
                    easing = LinearEasing
                ),
                repeatMode = RepeatMode.Restart
            ),
            label = "phase"
        )
        value
    } else {
        0.35f
    }

    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(size * 0.3f))
            .background(palette.surfaceWash),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize().padding(size * 0.08f)) {
            val center = Offset(this.size.width / 2f, this.size.height / 2f)
            val r = this.size.minDimension / 2f

            when (technique) {
                LimitlessTechnique.INFINITY -> drawInfinityBadge(center, r, phase, palette)
                LimitlessTechnique.SIX_EYES -> drawSixEyesBadge(center, r, phase, palette)
                LimitlessTechnique.DOMAIN -> drawDomainBadge(center, r, phase, palette)
                LimitlessTechnique.BLUE -> drawBlueBadge(center, r, phase, palette)
                LimitlessTechnique.RED -> drawRedBadge(center, r, phase, palette)
                LimitlessTechnique.HOLLOW_PURPLE -> drawPurpleBadge(center, r, phase, palette)
                LimitlessTechnique.RCT -> drawRctBadge(center, r, phase, palette)
                LimitlessTechnique.WARP -> drawWarpBadge(center, r, phase, palette)
            }
        }
    }
}

private fun DrawScope.drawInfinityBadge(center: Offset, r: Float, phase: Float, p: LimitlessPalette) {
    // Asymptotic barrier rings that slow down exponentially near the core (Achilles' paradox)
    for (i in 0..2) {
        val raw = (phase + i / 3f) % 1f
        val slowed = 1f - (1f - raw).pow(2.6f)
        val radius = r * (0.98f - slowed * 0.56f)
        val alpha = (1f - raw) * 0.72f
        drawCircle(
            color = p.primary.copy(alpha = alpha),
            radius = radius,
            center = center,
            style = Stroke(width = (1.5f * density).coerceAtLeast(1.2f))
        )
    }
    // Crisp lemniscate infinity symbol in center
    val path = Path()
    val a = r * 0.44f
    val b = r * 0.24f
    for (step in 0..32) {
        val t = (step / 32f) * (2f * PI.toFloat())
        val denom = 1f + sin(t) * sin(t)
        val x = center.x + (a * cos(t)) / denom
        val y = center.y + (b * sin(t) * cos(t)) / denom * 1.9f
        if (step == 0) path.moveTo(x, y) else path.lineTo(x, y)
    }
    drawPath(
        path = path,
        color = p.primary,
        style = Stroke(width = (1.8f * density).coerceAtLeast(1.5f), cap = StrokeCap.Round)
    )
}

private fun DrawScope.drawSixEyesBadge(center: Offset, r: Float, phase: Float, p: LimitlessPalette) {
    val deg = phase * 360f
    // Outer crystalline iris ring
    drawCircle(
        color = p.primary.copy(alpha = 0.28f),
        radius = r * 0.88f,
        center = center,
        style = Stroke(width = (1.2f * density).coerceAtLeast(1f))
    )
    // Rotating precision iris arcs
    for (i in 0..2) {
        drawArc(
            color = p.primary.copy(alpha = 0.9f),
            startAngle = deg + i * 120f,
            sweepAngle = 56f,
            useCenter = false,
            topLeft = Offset(center.x - r * 0.76f, center.y - r * 0.76f),
            size = Size(r * 1.52f, r * 1.52f),
            style = Stroke(width = (2f * density).coerceAtLeast(1.4f), cap = StrokeCap.Round)
        )
    }
    // Subtle crosshair ticks
    for (k in 0..3) {
        val a = (k * 90.0 + deg * 0.5) * PI / 180.0
        val start = Offset(center.x + cos(a).toFloat() * r * 0.42f, center.y + sin(a).toFloat() * r * 0.42f)
        val end = Offset(center.x + cos(a).toFloat() * r * 0.6f, center.y + sin(a).toFloat() * r * 0.6f)
        drawLine(color = p.secondary.copy(alpha = 0.8f), start = start, end = end, strokeWidth = 1.4f, cap = StrokeCap.Round)
    }
    drawCircle(color = p.glow.copy(alpha = 0.35f), radius = r * 0.34f, center = center)
    drawCircle(color = p.primary, radius = r * 0.19f, center = center)
}

private fun DrawScope.drawDomainBadge(center: Offset, r: Float, phase: Float, p: LimitlessPalette) {
    // Deep void gradient disc
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(p.primary.copy(alpha = 0.38f), p.secondary.copy(alpha = 0.12f), Color.Transparent),
            center = center,
            radius = r * 0.98f
        ),
        radius = r * 0.98f,
        center = center
    )
    // Dual counter-rotating aperture rings
    val a1 = phase * 360f
    drawArc(
        color = p.primary.copy(alpha = 0.9f),
        startAngle = a1,
        sweepAngle = 220f,
        useCenter = false,
        topLeft = Offset(center.x - r * 0.82f, center.y - r * 0.82f),
        size = Size(r * 1.64f, r * 1.64f),
        style = Stroke(width = (1.8f * density).coerceAtLeast(1.3f), cap = StrokeCap.Round)
    )
    drawArc(
        color = p.secondary.copy(alpha = 0.78f),
        startAngle = -a1 * 1.3f,
        sweepAngle = 160f,
        useCenter = false,
        topLeft = Offset(center.x - r * 0.56f, center.y - r * 0.56f),
        size = Size(r * 1.12f, r * 1.12f),
        style = Stroke(width = (1.4f * density).coerceAtLeast(1f), cap = StrokeCap.Round)
    )
    // Orbiting starlight specks
    for (i in 0..4) {
        val ang = (phase * 2f * PI.toFloat()) + i * 1.256f
        val dist = r * (0.34f + (i % 3) * 0.24f)
        drawCircle(
            color = p.secondary.copy(alpha = 0.88f),
            radius = r * 0.07f,
            center = Offset(center.x + cos(ang) * dist, center.y + sin(ang) * dist)
        )
    }
    drawCircle(color = p.primary, radius = r * 0.16f, center = center)
}

private fun DrawScope.drawBlueBadge(center: Offset, r: Float, phase: Float, p: LimitlessPalette) {
    // Soft attraction vortex core
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(p.primary.copy(alpha = 0.95f), p.glow.copy(alpha = 0.22f), Color.Transparent),
            center = center,
            radius = r * 0.7f
        ),
        radius = r * 0.7f,
        center = center
    )
    // 3 orbiting particles spiralling inward
    for (i in 0..2) {
        val raw = (phase + i / 3f) % 1f
        val angle = raw * 2.5f * PI.toFloat() + i * 2.094f
        val dist = r * (0.94f - raw * 0.72f)
        val dotCenter = Offset(center.x + cos(angle) * dist, center.y + sin(angle) * dist)
        drawCircle(
            color = p.secondary.copy(alpha = (1f - raw * 0.3f).coerceIn(0f, 1f)),
            radius = r * (0.11f - raw * 0.03f),
            center = dotCenter
        )
    }
    drawCircle(color = Color.White.copy(alpha = 0.88f), radius = r * 0.15f, center = center)
}

private fun DrawScope.drawRedBadge(center: Offset, r: Float, phase: Float, p: LimitlessPalette) {
    // Outward repulsion shockwaves
    for (i in 0..1) {
        val raw = (phase + i * 0.5f) % 1f
        val radius = r * (0.24f + raw * 0.74f)
        drawCircle(
            color = p.primary.copy(alpha = (1f - raw) * 0.82f),
            radius = radius,
            center = center,
            style = Stroke(width = (2.2f * density * (1f - raw * 0.55f)).coerceAtLeast(1f))
        )
    }
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(p.secondary, p.primary, Color.Transparent),
            center = center,
            radius = r * 0.42f
        ),
        radius = r * 0.42f,
        center = center
    )
    drawCircle(color = Color.White.copy(alpha = 0.9f), radius = r * 0.13f, center = center)
}

private fun DrawScope.drawPurpleBadge(center: Offset, r: Float, phase: Float, p: LimitlessPalette) {
    val ang = phase * 2f * PI.toFloat()
    val orbit = r * (0.48f - 0.12f * sin(phase * 2f * PI.toFloat()))
    val blueOrb = Offset(center.x + cos(ang) * orbit, center.y + sin(ang) * orbit)
    val redOrb = Offset(center.x - cos(ang) * orbit, center.y - sin(ang) * orbit)
    // Fusion violet halo
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(p.glow.copy(alpha = 0.75f), p.primary.copy(alpha = 0.25f), Color.Transparent),
            center = center,
            radius = r * 0.9f
        ),
        radius = r * 0.9f,
        center = center
    )
    drawCircle(
        color = p.primary.copy(alpha = 0.65f),
        radius = r * 0.72f,
        center = center,
        style = Stroke(width = (1.3f * density).coerceAtLeast(1f))
    )
    // Blue + Red spiralling orbs
    drawCircle(color = Color(0xFF0EA5E9), radius = r * 0.19f, center = blueOrb)
    drawCircle(color = Color(0xFFE11D48), radius = r * 0.19f, center = redOrb)
    // Hollow Purple core
    drawCircle(color = p.primary, radius = r * 0.24f, center = center)
    drawCircle(color = Color.White.copy(alpha = 0.85f), radius = r * 0.1f, center = center)
}

private fun DrawScope.drawRctBadge(center: Offset, r: Float, phase: Float, p: LimitlessPalette) {
    val breathe = 0.78f + 0.16f * sin(phase * 2f * PI.toFloat())
    drawCircle(
        color = p.glow.copy(alpha = 0.22f),
        radius = r * breathe,
        center = center
    )
    drawCircle(
        color = p.primary.copy(alpha = 0.85f),
        radius = r * 0.66f,
        center = center,
        style = Stroke(width = (1.6f * density).coerceAtLeast(1.2f))
    )
    // Crisp plus/cross healing emblem inside rotated accent ring
    val arm = r * 0.34f
    val strokeW = (2.2f * density).coerceAtLeast(1.6f)
    drawLine(
        color = p.primary,
        start = Offset(center.x - arm, center.y),
        end = Offset(center.x + arm, center.y),
        strokeWidth = strokeW,
        cap = StrokeCap.Round
    )
    drawLine(
        color = p.primary,
        start = Offset(center.x, center.y - arm),
        end = Offset(center.x, center.y + arm),
        strokeWidth = strokeW,
        cap = StrokeCap.Round
    )
}

private fun DrawScope.drawWarpBadge(center: Offset, r: Float, phase: Float, p: LimitlessPalette) {
    // Speed streak trails gliding diagonally
    for (i in -1..1) {
        val offset = ((phase + (i + 1) * 0.28f) % 1f) * 2f - 1f
        val y = center.y + i * r * 0.34f
        val xStart = center.x + offset * r * 0.55f - r * 0.32f
        val xEnd = xStart + r * 0.62f
        drawLine(
            color = (if (i == 0) p.primary else p.secondary).copy(alpha = (1f - kotlin.math.abs(offset)) * 0.9f),
            start = Offset(xStart.coerceAtLeast(0f), y),
            end = Offset(xEnd.coerceAtMost(size.width), y),
            strokeWidth = (1.8f * density).coerceAtLeast(1.3f),
            cap = StrokeCap.Round
        )
    }
    // Portal diamond
    val d = r * 0.42f
    val diamond = Path().apply {
        moveTo(center.x, center.y - d)
        lineTo(center.x + d, center.y)
        lineTo(center.x, center.y + d)
        lineTo(center.x - d, center.y)
        close()
    }
    drawPath(diamond, color = p.primary, style = Stroke(width = (1.8f * density).coerceAtLeast(1.3f)))
}

/**
 * Brief (~1.1s), tap-to-skip full-screen Gojo activation overlay when casting a Limitless technique.
 * Non-blocking, reduced-motion aware, tuned cleanly to both Aura Snow and Obsidian Slate.
 */
@Composable
fun LimitlessCastOverlay(
    technique: LimitlessTechnique,
    nonce: Int,
    onFinished: () -> Unit,
    modifier: Modifier = Modifier
) {
    val shouldAnimate = systemAnimationsEnabled()
    val palette = limitlessPaletteFor(technique)
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.45f
    val progress = remember(technique, nonce) { Animatable(0f) }

    LaunchedEffect(technique, nonce) {
        if (!shouldAnimate) {
            onFinished()
            return@LaunchedEffect
        }
        progress.snapTo(0f)
        progress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 1150, easing = FastOutSlowInEasing)
        )
        onFinished()
    }

    val p = progress.value
    val backdropAlpha = when {
        p < 0.18f -> (p / 0.18f) * (if (isDark) 0.72f else 0.62f)
        p > 0.78f -> ((1f - p) / 0.22f) * (if (isDark) 0.72f else 0.62f)
        else -> if (isDark) 0.72f else 0.62f
    }
    val contentAlpha = when {
        p < 0.18f -> p / 0.18f
        p > 0.76f -> (1f - p) / 0.24f
        else -> 1f
    }
    val backdropBase = if (technique == LimitlessTechnique.DOMAIN) {
        if (isDark) Color(0xFF04050C) else Color(0xFF0F172A)
    } else {
        if (isDark) Color(0xFF060812) else Color(0xFFF8FAFC)
    }
    val captionInk = if (technique == LimitlessTechnique.DOMAIN || isDark) Color.White else Color(0xFF0F172A)

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(backdropBase.copy(alpha = backdropAlpha))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onFinished
            )
            .testTag("limitless_cast_overlay"),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val center = Offset(size.width / 2f, size.height / 2f)
            val maxR = size.maxDimension * 0.62f

            when (technique) {
                LimitlessTechnique.DOMAIN -> {
                    // Infinite Void expanding void aperture + hairline rings + starfield
                    val expand = 1f - (1f - p).pow(2.4f)
                    for (i in 0..4) {
                        val ringR = maxR * (expand * (0.2f + i * 0.2f))
                        drawCircle(
                            color = (if (i % 2 == 0) palette.primary else palette.secondary).copy(alpha = contentAlpha * (0.75f - i * 0.12f)),
                            radius = ringR,
                            center = center,
                            style = Stroke(width = (2.2f * density * (1f - i * 0.14f)).coerceAtLeast(1f))
                        )
                    }
                    for (s in 0..24) {
                        val angle = s * 2.39996f + p * 0.45f
                        val dist = maxR * (0.14f + (s % 9) * 0.095f) * expand
                        drawCircle(
                            color = Color.White.copy(alpha = contentAlpha * (0.35f + (s % 3) * 0.22f)),
                            radius = (1.5f + (s % 3)) * density,
                            center = Offset(center.x + cos(angle) * dist, center.y + sin(angle) * dist)
                        )
                    }
                }

                LimitlessTechnique.HOLLOW_PURPLE -> {
                    // Blue orb + Red orb spiralling to collide & erupt in Violet ring burst
                    val merge = (p / 0.58f).coerceIn(0f, 1f)
                    val burst = ((p - 0.52f) / 0.48f).coerceIn(0f, 1f)
                    val dist = maxR * 0.42f * (1f - merge.pow(1.6f))
                    val angle = merge * PI.toFloat() * 1.35f
                    if (merge < 0.99f) {
                        val bluePos = Offset(center.x + cos(angle) * dist, center.y + sin(angle) * dist)
                        val redPos = Offset(center.x - cos(angle) * dist, center.y - sin(angle) * dist)
                        drawCircle(color = Color(0xFF0EA5E9).copy(alpha = contentAlpha * 0.85f), radius = 26f * density * (1f - merge * 0.25f), center = bluePos)
                        drawCircle(color = Color(0xFFE11D48).copy(alpha = contentAlpha * 0.85f), radius = 26f * density * (1f - merge * 0.25f), center = redPos)
                    }
                    if (burst > 0f) {
                        val burstR = maxR * burst
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(Color(0xFFC084FC).copy(alpha = contentAlpha * (1f - burst)), Color.Transparent),
                                center = center,
                                radius = burstR
                            ),
                            radius = burstR,
                            center = center
                        )
                        drawCircle(
                            color = palette.primary.copy(alpha = contentAlpha * (1f - burst) * 0.9f),
                            radius = burstR * 0.82f,
                            center = center,
                            style = Stroke(width = (3.5f * density).coerceAtLeast(1.5f))
                        )
                    }
                }

                LimitlessTechnique.INFINITY -> {
                    // Concentric asymptotic barriers locking smoothly into focus
                    for (i in 0..5) {
                        val raw = (p * 1.1f - i * 0.08f).coerceIn(0f, 1f)
                        val slowed = 1f - (1f - raw).pow(3f)
                        val radius = maxR * (0.16f + (1f - slowed) * 0.56f) * (0.55f + i * 0.14f)
                        drawCircle(
                            color = palette.primary.copy(alpha = contentAlpha * (0.28f + i * 0.1f) * (1f - p * 0.35f)),
                            radius = radius,
                            center = center,
                            style = Stroke(width = (1.6f * density).coerceAtLeast(1f))
                        )
                    }
                }

                LimitlessTechnique.SIX_EYES -> {
                    val irisR = maxR * (0.16f + 0.18f * p)
                    val deg = p * 220f
                    for (i in 0..2) {
                        drawArc(
                            color = palette.primary.copy(alpha = contentAlpha * 0.9f),
                            startAngle = deg + i * 120f,
                            sweepAngle = 72f,
                            useCenter = false,
                            topLeft = Offset(center.x - irisR, center.y - irisR),
                            size = Size(irisR * 2f, irisR * 2f),
                            style = Stroke(width = (3f * density).coerceAtLeast(1.8f), cap = StrokeCap.Round)
                        )
                    }
                    drawCircle(
                        color = palette.secondary.copy(alpha = contentAlpha * 0.35f),
                        radius = irisR * 1.4f,
                        center = center,
                        style = Stroke(width = (1.2f * density).coerceAtLeast(1f))
                    )
                }

                LimitlessTechnique.BLUE -> {
                    // Inward gravitational pull rings
                    for (i in 0..3) {
                        val radius = maxR * (0.9f - ((p + i * 0.22f) % 1f) * 0.78f)
                        drawCircle(
                            color = palette.primary.copy(alpha = contentAlpha * 0.65f),
                            radius = radius,
                            center = center,
                            style = Stroke(width = (2f * density).coerceAtLeast(1.2f))
                        )
                    }
                }

                LimitlessTechnique.RED -> {
                    // Outward repulsion shockwaves
                    for (i in 0..2) {
                        val raw = (p - i * 0.16f).coerceIn(0f, 1f)
                        drawCircle(
                            color = palette.primary.copy(alpha = contentAlpha * (1f - raw) * 0.9f),
                            radius = maxR * (0.12f + raw * 0.85f),
                            center = center,
                            style = Stroke(width = (3f * density * (1f - raw * 0.6f)).coerceAtLeast(1f))
                        )
                    }
                }

                LimitlessTechnique.RCT -> {
                    val r = maxR * (0.15f + p * 0.55f)
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(palette.glow.copy(alpha = contentAlpha * 0.45f), Color.Transparent),
                            center = center,
                            radius = r
                        ),
                        radius = r,
                        center = center
                    )
                    drawCircle(
                        color = palette.primary.copy(alpha = contentAlpha * 0.75f),
                        radius = r * 0.65f,
                        center = center,
                        style = Stroke(width = (2f * density).coerceAtLeast(1.2f))
                    )
                }

                LimitlessTechnique.WARP -> {
                    for (i in -3..3) {
                        val y = center.y + i * 48f * density
                        val sweep = size.width * (p * 1.4f - kotlin.math.abs(i) * 0.08f).coerceIn(0f, 1f)
                        drawLine(
                            color = (if (i % 2 == 0) palette.primary else palette.secondary).copy(alpha = contentAlpha * 0.7f),
                            start = Offset(0f, y),
                            end = Offset(sweep, y),
                            strokeWidth = (2f * density).coerceAtLeast(1.2f),
                            cap = StrokeCap.Round
                        )
                    }
                }
            }
        }

        Column(
            modifier = Modifier
                .padding(horizontal = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            LimitlessTechniqueBadge(
                technique = technique,
                size = 64.dp,
                animated = true
            )
            Text(
                text = technique.japaneseTag,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = MonoFontFamily,
                    letterSpacing = 2.4.sp,
                    fontWeight = FontWeight.Bold
                ),
                color = palette.primary.copy(alpha = contentAlpha),
                textAlign = TextAlign.Center
            )
            Text(
                text = technique.title,
                style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                color = captionInk.copy(alpha = contentAlpha),
                textAlign = TextAlign.Center
            )
            Text(
                text = "Tap anywhere to skip",
                style = MaterialTheme.typography.labelSmall,
                color = captionInk.copy(alpha = contentAlpha * 0.62f)
            )
        }
    }
}

/**
 * Subtle compact pill shown above the Chat composer whenever a Limitless technique is cast.
 */
@Composable
fun LimitlessActivePill(
    technique: LimitlessTechnique,
    animationsEnabled: Boolean,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = limitlessPaletteFor(technique)
    Surface(
        modifier = modifier.testTag("limitless_active_pill"),
        shape = RoundedCornerShape(50),
        color = palette.surfaceWash,
        border = BorderStroke(1.dp, palette.border)
    ) {
        Row(
            modifier = Modifier.padding(start = 6.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            LimitlessTechniqueBadge(
                technique = technique,
                size = 24.dp,
                animated = animationsEnabled
            )
            Text(
                text = "${technique.title} · ${technique.japaneseTag}",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 0.4.sp
                ),
                color = palette.primary
            )
            Box(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .size(28.dp)
                    .clip(RoundedCornerShape(50))
                    .clickable(onClick = onDismiss)
                    .testTag("limitless_active_pill_dismiss"),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Clear active technique",
                    tint = palette.primary,
                    modifier = Modifier.size(14.dp)
                )
            }
        }
    }
}
