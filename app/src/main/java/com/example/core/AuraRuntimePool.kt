package com.example.core

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ColorSpace
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import android.util.Log
import android.util.LruCache
import androidx.annotation.RequiresApi
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import okhttp3.ConnectionPool
import okhttp3.Dispatcher
import okhttp3.OkHttpClient
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.TimeUnit
import kotlin.math.roundToInt

/**
 * Shared low-memory runtime pool tuned for smooth performance on 4 GB RAM devices:
 * - Single bounded OkHttp connection/thread pool shared across all network engines
 * - Bulletproof multi-format sampled bitmap decoding (ImageDecoder API 28+ for HEIC/HEIF/AVIF/WebP/PNG/JPEG + EXIF auto-rotation + single-pass FD & temp-file fallbacks)
 * - Small LRU thumbnail cache + explicit trimMemory() hook
 */
object AuraRuntimePool {

    private const val TAG = "AuraRuntimePool"
    private const val MAX_URI_COPY_BYTES = 25L * 1024L * 1024L

    private val sharedDispatcher: Dispatcher by lazy {
        Dispatcher().apply {
            maxRequests = 12
            maxRequestsPerHost = 4
        }
    }

    private val sharedConnectionPool: ConnectionPool by lazy {
        ConnectionPool(4, 30, TimeUnit.SECONDS)
    }

