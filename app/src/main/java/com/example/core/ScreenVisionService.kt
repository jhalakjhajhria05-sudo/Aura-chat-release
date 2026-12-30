package com.example.core

import android.app.Activity
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Bitmap
import android.graphics.PixelFormat
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.ImageReader
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.util.DisplayMetrics
import android.util.Log
import android.view.WindowManager
import androidx.core.app.NotificationCompat
import com.example.MainActivity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

private const val TAG = "ScreenVisionService"
private const val CHANNEL_ID = "aura_screen_vision"
private const val RESULT_CHANNEL_ID = "aura_vision_results"
private const val NOTIF_ID = 4401
private const val RESULT_NOTIF_ID = 4402
private const val MAX_CAPTURE_DIM = 1280

data class ScreenVisionUiState(
    val isActive: Boolean = false,
    val isCapturing: Boolean = false,
    val statusText: String = ""
)

object ScreenCaptureBridge {
    private val _state = MutableStateFlow(ScreenVisionUiState())
    val state: StateFlow<ScreenVisionUiState> = _state.asStateFlow()

    @Volatile
    private var mediaProjection: MediaProjection? = null

    @Volatile
    private var virtualDisplay: VirtualDisplay? = null

    @Volatile
    private var imageReader: ImageReader? = null

    @Volatile
    private var captureWidth: Int = 720

    @Volatile
    private var captureHeight: Int = 1280

    @Volatile
    private var latestBitmap: Bitmap? = null

    fun markActive(active: Boolean, status: String = "") {
        _state.value = _state.value.copy(isActive = active, statusText = status)
    }

    fun markCapturing(capturing: Boolean, status: String = "") {
        _state.value = _state.value.copy(isCapturing = capturing, statusText = status)
    }

    internal fun attachSession(
        projection: MediaProjection,
        display: VirtualDisplay,
        reader: ImageReader,
        width: Int,
        height: Int
    ) {
        mediaProjection = projection
        virtualDisplay = display
        imageReader = reader
        captureWidth = width
        captureHeight = height
        _state.value = ScreenVisionUiState(
            isActive = true,
            isCapturing = false,
            statusText = "Live screen capture ready"
        )
    }

    internal fun clearSession() {
        try {
            virtualDisplay?.release()
        } catch (_: Exception) {
        }
        try {
            imageReader?.close()
        } catch (_: Exception) {
        }
        try {
            mediaProjection?.stop()
        } catch (_: Exception) {
        }
        virtualDisplay = null
        imageReader = null
        mediaProjection = null
        latestBitmap = null
        _state.value = ScreenVisionUiState(isActive = false, isCapturing = false, statusText = "")
    }

    internal fun grabFrameFromReader(reader: ImageReader): Bitmap? {
        val image = try {
            reader.acquireLatestImage()
        } catch (e: Exception) {
            Log.w(TAG, "acquireLatestImage failed", e)
            return null
        } ?: return null

        return try {
            val plane = image.planes[0]
            val buffer = plane.buffer
            val pixelStride = plane.pixelStride
            val rowStride = plane.rowStride
            val width = image.width
            val height = image.height
            val rowPadding = rowStride - pixelStride * width
            val fullWidth = width + if (pixelStride > 0) rowPadding / pixelStride else 0

            val raw = Bitmap.createBitmap(
                fullWidth.coerceAtLeast(width),
                height,
                Bitmap.Config.ARGB_8888
            )
            raw.copyPixelsFromBuffer(buffer)
            val cropped = if (fullWidth != width) {
                Bitmap.createBitmap(raw, 0, 0, width, height).also { raw.recycle() }
            } else {
                raw
            }
            downscaleIfNeeded(cropped, MAX_CAPTURE_DIM)
        } catch (e: Exception) {
            Log.e(TAG, "Failed converting screen frame to Bitmap", e)
            null
        } finally {
            image.close()
        }
    }

