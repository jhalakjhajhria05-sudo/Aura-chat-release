package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.AuraThemeTokens

/**
 * Full-bleed calm editorial silk backdrop with ultra-subtle ambient aurora washes.
 * Clean, spacious, and free of distracting dot grids or loud cyan gradients.
 */
@Composable
fun SkyBackdrop(
    modifier: Modifier = Modifier,
    accentOverride: Color? = null,
    content: @Composable BoxScope.() -> Unit
) {
    val sem = AuraThemeTokens.semantic
    val bg = MaterialTheme.colorScheme.background
    val isDark = bg.luminance() < 0.25f
    val primary = MaterialTheme.colorScheme.primary
    val animatedPrimary by androidx.compose.animation.animateColorAsState(
        targetValue = accentOverride ?: primary,
        animationSpec = tween(durationMillis = 900, easing = FastOutSlowInEasing),
        label = "backdrop_accent"
    )

    val topRightWash = if (isDark) animatedPrimary.copy(alpha = 0.16f) else animatedPrimary.copy(alpha = 0.08f)
    val topLeftWash = if (isDark) sem.accentCyan.copy(alpha = 0.10f) else sem.accentCyan.copy(alpha = 0.045f)
    val bottomWash = if (isDark) sem.coralGlow.copy(alpha = 0.06f) else animatedPrimary.copy(alpha = 0.045f)

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(bg)
            .drawBehind {
                // Soft upper-right iris silk orb
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(topRightWash, Color.Transparent),
                        center = Offset(size.width * 0.88f, size.height * 0.06f),
                        radius = size.maxDimension * 0.56f
                    ),
                    center = Offset(size.width * 0.88f, size.height * 0.06f),
                    radius = size.maxDimension * 0.56f
                )
                // Soft upper-left mineral teal veil
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(topLeftWash, Color.Transparent),
                        center = Offset(size.width * 0.08f, size.height * 0.18f),
                        radius = size.maxDimension * 0.44f
                    ),
                    center = Offset(size.width * 0.08f, size.height * 0.18f),
                    radius = size.maxDimension * 0.44f
                )
                // Warm whisper horizon glow at bottom
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(bottomWash, Color.Transparent),
                        center = Offset(size.width * 0.5f, size.height * 0.98f),
                        radius = size.maxDimension * 0.48f
                    ),
                    center = Offset(size.width * 0.5f, size.height * 0.98f),
                    radius = size.maxDimension * 0.48f
                )
            },
        content = content
    )
}

/**
 * Refined jewelry-like breathing orbital ring framing the Aura emblem on the hero screen.
 */
@Composable
fun SkyAuraOrb(
    modifier: Modifier = Modifier,
    size: Dp = 96.dp,
    accentOverride: Color? = null,
    onClick: () -> Unit = {}
) {
    val sem = AuraThemeTokens.semantic
    val primary = MaterialTheme.colorScheme.primary
    val animatedPrimary by androidx.compose.animation.animateColorAsState(
        targetValue = accentOverride ?: primary,
        animationSpec = tween(durationMillis = 800, easing = FastOutSlowInEasing),
        label = "orb_accent"
    )
    val transition = rememberInfiniteTransition(label = "sky_orb")
    val angle by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 12_000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "orb_rotation"
    )
    val pulse by transition.animateFloat(
        initialValue = 0.92f,
        targetValue = 1.05f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3_400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "orb_pulse"
    )

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(size * 0.34f))
            .clickable(onClick = onClick)
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val center = Offset(this.size.width / 2f, this.size.height / 2f)
            val baseRadius = this.size.minDimension / 2f

            // Ambient radial halo
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        animatedPrimary.copy(alpha = 0.25f),
                        sem.accentCyan.copy(alpha = 0.08f),
                        Color.Transparent
                    ),
                    center = center,
                    radius = baseRadius * pulse
                ),
                center = center,
                radius = baseRadius * pulse
            )

            // Whisper-thin precision orbital arc
            val ringRadius = baseRadius * 0.80f
            rotate(degrees = angle, pivot = center) {
                drawCircle(
                    brush = Brush.sweepGradient(
                        colors = listOf(
                            Color.Transparent,
                            Color.Transparent,
                            sem.accentCyan.copy(alpha = 0.72f),
                            animatedPrimary.copy(alpha = 0.95f),
                            sem.coralGlow.copy(alpha = 0.55f),
                            Color.Transparent
                        ),
                        center = center
                    ),
                    radius = ringRadius,
                    center = center,
                    style = Stroke(width = 1.6.dp.toPx(), cap = StrokeCap.Round)
                )
            }
        }
        AuraLogoMark(size = size * 0.62f, cornerRadius = size * 0.19f, animateRotation = true)
    }
}

/**
 * Refined elevated editorial glass card with whisper-thin neutral hairline.
 */
@Composable
fun SkyGlassCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 22.dp,
    borderColor: Color? = null,
    containerColor: Color? = null,
    content: @Composable BoxScope.() -> Unit
) {
    val sem = AuraThemeTokens.semantic
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.25f
    val shape = RoundedCornerShape(cornerRadius)
    val baseBg = containerColor ?: if (isDark) {
        MaterialTheme.colorScheme.surface.copy(alpha = 0.88f)
    } else {
        MaterialTheme.colorScheme.surface
    }
    val border = borderColor ?: sem.hairline.copy(alpha = if (isDark) 0.9f else 0.95f)

    Surface(
        modifier = modifier,
        shape = shape,
        color = baseBg,
        border = BorderStroke(1.dp, border),
        shadowElevation = if (isDark) 0.dp else 1.5.dp,
        tonalElevation = 0.dp
    ) {
        Box(
            modifier = if (isDark) {
                Modifier.background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color.White.copy(alpha = 0.04f),
                            Color.Transparent
                        )
                    )
                )
            } else {
                Modifier
            },
            content = content
        )
    }
}

/**
 * Animated circular score gauge used in Aura Shield Dark-Pattern X-Ray.
 */
@Composable
fun SkyScoreGauge(
    score: Int,
    accentColor: Color,
    trackColor: Color,
    modifier: Modifier = Modifier,
    size: Dp = 84.dp
) {
    val clamped = score.coerceIn(0, 100)
    val animatedSweep by animateFloatAsState(
        targetValue = (clamped / 100f) * 280f,
        animationSpec = spring(dampingRatio = 0.8f, stiffness = 220f),
        label = "score_gauge_sweep"
    )

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier.size(size)
    ) {
        Canvas(modifier = Modifier.fillMaxSize().padding(5.dp)) {
            val stroke = 7.dp.toPx()
            val arcSize = Size(this.size.width, this.size.height)
            drawArc(
                color = trackColor,
                startAngle = 130f,
                sweepAngle = 280f,
                useCenter = false,
                size = arcSize,
                style = Stroke(width = stroke, cap = StrokeCap.Round)
            )
            drawArc(
                brush = Brush.sweepGradient(
                    colors = listOf(accentColor.copy(alpha = 0.72f), accentColor)
                ),
                startAngle = 130f,
                sweepAngle = animatedSweep.coerceAtLeast(6f),
                useCenter = false,
                size = arcSize,
                style = Stroke(width = stroke, cap = StrokeCap.Round)
            )
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = "$clamped",
                style = MaterialTheme.typography.titleLarge.copy(
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 22.sp
                ),
                color = accentColor
            )
            Text(
                text = "/100",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