    private val baseHttpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .dispatcher(sharedDispatcher)
            .connectionPool(sharedConnectionPool)
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(18, TimeUnit.SECONDS)
            .writeTimeout(18, TimeUnit.SECONDS)
            .followRedirects(true)
            .build()
    }

    /**
     * Derive a lightweight OkHttpClient sharing the single global thread & socket pool.
     */
    fun httpClientBuilder(): OkHttpClient.Builder = baseHttpClient.newBuilder()

    private val thumbnailCache = object : LruCache<String, ImageBitmap>(8) {}

    fun getCachedThumbnail(key: String): ImageBitmap? = synchronized(thumbnailCache) {
        thumbnailCache.get(key)
    }

    fun getOrDecodeThumbnail(path: String, maxDimensionPx: Int = 512): ImageBitmap? {
        getCachedThumbnail(path)?.let { return it }
        val file = File(path)
        if (!file.exists() || !file.isFile) return null
        val bmp = decodeSampledBitmapFromFile(file, maxDimensionPx, useRgb565 = true) ?: return null
        val imageBmp = bmp.asImageBitmap()
        synchronized(thumbnailCache) {
            thumbnailCache.put(path, imageBmp)
        }
        return imageBmp
    }

    /**
     * Guarantees a software-backed Bitmap (ARGB_8888 or RGB_565) safe for getPixel(), Canvas, and JPEG upload.
     */
    fun ensureSoftwareBitmap(bitmap: Bitmap, preferRgb565: Boolean = false): Bitmap {
        val cfg = bitmap.config
        val needsCopy = when {
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && cfg == Bitmap.Config.HARDWARE -> true
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && cfg == Bitmap.Config.RGBA_F16 -> true
            cfg == null || cfg == Bitmap.Config.ALPHA_8 -> true
            else -> false
        }
        if (!needsCopy) return bitmap
        val targetCfg = if (preferRgb565 && !bitmap.hasAlpha()) Bitmap.Config.RGB_565 else Bitmap.Config.ARGB_8888
        return runCatching { bitmap.copy(targetCfg, false) }.getOrNull()
            ?: runCatching { bitmap.copy(Bitmap.Config.ARGB_8888, false) }.getOrNull()
            ?: bitmap
    }

    fun decodeSampledBitmapFromFile(
        file: File,
        maxDimensionPx: Int,
        useRgb565: Boolean = true
    ): Bitmap? {
        if (!file.exists() || !file.isFile) return null

        // Tier 1 (Android 9+): ImageDecoder handles HEIC/HEIF/AVIF/WebP/PNG/JPEG/GIF + EXIF rotation natively
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val decoded = runCatching {
                val source = ImageDecoder.createSource(file)
                decodeWithImageDecoder(source, maxDimensionPx, useRgb565)
            }.onFailure { err ->
                Log.w(TAG, "ImageDecoder failed for file ${file.name}: ${err.message}")
            }.getOrNull()
            if (decoded != null) return ensureSoftwareBitmap(decoded, useRgb565)
        }

        // Tier 2: BitmapFactory (try preferred config, then always retry ARGB_8888 if null)
        return decodeFileWithBitmapFactory(file, maxDimensionPx, useRgb565)
            ?.let { ensureSoftwareBitmap(it, useRgb565) }
    }

    fun decodeSampledBitmapFromUri(
        context: Context,
        uri: Uri,
        maxDimensionPx: Int,
        useRgb565: Boolean = true
    ): Bitmap? {
        val resolver = context.contentResolver

        // Tier 1 (Android 9+): Single-pass ImageDecoder (handles HEIC/HEIF/AVIF/WebP/HDR/cloud URIs/EXIF)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val decoded = runCatching {
                val source = ImageDecoder.createSource(resolver, uri)
                decodeWithImageDecoder(source, maxDimensionPx, useRgb565)
            }.onFailure { err ->
                Log.w(TAG, "ImageDecoder failed for uri=$uri: ${err.message}")
            }.getOrNull()
            if (decoded != null) return ensureSoftwareBitmap(decoded, useRgb565)
        }

        // Tier 2: Single seekable FileDescriptor (works when openInputStream cannot be re-opened)
        val fromFd = runCatching {
            resolver.openFileDescriptor(uri, "r")?.use { pfd ->
                val fd = pfd.fileDescriptor
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeFileDescriptor(fd, null, bounds)
                if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@use null
                val sample = computeInSampleSize(bounds.outWidth, bounds.outHeight, maxDimensionPx)
                decodeFdWithRetry(fd, sample, useRgb565)
            }
        }.onFailure { err ->
            Log.w(TAG, "FileDescriptor decode failed for uri=$uri: ${err.message}")
        }.getOrNull()
        if (fromFd != null) return ensureSoftwareBitmap(fromFd, useRgb565)

        // Tier 3: Stream ONCE into a temporary cache file (bounded to 25 MB for 4GB RAM safety), then decode
        var tempFile: File? = null
        return try {
            tempFile = File.createTempFile("aura_img_", ".bin", context.cacheDir)
            val copied = resolver.openInputStream(uri)?.use { input ->
                FileOutputStream(tempFile).use { output ->
                    val buf = ByteArray(16 * 1024)
                    var total = 0L
                    while (true) {
                        val read = input.read(buf)
                        if (read <= 0) break
                        total += read
                        if (total > MAX_URI_COPY_BYTES) return@use false
                        output.write(buf, 0, read)
                    }
                    total > 0L
                }
            } ?: false
            if (!copied) null else decodeSampledBitmapFromFile(tempFile, maxDimensionPx, useRgb565)
        } catch (err: Exception) {
            Log.w(TAG, "Temp-file fallback decode failed for uri=$uri: ${err.message}")
            null
        } finally {
            runCatching { tempFile?.delete() }
        }
    }

    @RequiresApi(Build.VERSION_CODES.P)
    private fun decodeWithImageDecoder(
        source: ImageDecoder.Source,
        maxDimensionPx: Int,
        useRgb565: Boolean
    ): Bitmap {
        return ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
            // Must be software so getPixel() & JPEG compression never crash
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            // Normalize Display-P3 / 10-bit HDR camera photos to sRGB for consistent OCR & RGB pixel readout
            decoder.setTargetColorSpace(ColorSpace.get(ColorSpace.Named.SRGB))
            // Keep peak RAM low on 4 GB devices
            if (useRgb565) {
                decoder.memorySizePolicy = ImageDecoder.MEMORY_POLICY_LOW_RAM
            }
            val srcW = info.size.width.coerceAtLeast(1)
            val srcH = info.size.height.coerceAtLeast(1)
            val longest = maxOf(srcW, srcH)
            if (longest > maxDimensionPx && maxDimensionPx > 0) {
                val scale = maxDimensionPx.toFloat() / longest.toFloat()
                val targetW = (srcW * scale).roundToInt().coerceAtLeast(1)
                val targetH = (srcH * scale).roundToInt().coerceAtLeast(1)
                decoder.setTargetSize(targetW, targetH)
            }
        }
    }

    private fun decodeFileWithBitmapFactory(
        file: File,
        maxDimensionPx: Int,
        useRgb565: Boolean
    ): Bitmap? = runCatching {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        val sample = computeInSampleSize(bounds.outWidth, bounds.outHeight, maxDimensionPx)
        val firstCfg = if (useRgb565) Bitmap.Config.RGB_565 else Bitmap.Config.ARGB_8888
        val firstOpts = BitmapFactory.Options().apply {
            inSampleSize = sample
            inPreferredConfig = firstCfg
        }
        BitmapFactory.decodeFile(file.absolutePath, firstOpts)
            ?: if (useRgb565) {
                BitmapFactory.decodeFile(
                    file.absolutePath,
                    BitmapFactory.Options().apply {
                        inSampleSize = sample
                        inPreferredConfig = Bitmap.Config.ARGB_8888
                    }
                )
            } else {
                null
            }
    }.getOrNull()

    private fun decodeFdWithRetry(
        fd: java.io.FileDescriptor,
        sample: Int,
        useRgb565: Boolean
    ): Bitmap? {
        val firstCfg = if (useRgb565) Bitmap.Config.RGB_565 else Bitmap.Config.ARGB_8888
        return BitmapFactory.decodeFileDescriptor(
            fd,
            null,
            BitmapFactory.Options().apply {
                inSampleSize = sample
                inPreferredConfig = firstCfg
            }
        ) ?: if (useRgb565) {
            BitmapFactory.decodeFileDescriptor(
                fd,
                null,
                BitmapFactory.Options().apply {
                    inSampleSize = sample
                    inPreferredConfig = Bitmap.Config.ARGB_8888
                }
            )
        } else {
            null
        }
    }

    private fun computeInSampleSize(width: Int, height: Int, maxDim: Int): Int {
        var sample = 1
        var w = width
        var h = height
        while (w > maxDim * 2 || h > maxDim * 2) {
            sample *= 2
            w /= 2
            h /= 2
        }
        return sample.coerceAtLeast(1)
    }

    /**
     * Releases transient caches and idle network sockets when Android signals memory pressure.
     */
    fun trimMemory() {
        synchronized(thumbnailCache) {
            thumbnailCache.evictAll()
        }
        runCatching { sharedConnectionPool.evictAll() }
    }
}
