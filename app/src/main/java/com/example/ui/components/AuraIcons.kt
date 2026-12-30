package com.example.ui.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

/**
 * Custom sculptural monoline icon suite for Aura.
 * Precision-balanced 24x24 viewport with consistent 1.65dp stroke weight,
 * rounded caps/joins, and generous negative space inspired by editorial
 * Linear / Lucide / SF Symbol iconography.
 */
object AuraIcons {
    private const val STROKE = 1.65f
    private const val STROKE_THIN = 1.45f
    private const val STROKE_BOLD = 1.9f

    private fun build(name: String, block: ImageVector.Builder.() -> Unit): ImageVector =
        ImageVector.Builder(
            name = "Aura.$name",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).apply(block).build()

    private fun ImageVector.Builder.stroke(
        strokeWidth: Float = STROKE,
        pathBuilder: androidx.compose.ui.graphics.vector.PathBuilder.() -> Unit
    ) {
        path(
            fill = null,
            stroke = SolidColor(Color.Black),
            strokeLineWidth = strokeWidth,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
            pathBuilder = pathBuilder
        )
    }

    private fun ImageVector.Builder.fill(
        alpha: Float = 1f,
        pathBuilder: androidx.compose.ui.graphics.vector.PathBuilder.() -> Unit
    ) {
        path(
            fill = SolidColor(Color.Black),
            fillAlpha = alpha,
            stroke = null,
            pathBuilder = pathBuilder
        )
    }

    /** Asymmetric 2-line editorial drawer toggle. */
    val Menu: ImageVector by lazy {
        build("Menu") {
            stroke(STROKE_BOLD) {
                moveTo(4f, 8.5f); horizontalLineTo(19.5f)
                moveTo(4f, 15.5f); horizontalLineTo(14f)
            }
        }
    }

    /** Refined rounded compose square with diagonal stylus. */
    val NewChat: ImageVector by lazy {
        build("NewChat") {
            stroke {
                moveTo(12f, 4.5f)
                horizontalLineTo(7f)
                quadTo(4f, 4.5f, 4f, 7.5f)
                verticalLineTo(17f)
                quadTo(4f, 20f, 7f, 20f)
                horizontalLineTo(16.5f)
                quadTo(19.5f, 20f, 19.5f, 17f)
                verticalLineTo(12f)
            }
            stroke {
                moveTo(18.1f, 3.6f)
                curveTo(18.7f, 3.0f, 19.8f, 3.0f, 20.4f, 3.6f)
                curveTo(21.0f, 4.2f, 21.0f, 5.3f, 20.4f, 5.9f)
                lineTo(12.2f, 14.1f)
                lineTo(9.4f, 14.7f)
                lineTo(10.0f, 11.9f)
                close()
            }
        }
    }

    /** Sculptural speech bubble with subtle breathing lines. */
    val Chat: ImageVector by lazy {
        build("Chat") {
            stroke {
                moveTo(12f, 4f)
                curveTo(16.7f, 4f, 20.5f, 7.3f, 20.5f, 11.3f)
                curveTo(20.5f, 15.3f, 16.7f, 18.6f, 12f, 18.6f)
                curveTo(10.7f, 18.6f, 9.4f, 18.3f, 8.3f, 17.9f)
                lineTo(4.2f, 19.4f)
                lineTo(5.3f, 15.8f)
                curveTo(4.1f, 14.5f, 3.5f, 13f, 3.5f, 11.3f)
                curveTo(3.5f, 7.3f, 7.3f, 4f, 12f, 4f)
                close()
            }
            stroke(STROKE_THIN) {
                moveTo(8.8f, 11.3f); horizontalLineTo(15.2f)
            }
        }
    }

    /** Three floating stacked diamond planes representing Skills playbooks. */
    val Skills: ImageVector by lazy {
        build("Skills") {
            fill(0.18f) {
                moveTo(12f, 3.6f)
                lineTo(20f, 8f)
                lineTo(12f, 12.4f)
                lineTo(4f, 8f)
                close()
            }
            stroke {
                moveTo(12f, 3.6f)
                lineTo(20f, 8f)
                lineTo(12f, 12.4f)
                lineTo(4f, 8f)
                close()
            }
            stroke {
                moveTo(4.2f, 12.3f); lineTo(12f, 16.6f); lineTo(19.8f, 12.3f)
            }
            stroke {
                moveTo(4.2f, 16.3f); lineTo(12f, 20.6f); lineTo(19.8f, 16.3f)
            }
        }
    }

