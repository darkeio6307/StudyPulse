package com.darkeio.studypulse

import android.Manifest
import android.content.ComponentName
import android.content.Context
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
    private lateinit var btnAccessibilityPerm: Button
    private lateinit var btnLocationPerm: Button
    private lateinit var btnMusicPerm: Button
    private lateinit var switchAutoShrink: SwitchCompat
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

    private val locationLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        val granted = results[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            results[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (granted) {
            Toast.makeText(this, "Real-Time Weather enabled!", Toast.LENGTH_SHORT).show()
            notifyOverlayRefresh()
        } else {
            Toast.makeText(this, "Location denied: weather --°C dikhega", Toast.LENGTH_SHORT).show()
        }
        syncUiState()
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
        btnAccessibilityPerm = findViewById(R.id.btnAccessibilityPerm)
        btnLocationPerm = findViewById(R.id.btnLocationPerm)
        btnMusicPerm = findViewById(R.id.btnMusicPerm)
        switchAutoShrink = findViewById(R.id.switchAutoShrink)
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
            setPadding(0, 26, 0, 8)
            setOnClickListener { showTermsDialog(mandatory = false) }
        }

        val watermark = TextView(this).apply {
            text = "StudyPulse v2.0  •  Crafted by Dark_eio (Mohammad Arshad)"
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
            Welcome to StudyPulse v2!
            Developer: Dark_eio (Mohammad Arshad)

            1. Purpose of App
            StudyPulse is a personal educational floating companion for PDF reading, live analog/digital clock, real-time weather, music controls, and instant Circle to Search.

            2. Permissions & Privacy
            • Display Over Other Apps: Renders the floating neon pill and study drawer.
            • Accessibility Service: Used strictly to take an on-demand screenshot when you draw a circle, removing repeated screen-share popups. No keystrokes or personal data are read.
            • Location: Used only to fetch local real-time temperature via Open-Meteo.
            • Notification Access: Detects active music tracks locally for beat animation and playback controls.

            3. Intellectual Property
            © 2026 Dark_eio (Mohammad Arshad). All rights reserved.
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
        val rawPrefs = getSharedPreferences("studypulse_prefs", Context.MODE_PRIVATE)

        btnOverlayPerm.setOnClickListener {
            val intent = Intent(
                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                Uri.parse("package:$packageName")
            )
            startActivity(intent)
        }

        btnAccessibilityPerm.setOnClickListener {
            try {
                Toast.makeText(
                    this,
                    "Installed Apps me 'StudyPulse Instant Circle Search' ON karein",
                    Toast.LENGTH_LONG
                ).show()
                startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
            } catch (_: Exception) {
                Toast.makeText(this, "Settings me Accessibility open karein", Toast.LENGTH_SHORT).show()
            }
        }

        btnLocationPerm.setOnClickListener {
            locationLauncher.launch(
                arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION
                )
            )
        }

        btnMusicPerm.setOnClickListener {
            try {
                startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
            } catch (_: Exception) {
                Toast.makeText(this, "Settings me Notification Access open karein", Toast.LENGTH_SHORT).show()
            }
        }

        switchAutoShrink.setOnCheckedChangeListener { _, isChecked ->
            rawPrefs.edit().putBoolean("auto_shrink", isChecked).apply()
            notifyOverlayRefresh()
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
                Toast.makeText(this, "StudyPulse v2 started! Long-press pill for Circle Search.", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun syncUiState() {
        val rawPrefs = getSharedPreferences("studypulse_prefs", Context.MODE_PRIVATE)
        val hasOverlay = Settings.canDrawOverlays(this)
        val hasAccessibility = isAccessibilityEnabled()
        val hasLocation = hasLocationPermission()
        val hasMusic = isNotificationServiceEnabled()

        tvPermStatus.text = buildString {
            append(if (hasOverlay) "✓ Overlay" else "✗ Overlay")
            append("  •  ")
            append(if (hasAccessibility) "✓ Instant Circle" else "✗ Circle")
            append("\n")
            append(if (hasLocation) "✓ Live Weather" else "✗ Weather")
            append("  •  ")
            append(if (hasMusic) "✓ Music Sync" else "✗ Music")
        }

        btnOverlayPerm.text = if (hasOverlay) "Display Over Apps (Allowed ✓)" else "Allow Display Over Apps"
        btnAccessibilityPerm.text = if (hasAccessibility) "Instant Circle Search (Allowed ✓)" else "Allow Instant Circle Search (No Popup)"
        btnLocationPerm.text = if (hasLocation) "Real-Time Weather (Allowed ✓)" else "Allow Real-Time Weather (Location)"
        btnMusicPerm.text = if (hasMusic) "Music Detection (Allowed ✓)" else "Allow Music Detection & Control"

        switchAutoShrink.isChecked = rawPrefs.getBoolean("auto_shrink", true)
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

    private fun hasLocationPermission(): Boolean {
        val fine = ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        val coarse = ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
        return fine || coarse
    }

    private fun isAccessibilityEnabled(): Boolean {
        if (StudyAccessibilityService.isReady()) return true
        val cn = ComponentName(this, StudyAccessibilityService::class.java)
        val enabled = Settings.Secure.getString(contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES) ?: return false
        return enabled.contains(cn.flattenToString()) || enabled.contains(cn.flattenToShortString())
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
