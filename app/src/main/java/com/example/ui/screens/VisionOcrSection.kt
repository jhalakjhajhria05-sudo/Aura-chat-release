package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import java.io.File
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DocumentScanner
import androidx.compose.material.icons.outlined.GridOn
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.AuraRuntimePool
import com.example.core.AuraVisionOcrEngine
import com.example.core.OcrVisionResult
import com.example.core.PixelGridAnalysis
import com.example.core.PixelGridCell
import com.example.ui.components.SkyGlassCard
import com.example.ui.theme.AuraThemeTokens
import com.example.ui.theme.MonoFontFamily
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun VisionOcrSection(
    onSendToChat: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()
    val sem = AuraThemeTokens.semantic
    val primary = MaterialTheme.colorScheme.primary
    val engine = remember { AuraVisionOcrEngine() }

    var pickedUri by remember { mutableStateOf<Uri?>(null) }
    var previewBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var gridSize by remember { mutableIntStateOf(6) }
    var showGridOverlay by remember { mutableStateOf(true) }
    var pixelAnalysis by remember { mutableStateOf<PixelGridAnalysis?>(null) }
    var selectedCell by remember { mutableStateOf<PixelGridCell?>(null) }
    var ocrResult by remember { mutableStateOf<OcrVisionResult?>(null) }
    var isDecoding by remember { mutableStateOf(false) }
    var isRunningAi by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    // Keep RAM clean on 4GB devices when leaving OCR & Pixels
    DisposableEffect(Unit) {
        onDispose {
            previewBitmap = null
        }
    }

    var pendingCameraUri by remember { mutableStateOf<Uri?>(null) }

    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { saved ->
        if (saved && pendingCameraUri != null) {
            pickedUri = pendingCameraUri
            ocrResult = null
            selectedCell = null
            errorMessage = null
        }
        pendingCameraUri = null
    }

    fun launchCameraScan() {
        runCatching {
            val dir = File(context.cacheDir, "camera_captures").apply { mkdirs() }
            val photoFile = File(dir, "ocr_${System.currentTimeMillis()}.jpg")
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", photoFile)
            pendingCameraUri = uri
            cameraLauncher.launch(uri)
        }.onFailure {
            errorMessage = "Could not open camera: ${it.localizedMessage ?: "error"}"
        }
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) launchCameraScan()
        else errorMessage = "Camera permission is needed to scan documents directly."
    }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            pickedUri = uri
            ocrResult = null
            selectedCell = null
            errorMessage = null
        }
    }

    // Decode at crisp 2048px max dimension so small receipt/notes/Hindi text stays sharp for OCR
    LaunchedEffect(pickedUri) {
        val uri = pickedUri ?: return@LaunchedEffect
        isDecoding = true
        errorMessage = null
        val bmp = withContext(Dispatchers.IO) {
            val decoded = AuraRuntimePool.decodeSampledBitmapFromUri(
                context = context,
                uri = uri,
                maxDimensionPx = 2048,
                useRgb565 = false
            ) ?: return@withContext null
            val rotation = runCatching {
                context.contentResolver.openInputStream(uri)?.use { stream ->
                    when (android.media.ExifInterface(stream).getAttributeInt(
                        android.media.ExifInterface.TAG_ORIENTATION,
                        android.media.ExifInterface.ORIENTATION_NORMAL
                    )) {
                        android.media.ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                        android.media.ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                        android.media.ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                        else -> 0f
                    }
                } ?: 0f
            }.getOrDefault(0f)
            if (rotation != 0f) {
                val matrix = android.graphics.Matrix().apply { postRotate(rotation) }
                Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, matrix, true).also {
                    if (it !== decoded) decoded.recycle()
                }
            } else {
                decoded
            }
        }
        isDecoding = false
        if (bmp == null) {
            val mime = runCatching { context.contentResolver.getType(uri) }.getOrNull()
            errorMessage = if (!mime.isNullOrBlank()) {
                "Could not open that image ($mime). Please try a JPG, PNG, WebP, or screenshot."
            } else {
                "Could not open that image. Please try another photo."
            }
            previewBitmap = null
            pixelAnalysis = null
        } else {
            previewBitmap = bmp
        }
    }

    // Recompute real on-device pixel grid whenever image or grid resolution changes
    LaunchedEffect(previewBitmap, gridSize) {
        val bmp = previewBitmap ?: return@LaunchedEffect
        val analysis = engine.analyzePixelGrid(bmp, gridSize)
        pixelAnalysis = analysis
        selectedCell = analysis.cells.firstOrNull {
            it.row == analysis.gridSize / 2 && it.col == analysis.gridSize / 2
        } ?: analysis.cells.firstOrNull()
    }

    LazyColumn(
        modifier = modifier
            .fillMaxWidth()
            .testTag("vision_ocr_section"),
        contentPadding = PaddingValues(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Intro & Pick Photo Card
        item {
            SkyGlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 22.dp) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.DocumentScanner,
                            contentDescription = "OCR & Pixel Reader",
                            tint = primary,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = "OCR & Pixel Reader",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                        )
                    }
                    Text(
                        text = "Pick any photo, bill, notes, or screenshot. Split it into a live pixel grid offline to classify colors & detail, then run OCR to read all text.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = {
                                photoPicker.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("vision_pick_image_button")
                        ) {
                            Icon(Icons.Outlined.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(if (previewBitmap == null) "Gallery" else "Change", maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = {
                                if (ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) {
                                    launchCameraScan()
                                } else {
                                    cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                                }
                            },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("vision_camera_scan_button")
                        ) {
                            Icon(Icons.Outlined.PhotoCamera, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Camera Scan", maxLines = 1)
                        }
                    }
                    if (isDecoding) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                            Text("Loading image safely…", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                    if (!errorMessage.isNullOrBlank()) {
                        Text(
                            text = errorMessage.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = sem.terracottaInk
                        )
                    }
                }
            }
        }

        val bmp = previewBitmap
        val analysis = pixelAnalysis
        if (bmp != null && analysis != null) {
            // Interactive Pixel-Grid Preview Card
            item {
                SkyGlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 22.dp) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(Icons.Outlined.GridOn, contentDescription = null, tint = primary, modifier = Modifier.size(16.dp))
                                Text(
                                    text = "Pixel Grid (${analysis.gridSize}×${analysis.gridSize})",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
                                )
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text("Overlay", style = MaterialTheme.typography.labelSmall)
                                Switch(
                                    checked = showGridOverlay,
                                    onCheckedChange = { showGridOverlay = it },
                                    modifier = Modifier.testTag("vision_grid_overlay_switch")
                                )
                            }
                        }

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            listOf(4, 6, 8).forEach { sz ->
                                FilterChip(
                                    selected = gridSize == sz,
                                    onClick = { gridSize = sz },
                                    label = { Text("${sz}×$sz") },
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("vision_grid_size_$sz")
                                )
                            }
                        }

                        val ratio = (bmp.width.toFloat() / bmp.height.coerceAtLeast(1).toFloat()).coerceIn(0.6f, 1.9f)
                        val imageBmp = remember(bmp) { bmp.asImageBitmap() }

                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(ratio)
                                .clip(RoundedCornerShape(14.dp))
                                .border(1.dp, sem.hairline, RoundedCornerShape(14.dp))
                                .pointerInput(analysis) {
                                    detectTapGestures { offset ->
                                        val col = ((offset.x / size.width.coerceAtLeast(1)) * analysis.gridSize)
                                            .toInt()
                                            .coerceIn(0, analysis.gridSize - 1)
                                        val row = ((offset.y / size.height.coerceAtLeast(1)) * analysis.gridSize)
                                            .toInt()
                                            .coerceIn(0, analysis.gridSize - 1)
                                        selectedCell = analysis.cells.firstOrNull { it.row == row && it.col == col }
                                    }
                                }
                                .testTag("vision_pixel_grid_canvas")
                        ) {
                            Image(
                                bitmap = imageBmp,
                                contentDescription = "Selected image with pixel grid",
                                contentScale = ContentScale.FillBounds,
                                modifier = Modifier.fillMaxSize()
                            )
                            if (showGridOverlay) {
                                Canvas(modifier = Modifier.fillMaxSize()) {
                                    val cw = size.width / analysis.gridSize
                                    val ch = size.height / analysis.gridSize
                                    val lineColor = Color.White.copy(alpha = 0.52f)
                                    for (i in 1 until analysis.gridSize) {
                                        drawLine(lineColor, Offset(cw * i, 0f), Offset(cw * i, size.height), strokeWidth = 1.5f)
                                        drawLine(lineColor, Offset(0f, ch * i), Offset(size.width, ch * i), strokeWidth = 1.5f)
                                    }
                                    selectedCell?.let { cell ->
                                        val topLeft = Offset(cell.col * cw, cell.row * ch)
                                        drawRect(
                                            color = Color(cell.colorInt).copy(alpha = 0.28f),
                                            topLeft = topLeft,
                                            size = Size(cw, ch)
                                        )
                                        drawRect(
                                            color = primary,
                                            topLeft = topLeft,
                                            size = Size(cw, ch),
                                            style = Stroke(width = 4.5f)
                                        )
                                    }
                                }
                            }
                        }

                        // Selected pixel cell inspector
                        selectedCell?.let { cell ->
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                                border = BorderStroke(1.dp, sem.hairline)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(32.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(Color(cell.colorInt))
                                            .border(1.dp, sem.strongBorder, RoundedCornerShape(8.dp))
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Cell (${cell.row + 1}, ${cell.col + 1}) · ${cell.label}",
                                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${cell.hex} · RGB(${cell.r}, ${cell.g}, ${cell.b}) · Bright ${cell.brightnessPct}% · Detail ${cell.detailPct}%",
                                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily, fontSize = 10.5.sp),
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }

                        // Quick offline classification stats + dominant colors
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Quick Type: ${analysis.quickCategory}",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = primary
                            )
                            Text(
                                text = "Offline · ${analysis.avgDetailPct}% detail",
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        if (analysis.palette.isNotEmpty()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(14.dp)
                                    .clip(RoundedCornerShape(7.dp))
                                    .border(1.dp, sem.hairline, RoundedCornerShape(7.dp))
                            ) {
                                analysis.palette.forEach { sw ->
                                    Box(
                                        modifier = Modifier
                                            .weight(sw.coveragePct.coerceAtLeast(1).toFloat())
                                            .fillMaxSize()
                                            .background(Color(sw.colorInt))
                                    )
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                analysis.palette.take(4).forEach { sw ->
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(8.dp)
                                                .clip(CircleShape)
                                                .background(Color(sw.colorInt))
                                        )
                                        Text(
                                            text = "${sw.name} ${sw.coveragePct}%",
                                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }

                        Button(
                            onClick = {
                                if (!isRunningAi) {
                                    isRunningAi = true
                                    errorMessage = null
                                    scope.launch {
                                        engine.runOcrAndClassify(bmp, analysis)
                                            .onSuccess { res -> ocrResult = res }
                                            .onFailure { err ->
                                                errorMessage = err.localizedMessage ?: "OCR & classification failed."
                                            }
                                        isRunningAi = false
                                    }
                                }
                            },
                            enabled = !isRunningAi,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("vision_run_ocr_button")
                        ) {
                            if (isRunningAi) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.onPrimary
                                )
                                Spacer(Modifier.width(8.dp))
                                Text("Reading Text & Classifying…")
                            } else {
                                Icon(Icons.Outlined.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Read Text (OCR) & Classify")
                            }
                        }
                    }
                }
            }
        }

        // OCR & Semantic Classification Result Card
        val res = ocrResult
        if (res != null) {
            item {
                SkyGlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 22.dp) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${res.category} (${res.confidencePct}%)",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = primary
                            )
                            Text(
                                text = "${res.languageDetected} · ${res.latencyMs}ms",
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (res.summary.isNotBlank()) {
                            Text(
                                text = res.summary,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        if (res.objects.isNotEmpty()) {
                            HorizontalDivider(color = sem.hairline)
                            Text(
                                text = "DETECTED ELEMENTS",
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            res.objects.forEach { obj ->
                                val notePart = if (obj.note.isNotBlank()) " — ${obj.note}" else ""
                                Text(
                                    text = "• ${obj.name} (${obj.region})$notePart",
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                        }
                        HorizontalDivider(color = sem.hairline)
                        Text(
                            text = "EXTRACTED TEXT (OCR)",
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                            color = sem.sageInk
                        )
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                            border = BorderStroke(1.dp, sem.hairline)
                        ) {
                            SelectionContainer {
                                Text(
                                    text = if (res.hasText && res.extractedText.isNotBlank()) {
                                        res.extractedText
                                    } else {
                                        "No readable text detected in this image."
                                    },
                                    modifier = Modifier.padding(12.dp),
                                    style = MaterialTheme.typography.bodySmall.copy(lineHeight = 18.sp),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = {
                                    clipboard.setText(
                                        AnnotatedString(
                                            if (res.hasText) res.extractedText else res.summary
                                        )
                                    )
                                },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("vision_copy_ocr_button")
                            ) {
                                Icon(Icons.Outlined.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Copy Text")
                            }
                            Button(
                                onClick = { onSendToChat(res.toChatReport(pixelAnalysis)) },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("vision_send_to_chat_button")
                            ) {
                                Icon(Icons.AutoMirrored.Outlined.Send, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Send to Chat")
                            }
                        }
                    }
                }
            }
        }
    }
}
