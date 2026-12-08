package com.darkeio.studypulse

import android.Manifest
import android.content.ComponentName
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.view.ViewGroup
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.SwitchCompat
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat

class MainActivity : AppCompatActivity() {

    private lateinit var prefs: PrefsManager
    private lateinit var tvPermStatus: TextView
    private lateinit var btnOverlayPerm: Button
    private lateinit var btnMusicPerm: Button
    private lateinit var switchShowAnime: SwitchCompat
    private lateinit var switchShowTime: SwitchCompat
    private lateinit var switchKeepAwake: SwitchCompat
    private lateinit var btnPickStudyGif: Button
    private lateinit var btnPickMusicGif: Button
    private lateinit var btnResetGif: Button
    private lateinit var btnStartStop: Button

    private var pickingForMusic = false

    private val gifPicker = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) {
            try {
                contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            } catch (_: Exception) {
            }
            if (pickingForMusic) {
                prefs.musicGifUri = uri.toString()
                Toast.makeText(this, "Music Anime GIF set!", Toast.LENGTH_SHORT).show()
            } else {
                prefs.studyGifUri = uri.toString()
                Toast.makeText(this, "Study Anime GIF set!", Toast.LENGTH_SHORT).show()
            }
            notifyOverlayRefresh()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        prefs = PrefsManager(this)
        bindViews()
        appendBrandingFooter()
        setupListeners()
        requestNotificationPermissionIfNeeded()

        if (!prefs.termsAccepted) {
            showTermsDialog(mandatory = true)
        }
    }

    override fun onResume() {
        super.onResume()
        syncUiState()
    }

    private fun bindViews() {
        tvPermStatus = findViewById(R.id.tvPermStatus)
        btnOverlayPerm = findViewById(R.id.btnOverlayPerm)
        btnMusicPerm = findViewById(R.id.btnMusicPerm)
        switchShowAnime = findViewById(R.id.switchShowAnime)
        switchShowTime = findViewById(R.id.switchShowTime)
        switchKeepAwake = findViewById(R.id.switchKeepAwake)
        btnPickStudyGif = findViewById(R.id.btnPickStudyGif)
        btnPickMusicGif = findViewById(R.id.btnPickMusicGif)
        btnResetGif = findViewById(R.id.btnResetGif)
        btnStartStop = findViewById(R.id.btnStartStop)
    }

    private fun appendBrandingFooter() {
        val contentRoot = findViewById<ViewGroup>(android.R.id.content)
        val rootScroll = contentRoot.getChildAt(0) as? ScrollView
        val container = rootScroll?.getChildAt(0) as? LinearLayout ?: return

        val termsLink = TextView(this).apply {
            text = "View Terms & Conditions • Privacy Policy"
            setTextColor(Color.parseColor("#38BDF8"))
            textSize = 12f
            gravity = Gravity.CENTER
            setPadding(0, 28, 0, 8)
            setOnClickListener { showTermsDialog(mandatory = false) }
        }

        val watermark = TextView(this).apply {
            text = "StudyPulse v1.0  •  Crafted by Dark_eio (Mohammad Arshad)"
            setTextColor(Color.parseColor("#64748B"))
            textSize = 11f
            gravity = Gravity.CENTER
            setPadding(0, 4, 0, 24)
        }

        container.addView(termsLink)
        container.addView(watermark)
    }

    private fun showTermsDialog(mandatory: Boolean) {
        val message = """
            Welcome to StudyPulse!
            Developer: Dark_eio (Mohammad Arshad)

            1. Purpose of App
            StudyPulse is designed as an educational floating companion for reading PDFs, tracking study time, quick formulas, music controls, and on-screen search.

            2. Permissions & Privacy
            • Display Over Other Apps: Used strictly to render the floating clock pill, study drawer, and folding search window.
            • Notification Access: Used locally to detect active music tracks and provide play/pause/skip buttons. No personal messages are collected or stored.
            • Screen Capture (Circle to Search): Captures only the region you circle on demand. Cropped images are stored temporarily in local app cache and never uploaded to developer servers.

            3. User Responsibility
            You agree to use Circle to Search and third-party web services responsibly and in accordance with their respective policies.

            4. Intellectual Property
            © 2026 Dark_eio (Mohammad Arshad). All rights reserved. Redistribution or unauthorized removal of developer credits is prohibited.
        """.trimIndent()

        val builder = AlertDialog.Builder(this)
            .setTitle("Terms & Conditions • StudyPulse")
            .setMessage(message)
            .setCancelable(!mandatory)

        if (mandatory) {
            builder.setPositiveButton("I Agree & Continue") { dialog, _ ->
                prefs.termsAccepted = true
                dialog.dismiss()
            }
            builder.setNegativeButton("Decline & Exit") { _, _ ->
                finishAffinity()
            }
        } else {
            builder.setPositiveButton("Close") { dialog, _ -> dialog.dismiss() }
        }

        builder.show()
    }

    private fun setupListeners() {
        btnOverlayPerm.setOnClickListener {
            val intent = Intent(
                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                Uri.parse("package:$packageName")
            )
            startActivity(intent)
        }

        btnMusicPerm.setOnClickListener {
            try {
                startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
            } catch (_: Exception) {
                Toast.makeText(this, "Settings me Notification Access open karein", Toast.LENGTH_SHORT).show()
            }
        }

        switchShowAnime.setOnCheckedChangeListener { _, isChecked ->
            prefs.showAnime = isChecked
            notifyOverlayRefresh()
        }

        switchShowTime.setOnCheckedChangeListener { _, isChecked ->
            prefs.showTime = isChecked
            notifyOverlayRefresh()
        }

        switchKeepAwake.setOnCheckedChangeListener { _, isChecked ->
            prefs.keepScreenAwake = isChecked
            notifyOverlayRefresh()
        }

        btnPickStudyGif.setOnClickListener {
            pickingForMusic = false
            gifPicker.launch(arrayOf("image/gif", "image/webp", "image/png"))
        }

        btnPickMusicGif.setOnClickListener {
            pickingForMusic = true
            gifPicker.launch(arrayOf("image/gif", "image/webp", "image/png"))
        }

        btnResetGif.setOnClickListener {
            prefs.studyGifUri = null
            prefs.musicGifUri = null
            notifyOverlayRefresh()
            Toast.makeText(this, "Built-in Anime Chibi restored!", Toast.LENGTH_SHORT).show()
        }

        btnStartStop.setOnClickListener {
            if (!prefs.termsAccepted) {
                showTermsDialog(mandatory = true)
                return@setOnClickListener
            }
            if (!Settings.canDrawOverlays(this)) {
                Toast.makeText(this, "Pehle 'Display Over Apps' allow karein!", Toast.LENGTH_SHORT).show()
                btnOverlayPerm.performClick()
                return@setOnClickListener
            }

            if (OverlayService.isRunning) {
                stopService(Intent(this, OverlayService::class.java))
                btnStartStop.text = "Start Floating StudyPulse"
                Toast.makeText(this, "StudyPulse stopped", Toast.LENGTH_SHORT).show()
            } else {
                val intent = Intent(this, OverlayService::class.java)
                ContextCompat.startForegroundService(this, intent)
                btnStartStop.text = "Stop Floating StudyPulse"
                Toast.makeText(this, "StudyPulse started! Ab PDF open karein.", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun syncUiState() {
        val hasOverlay = Settings.canDrawOverlays(this)
        val hasMusic = isNotificationServiceEnabled()

        tvPermStatus.text = buildString {
            append(if (hasOverlay) "✓ Overlay Allowed" else "✗ Overlay Pending")
            append("   |   ")
            append(if (hasMusic) "✓ Music Sync Allowed" else "✗ Music Sync Optional")
        }

        btnOverlayPerm.text = if (hasOverlay) "Display Over Apps (Allowed ✓)" else "Allow Display Over Apps"
        btnMusicPerm.text = if (hasMusic) "Music Detection (Allowed ✓)" else "Allow Music Detection & Control"

        switchShowAnime.isChecked = prefs.showAnime
        switchShowTime.isChecked = prefs.showTime
        switchKeepAwake.isChecked = prefs.keepScreenAwake

        btnStartStop.text = if (OverlayService.isRunning) {
            "Stop Floating StudyPulse"
        } else {
            "Start Floating StudyPulse"
        }
    }

    private fun notifyOverlayRefresh() {
        if (OverlayService.isRunning) {
            val intent = Intent(this, OverlayService::class.java).apply {
                action = OverlayService.ACTION_REFRESH_UI
            }
            startService(intent)
        }
    }

    private fun isNotificationServiceEnabled(): Boolean {
        val cn = ComponentName(this, MediaListenerService::class.java)
        val flat = Settings.Secure.getString(contentResolver, "enabled_notification_listeners") ?: return false
        return flat.contains(cn.flattenToString()) || flat.contains(packageName)
    }

    private fun requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED
            ) {
                ActivityCompat.requestPermissions(
                    this,
                    arrayOf(Manifest.permission.POST_NOTIFICATIONS),
                    101
                )
            }
        }
    }
}
