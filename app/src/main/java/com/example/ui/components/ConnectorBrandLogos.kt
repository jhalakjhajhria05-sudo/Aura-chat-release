package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Crisp, self-contained vector brand marks for every Aura connector.
 * Zero remote URLs or bundled raster dependencies — sharp at any DPI in both light and dark themes.
 */
@Composable
fun ConnectorBrandLogo(
    connectorId: String,
    modifier: Modifier = Modifier,
    size: Dp = 42.dp
) {
    val id = connectorId.lowercase().trim()
    val shape = RoundedCornerShape(13.dp)

    Box(
        modifier = modifier
            .size(size)
            .clip(shape)
            .background(brandSurfaceColor(id))
            .border(0.8.dp, Color.Black.copy(alpha = 0.06f), shape),
        contentAlignment = Alignment.Center
    ) {
        when (id) {
            "gmail" -> GmailLogo(Modifier.size(size * 0.60f))
            "google_calendar" -> CalendarLogo(Modifier.size(size * 0.58f))
            "google_drive" -> DriveLogo(Modifier.size(size * 0.58f))
            "google_docs" -> DocsLogo(Modifier.size(size * 0.56f))
            "google_sheets" -> SheetsLogo(Modifier.size(size * 0.56f))
            "google_tasks" -> TasksLogo(Modifier.size(size * 0.58f))
            "google_contacts" -> ContactsLogo(Modifier.size(size * 0.58f))
            "google_meet" -> MeetLogo(Modifier.size(size * 0.60f))
            "google_keep" -> KeepLogo(Modifier.size(size * 0.56f))
            "google_maps" -> MapsLogo(Modifier.size(size * 0.58f))
            "youtube" -> YouTubeLogo(Modifier.size(size * 0.62f))
            "huggingface" -> HuggingFaceLogo(Modifier.size(size * 0.64f))
            "github" -> GitHubLogo(Modifier.size(size * 0.60f))
            "linkedin" -> LinkedInLogo(size)
            "slack" -> SlackLogo(Modifier.size(size * 0.58f))
            "notion" -> NotionLogo(size)
            "custom_webhook" -> WebhookLogo(Modifier.size(size * 0.56f))
            else -> if (id.startsWith("zoho")) ZohoLogo(id, Modifier.size(size * 0.66f)) else WebhookLogo(Modifier.size(size * 0.54f))
        }
    }
}

private fun brandSurfaceColor(id: String): Color = when (id) {
    "gmail", "google_calendar", "google_drive", "google_docs", "google_sheets",
    "google_tasks", "google_contacts", "google_meet", "google_keep", "google_maps",
    "youtube", "slack", "notion" -> Color(0xFFFFFFFF)
    "github" -> Color(0xFF161B22)
    "linkedin" -> Color(0xFF0A66C2)
    "huggingface" -> Color(0xFFFFF4CC)
    "custom_webhook" -> Color(0xFFEEF1FF)
    else -> if (id.startsWith("zoho")) Color(0xFFFFFFFF) else Color(0xFFF3F4F6)
}

@Composable
private fun GmailLogo(modifier: Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width; val h = size.height
        val top = h * 0.16f; val bot = h * 0.86f
        // Left blue pillar
        drawLine(Color(0xFF4285F4), Offset(w * 0.10f, bot), Offset(w * 0.10f, top + h * 0.10f), strokeWidth = w * 0.18f, cap = StrokeCap.Round)
        // Right green pillar
        drawLine(Color(0xFF34A853), Offset(w * 0.90f, bot), Offset(w * 0.90f, top + h * 0.10f), strokeWidth = w * 0.18f, cap = StrokeCap.Round)
        // Red M center V
        val vPath = Path().apply {
            moveTo(w * 0.10f, top + h * 0.10f)
            lineTo(w * 0.50f, h * 0.56f)
            lineTo(w * 0.90f, top + h * 0.10f)
        }
        drawPath(vPath, Color(0xFFEA4335), style = Stroke(width = w * 0.18f, cap = StrokeCap.Round, join = StrokeJoin.Round))
        // Yellow right corner cap
        drawCircle(Color(0xFFFBBC05), radius = w * 0.09f, center = Offset(w * 0.90f, top + h * 0.10f))
        // Dark red left corner cap
        drawCircle(Color(0xFFC5221F), radius = w * 0.09f, center = Offset(w * 0.10f, top + h * 0.10f))
    }
}