    /** Astral 4-point sparkle with delicate satellite star (105B Tools / AI). */
    val SparkTools: ImageVector by lazy {
        build("SparkTools") {
            fill(0.18f) {
                moveTo(10.5f, 3.5f)
                curveTo(10.9f, 7.4f, 13.1f, 9.6f, 17f, 10f)
                curveTo(13.1f, 10.4f, 10.9f, 12.6f, 10.5f, 16.5f)
                curveTo(10.1f, 12.6f, 7.9f, 10.4f, 4f, 10f)
                curveTo(7.9f, 9.6f, 10.1f, 7.4f, 10.5f, 3.5f)
                close()
            }
            stroke {
                moveTo(10.5f, 3.5f)
                curveTo(10.9f, 7.4f, 13.1f, 9.6f, 17f, 10f)
                curveTo(13.1f, 10.4f, 10.9f, 12.6f, 10.5f, 16.5f)
                curveTo(10.1f, 12.6f, 7.9f, 10.4f, 4f, 10f)
                curveTo(7.9f, 9.6f, 10.1f, 7.4f, 10.5f, 3.5f)
                close()
            }
            stroke(STROKE_THIN) {
                moveTo(18f, 14.5f)
                curveTo(18.2f, 16.2f, 19.1f, 17.1f, 20.8f, 17.3f)
                curveTo(19.1f, 17.5f, 18.2f, 18.4f, 18f, 20.1f)
                curveTo(17.8f, 18.4f, 16.9f, 17.5f, 15.2f, 17.3f)
                curveTo(16.9f, 17.1f, 17.8f, 16.2f, 18f, 14.5f)
                close()
            }
        }
    }

    /** Orbital connected nodes for external app Connectors. */
    val Connectors: ImageVector by lazy {
        build("Connectors") {
            stroke {
                // Center node
                moveTo(14.5f, 12f)
                curveTo(14.5f, 13.4f, 13.4f, 14.5f, 12f, 14.5f)
                curveTo(10.6f, 14.5f, 9.5f, 13.4f, 9.5f, 12f)
                curveTo(9.5f, 10.6f, 10.6f, 9.5f, 12f, 9.5f)
                curveTo(13.4f, 9.5f, 14.5f, 10.6f, 14.5f, 12f)
                close()
                // Lines to satellite nodes
                moveTo(10.1f, 10.1f); lineTo(7.1f, 7.1f)
                moveTo(14.2f, 10.6f); lineTo(17.4f, 8.2f)
                moveTo(13.2f, 14.3f); lineTo(15.2f, 18f)
                moveTo(9.7f, 13.2f); lineTo(6.3f, 15.8f)
            }
            // Satellite dots
            fill {
                moveTo(7.5f, 6f); curveTo(7.5f, 6.9f, 6.8f, 7.6f, 5.9f, 7.6f); curveTo(5f, 7.6f, 4.3f, 6.9f, 4.3f, 6f); curveTo(4.3f, 5.1f, 5f, 4.4f, 5.9f, 4.4f); curveTo(6.8f, 4.4f, 7.5f, 5.1f, 7.5f, 6f); close()
                moveTo(20.4f, 7.2f); curveTo(20.4f, 8.1f, 19.7f, 8.8f, 18.8f, 8.8f); curveTo(17.9f, 8.8f, 17.2f, 8.1f, 17.2f, 7.2f); curveTo(17.2f, 6.3f, 17.9f, 5.6f, 18.8f, 5.6f); curveTo(19.7f, 5.6f, 20.4f, 6.3f, 20.4f, 7.2f); close()
                moveTo(17.6f, 19.2f); curveTo(17.6f, 20.1f, 16.9f, 20.8f, 16f, 20.8f); curveTo(15.1f, 20.8f, 14.4f, 20.1f, 14.4f, 19.2f); curveTo(14.4f, 18.3f, 15.1f, 17.6f, 16f, 17.6f); curveTo(16.9f, 17.6f, 17.6f, 18.3f, 17.6f, 19.2f); close()
                moveTo(6.8f, 16.9f); curveTo(6.8f, 17.8f, 6.1f, 18.5f, 5.2f, 18.5f); curveTo(4.3f, 18.5f, 3.6f, 17.8f, 3.6f, 16.9f); curveTo(3.6f, 16f, 4.3f, 15.3f, 5.2f, 15.3f); curveTo(6.1f, 15.3f, 6.8f, 16f, 6.8f, 16.9f); close()
            }
        }
    }

