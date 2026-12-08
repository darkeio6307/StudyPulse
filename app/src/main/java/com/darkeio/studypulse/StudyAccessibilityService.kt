package com.darkeio.studypulse

import android.accessibilityservice.AccessibilityService
import android.graphics.Bitmap
import android.graphics.Rect
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.view.Display
import android.view.accessibility.AccessibilityEvent
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.Executors

class StudyAccessibilityService : AccessibilityService() {

    private val worker = Executors.newSingleThreadExecutor()
    private val mainHandler = Handler(Looper.getMainLooper())

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        // Zero background CPU usage
    }

    override fun onInterrupt() {
    }

    override fun onDestroy() {
        if (instance === this) instance = null
        worker.shutdownNow()
        super.onDestroy()
    }

    fun captureRegion(cropRect: Rect, onDone: (File?) -> Unit) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) {
            mainHandler.post { onDone(null) }
            return
        }

        try {
            takeScreenshot(
                Display.DEFAULT_DISPLAY,
                mainExecutor,
                object : TakeScreenshotCallback {
                    override fun onSuccess(screenshot: ScreenshotResult) {
                        val buffer = screenshot.hardwareBuffer
                        val colorSpace = screenshot.colorSpace
                        worker.execute {
                            var savedFile: File? = null
                            var hwBitmap: Bitmap? = null
                            var swBitmap: Bitmap? = null
                            var cropped: Bitmap? = null
                            try {
                                hwBitmap = Bitmap.wrapHardwareBuffer(buffer, colorSpace)
                                if (hwBitmap != null) {
                                    swBitmap = hwBitmap.copy(Bitmap.Config.ARGB_8888, false)
                                    val w = swBitmap.width
                                    val h = swBitmap.height

                                    val left = cropRect.left.coerceIn(0, (w - 2).coerceAtLeast(0))
                                    val top = cropRect.top.coerceIn(0, (h - 2).coerceAtLeast(0))
                                    val right = cropRect.right.coerceIn(left + 1, w)
                                    val bottom = cropRect.bottom.coerceIn(top + 1, h)

                                    val cropW = (right - left).coerceAtLeast(1)
                                    val cropH = (bottom - top).coerceAtLeast(1)

                                    cropped = Bitmap.createBitmap(swBitmap, left, top, cropW, cropH)

                                    val dir = File(cacheDir, "captures")
                                    if (!dir.exists()) dir.mkdirs()
                                    val outFile = File(dir, "circle_crop.png")
                                    FileOutputStream(outFile).use { fos ->
                                        cropped.compress(Bitmap.CompressFormat.PNG, 95, fos)
                                    }
                                    savedFile = outFile
                                }
                            } catch (_: Exception) {
                            } finally {
                                try {
                                    buffer.close()
                                } catch (_: Exception) {
                                }
                                try {
                                    cropped?.recycle()
                                    swBitmap?.recycle()
                                    hwBitmap?.recycle()
                                } catch (_: Exception) {
                                }
                                mainHandler.post { onDone(savedFile) }
                            }
                        }
                    }

                    override fun onFailure(errorCode: Int) {
                        mainHandler.post { onDone(null) }
                    }
                }
            )
        } catch (_: Exception) {
            mainHandler.post { onDone(null) }
        }
    }

    companion object {
        @Volatile
        private var instance: StudyAccessibilityService? = null

        fun isReady(): Boolean = instance != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R

        fun captureInstant(cropRect: Rect, onDone: (File?) -> Unit): Boolean {
            val svc = instance ?: return false
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return false
            svc.captureRegion(cropRect, onDone)
            return true
        }
    }
}
