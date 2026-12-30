package com.example.ui.screens

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.hardware.display.DisplayManager
import android.view.Display
import android.view.Surface
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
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
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.AuraTab
import com.example.ui.components.AuraIcons
import com.example.ui.theme.AuraThemeTokens
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

data class SpatialNode(
    val id: String,
    val title: String,
    val subtitle: String,
    val targetTab: AuraTab?,
    val baseX: Float,
    val baseY: Float,
    val baseZ: Float,
    val accent: Color
)

private data class ProjectedNode(
    val node: SpatialNode,
    val screenX: Float,
    val screenY: Float,
    val depth: Float,
    val scale: Float,
    val cardW: Float,
    val cardH: Float
)

/**
 * Interactive 3D Spatial Workspace powered by real hardware motion parallax
 * (Rotation Vector / Accelerometer via SensorManager with DisplayManager rotation
 * remapping) and touch orbit/zoom gestures. Pure Jetpack Compose Canvas with
 * perspective depth-sorted floating Aura module nodes.
 */
@Composable
fun SpatialWorkspaceView(
    threadsCount: Int,
    filesCount: Int,
    skillsCount: Int,
    connectorsConnectedCount: Int,
    vaultEntryCount: Int,
    onLaunchTab: (AuraTab) -> Unit,
    onJumpToVault: () -> Unit,
    modifier: Modifier = Modifier
) {
    val sem = AuraThemeTokens.semantic
    val context = LocalContext.current
    val primary = MaterialTheme.colorScheme.primary
    val textMeasurer = rememberTextMeasurer()
    val labelStyle = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
    val subStyle = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp)

    val nodes = remember(threadsCount, filesCount, skillsCount, connectorsConnectedCount, vaultEntryCount, primary, sem) {
        val radius = 155f
        listOf(
            SpatialNode("chat", "Chat", "$threadsCount threads", AuraTab.CHAT, 0f, -15f, 0f, primary),
            SpatialNode("skills", "Skills", "$skillsCount playbooks", AuraTab.SKILLS, radius * cos(0.2f), -70f, radius * sin(0.2f), sem.accentCyan),
            SpatialNode("tools", "105B Tools", "Live suite", AuraTab.SARVAM_TOOLS, radius * cos(1.1f), 55f, radius * sin(1.1f), sem.sageInk),
            SpatialNode("connect", "Connectors", "$connectorsConnectedCount OAuth", AuraTab.CONNECTORS, radius * cos(2.0f), -65f, radius * sin(2.0f), sem.ochreInk),
            SpatialNode("terminal", "Terminal", "Aura / Kali", AuraTab.TERMINAL, radius * cos(2.9f), 60f, radius * sin(2.9f), sem.terracottaInk),
            SpatialNode("files", "Exports", "$filesCount items", AuraTab.FILES, radius * cos(3.8f), -55f, radius * sin(3.8f), primary),
            SpatialNode("shield", "Shield", "Zero-Know.", AuraTab.SHIELD, radius * cos(4.7f), 65f, radius * sin(4.7f), sem.sageInk),
            SpatialNode("vault", "Vault", "$vaultEntryCount secrets", null, radius * cos(5.55f), -10f, radius * sin(5.55f), sem.accentCyan)
        )
    }

    var yawDeg by remember { mutableFloatStateOf(22f) }
    var pitchDeg by remember { mutableFloatStateOf(-12f) }
    var zoom by remember { mutableFloatStateOf(1f) }
    var sensorTiltX by remember { mutableFloatStateOf(0f) }
    var sensorTiltY by remember { mutableFloatStateOf(0f) }
    var motionParallax by remember { mutableStateOf(true) }
    var hasSensor by remember { mutableStateOf(true) }
    var selectedNodeId by remember { mutableStateOf("chat") }
    var lastProjected by remember { mutableStateOf<List<ProjectedNode>>(emptyList()) }

    val selectedNode = nodes.firstOrNull { it.id == selectedNodeId } ?: nodes.first()

    // Real hardware motion parallax using DisplayManager rotation remapping
    DisposableEffect(context, motionParallax) {
        if (!motionParallax) {
            sensorTiltX = 0f
            sensorTiltY = 0f
            return@DisposableEffect onDispose {}
        }
        val sm = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        val displayManager = context.getSystemService(DisplayManager::class.java)
        val sensor = sm?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        if (sm == null || sensor == null) {
            hasSensor = false
            return@DisposableEffect onDispose {}
        }
        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                val rot = displayManager?.getDisplay(Display.DEFAULT_DISPLAY)?.rotation ?: Surface.ROTATION_0
                val rawX = event.values.getOrElse(0) { 0f }
                val rawY = event.values.getOrElse(1) { 0f }
                val (rx, ry) = when (rot) {
                    Surface.ROTATION_90 -> -rawY to rawX
                    Surface.ROTATION_180 -> -rawX to -rawY
                    Surface.ROTATION_270 -> rawY to -rawX
                    else -> rawX to rawY
                }
                val targetYaw = (rx * 2.1f).coerceIn(-22f, 22f)
                val targetPitch = ((ry - 5f) * 1.4f).coerceIn(-16f, 16f)
                sensorTiltX = sensorTiltX * 0.85f + targetYaw * 0.15f
                sensorTiltY = sensorTiltY * 0.85f + targetPitch * 0.15f
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }
        sm.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_UI)
        onDispose { sm.unregisterListener(listener) }
    }

    val canvasSurface = MaterialTheme.colorScheme.surface
    val onSurface = MaterialTheme.colorScheme.onSurface
    val onSurfaceVar = MaterialTheme.colorScheme.onSurfaceVariant
    val hairline = sem.hairline

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Spatial Stage
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = canvasSurface.copy(alpha = 0.82f),
            border = BorderStroke(1.dp, hairline),
            modifier = Modifier
                .fillMaxWidth()
                .height(340.dp)
                .testTag("spatial_canvas_surface")
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                Canvas(
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(Unit) {
                            detectTransformGestures { _, pan, gestureZoom, _ ->
                                yawDeg += pan.x * 0.35f
                                pitchDeg = (pitchDeg + pan.y * 0.25f).coerceIn(-48f, 48f)
                                zoom = (zoom * gestureZoom).coerceIn(0.68f, 1.45f)
                            }
                        }
                        .pointerInput(nodes) {
                            detectTapGestures { offset ->
                                val hit = lastProjected
                                    .asReversed()
                                    .firstOrNull { p ->
                                        offset.x >= p.screenX - p.cardW / 2f &&
                                            offset.x <= p.screenX + p.cardW / 2f &&
                                            offset.y >= p.screenY - p.cardH / 2f &&
                                            offset.y <= p.screenY + p.cardH / 2f
                                    }
                                if (hit != null) {
                                    selectedNodeId = hit.node.id
                                }
                            }
                        }
                ) {
                    val cx = size.width / 2f
                    val cy = size.height / 2f
                    val yaw = ((yawDeg + sensorTiltX) * PI / 180.0).toFloat()
                    val pitch = ((pitchDeg + sensorTiltY) * PI / 180.0).toFloat()
                    val cosY = cos(yaw); val sinY = sin(yaw)
                    val cosX = cos(pitch); val sinX = sin(pitch)
                    val focal = 560f * zoom

                    // Subtle spatial depth aura
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(primary.copy(alpha = 0.14f), Color.Transparent),
                            center = Offset(cx, cy),
                            radius = size.minDimension * 0.62f
                        ),
                        radius = size.minDimension * 0.62f,
                        center = Offset(cx, cy)
                    )

                    // Orbital reference rings
                    val dash = PathEffect.dashPathEffect(floatArrayOf(8f, 8f))
                    drawOval(
                        color = hairline.copy(alpha = 0.7f),
                        topLeft = Offset(cx - 175f * zoom, cy - 68f * zoom),
                        size = Size(350f * zoom, 136f * zoom),
                        style = Stroke(width = 1.2f, pathEffect = dash)
                    )
                    drawOval(
                        color = primary.copy(alpha = 0.16f),
                        topLeft = Offset(cx - 115f * zoom, cy - 42f * zoom),
                        size = Size(230f * zoom, 84f * zoom),
                        style = Stroke(width = 1f)
                    )

                    // Project all nodes into 2D perspective
                    val projected = nodes.map { node ->
                        val x1 = node.baseX * cosY - node.baseZ * sinY
                        val z1 = node.baseX * sinY + node.baseZ * cosY
                        val y2 = node.baseY * cosX - z1 * sinX
                        val z2 = node.baseY * sinX + z1 * cosX
                        val depth = (focal + z2 + 260f).coerceAtLeast(180f)
                        val scale = (focal / depth).coerceIn(0.62f, 1.32f)
                        val sx = cx + x1 * scale
                        val sy = cy + y2 * scale
                        ProjectedNode(
                            node = node,
                            screenX = sx,
                            screenY = sy,
                            depth = z2,
                            scale = scale,
                            cardW = 104f * scale * zoom.coerceIn(0.85f, 1.15f),
                            cardH = 48f * scale * zoom.coerceIn(0.85f, 1.15f)
                        )
                    }.sortedBy { it.depth }

                    lastProjected = projected

                    // Constellation connection lines from center hub to satellites
                    val hub = projected.firstOrNull { it.node.id == "chat" }
                    if (hub != null) {
                        projected.forEach { p ->
                            if (p.node.id != "chat") {
                                val distAlpha = ((p.scale - 0.55f) * 0.5f).coerceIn(0.12f, 0.42f)
                                drawLine(
                                    color = if (p.node.id == selectedNodeId) p.node.accent.copy(alpha = 0.72f)
                                    else onSurfaceVar.copy(alpha = distAlpha * 0.5f),
                                    start = Offset(hub.screenX, hub.screenY),
                                    end = Offset(p.screenX, p.screenY),
                                    strokeWidth = if (p.node.id == selectedNodeId) 2.2f else 1f
                                )
                            }
                        }
                    }

                    // Draw depth-sorted floating glass cards
                    projected.forEach { p ->
                        val isSel = p.node.id == selectedNodeId
                        val alpha = ((p.scale - 0.45f) * 1.1f).coerceIn(0.45f, 1f)
                        val left = p.screenX - p.cardW / 2f
                        val top = p.screenY - p.cardH / 2f
                        val cr = CornerRadius(14f * p.scale, 14f * p.scale)

                        if (isSel) {
                            drawRoundRect(
                                color = p.node.accent.copy(alpha = 0.22f),
                                topLeft = Offset(left - 4f, top - 4f),
                                size = Size(p.cardW + 8f, p.cardH + 8f),
                                cornerRadius = CornerRadius(18f * p.scale, 18f * p.scale)
                            )
                        }
                        drawRoundRect(
                            color = canvasSurface.copy(alpha = (0.90f * alpha).coerceIn(0.48f, 0.96f)),
                            topLeft = Offset(left, top),
                            size = Size(p.cardW, p.cardH),
                            cornerRadius = cr
                        )
                        drawRoundRect(
                            color = if (isSel) p.node.accent else hairline.copy(alpha = alpha),
                            topLeft = Offset(left, top),
                            size = Size(p.cardW, p.cardH),
                            cornerRadius = cr,
                            style = Stroke(width = if (isSel) 2.4f else 1.2f)
                        )
                        // Small glowing node dot
                        drawCircle(
                            color = p.node.accent.copy(alpha = alpha),
                            radius = 4f * p.scale,
                            center = Offset(left + 13f * p.scale, p.screenY - 5f * p.scale)
                        )
                        val titleLayout = textMeasurer.measure(
                            text = p.node.title,
                            style = labelStyle.copy(
                                fontSize = (11.5f * p.scale).coerceIn(8.5f, 14f).sp,
                                color = onSurface.copy(alpha = alpha)
                            )
                        )
                        drawText(
                            textLayoutResult = titleLayout,
                            topLeft = Offset(
                                x = left + 22f * p.scale,
                                y = p.screenY - 14f * p.scale
                            )
                        )
                        val subLayout = textMeasurer.measure(
                            text = p.node.subtitle,
                            style = subStyle.copy(
                                fontSize = (8.8f * p.scale).coerceIn(6.8f, 11f).sp,
                                color = onSurfaceVar.copy(alpha = alpha * 0.85f)
                            )
                        )
                        drawText(
                            textLayoutResult = subLayout,
                            topLeft = Offset(
                                x = left + 22f * p.scale,
                                y = p.screenY + 3f * p.scale
                            )
                        )
                    }
                }

                // Minimal corner controls overlay
                Row(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = canvasSurface.copy(alpha = 0.86f),
                        border = BorderStroke(1.dp, hairline)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(if (motionParallax && hasSensor) sem.sageInk else onSurfaceVar)
                            )
                            Text(
                                text = if (!hasSensor) "Touch Orbit" else if (motionParallax) "Tilt + Touch 3D" else "Locked Touch",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium)
                            )
                        }
                    }
                }

                Text(
                    text = "Drag to orbit · Pinch to zoom · Tap node",
                    style = MaterialTheme.typography.labelSmall,
                    color = onSurfaceVar.copy(alpha = 0.72f),
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 10.dp)
                )
            }
        }

        // Control pills
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(
                onClick = { motionParallax = !motionParallax },
                enabled = hasSensor,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
            ) {
                Text(if (motionParallax) "Pause Tilt" else "Enable Tilt")
            }
            OutlinedButton(
                onClick = {
                    yawDeg = 22f
                    pitchDeg = -12f
                    zoom = 1f
                },
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
            ) {
                Icon(AuraIcons.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Reset View")
            }
        }

        // Selected Node Detail & Launch Card
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = canvasSurface.copy(alpha = 0.94f),
            border = BorderStroke(1.dp, selectedNode.accent.copy(alpha = 0.35f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(12.dp)
                        .clip(CircleShape)
                        .background(selectedNode.accent)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = selectedNode.title,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
                    )
                    Text(
                        text = selectedNode.subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = onSurfaceVar
                    )
                }
                Button(
                    onClick = {
                        val tab = selectedNode.targetTab
                        if (tab != null) onLaunchTab(tab) else onJumpToVault()
                    },
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = onSurface,
                        contentColor = canvasSurface
                    ),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("spatial_launch_button")
                ) {
                    Text("Open")
                    Spacer(Modifier.width(4.dp))
                    Icon(AuraIcons.ArrowUpRight, contentDescription = null, modifier = Modifier.size(15.dp))
                }
            }
        }
    }
}