    /** Sleek rounded terminal window with chevron prompt. */
    val Terminal: ImageVector by lazy {
        build("Terminal") {
            stroke {
                moveTo(6.5f, 4.5f); horizontalLineTo(17.5f)
                quadTo(20.5f, 4.5f, 20.5f, 7.5f)
                verticalLineTo(16.5f)
                quadTo(20.5f, 19.5f, 17.5f, 19.5f)
                horizontalLineTo(6.5f)
                quadTo(3.5f, 19.5f, 3.5f, 16.5f)
                verticalLineTo(7.5f)
                quadTo(3.5f, 4.5f, 6.5f, 4.5f)
                close()
            }
            stroke(STROKE_BOLD) {
                moveTo(7.5f, 9.5f); lineTo(10.5f, 12f); lineTo(7.5f, 14.5f)
                moveTo(12.2f, 14.5f); horizontalLineTo(16.2f)
            }
        }
    }

    /** Precision shield crest with crisp inner check. */
    val Shield: ImageVector by lazy {
        build("Shield") {
            fill(0.14f) {
                moveTo(12f, 3.2f)
                lineTo(19f, 6.1f)
                verticalLineTo(11.3f)
                curveTo(19f, 16.1f, 15.9f, 19.6f, 12f, 21f)
                curveTo(8.1f, 19.6f, 5f, 16.1f, 5f, 11.3f)
                verticalLineTo(6.1f)
                close()
            }
            stroke {
                moveTo(12f, 3.2f)
                lineTo(19f, 6.1f)
                verticalLineTo(11.3f)
                curveTo(19f, 16.1f, 15.9f, 19.6f, 12f, 21f)
                curveTo(8.1f, 19.6f, 5f, 16.1f, 5f, 11.3f)
                verticalLineTo(6.1f)
                close()
            }
            stroke {
                moveTo(9.1f, 12.1f); lineTo(11.1f, 14.1f); lineTo(15.2f, 9.8f)
            }
        }
    }

    /** Architectural minimal rounded folder. */
    val Files: ImageVector by lazy {
        build("Files") {
            stroke {
                moveTo(3.5f, 7.5f)
                quadTo(3.5f, 5f, 6f, 5f)
                horizontalLineTo(9.3f)
                curveTo(10f, 5f, 10.6f, 5.4f, 11f, 6f)
                lineTo(11.8f, 7.2f)
                curveTo(12.2f, 7.7f, 12.8f, 8f, 13.4f, 8f)
                horizontalLineTo(18f)
                quadTo(20.5f, 8f, 20.5f, 10.5f)
                verticalLineTo(16.5f)
                quadTo(20.5f, 19f, 18f, 19f)
                horizontalLineTo(6f)
                quadTo(3.5f, 19f, 3.5f, 16.5f)
                close()
            }
        }
    }

    /** Minimal rewind clock arc. */
    val History: ImageVector by lazy {
        build("History") {
            stroke {
                moveTo(4.2f, 10.2f)
                curveTo(5f, 6.4f, 8.3f, 3.8f, 12.2f, 3.8f)
                curveTo(16.8f, 3.8f, 20.4f, 7.5f, 20.4f, 12f)
                curveTo(20.4f, 16.5f, 16.7f, 20.2f, 12.2f, 20.2f)
                curveTo(8.5f, 20.2f, 5.4f, 17.8f, 4.3f, 14.5f)
            }
            stroke {
                moveTo(3.6f, 6.3f); lineTo(4.1f, 10.4f); lineTo(8.1f, 9.7f)
            }
            stroke {
                moveTo(12.2f, 8f); verticalLineTo(12.2f); lineTo(15f, 14f)
            }
        }
    }

