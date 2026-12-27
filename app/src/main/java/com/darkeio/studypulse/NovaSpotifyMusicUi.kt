package com.darkeio.studypulse

import android.app.Activity
import android.app.Dialog
import android.graphics.drawable.ColorDrawable
import android.view.Window
import android.view.WindowManager
import android.annotation.SuppressLint
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorFilter
import android.graphics.LinearGradient
import android.graphics.RadialGradient
import android.graphics.Matrix
import android.graphics.Outline
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PathMeasure
import android.graphics.PixelFormat
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.SweepGradient
import android.graphics.Typeface
import android.graphics.drawable.ClipDrawable
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.LayerDrawable
import android.net.Uri
import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import android.os.Looper
import android.text.Editable
import android.text.SpannableString
import android.text.Spanned
import android.text.TextUtils
import android.text.TextWatcher
import android.text.style.ForegroundColorSpan
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.ViewOutlineProvider
import android.animation.ValueAnimator
import android.view.animation.DecelerateInterpolator
import android.view.animation.LinearInterpolator
import android.view.animation.OvershootInterpolator
import android.view.inputmethod.EditorInfo
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.widget.SwitchCompat
import com.bumptech.glide.Glide
import com.bumptech.glide.load.DecodeFormat
import com.bumptech.glide.load.engine.DiskCacheStrategy
import com.bumptech.glide.load.resource.bitmap.CenterCrop
import com.bumptech.glide.load.resource.bitmap.RoundedCorners
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/**
 * NovaSpotifyMusicUi v2.0 — Flagship NovaMusic x Spotify Experience (0% Lag)
 * - Pure Spotify Bottom Bar (Home | Search | Your Library | Rooms) + Clean Top-Left Back Arrow (<-)
 * - Custom Vector Icons on Quick Grid (ZERO single-letter O/L/U/P boxes!)
 * - Animated Glassmorphism 3-Dots Context Popup anchored right beside the tapped 3-dots icon!
 * - Scrollable Full-Screen Spotify Now-Playing Screen with Live Lyrics Card (auto-hides if unavailable) + Song Info + Inline Queue!
 * - Dedicated Editable Music Profile & Taste Engine Studio (Languages 95/5->60/40, Mood Lock, Top Artists Edit, Blocked Reset)
 * - Spotify-Style Search History (Recent searches + songs with artwork & clear)
 * - Editable Glass "Up Next Queue" Sheet (Move Up / Move Down / Remove / Promote / Clear)
 * - GPU-only scaleX mini-player progress bar & signature-diffed rendering (0% Lag!)
 */
class NovaSpotifyMusicUi(
    private val activity: Activity,
    private val prefs: PrefsManager,
    private val statusBarTopPx: Int,
    private val onExitToAppHome: () -> Unit,
    private val onOpenLiveRooms: (Int) -> Unit,
    private val onPreWarmRooms: () -> Unit = {},
    private val onDownloadTrack: (NovaTrack) -> Unit,
    private val onOpenApiDialog: () -> Unit,
    private val getLocalSongs: () -> List<NovaTrack>,
    private val requestLoadLocalSongs: () -> Unit,
    private val onToggleAutoNext: () -> Unit,
    private val onCycleSleepTimer: () -> Unit,
    private val onCycleSoundFx: () -> Unit,
    private val isOnlyMusicMode: () -> Boolean = { false },
    private val onSetOnlyMusicMode: (Boolean) -> Unit = {},
    private val onJoinRoomCode: (String) -> Unit = {},
    private val onPickProfilePhoto: () -> Unit = {},
    private val onOpenAdminGivePremium: () -> Unit = {},
    private val onRequestMicPermission: (((Boolean) -> Unit)) -> Unit = { cb ->
        ActivityCompat.requestPermissions(activity, arrayOf(Manifest.permission.RECORD_AUDIO), 4491)
        cb(false)
    },
    private val onFallbackSystemVoiceSearch: (((String) -> Unit)) -> Unit = {},
    private val onLogoutAccount: () -> Unit = {}
) {
    private val SP_BG = Color.parseColor("#0B0C10")
    private val SP_CARD = Color.parseColor("#15171E")
    private val SP_CARD_2 = Color.parseColor("#20232D")
    private val SP_GREEN = Color.parseColor("#1ED760")
    private val SP_SUB = Color.parseColor("#9DA3B4")
    private val AI_CARD_BG = Color.parseColor("#11141D")
    private val AI_GOLD = Color.parseColor("#D4AF37")
    private val AI_GOLD_TEXT = Color.parseColor("#E8CC6F")
    private val NOVA_WAVE_ROW_TAG = "nova_wave_row"

    private val mainHandler = Handler(Looper.getMainLooper())
    private val d = activity.resources.displayMetrics.density
    private fun dp(v: Int): Int = (v * d).toInt()

    lateinit var rootOverlay: FrameLayout
        private set

    // Sub-pages: 0=Home, 1=Search, 2=Your Library, 3=Owner Playlist, 4=Music Profile & Editable Taste Engine
    private var subPage = 0
    private var homeChip = "ALL"

    private lateinit var pageHome: FrameLayout
    private lateinit var pageHomeScroll: TactileWaveScrollView
    private lateinit var homeHeaderDock: LinearLayout
    private lateinit var searchHeaderDock: LinearLayout
    private lateinit var libHeaderDock: LinearLayout
    private lateinit var libHeaderCapsule: LinearLayout
    private lateinit var headerAvatarRing: NovaAvatarRefreshRingLayout
    private lateinit var tvHomeBrandTitle: TextView
    private lateinit var homeRefreshWaveDots: NovaRefreshingWaveDotsView
    private var isHomeRefreshing = false
    private var refreshStartedAtMs = 0L
    private var currentBrandTitleMode = "BRAND"
    private var pullRefreshSafetyRunnable: Runnable? = null
    private var pullRefreshFinishDelayRunnable: Runnable? = null
    private var brandTitleResetRunnable: Runnable? = null
    private var blockedSubFilter = "ALL"
    private lateinit var pageSearch: FrameLayout
    private lateinit var pageSearchScroll: ScrollView
    private lateinit var pageLibrary: FrameLayout
    private lateinit var pageLibraryScroll: TactileWaveScrollView
    private lateinit var pageOwnerDetail: ScrollView
    private lateinit var pageProfileTaste: ScrollView
    private lateinit var pageAlbumDetail: ScrollView
    private lateinit var albumDetailContent: LinearLayout
    private lateinit var ivAlbumDetailArt: ImageView
    private lateinit var tvAlbumDetailTitle: TextView
    private lateinit var tvAlbumDetailSub: TextView
    private lateinit var btnAlbumPlayAll: LinearLayout
    private lateinit var tvAlbumPlayAllLbl: TextView
    private lateinit var btnAlbumShuffleAll: FrameLayout
    private lateinit var btnAlbumSaveLibrary: LinearLayout
    private lateinit var tvAlbumSaveLbl: TextView
    private lateinit var albumDetailList: LinearLayout
    private var activeAlbumTracks: List<NovaTrack> = emptyList()
    private var activeDetailTitle: String = "Playlist"
    private var activeDetailIsPlaylist: Boolean = false
    private val albumRowHolders = LinkedHashMap<String, SpRowHolder>()

    private lateinit var btnHomeBack: View
    private lateinit var btnSearchBack: View
    private lateinit var btnLibBack: View
    private lateinit var friendBadgeDot: View
    private var friendZoneOverlay: FrameLayout? = null
    private var friendZoneInnerOverlay: FrameLayout? = null
    private var refreshFriendZoneFn: (() -> Unit)? = null
    private var hostParentFrame: FrameLayout? = null
    private val musicFrostedDrawables = ArrayList<NovaChatEngine.LiveFrostedGlassDrawable>()
    private var bottomBarFrostedGlass: NovaChatEngine.LiveFrostedGlassDrawable? = null
    private var miniBarFrostedGlass: NovaChatEngine.LiveFrostedGlassDrawable? = null
    private var homeHeaderFrostedGlass: NovaChatEngine.LiveFrostedGlassDrawable? = null
    private var searchHeaderFrostedGlass: NovaChatEngine.LiveFrostedGlassDrawable? = null
    private var libHeaderFrostedGlass: NovaChatEngine.LiveFrostedGlassDrawable? = null

    // Real-Life Astronomical Moon Avatar (9:00 PM - 5:00 AM + Session-Only Preview)
    // Replaces ONLY the circular header PFP with a photorealistic real-time lunar phase globe at night!
    private var nightHeaderClockRunnable: Runnable? = null
    private var cachedMoonAvatarBmp: Bitmap? = null
    private var cachedMoonAvatarPhaseKey: Int = -1
    private var moonAvatarPreviewActive: Boolean = false
    private var legacyMoonPreviewCleaned: Boolean = false

    private fun isNightHeaderFeatureEnabled(): Boolean =
        musicFeedCachePrefs().getBoolean("night_header_enabled_v1", true)

    private fun setNightHeaderFeatureEnabled(enabled: Boolean) {
        musicFeedCachePrefs().edit()
            .putBoolean("night_header_enabled_v1", enabled)
            .remove("night_header_preview_v1")
            .apply()
        if (!enabled) moonAvatarPreviewActive = false
        syncNightHeaderThemeNow()
    }

    private fun isNightHeaderPreviewEnabled(): Boolean {
        // Wipe any old persisted preview flag so the Moon NEVER gets stuck ON during daytime!
        if (!legacyMoonPreviewCleaned) {
            legacyMoonPreviewCleaned = true
            try {
                if (musicFeedCachePrefs().contains("night_header_preview_v1")) {
                    musicFeedCachePrefs().edit().remove("night_header_preview_v1").apply()
                }
            } catch (_: Throwable) {}
        }
        return moonAvatarPreviewActive
    }

    private fun setNightHeaderPreviewEnabled(enabled: Boolean) {
        moonAvatarPreviewActive = enabled
        try { musicFeedCachePrefs().edit().remove("night_header_preview_v1").apply() } catch (_: Throwable) {}
        syncNightHeaderThemeNow()
    }

    private fun isCurrentClockNightWindow(): Boolean {
        val cal = Calendar.getInstance()
        val hr = cal.get(Calendar.HOUR_OF_DAY)
        return hr >= 21 || hr < 5
    }

    private fun isNightHeaderActiveNow(): Boolean {
        if (!isNightHeaderFeatureEnabled()) return false
        return isNightHeaderPreviewEnabled() || isCurrentClockNightWindow()
    }

    private data class MoonAstronomicalInfo(
        val phase: Double,          // 0.0 = New Moon (Amavasya), 0.5 = Full Moon (Purnima)
        val illumination: Double,   // 0.0 .. 1.0
        val isAmavasya: Boolean,    // < 3.2% lit
        val phaseName: String
    )

    private fun computeRealMoonInfo(nowMs: Long = System.currentTimeMillis()): MoonAstronomicalInfo {
        // Offline J2000 synodic lunar cycle (29.53058867 days from 2000-01-06 18:14 UTC New Moon)
        val synodicDays = 29.53058867
        val refNewMoonMs = 947182440000L
        val daysSince = (nowMs - refNewMoonMs) / 86_400_000.0
        val rawCycle = (daysSince % synodicDays) / synodicDays
        val phase = if (rawCycle < 0.0) rawCycle + 1.0 else rawCycle
        val illum = (1.0 - kotlin.math.cos(phase * Math.PI * 2.0)) * 0.5
        val isAmavasya = illum < 0.032

        val name = when {
            isAmavasya -> "Amavasya (New Moon)"
            phase < 0.22 -> "Waxing Crescent"
            phase < 0.28 -> "First Quarter"
            phase < 0.465 -> "Waxing Gibbous"
            phase <= 0.535 -> "Purnima (Full Moon)"
            phase < 0.72 -> "Waning Gibbous"
            phase < 0.78 -> "Last Quarter"
            else -> "Waning Crescent"
        }
        return MoonAstronomicalInfo(phase, illum, isAmavasya, name)
    }

    private fun recycleMoonAvatarBitmap() {
        val b = cachedMoonAvatarBmp
        cachedMoonAvatarBmp = null
        cachedMoonAvatarPhaseKey = -1
        if (b != null && !b.isRecycled) {
            try { b.recycle() } catch (_: Throwable) {}
        }
    }

    /**
     * Renders a crisp 144x144 telescope-grade Real-Life Moon bitmap ONCE per lunar phase step:
     * - Authentic lunar maria basins (Oceanus Procellarum, Mare Imbrium, Mare Serenitatis, Tranquillitatis, Crisium)
     * - Realistic Tycho & Copernicus bright highland ejecta + subtle micro-crater regolith texture
     * - Exact spherical Lommel-Seeliger + Lambertian terminator lighting + subtle earthshine on dark limb
     * - Zero ongoing CPU/GPU cost (cached Bitmap drawn inside the existing circular PFP ImageView!)
     */
    private fun getOrBuildRealMoonAvatarBitmap(info: MoonAstronomicalInfo): Bitmap? {
        val phaseKey = (info.phase * 180.0).toInt().coerceIn(0, 179)
        val existing = cachedMoonAvatarBmp
        if (existing != null && !existing.isRecycled && cachedMoonAvatarPhaseKey == phaseKey) {
            return existing
        }
        recycleMoonAvatarBitmap()
        val sz = 192
        val bmp = try { Bitmap.createBitmap(sz, sz, Bitmap.Config.ARGB_8888) } catch (_: Throwable) { return null }
        val cx = (sz - 1) * 0.5
        val cy = (sz - 1) * 0.5
        // Larger, floating telescope-grade lunar sphere with transparent soft moonlight halo (ZERO black box!)
        val r = sz * 0.395

        // Sun direction in lunar plane: phase 0=new (behind), 0.25=right lit, 0.5=full (front), 0.75=left lit
        val theta = info.phase * Math.PI * 2.0
        val sx = kotlin.math.sin(theta)
        val szDir = -kotlin.math.cos(theta)
        val pixels = IntArray(sz * sz)

        // Authentic major lunar maria (dark basalt plains): (cx, cy, rx, ry, darkness)
        val maria = arrayOf(
            doubleArrayOf(-0.34, -0.06, 0.34, 0.44, 0.32), // Oceanus Procellarum
            doubleArrayOf(-0.18, -0.34, 0.28, 0.24, 0.30), // Mare Imbrium
            doubleArrayOf(0.16, -0.26, 0.22, 0.20, 0.28),  // Mare Serenitatis
            doubleArrayOf(0.28, 0.04, 0.24, 0.22, 0.29),   // Mare Tranquillitatis
            doubleArrayOf(0.42, 0.24, 0.16, 0.18, 0.23),   // Mare Fecunditatis
            doubleArrayOf(0.56, -0.18, 0.12, 0.11, 0.26),  // Mare Crisium
            doubleArrayOf(-0.16, 0.24, 0.22, 0.18, 0.22),  // Mare Nubium
            doubleArrayOf(-0.38, 0.30, 0.14, 0.14, 0.20)   // Mare Humorum
        )

        // Crisp crater basins & sunlit rims: (cx, cy, rad, depth)
        val craters = arrayOf(
            doubleArrayOf(-0.10, 0.56, 0.098, 0.13), // Tycho
            doubleArrayOf(-0.22, -0.08, 0.088, 0.11), // Copernicus
            doubleArrayOf(-0.42, 0.04, 0.068, 0.09),  // Kepler
            doubleArrayOf(0.06, -0.44, 0.078, 0.10),  // Plato
            doubleArrayOf(0.32, -0.42, 0.072, 0.09),  // Aristoteles
            doubleArrayOf(0.18, 0.34, 0.088, 0.10)    // Theophilus
        )

        for (y in 0 until sz) {
            val dy = (y - cy) / r
            val dy2 = dy * dy
            val row = y * sz
            for (x in 0 until sz) {
                val dx = (x - cx) / r
                val dist2 = dx * dx + dy2

                if (dist2 >= 1.0) {
                    // Pure transparent moonlight aura that blends seamlessly onto the dark frosted glass header!
                    val dNorm = kotlin.math.sqrt(dist2)
                    if (dNorm < 1.26) {
                        val glow = ((1.26 - dNorm) / 0.26).coerceIn(0.0, 1.0)
                        val dirBias = (0.45 + 0.55 * ((dx / dNorm) * sx + 0.55).coerceIn(0.0, 1.0))
                        val auraStrength = glow * glow * glow * (0.20 + 0.42 * info.illumination) * dirBias
                        val aOut = (auraStrength * 255.0).toInt().coerceIn(0, 190)
                        if (aOut > 1) {
                            pixels[row + x] = (aOut shl 24) or (214 shl 16) or (228 shl 8) or 255
                        }
                    }
                    continue
                }

                val edgeDist = kotlin.math.sqrt(dist2)
                val edgeAlpha = ((1.0 - edgeDist) / 0.042).coerceIn(0.0, 1.0)
                val nz = kotlin.math.sqrt((1.0 - dist2).coerceAtLeast(0.0))

                // Spherical lunar illumination (crisp terminator + Lommel-Seeliger limb brightness)
                val dot = dx * sx + nz * szDir
                val rawLit = ((dot + 0.05) / 0.145).coerceIn(0.0, 1.0)
                val smoothLit = rawLit * rawLit * (3.0 - 2.0 * rawLit)
                val lambert = dot.coerceAtLeast(0.0)
                val lommel = if (lambert > 0.0001) {
                    (lambert / (lambert + nz * 0.42 + 0.14)).coerceIn(0.0, 1.0)
                } else 0.0
                val lightFactor = (smoothLit * (0.36 + 0.64 * lommel)).coerceIn(0.0, 1.0)

                // Realistic lunar albedo: bright highlands + dark basalt maria + micro-regolith grain + craters
                var mariaDark = 0.0
                for (m in maria) {
                    val mx = (dx - m[0]) / m[2]
                    val my = (dy - m[1]) / m[3]
                    mariaDark += kotlin.math.exp(-(mx * mx + my * my) * 1.48) * m[4]
                }

                val n1 = kotlin.math.sin(dx * 11.3 + dy * 7.9) * kotlin.math.cos(dy * 13.1 - dx * 5.7)
                val n2 = kotlin.math.sin(dx * 25.7 - dy * 21.3 + n1 * 1.6) * kotlin.math.cos(dx * 19.4 + dy * 29.1)
                val n3 = kotlin.math.sin(dx * 54.0 + dy * 48.0) * 0.5
                val grain = (n1 * 0.045 + n2 * 0.032 + n3 * 0.016)

                var craterMod = 0.0
                for (cr in craters) {
                    val cdx = dx - cr[0]
                    val cdy = dy - cr[1]
                    val cd = kotlin.math.sqrt(cdx * cdx + cdy * cdy) / cr[2]
                    if (cd < 1.35) {
                        if (cd < 0.78) {
                            craterMod -= (1.0 - cd / 0.78) * cr[3] * 0.58
                        } else {
                            val rim = 1.0 - kotlin.math.abs(cd - 0.96) / 0.39
                            craterMod += rim.coerceAtLeast(0.0) * cr[3] * 0.88
                        }
                    }
                }
                val tyDist = kotlin.math.sqrt((dx + 0.10) * (dx + 0.10) + (dy - 0.56) * (dy - 0.56))
                val tyGlow = kotlin.math.exp(-tyDist * tyDist * 15.0) * 0.13

                val albedo = (1.06 - mariaDark.coerceAtMost(0.38) + grain * 1.15 + craterMod * 1.15 + tyGlow).coerceIn(0.56, 1.18)
                val limb = 0.88 + 0.12 * nz
                val earthshine = if (info.isAmavasya) {
                    val rimSilver = ((edgeDist - 0.84) / 0.16).coerceIn(0.0, 1.0) * 0.34
                    0.12 + rimSilver
                } else {
                    0.11
                }
                val finalLuma = (earthshine + (1.0 - earthshine) * lightFactor) * albedo * limb

                // High-contrast crisp pearl-ivory sunlit moon + subtle silver-blue dark side
                val outR = (255.0 * finalLuma).toInt().coerceIn(0, 255)
                val outG = (252.0 * finalLuma).toInt().coerceIn(0, 255)
                val outB = (242.0 * finalLuma + 28.0 * (1.0 - lightFactor)).toInt().coerceIn(0, 255)
                val outA = ((edgeAlpha * edgeAlpha) * 255.0).toInt().coerceIn(0, 255)
                pixels[row + x] = (outA shl 24) or (outR shl 16) or (outG shl 8) or outB
            }
        }
        bmp.setPixels(pixels, 0, sz, 0, 0, sz, sz)
        cachedMoonAvatarBmp = bmp
        cachedMoonAvatarPhaseKey = phaseKey
        return bmp
    }

    private fun bindHeaderAvatarVisual() {
        if (!::ivHeaderAvatar.isInitialized) return
        val nightNow = isNightHeaderActiveNow()
        if (::headerAvatarRing.isInitialized) {
            headerAvatarRing.setNightMoonMode(nightNow)
            val targetPx = dp(if (nightNow) 40 else 38)
            val lp = headerAvatarRing.layoutParams as? LinearLayout.LayoutParams
            if (lp != null && (lp.width != targetPx || lp.height != targetPx)) {
                lp.width = targetPx
                lp.height = targetPx
                lp.marginEnd = dp(10)
                headerAvatarRing.layoutParams = lp
            }
            val padPx = if (nightNow) 0 else dp(3)
            if (headerAvatarRing.paddingLeft != padPx) {
                headerAvatarRing.setPadding(padPx, padPx, padPx, padPx)
            }
        }
        if (nightNow) {
            val moonBmp = getOrBuildRealMoonAvatarBitmap(computeRealMoonInfo())
            if (moonBmp != null && !moonBmp.isRecycled) {
                try { Glide.with(activity).clear(ivHeaderAvatar) } catch (_: Throwable) {}
                ivHeaderAvatar.clipToOutline = false
                ivHeaderAvatar.scaleType = ImageView.ScaleType.FIT_CENTER
                ivHeaderAvatar.setImageBitmap(moonBmp)
                return
            }
        }
        clipCircle(ivHeaderAvatar)
        ivHeaderAvatar.scaleType = ImageView.ScaleType.CENTER_CROP
        loadThumb(ivHeaderAvatar, prefs.devPhotoUri?.takeIf { it.isNotBlank() }, 96)
    }

    private fun syncNightHeaderThemeNow() {
        val nightNow = isNightHeaderActiveNow()
        bindHeaderAvatarVisual()
        if (::tvHomeBrandTitle.isInitialized && currentBrandTitleMode == "BRAND") {
            tvHomeBrandTitle.text = buildBrandTitleSpan()
            tvHomeBrandTitle.letterSpacing = 0.01f
        }
        homeHeaderFrostedGlass?.updateStyle(
            newCornerRadiusPx = dp(27).toFloat(),
            newTintColor = if (nightNow) Color.parseColor("#84081024") else Color.parseColor("#78121622"),
            newStrokeColor = if (nightNow) Color.parseColor("#4DBFDBFE") else Color.parseColor("#3DFFFFFF"),
            newStrokeWidthPx = dp(1).toFloat()
        )
        homeHeaderFrostedGlass?.scheduleRefresh(true)
    }

    private fun startNightHeaderClockWatcher() {
        stopNightHeaderClockWatcher()
        val r = object : Runnable {
            override fun run() {
                if (activity.isFinishing || activity.isDestroyed) return
                if (::rootOverlay.isInitialized && rootOverlay.visibility == View.VISIBLE) {
                    syncNightHeaderThemeNow()
                    mainHandler.postDelayed(this, 60_000L)
                }
            }
        }
        nightHeaderClockRunnable = r
        mainHandler.postDelayed(r, 60_000L)
    }

    private fun stopNightHeaderClockWatcher() {
        nightHeaderClockRunnable?.let { mainHandler.removeCallbacks(it) }
        nightHeaderClockRunnable = null
    }

    private fun activeMusicBackdropViews(): List<View> {
        val active: View? = when (subPage) {
            0 -> if (::pageHomeScroll.isInitialized) pageHomeScroll else null
            1 -> if (::pageSearchScroll.isInitialized) pageSearchScroll else null
            2 -> if (::pageLibraryScroll.isInitialized) pageLibraryScroll else null
            3 -> if (::pageOwnerDetail.isInitialized) pageOwnerDetail else null
            4 -> if (::pageProfileTaste.isInitialized) pageProfileTaste else null
            5 -> if (::pageAlbumDetail.isInitialized) pageAlbumDetail else null
            else -> null
        }
        return listOfNotNull(active)
    }

    private fun refreshMusicFrostedBlur(force: Boolean = false) {
        if (!::rootOverlay.isInitialized || rootOverlay.visibility != View.VISIBLE) return
        NovaMotionEngine.ensureGraphicsLoaded(activity)
        if (!NovaMotionEngine.isLiveBlurEnabled(activity)) {
            for (fg in musicFrostedDrawables) fg.pauseAndTrim()
            return
        }
        when (subPage) {
            0 -> homeHeaderFrostedGlass?.scheduleRefresh(force)
            1 -> searchHeaderFrostedGlass?.scheduleRefresh(force)
            2 -> libHeaderFrostedGlass?.scheduleRefresh(force)
        }
        bottomBarFrostedGlass?.scheduleRefresh(force)
        if (::miniBar.isInitialized && miniBar.visibility == View.VISIBLE) {
            miniBarFrostedGlass?.scheduleRefresh(force)
        }
    }

    private fun attachScrollBlurHook(sv: ScrollView) {
        sv.setOnScrollChangeListener { _, _, _, _, _ ->
            refreshMusicFrostedBlur(false)
        }
    }

    private fun attachUniversalSwipeToQueue(row: View, track: NovaTrack) {
        attachRowHoldToPeekAndSwipeQueue(
            row = row,
            trackProvider = { track },
            onSwipeQueue = {
                val pos = NovaSpotifyTasteEngine.addToQueue(track)
                NovaMotionEngine.flyCardToQueue(row, if (::miniBar.isInitialized) miniBar else null, SP_GREEN)
                NovaMotionEngine.showGlassToast(
                    activity = activity,
                    message = "Queued #$pos • ${track.title}",
                    accentColor = SP_GREEN,
                    bottomClearanceDp = if (::miniBar.isInitialized && miniBar.visibility == View.VISIBLE) 176 else 112,
                    undoLabel = "View",
                    onUndo = { showEditableQueueSheet() }
                )
            }
        )
    }

    private fun buildHoldToPeekPillOverlay() {
        peekPillHost = FrameLayout(activity).apply {
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
            visibility = View.GONE
            isClickable = false
            isFocusable = false
        }
        peekPillCard = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            background = GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                intArrayOf(Color.parseColor("#F5141926"), Color.parseColor("#FA0B0E17"))
            ).apply {
                cornerRadius = dp(20).toFloat()
                setStroke(dp(1), Color.parseColor("#881ED760"))
            }
            elevation = dp(18).toFloat()
            setPadding(dp(11), dp(9), dp(12), dp(8))
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.TOP
            ).apply {
                marginStart = dp(16)
                marginEnd = dp(16)
                topMargin = resolveTopInsetPx() + dp(66)
            }
        }
        val topRow = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        ivPeekArt = ImageView(activity).apply {
            layoutParams = LinearLayout.LayoutParams(dp(42), dp(42)).apply { marginEnd = dp(11) }
            scaleType = ImageView.ScaleType.CENTER_CROP
        }
        clipRounded(ivPeekArt, 9)

        val txtCol = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp(8) }
        }
        val tagRow = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        tagRow.addView(View(activity).apply {
            layoutParams = LinearLayout.LayoutParams(dp(6), dp(6)).apply { marginEnd = dp(5) }
            background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(SP_GREEN) }
        })
        tagRow.addView(TextView(activity).apply {
            text = "HOLD-TO-PEEK"
            setTextColor(SP_GREEN)
            textSize = 9.2f
            setTypeface(null, Typeface.BOLD)
            letterSpacing = 0.08f
        })
        tvPeekTitle = TextView(activity).apply {
            text = ""
            setTextColor(Color.WHITE)
            textSize = 13.6f
            setTypeface(null, Typeface.BOLD)
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
            setPadding(0, dp(1), 0, 0)
        }
        tvPeekStatus = TextView(activity).apply {
            text = "Loading hook..."
            setTextColor(SP_SUB)
            textSize = 10.6f
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
        }
        txtCol.addView(tagRow)
        txtCol.addView(tvPeekTitle)
        txtCol.addView(tvPeekStatus)

        peekEqBars = NovaMotionEngine.LiveEqBarsView(activity, SP_GREEN).apply {
            layoutParams = LinearLayout.LayoutParams(dp(18), dp(16))
            isPlayingLive = false
        }
        topRow.addView(ivPeekArt)
        topRow.addView(txtCol)
        topRow.addView(peekEqBars)
        peekPillCard.addView(topRow)

        val progTrack = FrameLayout(activity).apply {
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(3)).apply {
                topMargin = dp(8)
            }
            background = GradientDrawable().apply {
                cornerRadius = dp(2).toFloat()
                setColor(Color.parseColor("#26FFFFFF"))
            }
        }
        peekProgFill = View(activity).apply {
            layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
            background = GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT,
                intArrayOf(SP_GREEN, Color.parseColor("#38BDF8"))
            ).apply { cornerRadius = dp(2).toFloat() }
            pivotX = 0f
            scaleX = 0.02f
        }
        progTrack.addView(peekProgFill)
        peekPillCard.addView(progTrack)
        peekPillHost.addView(peekPillCard)
    }

    private fun showPeekPill(track: NovaTrack) {
        if (!::peekPillHost.isInitialized) return
        (peekPillCard.layoutParams as? FrameLayout.LayoutParams)?.let { lp ->
            lp.topMargin = resolveTopInsetPx() + dp(66)
            peekPillCard.layoutParams = lp
        }
        loadTrackThumb(ivPeekArt, track, 96, cornerDp = 9)
        tvPeekTitle.text = track.title
        tvPeekStatus.text = "${track.artist} • Loading 15s hook..."
        peekEqBars.isPlayingLive = true
        peekProgFill.pivotX = 0f
        peekProgFill.scaleX = 0.02f
        peekPillHost.bringToFront()
        peekPillHost.visibility = View.VISIBLE
        peekPillCard.animate().cancel()
        peekPillCard.alpha = 0f
        peekPillCard.scaleX = 0.90f
        peekPillCard.scaleY = 0.90f
        peekPillCard.translationY = -dp(12).toFloat()
        peekPillCard.animate()
            .alpha(1f).scaleX(1f).scaleY(1f).translationY(0f)
            .setDuration(175L)
            .setInterpolator(OvershootInterpolator(1.2f))
            .start()
    }

    private fun hidePeekPill() {
        if (!::peekPillHost.isInitialized) return
        peekEqBars.isPlayingLive = false
        activePeekedCoverView?.let { cov ->
            cov.animate().cancel()
            cov.animate().scaleX(1f).scaleY(1f).setDuration(150L).setInterpolator(OvershootInterpolator(1.4f)).start()
        }
        activePeekedCoverView = null
        if (peekPillHost.visibility != View.VISIBLE) return
        peekPillCard.animate().cancel()
        peekPillCard.animate()
            .alpha(0f).scaleX(0.92f).scaleY(0.92f).translationY(-dp(8).toFloat())
            .setDuration(130L)
            .setInterpolator(DecelerateInterpolator())
            .withEndAction {
                peekPillHost.visibility = View.GONE
                peekPillCard.alpha = 1f; peekPillCard.scaleX = 1f; peekPillCard.scaleY = 1f; peekPillCard.translationY = 0f
            }
            .start()
    }

    private fun stopAndHidePeekPreview() {
        NovaMusicEngine.stopPeekPreview()
        hidePeekPill()
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun attachRowHoldToPeekAndSwipeQueue(
        row: View,
        trackProvider: () -> NovaTrack?,
        onSwipeQueue: () -> Unit
    ) {
        val holdJitterPx = dp(18).toFloat()
        val swipeStartPx = dp(14).toFloat()
        val swipeMaxPx = dp(76).toFloat()
        val swipeTriggerPx = dp(46).toFloat()
        var downX = 0f
        var downY = 0f
        var moved = false
        var peeking = false
        var swipingQueue = false
        var swipeHapticDone = false
        var holdTask: Runnable? = null

        row.setOnTouchListener { v, ev ->
            when (ev.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    downX = ev.rawX; downY = ev.rawY
                    moved = false
                    peeking = false
                    swipingQueue = false
                    swipeHapticDone = false
                    holdTask?.let { mainHandler.removeCallbacks(it) }
                    val t = Runnable {
                        if (moved || swipingQueue) return@Runnable
                        val trk = trackProvider() ?: return@Runnable
                        peeking = true
                        v.parent?.requestDisallowInterceptTouchEvent(true)
                        v.cancelLongPress()
                        v.isPressed = false
                        v.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                        activePeekedCoverView = v
                        v.animate().cancel()
                        v.animate().scaleX(1.028f).scaleY(1.028f).setDuration(130L).setInterpolator(OvershootInterpolator(1.4f)).start()
                        showPeekPill(trk)
                        NovaMusicEngine.startPeekPreview(activity, trk) { active, status, frac ->
                            if (active && peeking) {
                                tvPeekStatus.text = status
                                peekProgFill.pivotX = 0f
                                peekProgFill.scaleX = frac.coerceIn(0.02f, 1f)
                            } else if (!active) {
                                peeking = false
                                hidePeekPill()
                            }
                        }
                    }
                    holdTask = t
                    mainHandler.postDelayed(t, 260L)
                    false
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = ev.rawX - downX
                    val dy = ev.rawY - downY
                    if (peeking) return@setOnTouchListener true
                    if (!swipingQueue && kotlin.math.abs(dx) > swipeStartPx && kotlin.math.abs(dx) > kotlin.math.abs(dy) * 1.35f) {
                        moved = true
                        swipingQueue = true
                        holdTask?.let { mainHandler.removeCallbacks(it) }
                        holdTask = null
                        v.cancelLongPress()
                        v.isPressed = false
                        v.parent?.requestDisallowInterceptTouchEvent(true)
                    } else if (!swipingQueue && !moved && (kotlin.math.abs(dx) > holdJitterPx || kotlin.math.abs(dy) > holdJitterPx)) {
                        moved = true
                        holdTask?.let { mainHandler.removeCallbacks(it) }
                        holdTask = null
                    }
                    if (swipingQueue) {
                        val trans = (dx * 0.50f).coerceIn(-swipeMaxPx, swipeMaxPx)
                        v.translationX = trans
                        if (kotlin.math.abs(trans) >= swipeTriggerPx && !swipeHapticDone) {
                            swipeHapticDone = true
                            v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                        } else if (kotlin.math.abs(trans) < swipeTriggerPx) {
                            swipeHapticDone = false
                        }
                        true
                    } else {
                        false
                    }
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    holdTask?.let { mainHandler.removeCallbacks(it) }
                    holdTask = null
                    if (peeking) {
                        peeking = false
                        v.parent?.requestDisallowInterceptTouchEvent(false)
                        v.isPressed = false
                        stopAndHidePeekPreview()
                        true
                    } else if (swipingQueue) {
                        val shouldQueue = ev.actionMasked == MotionEvent.ACTION_UP && kotlin.math.abs(v.translationX) >= swipeTriggerPx
                        swipingQueue = false
                        v.parent?.requestDisallowInterceptTouchEvent(false)
                        v.isPressed = false
                        v.animate().cancel()
                        v.animate().translationX(0f).setDuration(180L).setInterpolator(OvershootInterpolator(1.3f)).start()
                        if (shouldQueue) onSwipeQueue()
                        true
                    } else {
                        false
                    }
                }
                else -> false
            }
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun attachHoldToPeek(
        cardView: View,
        trackProvider: () -> NovaTrack?,
        onShortTap: (() -> Unit)? = null
    ) {
        val jitterPx = dp(18).toFloat()
        var downX = 0f
        var downY = 0f
        var moved = false
        var peeking = false
        var holdTask: Runnable? = null

        cardView.setOnTouchListener { v, ev ->
            when (ev.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    downX = ev.rawX; downY = ev.rawY
                    moved = false
                    peeking = false
                    holdTask?.let { mainHandler.removeCallbacks(it) }
                    val t = Runnable {
                        if (moved) return@Runnable
                        val trk = trackProvider() ?: return@Runnable
                        peeking = true
                        v.parent?.requestDisallowInterceptTouchEvent(true)
                        v.cancelLongPress()
                        v.isPressed = false
                        v.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                        activePeekedCoverView = v
                        v.animate().cancel()
                        v.animate().scaleX(1.05f).scaleY(1.05f).setDuration(135L).setInterpolator(OvershootInterpolator(1.5f)).start()
                        showPeekPill(trk)
                        NovaMusicEngine.startPeekPreview(activity, trk) { active, status, frac ->
                            if (active && peeking) {
                                tvPeekStatus.text = status
                                peekProgFill.pivotX = 0f
                                peekProgFill.scaleX = frac.coerceIn(0.02f, 1f)
                            } else if (!active) {
                                peeking = false
                                hidePeekPill()
                            }
                        }
                    }
                    holdTask = t
                    mainHandler.postDelayed(t, 260L)
                    false
                }
                MotionEvent.ACTION_MOVE -> {
                    if (peeking) return@setOnTouchListener true
                    if (!moved && (kotlin.math.abs(ev.rawX - downX) > jitterPx || kotlin.math.abs(ev.rawY - downY) > jitterPx)) {
                        moved = true
                        holdTask?.let { mainHandler.removeCallbacks(it) }
                        holdTask = null
                    }
                    false
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    holdTask?.let { mainHandler.removeCallbacks(it) }
                    holdTask = null
                    if (peeking) {
                        peeking = false
                        v.parent?.requestDisallowInterceptTouchEvent(false)
                        v.isPressed = false
                        stopAndHidePeekPreview()
                        true
                    } else if (ev.actionMasked == MotionEvent.ACTION_UP && !moved && onShortTap != null) {
                        onShortTap.invoke()
                        true
                    } else {
                        false
                    }
                }
                else -> false
            }
        }
    }

    private fun attachResolvedSwipeToQueue(
        row: View,
        trackId: String,
        title: String,
        artist: String,
        artworkUrl: String = "",
        streamUrl: String = ""
    ) {
        attachRowHoldToPeekAndSwipeQueue(
            row = row,
            trackProvider = {
                NovaTrack(
                    id = trackId.ifBlank { "res_$title" },
                    title = title,
                    artist = artist,
                    streamUrl = streamUrl,
                    artworkUrl = artworkUrl.ifBlank { null },
                    isLocal = false
                )
            },
            onSwipeQueue = {
                NovaSpotifyTasteEngine.resolveAndAddToQueueAsync(
                    ctx = activity,
                    trackId = trackId,
                    title = title,
                    artist = artist,
                    artworkUrl = artworkUrl,
                    existingStreamUrl = streamUrl
                ) { pos, resolved ->
                    NovaMotionEngine.flyCardToQueue(row, if (::miniBar.isInitialized) miniBar else null, SP_GREEN)
                    NovaMotionEngine.showGlassToast(
                        activity = activity,
                        message = "Queued #$pos • ${resolved.title}",
                        accentColor = SP_GREEN,
                        bottomClearanceDp = if (::miniBar.isInitialized && miniBar.visibility == View.VISIBLE) 176 else 112,
                        undoLabel = "View",
                        onUndo = { showEditableQueueSheet() }
                    )
                }
            }
        )
    }

    // Smoked-Glass Selector Sheet (for Clean Settings)
    private lateinit var selectorBackdrop: FrameLayout
    private lateinit var selectorSheetCard: LinearLayout
    private lateinit var tvSelectorTitle: TextView
    private lateinit var selectorListCol: LinearLayout

    // Home Views
    private lateinit var homeContent: LinearLayout
    private lateinit var searchContent: LinearLayout
    private lateinit var libraryContent: LinearLayout
    private lateinit var ownerDetailContent: LinearLayout
    private lateinit var ivHeaderAvatar: ImageView
    private lateinit var homeQuickGrid: LinearLayout
    private lateinit var trendingSection: LinearLayout
    private lateinit var trendingRow: LinearLayout
    private lateinit var homeAlbumsSection: LinearLayout
    private lateinit var homeAlbumsRow: LinearLayout
    private var homeAlbumsLoaded = false
    private lateinit var homeChartsSection: LinearLayout
    private lateinit var homeChartsRow: LinearLayout
    private lateinit var homeEditorialSection: LinearLayout
    private lateinit var homeEditorialRow: LinearLayout
    private var lastChartsSig = ""
    private var lastEditorialSig = ""
    private lateinit var jumpBackRow: LinearLayout
    private lateinit var jumpBackSection: LinearLayout
    private lateinit var replayMixSection: LinearLayout
    private lateinit var replayMixRow: LinearLayout
    private lateinit var tvReplayMixSub: TextView
    private lateinit var ownerHeroStrip: LinearLayout
    private lateinit var tvOwnerHeroCount: TextView
    private lateinit var tvFeedHeaderSub: TextView
    private lateinit var homeFeedList: LinearLayout
    private lateinit var tvFeedLoader: TextView
    private val homeChipButtons = LinkedHashMap<String, Triple<LinearLayout, ImageView, TextView>>()

    // Search + History + Voice Mic Views
    private lateinit var etSearch: EditText
    private lateinit var btnSearchAction: FrameLayout
    private lateinit var ivSearchActionIcon: ImageView
    private var searchActionIsClear = false
    private lateinit var devanagariHintCard: LinearLayout
    private var devanagariHintDismissed = false
    private lateinit var aiInfoTopBtn: LinearLayout
    private lateinit var ivAiTopIcon: ImageView
    private lateinit var searchBarHost: FrameLayout
    private lateinit var searchPill: LinearLayout
    private lateinit var searchGlowWaveView: View
    private var searchPillBgIdleRef: GradientDrawable? = null
    private var searchPillBgFocusedRef: GradientDrawable? = null
    private var isProgrammaticSearchTextSwap = false
    private var searchGlowResetRunnable: Runnable? = null
    private lateinit var aiInfoBackdrop: FrameLayout
    private lateinit var aiInfoSheetCard: LinearLayout
    private lateinit var voiceBackdrop: FrameLayout
    private lateinit var voiceSheetCard: LinearLayout
    private lateinit var voiceWaveView: NovaVoiceWaveView
    private lateinit var tvVoiceStatusPill: TextView
    private lateinit var tvVoiceTranscript: TextView
    private lateinit var voiceOrbBtn: FrameLayout
    private lateinit var ivVoiceOrbIcon: ImageView
    private var voiceRecognizer: SpeechRecognizer? = null
    private var voiceListening = false
    private var voiceLangLocale = "en-IN"
    private lateinit var searchHistorySection: LinearLayout
    private lateinit var searchHistoryList: LinearLayout
    private lateinit var searchBrowseGrid: LinearLayout
    private lateinit var searchResultsList: LinearLayout
    private lateinit var searchLoadingBox: LinearLayout
    private lateinit var searchTypeBar: LinearLayout
    private lateinit var btnSearchTabAll: TextView
    private lateinit var btnSearchTabSongs: TextView
    private lateinit var btnSearchTabPlaylists: TextView
    private lateinit var btnSearchTabAlbums: TextView
    private lateinit var btnSearchTabArtists: TextView
    private lateinit var tvSearchHeading: TextView
    private lateinit var tvSearchLoader: TextView
    private var searchTabMode = 0 // 0=All, 1=Songs, 2=Playlists, 3=Albums, 4=Artists
    private var searchPlaylists = mutableListOf<NovaOnlinePlaylist>()
    private var searchAlbums = mutableListOf<NovaAlbum>()
    private var searchArtists = mutableListOf<NovaArtistSummary>()

    // Library (Card-First Hub + Inside View) + Owner + Profile Views
    private lateinit var libListContainer: LinearLayout
    private var libActiveCardKey: String? = null
    private lateinit var artistBackdrop: FrameLayout
    private lateinit var artistSheetCard: LinearLayout
    private lateinit var artistSheetBody: LinearLayout
    private lateinit var ownerDetailList: LinearLayout
    private lateinit var tvOwnerDetailSub: TextView
    private lateinit var profileTasteContent: LinearLayout

    // Floating Spotify Mini-Player + Bottom Nav
    private lateinit var miniBar: LinearLayout
    private lateinit var ivMiniCover: ImageView
    private lateinit var tvMiniTitle: TextView
    private lateinit var tvMiniArtist: TextView
    private lateinit var btnMiniHeart: ImageView
    private lateinit var tvMiniHeartCount: TextView
    private lateinit var btnMiniPlay: ImageView
    private lateinit var miniPlaySpinner: NovaSpiralLoaderView
    private lateinit var miniProgressFill: View
    private lateinit var miniProgressTrack: FrameLayout
    private data class NavTabHolder(val slot: View, val indicator: View, val icon: ImageView, val label: TextView)
    private var spBottomBarLinear: LinearLayout? = null
    private val navTabs = LinkedHashMap<Int, NavTabHolder>()

    // Anchored Glassmorphism 3-Dots Popup Layer
    private lateinit var popupBackdrop: FrameLayout
    private lateinit var popupCard: LinearLayout

    // Floating Hold-to-Peek 15s Hook Preview Pill Overlay
    private lateinit var peekPillHost: FrameLayout
    private lateinit var peekPillCard: LinearLayout
    private lateinit var ivPeekArt: ImageView
    private lateinit var tvPeekTitle: TextView
    private lateinit var tvPeekStatus: TextView
    private lateinit var peekEqBars: NovaMotionEngine.LiveEqBarsView
    private lateinit var peekProgFill: View
    private var activePeekedCoverView: View? = null

    // Editable Glass "Up Next Queue" Sheet Layer
    private lateinit var queueBackdrop: FrameLayout
    private lateinit var queueSheetCard: LinearLayout
    private lateinit var queueSheetList: LinearLayout
    private lateinit var tvQueueSheetSub: TextView

    // Scrollable Full-Screen Spotify Now-Playing Overlay Layer
    private lateinit var npOverlay: FrameLayout
    private lateinit var npScroll: ScrollView
    private lateinit var npRootCol: LinearLayout
    private lateinit var tvNpContextSub: TextView
    private lateinit var ivNpArt: ImageView
    private lateinit var npArtLoadingOverlay: FrameLayout
    private lateinit var npArtLoadingSpinner: NovaSpiralLoaderView
    private lateinit var npPlayLoadingSpinner: NovaSpiralLoaderView
    private lateinit var tvNpTitle: TextView
    private lateinit var tvNpArtist: TextView
    private lateinit var tvNpStatsLine: TextView
    private lateinit var ivNpHeart: ImageView
    private lateinit var tvNpHeartCount: TextView
    private lateinit var seekNp: SeekBar
    private lateinit var tvNpElapsed: TextView
    private lateinit var tvNpTotal: TextView
    private lateinit var ivNpShuffle: ImageView
    private lateinit var ivNpPlayPause: ImageView
    private lateinit var ivNpRepeat: ImageView
    private lateinit var ivNpQueueAct: ImageView
    private lateinit var tvNpQueueLbl: TextView
    private lateinit var ivNpSleepAct: ImageView
    private lateinit var tvNpSleepLbl: TextView
    private lateinit var ivNpFxAct: ImageView
    private lateinit var tvNpFxLbl: TextView
    private lateinit var ivNpAutoAct: ImageView
    private lateinit var tvNpAutoLbl: TextView
    private lateinit var btnNpSaveWrap: LinearLayout
    private lateinit var ivNpSaveAct: ImageView
    private var btnSearchApiAdmin: TextView? = null
    private lateinit var npLyricsCard: LinearLayout
    private lateinit var tvNpLyricsBadge: TextView
    private lateinit var npLyricsScroll: ScrollView
    private lateinit var npSyncedLyricsCol: LinearLayout
    private lateinit var tvNpLyricsBody: TextView
    private lateinit var tvNpLyricsToggle: TextView
    private lateinit var npInfoBody: LinearLayout
    private lateinit var npUpNextMini: LinearLayout

    private var npSyncedLines: List<NovaSpotifyTasteEngine.LrcLine> = emptyList()
    private val npSyncedLineViews = ArrayList<TextView>()
    private var npActiveLyricIdx = -1
    private var npLyricsExpanded = false
    private var npLastLyricsTrackId = ""
    private var npLastArtTrackId = ""
    private var npLastMetaSig = ""
    private var lastMiniCoverTrackId = ""
    private var npUserSeeking = false
    private var npVisible = false

    private data class SpRowHolder(
        val trackId: String,
        val titleTv: TextView,
        val eqBars: NovaMotionEngine.LiveEqBarsView,
        val rowBg: GradientDrawable,
        val rowView: View,
        val isAiPick: Boolean = false
    )

    private val homeRowHolders = LinkedHashMap<String, SpRowHolder>()
    private val searchRowHolders = LinkedHashMap<String, SpRowHolder>()
    private val libRowHolders = LinkedHashMap<String, SpRowHolder>()

    private var feedTracks = mutableListOf<NovaTrack>()
    private var feedBatchIdx = 0
    private var isFetchingFeed = false
    private var activeSearchQuery = ""
    private var searchTracks = mutableListOf<NovaTrack>()
    private var searchPage = 1
    private var isFetchingSearch = false
    private var hasMoreSearch = true
    private var hasLoadedInitialFeed = false

    // Diff signatures & Ultra-Fast Caches for 0% lag!
    private var lastOwnerSig = ""
    private var lastQuickSig = ""
    private var lastJumpSig = ""
    private var lastReplaySig = ""
    private var lastLibSig = ""
    private var lastOwnerDetailSig = ""
    private var lastSearchHistSig = ""
    private val artFileExistsCache = HashMap<String, Boolean>()
    private var lastPatchedActiveId: String? = null
    private var lastPatchedPlaying: Boolean = false
    private var tasteThrottleRunnable: Runnable? = null
    private var npArtLoaderShowRunnable: Runnable? = null
    private var lastSongRowTapId: String = ""
    private var lastSongRowTapMs: Long = 0L

    private fun musicFeedCachePrefs() =
        activity.applicationContext.getSharedPreferences("novapulse_music_feed_cache_v1", Context.MODE_PRIVATE)

    private var isReplayEditMode: Boolean = false

    private fun resolveActiveUidForCache(): String {
        val u = try { NovaCloudHub.getCurrentUser() } catch (_: Throwable) { null }
        val raw = u?.uid?.trim()?.ifBlank { u.email?.trim().orEmpty() }.orEmpty()
        return raw.lowercase(Locale.ENGLISH).replace(Regex("[^a-z0-9]"), "_").ifBlank { "guest" }
    }

    private fun computeFeedCacheKey(): String {
        val lp = NovaSpotifyTasteEngine.getLanguageProfile(activity)
        val mood = NovaSpotifyTasteEngine.getManualMoodOverride()
        val sec = NovaSpotifyTasteEngine.getSecondaryLanguages(activity).sorted().joinToString(",")
        val minP = NovaMusicEngine.getMinSuggestPlays(activity)
        val minL = NovaMusicEngine.getMinSuggestLikes(activity)
        return "${resolveActiveUidForCache()}|${lp.primaryLanguage}|$sec|$mood|$minP|$minL"
    }

    private fun loadCachedFeedTracksIfFresh(): List<NovaTrack>? {
        val spc = musicFeedCachePrefs()
        val savedAt = spc.getLong("feed_ts", 0L)
        if ((System.currentTimeMillis() - savedAt) > 30L * 60_000L) return null
        if (spc.getString("feed_key", "") != computeFeedCacheKey()) return null
        val raw = spc.getString("feed_json", null) ?: return null
        return try {
            val arr = JSONArray(raw)
            val out = ArrayList<NovaTrack>(arr.length())
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val id = o.optString("id")
                val title = o.optString("title")
                val url = o.optString("streamUrl")
                if (id.isBlank() || title.isBlank()) continue
                val cachedPlays = o.optLong("playCount", 0L)
                val cachedLikes = o.optLong("likeCount", 0L)
                if (cachedPlays > 0L || cachedLikes > 0L) {
                    NovaMusicEngine.seedTrackRichStats(id, cachedPlays, cachedLikes)
                }
                out.add(
                    NovaTrack(
                        id = id,
                        title = title,
                        artist = o.optString("artist", ""),
                        streamUrl = url,
                        artworkUrl = o.optString("artworkUrl", "").takeIf { it.isNotBlank() },
                        isLocal = o.optBoolean("isLocal", false),
                        durationMs = o.optLong("durationMs", 0L)
                    )
                )
            }
            out.takeIf { it.isNotEmpty() }
        } catch (_: Throwable) { null }
    }

    private fun saveCachedFeedTracks(tracks: List<NovaTrack>) {
        if (tracks.isEmpty()) return
        try {
            val arr = JSONArray()
            for (t in tracks.take(26)) {
                val rMeta = NovaMusicEngine.getTrackRichMeta(t.id)
                val lCnt = NovaMusicEngine.getTrackEffectiveLikeCount(activity, t.id)
                arr.put(JSONObject().apply {
                    put("id", t.id)
                    put("title", t.title)
                    put("artist", t.artist)
                    put("streamUrl", t.streamUrl)
                    put("artworkUrl", t.artworkUrl ?: "")
                    put("isLocal", t.isLocal)
                    put("durationMs", t.durationMs)
                    if ((rMeta?.playCount ?: 0L) > 0L) put("playCount", rMeta!!.playCount)
                    if (lCnt > 0L) put("likeCount", lCnt)
                })
            }
            musicFeedCachePrefs().edit()
                .putString("feed_key", computeFeedCacheKey())
                .putLong("feed_ts", System.currentTimeMillis())
                .putString("feed_json", arr.toString())
                .apply()
        } catch (_: Throwable) {}
    }

    private fun loadCachedAlbumsIfFresh(queryKey: String): List<NovaAlbum>? {
        val spc = musicFeedCachePrefs()
        val savedAt = spc.getLong("albums_ts", 0L)
        if ((System.currentTimeMillis() - savedAt) > 6L * 3_600_000L) return null
        if (spc.getString("albums_key", "") != queryKey) return null
        val raw = spc.getString("albums_json", null) ?: return null
        return try {
            val arr = JSONArray(raw)
            val out = ArrayList<NovaAlbum>(arr.length())
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val id = o.optString("id")
                val title = o.optString("title")
                if (id.isBlank() || title.isBlank()) continue
                out.add(
                    NovaAlbum(
                        id = id,
                        title = title,
                        artist = o.optString("artist", ""),
                        year = o.optString("year", ""),
                        artworkUrl = o.optString("artworkUrl", "").takeIf { it.isNotBlank() },
                        songCount = o.optInt("songCount", 0)
                    )
                )
            }
            out.takeIf { it.isNotEmpty() }
        } catch (_: Throwable) { null }
    }

    private fun saveCachedAlbums(queryKey: String, albums: List<NovaAlbum>) {
        if (albums.isEmpty()) return
        try {
            val arr = JSONArray()
            for (a in albums.take(10)) {
                arr.put(JSONObject().apply {
                    put("id", a.id)
                    put("title", a.title)
                    put("artist", a.artist)
                    put("year", a.year)
                    put("artworkUrl", a.artworkUrl ?: "")
                    put("songCount", a.songCount)
                })
            }
            musicFeedCachePrefs().edit()
                .putString("albums_key", queryKey)
                .putLong("albums_ts", System.currentTimeMillis())
                .putString("albums_json", arr.toString())
                .apply()
        } catch (_: Throwable) {}
    }

    // Fresh lightweight SpGlyph per ImageView -> ZERO shared Drawable bounds clipping!
    private fun glyph(kind: String, tint: Int): SpGlyph = SpGlyph(kind, tint)

    /**
     * First-open Pre-Warm Cache: warms vector glyphs, outlines & Rooms glass sheet once
     * so every scroll, tab switch & Rooms open afterwards is 100% smooth with 0% lag!
     */
    @SuppressLint("ClickableViewAccessibility")
    private fun applySmoothSpring(v: View, scaleDown: Float = 0.94f) {
        v.setOnTouchListener { target, ev ->
            when (ev.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    target.animate().cancel()
                    target.animate().scaleX(scaleDown).scaleY(scaleDown)
                        .setDuration(72L).setInterpolator(DecelerateInterpolator()).start()
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    target.animate().cancel()
                    target.animate().scaleX(1f).scaleY(1f)
                        .setDuration(195L).setInterpolator(OvershootInterpolator(1.85f)).start()
                }
            }
            false
        }
    }

    private fun preWarmMusicCaches() {
        for (k in listOf("home", "search", "library", "rooms", "plus", "more", "heart", "heart_outline", "queue", "back", "sliders", "play_next", "crown", "ban", "download", "music_only")) {
            glyph(k, Color.WHITE)
            glyph(k, SP_SUB)
            glyph(k, SP_GREEN)
        }
        sharedRoundedOutline(6); sharedRoundedOutline(8); sharedRoundedOutline(10); sharedRoundedOutline(14)
    }

    private val circleOutline = object : ViewOutlineProvider() {
        override fun getOutline(view: View, outline: Outline) { outline.setOval(0, 0, view.width, view.height) }
    }
    private val sharedRowPlusBg by lazy {
        GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(Color.parseColor("#1AFFFFFF"))
            setStroke(dp(1), Color.parseColor("#24FFFFFF"))
        }
    }
    private val sharedRowMoreBg by lazy {
        GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(Color.parseColor("#12FFFFFF"))
        }
    }
    private val outlineCache = HashMap<Int, ViewOutlineProvider>()
    private fun sharedRoundedOutline(radiusDp: Int): ViewOutlineProvider =
        outlineCache.getOrPut(radiusDp) {
            val r = dp(radiusDp).toFloat()
            object : ViewOutlineProvider() {
                override fun getOutline(view: View, outline: Outline) { outline.setRoundRect(0, 0, view.width, view.height, r) }
            }
        }

    private val progressTicker = object : Runnable {
        override fun run() {
            val playing = NovaMusicEngine.isPlaying
            if (!playing) return
            val pos = NovaMusicEngine.getCurrentPositionMs()
            val dur = NovaMusicEngine.getDurationMs().coerceAtLeast(1)
            val frac = (pos.toFloat() / dur.toFloat()).coerceIn(0f, 1f)

            // 0% Lag GPU-only scaleX (ZERO requestLayout!)
            if (rootOverlay.visibility == View.VISIBLE && miniBar.visibility == View.VISIBLE) {
                miniProgressFill.pivotX = 0f
                miniProgressFill.scaleX = frac.coerceAtLeast(0.01f)
            }
            if (npVisible && !npUserSeeking) {
                seekNp.max = dur
                seekNp.progress = pos.coerceIn(0, dur)
                tvNpElapsed.text = formatMs(pos)
                tvNpTotal.text = formatMs(dur)
                if (npSyncedLines.isNotEmpty()) {
                    updateActiveSyncedLyric(pos)
                }
            }
            if (rootOverlay.visibility == View.VISIBLE || npVisible) {
                val delayMs = if (npVisible && npSyncedLines.isNotEmpty()) 320L else 1000L
                mainHandler.postDelayed(this, delayMs)
            }
        }
    }

    private val tasteListener: () -> Unit = {
        if (::rootOverlay.isInitialized) {
            tasteThrottleRunnable?.let { mainHandler.removeCallbacks(it) }
            val r = Runnable {
                if (activity.isFinishing || activity.isDestroyed) return@Runnable
                if (rootOverlay.visibility == View.VISIBLE) {
                    if (subPage == 0) refreshHomeShelvesIfNeeded(force = false)
                    else if (subPage == 2 && (libActiveCardKey == null || libActiveCardKey == "QUEUE" || libActiveCardKey == "OWNER" || libActiveCardKey == "BLOCKED" || libActiveCardKey == "REPLAY")) renderLibraryContent()
                    else if (subPage == 3) renderOwnerPlaylistDetail()
                    else if (subPage == 4) renderProfileTastePage()
                }
                if (queueBackdrop.visibility == View.VISIBLE) renderEditableQueueSheetList()
                if (npVisible) syncNowPlayingMetaAndQueue()
            }
            tasteThrottleRunnable = r
            mainHandler.postDelayed(r, 240L)
        }
    }

    private val premiumPlanListener: () -> Unit = {
        mainHandler.post {
            if (::rootOverlay.isInitialized && subPage == 4) renderProfileTastePage()
            if (npVisible) syncNowPlayingMetaAndQueue()
            if (::rootOverlay.isInitialized && rootOverlay.visibility == View.VISIBLE) {
                NovaPremiumSystem.checkAndShowPendingGiftCard(activity)
            }
        }
    }

    private val friendBadgeListener: () -> Unit = {
        mainHandler.post {
            if (::friendBadgeDot.isInitialized) {
                friendBadgeDot.visibility = if (NovaFriendZone.getPendingBadgeCount() > 0) View.VISIBLE else View.GONE
            }
        }
    }

    private fun syncBackButtonsForOnlyMusicMode() {
        val vis = if (isOnlyMusicMode()) View.GONE else View.VISIBLE
        if (::btnHomeBack.isInitialized) btnHomeBack.visibility = vis
        if (::btnSearchBack.isInitialized) btnSearchBack.visibility = vis
        if (::btnLibBack.isInitialized) btnLibBack.visibility = vis
    }

    private var lastMiniBlurTrackId: String? = null

    private fun pauseAllRowEqBars() {
        for (h in homeRowHolders.values) h.eqBars.isPlayingLive = false
        for (h in searchRowHolders.values) h.eqBars.isPlayingLive = false
        for (h in libRowHolders.values) h.eqBars.isPlayingLive = false
        for (h in albumRowHolders.values) h.eqBars.isPlayingLive = false
    }

    private val playbackListener: (NovaTrack?, Boolean) -> Unit = { track, playing ->
        mainHandler.post {
            if (!::rootOverlay.isInitialized) return@post
            val overlayVis = rootOverlay.visibility == View.VISIBLE
            if (!overlayVis && !npVisible && queueBackdrop.visibility != View.VISIBLE) {
                // Music UI is hidden (e.g. reading PDF or App Home): skip all Glide/blur/row churn!
                lastPatchedActiveId = null
                lastPatchedPlaying = false
                return@post
            }
            if (overlayVis) {
                updateMiniPlayer(track, playing)
                val prevId = lastPatchedActiveId
                val newId = track?.id
                if (prevId != newId || lastPatchedPlaying != playing) {
                    lastPatchedActiveId = newId
                    lastPatchedPlaying = playing
                    patchRowsDelta(homeRowHolders, prevId, newId, playing)
                    patchRowsDelta(searchRowHolders, prevId, newId, playing)
                    patchRowsDelta(libRowHolders, prevId, newId, playing)
                    patchRowsDelta(albumRowHolders, prevId, newId, playing)
                }
            }
            if (npVisible) updateNowPlayingAll(track, playing)
            if (queueBackdrop.visibility == View.VISIBLE) renderEditableQueueSheetList()
        }
    }

    private var resolvedTopPadPx: Int = 0

    private fun resolveTopInsetPx(): Int {
        if (resolvedTopPadPx > 0) return resolvedTopPadPx
        return dp(8) // Default crisp compact top padding (no double status-bar gap!)
    }

    private fun syncAdaptiveTopPadding() {
        if (!::rootOverlay.isInitialized) return
        rootOverlay.post {
            val loc = IntArray(2)
            rootOverlay.getLocationOnScreen(loc)
            // If window ALREADY starts below the status bar (loc[1] >= 10dp), use tight dp(8) padding!
            // Only add statusBarTopPx if truly edge-to-edge under transparent status bar (loc[1] < 10dp).
            val edgeToEdge = loc[1] < dp(10)
            val stBar = if (statusBarTopPx > 0) {
                statusBarTopPx
            } else {
                val resId = activity.resources.getIdentifier("status_bar_height", "dimen", "android")
                if (resId > 0) activity.resources.getDimensionPixelSize(resId) else dp(26)
            }
            val targetTop = if (edgeToEdge) stBar + dp(6) else dp(8)
            if (targetTop != resolvedTopPadPx) {
                resolvedTopPadPx = targetTop
                val homeClearTop = targetTop + dp(64)
                val searchClearTop = targetTop + dp(62)
                if (::homeHeaderDock.isInitialized) homeHeaderDock.setPadding(dp(12), targetTop, dp(12), dp(8))
                if (::searchHeaderDock.isInitialized) searchHeaderDock.setPadding(dp(12), targetTop, dp(12), dp(8))
                if (::libHeaderDock.isInitialized) libHeaderDock.setPadding(dp(12), targetTop, dp(12), dp(8))
                homeContent.setPadding(dp(14), homeClearTop, dp(14), dp(156))
                searchContent.setPadding(dp(14), searchClearTop, dp(14), dp(156))
                libraryContent.setPadding(dp(14), homeClearTop, dp(14), dp(156))
                ownerDetailContent.setPadding(dp(14), targetTop + dp(2), dp(14), dp(156))
                profileTasteContent.setPadding(dp(14), targetTop + dp(2), dp(14), dp(156))
                albumDetailContent.setPadding(dp(14), targetTop + dp(2), dp(14), dp(156))
                npRootCol.setPadding(dp(20), targetTop + dp(4), dp(20), dp(34))
            }
        }
    }

    fun build(parentFrame: FrameLayout, insertBefore: View): FrameLayout {
        hostParentFrame = parentFrame
        val topSafe = dp(8)

        rootOverlay = FrameLayout(activity).apply {
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
            setBackgroundColor(SP_BG)
            visibility = View.GONE
            isClickable = true
            isFocusable = true
        }

        // FrameLayout Shell so content smoothly scrolls BEHIND the translucent floating glass dock!
        val shell = FrameLayout(activity).apply {
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        }

        val pageHost = FrameLayout(activity).apply {
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        }

        pageHome = buildHomePage(topSafe)
        pageSearch = buildSearchPage(topSafe)
        pageLibrary = buildLibraryPage(topSafe)
        pageOwnerDetail = buildOwnerDetailPage(topSafe)
        pageProfileTaste = buildProfileTastePage(topSafe)
        pageAlbumDetail = buildAlbumDetailPage(topSafe)

        pageHost.addView(pageHome)
        pageHost.addView(pageSearch)
        pageHost.addView(pageLibrary)
        pageHost.addView(pageOwnerDetail)
        pageHost.addView(pageProfileTaste)
        pageHost.addView(pageAlbumDetail)
        attachScrollBlurHook(pageHomeScroll)
        attachScrollBlurHook(pageSearchScroll)
        attachScrollBlurHook(pageLibraryScroll)
        attachScrollBlurHook(pageOwnerDetail)
        attachScrollBlurHook(pageProfileTaste)
        attachScrollBlurHook(pageAlbumDetail)

        val floatingDockStack = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.BOTTOM
            )
            // Subtle translucent veil so live frosted-glass blur behind footer & mini-player shines cleanly!
            background = GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                intArrayOf(
                    Color.TRANSPARENT,
                    Color.parseColor("#440B0C10"),
                    Color.parseColor("#900B0C10")
                )
            )
            setPadding(0, dp(14), 0, 0)
        }
        floatingDockStack.addView(buildSpotifyMiniPlayer())
        floatingDockStack.addView(buildSpotifyBottomBar())

        shell.addView(pageHost)
        shell.addView(floatingDockStack)
        rootOverlay.addView(shell)

        // Attach Global Overlays directly to parentFrame so Now-Playing, Queue & Glass Popup work from ANY tab!
        val insertIdx = parentFrame.indexOfChild(insertBefore).coerceAtLeast(0)
        parentFrame.addView(rootOverlay, insertIdx)

        buildNowPlayingOverlay(topSafe)
        buildEditableQueueSheet(topSafe)
        buildSmokedSelectorSheet()
        buildArtistInfoSheet()
        buildAiInfoSheet()
        buildVoiceSearchSheet()
        buildAnchoredGlassPopupLayer()
        buildHoldToPeekPillOverlay()

        parentFrame.addView(npOverlay)
        parentFrame.addView(queueBackdrop)
        parentFrame.addView(selectorBackdrop)
        parentFrame.addView(artistBackdrop)
        parentFrame.addView(aiInfoBackdrop)
        parentFrame.addView(voiceBackdrop)
        parentFrame.addView(popupBackdrop)
        parentFrame.addView(peekPillHost)

        NovaSpotifyTasteEngine.addUiListener(tasteListener)
        NovaMusicEngine.addListener(playbackListener)
        NovaFriendZone.addBadgeListener(friendBadgeListener)
        NovaPremiumSystem.addPlanListener(premiumPlanListener)
        syncAdaptiveTopPadding()
        return rootOverlay
    }

    fun show(initialSubPage: Int = 0) {
        NovaMotionEngine.ensureGraphicsLoaded(activity)
        if (!NovaMotionEngine.isLiveBlurEnabled(activity)) {
            for (fg in musicFrostedDrawables) fg.pauseAndTrim()
        }
        rootOverlay.visibility = View.VISIBLE
        syncAdaptiveTopPadding()
        syncBackButtonsForOnlyMusicMode()
        friendBadgeDot.visibility = if (NovaFriendZone.getPendingBadgeCount() > 0) View.VISIBLE else View.GONE
        switchSubPage(initialSubPage)
        refreshHomeShelvesIfNeeded(force = false)
        val curT = NovaMusicEngine.currentTrack
        val curP = NovaMusicEngine.isPlaying
        updateMiniPlayer(curT, curP)
        val prevA = lastPatchedActiveId
        lastPatchedActiveId = curT?.id
        lastPatchedPlaying = curP
        patchRowsDelta(homeRowHolders, prevA, curT?.id, curP)
        patchRowsDelta(searchRowHolders, prevA, curT?.id, curP)
        patchRowsDelta(libRowHolders, prevA, curT?.id, curP)
        patchRowsDelta(albumRowHolders, prevA, curT?.id, curP)
        syncNightHeaderThemeNow()
        startNightHeaderClockWatcher()
        NovaFriendZone.syncMusicProfilePhotoToCloudAsync(activity, force = false)
        NovaCloudHub.maybeRunSmartAutoBackupAsync(activity)
        rootOverlay.postDelayed({ refreshMusicFrostedBlur(true) }, 140L)
        if (!hasLoadedInitialFeed) {
            hasLoadedInitialFeed = true
            preWarmMusicCaches()
            loadFreshHomeFeed(reset = true, bypassCache = false)
        }
        NovaPremiumSystem.checkAndShowPendingGiftCard(activity)
        // Real Spotify-Style 2-Step Onboarding (Languages + Favourite Artists) — one-time for new users!
        val lp = NovaSpotifyTasteEngine.getLanguageProfile(activity)
        if (!lp.hasChosenLanguage) {
            NovaSpotifyTasteEngine.markLanguagePromptSeen(activity)
            mainHandler.postDelayed({
                if (rootOverlay.visibility == View.VISIBLE) showSpotifyTasteOnboarding()
            }, 320L)
        }
    }

    fun openOwnerPlaylist() {
        show(initialSubPage = 3)
    }

    fun openLibrarySection(key: String) {
        libActiveCardKey = when (key.uppercase(Locale.ENGLISH)) {
            "LIKED" -> "LIKED"
            "OFFLINE" -> "OFFLINE"
            "LOCAL" -> { requestLoadLocalSongs(); "LOCAL" }
            "OWNER" -> "OWNER"
            "QUEUE" -> "QUEUE"
            "BLOCKED" -> "BLOCKED"
            "REPLAY" -> "REPLAY"
            else -> null
        }
        show(initialSubPage = 2)
    }

    fun openTasteProfile() {
        show(initialSubPage = 4)
    }

    fun refreshProfileUi() {
        if (!::rootOverlay.isInitialized) return
        bindHeaderAvatarVisual()
        NovaFriendZone.syncMusicProfilePhotoToCloudAsync(activity, force = true)
        if (subPage == 4) renderProfileTastePage()
    }

    fun resetUiForAccountSwitch() {
        if (!::rootOverlay.isInitialized) return
        hasLoadedInitialFeed = false
        homeAlbumsLoaded = false
        feedBatchIdx = 0
        feedTracks.clear()
        searchTracks.clear()
        searchPlaylists.clear()
        searchAlbums.clear()
        searchArtists.clear()
        activeSearchQuery = ""
        libActiveCardKey = null
        lastOwnerSig = ""
        lastQuickSig = ""
        lastJumpSig = ""
        lastReplaySig = ""
        isReplayEditMode = false
        lastLibSig = ""
        lastOwnerDetailSig = ""
        lastSearchHistSig = ""
        lastPatchedActiveId = null
        homeRowHolders.clear()
        searchRowHolders.clear()
        libRowHolders.clear()
        albumRowHolders.clear()
        if (::homeFeedList.isInitialized) homeFeedList.removeAllViews()
        if (::searchResultsList.isInitialized) {
            searchResultsList.removeAllViews()
            searchResultsList.visibility = View.GONE
        }
        if (::searchHistoryList.isInitialized) searchHistoryList.removeAllViews()
        if (::searchHistorySection.isInitialized) searchHistorySection.visibility = View.GONE
        if (::searchBrowseGrid.isInitialized) searchBrowseGrid.visibility = View.VISIBLE
        if (::etSearch.isInitialized) {
            isProgrammaticSearchTextSwap = true
            etSearch.setText("")
            isProgrammaticSearchTextSwap = false
        }
        if (::libListContainer.isInitialized) libListContainer.removeAllViews()
        friendBadgeDot.visibility = View.GONE
        updateMiniPlayer(null, false)
        refreshProfileUi()
    }

    fun importAndOpenSharedPlaylist(codeOrUrl: String) {
        show(initialSubPage = 2)
        Toast.makeText(activity, "Importing shared playlist...", Toast.LENGTH_SHORT).show()
        NovaSpotifyTasteEngine.importSharedPlaylistByCode(activity, codeOrUrl) { pl, msg ->
            Toast.makeText(activity, msg, Toast.LENGTH_LONG).show()
            if (pl != null) {
                libActiveCardKey = "UPL:${pl.id}"
                renderLibraryContent()
            }
        }
    }

    fun playSharedSongFromDeepLink(code: String, titleHint: String = "", artistHint: String = "") {
        show(initialSubPage = 0)
        NovaMotionEngine.showGlassToast(activity, "Opening shared song...", SP_GREEN, bottomClearanceDp = 128)
        fun resolveAndPlay(targetTitle: String, targetArtist: String, targetId: String = "") {
            val query = "$targetTitle $targetArtist".trim()
            if (query.isBlank()) {
                Toast.makeText(activity, "Shared song not found", Toast.LENGTH_SHORT).show()
                return
            }
            NovaMusicEngine.searchOnlineJioSaavnPaged(activity, query, 1) { res ->
                val match = res.firstOrNull { targetId.isNotBlank() && it.id == targetId }
                    ?: res.firstOrNull { it.title.equals(targetTitle, ignoreCase = true) }
                    ?: res.firstOrNull()
                if (match != null) {
                    NovaSpotifyTasteEngine.playSearchTrackWithYtRadio(activity, match)
                    NovaMotionEngine.showGlassToast(activity, "Playing: ${match.title}", SP_GREEN, bottomClearanceDp = 128)
                } else {
                    Toast.makeText(activity, "Could not load \"$targetTitle\"", Toast.LENGTH_LONG).show()
                }
            }
        }
        NovaLiveHub.fetchSharedSongByCode(code) { remote ->
            if (remote != null) {
                resolveAndPlay(remote.title, remote.artist, remote.id)
            } else if (titleHint.isNotBlank()) {
                resolveAndPlay(titleHint, artistHint)
            } else {
                Toast.makeText(activity, "Shared song link expired or unavailable", Toast.LENGTH_LONG).show()
            }
        }
    }

    fun hide() {
        stopAndHidePeekPreview()
        moonAvatarPreviewActive = false
        stopNightHeaderClockWatcher()
        tasteThrottleRunnable?.let { mainHandler.removeCallbacks(it) }
        tasteThrottleRunnable = null
        if (!npVisible) mainHandler.removeCallbacks(progressTicker)
        pauseAllRowEqBars()
        lastPatchedPlaying = false
        for (fg in musicFrostedDrawables) fg.pauseAndTrim()
        if (::rootOverlay.isInitialized) rootOverlay.visibility = View.GONE
    }

    fun isAnyLayerOpen(): Boolean {
        if (!::rootOverlay.isInitialized) return false
        return popupBackdrop.visibility == View.VISIBLE ||
            aiInfoBackdrop.visibility == View.VISIBLE ||
            voiceBackdrop.visibility == View.VISIBLE ||
            selectorBackdrop.visibility == View.VISIBLE ||
            queueBackdrop.visibility == View.VISIBLE ||
            friendZoneOverlay?.visibility == View.VISIBLE ||
            npVisible ||
            rootOverlay.visibility == View.VISIBLE
    }

    fun openFriendZone() {
        if (!NovaPremiumSystem.canUseFriendZone(activity)) {
            NovaPremiumSystem.showUpgradePromptDialog(
                activity = activity,
                featureTitle = "Friend Zone",
                reason = "Add friends by 5-digit User ID, see live listening status, and invite friends to Rooms with Nova Pro or Nova Ultra (Lifetime)!",
                recommendedTier = NovaPremiumSystem.TIER_PRO
            ) {
                NovaPremiumSystem.openPremiumPlansDialog(
                    activity = activity,
                    onUpdated = { if (subPage == 4) renderProfileTastePage() },
                    onOpenAdminGrant = if (NovaPremiumSystem.isAdminUser()) onOpenAdminGivePremium else null
                )
            }
            return
        }
        val pf = hostParentFrame ?: return
        if (friendZoneOverlay == null) {
            val fzSwipeSlop = android.view.ViewConfiguration.get(activity).scaledTouchSlop
            val fzSwipeWrapper = object : FrameLayout(activity) {
                private var swDownX = 0f
                private var swDownY = 0f
                private var swDownMs = 0L
                private var swDragging = false

                private fun hitsHorizScroll(parent: ViewGroup, rawX: Float, rawY: Float): Boolean {
                    val loc = IntArray(2)
                    for (i in 0 until parent.childCount) {
                        val ch = parent.getChildAt(i)
                        if (ch.visibility != View.VISIBLE) continue
                        ch.getLocationOnScreen(loc)
                        if (rawX < loc[0] || rawX > loc[0] + ch.width || rawY < loc[1] || rawY > loc[1] + ch.height) continue
                        if (ch is HorizontalScrollView && ch.canScrollHorizontally(-1)) return true
                        if (ch is ViewGroup && hitsHorizScroll(ch, rawX, rawY)) return true
                    }
                    return false
                }

                override fun onInterceptTouchEvent(ev: MotionEvent): Boolean {
                    when (ev.actionMasked) {
                        MotionEvent.ACTION_DOWN -> {
                            swDownX = ev.rawX; swDownY = ev.rawY
                            swDownMs = System.currentTimeMillis()
                            swDragging = false
                        }
                        MotionEvent.ACTION_MOVE -> {
                            val dx = ev.rawX - swDownX
                            val dy = ev.rawY - swDownY
                            if (!swDragging && dx > fzSwipeSlop * 1.35f && dx > kotlin.math.abs(dy) * 1.45f) {
                                if (!hitsHorizScroll(this, swDownX, swDownY)) {
                                    swDragging = true
                                    animate().cancel()
                                    return true
                                }
                            }
                        }
                        MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> swDragging = false
                    }
                    return super.onInterceptTouchEvent(ev)
                }

                @SuppressLint("ClickableViewAccessibility")
                override fun onTouchEvent(ev: MotionEvent): Boolean {
                    if (!swDragging) return super.onTouchEvent(ev)
                    val wPx = width.toFloat().coerceAtLeast(resources.displayMetrics.widthPixels.toFloat()).coerceAtLeast(1f)
                    when (ev.actionMasked) {
                        MotionEvent.ACTION_MOVE -> {
                            val dx = (ev.rawX - swDownX).coerceAtLeast(0f)
                            translationX = dx
                            alpha = (1f - (dx / (wPx * 1.35f))).coerceIn(0.45f, 1f)
                            return true
                        }
                        MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                            val dx = ev.rawX - swDownX
                            val dt = (System.currentTimeMillis() - swDownMs).coerceAtLeast(1L)
                            swDragging = false
                            val fastSwipe = dx > dp(52) && dt < 260L
                            if (ev.actionMasked == MotionEvent.ACTION_UP && (dx > wPx * 0.22f || fastSwipe)) {
                                closeFriendZone()
                            } else {
                                animate().translationX(0f).alpha(1f).setDuration(175L).setInterpolator(DecelerateInterpolator()).start()
                            }
                            return true
                        }
                    }
                    return super.onTouchEvent(ev)
                }
            }.apply {
                layoutParams = FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT,
                    FrameLayout.LayoutParams.MATCH_PARENT
                )
                visibility = View.GONE
            }
            pf.addView(fzSwipeWrapper)
            val (ov, refreshFn) = NovaFriendZone.buildFriendZoneOverlay(
                activity = activity,
                parentFrame = fzSwipeWrapper,
                topInsetPx = resolveTopInsetPx(),
                onJoinRoomCode = { code -> onJoinRoomCode(code) },
                onPlayFriendSong = { friend ->
                    NovaFriendZone.resolveAndToggleFriendProfileSong(activity, friend)
                },
                onClose = { closeFriendZone() }
            )
            ov.visibility = View.VISIBLE
            ov.alpha = 1f
            ov.translationX = 0f
            friendZoneInnerOverlay = ov
            friendZoneOverlay = fzSwipeWrapper
            refreshFriendZoneFn = refreshFn
        }
        NovaFriendZone.refreshNow(activity)
        refreshFriendZoneFn?.invoke()
        friendZoneInnerOverlay?.let { inner ->
            inner.visibility = View.VISIBLE
            inner.alpha = 1f
            inner.translationX = 0f
        }
        friendZoneOverlay?.let { ov ->
            val wPx = activity.resources.displayMetrics.widthPixels.toFloat()
            ov.animate().cancel()
            ov.bringToFront()
            ov.visibility = View.VISIBLE
            ov.alpha = 1f
            ov.translationX = wPx * 0.24f
            ov.animate().translationX(0f).setDuration(195L).setInterpolator(DecelerateInterpolator(1.4f)).start()
        }
    }

    private fun closeFriendZone() {
        val ov = friendZoneOverlay ?: return
        if (ov.visibility != View.VISIBLE) return
        val wPx = activity.resources.displayMetrics.widthPixels.toFloat()
        ov.animate().cancel()
        ov.animate().translationX(wPx).alpha(0.35f).setDuration(175L).setInterpolator(DecelerateInterpolator()).withEndAction {
            ov.visibility = View.GONE
            ov.translationX = 0f
            ov.alpha = 1f
            refreshMusicFrostedBlur(true)
        }.start()
    }

    fun handleBackPress(): Boolean {
        if (!::rootOverlay.isInitialized) return false
        if (popupBackdrop.visibility == View.VISIBLE) {
            dismissGlassPopup()
            return true
        }
        if (aiInfoBackdrop.visibility == View.VISIBLE) {
            closeAiInfoSheet()
            return true
        }
        if (voiceBackdrop.visibility == View.VISIBLE) {
            closeVoiceSearchSheet()
            return true
        }
        if (artistBackdrop.visibility == View.VISIBLE) {
            closeArtistInfoSheet()
            return true
        }
        if (selectorBackdrop.visibility == View.VISIBLE) {
            closeSmokedSelectorSheet()
            return true
        }
        if (queueBackdrop.visibility == View.VISIBLE) {
            closeEditableQueueSheet()
            return true
        }
        if (friendZoneOverlay?.visibility == View.VISIBLE) {
            if (NovaFriendZone.handleBackPress()) return true
            closeFriendZone()
            return true
        }
        if (npVisible) {
            closeNowPlaying()
            return true
        }
        if (rootOverlay.visibility != View.VISIBLE) return false
        if (subPage == 2 && libActiveCardKey != null) {
            libActiveCardKey = null
            renderLibraryContent()
            return true
        }
        if (subPage == 5) {
            switchSubPage(if (activeSearchQuery.isNotBlank()) 1 else 0)
            return true
        }
        if (subPage != 0) {
            switchSubPage(0)
            return true
        }
        onExitToAppHome()
        return true
    }

    fun destroy() {
        stopAndHidePeekPreview()
        stopAndReleaseVoiceRecognizer()
        mainHandler.removeCallbacks(progressTicker)
        pullRefreshSafetyRunnable?.let { mainHandler.removeCallbacks(it) }
        pullRefreshFinishDelayRunnable?.let { mainHandler.removeCallbacks(it) }
        brandTitleResetRunnable?.let { mainHandler.removeCallbacks(it) }
        if (::headerAvatarRing.isInitialized) headerAvatarRing.setRefreshing(false)
        if (::homeRefreshWaveDots.isInitialized) homeRefreshWaveDots.setAnimating(false)
        NovaSpotifyTasteEngine.removeUiListener(tasteListener)
        NovaMusicEngine.removeListener(playbackListener)
        NovaFriendZone.removeBadgeListener(friendBadgeListener)
        NovaPremiumSystem.removePlanListener(premiumPlanListener)
        stopNightHeaderClockWatcher()
        recycleMoonAvatarBitmap()
        for (fg in musicFrostedDrawables) fg.release()
        musicFrostedDrawables.clear()
    }

    // ================= SUB-PAGE 0: FLAGSHIP NOVAMUSIC x SPOTIFY HOME =================

    private fun createFloatingGlassHeaderDock(
        topSafe: Int,
        backdropProvider: () -> List<View> = { emptyList() },
        onFrostedCreated: ((NovaChatEngine.LiveFrostedGlassDrawable) -> Unit)? = null
    ): Pair<LinearLayout, LinearLayout> {
        val dock = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            clipChildren = false
            clipToPadding = false
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.TOP
            )
            background = GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                intArrayOf(
                    Color.parseColor("#8C0B0C10"),
                    Color.parseColor("#380B0C10"),
                    Color.TRANSPARENT
                )
            )
            setPadding(dp(12), topSafe, dp(12), dp(8))
        }
        lateinit var capsuleRef: LinearLayout
        val frosted = NovaChatEngine.LiveFrostedGlassDrawable(
            hostProvider = { capsuleRef },
            backdropSources = backdropProvider,
            cornerRadiusPx = dp(27).toFloat(),
            tintColor = Color.parseColor("#78121622"),
            strokeColor = Color.parseColor("#3DFFFFFF"),
            strokeWidthPx = dp(1).toFloat(),
            blurRadius = 4,
            downscale = 0.20f
        )
        musicFrostedDrawables.add(frosted)
        onFrostedCreated?.invoke(frosted)

        val capsule = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            clipChildren = false
            clipToPadding = false
            background = frosted
            elevation = 0f
            setPadding(dp(10), dp(5), dp(10), dp(5))
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(54))
        }
        clipRounded(capsule, 27)
        capsuleRef = capsule
        dock.addView(capsule)
        return dock to capsule
    }

    private fun buildHomePage(topSafe: Int): FrameLayout {
        val homeWrap = FrameLayout(activity).apply {
            layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
            setBackgroundColor(SP_BG)
            clipChildren = false
            clipToPadding = false
        }
        val sv = TactileWaveScrollView(activity).apply {
            layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
            isVerticalScrollBarEnabled = false
            overScrollMode = View.OVER_SCROLL_NEVER
            setBackgroundColor(SP_BG)
        }
        pageHomeScroll = sv

        homeContent = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(SP_BG)
            setPadding(dp(14), topSafe + dp(70), dp(14), dp(156))
        }

        sv.onSwipeRightToLeft = { openFriendZone() }

        val (hDock, topBar) = createFloatingGlassHeaderDock(
            topSafe = topSafe,
            backdropProvider = { listOf(sv) },
            onFrostedCreated = { homeHeaderFrostedGlass = it }
        )
        homeHeaderDock = hDock

        val btnBack = FrameLayout(activity).apply {
            layoutParams = LinearLayout.LayoutParams(dp(36), dp(36)).apply { marginEnd = dp(8) }
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.parseColor("#22FFFFFF"))
                setStroke(dp(1), Color.parseColor("#2AFFFFFF"))
            }
            addView(ImageView(activity).apply {
                layoutParams = FrameLayout.LayoutParams(dp(17), dp(17), Gravity.CENTER)
                setImageDrawable(glyph("back", Color.WHITE))
            })
            visibility = if (isOnlyMusicMode()) View.GONE else View.VISIBLE
            setOnClickListener { onExitToAppHome() }
        }
        btnHomeBack = btnBack

        headerAvatarRing = NovaAvatarRefreshRingLayout(activity).apply {
            layoutParams = LinearLayout.LayoutParams(dp(38), dp(38)).apply { marginEnd = dp(10) }
            setPadding(dp(3), dp(3), dp(3), dp(3))
            clipChildren = false
            clipToPadding = false
            setOnClickListener { switchSubPage(4) }
        }
        val avatarRing = headerAvatarRing
        ivHeaderAvatar = ImageView(activity).apply {
            layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
            scaleType = ImageView.ScaleType.CENTER_CROP
            cameraDistance = 8000f * d
        }
        clipCircle(ivHeaderAvatar)
        avatarRing.addView(ivHeaderAvatar)

        val brandRow = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        tvHomeBrandTitle = TextView(activity).apply {
            text = buildBrandTitleSpan()
            textSize = 19.5f
            setTypeface(null, Typeface.BOLD)
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
        }
        homeRefreshWaveDots = NovaRefreshingWaveDotsView(activity).apply {
            layoutParams = LinearLayout.LayoutParams(dp(28), dp(18)).apply { marginStart = dp(4) }
            visibility = View.GONE
        }
        brandRow.addView(tvHomeBrandTitle)
        brandRow.addView(homeRefreshWaveDots)

        val btnTastePill = FrameLayout(activity).apply {
            layoutParams = LinearLayout.LayoutParams(dp(36), dp(36)).apply { marginEnd = dp(7) }
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.parseColor("#221ED760"))
                setStroke(dp(1), Color.parseColor("#441ED760"))
            }
            addView(ImageView(activity).apply {
                layoutParams = FrameLayout.LayoutParams(dp(17), dp(17), Gravity.CENTER)
                setImageDrawable(glyph("sliders", SP_GREEN))
            })
            setOnClickListener { switchSubPage(4) }
        }

        friendBadgeDot = View(activity).apply {
            layoutParams = FrameLayout.LayoutParams(dp(8), dp(8), Gravity.TOP or Gravity.END).apply {
                topMargin = dp(4); marginEnd = dp(4)
            }
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(SP_GREEN)
                setStroke(dp(1), SP_BG)
            }
            visibility = if (NovaFriendZone.getPendingBadgeCount() > 0) View.VISIBLE else View.GONE
        }
        val btnQueueTop = FrameLayout(activity).apply {
            layoutParams = LinearLayout.LayoutParams(dp(36), dp(36))
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.parseColor("#22FFFFFF"))
                setStroke(dp(1), Color.parseColor("#351ED760"))
            }
            addView(ImageView(activity).apply {
                layoutParams = FrameLayout.LayoutParams(dp(18), dp(18), Gravity.CENTER)
                setImageDrawable(glyph("friends", Color.WHITE))
            })
            addView(friendBadgeDot)
            setOnClickListener { openFriendZone() }
        }

        applySmoothSpring(btnBack, 0.88f)
        applySmoothSpring(avatarRing, 0.90f)
        applySmoothSpring(btnTastePill, 0.88f)
        applySmoothSpring(btnQueueTop, 0.88f)
        topBar.addView(btnBack)
        topBar.addView(avatarRing)
        topBar.addView(brandRow)
        topBar.addView(btnTastePill)
        topBar.addView(btnQueueTop)

        // UPGRADED FROSTED-GLASS FILTER CHIPS ROW WITH CRISP VECTOR MINI-ICONS!
        val chipRow = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        homeChipButtons.clear()
        val chipSpecs = listOf(
            Triple("ALL", "All", "ai_sparkle"),
            Triple("MUSIC", "Music", "headphones"),
            Triple("OWNER", "Owner Playlist", "crown"),
            Triple("VIBE", "Vibe Mix", "eq_bars"),
            Triple("TASTE", "My Taste", "sliders")
        )
        for ((key, lbl, iconKind) in chipSpecs) {
            val pill = LinearLayout(activity).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(12), dp(8), dp(14), dp(8))
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                    marginEnd = dp(8)
                }
                setOnClickListener {
                    if (key == "OWNER") {
                        switchSubPage(3)
                        return@setOnClickListener
                    }
                    if (key == "TASTE") {
                        switchSubPage(4)
                        return@setOnClickListener
                    }
                    homeChip = key
                    styleHomeChips()
                    if (key == "VIBE") loadVibeMixIntoFeed() else loadFreshHomeFeed(reset = true, bypassCache = true)
                }
            }
            val iv = ImageView(activity).apply {
                layoutParams = LinearLayout.LayoutParams(dp(13), dp(13)).apply { marginEnd = dp(6) }
                tag = iconKind
            }
            val tv = TextView(activity).apply {
                text = lbl
                textSize = 11.8f
                setTypeface(null, Typeface.BOLD)
            }
            pill.addView(iv)
            pill.addView(tv)
            applySmoothSpring(pill, 0.92f)
            homeChipButtons[key] = Triple(pill, iv, tv)
            chipRow.addView(pill)
        }
        homeContent.addView(HorizontalScrollView(activity).apply {
            isHorizontalScrollBarEnabled = false
            overScrollMode = View.OVER_SCROLL_NEVER
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                topMargin = dp(4)
            }
            addView(chipRow)
        })
        styleHomeChips()

        // 2x3 Vector-Icon Quick Grid (NO O/L/U/P letters!)
        homeQuickGrid = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                topMargin = dp(14)
            }
        }
        homeContent.addView(homeQuickGrid)

        // NEW: "Trending For Your Vibe" Verified High-Budget Chart Shelf!
        trendingSection = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            visibility = View.GONE
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                topMargin = dp(18)
            }
        }
        val trHead = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        trHead.addView(TextView(activity).apply {
            text = "Trending For Your Vibe"
            setTextColor(Color.WHITE)
            textSize = 18.5f
            setTypeface(null, Typeface.BOLD)
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        })
        trHead.addView(TextView(activity).apply {
            text = "CHARTS"
            setTextColor(SP_GREEN)
            textSize = 9.5f
            setTypeface(null, Typeface.BOLD)
            letterSpacing = 0.10f
            background = GradientDrawable().apply {
                cornerRadius = dp(10).toFloat()
                setColor(Color.parseColor("#1F1DB954"))
            }
            setPadding(dp(8), dp(3), dp(8), dp(3))
        })
        trendingSection.addView(trHead)
        trendingRow = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL }
        trendingSection.addView(HorizontalScrollView(activity).apply {
            isHorizontalScrollBarEnabled = false
            overScrollMode = View.OVER_SCROLL_NEVER
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                topMargin = dp(10)
            }
            addView(trendingRow)
        })
        homeContent.addView(trendingSection)

        // NEW: "Featured Albums" Stacked Multi-Song Album Shelf on Home!
        homeAlbumsSection = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            visibility = View.GONE
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                topMargin = dp(20)
            }
        }
        val albHead = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        albHead.addView(TextView(activity).apply {
            text = "Featured Albums"
            setTextColor(Color.WHITE)
            textSize = 18.5f
            setTypeface(null, Typeface.BOLD)
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        })
        albHead.addView(TextView(activity).apply {
            text = "ALBUMS"
            setTextColor(Color.parseColor("#7DD3FC"))
            textSize = 9.5f
            setTypeface(null, Typeface.BOLD)
            letterSpacing = 0.10f
            background = GradientDrawable().apply {
                cornerRadius = dp(10).toFloat()
                setColor(Color.parseColor("#1F38BDF8"))
            }
            setPadding(dp(8), dp(3), dp(8), dp(3))
        })
        homeAlbumsSection.addView(albHead)
        homeAlbumsRow = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL }
        homeAlbumsSection.addView(HorizontalScrollView(activity).apply {
            isHorizontalScrollBarEnabled = false
            overScrollMode = View.OVER_SCROLL_NEVER
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                topMargin = dp(10)
            }
            addView(homeAlbumsRow)
        })
        homeContent.addView(homeAlbumsSection)

        // Official JioSaavn Top Charts Shelf (India Top 50, Weekly Top, Viral — 0 extra API calls!)
        homeChartsSection = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            visibility = View.GONE
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                topMargin = dp(20)
            }
        }
        val chHead = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        chHead.addView(TextView(activity).apply {
            text = "Top Charts"
            setTextColor(Color.WHITE); textSize = 18.5f; setTypeface(null, Typeface.BOLD)
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        })
        chHead.addView(TextView(activity).apply {
            text = "TOP 50"
            setTextColor(Color.parseColor("#FACC15")); textSize = 9.5f; setTypeface(null, Typeface.BOLD); letterSpacing = 0.10f
            background = GradientDrawable().apply { cornerRadius = dp(10).toFloat(); setColor(Color.parseColor("#24FACC15")) }
            setPadding(dp(8), dp(3), dp(8), dp(3))
        })
        homeChartsSection.addView(chHead)
        homeChartsRow = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL }
        homeChartsSection.addView(HorizontalScrollView(activity).apply {
            isHorizontalScrollBarEnabled = false; overScrollMode = View.OVER_SCROLL_NEVER
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(10) }
            addView(homeChartsRow)
        })
        homeContent.addView(homeChartsSection)

        // Official JioSaavn Editorial Playlists Shelf (Curated Mood/Hindi/Punjabi/Workout Playlists!)
        homeEditorialSection = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            visibility = View.GONE
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                topMargin = dp(20)
            }
        }
        val edHead = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        edHead.addView(TextView(activity).apply {
            text = "Curated Playlists"
            setTextColor(Color.WHITE); textSize = 18.5f; setTypeface(null, Typeface.BOLD)
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        })
        edHead.addView(TextView(activity).apply {
            text = "PLAYLISTS"
            setTextColor(Color.parseColor("#C4B5FD")); textSize = 9.5f; setTypeface(null, Typeface.BOLD); letterSpacing = 0.10f
            background = GradientDrawable().apply { cornerRadius = dp(10).toFloat(); setColor(Color.parseColor("#24A78BFA")) }
            setPadding(dp(8), dp(3), dp(8), dp(3))
        })
        homeEditorialSection.addView(edHead)
        homeEditorialRow = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL }
        homeEditorialSection.addView(HorizontalScrollView(activity).apply {
            isHorizontalScrollBarEnabled = false; overScrollMode = View.OVER_SCROLL_NEVER
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(10) }
            addView(homeEditorialRow)
        })
        homeContent.addView(homeEditorialSection)

        // Horizontal "Jump Back In" Recent Album Cover Shelf (just like Spotify!)
        jumpBackSection = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                topMargin = dp(18)
            }
        }
        jumpBackSection.addView(TextView(activity).apply {
            text = "Jump Back In"
            setTextColor(Color.WHITE)
            textSize = 19f
            setTypeface(null, Typeface.BOLD)
            setPadding(0, 0, 0, dp(10))
        })
        jumpBackRow = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL }
        jumpBackSection.addView(HorizontalScrollView(activity).apply {
            isHorizontalScrollBarEnabled = false
            overScrollMode = View.OVER_SCROLL_NEVER
            addView(jumpBackRow)
        })
        homeContent.addView(jumpBackSection)

        // YT-Style "Your Replay Mix" (On Repeat + Similar Autoplay, Local Cache + Cloud Synced!)
        replayMixSection = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            visibility = View.GONE
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                topMargin = dp(20)
            }
        }
        val replayHead = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setOnClickListener {
                libActiveCardKey = "REPLAY"
                switchSubPage(2)
            }
        }
        val replayTxtCol = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        val replayTitleRow = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        replayTitleRow.addView(TextView(activity).apply {
            text = "Your Replay Mix"
            setTextColor(Color.WHITE)
            textSize = 19.5f
            setTypeface(null, Typeface.BOLD)
        })
        replayTitleRow.addView(TextView(activity).apply {
            text = "ON REPEAT"
            setTextColor(Color.parseColor("#0B0C10"))
            textSize = 8.5f
            setTypeface(null, Typeface.BOLD)
            letterSpacing = 0.08f
            background = GradientDrawable().apply { cornerRadius = dp(6).toFloat(); setColor(Color.parseColor("#7DD3FC")) }
            setPadding(dp(6), dp(2), dp(6), dp(2))
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                marginStart = dp(8)
            }
        })
        val btnToggleReplayEdit = TextView(activity).apply {
            text = "Edit"
            setTextColor(Color.parseColor("#BAE6FD"))
            textSize = 9.5f
            setTypeface(null, Typeface.BOLD)
            background = GradientDrawable().apply {
                cornerRadius = dp(10).toFloat()
                setColor(Color.parseColor("#2238BDF8"))
                setStroke(dp(1), Color.parseColor("#557DD3FC"))
            }
            setPadding(dp(9), dp(3), dp(9), dp(3))
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                marginStart = dp(8)
            }
            setOnClickListener {
                isReplayEditMode = !isReplayEditMode
                text = if (isReplayEditMode) "Done" else "Edit"
                setTextColor(if (isReplayEditMode) Color.parseColor("#0B0C10") else Color.parseColor("#BAE6FD"))
                background = GradientDrawable().apply {
                    cornerRadius = dp(10).toFloat()
                    setColor(if (isReplayEditMode) Color.parseColor("#1ED760") else Color.parseColor("#2238BDF8"))
                    if (!isReplayEditMode) setStroke(dp(1), Color.parseColor("#557DD3FC"))
                }
                refreshHomeShelvesIfNeeded(force = true)
            }
        }
        applySmoothSpring(btnToggleReplayEdit, 0.90f)
        replayTitleRow.addView(btnToggleReplayEdit)
        replayTxtCol.addView(replayTitleRow)
        tvReplayMixSub = TextView(activity).apply {
            text = "Your most played + fresh similar mix • Cloud synced"
            setTextColor(SP_SUB)
            textSize = 11.2f
            setPadding(0, dp(2), 0, 0)
        }
        replayTxtCol.addView(tvReplayMixSub)

        val btnPlayReplay = FrameLayout(activity).apply {
            layoutParams = LinearLayout.LayoutParams(dp(40), dp(40))
            background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(Color.parseColor("#38BDF8")) }
            addView(ImageView(activity).apply {
                layoutParams = FrameLayout.LayoutParams(dp(17), dp(17), Gravity.CENTER)
                setImageResource(R.drawable.ic_play)
                setColorFilter(Color.BLACK)
            })
            setOnClickListener {
                NovaSpotifyTasteEngine.playReplayMix(activity) { msg ->
                    if (!msg.startsWith("Loading", true) && !msg.startsWith("Playing", true)) {
                        Toast.makeText(activity, msg, Toast.LENGTH_SHORT).show()
                    }
                }
            }
        }
        applySmoothSpring(btnPlayReplay, 0.88f)
        replayHead.addView(replayTxtCol)
        replayHead.addView(btnPlayReplay)
        replayMixSection.addView(replayHead)

        replayMixRow = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL }
        replayMixSection.addView(HorizontalScrollView(activity).apply {
            isHorizontalScrollBarEnabled = false
            overScrollMode = View.OVER_SCROLL_NEVER
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                topMargin = dp(11)
            }
            addView(replayMixRow)
        })
        homeContent.addView(replayMixSection)

        // Authentic Spotify-Style "Owner Playlist" Shelf (Directly on #121212, Zero Clunky Box!)
        val ownerCard = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                topMargin = dp(20)
            }
        }
        val ownerHead = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setOnClickListener { switchSubPage(3) }
        }
        val ownerTextCol = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        val ownerTitleRow = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        ownerTitleRow.addView(TextView(activity).apply {
            text = "Owner Playlist"
            setTextColor(Color.WHITE)
            textSize = 19.5f
            setTypeface(null, Typeface.BOLD)
        })
        ownerTitleRow.addView(TextView(activity).apply {
            text = if (NovaCloudHub.isCurrentUserAdmin()) "PUBLIC" else "NON-EDITABLE"
            setTextColor(if (NovaCloudHub.isCurrentUserAdmin()) Color.BLACK else Color.parseColor("#FEF08A"))
            textSize = 8.5f
            setTypeface(null, Typeface.BOLD)
            letterSpacing = 0.08f
            background = GradientDrawable().apply {
                cornerRadius = dp(6).toFloat()
                setColor(if (NovaCloudHub.isCurrentUserAdmin()) SP_GREEN else Color.parseColor("#29FACC15"))
                if (!NovaCloudHub.isCurrentUserAdmin()) setStroke(dp(1), Color.parseColor("#66FACC15"))
            }
            setPadding(dp(7), dp(2), dp(7), dp(2))
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                marginStart = dp(8)
            }
        })
        ownerTextCol.addView(ownerTitleRow)
        tvOwnerHeroCount = TextView(activity).apply {
            text = if (NovaCloudHub.isCurrentUserAdmin()) "80%+ Owner picks • Tap to listen" else "Curated by Owner • Non-Editable (Read-Only)"
            setTextColor(SP_SUB)
            textSize = 11.2f
            setPadding(0, dp(2), 0, 0)
        }
        ownerTextCol.addView(tvOwnerHeroCount)

        val btnPlayOwner = FrameLayout(activity).apply {
            layoutParams = LinearLayout.LayoutParams(dp(40), dp(40))
            background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(SP_GREEN) }
            addView(ImageView(activity).apply {
                layoutParams = FrameLayout.LayoutParams(dp(17), dp(17), Gravity.CENTER)
                setImageResource(R.drawable.ic_play)
                setColorFilter(Color.BLACK)
            })
            setOnClickListener {
                val list = NovaSpotifyTasteEngine.getOwnerPlaylist()
                if (list.isNotEmpty()) {
                    NovaSpotifyTasteEngine.playOwnerPlaylistEntry(activity, list.first()) { msg ->
                        if (!msg.startsWith("Loading", true) && !msg.startsWith("Playing", true)) {
                            Toast.makeText(activity, msg, Toast.LENGTH_SHORT).show()
                        }
                    }
                } else {
                    Toast.makeText(activity, "Listen 80%+ to any online song as Owner to add it here!", Toast.LENGTH_SHORT).show()
                }
            }
        }
        applySmoothSpring(btnPlayOwner, 0.88f)
        ownerHead.addView(ownerTextCol)
        ownerHead.addView(btnPlayOwner)
        ownerCard.addView(ownerHead)

        ownerHeroStrip = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL }
        ownerCard.addView(HorizontalScrollView(activity).apply {
            isHorizontalScrollBarEnabled = false
            overScrollMode = View.OVER_SCROLL_NEVER
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                topMargin = dp(11)
            }
            addView(ownerHeroStrip)
        })
        homeContent.addView(ownerCard)

        // Made For You Header
        val feedHead = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                topMargin = dp(20)
            }
        }
        val fhCol = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        fhCol.addView(TextView(activity).apply {
            text = "Made For You"
            setTextColor(Color.WHITE)
            textSize = 20f
            setTypeface(null, Typeface.BOLD)
        })
        tvFeedHeaderSub = TextView(activity).apply {
            text = NovaSpotifyTasteEngine.getTasteBadgeText(activity)
            setTextColor(SP_SUB)
            textSize = 11.5f
        }
        fhCol.addView(tvFeedHeaderSub)

        val btnTuneTaste = TextView(activity).apply {
            text = "Edit Taste"
            setTextColor(SP_GREEN)
            textSize = 11.5f
            setTypeface(null, Typeface.BOLD)
            background = GradientDrawable().apply {
                cornerRadius = dp(16).toFloat()
                setColor(Color.parseColor("#241DB954"))
                setStroke(dp(1), Color.parseColor("#661DB954"))
            }
            setPadding(dp(12), dp(6), dp(12), dp(6))
            setOnClickListener { switchSubPage(4) }
        }
        applySmoothSpring(btnTuneTaste, 0.92f)
        feedHead.addView(fhCol)
        feedHead.addView(btnTuneTaste)
        homeContent.addView(feedHead)

        homeFeedList = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                topMargin = dp(8)
            }
        }
        homeContent.addView(homeFeedList)

        tvFeedLoader = TextView(activity).apply {
            text = "Load more songs for your taste..."
            setTextColor(SP_GREEN)
            textSize = 12.5f
            setTypeface(null, Typeface.BOLD)
            gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                cornerRadius = dp(22).toFloat()
                setColor(SP_CARD)
                setStroke(dp(1), Color.parseColor("#331DB954"))
            }
            setPadding(dp(14), dp(11), dp(14), dp(11))
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                topMargin = dp(12)
            }
            setOnClickListener { loadFreshHomeFeed(reset = false) }
        }
        homeContent.addView(tvFeedLoader)

        applySmoothSpring(tvFeedLoader, 0.96f)
        sv.addView(homeContent)

        sv.enablePullToRefresh(
            thresholdPx = dp(72).toFloat(),
            onPull = { progress, ready ->
                if (!isHomeRefreshing) {
                    if (progress > 0.04f) {
                        brandTitleResetRunnable?.let { mainHandler.removeCallbacks(it) }
                        headerAvatarRing.setPullState(progress, ready)
                    } else {
                        headerAvatarRing.resetToIdle()
                    }
                }
            },
            onTrigger = {
                triggerHomePullRefresh()
            },
            onCancelPull = {
                if (!isHomeRefreshing) {
                    headerAvatarRing.resetToIdle()
                }
            }
        )

        homeWrap.addView(sv)
        homeWrap.addView(homeHeaderDock)
        return homeWrap
    }

    private fun buildBrandTitleSpan(): SpannableString {
        if (isNightHeaderActiveNow()) {
            return SpannableString("Night Vibes").apply {
                setSpan(ForegroundColorSpan(Color.WHITE), 0, 5, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                setSpan(ForegroundColorSpan(Color.parseColor("#93C5FD")), 6, 11, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            }
        }
        return SpannableString("NovaMusic").apply {
            setSpan(ForegroundColorSpan(Color.WHITE), 0, 4, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            setSpan(ForegroundColorSpan(SP_GREEN), 4, 9, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        }
    }

    private fun animateHomeBrandTitle(mode: String) {
        if (!::tvHomeBrandTitle.isInitialized) return
        if (currentBrandTitleMode == mode) return
        currentBrandTitleMode = mode

        val nextText: CharSequence = when (mode) {
            "REFRESHING" -> SpannableString("Refreshing").apply {
                setSpan(ForegroundColorSpan(Color.parseColor("#BAE6FD")), 0, length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            }
            "REFRESHED" -> SpannableString("Refreshed").apply {
                setSpan(ForegroundColorSpan(SP_GREEN), 0, length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            }
            else -> buildBrandTitleSpan()
        }

        if (::homeRefreshWaveDots.isInitialized) {
            if (mode == "REFRESHING") {
                homeRefreshWaveDots.visibility = View.VISIBLE
                homeRefreshWaveDots.setAnimating(true)
            } else {
                homeRefreshWaveDots.setAnimating(false)
                homeRefreshWaveDots.visibility = View.GONE
            }
        }

        tvHomeBrandTitle.animate().cancel()
        tvHomeBrandTitle.animate()
            .alpha(0f)
            .translationY(-dp(6).toFloat())
            .setDuration(95L)
            .setInterpolator(DecelerateInterpolator())
            .withEndAction {
                tvHomeBrandTitle.text = nextText
                tvHomeBrandTitle.translationY = dp(6).toFloat()
                tvHomeBrandTitle.animate()
                    .alpha(1f)
                    .translationY(0f)
                    .setDuration(155L)
                    .setInterpolator(DecelerateInterpolator(1.4f))
                    .start()
            }
            .start()
    }

    private fun playPfpCoinFlipOnce() {
        if (!::ivHeaderAvatar.isInitialized) return
        ivHeaderAvatar.cameraDistance = 8000f * d
        ivHeaderAvatar.animate().cancel()
        ivHeaderAvatar.rotationY = 0f
        ivHeaderAvatar.animate()
            .rotationY(360f)
            .setDuration(580L)
            .setInterpolator(DecelerateInterpolator(1.35f))
            .withEndAction {
                ivHeaderAvatar.rotationY = 0f
            }
            .start()
        headerAvatarRing.animate().cancel()
        headerAvatarRing.animate()
            .scaleX(1.10f).scaleY(1.10f)
            .setDuration(160L)
            .setInterpolator(DecelerateInterpolator())
            .withEndAction {
                headerAvatarRing.animate()
                    .scaleX(1f).scaleY(1f)
                    .setDuration(220L)
                    .setInterpolator(OvershootInterpolator(1.6f))
                    .start()
            }
            .start()
    }

    private fun triggerHomePullRefresh() {
        if (isHomeRefreshing) return
        isHomeRefreshing = true
        refreshStartedAtMs = System.currentTimeMillis()
        brandTitleResetRunnable?.let { mainHandler.removeCallbacks(it) }
        pullRefreshFinishDelayRunnable?.let { mainHandler.removeCallbacks(it) }

        headerAvatarRing.setRefreshing(true)
        animateHomeBrandTitle("REFRESHING")

        NovaSpotifyTasteEngine.bumpRefreshSalt()
        NovaSpotifyTasteEngine.syncUserTasteFromCloud(activity, force = true)
        homeAlbumsLoaded = false
        loadHomeFeaturedAlbumsIfNeeded(force = true)
        refreshHomeShelvesIfNeeded(force = true)
        isFetchingFeed = false
        loadFreshHomeFeed(reset = true, bypassCache = true)

        pullRefreshSafetyRunnable?.let { mainHandler.removeCallbacks(it) }
        val safety = Runnable { finishHomePullRefresh() }
        pullRefreshSafetyRunnable = safety
        mainHandler.postDelayed(safety, 4800L)
    }

    private fun finishHomePullRefresh() {
        pullRefreshSafetyRunnable?.let { mainHandler.removeCallbacks(it) }
        pullRefreshSafetyRunnable = null
        if (!isHomeRefreshing) return

        val elapsed = System.currentTimeMillis() - refreshStartedAtMs
        val minSpinMs = 720L
        if (elapsed < minSpinMs) {
            pullRefreshFinishDelayRunnable?.let { mainHandler.removeCallbacks(it) }
            val delayed = Runnable { completeHomePullRefreshNow() }
            pullRefreshFinishDelayRunnable = delayed
            mainHandler.postDelayed(delayed, minSpinMs - elapsed)
        } else {
            completeHomePullRefreshNow()
        }
    }

    private fun completeHomePullRefreshNow() {
        pullRefreshFinishDelayRunnable = null
        if (!isHomeRefreshing) return
        isHomeRefreshing = false
        if (!::headerAvatarRing.isInitialized) return

        headerAvatarRing.setRefreshing(false)
        animateHomeBrandTitle("REFRESHED")
        playPfpCoinFlipOnce()
        headerAvatarRing.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)

        brandTitleResetRunnable?.let { mainHandler.removeCallbacks(it) }
        val resetTitle = Runnable {
            if (!isHomeRefreshing) {
                animateHomeBrandTitle("BRAND")
            }
        }
        brandTitleResetRunnable = resetTitle
        mainHandler.postDelayed(resetTitle, 1250L)
    }

    private fun styleHomeChips() {
        for ((k, triple) in homeChipButtons) {
            val (pill, iv, tv) = triple
            val sel = homeChip == k
            val iconKind = iv.tag as? String ?: "headphones"
            val isOwnerSpecial = k == "OWNER"
            tv.setTextColor(
                when {
                    sel -> Color.parseColor("#0B0C10")
                    isOwnerSpecial -> Color.parseColor("#FEF08A")
                    else -> Color.parseColor("#E2E8F0")
                }
            )
            iv.setImageDrawable(
                glyph(
                    iconKind,
                    when {
                        sel -> Color.parseColor("#0B0C10")
                        isOwnerSpecial -> Color.parseColor("#FACC15")
                        k == "VIBE" -> Color.parseColor("#BAE6FD")
                        k == "TASTE" -> SP_GREEN
                        else -> Color.parseColor("#CBD5E1")
                    }
                )
            )
            pill.background = if (sel) {
                GradientDrawable(
                    GradientDrawable.Orientation.LEFT_RIGHT,
                    intArrayOf(SP_GREEN, Color.parseColor("#4ADE80"))
                ).apply {
                    cornerRadius = dp(20).toFloat()
                }
            } else {
                GradientDrawable(
                    GradientDrawable.Orientation.TOP_BOTTOM,
                    intArrayOf(Color.parseColor("#D01A1E2B"), Color.parseColor("#E012151F"))
                ).apply {
                    cornerRadius = dp(20).toFloat()
                    setStroke(
                        dp(1),
                        if (isOwnerSpecial) Color.parseColor("#55FACC15") else Color.parseColor("#2AFFFFFF")
                    )
                }
            }
        }
    }

    private fun refreshHomeShelvesIfNeeded(force: Boolean = false) {
        bindHeaderAvatarVisual()
        tvFeedHeaderSub.text = NovaSpotifyTasteEngine.getTasteBadgeText(activity)

        val ownerSongs = NovaSpotifyTasteEngine.getOwnerPlaylist()
        val likedCount = prefs.getLikedTracks().size
        val queueCount = NovaSpotifyTasteEngine.getManualQueue().size
        val localCount = getLocalSongs().size
        val recent = prefs.getRecentTracks()

        // 1. Vector-Icon 2x3 Quick Grid (signature diffed!)
        val qSig = "${ownerSongs.size}|$likedCount|$queueCount|$localCount"
        if (force || qSig != lastQuickSig) {
            lastQuickSig = qSig
            renderVectorQuickGrid(ownerSongs.size, likedCount, queueCount, localCount)
        }

        // 2. Jump Back In Recent Shelf (signature diffed!)
        val jSig = recent.take(8).joinToString(",") { it.id }
        if (force || jSig != lastJumpSig) {
            lastJumpSig = jSig
            renderJumpBackShelf(recent)
        }

        // 2b. YT-Style Your Replay Mix Shelf (signature diffed!)
        val replayEntries = NovaSpotifyTasteEngine.getReplayMixEntries(activity, 12)
        val rSig = replayEntries.joinToString(",") { "${it.id}:${it.playCount}" }
        if (force || rSig != lastReplaySig) {
            lastReplaySig = rSig
            renderReplayMixShelf(replayEntries)
        }

        // 2c. Official Top Charts & Editorial Playlists from JioSaavn Launch Data (signature diffed!)
        val officialCharts = NovaSpotifyTasteEngine.getOfficialHomeCharts(activity)
        val cSig = officialCharts.joinToString(",") { it.id }
        if (force || cSig != lastChartsSig) {
            lastChartsSig = cSig
            renderOfficialPlaylistShelf(homeChartsSection, homeChartsRow, officialCharts, "#FACC15")
        }
        val officialEditorial = NovaSpotifyTasteEngine.getOfficialEditorialPlaylists(activity)
        val eSig = officialEditorial.joinToString(",") { it.id }
        if (force || eSig != lastEditorialSig) {
            lastEditorialSig = eSig
            renderOfficialPlaylistShelf(homeEditorialSection, homeEditorialRow, officialEditorial, "#A78BFA")
        }

        // 3. Owner Playlist Strip (signature diffed!)
        val oSig = ownerSongs.take(10).joinToString(",") { it.id }
        val ownerTag = if (NovaCloudHub.isCurrentUserAdmin()) " • Auto-adds your 80%+ songs" else " • Non-Editable (Read-Only)"
        tvOwnerHeroCount.text = "${ownerSongs.size} songs$ownerTag"
        if (force || oSig != lastOwnerSig) {
            lastOwnerSig = oSig
            renderOwnerHeroStrip(ownerSongs)
        }
    }

    private fun renderOfficialPlaylistShelf(
        section: LinearLayout,
        row: LinearLayout,
        playlists: List<NovaOnlinePlaylist>,
        accentHex: String
    ) {
        row.removeAllViews()
        if (playlists.isEmpty()) {
            section.visibility = View.GONE
            return
        }
        section.visibility = View.VISIBLE
        val strokeCol = Color.argb(42, Color.red(Color.parseColor(accentHex)), Color.green(Color.parseColor(accentHex)), Color.blue(Color.parseColor(accentHex)))
        for (pl in playlists) {
            val card = LinearLayout(activity).apply {
                tag = NOVA_WAVE_ROW_TAG
                orientation = LinearLayout.VERTICAL
                background = GradientDrawable().apply {
                    cornerRadius = dp(16).toFloat()
                    setColor(SP_CARD)
                    setStroke(dp(1), strokeCol)
                }
                setPadding(dp(8), dp(8), dp(8), dp(10))
                layoutParams = LinearLayout.LayoutParams(dp(144), ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                    marginEnd = dp(11)
                }
                setOnClickListener { openOnlinePlaylistDetail(pl) }
            }
            val artFrame = FrameLayout(activity).apply {
                layoutParams = LinearLayout.LayoutParams(dp(128), dp(128))
            }
            val iv = ImageView(activity).apply {
                layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
                scaleType = ImageView.ScaleType.CENTER_CROP
            }
            loadThumb(iv, pl.artworkUrl, 220, cornerDp = 11)
            artFrame.addView(iv)
            artFrame.addView(FrameLayout(activity).apply {
                layoutParams = FrameLayout.LayoutParams(dp(26), dp(26), Gravity.BOTTOM or Gravity.END).apply {
                    marginEnd = dp(6); bottomMargin = dp(6)
                }
                background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(Color.parseColor("#EB1ED760")) }
                addView(ImageView(activity).apply {
                    layoutParams = FrameLayout.LayoutParams(dp(11), dp(11), Gravity.CENTER)
                    setImageResource(R.drawable.ic_play); setColorFilter(Color.BLACK)
                })
            })
            card.addView(artFrame)
            card.addView(TextView(activity).apply {
                text = pl.title; setTextColor(Color.WHITE); textSize = 12.5f; setTypeface(null, Typeface.BOLD)
                maxLines = 1; ellipsize = TextUtils.TruncateAt.END
                setPadding(dp(2), dp(8), dp(2), 0)
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            })
            card.addView(TextView(activity).apply {
                text = pl.subtitle; setTextColor(SP_SUB); textSize = 10.5f
                maxLines = 1; ellipsize = TextUtils.TruncateAt.END
                setPadding(dp(2), dp(2), dp(2), 0)
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            })
            applySmoothSpring(card, 0.94f)
            row.addView(card)
        }
    }

    private fun renderReplayMixShelf(entries: List<NovaSpotifyTasteEngine.ReplaySongEntry>) {
        replayMixRow.removeAllViews()
        if (entries.isEmpty()) {
            replayMixSection.visibility = View.GONE
            return
        }
        replayMixSection.visibility = View.VISIBLE
        tvReplayMixSub.text = "${entries.size} favorites • Smart Mix (Max 2 plays/day) • Cloud synced"
        for (entry in entries) {
            val card = LinearLayout(activity).apply {
                tag = NOVA_WAVE_ROW_TAG
                orientation = LinearLayout.VERTICAL
                background = GradientDrawable().apply {
                    cornerRadius = dp(16).toFloat()
                    setColor(SP_CARD)
                    setStroke(dp(1), Color.parseColor("#2438BDF8"))
                }
                setPadding(dp(8), dp(8), dp(8), dp(10))
                layoutParams = LinearLayout.LayoutParams(dp(144), ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                    marginEnd = dp(11)
                }
                setOnClickListener {
                    if (isReplayEditMode) {
                        NovaSpotifyTasteEngine.removeTrackFromReplayMix(activity, entry.id)
                        Toast.makeText(activity, "Removed \"${entry.title}\" from Replay Mix", Toast.LENGTH_SHORT).show()
                        refreshHomeShelvesIfNeeded(force = true)
                    } else {
                        NovaSpotifyTasteEngine.playReplayMix(activity, entry) { msg ->
                            if (!msg.startsWith("Loading", true) && !msg.startsWith("Playing", true)) {
                                Toast.makeText(activity, msg, Toast.LENGTH_SHORT).show()
                            }
                        }
                    }
                }
                setOnLongClickListener {
                    NovaSpotifyTasteEngine.removeTrackFromReplayMix(activity, entry.id)
                    Toast.makeText(activity, "Removed \"${entry.title}\" from Replay Mix", Toast.LENGTH_SHORT).show()
                    refreshHomeShelvesIfNeeded(force = true)
                    true
                }
            }
            val artFrame = FrameLayout(activity).apply {
                layoutParams = LinearLayout.LayoutParams(dp(128), dp(128))
            }
            val iv = ImageView(activity).apply {
                layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
                scaleType = ImageView.ScaleType.CENTER_CROP
            }
            loadThumb(iv, entry.artworkUrl.ifBlank { null }, 190, cornerDp = 11)
            artFrame.addView(iv)
            if (isReplayEditMode) {
                val btnRemoveReplay = FrameLayout(activity).apply {
                    layoutParams = FrameLayout.LayoutParams(dp(26), dp(26), Gravity.TOP or Gravity.START).apply {
                        topMargin = dp(6); marginStart = dp(6)
                    }
                    background = GradientDrawable().apply {
                        shape = GradientDrawable.OVAL
                        setColor(Color.parseColor("#E6EF4444"))
                        setStroke(dp(1), Color.parseColor("#88FFFFFF"))
                    }
                    addView(ImageView(activity).apply {
                        layoutParams = FrameLayout.LayoutParams(dp(12), dp(12), Gravity.CENTER)
                        setImageDrawable(glyph("close", Color.WHITE))
                    })
                    setOnClickListener {
                        NovaSpotifyTasteEngine.removeTrackFromReplayMix(activity, entry.id)
                        Toast.makeText(activity, "Removed \"${entry.title}\" from Replay Mix", Toast.LENGTH_SHORT).show()
                        refreshHomeShelvesIfNeeded(force = true)
                    }
                }
                applySmoothSpring(btnRemoveReplay, 0.85f)
                artFrame.addView(btnRemoveReplay)
            }
            if (entry.playCount >= 2) {
                artFrame.addView(TextView(activity).apply {
                    text = "${entry.playCount}x"
                    setTextColor(Color.BLACK)
                    textSize = 9.2f
                    setTypeface(null, Typeface.BOLD)
                    background = GradientDrawable().apply {
                        cornerRadius = dp(8).toFloat()
                        setColor(Color.parseColor("#EB7DD3FC"))
                    }
                    setPadding(dp(6), dp(2), dp(6), dp(2))
                    layoutParams = FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.TOP or Gravity.END).apply {
                        topMargin = dp(6); marginEnd = dp(6)
                    }
                })
            }
            card.addView(artFrame)
            attachHoldToPeek(
                card,
                {
                    if (isReplayEditMode) null
                    else NovaTrack(entry.id, entry.title, entry.artist, entry.streamUrl, entry.artworkUrl.ifBlank { null }, isLocal = false)
                }
            )
            card.addView(TextView(activity).apply {
                text = entry.title
                setTextColor(Color.WHITE)
                textSize = 12.5f
                setTypeface(null, Typeface.BOLD)
                maxLines = 1
                ellipsize = TextUtils.TruncateAt.END
                setPadding(dp(2), dp(8), dp(2), 0)
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            })
            card.addView(TextView(activity).apply {
                text = entry.artist
                setTextColor(SP_SUB)
                textSize = 10.5f
                maxLines = 1
                ellipsize = TextUtils.TruncateAt.END
                setPadding(dp(2), dp(2), dp(2), 0)
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            })
            replayMixRow.addView(card)
        }
    }

    private fun renderVectorQuickGrid(ownerCnt: Int, likedCnt: Int, queueCnt: Int, localCnt: Int) {
        homeQuickGrid.removeAllViews()
        data class QuickTile(
            val title: String, val sub: String, val icon: String,
            val cStart: String, val cEnd: String, val onClick: () -> Unit
        )
        val tiles = listOf(
            QuickTile("Owner Playlist", if (NovaCloudHub.isCurrentUserAdmin()) "$ownerCnt picks" else "$ownerCnt • Read-Only", "crown", "#1DB954", "#0C4A22") { switchSubPage(3) },
            QuickTile("Liked Songs", "$likedCnt songs", "heart", "#6D28D9", "#312E81") { libActiveCardKey = "LIKED"; switchSubPage(2) },
            QuickTile("Up Next Queue", if (queueCnt > 0) "$queueCnt queued" else "Edit queue", "queue", "#0369A1", "#1E3A8A") { showEditableQueueSheet() },
            QuickTile("Offline Ready", "Saved & local", "download", "#047857", "#115E59") { libActiveCardKey = "OFFLINE"; switchSubPage(2) },
            QuickTile("Phone Music", if (localCnt > 0) "$localCnt MP3s" else "Scan device", "headphones", "#C2410C", "#7C2D12") { libActiveCardKey = "LOCAL"; requestLoadLocalSongs(); switchSubPage(2) },
            QuickTile("Live Rooms", "Listen together", "rooms", "#BE123C", "#881337") { onOpenLiveRooms(0) }
        )
        for (r in 0 until 3) {
            val row = LinearLayout(activity).apply {
                orientation = LinearLayout.HORIZONTAL
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(50)).apply {
                    if (r > 0) topMargin = dp(7)
                }
            }
            for (cIdx in 0 until 2) {
                val t = tiles[r * 2 + cIdx]
                val card = LinearLayout(activity).apply {
                    tag = NOVA_WAVE_ROW_TAG
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    background = GradientDrawable().apply {
                        cornerRadius = dp(10).toFloat()
                        setColor(SP_CARD)
                        setStroke(dp(1), Color.parseColor("#18FFFFFF"))
                    }
                    layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f).apply {
                        if (cIdx == 0) marginEnd = dp(8)
                    }
                    setOnClickListener { t.onClick() }
                }
                val iconTile = FrameLayout(activity).apply {
                    layoutParams = LinearLayout.LayoutParams(dp(48), dp(50))
                    background = GradientDrawable(
                        GradientDrawable.Orientation.TL_BR,
                        intArrayOf(Color.parseColor(t.cStart), Color.parseColor(t.cEnd))
                    ).apply {
                        cornerRadii = floatArrayOf(dp(10).toFloat(), dp(10).toFloat(), 0f, 0f, 0f, 0f, dp(10).toFloat(), dp(10).toFloat())
                    }
                    addView(ImageView(activity).apply {
                        layoutParams = FrameLayout.LayoutParams(dp(20), dp(20), Gravity.CENTER)
                        setImageDrawable(glyph(t.icon, Color.WHITE))
                    })
                }
                val txtCol = LinearLayout(activity).apply {
                    orientation = LinearLayout.VERTICAL
                    setPadding(dp(9), 0, dp(8), 0)
                    layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                }
                txtCol.addView(TextView(activity).apply {
                    text = t.title
                    setTextColor(Color.WHITE)
                    textSize = 12.2f
                    setTypeface(null, Typeface.BOLD)
                    maxLines = 1
                    ellipsize = TextUtils.TruncateAt.END
                })
                txtCol.addView(TextView(activity).apply {
                    text = t.sub
                    setTextColor(SP_SUB)
                    textSize = 10f
                    maxLines = 1
                    ellipsize = TextUtils.TruncateAt.END
                })
                card.addView(iconTile)
                card.addView(txtCol)
                row.addView(card)
            }
            homeQuickGrid.addView(row)
        }
    }

    private fun renderTrendingVibeShelfFrom(tracks: List<NovaTrack>) {
        trendingRow.removeAllViews()
        val seenArt = HashSet<String>()
        val seenArtist = HashSet<String>()
        val uniqueCards = ArrayList<NovaTrack>()
        for (t in tracks) {
            val artKey = t.artworkUrl?.trim().orEmpty()
            val primaryArt = t.artist.split(",", "&").firstOrNull()?.trim()?.lowercase(Locale.ENGLISH).orEmpty()
            if ((artKey.isEmpty() || seenArt.add(artKey)) && (primaryArt.isEmpty() || seenArtist.add(primaryArt))) {
                uniqueCards.add(t)
                if (uniqueCards.size >= 6) break
            }
        }
        val finalCards = if (uniqueCards.size >= 3) uniqueCards else tracks.distinctBy { it.artworkUrl ?: it.id }.take(6)
        if (finalCards.isEmpty()) {
            trendingSection.visibility = View.GONE
            return
        }
        trendingSection.visibility = View.VISIBLE
        for (trk in finalCards) {
            val card = LinearLayout(activity).apply {
                tag = NOVA_WAVE_ROW_TAG
                orientation = LinearLayout.VERTICAL
                background = GradientDrawable().apply {
                    cornerRadius = dp(16).toFloat()
                    setColor(SP_CARD)
                    setStroke(dp(1), Color.parseColor("#1AFFFFFF"))
                }
                setPadding(dp(8), dp(8), dp(8), dp(10))
                layoutParams = LinearLayout.LayoutParams(dp(146), ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                    marginEnd = dp(11)
                }
                setOnClickListener {
                    NovaSpotifyTasteEngine.playTrackWithSmartQueue(activity, trk, tracks)
                }
            }
            val artFrame = FrameLayout(activity).apply {
                layoutParams = LinearLayout.LayoutParams(dp(130), dp(130))
            }
            val iv = ImageView(activity).apply {
                layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
                scaleType = ImageView.ScaleType.CENTER_CROP
            }
            loadTrackThumb(iv, trk, 220, cornerDp = 11)
            val miniPlay = FrameLayout(activity).apply {
                layoutParams = FrameLayout.LayoutParams(dp(28), dp(28), Gravity.BOTTOM or Gravity.END).apply {
                    marginEnd = dp(6); bottomMargin = dp(6)
                }
                background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(Color.parseColor("#EB1ED760")) }
                addView(ImageView(activity).apply {
                    layoutParams = FrameLayout.LayoutParams(dp(12), dp(12), Gravity.CENTER)
                    setImageResource(R.drawable.ic_play)
                    setColorFilter(Color.BLACK)
                })
            }
            artFrame.addView(iv)
            artFrame.addView(miniPlay)
            card.addView(artFrame)
            attachHoldToPeek(card, { trk })
            card.addView(TextView(activity).apply {
                text = trk.title
                setTextColor(Color.WHITE)
                textSize = 12.6f
                setTypeface(null, Typeface.BOLD)
                maxLines = 1
                ellipsize = TextUtils.TruncateAt.END
                setPadding(dp(2), dp(8), dp(2), 0)
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            })
            card.addView(TextView(activity).apply {
                text = trk.artist
                setTextColor(SP_SUB)
                textSize = 10.6f
                maxLines = 1
                ellipsize = TextUtils.TruncateAt.END
                setPadding(dp(2), dp(2), dp(2), 0)
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            })
            trendingRow.addView(card)
        }
    }

    private fun renderJumpBackShelf(recent: List<NovaTrack>) {
        jumpBackRow.removeAllViews()
        val cleanRecent = recent.filter { NovaSpotifyTasteEngine.isTrackAllowedByLanguageAndQuality(activity, it) }
            .ifEmpty { recent.filterNot { NovaSpotifyTasteEngine.isJunkOrPoetryTrack(it) } }
        if (cleanRecent.isEmpty()) {
            jumpBackSection.visibility = View.GONE
            return
        }
        jumpBackSection.visibility = View.VISIBLE
        for (trk in cleanRecent.take(8)) {
            val card = LinearLayout(activity).apply {
                tag = NOVA_WAVE_ROW_TAG
                orientation = LinearLayout.VERTICAL
                background = GradientDrawable().apply {
                    cornerRadius = dp(16).toFloat()
                    setColor(SP_CARD)
                    setStroke(dp(1), Color.parseColor("#1AFFFFFF"))
                }
                setPadding(dp(8), dp(8), dp(8), dp(10))
                layoutParams = LinearLayout.LayoutParams(dp(144), ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                    marginEnd = dp(11)
                }
                setOnClickListener {
                    NovaSpotifyTasteEngine.playTrackWithSmartQueue(activity, trk, recent)
                }
            }
            val iv = ImageView(activity).apply {
                layoutParams = LinearLayout.LayoutParams(dp(128), dp(128))
                scaleType = ImageView.ScaleType.CENTER_CROP
            }
            loadTrackThumb(iv, trk, 200, cornerDp = 11)
            card.addView(iv)
            attachHoldToPeek(card, { trk })
            card.addView(TextView(activity).apply {
                text = trk.title
                setTextColor(Color.WHITE)
                textSize = 12.5f
                setTypeface(null, Typeface.BOLD)
                maxLines = 1
                ellipsize = TextUtils.TruncateAt.END
                setPadding(dp(2), dp(8), dp(2), 0)
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            })
            card.addView(TextView(activity).apply {
                text = trk.artist
                setTextColor(SP_SUB)
                textSize = 10.5f
                maxLines = 1
                ellipsize = TextUtils.TruncateAt.END
                setPadding(dp(2), dp(2), dp(2), 0)
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            })
            jumpBackRow.addView(card)
        }
    }

    private fun renderOwnerHeroStrip(ownerSongs: List<NovaSpotifyTasteEngine.OwnerSongEntry>) {
        ownerHeroStrip.removeAllViews()
        if (ownerSongs.isEmpty()) {
            ownerHeroStrip.addView(TextView(activity).apply {
                text = "Owner listens 80%+ to any song - auto-syncs here for everyone"
                setTextColor(SP_SUB)
                textSize = 11.5f
                background = GradientDrawable().apply { cornerRadius = dp(10).toFloat(); setColor(SP_CARD) }
                setPadding(dp(12), dp(10), dp(12), dp(10))
            })
            return
        }
        for (entry in ownerSongs.take(10)) {
            val item = LinearLayout(activity).apply {
                tag = NOVA_WAVE_ROW_TAG
                orientation = LinearLayout.VERTICAL
                background = GradientDrawable().apply {
                    cornerRadius = dp(16).toFloat()
                    setColor(SP_CARD)
                    setStroke(dp(1), Color.parseColor("#1E1ED760"))
                }
                setPadding(dp(8), dp(8), dp(8), dp(10))
                layoutParams = LinearLayout.LayoutParams(dp(144), ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                    marginEnd = dp(11)
                }
                setOnClickListener {
                    NovaSpotifyTasteEngine.playOwnerPlaylistEntry(activity, entry) { msg ->
                        if (!msg.startsWith("Loading", true) && !msg.startsWith("Playing", true)) {
                            Toast.makeText(activity, msg, Toast.LENGTH_SHORT).show()
                        }
                    }
                }
            }
            val iv = ImageView(activity).apply {
                layoutParams = LinearLayout.LayoutParams(dp(128), dp(128))
                scaleType = ImageView.ScaleType.CENTER_CROP
            }
            loadThumb(iv, entry.artworkUrl.ifBlank { null }, 190, cornerDp = 11)
            item.addView(iv)
            attachHoldToPeek(
                item,
                { NovaTrack(entry.id, entry.title, entry.artist, "", entry.artworkUrl.ifBlank { null }, isLocal = false) }
            )
            item.addView(TextView(activity).apply {
                text = entry.title
                setTextColor(Color.WHITE)
                textSize = 12.5f
                setTypeface(null, Typeface.BOLD)
                maxLines = 1
                ellipsize = TextUtils.TruncateAt.END
                setPadding(dp(2), dp(8), dp(2), 0)
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            })
            item.addView(TextView(activity).apply {
                text = entry.artist
                setTextColor(SP_SUB)
                textSize = 10.5f
                maxLines = 1
                ellipsize = TextUtils.TruncateAt.END
                setPadding(dp(2), dp(2), dp(2), 0)
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            })
            ownerHeroStrip.addView(item)
        }
    }

    private fun loadFreshHomeFeed(reset: Boolean, bypassCache: Boolean = false) {
        if (isFetchingFeed) return
        if (reset && !bypassCache) {
            val cached = loadCachedFeedTracksIfFresh()
            if (cached != null) {
                feedTracks.clear()
                homeFeedList.removeAllViews()
                homeRowHolders.clear()
                feedBatchIdx = 1
                renderTrendingVibeShelfFrom(cached)
                loadHomeFeaturedAlbumsIfNeeded()
                val rowsToAdd = if (cached.size > 6) cached.drop(6) else cached
                feedTracks.addAll(rowsToAdd)
                appendSpotifyRows(homeFeedList, rowsToAdd, homeRowHolders, cached, fromSearch = false)
                tvFeedLoader.text = "Load more songs..."
                return
            }
        }
        isFetchingFeed = true
        if (reset) {
            feedTracks.clear()
            homeFeedList.removeAllViews()
            homeRowHolders.clear()
            feedBatchIdx = 0
        }
        tvFeedLoader.text = "Loading fresh songs..."

        val exclude = feedTracks.map { it.id }.toSet()
        val idxNow = feedBatchIdx++
        NovaSpotifyTasteEngine.fetchSmartTasteBatch(activity, exclude, idxNow) { batch ->
            isFetchingFeed = false
            if (batch.isNotEmpty()) {
                if (reset) {
                    saveCachedFeedTracks(batch)
                    renderTrendingVibeShelfFrom(batch)
                    loadHomeFeaturedAlbumsIfNeeded()
                }
                val rowsToAdd = if (reset && batch.size > 6) batch.drop(6) else batch
                feedTracks.addAll(rowsToAdd)
                appendSpotifyRows(homeFeedList, rowsToAdd, homeRowHolders, batch, fromSearch = false)
                tvFeedLoader.text = "Load more songs..."
            } else {
                tvFeedLoader.text = "Tap to load next mix..."
            }
            if (reset) finishHomePullRefresh()
        }
    }

    private fun loadHomeFeaturedAlbumsIfNeeded(force: Boolean = false) {
        if (homeAlbumsLoaded && !force) return
        homeAlbumsLoaded = true
        val lp = NovaSpotifyTasteEngine.getLanguageProfile(activity)
        val salt = NovaSpotifyTasteEngine.getRefreshSalt()
        val hindiAlbumSeeds = listOf(
            "bollywood romantic hits 2024 2025",
            "shreya ghoshal vishal mishra albums",
            "atif aslam mohit chauhan albums",
            "anuv jain aditya rikhari indie albums",
            "sonu nigam kk evergreen bollywood"
        )
        val q = when (lp.primaryLanguage) {
            "Punjabi" -> listOf("punjabi hit albums", "diljit karan aujla albums")[salt % 2]
            "English" -> listOf("top pop albums", "billie eilish weeknd albums")[salt % 2]
            "Urdu" -> "coke studio atif albums"
            "Bhojpuri" -> "bhojpuri hit albums"
            "Tamil" -> "anirudh tamil albums"
            "Telugu" -> "telugu hit albums"
            else -> hindiAlbumSeeds[salt % hindiAlbumSeeds.size]
        }
        if (!force) {
            val cachedAlb = loadCachedAlbumsIfFresh(q)
            if (cachedAlb != null) {
                homeAlbumsRow.removeAllViews()
                homeAlbumsSection.visibility = View.VISIBLE
                for (alb in cachedAlb) homeAlbumsRow.addView(buildStackedAlbumCard(alb, cardWidthDp = 144))
                return
            }
        }
        NovaMusicEngine.searchOnlineAlbums(activity, q, (salt % 2) + 1) { albums ->
            // Enforce per-artist/composer cap so no single composer (e.g. Pritam) floods Featured Albums!
            val seenArtists = HashSet<String>()
            val shown = ArrayList<NovaAlbum>()
            val overflow = ArrayList<NovaAlbum>()
            for (alb in albums.filter { !it.artworkUrl.isNullOrBlank() && !NovaSpotifyTasteEngine.isArtistBlocked(it.artist) }.distinctBy { it.id }) {
                val keys = NovaSpotifyTasteEngine.extractAllArtistKeys(alb.artist)
                val duplicateArtist = keys.any { it in seenArtists }
                if (!duplicateArtist) {
                    shown.add(alb)
                    keys.forEach { seenArtists.add(it) }
                } else {
                    overflow.add(alb)
                }
                if (shown.size >= 8) break
            }
            val finalAlbums = (shown + overflow).take(8)
            homeAlbumsRow.removeAllViews()
            if (finalAlbums.isEmpty()) {
                homeAlbumsSection.visibility = View.GONE
                return@searchOnlineAlbums
            }
            saveCachedAlbums(q, finalAlbums)
            homeAlbumsSection.visibility = View.VISIBLE
            for (alb in finalAlbums) {
                homeAlbumsRow.addView(buildStackedAlbumCard(alb, cardWidthDp = 144))
            }
        }
    }

    private fun buildStackedAlbumCard(alb: NovaAlbum, cardWidthDp: Int = 148): LinearLayout {
        val innerArtDp = cardWidthDp - 16
        val card = LinearLayout(activity).apply {
            tag = NOVA_WAVE_ROW_TAG
            orientation = LinearLayout.VERTICAL
            background = GradientDrawable().apply {
                cornerRadius = dp(16).toFloat()
                setColor(SP_CARD)
                setStroke(dp(1), Color.parseColor("#1DFFFFFF"))
            }
            setPadding(dp(8), dp(8), dp(8), dp(10))
            layoutParams = LinearLayout.LayoutParams(dp(cardWidthDp), ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                marginEnd = dp(11)
            }
            setOnClickListener { openAlbumDetail(alb) }
        }

        val stackH = dp(innerArtDp + 8)
        val stackWrap = FrameLayout(activity).apply {
            layoutParams = LinearLayout.LayoutParams(dp(innerArtDp), stackH)
        }
        stackWrap.addView(View(activity).apply {
            layoutParams = FrameLayout.LayoutParams(dp(innerArtDp - 22), dp(12), Gravity.TOP or Gravity.CENTER_HORIZONTAL)
            background = GradientDrawable().apply {
                cornerRadius = dp(6).toFloat()
                setColor(Color.parseColor("#24FFFFFF"))
            }
        })
        stackWrap.addView(View(activity).apply {
            layoutParams = FrameLayout.LayoutParams(dp(innerArtDp - 10), dp(14), Gravity.TOP or Gravity.CENTER_HORIZONTAL).apply {
                topMargin = dp(4)
            }
            background = GradientDrawable().apply {
                cornerRadius = dp(8).toFloat()
                setColor(Color.parseColor("#3B252A38"))
                setStroke(dp(1), Color.parseColor("#24FFFFFF"))
            }
        })
        val artFrame = FrameLayout(activity).apply {
            layoutParams = FrameLayout.LayoutParams(dp(innerArtDp), dp(innerArtDp), Gravity.BOTTOM)
        }
        val iv = ImageView(activity).apply {
            layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
            scaleType = ImageView.ScaleType.CENTER_CROP
        }
        loadThumb(iv, alb.artworkUrl, 240, cornerDp = 11)
        artFrame.addView(iv)

        artFrame.addView(LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            layoutParams = FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.TOP or Gravity.START).apply {
                topMargin = dp(6); marginStart = dp(6)
            }
            background = GradientDrawable().apply {
                cornerRadius = dp(8).toFloat()
                setColor(Color.parseColor("#CC0B0C10"))
                setStroke(dp(1), Color.parseColor("#33FFFFFF"))
            }
            setPadding(dp(6), dp(3), dp(7), dp(3))
            addView(ImageView(activity).apply {
                layoutParams = LinearLayout.LayoutParams(dp(10), dp(10)).apply { marginEnd = dp(4) }
                setImageDrawable(glyph("album", SP_GREEN))
            })
            addView(TextView(activity).apply {
                text = if (alb.songCount > 1) "${alb.songCount} SONGS" else "ALBUM"
                setTextColor(Color.WHITE); textSize = 8.2f; setTypeface(null, Typeface.BOLD); letterSpacing = 0.05f
            })
        })

        artFrame.addView(FrameLayout(activity).apply {
            layoutParams = FrameLayout.LayoutParams(dp(26), dp(26), Gravity.BOTTOM or Gravity.END).apply {
                marginEnd = dp(6); bottomMargin = dp(6)
            }
            background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(Color.parseColor("#EB1ED760")) }
            addView(ImageView(activity).apply {
                layoutParams = FrameLayout.LayoutParams(dp(11), dp(11), Gravity.CENTER)
                setImageResource(R.drawable.ic_play); setColorFilter(Color.BLACK)
            })
        })

        stackWrap.addView(artFrame)
        card.addView(stackWrap)

        card.addView(TextView(activity).apply {
            text = alb.title
            setTextColor(Color.WHITE); textSize = 12.6f; setTypeface(null, Typeface.BOLD)
            maxLines = 1; ellipsize = TextUtils.TruncateAt.END
            setPadding(dp(2), dp(8), dp(2), 0)
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        })
        val sub = listOfNotNull(alb.artist.takeIf { it.isNotBlank() }, alb.year.takeIf { it.isNotBlank() }).joinToString(" • ")
        card.addView(TextView(activity).apply {
            text = sub
            setTextColor(SP_SUB); textSize = 10.5f
            maxLines = 1; ellipsize = TextUtils.TruncateAt.END
            setPadding(dp(2), dp(2), dp(2), 0)
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        })
        applySmoothSpring(card, 0.93f)
        return card
    }

    private fun loadVibeMixIntoFeed() {
        isFetchingFeed = true
        feedTracks.clear()
        homeFeedList.removeAllViews()
        homeRowHolders.clear()
        tvFeedLoader.text = "Building your Vibe Mix..."
        NovaMusicEngine.fetchPersonalizedVibeMix(activity, emptySet()) { raw, title ->
            isFetchingFeed = false
            val filtered = raw.filter { NovaSpotifyTasteEngine.isTrackAllowedByLanguageAndQuality(activity, it) }
            val finalList = if (filtered.isNotEmpty()) filtered else raw
            feedTracks.addAll(finalList)
            tvFeedHeaderSub.text = "$title • ${NovaSpotifyTasteEngine.getTasteBadgeText(activity)}"
            appendSpotifyRows(homeFeedList, finalList, homeRowHolders, feedTracks, fromSearch = false)
            tvFeedLoader.text = "Load more songs..."
        }
    }

    // ================= SUB-PAGE 1: SPOTIFY SEARCH + SEARCH HISTORY =================

    private fun buildSearchPage(topSafe: Int): FrameLayout {
        val pageWrap = FrameLayout(activity).apply {
            layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
            visibility = View.GONE
            setBackgroundColor(SP_BG)
        }
        val sv = TactileWaveScrollView(activity).apply {
            layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
            isVerticalScrollBarEnabled = false
            overScrollMode = View.OVER_SCROLL_NEVER
            setBackgroundColor(SP_BG)
        }
        pageSearchScroll = sv

        searchContent = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(14), topSafe + dp(62), dp(14), dp(156))
        }
        val col = searchContent

        val (sDock, headRow) = createFloatingGlassHeaderDock(
            topSafe = topSafe,
            backdropProvider = { listOf(sv) },
            onFrostedCreated = { searchHeaderFrostedGlass = it }
        )
        searchHeaderDock = sDock
        val btnBack = FrameLayout(activity).apply {
            layoutParams = LinearLayout.LayoutParams(dp(36), dp(36)).apply { marginEnd = dp(10) }
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.parseColor("#22FFFFFF"))
                setStroke(dp(1), Color.parseColor("#2AFFFFFF"))
            }
            addView(ImageView(activity).apply {
                layoutParams = FrameLayout.LayoutParams(dp(17), dp(17), Gravity.CENTER)
                setImageDrawable(glyph("back", Color.WHITE))
            })
            visibility = if (isOnlyMusicMode()) View.GONE else View.VISIBLE
            setOnClickListener { onExitToAppHome() }
        }
        applySmoothSpring(btnBack, 0.88f)
        btnSearchBack = btnBack
        headRow.addView(btnBack)
        headRow.addView(TextView(activity).apply {
            text = "Search"
            setTextColor(Color.WHITE)
            textSize = 19.5f
            setTypeface(null, Typeface.BOLD)
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginStart = dp(2)
            }
        })
        val apiBtn = TextView(activity).apply {
            text = "API"
            setTextColor(Color.parseColor("#0B0C10"))
            textSize = 10.8f
            setTypeface(null, Typeface.BOLD)
            background = GradientDrawable().apply {
                cornerRadius = dp(14).toFloat()
                setColor(Color.parseColor("#FACC15"))
            }
            setPadding(dp(10), dp(6), dp(10), dp(6))
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                marginEnd = dp(8)
            }
            visibility = if (NovaCloudHub.isCurrentUserAdmin()) View.VISIBLE else View.GONE
            setOnClickListener { onOpenApiDialog() }
        }
        btnSearchApiAdmin = apiBtn

        ivAiTopIcon = ImageView(activity).apply {
            layoutParams = LinearLayout.LayoutParams(dp(15), dp(15)).apply { marginEnd = dp(7) }
            setImageDrawable(glyph("ai_sparkle", AI_GOLD))
        }
        aiInfoTopBtn = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            minimumWidth = dp(70)
            minimumHeight = dp(32)
            background = GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                intArrayOf(Color.parseColor("#302612"), Color.parseColor("#16120A"))
            ).apply {
                cornerRadius = dp(16).toFloat()
                setStroke(dp(1), Color.parseColor("#C8D4AF37"))
            }
            setPadding(dp(11), dp(6), dp(12), dp(6))
            addView(ivAiTopIcon)
            addView(TextView(activity).apply {
                text = "AI"
                setTextColor(AI_GOLD_TEXT)
                textSize = 12f
                setTypeface(null, Typeface.BOLD)
                letterSpacing = 0.08f
            })
            setOnClickListener {
                it.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                openAiInfoSheet()
            }
        }
        applySmoothSpring(aiInfoTopBtn, 0.90f)
        headRow.addView(apiBtn)
        headRow.addView(aiInfoTopBtn)

        val searchPillBgIdle = GradientDrawable().apply {
            cornerRadius = dp(16).toFloat()
            setColor(AI_CARD_BG)
            setStroke(dp(1), Color.parseColor("#2AFFFFFF"))
        }
        val searchPillBgFocused = GradientDrawable().apply {
            cornerRadius = dp(16).toFloat()
            setColor(Color.parseColor("#141824"))
            setStroke(dp(1), AI_GOLD)
        }
        searchPillBgIdleRef = searchPillBgIdle
        searchPillBgFocusedRef = searchPillBgFocused

        searchBarHost = FrameLayout(activity).apply {
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(48)).apply {
                topMargin = dp(2)
            }
        }
        clipRounded(searchBarHost, 16)

        searchPill = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = searchPillBgIdle
            setPadding(dp(14), dp(2), dp(8), dp(2))
            layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
        }
        searchPill.addView(ImageView(activity).apply {
            layoutParams = LinearLayout.LayoutParams(dp(20), dp(20)).apply { marginEnd = dp(10) }
            setImageDrawable(glyph("search", SP_SUB))
        })
        ivSearchActionIcon = ImageView(activity).apply {
            layoutParams = FrameLayout.LayoutParams(dp(17), dp(17), Gravity.CENTER)
            setImageDrawable(glyph("mic", AI_GOLD))
        }
        btnSearchAction = FrameLayout(activity).apply {
            layoutParams = LinearLayout.LayoutParams(dp(34), dp(34)).apply { marginEnd = dp(2) }
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.parseColor("#1AFFFFFF"))
                setStroke(dp(1), AI_GOLD)
            }
            addView(ivSearchActionIcon)
            setOnClickListener {
                it.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                if (searchActionIsClear) {
                    etSearch.setText("")
                } else {
                    openVoiceSearchSheet()
                }
            }
        }
        applySmoothSpring(btnSearchAction, 0.86f)

        fun morphSearchActionIcon(toClear: Boolean) {
            if (searchActionIsClear == toClear) return
            searchActionIsClear = toClear
            val targetBgColor = if (toClear) Color.parseColor("#22FFFFFF") else Color.parseColor("#1AFFFFFF")
            val targetStrokeColor = if (toClear) Color.parseColor("#32FFFFFF") else AI_GOLD
            (btnSearchAction.background as? GradientDrawable)?.apply {
                setColor(targetBgColor)
                setStroke(dp(1), targetStrokeColor)
            }
            ivSearchActionIcon.animate().cancel()
            ivSearchActionIcon.animate()
                .scaleX(0.42f)
                .scaleY(0.42f)
                .rotation(if (toClear) 90f else -90f)
                .setDuration(85L)
                .setInterpolator(DecelerateInterpolator())
                .withEndAction {
                    ivSearchActionIcon.setImageDrawable(
                        glyph(if (toClear) "close" else "mic", if (toClear) Color.WHITE else AI_GOLD)
                    )
                    ivSearchActionIcon.rotation = if (toClear) -75f else 75f
                    ivSearchActionIcon.animate()
                        .scaleX(1f)
                        .scaleY(1f)
                        .rotation(0f)
                        .setDuration(175L)
                        .setInterpolator(OvershootInterpolator(1.75f))
                        .start()
                }
                .start()
        }

        etSearch = EditText(activity).apply {
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f)
            background = null
            hint = "Search songs, artists, Hinglish lyrics..."
            setHintTextColor(Color.parseColor("#7D8597"))
            setTextColor(Color.WHITE)
            textSize = 14f
            setSingleLine(true)
            imeOptions = EditorInfo.IME_ACTION_SEARCH
            setOnFocusChangeListener { _, hasFocus ->
                searchPill.background = if (hasFocus) searchPillBgFocused else searchPillBgIdle
            }
            setOnEditorActionListener { _, actionId, _ ->
                if (actionId == EditorInfo.IME_ACTION_SEARCH) {
                    runSpotifySearch(text.toString())
                    true
                } else false
            }
            addTextChangedListener(object : TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, st: Int, c: Int, a: Int) {}
                override fun onTextChanged(s: CharSequence?, st: Int, b: Int, c: Int) {
                    val empty = s.isNullOrBlank()
                    morphSearchActionIcon(toClear = !empty)
                    if (isProgrammaticSearchTextSwap) return
                    val hasDevanagari = !empty && s!!.any { it in '\u0900'..'\u097F' }
                    if (hasDevanagari && !devanagariHintDismissed) {
                        if (devanagariHintCard.visibility != View.VISIBLE) {
                            devanagariHintCard.visibility = View.VISIBLE
                            devanagariHintCard.alpha = 0f
                            devanagariHintCard.animate().alpha(1f).setDuration(150L).start()
                        }
                    } else if (!hasDevanagari) {
                        devanagariHintCard.visibility = View.GONE
                    }
                    if (empty) {
                        devanagariHintDismissed = false
                        devanagariHintCard.visibility = View.GONE
                        pendingSearchDebounce?.let { mainHandler.removeCallbacks(it) }
                        activeSearchRequestSeq++
                        activeSearchIsLyricsMode = false
                        activeSearchQuery = ""
                        hasMoreSearch = false
                        isFetchingSearch = false
                        cancelSearchBarGlow()
                        searchLoadingBox.visibility = View.GONE
                        searchLoadingBox.removeAllViews()
                        searchTypeBar.visibility = View.GONE
                        searchBrowseGrid.visibility = View.VISIBLE
                        searchResultsList.visibility = View.GONE
                        tvSearchLoader.visibility = View.GONE
                        tvSearchHeading.text = "Browse All"
                        renderSearchHistory()
                    }
                }
                override fun afterTextChanged(s: Editable?) {}
            })
        }
        searchPill.addView(etSearch)
        searchPill.addView(btnSearchAction)

        // 100% GPU Left-to-Right Golden Shimmer Wave inside Search Bar (0% Lag!)
        searchGlowWaveView = View(activity).apply {
            layoutParams = FrameLayout.LayoutParams(dp(180), FrameLayout.LayoutParams.MATCH_PARENT, Gravity.START)
            background = GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT,
                intArrayOf(
                    Color.TRANSPARENT,
                    Color.parseColor("#2ED4AF37"),
                    Color.parseColor("#9EF7DF8B"),
                    Color.parseColor("#2ED4AF37"),
                    Color.TRANSPARENT
                )
            )
            visibility = View.GONE
            isClickable = false
            isFocusable = false
        }
        searchBarHost.addView(searchPill)
        searchBarHost.addView(searchGlowWaveView)
        col.addView(searchBarHost)

        // Clean Hinglish Tip Box (appears ONLY if user types Devanagari Hindi!)
        devanagariHintCard = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            visibility = View.GONE
            background = GradientDrawable().apply {
                cornerRadius = dp(14).toFloat()
                setColor(AI_CARD_BG)
                setStroke(dp(1), AI_GOLD)
            }
            setPadding(dp(12), dp(10), dp(8), dp(10))
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                topMargin = dp(10)
            }
        }
        devanagariHintCard.addView(ImageView(activity).apply {
            layoutParams = LinearLayout.LayoutParams(dp(19), dp(19)).apply { marginEnd = dp(10) }
            setImageDrawable(glyph("info", AI_GOLD))
        })
        val hinglishNoticeFull = "बेहतर और सटीक रिज़ल्ट के लिए कृपया Hinglish (जैसे: Tum Hi Ho) में लिखें।"
        val hinglishNoticeSpan = SpannableString(hinglishNoticeFull).apply {
            val hIdx = hinglishNoticeFull.indexOf("Hinglish")
            if (hIdx >= 0) {
                setSpan(ForegroundColorSpan(AI_GOLD_TEXT), hIdx, hIdx + "Hinglish".length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            }
        }
        devanagariHintCard.addView(TextView(activity).apply {
            text = hinglishNoticeSpan
            setTextColor(Color.parseColor("#E2E8F0"))
            textSize = 11.8f
            setLineSpacing(dp(2).toFloat(), 1.12f)
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp(6) }
        })
        devanagariHintCard.addView(FrameLayout(activity).apply {
            layoutParams = LinearLayout.LayoutParams(dp(28), dp(28))
            addView(ImageView(activity).apply {
                layoutParams = FrameLayout.LayoutParams(dp(13), dp(13), Gravity.CENTER)
                setImageDrawable(glyph("close", SP_SUB))
            })
            setOnClickListener {
                devanagariHintDismissed = true
                devanagariHintCard.visibility = View.GONE
            }
        })
        col.addView(devanagariHintCard)

        // Spotify-Style 5-Tab Filter Strip: All | Songs | Playlists | Albums | Artists!
        searchTypeBar = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            visibility = View.GONE
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                topMargin = dp(10)
            }
        }
        val tabStripInner = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        fun makeSearchPillTab(label: String, modeVal: Int): TextView {
            return TextView(activity).apply {
                text = label; textSize = 12.2f; setTypeface(null, Typeface.BOLD); gravity = Gravity.CENTER
                setPadding(dp(14), dp(8), dp(14), dp(8))
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                    marginEnd = dp(8)
                }
                setOnClickListener {
                    if (searchTabMode != modeVal) {
                        searchTabMode = modeVal
                        styleSearchTypeTabs()
                        if (activeSearchQuery.isNotBlank()) runSpotifySearch(activeSearchQuery)
                    }
                }
                applySmoothSpring(this, 0.92f)
            }
        }
        btnSearchTabAll = makeSearchPillTab("All", 0)
        btnSearchTabSongs = makeSearchPillTab("Songs", 1)
        btnSearchTabPlaylists = makeSearchPillTab("Playlists", 2)
        btnSearchTabAlbums = makeSearchPillTab("Albums", 3)
        btnSearchTabArtists = makeSearchPillTab("Artists", 4)
        tabStripInner.addView(btnSearchTabAll)
        tabStripInner.addView(btnSearchTabSongs)
        tabStripInner.addView(btnSearchTabPlaylists)
        tabStripInner.addView(btnSearchTabAlbums)
        tabStripInner.addView(btnSearchTabArtists)
        searchTypeBar.addView(HorizontalScrollView(activity).apply {
            isHorizontalScrollBarEnabled = false
            overScrollMode = View.OVER_SCROLL_NEVER
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            addView(tabStripInner)
        })
        styleSearchTypeTabs()
        col.addView(searchTypeBar)

        // Spotify-Style "Recent searches" Section!
        searchHistorySection = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            visibility = View.GONE
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                topMargin = dp(16)
            }
        }
        val histHead = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        histHead.addView(TextView(activity).apply {
            text = "Recent searches"
            setTextColor(Color.WHITE)
            textSize = 16f
            setTypeface(null, Typeface.BOLD)
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        })
        histHead.addView(TextView(activity).apply {
            text = "Clear all"
            setTextColor(SP_SUB)
            textSize = 11.5f
            setTypeface(null, Typeface.BOLD)
            setPadding(dp(8), dp(4), dp(2), dp(4))
            setOnClickListener {
                NovaSpotifyTasteEngine.clearSearchHistory(activity)
                renderSearchHistory()
            }
        })
        searchHistorySection.addView(histHead)
        searchHistoryList = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                topMargin = dp(6)
            }
        }
        searchHistorySection.addView(searchHistoryList)
        col.addView(searchHistorySection)

        tvSearchHeading = TextView(activity).apply {
            text = "Browse All"
            setTextColor(Color.WHITE)
            textSize = 16.5f
            setTypeface(null, Typeface.BOLD)
            setPadding(0, dp(16), 0, dp(10))
        }
        col.addView(tvSearchHeading)

        searchBrowseGrid = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL }
        val browseCats = listOf(
            Triple("Hindi Hits", "#E13300", "top hindi hits 2026"),
            Triple("Punjabi Vibes", "#1E3264", "latest punjabi hits"),
            Triple("Sad & Soul", "#477D95", "arijit singh sad hindi"),
            Triple("Chill & Lo-Fi", "#0D73EC", "anuv jain chill acoustic"),
            Triple("Party Beats", "#8D67AB", "bollywood party dance hits"),
            Triple("Hip-Hop & Rap", "#BC5900", "seedhe maut raftaar divine rap"),
            Triple("English Pop", "#148A08", "the weeknd english pop hits"),
            Triple("Indie & Acoustic", "#B02897", "aditya rikhari prateek kuhad indie")
        )
        for (r in 0 until 4) {
            val row = LinearLayout(activity).apply {
                orientation = LinearLayout.HORIZONTAL
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(88)).apply {
                    if (r > 0) topMargin = dp(10)
                }
            }
            for (cIdx in 0 until 2) {
                val (lbl, bgHex, query) = browseCats[r * 2 + cIdx]
                val card = FrameLayout(activity).apply {
                    tag = NOVA_WAVE_ROW_TAG
                    background = GradientDrawable(
                        GradientDrawable.Orientation.TL_BR,
                        intArrayOf(Color.parseColor(bgHex), Color.parseColor("#CC141418"))
                    ).apply { cornerRadius = dp(10).toFloat() }
                    setPadding(dp(12), dp(12), dp(12), dp(12))
                    layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f).apply {
                        if (cIdx == 0) marginEnd = dp(10)
                    }
                    setOnClickListener {
                        etSearch.setText(query)
                        runSpotifySearch(query)
                    }
                }
                card.addView(TextView(activity).apply {
                    text = lbl
                    setTextColor(Color.WHITE)
                    textSize = 15.5f
                    setTypeface(null, Typeface.BOLD)
                })
                card.addView(ImageView(activity).apply {
                    layoutParams = FrameLayout.LayoutParams(dp(30), dp(30), Gravity.BOTTOM or Gravity.END)
                    setImageDrawable(glyph("headphones", Color.argb(115, 255, 255, 255)))
                })
                row.addView(card)
            }
            searchBrowseGrid.addView(row)
        }
        col.addView(searchBrowseGrid)

        searchLoadingBox = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            visibility = View.GONE
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        }
        col.addView(searchLoadingBox)

        searchResultsList = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            visibility = View.GONE
        }
        col.addView(searchResultsList)

        tvSearchLoader = TextView(activity).apply {
            text = "Load More Results"
            setTextColor(Color.WHITE)
            textSize = 12.5f
            setTypeface(null, Typeface.BOLD)
            gravity = Gravity.CENTER
            visibility = View.GONE
            background = GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT,
                intArrayOf(Color.parseColor("#241ED760"), Color.parseColor("#141ED760"))
            ).apply {
                cornerRadius = dp(20).toFloat()
                setStroke(dp(1), Color.parseColor("#551ED760"))
            }
            setPadding(dp(14), dp(11), dp(14), dp(11))
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                topMargin = dp(12); bottomMargin = dp(10)
            }
            setOnClickListener { loadNextSearchPage() }
        }
        applySmoothSpring(tvSearchLoader, 0.96f)
        col.addView(tvSearchLoader)

        sv.addView(col)
        pageWrap.addView(sv)
        pageWrap.addView(searchHeaderDock)
        return pageWrap
    }

    /**
     * Flagship 100% GPU Left-to-Right Golden Glow Morph inside the Search Bar (0% Lag!):
     * Sweeps a crisp golden light beam from LEFT -> RIGHT across the search box while fading out
     * the typed lyrics and fading in the verified real song name right in place!
     */
    private fun animateSearchBarGlowToSongName(songLabel: String, isUnavailable: Boolean) {
        if (!::searchGlowWaveView.isInitialized || !::etSearch.isInitialized || songLabel.isBlank()) return
        cancelSearchBarGlow()

        val displayTitle = if (isUnavailable) "$songLabel (Unavailable)" else songLabel

        // Clear cursor focus so no blue selection handle pokes out during morph!
        etSearch.clearFocus()
        try {
            val imm = activity.getSystemService(Context.INPUT_METHOD_SERVICE) as? android.view.inputmethod.InputMethodManager
            imm?.hideSoftInputFromWindow(etSearch.windowToken, 0)
        } catch (_: Throwable) {}

        // Subtle golden border highlight on search pill + calm sparkle rotate on [ ✦ AI ]
        searchPillBgFocusedRef?.let { searchPill.background = it }
        ivAiTopIcon.animate().cancel()
        ivAiTopIcon.rotation = 0f
        ivAiTopIcon.animate().rotation(180f).setDuration(420L).setInterpolator(DecelerateInterpolator()).start()

        // 1. Pure GPU Left -> Right Golden Glow Wave (translationX only, 144Hz butter-smooth!)
        val hostW = searchBarHost.width.takeIf { it > 0 } ?: (activity.resources.displayMetrics.widthPixels - dp(28))
        val waveW = dp(180).toFloat()
        searchGlowWaveView.animate().cancel()
        searchGlowWaveView.visibility = View.VISIBLE
        searchGlowWaveView.alpha = 0f
        searchGlowWaveView.translationX = -waveW
        searchGlowWaveView.animate()
            .translationX(hostW.toFloat() + dp(30).toFloat())
            .alpha(1f)
            .setDuration(780L)
            .setInterpolator(DecelerateInterpolator(1.25f))
            .withEndAction {
                searchGlowWaveView.visibility = View.GONE
                searchGlowWaveView.translationX = -waveW
                searchGlowWaveView.alpha = 0f
            }
            .start()

        // 2. Synchronized Fade-Out lyrics -> Swap to real song name -> Golden Fade-In!
        etSearch.animate().cancel()
        etSearch.animate()
            .alpha(0f)
            .translationX(dp(8).toFloat())
            .setDuration(220L)
            .setInterpolator(DecelerateInterpolator())
            .withEndAction {
                isProgrammaticSearchTextSwap = true
                etSearch.setText(displayTitle)
                etSearch.setSelection(displayTitle.length.coerceAtLeast(0))
                isProgrammaticSearchTextSwap = false
                devanagariHintCard.visibility = View.GONE

                etSearch.setTextColor(AI_GOLD_TEXT)
                etSearch.translationX = -dp(8).toFloat()
                etSearch.alpha = 0f
                etSearch.animate()
                    .alpha(1f)
                    .translationX(0f)
                    .setDuration(300L)
                    .setInterpolator(DecelerateInterpolator(1.6f))
                    .start()
            }
            .start()

        // 3. Calmly settle text back to crisp White & border back to idle after morph finishes
        val settleTask = Runnable {
            etSearch.setTextColor(Color.WHITE)
            if (!etSearch.hasFocus()) {
                searchPillBgIdleRef?.let { searchPill.background = it }
            }
        }
        searchGlowResetRunnable = settleTask
        mainHandler.postDelayed(settleTask, 1250L)
    }

    private fun cancelSearchBarGlow() {
        searchGlowResetRunnable?.let { mainHandler.removeCallbacks(it) }
        searchGlowResetRunnable = null
        if (::searchGlowWaveView.isInitialized) {
            searchGlowWaveView.animate().cancel()
            searchGlowWaveView.visibility = View.GONE
            searchGlowWaveView.alpha = 0f
        }
        if (::etSearch.isInitialized) {
            etSearch.animate().cancel()
            etSearch.alpha = 1f
            etSearch.translationX = 0f
            etSearch.setTextColor(Color.WHITE)
        }
    }

    private fun renderSearchHistory() {
        val items = NovaSpotifyTasteEngine.getSearchHistory(activity)
        val hasQuery = etSearch.text.isNotBlank()
        if (items.isEmpty() || hasQuery) {
            lastSearchHistSig = "EMPTY|$hasQuery"
            searchHistoryList.removeAllViews()
            searchHistorySection.visibility = View.GONE
            return
        }
        val sig = items.take(8).joinToString("|") { "${it.trackId}:${it.query}" } + "|${NovaMusicEngine.currentTrack?.id}"
        if (sig == lastSearchHistSig && searchHistoryList.childCount > 0) {
            searchHistorySection.visibility = View.VISIBLE
            return
        }
        lastSearchHistSig = sig
        searchHistoryList.removeAllViews()
        searchHistorySection.visibility = View.VISIBLE
        items.take(8).forEachIndexed { idx, entry ->
            val row = LinearLayout(activity).apply {
                tag = NOVA_WAVE_ROW_TAG
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(0, dp(6), 0, dp(6))
                setOnClickListener {
                    // DIRECTLY PLAY THAT EXACT SONG — NEVER open search results!
                    NovaSpotifyTasteEngine.playSearchHistoryEntry(activity, entry) { msg ->
                        if (!msg.startsWith("Loading", true) && !msg.startsWith("Playing", true)) {
                            Toast.makeText(activity, msg, Toast.LENGTH_SHORT).show()
                        }
                    }
                }
            }
            val iv = ImageView(activity).apply {
                layoutParams = LinearLayout.LayoutParams(dp(46), dp(46)).apply { marginEnd = dp(11) }
                scaleType = ImageView.ScaleType.CENTER_CROP
            }
            loadThumb(iv, entry.artworkUrl.ifBlank { null }, 96)
            row.addView(iv)

            val tCol = LinearLayout(activity).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            }
            tCol.addView(TextView(activity).apply {
                text = entry.query
                setTextColor(if (NovaMusicEngine.currentTrack?.id == entry.trackId) SP_GREEN else Color.WHITE)
                textSize = 13.8f
                setTypeface(null, Typeface.BOLD)
                maxLines = 1
                ellipsize = TextUtils.TruncateAt.END
            })
            tCol.addView(TextView(activity).apply {
                text = entry.artist.ifBlank { entry.subtitle }
                setTextColor(SP_SUB)
                textSize = 11.2f
                maxLines = 1
                ellipsize = TextUtils.TruncateAt.END
            })
            val btnDel = TextView(activity).apply {
                text = "✕"
                setTextColor(SP_SUB)
                textSize = 15f
                setPadding(dp(12), dp(6), dp(6), dp(6))
                setOnClickListener {
                    NovaMotionEngine.snapDelete(activity, row, SP_GREEN) {
                        NovaSpotifyTasteEngine.removeSearchHistoryAt(activity, idx)
                        renderSearchHistory()
                    }
                }
            }
            row.addView(tCol)
            row.addView(btnDel)
            attachResolvedSwipeToQueue(
                row = row,
                trackId = entry.trackId,
                title = entry.query,
                artist = entry.artist.ifBlank { entry.subtitle },
                artworkUrl = entry.artworkUrl
            )
            searchHistoryList.addView(row)
        }
    }

    private fun styleSearchTypeTabs() {
        fun styleTab(tv: TextView, active: Boolean) {
            tv.setTextColor(if (active) Color.BLACK else Color.parseColor("#E2E8F0"))
            tv.background = GradientDrawable().apply {
                cornerRadius = dp(18).toFloat()
                setColor(if (active) SP_GREEN else SP_CARD)
                if (!active) setStroke(dp(1), Color.parseColor("#24FFFFFF"))
            }
        }
        styleTab(btnSearchTabAll, searchTabMode == 0)
        styleTab(btnSearchTabSongs, searchTabMode == 1)
        styleTab(btnSearchTabPlaylists, searchTabMode == 2)
        styleTab(btnSearchTabAlbums, searchTabMode == 3)
        styleTab(btnSearchTabArtists, searchTabMode == 4)
    }

    private var activeSearchFromVoice = false
    private var activeSearchRequestSeq = 0L
    private var activeSearchIsLyricsMode = false
    private var pendingSearchDebounce: Runnable? = null

    private fun showSplashSearchLoading(isAiLyricsMode: Boolean, tabMode: Int) {
        searchLoadingBox.removeAllViews()
        val accent = when {
            tabMode == 2 -> SP_GREEN
            tabMode == 4 -> Color.parseColor("#A78BFA")
            isAiLyricsMode -> AI_GOLD
            else -> Color.parseColor("#38BDF8")
        }
        // Pure Splash Shimmer Skeleton (ZERO spinning circle, 0% lag!)
        searchLoadingBox.addView(
            buildSpiralLoadingScreen(
                titleText = when {
                    tabMode == 2 -> "Loading Playlists"
                    tabMode == 3 -> "Loading Albums"
                    tabMode == 4 -> "Finding Artists"
                    isAiLyricsMode -> "AI Lyrics Search"
                    else -> "Searching Catalog"
                },
                subtitleText = when {
                    tabMode == 2 -> "Finding curated & trending playlists..."
                    tabMode == 3 -> "Fetching HD collections..."
                    tabMode == 4 -> "Finding verified singers..."
                    isAiLyricsMode -> "Verifying exact official song..."
                    else -> "Finding songs, playlists & artists..."
                },
                skeletonCount = 5,
                accentColor = accent
            )
        )
        searchLoadingBox.visibility = View.VISIBLE
        searchLoadingBox.alpha = 0f
        searchLoadingBox.animate().alpha(1f).setDuration(130L).start()
    }

    private fun hideSplashSearchLoading() {
        searchLoadingBox.animate().cancel()
        searchLoadingBox.visibility = View.GONE
        searchLoadingBox.removeAllViews()
    }

    private fun runSpotifySearch(raw: String, fromVoice: Boolean = false) {
        val q = raw.trim()
        if (q.isEmpty()) return
        pendingSearchDebounce?.let { mainHandler.removeCallbacks(it) }
        val reqSeq = ++activeSearchRequestSeq

        // Instant JioSaavn Share Link Detection (jiosaavn.com/song|album|featured/...)
        if (NovaMusicEngine.isJioSaavnShareLink(q)) {
            searchHistorySection.visibility = View.GONE
            searchBrowseGrid.visibility = View.GONE
            searchResultsList.removeAllViews()
            searchResultsList.visibility = View.GONE
            tvSearchHeading.text = "Opening JioSaavn Link..."
            showSplashSearchLoading(isAiLyricsMode = false, tabMode = 2)
            NovaMusicEngine.resolveJioSaavnLink(activity, q) { resolved ->
                if (activeSearchRequestSeq != reqSeq) return@resolveJioSaavnLink
                hideSplashSearchLoading()
                if (resolved == null || resolved.tracks.isEmpty()) {
                    tvSearchHeading.text = "Link Unavailable"
                    Toast.makeText(activity, "Could not resolve that JioSaavn link", Toast.LENGTH_SHORT).show()
                    return@resolveJioSaavnLink
                }
                if (resolved.type == "SONG") {
                    val trk = resolved.tracks.first()
                    NovaSpotifyTasteEngine.playSearchTrackWithYtRadio(activity, trk)
                    NovaMotionEngine.showGlassToast(activity, "Playing: ${trk.title}", SP_GREEN, bottomClearanceDp = 128)
                } else {
                    openPreloadedCollectionDetail(
                        title = resolved.title,
                        subtitle = resolved.subtitle,
                        artworkUrl = resolved.artworkUrl,
                        tracks = resolved.tracks,
                        isPlaylist = resolved.type == "PLAYLIST"
                    )
                }
            }
            return
        }

        activeSearchQuery = q
        activeSearchFromVoice = fromVoice
        activeSearchIsLyricsMode = false
        searchPage = 1
        hasMoreSearch = true
        isFetchingSearch = false
        searchTracks.clear()
        searchPlaylists.clear()
        searchAlbums.clear()
        searchArtists.clear()
        cancelSearchBarGlow()
        searchTypeBar.visibility = View.VISIBLE
        searchHistorySection.visibility = View.GONE
        searchBrowseGrid.visibility = View.GONE
        searchResultsList.removeAllViews()
        searchRowHolders.clear()
        searchResultsList.visibility = View.GONE

        val modeNow = searchTabMode
        val prelimIntent = if (modeNow == 0 || modeNow == 1) NovaMusicEngine.normalizeLyricsSearchQuery(q).intent else "collection_search"
        val isLikelyLyrics = (modeNow == 0 || modeNow == 1) && prelimIntent == "lyrics_search"

        tvSearchHeading.text = when {
            modeNow == 2 -> "Searching Playlists..."
            modeNow == 3 -> "Searching Albums..."
            modeNow == 4 -> "Searching Artists..."
            isLikelyLyrics -> "Smart AI Search"
            else -> "Searching..."
        }
        tvSearchLoader.visibility = View.GONE
        showSplashSearchLoading(isAiLyricsMode = isLikelyLyrics, tabMode = modeNow)
        pageSearchScroll.scrollTo(0, 0)
        val task = Runnable {
            if (activeSearchRequestSeq == reqSeq && activeSearchQuery == q) {
                loadNextSearchPage()
            }
        }
        pendingSearchDebounce = task
        mainHandler.postDelayed(task, if (fromVoice) 40L else 140L)
    }

    private fun loadNextSearchPage() {
        val q = activeSearchQuery
        if (q.isBlank() || isFetchingSearch || !hasMoreSearch) return
        isFetchingSearch = true
        val pageNow = searchPage
        val modeNow = searchTabMode
        val fromVoiceNow = activeSearchFromVoice
        val requestSeqNow = activeSearchRequestSeq
        if (pageNow > 1) {
            tvSearchLoader.visibility = View.VISIBLE
            tvSearchLoader.text = when (modeNow) {
                2 -> "Loading more playlists..."
                3 -> "Loading more albums..."
                4 -> "Loading more artists..."
                else -> "Loading more songs..."
            }
        }

        // TAB 0: SPOTIFY-STYLE "ALL" (Mixed Playlists + Top Songs + Artists + Albums! Auto-routes to AI Lyrics if lyrics query!)
        if (modeNow == 0) {
            val isLyricsNow = NovaMusicEngine.normalizeLyricsSearchQuery(q).intent == "lyrics_search"
            if (!isLyricsNow) {
                hasMoreSearch = false
                NovaMusicEngine.searchGlobalAll(activity, q) { res ->
                    if (activeSearchRequestSeq != requestSeqNow || activeSearchQuery != q || searchTabMode != 0) return@searchGlobalAll
                    isFetchingSearch = false
                    hideSplashSearchLoading()
                    searchResultsList.visibility = View.VISIBLE
                    searchResultsList.removeAllViews()
                    searchRowHolders.clear()
                    tvSearchLoader.visibility = View.GONE

                    val totalHits = res.playlists.size + res.topSongs.size + res.artists.size + res.albums.size
                    tvSearchHeading.text = "Top Results"

                    if (totalHits == 0) {
                        searchResultsList.addView(buildInstantAiPlaylistPromoCard(q))
                        searchResultsList.addView(TextView(activity).apply {
                            text = "No direct results found. Try the Songs tab or tap Instant AI Playlist above."
                            setTextColor(SP_SUB); textSize = 13f; setPadding(dp(4), dp(10), dp(4), dp(14))
                        })
                        return@searchGlobalAll
                    }

                    fun addAllSectionLabel(title: String, actionText: String, targetMode: Int) {
                        val r = LinearLayout(activity).apply {
                            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                                topMargin = dp(10); bottomMargin = dp(6)
                            }
                        }
                        r.addView(TextView(activity).apply {
                            text = title; setTextColor(Color.WHITE); textSize = 14.5f; setTypeface(null, Typeface.BOLD)
                            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                        })
                        r.addView(TextView(activity).apply {
                            text = actionText; setTextColor(SP_GREEN); textSize = 11.5f; setTypeface(null, Typeface.BOLD)
                            setPadding(dp(8), dp(4), dp(2), dp(4))
                            setOnClickListener {
                                searchTabMode = targetMode
                                styleSearchTypeTabs()
                                runSpotifySearch(q)
                            }
                        })
                        searchResultsList.addView(r)
                    }

                    val qLow = q.lowercase(Locale.ENGLISH)
                    val playlistsFirst = listOf("trending", "tranding", "instagram", "reel", "viral", "playlist", "party", "workout", "gym", "lofi", "chill", "2025", "2026").any { qLow.contains(it) }

                    if (playlistsFirst && res.playlists.isNotEmpty()) {
                        addAllSectionLabel("Playlists", "See all", 2)
                        searchResultsList.addView(buildInstantAiPlaylistPromoCard(q))
                        appendPlaylistRows(searchResultsList, res.playlists.take(4))
                    }

                    if (res.topSongs.isNotEmpty()) {
                        addAllSectionLabel("Songs", "See all", 1)
                        searchTracks.clear()
                        searchTracks.addAll(res.topSongs)
                        appendSpotifyRows(searchResultsList, res.topSongs.take(5), searchRowHolders, searchTracks, fromSearch = true)
                    }

                    if (!playlistsFirst && res.playlists.isNotEmpty()) {
                        addAllSectionLabel("Playlists", "See all", 2)
                        appendPlaylistRows(searchResultsList, res.playlists.take(3))
                    }

                    if (res.artists.isNotEmpty()) {
                        addAllSectionLabel("Artists", "See all", 4)
                        appendArtistRows(searchResultsList, res.artists.take(3))
                    }

                    if (res.albums.isNotEmpty()) {
                        addAllSectionLabel("Albums", "See all", 3)
                        appendAlbumRows(searchResultsList, res.albums.take(3))
                    }
                }
                return
            }
        }

        // TAB 2: PLAYLISTS
        if (modeNow == 2) {
            NovaMusicEngine.searchOnlinePlaylists(activity, q, pageNow) { res ->
                if (activeSearchRequestSeq != requestSeqNow || activeSearchQuery != q || searchTabMode != 2) return@searchOnlinePlaylists
                isFetchingSearch = false
                if (pageNow == 1) {
                    hideSplashSearchLoading()
                    searchResultsList.visibility = View.VISIBLE
                    searchResultsList.addView(buildInstantAiPlaylistPromoCard(q))
                }
                val existing = searchPlaylists.map { it.id }.toHashSet()
                val fresh = res.filter { existing.add(it.id) }
                if (fresh.isNotEmpty()) {
                    searchPlaylists.addAll(fresh)
                    searchPage = pageNow + 1
                    tvSearchHeading.text = "Playlists (${searchPlaylists.size})"
                    appendPlaylistRows(searchResultsList, fresh)
                    tvSearchLoader.visibility = View.VISIBLE
                    tvSearchLoader.text = "Load More Playlists"
                } else {
                    hasMoreSearch = false
                    if (searchPlaylists.isEmpty()) {
                        tvSearchHeading.text = "Playlists"
                        tvSearchLoader.visibility = View.GONE
                        searchResultsList.addView(TextView(activity).apply {
                            text = "Tap the AI Playlist card above to instantly curate a playlist for \"$q\"!"
                            setTextColor(SP_SUB); textSize = 12.5f; setPadding(dp(4), dp(10), dp(4), dp(12))
                        })
                    } else {
                        tvSearchLoader.visibility = View.VISIBLE
                        tvSearchLoader.text = "All ${searchPlaylists.size} playlists loaded"
                    }
                }
            }
            return
        }

        // TAB 3: ALBUMS
        if (modeNow == 3) {
            NovaMusicEngine.searchOnlineAlbums(activity, q, pageNow) { res ->
                if (activeSearchRequestSeq != requestSeqNow || activeSearchQuery != q || searchTabMode != 3) return@searchOnlineAlbums
                isFetchingSearch = false
                if (pageNow == 1) {
                    hideSplashSearchLoading()
                    searchResultsList.visibility = View.VISIBLE
                }
                val existing = searchAlbums.map { it.id }.toHashSet()
                val fresh = res.filter { existing.add(it.id) }
                if (fresh.isNotEmpty()) {
                    searchAlbums.addAll(fresh)
                    searchPage = pageNow + 1
                    tvSearchHeading.text = "Albums (${searchAlbums.size})"
                    appendAlbumRows(searchResultsList, fresh)
                    tvSearchLoader.visibility = View.VISIBLE
                    tvSearchLoader.text = "Load More Albums"
                } else {
                    hasMoreSearch = false
                    if (searchAlbums.isEmpty()) {
                        tvSearchHeading.text = "Albums (0)"
                        tvSearchLoader.visibility = View.GONE
                        searchResultsList.addView(TextView(activity).apply {
                            text = "No albums found. Try another keyword."
                            setTextColor(SP_SUB); textSize = 13f; setPadding(0, dp(14), 0, dp(14))
                        })
                    } else {
                        tvSearchLoader.visibility = View.VISIBLE
                        tvSearchLoader.text = "All ${searchAlbums.size} albums loaded"
                    }
                }
            }
            return
        }

        // TAB 4: ARTISTS
        if (modeNow == 4) {
            NovaMusicEngine.searchOnlineArtists(activity, q, pageNow) { res ->
                if (activeSearchRequestSeq != requestSeqNow || activeSearchQuery != q || searchTabMode != 4) return@searchOnlineArtists
                isFetchingSearch = false
                if (pageNow == 1) {
                    hideSplashSearchLoading()
                    searchResultsList.visibility = View.VISIBLE
                }
                val existing = searchArtists.map { it.id }.toHashSet()
                val fresh = res.filter { existing.add(it.id) }
                if (fresh.isNotEmpty()) {
                    searchArtists.addAll(fresh)
                    searchPage = pageNow + 1
                    tvSearchHeading.text = "Artists (${searchArtists.size})"
                    appendArtistRows(searchResultsList, fresh)
                    tvSearchLoader.visibility = View.VISIBLE
                    tvSearchLoader.text = "Load More Artists"
                } else {
                    hasMoreSearch = false
                    if (searchArtists.isEmpty()) {
                        tvSearchHeading.text = "Artists (0)"
                        tvSearchLoader.visibility = View.GONE
                        searchResultsList.addView(TextView(activity).apply {
                            text = "No artists found. Try another singer name."
                            setTextColor(SP_SUB); textSize = 13f; setPadding(0, dp(14), 0, dp(14))
                        })
                    } else {
                        tvSearchLoader.visibility = View.VISIBLE
                        tvSearchLoader.text = "All ${searchArtists.size} artists loaded"
                    }
                }
            }
            return
        }

        // TAB 1: SONGS (and AI Lyrics mode from Tab 0!)
        val handleSongsResult: (List<NovaTrack>, Set<String>, Boolean, String, Boolean, Boolean) -> Unit = { res, aiIds, resolvedByAi, matchedLbl, songUnavailable, isLyricsMode ->
            if (activeSearchRequestSeq == requestSeqNow && activeSearchQuery == q && (searchTabMode == 1 || searchTabMode == 0)) {
                isFetchingSearch = false
                if (pageNow == 1) {
                    activeSearchIsLyricsMode = isLyricsMode
                    hideSplashSearchLoading()
                    searchResultsList.visibility = View.VISIBLE
                    searchResultsList.alpha = 0f
                    searchResultsList.animate().alpha(1f).setDuration(165L).start()
                }
                if (pageNow == 1 && resolvedByAi && matchedLbl.isNotBlank()) {
                    animateSearchBarGlowToSongName(matchedLbl, songUnavailable)
                }
                val existingIds = searchTracks.map { it.id }.toHashSet()
                val clean = res.filterNot { !aiIds.contains(it.id) && NovaSpotifyTasteEngine.isJunkOrPoetryTrack(it) }
                val candidates = if (clean.isNotEmpty()) clean else res
                val fresh = candidates.filter { existingIds.add(it.id) }

                if (fresh.isNotEmpty()) {
                    searchTracks.addAll(fresh)
                    searchPage = pageNow + 1
                    tvSearchHeading.text = "Top Results (${searchTracks.size})"
                    appendSpotifyRows(
                        container = searchResultsList,
                        tracks = fresh,
                        holderMap = searchRowHolders,
                        contextQueue = searchTracks,
                        fromSearch = true,
                        aiTrackIds = aiIds
                    )
                    if (isLyricsMode) {
                        hasMoreSearch = false
                        tvSearchLoader.visibility = View.VISIBLE
                        tvSearchLoader.text = "Verified lyrics match (${searchTracks.size})"
                    } else {
                        tvSearchLoader.visibility = View.VISIBLE
                        tvSearchLoader.text = "Load More Songs"
                    }
                } else {
                    hasMoreSearch = false
                    if (searchTracks.isEmpty()) {
                        tvSearchHeading.text = "Top Results (0)"
                        tvSearchLoader.visibility = View.GONE
                        if (pageNow == 1 && songUnavailable && matchedLbl.isNotBlank()) {
                            val unavailCard = GoldenSweepCardLayout(activity, cornerRadiusPx = dp(16).toFloat(), playInitialSweep = true).apply {
                                orientation = LinearLayout.VERTICAL
                                setPadding(dp(15), dp(14), dp(15), dp(14))
                                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                                    topMargin = dp(6); bottomMargin = dp(10)
                                }
                            }
                            unavailCard.addView(TextView(activity).apply {
                                text = matchedLbl
                                setTextColor(AI_GOLD_TEXT)
                                textSize = 15f
                                setTypeface(null, Typeface.BOLD)
                            })
                            unavailCard.addView(TextView(activity).apply {
                                text = "Lyrics match mil gaya, lekin ye exact recording abhi streaming catalog me available nahi hai. Koi galat ya unrelated gaana nahi dikhaya gaya."
                                setTextColor(SP_SUB)
                                textSize = 12f
                                setLineSpacing(dp(3).toFloat(), 1.15f)
                                setPadding(0, dp(5), 0, 0)
                            })
                            searchResultsList.addView(unavailCard)
                        } else {
                            searchResultsList.addView(TextView(activity).apply {
                                text = if (isLyricsMode) {
                                    "No matching song found for these lyrics. Try a slightly longer phrase or check spelling."
                                } else {
                                    "No songs found. Try another Hinglish line, song name or artist."
                                }
                                setTextColor(SP_SUB)
                                textSize = 13f
                                setPadding(0, dp(14), 0, dp(14))
                            })
                        }
                    } else {
                        tvSearchLoader.visibility = View.VISIBLE
                        tvSearchLoader.text = "All ${searchTracks.size} results loaded"
                    }
                }
            }
        }

        if (pageNow == 1) {
            NovaMusicEngine.searchSongsUnifiedWithAi(
                context = activity,
                rawQuery = q,
                fromVoice = fromVoiceNow
            ) { unified ->
                handleSongsResult(
                    unified.tracks,
                    unified.aiTrackIds,
                    unified.resolvedByAi,
                    unified.matchedSongLabel,
                    unified.matchedSongUnavailable,
                    unified.isLyricsSearch
                )
            }
        } else if (!activeSearchIsLyricsMode) {
            NovaMusicEngine.searchOnlineJioSaavnPaged(activity, q, pageNow) { res ->
                val ranked = NovaMusicEngine.rankAndFilterTracksForQuality(activity, res, q)
                handleSongsResult(ranked, emptySet(), false, "", false, false)
            }
        } else {
            isFetchingSearch = false
            hasMoreSearch = false
        }
    }

    private fun buildInstantAiPlaylistPromoCard(rawQuery: String): View {
        val cleanLabel = NovaMusicEngine.normalizeGlobalMusicQuery(rawQuery).ifBlank { rawQuery }
        val card = GoldenSweepCardLayout(activity, cornerRadiusPx = dp(16).toFloat(), playInitialSweep = true).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                intArrayOf(Color.parseColor("#2A2210"), AI_CARD_BG)
            ).apply {
                cornerRadius = dp(16).toFloat()
                setStroke(dp(1), Color.parseColor("#88D4AF37"))
            }
            setPadding(dp(12), dp(11), dp(12), dp(11))
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = dp(10)
            }
            setOnClickListener { openInstantAiPlaylist(cleanLabel) }
        }
        val iconBox = FrameLayout(activity).apply {
            layoutParams = LinearLayout.LayoutParams(dp(46), dp(46)).apply { marginEnd = dp(12) }
            background = GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                intArrayOf(Color.parseColor("#D4AF37"), Color.parseColor("#6D4C0E"))
            ).apply { cornerRadius = dp(12).toFloat() }
            addView(ImageView(activity).apply {
                layoutParams = FrameLayout.LayoutParams(dp(22), dp(22), Gravity.CENTER)
                setImageDrawable(glyph("ai_sparkle", Color.parseColor("#0B0C10")))
            })
        }
        val txtCol = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp(8) }
        }
        txtCol.addView(TextView(activity).apply {
            text = "Instant AI Playlist • $cleanLabel"
            setTextColor(AI_GOLD_TEXT); textSize = 13.8f; setTypeface(null, Typeface.BOLD)
            maxLines = 1; ellipsize = TextUtils.TruncateAt.END
        })
        txtCol.addView(TextView(activity).apply {
            text = "Tap to curate 15 real trending songs • Save to Library"
            setTextColor(SP_SUB); textSize = 11f; maxLines = 1; ellipsize = TextUtils.TruncateAt.END
            setPadding(0, dp(2), 0, 0)
        })
        val goPill = TextView(activity).apply {
            text = "Create"
            setTextColor(Color.parseColor("#0B0C10")); textSize = 11.2f; setTypeface(null, Typeface.BOLD)
            background = GradientDrawable().apply { cornerRadius = dp(12).toFloat(); setColor(AI_GOLD) }
            setPadding(dp(10), dp(6), dp(10), dp(6))
        }
        applySmoothSpring(card, 0.96f)
        card.addView(iconBox); card.addView(txtCol); card.addView(goPill)
        return card
    }

    private fun appendPlaylistRows(container: LinearLayout, playlists: List<NovaOnlinePlaylist>) {
        for (pl in playlists) {
            val row = LinearLayout(activity).apply {
                tag = NOVA_WAVE_ROW_TAG
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                background = GradientDrawable().apply {
                    cornerRadius = dp(14).toFloat()
                    setColor(Color.parseColor("#12141B"))
                    setStroke(dp(1), Color.parseColor("#18FFFFFF"))
                }
                setPadding(dp(8), dp(8), dp(8), dp(8))
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                    bottomMargin = dp(7)
                }
                setOnClickListener { openOnlinePlaylistDetail(pl) }
            }
            val iv = ImageView(activity).apply {
                layoutParams = LinearLayout.LayoutParams(dp(54), dp(54)).apply { marginEnd = dp(12) }
                scaleType = ImageView.ScaleType.CENTER_CROP
            }
            loadThumb(iv, pl.artworkUrl, 120, cornerDp = 10)

            val tc = LinearLayout(activity).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp(8) }
            }
            tc.addView(TextView(activity).apply {
                text = pl.title; setTextColor(Color.WHITE); textSize = 14.2f; setTypeface(null, Typeface.BOLD)
                maxLines = 1; ellipsize = TextUtils.TruncateAt.END
            })
            val metaText = buildString {
                append("Playlist")
                if (pl.songCount > 0) append(" • ${pl.songCount} songs")
                else if (pl.subtitle.isNotBlank()) append(" • ${pl.subtitle}")
                if (pl.language.isNotBlank() && !pl.subtitle.contains(pl.language, true)) append(" • ${pl.language}")
            }
            tc.addView(TextView(activity).apply {
                text = metaText; setTextColor(SP_SUB); textSize = 11.2f
                maxLines = 1; ellipsize = TextUtils.TruncateAt.END; setPadding(0, dp(3), 0, 0)
            })

            val btnQuickSave = FrameLayout(activity).apply {
                layoutParams = LinearLayout.LayoutParams(dp(34), dp(34)).apply { marginEnd = dp(4) }
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(Color.parseColor("#1AFFFFFF"))
                    setStroke(dp(1), Color.parseColor("#2AFFFFFF"))
                }
                val ivIcon = ImageView(activity).apply {
                    layoutParams = FrameLayout.LayoutParams(dp(15), dp(15), Gravity.CENTER)
                    setImageDrawable(glyph("plus", Color.WHITE))
                }
                addView(ivIcon)
                setOnClickListener {
                    ivIcon.setImageDrawable(glyph("check", SP_GREEN))
                    NovaMusicEngine.fetchPlaylistSongs(activity, pl.id) { tracks ->
                        if (tracks.isNotEmpty()) {
                            NovaSpotifyTasteEngine.createUserPlaylist(activity, pl.title, tracks)
                            NovaMotionEngine.showGlassToast(
                                activity = activity,
                                message = "Saved \"${pl.title}\" (${tracks.size} songs) to Library!",
                                accentColor = SP_GREEN,
                                bottomClearanceDp = if (::miniBar.isInitialized && miniBar.visibility == View.VISIBLE) 176 else 112
                            )
                        } else {
                            ivIcon.setImageDrawable(glyph("plus", Color.WHITE))
                            Toast.makeText(activity, "Could not load tracks to save", Toast.LENGTH_SHORT).show()
                        }
                    }
                }
            }
            applySmoothSpring(btnQuickSave, 0.85f)

            val chev = ImageView(activity).apply {
                layoutParams = LinearLayout.LayoutParams(dp(16), dp(16))
                setImageDrawable(glyph("chevron_right", SP_SUB))
            }
            row.addView(iv); row.addView(tc); row.addView(btnQuickSave); row.addView(chev)
            container.addView(row)
        }
    }

    private fun appendArtistRows(container: LinearLayout, artists: List<NovaArtistSummary>) {
        for (art in artists) {
            val row = LinearLayout(activity).apply {
                tag = NOVA_WAVE_ROW_TAG
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                background = GradientDrawable().apply {
                    cornerRadius = dp(14).toFloat()
                    setColor(Color.parseColor("#12141B"))
                    setStroke(dp(1), Color.parseColor("#18FFFFFF"))
                }
                setPadding(dp(8), dp(8), dp(10), dp(8))
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                    bottomMargin = dp(7)
                }
                setOnClickListener { openArtistInfoSheet(art.name) }
            }
            val iv = ImageView(activity).apply {
                layoutParams = LinearLayout.LayoutParams(dp(50), dp(50)).apply { marginEnd = dp(12) }
                scaleType = ImageView.ScaleType.CENTER_CROP
                background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(SP_CARD_2) }
                setImageDrawable(glyph("artist", SP_SUB))
            }
            clipCircle(iv)
            if (!art.artworkUrl.isNullOrBlank()) loadThumb(iv, art.artworkUrl, 120)

            val tc = LinearLayout(activity).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp(8) }
            }
            tc.addView(TextView(activity).apply {
                text = art.name; setTextColor(Color.WHITE); textSize = 14.4f; setTypeface(null, Typeface.BOLD)
                maxLines = 1; ellipsize = TextUtils.TruncateAt.END
            })
            tc.addView(TextView(activity).apply {
                text = art.role.ifBlank { "Artist" }; setTextColor(SP_SUB); textSize = 11.2f
                maxLines = 1; ellipsize = TextUtils.TruncateAt.END; setPadding(0, dp(2), 0, 0)
            })
            val chev = ImageView(activity).apply {
                layoutParams = LinearLayout.LayoutParams(dp(16), dp(16))
                setImageDrawable(glyph("chevron_right", SP_SUB))
            }
            row.addView(iv); row.addView(tc); row.addView(chev)
            container.addView(row)
        }
    }

    private fun openPreloadedCollectionDetail(
        title: String,
        subtitle: String,
        artworkUrl: String?,
        tracks: List<NovaTrack>,
        isPlaylist: Boolean
    ) {
        activeDetailTitle = title
        activeDetailIsPlaylist = isPlaylist
        tvAlbumPlayAllLbl.text = if (isPlaylist) "Play All" else "Play Album"
        tvAlbumSaveLbl.text = "Save"; tvAlbumSaveLbl.setTextColor(Color.WHITE)
        switchSubPage(5)
        loadThumb(ivAlbumDetailArt, artworkUrl, 240)
        tvAlbumDetailTitle.text = title
        tvAlbumDetailSub.text = subtitle
        activeAlbumTracks = tracks
        albumDetailList.removeAllViews()
        albumRowHolders.clear()
        appendSpotifyRows(
            albumDetailList,
            tracks,
            albumRowHolders,
            tracks,
            fromSearch = false,
            contextType = if (isPlaylist) "PLAYLIST" else "ALBUM"
        )
    }

    private fun appendAlbumRows(container: LinearLayout, albums: List<NovaAlbum>) {
        for (alb in albums) {
            val row = LinearLayout(activity).apply {
                tag = NOVA_WAVE_ROW_TAG
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                background = GradientDrawable().apply {
                    cornerRadius = dp(14).toFloat()
                    setColor(Color.parseColor("#12141B"))
                    setStroke(dp(1), Color.parseColor("#14FFFFFF"))
                }
                setPadding(dp(8), dp(8), dp(10), dp(8))
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                    bottomMargin = dp(7)
                }
                setOnClickListener { openAlbumDetail(alb) }
            }
            val iv = ImageView(activity).apply {
                layoutParams = LinearLayout.LayoutParams(dp(54), dp(54)).apply { marginEnd = dp(12) }
                scaleType = ImageView.ScaleType.CENTER_CROP
            }
            clipRounded(iv, 10)
            loadThumb(iv, alb.artworkUrl, 120)

            val tc = LinearLayout(activity).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp(8) }
            }
            tc.addView(TextView(activity).apply {
                text = alb.title; setTextColor(Color.WHITE); textSize = 14.2f; setTypeface(null, Typeface.BOLD)
                maxLines = 1; ellipsize = TextUtils.TruncateAt.END
            })
            val metaParts = listOfNotNull(
                alb.artist.takeIf { it.isNotBlank() },
                alb.year.takeIf { it.isNotBlank() },
                if (alb.songCount > 0) "${alb.songCount} songs" else null
            ).joinToString(" • ")
            tc.addView(TextView(activity).apply {
                text = metaParts; setTextColor(SP_SUB); textSize = 11.2f
                maxLines = 1; ellipsize = TextUtils.TruncateAt.END; setPadding(0, dp(3), 0, 0)
            })
            val chev = ImageView(activity).apply {
                layoutParams = LinearLayout.LayoutParams(dp(16), dp(16))
                setImageDrawable(glyph("chevron_right", SP_SUB))
            }
            row.addView(iv); row.addView(tc); row.addView(chev)
            container.addView(row)
        }
    }

    private fun buildAlbumDetailPage(topSafe: Int): ScrollView {
        val sv = TactileWaveScrollView(activity).apply {
            layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
            visibility = View.GONE
            isVerticalScrollBarEnabled = false
            overScrollMode = View.OVER_SCROLL_NEVER
            background = GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                intArrayOf(Color.parseColor("#FF1A2436"), SP_BG, SP_BG)
            )
        }
        albumDetailContent = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(14), topSafe + dp(2), dp(14), dp(28))
        }
        val backBtn = FrameLayout(activity).apply {
            layoutParams = LinearLayout.LayoutParams(dp(36), dp(36))
            background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(Color.parseColor("#44000000")) }
            addView(ImageView(activity).apply {
                layoutParams = FrameLayout.LayoutParams(dp(18), dp(18), Gravity.CENTER)
                setImageDrawable(glyph("back", Color.WHITE))
            })
            setOnClickListener { switchSubPage(1) }
        }
        applySmoothSpring(backBtn, 0.88f)
        albumDetailContent.addView(backBtn)

        val heroRow = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(14) }
        }
        ivAlbumDetailArt = ImageView(activity).apply {
            layoutParams = LinearLayout.LayoutParams(dp(106), dp(106)).apply { marginEnd = dp(14) }
            scaleType = ImageView.ScaleType.CENTER_CROP
        }
        clipRounded(ivAlbumDetailArt, 14)

        val metaCol = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL; layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        tvAlbumDetailTitle = TextView(activity).apply {
            text = "Album"; setTextColor(Color.WHITE); textSize = 19f; setTypeface(null, Typeface.BOLD)
            maxLines = 2; ellipsize = TextUtils.TruncateAt.END
        }
        tvAlbumDetailSub = TextView(activity).apply {
            text = ""; setTextColor(SP_SUB); textSize = 11.8f; setPadding(0, dp(4), 0, dp(10))
        }
        val detailActionsRow = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        tvAlbumPlayAllLbl = TextView(activity).apply {
            text = "Play All"; setTextColor(Color.BLACK); textSize = 12.2f; setTypeface(null, Typeface.BOLD)
        }
        btnAlbumPlayAll = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER
            background = GradientDrawable().apply { cornerRadius = dp(18).toFloat(); setColor(SP_GREEN) }
            setPadding(dp(14), dp(8), dp(16), dp(8))
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                marginEnd = dp(8)
            }
            addView(ImageView(activity).apply {
                layoutParams = LinearLayout.LayoutParams(dp(13), dp(13)).apply { marginEnd = dp(6) }
                setImageResource(R.drawable.ic_play); setColorFilter(Color.BLACK)
            })
            addView(tvAlbumPlayAllLbl)
            setOnClickListener {
                if (activeAlbumTracks.isNotEmpty()) {
                    NovaMusicEngine.shuffleEnabled = false
                    NovaSpotifyTasteEngine.playTrackWithSmartQueue(
                        activity,
                        activeAlbumTracks.first(),
                        activeAlbumTracks,
                        contextType = if (activeDetailIsPlaylist) "PLAYLIST" else "ALBUM"
                    )
                }
            }
        }
        btnAlbumShuffleAll = FrameLayout(activity).apply {
            layoutParams = LinearLayout.LayoutParams(dp(34), dp(34)).apply { marginEnd = dp(8) }
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.parseColor("#24FFFFFF"))
                setStroke(dp(1), Color.parseColor("#33FFFFFF"))
            }
            addView(ImageView(activity).apply {
                layoutParams = FrameLayout.LayoutParams(dp(16), dp(16), Gravity.CENTER)
                setImageDrawable(glyph("shuffle", Color.WHITE))
            })
            setOnClickListener {
                if (activeAlbumTracks.isNotEmpty()) {
                    NovaMusicEngine.shuffleEnabled = true
                    val shuf = activeAlbumTracks.shuffled()
                    NovaSpotifyTasteEngine.playTrackWithSmartQueue(
                        activity,
                        shuf.first(),
                        shuf,
                        contextType = if (activeDetailIsPlaylist) "PLAYLIST" else "ALBUM"
                    )
                }
            }
        }
        tvAlbumSaveLbl = TextView(activity).apply {
            text = "Save"; setTextColor(Color.WHITE); textSize = 11.8f; setTypeface(null, Typeface.BOLD)
        }
        btnAlbumSaveLibrary = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                cornerRadius = dp(18).toFloat()
                setColor(Color.parseColor("#24FFFFFF"))
                setStroke(dp(1), Color.parseColor("#38FFFFFF"))
            }
            setPadding(dp(11), dp(8), dp(12), dp(8))
            addView(ImageView(activity).apply {
                layoutParams = LinearLayout.LayoutParams(dp(13), dp(13)).apply { marginEnd = dp(5) }
                setImageDrawable(glyph("playlist_add", SP_GREEN))
            })
            addView(tvAlbumSaveLbl)
            setOnClickListener {
                if (activeAlbumTracks.isNotEmpty()) {
                    NovaSpotifyTasteEngine.createUserPlaylist(activity, activeDetailTitle, activeAlbumTracks)
                    tvAlbumSaveLbl.text = "Saved"
                    tvAlbumSaveLbl.setTextColor(SP_GREEN)
                    NovaMotionEngine.showGlassToast(
                        activity = activity,
                        message = "Saved \"$activeDetailTitle\" (${activeAlbumTracks.size} songs) to My Playlists!",
                        accentColor = SP_GREEN,
                        bottomClearanceDp = if (::miniBar.isInitialized && miniBar.visibility == View.VISIBLE) 176 else 112
                    )
                }
            }
        }
        applySmoothSpring(btnAlbumPlayAll, 0.93f)
        applySmoothSpring(btnAlbumShuffleAll, 0.88f)
        applySmoothSpring(btnAlbumSaveLibrary, 0.93f)
        detailActionsRow.addView(btnAlbumPlayAll)
        detailActionsRow.addView(btnAlbumShuffleAll)
        detailActionsRow.addView(btnAlbumSaveLibrary)

        metaCol.addView(tvAlbumDetailTitle); metaCol.addView(tvAlbumDetailSub); metaCol.addView(detailActionsRow)
        heroRow.addView(ivAlbumDetailArt); heroRow.addView(metaCol)
        albumDetailContent.addView(heroRow)

        albumDetailList = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(16) }
        }
        albumDetailContent.addView(albumDetailList)
        sv.addView(albumDetailContent)
        return sv
    }

    private fun openAlbumDetail(alb: NovaAlbum) {
        activeDetailTitle = alb.title
        activeDetailIsPlaylist = false
        tvAlbumPlayAllLbl.text = "Play Album"
        tvAlbumSaveLbl.text = "Save"; tvAlbumSaveLbl.setTextColor(Color.WHITE)
        switchSubPage(5)
        loadThumb(ivAlbumDetailArt, alb.artworkUrl, 240)
        tvAlbumDetailTitle.text = alb.title
        tvAlbumDetailSub.text = listOfNotNull(alb.artist.takeIf { it.isNotBlank() }, alb.year.takeIf { it.isNotBlank() }).joinToString(" • ")
        activeAlbumTracks = emptyList()
        albumDetailList.removeAllViews()
        albumRowHolders.clear()
        albumDetailList.addView(
            buildSpiralLoadingScreen(
                titleText = "Loading Album Tracks",
                subtitleText = "Preparing HD tracklist...",
                skeletonCount = 5,
                accentColor = Color.parseColor("#38BDF8")
            )
        )
        NovaMusicEngine.fetchAlbumSongs(activity, alb.id) { tracks ->
            if (subPage != 5 || activeDetailIsPlaylist) return@fetchAlbumSongs
            albumDetailList.removeAllViews()
            albumRowHolders.clear()
            activeAlbumTracks = tracks
            if (tracks.isEmpty()) {
                addEmptyNote(albumDetailList, "Could not load tracks for this album.")
            } else {
                tvAlbumDetailSub.text = "${alb.artist} • ${tracks.size} tracks"
                appendSpotifyRows(albumDetailList, tracks, albumRowHolders, tracks, fromSearch = false, contextType = "ALBUM")
            }
        }
    }

    private fun openOnlinePlaylistDetail(pl: NovaOnlinePlaylist) {
        activeDetailTitle = pl.title
        activeDetailIsPlaylist = true
        tvAlbumPlayAllLbl.text = "Play All"
        tvAlbumSaveLbl.text = "Save"; tvAlbumSaveLbl.setTextColor(Color.WHITE)
        switchSubPage(5)
        loadThumb(ivAlbumDetailArt, pl.artworkUrl, 240)
        tvAlbumDetailTitle.text = pl.title
        tvAlbumDetailSub.text = pl.subtitle.ifBlank { "Public Playlist" }
        activeAlbumTracks = emptyList()
        albumDetailList.removeAllViews()
        albumRowHolders.clear()
        albumDetailList.addView(
            buildSpiralLoadingScreen(
                titleText = "Loading Playlist",
                subtitleText = "Fetching playlist songs...",
                skeletonCount = 6,
                accentColor = SP_GREEN
            )
        )
        NovaMusicEngine.fetchPlaylistSongs(activity, pl.id) { tracks ->
            if (subPage != 5 || !activeDetailIsPlaylist || activeDetailTitle != pl.title) return@fetchPlaylistSongs
            albumDetailList.removeAllViews()
            albumRowHolders.clear()
            activeAlbumTracks = tracks
            if (tracks.isEmpty()) {
                addEmptyNote(albumDetailList, "Could not load tracks for this playlist.")
            } else {
                tvAlbumDetailSub.text = "Playlist • ${tracks.size} songs" + if (pl.language.isNotBlank()) " • ${pl.language}" else ""
                appendSpotifyRows(albumDetailList, tracks, albumRowHolders, tracks, fromSearch = false, contextType = "PLAYLIST")
            }
        }
    }

    private fun openInstantAiPlaylist(vibeQuery: String) {
        val label = vibeQuery.split(Regex("\\s+")).joinToString(" ") { w -> w.replaceFirstChar { it.uppercaseChar() } }
        activeDetailTitle = "$label Mix"
        activeDetailIsPlaylist = true
        tvAlbumPlayAllLbl.text = "Play All"
        tvAlbumSaveLbl.text = "Save"; tvAlbumSaveLbl.setTextColor(Color.WHITE)
        switchSubPage(5)
        loadThumb(ivAlbumDetailArt, null, 240)
        tvAlbumDetailTitle.text = activeDetailTitle
        tvAlbumDetailSub.text = "AI Curating real trending songs..."
        activeAlbumTracks = emptyList()
        albumDetailList.removeAllViews()
        albumRowHolders.clear()
        albumDetailList.addView(
            buildSpiralLoadingScreen(
                titleText = "Curating AI Playlist",
                subtitleText = "Picking best studio hits for \"$vibeQuery\"...",
                skeletonCount = 6,
                accentColor = AI_GOLD
            )
        )
        NovaMusicEngine.buildInstantAiVibePlaylist(activity, vibeQuery) { aiTitle, tracks ->
            if (subPage != 5 || !activeDetailIsPlaylist) return@buildInstantAiVibePlaylist
            activeDetailTitle = aiTitle
            tvAlbumDetailTitle.text = aiTitle
            albumDetailList.removeAllViews()
            albumRowHolders.clear()
            activeAlbumTracks = tracks
            if (tracks.isEmpty()) {
                addEmptyNote(albumDetailList, "Could not curate songs for \"$vibeQuery\". Try another vibe!")
            } else {
                loadThumb(ivAlbumDetailArt, tracks.firstOrNull()?.artworkUrl, 240)
                tvAlbumDetailSub.text = "AI Playlist • ${tracks.size} verified songs"
                appendSpotifyRows(albumDetailList, tracks, albumRowHolders, tracks, fromSearch = false, contextType = "PLAYLIST")
            }
        }
    }

    // ================= SUB-PAGE 2: CARD-BASED "YOUR LIBRARY" + SHAREABLE PLAYLISTS =================

    private fun buildLibraryPage(topSafe: Int): FrameLayout {
        val libWrap = FrameLayout(activity).apply {
            layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
            visibility = View.GONE
            setBackgroundColor(SP_BG)
        }
        val sv = TactileWaveScrollView(activity).apply {
            layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
            isVerticalScrollBarEnabled = false
            overScrollMode = View.OVER_SCROLL_NEVER
            setBackgroundColor(SP_BG)
        }
        pageLibraryScroll = sv
        libraryContent = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(14), topSafe + dp(70), dp(14), dp(156))
        }
        libListContainer = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL }
        libraryContent.addView(libListContainer)
        btnLibBack = FrameLayout(activity)
        sv.addView(libraryContent)

        val (lDock, lCap) = createFloatingGlassHeaderDock(
            topSafe = topSafe,
            backdropProvider = { listOf(sv) },
            onFrostedCreated = { libHeaderFrostedGlass = it }
        )
        libHeaderDock = lDock
        libHeaderCapsule = lCap

        libWrap.addView(sv)
        libWrap.addView(lDock)
        return libWrap
    }

    private fun triggerSharePlaylist(title: String, tracks: List<NovaTrack>, existingCode: String = "") {
        val online = tracks.filterNot { it.isLocal }
        if (online.isEmpty()) {
            Toast.makeText(activity, "Add online songs to share this playlist!", Toast.LENGTH_SHORT).show()
            return
        }
        Toast.makeText(activity, "Generating Playlist Share Card...", Toast.LENGTH_SHORT).show()
        val creator = try { WidgetRefreshHelper.resolveFullUserName(activity, prefs) } catch (_: Throwable) { "NovaMusic User" }
        NovaSpotifyTasteEngine.sharePlaylistToCloud(activity, title, online, existingCode) { code, shareUrl ->
            NovaLiveHub.openPlaylistShareCardDialog(
                activity = activity,
                playlistName = title,
                tracks = online,
                shareCode = code,
                shareUrl = shareUrl,
                creatorName = creator
            )
        }
    }

    private fun showCreatePlaylistDialog(initialTrack: NovaTrack? = null) {
        val et = EditText(activity).apply {
            hint = "Playlist name (e.g. Late Night Chill)"
            setSingleLine(true)
        }
        AlertDialog.Builder(activity)
            .setTitle("Create New Playlist")
            .setView(et)
            .setPositiveButton("Create") { _, _ ->
                val name = et.text.toString().trim()
                if (name.isNotBlank()) {
                    val pl = NovaSpotifyTasteEngine.createUserPlaylist(
                        activity,
                        name,
                        initialTracks = listOfNotNull(initialTrack)
                    )
                    Toast.makeText(
                        activity,
                        if (initialTrack != null) "Created \"${pl.name}\" with ${initialTrack.title}" else "Created \"${pl.name}\"",
                        Toast.LENGTH_SHORT
                    ).show()
                    if (subPage == 2) renderLibraryContent()
                }
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun showImportPlaylistDialog() {
        val et = EditText(activity).apply {
            hint = "Paste Playlist Code (PLxxxxxx) or Share Link"
            setSingleLine(true)
        }
        AlertDialog.Builder(activity)
            .setTitle("Import Shared Playlist")
            .setView(et)
            .setPositiveButton("Import") { _, _ ->
                val input = et.text.toString().trim()
                if (input.isNotBlank()) {
                    NovaSpotifyTasteEngine.importSharedPlaylistByCode(activity, input) { pl, msg ->
                        Toast.makeText(activity, msg, Toast.LENGTH_LONG).show()
                        if (pl != null) {
                            libActiveCardKey = "UPL:${pl.id}"
                            renderLibraryContent()
                        }
                    }
                }
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun openAddToPlaylistSheet(track: NovaTrack) {
        val playlists = NovaSpotifyTasteEngine.getUserPlaylists(activity)
        tvSelectorTitle.text = "Add to Playlist"
        selectorListCol.removeAllViews()

        val btnNew = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER
            background = GradientDrawable().apply { cornerRadius = dp(15).toFloat(); setColor(SP_GREEN) }
            setPadding(dp(14), dp(11), dp(14), dp(11))
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(10) }
            addView(ImageView(activity).apply {
                layoutParams = LinearLayout.LayoutParams(dp(16), dp(16)).apply { marginEnd = dp(7) }
                setImageDrawable(glyph("plus", Color.BLACK))
            })
            addView(TextView(activity).apply { text = "Create New Playlist"; setTextColor(Color.BLACK); textSize = 13f; setTypeface(null, Typeface.BOLD) })
            setOnClickListener {
                closeSmokedSelectorSheet()
                showCreatePlaylistDialog(initialTrack = track)
            }
        }
        applySmoothSpring(btnNew, 0.95f)
        selectorListCol.addView(btnNew)

        for (pl in playlists) {
            val row = LinearLayout(activity).apply {
                orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                background = GradientDrawable().apply { cornerRadius = dp(14).toFloat(); setColor(SP_CARD); setStroke(dp(1), Color.parseColor("#16FFFFFF")) }
                setPadding(dp(12), dp(11), dp(12), dp(11))
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(7) }
                setOnClickListener {
                    closeSmokedSelectorSheet()
                    val added = NovaSpotifyTasteEngine.addTrackToUserPlaylist(activity, pl.id, track)
                    Toast.makeText(activity, if (added) "Added to ${pl.name}" else "Already in ${pl.name}", Toast.LENGTH_SHORT).show()
                }
            }
            applySmoothSpring(row, 0.96f)
            val iv = ImageView(activity).apply {
                layoutParams = LinearLayout.LayoutParams(dp(38), dp(38)).apply { marginEnd = dp(10) }
                scaleType = ImageView.ScaleType.CENTER_CROP
            }
            clipRounded(iv, 8)
            loadThumb(iv, pl.tracks.firstOrNull()?.artworkUrl, 90)
            val col = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL; layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f) }
            col.addView(TextView(activity).apply { text = pl.name; setTextColor(Color.WHITE); textSize = 13.8f; setTypeface(null, Typeface.BOLD); maxLines = 1 })
            col.addView(TextView(activity).apply { text = "${pl.tracks.size} songs"; setTextColor(SP_SUB); textSize = 11f })
            row.addView(iv); row.addView(col)
            selectorListCol.addView(row)
        }

        selectorBackdrop.bringToFront()
        selectorBackdrop.visibility = View.VISIBLE
        selectorBackdrop.alpha = 0f
        selectorBackdrop.animate().alpha(1f).setDuration(150L).start()
        selectorSheetCard.translationY = dp(220).toFloat()
        selectorSheetCard.animate().translationY(0f).setDuration(210L).setInterpolator(DecelerateInterpolator()).start()
    }

    private fun renderLibraryContent(force: Boolean = false) {
        val activeKey = libActiveCardKey
        val uPlSig = NovaSpotifyTasteEngine.getUserPlaylists(activity).joinToString(",") { "${it.id}:${it.name}:${it.tracks.size}" }
        val blkSig = "${NovaSpotifyTasteEngine.getBlockedSongs().size}:${NovaSpotifyTasteEngine.getBlockedArtists().size}:$blockedSubFilter"
        val repSig = NovaSpotifyTasteEngine.getReplayMixEntries(activity, 20).size
        val sig = "$activeKey|${NovaSpotifyTasteEngine.getOwnerPlaylist().size}|${prefs.getLikedTracks().size}|${NovaSpotifyTasteEngine.getManualQueue().size}|${getLocalSongs().size}|${isOnlyMusicMode()}|$uPlSig|$blkSig|$repSig"
        if (!force && sig == lastLibSig && libListContainer.childCount > 0) return
        lastLibSig = sig
        libListContainer.removeAllViews()
        libRowHolders.clear()

        if (activeKey == null) {
            renderLibraryCardsHub()
        } else {
            renderLibraryInsideCollection(activeKey)
        }
    }

    private fun renderLibraryCardsHub() {
        libHeaderCapsule.removeAllViews()
        val backBtn = FrameLayout(activity).apply {
            layoutParams = LinearLayout.LayoutParams(dp(36), dp(36)).apply { marginEnd = dp(10) }
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.parseColor("#22FFFFFF"))
                setStroke(dp(1), Color.parseColor("#2AFFFFFF"))
            }
            addView(ImageView(activity).apply {
                layoutParams = FrameLayout.LayoutParams(dp(17), dp(17), Gravity.CENTER)
                setImageDrawable(glyph("back", Color.WHITE))
            })
            visibility = if (isOnlyMusicMode()) View.GONE else View.VISIBLE
            setOnClickListener { onExitToAppHome() }
        }
        applySmoothSpring(backBtn, 0.88f)
        btnLibBack = backBtn
        libHeaderCapsule.addView(backBtn)
        libHeaderCapsule.addView(TextView(activity).apply {
            text = "Your Library"
            setTextColor(Color.WHITE); textSize = 19.5f; setTypeface(null, Typeface.BOLD)
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginStart = dp(2) }
        })

        val btnImport = makeSmallPillBtn("Import", Color.parseColor("#24FFFFFF"), Color.WHITE) { showImportPlaylistDialog() }
            .apply { (layoutParams as LinearLayout.LayoutParams).marginEnd = dp(6) }
        val btnNew = makeSmallPillBtn("+ New", SP_GREEN, Color.BLACK) { showCreatePlaylistDialog() }
        applySmoothSpring(btnImport, 0.92f); applySmoothSpring(btnNew, 0.92f)
        libHeaderCapsule.addView(btnImport); libHeaderCapsule.addView(btnNew)

        val ownerCnt = NovaSpotifyTasteEngine.getOwnerPlaylist().size
        val likedCnt = prefs.getLikedTracks().size
        val queueCnt = NovaSpotifyTasteEngine.getManualQueue().size
        val replayCnt = NovaSpotifyTasteEngine.getReplayMixEntries(activity, 20).size
        val offCnt = (prefs.getRecentTracks().filter { NovaMusicEngine.isTrackCachedOffline(activity, it) }.map { it.id } + getLocalSongs().map { it.id }).distinct().size
        val localCnt = getLocalSongs().size
        val blockedCnt = NovaSpotifyTasteEngine.getTotalBlockedCount()

        data class LibCardSpec(val key: String, val title: String, val sub: String, val icon: String, val c1: String, val c2: String, val onTap: () -> Unit)
        val cards = listOf(
            LibCardSpec("OWNER", "Owner Playlist", if (NovaCloudHub.isCurrentUserAdmin()) "$ownerCnt curated picks" else "$ownerCnt • Non-Editable", "crown", "#1DB954", "#0B3D1D") { libActiveCardKey = "OWNER"; renderLibraryContent() },
            LibCardSpec("LIKED", "Liked Songs", "$likedCnt saved songs", "heart", "#7C3AED", "#2E1065") { libActiveCardKey = "LIKED"; renderLibraryContent() },
            LibCardSpec("REPLAY", "Your Replay Mix", if (replayCnt > 0) "$replayCnt on repeat" else "Cloud synced mix", "repeat", "#0284C7", "#0C2D57") { libActiveCardKey = "REPLAY"; renderLibraryContent() },
            LibCardSpec("QUEUE", "Up Next Queue", if (queueCnt > 0) "$queueCnt queued" else "Manage queue", "queue", "#2563EB", "#172554") { libActiveCardKey = "QUEUE"; renderLibraryContent() },
            LibCardSpec("OFFLINE", "Offline Ready", "$offCnt available", "download", "#059669", "#064E3B") { libActiveCardKey = "OFFLINE"; renderLibraryContent() },
            LibCardSpec("LOCAL", "Phone Music", if (localCnt > 0) "$localCnt local files" else "Tap to scan", "headphones", "#EA580C", "#7C2D12") { requestLoadLocalSongs(); libActiveCardKey = "LOCAL"; renderLibraryContent() },
            LibCardSpec("ROOMS", "Live Rooms", "Listen with friends", "rooms", "#E11D48", "#881337") { onOpenLiveRooms(0) },
            LibCardSpec("BLOCKED", "Blocked", if (blockedCnt > 0) "$blockedCnt blocked" else "Songs & singers", "ban", "#991B1B", "#3B0A0A") { libActiveCardKey = "BLOCKED"; renderLibraryContent() }
        )

        val grid = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(16) }
        }
        for (r in 0 until 4) {
            val row = LinearLayout(activity).apply {
                orientation = LinearLayout.HORIZONTAL
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(96)).apply {
                    if (r > 0) topMargin = dp(10)
                }
            }
            for (c in 0 until 2) {
                val spec = cards[r * 2 + c]
                val card = LinearLayout(activity).apply {
                    tag = NOVA_WAVE_ROW_TAG
                    orientation = LinearLayout.VERTICAL
                    gravity = Gravity.BOTTOM
                    background = GradientDrawable(
                        GradientDrawable.Orientation.TL_BR,
                        intArrayOf(Color.parseColor(spec.c1), Color.parseColor(spec.c2))
                    ).apply {
                        cornerRadius = dp(16).toFloat()
                        setStroke(dp(1), Color.parseColor("#2AFFFFFF"))
                    }
                    setPadding(dp(13), dp(11), dp(13), dp(12))
                    layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f).apply {
                        if (c == 0) marginEnd = dp(10)
                    }
                    setOnClickListener { spec.onTap() }
                }
                val iconTop = FrameLayout(activity).apply {
                    layoutParams = LinearLayout.LayoutParams(dp(34), dp(34)).apply { bottomMargin = dp(8) }
                    background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(Color.parseColor("#33000000")) }
                    addView(ImageView(activity).apply {
                        layoutParams = FrameLayout.LayoutParams(dp(18), dp(18), Gravity.CENTER)
                        setImageDrawable(glyph(spec.icon, Color.WHITE))
                    })
                }
                card.addView(iconTop)
                card.addView(TextView(activity).apply {
                    text = spec.title; setTextColor(Color.WHITE); textSize = 14f; setTypeface(null, Typeface.BOLD); maxLines = 1
                })
                card.addView(TextView(activity).apply {
                    text = spec.sub; setTextColor(Color.parseColor("#CCFFFFFF")); textSize = 10.8f; maxLines = 1
                })
                row.addView(card)
            }
            grid.addView(row)
        }
        libListContainer.addView(grid)

        val userPlaylists = NovaSpotifyTasteEngine.getUserPlaylists(activity)
        val plHead = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(22); bottomMargin = dp(10) }
        }
        plHead.addView(TextView(activity).apply {
            text = "My Playlists (${userPlaylists.size})"
            setTextColor(Color.WHITE); textSize = 17.5f; setTypeface(null, Typeface.BOLD)
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        })
        libListContainer.addView(plHead)

        if (userPlaylists.isEmpty()) {
            val emptyPl = LinearLayout(activity).apply {
                tag = NOVA_WAVE_ROW_TAG
                orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                background = GradientDrawable().apply { cornerRadius = dp(16).toFloat(); setColor(SP_CARD); setStroke(dp(1), Color.parseColor("#18FFFFFF")) }
                setPadding(dp(14), dp(14), dp(14), dp(14))
                setOnClickListener { showCreatePlaylistDialog() }
            }
            val ic = FrameLayout(activity).apply {
                layoutParams = LinearLayout.LayoutParams(dp(42), dp(42)).apply { marginEnd = dp(12) }
                background = GradientDrawable().apply { cornerRadius = dp(11).toFloat(); setColor(Color.parseColor("#241ED760")) }
                addView(ImageView(activity).apply {
                    layoutParams = FrameLayout.LayoutParams(dp(20), dp(20), Gravity.CENTER)
                    setImageDrawable(glyph("playlist_add", SP_GREEN))
                })
            }
            val tc = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL; layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f) }
            tc.addView(TextView(activity).apply { text = "Create & Share Your Playlist"; setTextColor(Color.WHITE); textSize = 14f; setTypeface(null, Typeface.BOLD) })
            tc.addView(TextView(activity).apply { text = "Build custom playlists and share them with friends by code or link."; setTextColor(SP_SUB); textSize = 11.2f; setPadding(0, dp(2), 0, 0) })
            emptyPl.addView(ic); emptyPl.addView(tc)
            libListContainer.addView(emptyPl)
        } else {
            val dtShort = SimpleDateFormat("d MMM", Locale.ENGLISH)
            for (pl in userPlaylists) {
                val card = LinearLayout(activity).apply {
                    tag = NOVA_WAVE_ROW_TAG
                    orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                    background = GradientDrawable().apply {
                        cornerRadius = dp(16).toFloat()
                        setColor(SP_CARD)
                        setStroke(dp(1), Color.parseColor("#1AFFFFFF"))
                    }
                    setPadding(dp(10), dp(10), dp(8), dp(10))
                    layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(9) }
                    setOnClickListener {
                        libActiveCardKey = "UPL:${pl.id}"
                        renderLibraryContent()
                    }
                }
                val iv = ImageView(activity).apply {
                    layoutParams = LinearLayout.LayoutParams(dp(54), dp(54)).apply { marginEnd = dp(12) }
                    scaleType = ImageView.ScaleType.CENTER_CROP
                }
                clipRounded(iv, 11)
                loadThumb(iv, pl.tracks.firstOrNull()?.artworkUrl, 120)

                val tc = LinearLayout(activity).apply {
                    orientation = LinearLayout.VERTICAL
                    layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp(6) }
                }
                tc.addView(TextView(activity).apply {
                    text = pl.name; setTextColor(Color.WHITE); textSize = 14.8f; setTypeface(null, Typeface.BOLD)
                    maxLines = 1; ellipsize = TextUtils.TruncateAt.END
                })
                val dateLbl = if (pl.createdAt > 0L) dtShort.format(Date(pl.createdAt)) else "Today"
                val songWord = if (pl.tracks.size == 1) "song" else "songs"
                tc.addView(TextView(activity).apply {
                    text = "${pl.tracks.size} $songWord  •  $dateLbl"
                    setTextColor(SP_SUB); textSize = 11.2f; maxLines = 1; setPadding(0, dp(3), 0, 0)
                })

                val btnMorePl = FrameLayout(activity).apply {
                    layoutParams = LinearLayout.LayoutParams(dp(36), dp(36))
                    background = GradientDrawable().apply {
                        shape = GradientDrawable.OVAL
                        setColor(Color.parseColor("#14FFFFFF"))
                    }
                    addView(ImageView(activity).apply {
                        layoutParams = FrameLayout.LayoutParams(dp(18), dp(18), Gravity.CENTER)
                        setImageDrawable(glyph("more", SP_SUB))
                    })
                    setOnClickListener { anchor ->
                        showPlaylistAnchoredMenu(anchor, pl)
                    }
                }
                applySmoothSpring(btnMorePl, 0.86f)
                card.addView(iv); card.addView(tc); card.addView(btnMorePl)
                libListContainer.addView(card)
            }
        }
    }

    private fun formatPlaylistDuration(tracks: List<NovaTrack>): String {
        val totalSec = tracks.sumOf { (it.durationMs / 1000L).coerceAtLeast(0L) }
        if (totalSec <= 0L) return "—"
        val hrs = totalSec / 3600L
        val mins = (totalSec % 3600L) / 60L
        return if (hrs > 0L) "${hrs}h ${mins}m" else "${mins.coerceAtLeast(1L)} min"
    }

    private fun openPlaylistDetailsSheet(pl: NovaSpotifyTasteEngine.UserPlaylist) {
        tvSelectorTitle.text = "Playlist Details"
        selectorListCol.removeAllViews()

        val dtFull = SimpleDateFormat("dd MMM yyyy • hh:mm a", Locale.ENGLISH)
        val createdStr = if (pl.createdAt > 0L) dtFull.format(Date(pl.createdAt)) else "Just now"
        val updatedStr = if (pl.updatedAt > 0L) dtFull.format(Date(pl.updatedAt)) else "Just now"
        val onlineCnt = pl.tracks.count { !it.isLocal }
        val localCnt = pl.tracks.count { it.isLocal }

        val hero = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            background = GradientDrawable().apply {
                cornerRadius = dp(16).toFloat(); setColor(SP_CARD); setStroke(dp(1), Color.parseColor("#24FFFFFF"))
            }
            setPadding(dp(12), dp(12), dp(12), dp(12))
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(12) }
        }
        val iv = ImageView(activity).apply {
            layoutParams = LinearLayout.LayoutParams(dp(56), dp(56)).apply { marginEnd = dp(12) }
            scaleType = ImageView.ScaleType.CENTER_CROP
        }
        clipRounded(iv, 10)
        loadThumb(iv, pl.tracks.firstOrNull()?.artworkUrl, 120)
        val hc = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL; layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f) }
        hc.addView(TextView(activity).apply { text = pl.name; setTextColor(Color.WHITE); textSize = 16f; setTypeface(null, Typeface.BOLD); maxLines = 1; ellipsize = TextUtils.TruncateAt.END })
        hc.addView(TextView(activity).apply { text = "Created by ${pl.createdBy}"; setTextColor(SP_SUB); textSize = 11.5f; setPadding(0, dp(2), 0, 0) })
        hero.addView(iv); hero.addView(hc)
        selectorListCol.addView(hero)

        val infoCard = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            background = GradientDrawable().apply {
                cornerRadius = dp(16).toFloat(); setColor(SP_CARD); setStroke(dp(1), Color.parseColor("#18FFFFFF"))
            }
            setPadding(dp(14), dp(6), dp(14), dp(6))
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(12) }
        }
        fun addDetailRow(label: String, value: String, isLast: Boolean = false) {
            val r = LinearLayout(activity).apply {
                orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                setPadding(0, dp(9), 0, dp(9))
            }
            r.addView(TextView(activity).apply {
                text = label; setTextColor(SP_SUB); textSize = 12f
                layoutParams = LinearLayout.LayoutParams(dp(110), ViewGroup.LayoutParams.WRAP_CONTENT)
            })
            r.addView(TextView(activity).apply {
                text = value; setTextColor(Color.WHITE); textSize = 12.5f; setTypeface(null, Typeface.BOLD)
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            })
            infoCard.addView(r)
            if (!isLast) {
                infoCard.addView(View(activity).apply {
                    layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(1))
                    setBackgroundColor(Color.parseColor("#12FFFFFF"))
                })
            }
        }
        addDetailRow("Total Songs", "${pl.tracks.size} Tracks ($onlineCnt Online, $localCnt Local)")
        addDetailRow("Total Duration", formatPlaylistDuration(pl.tracks))
        addDetailRow("Created Date", createdStr)
        addDetailRow("Last Updated", updatedStr)
        addDetailRow("Share Code", pl.shareCode.ifBlank { "—" }, isLast = true)
        selectorListCol.addView(infoCard)

        val btnRow = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL }
        val btnCopy = TextView(activity).apply {
            text = "Copy Code"; setTextColor(Color.WHITE); textSize = 12.5f; setTypeface(null, Typeface.BOLD); gravity = Gravity.CENTER
            background = GradientDrawable().apply { cornerRadius = dp(14).toFloat(); setColor(SP_CARD_2); setStroke(dp(1), Color.parseColor("#2AFFFFFF")) }
            setPadding(dp(12), dp(11), dp(12), dp(11))
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp(8) }
            setOnClickListener {
                val cm = activity.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                cm.setPrimaryClip(ClipData.newPlainText("Playlist Code", pl.shareCode))
                Toast.makeText(activity, "Copied code: ${pl.shareCode}", Toast.LENGTH_SHORT).show()
            }
        }
        val btnShare = TextView(activity).apply {
            text = "Share Playlist"; setTextColor(Color.BLACK); textSize = 12.5f; setTypeface(null, Typeface.BOLD); gravity = Gravity.CENTER
            background = GradientDrawable().apply { cornerRadius = dp(14).toFloat(); setColor(SP_GREEN) }
            setPadding(dp(12), dp(11), dp(12), dp(11))
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            setOnClickListener {
                closeSmokedSelectorSheet()
                triggerSharePlaylist(pl.name, pl.tracks, pl.shareCode)
            }
        }
        applySmoothSpring(btnCopy, 0.95f); applySmoothSpring(btnShare, 0.95f)
        btnRow.addView(btnCopy); btnRow.addView(btnShare)
        selectorListCol.addView(btnRow)

        selectorBackdrop.bringToFront()
        selectorBackdrop.visibility = View.VISIBLE
        selectorBackdrop.alpha = 0f
        selectorBackdrop.animate().alpha(1f).setDuration(150L).start()
        selectorSheetCard.translationY = dp(220).toFloat()
        selectorSheetCard.animate().translationY(0f).setDuration(210L).setInterpolator(DecelerateInterpolator()).start()
    }

    private fun showRenamePlaylistDialog(pl: NovaSpotifyTasteEngine.UserPlaylist) {
        val et = EditText(activity).apply {
            hint = "Playlist name"
            setText(pl.name)
            setSingleLine(true)
        }
        val wrap = LinearLayout(activity).apply { setPadding(dp(20), dp(10), dp(20), dp(4)); addView(et) }
        AlertDialog.Builder(activity)
            .setTitle("Rename Playlist")
            .setView(wrap)
            .setPositiveButton("Save") { _, _ ->
                val v = et.text.toString().trim()
                if (v.isNotBlank()) {
                    NovaSpotifyTasteEngine.renameUserPlaylist(activity, pl.id, v)
                    renderLibraryContent()
                    Toast.makeText(activity, "Renamed to \"$v\"", Toast.LENGTH_SHORT).show()
                }
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun showPlaylistAnchoredMenu(anchor: View, pl: NovaSpotifyTasteEngine.UserPlaylist) {
        popupCard.removeAllViews()

        val head = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(8), dp(4), dp(8), dp(9))
        }
        val ivPop = ImageView(activity).apply {
            layoutParams = LinearLayout.LayoutParams(dp(38), dp(38)).apply { marginEnd = dp(10) }
            scaleType = ImageView.ScaleType.CENTER_CROP
        }
        clipRounded(ivPop, 8)
        loadThumb(ivPop, pl.tracks.firstOrNull()?.artworkUrl, 84)
        val hTxt = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL; layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f) }
        hTxt.addView(TextView(activity).apply { text = pl.name; setTextColor(Color.WHITE); textSize = 13.4f; setTypeface(null, Typeface.BOLD); maxLines = 1; ellipsize = TextUtils.TruncateAt.END })
        hTxt.addView(TextView(activity).apply { text = "${pl.tracks.size} songs • ${pl.shareCode}"; setTextColor(SP_SUB); textSize = 10.5f; maxLines = 1 })
        head.addView(ivPop); head.addView(hTxt)
        popupCard.addView(head)

        popupCard.addView(View(activity).apply {
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(1)).apply { marginStart = dp(6); marginEnd = dp(6); bottomMargin = dp(6) }
            setBackgroundColor(Color.parseColor("#22FFFFFF"))
        })

        fun addPlAction(icon: String, label: String, tint: Int, onTap: () -> Unit) {
            val row = LinearLayout(activity).apply {
                orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                background = GradientDrawable().apply { cornerRadius = dp(13).toFloat(); setColor(Color.parseColor("#0DFFFFFF")) }
                setPadding(dp(8), dp(8), dp(12), dp(8))
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(4) }
                setOnClickListener { dismissGlassPopup(); onTap() }
            }
            val iconBadge = FrameLayout(activity).apply {
                layoutParams = LinearLayout.LayoutParams(dp(30), dp(30)).apply { marginEnd = dp(10) }
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(Color.argb(36, Color.red(tint), Color.green(tint), Color.blue(tint)))
                    setStroke(dp(1), Color.argb(65, Color.red(tint), Color.green(tint), Color.blue(tint)))
                }
                addView(ImageView(activity).apply {
                    layoutParams = FrameLayout.LayoutParams(dp(15), dp(15), Gravity.CENTER)
                    setImageDrawable(glyph(icon, tint))
                })
            }
            row.addView(iconBadge)
            row.addView(TextView(activity).apply {
                text = label; setTextColor(if (tint == Color.parseColor("#F87171")) tint else Color.WHITE)
                textSize = 12.8f; setTypeface(null, Typeface.BOLD)
            })
            applySmoothSpring(row, 0.95f)
            popupCard.addView(row)
        }

        if (pl.tracks.isNotEmpty()) {
            addPlAction("play_next", "Play Playlist", SP_GREEN) {
                NovaSpotifyTasteEngine.playTrackWithSmartQueue(activity, pl.tracks.first(), pl.tracks)
            }
        }
        addPlAction("share", "Share Playlist", Color.parseColor("#7DD3FC")) {
            triggerSharePlaylist(pl.name, pl.tracks, pl.shareCode)
        }
        addPlAction("clock", "View Details", Color.parseColor("#C4B5FD")) {
            openPlaylistDetailsSheet(pl)
        }
        addPlAction("pencil", "Rename Playlist", Color.WHITE) {
            showRenamePlaylistDialog(pl)
        }
        addPlAction("trash", "Delete Playlist", Color.parseColor("#F87171")) {
            AlertDialog.Builder(activity)
                .setTitle("Delete Playlist")
                .setMessage("Delete \"${pl.name}\" permanently?")
                .setPositiveButton("Delete") { _, _ ->
                    NovaSpotifyTasteEngine.deleteUserPlaylist(activity, pl.id)
                    if (libActiveCardKey == "UPL:${pl.id}") libActiveCardKey = null
                    renderLibraryContent()
                    Toast.makeText(activity, "Deleted \"${pl.name}\"", Toast.LENGTH_SHORT).show()
                }
                .setNegativeButton("Cancel", null)
                .show()
        }

        val loc = IntArray(2)
        anchor.getLocationInWindow(loc)
        val dm = activity.resources.displayMetrics
        val cardW = dp(236)
        popupCard.measure(
            View.MeasureSpec.makeMeasureSpec(cardW, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(dm.heightPixels, View.MeasureSpec.AT_MOST)
        )
        val cardH = popupCard.measuredHeight.coerceAtLeast(dp(200))
        val leftX = (loc[0] - cardW + anchor.width - dp(6)).coerceIn(dp(12), dm.widthPixels - cardW - dp(12))
        val topY = (loc[1] - dp(6)).coerceIn(resolveTopInsetPx() + dp(10), dm.heightPixels - cardH - dp(24))

        popupCard.layoutParams = FrameLayout.LayoutParams(cardW, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
            marginStart = leftX; topMargin = topY
        }
        popupBackdrop.bringToFront()
        popupBackdrop.visibility = View.VISIBLE
        popupBackdrop.alpha = 0f
        popupBackdrop.animate().alpha(1f).setDuration(140L).start()
        popupCard.pivotX = cardW.toFloat()
        popupCard.pivotY = if (loc[1] > dm.heightPixels / 2) cardH.toFloat() else 0f
        popupCard.scaleX = 0.78f; popupCard.scaleY = 0.78f; popupCard.alpha = 0f
        popupCard.animate().scaleX(1f).scaleY(1f).alpha(1f).setDuration(180L).setInterpolator(OvershootInterpolator(1.12f)).start()
    }

    private fun renderLibraryInsideCollection(key: String) {
        val isCustom = key.startsWith("UPL:")
        val customPl = if (isCustom) NovaSpotifyTasteEngine.getUserPlaylists(activity).firstOrNull { it.id == key.removePrefix("UPL:") } else null
        if (isCustom && customPl == null) {
            libActiveCardKey = null
            renderLibraryCardsHub()
            return
        }

        // FLAGSHIP SPOTIFY/APPLE-MUSIC INSIDE PLAYLIST VIEW!
        if (customPl != null) {
            libHeaderCapsule.removeAllViews()
            val btnBackCard = FrameLayout(activity).apply {
                layoutParams = LinearLayout.LayoutParams(dp(36), dp(36))
                background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(Color.parseColor("#22FFFFFF")); setStroke(dp(1), Color.parseColor("#2AFFFFFF")) }
                addView(ImageView(activity).apply {
                    layoutParams = FrameLayout.LayoutParams(dp(17), dp(17), Gravity.CENTER)
                    setImageDrawable(glyph("back", Color.WHITE))
                })
                setOnClickListener { libActiveCardKey = null; renderLibraryContent() }
            }
            applySmoothSpring(btnBackCard, 0.88f)
            libHeaderCapsule.addView(btnBackCard)
            libHeaderCapsule.addView(TextView(activity).apply {
                text = customPl.name; setTextColor(Color.WHITE); textSize = 17.5f; setTypeface(null, Typeface.BOLD); gravity = Gravity.CENTER
                maxLines = 1; ellipsize = TextUtils.TruncateAt.END
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginStart = dp(8); marginEnd = dp(8) }
            })
            val btnPlDots = FrameLayout(activity).apply {
                layoutParams = LinearLayout.LayoutParams(dp(36), dp(36))
                background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(Color.parseColor("#22FFFFFF")); setStroke(dp(1), Color.parseColor("#2AFFFFFF")) }
                addView(ImageView(activity).apply {
                    layoutParams = FrameLayout.LayoutParams(dp(17), dp(17), Gravity.CENTER)
                    setImageDrawable(glyph("more", Color.WHITE))
                })
                setOnClickListener { anchor -> showPlaylistAnchoredMenu(anchor, customPl) }
            }
            applySmoothSpring(btnPlDots, 0.88f)
            libHeaderCapsule.addView(btnPlDots)

            val heroCard = LinearLayout(activity).apply {
                orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_HORIZONTAL
                background = GradientDrawable(
                    GradientDrawable.Orientation.TOP_BOTTOM,
                    intArrayOf(Color.parseColor("#FF1D2C26"), Color.parseColor("#FF12151D"))
                ).apply {
                    cornerRadius = dp(24).toFloat()
                    setStroke(dp(1), Color.parseColor("#2AFFFFFF"))
                }
                setPadding(dp(18), dp(20), dp(18), dp(18))
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(16) }
            }

            val uniqueCovers = customPl.tracks.mapNotNull { it.artworkUrl?.takeIf { u -> u.isNotBlank() } }.distinct()
            val artSize = dp(152)
            val coverHolder = FrameLayout(activity).apply {
                layoutParams = LinearLayout.LayoutParams(artSize, artSize).apply { bottomMargin = dp(14) }
                elevation = 0f
            }
            clipRounded(coverHolder, 18)
            if (uniqueCovers.size >= 4) {
                val half = artSize / 2
                val gridCol = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL; layoutParams = FrameLayout.LayoutParams(artSize, artSize) }
                for (r in 0..1) {
                    val rowL = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL; layoutParams = LinearLayout.LayoutParams(artSize, half) }
                    for (c in 0..1) {
                        val cell = ImageView(activity).apply { layoutParams = LinearLayout.LayoutParams(half, half); scaleType = ImageView.ScaleType.CENTER_CROP }
                        loadThumb(cell, uniqueCovers[r * 2 + c], 160)
                        rowL.addView(cell)
                    }
                    gridCol.addView(rowL)
                }
                coverHolder.addView(gridCol)
            } else {
                val singleArt = ImageView(activity).apply {
                    layoutParams = FrameLayout.LayoutParams(artSize, artSize)
                    scaleType = ImageView.ScaleType.CENTER_CROP
                }
                loadThumb(singleArt, uniqueCovers.firstOrNull(), 300)
                coverHolder.addView(singleArt)
            }
            heroCard.addView(coverHolder)

            heroCard.addView(TextView(activity).apply {
                text = customPl.name; setTextColor(Color.WHITE); textSize = 22f; setTypeface(null, Typeface.BOLD); gravity = Gravity.CENTER
                maxLines = 2; ellipsize = TextUtils.TruncateAt.END
            })
            val dtFmt = SimpleDateFormat("d MMM yyyy", Locale.ENGLISH)
            val createdTxt = if (customPl.createdAt > 0L) dtFmt.format(Date(customPl.createdAt)) else "Today"
            val durStr = formatPlaylistDuration(customPl.tracks)
            heroCard.addView(TextView(activity).apply {
                text = "${customPl.tracks.size} songs  •  $durStr  •  $createdTxt"
                setTextColor(SP_SUB); textSize = 11.8f; gravity = Gravity.CENTER; setPadding(0, dp(4), 0, dp(16))
            })

            val actRow = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER }
            val btnPlayHero = LinearLayout(activity).apply {
                orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER
                background = GradientDrawable().apply { cornerRadius = dp(24).toFloat(); setColor(SP_GREEN) }
                setPadding(dp(24), dp(11), dp(26), dp(11))
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(44)).apply { marginEnd = dp(10) }
                addView(ImageView(activity).apply {
                    layoutParams = LinearLayout.LayoutParams(dp(15), dp(15)).apply { marginEnd = dp(7) }
                    setImageResource(R.drawable.ic_play); setColorFilter(Color.BLACK)
                })
                addView(TextView(activity).apply { text = "Play"; setTextColor(Color.BLACK); textSize = 14f; setTypeface(null, Typeface.BOLD) })
                setOnClickListener {
                    if (customPl.tracks.isNotEmpty()) {
                        NovaMusicEngine.shuffleEnabled = false
                        NovaSpotifyTasteEngine.playTrackWithSmartQueue(activity, customPl.tracks.first(), customPl.tracks, contextType = "PLAYLIST")
                    } else {
                        Toast.makeText(activity, "Add songs from Home or Search first!", Toast.LENGTH_SHORT).show()
                    }
                }
            }
            applySmoothSpring(btnPlayHero, 0.93f)

            fun makeHeroCircle(iconKey: String, tint: Int, onClick: () -> Unit): FrameLayout {
                return FrameLayout(activity).apply {
                    layoutParams = LinearLayout.LayoutParams(dp(44), dp(44)).apply { marginEnd = dp(8) }
                    background = GradientDrawable().apply {
                        shape = GradientDrawable.OVAL; setColor(Color.parseColor("#22FFFFFF")); setStroke(dp(1), Color.parseColor("#33FFFFFF"))
                    }
                    addView(ImageView(activity).apply {
                        layoutParams = FrameLayout.LayoutParams(dp(19), dp(19), Gravity.CENTER)
                        setImageDrawable(glyph(iconKey, tint))
                    })
                    setOnClickListener { onClick() }
                    applySmoothSpring(this, 0.88f)
                }
            }

            val btnShufHero = makeHeroCircle("shuffle", Color.WHITE) {
                if (customPl.tracks.isNotEmpty()) {
                    NovaMusicEngine.shuffleEnabled = true
                    NovaSpotifyTasteEngine.playTrackWithSmartQueue(activity, customPl.tracks.random(), customPl.tracks.shuffled(), contextType = "PLAYLIST")
                }
            }
            val btnShareHero = makeHeroCircle("share", SP_GREEN) {
                triggerSharePlaylist(customPl.name, customPl.tracks, customPl.shareCode)
            }
            val btnDetailsHero = makeHeroCircle("clock", Color.parseColor("#C4B5FD")) {
                openPlaylistDetailsSheet(customPl)
            }.apply { (layoutParams as LinearLayout.LayoutParams).marginEnd = 0 }

            actRow.addView(btnPlayHero); actRow.addView(btnShufHero); actRow.addView(btnShareHero); actRow.addView(btnDetailsHero)
            heroCard.addView(actRow)
            libListContainer.addView(heroCard)

            if (customPl.tracks.isEmpty()) {
                addEmptyNote(libListContainer, "Playlist is empty. Tap the 3-dots menu on any song -> Add to Playlist!")
            } else {
                libListContainer.addView(TextView(activity).apply {
                    text = "TRACKS (${customPl.tracks.size})"
                    setTextColor(SP_SUB); textSize = 10.5f; setTypeface(null, Typeface.BOLD); letterSpacing = 0.12f
                    setPadding(dp(4), 0, 0, dp(8))
                })
                appendSpotifyRows(libListContainer, customPl.tracks, libRowHolders, customPl.tracks, fromSearch = false, insidePlaylistId = customPl.id, contextType = "PLAYLIST")
            }
            return
        }

        val title = when (key) {
            "OWNER" -> "Owner Playlist"
            "LIKED" -> "Liked Songs"
            "REPLAY" -> "Your Replay Mix"
            "QUEUE" -> "Up Next Queue"
            "OFFLINE" -> "Offline Ready"
            "BLOCKED" -> "Blocked Songs & Singers"
            else -> "Phone Music"
        }

        libHeaderCapsule.removeAllViews()
        val btnBackCard = FrameLayout(activity).apply {
            layoutParams = LinearLayout.LayoutParams(dp(36), dp(36)).apply { marginEnd = dp(10) }
            background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(Color.parseColor("#22FFFFFF")); setStroke(dp(1), Color.parseColor("#2AFFFFFF")) }
            addView(ImageView(activity).apply {
                layoutParams = FrameLayout.LayoutParams(dp(17), dp(17), Gravity.CENTER)
                setImageDrawable(glyph("back", Color.WHITE))
            })
            setOnClickListener {
                libActiveCardKey = null
                renderLibraryContent()
            }
        }
        applySmoothSpring(btnBackCard, 0.88f)
        libHeaderCapsule.addView(btnBackCard)
        libHeaderCapsule.addView(TextView(activity).apply {
            text = title; setTextColor(Color.WHITE); textSize = 18.5f; setTypeface(null, Typeface.BOLD)
            maxLines = 1; ellipsize = TextUtils.TruncateAt.END
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp(8) }
        })

        if (key == "LIKED" || key == "OWNER") {
            val btnSharePl = LinearLayout(activity).apply {
                orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER
                background = GradientDrawable().apply { cornerRadius = dp(16).toFloat(); setColor(Color.parseColor("#241ED760")); setStroke(dp(1), Color.parseColor("#551ED760")) }
                setPadding(dp(11), dp(6), dp(11), dp(6))
                addView(ImageView(activity).apply {
                    layoutParams = LinearLayout.LayoutParams(dp(13), dp(13)).apply { marginEnd = dp(5) }
                    setImageDrawable(glyph("share", SP_GREEN))
                })
                addView(TextView(activity).apply { text = "Share"; setTextColor(SP_GREEN); textSize = 11.5f; setTypeface(null, Typeface.BOLD) })
                setOnClickListener {
                    when (key) {
                        "LIKED" -> triggerSharePlaylist("My Liked Songs", prefs.getLikedTracks())
                        "OWNER" -> {
                            val ownerTracks = NovaSpotifyTasteEngine.getOwnerPlaylist().map { e ->
                                NovaTrack(e.id, e.title, e.artist, "", e.artworkUrl.ifBlank { null }, isLocal = false)
                            }
                            triggerSharePlaylist("Owner Playlist", ownerTracks)
                        }
                    }
                }
            }
            applySmoothSpring(btnSharePl, 0.92f)
            libHeaderCapsule.addView(btnSharePl)
        }

        when {
            false -> {}
            key == "OWNER" -> renderOwnerEntriesInto(libListContainer, NovaSpotifyTasteEngine.getOwnerPlaylist())
            key == "LIKED" -> {
                val liked = prefs.getLikedTracks()
                if (liked.isEmpty()) addEmptyNote(libListContainer, "No Liked Songs yet. Tap heart on any song!")
                else appendSpotifyRows(libListContainer, liked, libRowHolders, liked, fromSearch = false)
            }
            key == "OFFLINE" -> {
                val off = LinkedHashMap<String, NovaTrack>()
                prefs.getRecentTracks().filter { NovaMusicEngine.isTrackCachedOffline(activity, it) }.forEach { off[it.id] = it }
                getLocalSongs().forEach { off[it.id] = it }
                val list = off.values.toList()
                if (list.isEmpty()) addEmptyNote(libListContainer, "No Offline / Local songs ready yet.")
                else appendSpotifyRows(libListContainer, list, libRowHolders, list, fromSearch = false)
            }
            key == "LOCAL" -> {
                val loc = getLocalSongs()
                if (loc.isEmpty()) addEmptyNote(libListContainer, "No local MP3 files found on device.")
                else appendSpotifyRows(libListContainer, loc, libRowHolders, loc, fromSearch = false)
            }
            key == "QUEUE" -> renderEditableQueueInto(libListContainer)
            key == "REPLAY" -> renderReplayCollectionInto(libListContainer)
            key == "BLOCKED" -> renderBlockedCollectionInto(libListContainer)
        }
    }

    private fun renderReplayCollectionInto(container: LinearLayout) {
        val entries = NovaSpotifyTasteEngine.getReplayMixEntries(activity, 25)
        if (entries.isEmpty()) {
            addEmptyNote(container, "Listen to songs you love and Your Replay Mix will auto-sync to Cache + Cloud!")
            return
        }
        val playAllBtn = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            background = GradientDrawable().apply { cornerRadius = dp(18).toFloat(); setColor(SP_GREEN) }
            setPadding(dp(16), dp(11), dp(16), dp(11))
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = dp(12)
            }
            addView(ImageView(activity).apply {
                layoutParams = LinearLayout.LayoutParams(dp(15), dp(15)).apply { marginEnd = dp(8) }
                setImageResource(R.drawable.ic_play)
                setColorFilter(Color.BLACK)
            })
            addView(TextView(activity).apply {
                text = "Play Smart Mix (Max 2 Plays/Day)"
                setTextColor(Color.BLACK)
                textSize = 13f
                setTypeface(null, Typeface.BOLD)
            })
            setOnClickListener { NovaSpotifyTasteEngine.playReplayMix(activity) }
        }
        applySmoothSpring(playAllBtn, 0.95f)
        container.addView(playAllBtn)

        for (e in entries) {
            val row = LinearLayout(activity).apply {
                tag = NOVA_WAVE_ROW_TAG
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                background = GradientDrawable().apply {
                    cornerRadius = dp(14).toFloat()
                    setColor(Color.parseColor("#12141B"))
                    setStroke(dp(1), Color.parseColor("#1838BDF8"))
                }
                setPadding(dp(8), dp(7), dp(10), dp(7))
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                    bottomMargin = dp(7)
                }
                setOnClickListener { NovaSpotifyTasteEngine.playReplayMix(activity, e) }
            }
            val iv = ImageView(activity).apply {
                layoutParams = LinearLayout.LayoutParams(dp(48), dp(48)).apply { marginEnd = dp(11) }
                scaleType = ImageView.ScaleType.CENTER_CROP
            }
            loadThumb(iv, e.artworkUrl.ifBlank { null }, 108, cornerDp = 9)
            val tCol = LinearLayout(activity).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp(8) }
            }
            tCol.addView(TextView(activity).apply {
                text = e.title
                setTextColor(if (NovaMusicEngine.currentTrack?.id == e.id) SP_GREEN else Color.WHITE)
                textSize = 13.8f; setTypeface(null, Typeface.BOLD)
                maxLines = 1; ellipsize = TextUtils.TruncateAt.END
            })
            tCol.addView(TextView(activity).apply {
                text = "${e.artist} • ${e.language}"
                setTextColor(SP_SUB); textSize = 11.2f
                maxLines = 1; ellipsize = TextUtils.TruncateAt.END
            })
            val countPill = TextView(activity).apply {
                text = "${e.playCount}x"
                setTextColor(Color.parseColor("#7DD3FC"))
                textSize = 10.5f; setTypeface(null, Typeface.BOLD)
                background = GradientDrawable().apply {
                    cornerRadius = dp(10).toFloat()
                    setColor(Color.parseColor("#2038BDF8"))
                    setStroke(dp(1), Color.parseColor("#4438BDF8"))
                }
                setPadding(dp(9), dp(4), dp(9), dp(4))
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                    marginEnd = dp(8)
                }
            }
            val btnDelReplay = FrameLayout(activity).apply {
                layoutParams = LinearLayout.LayoutParams(dp(30), dp(30))
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(Color.parseColor("#22EF4444"))
                    setStroke(dp(1), Color.parseColor("#44F87171"))
                }
                addView(ImageView(activity).apply {
                    layoutParams = FrameLayout.LayoutParams(dp(13), dp(13), Gravity.CENTER)
                    setImageDrawable(glyph("close", Color.parseColor("#FCA5A5")))
                })
                setOnClickListener {
                    NovaSpotifyTasteEngine.removeTrackFromReplayMix(activity, e.id)
                    Toast.makeText(activity, "Removed \"${e.title}\" from Replay Mix", Toast.LENGTH_SHORT).show()
                    refreshHomeShelvesIfNeeded(force = true)
                    container.removeAllViews()
                    renderReplayCollectionInto(container)
                }
            }
            applySmoothSpring(btnDelReplay, 0.86f)
            row.addView(iv); row.addView(tCol); row.addView(countPill); row.addView(btnDelReplay)
            attachResolvedSwipeToQueue(
                row = row,
                trackId = e.id,
                title = e.title,
                artist = e.artist,
                artworkUrl = e.artworkUrl,
                streamUrl = e.streamUrl
            )
            container.addView(row)
        }
    }

    private fun renderBlockedCollectionInto(container: LinearLayout) {
        val blockedSongs = NovaSpotifyTasteEngine.getBlockedSongs()
        val blockedArtists = NovaSpotifyTasteEngine.getBlockedArtists()
        val total = blockedSongs.size + blockedArtists.size

        // Filter Chips: All | Songs | Singers + Unblock All button
        val topCtrl = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = dp(12)
            }
        }
        val chips = listOf(
            "ALL" to "All ($total)",
            "SONGS" to "Songs (${blockedSongs.size})",
            "ARTISTS" to "Singers (${blockedArtists.size})"
        )
        for ((code, lbl) in chips) {
            val active = blockedSubFilter == code
            val chip = TextView(activity).apply {
                text = lbl
                textSize = 11.5f
                setTypeface(null, Typeface.BOLD)
                setTextColor(if (active) Color.BLACK else Color.WHITE)
                background = GradientDrawable().apply {
                    cornerRadius = dp(16).toFloat()
                    setColor(if (active) Color.parseColor("#F87171") else SP_CARD_2)
                }
                setPadding(dp(12), dp(7), dp(12), dp(7))
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                    marginEnd = dp(7)
                }
                setOnClickListener {
                    blockedSubFilter = code
                    renderLibraryContent(force = true)
                }
            }
            applySmoothSpring(chip, 0.92f)
            topCtrl.addView(chip)
        }
        topCtrl.addView(View(activity).apply { layoutParams = LinearLayout.LayoutParams(0, 1, 1f) })
        if (total > 0) {
            val btnClearAll = TextView(activity).apply {
                text = "Unblock All"
                setTextColor(SP_GREEN)
                textSize = 11.2f
                setTypeface(null, Typeface.BOLD)
                background = GradientDrawable().apply {
                    cornerRadius = dp(14).toFloat()
                    setColor(Color.parseColor("#201ED760"))
                    setStroke(dp(1), Color.parseColor("#551ED760"))
                }
                setPadding(dp(10), dp(6), dp(10), dp(6))
                setOnClickListener {
                    AlertDialog.Builder(activity)
                        .setTitle("Unblock Everything?")
                        .setMessage("All ${blockedSongs.size} songs and ${blockedArtists.size} singers will be unblocked.")
                        .setPositiveButton("Unblock All") { _, _ ->
                            NovaSpotifyTasteEngine.clearAllBlocked(activity)
                            renderLibraryContent(force = true)
                            loadFreshHomeFeed(reset = true, bypassCache = true)
                            NovaMotionEngine.showGlassToast(activity, "All blocked items removed", SP_GREEN, bottomClearanceDp = 120)
                        }
                        .setNegativeButton("Cancel", null)
                        .show()
                }
            }
            applySmoothSpring(btnClearAll, 0.92f)
            topCtrl.addView(btnClearAll)
        }
        container.addView(topCtrl)

        if (total == 0) {
            val emptyCard = LinearLayout(activity).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                background = GradientDrawable().apply {
                    cornerRadius = dp(18).toFloat()
                    setColor(SP_CARD)
                    setStroke(dp(1), Color.parseColor("#18FFFFFF"))
                }
                setPadding(dp(18), dp(26), dp(18), dp(26))
            }
            emptyCard.addView(ImageView(activity).apply {
                layoutParams = LinearLayout.LayoutParams(dp(34), dp(34)).apply { bottomMargin = dp(10) }
                setImageDrawable(glyph("ban", SP_SUB))
            })
            emptyCard.addView(TextView(activity).apply {
                text = "Nothing Blocked Yet"
                setTextColor(Color.WHITE); textSize = 15.5f; setTypeface(null, Typeface.BOLD)
            })
            emptyCard.addView(TextView(activity).apply {
                text = "Tap the 3-dots menu on any song to Block a Song or Block a Singer. Blocked items sync to Cloud and can be unblocked here anytime."
                setTextColor(SP_SUB); textSize = 12f; gravity = Gravity.CENTER; setPadding(0, dp(6), 0, 0)
            })
            container.addView(emptyCard)
            return
        }

        // 1. Blocked Singers Section
        if ((blockedSubFilter == "ALL" || blockedSubFilter == "ARTISTS") && blockedArtists.isNotEmpty()) {
            container.addView(TextView(activity).apply {
                text = "BLOCKED SINGERS (${blockedArtists.size})"
                setTextColor(Color.parseColor("#FCA5A5"))
                textSize = 10.5f; setTypeface(null, Typeface.BOLD); letterSpacing = 0.12f
                setPadding(dp(4), dp(4), 0, dp(8))
            })
            for (art in blockedArtists) {
                val row = LinearLayout(activity).apply {
                    tag = NOVA_WAVE_ROW_TAG
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    background = GradientDrawable().apply {
                        cornerRadius = dp(14).toFloat()
                        setColor(Color.parseColor("#181318"))
                        setStroke(dp(1), Color.parseColor("#33EF4444"))
                    }
                    setPadding(dp(10), dp(9), dp(10), dp(9))
                    layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                        bottomMargin = dp(8)
                    }
                }
                val ivArt = ImageView(activity).apply {
                    layoutParams = LinearLayout.LayoutParams(dp(44), dp(44)).apply { marginEnd = dp(11) }
                    scaleType = ImageView.ScaleType.CENTER_CROP
                    background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(SP_CARD_2) }
                    setImageDrawable(glyph("artist", Color.parseColor("#FCA5A5")))
                }
                clipCircle(ivArt)
                if (art.artworkUrl.isNotBlank()) {
                    loadThumb(ivArt, art.artworkUrl, 100)
                } else {
                    NovaMusicEngine.fetchArtistPhotoUrl(activity, art.displayName) { url ->
                        if (!url.isNullOrBlank() && !activity.isFinishing && !activity.isDestroyed) {
                            loadThumb(ivArt, url, 100)
                        }
                    }
                }
                val col = LinearLayout(activity).apply {
                    orientation = LinearLayout.VERTICAL
                    layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp(8) }
                }
                col.addView(TextView(activity).apply {
                    text = art.displayName
                    setTextColor(Color.WHITE); textSize = 14f; setTypeface(null, Typeface.BOLD)
                    maxLines = 1; ellipsize = TextUtils.TruncateAt.END
                })
                col.addView(TextView(activity).apply {
                    text = "Blocked Singer • Hidden from feed & radio"
                    setTextColor(SP_SUB); textSize = 10.8f; maxLines = 1
                })
                val btnUnblk = TextView(activity).apply {
                    text = "Unblock"
                    setTextColor(Color.BLACK); textSize = 11.5f; setTypeface(null, Typeface.BOLD)
                    background = GradientDrawable().apply { cornerRadius = dp(14).toFloat(); setColor(SP_GREEN) }
                    setPadding(dp(12), dp(7), dp(12), dp(7))
                    setOnClickListener {
                        NovaMotionEngine.snapDelete(activity, row, SP_GREEN) {
                            NovaSpotifyTasteEngine.unblockArtist(activity, art.key)
                            renderLibraryContent(force = true)
                            NovaMotionEngine.showGlassToast(activity, "Unblocked ${art.displayName}", SP_GREEN, bottomClearanceDp = 120)
                        }
                    }
                }
                applySmoothSpring(btnUnblk, 0.90f)
                row.addView(ivArt); row.addView(col); row.addView(btnUnblk)
                container.addView(row)
            }
        }

        // 2. Blocked Songs Section
        if ((blockedSubFilter == "ALL" || blockedSubFilter == "SONGS") && blockedSongs.isNotEmpty()) {
            container.addView(TextView(activity).apply {
                text = "BLOCKED SONGS (${blockedSongs.size})"
                setTextColor(Color.parseColor("#FCA5A5"))
                textSize = 10.5f; setTypeface(null, Typeface.BOLD); letterSpacing = 0.12f
                setPadding(dp(4), dp(8), 0, dp(8))
            })
            for (song in blockedSongs) {
                val row = LinearLayout(activity).apply {
                    tag = NOVA_WAVE_ROW_TAG
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    background = GradientDrawable().apply {
                        cornerRadius = dp(14).toFloat()
                        setColor(Color.parseColor("#14151D"))
                        setStroke(dp(1), Color.parseColor("#2AFFFFFF"))
                    }
                    setPadding(dp(9), dp(8), dp(10), dp(8))
                    layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                        bottomMargin = dp(7)
                    }
                }
                val iv = ImageView(activity).apply {
                    layoutParams = LinearLayout.LayoutParams(dp(46), dp(46)).apply { marginEnd = dp(11) }
                    scaleType = ImageView.ScaleType.CENTER_CROP
                }
                loadThumb(iv, song.artworkUrl.ifBlank { null }, 100, cornerDp = 8)
                val col = LinearLayout(activity).apply {
                    orientation = LinearLayout.VERTICAL
                    layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp(8) }
                }
                col.addView(TextView(activity).apply {
                    text = song.title
                    setTextColor(Color.WHITE); textSize = 13.8f; setTypeface(null, Typeface.BOLD)
                    maxLines = 1; ellipsize = TextUtils.TruncateAt.END
                })
                col.addView(TextView(activity).apply {
                    text = song.artist
                    setTextColor(SP_SUB); textSize = 11.2f
                    maxLines = 1; ellipsize = TextUtils.TruncateAt.END
                })
                val btnUnblk = TextView(activity).apply {
                    text = "Unblock"
                    setTextColor(Color.BLACK); textSize = 11.5f; setTypeface(null, Typeface.BOLD)
                    background = GradientDrawable().apply { cornerRadius = dp(14).toFloat(); setColor(SP_GREEN) }
                    setPadding(dp(12), dp(7), dp(12), dp(7))
                    setOnClickListener {
                        NovaMotionEngine.snapDelete(activity, row, SP_GREEN) {
                            NovaSpotifyTasteEngine.unblockSong(activity, song.id)
                            renderLibraryContent(force = true)
                            NovaMotionEngine.showGlassToast(activity, "Unblocked ${song.title}", SP_GREEN, bottomClearanceDp = 120)
                        }
                    }
                }
                applySmoothSpring(btnUnblk, 0.90f)
                row.addView(iv); row.addView(col); row.addView(btnUnblk)
                container.addView(row)
            }
        }
    }

    // ================= SUB-PAGE 3: FULL OWNER PLAYLIST PAGE =================

    private fun buildOwnerDetailPage(topSafe: Int): ScrollView {
        val sv = TactileWaveScrollView(activity).apply {
            layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
            visibility = View.GONE
            isVerticalScrollBarEnabled = false
            overScrollMode = View.OVER_SCROLL_NEVER
            background = GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                intArrayOf(Color.parseColor("#FF1A4B2E"), SP_BG, SP_BG)
            )
        }
        ownerDetailContent = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(14), topSafe + dp(2), dp(14), dp(24))
        }
        val col = ownerDetailContent
        val backBtn = FrameLayout(activity).apply {
            layoutParams = LinearLayout.LayoutParams(dp(36), dp(36))
            background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(Color.parseColor("#44000000")) }
            addView(ImageView(activity).apply {
                layoutParams = FrameLayout.LayoutParams(dp(19), dp(19), Gravity.CENTER)
                setImageDrawable(glyph("back", Color.WHITE))
            })
            setOnClickListener { switchSubPage(0) }
        }
        col.addView(backBtn)

        val ownerTitleHeaderRow = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(14), 0, dp(4))
        }
        ownerTitleHeaderRow.addView(TextView(activity).apply {
            text = "Owner Playlist"
            setTextColor(Color.WHITE)
            textSize = 25f
            setTypeface(null, Typeface.BOLD)
        })
        if (!NovaCloudHub.isCurrentUserAdmin()) {
            ownerTitleHeaderRow.addView(TextView(activity).apply {
                text = "NON-EDITABLE"
                setTextColor(Color.parseColor("#FEF08A"))
                textSize = 9.2f
                setTypeface(null, Typeface.BOLD)
                letterSpacing = 0.08f
                background = GradientDrawable().apply {
                    cornerRadius = dp(8).toFloat()
                    setColor(Color.parseColor("#29FACC15"))
                    setStroke(dp(1), Color.parseColor("#66FACC15"))
                }
                setPadding(dp(8), dp(3), dp(8), dp(3))
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                    marginStart = dp(10)
                }
            })
        }
        col.addView(ownerTitleHeaderRow)
        tvOwnerDetailSub = TextView(activity).apply {
            text = if (NovaCloudHub.isCurrentUserAdmin()) {
                "Auto-synced from Owner's 80%+ listens • Public to all NovaPulse users"
            } else {
                "Curated by Owner • Non-Editable (Read-Only Playlist)"
            }
            setTextColor(SP_SUB)
            textSize = 12f
        }
        col.addView(tvOwnerDetailSub)

        ownerDetailList = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                topMargin = dp(14)
            }
        }
        col.addView(ownerDetailList)
        sv.addView(col)
        return sv
    }

    private fun renderOwnerPlaylistDetail(force: Boolean = false) {
        val entries = NovaSpotifyTasteEngine.getOwnerPlaylist()
        val sig = entries.joinToString(",") { it.id } + "|${NovaMusicEngine.currentTrack?.id}"
        if (!force && sig == lastOwnerDetailSig && ownerDetailList.childCount > 0) return
        lastOwnerDetailSig = sig
        ownerDetailList.removeAllViews()
        tvOwnerDetailSub.text = if (NovaCloudHub.isCurrentUserAdmin()) {
            "${entries.size} songs • Auto-synced when Owner listens 80%+"
        } else {
            "${entries.size} songs • Curated by Owner • Non-Editable (Read-Only)"
        }
        renderOwnerEntriesInto(ownerDetailList, entries)
    }

    private fun renderOwnerEntriesInto(container: LinearLayout, entries: List<NovaSpotifyTasteEngine.OwnerSongEntry>) {
        if (entries.isEmpty()) {
            addEmptyNote(container, "Owner Playlist is empty right now. Play any online song to 80%+ (as Owner) and it will sync here for all users!")
            return
        }
        val isAdmin = NovaCloudHub.isCurrentUserAdmin()
        if (!isAdmin) {
            container.addView(TextView(activity).apply {
                text = "Owner's Curated Playlist  •  Non-Editable (Read-Only)"
                setTextColor(Color.parseColor("#FEF08A"))
                textSize = 11.2f
                setTypeface(null, Typeface.BOLD)
                background = GradientDrawable().apply {
                    cornerRadius = dp(12).toFloat()
                    setColor(Color.parseColor("#1EFACC15"))
                    setStroke(dp(1), Color.parseColor("#44FACC15"))
                }
                setPadding(dp(12), dp(8), dp(12), dp(8))
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                    bottomMargin = dp(10)
                }
            })
        }
        for (e in entries) {
            val row = LinearLayout(activity).apply {
                tag = NOVA_WAVE_ROW_TAG
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                background = GradientDrawable().apply {
                    cornerRadius = dp(14).toFloat()
                    setColor(Color.parseColor("#12141B"))
                    setStroke(dp(1), Color.parseColor("#12FFFFFF"))
                }
                setPadding(dp(8), dp(7), dp(6), dp(7))
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                    bottomMargin = dp(6)
                }
                setOnClickListener {
                    NovaSpotifyTasteEngine.playOwnerPlaylistEntry(activity, e) { msg ->
                        if (!msg.startsWith("Loading", true) && !msg.startsWith("Playing", true)) {
                            Toast.makeText(activity, msg, Toast.LENGTH_SHORT).show()
                        }
                    }
                }
            }
            val iv = ImageView(activity).apply {
                layoutParams = LinearLayout.LayoutParams(dp(48), dp(48)).apply { marginEnd = dp(11) }
                scaleType = ImageView.ScaleType.CENTER_CROP
            }
            clipRounded(iv, 6)
            loadThumb(iv, e.artworkUrl.ifBlank { null }, 120)

            val tCol = LinearLayout(activity).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            }
            tCol.addView(TextView(activity).apply {
                text = e.title
                setTextColor(if (NovaMusicEngine.currentTrack?.id == e.id) SP_GREEN else Color.WHITE)
                textSize = 14f
                setTypeface(null, Typeface.BOLD)
                maxLines = 1
                ellipsize = TextUtils.TruncateAt.END
            })
            tCol.addView(TextView(activity).apply {
                text = "${e.artist}  •  ${e.language}"
                setTextColor(SP_SUB)
                textSize = 11.5f
                maxLines = 1
                ellipsize = TextUtils.TruncateAt.END
            })
            row.addView(iv)
            row.addView(tCol)

            if (isAdmin) {
                row.addView(TextView(activity).apply {
                    text = "✕"
                    setTextColor(SP_SUB)
                    textSize = 14f
                    setPadding(dp(12), dp(8), dp(6), dp(8))
                    setOnClickListener {
                        NovaMotionEngine.snapDelete(activity, row, Color.parseColor("#F87171")) {
                            NovaSpotifyTasteEngine.removeTrackFromOwnerPlaylist(activity, e.id)
                            NovaMotionEngine.showGlassToast(
                                activity = activity,
                                message = "Removed from Owner Playlist",
                                accentColor = SP_GREEN,
                                bottomClearanceDp = if (::miniBar.isInitialized && miniBar.visibility == View.VISIBLE) 176 else 112
                            )
                        }
                    }
                })
            }
            attachResolvedSwipeToQueue(
                row = row,
                trackId = e.id,
                title = e.title,
                artist = e.artist,
                artworkUrl = e.artworkUrl
            )
            container.addView(row)
        }
    }

    // ================= SUB-PAGE 4: EDITABLE MUSIC PROFILE & TASTE ENGINE STUDIO =================

    private fun buildProfileTastePage(topSafe: Int): ScrollView {
        val sv = TactileWaveScrollView(activity).apply {
            layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
            visibility = View.GONE
            isVerticalScrollBarEnabled = false
            overScrollMode = View.OVER_SCROLL_NEVER
            background = GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                intArrayOf(Color.parseColor("#FF193524"), SP_BG, SP_BG)
            )
        }
        profileTasteContent = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(14), topSafe + dp(10), dp(14), dp(26))
        }
        sv.addView(profileTasteContent)
        return sv
    }

    private fun buildSmokedSelectorSheet() {
        selectorBackdrop = FrameLayout(activity).apply {
            layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
            setBackgroundColor(Color.parseColor("#99000000"))
            visibility = View.GONE
            isClickable = true
            isFocusable = true
            setOnClickListener { closeSmokedSelectorSheet() }
        }
        selectorSheetCard = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            background = GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                intArrayOf(Color.parseColor("#F5191D28"), Color.parseColor("#F810121A"))
            ).apply {
                val r = dp(26).toFloat()
                cornerRadii = floatArrayOf(r, r, r, r, 0f, 0f, 0f, 0f)
                setStroke(dp(1), Color.parseColor("#36FFFFFF"))
            }
            setPadding(dp(18), dp(12), dp(18), dp(22))
            isClickable = true
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.BOTTOM
            )
        }
        selectorSheetCard.addView(View(activity).apply {
            layoutParams = LinearLayout.LayoutParams(dp(40), dp(4)).apply { gravity = Gravity.CENTER_HORIZONTAL; bottomMargin = dp(12) }
            background = GradientDrawable().apply { cornerRadius = dp(2).toFloat(); setColor(Color.parseColor("#44FFFFFF")) }
        })
        val head = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        tvSelectorTitle = TextView(activity).apply {
            text = "Select"; setTextColor(Color.WHITE); textSize = 17.5f; setTypeface(null, Typeface.BOLD)
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        val btnCloseSel = FrameLayout(activity).apply {
            layoutParams = LinearLayout.LayoutParams(dp(30), dp(30))
            background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(SP_CARD_2) }
            addView(ImageView(activity).apply {
                layoutParams = FrameLayout.LayoutParams(dp(13), dp(13), Gravity.CENTER)
                setImageDrawable(glyph("close", Color.WHITE))
            })
            setOnClickListener { closeSmokedSelectorSheet() }
        }
        head.addView(tvSelectorTitle); head.addView(btnCloseSel)
        selectorSheetCard.addView(head)

        val sc = ScrollView(activity).apply {
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                topMargin = dp(12)
            }
            isVerticalScrollBarEnabled = false
            overScrollMode = View.OVER_SCROLL_NEVER
        }
        selectorListCol = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL }
        sc.addView(selectorListCol)
        selectorSheetCard.addView(sc)
        selectorBackdrop.addView(selectorSheetCard)
    }

    private fun openSmokedSelectorSheet(
        title: String,
        options: List<Pair<String, String>>,
        selectedValue: String,
        onPick: (String) -> Unit
    ) {
        tvSelectorTitle.text = title
        selectorListCol.removeAllViews()
        for ((value, label) in options) {
            val sel = value.equals(selectedValue, ignoreCase = true)
            val row = LinearLayout(activity).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                background = GradientDrawable().apply {
                    cornerRadius = dp(14).toFloat()
                    setColor(if (sel) Color.parseColor("#241ED760") else SP_CARD)
                    setStroke(dp(1), Color.parseColor(if (sel) "#661ED760" else "#14FFFFFF"))
                }
                setPadding(dp(14), dp(12), dp(14), dp(12))
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                    bottomMargin = dp(7)
                }
                setOnClickListener {
                    closeSmokedSelectorSheet()
                    onPick(value)
                }
            }
            applySmoothSpring(row, 0.96f)
            row.addView(TextView(activity).apply {
                text = label
                setTextColor(if (sel) SP_GREEN else Color.WHITE)
                textSize = 14f
                setTypeface(null, if (sel) Typeface.BOLD else Typeface.NORMAL)
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            })
            if (sel) {
                row.addView(ImageView(activity).apply {
                    layoutParams = LinearLayout.LayoutParams(dp(18), dp(18))
                    setImageDrawable(glyph("check", SP_GREEN))
                })
            }
            selectorListCol.addView(row)
        }

        selectorBackdrop.bringToFront()
        selectorBackdrop.visibility = View.VISIBLE
        selectorBackdrop.alpha = 0f
        selectorBackdrop.animate().alpha(1f).setDuration(150L).start()
        selectorSheetCard.translationY = dp(220).toFloat()
        selectorSheetCard.animate().translationY(0f).setDuration(210L).setInterpolator(DecelerateInterpolator()).start()
    }

    private fun closeSmokedSelectorSheet() {
        if (selectorBackdrop.visibility != View.VISIBLE) return
        selectorSheetCard.animate().translationY(dp(220).toFloat()).setDuration(150L).start()
        selectorBackdrop.animate().alpha(0f).setDuration(155L).withEndAction {
            selectorBackdrop.visibility = View.GONE
            selectorSheetCard.translationY = 0f
        }.start()
    }

    private fun openManageArtistsSheet() {
        tvSelectorTitle.text = "Favourite Artists"
        selectorListCol.removeAllViews()
        val artists = NovaSpotifyTasteEngine.getTopArtistScores(10)
        if (artists.isEmpty()) {
            selectorListCol.addView(TextView(activity).apply {
                text = "No favourite artists yet. Add your favourite artist below."
                setTextColor(SP_SUB); textSize = 12.5f; setPadding(dp(2), dp(6), dp(2), dp(12))
            })
        } else {
            for ((name, _) in artists) {
                val disp = name.split(" ").joinToString(" ") { w -> w.replaceFirstChar { it.uppercaseChar() } }
                val row = LinearLayout(activity).apply {
                    orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                    background = GradientDrawable().apply { cornerRadius = dp(14).toFloat(); setColor(SP_CARD); setStroke(dp(1), Color.parseColor("#14FFFFFF")) }
                    setPadding(dp(10), dp(8), dp(10), dp(8))
                    layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(7) }
                    setOnClickListener {
                        closeSmokedSelectorSheet()
                        openArtistInfoSheet(disp)
                    }
                }
                applySmoothSpring(row, 0.96f)
                val ivArt = ImageView(activity).apply {
                    layoutParams = LinearLayout.LayoutParams(dp(40), dp(40)).apply { marginEnd = dp(11) }
                    scaleType = ImageView.ScaleType.CENTER_CROP
                    setImageDrawable(glyph("artist", SP_SUB))
                    background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(SP_CARD_2) }
                }
                clipCircle(ivArt)
                NovaMusicEngine.fetchArtistPhotoUrl(activity, disp) { url ->
                    if (!url.isNullOrBlank() && !activity.isFinishing && !activity.isDestroyed) {
                        ivArt.background = null
                        loadThumb(ivArt, url, 100)
                    }
                }
                row.addView(ivArt)
                row.addView(TextView(activity).apply {
                    text = disp; setTextColor(Color.WHITE); textSize = 13.8f; setTypeface(null, Typeface.BOLD)
                    layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                })
                val btnDel = FrameLayout(activity).apply {
                    layoutParams = LinearLayout.LayoutParams(dp(30), dp(30))
                    background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(Color.parseColor("#24EF4444")) }
                    addView(ImageView(activity).apply {
                        layoutParams = FrameLayout.LayoutParams(dp(13), dp(13), Gravity.CENTER)
                        setImageDrawable(glyph("close", Color.parseColor("#F87171")))
                    })
                    setOnClickListener {
                        NovaSpotifyTasteEngine.removeArtistFromTaste(activity, name)
                        openManageArtistsSheet()
                        renderProfileTastePage()
                    }
                }
                row.addView(btnDel)
                selectorListCol.addView(row)
            }
        }
        val btnAdd = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER
            background = GradientDrawable().apply { cornerRadius = dp(16).toFloat(); setColor(SP_GREEN) }
            setPadding(dp(14), dp(11), dp(14), dp(11))
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(6) }
            addView(ImageView(activity).apply {
                layoutParams = LinearLayout.LayoutParams(dp(16), dp(16)).apply { marginEnd = dp(6) }
                setImageDrawable(glyph("plus", Color.BLACK))
            })
            addView(TextView(activity).apply { text = "Add Favourite Artist"; setTextColor(Color.BLACK); textSize = 13f; setTypeface(null, Typeface.BOLD) })
            setOnClickListener {
                val et = EditText(activity).apply { hint = "e.g. Arijit Singh, Anuv Jain, AP Dhillon" }
                AlertDialog.Builder(activity)
                    .setTitle("Add Favourite Artist")
                    .setView(et)
                    .setPositiveButton("Add") { _, _ ->
                        val v = et.text.toString().trim()
                        if (v.isNotBlank()) {
                            NovaSpotifyTasteEngine.boostCustomArtist(activity, v)
                            NovaFriendZone.schedulePresencePush()
                            loadFreshHomeFeed(reset = true, bypassCache = true)
                            openManageArtistsSheet()
                            renderProfileTastePage()
                            Toast.makeText(activity, "Added $v", Toast.LENGTH_SHORT).show()
                        }
                    }
                    .setNegativeButton("Cancel", null)
                    .show()
            }
        }
        applySmoothSpring(btnAdd, 0.95f)
        selectorListCol.addView(btnAdd)

        if (selectorBackdrop.visibility != View.VISIBLE) {
            selectorBackdrop.bringToFront()
            selectorBackdrop.visibility = View.VISIBLE
            selectorBackdrop.alpha = 0f
            selectorBackdrop.animate().alpha(1f).setDuration(150L).start()
            selectorSheetCard.translationY = dp(220).toFloat()
            selectorSheetCard.animate().translationY(0f).setDuration(210L).setInterpolator(DecelerateInterpolator()).start()
        }
    }

    private fun openEditProfileSheet() {
        tvSelectorTitle.text = "Edit Profile"
        selectorListCol.removeAllViews()

        val curName = WidgetRefreshHelper.resolveFullUserName(activity, prefs)
        val photoRow = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            background = GradientDrawable().apply { cornerRadius = dp(16).toFloat(); setColor(SP_CARD); setStroke(dp(1), Color.parseColor("#18FFFFFF")) }
            setPadding(dp(12), dp(10), dp(12), dp(10))
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(12) }
        }
        val ivPrev = ImageView(activity).apply {
            layoutParams = LinearLayout.LayoutParams(dp(50), dp(50)).apply { marginEnd = dp(12) }
            scaleType = ImageView.ScaleType.CENTER_CROP
        }
        clipCircle(ivPrev)
        loadThumb(ivPrev, prefs.devPhotoUri?.takeIf { it.isNotBlank() }, 120)
        val pInfo = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL; layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f) }
        pInfo.addView(TextView(activity).apply { text = "Profile Photo"; setTextColor(Color.WHITE); textSize = 13.8f; setTypeface(null, Typeface.BOLD) })
        pInfo.addView(TextView(activity).apply { text = "Pick from your gallery"; setTextColor(SP_SUB); textSize = 11f })
        val btnPick = makeSmallPillBtn("Change", SP_CARD_2, SP_GREEN) {
            closeSmokedSelectorSheet()
            onPickProfilePhoto()
        }
        photoRow.addView(ivPrev); photoRow.addView(pInfo); photoRow.addView(btnPick)
        selectorListCol.addView(photoRow)

        selectorListCol.addView(TextView(activity).apply {
            text = "DISPLAY NAME"
            setTextColor(SP_SUB); textSize = 10.5f; setTypeface(null, Typeface.BOLD); letterSpacing = 0.10f
            setPadding(dp(2), 0, 0, dp(6))
        })
        val etName = EditText(activity).apply {
            setText(curName)
            hint = "Enter your name"
            setHintTextColor(Color.parseColor("#6D7485"))
            setTextColor(Color.WHITE); textSize = 14.5f; setSingleLine(true)
            background = GradientDrawable().apply {
                cornerRadius = dp(14).toFloat(); setColor(SP_BG); setStroke(dp(1), Color.parseColor("#35FFFFFF"))
            }
            setPadding(dp(14), dp(12), dp(14), dp(12))
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(12) }
        }
        selectorListCol.addView(etName)

        selectorListCol.addView(TextView(activity).apply {
            text = "User ID • ${NovaFriendZone.getMyFriendCode(activity)} (Permanent — cannot be changed)"
            setTextColor(SP_SUB); textSize = 11f; setPadding(dp(2), 0, 0, dp(14))
        })

        val btnSave = TextView(activity).apply {
            text = "Save Changes"; setTextColor(Color.BLACK); textSize = 13.5f; setTypeface(null, Typeface.BOLD); gravity = Gravity.CENTER
            background = GradientDrawable().apply { cornerRadius = dp(16).toFloat(); setColor(SP_GREEN) }
            setPadding(dp(14), dp(12), dp(14), dp(12))
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            setOnClickListener {
                val nm = etName.text.toString().trim()
                if (nm.isNotBlank()) {
                    prefs.devName = nm
                    prefs.signatureName = nm
                    NovaFriendZone.schedulePresencePush()
                    closeSmokedSelectorSheet()
                    renderProfileTastePage()
                    Toast.makeText(activity, "Profile updated!", Toast.LENGTH_SHORT).show()
                }
            }
        }
        applySmoothSpring(btnSave, 0.95f)
        selectorListCol.addView(btnSave)

        selectorBackdrop.bringToFront()
        selectorBackdrop.visibility = View.VISIBLE
        selectorBackdrop.alpha = 0f
        selectorBackdrop.animate().alpha(1f).setDuration(150L).start()
        selectorSheetCard.translationY = dp(220).toFloat()
        selectorSheetCard.animate().translationY(0f).setDuration(210L).setInterpolator(DecelerateInterpolator()).start()
    }

    private fun renderProfileTastePage() {
        profileTasteContent.removeAllViews()
        val lp = NovaSpotifyTasteEngine.getLanguageProfile(activity)
        val userName = WidgetRefreshHelper.resolveFullUserName(activity, prefs)
        val isAdmin = NovaCloudHub.isCurrentUserAdmin()
        val myCode = NovaFriendZone.getMyFriendCode(activity)

        // 1. Clean Top Header
        val topRow = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        val btnBack = FrameLayout(activity).apply {
            layoutParams = LinearLayout.LayoutParams(dp(36), dp(36)).apply { marginEnd = dp(10) }
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL; setColor(SP_CARD_2); setStroke(dp(1), Color.parseColor("#1EFFFFFF"))
            }
            addView(ImageView(activity).apply {
                layoutParams = FrameLayout.LayoutParams(dp(18), dp(18), Gravity.CENTER)
                setImageDrawable(glyph("back", Color.WHITE))
            })
            setOnClickListener { switchSubPage(0) }
        }
        applySmoothSpring(btnBack, 0.88f)
        topRow.addView(btnBack)
        topRow.addView(TextView(activity).apply {
            text = "Music Settings"
            setTextColor(Color.WHITE)
            textSize = 21f
            setTypeface(null, Typeface.BOLD)
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        })
        profileTasteContent.addView(topRow)

        // 2. Flagship Structured Profile & User ID Card (Verified Badge + Top-Right Pencil + Zero-Stretch Copy Pill!)
        val curPlan = NovaPremiumSystem.getMusicPlan(activity)
        val curPlanCol = NovaPremiumSystem.getPlanAccentColor(curPlan)
        val mySpecialTag = NovaPremiumSystem.getUserSpecialTag(activity)
        val verifiedDrawable = NovaPremiumSystem.createVerifiedBadgeDrawable(curPlan, isOwner = isAdmin)
        val verifiedTint = NovaPremiumSystem.getVerifiedBadgeColor(curPlan, isOwner = isAdmin) ?: curPlanCol

        val hero = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            background = GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                intArrayOf(Color.parseColor("#1B1F2B"), Color.parseColor("#12141C"))
            ).apply {
                cornerRadius = dp(22).toFloat()
                setStroke(
                    dp(1),
                    if (verifiedDrawable != null) {
                        Color.argb(72, Color.red(verifiedTint), Color.green(verifiedTint), Color.blue(verifiedTint))
                    } else {
                        Color.parseColor("#24FFFFFF")
                    }
                )
            }
            setPadding(dp(16), dp(15), dp(15), dp(14))
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                topMargin = dp(14)
            }
        }

        // Top Row: [Avatar + Glowing Ring]  [Name + Verified Badge / Compact Meta]  [Top-Right Pencil]
        val heroTopRow = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.TOP
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        }

        val avRing = FrameLayout(activity).apply {
            layoutParams = LinearLayout.LayoutParams(dp(60), dp(60)).apply { marginEnd = dp(13) }
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(SP_CARD_2)
                setStroke(dp(2), verifiedTint)
            }
            setPadding(dp(3), dp(3), dp(3), dp(3))
        }
        val ivDp = ImageView(activity).apply {
            layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
            scaleType = ImageView.ScaleType.CENTER_CROP
        }
        clipCircle(ivDp)
        loadThumb(ivDp, prefs.devPhotoUri?.takeIf { it.isNotBlank() }, 150)
        avRing.addView(ivDp)

        val pCol = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                topMargin = dp(3)
                marginEnd = dp(8)
            }
        }

        // Line 1: Display Name + Verified Badge + Compact Pencil Edit Icon right beside name!
        val nameRow = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        nameRow.addView(TextView(activity).apply {
            text = userName
            setTextColor(Color.WHITE)
            textSize = 17.5f
            setTypeface(null, Typeface.BOLD)
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
            maxWidth = dp(136)
        })
        if (verifiedDrawable != null) {
            nameRow.addView(ImageView(activity).apply {
                layoutParams = LinearLayout.LayoutParams(dp(18), dp(18)).apply { marginStart = dp(5) }
                setImageDrawable(verifiedDrawable)
            })
        }
        val btnEditProfInline = FrameLayout(activity).apply {
            layoutParams = LinearLayout.LayoutParams(dp(24), dp(24)).apply { marginStart = dp(6) }
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.parseColor("#24FFFFFF"))
                setStroke(dp(1), Color.parseColor("#2EFFFFFF"))
            }
            addView(ImageView(activity).apply {
                layoutParams = FrameLayout.LayoutParams(dp(12), dp(12), Gravity.CENTER)
                setImageDrawable(glyph("pencil", Color.WHITE))
            })
            setOnClickListener {
                if (!NovaPremiumSystem.canEditProfile(activity)) {
                    NovaPremiumSystem.showUpgradePromptDialog(
                        activity = activity,
                        featureTitle = "Edit Profile",
                        reason = "Customize your Display Name and Profile Photo with Nova Plus, Nova Pro, or Nova Ultra (Lifetime)!",
                        recommendedTier = NovaPremiumSystem.TIER_PLUS
                    ) {
                        NovaPremiumSystem.openPremiumPlansDialog(
                            activity = activity,
                            onUpdated = { renderProfileTastePage() },
                            onOpenAdminGrant = if (NovaPremiumSystem.isAdminUser()) onOpenAdminGivePremium else null
                        )
                    }
                } else {
                    openEditProfileSheet()
                }
            }
        }
        applySmoothSpring(btnEditProfInline, 0.86f)
        nameRow.addView(btnEditProfInline)
        pCol.addView(nameRow)

        // Line 2: Clean Single-Line Role & Special Tag Row (Zero clutter!)
        val metaRow = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                topMargin = dp(6)
            }
        }
        if (isAdmin) {
            metaRow.addView(TextView(activity).apply {
                text = "OWNER"
                setTextColor(SP_GREEN)
                textSize = 8.8f
                setTypeface(null, Typeface.BOLD)
                letterSpacing = 0.08f
                background = GradientDrawable().apply {
                    cornerRadius = dp(7).toFloat()
                    setColor(Color.parseColor("#221ED760"))
                    setStroke(dp(1), Color.parseColor("#551ED760"))
                }
                setPadding(dp(7), dp(3), dp(7), dp(3))
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                    marginEnd = dp(6)
                }
            })
        }
        if (mySpecialTag.isNotBlank()) {
            metaRow.addView(TextView(activity).apply {
                text = mySpecialTag
                setTextColor(curPlanCol)
                textSize = 8.8f
                setTypeface(null, Typeface.BOLD)
                letterSpacing = 0.06f
                background = GradientDrawable().apply {
                    cornerRadius = dp(7).toFloat()
                    setColor(Color.argb(26, Color.red(curPlanCol), Color.green(curPlanCol), Color.blue(curPlanCol)))
                    setStroke(dp(1), Color.argb(85, Color.red(curPlanCol), Color.green(curPlanCol), Color.blue(curPlanCol)))
                }
                setPadding(dp(7), dp(3), dp(7), dp(3))
                setOnClickListener {
                    NovaPremiumSystem.openSpecialTagPickerDialog(activity) { renderProfileTastePage() }
                }
            })
        }
        if (!isAdmin && mySpecialTag.isBlank()) {
            metaRow.addView(TextView(activity).apply {
                text = "NovaMusic Listener"
                setTextColor(SP_SUB)
                textSize = 11.5f
            })
        }
        pCol.addView(metaRow)

        // Top-Right Anchored Rounded Full-Pill Logout Button -> Premium Glass Confirm Dialog (Left: Cancel | Right: Logout)
        val btnLogoutPill = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                cornerRadius = dp(999).toFloat()
                setColor(Color.parseColor("#24EF4444"))
                setStroke(dp(1), Color.parseColor("#66F87171"))
            }
            setPadding(dp(11), dp(7), dp(12), dp(7))
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            addView(ImageView(activity).apply {
                layoutParams = LinearLayout.LayoutParams(dp(14), dp(14)).apply { marginEnd = dp(5) }
                setImageDrawable(glyph("logout", Color.parseColor("#FCA5A5")))
            })
            addView(TextView(activity).apply {
                text = "Log Out"
                setTextColor(Color.parseColor("#FCA5A5"))
                textSize = 11.2f
                setTypeface(null, Typeface.BOLD)
            })
            setOnClickListener {
                val lgDlg = Dialog(activity)
                lgDlg.requestWindowFeature(Window.FEATURE_NO_TITLE)
                val box = LinearLayout(activity).apply {
                    orientation = LinearLayout.VERTICAL
                    gravity = Gravity.CENTER_HORIZONTAL
                    background = GradientDrawable(
                        GradientDrawable.Orientation.TL_BR,
                        intArrayOf(Color.parseColor("#F5151A28"), Color.parseColor("#F50C101A"))
                    ).apply {
                        cornerRadius = dp(24).toFloat()
                        setStroke(dp(1), Color.parseColor("#44F87171"))
                    }
                    setPadding(dp(20), dp(22), dp(20), dp(18))
                }
                box.addView(FrameLayout(activity).apply {
                    layoutParams = LinearLayout.LayoutParams(dp(54), dp(54)).apply { bottomMargin = dp(13) }
                    background = GradientDrawable().apply {
                        shape = GradientDrawable.OVAL
                        setColor(Color.parseColor("#24EF4444"))
                        setStroke(dp(1), Color.parseColor("#66F87171"))
                    }
                    addView(ImageView(activity).apply {
                        layoutParams = FrameLayout.LayoutParams(dp(24), dp(24), Gravity.CENTER)
                        setImageDrawable(glyph("logout", Color.parseColor("#FCA5A5")))
                    })
                })
                box.addView(TextView(activity).apply {
                    text = "Log Out?"
                    setTextColor(Color.WHITE)
                    textSize = 18.5f
                    setTypeface(null, Typeface.BOLD)
                    gravity = Gravity.CENTER
                })
                box.addView(TextView(activity).apply {
                    text = "Your playlists, chats & taste profile stay safely vaulted for your account on this device."
                    setTextColor(Color.parseColor("#9DA3B4"))
                    textSize = 12.6f
                    gravity = Gravity.CENTER
                    setLineSpacing(dp(2).toFloat(), 1.15f)
                    setPadding(dp(6), dp(8), dp(6), dp(18))
                })
                // STRICT LEFT = Cancel | RIGHT = Logout
                val btnRow = LinearLayout(activity).apply {
                    orientation = LinearLayout.HORIZONTAL
                    layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
                }
                val btnCancelLg = TextView(activity).apply {
                    text = "Cancel"
                    gravity = Gravity.CENTER
                    setTextColor(Color.WHITE)
                    textSize = 13.5f
                    setTypeface(null, Typeface.BOLD)
                    background = GradientDrawable().apply {
                        cornerRadius = dp(999).toFloat()
                        setColor(Color.parseColor("#1DFFFFFF"))
                        setStroke(dp(1), Color.parseColor("#2EFFFFFF"))
                    }
                    setPadding(dp(12), dp(11), dp(12), dp(11))
                    layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                        marginEnd = dp(10)
                    }
                    setOnClickListener { lgDlg.dismiss() }
                }
                val btnConfirmLg = LinearLayout(activity).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER
                    background = GradientDrawable(
                        GradientDrawable.Orientation.LEFT_RIGHT,
                        intArrayOf(Color.parseColor("#EF4444"), Color.parseColor("#DC2626"))
                    ).apply {
                        cornerRadius = dp(999).toFloat()
                    }
                    setPadding(dp(12), dp(11), dp(12), dp(11))
                    layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                    addView(ImageView(activity).apply {
                        layoutParams = LinearLayout.LayoutParams(dp(15), dp(15)).apply { marginEnd = dp(6) }
                        setImageDrawable(glyph("logout", Color.WHITE))
                    })
                    addView(TextView(activity).apply {
                        text = "Logout"
                        setTextColor(Color.WHITE)
                        textSize = 13.5f
                        setTypeface(null, Typeface.BOLD)
                    })
                    setOnClickListener {
                        lgDlg.dismiss()
                        onLogoutAccount()
                    }
                }
                applySmoothSpring(btnCancelLg, 0.94f)
                applySmoothSpring(btnConfirmLg, 0.94f)
                btnRow.addView(btnCancelLg)
                btnRow.addView(btnConfirmLg)
                box.addView(btnRow)

                lgDlg.setContentView(box)
                lgDlg.window?.apply {
                    setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
                    setLayout((activity.resources.displayMetrics.widthPixels * 0.86f).toInt(), ViewGroup.LayoutParams.WRAP_CONTENT)
                    setDimAmount(0.72f)
                }
                lgDlg.show()
                box.scaleX = 0.92f; box.scaleY = 0.92f; box.alpha = 0f
                box.animate().scaleX(1f).scaleY(1f).alpha(1f).setDuration(190L).setInterpolator(DecelerateInterpolator()).start()
            }
        }
        applySmoothSpring(btnLogoutPill, 0.90f)

        heroTopRow.addView(avRing)
        heroTopRow.addView(pCol)
        heroTopRow.addView(btnLogoutPill)
        hero.addView(heroTopRow)

        // Hairline Divider separating Identity from Action Bar
        hero.addView(View(activity).apply {
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(1)).apply {
                topMargin = dp(13)
                bottomMargin = dp(12)
            }
            setBackgroundColor(Color.parseColor("#16FFFFFF"))
        })

        // Bottom Structured Strip: [ ● NOVA ULTRA ]   <spacer>   [ ID • 93913  ❐ ]
        val heroBottomRow = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        }

        val planPill = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = GradientDrawable().apply {
                cornerRadius = dp(12).toFloat()
                setColor(Color.argb(28, Color.red(curPlanCol), Color.green(curPlanCol), Color.blue(curPlanCol)))
                setStroke(dp(1), Color.argb(88, Color.red(curPlanCol), Color.green(curPlanCol), Color.blue(curPlanCol)))
            }
            setPadding(dp(10), dp(6), dp(11), dp(6))
            addView(View(activity).apply {
                layoutParams = LinearLayout.LayoutParams(dp(6), dp(6)).apply { marginEnd = dp(6) }
                background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(curPlanCol) }
            })
            addView(TextView(activity).apply {
                text = NovaPremiumSystem.getPlanBadgeText(curPlan)
                setTextColor(curPlanCol)
                textSize = 10.2f
                setTypeface(null, Typeface.BOLD)
                letterSpacing = 0.06f
            })
            setOnClickListener {
                NovaPremiumSystem.openPremiumPlansDialog(
                    activity = activity,
                    onUpdated = { renderProfileTastePage() },
                    onOpenAdminGrant = if (NovaPremiumSystem.isAdminUser()) onOpenAdminGivePremium else null
                )
            }
        }
        applySmoothSpring(planPill, 0.94f)

        val spacerMid = View(activity).apply {
            layoutParams = LinearLayout.LayoutParams(0, dp(1), 1f)
        }

        // Zero-Stretch, Zero-Lag GPU Fill-Sweep + Tick Copy Pill!
        val tvIdPill = TextView(activity).apply {
            text = "ID • $myCode"
            setTextColor(Color.WHITE)
            textSize = 11.8f
            setTypeface(Typeface.MONOSPACE, Typeface.BOLD)
            gravity = Gravity.CENTER
        }
        val ivIdCopy = ImageView(activity).apply {
            layoutParams = LinearLayout.LayoutParams(dp(13), dp(13)).apply { marginStart = dp(7) }
            setImageDrawable(glyph("copy", SP_GREEN))
        }
        val idFillSweep = View(activity).apply {
            layoutParams = FrameLayout.LayoutParams(0, 0)
            setBackgroundColor(SP_GREEN)
            pivotX = 0f
            scaleX = 0f
            alpha = 0f
        }
        val idFgRow = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.CENTER)
            setPadding(dp(12), dp(6), dp(11), dp(6))
            addView(tvIdPill)
            addView(ivIdCopy)
        }
        var idResetTask: Runnable? = null
        val idRow = object : FrameLayout(activity) {
            override fun onLayout(changed: Boolean, left: Int, top: Int, right: Int, bottom: Int) {
                super.onLayout(changed, left, top, right, bottom)
                idFillSweep.layout(0, 0, right - left, bottom - top)
            }
        }.apply {
            background = GradientDrawable().apply {
                cornerRadius = dp(12).toFloat()
                setColor(SP_CARD_2)
                setStroke(dp(1), Color.parseColor("#381ED760"))
            }
            clipRounded(this, 12)
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            addView(idFillSweep)
            addView(idFgRow)
            setOnClickListener { v ->
                if (v.width > 0) v.minimumWidth = v.width
                val cm = activity.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                cm.setPrimaryClip(ClipData.newPlainText("NovaMusic User ID", myCode))
                idResetTask?.let { mainHandler.removeCallbacks(it) }
                idFillSweep.animate().cancel()
                idFillSweep.pivotX = 0f
                idFillSweep.scaleX = 0f
                idFillSweep.alpha = 1f
                idFillSweep.animate().scaleX(1f).setDuration(220L).setInterpolator(DecelerateInterpolator()).start()
                tvIdPill.text = "Copied!"
                tvIdPill.setTextColor(Color.parseColor("#0B0C10"))
                ivIdCopy.setImageDrawable(glyph("check", Color.parseColor("#0B0C10")))
                ivIdCopy.scaleX = 0.65f; ivIdCopy.scaleY = 0.65f
                ivIdCopy.animate().scaleX(1f).scaleY(1f).setDuration(190L).setInterpolator(OvershootInterpolator(2.0f)).start()
                val reset = Runnable {
                    idFillSweep.animate().alpha(0f).scaleX(0f).setDuration(180L).start()
                    tvIdPill.text = "ID • $myCode"
                    tvIdPill.setTextColor(Color.WHITE)
                    ivIdCopy.setImageDrawable(glyph("copy", SP_GREEN))
                }
                idResetTask = reset
                mainHandler.postDelayed(reset, 1500L)
            }
        }
        applySmoothSpring(idRow, 0.93f)

        heroBottomRow.addView(planPill)
        heroBottomRow.addView(spacerMid)
        heroBottomRow.addView(idRow)
        hero.addView(heroBottomRow)
        profileTasteContent.addView(hero)

        // 2a. LISTENING TIME STATS CARD (Today / Weekly / Monthly / Lifetime Active Listening Time!)
        val lStats = NovaSpotifyTasteEngine.getListeningStats(activity)
        val listenStatsCard = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            background = GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                intArrayOf(Color.parseColor("#181ED760"), SP_CARD)
            ).apply {
                cornerRadius = dp(18).toFloat()
                setStroke(dp(1), Color.parseColor("#381ED760"))
            }
            setPadding(dp(15), dp(14), dp(15), dp(14))
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                topMargin = dp(12)
            }
        }
        val lsHeader = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        }
        lsHeader.addView(ImageView(activity).apply {
            layoutParams = LinearLayout.LayoutParams(dp(16), dp(16)).apply { marginEnd = dp(8) }
            setImageDrawable(glyph("clock", SP_GREEN))
        })
        lsHeader.addView(TextView(activity).apply {
            text = "Listening Time"
            setTextColor(Color.WHITE)
            textSize = 14.8f
            setTypeface(null, Typeface.BOLD)
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        })
        lsHeader.addView(TextView(activity).apply {
            text = "Max ${NovaSpotifyTasteEngine.MAX_DAILY_AUTOPLAY_PLAYS}/day repeat"
            setTextColor(Color.parseColor("#BAE6FD"))
            textSize = 10.2f
            setTypeface(null, Typeface.BOLD)
            background = GradientDrawable().apply {
                cornerRadius = dp(10).toFloat()
                setColor(Color.parseColor("#2438BDF8"))
                setStroke(dp(1), Color.parseColor("#4438BDF8"))
            }
            setPadding(dp(8), dp(3), dp(8), dp(3))
        })
        listenStatsCard.addView(lsHeader)

        val statTilesRow = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                topMargin = dp(12)
            }
        }
        val statItems = listOf(
            Triple("Today", NovaSpotifyTasteEngine.formatListeningTimeCompact(lStats.dailySeconds), SP_GREEN),
            Triple("Weekly", NovaSpotifyTasteEngine.formatListeningTimeCompact(lStats.weeklySeconds), Color.parseColor("#38BDF8")),
            Triple("Monthly", NovaSpotifyTasteEngine.formatListeningTimeCompact(lStats.monthlySeconds), Color.parseColor("#A78BFA")),
            Triple("Lifetime", NovaSpotifyTasteEngine.formatListeningTimeCompact(lStats.lifetimeSeconds), Color.parseColor("#FACC15"))
        )
        statItems.forEachIndexed { idx, (label, timeText, accentCol) ->
            val tile = LinearLayout(activity).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                background = GradientDrawable().apply {
                    cornerRadius = dp(14).toFloat()
                    setColor(Color.parseColor("#CC0D1017"))
                    setStroke(dp(1), Color.argb(72, Color.red(accentCol), Color.green(accentCol), Color.blue(accentCol)))
                }
                setPadding(dp(5), dp(10), dp(5), dp(10))
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                    if (idx > 0) marginStart = dp(7)
                }
            }
            tile.addView(TextView(activity).apply {
                text = timeText
                setTextColor(accentCol)
                textSize = 15.2f
                setTypeface(null, Typeface.BOLD)
                maxLines = 1
                ellipsize = TextUtils.TruncateAt.END
                gravity = Gravity.CENTER
            })
            tile.addView(TextView(activity).apply {
                text = label
                setTextColor(Color.parseColor("#CBD5E1"))
                textSize = 10.4f
                setTypeface(null, Typeface.BOLD)
                maxLines = 1
                gravity = Gravity.CENTER
                setPadding(0, dp(3), 0, 0)
            })
            statTilesRow.addView(tile)
        }
        listenStatsCard.addView(statTilesRow)
        listenStatsCard.addView(TextView(activity).apply {
            text = "Active music playback time  •  Weekly = 7d  •  Monthly = 30d  •  Cloud synced"
            setTextColor(SP_SUB)
            textSize = 10.3f
            setPadding(0, dp(9), 0, 0)
        })
        profileTasteContent.addView(listenStatsCard)

        // 2b. BRAND-NEW NOVAMUSIC PREMIUM CARD (Tap -> Opens Full Premium Plans Offer Window!)
        val premCard = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            background = GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                intArrayOf(
                    Color.argb(46, Color.red(curPlanCol), Color.green(curPlanCol), Color.blue(curPlanCol)),
                    Color.parseColor("#15171E")
                )
            ).apply {
                cornerRadius = dp(18).toFloat()
                setStroke(dp(1), Color.argb(120, Color.red(curPlanCol), Color.green(curPlanCol), Color.blue(curPlanCol)))
            }
            setPadding(dp(15), dp(14), dp(15), dp(14))
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                topMargin = dp(12)
            }
            setOnClickListener {
                NovaPremiumSystem.openPremiumPlansDialog(
                    activity = activity,
                    onUpdated = { renderProfileTastePage() },
                    onOpenAdminGrant = if (NovaPremiumSystem.isAdminUser()) onOpenAdminGivePremium else null
                )
            }
        }
        applySmoothSpring(premCard, 0.96f)

        val pcTop = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        val pcLeft = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL; layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp(8) }
        }
        pcLeft.addView(TextView(activity).apply {
            text = if (curPlan == NovaPremiumSystem.TIER_FREE) "NovaMusic Premium" else "Active: ${NovaPremiumSystem.getPlanDisplayName(curPlan)} (Lifetime)"
            setTextColor(Color.WHITE); textSize = 15.5f; setTypeface(null, Typeface.BOLD)
        })
        pcLeft.addView(TextView(activity).apply {
            text = "${NovaPremiumSystem.getAudioQualityLabel(activity)}  •  ${NovaPremiumSystem.getWeeklyDownloadStatusText(activity)}"
            setTextColor(Color.parseColor("#CBD5E1")); textSize = 11.2f; setPadding(0, dp(3), 0, 0)
        })
        val pcCta = TextView(activity).apply {
            text = if (curPlan == NovaPremiumSystem.TIER_FREE) "View Plans" else "Manage"
            setTextColor(Color.parseColor("#0B0C10")); textSize = 11.2f; setTypeface(null, Typeface.BOLD)
            background = GradientDrawable().apply { cornerRadius = dp(14).toFloat(); setColor(curPlanCol) }
            setPadding(dp(11), dp(6), dp(11), dp(6))
        }
        pcTop.addView(pcLeft); pcTop.addView(pcCta)
        premCard.addView(pcTop)

        if (NovaPremiumSystem.canUseSpecialTags(activity) || NovaPremiumSystem.isAdminUser()) {
            val pcActRow = LinearLayout(activity).apply {
                orientation = LinearLayout.HORIZONTAL
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(10) }
            }
            if (NovaPremiumSystem.canUseSpecialTags(activity)) {
                val btnTag = makeSmallPillBtn("Special Tag: $mySpecialTag", SP_CARD_2, curPlanCol) {
                    NovaPremiumSystem.openSpecialTagPickerDialog(activity) { renderProfileTastePage() }
                }.apply { (layoutParams as LinearLayout.LayoutParams).marginEnd = dp(8) }
                pcActRow.addView(btnTag)
            }
            if (NovaPremiumSystem.isAdminUser()) {
                val btnAdminGive = makeSmallPillBtn("Give Premium (Admin)", Color.parseColor("#FACC15"), Color.parseColor("#0B0C10")) {
                    onOpenAdminGivePremium()
                }
                pcActRow.addView(btnAdminGive)
            }
            premCard.addView(pcActRow)
        }
        profileTasteContent.addView(premCard)

        // ================= BRAND-NEW ICON-LED SETTINGS UI WITH (i) INFO SHEETS =================

        fun openSettingInfoSheet(
            title: String,
            iconKind: String,
            accentCol: Int,
            summary: String,
            points: List<String>
        ) {
            val dlg = Dialog(activity)
            dlg.requestWindowFeature(Window.FEATURE_NO_TITLE)
            val card = LinearLayout(activity).apply {
                orientation = LinearLayout.VERTICAL
                background = GradientDrawable(
                    GradientDrawable.Orientation.TOP_BOTTOM,
                    intArrayOf(Color.parseColor("#FA151A28"), Color.parseColor("#FC0B0E16"))
                ).apply {
                    val r = dp(26).toFloat()
                    cornerRadii = floatArrayOf(r, r, r, r, 0f, 0f, 0f, 0f)
                    setStroke(dp(1), Color.argb(100, Color.red(accentCol), Color.green(accentCol), Color.blue(accentCol)))
                }
                setPadding(dp(20), dp(12), dp(20), dp(24))
            }
            card.addView(View(activity).apply {
                layoutParams = LinearLayout.LayoutParams(dp(42), dp(4)).apply { gravity = Gravity.CENTER_HORIZONTAL; bottomMargin = dp(14) }
                background = GradientDrawable().apply { cornerRadius = dp(2).toFloat(); setColor(Color.parseColor("#55FFFFFF")) }
            })
            val headR = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
            val icWrap = FrameLayout(activity).apply {
                layoutParams = LinearLayout.LayoutParams(dp(42), dp(42)).apply { marginEnd = dp(12) }
                background = GradientDrawable().apply {
                    cornerRadius = dp(13).toFloat()
                    setColor(Color.argb(34, Color.red(accentCol), Color.green(accentCol), Color.blue(accentCol)))
                    setStroke(dp(1), Color.argb(95, Color.red(accentCol), Color.green(accentCol), Color.blue(accentCol)))
                }
                addView(ImageView(activity).apply {
                    layoutParams = FrameLayout.LayoutParams(dp(21), dp(21), Gravity.CENTER)
                    setImageDrawable(glyph(iconKind, accentCol))
                })
            }
            headR.addView(icWrap)
            val hCol = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL; layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f) }
            hCol.addView(TextView(activity).apply { text = title; setTextColor(Color.WHITE); textSize = 17.5f; setTypeface(null, Typeface.BOLD) })
            hCol.addView(TextView(activity).apply { text = "Setting Guide"; setTextColor(accentCol); textSize = 10.8f; setTypeface(null, Typeface.BOLD) })
            headR.addView(hCol)
            card.addView(headR)

            card.addView(TextView(activity).apply {
                text = summary
                setTextColor(Color.parseColor("#CBD5E1")); textSize = 13f
                setLineSpacing(dp(3).toFloat(), 1.15f)
                setPadding(dp(2), dp(14), dp(2), dp(10))
            })

            val ptsBox = LinearLayout(activity).apply {
                orientation = LinearLayout.VERTICAL
                background = GradientDrawable().apply {
                    cornerRadius = dp(15).toFloat()
                    setColor(Color.parseColor("#111624"))
                    setStroke(dp(1), Color.parseColor("#1EFFFFFF"))
                }
                setPadding(dp(13), dp(10), dp(13), dp(10))
            }
            for (pt in points) {
                val r = LinearLayout(activity).apply {
                    orientation = LinearLayout.HORIZONTAL; gravity = Gravity.TOP
                    setPadding(0, dp(4), 0, dp(4))
                }
                r.addView(View(activity).apply {
                    layoutParams = LinearLayout.LayoutParams(dp(6), dp(6)).apply { topMargin = dp(6); marginEnd = dp(9) }
                    background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(accentCol) }
                })
                r.addView(TextView(activity).apply {
                    text = pt; setTextColor(Color.parseColor("#E2E8F0")); textSize = 12.2f
                    setLineSpacing(dp(2).toFloat(), 1.12f)
                    layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                })
                ptsBox.addView(r)
            }
            card.addView(ptsBox)

            val btnGotIt = TextView(activity).apply {
                text = "Got It"; gravity = Gravity.CENTER; setTextColor(Color.parseColor("#080B12"))
                textSize = 13.5f; setTypeface(null, Typeface.BOLD)
                background = GradientDrawable().apply { cornerRadius = dp(14).toFloat(); setColor(accentCol) }
                setPadding(dp(14), dp(11), dp(14), dp(11))
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(14) }
                setOnClickListener { dlg.dismiss() }
            }
            applySmoothSpring(btnGotIt, 0.95f)
            card.addView(btnGotIt)

            dlg.setContentView(card)
            dlg.window?.apply {
                setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
                setGravity(Gravity.BOTTOM)
                setLayout(WindowManager.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
                setDimAmount(0.62f)
            }
            dlg.show()
            card.translationY = dp(180).toFloat()
            card.animate().translationY(0f).setDuration(190L).setInterpolator(DecelerateInterpolator()).start()
        }

        fun makeSettingIconTile(iconKind: String, accentCol: Int, isBrandMultiColor: Boolean = false): FrameLayout {
            return FrameLayout(activity).apply {
                layoutParams = LinearLayout.LayoutParams(dp(38), dp(38)).apply { marginEnd = dp(12) }
                background = GradientDrawable().apply {
                    cornerRadius = dp(12).toFloat()
                    setColor(
                        if (isBrandMultiColor) Color.parseColor("#1D2434")
                        else Color.argb(34, Color.red(accentCol), Color.green(accentCol), Color.blue(accentCol))
                    )
                    setStroke(
                        dp(1),
                        if (isBrandMultiColor) Color.parseColor("#33FFFFFF")
                        else Color.argb(72, Color.red(accentCol), Color.green(accentCol), Color.blue(accentCol))
                    )
                }
                addView(ImageView(activity).apply {
                    layoutParams = FrameLayout.LayoutParams(dp(20), dp(20), Gravity.CENTER)
                    setImageDrawable(glyph(iconKind, accentCol))
                })
            }
        }

        fun makeRightEdgeInfoBtn(accentCol: Int, onInfoTap: () -> Unit): LinearLayout {
            return LinearLayout(activity).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                    marginStart = dp(7)
                }
                addView(View(activity).apply {
                    layoutParams = LinearLayout.LayoutParams(dp(1), dp(16)).apply { marginEnd = dp(7) }
                    setBackgroundColor(Color.parseColor("#18FFFFFF"))
                })
                addView(FrameLayout(activity).apply {
                    layoutParams = LinearLayout.LayoutParams(dp(26), dp(26))
                    background = GradientDrawable().apply {
                        shape = GradientDrawable.OVAL
                        setColor(Color.parseColor("#12FFFFFF"))
                    }
                    addView(ImageView(activity).apply {
                        layoutParams = FrameLayout.LayoutParams(dp(14), dp(14), Gravity.CENTER)
                        setImageDrawable(glyph("info", Color.parseColor("#94A3B8")))
                    })
                })
                setOnClickListener {
                    it.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                    onInfoTap()
                }
                applySmoothSpring(this, 0.86f)
            }
        }

        fun makeCleanSettingTitle(titleText: String): TextView = TextView(activity).apply {
            text = titleText; setTextColor(Color.WHITE); textSize = 14.3f; setTypeface(null, Typeface.BOLD)
            maxLines = 1; ellipsize = TextUtils.TruncateAt.END
        }

        fun addSectionHeader(label: String, col: Int = SP_SUB) {
            profileTasteContent.addView(TextView(activity).apply {
                text = label
                setTextColor(col); textSize = 10.4f; setTypeface(null, Typeface.BOLD); letterSpacing = 0.13f
                setPadding(dp(4), dp(18), 0, dp(8))
            })
        }

        fun makeGroupCard(strokeHex: String = "#1DFFFFFF"): LinearLayout = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            background = GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                intArrayOf(Color.parseColor("#161A26"), SP_CARD)
            ).apply {
                cornerRadius = dp(20).toFloat()
                setStroke(dp(1), Color.parseColor(strokeHex))
            }
            setPadding(dp(13), dp(5), dp(13), dp(5))
        }

        fun addCardDivider(parentCard: LinearLayout) {
            parentCard.addView(View(activity).apply {
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(1)).apply {
                    marginStart = dp(50)
                }
                setBackgroundColor(Color.parseColor("#14FFFFFF"))
            })
        }

        // 3. SECTION 1: PLAYBACK & DISPLAY
        addSectionHeader("PLAYBACK & DISPLAY", Color.parseColor("#7DD3FC"))
        val perfCard = makeGroupCard("#2A38BDF8")

        // Row 1: Crossfade
        val cfSecNow = NovaMusicEngine.getCrossfadeSeconds(activity)
        val cfSub = if (cfSecNow > 0) "${cfSecNow}s smooth transition • Pre-loads early" else "Off • Instant gapless switch"
        val cfRow = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(2), dp(12), dp(2), dp(12))
            setOnClickListener {
                val opts = listOf(
                    "0" to "Off — 0ms Gapless (No Fade)",
                    "2" to "2s — Crisp Fade",
                    "4" to "4s — Balanced Smooth",
                    "5" to "5s — Studio Smooth (Recommended)",
                    "6" to "6s — Deep Blend",
                    "8" to "8s — Long DJ Mix",
                    "10" to "10s — Club Seamless",
                    "12" to "12s — Max Crossfade"
                )
                openSmokedSelectorSheet("Crossfade", opts, cfSecNow.toString()) { chosen ->
                    val sec = chosen.toIntOrNull()?.coerceIn(0, 12) ?: 5
                    NovaMusicEngine.setCrossfadeSeconds(activity, sec)
                    renderProfileTastePage()
                    NovaMotionEngine.showGlassToast(
                        activity = activity,
                        message = if (sec > 0) "Crossfade set to ${sec}s" else "Crossfade turned off",
                        accentColor = SP_GREEN,
                        bottomClearanceDp = if (::miniBar.isInitialized && miniBar.visibility == View.VISIBLE) 176 else 112
                    )
                }
            }
        }
        applySmoothSpring(cfRow, 0.97f)
        cfRow.addView(makeSettingIconTile("crossfade", SP_GREEN))
        val cfCol = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp(8) }
        }
        cfCol.addView(makeCleanSettingTitle("Crossfade"))
        cfCol.addView(TextView(activity).apply { text = cfSub; setTextColor(SP_SUB); textSize = 11f; setPadding(0, dp(2), 0, 0) })
        val cfPill = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            background = GradientDrawable().apply {
                cornerRadius = dp(12).toFloat(); setColor(SP_CARD_2)
                setStroke(dp(1), Color.parseColor(if (cfSecNow > 0) "#441ED760" else "#20FFFFFF"))
            }
            setPadding(dp(11), dp(7), dp(9), dp(7))
            addView(TextView(activity).apply {
                text = NovaMusicEngine.formatCrossfadeLabel(cfSecNow)
                setTextColor(if (cfSecNow > 0) SP_GREEN else Color.WHITE); textSize = 12f; setTypeface(null, Typeface.BOLD)
            })
            addView(ImageView(activity).apply {
                layoutParams = LinearLayout.LayoutParams(dp(14), dp(14)).apply { marginStart = dp(4) }
                setImageDrawable(glyph("chevron_down", if (cfSecNow > 0) SP_GREEN else SP_SUB))
            })
        }
        cfRow.addView(cfCol); cfRow.addView(cfPill)
        cfRow.addView(makeRightEdgeInfoBtn(SP_GREEN) {
            openSettingInfoSheet(
                title = "Crossfade",
                iconKind = "crossfade",
                accentCol = SP_GREEN,
                summary = "Blends the end of the current track smoothly into the start of the upcoming song with zero silence.",
                points = listOf(
                    "Next song automatically pre-loads 30 seconds before the current track ends.",
                    "Recommended: 5s for smooth studio transitions.",
                    "Turn Off for instant 0ms gapless track changes."
                )
            )
        })
        perfCard.addView(cfRow)
        addCardDivider(perfCard)

        // Row 2: Display & FPS
        val gfxRow = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(2), dp(12), dp(2), dp(12))
            setOnClickListener {
                NovaMotionEngine.openGraphicsAndFpsStudioDialog(activity) { renderProfileTastePage() }
            }
        }
        applySmoothSpring(gfxRow, 0.97f)
        gfxRow.addView(makeSettingIconTile("fps_bolt", Color.parseColor("#38BDF8")))
        val gfxCol = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp(8) }
        }
        gfxCol.addView(makeCleanSettingTitle("Display & FPS"))
        gfxCol.addView(TextView(activity).apply {
            text = NovaMotionEngine.getActiveSummaryBadge(activity)
            setTextColor(Color.parseColor("#7DD3FC")); textSize = 11f; setPadding(0, dp(2), 0, 0)
        })
        val gfxPill = TextView(activity).apply {
            text = "Tune"; setTextColor(Color.parseColor("#0B0C10")); textSize = 11.4f; setTypeface(null, Typeface.BOLD)
            background = GradientDrawable().apply { cornerRadius = dp(12).toFloat(); setColor(Color.parseColor("#38BDF8")) }
            setPadding(dp(12), dp(6), dp(12), dp(6))
        }
        gfxRow.addView(gfxCol); gfxRow.addView(gfxPill)
        gfxRow.addView(makeRightEdgeInfoBtn(Color.parseColor("#38BDF8")) {
            openSettingInfoSheet(
                title = "Display & FPS",
                iconKind = "fps_bolt",
                accentCol = Color.parseColor("#38BDF8"),
                summary = "Controls screen refresh rate, GPU frosted glass blur, and motion smoothness across the app.",
                points = listOf(
                    "Ultra / 144Hz gives maximum fluidity on high-refresh displays.",
                    "Balanced saves battery while keeping animations silky.",
                    "Battery Saver disables heavy blur effects on low charge."
                )
            )
        })
        perfCard.addView(gfxRow)
        addCardDivider(perfCard)

        // Row 3: Only Music Mode
        val omActiveNow = isOnlyMusicMode()
        val omRow = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(2), dp(11), dp(0), dp(11))
        }
        omRow.addView(makeSettingIconTile("music_only", Color.parseColor("#A78BFA")))
        val omCol = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp(8) }
        }
        omCol.addView(makeCleanSettingTitle("Only Music Mode"))
        omCol.addView(TextView(activity).apply {
            text = if (omActiveNow) "Active • Direct launch to Music" else "Launch directly into Music"
            setTextColor(if (omActiveNow) SP_GREEN else SP_SUB); textSize = 11f; setPadding(0, dp(2), 0, 0)
        })
        val swOnlyMusic = SwitchCompat(activity).apply {
            isChecked = omActiveNow
            setOnCheckedChangeListener { _, checked ->
                onSetOnlyMusicMode(checked)
                syncBackButtonsForOnlyMusicMode()
                renderProfileTastePage()
            }
        }
        omRow.addView(omCol); omRow.addView(swOnlyMusic)
        omRow.addView(makeRightEdgeInfoBtn(Color.parseColor("#A78BFA")) {
            openSettingInfoSheet(
                title = "Only Music Mode",
                iconKind = "music_only",
                accentCol = Color.parseColor("#A78BFA"),
                summary = "Turns NovaPulse into a dedicated ultra-fast music player that opens straight into NovaMusic.",
                points = listOf(
                    "Skips the study dashboard on launch for instant startup.",
                    "Keeps Friend Zone, Live Rooms & Chat active in the background.",
                    "Turn off anytime from here to return to the full app."
                )
            )
        })
        perfCard.addView(omRow)
        addCardDivider(perfCard)

        // Row 4: Owner Auto-Play
        val ownerAutoOn = NovaSpotifyTasteEngine.isOwnerPlaylistAutoPlayEnabled(activity)
        val oaRow = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(2), dp(11), dp(0), dp(11))
        }
        oaRow.addView(makeSettingIconTile("crown", Color.parseColor("#FACC15")))
        val oaCol = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp(8) }
        }
        oaCol.addView(makeCleanSettingTitle("Owner Auto-Play"))
        oaCol.addView(TextView(activity).apply {
            text = if (ownerAutoOn) "On • Continuous Owner Playlist" else "Off • Manual selection only"
            setTextColor(if (ownerAutoOn) Color.parseColor("#FEF08A") else SP_SUB); textSize = 11f; setPadding(0, dp(2), 0, 0)
        })
        val swOwnerAuto = SwitchCompat(activity).apply {
            isChecked = ownerAutoOn
            setOnCheckedChangeListener { _, checked ->
                NovaSpotifyTasteEngine.setOwnerPlaylistAutoPlayEnabled(activity, checked)
                renderProfileTastePage()
                Toast.makeText(activity, if (checked) "Owner Auto-Play ON" else "Owner Auto-Play OFF", Toast.LENGTH_SHORT).show()
            }
        }
        oaRow.addView(oaCol); oaRow.addView(swOwnerAuto)
        oaRow.addView(makeRightEdgeInfoBtn(Color.parseColor("#FACC15")) {
            openSettingInfoSheet(
                title = "Owner Auto-Play",
                iconKind = "crown",
                accentCol = Color.parseColor("#FACC15"),
                summary = "Automatically continues playing tracks from the curated Owner Playlist when your queue finishes.",
                points = listOf(
                    "ON: Plays Owner Playlist songs back-to-back automatically.",
                    "OFF: Plays only what you pick or smart taste autoplay."
                )
            )
        })
        perfCard.addView(oaRow)
        profileTasteContent.addView(perfCard)

        // 3b. SECTION 2: CLOUD & APPEARANCE (Google Drive Backup + Night Vibes Moon!)
        addSectionHeader("CLOUD & APPEARANCE", SP_GREEN)
        val cloudLookCard = makeGroupCard("#2A1ED760")

        // Row 1: Cloud Backup with Authentic 4-Color Google Drive Icon + (i) Info Button!
        val backupEnabledNow = NovaCloudHub.isHybridBackupEnabled(activity)
        val backupStatusTxt = NovaCloudHub.getHybridBackupStatusSummary(activity)
        val backupRow = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(2), dp(12), dp(2), dp(12))
            setOnClickListener {
                NovaCloudHub.openBackupStudioDialog(activity) {
                    renderProfileTastePage()
                    refreshHomeShelvesIfNeeded(force = true)
                }
            }
        }
        applySmoothSpring(backupRow, 0.97f)
        backupRow.addView(makeSettingIconTile("google_drive", SP_GREEN, isBrandMultiColor = true))
        val bkCol = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp(8) }
        }
        bkCol.addView(makeCleanSettingTitle("Cloud Backup"))
        bkCol.addView(TextView(activity).apply {
            text = backupStatusTxt
            setTextColor(if (backupEnabledNow) SP_GREEN else SP_SUB); textSize = 11f; setPadding(0, dp(2), 0, 0)
        })
        val bkPill = TextView(activity).apply {
            text = if (backupEnabledNow) "Manage" else "Set Up"
            setTextColor(Color.parseColor("#0B0C10")); textSize = 11.4f; setTypeface(null, Typeface.BOLD)
            background = GradientDrawable().apply { cornerRadius = dp(12).toFloat(); setColor(SP_GREEN) }
            setPadding(dp(12), dp(6), dp(12), dp(6))
        }
        backupRow.addView(bkCol); backupRow.addView(bkPill)
        backupRow.addView(makeRightEdgeInfoBtn(SP_GREEN) {
            openSettingInfoSheet(
                title = "Cloud Backup",
                iconKind = "google_drive",
                accentCol = SP_GREEN,
                summary = "Safely backs up your chats, custom stickers, playlists, liked songs & settings using AES-256 encryption.",
                points = listOf(
                    "Syncs privately to your Google Drive AppData plus an encrypted offline copy on your phone.",
                    "Smart Auto-Backup runs automatically only when internet (or Wi-Fi) is available.",
                    "Restoring brings back deleted chats live right away without restarting."
                )
            )
        })
        cloudLookCard.addView(backupRow)
        addCardDivider(cloudLookCard)

        // Row 2: Night Vibes & Real-Time Moon Avatar
        val nightFeatOn = isNightHeaderFeatureEnabled()
        val nightPrevOn = isNightHeaderPreviewEnabled()
        val moonToday = computeRealMoonInfo()
        val moonPct = (moonToday.illumination * 100.0).toInt().coerceIn(0, 100)
        val nightActiveNow = isNightHeaderActiveNow()
        val moonStatusSub = when {
            !nightFeatOn -> "Off • Standard NovaMusic header"
            !nightActiveNow -> "Scheduled • Activates 9 PM to 5 AM"
            moonToday.isAmavasya -> "Active • New Moon (Amavasya)"
            else -> "Active • ${moonToday.phaseName} ($moonPct%)"
        }
        val nightWrap = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(2), dp(11), dp(0), dp(11))
        }
        val nightTopRow = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
        }
        nightTopRow.addView(makeSettingIconTile("moon", Color.parseColor("#93C5FD")))
        val nhCol = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp(8) }
        }
        nhCol.addView(makeCleanSettingTitle("Night Vibes"))
        nhCol.addView(TextView(activity).apply {
            text = moonStatusSub
            setTextColor(if (nightFeatOn) Color.parseColor("#BAE6FD") else SP_SUB)
            textSize = 11f; setPadding(0, dp(2), 0, 0)
        })
        val swNightHeader = SwitchCompat(activity).apply {
            isChecked = nightFeatOn
            setOnCheckedChangeListener { _, checked ->
                setNightHeaderFeatureEnabled(checked)
                renderProfileTastePage()
                Toast.makeText(activity, if (checked) "Night Vibes enabled" else "Night Vibes disabled", Toast.LENGTH_SHORT).show()
            }
        }
        nightTopRow.addView(nhCol); nightTopRow.addView(swNightHeader)
        nightTopRow.addView(makeRightEdgeInfoBtn(Color.parseColor("#93C5FD")) {
            openSettingInfoSheet(
                title = "Night Vibes",
                iconKind = "moon",
                accentCol = Color.parseColor("#93C5FD"),
                summary = "Automatically switches your Home header into a calm nocturnal theme every night from 9:00 PM to 5:00 AM.",
                points = listOf(
                    "Shows tonight's real astronomical lunar phase right in your header.",
                    "Transforms the title into styled Night Vibes with midnight glass tint.",
                    "Use Preview Moon below to see it live during daytime."
                )
            )
        })
        nightWrap.addView(nightTopRow)

        if (nightFeatOn) {
            val prevRow = LinearLayout(activity).apply {
                orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                    topMargin = dp(8); marginStart = dp(50)
                }
            }
            val btnPreviewNight = makeSmallPillBtn(
                lbl = if (nightPrevOn) "Preview: ON (Tap to Auto)" else "Preview Moon Now",
                bgCol = if (nightPrevOn) Color.parseColor("#2E3B82F6") else SP_CARD_2,
                txtCol = if (nightPrevOn) Color.parseColor("#DBEAFE") else Color.parseColor("#93C5FD")
            ) {
                val next = !isNightHeaderPreviewEnabled()
                setNightHeaderPreviewEnabled(next)
                renderProfileTastePage()
                Toast.makeText(
                    activity,
                    if (next) "Night Vibes Preview ON — check Home!" else "Auto schedule restored (9 PM – 5 AM)",
                    Toast.LENGTH_SHORT
                ).show()
            }
            prevRow.addView(btnPreviewNight)
            nightWrap.addView(prevRow)
        }
        cloudLookCard.addView(nightWrap)
        profileTasteContent.addView(cloudLookCard)

        // 4. SECTION 3: TASTE & DISCOVERY (Icon-Led Rows + (i) Info Guides!)
        addSectionHeader("TASTE & DISCOVERY", Color.parseColor("#C4B5FD"))
        val prefCard = makeGroupCard("#1FFFFFFF")

        fun addSettingSelectorRow(
            iconKind: String,
            iconTint: Int,
            title: String,
            subtitle: String,
            selectedLabel: String,
            accentValue: Boolean = true,
            isLast: Boolean = false,
            infoAction: (() -> Unit)? = null,
            onTap: () -> Unit
        ) {
            val row = LinearLayout(activity).apply {
                orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(2), dp(12), dp(2), dp(12))
                setOnClickListener { onTap() }
            }
            applySmoothSpring(row, 0.97f)
            row.addView(makeSettingIconTile(iconKind, iconTint))
            val leftCol = LinearLayout(activity).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp(8) }
            }
            leftCol.addView(makeCleanSettingTitle(title))
            leftCol.addView(TextView(activity).apply {
                text = subtitle; setTextColor(SP_SUB); textSize = 10.9f; setPadding(0, dp(2), 0, 0)
                maxLines = 1; ellipsize = TextUtils.TruncateAt.END
            })

            val pill = LinearLayout(activity).apply {
                orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                background = GradientDrawable().apply {
                    cornerRadius = dp(12).toFloat()
                    setColor(SP_CARD_2)
                    setStroke(dp(1), Color.parseColor(if (accentValue) "#381ED760" else "#20FFFFFF"))
                }
                setPadding(dp(10), dp(7), dp(8), dp(7))
            }
            pill.addView(TextView(activity).apply {
                text = selectedLabel
                setTextColor(if (accentValue) SP_GREEN else Color.WHITE)
                textSize = 11.8f; setTypeface(null, Typeface.BOLD)
            })
            pill.addView(ImageView(activity).apply {
                layoutParams = LinearLayout.LayoutParams(dp(14), dp(14)).apply { marginStart = dp(4) }
                setImageDrawable(glyph("chevron_down", if (accentValue) SP_GREEN else SP_SUB))
            })
            row.addView(leftCol); row.addView(pill)
            if (infoAction != null) {
                row.addView(makeRightEdgeInfoBtn(iconTint, infoAction))
            }
            prefCard.addView(row)
            if (!isLast) addCardDivider(prefCard)
        }

        // Row 1: Primary Language
        addSettingSelectorRow(
            iconKind = "globe",
            iconTint = SP_GREEN,
            title = "Primary Language",
            subtitle = "Main language for Home & Autoplay",
            selectedLabel = lp.primaryLanguage,
            infoAction = {
                openSettingInfoSheet(
                    title = "Primary Language",
                    iconKind = "globe",
                    accentCol = SP_GREEN,
                    summary = "Sets the main music language used to build your Home feed, Featured Albums, and Autoplay radio.",
                    points = listOf(
                        "Always gets highest priority in recommendations.",
                        "Change anytime to immediately refresh your feed."
                    )
                )
            }
        ) {
            val opts = NovaSpotifyTasteEngine.SUPPORTED_LANGUAGES.map { it to it }
            openSmokedSelectorSheet("Primary Language", opts, lp.primaryLanguage) { chosen ->
                NovaSpotifyTasteEngine.setPrimaryLanguage(activity, chosen)
                NovaFriendZone.schedulePresencePush()
                loadFreshHomeFeed(reset = true, bypassCache = true)
                renderProfileTastePage()
            }
        }

        // Row 2: Extra Languages
        val secLangs = NovaSpotifyTasteEngine.getSecondaryLanguages(activity)
        val langShares = NovaSpotifyTasteEngine.getLanguagePriorityShares(activity)
        val secLabel = when {
            secLangs.isEmpty() -> "None"
            secLangs.size == 1 -> secLangs.first()
            else -> "${secLangs.size} Added"
        }
        val shareSub = if (langShares.size > 1) {
            langShares.entries.joinToString(" • ") { "${it.key} ${it.value}%" }
        } else {
            "Mix more languages into your feed"
        }
        addSettingSelectorRow(
            iconKind = "globe",
            iconTint = Color.parseColor("#38BDF8"),
            title = "Extra Languages",
            subtitle = shareSub,
            selectedLabel = secLabel,
            accentValue = secLangs.isNotEmpty(),
            infoAction = {
                openSettingInfoSheet(
                    title = "Extra Languages",
                    iconKind = "globe",
                    accentCol = Color.parseColor("#38BDF8"),
                    summary = "Add secondary music languages alongside your primary language.",
                    points = listOf(
                        "Taste Engine automatically adjusts each language's percentage based on what you actually listen to.",
                        "Great for mixing Hindi + Punjabi + English seamlessly."
                    )
                )
            }
        ) {
            openMultiSecondaryLanguageSheet()
        }

        // Row 3: Mood Vibe
        val manualMood = NovaSpotifyTasteEngine.getManualMoodOverride()
        val moodDisp = if (manualMood.isBlank()) "Auto" else NovaSpotifyTasteEngine.moodLabel(manualMood)
        addSettingSelectorRow(
            iconKind = "mood_spark",
            iconTint = Color.parseColor("#F472B6"),
            title = "Mood Vibe",
            subtitle = if (manualMood.isBlank()) "Adapts automatically to your listening" else "Focused on $moodDisp tracks",
            selectedLabel = moodDisp,
            accentValue = manualMood.isNotBlank(),
            infoAction = {
                openSettingInfoSheet(
                    title = "Mood Vibe",
                    iconKind = "mood_spark",
                    accentCol = Color.parseColor("#F472B6"),
                    summary = "Lock your Home feed to a specific vibe like Romantic, Sad, Chill, Party, or Energetic.",
                    points = listOf(
                        "Auto-Detect learns your mood from recent plays & time of day.",
                        "Pick any mood manually to refresh your entire feed immediately."
                    )
                )
            }
        ) {
            val opts = listOf("" to "Auto-Detect") + NovaSpotifyTasteEngine.ALL_MOOD_CODES.map { it to NovaSpotifyTasteEngine.moodLabel(it) }
            openSmokedSelectorSheet("Mood Vibe", opts, manualMood) { chosen ->
                NovaSpotifyTasteEngine.setManualMoodOverride(activity, chosen)
                NovaFriendZone.schedulePresencePush()
                loadFreshHomeFeed(reset = true, bypassCache = true)
                renderProfileTastePage()
            }
        }

        // Row 4: Favourite Artists
        val artCount = NovaSpotifyTasteEngine.getTopArtistScores(10).size
        addSettingSelectorRow(
            iconKind = "artist",
            iconTint = Color.parseColor("#FACC15"),
            title = "Favourite Artists",
            subtitle = "Boost or remove preferred singers",
            selectedLabel = if (artCount > 0) "$artCount Artists" else "Add",
            accentValue = artCount > 0,
            infoAction = {
                openSettingInfoSheet(
                    title = "Favourite Artists",
                    iconKind = "artist",
                    accentCol = Color.parseColor("#FACC15"),
                    summary = "Manually boost your favourite singers or remove artists you no longer want in your Taste profile.",
                    points = listOf(
                        "Boosted singers surface more often on Home & Smart Radio.",
                        "Synced with your Friend Zone Music Profile card."
                    )
                )
            }
        ) {
            openManageArtistsSheet()
        }

        // Row 5: Clean Search Filter
        val filterModeNow = NovaMusicEngine.getSearchQualityFilter(activity)
        val filterSub = when (filterModeNow) {
            NovaMusicEngine.SEARCH_FILTER_STRICT -> "Strict • Official & popular labels only"
            NovaMusicEngine.SEARCH_FILTER_OFF -> "Off • Shows every search match"
            else -> "Balanced • Hides covers & spam"
        }
        addSettingSelectorRow(
            iconKind = "shield_filter",
            iconTint = Color.parseColor("#34D399"),
            title = "Clean Search Filter",
            subtitle = filterSub,
            selectedLabel = NovaMusicEngine.getSearchQualityFilterLabel(filterModeNow),
            accentValue = filterModeNow != NovaMusicEngine.SEARCH_FILTER_OFF,
            infoAction = {
                openSettingInfoSheet(
                    title = "Clean Search Filter",
                    iconKind = "shield_filter",
                    accentCol = Color.parseColor("#34D399"),
                    summary = "Filters out low-quality covers, karaoke uploads, and duplicate spam from search results.",
                    points = listOf(
                        "Off: Shows every raw catalog result without hiding anything.",
                        "Balanced: Keeps original tracks while blocking low-quality covers.",
                        "Strict: Shows only official label and popular releases."
                    )
                )
            }
        ) {
            val opts = listOf(
                NovaMusicEngine.SEARCH_FILTER_OFF to "Off — All Songs (No Filter)",
                NovaMusicEngine.SEARCH_FILTER_BALANCED to "Balanced — Hide Covers, Ghazals & Spam",
                NovaMusicEngine.SEARCH_FILTER_STRICT to "Strict — Popular & Official Labels Only"
            )
            openSmokedSelectorSheet("Clean Search Filter", opts, filterModeNow) { chosen ->
                NovaMusicEngine.setSearchQualityFilter(activity, chosen)
                NovaMusicEngine.clearSearchCacheForQualityChange()
                renderProfileTastePage()
                Toast.makeText(activity, "Search Filter: ${NovaMusicEngine.getSearchQualityFilterLabel(chosen)}", Toast.LENGTH_SHORT).show()
            }
        }

        // Row 6: Suggest Min Plays
        val minPlaysNow = NovaMusicEngine.getMinSuggestPlays(activity)
        val minPlaysSub = if (minPlaysNow > 0L) {
            "Only songs with ${NovaMusicEngine.formatPlayCountShort(minPlaysNow)}+ plays"
        } else {
            "Suggests tracks with any play count"
        }
        addSettingSelectorRow(
            iconKind = "trending",
            iconTint = Color.parseColor("#FB923C"),
            title = "Suggest Min Plays",
            subtitle = minPlaysSub,
            selectedLabel = NovaMusicEngine.formatSuggestThresholdLabel(minPlaysNow),
            accentValue = minPlaysNow > 0L,
            isLast = true,
            infoAction = {
                openSettingInfoSheet(
                    title = "Suggest Min Plays",
                    iconKind = "trending",
                    accentCol = Color.parseColor("#FB923C"),
                    summary = "Sets a minimum play-count bar for songs recommended on your Home feed and Autoplay queue.",
                    points = listOf(
                        "Raise to 1M+ or 5M+ if you only want well-known hits.",
                        "Set to Any (0) to discover underground & indie gems.",
                        "Does not restrict manual Search — only recommendations."
                    )
                )
            }
        ) {
            val opts = listOf(
                "0" to "Any Plays (Default)",
                "50000" to "50K+ Plays",
                "100000" to "100K+ Plays",
                "500000" to "500K+ Plays",
                "1000000" to "1M+ Plays (Popular)",
                "5000000" to "5M+ Plays (Hit Songs)",
                "10000000" to "10M+ Plays (Blockbuster)",
                "50000000" to "50M+ Plays (Mega Hits)",
                "CUSTOM" to "Custom Play Count..."
            )
            openSmokedSelectorSheet("Suggest Min Plays", opts, minPlaysNow.toString()) { chosen ->
                if (chosen == "CUSTOM") {
                    val et = EditText(activity).apply {
                        hint = "e.g. 200K, 2M, 500000 (0 = Any)"
                        setSingleLine(true)
                        if (minPlaysNow > 0L) setText(NovaMusicEngine.formatCompactMetric(minPlaysNow))
                    }
                    AlertDialog.Builder(activity)
                        .setTitle("Custom Min Plays")
                        .setView(et)
                        .setPositiveButton("Apply") { _, _ ->
                            val parsed = NovaMusicEngine.parseHumanMetricInput(et.text.toString())
                            if (parsed == null) {
                                Toast.makeText(activity, "Enter a valid number like 500K or 2M", Toast.LENGTH_SHORT).show()
                            } else {
                                NovaMusicEngine.setMinSuggestPlays(activity, parsed)
                                NovaMusicEngine.clearSearchCacheForQualityChange()
                                loadFreshHomeFeed(reset = true, bypassCache = true)
                                renderProfileTastePage()
                                Toast.makeText(activity, "Min Plays: ${NovaMusicEngine.formatSuggestThresholdLabel(parsed)}", Toast.LENGTH_SHORT).show()
                            }
                        }
                        .setNegativeButton("Cancel", null)
                        .show()
                } else {
                    val valLong = chosen.toLongOrNull() ?: 0L
                    NovaMusicEngine.setMinSuggestPlays(activity, valLong)
                    NovaMusicEngine.clearSearchCacheForQualityChange()
                    loadFreshHomeFeed(reset = true, bypassCache = true)
                    renderProfileTastePage()
                    Toast.makeText(activity, "Min Plays: ${NovaMusicEngine.formatSuggestThresholdLabel(valLong)}", Toast.LENGTH_SHORT).show()
                }
            }
        }
        profileTasteContent.addView(prefCard)

        // 5. SECTION 4: LIBRARY & RESET
        addSectionHeader("LIBRARY & RESET", SP_SUB)
        val blocked = NovaSpotifyTasteEngine.getBlockedCount()
        val ctrlRow = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL }

        val btnUnblock = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER
            background = GradientDrawable().apply { cornerRadius = dp(16).toFloat(); setColor(SP_CARD); setStroke(dp(1), Color.parseColor("#33F87171")) }
            setPadding(dp(12), dp(12), dp(12), dp(12))
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp(8) }
            addView(ImageView(activity).apply {
                layoutParams = LinearLayout.LayoutParams(dp(16), dp(16)).apply { marginEnd = dp(7) }
                setImageDrawable(glyph("ban", Color.parseColor("#FCA5A5")))
            })
            addView(TextView(activity).apply {
                text = "Blocked ($blocked)"; setTextColor(Color.WHITE); textSize = 12.4f; setTypeface(null, Typeface.BOLD)
            })
            setOnClickListener {
                libActiveCardKey = "BLOCKED"
                switchSubPage(2)
            }
        }
        val btnReset = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER
            background = GradientDrawable().apply { cornerRadius = dp(16).toFloat(); setColor(Color.parseColor("#24EF4444")); setStroke(dp(1), Color.parseColor("#44EF4444")) }
            setPadding(dp(12), dp(12), dp(12), dp(12))
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            addView(ImageView(activity).apply {
                layoutParams = LinearLayout.LayoutParams(dp(16), dp(16)).apply { marginEnd = dp(7) }
                setImageDrawable(glyph("repeat", Color.parseColor("#FCA5A5")))
            })
            addView(TextView(activity).apply {
                text = "Reset Taste"; setTextColor(Color.parseColor("#FCA5A5")); textSize = 12.4f; setTypeface(null, Typeface.BOLD)
            })
            setOnClickListener {
                NovaSpotifyTasteEngine.resetTasteProfile(activity)
                loadFreshHomeFeed(reset = true, bypassCache = true)
                renderProfileTastePage()
                Toast.makeText(activity, "Music taste reset", Toast.LENGTH_SHORT).show()
            }
        }
        applySmoothSpring(btnUnblock, 0.95f); applySmoothSpring(btnReset, 0.95f)
        ctrlRow.addView(btnUnblock); ctrlRow.addView(btnReset)
        profileTasteContent.addView(ctrlRow)
    }

    private fun makeSmallPillBtn(lbl: String, bgCol: Int, txtCol: Int, onClick: () -> Unit): TextView {
        return TextView(activity).apply {
            text = lbl; setTextColor(txtCol); textSize = 11.5f; setTypeface(null, Typeface.BOLD); gravity = Gravity.CENTER
            background = GradientDrawable().apply { cornerRadius = dp(16).toFloat(); setColor(bgCol) }
            setPadding(dp(11), dp(7), dp(11), dp(7))
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            setOnClickListener { onClick() }
        }
    }

    private fun openMultiSecondaryLanguageSheet() {
        val lp = NovaSpotifyTasteEngine.getLanguageProfile(activity)
        val selectedSet = NovaSpotifyTasteEngine.getSecondaryLanguages(activity).toMutableSet()
        tvSelectorTitle.text = "Extra Languages (Multi-Select)"

        fun renderMultiLangBody() {
            selectorListCol.removeAllViews()
            val shares = NovaSpotifyTasteEngine.getLanguagePriorityShares(activity)
            selectorListCol.addView(TextView(activity).apply {
                text = "Pick as many extra languages as you like. Taste Engine automatically calculates priority based on what you listen to most."
                setTextColor(SP_SUB); textSize = 11.8f; setPadding(dp(2), 0, dp(2), dp(10))
            })
            if (shares.size > 1) {
                selectorListCol.addView(TextView(activity).apply {
                    text = "Live Auto-Priority: " + shares.entries.joinToString("  •  ") { "${it.key} ${it.value}%" }
                    setTextColor(SP_GREEN); textSize = 11.5f; setTypeface(null, Typeface.BOLD)
                    background = GradientDrawable().apply {
                        cornerRadius = dp(12).toFloat()
                        setColor(Color.parseColor("#1D1ED760"))
                        setStroke(dp(1), Color.parseColor("#441ED760"))
                    }
                    setPadding(dp(12), dp(8), dp(12), dp(8))
                    layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                        bottomMargin = dp(10)
                    }
                })
            }

            for (lang in NovaSpotifyTasteEngine.SUPPORTED_LANGUAGES) {
                if (lang.equals(lp.primaryLanguage, ignoreCase = true)) continue
                val isChecked = selectedSet.any { it.equals(lang, ignoreCase = true) }
                val row = LinearLayout(activity).apply {
                    orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                    background = GradientDrawable().apply {
                        cornerRadius = dp(14).toFloat()
                        setColor(if (isChecked) Color.parseColor("#241ED760") else SP_CARD)
                        setStroke(dp(1), Color.parseColor(if (isChecked) "#661ED760" else "#16FFFFFF"))
                    }
                    setPadding(dp(14), dp(11), dp(14), dp(11))
                    layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                        bottomMargin = dp(7)
                    }
                    setOnClickListener {
                        if (isChecked) selectedSet.removeAll { it.equals(lang, ignoreCase = true) }
                        else selectedSet.add(lang)
                        NovaSpotifyTasteEngine.setSecondaryLanguages(activity, selectedSet.toList())
                        renderMultiLangBody()
                    }
                }
                applySmoothSpring(row, 0.96f)
                val shareTxt = shares[lang]?.let { " • Auto $it%" } ?: ""
                row.addView(TextView(activity).apply {
                    text = "$lang$shareTxt"
                    setTextColor(if (isChecked) SP_GREEN else Color.WHITE)
                    textSize = 13.8f; setTypeface(null, if (isChecked) Typeface.BOLD else Typeface.NORMAL)
                    layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                })
                val tickCircle = FrameLayout(activity).apply {
                    layoutParams = LinearLayout.LayoutParams(dp(22), dp(22))
                    background = GradientDrawable().apply {
                        shape = GradientDrawable.OVAL
                        setColor(if (isChecked) SP_GREEN else Color.TRANSPARENT)
                        setStroke(dp(1), if (isChecked) SP_GREEN else Color.parseColor("#44FFFFFF"))
                    }
                    if (isChecked) {
                        addView(ImageView(activity).apply {
                            layoutParams = FrameLayout.LayoutParams(dp(13), dp(13), Gravity.CENTER)
                            setImageDrawable(glyph("check", Color.BLACK))
                        })
                    }
                }
                row.addView(tickCircle)
                selectorListCol.addView(row)
            }

            val doneRow = LinearLayout(activity).apply {
                orientation = LinearLayout.HORIZONTAL
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(6) }
            }
            val btnClear = TextView(activity).apply {
                text = "Clear All"; setTextColor(Color.WHITE); textSize = 12.5f; setTypeface(null, Typeface.BOLD); gravity = Gravity.CENTER
                background = GradientDrawable().apply { cornerRadius = dp(14).toFloat(); setColor(SP_CARD_2) }
                setPadding(dp(12), dp(11), dp(12), dp(11))
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp(8) }
                setOnClickListener {
                    selectedSet.clear()
                    NovaSpotifyTasteEngine.clearSecondaryLanguage(activity)
                    renderMultiLangBody()
                }
            }
            val btnApply = TextView(activity).apply {
                text = "Apply Mix"; setTextColor(Color.BLACK); textSize = 13f; setTypeface(null, Typeface.BOLD); gravity = Gravity.CENTER
                background = GradientDrawable().apply { cornerRadius = dp(14).toFloat(); setColor(SP_GREEN) }
                setPadding(dp(12), dp(11), dp(12), dp(11))
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.4f)
                setOnClickListener {
                    closeSmokedSelectorSheet()
                    loadFreshHomeFeed(reset = true, bypassCache = true)
                    renderProfileTastePage()
                }
            }
            applySmoothSpring(btnClear, 0.95f); applySmoothSpring(btnApply, 0.95f)
            doneRow.addView(btnClear); doneRow.addView(btnApply)
            selectorListCol.addView(doneRow)
        }

        renderMultiLangBody()
        selectorBackdrop.bringToFront()
        selectorBackdrop.visibility = View.VISIBLE
        selectorBackdrop.alpha = 0f
        selectorBackdrop.animate().alpha(1f).setDuration(150L).start()
        selectorSheetCard.translationY = dp(220).toFloat()
        selectorSheetCard.animate().translationY(0f).setDuration(210L).setInterpolator(DecelerateInterpolator()).start()
    }

    /**
     * Real Spotify-Style 2-Step New User Onboarding:
     * Step 1: Pick Primary Language + Extra Languages (Multi-Select)
     * Step 2: Pick 3+ Favourite Artists matched to chosen languages
     */
    private fun showSpotifyTasteOnboarding() {
        val dlg = Dialog(activity)
        dlg.requestWindowFeature(Window.FEATURE_NO_TITLE)
        dlg.setCancelable(true)

        var step = 1
        var chosenPrimary = NovaSpotifyTasteEngine.getLanguageProfile(activity).primaryLanguage
        val chosenExtras = NovaSpotifyTasteEngine.getSecondaryLanguages(activity).toMutableSet()
        val chosenArtists = LinkedHashSet<String>()

        val sheetH = (activity.resources.displayMetrics.heightPixels * 0.86f).toInt()
        val rootCard = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            background = GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                intArrayOf(Color.parseColor("#FA171C28"), Color.parseColor("#FC0B0D13"))
            ).apply {
                val r = dp(28).toFloat()
                cornerRadii = floatArrayOf(r, r, r, r, 0f, 0f, 0f, 0f)
                setStroke(dp(1), Color.parseColor("#38FFFFFF"))
            }
            setPadding(dp(18), dp(12), dp(18), dp(18))
            layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, sheetH)
        }

        rootCard.addView(View(activity).apply {
            layoutParams = LinearLayout.LayoutParams(dp(42), dp(4)).apply {
                gravity = Gravity.CENTER_HORIZONTAL; bottomMargin = dp(12)
            }
            background = GradientDrawable().apply { cornerRadius = dp(2).toFloat(); setColor(Color.parseColor("#55FFFFFF")) }
        })

        val tvStepTag = TextView(activity).apply {
            setTextColor(SP_GREEN); textSize = 10f; setTypeface(null, Typeface.BOLD); letterSpacing = 0.14f
        }
        val tvTitle = TextView(activity).apply {
            setTextColor(Color.WHITE); textSize = 21.5f; setTypeface(null, Typeface.BOLD)
            setPadding(0, dp(3), 0, dp(3))
        }
        val tvSub = TextView(activity).apply {
            setTextColor(SP_SUB); textSize = 12f
        }
        rootCard.addView(tvStepTag)
        rootCard.addView(tvTitle)
        rootCard.addView(tvSub)

        val sc = ScrollView(activity).apply {
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f).apply {
                topMargin = dp(14); bottomMargin = dp(10)
            }
            isVerticalScrollBarEnabled = false
            overScrollMode = View.OVER_SCROLL_NEVER
        }
        val bodyCol = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL }
        sc.addView(bodyCol)
        rootCard.addView(sc)

        val artistPhotoMemCache = HashMap<String, String>()
        val footerRow = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        val ivLeftBtnIcon = ImageView(activity).apply {
            layoutParams = LinearLayout.LayoutParams(dp(15), dp(15)).apply { marginEnd = dp(6) }
            setImageDrawable(glyph("back", Color.WHITE))
            visibility = View.GONE
        }
        val tvLeftBtn = TextView(activity).apply {
            setTextColor(SP_SUB); textSize = 13f; setTypeface(null, Typeface.BOLD); gravity = Gravity.CENTER
        }
        val btnLeft = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER
            background = GradientDrawable().apply { cornerRadius = dp(16).toFloat(); setColor(SP_CARD_2); setStroke(dp(1), Color.parseColor("#24FFFFFF")) }
            setPadding(dp(14), dp(12), dp(14), dp(12))
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 0.85f).apply { marginEnd = dp(8) }
            addView(ivLeftBtnIcon); addView(tvLeftBtn)
        }
        val tvRightBtn = TextView(activity).apply {
            setTextColor(Color.BLACK); textSize = 13.5f; setTypeface(null, Typeface.BOLD); gravity = Gravity.CENTER
        }
        val ivRightBtnIcon = ImageView(activity).apply {
            layoutParams = LinearLayout.LayoutParams(dp(15), dp(15)).apply { marginStart = dp(6) }
            setImageDrawable(glyph("chevron_right", Color.BLACK))
        }
        val btnRight = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER
            background = GradientDrawable().apply { cornerRadius = dp(16).toFloat(); setColor(SP_GREEN) }
            setPadding(dp(14), dp(12), dp(14), dp(12))
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.45f)
            addView(tvRightBtn); addView(ivRightBtnIcon)
        }
        applySmoothSpring(btnLeft, 0.94f); applySmoothSpring(btnRight, 0.94f)
        footerRow.addView(btnLeft); footerRow.addView(btnRight)
        rootCard.addView(footerRow)

        fun renderStep() {
            bodyCol.removeAllViews()
            if (step == 1) {
                tvStepTag.text = "STEP 1 OF 2  •  MUSIC LANGUAGES"
                tvTitle.text = "What music do you listen to?"
                tvSub.text = "Pick your main language and extra languages — Taste Engine balances them automatically."
                ivLeftBtnIcon.visibility = View.GONE
                tvLeftBtn.text = "Skip"
                tvLeftBtn.setTextColor(SP_SUB)
                tvRightBtn.text = "Next: Pick Artists"
                ivRightBtnIcon.visibility = View.VISIBLE

                bodyCol.addView(TextView(activity).apply {
                    text = "PRIMARY LANGUAGE"
                    setTextColor(SP_SUB); textSize = 10f; setTypeface(null, Typeface.BOLD); letterSpacing = 0.12f
                    setPadding(dp(2), 0, 0, dp(8))
                })
                val primGrid = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL }
                val langs = NovaSpotifyTasteEngine.SUPPORTED_LANGUAGES
                for (r in langs.indices step 2) {
                    val row = LinearLayout(activity).apply {
                        orientation = LinearLayout.HORIZONTAL
                        layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(8) }
                    }
                    for (c in 0..1) {
                        val idx = r + c
                        if (idx >= langs.size) {
                            row.addView(View(activity).apply { layoutParams = LinearLayout.LayoutParams(0, 1, 1f) })
                            continue
                        }
                        val lang = langs[idx]
                        val sel = lang.equals(chosenPrimary, ignoreCase = true)
                        val pill = LinearLayout(activity).apply {
                            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER
                            background = GradientDrawable().apply {
                                cornerRadius = dp(16).toFloat()
                                setColor(if (sel) SP_GREEN else SP_CARD)
                                if (!sel) setStroke(dp(1), Color.parseColor("#1FFFFFFF"))
                            }
                            setPadding(dp(12), dp(13), dp(12), dp(13))
                            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                                if (c == 0) marginEnd = dp(8)
                            }
                            setOnClickListener {
                                chosenPrimary = lang
                                chosenExtras.removeAll { it.equals(lang, ignoreCase = true) }
                                renderStep()
                            }
                        }
                        if (sel) {
                            pill.addView(ImageView(activity).apply {
                                layoutParams = LinearLayout.LayoutParams(dp(14), dp(14)).apply { marginEnd = dp(6) }
                                setImageDrawable(glyph("check", Color.BLACK))
                            })
                        }
                        pill.addView(TextView(activity).apply {
                            text = lang; setTextColor(if (sel) Color.BLACK else Color.WHITE)
                            textSize = 13.8f; setTypeface(null, Typeface.BOLD)
                        })
                        applySmoothSpring(pill, 0.94f)
                        row.addView(pill)
                    }
                    primGrid.addView(row)
                }
                bodyCol.addView(primGrid)

                bodyCol.addView(TextView(activity).apply {
                    text = "EXTRA LANGUAGES (OPTIONAL)"
                    setTextColor(SP_SUB); textSize = 10f; setTypeface(null, Typeface.BOLD); letterSpacing = 0.10f
                    setPadding(dp(2), dp(12), 0, dp(8))
                })
                val secLangs = langs.filterNot { it.equals(chosenPrimary, ignoreCase = true) }
                for (r in secLangs.indices step 2) {
                    val row = LinearLayout(activity).apply {
                        orientation = LinearLayout.HORIZONTAL
                        layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(8) }
                    }
                    for (c in 0..1) {
                        val idx = r + c
                        if (idx >= secLangs.size) {
                            row.addView(View(activity).apply { layoutParams = LinearLayout.LayoutParams(0, 1, 1f) })
                            continue
                        }
                        val lang = secLangs[idx]
                        val sel = chosenExtras.any { it.equals(lang, ignoreCase = true) }
                        val pill = LinearLayout(activity).apply {
                            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER
                            background = GradientDrawable().apply {
                                cornerRadius = dp(15).toFloat()
                                setColor(if (sel) Color.parseColor("#241ED760") else SP_CARD)
                                setStroke(dp(1), Color.parseColor(if (sel) "#771ED760" else "#18FFFFFF"))
                            }
                            setPadding(dp(10), dp(11), dp(10), dp(11))
                            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                                if (c == 0) marginEnd = dp(8)
                            }
                            setOnClickListener {
                                if (sel) chosenExtras.removeAll { it.equals(lang, ignoreCase = true) }
                                else chosenExtras.add(lang)
                                renderStep()
                            }
                        }
                        pill.addView(ImageView(activity).apply {
                            layoutParams = LinearLayout.LayoutParams(dp(13), dp(13)).apply { marginEnd = dp(6) }
                            setImageDrawable(glyph(if (sel) "check" else "plus", if (sel) SP_GREEN else SP_SUB))
                        })
                        pill.addView(TextView(activity).apply {
                            text = lang; setTextColor(if (sel) SP_GREEN else Color.parseColor("#CBD5E1"))
                            textSize = 12.8f; setTypeface(null, Typeface.BOLD)
                        })
                        applySmoothSpring(pill, 0.94f)
                        row.addView(pill)
                    }
                    bodyCol.addView(row)
                }

                btnLeft.setOnClickListener { dlg.dismiss() }
                btnRight.setOnClickListener {
                    step = 2
                    sc.scrollTo(0, 0)
                    renderStep()
                }
            } else {
                tvStepTag.text = "STEP 2 OF 2  •  FAVOURITE ARTISTS"
                tvTitle.text = "Pick artists you love"
                tvSub.text = "Selected: ${chosenArtists.size} • Tap big artist cards below to tune your personal mix."
                ivLeftBtnIcon.visibility = View.VISIBLE
                tvLeftBtn.text = "Back"
                tvLeftBtn.setTextColor(Color.WHITE)
                tvRightBtn.text = if (chosenArtists.isEmpty()) "Start Listening" else "Finish (${chosenArtists.size})"
                ivRightBtnIcon.visibility = View.GONE

                val activeLangs = listOf(chosenPrimary) + chosenExtras.toList()
                val pool = LinkedHashSet<String>()
                for (l in activeLangs) {
                    NovaSpotifyTasteEngine.CURATED_ONBOARDING_ARTISTS[l]?.forEach { pool.add(it) }
                }
                if (pool.size < 8) {
                    NovaSpotifyTasteEngine.CURATED_ONBOARDING_ARTISTS["Hindi"]?.forEach { pool.add(it) }
                }
                val artistList = pool.toList()

                // BIG, LUSH 2-PER-ROW ARTIST PORTRAIT CARDS WITH REAL PHOTOS!
                for (r in artistList.indices step 2) {
                    val row = LinearLayout(activity).apply {
                        orientation = LinearLayout.HORIZONTAL
                        layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(10) }
                    }
                    for (c in 0..1) {
                        val idx = r + c
                        if (idx >= artistList.size) {
                            row.addView(View(activity).apply { layoutParams = LinearLayout.LayoutParams(0, 1, 1f) })
                            continue
                        }
                        val art = artistList[idx]
                        val sel = chosenArtists.contains(art)
                        val card = FrameLayout(activity).apply {
                            background = GradientDrawable(
                                GradientDrawable.Orientation.TOP_BOTTOM,
                                if (sel) intArrayOf(Color.parseColor("#381ED760"), Color.parseColor("#F0131922"))
                                else intArrayOf(Color.parseColor("#EE191E2A"), Color.parseColor("#F211141D"))
                            ).apply {
                                cornerRadius = dp(20).toFloat()
                                setStroke(dp(if (sel) 2 else 1), if (sel) SP_GREEN else Color.parseColor("#22FFFFFF"))
                            }
                            layoutParams = LinearLayout.LayoutParams(0, dp(154), 1f).apply {
                                if (c == 0) marginEnd = dp(10)
                            }
                            setOnClickListener {
                                it.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                                if (sel) chosenArtists.remove(art) else chosenArtists.add(art)
                                renderStep()
                            }
                        }

                        val innerCol = LinearLayout(activity).apply {
                            orientation = LinearLayout.VERTICAL
                            gravity = Gravity.CENTER
                            setPadding(dp(10), dp(14), dp(10), dp(12))
                            layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
                        }

                        val avRing = FrameLayout(activity).apply {
                            layoutParams = LinearLayout.LayoutParams(dp(78), dp(78)).apply { bottomMargin = dp(10) }
                            background = GradientDrawable().apply {
                                shape = GradientDrawable.OVAL
                                setColor(SP_CARD_2)
                                setStroke(dp(2), if (sel) SP_GREEN else Color.parseColor("#33FFFFFF"))
                            }
                            setPadding(dp(3), dp(3), dp(3), dp(3))
                        }
                        val ivPortrait = ImageView(activity).apply {
                            layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
                            scaleType = ImageView.ScaleType.CENTER_CROP
                            setImageDrawable(glyph("artist", SP_SUB))
                        }
                        clipCircle(ivPortrait)
                        val cachedUrl = artistPhotoMemCache[art]
                        if (!cachedUrl.isNullOrBlank()) {
                            loadThumb(ivPortrait, cachedUrl, 180)
                        } else {
                            NovaMusicEngine.fetchArtistPhotoUrl(activity, art) { url ->
                                if (!url.isNullOrBlank() && !activity.isFinishing && !activity.isDestroyed) {
                                    artistPhotoMemCache[art] = url
                                    loadThumb(ivPortrait, url, 180)
                                }
                            }
                        }
                        avRing.addView(ivPortrait)

                        innerCol.addView(avRing)
                        innerCol.addView(TextView(activity).apply {
                            text = art
                            setTextColor(if (sel) SP_GREEN else Color.WHITE)
                            textSize = 13.8f; setTypeface(null, Typeface.BOLD); gravity = Gravity.CENTER
                            maxLines = 1; ellipsize = TextUtils.TruncateAt.END
                            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
                        })
                        innerCol.addView(TextView(activity).apply {
                            text = if (sel) "Selected" else "Artist"
                            setTextColor(if (sel) Color.parseColor("#A7F3D0") else SP_SUB)
                            textSize = 10.2f; gravity = Gravity.CENTER
                        })
                        card.addView(innerCol)

                        // Top-right selection badge
                        val checkBadge = FrameLayout(activity).apply {
                            layoutParams = FrameLayout.LayoutParams(dp(24), dp(24), Gravity.TOP or Gravity.END).apply {
                                topMargin = dp(10); marginEnd = dp(10)
                            }
                            background = GradientDrawable().apply {
                                shape = GradientDrawable.OVAL
                                setColor(if (sel) SP_GREEN else Color.parseColor("#24FFFFFF"))
                            }
                            addView(ImageView(activity).apply {
                                layoutParams = FrameLayout.LayoutParams(dp(13), dp(13), Gravity.CENTER)
                                setImageDrawable(glyph(if (sel) "check" else "plus", if (sel) Color.BLACK else Color.WHITE))
                            })
                        }
                        card.addView(checkBadge)

                        applySmoothSpring(card, 0.94f)
                        row.addView(card)
                    }
                    bodyCol.addView(row)
                }

                btnLeft.setOnClickListener {
                    step = 1
                    sc.scrollTo(0, 0)
                    renderStep()
                }
                btnRight.setOnClickListener {
                    NovaSpotifyTasteEngine.setPrimaryLanguage(activity, chosenPrimary)
                    NovaSpotifyTasteEngine.setSecondaryLanguages(activity, chosenExtras.toList())
                    for (art in chosenArtists) {
                        NovaSpotifyTasteEngine.boostCustomArtist(activity, art)
                    }
                    NovaFriendZone.schedulePresencePush()
                    refreshHomeShelvesIfNeeded(force = true)
                    loadFreshHomeFeed(reset = true, bypassCache = true)
                    dlg.dismiss()
                    Toast.makeText(activity, "Your personal NovaMusic mix is ready!", Toast.LENGTH_SHORT).show()
                }
            }
        }

        renderStep()
        dlg.setContentView(rootCard)
        dlg.window?.apply {
            setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
            setGravity(Gravity.BOTTOM)
            setLayout(WindowManager.LayoutParams.MATCH_PARENT, sheetH)
            setDimAmount(0.72f)
        }
        dlg.show()
        rootCard.translationY = dp(240).toFloat()
        rootCard.alpha = 0f
        rootCard.animate().translationY(0f).alpha(1f).setDuration(230L).setInterpolator(DecelerateInterpolator()).start()
    }

    // ================= ZERO-LAG SPOTIFY TRACK ROWS + ANIMATED GLASS 3-DOTS POPUP =================

    private fun appendSpotifyRows(
        container: LinearLayout,
        tracks: List<NovaTrack>,
        holderMap: LinkedHashMap<String, SpRowHolder>,
        contextQueue: List<NovaTrack>,
        fromSearch: Boolean,
        insidePlaylistId: String? = null,
        isAiResult: Boolean = false,
        aiTrackIds: Set<String> = emptySet(),
        contextType: String = "FEED"
    ) {
        if (tracks.isEmpty()) return
        // Frame-budget chunking: inflate first 8 rows immediately, stream rest in 6-row slices (0% frame drops!)
        val firstSlice = if (tracks.size > 8) tracks.subList(0, 8) else tracks
        appendSpotifyRowsImmediate(container, firstSlice, holderMap, contextQueue, fromSearch, insidePlaylistId, isAiResult, aiTrackIds, contextType)
        if (tracks.size > 8) {
            val rest = tracks.subList(8, tracks.size).toList()
            var offset = 0
            val chunkRunner = object : Runnable {
                override fun run() {
                    if (activity.isFinishing || activity.isDestroyed || offset >= rest.size) return
                    val end = minOf(offset + 6, rest.size)
                    appendSpotifyRowsImmediate(container, rest.subList(offset, end), holderMap, contextQueue, fromSearch, insidePlaylistId, isAiResult, aiTrackIds, contextType)
                    offset = end
                    if (offset < rest.size) mainHandler.post(this)
                }
            }
            mainHandler.post(chunkRunner)
        }
    }

    private fun appendSpotifyRowsImmediate(
        container: LinearLayout,
        tracks: List<NovaTrack>,
        holderMap: LinkedHashMap<String, SpRowHolder>,
        contextQueue: List<NovaTrack>,
        fromSearch: Boolean,
        insidePlaylistId: String? = null,
        isAiResult: Boolean = false,
        aiTrackIds: Set<String> = emptySet(),
        contextType: String = "FEED"
    ) {
        val activeId = NovaMusicEngine.currentTrack?.id
        for (track in tracks) {
            val isNow = track.id == activeId
            val isAiPick = isAiResult || aiTrackIds.contains(track.id)
            val rowBg = GradientDrawable().apply {
                cornerRadius = dp(14).toFloat()
                setColor(
                    when {
                        isNow -> Color.parseColor("#1D1ED760")
                        isAiPick -> AI_CARD_BG
                        else -> Color.parseColor("#12141B")
                    }
                )
                setStroke(
                    dp(1),
                    when {
                        isAiPick -> Color.TRANSPARENT
                        isNow -> Color.parseColor("#441ED760")
                        else -> Color.parseColor("#12FFFFFF")
                    }
                )
            }
            val row: LinearLayout = if (isAiPick) {
                GoldenSweepCardLayout(activity, cornerRadiusPx = dp(14).toFloat(), playInitialSweep = true).apply {
                    tag = NOVA_WAVE_ROW_TAG
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    background = rowBg
                    setPadding(dp(8), dp(8), dp(6), dp(8))
                    layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                        bottomMargin = dp(7)
                    }
                    setOnClickListener {
                        val nowTap = System.currentTimeMillis()
                        if (lastSongRowTapId == track.id && (nowTap - lastSongRowTapMs) < 380L) return@setOnClickListener
                        lastSongRowTapId = track.id
                        lastSongRowTapMs = nowTap
                        if (fromSearch) NovaSpotifyTasteEngine.addSearchSongHistory(activity, track)
                        if (NovaMusicEngine.currentTrack?.id == track.id) {
                            NovaMusicEngine.togglePlayPause(activity)
                        } else if (fromSearch) {
                            NovaSpotifyTasteEngine.playSearchTrackWithYtRadio(activity, track)
                        } else {
                            NovaSpotifyTasteEngine.playTrackWithSmartQueue(activity, track, contextQueue, contextType = contextType)
                        }
                    }
                }
            } else {
                LinearLayout(activity).apply {
                    tag = NOVA_WAVE_ROW_TAG
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    background = rowBg
                    setPadding(dp(8), dp(7), dp(6), dp(7))
                    layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                        bottomMargin = dp(6)
                    }
                    setOnClickListener {
                        val nowTap = System.currentTimeMillis()
                        if (lastSongRowTapId == track.id && (nowTap - lastSongRowTapMs) < 380L) return@setOnClickListener
                        lastSongRowTapId = track.id
                        lastSongRowTapMs = nowTap
                        if (fromSearch) NovaSpotifyTasteEngine.addSearchSongHistory(activity, track)
                        if (NovaMusicEngine.currentTrack?.id == track.id) {
                            NovaMusicEngine.togglePlayPause(activity)
                        } else if (fromSearch) {
                            NovaSpotifyTasteEngine.playSearchTrackWithYtRadio(activity, track)
                        } else {
                            NovaSpotifyTasteEngine.playTrackWithSmartQueue(activity, track, contextQueue, contextType = contextType)
                        }
                    }
                }
            }

            val iv = ImageView(activity).apply {
                layoutParams = LinearLayout.LayoutParams(dp(48), dp(48)).apply { marginEnd = dp(11) }
                scaleType = ImageView.ScaleType.CENTER_CROP
            }
            loadTrackThumb(iv, track, 96, cornerDp = 9)

            val tCol = LinearLayout(activity).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                    marginEnd = dp(6)
                }
            }
            val titleRow = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
            val eqBars = NovaMotionEngine.LiveEqBarsView(activity, SP_GREEN).apply {
                layoutParams = LinearLayout.LayoutParams(dp(13), dp(12)).apply { marginEnd = dp(6) }
                isPlayingLive = isNow && NovaMusicEngine.isPlaying
                visibility = if (isNow) View.VISIBLE else View.GONE
            }
            val tvTitle = TextView(activity).apply {
                text = track.title
                setTextColor(if (isNow) SP_GREEN else Color.WHITE)
                textSize = 13.8f
                setTypeface(null, Typeface.BOLD)
                maxLines = 1
                ellipsize = TextUtils.TruncateAt.END
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            }
            titleRow.addView(eqBars)
            titleRow.addView(tvTitle)

            val lang = NovaSpotifyTasteEngine.detectLanguage(track.title, track.artist)
            val tagStr = if (lang != "UNKNOWN") " • $lang" else ""
            val rowMeta = NovaMusicEngine.getTrackRichMeta(track.id)
            val rowPlays = rowMeta?.playCount ?: 0L
            val rowLikes = NovaMusicEngine.getTrackEffectiveLikeCount(activity, track.id)
            val statsBits = ArrayList<String>(2)
            if (rowPlays > 0L) statsBits.add("\u25B6 ${NovaMusicEngine.formatCompactMetric(rowPlays)}")
            if (rowLikes > 0L) statsBits.add("\u2665 ${NovaMusicEngine.formatCompactMetric(rowLikes)}")
            val statsStr = if (statsBits.isNotEmpty()) "  •  ${statsBits.joinToString("  ")}" else ""
            tCol.addView(titleRow)
            tCol.addView(TextView(activity).apply {
                text = "${track.artist}$tagStr$statsStr"
                setTextColor(SP_SUB)
                textSize = 11.1f
                maxLines = 1
                ellipsize = TextUtils.TruncateAt.END
                setPadding(0, dp(2), 0, 0)
            })

            val btnAddQ = FrameLayout(activity).apply {
                layoutParams = LinearLayout.LayoutParams(dp(32), dp(32)).apply { marginEnd = dp(4) }
                background = sharedRowPlusBg.constantState?.newDrawable()?.mutate() ?: sharedRowPlusBg
                addView(ImageView(activity).apply {
                    layoutParams = FrameLayout.LayoutParams(dp(15), dp(15), Gravity.CENTER)
                    setImageDrawable(glyph(if (track.isLocal) "plus" else "share", if (track.isLocal) Color.parseColor("#E4E4E7") else AI_GOLD_TEXT))
                })
                setOnClickListener {
                    if (!track.isLocal) {
                        NovaLiveHub.openQuickSongShareSheet(
                            activity = activity,
                            track = track,
                            onPlaySong = { picked -> NovaSpotifyTasteEngine.playSearchTrackWithYtRadio(activity, picked) },
                            onOpenPlaylist = { pl -> openPlaylistDetailsSheet(pl) }
                        )
                    } else {
                        val pos = NovaSpotifyTasteEngine.addToQueue(track)
                        NovaMotionEngine.flyCardToQueue(row, if (::miniBar.isInitialized) miniBar else null, SP_GREEN)
                        NovaMotionEngine.showGlassToast(
                            activity = activity,
                            message = "Queued #$pos • ${track.title}",
                            accentColor = SP_GREEN,
                            bottomClearanceDp = if (::miniBar.isInitialized && miniBar.visibility == View.VISIBLE) 176 else 112,
                            undoLabel = "View",
                            onUndo = { showEditableQueueSheet() }
                        )
                    }
                }
            }

            val btnMore = FrameLayout(activity).apply {
                layoutParams = LinearLayout.LayoutParams(dp(32), dp(32))
                background = sharedRowMoreBg.constantState?.newDrawable()?.mutate() ?: sharedRowMoreBg
                addView(ImageView(activity).apply {
                    layoutParams = FrameLayout.LayoutParams(dp(17), dp(17), Gravity.CENTER)
                    setImageDrawable(glyph("more", SP_SUB))
                })
                setOnClickListener { anchor ->
                    showAnchoredGlassMenu(anchor, track, insidePlaylistId)
                }
            }

            applySmoothSpring(btnAddQ, 0.85f)
            applySmoothSpring(btnMore, 0.85f)
            row.addView(iv)
            row.addView(tCol)
            if (isAiPick) {
                // Flagship Champagne-Gold Obsidian Micro-Emblem Pill [✦ AI] — crisp 4-point star + bold AI, zero boxy clutter!
                val aiRightBadge = LinearLayout(activity).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER
                    layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(26)).apply {
                        marginEnd = dp(6)
                    }
                    background = GradientDrawable(
                        GradientDrawable.Orientation.TOP_BOTTOM,
                        intArrayOf(Color.parseColor("#332914"), Color.parseColor("#18130A"))
                    ).apply {
                        cornerRadius = dp(13).toFloat()
                        setStroke(dp(1), Color.parseColor("#C8D4AF37"))
                    }
                    setPadding(dp(8), 0, dp(9), 0)
                    addView(ImageView(activity).apply {
                        layoutParams = LinearLayout.LayoutParams(dp(12), dp(12)).apply { marginEnd = dp(4) }
                        setImageDrawable(glyph("ai_sparkle", Color.parseColor("#F5D67B")))
                    })
                    addView(TextView(activity).apply {
                        text = "AI"
                        setTextColor(Color.parseColor("#FEF08A"))
                        textSize = 10.2f
                        setTypeface(null, Typeface.BOLD)
                        letterSpacing = 0.07f
                        includeFontPadding = false
                    })
                    setOnClickListener {
                        it.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                        openAiInfoSheet()
                    }
                }
                applySmoothSpring(aiRightBadge, 0.88f)
                row.addView(aiRightBadge)
            }
            row.addView(btnAddQ)
            row.addView(btnMore)
            attachUniversalSwipeToQueue(row, track)
            container.addView(row)

            holderMap[track.id] = SpRowHolder(track.id, tvTitle, eqBars, rowBg, row, isAiPick)
        }
    }

    private fun patchRowsDelta(
        map: LinkedHashMap<String, SpRowHolder>,
        prevId: String?,
        activeId: String?,
        engPlaying: Boolean
    ) {
        if (prevId != null && prevId != activeId) {
            map[prevId]?.let { h ->
                h.titleTv.setTextColor(Color.WHITE)
                h.eqBars.visibility = View.GONE
                h.eqBars.isPlayingLive = false
                h.rowBg.setColor(if (h.isAiPick) AI_CARD_BG else Color.parseColor("#12141B"))
                h.rowBg.setStroke(dp(1), if (h.isAiPick) Color.TRANSPARENT else Color.parseColor("#12FFFFFF"))
            }
        }
        if (activeId != null) {
            map[activeId]?.let { h ->
                h.titleTv.setTextColor(SP_GREEN)
                h.eqBars.visibility = View.VISIBLE
                h.eqBars.isPlayingLive = engPlaying
                h.rowBg.setColor(Color.parseColor("#1D1ED760"))
                h.rowBg.setStroke(dp(1), if (h.isAiPick) Color.TRANSPARENT else Color.parseColor("#441ED760"))
            }
        }
    }

    // ================= VVIP SLIDE-UP SMOKED-GLASS ARTIST INFO SHEET =================

    private fun buildArtistInfoSheet() {
        artistBackdrop = FrameLayout(activity).apply {
            layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
            setBackgroundColor(Color.parseColor("#9E000000"))
            visibility = View.GONE
            isClickable = true
            isFocusable = true
            setOnClickListener { closeArtistInfoSheet() }
        }
        artistSheetCard = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            background = GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                intArrayOf(Color.parseColor("#F51A1E2A"), Color.parseColor("#F90E1017"))
            ).apply {
                val r = dp(28).toFloat()
                cornerRadii = floatArrayOf(r, r, r, r, 0f, 0f, 0f, 0f)
                setStroke(dp(1), Color.parseColor("#3EFFFFFF"))
            }
            setPadding(dp(18), dp(12), dp(18), dp(20))
            isClickable = true
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                (activity.resources.displayMetrics.heightPixels * 0.80f).toInt(),
                Gravity.BOTTOM
            )
        }
        artistSheetCard.addView(View(activity).apply {
            layoutParams = LinearLayout.LayoutParams(dp(42), dp(4)).apply { gravity = Gravity.CENTER_HORIZONTAL; bottomMargin = dp(12) }
            background = GradientDrawable().apply { cornerRadius = dp(2).toFloat(); setColor(Color.parseColor("#44FFFFFF")) }
        })
        val scroll = TactileWaveScrollView(activity).apply {
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f)
            isVerticalScrollBarEnabled = false
            overScrollMode = View.OVER_SCROLL_NEVER
        }
        artistSheetBody = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL; setPadding(0, 0, 0, dp(20)) }
        scroll.addView(artistSheetBody)
        artistSheetCard.addView(scroll)
        artistBackdrop.addView(artistSheetCard)
    }

    private fun openArtistInfoSheet(rawArtist: String) {
        val mainArtist = rawArtist.split(",", "&", "feat.", "ft.").firstOrNull()?.trim().orEmpty().ifBlank { rawArtist }
        artistSheetBody.removeAllViews()

        val loadHead = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        loadHead.addView(TextView(activity).apply {
            text = mainArtist; setTextColor(Color.WHITE); textSize = 20f; setTypeface(null, Typeface.BOLD)
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        })
        val btnCloseL = FrameLayout(activity).apply {
            layoutParams = LinearLayout.LayoutParams(dp(32), dp(32))
            background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(SP_CARD_2) }
            addView(ImageView(activity).apply {
                layoutParams = FrameLayout.LayoutParams(dp(14), dp(14), Gravity.CENTER)
                setImageDrawable(glyph("close", Color.WHITE))
            })
            setOnClickListener { closeArtistInfoSheet() }
        }
        loadHead.addView(btnCloseL)
        artistSheetBody.addView(loadHead)
        artistSheetBody.addView(
            buildSpiralLoadingScreen(
                titleText = "Loading $mainArtist",
                subtitleText = "Fetching profile, top hits & albums...",
                skeletonCount = 5,
                accentColor = SP_GREEN
            )
        )

        artistBackdrop.bringToFront()
        artistBackdrop.visibility = View.VISIBLE
        artistBackdrop.alpha = 0f
        artistBackdrop.animate().alpha(1f).setDuration(165L).start()
        artistSheetCard.translationY = dp(280).toFloat()
        artistSheetCard.animate().translationY(0f).setDuration(235L).setInterpolator(DecelerateInterpolator()).start()

        NovaMusicEngine.fetchArtistInfo(activity, mainArtist) { info ->
            if (artistBackdrop.visibility != View.VISIBLE) return@fetchArtistInfo
            renderArtistInfoContent(info)
        }
    }

    private fun renderArtistInfoContent(info: NovaArtistInfo) {
        artistSheetBody.removeAllViews()

        val hero = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        val avRing = FrameLayout(activity).apply {
            layoutParams = LinearLayout.LayoutParams(dp(72), dp(72)).apply { marginEnd = dp(14) }
            background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(SP_CARD_2); setStroke(dp(2), SP_GREEN) }
            setPadding(dp(3), dp(3), dp(3), dp(3))
        }
        val ivArt = ImageView(activity).apply {
            layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
            scaleType = ImageView.ScaleType.CENTER_CROP
        }
        clipCircle(ivArt)
        loadThumb(ivArt, info.imageUrl, 180)
        avRing.addView(ivArt)

        val meta = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL; layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp(8) }
        }
        meta.addView(TextView(activity).apply {
            text = info.name; setTextColor(Color.WHITE); textSize = 20f; setTypeface(null, Typeface.BOLD)
            maxLines = 2; ellipsize = TextUtils.TruncateAt.END
        })
        meta.addView(TextView(activity).apply {
            text = info.followerCount; setTextColor(SP_GREEN); textSize = 11.8f; setTypeface(null, Typeface.BOLD)
            setPadding(0, dp(3), 0, 0)
        })
        if (info.bio.isNotBlank()) {
            meta.addView(TextView(activity).apply {
                text = info.bio; setTextColor(SP_SUB); textSize = 11.2f; maxLines = 2; ellipsize = TextUtils.TruncateAt.END
                setPadding(0, dp(3), 0, 0)
            })
        }

        val btnClose = FrameLayout(activity).apply {
            layoutParams = LinearLayout.LayoutParams(dp(32), dp(32))
            background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(SP_CARD_2) }
            addView(ImageView(activity).apply {
                layoutParams = FrameLayout.LayoutParams(dp(14), dp(14), Gravity.CENTER)
                setImageDrawable(glyph("close", Color.WHITE))
            })
            setOnClickListener { closeArtistInfoSheet() }
        }
        hero.addView(avRing); hero.addView(meta); hero.addView(btnClose)
        artistSheetBody.addView(hero)

        val actRow = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(14) }
        }
        val btnPlayTop = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER
            background = GradientDrawable().apply { cornerRadius = dp(16).toFloat(); setColor(SP_GREEN) }
            setPadding(dp(14), dp(10), dp(14), dp(10))
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp(8) }
            addView(ImageView(activity).apply {
                layoutParams = LinearLayout.LayoutParams(dp(14), dp(14)).apply { marginEnd = dp(6) }
                setImageResource(R.drawable.ic_play); setColorFilter(Color.BLACK)
            })
            addView(TextView(activity).apply { text = "Play Top Hits"; setTextColor(Color.BLACK); textSize = 12.8f; setTypeface(null, Typeface.BOLD) })
            setOnClickListener {
                if (info.topSongs.isNotEmpty()) {
                    NovaSpotifyTasteEngine.playTrackWithSmartQueue(activity, info.topSongs.first(), info.topSongs)
                }
            }
        }
        val btnBoost = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER
            background = GradientDrawable().apply { cornerRadius = dp(16).toFloat(); setColor(SP_CARD_2); setStroke(dp(1), Color.parseColor("#381ED760")) }
            setPadding(dp(12), dp(10), dp(12), dp(10))
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            addView(ImageView(activity).apply {
                layoutParams = LinearLayout.LayoutParams(dp(14), dp(14)).apply { marginEnd = dp(6) }
                setImageDrawable(glyph("plus", SP_GREEN))
            })
            addView(TextView(activity).apply { text = "Boost Artist"; setTextColor(SP_GREEN); textSize = 12.5f; setTypeface(null, Typeface.BOLD) })
            setOnClickListener {
                NovaSpotifyTasteEngine.boostCustomArtist(activity, info.name)
                NovaFriendZone.schedulePresencePush()
                Toast.makeText(activity, "Boosted ${info.name} in your Taste!", Toast.LENGTH_SHORT).show()
            }
        }
        applySmoothSpring(btnPlayTop, 0.94f); applySmoothSpring(btnBoost, 0.94f)
        actRow.addView(btnPlayTop); actRow.addView(btnBoost)
        artistSheetBody.addView(actRow)

        if (info.topSongs.isNotEmpty()) {
            artistSheetBody.addView(TextView(activity).apply {
                text = "POPULAR SONGS"
                setTextColor(SP_SUB); textSize = 10.5f; setTypeface(null, Typeface.BOLD); letterSpacing = 0.12f
                setPadding(dp(2), dp(18), 0, dp(8))
            })
            val artistSongsCol = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL }
            artistSheetBody.addView(artistSongsCol)
            val allArtistSongs = info.topSongs.toMutableList()
            val tempHolders = LinkedHashMap<String, SpRowHolder>()
            appendSpotifyRows(artistSongsCol, allArtistSongs.take(8), tempHolders, allArtistSongs, fromSearch = false)

            if (info.id.isNotBlank()) {
                var artistPage = 1
                var artistLoadingMore = false
                val btnMoreArtistSongs = TextView(activity).apply {
                    text = "Load More ${info.name} Songs"
                    setTextColor(SP_GREEN); textSize = 12f; setTypeface(null, Typeface.BOLD); gravity = Gravity.CENTER
                    background = GradientDrawable().apply {
                        cornerRadius = dp(16).toFloat()
                        setColor(Color.parseColor("#1D1ED760"))
                        setStroke(dp(1), Color.parseColor("#441ED760"))
                    }
                    setPadding(dp(12), dp(9), dp(12), dp(9))
                    layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                        topMargin = dp(8)
                    }
                    setOnClickListener { btn ->
                        if (artistLoadingMore) return@setOnClickListener
                        artistLoadingMore = true
                        (btn as TextView).text = "Loading..."
                        val pgNow = artistPage++
                        NovaMusicEngine.fetchArtistMoreSongs(activity, info.id, pgNow) { more ->
                            artistLoadingMore = false
                            val seen = allArtistSongs.map { it.id }.toHashSet()
                            val fresh = more.filter { seen.add(it.id) }
                            if (fresh.isNotEmpty()) {
                                allArtistSongs.addAll(fresh)
                                appendSpotifyRows(artistSongsCol, fresh, tempHolders, allArtistSongs, fromSearch = false)
                                btn.text = "Load More ${info.name} Songs"
                            } else {
                                btn.visibility = View.GONE
                            }
                        }
                    }
                }
                applySmoothSpring(btnMoreArtistSongs, 0.95f)
                artistSheetBody.addView(btnMoreArtistSongs)
            }
        }

        if (info.topAlbums.isNotEmpty()) {
            artistSheetBody.addView(TextView(activity).apply {
                text = "ALBUMS"
                setTextColor(SP_SUB); textSize = 10.5f; setTypeface(null, Typeface.BOLD); letterSpacing = 0.12f
                setPadding(dp(2), dp(16), 0, dp(8))
            })
            val albRow = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL }
            for (alb in info.topAlbums) {
                val card = buildStackedAlbumCard(alb, cardWidthDp = 126)
                card.setOnClickListener {
                    closeArtistInfoSheet()
                    openAlbumDetail(alb)
                }
                albRow.addView(card)
            }
            artistSheetBody.addView(HorizontalScrollView(activity).apply {
                isHorizontalScrollBarEnabled = false; overScrollMode = View.OVER_SCROLL_NEVER; addView(albRow)
            })
        }
    }

    private fun closeArtistInfoSheet() {
        if (artistBackdrop.visibility != View.VISIBLE) return
        artistSheetCard.animate().translationY(dp(280).toFloat()).setDuration(165L).start()
        artistBackdrop.animate().alpha(0f).setDuration(170L).withEndAction {
            artistBackdrop.visibility = View.GONE
            artistSheetCard.translationY = 0f
        }.start()
    }
    // ================= SMOOTH 60FPS DRAGGABLE UP/DOWN BOTTOM SHEET HELPER (0% LAG!) =================

    @SuppressLint("ClickableViewAccessibility")
    private fun attachDraggableBottomSheet(
        sheetCard: View,
        dragZone: View,
        maxUpLiftDp: Int = 56,
        onDismiss: () -> Unit
    ) {
        var downRawY = 0f
        var startTransY = 0f
        var downMs = 0L
        var dragging = false
        val slop = android.view.ViewConfiguration.get(activity).scaledTouchSlop
        val maxUpPx = -dp(maxUpLiftDp).toFloat()
        val dismissPx = dp(92).toFloat()

        dragZone.setOnTouchListener { _, ev ->
            when (ev.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    downRawY = ev.rawY
                    startTransY = sheetCard.translationY
                    downMs = System.currentTimeMillis()
                    dragging = false
                    sheetCard.animate().cancel()
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dy = ev.rawY - downRawY
                    if (!dragging && kotlin.math.abs(dy) > slop * 0.6f) {
                        dragging = true
                    }
                    if (dragging) {
                        val rawNext = startTransY + dy
                        sheetCard.translationY = if (rawNext < 0f) {
                            // Smooth rubber-band upward lift
                            (rawNext * 0.42f).coerceAtLeast(maxUpPx)
                        } else {
                            rawNext
                        }
                    }
                    true
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    val dy = ev.rawY - downRawY
                    val dt = (System.currentTimeMillis() - downMs).coerceAtLeast(1L)
                    val curY = sheetCard.translationY
                    val fastDown = dy > dp(46) && dt < 240L
                    if (curY > dismissPx || fastDown) {
                        onDismiss()
                    } else if (curY < -dp(26)) {
                        // Gentle elevated snap-up position (user can pull up or slide back down!)
                        sheetCard.animate()
                            .translationY(-dp(28).toFloat())
                            .setDuration(210L)
                            .setInterpolator(DecelerateInterpolator())
                            .start()
                    } else {
                        sheetCard.animate()
                            .translationY(0f)
                            .setDuration(220L)
                            .setInterpolator(OvershootInterpolator(1.1f))
                            .start()
                    }
                    true
                }
                else -> false
            }
        }
    }

    // ================= DRAGGABLE "ABOUT AI SEARCH" SHEET (OPENED FROM TOP-RIGHT [✦ AI] BUTTON) =================

    private fun buildAiInfoSheet() {
        aiInfoBackdrop = FrameLayout(activity).apply {
            layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
            setBackgroundColor(Color.parseColor("#B0000000"))
            visibility = View.GONE
            isClickable = true
            isFocusable = true
            setOnClickListener { closeAiInfoSheet() }
        }

        aiInfoSheetCard = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            background = GradientDrawable().apply {
                val r = dp(26).toFloat()
                cornerRadii = floatArrayOf(r, r, r, r, 0f, 0f, 0f, 0f)
                setColor(AI_CARD_BG)
                setStroke(dp(1), AI_GOLD)
            }
            setPadding(dp(18), dp(10), dp(18), dp(24))
            isClickable = true
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.BOTTOM
            )
        }

        val dragTopZone = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        }
        dragTopZone.addView(View(activity).apply {
            layoutParams = LinearLayout.LayoutParams(dp(44), dp(4)).apply {
                gravity = Gravity.CENTER_HORIZONTAL; topMargin = dp(2); bottomMargin = dp(12)
            }
            background = GradientDrawable().apply { cornerRadius = dp(2).toFloat(); setColor(Color.parseColor("#66D4AF37")) }
        })

        val headRow = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = dp(12)
            }
        }
        headRow.addView(FrameLayout(activity).apply {
            layoutParams = LinearLayout.LayoutParams(dp(34), dp(34)).apply { marginEnd = dp(10) }
            background = GradientDrawable().apply {
                cornerRadius = dp(10).toFloat()
                setColor(Color.parseColor("#1AFFFFFF"))
                setStroke(dp(1), AI_GOLD)
            }
            addView(ImageView(activity).apply {
                layoutParams = FrameLayout.LayoutParams(dp(16), dp(16), Gravity.CENTER)
                setImageDrawable(glyph("ai_sparkle", AI_GOLD))
            })
        })
        val titleCol = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        titleCol.addView(TextView(activity).apply {
            text = "NovaPulse AI Search"
            setTextColor(Color.WHITE); textSize = 17.5f; setTypeface(null, Typeface.BOLD)
        })
        titleCol.addView(TextView(activity).apply {
            text = "Live Web Verified  •  Lyrics to Exact Song"
            setTextColor(AI_GOLD_TEXT); textSize = 11f; setTypeface(null, Typeface.BOLD)
        })
        val btnCloseAi = FrameLayout(activity).apply {
            layoutParams = LinearLayout.LayoutParams(dp(32), dp(32))
            background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(SP_CARD_2) }
            addView(ImageView(activity).apply {
                layoutParams = FrameLayout.LayoutParams(dp(13), dp(13), Gravity.CENTER)
                setImageDrawable(glyph("close", Color.WHITE))
            })
            setOnClickListener { closeAiInfoSheet() }
        }
        applySmoothSpring(btnCloseAi, 0.88f)
        headRow.addView(titleCol)
        headRow.addView(btnCloseAi)
        dragTopZone.addView(headRow)
        aiInfoSheetCard.addView(dragTopZone)

        val infoPoints = listOf(
            "1. Lyrics se Exact Gaana (5+ Words)" to "Gaane ki koi bhi line (mukhda ya beech ka antara) Hinglish me likho — AI live web aur lyrics verify karke asli official song sabse upar pin karta hai.",
            "2. Hinglish = 100% Best Accuracy" to "Devanagari ke bajay Hinglish (jaise: Rang jaaun jo main haath lagaun) me search karne par sabse tez aur bilkul exact match milta hai.",
            "3. Zero Fake Songs Guarantee" to "Agar AI ne gaana pehchan liya aur wo server par available nahi hai, toh koi galat alternative gaana nahi dikhaya jaata.",
            "4. Smart Voice Search (Mic)" to "Mic daba kar koi bhi lyric line bolo — voice apne aap Hinglish me convert hokar AI Search chalata hai."
        )
        for ((pTitle, pDesc) in infoPoints) {
            val itemCard = LinearLayout(activity).apply {
                orientation = LinearLayout.VERTICAL
                background = GradientDrawable().apply {
                    cornerRadius = dp(13).toFloat()
                    setColor(Color.parseColor("#161A26"))
                    setStroke(dp(1), Color.parseColor("#33D4AF37"))
                }
                setPadding(dp(13), dp(10), dp(13), dp(10))
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                    bottomMargin = dp(8)
                }
            }
            itemCard.addView(TextView(activity).apply {
                text = pTitle
                setTextColor(AI_GOLD_TEXT); textSize = 12.6f; setTypeface(null, Typeface.BOLD)
            })
            itemCard.addView(TextView(activity).apply {
                text = pDesc
                setTextColor(Color.parseColor("#CBD5E1")); textSize = 11.4f
                setLineSpacing(dp(2).toFloat(), 1.15f)
                setPadding(0, dp(3), 0, 0)
            })
            aiInfoSheetCard.addView(itemCard)
        }

        val btnTryExample = TextView(activity).apply {
            text = "Try Example Hinglish Lyrics"
            setTextColor(Color.parseColor("#0B0C10")); textSize = 13f; setTypeface(null, Typeface.BOLD); gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                cornerRadius = dp(14).toFloat()
                setColor(AI_GOLD)
            }
            setPadding(dp(14), dp(11), dp(14), dp(11))
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                topMargin = dp(4)
            }
            setOnClickListener {
                closeAiInfoSheet()
                val demoLine = "Dil mera dekho na meri haisiyat pucho"
                etSearch.setText(demoLine)
                etSearch.setSelection(demoLine.length)
                runSpotifySearch(demoLine)
            }
        }
        applySmoothSpring(btnTryExample, 0.95f)
        aiInfoSheetCard.addView(btnTryExample)

        attachDraggableBottomSheet(aiInfoSheetCard, dragTopZone, maxUpLiftDp = 52) {
            closeAiInfoSheet()
        }
        aiInfoBackdrop.addView(aiInfoSheetCard)
    }

    private fun openAiInfoSheet() {
        aiInfoBackdrop.bringToFront()
        aiInfoBackdrop.visibility = View.VISIBLE
        aiInfoBackdrop.alpha = 0f
        aiInfoBackdrop.animate().alpha(1f).setDuration(150L).start()
        aiInfoSheetCard.translationY = dp(260).toFloat()
        aiInfoSheetCard.animate().translationY(0f).setDuration(220L).setInterpolator(DecelerateInterpolator()).start()
    }

    private fun closeAiInfoSheet() {
        if (!::aiInfoBackdrop.isInitialized || aiInfoBackdrop.visibility != View.VISIBLE) return
        aiInfoSheetCard.animate().translationY(dp(260).toFloat()).setDuration(155L).start()
        aiInfoBackdrop.animate().alpha(0f).setDuration(160L).withEndAction {
            aiInfoBackdrop.visibility = View.GONE
            aiInfoSheetCard.translationY = 0f
        }.start()
    }

    // ================= FLAGSHIP NOVAPULSE DRAGGABLE HINGLISH VOICE & LYRICS MIC SHEET =================

    private fun ensureHinglishVoiceText(raw: String): String {
        val clean = raw.trim()
        if (clean.isEmpty()) return ""
        return if (clean.any { it in '\u0900'..'\u097F' }) {
            NovaMusicEngine.transliterateDevanagariToLatin(clean).ifBlank { clean }
        } else clean
    }

    private fun buildVoiceSearchSheet() {
        voiceBackdrop = FrameLayout(activity).apply {
            layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
            setBackgroundColor(Color.parseColor("#B0000000"))
            visibility = View.GONE
            isClickable = true
            isFocusable = true
            setOnClickListener { closeVoiceSearchSheet() }
        }

        voiceSheetCard = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            background = GradientDrawable().apply {
                val r = dp(26).toFloat()
                cornerRadii = floatArrayOf(r, r, r, r, 0f, 0f, 0f, 0f)
                setColor(AI_CARD_BG)
                setStroke(dp(1), AI_GOLD)
            }
            setPadding(dp(20), dp(10), dp(20), dp(26))
            isClickable = true
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.BOTTOM
            )
        }

        val voiceDragZone = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        }
        voiceDragZone.addView(View(activity).apply {
            layoutParams = LinearLayout.LayoutParams(dp(44), dp(4)).apply {
                gravity = Gravity.CENTER_HORIZONTAL; topMargin = dp(2); bottomMargin = dp(12)
            }
            background = GradientDrawable().apply { cornerRadius = dp(2).toFloat(); setColor(Color.parseColor("#66D4AF37")) }
        })

        val head = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        }
        tvVoiceStatusPill = TextView(activity).apply {
            text = "LISTENING"
            setTextColor(AI_GOLD_TEXT); textSize = 10f; setTypeface(null, Typeface.BOLD); letterSpacing = 0.14f
            background = GradientDrawable().apply {
                cornerRadius = dp(12).toFloat()
                setColor(Color.parseColor("#1AFFFFFF"))
                setStroke(dp(1), AI_GOLD)
            }
            setPadding(dp(11), dp(5), dp(11), dp(5))
        }
        val btnCloseV = FrameLayout(activity).apply {
            layoutParams = LinearLayout.LayoutParams(dp(34), dp(34))
            background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(SP_CARD_2); setStroke(dp(1), Color.parseColor("#24FFFFFF")) }
            addView(ImageView(activity).apply {
                layoutParams = FrameLayout.LayoutParams(dp(14), dp(14), Gravity.CENTER)
                setImageDrawable(glyph("close", Color.WHITE))
            })
            setOnClickListener { closeVoiceSearchSheet() }
        }
        applySmoothSpring(btnCloseV, 0.88f)
        head.addView(tvVoiceStatusPill)
        head.addView(View(activity).apply { layoutParams = LinearLayout.LayoutParams(0, 1, 1f) })
        head.addView(btnCloseV)
        voiceDragZone.addView(head)

        voiceDragZone.addView(TextView(activity).apply {
            text = "Hinglish Voice Search"
            setTextColor(Color.WHITE); textSize = 19.5f; setTypeface(null, Typeface.BOLD); gravity = Gravity.CENTER
            setPadding(0, dp(12), 0, dp(3))
        })
        voiceSheetCard.addView(voiceDragZone)

        tvVoiceTranscript = TextView(activity).apply {
            text = "Say a song name, singer, or any lyric line..."
            setTextColor(SP_SUB); textSize = 13.8f; gravity = Gravity.CENTER
            maxLines = 3; ellipsize = TextUtils.TruncateAt.END
            setLineSpacing(dp(3).toFloat(), 1.12f)
            setPadding(dp(10), dp(6), dp(10), dp(14))
        }
        voiceSheetCard.addView(tvVoiceTranscript)

        voiceWaveView = NovaVoiceWaveView(activity, AI_GOLD).apply {
            layoutParams = LinearLayout.LayoutParams(dp(176), dp(40)).apply { bottomMargin = dp(16) }
        }
        voiceSheetCard.addView(voiceWaveView)

        ivVoiceOrbIcon = ImageView(activity).apply {
            layoutParams = FrameLayout.LayoutParams(dp(28), dp(28), Gravity.CENTER)
            setImageDrawable(glyph("mic", Color.parseColor("#0B0C10")))
        }
        voiceOrbBtn = FrameLayout(activity).apply {
            layoutParams = LinearLayout.LayoutParams(dp(68), dp(68)).apply { bottomMargin = dp(16) }
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(AI_GOLD)
                setStroke(dp(2), Color.parseColor("#55FFFFFF"))
            }
            addView(ivVoiceOrbIcon)
            setOnClickListener {
                it.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                if (voiceListening) {
                    stopAndReleaseVoiceRecognizer()
                    tvVoiceStatusPill.text = "PAUSED"
                    tvVoiceStatusPill.setTextColor(SP_SUB)
                    tvVoiceTranscript.text = "Tap the mic to speak again"
                    (voiceOrbBtn.background as? GradientDrawable)?.setColor(SP_CARD_2)
                    ivVoiceOrbIcon.setImageDrawable(glyph("mic", AI_GOLD))
                } else {
                    startInAppSpeechListening()
                }
            }
        }
        applySmoothSpring(voiceOrbBtn, 0.90f)
        voiceSheetCard.addView(voiceOrbBtn)

        val langRow = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        }
        val langSpecs = listOf("en-IN" to "Hinglish (Best)", "en-US" to "English")
        val langViews = LinkedHashMap<String, TextView>()
        fun styleLangPills() {
            for ((loc, tv) in langViews) {
                val sel = loc == voiceLangLocale
                tv.setTextColor(if (sel) Color.parseColor("#0B0C10") else Color.parseColor("#CBD5E1"))
                tv.background = GradientDrawable().apply {
                    cornerRadius = dp(14).toFloat()
                    setColor(if (sel) AI_GOLD else SP_CARD_2)
                    if (!sel) setStroke(dp(1), Color.parseColor("#24FFFFFF"))
                }
            }
        }
        for ((loc, lbl) in langSpecs) {
            val pill = TextView(activity).apply {
                text = lbl; textSize = 11.2f; setTypeface(null, Typeface.BOLD); gravity = Gravity.CENTER
                setPadding(dp(14), dp(7), dp(14), dp(7))
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                    marginEnd = dp(8)
                }
                setOnClickListener {
                    voiceLangLocale = loc
                    styleLangPills()
                    if (voiceBackdrop.visibility == View.VISIBLE) {
                        startInAppSpeechListening()
                    }
                }
            }
            applySmoothSpring(pill, 0.93f)
            langViews[loc] = pill
            langRow.addView(pill)
        }
        styleLangPills()
        voiceSheetCard.addView(langRow)

        attachDraggableBottomSheet(voiceSheetCard, voiceDragZone, maxUpLiftDp = 48) {
            closeVoiceSearchSheet()
        }
        voiceBackdrop.addView(voiceSheetCard)
    }

    private fun openVoiceSearchSheet() {
        val hasMic = ContextCompat.checkSelfPermission(activity, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        if (!hasMic) {
            onRequestMicPermission { granted ->
                if (granted && !activity.isFinishing && !activity.isDestroyed) {
                    openVoiceSearchSheetInternal()
                } else {
                    onFallbackSystemVoiceSearch { spoken ->
                        applyVoiceResultAndSearch(spoken)
                    }
                }
            }
            return
        }
        openVoiceSearchSheetInternal()
    }

    private fun openVoiceSearchSheetInternal() {
        if (!SpeechRecognizer.isRecognitionAvailable(activity)) {
            onFallbackSystemVoiceSearch { spoken ->
                applyVoiceResultAndSearch(spoken)
            }
            return
        }
        if (NovaMusicEngine.isPlaying) {
            NovaMusicEngine.togglePlayPause(activity)
        }
        voiceBackdrop.bringToFront()
        voiceBackdrop.visibility = View.VISIBLE
        voiceBackdrop.alpha = 0f
        voiceBackdrop.animate().alpha(1f).setDuration(155L).start()
        voiceSheetCard.translationY = dp(240).toFloat()
        voiceSheetCard.animate().translationY(0f).setDuration(220L).setInterpolator(DecelerateInterpolator()).start()
        startInAppSpeechListening()
    }

    private fun startInAppSpeechListening() {
        stopAndReleaseVoiceRecognizer()
        voiceListening = true
        if (voiceLangLocale == "hi-IN") voiceLangLocale = "en-IN"
        tvVoiceStatusPill.text = "LISTENING"
        tvVoiceStatusPill.setTextColor(AI_GOLD_TEXT)
        tvVoiceTranscript.text = "Say a song name, singer, or any lyric line..."
        tvVoiceTranscript.setTextColor(SP_SUB)
        (voiceOrbBtn.background as? GradientDrawable)?.setColor(AI_GOLD)
        ivVoiceOrbIcon.setImageDrawable(glyph("mic", Color.parseColor("#0B0C10")))
        voiceWaveView.setLevel(0.18f)

        try {
            val sr = SpeechRecognizer.createSpeechRecognizer(activity)
            voiceRecognizer = sr
            sr.setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) {
                    tvVoiceStatusPill.text = "SPEAK NOW"
                    tvVoiceStatusPill.setTextColor(AI_GOLD_TEXT)
                }
                override fun onBeginningOfSpeech() {
                    tvVoiceStatusPill.text = "HEARING YOU"
                }
                override fun onRmsChanged(rmsdB: Float) {
                    val norm = ((rmsdB + 2f) / 12f).coerceIn(0.08f, 1.0f)
                    voiceWaveView.setLevel(norm)
                }
                override fun onBufferReceived(buffer: ByteArray?) {}
                override fun onEndOfSpeech() {
                    voiceListening = false
                    voiceWaveView.setLevel(0.06f)
                    tvVoiceStatusPill.text = "MATCHING..."
                    tvVoiceStatusPill.setTextColor(Color.parseColor("#7DD3FC"))
                }
                override fun onError(error: Int) {
                    voiceListening = false
                    voiceWaveView.setLevel(0.04f)
                    val shouldFallback = error == SpeechRecognizer.ERROR_CLIENT ||
                        error == SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS ||
                        error == SpeechRecognizer.ERROR_RECOGNIZER_BUSY
                    if (shouldFallback) {
                        closeVoiceSearchSheet()
                        onFallbackSystemVoiceSearch { spoken -> applyVoiceResultAndSearch(spoken) }
                        return
                    }
                    tvVoiceStatusPill.text = "TRY AGAIN"
                    tvVoiceStatusPill.setTextColor(Color.parseColor("#FBBF24"))
                    tvVoiceTranscript.text = when (error) {
                        SpeechRecognizer.ERROR_NO_MATCH -> "Didn't catch that — tap mic & speak clearly"
                        SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "No voice heard — tap mic to try again"
                        SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> "Network issue — check internet & tap mic"
                        else -> "Tap the mic button to speak again"
                    }
                    (voiceOrbBtn.background as? GradientDrawable)?.setColor(SP_CARD_2)
                    ivVoiceOrbIcon.setImageDrawable(glyph("mic", AI_GOLD))
                }
                override fun onResults(results: Bundle?) {
                    voiceListening = false
                    val rawSpoken = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()?.trim()
                    val spoken = ensureHinglishVoiceText(rawSpoken.orEmpty())
                    if (spoken.isNotBlank()) {
                        tvVoiceTranscript.text = "\u201C$spoken\u201D"
                        tvVoiceTranscript.setTextColor(Color.WHITE)
                        mainHandler.postDelayed({
                            closeVoiceSearchSheet()
                            applyVoiceResultAndSearch(spoken)
                        }, 160L)
                    } else {
                        tvVoiceStatusPill.text = "TRY AGAIN"
                        tvVoiceTranscript.text = "Couldn't hear lyrics — tap mic to retry"
                    }
                }
                override fun onPartialResults(partialResults: Bundle?) {
                    val rawPart = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()?.trim()
                    val part = ensureHinglishVoiceText(rawPart.orEmpty())
                    if (part.isNotBlank()) {
                        tvVoiceTranscript.text = "\u201C$part\u201D"
                        tvVoiceTranscript.setTextColor(Color.WHITE)
                    }
                }
                override fun onEvent(eventType: Int, params: Bundle?) {}
            })

            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, voiceLangLocale)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, voiceLangLocale)
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
            }
            sr.startListening(intent)
        } catch (_: Throwable) {
            closeVoiceSearchSheet()
            onFallbackSystemVoiceSearch { spoken -> applyVoiceResultAndSearch(spoken) }
        }
    }

    private fun applyVoiceResultAndSearch(spoken: String) {
        val clean = ensureHinglishVoiceText(spoken)
        if (clean.isEmpty()) return
        if (subPage != 1) switchSubPage(1)
        etSearch.setText(clean)
        etSearch.setSelection(clean.length)
        runSpotifySearch(clean, fromVoice = true)
    }

    private fun stopAndReleaseVoiceRecognizer() {
        voiceListening = false
        try { voiceRecognizer?.cancel() } catch (_: Throwable) {}
        try { voiceRecognizer?.destroy() } catch (_: Throwable) {}
        voiceRecognizer = null
        if (::voiceWaveView.isInitialized) voiceWaveView.setLevel(0.04f)
    }

    private fun closeVoiceSearchSheet() {
        stopAndReleaseVoiceRecognizer()
        if (!::voiceBackdrop.isInitialized || voiceBackdrop.visibility != View.VISIBLE) return
        voiceSheetCard.animate().translationY(dp(240).toFloat()).setDuration(155L).start()
        voiceBackdrop.animate().alpha(0f).setDuration(160L).withEndAction {
            voiceBackdrop.visibility = View.GONE
            voiceSheetCard.translationY = 0f
        }.start()
    }

    private class NovaVoiceWaveView(ctx: Context, barColor: Int) : View(ctx) {
        private val barPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = barColor
        }
        private val weights = floatArrayOf(0.42f, 0.68f, 0.90f, 1.0f, 0.88f, 0.65f, 0.40f)
        private val heights = FloatArray(7) { 0.18f }
        private val rect = RectF()
        private var phase = 0f
        private var lastDrawMs = 0L

        fun setLevel(norm: Float) {
            val now = System.currentTimeMillis()
            if (now - lastDrawMs < 30L) return
            lastDrawMs = now
            phase += 0.65f
            for (i in heights.indices) {
                val ripple = 0.72f + 0.28f * kotlin.math.abs(kotlin.math.sin((phase + i * 0.7f).toDouble())).toFloat()
                val target = (0.14f + norm * weights[i] * ripple * 0.86f).coerceIn(0.14f, 1.0f)
                heights[i] = heights[i] * 0.45f + target * 0.55f
            }
            invalidate()
        }

        override fun onDraw(canvas: Canvas) {
            val w = width.toFloat()
            val h = height.toFloat()
            if (w <= 4f || h <= 4f) return
            val count = heights.size
            val barW = (w / (count * 2.2f)).coerceIn(6f, 14f)
            val gap = (w - barW * count) / (count - 1).coerceAtLeast(1)
            val rad = barW * 0.5f
            for (i in 0 until count) {
                val bh = (h * heights[i]).coerceAtLeast(barW)
                val x = i * (barW + gap)
                val top = (h - bh) * 0.5f
                barPaint.alpha = (135 + (heights[i] * 120).toInt()).coerceIn(135, 255)
                rect.set(x, top, x + barW, top + bh)
                canvas.drawRoundRect(rect, rad, rad, barPaint)
            }
        }
    }


    // ================= ANIMATED GLASSMORPHISM ANCHORED 3-DOTS POPUP =================

    private fun buildAnchoredGlassPopupLayer() {
        popupBackdrop = FrameLayout(activity).apply {
            layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
            setBackgroundColor(Color.parseColor("#66000000"))
            visibility = View.GONE
            isClickable = true
            isFocusable = true
            setOnClickListener { dismissGlassPopup() }
        }
        popupCard = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            background = GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                intArrayOf(Color.parseColor("#F41A1D27"), Color.parseColor("#F70F1118"))
            ).apply {
                cornerRadius = dp(22).toFloat()
                setStroke(dp(1), Color.parseColor("#48FFFFFF"))
            }
            elevation = dp(18).toFloat()
            setPadding(dp(8), dp(10), dp(8), dp(10))
            isClickable = true
        }
        popupBackdrop.addView(popupCard)
    }

    private fun showAnchoredGlassMenu(anchor: View, track: NovaTrack, insidePlaylistId: String? = null) {
        popupCard.removeAllViews()
        val liked = prefs.isTrackLiked(track.id)

        // Premium Track Header with Real Album Art inside Smoked-Glass Popup
        val head = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(8), dp(4), dp(8), dp(9))
        }
        val ivPopArt = ImageView(activity).apply {
            layoutParams = LinearLayout.LayoutParams(dp(38), dp(38)).apply { marginEnd = dp(10) }
            scaleType = ImageView.ScaleType.CENTER_CROP
        }
        clipRounded(ivPopArt, 8)
        loadTrackThumb(ivPopArt, track, 84)
        val headTxt = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        headTxt.addView(TextView(activity).apply {
            text = track.title; setTextColor(Color.WHITE); textSize = 13.2f; setTypeface(null, Typeface.BOLD)
            maxLines = 1; ellipsize = TextUtils.TruncateAt.END
        })
        headTxt.addView(TextView(activity).apply {
            text = track.artist; setTextColor(SP_SUB); textSize = 10.5f
            maxLines = 1; ellipsize = TextUtils.TruncateAt.END
        })
        head.addView(ivPopArt)
        head.addView(headTxt)
        popupCard.addView(head)

        popupCard.addView(View(activity).apply {
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(1)).apply {
                marginStart = dp(6); marginEnd = dp(6); bottomMargin = dp(6)
            }
            setBackgroundColor(Color.parseColor("#22FFFFFF"))
        })

        fun addMenuAction(icon: String, label: String, tint: Int, onTap: () -> Unit) {
            val row = LinearLayout(activity).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                background = GradientDrawable().apply {
                    cornerRadius = dp(13).toFloat()
                    setColor(Color.parseColor("#0DFFFFFF"))
                }
                setPadding(dp(8), dp(7), dp(12), dp(7))
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                    bottomMargin = dp(4)
                }
                setOnClickListener {
                    dismissGlassPopup()
                    onTap()
                }
            }
            val badgeBg = Color.argb(36, Color.red(tint), Color.green(tint), Color.blue(tint))
            val iconBadge = FrameLayout(activity).apply {
                layoutParams = LinearLayout.LayoutParams(dp(30), dp(30)).apply { marginEnd = dp(10) }
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(badgeBg)
                    setStroke(dp(1), Color.argb(65, Color.red(tint), Color.green(tint), Color.blue(tint)))
                }
                addView(ImageView(activity).apply {
                    layoutParams = FrameLayout.LayoutParams(dp(16), dp(16), Gravity.CENTER)
                    setImageDrawable(glyph(icon, tint))
                })
            }
            row.addView(iconBadge)
            row.addView(TextView(activity).apply {
                text = label
                setTextColor(if (tint == Color.parseColor("#F87171")) tint else Color.WHITE)
                textSize = 12.8f
                setTypeface(null, Typeface.BOLD)
            })
            applySmoothSpring(row, 0.95f)
            popupCard.addView(row)
        }

        addMenuAction("play_next", "Play Next", SP_GREEN) {
            NovaSpotifyTasteEngine.playNextInQueue(track)
            Toast.makeText(activity, "Playing Next: ${track.title}", Toast.LENGTH_SHORT).show()
        }
        addMenuAction("queue", "Add to Queue", Color.WHITE) {
            val pos = NovaSpotifyTasteEngine.addToQueue(track)
            Toast.makeText(activity, "Added to Queue (#$pos)", Toast.LENGTH_SHORT).show()
        }
        addMenuAction(if (liked) "heart" else "heart_outline", if (liked) "Remove from Liked" else "Save to Liked", if (liked) SP_GREEN else Color.WHITE) {
            val nowLiked = prefs.toggleLikedTrack(track)
            NovaSpotifyTasteEngine.recordExplicitLike(activity, track, nowLiked)
            Toast.makeText(activity, if (nowLiked) "Saved to Liked Songs" else "Removed from Liked", Toast.LENGTH_SHORT).show()
        }
        addMenuAction("playlist_add", "Add to Playlist", Color.parseColor("#C4B5FD")) {
            openAddToPlaylistSheet(track)
        }
        val richMetaForMenu = NovaMusicEngine.getTrackRichMeta(track.id)
        if (!track.isLocal && richMetaForMenu != null && richMetaForMenu.albumId.isNotBlank()) {
            val albTitle = richMetaForMenu.albumName.ifBlank { "Album" }
            addMenuAction("album", "Go to Album", Color.parseColor("#7DD3FC")) {
                if (npVisible) closeNowPlaying()
                openAlbumDetail(
                    NovaAlbum(
                        id = richMetaForMenu.albumId,
                        title = albTitle,
                        artist = track.artist,
                        artworkUrl = track.artworkUrl,
                        year = richMetaForMenu.year
                    )
                )
            }
        }
        if (!insidePlaylistId.isNullOrBlank()) {
            addMenuAction("trash", "Remove from Playlist", Color.parseColor("#F87171")) {
                val targetRow = libRowHolders[track.id]?.rowView
                val doRemove = {
                    NovaSpotifyTasteEngine.removeTrackFromUserPlaylist(activity, insidePlaylistId, track.id)
                    renderLibraryContent()
                    NovaMotionEngine.showGlassToast(
                        activity = activity,
                        message = "Removed from playlist",
                        accentColor = Color.parseColor("#F87171"),
                        bottomClearanceDp = if (::miniBar.isInitialized && miniBar.visibility == View.VISIBLE) 176 else 112,
                        undoLabel = "Undo"
                    ) {
                        NovaSpotifyTasteEngine.addTrackToUserPlaylist(activity, insidePlaylistId, track)
                        renderLibraryContent()
                    }
                }
                if (targetRow != null && targetRow.isAttachedToWindow) {
                    NovaMotionEngine.snapDelete(activity, targetRow, Color.parseColor("#F87171")) { doRemove() }
                } else {
                    doRemove()
                }
            }
        }
        if (track.artist.isNotBlank() && !track.artist.equals("Local Audio", true)) {
            addMenuAction("artist", "Artist Info", Color.parseColor("#38BDF8")) {
                openArtistInfoSheet(track.artist)
            }
        }
        if (NovaCloudHub.isCurrentUserAdmin() && !track.isLocal) {
            addMenuAction("crown", "Add to Owner Playlist", Color.parseColor("#FDE047")) {
                NovaSpotifyTasteEngine.addTrackToOwnerPlaylist(activity, track)
                Toast.makeText(activity, "Pinned to Owner Playlist!", Toast.LENGTH_SHORT).show()
            }
        }
        addMenuAction("ban", "Block Song", Color.parseColor("#F87171")) {
            NovaSpotifyTasteEngine.blockSong(activity, track)
            NovaMotionEngine.showGlassToast(
                activity = activity,
                message = "Blocked: ${track.title}",
                accentColor = Color.parseColor("#F87171"),
                bottomClearanceDp = if (::miniBar.isInitialized && miniBar.visibility == View.VISIBLE) 176 else 112,
                undoLabel = "Manage"
            ) {
                libActiveCardKey = "BLOCKED"
                switchSubPage(2)
            }
        }
        val primarySingerForBlock = NovaSpotifyTasteEngine.getPrimaryDisplayArtist(track.artist)
        if (primarySingerForBlock.isNotBlank() && !primarySingerForBlock.equals("Local Audio", true) && !primarySingerForBlock.equals("JioSaavn Stream", true)) {
            addMenuAction("ban", "Block Singer • $primarySingerForBlock", Color.parseColor("#FB923C")) {
                NovaSpotifyTasteEngine.blockArtist(activity, primarySingerForBlock, track.artworkUrl ?: "")
                loadFreshHomeFeed(reset = true, bypassCache = true)
                NovaMotionEngine.showGlassToast(
                    activity = activity,
                    message = "Blocked singer: $primarySingerForBlock",
                    accentColor = Color.parseColor("#FB923C"),
                    bottomClearanceDp = if (::miniBar.isInitialized && miniBar.visibility == View.VISIBLE) 176 else 112,
                    undoLabel = "Manage"
                ) {
                    libActiveCardKey = "BLOCKED"
                    switchSubPage(2)
                }
            }
        }
        if (!track.isLocal) {
            addMenuAction("share", "Quick Share / Friends & AI", AI_GOLD_TEXT) {
                NovaLiveHub.openQuickSongShareSheet(
                    activity = activity,
                    track = track,
                    onPlaySong = { picked -> NovaSpotifyTasteEngine.playSearchTrackWithYtRadio(activity, picked) },
                    onOpenPlaylist = { pl -> openPlaylistDetailsSheet(pl) }
                )
            }
            addMenuAction("ai_sparkle", "Edit Card / Story Studio", Color.parseColor("#F5D67B")) {
                NovaLiveHub.openSongShareAndStoryStudio(activity, track, initialMode = "IG_STORY")
            }
            addMenuAction("download", "Save MP3", Color.parseColor("#7DD3FC")) {
                onDownloadTrack(track)
            }
        }

        // Measure & position right beside the tapped 3-dots anchor!
        val loc = IntArray(2)
        anchor.getLocationInWindow(loc)
        val dm = activity.resources.displayMetrics
        val cardW = dp(244)
        popupCard.measure(
            View.MeasureSpec.makeMeasureSpec(cardW, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(dm.heightPixels, View.MeasureSpec.AT_MOST)
        )
        val cardH = popupCard.measuredHeight.coerceAtLeast(dp(220))

        val leftX = (loc[0] - cardW + anchor.width - dp(6)).coerceIn(dp(12), dm.widthPixels - cardW - dp(12))
        val topY = (loc[1] - dp(6)).coerceIn(resolveTopInsetPx() + dp(10), dm.heightPixels - cardH - dp(24))

        popupCard.layoutParams = FrameLayout.LayoutParams(cardW, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
            marginStart = leftX
            topMargin = topY
        }

        popupBackdrop.visibility = View.VISIBLE
        popupBackdrop.alpha = 0f
        popupBackdrop.animate().alpha(1f).setDuration(140L).start()

        popupCard.pivotX = cardW.toFloat()
        popupCard.pivotY = if (loc[1] > dm.heightPixels / 2) cardH.toFloat() else 0f
        popupCard.scaleX = 0.76f
        popupCard.scaleY = 0.76f
        popupCard.alpha = 0f
        popupCard.animate()
            .scaleX(1f).scaleY(1f).alpha(1f)
            .setDuration(185L)
            .setInterpolator(OvershootInterpolator(1.15f))
            .start()
    }

    private fun dismissGlassPopup() {
        if (popupBackdrop.visibility != View.VISIBLE) return
        popupCard.animate().scaleX(0.84f).scaleY(0.84f).alpha(0f).setDuration(115L).start()
        popupBackdrop.animate().alpha(0f).setDuration(120L).withEndAction {
            popupBackdrop.visibility = View.GONE
        }.start()
    }

    // ================= EDITABLE GLASS "UP NEXT QUEUE" SHEET =================

    private fun buildEditableQueueSheet(topSafe: Int) {
        queueBackdrop = FrameLayout(activity).apply {
            layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
            setBackgroundColor(Color.parseColor("#99000000"))
            visibility = View.GONE
            isClickable = true
            isFocusable = true
            setOnClickListener { closeEditableQueueSheet() }
        }

        queueSheetCard = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            background = GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                intArrayOf(Color.parseColor("#FA191E26"), Color.parseColor("#FA101217"))
            ).apply {
                val r = dp(24).toFloat()
                cornerRadii = floatArrayOf(r, r, r, r, 0f, 0f, 0f, 0f)
                setStroke(dp(1), Color.parseColor("#38FFFFFF"))
            }
            setPadding(dp(16), dp(12), dp(16), dp(18))
            isClickable = true
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                (activity.resources.displayMetrics.heightPixels * 0.78f).toInt(),
                Gravity.BOTTOM
            )
        }

        // Handle Pill
        queueSheetCard.addView(View(activity).apply {
            layoutParams = LinearLayout.LayoutParams(dp(42), dp(4)).apply {
                gravity = Gravity.CENTER_HORIZONTAL; bottomMargin = dp(12)
            }
            background = GradientDrawable().apply { cornerRadius = dp(2).toFloat(); setColor(Color.parseColor("#55FFFFFF")) }
        })

        // Sheet Header
        val head = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        val hCol = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL; layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f) }
        hCol.addView(TextView(activity).apply {
            text = "Up Next Queue"
            setTextColor(Color.WHITE); textSize = 19f; setTypeface(null, Typeface.BOLD)
        })
        tvQueueSheetSub = TextView(activity).apply {
            text = "Reorder, remove or promote tracks"
            setTextColor(SP_SUB); textSize = 11.5f
        }
        hCol.addView(tvQueueSheetSub)

        val btnClearQ = makeSmallPillBtn("Clear", Color.parseColor("#3B151A"), Color.parseColor("#FCA5A5")) {
            NovaSpotifyTasteEngine.clearManualQueue()
            renderEditableQueueSheetList()
            Toast.makeText(activity, "Queue cleared", Toast.LENGTH_SHORT).show()
        }.apply { (layoutParams as LinearLayout.LayoutParams).marginEnd = dp(8) }

        val btnCloseQ = FrameLayout(activity).apply {
            layoutParams = LinearLayout.LayoutParams(dp(32), dp(32))
            background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(SP_CARD_2) }
            addView(TextView(activity).apply {
                text = "✕"; setTextColor(Color.WHITE); textSize = 14f; gravity = Gravity.CENTER
                layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
            })
            setOnClickListener { closeEditableQueueSheet() }
        }
        head.addView(hCol); head.addView(btnClearQ); head.addView(btnCloseQ)
        queueSheetCard.addView(head)

        val scroll = TactileWaveScrollView(activity).apply {
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f).apply { topMargin = dp(10) }
            isVerticalScrollBarEnabled = false
            overScrollMode = View.OVER_SCROLL_NEVER
        }
        queueSheetList = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL }
        scroll.addView(queueSheetList)
        queueSheetCard.addView(scroll)

        queueBackdrop.addView(queueSheetCard)
    }

    fun showEditableQueueSheet() {
        renderEditableQueueSheetList()
        queueBackdrop.visibility = View.VISIBLE
        queueBackdrop.alpha = 0f
        queueBackdrop.animate().alpha(1f).setDuration(160L).start()
        queueSheetCard.translationY = dp(240).toFloat()
        queueSheetCard.animate().translationY(0f).setDuration(220L).setInterpolator(DecelerateInterpolator()).start()
    }

    private fun closeEditableQueueSheet() {
        if (queueBackdrop.visibility != View.VISIBLE) return
        queueSheetCard.animate().translationY(dp(240).toFloat()).setDuration(160L).start()
        queueBackdrop.animate().alpha(0f).setDuration(165L).withEndAction {
            queueBackdrop.visibility = View.GONE
            queueSheetCard.translationY = 0f
        }.start()
    }

    private fun renderEditableQueueSheetList() {
        val m = NovaSpotifyTasteEngine.getManualQueue().size
        val s = NovaSpotifyTasteEngine.getSmartUpNextPreview().size
        tvQueueSheetSub.text = "$m queued by you  •  $s smart auto-next"
        renderEditableQueueInto(queueSheetList)
    }

    private fun renderEditableQueueInto(container: LinearLayout) {
        container.removeAllViews()
        val cur = NovaMusicEngine.currentTrack
        if (cur != null) {
            container.addView(TextView(activity).apply {
                text = "NOW PLAYING"
                setTextColor(SP_SUB); textSize = 10.5f; setTypeface(null, Typeface.BOLD); letterSpacing = 0.10f
                setPadding(0, dp(2), 0, dp(6))
            })
            val npCard = LinearLayout(activity).apply {
                orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                background = GradientDrawable().apply {
                    cornerRadius = dp(12).toFloat()
                    setColor(Color.parseColor("#241DB954"))
                    setStroke(dp(1), Color.parseColor("#551DB954"))
                }
                setPadding(dp(10), dp(8), dp(10), dp(8))
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(14) }
            }
            val iv = ImageView(activity).apply { layoutParams = LinearLayout.LayoutParams(dp(44), dp(44)).apply { marginEnd = dp(10) }; scaleType = ImageView.ScaleType.CENTER_CROP }
            clipRounded(iv, 6); loadTrackThumb(iv, cur, 100)
            val c = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL; layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f) }
            c.addView(TextView(activity).apply { text = cur.title; setTextColor(SP_GREEN); textSize = 13.8f; setTypeface(null, Typeface.BOLD); maxLines = 1; ellipsize = TextUtils.TruncateAt.END })
            c.addView(TextView(activity).apply { text = cur.artist; setTextColor(Color.WHITE); textSize = 11.2f; maxLines = 1; ellipsize = TextUtils.TruncateAt.END })
            npCard.addView(iv); npCard.addView(c)
            container.addView(npCard)
        }

        // Priority Editable User Queue
        val manual = NovaSpotifyTasteEngine.getManualQueue()
        container.addView(TextView(activity).apply {
            text = "NEXT IN YOUR QUEUE (${manual.size})"
            setTextColor(SP_GREEN); textSize = 11f; setTypeface(null, Typeface.BOLD); letterSpacing = 0.08f
            setPadding(0, 0, 0, dp(6))
        })

        if (manual.isEmpty()) {
            val emptyBox = LinearLayout(activity).apply {
                orientation = LinearLayout.VERTICAL
                background = GradientDrawable().apply { cornerRadius = dp(12).toFloat(); setColor(SP_CARD) }
                setPadding(dp(14), dp(14), dp(14), dp(14))
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(12) }
            }
            emptyBox.addView(TextView(activity).apply {
                text = "Your priority queue is empty"
                setTextColor(Color.WHITE); textSize = 13f; setTypeface(null, Typeface.BOLD)
            })
            emptyBox.addView(TextView(activity).apply {
                text = "Tap '+Q' on any song below or in Search to queue it next, then reorder anytime!"
                setTextColor(SP_SUB); textSize = 11.2f; setPadding(0, dp(3), 0, 0)
            })
            container.addView(emptyBox)
        } else {
            manual.forEachIndexed { idx, t ->
                val row = LinearLayout(activity).apply {
                    tag = NOVA_WAVE_ROW_TAG
                    orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                    background = GradientDrawable().apply { cornerRadius = dp(12).toFloat(); setColor(SP_CARD) }
                    setPadding(dp(8), dp(8), dp(6), dp(8))
                    layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(7) }
                    setOnClickListener {
                        NovaSpotifyTasteEngine.removeFromManualQueue(idx)
                        NovaSpotifyTasteEngine.playTrackWithSmartQueue(activity, t)
                    }
                }
                val iv = ImageView(activity).apply { layoutParams = LinearLayout.LayoutParams(dp(42), dp(42)).apply { marginEnd = dp(10) }; scaleType = ImageView.ScaleType.CENTER_CROP }
                clipRounded(iv, 5); loadTrackThumb(iv, t, 96)

                val col = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL; layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp(4) } }
                col.addView(TextView(activity).apply { text = t.title; setTextColor(Color.WHITE); textSize = 13.2f; setTypeface(null, Typeface.BOLD); maxLines = 1; ellipsize = TextUtils.TruncateAt.END })
                col.addView(TextView(activity).apply { text = t.artist; setTextColor(SP_SUB); textSize = 10.8f; maxLines = 1; ellipsize = TextUtils.TruncateAt.END })

                val btnUp = makeQueueIconBtn("up", if (idx > 0) Color.WHITE else Color.parseColor("#44FFFFFF")) {
                    NovaSpotifyTasteEngine.moveUpInManualQueue(idx)
                }
                val btnDown = makeQueueIconBtn("down", if (idx < manual.lastIndex) Color.WHITE else Color.parseColor("#44FFFFFF")) {
                    NovaSpotifyTasteEngine.moveDownInManualQueue(idx)
                }
                val btnDel = makeQueueIconBtn("trash", Color.parseColor("#F87171")) {
                    NovaMotionEngine.snapDelete(activity, row, Color.parseColor("#F87171")) {
                        NovaSpotifyTasteEngine.removeFromManualQueueById(t.id)
                        renderEditableQueueSheetList()
                        NovaMotionEngine.showGlassToast(
                            activity = activity,
                            message = "Removed from Queue",
                            accentColor = SP_GREEN,
                            bottomClearanceDp = 36,
                            undoLabel = "Undo"
                        ) {
                            NovaSpotifyTasteEngine.playNextInQueue(t)
                            renderEditableQueueSheetList()
                        }
                    }
                }

                row.addView(iv); row.addView(col); row.addView(btnUp); row.addView(btnDown); row.addView(btnDel)
                container.addView(row)
            }
        }

        // Smart Auto-Next List (Editable: Promote to Queue or Remove!)
        val smart = NovaSpotifyTasteEngine.getSmartUpNextPreview()
        if (smart.isNotEmpty()) {
            container.addView(TextView(activity).apply {
                text = "NEXT FROM TASTE ENGINE  (${NovaSpotifyTasteEngine.getTasteBadgeText(activity)})"
                setTextColor(SP_SUB); textSize = 10.5f; setTypeface(null, Typeface.BOLD); letterSpacing = 0.06f
                setPadding(0, dp(10), 0, dp(8))
            })
            for (t in smart) {
                val row = LinearLayout(activity).apply {
                    tag = NOVA_WAVE_ROW_TAG
                    orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                    setPadding(dp(2), dp(6), dp(2), dp(6))
                    setOnClickListener { NovaSpotifyTasteEngine.playTrackWithSmartQueue(activity, t) }
                }
                val iv = ImageView(activity).apply { layoutParams = LinearLayout.LayoutParams(dp(42), dp(42)).apply { marginEnd = dp(10) }; scaleType = ImageView.ScaleType.CENTER_CROP }
                clipRounded(iv, 5); loadTrackThumb(iv, t, 96)

                val col = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL; layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp(4) } }
                col.addView(TextView(activity).apply { text = t.title; setTextColor(Color.WHITE); textSize = 13.2f; setTypeface(null, Typeface.BOLD); maxLines = 1; ellipsize = TextUtils.TruncateAt.END })
                col.addView(TextView(activity).apply { text = t.artist; setTextColor(SP_SUB); textSize = 10.8f; maxLines = 1; ellipsize = TextUtils.TruncateAt.END })

                val btnPromote = TextView(activity).apply {
                    text = "+Q"
                    setTextColor(Color.BLACK); textSize = 10.5f; setTypeface(null, Typeface.BOLD)
                    background = GradientDrawable().apply { cornerRadius = dp(12).toFloat(); setColor(SP_GREEN) }
                    setPadding(dp(9), dp(5), dp(9), dp(5))
                    layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { marginEnd = dp(4) }
                    setOnClickListener {
                        NovaSpotifyTasteEngine.addToQueue(t)
                        renderEditableQueueSheetList()
                        Toast.makeText(activity, "Moved to your Priority Queue!", Toast.LENGTH_SHORT).show()
                    }
                }
                val btnSkipSmart = makeQueueIconBtn("trash", Color.parseColor("#F87171")) {
                    NovaMotionEngine.snapDelete(activity, row, Color.parseColor("#F87171")) {
                        NovaSpotifyTasteEngine.removeFromSmartUpNext(t.id)
                        renderEditableQueueSheetList()
                        NovaMotionEngine.showGlassToast(
                            activity = activity,
                            message = "Removed from Up Next",
                            accentColor = SP_GREEN,
                            bottomClearanceDp = 36,
                            undoLabel = "Undo"
                        ) {
                            NovaSpotifyTasteEngine.restoreToSmartUpNext(t)
                            renderEditableQueueSheetList()
                        }
                    }
                }
                row.addView(iv); row.addView(col); row.addView(btnPromote); row.addView(btnSkipSmart)
                NovaMotionEngine.attachSwipeToQueue(row) {
                    val pos = NovaSpotifyTasteEngine.addToQueue(t)
                    renderEditableQueueSheetList()
                    NovaMotionEngine.showGlassToast(
                        activity = activity,
                        message = "Queued #$pos • ${t.title}",
                        accentColor = SP_GREEN,
                        bottomClearanceDp = 36
                    )
                }
                container.addView(row)
            }
        }
    }

    private fun makeQueueIconBtn(icon: String, tint: Int, onClick: () -> Unit): FrameLayout {
        return FrameLayout(activity).apply {
            layoutParams = LinearLayout.LayoutParams(dp(30), dp(30))
            addView(ImageView(activity).apply {
                layoutParams = FrameLayout.LayoutParams(dp(16), dp(16), Gravity.CENTER)
                setImageDrawable(glyph(icon, tint))
            })
            setOnClickListener { onClick() }
        }
    }

    // ================= SCROLLABLE FULL-SCREEN SPOTIFY NOW-PLAYING UI (LYRICS + SONG INFO + QUEUE!) =================

    private fun buildNowPlayingOverlay(topSafe: Int) {
        npOverlay = FrameLayout(activity).apply {
            layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
            visibility = View.GONE
            isClickable = true
            isFocusable = true
            background = GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                intArrayOf(Color.parseColor("#FF1F382D"), Color.parseColor("#FF121518"), Color.parseColor("#FF0B0B0D"))
            )
        }

        npScroll = ScrollView(activity).apply {
            layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
            isVerticalScrollBarEnabled = false
            overScrollMode = View.OVER_SCROLL_NEVER
            isFillViewport = true
        }

        npRootCol = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), topSafe + dp(10), dp(20), dp(34))
        }

        // 1. Top Header Bar: [v Minimize]   PLAYING FROM NOVAMUSIC   [3-Dots Glass Menu]
        val topRow = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(44))
        }
        val btnMin = FrameLayout(activity).apply {
            layoutParams = LinearLayout.LayoutParams(dp(38), dp(38))
            addView(ImageView(activity).apply {
                layoutParams = FrameLayout.LayoutParams(dp(22), dp(22), Gravity.CENTER)
                setImageDrawable(glyph("chevron_down", Color.WHITE))
            })
            setOnClickListener { closeNowPlaying() }
        }
        val midCol = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        midCol.addView(TextView(activity).apply {
            text = "PLAYING FROM NOVAMUSIC"
            setTextColor(SP_SUB); textSize = 9.5f; setTypeface(null, Typeface.BOLD); letterSpacing = 0.14f; gravity = Gravity.CENTER
        })
        tvNpContextSub = TextView(activity).apply {
            text = NovaSpotifyTasteEngine.getTasteBadgeText(activity)
            setTextColor(Color.WHITE); textSize = 11.5f; setTypeface(null, Typeface.BOLD); gravity = Gravity.CENTER
            maxLines = 1; ellipsize = TextUtils.TruncateAt.END
        }
        midCol.addView(tvNpContextSub)

        val btnNpShare = FrameLayout(activity).apply {
            layoutParams = LinearLayout.LayoutParams(dp(38), dp(38)).apply { marginEnd = dp(4) }
            addView(ImageView(activity).apply {
                layoutParams = FrameLayout.LayoutParams(dp(19), dp(19), Gravity.CENTER)
                setImageDrawable(glyph("share", AI_GOLD_TEXT))
            })
            setOnClickListener {
                val cur = NovaMusicEngine.currentTrack
                if (cur != null && !cur.isLocal) {
                    NovaLiveHub.openQuickSongShareSheet(
                        activity = activity,
                        track = cur,
                        onPlaySong = { picked -> NovaSpotifyTasteEngine.playSearchTrackWithYtRadio(activity, picked) },
                        onOpenPlaylist = { pl -> openPlaylistDetailsSheet(pl) }
                    )
                } else {
                    Toast.makeText(activity, "Play an online song to share!", Toast.LENGTH_SHORT).show()
                }
            }
        }
        applySmoothSpring(btnNpShare, 0.88f)
        val btnNpMore = FrameLayout(activity).apply {
            layoutParams = LinearLayout.LayoutParams(dp(38), dp(38))
            addView(ImageView(activity).apply {
                layoutParams = FrameLayout.LayoutParams(dp(20), dp(20), Gravity.CENTER)
                setImageDrawable(glyph("more", Color.WHITE))
            })
            setOnClickListener { anchor ->
                NovaMusicEngine.currentTrack?.let { showAnchoredGlassMenu(anchor, it) }
            }
        }
        topRow.addView(btnMin); topRow.addView(midCol); topRow.addView(btnNpShare); topRow.addView(btnNpMore)
        npRootCol.addView(topRow)

        // 2. Giant Crisp Square Spotify Album Artwork
        val artSide = (activity.resources.displayMetrics.widthPixels - dp(44)).coerceIn(dp(240), dp(330))
        val artWrap = FrameLayout(activity).apply {
            layoutParams = LinearLayout.LayoutParams(artSide, artSide).apply {
                gravity = Gravity.CENTER_HORIZONTAL
                topMargin = dp(20); bottomMargin = dp(24)
            }
            elevation = dp(14).toFloat()
        }
        ivNpArt = ImageView(activity).apply {
            layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
            scaleType = ImageView.ScaleType.CENTER_CROP
        }
        clipRounded(ivNpArt, 14)
        artWrap.addView(ivNpArt)

        // Sleek Compact Bottom-Floating Smoked-Glass Buffering Pill (keeps HD Album Art vivid, 0% dark cover flash!)
        npArtLoadingSpinner = NovaSpiralLoaderView(activity, primaryColor = SP_GREEN, secondaryColor = Color.parseColor("#7DD3FC")).apply {
            layoutParams = LinearLayout.LayoutParams(dp(18), dp(18)).apply {
                marginEnd = dp(9)
            }
        }
        val npLoaderPill = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT,
                intArrayOf(Color.parseColor("#EB131824"), Color.parseColor("#F00C1018"))
            ).apply {
                cornerRadius = dp(20).toFloat()
                setStroke(dp(1), Color.parseColor("#551ED760"))
            }
            setPadding(dp(14), dp(8), dp(16), dp(8))
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
            ).apply { bottomMargin = dp(14) }
            addView(npArtLoadingSpinner)
            addView(TextView(activity).apply {
                text = "Buffering..."
                setTextColor(Color.WHITE)
                textSize = 11.8f
                setTypeface(null, Typeface.BOLD)
                letterSpacing = 0.03f
            })
        }
        npArtLoadingOverlay = FrameLayout(activity).apply {
            layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
            setBackgroundColor(Color.TRANSPARENT)
            visibility = View.GONE
            addView(npLoaderPill)
        }
        clipRounded(npArtLoadingOverlay, 14)
        artWrap.addView(npArtLoadingOverlay)
        npRootCol.addView(artWrap)

        // 3. Title + Artist + Animated Heart (Exact Spotify Row!)
        val titleRow = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        val titleCol = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp(12) }
        }
        tvNpTitle = TextView(activity).apply {
            text = "Nothing Playing"; setTextColor(Color.WHITE); textSize = 21.5f; setTypeface(null, Typeface.BOLD)
            maxLines = 1; ellipsize = TextUtils.TruncateAt.END
        }
        tvNpArtist = TextView(activity).apply {
            text = ""; setTextColor(SP_SUB); textSize = 14f; maxLines = 1; ellipsize = TextUtils.TruncateAt.END
            setPadding(0, dp(3), 0, 0)
        }
        tvNpStatsLine = TextView(activity).apply {
            text = ""; setTextColor(Color.parseColor("#93C5FD")); textSize = 11.4f; setTypeface(null, Typeface.BOLD)
            maxLines = 1; ellipsize = TextUtils.TruncateAt.END
            setPadding(0, dp(3), 0, 0)
            visibility = View.GONE
        }
        titleCol.addView(tvNpTitle); titleCol.addView(tvNpArtist); titleCol.addView(tvNpStatsLine)

        val npHeartWrap = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        }
        ivNpHeart = ImageView(activity).apply {
            layoutParams = LinearLayout.LayoutParams(dp(34), dp(34))
            setPadding(dp(4), dp(4), dp(4), dp(4))
            setImageDrawable(glyph("heart_outline", Color.WHITE))
            setOnClickListener {
                val t = NovaMusicEngine.currentTrack ?: return@setOnClickListener
                val liked = prefs.toggleLikedTrack(t)
                NovaSpotifyTasteEngine.recordExplicitLike(activity, t, liked)
                ivNpHeart.setImageDrawable(glyph(if (liked) "heart" else "heart_outline", if (liked) SP_GREEN else Color.WHITE))
                val updatedLikes = NovaMusicEngine.getTrackEffectiveLikeCount(activity, t.id)
                if (updatedLikes > 0L) {
                    tvNpHeartCount.text = NovaMusicEngine.formatCompactMetric(updatedLikes)
                    tvNpHeartCount.setTextColor(if (liked) SP_GREEN else SP_SUB)
                    tvNpHeartCount.visibility = View.VISIBLE
                } else {
                    tvNpHeartCount.visibility = View.GONE
                }
                if (::tvMiniHeartCount.isInitialized) {
                    if (updatedLikes > 0L) {
                        tvMiniHeartCount.text = NovaMusicEngine.formatCompactMetric(updatedLikes)
                        tvMiniHeartCount.setTextColor(if (liked) SP_GREEN else SP_SUB)
                        tvMiniHeartCount.visibility = View.VISIBLE
                    } else {
                        tvMiniHeartCount.visibility = View.GONE
                    }
                }
                if (liked) {
                    NovaMotionEngine.burstSparks(ivNpHeart, SP_GREEN)
                } else {
                    ivNpHeart.animate().scaleX(0.84f).scaleY(0.84f).setDuration(90L).withEndAction {
                        ivNpHeart.animate().scaleX(1f).scaleY(1f).setDuration(120L).start()
                    }.start()
                }
                NovaMotionEngine.showGlassToast(
                    activity = activity,
                    message = if (liked) "Saved to Liked Songs" else "Removed from Liked",
                    accentColor = SP_GREEN,
                    bottomClearanceDp = 34
                )
            }
        }
        tvNpHeartCount = TextView(activity).apply {
            text = ""
            setTextColor(SP_SUB)
            textSize = 10f
            setTypeface(null, Typeface.BOLD)
            gravity = Gravity.CENTER
            includeFontPadding = false
            visibility = View.GONE
        }
        npHeartWrap.addView(ivNpHeart)
        npHeartWrap.addView(tvNpHeartCount)
        titleRow.addView(titleCol); titleRow.addView(npHeartWrap)
        npRootCol.addView(titleRow)

        // 4. Sleek Pure-White Spotify SeekBar + Time Labels
        seekNp = SeekBar(activity).apply {
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                topMargin = dp(18)
            }
            val bgTrack = GradientDrawable().apply { cornerRadius = dp(2).toFloat(); setColor(Color.parseColor("#3DFFFFFF")); setSize(-1, dp(4)) }
            val progTrack = GradientDrawable().apply { cornerRadius = dp(2).toFloat(); setColor(Color.WHITE); setSize(-1, dp(4)) }
            val layers = LayerDrawable(arrayOf(bgTrack, ClipDrawable(progTrack, Gravity.START, ClipDrawable.HORIZONTAL))).apply {
                setId(0, android.R.id.background); setId(1, android.R.id.progress)
            }
            progressDrawable = layers
            thumb = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(Color.WHITE); setSize(dp(13), dp(13)) }
            splitTrack = false
            setPadding(dp(6), dp(6), dp(6), dp(6))
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(sb: SeekBar?, p: Int, fromUser: Boolean) {
                    if (fromUser) tvNpElapsed.text = formatMs(p)
                }
                override fun onStartTrackingTouch(sb: SeekBar?) { npUserSeeking = true }
                override fun onStopTrackingTouch(sb: SeekBar?) {
                    npUserSeeking = false
                    sb?.let { NovaMusicEngine.seekTo(it.progress) }
                }
            })
        }
        npRootCol.addView(seekNp)

        val timeRow = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL }
        tvNpElapsed = TextView(activity).apply { text = "0:00"; setTextColor(SP_SUB); textSize = 11f; layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f) }
        tvNpTotal = TextView(activity).apply { text = "0:00"; setTextColor(SP_SUB); textSize = 11f }
        timeRow.addView(tvNpElapsed); timeRow.addView(tvNpTotal)
        npRootCol.addView(timeRow)

        // 5. Iconic Spotify Transport Bar: [Shuffle]  [Prev]  [64dp White Circle Play/Pause]  [Next]  [Repeat]
        val transRow = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                topMargin = dp(12)
            }
        }
        ivNpShuffle = ImageView(activity).apply {
            layoutParams = LinearLayout.LayoutParams(0, dp(36), 1f)
            setPadding(dp(7), dp(7), dp(7), dp(7))
            setImageDrawable(glyph("shuffle", SP_SUB))
            setOnClickListener {
                NovaMusicEngine.shuffleEnabled = !NovaMusicEngine.shuffleEnabled
                syncNowPlayingControls()
            }
        }
        val ivPrev = ImageView(activity).apply {
            layoutParams = LinearLayout.LayoutParams(0, dp(42), 1f)
            setPadding(dp(6), dp(6), dp(6), dp(6))
            setImageResource(android.R.drawable.ic_media_previous)
            setColorFilter(Color.WHITE)
            setOnClickListener { NovaMusicEngine.playPrevious(activity) }
        }
        val playCircle = FrameLayout(activity).apply {
            layoutParams = LinearLayout.LayoutParams(dp(64), dp(64))
            background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(Color.WHITE) }
            setOnClickListener { NovaMusicEngine.togglePlayPause(activity) }
        }
        ivNpPlayPause = ImageView(activity).apply {
            layoutParams = FrameLayout.LayoutParams(dp(28), dp(28), Gravity.CENTER)
            setImageResource(R.drawable.ic_play)
            setColorFilter(Color.BLACK)
        }
        npPlayLoadingSpinner = NovaSpiralLoaderView(activity, primaryColor = Color.parseColor("#0B0C10"), secondaryColor = SP_GREEN).apply {
            layoutParams = FrameLayout.LayoutParams(dp(30), dp(30), Gravity.CENTER)
            visibility = View.GONE
        }
        playCircle.addView(ivNpPlayPause)
        playCircle.addView(npPlayLoadingSpinner)

        val ivNext = ImageView(activity).apply {
            layoutParams = LinearLayout.LayoutParams(0, dp(42), 1f)
            setPadding(dp(6), dp(6), dp(6), dp(6))
            setImageResource(android.R.drawable.ic_media_next)
            setColorFilter(Color.WHITE)
            setOnClickListener { NovaSpotifyTasteEngine.playNextSmartOrQueued(activity) }
        }
        ivNpRepeat = ImageView(activity).apply {
            layoutParams = LinearLayout.LayoutParams(0, dp(36), 1f)
            setPadding(dp(7), dp(7), dp(7), dp(7))
            setImageDrawable(glyph("repeat", SP_SUB))
            setOnClickListener {
                NovaMusicEngine.repeatOneEnabled = !NovaMusicEngine.repeatOneEnabled
                syncNowPlayingControls()
            }
        }
        applySmoothSpring(ivPrev, 0.86f)
        applySmoothSpring(playCircle, 0.91f)
        applySmoothSpring(ivNext, 0.86f)
        transRow.addView(ivNpShuffle); transRow.addView(ivPrev); transRow.addView(playCircle); transRow.addView(ivNext); transRow.addView(ivNpRepeat)
        npRootCol.addView(transRow)

        // 6. Flagship Minimal 5-Icon Action Dock (Zero messy text pills!)
        val iconDock = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = GradientDrawable().apply {
                cornerRadius = dp(20).toFloat()
                setColor(Color.parseColor("#14FFFFFF"))
                setStroke(dp(1), Color.parseColor("#1EFFFFFF"))
            }
            setPadding(dp(8), dp(10), dp(8), dp(10))
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                topMargin = dp(22)
            }
        }

        fun makeDockAction(iconKind: String, initialLabel: String, onTap: () -> Unit): Triple<LinearLayout, ImageView, TextView> {
            val wrap = LinearLayout(activity).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                setOnClickListener { onTap() }
            }
            val iv = ImageView(activity).apply {
                layoutParams = LinearLayout.LayoutParams(dp(22), dp(22)).apply {
                    gravity = Gravity.CENTER_HORIZONTAL
                }
                setImageDrawable(glyph(iconKind, SP_SUB))
            }
            val tv = TextView(activity).apply {
                text = initialLabel
                setTextColor(SP_SUB)
                textSize = 9.5f
                setTypeface(null, Typeface.BOLD)
                gravity = Gravity.CENTER
                textAlignment = View.TEXT_ALIGNMENT_CENTER
                maxLines = 1
                ellipsize = TextUtils.TruncateAt.END
                setPadding(dp(2), dp(5), dp(2), 0)
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            }
            applySmoothSpring(wrap, 0.88f)
            wrap.addView(iv)
            wrap.addView(tv)
            return Triple(wrap, iv, tv)
        }

        val (qWrap, qIv, qTv) = makeDockAction("queue", "Queue") { showEditableQueueSheet() }
        ivNpQueueAct = qIv; tvNpQueueLbl = qTv

        val (slWrap, slIv, slTv) = makeDockAction("clock", "Timer") {
            onCycleSleepTimer()
            syncNowPlayingControls()
        }
        ivNpSleepAct = slIv; tvNpSleepLbl = slTv

        val (fxWrap, fxIv, fxTv) = makeDockAction("sliders", "EQ") {
            onCycleSoundFx()
            syncNowPlayingControls()
        }
        ivNpFxAct = fxIv; tvNpFxLbl = fxTv

        val (auWrap, auIv, auTv) = makeDockAction("eq_bars", "Auto") {
            onToggleAutoNext()
            syncNowPlayingControls()
        }
        ivNpAutoAct = auIv; tvNpAutoLbl = auTv

        val (svWrap, svIv, _) = makeDockAction("download", "Save") {
            NovaMusicEngine.currentTrack?.let { onDownloadTrack(it) }
        }
        btnNpSaveWrap = svWrap; ivNpSaveAct = svIv

        iconDock.addView(qWrap)
        iconDock.addView(slWrap)
        iconDock.addView(fxWrap)
        iconDock.addView(auWrap)
        iconDock.addView(svWrap)
        npRootCol.addView(iconDock)

        // 7. SCROLL BELOW PLAYER: LIVE TIME-SYNCED SPOTIFY LYRICS CARD (Tap any line to seek!)
        npLyricsCard = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            visibility = View.GONE
            background = GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                intArrayOf(Color.parseColor("#FF1D4635"), Color.parseColor("#FF142E23"))
            ).apply {
                cornerRadius = dp(20).toFloat()
                setStroke(dp(1), Color.parseColor("#2AFFFFFF"))
            }
            setPadding(dp(16), dp(14), dp(16), dp(14))
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                topMargin = dp(24)
            }
        }
        val lyrHead = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        lyrHead.addView(TextView(activity).apply {
            text = "Lyrics"
            setTextColor(Color.WHITE); textSize = 16.5f; setTypeface(null, Typeface.BOLD)
        })
        tvNpLyricsBadge = TextView(activity).apply {
            text = "SYNCED"
            setTextColor(Color.BLACK); textSize = 8.5f; setTypeface(null, Typeface.BOLD); letterSpacing = 0.08f
            background = GradientDrawable().apply { cornerRadius = dp(8).toFloat(); setColor(SP_GREEN) }
            setPadding(dp(7), dp(2), dp(7), dp(2))
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { marginStart = dp(8) }
            visibility = View.GONE
        }
        lyrHead.addView(tvNpLyricsBadge)
        lyrHead.addView(View(activity).apply { layoutParams = LinearLayout.LayoutParams(0, 1, 1f) })
        tvNpLyricsToggle = makeSmallPillBtn("Expand", Color.parseColor("#33000000"), Color.WHITE) {
            npLyricsExpanded = !npLyricsExpanded
            if (npSyncedLines.isNotEmpty()) {
                npLyricsScroll.layoutParams = npLyricsScroll.layoutParams.apply {
                    height = dp(if (npLyricsExpanded) 390 else 230)
                }
            } else {
                tvNpLyricsBody.maxLines = if (npLyricsExpanded) 200 else 10
            }
            tvNpLyricsToggle.text = if (npLyricsExpanded) "Collapse" else "Expand"
        }
        lyrHead.addView(tvNpLyricsToggle)

        npLyricsScroll = ScrollView(activity).apply {
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(230)).apply { topMargin = dp(10) }
            isVerticalScrollBarEnabled = false
            overScrollMode = View.OVER_SCROLL_NEVER
            visibility = View.GONE
            setOnTouchListener { v, ev ->
                v.parent?.requestDisallowInterceptTouchEvent(ev.actionMasked != MotionEvent.ACTION_UP && ev.actionMasked != MotionEvent.ACTION_CANCEL)
                false
            }
        }
        npSyncedLyricsCol = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, dp(4), 0, dp(36))
        }
        npLyricsScroll.addView(npSyncedLyricsCol)

        tvNpLyricsBody = TextView(activity).apply {
            setTextColor(Color.parseColor("#F1F5F9"))
            textSize = 16.5f
            setTypeface(null, Typeface.BOLD)
            setLineSpacing(dp(6).toFloat(), 1.2f)
            maxLines = 10
            ellipsize = TextUtils.TruncateAt.END
            setPadding(0, dp(10), 0, 0)
            visibility = View.GONE
        }
        npLyricsCard.addView(lyrHead)
        npLyricsCard.addView(npLyricsScroll)
        npLyricsCard.addView(tvNpLyricsBody)
        npRootCol.addView(npLyricsCard)

        // 8. SCROLL BELOW PLAYER: FULL SONG INFO & CREDITS CARD (Always visible!)
        val infoCard = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            background = GradientDrawable().apply { cornerRadius = dp(18).toFloat(); setColor(SP_CARD) }
            setPadding(dp(16), dp(14), dp(16), dp(16))
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                topMargin = dp(18)
            }
        }
        infoCard.addView(TextView(activity).apply {
            text = "About This Track"
            setTextColor(Color.WHITE); textSize = 16f; setTypeface(null, Typeface.BOLD)
            setPadding(0, 0, 0, dp(8))
        })
        npInfoBody = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL }
        infoCard.addView(npInfoBody)
        npRootCol.addView(infoCard)

        // 9. SCROLL BELOW PLAYER: INLINE UP NEXT PREVIEW CARD
        val upCard = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            background = GradientDrawable().apply { cornerRadius = dp(18).toFloat(); setColor(SP_CARD) }
            setPadding(dp(16), dp(14), dp(16), dp(14))
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                topMargin = dp(14)
            }
        }
        val upHead = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        upHead.addView(TextView(activity).apply {
            text = "Up Next"
            setTextColor(Color.WHITE); textSize = 16f; setTypeface(null, Typeface.BOLD)
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        })
        upHead.addView(makeSmallPillBtn("Edit Queue", SP_CARD_2, SP_GREEN) { showEditableQueueSheet() })
        upCard.addView(upHead)
        npUpNextMini = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(8) }
        }
        upCard.addView(npUpNextMini)
        npRootCol.addView(upCard)

        npScroll.addView(npRootCol)
        npOverlay.addView(npScroll)
    }

    fun openNowPlaying() {
        val track = NovaMusicEngine.currentTrack
        if (track == null) {
            Toast.makeText(activity, "Play any song first!", Toast.LENGTH_SHORT).show()
            return
        }
        npVisible = true
        updateNowPlayingAll(track, NovaMusicEngine.isPlaying)
        npScroll.scrollTo(0, 0)
        npOverlay.visibility = View.VISIBLE
        npOverlay.translationY = activity.resources.displayMetrics.heightPixels * 0.18f
        npOverlay.alpha = 0f
        npOverlay.animate().translationY(0f).alpha(1f).setDuration(210L).setInterpolator(DecelerateInterpolator()).start()
        mainHandler.removeCallbacks(progressTicker)
        if (NovaMusicEngine.isPlaying) mainHandler.post(progressTicker)
    }

    fun closeNowPlaying() {
        if (!npVisible) return
        npVisible = false
        npOverlay.animate()
            .translationY(activity.resources.displayMetrics.heightPixels * 0.18f)
            .alpha(0f)
            .setDuration(165L)
            .withEndAction {
                npOverlay.visibility = View.GONE
                npOverlay.translationY = 0f
            }.start()
    }

    private fun updateNowPlayingAll(track: NovaTrack?, playing: Boolean) {
        if (track == null) return
        val loading = NovaMusicEngine.isLoading
        tvNpTitle.text = track.title
        tvNpArtist.text = if (loading) "Buffering HD stream..." else track.artist
        tvNpContextSub.text = NovaSpotifyTasteEngine.getTasteBadgeText(activity)
        NovaMotionEngine.morphPlayPause(ivNpPlayPause, if (playing) R.drawable.ic_pause else R.drawable.ic_play)
        ivNpPlayPause.visibility = if (loading) View.GONE else View.VISIBLE
        npPlayLoadingSpinner.visibility = if (loading) View.VISIBLE else View.GONE
        npArtLoaderShowRunnable?.let { mainHandler.removeCallbacks(it) }
        npArtLoaderShowRunnable = null
        if (loading) {
            if (npArtLoadingOverlay.visibility != View.VISIBLE) {
                // 220ms grace delay: instant / pre-loaded / crossfaded songs NEVER flash the buffering pill!
                val showTask = Runnable {
                    if (NovaMusicEngine.isLoading && npVisible) {
                        npArtLoadingOverlay.visibility = View.VISIBLE
                        npArtLoadingOverlay.alpha = 0f
                        npArtLoadingOverlay.translationY = dp(8).toFloat()
                        npArtLoadingOverlay.animate().cancel()
                        npArtLoadingOverlay.animate().alpha(1f).translationY(0f).setDuration(150L).setInterpolator(DecelerateInterpolator()).start()
                    }
                }
                npArtLoaderShowRunnable = showTask
                mainHandler.postDelayed(showTask, 220L)
            }
        } else if (npArtLoadingOverlay.visibility == View.VISIBLE) {
            npArtLoadingOverlay.animate().cancel()
            npArtLoadingOverlay.animate().alpha(0f).translationY(dp(6).toFloat()).setDuration(120L).withEndAction {
                if (!NovaMusicEngine.isLoading) {
                    npArtLoadingOverlay.visibility = View.GONE
                    npArtLoadingOverlay.translationY = 0f
                }
            }.start()
        }
        val liked = prefs.isTrackLiked(track.id)
        ivNpHeart.setImageDrawable(glyph(if (liked) "heart" else "heart_outline", if (liked) SP_GREEN else Color.WHITE))
        fun applyNpStatsUi(meta: NovaTrackRichMeta?, likeCnt: Long) {
            tvNpHeartCount.visibility = View.GONE
            val pCnt = meta?.playCount ?: 0L
            if (pCnt > 0L) {
                tvNpStatsLine.text = "\u25B6 ${NovaMusicEngine.formatPlayCountShort(pCnt)}"
                tvNpStatsLine.visibility = View.VISIBLE
            } else {
                tvNpStatsLine.visibility = View.GONE
            }
        }
        applyNpStatsUi(NovaMusicEngine.getTrackRichMeta(track.id), NovaMusicEngine.getTrackEffectiveLikeCount(activity, track.id))
        if (!track.isLocal) {
            val reqTrackId = track.id
            NovaMusicEngine.fetchSongStatsAndLikesAsync(activity, track) { freshMeta, freshLikes ->
                if (NovaMusicEngine.currentTrack?.id == reqTrackId && !activity.isFinishing && !activity.isDestroyed) {
                    applyNpStatsUi(freshMeta, freshLikes)
                    if (::tvMiniHeartCount.isInitialized) {
                        tvMiniHeartCount.visibility = View.GONE
                    }
                }
            }
        }
        btnNpSaveWrap.visibility = if (track.isLocal) View.GONE else View.VISIBLE
        if (npLastArtTrackId != track.id) {
            npLastArtTrackId = track.id
            loadTrackThumb(ivNpArt, track, 560)
        }

        val pos = NovaMusicEngine.getCurrentPositionMs()
        val dur = NovaMusicEngine.getDurationMs().coerceAtLeast(1)
        seekNp.max = dur
        if (!npUserSeeking) seekNp.progress = pos.coerceIn(0, dur)
        tvNpElapsed.text = formatMs(pos)
        tvNpTotal.text = formatMs(dur)

        syncNowPlayingControls()
        val qSig = "${track.id}|${NovaSpotifyTasteEngine.getManualQueue().size}|${NovaSpotifyTasteEngine.getSmartUpNextPreview().firstOrNull()?.id}"
        if (qSig != npLastMetaSig) {
            npLastMetaSig = qSig
            syncNowPlayingMetaAndQueue()
        }

        // Fetch Live Time-Synced Lyrics once per track! (Auto-hides if unavailable!)
        if (track.id != npLastLyricsTrackId) {
            npLastLyricsTrackId = track.id
            npLyricsExpanded = false
            npActiveLyricIdx = -1
            npSyncedLines = emptyList()
            npSyncedLineViews.clear()
            npSyncedLyricsCol.removeAllViews()
            npLyricsCard.visibility = View.GONE
            npLyricsScroll.visibility = View.GONE
            tvNpLyricsBody.visibility = View.GONE
            tvNpLyricsBadge.visibility = View.GONE
            tvNpLyricsToggle.text = "Expand"
            val reqId = track.id
            NovaSpotifyTasteEngine.fetchSyncedLyricsForTrack(track.title, track.artist, dur / 1000, track.id) { payload ->
                if (reqId != npLastLyricsTrackId) return@fetchSyncedLyricsForTrack
                if (payload == null) {
                    npLyricsCard.visibility = View.GONE
                    return@fetchSyncedLyricsForTrack
                }
                if (payload.synced.isNotEmpty()) {
                    npSyncedLines = payload.synced
                    npSyncedLineViews.clear()
                    npSyncedLyricsCol.removeAllViews()
                    tvNpLyricsBadge.visibility = View.VISIBLE
                    npLyricsScroll.visibility = View.VISIBLE
                    tvNpLyricsBody.visibility = View.GONE
                    npLyricsScroll.layoutParams = npLyricsScroll.layoutParams.apply { height = dp(230) }
                    for (line in payload.synced) {
                        val tv = TextView(activity).apply {
                            text = line.text
                            setTextColor(Color.parseColor("#78FFFFFF"))
                            textSize = 15.5f
                            setTypeface(null, Typeface.BOLD)
                            setLineSpacing(dp(3).toFloat(), 1.15f)
                            setPadding(dp(2), dp(6), dp(2), dp(6))
                            setOnClickListener {
                                NovaMusicEngine.seekTo(line.timeMs)
                                updateActiveSyncedLyric(line.timeMs)
                            }
                        }
                        npSyncedLineViews.add(tv)
                        npSyncedLyricsCol.addView(tv)
                    }
                    npLyricsCard.visibility = View.VISIBLE
                    updateActiveSyncedLyric(NovaMusicEngine.getCurrentPositionMs())
                } else if (payload.plain.isNotBlank()) {
                    tvNpLyricsBadge.visibility = View.GONE
                    npLyricsScroll.visibility = View.GONE
                    tvNpLyricsBody.visibility = View.VISIBLE
                    tvNpLyricsBody.maxLines = 10
                    tvNpLyricsBody.text = payload.plain
                    npLyricsCard.visibility = View.VISIBLE
                }
            }
        } else if (npSyncedLines.isNotEmpty()) {
            updateActiveSyncedLyric(pos)
        }
    }

    private fun updateActiveSyncedLyric(positionMs: Int) {
        if (npSyncedLines.isEmpty() || npSyncedLineViews.isEmpty()) return
        var active = -1
        val targetMs = positionMs + 220
        for (i in npSyncedLines.indices) {
            if (npSyncedLines[i].timeMs <= targetMs) active = i else break
        }
        if (active == npActiveLyricIdx) return
        val prev = npActiveLyricIdx
        npActiveLyricIdx = active

        if (prev in npSyncedLineViews.indices) {
            val pv = npSyncedLineViews[prev]
            pv.setTextColor(Color.parseColor("#6EFFFFFF"))
            pv.textSize = 15.5f
        }
        if (active in npSyncedLineViews.indices) {
            val av = npSyncedLineViews[active]
            av.setTextColor(Color.WHITE)
            av.textSize = 18.2f
            av.post {
                val targetY = (av.top - (npLyricsScroll.height / 3)).coerceAtLeast(0)
                npLyricsScroll.smoothScrollTo(0, targetY)
            }
        }
    }

    private fun syncNowPlayingControls() {
        ivNpShuffle.setImageDrawable(glyph("shuffle", if (NovaMusicEngine.shuffleEnabled) SP_GREEN else SP_SUB))
        ivNpRepeat.setImageDrawable(glyph("repeat", if (NovaMusicEngine.repeatOneEnabled) SP_GREEN else SP_SUB))

        val qCnt = NovaSpotifyTasteEngine.getManualQueue().size
        val qCol = if (qCnt > 0) SP_GREEN else Color.WHITE
        ivNpQueueAct.setImageDrawable(glyph("queue", qCol))
        tvNpQueueLbl.text = if (qCnt > 0) "Queue ($qCnt)" else "Queue"
        tvNpQueueLbl.setTextColor(if (qCnt > 0) SP_GREEN else SP_SUB)

        val remMs = NovaMusicEngine.getSleepTimerRemainingMs()
        val slActive = remMs > 0L
        ivNpSleepAct.setImageDrawable(glyph("clock", if (slActive) SP_GREEN else Color.WHITE))
        tvNpSleepLbl.text = if (slActive) "${((remMs + 59_000L) / 60_000L)}m" else "Timer"
        tvNpSleepLbl.setTextColor(if (slActive) SP_GREEN else SP_SUB)

        val fxActive = NovaMusicEngine.activeSoundPreset != NovaMusicEngine.FX_NORMAL
        val fxCol = if (fxActive) Color.parseColor("#C4B5FD") else Color.WHITE
        ivNpFxAct.setImageDrawable(glyph("sliders", fxCol))
        tvNpFxLbl.text = if (fxActive) NovaMusicEngine.getSoundPresetLabel() else "EQ"
        tvNpFxLbl.setTextColor(if (fxActive) Color.parseColor("#C4B5FD") else SP_SUB)

        val autoOn = prefs.musicAutoNextSimilar
        ivNpAutoAct.setImageDrawable(glyph("eq_bars", if (autoOn) SP_GREEN else SP_SUB))
        tvNpAutoLbl.text = "Auto"
        tvNpAutoLbl.setTextColor(if (autoOn) SP_GREEN else SP_SUB)

        ivNpSaveAct.setImageDrawable(glyph("download", Color.parseColor("#7DD3FC")))
    }

    private fun syncNowPlayingMetaAndQueue() {
        val track = NovaMusicEngine.currentTrack ?: return
        npInfoBody.removeAllViews()

        val lang = NovaSpotifyTasteEngine.detectLanguage(track.title, track.artist).let { if (it == "UNKNOWN") "Detected Auto" else it }
        val mood = NovaSpotifyTasteEngine.moodLabel(NovaSpotifyTasteEngine.detectMood(track.title, track.artist))
        val isOff = !track.isLocal && NovaMusicEngine.isTrackCachedOffline(activity, track)
        val sourceStr = when {
            track.isLocal -> "Local Phone Audio"
            isOff -> "Offline Cached HD"
            else -> "Online Stream HD"
        }

        fun addInfoRow(k: String, v: String) {
            val r = LinearLayout(activity).apply {
                orientation = LinearLayout.HORIZONTAL
                setPadding(0, dp(4), 0, dp(4))
            }
            r.addView(TextView(activity).apply {
                text = k; setTextColor(SP_SUB); textSize = 12f
                layoutParams = LinearLayout.LayoutParams(dp(96), ViewGroup.LayoutParams.WRAP_CONTENT)
            })
            r.addView(TextView(activity).apply {
                text = v; setTextColor(Color.WHITE); textSize = 12.5f; setTypeface(null, Typeface.BOLD)
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            })
            npInfoBody.addView(r)
        }
        val rMeta = NovaMusicEngine.getTrackRichMeta(track.id)
        val titleWithExplicit = if (rMeta?.isExplicit == true) "${track.title}  [E]" else track.title
        addInfoRow("Title", titleWithExplicit)
        addInfoRow("Artist", track.artist)
        if (rMeta != null) {
            if (rMeta.albumName.isNotBlank()) {
                val albRow = LinearLayout(activity).apply {
                    orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                    setPadding(0, dp(4), 0, dp(4))
                    if (rMeta.albumId.isNotBlank()) {
                        setOnClickListener {
                            closeNowPlaying()
                            openAlbumDetail(NovaAlbum(rMeta.albumId, rMeta.albumName, track.artist, track.artworkUrl, rMeta.year))
                        }
                    }
                }
                albRow.addView(TextView(activity).apply {
                    text = "Album"; setTextColor(SP_SUB); textSize = 12f
                    layoutParams = LinearLayout.LayoutParams(dp(96), ViewGroup.LayoutParams.WRAP_CONTENT)
                })
                albRow.addView(TextView(activity).apply {
                    text = if (rMeta.albumId.isNotBlank()) "${rMeta.albumName}  ›" else rMeta.albumName
                    setTextColor(if (rMeta.albumId.isNotBlank()) Color.parseColor("#7DD3FC") else Color.WHITE)
                    textSize = 12.5f; setTypeface(null, Typeface.BOLD)
                    layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                })
                npInfoBody.addView(albRow)
            }
            val playsStr = NovaMusicEngine.formatPlayCountShort(rMeta.playCount)
            val likesCntInfo = NovaMusicEngine.getTrackEffectiveLikeCount(activity, track.id)
            val likesStr = NovaMusicEngine.formatLikeCountShort(likesCntInfo)
            val popLine = listOf(playsStr, likesStr).filter { it.isNotBlank() }.joinToString("  •  ")
            if (popLine.isNotBlank()) addInfoRow("Stats", popLine)
            val statsLine = listOfNotNull(
                rMeta.year.takeIf { it.isNotBlank() },
                rMeta.label.takeIf { it.isNotBlank() }
            ).joinToString("  •  ")
            if (statsLine.isNotBlank()) addInfoRow("Release", statsLine)
            if (rMeta.musicDirectors.isNotBlank()) addInfoRow("Music", rMeta.musicDirectors)
            if (rMeta.lyricists.isNotBlank()) addInfoRow("Lyrics By", rMeta.lyricists)
        }
        addInfoRow("Language", lang)
        addInfoRow("Mood", mood)
        addInfoRow("Audio", "$sourceStr  •  ${NovaPremiumSystem.getAudioQualityShortTag(activity)}")
        addInfoRow("Taste Mix", NovaSpotifyTasteEngine.getTasteBadgeText(activity))

        // Clean About This Track card (Owner Playlist lives strictly inside 3-dots menu!)

        // Inline Next 3 Songs Preview
        npUpNextMini.removeAllViews()
        val combined = NovaSpotifyTasteEngine.getManualQueue() + NovaSpotifyTasteEngine.getSmartUpNextPreview()
        if (combined.isEmpty()) {
            npUpNextMini.addView(TextView(activity).apply {
                text = "Tap '+Q' on any song to queue it next."
                setTextColor(SP_SUB); textSize = 12f
            })
        } else {
            val manSize = NovaSpotifyTasteEngine.getManualQueue().size
            combined.take(3).forEachIndexed { idx, t ->
                val r = LinearLayout(activity).apply {
                    orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                    setPadding(0, dp(5), 0, dp(5))
                    setOnClickListener {
                        if (idx < manSize) NovaSpotifyTasteEngine.removeFromManualQueue(idx)
                        NovaSpotifyTasteEngine.playTrackWithSmartQueue(activity, t)
                    }
                }
                val iv = ImageView(activity).apply { layoutParams = LinearLayout.LayoutParams(dp(38), dp(38)).apply { marginEnd = dp(10) }; scaleType = ImageView.ScaleType.CENTER_CROP }
                clipRounded(iv, 5); loadTrackThumb(iv, t, 90)
                val c = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL; layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f) }
                c.addView(TextView(activity).apply { text = t.title; setTextColor(Color.WHITE); textSize = 13f; setTypeface(null, Typeface.BOLD); maxLines = 1; ellipsize = TextUtils.TruncateAt.END })
                c.addView(TextView(activity).apply { text = "${if (idx < manSize) "Queued • " else "Auto • "}${t.artist}"; setTextColor(if (idx < manSize) SP_GREEN else SP_SUB); textSize = 10.8f; maxLines = 1; ellipsize = TextUtils.TruncateAt.END })
                r.addView(iv); r.addView(c)
                npUpNextMini.addView(r)
            }
        }
    }

    // ================= FLOATING SPOTIFY MINI-PLAYER + SPOTIFY BOTTOM BAR =================

    private fun buildSpotifyMiniPlayer(): LinearLayout {
        val miniFrost = NovaChatEngine.LiveFrostedGlassDrawable(
            hostProvider = { if (::miniBar.isInitialized) miniBar else null },
            backdropSources = { activeMusicBackdropViews() },
            cornerRadiusPx = dp(16).toFloat(),
            tintColor = Color.parseColor("#80141824"),
            strokeColor = Color.parseColor("#34FFFFFF"),
            strokeWidthPx = dp(1).toFloat(),
            blurRadius = 4,
            downscale = 0.20f
        )
        miniBarFrostedGlass = miniFrost
        musicFrostedDrawables.add(miniFrost)
        miniBar = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            visibility = View.GONE
            background = miniFrost
            elevation = 0f
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                setMargins(dp(12), dp(2), dp(12), dp(7))
            }
            setOnClickListener { openNowPlaying() }
        }

        // Smooth Left / Right Swipe-to-Dismiss on Spotify Mini-Player (preserves all button taps!)
        var miniSwipeDownX = 0f
        var miniSwipeDownY = 0f
        var miniSwipeDownMs = 0L
        var miniSwiping = false
        val miniTouchSlop = android.view.ViewConfiguration.get(activity).scaledTouchSlop
        miniBar.setOnTouchListener { v, ev ->
            when (ev.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    miniSwipeDownX = ev.rawX
                    miniSwipeDownY = ev.rawY
                    miniSwipeDownMs = System.currentTimeMillis()
                    miniSwiping = false
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = ev.rawX - miniSwipeDownX
                    val dy = ev.rawY - miniSwipeDownY
                    if (!miniSwiping && kotlin.math.abs(dx) > miniTouchSlop && kotlin.math.abs(dx) > kotlin.math.abs(dy) * 1.15f) {
                        miniSwiping = true
                        v.parent?.requestDisallowInterceptTouchEvent(true)
                    }
                    if (miniSwiping) {
                        v.translationX = dx
                        val w = v.width.coerceAtLeast(1).toFloat()
                        v.alpha = (1f - (kotlin.math.abs(dx) / (w * 0.85f))).coerceIn(0.16f, 1f)
                    }
                    true
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    val dx = ev.rawX - miniSwipeDownX
                    val dt = (System.currentTimeMillis() - miniSwipeDownMs).coerceAtLeast(1L)
                    if (miniSwiping) {
                        miniSwiping = false
                        val w = v.width.coerceAtLeast(dp(240)).toFloat()
                        val shouldDismiss = kotlin.math.abs(dx) > w * 0.28f || (kotlin.math.abs(dx) > dp(48) && dt < 230L)
                        if (shouldDismiss) {
                            v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                            val targetX = if (dx >= 0f) (w + dp(36)) else -(w + dp(36))
                            v.animate()
                                .translationX(targetX)
                                .alpha(0f)
                                .setDuration(175L)
                                .setInterpolator(DecelerateInterpolator())
                                .withEndAction {
                                    v.visibility = View.GONE
                                    v.translationX = 0f
                                    v.alpha = 1f
                                    NovaMusicEngine.stopAndRelease(activity)
                                }
                                .start()
                        } else {
                            v.animate()
                                .translationX(0f)
                                .alpha(1f)
                                .setDuration(200L)
                                .setInterpolator(OvershootInterpolator(1.2f))
                                .start()
                        }
                    } else if (ev.actionMasked == MotionEvent.ACTION_UP) {
                        openNowPlaying()
                    }
                    true
                }
                else -> false
            }
        }

        val row = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(8), dp(7), dp(8), dp(7))
        }
        ivMiniCover = ImageView(activity).apply {
            layoutParams = LinearLayout.LayoutParams(dp(42), dp(42)).apply { marginEnd = dp(10) }
            scaleType = ImageView.ScaleType.CENTER_CROP
        }
        clipRounded(ivMiniCover, 5)

        val col = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        tvMiniTitle = TextView(activity).apply { text = "Nothing Playing"; setTextColor(Color.WHITE); textSize = 13f; setTypeface(null, Typeface.BOLD); maxLines = 1; ellipsize = TextUtils.TruncateAt.END }
        tvMiniArtist = TextView(activity).apply { text = ""; setTextColor(SP_SUB); textSize = 11f; maxLines = 1; ellipsize = TextUtils.TruncateAt.END }
        col.addView(tvMiniTitle); col.addView(tvMiniArtist)

        val miniHeartWrap = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { marginEnd = dp(3) }
        }
        btnMiniHeart = ImageView(activity).apply {
            layoutParams = LinearLayout.LayoutParams(dp(30), dp(28))
            setPadding(dp(5), dp(4), dp(5), dp(3))
            setImageDrawable(glyph("heart_outline", SP_SUB))
            setOnClickListener {
                val t = NovaMusicEngine.currentTrack ?: return@setOnClickListener
                val liked = prefs.toggleLikedTrack(t)
                NovaSpotifyTasteEngine.recordExplicitLike(activity, t, liked)
                btnMiniHeart.setImageDrawable(glyph(if (liked) "heart" else "heart_outline", if (liked) SP_GREEN else SP_SUB))
                val updatedLikes = NovaMusicEngine.getTrackEffectiveLikeCount(activity, t.id)
                if (updatedLikes > 0L) {
                    tvMiniHeartCount.text = NovaMusicEngine.formatCompactMetric(updatedLikes)
                    tvMiniHeartCount.setTextColor(if (liked) SP_GREEN else SP_SUB)
                    tvMiniHeartCount.visibility = View.VISIBLE
                } else {
                    tvMiniHeartCount.visibility = View.GONE
                }
                if (liked) NovaMotionEngine.burstSparks(btnMiniHeart, SP_GREEN)
                NovaMotionEngine.showGlassToast(
                    activity = activity,
                    message = if (liked) "Saved to Liked Songs" else "Removed from Liked",
                    accentColor = SP_GREEN,
                    bottomClearanceDp = 176
                )
            }
        }
        tvMiniHeartCount = TextView(activity).apply {
            text = ""
            setTextColor(SP_SUB)
            textSize = 8.4f
            setTypeface(null, Typeface.BOLD)
            gravity = Gravity.CENTER
            includeFontPadding = false
            visibility = View.GONE
        }
        miniHeartWrap.addView(btnMiniHeart)
        miniHeartWrap.addView(tvMiniHeartCount)
        val miniPlayBox = FrameLayout(activity).apply {
            layoutParams = LinearLayout.LayoutParams(dp(34), dp(34)).apply { marginEnd = dp(2) }
            setOnClickListener { NovaMusicEngine.togglePlayPause(activity) }
        }
        btnMiniPlay = ImageView(activity).apply {
            layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
            setPadding(dp(7), dp(7), dp(7), dp(7))
            setImageResource(R.drawable.ic_play)
            setColorFilter(Color.WHITE)
        }
        miniPlaySpinner = NovaSpiralLoaderView(activity, primaryColor = SP_GREEN, secondaryColor = Color.WHITE).apply {
            layoutParams = FrameLayout.LayoutParams(dp(22), dp(22), Gravity.CENTER)
            visibility = View.GONE
        }
        miniPlayBox.addView(btnMiniPlay)
        miniPlayBox.addView(miniPlaySpinner)
        val btnMiniNext = ImageView(activity).apply {
            layoutParams = LinearLayout.LayoutParams(dp(30), dp(30))
            setPadding(dp(5), dp(5), dp(5), dp(5))
            setImageResource(android.R.drawable.ic_media_next)
            setColorFilter(Color.WHITE)
            setOnClickListener { NovaSpotifyTasteEngine.playNextSmartOrQueued(activity) }
        }
        row.addView(ivMiniCover); row.addView(col); row.addView(miniHeartWrap); row.addView(miniPlayBox); row.addView(btnMiniNext)

        // GPU-only scaleX hairline bar (0% layout pass overhead!)
        miniProgressTrack = FrameLayout(activity).apply {
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(2)).apply {
                marginStart = dp(8); marginEnd = dp(8)
            }
            setBackgroundColor(Color.parseColor("#33FFFFFF"))
        }
        miniProgressFill = View(activity).apply {
            layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
            setBackgroundColor(SP_GREEN)
            pivotX = 0f
            scaleX = 0.01f
        }
        miniProgressTrack.addView(miniProgressFill)

        miniBar.addView(row)
        miniBar.addView(miniProgressTrack)
        return miniBar
    }

    private fun updateMiniPlayer(track: NovaTrack?, playing: Boolean) {
        if (track == null) {
            miniBar.visibility = View.GONE
            mainHandler.removeCallbacks(progressTicker)
            return
        }
        val wasHidden = miniBar.visibility != View.VISIBLE
        miniBar.translationX = 0f
        miniBar.alpha = 1f
        miniBar.visibility = View.VISIBLE
        if (wasHidden || lastMiniBlurTrackId != track.id) {
            lastMiniBlurTrackId = track.id
            miniBar.post { miniBarFrostedGlass?.scheduleRefresh(true) }
        }
        val loading = NovaMusicEngine.isLoading
        tvMiniTitle.text = track.title
        tvMiniArtist.text = if (loading) "Loading stream..." else track.artist
        val liked = prefs.isTrackLiked(track.id)
        btnMiniHeart.setImageDrawable(glyph(if (liked) "heart" else "heart_outline", if (liked) SP_GREEN else SP_SUB))
        tvMiniHeartCount.visibility = View.GONE
        val miniPlays = NovaMusicEngine.getTrackRichMeta(track.id)?.playCount ?: 0L
        if (!loading && miniPlays > 0L) {
            tvMiniArtist.text = "${track.artist}  •  \u25B6 ${NovaMusicEngine.formatCompactMetric(miniPlays)}"
        }
        NovaMotionEngine.morphPlayPause(btnMiniPlay, if (playing) R.drawable.ic_pause else R.drawable.ic_play)
        btnMiniPlay.visibility = if (loading) View.GONE else View.VISIBLE
        miniPlaySpinner.visibility = if (loading) View.VISIBLE else View.GONE
        if (lastMiniCoverTrackId != track.id) {
            lastMiniCoverTrackId = track.id
            loadTrackThumb(ivMiniCover, track, 100)
        }
        mainHandler.removeCallbacks(progressTicker)
        if (playing && (rootOverlay.visibility == View.VISIBLE || npVisible)) {
            mainHandler.post(progressTicker)
        }
    }

    private fun buildSpotifyBottomBar(): LinearLayout {
        // Floating Rounded Smoked-Glass Capsule Dock (zero flat plane line!)
        val outer = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.TRANSPARENT)
            setPadding(dp(12), dp(2), dp(12), dp(12))
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        }

        val barFrost = NovaChatEngine.LiveFrostedGlassDrawable(
            hostProvider = { spBottomBarLinear },
            backdropSources = { activeMusicBackdropViews() },
            cornerRadiusPx = dp(26).toFloat(),
            tintColor = Color.parseColor("#7A121622"),
            strokeColor = Color.parseColor("#3DFFFFFF"),
            strokeWidthPx = dp(1).toFloat(),
            blurRadius = 4,
            downscale = 0.20f
        )
        bottomBarFrostedGlass = barFrost
        musicFrostedDrawables.add(barFrost)
        val bar = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = barFrost
            elevation = 0f
            setPadding(dp(10), dp(7), dp(10), dp(9))
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        }
        val items = listOf(
            Triple(0, "home", "Home"),
            Triple(1, "search", "Search"),
            Triple(2, "library", "Library"),
            Triple(99, "rooms", "Rooms")
        )
        navTabs.clear()
        for ((idx, glyphKey, label) in items) {
            val slot = LinearLayout(activity).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER_HORIZONTAL
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                setPadding(dp(4), dp(2), dp(4), dp(4))
                setOnClickListener {
                    if (idx == 99) {
                        if (!NovaPremiumSystem.canJoinLiveRooms(activity)) {
                            NovaPremiumSystem.showUpgradePromptDialog(
                                activity = activity,
                                featureTitle = "Live Music Rooms",
                                reason = "Listen together in real-time sync with friends! Join Live Rooms with Nova Pro, or Host & Create your own Rooms with Nova Ultra.",
                                recommendedTier = NovaPremiumSystem.TIER_PRO
                            ) {
                                NovaPremiumSystem.openPremiumPlansDialog(
                                    activity = activity,
                                    onUpdated = { if (subPage == 4) renderProfileTastePage() },
                                    onOpenAdminGrant = if (NovaPremiumSystem.isAdminUser()) onOpenAdminGivePremium else null
                                )
                            }
                        } else {
                            onOpenLiveRooms(0)
                        }
                    } else switchSubPage(idx)
                }
            }
            val indicator = View(activity).apply {
                layoutParams = LinearLayout.LayoutParams(dp(22), dp(3)).apply {
                    gravity = Gravity.CENTER_HORIZONTAL
                    bottomMargin = dp(5)
                }
                background = GradientDrawable().apply {
                    cornerRadius = dp(2).toFloat()
                    setColor(SP_GREEN)
                }
                alpha = 0f
                scaleX = 0.2f
            }
            val iv = ImageView(activity).apply {
                layoutParams = LinearLayout.LayoutParams(dp(22), dp(22)).apply {
                    gravity = Gravity.CENTER_HORIZONTAL
                }
                setImageDrawable(glyph(glyphKey, SP_SUB))
            }
            val tv = TextView(activity).apply {
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                    gravity = Gravity.CENTER_HORIZONTAL
                    topMargin = dp(4)
                }
                gravity = Gravity.CENTER
                maxLines = 1
                text = label
                textSize = 10.5f
                setTextColor(SP_SUB)
            }
            applySmoothSpring(slot, 0.90f)
            slot.addView(indicator)
            slot.addView(iv)
            slot.addView(tv)
            navTabs[idx] = NavTabHolder(slot, indicator, iv, tv)
            bar.addView(slot)
        }
        spBottomBarLinear = bar
        outer.addView(bar)
        return outer
    }

    private fun switchSubPage(target: Int) {
        val prevPage = subPage
        val changed = (prevPage != target)
        subPage = target
        pageHome.visibility = if (target == 0) View.VISIBLE else View.GONE
        if (target != 1) cancelSearchBarGlow()
        pageSearch.visibility = if (target == 1) View.VISIBLE else View.GONE
        pageLibrary.visibility = if (target == 2) View.VISIBLE else View.GONE
        pageOwnerDetail.visibility = if (target == 3) View.VISIBLE else View.GONE
        pageProfileTaste.visibility = if (target == 4) View.VISIBLE else View.GONE
        pageAlbumDetail.visibility = if (target == 5) View.VISIBLE else View.GONE

        if (changed) {
            val activeView: View = when (target) {
                0 -> pageHome; 1 -> pageSearch; 2 -> pageLibrary; 3 -> pageOwnerDetail; 4 -> pageProfileTaste; else -> pageAlbumDetail
            }
            val dir = if (target > prevPage) 1f else -1f
            activeView.animate().cancel()
            activeView.translationX = dir * dp(16).toFloat()
            activeView.animate().translationX(0f).setDuration(155L).setInterpolator(DecelerateInterpolator()).start()
        }

        val glyphIdle = mapOf(0 to "home", 1 to "search", 2 to "library", 99 to "rooms")
        val glyphActive = mapOf(0 to "home_filled", 1 to "search_filled", 2 to "library_filled", 99 to "rooms_filled")
        var activeNavSlot: View? = null
        for ((idx, h) in navTabs) {
            val active = (idx == target) || ((target == 3 || target == 4) && idx == 0) || (target == 5 && idx == 1)
            val key = if (active) (glyphActive[idx] ?: "home_filled") else (glyphIdle[idx] ?: "home")
            h.icon.setImageDrawable(glyph(key, if (active) Color.WHITE else SP_SUB))
            h.label.setTextColor(if (active) Color.WHITE else SP_SUB)
            h.label.setTypeface(null, if (active) Typeface.BOLD else Typeface.NORMAL)
            h.indicator.alpha = 0f
            if (active) activeNavSlot = h.slot
        }
        val barRef = spBottomBarLinear
        if (barRef != null && activeNavSlot != null) {
            NovaMotionEngine.ensureLiquidNavPill(barRef, SP_GREEN, pillWidthDp = 24, pillHeightDp = 3, topMarginDp = 4)?.let { pill ->
                NovaMotionEngine.slideLiquidPill(pill, activeNavSlot!!, barRef)
            }
        }
        when (target) {
            0 -> refreshHomeShelvesIfNeeded()
            1 -> {
                btnSearchApiAdmin?.visibility = if (NovaCloudHub.isCurrentUserAdmin()) View.VISIBLE else View.GONE
                renderSearchHistory()
            }
            2 -> renderLibraryContent()
            3 -> renderOwnerPlaylistDetail()
            4 -> renderProfileTastePage()
        }
        rootOverlay.postDelayed({ refreshMusicFrostedBlur(true) }, 170L)
    }

    private fun addEmptyNote(container: LinearLayout, msg: String) {
        container.addView(TextView(activity).apply {
            text = msg; setTextColor(SP_SUB); textSize = 12.5f; setPadding(dp(4), dp(14), dp(4), dp(14))
        })
    }

    private fun resolveArt(track: NovaTrack): Any? {
        val cached = NovaMusicEngine.getCachedArtPath(activity, track)
        if (!cached.isNullOrBlank()) {
            val exists = artFileExistsCache.getOrPut(cached) { File(cached).exists() }
            if (exists) return File(cached)
        }
        NovaSpotifyTasteEngine.resolveSavedLocalArtFile(activity, track)?.let { return it }
        if (!track.artworkUrl.isNullOrBlank()) return track.artworkUrl
        if (track.isLocal) return null // Signal loadTrackThumb to extract/fetch this downloaded song's own photo!
        return prefs.defaultMusicCoverUri?.takeIf { it.isNotBlank() }?.let { Uri.parse(it) }
    }

    private fun loadTrackThumb(iv: ImageView, track: NovaTrack, px: Int, cornerDp: Int = 0) {
        val syncArt = resolveArt(track)
        if (syncArt != null) {
            loadThumb(iv, syncArt, px, cornerDp)
            return
        }
        val fallbackUri = prefs.defaultMusicCoverUri?.takeIf { it.isNotBlank() }?.let { Uri.parse(it) }
        loadThumb(iv, fallbackUri, px, cornerDp)
        iv.setTag(R.id.ivAppCosmicBg, track.id)
        NovaSpotifyTasteEngine.resolveLocalTrackArtAsync(activity, track) { artFile ->
            if (!activity.isFinishing && !activity.isDestroyed && iv.getTag(R.id.ivAppCosmicBg) == track.id) {
                loadThumb(iv, artFile, px, cornerDp)
            }
        }
    }

    private fun loadThumb(iv: ImageView, src: Any?, px: Int, cornerDp: Int = 0) {
        try {
            val actual: Any = src ?: R.drawable.img_music_cover_default
            val tagKey = "$actual|$px|$cornerDp"
            if (iv.tag == tagKey && iv.drawable != null) return
            iv.tag = tagKey
            var req = Glide.with(activity)
                .load(actual)
                .override(px, px)
                .format(DecodeFormat.PREFER_RGB_565)
                .diskCacheStrategy(DiskCacheStrategy.RESOURCE)
                .dontAnimate()
            // On Android 12+ (API 31+), GPU RenderNode blur renders HARDWARE bitmaps natively with 0 RAM bloat!
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
                req = req.disallowHardwareConfig()
            }
            req = if (cornerDp > 0) {
                req.transform(CenterCrop(), RoundedCorners(dp(cornerDp)))
            } else {
                req.centerCrop()
            }
            req.error(R.drawable.img_music_cover_default).into(iv)
        } catch (_: Throwable) {
            iv.setImageResource(R.drawable.img_music_cover_default)
        }
    }

    private fun clipRounded(v: View, radiusDp: Int) {
        v.outlineProvider = sharedRoundedOutline(radiusDp)
        v.clipToOutline = true
    }

    private fun clipCircle(v: View) {
        v.outlineProvider = circleOutline
        v.clipToOutline = true
    }

    private fun formatMs(ms: Int): String {
        val totalSec = (ms / 1000).coerceAtLeast(0)
        return String.format(Locale.ENGLISH, "%d:%02d", totalSec / 60, totalSec % 60)
    }

    // ================= SILKY 2-WAY FINGER-GLIDE WAVE-PRESS + EDGE AUTO-SCROLL (0% SCROLL INTERFERENCE!) =================

    private inner class TactileWaveScrollView(ctx: Context) : ScrollView(ctx) {
        private val touchSlop = android.view.ViewConfiguration.get(ctx).scaledTouchSlop
        private val maxPullPx = dp(68).toFloat()
        private var activeWaveRow: View? = null
        private var downX = 0f
        private var downY = 0f
        private var downRawX = 0f
        private var downAtMs = 0L
        private var lastY = 0f
        private var horizontalLocked = false
        private var startedInHorizScroll = false
        private var elasticPullY = 0f
        var onSwipeRightToLeft: (() -> Unit)? = null

        private fun isTouchInsideHorizScroll(parent: ViewGroup, localX: Float, localY: Float): Boolean {
            for (i in 0 until parent.childCount) {
                val child = parent.getChildAt(i)
                if (child.visibility != View.VISIBLE) continue
                val cTop = child.top.toFloat() + child.translationY
                val cBot = child.bottom.toFloat() + child.translationY
                if (localY < cTop || localY > cBot) continue
                val cLeft = child.left.toFloat() + child.translationX
                val cRight = child.right.toFloat() + child.translationX
                if (localX < cLeft || localX > cRight) continue
                if (child is HorizontalScrollView) return true
                if (child is ViewGroup && isTouchInsideHorizScroll(child, localX - cLeft + child.scrollX, localY - cTop + child.scrollY)) {
                    return true
                }
            }
            return false
        }

        override fun onInterceptTouchEvent(ev: MotionEvent): Boolean {
            if (ev.actionMasked == MotionEvent.ACTION_MOVE) {
                val dxAbs = kotlin.math.abs(ev.x - downX)
                val dyAbs = kotlin.math.abs(ev.y - downY)
                if (horizontalLocked || (dxAbs > touchSlop * 0.65f && dxAbs > dyAbs * 1.05f)) {
                    return false
                }
            }
            return super.onInterceptTouchEvent(ev)
        }
        private var ptrEnabled = false
        private var ptrThresholdPx = 0f
        private var ptrReadyTriggered = false
        private var ptrOnPull: ((Float, Boolean) -> Unit)? = null
        private var ptrOnTrigger: (() -> Unit)? = null
        private var ptrOnCancel: (() -> Unit)? = null

        fun enablePullToRefresh(
            thresholdPx: Float,
            onPull: (Float, Boolean) -> Unit,
            onTrigger: () -> Unit,
            onCancelPull: () -> Unit
        ) {
            ptrEnabled = true
            ptrThresholdPx = thresholdPx.coerceAtLeast(dp(56).toFloat())
            ptrOnPull = onPull
            ptrOnTrigger = onTrigger
            ptrOnCancel = onCancelPull
        }

        init {
            isSmoothScrollingEnabled = true
            overScrollMode = View.OVER_SCROLL_NEVER
            isVerticalFadingEdgeEnabled = false
        }

        private fun pressWaveRow(row: View?) {
            if (row === activeWaveRow) return
            releaseWaveRow()
            if (row != null) {
                activeWaveRow = row
                row.animate().cancel()
                row.animate()
                    .scaleX(0.954f)
                    .scaleY(0.954f)
                    .setDuration(72L)
                    .setInterpolator(DecelerateInterpolator())
                    .start()
            }
        }

        private fun releaseWaveRow(instantSnap: Boolean = false) {
            val prev = activeWaveRow ?: return
            activeWaveRow = null
            prev.animate().cancel()
            prev.animate()
                .scaleX(1f)
                .scaleY(1f)
                .setDuration(if (instantSnap) 105L else 155L)
                .setInterpolator(if (instantSnap) DecelerateInterpolator() else OvershootInterpolator(1.45f))
                .start()
        }

        // Zero-allocation O(visible depth) hit test using pure integer child bounds (0% getLocationOnScreen lag!)
        private fun findWaveRowAt(parent: ViewGroup, localX: Float, localY: Float): View? {
            for (i in 0 until parent.childCount) {
                val child = parent.getChildAt(i)
                if (child.visibility != View.VISIBLE) continue
                val cTop = child.top.toFloat() + child.translationY
                val cBot = child.bottom.toFloat() + child.translationY
                if (localY < cTop || localY > cBot) continue
                val cLeft = child.left.toFloat() + child.translationX
                val cRight = child.right.toFloat() + child.translationX
                if (localX < cLeft || localX > cRight) continue
                if (child.tag == NOVA_WAVE_ROW_TAG) return child
                if (child is ViewGroup) {
                    val nested = findWaveRowAt(
                        child,
                        localX - cLeft + child.scrollX,
                        localY - cTop + child.scrollY
                    )
                    if (nested != null) return nested
                }
            }
            return null
        }

        private fun releaseElasticOverscroll() {
            val child = getChildAt(0) ?: return
            elasticPullY = 0f
            if (child.translationY != 0f) {
                child.animate().cancel()
                child.animate()
                    .translationY(0f)
                    .setDuration(290L)
                    .setInterpolator(OvershootInterpolator(1.35f))
                    .start()
            }
        }

        override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
            when (ev.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    downX = ev.x
                    downY = ev.y
                    downRawX = ev.rawX
                    downAtMs = System.currentTimeMillis()
                    lastY = ev.y
                    horizontalLocked = false
                    startedInHorizScroll = isTouchInsideHorizScroll(this, ev.x + scrollX, ev.y + scrollY)
                    val child = getChildAt(0)
                    if (child != null && child.translationY != 0f) {
                        child.animate().cancel()
                        elasticPullY = child.translationY
                    } else {
                        elasticPullY = 0f
                    }
                    val hit = findWaveRowAt(this, ev.x + scrollX, ev.y + scrollY)
                    pressWaveRow(hit)
                }
                MotionEvent.ACTION_MOVE -> {
                    if (NovaMusicEngine.isPeeking) {
                        return super.dispatchTouchEvent(ev)
                    }
                    val dxTotal = kotlin.math.abs(ev.x - downX)
                    val dyTotal = kotlin.math.abs(ev.y - downY)
                    if (!horizontalLocked && dxTotal > touchSlop && dxTotal > dyTotal * 1.25f) {
                        horizontalLocked = true
                        releaseWaveRow()
                    }
                    val dyStep = ev.y - lastY
                    lastY = ev.y

                    if (!horizontalLocked) {
                        // 1. Elastic bottom-to-top & top-to-bottom spring overscroll on GPU translationY!
                        val child = getChildAt(0)
                        if (child != null) {
                            val atTop = !canScrollVertically(-1)
                            val atBottom = !canScrollVertically(1)
                            val pullingTop = (atTop && dyStep > 0f) || (elasticPullY > 0f)
                            val pullingBottom = (atBottom && dyStep < 0f) || (elasticPullY < 0f)
                            if (pullingTop || pullingBottom) {
                                val nextPull = elasticPullY + dyStep * 0.42f
                                if ((pullingTop && nextPull >= 0f) || (pullingBottom && nextPull <= 0f)) {
                                    val cap = if (ptrEnabled && pullingTop) maxPullPx * 2.6f else maxPullPx * 2.2f
                                    elasticPullY = nextPull.coerceIn(-maxPullPx * 2.2f, cap)
                                    val damped = (kotlin.math.atan((elasticPullY / maxPullPx).toDouble()).toFloat() * (2f / Math.PI.toFloat())) * maxPullPx
                                    child.translationY = damped
                                    refreshMusicFrostedBlur(false)
                                    if (ptrEnabled && pullingTop) {
                                        val prog = (elasticPullY / ptrThresholdPx).coerceIn(0f, 1.35f)
                                        val isReady = elasticPullY >= ptrThresholdPx
                                        if (isReady && !ptrReadyTriggered) {
                                            ptrReadyTriggered = true
                                            performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                                        } else if (!isReady) {
                                            ptrReadyTriggered = false
                                        }
                                        ptrOnPull?.invoke(prog, isReady)
                                    }
                                } else {
                                    elasticPullY = 0f
                                    child.translationY = 0f
                                    if (ptrEnabled) {
                                        ptrReadyTriggered = false
                                        ptrOnCancel?.invoke()
                                    }
                                }
                            }
                        }

                        // 2. Silky 2-way finger-glide wave-press across song rows!
                        val hit = findWaveRowAt(this, ev.x + scrollX, ev.y + scrollY)
                        pressWaveRow(hit)
                    }
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    val wasHoriz = horizontalLocked
                    horizontalLocked = false
                    val dxSigned = ev.rawX - downRawX
                    val dyAbs = kotlin.math.abs(ev.y - downY)
                    val dtMs = (System.currentTimeMillis() - downAtMs).coerceAtLeast(1L)
                    val shouldTriggerPtr = ptrEnabled && ev.actionMasked == MotionEvent.ACTION_UP && elasticPullY >= ptrThresholdPx
                    ptrReadyTriggered = false
                    releaseWaveRow(instantSnap = ev.actionMasked == MotionEvent.ACTION_UP)
                    releaseElasticOverscroll()
                    if (shouldTriggerPtr) {
                        ptrOnTrigger?.invoke()
                    } else if (ptrEnabled) {
                        ptrOnCancel?.invoke()
                    }
                    val rtlCb = onSwipeRightToLeft
                    if (rtlCb != null &&
                        ev.actionMasked == MotionEvent.ACTION_UP &&
                        !startedInHorizScroll &&
                        (wasHoriz || kotlin.math.abs(dxSigned) > dyAbs * 1.55f) &&
                        (dxSigned < -dp(68).toFloat() || (dxSigned < -dp(48).toFloat() && dtMs < 260L)) &&
                        kotlin.math.abs(dxSigned) > dyAbs * 1.45f
                    ) {
                        performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                        rtlCb.invoke()
                    }
                }
            }
            return super.dispatchTouchEvent(ev)
        }

        override fun onDetachedFromWindow() {
            activeWaveRow?.animate()?.cancel()
            activeWaveRow?.scaleX = 1f
            activeWaveRow?.scaleY = 1f
            activeWaveRow = null
            getChildAt(0)?.let {
                it.animate().cancel()
                it.translationY = 0f
            }
            elasticPullY = 0f
            super.onDetachedFromWindow()
        }
    }

    // ================= PURE GPU 144HZ CONSTANT-PIXEL-SPEED GOLDEN BORDER CARD (0% CPU PATH LAG!) =================

    private inner class GoldenSweepCardLayout(
        ctx: Context,
        private val cornerRadiusPx: Float,
        private val playInitialSweep: Boolean
    ) : LinearLayout(ctx) {
        private var hasEntered = false
        private var hasFinishedLaps = false
        private var beamAlpha = 255
        private var perimeterFrac = 0f
        private var sweepAnim: ValueAnimator? = null
        private var fadeAnim: ValueAnimator? = null
        private val borderRect = RectF()
        private val sweepMatrix = Matrix()

        private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = AI_CARD_BG
        }
        private val staticBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = (1.0f * d).coerceAtLeast(1.4f)
            color = Color.parseColor("#88D4AF37")
        }
        // Single pre-allocated unit-circle GPU shader (ZERO per-frame Path tessellation, ZERO allocations!)
        private val unitSweepShader = SweepGradient(
            0f,
            0f,
            intArrayOf(
                Color.TRANSPARENT,
                Color.parseColor("#44D4AF37"),
                Color.parseColor("#E8CC6F"),
                Color.parseColor("#FFF6D1"),
                Color.parseColor("#D4AF37"),
                Color.TRANSPARENT
            ),
            floatArrayOf(0.0f, 0.72f, 0.84f, 0.92f, 0.97f, 1.0f)
        )
        private val sweepBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = (1.45f * d).coerceAtLeast(2.0f)
            shader = unitSweepShader
        }

        init {
            setWillNotDraw(false)
        }

        private fun computeConstantSpeedAngleDeg(frac: Float, w: Float, h: Float): Float {
            val perim = 2f * (w + h)
            var s = ((frac % 1f) + 1f) % 1f * perim
            val x: Float
            val y: Float
            when {
                s < w -> {
                    x = s; y = 0f
                }
                s < w + h -> {
                    x = w; y = s - w
                }
                s < 2f * w + h -> {
                    x = w - (s - w - h); y = h
                }
                else -> {
                    x = 0f; y = h - (s - 2f * w - h)
                }
            }
            val u = (x - w * 0.5f) / (w * 0.5f).coerceAtLeast(1f)
            val v = (y - h * 0.5f) / (h * 0.5f).coerceAtLeast(1f)
            return Math.toDegrees(kotlin.math.atan2(v.toDouble(), u.toDouble())).toFloat()
        }

        private fun syncSweepAnimator() {
            val shouldRun = playInitialSweep && !hasFinishedLaps && isAttachedToWindow && isShown && visibility == VISIBLE && windowVisibility == VISIBLE && NovaMotionEngine.isParticlesEnabled()
            if (shouldRun) {
                if (sweepAnim == null) {
                    beamAlpha = 255
                    sweepAnim = ValueAnimator.ofFloat(0f, 1f).apply {
                        duration = 2600L // Smooth constant-speed golden rotation
                        repeatCount = 2 // 1 + 2 = EXACTLY 3 complete laps, then stops cleanly (0% ongoing GPU/battery!)
                        interpolator = LinearInterpolator()
                        addUpdateListener { a ->
                            perimeterFrac = a.animatedValue as Float
                            postInvalidateOnAnimation()
                        }
                        addListener(object : android.animation.AnimatorListenerAdapter() {
                            private var wasCancelled = false
                            override fun onAnimationCancel(animation: android.animation.Animator) {
                                wasCancelled = true
                            }
                            override fun onAnimationEnd(animation: android.animation.Animator) {
                                sweepAnim = null
                                if (!wasCancelled) {
                                    hasFinishedLaps = true
                                    fadeAnim?.cancel()
                                    fadeAnim = ValueAnimator.ofInt(255, 0).apply {
                                        duration = 360L
                                        interpolator = DecelerateInterpolator()
                                        addUpdateListener { fa ->
                                            beamAlpha = fa.animatedValue as Int
                                            postInvalidateOnAnimation()
                                        }
                                        addListener(object : android.animation.AnimatorListenerAdapter() {
                                            override fun onAnimationEnd(a2: android.animation.Animator) {
                                                beamAlpha = 0
                                                fadeAnim = null
                                                postInvalidateOnAnimation()
                                            }
                                        })
                                        start()
                                    }
                                }
                            }
                        })
                        start()
                    }
                } else if (sweepAnim?.isRunning == false) {
                    sweepAnim?.start()
                }
            } else {
                sweepAnim?.cancel()
                sweepAnim = null
                fadeAnim?.cancel()
                fadeAnim = null
            }
        }

        override fun onAttachedToWindow() {
            super.onAttachedToWindow()
            if (playInitialSweep && !hasEntered && visibility == VISIBLE) {
                hasEntered = true
                alpha = 0f
                translationY = dp(5).toFloat()
                animate()
                    .alpha(1f)
                    .translationY(0f)
                    .setDuration(220L)
                    .setInterpolator(DecelerateInterpolator(1.6f))
                    .start()
            }
            syncSweepAnimator()
        }

        override fun onVisibilityChanged(changedView: View, visibility: Int) {
            super.onVisibilityChanged(changedView, visibility)
            syncSweepAnimator()
        }

        override fun onWindowVisibilityChanged(visibility: Int) {
            super.onWindowVisibilityChanged(visibility)
            syncSweepAnimator()
        }

        override fun onDetachedFromWindow() {
            sweepAnim?.cancel()
            sweepAnim = null
            fadeAnim?.cancel()
            fadeAnim = null
            super.onDetachedFromWindow()
        }

        override fun onDraw(canvas: Canvas) {
            if (background == null) {
                val inset = staticBorderPaint.strokeWidth * 0.5f
                borderRect.set(inset, inset, width - inset, height - inset)
                canvas.drawRoundRect(borderRect, cornerRadiusPx, cornerRadiusPx, fillPaint)
            }
            super.onDraw(canvas)
        }

        override fun dispatchDraw(canvas: Canvas) {
            super.dispatchDraw(canvas)
            val w = width.toFloat()
            val h = height.toFloat()
            if (w <= 4f || h <= 4f) return
            val inset = staticBorderPaint.strokeWidth * 0.6f
            borderRect.set(inset, inset, w - inset, h - inset)

            // 1. Crisp 1px matte golden base hairline
            canvas.drawRoundRect(borderRect, cornerRadiusPx, cornerRadiusPx, staticBorderPaint)

            // 2. Pure GPU constant-pixel-speed golden highlight beam (3 clean laps then fades smoothly to static rim!)
            if ((sweepAnim != null || fadeAnim != null) && beamAlpha > 0) {
                val deg = computeConstantSpeedAngleDeg(perimeterFrac, w, h)
                sweepMatrix.setRotate(deg)
                sweepMatrix.postScale(w * 0.5f, h * 0.5f)
                sweepMatrix.postTranslate(w * 0.5f, h * 0.5f)
                unitSweepShader.setLocalMatrix(sweepMatrix)
                sweepBorderPaint.alpha = beamAlpha
                canvas.drawRoundRect(borderRect, cornerRadiusPx, cornerRadiusPx, sweepBorderPaint)
            }
        }
    }

    // ================= CUSTOM 144HZ PFP SPINNING RING BORDER (ZERO IDLE DRAIN!) =================

    private inner class NovaAvatarRefreshRingLayout(ctx: Context) : FrameLayout(ctx) {
        private var pullProgress = 0f
        private var pullReady = false
        private var isPulling = false
        private var refreshing = false
        private var nightMoonMode = false
        private var spinAngle = 0f
        private var spinAnim: ValueAnimator? = null

        fun setNightMoonMode(enabled: Boolean) {
            if (nightMoonMode != enabled) {
                nightMoonMode = enabled
                invalidate()
            }
        }

        private val ringRect = RectF()
        private val sweepMatrix = Matrix()
        private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = SP_CARD_2
        }
        private val idleRingPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = (2.1f * d).coerceAtLeast(3.0f)
            color = SP_GREEN
        }
        private val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = (2.2f * d).coerceAtLeast(3.0f)
            color = Color.argb(46, 255, 255, 255)
        }
        private val pullArcPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
            strokeWidth = (2.4f * d).coerceAtLeast(3.2f)
            color = Color.parseColor("#BAE6FD")
        }
        private val spinShader = SweepGradient(
            0f,
            0f,
            intArrayOf(
                Color.parseColor("#181ED760"),
                Color.parseColor("#1ED760"),
                Color.parseColor("#BAE6FD"),
                Color.WHITE,
                Color.parseColor("#1ED760"),
                Color.parseColor("#181ED760")
            ),
            floatArrayOf(0.0f, 0.25f, 0.55f, 0.72f, 0.88f, 1.0f)
        )
        private val spinRingPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
            strokeWidth = (2.5f * d).coerceAtLeast(3.4f)
            shader = spinShader
        }

        init {
            setWillNotDraw(false)
        }

        fun setPullState(progress: Float, ready: Boolean) {
            if (refreshing) return
            val wasReady = pullReady
            isPulling = true
            pullProgress = progress.coerceIn(0f, 1.35f)
            pullReady = ready
            pullArcPaint.color = if (nightMoonMode || pullProgress > 0.65f) Color.parseColor("#BAE6FD") else SP_GREEN
            if (ready) {
                startSpin()
                if (!wasReady) {
                    animate().cancel()
                    animate().scaleX(1.09f).scaleY(1.09f).setDuration(110L)
                        .setInterpolator(DecelerateInterpolator())
                        .withEndAction {
                            animate().scaleX(1f).scaleY(1f).setDuration(160L)
                                .setInterpolator(OvershootInterpolator(1.6f)).start()
                        }.start()
                }
            } else if (wasReady) {
                stopSpin()
            }
            postInvalidateOnAnimation()
        }

        fun resetToIdle() {
            if (refreshing) return
            stopSpin()
            if (!isPulling && pullProgress == 0f && !pullReady) return
            isPulling = false
            pullProgress = 0f
            pullReady = false
            postInvalidateOnAnimation()
        }

        fun setRefreshing(active: Boolean) {
            refreshing = active
            isPulling = false
            pullProgress = 0f
            pullReady = false
            if (active) {
                startSpin()
            } else {
                stopSpin()
            }
            postInvalidateOnAnimation()
        }

        private fun startSpin() {
            if (spinAnim != null || !isAttachedToWindow || !isShown || windowVisibility != VISIBLE) return
            spinAnim = ValueAnimator.ofFloat(0f, 360f).apply {
                duration = 780L
                repeatCount = ValueAnimator.INFINITE
                interpolator = LinearInterpolator()
                addUpdateListener { a ->
                    spinAngle = a.animatedValue as Float
                    postInvalidateOnAnimation()
                }
                start()
            }
        }

        private fun stopSpin() {
            spinAnim?.cancel()
            spinAnim = null
        }

        override fun onAttachedToWindow() {
            super.onAttachedToWindow()
            if (refreshing || (isPulling && pullReady)) startSpin()
        }

        override fun onVisibilityChanged(changedView: View, visibility: Int) {
            super.onVisibilityChanged(changedView, visibility)
            if (isShown && windowVisibility == VISIBLE && (refreshing || (isPulling && pullReady))) startSpin()
            else stopSpin()
        }

        override fun onWindowVisibilityChanged(visibility: Int) {
            super.onWindowVisibilityChanged(visibility)
            if (visibility == VISIBLE && isShown && (refreshing || (isPulling && pullReady))) startSpin()
            else stopSpin()
        }

        override fun onDetachedFromWindow() {
            stopSpin()
            super.onDetachedFromWindow()
        }

        override fun onDraw(canvas: Canvas) {
            val s = minOf(width, height).toFloat()
            if (s > 4f && !nightMoonMode) {
                canvas.drawCircle(width * 0.5f, height * 0.5f, s * 0.5f - idleRingPaint.strokeWidth * 0.5f, fillPaint)
            }
            super.onDraw(canvas)
        }

        override fun dispatchDraw(canvas: Canvas) {
            super.dispatchDraw(canvas)
            val w = width.toFloat()
            val h = height.toFloat()
            val s = minOf(w, h)
            if (s <= 4f) return

            val cx = w * 0.5f
            val cy = h * 0.5f
            val inset = spinRingPaint.strokeWidth * 0.52f
            val r = (s * 0.5f) - inset
            ringRect.set(cx - r, cy - r, cx + r, cy + r)

            when {
                refreshing || (isPulling && pullReady) -> {
                    // Continuous smooth 144Hz gol-gol spinning glow ring!
                    canvas.drawCircle(cx, cy, r, trackPaint)
                    sweepMatrix.setRotate(spinAngle, 0f, 0f)
                    sweepMatrix.postTranslate(cx, cy)
                    spinShader.setLocalMatrix(sweepMatrix)
                    canvas.drawCircle(cx, cy, r, spinRingPaint)
                }
                isPulling -> {
                    // Anti-clockwise 100% -> 0% countdown progress drain around PFP border!
                    canvas.drawCircle(cx, cy, r, trackPaint)
                    val remaining = (1f - pullProgress.coerceIn(0f, 1f))
                    val sweep = 360f * remaining
                    if (sweep > 1.5f) {
                        canvas.drawArc(ringRect, -90f, sweep, false, pullArcPaint)
                    }
                }
                else -> {
                    if (!nightMoonMode) {
                        canvas.drawCircle(cx, cy, r, idleRingPaint)
                    }
                }
            }
        }
    }


    // ================= 144HZ ANIMATED REFRESHING WAVE DOTS (• • • — ZERO IDLE DRAIN!) =================

    private inner class NovaRefreshingWaveDotsView(ctx: Context) : View(ctx) {
        private var phase = 0f
        private var anim: ValueAnimator? = null
        private var active = false
        private val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = Color.parseColor("#BAE6FD")
        }

        fun setAnimating(running: Boolean) {
            active = running
            if (running) startAnim() else stopAnim()
            postInvalidateOnAnimation()
        }

        private fun startAnim() {
            if (anim != null || !isAttachedToWindow || !isShown || windowVisibility != VISIBLE) return
            anim = ValueAnimator.ofFloat(0f, (Math.PI * 2.0).toFloat()).apply {
                duration = 900L
                repeatCount = ValueAnimator.INFINITE
                interpolator = LinearInterpolator()
                addUpdateListener { a ->
                    phase = a.animatedValue as Float
                    postInvalidateOnAnimation()
                }
                start()
            }
        }

        private fun stopAnim() {
            anim?.cancel()
            anim = null
        }

        override fun onAttachedToWindow() {
            super.onAttachedToWindow()
            if (active) startAnim()
        }

        override fun onVisibilityChanged(changedView: View, visibility: Int) {
            super.onVisibilityChanged(changedView, visibility)
            if (active && isShown && windowVisibility == VISIBLE) startAnim() else stopAnim()
        }

        override fun onWindowVisibilityChanged(visibility: Int) {
            super.onWindowVisibilityChanged(visibility)
            if (active && visibility == VISIBLE && isShown) startAnim() else stopAnim()
        }

        override fun onDetachedFromWindow() {
            stopAnim()
            super.onDetachedFromWindow()
        }

        override fun onDraw(canvas: Canvas) {
            val w = width.toFloat()
            val h = height.toFloat()
            if (w <= 4f || h <= 4f) return
            val r = (2.2f * d).coerceAtLeast(3.0f)
            val gap = r * 3.1f
            val baseY = h * 0.64f
            val amp = (3.4f * d).coerceAtLeast(4.5f)
            for (i in 0..2) {
                val wave = kotlin.math.sin((phase - i * 0.92f).toDouble()).toFloat()
                val lift = wave.coerceAtLeast(0f) * amp
                val alphaVal = (125 + (wave.coerceAtLeast(0f) * 130f).toInt()).coerceIn(125, 255)
                dotPaint.color = if (wave > 0.35f) SP_GREEN else Color.parseColor("#BAE6FD")
                dotPaint.alpha = alphaVal
                val cx = r + 2f + i * gap
                canvas.drawCircle(cx, baseY - lift, r, dotPaint)
            }
        }
    }

    // ================= DUAL-RING GPU SPIRAL ORBITAL LOADER + SHIMMER SKELETON =================

    private class NovaSpiralLoaderView(
        ctx: Context,
        private val primaryColor: Int,
        private val secondaryColor: Int
    ) : View(ctx) {
        private var angleDeg = 0f
        private var lastFrameMs = 0L
        private val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            color = Color.argb(34, 255, 255, 255)
        }
        private val arcPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
            color = primaryColor
        }
        private val outerRect = RectF()
        private var cachedShader: SweepGradient? = null
        private val shaderMatrix = Matrix()
        private var spinAnim: ValueAnimator? = null

        private fun syncAnimatorState() {
            val shouldRun = isAttachedToWindow && isShown && windowVisibility == VISIBLE
            if (shouldRun) {
                if (spinAnim == null) {
                    spinAnim = ValueAnimator.ofFloat(0f, 360f).apply {
                        duration = 820L
                        repeatCount = ValueAnimator.INFINITE
                        interpolator = LinearInterpolator()
                        addUpdateListener {
                            val now = android.os.SystemClock.uptimeMillis()
                            if (now - lastFrameMs >= 16L) {
                                lastFrameMs = now
                                angleDeg = it.animatedValue as Float
                                postInvalidateOnAnimation()
                            }
                        }
                        start()
                    }
                } else if (spinAnim?.isRunning == false) {
                    spinAnim?.start()
                }
            } else {
                spinAnim?.cancel()
                spinAnim = null
            }
        }

        override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
            super.onSizeChanged(w, h, oldw, oldh)
            if (w > 4 && h > 4) {
                val cx = w * 0.5f
                val cy = h * 0.5f
                cachedShader = SweepGradient(
                    cx, cy,
                    intArrayOf(
                        Color.TRANSPARENT,
                        Color.argb(120, Color.red(secondaryColor), Color.green(secondaryColor), Color.blue(secondaryColor)),
                        primaryColor
                    ),
                    floatArrayOf(0.0f, 0.52f, 0.92f)
                )
                arcPaint.shader = cachedShader
            }
        }

        override fun onAttachedToWindow() {
            super.onAttachedToWindow()
            syncAnimatorState()
        }

        override fun onVisibilityChanged(changedView: View, visibility: Int) {
            super.onVisibilityChanged(changedView, visibility)
            syncAnimatorState()
        }

        override fun onWindowVisibilityChanged(visibility: Int) {
            super.onWindowVisibilityChanged(visibility)
            syncAnimatorState()
        }

        override fun onDetachedFromWindow() {
            spinAnim?.cancel()
            spinAnim = null
            super.onDetachedFromWindow()
        }

        override fun onDraw(canvas: Canvas) {
            val w = width.toFloat()
            val h = height.toFloat()
            val s = minOf(w, h)
            if (s <= 4f) return

            val cx = w * 0.5f
            val cy = h * 0.5f
            val sw = (s * 0.105f).coerceIn(2.2f, 7.0f)
            trackPaint.strokeWidth = sw
            arcPaint.strokeWidth = sw
            val r = (s * 0.5f) - sw
            outerRect.set(cx - r, cy - r, cx + r, cy + r)

            canvas.drawCircle(cx, cy, r, trackPaint)
            cachedShader?.let { sg ->
                shaderMatrix.setRotate(angleDeg, cx, cy)
                sg.setLocalMatrix(shaderMatrix)
            }
            val wave = kotlin.math.sin(Math.toRadians(angleDeg.toDouble())).toFloat()
            val sweep = 215f + wave * 38f
            canvas.drawArc(outerRect, angleDeg + 35f, sweep, false, arcPaint)
        }
    }

    private fun buildSpiralLoadingScreen(
        titleText: String,
        subtitleText: String,
        skeletonCount: Int,
        accentColor: Int
    ): LinearLayout {
        val shimmerContainerRef = arrayOfNulls<View>(1)
        val wrap = object : LinearLayout(activity) {
            private var pulseAnim: ValueAnimator? = null
            private var lastPulseMs = 0L
            private fun syncPulse() {
                val run = isAttachedToWindow && isShown && windowVisibility == VISIBLE
                if (run) {
                    if (pulseAnim == null) {
                        pulseAnim = ValueAnimator.ofFloat(0.42f, 0.94f).apply {
                            duration = 760L
                            repeatMode = ValueAnimator.REVERSE
                            repeatCount = ValueAnimator.INFINITE
                            addUpdateListener { a ->
                                val now = android.os.SystemClock.uptimeMillis()
                                if (now - lastPulseMs >= 24L) {
                                    lastPulseMs = now
                                    val v = a.animatedValue as Float
                                    shimmerContainerRef[0]?.alpha = v
                                }
                            }
                            start()
                        }
                    } else if (pulseAnim?.isRunning == false) {
                        pulseAnim?.start()
                    }
                } else {
                    pulseAnim?.cancel()
                    pulseAnim = null
                }
            }
            override fun onAttachedToWindow() {
                super.onAttachedToWindow()
                syncPulse()
            }
            override fun onVisibilityChanged(changedView: View, visibility: Int) {
                super.onVisibilityChanged(changedView, visibility)
                syncPulse()
            }
            override fun onWindowVisibilityChanged(visibility: Int) {
                super.onWindowVisibilityChanged(visibility)
                syncPulse()
            }
            override fun onDetachedFromWindow() {
                pulseAnim?.cancel()
                pulseAnim = null
                super.onDetachedFromWindow()
            }
        }.apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(4), dp(18), dp(4), dp(14))
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        }

        // Ultra-Clean Minimal Shimmer Header Bar (NO spinning circle outside Player — keeps premium polish!)
        val topStatusRow = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = dp(12)
            }
        }
        val accentDot = View(activity).apply {
            layoutParams = LinearLayout.LayoutParams(dp(7), dp(7)).apply { marginEnd = dp(8) }
            background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(accentColor) }
        }
        topStatusRow.addView(accentDot)
        topStatusRow.addView(TextView(activity).apply {
            text = "$titleText  •  $subtitleText"
            setTextColor(SP_SUB)
            textSize = 11.5f
            setTypeface(null, Typeface.BOLD)
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
        })
        wrap.addView(topStatusRow)

        val skListWrap = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        }
        shimmerContainerRef[0] = skListWrap

        // Shimmer Skeleton Song Rows Preview (single GPU alpha pass -> 10x less RenderThread work!)
        for (i in 0 until skeletonCount) {
            val skRow = LinearLayout(activity).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                background = GradientDrawable().apply {
                    cornerRadius = dp(14).toFloat()
                    setColor(AI_CARD_BG)
                    setStroke(dp(1), if (i == 0 && accentColor == AI_GOLD) Color.parseColor("#55D4AF37") else Color.parseColor("#14FFFFFF"))
                }
                setPadding(dp(9), dp(8), dp(10), dp(8))
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                    bottomMargin = dp(7)
                }
            }
            val thumb = View(activity).apply {
                layoutParams = LinearLayout.LayoutParams(dp(46), dp(46)).apply { marginEnd = dp(12) }
                background = GradientDrawable().apply { cornerRadius = dp(9).toFloat(); setColor(Color.parseColor("#252A38")) }
            }
            val txtCol = LinearLayout(activity).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            }
            val line1 = View(activity).apply {
                val wDp = if (i % 2 == 0) 156 else 128
                layoutParams = LinearLayout.LayoutParams(dp(wDp), dp(12)).apply { bottomMargin = dp(8) }
                background = GradientDrawable().apply { cornerRadius = dp(6).toFloat(); setColor(Color.parseColor("#2A3040")) }
            }
            val line2 = View(activity).apply {
                val wDp = if (i % 2 == 0) 96 else 112
                layoutParams = LinearLayout.LayoutParams(dp(wDp), dp(9))
                background = GradientDrawable().apply { cornerRadius = dp(5).toFloat(); setColor(Color.parseColor("#1F2432")) }
            }
            txtCol.addView(line1); txtCol.addView(line2)
            skRow.addView(thumb); skRow.addView(txtCol)
            skListWrap.addView(skRow)
        }
        wrap.addView(skListWrap)
        return wrap
    }

    // Razor-Sharp Spotify / iOS Grade Precision Vector Icon Set (Clean Active-Filled + Crisp Stroke!)
    private class SpGlyph(private val kind: String, tint: Int) : Drawable() {
        private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = tint; style = Paint.Style.STROKE; strokeWidth = 1.95f
            strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND
        }
        private val boldStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = tint; style = Paint.Style.STROKE; strokeWidth = 2.35f
            strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND
        }
        private val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = tint; style = Paint.Style.FILL }
        private val softFill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(52, Color.red(tint), Color.green(tint), Color.blue(tint))
            style = Paint.Style.FILL
        }
        private val tmpPath = Path()
        private val tmpRect = RectF()
        private inline fun path(build: Path.() -> Unit): Path {
            tmpPath.reset()
            tmpPath.build()
            return tmpPath
        }
        private fun rect(l: Float, t: Float, r: Float, b: Float): RectF {
            tmpRect.set(l, t, r, b)
            return tmpRect
        }

        override fun draw(canvas: Canvas) {
            val b = bounds
            if (b.width() <= 0 || b.height() <= 0) return
            val s = minOf(b.width(), b.height()).toFloat()
            canvas.save()
            canvas.translate(b.left + (b.width() - s) / 2f, b.top + (b.height() - s) / 2f)
            canvas.scale(s / 24f, s / 24f)
            when (kind) {
                "plus" -> {
                    canvas.drawLine(12f, 5.5f, 12f, 18.5f, stroke)
                    canvas.drawLine(5.5f, 12f, 18.5f, 12f, stroke)
                }
                "back" -> {
                    canvas.drawLine(18.5f, 12f, 6.2f, 12f, stroke)
                    canvas.drawPath(path { moveTo(11.4f, 6.8f); lineTo(6.0f, 12f); lineTo(11.4f, 17.2f) }, stroke)
                }
                "chevron_down" -> {
                    canvas.drawPath(path { moveTo(5.8f, 9.2f); lineTo(12f, 15.6f); lineTo(18.2f, 9.2f) }, stroke)
                }
                "chevron_right" -> {
                    canvas.drawPath(path { moveTo(9.2f, 6.2f); lineTo(15.2f, 12f); lineTo(9.2f, 17.8f) }, stroke)
                }
                "close" -> {
                    canvas.drawLine(6.4f, 6.4f, 17.6f, 17.6f, stroke)
                    canvas.drawLine(17.6f, 6.4f, 6.4f, 17.6f, stroke)
                }
                "info" -> {
                    canvas.drawCircle(12f, 12f, 8.6f, stroke)
                    canvas.drawCircle(12f, 8.2f, 1.15f, fill)
                    canvas.drawLine(12f, 11.2f, 12f, 16.4f, boldStroke)
                }
                "check" -> {
                    canvas.drawPath(path { moveTo(5.2f, 12.6f); lineTo(9.8f, 17.2f); lineTo(18.8f, 7.6f) }, boldStroke)
                }
                "copy" -> {
                    canvas.drawRoundRect(rect(8.6f, 8.6f, 19.2f, 19.2f), 2.2f, 2.2f, stroke)
                    canvas.drawPath(path {
                        moveTo(15.2f, 8.2f); lineTo(15.2f, 5.4f); lineTo(5.4f, 5.4f); lineTo(5.4f, 15.2f); lineTo(8.2f, 15.2f)
                    }, stroke)
                }
                "pencil" -> {
                    canvas.drawPath(path {
                        moveTo(4.2f, 19.8f); lineTo(5.2f, 15.4f); lineTo(15.8f, 4.8f)
                        lineTo(19.2f, 8.2f); lineTo(8.6f, 18.8f); close()
                    }, stroke)
                    canvas.drawLine(13.6f, 7.0f, 17.0f, 10.4f, stroke)
                }
                "share" -> {
                    // Stylish curved forward share arrow (zero-alloc tmpPath!)
                    val p = path {
                        moveTo(14.0f, 5.2f)
                        lineTo(20.5f, 11.2f)
                        lineTo(14.0f, 17.2f)
                        lineTo(14.0f, 13.5f)
                        cubicTo(9.2f, 13.5f, 6.2f, 15.2f, 4.2f, 19.0f)
                        cubicTo(4.6f, 13.4f, 7.6f, 9.0f, 14.0f, 8.8f)
                        close()
                    }
                    canvas.drawPath(p, fill)
                }
                "playlist_add" -> {
                    canvas.drawLine(3.8f, 6.8f, 15.5f, 6.8f, stroke)
                    canvas.drawLine(3.8f, 11.8f, 14.0f, 11.8f, stroke)
                    canvas.drawLine(3.8f, 16.8f, 11.0f, 16.8f, stroke)
                    canvas.drawLine(17.8f, 12.6f, 17.8f, 19.4f, stroke)
                    canvas.drawLine(14.4f, 16.0f, 21.2f, 16.0f, stroke)
                }
                "artist" -> {
                    canvas.drawCircle(12f, 8.2f, 3.8f, stroke)
                    canvas.drawPath(path {
                        moveTo(4.6f, 19.6f); cubicTo(4.6f, 15.6f, 7.9f, 13.8f, 12f, 13.8f)
                        cubicTo(16.1f, 13.8f, 19.4f, 15.6f, 19.4f, 19.6f)
                    }, stroke)
                }
                "album" -> {
                    canvas.drawCircle(12f, 12f, 8.2f, stroke)
                    canvas.drawCircle(12f, 12f, 2.5f, fill)
                }
                "friends" -> {
                    canvas.drawCircle(9.2f, 8.4f, 3.4f, stroke)
                    canvas.drawPath(path {
                        moveTo(3.2f, 19.0f); cubicTo(3.2f, 15.6f, 5.9f, 13.8f, 9.2f, 13.8f); cubicTo(12.5f, 13.8f, 15.2f, 15.6f, 15.2f, 19.0f)
                    }, stroke)
                    canvas.drawCircle(16.6f, 9.4f, 2.6f, stroke)
                    canvas.drawPath(path {
                        moveTo(16.2f, 14.0f); cubicTo(18.6f, 14.2f, 20.6f, 15.8f, 20.8f, 18.8f)
                    }, stroke)
                }
                "home" -> {
                    val p = path {
                        moveTo(3.8f, 10.6f); lineTo(12f, 3.8f); lineTo(20.2f, 10.6f)
                        lineTo(20.2f, 19.6f); lineTo(14.5f, 19.6f); lineTo(14.5f, 14.4f)
                        lineTo(9.5f, 14.4f); lineTo(9.5f, 19.6f); lineTo(3.8f, 19.6f); close()
                    }
                    canvas.drawPath(p, stroke)
                }
                "home_filled" -> {
                    val p = path {
                        moveTo(3.5f, 10.4f); lineTo(12f, 3.4f); lineTo(20.5f, 10.4f)
                        lineTo(20.5f, 19.8f); lineTo(14.6f, 19.8f); lineTo(14.6f, 14.2f)
                        lineTo(9.4f, 14.2f); lineTo(9.4f, 19.8f); lineTo(3.5f, 19.8f); close()
                    }
                    canvas.drawPath(p, fill)
                }
                "ai_sparkle" -> {
                    // Flagship sharp 4-point luxury AI emblem (main tapered star + crisp secondary star + micro-spark)
                    val mainStar = path {
                        moveTo(10.0f, 2.4f)
                        cubicTo(10.7f, 8.6f, 12.2f, 10.1f, 18.4f, 10.8f)
                        cubicTo(12.2f, 11.5f, 10.7f, 13.0f, 10.0f, 19.2f)
                        cubicTo(9.3f, 13.0f, 7.8f, 11.5f, 1.6f, 10.8f)
                        cubicTo(7.8f, 10.1f, 9.3f, 8.6f, 10.0f, 2.4f)
                        close()
                    }
                    canvas.drawPath(mainStar, fill)
                    val miniStar = path {
                        moveTo(18.6f, 2.6f)
                        cubicTo(18.9f, 5.0f, 19.5f, 5.6f, 21.9f, 5.9f)
                        cubicTo(19.5f, 6.2f, 18.9f, 6.8f, 18.6f, 9.2f)
                        cubicTo(18.3f, 6.8f, 17.7f, 6.2f, 15.3f, 5.9f)
                        cubicTo(17.7f, 5.6f, 18.3f, 5.0f, 18.6f, 2.6f)
                        close()
                    }
                    canvas.drawPath(miniStar, fill)
                    val microStar = path {
                        moveTo(17.8f, 14.8f)
                        cubicTo(18.0f, 16.3f, 18.4f, 16.7f, 19.9f, 16.9f)
                        cubicTo(18.4f, 17.1f, 18.0f, 17.5f, 17.8f, 19.0f)
                        cubicTo(17.6f, 17.5f, 17.2f, 17.1f, 15.7f, 16.9f)
                        cubicTo(17.2f, 16.7f, 17.6f, 16.3f, 17.8f, 14.8f)
                        close()
                    }
                    canvas.drawPath(microStar, fill)
                }
                "mic" -> {
                    canvas.drawRoundRect(rect(9.0f, 3.6f, 15.0f, 13.4f), 3.0f, 3.0f, stroke)
                    canvas.drawArc(rect(6.0f, 8.2f, 18.0f, 16.8f), 0f, 180f, false, stroke)
                    canvas.drawLine(12f, 16.8f, 12f, 20.4f, stroke)
                    canvas.drawLine(8.8f, 20.4f, 15.2f, 20.4f, stroke)
                }
                "search" -> {
                    canvas.drawCircle(10.6f, 10.6f, 6.5f, stroke)
                    canvas.drawLine(15.5f, 15.5f, 20.2f, 20.2f, stroke)
                }
                "search_filled" -> {
                    canvas.drawCircle(10.6f, 10.6f, 6.5f, softFill)
                    canvas.drawCircle(10.6f, 10.6f, 6.5f, boldStroke)
                    canvas.drawLine(15.5f, 15.5f, 20.4f, 20.4f, boldStroke)
                }
                "library" -> {
                    canvas.drawLine(4.8f, 4.5f, 4.8f, 19.5f, stroke)
                    canvas.drawLine(10.2f, 4.5f, 10.2f, 19.5f, stroke)
                    canvas.drawLine(15.2f, 5.2f, 19.6f, 19.4f, stroke)
                }
                "library_filled" -> {
                    canvas.drawRoundRect(rect(3.6f, 4.2f, 6.4f, 19.8f), 1.3f, 1.3f, fill)
                    canvas.drawRoundRect(rect(9.0f, 4.2f, 11.8f, 19.8f), 1.3f, 1.3f, fill)
                    val slant = path {
                        moveTo(14.2f, 5.0f); lineTo(16.8f, 4.3f); lineTo(20.6f, 19.1f); lineTo(18.0f, 19.8f); close()
                    }
                    canvas.drawPath(slant, fill)
                }
                "rooms" -> {
                    canvas.drawCircle(12f, 12f, 2.2f, fill)
                    canvas.drawArc(rect(7.2f, 7.2f, 16.8f, 16.8f), -46f, 92f, false, stroke)
                    canvas.drawArc(rect(7.2f, 7.2f, 16.8f, 16.8f), 134f, 92f, false, stroke)
                    canvas.drawArc(rect(3.6f, 3.6f, 20.4f, 20.4f), -46f, 92f, false, stroke)
                    canvas.drawArc(rect(3.6f, 3.6f, 20.4f, 20.4f), 134f, 92f, false, stroke)
                }
                "rooms_filled" -> {
                    canvas.drawCircle(12f, 12f, 3.0f, fill)
                    canvas.drawArc(rect(7.0f, 7.0f, 17.0f, 17.0f), -46f, 92f, false, boldStroke)
                    canvas.drawArc(rect(7.0f, 7.0f, 17.0f, 17.0f), 134f, 92f, false, boldStroke)
                    canvas.drawArc(rect(3.4f, 3.4f, 20.6f, 20.6f), -46f, 92f, false, boldStroke)
                    canvas.drawArc(rect(3.4f, 3.4f, 20.6f, 20.6f), 134f, 92f, false, boldStroke)
                }
                "crown" -> {
                    val cPath = path {
                        moveTo(3.8f, 17.8f); lineTo(3.0f, 8.2f); lineTo(8.4f, 12.0f)
                        lineTo(12f, 5.4f); lineTo(15.6f, 12.0f); lineTo(21.0f, 8.2f); lineTo(20.2f, 17.8f); close()
                    }
                    canvas.drawPath(cPath, fill)
                    canvas.drawRoundRect(rect(4.2f, 19.2f, 19.8f, 20.8f), 0.8f, 0.8f, fill)
                }
                "heart", "heart_outline" -> {
                    val p = path {
                        moveTo(12f, 20.0f)
                        cubicTo(4.8f, 14.8f, 2.8f, 10.6f, 2.8f, 7.8f)
                        cubicTo(2.8f, 4.9f, 5.3f, 3.1f, 8.0f, 3.1f)
                        cubicTo(9.9f, 3.1f, 11.3f, 4.0f, 12f, 5.4f)
                        cubicTo(12.7f, 4.0f, 14.1f, 3.1f, 16.0f, 3.1f)
                        cubicTo(18.7f, 3.1f, 21.2f, 4.9f, 21.2f, 7.8f)
                        cubicTo(21.2f, 10.6f, 19.2f, 14.8f, 12f, 20.0f); close()
                    }
                    canvas.drawPath(p, if (kind == "heart") fill else stroke)
                }
                "queue" -> {
                    canvas.drawLine(4f, 6.5f, 16.5f, 6.5f, stroke)
                    canvas.drawLine(4f, 11.5f, 14.0f, 11.5f, stroke)
                    canvas.drawLine(4f, 16.5f, 10.8f, 16.5f, stroke)
                    canvas.drawPath(path { moveTo(14.8f, 13.0f); lineTo(20.6f, 16.5f); lineTo(14.8f, 20.0f); close() }, fill)
                }
                "play_next" -> {
                    canvas.drawPath(path { moveTo(4.8f, 5.8f); lineTo(14.4f, 12f); lineTo(4.8f, 18.2f); close() }, fill)
                    canvas.drawRoundRect(rect(17.0f, 6.0f, 19.2f, 18.0f), 1.1f, 1.1f, fill)
                }
                "download" -> {
                    canvas.drawLine(12f, 4.0f, 12f, 14.8f, stroke)
                    canvas.drawPath(path { moveTo(7.6f, 10.8f); lineTo(12f, 15.4f); lineTo(16.4f, 10.8f) }, stroke)
                    canvas.drawPath(path { moveTo(4.8f, 17.4f); lineTo(4.8f, 19.6f); lineTo(19.2f, 19.6f); lineTo(19.2f, 17.4f) }, stroke)
                }
                "headphones" -> {
                    canvas.drawArc(rect(4.4f, 4.8f, 19.6f, 19.6f), 180f, 180f, false, stroke)
                    canvas.drawRoundRect(rect(3.8f, 12.2f, 7.8f, 19.2f), 2.0f, 2.0f, fill)
                    canvas.drawRoundRect(rect(16.2f, 12.2f, 20.2f, 19.2f), 2.0f, 2.0f, fill)
                }
                "sliders" -> {
                    canvas.drawLine(4f, 7f, 20f, 7f, stroke)
                    canvas.drawLine(4f, 12f, 20f, 12f, stroke)
                    canvas.drawLine(4f, 17f, 20f, 17f, stroke)
                    canvas.drawCircle(9.2f, 7f, 2.2f, fill)
                    canvas.drawCircle(15.4f, 12f, 2.2f, fill)
                    canvas.drawCircle(10.6f, 17f, 2.2f, fill)
                }
                "eq_bars" -> {
                    canvas.drawRoundRect(rect(3.6f, 11f, 7.2f, 20.4f), 1.5f, 1.5f, fill)
                    canvas.drawRoundRect(rect(10.2f, 4.4f, 13.8f, 20.4f), 1.5f, 1.5f, fill)
                    canvas.drawRoundRect(rect(16.8f, 8.6f, 20.4f, 20.4f), 1.5f, 1.5f, fill)
                }
                "music_only" -> {
                    canvas.drawPath(path { moveTo(9.5f, 16.4f); lineTo(9.5f, 6.4f); lineTo(18.2f, 4.6f); lineTo(18.2f, 14.4f) }, stroke)
                    canvas.drawCircle(7.4f, 16.4f, 2.3f, fill)
                    canvas.drawCircle(16.1f, 14.6f, 2.3f, fill)
                }
                "clock" -> {
                    canvas.drawCircle(12f, 12f, 8.4f, stroke)
                    canvas.drawLine(12f, 7.4f, 12f, 12f, stroke)
                    canvas.drawLine(12f, 12f, 15.4f, 14.2f, stroke)
                }
                "more" -> {
                    canvas.drawCircle(12f, 5.6f, 1.85f, fill)
                    canvas.drawCircle(12f, 12f, 1.85f, fill)
                    canvas.drawCircle(12f, 18.4f, 1.85f, fill)
                }
                "ban" -> {
                    canvas.drawCircle(12f, 12f, 8.2f, stroke)
                    canvas.drawLine(6.3f, 6.3f, 17.7f, 17.7f, stroke)
                }
                "up" -> {
                    canvas.drawPath(path { moveTo(6.8f, 14.2f); lineTo(12f, 8.8f); lineTo(17.2f, 14.2f) }, stroke)
                }
                "down" -> {
                    canvas.drawPath(path { moveTo(6.8f, 9.8f); lineTo(12f, 15.2f); lineTo(17.2f, 9.8f) }, stroke)
                }
                "trash" -> {
                    canvas.drawLine(5.4f, 6.6f, 18.6f, 6.6f, stroke)
                    canvas.drawLine(9.5f, 4.0f, 14.5f, 4.0f, stroke)
                    canvas.drawRoundRect(rect(7.0f, 6.6f, 17.0f, 19.6f), 1.8f, 1.8f, stroke)
                }
                "shuffle" -> {
                    canvas.drawPath(path { moveTo(4f, 7f); lineTo(9.2f, 7f); lineTo(14.8f, 17f); lineTo(20f, 17f) }, stroke)
                    canvas.drawPath(path { moveTo(4f, 17f); lineTo(9.2f, 17f); lineTo(14.8f, 7f); lineTo(20f, 7f) }, stroke)
                    canvas.drawPath(path { moveTo(17.5f, 4.8f); lineTo(20.2f, 7f); lineTo(17.5f, 9.2f) }, stroke)
                    canvas.drawPath(path { moveTo(17.5f, 14.8f); lineTo(20.2f, 17f); lineTo(17.5f, 19.2f) }, stroke)
                }
                "repeat" -> {
                    canvas.drawPath(path {
                        moveTo(17f, 4.8f); lineTo(20.2f, 7.8f); lineTo(17f, 10.8f)
                        moveTo(4f, 12f); lineTo(4f, 7.8f); lineTo(19.6f, 7.8f)
                        moveTo(7f, 19.2f); lineTo(3.8f, 16.2f); lineTo(7f, 13.2f)
                        moveTo(20f, 12f); lineTo(20f, 16.2f); lineTo(4.4f, 16.2f)
                    }, stroke)
                }
                "logout" -> {
                    canvas.drawPath(path {
                        moveTo(10.5f, 4.8f); lineTo(6.4f, 4.8f)
                        quadTo(4.8f, 4.8f, 4.8f, 6.4f); lineTo(4.8f, 17.6f)
                        quadTo(4.8f, 19.2f, 6.4f, 19.2f); lineTo(10.5f, 19.2f)
                    }, stroke)
                    canvas.drawLine(10.2f, 12f, 19.2f, 12f, stroke)
                    canvas.drawPath(path {
                        moveTo(15.6f, 8.2f); lineTo(19.6f, 12f); lineTo(15.6f, 15.8f)
                    }, stroke)
                }
                "google_drive" -> {
                    val savedCol = fill.color
                    // Authentic 4-Color Google Drive Triangle Ribbon!
                    // Left Green Strip
                    fill.color = Color.parseColor("#0F9D58")
                    canvas.drawPath(path {
                        moveTo(8.5f, 3.8f); lineTo(12.2f, 10.2f); lineTo(6.8f, 19.5f); lineTo(3.1f, 13.2f); close()
                    }, fill)
                    // Right Yellow/Amber Strip
                    fill.color = Color.parseColor("#F4B400")
                    canvas.drawPath(path {
                        moveTo(8.5f, 3.8f); lineTo(15.5f, 3.8f); lineTo(20.9f, 13.2f); lineTo(13.9f, 13.2f); close()
                    }, fill)
                    // Bottom Blue Strip
                    fill.color = Color.parseColor("#4285F4")
                    canvas.drawPath(path {
                        moveTo(6.8f, 19.5f); lineTo(17.2f, 19.5f); lineTo(20.9f, 13.2f); lineTo(10.4f, 13.2f); close()
                    }, fill)
                    // Subtle Red/Teal corner accent for crisp modern Google Drive polish
                    fill.color = Color.parseColor("#EA4335")
                    canvas.drawPath(path {
                        moveTo(15.4f, 13.2f); lineTo(20.9f, 13.2f); lineTo(17.2f, 19.5f); close()
                    }, fill)
                    fill.color = savedCol
                }
                "moon" -> {
                    canvas.drawPath(path {
                        moveTo(15.6f, 4.6f)
                        cubicTo(10.6f, 5.2f, 6.8f, 9.6f, 7.6f, 14.8f)
                        cubicTo(8.3f, 18.8f, 12.2f, 21.0f, 16.4f, 19.8f)
                        cubicTo(13.0f, 18.6f, 11.4f, 15.0f, 12.4f, 11.2f)
                        cubicTo(13.0f, 8.6f, 14.2f, 6.4f, 15.6f, 4.6f)
                        close()
                    }, fill)
                    canvas.drawCircle(17.8f, 7.4f, 1.2f, fill)
                }
                "crossfade" -> {
                    canvas.drawPath(path {
                        moveTo(3.8f, 16.5f)
                        cubicTo(8.2f, 16.5f, 10.2f, 7.5f, 15.2f, 7.5f)
                        lineTo(19.8f, 7.5f)
                    }, stroke)
                    canvas.drawPath(path {
                        moveTo(3.8f, 7.5f)
                        cubicTo(8.2f, 7.5f, 10.2f, 16.5f, 15.2f, 16.5f)
                        lineTo(19.8f, 16.5f)
                    }, stroke)
                    canvas.drawPath(path { moveTo(17.2f, 5.2f); lineTo(20.0f, 7.5f); lineTo(17.2f, 9.8f) }, stroke)
                    canvas.drawPath(path { moveTo(17.2f, 14.2f); lineTo(20.0f, 16.5f); lineTo(17.2f, 18.8f) }, stroke)
                }
                "fps_bolt" -> {
                    canvas.drawPath(path {
                        moveTo(13.4f, 3.4f); lineTo(5.8f, 13.4f); lineTo(11.6f, 13.4f)
                        lineTo(10.6f, 20.6f); lineTo(18.2f, 10.6f); lineTo(12.4f, 10.6f); close()
                    }, fill)
                }
                "globe" -> {
                    canvas.drawCircle(12f, 12f, 8.2f, stroke)
                    canvas.drawLine(3.8f, 12f, 20.2f, 12f, stroke)
                    canvas.drawOval(rect(8.4f, 3.8f, 15.6f, 20.2f), stroke)
                }
                "mood_spark" -> {
                    canvas.drawPath(path {
                        moveTo(12f, 3.6f)
                        quadTo(12.6f, 11.4f, 20.4f, 12f)
                        quadTo(12.6f, 12.6f, 12f, 20.4f)
                        quadTo(11.4f, 12.6f, 3.6f, 12f)
                        quadTo(11.4f, 11.4f, 12f, 3.6f)
                        close()
                    }, fill)
                }
                "shield_filter" -> {
                    canvas.drawPath(path {
                        moveTo(12f, 3.6f); lineTo(19.0f, 6.4f); lineTo(19.0f, 11.8f)
                        cubicTo(19.0f, 16.0f, 15.8f, 19.2f, 12f, 20.6f)
                        cubicTo(8.2f, 19.2f, 5.0f, 16.0f, 5.0f, 11.8f)
                        lineTo(5.0f, 6.4f); close()
                    }, stroke)
                    canvas.drawPath(path { moveTo(9.0f, 12.1f); lineTo(11.2f, 14.3f); lineTo(15.4f, 9.8f) }, stroke)
                }
                "trending" -> {
                    canvas.drawPath(path { moveTo(4.2f, 16.8f); lineTo(9.4f, 11.4f); lineTo(13.2f, 14.4f); lineTo(19.6f, 7.2f) }, stroke)
                    canvas.drawPath(path { moveTo(15.2f, 7.2f); lineTo(19.8f, 7.2f); lineTo(19.8f, 11.8f) }, stroke)
                }
            }
            canvas.restore()
        }
        override fun setAlpha(a: Int) { stroke.alpha = a; boldStroke.alpha = a; fill.alpha = a; softFill.alpha = (a * 52) / 255 }
        override fun setColorFilter(cf: ColorFilter?) { stroke.colorFilter = cf; boldStroke.colorFilter = cf; fill.colorFilter = cf; softFill.colorFilter = cf }
        @Suppress("OVERRIDE_DEPRECATION")
        override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
    }
}
