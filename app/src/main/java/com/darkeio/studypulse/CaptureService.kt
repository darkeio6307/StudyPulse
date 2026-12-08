package com.darkeio.studypulse

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Bitmap
import android.graphics.PixelFormat
import android.graphics.Rect
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.ImageReader
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import androidx.core.app.NotificationCompat
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.atomic.AtomicBoolean

class CaptureService : Service() {

    private val mainHandler = Handler(Looper.getMainLooper())
    private var mediaProjection: MediaProjection? = null
    private var virtualDisplay: VirtualDisplay? = null
    private var imageReader: ImageReader? = null
    private val captured = AtomicBoolean(false)

    private val timeoutRunnable = Runnable {
        if (captured.compareAndSet(false, true)) {
            cleanup()
            sendResultToOverlay(null)
            stopSelf()
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        startCaptureForeground()

        if (intent == null) {
            stopSelf()
            return START_NOT_STICKY
        }

        val resultCode = intent.getIntExtra(EXTRA_RESULT_CODE, -1)
        val resultData: Intent? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent.getParcelableExtra(EXTRA_RESULT_DATA, Intent::class.java)
        } else {
            @Suppress("DEPRECATION")
            intent.getParcelableExtra(EXTRA_RESULT_DATA)
        }

        val cropRect = Rect(
            intent.getIntExtra(EXTRA_LEFT, 0),
            intent.getIntExtra(EXTRA_TOP, 0),
            intent.getIntExtra(EXTRA_RIGHT, 0),
            intent.getIntExtra(EXTRA_BOTTOM, 0)
        )

        if (resultCode != -1 || resultData == null) {
            // Activity.RESULT_OK == -1
            if (resultData == null) {
                sendResultToOverlay(null)
                stopSelf()
                return START_NOT_STICKY
            }
        }

        captured.set(false)
        mainHandler.postDelayed(timeoutRunnable, 4000L)

        // Small delay so system permission dialog fades before capture
        mainHandler.postDelayed({
            startOneShotCapture(resultCode, resultData!!, cropRect)
        }, 280L)

        return START_NOT_STICKY
    }

    private fun startCaptureForeground() {
        val channelId = "studypulse_capture"
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val channel = NotificationChannel(
            channelId,
            "StudyPulse Circle Capture",
            NotificationManager.IMPORTANCE_LOW
        )
        nm.createNotificationChannel(channel)

        val notification: Notification = NotificationCompat.Builder(this, channelId)
            .setContentTitle("StudyPulse")
            .setContentText("Capturing selected region...")
            .setSmallIcon(R.drawable.ic_search)
            .setSilent(true)
            .build()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                NOTIF_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION
            )
        } else {
            startForeground(NOTIF_ID, notification)
        }
    }

    private fun startOneShotCapture(resultCode: Int, resultData: Intent, cropRect: Rect) {
        try {
            val metrics = resources.displayMetrics
            val width = metrics.widthPixels
            val height = metrics.heightPixels
            val density = metrics.densityDpi

            val mpm = getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
            val projection = mpm.getMediaProjection(resultCode, resultData)
            if (projection == null) {
                finishWithError()
                return
            }
            mediaProjection = projection

            // Required on Android 14+ before creating a VirtualDisplay
            projection.registerCallback(object : MediaProjection.Callback() {
                override fun onStop() {
                    cleanup()
                }
            }, mainHandler)

            val reader = ImageReader.newInstance(width, height, PixelFormat.RGBA_8888, 2)
            imageReader = reader

            reader.setOnImageAvailableListener({ ir ->
                if (!captured.compareAndSet(false, true)) return@setOnImageAvailableListener
                mainHandler.removeCallbacks(timeoutRunnable)

                var savedPath: String? = null
                val image = ir.acquireLatestImage()
                try {
                    if (image != null) {
                        val plane = image.planes[0]
                        val buffer = plane.buffer
                        val pixelStride = plane.pixelStride
                        val rowStride = plane.rowStride
                        val rowPadding = rowStride - pixelStride * width

                        val rawBitmap = Bitmap.createBitmap(
                            width + rowPadding / pixelStride,
                            height,
                            Bitmap.Config.ARGB_8888
                        )
                        rawBitmap.copyPixelsFromBuffer(buffer)

                        val safeLeft = cropRect.left.coerceIn(0, width - 2)
                        val safeTop = cropRect.top.coerceIn(0, height - 2)
                        val safeRight = cropRect.right.coerceIn(safeLeft + 1, width)
                        val safeBottom = cropRect.bottom.coerceIn(safeTop + 1, height)

                        val cropW = (safeRight - safeLeft).coerceAtLeast(1)
                        val cropH = (safeBottom - safeTop).coerceAtLeast(1)

                        val cropped = Bitmap.createBitmap(rawBitmap, safeLeft, safeTop, cropW, cropH)
                        rawBitmap.recycle()

                        val dir = File(cacheDir, "captures")
                        if (!dir.exists()) dir.mkdirs()
                        val outFile = File(dir, "circle_crop.png")
                        FileOutputStream(outFile).use { fos ->
                            cropped.compress(Bitmap.CompressFormat.PNG, 92, fos)
                        }
                        cropped.recycle()
                        savedPath = outFile.absolutePath
                    }
                } catch (_: Exception) {
                } finally {
                    try {
                        image?.close()
                    } catch (_: Exception) {
                    }
                    cleanup()
                    sendResultToOverlay(savedPath)
                    stopSelf()
                }
            }, mainHandler)

            virtualDisplay = projection.createVirtualDisplay(
                "StudyPulseCapture",
                width,
                height,
                density,
                DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
                reader.surface,
                null,
                mainHandler
            )
        } catch (_: Exception) {
            finishWithError()
        }
    }

    private fun finishWithError() {
        if (captured.compareAndSet(false, true)) {
            mainHandler.removeCallbacks(timeoutRunnable)
            cleanup()
            sendResultToOverlay(null)
            stopSelf()
        }
    }

    private fun sendResultToOverlay(path: String?) {
        val intent = Intent(this, OverlayService::class.java).apply {
            action = if (path != null) {
                OverlayService.ACTION_CAPTURE_READY
            } else {
                OverlayService.ACTION_CAPTURE_CANCELLED
            }
            if (path != null) putExtra(OverlayService.EXTRA_IMAGE_PATH, path)
        }
        startService(intent)
    }

    private fun cleanup() {
        try {
            virtualDisplay?.release()
        } catch (_: Exception) {
        }
        virtualDisplay = null

        try {
            imageReader?.close()
        } catch (_: Exception) {
        }
        imageReader = null

        try {
            mediaProjection?.stop()
        } catch (_: Exception) {
        }
        mediaProjection = null
    }

    override fun onDestroy() {
        mainHandler.removeCallbacksAndMessages(null)
        cleanup()
        super.onDestroy()
    }

    companion object {
        private const val NOTIF_ID = 202
        const val EXTRA_RESULT_CODE = "result_code"
        const val EXTRA_RESULT_DATA = "result_data"
        const val EXTRA_LEFT = "crop_left"
        const val EXTRA_TOP = "crop_top"
        const val EXTRA_RIGHT = "crop_right"
        const val EXTRA_BOTTOM = "crop_bottom"
    }
}
