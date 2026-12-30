package com.example.core

import android.graphics.Bitmap
import android.graphics.Color
import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sqrt

data class PixelGridCell(
    val row: Int,
    val col: Int,
    val colorInt: Int,
    val hex: String,
    val r: Int,
    val g: Int,
    val b: Int,
    val brightnessPct: Int,
    val saturationPct: Int,
    val detailPct: Int,
    val label: String
)

data class PaletteSwatch(
    val colorInt: Int,
    val hex: String,
    val coveragePct: Int,
    val name: String
)

data class PixelGridAnalysis(
    val gridSize: Int,
    val widthPx: Int,
    val heightPx: Int,
    val cells: List<PixelGridCell>,
    val palette: List<PaletteSwatch>,
    val avgBrightnessPct: Int,
    val contrastPct: Int,
    val avgDetailPct: Int,
    val quickCategory: String
) {
    fun toCompactSummary(): String = buildString {
        appendLine("Pixel Grid: ${gridSize}x$gridSize (${widthPx}x${heightPx}px)")
        appendLine("Quick Type: $quickCategory · Brightness: $avgBrightnessPct% · Contrast: $contrastPct% · Detail: $avgDetailPct%")
        if (palette.isNotEmpty()) {
            appendLine("Top Colors: ${palette.joinToString(", ") { "${it.name} (${it.hex} ${it.coveragePct}%)" }}")
        }
    }.trim()
}

data class VisionObjectItem(
    val name: String,
    val region: String,
    val note: String
)

data class OcrVisionResult(
    val extractedText: String,
    val hasText: Boolean,
    val category: String,
    val confidencePct: Int,
    val languageDetected: String,
    val summary: String,
    val objects: List<VisionObjectItem>,
    val latencyMs: Long
) {
    fun toChatReport(pixel: PixelGridAnalysis?): String = buildString {
        appendLine("## OCR & Image Read")
        appendLine("**Type:** $category ($confidencePct%) · **Language:** $languageDetected")
        if (summary.isNotBlank()) appendLine("**Summary:** $summary")
        if (pixel != null) {
            appendLine()
            appendLine("### Pixel Grid Breakdown")
            appendLine(pixel.toCompactSummary())
        }
        if (objects.isNotEmpty()) {
            appendLine()
            appendLine("### Detected Elements")
            objects.forEach { o ->
                val notePart = if (o.note.isNotBlank()) " — ${o.note}" else ""
                appendLine("- **${o.name}** (${o.region})$notePart")
            }
        }
        if (hasText && extractedText.isNotBlank()) {
            appendLine()
            appendLine("### Extracted Text (OCR)")
            appendLine(extractedText)
        } else {
            appendLine()
            appendLine("### Extracted Text (OCR)")
            appendLine("No readable text detected in this image.")
        }
    }.trim()
}

/**
 * Low-memory hybrid Vision engine:
 * 1) Real offline on-device Pixel-Grid analyzer (splits image into NxN cells, RGB/brightness/edge density, palette, quick type).
 * 2) Real Firebase AI Logic (`gemini-3.5-flash-lite`) OCR + semantic object/category classification
 *    with deterministic temperature=0.0, larger token budget, safe JSON recovery, AND automatic
 *    plain-text verbatim OCR fallback so dense docs/receipts/Devanagari text never fail.
 */
class AuraVisionOcrEngine {

    companion object {
        private const val TAG = "AuraVisionOcr"
        private const val TIMEOUT_MS = 45_000L
        private const val FALLBACK_TIMEOUT_MS = 35_000L
    }

