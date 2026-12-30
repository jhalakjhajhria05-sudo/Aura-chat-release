package com.example.core

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.net.URLEncoder
import java.util.Locale
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

data class DeckImageAsset(
    val file: File?,
    val relativePath: String,
    val widthPx: Int,
    val heightPx: Int,
    val extension: String, // "jpg" or "png"
    val caption: String = "",
    val inMemoryBytes: ByteArray? = null
) {
    val isInMemory: Boolean get() = inMemoryBytes != null

    fun exists(): Boolean = inMemoryBytes != null || (file != null && file.exists())

    fun readBytes(): ByteArray? = inMemoryBytes ?: file?.takeIf { it.exists() }?.readBytes()

    fun decodeBitmap(maxDim: Int = 1280): Bitmap? = runCatching {
        val raw = inMemoryBytes
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        if (raw != null) {
            BitmapFactory.decodeByteArray(raw, 0, raw.size, bounds)
        } else {
            val path = file?.absolutePath ?: return null
            BitmapFactory.decodeFile(path, bounds)
        }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        var sample = 1
        while (bounds.outWidth / sample > maxDim * 2 || bounds.outHeight / sample > maxDim * 2) {
            sample *= 2
        }
        val opts = BitmapFactory.Options().apply {
            inSampleSize = sample
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        val decoded = if (raw != null) BitmapFactory.decodeByteArray(raw, 0, raw.size, opts)
        else BitmapFactory.decodeFile(file!!.absolutePath, opts)
        decoded ?: return@runCatching null
        val rotation = runCatching {
            val exif = if (raw != null) ExifInterface(raw.inputStream())
            else ExifInterface(file!!.absolutePath)
            when (exif.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
                ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                else -> 0f
            }
        }.getOrDefault(0f)
        if (rotation != 0f) {
            val matrix = Matrix().apply { postRotate(rotation) }
            Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, matrix, true).also {
                if (it !== decoded) decoded.recycle()
            }
        } else {
            decoded
        }
    }.getOrNull()
}

/**
 * Real media helper for PPTX & PDF creation.
 * Supports:
 *  - Zero-permission user-selected gallery photos / screenshots (via Android Photo Picker URIs)
 *  - Workspace image files (PNG/JPG/WebP)
 *  - Live web image search & DIRECT IN-MEMORY embedding via Wikimedia Commons API + DuckDuckGo Image JSON fallback
 *    (Zero files saved to the user's storage or workspace when embedding web images into PDF/PPTX!)
 * Respects Air-Gap Kill Switch and records outbound fetches inside EgressAuditEngine.
 */
object DeckMediaManager {
    private const val USER_AGENT = "AuraChatAndroid/1.0 (https://example.invalid; presentation-builder)"
    private const val MAX_DIMENSION_PX = 1920
    private const val MAX_DOWNLOAD_BYTES = 4 * 1024 * 1024L
    private val fileCounter = AtomicInteger(1)

    private val client = AuraRuntimePool.httpClientBuilder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()

    fun mediaDir(workspace: LocalWorkspaceManager): File =
        File(workspace.workspaceDir, "media").apply { mkdirs() }