@Composable
private fun CalendarLogo(modifier: Modifier) {
    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.matchParentSize()) {
            val w = size.width; val h = size.height
            // Outer white card with multi-color Google frame
            drawRoundRect(Color(0xFF4285F4), Offset(0f, 0f), Size(w, h * 0.25f), CornerRadius(w * 0.14f, w * 0.14f))
            drawRect(Color(0xFF4285F4), Offset(0f, h * 0.12f), Size(w * 0.24f, h * 0.66f))
            drawRect(Color(0xFF34A853), Offset(w * 0.20f, h * 0.78f), Size(w * 0.56f, h * 0.22f))
            drawRect(Color(0xFFFBBC05), Offset(w * 0.76f, h * 0.20f), Size(w * 0.24f, h * 0.58f))
            // Red folded bottom-right corner
            val fold = Path().apply {
                moveTo(w * 0.76f, h * 0.78f)
                lineTo(w, h * 0.78f)
                lineTo(w * 0.76f, h)
                close()
            }
            drawPath(fold, Color(0xFFEA4335))
            // Center white cutout
            drawRect(Color.White, Offset(w * 0.22f, h * 0.22f), Size(w * 0.56f, h * 0.56f))
        }
        Text(
            text = "31",
            color = Color(0xFF1A73E8),
            fontSize = 10.sp,
            fontWeight = FontWeight.ExtraBold
        )
    }
}

@Composable
private fun DriveLogo(modifier: Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width; val h = size.height
        val strokeW = w * 0.22f
        // Left green ribbon
        drawLine(Color(0xFF34A853), Offset(w * 0.15f, h * 0.80f), Offset(w * 0.45f, h * 0.18f), strokeWidth = strokeW, cap = StrokeCap.Round)
        // Right yellow ribbon
        drawLine(Color(0xFFFBBC05), Offset(w * 0.55f, h * 0.18f), Offset(w * 0.85f, h * 0.80f), strokeWidth = strokeW, cap = StrokeCap.Round)
        // Bottom blue ribbon
        drawLine(Color(0xFF4285F4), Offset(w * 0.18f, h * 0.80f), Offset(w * 0.82f, h * 0.80f), strokeWidth = strokeW, cap = StrokeCap.Round)
    }
}

@Composable
private fun DocsLogo(modifier: Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width; val h = size.height
        val path = Path().apply {
            moveTo(w * 0.16f, h * 0.06f)
            lineTo(w * 0.66f, h * 0.06f)
            lineTo(w * 0.88f, h * 0.28f)
            lineTo(w * 0.88f, h * 0.94f)
            lineTo(w * 0.16f, h * 0.94f)
            close()
        }
        drawPath(path, Color(0xFF4285F4))
        // Fold
        val fold = Path().apply {
            moveTo(w * 0.66f, h * 0.06f)
            lineTo(w * 0.66f, h * 0.28f)
            lineTo(w * 0.88f, h * 0.28f)
            close()
        }
        drawPath(fold, Color(0xFFA1C2FA))
        // Lines
        listOf(0.46f to 0.72f, 0.60f to 0.72f, 0.74f to 0.56f).forEach { (y, endX) ->
            drawLine(Color.White, Offset(w * 0.30f, h * y), Offset(w * endX, h * y), strokeWidth = h * 0.075f, cap = StrokeCap.Round)
        }
    }
}

@Composable
private fun SheetsLogo(modifier: Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width; val h = size.height
        val path = Path().apply {
            moveTo(w * 0.16f, h * 0.06f)
            lineTo(w * 0.66f, h * 0.06f)
            lineTo(w * 0.88f, h * 0.28f)
            lineTo(w * 0.88f, h * 0.94f)
            lineTo(w * 0.16f, h * 0.94f)
            close()
        }
        drawPath(path, Color(0xFF0F9D58))
        val fold = Path().apply {
            moveTo(w * 0.66f, h * 0.06f)
            lineTo(w * 0.66f, h * 0.28f)
            lineTo(w * 0.88f, h * 0.28f)
            close()
        }
        drawPath(fold, Color(0xFF87CEAC))
        // Grid outline
        drawRect(Color.White, Offset(w * 0.28f, h * 0.44f), Size(w * 0.46f, h * 0.36f), style = Stroke(width = w * 0.06f))
        drawLine(Color.White, Offset(w * 0.28f, h * 0.62f), Offset(w * 0.74f, h * 0.62f), strokeWidth = w * 0.055f)
        drawLine(Color.White, Offset(w * 0.51f, h * 0.44f), Offset(w * 0.51f, h * 0.80f), strokeWidth = w * 0.055f)
    }
}