    private val ocrModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                maxOutputTokens = 6144
                temperature = 0.0f
                thinkingConfig = thinkingConfig {
                    thinkingLevel = ThinkingLevel.LOW
                }
            },
            systemInstruction = content {
                text(
                    "You are Aura's precision OCR & Handwriting Transcription kernel. " +
                        "Carefully decipher ALL visible printed AND handwritten text verbatim — including cursive handwriting, " +
                        "ballpoint/pencil strokes on ruled or blank notebook pages, crossed-out words (ignore crossed-out text or mark ~~struck~~), " +
                        "math equations/fractions/superscripts/subscripts, arrows, margins, tables, English, Hindi/Devanagari, and Hinglish. " +
                        "Even if handwriting is messy, tilted, shadowed, or low-contrast, read carefully line-by-line before writing [?]. " +
                        "Never skip small print, never summarize inside extracted_text, and never invent words. " +
                        "Return ONLY valid strict JSON with properly escaped newlines (\\n) and quotes (\\\")."
                )
            }
        )
    }

    private val plainOcrFallbackModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = generationConfig {
                maxOutputTokens = 6144
                temperature = 0.0f
                thinkingConfig = thinkingConfig {
                    thinkingLevel = ThinkingLevel.LOW
                }
            },
            systemInstruction = content {
                text(
                    "You are a verbatim OCR & handwriting transcriber. Carefully read printed AND handwritten notebook text " +
                        "(cursive, pencil, Hindi/Devanagari, English, Hinglish, math symbols, equations). " +
                        "Output ONLY the exact visible text preserving line breaks and formulas. Do not add commentary or markdown fences. " +
                        "If there is truly no readable text, reply with exactly: [NO_TEXT]"
                )
            }
        )
    }

    suspend fun analyzePixelGrid(
        bitmap: Bitmap,
        gridSize: Int = 6
    ): PixelGridAnalysis = withContext(Dispatchers.Default) {
        if (bitmap.isRecycled) {
            return@withContext PixelGridAnalysis(
                gridSize = gridSize.coerceIn(2, 10),
                widthPx = 0,
                heightPx = 0,
                cells = emptyList(),
                palette = emptyList(),
                avgBrightnessPct = 0,
                contrastPct = 0,
                avgDetailPct = 0,
                quickCategory = "Image unavailable"
            )
        }
        val safeBitmap = AuraRuntimePool.ensureSoftwareBitmap(bitmap, preferRgb565 = false)
        try {
            val safeGrid = gridSize.coerceIn(2, 10)
            val w = safeBitmap.width.coerceAtLeast(1)
            val h = safeBitmap.height.coerceAtLeast(1)
            val cellW = (w.toFloat() / safeGrid).coerceAtLeast(1f)
            val cellH = (h.toFloat() / safeGrid).coerceAtLeast(1f)

            val cells = ArrayList<PixelGridCell>(safeGrid * safeGrid)
            val bucketCounts = HashMap<Int, Long>()
            var totalLumSum = 0.0
            var totalLumSqSum = 0.0
            var totalSamples = 0L
            var totalDetailSum = 0.0
            var whiteCells = 0
            var darkCells = 0
            var highDetailCells = 0
            var vibrantCells = 0
            val hsv = FloatArray(3)

            // Subsample stride keeps analysis fast even on 2048px high-res OCR images
            val stride = (maxOf(w, h) / 140).coerceAtLeast(1)

            for (r in 0 until safeGrid) {
                val yStart = (r * cellH).toInt().coerceIn(0, h - 1)
                val yEnd = (((r + 1) * cellH).toInt()).coerceIn(yStart + 1, h)
                for (c in 0 until safeGrid) {
                    val xStart = (c * cellW).toInt().coerceIn(0, w - 1)
                    val xEnd = (((c + 1) * cellW).toInt()).coerceIn(xStart + 1, w)

                    var rSum = 0L
                    var gSum = 0L
                    var bSum = 0L
                    var lumSum = 0.0
                    var satSum = 0.0
                    var edgeSum = 0.0
                    var edgeCount = 0L
                    var count = 0L

                    var y = yStart
                    while (y < yEnd) {
                        var prevLum = -1.0
                        var x = xStart
                        while (x < xEnd) {
                            val px = safeBitmap.getPixel(x, y)
                            val pr = Color.red(px)
                            val pg = Color.green(px)
                            val pb = Color.blue(px)
                            val lum = 0.299 * pr + 0.587 * pg + 0.114 * pb
                            Color.RGBToHSV(pr, pg, pb, hsv)

                            rSum += pr
                            gSum += pg
                            bSum += pb
                            lumSum += lum
                            satSum += hsv[1]
                            count++

                            totalLumSum += lum
                            totalLumSqSum += lum * lum
                            totalSamples++

                            if (prevLum >= 0.0) {
                                edgeSum += abs(lum - prevLum)
                                edgeCount++
                            }
                            prevLum = lum

                            val qKey = ((pr / 32) shl 8) or ((pg / 32) shl 4) or (pb / 32)
                            bucketCounts[qKey] = (bucketCounts[qKey] ?: 0L) + 1L

                            x += stride
                        }
                        y += stride
                    }

                    if (count == 0L) continue
                    val avgR = (rSum / count).toInt().coerceIn(0, 255)
                    val avgG = (gSum / count).toInt().coerceIn(0, 255)
                    val avgB = (bSum / count).toInt().coerceIn(0, 255)
                    val colorInt = Color.rgb(avgR, avgG, avgB)
                    val hex = String.format("#%02X%02X%02X", avgR, avgG, avgB)
                    val brightnessPct = ((lumSum / count) / 255.0 * 100.0).roundToInt().coerceIn(0, 100)
                    val saturationPct = ((satSum / count) * 100.0).roundToInt().coerceIn(0, 100)
                    val avgEdge = if (edgeCount > 0L) edgeSum / edgeCount else 0.0
                    val detailPct = (avgEdge / 65.0 * 100.0).roundToInt().coerceIn(0, 100)

                    totalDetailSum += detailPct
                    if (brightnessPct >= 78 && saturationPct <= 22) whiteCells++
                    if (brightnessPct <= 24) darkCells++
                    if (detailPct >= 38) highDetailCells++
                    if (saturationPct >= 45) vibrantCells++

                    val label = classifyPixelCell(avgR, avgG, avgB, brightnessPct, saturationPct, detailPct)
                    cells += PixelGridCell(
                        row = r,
                        col = c,
                        colorInt = colorInt,
                        hex = hex,
                        r = avgR,
                        g = avgG,
                        b = avgB,
                        brightnessPct = brightnessPct,
                        saturationPct = saturationPct,
                        detailPct = detailPct,
                        label = label
                    )
                }
            }

            val meanLum = if (totalSamples > 0L) totalLumSum / totalSamples else 128.0
            val variance = if (totalSamples > 0L) (totalLumSqSum / totalSamples) - (meanLum * meanLum) else 0.0
            val stdLum = sqrt(variance.coerceAtLeast(0.0))
            val avgBrightnessPct = (meanLum / 255.0 * 100.0).roundToInt().coerceIn(0, 100)
            val contrastPct = (stdLum / 90.0 * 100.0).roundToInt().coerceIn(0, 100)
            val avgDetailPct = if (cells.isNotEmpty()) (totalDetailSum / cells.size).roundToInt().coerceIn(0, 100) else 0

            val palette = bucketCounts.entries
                .sortedByDescending { it.value }
                .take(5)
                .map { (qKey, cnt) ->
                    val br = (((qKey shr 8) and 0xF) * 32 + 16).coerceIn(0, 255)
                    val bg = (((qKey shr 4) and 0xF) * 32 + 16).coerceIn(0, 255)
                    val bb = ((qKey and 0xF) * 32 + 16).coerceIn(0, 255)
                    val pct = if (totalSamples > 0L) (cnt * 100.0 / totalSamples).roundToInt().coerceAtLeast(1) else 0
                    PaletteSwatch(
                        colorInt = Color.rgb(br, bg, bb),
                        hex = String.format("#%02X%02X%02X", br, bg, bb),
                        coveragePct = pct,
                        name = colorNameFor(br, bg, bb)
                    )
                }

            val nCells = cells.size.coerceAtLeast(1)
            val whiteRatio = whiteCells.toFloat() / nCells
            val darkRatio = darkCells.toFloat() / nCells
            val detailRatio = highDetailCells.toFloat() / nCells
            val vibrantRatio = vibrantCells.toFloat() / nCells

            val quickCategory = when {
                whiteRatio >= 0.42f && detailRatio >= 0.16f -> "Document / Notes / Light UI"
                darkRatio >= 0.48f && detailRatio >= 0.14f -> "Dark Screenshot / UI"
                whiteRatio >= 0.65f -> "Light / Minimal Graphic"
                darkRatio >= 0.62f -> "Low-Light / Night Scene"
                vibrantRatio >= 0.45f -> "Vibrant Photo / Artwork"
                avgDetailPct >= 36 -> "Detailed Scene / Text Heavy"
                else -> "Balanced Photo"
            }

            PixelGridAnalysis(
                gridSize = safeGrid,
                widthPx = w,
                heightPx = h,
                cells = cells,
                palette = palette,
                avgBrightnessPct = avgBrightnessPct,
                contrastPct = contrastPct,
                avgDetailPct = avgDetailPct,
                quickCategory = quickCategory
            )
        } finally {
            if (safeBitmap !== bitmap && !safeBitmap.isRecycled) {
                safeBitmap.recycle()
            }
        }
    }

    suspend fun runOcrAndClassify(
        bitmap: Bitmap,
        pixelAnalysis: PixelGridAnalysis?
    ): Result<OcrVisionResult> = try {
        if (bitmap.isRecycled) {
            return Result.failure(IllegalStateException("Image was closed before OCR finished. Please pick it again."))
        }
        val started = System.currentTimeMillis()
        val pixelHint = pixelAnalysis?.toCompactSummary().orEmpty()
        val prompt = """
            Perform high-accuracy verbatim OCR and region classification on this image.
            On-device telemetry:
            $pixelHint

            Return STRICT JSON with this exact schema:
            {
              "has_text": true,
              "extracted_text": "EVERY visible word, number, symbol, and line break verbatim (empty string only if zero text)",
              "category": "Short label (Receipt, Notes, Screenshot, Document, Photo, Product, Food, Chart, Meme, Card)",
              "confidence_pct": 92,
              "language_detected": "English / Hindi / Hinglish / Mixed / None",
              "summary": "1-2 short sentences describing what this image shows",
              "objects": [
                {"name": "Element name", "region": "Top-Left|Top|Center|Bottom|Background|Full", "note": "short detail"}
              ]
            }
            Rules:
            - Transcribe text TOP-TO-BOTTOM, LEFT-TO-RIGHT (preserve table rows with `|` and line-by-line notebook formatting).
            - For handwritten notes: carefully inspect each letter, math symbol (+, -, ×, ÷, =, ^, √, fractions), and Hindi matra. Do NOT return empty text just because writing is messy or faint!
            - Escape newlines as \n and quotes as \" inside extracted_text.
            - Only use [?] for truly illegible words after careful inspection.
            - List 2 to 6 most important visible objects/regions.
        """.trimIndent()

        val safeBitmap = AuraRuntimePool.ensureSoftwareBitmap(bitmap, preferRgb565 = false)
        // Scale down only if absurdly huge; keep up to 2048px for sharp small-text OCR
        val uploadBitmap = ensureOcrUploadBitmap(safeBitmap)
        try {
            val raw = runCatching {
                withTimeout(TIMEOUT_MS) {
                    ocrModel.generateContent(
                        content {
                            image(uploadBitmap)
                            text(prompt)
                        }
                    ).text.orEmpty()
                }
            }.getOrElse { firstErr ->
                if (firstErr is CancellationException) throw firstErr
                Log.w(TAG, "Primary JSON OCR failed (${firstErr.message}); trying plain-text fallback")
                return runPlainTextOcrFallback(uploadBitmap, pixelAnalysis, started)
            }

            val parsed = parseStructuredOcrJson(raw, pixelAnalysis, System.currentTimeMillis() - started)
            if (parsed != null) {
                Result.success(parsed)
            } else {
                Log.w(TAG, "Structured OCR JSON parse failed; running plain-text OCR fallback")
                runPlainTextOcrFallback(uploadBitmap, pixelAnalysis, started)
            }
        } finally {
            if (uploadBitmap !== safeBitmap && uploadBitmap !== bitmap && !uploadBitmap.isRecycled) {
                uploadBitmap.recycle()
            }
            if (safeBitmap !== bitmap && !safeBitmap.isRecycled) {
                safeBitmap.recycle()
            }
        }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.w(TAG, "OCR & classify failed", e)
        Result.failure(e)
    }

    private suspend fun runPlainTextOcrFallback(
        bitmap: Bitmap,
        pixelAnalysis: PixelGridAnalysis?,
        started: Long
    ): Result<OcrVisionResult> {
        return try {
            val text = withTimeout(FALLBACK_TIMEOUT_MS) {
                plainOcrFallbackModel.generateContent(
                    content {
                        image(bitmap)
                        text("Transcribe ALL visible text in this image accurately, preserving line breaks. Reply [NO_TEXT] if there is no text.")
                    }
                ).text.orEmpty().trim()
            }
            val cleaned = text.removePrefix("```").removeSuffix("```").trim()
            val noText = cleaned.equals("[NO_TEXT]", ignoreCase = true) || cleaned.isBlank()
            val finalText = if (noText) "" else cleaned
            Result.success(
                OcrVisionResult(
                    extractedText = finalText,
                    hasText = !noText,
                    category = pixelAnalysis?.quickCategory ?: if (noText) "Image" else "Document / Text",
                    confidencePct = if (noText) 70 else 86,
                    languageDetected = detectScriptQuick(finalText),
                    summary = if (noText) "No readable text detected in this image." else "Text extracted via verbatim fallback OCR pass.",
                    objects = emptyList(),
                    latencyMs = System.currentTimeMillis() - started
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun ensureOcrUploadBitmap(src: Bitmap): Bitmap {
        val maxSide = maxOf(src.width, src.height)
        if (maxSide <= 2048) return src
        val scale = 2048f / maxSide.toFloat()
        val w = (src.width * scale).roundToInt().coerceAtLeast(1)
        val h = (src.height * scale).roundToInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(src, w, h, true)
    }

    private fun parseStructuredOcrJson(
        raw: String,
        pixelAnalysis: PixelGridAnalysis?,
        latencyMs: Long
    ): OcrVisionResult? {
        val cleaned = raw.trim()
            .removePrefix("```json")
            .removePrefix("```")
            .removeSuffix("```")
            .trim()
        val s = cleaned.indexOf('{')
        val e = cleaned.lastIndexOf('}')
        if (s < 0 || e <= s) return null
        val jsonSlice = cleaned.substring(s, e + 1)

        val obj = runCatching { JSONObject(jsonSlice) }.getOrNull() ?: return null
        val objArr = obj.optJSONArray("objects") ?: JSONArray()
        val objects = buildList {
            for (i in 0 until minOf(objArr.length(), 8)) {
                val item = objArr.optJSONObject(i) ?: continue
                val name = item.optString("name").trim()
                if (name.isNotBlank()) {
                    add(
                        VisionObjectItem(
                            name = name,
                            region = item.optString("region", "Center").trim(),
                            note = item.optString("note").trim()
                        )
                    )
                }
            }
        }

        val extracted = obj.optString("extracted_text").trim()
        val hasText = extracted.isNotBlank() && obj.optBoolean("has_text", true)
        return OcrVisionResult(
            extractedText = if (hasText) extracted else "",
            hasText = hasText,
            category = obj.optString("category", pixelAnalysis?.quickCategory ?: "Image").trim(),
            confidencePct = obj.optInt("confidence_pct", 84).coerceIn(1, 100),
            languageDetected = obj.optString("language_detected", detectScriptQuick(extracted)).trim(),
            summary = obj.optString("summary").trim(),
            objects = objects,
            latencyMs = latencyMs
        )
    }

    private fun detectScriptQuick(text: String): String {
        if (text.isBlank()) return "None"
        val hasDevanagari = text.any { it in '\u0900'..'\u097F' }
        val hasLatin = text.any { it in 'a'..'z' || it in 'A'..'Z' }
        return when {
            hasDevanagari && hasLatin -> "Mixed (Hindi/English)"
            hasDevanagari -> "Hindi"
            hasLatin -> "English"
            else -> "Mixed"
        }
    }

    private fun classifyPixelCell(
        r: Int,
        g: Int,
        b: Int,
        brightnessPct: Int,
        saturationPct: Int,
        detailPct: Int
    ): String = when {
        detailPct >= 46 && saturationPct <= 35 -> "Text / Edge Detail"
        brightnessPct >= 82 && saturationPct <= 18 -> "Bright / Paper"
        brightnessPct <= 22 -> "Dark / Shadow"
        saturationPct <= 16 -> "Neutral / Surface"
        else -> {
            val hue = FloatArray(3).also { Color.RGBToHSV(r, g, b, it) }[0]
            when {
                hue in 15f..42f && brightnessPct in 35..85 && saturationPct in 18..68 -> "Warm / Skin Tone"
                hue in 185f..250f -> "Cool / Sky / Blue"
                hue in 75f..165f -> "Nature / Green"
                hue in 35f..74f -> "Yellow / Highlight"
                hue in 251f..325f -> "Purple / Accent"
                else -> "Warm / Red-Orange"
            }
        }
    }

    private fun colorNameFor(r: Int, g: Int, b: Int): String {
        val hsv = FloatArray(3)
        Color.RGBToHSV(r, g, b, hsv)
        val hue = hsv[0]
        val sat = hsv[1]
        val v = hsv[2]
        return when {
            v < 0.2f -> "Black"
            v > 0.86f && sat < 0.16f -> "White"
            sat < 0.16f -> "Gray"
            hue < 18f || hue >= 340f -> "Red"
            hue < 42f -> "Orange"
            hue < 70f -> "Yellow"
            hue < 165f -> "Green"
            hue < 198f -> "Cyan"
            hue < 252f -> "Blue"
            hue < 292f -> "Purple"
            else -> "Pink"
        }
    }
}