    /** Precision minimalist horizontal sliders. */
    val Settings: ImageVector by lazy {
        build("Settings") {
            stroke {
                moveTo(4f, 7.5f); horizontalLineTo(8.5f)
                moveTo(13.5f, 7.5f); horizontalLineTo(20f)
                moveTo(4f, 16.5f); horizontalLineTo(10.5f)
                moveTo(15.5f, 16.5f); horizontalLineTo(20f)
            }
            stroke {
                moveTo(13.5f, 7.5f)
                curveTo(13.5f, 8.9f, 12.4f, 10f, 11f, 10f)
                curveTo(9.6f, 10f, 8.5f, 8.9f, 8.5f, 7.5f)
                curveTo(8.5f, 6.1f, 9.6f, 5f, 11f, 5f)
                curveTo(12.4f, 5f, 13.5f, 6.1f, 13.5f, 7.5f)
                close()
                moveTo(15.5f, 16.5f)
                curveTo(15.5f, 17.9f, 14.4f, 19f, 13f, 19f)
                curveTo(11.6f, 19f, 10.5f, 17.9f, 10.5f, 16.5f)
                curveTo(10.5f, 15.1f, 11.6f, 14f, 13f, 14f)
                curveTo(14.4f, 14f, 15.5f, 15.1f, 15.5f, 16.5f)
                close()
            }
        }
    }

    /** Clean globe with slim equator & meridian. */
    val Globe: ImageVector by lazy {
        build("Globe") {
            stroke {
                moveTo(20.5f, 12f)
                curveTo(20.5f, 16.7f, 16.7f, 20.5f, 12f, 20.5f)
                curveTo(7.3f, 20.5f, 3.5f, 16.7f, 3.5f, 12f)
                curveTo(3.5f, 7.3f, 7.3f, 3.5f, 12f, 3.5f)
                curveTo(16.7f, 3.5f, 20.5f, 7.3f, 20.5f, 12f)
                close()
            }
            stroke(STROKE_THIN) {
                moveTo(3.8f, 12f); horizontalLineTo(20.2f)
                moveTo(12f, 3.5f)
                curveTo(14.8f, 6.2f, 16f, 9f, 16f, 12f)
                curveTo(16f, 15f, 14.8f, 17.8f, 12f, 20.5f)
                moveTo(12f, 3.5f)
                curveTo(9.2f, 6.2f, 8f, 9f, 8f, 12f)
                curveTo(8f, 15f, 9.2f, 17.8f, 12f, 20.5f)
            }
        }
    }

    /** Crisp focus cursor / touch control icon. */
    val Control: ImageVector by lazy {
        build("Control") {
            stroke {
                moveTo(5.2f, 4.4f)
                lineTo(18.8f, 10.6f)
                lineTo(12.8f, 12.6f)
                lineTo(10.8f, 18.8f)
                close()
            }
            stroke(STROKE_THIN) {
                moveTo(13.2f, 13.2f); lineTo(18.2f, 18.2f)
            }
        }
    }

    /** Geometric faceted prism for Astra Deep-Solve reasoning. */
    val DeepSolve: ImageVector by lazy {
        build("DeepSolve") {
            fill(0.14f) {
                moveTo(12f, 3f); lineTo(20f, 8f); lineTo(17f, 19.5f); lineTo(7f, 19.5f); lineTo(4f, 8f); close()
            }
            stroke {
                moveTo(12f, 3f); lineTo(20f, 8f); lineTo(17f, 19.5f); lineTo(7f, 19.5f); lineTo(4f, 8f); close()
            }
            stroke(STROKE_THIN) {
                moveTo(12f, 3f); verticalLineTo(11.5f)
                moveTo(4f, 8f); lineTo(12f, 11.5f); lineTo(20f, 8f)
                moveTo(7f, 19.5f); lineTo(12f, 11.5f); lineTo(17f, 19.5f)
            }
        }
    }

    /** Upward refined arrow for Send button. */
    val ArrowUp: ImageVector by lazy {
        build("ArrowUp") {
            stroke(2.1f) {
                moveTo(12f, 18.5f); verticalLineTo(5.8f)
                moveTo(6.5f, 11.2f); lineTo(12f, 5.5f); lineTo(17.5f, 11.2f)
            }
        }
    }

    /** Diagonal editorial arrow for starter cards. */
    val ArrowUpRight: ImageVector by lazy {
        build("ArrowUpRight") {
            stroke {
                moveTo(7f, 17f); lineTo(17f, 7f)
                moveTo(9.5f, 7f); horizontalLineTo(17f); verticalLineTo(14.5f)
            }
        }
    }