@Composable
private fun TasksLogo(modifier: Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width; val h = size.height
        drawCircle(Color(0xFF4285F4), radius = w * 0.42f, center = Offset(w * 0.5f, h * 0.5f))
        val check = Path().apply {
            moveTo(w * 0.30f, h * 0.52f)
            lineTo(w * 0.45f, h * 0.67f)
            lineTo(w * 0.84f, h * 0.28f)
        }
        drawPath(check, Color.White, style = Stroke(width = w * 0.13f, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

@Composable
private fun ContactsLogo(modifier: Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width; val h = size.height
        drawCircle(Color(0xFF1A73E8), radius = w * 0.44f, center = Offset(w * 0.5f, h * 0.5f))
        drawCircle(Color.White, radius = w * 0.15f, center = Offset(w * 0.5f, h * 0.37f))
        drawArc(
            color = Color.White,
            startAngle = 200f,
            sweepAngle = 140f,
            useCenter = true,
            topLeft = Offset(w * 0.22f, h * 0.55f),
            size = Size(w * 0.56f, h * 0.42f)
        )
    }
}

@Composable
private fun MeetLogo(modifier: Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width; val h = size.height
        drawRoundRect(Color(0xFF00832D), Offset(w * 0.08f, h * 0.24f), Size(w * 0.58f, h * 0.52f), CornerRadius(w * 0.10f, w * 0.10f))
        val tri = Path().apply {
            moveTo(w * 0.66f, h * 0.40f)
            lineTo(w * 0.94f, h * 0.24f)
            lineTo(w * 0.94f, h * 0.76f)
            lineTo(w * 0.66f, h * 0.60f)
            close()
        }
        drawPath(tri, Color(0xFF00AC47))
        drawRect(Color(0xFF2684FC), Offset(w * 0.08f, h * 0.24f), Size(w * 0.22f, h * 0.24f))
        drawRect(Color(0xFFFFBA00), Offset(w * 0.44f, h * 0.24f), Size(w * 0.22f, h * 0.24f))
        drawRect(Color(0xFFEA4335), Offset(w * 0.08f, h * 0.52f), Size(w * 0.22f, h * 0.24f))
    }
}

@Composable
private fun KeepLogo(modifier: Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width; val h = size.height
        drawRoundRect(Color(0xFFFBBC04), Offset(w * 0.14f, h * 0.08f), Size(w * 0.72f, h * 0.84f), CornerRadius(w * 0.14f, w * 0.14f))
        drawCircle(Color.White, radius = w * 0.17f, center = Offset(w * 0.5f, h * 0.42f))
        drawRoundRect(Color.White, Offset(w * 0.40f, h * 0.59f), Size(w * 0.20f, h * 0.12f), CornerRadius(4f, 4f))
    }
}

@Composable
private fun MapsLogo(modifier: Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width; val h = size.height
        val pin = Path().apply {
            moveTo(w * 0.5f, h * 0.92f)
            cubicTo(w * 0.18f, h * 0.58f, w * 0.18f, h * 0.14f, w * 0.5f, h * 0.10f)
            cubicTo(w * 0.82f, h * 0.14f, w * 0.82f, h * 0.58f, w * 0.5f, h * 0.92f)
            close()
        }
        drawPath(
            pin,
            Brush.linearGradient(listOf(Color(0xFFEA4335), Color(0xFFFBBC05), Color(0xFF34A853)))
        )
        drawCircle(Color.White, radius = w * 0.16f, center = Offset(w * 0.5f, h * 0.40f))
        drawCircle(Color(0xFF4285F4), radius = w * 0.09f, center = Offset(w * 0.5f, h * 0.40f))
    }
}

@Composable
private fun YouTubeLogo(modifier: Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width; val h = size.height
        drawRoundRect(
            color = Color(0xFFFF0000),
            topLeft = Offset(w * 0.04f, h * 0.16f),
            size = Size(w * 0.92f, h * 0.68f),
            cornerRadius = CornerRadius(w * 0.20f, w * 0.20f)
        )
        val play = Path().apply {
            moveTo(w * 0.41f, h * 0.34f)
            lineTo(w * 0.67f, h * 0.50f)
            lineTo(w * 0.41f, h * 0.66f)
            close()
        }
        drawPath(play, Color.White)
    }
}

@Composable
private fun ZohoLogo(id: String, modifier: Modifier) {
    val label = when {
        id.contains("mail") -> "ZM"
        id.contains("crm") -> "ZC"
        id.contains("cal") -> "CA"
        id.contains("drive") -> "WD"
        id.contains("books") -> "ZB"
        id.contains("proj") -> "ZP"
        id.contains("desk") -> "ZD"
        else -> "ZO"
    }
    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.matchParentSize()) {
            val w = size.width; val h = size.height
            val gap = w * 0.06f
            val bw = (w - gap) / 2f; val bh = (h - gap) / 2f
            drawRoundRect(Color(0xFFE42527), Offset(0f, 0f), Size(bw, bh), CornerRadius(6f, 6f))
            drawRoundRect(Color(0xFF089949), Offset(bw + gap, 0f), Size(bw, bh), CornerRadius(6f, 6f))
            drawRoundRect(Color(0xFF226DB4), Offset(0f, bh + gap), Size(bw, bh), CornerRadius(6f, 6f))
            drawRoundRect(Color(0xFFF9B21D), Offset(bw + gap, bh + gap), Size(bw, bh), CornerRadius(6f, 6f))
        }
        Text(
            text = label,
            color = Color.White,
            fontSize = 9.sp,
            fontWeight = FontWeight.ExtraBold,
            letterSpacing = (-0.3).sp
        )
    }
}