    fun downscaleIfNeeded(src: Bitmap, maxDim: Int): Bitmap {
        val longest = maxOf(src.width, src.height)
        if (longest <= maxDim) return src
        val scale = maxDim.toFloat() / longest.toFloat()
        val dstW = (src.width * scale).toInt().coerceAtLeast(1)
        val dstH = (src.height * scale).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(src, dstW, dstH, true).also {
            if (it !== src) src.recycle()
        }
    }

    suspend fun captureLatestFrame(waitMs: Long = 0L, clearPreviousCache: Boolean = false): Bitmap? = withContext(Dispatchers.IO) {
        val reader = imageReader ?: return@withContext null
        val staleFallback = if (!clearPreviousCache) {
            latestBitmap?.copy(Bitmap.Config.ARGB_8888, false)
        } else {
            val saved = latestBitmap?.copy(Bitmap.Config.ARGB_8888, false)
            runCatching { reader.acquireLatestImage()?.close() }
            saved
        }
        if (waitMs > 0L) delay(waitMs)
        repeat(12) { attempt ->
            val fresh = grabFrameFromReader(reader)
            if (fresh != null) {
                staleFallback?.recycle()
                latestBitmap = fresh.copy(Bitmap.Config.ARGB_8888, false)
                return@withContext fresh
            }
            if (attempt < 11) delay(250L)
        }
        staleFallback ?: latestBitmap?.copy(Bitmap.Config.ARGB_8888, false)
    }

    fun saveCaptureThumbnail(context: Context, bitmap: Bitmap): String? {
        return try {
            val dir = File(context.filesDir, "vision_captures").apply { mkdirs() }
            val out = File(dir, "vision_${System.currentTimeMillis()}.jpg")
            FileOutputStream(out).use { fos ->
                bitmap.compress(Bitmap.CompressFormat.JPEG, 82, fos)
            }
            out.absolutePath
        } catch (e: Exception) {
            Log.e(TAG, "Failed saving capture thumbnail", e)
            null
        }
    }

    fun showAnalysisReadyNotification(context: Context, title: String, preview: String) {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        ensureChannels(nm)
        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pi = PendingIntent.getActivity(
            context,
            RESULT_NOTIF_ID,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notif = NotificationCompat.Builder(context, RESULT_CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_menu_view)
            .setContentTitle(title)
            .setContentText(preview.replace("\n", " ").take(120))
            .setStyle(NotificationCompat.BigTextStyle().bigText(preview.take(360)))
            .setContentIntent(pi)
            .setAutoCancel(true)
            .build()
        try {
            nm.notify(RESULT_NOTIF_ID, notif)
        } catch (e: SecurityException) {
            Log.w(TAG, "POST_NOTIFICATIONS not granted; skipping result alert", e)
        }
    }

    internal fun ensureChannels(nm: NotificationManager) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val active = NotificationChannel(
                CHANNEL_ID,
                "Aura Screen Vision",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Shown while Aura has active OS screen-capture permission."
            }
            val results = NotificationChannel(
                RESULT_CHANNEL_ID,
                "Aura Vision Answers",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "Alerts when Aura finishes reading an app screen."
            }
            nm.createNotificationChannel(active)
            nm.createNotificationChannel(results)
        }
    }
}

/**
 * Compliant Android 14+ mediaProjection foreground service.
 * Only starts after the user explicitly accepts the Android OS screen-capture dialog,
 * displays a persistent notification with a Stop button, and releases everything on stop/revoke.
 */
class ScreenVisionService : Service() {