    /** Sleek microphone capsule with delicate stand arc. */
    val Mic: ImageVector by lazy {
        build("Mic") {
            stroke {
                moveTo(12f, 3.8f)
                curveTo(13.8f, 3.8f, 15.2f, 5.2f, 15.2f, 7f)
                verticalLineTo(11.5f)
                curveTo(15.2f, 13.3f, 13.8f, 14.7f, 12f, 14.7f)
                curveTo(10.2f, 14.7f, 8.8f, 13.3f, 8.8f, 11.5f)
                verticalLineTo(7f)
                curveTo(8.8f, 5.2f, 10.2f, 3.8f, 12f, 3.8f)
                close()
            }
            stroke {
                moveTo(5.8f, 11.2f)
                curveTo(5.8f, 14.9f, 8.5f, 17.7f, 12f, 17.7f)
                curveTo(15.5f, 17.7f, 18.2f, 14.9f, 18.2f, 11.2f)
                moveTo(12f, 17.7f); verticalLineTo(20.6f)
            }
        }
    }

    /** Ultra-clean balanced plus symbol. */
    val Plus: ImageVector by lazy {
        build("Plus") {
            stroke(STROKE_BOLD) {
                moveTo(12f, 5.5f); verticalLineTo(18.5f)
                moveTo(5.5f, 12f); horizontalLineTo(18.5f)
            }
        }
    }

    /** Wide minimalist downward chevron. */
    val ChevronDown: ImageVector by lazy {
        build("ChevronDown") {
            stroke {
                moveTo(6.5f, 9.5f); lineTo(12f, 14.8f); lineTo(17.5f, 9.5f)
            }
        }
    }

    /** Overlapping minimal copy sheets. */
    val Copy: ImageVector by lazy {
        build("Copy") {
            stroke {
                moveTo(9.5f, 8.5f)
                horizontalLineTo(17.5f)
                quadTo(19.5f, 8.5f, 19.5f, 10.5f)
                verticalLineTo(18f)
                quadTo(19.5f, 20f, 17.5f, 20f)
                horizontalLineTo(9.5f)
                quadTo(7.5f, 20f, 7.5f, 18f)
                verticalLineTo(10.5f)
                quadTo(7.5f, 8.5f, 9.5f, 8.5f)
                close()
            }
            stroke(STROKE_THIN) {
                moveTo(5f, 15f)
                quadTo(4.2f, 14.6f, 4.2f, 13.5f)
                verticalLineTo(6.2f)
                quadTo(4.2f, 4.2f, 6.2f, 4.2f)
                horizontalLineTo(13.8f)
                quadTo(15f, 4.2f, 15.5f, 5.3f)
            }
        }
    }

    /** Clean minimal share arc & arrow. */
    val Share: ImageVector by lazy {
        build("Share") {
            stroke {
                moveTo(12f, 14.8f); verticalLineTo(4.2f)
                moveTo(8f, 8.2f); lineTo(12f, 4f); lineTo(16f, 8.2f)
            }
            stroke {
                moveTo(5f, 12.8f)
                verticalLineTo(17.5f)
                quadTo(5f, 19.8f, 7.3f, 19.8f)
                horizontalLineTo(16.7f)
                quadTo(19f, 19.8f, 19f, 17.5f)
                verticalLineTo(12.8f)
            }
        }
    }

    /** Smooth refresh arrow. */
    val Refresh: ImageVector by lazy {
        build("Refresh") {
            stroke {
                moveTo(19.5f, 12f)
                curveTo(19.5f, 16.1f, 16.1f, 19.5f, 12f, 19.5f)
                curveTo(7.9f, 19.5f, 4.5f, 16.1f, 4.5f, 12f)
                curveTo(4.5f, 7.9f, 7.9f, 4.5f, 12f, 4.5f)
                curveTo(14.8f, 4.5f, 17.3f, 6.1f, 18.6f, 8.4f)
            }
            stroke {
                moveTo(19.4f, 4.6f); lineTo(18.7f, 8.6f); lineTo(14.7f, 7.8f)
            }
        }
    }

    /** Clean editorial notes lines. */
    val Notes: ImageVector by lazy {
        build("Notes") {
            stroke {
                moveTo(4.5f, 7f); horizontalLineTo(19.5f)
                moveTo(4.5f, 12f); horizontalLineTo(19.5f)
                moveTo(4.5f, 17f); horizontalLineTo(13.5f)
            }
        }
    }

