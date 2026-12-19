// NovaPulse v8.0 — Direct PDF PYQ Cloud Hub, Year Folders & Native PDF Reader
package com.darkeio.studypulse

import android.Manifest
import android.annotation.SuppressLint
import android.app.AlarmManager
import android.app.DatePickerDialog
import android.app.Dialog
import android.app.PendingIntent
import android.app.TimePickerDialog
import android.appwidget.AppWidgetManager
import android.content.BroadcastReceiver
import android.content.ClipData
import android.content.IntentFilter
import android.content.ClipboardManager
import android.content.ComponentName
import android.content.ContentUris
import android.content.Context
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.content.res.ColorStateList
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorFilter
import android.graphics.LinearGradient
import android.graphics.Outline
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.animation.ObjectAnimator
import android.animation.ValueAnimator
import android.graphics.drawable.ClipDrawable
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.LayerDrawable
import android.graphics.drawable.RippleDrawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.provider.AlarmClock
import android.provider.MediaStore
import android.provider.OpenableColumns
import android.provider.Settings
import android.speech.RecognizerIntent
import android.text.Editable
import android.text.InputType
import android.text.SpannableString
import android.text.Spanned
import android.text.TextUtils
import android.text.TextWatcher
import android.text.style.ForegroundColorSpan
import android.util.LruCache
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.ViewOutlineProvider
import android.view.Window
import android.view.WindowManager
import android.view.animation.DecelerateInterpolator
import android.view.animation.OvershootInterpolator
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.Button
import android.widget.CheckBox
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.TextView
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.SwitchCompat
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.bumptech.glide.Glide
import com.bumptech.glide.load.DecodeFormat
import com.bumptech.glide.load.engine.DiskCacheStrategy
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.concurrent.Executors

class MainActivity : AppCompatActivity() {

    private lateinit var prefs: PrefsManager
    private lateinit var weatherManager: WeatherManager
    private val mainHandler = Handler(Looper.getMainLooper())

    private var uiInitialized = false
    private var powerReceiverRegistered = false
    private val livePowerStateReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            if (!uiInitialized) return
            mainHandler.postDelayed({
                try {
                    HyperReactorChargingWidgetProvider.updateAll(applicationContext)
                    BatteryPulseRingWidgetProvider.updateAll(applicationContext)
                    if (widgetGalleryBuilt) {
                        widgetPreviewCache.evictAll()
                        renderWidgetStudioCards()
                    }
                } catch (_: Throwable) {
                }
            }, 250L)
        }
    }
    private val startupErrors = mutableListOf<String>()

    // Global Art & Top Bar
    private lateinit var ivAppCosmicBg: ImageView
    private lateinit var topBarNormal: View
    private lateinit var tvTopTitle: TextView
    private lateinit var tvTopModeBadge: TextView
    private lateinit var tvTopStatusBadge: TextView

    // 5 Tabs
    private lateinit var tabHome: View
    private lateinit var tabWidgets: View
    private lateinit var tabMusic: View
    private lateinit var tabStudy: View
    private lateinit var tabSettings: View

    private lateinit var ivNavHome: ImageView
    private lateinit var ivNavWidgets: ImageView
    private lateinit var ivNavMusic: ImageView
    private lateinit var ivNavStudy: ImageView
    private lateinit var ivNavSettings: ImageView
    private lateinit var tvNavHome: TextView
    private lateinit var tvNavWidgets: TextView
    private lateinit var tvNavStudy: TextView
    private lateinit var tvNavSettings: TextView

    // Sidebar
    private lateinit var sidebarBackdrop: FrameLayout
    private lateinit var sidebarPanel: LinearLayout
    private lateinit var ivSideDevPhoto: ImageView
    private lateinit var tvSideDevName: TextView
    private lateinit var tvSideDevHandle: TextView
    private lateinit var tvSideDevBio: TextView
    private lateinit var tvSideModeBadge: TextView
    private lateinit var btnSideSwitchMode: TextView

    // Home Tab
    private lateinit var ivHomeHeroBanner: ImageView
    private lateinit var tvHomeWelcomeName: TextView
    private lateinit var tvHomeQuote: TextView
    private lateinit var btnStartStop: TextView
    private lateinit var tvHomeStatus: TextView
    private lateinit var tvTileLikedCount: TextView
    private lateinit var tvTileLocalCount: TextView
    private lateinit var ivHomeWeatherBg: ImageView
    private lateinit var homeWeatherIcon: WeatherIconView
    private lateinit var tvHomeTemp: TextView
    private lateinit var tvHomeCity: TextView
    private lateinit var tvHomeWeatherSub: TextView
    private lateinit var tvHomeExamTitle: TextView
    private lateinit var tvHomeExamDate: TextView
    private lateinit var ivHomeCountdownRing: ImageView
    private lateinit var tvHomeDaysLeft: TextView
    private lateinit var tvHomeStudyTime: TextView
    private lateinit var tvHomeStudyBreakdown: TextView
    private lateinit var pbHomeStudy: ProgressBar
    private lateinit var homeRecentCarousel: LinearLayout

    // Widgets & Style Tab
    private lateinit var btnThemeBlueGold: TextView
    private lateinit var btnThemeEmerald: TextView
    private lateinit var btnThemeRose: TextView
    private lateinit var widgetGalleryContainer: LinearLayout
    private lateinit var etSigName: EditText
    private lateinit var etSigTagline: EditText
    private lateinit var etQuickNote: EditText
    private lateinit var etSocialChatLabel: EditText
    private lateinit var etSocialReelsLabel: EditText
    private lateinit var switchSmartGlow: SwitchCompat
    private lateinit var switchAutoShrink: SwitchCompat
    private lateinit var btnShrink5: TextView
    private lateinit var btnShrink10: TextView
    private lateinit var btnShrink20: TextView
    private lateinit var switchGhostMode: SwitchCompat
    private lateinit var switchNightShield: SwitchCompat
    private lateinit var switchShowAnime: SwitchCompat
    private lateinit var switchShowTime: SwitchCompat
    private lateinit var switchKeepAwake: SwitchCompat

    // Redesigned NovaMusic Tab
    private lateinit var musicRootLinear: LinearLayout
    private lateinit var ivMusicHeroBanner: ImageView
    private lateinit var etMusicSearch: EditText
    private lateinit var btnMusicSearchClear: ImageView
    private lateinit var tvMusicListHeading: TextView
    private lateinit var tvMusicStatus: TextView
    private lateinit var musicListContainer: LinearLayout
    private lateinit var musicRecentCarousel: LinearLayout
    private lateinit var tvPhoneMusicBanner: TextView
    private val musicFilterChips = mutableMapOf<String, Triple<LinearLayout, ImageView, TextView>>()

    // Redesigned PDF Library Study Tab (All PDFs / Recent / Favorites — NO Folders)
    private data class PdfLibraryEntry(
        val uri: String,
        val title: String,
        val dateText: String,
        val sizeText: String,
        val isFavorite: Boolean
    )

    private var pdfRootLinear: LinearLayout? = null
    private var ivPdfHeroBanner: ImageView? = null
    private var pdfSearchRow: LinearLayout? = null
    private var etPdfSearch: EditText? = null
    private var pdfListContainer: LinearLayout? = null
    private var tvPdfSectionHeading: TextView? = null
    private var tvPdfCountLabel: TextView? = null
    private val pdfFilterChips = mutableMapOf<String, Triple<LinearLayout, ImageView, TextView>>()
    private var activePdfFilter = "ALL"
    private val pdfScanExecutor = Executors.newSingleThreadExecutor()
    @Volatile
    private var devicePdfsCache: List<PdfLibraryEntry> = emptyList()
    @Volatile
    private var isScanningDevicePdfs = false

    // Home Tab Flagship Exam Date-Sheet Card (Zero Test clutter; Admin +Add + 3-Dots Archive Menu)
    private data class ArchivedExamSchedule(
        val id: String,
        val name: String,
        val savedAt: Long,
        val items: List<ExamSheetItem>
    )
    private var homeExamSheetContainer: LinearLayout? = null
    private var examDoneExpanded = false
    private var tvHomeExamCountBadge: TextView? = null
    private var btnHomeAddExam: TextView? = null
    private var tvHomeExamScheduleTitle: TextView? = null
    private var tvHomeExamScheduleSub: TextView? = null
    private var examMetaCloudListenerAttached = false
    private var launchedAsExternalRelay = false

    // Settings Quick-Control Switch Refs (Synced live across Music App & Main App!)
    private var swSettingsOnlyMusicRef: SwitchCompat? = null
    private var swSettingsMedicalRef: SwitchCompat? = null
    private var swSettingsAutoBootRef: SwitchCompat? = null
    private var swSettingsKeepAwakeRef: SwitchCompat? = null
    private var syncingSettingsSwitches = false

    // Cloud Hub: Google Login, Bell Notification Inbox, Admin Control Center & Help Section
    private var loginOverlay: FrameLayout? = null
    private var inboxOverlay: FrameLayout? = null
    private var refreshInboxFn: (() -> Unit)? = null
    private var adminOverlay: FrameLayout? = null
    private var refreshAdminFn: (() -> Unit)? = null
    private var helpOverlay: FrameLayout? = null
    private var termsOverlay: FrameLayout? = null
    private var setTermsMandatoryFn: ((Boolean) -> Unit)? = null
    private var aboutOverlay: FrameLayout? = null
    private data class FormulaPdfItem(
        val uri: String,
        val title: String,
        val subject: String,
        val addedAt: Long
    )

    private var formulaBankOverlay: FrameLayout? = null
    private var refreshFormulaBankFn: ((String?) -> Unit)? = null
    private var scratchpadOverlay: FrameLayout? = null
    private var refreshScratchpadFn: (() -> Unit)? = null
    private var refreshSettingsFormulaCountsFn: (() -> Unit)? = null
    private var tvFullTastePill: TextView? = null
    private var pendingFormulaSubject: String = "Physics"
    private var pendingSharedPyqDeepLink: Pair<String, String>? = null

    private var liveRoomsOverlay: FrameLayout? = null
    private var tabPyq: ScrollView? = null
    private var pyqReaderOverlay: FrameLayout? = null
    private var refreshPyqFn: (() -> Unit)? = null
    // System gamification removed cleanly in OMEGA-22
    private var prismTransitionView: NovaPulsePrismOverlay? = null
    private var vinylPulseAnimator: ObjectAnimator? = null
    private var selectLiveHubSectionFn: ((Int) -> Unit)? = null
    private var refreshLiveHubFn: (() -> Unit)? = null
    private var tvMusicLiveRoomBadge: TextView? = null
    private var btnTopBell: FrameLayout? = null
    private var tvBellUnreadBadge: TextView? = null
    private var btnTopAdmin: TextView? = null
    private var btnTopPremium: TextView? = null
    private var btnSideAdmin: TextView? = null
    private var btnSideAdminPremium: TextView? = null
    private var adminPremiumOverlay: FrameLayout? = null
    private var refreshAdminPremiumFn: (() -> Unit)? = null
    private var tvStudioPlanBanner: TextView? = null
    // Coin chips removed cleanly in OMEGA-22
    private var tvSettingsAccountSummary: TextView? = null
    private var tvSettingsAccountRole: TextView? = null

    // Pure Full-Screen Spotify Music UI, Main-App Hibernation (0% Lag) & Spotify Rooms Sheet
    private var spotifyMusicUi: NovaSpotifyMusicUi? = null
    private var mainAppSuspendedForMusic = false
    private var liveRoomsSheetCard: LinearLayout? = null
    private val ownerHomeSyncListener: () -> Unit = {
        if (uiInitialized && !isFinishing && !isDestroyed && !mainAppSuspendedForMusic) {
            refreshMusicStatsAndCarousels(force = true)
            tvFullTastePill?.text = NovaSpotifyTasteEngine.getTasteBadgeText(this)
            updateSleepTimerPill()
        }
    }

    // Dedicated Full-Screen Collection Page Overlay
    private var collectionOverlay: FrameLayout? = null
    private var collectionRootLinear: LinearLayout? = null
    private var ivCollectionHero: ImageView? = null
    private var tvCollectionTitle: TextView? = null
    private var tvCollectionSubtitle: TextView? = null
    private var collectionTracksContainer: LinearLayout? = null
    private var activeCollectionKey: String? = null
    private var activeCollectionTracks: List<NovaTrack> = emptyList()

    // Mini-Player & Redesigned Solid Full-Screen Player Overlay
    private lateinit var miniPlayerBar: LinearLayout
    private lateinit var ivMiniArt: ImageView
    private lateinit var tvMiniTitle: TextView
    private lateinit var tvMiniArtist: TextView
    private lateinit var btnMiniPlayPause: ImageView
    private var miniLoadingSpinner: ProgressBar? = null

    private lateinit var fullPlayerOverlay: FrameLayout
    private lateinit var fullPlayerCard: View
    private lateinit var tvFullPlayerBadge: TextView
    private lateinit var btnFullPlayerLike: TextView
    private lateinit var ivFullPlayerArt: ImageView
    private lateinit var tvFullPlayerTitle: TextView
    private lateinit var tvFullPlayerArtist: TextView
    private lateinit var seekFullMusic: SeekBar
    private lateinit var tvFullElapsed: TextView
    private lateinit var tvFullTotal: TextView
    private lateinit var btnFullShuffle: TextView
    private lateinit var btnFullPlayPause: ImageView
    private lateinit var btnFullRepeat: TextView
    private lateinit var btnFullAutoNext: TextView
    private var btnFullDownloadDevice: LinearLayout? = null
    private var btnFullUpNext: TextView? = null
    private var btnFullSleepTimer: TextView? = null
    private var btnFullSoundFx: TextView? = null
    private var fullLoadingPill: LinearLayout? = null

    // Legacy Study Views (bound for XML compatibility + synced with Settings/Sidebar tools)
    private lateinit var tvStudyLastPdfTitle: TextView
    private lateinit var btnModeBoard: TextView
    private lateinit var btnModeMedical: TextView
    private lateinit var tvTrackedAppsSummary: TextView
    private lateinit var etExamTitle: EditText
    private lateinit var btnPickExamDate: TextView
    private lateinit var btnGoal2h: TextView
    private lateinit var btnGoal4h: TextView
    private lateinit var btnGoal6h: TextView
    private lateinit var examSheetContainer: LinearLayout
    private lateinit var tvRefBankTitle: TextView
    private lateinit var btnMedicalCalc: TextView
    private lateinit var btnSubAll: TextView
    private lateinit var btnSub1: TextView
    private lateinit var btnSub2: TextView
    private lateinit var btnSub3: TextView
    private lateinit var etHubFormulaSearch: EditText
    private lateinit var tvHubFormulaResult: TextView
    private lateinit var etHubScratchpad: EditText

    // Settings Tab
    private lateinit var tvPermStatus: TextView
    private lateinit var switchAutoBoot: SwitchCompat
    private lateinit var etManualCity: EditText
    private lateinit var ivSettingsDevPhoto: ImageView
    private lateinit var etDevName: EditText
    private lateinit var etDevHandle: EditText
    private lateinit var etDevBio: EditText
    private lateinit var tvFooterWatermark: TextView
    private var tvSettingsStudySummary: TextView? = null

    private val permStatusBadges = mutableMapOf<String, TextView>()

    // 0=Home, 1=Widgets, 2=Music(Center), 3=Study(PDF Library), 4=Settings
    private var currentTab = 0
    private var selectedSubject = "ALL"
    private var pickingMode = "study_gif"
    private var pendingExamMillis: Long = 0L
    private data class TrackRowHolder(
        val trackId: String,
        val row: LinearLayout,
        val titleTv: TextView,
        val playBtn: ImageView,
        val spinner: ProgressBar,
        val eqIcon: ImageView
    )

    private val musicRowHolders = LinkedHashMap<String, TrackRowHolder>()
    private val collectionRowHolders = LinkedHashMap<String, TrackRowHolder>()

    private var currentTrackList: MutableList<NovaTrack> = mutableListOf()
    private var localSongsCache: List<NovaTrack> = emptyList()
    private var userSeekingMusic = false
    private var activeMusicFilter = "ALL"

    // Instagram-style Endless Song Feed state
    private var endlessFeedBatchIndex = 0
    private var endlessSearchPage = 1
    private var activeSearchQuery = ""
    private var isFetchingEndlessBatch = false
    private var endlessFooterPill: LinearLayout? = null
    private var endlessFooterText: TextView? = null
    private var endlessFooterSpinner: ProgressBar? = null

    // Premium Welcome Hero + Sidebar Dynamic Stats refs
    private var tvHomeGreetingPill: TextView? = null
    private var tvSideStatDays: TextView? = null
    private var tvSideStatLiked: TextView? = null
    private var tvSideStatLocal: TextView? = null

    // Ultra-Smooth 90Hz/120Hz/144Hz Lazy-Loading & Background Offload Engine
    private val bgUiExecutor = Executors.newSingleThreadExecutor()
    private val widgetRenderExecutor = Executors.newFixedThreadPool(2)
    private val widgetPreviewCache = object : LruCache<String, Bitmap>(14 * 1024) {
        override fun sizeOf(key: String, value: Bitmap): Int = (value.byteCount / 1024).coerceAtLeast(1)
    }
    private var activeWidgetCategory = "ALL"
    private var widgetStudioListContainer: LinearLayout? = null
    private var pendingWidgetRefreshRunnable: Runnable? = null
    private var lastDevPhotoUriRendered: String? = null
    private var lastPermissionsSyncMs = 0L
    private var lastCountdownCacheKey = ""
    private var cachedCountdownRing: Bitmap? = null
    private var lastCarouselSignature = ""
    private var lastPlayingRowKey = ""
    private var lastExamSheetSignature = ""
    private var lastPdfListSignature = ""
    @Volatile
    private var lastUsageRefreshMs = 0L
    private var lastUiSyncMs = 0L
    private var lastWidgetRefreshMs = 0L

    // On-Demand Lazy Initialization Flags (keeps app cold-start fast & low-RAM!)
    private var pyqTabBuilt = false
    private var studyPdfUiBuilt = false
    private var widgetGalleryBuilt = false
    private var settingsEnhancedBuilt = false
    private var sidebarEnhancedBuilt = false
    private var musicFeedInitialized = false
    private var pdfVisibleLimit = 20
    private var cachedStatusBarTop = 0
    private var fullAppBooted = false

    private fun onlyMusicPrefs() = getSharedPreferences("novapulse_only_music_v1", Context.MODE_PRIVATE)
    private fun isOnlyMusicModeEnabled(): Boolean = onlyMusicPrefs().getBoolean("only_music_enabled", false)

    private fun silenceAllNonMusicServicesAndAlarms() {
        try {
            if (OverlayService.isRunning) {
                prefs.overlayWasRunning = false
                stopService(Intent(this, OverlayService::class.java))
            }
        } catch (_: Throwable) {}
        try {
            prefs.getExamSheetList().forEach { ExamReminderManager.cancelExamReminder(this, it.id) }
        } catch (_: Throwable) {}
        try {
            val am = getSystemService(Context.ALARM_SERVICE) as AlarmManager
            val pi = PendingIntent.getBroadcast(
                this,
                501,
                Intent(this, BootReceiver::class.java).apply { action = BootReceiver.ACTION_REFRESH_WIDGETS },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            am.cancel(pi)
        } catch (_: Throwable) {}
    }

    private fun syncSettingsQuickSwitches() {
        syncingSettingsSwitches = true
        try {
            swSettingsOnlyMusicRef?.isChecked = isOnlyMusicModeEnabled()
            swSettingsMedicalRef?.isChecked = isMedicalMode()
            swSettingsAutoBootRef?.isChecked = prefs.autoStartOnBoot
            swSettingsKeepAwakeRef?.isChecked = prefs.keepScreenAwake
        } finally {
            syncingSettingsSwitches = false
        }
    }

    private fun setOnlyMusicModeEnabled(enabled: Boolean) {
        onlyMusicPrefs().edit().putBoolean("only_music_enabled", enabled).apply()
        syncSettingsQuickSwitches()
        if (enabled) {
            silenceAllNonMusicServicesAndAlarms()
            mainHandler.removeCallbacks(musicSeekTicker)
            mainHandler.removeCallbacks(inboxTimerTicker)
            Toast.makeText(this, "Only Music Mode ON — Sirf NovaMusic chalega (0% Lag)", Toast.LENGTH_LONG).show()
            switchTab(2)
        } else {
            ensureFullAppBooted()
            Toast.makeText(this, "Only Music Mode OFF — Full NovaPulse restored!", Toast.LENGTH_SHORT).show()
            switchTab(0)
        }
    }

    private fun ensureFullAppBooted() {
        if (fullAppBooted) return
        fullAppBooted = true
        safeRun("seedPdfLib") { seedLastPdfIntoLibraryIfNeeded() }
        safeRun("mockupMusic") { buildMockupNovaMusicUi() }
        safeRun("flushCards") {
            applyFlushHomeCards()
            upgradeHomeWelcomeAndOverlayUi()
        }
        safeRun("homeExamSheet") { injectHomeExamSheetCard() }
        safeRun("pyqAndMastFooter") { setupPyqAndMastFooterUi() }
        safeRun("artwork") { loadAppArtwork() }
        bgUiExecutor.execute {
            try { schedulePeriodicWidgetRefresh() } catch (_: Throwable) {}
            try { ExamReminderManager.rescheduleAll(applicationContext) } catch (_: Throwable) {}
        }
        safeRun("weather") { fetchAndDisplayWeather() }
    }

    // Guaranteed Voice Search fallback launcher for Google Widget Mic button
    private val voiceSearchFallbackLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { res ->
        val spoken = res.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()?.trim()
        if (!spoken.isNullOrBlank()) {
            try {
                val url = "https://www.google.com/search?q=" + Uri.encode(spoken)
                startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                })
                finish()
            } catch (_: Exception) {
            }
        }
    }

    private var pendingAdminPdfCallback: ((Uri) -> Unit)? = null

    private val adminPyqPdfPicker = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null && uiInitialized) {
            try {
                contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            } catch (_: Exception) {
            }
            pendingAdminPdfCallback?.invoke(uri)
        }
        pendingAdminPdfCallback = null
    }

    private val newsSlotRefreshers = mutableListOf<() -> Unit>()
    private var pendingAdminNewsPhotoCallback: ((Uri) -> Unit)? = null

    private val adminNewsPhotoPicker = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null && uiInitialized) {
            try {
                contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            } catch (_: Exception) {
            }
            pendingAdminNewsPhotoCallback?.invoke(uri)
        }
        pendingAdminNewsPhotoCallback = null
    }

    private fun refreshAllNewsSlots() {
        for (fn in newsSlotRefreshers) {
            try {
                fn.invoke()
            } catch (_: Throwable) {
            }
        }
    }

    private fun openNewsAdLink(rawUrl: String) {
        val clean = rawUrl.trim()
        if (clean.isBlank()) return
        try {
            val uri = Uri.parse(clean)
            val sharedPyq = NovaPyqHub.extractPyqIdFromUri(uri)
            if (sharedPyq != null) {
                switchTab(1)
                NovaPyqHub.openSharedPdfById(this, sharedPyq.first, sharedPyq.second)
                return
            }
            val isRoom = (uri.scheme.equals("novapulse", true) && uri.host.equals("room", true)) ||
                !uri.getQueryParameter("room").isNullOrBlank()
            if (isRoom) {
                openLiveRoomsAndRadio(0)
                NovaLiveHub.joinRoomByInviteInput(this, clean) { _, msg ->
                    Toast.makeText(this, msg, Toast.LENGTH_LONG).show()
                }
                return
            }
            val finalUrl = if (clean.startsWith("http://") || clean.startsWith("https://")) clean else "https://$clean"
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(finalUrl)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            })
        } catch (t: Throwable) {
            Toast.makeText(this, "Could not open link: ${t.message}", Toast.LENGTH_SHORT).show()
        }
    }

    private fun maybeShowStartupPopupNews() {
        if (!uiInitialized || isFinishing || isDestroyed) return
        if (!prefs.termsAccepted || !NovaCloudHub.isSignedIn()) return
        NovaCloudHub.showStartupPopupNewsIfAvailable(this) { url -> openNewsAdLink(url) }
    }

    private var pendingPremiumWidgetPhotoKey: String = ""

    private val premiumWidgetPhotoPicker = registerForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris: List<Uri> ->
        if (uris.isNotEmpty() && uiInitialized && pendingPremiumWidgetPhotoKey.isNotBlank()) {
            val savedStrs = mutableListOf<String>()
            for (u in uris) {
                try {
                    contentResolver.takePersistableUriPermission(u, Intent.FLAG_GRANT_READ_URI_PERMISSION)
                } catch (_: Throwable) {
                }
                savedStrs.add(u.toString())
            }
            val firstUri = savedStrs.first()
            when {
                pendingPremiumWidgetPhotoKey == "wid_photo_folder" -> {
                    NovaPremiumWidgetsHub.setFolderPhotoUris(this, savedStrs)
                    Toast.makeText(this, "Added ${savedStrs.size} photo(s) to 3D Photo Prism!", Toast.LENGTH_LONG).show()
                }
                pendingPremiumWidgetPhotoKey == "google_bg" -> {
                    val cur = NovaWidgetEffectsEngine.getGoogleWidgetConfig(this)
                    NovaWidgetEffectsEngine.saveGoogleWidgetConfig(this, cur.copy(bgPhotoUri = firstUri))
                    Toast.makeText(this, "Google background photo applied!", Toast.LENGTH_SHORT).show()
                }
                pendingPremiumWidgetPhotoKey == "google_logo" -> {
                    val cur = NovaWidgetEffectsEngine.getGoogleWidgetConfig(this)
                    NovaWidgetEffectsEngine.saveGoogleWidgetConfig(
                        this,
                        cur.copy(logoMode = NovaWidgetEffectsEngine.GOOGLE_LOGO_CUSTOM_PHOTO, customLogoUri = firstUri)
                    )
                    Toast.makeText(this, "Custom Google logo photo applied!", Toast.LENGTH_SHORT).show()
                }
                pendingPremiumWidgetPhotoKey.startsWith("meta_") -> {
                    val wKey = pendingPremiumWidgetPhotoKey.removePrefix("meta_")
                    val cur = NovaWidgetEffectsEngine.getWidgetMeta(this, wKey)
                    NovaWidgetEffectsEngine.saveWidgetMeta(this, wKey, cur.copy(bgPhotoUri = firstUri))
                    Toast.makeText(this, "Widget background photo applied!", Toast.LENGTH_SHORT).show()
                }
                else -> {
                    NovaPremiumWidgetsHub.setWidgetPhotoUri(this, pendingPremiumWidgetPhotoKey, firstUri)
                    Toast.makeText(this, "Photo applied to widget!", Toast.LENGTH_SHORT).show()
                }
            }
            widgetPreviewCache.evictAll()
            refreshWidgetsAsync(force = true)
            if (widgetGalleryBuilt) renderWidgetStudioCards()
        }
        pendingPremiumWidgetPhotoKey = ""
    }

    // Animated Video (.mp4/.webm), Animated GIF (.gif) & Static Photo Picker for Issue 01 Motion Polaroid!
    private val polaroidMediaPicker = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null && uiInitialized) {
            try {
                contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            } catch (_: Throwable) {
            }
            val mType = NovaRebornHub.detectMediaType(this, uri)
            val cur = NovaRebornHub.getPolaroidConfig(this)
            NovaRebornHub.savePolaroidConfig(this, cur.copy(mediaUri = uri.toString(), mediaType = mType))
            widgetPreviewCache.evictAll()
            refreshWidgetsAsync(force = true)
            if (widgetGalleryBuilt) renderWidgetStudioCards()
            val label = when (mType) {
                "video" -> "Animated Video loop applied to Issue 01 Polaroid!"
                "gif" -> "Animated GIF loop applied to Issue 01 Polaroid!"
                else -> "Photo applied to Issue 01 Polaroid!"
            }
            Toast.makeText(this, label, Toast.LENGTH_LONG).show()
        }
    }

    private val formulaPdfPicker = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null && uiInitialized) {
            try {
                contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            } catch (_: Exception) {
            }
            addFormulaPdfForSubject(uri, pendingFormulaSubject)
        }
    }

    private val pdfLibraryPicker = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null && uiInitialized) {
            try {
                contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            } catch (_: Exception) {
            }
            recordPdfInLibrary(uri)
            renderPdfLibraryList()
            val i = Intent(this, PdfReaderActivity::class.java).apply {
                putExtra(PdfReaderActivity.EXTRA_PDF_URI, uri.toString())
            }
            startActivity(i)
        }
    }

    private val musicSeekTicker = object : Runnable {
        override fun run() {
            if (!uiInitialized) return
            if (NovaMusicEngine.isPlaying && !userSeekingMusic && fullPlayerOverlay.visibility == View.VISIBLE) {
                val pos = NovaMusicEngine.getCurrentPositionMs()
                val dur = NovaMusicEngine.getDurationMs().coerceAtLeast(1)
                seekFullMusic.max = dur
                seekFullMusic.progress = pos.coerceIn(0, dur)
                tvFullElapsed.text = formatMs(pos)
                tvFullTotal.text = formatMs(dur)
                updateSleepTimerPill()
            }
            if (NovaMusicEngine.isPlaying && fullPlayerOverlay.visibility == View.VISIBLE) {
                mainHandler.postDelayed(this, 750L)
            }
        }
    }

    private val novaMusicListener: (NovaTrack?, Boolean) -> Unit = { track, playing ->
        runOnUiThread {
            if (!uiInitialized || isFinishing || isDestroyed) return@runOnUiThread
            if (mainAppSuspendedForMusic) return@runOnUiThread // 0% Lag: main app suspended while NovaMusic is open!
            safeRun("musicListener") {
                updateAllPlayerViews(track, playing)
                val rowKey = "${track?.id}_${playing}_${NovaMusicEngine.isLoading}"
                if (rowKey != lastPlayingRowKey) {
                    lastPlayingRowKey = rowKey
                    // O(1) Zero-Lag in-place row update (NO removeAllViews() stutter when tapping Play!)
                    patchTrackRowsInPlace(musicRowHolders, track?.id, playing, NovaMusicEngine.isLoading)
                    if (collectionOverlay?.visibility == View.VISIBLE && activeCollectionKey != null) {
                        patchTrackRowsInPlace(collectionRowHolders, track?.id, playing, NovaMusicEngine.isLoading)
                    }
                }
                if (playing && fullPlayerOverlay.visibility == View.VISIBLE) {
                    mainHandler.removeCallbacks(musicSeekTicker)
                    mainHandler.post(musicSeekTicker)
                }
            }
        }
    }

    private val mediaPicker = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null && uiInitialized) {
            try {
                contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            } catch (_: Exception) {
            }
            when (pickingMode) {
                "study_gif" -> {
                    prefs.studyGifUri = uri.toString()
                    Toast.makeText(this, "Study Anime GIF updated", Toast.LENGTH_SHORT).show()
                    notifyOverlayRefresh()
                }
                "music_gif" -> {
                    prefs.musicGifUri = uri.toString()
                    Toast.makeText(this, "Music Anime GIF updated", Toast.LENGTH_SHORT).show()
                    notifyOverlayRefresh()
                }
                "dev_photo" -> {
                    prefs.devPhotoUri = uri.toString()
                    renderDeveloperProfile()
                    spotifyMusicUi?.refreshProfileUi()
                    NovaFriendZone.schedulePresencePush()
                    Toast.makeText(this, "Profile photo updated", Toast.LENGTH_SHORT).show()
                }
                "widget_photo" -> {
                    prefs.photoWidgetUri = uri.toString()
                    refreshWidgetsAsync()
                    Toast.makeText(this, "Photo Frame widget updated", Toast.LENGTH_SHORT).show()
                }
                "app_bg" -> {
                    prefs.bgAppPhotoUri = uri.toString()
                    loadAppArtwork()
                    Toast.makeText(this, "App wallpaper updated", Toast.LENGTH_SHORT).show()
                }
                "hero_bg" -> {
                    prefs.heroBannerPhotoUri = uri.toString()
                    loadAppArtwork()
                    Toast.makeText(this, "Home Hero Banner updated", Toast.LENGTH_SHORT).show()
                }
                "weather_bg" -> {
                    prefs.weatherCardPhotoUri = uri.toString()
                    loadAppArtwork()
                    Toast.makeText(this, "Weather card photo updated", Toast.LENGTH_SHORT).show()
                }
                "music_cover_bg" -> {
                    prefs.defaultMusicCoverUri = uri.toString()
                    loadAppArtwork()
                    updateAllPlayerViews(NovaMusicEngine.currentTrack, NovaMusicEngine.isPlaying)
                    Toast.makeText(this, "Default music cover updated", Toast.LENGTH_SHORT).show()
                }
                "pdf_hero_bg" -> {
                    customArtPrefs().edit().putString("pdf_hero_bg", uri.toString()).apply()
                    loadAppArtwork()
                    Toast.makeText(this, "PDF Library banner updated", Toast.LENGTH_SHORT).show()
                }
                "liked_card_bg" -> {
                    customArtPrefs().edit().putString("liked_card_bg", uri.toString()).apply()
                    refreshMusicStatsAndCarousels(force = true)
                    if (collectionOverlay?.visibility == View.VISIBLE && activeCollectionKey == "LIKED") {
                        refreshActiveCollectionContent()
                    }
                    Toast.makeText(this, "Liked Card photo updated", Toast.LENGTH_SHORT).show()
                }
                "fav_card_bg" -> {
                    customArtPrefs().edit().putString("fav_card_bg", uri.toString()).apply()
                    refreshMusicStatsAndCarousels(force = true)
                    if (collectionOverlay?.visibility == View.VISIBLE && activeCollectionKey == "FAVOURITES") {
                        refreshActiveCollectionContent()
                    }
                    Toast.makeText(this, "Favourites Card photo updated", Toast.LENGTH_SHORT).show()
                }
                "offline_card_bg" -> {
                    customArtPrefs().edit().putString("offline_card_bg", uri.toString()).apply()
                    refreshMusicStatsAndCarousels(force = true)
                    if (collectionOverlay?.visibility == View.VISIBLE && activeCollectionKey == "OFFLINE") {
                        refreshActiveCollectionContent()
                    }
                    Toast.makeText(this, "Offline Card photo updated", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    private val locationLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        if (!uiInitialized) return@registerForActivityResult
        val granted = results[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            results[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (granted) {
            Toast.makeText(this, "GPS Weather enabled", Toast.LENGTH_SHORT).show()
            fetchAndDisplayWeather()
            notifyOverlayRefresh()
        } else {
            Toast.makeText(this, "Auto-IP weather layer remains active", Toast.LENGTH_SHORT).show()
        }
        safeRun("syncAfterLoc") { syncUiState() }
    }

    private val googleSignInLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        NovaCloudHub.handleGoogleSignInResult(this, result.data) { ok, msg ->
            Toast.makeText(this, msg, Toast.LENGTH_LONG).show()
            if (ok) {
                loginOverlay?.visibility = View.GONE
            }
            safeRun("syncAfterGoogleLogin") {
                NovaPremiumSystem.syncFromCloud(this) {
                    if (uiInitialized && !isFinishing && !isDestroyed) {
                        syncCloudAuthUiState()
                        if (widgetGalleryBuilt) renderWidgetStudioCards()
                        refreshWidgetsAsync(force = true)
                    }
                }
                syncCloudAuthUiState()
                renderDeveloperProfile()
                refreshWidgetsAsync(force = true)
                pendingSharedPyqDeepLink?.let { (docId, titleHint) ->
                    pendingSharedPyqDeepLink = null
                    switchTab(1)
                    NovaPyqHub.openSharedPdfById(this, docId, titleHint)
                }
            }
        }
    }

    private val inboxTimerTicker = object : Runnable {
        override fun run() {
            if (!uiInitialized) return
            if (inboxOverlay?.visibility == View.VISIBLE) {
                refreshInboxFn?.invoke()
                mainHandler.postDelayed(this, 1000L)
            }
        }
    }

    private val audioPermLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (!uiInitialized) return@registerForActivityResult
        if (granted) {
            Toast.makeText(this, "Phone Music library loaded", Toast.LENGTH_SHORT).show()
            loadLocalSongsIntoUnifiedList(forceShow = true)
        } else {
            Toast.makeText(this, "Audio permission denied", Toast.LENGTH_SHORT).show()
        }
        safeRun("syncAfterAudio") { syncUiState() }
    }

    private fun safeRun(tag: String, block: () -> Unit) {
        try {
            block()
        } catch (t: Throwable) {
            startupErrors.add("[$tag] ${t.javaClass.simpleName}: ${t.message}")
        }
    }

    private fun showFatalCrashScreen(stage: String, t: Throwable) {
        uiInitialized = false
        val report = buildString {
            append("NovaPulse Startup Error [$stage]\n\n")
            append("${t.javaClass.name}: ${t.message}\n\n")
            val cause = t.cause
            if (cause != null) {
                append("Cause: ${cause.javaClass.name}: ${cause.message}\n\n")
            }
            append(t.stackTrace.take(12).joinToString("\n") { "at $it" })
        }

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.parseColor("#040B18"))
            setPadding(dp(18), dp(48), dp(18), dp(24))
        }
        val title = TextView(this).apply {
            text = "NovaPulse Crash Inspector"
            setTextColor(Color.parseColor("#F87171"))
            textSize = 18f
            setTypeface(null, Typeface.BOLD)
        }
        val btnCopy = Button(this).apply {
            text = "Copy Error Text"
            isAllCaps = false
            setOnClickListener {
                val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                cm.setPrimaryClip(ClipData.newPlainText("NovaPulse Crash", report))
                Toast.makeText(this@MainActivity, "Error copied!", Toast.LENGTH_SHORT).show()
            }
        }
        val scroll = ScrollView(this).apply {
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f).apply { topMargin = dp(12) }
        }
        val tvLog = TextView(this).apply {
            text = report
            setTextColor(Color.parseColor("#FDE047"))
            textSize = 11.5f
            setTextIsSelectable(true)
        }
        scroll.addView(tvLog)
        root.addView(title)
        root.addView(btnCopy)
        root.addView(scroll)
        setContentView(root)
    }

    private fun isExternalRelayWidgetAction(actionTag: String?): Boolean {
        return actionTag == WidgetRefreshHelper.ACTION_OPEN_GOOGLE_SEARCH ||
            actionTag == WidgetRefreshHelper.ACTION_OPEN_GOOGLE_VOICE ||
            actionTag == WidgetRefreshHelper.ACTION_OPEN_GOOGLE_LENS ||
            actionTag == WidgetRefreshHelper.ACTION_OPEN_CLOCK ||
            actionTag == WidgetRefreshHelper.ACTION_OPEN_PHONE_WEATHER
    }

    /**
     * Zero-Freeze External Widget Relay:
     * Launches Google Search / Voice / Lens / Clock / Phone Weather immediately WITHOUT inflating
     * NovaPulse's UI or competing for focus on Android 14/15 HiOS!
     */
    private fun tryHandleExternalWidgetRelay(incoming: Intent?, isColdLaunch: Boolean): Boolean {
        val actionTag = incoming?.getStringExtra(WidgetRefreshHelper.EXTRA_WIDGET_ACTION) ?: return false
        if (!isExternalRelayWidgetAction(actionTag)) return false
        incoming.removeExtra(WidgetRefreshHelper.EXTRA_WIDGET_ACTION)
        launchedAsExternalRelay = isColdLaunch

        val launchedDirectly = when (actionTag) {
            WidgetRefreshHelper.ACTION_OPEN_GOOGLE_SEARCH -> launchGoogleExternalDirect("search")
            WidgetRefreshHelper.ACTION_OPEN_GOOGLE_VOICE -> launchGoogleExternalDirect("voice")
            WidgetRefreshHelper.ACTION_OPEN_GOOGLE_LENS -> launchGoogleExternalDirect("lens")
            WidgetRefreshHelper.ACTION_OPEN_CLOCK -> { openSystemClockApp(); true }
            WidgetRefreshHelper.ACTION_OPEN_PHONE_WEATHER -> { openSystemWeatherApp(); true }
            else -> false
        }

        if (launchedDirectly) {
            if (isColdLaunch) {
                try {
                    finish()
                    @Suppress("DEPRECATION")
                    overridePendingTransition(0, 0)
                } catch (_: Throwable) {}
            } else {
                try {
                    moveTaskToBack(true)
                } catch (_: Throwable) {}
            }
            return true
        }
        return isColdLaunch
    }

    private fun launchGoogleExternalDirect(mode: String): Boolean {
        val gPkg = "com.google.android.googlequicksearchbox"
        val extFlags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED
        return try {
            when (mode) {
                "voice" -> {
                    val voiceCandidates = listOf(
                        Intent(Intent.ACTION_MAIN).apply {
                            component = ComponentName(gPkg, "$gPkg.VoiceSearchActivity")
                            addFlags(extFlags)
                        },
                        Intent(RecognizerIntent.ACTION_WEB_SEARCH).apply {
                            setPackage(gPkg)
                            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_WEB_SEARCH)
                            addFlags(extFlags)
                        },
                        Intent(RecognizerIntent.ACTION_WEB_SEARCH).apply {
                            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_WEB_SEARCH)
                            addFlags(extFlags)
                        },
                        Intent(Intent.ACTION_VOICE_COMMAND).apply {
                            setPackage(gPkg)
                            addFlags(extFlags)
                        },
                        Intent(Intent.ACTION_ASSIST).apply {
                            setPackage(gPkg)
                            addFlags(extFlags)
                        }
                    )
                    for (cand in voiceCandidates) {
                        if (tryStartExportedExternalIntent(cand)) return true
                    }
                    try {
                        val recIntent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                            putExtra(RecognizerIntent.EXTRA_PROMPT, "Speak to search Google...")
                        }
                        voiceSearchFallbackLauncher.launch(recIntent)
                        return false
                    } catch (_: Throwable) {}
                    val gApp = packageManager.getLaunchIntentForPackage(gPkg)?.apply { addFlags(extFlags) }
                    if (gApp != null) startActivity(gApp)
                    else startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com")).apply { addFlags(extFlags) })
                    true
                }
                "lens" -> {
                    val lensCandidates = listOfNotNull(
                        packageManager.getLaunchIntentForPackage("com.google.ar.lens")?.apply { addFlags(extFlags) },
                        Intent(Intent.ACTION_MAIN).apply {
                            component = ComponentName(gPkg, "com.google.android.apps.search.lens.LensExportedActivity")
                            addFlags(extFlags)
                        },
                        Intent(Intent.ACTION_VIEW, Uri.parse("google://lens")).apply { setPackage(gPkg); addFlags(extFlags) },
                        Intent(Intent.ACTION_VIEW, Uri.parse("google://lens")).apply { addFlags(extFlags) },
                        Intent(Intent.ACTION_VIEW, Uri.parse("https://lens.google.com/")).apply { setPackage("com.android.chrome"); addFlags(extFlags) }
                    )
                    for (cand in lensCandidates) {
                        if (tryStartExportedExternalIntent(cand)) return true
                    }
                    startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://lens.google.com/upload")).apply { addFlags(extFlags) })
                    true
                }
                else -> {
                    val searchCandidates = listOfNotNull(
                        Intent("com.google.android.googlequicksearchbox.GOOGLE_SEARCH").apply {
                            setPackage(gPkg)
                            addFlags(extFlags)
                        },
                        Intent(android.app.SearchManager.INTENT_ACTION_GLOBAL_SEARCH).apply {
                            setPackage(gPkg)
                            addFlags(extFlags)
                        },
                        packageManager.getLaunchIntentForPackage(gPkg)?.apply { addFlags(extFlags) }
                    )
                    for (cand in searchCandidates) {
                        if (tryStartExportedExternalIntent(cand)) return true
                    }
                    startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com")).apply { addFlags(extFlags) })
                    true
                }
            }
        } catch (_: Throwable) {
            try {
                startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com")).apply { addFlags(extFlags) })
            } catch (_: Throwable) {}
            true
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Short-circuit BEFORE setContentView() for Google/Clock/Weather widget clicks (ZERO dual-open or hang!)
        if (tryHandleExternalWidgetRelay(intent, isColdLaunch = true)) return

        requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT

        try {
            setContentView(R.layout.activity_main)
        } catch (t: Throwable) {
            showFatalCrashScreen("setContentView", t)
            return
        }

        prefs = PrefsManager(this)
        weatherManager = WeatherManager(this)
        pendingExamMillis = prefs.boardExamDateMillis

        try {
            bindViews()
            uiInitialized = true
        } catch (t: Throwable) {
            showFatalCrashScreen("bindViews", t)
            return
        }

        val onlyMusicBoot = isOnlyMusicModeEnabled()
        safeRun("highRefresh") { unlockHighRefreshRate() }
        safeRun("smoothScroll") { optimizeScrollPerformance() }
        safeRun("enhanceMini") { enhanceMiniPlayerBar() }
        safeRun("redesignFullPlayer") {
            redesignFullPlayerOverlay()
            stylePremiumMusicSlider()
        }
        safeRun("cloudHubInit") {
            NovaCloudHub.init(this) {
                if (uiInitialized && !isFinishing && !isDestroyed && !isOnlyMusicModeEnabled()) {
                    syncCloudAuthUiState()
                    renderHomeExamSheetList(force = true)
                    refreshAllNewsSlots()
                    maybeShowStartupPopupNews()
                    if (inboxOverlay?.visibility == View.VISIBLE) refreshInboxFn?.invoke()
                    if (adminOverlay?.visibility == View.VISIBLE) refreshAdminFn?.invoke()
                }
            }
            setupCloudHubUi()
        }

        if (!onlyMusicBoot) {
            fullAppBooted = true
            safeRun("seedPdfLib") { seedLastPdfIntoLibraryIfNeeded() }
            safeRun("mockupMusic") { buildMockupNovaMusicUi() }
            safeRun("flushCards") {
                applyFlushHomeCards()
                upgradeHomeWelcomeAndOverlayUi()
            }
            safeRun("homeExamSheet") { injectHomeExamSheetCard() }
            safeRun("pyqAndMastFooter") { setupPyqAndMastFooterUi() }
            safeRun("artwork") { loadAppArtwork() }
        } else {
            // Only Music Mode: keep legacy music views safely initialized without heavy home/widget/weather load!
            safeRun("mockupMusic") { buildMockupNovaMusicUi() }
            safeRun("silenceNonMusic") { silenceAllNonMusicServicesAndAlarms() }
        }

        safeRun("topSpacing") { applyTopSafeSpacing() }
        safeRun("switchTints") { fixNeonSwitchTints() }
        safeRun("fonts") { applyStylishFonts() }
        safeRun("navSidebar") { setupNavigationAndSidebar() }
        safeRun("homeListeners") { setupHomeAndWidgetsListeners() }
        safeRun("musicListeners") { setupMusicAndPlayerListeners() }
        safeRun("studyListeners") { setupStudyListeners() }
        safeRun("settingsListeners") { setupSettingsListeners() }
        safeRun("backNav") { setupBackNavigation() }

        safeRun("musicEngine") {
            NovaMusicEngine.syncGlobalApiMirrorFromCloud(this)
            NovaMusicEngine.addListener(novaMusicListener)
            NovaSpotifyTasteEngine.init(this)
            NovaSpotifyTasteEngine.addUiListener(ownerHomeSyncListener)
            NovaFriendZone.init(this)
        }

        if (onlyMusicBoot) {
            safeRun("syncMusicPremium") { NovaPremiumSystem.syncFromCloud(this) }
            safeRun("switchTabMusic") { switchTab(2) }
            safeRun("onlyMusicDeepLinks") {
                val u = intent?.data
                if (u != null && (u.host.equals("room", true) || u.host.equals("playlist", true) || !u.getQueryParameter("room").isNullOrBlank() || !u.getQueryParameter("playlist").isNullOrBlank())) {
                    handleWidgetLaunchIntent(intent)
                }
            }
        } else {
            safeRun("switchTab") { switchTab(0) }
            safeRun("notifPerm") { requestNotificationPermissionIfNeeded() }
            mainHandler.post {
                if (!uiInitialized || isFinishing || isDestroyed) return@post
                bgUiExecutor.execute {
                    try { schedulePeriodicWidgetRefresh() } catch (_: Throwable) {}
                    try { ExamReminderManager.rescheduleAll(applicationContext) } catch (_: Throwable) {}
                }
                NovaPremiumSystem.syncFromCloud(this) {
                    if (uiInitialized && !isFinishing && !isDestroyed) {
                        NovaPremiumSystem.checkAndShowPendingGiftCard(this)
                        if (!isOnlyMusicModeEnabled()) {
                            syncCloudAuthUiState()
                            if (widgetGalleryBuilt) {
                                widgetPreviewCache.evictAll()
                                renderWidgetStudioCards()
                            }
                            refreshWidgetsAsync(force = false)
                        }
                    }
                }
            }
            if (!prefs.termsAccepted) {
                safeRun("terms") { showTermsDialog(mandatory = true) }
            }
            safeRun("widgetIntent") { handleWidgetLaunchIntent(intent) }
            safeRun("weather") { fetchAndDisplayWeather() }
            mainHandler.postDelayed({
                if (uiInitialized && !isFinishing && !isDestroyed && !isOnlyMusicModeEnabled()) {
                    maybeShowStartupPopupNews()
                }
            }, 900L)
            mainHandler.postDelayed({
                if (uiInitialized && !isFinishing && !isDestroyed && !isOnlyMusicModeEnabled()) {
                    NovaCloudHub.checkForAppUpdate(this, silentOnLatest = true)
                }
            }, 3200L)
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (tryHandleExternalWidgetRelay(intent, isColdLaunch = false)) return
        if (uiInitialized) {
            safeRun("newIntent") { handleWidgetLaunchIntent(intent) }
        }
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        if (uiInitialized && pyqReaderOverlay?.visibility == View.VISIBLE) {
            refreshPyqFn?.invoke()
        }
    }

    override fun onResume() {
        super.onResume()
        if (!uiInitialized) return
        if (isOnlyMusicModeEnabled()) {
            if (currentTab != 2) switchTab(2)
            return
        }
        safeRun("seedPdf") { seedLastPdfIntoLibraryIfNeeded() }
        if (currentTab == 3 && studyPdfUiBuilt) {
            safeRun("rescanPdfs") { scanDevicePdfsAsync(forceRefresh = false) }
        }
        safeRun("cloudSyncResume") {
            syncCloudAuthUiState()
        }
        safeRun("syncUiState") { syncUiState() }
        safeRun("checkGiftCard") { NovaPremiumSystem.checkAndShowPendingGiftCard(this) }
        refreshWidgetsAsync(force = false)
        if (!powerReceiverRegistered) {
            try {
                val pFilter = IntentFilter().apply {
                    addAction(Intent.ACTION_POWER_CONNECTED)
                    addAction(Intent.ACTION_POWER_DISCONNECTED)
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    registerReceiver(livePowerStateReceiver, pFilter, Context.RECEIVER_NOT_EXPORTED)
                } else {
                    registerReceiver(livePowerStateReceiver, pFilter)
                }
                powerReceiverRegistered = true
            } catch (_: Throwable) {
            }
        }
        if (NovaMusicEngine.isPlaying && fullPlayerOverlay.visibility == View.VISIBLE) {
            mainHandler.removeCallbacks(musicSeekTicker)
            mainHandler.post(musicSeekTicker)
        }
    }

    override fun onPause() {
        if (powerReceiverRegistered) {
            try { unregisterReceiver(livePowerStateReceiver) } catch (_: Throwable) {}
            powerReceiverRegistered = false
        }
        mainHandler.removeCallbacks(musicSeekTicker)
        mainHandler.removeCallbacks(inboxTimerTicker)
        super.onPause()
    }

    override fun onDestroy() {
        if (uiInitialized) {
            NovaMusicEngine.removeListener(novaMusicListener)
            NovaSpotifyTasteEngine.removeUiListener(ownerHomeSyncListener)
            spotifyMusicUi?.destroy()
            NovaLiveHub.shutdown()
        }
        mainHandler.removeCallbacksAndMessages(null)
        if (::weatherManager.isInitialized) {
            weatherManager.shutdown()
        }
        try {
            widgetPreviewCache.evictAll()
            pdfScanExecutor.shutdownNow()
            bgUiExecutor.shutdownNow()
            widgetRenderExecutor.shutdownNow()
        } catch (_: Throwable) {
        }
        super.onDestroy()
    }

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        if (level >= TRIM_MEMORY_RUNNING_MODERATE) {
            widgetPreviewCache.evictAll()
            try { Glide.get(this).trimMemory(level) } catch (_: Throwable) {}
        }
    }

    private fun refreshWidgetsAsync(force: Boolean = true) {
        if (!force && mainAppSuspendedForMusic) return
        val now = System.currentTimeMillis()
        if (!force && (now - lastWidgetRefreshMs) < 35_000L) return
        lastWidgetRefreshMs = now
        pendingWidgetRefreshRunnable?.let { mainHandler.removeCallbacks(it) }
        val appCtx = applicationContext
        val task = Runnable {
            widgetRenderExecutor.execute {
                try {
                    WidgetRefreshHelper.refreshAllWidgets(appCtx)
                } catch (_: Throwable) {
                }
            }
        }
        pendingWidgetRefreshRunnable = task
        // Coalesce rapid slider/palette taps with 160ms debounce -> zero UI/IPC jank!
        mainHandler.postDelayed(task, if (force) 160L else 420L)
    }

    private fun bindViews() {
        ivAppCosmicBg = findViewById(R.id.ivAppCosmicBg)
        topBarNormal = findViewById(R.id.topBarNormal)
        tvTopTitle = findViewById(R.id.tvTopTitle)
        tvTopModeBadge = findViewById(R.id.tvTopModeBadge)
        tvTopStatusBadge = findViewById(R.id.tvTopStatusBadge)

        tabHome = findViewById(R.id.tabHome)
        tabWidgets = findViewById(R.id.tabWidgets)
        tabMusic = findViewById(R.id.tabMusic)
        tabStudy = findViewById(R.id.tabStudy)
        tabSettings = findViewById(R.id.tabSettings)

        ivNavHome = findViewById(R.id.ivNavHome)
        ivNavWidgets = findViewById(R.id.ivNavWidgets)
        ivNavMusic = findViewById(R.id.ivNavMusic)
        ivNavStudy = findViewById(R.id.ivNavStudy)
        ivNavSettings = findViewById(R.id.ivNavSettings)
        tvNavHome = findViewById(R.id.tvNavHome)
        tvNavWidgets = findViewById(R.id.tvNavWidgets)
        tvNavStudy = findViewById(R.id.tvNavStudy)
        tvNavSettings = findViewById(R.id.tvNavSettings)

        sidebarBackdrop = findViewById(R.id.sidebarBackdrop)
        sidebarPanel = findViewById(R.id.sidebarPanel)
        ivSideDevPhoto = findViewById(R.id.ivSideDevPhoto)
        tvSideDevName = findViewById(R.id.tvSideDevName)
        tvSideDevHandle = findViewById(R.id.tvSideDevHandle)
        tvSideDevBio = findViewById(R.id.tvSideDevBio)
        tvSideModeBadge = findViewById(R.id.tvSideModeBadge)
        btnSideSwitchMode = findViewById(R.id.btnSideSwitchMode)

        ivHomeHeroBanner = findViewById(R.id.ivHomeHeroBanner)
        tvHomeWelcomeName = findViewById(R.id.tvHomeWelcomeName)
        tvHomeQuote = findViewById(R.id.tvHomeQuote)
        btnStartStop = findViewById(R.id.btnStartStop)
        tvHomeStatus = findViewById(R.id.tvHomeStatus)
        tvTileLikedCount = findViewById(R.id.tvTileLikedCount)
        tvTileLocalCount = findViewById(R.id.tvTileLocalCount)
        ivHomeWeatherBg = findViewById(R.id.ivHomeWeatherBg)
        homeWeatherIcon = findViewById(R.id.homeWeatherIcon)
        tvHomeTemp = findViewById(R.id.tvHomeTemp)
        tvHomeCity = findViewById(R.id.tvHomeCity)
        tvHomeWeatherSub = findViewById(R.id.tvHomeWeatherSub)
        tvHomeExamTitle = findViewById(R.id.tvHomeExamTitle)
        tvHomeExamDate = findViewById(R.id.tvHomeExamDate)
        ivHomeCountdownRing = findViewById(R.id.ivHomeCountdownRing)
        tvHomeDaysLeft = findViewById(R.id.tvHomeDaysLeft)
        tvHomeStudyTime = findViewById(R.id.tvHomeStudyTime)
        tvHomeStudyBreakdown = findViewById(R.id.tvHomeStudyBreakdown)
        pbHomeStudy = findViewById(R.id.pbHomeStudy)
        homeRecentCarousel = findViewById(R.id.homeRecentCarousel)

        btnThemeBlueGold = findViewById(R.id.btnThemeBlueGold)
        btnThemeEmerald = findViewById(R.id.btnThemeEmerald)
        btnThemeRose = findViewById(R.id.btnThemeRose)
        widgetGalleryContainer = findViewById(R.id.widgetGalleryContainer)
        etSigName = findViewById(R.id.etSigName)
        etSigTagline = findViewById(R.id.etSigTagline)
        etQuickNote = findViewById(R.id.etQuickNote)
        etSocialChatLabel = findViewById(R.id.etSocialChatLabel)
        etSocialReelsLabel = findViewById(R.id.etSocialReelsLabel)
        switchSmartGlow = findViewById(R.id.switchSmartGlow)
        switchAutoShrink = findViewById(R.id.switchAutoShrink)
        btnShrink5 = findViewById(R.id.btnShrink5)
        btnShrink10 = findViewById(R.id.btnShrink10)
        btnShrink20 = findViewById(R.id.btnShrink20)
        switchGhostMode = findViewById(R.id.switchGhostMode)
        switchNightShield = findViewById(R.id.switchNightShield)
        switchShowAnime = findViewById(R.id.switchShowAnime)
        switchShowTime = findViewById(R.id.switchShowTime)
        switchKeepAwake = findViewById(R.id.switchKeepAwake)

        miniPlayerBar = findViewById(R.id.miniPlayerBar)
        ivMiniArt = findViewById(R.id.ivMiniArt)
        tvMiniTitle = findViewById(R.id.tvMiniTitle)
        tvMiniArtist = findViewById(R.id.tvMiniArtist)
        btnMiniPlayPause = findViewById(R.id.btnMiniPlayPause)

        fullPlayerOverlay = findViewById(R.id.fullPlayerOverlay)
        fullPlayerCard = findViewById(R.id.fullPlayerCard)
        tvFullPlayerBadge = findViewById(R.id.tvFullPlayerBadge)
        btnFullPlayerLike = findViewById(R.id.btnFullPlayerLike)
        ivFullPlayerArt = findViewById(R.id.ivFullPlayerArt)
        tvFullPlayerTitle = findViewById(R.id.tvFullPlayerTitle)
        tvFullPlayerArtist = findViewById(R.id.tvFullPlayerArtist)
        seekFullMusic = findViewById(R.id.seekFullMusic)
        tvFullElapsed = findViewById(R.id.tvFullElapsed)
        tvFullTotal = findViewById(R.id.tvFullTotal)
        btnFullShuffle = findViewById(R.id.btnFullShuffle)
        btnFullPlayPause = findViewById(R.id.btnFullPlayPause)
        btnFullRepeat = findViewById(R.id.btnFullRepeat)
        btnFullAutoNext = findViewById(R.id.btnFullAutoNext)

        tvStudyLastPdfTitle = findViewById(R.id.tvStudyLastPdfTitle)
        btnModeBoard = findViewById(R.id.btnModeBoard)
        btnModeMedical = findViewById(R.id.btnModeMedical)
        tvTrackedAppsSummary = findViewById(R.id.tvTrackedAppsSummary)
        etExamTitle = findViewById(R.id.etExamTitle)
        btnPickExamDate = findViewById(R.id.btnPickExamDate)
        btnGoal2h = findViewById(R.id.btnGoal2h)
        btnGoal4h = findViewById(R.id.btnGoal4h)
        btnGoal6h = findViewById(R.id.btnGoal6h)
        examSheetContainer = findViewById(R.id.examSheetContainer)
        tvRefBankTitle = findViewById(R.id.tvRefBankTitle)
        btnMedicalCalc = findViewById(R.id.btnMedicalCalc)
        btnSubAll = findViewById(R.id.btnSubAll)
        btnSub1 = findViewById(R.id.btnSub1)
        btnSub2 = findViewById(R.id.btnSub2)
        btnSub3 = findViewById(R.id.btnSub3)
        etHubFormulaSearch = findViewById(R.id.etHubFormulaSearch)
        tvHubFormulaResult = findViewById(R.id.tvHubFormulaResult)
        etHubScratchpad = findViewById(R.id.etHubScratchpad)

        tvPermStatus = findViewById(R.id.tvPermStatus)
        switchAutoBoot = findViewById(R.id.switchAutoBoot)
        etManualCity = findViewById(R.id.etManualCity)
        ivSettingsDevPhoto = findViewById(R.id.ivSettingsDevPhoto)
        etDevName = findViewById(R.id.etDevName)
        etDevHandle = findViewById(R.id.etDevHandle)
        etDevBio = findViewById(R.id.etDevBio)
        tvFooterWatermark = findViewById(R.id.tvFooterWatermark)
    }
    // ================= CRISP CUSTOM VECTOR ICONS =================

    private class VectorGlyphDrawable(
        private val kind: String,
        private val tintColor: Int,
        private val strokeWidth24: Float = 2.1f
    ) : Drawable() {

        private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = tintColor
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
            strokeWidth = strokeWidth24
        }

        private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = tintColor
            style = Paint.Style.FILL
        }
        private val tmpPath = Path()
        private val tmpRect = RectF()
        private val gearStrokePaint = Paint(strokePaint).apply { strokeWidth = 1.75f }
        private val dimStrokePaint = Paint(strokePaint).apply { alpha = 185; strokeWidth = 1.85f }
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
            val side = minOf(b.width(), b.height()).toFloat()
            val scale = side / 24f
            val dx = b.left + (b.width() - side) / 2f
            val dy = b.top + (b.height() - side) / 2f

            canvas.save()
            canvas.translate(dx, dy)
            canvas.scale(scale, scale)

            when (kind) {
                "menu" -> {
                    canvas.drawLine(4f, 7f, 20f, 7f, strokePaint)
                    canvas.drawLine(4f, 12f, 20f, 12f, strokePaint)
                    canvas.drawLine(4f, 17f, 15f, 17f, strokePaint)
                }
                "search" -> {
                    canvas.drawCircle(10.5f, 10.5f, 6.2f, strokePaint)
                    canvas.drawLine(15.2f, 15.2f, 20f, 20f, strokePaint)
                }
                "close" -> {
                    canvas.drawLine(6f, 6f, 18f, 18f, strokePaint)
                    canvas.drawLine(18f, 6f, 6f, 18f, strokePaint)
                }
                "plus" -> {
                    canvas.drawLine(12f, 5f, 12f, 19f, strokePaint)
                    canvas.drawLine(5f, 12f, 19f, 12f, strokePaint)
                }
                "chevron_right" -> {
                    val p = path {
                        moveTo(9f, 6f)
                        lineTo(15.5f, 12f)
                        lineTo(9f, 18f)
                    }
                    canvas.drawPath(p, strokePaint)
                }
                "chevron_down" -> {
                    val p = path {
                        moveTo(6.5f, 9.5f)
                        lineTo(12f, 15f)
                        lineTo(17.5f, 9.5f)
                    }
                    canvas.drawPath(p, strokePaint)
                }
                "chevron_up" -> {
                    val p = path {
                        moveTo(6.5f, 14.5f)
                        lineTo(12f, 9f)
                        lineTo(17.5f, 14.5f)
                    }
                    canvas.drawPath(p, strokePaint)
                }
                "back" -> {
                    val p = path {
                        moveTo(15f, 6f)
                        lineTo(8.5f, 12f)
                        lineTo(15f, 18f)
                    }
                    canvas.drawPath(p, strokePaint)
                }
                "download" -> {
                    canvas.drawLine(12f, 4f, 12f, 15f, strokePaint)
                    val arrow = path {
                        moveTo(7.8f, 11.2f)
                        lineTo(12f, 15.5f)
                        lineTo(16.2f, 11.2f)
                    }
                    canvas.drawPath(arrow, strokePaint)
                    val tray = path {
                        moveTo(5f, 17.5f)
                        lineTo(5f, 19.5f)
                        lineTo(19f, 19.5f)
                        lineTo(19f, 17.5f)
                    }
                    canvas.drawPath(tray, strokePaint)
                }
                "heart_outline", "heart_filled" -> {
                    val p = path {
                        moveTo(12f, 20f)
                        cubicTo(5f, 14.8f, 3f, 10.6f, 3f, 7.8f)
                        cubicTo(3f, 4.9f, 5.4f, 3.2f, 8.1f, 3.2f)
                        cubicTo(9.9f, 3.2f, 11.3f, 4.1f, 12f, 5.4f)
                        cubicTo(12.7f, 4.1f, 14.1f, 3.2f, 15.9f, 3.2f)
                        cubicTo(18.6f, 3.2f, 21f, 4.9f, 21f, 7.8f)
                        cubicTo(21f, 10.6f, 19f, 14.8f, 12f, 20f)
                        close()
                    }
                    canvas.drawPath(p, if (kind == "heart_filled") fillPaint else strokePaint)
                }
                "star", "star_outline" -> {
                    val p = path {
                        moveTo(12f, 2.8f)
                        lineTo(14.8f, 8.5f)
                        lineTo(21f, 9.4f)
                        lineTo(16.5f, 13.7f)
                        lineTo(17.6f, 19.9f)
                        lineTo(12f, 17f)
                        lineTo(6.4f, 19.9f)
                        lineTo(7.5f, 13.7f)
                        lineTo(3f, 9.4f)
                        lineTo(9.2f, 8.5f)
                        close()
                    }
                    canvas.drawPath(p, if (kind == "star") fillPaint else strokePaint)
                }
                "clock" -> {
                    canvas.drawCircle(12f, 12f, 8.2f, strokePaint)
                    canvas.drawLine(12f, 7.5f, 12f, 12f, strokePaint)
                    canvas.drawLine(12f, 12f, 15.2f, 14f, strokePaint)
                }
                "pdf_doc" -> {
                    val doc = path {
                        moveTo(6f, 3f)
                        lineTo(14.5f, 3f)
                        lineTo(18.5f, 7f)
                        lineTo(18.5f, 21f)
                        lineTo(6f, 21f)
                        close()
                    }
                    canvas.drawPath(doc, strokePaint)
                    canvas.drawLine(9f, 12.5f, 15.5f, 12.5f, strokePaint)
                    canvas.drawLine(9f, 16f, 14f, 16f, strokePaint)
                }
                "sparkle" -> {
                    val p = path {
                        moveTo(12f, 2.5f)
                        lineTo(14.4f, 9.6f)
                        lineTo(21.5f, 12f)
                        lineTo(14.4f, 14.4f)
                        lineTo(12f, 21.5f)
                        lineTo(9.6f, 14.4f)
                        lineTo(2.5f, 12f)
                        lineTo(9.6f, 9.6f)
                        close()
                    }
                    canvas.drawPath(p, fillPaint)
                }
                "grid" -> {
                    canvas.drawRoundRect(rect(4f, 4f, 10.5f, 10.5f), 1.8f, 1.8f, strokePaint)
                    canvas.drawRoundRect(rect(13.5f, 4f, 20f, 10.5f), 1.8f, 1.8f, strokePaint)
                    canvas.drawRoundRect(rect(4f, 13.5f, 10.5f, 20f), 1.8f, 1.8f, strokePaint)
                    canvas.drawRoundRect(rect(13.5f, 13.5f, 20f, 20f), 1.8f, 1.8f, strokePaint)
                }
                "music" -> {
                    val stem = path {
                        moveTo(9f, 17.5f)
                        lineTo(9f, 6.2f)
                        lineTo(19f, 4.2f)
                        lineTo(19f, 15.5f)
                    }
                    canvas.drawPath(stem, strokePaint)
                    canvas.drawCircle(6.8f, 17.5f, 2.5f, fillPaint)
                    canvas.drawCircle(16.8f, 15.5f, 2.5f, fillPaint)
                }
                "phone" -> {
                    canvas.drawRoundRect(rect(6.5f, 3f, 17.5f, 21f), 2.5f, 2.5f, strokePaint)
                    canvas.drawCircle(12f, 18f, 1.1f, fillPaint)
                }
                "eq" -> {
                    canvas.drawRoundRect(rect(4f, 11f, 7.5f, 20f), 1.5f, 1.5f, fillPaint)
                    canvas.drawRoundRect(rect(10.2f, 4.5f, 13.8f, 20f), 1.5f, 1.5f, fillPaint)
                    canvas.drawRoundRect(rect(16.5f, 8.5f, 20f, 20f), 1.5f, 1.5f, fillPaint)
                }
                "shuffle" -> {
                    val p1 = path {
                        moveTo(4f, 7f)
                        lineTo(9f, 7f)
                        lineTo(15f, 17f)
                        lineTo(20f, 17f)
                    }
                    val p2 = path {
                        moveTo(4f, 17f)
                        lineTo(9f, 17f)
                        lineTo(15f, 7f)
                        lineTo(20f, 7f)
                    }
                    canvas.drawPath(p1, strokePaint)
                    canvas.drawPath(p2, strokePaint)
                }
                "api" -> {
                    canvas.drawRoundRect(rect(4f, 5f, 20f, 10.5f), 2f, 2f, strokePaint)
                    canvas.drawRoundRect(rect(4f, 13.5f, 20f, 19f), 2f, 2f, strokePaint)
                    canvas.drawCircle(7.5f, 7.8f, 1.1f, fillPaint)
                    canvas.drawCircle(7.5f, 16.3f, 1.1f, fillPaint)
                }
                "pyq_book" -> {
                    // Distinct Exam Paper + Checkmark Sheet icon (completely distinct from Study open book!)
                    val sheet = path {
                        moveTo(6f, 3.5f)
                        lineTo(14.5f, 3.5f)
                        lineTo(18.5f, 7.5f)
                        lineTo(18.5f, 13.2f)
                        moveTo(18.5f, 20.5f)
                        lineTo(6f, 20.5f)
                        lineTo(6f, 3.5f)
                    }
                    canvas.drawPath(sheet, strokePaint)
                    canvas.drawLine(9f, 9.2f, 14.8f, 9.2f, strokePaint)
                    canvas.drawLine(9f, 13f, 12.6f, 13f, strokePaint)
                    val tick = path {
                        moveTo(13.8f, 16.8f)
                        lineTo(16f, 19f)
                        lineTo(20.5f, 14.2f)
                    }
                    canvas.drawPath(tick, strokePaint)
                }
                "bell" -> {
                    val bellPath = path {
                        moveTo(18f, 8f)
                        cubicTo(18f, 4.7f, 15.3f, 2.5f, 12f, 2.5f)
                        cubicTo(8.7f, 2.5f, 6f, 4.7f, 6f, 8f)
                        cubicTo(6f, 14f, 3.5f, 16f, 3.5f, 16f)
                        lineTo(20.5f, 16f)
                        cubicTo(20.5f, 16f, 18f, 14f, 18f, 8f)
                    }
                    canvas.drawPath(bellPath, strokePaint)
                    canvas.drawLine(10f, 19.5f, 14f, 19.5f, strokePaint)
                }
                "system_bolt" -> {
                    val hex = path {
                        moveTo(12f, 2.5f)
                        lineTo(20f, 7.2f)
                        lineTo(20f, 16.8f)
                        lineTo(12f, 21.5f)
                        lineTo(4f, 16.8f)
                        lineTo(4f, 7.2f)
                        close()
                    }
                    canvas.drawPath(hex, strokePaint)
                    val bolt = path {
                        moveTo(13.2f, 6.8f)
                        lineTo(8.8f, 12.6f)
                        lineTo(12.2f, 12.6f)
                        lineTo(10.8f, 17.2f)
                        lineTo(15.2f, 11.4f)
                        lineTo(11.8f, 11.4f)
                        close()
                    }
                    canvas.drawPath(bolt, fillPaint)
                }
                "settings_gear" -> {
                    // Authentic 8-Tooth Precision Settings Cogwheel (zero sniper-scope crosshair!)
                    val gearPath = tmpPath.apply { reset() }
                    val outerR = 9.3f
                    val innerR = 7.0f
                    for (t in 0 until 8) {
                        val baseDeg = t * 45.0
                        val a1 = Math.toRadians(baseDeg - 13.0)
                        val a2 = Math.toRadians(baseDeg - 6.5)
                        val a3 = Math.toRadians(baseDeg + 6.5)
                        val a4 = Math.toRadians(baseDeg + 13.0)
                        val x1 = (12.0 + innerR * kotlin.math.cos(a1)).toFloat()
                        val y1 = (12.0 + innerR * kotlin.math.sin(a1)).toFloat()
                        val x2 = (12.0 + outerR * kotlin.math.cos(a2)).toFloat()
                        val y2 = (12.0 + outerR * kotlin.math.sin(a2)).toFloat()
                        val x3 = (12.0 + outerR * kotlin.math.cos(a3)).toFloat()
                        val y3 = (12.0 + outerR * kotlin.math.sin(a3)).toFloat()
                        val x4 = (12.0 + innerR * kotlin.math.cos(a4)).toFloat()
                        val y4 = (12.0 + innerR * kotlin.math.sin(a4)).toFloat()
                        if (t == 0) gearPath.moveTo(x1, y1) else gearPath.lineTo(x1, y1)
                        gearPath.lineTo(x2, y2)
                        gearPath.lineTo(x3, y3)
                        gearPath.lineTo(x4, y4)
                    }
                    gearPath.close()
                    canvas.drawPath(gearPath, gearStrokePaint)
                    canvas.drawCircle(12f, 12f, 3.1f, gearStrokePaint)
                }
                "shield_admin" -> {
                    val sh = path {
                        moveTo(12f, 3.2f)
                        lineTo(18.8f, 5.8f)
                        lineTo(18.8f, 11.4f)
                        cubicTo(18.8f, 15.8f, 15.8f, 19.0f, 12f, 20.8f)
                        cubicTo(8.2f, 19.0f, 5.2f, 15.8f, 5.2f, 11.4f)
                        lineTo(5.2f, 5.8f)
                        close()
                    }
                    canvas.drawPath(sh, strokePaint)
                    val tick = path {
                        moveTo(9.1f, 12.1f)
                        lineTo(11.2f, 14.2f)
                        lineTo(15.2f, 9.8f)
                    }
                    canvas.drawPath(tick, strokePaint)
                }
                "home_outline" -> {
                    val p = path {
                        moveTo(3.8f, 10.6f); lineTo(12f, 3.8f); lineTo(20.2f, 10.6f)
                        lineTo(20.2f, 19.6f); lineTo(14.5f, 19.6f); lineTo(14.5f, 14.4f)
                        lineTo(9.5f, 14.4f); lineTo(9.5f, 19.6f); lineTo(3.8f, 19.6f); close()
                    }
                    canvas.drawPath(p, strokePaint)
                }
                "home_filled" -> {
                    val p = path {
                        moveTo(3.5f, 10.4f); lineTo(12f, 3.4f); lineTo(20.5f, 10.4f)
                        lineTo(20.5f, 19.8f); lineTo(14.6f, 19.8f); lineTo(14.6f, 14.2f)
                        lineTo(9.4f, 14.2f); lineTo(9.4f, 19.8f); lineTo(3.5f, 19.8f); close()
                    }
                    canvas.drawPath(p, fillPaint)
                }
                "study_book" -> {
                    val left = path {
                        moveTo(12f, 6.2f)
                        cubicTo(9.8f, 4.8f, 6.4f, 4.8f, 3.8f, 5.8f)
                        lineTo(3.8f, 18.2f)
                        cubicTo(6.4f, 17.2f, 9.8f, 17.2f, 12f, 18.8f)
                    }
                    val right = path {
                        moveTo(12f, 6.2f)
                        cubicTo(14.2f, 4.8f, 17.6f, 4.8f, 20.2f, 5.8f)
                        lineTo(20.2f, 18.2f)
                        cubicTo(17.6f, 17.2f, 14.2f, 17.2f, 12f, 18.8f)
                    }
                    canvas.drawPath(left, strokePaint)
                    canvas.drawPath(right, strokePaint)
                    canvas.drawLine(12f, 6.2f, 12f, 18.8f, strokePaint)
                }
                "grid_filled" -> {
                    canvas.drawRoundRect(rect(3.6f, 3.6f, 10.6f, 10.6f), 2.2f, 2.2f, fillPaint)
                    canvas.drawRoundRect(rect(13.4f, 3.6f, 20.4f, 10.6f), 2.2f, 2.2f, fillPaint)
                    canvas.drawRoundRect(rect(3.6f, 13.4f, 10.6f, 20.4f), 2.2f, 2.2f, fillPaint)
                    canvas.drawRoundRect(rect(13.4f, 13.4f, 20.4f, 20.4f), 2.2f, 2.2f, fillPaint)
                }
                "notes_clean" -> {
                    canvas.drawRoundRect(rect(5f, 3.5f, 19f, 20.5f), 2.4f, 2.4f, strokePaint)
                    canvas.drawLine(8.5f, 8.5f, 15.5f, 8.5f, strokePaint)
                    canvas.drawLine(8.5f, 12.2f, 15.5f, 12.2f, strokePaint)
                    canvas.drawLine(8.5f, 15.9f, 12.8f, 15.9f, strokePaint)
                }
                "floating_pill" -> {
                    // Brand-New Dynamic-Island Floating Pill Overlay Vector Icon (ZERO app logo!)
                    // Clean floating capsule perched at top
                    canvas.drawRoundRect(rect(4.2f, 4.0f, 19.8f, 10.2f), 3.1f, 3.1f, fillPaint)
                    // Subtle minimal screen frame floating cleanly beneath the pill
                    canvas.drawRoundRect(rect(4.8f, 12.6f, 19.2f, 20.2f), 2.6f, 2.6f, dimStrokePaint)
                    canvas.drawLine(8.2f, 16.4f, 15.8f, 16.4f, dimStrokePaint)
                }
                "grad_cap" -> {
                    // Clean Minimal Graduation Cap Icon for Class 12 / Study Mode chip
                    val diamond = path {
                        moveTo(12f, 4.5f)
                        lineTo(21f, 9.2f)
                        lineTo(12f, 13.9f)
                        lineTo(3f, 9.2f)
                        close()
                    }
                    canvas.drawPath(diamond, strokePaint)
                    val base = path {
                        moveTo(6.6f, 11.4f)
                        lineTo(6.6f, 16.2f)
                        cubicTo(8.4f, 18.2f, 15.6f, 18.2f, 17.4f, 16.2f)
                        lineTo(17.4f, 11.4f)
                    }
                    canvas.drawPath(base, strokePaint)
                    canvas.drawLine(20.2f, 9.8f, 20.2f, 15.6f, strokePaint)
                }
                "copy" -> {
                    canvas.drawRoundRect(rect(8.8f, 8.8f, 19.2f, 19.2f), 2.2f, 2.2f, strokePaint)
                    val backSq = path {
                        moveTo(15.2f, 8.2f); lineTo(15.2f, 5.4f); lineTo(5.4f, 5.4f); lineTo(5.4f, 15.2f); lineTo(8.2f, 15.2f)
                    }
                    canvas.drawPath(backSq, strokePaint)
                }
                "check" -> {
                    val ck = path {
                        moveTo(5.4f, 12.6f); lineTo(9.8f, 17.0f); lineTo(18.8f, 7.6f)
                    }
                    canvas.drawPath(ck, strokePaint)
                }
                "more_dots" -> {
                    canvas.drawCircle(12f, 5.8f, 1.8f, fillPaint)
                    canvas.drawCircle(12f, 12f, 1.8f, fillPaint)
                    canvas.drawCircle(12f, 18.2f, 1.8f, fillPaint)
                }
                "archive" -> {
                    canvas.drawRoundRect(rect(3.8f, 4.5f, 20.2f, 8.8f), 1.6f, 1.6f, strokePaint)
                    val box = path {
                        moveTo(5.4f, 8.8f); lineTo(5.4f, 19.2f); lineTo(18.6f, 19.2f); lineTo(18.6f, 8.8f)
                    }
                    canvas.drawPath(box, strokePaint)
                    canvas.drawLine(9.5f, 13.4f, 14.5f, 13.4f, strokePaint)
                }
            }
            canvas.restore()
        }

        override fun setAlpha(alpha: Int) {
            strokePaint.alpha = alpha
            fillPaint.alpha = alpha
        }

        override fun setColorFilter(cf: ColorFilter?) {
            strokePaint.colorFilter = cf
            fillPaint.colorFilter = cf
        }

        @Suppress("OVERRIDE_DEPRECATION")
        override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
    }

    private fun makeVectorIcon(kind: String, sizeDp: Int, color: Int, stroke: Float = 2.1f): ImageView {
        return ImageView(this).apply {
            layoutParams = LinearLayout.LayoutParams(dp(sizeDp), dp(sizeDp))
            setImageDrawable(VectorGlyphDrawable(kind, color, stroke))
        }
    }

    /**
     * Animated ID Copy Pill (NO "#" symbol!) — Exact GPU horizontal fill-sweep + bouncing checkmark animation!
     */
    private fun makeAnimatedIdCopyPill(memberIdCode: String, compact: Boolean = false): FrameLayout {
        val pastelSky = Color.parseColor("#BAE6FD")
        val darkInk = Color.parseColor("#090D16")
        val cornerDp = if (compact) 11 else 12

        val tvLabel = TextView(this).apply {
            text = "ID • $memberIdCode"
            setTextColor(Color.WHITE)
            textSize = if (compact) 10.6f else 11.6f
            setTypeface(Typeface.MONOSPACE, Typeface.BOLD)
            gravity = Gravity.CENTER
            includeFontPadding = false
        }
        val ivIcon = ImageView(this).apply {
            val sz = dp(if (compact) 12 else 13)
            layoutParams = LinearLayout.LayoutParams(sz, sz).apply { marginStart = dp(6) }
            setImageDrawable(VectorGlyphDrawable("copy", pastelSky, 2.0f))
        }
        val fillSweep = View(this).apply {
            layoutParams = FrameLayout.LayoutParams(0, 0)
            setBackgroundColor(pastelSky)
            pivotX = 0f
            scaleX = 0f
            alpha = 0f
        }
        val fgRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.CENTER)
            setPadding(dp(if (compact) 9 else 11), dp(if (compact) 4 else 6), dp(if (compact) 9 else 10), dp(if (compact) 4 else 6))
            addView(tvLabel)
            addView(ivIcon)
        }
        var resetTask: Runnable? = null
        val pill = object : FrameLayout(this) {
            override fun onLayout(changed: Boolean, left: Int, top: Int, right: Int, bottom: Int) {
                super.onLayout(changed, left, top, right, bottom)
                fillSweep.layout(0, 0, right - left, bottom - top)
            }
        }.apply {
            background = GradientDrawable().apply {
                cornerRadius = dp(cornerDp).toFloat()
                setColor(Color.parseColor("#1DFFFFFF"))
                setStroke(dp(1), Color.parseColor("#44BAE6FD"))
            }
            clipViewRounded(this, cornerDp)
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            addView(fillSweep)
            addView(fgRow)
            setOnClickListener { v ->
                if (v.width > 0) v.minimumWidth = v.width
                v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                cm.setPrimaryClip(ClipData.newPlainText("NovaPulse ID", memberIdCode))
                resetTask?.let { mainHandler.removeCallbacks(it) }
                fillSweep.animate().cancel()
                fillSweep.pivotX = 0f
                fillSweep.scaleX = 0f
                fillSweep.alpha = 1f
                fillSweep.animate().scaleX(1f).setDuration(220L).setInterpolator(DecelerateInterpolator()).start()
                tvLabel.text = "Copied!"
                tvLabel.setTextColor(darkInk)
                ivIcon.setImageDrawable(VectorGlyphDrawable("check", darkInk, 2.4f))
                ivIcon.scaleX = 0.6f; ivIcon.scaleY = 0.6f
                ivIcon.animate().scaleX(1f).scaleY(1f).setDuration(190L).setInterpolator(OvershootInterpolator(2.1f)).start()
                val reset = Runnable {
                    fillSweep.animate().alpha(0f).scaleX(0f).setDuration(180L).start()
                    tvLabel.text = "ID • $memberIdCode"
                    tvLabel.setTextColor(Color.WHITE)
                    ivIcon.setImageDrawable(VectorGlyphDrawable("copy", pastelSky, 2.0f))
                }
                resetTask = reset
                mainHandler.postDelayed(reset, 1500L)
            }
        }
        applyTactileSpring(pill, 0.93f)
        return pill
    }

    private fun makeCircleVectorBtn(kind: String, iconColor: Int, onClick: () -> Unit): FrameLayout {
        return FrameLayout(this).apply {
            layoutParams = LinearLayout.LayoutParams(dp(40), dp(40))
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.parseColor("#CC08152C"))
                setStroke(dp(1), Color.parseColor("#8838BDF8"))
            }
            val iv = ImageView(this@MainActivity).apply {
                layoutParams = FrameLayout.LayoutParams(dp(20), dp(20), Gravity.CENTER)
                setImageDrawable(VectorGlyphDrawable(kind, iconColor))
            }
            addView(iv)
            setOnClickListener { onClick() }
        }
    }

    // ================= 90HZ SMOOTH SCROLL & FLUSH ROUNDED CORNERS =================

    private class NeonBorderDrawable(
        private val radiusPx: Float,
        private val strokePx: Float,
        private val startColor: Int,
        private val endColor: Int
    ) : Drawable() {
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = strokePx
        }
        private val rectF = RectF()
        private var cachedW = -1
        private var cachedH = -1

        override fun onBoundsChange(bounds: Rect) {
            super.onBoundsChange(bounds)
            val w = bounds.width()
            val h = bounds.height()
            if (w <= 0 || h <= 0) return
            if (w != cachedW || h != cachedH) {
                cachedW = w
                cachedH = h
                val half = strokePx / 2f
                rectF.set(
                    bounds.left + half,
                    bounds.top + half,
                    bounds.right - half,
                    bounds.bottom - half
                )
                paint.shader = LinearGradient(
                    bounds.left.toFloat(), bounds.top.toFloat(),
                    bounds.right.toFloat(), bounds.bottom.toFloat(),
                    startColor, endColor, Shader.TileMode.CLAMP
                )
            }
        }

        override fun draw(canvas: Canvas) {
            if (cachedW <= 0 || cachedH <= 0) {
                onBoundsChange(bounds)
                if (cachedW <= 0 || cachedH <= 0) return
            }
            canvas.drawRoundRect(rectF, radiusPx, radiusPx, paint)
        }

        override fun setAlpha(alpha: Int) {
            paint.alpha = alpha
        }

        override fun setColorFilter(cf: ColorFilter?) {
            paint.colorFilter = cf
        }

        @Suppress("OVERRIDE_DEPRECATION")
        override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
    }

    /**
     * Minimal, Calm 2dp Top Shimmer Hairline (ONLY fires quietly on async search/mix fetches — zero heavy flash!)
     */
    private class NovaPulsePrismOverlay(context: Context) : View(context) {
        private var pulsePhase = 0f
        private var pulseActive = false
        private var pulseAnim: ValueAnimator? = null
        private val barPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.style = Paint.Style.FILL
        }

        init {
            isClickable = false
            isFocusable = false
            setLayerType(LAYER_TYPE_HARDWARE, null)
        }

        fun fireTabPrismSweep(accentColor: Int) {
            // Intentionally calm: tab switches use a gentle 150ms fade+lift with zero full-screen flash!
        }

        fun firePulseWave(durationMs: Long = 520L) {
            pulseAnim?.cancel()
            pulseActive = true
            pulseAnim = ValueAnimator.ofFloat(0f, 1f).apply {
                duration = durationMs
                interpolator = DecelerateInterpolator()
                addUpdateListener {
                    pulsePhase = it.animatedValue as Float
                    invalidate()
                }
                start()
            }
            postDelayed({
                if (pulsePhase >= 0.98f) {
                    pulseActive = false
                    invalidate()
                }
            }, durationMs + 30L)
        }

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            if (!pulseActive || pulsePhase >= 0.99f) return
            val w = width.toFloat()
            if (w <= 0f) return
            val hBar = 2.2f * resources.displayMetrics.density
            val alpha = ((1f - pulsePhase) * 185f).toInt().coerceIn(0, 185)
            val headX = w * pulsePhase
            val tailX = (headX - w * 0.35f).coerceAtLeast(0f)
            barPaint.shader = LinearGradient(
                tailX, 0f, headX.coerceAtLeast(tailX + 8f), 0f,
                intArrayOf(Color.TRANSPARENT, Color.argb(alpha, 56, 189, 248), Color.TRANSPARENT),
                floatArrayOf(0f, 0.7f, 1f),
                Shader.TileMode.CLAMP
            )
            canvas.drawRect(tailX, 0f, headX, hBar, barPaint)
        }
    }

    private val sharedOutlineCache = HashMap<Int, ViewOutlineProvider>()

    private fun getSharedRoundedOutline(cornerDp: Int): ViewOutlineProvider =
        sharedOutlineCache.getOrPut(cornerDp) {
            val r = dp(cornerDp).toFloat()
            object : ViewOutlineProvider() {
                override fun getOutline(v: View, outline: Outline) {
                    outline.setRoundRect(0, 0, v.width, v.height, r)
                }
            }
        }

    private fun applyFlushRoundedCard(
        view: View,
        cornerDp: Int = 16,
        startColor: Int = Color.parseColor("#AA38BDF8"),
        endColor: Int = Color.parseColor("#BBFBBF24"),
        strokeDp: Float = 1.5f,
        zeroPadding: Boolean = true
    ) {
        val radiusPx = dp(cornerDp).toFloat()
        if (zeroPadding) view.setPadding(0, 0, 0, 0)
        view.background = GradientDrawable().apply {
            cornerRadius = radiusPx
            setColor(Color.parseColor("#15171E"))
            setStroke(dp(1), Color.parseColor("#2A38BDF8"))
        }
        view.outlineProvider = getSharedRoundedOutline(cornerDp)
        view.clipToOutline = true
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            view.foreground = null
        }
    }

    private fun clipViewRounded(view: View, cornerDp: Int) {
        view.outlineProvider = getSharedRoundedOutline(cornerDp)
        view.clipToOutline = true
    }

    private fun unlockHighRefreshRate() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            try {
                val activeDisplay = display ?: return
                val current = activeDisplay.mode
                val bestMode = activeDisplay.supportedModes
                    .filter { it.physicalWidth == current.physicalWidth && it.physicalHeight == current.physicalHeight }
                    .maxByOrNull { it.refreshRate }
                if (bestMode != null && bestMode.refreshRate > current.refreshRate) {
                    window.attributes = window.attributes.apply {
                        preferredDisplayModeId = bestMode.modeId
                    }
                }
            } catch (_: Throwable) {
            }
        }
    }

    private fun optimizeScrollPerformance() {
        ivAppCosmicBg.setLayerType(View.LAYER_TYPE_HARDWARE, null)
        val scrolls = listOf(tabHome, tabWidgets, tabMusic, tabStudy, tabSettings)
        for (v in scrolls) {
            if (v is ScrollView) {
                v.isSmoothScrollingEnabled = true
                v.overScrollMode = View.OVER_SCROLL_NEVER
                v.isVerticalFadingEdgeEnabled = false
                v.isDrawingCacheEnabled = false
                v.isNestedScrollingEnabled = true
                (v.getChildAt(0) as? ViewGroup)?.let { inner ->
                    inner.clipToPadding = false
                }
            }
            optimizeHorizontalChildren(v)
        }
    }

    private fun optimizeHorizontalChildren(root: View) {
        if (root is HorizontalScrollView) {
            root.overScrollMode = View.OVER_SCROLL_NEVER
            root.isSmoothScrollingEnabled = true
            root.isHorizontalFadingEdgeEnabled = false
            root.isNestedScrollingEnabled = false
        } else if (root is ViewGroup) {
            for (i in 0 until root.childCount) {
                optimizeHorizontalChildren(root.getChildAt(i))
            }
        }
    }

    /**
     * Attaches a smooth dark-scrimmed photo backdrop to any Home card if its drawable PNG exists in drawable-nodpi
     */
    private fun attachPhotoBackdropToCard(cardView: View?, drawableName: String, cornerDp: Int = 18) {
        val vg = cardView as? ViewGroup ?: return
        val resId = resources.getIdentifier(drawableName, "drawable", packageName)
        if (resId == 0) return
        if (vg.findViewWithTag<View>("card_photo_bg_$drawableName") != null) return

        applyFlushRoundedCard(vg, cornerDp = cornerDp, zeroPadding = false)
        if (vg is FrameLayout) {
            val bgImg = ImageView(this).apply {
                tag = "card_photo_bg_$drawableName"
                layoutParams = FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT,
                    FrameLayout.LayoutParams.MATCH_PARENT
                )
                scaleType = ImageView.ScaleType.CENTER_CROP
            }
            val scrim = View(this).apply {
                layoutParams = FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT,
                    FrameLayout.LayoutParams.MATCH_PARENT
                )
                background = GradientDrawable(
                    GradientDrawable.Orientation.TOP_BOTTOM,
                    intArrayOf(Color.parseColor("#99030A18"), Color.parseColor("#CC030A18"))
                )
            }
            vg.addView(bgImg, 0)
            vg.addView(scrim, 1)
            loadArtSafe(bgImg, null, resId, 640, 360, rgb565 = true)
        } else {
            // Wrap LinearLayout card content inside a clean FrameLayout backdrop without changing parent order
            val parent = vg.parent as? ViewGroup ?: return
            val idx = parent.indexOfChild(vg)
            val lp = vg.layoutParams
            parent.removeViewAt(idx)

            val frame = FrameLayout(this).apply {
                layoutParams = lp
                tag = "card_photo_bg_$drawableName"
            }
            applyFlushRoundedCard(frame, cornerDp = cornerDp, zeroPadding = true)

            val bgImg = ImageView(this).apply {
                layoutParams = FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT,
                    FrameLayout.LayoutParams.MATCH_PARENT
                )
                scaleType = ImageView.ScaleType.CENTER_CROP
            }
            val scrim = View(this).apply {
                layoutParams = FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT,
                    FrameLayout.LayoutParams.MATCH_PARENT
                )
                background = GradientDrawable(
                    GradientDrawable.Orientation.LEFT_RIGHT,
                    intArrayOf(Color.parseColor("#CC040B1B"), Color.parseColor("#88040B1B"))
                )
            }
            vg.background = null
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) vg.foreground = null
            vg.layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.WRAP_CONTENT
            )
            frame.addView(bgImg)
            frame.addView(scrim)
            frame.addView(vg)
            parent.addView(frame, idx)
            loadArtSafe(bgImg, null, resId, 680, 340, rgb565 = true)
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun applyTactileSpring(target: View, scaleDown: Float = 0.96f) {
        target.setOnTouchListener { v, ev ->
            when (ev.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                    v.animate().scaleX(scaleDown).scaleY(scaleDown).alpha(0.92f).setDuration(80L)
                        .setInterpolator(DecelerateInterpolator()).start()
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    v.animate().scaleX(1f).scaleY(1f).alpha(1f).setDuration(155L)
                        .setInterpolator(OvershootInterpolator(2.0f)).start()
                }
            }
            false
        }
    }

    /**
     * Sleek GPU-accelerated Shimmer Loading Cards (zero CPU jank) used across pages while loading!
     */
    private fun showShimmerCardsInto(container: LinearLayout, count: Int = 4, clearFirst: Boolean = true) {
        if (clearFirst) container.removeAllViews()
        for (i in 0 until count) {
            val row = LinearLayout(this).apply {
                tag = "shimmer_placeholder"
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                background = GradientDrawable(
                    GradientDrawable.Orientation.LEFT_RIGHT,
                    intArrayOf(Color.parseColor("#990A1A36"), Color.parseColor("#990F264C"))
                ).apply {
                    cornerRadius = dp(15).toFloat()
                    setStroke(dp(1), Color.parseColor("#3338BDF8"))
                }
                setPadding(dp(10), dp(10), dp(12), dp(10))
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { topMargin = dp(8) }
            }
            val thumb = View(this).apply {
                layoutParams = LinearLayout.LayoutParams(dp(46), dp(46)).apply { marginEnd = dp(12) }
                background = GradientDrawable().apply {
                    cornerRadius = dp(11).toFloat()
                    setColor(Color.parseColor("#3338BDF8"))
                }
            }
            val linesCol = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            }
            linesCol.addView(View(this).apply {
                layoutParams = LinearLayout.LayoutParams(dp(150 + (i % 3) * 28), dp(13))
                background = GradientDrawable().apply {
                    cornerRadius = dp(6).toFloat()
                    setColor(Color.parseColor("#447DD3FC"))
                }
            })
            linesCol.addView(View(this).apply {
                layoutParams = LinearLayout.LayoutParams(dp(95 + (i % 2) * 32), dp(10)).apply { topMargin = dp(7) }
                background = GradientDrawable().apply {
                    cornerRadius = dp(5).toFloat()
                    setColor(Color.parseColor("#2E94A3B8"))
                }
            })
            val dotBtn = View(this).apply {
                layoutParams = LinearLayout.LayoutParams(dp(30), dp(30))
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(Color.parseColor("#2E38BDF8"))
                }
            }
            row.addView(thumb)
            row.addView(linesCol)
            row.addView(dotBtn)
            container.addView(row)

            val shimmerAnim = ObjectAnimator.ofFloat(row, "alpha", 0.42f, 0.96f).apply {
                duration = 720L
                startDelay = i * 95L
                repeatCount = ValueAnimator.INFINITE
                repeatMode = ValueAnimator.REVERSE
            }
            row.addOnAttachStateChangeListener(object : View.OnAttachStateChangeListener {
                override fun onViewAttachedToWindow(v: View) {
                    if (!shimmerAnim.isRunning) shimmerAnim.start()
                }
                override fun onViewDetachedFromWindow(v: View) {
                    shimmerAnim.cancel()
                }
            })
            if (row.isAttachedToWindow) shimmerAnim.start()
        }
    }

    /**
     * Brand-New SOLID Minimalist App Icon Drawable (ZERO neon glow! Clean Royal-Sky squircle + bold white N + Nova orb)
     */
    private class SolidNovaLogoDrawable : Drawable() {
        private val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
        private val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#E0F2FE")
            style = Paint.Style.FILL
        }
        private val rect = RectF()

        override fun onBoundsChange(bounds: Rect) {
            super.onBoundsChange(bounds)
            rect.set(bounds)
            if (bounds.width() > 0 && bounds.height() > 0) {
                bgPaint.shader = LinearGradient(
                    bounds.left.toFloat(), bounds.top.toFloat(),
                    bounds.right.toFloat(), bounds.bottom.toFloat(),
                    Color.parseColor("#0EA5E9"), Color.parseColor("#0369A1"),
                    Shader.TileMode.CLAMP
                )
            }
        }

        override fun draw(canvas: Canvas) {
            val w = rect.width()
            val h = rect.height()
            if (w <= 0f || h <= 0f) return
            val rad = minOf(w, h) * 0.28f
            canvas.drawRoundRect(rect, rad, rad, bgPaint)

            val padL = rect.left + w * 0.295f
            val padR = rect.left + w * 0.705f
            val padT = rect.top + h * 0.275f
            val padB = rect.top + h * 0.725f
            strokePaint.strokeWidth = minOf(w, h) * 0.115f

            // Bold crisp white geometric "N"
            canvas.drawLine(padL, padB, padL, padT, strokePaint)
            canvas.drawLine(padL, padT, padR, padB, strokePaint)
            canvas.drawLine(padR, padB, padR, padT + h * 0.175f, strokePaint)
            // Floating solid ice-white Nova dot at top-right
            canvas.drawCircle(padR, padT, minOf(w, h) * 0.068f, dotPaint)
        }

        override fun setAlpha(alpha: Int) { bgPaint.alpha = alpha; strokePaint.alpha = alpha; dotPaint.alpha = alpha }
        override fun setColorFilter(cf: ColorFilter?) { bgPaint.colorFilter = cf }
        @Suppress("OVERRIDE_DEPRECATION")
        override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
    }

    /**
     * Architectural Obsidian-Sapphire Glass Hero Background (Subtle ambient radial glow + crisp top glass rim + micro dot grid)
     */
    /**
     * Soft Pastel-Glass Obsidian Hero Card (Airy Light-Sky + Soft Lavender Ambient Sheen + Specular Rim)
     */
    private class HeroCountdownGlassBgDrawable(private val cornerPx: Float) : Drawable() {
        private val basePaint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val glowSkyPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val glowLavPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#14E0F2FE")
            style = Paint.Style.FILL
        }
        private val rimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 2.6f
        }
        private val rect = RectF()
        private val rimRect = RectF()
        private val cachedClipPath = Path()
        private var cachedDotPts = FloatArray(0)

        override fun onBoundsChange(bounds: Rect) {
            super.onBoundsChange(bounds)
            if (bounds.width() <= 0 || bounds.height() <= 0) return
            rect.set(bounds)
            rimRect.set(bounds.left + 1.3f, bounds.top + 1.3f, bounds.right - 1.3f, bounds.bottom - 1.3f)
            cachedClipPath.reset()
            cachedClipPath.addRoundRect(rect, cornerPx, cornerPx, Path.Direction.CW)
            basePaint.shader = LinearGradient(
                rect.left, rect.top, rect.right, rect.bottom,
                intArrayOf(Color.parseColor("#FF151C2D"), Color.parseColor("#FF101522"), Color.parseColor("#FF161A2B")),
                floatArrayOf(0f, 0.52f, 1f),
                Shader.TileMode.CLAMP
            )
            glowSkyPaint.shader = android.graphics.RadialGradient(
                rect.right - rect.width() * 0.18f,
                rect.centerY() - rect.height() * 0.08f,
                rect.width() * 0.46f,
                intArrayOf(Color.parseColor("#44BAE6FD"), Color.parseColor("#1A7DD3FC"), Color.TRANSPARENT),
                floatArrayOf(0f, 0.52f, 1f),
                Shader.TileMode.CLAMP
            )
            glowLavPaint.shader = android.graphics.RadialGradient(
                rect.left + rect.width() * 0.16f,
                rect.bottom,
                rect.width() * 0.42f,
                intArrayOf(Color.parseColor("#2ADDD6FE"), Color.TRANSPARENT),
                floatArrayOf(0f, 1f),
                Shader.TileMode.CLAMP
            )
            rimPaint.shader = LinearGradient(
                rect.left, rect.top, rect.right, rect.bottom,
                intArrayOf(Color.parseColor("#55E0F2FE"), Color.parseColor("#35DDD6FE"), Color.parseColor("#18FFFFFF")),
                floatArrayOf(0f, 0.5f, 1f),
                Shader.TileMode.CLAMP
            )
            val pts = ArrayList<Float>(128)
            val step = (rect.width() / 18f).coerceAtLeast(22f)
            var x = rect.left + step * 0.7f
            while (x < rect.right * 0.68f) {
                var y = rect.top + step * 0.7f
                while (y < rect.bottom - step * 0.4f) {
                    pts.add(x); pts.add(y)
                    y += step
                }
                x += step
            }
            cachedDotPts = FloatArray(pts.size) { pts[it] }
            dotPaint.strokeWidth = 3.6f
            dotPaint.strokeCap = Paint.Cap.ROUND
        }

        override fun draw(canvas: Canvas) {
            if (rect.width() <= 0f || rect.height() <= 0f) return
            canvas.save()
            canvas.clipPath(cachedClipPath)
            canvas.drawRect(rect, basePaint)
            canvas.drawRect(rect, glowSkyPaint)
            canvas.drawRect(rect, glowLavPaint)
            if (cachedDotPts.isNotEmpty()) {
                canvas.drawPoints(cachedDotPts, dotPaint)
            }
            canvas.restore()
            canvas.drawRoundRect(rimRect, cornerPx, cornerPx, rimPaint)
        }

        override fun setAlpha(alpha: Int) { basePaint.alpha = alpha; glowSkyPaint.alpha = alpha; glowLavPaint.alpha = alpha; rimPaint.alpha = alpha }
        override fun setColorFilter(cf: ColorFilter?) {}
        @Suppress("OVERRIDE_DEPRECATION")
        override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
    }

    /**
     * Soft Pastel Frosted Glass Bento Background (Top pearl specular sheen + optional gentle pastel tint!)
     */
    private fun makeBentoGlassBg(
        cornerDp: Int = 22,
        accentBorderHex: String? = null,
        topTintHex: String = "#18FFFFFF"
    ): LayerDrawable {
        val r = dp(cornerDp).toFloat()
        val fill = GradientDrawable(
            GradientDrawable.Orientation.TOP_BOTTOM,
            intArrayOf(Color.parseColor("#ED161B27"), Color.parseColor("#F510141E"))
        ).apply {
            cornerRadius = r
            setStroke(dp(1), Color.parseColor(accentBorderHex ?: "#28FFFFFF"))
        }
        val topSheen = GradientDrawable(
            GradientDrawable.Orientation.TOP_BOTTOM,
            intArrayOf(Color.parseColor(topTintHex), Color.TRANSPARENT)
        ).apply {
            cornerRadius = r
        }
        return LayerDrawable(arrayOf(fill, topSheen))
    }

    private fun renderLightSkyCountdownRing(daysLeft: Int, progressPct: Int): Bitmap {
        val size = 260
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val cx = size / 2f
        val cy = size / 2f
        val r = size * 0.40f
        val rect = RectF(cx - r, cy - r, cx + r, cy + r)

        // Airy pastel ice-sky halo behind ring
        c.drawCircle(cx, cy, r + 16f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = android.graphics.RadialGradient(
                cx, cy, r + 16f,
                intArrayOf(Color.parseColor("#38BAE6FD"), Color.TRANSPARENT),
                floatArrayOf(0.55f, 1f),
                Shader.TileMode.CLAMP
            )
        })
        // Frosted inner medallion
        c.drawCircle(cx, cy, r - 8f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#EB0D1322")
            style = Paint.Style.FILL
        })
        // Soft pastel recessed track ring
        c.drawCircle(cx, cy, r, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#2ABAE6FD")
            style = Paint.Style.STROKE
            strokeWidth = 17f
        })
        // Soft Light-Pastel Ice-Sky -> Lavender -> Mint progress arc
        val sweep = ((progressPct.coerceIn(8, 100) / 100f) * 360f)
        c.drawArc(rect, -90f, sweep, false, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 17f
            strokeCap = Paint.Cap.ROUND
            shader = LinearGradient(
                0f, 0f, size.toFloat(), size.toFloat(),
                intArrayOf(Color.parseColor("#BAE6FD"), Color.parseColor("#DDD6FE"), Color.parseColor("#A7F3D0")),
                floatArrayOf(0f, 0.55f, 1f),
                Shader.TileMode.CLAMP
            )
        })
        val numPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = if (daysLeft >= 100) 60f else 74f
            typeface = Typeface.create("sans-serif-condensed", Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        c.drawText(daysLeft.toString(), cx, cy + 16f, numPaint)
        val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#BAE6FD")
            textSize = 20f
            typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
            letterSpacing = 0.14f
            textAlign = Paint.Align.CENTER
        }
        c.drawText("DAYS", cx, cy + 48f, subPaint)
        return bmp
    }

    private fun styleOverlayPillIcon(running: Boolean) {
        findViewById<ImageView>(R.id.ivHomeOverlayIcon)?.let { iv ->
            iv.clearColorFilter()
            val accent = if (running) Color.parseColor("#A7F3D0") else Color.parseColor("#BAE6FD")
            val bgFill = if (running) Color.parseColor("#24A7F3D0") else Color.parseColor("#20BAE6FD")
            val rimCol = if (running) Color.parseColor("#66A7F3D0") else Color.parseColor("#4DBAE6FD")
            iv.background = GradientDrawable().apply {
                cornerRadius = dp(13).toFloat()
                setColor(bgFill)
                setStroke(dp(1), rimCol)
            }
            iv.setPadding(dp(9), dp(9), dp(9), dp(9))
            iv.setImageDrawable(VectorGlyphDrawable("floating_pill", accent, 2.0f))
        }
    }

    private fun applyFlushHomeCards() {
        val pastelSky = Color.parseColor("#BAE6FD")

        // 1. FLAGSHIP SOFT PASTEL-GLASS HERO COUNTDOWN CARD
        findViewById<View>(R.id.cardHomeCountdown)?.let { card ->
            card.background = HeroCountdownGlassBgDrawable(dp(26).toFloat())
            card.elevation = dp(8).toFloat()
            applyTactileSpring(card, 0.96f)
        }
        findViewById<TextView>(R.id.tvCountdownTagPill)?.let { pill ->
            pill.background = GradientDrawable().apply {
                cornerRadius = dp(10).toFloat()
                setColor(Color.parseColor("#24BAE6FD"))
                setStroke(dp(1), Color.parseColor("#55BAE6FD"))
            }
            pill.setTextColor(Color.parseColor("#E0F2FE"))
            val col = pill.parent as? LinearLayout
            if (col != null && col.findViewWithTag<View>("countdown_top_dots_row") == null) {
                val pIdx = col.indexOfChild(pill)
                col.removeView(pill)
                val pillRow = LinearLayout(this).apply {
                    tag = "countdown_top_dots_row"
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
                }
                val btnHeroDots = FrameLayout(this).apply {
                    layoutParams = LinearLayout.LayoutParams(dp(26), dp(26)).apply { marginStart = dp(8) }
                    background = GradientDrawable().apply {
                        shape = GradientDrawable.OVAL
                        setColor(Color.parseColor("#1BFFFFFF"))
                        setStroke(dp(1), Color.parseColor("#2CFFFFFF"))
                    }
                    addView(ImageView(this@MainActivity).apply {
                        layoutParams = FrameLayout.LayoutParams(dp(13), dp(13), Gravity.CENTER)
                        setImageDrawable(VectorGlyphDrawable("more_dots", Color.parseColor("#E0F2FE"), 2.0f))
                    })
                    setOnClickListener { showExamScheduleOptionsSheet() }
                }
                applyTactileSpring(btnHeroDots, 0.88f)
                pillRow.addView(pill)
                pillRow.addView(btnHeroDots)
                col.addView(pillRow, pIdx.coerceAtLeast(0))
            }
        }
        tvHomeExamTitle.setTextColor(Color.WHITE)
        tvHomeExamDate.setTextColor(Color.parseColor("#A5B0C5"))
        tvHomeDaysLeft.setTextColor(pastelSky)

        // 2A. SLEEK PILL-ROUNDED LIVE WEATHER CAPSULE (Zero boxy square card!)
        findViewById<View>(R.id.cardHomeWeather)?.let { card ->
            card.background = makeBentoGlassBg(24, "#3ABAE6FD", "#1EBAE6FD")
            card.elevation = dp(4).toFloat()
            applyTactileSpring(card, 0.96f)
        }
        tvHomeCity.background = GradientDrawable().apply {
            cornerRadius = dp(16).toFloat()
            setColor(Color.parseColor("#24BAE6FD"))
            setStroke(dp(1), Color.parseColor("#52BAE6FD"))
        }
        tvHomeCity.setTextColor(Color.parseColor("#E0F2FE"))

        // 2B. SLEEK HORIZONTAL STUDY FOCUS TRACKER STRIP (Soft Mint Accent)
        findViewById<View>(R.id.cardHomePdf)?.let { card ->
            card.background = makeBentoGlassBg(20, "#34A7F3D0", "#18A7F3D0")
            card.elevation = dp(4).toFloat()
            ((card as? LinearLayout)?.getChildAt(0) as? LinearLayout)?.getChildAt(0)?.let { dot ->
                dot.background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(Color.parseColor("#A7F3D0"))
                }
            }
            applyTactileSpring(card, 0.96f)
        }
        findViewById<TextView>(R.id.btnHomeOpenPdf)?.let { btn ->
            btn.background = GradientDrawable().apply {
                cornerRadius = dp(12).toFloat()
                setColor(Color.parseColor("#D1FAE5"))
            }
            btn.setTextColor(Color.parseColor("#065F46"))
            applyTactileSpring(btn, 0.92f)
        }

        // 3. FLOATING PILL OVERLAY GLASS CARD (Soft Pastel Periwinkle-Sky Sheen + Custom Floating Pill Icon!)
        findViewById<View>(R.id.cardHomeOverlayStrip)?.let { strip ->
            strip.background = makeBentoGlassBg(20, "#30DDD6FE", "#16DDD6FE")
            strip.elevation = dp(3).toFloat()
        }
        styleOverlayPillIcon(OverlayService.isRunning)

        // 4. CLEAN 2-COLUMN STUDY QUICK TILES (Soft Pastel Peach & Lavender Glass Squircle Badges!)
        val tileConfigs = listOf(
            Triple(R.id.tileQuickNotes, "notes_clean", Color.parseColor("#FDE68A")),
            Triple(R.id.tileQuickPdf, "pdf_doc", Color.parseColor("#DDD6FE"))
        )
        for ((tileId, glyphKind, tintCol) in tileConfigs) {
            (findViewById<View>(tileId) as? LinearLayout)?.let { tile ->
                tile.background = makeBentoGlassBg(18, "#26FFFFFF", "#14FFFFFF")
                tile.elevation = dp(3).toFloat()
                (tile.getChildAt(0) as? ImageView)?.let { iv ->
                    iv.clearColorFilter()
                    iv.layoutParams = LinearLayout.LayoutParams(dp(36), dp(36))
                    iv.setPadding(dp(9), dp(9), dp(9), dp(9))
                    iv.background = GradientDrawable().apply {
                        cornerRadius = dp(11).toFloat()
                        setColor(Color.argb(36, Color.red(tintCol), Color.green(tintCol), Color.blue(tintCol)))
                        setStroke(dp(1), Color.argb(85, Color.red(tintCol), Color.green(tintCol), Color.blue(tintCol)))
                    }
                    iv.setImageDrawable(VectorGlyphDrawable(glyphKind, tintCol, 2.0f))
                }
                if (tile.findViewWithTag<View>("tile_chev") == null) {
                    tile.addView(makeVectorIcon("chevron_right", 14, Color.parseColor("#94A3B8"), 2.1f).apply {
                        tag = "tile_chev"
                    })
                }
                applyTactileSpring(tile, 0.95f)
            }
        }

        findViewById<TextView>(R.id.btnHomeSeeAllMusic)?.let { seeAll ->
            seeAll.text = "See All"
            seeAll.background = GradientDrawable().apply {
                cornerRadius = dp(14).toFloat()
                setColor(Color.parseColor("#20BAE6FD"))
                setStroke(dp(1), Color.parseColor("#44BAE6FD"))
            }
            seeAll.setTextColor(pastelSky)
            applyTactileSpring(seeAll, 0.93f)
        }
    }

    private fun formatTwoToneBrandTitle(title: String): CharSequence {
        if (title.equals("NovaPulse", ignoreCase = true)) {
            return SpannableString("NovaPulse").apply {
                setSpan(ForegroundColorSpan(Color.WHITE), 0, 4, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                setSpan(ForegroundColorSpan(Color.parseColor("#BAE6FD")), 4, 9, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            }
        }
        return title
    }

    /**
     * Floating Rounded Smoked-Glass Top Header Capsule (Exact Twin of Bottom Floating Glass Footer!)
     * + Brand-New SOLID Minimalist App Icon (zero neon!) + Soft Pastel 34dp Circular Glass Icons
     */
    private fun upgradeHomeWelcomeAndOverlayUi() {
        try {
            // Soft translucent top fade fog so scrolled cards glide smoothly behind the glass header!
            topBarNormal.background = GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                intArrayOf(
                    Color.parseColor("#E6080A0F"),
                    Color.parseColor("#88080A0F"),
                    Color.TRANSPARENT
                )
            )

            // Floating Rounded Smoked-Glass Header Capsule (matches footerGlassCapsule!)
            findViewById<View>(R.id.topHeaderGlassCapsule)?.let { capsule ->
                capsule.background = GradientDrawable(
                    GradientDrawable.Orientation.TOP_BOTTOM,
                    intArrayOf(
                        Color.parseColor("#D41B2130"),
                        Color.parseColor("#E2111520")
                    )
                ).apply {
                    cornerRadius = dp(28).toFloat()
                    setStroke(dp(1), Color.parseColor("#42BAE6FD"))
                }
                capsule.elevation = dp(14).toFloat()
            }

            // Left Circular Menu Icon
            findViewById<TextView>(R.id.btnOpenSidebar)?.let { menuBtn ->
                menuBtn.text = ""
                menuBtn.background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(Color.parseColor("#1DFFFFFF"))
                    setStroke(dp(1), Color.parseColor("#2AFFFFFF"))
                }
                val menuIcon = VectorGlyphDrawable("menu", Color.WHITE, 2.0f).apply {
                    setBounds(0, 0, dp(16), dp(16))
                }
                menuBtn.setCompoundDrawables(menuIcon, null, null, null)
                menuBtn.setPadding(dp(9), dp(9), dp(9), dp(9))
                applyTactileSpring(menuBtn, 0.88f)
            }

            // Brand-New SOLID App Icon (Zero neon blur — crisp Royal-Sky solid rounded squircle!)
            findViewById<ImageView>(R.id.ivTopBrandLogo)?.let { logo ->
                logo.background = null
                logo.setPadding(0, 0, 0, 0)
                logo.setImageDrawable(SolidNovaLogoDrawable())
                clipViewRounded(logo, 10)
            }

            tvTopTitle.text = formatTwoToneBrandTitle("NovaPulse")
            tvTopTitle.textSize = 18f
            tvTopTitle.letterSpacing = 0.01f
            tvTopModeBadge.textSize = 9.8f
            tvTopModeBadge.setTextColor(Color.parseColor("#9DA8BF"))

            // Right Slot -> REAL 8-Tooth Settings Gear Icon (Uniform 34dp pastel glass circle)
            tvTopStatusBadge.text = ""
            tvTopStatusBadge.layoutParams = (tvTopStatusBadge.layoutParams as? LinearLayout.LayoutParams)?.apply {
                width = dp(34)
                height = dp(34)
            } ?: LinearLayout.LayoutParams(dp(34), dp(34))
            tvTopStatusBadge.background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.parseColor("#20BAE6FD"))
                setStroke(dp(1), Color.parseColor("#48BAE6FD"))
            }
            val gearIcon = VectorGlyphDrawable("settings_gear", Color.parseColor("#BAE6FD"), 1.85f).apply {
                setBounds(0, 0, dp(16), dp(16))
            }
            tvTopStatusBadge.setCompoundDrawables(gearIcon, null, null, null)
            tvTopStatusBadge.setPadding(dp(9), dp(9), dp(9), dp(9))
            tvTopStatusBadge.setOnClickListener { switchTab(4) }
            applyTactileSpring(tvTopStatusBadge, 0.88f)
        } catch (_: Throwable) {
        }

        styleStartOverlayButton(OverlayService.isRunning)
        applyTactileSpring(btnStartStop, 0.93f)
    }

    private fun computeTimeGreetingLabel(): String {
        val hr = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        return when (hr) {
            in 5..11 -> "Good Morning"
            in 12..16 -> "Good Afternoon"
            in 17..20 -> "Good Evening"
            else -> "Welcome Back"
        }
    }

    private fun styleStartOverlayButton(running: Boolean) {
        styleOverlayPillIcon(running)
        val base = GradientDrawable(
            GradientDrawable.Orientation.LEFT_RIGHT,
            if (running) {
                intArrayOf(Color.parseColor("#FDA4AF"), Color.parseColor("#FB7185"))
            } else {
                intArrayOf(Color.parseColor("#E0F2FE"), Color.parseColor("#BAE6FD"))
            }
        ).apply {
            cornerRadius = dp(16).toFloat()
        }
        btnStartStop.layoutParams = btnStartStop.layoutParams?.apply {
            height = ViewGroup.LayoutParams.WRAP_CONTENT
        }
        btnStartStop.minHeight = dp(34)
        btnStartStop.includeFontPadding = false
        btnStartStop.maxLines = 1
        btnStartStop.background = RippleDrawable(
            ColorStateList.valueOf(Color.parseColor("#55FFFFFF")),
            base,
            null
        )
        btnStartStop.setTextColor(Color.parseColor("#090D16"))
        btnStartStop.textSize = 11.8f
        btnStartStop.setTypeface(null, Typeface.BOLD)
        btnStartStop.letterSpacing = 0.02f
        btnStartStop.gravity = Gravity.CENTER
        btnStartStop.elevation = dp(2).toFloat()
        btnStartStop.setPadding(dp(16), dp(8), dp(16), dp(8))
        btnStartStop.text = if (running) "Stop" else "Start"
    }

    private fun setupPyqAndMastFooterUi() {
        val rootFrame = fullPlayerOverlay.parent as? FrameLayout ?: return
        val tabContainer = tabWidgets.parent as? ViewGroup

        // 1. Sync PYQ metadata quietly; inflate full PYQ Tab UI lazily on first PYQ tab tap!
        NovaPyqHub.initAndSync(this) {
            if (uiInitialized && !isFinishing && !isDestroyed) {
                refreshPyqFn?.invoke()
                if (currentTab == 3) renderPdfLibraryList(force = true)
                if (adminOverlay?.visibility == View.VISIBLE) refreshAdminFn?.invoke()
            }
        }

        // 2. Attach Prism Wave Transition Overlay cleanly above tabs (non-blocking)
        if (prismTransitionView == null) {
            val prism = NovaPulsePrismOverlay(this).apply {
                layoutParams = FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT,
                    FrameLayout.LayoutParams.MATCH_PARENT
                )
            }
            val insertBeforeIdx = rootFrame.indexOfChild(sidebarBackdrop).coerceAtLeast(0)
            rootFrame.addView(prism, insertBeforeIdx)
            prismTransitionView = prism
        }

        // 3. True Floating Translucent Smoked-Glass 5-Tab Footer (Identical Polish to NovaMusic in Sky-Blue!)
        val navHome = findViewById<View>(R.id.navHome)
        val navPyqSlot = findViewById<View>(R.id.navWidgets)
        val navMusic = findViewById<View>(R.id.navMusic)
        val navStudy = findViewById<View>(R.id.navStudy)
        val navSettings = findViewById<View>(R.id.navSettings)

        // Soft Translucent Bottom Fade Fog (ZERO hard solid black line behind glass dock!)
        findViewById<View>(R.id.floatingBottomStack)?.background = GradientDrawable(
            GradientDrawable.Orientation.TOP_BOTTOM,
            intArrayOf(
                Color.TRANSPARENT,
                Color.parseColor("#7A090A0D"),
                Color.parseColor("#D9090A0D")
            )
        )

        // Floating Smoked-Glass Capsule Bar
        findViewById<View>(R.id.footerGlassCapsule)?.let { bar ->
            bar.background = GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                intArrayOf(
                    Color.parseColor("#CC1A1E29"),
                    Color.parseColor("#DD10121A")
                )
            ).apply {
                cornerRadius = dp(28).toFloat()
                setStroke(dp(1), Color.parseColor("#38FFFFFF"))
            }
            bar.elevation = dp(14).toFloat()
        }

        // Style all 5 top Sky-Blue indicator bars cleanly
        for (indId in listOf(R.id.indNavHome, R.id.indNavWidgets, R.id.indNavMusic, R.id.indNavStudy, R.id.indNavSettings)) {
            findViewById<View>(indId)?.apply {
                background = GradientDrawable().apply {
                    cornerRadius = dp(2).toFloat()
                    setColor(Color.parseColor("#38BDF8"))
                }
                alpha = 0f
                scaleX = 0.25f
            }
        }

        tvNavWidgets.text = "PYQ"
        tvNavSettings.text = "Widgets"

        listOfNotNull(navHome, navPyqSlot, navMusic, navStudy, navSettings).forEach { tabBtn ->
            applyTactileSpring(tabBtn, 0.90f)
        }
    }

    private fun updateCenterVinylAnimation(playing: Boolean) {
        vinylPulseAnimator?.cancel()
        vinylPulseAnimator = null
    }

    /**
     * Brand-New Glowing Audio Progress Slider (SeekBar) for Full-Screen Music Player
     */
    private fun stylePremiumMusicSlider() {
        try {
            val trackBg = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(4).toFloat()
                setColor(Color.parseColor("#3894A3B8"))
                setSize(-1, dp(6))
            }
            val progressFill = GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT,
                intArrayOf(Color.parseColor("#38BDF8"), Color.parseColor("#818CF8"), Color.parseColor("#FDE047"))
            ).apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(4).toFloat()
                setSize(-1, dp(6))
            }
            val progressClip = ClipDrawable(progressFill, Gravity.START, ClipDrawable.HORIZONTAL)
            val layers = LayerDrawable(arrayOf(trackBg, progressClip)).apply {
                setId(0, android.R.id.background)
                setId(1, android.R.id.progress)
            }
            val glowingThumb = GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                intArrayOf(Color.WHITE, Color.parseColor("#7DD3FC"))
            ).apply {
                shape = GradientDrawable.OVAL
                setSize(dp(18), dp(18))
                setStroke(dp(2), Color.parseColor("#FDE047"))
            }
            seekFullMusic.progressDrawable = layers
            seekFullMusic.thumb = glowingThumb
            seekFullMusic.splitTrack = false
            seekFullMusic.setPadding(dp(10), dp(6), dp(10), dp(6))
        } catch (_: Throwable) {
        }
    }
    // ================= REDESIGNED STUDY TAB: SLEEK PDF READER LIBRARY =================

    private fun getPdfLibraryPrefs() = getSharedPreferences("novapulse_pdf_library_v1", Context.MODE_PRIVATE)

    private fun loadPdfLibraryList(): MutableList<PdfLibraryEntry> {
        val raw = getPdfLibraryPrefs().getString("pdf_entries", "[]") ?: "[]"
        val out = mutableListOf<PdfLibraryEntry>()
        try {
            val arr = JSONArray(raw)
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val u = o.optString("uri")
                if (u.isBlank()) continue
                val rawTitle = o.optString("title", "Document.pdf")
                val resolvedTitle = NovaPyqHub.resolveDisplayTitleForUri(this, u, rawTitle)
                out.add(
                    PdfLibraryEntry(
                        uri = u,
                        title = resolvedTitle,
                        dateText = o.optString("dateText", "Recent"),
                        sizeText = o.optString("sizeText", "PDF"),
                        isFavorite = o.optBoolean("isFavorite", false)
                    )
                )
            }
        } catch (_: Exception) {
        }
        return out
    }

    private fun savePdfLibraryList(list: List<PdfLibraryEntry>) {
        val arr = JSONArray()
        for (item in list.take(60)) {
            arr.put(
                JSONObject().apply {
                    put("uri", item.uri)
                    put("title", item.title)
                    put("dateText", item.dateText)
                    put("sizeText", item.sizeText)
                    put("isFavorite", item.isFavorite)
                }
            )
        }
        getPdfLibraryPrefs().edit().putString("pdf_entries", arr.toString()).apply()
    }

    private fun seedLastPdfIntoLibraryIfNeeded() {
        val lastUriStr = prefs.lastPdfUri ?: return
        if (lastUriStr.isBlank()) return
        val existing = loadPdfLibraryList()
        if (existing.none { it.uri == lastUriStr }) {
            recordPdfInLibrary(Uri.parse(lastUriStr), fallbackTitle = prefs.lastPdfTitle)
        }
    }

    private fun customArtPrefs() = getSharedPreferences("novapulse_custom_art_v1", Context.MODE_PRIVATE)

    private fun getSavedPdfTimerText(uriStr: String): String? {
        val rPrefs = getSharedPreferences("novapulse_pdf_v44", Context.MODE_PRIVATE)
        val key = uriStr.hashCode().toUInt().toString(16)
        val sec = rPrefs.getLong("pdf_timer_$key", 0L)
        if (sec <= 0L) return null
        val h = sec / 3600L
        val m = (sec % 3600L) / 60L
        val s = sec % 60L
        return if (h > 0L) String.format(Locale.ENGLISH, "%d:%02d:%02d", h, m, s)
        else String.format(Locale.ENGLISH, "%02d:%02d", m, s)
    }

    private fun formatFileSizeShort(sizeBytes: Long): String {
        if (sizeBytes <= 0L) return "PDF File"
        val mb = sizeBytes / (1024.0 * 1024.0)
        return if (mb >= 1.0) String.format(Locale.ENGLISH, "%.1f MB", mb)
        else "${(sizeBytes / 1024L).coerceAtLeast(1)} KB"
    }

    private fun hasAllFilesPermission(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            Environment.isExternalStorageManager()
        } else {
            ContextCompat.checkSelfPermission(this, Manifest.permission.READ_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED
        }
    }

    private fun requestAllFilesPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            try {
                startActivity(Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION, Uri.parse("package:$packageName")))
                Toast.makeText(this, "Allow 'All files access' to auto-load all device PDFs", Toast.LENGTH_LONG).show()
                return
            } catch (_: Exception) {
            }
            try {
                startActivity(Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION))
                return
            } catch (_: Exception) {
            }
        } else {
            ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE), 102)
        }
    }

    private fun scanDevicePdfsAsync(forceRefresh: Boolean) {
        if (isScanningDevicePdfs) return
        if (!forceRefresh && devicePdfsCache.isNotEmpty() && !hasAllFilesPermission()) return
        isScanningDevicePdfs = true
        val appCtx = applicationContext

        pdfScanExecutor.execute {
            val found = mutableListOf<Pair<Long, PdfLibraryEntry>>()
            val seenPaths = HashSet<String>()
            val dateFmt = SimpleDateFormat("d MMM yyyy", Locale.ENGLISH)

            // 1. Scan via MediaStore.Files
            try {
                val filesUri = MediaStore.Files.getContentUri("external")
                val projection = arrayOf(
                    MediaStore.Files.FileColumns._ID,
                    MediaStore.Files.FileColumns.DISPLAY_NAME,
                    MediaStore.Files.FileColumns.SIZE,
                    MediaStore.Files.FileColumns.DATE_MODIFIED,
                    MediaStore.Files.FileColumns.DATA
                )
                val selection = "${MediaStore.Files.FileColumns.MIME_TYPE}=? OR ${MediaStore.Files.FileColumns.DISPLAY_NAME} LIKE ?"
                val selectionArgs = arrayOf("application/pdf", "%.pdf")
                val sortOrder = "${MediaStore.Files.FileColumns.DATE_MODIFIED} DESC"

                appCtx.contentResolver.query(filesUri, projection, selection, selectionArgs, sortOrder)?.use { cursor ->
                    val idCol = cursor.getColumnIndex(MediaStore.Files.FileColumns._ID)
                    val nameCol = cursor.getColumnIndex(MediaStore.Files.FileColumns.DISPLAY_NAME)
                    val sizeCol = cursor.getColumnIndex(MediaStore.Files.FileColumns.SIZE)
                    val dateCol = cursor.getColumnIndex(MediaStore.Files.FileColumns.DATE_MODIFIED)
                    val dataCol = cursor.getColumnIndex(MediaStore.Files.FileColumns.DATA)

                    var count = 0
                    while (cursor.moveToNext() && count < 250) {
                        val id = if (idCol >= 0) cursor.getLong(idCol) else -1L
                        val dataPath = if (dataCol >= 0) cursor.getString(dataCol) else null
                        val fileObj = if (!dataPath.isNullOrBlank()) File(dataPath) else null
                        val rawName = (if (nameCol >= 0) cursor.getString(nameCol) else null)
                            ?: fileObj?.name
                            ?: "Document.pdf"
                        if (!rawName.lowercase(Locale.ENGLISH).endsWith(".pdf")) continue

                        val sizeB = if (sizeCol >= 0) cursor.getLong(sizeCol) else (fileObj?.length() ?: 0L)
                        val modMs = ((if (dateCol >= 0) cursor.getLong(dateCol) else 0L) * 1000L).let {
                            if (it > 0L) it else (fileObj?.lastModified() ?: System.currentTimeMillis())
                        }
                        val dedupKey = (fileObj?.absolutePath ?: "${rawName}_$sizeB").lowercase(Locale.ENGLISH)
                        if (!seenPaths.add(dedupKey)) continue

                        val resolvedUri = if (fileObj != null && fileObj.exists() && fileObj.canRead()) {
                            Uri.fromFile(fileObj).toString()
                        } else if (id >= 0L) {
                            ContentUris.withAppendedId(filesUri, id).toString()
                        } else continue

                        found.add(
                            modMs to PdfLibraryEntry(
                                uri = resolvedUri,
                                title = rawName,
                                dateText = dateFmt.format(Date(modMs)),
                                sizeText = formatFileSizeShort(sizeB),
                                isFavorite = false
                            )
                        )
                        count++
                    }
                }
            } catch (_: Throwable) {
            }

            // 2. Full recursive storage scan when All Files Access is active (finds every PDF instantly!)
            if (hasAllFilesPermission()) {
                try {
                    val rootDir = Environment.getExternalStorageDirectory()
                    if (rootDir != null && rootDir.exists() && rootDir.canRead()) {
                        val stack = ArrayDeque<Pair<File, Int>>()
                        stack.add(rootDir to 0)
                        while (stack.isNotEmpty() && found.size < 320) {
                            val (dir, depth) = stack.removeFirst()
                            if (depth > 5) continue
                            val children = dir.listFiles() ?: continue
                            for (child in children) {
                                val nm = child.name
                                if (nm.startsWith(".")) continue
                                if (child.isDirectory) {
                                    if (depth == 0 && (nm.equals("Android", ignoreCase = true) || nm.equals("MIUI", ignoreCase = true))) {
                                        continue
                                    }
                                    stack.add(child to (depth + 1))
                                } else if (nm.lowercase(Locale.ENGLISH).endsWith(".pdf") && child.length() > 256L) {
                                    val key = child.absolutePath.lowercase(Locale.ENGLISH)
                                    if (seenPaths.add(key)) {
                                        val modMs = child.lastModified()
                                        found.add(
                                            modMs to PdfLibraryEntry(
                                                uri = Uri.fromFile(child).toString(),
                                                title = nm,
                                                dateText = dateFmt.format(Date(modMs)),
                                                sizeText = formatFileSizeShort(child.length()),
                                                isFavorite = false
                                            )
                                        )
                                    }
                                }
                            }
                        }
                    }
                } catch (_: Throwable) {
                }
            }

            val sorted = found.sortedByDescending { it.first }.map { it.second }
            devicePdfsCache = sorted
            isScanningDevicePdfs = false

            runOnUiThread {
                if (uiInitialized && !isFinishing && !isDestroyed && currentTab == 3) {
                    renderPdfLibraryList()
                }
            }
        }
    }

    private fun recordPdfInLibrary(uri: Uri, fallbackTitle: String? = null) {
        val uriStr = uri.toString()
        var displayName = fallbackTitle?.trim().orEmpty().ifBlank { "Document.pdf" }
        var sizeBytes = -1L
        if (uri.scheme == "file" || uri.scheme == null) {
            val f = uri.path?.let { File(it) }
            if (f != null && f.exists()) {
                sizeBytes = f.length()
                val mappedFromPyq = NovaPyqHub.resolveDisplayTitleForUri(this, uriStr, f.name)
                displayName = if (mappedFromPyq != f.name) {
                    mappedFromPyq
                } else if (!fallbackTitle.isNullOrBlank() && !fallbackTitle.startsWith("-")) {
                    fallbackTitle.trim()
                } else {
                    f.name
                }
            }
        } else {
            try {
                contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)?.use { c ->
                    if (c.moveToFirst()) {
                        val n = c.getString(0)
                        if (!n.isNullOrBlank()) displayName = n
                        if (!c.isNull(1)) sizeBytes = c.getLong(1)
                    }
                }
            } catch (_: Exception) {
            }
        }
        displayName = NovaPyqHub.resolveDisplayTitleForUri(this, uriStr, displayName)
        val sizeLabel = formatFileSizeShort(sizeBytes)
        val dateLabel = SimpleDateFormat("d MMM yyyy", Locale.ENGLISH).format(Date())

        val list = loadPdfLibraryList()
        val prevFav = list.firstOrNull { it.uri == uriStr }?.isFavorite ?: false
        list.removeAll { it.uri == uriStr }
        list.add(
            0,
            PdfLibraryEntry(
                uri = uriStr,
                title = displayName,
                dateText = dateLabel,
                sizeText = sizeLabel,
                isFavorite = prevFav
            )
        )
        savePdfLibraryList(list)
    }

    private fun buildPdfLibraryStudyUi() {
        val studyContainer = tabStudy as? ViewGroup ?: return
        studyContainer.removeAllViews()

        val rootFrame = FrameLayout(this).apply {
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        }

        val scroll = ScrollView(this).apply {
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
            isVerticalScrollBarEnabled = false
            isSmoothScrollingEnabled = true
            overScrollMode = View.OVER_SCROLL_NEVER
        }

        val inner = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
            setPadding(dp(14), dp(14), dp(14), dp(82))
        }

        val headerRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(52))
        }
        val btnMenu = makeCircleVectorBtn("menu", Color.WHITE) { openSidebar() }

        val pdfLogoBox = FrameLayout(this).apply {
            layoutParams = LinearLayout.LayoutParams(dp(38), dp(38)).apply { marginStart = dp(10) }
            background = GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                intArrayOf(Color.parseColor("#EF4444"), Color.parseColor("#B91C1C"))
            ).apply {
                cornerRadius = dp(10).toFloat()
                setStroke(dp(1), Color.parseColor("#FCA5A5"))
            }
            addView(ImageView(this@MainActivity).apply {
                layoutParams = FrameLayout.LayoutParams(dp(20), dp(20), Gravity.CENTER)
                setImageDrawable(VectorGlyphDrawable("pdf_doc", Color.WHITE, 2.2f))
            })
        }

        val titleCol = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginStart = dp(10)
            }
        }
        titleCol.addView(TextView(this).apply {
            text = "PDF Reader"
            setTextColor(Color.WHITE)
            textSize = 19.5f
            setTypeface(null, Typeface.BOLD)
        })
        titleCol.addView(TextView(this).apply {
            text = "Read • Manage • Organize"
            setTextColor(Color.parseColor("#94A3B8"))
            textSize = 10.5f
        })

        val btnSearchPdf = makeCircleVectorBtn("search", Color.WHITE) {
            val row = pdfSearchRow ?: return@makeCircleVectorBtn
            if (row.visibility == View.VISIBLE) {
                etPdfSearch?.setText("")
                row.visibility = View.GONE
                renderPdfLibraryList()
            } else {
                row.visibility = View.VISIBLE
                etPdfSearch?.requestFocus()
            }
        }.apply {
            (layoutParams as LinearLayout.LayoutParams).marginEnd = dp(8)
        }

        val btnTools = makeCircleVectorBtn("sparkle", Color.parseColor("#FDE047")) {
            openSidebar()
        }

        headerRow.addView(btnMenu)
        headerRow.addView(pdfLogoBox)
        headerRow.addView(titleCol)
        headerRow.addView(btnSearchPdf)
        headerRow.addView(btnTools)
        inner.addView(headerRow)

        val searchBox = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            visibility = View.GONE
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(44)).apply {
                topMargin = dp(10)
            }
            background = GradientDrawable().apply {
                cornerRadius = dp(22).toFloat()
                setColor(Color.parseColor("#CC071428"))
                setStroke(dp(1), Color.parseColor("#8838BDF8"))
            }
            setPadding(dp(14), dp(4), dp(10), dp(4))
        }
        val etSearch = EditText(this).apply {
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f)
            background = null
            hint = "Filter your PDFs..."
            setHintTextColor(Color.parseColor("#94A3B8"))
            setTextColor(Color.WHITE)
            textSize = 13f
            setSingleLine(true)
            addTextChangedListener(object : TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
                override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                    renderPdfLibraryList()
                }
                override fun afterTextChanged(s: Editable?) {}
            })
        }
        val btnClearPdfSearch = makeVectorIcon("close", 16, Color.parseColor("#94A3B8")).apply {
            setOnClickListener {
                etSearch.setText("")
                searchBox.visibility = View.GONE
                renderPdfLibraryList()
            }
        }
        searchBox.addView(etSearch)
        searchBox.addView(btnClearPdfSearch)
        inner.addView(searchBox)
        pdfSearchRow = searchBox
        etPdfSearch = etSearch

        // Hero Banner ("Your PDF Library" — uses img_pdf_hero if uploaded, else img_hero_banner)
        val heroCard = FrameLayout(this).apply {
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(156)).apply {
                topMargin = dp(12)
            }
            setOnClickListener { pdfLibraryPicker.launch(arrayOf("application/pdf")) }
        }
        applyFlushRoundedCard(heroCard, cornerDp = 18)

        val heroImg = ImageView(this).apply {
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
            scaleType = ImageView.ScaleType.CENTER_CROP
        }
        val customPdfHeroRes = resources.getIdentifier("img_pdf_hero", "drawable", packageName)
        val pdfHeroRes = if (customPdfHeroRes != 0) customPdfHeroRes else R.drawable.img_hero_banner
        loadArtSafe(heroImg, customArtPrefs().getString("pdf_hero_bg", null), pdfHeroRes, 800, 450)
        ivPdfHeroBanner = heroImg

        val heroScrim = View(this).apply {
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
            background = GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT,
                intArrayOf(Color.parseColor("#EB040C1E"), Color.parseColor("#A6040C1E"), Color.parseColor("#18040C1E"))
            )
        }

        val heroCol = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
            setPadding(dp(18), dp(14), dp(115), dp(14))
        }
        heroCol.addView(TextView(this).apply {
            text = "Your PDF Library"
            setTextColor(Color.WHITE)
            textSize = 19f
            setTypeface(null, Typeface.BOLD)
        })
        heroCol.addView(TextView(this).apply {
            text = "Access all your PDFs in one place"
            setTextColor(Color.parseColor("#CBD5E1"))
            textSize = 11.5f
            setPadding(0, dp(3), 0, dp(12))
        })

        val btnOpenFilePill = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            background = GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT,
                intArrayOf(Color.parseColor("#6366F1"), Color.parseColor("#38BDF8"))
            ).apply {
                cornerRadius = dp(20).toFloat()
                setStroke(dp(1), Color.parseColor("#BAE6FD"))
            }
            setPadding(dp(16), dp(8), dp(14), dp(8))
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(36))
            setOnClickListener { pdfLibraryPicker.launch(arrayOf("application/pdf")) }
        }
        btnOpenFilePill.addView(TextView(this).apply {
            text = "Open File"
            setTextColor(Color.WHITE)
            textSize = 12.5f
            setTypeface(null, Typeface.BOLD)
        })
        btnOpenFilePill.addView(makeVectorIcon("chevron_right", 15, Color.WHITE, 2.4f).apply {
            (layoutParams as LinearLayout.LayoutParams).marginStart = dp(4)
        })
        heroCol.addView(btnOpenFilePill)

        heroCard.addView(heroImg)
        heroCard.addView(heroScrim)
        heroCard.addView(heroCol)
        inner.addView(heroCard)

        // Filter Chips Row: All PDFs • Recent • Favorites (NO Folders section)
        val chipRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(12) }
        }
        val pdfChips = listOf(
            Triple("ALL", "grid", "All PDFs"),
            Triple("RECENT", "clock", "Recent"),
            Triple("FAV", "star", "Favorites")
        )
        pdfFilterChips.clear()
        for ((key, kind, label) in pdfChips) {
            val box = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER
                setPadding(dp(14), dp(9), dp(16), dp(9))
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                    if (key != "FAV") marginEnd = dp(8)
                }
                setOnClickListener {
                    activePdfFilter = key
                    pdfVisibleLimit = 20
                    updatePdfFilterChipStyles()
                    renderPdfLibraryList()
                }
            }
            val iv = makeVectorIcon(kind, 14, Color.WHITE).apply {
                (layoutParams as LinearLayout.LayoutParams).marginEnd = dp(6)
            }
            val tv = TextView(this).apply {
                text = label
                textSize = 12f
                setTypeface(null, Typeface.BOLD)
            }
            box.addView(iv)
            box.addView(tv)
            pdfFilterChips[key] = Triple(box, iv, tv)
            chipRow.addView(box)
        }
        inner.addView(chipRow)

        val secHeader = makeSectionHeader("Documents", "Resume Last") {
            launchPdfReader(resumeLast = true)
        }
        tvPdfSectionHeading = secHeader.first
        tvPdfCountLabel = secHeader.second
        inner.addView(secHeader.third)

        val listBox = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(6) }
        }
        inner.addView(listBox)
        pdfListContainer = listBox

        scroll.addView(inner)
        rootFrame.addView(scroll)

        // Floating '+' Add PDF Button
        val fabAdd = FrameLayout(this).apply {
            layoutParams = FrameLayout.LayoutParams(dp(54), dp(54), Gravity.BOTTOM or Gravity.END).apply {
                marginEnd = dp(18)
                bottomMargin = dp(16)
            }
            background = GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                intArrayOf(Color.parseColor("#6366F1"), Color.parseColor("#38BDF8"))
            ).apply {
                shape = GradientDrawable.OVAL
                setStroke(dp(1), Color.parseColor("#BAE6FD"))
            }
            elevation = dp(8).toFloat()
            addView(ImageView(this@MainActivity).apply {
                layoutParams = FrameLayout.LayoutParams(dp(24), dp(24), Gravity.CENTER)
                setImageDrawable(VectorGlyphDrawable("plus", Color.WHITE, 2.5f))
            })
            setOnClickListener { pdfLibraryPicker.launch(arrayOf("application/pdf")) }
        }
        rootFrame.addView(fabAdd)

        studyContainer.addView(rootFrame)
        pdfRootLinear = inner

        updatePdfFilterChipStyles()
        renderPdfLibraryList()
    }

    private fun updatePdfFilterChipStyles() {
        val kindMap = mapOf("ALL" to "grid", "RECENT" to "clock", "FAV" to "star")
        for ((key, triple) in pdfFilterChips) {
            val (box, iv, tv) = triple
            val selected = activePdfFilter == key
            val kind = kindMap[key] ?: "grid"
            val bg = GradientDrawable().apply { cornerRadius = dp(18).toFloat() }
            if (selected) {
                bg.colors = intArrayOf(Color.parseColor("#38BDF8"), Color.parseColor("#4F46E5"))
                bg.orientation = GradientDrawable.Orientation.LEFT_RIGHT
                bg.setStroke(dp(1), Color.parseColor("#BAE6FD"))
                tv.setTextColor(Color.WHITE)
                iv.setImageDrawable(VectorGlyphDrawable(kind, Color.WHITE))
            } else {
                bg.setColor(Color.parseColor("#CC08152C"))
                bg.setStroke(dp(1), Color.parseColor("#4438BDF8"))
                tv.setTextColor(Color.parseColor("#CBD5E1"))
                val tint = if (key == "FAV") Color.parseColor("#FDE047") else Color.parseColor("#7DD3FC")
                iv.setImageDrawable(VectorGlyphDrawable(kind, tint))
            }
            box.background = bg
        }
    }

    private fun renderPdfLibraryList(force: Boolean = true) {
        val container = pdfListContainer ?: return

        val savedItems = loadPdfLibraryList()
        val queryCheck = etPdfSearch?.text?.toString()?.trim()?.lowercase(Locale.ENGLISH) ?: ""
        val pdfSig = "$activePdfFilter|$queryCheck|$pdfVisibleLimit|${hasAllFilesPermission()}|$isScanningDevicePdfs|${savedItems.size}|${devicePdfsCache.size}|${savedItems.take(5).joinToString(",") { "${it.uri}:${it.isFavorite}" }}"
        if (!force && pdfSig == lastPdfListSignature && container.childCount > 0) return
        lastPdfListSignature = pdfSig
        container.removeAllViews()
        val favUriSet = savedItems.filter { it.isFavorite }.map { it.uri }.toSet()
        val favNameSet = savedItems.filter { it.isFavorite }.map { it.title.lowercase(Locale.ENGLISH) }.toSet()

        // Merge saved PDFs + auto-scanned device PDFs for "ALL"
        val mergedAll = LinkedHashMap<String, PdfLibraryEntry>()
        val seenTitleSize = HashSet<String>()
        for (s in savedItems) {
            mergedAll[s.uri] = s
            seenTitleSize.add("${s.title.lowercase(Locale.ENGLISH)}|${s.sizeText}")
        }
        for (d in devicePdfsCache) {
            val sig = "${d.title.lowercase(Locale.ENGLISH)}|${d.sizeText}"
            if (!mergedAll.containsKey(d.uri) && seenTitleSize.add(sig)) {
                val isFav = favUriSet.contains(d.uri) || favNameSet.contains(d.title.lowercase(Locale.ENGLISH))
                mergedAll[d.uri] = d.copy(isFavorite = isFav)
            }
        }

        val sourceList = when (activePdfFilter) {
            "RECENT" -> savedItems.take(15)
            "FAV" -> mergedAll.values.filter { it.isFavorite }
            else -> mergedAll.values.toList()
        }

        val query = etPdfSearch?.text?.toString()?.trim()?.lowercase(Locale.ENGLISH) ?: ""
        val filtered = sourceList.filter { entry ->
            query.isEmpty() || entry.title.lowercase(Locale.ENGLISH).contains(query)
        }

        tvPdfSectionHeading?.text = when (activePdfFilter) {
            "FAV" -> "Favorite PDFs"
            "RECENT" -> "Recent PDFs"
            else -> "All Device PDFs"
        }
        tvPdfCountLabel?.text = if (isScanningDevicePdfs && filtered.isEmpty()) "Scanning..." else "${filtered.size} Files"

        // One-tap All Files Access banner so every PDF on phone appears automatically without manually adding
        if (activePdfFilter == "ALL" && !hasAllFilesPermission()) {
            val permBanner = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                background = GradientDrawable().apply {
                    cornerRadius = dp(14).toFloat()
                    setColor(Color.parseColor("#CC142542"))
                    setStroke(dp(1), Color.parseColor("#88FBBF24"))
                }
                setPadding(dp(12), dp(10), dp(10), dp(10))
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { topMargin = dp(6); bottomMargin = dp(4) }
                setOnClickListener { requestAllFilesPermission() }
            }
            val textCol = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp(8) }
            }
            textCol.addView(TextView(this).apply {
                text = "Show All Phone PDFs Automatically"
                setTextColor(Color.parseColor("#FDE047"))
                textSize = 12.5f
                setTypeface(null, Typeface.BOLD)
            })
            textCol.addView(TextView(this).apply {
                text = "Tap Allow so every NCERT & study PDF loads automatically without adding."
                setTextColor(Color.parseColor("#CBD5E1"))
                textSize = 10.5f
            })
            val btnAllow = TextView(this).apply {
                text = "ALLOW"
                setTextColor(Color.parseColor("#040B18"))
                textSize = 10.5f
                setTypeface(null, Typeface.BOLD)
                gravity = Gravity.CENTER
                background = GradientDrawable().apply {
                    cornerRadius = dp(16).toFloat()
                    setColor(Color.parseColor("#FDE047"))
                }
                setPadding(dp(12), dp(6), dp(12), dp(6))
            }
            permBanner.addView(textCol)
            permBanner.addView(btnAllow)
            container.addView(permBanner)
        }

        if (filtered.isEmpty()) {
            if (isScanningDevicePdfs) {
                showShimmerCardsInto(container, count = 4, clearFirst = false)
                return
            }
            val emptyCard = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                background = GradientDrawable().apply {
                    cornerRadius = dp(16).toFloat()
                    setColor(Color.parseColor("#B8071326"))
                    setStroke(dp(1), Color.parseColor("#4438BDF8"))
                }
                setPadding(dp(18), dp(22), dp(18), dp(22))
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { topMargin = dp(8) }
                setOnClickListener {
                    if (!hasAllFilesPermission() && activePdfFilter == "ALL") requestAllFilesPermission()
                    else pdfLibraryPicker.launch(arrayOf("application/pdf"))
                }
            }
            emptyCard.addView(TextView(this).apply {
                text = when {
                    isScanningDevicePdfs -> "Scanning your phone storage for PDFs..."
                    activePdfFilter == "FAV" -> "No favorite PDFs yet. Tap the star icon on any PDF to save it here."
                    activePdfFilter == "RECENT" -> "No recently opened PDFs yet. Open any PDF from All PDFs."
                    else -> "No PDFs found yet. Grant All Files Access above or tap '+' to open a PDF."
                }
                setTextColor(Color.parseColor("#CBD5E1"))
                textSize = 12.5f
                gravity = Gravity.CENTER
            })
            container.addView(emptyCard)
            return
        }

        val showItems = filtered.take(pdfVisibleLimit)
        for (entry in showItems) {
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                background = GradientDrawable().apply {
                    cornerRadius = dp(15).toFloat()
                    setColor(Color.parseColor("#BD071326"))
                    setStroke(dp(1), Color.parseColor("#3B38BDF8"))
                }
                setPadding(dp(10), dp(10), dp(10), dp(10))
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { topMargin = dp(8) }
                setOnClickListener {
                    val uri = if (entry.uri.startsWith("/")) Uri.fromFile(File(entry.uri)) else Uri.parse(entry.uri)
                    recordPdfInLibrary(uri, entry.title)
                    val i = Intent(this@MainActivity, PdfReaderActivity::class.java).apply {
                        putExtra(PdfReaderActivity.EXTRA_PDF_URI, uri.toString())
                        putExtra(PdfReaderActivity.EXTRA_PDF_TITLE, entry.title)
                    }
                    startActivity(i)
                }
            }

            val pdfBadge = FrameLayout(this).apply {
                layoutParams = LinearLayout.LayoutParams(dp(44), dp(44))
                background = GradientDrawable(
                    GradientDrawable.Orientation.TL_BR,
                    intArrayOf(Color.parseColor("#EF4444"), Color.parseColor("#991B1B"))
                ).apply {
                    cornerRadius = dp(11).toFloat()
                    setStroke(dp(1), Color.parseColor("#FCA5A5"))
                }
                addView(ImageView(this@MainActivity).apply {
                    layoutParams = FrameLayout.LayoutParams(dp(22), dp(22), Gravity.CENTER)
                    setImageDrawable(VectorGlyphDrawable("pdf_doc", Color.WHITE, 2.2f))
                })
            }

            val col = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                    marginStart = dp(12)
                    marginEnd = dp(8)
                }
            }
            col.addView(TextView(this).apply {
                text = entry.title
                setTextColor(Color.WHITE)
                textSize = 13.5f
                setTypeface(null, Typeface.BOLD)
                maxLines = 1
                ellipsize = TextUtils.TruncateAt.END
            })
            val savedTimer = getSavedPdfTimerText(entry.uri)
            val metaText = if (savedTimer != null) {
                "${entry.dateText}  •  ${entry.sizeText}  •  ⏱ $savedTimer"
            } else {
                "${entry.dateText}  •  ${entry.sizeText}"
            }
            col.addView(TextView(this).apply {
                text = metaText
                setTextColor(Color.parseColor(if (savedTimer != null) "#7DD3FC" else "#94A3B8"))
                textSize = 11f
                setPadding(0, dp(3), 0, 0)
            })

            val btnStar = ImageView(this).apply {
                layoutParams = LinearLayout.LayoutParams(dp(32), dp(32))
                setPadding(dp(6), dp(6), dp(6), dp(6))
                setImageDrawable(
                    VectorGlyphDrawable(
                        if (entry.isFavorite) "star" else "star_outline",
                        Color.parseColor(if (entry.isFavorite) "#FDE047" else "#94A3B8")
                    )
                )
                setOnClickListener { starView ->
                    val list = loadPdfLibraryList()
                    val idx = list.indexOfFirst { it.uri == entry.uri }
                    val nowFav: Boolean
                    if (idx >= 0) {
                        val old = list[idx]
                        nowFav = !old.isFavorite
                        list[idx] = old.copy(isFavorite = nowFav)
                    } else {
                        nowFav = true
                        list.add(0, entry.copy(isFavorite = true))
                    }
                    if (nowFav) NovaMotionEngine.burstSparks(starView, Color.parseColor("#FDE047"))
                    savePdfLibraryList(list)
                    renderPdfLibraryList(force = true)
                }
            }

            row.addView(pdfBadge)
            row.addView(col)
            row.addView(btnStar)

            if (activePdfFilter == "RECENT") {
                val btnRemove = ImageView(this).apply {
                    layoutParams = LinearLayout.LayoutParams(dp(28), dp(28)).apply { marginStart = dp(2) }
                    setPadding(dp(6), dp(6), dp(6), dp(6))
                    setImageDrawable(VectorGlyphDrawable("close", Color.parseColor("#64748B")))
                    setOnClickListener {
                        val snapshot = loadPdfLibraryList().toList()
                        NovaMotionEngine.snapDelete(this@MainActivity, row, Color.parseColor("#38BDF8")) {
                            val updated = snapshot.filterNot { it.uri == entry.uri }
                            savePdfLibraryList(updated)
                            renderPdfLibraryList(force = true)
                            NovaMotionEngine.showGlassToast(
                                activity = this@MainActivity,
                                message = "Removed from Recent",
                                accentColor = Color.parseColor("#38BDF8"),
                                bottomClearanceDp = 96,
                                undoLabel = "Undo"
                            ) {
                                savePdfLibraryList(snapshot)
                                renderPdfLibraryList(force = true)
                            }
                        }
                    }
                }
                row.addView(btnRemove)
            }

            container.addView(row)
        }

        if (filtered.size > pdfVisibleLimit) {
            val remaining = filtered.size - pdfVisibleLimit
            val btnLoadMore = TextView(this).apply {
                text = "Load More PDFs (+${minOf(20, remaining)} of $remaining left)"
                setTextColor(Color.parseColor("#7DD3FC"))
                textSize = 12f
                setTypeface(null, Typeface.BOLD)
                gravity = Gravity.CENTER
                background = GradientDrawable().apply {
                    cornerRadius = dp(18).toFloat()
                    setColor(Color.parseColor("#CC0A1D3B"))
                    setStroke(dp(1), Color.parseColor("#6638BDF8"))
                }
                setPadding(dp(14), dp(11), dp(14), dp(11))
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { topMargin = dp(12); bottomMargin = dp(8) }
                setOnClickListener {
                    pdfVisibleLimit += 20
                    renderPdfLibraryList(force = true)
                }
            }
            container.addView(btnLoadMore)
        }
    }
    // ================= MOCKUP-EXACT NOVAMUSIC UI =================

    private fun buildMockupNovaMusicUi() {
        val scrollParent = tabMusic as? ViewGroup ?: return
        scrollParent.removeAllViews()

        musicRootLinear = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
            setPadding(dp(14), dp(12), dp(14), dp(24))
        }

        // 1. Sleek Brand-New Music Header: [Menu] NovaMusic   [Rooms] [Radio] [API]
        val headerRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(48))
        }

        val btnMenu = makeCircleVectorBtn("menu", Color.WHITE) { openSidebar() }.apply {
            layoutParams = LinearLayout.LayoutParams(dp(38), dp(38))
        }

        val titleCol = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginStart = dp(10)
            }
        }
        val brandSpan = SpannableString("NovaMusic").apply {
            setSpan(ForegroundColorSpan(Color.WHITE), 0, 4, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            setSpan(ForegroundColorSpan(Color.parseColor("#38BDF8")), 4, 9, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        }
        titleCol.addView(TextView(this).apply {
            text = brandSpan
            textSize = 19.5f
            setTypeface(null, Typeface.BOLD)
        })
        val tvRoomLiveSub = TextView(this).apply {
            text = "Endless Studio Stream"
            setTextColor(Color.parseColor("#94A3B8"))
            textSize = 10f
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
        }
        tvMusicLiveRoomBadge = tvRoomLiveSub
        titleCol.addView(tvRoomLiveSub)

        // Compact 1-Tap Rooms & Radio Header Pills (zero vertical bloat!)
        val btnHeaderRooms = TextView(this).apply {
            text = "Rooms"
            setTextColor(Color.WHITE)
            textSize = 11f
            setTypeface(null, Typeface.BOLD)
            gravity = Gravity.CENTER
            includeFontPadding = false
            background = GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT,
                intArrayOf(Color.parseColor("#38BDF8"), Color.parseColor("#0284C7"))
            ).apply {
                cornerRadius = dp(16).toFloat()
                setStroke(dp(1), Color.parseColor("#88BAE6FD"))
            }
            setPadding(dp(11), dp(7), dp(11), dp(7))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { marginEnd = dp(6) }
            setOnClickListener { openLiveRoomsAndRadio(0) }
        }
        applyTactileSpring(btnHeaderRooms, 0.94f)

        val btnHeaderRadio = TextView(this).apply {
            text = "Radio"
            setTextColor(Color.parseColor("#030917"))
            textSize = 11f
            setTypeface(null, Typeface.BOLD)
            gravity = Gravity.CENTER
            includeFontPadding = false
            background = GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT,
                intArrayOf(Color.parseColor("#FDE047"), Color.parseColor("#F59E0B"))
            ).apply {
                cornerRadius = dp(16).toFloat()
            }
            setPadding(dp(11), dp(7), dp(11), dp(7))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { marginEnd = dp(6) }
            setOnClickListener { openLiveRoomsAndRadio(1) }
        }
        applyTactileSpring(btnHeaderRadio, 0.94f)

        val btnApiCircle = makeCircleVectorBtn("api", Color.parseColor("#FDE047")) {
            showCustomMusicApiDialog()
        }.apply {
            layoutParams = LinearLayout.LayoutParams(dp(34), dp(34))
        }

        headerRow.addView(btnMenu)
        headerRow.addView(titleCol)
        headerRow.addView(btnHeaderRooms)
        headerRow.addView(btnApiCircle)
        musicRootLinear.addView(headerRow)

        // Keep ivMusicHeroBanner safely bound (zero UninitializedPropertyAccessException)
        ivMusicHeroBanner = ImageView(this)
        tvPhoneMusicBanner = TextView(this)

        // 2. Compact Glass Search Bar (44dp)
        val searchPill = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(44)).apply {
                topMargin = dp(10)
            }
            background = GradientDrawable().apply {
                cornerRadius = dp(22).toFloat()
                setColor(Color.parseColor("#CC071428"))
                setStroke(dp(1), Color.parseColor("#8838BDF8"))
            }
            setPadding(dp(13), dp(3), dp(4), dp(3))
        }

        val searchIcon = makeVectorIcon("search", 17, Color.parseColor("#94A3B8"))

        etMusicSearch = EditText(this).apply {
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f).apply {
                marginStart = dp(9)
            }
            background = null
            hint = "Search songs, artists or vibes..."
            setHintTextColor(Color.parseColor("#94A3B8"))
            setTextColor(Color.WHITE)
            textSize = 13f
            setSingleLine(true)
            imeOptions = EditorInfo.IME_ACTION_SEARCH
        }
        btnMusicSearchClear = makeVectorIcon("close", 15, Color.parseColor("#94A3B8")).apply {
            setPadding(dp(6), dp(6), dp(6), dp(6))
            layoutParams = LinearLayout.LayoutParams(dp(28), dp(28)).apply { marginEnd = dp(4) }
            visibility = View.GONE
        }

        val btnSearchGo = FrameLayout(this).apply {
            layoutParams = LinearLayout.LayoutParams(dp(36), dp(36))
            background = GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                intArrayOf(Color.parseColor("#38BDF8"), Color.parseColor("#0284C7"))
            ).apply {
                shape = GradientDrawable.OVAL
                setStroke(dp(1), Color.parseColor("#BAE6FD"))
            }
            addView(ImageView(this@MainActivity).apply {
                layoutParams = FrameLayout.LayoutParams(dp(17), dp(17), Gravity.CENTER)
                setImageDrawable(VectorGlyphDrawable("chevron_right", Color.WHITE, 2.5f))
            })
            setOnClickListener { executeOnlineMusicSearch(etMusicSearch.text.toString()) }
        }

        searchPill.addView(searchIcon)
        searchPill.addView(etMusicSearch)
        searchPill.addView(btnMusicSearchClear)
        searchPill.addView(btnSearchGo)
        musicRootLinear.addView(searchPill)

        // 3. Compact Filter Chips Row
        val chipScroll = HorizontalScrollView(this).apply {
            isHorizontalScrollBarEnabled = false
            overScrollMode = View.OVER_SCROLL_NEVER
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(10) }
        }
        val chipRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val chips = listOf(
            Triple("ALL", "grid", "For You"),
            Triple("LIKED", "heart_filled", "Liked"),
            Triple("OFFLINE", "download", "Offline"),
            Triple("LOCAL", "music", "Local"),
            Triple("VIBE", "sparkle", "Vibe Mix")
        )
        musicFilterChips.clear()
        for ((key, iconKind, label) in chips) {
            val chipBox = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(11), dp(7), dp(13), dp(7))
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { marginEnd = dp(7) }
                setOnClickListener { applyMusicFilter(key) }
            }
            val iv = makeVectorIcon(iconKind, 13, Color.WHITE).apply {
                (layoutParams as LinearLayout.LayoutParams).marginEnd = dp(6)
            }
            val tv = TextView(this).apply {
                text = label
                textSize = 11.5f
                setTypeface(null, Typeface.BOLD)
            }
            chipBox.addView(iv)
            chipBox.addView(tv)
            musicFilterChips[key] = Triple(chipBox, iv, tv)
            chipRow.addView(chipBox)
        }
        chipScroll.addView(chipRow)
        musicRootLinear.addView(chipScroll)

        // 4. Ultra-Compact 64dp Quick Collections & Studio Dock (Liked • Favourites • Offline • Local • Rooms)
        val mixScroll = HorizontalScrollView(this).apply {
            isHorizontalScrollBarEnabled = false
            overScrollMode = View.OVER_SCROLL_NEVER
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(10) }
        }
        musicRecentCarousel = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
        }
        mixScroll.addView(musicRecentCarousel)
        musicRootLinear.addView(mixScroll)
        val (musicNewsView, musicNewsRefresh) = NovaCloudHub.buildInlineNewsSlotView(this, "MUSIC") { url -> openNewsAdLink(url) }
        newsSlotRefreshers.add(musicNewsRefresh)
        musicRootLinear.addView(musicNewsView)

        // 5. IMMEDIATELY VISIBLE Endless Music Feed (5-6 songs visible on first screen!)
        val songsHeader = makeSectionHeader("Endless Music Feed", "See All") {
            openCollectionPage("ALL")
        }
        (songsHeader.third.layoutParams as? LinearLayout.LayoutParams)?.topMargin = dp(12)
        tvMusicListHeading = songsHeader.first
        tvMusicStatus = songsHeader.second
        musicRootLinear.addView(songsHeader.third)

        musicListContainer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(4) }
        }
        musicRootLinear.addView(musicListContainer)

        // Sleek Endless-Scroll Footer Loader Pill (auto-triggers as you scroll down!)
        val footerPill = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            visibility = View.GONE
            background = GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT,
                intArrayOf(Color.parseColor("#CC0A1D3B"), Color.parseColor("#CC061124"))
            ).apply {
                cornerRadius = dp(20).toFloat()
                setStroke(dp(1), Color.parseColor("#6638BDF8"))
            }
            setPadding(dp(16), dp(11), dp(18), dp(11))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(12); bottomMargin = dp(20) }
            setOnClickListener { loadNextEndlessSongsBatch() }
        }
        val fSpin = ProgressBar(this).apply {
            layoutParams = LinearLayout.LayoutParams(dp(18), dp(18)).apply { marginEnd = dp(9) }
            indeterminateTintList = ColorStateList.valueOf(Color.parseColor("#38BDF8"))
            visibility = View.GONE
        }
        val fText = TextView(this).apply {
            text = "Loading fresh songs..."
            setTextColor(Color.parseColor("#7DD3FC"))
            textSize = 12f
            setTypeface(null, Typeface.BOLD)
        }
        footerPill.addView(fSpin)
        footerPill.addView(fText)
        endlessFooterPill = footerPill
        endlessFooterSpinner = fSpin
        endlessFooterText = fText
        musicRootLinear.addView(footerPill)

        scrollParent.addView(musicRootLinear)

        // Infinite auto-scroll disabled for 0% lag (manual Load More tap only)

        updateMusicFilterChipStyles()
    }

    private fun makeSectionHeader(
        titleText: String,
        actionText: String,
        onAction: () -> Unit
    ): Triple<TextView, TextView, LinearLayout> {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(16) }
        }
        val bar = View(this).apply {
            layoutParams = LinearLayout.LayoutParams(dp(4), dp(18)).apply { marginEnd = dp(8) }
            background = GradientDrawable().apply {
                cornerRadius = dp(4).toFloat()
                setColor(Color.parseColor("#38BDF8"))
            }
        }
        val tvTitle = TextView(this).apply {
            text = titleText
            setTextColor(Color.WHITE)
            textSize = 15.5f
            setTypeface(null, Typeface.BOLD)
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        val actionWrap = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(8), dp(4), dp(2), dp(4))
            setOnClickListener { onAction() }
        }
        val tvAction = TextView(this).apply {
            text = actionText
            setTextColor(Color.parseColor("#38BDF8"))
            textSize = 12f
            setTypeface(null, Typeface.BOLD)
        }
        val ivArrow = makeVectorIcon("chevron_right", 14, Color.parseColor("#38BDF8"), 2.2f).apply {
            (layoutParams as LinearLayout.LayoutParams).marginStart = dp(2)
        }
        actionWrap.addView(tvAction)
        actionWrap.addView(ivArrow)

        row.addView(bar)
        row.addView(tvTitle)
        row.addView(actionWrap)
        return Triple(tvTitle, tvAction, row)
    }
    // ================= DEDICATED COLLECTION PAGE OVERLAY =================

    private fun buildCollectionOverlayPage() {
        val rootFrame = fullPlayerOverlay.parent as? FrameLayout ?: return
        if (collectionOverlay != null) return

        val overlay = FrameLayout(this).apply {
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
            setBackgroundColor(Color.parseColor("#FF040B18"))
            visibility = View.GONE
            isClickable = true
            isFocusable = true
        }

        val scroll = ScrollView(this).apply {
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
            isVerticalScrollBarEnabled = false
            isSmoothScrollingEnabled = true
            overScrollMode = View.OVER_SCROLL_NEVER
        }

        val inner = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
            setPadding(dp(14), dp(16), dp(14), dp(28))
        }

        val topRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(48))
        }
        val btnBack = makeCircleVectorBtn("back", Color.WHITE) { closeCollectionPage() }
        val lblTop = TextView(this).apply {
            text = "COLLECTION"
            setTextColor(Color.parseColor("#7DD3FC"))
            textSize = 12f
            setTypeface(null, Typeface.BOLD)
            letterSpacing = 0.14f
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginEnd = dp(40)
            }
        }
        topRow.addView(btnBack)
        topRow.addView(lblTop)
        inner.addView(topRow)

        val heroCard = FrameLayout(this).apply {
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(176)).apply {
                topMargin = dp(10)
            }
        }
        applyFlushRoundedCard(heroCard, cornerDp = 20)

        val heroImg = ImageView(this).apply {
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
            scaleType = ImageView.ScaleType.CENTER_CROP
        }
        val heroScrim = View(this).apply {
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
            background = GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                intArrayOf(Color.parseColor("#33040B18"), Color.parseColor("#E6040B18"))
            )
        }
        val heroMeta = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.BOTTOM
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
            setPadding(dp(16), dp(14), dp(16), dp(14))
        }
        val tvTitle = TextView(this).apply {
            text = "Liked Songs"
            setTextColor(Color.WHITE)
            textSize = 22f
            setTypeface(null, Typeface.BOLD)
        }
        val tvSub = TextView(this).apply {
            text = "0 Tracks • Auto-saved for offline"
            setTextColor(Color.parseColor("#CBD5E1"))
            textSize = 11.5f
            setPadding(0, dp(2), 0, dp(10))
        }
        val btnRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val btnPlayAll = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            background = GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT,
                intArrayOf(Color.parseColor("#38BDF8"), Color.parseColor("#0284C7"))
            ).apply { cornerRadius = dp(20).toFloat() }
            setPadding(dp(16), dp(8), dp(18), dp(8))
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(36)).apply {
                marginEnd = dp(10)
            }
            setOnClickListener {
                if (activeCollectionTracks.isNotEmpty()) {
                    NovaMusicEngine.shuffleEnabled = false
                    NovaMusicEngine.playFromQueue(this@MainActivity, activeCollectionTracks, 0)
                } else {
                    Toast.makeText(this@MainActivity, "No songs inside this collection yet", Toast.LENGTH_SHORT).show()
                }
            }
        }
        btnPlayAll.addView(ImageView(this).apply {
            layoutParams = LinearLayout.LayoutParams(dp(14), dp(14)).apply { marginEnd = dp(6) }
            setImageResource(R.drawable.ic_play)
            setColorFilter(Color.WHITE)
        })
        btnPlayAll.addView(TextView(this).apply {
            text = "Play All"
            setTextColor(Color.WHITE)
            textSize = 12f
            setTypeface(null, Typeface.BOLD)
        })

        val btnShuffleAll = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                cornerRadius = dp(20).toFloat()
                setColor(Color.parseColor("#CC08152C"))
                setStroke(dp(1), Color.parseColor("#88FDE047"))
            }
            setPadding(dp(14), dp(8), dp(16), dp(8))
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(36))
            setOnClickListener {
                if (activeCollectionTracks.isNotEmpty()) {
                    NovaMusicEngine.shuffleEnabled = true
                    NovaMusicEngine.playFromQueue(this@MainActivity, activeCollectionTracks, activeCollectionTracks.indices.random())
                } else {
                    Toast.makeText(this@MainActivity, "No songs inside this collection yet", Toast.LENGTH_SHORT).show()
                }
            }
        }
        btnShuffleAll.addView(makeVectorIcon("shuffle", 14, Color.parseColor("#FDE047")).apply {
            (layoutParams as LinearLayout.LayoutParams).marginEnd = dp(6)
        })
        btnShuffleAll.addView(TextView(this).apply {
            text = "Shuffle"
            setTextColor(Color.parseColor("#FDE047"))
            textSize = 12f
            setTypeface(null, Typeface.BOLD)
        })

        btnRow.addView(btnPlayAll)
        btnRow.addView(btnShuffleAll)
        heroMeta.addView(tvTitle)
        heroMeta.addView(tvSub)
        heroMeta.addView(btnRow)

        heroCard.addView(heroImg)
        heroCard.addView(heroScrim)
        heroCard.addView(heroMeta)
        inner.addView(heroCard)

        val tracksContainer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(12) }
        }
        inner.addView(tracksContainer)

        scroll.addView(inner)
        overlay.addView(scroll)

        val fullIdx = rootFrame.indexOfChild(fullPlayerOverlay).coerceAtLeast(0)
        rootFrame.addView(overlay, fullIdx)

        collectionOverlay = overlay
        collectionRootLinear = inner
        ivCollectionHero = heroImg
        tvCollectionTitle = tvTitle
        tvCollectionSubtitle = tvSub
        collectionTracksContainer = tracksContainer
    }

    private fun openCollectionPage(key: String) {
        if (collectionOverlay == null) {
            buildCollectionOverlayPage()
            if (cachedStatusBarTop > 0) {
                collectionRootLinear?.let { cr ->
                    cr.setPadding(cr.paddingLeft, dp(16) + cachedStatusBarTop, cr.paddingRight, cr.paddingBottom)
                }
            }
        }
        val overlay = collectionOverlay ?: return
        activeCollectionKey = key
        refreshActiveCollectionContent()

        if (overlay.visibility != View.VISIBLE) {
            overlay.visibility = View.VISIBLE
            overlay.translationX = resources.displayMetrics.widthPixels * 0.25f
            overlay.alpha = 0f
            overlay.animate()
                .translationX(0f)
                .alpha(1f)
                .setDuration(210L)
                .setInterpolator(DecelerateInterpolator())
                .start()
        }
    }

    private fun refreshActiveCollectionContent() {
        val key = activeCollectionKey ?: return
        val tracks: List<NovaTrack>
        val title: String
        val subSuffix: String
        val fixedHeroRes: Int

        when (key) {
            "LIKED" -> {
                tracks = prefs.getLikedTracks()
                title = "Liked Songs"
                subSuffix = "Your favourite heart-saved tracks"
                fixedHeroRes = R.drawable.img_music_cover_default
            }
            "FAVOURITES" -> {
                tracks = prefs.getRecentTracks()
                title = "Favourites & Recent"
                subSuffix = "Recently played tracks"
                fixedHeroRes = R.drawable.img_mix_card_bg
            }
            "OFFLINE" -> {
                val map = LinkedHashMap<String, NovaTrack>()
                prefs.getRecentTracks().filter { NovaMusicEngine.isTrackCachedOffline(this, it) }.forEach { map[it.id] = it }
                localSongsCache.forEach { map[it.id] = it }
                tracks = map.values.toList()
                title = "Offline Ready Songs"
                subSuffix = "Saved MP3 & Local Phone Library"
                fixedHeroRes = R.drawable.img_weather_card_bg
            }
            "LOCAL" -> {
                tracks = localSongsCache
                title = "Phone Music Library"
                subSuffix = "Stored on your device"
                fixedHeroRes = R.drawable.img_hero_banner
            }
            else -> {
                val map = LinkedHashMap<String, NovaTrack>()
                prefs.getRecentTracks().forEach { map[it.id] = it }
                localSongsCache.forEach { map[it.id] = it }
                tracks = map.values.toList()
                title = "All Your Songs"
                subSuffix = "Local & Offline Library"
                fixedHeroRes = R.drawable.img_music_cover_default
            }
        }

        val customArtKey = when (key) {
            "LIKED" -> "liked_card_bg"
            "FAVOURITES" -> "fav_card_bg"
            "OFFLINE" -> "offline_card_bg"
            else -> null
        }
        val customArtUri = customArtKey?.let { customArtPrefs().getString(it, null) }
        activeCollectionTracks = tracks
        tvCollectionTitle?.text = title
        tvCollectionSubtitle?.text = "${tracks.size} Tracks • $subSuffix"
        ivCollectionHero?.let { loadArtSafe(it, customArtUri, fixedHeroRes, 760, 420) }
        collectionTracksContainer?.let { renderTrackRowsInto(it, tracks, limit = 100, holderMap = collectionRowHolders) }
    }

    private fun closeCollectionPage() {
        val overlay = collectionOverlay ?: return
        if (overlay.visibility != View.VISIBLE) return
        overlay.animate()
            .translationX(resources.displayMetrics.widthPixels * 0.25f)
            .alpha(0f)
            .setDuration(165L)
            .withEndAction {
                overlay.visibility = View.GONE
                activeCollectionKey = null
            }
            .start()
    }
    // ================= MINI-PLAYER & REDESIGNED FULL-SCREEN PLAYER =================

    @SuppressLint("ClickableViewAccessibility")
    private fun enhanceMiniPlayerBar() {
        clipViewRounded(ivMiniArt, 11)
        miniPlayerBar.background = GradientDrawable(
            GradientDrawable.Orientation.LEFT_RIGHT,
            intArrayOf(Color.parseColor("#EB171D2B"), Color.parseColor("#F210141F"))
        ).apply {
            cornerRadius = dp(20).toFloat()
            setStroke(dp(1), Color.parseColor("#3ABAE6FD"))
        }
        miniPlayerBar.elevation = dp(10).toFloat()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            miniPlayerBar.foreground = null
        }

        val playIdx = miniPlayerBar.indexOfChild(btnMiniPlayPause)
        if (playIdx > 0 && miniPlayerBar.findViewWithTag<View>("mini_expand_btn") == null) {
            val spinner = ProgressBar(this).apply {
                tag = "mini_loading_spinner"
                layoutParams = LinearLayout.LayoutParams(dp(22), dp(22)).apply { marginEnd = dp(6) }
                indeterminateTintList = ColorStateList.valueOf(Color.parseColor("#BAE6FD"))
                visibility = View.GONE
            }
            miniLoadingSpinner = spinner

            val btnExpand = FrameLayout(this).apply {
                tag = "mini_expand_btn"
                layoutParams = LinearLayout.LayoutParams(dp(30), dp(30)).apply { marginEnd = dp(4) }
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(Color.parseColor("#22BAE6FD"))
                }
                addView(ImageView(this@MainActivity).apply {
                    layoutParams = FrameLayout.LayoutParams(dp(16), dp(16), Gravity.CENTER)
                    setImageDrawable(VectorGlyphDrawable("chevron_up", Color.parseColor("#BAE6FD")))
                })
                setOnClickListener { openFullPlayerOverlay() }
            }
            val btnPrev = ImageView(this).apply {
                tag = "mini_prev_btn"
                setImageResource(android.R.drawable.ic_media_previous)
                setColorFilter(Color.WHITE)
                setPadding(dp(5), dp(5), dp(5), dp(5))
                layoutParams = LinearLayout.LayoutParams(dp(30), dp(30)).apply { marginEnd = dp(4) }
                setOnClickListener {
                    if (!NovaMusicEngine.isLoading) NovaMusicEngine.playPrevious(this@MainActivity)
                }
            }
            miniPlayerBar.addView(spinner, playIdx)
            miniPlayerBar.addView(btnExpand, playIdx + 1)
            miniPlayerBar.addView(btnPrev, playIdx + 2)
        }

        // Smooth Left OR Right Swipe-to-Dismiss on Floating Mini-Player!
        var downX = 0f
        var downY = 0f
        var downTime = 0L
        var isSwiping = false
        val touchSlop = android.view.ViewConfiguration.get(this).scaledTouchSlop

        miniPlayerBar.setOnTouchListener { v, ev ->
            when (ev.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    downX = ev.rawX
                    downY = ev.rawY
                    downTime = System.currentTimeMillis()
                    isSwiping = false
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = ev.rawX - downX
                    val dy = ev.rawY - downY
                    if (!isSwiping && kotlin.math.abs(dx) > touchSlop && kotlin.math.abs(dx) > kotlin.math.abs(dy) * 1.15f) {
                        isSwiping = true
                        v.parent?.requestDisallowInterceptTouchEvent(true)
                    }
                    if (isSwiping) {
                        v.translationX = dx
                        val w = v.width.coerceAtLeast(1).toFloat()
                        v.alpha = (1f - (kotlin.math.abs(dx) / (w * 0.85f))).coerceIn(0.16f, 1f)
                    }
                    true
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    val dx = ev.rawX - downX
                    val dt = (System.currentTimeMillis() - downTime).coerceAtLeast(1L)
                    if (isSwiping) {
                        isSwiping = false
                        val w = v.width.coerceAtLeast(dp(240)).toFloat()
                        val shouldDismiss = kotlin.math.abs(dx) > w * 0.28f || (kotlin.math.abs(dx) > dp(48) && dt < 230L)
                        if (shouldDismiss) {
                            v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                            val targetX = if (dx >= 0f) (w + dp(40)) else -(w + dp(40))
                            v.animate()
                                .translationX(targetX)
                                .alpha(0f)
                                .setDuration(180L)
                                .setInterpolator(DecelerateInterpolator())
                                .withEndAction {
                                    v.visibility = View.GONE
                                    v.translationX = 0f
                                    v.alpha = 1f
                                    NovaMusicEngine.stopAndRelease(this@MainActivity)
                                }
                                .start()
                        } else {
                            v.animate()
                                .translationX(0f)
                                .alpha(1f)
                                .setDuration(200L)
                                .setInterpolator(OvershootInterpolator(1.25f))
                                .start()
                        }
                    } else if (ev.actionMasked == MotionEvent.ACTION_UP) {
                        openFullPlayerOverlay()
                    }
                    true
                }
                else -> false
            }
        }
    }

    /**
     * Complete Redesign of Full-Screen Music Player (Solid Deep Midnight Canvas — ZERO bleed-through!)
     */
    private fun redesignFullPlayerOverlay() {
        fullPlayerOverlay.setBackgroundColor(Color.parseColor("#FF030815"))
        fullPlayerOverlay.isClickable = true
        fullPlayerOverlay.isFocusable = true

        fullPlayerCard.background = GradientDrawable(
            GradientDrawable.Orientation.TOP_BOTTOM,
            intArrayOf(
                Color.parseColor("#FF0D234A"),
                Color.parseColor("#FF061126"),
                Color.parseColor("#FF030814")
            )
        )

        findViewById<View>(R.id.btnFullPlayerClose)?.let { closeBtn ->
            closeBtn.background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.parseColor("#CC0A1C3A"))
                setStroke(dp(1), Color.parseColor("#8838BDF8"))
            }
            if (closeBtn is TextView) {
                closeBtn.text = "⌄"
                closeBtn.textSize = 20f
                closeBtn.setTextColor(Color.WHITE)
            }
            applyTactileSpring(closeBtn, 0.92f)
        }
        btnFullPlayerLike.background = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(Color.parseColor("#CC141B35"))
            setStroke(dp(1), Color.parseColor("#99F472B6"))
        }
        applyTactileSpring(btnFullPlayerLike, 0.90f)

        tvFullPlayerBadge.background = GradientDrawable().apply {
            cornerRadius = dp(14).toFloat()
            setColor(Color.parseColor("#2838BDF8"))
            setStroke(dp(1), Color.parseColor("#5538BDF8"))
        }
        tvFullPlayerBadge.setPadding(dp(12), dp(4), dp(12), dp(4))
        tvFullPlayerBadge.setTextColor(Color.parseColor("#7DD3FC"))

        (ivFullPlayerArt.parent as? View)?.let { artFrame ->
            artFrame.layoutParams = artFrame.layoutParams.apply {
                width = dp(272)
                height = dp(272)
            }
            artFrame.elevation = dp(12).toFloat()
            applyFlushRoundedCard(
                view = artFrame,
                cornerDp = 28,
                startColor = Color.parseColor("#DD38BDF8"),
                endColor = Color.parseColor("#EEFDE047"),
                strokeDp = 1.9f,
                zeroPadding = true
            )
        }

        val titleParent = tvFullPlayerArtist.parent as? LinearLayout
        if (titleParent != null) {
            if (titleParent.findViewWithTag<View>("full_taste_pill") == null) {
                val artistIdx = titleParent.indexOfChild(tvFullPlayerArtist)
                val tastePill = TextView(this).apply {
                    tag = "full_taste_pill"
                    text = NovaMusicEngine.getTasteSummaryLabel(this@MainActivity)
                    setTextColor(Color.parseColor("#BAE6FD"))
                    textSize = 10.5f
                    setTypeface(null, Typeface.BOLD)
                    gravity = Gravity.CENTER
                    maxLines = 1
                    ellipsize = TextUtils.TruncateAt.END
                    background = GradientDrawable().apply {
                        cornerRadius = dp(16).toFloat()
                        setColor(Color.parseColor("#2438BDF8"))
                        setStroke(dp(1), Color.parseColor("#4D38BDF8"))
                    }
                    setPadding(dp(12), dp(4), dp(12), dp(4))
                    layoutParams = LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT
                    ).apply {
                        gravity = Gravity.CENTER_HORIZONTAL
                        topMargin = dp(8)
                    }
                }
                titleParent.addView(tastePill, artistIdx + 1)
                tvFullTastePill = tastePill
            }

            if (titleParent.findViewWithTag<View>("full_loading_pill") == null) {
                val tasteIdx = titleParent.indexOfChild(tvFullTastePill ?: tvFullPlayerArtist)
                val pill = LinearLayout(this).apply {
                    tag = "full_loading_pill"
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER
                    visibility = View.GONE
                    background = GradientDrawable().apply {
                        cornerRadius = dp(16).toFloat()
                        setColor(Color.parseColor("#2638BDF8"))
                        setStroke(dp(1), Color.parseColor("#8838BDF8"))
                    }
                    setPadding(dp(12), dp(4), dp(14), dp(4))
                    layoutParams = LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT
                    ).apply {
                        gravity = Gravity.CENTER_HORIZONTAL
                        topMargin = dp(6)
                    }
                }
                pill.addView(ProgressBar(this).apply {
                    layoutParams = LinearLayout.LayoutParams(dp(14), dp(14)).apply { marginEnd = dp(6) }
                    indeterminateTintList = ColorStateList.valueOf(Color.parseColor("#38BDF8"))
                })
                pill.addView(TextView(this).apply {
                    text = "Buffering stream..."
                    setTextColor(Color.parseColor("#7DD3FC"))
                    textSize = 11f
                    setTypeface(null, Typeface.BOLD)
                })
                titleParent.addView(pill, tasteIdx + 1)
                fullLoadingPill = pill
            }
        }

        // Frosted obsidian glass dock behind main transport controls
        (btnFullPlayPause.parent as? View)?.let { transportRow ->
            transportRow.background = GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT,
                intArrayOf(Color.parseColor("#A8091B38"), Color.parseColor("#C4061228"), Color.parseColor("#A8091B38"))
            ).apply {
                cornerRadius = dp(32).toFloat()
                setStroke(dp(1), Color.parseColor("#4A38BDF8"))
            }
            transportRow.setPadding(dp(14), dp(10), dp(14), dp(10))
        }

        btnFullPlayPause.background = GradientDrawable(
            GradientDrawable.Orientation.TL_BR,
            intArrayOf(Color.parseColor("#38BDF8"), Color.parseColor("#2563EB"))
        ).apply {
            shape = GradientDrawable.OVAL
            setStroke(dp(2), Color.parseColor("#FDE047"))
        }
        btnFullPlayPause.elevation = dp(8).toFloat()
        btnFullPlayPause.setColorFilter(Color.WHITE)
        applyTactileSpring(btnFullPlayPause, 0.90f)

        findViewById<View>(R.id.btnFullPrev)?.let { prev ->
            prev.background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.parseColor("#CC0A1C3A"))
                setStroke(dp(1), Color.parseColor("#6638BDF8"))
            }
            applyTactileSpring(prev, 0.92f)
        }
        findViewById<View>(R.id.btnFullNext)?.let { nxt ->
            nxt.background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.parseColor("#CC0A1C3A"))
                setStroke(dp(1), Color.parseColor("#6638BDF8"))
            }
            applyTactileSpring(nxt, 0.92f)
        }

        val bottomRow = btnFullAutoNext.parent as? LinearLayout ?: return
        btnFullAutoNext.background = GradientDrawable().apply {
            cornerRadius = dp(20).toFloat()
            setColor(Color.parseColor("#CC0A1B36"))
            setStroke(dp(1), Color.parseColor("#8838BDF8"))
        }
        btnFullAutoNext.setPadding(dp(12), dp(8), dp(12), dp(8))
        applyTactileSpring(btnFullAutoNext, 0.94f)

        findViewById<TextView>(R.id.btnFullStopKill)?.apply {
            text = "Stop"
            background = GradientDrawable().apply {
                cornerRadius = dp(20).toFloat()
                setColor(Color.parseColor("#3B1219"))
                setStroke(dp(1), Color.parseColor("#88F87171"))
            }
            setTextColor(Color.parseColor("#FCA5A5"))
            setPadding(dp(12), dp(8), dp(12), dp(8))
            applyTactileSpring(this, 0.94f)
        }

        if (bottomRow.findViewWithTag<View>("full_download_btn") == null) {
            val dlBtn = LinearLayout(this).apply {
                tag = "full_download_btn"
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER
                background = GradientDrawable().apply {
                    cornerRadius = dp(20).toFloat()
                    setColor(Color.parseColor("#CC0D3B2E"))
                    setStroke(dp(1), Color.parseColor("#8822C55E"))
                }
                setPadding(dp(12), dp(8), dp(14), dp(8))
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                    marginStart = dp(8)
                }
                setOnClickListener {
                    val track = NovaMusicEngine.currentTrack ?: return@setOnClickListener
                    triggerDownloadToDevice(track)
                }
            }
            dlBtn.addView(makeVectorIcon("download", 14, Color.parseColor("#4ADE80")).apply {
                (layoutParams as LinearLayout.LayoutParams).marginEnd = dp(5)
            })
            dlBtn.addView(TextView(this).apply {
                text = "Save MP3"
                setTextColor(Color.parseColor("#4ADE80"))
                textSize = 11.5f
                setTypeface(null, Typeface.BOLD)
            })
            applyTactileSpring(dlBtn, 0.94f)
            bottomRow.addView(dlBtn)
            btnFullDownloadDevice = dlBtn
        }

        val playerParent = bottomRow.parent as? LinearLayout
        if (playerParent != null && playerParent.findViewWithTag<View>("full_pro_tools_row") == null) {
            val bottomIdx = playerParent.indexOfChild(bottomRow)
            val proRow = LinearLayout(this).apply {
                tag = "full_pro_tools_row"
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { topMargin = dp(10) }
            }

            val upNextBtn = TextView(this).apply {
                text = "Up Next"
                setTextColor(Color.parseColor("#7DD3FC"))
                textSize = 11f
                setTypeface(null, Typeface.BOLD)
                gravity = Gravity.CENTER
                background = GradientDrawable().apply {
                    cornerRadius = dp(20).toFloat()
                    setColor(Color.parseColor("#CC0A1B36"))
                    setStroke(dp(1), Color.parseColor("#6638BDF8"))
                }
                setPadding(dp(12), dp(8), dp(12), dp(8))
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { marginEnd = dp(6) }
                setOnClickListener { showUpNextQueueDialog() }
            }
            applyTactileSpring(upNextBtn, 0.94f)
            btnFullUpNext = upNextBtn

            val sleepBtn = TextView(this).apply {
                text = "Sleep: Off"
                setTextColor(Color.parseColor("#FDE047"))
                textSize = 11f
                setTypeface(null, Typeface.BOLD)
                gravity = Gravity.CENTER
                background = GradientDrawable().apply {
                    cornerRadius = dp(20).toFloat()
                    setColor(Color.parseColor("#26FBBF24"))
                    setStroke(dp(1), Color.parseColor("#66FBBF24"))
                }
                setPadding(dp(11), dp(8), dp(11), dp(8))
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { marginEnd = dp(6) }
                setOnClickListener { cycleSleepTimer() }
            }
            applyTactileSpring(sleepBtn, 0.94f)
            btnFullSleepTimer = sleepBtn

            val fxBtn = TextView(this).apply {
                text = "FX: Normal"
                setTextColor(Color.parseColor("#C084FC"))
                textSize = 11f
                setTypeface(null, Typeface.BOLD)
                gravity = Gravity.CENTER
                background = GradientDrawable().apply {
                    cornerRadius = dp(20).toFloat()
                    setColor(Color.parseColor("#29A855F7"))
                    setStroke(dp(1), Color.parseColor("#77C084FC"))
                }
                setPadding(dp(11), dp(8), dp(11), dp(8))
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { marginEnd = dp(6) }
                setOnClickListener {
                    val msg = NovaMusicEngine.cycleSoundPreset(this@MainActivity)
                    updateSleepTimerPill()
                    Toast.makeText(this@MainActivity, msg, Toast.LENGTH_SHORT).show()
                }
            }
            applyTactileSpring(fxBtn, 0.94f)
            btnFullSoundFx = fxBtn

            val dislikeBtn = TextView(this).apply {
                text = "Less"
                setTextColor(Color.parseColor("#FCA5A5"))
                textSize = 11f
                setTypeface(null, Typeface.BOLD)
                gravity = Gravity.CENTER
                background = GradientDrawable().apply {
                    cornerRadius = dp(20).toFloat()
                    setColor(Color.parseColor("#28EF4444"))
                    setStroke(dp(1), Color.parseColor("#66F87171"))
                }
                setPadding(dp(11), dp(8), dp(11), dp(8))
                setOnClickListener {
                    val cur = NovaMusicEngine.currentTrack
                    if (cur != null) {
                        NovaSpotifyTasteEngine.recordLessLikeThis(this@MainActivity, cur)
                    } else {
                        NovaMusicEngine.recordDislikeAndSkip(this@MainActivity)
                    }
                    Toast.makeText(this@MainActivity, "Hidden — skipping & tuning your Smart Taste!", Toast.LENGTH_SHORT).show()
                }
            }
            applyTactileSpring(dislikeBtn, 0.94f)

            proRow.addView(upNextBtn)
            proRow.addView(sleepBtn)
            proRow.addView(fxBtn)
            proRow.addView(dislikeBtn)
            playerParent.addView(proRow, bottomIdx + 1)
        }
    }

    private fun cycleSleepTimer() {
        val remMin = ((NovaMusicEngine.getSleepTimerRemainingMs() + 59_000L) / 60_000L).toInt()
        val nextMin = when {
            remMin <= 0 -> 15
            remMin <= 15 -> 30
            remMin <= 30 -> 45
            remMin <= 45 -> 60
            else -> 0
        }
        NovaMusicEngine.setSleepTimerMinutes(this, nextMin)
        updateSleepTimerPill()
        val msg = if (nextMin == 0) "Sleep Timer turned OFF" else "Sleep Timer set: Music pauses in $nextMin min"
        Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
    }

    private fun updateSleepTimerPill() {
        val btn = btnFullSleepTimer ?: return
        val remMs = NovaMusicEngine.getSleepTimerRemainingMs()
        if (remMs > 0L) {
            val mins = ((remMs + 59_000L) / 60_000L).toInt()
            btn.text = "⏱  Sleep: ${mins}m"
            btn.setTextColor(Color.parseColor("#030917"))
            btn.background = GradientDrawable().apply {
                cornerRadius = dp(18).toFloat()
                setColor(Color.parseColor("#FDE047"))
            }
        } else {
            btn.text = "⏱  Sleep: Off"
            btn.setTextColor(Color.parseColor("#FDE047"))
            btn.background = GradientDrawable().apply {
                cornerRadius = dp(18).toFloat()
                setColor(Color.parseColor("#26FBBF24"))
                setStroke(dp(1), Color.parseColor("#66FBBF24"))
            }
        }
        val upCount = NovaSpotifyTasteEngine.getManualQueue().size + NovaSpotifyTasteEngine.getSmartUpNextPreview().size
        btnFullUpNext?.text = if (upCount > 0) "Up Next ($upCount)" else "Up Next"
        btnFullSoundFx?.let { fx ->
            val fxLbl = NovaMusicEngine.getSoundPresetLabel()
            val fxActive = NovaMusicEngine.activeSoundPreset != NovaMusicEngine.FX_NORMAL
            fx.text = "FX: $fxLbl"
            fx.setTextColor(Color.parseColor(if (fxActive) "#030917" else "#C084FC"))
            fx.background = GradientDrawable().apply {
                cornerRadius = dp(18).toFloat()
                if (fxActive) {
                    setColor(Color.parseColor("#C084FC"))
                } else {
                    setColor(Color.parseColor("#29A855F7"))
                    setStroke(dp(1), Color.parseColor("#77C084FC"))
                }
            }
        }
    }

    private fun showUpNextQueueDialog() {
        ensureSpotifyMusicUi()?.let {
            it.showEditableQueueSheet()
            return
        }
        val manual = NovaSpotifyTasteEngine.getManualQueue()
        val smart = NovaSpotifyTasteEngine.getSmartUpNextPreview()
        val labels = mutableListOf<String>()
        manual.forEachIndexed { idx, t -> labels.add("[QUEUE #${idx + 1}] ${t.title} — ${t.artist}") }
        smart.take(10).forEach { t -> labels.add("[AUTO] ${t.title} — ${t.artist}") }
        if (labels.isEmpty()) {
            Toast.makeText(this, "Queue empty — tap '+Q' in Music to queue your next song!", Toast.LENGTH_SHORT).show()
            return
        }
        AlertDialog.Builder(this)
            .setTitle("Up Next Queue (${manual.size} Queued)")
            .setItems(labels.toTypedArray()) { _, which ->
                if (which < manual.size) {
                    val t = manual[which]
                    NovaSpotifyTasteEngine.removeFromManualQueue(which)
                    NovaSpotifyTasteEngine.playTrackWithSmartQueue(this, t)
                } else {
                    smart.getOrNull(which - manual.size)?.let { NovaSpotifyTasteEngine.playTrackWithSmartQueue(this, it) }
                }
            }
            .setNeutralButton("Clear Queue") { _, _ ->
                NovaSpotifyTasteEngine.clearManualQueue()
                Toast.makeText(this, "Queue cleared", Toast.LENGTH_SHORT).show()
            }
            .setNegativeButton("Close", null)
            .show()
    }

    private fun triggerDownloadToDevice(track: NovaTrack) {
        if (track.isLocal) {
            Toast.makeText(this, "This song is already on your phone storage", Toast.LENGTH_SHORT).show()
            return
        }
        val (allowedDl, quotaMsg) = NovaPremiumSystem.canDownloadSongNow(this)
        if (!allowedDl) {
            NovaPremiumSystem.showUpgradePromptDialog(
                activity = this,
                featureTitle = "Save to Device (MP3)",
                reason = quotaMsg,
                recommendedTier = NovaPremiumSystem.TIER_LITE
            ) {
                NovaPremiumSystem.openPremiumPlansDialog(
                    activity = this,
                    onUpdated = { syncCloudAuthUiState() },
                    onOpenAdminGrant = if (NovaPremiumSystem.isAdminUser()) ({ openAdminPremiumManager() }) else null
                )
            }
            return
        }
        Toast.makeText(this, "Saving \"${track.title}\" ($quotaMsg)...", Toast.LENGTH_SHORT).show()
        NovaSpotifyTasteEngine.saveTrackArtworkLocally(this, track)
        NovaMusicEngine.downloadTrackToDevice(this, track) { ok, msg ->
            if (ok) {
                NovaPremiumSystem.recordSongDownload(this)
                NovaSpotifyTasteEngine.embedArtIntoDownloadedMp3IfSafe(this, track)
                if (hasAudioPermission()) {
                    mainHandler.postDelayed({ loadLocalSongsIntoUnifiedList(forceShow = false) }, 650L)
                }
                Toast.makeText(this, "$msg  •  ${NovaPremiumSystem.getWeeklyDownloadStatusText(this)}", Toast.LENGTH_LONG).show()
            } else {
                Toast.makeText(this, msg, Toast.LENGTH_LONG).show()
            }
        }
    }
    private fun applyTopSafeSpacing() {
        val musicBaseTop = musicRootLinear.paddingTop
        val pdfBaseTop = pdfRootLinear?.paddingTop ?: dp(14)
        val colBaseTop = collectionRootLinear?.paddingTop ?: dp(16)
        val sideBaseTop = sidebarPanel.paddingTop
        val fullBaseTop = fullPlayerCard.paddingTop

        ViewCompat.setOnApplyWindowInsetsListener(topBarNormal) { _, insets ->
            val st = insets.getInsets(WindowInsetsCompat.Type.statusBars()).top
            if (st > 0) {
                cachedStatusBarTop = st
                topBarNormal.setPadding(topBarNormal.paddingLeft, dp(8) + st, topBarNormal.paddingRight, dp(12))
                val contentSafeTop = dp(78) + st
                findViewById<View>(R.id.homeContentLinear)?.let {
                    it.setPadding(it.paddingLeft, contentSafeTop, it.paddingRight, it.paddingBottom)
                }
                findViewById<View>(R.id.widgetsContentLinear)?.let {
                    it.setPadding(it.paddingLeft, contentSafeTop, it.paddingRight, it.paddingBottom)
                }
                findViewById<View>(R.id.settingsContentLinear)?.let {
                    it.setPadding(it.paddingLeft, contentSafeTop, it.paddingRight, it.paddingBottom)
                }
                (tabPyq?.getChildAt(0))?.let {
                    it.setPadding(it.paddingLeft, contentSafeTop, it.paddingRight, dp(112))
                }
                musicRootLinear.setPadding(musicRootLinear.paddingLeft, musicBaseTop + st, musicRootLinear.paddingRight, musicRootLinear.paddingBottom)
                pdfRootLinear?.setPadding(
                    pdfRootLinear!!.paddingLeft,
                    pdfBaseTop + st,
                    pdfRootLinear!!.paddingRight,
                    pdfRootLinear!!.paddingBottom
                )
                collectionRootLinear?.setPadding(
                    collectionRootLinear!!.paddingLeft,
                    colBaseTop + st,
                    collectionRootLinear!!.paddingRight,
                    collectionRootLinear!!.paddingBottom
                )
                sidebarPanel.setPadding(sidebarPanel.paddingLeft, sideBaseTop + st, sidebarPanel.paddingRight, sidebarPanel.paddingBottom)
                fullPlayerCard.setPadding(fullPlayerCard.paddingLeft, fullBaseTop + st, fullPlayerCard.paddingRight, fullPlayerCard.paddingBottom)
            }
            insets
        }
    }

    private fun fixNeonSwitchTints() {
        val switches = listOf(
            switchSmartGlow, switchAutoShrink, switchGhostMode,
            switchNightShield, switchShowAnime, switchShowTime,
            switchKeepAwake, switchAutoBoot
        )
        for (sw in switches) {
            sw.trackTintList = null
            sw.thumbTintList = null
        }
    }

    // ================= FIXED SETTINGS PERMISSIONS + STUDY PREFS (ZERO BLANK SPACE) =================

    private fun openOverlayPermission() {
        try {
            startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
        } catch (_: Exception) {
        }
    }

    private fun requestLocationPermission() {
        locationLauncher.launch(
            arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
        )
    }

    private fun openNotificationListenerPermission() {
        try {
            startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
        } catch (_: Exception) {
        }
    }

    private fun requestAudioPermission() {
        val perm = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            Manifest.permission.READ_MEDIA_AUDIO
        } else {
            Manifest.permission.READ_EXTERNAL_STORAGE
        }
        audioPermLauncher.launch(perm)
    }

    private fun viewContainsAny(root: View, targets: Set<View>): Boolean {
        if (targets.contains(root)) return true
        if (root is ViewGroup) {
            for (i in 0 until root.childCount) {
                if (viewContainsAny(root.getChildAt(i), targets)) return true
            }
        }
        return false
    }

    private fun triggerTestExamAlert(subject: String = "Physics Paper 1 (Test Alert)") {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            requestNotificationPermissionIfNeeded()
            Toast.makeText(this, "Allow Notification permission first, then tap Test 24H again!", Toast.LENGTH_LONG).show()
            return
        }
        ExamReminderManager.triggerTest24hNotification(this, subject = subject, hoursFromNow = 24L)
        Toast.makeText(this, "24H Live Exam Countdown pinned in notifications! Close via '✕ Dismiss'.", Toast.LENGTH_LONG).show()
    }

    /**
     * Flagship Calendar-Tile Exam Date-Sheet Card on Home Tab:
     * Zero 'Test' clutter, sleek calendar date blocks, NEXT paper highlight, clean Date/Time & Live Timer badge
     */
    private fun resolveSubjectPastelPalette(subject: String): Triple<Int, Int, String> {
        val s = subject.lowercase(Locale.ENGLISH)
        return when {
            s.contains("hindi") -> Triple(Color.parseColor("#FDE68A"), Color.parseColor("#24FDE68A"), "Nibandh, Sahityik Parichay aur vyakaran ko crisp revise karo — saaf handwriting se 90+ pakka!")
            s.contains("math") -> Triple(Color.parseColor("#BAE6FD"), Color.parseColor("#24BAE6FD"), "Saare formulas, integration tricks aur NCERT important derivations ek baar aankhon se nikal lo!")
            s.contains("phys") -> Triple(Color.parseColor("#A7F3D0"), Color.parseColor("#24A7F3D0"), "Derivations, ray optics diagrams aur SI units par pakad rakho — numericals me formula box zaroor banana!")
            s.contains("chem") -> Triple(Color.parseColor("#FBCFE8"), Color.parseColor("#24FBCFE8"), "Named reactions, organic conversions aur d/f-block trends revise karo — equations balanced likhna!")
            s.contains("eng") -> Triple(Color.parseColor("#DDD6FE"), Color.parseColor("#24DDD6FE"), "Grammar rules, unseen passage keywords aur central ideas ko sharp rakho — presentation full marks dilayegi!")
            s.contains("bio") -> Triple(Color.parseColor("#BBF7D0"), Color.parseColor("#24BBF7D0"), "Clean labelled diagrams aur NCERT keywords hi Biology me topper banate hain!")
            else -> Triple(Color.parseColor("#C7D2FE"), Color.parseColor("#24C7D2FE"), "Calm mind, smart revision aur time management — har question confident hokar solve karo!")
        }
    }

    /**
     * Brand-New Bottom-Sliding Frosted Glass Exam Detail & Live Ticking Countdown Sheet!
     * - Upcoming / Live Paper: Live 1-sec ticking DD:HH:MM:SS flip-boxes + subject-tailored prep tagline + 24H alert button
     * - Completed (Done) Paper: Soft-mint celebration banner + anti-stress tagline + 1-tap jump to Next Upcoming Paper!
     */
    /**
     * Reusable Physical Draggable Top Handle (----) for Bottom Sheets:
     * Grab & drag UP to expand (when expandable=true) or DOWN to smoothly slide & dismiss!
     */
    @SuppressLint("ClickableViewAccessibility")
    private fun createDraggableSheetHandle(
        sheet: ViewGroup,
        dlg: Dialog,
        expandable: Boolean = false,
        normalHeightPx: Int = 0
    ): FrameLayout {
        val screenH = resources.displayMetrics.heightPixels
        val minPeekH = (screenH * 0.56f).toInt()
        val maxExpandH = (screenH * 0.95f).toInt()
        val baseH = if (normalHeightPx > 0) normalHeightPx else (screenH * 0.86f).toInt()

        val pill = View(this).apply {
            layoutParams = FrameLayout.LayoutParams(dp(46), dp(4), Gravity.CENTER)
            background = GradientDrawable().apply {
                cornerRadius = dp(3).toFloat()
                setColor(Color.parseColor("#66FFFFFF"))
            }
        }
        val touchZone = FrameLayout(this).apply {
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(28)).apply {
                bottomMargin = dp(6)
            }
            isClickable = true
            isFocusable = true
            addView(pill)
        }

        var startRawY = 0f
        var startH = baseH
        var downMs = 0L

        touchZone.setOnTouchListener { v, ev ->
            when (ev.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    startRawY = ev.rawY
                    startH = dlg.window?.attributes?.height?.takeIf { it > 0 } ?: sheet.height.coerceAtLeast(baseH)
                    downMs = System.currentTimeMillis()
                    v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                    pill.animate().scaleX(1.26f).setDuration(100L).start()
                    (pill.background as? GradientDrawable)?.setColor(Color.parseColor("#BAE6FD"))
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dy = ev.rawY - startRawY
                    if (expandable && dy < 0f) {
                        sheet.translationY = 0f
                        val newH = (startH - dy.toInt()).coerceIn(minPeekH, maxExpandH)
                        dlg.window?.setLayout(WindowManager.LayoutParams.MATCH_PARENT, newH)
                        sheet.layoutParams = sheet.layoutParams?.apply { height = newH }
                    } else if (dy < 0f) {
                        // Smooth elastic rubber-band inside top headroom (never clips rounded corners!)
                        sheet.translationY = (dy * 0.14f).coerceAtLeast(-dp(18).toFloat())
                    } else {
                        sheet.translationY = dy
                    }
                    true
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    pill.animate().scaleX(1f).setDuration(140L).start()
                    (pill.background as? GradientDrawable)?.setColor(Color.parseColor("#66FFFFFF"))
                    val totalDy = ev.rawY - startRawY
                    val dt = (System.currentTimeMillis() - downMs).coerceAtLeast(1L)
                    val fastDown = totalDy > dp(56) && dt < 240L
                    val fastUp = expandable && totalDy < -dp(56) && dt < 240L

                    if (sheet.translationY > dp(95) || fastDown) {
                        sheet.animate()
                            .translationY(sheet.height.toFloat().coerceAtLeast(dp(300).toFloat()))
                            .alpha(0f)
                            .setDuration(170L)
                            .setInterpolator(DecelerateInterpolator())
                            .withEndAction { dlg.dismiss() }
                            .start()
                    } else {
                        sheet.animate()
                            .translationY(0f)
                            .setDuration(195L)
                            .setInterpolator(OvershootInterpolator(1.1f))
                            .start()
                        if (expandable) {
                            val curH = dlg.window?.attributes?.height?.takeIf { it > 0 } ?: baseH
                            val targetH = when {
                                fastUp -> maxExpandH
                                curH >= (baseH + maxExpandH) / 2 -> maxExpandH
                                else -> baseH
                            }
                            if (curH != targetH) {
                                ValueAnimator.ofInt(curH, targetH).apply {
                                    duration = 195L
                                    interpolator = DecelerateInterpolator()
                                    addUpdateListener { anim ->
                                        val h = anim.animatedValue as Int
                                        dlg.window?.setLayout(WindowManager.LayoutParams.MATCH_PARENT, h)
                                        sheet.layoutParams = sheet.layoutParams?.apply { height = h }
                                    }
                                    start()
                                }
                            }
                        }
                    }
                    true
                }
                else -> false
            }
        }
        return touchZone
    }

    @SuppressLint("SetTextI18n")
    private fun showExamDetailBottomSheet(item: ExamSheetItem, allItems: List<ExamSheetItem>) {
        val dlg = Dialog(this)
        dlg.requestWindowFeature(Window.FEATURE_NO_TITLE)

        val (pastelAccent, pastelSoftFill, subjectTip) = resolveSubjectPastelPalette(item.subject)
        val subCol = Color.parseColor("#9DA8BF")
        val nowInit = System.currentTimeMillis()
        val isCompleted = item.dateMillis <= nowInit
        val fullDateFmt = SimpleDateFormat("EEEE, d MMM yyyy • h:mm a", Locale.ENGLISH)

        val sheet = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                intArrayOf(Color.parseColor("#FC171E2E"), Color.parseColor("#FE0C0F18"))
            ).apply {
                val r = dp(28).toFloat()
                cornerRadii = floatArrayOf(r, r, r, r, 0f, 0f, 0f, 0f)
                setStroke(dp(1), Color.argb(120, Color.red(pastelAccent), Color.green(pastelAccent), Color.blue(pastelAccent)))
            }
            setPadding(dp(18), dp(10), dp(18), dp(22))
            layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        }

        // Interactive Draggable Top Handle (----)
        sheet.addView(createDraggableSheetHandle(sheet, dlg, expandable = false))

        // Header Row: Status Tag + Close Circle
        val topRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        }
        val statusTag = TextView(this).apply {
            val diff0 = item.dateMillis - nowInit
            text = when {
                isCompleted -> "✓  PAPER COMPLETED"
                diff0 in 1L..(24L * 3_600_000L) -> "●  EXAM DAY LIVE"
                else -> "✦  UPCOMING PAPER"
            }
            setTextColor(if (isCompleted) Color.parseColor("#065F46") else Color.parseColor("#090D16"))
            textSize = 9.8f; setTypeface(null, Typeface.BOLD); letterSpacing = 0.09f
            background = GradientDrawable().apply {
                cornerRadius = dp(12).toFloat()
                setColor(if (isCompleted) Color.parseColor("#A7F3D0") else pastelAccent)
            }
            setPadding(dp(11), dp(5), dp(11), dp(5))
        }
        val spacer = View(this).apply { layoutParams = LinearLayout.LayoutParams(0, dp(1), 1f) }
        val btnCloseX = FrameLayout(this).apply {
            layoutParams = LinearLayout.LayoutParams(dp(34), dp(34))
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL; setColor(Color.parseColor("#1DFFFFFF")); setStroke(dp(1), Color.parseColor("#2AFFFFFF"))
            }
            addView(ImageView(this@MainActivity).apply {
                layoutParams = FrameLayout.LayoutParams(dp(15), dp(15), Gravity.CENTER)
                setImageDrawable(VectorGlyphDrawable("close", Color.WHITE, 2.2f))
            })
            setOnClickListener { dlg.dismiss() }
        }
        applyTactileSpring(btnCloseX, 0.88f)
        topRow.addView(statusTag); topRow.addView(spacer); topRow.addView(btnCloseX)
        sheet.addView(topRow)

        // Big Subject Title & Schedule Date
        sheet.addView(TextView(this).apply {
            text = item.subject
            setTextColor(Color.WHITE); textSize = 25f; setTypeface(null, Typeface.BOLD)
            setPadding(0, dp(12), 0, dp(2))
        })
        sheet.addView(TextView(this).apply {
            text = fullDateFmt.format(Date(item.dateMillis))
            setTextColor(pastelAccent); textSize = 12.2f; setTypeface(null, Typeface.BOLD)
            setPadding(0, 0, 0, dp(16))
        })

        var tickerRunnable: Runnable? = null

        if (isCompleted) {
            // --- COMPLETED PAPER STATE (Calm Celebration + Elapsed Info + Next Exam Jump!) ---
            val elapsedMs = (nowInit - item.dateMillis).coerceAtLeast(0L)
            val elapsedDays = elapsedMs / (24L * 3_600_000L)
            val elapsedHours = (elapsedMs % (24L * 3_600_000L)) / 3_600_000L
            val elapsedLabel = when {
                elapsedDays >= 1L -> "Finished $elapsedDays ${if (elapsedDays == 1L) "day" else "days"} ago"
                elapsedHours >= 1L -> "Finished $elapsedHours ${if (elapsedHours == 1L) "hour" else "hours"} ago"
                else -> "Just wrapped up!"
            }

            val doneHero = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                background = GradientDrawable(
                    GradientDrawable.Orientation.TL_BR,
                    intArrayOf(Color.parseColor("#26A7F3D0"), Color.parseColor("#121622"))
                ).apply {
                    cornerRadius = dp(20).toFloat()
                    setStroke(dp(1), Color.parseColor("#55A7F3D0"))
                }
                setPadding(dp(16), dp(16), dp(16), dp(16))
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                    bottomMargin = dp(14)
                }
            }
            doneHero.addView(TextView(this).apply {
                text = "Mission Accomplished  •  $elapsedLabel"
                setTextColor(Color.parseColor("#A7F3D0")); textSize = 13f; setTypeface(null, Typeface.BOLD)
            })
            doneHero.addView(TextView(this).apply {
                text = "Ye paper done ho chuka hai! Ab pichhle paper ka tension zero rakho — jo likh aaye best tha. Apni poori energy aur confidence agle paper par lagao!"
                setTextColor(Color.parseColor("#E2E8F0")); textSize = 12.5f
                setLineSpacing(dp(3).toFloat(), 1.15f)
                setPadding(0, dp(8), 0, 0)
            })
            sheet.addView(doneHero)

            val nextPaper = allItems.filter { it.dateMillis > nowInit }.minByOrNull { it.dateMillis }
            if (nextPaper != null) {
                val btnNext = TextView(this).apply {
                    text = "Open Next Paper: ${nextPaper.subject}  ›"
                    setTextColor(Color.parseColor("#090D16")); textSize = 13f; setTypeface(null, Typeface.BOLD); gravity = Gravity.CENTER
                    background = GradientDrawable(
                        GradientDrawable.Orientation.LEFT_RIGHT,
                        intArrayOf(Color.parseColor("#E0F2FE"), Color.parseColor("#BAE6FD"))
                    ).apply { cornerRadius = dp(16).toFloat() }
                    setPadding(dp(16), dp(13), dp(16), dp(13))
                    layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
                    setOnClickListener {
                        dlg.dismiss()
                        showExamDetailBottomSheet(nextPaper, allItems)
                    }
                }
                applyTactileSpring(btnNext, 0.95f)
                sheet.addView(btnNext)
            }
        } else {
            // --- LIVE TICKING COUNTDOWN STATE (4 Frosted Flip Boxes + Smart Tagline!) ---
            val flipRow = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                    bottomMargin = dp(14)
                }
            }
            fun makeFlipUnit(lbl: String, addGap: Boolean): Pair<LinearLayout, TextView> {
                val box = LinearLayout(this).apply {
                    orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER
                    clipChildren = true
                    clipToPadding = true
                    background = GradientDrawable(
                        GradientDrawable.Orientation.TOP_BOTTOM,
                        intArrayOf(pastelSoftFill, Color.parseColor("#E6141926"))
                    ).apply {
                        cornerRadius = dp(18).toFloat()
                        setStroke(dp(1), Color.argb(95, Color.red(pastelAccent), Color.green(pastelAccent), Color.blue(pastelAccent)))
                    }
                    setPadding(dp(6), dp(14), dp(6), dp(12))
                    layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                        if (addGap) marginEnd = dp(8)
                    }
                }
                val tvNum = TextView(this).apply {
                    text = "00"; setTextColor(Color.WHITE); textSize = 27f; setTypeface(null, Typeface.BOLD)
                    includeFontPadding = false
                    gravity = Gravity.CENTER
                    textAlignment = View.TEXT_ALIGNMENT_CENTER
                    layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
                }
                val tvLbl = TextView(this).apply {
                    text = lbl; setTextColor(pastelAccent); textSize = 9.2f; setTypeface(null, Typeface.BOLD); letterSpacing = 0.10f
                    gravity = Gravity.CENTER
                    textAlignment = View.TEXT_ALIGNMENT_CENTER
                    layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
                    setPadding(0, dp(4), 0, 0)
                }
                box.addView(tvNum); box.addView(tvLbl)
                return box to tvNum
            }

            val (bD, tvD) = makeFlipUnit("DAYS", true)
            val (bH, tvH) = makeFlipUnit("HOURS", true)
            val (bM, tvM) = makeFlipUnit("MINS", true)
            val (bS, tvS) = makeFlipUnit("SECS", false)
            flipRow.addView(bD); flipRow.addView(bH); flipRow.addView(bM); flipRow.addView(bS)
            sheet.addView(flipRow)

            // Subject-Specific Strategy & Motivational Tagline Glass Card
            val tipCard = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                background = GradientDrawable().apply {
                    cornerRadius = dp(18).toFloat()
                    setColor(Color.parseColor("#16FFFFFF"))
                    setStroke(dp(1), Color.parseColor("#24FFFFFF"))
                }
                setPadding(dp(15), dp(13), dp(15), dp(13))
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                    bottomMargin = dp(14)
                }
            }
            tipCard.addView(TextView(this).apply {
                text = "✦  EXAM FOCUS TAGLINE"
                setTextColor(pastelAccent); textSize = 9.8f; setTypeface(null, Typeface.BOLD); letterSpacing = 0.11f
            })
            tipCard.addView(TextView(this).apply {
                text = subjectTip
                setTextColor(Color.parseColor("#E2E8F0")); textSize = 12.6f
                setLineSpacing(dp(3).toFloat(), 1.15f)
                setPadding(0, dp(6), 0, 0)
            })
            sheet.addView(tipCard)

            // Action Buttons Row
            val actRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
            val btnPinNotif = TextView(this).apply {
                text = "Pin Live Alert"
                setTextColor(Color.parseColor("#090D16")); textSize = 12.8f; setTypeface(null, Typeface.BOLD); gravity = Gravity.CENTER
                background = GradientDrawable().apply {
                    cornerRadius = dp(15).toFloat(); setColor(pastelAccent)
                }
                setPadding(dp(14), dp(12), dp(14), dp(12))
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.3f).apply { marginEnd = dp(8) }
                setOnClickListener {
                    val hrsRem = ((item.dateMillis - System.currentTimeMillis()) / 3_600_000L).coerceIn(1L, 24L)
                    ExamReminderManager.triggerTest24hNotification(this@MainActivity, subject = item.subject, hoursFromNow = hrsRem)
                    Toast.makeText(this@MainActivity, "Live alert pinned for ${item.subject}!", Toast.LENGTH_SHORT).show()
                }
            }
            val btnOk = TextView(this).apply {
                text = "Got it"
                setTextColor(Color.WHITE); textSize = 12.5f; setTypeface(null, Typeface.BOLD); gravity = Gravity.CENTER
                background = GradientDrawable().apply {
                    cornerRadius = dp(15).toFloat(); setColor(Color.parseColor("#1DFFFFFF")); setStroke(dp(1), Color.parseColor("#2AFFFFFF"))
                }
                setPadding(dp(12), dp(12), dp(12), dp(12))
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                setOnClickListener { dlg.dismiss() }
            }
            applyTactileSpring(btnPinNotif, 0.94f); applyTactileSpring(btnOk, 0.94f)
            actRow.addView(btnPinNotif); actRow.addView(btnOk)
            sheet.addView(actRow)

            // Live 1-Second Ticker
            val tick = object : Runnable {
                override fun run() {
                    if (!dlg.isShowing || isFinishing || isDestroyed) return
                    val rem = (item.dateMillis - System.currentTimeMillis()).coerceAtLeast(0L)
                    val d = rem / (24L * 3_600_000L)
                    val h = (rem % (24L * 3_600_000L)) / 3_600_000L
                    val m = (rem % 3_600_000L) / 60_000L
                    val s = (rem % 60_000L) / 1000L
                    NovaMotionEngine.updateRollingText(tvD, String.format(Locale.ENGLISH, "%02d", d))
                    NovaMotionEngine.updateRollingText(tvH, String.format(Locale.ENGLISH, "%02d", h))
                    NovaMotionEngine.updateRollingText(tvM, String.format(Locale.ENGLISH, "%02d", m))
                    NovaMotionEngine.updateRollingText(tvS, String.format(Locale.ENGLISH, "%02d", s))
                    if (rem > 0L) mainHandler.postDelayed(this, 1000L)
                }
            }
            tickerRunnable = tick
            mainHandler.post(tick)
        }

        dlg.setOnDismissListener {
            tickerRunnable?.let { mainHandler.removeCallbacks(it) }
        }
        // Transparent top headroom wrapper so pulling sheet upward NEVER cuts off top rounded corners!
        val dialogWrapper = FrameLayout(this).apply {
            layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            setPadding(0, dp(34), 0, 0)
            clipChildren = false
            clipToPadding = false
            addView(sheet)
        }
        dlg.setContentView(dialogWrapper)
        dlg.window?.apply {
            setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
            setGravity(Gravity.BOTTOM)
            setLayout(WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.WRAP_CONTENT)
            setDimAmount(0.68f)
        }
        dlg.show()

        sheet.translationY = dp(240).toFloat()
        sheet.alpha = 0f
        sheet.animate().translationY(0f).alpha(1f).setDuration(220L).setInterpolator(DecelerateInterpolator()).start()
    }

    // ================= EXAM SCHEDULE NAME + PAST SCHEDULES (EXAM ARCHIVE) + CLOUD SYNC =================

    private fun examMetaPrefs() = getSharedPreferences("novapulse_exam_archive_v1", Context.MODE_PRIVATE)

    private fun getActiveExamScheduleName(): String {
        return examMetaPrefs().getString("active_schedule_name", "1st Pre-Board Exam")?.trim()
            ?.takeIf { it.isNotBlank() } ?: "1st Pre-Board Exam"
    }

    private fun setActiveExamScheduleNameLocal(name: String) {
        val clean = name.trim().ifBlank { "1st Pre-Board Exam" }
        examMetaPrefs().edit().putString("active_schedule_name", clean).apply()
    }

    private fun loadArchivedExamSchedules(): MutableList<ArchivedExamSchedule> {
        val raw = examMetaPrefs().getString("archived_schedules_json", "[]") ?: "[]"
        val out = mutableListOf<ArchivedExamSchedule>()
        try {
            val arr = JSONArray(raw)
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val id = o.optString("id", "arch_$i")
                val nm = o.optString("name", "Past Exam Schedule")
                val savedAt = o.optLong("savedAt", 0L)
                val itemsArr = o.optJSONArray("items")
                val items = mutableListOf<ExamSheetItem>()
                if (itemsArr != null) {
                    for (j in 0 until itemsArr.length()) {
                        val io = itemsArr.optJSONObject(j) ?: continue
                        val sub = io.optString("subject", "")
                        if (sub.isBlank()) continue
                        items.add(
                            ExamSheetItem(
                                id = io.optInt("id", j + 1),
                                subject = sub,
                                dateMillis = io.optLong("dateMillis", 0L),
                                timeText = io.optString("timeText", ""),
                                note = io.optString("note", ""),
                                remindBeforeMinutes = 60
                            )
                        )
                    }
                }
                if (items.isNotEmpty()) out.add(ArchivedExamSchedule(id, nm, savedAt, items.sortedBy { it.dateMillis }))
            }
        } catch (_: Throwable) {}
        return out
    }

    private fun saveArchivedExamSchedulesLocal(list: List<ArchivedExamSchedule>) {
        val arr = JSONArray()
        for (sc in list.take(20)) {
            val itemsArr = JSONArray()
            for (it in sc.items) {
                itemsArr.put(
                    JSONObject().apply {
                        put("id", it.id)
                        put("subject", it.subject)
                        put("dateMillis", it.dateMillis)
                        put("timeText", it.timeText)
                        put("note", it.note)
                    }
                )
            }
            arr.put(
                JSONObject().apply {
                    put("id", sc.id)
                    put("name", sc.name)
                    put("savedAt", sc.savedAt)
                    put("items", itemsArr)
                }
            )
        }
        examMetaPrefs().edit().putString("archived_schedules_json", arr.toString()).apply()
    }

    private fun pushExamMetaToCloudAsync() {
        val activeName = getActiveExamScheduleName()
        val archJson = examMetaPrefs().getString("archived_schedules_json", "[]") ?: "[]"
        bgUiExecutor.execute {
            try {
                val db = Class.forName("com.google.firebase.database.FirebaseDatabase").getMethod("getInstance").invoke(null)
                val ref = db.javaClass.getMethod("getReference", String::class.java).invoke(db, "novapulse_exam_meta")
                val payload = hashMapOf<String, Any>(
                    "activeScheduleName" to activeName,
                    "archivedSchedulesJson" to archJson,
                    "updatedAt" to System.currentTimeMillis()
                )
                ref.javaClass.getMethod("setValue", Any::class.java).invoke(ref, payload)
            } catch (_: Throwable) {}
        }
    }

    private fun attachExamMetaCloudSyncIfNeeded() {
        if (examMetaCloudListenerAttached) return
        examMetaCloudListenerAttached = true
        bgUiExecutor.execute {
            try {
                val db = Class.forName("com.google.firebase.database.FirebaseDatabase").getMethod("getInstance").invoke(null)
                val ref = db.javaClass.getMethod("getReference", String::class.java).invoke(db, "novapulse_exam_meta")
                val listenerCls = Class.forName("com.google.firebase.database.ValueEventListener")
                val proxy = java.lang.reflect.Proxy.newProxyInstance(
                    listenerCls.classLoader,
                    arrayOf(listenerCls)
                ) { _, method, args ->
                    if (method.name == "onDataChange" && args != null && args.isNotEmpty()) {
                        try {
                            val map = args[0].javaClass.getMethod("getValue").invoke(args[0]) as? Map<*, *>
                            if (map != null) {
                                val remoteName = map["activeScheduleName"]?.toString()?.trim().orEmpty()
                                val remoteArch = map["archivedSchedulesJson"]?.toString()?.trim().orEmpty()
                                val ed = examMetaPrefs().edit()
                                if (remoteName.isNotBlank()) ed.putString("active_schedule_name", remoteName)
                                if (remoteArch.startsWith("[")) ed.putString("archived_schedules_json", remoteArch)
                                ed.apply()
                                runOnUiThread {
                                    if (uiInitialized && !isFinishing && !isDestroyed) {
                                        renderHomeExamSheetList(force = true)
                                    }
                                }
                            }
                        } catch (_: Throwable) {}
                    }
                    null
                }
                ref.javaClass.getMethod("addValueEventListener", listenerCls).invoke(ref, proxy)
            } catch (_: Throwable) {
                examMetaCloudListenerAttached = false
            }
        }
    }

    private fun archiveScheduleSnapshot(
        scheduleName: String,
        items: List<ExamSheetItem>,
        clearCurrentActive: Boolean,
        nextActiveName: String? = null
    ) {
        if (items.isEmpty()) return
        val sig = items.sortedBy { it.dateMillis }.joinToString("|") { "${it.subject}:${it.dateMillis}" }
        val existing = loadArchivedExamSchedules()
        val alreadyExists = existing.any { arch ->
            arch.items.sortedBy { it.dateMillis }.joinToString("|") { "${it.subject}:${it.dateMillis}" } == sig
        }
        if (!alreadyExists) {
            existing.add(
                0,
                ArchivedExamSchedule(
                    id = "arch_${System.currentTimeMillis()}",
                    name = scheduleName.trim().ifBlank { "Past Exam Schedule" },
                    savedAt = System.currentTimeMillis(),
                    items = items.sortedBy { it.dateMillis }
                )
            )
            saveArchivedExamSchedulesLocal(existing)
        }
        if (clearCurrentActive) {
            for (it in items) {
                try { ExamReminderManager.cancelExamReminder(this, it.id) } catch (_: Throwable) {}
                if (NovaCloudHub.isCurrentUserAdmin()) {
                    try { NovaCloudHub.removeGlobalExamDate(it) { _, _ -> } } catch (_: Throwable) {}
                }
            }
            prefs.saveExamSheetList(emptyList())
        }
        if (!nextActiveName.isNullOrBlank()) {
            setActiveExamScheduleNameLocal(nextActiveName)
        }
        if (NovaCloudHub.isCurrentUserAdmin()) {
            pushExamMetaToCloudAsync()
        }
        renderHomeExamSheetList(force = true)
    }

    private fun showRenameActiveScheduleDialog(onSaved: (() -> Unit)? = null) {
        val et = EditText(this).apply {
            hint = "e.g. 1st Pre-Board Exam, 2nd Pre-Board, UP Board Final"
            setText(getActiveExamScheduleName())
            setSingleLine(true)
        }
        val wrap = LinearLayout(this).apply {
            setPadding(dp(20), dp(12), dp(20), dp(4))
            addView(et)
        }
        AlertDialog.Builder(this)
            .setTitle("Exam Schedule Name")
            .setView(wrap)
            .setPositiveButton("Save") { _, _ ->
                val v = et.text.toString().trim()
                if (v.isNotBlank()) {
                    setActiveExamScheduleNameLocal(v)
                    if (NovaCloudHub.isCurrentUserAdmin()) pushExamMetaToCloudAsync()
                    renderHomeExamSheetList(force = true)
                    onSaved?.invoke()
                    Toast.makeText(this, "Schedule set to \"$v\"", Toast.LENGTH_SHORT).show()
                }
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun showArchiveAndStartNewDialog(onDone: (() -> Unit)? = null) {
        val cloudItems = NovaCloudHub.getGlobalDateSheet()
        val currentItems = (if (cloudItems.isNotEmpty()) cloudItems else prefs.getExamSheetList()).sortedBy { it.dateMillis }
        val curName = getActiveExamScheduleName()

        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(12), dp(20), dp(4))
        }
        val etArchiveTitle = EditText(this).apply {
            hint = "Save current schedule as (e.g. 1st Pre-Board Exam)"
            setText(curName)
            setSingleLine(true)
        }
        val etNextTitle = EditText(this).apply {
            hint = "Next active schedule name (e.g. 2nd Pre-Board Exam)"
            setSingleLine(true)
        }
        val cbClear = CheckBox(this).apply {
            text = "Clear current active papers to start fresh"
            isChecked = true
        }
        box.addView(TextView(this).apply { text = "Archive Current (${currentItems.size} papers) As:"; textSize = 11.5f; setTypeface(null, Typeface.BOLD) })
        box.addView(etArchiveTitle)
        box.addView(TextView(this).apply { text = "New Active Schedule Name (optional):"; textSize = 11.5f; setTypeface(null, Typeface.BOLD); setPadding(0, dp(10), 0, 0) })
        box.addView(etNextTitle)
        box.addView(cbClear)

        AlertDialog.Builder(this)
            .setTitle("Archive to Past Schedules")
            .setView(box)
            .setPositiveButton("Archive Now") { _, _ ->
                if (currentItems.isEmpty()) {
                    val nxt = etNextTitle.text.toString().trim()
                    if (nxt.isNotBlank()) {
                        setActiveExamScheduleNameLocal(nxt)
                        if (NovaCloudHub.isCurrentUserAdmin()) pushExamMetaToCloudAsync()
                        renderHomeExamSheetList(force = true)
                    }
                    Toast.makeText(this, "No active papers to archive", Toast.LENGTH_SHORT).show()
                    return@setPositiveButton
                }
                val archName = etArchiveTitle.text.toString().trim().ifBlank { curName }
                val nextName = etNextTitle.text.toString().trim().ifBlank { null }
                archiveScheduleSnapshot(archName, currentItems, clearCurrentActive = cbClear.isChecked, nextActiveName = nextName)
                onDone?.invoke()
                Toast.makeText(this, "Saved \"$archName\" to Past Schedules!", Toast.LENGTH_LONG).show()
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    /**
     * Three-Dots (⋮) Frosted Glass Bottom Sheet Menu for Exam Schedule & Board Countdown Cards!
     */
    @SuppressLint("SetTextI18n")
    private fun showExamScheduleOptionsSheet() {
        val dlg = Dialog(this)
        dlg.requestWindowFeature(Window.FEATURE_NO_TITLE)
        val isAdmin = NovaCloudHub.isCurrentUserAdmin()
        val archivedCount = loadArchivedExamSchedules().size
        val activeName = getActiveExamScheduleName()
        val subCol = Color.parseColor("#8B95AC")

        val sheet = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                intArrayOf(Color.parseColor("#FC161D2D"), Color.parseColor("#FE0B0E17"))
            ).apply {
                val r = dp(28).toFloat()
                cornerRadii = floatArrayOf(r, r, r, r, 0f, 0f, 0f, 0f)
                setStroke(dp(1), Color.parseColor("#44BAE6FD"))
            }
            setPadding(dp(18), dp(10), dp(18), dp(22))
            layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        }
        sheet.addView(createDraggableSheetHandle(sheet, dlg, expandable = false))

        val head = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(12) }
        }
        val hCol = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f) }
        hCol.addView(TextView(this).apply { text = "Schedule Options"; setTextColor(Color.WHITE); textSize = 18f; setTypeface(null, Typeface.BOLD) })
        hCol.addView(TextView(this).apply { text = "Active: $activeName"; setTextColor(Color.parseColor("#BAE6FD")); textSize = 11f })
        val btnX = FrameLayout(this).apply {
            layoutParams = LinearLayout.LayoutParams(dp(34), dp(34))
            background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(Color.parseColor("#1DFFFFFF")); setStroke(dp(1), Color.parseColor("#2AFFFFFF")) }
            addView(ImageView(this@MainActivity).apply {
                layoutParams = FrameLayout.LayoutParams(dp(15), dp(15), Gravity.CENTER)
                setImageDrawable(VectorGlyphDrawable("close", Color.WHITE, 2.2f))
            })
            setOnClickListener { dlg.dismiss() }
        }
        head.addView(hCol); head.addView(btnX)
        sheet.addView(head)

        fun addOptionRow(title: String, subtitle: String, iconKind: String, accentHex: String, badge: String = "", onTap: () -> Unit) {
            val acc = Color.parseColor(accentHex)
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                background = makeBentoGlassBg(18, "#24FFFFFF", "#12FFFFFF")
                setPadding(dp(12), dp(11), dp(12), dp(11))
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(8) }
                setOnClickListener { dlg.dismiss(); onTap() }
            }
            applyTactileSpring(row, 0.96f)
            val ic = FrameLayout(this).apply {
                layoutParams = LinearLayout.LayoutParams(dp(36), dp(36)).apply { marginEnd = dp(11) }
                background = GradientDrawable().apply {
                    cornerRadius = dp(11).toFloat()
                    setColor(Color.argb(36, Color.red(acc), Color.green(acc), Color.blue(acc)))
                }
                addView(ImageView(this@MainActivity).apply {
                    layoutParams = FrameLayout.LayoutParams(dp(17), dp(17), Gravity.CENTER)
                    setImageDrawable(VectorGlyphDrawable(iconKind, acc, 2.0f))
                })
            }
            val tc = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp(6) } }
            tc.addView(TextView(this).apply { text = title; setTextColor(Color.WHITE); textSize = 13.8f; setTypeface(null, Typeface.BOLD) })
            tc.addView(TextView(this).apply { text = subtitle; setTextColor(subCol); textSize = 10.5f })
            row.addView(ic); row.addView(tc)
            if (badge.isNotBlank()) {
                row.addView(TextView(this).apply {
                    text = badge; setTextColor(acc); textSize = 10f; setTypeface(null, Typeface.BOLD)
                    background = GradientDrawable().apply { cornerRadius = dp(10).toFloat(); setColor(Color.argb(34, Color.red(acc), Color.green(acc), Color.blue(acc))) }
                    setPadding(dp(8), dp(4), dp(8), dp(4))
                    layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { marginEnd = dp(6) }
                })
            }
            row.addView(makeVectorIcon("chevron_right", 14, Color.parseColor("#64748B"), 2.1f))
            sheet.addView(row)
        }

        addOptionRow(
            title = "Past Schedules (Exam Archive)",
            subtitle = "View saved previous date-sheets (1st Pre-Board, etc.)",
            iconKind = "archive",
            accentHex = "#BAE6FD",
            badge = if (archivedCount > 0) "$archivedCount Saved" else "Auto"
        ) { showPastExamSchedulesSheet() }

        addOptionRow(
            title = "Edit Board Target Countdown",
            subtitle = "Update main exam name, date & daily goal",
            iconKind = "clock",
            accentHex = "#A7F3D0"
        ) { showExamAndGoalConfigDialog() }

        if (isAdmin) {
            addOptionRow(
                title = "Rename Active Schedule",
                subtitle = "Current: $activeName",
                iconKind = "sparkle",
                accentHex = "#DDD6FE"
            ) { showRenameActiveScheduleDialog() }

            addOptionRow(
                title = "Archive Current & Start New",
                subtitle = "Save this schedule to Past Schedules & add next exam",
                iconKind = "plus",
                accentHex = "#FDE68A"
            ) { showArchiveAndStartNewDialog() }
        }

        val dialogWrapper = FrameLayout(this).apply {
            layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            setPadding(0, dp(34), 0, 0)
            clipChildren = false; clipToPadding = false
            addView(sheet)
        }
        dlg.setContentView(dialogWrapper)
        dlg.window?.apply {
            setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
            setGravity(Gravity.BOTTOM)
            setLayout(WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.WRAP_CONTENT)
            setDimAmount(0.68f)
        }
        dlg.show()
        sheet.translationY = dp(220).toFloat()
        sheet.alpha = 0f
        sheet.animate().translationY(0f).alpha(1f).setDuration(210L).setInterpolator(DecelerateInterpolator()).start()
    }

    /**
     * Past Schedules (Exam Archive) Bottom Sheet — View all completed & archived exam date-sheets!
     */
    @SuppressLint("SetTextI18n")
    private fun showPastExamSchedulesSheet() {
        val dlg = Dialog(this)
        dlg.requestWindowFeature(Window.FEATURE_NO_TITLE)
        val isAdmin = NovaCloudHub.isCurrentUserAdmin()
        val subCol = Color.parseColor("#8B95AC")
        val sheetH = (resources.displayMetrics.heightPixels * 0.78f).toInt()

        val sheet = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                intArrayOf(Color.parseColor("#FC161D2D"), Color.parseColor("#FE0B0E17"))
            ).apply {
                val r = dp(28).toFloat()
                cornerRadii = floatArrayOf(r, r, r, r, 0f, 0f, 0f, 0f)
                setStroke(dp(1), Color.parseColor("#44BAE6FD"))
            }
            setPadding(dp(18), dp(10), dp(18), dp(18))
            layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, sheetH)
        }
        sheet.addView(createDraggableSheetHandle(sheet, dlg, expandable = true, normalHeightPx = sheetH))

        val head = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(12) }
        }
        val hCol = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f) }
        hCol.addView(TextView(this).apply { text = "Past Schedules"; setTextColor(Color.WHITE); textSize = 19.5f; setTypeface(null, Typeface.BOLD) })
        hCol.addView(TextView(this).apply { text = "Completed exam date-sheets saved automatically"; setTextColor(Color.parseColor("#BAE6FD")); textSize = 11f })
        val btnX = FrameLayout(this).apply {
            layoutParams = LinearLayout.LayoutParams(dp(34), dp(34))
            background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(Color.parseColor("#1DFFFFFF")); setStroke(dp(1), Color.parseColor("#2AFFFFFF")) }
            addView(ImageView(this@MainActivity).apply {
                layoutParams = FrameLayout.LayoutParams(dp(15), dp(15), Gravity.CENTER)
                setImageDrawable(VectorGlyphDrawable("close", Color.WHITE, 2.2f))
            })
            setOnClickListener { dlg.dismiss() }
        }
        head.addView(hCol); head.addView(btnX)
        sheet.addView(head)

        val sc = ScrollView(this).apply {
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f)
            isVerticalScrollBarEnabled = false; overScrollMode = View.OVER_SCROLL_NEVER
        }
        val listCol = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        sc.addView(listCol)
        sheet.addView(sc)

        val dateFmt = SimpleDateFormat("d MMM yyyy • h:mm a", Locale.ENGLISH)
        val savedFmt = SimpleDateFormat("MMM yyyy", Locale.ENGLISH)

        fun renderArchives() {
            listCol.removeAllViews()
            val archives = loadArchivedExamSchedules()
            if (archives.isEmpty()) {
                val emptyBox = LinearLayout(this).apply {
                    orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER
                    background = makeBentoGlassBg(20, "#24FFFFFF", "#10FFFFFF")
                    setPadding(dp(20), dp(28), dp(20), dp(28))
                }
                emptyBox.addView(TextView(this).apply {
                    text = "No Past Schedules Yet"
                    setTextColor(Color.WHITE); textSize = 15f; setTypeface(null, Typeface.BOLD)
                })
                emptyBox.addView(TextView(this).apply {
                    text = "Once all papers of \"${getActiveExamScheduleName()}\" are finished (or archived by Admin), the full schedule automatically saves right here!"
                    setTextColor(subCol); textSize = 12f; gravity = Gravity.CENTER; setPadding(0, dp(6), 0, 0)
                })
                listCol.addView(emptyBox)
                return
            }

            for (arch in archives) {
                val card = LinearLayout(this).apply {
                    orientation = LinearLayout.VERTICAL
                    background = makeBentoGlassBg(20, "#30BAE6FD", "#14BAE6FD")
                    setPadding(dp(14), dp(13), dp(14), dp(12))
                    layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(10) }
                }
                val aHead = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
                val aCol = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f) }
                aCol.addView(TextView(this).apply { text = arch.name; setTextColor(Color.WHITE); textSize = 15f; setTypeface(null, Typeface.BOLD) })
                aCol.addView(TextView(this).apply {
                    val mTag = if (arch.savedAt > 0L) savedFmt.format(Date(arch.savedAt)) else "Archived"
                    text = "${arch.items.size} Papers  •  Saved $mTag"
                    setTextColor(Color.parseColor("#A7F3D0")); textSize = 10.8f
                })
                aHead.addView(aCol)
                if (isAdmin) {
                    val btnDel = TextView(this).apply {
                        text = "Delete"; setTextColor(Color.parseColor("#FDA4AF")); textSize = 10.5f; setTypeface(null, Typeface.BOLD)
                        background = GradientDrawable().apply { cornerRadius = dp(10).toFloat(); setColor(Color.parseColor("#24FDA4AF")) }
                        setPadding(dp(9), dp(5), dp(9), dp(5))
                        setOnClickListener {
                            val snap = loadArchivedExamSchedules().toList()
                            NovaMotionEngine.snapDelete(this@MainActivity, card, Color.parseColor("#FDA4AF")) {
                                val updated = snap.filterNot { it.id == arch.id }
                                saveArchivedExamSchedulesLocal(updated)
                                pushExamMetaToCloudAsync()
                                renderArchives()
                                NovaMotionEngine.showGlassToast(
                                    activity = this@MainActivity,
                                    message = "Deleted \"${arch.name}\"",
                                    accentColor = Color.parseColor("#FDA4AF"),
                                    bottomClearanceDp = 42,
                                    undoLabel = "Undo"
                                ) {
                                    saveArchivedExamSchedulesLocal(snap)
                                    pushExamMetaToCloudAsync()
                                    renderArchives()
                                }
                            }
                        }
                    }
                    aHead.addView(btnDel)
                }
                card.addView(aHead)

                card.addView(View(this).apply {
                    layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(1)).apply { topMargin = dp(10); bottomMargin = dp(8) }
                    setBackgroundColor(Color.parseColor("#16FFFFFF"))
                })
                for (p in arch.items) {
                    val pRow = LinearLayout(this).apply {
                        orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                        setPadding(dp(2), dp(5), dp(2), dp(5))
                    }
                    val (accCol, _, _) = resolveSubjectPastelPalette(p.subject)
                    pRow.addView(View(this).apply {
                        layoutParams = LinearLayout.LayoutParams(dp(3), dp(22)).apply { marginEnd = dp(9) }
                        background = GradientDrawable().apply { cornerRadius = dp(2).toFloat(); setColor(accCol) }
                    })
                    val pCol = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f) }
                    pCol.addView(TextView(this).apply { text = p.subject; setTextColor(Color.WHITE); textSize = 13f; setTypeface(null, Typeface.BOLD) })
                    pCol.addView(TextView(this).apply { text = dateFmt.format(Date(p.dateMillis)); setTextColor(subCol); textSize = 10.2f })
                    pRow.addView(pCol)
                    pRow.addView(TextView(this).apply {
                        text = "Done ✓"; setTextColor(Color.parseColor("#A7F3D0")); textSize = 9.8f; setTypeface(null, Typeface.BOLD)
                    })
                    card.addView(pRow)
                }
                listCol.addView(card)
            }
        }
        renderArchives()

        if (isAdmin) {
            val btnArchNow = TextView(this).apply {
                text = "+ Archive Current Schedule Now"
                setTextColor(Color.parseColor("#090D16")); textSize = 12.8f; setTypeface(null, Typeface.BOLD); gravity = Gravity.CENTER
                background = GradientDrawable(
                    GradientDrawable.Orientation.LEFT_RIGHT,
                    intArrayOf(Color.parseColor("#E0F2FE"), Color.parseColor("#BAE6FD"))
                ).apply { cornerRadius = dp(15).toFloat() }
                setPadding(dp(14), dp(12), dp(14), dp(12))
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(10) }
                setOnClickListener {
                    showArchiveAndStartNewDialog { renderArchives() }
                }
            }
            applyTactileSpring(btnArchNow, 0.95f)
            sheet.addView(btnArchNow)
        }

        dlg.setContentView(sheet)
        dlg.window?.apply {
            setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
            setGravity(Gravity.BOTTOM)
            setLayout(WindowManager.LayoutParams.MATCH_PARENT, sheetH)
            setDimAmount(0.70f)
        }
        dlg.show()
        sheet.translationY = dp(240).toFloat()
        sheet.alpha = 0f
        sheet.animate().translationY(0f).alpha(1f).setDuration(220L).setInterpolator(DecelerateInterpolator()).start()
    }

    private fun injectHomeExamSheetCard() {
        val homeInner = findViewById<LinearLayout>(R.id.homeContentLinear)
            ?: ((tabHome as? ViewGroup)?.getChildAt(0) as? LinearLayout)
            ?: return
        if (homeInner.findViewWithTag<View>("home_exam_sheet_card") != null) return

        val anchorView = findViewById<View>(R.id.homeBentoRow1) ?: findViewById<View>(R.id.cardHomeCountdown)
        var insertIdx = homeInner.childCount
        if (anchorView != null) {
            for (i in 0 until homeInner.childCount) {
                if (viewContainsAny(homeInner.getChildAt(i), setOf(anchorView))) {
                    insertIdx = i + 1
                    break
                }
            }
        }

        val card = LinearLayout(this).apply {
            tag = "home_exam_sheet_card"
            orientation = LinearLayout.VERTICAL
            background = makeBentoGlassBg(22, "#2AFFFFFF", "#16DDD6FE")
            elevation = dp(4).toFloat()
            setPadding(dp(15), dp(14), dp(15), dp(12))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = dp(11)
                bottomMargin = dp(2)
            }
        }

        val topRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        }

        val titleCol = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp(8) }
        }
        val tvSchTitle = TextView(this).apply {
            text = getActiveExamScheduleName()
            setTextColor(Color.WHITE)
            textSize = 15.6f
            setTypeface(null, Typeface.BOLD)
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
        }
        val tvSchSub = TextView(this).apply {
            text = "Exam Schedule • Tap pill for live timer"
            setTextColor(Color.parseColor("#8B95AC"))
            textSize = 10.2f
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
        }
        tvHomeExamScheduleTitle = tvSchTitle
        tvHomeExamScheduleSub = tvSchSub
        titleCol.addView(tvSchTitle)
        titleCol.addView(tvSchSub)

        val countBadge = TextView(this).apply {
            text = "0 Left"
            setTextColor(Color.parseColor("#BAE6FD"))
            textSize = 10.5f
            setTypeface(null, Typeface.BOLD)
            background = GradientDrawable().apply {
                cornerRadius = dp(12).toFloat()
                setColor(Color.parseColor("#22BAE6FD"))
                setStroke(dp(1), Color.parseColor("#44BAE6FD"))
            }
            setPadding(dp(10), dp(5), dp(10), dp(5))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { marginEnd = dp(6) }
        }
        tvHomeExamCountBadge = countBadge

        val isAdminNow = NovaCloudHub.isCurrentUserAdmin()
        val btnAdd = TextView(this).apply {
            text = "+ Add"
            setTextColor(Color.parseColor("#090D16"))
            textSize = 10.8f
            setTypeface(null, Typeface.BOLD)
            gravity = Gravity.CENTER
            visibility = if (isAdminNow) View.VISIBLE else View.GONE
            background = GradientDrawable().apply {
                cornerRadius = dp(12).toFloat()
                setColor(Color.parseColor("#E0F2FE"))
            }
            setPadding(dp(11), dp(5), dp(11), dp(5))
            setOnClickListener { showAddExamSheetDialog() }
        }
        applyTactileSpring(btnAdd, 0.92f)
        btnHomeAddExam = btnAdd

        val btnExamMoreDots = FrameLayout(this).apply {
            layoutParams = LinearLayout.LayoutParams(dp(30), dp(30)).apply { marginStart = dp(6) }
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.parseColor("#1DFFFFFF"))
                setStroke(dp(1), Color.parseColor("#2AFFFFFF"))
            }
            addView(ImageView(this@MainActivity).apply {
                layoutParams = FrameLayout.LayoutParams(dp(15), dp(15), Gravity.CENTER)
                setImageDrawable(VectorGlyphDrawable("more_dots", Color.WHITE, 2.0f))
            })
            setOnClickListener { showExamScheduleOptionsSheet() }
        }
        applyTactileSpring(btnExamMoreDots, 0.88f)

        topRow.addView(titleCol)
        topRow.addView(countBadge)
        topRow.addView(btnAdd)
        topRow.addView(btnExamMoreDots)
        card.addView(topRow)

        card.addView(View(this).apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                dp(1)
            ).apply { topMargin = dp(11); bottomMargin = dp(8) }
            setBackgroundColor(Color.parseColor("#16FFFFFF"))
        })

        val listBox = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }
        card.addView(listBox)
        homeExamSheetContainer = listBox

        val safeIdx = insertIdx.coerceIn(0, homeInner.childCount)
        val (homeNewsView, homeNewsRefresh) = NovaCloudHub.buildInlineNewsSlotView(this, "HOME") { url -> openNewsAdLink(url) }
        newsSlotRefreshers.add(homeNewsRefresh)
        homeInner.addView(homeNewsView, safeIdx)
        homeInner.addView(card, (safeIdx + 1).coerceIn(0, homeInner.childCount))
        attachExamMetaCloudSyncIfNeeded()
        renderHomeExamSheetList(force = true)
    }

    private fun renderHomeExamSheetList(force: Boolean = false) {
        val container = homeExamSheetContainer ?: return
        val isAdminNow = NovaCloudHub.isCurrentUserAdmin()
        btnHomeAddExam?.visibility = if (isAdminNow) View.VISIBLE else View.GONE

        val cloudItems = NovaCloudHub.getGlobalDateSheet()
        val rawItems = (if (cloudItems.isNotEmpty()) cloudItems else prefs.getExamSheetList()).sortedBy { it.dateMillis }
        val now = System.currentTimeMillis()
        val upcomingItems = rawItems.filter { it.dateMillis > now }
        val doneItems = rawItems.filter { it.dateMillis <= now }

        val activeSchedName = getActiveExamScheduleName()
        tvHomeExamScheduleTitle?.text = activeSchedName
        val archivedTotal = loadArchivedExamSchedules().size
        tvHomeExamScheduleSub?.text = if (archivedTotal > 0) {
            "Exam Schedule • $archivedTotal past saved (⋮)"
        } else {
            "Exam Schedule • Tap pill for live timer"
        }
        tvHomeExamCountBadge?.text = if (rawItems.isEmpty()) "0 Papers" else "${upcomingItems.size} Left"

        // Auto-Archive finished schedule snapshot once all papers in it are completed!
        if (rawItems.isNotEmpty() && upcomingItems.isEmpty()) {
            val doneSig = rawItems.joinToString("|") { "${it.subject}:${it.dateMillis}" }
            val existingArch = loadArchivedExamSchedules()
            val savedBefore = existingArch.any { a ->
                a.items.sortedBy { it.dateMillis }.joinToString("|") { "${it.subject}:${it.dateMillis}" } == doneSig
            }
            if (!savedBefore) {
                existingArch.add(0, ArchivedExamSchedule("arch_${System.currentTimeMillis()}", activeSchedName, now, rawItems))
                saveArchivedExamSchedulesLocal(existingArch)
                if (isAdminNow) pushExamMetaToCloudAsync()
            }
        }

        val minuteBucket = now / 60_000L
        val sig = "$isAdminNow|$examDoneExpanded|$minuteBucket|" + rawItems.joinToString(";") { "${it.id}:${it.subject}:${it.dateMillis}" }
        if (!force && sig == lastExamSheetSignature && container.childCount > 0) return
        lastExamSheetSignature = sig
        container.removeAllViews()

        if (rawItems.isEmpty()) {
            container.addView(TextView(this).apply {
                text = if (isAdminNow) "No exam dates yet. Tap '+ Add' to publish." else "Exam schedule will sync automatically."
                setTextColor(Color.parseColor("#8B92A5"))
                textSize = 12f
                gravity = Gravity.CENTER
                setPadding(dp(8), dp(14), dp(8), dp(14))
            })
            return
        }

        val dateLineFmt = SimpleDateFormat("d MMM • h:mm a", Locale.ENGLISH)

        fun bindExamPillInteractions(view: View, item: ExamSheetItem) {
            applyTactileSpring(view, 0.96f)
            view.setOnClickListener { showExamDetailBottomSheet(item, rawItems) }
            if (isAdminNow) {
                view.setOnLongClickListener {
                    AlertDialog.Builder(this@MainActivity)
                        .setTitle("Remove ${item.subject}?")
                        .setMessage("Remove this exam from the live Date-Sheet?")
                        .setPositiveButton("Remove") { _, _ ->
                            val prevList = prefs.getExamSheetList().toList()
                            NovaMotionEngine.snapDelete(this@MainActivity, view, Color.parseColor("#BAE6FD")) {
                                ExamReminderManager.cancelExamReminder(this@MainActivity, item.id)
                                val updated = prevList.filterNot { it.id == item.id }
                                prefs.saveExamSheetList(updated)
                                NovaCloudHub.removeGlobalExamDate(item) { _, _ -> }
                                renderHomeExamSheetList(force = true)
                                NovaMotionEngine.showGlassToast(
                                    activity = this@MainActivity,
                                    message = "Removed ${item.subject}",
                                    accentColor = Color.parseColor("#BAE6FD"),
                                    bottomClearanceDp = 96,
                                    undoLabel = "Undo"
                                ) {
                                    prefs.saveExamSheetList(prevList)
                                    NovaCloudHub.addGlobalExamDate(item.subject, item.dateMillis) { _, _ -> }
                                    renderHomeExamSheetList(force = true)
                                }
                            }
                        }
                        .setNegativeButton("Cancel", null)
                        .show()
                    true
                }
            }
        }

        // 1. ULTRA-CLEAN SLIM PASTEL EXAM PILLS (No bulky square date box — crisp accent bar + inline date + countdown pill!)
        upcomingItems.forEachIndexed { idx, item ->
            val diffMs = item.dateMillis - now
            val isLiveWindow = diffMs in 1L..(24L * 3_600_000L)
            val (accentCol, softFillCol, _) = resolveSubjectPastelPalette(item.subject)

            val badgeText = if (isLiveWindow) {
                val h = diffMs / 3_600_000L
                val m = (diffMs % 3_600_000L) / 60_000L
                "LIVE • ${h}h ${m}m"
            } else {
                val d = (diffMs / (24L * 3_600_000L)).coerceAtLeast(1L)
                "${d}d left"
            }

            val pillCard = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                background = GradientDrawable(
                    GradientDrawable.Orientation.LEFT_RIGHT,
                    if (isLiveWindow) {
                        intArrayOf(
                            Color.argb(50, Color.red(accentCol), Color.green(accentCol), Color.blue(accentCol)),
                            Color.parseColor("#E8131825")
                        )
                    } else {
                        intArrayOf(
                            Color.argb(20, Color.red(accentCol), Color.green(accentCol), Color.blue(accentCol)),
                            Color.parseColor("#E0121621")
                        )
                    }
                ).apply {
                    cornerRadius = dp(16).toFloat()
                    setStroke(
                        dp(1),
                        Color.argb(if (isLiveWindow) 130 else 58, Color.red(accentCol), Color.green(accentCol), Color.blue(accentCol))
                    )
                }
                setPadding(dp(11), dp(10), dp(10), dp(10))
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply {
                    if (idx < upcomingItems.lastIndex) bottomMargin = dp(7)
                }
            }
            bindExamPillInteractions(pillCard, item)

            // Left: Slim Rounded Vertical Pastel Indicator Bar (clean, zero bulky date square!)
            val accentBar = View(this).apply {
                layoutParams = LinearLayout.LayoutParams(dp(4), dp(28)).apply { marginEnd = dp(11) }
                background = GradientDrawable().apply {
                    cornerRadius = dp(4).toFloat()
                    setColor(accentCol)
                }
            }

            // Middle: Crisp Subject Name + Clean Inline Date & Time
            val midCol = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp(8) }
            }
            midCol.addView(TextView(this).apply {
                text = item.subject
                setTextColor(Color.WHITE)
                textSize = if (isLiveWindow) 14.8f else 13.8f
                setTypeface(null, Typeface.BOLD)
                maxLines = 1
                ellipsize = TextUtils.TruncateAt.END
            })
            midCol.addView(TextView(this).apply {
                text = dateLineFmt.format(Date(item.dateMillis))
                setTextColor(if (isLiveWindow) accentCol else Color.parseColor("#8B95AC"))
                textSize = 10.6f
                setPadding(0, dp(2), 0, 0)
            })

            // Right: Sleek Rounded Countdown Pill + Subtle Tap Arrow
            val badgeTv = TextView(this).apply {
                text = badgeText
                textSize = 10.2f
                setTypeface(null, Typeface.BOLD)
                gravity = Gravity.CENTER
                setTextColor(if (isLiveWindow) Color.parseColor("#090D16") else accentCol)
                background = GradientDrawable().apply {
                    cornerRadius = dp(14).toFloat()
                    setColor(if (isLiveWindow) accentCol else softFillCol)
                }
                setPadding(dp(10), dp(5), dp(10), dp(5))
            }
            val tapChev = makeVectorIcon("chevron_right", 13, Color.parseColor("#64748B"), 2.1f).apply {
                (layoutParams as LinearLayout.LayoutParams).marginStart = dp(5)
            }

            pillCard.addView(accentBar)
            pillCard.addView(midCol)
            pillCard.addView(badgeTv)
            pillCard.addView(tapChev)
            container.addView(pillCard)
        }

        // 2. COMPLETED PAPERS — SLEEK COLLAPSIBLE FOOTER (Tap any completed pill -> Celebration Sheet!)
        if (doneItems.isNotEmpty()) {
            val toggleRow = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                background = GradientDrawable().apply {
                    cornerRadius = dp(13).toFloat()
                    setColor(Color.parseColor("#18A7F3D0"))
                    setStroke(dp(1), Color.parseColor("#35A7F3D0"))
                }
                setPadding(dp(12), dp(9), dp(12), dp(9))
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { topMargin = dp(8) }
                setOnClickListener {
                    examDoneExpanded = !examDoneExpanded
                    renderHomeExamSheetList(force = true)
                }
            }
            toggleRow.addView(TextView(this).apply {
                text = "✓  ${doneItems.size} Completed ${if (doneItems.size == 1) "Paper" else "Papers"}"
                setTextColor(Color.parseColor("#A7F3D0"))
                textSize = 11.2f
                setTypeface(null, Typeface.BOLD)
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            })
            toggleRow.addView(TextView(this).apply {
                text = if (examDoneExpanded) "Hide ⌃" else "View ⌄"
                setTextColor(Color.parseColor("#E0F2FE"))
                textSize = 10.8f
                setTypeface(null, Typeface.BOLD)
            })
            container.addView(toggleRow)

            if (examDoneExpanded) {
                for (doneItem in doneItems) {
                    val dRow = LinearLayout(this).apply {
                        orientation = LinearLayout.HORIZONTAL
                        gravity = Gravity.CENTER_VERTICAL
                        background = GradientDrawable().apply {
                            cornerRadius = dp(14).toFloat()
                            setColor(Color.parseColor("#14FFFFFF"))
                        }
                        setPadding(dp(12), dp(9), dp(11), dp(9))
                        layoutParams = LinearLayout.LayoutParams(
                            LinearLayout.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.WRAP_CONTENT
                        ).apply { topMargin = dp(6) }
                    }
                    bindExamPillInteractions(dRow, doneItem)
                    val dCol = LinearLayout(this).apply {
                        orientation = LinearLayout.VERTICAL
                        layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                    }
                    dCol.addView(TextView(this).apply {
                        text = doneItem.subject
                        setTextColor(Color.parseColor("#E2E8F0"))
                        textSize = 13.2f
                        setTypeface(null, Typeface.BOLD)
                    })
                    dCol.addView(TextView(this).apply {
                        text = dateLineFmt.format(Date(doneItem.dateMillis))
                        setTextColor(Color.parseColor("#8B95AC"))
                        textSize = 10.2f
                    })
                    val doneTag = TextView(this).apply {
                        text = "Done ✓"
                        setTextColor(Color.parseColor("#A7F3D0"))
                        textSize = 10f
                        setTypeface(null, Typeface.BOLD)
                        background = GradientDrawable().apply {
                            cornerRadius = dp(10).toFloat()
                            setColor(Color.parseColor("#22A7F3D0"))
                        }
                        setPadding(dp(9), dp(5), dp(9), dp(5))
                    }
                    dRow.addView(dCol)
                    dRow.addView(doneTag)
                    container.addView(dRow)
                }
            }
        }
    }

    private fun injectExtraArtworkPickersIntoSettings() {
        val resetBtn = findViewById<View>(R.id.btnResetAppPhotos) ?: return
        val artCard = resetBtn.parent as? LinearLayout ?: return
        if (artCard.findViewWithTag<View>("extra_art_row_1") != null) return

        val insertIdx = artCard.indexOfChild(resetBtn).coerceAtLeast(0)

        val row1 = LinearLayout(this).apply {
            tag = "extra_art_row_1"
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                topMargin = dp(8)
            }
        }
        val btnPdfHero = makeArtworkSlotBtn("PDF Library Hero") {
            pickingMode = "pdf_hero_bg"
            mediaPicker.launch(arrayOf("image/*"))
        }.apply { (layoutParams as LinearLayout.LayoutParams).marginEnd = dp(6) }
        val btnLikedCard = makeArtworkSlotBtn("Liked Card") {
            pickingMode = "liked_card_bg"
            mediaPicker.launch(arrayOf("image/*"))
        }.apply { (layoutParams as LinearLayout.LayoutParams).marginStart = dp(6) }
        row1.addView(btnPdfHero)
        row1.addView(btnLikedCard)

        val row2 = LinearLayout(this).apply {
            tag = "extra_art_row_2"
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                topMargin = dp(8)
                bottomMargin = dp(6)
            }
        }
        val btnFavCard = makeArtworkSlotBtn("Favourites Card") {
            pickingMode = "fav_card_bg"
            mediaPicker.launch(arrayOf("image/*"))
        }.apply { (layoutParams as LinearLayout.LayoutParams).marginEnd = dp(6) }
        val btnOfflineCard = makeArtworkSlotBtn("Offline Card") {
            pickingMode = "offline_card_bg"
            mediaPicker.launch(arrayOf("image/*"))
        }.apply { (layoutParams as LinearLayout.LayoutParams).marginStart = dp(6) }
        row2.addView(btnFavCard)
        row2.addView(btnOfflineCard)

        artCard.addView(row1, insertIdx)
        artCard.addView(row2, insertIdx + 1)
    }

    private fun makeArtworkSlotBtn(label: String, onClick: () -> Unit): TextView {
        return TextView(this).apply {
            text = label
            setTextColor(Color.WHITE)
            textSize = 12f
            setTypeface(null, Typeface.BOLD)
            gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                cornerRadius = dp(20).toFloat()
                setColor(Color.parseColor("#CC0D2342"))
                setStroke(dp(1), Color.parseColor("#4438BDF8"))
            }
            setPadding(dp(10), dp(11), dp(10), dp(11))
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            setOnClickListener { onClick() }
        }
    }

    /**
     * 100% eliminates ALL duplicate XML permission rows & blank space in Settings,
     * removes Instant Circle Search (Accessibility), and renders 7 crisp single-list rows
     */
    private fun setupModernPermissionRows() {
        val parent = tvPermStatus.parent as? LinearLayout ?: return
        if (parent.findViewWithTag<View>("modern_perm_rows") != null) return

        // Detect whether 'parent' is exclusively the Permissions card (does not hold other Settings cards)
        val otherSettingsViews = setOfNotNull<View>(
            etManualCity,
            ivSettingsDevPhoto,
            etDevName,
            etDevHandle,
            etDevBio,
            tvFooterWatermark,
            findViewById(R.id.btnChangeAppBg),
            findViewById(R.id.btnResetAppPhotos)
        )
        val isDedicatedPermCard = !viewContainsAny(parent, otherSettingsViews)

        // Safely detach the Auto-Restart switch row (if inside this card) so we wipe 100% of old duplicate XML rows
        var autoBootRow: View? = null
        if (viewContainsAny(parent, setOf(switchAutoBoot))) {
            val swParent = switchAutoBoot.parent as? ViewGroup
            autoBootRow = if (swParent != null && swParent !== parent && swParent is LinearLayout && swParent.orientation == LinearLayout.HORIZONTAL) {
                swParent
            } else {
                switchAutoBoot
            }
        }

        if (isDedicatedPermCard) {
            (tvPermStatus.parent as? ViewGroup)?.removeView(tvPermStatus)
            (autoBootRow?.parent as? ViewGroup)?.removeView(autoBootRow)
            parent.removeAllViews()
        } else {
            val protectedSet = otherSettingsViews + setOfNotNull(tvPermStatus, autoBootRow, switchAutoBoot)
            for (i in parent.childCount - 1 downTo 0) {
                val child = parent.getChildAt(i)
                if (!viewContainsAny(child, protectedSet)) {
                    parent.removeViewAt(i)
                }
            }
        }

        parent.orientation = LinearLayout.VERTICAL
        parent.gravity = Gravity.START
        parent.minimumHeight = 0
        parent.setPadding(dp(14), dp(14), dp(14), dp(14))
        parent.layoutParams = parent.layoutParams?.apply {
            height = ViewGroup.LayoutParams.WRAP_CONTENT
        }

        var ancestor = parent.parent as? View
        var hops = 0
        while (ancestor != null && ancestor !is ScrollView && hops < 2) {
            ancestor.minimumHeight = 0
            if (ancestor.layoutParams != null && ancestor.layoutParams.height > 0) {
                ancestor.layoutParams = ancestor.layoutParams.apply { height = ViewGroup.LayoutParams.WRAP_CONTENT }
            }
            ancestor = ancestor.parent as? View
            hops++
        }

        tvPermStatus.layoutParams = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply {
            topMargin = dp(4)
            bottomMargin = dp(4)
        }
        tvPermStatus.setPadding(0, 0, 0, 0)
        tvPermStatus.gravity = Gravity.START

        val heading = TextView(this).apply {
            text = "Permissions & Anti-Kill Engine"
            setTextColor(Color.parseColor("#7DD3FC"))
            textSize = 14.5f
            setTypeface(null, Typeface.BOLD)
        }

        val rowsContainer = LinearLayout(this).apply {
            tag = "modern_perm_rows"
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = dp(6)
                bottomMargin = dp(6)
            }
        }

        // Accessibility (Instant Circle Search) permanently removed — zero Restricted Settings hassle!
        val specs: List<Pair<Triple<String, String, String>, () -> Unit>> = listOf(
            Triple("overlay", "Display Over Apps", "Floating pill, night shield & control drawer") to { openOverlayPermission() },
            Triple("usage", "Usage Access Tracker", "Auto-track study apps & Our Vibes widget") to { openUsageAccessSettings() },
            Triple("location", "GPS Weather Location", "Live local weather sync (Auto-IP fallback)") to { requestLocationPermission() },
            Triple("media", "Music Controls Sync", "Control external players from floating pill") to { openNotificationListenerPermission() },
            Triple("audio", "Phone Music Library", "Load local MP3 & audio files in NovaMusic") to { requestAudioPermission() },
            Triple("all_files", "All Device PDFs Access", "Auto-show every PDF on phone without adding") to { requestAllFilesPermission() },
            Triple("battery", "Anti-Kill Battery Mode", "Unrestricted background for pill & widgets") to { requestIgnoreBatteryOptimization() }
        )

        for ((meta, onClickAction) in specs) {
            val (key, title, subtitle) = meta
            val rowBg = GradientDrawable().apply {
                cornerRadius = dp(12).toFloat()
                setColor(Color.parseColor("#99071429"))
                setStroke(dp(1), Color.parseColor("#3B38BDF8"))
            }
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                background = rowBg
                setPadding(dp(12), dp(10), dp(10), dp(10))
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { topMargin = dp(7) }
                setOnClickListener { onClickAction() }
            }

            val textCol = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                    marginEnd = dp(8)
                }
            }
            textCol.addView(TextView(this).apply {
                text = title
                setTextColor(Color.WHITE)
                textSize = 12.8f
                setTypeface(null, Typeface.BOLD)
            })
            textCol.addView(TextView(this).apply {
                text = subtitle
                setTextColor(Color.parseColor("#94A3B8"))
                textSize = 10.5f
                setPadding(0, dp(1), 0, 0)
            })

            val pillBadge = TextView(this).apply {
                text = "ENABLE"
                textSize = 10f
                setTypeface(null, Typeface.BOLD)
                gravity = Gravity.CENTER
                setPadding(dp(10), dp(5), dp(10), dp(5))
            }
            permStatusBadges[key] = pillBadge

            row.addView(textCol)
            row.addView(pillBadge)
            rowsContainer.addView(row)
        }

        if (isDedicatedPermCard) {
            parent.addView(heading)
            parent.addView(tvPermStatus)
            parent.addView(rowsContainer)
            autoBootRow?.let { bootRow ->
                bootRow.layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { topMargin = dp(10) }
                parent.addView(bootRow)
            }
        } else {
            val statusIdx = parent.indexOfChild(tvPermStatus).coerceAtLeast(0)
            parent.addView(heading, statusIdx)
            val finalIdx = (parent.indexOfChild(tvPermStatus) + 1).coerceIn(1, parent.childCount)
            parent.addView(rowsContainer, finalIdx)
        }
    }

    private fun injectStudyToolsIntoSettings() {
        val permCard = (tvPermStatus.parent as? View)?.parent as? ViewGroup ?: return
        val settingsInner = (permCard.parent as? LinearLayout) ?: (tvPermStatus.parent as? LinearLayout) ?: return
        if (settingsInner.findViewWithTag<View>("settings_study_card") != null) return

        val card = LinearLayout(this).apply {
            tag = "settings_study_card"
            orientation = LinearLayout.VERTICAL
            setBackgroundResource(R.drawable.bg_glass_card)
            setPadding(dp(14), dp(14), dp(14), dp(14))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(12) }
        }

        card.addView(TextView(this).apply {
            text = "Study Mode & Exam Countdown"
            setTextColor(Color.parseColor("#7DD3FC"))
            textSize = 14.5f
            setTypeface(null, Typeface.BOLD)
        })

        val summaryTv = TextView(this).apply {
            text = "Board Mode • Target: ${prefs.getFormattedExamDate()} • Goal ${prefs.dailyGoalMinutes / 60}h"
            setTextColor(Color.parseColor("#CBD5E1"))
            textSize = 11.5f
            setPadding(0, dp(4), 0, dp(10))
        }
        tvSettingsStudySummary = summaryTv
        card.addView(summaryTv)

        val row1 = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        }
        val btnSwitchMode = TextView(this).apply {
            text = if (isMedicalMode()) "Switch to Class 12 Board" else "Switch to Medical / B.Sc."
            setTextColor(Color.parseColor("#DDD6FE"))
            textSize = 11.5f
            setTypeface(null, Typeface.BOLD)
            gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                cornerRadius = dp(12).toFloat()
                setColor(Color.parseColor("#26DDD6FE"))
                setStroke(dp(1), Color.parseColor("#55DDD6FE"))
            }
            setPadding(dp(8), dp(10), dp(8), dp(10))
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp(6) }
            setOnClickListener {
                val next = if (isMedicalMode()) PrefsManager.MODE_BOARD else PrefsManager.MODE_MEDICAL
                applyAppMode(next)
                text = if (isMedicalMode()) "Switch to Class 12 Board" else "Switch to Medical / B.Sc."
            }
        }
        val btnExamCfg = makeSettingsPillBtn("Edit Exam & Goal") {
            showExamAndGoalConfigDialog()
        }.apply {
            (layoutParams as LinearLayout.LayoutParams).marginStart = dp(6)
        }
        row1.addView(btnSwitchMode)
        row1.addView(btnExamCfg)
        card.addView(row1)

        val row2 = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                topMargin = dp(8)
            }
        }
        val btnApps = makeSettingsPillBtn("Tracked Study Apps (${prefs.trackedStudyPackages.size})") {
            showStudyAppsPickerDialog()
        }.apply {
            (layoutParams as LinearLayout.LayoutParams).marginEnd = dp(6)
        }
        val btnAlerts = makeSettingsPillBtn("Add Exam Alert") {
            showAddExamSheetDialog()
        }.apply {
            (layoutParams as LinearLayout.LayoutParams).marginStart = dp(6)
        }
        row2.addView(btnApps)
        row2.addView(btnAlerts)
        card.addView(row2)

        val btnTestBanner = TextView(this).apply {
            tag = "settings_admin_test_notif_btn"
            visibility = if (NovaCloudHub.isCurrentUserAdmin()) View.VISIBLE else View.GONE
            text = "Test 24H Live Exam Notification"
            setTextColor(Color.parseColor("#FDE047"))
            textSize = 12f
            setTypeface(null, Typeface.BOLD)
            gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                cornerRadius = dp(12).toFloat()
                setColor(Color.parseColor("#33FBBF24"))
                setStroke(dp(1), Color.parseColor("#BBFBBF24"))
            }
            setPadding(dp(10), dp(10), dp(10), dp(10))
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                topMargin = dp(8)
            }
            setOnClickListener { triggerTestExamAlert() }
        }
        card.addView(btnTestBanner)

        val insertAt = if (settingsInner === tvPermStatus.parent) {
            settingsInner.childCount
        } else {
            (settingsInner.indexOfChild(permCard) + 1).coerceIn(1, settingsInner.childCount)
        }
        settingsInner.addView(card, insertAt)
    }

    private fun makeSettingsPillBtn(label: String, onClick: () -> Unit): TextView {
        return TextView(this).apply {
            text = label
            setTextColor(Color.WHITE)
            textSize = 11.5f
            setTypeface(null, Typeface.BOLD)
            gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                cornerRadius = dp(12).toFloat()
                setColor(Color.parseColor("#990A1D3B"))
                setStroke(dp(1), Color.parseColor("#5538BDF8"))
            }
            setPadding(dp(8), dp(10), dp(8), dp(10))
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            setOnClickListener { onClick() }
        }
    }

    /**
     * Brand-New Glassmorphism Sidebar Slider Drawer:
     * Curved right edge, glowing profile hero, live stats strip, focus preset pills, crisp vector-icon menu rows
     */
    private fun rebuildPremiumSidebarUi() {
        sidebarPanel.removeAllViews()
        sidebarPanel.orientation = LinearLayout.VERTICAL
        sidebarPanel.background = GradientDrawable(
            GradientDrawable.Orientation.TOP_BOTTOM,
            intArrayOf(
                Color.parseColor("#FA121724"),
                Color.parseColor("#FC0C101A"),
                Color.parseColor("#FE080A0F")
            )
        ).apply {
            val r = dp(28).toFloat()
            cornerRadii = floatArrayOf(0f, 0f, r, r, r, r, 0f, 0f)
            setStroke(dp(1), Color.parseColor("#38BAE6FD"))
        }
        sidebarPanel.setPadding(dp(14), dp(16), dp(14), dp(20))

        val sideScroll = ScrollView(this).apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.MATCH_PARENT
            )
            isVerticalScrollBarEnabled = false
            overScrollMode = View.OVER_SCROLL_NEVER
        }

        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }

        // 1. Clean Top Brand Row: Solid App Emblem + NovaPulse Two-Tone + Glass Close Circle
        val brandRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(14) }
        }
        val sideBrandLogo = ImageView(this).apply {
            layoutParams = LinearLayout.LayoutParams(dp(28), dp(28)).apply { marginEnd = dp(9) }
            setImageDrawable(SolidNovaLogoDrawable())
        }
        clipViewRounded(sideBrandLogo, 8)
        val brandTitle = TextView(this).apply {
            text = formatTwoToneBrandTitle("NovaPulse")
            textSize = 17.5f
            setTypeface(null, Typeface.BOLD)
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        val btnCloseSide = FrameLayout(this).apply {
            layoutParams = LinearLayout.LayoutParams(dp(34), dp(34))
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.parseColor("#1DFFFFFF"))
                setStroke(dp(1), Color.parseColor("#28FFFFFF"))
            }
            addView(ImageView(this@MainActivity).apply {
                layoutParams = FrameLayout.LayoutParams(dp(15), dp(15), Gravity.CENTER)
                setImageDrawable(VectorGlyphDrawable("close", Color.WHITE, 2.2f))
            })
            setOnClickListener { closeSidebar() }
        }
        applyTactileSpring(btnCloseSide, 0.88f)
        brandRow.addView(sideBrandLogo)
        brandRow.addView(brandTitle)
        brandRow.addView(btnCloseSide)
        content.addView(brandRow)

        // 2A. BOX 1 — CLEAN IDENTITY PASS (Avatar + Name + Handle + Plan + Icon Mode Badge + ID Bar -> CLEAN BOX CUT!)
        val sidePlan = NovaPremiumSystem.getMusicPlan(this)
        val sideIsOwner = NovaCloudHub.isCurrentUserAdmin()
        val sideVerDrawable = NovaPremiumSystem.createVerifiedBadgeDrawable(sidePlan, isOwner = sideIsOwner)
        val memberIdCode = NovaFriendZone.getMyFriendCode(this)
        val userEmail = NovaCloudHub.getCurrentUser()?.email?.trim().orEmpty()
        val planLabel = when (sidePlan) {
            NovaPremiumSystem.TIER_ULTRA -> "ULTRA"
            NovaPremiumSystem.TIER_PRO -> "PRO"
            NovaPremiumSystem.TIER_PLUS -> "PLUS"
            NovaPremiumSystem.TIER_LITE -> "LITE"
            else -> "FREE"
        }
        val planCol = if (sidePlan == NovaPremiumSystem.TIER_FREE) Color.parseColor("#BAE6FD") else NovaPremiumSystem.getPlanAccentColor(sidePlan)

        val profileCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = HeroCountdownGlassBgDrawable(dp(22).toFloat())
            elevation = dp(6).toFloat()
            setPadding(dp(13), dp(13), dp(13), dp(12))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }

        val profTop = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val avatarRing = FrameLayout(this).apply {
            layoutParams = LinearLayout.LayoutParams(dp(52), dp(52)).apply { marginEnd = dp(11) }
            background = GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                intArrayOf(Color.parseColor("#BAE6FD"), Color.parseColor("#DDD6FE"))
            ).apply { shape = GradientDrawable.OVAL }
            setPadding(dp(2), dp(2), dp(2), dp(2))
        }
        (ivSideDevPhoto.parent as? ViewGroup)?.removeView(ivSideDevPhoto)
        ivSideDevPhoto.layoutParams = FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT,
            FrameLayout.LayoutParams.MATCH_PARENT
        )
        avatarRing.addView(ivSideDevPhoto)

        val profTextCol = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        (tvSideDevName.parent as? ViewGroup)?.removeView(tvSideDevName)
        tvSideDevName.apply {
            setTextColor(Color.WHITE)
            textSize = 15.8f
            setTypeface(null, Typeface.BOLD)
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        }
        val sideNameRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        sideNameRow.addView(tvSideDevName)
        if (sideVerDrawable != null) {
            sideNameRow.addView(ImageView(this).apply {
                layoutParams = LinearLayout.LayoutParams(dp(15), dp(15)).apply { marginStart = dp(5) }
                setImageDrawable(sideVerDrawable)
            })
        }

        // Compact Line 2: @Handle + ULTRA + Sleek Feather-Light [🎓 Class 12] Icon Chip (Zero heavy pill!)
        (tvSideDevHandle.parent as? ViewGroup)?.removeView(tvSideDevHandle)
        tvSideDevHandle.apply {
            setTextColor(Color.parseColor("#BAE6FD"))
            textSize = 10.8f
            maxLines = 1
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        }
        val handlePlanRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(4) }
        }
        handlePlanRow.addView(tvSideDevHandle)
        handlePlanRow.addView(TextView(this).apply {
            text = planLabel
            setTextColor(planCol)
            textSize = 8.4f; setTypeface(null, Typeface.BOLD); letterSpacing = 0.07f
            background = GradientDrawable().apply {
                cornerRadius = dp(6).toFloat()
                setColor(Color.argb(38, Color.red(planCol), Color.green(planCol), Color.blue(planCol)))
            }
            setPadding(dp(5), dp(2), dp(5), dp(2))
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { marginStart = dp(5) }
        })

        // Feather-Light Inline Class 12 / Medical Chip with crisp Graduation-Cap Vector Icon!
        val modeChipWrap = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = GradientDrawable().apply {
                cornerRadius = dp(8).toFloat()
                setColor(Color.parseColor("#22DDD6FE"))
                setStroke(dp(1), Color.parseColor("#44DDD6FE"))
            }
            setPadding(dp(6), dp(2), dp(6), dp(2))
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                marginStart = dp(5)
            }
        }
        modeChipWrap.addView(makeVectorIcon("grad_cap", 11, Color.parseColor("#DDD6FE"), 2.0f).apply {
            (layoutParams as LinearLayout.LayoutParams).marginEnd = dp(4)
        })
        (tvSideModeBadge.parent as? ViewGroup)?.removeView(tvSideModeBadge)
        tvSideModeBadge.apply {
            text = if (isMedicalMode()) "Medical" else "Class 12"
            setTextColor(Color.parseColor("#DDD6FE"))
            textSize = 8.6f
            setTypeface(null, Typeface.BOLD)
            background = null
            setPadding(0, 0, 0, 0)
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        }
        modeChipWrap.addView(tvSideModeBadge)
        handlePlanRow.addView(modeChipWrap)

        profTextCol.addView(sideNameRow)
        profTextCol.addView(handlePlanRow)
        profTop.addView(avatarRing)
        profTop.addView(profTextCol)
        profileCard.addView(profTop)

        // Clickable Member ID + Email Bar (NO "#" + Animated Fill-Sweep & Checkmark Copy Pill!)
        val idStrip = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = GradientDrawable().apply {
                cornerRadius = dp(13).toFloat()
                setColor(Color.parseColor("#16FFFFFF"))
                setStroke(dp(1), Color.parseColor("#24BAE6FD"))
            }
            setPadding(dp(10), dp(7), dp(8), dp(7))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(11) }
        }
        val idCol = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp(6) }
        }
        if (userEmail.isNotBlank()) {
            idCol.addView(TextView(this).apply {
                text = userEmail
                setTextColor(Color.parseColor("#CBD5E1")); textSize = 10f
                maxLines = 1; ellipsize = TextUtils.TruncateAt.END
            })
        } else {
            idCol.addView(TextView(this).apply {
                text = "NovaPulse Member"
                setTextColor(Color.parseColor("#9DA8BF")); textSize = 10f
            })
        }
        idStrip.addView(idCol)
        idStrip.addView(makeAnimatedIdCopyPill(memberIdCode, compact = true))
        profileCard.addView(idStrip)

        // Bio Tagline cleanly removed from Sidebar (kept hidden for safe binding)
        (tvSideDevBio.parent as? ViewGroup)?.removeView(tvSideDevBio)
        tvSideDevBio.visibility = View.GONE

        content.addView(profileCard)

        // 2B. BOX 2 — SEPARATE SLIM ROUNDED PILL ("GOL PATLA") STATS CAPSULE (Clean Box Cut below ID!)
        val statsPillBox = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = makeBentoGlassBg(26, "#32BAE6FD", "#16BAE6FD")
            elevation = dp(4).toFloat()
            setPadding(dp(8), dp(9), dp(8), dp(9))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(9) }
        }
        fun makeStatCell(label: String, valueColor: String): Pair<LinearLayout, TextView> {
            val cell = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            }
            val tvVal = TextView(this).apply {
                text = "0"; setTextColor(Color.parseColor(valueColor)); textSize = 14.5f; setTypeface(null, Typeface.BOLD)
                gravity = Gravity.CENTER
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            }
            val tvLbl = TextView(this).apply {
                text = label; setTextColor(Color.parseColor("#9DA8BF")); textSize = 9.2f
                gravity = Gravity.CENTER
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            }
            cell.addView(tvVal); cell.addView(tvLbl)
            return cell to tvVal
        }
        fun makeVDiv() = View(this).apply {
            layoutParams = LinearLayout.LayoutParams(dp(1), dp(22))
            setBackgroundColor(Color.parseColor("#24FFFFFF"))
        }
        val (stDaysBox, stDaysVal) = makeStatCell("Exam Days", "#FDE68A")
        val (stLikedBox, stLikedVal) = makeStatCell("Liked", "#FBCFE8")
        val (stLocalBox, stLocalVal) = makeStatCell("Local", "#BAE6FD")
        tvSideStatDays = stDaysVal
        tvSideStatLiked = stLikedVal
        tvSideStatLocal = stLocalVal
        statsPillBox.addView(stDaysBox); statsPillBox.addView(makeVDiv())
        statsPillBox.addView(stLikedBox); statsPillBox.addView(makeVDiv())
        statsPillBox.addView(stLocalBox)
        content.addView(statsPillBox)

        // 3. Soft Pastel Quick Focus Presets Bar (Exam • Night • Chill)
        content.addView(TextView(this).apply {
            text = "FOCUS PRESETS"
            setTextColor(Color.parseColor("#7E889F")); textSize = 9.5f; setTypeface(null, Typeface.BOLD); letterSpacing = 0.14f
            setPadding(dp(4), dp(14), 0, dp(7))
        })
        val presetsRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        }
        fun makePresetPill(label: String, iconKind: String, accentHex: String, onClick: () -> Unit): LinearLayout {
            val acc = Color.parseColor(accentHex)
            return LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER
                background = GradientDrawable().apply {
                    cornerRadius = dp(14).toFloat()
                    setColor(Color.argb(30, Color.red(acc), Color.green(acc), Color.blue(acc)))
                    setStroke(dp(1), Color.argb(72, Color.red(acc), Color.green(acc), Color.blue(acc)))
                }
                setPadding(dp(6), dp(9), dp(6), dp(9))
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                addView(makeVectorIcon(iconKind, 13, acc).apply { (layoutParams as LinearLayout.LayoutParams).marginEnd = dp(5) })
                addView(TextView(this@MainActivity).apply {
                    text = label; setTextColor(Color.WHITE); textSize = 11f; setTypeface(null, Typeface.BOLD)
                })
                setOnClickListener { onClick() }
                applyTactileSpring(this, 0.94f)
            }
        }
        val pExam = makePresetPill("Exam", "sparkle", "#BAE6FD") {
            prefs.showAnime = false; prefs.keepScreenAwake = true; prefs.smartGlowEnabled = true
            prefs.nightShieldEnabled = false; prefs.ghostModeEnabled = false
            notifyOverlayRefresh(); syncUiState(); closeSidebar()
            Toast.makeText(this, "Exam Focus preset applied", Toast.LENGTH_SHORT).show()
        }.apply { (layoutParams as LinearLayout.LayoutParams).marginEnd = dp(6) }

        val pNight = makePresetPill("Night", "clock", "#DDD6FE") {
            prefs.nightShieldEnabled = true; prefs.ghostModeEnabled = true; prefs.keepScreenAwake = true
            notifyOverlayRefresh(); syncUiState(); closeSidebar()
            Toast.makeText(this, "Night Reading preset applied", Toast.LENGTH_SHORT).show()
        }.apply { (layoutParams as LinearLayout.LayoutParams).marginEnd = dp(6) }

        val pMusic = makePresetPill("Chill", "music", "#A7F3D0") {
            prefs.showAnime = true; prefs.smartGlowEnabled = true
            prefs.nightShieldEnabled = false; prefs.ghostModeEnabled = false
            notifyOverlayRefresh(); syncUiState(); closeSidebar()
            Toast.makeText(this, "Music Chill preset applied", Toast.LENGTH_SHORT).show()
        }
        presetsRow.addView(pExam); presetsRow.addView(pNight); presetsRow.addView(pMusic)
        content.addView(presetsRow)

        // 4. iOS-Style Grouped Frosted Glass Menu Containers (ZERO cluttered stacked boxes!)
        fun addGroupedSection(headerText: String, items: List<Triple<Pair<String, String>, Pair<String, String>, () -> Unit>>) {
            content.addView(TextView(this).apply {
                text = headerText
                setTextColor(Color.parseColor("#7E889F")); textSize = 9.5f; setTypeface(null, Typeface.BOLD); letterSpacing = 0.14f
                setPadding(dp(4), dp(14), 0, dp(6))
            })
            val groupCard = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                background = makeBentoGlassBg(18, "#22FFFFFF", "#12FFFFFF")
                setPadding(dp(10), dp(4), dp(10), dp(4))
            }
            items.forEachIndexed { idx, (titles, iconMeta, action) ->
                val (title, subtitle) = titles
                val (iconKind, accentHex) = iconMeta
                val acc = Color.parseColor(accentHex)
                val row = LinearLayout(this).apply {
                    orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                    setPadding(dp(2), dp(9), dp(2), dp(9))
                    setOnClickListener { closeSidebar(); action() }
                }
                val iconBox = FrameLayout(this).apply {
                    layoutParams = LinearLayout.LayoutParams(dp(32), dp(32)).apply { marginEnd = dp(10) }
                    background = GradientDrawable().apply {
                        cornerRadius = dp(10).toFloat()
                        setColor(Color.argb(34, Color.red(acc), Color.green(acc), Color.blue(acc)))
                    }
                    addView(ImageView(this@MainActivity).apply {
                        layoutParams = FrameLayout.LayoutParams(dp(16), dp(16), Gravity.CENTER)
                        setImageDrawable(VectorGlyphDrawable(iconKind, acc, 2.0f))
                    })
                }
                val tCol = LinearLayout(this).apply {
                    orientation = LinearLayout.VERTICAL
                    layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                }
                tCol.addView(TextView(this).apply {
                    text = title; setTextColor(Color.WHITE); textSize = 12.8f; setTypeface(null, Typeface.BOLD)
                })
                tCol.addView(TextView(this).apply {
                    text = subtitle; setTextColor(Color.parseColor("#8B95AC")); textSize = 10f
                })
                row.addView(iconBox); row.addView(tCol)
                row.addView(makeVectorIcon("chevron_right", 14, Color.parseColor("#64748B"), 2.1f))
                applyTactileSpring(row, 0.97f)
                groupCard.addView(row)
                if (idx < items.lastIndex) {
                    groupCard.addView(View(this).apply {
                        layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(1)).apply { marginStart = dp(42) }
                        setBackgroundColor(Color.parseColor("#12FFFFFF"))
                    })
                }
            }
            content.addView(groupCard)
        }

        // Switch Mode button moved to Settings (removed from Sidebar for ultra-clean layout!)
        (btnSideSwitchMode.parent as? ViewGroup)?.removeView(btnSideSwitchMode)
        btnSideSwitchMode.visibility = View.GONE

        addGroupedSection(
            "WORKSPACE",
            listOf(
                Triple("Widgets & Style Studio" to "36 widgets, Color Wheel & Editors", "grid" to "#FDE68A") { switchTab(5) },
                Triple("Live Music Rooms" to "Listen together in real-time sync", "music" to "#BAE6FD") { openLiveRoomsAndRadio(0) },
                Triple("Notification Inbox" to "Announcements, tags & live timers", "bell" to "#DDD6FE") { openNotificationInbox() },
                Triple("Open PDF Document" to "Jump straight into HD PDF Reader", "pdf_doc" to "#FBCFE8") { pdfLibraryPicker.launch(arrayOf("application/pdf")) }
            )
        )

        addGroupedSection(
            "STUDY TOOLS",
            listOf(
                Triple("Class 12 Formula Bank" to "Quick Physics, Chem & Math lookup", "sparkle" to "#DDD6FE") { showFormulaBankDialog() },
                Triple("Quick Rough Scratchpad" to "Fast rough notes & revision points", "notes_clean" to "#FDE68A") { showScratchpadDialog() },
                Triple("Satellite Live Weather" to "AQI, 24H hourly & 7-day forecast", "clock" to "#BAE6FD") { showDetailedWeatherDialog() }
            )
        )

        addGroupedSection(
            "PLAN & SYSTEM",
            listOf(
                Triple("NovaMusic Plans" to "Lite • Plus • Pro • Ultra (Lifetime)", "star" to "#FDE68A") {
                    NovaPremiumSystem.openPremiumPlansDialog(this) {
                        syncCloudAuthUiState()
                        if (widgetGalleryBuilt) { widgetPreviewCache.evictAll(); renderWidgetStudioCards() }
                        refreshWidgetsAsync(force = true)
                    }
                },
                Triple("Widget Watermark" to "Hide or customize widget brand text", "sparkle" to "#A7F3D0") {
                    NovaPremiumSystem.showWatermarkEditorDialog(this) {
                        widgetPreviewCache.evictAll(); refreshWidgetsAsync(force = true)
                        if (widgetGalleryBuilt) renderWidgetStudioCards()
                    }
                },
                Triple("Help & User Guide" to "Tips for widgets, rooms & alerts", "star" to "#A7F3D0") { openHelpSection() },
                Triple("Check for Update" to "Installed: v${NovaCloudHub.getInstalledVersionName(this)}", "download" to "#BAE6FD") {
                    NovaCloudHub.checkForAppUpdate(this, silentOnLatest = false)
                },
                Triple("App Settings" to "Profile, Permissions & Anti-Kill", "settings_gear" to "#BAE6FD") { switchTab(4) }
            )
        )

        // Admin Shortcuts (Soft Pastel Gold & Mint Pills — Strictly Admin Only)
        val btnAdminPremSide = TextView(this).apply {
            tag = "sidebar_admin_premium_btn"
            text = "Manage User Premium (Grant / Revoke)"
            setTextColor(Color.parseColor("#064E3B"))
            textSize = 12f; setTypeface(null, Typeface.BOLD); gravity = Gravity.CENTER
            visibility = if (NovaPremiumSystem.isAdminUser()) View.VISIBLE else View.GONE
            background = GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT,
                intArrayOf(Color.parseColor("#A7F3D0"), Color.parseColor("#BAE6FD"))
            ).apply { cornerRadius = dp(14).toFloat() }
            setPadding(dp(12), dp(11), dp(12), dp(11))
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(12) }
            setOnClickListener { closeSidebar(); openAdminPremiumManager() }
        }
        applyTactileSpring(btnAdminPremSide, 0.95f)
        btnSideAdminPremium = btnAdminPremSide
        content.addView(btnAdminPremSide)

        val btnAdminSide = TextView(this).apply {
            tag = "sidebar_admin_btn"
            text = "★  Admin Control Center"
            setTextColor(Color.parseColor("#422006"))
            textSize = 12.5f; setTypeface(null, Typeface.BOLD); gravity = Gravity.CENTER
            visibility = if (NovaCloudHub.isCurrentUserAdmin()) View.VISIBLE else View.GONE
            background = GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT,
                intArrayOf(Color.parseColor("#FEF08A"), Color.parseColor("#FDE68A"))
            ).apply { cornerRadius = dp(14).toFloat() }
            setPadding(dp(12), dp(11), dp(12), dp(11))
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(8) }
            setOnClickListener { closeSidebar(); openAdminPanel() }
        }
        applyTactileSpring(btnAdminSide, 0.95f)
        btnSideAdmin = btnAdminSide
        content.addView(btnAdminSide)

        // Compact Footer Links (Terms • About)
        val footRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(14) }
        }
        footRow.addView(TextView(this).apply {
            text = "Terms & Privacy"; setTextColor(Color.parseColor("#8B95AC")); textSize = 11f
            setPadding(dp(10), dp(6), dp(10), dp(6))
            setOnClickListener { closeSidebar(); showTermsDialog(mandatory = false) }
        })
        footRow.addView(TextView(this).apply { text = "•"; setTextColor(Color.parseColor("#475569")); textSize = 11f })
        footRow.addView(TextView(this).apply {
            text = "About NovaPulse"; setTextColor(Color.parseColor("#8B95AC")); textSize = 11f
            setPadding(dp(10), dp(6), dp(10), dp(6))
            setOnClickListener { closeSidebar(); showAboutDeveloperDialog() }
        })
        content.addView(footRow)

        sideScroll.addView(content)
        sidebarPanel.addView(sideScroll)
    }

    /**
     * Builds Top Bar Bell Icon, Admin Lock Button, Notification Inbox, Admin Panel, Help Section,
     * Google Account Settings Card, and Full-Screen Google Sign-In Gate
     */
    private fun setupCloudHubUi() {
        val rootFrame = fullPlayerOverlay.parent as? FrameLayout ?: return

        // 1. Add Bell Icon + Unread Dot & Admin Button into the Floating Glass Header Capsule
        val topBarGroup = findViewById<ViewGroup>(R.id.topHeaderGlassCapsule) ?: (topBarNormal as? ViewGroup)
        if (topBarGroup != null && topBarGroup.findViewWithTag<View>("top_bell_btn") == null) {
            val statusIdx = topBarGroup.indexOfChild(tvTopStatusBadge).let {
                if (it >= 0) it else topBarGroup.childCount
            }

            // Clean Circular Admin Shield Icon (Uniform 34dp glass circle!)
            val adminPill = TextView(this).apply {
                tag = "top_admin_btn"
                text = ""
                gravity = Gravity.CENTER
                visibility = if (NovaCloudHub.isCurrentUserAdmin()) View.VISIBLE else View.GONE
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(Color.parseColor("#1A38BDF8"))
                    setStroke(dp(1), Color.parseColor("#3838BDF8"))
                }
                val shIcon = VectorGlyphDrawable("shield_admin", Color.parseColor("#7DD3FC"), 1.9f).apply {
                    setBounds(0, 0, dp(16), dp(16))
                }
                setCompoundDrawables(shIcon, null, null, null)
                setPadding(dp(9), dp(9), dp(9), dp(9))
                layoutParams = LinearLayout.LayoutParams(dp(34), dp(34)).apply { marginEnd = dp(6) }
                setOnClickListener { openAdminPanel() }
            }
            applyTactileSpring(adminPill, 0.88f)
            btnTopAdmin = adminPill

            // Clean Circular Bell Icon Button (Uniform 34dp glass circle)
            val bellWrap = FrameLayout(this).apply {
                tag = "top_bell_btn"
                layoutParams = LinearLayout.LayoutParams(dp(34), dp(34)).apply { marginEnd = dp(6) }
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(Color.parseColor("#1AFFFFFF"))
                    setStroke(dp(1), Color.parseColor("#26FFFFFF"))
                }
                addView(ImageView(this@MainActivity).apply {
                    layoutParams = FrameLayout.LayoutParams(dp(16), dp(16), Gravity.CENTER)
                    setImageDrawable(VectorGlyphDrawable("bell", Color.WHITE, 1.95f))
                })
                setOnClickListener { openNotificationInbox() }
            }
            applyTactileSpring(bellWrap, 0.88f)
            val unreadDot = TextView(this).apply {
                text = "1"
                setTextColor(Color.WHITE)
                textSize = 8.5f
                setTypeface(null, Typeface.BOLD)
                gravity = Gravity.CENTER
                visibility = View.GONE
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(Color.parseColor("#EF4444"))
                    setStroke(dp(1), Color.parseColor("#090A0D"))
                }
                layoutParams = FrameLayout.LayoutParams(dp(15), dp(15), Gravity.TOP or Gravity.END)
            }
            bellWrap.addView(unreadDot)
            btnTopBell = bellWrap
            tvBellUnreadBadge = unreadDot

            // Sleek Micro Plan Tag tucked neatly right beside "Class 12" under NovaPulse (Zero header crowding!)
            val premPill = TextView(this).apply {
                tag = "top_premium_btn"
                text = "ULTRA"
                setTextColor(Color.parseColor("#7DD3FC"))
                textSize = 8.8f
                setTypeface(null, Typeface.BOLD)
                letterSpacing = 0.08f
                gravity = Gravity.CENTER
                background = GradientDrawable().apply {
                    cornerRadius = dp(6).toFloat()
                    setColor(Color.parseColor("#1D38BDF8"))
                }
                setPadding(dp(6), dp(2), dp(6), dp(2))
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { marginStart = dp(6) }
                setOnClickListener {
                    NovaPremiumSystem.openPremiumPlansDialog(
                        activity = this@MainActivity,
                        onOpenAdminGrant = if (NovaPremiumSystem.isAdminUser()) { { openAdminPremiumManager() } } else null
                    ) {
                        syncCloudAuthUiState()
                        if (widgetGalleryBuilt) { widgetPreviewCache.evictAll(); renderWidgetStudioCards() }
                        refreshWidgetsAsync(force = true)
                    }
                }
            }
            applyTactileSpring(premPill, 0.92f)
            btnTopPremium = premPill

            val titleCol = tvTopModeBadge.parent as? LinearLayout
            if (titleCol != null && titleCol.findViewWithTag<View>("top_sub_inline_row") == null) {
                val badgeIdx = titleCol.indexOfChild(tvTopModeBadge)
                titleCol.removeView(tvTopModeBadge)
                val subRow = LinearLayout(this).apply {
                    tag = "top_sub_inline_row"
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT)
                }
                subRow.addView(tvTopModeBadge)
                subRow.addView(premPill)
                titleCol.addView(subRow, badgeIdx.coerceAtLeast(0))
            } else {
                topBarGroup.addView(premPill, statusIdx)
            }

            topBarGroup.addView(adminPill, statusIdx)
            topBarGroup.addView(bellWrap, statusIdx + 1)
        }

        // 2. Settings Account card is built lazily on first Settings tab open

        // 3. Register lightweight Music Room status listener + lazy-inflate overlays only when opened
        NovaLiveHub.setRoomStatusListener {
            val activeRoom = NovaLiveHub.getActiveRoom()
            tvMusicLiveRoomBadge?.let { tv ->
                if (activeRoom != null) {
                    val mode = if (activeRoom.locked) "🔒 Locked" else "🔓 Open"
                    tv.text = "● Room: ${activeRoom.name} (${activeRoom.memberCount} live)"
                    tv.setTextColor(Color.parseColor("#4ADE80"))
                } else {
                    tv.text = "Endless Studio Stream"
                    tv.setTextColor(Color.parseColor("#94A3B8"))
                }
            }
        }

        if (loginOverlay == null) {
            loginOverlay = NovaCloudHub.buildGoogleLoginOverlay(
                activity = this,
                rootFrame = rootFrame,
                onLaunchGoogleSignIn = {
                    val signInIntent = NovaCloudHub.buildGoogleSignInIntent(this)
                    if (signInIntent != null) {
                        googleSignInLauncher.launch(signInIntent)
                    } else {
                        Toast.makeText(this, "Google Sign-In unavailable on this device", Toast.LENGTH_LONG).show()
                    }
                }
            )
        }

        syncCloudAuthUiState()
    }

    private fun injectCloudAccountCardIntoSettings() {
        val permCard = (tvPermStatus.parent as? View)?.parent as? ViewGroup ?: return
        val settingsInner = (permCard.parent as? LinearLayout) ?: (tvPermStatus.parent as? LinearLayout) ?: return
        if (settingsInner.findViewWithTag<View>("settings_cloud_account_card") != null) return

        val card = LinearLayout(this).apply {
            tag = "settings_cloud_account_card"
            orientation = LinearLayout.VERTICAL
            setBackgroundResource(R.drawable.bg_glass_card)
            setPadding(dp(14), dp(14), dp(14), dp(14))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(12) }
        }

        val topRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val tvHead = TextView(this).apply {
            text = "Google Account & Cloud Sync"
            setTextColor(Color.parseColor("#7DD3FC"))
            textSize = 14.5f
            setTypeface(null, Typeface.BOLD)
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        val tvRole = TextView(this).apply {
            text = "MEMBER"
            setTextColor(Color.parseColor("#7DD3FC"))
            textSize = 10f
            setTypeface(null, Typeface.BOLD)
            background = GradientDrawable().apply {
                cornerRadius = dp(10).toFloat()
                setColor(Color.parseColor("#152B49"))
                setStroke(dp(1), Color.parseColor("#38BDF8"))
            }
            setPadding(dp(8), dp(3), dp(8), dp(3))
        }
        tvSettingsAccountRole = tvRole
        topRow.addView(tvHead)
        topRow.addView(tvRole)

        val tvAccInfo = TextView(this).apply {
            text = "Not signed in"
            setTextColor(Color.parseColor("#CBD5E1"))
            textSize = 12f
            setPadding(0, dp(6), 0, dp(10))
        }
        tvSettingsAccountSummary = tvAccInfo

        val btnRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        }
        val btnHelpCenter = makeSettingsPillBtn("Help & User Guide") {
            openHelpSection()
        }.apply {
            (layoutParams as LinearLayout.LayoutParams).marginEnd = dp(6)
        }
        val btnSignOut = makeSettingsPillBtn("Sign Out / Switch") {
            NovaCloudHub.signOut(this) {
                syncCloudAuthUiState()
                loginOverlay?.visibility = View.VISIBLE
                Toast.makeText(this, "Signed out", Toast.LENGTH_SHORT).show()
            }
        }.apply {
            (layoutParams as LinearLayout.LayoutParams).marginStart = dp(6)
        }
        btnRow.addView(btnHelpCenter)
        btnRow.addView(btnSignOut)

        val btnCheckUpdate = TextView(this).apply {
            text = "Check for Update  (v${NovaCloudHub.getInstalledVersionName(this@MainActivity)})"
            setTextColor(Color.parseColor("#7DD3FC"))
            textSize = 12f
            setTypeface(null, Typeface.BOLD)
            gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                cornerRadius = dp(12).toFloat()
                setColor(Color.parseColor("#990A2444"))
                setStroke(dp(1), Color.parseColor("#6638BDF8"))
            }
            setPadding(dp(10), dp(10), dp(10), dp(10))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(8) }
            setOnClickListener { NovaCloudHub.checkForAppUpdate(this@MainActivity, silentOnLatest = false) }
        }

        card.addView(topRow)
        card.addView(tvAccInfo)
        card.addView(btnRow)
        card.addView(btnCheckUpdate)
        settingsInner.addView(card, 0)
    }

    private fun hideSoftKeyboard() {
        try {
            val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager ?: return
            val target = currentFocus ?: window.decorView
            target.clearFocus()
            imm.hideSoftInputFromWindow(target.windowToken, 0)
        } catch (_: Throwable) {
        }
    }

    private fun ensureInboxOverlay(): FrameLayout? {
        inboxOverlay?.let { return it }
        val rootFrame = fullPlayerOverlay.parent as? FrameLayout ?: return null
        val makeBack: (() -> Unit) -> View = { onBack -> makeCircleVectorBtn("back", Color.WHITE, onBack) }
        val (ov, renderFn) = NovaCloudHub.buildNotificationInboxOverlay(
            activity = this,
            rootFrame = rootFrame,
            insertBefore = fullPlayerOverlay,
            makeBackBtn = makeBack,
            onClose = { closeNotificationInbox() }
        )
        inboxOverlay = ov
        refreshInboxFn = renderFn
        return ov
    }

    private fun ensureAdminOverlay(): FrameLayout? {
        adminOverlay?.let { return it }
        val rootFrame = fullPlayerOverlay.parent as? FrameLayout ?: return null
        val makeBack: (() -> Unit) -> View = { onBack -> makeCircleVectorBtn("back", Color.WHITE, onBack) }
        val (ov, refreshFn) = NovaCloudHub.buildAdminPanelOverlay(
            activity = this,
            rootFrame = rootFrame,
            insertBefore = fullPlayerOverlay,
            makeBackBtn = makeBack,
            onTestApiUrl = { url, cb -> NovaMusicEngine.testApiMirror(url, cb) },
            onPickPdfFile = { onPicked ->
                pendingAdminPdfCallback = onPicked
                adminPyqPdfPicker.launch(arrayOf("application/pdf"))
            },
            onPickNewsPhoto = { onPicked ->
                pendingAdminNewsPhotoCallback = onPicked
                adminNewsPhotoPicker.launch(arrayOf("image/*"))
            },
            onOpenNewsLink = { url -> openNewsAdLink(url) },
            onClose = { closeAdminPanel() }
        )
        // Inject 1-Tap "Manage User Premium (₹49 / ₹99 / ₹499 / ₹9999)" Banner right inside Admin Panel!
        try {
            fun findScrollLinear(v: View): LinearLayout? {
                if (v is ScrollView) {
                    val ch = v.getChildAt(0)
                    if (ch is LinearLayout) return ch
                }
                if (v is ViewGroup) {
                    for (i in 0 until v.childCount) {
                        val hit = findScrollLinear(v.getChildAt(i))
                        if (hit != null) return hit
                    }
                }
                return null
            }
            val adminScrollCol = findScrollLinear(ov)
            if (adminScrollCol != null && adminScrollCol.findViewWithTag<View>("admin_prem_inject_btn") == null) {
                val btnPremMgr = TextView(this).apply {
                    tag = "admin_prem_inject_btn"
                    text = "★  GIVE PREMIUM  (Nova Lite / Plus / Pro / Ultra)"
                    setTextColor(Color.parseColor("#040915"))
                    textSize = 12.5f
                    setTypeface(null, Typeface.BOLD)
                    gravity = Gravity.CENTER
                    background = GradientDrawable(
                        GradientDrawable.Orientation.LEFT_RIGHT,
                        intArrayOf(Color.parseColor("#FDE047"), Color.parseColor("#34D399"))
                    ).apply { cornerRadius = dp(16).toFloat() }
                    setPadding(dp(14), dp(13), dp(14), dp(13))
                    layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT
                    ).apply { topMargin = dp(6); bottomMargin = dp(12) }
                    setOnClickListener { openAdminPremiumManager() }
                }
                adminScrollCol.addView(btnPremMgr, 0)

                // Inject Admin Exam Schedule Name & Past-Schedules Archive Manager right below Give Premium!
                val examAdminCard = LinearLayout(this).apply {
                    tag = "admin_exam_schedule_mgr_card"
                    orientation = LinearLayout.VERTICAL
                    background = makeBentoGlassBg(20, "#44BAE6FD", "#16BAE6FD")
                    setPadding(dp(14), dp(13), dp(14), dp(13))
                    layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT
                    ).apply { bottomMargin = dp(12) }
                }
                examAdminCard.addView(TextView(this).apply {
                    text = "EXAM SCHEDULE & ARCHIVE MANAGER"
                    setTextColor(Color.parseColor("#BAE6FD"))
                    textSize = 10.5f; setTypeface(null, Typeface.BOLD); letterSpacing = 0.11f
                })
                examAdminCard.addView(TextView(this).apply {
                    text = "Set active exam name (e.g. 1st Pre-Board, 2nd Pre-Board, Board Final) & archive old schedules."
                    setTextColor(Color.parseColor("#9DA8BF"))
                    textSize = 10.8f; setPadding(0, dp(3), 0, dp(9))
                })
                val etAdminExamName = EditText(this).apply {
                    hint = "Active Schedule Name (e.g. 1st Pre-Board Exam)"
                    setText(getActiveExamScheduleName())
                    setTextColor(Color.WHITE); setHintTextColor(Color.parseColor("#64748B")); textSize = 12.8f
                    setSingleLine(true)
                    background = GradientDrawable().apply {
                        cornerRadius = dp(14).toFloat(); setColor(Color.parseColor("#18FFFFFF")); setStroke(dp(1), Color.parseColor("#35BAE6FD"))
                    }
                    setPadding(dp(13), dp(10), dp(13), dp(10))
                    layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(8) }
                }
                examAdminCard.addView(etAdminExamName)

                val admRow1 = LinearLayout(this).apply {
                    orientation = LinearLayout.HORIZONTAL
                    layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(7) }
                }
                val btnSaveExamName = TextView(this).apply {
                    text = "Save Exam Name"; setTextColor(Color.parseColor("#090D16")); textSize = 11.8f; setTypeface(null, Typeface.BOLD); gravity = Gravity.CENTER
                    background = GradientDrawable().apply { cornerRadius = dp(13).toFloat(); setColor(Color.parseColor("#BAE6FD")) }
                    setPadding(dp(10), dp(10), dp(10), dp(10))
                    layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.15f).apply { marginEnd = dp(7) }
                    setOnClickListener {
                        val nm = etAdminExamName.text.toString().trim()
                        if (nm.isNotBlank()) {
                            setActiveExamScheduleNameLocal(nm)
                            pushExamMetaToCloudAsync()
                            renderHomeExamSheetList(force = true)
                            Toast.makeText(this@MainActivity, "Active schedule synced: $nm", Toast.LENGTH_SHORT).show()
                        }
                    }
                }
                val btnAdmAddPaper = TextView(this).apply {
                    text = "+ Add Paper"; setTextColor(Color.WHITE); textSize = 11.8f; setTypeface(null, Typeface.BOLD); gravity = Gravity.CENTER
                    background = GradientDrawable().apply { cornerRadius = dp(13).toFloat(); setColor(Color.parseColor("#1DFFFFFF")); setStroke(dp(1), Color.parseColor("#35FFFFFF")) }
                    setPadding(dp(10), dp(10), dp(10), dp(10))
                    layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 0.9f)
                    setOnClickListener { showAddExamSheetDialog() }
                }
                applyTactileSpring(btnSaveExamName, 0.94f); applyTactileSpring(btnAdmAddPaper, 0.94f)
                admRow1.addView(btnSaveExamName); admRow1.addView(btnAdmAddPaper)
                examAdminCard.addView(admRow1)

                val admRow2 = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
                val btnAdmArchive = TextView(this).apply {
                    text = "Archive & Start New"; setTextColor(Color.parseColor("#FDE68A")); textSize = 11.5f; setTypeface(null, Typeface.BOLD); gravity = Gravity.CENTER
                    background = GradientDrawable().apply { cornerRadius = dp(13).toFloat(); setColor(Color.parseColor("#24FDE68A")); setStroke(dp(1), Color.parseColor("#48FDE68A")) }
                    setPadding(dp(10), dp(10), dp(10), dp(10))
                    layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.15f).apply { marginEnd = dp(7) }
                    setOnClickListener {
                        showArchiveAndStartNewDialog {
                            etAdminExamName.setText(getActiveExamScheduleName())
                        }
                    }
                }
                val btnAdmViewOld = TextView(this).apply {
                    text = "Past Schedules"; setTextColor(Color.parseColor("#A7F3D0")); textSize = 11.5f; setTypeface(null, Typeface.BOLD); gravity = Gravity.CENTER
                    background = GradientDrawable().apply { cornerRadius = dp(13).toFloat(); setColor(Color.parseColor("#22A7F3D0")); setStroke(dp(1), Color.parseColor("#44A7F3D0")) }
                    setPadding(dp(10), dp(10), dp(10), dp(10))
                    layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 0.9f)
                    setOnClickListener { showPastExamSchedulesSheet() }
                }
                applyTactileSpring(btnAdmArchive, 0.94f); applyTactileSpring(btnAdmViewOld, 0.94f)
                admRow2.addView(btnAdmArchive); admRow2.addView(btnAdmViewOld)
                examAdminCard.addView(admRow2)

                adminScrollCol.addView(examAdminCard, 1)
            }
        } catch (_: Throwable) {
        }
        adminOverlay = ov
        refreshAdminFn = refreshFn
        return ov
    }

    private fun ensureAdminPremiumOverlay(): FrameLayout? {
        adminPremiumOverlay?.let { return it }
        val rootFrame = fullPlayerOverlay.parent as? FrameLayout ?: return null
        val makeBack: (() -> Unit) -> View = { onBack -> makeCircleVectorBtn("back", Color.WHITE, onBack) }
        val (ov, refreshFn) = NovaPremiumSystem.buildAdminPremiumManagerOverlay(
            activity = this,
            rootFrame = rootFrame,
            insertBefore = fullPlayerOverlay,
            makeBackBtn = makeBack,
            onPremiumChanged = {
                syncCloudAuthUiState()
                widgetPreviewCache.evictAll()
                if (widgetGalleryBuilt) renderWidgetStudioCards()
                refreshWidgetsAsync(force = true)
            },
            onClose = { closeAdminPremiumManager() }
        )
        adminPremiumOverlay = ov
        refreshAdminPremiumFn = refreshFn
        return ov
    }

    private fun openAdminPremiumManager() {
        hideSoftKeyboard()
        if (!NovaPremiumSystem.isAdminUser()) {
            Toast.makeText(this, "Admin access restricted", Toast.LENGTH_SHORT).show()
            return
        }
        val ov = ensureAdminPremiumOverlay() ?: return
        refreshAdminPremiumFn?.invoke()
        ov.visibility = View.VISIBLE
        ov.alpha = 0f
        ov.animate().alpha(1f).setDuration(180L).start()
    }

    private fun closeAdminPremiumManager() {
        val ov = adminPremiumOverlay ?: return
        if (ov.visibility != View.VISIBLE) return
        ov.animate().alpha(0f).setDuration(150L).withEndAction { ov.visibility = View.GONE }.start()
    }

    private fun ensureHelpOverlay(): FrameLayout? {
        helpOverlay?.let { return it }
        val rootFrame = fullPlayerOverlay.parent as? FrameLayout ?: return null
        val makeBack: (() -> Unit) -> View = { onBack -> makeCircleVectorBtn("back", Color.WHITE, onBack) }
        val ov = NovaCloudHub.buildHelpOverlay(
            activity = this,
            rootFrame = rootFrame,
            insertBefore = fullPlayerOverlay,
            makeBackBtn = makeBack,
            onClose = { closeHelpSection() }
        )
        helpOverlay = ov
        return ov
    }

    private fun ensureLiveRoomsOverlay(): FrameLayout? {
        liveRoomsOverlay?.let { return it }
        val rootFrame = fullPlayerOverlay.parent as? FrameLayout ?: return null
        val makeBack: (() -> Unit) -> View = { onBack -> makeCircleVectorBtn("back", Color.WHITE, onBack) }
        val (ov, selectFn, refreshFn) = NovaLiveHub.buildLiveRoomsAndRadioOverlay(
            activity = this,
            rootFrame = rootFrame,
            insertBefore = fullPlayerOverlay,
            makeBackBtn = makeBack,
            onClose = { closeLiveRoomsAndRadio() },
            onPickSongInMusicTab = {
                closeLiveRoomsAndRadio()
                switchTab(2)
                Toast.makeText(this, "Play any online song — it syncs live to your room!", Toast.LENGTH_SHORT).show()
            }
        )
        liveRoomsSheetCard = ov.findViewWithTag("nova_rooms_sheet_card") as? LinearLayout
        liveRoomsOverlay = ov
        selectLiveHubSectionFn = selectFn
        refreshLiveHubFn = refreshFn
        return ov
    }

    private fun openNotificationInbox() {
        hideSoftKeyboard()
        val ov = ensureInboxOverlay() ?: return
        NovaCloudHub.markAllNotificationsRead(this)
        refreshInboxFn?.invoke()
        ov.visibility = View.VISIBLE
        ov.alpha = 0f
        ov.animate().alpha(1f).setDuration(180L).start()
        mainHandler.removeCallbacks(inboxTimerTicker)
        mainHandler.post(inboxTimerTicker)
    }

    private fun closeNotificationInbox() {
        mainHandler.removeCallbacks(inboxTimerTicker)
        val ov = inboxOverlay ?: return
        if (ov.visibility != View.VISIBLE) return
        ov.animate().alpha(0f).setDuration(150L).withEndAction { ov.visibility = View.GONE }.start()
    }

    private fun openAdminPanel() {
        hideSoftKeyboard()
        if (!NovaCloudHub.isCurrentUserAdmin()) {
            Toast.makeText(this, "Admin access restricted", Toast.LENGTH_SHORT).show()
            return
        }
        val ov = ensureAdminOverlay() ?: return
        refreshAdminFn?.invoke()
        ov.visibility = View.VISIBLE
        ov.alpha = 0f
        ov.animate().alpha(1f).setDuration(180L).start()
    }

    private fun closeAdminPanel() {
        val ov = adminOverlay ?: return
        if (ov.visibility != View.VISIBLE) return
        ov.animate().alpha(0f).setDuration(150L).withEndAction { ov.visibility = View.GONE }.start()
    }

    private fun openHelpSection() {
        hideSoftKeyboard()
        val ov = ensureHelpOverlay() ?: return
        ov.visibility = View.VISIBLE
        ov.alpha = 0f
        ov.animate().alpha(1f).setDuration(180L).start()
    }

    private fun closeHelpSection() {
        val ov = helpOverlay ?: return
        if (ov.visibility != View.VISIBLE) return
        ov.animate().alpha(0f).setDuration(150L).withEndAction { ov.visibility = View.GONE }.start()
    }

    private fun openLiveRoomsAndRadio(sectionIndex: Int) {
        if (!NovaPremiumSystem.canJoinLiveRooms(this)) {
            NovaPremiumSystem.showUpgradePromptDialog(
                activity = this,
                featureTitle = "Live Music Rooms",
                reason = "Listen together in real-time sync with friends! Join Live Rooms with Nova Pro, or Host & Create Rooms with Nova Ultra (Lifetime).",
                recommendedTier = NovaPremiumSystem.TIER_PRO
            ) {
                NovaPremiumSystem.openPremiumPlansDialog(
                    activity = this,
                    onUpdated = { syncCloudAuthUiState() },
                    onOpenAdminGrant = if (NovaPremiumSystem.isAdminUser()) ({ openAdminPremiumManager() }) else null
                )
            }
            return
        }
        hideSoftKeyboard()
        val ov = ensureLiveRoomsOverlay() ?: return
        ov.bringToFront()
        NovaLiveHub.attachDirectoryListeners()
        selectLiveHubSectionFn?.invoke(sectionIndex)
        refreshLiveHubFn?.invoke()
        ov.visibility = View.VISIBLE
        ov.alpha = 0f
        ov.animate().alpha(1f).setDuration(170L).start()
        liveRoomsSheetCard?.let { sheet ->
            sheet.translationY = dp(280).toFloat()
            sheet.animate()
                .translationY(0f)
                .setDuration(235L)
                .setInterpolator(DecelerateInterpolator())
                .start()
        }
    }

    private fun closeLiveRoomsAndRadio() {
        val ov = liveRoomsOverlay ?: return
        if (ov.visibility != View.VISIBLE) return
        liveRoomsSheetCard?.animate()?.translationY(dp(280).toFloat())?.setDuration(165L)?.start()
        ov.animate()
            .alpha(0f)
            .setDuration(170L)
            .withEndAction {
                ov.visibility = View.GONE
                liveRoomsSheetCard?.translationY = 0f
            }
            .start()
    }

    private fun syncCloudAuthUiState() {
        val user = NovaCloudHub.getCurrentUser()
        val isAdmin = NovaCloudHub.isCurrentUserAdmin()

        loginOverlay?.visibility = if (user != null) View.GONE else View.VISIBLE
        btnTopAdmin?.visibility = if (isAdmin) View.VISIBLE else View.GONE
        btnSideAdmin?.visibility = if (isAdmin) View.VISIBLE else View.GONE
        btnSideAdminPremium?.visibility = if (isAdmin) View.VISIBLE else View.GONE
        btnTopPremium?.let { pBtn ->
            val curTier = NovaPremiumSystem.getMusicPlan(this)
            val acc = if (curTier == NovaPremiumSystem.TIER_FREE) Color.parseColor("#38BDF8") else NovaPremiumSystem.getPlanAccentColor(curTier)
            pBtn.text = when (curTier) {
                NovaPremiumSystem.TIER_ULTRA -> "ULTRA"
                NovaPremiumSystem.TIER_PRO -> "PRO"
                NovaPremiumSystem.TIER_PLUS -> "PLUS"
                NovaPremiumSystem.TIER_LITE -> "LITE"
                else -> "FREE"
            }
            pBtn.setTextColor(acc)
            pBtn.background = GradientDrawable().apply {
                cornerRadius = dp(6).toFloat()
                setColor(Color.argb(32, Color.red(acc), Color.green(acc), Color.blue(acc)))
            }
        }
        updateStudioPlanBannerText()
        btnHomeAddExam?.visibility = if (isAdmin) View.VISIBLE else View.GONE
        tabSettings.findViewWithTag<View>("settings_admin_test_notif_btn")?.visibility =
            if (isAdmin) View.VISIBLE else View.GONE
        // Admin coin manager card removed

        val unread = NovaCloudHub.getUnreadNotificationCount(this)
        tvBellUnreadBadge?.let { badge ->
            if (unread > 0) {
                badge.visibility = View.VISIBLE
                badge.text = if (unread > 9) "9+" else unread.toString()
            } else {
                badge.visibility = View.GONE
            }
        }

        if (user != null) {
            val dispName = user.displayName ?: user.email?.substringBefore("@") ?: "Student"
            val mail = user.email ?: ""
            tvSettingsAccountSummary?.text = "$dispName\n$mail"
            tvSettingsAccountRole?.text = if (isAdmin) "ADMIN" else "MEMBER"
            tvSettingsAccountRole?.setTextColor(Color.parseColor(if (isAdmin) "#FDE047" else "#7DD3FC"))
        } else {
            tvSettingsAccountSummary?.text = "Not signed in"
            tvSettingsAccountRole?.text = "GUEST"
        }
    }

    private fun showExamAndGoalConfigDialog() {
        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(14), dp(20), dp(8))
        }
        val etTitle = EditText(this).apply {
            hint = "Exam Name"
            setText(prefs.boardExamTitle)
        }
        var tempMillis = prefs.boardExamDateMillis
        val btnDate = Button(this).apply {
            text = "Target Date: ${prefs.getFormattedExamDate()}"
            isAllCaps = false
            setOnClickListener {
                val cal = Calendar.getInstance().apply { timeInMillis = tempMillis }
                DatePickerDialog(
                    this@MainActivity,
                    { _, y, m, d ->
                        val picked = Calendar.getInstance().apply {
                            set(y, m, d, 0, 0, 0)
                            set(Calendar.MILLISECOND, 0)
                        }
                        tempMillis = picked.timeInMillis
                        text = "Target Date: ${SimpleDateFormat("d MMM yyyy", Locale.ENGLISH).format(Date(tempMillis))}"
                    },
                    cal.get(Calendar.YEAR),
                    cal.get(Calendar.MONTH),
                    cal.get(Calendar.DAY_OF_MONTH)
                ).show()
            }
        }
        var tempGoal = prefs.dailyGoalMinutes
        val btnGoal = Button(this).apply {
            text = "Daily Goal: ${tempGoal / 60} Hours (Tap to Cycle 2h/4h/6h)"
            isAllCaps = false
            setOnClickListener {
                tempGoal = when (tempGoal) {
                    120 -> 240
                    240 -> 360
                    else -> 120
                }
                text = "Daily Goal: ${tempGoal / 60} Hours (Tap to Cycle 2h/4h/6h)"
            }
        }
        layout.addView(etTitle)
        layout.addView(btnDate)
        layout.addView(btnGoal)

        AlertDialog.Builder(this)
            .setTitle("Exam Countdown & Daily Goal")
            .setView(layout)
            .setPositiveButton("Save") { _, _ ->
                prefs.boardExamTitle = etTitle.text.toString().trim().ifEmpty { "UP Board Class 12 Exam" }
                prefs.boardExamDateMillis = tempMillis
                prefs.dailyGoalMinutes = tempGoal
                lastCountdownCacheKey = ""
                syncUiState()
                refreshWidgetsAsync()
                Toast.makeText(this, "Saved!", Toast.LENGTH_SHORT).show()
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    // ================= SUBJECT-WISE FORMULA PDF STORAGE + PREMIUM OVERLAYS =================

    private val formulaSubjects = listOf("Physics", "Chemistry", "Maths", "Biology", "Other")

    private fun formulaPdfPrefs() = getSharedPreferences("novapulse_formula_pdfs_v1", Context.MODE_PRIVATE)

    private fun loadFormulaPdfs(): MutableList<FormulaPdfItem> {
        val raw = formulaPdfPrefs().getString("formula_pdf_list", "[]") ?: "[]"
        val out = mutableListOf<FormulaPdfItem>()
        try {
            val arr = JSONArray(raw)
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val u = o.optString("uri")
                if (u.isBlank()) continue
                out.add(
                    FormulaPdfItem(
                        uri = u,
                        title = o.optString("title", "Formula Sheet.pdf"),
                        subject = o.optString("subject", "Physics"),
                        addedAt = o.optLong("addedAt", System.currentTimeMillis())
                    )
                )
            }
        } catch (_: Exception) {
        }
        return out
    }

    private fun saveFormulaPdfs(list: List<FormulaPdfItem>) {
        val arr = JSONArray()
        for (item in list.take(80)) {
            arr.put(
                JSONObject().apply {
                    put("uri", item.uri)
                    put("title", item.title)
                    put("subject", item.subject)
                    put("addedAt", item.addedAt)
                }
            )
        }
        formulaPdfPrefs().edit().putString("formula_pdf_list", arr.toString()).apply()
    }

    private fun launchFormulaPdfPickerFor(subject: String) {
        pendingFormulaSubject = subject
        formulaPdfPicker.launch(arrayOf("application/pdf"))
    }

    private fun addFormulaPdfForSubject(uri: Uri, subject: String) {
        var displayName = "$subject Formulas.pdf"
        try {
            contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                if (c.moveToFirst()) {
                    val n = c.getString(0)
                    if (!n.isNullOrBlank()) displayName = n
                }
            }
        } catch (_: Exception) {
        }
        val list = loadFormulaPdfs()
        val uriStr = uri.toString()
        list.removeAll { it.uri == uriStr && it.subject.equals(subject, ignoreCase = true) }
        list.add(0, FormulaPdfItem(uriStr, displayName, subject, System.currentTimeMillis()))
        saveFormulaPdfs(list)
        refreshSettingsFormulaCountsFn?.invoke()
        refreshFormulaBankFn?.invoke(subject)
        Toast.makeText(this, "Added \"$displayName\" to $subject Formula Bank!", Toast.LENGTH_LONG).show()
    }

    private fun openFormulaPdfInReader(item: FormulaPdfItem) {
        val i = Intent(this, PdfReaderActivity::class.java).apply {
            putExtra(PdfReaderActivity.EXTRA_PDF_URI, item.uri)
            putExtra(PdfReaderActivity.EXTRA_PDF_TITLE, "${item.subject} • ${item.title}")
        }
        startActivity(i)
    }

    private fun makeGlassOverlayCardBg(cornerDp: Int = 24, strokeHex: String = "#5538BDF8"): GradientDrawable {
        return GradientDrawable(
            GradientDrawable.Orientation.TL_BR,
            intArrayOf(Color.parseColor("#E00A1B38"), Color.parseColor("#E6040C1C"))
        ).apply {
            cornerRadius = dp(cornerDp).toFloat()
            setStroke(dp(1), Color.parseColor(strokeHex))
        }
    }

    private fun showFormulaBankDialog(initialSubject: String? = null) {
        hideSoftKeyboard()
        val rootFrame = fullPlayerOverlay.parent as? FrameLayout ?: return
        if (formulaBankOverlay == null) {
            buildFormulaBankOverlay(rootFrame)
        }
        refreshFormulaBankFn?.invoke(initialSubject)
        formulaBankOverlay?.let { ov ->
            ov.visibility = View.VISIBLE
            ov.alpha = 0f
            ov.translationY = dp(22).toFloat()
            ov.animate().alpha(1f).translationY(0f).setDuration(200L).setInterpolator(DecelerateInterpolator()).start()
        }
    }

    private fun closeFormulaBankOverlay() {
        val ov = formulaBankOverlay ?: return
        if (ov.visibility != View.VISIBLE) return
        hideSoftKeyboard()
        ov.animate().alpha(0f).translationY(dp(18).toFloat()).setDuration(155L).withEndAction {
            ov.visibility = View.GONE
            ov.translationY = 0f
        }.start()
    }

    private fun buildFormulaBankOverlay(rootFrame: FrameLayout) {
        var activeSub = "All"

        val overlay = FrameLayout(this).apply {
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
            setBackgroundColor(Color.parseColor("#FF030815"))
            visibility = View.GONE
            isClickable = true
            isFocusable = true
        }

        val rootCol = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
            setPadding(dp(14), dp(16) + cachedStatusBarTop, dp(14), dp(14))
        }

        // Top Bar
        val topRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(48))
        }
        val btnBack = makeCircleVectorBtn("back", Color.WHITE) { closeFormulaBankOverlay() }
        val titleCol = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginStart = dp(10) }
        }
        val tvHead = TextView(this).apply {
            text = if (isMedicalMode()) "Medical Quick Hub" else "12th Formula Bank"
            setTextColor(Color.WHITE)
            textSize = 18.5f
            setTypeface(null, Typeface.BOLD)
        }
        val tvSub = TextView(this).apply {
            text = "Subject-Wise Formula PDFs & Instant Lookup"
            setTextColor(Color.parseColor("#94A3B8"))
            textSize = 10.5f
        }
        titleCol.addView(tvHead)
        titleCol.addView(tvSub)

        val btnUploadTop = TextView(this).apply {
            text = "+ Upload PDF"
            setTextColor(Color.parseColor("#030917"))
            textSize = 11.5f
            setTypeface(null, Typeface.BOLD)
            gravity = Gravity.CENTER
            background = GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT,
                intArrayOf(Color.parseColor("#FDE047"), Color.parseColor("#38BDF8"))
            ).apply { cornerRadius = dp(18).toFloat() }
            setPadding(dp(12), dp(8), dp(12), dp(8))
            setOnClickListener {
                if (activeSub != "All") {
                    launchFormulaPdfPickerFor(activeSub)
                } else {
                    AlertDialog.Builder(this@MainActivity)
                        .setTitle("Select Subject for Formula PDF")
                        .setItems(formulaSubjects.toTypedArray()) { _, which ->
                            launchFormulaPdfPickerFor(formulaSubjects[which])
                        }
                        .show()
                }
            }
        }
        applyTactileSpring(btnUploadTop, 0.94f)

        topRow.addView(btnBack)
        topRow.addView(titleCol)
        topRow.addView(btnUploadTop)
        rootCol.addView(topRow)

        // Search Bar Pill
        val searchBox = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = GradientDrawable().apply {
                cornerRadius = dp(22).toFloat()
                setColor(Color.parseColor("#CC08172E"))
                setStroke(dp(1), Color.parseColor("#6638BDF8"))
            }
            setPadding(dp(14), dp(4), dp(12), dp(4))
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(44)).apply {
                topMargin = dp(10)
            }
        }
        searchBox.addView(makeVectorIcon("search", 16, Color.parseColor("#7DD3FC")).apply {
            (layoutParams as LinearLayout.LayoutParams).marginEnd = dp(8)
        })
        val etSearch = EditText(this).apply {
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f)
            background = null
            hint = "Search formula, law, constant or PDF..."
            setHintTextColor(Color.parseColor("#94A3B8"))
            setTextColor(Color.WHITE)
            textSize = 13f
            setSingleLine(true)
        }
        val btnClearSearch = makeVectorIcon("close", 15, Color.parseColor("#94A3B8")).apply {
            visibility = View.GONE
            setOnClickListener { etSearch.setText("") }
        }
        searchBox.addView(etSearch)
        searchBox.addView(btnClearSearch)
        rootCol.addView(searchBox)

        // Subject-Wise Gol-Type Filter Chips
        val chipScroll = HorizontalScrollView(this).apply {
            isHorizontalScrollBarEnabled = false
            overScrollMode = View.OVER_SCROLL_NEVER
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                topMargin = dp(10)
            }
        }
        val chipRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        val subjectsWithAll = listOf("All") + formulaSubjects
        val chipViews = LinkedHashMap<String, TextView>()

        val contentScroll = ScrollView(this).apply {
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f).apply {
                topMargin = dp(10)
            }
            isVerticalScrollBarEnabled = false
            overScrollMode = View.OVER_SCROLL_NEVER
        }
        val contentCol = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, dp(2), 0, dp(24))
        }
        contentScroll.addView(contentCol)

        fun renderBankContent() {
            val q = etSearch.text?.toString()?.trim().orEmpty()
            btnClearSearch.visibility = if (q.isEmpty()) View.GONE else View.VISIBLE

            // Style subject chips
            for ((subName, tv) in chipViews) {
                val sel = subName.equals(activeSub, ignoreCase = true)
                tv.setTextColor(if (sel) Color.parseColor("#030917") else Color.parseColor("#CBD5E1"))
                tv.background = GradientDrawable().apply {
                    cornerRadius = dp(18).toFloat()
                    if (sel) {
                        colors = intArrayOf(Color.parseColor("#38BDF8"), Color.parseColor("#7DD3FC"))
                        orientation = GradientDrawable.Orientation.LEFT_RIGHT
                    } else {
                        setColor(Color.parseColor("#CC08152C"))
                        setStroke(dp(1), Color.parseColor("#4438BDF8"))
                    }
                }
            }

            contentCol.removeAllViews()

            // --- SECTION 1: UPLOADED SUBJECT-WISE FORMULA PDFs ---
            val allPdfs = loadFormulaPdfs()
            val matchingPdfs = allPdfs.filter { item ->
                val subOk = activeSub == "All" || item.subject.equals(activeSub, ignoreCase = true)
                val qOk = q.isEmpty() || item.title.contains(q, ignoreCase = true) || item.subject.contains(q, ignoreCase = true)
                subOk && qOk
            }

            contentCol.addView(TextView(this).apply {
                text = if (activeSub == "All") "YOUR FORMULA PDFs (${matchingPdfs.size})" else "$activeSub FORMULA PDFs (${matchingPdfs.size})"
                setTextColor(Color.parseColor("#FDE047"))
                textSize = 11f
                setTypeface(null, Typeface.BOLD)
                letterSpacing = 0.10f
                setPadding(dp(4), dp(4), 0, dp(6))
            })

            if (matchingPdfs.isEmpty()) {
                val emptyPdfCard = LinearLayout(this).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    background = makeGlassOverlayCardBg(20, "#55FBBF24")
                    setPadding(dp(14), dp(13), dp(14), dp(13))
                    layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
                    setOnClickListener {
                        if (activeSub != "All") launchFormulaPdfPickerFor(activeSub)
                        else {
                            AlertDialog.Builder(this@MainActivity)
                                .setTitle("Choose Subject")
                                .setItems(formulaSubjects.toTypedArray()) { _, w -> launchFormulaPdfPickerFor(formulaSubjects[w]) }
                                .show()
                        }
                    }
                }
                val emptyCol = LinearLayout(this).apply {
                    orientation = LinearLayout.VERTICAL
                    layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp(10) }
                }
                emptyCol.addView(TextView(this).apply {
                    text = if (activeSub == "All") "Upload Your Own Formula PDFs" else "No $activeSub Formula PDF yet"
                    setTextColor(Color.WHITE)
                    textSize = 13f
                    setTypeface(null, Typeface.BOLD)
                })
                emptyCol.addView(TextView(this).apply {
                    text = "Tap to attach your subject-wise formula sheet PDF and read it anytime in HD."
                    setTextColor(Color.parseColor("#94A3B8"))
                    textSize = 11f
                })
                val addTag = TextView(this).apply {
                    text = "+ Add"
                    setTextColor(Color.parseColor("#030917"))
                    textSize = 11f
                    setTypeface(null, Typeface.BOLD)
                    background = GradientDrawable().apply {
                        cornerRadius = dp(16).toFloat()
                        setColor(Color.parseColor("#FDE047"))
                    }
                    setPadding(dp(12), dp(6), dp(12), dp(6))
                }
                emptyPdfCard.addView(emptyCol)
                emptyPdfCard.addView(addTag)
                contentCol.addView(emptyPdfCard)
            } else {
                for (pdf in matchingPdfs) {
                    val row = LinearLayout(this).apply {
                        orientation = LinearLayout.HORIZONTAL
                        gravity = Gravity.CENTER_VERTICAL
                        background = makeGlassOverlayCardBg(20, "#6638BDF8")
                        setPadding(dp(12), dp(11), dp(10), dp(11))
                        layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                            bottomMargin = dp(8)
                        }
                        setOnClickListener { openFormulaPdfInReader(pdf) }
                    }
                    val badge = FrameLayout(this).apply {
                        layoutParams = LinearLayout.LayoutParams(dp(42), dp(42)).apply { marginEnd = dp(11) }
                        background = GradientDrawable(
                            GradientDrawable.Orientation.TL_BR,
                            intArrayOf(Color.parseColor("#EF4444"), Color.parseColor("#991B1B"))
                        ).apply { cornerRadius = dp(12).toFloat() }
                        addView(ImageView(this@MainActivity).apply {
                            layoutParams = FrameLayout.LayoutParams(dp(20), dp(20), Gravity.CENTER)
                            setImageDrawable(VectorGlyphDrawable("pdf_doc", Color.WHITE, 2.2f))
                        })
                    }
                    val infoCol = LinearLayout(this).apply {
                        orientation = LinearLayout.VERTICAL
                        layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp(8) }
                    }
                    infoCol.addView(TextView(this).apply {
                        text = pdf.title
                        setTextColor(Color.WHITE)
                        textSize = 13.5f
                        setTypeface(null, Typeface.BOLD)
                        maxLines = 1
                        ellipsize = TextUtils.TruncateAt.END
                    })
                    infoCol.addView(TextView(this).apply {
                        text = "${pdf.subject}  •  Tap to open in HD PDF Reader"
                        setTextColor(Color.parseColor("#7DD3FC"))
                        textSize = 10.5f
                        setPadding(0, dp(2), 0, 0)
                    })
                    val btnDel = ImageView(this).apply {
                        layoutParams = LinearLayout.LayoutParams(dp(30), dp(30))
                        setPadding(dp(6), dp(6), dp(6), dp(6))
                        setImageDrawable(VectorGlyphDrawable("close", Color.parseColor("#F87171")))
                        setOnClickListener {
                            val updated = loadFormulaPdfs().filterNot { it.uri == pdf.uri && it.subject == pdf.subject }
                            saveFormulaPdfs(updated)
                            refreshSettingsFormulaCountsFn?.invoke()
                            renderBankContent()
                        }
                    }
                    row.addView(badge)
                    row.addView(infoCol)
                    row.addView(btnDel)
                    contentCol.addView(row)
                }
            }

            // --- SECTION 2: BUILT-IN QUICK FORMULA CARDS ---
            val mappedCode = when (activeSub) {
                "Physics" -> if (isMedicalMode()) "LAB" else "PHY"
                "Chemistry" -> if (isMedicalMode()) "RX" else "CHEM"
                "Maths" -> if (isMedicalMode()) "CALC" else "MATH"
                else -> "ALL"
            }
            val rawFormulas = PrefsManager.searchFormulas(q, mappedCode, isMedicalMode())
            val formulaLines = rawFormulas.lines().map { it.trim() }.filter { it.isNotBlank() }

            contentCol.addView(TextView(this).apply {
                text = "QUICK REVISION FORMULAS (TAP TO COPY)"
                setTextColor(Color.parseColor("#7DD3FC"))
                textSize = 11f
                setTypeface(null, Typeface.BOLD)
                letterSpacing = 0.10f
                setPadding(dp(4), dp(14), 0, dp(6))
            })

            if (formulaLines.isEmpty()) {
                contentCol.addView(TextView(this).apply {
                    text = "No built-in formulas matched \"$q\"."
                    setTextColor(Color.parseColor("#94A3B8"))
                    textSize = 12f
                    setPadding(dp(6), dp(8), dp(6), dp(8))
                })
            } else {
                for (line in formulaLines) {
                    val fCard = LinearLayout(this).apply {
                        orientation = LinearLayout.HORIZONTAL
                        gravity = Gravity.CENTER_VERTICAL
                        background = makeGlassOverlayCardBg(18, "#3B38BDF8")
                        setPadding(dp(12), dp(11), dp(12), dp(11))
                        layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                            bottomMargin = dp(7)
                        }
                        setOnClickListener {
                            val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            cm.setPrimaryClip(ClipData.newPlainText("Formula", line))
                            Toast.makeText(this@MainActivity, "Formula copied!", Toast.LENGTH_SHORT).show()
                        }
                    }
                    fCard.addView(View(this).apply {
                        layoutParams = LinearLayout.LayoutParams(dp(3), dp(22)).apply { marginEnd = dp(10) }
                        background = GradientDrawable().apply {
                            cornerRadius = dp(3).toFloat()
                            setColor(Color.parseColor("#38BDF8"))
                        }
                    })
                    fCard.addView(TextView(this).apply {
                        text = line
                        setTextColor(Color.parseColor("#F1F5F9"))
                        textSize = 12.5f
                        layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                    })
                    contentCol.addView(fCard)
                }
            }
        }

        for (subName in subjectsWithAll) {
            val chip = TextView(this).apply {
                text = subName
                textSize = 12f
                setTypeface(null, Typeface.BOLD)
                setPadding(dp(14), dp(8), dp(14), dp(8))
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                    marginEnd = dp(7)
                }
                setOnClickListener {
                    activeSub = subName
                    renderBankContent()
                }
            }
            chipViews[subName] = chip
            chipRow.addView(chip)
        }
        chipScroll.addView(chipRow)
        rootCol.addView(chipScroll)
        rootCol.addView(contentScroll)

        etSearch.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                renderBankContent()
            }
            override fun afterTextChanged(s: Editable?) {}
        })

        overlay.addView(rootCol)
        val idx = rootFrame.indexOfChild(fullPlayerOverlay).coerceAtLeast(0)
        rootFrame.addView(overlay, idx)

        formulaBankOverlay = overlay
        refreshFormulaBankFn = { targetSub ->
            if (!targetSub.isNullOrBlank()) activeSub = targetSub
            tvHead.text = if (isMedicalMode()) "Medical Quick Hub" else "12th Formula Bank"
            renderBankContent()
        }
    }

    private fun showScratchpadDialog() {
        hideSoftKeyboard()
        val rootFrame = fullPlayerOverlay.parent as? FrameLayout ?: return
        if (scratchpadOverlay == null) {
            buildScratchpadOverlay(rootFrame)
        }
        refreshScratchpadFn?.invoke()
        scratchpadOverlay?.let { ov ->
            ov.visibility = View.VISIBLE
            ov.alpha = 0f
            ov.translationY = dp(22).toFloat()
            ov.animate().alpha(1f).translationY(0f).setDuration(200L).setInterpolator(DecelerateInterpolator()).start()
        }
    }

    private fun closeScratchpadOverlay() {
        val ov = scratchpadOverlay ?: return
        if (ov.visibility != View.VISIBLE) return
        hideSoftKeyboard()
        ov.animate().alpha(0f).translationY(dp(18).toFloat()).setDuration(155L).withEndAction {
            ov.visibility = View.GONE
            ov.translationY = 0f
        }.start()
    }

    private fun buildScratchpadOverlay(rootFrame: FrameLayout) {
        val padPrefs = getSharedPreferences("novapulse_rough_pages_v1", Context.MODE_PRIVATE)
        var activeSlot = 0
        var suppressWatcher = false

        val overlay = FrameLayout(this).apply {
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
            setBackgroundColor(Color.parseColor("#FF030815"))
            visibility = View.GONE
            isClickable = true
            isFocusable = true
        }

        val rootCol = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
            setPadding(dp(14), dp(16) + cachedStatusBarTop, dp(14), dp(14))
        }

        // Top Bar
        val topRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(48))
        }
        val btnBack = makeCircleVectorBtn("back", Color.WHITE) { closeScratchpadOverlay() }
        val titleCol = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginStart = dp(10) }
        }
        titleCol.addView(TextView(this).apply {
            text = "Rough Scratchpad"
            setTextColor(Color.WHITE)
            textSize = 18.5f
            setTypeface(null, Typeface.BOLD)
        })
        val tvWordCount = TextView(this).apply {
            text = "Auto-saved • 0 words"
            setTextColor(Color.parseColor("#7DD3FC"))
            textSize = 10.5f
        }
        titleCol.addView(tvWordCount)

        val btnCopyPad = TextView(this).apply {
            text = "Copy"
            setTextColor(Color.WHITE)
            textSize = 11.5f
            setTypeface(null, Typeface.BOLD)
            background = GradientDrawable().apply {
                cornerRadius = dp(16).toFloat()
                setColor(Color.parseColor("#CC0A1C3A"))
                setStroke(dp(1), Color.parseColor("#6638BDF8"))
            }
            setPadding(dp(12), dp(7), dp(12), dp(7))
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                marginEnd = dp(6)
            }
        }
        val btnClearPad = TextView(this).apply {
            text = "Clear"
            setTextColor(Color.parseColor("#FCA5A5"))
            textSize = 11.5f
            setTypeface(null, Typeface.BOLD)
            background = GradientDrawable().apply {
                cornerRadius = dp(16).toFloat()
                setColor(Color.parseColor("#33EF4444"))
                setStroke(dp(1), Color.parseColor("#66F87171"))
            }
            setPadding(dp(12), dp(7), dp(12), dp(7))
        }
        topRow.addView(btnBack)
        topRow.addView(titleCol)
        topRow.addView(btnCopyPad)
        topRow.addView(btnClearPad)
        rootCol.addView(topRow)

        // 3 Rough Page Tabs (Rough 1 • Rough 2 • Formulas)
        val tabRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                topMargin = dp(10)
            }
        }
        val slotLabels = listOf("Rough 1", "Rough 2", "Formula Notes")
        val slotBtns = mutableListOf<TextView>()

        val etEditor = EditText(this).apply {
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f).apply {
                topMargin = dp(10)
            }
            background = makeGlassOverlayCardBg(24, "#5538BDF8")
            setPadding(dp(16), dp(16), dp(16), dp(16))
            gravity = Gravity.TOP or Gravity.START
            hint = "Solve numericals, jot quick derivations, or save key revision points..."
            setHintTextColor(Color.parseColor("#64748B"))
            setTextColor(Color.parseColor("#F8FAFC"))
            textSize = 14.5f
            setLineSpacing(dp(4).toFloat(), 1.15f)
        }

        fun loadSlot(slot: Int) {
            activeSlot = slot
            suppressWatcher = true
            val txt = if (slot == 0) prefs.scratchpadText else (padPrefs.getString("slot_$slot", "") ?: "")
            etEditor.setText(txt)
            etEditor.setSelection(txt.length)
            suppressWatcher = false
            val words = txt.trim().split(Regex("\\s+")).count { it.isNotBlank() }
            tvWordCount.text = "Auto-saved • $words words • ${txt.length} chars"
            slotBtns.forEachIndexed { idx, tv ->
                val sel = idx == slot
                tv.setTextColor(if (sel) Color.parseColor("#030917") else Color.parseColor("#CBD5E1"))
                tv.background = GradientDrawable().apply {
                    cornerRadius = dp(18).toFloat()
                    if (sel) {
                        colors = intArrayOf(Color.parseColor("#FDE047"), Color.parseColor("#38BDF8"))
                        orientation = GradientDrawable.Orientation.LEFT_RIGHT
                    } else {
                        setColor(Color.parseColor("#CC08152C"))
                        setStroke(dp(1), Color.parseColor("#4438BDF8"))
                    }
                }
            }
        }

        slotLabels.forEachIndexed { idx, lbl ->
            val btn = TextView(this).apply {
                text = lbl
                textSize = 12f
                setTypeface(null, Typeface.BOLD)
                gravity = Gravity.CENTER
                setPadding(dp(10), dp(9), dp(10), dp(9))
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                    if (idx < slotLabels.lastIndex) marginEnd = dp(7)
                }
                setOnClickListener { loadSlot(idx) }
            }
            slotBtns.add(btn)
            tabRow.addView(btn)
        }
        rootCol.addView(tabRow)

        // Quick Math / Physics / Chemistry Symbol Toolbar!
        val symScroll = HorizontalScrollView(this).apply {
            isHorizontalScrollBarEnabled = false
            overScrollMode = View.OVER_SCROLL_NEVER
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                topMargin = dp(10)
            }
        }
        val symRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        val symbols = listOf("π", "θ", "√", "²", "³", "→", "⇌", "Δ", "±", "∞", "∫", "°", "Ω", "λ", "μ", "α", "β")
        for (sym in symbols) {
            symRow.addView(TextView(this).apply {
                text = sym
                setTextColor(Color.parseColor("#7DD3FC"))
                textSize = 14f
                setTypeface(null, Typeface.BOLD)
                gravity = Gravity.CENTER
                background = GradientDrawable().apply {
                    cornerRadius = dp(14).toFloat()
                    setColor(Color.parseColor("#CC0A1C3A"))
                    setStroke(dp(1), Color.parseColor("#5538BDF8"))
                }
                setPadding(dp(12), dp(6), dp(12), dp(6))
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                    marginEnd = dp(6)
                }
                setOnClickListener {
                    val pos = etEditor.selectionStart.coerceAtLeast(0)
                    etEditor.text?.insert(pos, sym)
                }
            })
        }
        symScroll.addView(symRow)
        rootCol.addView(symScroll)
        rootCol.addView(etEditor)

        // Bottom Pin-to-Widget Action Pill
        val btnPinWidget = TextView(this).apply {
            text = "Pin Text to Home Screen 'My Notes' Widget"
            setTextColor(Color.WHITE)
            textSize = 12.5f
            setTypeface(null, Typeface.BOLD)
            gravity = Gravity.CENTER
            background = GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT,
                intArrayOf(Color.parseColor("#2563EB"), Color.parseColor("#0284C7"))
            ).apply {
                cornerRadius = dp(20).toFloat()
                setStroke(dp(1), Color.parseColor("#887DD3FC"))
            }
            setPadding(dp(14), dp(11), dp(14), dp(11))
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                topMargin = dp(10)
            }
            setOnClickListener {
                val txt = etEditor.text.toString().trim()
                if (txt.isEmpty()) {
                    Toast.makeText(this@MainActivity, "Write a note first!", Toast.LENGTH_SHORT).show()
                } else {
                    prefs.quickNoteText = txt
                    etQuickNote.setText(txt)
                    refreshWidgetsAsync(force = true)
                    Toast.makeText(this@MainActivity, "Pinned to 'My Notes' Home Widget!", Toast.LENGTH_SHORT).show()
                }
            }
        }
        applyTactileSpring(btnPinWidget, 0.96f)
        rootCol.addView(btnPinWidget)

        etEditor.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                if (suppressWatcher) return
                val txt = s?.toString() ?: ""
                if (activeSlot == 0) prefs.scratchpadText = txt
                else padPrefs.edit().putString("slot_$activeSlot", txt).apply()
                val words = txt.trim().split(Regex("\\s+")).count { it.isNotBlank() }
                tvWordCount.text = "Auto-saved • $words words • ${txt.length} chars"
            }
            override fun afterTextChanged(s: Editable?) {}
        })

        btnCopyPad.setOnClickListener {
            val txt = etEditor.text.toString()
            if (txt.isNotBlank()) {
                val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                cm.setPrimaryClip(ClipData.newPlainText("Rough Notes", txt))
                Toast.makeText(this, "Copied to clipboard!", Toast.LENGTH_SHORT).show()
            }
        }
        btnClearPad.setOnClickListener {
            etEditor.setText("")
            Toast.makeText(this, "Page cleared", Toast.LENGTH_SHORT).show()
        }

        overlay.addView(rootCol)
        val idx = rootFrame.indexOfChild(fullPlayerOverlay).coerceAtLeast(0)
        rootFrame.addView(overlay, idx)

        scratchpadOverlay = overlay
        refreshScratchpadFn = { loadSlot(activeSlot) }
    }



    private fun updatePermissionBadge(key: String, granted: Boolean, softOptionalLabel: String? = null) {
        val badge = permStatusBadges[key] ?: return
        val bg = GradientDrawable().apply { cornerRadius = dp(12).toFloat() }
        if (granted) {
            bg.setColor(Color.parseColor("#24A7F3D0"))
            bg.setStroke(dp(1), Color.parseColor("#55A7F3D0"))
            badge.setTextColor(Color.parseColor("#A7F3D0"))
            badge.text = "ACTIVE"
        } else if (softOptionalLabel != null) {
            bg.setColor(Color.parseColor("#24BAE6FD"))
            bg.setStroke(dp(1), Color.parseColor("#55BAE6FD"))
            badge.setTextColor(Color.parseColor("#BAE6FD"))
            badge.text = softOptionalLabel
        } else {
            bg.setColor(Color.parseColor("#24FDE68A"))
            bg.setStroke(dp(1), Color.parseColor("#55FDE68A"))
            badge.setTextColor(Color.parseColor("#FDE68A"))
            badge.text = "ENABLE"
        }
        badge.background = bg
    }
    private fun applyStylishFonts() {
        val displayTf = CyberWidgetRenderer.loadSafeFont(this, "font_display", Typeface.create("sans-serif-condensed", Typeface.BOLD))
        tvTopTitle.typeface = displayTf
        tvHomeWelcomeName.typeface = displayTf
        tvHomeTemp.typeface = displayTf
        tvHomeDaysLeft.typeface = displayTf
        tvFullPlayerTitle.typeface = displayTf
    }

    private fun loadAppArtwork() {
        // Pure Obsidian Solid + Glass UI (skip cosmic/hero/weather wallpaper decoding for 0% overdraw!)
        ivAppCosmicBg.visibility = View.GONE
        loadArtSafe(ivMusicHeroBanner, prefs.defaultMusicCoverUri, R.drawable.img_music_cover_default, 760, 420)
        loadArtSafe(ivFullPlayerArt, prefs.defaultMusicCoverUri, R.drawable.img_music_cover_default, 600, 600)
        loadArtSafe(ivMiniArt, prefs.defaultMusicCoverUri, R.drawable.img_music_cover_default, 140, 140)
        ivPdfHeroBanner?.let { banner ->
            val customPdfHeroRes = resources.getIdentifier("img_pdf_hero", "drawable", packageName)
            val fallback = if (customPdfHeroRes != 0) customPdfHeroRes else R.drawable.img_hero_banner
            loadArtSafe(banner, customArtPrefs().getString("pdf_hero_bg", null), fallback, 800, 450)
        }
    }

    private fun resolveTrackArtSource(track: NovaTrack?): Any? {
        if (track != null) {
            val cachedPath = NovaMusicEngine.getCachedArtPath(this, track)
            if (!cachedPath.isNullOrBlank() && File(cachedPath).exists()) return File(cachedPath)
            NovaSpotifyTasteEngine.resolveSavedLocalArtFile(this, track)?.let { return it }
            if (!track.artworkUrl.isNullOrBlank()) return track.artworkUrl
            if (track.isLocal) {
                NovaSpotifyTasteEngine.resolveLocalTrackArtAsync(this, track) {
                    if (uiInitialized && !isFinishing && !isDestroyed && !mainAppSuspendedForMusic) {
                        updateAllPlayerViews(NovaMusicEngine.currentTrack, NovaMusicEngine.isPlaying)
                    }
                }
            }
        }
        val custom = prefs.defaultMusicCoverUri
        return if (!custom.isNullOrBlank()) Uri.parse(custom) else null
    }

    private fun loadArtSafe(
        target: ImageView,
        sourceObj: Any?,
        fallbackDrawableRes: Int,
        reqW: Int,
        reqH: Int,
        rgb565: Boolean = true
    ) {
        try {
            val actualSource: Any = when (sourceObj) {
                is String -> if (sourceObj.isNotBlank()) Uri.parse(sourceObj) else fallbackDrawableRes
                is File -> if (sourceObj.exists()) sourceObj else fallbackDrawableRes
                is Uri -> sourceObj
                else -> fallbackDrawableRes
            }
            val artKey = "${actualSource}|$fallbackDrawableRes|${reqW}x$reqH"
            if (target.getTag(R.id.ivAppCosmicBg) == artKey && target.drawable != null) return
            target.setTag(R.id.ivAppCosmicBg, artKey)

            var req = Glide.with(this)
                .load(actualSource)
                .override(reqW, reqH)
                .diskCacheStrategy(DiskCacheStrategy.RESOURCE)
                .dontAnimate()
                .centerCrop()
                .error(fallbackDrawableRes)

            if (rgb565) {
                req = req.format(DecodeFormat.PREFER_RGB_565)
            }
            req.into(target)
        } catch (_: Throwable) {
            try {
                target.setImageResource(fallbackDrawableRes)
            } catch (_: Throwable) {
            }
        }
    }

    // ================= 1-TAP IN-APP WIDGET GALLERY =================

    private data class StudioWidgetCardItem(
        val id: String,
        val title: String,
        val sizeTag: String,
        val category: String,
        val desc: String,
        val providerClass: Class<*>,
        val isNewOmega: Boolean = false,
        val editKind: String = "none" // none, google, charge, music_style, routine, id_card, meta_bg_text, meta_bg, prem_photo, prem_folder, prem_photo_text, classic_photo, classic_sig, classic_notes
    )

    private fun computeWidgetStyleCacheSig(): String {
        val c = NovaWidgetEffectsEngine.getWidgetColorConfig(this)
        val eff = NovaWidgetEffectsEngine.getActiveEffectId(this)
        val g = NovaWidgetEffectsEngine.getGoogleWidgetConfig(this)
        val chg = NovaWidgetEffectsEngine.getChargeModeOverride(this)
        val ms = NovaWidgetEffectsEngine.getMusicDeckStyle(this)
        val pol = NovaRebornHub.getPolaroidConfig(this)
        val typo = NovaRebornHub.getTypoStyle(this)
        val fp = NovaRebornHub.getFolderPack(this)
        val wm = NovaPremiumSystem.resolveWatermarkText(this)
        val tier = NovaPremiumSystem.getEffectiveTier(this)
        val goldOn = NovaPremiumSystem.isProGoldActive(this)
        return "${c.paletteId}|${c.useCustom}|${c.isGradient}|${c.primaryHex}|${c.secondaryHex}|${c.glassOpacityPct}|${c.glowPct}|${c.borderOpacityPct}|$eff|${g.logoMode}|${g.monogram}|${g.bgPhotoUri.hashCode()}|$chg|$ms|${pol.mediaUri.hashCode()}|${pol.mediaType}|${pol.caption}|$typo|$fp|$wm|$tier|$goldOn"
    }

    private fun renderAccuratePreviewBitmapBg(ctx: Context, item: StudioWidgetCardItem): Bitmap {
        LiquidGlassWidgetPainter.syncWinterFlags(ctx)
        val prefsLocal = PrefsManager(ctx)
        // 0. OMEGA-REBORN 6 Flagship Widgets (with Animated Video/GIF Polaroid!)
        if (NovaRebornHub.ALL_REBORN_SPECS.any { it.id == item.id }) {
            return NovaRebornHub.renderRebornPreviewBitmap(ctx, item.id)
        }
        // 1. OMEGA-MAX 8 Widgets
        if (NovaOmegaMaxHub.ALL_OMEGA_SPECS.any { it.id == item.id }) {
            return NovaOmegaMaxHub.renderOmegaPreviewBitmap(ctx, item.id)
        }
        // 2. Next-Gen 10 Widgets
        if (NovaPremiumWidgetsHub.ALL_SPECS.any { it.id == item.id }) {
            return NovaPremiumWidgetsHub.renderPreviewOrWidgetBitmap(ctx, item.id)
        }
        // 3. Classic Reborn 12 Widgets (True WYSIWYG accurate previews!)
        return when (item.id) {
            "classic_clock_weather" -> {
                val out = Bitmap.createBitmap(860, 360, Bitmap.Config.ARGB_8888)
                val cc = Canvas(out)
                val p = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
                val dial = LiquidGlassWidgetPainter.renderLiquidClockRing(prefsLocal.themeStyle)
                val dotH = NovaOmegaMaxHub.renderOrbitingSecondDotHandBitmap(ctx, 440)
                val panel = LiquidGlassWidgetPainter.renderClockWeatherPanelBg(prefsLocal.themeStyle)
                val pill = LiquidGlassWidgetPainter.renderLiquidVerticalStarPill(prefsLocal.themeStyle)
                val w = prefsLocal.getCachedWeather()
                val wxIcon = LiquidGlassWidgetPainter.renderPremiumWeatherIconBitmap(w?.weatherCode ?: 0, w?.isDay ?: true)
                cc.drawBitmap(dial, null, RectF(8f, 16f, 336f, 344f), p)
                cc.save(); cc.rotate(Calendar.getInstance().get(Calendar.SECOND) * 6f, 172f, 180f)
                cc.drawBitmap(dotH, null, RectF(8f, 16f, 336f, 344f), p); cc.restore()
                val tStr = SimpleDateFormat("hh:mm", Locale.ENGLISH).format(Date())
                val apStr = SimpleDateFormat("a", Locale.ENGLISH).format(Date()).uppercase(Locale.ENGLISH)
                val tp = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; textSize = 72f; typeface = Typeface.create("sans-serif-condensed", Typeface.BOLD); textAlign = Paint.Align.CENTER }
                cc.drawText(tStr, 172f, 194f, tp)
                cc.drawText(apStr, 172f, 236f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#EF4444"); textSize = 26f; typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD); textAlign = Paint.Align.CENTER })

                cc.drawBitmap(panel, null, RectF(352f, 22f, 756f, 338f), p)
                cc.drawText(SimpleDateFormat("EEE, d MMM", Locale.ENGLISH).format(Date()), 386f, 108f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; textSize = 38f; typeface = Typeface.create("sans-serif-medium", Typeface.BOLD) })
                cc.drawText(SimpleDateFormat("EEEE", Locale.ENGLISH).format(Date()), 386f, 148f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#94A3B8"); textSize = 26f })
                cc.drawBitmap(wxIcon, null, RectF(382f, 184f, 474f, 276f), p)
                cc.drawText(if (w != null) "${w.tempC}°C" else "19°C", 494f, 236f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; textSize = 48f; typeface = Typeface.create("sans-serif-condensed", Typeface.BOLD) })
                cc.drawText(if (w != null) WeatherManager.describeCode(w.weatherCode) else "Clear Sky", 494f, 272f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#94A3B8"); textSize = 24f })

                cc.drawBitmap(pill, null, RectF(770f, 22f, 852f, 338f), p)
                cc.drawText(SimpleDateFormat("ss", Locale.ENGLISH).format(Date()), 811f, 304f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; textSize = 24f; typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD); textAlign = Paint.Align.CENTER })
                dial.recycle(); dotH.recycle(); panel.recycle(); pill.recycle(); wxIcon.recycle()
                out
            }
            "classic_countdown" -> LiquidGlassWidgetPainter.renderLiquidCountdownCard(
                title = prefsLocal.boardExamTitle,
                targetDate = prefsLocal.getFormattedExamDate(),
                subLine = "NEXT PAPER  |  STAY LOCKED IN",
                daysLeft = prefsLocal.getDaysUntilExam(),
                progressPct = prefsLocal.getCountdownProgress(),
                themeStyle = prefsLocal.themeStyle,
                wDp = 324, hDp = 104
            )
            "classic_google" -> GoogleSearchWidgetProvider.renderGoogleBarPreviewBitmap(ctx)
            "classic_tourbillon" -> {
                val out = Bitmap.createBitmap(460, 460, Bitmap.Config.ARGB_8888)
                val cc = Canvas(out)
                val p = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
                val dial = NovaPremiumWidgetsHub.renderNativeAnalogDialBitmap(ctx, 460, tourbillon = true)
                val hr = NovaPremiumWidgetsHub.renderNativeAnalogHandBitmap(ctx, "hour", 460)
                val mn = NovaPremiumWidgetsHub.renderNativeAnalogHandBitmap(ctx, "minute", 460)
                val scH = NovaPremiumWidgetsHub.renderNativeAnalogHandBitmap(ctx, "second", 460)
                val cal = Calendar.getInstance()
                cc.drawBitmap(dial, 0f, 0f, p)
                cc.save(); cc.rotate(((cal.get(Calendar.HOUR) % 12) + cal.get(Calendar.MINUTE) / 60f) * 30f, 230f, 230f); cc.drawBitmap(hr, 0f, 0f, p); cc.restore()
                cc.save(); cc.rotate((cal.get(Calendar.MINUTE) + cal.get(Calendar.SECOND) / 60f) * 6f, 230f, 230f); cc.drawBitmap(mn, 0f, 0f, p); cc.restore()
                cc.save(); cc.rotate(cal.get(Calendar.SECOND) * 6f, 230f, 230f); cc.drawBitmap(scH, 0f, 0f, p); cc.restore()
                dial.recycle(); hr.recycle(); mn.recycle(); scH.recycle()
                out
            }
            "classic_square_watch" -> {
                val bmp = LiquidGlassWidgetPainter.renderSquareWatchBg(prefsLocal.themeStyle, 168, 168)
                val cc = Canvas(bmp)
                val w = bmp.width.toFloat(); val h = bmp.height.toFloat()
                cc.drawText(SimpleDateFormat("hh:mm", Locale.ENGLISH).format(Date()), w / 2f, h * 0.54f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.WHITE; textSize = w * 0.24f; typeface = Typeface.create("sans-serif-condensed", Typeface.BOLD); textAlign = Paint.Align.CENTER
                })
                cc.drawText(SimpleDateFormat("EEE, d MMM", Locale.ENGLISH).format(Date()).uppercase(Locale.ENGLISH), w / 2f, h * 0.26f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.parseColor("#94A3B8"); textSize = w * 0.052f; typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD); textAlign = Paint.Align.CENTER
                })
                bmp
            }
            "classic_signature" -> LiquidGlassWidgetPainter.renderLiquidSignatureBanner(ctx, prefsLocal.signatureName, prefsLocal.signatureTagline, prefsLocal.themeStyle)
            "classic_music" -> {
                val deckStyle = NovaWidgetEffectsEngine.getMusicDeckStyle(ctx)
                val bg = LiquidGlassWidgetPainter.renderLiquidMusicBarBg(prefsLocal.themeStyle, 324, NovaMusicEngine.isPlaying, deckStyle)
                val cc = Canvas(bg)
                val p = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
                val art = LiquidGlassWidgetPainter.renderMusicAlbumArt(null, prefsLocal.themeStyle, NovaMusicEngine.isPlaying, deckStyle)
                val prevB = LiquidGlassWidgetPainter.renderMusicControlButton("prev", prefsLocal.themeStyle, NovaMusicEngine.isPlaying)
                val playB = LiquidGlassWidgetPainter.renderMusicControlButton("play_pause", prefsLocal.themeStyle, NovaMusicEngine.isPlaying)
                val nextB = LiquidGlassWidgetPainter.renderMusicControlButton("next", prefsLocal.themeStyle, NovaMusicEngine.isPlaying)
                val sc = bg.height / 340f
                cc.drawBitmap(art, null, RectF(46f * sc, 64f * sc, 258f * sc, 276f * sc), p)
                val trk = NovaMusicEngine.currentTrack
                cc.drawText(trk?.title ?: "NovaMusic Vinyl Deck", 308f * sc, 114f * sc, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; textSize = 36f * sc; typeface = Typeface.create("sans-serif-medium", Typeface.BOLD) })
                cc.drawText(trk?.artist ?: "Tap to play your mix", 308f * sc, 152f * sc, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#94A3B8"); textSize = 23f * sc })
                cc.drawBitmap(prevB, null, RectF(346f * sc, 212f * sc, 426f * sc, 292f * sc), p)
                cc.drawBitmap(playB, null, RectF(454f * sc, 200f * sc, 558f * sc, 304f * sc), p)
                cc.drawBitmap(nextB, null, RectF(586f * sc, 212f * sc, 666f * sc, 292f * sc), p)
                art.recycle(); prevB.recycle(); playB.recycle(); nextB.recycle()
                bg
            }
            "classic_focus" -> {
                val bmp = LiquidGlassWidgetPainter.renderFocusHudBg(prefsLocal.themeStyle, 36)
                val cc = Canvas(bmp)
                cc.drawText("TODAY'S STUDY FOCUS", 44f, 80f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#94A3B8"); textSize = 28f; typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD) })
                cc.drawText("1h 28m / ${prefsLocal.dailyGoalMinutes / 60}h", 44f, 166f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; textSize = 62f; typeface = Typeface.create("sans-serif-condensed", Typeface.BOLD) })
                bmp
            }
            "classic_notes" -> {
                val nMeta = NovaWidgetEffectsEngine.getWidgetMeta(ctx, "wid_quick_notes")
                val bmp = if (nMeta.bgPhotoUri.isNotBlank()) {
                    val out = Bitmap.createBitmap(560, 560, Bitmap.Config.ARGB_8888)
                    val nc = Canvas(out)
                    val st = NovaPremiumWidgetsHub.resolveStyle(ctx)
                    val scrimA = ((nMeta.scrimPct * 255) / 100).coerceIn(55, 238)
                    NovaPremiumWidgetsHub.drawPremiumCardShell(ctx, nc, RectF(10f, 10f, 550f, 550f), 64f, st, photoUri = nMeta.bgPhotoUri, scrimAlpha = scrimA) { }
                    out
                } else LiquidGlassWidgetPainter.renderLiquidNotesBg(prefsLocal.themeStyle)
                val cc = Canvas(bmp)
                cc.drawText("MY NOTES", 52f, 84f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; textSize = 34f; typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD) })
                cc.drawText(prefsLocal.quickNoteText.ifBlank { "Tap to write quick study notes..." }.take(28), 52f, 198f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#E2E8F0"); textSize = 30f })
                bmp
            }
            "classic_photo" -> {
                val uriStr = prefsLocal.photoWidgetUri
                if (!uriStr.isNullOrBlank()) {
                    WidgetRefreshHelper.loadHdRoundedPhotoFrame(ctx, uriStr, 168, 168) ?: LiquidGlassWidgetPainter.renderFrostedCardBg(500, 500, prefsLocal.themeStyle, 60f)
                } else {
                    val bmp = LiquidGlassWidgetPainter.renderFrostedCardBg(500, 500, prefsLocal.themeStyle, 60f)
                    val cc = Canvas(bmp)
                    cc.drawText("PHOTO FRAME", 250f, 260f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; textSize = 36f; typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD); textAlign = Paint.Align.CENTER })
                    bmp
                }
            }
            "classic_greetings" -> {
                val bmp = LiquidGlassWidgetPainter.renderFrostedCardBg(520, 520, prefsLocal.themeStyle, 62f)
                val cc = Canvas(bmp)
                val nm = WidgetRefreshHelper.resolveUserWidgetName(ctx, prefsLocal).ifBlank { "Stay Sharp" }
                cc.drawText("DAILY GREETINGS", 44f, 92f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#94A3B8"); textSize = 24f; typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD) })
                cc.drawText("Good Day", 44f, 210f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; textSize = 54f; typeface = Typeface.create("sans-serif-medium", Typeface.BOLD) })
                cc.drawText(nm, 44f, 272f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#EF4444"); textSize = 46f; typeface = Typeface.create("sans-serif-condensed", Typeface.BOLD) })
                bmp
            }
            else -> {
                val bmp = LiquidGlassWidgetPainter.renderFrostedCardBg(520, 520, prefsLocal.themeStyle, 62f)
                val cc = Canvas(bmp)
                cc.drawText("OUR VIBES", 44f, 92f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; textSize = 36f; typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD) })
                cc.drawText(prefsLocal.socialChatLabel, 44f, 210f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#CBD5E1"); textSize = 30f })
                cc.drawText(prefsLocal.socialReelsLabel, 44f, 320f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#CBD5E1"); textSize = 30f })
                bmp
            }
        }
    }

    private fun buildAll30StudioWidgets(): List<StudioWidgetCardItem> {
        val list = mutableListOf<StudioWidgetCardItem>()
        // 0. 6 Brand-New OMEGA-REBORN Flagship Widgets (Acoustic Strip & Bento removed as requested!)
        for (rb in NovaRebornHub.ALL_REBORN_SPECS) {
            val eKind = when (rb.id) {
                "wid_reborn_polaroid" -> "reborn_polaroid"
                "wid_reborn_island" -> "reborn_island"
                "wid_reborn_typo" -> "reborn_typo"
                "wid_reborn_folder" -> "reborn_folder"
                "wid_reborn_timeline" -> "reborn_timeline"
                else -> "reborn_monolith"
            }
            list.add(StudioWidgetCardItem(rb.id, rb.title, rb.sizeTag, rb.category, rb.desc, rb.providerClass, isNewOmega = true, editKind = eKind))
        }
        // 1. 8 OMEGA-MAX Widgets
        for (om in NovaOmegaMaxHub.ALL_OMEGA_SPECS) {
            val eKind = when (om.id) {
                "wid_hyper_reactor" -> "charge"
                "wid_google_hub" -> "google"
                "wid_cassette_deck" -> "meta_bg"
                "wid_routine_list" -> "routine"
                "wid_flip_date" -> "meta_bg_text"
                else -> "none"
            }
            list.add(StudioWidgetCardItem(om.id, om.title, om.sizeTag, om.category, om.desc, om.providerClass, isNewOmega = false, editKind = eKind))
        }
        // 2. 10 Next-Gen Widgets
        for (sp in NovaPremiumWidgetsHub.ALL_SPECS) {
            val cat = when (sp.id) {
                "wid_cyber_flip", "wid_orbital_sky" -> "CLOCK"
                "wid_battery_pulse", "wid_device_monitor" -> "POWER"
                "wid_weekly_calendar", "wid_exam_hourglass", "wid_quote_photo", "wid_profile_rank" -> "STUDY"
                else -> "CLASSIC"
            }
            val eKind = when {
                sp.id == "wid_royal_greeting" -> "royal_monolith"
                sp.id == "wid_battery_pulse" -> "charge"
                sp.isEditableIdCard -> "id_card"
                sp.isMultiPhotoFolder -> "prem_folder"
                sp.supportsPhoto && sp.supportsCustomText -> "prem_photo_text"
                sp.supportsPhoto -> "prem_photo"
                else -> "none"
            }
            list.add(StudioWidgetCardItem(sp.id, sp.title, sp.sizeTag, cat, sp.desc, sp.providerClass, isNewOmega = false, editKind = eKind))
        }
        // 3. 12 Classic Reborn Widgets
        list.addAll(
            listOf(
                StudioWidgetCardItem("classic_clock_weather", "Tri-Pod Clock & 1s Dot Pill", "4x2", "CLOCK", "60-tick clock with orbiting 1-sec dot, weather & live second pill", ClockWeatherWidgetProvider::class.java, editKind = "none"),
                StudioWidgetCardItem("classic_google", "Google Command Dock ULTRA", "4x1", "GOOGLE", "Editable Google Logo (5 modes), Custom BG + universal Mic & Lens", GoogleSearchWidgetProvider::class.java, editKind = "google"),
                StudioWidgetCardItem("classic_music", "Vinyl Studio Music Deck", "4x2", "MUSIC", "Matte-carbon turntable, 3 deck styles, 8-bar spectrum & controls", MusicBarWidgetProvider::class.java, editKind = "music_style"),
                StudioWidgetCardItem("classic_countdown", "Board Exam War-Room", "4x1", "STUDY", "16-segment progress bar + circular days remaining dial", BoardCountdownWidgetProvider::class.java, editKind = "none"),
                StudioWidgetCardItem("classic_tourbillon", "Tourbillon Skeleton Watch", "2x2", "CLOCK", "Exact 1-second live native mechanical analog dial with gear cage", AnalogWatchWidgetProvider::class.java, editKind = "none"),
                StudioWidgetCardItem("classic_square_watch", "Square Chrono Watch", "2x2", "CLOCK", "Square obsidian watch + live weather capsule", SquareWatchWidgetProvider::class.java, editKind = "none"),
                StudioWidgetCardItem("classic_focus", "Focus Flow Study HUD", "4x1", "STUDY", "Matte-carbon study time tracker + 1-tap Study Pill toggle", StudyFocusWidgetProvider::class.java, editKind = "none"),
                StudioWidgetCardItem("classic_notes", "Cyber Sticky Notes", "2x2", "STUDY", "Glass sticky note journal with optional custom BG photo", QuickNotesWidgetProvider::class.java, editKind = "classic_notes"),
                StudioWidgetCardItem("classic_signature", "VIP Crest Signature Banner", "4x1", "CLASSIC", "Golden crown crest + calligraphy name banner", SignatureNameWidgetProvider::class.java, editKind = "classic_sig"),
                StudioWidgetCardItem("classic_photo", "Neon Photo Frame", "2x2", "CLASSIC", "Flush rounded glowing personal photo frame", PhotoFrameWidgetProvider::class.java, editKind = "classic_photo"),
                StudioWidgetCardItem("classic_greetings", "Daily Greetings Card", "2x2", "CLASSIC", "Clean English time-of-day wishes synced to active palette", GreetingsWidgetProvider::class.java, editKind = "none"),
                StudioWidgetCardItem("classic_vibes", "Our Vibes Social Meter", "2x2", "CLASSIC", "Editable chat & reels time tracker", SocialVibesWidgetProvider::class.java, editKind = "none")
            )
        )
        return list
    }

    // ================= DEDICATED SMART EDITORS (GOOGLE LOGO/BG, 3-MODE CHARGE, MUSIC DECK, ROUTINE, BG+SCRIM) =================

    private fun showGoogleWidgetEditorDialog() {
        if (!requireWidgetCustomization("Google Logo, Prompt & BG Editor")) return
        val cur = NovaWidgetEffectsEngine.getGoogleWidgetConfig(this)
        val d = resources.displayMetrics.density
        fun px(v: Int) = (v * d).toInt()

        var logoMode = cur.logoMode
        var scrimPct = cur.scrimPct

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(px(18), px(12), px(18), px(8))
        }

        root.addView(TextView(this).apply {
            text = "GOOGLE LOGO STYLE (5 MODES)"
            textSize = 11f; setTypeface(null, Typeface.BOLD); setPadding(0, px(4), 0, px(6))
        })

        val modeNames = listOf("4-Color G", "Nothing", "Neon Grad", "Monogram", "Photo")
        val modeRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        val modeBtns = mutableListOf<TextView>()

        val etMonogram = EditText(this).apply {
            hint = "Monogram (e.g. A, NP, AI)"
            setText(cur.monogram)
            setSingleLine(true)
        }
        val btnPickLogoPhoto = Button(this).apply {
            text = if (cur.customLogoUri.isNotBlank()) "Change Custom Logo Photo" else "+ Upload Custom Logo PNG/Photo"
            isAllCaps = false
            setOnClickListener {
                pendingPremiumWidgetPhotoKey = "google_logo"
                premiumWidgetPhotoPicker.launch(arrayOf("image/*"))
            }
        }

        fun refreshModeButtons() {
            modeBtns.forEachIndexed { idx, tv ->
                val sel = idx == logoMode
                tv.setTextColor(if (sel) Color.parseColor("#04060A") else Color.WHITE)
                tv.background = GradientDrawable().apply {
                    cornerRadius = px(10).toFloat()
                    setColor(if (sel) Color.parseColor("#F8FAFC") else Color.parseColor("#1E293B"))
                }
            }
            etMonogram.visibility = if (logoMode == NovaWidgetEffectsEngine.GOOGLE_LOGO_MONOGRAM) View.VISIBLE else View.GONE
            btnPickLogoPhoto.visibility = if (logoMode == NovaWidgetEffectsEngine.GOOGLE_LOGO_CUSTOM_PHOTO) View.VISIBLE else View.GONE
        }

        modeNames.forEachIndexed { idx, lbl ->
            val tv = TextView(this).apply {
                text = lbl; textSize = 10f; setTypeface(null, Typeface.BOLD); gravity = Gravity.CENTER
                setPadding(px(4), px(9), px(4), px(9))
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = px(4) }
                setOnClickListener { logoMode = idx; refreshModeButtons() }
            }
            modeBtns.add(tv); modeRow.addView(tv)
        }
        root.addView(modeRow)
        root.addView(etMonogram)
        root.addView(btnPickLogoPhoto)

        root.addView(TextView(this).apply {
            text = "Custom Search Prompt (blank = auto greeting)"
            textSize = 11f; setTypeface(null, Typeface.BOLD); setPadding(0, px(12), 0, px(2))
        })
        val etPrompt = EditText(this).apply {
            hint = "Search anything, Arshad..."
            setText(cur.promptText)
            setSingleLine(true)
        }
        root.addView(etPrompt)

        val bgRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = px(10) }
        }
        bgRow.addView(Button(this).apply {
            text = if (cur.bgPhotoUri.isNotBlank()) "Change BG Photo" else "+ Set BG Photo"
            isAllCaps = false
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            setOnClickListener {
                if (!requireBasicCustomMedia("Custom Google BG Photo")) return@setOnClickListener
                pendingPremiumWidgetPhotoKey = "google_bg"
                premiumWidgetPhotoPicker.launch(arrayOf("image/*"))
            }
        })
        if (cur.bgPhotoUri.isNotBlank()) {
            bgRow.addView(Button(this).apply {
                text = "Clear BG"
                isAllCaps = false
                setOnClickListener {
                    NovaWidgetEffectsEngine.saveGoogleWidgetConfig(this@MainActivity, cur.copy(bgPhotoUri = ""))
                    widgetPreviewCache.evictAll()
                    refreshWidgetsAsync(force = true)
                    renderWidgetStudioCards()
                    Toast.makeText(this@MainActivity, "Google BG cleared", Toast.LENGTH_SHORT).show()
                }
            })
        }
        root.addView(bgRow)

        val tvScrim = TextView(this).apply {
            text = "Photo Scrim Darkness: $scrimPct%"
            textSize = 11f; setTypeface(null, Typeface.BOLD); setPadding(0, px(10), 0, px(4))
        }
        val sbScrim = SeekBar(this).apply {
            max = 72; progress = (scrimPct - 20).coerceIn(0, 72)
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(sb: SeekBar?, p: Int, fromUser: Boolean) {
                    scrimPct = (20 + p).coerceIn(20, 92)
                    tvScrim.text = "Photo Scrim Darkness: $scrimPct%"
                }
                override fun onStartTrackingTouch(sb: SeekBar?) {}
                override fun onStopTrackingTouch(sb: SeekBar?) {}
            })
        }
        root.addView(tvScrim); root.addView(sbScrim)

        refreshModeButtons()
        val scroll = ScrollView(this).apply { addView(root) }
        AlertDialog.Builder(this)
            .setTitle("Edit Google Logo, Prompt & BG")
            .setView(scroll)
            .setPositiveButton("Save & Apply") { _, _ ->
                val latest = NovaWidgetEffectsEngine.getGoogleWidgetConfig(this)
                NovaWidgetEffectsEngine.saveGoogleWidgetConfig(
                    this,
                    latest.copy(
                        logoMode = logoMode,
                        monogram = etMonogram.text.toString().trim().ifBlank { "A" },
                        promptText = etPrompt.text.toString().trim(),
                        scrimPct = scrimPct
                    )
                )
                widgetPreviewCache.evictAll()
                refreshWidgetsAsync(force = true)
                renderWidgetStudioCards()
                Toast.makeText(this, "Google widgets updated!", Toast.LENGTH_SHORT).show()
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun showChargeModeEditorDialog() {
        if (!requireWidgetCustomization("3-Mode Charging Profile")) return
        val pwr = NovaOmegaMaxHub.readLivePowerTelemetry(this)
        val cur = NovaWidgetEffectsEngine.getChargeModeOverride(this)
        val modes = arrayOf(
            "AUTO (Live Hardware Watt Detection)",
            "LOW-TEMP Mode (Cool 15W Profile)",
            "SMART CHARGE Mode (Balanced 28W Profile)",
            "HYPER 45W Mode (Max Speed Profile)"
        )
        val keys = arrayOf("auto", "low", "smart", "hyper")
        val checkedIdx = keys.indexOf(cur).coerceAtLeast(0)
        val liveInfo = "Live Telemetry: ${pwr.pct}%  |  ${String.format(Locale.ENGLISH, "%.1fW", pwr.watts)}  |  ${String.format(Locale.ENGLISH, "%.2fV", pwr.voltageV)}  |  ${String.format(Locale.ENGLISH, "%.2fA", pwr.currentA)}  |  ${String.format(Locale.ENGLISH, "%.1f°C", pwr.tempC)}"

        AlertDialog.Builder(this)
            .setTitle("3-Mode Charging Studio\n$liveInfo")
            .setSingleChoiceItems(modes, checkedIdx) { dlg, which ->
                NovaWidgetEffectsEngine.setChargeModeOverride(this, keys[which])
                widgetPreviewCache.evictAll()
                refreshWidgetsAsync(force = true)
                renderWidgetStudioCards()
                Toast.makeText(this, "Charging mode set to ${keys[which].uppercase(Locale.ENGLISH)}", Toast.LENGTH_SHORT).show()
                dlg.dismiss()
            }
            .setNegativeButton("Close", null)
            .show()
    }

    private fun showMusicDeckStyleDialog() {
        if (!requireWidgetCustomization("Music Deck Style Studio")) return
        val cur = NovaWidgetEffectsEngine.getMusicDeckStyle(this)
        val items = arrayOf(
            "Style A: Vinyl Turntable (Circular Vinyl + Tonearm)",
            "Style B: Acoustic Ribbon (Sweeping Wave + Carbon Cover)",
            "Style C: Nothing Audio Strip (Minimal Matte-Carbon Deck)"
        )
        AlertDialog.Builder(this)
            .setTitle("Choose Music Widget Deck Style")
            .setSingleChoiceItems(items, cur) { dlg, which ->
                NovaWidgetEffectsEngine.setMusicDeckStyle(this, which)
                widgetPreviewCache.evictAll()
                refreshWidgetsAsync(force = true)
                renderWidgetStudioCards()
                Toast.makeText(this, "Music Deck style applied!", Toast.LENGTH_SHORT).show()
                dlg.dismiss()
            }
            .setNegativeButton("Close", null)
            .show()
    }

    private fun showRoutineEditorDialog() {
        if (!requireWidgetCustomization("Daily Routine Checklist Editor")) return
        val tasks = NovaWidgetEffectsEngine.getRoutineTasks(this)
        val meta = NovaWidgetEffectsEngine.getWidgetMeta(this, "wid_routine_list")
        val d = resources.displayMetrics.density
        fun px(v: Int) = (v * d).toInt()
        var scrimPct = meta.scrimPct

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(px(18), px(12), px(18), px(8))
        }

        val etHeader = EditText(this).apply {
            hint = "Header Title (e.g. DAILY ROUTINE)"
            setText(meta.customTitle.ifBlank { "DAILY ROUTINE" })
            setSingleLine(true)
        }
        root.addView(etHeader)

        val rows = mutableListOf<Triple<CheckBox, EditText, EditText>>()
        for (i in 0 until 4) {
            val item = tasks.getOrNull(i) ?: NovaWidgetEffectsEngine.RoutineTaskItem("", "", false)
            val r = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = px(6) }
            }
            val cb = CheckBox(this).apply { isChecked = item.done }
            val etT = EditText(this).apply {
                hint = "Task ${i + 1}"; setText(item.title); setSingleLine(true)
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.5f)
            }
            val etTm = EditText(this).apply {
                hint = "05:30"; setText(item.timeTag); setSingleLine(true)
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 0.7f)
            }
            r.addView(cb); r.addView(etT); r.addView(etTm)
            rows.add(Triple(cb, etT, etTm))
            root.addView(r)
        }

        val bgRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = px(10) }
        }
        bgRow.addView(Button(this).apply {
            text = if (meta.bgPhotoUri.isNotBlank()) "Change BG Photo" else "+ Set BG Photo"
            isAllCaps = false
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            setOnClickListener {
                pendingPremiumWidgetPhotoKey = "meta_wid_routine_list"
                premiumWidgetPhotoPicker.launch(arrayOf("image/*"))
            }
        })
        if (meta.bgPhotoUri.isNotBlank()) {
            bgRow.addView(Button(this).apply {
                text = "Clear BG"; isAllCaps = false
                setOnClickListener {
                    NovaWidgetEffectsEngine.saveWidgetMeta(this@MainActivity, "wid_routine_list", meta.copy(bgPhotoUri = ""))
                    widgetPreviewCache.evictAll(); refreshWidgetsAsync(force = true); renderWidgetStudioCards()
                }
            })
        }
        root.addView(bgRow)

        val tvScrim = TextView(this).apply { text = "BG Scrim Darkness: $scrimPct%"; textSize = 11f; setPadding(0, px(8), 0, px(2)) }
        val sbScrim = SeekBar(this).apply {
            max = 72; progress = (scrimPct - 20).coerceIn(0, 72)
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(sb: SeekBar?, p: Int, fromUser: Boolean) { scrimPct = (20 + p).coerceIn(20, 92); tvScrim.text = "BG Scrim Darkness: $scrimPct%" }
                override fun onStartTrackingTouch(sb: SeekBar?) {}
                override fun onStopTrackingTouch(sb: SeekBar?) {}
            })
        }
        root.addView(tvScrim); root.addView(sbScrim)

        AlertDialog.Builder(this)
            .setTitle("Edit Daily Routine Checklist")
            .setView(ScrollView(this).apply { addView(root) })
            .setPositiveButton("Save") { _, _ ->
                val updated = rows.mapNotNull { (cb, etT, etTm) ->
                    val title = etT.text.toString().trim()
                    if (title.isBlank()) null else NovaWidgetEffectsEngine.RoutineTaskItem(title, etTm.text.toString().trim(), cb.isChecked)
                }
                if (updated.isNotEmpty()) NovaWidgetEffectsEngine.saveRoutineTasks(this, updated)
                val latestM = NovaWidgetEffectsEngine.getWidgetMeta(this, "wid_routine_list")
                NovaWidgetEffectsEngine.saveWidgetMeta(this, "wid_routine_list", latestM.copy(customTitle = etHeader.text.toString().trim(), scrimPct = scrimPct))
                widgetPreviewCache.evictAll()
                refreshWidgetsAsync(force = true)
                renderWidgetStudioCards()
                Toast.makeText(this, "Daily Routine updated!", Toast.LENGTH_SHORT).show()
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun showMetaBgTextEditorDialog(widgetKey: String, title: String, showTextField: Boolean, textHint: String = "Top Label") {
        if (!requireWidgetCustomization("Customize $title")) return
        val meta = NovaWidgetEffectsEngine.getWidgetMeta(this, widgetKey)
        val d = resources.displayMetrics.density
        fun px(v: Int) = (v * d).toInt()
        var scrimPct = meta.scrimPct

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(px(18), px(12), px(18), px(8))
        }
        val etLbl = EditText(this).apply {
            hint = textHint; setText(meta.customTitle); setSingleLine(true)
            visibility = if (showTextField) View.VISIBLE else View.GONE
        }
        if (showTextField) root.addView(etLbl)

        val bgRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        bgRow.addView(Button(this).apply {
            text = if (meta.bgPhotoUri.isNotBlank()) "Change BG Photo" else "+ Pick BG Photo"
            isAllCaps = false
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            setOnClickListener {
                if (!requireBasicCustomMedia("Custom Widget BG Photo")) return@setOnClickListener
                pendingPremiumWidgetPhotoKey = "meta_$widgetKey"
                premiumWidgetPhotoPicker.launch(arrayOf("image/*"))
            }
        })
        if (meta.bgPhotoUri.isNotBlank()) {
            bgRow.addView(Button(this).apply {
                text = "Clear BG"; isAllCaps = false
                setOnClickListener {
                    NovaWidgetEffectsEngine.saveWidgetMeta(this@MainActivity, widgetKey, meta.copy(bgPhotoUri = ""))
                    widgetPreviewCache.evictAll(); refreshWidgetsAsync(force = true); renderWidgetStudioCards()
                    Toast.makeText(this@MainActivity, "Background cleared", Toast.LENGTH_SHORT).show()
                }
            })
        }
        root.addView(bgRow)

        val tvScrim = TextView(this).apply { text = "BG Scrim Darkness: $scrimPct%"; textSize = 11f; setPadding(0, px(10), 0, px(2)) }
        val sbScrim = SeekBar(this).apply {
            max = 72; progress = (scrimPct - 20).coerceIn(0, 72)
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(sb: SeekBar?, p: Int, fromUser: Boolean) { scrimPct = (20 + p).coerceIn(20, 92); tvScrim.text = "BG Scrim Darkness: $scrimPct%" }
                override fun onStartTrackingTouch(sb: SeekBar?) {}
                override fun onStopTrackingTouch(sb: SeekBar?) {}
            })
        }
        root.addView(tvScrim); root.addView(sbScrim)

        AlertDialog.Builder(this)
            .setTitle("Customize $title")
            .setView(root)
            .setPositiveButton("Save") { _, _ ->
                val latest = NovaWidgetEffectsEngine.getWidgetMeta(this, widgetKey)
                NovaWidgetEffectsEngine.saveWidgetMeta(this, widgetKey, latest.copy(customTitle = if (showTextField) etLbl.text.toString().trim() else latest.customTitle, scrimPct = scrimPct))
                widgetPreviewCache.evictAll()
                refreshWidgetsAsync(force = true)
                renderWidgetStudioCards()
            }
            .setNegativeButton("Cancel", null)
            .show()
    }


    // ================= OMEGA-REBORN EDITORS (MOTION POLAROID VIDEO/GIF/PHOTO, TYPO, FOLDER, TIMELINE, MONOLITH) =================

    private fun requireWidgetCustomization(featureLabel: String): Boolean {
        if (NovaPremiumSystem.canCustomizeWidgets(this)) return true
        NovaPremiumSystem.showUpgradePromptDialog(
            activity = this,
            featureTitle = featureLabel,
            reason = "\"$featureLabel\" is protected by Customization Lock on Free plan. All 36 widgets are free to add — upgrade to Basic (₹49/mo) or Pro (₹99/mo) to unlock full editing, BG photos, GIF/Video & custom watermark!",
            recommendedTier = NovaPremiumSystem.TIER_BASIC
        ) {
            NovaPremiumSystem.openPremiumPlansDialog(this) {
                syncCloudAuthUiState()
                if (widgetGalleryBuilt) { widgetPreviewCache.evictAll(); renderWidgetStudioCards() }
            }
        }
        return false
    }

    private fun requireBasicCustomMedia(featureLabel: String): Boolean =
        requireWidgetCustomization(featureLabel)

    private fun updateStudioPlanBannerText() {
        val tv = tvStudioPlanBanner ?: return
        tv.text = "ALL 36 WIDGETS 100% UNLOCKED  •  UNLIMITED SLOTS  •  FREE CUSTOMIZE"
    }

    private fun showPolaroidMotionEditorDialog() {
        if (!requireBasicCustomMedia("Animated Video / GIF / Photo Polaroid")) return
        val cur = NovaRebornHub.getPolaroidConfig(this)
        val d = resources.displayMetrics.density
        fun px(v: Int) = (v * d).toInt()
        var flipMs = cur.flipMs

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(px(18), px(12), px(18), px(8))
        }

        val mediaRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        mediaRow.addView(Button(this).apply {
            text = if (cur.mediaUri.isNotBlank()) "Change Video / GIF / Photo" else "+ Pick Video / GIF / Photo"
            isAllCaps = false
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            setOnClickListener {
                polaroidMediaPicker.launch(arrayOf("image/*", "video/*"))
            }
        })
        if (cur.mediaUri.isNotBlank()) {
            mediaRow.addView(Button(this).apply {
                text = "Clear"
                isAllCaps = false
                setOnClickListener {
                    NovaRebornHub.savePolaroidConfig(this@MainActivity, cur.copy(mediaUri = "", mediaType = ""))
                    widgetPreviewCache.evictAll()
                    refreshWidgetsAsync(force = true)
                    renderWidgetStudioCards()
                    Toast.makeText(this@MainActivity, "Polaroid media cleared!", Toast.LENGTH_SHORT).show()
                }
            })
        }
        root.addView(mediaRow)

        val statusTxt = when {
            cur.mediaUri.isBlank() -> "No media selected (supports MP4 Video, Animated GIF & Photo)"
            cur.mediaType == "video" -> "Active: 16-Frame Smooth Video Clip Loop (Home Screen Playback)"
            cur.mediaType == "gif" -> "Active: 16-Frame Smooth GIF Loop (Home Screen Playback)"
            else -> "Active: Static HD Photo"
        }
        root.addView(TextView(this).apply {
            text = statusTxt; textSize = 11f; setPadding(0, px(6), 0, px(10))
        })

        val etIssue = EditText(this).apply { hint = "Top Header (e.g. ISSUE 01)"; setText(cur.issueTag); setSingleLine(true) }
        val etCap = EditText(this).apply { hint = "Bottom Caption (e.g. WINTER FRAME)"; setText(cur.caption); setSingleLine(true) }
        val etDate = EditText(this).apply { hint = "Date Stamp (blank = auto DEC 2026)"; setText(cur.dateStamp); setSingleLine(true) }
        root.addView(etIssue); root.addView(etCap); root.addView(etDate)

        val tvSpeed = TextView(this).apply {
            text = "Video Speed: ${flipMs}ms/frame (~${(1000 / flipMs.coerceAtLeast(65))} FPS)"
            textSize = 11f; setTypeface(null, Typeface.BOLD); setPadding(0, px(10), 0, px(4))
        }
        val sbSpeed = SeekBar(this).apply {
            max = 195; progress = (flipMs - 65).coerceIn(0, 195)
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(sb: SeekBar?, p: Int, fromUser: Boolean) {
                    flipMs = (65 + p).coerceIn(65, 260)
                    tvSpeed.text = "Video Speed: ${flipMs}ms/frame (~${(1000 / flipMs)} FPS)"
                }
                override fun onStartTrackingTouch(sb: SeekBar?) {}
                override fun onStopTrackingTouch(sb: SeekBar?) {}
            })
        }
        root.addView(tvSpeed); root.addView(sbSpeed)

        AlertDialog.Builder(this)
            .setTitle("Edit Issue 01 Motion Polaroid")
            .setView(ScrollView(this).apply { addView(root) })
            .setPositiveButton("Save & Apply") { _, _ ->
                val latest = NovaRebornHub.getPolaroidConfig(this)
                NovaRebornHub.savePolaroidConfig(
                    this,
                    latest.copy(
                        issueTag = etIssue.text.toString().trim().ifBlank { "ISSUE 01" },
                        caption = etCap.text.toString().trim().ifBlank { "WINTER FRAME" },
                        dateStamp = etDate.text.toString().trim(),
                        flipMs = flipMs
                    )
                )
                widgetPreviewCache.evictAll()
                refreshWidgetsAsync(force = true)
                renderWidgetStudioCards()
                Toast.makeText(this, "Issue 01 Motion Polaroid updated!", Toast.LENGTH_SHORT).show()
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun showTypoClockEditorDialog() {
        if (!requireWidgetCustomization("Editorial Typo Clock Editor")) return
        val meta = NovaWidgetEffectsEngine.getWidgetMeta(this, "wid_reborn_typo")
        val d = resources.displayMetrics.density
        fun px(v: Int) = (v * d).toInt()
        var typoMode = NovaRebornHub.getTypoStyle(this)
        var scrimPct = meta.scrimPct

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(px(18), px(12), px(18), px(8))
        }
        val styleNames = listOf("HOLLOW", "DUOTONE", "SPLIT")
        val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        val btns = mutableListOf<TextView>()
        fun syncStyle() {
            btns.forEachIndexed { idx, tv ->
                val sel = idx == typoMode
                tv.setTextColor(if (sel) Color.parseColor("#04060A") else Color.WHITE)
                tv.background = GradientDrawable().apply { cornerRadius = px(10).toFloat(); setColor(if (sel) Color.WHITE else Color.parseColor("#1E293B")) }
            }
        }
        styleNames.forEachIndexed { idx, lbl ->
            val tv = TextView(this).apply {
                text = lbl; textSize = 10.5f; setTypeface(null, Typeface.BOLD); gravity = Gravity.CENTER
                setPadding(px(6), px(9), px(6), px(9))
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = px(6) }
                setOnClickListener { typoMode = idx; syncStyle() }
            }
            btns.add(tv); row.addView(tv)
        }
        syncStyle()
        root.addView(row)

        val etTag = EditText(this).apply { hint = "Corner Tag (e.g. LKO • UP)"; setText(meta.customTitle); setSingleLine(true) }
        root.addView(etTag)

        val bgRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        bgRow.addView(Button(this).apply {
            text = if (meta.bgPhotoUri.isNotBlank()) "Change BG Photo" else "+ Pick BG Photo"
            isAllCaps = false; layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            setOnClickListener {
                if (!requireBasicCustomMedia("Custom Typo Clock BG")) return@setOnClickListener
                pendingPremiumWidgetPhotoKey = "meta_wid_reborn_typo"; premiumWidgetPhotoPicker.launch(arrayOf("image/*"))
            }
        })
        if (meta.bgPhotoUri.isNotBlank()) {
            bgRow.addView(Button(this).apply {
                text = "Clear BG"; isAllCaps = false
                setOnClickListener {
                    NovaWidgetEffectsEngine.saveWidgetMeta(this@MainActivity, "wid_reborn_typo", meta.copy(bgPhotoUri = ""))
                    widgetPreviewCache.evictAll(); refreshWidgetsAsync(force = true); renderWidgetStudioCards()
                }
            })
        }
        root.addView(bgRow)

        val tvScrim = TextView(this).apply { text = "BG Scrim Darkness: $scrimPct%"; textSize = 11f; setPadding(0, px(8), 0, px(2)) }
        val sb = SeekBar(this).apply {
            max = 72; progress = (scrimPct - 20).coerceIn(0, 72)
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(s: SeekBar?, p: Int, u: Boolean) { scrimPct = (20 + p).coerceIn(20, 92); tvScrim.text = "BG Scrim Darkness: $scrimPct%" }
                override fun onStartTrackingTouch(s: SeekBar?) {}
                override fun onStopTrackingTouch(s: SeekBar?) {}
            })
        }
        root.addView(tvScrim); root.addView(sb)

        AlertDialog.Builder(this)
            .setTitle("Edit Editorial Typo Clock")
            .setView(root)
            .setPositiveButton("Save") { _, _ ->
                NovaRebornHub.setTypoStyle(this, typoMode)
                val latest = NovaWidgetEffectsEngine.getWidgetMeta(this, "wid_reborn_typo")
                NovaWidgetEffectsEngine.saveWidgetMeta(this, "wid_reborn_typo", latest.copy(customTitle = etTag.text.toString().trim(), scrimPct = scrimPct))
                widgetPreviewCache.evictAll(); refreshWidgetsAsync(force = true); renderWidgetStudioCards()
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun showCarbonFolderEditorDialog() {
        if (!requireWidgetCustomization("Carbon Folder Pack & BG Editor")) return
        val meta = NovaWidgetEffectsEngine.getWidgetMeta(this, "wid_reborn_folder")
        val d = resources.displayMetrics.density
        fun px(v: Int) = (v * d).toInt()
        var pack = NovaRebornHub.getFolderPack(this)
        var scrimPct = meta.scrimPct

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(px(18), px(12), px(18), px(8))
        }
        val names = listOf("DEV PACK", "STUDY PACK", "CHILL PACK")
        val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        val btns = mutableListOf<TextView>()
        fun syncPack() {
            btns.forEachIndexed { idx, tv ->
                val sel = idx == pack
                tv.setTextColor(if (sel) Color.parseColor("#04060A") else Color.WHITE)
                tv.background = GradientDrawable().apply { cornerRadius = px(10).toFloat(); setColor(if (sel) Color.WHITE else Color.parseColor("#1E293B")) }
            }
        }
        names.forEachIndexed { idx, lbl ->
            val tv = TextView(this).apply {
                text = lbl; textSize = 10f; setTypeface(null, Typeface.BOLD); gravity = Gravity.CENTER
                setPadding(px(4), px(9), px(4), px(9))
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = px(6) }
                setOnClickListener { pack = idx; syncPack() }
            }
            btns.add(tv); row.addView(tv)
        }
        syncPack()
        root.addView(row)

        val etTitle = EditText(this).apply { hint = "Folder Title (e.g. CARBON DOCK)"; setText(meta.customTitle); setSingleLine(true) }
        root.addView(etTitle)

        val bgRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        bgRow.addView(Button(this).apply {
            text = if (meta.bgPhotoUri.isNotBlank()) "Change BG Photo" else "+ Pick BG Photo"
            isAllCaps = false; layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            setOnClickListener {
                if (!requireBasicCustomMedia("Custom Carbon Folder BG")) return@setOnClickListener
                pendingPremiumWidgetPhotoKey = "meta_wid_reborn_folder"; premiumWidgetPhotoPicker.launch(arrayOf("image/*"))
            }
        })
        if (meta.bgPhotoUri.isNotBlank()) {
            bgRow.addView(Button(this).apply {
                text = "Clear BG"; isAllCaps = false
                setOnClickListener {
                    NovaWidgetEffectsEngine.saveWidgetMeta(this@MainActivity, "wid_reborn_folder", meta.copy(bgPhotoUri = ""))
                    widgetPreviewCache.evictAll(); refreshWidgetsAsync(force = true); renderWidgetStudioCards()
                }
            })
        }
        root.addView(bgRow)

        val tvScrim = TextView(this).apply { text = "BG Scrim Darkness: $scrimPct%"; textSize = 11f; setPadding(0, px(8), 0, px(2)) }
        val sb = SeekBar(this).apply {
            max = 72; progress = (scrimPct - 20).coerceIn(0, 72)
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(s: SeekBar?, p: Int, u: Boolean) { scrimPct = (20 + p).coerceIn(20, 92); tvScrim.text = "BG Scrim Darkness: $scrimPct%" }
                override fun onStartTrackingTouch(s: SeekBar?) {}
                override fun onStopTrackingTouch(s: SeekBar?) {}
            })
        }
        root.addView(tvScrim); root.addView(sb)

        AlertDialog.Builder(this)
            .setTitle("Edit Monochrome Carbon Folder")
            .setView(root)
            .setPositiveButton("Save") { _, _ ->
                NovaRebornHub.setFolderPack(this, pack)
                val latest = NovaWidgetEffectsEngine.getWidgetMeta(this, "wid_reborn_folder")
                NovaWidgetEffectsEngine.saveWidgetMeta(this, "wid_reborn_folder", latest.copy(customTitle = etTitle.text.toString().trim(), scrimPct = scrimPct))
                widgetPreviewCache.evictAll(); refreshWidgetsAsync(force = true); renderWidgetStudioCards()
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun showDayTimelineEditorDialog() {
        if (!requireWidgetCustomization("Day Timeline Editor")) return
        val tl = NovaRebornHub.getTimelineConfig(this)
        val meta = NovaWidgetEffectsEngine.getWidgetMeta(this, "wid_reborn_timeline")
        val d = resources.displayMetrics.density
        fun px(v: Int) = (v * d).toInt()
        var scrimPct = meta.scrimPct

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(px(18), px(12), px(18), px(8))
        }
        val etNowT = EditText(this).apply { hint = "NOW Focus Task"; setText(tl.nowTitle); setSingleLine(true) }
        val etNowTm = EditText(this).apply { hint = "NOW Label (e.g. NOW)"; setText(tl.nowTime); setSingleLine(true) }
        val etNextT = EditText(this).apply { hint = "NEXT UP Task"; setText(tl.nextTitle); setSingleLine(true) }
        val etNextTm = EditText(this).apply { hint = "NEXT Time (e.g. 20:30)"; setText(tl.nextTime); setSingleLine(true) }
        root.addView(etNowT); root.addView(etNowTm); root.addView(etNextT); root.addView(etNextTm)

        val bgRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        bgRow.addView(Button(this).apply {
            text = if (meta.bgPhotoUri.isNotBlank()) "Change BG Photo" else "+ Pick BG Photo"
            isAllCaps = false; layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            setOnClickListener {
                if (!requireBasicCustomMedia("Custom Timeline BG")) return@setOnClickListener
                pendingPremiumWidgetPhotoKey = "meta_wid_reborn_timeline"; premiumWidgetPhotoPicker.launch(arrayOf("image/*"))
            }
        })
        if (meta.bgPhotoUri.isNotBlank()) {
            bgRow.addView(Button(this).apply {
                text = "Clear BG"; isAllCaps = false
                setOnClickListener {
                    NovaWidgetEffectsEngine.saveWidgetMeta(this@MainActivity, "wid_reborn_timeline", meta.copy(bgPhotoUri = ""))
                    widgetPreviewCache.evictAll(); refreshWidgetsAsync(force = true); renderWidgetStudioCards()
                }
            })
        }
        root.addView(bgRow)

        val tvScrim = TextView(this).apply { text = "BG Scrim Darkness: $scrimPct%"; textSize = 11f; setPadding(0, px(8), 0, px(2)) }
        val sb = SeekBar(this).apply {
            max = 72; progress = (scrimPct - 20).coerceIn(0, 72)
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(s: SeekBar?, p: Int, u: Boolean) { scrimPct = (20 + p).coerceIn(20, 92); tvScrim.text = "BG Scrim Darkness: $scrimPct%" }
                override fun onStartTrackingTouch(s: SeekBar?) {}
                override fun onStopTrackingTouch(s: SeekBar?) {}
            })
        }
        root.addView(tvScrim); root.addView(sb)

        AlertDialog.Builder(this)
            .setTitle("Edit Live Day Timeline")
            .setView(ScrollView(this).apply { addView(root) })
            .setPositiveButton("Save") { _, _ ->
                NovaRebornHub.saveTimelineConfig(
                    this,
                    NovaRebornHub.TimelineConfig(
                        nowTitle = etNowT.text.toString(),
                        nowTime = etNowTm.text.toString(),
                        nextTitle = etNextT.text.toString(),
                        nextTime = etNextTm.text.toString()
                    )
                )
                val latest = NovaWidgetEffectsEngine.getWidgetMeta(this, "wid_reborn_timeline")
                NovaWidgetEffectsEngine.saveWidgetMeta(this, "wid_reborn_timeline", latest.copy(scrimPct = scrimPct))
                widgetPreviewCache.evictAll(); refreshWidgetsAsync(force = true); renderWidgetStudioCards()
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun showRoyalMonolithEditorDialog() {
        if (!requireWidgetCustomization("Editorial Signature Monolith Editor")) return
        val meta = NovaWidgetEffectsEngine.getWidgetMeta(this, "wid_royal_greeting")
        val curMotto = NovaPremiumWidgetsHub.getCustomText(this, "wid_royal_greeting", "")
        val hasBg = NovaPremiumWidgetsHub.getWidgetPhotoUri(this, "wid_royal_greeting").isNotBlank()
        val d = resources.displayMetrics.density
        fun px(v: Int) = (v * d).toInt()

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(px(18), px(12), px(18), px(8))
        }
        val etName = EditText(this).apply {
            hint = "Display Name (blank = auto Title Case)"
            setText(meta.customTitle); setSingleLine(true)
        }
        val etMotto = EditText(this).apply {
            hint = "Bottom Motto (e.g. THINK DIFFERENT • CREATE INFINITE)"
            setText(curMotto); setSingleLine(true)
        }
        root.addView(etName); root.addView(etMotto)

        val bgRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        bgRow.addView(Button(this).apply {
            text = if (hasBg) "Change BG Photo" else "+ Pick BG Photo"
            isAllCaps = false; layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            setOnClickListener {
                if (!requireBasicCustomMedia("Custom Signature BG Photo")) return@setOnClickListener
                pendingPremiumWidgetPhotoKey = "wid_royal_greeting"; premiumWidgetPhotoPicker.launch(arrayOf("image/*"))
            }
        })
        if (hasBg) {
            bgRow.addView(Button(this).apply {
                text = "Clear BG"; isAllCaps = false
                setOnClickListener {
                    NovaPremiumWidgetsHub.setWidgetPhotoUri(this@MainActivity, "wid_royal_greeting", "")
                    widgetPreviewCache.evictAll(); refreshWidgetsAsync(force = true); renderWidgetStudioCards()
                    Toast.makeText(this@MainActivity, "Background photo removed!", Toast.LENGTH_SHORT).show()
                }
            })
        }
        root.addView(bgRow)

        AlertDialog.Builder(this)
            .setTitle("Edit Editorial Signature Monolith")
            .setView(root)
            .setPositiveButton("Save") { _, _ ->
                NovaWidgetEffectsEngine.saveWidgetMeta(this, "wid_royal_greeting", meta.copy(customTitle = etName.text.toString().trim()))
                NovaPremiumWidgetsHub.setCustomText(this, "wid_royal_greeting", etMotto.text.toString().trim())
                widgetPreviewCache.evictAll(); refreshWidgetsAsync(force = true); renderWidgetStudioCards()
                Toast.makeText(this, "Signature Monolith updated!", Toast.LENGTH_SHORT).show()
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun showFullStudioPreviewDialog(item: StudioWidgetCardItem) {
        val d = resources.displayMetrics.density
        fun px(v: Int) = (v * d).toInt()
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setBackgroundColor(Color.parseColor("#080D18"))
            setPadding(px(16), px(16), px(16), px(12))
        }
        val iv = ImageView(this).apply {
            adjustViewBounds = true
            scaleType = ImageView.ScaleType.FIT_CENTER
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                px(if (item.sizeTag == "4x1") 126 else 224)
            )
        }
        val sig = "${item.id}|${computeWidgetStyleCacheSig()}"
        val cached = widgetPreviewCache.get(sig)
        if (cached != null && !cached.isRecycled) {
            iv.setImageBitmap(cached)
        } else {
            val appCtx = applicationContext
            widgetRenderExecutor.execute {
                val bmp = try { renderAccuratePreviewBitmapBg(appCtx, item) } catch (_: Throwable) { null }
                if (bmp != null) {
                    widgetPreviewCache.put(sig, bmp)
                    runOnUiThread { if (!isFinishing && !isDestroyed) iv.setImageBitmap(bmp) }
                }
            }
        }
        box.addView(iv)
        box.addView(TextView(this).apply {
            text = "${item.title}  [${item.sizeTag} • ${item.category}]"
            setTextColor(Color.WHITE); textSize = 14f; setTypeface(null, Typeface.BOLD)
            setPadding(0, px(12), 0, px(4))
        })
        box.addView(TextView(this).apply {
            text = item.desc
            setTextColor(Color.parseColor("#94A3B8")); textSize = 11.8f; gravity = Gravity.CENTER
        })
        AlertDialog.Builder(this)
            .setTitle("Accurate Live Preview")
            .setView(box)
            .setPositiveButton("Add to Home Screen") { _, _ -> pinWidgetToHomeScreen(item.providerClass, item.title, item.id) }
            .setNegativeButton("Close", null)
            .show()
    }

    private fun buildWidgetGallery() {
        widgetGalleryContainer.removeAllViews()
        // 0. Premium Plan Status + Active Widget Slots + Custom Watermark Control Strip
        val planBar = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                intArrayOf(Color.parseColor("#EE101C34"), Color.parseColor("#EE050912"))
            ).apply {
                cornerRadius = dp(18).toFloat()
                setStroke(dp(1), Color.parseColor("#88FACC15"))
            }
            setPadding(dp(12), dp(10), dp(12), dp(10))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(10) }
        }
        val tvPlanStat = TextView(this).apply {
            setTextColor(Color.parseColor("#FDE047"))
            textSize = 11f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }
        tvStudioPlanBanner = tvPlanStat
        updateStudioPlanBannerText()
        planBar.addView(tvPlanStat)

        val planActRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(8) }
        }
        val btnWm = TextView(this).apply {
            text = "Watermark / Brand"
            setTextColor(Color.WHITE); textSize = 11f; setTypeface(null, Typeface.BOLD); gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                cornerRadius = dp(11).toFloat(); setColor(Color.parseColor("#CC0A182E")); setStroke(dp(1), Color.parseColor("#6638BDF8"))
            }
            setPadding(dp(8), dp(8), dp(8), dp(8))
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp(6) }
            setOnClickListener {
                NovaPremiumSystem.showWatermarkEditorDialog(this@MainActivity) {
                    widgetPreviewCache.evictAll()
                    refreshWidgetsAsync(force = true)
                    renderWidgetStudioCards()
                    updateStudioPlanBannerText()
                }
            }
        }
        val btnProGold = TextView(this).apply {
            fun syncGoldBtn() {
                val hasPro = NovaPremiumSystem.hasProAccess(this@MainActivity)
                val goldOn = NovaPremiumSystem.isProGoldActive(this@MainActivity)
                text = when {
                    !hasPro -> "VIP Gold (Pro)"
                    goldOn -> "VIP Gold: ON"
                    else -> "VIP Gold: OFF"
                }
                setTextColor(Color.parseColor(if (goldOn) "#0B0802" else "#FDE047"))
                background = GradientDrawable(
                    GradientDrawable.Orientation.LEFT_RIGHT,
                    if (goldOn) intArrayOf(Color.parseColor("#FEF08A"), Color.parseColor("#EAB308"))
                    else intArrayOf(Color.parseColor("#CC141006"), Color.parseColor("#CC0A0804"))
                ).apply {
                    cornerRadius = dp(11).toFloat()
                    if (!goldOn) setStroke(dp(1), Color.parseColor("#88EAB308"))
                }
            }
            textSize = 10.6f; setTypeface(null, Typeface.BOLD); gravity = Gravity.CENTER
            setPadding(dp(6), dp(8), dp(6), dp(8))
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp(6) }
            syncGoldBtn()
            setOnClickListener {
                if (!NovaPremiumSystem.hasProAccess(this@MainActivity)) {
                    NovaPremiumSystem.showUpgradePromptDialog(
                        activity = this@MainActivity,
                        featureTitle = "Brushed-Gold VIP Finish (All 36 Widgets)",
                        reason = "Apply the luxury Brushed-Gold Metal VIP finish (Obsidian-Gold sheen, golden micro-circuits, double gold bevel frame & metallic rivets) across ALL 36 widgets with NovaPulse Pro!",
                        recommendedTier = NovaPremiumSystem.TIER_PRO_MONTHLY
                    ) {
                        NovaPremiumSystem.openPremiumPlansDialog(this@MainActivity) {
                            syncCloudAuthUiState()
                            widgetPreviewCache.evictAll()
                            buildWidgetGallery()
                            refreshWidgetsAsync(force = true)
                        }
                    }
                    return@setOnClickListener
                }
                val next = !NovaPremiumSystem.isProGoldEditionEnabled(this@MainActivity)
                NovaPremiumSystem.setProGoldEditionEnabled(this@MainActivity, next)
                syncGoldBtn()
                widgetPreviewCache.evictAll()
                buildWidgetGallery()
                refreshWidgetsAsync(force = true)
                Toast.makeText(
                    this@MainActivity,
                    if (next) "Brushed-Gold VIP Edition ON for ALL 36 widgets!" else "VIP Gold OFF — using standard palette",
                    Toast.LENGTH_SHORT
                ).show()
            }
        }
        val btnPlans = TextView(this).apply {
            text = if (NovaPremiumSystem.hasProAccess(this@MainActivity)) "VIP Plan" else "Upgrade"
            setTextColor(Color.parseColor("#040812")); textSize = 10.6f; setTypeface(null, Typeface.BOLD); gravity = Gravity.CENTER
            background = GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT,
                intArrayOf(Color.parseColor("#FDE047"), Color.parseColor("#F59E0B"))
            ).apply { cornerRadius = dp(11).toFloat() }
            setPadding(dp(6), dp(8), dp(6), dp(8))
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 0.85f)
            setOnClickListener {
                NovaPremiumSystem.openPremiumPlansDialog(this@MainActivity) {
                    syncCloudAuthUiState()
                    widgetPreviewCache.evictAll()
                    buildWidgetGallery()
                    refreshWidgetsAsync(force = true)
                }
            }
        }
        planActRow.addView(btnWm); planActRow.addView(btnProGold); planActRow.addView(btnPlans)
        planBar.addView(planActRow)
        widgetGalleryContainer.addView(planBar)

        // 1. OMEGA-MAX Studio Card with 360-degree Color Wheel & Palettes
        val studioCard = NovaWidgetEffectsEngine.buildColorStudioCard(
            activity = this,
            onOpenEffectsSection = { },
            onConfigApplied = {
                widgetPreviewCache.evictAll()
                refreshWidgetsAsync(force = true)
                buildWidgetGallery()
            }
        )
        widgetGalleryContainer.addView(studioCard)

        // 2. Category Filter Pill Bar (ALL 30 | NEW 8 | CLOCK | POWER | GOOGLE | MUSIC | STUDY | CLASSIC)
        val cats = listOf(
            "ALL" to "ALL (36)",
            "NEW" to "NEW (6)",
            "CLOCK" to "CLOCK",
            "POWER" to "POWER",
            "GOOGLE" to "GOOGLE",
            "MUSIC" to "MUSIC",
            "STUDY" to "STUDY",
            "CLASSIC" to "CLASSIC"
        )
        val catRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        val catBtns = LinkedHashMap<String, TextView>()
        fun styleCatBtns() {
            for ((k, tv) in catBtns) {
                val sel = activeWidgetCategory == k
                tv.setTextColor(if (sel) Color.parseColor("#04060A") else Color.parseColor("#CBD5E1"))
                tv.background = GradientDrawable().apply {
                    cornerRadius = dp(14).toFloat()
                    if (sel) {
                        setColor(Color.parseColor("#F8FAFC"))
                    } else {
                        setColor(Color.parseColor("#CC0A111E"))
                        setStroke(dp(1), Color.parseColor(if (k == "NEW") "#88EF4444" else "#4438BDF8"))
                    }
                }
            }
        }
        for ((k, lbl) in cats) {
            val tv = TextView(this).apply {
                text = lbl; textSize = 10.5f
                typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
                gravity = Gravity.CENTER
                setPadding(dp(13), dp(8), dp(13), dp(8))
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { marginEnd = dp(7) }
                setOnClickListener {
                    activeWidgetCategory = k
                    styleCatBtns()
                    renderWidgetStudioCards()
                }
            }
            catBtns[k] = tv
            catRow.addView(tv)
        }
        styleCatBtns()
        widgetGalleryContainer.addView(HorizontalScrollView(this).apply {
            isHorizontalScrollBarEnabled = false
            overScrollMode = View.OVER_SCROLL_NEVER
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                topMargin = dp(2); bottomMargin = dp(8)
            }
            addView(catRow)
        })

        // 3. Dedicated Dynamic Cards List Container (re-renders smoothly on category switch without rebuilding Studio card!)
        val listBox = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        }
        widgetStudioListContainer = listBox
        widgetGalleryContainer.addView(listBox)
        renderWidgetStudioCards()
    }

    private fun renderWidgetStudioCards() {
        val listBox = widgetStudioListContainer ?: return
        listBox.removeAllViews()
        val all = buildAll30StudioWidgets()
        val filtered = when (activeWidgetCategory) {
            "ALL" -> all
            "NEW" -> all.filter { it.isNewOmega }
            else -> all.filter { it.category == activeWidgetCategory }
        }
        val styleSig = computeWidgetStyleCacheSig()
        val appCtx = applicationContext

        for (item in filtered) {
            val card = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                background = GradientDrawable(
                    GradientDrawable.Orientation.TL_BR,
                    intArrayOf(Color.parseColor("#F00A101E"), Color.parseColor("#F504060B"))
                ).apply {
                    cornerRadius = dp(20).toFloat()
                    setStroke(dp(1), Color.parseColor(if (item.isNewOmega) "#77EF4444" else "#4438BDF8"))
                }
                setPadding(dp(12), dp(11), dp(12), dp(11))
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { bottomMargin = dp(10) }
            }

            // TOP HEADER: Title + Badges + 1-Tap Add CTA
            val topRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
            val infoCol = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp(8) }
            }
            val badgeRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
            badgeRow.addView(TextView(this).apply {
                text = item.sizeTag
                setTextColor(Color.WHITE); textSize = 9f; typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
                background = GradientDrawable().apply { cornerRadius = dp(6).toFloat(); setColor(Color.parseColor("#2638BDF8")) }
                setPadding(dp(6), dp(2), dp(6), dp(2))
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { marginEnd = dp(5) }
            })
            badgeRow.addView(TextView(this).apply {
                text = item.category
                setTextColor(Color.parseColor("#94A3B8")); textSize = 9f; typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
                background = GradientDrawable().apply { cornerRadius = dp(6).toFloat(); setColor(Color.parseColor("#1AFFFFFF")) }
                setPadding(dp(6), dp(2), dp(6), dp(2))
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { marginEnd = dp(5) }
            })
            if (item.isNewOmega) {
                badgeRow.addView(TextView(this).apply {
                    text = "NEW"
                    setTextColor(Color.WHITE); textSize = 8.5f; typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
                    background = GradientDrawable().apply { cornerRadius = dp(6).toFloat(); setColor(Color.parseColor("#DC2626")) }
                    setPadding(dp(6), dp(2), dp(6), dp(2))
                })
            }
            infoCol.addView(badgeRow)
            infoCol.addView(TextView(this).apply {
                text = item.title
                setTextColor(Color.WHITE); textSize = 13.5f; setTypeface(null, Typeface.BOLD)
                setPadding(0, dp(4), 0, 0)
            })
            infoCol.addView(TextView(this).apply {
                text = item.desc
                setTextColor(Color.parseColor("#94A3B8")); textSize = 10.2f
                setPadding(0, dp(1), 0, 0)
            })

            val custUnlocked = NovaPremiumSystem.canCustomizeWidgets(this)
            if (!custUnlocked && item.editKind != "none") {
                badgeRow.addView(TextView(this).apply {
                    text = "CUSTOMIZE LOCK"
                    setTextColor(Color.parseColor("#FDE047")); textSize = 8.0f; typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
                    background = GradientDrawable().apply {
                        cornerRadius = dp(6).toFloat()
                        setColor(Color.parseColor("#26FACC15"))
                        setStroke(dp(1), Color.parseColor("#66FACC15"))
                    }
                    setPadding(dp(6), dp(2), dp(6), dp(2))
                    layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { marginStart = dp(5) }
                })
            }

            val btnAdd = TextView(this).apply {
                text = "+ Add"
                setTextColor(Color.parseColor("#04060A")); textSize = 11.2f; setTypeface(null, Typeface.BOLD); gravity = Gravity.CENTER
                background = GradientDrawable().apply {
                    cornerRadius = dp(13).toFloat()
                    setColor(Color.parseColor("#F8FAFC"))
                }
                setPadding(dp(14), dp(8), dp(14), dp(8))
                setOnClickListener { pinWidgetToHomeScreen(item.providerClass, item.title, item.id) }
            }
            topRow.addView(infoCol); topRow.addView(btnAdd)
            card.addView(topRow)

            // ACCURATE ASYNC LIVE PREVIEW STAGE (Background-rendered + LRU Cached -> ZERO Scroll Lag!)
            val previewH = when (item.sizeTag) {
                "4x1" -> dp(92)
                "2x2" -> dp(156)
                else -> dp(146)
            }
            val previewWrap = FrameLayout(this).apply {
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, previewH).apply { topMargin = dp(9) }
                background = GradientDrawable().apply {
                    cornerRadius = dp(15).toFloat()
                    setColor(Color.parseColor("#66020408"))
                    setStroke(dp(1), Color.parseColor("#24FFFFFF"))
                }
                setPadding(dp(8), dp(8), dp(8), dp(8))
                setOnClickListener { showFullStudioPreviewDialog(item) }
            }
            val ivPreview = ImageView(this).apply {
                layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
                scaleType = ImageView.ScaleType.FIT_CENTER
                tag = "${item.id}|$styleSig"
            }
            previewWrap.addView(ivPreview)
            card.addView(previewWrap)

            val cacheKey = "${item.id}|$styleSig"
            val hit = widgetPreviewCache.get(cacheKey)
            if (hit != null && !hit.isRecycled) {
                ivPreview.setImageBitmap(hit)
            } else {
                widgetRenderExecutor.execute {
                    val bmp = try { renderAccuratePreviewBitmapBg(appCtx, item) } catch (_: Throwable) { null }
                    if (bmp != null) {
                        widgetPreviewCache.put(cacheKey, bmp)
                        runOnUiThread {
                            if (uiInitialized && !isFinishing && !isDestroyed && ivPreview.tag == cacheKey) {
                                ivPreview.setImageBitmap(bmp)
                            }
                        }
                    }
                }
            }

            // SMART CONTEXT-AWARE ACTION BAR (Preview + Dedicated Editor Buttons!)
            val actRow = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(8) }
            }
            fun makeChip(lbl: String, colHex: String, onTap: () -> Unit): TextView = TextView(this).apply {
                text = lbl; setTextColor(Color.parseColor(colHex)); textSize = 10.2f; setTypeface(null, Typeface.BOLD); gravity = Gravity.CENTER
                background = GradientDrawable().apply {
                    cornerRadius = dp(11).toFloat()
                    setColor(Color.parseColor("#CC070D18"))
                    setStroke(dp(1), Color.argb(95, Color.red(Color.parseColor(colHex)), Color.green(Color.parseColor(colHex)), Color.blue(Color.parseColor(colHex))))
                }
                setPadding(dp(8), dp(7), dp(8), dp(7))
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp(6) }
                setOnClickListener { onTap() }
            }

            actRow.addView(makeChip("Zoom Preview", "#7DD3FC") { showFullStudioPreviewDialog(item) })

            when (item.editKind) {
                "reborn_polaroid" -> {
                    val pCfg = NovaRebornHub.getPolaroidConfig(this)
                    actRow.addView(makeChip("Video/GIF/Img", "#EF4444") { showPolaroidMotionEditorDialog() })
                    if (pCfg.mediaUri.isNotBlank()) {
                        actRow.addView(makeChip("Clear Media", "#FCA5A5") {
                            NovaRebornHub.savePolaroidConfig(this@MainActivity, pCfg.copy(mediaUri = "", mediaType = ""))
                            widgetPreviewCache.evictAll(); refreshWidgetsAsync(force = true); renderWidgetStudioCards()
                            Toast.makeText(this@MainActivity, "Polaroid media cleared!", Toast.LENGTH_SHORT).show()
                        })
                    }
                }
                "reborn_island" -> {
                    val m = NovaWidgetEffectsEngine.getWidgetMeta(this, item.id)
                    actRow.addView(makeChip("Edit Pill & BG", "#FDE047") {
                        showMetaBgTextEditorDialog(item.id, item.title, showTextField = true, textHint = "Custom Pill Text (blank = auto cycle)")
                    })
                    if (m.bgPhotoUri.isNotBlank()) {
                        actRow.addView(makeChip("Clear BG", "#FCA5A5") {
                            NovaWidgetEffectsEngine.saveWidgetMeta(this@MainActivity, item.id, m.copy(bgPhotoUri = ""))
                            widgetPreviewCache.evictAll(); refreshWidgetsAsync(force = true); renderWidgetStudioCards()
                            Toast.makeText(this@MainActivity, "BG removed!", Toast.LENGTH_SHORT).show()
                        })
                    }
                }
                "reborn_typo" -> {
                    val m = NovaWidgetEffectsEngine.getWidgetMeta(this, item.id)
                    actRow.addView(makeChip("Style & BG", "#FDE047") { showTypoClockEditorDialog() })
                    if (m.bgPhotoUri.isNotBlank()) {
                        actRow.addView(makeChip("Clear BG", "#FCA5A5") {
                            NovaWidgetEffectsEngine.saveWidgetMeta(this@MainActivity, item.id, m.copy(bgPhotoUri = ""))
                            widgetPreviewCache.evictAll(); refreshWidgetsAsync(force = true); renderWidgetStudioCards()
                            Toast.makeText(this@MainActivity, "BG removed!", Toast.LENGTH_SHORT).show()
                        })
                    }
                }
                "reborn_folder" -> {
                    val m = NovaWidgetEffectsEngine.getWidgetMeta(this, item.id)
                    actRow.addView(makeChip("Pack & BG", "#34D399") { showCarbonFolderEditorDialog() })
                    if (m.bgPhotoUri.isNotBlank()) {
                        actRow.addView(makeChip("Clear BG", "#FCA5A5") {
                            NovaWidgetEffectsEngine.saveWidgetMeta(this@MainActivity, item.id, m.copy(bgPhotoUri = ""))
                            widgetPreviewCache.evictAll(); refreshWidgetsAsync(force = true); renderWidgetStudioCards()
                            Toast.makeText(this@MainActivity, "BG removed!", Toast.LENGTH_SHORT).show()
                        })
                    }
                }
                "reborn_timeline" -> {
                    val m = NovaWidgetEffectsEngine.getWidgetMeta(this, item.id)
                    actRow.addView(makeChip("Edit Blocks", "#C084FC") { showDayTimelineEditorDialog() })
                    if (m.bgPhotoUri.isNotBlank()) {
                        actRow.addView(makeChip("Clear BG", "#FCA5A5") {
                            NovaWidgetEffectsEngine.saveWidgetMeta(this@MainActivity, item.id, m.copy(bgPhotoUri = ""))
                            widgetPreviewCache.evictAll(); refreshWidgetsAsync(force = true); renderWidgetStudioCards()
                            Toast.makeText(this@MainActivity, "BG removed!", Toast.LENGTH_SHORT).show()
                        })
                    }
                }
                "reborn_monolith" -> {
                    val m = NovaWidgetEffectsEngine.getWidgetMeta(this, item.id)
                    actRow.addView(makeChip("Edit & BG", "#FDE047") {
                        showMetaBgTextEditorDialog(item.id, item.title, showTextField = true, textHint = "Custom Event Title (blank = Exam Title)")
                    })
                    if (m.bgPhotoUri.isNotBlank()) {
                        actRow.addView(makeChip("Clear BG", "#FCA5A5") {
                            NovaWidgetEffectsEngine.saveWidgetMeta(this@MainActivity, item.id, m.copy(bgPhotoUri = ""))
                            widgetPreviewCache.evictAll(); refreshWidgetsAsync(force = true); renderWidgetStudioCards()
                            Toast.makeText(this@MainActivity, "BG removed!", Toast.LENGTH_SHORT).show()
                        })
                    }
                }
                "royal_monolith" -> {
                    val hasP = NovaPremiumWidgetsHub.getWidgetPhotoUri(this, item.id).isNotBlank()
                    actRow.addView(makeChip("Edit Name/BG", "#FDE047") { showRoyalMonolithEditorDialog() })
                    if (hasP) {
                        actRow.addView(makeChip("Clear BG", "#FCA5A5") {
                            NovaPremiumWidgetsHub.setWidgetPhotoUri(this@MainActivity, item.id, "")
                            widgetPreviewCache.evictAll(); refreshWidgetsAsync(force = true); renderWidgetStudioCards()
                            Toast.makeText(this@MainActivity, "BG photo removed!", Toast.LENGTH_SHORT).show()
                        })
                    }
                }
                "google" -> {
                    val gCfg = NovaWidgetEffectsEngine.getGoogleWidgetConfig(this)
                    actRow.addView(makeChip("Edit Logo & BG", "#EF4444") { showGoogleWidgetEditorDialog() })
                    if (gCfg.bgPhotoUri.isNotBlank()) {
                        actRow.addView(makeChip("Clear BG", "#FCA5A5") {
                            NovaWidgetEffectsEngine.saveGoogleWidgetConfig(this@MainActivity, gCfg.copy(bgPhotoUri = ""))
                            widgetPreviewCache.evictAll(); refreshWidgetsAsync(force = true); renderWidgetStudioCards()
                            Toast.makeText(this@MainActivity, "Google BG cleared!", Toast.LENGTH_SHORT).show()
                        })
                    }
                }
                "charge" -> {
                    actRow.addView(makeChip("3-Mode Charge", "#FACC15") { showChargeModeEditorDialog() })
                }
                "music_style" -> {
                    actRow.addView(makeChip("Deck Style", "#F472B6") { showMusicDeckStyleDialog() })
                }
                "routine" -> {
                    val m = NovaWidgetEffectsEngine.getWidgetMeta(this, "wid_routine_list")
                    actRow.addView(makeChip("Edit Routine", "#34D399") { showRoutineEditorDialog() })
                    if (m.bgPhotoUri.isNotBlank()) {
                        actRow.addView(makeChip("Clear BG", "#FCA5A5") {
                            NovaWidgetEffectsEngine.saveWidgetMeta(this@MainActivity, "wid_routine_list", m.copy(bgPhotoUri = ""))
                            widgetPreviewCache.evictAll(); refreshWidgetsAsync(force = true); renderWidgetStudioCards()
                            Toast.makeText(this@MainActivity, "BG removed!", Toast.LENGTH_SHORT).show()
                        })
                    }
                }
                "id_card" -> {
                    val hasP = NovaPremiumWidgetsHub.getWidgetPhotoUri(this, item.id).isNotBlank()
                    actRow.addView(makeChip("Edit ID", "#EF4444") {
                        if (!requireWidgetCustomization("Custom ID Card Editor")) return@makeChip
                        NovaPremiumWidgetsHub.showCustomIdEditorDialog(this@MainActivity) {
                            widgetPreviewCache.evictAll(); refreshWidgetsAsync(force = true); renderWidgetStudioCards()
                        }
                    })
                    actRow.addView(makeChip(if (hasP) "BG Photo" else "+ BG", "#FDE047") {
                        if (!requireBasicCustomMedia("Custom ID BG Photo")) return@makeChip
                        pendingPremiumWidgetPhotoKey = item.id
                        premiumWidgetPhotoPicker.launch(arrayOf("image/*"))
                    })
                    if (hasP) {
                        actRow.addView(makeChip("Clear BG", "#FCA5A5") {
                            NovaPremiumWidgetsHub.setWidgetPhotoUri(this@MainActivity, item.id, "")
                            widgetPreviewCache.evictAll(); refreshWidgetsAsync(force = true); renderWidgetStudioCards()
                            Toast.makeText(this@MainActivity, "BG removed!", Toast.LENGTH_SHORT).show()
                        })
                    }
                }
                "meta_bg_text" -> {
                    val m = NovaWidgetEffectsEngine.getWidgetMeta(this, item.id)
                    actRow.addView(makeChip("Edit BG & Label", "#FDE047") {
                        showMetaBgTextEditorDialog(item.id, item.title, showTextField = true, textHint = "Top-Right Label (e.g. TODAY)")
                    })
                    if (m.bgPhotoUri.isNotBlank()) {
                        actRow.addView(makeChip("Clear BG", "#FCA5A5") {
                            NovaWidgetEffectsEngine.saveWidgetMeta(this@MainActivity, item.id, m.copy(bgPhotoUri = ""))
                            widgetPreviewCache.evictAll(); refreshWidgetsAsync(force = true); renderWidgetStudioCards()
                            Toast.makeText(this@MainActivity, "BG removed!", Toast.LENGTH_SHORT).show()
                        })
                    }
                }
                "meta_bg" -> {
                    val m = NovaWidgetEffectsEngine.getWidgetMeta(this, item.id)
                    actRow.addView(makeChip("Custom BG", "#FDE047") {
                        showMetaBgTextEditorDialog(item.id, item.title, showTextField = false)
                    })
                    if (m.bgPhotoUri.isNotBlank()) {
                        actRow.addView(makeChip("Clear BG", "#FCA5A5") {
                            NovaWidgetEffectsEngine.saveWidgetMeta(this@MainActivity, item.id, m.copy(bgPhotoUri = ""))
                            widgetPreviewCache.evictAll(); refreshWidgetsAsync(force = true); renderWidgetStudioCards()
                            Toast.makeText(this@MainActivity, "BG removed!", Toast.LENGTH_SHORT).show()
                        })
                    }
                }
                "prem_folder" -> {
                    val cnt = NovaPremiumWidgetsHub.getFolderPhotoUris(this).size
                    actRow.addView(makeChip(if (cnt > 0) "Folder ($cnt)" else "+ Add Photos", "#FDE047") {
                        if (!requireBasicCustomMedia("3D Photo Prism Gallery")) return@makeChip
                        pendingPremiumWidgetPhotoKey = item.id
                        premiumWidgetPhotoPicker.launch(arrayOf("image/*"))
                    })
                    if (cnt > 0) {
                        actRow.addView(makeChip("Clear", "#FCA5A5") {
                            NovaPremiumWidgetsHub.setFolderPhotoUris(this@MainActivity, emptyList())
                            widgetPreviewCache.evictAll(); refreshWidgetsAsync(force = true); renderWidgetStudioCards()
                            Toast.makeText(this@MainActivity, "Folder photos cleared!", Toast.LENGTH_SHORT).show()
                        })
                    }
                }
                "prem_photo", "prem_photo_text" -> {
                    val hasP = NovaPremiumWidgetsHub.getWidgetPhotoUri(this, item.id).isNotBlank()
                    actRow.addView(makeChip(if (hasP) "Change BG" else "+ BG Photo", "#FDE047") {
                        if (!requireBasicCustomMedia("Custom Widget BG Photo")) return@makeChip
                        pendingPremiumWidgetPhotoKey = item.id
                        premiumWidgetPhotoPicker.launch(arrayOf("image/*"))
                    })
                    if (hasP) {
                        actRow.addView(makeChip("Clear BG", "#FCA5A5") {
                            NovaPremiumWidgetsHub.setWidgetPhotoUri(this@MainActivity, item.id, "")
                            widgetPreviewCache.evictAll(); refreshWidgetsAsync(force = true); renderWidgetStudioCards()
                            Toast.makeText(this@MainActivity, "BG photo removed!", Toast.LENGTH_SHORT).show()
                        })
                    }
                    if (item.editKind == "prem_photo_text") {
                        actRow.addView(makeChip("Edit Text", "#C084FC") {
                            if (!requireWidgetCustomization("Edit ${item.title} Text")) return@makeChip
                            val et = EditText(this@MainActivity).apply {
                                hint = if (item.id == "wid_quote_photo") "Custom quote (blank = auto)" else "Tagline (e.g. DREAM / ACHIEVE)"
                                setText(NovaPremiumWidgetsHub.getCustomText(this@MainActivity, item.id, ""))
                            }
                            AlertDialog.Builder(this@MainActivity)
                                .setTitle("Edit ${item.title}")
                                .setView(et)
                                .setPositiveButton("Save") { _, _ ->
                                    NovaPremiumWidgetsHub.setCustomText(this@MainActivity, item.id, et.text.toString())
                                    widgetPreviewCache.evictAll(); renderWidgetStudioCards()
                                    Toast.makeText(this@MainActivity, "Updated!", Toast.LENGTH_SHORT).show()
                                }
                                .setNegativeButton("Cancel", null)
                                .show()
                        })
                    }
                }
                "classic_notes" -> {
                    val m = NovaWidgetEffectsEngine.getWidgetMeta(this, "wid_quick_notes")
                    actRow.addView(makeChip("Edit Note", "#C084FC") {
                        if (!requireWidgetCustomization("Sticky Note Text Editor")) return@makeChip
                        etQuickNote.requestFocus()
                    })
                    actRow.addView(makeChip("Custom BG", "#FDE047") {
                        showMetaBgTextEditorDialog("wid_quick_notes", "Cyber Sticky Notes", showTextField = false)
                    })
                    if (m.bgPhotoUri.isNotBlank()) {
                        actRow.addView(makeChip("Clear BG", "#FCA5A5") {
                            NovaWidgetEffectsEngine.saveWidgetMeta(this@MainActivity, "wid_quick_notes", m.copy(bgPhotoUri = ""))
                            widgetPreviewCache.evictAll(); refreshWidgetsAsync(force = true); renderWidgetStudioCards()
                            Toast.makeText(this@MainActivity, "BG removed!", Toast.LENGTH_SHORT).show()
                        })
                    }
                }
                "classic_sig" -> {
                    actRow.addView(makeChip("Edit Name", "#FDE047") {
                        if (!requireWidgetCustomization("VIP Signature Name Editor")) return@makeChip
                        etSigName.requestFocus()
                    })
                }
                "classic_photo" -> {
                    val hasP = !prefs.photoWidgetUri.isNullOrBlank()
                    actRow.addView(makeChip(if (hasP) "Change Photo" else "Pick Photo", "#FDE047") {
                        if (!requireWidgetCustomization("Neon Photo Frame Picker")) return@makeChip
                        pickingMode = "widget_photo"; mediaPicker.launch(arrayOf("image/*"))
                    })
                    if (hasP) {
                        actRow.addView(makeChip("Clear Photo", "#FCA5A5") {
                            prefs.photoWidgetUri = null
                            widgetPreviewCache.evictAll(); refreshWidgetsAsync(force = true); renderWidgetStudioCards()
                            Toast.makeText(this@MainActivity, "Photo cleared!", Toast.LENGTH_SHORT).show()
                        })
                    }
                }
            }

            card.addView(actRow)
            listBox.addView(card)
        }
    }

    private fun buildLivePinPreviewRemoteViews(providerClass: Class<*>): android.widget.RemoteViews? {
        return try {
            LiquidGlassWidgetPainter.syncWinterFlags(this)
            val rebornSpec = NovaRebornHub.ALL_REBORN_SPECS.firstOrNull { it.providerClass == providerClass }
            if (rebornSpec != null) {
                return NovaRebornHub.buildRebornPreviewRemoteViews(this, rebornSpec.id)
            }
            val omegaSpec = NovaOmegaMaxHub.ALL_OMEGA_SPECS.firstOrNull { it.providerClass == providerClass }
            if (omegaSpec != null) {
                return NovaOmegaMaxHub.buildOmegaPreviewRemoteViews(this, omegaSpec.id)
            }
            val premSpec = NovaPremiumWidgetsHub.ALL_SPECS.firstOrNull { it.providerClass == providerClass }
            if (premSpec != null) {
                return NovaPremiumWidgetsHub.buildLivePreviewRemoteViews(this, premSpec.id)
            }
            when (providerClass) {
                AnalogWatchWidgetProvider::class.java -> {
                    android.widget.RemoteViews(packageName, R.layout.widget_greetings).apply {
                        setImageViewBitmap(R.id.ivGreetingsBg, NovaPremiumWidgetsHub.renderNativeAnalogDialBitmap(this@MainActivity, 460, tourbillon = true))
                    }
                }
                GoogleSearchWidgetProvider::class.java -> {
                    android.widget.RemoteViews(packageName, R.layout.widget_greetings).apply {
                        setImageViewBitmap(R.id.ivGreetingsBg, GoogleSearchWidgetProvider.renderGoogleBarPreviewBitmap(this@MainActivity))
                    }
                }
                SquareWatchWidgetProvider::class.java -> {
                    android.widget.RemoteViews(packageName, R.layout.widget_square_watch).apply {
                        setImageViewBitmap(R.id.ivSquareWatchBg, LiquidGlassWidgetPainter.renderSquareWatchBg(prefs.themeStyle, 168, 168))
                        val w = prefs.getCachedWeather()
                        setTextViewText(R.id.tvSquareWatchMeta, if (w != null) "${w.tempC}°C  |  ${WeatherManager.describeCode(w.weatherCode)}" else "19°C  |  Clear Sky")
                        setImageViewBitmap(R.id.ivSquareWatchWeatherIcon, LiquidGlassWidgetPainter.renderPremiumWeatherIconBitmap(w?.weatherCode ?: 1, w?.isDay ?: true))
                    }
                }
                BoardCountdownWidgetProvider::class.java -> {
                    android.widget.RemoteViews(packageName, R.layout.widget_greetings).apply {
                        val bmp = LiquidGlassWidgetPainter.renderLiquidCountdownCard(
                            title = prefs.boardExamTitle,
                            targetDate = prefs.getFormattedExamDate(),
                            subLine = "NEXT PAPER  |  STAY LOCKED IN",
                            daysLeft = prefs.getDaysUntilExam(),
                            progressPct = prefs.getCountdownProgress(),
                            themeStyle = prefs.themeStyle,
                            wDp = 324, hDp = 104
                        )
                        setImageViewBitmap(R.id.ivGreetingsBg, bmp)
                    }
                }
                SignatureNameWidgetProvider::class.java -> {
                    android.widget.RemoteViews(packageName, R.layout.widget_greetings).apply {
                        val bmp = LiquidGlassWidgetPainter.renderLiquidSignatureBanner(
                            this@MainActivity, prefs.signatureName, prefs.signatureTagline, prefs.themeStyle
                        )
                        setImageViewBitmap(R.id.ivGreetingsBg, bmp)
                    }
                }
                ClockWeatherWidgetProvider::class.java -> {
                    android.widget.RemoteViews(packageName, R.layout.widget_clock_weather).apply {
                        setImageViewBitmap(R.id.ivClockRingBg, LiquidGlassWidgetPainter.renderLiquidClockRing(prefs.themeStyle))
                        setImageViewBitmap(R.id.ivWeatherPanelBg, LiquidGlassWidgetPainter.renderClockWeatherPanelBg(prefs.themeStyle))
                        setImageViewBitmap(R.id.ivStarPillBg, LiquidGlassWidgetPainter.renderLiquidVerticalStarPill(prefs.themeStyle))
                        val w = prefs.getCachedWeather()
                        setTextViewText(R.id.tvWidgetTemp, if (w != null) "${w.tempC}°C" else "19°C")
                        setTextViewText(R.id.tvWidgetCity, if (w != null) WeatherManager.describeCode(w.weatherCode) else "Clear Sky")
                        setImageViewBitmap(R.id.ivWidgetWeatherIcon, LiquidGlassWidgetPainter.renderPremiumWeatherIconBitmap(w?.weatherCode ?: 1, w?.isDay ?: true))
                    }
                }
                MusicBarWidgetProvider::class.java -> {
                    val deckStyle = NovaWidgetEffectsEngine.getMusicDeckStyle(this)
                    android.widget.RemoteViews(packageName, R.layout.widget_music_bar).apply {
                        setImageViewBitmap(R.id.ivMusicBarBg, LiquidGlassWidgetPainter.renderLiquidMusicBarBg(prefs.themeStyle, 324, false, deckStyle))
                        setImageViewBitmap(R.id.ivMusicArt, LiquidGlassWidgetPainter.renderMusicAlbumArt(null, prefs.themeStyle, false, deckStyle))
                        setImageViewBitmap(R.id.btnMusicPrev, LiquidGlassWidgetPainter.renderMusicControlButton("prev", prefs.themeStyle, false))
                        setImageViewBitmap(R.id.btnMusicPlayPause, LiquidGlassWidgetPainter.renderMusicControlButton("play_pause", prefs.themeStyle, false))
                        setImageViewBitmap(R.id.btnMusicNext, LiquidGlassWidgetPainter.renderMusicControlButton("next", prefs.themeStyle, false))
                    }
                }
                QuickNotesWidgetProvider::class.java -> {
                    android.widget.RemoteViews(packageName, R.layout.widget_quick_notes).apply {
                        setImageViewBitmap(R.id.ivNotesBg, LiquidGlassWidgetPainter.renderLiquidNotesBg(prefs.themeStyle))
                        setTextViewText(R.id.tvNotesBody, prefs.quickNoteText.ifBlank { "Tap to write a note..." })
                    }
                }
                StudyFocusWidgetProvider::class.java -> {
                    android.widget.RemoteViews(packageName, R.layout.widget_study_focus).apply {
                        setImageViewBitmap(R.id.ivFocusBg, LiquidGlassWidgetPainter.renderFocusHudBg(prefs.themeStyle, 30))
                    }
                }
                SocialVibesWidgetProvider::class.java -> {
                    android.widget.RemoteViews(packageName, R.layout.widget_social_vibes).apply {
                        setImageViewBitmap(R.id.ivSocialBg, LiquidGlassWidgetPainter.renderFrostedCardBg(540, 540, prefs.themeStyle, 62f))
                    }
                }
                PhotoFrameWidgetProvider::class.java -> {
                    android.widget.RemoteViews(packageName, R.layout.widget_photo_frame).apply {
                        setImageViewBitmap(R.id.ivPhotoFrameBg, LiquidGlassWidgetPainter.renderFrostedCardBg(540, 540, prefs.themeStyle, 62f))
                    }
                }
                else -> null
            }
        } catch (_: Throwable) {
            null
        }
    }

    private fun pinWidgetToHomeScreen(providerClass: Class<*>, widgetName: String, widgetId: String = "") {
        // ALL 36 widgets & unlimited home screen slots are 100% FREE & UNLOCKED!
        NovaPremiumSystem.invalidateWidgetCountCache()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val mgr = AppWidgetManager.getInstance(this)
            if (mgr.isRequestPinAppWidgetSupported) {
                val provider = ComponentName(this, providerClass)
                widgetRenderExecutor.execute {
                    val rv = try { buildLivePinPreviewRemoteViews(providerClass) } catch (_: Throwable) { null }
                    runOnUiThread {
                        if (isFinishing || isDestroyed) return@runOnUiThread
                        val extras = Bundle().apply {
                            rv?.let { putParcelable(AppWidgetManager.EXTRA_APPWIDGET_PREVIEW, it) }
                        }
                        val success = try { mgr.requestPinAppWidget(provider, extras, null) } catch (_: Throwable) { false }
                        if (success) {
                            Toast.makeText(this, "Adding $widgetName to Home Screen...", Toast.LENGTH_SHORT).show()
                        } else {
                            AlertDialog.Builder(this)
                                .setTitle("Add Widget Manually")
                                .setMessage("Long-press Home Screen -> Widgets -> NovaPulse -> drag \"$widgetName\".")
                                .setPositiveButton("Got It", null)
                                .show()
                        }
                    }
                }
                return
            }
        }
        AlertDialog.Builder(this)
            .setTitle("Add Widget Manually")
            .setMessage(
                "Your launcher blocked direct pinning.\n\n" +
                    "1. Long-press an empty space on your Home Screen.\n" +
                    "2. Tap Widgets -> NovaPulse.\n" +
                    "3. Drag \"$widgetName\" onto your Home Screen."
            )
            .setPositiveButton("Got It", null)
            .show()
    }

    // ================= NAVIGATION & SIDEBAR =================

    private fun setupNavigationAndSidebar() {
        findViewById<View>(R.id.navHome)?.setOnClickListener { switchTab(0) }
        findViewById<View>(R.id.navWidgets)?.setOnClickListener { switchTab(1) }
        findViewById<View>(R.id.navMusic)?.setOnClickListener { switchTab(2) }
        findViewById<View>(R.id.navStudy)?.setOnClickListener { switchTab(3) }
        findViewById<View>(R.id.navSettings)?.setOnClickListener { switchTab(5) }

        findViewById<View>(R.id.btnOpenSidebar)?.setOnClickListener { openSidebar() }
        sidebarBackdrop.setOnClickListener { closeSidebar() }
        sidebarPanel.setOnClickListener { }

        btnSideSwitchMode.setOnClickListener {
            val nextMode = if (prefs.appMode == PrefsManager.MODE_MEDICAL) PrefsManager.MODE_BOARD else PrefsManager.MODE_MEDICAL
            applyAppMode(nextMode)
            closeSidebar()
        }

        findViewById<View>(R.id.btnSideOpenPdf)?.setOnClickListener {
            closeSidebar()
            pdfLibraryPicker.launch(arrayOf("application/pdf"))
        }

        findViewById<View>(R.id.btnModeExam)?.setOnClickListener {
            prefs.showAnime = false
            prefs.keepScreenAwake = true
            prefs.smartGlowEnabled = true
            prefs.nightShieldEnabled = false
            prefs.ghostModeEnabled = false
            notifyOverlayRefresh()
            syncUiState()
            closeSidebar()
            Toast.makeText(this, "Exam Focus preset applied", Toast.LENGTH_SHORT).show()
        }

        findViewById<View>(R.id.btnModeNight)?.setOnClickListener {
            prefs.nightShieldEnabled = true
            prefs.ghostModeEnabled = true
            prefs.keepScreenAwake = true
            notifyOverlayRefresh()
            syncUiState()
            closeSidebar()
            Toast.makeText(this, "Night Reading preset applied", Toast.LENGTH_SHORT).show()
        }

        findViewById<View>(R.id.btnModeMusic)?.setOnClickListener {
            prefs.showAnime = true
            prefs.smartGlowEnabled = true
            prefs.nightShieldEnabled = false
            prefs.ghostModeEnabled = false
            notifyOverlayRefresh()
            syncUiState()
            closeSidebar()
            Toast.makeText(this, "Music Chill preset applied", Toast.LENGTH_SHORT).show()
        }

        findViewById<View>(R.id.btnSideWeather)?.setOnClickListener {
            closeSidebar()
            showDetailedWeatherDialog()
        }
        findViewById<View>(R.id.btnSideTerms)?.setOnClickListener {
            closeSidebar()
            showTermsDialog(mandatory = false)
        }
        findViewById<View>(R.id.btnSideAbout)?.setOnClickListener {
            closeSidebar()
            showAboutDeveloperDialog()
        }
    }

    private fun ensurePyqTabBuilt() {
        if (pyqTabBuilt) return
        val rootFrame = fullPlayerOverlay.parent as? FrameLayout ?: return
        val tabContainer = tabWidgets.parent as? ViewGroup ?: return
        pyqTabBuilt = true
        val makeBack: (() -> Unit) -> View = { onBack -> makeCircleVectorBtn("back", Color.WHITE, onBack) }
        val (pyqScroll, readerOv, refreshFn) = NovaPyqHub.buildPyqTabAndReader(
            activity = this,
            rootFrame = rootFrame,
            insertReaderBefore = fullPlayerOverlay,
            makeBackBtn = makeBack
        )
        tabPyq = pyqScroll
        pyqReaderOverlay = readerOv
        refreshPyqFn = refreshFn
        (pyqScroll.getChildAt(0) as? LinearLayout)?.let { pyqInner ->
            if (pyqInner.findViewWithTag<View>("news_slot_PYQ") == null) {
                val (pyqNewsView, pyqNewsRefresh) = NovaCloudHub.buildInlineNewsSlotView(this, "PYQ") { url -> openNewsAdLink(url) }
                newsSlotRefreshers.add(pyqNewsRefresh)
                pyqInner.addView(pyqNewsView, minOf(2, pyqInner.childCount))
            }
        }
        (pyqScroll.getChildAt(0))?.let { inner ->
            inner.setPadding(inner.paddingLeft, dp(78) + cachedStatusBarTop, inner.paddingRight, dp(112))
        }
        if (pyqScroll.parent == null) {
            tabContainer.addView(
                pyqScroll,
                ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
            )
        }
    }

    private fun ensureStudyPdfUiBuilt() {
        if (studyPdfUiBuilt) return
        studyPdfUiBuilt = true
        buildPdfLibraryStudyUi()
        if (cachedStatusBarTop > 0) {
            pdfRootLinear?.let { pr ->
                pr.setPadding(pr.paddingLeft, dp(14) + cachedStatusBarTop, pr.paddingRight, pr.paddingBottom)
            }
        }
    }

    private fun ensureWidgetGalleryBuilt() {
        if (widgetGalleryBuilt) return
        widgetGalleryBuilt = true
        buildWidgetGallery()
    }

    private fun ensureSettingsEnhancedBuilt() {
        if (settingsEnhancedBuilt) return
        settingsEnhancedBuilt = true
        rebuildPremiumSettingsUi()
        syncCloudAuthUiState()
        syncUiState()
    }

    /**
     * Flagship Soft Pastel Frosted-Glass Settings Studio:
     * - Proper top/bottom safe clearance under floating glass header & dock (zero clipping!)
     * - Compact Digital Account Card + Unified Quick Toggles Card (Only Music Mode, Medical/Board Mode, Auto-Boot, Keep Awake)
     * - Smooth Expand / Collapse Accordion Glass Cards with rotating chevrons & live status badges (zero vertical clutter!)
     */
    private fun rebuildPremiumSettingsUi() {
        val settingsScroll = tabSettings as? ViewGroup ?: return
        val settingsInner = (settingsScroll.getChildAt(0) as? LinearLayout) ?: return

        // Safely detach all bound XML views so nothing crashes & zero duplicate rows survive!
        val detachViews = listOf<View>(
            tvPermStatus, switchAutoBoot, etManualCity, ivSettingsDevPhoto,
            etDevName, etDevHandle, etDevBio, tvFooterWatermark
        )
        for (v in detachViews) {
            (v.parent as? ViewGroup)?.removeView(v)
        }
        settingsInner.removeAllViews()
        settingsInner.orientation = LinearLayout.VERTICAL
        settingsInner.clipToPadding = false
        val safeTop = dp(80) + cachedStatusBarTop
        settingsInner.setPadding(dp(14), safeTop, dp(14), dp(118))

        val pastelSky = "#BAE6FD"
        val pastelMint = "#A7F3D0"
        val pastelLav = "#DDD6FE"
        val pastelPeach = "#FDE68A"
        val pastelRose = "#FBCFE8"
        val subCol = Color.parseColor("#8B95AC")

        fun stylePastelSwitch(sw: SwitchCompat, activeHex: String) {
            val activeCol = Color.parseColor(activeHex)
            val trackStates = arrayOf(intArrayOf(android.R.attr.state_checked), intArrayOf())
            val trackColors = intArrayOf(
                Color.argb(115, Color.red(activeCol), Color.green(activeCol), Color.blue(activeCol)),
                Color.parseColor("#2AFFFFFF")
            )
            val thumbColors = intArrayOf(activeCol, Color.parseColor("#CBD5E1"))
            sw.trackTintList = ColorStateList(trackStates, trackColors)
            sw.thumbTintList = ColorStateList(trackStates, thumbColors)
        }

        fun makeSectionLabel(txt: String): TextView {
            return TextView(this).apply {
                text = txt
                setTextColor(Color.parseColor("#7E889F"))
                textSize = 9.6f
                setTypeface(null, Typeface.BOLD)
                letterSpacing = 0.14f
                setPadding(dp(4), dp(6), 0, dp(7))
            }
        }

        fun makePastelInput(et: EditText, hintTxt: String) {
            et.hint = hintTxt
            et.setHintTextColor(Color.parseColor("#64748B"))
            et.setTextColor(Color.WHITE)
            et.textSize = 12.8f
            et.background = GradientDrawable().apply {
                cornerRadius = dp(15).toFloat()
                setColor(Color.parseColor("#18FFFFFF"))
                setStroke(dp(1), Color.parseColor("#28BAE6FD"))
            }
            et.setPadding(dp(14), dp(10), dp(14), dp(10))
            et.layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(8) }
        }

        fun makePastelPillBtn(
            label: String,
            bgHex: String = "#1DFFFFFF",
            strokeHex: String = "#2AFFFFFF",
            textHex: String = "#FFFFFF",
            weight: Float = 1f,
            onClick: () -> Unit
        ): TextView {
            val tv = TextView(this).apply {
                text = label
                setTextColor(Color.parseColor(textHex))
                textSize = 11.8f
                setTypeface(null, Typeface.BOLD)
                gravity = Gravity.CENTER
                includeFontPadding = false
                background = GradientDrawable().apply {
                    cornerRadius = dp(15).toFloat()
                    setColor(Color.parseColor(bgHex))
                    if (strokeHex.isNotEmpty()) setStroke(dp(1), Color.parseColor(strokeHex))
                }
                setPadding(dp(10), dp(10), dp(10), dp(10))
                layoutParams = if (weight > 0f) {
                    LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, weight)
                } else {
                    LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
                }
                setOnClickListener { onClick() }
            }
            applyTactileSpring(tv, 0.95f)
            return tv
        }

        fun makeAccordionCard(
            title: String,
            subtitle: String,
            iconKind: String,
            accentHex: String,
            badgeText: String = "",
            defaultExpanded: Boolean = false
        ): Triple<LinearLayout, LinearLayout, TextView> {
            val acc = Color.parseColor(accentHex)
            val card = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                background = makeBentoGlassBg(20, "#24FFFFFF", "#12FFFFFF")
                elevation = dp(3).toFloat()
                setPadding(dp(14), dp(12), dp(13), dp(12))
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { bottomMargin = dp(10) }
            }

            val header = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            }
            val iconBox = FrameLayout(this).apply {
                layoutParams = LinearLayout.LayoutParams(dp(36), dp(36)).apply { marginEnd = dp(11) }
                background = GradientDrawable().apply {
                    cornerRadius = dp(11).toFloat()
                    setColor(Color.argb(34, Color.red(acc), Color.green(acc), Color.blue(acc)))
                    setStroke(dp(1), Color.argb(72, Color.red(acc), Color.green(acc), Color.blue(acc)))
                }
                addView(ImageView(this@MainActivity).apply {
                    layoutParams = FrameLayout.LayoutParams(dp(17), dp(17), Gravity.CENTER)
                    setImageDrawable(VectorGlyphDrawable(iconKind, acc, 2.0f))
                })
            }
            val tCol = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp(6) }
            }
            tCol.addView(TextView(this).apply {
                text = title
                setTextColor(Color.WHITE)
                textSize = 14f
                setTypeface(null, Typeface.BOLD)
                maxLines = 1
                ellipsize = TextUtils.TruncateAt.END
            })
            tCol.addView(TextView(this).apply {
                text = subtitle
                setTextColor(subCol)
                textSize = 10.2f
                maxLines = 1
                ellipsize = TextUtils.TruncateAt.END
            })

            val badgePill = TextView(this).apply {
                text = badgeText
                visibility = if (badgeText.isNotBlank()) View.VISIBLE else View.GONE
                setTextColor(acc)
                textSize = 9.5f
                setTypeface(null, Typeface.BOLD)
                background = GradientDrawable().apply {
                    cornerRadius = dp(10).toFloat()
                    setColor(Color.argb(32, Color.red(acc), Color.green(acc), Color.blue(acc)))
                }
                setPadding(dp(8), dp(4), dp(8), dp(4))
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                    marginEnd = dp(7)
                }
            }

            val chevWrap = FrameLayout(this).apply {
                layoutParams = LinearLayout.LayoutParams(dp(28), dp(28))
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(Color.parseColor("#16FFFFFF"))
                }
            }
            val chevIcon = ImageView(this).apply {
                layoutParams = FrameLayout.LayoutParams(dp(14), dp(14), Gravity.CENTER)
                setImageDrawable(VectorGlyphDrawable("chevron_down", Color.parseColor("#CBD5E1"), 2.2f))
                rotation = if (defaultExpanded) 180f else 0f
            }
            chevWrap.addView(chevIcon)

            header.addView(iconBox)
            header.addView(tCol)
            header.addView(badgePill)
            header.addView(chevWrap)

            val bodyWrap = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                visibility = if (defaultExpanded) View.VISIBLE else View.GONE
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            }
            bodyWrap.addView(View(this).apply {
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(1)).apply {
                    topMargin = dp(11)
                    bottomMargin = dp(11)
                }
                setBackgroundColor(Color.parseColor("#18FFFFFF"))
            })

            header.setOnClickListener {
                val expand = bodyWrap.visibility != View.VISIBLE
                header.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                NovaMotionEngine.toggleSmoothAccordion(bodyWrap, chevIcon, expand)
            }

            card.addView(header)
            card.addView(bodyWrap)
            return Triple(card, bodyWrap, badgePill)
        }

        fun makeToggleSubRow(
            title: String,
            subtitle: String,
            iconKind: String,
            accentHex: String,
            switchView: SwitchCompat
        ): LinearLayout {
            val acc = Color.parseColor(accentHex)
            stylePastelSwitch(switchView, accentHex)
            switchView.text = ""
            switchView.layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT)

            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(2), dp(9), dp(2), dp(9))
            }
            val iBox = FrameLayout(this).apply {
                layoutParams = LinearLayout.LayoutParams(dp(34), dp(34)).apply { marginEnd = dp(10) }
                background = GradientDrawable().apply {
                    cornerRadius = dp(10).toFloat()
                    setColor(Color.argb(34, Color.red(acc), Color.green(acc), Color.blue(acc)))
                }
                addView(ImageView(this@MainActivity).apply {
                    layoutParams = FrameLayout.LayoutParams(dp(16), dp(16), Gravity.CENTER)
                    setImageDrawable(VectorGlyphDrawable(iconKind, acc, 2.0f))
                })
            }
            val col = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp(8) }
            }
            col.addView(TextView(this).apply {
                text = title
                setTextColor(Color.WHITE)
                textSize = 13.2f
                setTypeface(null, Typeface.BOLD)
            })
            col.addView(TextView(this).apply {
                text = subtitle
                setTextColor(subCol)
                textSize = 10.2f
                setPadding(0, dp(2), 0, 0)
            })
            row.addView(iBox)
            row.addView(col)
            row.addView(switchView)
            return row
        }

        fun makeHairline() = View(this).apply {
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(1)).apply { marginStart = dp(44) }
            setBackgroundColor(Color.parseColor("#14FFFFFF"))
        }

        // ==================== 1. DIGITAL ACCOUNT HERO CARD (Matches Home & Sidebar!) ====================
        val memberIdCode = NovaFriendZone.getMyFriendCode(this)
        val accountCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = HeroCountdownGlassBgDrawable(dp(24).toFloat())
            elevation = dp(6).toFloat()
            setPadding(dp(15), dp(15), dp(15), dp(14))
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = dp(12)
            }
        }
        val accTop = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val avatarRing = FrameLayout(this).apply {
            layoutParams = LinearLayout.LayoutParams(dp(54), dp(54)).apply { marginEnd = dp(12) }
            background = GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                intArrayOf(Color.parseColor(pastelSky), Color.parseColor(pastelLav))
            ).apply { shape = GradientDrawable.OVAL }
            setPadding(dp(2), dp(2), dp(2), dp(2))
            setOnClickListener {
                pickingMode = "dev_photo"
                mediaPicker.launch(arrayOf("image/*"))
            }
        }
        applyTactileSpring(avatarRing, 0.92f)
        ivSettingsDevPhoto.layoutParams = FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT,
            FrameLayout.LayoutParams.MATCH_PARENT
        )
        avatarRing.addView(ivSettingsDevPhoto)

        val accInfoCol = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp(8) }
        }
        val tvAccSummary = TextView(this).apply {
            text = "Not signed in"
            setTextColor(Color.WHITE)
            textSize = 13.5f
            setTypeface(null, Typeface.BOLD)
            setLineSpacing(dp(2).toFloat(), 1.05f)
        }
        tvSettingsAccountSummary = tvAccSummary
        accInfoCol.addView(tvAccSummary)
        val accIdRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                topMargin = dp(6)
            }
        }
        accIdRow.addView(makeAnimatedIdCopyPill(memberIdCode, compact = true))
        accInfoCol.addView(accIdRow)

        val tvRole = TextView(this).apply {
            text = "MEMBER"
            setTextColor(Color.parseColor(pastelSky))
            textSize = 9.5f
            setTypeface(null, Typeface.BOLD)
            letterSpacing = 0.08f
            background = GradientDrawable().apply {
                cornerRadius = dp(10).toFloat()
                setColor(Color.parseColor("#24BAE6FD"))
                setStroke(dp(1), Color.parseColor("#55BAE6FD"))
            }
            setPadding(dp(9), dp(4), dp(9), dp(4))
        }
        tvSettingsAccountRole = tvRole

        accTop.addView(avatarRing)
        accTop.addView(accInfoCol)
        accTop.addView(tvRole)
        accountCard.addView(accTop)

        val accBtnRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                topMargin = dp(13)
            }
        }
        accBtnRow.addView(makePastelPillBtn("Help Guide", "#1DFFFFFF", "#2AFFFFFF", "#E0F2FE") {
            openHelpSection()
        }.apply { (layoutParams as LinearLayout.LayoutParams).marginEnd = dp(7) })
        accBtnRow.addView(makePastelPillBtn("Updates", "#20FDE68A", "#44FDE68A", "#FDE68A") {
            NovaCloudHub.checkForAppUpdate(this@MainActivity, silentOnLatest = false)
        }.apply { (layoutParams as LinearLayout.LayoutParams).marginEnd = dp(7) })
        accBtnRow.addView(makePastelPillBtn("Log Out", "#24FDA4AF", "#48FDA4AF", "#FDA4AF") {
            NovaCloudHub.signOut(this@MainActivity) {
                syncCloudAuthUiState()
                renderDeveloperProfile()
                refreshWidgetsAsync(force = true)
                loginOverlay?.visibility = View.VISIBLE
                Toast.makeText(this@MainActivity, "Signed out", Toast.LENGTH_SHORT).show()
            }
        })
        accountCard.addView(accBtnRow)
        settingsInner.addView(accountCard)

        // ==================== 2. QUICK MODE TOGGLES (Only Music Mode + Study Mode + Auto-Boot + Keep Awake) ====================
        settingsInner.addView(makeSectionLabel("QUICK CONTROLS"))
        val togglesCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = makeBentoGlassBg(22, "#30A7F3D0", "#14A7F3D0")
            elevation = dp(4).toFloat()
            setPadding(dp(13), dp(6), dp(12), dp(6))
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = dp(12)
            }
        }

        // Toggle A: Sirf Music App Chalao (Only Music Mode — Live-Synced with NovaMusic!)
        val swOnlyMusic = SwitchCompat(this).apply {
            isChecked = isOnlyMusicModeEnabled()
            setOnCheckedChangeListener { _, checked ->
                if (syncingSettingsSwitches) return@setOnCheckedChangeListener
                setOnlyMusicModeEnabled(checked)
            }
        }
        swSettingsOnlyMusicRef = swOnlyMusic
        togglesCard.addView(
            makeToggleSubRow(
                title = "Sirf Music App Chalao",
                subtitle = "Only NovaMusic • Widgets, Weather & Exam Alerts OFF (0% Lag)",
                iconKind = "music",
                accentHex = pastelMint,
                switchView = swOnlyMusic
            )
        )
        togglesCard.addView(makeHairline())

        // Toggle B: Medical / B.Sc. Mode Switch
        val swMedicalMode = SwitchCompat(this).apply {
            isChecked = isMedicalMode()
            setOnCheckedChangeListener { _, checked ->
                if (syncingSettingsSwitches) return@setOnCheckedChangeListener
                applyAppMode(if (checked) PrefsManager.MODE_MEDICAL else PrefsManager.MODE_BOARD)
            }
        }
        swSettingsMedicalRef = swMedicalMode
        togglesCard.addView(
            makeToggleSubRow(
                title = "Medical / B.Sc. Study Mode",
                subtitle = "OFF: UP Board Class 12  •  ON: Medical / B.Sc. Formula Hub",
                iconKind = "grad_cap",
                accentHex = pastelLav,
                switchView = swMedicalMode
            )
        )
        togglesCard.addView(makeHairline())

        // Toggle C: Auto-Restart Pill After Reboot (Fresh compact SwitchCompat matching all 4 toggles identically!)
        val swAutoBootClean = SwitchCompat(this).apply {
            isChecked = prefs.autoStartOnBoot
            setOnCheckedChangeListener { _, checked ->
                if (syncingSettingsSwitches) return@setOnCheckedChangeListener
                prefs.autoStartOnBoot = checked
                switchAutoBoot.isChecked = checked
            }
        }
        swSettingsAutoBootRef = swAutoBootClean
        togglesCard.addView(
            makeToggleSubRow(
                title = "Auto-Restart Floating Pill",
                subtitle = "Keep floating pill alive automatically after phone reboot",
                iconKind = "floating_pill",
                accentHex = pastelSky,
                switchView = swAutoBootClean
            )
        )
        togglesCard.addView(makeHairline())

        // Toggle D: Keep Screen Always ON while studying
        val swQuickAwake = SwitchCompat(this).apply {
            isChecked = prefs.keepScreenAwake
            setOnCheckedChangeListener { _, checked ->
                if (syncingSettingsSwitches) return@setOnCheckedChangeListener
                prefs.keepScreenAwake = checked
                switchKeepAwake.isChecked = checked
                notifyOverlayRefresh()
            }
        }
        swSettingsKeepAwakeRef = swQuickAwake
        togglesCard.addView(
            makeToggleSubRow(
                title = "Keep Screen Always ON",
                subtitle = "Prevent auto screen-sleep during long study & PDF sessions",
                iconKind = "sparkle",
                accentHex = pastelPeach,
                switchView = swQuickAwake
            )
        )
        settingsInner.addView(togglesCard)

        // ==================== 3. EXPANDABLE ACCORDION SECTIONS ====================
        settingsInner.addView(makeSectionLabel("CUSTOMIZE & STUDY"))

        // --- Accordion 1: Personalize Name & Profile ---
        val (profAccCard, profBody, profBadge) = makeAccordionCard(
            title = "Personalize Name & Profile",
            subtitle = "Custom display name, handle & bio for widgets",
            iconKind = "sparkle",
            accentHex = pastelPeach,
            badgeText = prefs.devHandle.ifBlank { "Edit" }
        )
        makePastelInput(etDevName, "Custom Name (leave blank for Gmail name)")
        makePastelInput(etDevHandle, "Handle (e.g. @Dark_eio)")
        makePastelInput(etDevBio, "Short Bio / Motivation")
        profBody.addView(etDevName)
        profBody.addView(etDevHandle)
        profBody.addView(etDevBio)
        val profBtnRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(2) }
        }
        profBtnRow.addView(makePastelPillBtn("Save Profile", "#BAE6FD", "", "#090D16", weight = 1.3f) {
            val entered = etDevName.text.toString().trim()
            WidgetRefreshHelper.setCustomDisplayName(this@MainActivity, entered)
            prefs.devHandle = etDevHandle.text.toString().trim()
            prefs.devBio = etDevBio.text.toString().trim()
            profBadge.text = prefs.devHandle.ifBlank { "Saved" }
            renderDeveloperProfile()
            refreshWidgetsAsync(force = true)
            Toast.makeText(this@MainActivity, "Updated Name & Widgets!", Toast.LENGTH_SHORT).show()
        }.apply { (layoutParams as LinearLayout.LayoutParams).marginEnd = dp(8) })
        profBtnRow.addView(makePastelPillBtn("Use Gmail", "#1DFFFFFF", "#2AFFFFFF", "#E2E8F0", weight = 0.85f) {
            WidgetRefreshHelper.setCustomDisplayName(this@MainActivity, "")
            etDevName.setText("")
            renderDeveloperProfile()
            refreshWidgetsAsync(force = true)
            Toast.makeText(this@MainActivity, "Switched back to Gmail name!", Toast.LENGTH_SHORT).show()
        })
        profBody.addView(profBtnRow)
        settingsInner.addView(profAccCard)

        // --- Accordion 2: Exam Target & Study Apps ---
        val (studyAccCard, studyBody, _) = makeAccordionCard(
            title = "Exam Target & Study Apps",
            subtitle = "Board target date, daily goal & tracked apps",
            iconKind = "clock",
            accentHex = pastelSky,
            badgeText = "${prefs.getDaysUntilExam()}d • ${prefs.dailyGoalMinutes / 60}h"
        )
        val summaryTv = TextView(this).apply {
            text = "Board Mode • Target: ${prefs.getFormattedExamDate()} • Goal ${prefs.dailyGoalMinutes / 60}h"
            setTextColor(Color.parseColor("#CBD5E1"))
            textSize = 11.5f
            setPadding(dp(2), 0, dp(2), dp(10))
        }
        tvSettingsStudySummary = summaryTv
        studyBody.addView(summaryTv)

        val stRow1 = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        stRow1.addView(makePastelPillBtn("Edit Exam & Goal", "#22BAE6FD", "#48BAE6FD", "#E0F2FE") {
            showExamAndGoalConfigDialog()
        }.apply { (layoutParams as LinearLayout.LayoutParams).marginEnd = dp(8) })
        stRow1.addView(makePastelPillBtn("Study Apps (${prefs.trackedStudyPackages.size})", "#1DFFFFFF", "#2AFFFFFF", "#FFFFFF") {
            showStudyAppsPickerDialog()
        })
        studyBody.addView(stRow1)

        val stRow2 = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(8) }
        }
        stRow2.addView(makePastelPillBtn("+ Add Exam Alert", "#20DDD6FE", "#44DDD6FE", "#DDD6FE") {
            showAddExamSheetDialog()
        }.apply { (layoutParams as LinearLayout.LayoutParams).marginEnd = dp(8) })
        stRow2.addView(makePastelPillBtn("Open Formula Bank", "#20A7F3D0", "#44A7F3D0", "#A7F3D0") {
            showFormulaBankDialog()
        })
        studyBody.addView(stRow2)

        val btnTestBanner = makePastelPillBtn(
            "Test 24H Live Exam Notification",
            "#24FDE68A",
            "#55FDE68A",
            "#FDE68A",
            weight = 0f
        ) { triggerTestExamAlert() }.apply {
            tag = "settings_admin_test_notif_btn"
            visibility = if (NovaCloudHub.isCurrentUserAdmin()) View.VISIBLE else View.GONE
            (layoutParams as LinearLayout.LayoutParams).topMargin = dp(8)
        }
        studyBody.addView(btnTestBanner)
        settingsInner.addView(studyAccCard)

        // --- Accordion 3: 12th Formula Bank PDFs (Subject-Wise) ---
        val (formulaAccCard, formulaBody, formulaTotalBadge) = makeAccordionCard(
            title = "12th Formula Bank PDFs",
            subtitle = "Attach subject-wise formula PDFs for 1-tap lookup",
            iconKind = "pdf_doc",
            accentHex = pastelLav,
            badgeText = "0 PDFs"
        )
        val countTextMap = LinkedHashMap<String, TextView>()
        val subPastels = mapOf(
            "Physics" to pastelSky,
            "Chemistry" to pastelMint,
            "Maths" to pastelPeach,
            "Biology" to pastelRose,
            "Other" to pastelLav
        )
        formulaSubjects.forEachIndexed { idx, sub ->
            val accent = subPastels[sub] ?: pastelSky
            val accCol = Color.parseColor(accent)
            val sRow = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(2), dp(8), dp(2), dp(8))
            }
            val sCol = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp(8) }
            }
            sCol.addView(TextView(this).apply {
                text = sub; setTextColor(Color.WHITE); textSize = 13f; setTypeface(null, Typeface.BOLD)
            })
            val tvCnt = TextView(this).apply {
                text = "No PDF uploaded"; setTextColor(accCol); textSize = 10.2f
            }
            countTextMap[sub] = tvCnt
            sCol.addView(tvCnt)

            val btnOpenSub = TextView(this).apply {
                text = "Open"; setTextColor(Color.parseColor("#E2E8F0")); textSize = 10.8f; setTypeface(null, Typeface.BOLD)
                background = GradientDrawable().apply { cornerRadius = dp(12).toFloat(); setColor(Color.parseColor("#1DFFFFFF")) }
                setPadding(dp(11), dp(6), dp(11), dp(6))
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { marginEnd = dp(6) }
                setOnClickListener { showFormulaBankDialog(sub) }
            }
            val btnUpSub = TextView(this).apply {
                text = "+ PDF"; setTextColor(Color.parseColor("#090D16")); textSize = 10.8f; setTypeface(null, Typeface.BOLD)
                background = GradientDrawable().apply { cornerRadius = dp(12).toFloat(); setColor(accCol) }
                setPadding(dp(11), dp(6), dp(11), dp(6))
                setOnClickListener { launchFormulaPdfPickerFor(sub) }
            }
            applyTactileSpring(btnOpenSub, 0.92f); applyTactileSpring(btnUpSub, 0.92f)
            sRow.addView(sCol); sRow.addView(btnOpenSub); sRow.addView(btnUpSub)
            formulaBody.addView(sRow)
            if (idx < formulaSubjects.lastIndex) {
                formulaBody.addView(View(this).apply {
                    layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(1))
                    setBackgroundColor(Color.parseColor("#12FFFFFF"))
                })
            }
        }
        val fQuickRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(10) }
        }
        fQuickRow.addView(makePastelPillBtn("Open Bank", "#22DDD6FE", "#44DDD6FE", "#DDD6FE") { showFormulaBankDialog("All") }.apply {
            (layoutParams as LinearLayout.LayoutParams).marginEnd = dp(8)
        })
        fQuickRow.addView(makePastelPillBtn("Rough Scratchpad", "#22FDE68A", "#44FDE68A", "#FDE68A") { showScratchpadDialog() })
        formulaBody.addView(fQuickRow)

        refreshSettingsFormulaCountsFn = {
            val all = loadFormulaPdfs()
            formulaTotalBadge.text = "${all.size} PDF${if (all.size == 1) "" else "s"}"
            for ((sub, tv) in countTextMap) {
                val c = all.count { it.subject.equals(sub, ignoreCase = true) }
                tv.text = if (c == 0) "No PDF uploaded" else "$c PDF${if (c == 1) "" else "s"} ready"
            }
        }
        refreshSettingsFormulaCountsFn?.invoke()
        settingsInner.addView(formulaAccCard)

        settingsInner.addView(makeSectionLabel("SYSTEM & APPEARANCE"))

        // --- Accordion 4: Permissions & Anti-Kill Engine ---
        val (permAccCard, permBody, permHeaderBadge) = makeAccordionCard(
            title = "Permissions & Anti-Kill",
            subtitle = "Keep floating pill, widgets & alerts smooth",
            iconKind = "shield_admin",
            accentHex = pastelMint,
            badgeText = ""
        )
        // Put bound tvPermStatus right into the header slot so syncUiState() updates the collapsed pill live!
        val permHeaderRow = permHeaderBadge.parent as? LinearLayout
        if (permHeaderRow != null) {
            val bIdx = permHeaderRow.indexOfChild(permHeaderBadge)
            permHeaderRow.removeView(permHeaderBadge)
            tvPermStatus.apply {
                text = "7/7 Ready"
                textSize = 9.5f
                setTypeface(null, Typeface.BOLD)
                setTextColor(Color.parseColor(pastelMint))
                background = GradientDrawable().apply {
                    cornerRadius = dp(10).toFloat()
                    setColor(Color.parseColor("#22A7F3D0"))
                }
                setPadding(dp(8), dp(4), dp(8), dp(4))
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                    marginEnd = dp(7)
                }
            }
            permHeaderRow.addView(tvPermStatus, bIdx)
        }

        permStatusBadges.clear()
        val permSpecs: List<Pair<Triple<String, String, String>, () -> Unit>> = listOf(
            Triple("overlay", "Display Over Apps", "Floating pill, night shield & control drawer") to { openOverlayPermission() },
            Triple("usage", "Usage Access Tracker", "Auto-track study apps & Our Vibes widget") to { openUsageAccessSettings() },
            Triple("location", "GPS Weather Location", "Live local weather sync (Auto-IP fallback)") to { requestLocationPermission() },
            Triple("media", "Music Controls Sync", "Control external players from floating pill") to { openNotificationListenerPermission() },
            Triple("audio", "Phone Music Library", "Load local MP3 & audio files in NovaMusic") to { requestAudioPermission() },
            Triple("all_files", "All Device PDFs Access", "Auto-show every PDF on phone without adding") to { requestAllFilesPermission() },
            Triple("battery", "Anti-Kill Battery Mode", "Unrestricted background for pill & widgets") to { requestIgnoreBatteryOptimization() }
        )
        permSpecs.forEachIndexed { idx, (meta, onClickAction) ->
            val (key, title, subtitle) = meta
            val pRow = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(2), dp(8), dp(2), dp(8))
                setOnClickListener { onClickAction() }
            }
            val tCol = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp(8) }
            }
            tCol.addView(TextView(this).apply { text = title; setTextColor(Color.WHITE); textSize = 12.6f; setTypeface(null, Typeface.BOLD) })
            tCol.addView(TextView(this).apply { text = subtitle; setTextColor(subCol); textSize = 10f })
            val pillBadge = TextView(this).apply {
                text = "ENABLE"; textSize = 9.5f; setTypeface(null, Typeface.BOLD); gravity = Gravity.CENTER
                setPadding(dp(10), dp(5), dp(10), dp(5))
            }
            permStatusBadges[key] = pillBadge
            pRow.addView(tCol); pRow.addView(pillBadge)
            permBody.addView(pRow)
            if (idx < permSpecs.lastIndex) {
                permBody.addView(View(this).apply {
                    layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(1))
                    setBackgroundColor(Color.parseColor("#12FFFFFF"))
                })
            }
        }
        settingsInner.addView(permAccCard)

        // --- Accordion 5: Weather & Location ---
        val (weatherAccCard, weatherBody, weatherBadge) = makeAccordionCard(
            title = "Weather & Location",
            subtitle = "Auto GPS/IP sync or custom manual city",
            iconKind = "clock",
            accentHex = pastelSky,
            badgeText = prefs.manualCity.ifBlank { "Auto GPS" }
        )
        makePastelInput(etManualCity, "City Name (e.g. Lakhimpur Kheri)")
        weatherBody.addView(etManualCity)
        val wRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        wRow.addView(makePastelPillBtn("Save City", "#BAE6FD", "", "#090D16") {
            val city = etManualCity.text.toString().trim()
            prefs.manualCity = city
            weatherBadge.text = city.ifBlank { "Auto GPS" }
            if (city.isNotEmpty()) tvHomeCity.text = "Syncing $city..."
            fetchAndDisplayWeather(showErrorToast = city.isNotEmpty())
            notifyOverlayRefresh()
            refreshWidgetsAsync(force = true)
            Toast.makeText(
                this@MainActivity,
                if (city.isEmpty()) "Auto GPS/IP weather active" else "City set to $city",
                Toast.LENGTH_SHORT
            ).show()
        }.apply { (layoutParams as LinearLayout.LayoutParams).marginEnd = dp(6) })
        wRow.addView(makePastelPillBtn("Auto GPS/IP", "#1DFFFFFF", "#2AFFFFFF", "#FFFFFF") {
            etManualCity.setText("")
            prefs.manualCity = ""
            weatherBadge.text = "Auto GPS"
            fetchAndDisplayWeather()
            notifyOverlayRefresh()
            refreshWidgetsAsync(force = true)
        }.apply { (layoutParams as LinearLayout.LayoutParams).marginEnd = dp(6) })
        wRow.addView(makePastelPillBtn("Report", "#22FDE68A", "#44FDE68A", "#FDE68A") {
            showDetailedWeatherDialog()
        })
        weatherBody.addView(wRow)
        settingsInner.addView(weatherAccCard)

        // --- Accordion 6: App & Card Artwork ---
        val (artAccCard, artBody, _) = makeAccordionCard(
            title = "App & Card Artwork",
            subtitle = "Customize banners, covers & background photos",
            iconKind = "grid",
            accentHex = pastelRose,
            badgeText = "8 Slots"
        )
        val artPairs = listOf(
            ("App Wallpaper" to "app_bg") to ("Home Hero" to "hero_bg"),
            ("Weather Card" to "weather_bg") to ("Music Cover" to "music_cover_bg"),
            ("PDF Hero" to "pdf_hero_bg") to ("Liked Card" to "liked_card_bg"),
            ("Favourites Card" to "fav_card_bg") to ("Offline Card" to "offline_card_bg")
        )
        for ((left, right) in artPairs) {
            val aRow = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(8) }
            }
            aRow.addView(makePastelPillBtn(left.first, "#1AFFFFFF", "#26FFFFFF", "#E2E8F0") {
                pickingMode = left.second; mediaPicker.launch(arrayOf("image/*"))
            }.apply { (layoutParams as LinearLayout.LayoutParams).marginEnd = dp(8) })
            aRow.addView(makePastelPillBtn(right.first, "#1AFFFFFF", "#26FFFFFF", "#E2E8F0") {
                pickingMode = right.second; mediaPicker.launch(arrayOf("image/*"))
            })
            artBody.addView(aRow)
        }
        artBody.addView(makePastelPillBtn("Restore Default Artworks", "#24FDA4AF", "#48FDA4AF", "#FDA4AF", weight = 0f) {
            prefs.bgAppPhotoUri = null
            prefs.heroBannerPhotoUri = null
            prefs.weatherCardPhotoUri = null
            prefs.defaultMusicCoverUri = null
            customArtPrefs().edit().clear().apply()
            loadAppArtwork()
            refreshMusicStatsAndCarousels(force = true)
            Toast.makeText(this@MainActivity, "All default artworks restored", Toast.LENGTH_SHORT).show()
        })
        settingsInner.addView(artAccCard)

        // ==================== 4. COMPACT SUPPORT, LEGAL & VERSION FOOTER ====================
        val footCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = makeBentoGlassBg(20, "#20FFFFFF", "#0EFFFFFF")
            setPadding(dp(14), dp(12), dp(14), dp(12))
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                topMargin = dp(4)
            }
        }
        val linkRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        linkRow.addView(makePastelPillBtn("Terms & Privacy", "#16FFFFFF", "#22FFFFFF", "#CBD5E1") {
            showTermsDialog(mandatory = false)
        }.apply { (layoutParams as LinearLayout.LayoutParams).marginEnd = dp(8) })
        linkRow.addView(makePastelPillBtn("About NovaPulse", "#16FFFFFF", "#22FFFFFF", "#BAE6FD") {
            showAboutDeveloperDialog()
        })
        footCard.addView(linkRow)

        tvFooterWatermark.layoutParams = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply { topMargin = dp(10) }
        tvFooterWatermark.gravity = Gravity.CENTER
        tvFooterWatermark.textSize = 10.5f
        tvFooterWatermark.setTextColor(Color.parseColor("#64748B"))
        footCard.addView(tvFooterWatermark)
        settingsInner.addView(footCard)
    }

    private fun ensureSidebarEnhancedBuilt() {
        if (sidebarEnhancedBuilt) return
        sidebarEnhancedBuilt = true
        rebuildPremiumSidebarUi()
        if (cachedStatusBarTop > 0) {
            sidebarPanel.setPadding(sidebarPanel.paddingLeft, dp(18) + cachedStatusBarTop, sidebarPanel.paddingRight, sidebarPanel.paddingBottom)
        }
        syncCloudAuthUiState()
    }

    private fun switchTab(index: Int) {
        val changed = (currentTab != index)
        currentTab = index
        topBarNormal.visibility = if (index == 2 || index == 3) View.GONE else View.VISIBLE

        tabHome.visibility = if (index == 0) View.VISIBLE else View.GONE
        tabPyq?.visibility = if (index == 1) View.VISIBLE else View.GONE
        tabMusic.visibility = if (index == 2) View.VISIBLE else View.GONE
        tabStudy.visibility = if (index == 3) View.VISIBLE else View.GONE
        tabSettings.visibility = if (index == 4) View.VISIBLE else View.GONE
        tabWidgets.visibility = if (index == 5) View.VISIBLE else View.GONE

        val activeColor = Color.parseColor("#38BDF8")
        val systemBlue = Color.parseColor("#00E5FF")
        val goldColor = Color.parseColor("#FDE047")
        val idleColor = Color.parseColor("#94A3B8")

        val navMusicTv = findViewById<TextView>(R.id.tvNavMusic)
        fun styleFooterSlot(
            viewId: Int,
            indId: Int,
            iv: ImageView,
            tv: TextView?,
            selected: Boolean,
            idleGlyph: String,
            activeGlyph: String
        ) {
            findViewById<View>(viewId)?.background = null // ZERO giant chunky selection box!
            val iconCol = if (selected) activeColor else Color.parseColor("#8B92A5")
            iv.clearColorFilter()
            iv.setImageDrawable(VectorGlyphDrawable(if (selected) activeGlyph else idleGlyph, iconCol, if (selected) 2.2f else 1.95f))
            tv?.setTextColor(if (selected) Color.WHITE else Color.parseColor("#8B92A5"))
            tv?.setTypeface(null, if (selected) Typeface.BOLD else Typeface.NORMAL)
            findViewById<View>(indId)?.let { ind ->
                ind.animate().cancel()
                ind.animate()
                    .alpha(if (selected) 1f else 0f)
                    .scaleX(if (selected) 1f else 0.25f)
                    .setDuration(155L)
                    .setInterpolator(DecelerateInterpolator())
                    .start()
            }
        }

        styleFooterSlot(R.id.navHome, R.id.indNavHome, ivNavHome, tvNavHome, index == 0, "home_outline", "home_filled")
        styleFooterSlot(R.id.navWidgets, R.id.indNavWidgets, ivNavWidgets, tvNavWidgets, index == 1, "pyq_book", "pyq_book")
        styleFooterSlot(R.id.navMusic, R.id.indNavMusic, ivNavMusic, navMusicTv, index == 2, "music", "music")
        styleFooterSlot(R.id.navStudy, R.id.indNavStudy, ivNavStudy, tvNavStudy, index == 3, "study_book", "study_book")
        styleFooterSlot(R.id.navSettings, R.id.indNavSettings, ivNavSettings, tvNavSettings, index == 5, "grid", "grid_filled")

        // Liquid Sliding Pill Indicator gliding across footerGlassCapsule!
        val navBarLinear = findViewById<LinearLayout>(R.id.footerGlassCapsule)
        val activeSlotId = when (index) {
            0 -> R.id.navHome
            1 -> R.id.navWidgets
            2 -> R.id.navMusic
            3 -> R.id.navStudy
            5 -> R.id.navSettings
            else -> 0
        }
        if (navBarLinear != null) {
            val liquidPill = NovaMotionEngine.ensureLiquidNavPill(navBarLinear, activeColor, pillWidthDp = 24, pillHeightDp = 3, topMarginDp = 4)
            if (liquidPill != null) {
                for (indId in listOf(R.id.indNavHome, R.id.indNavWidgets, R.id.indNavMusic, R.id.indNavStudy, R.id.indNavSettings)) {
                    findViewById<View>(indId)?.alpha = 0f
                }
                val slotView = if (activeSlotId != 0) findViewById<View>(activeSlotId) else null
                if (slotView != null) {
                    liquidPill.visibility = View.VISIBLE
                    NovaMotionEngine.slideLiquidPill(liquidPill, slotView, navBarLinear)
                } else {
                    liquidPill.visibility = View.INVISIBLE
                }
            }
        }

        tvTopTitle.text = when (index) {
            0 -> formatTwoToneBrandTitle("NovaPulse")
            1 -> "PYQ & Important"
            3 -> "PDF Reader"
            4 -> "Settings"
            5 -> "Widgets & Style"
            else -> "NovaMusic"
        }

        // Calm, silky-smooth 150ms fade + subtle 6dp vertical glide (zero heavy/flashy distraction!)
        if (changed) {
            val activeView: View? = when (index) {
                0 -> tabHome
                1 -> tabPyq
                2 -> tabMusic
                3 -> tabStudy
                4 -> tabSettings
                5 -> tabWidgets
                else -> null
            }
            activeView?.let { v ->
                v.animate().cancel()
                v.alpha = 0.86f
                v.translationY = dp(6).toFloat()
                v.animate()
                    .alpha(1f)
                    .translationY(0f)
                    .setDuration(150L)
                    .setInterpolator(DecelerateInterpolator())
                    .start()
            }
        }

        when (index) {
            1 -> {
                ensurePyqTabBuilt()
                tabPyq?.visibility = View.VISIBLE
                refreshPyqFn?.invoke()
            }
            2 -> {
                if (localSongsCache.isEmpty() && hasAudioPermission()) {
                    loadLocalSongsIntoUnifiedList(forceShow = false)
                }
                setMainAppSuspendedForMusic(true)
                ensureSpotifyMusicUi()?.show(initialSubPage = 0)
            }
            3 -> {
                ensureStudyPdfUiBuilt()
                if (devicePdfsCache.isEmpty()) scanDevicePdfsAsync(forceRefresh = true)
                renderPdfLibraryList()
            }
            4 -> {
                ensureSettingsEnhancedBuilt()
                syncSettingsQuickSwitches()
            }
            5 -> {
                ensureWidgetGalleryBuilt()
            }

        }
        if (index != 2) {
            spotifyMusicUi?.hide()
            if (mainAppSuspendedForMusic) {
                setMainAppSuspendedForMusic(false)
            }
        }
        updateMiniPlayerVisibility()
    }

    /**
     * Hibernates the entire main NovaPulse UI tree (Cosmic BG, Tabs, Floating Dock, Vinyl Animator)
     * whenever NovaMusic is open -> 100% GPU/CPU dedicated to Music = 0% Lag!
     */
    private fun setMainAppSuspendedForMusic(suspend: Boolean) {
        if (mainAppSuspendedForMusic == suspend) return
        mainAppSuspendedForMusic = suspend
        val rootFrame = fullPlayerOverlay.parent as? FrameLayout
        val mainShell = (topBarNormal.parent as? View)?.takeIf { it !== rootFrame }

        if (suspend) {
            mainHandler.removeCallbacks(musicSeekTicker)
            updateCenterVinylAnimation(false)
            ivAppCosmicBg.visibility = View.GONE
            mainShell?.visibility = View.GONE
            tabHome.visibility = View.GONE
            tabPyq?.visibility = View.GONE
            tabMusic.visibility = View.GONE
            tabStudy.visibility = View.GONE
            tabSettings.visibility = View.GONE
            tabWidgets.visibility = View.GONE
            miniPlayerBar.visibility = View.GONE
            prismTransitionView?.visibility = View.GONE
        } else {
            ivAppCosmicBg.visibility = View.GONE
            mainShell?.visibility = View.VISIBLE
            prismTransitionView?.visibility = View.VISIBLE
            updateAllPlayerViews(NovaMusicEngine.currentTrack, NovaMusicEngine.isPlaying)
            refreshMusicStatsAndCarousels(force = true)
        }
    }

    private fun ensureSpotifyMusicUi(): NovaSpotifyMusicUi? {
        spotifyMusicUi?.let { return it }
        val rootFrame = fullPlayerOverlay.parent as? FrameLayout ?: return null
        val ui = NovaSpotifyMusicUi(
            activity = this,
            prefs = prefs,
            statusBarTopPx = cachedStatusBarTop,
            onExitToAppHome = {
                if (isOnlyMusicModeEnabled()) {
                    moveTaskToBack(true)
                } else {
                    switchTab(0)
                }
            },
            onOpenLiveRooms = { sec -> openLiveRoomsAndRadio(sec) },
            onPreWarmRooms = {
                mainHandler.postDelayed({
                    if (uiInitialized && !isFinishing && !isDestroyed && liveRoomsOverlay == null) {
                        ensureLiveRoomsOverlay()
                        NovaLiveHub.attachDirectoryListeners()
                    }
                }, 480L)
            },
            onDownloadTrack = { trk -> triggerDownloadToDevice(trk) },
            onOpenApiDialog = { showCustomMusicApiDialog() },
            getLocalSongs = { localSongsCache },
            requestLoadLocalSongs = {
                if (hasAudioPermission()) loadLocalSongsIntoUnifiedList(forceShow = false)
                else requestAudioPermission()
            },
            onToggleAutoNext = { toggleAutoNextSimilar() },
            onCycleSleepTimer = { cycleSleepTimer() },
            onCycleSoundFx = {
                val msg = NovaMusicEngine.cycleSoundPreset(this)
                updateSleepTimerPill()
                Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
            },
            isOnlyMusicMode = { isOnlyMusicModeEnabled() },
            onSetOnlyMusicMode = { enabled -> setOnlyMusicModeEnabled(enabled) },
            onJoinRoomCode = { roomCode ->
                openLiveRoomsAndRadio(0)
                NovaLiveHub.joinRoomByInviteInput(this, roomCode) { _, msg ->
                    Toast.makeText(this, msg, Toast.LENGTH_LONG).show()
                }
            },
            onPickProfilePhoto = {
                pickingMode = "dev_photo"
                mediaPicker.launch(arrayOf("image/*"))
            },
            onOpenAdminGivePremium = {
                openAdminPremiumManager()
            }
        )
        ui.build(rootFrame, fullPlayerOverlay)
        spotifyMusicUi = ui
        return ui
    }

    private fun openSidebar() {
        if (sidebarBackdrop.visibility == View.VISIBLE) return
        ensureSidebarEnhancedBuilt()
        renderDeveloperProfile()
        tvSideStatDays?.text = prefs.getDaysUntilExam().toString()
        tvSideStatLiked?.text = prefs.getLikedTracks().size.toString()
        tvSideStatLocal?.text = localSongsCache.size.toString()
        sidebarBackdrop.visibility = View.VISIBLE
        sidebarBackdrop.alpha = 0f
        sidebarBackdrop.animate().alpha(1f).setDuration(200L).start()
        sidebarPanel.translationX = -resources.displayMetrics.density * 310f
        sidebarPanel.animate().translationX(0f).setDuration(235L).setInterpolator(DecelerateInterpolator()).start()
    }

    private fun closeSidebar() {
        if (sidebarBackdrop.visibility != View.VISIBLE) return
        sidebarBackdrop.animate().alpha(0f).setDuration(165L).start()
        sidebarPanel.animate()
            .translationX(-resources.displayMetrics.density * 310f)
            .setDuration(175L)
            .withEndAction {
                sidebarBackdrop.visibility = View.GONE
                sidebarBackdrop.alpha = 1f
            }
            .start()
    }

    private fun setupBackNavigation() {
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                when {
                    liveRoomsOverlay?.visibility == View.VISIBLE -> closeLiveRoomsAndRadio()
                    spotifyMusicUi?.handleBackPress() == true -> Unit
                    fullPlayerOverlay.visibility == View.VISIBLE -> closeFullPlayerOverlay()
                    adminPremiumOverlay?.visibility == View.VISIBLE -> closeAdminPremiumManager()
                    adminOverlay?.visibility == View.VISIBLE -> closeAdminPanel()
                    inboxOverlay?.visibility == View.VISIBLE -> closeNotificationInbox()
                    pyqReaderOverlay?.visibility == View.VISIBLE -> {
                        val closer = pyqReaderOverlay?.tag as? (() -> Unit)
                        if (closer != null) {
                            closer.invoke()
                        } else {
                            pyqReaderOverlay?.visibility = View.GONE
                        }
                    }
                    termsOverlay?.visibility == View.VISIBLE -> {
                        if (prefs.termsAccepted) closeTermsOverlay()
                    }
                    aboutOverlay?.visibility == View.VISIBLE -> closeAboutOverlay()
                    formulaBankOverlay?.visibility == View.VISIBLE -> closeFormulaBankOverlay()
                    scratchpadOverlay?.visibility == View.VISIBLE -> closeScratchpadOverlay()
                    helpOverlay?.visibility == View.VISIBLE -> closeHelpSection()
                    collectionOverlay?.visibility == View.VISIBLE -> closeCollectionPage()
                    sidebarBackdrop.visibility == View.VISIBLE -> closeSidebar()
                    currentTab == 1 && (tabPyq?.tag as? (() -> Boolean))?.invoke() == true -> Unit
                    currentTab != 0 -> switchTab(0)
                    else -> finish()
                }
            }
        })
    }
    // ================= HOME & WIDGETS LISTENERS =================

    private fun setupHomeAndWidgetsListeners() {
        findViewById<View>(R.id.tileQuickNotes)?.setOnClickListener {
            switchTab(5)
            etQuickNote.requestFocus()
        }
        findViewById<View>(R.id.tileQuickPdf)?.setOnClickListener { launchPdfReader(resumeLast = true) }
        findViewById<View>(R.id.tileQuickLiked)?.setOnClickListener {
            openCollectionPage("LIKED")
        }
        findViewById<View>(R.id.tileQuickLibrary)?.setOnClickListener {
            openCollectionPage("ALL")
        }
        findViewById<View>(R.id.btnHomeSeeAllMusic)?.setOnClickListener { switchTab(2) }

        findViewById<View>(R.id.cardHomePdf)?.setOnClickListener { launchPdfReader(resumeLast = true) }
        findViewById<View>(R.id.btnHomeOpenPdf)?.setOnClickListener { switchTab(3) }
        findViewById<View>(R.id.cardHomeWeather)?.setOnClickListener { showDetailedWeatherDialog() }
        findViewById<View>(R.id.cardHomeCountdown)?.setOnClickListener { showExamAndGoalConfigDialog() }

        btnStartStop.setOnClickListener {
            if (!prefs.termsAccepted) {
                showTermsDialog(mandatory = true)
                return@setOnClickListener
            }
            if (!Settings.canDrawOverlays(this)) {
                Toast.makeText(this, "Enable 'Display Over Apps' first", Toast.LENGTH_SHORT).show()
                switchTab(4)
                openOverlayPermission()
                return@setOnClickListener
            }
            if (OverlayService.isRunning) {
                prefs.overlayWasRunning = false
                stopService(Intent(this, OverlayService::class.java))
                Toast.makeText(this, "NovaPulse overlay stopped", Toast.LENGTH_SHORT).show()
            } else {
                prefs.overlayWasRunning = true
                ContextCompat.startForegroundService(this, Intent(this, OverlayService::class.java))
                Toast.makeText(this, "NovaPulse overlay active", Toast.LENGTH_SHORT).show()
            }
            btnStartStop.postDelayed({
                if (uiInitialized) {
                    syncUiState()
                    refreshWidgetsAsync()
                }
            }, 250L)
        }

        btnThemeBlueGold.setOnClickListener { setWidgetTheme(PrefsManager.THEME_BLUE_GOLD) }
        btnThemeEmerald.setOnClickListener { setWidgetTheme(PrefsManager.THEME_EMERALD_CYAN) }
        btnThemeRose.setOnClickListener { setWidgetTheme(PrefsManager.THEME_ROSE_VIOLET) }

        findViewById<View>(R.id.btnSaveSignature)?.setOnClickListener {
            prefs.signatureName = etSigName.text.toString()
            prefs.signatureTagline = etSigTagline.text.toString()
            refreshWidgetsAsync()
            Toast.makeText(this, "Royal Signature Banner updated", Toast.LENGTH_SHORT).show()
        }

        findViewById<View>(R.id.btnSaveQuickNote)?.setOnClickListener {
            prefs.quickNoteText = etQuickNote.text.toString()
            refreshWidgetsAsync()
            Toast.makeText(this, "Quick Note widget updated", Toast.LENGTH_SHORT).show()
        }

        findViewById<View>(R.id.btnPickWidgetPhoto)?.setOnClickListener {
            pickingMode = "widget_photo"
            mediaPicker.launch(arrayOf("image/*"))
        }
        findViewById<View>(R.id.btnClearWidgetPhoto)?.setOnClickListener {
            prefs.photoWidgetUri = null
            refreshWidgetsAsync()
            Toast.makeText(this, "Photo Frame reset", Toast.LENGTH_SHORT).show()
        }

        findViewById<View>(R.id.btnSaveSocialLabels)?.setOnClickListener {
            prefs.socialChatLabel = etSocialChatLabel.text.toString().trim().ifEmpty { "Our Chats" }
            prefs.socialReelsLabel = etSocialReelsLabel.text.toString().trim().ifEmpty { "Reels Vibes" }
            refreshWidgetsAsync()
            Toast.makeText(this, "Our Vibes widget labels saved", Toast.LENGTH_SHORT).show()
        }

        switchSmartGlow.setOnCheckedChangeListener { _, isChecked ->
            prefs.smartGlowEnabled = isChecked
            notifyOverlayRefresh()
        }
        switchAutoShrink.setOnCheckedChangeListener { _, isChecked ->
            prefs.autoShrinkEnabled = isChecked
            notifyOverlayRefresh()
        }
        btnShrink5.setOnClickListener { setShrinkDelay(5) }
        btnShrink10.setOnClickListener { setShrinkDelay(10) }
        btnShrink20.setOnClickListener { setShrinkDelay(20) }

        switchGhostMode.setOnCheckedChangeListener { _, isChecked ->
            prefs.ghostModeEnabled = isChecked
            notifyOverlayRefresh()
        }
        switchNightShield.setOnCheckedChangeListener { _, isChecked ->
            prefs.nightShieldEnabled = isChecked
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

        findViewById<View>(R.id.btnPickStudyGif)?.setOnClickListener {
            pickingMode = "study_gif"
            mediaPicker.launch(arrayOf("image/gif", "image/webp", "image/png"))
        }
        findViewById<View>(R.id.btnPickMusicGif)?.setOnClickListener {
            pickingMode = "music_gif"
            mediaPicker.launch(arrayOf("image/gif", "image/webp", "image/png"))
        }
        findViewById<View>(R.id.btnResetGif)?.setOnClickListener {
            prefs.studyGifUri = null
            prefs.musicGifUri = null
            notifyOverlayRefresh()
            Toast.makeText(this, "Built-in Anime companion restored", Toast.LENGTH_SHORT).show()
        }
    }

    // ================= MOCKUP NOVAMUSIC, MINI-PLAYER & FULL PLAYER =================

    private fun setupMusicAndPlayerListeners() {
        etMusicSearch.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                val empty = s.isNullOrBlank()
                btnMusicSearchClear.visibility = if (empty) View.GONE else View.VISIBLE
                if (empty && activeMusicFilter == "ONLINE") {
                    applyMusicFilter("ALL")
                }
            }
            override fun afterTextChanged(s: Editable?) {}
        })

        etMusicSearch.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_SEARCH) {
                executeOnlineMusicSearch(etMusicSearch.text.toString())
                true
            } else false
        }

        btnMusicSearchClear.setOnClickListener {
            etMusicSearch.setText("")
            applyMusicFilter("ALL")
        }

        miniPlayerBar.setOnClickListener { openFullPlayerOverlay() }
        btnMiniPlayPause.setOnClickListener { NovaMusicEngine.togglePlayPause(this) }
        findViewById<View>(R.id.btnMiniNext)?.setOnClickListener {
            if (!NovaMusicEngine.isLoading) NovaSpotifyTasteEngine.playNextSmartOrQueued(this)
        }

        findViewById<View>(R.id.btnFullPlayerClose)?.setOnClickListener { closeFullPlayerOverlay() }
        btnFullPlayerLike.setOnClickListener {
            val t = NovaMusicEngine.currentTrack ?: return@setOnClickListener
            val liked = prefs.toggleLikedTrack(t)
            NovaSpotifyTasteEngine.recordExplicitLike(this, t, liked)
            btnFullPlayerLike.text = if (liked) "♥" else "♡"
            refreshMusicStatsAndCarousels(force = true)
            if (collectionOverlay?.visibility == View.VISIBLE) refreshActiveCollectionContent()
            Toast.makeText(this, if (liked) "Added to Liked Songs" else "Removed from Liked", Toast.LENGTH_SHORT).show()
        }
        seekFullMusic.setOnSeekBarChangeListener(createMusicSeekListener())
        btnFullShuffle.setOnClickListener {
            NovaMusicEngine.shuffleEnabled = !NovaMusicEngine.shuffleEnabled
            syncShuffleRepeatUi()
        }
        findViewById<View>(R.id.btnFullPrev)?.setOnClickListener {
            if (!NovaMusicEngine.isLoading) NovaMusicEngine.playPrevious(this)
        }
        btnFullPlayPause.setOnClickListener { NovaMusicEngine.togglePlayPause(this) }
        findViewById<View>(R.id.btnFullNext)?.setOnClickListener {
            if (!NovaMusicEngine.isLoading) NovaSpotifyTasteEngine.playNextSmartOrQueued(this)
        }
        btnFullRepeat.setOnClickListener {
            NovaMusicEngine.repeatOneEnabled = !NovaMusicEngine.repeatOneEnabled
            syncShuffleRepeatUi()
        }
        btnFullAutoNext.setOnClickListener { toggleAutoNextSimilar() }
        findViewById<View>(R.id.btnFullStopKill)?.setOnClickListener {
            NovaMusicEngine.stopAndRelease(this)
            closeFullPlayerOverlay()
            Toast.makeText(this, "Music stopped & background cleared", Toast.LENGTH_SHORT).show()
        }
    }

    private fun updateMusicFilterChipStyles() {
        val kindMap = mapOf(
            "ALL" to "grid",
            "LIKED" to "heart_filled",
            "OFFLINE" to "download",
            "LOCAL" to "music",
            "VIBE" to "sparkle"
        )
        for ((key, triple) in musicFilterChips) {
            val (box, iv, tv) = triple
            val selected = activeMusicFilter == key
            val isVibe = key == "VIBE"
            val bg = GradientDrawable()
            bg.cornerRadius = dp(18).toFloat()
            val iconKind = kindMap[key] ?: "grid"

            when {
                selected -> {
                    bg.colors = intArrayOf(Color.parseColor("#38BDF8"), Color.parseColor("#0284C7"))
                    bg.orientation = GradientDrawable.Orientation.LEFT_RIGHT
                    bg.setStroke(dp(1), Color.parseColor("#BAE6FD"))
                    tv.setTextColor(Color.WHITE)
                    iv.setImageDrawable(VectorGlyphDrawable(iconKind, Color.WHITE))
                }
                isVibe -> {
                    bg.setColor(Color.parseColor("#CC1B160B"))
                    bg.setStroke(dp(1), Color.parseColor("#BBFBBF24"))
                    tv.setTextColor(Color.parseColor("#FDE047"))
                    iv.setImageDrawable(VectorGlyphDrawable(iconKind, Color.parseColor("#FDE047")))
                }
                else -> {
                    bg.setColor(Color.parseColor("#CC08152C"))
                    bg.setStroke(dp(1), Color.parseColor("#5538BDF8"))
                    tv.setTextColor(Color.parseColor("#CBD5E1"))
                    val idleTint = when (key) {
                        "LIKED" -> Color.parseColor("#F472B6")
                        "OFFLINE" -> Color.parseColor("#4ADE80")
                        else -> Color.parseColor("#7DD3FC")
                    }
                    iv.setImageDrawable(VectorGlyphDrawable(iconKind, idleTint))
                }
            }
            box.background = bg
        }
    }

    private fun applyMusicFilter(filterKey: String) {
        activeMusicFilter = filterKey
        updateMusicFilterChipStyles()
        isFetchingEndlessBatch = false
        when (filterKey) {
            "ALL" -> {
                val combined = LinkedHashMap<String, NovaTrack>()
                prefs.getRecentTracks().take(6).forEach { combined[it.id] = it }
                localSongsCache.take(4).forEach { combined[it.id] = it }
                val list = combined.values.toMutableList()
                currentTrackList = list
                endlessFeedBatchIndex = 0
                tvMusicListHeading.text = "Endless Music Feed"
                tvMusicStatus.text = "Auto-Feed"
                if (list.isEmpty()) {
                    showShimmerCardsInto(musicListContainer, count = 5, clearFirst = true)
                } else {
                    renderTrackRowsInto(musicListContainer, list, limit = list.size, holderMap = musicRowHolders)
                }
                endlessFooterPill?.visibility = View.VISIBLE
                // Automatically fetch fresh Instagram-style discovery songs so feed is ALWAYS rich & endless!
                loadNextEndlessSongsBatch()
            }
            "LIKED" -> {
                val liked = prefs.getLikedTracks().toMutableList()
                currentTrackList = liked
                tvMusicListHeading.text = "Liked Songs"
                tvMusicStatus.text = "${liked.size} Saved"
                endlessFooterPill?.visibility = View.GONE
                renderTrackRowsInto(musicListContainer, liked, limit = 60, holderMap = musicRowHolders)
            }
            "OFFLINE" -> {
                val offline = LinkedHashMap<String, NovaTrack>()
                prefs.getRecentTracks()
                    .filter { NovaMusicEngine.isTrackCachedOffline(this, it) }
                    .forEach { offline[it.id] = it }
                localSongsCache.forEach { offline[it.id] = it }
                val list = offline.values.toMutableList()
                currentTrackList = list
                tvMusicListHeading.text = "Offline Ready Songs"
                tvMusicStatus.text = "${list.size} Ready"
                endlessFooterPill?.visibility = View.GONE
                renderTrackRowsInto(musicListContainer, list, limit = 60, holderMap = musicRowHolders)
            }
            "LOCAL" -> {
                endlessFooterPill?.visibility = View.GONE
                loadLocalSongsIntoUnifiedList(forceShow = true)
            }
            "VIBE" -> {
                // Never auto-type artist into search bar! Load a fresh personalized multi-artist Vibe Mix!
                if (!etMusicSearch.text.isNullOrBlank()) {
                    etMusicSearch.setText("")
                }
                activeSearchQuery = ""
                tvMusicListHeading.text = "Your Vibe Mix"
                tvMusicStatus.text = "Mixing..."
                endlessFooterPill?.visibility = View.GONE
                prismTransitionView?.firePulseWave(650L)
                showShimmerCardsInto(musicListContainer, count = 5, clearFirst = true)
                musicRowHolders.clear()
                val excludeNow = currentTrackList.take(12).map { it.id }.toSet()
                NovaMusicEngine.fetchPersonalizedVibeMix(this, excludeNow) { tracks, mixTitle ->
                    if (isFinishing || isDestroyed || activeMusicFilter != "VIBE") return@fetchPersonalizedVibeMix
                    currentTrackList = tracks.toMutableList()
                    tvMusicListHeading.text = mixTitle
                    tvMusicStatus.text = "${tracks.size} Fresh"
                    renderTrackRowsInto(musicListContainer, currentTrackList, limit = tracks.size, holderMap = musicRowHolders)
                    updateEndlessFooterUi(false, "Scroll for more fresh songs...")
                }
            }
        }
    }

    private fun updateEndlessFooterUi(loading: Boolean, label: String) {
        endlessFooterPill?.visibility = View.VISIBLE
        endlessFooterSpinner?.visibility = if (loading) View.VISIBLE else View.GONE
        endlessFooterText?.text = label
    }

    /**
     * Instagram-Style Endless Scroll Batch Loader:
     * Smoothly appends 12-16 fresh tracks to the bottom of the feed with zero flicker or scroll jump!
     */
    private fun loadNextEndlessSongsBatch() {
        if (isFetchingEndlessBatch) return
        if (activeMusicFilter != "ALL" && activeMusicFilter != "ONLINE" && activeMusicFilter != "VIBE") return
        isFetchingEndlessBatch = true
        updateEndlessFooterUi(true, "Loading more fresh vibes...")

        val existingIds = currentTrackList.map { it.id }.toSet()
        if (activeMusicFilter == "ONLINE" && activeSearchQuery.isNotBlank()) {
            val nextPage = endlessSearchPage + 1
            val qSnap = activeSearchQuery
            NovaMusicEngine.searchOnlineJioSaavnPaged(this, qSnap, nextPage) { more ->
                isFetchingEndlessBatch = false
                if (isFinishing || isDestroyed || activeMusicFilter != "ONLINE" || activeSearchQuery != qSnap) return@searchOnlineJioSaavnPaged
                val fresh = more.filterNot { existingIds.contains(it.id) }
                if (fresh.isNotEmpty()) {
                    endlessSearchPage = nextPage
                    val startIdx = currentTrackList.size
                    currentTrackList.addAll(fresh)
                    tvMusicStatus.text = "${currentTrackList.size} Loaded"
                    appendTrackRowsInto(musicListContainer, fresh, startIdx, musicRowHolders)
                    updateEndlessFooterUi(false, "Scroll down for more results...")
                } else {
                    // Seamless handoff to endless discovery once search pages finish!
                    activeMusicFilter = "ALL"
                    updateEndlessFooterUi(false, "Scroll for related endless songs...")
                }
            }
        } else {
            val batchIdx = endlessFeedBatchIndex
            // Always advance cursor immediately so a weak seed can NEVER trap the feed in a loop!
            endlessFeedBatchIndex = batchIdx + 1
            NovaMusicEngine.fetchEndlessFeedBatch(this, batchIdx, existingIds) { batch ->
                isFetchingEndlessBatch = false
                if (isFinishing || isDestroyed || (activeMusicFilter != "ALL" && activeMusicFilter != "VIBE")) return@fetchEndlessFeedBatch
                if (batch.isNotEmpty()) {
                    if (currentTrackList.isEmpty()) {
                        musicListContainer.removeAllViews()
                        musicRowHolders.clear()
                    }
                    val startIdx = currentTrackList.size
                    currentTrackList.addAll(batch)
                    tvMusicStatus.text = "${currentTrackList.size} Live"
                    appendTrackRowsInto(musicListContainer, batch, startIdx, musicRowHolders)
                    updateEndlessFooterUi(false, "Keep scrolling for more songs...")
                } else {
                    // Advance extra offset so next tap/scroll fetches a fresh artist immediately
                    endlessFeedBatchIndex += 2
                    updateEndlessFooterUi(false, "Tap to load next mix...")
                }
            }
        }
    }

    private fun createMusicSeekListener(): SeekBar.OnSeekBarChangeListener {
        return object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(sb: SeekBar?, progress: Int, fromUser: Boolean) {
                if (fromUser) {
                    tvFullElapsed.text = formatMs(progress)
                }
            }
            override fun onStartTrackingTouch(sb: SeekBar?) {
                userSeekingMusic = true
            }
            override fun onStopTrackingTouch(sb: SeekBar?) {
                userSeekingMusic = false
                sb?.let { NovaMusicEngine.seekTo(it.progress) }
            }
        }
    }

    private fun toggleAutoNextSimilar() {
        prefs.musicAutoNextSimilar = !prefs.musicAutoNextSimilar
        syncShuffleRepeatUi()
        val msg = if (prefs.musicAutoNextSimilar) {
            "Smart Auto-Next ON: plays similar songs matching your taste"
        } else {
            "Smart Auto-Next OFF: stops & kills background after current track"
        }
        Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
    }

    private fun syncShuffleRepeatUi() {
        val cyan = Color.parseColor("#38BDF8")
        val gold = Color.parseColor("#FDE047")
        val idle = Color.parseColor("#94A3B8")

        btnFullShuffle.setTextColor(if (NovaMusicEngine.shuffleEnabled) cyan else idle)
        btnFullRepeat.setTextColor(if (NovaMusicEngine.repeatOneEnabled) gold else idle)

        val autoOn = prefs.musicAutoNextSimilar
        btnFullAutoNext.text = if (autoOn) "Auto-Next: ON" else "Auto-Next: OFF"
        btnFullAutoNext.setTextColor(if (autoOn) cyan else idle)
    }

    private fun executeOnlineMusicSearch(rawQuery: String) {
        val q = rawQuery.trim()
        if (q.isEmpty()) {
            applyMusicFilter("ALL")
            return
        }
        activeMusicFilter = "ONLINE"
        activeSearchQuery = q
        endlessSearchPage = 1
        isFetchingEndlessBatch = false
        updateMusicFilterChipStyles()
        tvMusicListHeading.text = "Results: \"$q\""
        tvMusicStatus.text = "Loading..."
        endlessFooterPill?.visibility = View.GONE
        // Instant Shimmer + NovaPulse Wave Loading Effect while fetching search results!
        prismTransitionView?.firePulseWave(620L)
        showShimmerCardsInto(musicListContainer, count = 5, clearFirst = true)
        musicRowHolders.clear()

        NovaMusicEngine.searchOnlineJioSaavnPaged(this, q, 1) { tracks ->
            if (isFinishing || isDestroyed || activeSearchQuery != q) return@searchOnlineJioSaavnPaged
            currentTrackList = tracks.toMutableList()
            if (tracks.isEmpty()) {
                tvMusicStatus.text = "No results"
                endlessFooterPill?.visibility = View.GONE
                renderTrackRowsInto(musicListContainer, currentTrackList, limit = 25, holderMap = musicRowHolders)
                Toast.makeText(this, "No online results. Try another query or tap API.", Toast.LENGTH_LONG).show()
            } else {
                tvMusicStatus.text = "${tracks.size} Online"
                renderTrackRowsInto(musicListContainer, currentTrackList, limit = tracks.size, holderMap = musicRowHolders)
                updateEndlessFooterUi(false, "Scroll down for more results...")
            }
        }
    }

    private fun loadLocalSongsIntoUnifiedList(forceShow: Boolean) {
        val perm = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            Manifest.permission.READ_MEDIA_AUDIO
        } else {
            Manifest.permission.READ_EXTERNAL_STORAGE
        }
        if (ContextCompat.checkSelfPermission(this, perm) != PackageManager.PERMISSION_GRANTED) {
            if (forceShow && currentTab == 2) {
                audioPermLauncher.launch(perm)
            }
            return
        }

        NovaMusicEngine.loadLocalSongs(this) { songs ->
            if (isFinishing || isDestroyed) return@loadLocalSongs
            localSongsCache = songs
            tvTileLocalCount.text = "${songs.size} Songs"
            tvPhoneMusicBanner.text = if (songs.isEmpty()) {
                "No local audio files found. Tap to scan or search online."
            } else {
                "${songs.size} local songs ready on your phone • Tap to open"
            }
            if (forceShow || activeMusicFilter == "LOCAL") {
                activeMusicFilter = "LOCAL"
                updateMusicFilterChipStyles()
                currentTrackList = songs.toMutableList()
                tvMusicListHeading.text = "Phone Music"
                tvMusicStatus.text = "${songs.size} Local"
                endlessFooterPill?.visibility = View.GONE
                renderTrackRowsInto(musicListContainer, currentTrackList, limit = 80, holderMap = musicRowHolders)
            }
            if (collectionOverlay?.visibility == View.VISIBLE && activeCollectionKey == "LOCAL") {
                refreshActiveCollectionContent()
            }
            refreshMusicStatsAndCarousels(force = true)
        }
    }

    /**
     * Ultra-Fast O(1) In-Place Row State Patcher:
     * Updates ONLY the affected track rows without destroying views or reloading Glide thumbnails -> 0ms tap lag!
     */
    private fun patchTrackRowsInPlace(
        holderMap: LinkedHashMap<String, TrackRowHolder>,
        activeTrackId: String?,
        isNowPlaying: Boolean,
        isNowLoading: Boolean
    ) {
        if (holderMap.isEmpty()) return
        for ((id, h) in holderMap) {
            val isThisActive = (id == activeTrackId)
            val prevActive = (h.row.tag == "ACTIVE_ROW")
            if (isThisActive || prevActive) {
                h.row.tag = if (isThisActive) "ACTIVE_ROW" else "IDLE_ROW"
                h.row.background = GradientDrawable(
                    GradientDrawable.Orientation.LEFT_RIGHT,
                    if (isThisActive) {
                        intArrayOf(Color.parseColor("#D90D2B54"), Color.parseColor("#CC071832"))
                    } else {
                        intArrayOf(Color.parseColor("#B808152C"), Color.parseColor("#B8050E20"))
                    }
                ).apply {
                    cornerRadius = dp(15).toFloat()
                    setStroke(dp(1), Color.parseColor(if (isThisActive) "#CC38BDF8" else "#3838BDF8"))
                }
                h.titleTv.setTextColor(if (isThisActive) Color.parseColor("#7DD3FC") else Color.WHITE)
                h.spinner.visibility = if (isThisActive && isNowLoading) View.VISIBLE else View.GONE
                h.eqIcon.visibility = if (isThisActive && isNowPlaying && !isNowLoading) View.VISIBLE else View.GONE
                h.playBtn.setImageResource(if (isThisActive && isNowPlaying) R.drawable.ic_pause else R.drawable.ic_play)
                h.playBtn.setColorFilter(if (isThisActive) Color.parseColor("#38BDF8") else Color.WHITE)
                h.playBtn.background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(Color.parseColor(if (isThisActive) "#3338BDF8" else "#26FFFFFF"))
                    setStroke(dp(1), Color.parseColor(if (isThisActive) "#AA38BDF8" else "#44FFFFFF"))
                }
            }
        }
    }

    private fun renderTrackRowsInto(
        container: LinearLayout,
        tracks: List<NovaTrack>,
        limit: Int,
        holderMap: LinkedHashMap<String, TrackRowHolder>? = null
    ) {
        container.removeAllViews()
        holderMap?.clear()

        if (tracks.isEmpty()) {
            val emptyTv = TextView(this).apply {
                text = "No songs here yet. Search any song above or scroll to discover!"
                setTextColor(Color.parseColor("#94A3B8"))
                textSize = 12f
                setPadding(dp(8), dp(14), dp(8), dp(14))
            }
            container.addView(emptyTv)
            return
        }

        appendTrackRowsInto(container, tracks.take(limit), 0, holderMap, sourceQueue = tracks)
    }

    private fun appendTrackRowsInto(
        container: LinearLayout,
        batch: List<NovaTrack>,
        startOffset: Int,
        holderMap: LinkedHashMap<String, TrackRowHolder>? = null,
        sourceQueue: List<NovaTrack>? = null
    ) {
        val likedIds = prefs.getLikedTracks().map { it.id }.toSet()
        val activeTrackId = NovaMusicEngine.currentTrack?.id
        val isNowPlaying = NovaMusicEngine.isPlaying
        val isNowLoading = NovaMusicEngine.isLoading

        batch.forEachIndexed { localIdx, track ->
            val queueIndex = startOffset + localIdx
            val isThisActive = track.id == activeTrackId
            val row = LinearLayout(this).apply {
                tag = if (isThisActive) "ACTIVE_ROW" else "IDLE_ROW"
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                background = GradientDrawable(
                    GradientDrawable.Orientation.LEFT_RIGHT,
                    if (isThisActive) {
                        intArrayOf(Color.parseColor("#D90D2B54"), Color.parseColor("#CC071832"))
                    } else {
                        intArrayOf(Color.parseColor("#B808152C"), Color.parseColor("#B8050E20"))
                    }
                ).apply {
                    cornerRadius = dp(15).toFloat()
                    setStroke(dp(1), Color.parseColor(if (isThisActive) "#CC38BDF8" else "#3838BDF8"))
                }
                setPadding(dp(9), dp(8), dp(8), dp(8))
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { topMargin = dp(8) }
                setOnClickListener {
                    val isCurrentlySelected = NovaMusicEngine.currentTrack?.id == track.id
                    if (isCurrentlySelected) {
                        NovaMusicEngine.togglePlayPause(this@MainActivity)
                    } else if (activeMusicFilter == "ONLINE" && holderMap === musicRowHolders) {
                        NovaMusicEngine.playSearchTrackWithSmartRadio(this@MainActivity, track)
                    } else {
                        val playList = sourceQueue ?: currentTrackList
                        val safeIdx = playList.indexOfFirst { it.id == track.id }.let { if (it >= 0) it else queueIndex }
                        NovaMusicEngine.playFromQueue(this@MainActivity, playList, safeIdx.coerceIn(0, (playList.size - 1).coerceAtLeast(0)))
                    }
                }
            }
            applyTactileSpring(row, 0.975f)

            val art = ImageView(this).apply {
                layoutParams = LinearLayout.LayoutParams(dp(48), dp(48))
                scaleType = ImageView.ScaleType.CENTER_CROP
            }
            clipViewRounded(art, 11)
            loadArtSafe(art, resolveTrackArtSource(track), R.drawable.img_music_cover_default, 140, 140)

            val col = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                    marginStart = dp(11)
                    marginEnd = dp(6)
                }
            }

            val titleRow = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
            }

            val tvT = TextView(this).apply {
                text = track.title
                setTextColor(if (isThisActive) Color.parseColor("#7DD3FC") else Color.WHITE)
                textSize = 13.5f
                setTypeface(null, Typeface.BOLD)
                maxLines = 1
                ellipsize = TextUtils.TruncateAt.END
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            }

            val isOfflineCached = !track.isLocal && NovaMusicEngine.isTrackCachedOffline(this, track)
            val badgeBg = GradientDrawable().apply {
                cornerRadius = dp(6).toFloat()
                when {
                    track.isLocal -> {
                        setColor(Color.parseColor("#1E3A5F"))
                        setStroke(dp(1), Color.parseColor("#38BDF8"))
                    }
                    isOfflineCached -> {
                        setColor(Color.parseColor("#0D3B2E"))
                        setStroke(dp(1), Color.parseColor("#22C55E"))
                    }
                    else -> {
                        setColor(Color.parseColor("#3B2809"))
                        setStroke(dp(1), Color.parseColor("#FBBF24"))
                    }
                }
            }
            val badge = TextView(this).apply {
                text = when {
                    track.isLocal -> "LOCAL"
                    isOfflineCached -> "OFFLINE"
                    else -> "ONLINE"
                }
                setTextColor(
                    Color.parseColor(
                        when {
                            track.isLocal -> "#7DD3FC"
                            isOfflineCached -> "#4ADE80"
                            else -> "#FDE047"
                        }
                    )
                )
                textSize = 8f
                setTypeface(null, Typeface.BOLD)
                background = badgeBg
                setPadding(dp(5), dp(2), dp(5), dp(2))
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { marginStart = dp(6) }
            }

            titleRow.addView(tvT)
            titleRow.addView(badge)

            val tvA = TextView(this).apply {
                text = track.artist
                setTextColor(Color.parseColor("#94A3B8"))
                textSize = 11f
                maxLines = 1
                ellipsize = TextUtils.TruncateAt.END
                setPadding(0, dp(2), 0, 0)
            }
            col.addView(titleRow)
            col.addView(tvA)

            row.addView(art)
            row.addView(col)

            val rowSpinner = ProgressBar(this).apply {
                layoutParams = LinearLayout.LayoutParams(dp(20), dp(20)).apply { marginEnd = dp(6) }
                indeterminateTintList = ColorStateList.valueOf(Color.parseColor("#38BDF8"))
                visibility = if (isThisActive && isNowLoading) View.VISIBLE else View.GONE
            }
            val rowEq = makeVectorIcon("eq", 16, Color.parseColor("#38BDF8")).apply {
                (layoutParams as LinearLayout.LayoutParams).marginEnd = dp(6)
                visibility = if (isThisActive && isNowPlaying && !isNowLoading) View.VISIBLE else View.GONE
            }
            row.addView(rowSpinner)
            row.addView(rowEq)

            val btnPlayCircle = ImageView(this).apply {
                layoutParams = LinearLayout.LayoutParams(dp(32), dp(32)).apply { marginEnd = dp(5) }
                setPadding(dp(8), dp(8), dp(8), dp(8))
                setImageResource(if (isThisActive && isNowPlaying) R.drawable.ic_pause else R.drawable.ic_play)
                setColorFilter(if (isThisActive) Color.parseColor("#38BDF8") else Color.WHITE)
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(Color.parseColor(if (isThisActive) "#3338BDF8" else "#26FFFFFF"))
                    setStroke(dp(1), Color.parseColor(if (isThisActive) "#AA38BDF8" else "#44FFFFFF"))
                }
                setOnClickListener {
                    val isCurrentlySelected = NovaMusicEngine.currentTrack?.id == track.id
                    if (isCurrentlySelected) {
                        NovaMusicEngine.togglePlayPause(this@MainActivity)
                    } else if (activeMusicFilter == "ONLINE" && holderMap === musicRowHolders) {
                        NovaMusicEngine.playSearchTrackWithSmartRadio(this@MainActivity, track)
                    } else {
                        val playList = sourceQueue ?: currentTrackList
                        val safeIdx = playList.indexOfFirst { it.id == track.id }.let { if (it >= 0) it else queueIndex }
                        NovaMusicEngine.playFromQueue(this@MainActivity, playList, safeIdx.coerceIn(0, (playList.size - 1).coerceAtLeast(0)))
                    }
                }
            }
            row.addView(btnPlayCircle)

            if (!track.isLocal) {
                val btnDl = FrameLayout(this).apply {
                    layoutParams = LinearLayout.LayoutParams(dp(30), dp(30)).apply { marginEnd = dp(4) }
                    background = GradientDrawable().apply {
                        shape = GradientDrawable.OVAL
                        setColor(Color.parseColor("#221E3A5F"))
                    }
                    addView(ImageView(this@MainActivity).apply {
                        layoutParams = FrameLayout.LayoutParams(dp(16), dp(16), Gravity.CENTER)
                        setImageDrawable(VectorGlyphDrawable("download", Color.parseColor("#7DD3FC")))
                    })
                    setOnClickListener { triggerDownloadToDevice(track) }
                }
                row.addView(btnDl)
            }

            var isLiked = likedIds.contains(track.id)
            val btnHeart = ImageView(this).apply {
                layoutParams = LinearLayout.LayoutParams(dp(28), dp(28))
                setPadding(dp(4), dp(4), dp(4), dp(4))
                setImageDrawable(
                    VectorGlyphDrawable(
                        if (isLiked) "heart_filled" else "heart_outline",
                        Color.parseColor(if (isLiked) "#F472B6" else "#94A3B8")
                    )
                )
                setOnClickListener {
                    isLiked = prefs.toggleLikedTrack(track)
                    NovaMusicEngine.recordLikeSignal(this@MainActivity, track, isLiked)
                    setImageDrawable(
                        VectorGlyphDrawable(
                            if (isLiked) "heart_filled" else "heart_outline",
                            Color.parseColor(if (isLiked) "#F472B6" else "#94A3B8")
                        )
                    )
                    refreshMusicStatsAndCarousels(force = true)
                    if (collectionOverlay?.visibility == View.VISIBLE && activeCollectionKey == "LIKED") {
                        refreshActiveCollectionContent()
                    }
                }
            }
            row.addView(btnHeart)
            container.addView(row)

            holderMap?.put(
                track.id,
                TrackRowHolder(
                    trackId = track.id,
                    row = row,
                    titleTv = tvT,
                    playBtn = btnPlayCircle,
                    spinner = rowSpinner,
                    eqIcon = rowEq
                )
            )
        }
    }

    private fun refreshMusicStatsAndCarousels(force: Boolean = false) {
        val liked = prefs.getLikedTracks()
        val recent = prefs.getRecentTracks()
        val offlineCount = recent.count { NovaMusicEngine.isTrackCachedOffline(this, it) } + localSongsCache.size

        tvTileLikedCount.text = "${liked.size} Songs"
        tvTileLocalCount.text = if (localSongsCache.isEmpty()) "All Media" else "${localSongsCache.size} Songs"
        tvPhoneMusicBanner.text = if (localSongsCache.isEmpty()) {
            "No local audio files found. Tap to scan or search online."
        } else {
            "${localSongsCache.size} local songs ready on your phone • Tap to open"
        }

        val ownerCnt = NovaSpotifyTasteEngine.getOwnerPlaylist().size
        val sig = "$ownerCnt|${liked.size}|${localSongsCache.size}|$offlineCount|${recent.take(5).joinToString(",") { it.id }}"
        if (!force && sig == lastCarouselSignature) return
        lastCarouselSignature = sig

        populateHomeCarousel(homeRecentCarousel, recent)
        populateMusicMixCarousel(musicRecentCarousel, liked.size, recent.size, offlineCount)
    }

    private data class MixCardSpec(
        val title: String,
        val subtitle: String,
        val topIconKind: String?,
        val topBadgeText: String?,
        val topColor: Int,
        val artSource: Any?,
        val fallbackRes: Int,
        val borderStart: Int,
        val borderEnd: Int,
        val onClick: () -> Unit
    )

    private fun populateHomeCarousel(container: LinearLayout, recent: List<NovaTrack>) {
        val specs = mutableListOf<MixCardSpec>()
        val ownerSongs = NovaSpotifyTasteEngine.getOwnerPlaylist()
        specs.add(
            MixCardSpec(
                title = "Owner Playlist",
                subtitle = if (ownerSongs.isEmpty()) "80%+ Picks" else "${ownerSongs.size} Songs",
                topIconKind = "sparkle",
                topBadgeText = "OWNER",
                topColor = Color.parseColor("#1DB954"),
                artSource = ownerSongs.firstOrNull()?.artworkUrl?.takeIf { it.isNotBlank() },
                fallbackRes = R.drawable.img_music_cover_default,
                borderStart = Color.parseColor("#DD1DB954"),
                borderEnd = Color.parseColor("#AA38BDF8")
            ) {
                currentTab = 2
                setMainAppSuspendedForMusic(true)
                ensureSpotifyMusicUi()?.openOwnerPlaylist()
                updateMiniPlayerVisibility()
            }
        )
        recent.take(5).forEachIndexed { idx, track ->
            val isOff = !track.isLocal && NovaMusicEngine.isTrackCachedOffline(this, track)
            specs.add(
                MixCardSpec(
                    title = track.title,
                    subtitle = track.artist,
                    topIconKind = null,
                    topBadgeText = when {
                        track.isLocal -> "LOCAL"
                        isOff -> "OFFLINE"
                        else -> null
                    },
                    topColor = Color.parseColor(if (isOff) "#4ADE80" else "#7DD3FC"),
                    artSource = resolveTrackArtSource(track),
                    fallbackRes = if (idx % 2 == 0) R.drawable.img_music_cover_default else R.drawable.img_mix_card_bg,
                    borderStart = Color.parseColor("#AA38BDF8"),
                    borderEnd = Color.parseColor("#BBFBBF24")
                ) {
                    NovaMusicEngine.playFromQueue(this, recent, idx)
                }
            )
        }
        specs.add(
            MixCardSpec(
                title = "Favourite Mix",
                subtitle = "Open Collection",
                topIconKind = "star",
                topBadgeText = null,
                topColor = Color.parseColor("#FDE047"),
                artSource = null,
                fallbackRes = R.drawable.img_mix_card_bg,
                borderStart = Color.parseColor("#AA38BDF8"),
                borderEnd = Color.parseColor("#CCFBBF24")
            ) {
                openCollectionPage("FAVOURITES")
            }
        )
        renderModernHomeMusicCards(container, specs)
    }

    private fun populateMusicMixCarousel(
        container: LinearLayout,
        likedCount: Int,
        recentCount: Int,
        offlineCount: Int
    ) {
        val cArt = customArtPrefs()
        val roomBgRes = resources.getIdentifier("img_music_room_bg", "drawable", packageName)
        val specs = listOf(
            MixCardSpec(
                title = "Liked",
                subtitle = "$likedCount Songs",
                topIconKind = "heart_filled",
                topBadgeText = null,
                topColor = Color.parseColor("#F472B6"),
                artSource = cArt.getString("liked_card_bg", null),
                fallbackRes = R.drawable.img_music_cover_default,
                borderStart = Color.parseColor("#AA38BDF8"),
                borderEnd = Color.parseColor("#BBF472B6")
            ) {
                openCollectionPage("LIKED")
            },
            MixCardSpec(
                title = "Favourites",
                subtitle = "$recentCount Tracks",
                topIconKind = "star",
                topBadgeText = null,
                topColor = Color.parseColor("#FDE047"),
                artSource = cArt.getString("fav_card_bg", null),
                fallbackRes = R.drawable.img_mix_card_bg,
                borderStart = Color.parseColor("#AAFBBF24"),
                borderEnd = Color.parseColor("#BB38BDF8")
            ) {
                openCollectionPage("FAVOURITES")
            },
            MixCardSpec(
                title = "Offline",
                subtitle = "$offlineCount Ready",
                topIconKind = "download",
                topBadgeText = null,
                topColor = Color.parseColor("#4ADE80"),
                artSource = cArt.getString("offline_card_bg", null),
                fallbackRes = R.drawable.img_weather_card_bg,
                borderStart = Color.parseColor("#AA38BDF8"),
                borderEnd = Color.parseColor("#BB22C55E")
            ) {
                openCollectionPage("OFFLINE")
            },
            MixCardSpec(
                title = "Phone",
                subtitle = "${localSongsCache.size} Local",
                topIconKind = "phone",
                topBadgeText = null,
                topColor = Color.parseColor("#7DD3FC"),
                artSource = null,
                fallbackRes = R.drawable.img_hero_banner,
                borderStart = Color.parseColor("#AA38BDF8"),
                borderEnd = Color.parseColor("#AA818CF8")
            ) {
                if (localSongsCache.isNotEmpty()) openCollectionPage("LOCAL")
                else loadLocalSongsIntoUnifiedList(forceShow = true)
            },
            MixCardSpec(
                title = "Rooms",
                subtitle = "Live Sync",
                topIconKind = "music",
                topBadgeText = null,
                topColor = Color.parseColor("#38BDF8"),
                artSource = null,
                fallbackRes = if (roomBgRes != 0) roomBgRes else R.drawable.img_mix_card_bg,
                borderStart = Color.parseColor("#AA38BDF8"),
                borderEnd = Color.parseColor("#CCFBBF24")
            ) {
                openLiveRoomsAndRadio(0)
            }
        )

        // Render compact 62dp horizontal glass dock pills so Songs List sits high & prominent!
        container.removeAllViews()
        for (item in specs) {
            val card = FrameLayout(this).apply {
                layoutParams = LinearLayout.LayoutParams(dp(132), dp(62)).apply {
                    marginEnd = dp(8)
                }
                setOnClickListener { item.onClick() }
            }
            applyFlushRoundedCard(
                view = card,
                cornerDp = 15,
                startColor = item.borderStart,
                endColor = item.borderEnd,
                strokeDp = 1.2f,
                zeroPadding = true
            )
            val bgImg = ImageView(this).apply {
                layoutParams = FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT,
                    FrameLayout.LayoutParams.MATCH_PARENT
                )
                scaleType = ImageView.ScaleType.CENTER_CROP
            }
            loadArtSafe(bgImg, item.artSource, item.fallbackRes, 260, 130)

            val scrim = View(this).apply {
                layoutParams = FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT,
                    FrameLayout.LayoutParams.MATCH_PARENT
                )
                background = GradientDrawable(
                    GradientDrawable.Orientation.LEFT_RIGHT,
                    intArrayOf(Color.parseColor("#E6040C1E"), Color.parseColor("#B5040C1E"))
                )
            }

            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                layoutParams = FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT,
                    FrameLayout.LayoutParams.MATCH_PARENT
                )
                setPadding(dp(9), dp(6), dp(9), dp(6))
            }
            val iconCircle = FrameLayout(this).apply {
                layoutParams = LinearLayout.LayoutParams(dp(30), dp(30)).apply { marginEnd = dp(8) }
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(Color.parseColor("#CC040C1C"))
                    setStroke(dp(1), item.topColor)
                }
                addView(ImageView(this@MainActivity).apply {
                    layoutParams = FrameLayout.LayoutParams(dp(15), dp(15), Gravity.CENTER)
                    setImageDrawable(VectorGlyphDrawable(item.topIconKind ?: "music", item.topColor))
                })
            }
            val tCol = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            }
            tCol.addView(TextView(this).apply {
                text = item.title
                setTextColor(Color.WHITE)
                textSize = 12f
                setTypeface(null, Typeface.BOLD)
                maxLines = 1
                ellipsize = TextUtils.TruncateAt.END
            })
            tCol.addView(TextView(this).apply {
                text = item.subtitle
                setTextColor(Color.parseColor("#CBD5E1"))
                textSize = 9.5f
                maxLines = 1
            })
            row.addView(iconCircle)
            row.addView(tCol)

            card.addView(bgImg)
            card.addView(scrim)
            card.addView(row)
            applyTactileSpring(card, 0.95f)
            container.addView(card)
        }
    }

    /**
     * Brand-New Smoked-Glass Framed Music Cards for Home Tab (Matches NovaMusic's exact modern card UI!)
     */
    private fun renderModernHomeMusicCards(container: LinearLayout, specs: List<MixCardSpec>) {
        container.removeAllViews()
        for (item in specs) {
            val card = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                background = GradientDrawable().apply {
                    cornerRadius = dp(18).toFloat()
                    setColor(Color.parseColor("#12141B"))
                    setStroke(dp(1), Color.parseColor("#1BFFFFFF"))
                }
                setPadding(dp(8), dp(8), dp(8), dp(10))
                layoutParams = LinearLayout.LayoutParams(dp(138), ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                    marginEnd = dp(10)
                }
                setOnClickListener { item.onClick() }
            }
            applyTactileSpring(card, 0.95f)

            val artBox = FrameLayout(this).apply {
                layoutParams = LinearLayout.LayoutParams(dp(122), dp(122))
            }
            val img = ImageView(this).apply {
                layoutParams = FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT,
                    FrameLayout.LayoutParams.MATCH_PARENT
                )
                scaleType = ImageView.ScaleType.CENTER_CROP
            }
            clipViewRounded(img, 12)
            loadArtSafe(img, item.artSource, item.fallbackRes, 240, 240)
            artBox.addView(img)

            if (!item.topBadgeText.isNullOrBlank()) {
                artBox.addView(TextView(this).apply {
                    text = item.topBadgeText
                    setTextColor(Color.parseColor("#090D16"))
                    textSize = 8.2f
                    setTypeface(null, Typeface.BOLD)
                    letterSpacing = 0.06f
                    background = GradientDrawable().apply {
                        cornerRadius = dp(7).toFloat()
                        setColor(Color.parseColor("#E0F2FE"))
                    }
                    setPadding(dp(6), dp(2), dp(6), dp(2))
                    layoutParams = FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT,
                        Gravity.TOP or Gravity.START
                    ).apply { topMargin = dp(6); marginStart = dp(6) }
                })
            }

            // Sleek Floating Sky-Blue Play Circle at Bottom-Right of Cover
            val playDot = FrameLayout(this).apply {
                layoutParams = FrameLayout.LayoutParams(dp(26), dp(26), Gravity.BOTTOM or Gravity.END).apply {
                    marginEnd = dp(6); bottomMargin = dp(6)
                }
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(Color.parseColor("#EB38BDF8"))
                }
                addView(ImageView(this@MainActivity).apply {
                    layoutParams = FrameLayout.LayoutParams(dp(11), dp(11), Gravity.CENTER)
                    setImageResource(R.drawable.ic_play)
                    setColorFilter(Color.parseColor("#090A0D"))
                })
            }
            artBox.addView(playDot)
            card.addView(artBox)

            card.addView(TextView(this).apply {
                text = item.title
                setTextColor(Color.WHITE)
                textSize = 12.5f
                setTypeface(null, Typeface.BOLD)
                maxLines = 1
                ellipsize = TextUtils.TruncateAt.END
                setPadding(dp(2), dp(8), dp(2), 0)
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            })
            card.addView(TextView(this).apply {
                text = item.subtitle
                setTextColor(Color.parseColor("#8B92A5"))
                textSize = 10.5f
                maxLines = 1
                ellipsize = TextUtils.TruncateAt.END
                setPadding(dp(2), dp(2), dp(2), 0)
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            })
            container.addView(card)
        }
    }

    private fun renderFlushMixCards(container: LinearLayout, specs: List<MixCardSpec>, cardW: Int, cardH: Int) {
        container.removeAllViews()
        for (item in specs) {
            val card = FrameLayout(this).apply {
                layoutParams = LinearLayout.LayoutParams(dp(cardW), dp(cardH)).apply {
                    marginEnd = dp(10)
                }
                setOnClickListener { item.onClick() }
            }
            applyFlushRoundedCard(
                view = card,
                cornerDp = 16,
                startColor = item.borderStart,
                endColor = item.borderEnd,
                strokeDp = 1.4f,
                zeroPadding = true
            )

            val img = ImageView(this).apply {
                layoutParams = FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT,
                    FrameLayout.LayoutParams.MATCH_PARENT
                )
                scaleType = ImageView.ScaleType.CENTER_CROP
            }
            loadArtSafe(img, item.artSource, item.fallbackRes, 280, 320)

            val scrim = View(this).apply {
                layoutParams = FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT,
                    dp(62),
                    Gravity.BOTTOM
                )
                background = GradientDrawable(
                    GradientDrawable.Orientation.TOP_BOTTOM,
                    intArrayOf(Color.TRANSPARENT, Color.parseColor("#E0030A18"))
                )
            }

            val bottomRow = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.BOTTOM
                layoutParams = FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    Gravity.BOTTOM
                )
                setPadding(dp(9), dp(4), dp(8), dp(8))
            }

            val labelBox = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            }
            labelBox.addView(TextView(this).apply {
                text = item.title
                setTextColor(Color.WHITE)
                textSize = 12f
                setTypeface(null, Typeface.BOLD)
                maxLines = 1
                ellipsize = TextUtils.TruncateAt.END
            })
            labelBox.addView(TextView(this).apply {
                text = item.subtitle
                setTextColor(Color.parseColor("#CBD5E1"))
                textSize = 9.5f
                maxLines = 1
                ellipsize = TextUtils.TruncateAt.END
            })

            val arrowCircle = FrameLayout(this).apply {
                layoutParams = LinearLayout.LayoutParams(dp(22), dp(22)).apply { marginStart = dp(4) }
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(Color.parseColor("#99040C1C"))
                    setStroke(dp(1), Color.parseColor("#88FFFFFF"))
                }
                addView(ImageView(this@MainActivity).apply {
                    layoutParams = FrameLayout.LayoutParams(dp(12), dp(12), Gravity.CENTER)
                    setImageDrawable(VectorGlyphDrawable("chevron_right", Color.WHITE, 2.6f))
                })
            }

            bottomRow.addView(labelBox)
            bottomRow.addView(arrowCircle)

            card.addView(img)
            card.addView(scrim)
            card.addView(bottomRow)

            if (item.topIconKind != null) {
                val badgeCircle = FrameLayout(this).apply {
                    layoutParams = FrameLayout.LayoutParams(dp(26), dp(26), Gravity.TOP or Gravity.END).apply {
                        topMargin = dp(7)
                        marginEnd = dp(7)
                    }
                    background = GradientDrawable().apply {
                        shape = GradientDrawable.OVAL
                        setColor(Color.parseColor("#B8040C1C"))
                        setStroke(dp(1), item.topColor)
                    }
                    addView(ImageView(this@MainActivity).apply {
                        layoutParams = FrameLayout.LayoutParams(dp(14), dp(14), Gravity.CENTER)
                        setImageDrawable(VectorGlyphDrawable(item.topIconKind, item.topColor))
                    })
                }
                card.addView(badgeCircle)
            } else if (!item.topBadgeText.isNullOrBlank()) {
                val bTv = TextView(this).apply {
                    text = item.topBadgeText
                    setTextColor(item.topColor)
                    textSize = 8f
                    setTypeface(null, Typeface.BOLD)
                    background = GradientDrawable().apply {
                        cornerRadius = dp(8).toFloat()
                        setColor(Color.parseColor("#B8040C1C"))
                        setStroke(dp(1), item.topColor)
                    }
                    setPadding(dp(5), dp(2), dp(5), dp(2))
                    layoutParams = FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT,
                        Gravity.TOP or Gravity.END
                    ).apply {
                        topMargin = dp(7)
                        marginEnd = dp(7)
                    }
                }
                card.addView(bTv)
            }

            container.addView(card)
        }
    }
    private fun updateAllPlayerViews(track: NovaTrack?, playing: Boolean) {
        val loading = NovaMusicEngine.isLoading
        val title = track?.title ?: "Nothing Playing"
        val artist = if (loading) "Buffering audio stream..." else (track?.artist ?: "Tap any song below to play")
        val playIcon = if (playing) R.drawable.ic_pause else R.drawable.ic_play
        val isCachedOffline = track != null && !track.isLocal && NovaMusicEngine.isTrackCachedOffline(this, track)

        tvMiniTitle.text = title
        tvMiniArtist.text = artist
        btnMiniPlayPause.setImageResource(playIcon)
        miniLoadingSpinner?.visibility = if (loading) View.VISIBLE else View.GONE

        val nextAlpha = if (loading) 0.45f else 1.0f
        findViewById<View>(R.id.btnMiniNext)?.alpha = nextAlpha
        findViewById<View>(R.id.btnFullNext)?.alpha = nextAlpha
        findViewById<View>(R.id.btnFullPrev)?.alpha = nextAlpha

        tvFullPlayerTitle.text = title
        tvFullPlayerArtist.text = track?.artist ?: "Tap any song below to play"
        btnFullPlayPause.setImageResource(playIcon)
        fullLoadingPill?.visibility = if (loading) View.VISIBLE else View.GONE

        tvFullPlayerBadge.text = when {
            track == null -> "NOVAMUSIC"
            loading -> "LOADING TRACK..."
            track.isLocal -> "PLAYING • LOCAL LIBRARY"
            isCachedOffline -> "PLAYING • OFFLINE CACHED"
            else -> "PLAYING • ONLINE STREAM"
        }
        btnFullPlayerLike.text = if (track != null && prefs.isTrackLiked(track.id)) "♥" else "♡"
        btnFullDownloadDevice?.visibility = if (track != null && !track.isLocal) View.VISIBLE else View.GONE

        val artSource = resolveTrackArtSource(track)
        loadArtSafe(ivMiniArt, artSource, R.drawable.img_music_cover_default, 140, 140)
        loadArtSafe(ivFullPlayerArt, artSource, R.drawable.img_music_cover_default, 600, 600)

        val tasteLabel = NovaSpotifyTasteEngine.getTasteBadgeText(this)
        tvFullTastePill?.text = tasteLabel
        if (NovaLiveHub.getActiveRoom() == null) {
            tvMusicLiveRoomBadge?.text = tasteLabel
        }
        syncShuffleRepeatUi()
        updateSleepTimerPill()
        updateCenterVinylAnimation(playing)
        updateMiniPlayerVisibility()
    }

    private fun updateMiniPlayerVisibility() {
        val hasTrack = NovaMusicEngine.currentTrack != null
        if (hasTrack && fullPlayerOverlay.visibility != View.VISIBLE && currentTab != 2) {
            miniPlayerBar.translationX = 0f
            miniPlayerBar.alpha = 1f
            miniPlayerBar.visibility = View.VISIBLE
        } else {
            miniPlayerBar.visibility = View.GONE
        }
    }

    private fun openFullPlayerOverlay() {
        ensureSpotifyMusicUi()?.let { sp ->
            sp.openNowPlaying()
            return
        }
        if (fullPlayerOverlay.visibility == View.VISIBLE) return
        updateAllPlayerViews(NovaMusicEngine.currentTrack, NovaMusicEngine.isPlaying)
        fullPlayerOverlay.visibility = View.VISIBLE
        miniPlayerBar.visibility = View.GONE
        fullPlayerCard.translationY = resources.displayMetrics.heightPixels * 0.25f
        fullPlayerCard.alpha = 0f
        fullPlayerCard.animate().translationY(0f).alpha(1f).setDuration(220L).setInterpolator(DecelerateInterpolator()).start()
        mainHandler.removeCallbacks(musicSeekTicker)
        mainHandler.post(musicSeekTicker)
    }

    private fun closeFullPlayerOverlay() {
        if (fullPlayerOverlay.visibility != View.VISIBLE) return
        fullPlayerCard.animate()
            .translationY(resources.displayMetrics.heightPixels * 0.25f)
            .alpha(0f)
            .setDuration(170L)
            .withEndAction {
                fullPlayerOverlay.visibility = View.GONE
                updateMiniPlayerVisibility()
            }
            .start()
    }

    private fun showCustomMusicApiDialog() {
        if (!NovaCloudHub.isCurrentUserAdmin()) {
            Toast.makeText(this, "Admin access required", Toast.LENGTH_SHORT).show()
            return
        }
        val activeUrl = NovaMusicEngine.getActiveGlobalApiUrl(this)
        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(14), dp(20), dp(8))
        }
        val info = TextView(this).apply {
            text = "Admin Global Music API: Any verified URL you save here syncs via Firebase to EVERY user's app in real time."
            textSize = 12f
        }
        val etUrl = EditText(this).apply {
            hint = "https://saavn.dev"
            setText(activeUrl)
            setSingleLine(true)
        }
        val tvTestStatus = TextView(this).apply {
            text = if (activeUrl.isBlank()) "Active Globally: Built-in Default Mirrors" else "Active Globally: $activeUrl"
            textSize = 12f
            setPadding(0, dp(8), 0, 0)
        }
        layout.addView(info)
        layout.addView(etUrl)
        layout.addView(tvTestStatus)

        val dlg = AlertDialog.Builder(this)
            .setTitle("Global Music API (Admin)")
            .setView(layout)
            .setPositiveButton("Test & Push to All Users", null)
            .setNeutralButton("Reset Default (All)") { _, _ ->
                NovaMusicEngine.publishGlobalApiMirror(this, "") { _, msg ->
                    Toast.makeText(this, msg, Toast.LENGTH_LONG).show()
                }
            }
            .setNegativeButton("Close", null)
            .create()

        dlg.setOnShowListener {
            dlg.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                val url = etUrl.text.toString().trim()
                if (url.isEmpty()) {
                    NovaMusicEngine.publishGlobalApiMirror(this, "") { _, msg ->
                        tvTestStatus.text = msg
                        Toast.makeText(this, msg, Toast.LENGTH_LONG).show()
                    }
                    return@setOnClickListener
                }
                tvTestStatus.text = "Testing API connection..."
                NovaMusicEngine.testApiMirror(url) { ok, msg ->
                    tvTestStatus.text = msg
                    if (ok) {
                        NovaMusicEngine.publishGlobalApiMirror(this, url) { _, pubMsg ->
                            tvTestStatus.text = pubMsg
                            Toast.makeText(this, pubMsg, Toast.LENGTH_LONG).show()
                        }
                    }
                }
            }
        }
        dlg.show()
    }

    // ================= LEGACY STUDY LISTENERS (KEPT SAFE FOR XML) =================

    private fun setupStudyListeners() {
        btnModeBoard.setOnClickListener { applyAppMode(PrefsManager.MODE_BOARD) }
        btnModeMedical.setOnClickListener { applyAppMode(PrefsManager.MODE_MEDICAL) }
        findViewById<View>(R.id.btnStudyOpenPdf)?.setOnClickListener { pdfLibraryPicker.launch(arrayOf("application/pdf")) }
        findViewById<View>(R.id.btnStudyResumePdf)?.setOnClickListener { launchPdfReader(resumeLast = true) }
        findViewById<View>(R.id.btnPickStudyApps)?.setOnClickListener { showStudyAppsPickerDialog() }
        findViewById<View>(R.id.btnGrantUsageStudy)?.setOnClickListener { openUsageAccessSettings() }
        btnGoal2h.setOnClickListener { setDailyGoal(120) }
        btnGoal4h.setOnClickListener { setDailyGoal(240) }
        btnGoal6h.setOnClickListener { setDailyGoal(360) }
        findViewById<View>(R.id.btnAddExamAlert)?.setOnClickListener { showAddExamSheetDialog() }
        btnMedicalCalc.setOnClickListener { showMedicalCalculatorDialog() }
        btnSubAll.setOnClickListener { selectSubject("ALL") }
        btnSub1.setOnClickListener { selectSubject(if (isMedicalMode()) "LAB" else "PHY") }
        btnSub2.setOnClickListener { selectSubject(if (isMedicalMode()) "RX" else "CHEM") }
        btnSub3.setOnClickListener { selectSubject(if (isMedicalMode()) "CALC" else "MATH") }
    }

    // ================= SETTINGS TAB LISTENERS =================

    private fun setupSettingsListeners() {
        findViewById<View>(R.id.btnChangeAppBg)?.setOnClickListener {
            pickingMode = "app_bg"
            mediaPicker.launch(arrayOf("image/*"))
        }
        findViewById<View>(R.id.btnChangeHeroBg)?.setOnClickListener {
            pickingMode = "hero_bg"
            mediaPicker.launch(arrayOf("image/*"))
        }
        findViewById<View>(R.id.btnChangeWeatherBg)?.setOnClickListener {
            pickingMode = "weather_bg"
            mediaPicker.launch(arrayOf("image/*"))
        }
        findViewById<View>(R.id.btnChangeMusicBg)?.setOnClickListener {
            pickingMode = "music_cover_bg"
            mediaPicker.launch(arrayOf("image/*"))
        }
        findViewById<View>(R.id.btnResetAppPhotos)?.setOnClickListener {
            prefs.bgAppPhotoUri = null
            prefs.heroBannerPhotoUri = null
            prefs.weatherCardPhotoUri = null
            prefs.defaultMusicCoverUri = null
            customArtPrefs().edit().clear().apply()
            loadAppArtwork()
            refreshMusicStatsAndCarousels(force = true)
            Toast.makeText(this, "All default high-res artworks restored", Toast.LENGTH_SHORT).show()
        }

        switchAutoBoot.setOnCheckedChangeListener { _, isChecked ->
            prefs.autoStartOnBoot = isChecked
        }

        findViewById<View>(R.id.btnSaveCity)?.setOnClickListener {
            val city = etManualCity.text.toString().trim()
            prefs.manualCity = city
            if (city.isNotEmpty()) tvHomeCity.text = "Syncing $city..."
            fetchAndDisplayWeather(showErrorToast = city.isNotEmpty())
            notifyOverlayRefresh()
            Toast.makeText(
                this,
                if (city.isEmpty()) "Auto GPS/IP Weather enabled" else "Searching $city...",
                Toast.LENGTH_SHORT
            ).show()
        }

        findViewById<View>(R.id.btnClearCity)?.setOnClickListener {
            etManualCity.setText("")
            prefs.manualCity = ""
            fetchAndDisplayWeather()
            notifyOverlayRefresh()
            Toast.makeText(this, "Switched to Auto GPS/IP Weather", Toast.LENGTH_SHORT).show()
        }

        findViewById<View>(R.id.btnPickDevPhoto)?.setOnClickListener {
            pickingMode = "dev_photo"
            mediaPicker.launch(arrayOf("image/*"))
        }

        findViewById<View>(R.id.btnSaveDevProfile)?.setOnClickListener {
            val enteredName = etDevName.text.toString().trim()
            prefs.devName = enteredName
            WidgetRefreshHelper.setCustomDisplayName(this, enteredName)
            prefs.devHandle = etDevHandle.text.toString()
            prefs.devBio = etDevBio.text.toString()
            renderDeveloperProfile()
            refreshWidgetsAsync(force = true)
            Toast.makeText(this, "Name updated on Home, Google & Greetings widgets!", Toast.LENGTH_SHORT).show()
        }
    }

    // ================= DIALOGS & HELPERS =================

    private fun showStudyAppsPickerDialog() {
        val options = listOf(
            "Google Gemini" to "com.google.android.apps.bard",
            "Google App" to "com.google.android.googlequicksearchbox",
            "Arivihan" to "com.arivihan.app",
            "Arivihan Student" to "com.arivihan.student",
            "YouTube" to "com.google.android.youtube",
            "Chrome Browser" to "com.android.chrome",
            "Physics Wallah" to "xyz.penpencil.physicswala",
            "ChatGPT" to "com.openai.chatgpt",
            "Telegram" to "org.telegram.messenger"
        )
        val saved = prefs.trackedStudyPackages.toMutableSet()
        val labels = options.map { it.first }.toTypedArray()
        val checked = options.map { saved.contains(it.second) }.toBooleanArray()

        AlertDialog.Builder(this)
            .setTitle("Select Study Apps to Auto-Track")
            .setMultiChoiceItems(labels, checked) { _, which, isChecked ->
                val pkg = options[which].second
                if (isChecked) saved.add(pkg) else saved.remove(pkg)
            }
            .setPositiveButton("Save") { _, _ ->
                prefs.trackedStudyPackages = saved
                syncUiState()
                refreshWidgetsAsync()
                Toast.makeText(this, "Study app tracker updated", Toast.LENGTH_SHORT).show()
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun showAddExamSheetDialog() {
        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(14), dp(20), dp(8))
        }
        val etSub = EditText(this).apply {
            hint = "Subject / Paper Name (e.g. Physics Paper 1)"
        }
        val cal = Calendar.getInstance().apply {
            add(Calendar.DAY_OF_YEAR, 1)
            set(Calendar.HOUR_OF_DAY, 8)
            set(Calendar.MINUTE, 30)
            set(Calendar.SECOND, 0)
        }
        val btnDateTime = Button(this).apply {
            text = "Pick Date & Time: ${SimpleDateFormat("d MMM, h:mm a", Locale.ENGLISH).format(cal.time)}"
            isAllCaps = false
            setOnClickListener {
                DatePickerDialog(
                    this@MainActivity,
                    { _, y, m, d ->
                        cal.set(Calendar.YEAR, y)
                        cal.set(Calendar.MONTH, m)
                        cal.set(Calendar.DAY_OF_MONTH, d)
                        TimePickerDialog(
                            this@MainActivity,
                            { _, hr, min ->
                                cal.set(Calendar.HOUR_OF_DAY, hr)
                                cal.set(Calendar.MINUTE, min)
                                text = "Date & Time: ${SimpleDateFormat("d MMM, h:mm a", Locale.ENGLISH).format(cal.time)}"
                            },
                            cal.get(Calendar.HOUR_OF_DAY),
                            cal.get(Calendar.MINUTE),
                            false
                        ).show()
                    },
                    cal.get(Calendar.YEAR),
                    cal.get(Calendar.MONTH),
                    cal.get(Calendar.DAY_OF_MONTH)
                ).show()
            }
        }
        layout.addView(etSub)
        layout.addView(btnDateTime)

        AlertDialog.Builder(this)
            .setTitle("Add Exam Date-Sheet Alert")
            .setView(layout)
            .setPositiveButton("Schedule Alert") { _, _ ->
                val sub = etSub.text.toString().trim()
                if (sub.isEmpty()) {
                    Toast.makeText(this, "Enter subject name", Toast.LENGTH_SHORT).show()
                    return@setPositiveButton
                }
                val newItem = ExamSheetItem(
                    id = (System.currentTimeMillis() % 100000).toInt() + 800,
                    subject = sub,
                    dateMillis = cal.timeInMillis,
                    timeText = SimpleDateFormat("h:mm a", Locale.ENGLISH).format(cal.time),
                    note = "",
                    remindBeforeMinutes = 60
                )
                val list = prefs.getExamSheetList().toMutableList()
                list.add(newItem)
                prefs.saveExamSheetList(list)
                ExamReminderManager.scheduleExamReminder(this, newItem)
                if (NovaCloudHub.isCurrentUserAdmin()) {
                    NovaCloudHub.addGlobalExamDate(sub, cal.timeInMillis) { _, _ -> }
                }
                renderHomeExamSheetList(force = true)
                Toast.makeText(this, "24H Live Countdown synced for $sub", Toast.LENGTH_LONG).show()
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun showMedicalCalculatorDialog() {
        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(14), dp(20), dp(8))
        }
        val etWeight = EditText(this).apply {
            hint = "Weight in kg (for BMI)"
            inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL
        }
        val etHeight = EditText(this).apply {
            hint = "Height in cm (for BMI)"
            inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL
        }
        val etVol = EditText(this).apply {
            hint = "IV Volume in mL (for Drip Rate)"
            inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL
        }
        val etHrs = EditText(this).apply {
            hint = "Infusion Time in hours (20 gtt/mL)"
            inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL
        }
        val tvOut = TextView(this).apply {
            text = "Enter values and tap Calculate"
            textSize = 13f
            setPadding(0, dp(10), 0, 0)
        }
        layout.addView(etWeight)
        layout.addView(etHeight)
        layout.addView(etVol)
        layout.addView(etHrs)
        layout.addView(tvOut)

        val dlg = AlertDialog.Builder(this)
            .setTitle("Medical Quick Calculator")
            .setView(layout)
            .setPositiveButton("Calculate", null)
            .setNegativeButton("Close", null)
            .create()

        dlg.setOnShowListener {
            dlg.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                val sb = StringBuilder()
                val w = etWeight.text.toString().toDoubleOrNull()
                val hCm = etHeight.text.toString().toDoubleOrNull()
                if (w != null && hCm != null && hCm > 0.0) {
                    val hM = hCm / 100.0
                    val bmi = w / (hM * hM)
                    val cat = when {
                        bmi < 18.5 -> "Underweight"
                        bmi < 25.0 -> "Normal"
                        bmi < 30.0 -> "Overweight"
                        else -> "Obese"
                    }
                    sb.append(String.format(Locale.ENGLISH, "BMI: %.1f (%s)\n", bmi, cat))
                }
                val vol = etVol.text.toString().toDoubleOrNull()
                val hrs = etHrs.text.toString().toDoubleOrNull()
                if (vol != null && hrs != null && hrs > 0.0) {
                    val gttMin = (vol * 20.0) / (hrs * 60.0)
                    sb.append(String.format(Locale.ENGLISH, "IV Drip Rate (20 gtt/mL): %.1f drops/min", gttMin))
                }
                tvOut.text = if (sb.isEmpty()) "Please enter valid numbers." else sb.toString()
            }
        }
        dlg.show()
    }
    // ================= WIDGET LAUNCH HANDLERS =================

    private fun handleWidgetLaunchIntent(intent: Intent?) {
        val incomingData = intent?.data
        if (incomingData != null) {
            val scheme = incomingData.scheme?.lowercase(Locale.ENGLISH) ?: ""
            val host = incomingData.host?.lowercase(Locale.ENGLISH) ?: ""
            val path = incomingData.path ?: ""

            // 1. Direct Shared PYQ / Important PDF Deep-Link -> opens that exact PDF inside NovaPulse!
            val sharedPyq = NovaPyqHub.extractPyqIdFromUri(incomingData)
            if (sharedPyq != null) {
                intent.data = null
                if (!NovaCloudHub.isSignedIn()) {
                    pendingSharedPyqDeepLink = sharedPyq
                    Toast.makeText(this, "Sign in with Google to open the shared PDF!", Toast.LENGTH_LONG).show()
                } else {
                    switchTab(1)
                    NovaPyqHub.openSharedPdfById(this, sharedPyq.first, sharedPyq.second)
                }
                return
            }

            // 1a. Direct Return-to-App Quiz Sync Deep-Link (novapulse://quiz?quiz_sync=1&score=... OR https://...?quiz_sync=1)
            // System quiz sync deep-links removed in OMEGA-22

            // 1b. Shared Music Playlist Deep-Link (novapulse://playlist?id=... OR https://getnovapulse.vercel.app/?playlist=...)
            val plCodeParam = incomingData.getQueryParameter("playlist")
                ?: if (scheme == "novapulse" && host == "playlist") incomingData.getQueryParameter("id") else null
            if (!plCodeParam.isNullOrBlank()) {
                intent.data = null
                switchTab(2)
                ensureSpotifyMusicUi()?.importAndOpenSharedPlaylist(plCodeParam)
                return
            }

            // 2. Live Music Room Invite Link (strictly requires room scheme/path/query so PYQ links never collide!)
            val hasRoomQuery = !incomingData.getQueryParameter("room").isNullOrBlank()
            val isRoomLink = (scheme == "novapulse" && host == "room") ||
                (host == "novapulse.app" && path.startsWith("/room/")) ||
                ((host == "getnovapulse.vercel.app" || host == "darkeio6307.github.io") && hasRoomQuery)
            if (isRoomLink) {
                intent.data = null
                val rawLink = incomingData.toString()
                openLiveRoomsAndRadio(0)
                NovaLiveHub.joinRoomByInviteInput(this, rawLink) { _, msg ->
                    Toast.makeText(this, msg, Toast.LENGTH_LONG).show()
                }
                return
            }
        }

        val actionTag = intent?.getStringExtra(WidgetRefreshHelper.EXTRA_WIDGET_ACTION) ?: return
        intent.removeExtra(WidgetRefreshHelper.EXTRA_WIDGET_ACTION)

        when (actionTag) {
            WidgetRefreshHelper.ACTION_OPEN_CLOCK -> openSystemClockApp()
            WidgetRefreshHelper.ACTION_OPEN_WEATHER -> {
                switchTab(0)
                fetchAndDisplayWeather()
                showDetailedWeatherDialog()
            }
            WidgetRefreshHelper.ACTION_OPEN_PHONE_WEATHER -> openSystemWeatherApp()
            WidgetRefreshHelper.ACTION_OPEN_STUDY_HUB -> switchTab(3)
            WidgetRefreshHelper.ACTION_OPEN_HOME -> switchTab(0)
            WidgetRefreshHelper.ACTION_OPEN_MUSIC -> switchTab(2)
            WidgetRefreshHelper.ACTION_OPEN_NOTES -> {
                switchTab(5)
                etQuickNote.requestFocus()
            }
            WidgetRefreshHelper.ACTION_OPEN_SIGNATURE -> {
                switchTab(5)
                etSigName.requestFocus()
            }
            WidgetRefreshHelper.ACTION_OPEN_PHOTO -> {
                switchTab(5)
                pickingMode = "widget_photo"
                mediaPicker.launch(arrayOf("image/*"))
            }
            WidgetRefreshHelper.ACTION_OPEN_SOCIAL -> {
                if (!UsageTrackerManager.hasUsageAccessPermission(this)) {
                    openUsageAccessSettings()
                } else {
                    switchTab(5)
                    etSocialChatLabel.requestFocus()
                }
            }
            WidgetRefreshHelper.ACTION_OPEN_GOOGLE_SEARCH -> openGoogleAction("search")
            WidgetRefreshHelper.ACTION_OPEN_GOOGLE_VOICE -> openGoogleAction("voice")
            WidgetRefreshHelper.ACTION_OPEN_GOOGLE_LENS -> openGoogleAction("lens")
            WidgetRefreshHelper.ACTION_OPEN_ID_EDITOR -> {
                switchTab(5)
                mainHandler.postDelayed({
                    if (!isFinishing && !isDestroyed) {
                        NovaPremiumWidgetsHub.showCustomIdEditorDialog(this) {
                            refreshWidgetsAsync(force = true)
                        }
                    }
                }, 180L)
            }
        }
    }

    private fun tryStartExportedExternalIntent(intent: Intent): Boolean {
        return try {
            val resolved = packageManager.resolveActivity(intent, 0) ?: return false
            if (resolved.activityInfo?.exported != true) return false
            startActivity(intent)
            true
        } catch (_: Throwable) {
            false
        }
    }

    private fun finishRelaySafely() {
        // Delay finish slightly so Android 14/15 never tears down the newly launched Google Voice/Lens window!
        mainHandler.postDelayed({
            if (!isFinishing && !isDestroyed) {
                try {
                    finish()
                } catch (_: Throwable) {
                }
            }
        }, 650L)
    }

    private fun openGoogleAction(mode: String) {
        val done = launchGoogleExternalDirect(mode)
        if (done) {
            try { moveTaskToBack(true) } catch (_: Throwable) {}
        }
    }

    private fun openSystemClockApp() {
        val clockPkgs = listOf(
            "com.transsion.deskclock",
            "com.google.android.deskclock",
            "com.android.deskclock",
            "com.sec.android.app.clockpackage",
            "com.coloros.alarmclock",
            "com.oneplus.deskclock"
        )
        for (pkg in clockPkgs) {
            val launch = packageManager.getLaunchIntentForPackage(pkg)
            if (launch != null) {
                launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                startActivity(launch)
                finishRelaySafely()
                return
            }
        }
        try {
            startActivity(Intent(AlarmClock.ACTION_SHOW_ALARMS).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) })
            finishRelaySafely()
            return
        } catch (_: Exception) {
        }
        Toast.makeText(this, "Could not open Clock app", Toast.LENGTH_SHORT).show()
    }

    private fun openSystemWeatherApp() {
        val weatherPkgs = listOf(
            "com.transsion.weatherservice",
            "com.transsion.weather",
            "com.rlk.weathers",
            "com.google.android.apps.weather",
            "com.miui.weather2",
            "com.sec.android.daemonapp",
            "com.coloros.weather2",
            "com.coloros.weather.service",
            "com.vivo.weather"
        )
        for (pkg in weatherPkgs) {
            val launch = packageManager.getLaunchIntentForPackage(pkg)
            if (launch != null) {
                launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                startActivity(launch)
                finishRelaySafely()
                return
            }
        }
        val googleWeather = Intent(Intent.ACTION_VIEW, Uri.parse("dynact://velour/weather/ProxyActivity")).apply {
            setPackage("com.google.android.googlequicksearchbox")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        if (tryStartExportedExternalIntent(googleWeather)) {
            finishRelaySafely()
            return
        }
        try {
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com/search?q=weather")).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            })
            finishRelaySafely()
        } catch (_: Exception) {
            Toast.makeText(this, "Could not open Weather app", Toast.LENGTH_SHORT).show()
        }
    }

    private fun launchPdfReader(resumeLast: Boolean) {
        if (resumeLast && !prefs.lastPdfUri.isNullOrBlank()) {
            val cleanTitle = NovaPyqHub.resolveDisplayTitleForUri(this, prefs.lastPdfUri, prefs.lastPdfTitle)
            val i = Intent(this, PdfReaderActivity::class.java).apply {
                putExtra(PdfReaderActivity.EXTRA_PDF_URI, prefs.lastPdfUri)
                putExtra(PdfReaderActivity.EXTRA_PDF_TITLE, cleanTitle)
            }
            startActivity(i)
        } else {
            pdfLibraryPicker.launch(arrayOf("application/pdf"))
        }
    }

    // ================= STATE SYNC & HELPERS =================

    private fun isMedicalMode(): Boolean = prefs.appMode == PrefsManager.MODE_MEDICAL

    private fun applyAppMode(mode: String) {
        prefs.appMode = mode
        selectedSubject = "ALL"
        if (mode == PrefsManager.MODE_MEDICAL && prefs.boardExamTitle == "UP Board Class 12 Exam") {
            prefs.boardExamTitle = "B.Sc. Semester / Viva Exam"
            etExamTitle.setText(prefs.boardExamTitle)
        } else if (mode == PrefsManager.MODE_BOARD && prefs.boardExamTitle == "B.Sc. Semester / Viva Exam") {
            prefs.boardExamTitle = "UP Board Class 12 Exam"
            etExamTitle.setText(prefs.boardExamTitle)
        }
        syncUiState()
        refreshWidgetsAsync()
        Toast.makeText(
            this,
            if (mode == PrefsManager.MODE_MEDICAL) "Switched to Medical / B.Sc. Mode" else "Switched to Board Mode",
            Toast.LENGTH_SHORT
        ).show()
    }

    private fun setWidgetTheme(style: String) {
        prefs.themeStyle = style
        lastCountdownCacheKey = ""
        updateThemeChips()
        syncUiState()
        refreshWidgetsAsync()
        Toast.makeText(this, "Neon theme updated", Toast.LENGTH_SHORT).show()
    }

    private fun updateThemeChips() {
        val t = prefs.themeStyle
        styleChip(btnThemeBlueGold, t == PrefsManager.THEME_BLUE_GOLD)
        styleChip(btnThemeEmerald, t == PrefsManager.THEME_EMERALD_CYAN)
        styleChip(btnThemeRose, t == PrefsManager.THEME_ROSE_VIOLET)
    }

    private fun setShrinkDelay(sec: Int) {
        prefs.autoShrinkSeconds = sec
        updateShrinkChips()
        notifyOverlayRefresh()
    }

    private fun updateShrinkChips() {
        val sec = prefs.autoShrinkSeconds
        styleChip(btnShrink5, sec == 5)
        styleChip(btnShrink10, sec == 10)
        styleChip(btnShrink20, sec == 20)
    }

    private fun setDailyGoal(minutes: Int) {
        prefs.dailyGoalMinutes = minutes
        syncUiState()
        refreshWidgetsAsync()
    }

    private fun selectSubject(sub: String) {
        selectedSubject = sub
        val med = isMedicalMode()
        styleChip(btnSubAll, sub == "ALL")
        styleChip(btnSub1, sub == (if (med) "LAB" else "PHY"))
        styleChip(btnSub2, sub == (if (med) "RX" else "CHEM"))
        styleChip(btnSub3, sub == (if (med) "CALC" else "MATH"))
        tvHubFormulaResult.text = PrefsManager.searchFormulas(etHubFormulaSearch.text.toString(), selectedSubject, med)
    }

    private fun styleChip(view: TextView, active: Boolean) {
        view.background = GradientDrawable().apply {
            cornerRadius = dp(12).toFloat()
            setColor(Color.parseColor(if (active) "#2638BDF8" else "#181B24"))
            setStroke(dp(1), Color.parseColor(if (active) "#8838BDF8" else "#1EFFFFFF"))
        }
        view.setTextColor(Color.parseColor(if (active) "#7DD3FC" else "#CBD5E1"))
    }

    private fun fetchAndDisplayWeather(showErrorToast: Boolean = false) {
        if (!showErrorToast) prefs.getCachedWeather()?.let { bindWeatherUi(it) }
        weatherManager.fetchRealTimeWeather { fresh ->
            if (!uiInitialized || isFinishing || isDestroyed) return@fetchRealTimeWeather
            if (fresh != null) {
                bindWeatherUi(fresh)
                refreshWidgetsAsync()
                NovaCloudHub.checkAndNotifyBadWeather(this, fresh, forceTest = false)
                if (showErrorToast) Toast.makeText(this, "Weather updated: ${fresh.cityName}", Toast.LENGTH_SHORT).show()
            } else if (showErrorToast) {
                Toast.makeText(this, "City not found. Check spelling (e.g. Lakhimpur Kheri)", Toast.LENGTH_LONG).show()
                prefs.getCachedWeather()?.let { bindWeatherUi(it) }
            }
        }
    }

    private fun bindWeatherUi(w: WeatherData) {
        homeWeatherIcon.updateWeather(w.weatherCode, w.isDay)
        tvHomeTemp.text = "${w.tempC}°C"
        tvHomeCity.text = w.cityName
        tvHomeWeatherSub.text = WeatherManager.describeCode(w.weatherCode)
    }

    private data class DailyWeatherItem(
        val dayLabel: String,
        val weatherCode: Int,
        val minC: Int,
        val maxC: Int,
        val rainPct: Int,
        val uvMax: Float,
        val windMaxKmh: Int
    )

    private data class HourlyWeatherItem(
        val hourLabel: String,
        val tempC: Int,
        val weatherCode: Int,
        val rainPct: Int,
        val isDay: Boolean
    )

    private data class FullWeatherBundle(
        val cityName: String,
        val tempC: Int,
        val feelsLikeC: Int,
        val weatherCode: Int,
        val isDay: Boolean,
        val humidityPct: Int,
        val dewPointC: Int,
        val windKmh: Int,
        val windDirCompass: String,
        val windGustKmh: Int,
        val cloudCoverPct: Int,
        val pressureHpa: Int,
        val visibilityKm: Float,
        val precipMm: Float,
        val uvNow: Float,
        val sunriseLabel: String,
        val sunsetLabel: String,
        val daylightLabel: String,
        val daylightProgressPct: Int,
        val usAqi: Int,
        val pm25: Float,
        val pm10: Float,
        val no2: Float,
        val ozone: Float,
        val hourly: List<HourlyWeatherItem>,
        val daily: List<DailyWeatherItem>
    )

    private fun compassFromDegrees(deg: Double): String {
        val dirs = arrayOf("N", "NE", "E", "SE", "S", "SW", "W", "NW")
        val idx = (kotlin.math.round(((deg % 360.0) + 360.0) % 360.0 / 45.0).toInt()) % 8
        return dirs[idx]
    }

    private fun formatIsoClockShort(iso: String): String {
        return try {
            val tPart = iso.substringAfter("T", "")
            val parts = tPart.split(":")
            val hr = parts.getOrNull(0)?.toIntOrNull() ?: return "--:--"
            val mn = parts.getOrNull(1)?.toIntOrNull() ?: 0
            val ampm = if (hr >= 12) "PM" else "AM"
            val h12 = when { hr == 0 -> 12; hr > 12 -> hr - 12; else -> hr }
            String.format(Locale.ENGLISH, "%d:%02d %s", h12, mn, ampm)
        } catch (_: Throwable) { "--:--" }
    }

    private fun fetchFullWeatherBundleAsync(cityHint: String, onResult: (FullWeatherBundle?) -> Unit) {
        bgUiExecutor.execute {
            var result: FullWeatherBundle? = null
            try {
                var lat = 27.9462
                var lon = 80.7787
                var resolvedCity = cityHint.trim().ifBlank { "Lucknow" }

                if (resolvedCity.isNotBlank()) {
                    var gConn: HttpURLConnection? = null
                    try {
                        val enc = URLEncoder.encode(resolvedCity, "UTF-8")
                        val gUrl = "https://geocoding-api.open-meteo.com/v1/search?name=$enc&count=1&language=en&format=json"
                        gConn = (URL(gUrl).openConnection() as HttpURLConnection).apply {
                            requestMethod = "GET"; connectTimeout = 4500; readTimeout = 4500
                        }
                        if (gConn.responseCode in 200..299) {
                            val res = JSONObject(gConn.inputStream.bufferedReader().use { it.readText() })
                                .optJSONArray("results")?.optJSONObject(0)
                            if (res != null) {
                                lat = res.optDouble("latitude", lat)
                                lon = res.optDouble("longitude", lon)
                                val nm = res.optString("name", "")
                                if (nm.isNotBlank()) resolvedCity = nm
                            }
                        }
                    } catch (_: Throwable) {
                    } finally {
                        try { gConn?.disconnect() } catch (_: Throwable) {}
                    }
                }

                // 1. Fetch FULL Open-Meteo Forecast (Current + 24H Hourly + 7-Day Daily + UV + Pressure + Dew Point + Visibility + Sunrise/Sunset)
                var forecastJson: JSONObject? = null
                var wConn: HttpURLConnection? = null
                try {
                    val fUrl = "https://api.open-meteo.com/v1/forecast?latitude=$lat&longitude=$lon" +
                        "&current=temperature_2m,relative_humidity_2m,apparent_temperature,is_day,precipitation,rain,weather_code,cloud_cover,pressure_msl,wind_speed_10m,wind_direction_10m,wind_gusts_10m,dew_point_2m,visibility" +
                        "&hourly=temperature_2m,weather_code,precipitation_probability,uv_index,is_day" +
                        "&daily=weather_code,temperature_2m_max,temperature_2m_min,sunrise,sunset,daylight_duration,uv_index_max,precipitation_probability_max,wind_speed_10m_max" +
                        "&timezone=auto&forecast_days=7"
                    wConn = (URL(fUrl).openConnection() as HttpURLConnection).apply {
                        requestMethod = "GET"; connectTimeout = 6000; readTimeout = 6000
                    }
                    if (wConn.responseCode in 200..299) {
                        forecastJson = JSONObject(wConn.inputStream.bufferedReader().use { it.readText() })
                    }
                } catch (_: Throwable) {
                } finally {
                    try { wConn?.disconnect() } catch (_: Throwable) {}
                }

                // 2. Fetch Live Air Quality API (US AQI, PM2.5, PM10, NO2, Ozone)
                var aqiJson: JSONObject? = null
                var aConn: HttpURLConnection? = null
                try {
                    val aUrl = "https://air-quality-api.open-meteo.com/v1/air-quality?latitude=$lat&longitude=$lon" +
                        "&current=us_aqi,pm2_5,pm10,nitrogen_dioxide,ozone&timezone=auto"
                    aConn = (URL(aUrl).openConnection() as HttpURLConnection).apply {
                        requestMethod = "GET"; connectTimeout = 4500; readTimeout = 4500
                    }
                    if (aConn.responseCode in 200..299) {
                        aqiJson = JSONObject(aConn.inputStream.bufferedReader().use { it.readText() })
                    }
                } catch (_: Throwable) {
                } finally {
                    try { aConn?.disconnect() } catch (_: Throwable) {}
                }

                if (forecastJson != null) {
                    val cur = forecastJson.optJSONObject("current")
                    val curTimeIso = cur?.optString("time", "") ?: ""
                    val curTemp = kotlin.math.round(cur?.optDouble("temperature_2m", 20.0) ?: 20.0).toInt()
                    val curFeels = kotlin.math.round(cur?.optDouble("apparent_temperature", curTemp.toDouble()) ?: curTemp.toDouble()).toInt()
                    val curCode = cur?.optInt("weather_code", 0) ?: 0
                    val curIsDay = (cur?.optInt("is_day", 1) ?: 1) == 1
                    val curHum = cur?.optInt("relative_humidity_2m", 50) ?: 50
                    val curDew = kotlin.math.round(cur?.optDouble("dew_point_2m", 10.0) ?: 10.0).toInt()
                    val curWind = kotlin.math.round(cur?.optDouble("wind_speed_10m", 6.0) ?: 6.0).toInt()
                    val curWindDir = compassFromDegrees(cur?.optDouble("wind_direction_10m", 0.0) ?: 0.0)
                    val curGust = kotlin.math.round(cur?.optDouble("wind_gusts_10m", curWind.toDouble()) ?: curWind.toDouble()).toInt()
                    val curCloud = cur?.optInt("cloud_cover", 0) ?: 0
                    val curPress = kotlin.math.round(cur?.optDouble("pressure_msl", 1013.0) ?: 1013.0).toInt()
                    val curVisKm = ((cur?.optDouble("visibility", 10000.0) ?: 10000.0) / 1000.0).toFloat()
                    val curPrecip = (cur?.optDouble("precipitation", 0.0) ?: 0.0).toFloat()

                    // Parse next 24 hours starting at current hour index
                    val hourlyList = ArrayList<HourlyWeatherItem>()
                    var uvNowVal = 0f
                    val hourly = forecastJson.optJSONObject("hourly")
                    if (hourly != null) {
                        val hTimes = hourly.optJSONArray("time")
                        val hTemps = hourly.optJSONArray("temperature_2m")
                        val hCodes = hourly.optJSONArray("weather_code")
                        val hRains = hourly.optJSONArray("precipitation_probability")
                        val hUvs = hourly.optJSONArray("uv_index")
                        val hDays = hourly.optJSONArray("is_day")
                        val totalH = hTimes?.length() ?: 0
                        val curHourPrefix = curTimeIso.take(13)
                        var startIdx = 0
                        for (i in 0 until totalH) {
                            if ((hTimes?.optString(i) ?: "").startsWith(curHourPrefix)) {
                                startIdx = i; break
                            }
                        }
                        uvNowVal = (hUvs?.optDouble(startIdx, 0.0) ?: 0.0).toFloat()
                        val endIdx = minOf(totalH, startIdx + 24)
                        for (i in startIdx until endIdx) {
                            val tIso = hTimes?.optString(i).orEmpty()
                            val hrNum = tIso.substringAfter("T", "00:00").substringBefore(":").toIntOrNull() ?: 0
                            val hLbl = if (i == startIdx) "Now" else {
                                val ap = if (hrNum >= 12) "PM" else "AM"
                                val h12 = when { hrNum == 0 -> 12; hrNum > 12 -> hrNum - 12; else -> hrNum }
                                "$h12 $ap"
                            }
                            hourlyList.add(
                                HourlyWeatherItem(
                                    hourLabel = hLbl,
                                    tempC = kotlin.math.round(hTemps?.optDouble(i, curTemp.toDouble()) ?: curTemp.toDouble()).toInt(),
                                    weatherCode = hCodes?.optInt(i, curCode) ?: curCode,
                                    rainPct = hRains?.optInt(i, 0) ?: 0,
                                    isDay = (hDays?.optInt(i, 1) ?: 1) == 1
                                )
                            )
                        }
                    }

                    // Parse 7-Day Daily Forecast + Sunrise/Sunset/Daylight
                    val dailyList = ArrayList<DailyWeatherItem>()
                    var sunriseLbl = "--:--"
                    var sunsetLbl = "--:--"
                    var daylightLbl = "--h --m"
                    var daylightPct = 50
                    val daily = forecastJson.optJSONObject("daily")
                    if (daily != null) {
                        val dDates = daily.optJSONArray("time")
                        val dCodes = daily.optJSONArray("weather_code")
                        val dMaxs = daily.optJSONArray("temperature_2m_max")
                        val dMins = daily.optJSONArray("temperature_2m_min")
                        val dRains = daily.optJSONArray("precipitation_probability_max")
                        val dUvs = daily.optJSONArray("uv_index_max")
                        val dWinds = daily.optJSONArray("wind_speed_10m_max")
                        val dSunrises = daily.optJSONArray("sunrise")
                        val dSunsets = daily.optJSONArray("sunset")
                        val dDaylights = daily.optJSONArray("daylight_duration")

                        val srIso = dSunrises?.optString(0).orEmpty()
                        val ssIso = dSunsets?.optString(0).orEmpty()
                        sunriseLbl = formatIsoClockShort(srIso)
                        sunsetLbl = formatIsoClockShort(ssIso)
                        val dlSec = (dDaylights?.optDouble(0, 38000.0) ?: 38000.0).toLong()
                        daylightLbl = "${dlSec / 3600L}h ${(dlSec % 3600L) / 60L}m"

                        // Compute live daylight progress percentage
                        try {
                            val srMin = srIso.substringAfter("T").split(":").let { it[0].toInt() * 60 + it[1].toInt() }
                            val ssMin = ssIso.substringAfter("T").split(":").let { it[0].toInt() * 60 + it[1].toInt() }
                            val calNow = Calendar.getInstance()
                            val nowMin = calNow.get(Calendar.HOUR_OF_DAY) * 60 + calNow.get(Calendar.MINUTE)
                            daylightPct = (((nowMin - srMin) * 100f) / (ssMin - srMin).coerceAtLeast(1)).toInt().coerceIn(0, 100)
                        } catch (_: Throwable) {}

                        val inFmt = SimpleDateFormat("yyyy-MM-dd", Locale.ENGLISH)
                        val dayFmt = SimpleDateFormat("EEE", Locale.ENGLISH)
                        val cnt = minOf(7, dDates?.length() ?: 0)
                        for (i in 0 until cnt) {
                            val dStr = dDates?.optString(i).orEmpty()
                            val lbl = if (i == 0) "Today" else try { dayFmt.format(inFmt.parse(dStr) ?: Date()) } catch (_: Throwable) { "Day ${i + 1}" }
                            dailyList.add(
                                DailyWeatherItem(
                                    dayLabel = lbl,
                                    weatherCode = dCodes?.optInt(i, 0) ?: 0,
                                    minC = kotlin.math.round(dMins?.optDouble(i, 12.0) ?: 12.0).toInt(),
                                    maxC = kotlin.math.round(dMaxs?.optDouble(i, 24.0) ?: 24.0).toInt(),
                                    rainPct = dRains?.optInt(i, 0) ?: 0,
                                    uvMax = (dUvs?.optDouble(i, 4.0) ?: 4.0).toFloat(),
                                    windMaxKmh = kotlin.math.round(dWinds?.optDouble(i, 10.0) ?: 10.0).toInt()
                                )
                            )
                        }
                    }

                    val aCur = aqiJson?.optJSONObject("current")
                    result = FullWeatherBundle(
                        cityName = resolvedCity,
                        tempC = curTemp,
                        feelsLikeC = curFeels,
                        weatherCode = curCode,
                        isDay = curIsDay,
                        humidityPct = curHum,
                        dewPointC = curDew,
                        windKmh = curWind,
                        windDirCompass = curWindDir,
                        windGustKmh = curGust,
                        cloudCoverPct = curCloud,
                        pressureHpa = curPress,
                        visibilityKm = curVisKm,
                        precipMm = curPrecip,
                        uvNow = uvNowVal,
                        sunriseLabel = sunriseLbl,
                        sunsetLabel = sunsetLbl,
                        daylightLabel = daylightLbl,
                        daylightProgressPct = daylightPct,
                        usAqi = aCur?.optInt("us_aqi", -1) ?: -1,
                        pm25 = (aCur?.optDouble("pm2_5", 0.0) ?: 0.0).toFloat(),
                        pm10 = (aCur?.optDouble("pm10", 0.0) ?: 0.0).toFloat(),
                        no2 = (aCur?.optDouble("nitrogen_dioxide", 0.0) ?: 0.0).toFloat(),
                        ozone = (aCur?.optDouble("ozone", 0.0) ?: 0.0).toFloat(),
                        hourly = hourlyList,
                        daily = dailyList
                    )
                }
            } catch (_: Throwable) {}
            runOnUiThread {
                if (!isFinishing && !isDestroyed) onResult(result)
            }
        }
    }

    /**
     * FULL SATELLITE WEATHER BOTTOM SHEET (STRICTLY LAZY ON CLICK + ANIMATED RADAR LOADER!)
     * Displays ALL Open-Meteo Forecast + Air Quality telemetry:
     * Hero Live Temp • Live AQI (PM2.5/PM10/NO2/O3) • 24H Hourly Scroll • 6-Metric Atmospheric Grid • Sunrise/Sunset Daylight Arc • 7-Day Forecast!
     */
    @SuppressLint("SetTextI18n")
    private fun showDetailedWeatherDialog() {
        val cachedW = prefs.getCachedWeather()
        val dlg = Dialog(this)
        dlg.requestWindowFeature(Window.FEATURE_NO_TITLE)

        val pastelSky = Color.parseColor("#BAE6FD")
        val pastelLav = Color.parseColor("#DDD6FE")
        val pastelMint = Color.parseColor("#A7F3D0")
        val pastelPeach = Color.parseColor("#FDE68A")
        val subCol = Color.parseColor("#9DA8BF")
        val sheetH = (resources.displayMetrics.heightPixels * 0.88f).toInt()

        val sheet = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                intArrayOf(Color.parseColor("#FC161D2D"), Color.parseColor("#FE0B0E17"))
            ).apply {
                val r = dp(28).toFloat()
                cornerRadii = floatArrayOf(r, r, r, r, 0f, 0f, 0f, 0f)
                setStroke(dp(1), Color.parseColor("#44BAE6FD"))
            }
            setPadding(dp(18), dp(10), dp(18), dp(16))
            layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, sheetH)
        }

        // Interactive Draggable Top Handle (----) — Pull UP to expand 95%, DOWN to dismiss!
        sheet.addView(createDraggableSheetHandle(sheet, dlg, expandable = true, normalHeightPx = sheetH))

        // Sheet Header: Location + Live Sync Tag + Close Circle
        val head = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(12) }
        }
        val hLeft = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        val tvSheetCity = TextView(this).apply {
            text = cachedW?.cityName?.takeIf { it.isNotBlank() } ?: prefs.manualCity.ifBlank { "Live Weather" }
            setTextColor(Color.WHITE); textSize = 21.5f; setTypeface(null, Typeface.BOLD)
        }
        val tvSheetSub = TextView(this).apply {
            text = "Connecting to live weather satellites..."
            setTextColor(pastelSky); textSize = 11f
        }
        hLeft.addView(tvSheetCity); hLeft.addView(tvSheetSub)
        val btnCloseW = FrameLayout(this).apply {
            layoutParams = LinearLayout.LayoutParams(dp(34), dp(34))
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL; setColor(Color.parseColor("#1DFFFFFF")); setStroke(dp(1), Color.parseColor("#2AFFFFFF"))
            }
            addView(ImageView(this@MainActivity).apply {
                layoutParams = FrameLayout.LayoutParams(dp(15), dp(15), Gravity.CENTER)
                setImageDrawable(VectorGlyphDrawable("close", Color.WHITE, 2.2f))
            })
            setOnClickListener { dlg.dismiss() }
        }
        applyTactileSpring(btnCloseW, 0.88f)
        head.addView(hLeft); head.addView(btnCloseW)
        sheet.addView(head)

        // Content Frame: Animated Loader Layer + Scrollable Full Weather Dashboard Layer
        val stageFrame = FrameLayout(this).apply {
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f)
        }

        // --- SMOOTH ANIMATED LOADING STATE (Breathing Shimmer Skeletons + Spinning Ring!) ---
        val loaderBox = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
            setPadding(dp(4), dp(22), dp(4), dp(12))
        }
        val spinCircle = FrameLayout(this).apply {
            layoutParams = LinearLayout.LayoutParams(dp(64), dp(64)).apply { bottomMargin = dp(12) }
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL; setColor(Color.parseColor("#22BAE6FD")); setStroke(dp(1), Color.parseColor("#55BAE6FD"))
            }
            addView(ProgressBar(this@MainActivity).apply {
                layoutParams = FrameLayout.LayoutParams(dp(34), dp(34), Gravity.CENTER)
                indeterminateTintList = ColorStateList.valueOf(pastelSky)
            })
        }
        loaderBox.addView(spinCircle)
        loaderBox.addView(TextView(this).apply {
            text = "Loading Live Satellite Weather"
            setTextColor(Color.WHITE); textSize = 15f; setTypeface(null, Typeface.BOLD)
        })
        loaderBox.addView(TextView(this).apply {
            text = "Fetching AQI, 24-Hour Radar, UV, Dew Point & 7-Day Forecast..."
            setTextColor(subCol); textSize = 11.2f; gravity = Gravity.CENTER
            setPadding(dp(16), dp(4), dp(16), dp(18))
        })
        val shimmerHold = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        }
        showShimmerCardsInto(shimmerHold, count = 4, clearFirst = true)
        loaderBox.addView(shimmerHold)

        val scroll = ScrollView(this).apply {
            layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
            isVerticalScrollBarEnabled = false
            overScrollMode = View.OVER_SCROLL_NEVER
            visibility = View.GONE
        }
        val body = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(0, 0, 0, dp(10)) }
        scroll.addView(body)

        stageFrame.addView(loaderBox)
        stageFrame.addView(scroll)
        sheet.addView(stageFrame)

        fun renderFullWeather(b: FullWeatherBundle?) {
            loaderBox.animate().alpha(0f).setDuration(160L).withEndAction {
                loaderBox.visibility = View.GONE
                loaderBox.alpha = 1f
            }.start()
            scroll.visibility = View.VISIBLE
            scroll.alpha = 0f
            scroll.animate().alpha(1f).setDuration(240L).start()
            body.removeAllViews()

            if (b == null) {
                tvSheetSub.text = "Offline / Network Error"
                body.addView(TextView(this).apply {
                    text = "Could not load satellite weather right now. Check internet and tap Refresh."
                    setTextColor(subCol); textSize = 13f; gravity = Gravity.CENTER; setPadding(dp(16), dp(36), dp(16), dp(36))
                })
                return
            }

            tvSheetCity.text = b.cityName
            tvSheetSub.text = "Live Satellite Sync • ${SimpleDateFormat("h:mm a", Locale.ENGLISH).format(Date())}"

            // 1. HERO LIVE WEATHER CARD (Temp + Condition + Feels Like + Cloud Cover + Rain)
            val heroCard = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                background = HeroCountdownGlassBgDrawable(dp(22).toFloat())
                setPadding(dp(16), dp(16), dp(16), dp(16))
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(12) }
            }
            val bigIcon = WeatherIconView(this).apply {
                layoutParams = LinearLayout.LayoutParams(dp(64), dp(64)).apply { marginEnd = dp(15) }
                updateWeather(b.weatherCode, b.isDay)
            }
            val hCol = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f) }
            hCol.addView(TextView(this).apply {
                text = "${b.tempC}°C"
                setTextColor(Color.WHITE); textSize = 38f; setTypeface(null, Typeface.BOLD); includeFontPadding = false
            })
            hCol.addView(TextView(this).apply {
                text = WeatherManager.describeCode(b.weatherCode)
                setTextColor(pastelSky); textSize = 14.5f; setTypeface(null, Typeface.BOLD); setPadding(0, dp(2), 0, 0)
            })
            val hiLo = b.daily.firstOrNull()?.let { "L:${it.minC}°  H:${it.maxC}°" } ?: ""
            hCol.addView(TextView(this).apply {
                text = "Feels ${b.feelsLikeC}°C  •  $hiLo  •  Clouds ${b.cloudCoverPct}%"
                setTextColor(Color.parseColor("#CBD5E1")); textSize = 11f; setPadding(0, dp(3), 0, 0)
            })
            if (b.precipMm > 0f) {
                hCol.addView(TextView(this).apply {
                    text = "Precipitation: ${String.format(Locale.ENGLISH, "%.1f", b.precipMm)} mm"
                    setTextColor(pastelMint); textSize = 10.8f; setTypeface(null, Typeface.BOLD); setPadding(0, dp(2), 0, 0)
                })
            }
            heroCard.addView(bigIcon); heroCard.addView(hCol)
            body.addView(heroCard)

            // 2. LIVE AIR QUALITY (AQI) GLASS CARD (US AQI + PM2.5 + PM10 + NO2 + O3)
            if (b.usAqi >= 0) {
                val (aqiStatus, aqiCol) = when {
                    b.usAqi <= 50 -> "Good" to pastelMint
                    b.usAqi <= 100 -> "Moderate" to pastelPeach
                    b.usAqi <= 150 -> "Sensitive" to Color.parseColor("#FDBA74")
                    else -> "Poor" to Color.parseColor("#FDA4AF")
                }
                val aqiCard = LinearLayout(this).apply {
                    orientation = LinearLayout.VERTICAL
                    background = makeBentoGlassBg(20, "#33FFFFFF", "#14FFFFFF")
                    setPadding(dp(14), dp(13), dp(14), dp(13))
                    layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(12) }
                }
                val aTop = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
                aTop.addView(TextView(this).apply {
                    text = "AIR QUALITY INDEX (US AQI)"
                    setTextColor(subCol); textSize = 9.8f; setTypeface(null, Typeface.BOLD); letterSpacing = 0.11f
                    layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                })
                aTop.addView(TextView(this).apply {
                    text = "${b.usAqi}  •  $aqiStatus"
                    setTextColor(Color.parseColor("#090D16")); textSize = 10.5f; setTypeface(null, Typeface.BOLD)
                    background = GradientDrawable().apply { cornerRadius = dp(10).toFloat(); setColor(aqiCol) }
                    setPadding(dp(10), dp(4), dp(10), dp(4))
                })
                aqiCard.addView(aTop)

                val pRow = LinearLayout(this).apply {
                    orientation = LinearLayout.HORIZONTAL
                    layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(10) }
                }
                fun addPol(name: String, v: String, addGap: Boolean) {
                    val cell = LinearLayout(this).apply {
                        orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER
                        background = GradientDrawable().apply { cornerRadius = dp(11).toFloat(); setColor(Color.parseColor("#12FFFFFF")) }
                        setPadding(dp(4), dp(7), dp(4), dp(7))
                        layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { if (addGap) marginEnd = dp(6) }
                    }
                    cell.addView(TextView(this).apply { text = name; setTextColor(subCol); textSize = 9f; setTypeface(null, Typeface.BOLD) })
                    cell.addView(TextView(this).apply { text = v; setTextColor(Color.WHITE); textSize = 12f; setTypeface(null, Typeface.BOLD); setPadding(0, dp(2), 0, 0) })
                    pRow.addView(cell)
                }
                addPol("PM 2.5", "${b.pm25.toInt()}", true)
                addPol("PM 10", "${b.pm10.toInt()}", true)
                addPol("NO₂", "${b.no2.toInt()}", true)
                addPol("O₃", "${b.ozone.toInt()}", false)
                aqiCard.addView(pRow)
                body.addView(aqiCard)
            }

            // 3. 24-HOUR HOURLY FORECAST HORIZONTAL SCROLL STRIP
            if (b.hourly.isNotEmpty()) {
                body.addView(TextView(this).apply {
                    text = "24-HOUR FORECAST"
                    setTextColor(subCol); textSize = 10f; setTypeface(null, Typeface.BOLD); letterSpacing = 0.13f
                    setPadding(dp(2), 0, 0, dp(7))
                })
                val hScroll = HorizontalScrollView(this).apply {
                    isHorizontalScrollBarEnabled = false; overScrollMode = View.OVER_SCROLL_NEVER
                    layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(14) }
                }
                val hRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
                b.hourly.forEachIndexed { idx, hr ->
                    val isNow = idx == 0
                    val pill = LinearLayout(this).apply {
                        orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_HORIZONTAL
                        background = GradientDrawable().apply {
                            cornerRadius = dp(16).toFloat()
                            setColor(Color.parseColor(if (isNow) "#28BAE6FD" else "#161B28"))
                            setStroke(dp(1), Color.parseColor(if (isNow) "#66BAE6FD" else "#1EFFFFFF"))
                        }
                        setPadding(dp(11), dp(10), dp(11), dp(10))
                        layoutParams = LinearLayout.LayoutParams(dp(64), ViewGroup.LayoutParams.WRAP_CONTENT).apply { marginEnd = dp(7) }
                    }
                    pill.addView(TextView(this).apply {
                        text = hr.hourLabel; setTextColor(if (isNow) pastelSky else subCol)
                        textSize = 10.2f; setTypeface(null, Typeface.BOLD)
                    })
                    pill.addView(WeatherIconView(this).apply {
                        layoutParams = LinearLayout.LayoutParams(dp(28), dp(28)).apply { topMargin = dp(6); bottomMargin = dp(5) }
                        updateWeather(hr.weatherCode, hr.isDay)
                    })
                    pill.addView(TextView(this).apply {
                        text = "${hr.tempC}°"; setTextColor(Color.WHITE); textSize = 13.5f; setTypeface(null, Typeface.BOLD)
                    })
                    pill.addView(TextView(this).apply {
                        text = if (hr.rainPct >= 10) "💧${hr.rainPct}%" else "—"
                        setTextColor(if (hr.rainPct >= 10) pastelSky else Color.parseColor("#475569"))
                        textSize = 9.5f; setPadding(0, dp(2), 0, 0)
                    })
                    hRow.addView(pill)
                }
                hScroll.addView(hRow)
                body.addView(hScroll)
            }

            // 4. 6-TILE DETAILED ATMOSPHERIC METRICS BENTO GRID (2 Rows × 3 Cols!)
            body.addView(TextView(this).apply {
                text = "ATMOSPHERIC TELEMETRY"
                setTextColor(subCol); textSize = 10f; setTypeface(null, Typeface.BOLD); letterSpacing = 0.13f
                setPadding(dp(2), 0, 0, dp(7))
            })
            fun makeMetricBox(lbl: String, mainVal: String, subVal: String, accent: Int, addGap: Boolean): LinearLayout {
                return LinearLayout(this).apply {
                    orientation = LinearLayout.VERTICAL; gravity = Gravity.START
                    background = makeBentoGlassBg(16, "#22FFFFFF", "#10FFFFFF")
                    setPadding(dp(11), dp(10), dp(10), dp(10))
                    layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { if (addGap) marginEnd = dp(7) }
                    addView(TextView(this@MainActivity).apply { text = lbl; setTextColor(subCol); textSize = 9f; setTypeface(null, Typeface.BOLD); letterSpacing = 0.08f })
                    addView(TextView(this@MainActivity).apply { text = mainVal; setTextColor(accent); textSize = 15.5f; setTypeface(null, Typeface.BOLD); setPadding(0, dp(4), 0, 0) })
                    addView(TextView(this@MainActivity).apply { text = subVal; setTextColor(Color.parseColor("#8B95AC")); textSize = 9.5f; maxLines = 1; ellipsize = TextUtils.TruncateAt.END; setPadding(0, dp(2), 0, 0) })
                }
            }
            val uvTag = when { b.uvNow < 3f -> "Low"; b.uvNow < 6f -> "Moderate"; b.uvNow < 8f -> "High"; else -> "Very High" }
            val gRow1 = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(7) }
            }
            gRow1.addView(makeMetricBox("UV INDEX", String.format(Locale.ENGLISH, "%.1f", b.uvNow), uvTag, pastelPeach, true))
            gRow1.addView(makeMetricBox("HUMIDITY", "${b.humidityPct}%", "Dew ${b.dewPointC}°C", pastelSky, true))
            gRow1.addView(makeMetricBox("WIND", "${b.windKmh} km/h", "${b.windDirCompass} • Gust ${b.windGustKmh}", pastelMint, false))
            body.addView(gRow1)

            val gRow2 = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(14) }
            }
            gRow2.addView(makeMetricBox("VISIBILITY", String.format(Locale.ENGLISH, "%.1f km", b.visibilityKm), if (b.visibilityKm >= 8f) "Clear view" else "Hazy", pastelLav, true))
            gRow2.addView(makeMetricBox("PRESSURE", "${b.pressureHpa}", "hPa Sea-Level", Color.WHITE, true))
            gRow2.addView(makeMetricBox("CLOUD COVER", "${b.cloudCoverPct}%", "Sky opacity", Color.parseColor("#FBCFE8"), false))
            body.addView(gRow2)

            // 5. SUNRISE, SUNSET & DAYLIGHT DURATION CARD
            val sunCard = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                background = makeBentoGlassBg(18, "#30FDE68A", "#16FDE68A")
                setPadding(dp(14), dp(12), dp(14), dp(12))
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(14) }
            }
            val sTop = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
            sTop.addView(TextView(this).apply {
                text = "☀  Sunrise ${b.sunriseLabel}"
                setTextColor(pastelPeach); textSize = 11.8f; setTypeface(null, Typeface.BOLD)
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            })
            sTop.addView(TextView(this).apply {
                text = "Sunset ${b.sunsetLabel}  ☾"
                setTextColor(pastelLav); textSize = 11.8f; setTypeface(null, Typeface.BOLD)
            })
            sunCard.addView(sTop)
            val sunBarWrap = FrameLayout(this).apply {
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(6)).apply { topMargin = dp(9); bottomMargin = dp(6) }
                background = GradientDrawable().apply { cornerRadius = dp(3).toFloat(); setColor(Color.parseColor("#24FFFFFF")) }
            }
            val sunFill = View(this).apply {
                background = GradientDrawable(
                    GradientDrawable.Orientation.LEFT_RIGHT,
                    intArrayOf(pastelPeach, pastelSky, pastelLav)
                ).apply { cornerRadius = dp(3).toFloat() }
            }
            sunBarWrap.addView(sunFill)
            sunBarWrap.post {
                val bw = sunBarWrap.width
                if (bw > 0) {
                    sunFill.layoutParams = FrameLayout.LayoutParams(((b.daylightProgressPct / 100f) * bw).toInt().coerceAtLeast(dp(10)), dp(6))
                }
            }
            sunCard.addView(sunBarWrap)
            sunCard.addView(TextView(this).apply {
                text = "Total Daylight: ${b.daylightLabel}  •  ${b.daylightProgressPct}% elapsed"
                setTextColor(subCol); textSize = 10.2f; gravity = Gravity.CENTER
            })
            body.addView(sunCard)

            // 6. 7-DAY FORECAST CARD
            if (b.daily.isNotEmpty()) {
                body.addView(TextView(this).apply {
                    text = "7-DAY FORECAST"
                    setTextColor(subCol); textSize = 10f; setTypeface(null, Typeface.BOLD); letterSpacing = 0.13f
                    setPadding(dp(2), 0, 0, dp(7))
                })
                val fcCard = LinearLayout(this).apply {
                    orientation = LinearLayout.VERTICAL
                    background = makeBentoGlassBg(20, "#22FFFFFF", "#10FFFFFF")
                    setPadding(dp(14), dp(6), dp(14), dp(6))
                }
                val weekMin = b.daily.minOf { it.minC }
                val weekMax = b.daily.maxOf { it.maxC }.coerceAtLeast(weekMin + 1)
                val span = (weekMax - weekMin).toFloat()

                b.daily.forEachIndexed { idx, day ->
                    val row = LinearLayout(this).apply {
                        orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                        setPadding(0, dp(9), 0, dp(9))
                    }
                    row.addView(TextView(this).apply {
                        text = day.dayLabel; setTextColor(if (idx == 0) pastelSky else Color.WHITE)
                        textSize = 12.8f; setTypeface(null, Typeface.BOLD)
                        layoutParams = LinearLayout.LayoutParams(dp(50), ViewGroup.LayoutParams.WRAP_CONTENT)
                    })
                    row.addView(WeatherIconView(this).apply {
                        layoutParams = LinearLayout.LayoutParams(dp(24), dp(24)).apply { marginEnd = dp(8) }
                        updateWeather(day.weatherCode, true)
                    })
                    row.addView(TextView(this).apply {
                        text = if (day.rainPct >= 15) "💧${day.rainPct}%" else "UV ${day.uvMax.toInt()}"
                        setTextColor(if (day.rainPct >= 15) pastelSky else subCol)
                        textSize = 10.2f; setTypeface(null, Typeface.BOLD)
                        layoutParams = LinearLayout.LayoutParams(dp(48), ViewGroup.LayoutParams.WRAP_CONTENT).apply { marginEnd = dp(4) }
                    })
                    row.addView(TextView(this).apply {
                        text = "${day.minC}°"; setTextColor(subCol); textSize = 11.8f; setTypeface(null, Typeface.BOLD); gravity = Gravity.END
                        layoutParams = LinearLayout.LayoutParams(dp(28), ViewGroup.LayoutParams.WRAP_CONTENT).apply { marginEnd = dp(8) }
                    })
                    val barWrap = FrameLayout(this).apply {
                        layoutParams = LinearLayout.LayoutParams(0, dp(6), 1f)
                        background = GradientDrawable().apply { cornerRadius = dp(3).toFloat(); setColor(Color.parseColor("#22FFFFFF")) }
                    }
                    val sFrac = ((day.minC - weekMin) / span).coerceIn(0f, 0.85f)
                    val eFrac = ((day.maxC - weekMin) / span).coerceIn(sFrac + 0.15f, 1f)
                    val fillBar = View(this).apply {
                        background = GradientDrawable(
                            GradientDrawable.Orientation.LEFT_RIGHT,
                            intArrayOf(pastelSky, pastelLav, pastelPeach)
                        ).apply { cornerRadius = dp(3).toFloat() }
                    }
                    barWrap.addView(fillBar)
                    barWrap.post {
                        val bw = barWrap.width
                        if (bw > 0) {
                            val lp = FrameLayout.LayoutParams(((eFrac - sFrac) * bw).toInt().coerceAtLeast(dp(10)), dp(6))
                            lp.marginStart = (sFrac * bw).toInt()
                            fillBar.layoutParams = lp
                        }
                    }
                    row.addView(barWrap)
                    row.addView(TextView(this).apply {
                        text = "${day.maxC}°"; setTextColor(Color.WHITE); textSize = 12.2f; setTypeface(null, Typeface.BOLD); gravity = Gravity.END
                        layoutParams = LinearLayout.LayoutParams(dp(30), ViewGroup.LayoutParams.WRAP_CONTENT).apply { marginStart = dp(8) }
                    })
                    fcCard.addView(row)
                    if (idx < b.daily.lastIndex) {
                        fcCard.addView(View(this).apply {
                            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(1))
                            setBackgroundColor(Color.parseColor("#12FFFFFF"))
                        })
                    }
                }
                body.addView(fcCard)
            }
        }

        fun triggerLazyWeatherFetch() {
            loaderBox.visibility = View.VISIBLE
            loaderBox.alpha = 1f
            scroll.visibility = View.GONE
            tvSheetSub.text = "Syncing live satellite weather & AQI..."
            fetchFullWeatherBundleAsync(cachedW?.cityName ?: prefs.manualCity) { bundle ->
                if (dlg.isShowing) renderFullWeather(bundle)
            }
        }

        // Bottom Action Buttons: [Refresh Live]  [Change City]
        val btnRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(10) }
        }
        val btnRefresh = TextView(this).apply {
            text = "Refresh Live"; setTextColor(Color.parseColor("#090D16")); textSize = 13f; setTypeface(null, Typeface.BOLD); gravity = Gravity.CENTER
            background = GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT,
                intArrayOf(Color.parseColor("#E0F2FE"), Color.parseColor("#BAE6FD"))
            ).apply { cornerRadius = dp(15).toFloat() }
            setPadding(dp(14), dp(12), dp(14), dp(12))
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.3f).apply { marginEnd = dp(8) }
            setOnClickListener {
                fetchAndDisplayWeather(showErrorToast = false)
                triggerLazyWeatherFetch()
            }
        }
        val btnCity = TextView(this).apply {
            text = "Change City"; setTextColor(Color.WHITE); textSize = 12.5f; setTypeface(null, Typeface.BOLD); gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                cornerRadius = dp(15).toFloat(); setColor(Color.parseColor("#1DFFFFFF")); setStroke(dp(1), Color.parseColor("#2AFFFFFF"))
            }
            setPadding(dp(12), dp(12), dp(12), dp(12))
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            setOnClickListener {
                dlg.dismiss()
                switchTab(4)
                etManualCity.requestFocus()
            }
        }
        applyTactileSpring(btnRefresh, 0.94f); applyTactileSpring(btnCity, 0.94f)
        btnRow.addView(btnRefresh); btnRow.addView(btnCity)
        sheet.addView(btnRow)

        dlg.setContentView(sheet)
        dlg.window?.apply {
            setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
            setGravity(Gravity.BOTTOM)
            setLayout(WindowManager.LayoutParams.MATCH_PARENT, sheetH)
            setDimAmount(0.70f)
        }
        dlg.show()

        sheet.translationY = dp(280).toFloat()
        sheet.alpha = 0f
        sheet.animate().translationY(0f).alpha(1f).setDuration(230L).setInterpolator(DecelerateInterpolator()).start()

        // Strictly lazy-loaded ONLY now (when user clicked!)
        triggerLazyWeatherFetch()
    }

    private fun closeTermsOverlay() {
        val ov = termsOverlay ?: return
        if (ov.visibility != View.VISIBLE) return
        ov.animate().alpha(0f).setDuration(150L).withEndAction { ov.visibility = View.GONE }.start()
    }

    private fun closeAboutOverlay() {
        val ov = aboutOverlay ?: return
        if (ov.visibility != View.VISIBLE) return
        ov.animate().alpha(0f).setDuration(150L).withEndAction { ov.visibility = View.GONE }.start()
    }

    private fun showAboutDeveloperDialog() {
        hideSoftKeyboard()
        if (aboutOverlay == null) {
            val rootFrame = fullPlayerOverlay.parent as? FrameLayout ?: return
            val makeBack: (() -> Unit) -> View = { onBack -> makeCircleVectorBtn("back", Color.WHITE, onBack) }
            aboutOverlay = NovaCloudHub.buildAboutOverlay(
                activity = this,
                rootFrame = rootFrame,
                insertBefore = fullPlayerOverlay,
                makeBackBtn = makeBack,
                onEditProfile = { switchTab(4) },
                onCheckUpdate = { NovaCloudHub.checkForAppUpdate(this, silentOnLatest = false) },
                onClose = { closeAboutOverlay() }
            )
        }
        aboutOverlay?.let { ov ->
            ov.visibility = View.VISIBLE
            ov.alpha = 0f
            ov.animate().alpha(1f).setDuration(190L).start()
        }
    }

    private fun showTermsDialog(mandatory: Boolean) {
        hideSoftKeyboard()
        if (termsOverlay == null) {
            val rootFrame = fullPlayerOverlay.parent as? FrameLayout ?: return
            val makeBack: (() -> Unit) -> View = { onBack -> makeCircleVectorBtn("back", Color.WHITE, onBack) }
            val (ov, cfgFn) = NovaCloudHub.buildTermsOverlay(
                activity = this,
                rootFrame = rootFrame,
                insertBefore = fullPlayerOverlay,
                makeBackBtn = makeBack,
                onAcceptMandatory = {
                    prefs.termsAccepted = true
                    closeTermsOverlay()
                },
                onExitMandatory = { finishAffinity() },
                onClose = { closeTermsOverlay() }
            )
            termsOverlay = ov
            setTermsMandatoryFn = cfgFn
        }
        setTermsMandatoryFn?.invoke(mandatory)
        termsOverlay?.let { ov ->
            ov.visibility = View.VISIBLE
            ov.alpha = 0f
            ov.animate().alpha(1f).setDuration(190L).start()
        }
    }

    private fun renderDeveloperProfile() {
        val resolvedFullName = WidgetRefreshHelper.resolveFullUserName(this, prefs)
        tvHomeWelcomeName.text = resolvedFullName
        tvHomeQuote.text = prefs.quickNoteText.ifBlank { "Dream Bigger... Achieve Greater" }
        tvSideDevName.text = resolvedFullName
        tvSideDevHandle.text = prefs.devHandle
        tvSideDevBio.text = prefs.devBio
        tvSideModeBadge.text = if (isMedicalMode()) "Medical" else "Class 12"
        btnSideSwitchMode.text = if (isMedicalMode()) "Switch to Board (Class 12) Mode" else "Switch to Medical / B.Sc. Mode"
        tvFooterWatermark.text = "NovaPulse v${NovaCloudHub.getInstalledVersionName(this)} • Crafted by @Dark_eio (Mohammad Arshad)"

        val photoStr = prefs.devPhotoUri
        if (photoStr == lastDevPhotoUriRendered) return
        lastDevPhotoUriRendered = photoStr
        if (!photoStr.isNullOrBlank()) {
            try {
                val uri = Uri.parse(photoStr)
                Glide.with(this).load(uri).override(180, 180).circleCrop().dontAnimate().placeholder(R.drawable.ic_app_logo).into(ivSideDevPhoto)
                Glide.with(this).load(uri).override(180, 180).circleCrop().dontAnimate().placeholder(R.drawable.ic_app_logo).into(ivSettingsDevPhoto)
                return
            } catch (_: Exception) {
            }
        }
        ivSideDevPhoto.setImageResource(R.drawable.ic_app_logo)
        ivSettingsDevPhoto.setImageResource(R.drawable.ic_app_logo)
    }

    private fun syncUiState() {
        val syncNow = System.currentTimeMillis()
        if (lastUiSyncMs > 0L && (syncNow - lastUiSyncMs) < 160L) return
        lastUiSyncMs = syncNow
        val running = OverlayService.isRunning
        val med = isMedicalMode()

        tvTopModeBadge.text = if (med) "Medical" else "Class 12"
        tvTopStatusBadge.text = ""
        tvTopStatusBadge.background = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(Color.parseColor(if (running) "#2638BDF8" else "#1A38BDF8"))
            setStroke(dp(1), Color.parseColor(if (running) "#7738BDF8" else "#4038BDF8"))
        }
        tvHomeStatus.text = if (running) "Floating Pill is LIVE over your screen" else "Tap Start to launch floating overlay"
        styleStartOverlayButton(running)
        tvHomeGreetingPill?.text = computeTimeGreetingLabel()
        tvStudyLastPdfTitle.text = NovaPyqHub.resolveDisplayTitleForUri(this, prefs.lastPdfUri, prefs.lastPdfTitle)

        val goalMin = prefs.dailyGoalMinutes
        styleChip(btnGoal2h, goalMin == 120)
        styleChip(btnGoal4h, goalMin == 240)
        styleChip(btnGoal6h, goalMin == 360)

        val daysLeft = prefs.getDaysUntilExam()
        val countdownPct = prefs.getCountdownProgress()
        tvHomeExamTitle.text = prefs.boardExamTitle
        tvHomeExamDate.text = "Target: ${prefs.getFormattedExamDate()}"
        tvHomeDaysLeft.text = "$daysLeft ${if (daysLeft == 1) "Day" else "Days"}"

        val ringKey = "${daysLeft}_${countdownPct}_${prefs.themeStyle}"
        val needRing = ringKey != lastCountdownCacheKey || cachedCountdownRing == null
        cachedCountdownRing?.let { ivHomeCountdownRing.setImageBitmap(it) }

        val nowMs = System.currentTimeMillis()
        val needStats = (nowMs - lastUsageRefreshMs) > 4000L || tvHomeStudyTime.text.isNullOrBlank()
        if (needStats || needRing) {
            if (needStats) lastUsageRefreshMs = nowMs
            val appCtx = applicationContext
            val lastPdfSnap = prefs.lastPdfTitle
            val themeSnap = prefs.themeStyle
            bgUiExecutor.execute {
                val stats = if (needStats) {
                    try {
                        UsageTrackerManager.getTodayStats(appCtx)
                    } catch (_: Throwable) {
                        null
                    }
                } else null
                val freshRing = if (needRing) {
                    try {
                        renderLightSkyCountdownRing(daysLeft, countdownPct)
                    } catch (_: Throwable) {
                        null
                    }
                } else null

                runOnUiThread {
                    if (!uiInitialized || isFinishing || isDestroyed) return@runOnUiThread
                    if (stats != null) {
                        val studiedMin = (stats.totalStudySeconds / 60L).toInt()
                        val hrs = studiedMin / 60
                        val mins = studiedMin % 60
                        val pct = ((studiedMin * 100f) / goalMin.coerceAtLeast(1)).toInt().coerceIn(0, 100)
                        tvHomeStudyTime.text = "${hrs}h ${String.format(Locale.ENGLISH, "%02d", mins)}m / ${goalMin / 60}h"
                        tvHomeStudyBreakdown.text = "Last PDF: $lastPdfSnap  •  Apps ${UsageTrackerManager.formatDurationShort(stats.appStudySeconds)}"
                        pbHomeStudy.progress = pct
                    }
                    if (freshRing != null) {
                        cachedCountdownRing = freshRing
                        lastCountdownCacheKey = ringKey
                        ivHomeCountdownRing.setImageBitmap(freshRing)
                    }
                }
            }
        }

        val modeLabel = if (med) "Medical / B.Sc." else "Board Class 12"
        tvSettingsStudySummary?.text = "$modeLabel • ${prefs.boardExamTitle} (${prefs.getFormattedExamDate()}) • Goal ${goalMin / 60}h"

        updateThemeChips()
        if (etSigName.text.isNullOrEmpty()) etSigName.setText(prefs.signatureName)
        if (etSigTagline.text.isNullOrEmpty()) etSigTagline.setText(prefs.signatureTagline)
        if (etQuickNote.text.isNullOrEmpty()) etQuickNote.setText(prefs.quickNoteText)
        if (etSocialChatLabel.text.isNullOrEmpty()) {
            etSocialChatLabel.setText(if (prefs.socialChatLabel == "Humari Baatein") "Our Chats" else prefs.socialChatLabel)
        }
        if (etSocialReelsLabel.text.isNullOrEmpty()) etSocialReelsLabel.setText(prefs.socialReelsLabel)

        switchSmartGlow.isChecked = prefs.smartGlowEnabled
        switchAutoShrink.isChecked = prefs.autoShrinkEnabled
        updateShrinkChips()
        switchGhostMode.isChecked = prefs.ghostModeEnabled
        switchNightShield.isChecked = prefs.nightShieldEnabled
        switchShowAnime.isChecked = prefs.showAnime
        switchShowTime.isChecked = prefs.showTime
        switchKeepAwake.isChecked = prefs.keepScreenAwake

        // Ultra-Opt: Only query heavy Binder permission checks when Settings tab is active (or every 15s)!
        if (currentTab == 4 || (nowMs - lastPermissionsSyncMs) > 15_000L) {
            lastPermissionsSyncMs = nowMs
            val hasOverlay = Settings.canDrawOverlays(this)
            val hasUsage = UsageTrackerManager.hasUsageAccessPermission(this)
            val hasLoc = hasLocationPermission()
            val hasMusic = isNotificationServiceEnabled()
            val hasAudio = hasAudioPermission()
            val hasAllFiles = hasAllFilesPermission()
            val hasBattery = isIgnoringBatteryOptimizations()

            val activeCount = listOf(hasOverlay, hasUsage, hasLoc, hasMusic, hasAudio, hasAllFiles, hasBattery).count { it }
            tvPermStatus.text = "$activeCount/7 Active"
            val pCol = Color.parseColor(if (activeCount >= 6) "#A7F3D0" else "#FDE68A")
            tvPermStatus.setTextColor(pCol)
            (tvPermStatus.background as? GradientDrawable)?.setColor(Color.argb(34, Color.red(pCol), Color.green(pCol), Color.blue(pCol)))

            updatePermissionBadge("overlay", hasOverlay)
            updatePermissionBadge("usage", hasUsage)
            updatePermissionBadge("location", hasLoc, softOptionalLabel = "AUTO-IP")
            updatePermissionBadge("media", hasMusic)
            updatePermissionBadge("audio", hasAudio)
            updatePermissionBadge("all_files", hasAllFiles)
            updatePermissionBadge("battery", hasBattery)
            switchAutoBoot.isChecked = prefs.autoStartOnBoot
        }
        syncSettingsQuickSwitches()

        if (etManualCity.text.isNullOrEmpty() && prefs.manualCity.isNotEmpty()) etManualCity.setText(prefs.manualCity)
        if (etDevName.text.isNullOrEmpty()) {
            val savedCustom = WidgetRefreshHelper.getCustomDisplayName(this)
            if (savedCustom.isNotBlank()) etDevName.setText(savedCustom)
        }
        if (etDevHandle.text.isNullOrEmpty()) etDevHandle.setText(prefs.devHandle)
        if (etDevBio.text.isNullOrEmpty()) etDevBio.setText(prefs.devBio)

        renderDeveloperProfile()
        if (currentTab == 0) {
            renderHomeExamSheetList(force = false)
            refreshMusicStatsAndCarousels(force = false)
        } else if (currentTab == 2) {
            refreshMusicStatsAndCarousels(force = false)
        } else if (currentTab == 3) {
            renderPdfLibraryList(force = false)
        }
        updateAllPlayerViews(NovaMusicEngine.currentTrack, NovaMusicEngine.isPlaying)
    }

    private fun openUsageAccessSettings() {
        try {
            Toast.makeText(this, "Find 'NovaPulse' and enable Usage Access", Toast.LENGTH_LONG).show()
            startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
        } catch (_: Exception) {
            Toast.makeText(this, "Open Settings -> Usage Access -> NovaPulse", Toast.LENGTH_LONG).show()
        }
    }

    @SuppressLint("BatteryLife")
    private fun requestIgnoreBatteryOptimization() {
        try {
            if (!isIgnoringBatteryOptimizations()) {
                startActivity(Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
                    data = Uri.parse("package:$packageName")
                })
            } else {
                Toast.makeText(this, "Battery is already Unrestricted", Toast.LENGTH_SHORT).show()
            }
        } catch (_: Exception) {
            try {
                startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
            } catch (_: Exception) {
            }
        }
    }

    private fun isIgnoringBatteryOptimizations(): Boolean {
        val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
        return pm.isIgnoringBatteryOptimizations(packageName)
    }

    private fun schedulePeriodicWidgetRefresh() {
        try {
            val am = getSystemService(Context.ALARM_SERVICE) as AlarmManager
            val pi = PendingIntent.getBroadcast(
                this,
                501,
                Intent(this, BootReceiver::class.java).apply { action = BootReceiver.ACTION_REFRESH_WIDGETS },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            am.setInexactRepeating(
                AlarmManager.RTC,
                System.currentTimeMillis() + AlarmManager.INTERVAL_HALF_HOUR,
                AlarmManager.INTERVAL_HALF_HOUR,
                pi
            )
        } catch (_: Exception) {
        }
    }

    private fun notifyOverlayRefresh() {
        if (OverlayService.isRunning) {
            startService(Intent(this, OverlayService::class.java).apply {
                action = OverlayService.ACTION_REFRESH_UI
            })
        }
    }

    private fun hasLocationPermission(): Boolean {
        val fine = ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        val coarse = ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
        return fine || coarse
    }

    private fun hasAudioPermission(): Boolean {
        val perm = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            Manifest.permission.READ_MEDIA_AUDIO
        } else {
            Manifest.permission.READ_EXTERNAL_STORAGE
        }
        return ContextCompat.checkSelfPermission(this, perm) == PackageManager.PERMISSION_GRANTED
    }

    private fun isNotificationServiceEnabled(): Boolean {
        val cn = ComponentName(this, MediaListenerService::class.java)
        val flat = Settings.Secure.getString(contentResolver, "enabled_notification_listeners") ?: return false
        return flat.contains(cn.flattenToString()) || flat.contains(packageName)
    }

    private fun requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.POST_NOTIFICATIONS), 101)
            }
        }
    }

    private fun formatMs(ms: Int): String {
        val totalSec = (ms / 1000).coerceAtLeast(0)
        val m = totalSec / 60
        val s = totalSec % 60
        return String.format(Locale.ENGLISH, "%d:%02d", m, s)
    }

    private fun dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()
}