@Composable
private fun HuggingFaceLogo(modifier: Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width; val h = size.height
        drawCircle(Color(0xFFFFD21E), radius = w * 0.44f, center = Offset(w * 0.5f, h * 0.48f))
        drawCircle(Color(0xFF2A2A2A), radius = w * 0.06f, center = Offset(w * 0.36f, h * 0.40f))
        drawCircle(Color(0xFF2A2A2A), radius = w * 0.06f, center = Offset(w * 0.64f, h * 0.40f))
        drawArc(
            color = Color(0xFF2A2A2A),
            startAngle = 20f,
            sweepAngle = 140f,
            useCenter = false,
            topLeft = Offset(w * 0.32f, h * 0.45f),
            size = Size(w * 0.36f, h * 0.24f),
            style = Stroke(width = w * 0.065f, cap = StrokeCap.Round)
        )
    }
}

@Composable
private fun GitHubLogo(modifier: Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width; val h = size.height
        drawCircle(Color.White, radius = w * 0.44f, center = Offset(w * 0.5f, h * 0.50f))
        // Simplified crisp octocat silhouette
        drawCircle(Color(0xFF161B22), radius = w * 0.25f, center = Offset(w * 0.5f, h * 0.50f))
        // Ears
        val leftEar = Path().apply {
            moveTo(w * 0.29f, h * 0.36f)
            lineTo(w * 0.31f, h * 0.20f)
            lineTo(w * 0.44f, h * 0.29f)
            close()
        }
        val rightEar = Path().apply {
            moveTo(w * 0.71f, h * 0.36f)
            lineTo(w * 0.69f, h * 0.20f)
            lineTo(w * 0.56f, h * 0.29f)
            close()
        }
        drawPath(leftEar, Color(0xFF161B22))
        drawPath(rightEar, Color(0xFF161B22))
        drawRect(Color(0xFF161B22), Offset(w * 0.41f, h * 0.68f), Size(w * 0.18f, h * 0.28f))
    }
}

@Composable
private fun LinkedInLogo(size: Dp) {
    Text(
        text = "in",
        color = Color.White,
        fontSize = (size.value * 0.46f).sp,
        fontWeight = FontWeight.ExtraBold,
        letterSpacing = (-0.5).sp
    )
}

@Composable
private fun SlackLogo(modifier: Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width; val h = size.height
        val sw = w * 0.16f
        drawLine(Color(0xFF36C5F0), Offset(w * 0.16f, h * 0.36f), Offset(w * 0.46f, h * 0.36f), strokeWidth = sw, cap = StrokeCap.Round)
        drawLine(Color(0xFF2EB67D), Offset(w * 0.64f, h * 0.16f), Offset(w * 0.64f, h * 0.46f), strokeWidth = sw, cap = StrokeCap.Round)
        drawLine(Color(0xFFECB22E), Offset(w * 0.84f, h * 0.64f), Offset(w * 0.54f, h * 0.64f), strokeWidth = sw, cap = StrokeCap.Round)
        drawLine(Color(0xFFE01E5A), Offset(w * 0.36f, h * 0.84f), Offset(w * 0.36f, h * 0.54f), strokeWidth = sw, cap = StrokeCap.Round)
    }
}

@Composable
private fun NotionLogo(size: Dp) {
    Text(
        text = "N",
        color = Color(0xFF111111),
        fontSize = (size.value * 0.50f).sp,
        fontWeight = FontWeight.Black
    )
}

@Composable
private fun WebhookLogo(modifier: Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width; val h = size.height
        val bolt = Path().apply {
            moveTo(w * 0.56f, h * 0.08f)
            lineTo(w * 0.22f, h * 0.54f)
            lineTo(w * 0.48f, h * 0.54f)
            lineTo(w * 0.42f, h * 0.92f)
            lineTo(w * 0.78f, h * 0.44f)
            lineTo(w * 0.52f, h * 0.44f)
            close()
        }
        drawPath(bolt, Color(0xFF3955E6))
    }
}