    /** Minimalist sound wave speaker. */
    val Audio: ImageVector by lazy {
        build("Audio") {
            stroke {
                moveTo(5.2f, 9.5f)
                horizontalLineTo(8.5f)
                lineTo(12.8f, 6f)
                verticalLineTo(18f)
                lineTo(8.5f, 14.5f)
                horizontalLineTo(5.2f)
                quadTo(4.2f, 14.5f, 4.2f, 13.5f)
                verticalLineTo(10.5f)
                quadTo(4.2f, 9.5f, 5.2f, 9.5f)
                close()
            }
            stroke {
                moveTo(16.2f, 9.2f); curveTo(17.5f, 10.6f, 17.5f, 13.4f, 16.2f, 14.8f)
                moveTo(18.8f, 6.8f); curveTo(21.2f, 9.5f, 21.2f, 14.5f, 18.8f, 17.2f)
            }
        }
    }

    /** Rounded stop square. */
    val Stop: ImageVector by lazy {
        build("Stop") {
            fill {
                moveTo(8.5f, 6.5f)
                horizontalLineTo(15.5f)
                quadTo(17.5f, 6.5f, 17.5f, 8.5f)
                verticalLineTo(15.5f)
                quadTo(17.5f, 17.5f, 15.5f, 17.5f)
                horizontalLineTo(8.5f)
                quadTo(6.5f, 17.5f, 6.5f, 15.5f)
                verticalLineTo(8.5f)
                quadTo(6.5f, 6.5f, 8.5f, 6.5f)
                close()
            }
        }
    }

    /** Sleek lightning bolt for Aura FX replay. */
    val Bolt: ImageVector by lazy {
        build("Bolt") {
            stroke {
                moveTo(13.2f, 3.2f)
                lineTo(5.5f, 13.2f)
                horizontalLineTo(11.6f)
                lineTo(10.8f, 20.8f)
                lineTo(18.5f, 10.8f)
                horizontalLineTo(12.4f)
                close()
            }
        }
    }

    /** Delicate info circle. */
    val Info: ImageVector by lazy {
        build("Info") {
            stroke {
                moveTo(20.2f, 12f)
                curveTo(20.2f, 16.5f, 16.5f, 20.2f, 12f, 20.2f)
                curveTo(7.5f, 20.2f, 3.8f, 16.5f, 3.8f, 12f)
                curveTo(3.8f, 7.5f, 7.5f, 3.8f, 12f, 3.8f)
                curveTo(16.5f, 3.8f, 20.2f, 7.5f, 20.2f, 12f)
                close()
            }
            stroke(STROKE_BOLD) {
                moveTo(12f, 11.4f); verticalLineTo(16f)
            }
            fill {
                moveTo(12.9f, 8.2f)
                curveTo(12.9f, 8.7f, 12.5f, 9.1f, 12f, 9.1f)
                curveTo(11.5f, 9.1f, 11.1f, 8.7f, 11.1f, 8.2f)
                curveTo(11.1f, 7.7f, 11.5f, 7.3f, 12f, 7.3f)
                curveTo(12.5f, 7.3f, 12.9f, 7.7f, 12.9f, 8.2f)
                close()
            }
        }
    }

    /** Minimalist trash bin for deleting threads. */
    val Trash: ImageVector by lazy {
        build("Trash") {
            stroke {
                moveTo(4.8f, 7f); horizontalLineTo(19.2f)
                moveTo(9f, 7f); verticalLineTo(5.2f); quadTo(9f, 4.2f, 10f, 4.2f); horizontalLineTo(14f); quadTo(15f, 4.2f, 15f, 5.2f); verticalLineTo(7f)
                moveTo(6.8f, 7f); lineTo(7.6f, 18.2f); quadTo(7.7f, 19.8f, 9.3f, 19.8f); horizontalLineTo(14.7f); quadTo(16.3f, 19.8f, 16.4f, 18.2f); lineTo(17.2f, 7f)
            }
            stroke(STROKE_THIN) {
                moveTo(10.5f, 11f); verticalLineTo(16f)
                moveTo(13.5f, 11f); verticalLineTo(16f)
            }
        }
    }
}