    /**
     * Copy & cleanly normalize a user-picked gallery photo / camera capture into aura_workspace/media/.
     * Preserves EXIF upright orientation and high ARGB_8888 clarity so handwritten notes OCR cleanly.
     */
    suspend fun importUriToWorkspaceMedia(
        context: Context,
        workspace: LocalWorkspaceManager,
        uri: Uri,
        indexHint: Int = 0
    ): Result<DeckImageAsset> = withContext(Dispatchers.IO) {
        runCatching {
            val decoded = AuraRuntimePool.decodeSampledBitmapFromUri(
                context = context,
                uri = uri,
                maxDimensionPx = MAX_DIMENSION_PX,
                useRgb565 = false
            ) ?: error("Selected file is not a valid image.")
            val rotation = runCatching {
                context.contentResolver.openInputStream(uri)?.use { stream ->
                    when (ExifInterface(stream).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
                        ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                        ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                        ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                        else -> 0f
                    }
                } ?: 0f
            }.getOrDefault(0f)
            val upright = if (rotation != 0f) {
                val matrix = Matrix().apply { postRotate(rotation) }
                Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, matrix, true).also {
                    if (it !== decoded) decoded.recycle()
                }
            } else {
                decoded
            }
            val maxSide = maxOf(upright.width, upright.height)
            val scaled = if (maxSide > MAX_DIMENSION_PX) {
                val scale = MAX_DIMENSION_PX.toFloat() / maxSide.toFloat()
                val nw = (upright.width * scale).toInt().coerceAtLeast(1)
                val nh = (upright.height * scale).toInt().coerceAtLeast(1)
                Bitmap.createScaledBitmap(upright, nw, nh, true).also {
                    if (it !== upright) upright.recycle()
                }
            } else {
                upright
            }
            val w = scaled.width
            val h = scaled.height
            val seq = fileCounter.getAndIncrement()
            val fileName = "user_img_${System.currentTimeMillis()}_${seq}_$indexHint.jpg"
            val outFile = File(mediaDir(workspace), fileName)
            FileOutputStream(outFile).use { fos ->
                scaled.compress(Bitmap.CompressFormat.JPEG, 90, fos)
            }
            scaled.recycle()
            DeckImageAsset(
                file = outFile,
                relativePath = "media/$fileName",
                widthPx = w,
                heightPx = h,
                extension = "jpg",
                caption = "User Image ${indexHint + 1}"
            )
        }
    }

    /**
     * Resolve a local workspace relative path or absolute path inside workspace into a DeckImageAsset.
     */
    fun loadWorkspaceImage(
        workspace: LocalWorkspaceManager,
        rawPath: String,
        caption: String = ""
    ): DeckImageAsset? {
        val cleaned = rawPath.trim()
            .removePrefix("file://")
            .removePrefix("/")
        val candidates = listOf(
            workspace.resolveSafe(cleaned),
            workspace.resolveSafe("media/${cleaned.substringAfterLast('/')}"),
            workspace.resolveSafe("imports/${cleaned.substringAfterLast('/')}")
        ).filterNotNull()
        val file = candidates.firstOrNull { it.exists() && it.isFile && it.length() > 64L } ?: return null
        return inspectImageFile(workspace, file, caption)
    }

    /**
     * Search & fetch a real topic-related web photo DIRECTLY INTO MEMORY (ByteArray).
     * Never downloads or saves image files to disk or aura_workspace/media/!
     */
    suspend fun fetchWebImageInMemory(
        egressAudit: EgressAuditEngine?,
        query: String,
        excludeUrls: MutableSet<String> = mutableSetOf()
    ): DeckImageAsset? = withContext(Dispatchers.IO) {
        val trimmed = query.trim()
        if (trimmed.isBlank()) return@withContext null
        if (egressAudit?.isAirGapActive() == true) {
            egressAudit.record("Web Image Stream", "commons.wikimedia.org", trimmed, blocked = true)
            return@withContext null
        }

        val candidates = mutableListOf<String>()
        candidates += searchWikimediaCommons(trimmed, egressAudit)
        if (candidates.size < 4) {
            candidates += searchDuckDuckGoImages(trimmed, egressAudit)
        }

        val slug = trimmed.lowercase(Locale.ROOT)
            .replace(Regex("""[^a-z0-9]+"""), "_")
            .trim('_')
            .take(28)
            .ifBlank { "topic" }

        for (url in candidates) {
            if (!excludeUrls.add(url)) continue
            val seq = fileCounter.getAndIncrement()
            val asset = runCatching {
                streamAndNormalizeInMemory(url, "mem://${slug}_$seq.jpg", trimmed)
            }.getOrNull()
            if (asset != null && asset.widthPx >= 320 && asset.heightPx >= 200) {
                return@withContext asset
            }
        }
        null
    }

    /**
     * Legacy helper kept for compatibility — streams directly in memory now so no junk files pile up.
     */
    suspend fun fetchWebImage(
        workspace: LocalWorkspaceManager,
        egressAudit: EgressAuditEngine?,
        query: String,
        excludeUrls: MutableSet<String> = mutableSetOf()
    ): DeckImageAsset? = fetchWebImageInMemory(egressAudit, query, excludeUrls)

    private fun searchWikimediaCommons(query: String, egressAudit: EgressAuditEngine?): List<String> = runCatching {
        val encoded = URLEncoder.encode(query, "UTF-8")
        val url = "https://commons.wikimedia.org/w/api.php?action=query&generator=search&gsrnamespace=6&gsrlimit=12" +
            "&gsrsearch=$encoded+filetype:bitmap&prop=imageinfo&iiprop=url|mime|size&iiurlwidth=1280&format=json"
        egressAudit?.record("Wikimedia Image Stream", "commons.wikimedia.org", query)
        val req = Request.Builder()
            .url(url)
            .header("User-Agent", USER_AGENT)
            .build()
        client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return@use emptyList()
            val body = resp.body?.string().orEmpty()
            val pages = JSONObject(body).optJSONObject("query")?.optJSONObject("pages") ?: return@use emptyList()
            val results = mutableListOf<Pair<Int, String>>()
            val keys = pages.keys()
            while (keys.hasNext()) {
                val page = pages.optJSONObject(keys.next()) ?: continue
                val title = page.optString("title").lowercase(Locale.ROOT)
                // Avoid tiny icons/logos/diagrams that look ugly on editorial pages
                if (title.contains("logo") || title.contains("icon") || title.contains("flag of")) continue
                val info = page.optJSONArray("imageinfo")?.optJSONObject(0) ?: continue
                val mime = info.optString("mime").lowercase(Locale.ROOT)
                if (mime != "image/jpeg" && mime != "image/png" && mime != "image/webp") continue
                val w = info.optInt("width", 0)
                val h = info.optInt("height", 0)
                if (w < 420 || h < 280) continue
                val thumbUrl = info.optString("thumburl").ifBlank { info.optString("url") }
                if (thumbUrl.startsWith("http")) {
                    val score = (if (w > h) 2000 else 600) + w.coerceAtMost(2000)
                    results += score to thumbUrl
                }
            }
            results.sortedByDescending { it.first }.map { it.second }
        }
    }.getOrDefault(emptyList())

    private fun searchDuckDuckGoImages(query: String, egressAudit: EgressAuditEngine?): List<String> = runCatching {
        val encoded = URLEncoder.encode(query, "UTF-8")
        egressAudit?.record("DuckDuckGo Image Stream", "duckduckgo.com", query)
        val tokenReq = Request.Builder()
            .url("https://duckduckgo.com/?q=$encoded&iax=images&ia=images")
            .header("User-Agent", "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 Chrome/131.0.0.0 Mobile Safari/537.36")
            .build()
        val html = client.newCall(tokenReq).execute().use { it.body?.string().orEmpty() }
        val vqd = Regex("""vqd=['"]?([0-9\-]+)['"]?""").find(html)?.groupValues?.getOrNull(1)
            ?: return@runCatching emptyList()

        val jsonReq = Request.Builder()
            .url("https://duckduckgo.com/i.js?l=us-en&o=json&q=$encoded&vqd=$vqd&f=,,,&p=1")
            .header("User-Agent", "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 Chrome/131.0.0.0 Mobile Safari/537.36")
            .header("Referer", "https://duckduckgo.com/")
            .build()
        client.newCall(jsonReq).execute().use { resp ->
            if (!resp.isSuccessful) return@use emptyList()
            val arr = JSONObject(resp.body?.string().orEmpty()).optJSONArray("results") ?: return@use emptyList()
            val urls = mutableListOf<String>()
            for (i in 0 until arr.length().coerceAtMost(14)) {
                val obj = arr.optJSONObject(i) ?: continue
                val imgUrl = obj.optString("image").ifBlank { obj.optString("thumbnail") }
                if (imgUrl.startsWith("https://")) urls += imgUrl
            }
            urls
        }
    }.getOrDefault(emptyList())

    private fun streamAndNormalizeInMemory(
        url: String,
        virtualPath: String,
        caption: String
    ): DeckImageAsset? {
        val req = Request.Builder()
            .url(url)
            .header("User-Agent", USER_AGENT)
            .build()
        return client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return@use null
            val contentLength = resp.body?.contentLength() ?: -1L
            if (contentLength > MAX_DOWNLOAD_BYTES) return@use null
            val bytes = resp.body?.bytes() ?: return@use null
            if (bytes.size < 2048 || bytes.size > MAX_DOWNLOAD_BYTES) return@use null
            val (normalized, w, h) = normalizeToJpegBytes(bytes) ?: return@use null
            DeckImageAsset(
                file = null,
                relativePath = virtualPath,
                widthPx = w,
                heightPx = h,
                extension = "jpg",
                caption = caption,
                inMemoryBytes = normalized
            )
        }
    }

    private fun normalizeToJpegBytes(rawBytes: ByteArray): Triple<ByteArray, Int, Int>? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

        var sampleSize = 1
        while (bounds.outWidth / sampleSize > MAX_DIMENSION_PX * 2 || bounds.outHeight / sampleSize > MAX_DIMENSION_PX * 2) {
            sampleSize *= 2
        }
        val decodeOpts = BitmapFactory.Options().apply {
            inSampleSize = sampleSize
            inPreferredConfig = Bitmap.Config.RGB_565
        }
        val decoded = BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, decodeOpts) ?: return null

        val maxSide = maxOf(decoded.width, decoded.height)
        val scaled = if (maxSide > MAX_DIMENSION_PX) {
            val scale = MAX_DIMENSION_PX.toFloat() / maxSide.toFloat()
            val nw = (decoded.width * scale).toInt().coerceAtLeast(1)
            val nh = (decoded.height * scale).toInt().coerceAtLeast(1)
            Bitmap.createScaledBitmap(decoded, nw, nh, true).also {
                if (it !== decoded) decoded.recycle()
            }
        } else {
            decoded
        }

        val baos = ByteArrayOutputStream()
        scaled.compress(Bitmap.CompressFormat.JPEG, 82, baos)
        val w = scaled.width
        val h = scaled.height
        scaled.recycle()
        return Triple(baos.toByteArray(), w, h)
    }

    private fun saveNormalizedBitmap(
        rawBytes: ByteArray,
        workspace: LocalWorkspaceManager,
        fileName: String,
        caption: String
    ): DeckImageAsset? {
        val (jpegBytes, w, h) = normalizeToJpegBytes(rawBytes) ?: return null
        val outFile = File(mediaDir(workspace), fileName)
        FileOutputStream(outFile).use { fos -> fos.write(jpegBytes) }
        return DeckImageAsset(
            file = outFile,
            relativePath = "media/$fileName",
            widthPx = w,
            heightPx = h,
            extension = "jpg",
            caption = caption
        )
    }

    private fun inspectImageFile(
        workspace: LocalWorkspaceManager,
        file: File,
        caption: String
    ): DeckImageAsset? {
        val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, opts)
        if (opts.outWidth <= 0 || opts.outHeight <= 0) return null
        val ext = file.extension.lowercase(Locale.ROOT).let { if (it == "png") "png" else "jpg" }
        val rel = runCatching {
            file.relativeTo(workspace.workspaceDir).invariantSeparatorsPath
        }.getOrDefault("media/${file.name}")
        return DeckImageAsset(
            file = file,
            relativePath = rel,
            widthPx = opts.outWidth,
            heightPx = opts.outHeight,
            extension = ext,
            caption = caption
        )
    }
}