    private val mainHandler = Handler(Looper.getMainLooper())

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            ScreenCaptureBridge.clearSession()
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
            return START_NOT_STICKY
        }

        val resultCode = intent?.getIntExtra(EXTRA_RESULT_CODE, Activity.RESULT_CANCELED)
            ?: Activity.RESULT_CANCELED
        val resultData: Intent? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent?.getParcelableExtra(EXTRA_RESULT_DATA, Intent::class.java)
        } else {
            @Suppress("DEPRECATION")
            intent?.getParcelableExtra(EXTRA_RESULT_DATA)
        }

        if (resultCode != Activity.RESULT_OK || resultData == null) {
            Log.w(TAG, "Invalid MediaProjection permission result; stopping service.")
            stopSelf()
            return START_NOT_STICKY
        }

        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        ScreenCaptureBridge.ensureChannels(nm)
        val notification = buildOngoingNotification()

        // Android 14+ requires startForeground(..., mediaProjection) BEFORE getMediaProjection(...)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                NOTIF_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION
            )
        } else {
            startForeground(NOTIF_ID, notification)
        }

        try {
            val mpManager = getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
            val projection = mpManager.getMediaProjection(resultCode, resultData)
            if (projection == null) {
                Log.e(TAG, "getMediaProjection returned null")
                stopSelf()
                return START_NOT_STICKY
            }

            projection.registerCallback(object : MediaProjection.Callback() {
                override fun onStop() {
                    Log.d(TAG, "MediaProjection stopped by OS or user")
                    ScreenCaptureBridge.clearSession()
                    stopForeground(STOP_FOREGROUND_REMOVE)
                    stopSelf()
                }
            }, mainHandler)

            val (width, height, dpi) = computeCaptureMetrics()
            val reader = ImageReader.newInstance(width, height, PixelFormat.RGBA_8888, 2)
            val display = projection.createVirtualDisplay(
                "AuraScreenVision",
                width,
                height,
                dpi,
                DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
                reader.surface,
                null,
                mainHandler
            )
            if (display == null) {
                Log.e(TAG, "createVirtualDisplay returned null")
                reader.close()
                projection.stop()
                ScreenCaptureBridge.clearSession()
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
                return START_NOT_STICKY
            }
            ScreenCaptureBridge.attachSession(projection, display, reader, width, height)
        } catch (e: Exception) {
            Log.e(TAG, "Failed starting MediaProjection VirtualDisplay", e)
            ScreenCaptureBridge.clearSession()
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
        }

        return START_NOT_STICKY
    }

    override fun onDestroy() {
        ScreenCaptureBridge.clearSession()
        super.onDestroy()
    }

    private fun computeCaptureMetrics(): Triple<Int, Int, Int> {
        val wm = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        val dm = DisplayMetrics()
        @Suppress("DEPRECATION")
        wm.defaultDisplay.getRealMetrics(dm)
        val longest = maxOf(dm.widthPixels, dm.heightPixels).coerceAtLeast(1)
        val scale = if (longest > MAX_CAPTURE_DIM) MAX_CAPTURE_DIM.toFloat() / longest.toFloat() else 1f
        val w = (dm.widthPixels * scale).toInt().coerceAtLeast(360)
        val h = (dm.heightPixels * scale).toInt().coerceAtLeast(640)
        val dpi = dm.densityDpi.coerceAtLeast(160)
        return Triple(w, h, dpi)
    }

    private fun buildOngoingNotification(): Notification {
        val openIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val openPi = PendingIntent.getActivity(
            this,
            0,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val stopIntent = Intent(this, ScreenVisionService::class.java).apply {
            action = ACTION_STOP
        }
        val stopPi = PendingIntent.getService(
            this,
            1,
            stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_menu_view)
            .setContentTitle("Aura Screen Vision active")
            .setContentText("Ready to read app screens with Firebase AI Logic.")
            .setContentIntent(openPi)
            .addAction(android.R.drawable.ic_menu_close_clear_cancel, "Stop", stopPi)
            .setOngoing(true)
            .setSilent(true)
            .build()
    }

    companion object {
        const val ACTION_START = "com.example.aura.action.START_SCREEN_VISION"
        const val ACTION_STOP = "com.example.aura.action.STOP_SCREEN_VISION"
        const val EXTRA_RESULT_CODE = "result_code"
        const val EXTRA_RESULT_DATA = "result_data"

        fun start(context: Context, resultCode: Int, data: Intent) {
            val intent = Intent(context, ScreenVisionService::class.java).apply {
                action = ACTION_START
                putExtra(EXTRA_RESULT_CODE, resultCode)
                putExtra(EXTRA_RESULT_DATA, data)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun stop(context: Context) {
            val intent = Intent(context, ScreenVisionService::class.java).apply {
                action = ACTION_STOP
            }
            context.startService(intent)
        }
    }
}
