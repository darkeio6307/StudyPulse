package com.darkeio.studypulse

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.media.projection.MediaProjectionManager
import android.os.Bundle
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat

class ScreenCaptureActivity : AppCompatActivity() {

    private var cropLeft = 0
    private var cropTop = 0
    private var cropRight = 0
    private var cropBottom = 0

    private val projectionLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val data = result.data
        if (result.resultCode == Activity.RESULT_OK && data != null) {
            val captureIntent = Intent(this, CaptureService::class.java).apply {
                putExtra(CaptureService.EXTRA_RESULT_CODE, result.resultCode)
                putExtra(CaptureService.EXTRA_RESULT_DATA, data)
                putExtra(CaptureService.EXTRA_LEFT, cropLeft)
                putExtra(CaptureService.EXTRA_TOP, cropTop)
                putExtra(CaptureService.EXTRA_RIGHT, cropRight)
                putExtra(CaptureService.EXTRA_BOTTOM, cropBottom)
            }
            ContextCompat.startForegroundService(this, captureIntent)
        } else {
            Toast.makeText(this, "Screen capture cancelled", Toast.LENGTH_SHORT).show()
            notifyCancelled()
        }
        finish()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        cropLeft = intent.getIntExtra(CaptureService.EXTRA_LEFT, 0)
        cropTop = intent.getIntExtra(CaptureService.EXTRA_TOP, 0)
        cropRight = intent.getIntExtra(CaptureService.EXTRA_RIGHT, 0)
        cropBottom = intent.getIntExtra(CaptureService.EXTRA_BOTTOM, 0)

        try {
            val mpm = getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
            projectionLauncher.launch(mpm.createScreenCaptureIntent())
        } catch (_: Exception) {
            notifyCancelled()
            finish()
        }
    }

    private fun notifyCancelled() {
        val intent = Intent(this, OverlayService::class.java).apply {
            action = OverlayService.ACTION_CAPTURE_CANCELLED
        }
        startService(intent)
    }
}
