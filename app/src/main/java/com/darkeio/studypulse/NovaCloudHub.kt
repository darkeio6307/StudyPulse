package com.darkeio.studypulse

import android.annotation.SuppressLint
import android.app.Activity
import android.app.ActivityManager
import android.app.AlarmManager
import android.app.Application
import android.app.DatePickerDialog
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.TimePickerDialog
import android.content.BroadcastReceiver
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.animation.ValueAnimator
import android.graphics.Color
import android.graphics.ColorFilter
import android.graphics.LinearGradient
import android.graphics.PixelFormat
import android.graphics.drawable.Drawable
import android.graphics.Outline
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.graphics.drawable.ClipDrawable
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.LayerDrawable
import android.graphics.drawable.RippleDrawable
import android.text.TextPaint
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.text.InputType
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.TextUtils
import android.text.style.BackgroundColorSpan
import android.text.style.ForegroundColorSpan
import android.text.style.StyleSpan
import androidx.appcompat.app.AlertDialog
import android.util.Base64
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.view.ViewOutlineProvider
import android.view.ViewGroup
import android.view.animation.DecelerateInterpolator
import android.view.animation.LinearInterpolator
import android.view.animation.OvershootInterpolator
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import android.widget.Button
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.bumptech.glide.Glide
import com.bumptech.glide.load.DecodeFormat
import com.bumptech.glide.load.engine.DiskCacheStrategy
import com.google.android.gms.auth.api.signin.GoogleSignIn
import com.google.android.gms.auth.api.signin.GoogleSignInOptions
import com.google.android.gms.common.api.ApiException
import com.google.android.gms.common.api.Scope
import androidx.appcompat.widget.SwitchCompat
import android.content.ContentValues
import android.os.Environment
import android.provider.MediaStore
import java.io.ByteArrayInputStream
import java.io.FileInputStream
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import javax.crypto.Cipher
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.ValueEventListener
import com.onesignal.OneSignal
import com.onesignal.debug.LogLevel
import com.onesignal.notifications.INotificationReceivedEvent
import com.onesignal.notifications.INotificationServiceExtension
import org.json.JSONArray
import org.json.JSONObject
import androidx.core.content.FileProvider
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

/**
 * NovaCloudHub:
 * - Google Login + Strict Admin Lock (moharshad687@gmail.com & mohammadarshad6307@gmail.com)
 * - Firebase Realtime Database Live Sync (Users, Global Date-Sheet, Notifications, Music API Sync)
 * - OneSignal Push Broadcasting + In-App Bell Notification Inbox (Date & Time | Timer)
 * - Dedicated Interactive Help Section
 */
class NovaApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        NovaCloudHub.installGlobalCrashHandler(this)
        NovaCloudHub.initFromApplication(this)
    }
}

class CloudNotifSyncReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: ""
        if (action == Intent.ACTION_BOOT_COMPLETED || action == Intent.ACTION_MY_PACKAGE_REPLACED || action == NovaCloudHub.ACTION_SYNC_CLOUD_NOTIFS) {
            NovaCloudHub.scheduleBackgroundDbSync(context)
        }
        val pending = goAsync()
        val finished = AtomicBoolean(false)
        val finishSafely = {
            if (finished.compareAndSet(false, true)) {
                try {
                    pending.finish()
                } catch (_: Throwable) {
                }
            }
        }
        Handler(Looper.getMainLooper()).postDelayed({ finishSafely() }, 9500L)
        val appCtx = context.applicationContext
        val remainingTasks = java.util.concurrent.atomic.AtomicInteger(2)
        val markBranchDone = {
            if (remainingTasks.decrementAndGet() <= 0) {
                finishSafely()
            }
        }
        try {
            NovaChatEngine.forcePullChatInboxOnce(appCtx) { markBranchDone() }
        } catch (_: Throwable) {
            markBranchDone()
        }
        NovaCloudHub.checkDatabaseNotificationsOnce(appCtx) {
            NovaPremiumSystem.checkPendingPaymentsOnceForBackground(appCtx) {
                NovaCloudHub.checkBackgroundWeatherAlertOnce(appCtx) {
                    markBranchDone()
                }
            }
        }
    }
}

object NovaCloudHub {

    const val ONESIGNAL_APP_ID = "4f232aa6-5657-4840-8ca4-1f090e68a73d"
    const val ACTION_SYNC_CLOUD_NOTIFS = "com.darkeio.studypulse.ACTION_SYNC_CLOUD_NOTIFS"
    private const val PUSH_CHANNEL_ID = "novapulse_announcements_v2"
    private const val WEATHER_ALERT_CHANNEL_ID = "novapulse_bad_weather_alerts_v1"

    private val ADMIN_EMAILS = setOf(
        "moharshad687@gmail.com",
        "mohammadarshad6307@gmail.com"
    )

    data class CloudNotification(
        val id: String,
        val heading: String,
        val body: String,
        val createdAtMs: Long,
        val targetAtMs: Long = 0L,
        val senderEmail: String = "",
        val badge: String = "NOTICE",
        val format: String = "NOTICE",
        val imageUrl: String = "",
        val ctaLabel: String = "",
        val ctaLink: String = "",
        val pollOptions: List<String> = emptyList(),
        val pollVotes: Map<String, Int> = emptyMap()
    )

    val NOTIFICATION_FORMATS = listOf("NOTICE", "DEADLINE", "BANNER", "POLL", "ACTION")

    data class BadgeStyle(
        val tag: String,
        val primaryHex: String,
        val secondaryHex: String,
        val textHex: String,
        val pillBgHex: String,
        val oneSignalHex: String
    )

    val NOTIFICATION_BADGES = listOf("IMPORTANT", "UPDATE", "NOTICE", "EXAM", "EVENT", "GENERAL")

    private fun resolveBadgeStyle(rawBadge: String?): BadgeStyle {
        return when (rawBadge?.trim()?.uppercase(Locale.ENGLISH)) {
            "IMPORTANT" -> BadgeStyle("IMPORTANT", "#EF4444", "#EC4899", "#FCA5A5", "#3B1219", "FFEF4444")
            "UPDATE" -> BadgeStyle("UPDATE", "#38BDF8", "#6366F1", "#7DD3FC", "#0E2A47", "FF38BDF8")
            "EXAM" -> BadgeStyle("EXAM", "#F97316", "#EF4444", "#FDBA74", "#3B1F0B", "FFF97316")
            "EVENT" -> BadgeStyle("EVENT", "#A855F7", "#EC4899", "#D8B4FE", "#2A1340", "FFA855F7")
            "GENERAL" -> BadgeStyle("GENERAL", "#22C55E", "#14B8A6", "#4ADE80", "#143B2E", "FF22C55E")
            else -> BadgeStyle("NOTICE", "#FBBF24", "#F97316", "#FDE047", "#3B2809", "FFFBBF24")
        }
    }

    data class CloudUser(
        val uid: String,
        val name: String,
        val email: String,
        val photoUrl: String,
        val lastSeenMs: Long,
        val isAdmin: Boolean,
        val appVersion: String = "",
        val deviceModel: String = ""
    )

    data class AppUpdateInfo(
        val versionName: String,
        val changelog: String,
        val apkUrl: String,
        val updatedAtMs: Long = 0L
    )

    data class CloudNewsAd(
        val id: String,
        val title: String,
        val subtitle: String = "",
        val badge: String = "NEWS",
        val slot: String = "POPUP", // POPUP, HOME, PYQ, MUSIC, ALL_BANNERS
        val imageBase64: String = "",
        val imageUrl: String = "",
        val linkUrl: String = "",
        val active: Boolean = true,
        val createdAtMs: Long = 0L
    )

    val NEWS_AD_SLOTS = listOf(
        "POPUP" to "Popup (App Open)",
        "HOME" to "Home Banner",
        "PYQ" to "PYQ Banner",
        "MUSIC" to "Music Banner",
        "ALL_BANNERS" to "All Inline Slots"
    )
    val NEWS_AD_BADGES = listOf("NEWS", "UPDATE", "EXAM", "NOTICE", "PROMO")

    private val bgExecutor = Executors.newSingleThreadExecutor()
    private val mainHandler = Handler(Looper.getMainLooper())

    // ================= GLOBAL REAL CRASH CATCHER & ON-SCREEN ERROR INSPECTOR =================
    private const val CRASH_INSPECTOR_PREFS = "novapulse_crash_inspector_v1"
    @Volatile private var crashHandlerInstalled = false
    @Volatile private var activeForegroundActivityRef: java.lang.ref.WeakReference<Activity>? = null
    @Volatile private var activeErrorInspectorDlg: android.app.Dialog? = null

    fun getActiveForegroundActivity(): Activity? {
        val act = activeForegroundActivityRef?.get() ?: return null
        return if (!act.isFinishing && !act.isDestroyed) act else null
    }

    fun buildRealErrorReport(
        context: Context?,
        title: String,
        stage: String,
        threadName: String,
        throwable: Throwable?,
        extraDetails: String = ""
    ): String {
        val tsStr = try {
            SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.ENGLISH).format(Date())
        } catch (_: Throwable) { System.currentTimeMillis().toString() }
        val appVer = if (context != null) getInstalledVersionName(context) else "?"
        val deviceStr = "${Build.MANUFACTURER} ${Build.MODEL} (Android ${Build.VERSION.RELEASE}, API ${Build.VERSION.SDK_INT})"

        val appFrames = ArrayList<String>()
        if (throwable != null) {
            var cur: Throwable? = throwable
            var depth = 0
            while (cur != null && depth < 6) {
                for (st in cur.stackTrace) {
                    if (st.className.startsWith("com.darkeio.studypulse")) {
                        val entry = "${st.fileName ?: st.className.substringAfterLast('.')}:${st.lineNumber} -> ${st.methodName}()"
                        if (!appFrames.contains(entry) && appFrames.size < 6) appFrames.add(entry)
                    }
                }
                cur = cur.cause
                depth++
            }
        }

        return buildString {
            append("=== $title ===\n")
            append("Time: $tsStr\n")
            append("Stage: $stage  |  Thread: $threadName\n")
            append("App: v$appVer  |  Device: $deviceStr\n")
            if (throwable != null) {
                append("\n[REAL ERROR]\n")
                append("${throwable.javaClass.name}: ${throwable.message ?: "(no message)"}\n")
                var cause = throwable.cause
                var cDepth = 1
                while (cause != null && cDepth <= 5) {
                    append("Caused by #$cDepth: ${cause.javaClass.name}: ${cause.message ?: "(no message)"}\n")
                    cause = cause.cause
                    cDepth++
                }
                if (appFrames.isNotEmpty()) {
                    append("\n[EXACT APP CODE LINES]\n")
                    for (af in appFrames) append("  -> $af\n")
                }
            }
            if (extraDetails.isNotBlank()) {
                append("\n[DIAGNOSTIC TRACE]\n")
                append(extraDetails.trim())
                append("\n")
            }
            if (throwable != null) {
                append("\n[STACKTRACE]\n")
                for (st in throwable.stackTrace.take(36)) {
                    append("at $st\n")
                }
                val rootCause = generateSequence(throwable.cause) { it.cause }.lastOrNull()
                if (rootCause != null && rootCause !== throwable) {
                    append("\n[ROOT CAUSE STACK]\n")
                    append("${rootCause.javaClass.name}: ${rootCause.message}\n")
                    for (st in rootCause.stackTrace.take(20)) {
                        append("at $st\n")
                    }
                }
            }
        }.trim()
    }

    fun savePendingCrashReportSync(ctx: Context, report: String) {
        try {
            ctx.applicationContext.getSharedPreferences(CRASH_INSPECTOR_PREFS, Context.MODE_PRIVATE)
                .edit()
                .putString("pending_crash_report_v1", report.take(24_000))
                .putLong("pending_crash_ts_v1", System.currentTimeMillis())
                .commit()
        } catch (_: Throwable) {}
        try {
            File(ctx.applicationContext.filesDir, "novapulse_last_crash.txt")
                .writeText(report.take(24_000), Charsets.UTF_8)
        } catch (_: Throwable) {}
    }

    fun peekPendingCrashReport(ctx: Context): String? {
        return try {
            val raw = ctx.applicationContext.getSharedPreferences(CRASH_INSPECTOR_PREFS, Context.MODE_PRIVATE)
                .getString("pending_crash_report_v1", null)
            raw?.takeIf { it.isNotBlank() }
        } catch (_: Throwable) { null }
    }

    fun clearPendingCrashReport(ctx: Context) {
        try {
            ctx.applicationContext.getSharedPreferences(CRASH_INSPECTOR_PREFS, Context.MODE_PRIVATE)
                .edit()
                .remove("pending_crash_report_v1")
                .remove("pending_crash_ts_v1")
                .apply()
        } catch (_: Throwable) {}
    }

    fun installGlobalCrashHandler(app: Application) {
        if (crashHandlerInstalled) return
        crashHandlerInstalled = true
        val appCtx = app.applicationContext

        try {
            app.registerActivityLifecycleCallbacks(object : Application.ActivityLifecycleCallbacks {
                override fun onActivityCreated(a: Activity, b: android.os.Bundle?) {
                    activeForegroundActivityRef = java.lang.ref.WeakReference(a)
                }
                override fun onActivityStarted(a: Activity) {
                    activeForegroundActivityRef = java.lang.ref.WeakReference(a)
                }
                override fun onActivityResumed(a: Activity) {
                    activeForegroundActivityRef = java.lang.ref.WeakReference(a)
                }
                override fun onActivityPaused(a: Activity) {}
                override fun onActivityStopped(a: Activity) {}
                override fun onActivitySaveInstanceState(a: Activity, outState: android.os.Bundle) {}
                override fun onActivityDestroyed(a: Activity) {
                    if (activeForegroundActivityRef?.get() === a) activeForegroundActivityRef = null
                }
            })
        } catch (_: Throwable) {}

        val prevHandler = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            val report = try {
                buildRealErrorReport(
                    context = appCtx,
                    title = "APP CRASH CAUGHT",
                    stage = "UncaughtException",
                    threadName = thread.name,
                    throwable = throwable
                )
            } catch (e: Throwable) {
                "APP CRASH (${thread.name}): ${throwable.javaClass.name}: ${throwable.message}"
            }
            savePendingCrashReportSync(appCtx, report)

            val isMain = (thread === Looper.getMainLooper().thread)
            val liveAct = getActiveForegroundActivity()
            if (!isMain && liveAct != null) {
                val summary = "${throwable.javaClass.simpleName}: ${throwable.message ?: "Background crash"} (${thread.name})"
                mainHandler.post {
                    try {
                        showRealErrorInspectorDialog(
                            activity = liveAct,
                            title = "Real Crash Caught (Background)",
                            summaryLine = summary,
                            fullReport = report,
                            isCrash = true
                        )
                    } catch (_: Throwable) {}
                }
                return@setDefaultUncaughtExceptionHandler
            }

            if (prevHandler != null) {
                prevHandler.uncaughtException(thread, throwable)
            } else {
                android.os.Process.killProcess(android.os.Process.myPid())
                System.exit(10)
            }
        }
    }

    @SuppressLint("SetTextI18n")
    fun showRealErrorInspectorDialog(
        activity: Activity,
        title: String,
        summaryLine: String,
        fullReport: String,
        isCrash: Boolean = true,
        onRetry: (() -> Unit)? = null,
        onDismissed: (() -> Unit)? = null
    ) {
        if (activity.isFinishing || activity.isDestroyed) return
        mainHandler.post {
            if (activity.isFinishing || activity.isDestroyed) return@post
            try {
                activeErrorInspectorDlg?.let { old ->
                    if (old.isShowing) old.dismiss()
                }
            } catch (_: Throwable) {}

            val d = activity.resources.displayMetrics.density
            fun dp(v: Int): Int = (v * d).toInt()
            val accentCol = if (isCrash) Color.parseColor("#EF4444") else Color.parseColor("#F59E0B")
            val badgeBg = if (isCrash) Color.parseColor("#33EF4444") else Color.parseColor("#33F59E0B")
            val badgeText = if (isCrash) "REAL CRASH LOG" else "SEND ERROR DIAGNOSTIC"

            val dlg = android.app.Dialog(activity)
            dlg.requestWindowFeature(android.view.Window.FEATURE_NO_TITLE)
            dlg.setCancelable(!isCrash)

            val root = LinearLayout(activity).apply {
                orientation = LinearLayout.VERTICAL
                background = GradientDrawable(
                    GradientDrawable.Orientation.TOP_BOTTOM,
                    intArrayOf(Color.parseColor("#FC141928"), Color.parseColor("#FE090C16"))
                ).apply {
                    cornerRadius = dp(22).toFloat()
                    setStroke(dp(1), accentCol)
                }
                setPadding(dp(16), dp(16), dp(16), dp(16))
            }

            root.addView(TextView(activity).apply {
                text = badgeText
                setTextColor(accentCol); textSize = 10f; setTypeface(null, Typeface.BOLD); letterSpacing = 0.12f
                background = GradientDrawable().apply { cornerRadius = dp(10).toFloat(); setColor(badgeBg) }
                setPadding(dp(10), dp(4), dp(10), dp(4))
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            })

            root.addView(TextView(activity).apply {
                text = title
                setTextColor(Color.WHITE); textSize = 17.5f; setTypeface(null, Typeface.BOLD)
                setPadding(0, dp(8), 0, dp(6))
            })

            if (summaryLine.isNotBlank()) {
                root.addView(TextView(activity).apply {
                    text = summaryLine
                    setTextColor(Color.parseColor("#FEF08A")); textSize = 12.6f; setTypeface(null, Typeface.BOLD)
                    background = GradientDrawable().apply {
                        cornerRadius = dp(12).toFloat()
                        setColor(Color.parseColor("#22EF4444"))
                        setStroke(dp(1), Color.parseColor("#55EF4444"))
                    }
                    setPadding(dp(11), dp(9), dp(11), dp(9))
                    layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                        bottomMargin = dp(10)
                    }
                })
            }

            val logBox = ScrollView(activity).apply {
                isVerticalScrollBarEnabled = true
                background = GradientDrawable().apply {
                    cornerRadius = dp(14).toFloat()
                    setColor(Color.parseColor("#FF050811"))
                    setStroke(dp(1), Color.parseColor("#26FFFFFF"))
                }
                setPadding(dp(11), dp(10), dp(11), dp(10))
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    (activity.resources.displayMetrics.heightPixels * 0.44f).toInt().coerceIn(dp(220), dp(420))
                ).apply { bottomMargin = dp(12) }
            }
            logBox.addView(TextView(activity).apply {
                text = fullReport
                setTextColor(Color.parseColor("#E2E8F0"))
                textSize = 10.8f
                typeface = Typeface.MONOSPACE
                setTextIsSelectable(true)
            })
            root.addView(logBox)

            val btnRow = LinearLayout(activity).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
            }
            val btnCopy = TextView(activity).apply {
                text = "Copy Error"
                setTextColor(Color.parseColor("#080C16")); textSize = 12.6f; setTypeface(null, Typeface.BOLD); gravity = Gravity.CENTER
                background = GradientDrawable().apply { cornerRadius = dp(14).toFloat(); setColor(Color.parseColor("#38BDF8")) }
                setPadding(dp(12), dp(11), dp(12), dp(11))
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.15f).apply { marginEnd = dp(8) }
                setOnClickListener {
                    val cm = activity.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    cm.setPrimaryClip(ClipData.newPlainText("NovaPulse Real Error", fullReport))
                    Toast.makeText(activity, "Full real error copied!", Toast.LENGTH_SHORT).show()
                }
            }
            btnRow.addView(btnCopy)

            if (onRetry != null) {
                val btnRetry = TextView(activity).apply {
                    text = "Retry Now"
                    setTextColor(Color.parseColor("#080C16")); textSize = 12.6f; setTypeface(null, Typeface.BOLD); gravity = Gravity.CENTER
                    background = GradientDrawable().apply { cornerRadius = dp(14).toFloat(); setColor(Color.parseColor("#4ADE80")) }
                    setPadding(dp(12), dp(11), dp(12), dp(11))
                    layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp(8) }
                    setOnClickListener {
                        try { dlg.dismiss() } catch (_: Throwable) {}
                        onRetry.invoke()
                    }
                }
                btnRow.addView(btnRetry)
            }

            val btnClose = TextView(activity).apply {
                text = if (isCrash) "Clear & Continue" else "Close"
                setTextColor(Color.WHITE); textSize = 12.4f; setTypeface(null, Typeface.BOLD); gravity = Gravity.CENTER
                background = GradientDrawable().apply {
                    cornerRadius = dp(14).toFloat()
                    setColor(Color.parseColor("#24FFFFFF"))
                    setStroke(dp(1), Color.parseColor("#3AFFFFFF"))
                }
                setPadding(dp(12), dp(11), dp(12), dp(11))
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                setOnClickListener {
                    if (isCrash) clearPendingCrashReport(activity)
                    try { dlg.dismiss() } catch (_: Throwable) {}
                }
            }
            btnRow.addView(btnClose)
            root.addView(btnRow)

            dlg.setOnDismissListener {
                if (activeErrorInspectorDlg === dlg) activeErrorInspectorDlg = null
                onDismissed?.invoke()
            }
            dlg.setContentView(root)
            dlg.window?.apply {
                setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
                setGravity(Gravity.CENTER)
                setLayout((activity.resources.displayMetrics.widthPixels * 0.93f).toInt(), ViewGroup.LayoutParams.WRAP_CONTENT)
                setDimAmount(0.72f)
            }
            activeErrorInspectorDlg = dlg
            try { dlg.show() } catch (_: Throwable) {}
        }
    }

    @Volatile
    private var initialized = false

    @Volatile
    private var listenersAttached = false

    @Volatile
    private var notificationsList: List<CloudNotification> = emptyList()

    @Volatile
    private var usersList: List<CloudUser> = emptyList()

    @Volatile
    private var globalExamList: List<ExamSheetItem> = emptyList()

    @Volatile
    private var syncedMusicApiUrl: String = ""

    @Volatile
    private var latestAppUpdate: AppUpdateInfo? = null

    @Volatile
    private var newsAdsList: List<CloudNewsAd> = emptyList()

    @Volatile
    private var startupPopupShownThisSession: Boolean = false

    private val newsBitmapCache = java.util.concurrent.ConcurrentHashMap<String, Bitmap>()

    private val appStartMs: Long = System.currentTimeMillis()
    private val alreadyNotifiedIds = HashSet<String>()

    private var onStateChangedCallback: (() -> Unit)? = null
    private var resetLoginButtonCallback: (() -> Unit)? = null

    fun resetLoginButtonState() {
        mainHandler.post {
            try {
                resetLoginButtonCallback?.invoke()
            } catch (_: Throwable) {
            }
        }
    }

    fun isAdminEmail(email: String?): Boolean {
        if (email.isNullOrBlank()) return false
        return ADMIN_EMAILS.contains(email.trim().lowercase(Locale.ENGLISH))
    }

    fun getCurrentUser(): FirebaseUser? {
        return try {
            FirebaseAuth.getInstance().currentUser
        } catch (_: Throwable) {
            null
        }
    }

    fun isSignedIn(): Boolean = getCurrentUser() != null

    fun isCurrentUserAdmin(): Boolean = isAdminEmail(getCurrentUser()?.email)

    fun getNotifications(): List<CloudNotification> = notificationsList

    fun getRegisteredUsers(): List<CloudUser> = usersList

    fun getGlobalDateSheet(): List<ExamSheetItem> = globalExamList

    fun getSyncedApiUrl(): String = syncedMusicApiUrl

    private fun cloudPrefs(context: Context) =
        context.applicationContext.getSharedPreferences("novapulse_cloud_v1", Context.MODE_PRIVATE)

    fun getSavedOneSignalRestKey(context: Context): String =
        cloudPrefs(context).getString("onesignal_rest_key", "") ?: ""

    fun saveOneSignalRestKey(context: Context, key: String) {
        cloudPrefs(context).edit().putString("onesignal_rest_key", key.trim()).apply()
    }

    private fun getDismissedNotifIds(context: Context): MutableSet<String> {
        val raw = cloudPrefs(context).getStringSet("dismissed_notif_ids", emptySet()) ?: emptySet()
        return raw.toMutableSet()
    }

    fun getVisibleNotifications(context: Context): List<CloudNotification> {
        val dismissed = getDismissedNotifIds(context)
        return notificationsList.filterNot { dismissed.contains(it.id) }
    }

    fun dismissNotificationLocally(context: Context, notifId: String) {
        val set = getDismissedNotifIds(context)
        set.add(notifId)
        cloudPrefs(context).edit().putStringSet("dismissed_notif_ids", set).apply()
        notifyUiChanged()
    }

    fun clearAllNotificationsLocally(context: Context) {
        val set = getDismissedNotifIds(context)
        for (n in notificationsList) {
            set.add(n.id)
        }
        cloudPrefs(context).edit().putStringSet("dismissed_notif_ids", set).apply()
        markAllNotificationsRead(context)
    }

    fun deleteNotificationGlobally(notifId: String, onDone: (Boolean, String) -> Unit) {
        if (!isCurrentUserAdmin()) {
            onDone(false, "Admin access required")
            return
        }
        try {
            FirebaseDatabase.getInstance()
                .getReference("notifications")
                .child(notifId)
                .removeValue()
                .addOnSuccessListener { onDone(true, "Deleted for all users") }
                .addOnFailureListener { e -> onDone(false, "Failed: ${e.message}") }
        } catch (t: Throwable) {
            onDone(false, "Error: ${t.message}")
        }
    }

    fun getUnreadNotificationCount(context: Context): Int {
        val lastRead = cloudPrefs(context).getLong("last_read_notif_ms", 0L)
        val notifUnread = getVisibleNotifications(context).count { it.createdAtMs > lastRead }
        val payPending = try { NovaPremiumSystem.getPendingPaymentCountForAdmin() } catch (_: Throwable) { 0 }
        return notifUnread + payPending
    }

    fun voteInNotificationPoll(context: Context, notifId: String, optionIndex: Int) {
        val uid = try { NovaFriendZone.resolveMyUid(context) } catch (_: Throwable) { getCurrentUser()?.uid ?: "anon" }
        cloudPrefs(context).edit().putInt("poll_vote_$notifId", optionIndex).apply()
        try {
            FirebaseDatabase.getInstance()
                .getReference("notifications")
                .child(notifId)
                .child("votes")
                .child(uid)
                .setValue(optionIndex.toString())
        } catch (_: Throwable) {}
    }

    fun markAllNotificationsRead(context: Context) {
        val latest = notificationsList.maxOfOrNull { it.createdAtMs } ?: System.currentTimeMillis()
        cloudPrefs(context).edit().putLong("last_read_notif_ms", latest).apply()
        notifyUiChanged()
    }

    /**
     * Converts Latin letters & digits to true Unicode Mathematical Sans-Serif Bold so Android/OEM
     * notification shades ALWAYS display headings & **bold** phrases visibly bold.
     */
    fun toUnicodeBold(input: String): String {
        val sb = StringBuilder(input.length * 2)
        for (ch in input) {
            when (ch) {
                in 'A'..'Z' -> sb.append(Character.toChars(0x1D5D4 + (ch - 'A')))
                in 'a'..'z' -> sb.append(Character.toChars(0x1D5EE + (ch - 'a')))
                in '0'..'9' -> sb.append(Character.toChars(0x1D7EC + (ch - '0')))
                else -> sb.append(ch)
            }
        }
        return sb.toString()
    }

    private fun formatPushBodyWithBold(input: String): String {
        val clean = input.trim()
        if (clean.isEmpty()) return ""
        val boldRegex = Regex("""\*\*(.+?)\*\*|\*(.+?)\*""")
        return boldRegex.replace(clean) { m ->
            val inner = m.groupValues[1].ifEmpty { m.groupValues[2] }
            toUnicodeBold(inner)
        }
    }

    private fun formatRichInboxBody(input: String): CharSequence {
        val ssb = SpannableStringBuilder()
        val boldRegex = Regex("""\*\*(.+?)\*\*|\*(.+?)\*""")
        var cursor = 0
        for (m in boldRegex.findAll(input)) {
            if (m.range.first > cursor) {
                ssb.append(input.substring(cursor, m.range.first))
            }
            val inner = m.groupValues[1].ifEmpty { m.groupValues[2] }
            val start = ssb.length
            ssb.append(inner)
            ssb.setSpan(StyleSpan(Typeface.BOLD), start, ssb.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            cursor = m.range.last + 1
        }
        if (cursor < input.length) {
            ssb.append(input.substring(cursor))
        }
        return ssb
    }

    fun initFromApplication(appCtx: Context) {
        val ctx = appCtx.applicationContext
        if (!initialized) {
            initialized = true
            // Zero-block Application.onCreate(): create notification channels directly without touching NovaChatEngine <clinit>,
            // and move OneSignal SDK + cache reads + AlarmManager off the main thread so Android dismisses the system N-screen in <0.3s!
            bgExecutor.execute {
                try {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                        val nm = ctx.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                        if (nm.getNotificationChannel("novapulse_friend_chat_v1") == null) {
                            nm.createNotificationChannel(
                                NotificationChannel(
                                    "novapulse_friend_chat_v1",
                                    "Friend Chat Messages",
                                    NotificationManager.IMPORTANCE_HIGH
                                ).apply {
                                    description = "Instant real-time messages from Friend Zone"
                                    enableLights(true)
                                    lightColor = Color.parseColor("#2AABEE")
                                    enableVibration(true)
                                    vibrationPattern = longArrayOf(0L, 180L, 90L, 180L)
                                    lockscreenVisibility = android.app.Notification.VISIBILITY_PUBLIC
                                    setShowBadge(true)
                                }
                            )
                        }
                        if (nm.getNotificationChannel(PUSH_CHANNEL_ID) == null) {
                            nm.createNotificationChannel(
                                NotificationChannel(
                                    PUSH_CHANNEL_ID,
                                    "NovaPulse Announcements",
                                    NotificationManager.IMPORTANCE_HIGH
                                ).apply {
                                    enableLights(true)
                                    enableVibration(true)
                                }
                            )
                        }
                    }
                } catch (_: Throwable) {}
                try {
                    OneSignal.Debug.logLevel = LogLevel.NONE
                    OneSignal.initWithContext(ctx, ONESIGNAL_APP_ID)
                    try {
                        OneSignal.User.pushSubscription.optIn()
                        OneSignal.User.pushSubscription.addObserver(object : com.onesignal.user.subscriptions.IPushSubscriptionObserver {
                            override fun onPushSubscriptionChange(state: com.onesignal.user.subscriptions.PushSubscriptionChangedState) {
                                val newId = state.current.id.trim()
                                if (newId.isNotBlank()) {
                                    try { NovaFriendZone.pushMyProfileAndPresence(ctx, force = true) } catch (_: Throwable) {}
                                }
                            }
                        })
                    } catch (_: Throwable) {}
                } catch (_: Throwable) {}
                loadCachedNotifications(ctx)
                loadCachedNewsAds(ctx)
                scheduleBackgroundDbSync(ctx)
            }
        }
        mainHandler.postDelayed({
            val curUser = getCurrentUser() ?: return@postDelayed
            bgExecutor.execute {
                try {
                    OneSignal.login(curUser.uid)
                    OneSignal.User.pushSubscription.optIn()
                    val fzUid = try { NovaFriendZone.resolveMyUid(ctx) } catch (_: Throwable) { "" }
                    if (fzUid.isNotBlank()) OneSignal.User.addTag("fz_uid", fzUid)
                } catch (_: Throwable) {}
            }
            attachFirebaseListeners(ctx)
        }, 700L)
    }

    fun scheduleBackgroundDbSync(context: Context) {
        try {
            val appCtx = context.applicationContext
            val am = appCtx.getSystemService(Context.ALARM_SERVICE) as AlarmManager
            val pi = PendingIntent.getBroadcast(
                appCtx,
                7741,
                Intent(appCtx, CloudNotifSyncReceiver::class.java).apply {
                    action = ACTION_SYNC_CLOUD_NOTIFS
                },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val pm = appCtx.getSystemService(Context.POWER_SERVICE) as? android.os.PowerManager
            val unrestricted = Build.VERSION.SDK_INT < Build.VERSION_CODES.M || (pm?.isIgnoringBatteryOptimizations(appCtx.packageName) == true)
            val nextDelayMs = if (unrestricted) 3L * 60_000L else 10L * 60_000L
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, System.currentTimeMillis() + nextDelayMs, pi)
            } else {
                am.setInexactRepeating(
                    AlarmManager.RTC_WAKEUP,
                    System.currentTimeMillis() + 60_000L,
                    AlarmManager.INTERVAL_FIFTEEN_MINUTES,
                    pi
                )
            }
        } catch (_: Throwable) {
        }
    }

    fun checkDatabaseNotificationsOnce(appCtx: Context, onDone: () -> Unit = {}) {
        try {
            FirebaseDatabase.getInstance()
                .getReference("notifications")
                .limitToLast(10)
                .get()
                .addOnSuccessListener { snap ->
                    try {
                        processNotificationSnapshot(appCtx, snap, updateUiCache = false)
                    } catch (_: Throwable) {
                    }
                    onDone()
                }
                .addOnFailureListener {
                    onDone()
                }
        } catch (_: Throwable) {
            onDone()
        }
    }

    fun init(context: Context, onStateChanged: () -> Unit) {
        val appCtx = context.applicationContext
        onStateChangedCallback = onStateChanged
        initFromApplication(appCtx)

        mainHandler.postDelayed({
            val user = getCurrentUser()
            if (user != null) {
                bgExecutor.execute { syncUserProfileToFirebase(appCtx, user) }
                attachFirebaseListeners(appCtx)
            }
        }, 450L)
    }

    private fun notifyUiChanged() {
        mainHandler.post {
            try {
                onStateChangedCallback?.invoke()
            } catch (_: Throwable) {
            }
        }
    }

    // ================= GOOGLE SIGN-IN + FIREBASE AUTH =================

    fun buildGoogleSignInIntent(context: Context): Intent? {
        return try {
            val webClientIdRes = context.resources.getIdentifier(
                "default_web_client_id",
                "string",
                context.packageName
            )
            val gsoBuilder = GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN)
                .requestEmail()
                .requestProfile()
                .requestScopes(Scope("https://www.googleapis.com/auth/drive.appdata"))
            if (webClientIdRes != 0) {
                gsoBuilder.requestIdToken(context.getString(webClientIdRes))
            }
            val client = GoogleSignIn.getClient(context, gsoBuilder.build())
            client.signInIntent
        } catch (_: Throwable) {
            null
        }
    }

    fun handleGoogleSignInResult(
        activity: Activity,
        data: Intent?,
        onComplete: (Boolean, String) -> Unit
    ) {
        try {
            val task = GoogleSignIn.getSignedInAccountFromIntent(data)
            val account = task.getResult(ApiException::class.java)
            val idToken = account?.idToken
            if (idToken.isNullOrBlank()) {
                resetLoginButtonState()
                onComplete(false, "Google ID token missing. Verify SHA-1 & google-services.json in Firebase.")
                return
            }

            val credential = GoogleAuthProvider.getCredential(idToken, null)
            FirebaseAuth.getInstance().signInWithCredential(credential)
                .addOnCompleteListener(activity) { authTask ->
                    resetLoginButtonState()
                    if (authTask.isSuccessful) {
                        val user = FirebaseAuth.getInstance().currentUser
                        if (user != null) {
                            syncUserProfileToFirebase(activity.applicationContext, user)
                            attachFirebaseListeners(activity.applicationContext)
                        }
                        notifyUiChanged()
                        val label = if (isAdminEmail(user?.email)) {
                            "Welcome Admin (${user?.email})!"
                        } else {
                            "Signed in as ${user?.displayName ?: user?.email ?: "Student"}"
                        }
                        onComplete(true, label)
                    } else {
                        val err = authTask.exception?.localizedMessage ?: "Firebase Auth failed"
                        onComplete(false, err)
                    }
                }
        } catch (e: ApiException) {
            resetLoginButtonState()
            val msg = if (e.statusCode == 12501) {
                "Google Sign-In cancelled"
            } else {
                "Google Sign-In Error (${e.statusCode}): Check SHA-1 in Firebase Console"
            }
            onComplete(false, msg)
        } catch (t: Throwable) {
            resetLoginButtonState()
            onComplete(false, "Sign-In failed: ${t.message}")
        }
    }

    fun signOut(context: Context, onDone: () -> Unit) {
        listenersAttached = false
        resetLoginButtonState()
        try {
            FirebaseAuth.getInstance().signOut()
        } catch (_: Throwable) {
        }
        try {
            OneSignal.logout()
        } catch (_: Throwable) {
        }
        try {
            val gso = GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN).build()
            GoogleSignIn.getClient(context, gso).signOut().addOnCompleteListener {
                notifyUiChanged()
                onDone()
            }
        } catch (_: Throwable) {
            notifyUiChanged()
            onDone()
        }
    }

    private fun syncUserProfileToFirebase(appCtx: Context, user: FirebaseUser) {
        val email = user.email ?: ""
        val isAdmin = isAdminEmail(email)
        try {
            OneSignal.login(user.uid)
            if (email.isNotBlank()) OneSignal.User.addEmail(email)
            OneSignal.User.addTag("is_admin", if (isAdmin) "true" else "false")
            val fzUid = try { NovaFriendZone.resolveMyUid(appCtx) } catch (_: Throwable) { "" }
            if (fzUid.isNotBlank()) OneSignal.User.addTag("fz_uid", fzUid)
        } catch (_: Throwable) {
        }

        try {
            val db = FirebaseDatabase.getInstance()
            val devMan = Build.MANUFACTURER?.trim().orEmpty()
            val devMod = Build.MODEL?.trim().orEmpty()
            val cleanDevice = if (devMod.startsWith(devMan, ignoreCase = true)) devMod else "$devMan $devMod".trim()
            val installedVer = getInstalledVersionName(appCtx)
            val userMap = hashMapOf<String, Any>(
                "uid" to user.uid,
                "name" to (user.displayName ?: email.substringBefore("@").ifBlank { "Student" }),
                "email" to email,
                "photoUrl" to (NovaFriendZone.resolveMyPhotoUrl(appCtx).ifBlank { user.photoUrl?.toString() ?: "" }),
                "lastSeenMs" to System.currentTimeMillis(),
                "isAdmin" to isAdmin,
                "appVersion" to installedVer,
                "deviceModel" to cleanDevice.take(36)
            )
            db.getReference("users").child(user.uid).updateChildren(userMap)
        } catch (_: Throwable) {
        }
    }

    // ================= FIREBASE REALTIME LISTENERS + DB->PANEL ENGINE =================

    private fun markPanelIdPosted(appCtx: Context, notifId: String) {
        alreadyNotifiedIds.add(notifId)
        val prefs = cloudPrefs(appCtx)
        val set = (prefs.getStringSet("panel_posted_ids", emptySet()) ?: emptySet()).toMutableSet()
        set.add(notifId)
        val trimmed = if (set.size > 90) set.toList().takeLast(90).toSet() else set
        prefs.edit().putStringSet("panel_posted_ids", trimmed).apply()
    }

    private fun processNotificationSnapshot(appCtx: Context, snapshot: DataSnapshot, updateUiCache: Boolean) {
        val list = mutableListOf<CloudNotification>()
        val prefs = cloudPrefs(appCtx)
        val firstRun = !prefs.contains("last_panel_notified_ms")
        var lastPanelMs = prefs.getLong("last_panel_notified_ms", 0L)
        if (firstRun || lastPanelMs == 0L) {
            // Look back 3 hours on first launch so recent Admin announcements are NOT skipped!
            lastPanelMs = System.currentTimeMillis() - (3L * 60L * 60L * 1000L)
            prefs.edit().putLong("last_panel_notified_ms", lastPanelMs).apply()
        }

        val postedSet = (prefs.getStringSet("panel_posted_ids", emptySet()) ?: emptySet()).toMutableSet()
        var maxNewMs = lastPanelMs
        val freshToPost = mutableListOf<CloudNotification>()

        for (child in snapshot.children) {
            val id = child.key ?: continue
            val heading = child.child("heading").getValue(String::class.java) ?: continue
            val body = child.child("body").getValue(String::class.java) ?: ""
            val createdAt = child.child("createdAtMs").getValue(Long::class.java) ?: 0L
            val targetAt = child.child("targetAtMs").getValue(Long::class.java) ?: 0L
            val sender = child.child("senderEmail").getValue(String::class.java) ?: ""
            val badge = child.child("badge").getValue(String::class.java)?.trim()?.ifBlank { "NOTICE" } ?: "NOTICE"
            val format = child.child("format").getValue(String::class.java)?.trim()?.uppercase(Locale.ENGLISH)?.ifBlank { "NOTICE" } ?: "NOTICE"
            val imageUrl = child.child("imageUrl").getValue(String::class.java)?.trim() ?: ""
            val ctaLabel = child.child("ctaLabel").getValue(String::class.java)?.trim() ?: ""
            val ctaLink = child.child("ctaLink").getValue(String::class.java)?.trim() ?: ""
            val pollOpts = mutableListOf<String>()
            for (optSnap in child.child("pollOptions").children) {
                optSnap.getValue(String::class.java)?.trim()?.takeIf { it.isNotEmpty() }?.let { pollOpts.add(it) }
            }
            val pollVotes = HashMap<String, Int>()
            for (vSnap in child.child("votes").children) {
                val choice = vSnap.getValue(String::class.java)?.trim().orEmpty()
                if (choice.isNotEmpty()) pollVotes[choice] = (pollVotes[choice] ?: 0) + 1
            }
            val item = CloudNotification(
                id = id, heading = heading, body = body, createdAtMs = createdAt,
                targetAtMs = targetAt, senderEmail = sender, badge = badge,
                format = format, imageUrl = imageUrl, ctaLabel = ctaLabel, ctaLink = ctaLink,
                pollOptions = pollOpts, pollVotes = pollVotes
            )
            list.add(item)

            if (createdAt > lastPanelMs && !postedSet.contains(id) && alreadyNotifiedIds.add(id)) {
                freshToPost.add(item)
                if (createdAt > maxNewMs) maxNewMs = createdAt
            }
        }

        if (freshToPost.isNotEmpty()) {
            val maxToShow = if (firstRun) 1 else 3
            val toDeliver = freshToPost.sortedBy { it.createdAtMs }.takeLast(maxToShow)
            for (item in freshToPost) {
                postedSet.add(item.id)
            }
            val trimmedPosted = if (postedSet.size > 90) postedSet.toList().takeLast(90).toSet() else postedSet
            prefs.edit()
                .putLong("last_panel_notified_ms", maxNewMs)
                .putStringSet("panel_posted_ids", trimmedPosted)
                .apply()

            bgExecutor.execute {
                for (item in toDeliver) {
                    postBrandedAnnouncementNotification(
                        appCtx,
                        item.heading,
                        item.body,
                        item.badge,
                        notifId = (item.id.hashCode() and 0x7FFF) + 720
                    )
                }
            }
        }

        if (updateUiCache) {
            val sorted = list.sortedByDescending { it.createdAtMs }
            val prevSig = notificationsList.joinToString(",") { "${it.id}:${it.pollVotes.values.sum()}" }
            val newSig = sorted.joinToString(",") { "${it.id}:${it.pollVotes.values.sum()}" }
            notificationsList = sorted
            if (prevSig != newSig) {
                bgExecutor.execute { saveCachedNotifications(appCtx, sorted) }
                notifyUiChanged()
            }
        }
    }

    fun attachFirebaseListeners(appCtx: Context) {
        if (listenersAttached) return
        listenersAttached = true
        mainHandler.postDelayed({ maybeRunSmartAutoBackupAsync(appCtx) }, 8000L)

        try {
            val db = FirebaseDatabase.getInstance()

            // 1. Live Notifications Inbox Listener
            db.getReference("notifications").limitToLast(50)
                .addValueEventListener(object : ValueEventListener {
                    override fun onDataChange(snapshot: DataSnapshot) {
                        processNotificationSnapshot(appCtx, snapshot, updateUiCache = true)
                    }

                    override fun onCancelled(error: DatabaseError) {}
                })

            // 2. Global Date-Sheet Listener (syncs Admin's Date-Sheet to every phone + auto-schedules 24H alert!)
            db.getReference("global_datesheet")
                .addValueEventListener(object : ValueEventListener {
                    override fun onDataChange(snapshot: DataSnapshot) {
                        val exams = mutableListOf<ExamSheetItem>()
                        val timeFmt = SimpleDateFormat("h:mm a", Locale.ENGLISH)
                        for (child in snapshot.children) {
                            val subject = child.child("subject").getValue(String::class.java) ?: continue
                            val dateMillis = child.child("dateMillis").getValue(Long::class.java) ?: continue
                            val idInt = child.child("id").getValue(Int::class.java)
                                ?: ((child.key?.hashCode() ?: subject.hashCode()) and 0x7FFF) + 1200
                            exams.add(
                                ExamSheetItem(
                                    id = idInt,
                                    subject = subject,
                                    dateMillis = dateMillis,
                                    timeText = timeFmt.format(Date(dateMillis)),
                                    note = "",
                                    remindBeforeMinutes = 60
                                )
                            )
                        }
                        val sortedExams = exams.sortedBy { it.dateMillis }
                        val prevExamSig = globalExamList.joinToString(",") { "${it.id}:${it.subject}:${it.dateMillis}" }
                        val newExamSig = sortedExams.joinToString(",") { "${it.id}:${it.subject}:${it.dateMillis}" }
                        globalExamList = sortedExams
                        if (snapshot.exists() && prevExamSig != newExamSig) {
                            bgExecutor.execute {
                                try {
                                    PrefsManager(appCtx).saveExamSheetList(sortedExams)
                                    ExamReminderManager.rescheduleAll(appCtx)
                                } catch (_: Throwable) {}
                            }
                            notifyUiChanged()
                        }
                    }

                    override fun onCancelled(error: DatabaseError) {}
                })

            // 3. Remote Music API Sync Listener (Never overwrites a valid custom/global API with blank!)
            db.getReference("app_config").child("music_api_url")
                .addValueEventListener(object : ValueEventListener {
                    override fun onDataChange(snapshot: DataSnapshot) {
                        val url = snapshot.getValue(String::class.java)?.trim() ?: ""
                        if (url.startsWith("http")) {
                            syncedMusicApiUrl = url
                            PrefsManager(appCtx).customMusicApiUrl = url
                            notifyUiChanged()
                        } else if (snapshot.exists() && syncedMusicApiUrl.isBlank()) {
                            // Keep existing global/local mirror intact unless explicitly reset by Admin
                            val existing = NovaMusicEngine.getActiveGlobalApiUrl(appCtx)
                            if (existing.startsWith("http")) {
                                syncedMusicApiUrl = existing
                            }
                        }
                    }

                    override fun onCancelled(error: DatabaseError) {}
                })

            // 3b. In-App Update Metadata Listener
            db.getReference("app_config").child("latest_update")
                .addValueEventListener(object : ValueEventListener {
                    override fun onDataChange(snapshot: DataSnapshot) {
                        val ver = snapshot.child("versionName").getValue(String::class.java)?.trim() ?: ""
                        val log = snapshot.child("changelog").getValue(String::class.java)?.trim() ?: ""
                        val url = snapshot.child("apkUrl").getValue(String::class.java)?.trim() ?: ""
                        val ts = snapshot.child("updatedAtMs").getValue(Long::class.java) ?: 0L
                        latestAppUpdate = if (ver.isNotEmpty() && url.startsWith("http")) {
                            AppUpdateInfo(ver, log, url, ts)
                        } else {
                            null
                        }
                        notifyUiChanged()
                    }

                    override fun onCancelled(error: DatabaseError) {}
                })

            // 4. Registered Users Listener (ADMIN ONLY + background parse — ZERO main-thread Home rebuild lag!)
            if (isCurrentUserAdmin()) {
                db.getReference("users").limitToLast(200)
                    .addValueEventListener(object : ValueEventListener {
                        override fun onDataChange(snapshot: DataSnapshot) {
                            bgExecutor.execute {
                                val users = mutableListOf<CloudUser>()
                                for (child in snapshot.children) {
                                    val uid = child.key ?: continue
                                    val name = child.child("name").getValue(String::class.java) ?: "Student"
                                    val email = child.child("email").getValue(String::class.java) ?: ""
                                    val photo = child.child("photoUrl").getValue(String::class.java) ?: ""
                                    val lastSeen = child.child("lastSeenMs").getValue(Long::class.java) ?: 0L
                                    val adminFlag = child.child("isAdmin").getValue(Boolean::class.java) ?: isAdminEmail(email)
                                    val appVer = child.child("appVersion").getValue(String::class.java)?.trim() ?: ""
                                    val devModel = child.child("deviceModel").getValue(String::class.java)?.trim() ?: ""
                                    users.add(CloudUser(uid, name, email, photo, lastSeen, adminFlag, appVer, devModel))
                                }
                                usersList = users.sortedByDescending { it.lastSeenMs }
                            }
                        }

                        override fun onCancelled(error: DatabaseError) {}
                    })
            }

            // 5. Live News / Spotlight Ad Slots Listener (background JSON save + diff check -> 0% lag!)
            db.getReference("app_news_ads").limitToLast(40)
                .addValueEventListener(object : ValueEventListener {
                    override fun onDataChange(snapshot: DataSnapshot) {
                        bgExecutor.execute {
                            val ads = mutableListOf<CloudNewsAd>()
                            for (child in snapshot.children) {
                                val id = child.key ?: continue
                                val title = child.child("title").getValue(String::class.java)?.trim() ?: continue
                                if (title.isEmpty()) continue
                                val sub = child.child("subtitle").getValue(String::class.java)?.trim() ?: ""
                                val badge = child.child("badge").getValue(String::class.java)?.trim()?.ifBlank { "NEWS" } ?: "NEWS"
                                val slot = child.child("slot").getValue(String::class.java)?.trim()?.ifBlank { "POPUP" } ?: "POPUP"
                                val imgB64 = child.child("imageBase64").getValue(String::class.java)?.trim() ?: ""
                                val imgUrl = child.child("imageUrl").getValue(String::class.java)?.trim() ?: ""
                                val link = child.child("linkUrl").getValue(String::class.java)?.trim() ?: ""
                                val active = child.child("active").getValue(Boolean::class.java) ?: true
                                val created = child.child("createdAtMs").getValue(Long::class.java) ?: 0L
                                ads.add(CloudNewsAd(id, title, sub, badge, slot, imgB64, imgUrl, link, active, created))
                            }
                            val sorted = ads.sortedByDescending { it.createdAtMs }
                            val prevSig = newsAdsList.joinToString(",") { "${it.id}:${it.active}:${it.title}" }
                            val newSig = sorted.joinToString(",") { "${it.id}:${it.active}:${it.title}" }
                            newsAdsList = sorted
                            if (prevSig != newSig) {
                                saveCachedNewsAds(appCtx, sorted)
                                notifyUiChanged()
                            }
                        }
                    }

                    override fun onCancelled(error: DatabaseError) {}
                })

            // 6. Start Payment Request Watchers automatically once Auth & Firebase are active!
            try { NovaPremiumSystem.startPaymentWatchers(appCtx) } catch (_: Throwable) {}
            // 7. Attach live Friend Chat inbox bridge & guarantee OneSignal tags for killed-app background push!
            try {
                getCurrentUser()?.let { u ->
                    OneSignal.login(u.uid)
                    OneSignal.User.pushSubscription.optIn()
                }
                val fzUid = NovaFriendZone.resolveMyUid(appCtx)
                if (fzUid.isNotBlank()) OneSignal.User.addTag("fz_uid", fzUid)
            } catch (_: Throwable) {}
            try { NovaFriendZone.attachIncomingChatBridgeOnly(appCtx) } catch (_: Throwable) {}
            try { NovaMusicEngine.syncGlobalAiLyricsConfigFromCloud(appCtx) } catch (_: Throwable) {}
            try { NovaIgBridge.attachCloudConfigSync(appCtx) } catch (_: Throwable) {}
        } catch (_: Throwable) {
        }
    }

    // ================= ADMIN ACTIONS (STRICTLY LOCKED TO ADMIN EMAILS) =================

    fun publishCustomNotification(
        context: Context,
        heading: String,
        body: String,
        badge: String = "NOTICE",
        format: String = "NOTICE",
        targetAtMs: Long = 0L,
        imageUrl: String = "",
        ctaLabel: String = "",
        ctaLink: String = "",
        pollOptions: List<String> = emptyList(),
        onResult: (Boolean, String) -> Unit
    ) {
        if (!isCurrentUserAdmin()) {
            onResult(false, "Unauthorized: Admin access required")
            return
        }
        val cleanHead = heading.trim()
        val cleanBody = body.trim()
        val cleanBadge = resolveBadgeStyle(badge).tag
        val cleanFormat = format.trim().uppercase(Locale.ENGLISH).ifBlank { "NOTICE" }
        if (cleanHead.isEmpty()) {
            onResult(false, "Enter a Bold Main Heading first")
            return
        }

        val appCtx = context.applicationContext
        val now = System.currentTimeMillis()
        val sender = getCurrentUser()?.email ?: "admin"

        try {
            val db = FirebaseDatabase.getInstance()
            val ref = db.getReference("notifications").push()
            ref.key?.let { markPanelIdPosted(appCtx, it) }
            val payload = hashMapOf<String, Any>(
                "heading" to cleanHead,
                "body" to cleanBody,
                "badge" to cleanBadge,
                "format" to cleanFormat,
                "imageUrl" to imageUrl.trim(),
                "ctaLabel" to ctaLabel.trim(),
                "ctaLink" to ctaLink.trim(),
                "pollOptions" to pollOptions,
                "createdAtMs" to now,
                "targetAtMs" to targetAtMs,
                "senderEmail" to sender
            )
            ref.setValue(payload)
                .addOnSuccessListener {
                    val restKey = getSavedOneSignalRestKey(appCtx)
                    if (restKey.isNotBlank()) {
                        sendOneSignalPushAsync(restKey, cleanHead, cleanBody, cleanBadge) { pushOk, pushMsg ->
                            mainHandler.post {
                                if (pushOk) {
                                    onResult(true, "[$cleanBadge] DB + Push Sent! ($pushMsg)")
                                } else {
                                    onResult(true, "Saved in DB (15m auto-sync)! OneSignal note: $pushMsg")
                                }
                            }
                        }
                    } else {
                        onResult(true, "[$cleanBadge] Sent via DB! Users get it live & via 15m background sync.")
                    }
                }
                .addOnFailureListener { e ->
                    onResult(false, "Firebase error: ${e.message}")
                }
        } catch (t: Throwable) {
            onResult(false, "Error: ${t.message}")
        }
    }

    private fun sendOneSignalPushAsync(
        restApiKey: String,
        heading: String,
        body: String,
        badge: String,
        onDone: (Boolean, String) -> Unit
    ) {
        bgExecutor.execute {
            val segmentsToTry = listOf("Total Subscriptions", "Subscribed Users")
            var lastErr = "Network error"
            for (seg in segmentsToTry) {
                var conn: HttpURLConnection? = null
                try {
                    val url = URL("https://api.onesignal.com/notifications")
                    val cleanKey = restApiKey.trim()
                    val authHeader = when {
                        cleanKey.startsWith("Key ", ignoreCase = true) || cleanKey.startsWith("Basic ", ignoreCase = true) -> cleanKey
                        cleanKey.startsWith("os_v2_", ignoreCase = true) -> "Key $cleanKey"
                        else -> "Basic $cleanKey"
                    }
                    conn = (url.openConnection() as HttpURLConnection).apply {
                        requestMethod = "POST"
                        connectTimeout = 9000
                        readTimeout = 12000
                        doOutput = true
                        setRequestProperty("Content-Type", "application/json; charset=utf-8")
                        setRequestProperty("Authorization", authHeader)
                    }

                    val style = resolveBadgeStyle(badge)
                    val boldHeading = toUnicodeBold("[${style.tag}] ${heading.replace("**", "").trim()}")
                    val formattedBody = formatPushBodyWithBold(body).ifBlank { "Tap to open NovaPulse Bell Inbox" }
                    val json = JSONObject().apply {
                        put("app_id", ONESIGNAL_APP_ID)
                        put("target_channel", "push")
                        put("included_segments", JSONArray().put(seg))
                        put("headings", JSONObject().put("en", boldHeading))
                        put("contents", JSONObject().put("en", formattedBody))
                        put("existing_android_channel_id", PUSH_CHANNEL_ID)
                        put("android_accent_color", style.oneSignalHex)
                        put("android_visibility", 1)
                        put("small_icon", "ic_notif_system")
                        put("large_icon", "ic_app_logo")
                        put("priority", 10)
                        put("ttl", 86400)
                        put("data", JSONObject().put("badge", style.tag))
                    }

                    OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use { writer ->
                        writer.write(json.toString())
                        writer.flush()
                    }

                    val code = conn.responseCode
                    val respText = try {
                        val stream = if (code in 200..299) conn.inputStream else conn.errorStream
                        stream?.bufferedReader()?.use { it.readText() } ?: ""
                    } catch (_: Exception) {
                        ""
                    }

                    if (code in 200..299) {
                        val obj = try { JSONObject(respText) } catch (_: Exception) { JSONObject() }
                        val pushId = obj.optString("id", "")
                        val errors = obj.opt("errors")
                        if (pushId.isNotBlank() && errors == null) {
                            onDone(true, "Push ID ${pushId.take(8)} ($seg)")
                            return@execute
                        } else {
                            lastErr = errors?.toString()?.take(80) ?: "0 subscribed devices in $seg"
                            if (lastErr.contains("segment", ignoreCase = true)) {
                                continue
                            }
                            onDone(false, lastErr)
                            return@execute
                        }
                    } else {
                        lastErr = if (respText.isNotBlank()) respText.take(90) else "HTTP $code"
                        if (lastErr.contains("segment", ignoreCase = true)) continue
                        onDone(false, lastErr)
                        return@execute
                    }
                } catch (e: Exception) {
                    lastErr = e.message ?: "Network error"
                } finally {
                    conn?.disconnect()
                }
            }
            onDone(false, lastErr)
        }
    }

    private fun loadAppLogoBitmap(context: Context): Bitmap? {
        return try {
            val d = ContextCompat.getDrawable(context, R.drawable.ic_app_logo)
            if (d != null) {
                val sz = 160
                val out = Bitmap.createBitmap(sz, sz, Bitmap.Config.ARGB_8888)
                val c = Canvas(out)
                d.setBounds(0, 0, sz, sz)
                d.draw(c)
                out
            } else {
                BitmapFactory.decodeResource(context.resources, R.drawable.ic_app_logo)
            }
        } catch (_: Throwable) {
            null
        }
    }

    private fun renderBrandedNotificationLogo(context: Context, badgeStyle: BadgeStyle): Bitmap {
        val size = 192
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val cx = size / 2f
        val cy = size / 2f
        val r = 84f
        val accentColor = Color.parseColor(badgeStyle.primaryHex)

        c.drawCircle(cx, cy, r, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.shader = RadialGradient(
                cx, cy - 18f, r * 1.2f,
                intArrayOf(Color.parseColor("#0D2345"), Color.parseColor("#030917")),
                floatArrayOf(0f, 1f),
                Shader.TileMode.CLAMP
            )
        })

        val logo = loadAppLogoBitmap(context)
        if (logo != null) {
            val inset = 24f
            val dst = RectF(cx - r + inset, cy - r + inset, cx + r - inset, cy + r - inset)
            c.save()
            c.clipPath(Path().apply { addCircle(cx, cy, r - 8f, Path.Direction.CW) })
            c.drawBitmap(logo, null, dst, Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
            c.restore()
            logo.recycle()
        }

        c.drawCircle(cx, cy, r - 4f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.style = Paint.Style.STROKE
            this.strokeWidth = 9f
            this.shader = LinearGradient(
                0f, 0f, size.toFloat(), size.toFloat(),
                intArrayOf(accentColor, Color.WHITE, accentColor),
                floatArrayOf(0f, 0.5f, 1f),
                Shader.TileMode.CLAMP
            )
        })
        return bmp
    }

    /**
     * Auto-detects whether the user's phone cleanly supports High-UI Rich Notifications.
     * Older Android versions or Low-RAM devices gracefully receive a crisp Normal Native Notification.
     */
    private fun supportsHighUiNotifications(appCtx: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return false
        return try {
            val am = appCtx.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
            val isLowRam = am?.isLowRamDevice ?: false
            !isLowRam
        } catch (_: Throwable) {
            true
        }
    }

    /**
     * Builds a colorful Tag Box right inside the collapsed notification title!
     * On supported devices, renders a bright colored badge box before the bold heading;
     * OEMs that strip background spans still show a clean colored/bold tag gracefully.
     */
    private fun buildColorfulNotificationTitle(badgeStyle: BadgeStyle, cleanTitle: String): CharSequence {
        val ssb = SpannableStringBuilder()
        val tagToken = " ${badgeStyle.tag} "
        ssb.append(tagToken)
        val bgColor = Color.parseColor(badgeStyle.primaryHex)
        val fgColor = if (badgeStyle.tag == "NOTICE") Color.parseColor("#030917") else Color.WHITE
        ssb.setSpan(BackgroundColorSpan(bgColor), 0, tagToken.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        ssb.setSpan(ForegroundColorSpan(fgColor), 0, tagToken.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        ssb.setSpan(StyleSpan(Typeface.BOLD), 0, tagToken.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        ssb.append("  ")
        val titleStart = ssb.length
        ssb.append(toUnicodeBold(cleanTitle))
        ssb.setSpan(StyleSpan(Typeface.BOLD), titleStart, ssb.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        return ssb
    }

    private fun renderAnnouncementBanner(
        context: Context,
        badgeStyle: BadgeStyle,
        heading: String,
        body: String
    ): Bitmap {
        val w = 960
        val h = 360
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.RGB_565)
        val c = Canvas(bmp)
        val primaryCol = Color.parseColor(badgeStyle.primaryHex)
        val secondaryCol = Color.parseColor(badgeStyle.secondaryHex)

        val rect = RectF(10f, 10f, w - 10f, h - 10f)
        val radius = 34f
        val cardPath = Path().apply { addRoundRect(rect, radius, radius, Path.Direction.CW) }

        // Deep Glassmorphism Canvas
        c.drawPath(cardPath, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.shader = LinearGradient(
                0f, 0f, w.toFloat(), h.toFloat(),
                intArrayOf(Color.parseColor("#0B1F42"), Color.parseColor("#050D1F"), Color.parseColor("#11132A")),
                floatArrayOf(0f, 0.52f, 1f),
                Shader.TileMode.CLAMP
            )
        })

        c.save()
        c.clipPath(cardPath)

        // Dual Vibrant Ambient Neon Orbs (matches tag gradient!)
        c.drawCircle(w - 110f, 55f, 270f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.shader = RadialGradient(
                w - 110f, 55f, 270f,
                Color.argb(95, Color.red(primaryCol), Color.green(primaryCol), Color.blue(primaryCol)),
                Color.TRANSPARENT,
                Shader.TileMode.CLAMP
            )
        })
        c.drawCircle(110f, h - 20f, 220f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.shader = RadialGradient(
                110f, h - 20f, 220f,
                Color.argb(65, Color.red(secondaryCol), Color.green(secondaryCol), Color.blue(secondaryCol)),
                Color.TRANSPARENT,
                Shader.TileMode.CLAMP
            )
        })

        // Frosted Top Glass Bar
        c.drawRect(RectF(10f, 10f, w - 10f, 108f), Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = Color.argb(46, 255, 255, 255)
        })
        c.drawLine(10f, 108f, w - 10f, 108f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.strokeWidth = 2f
            this.color = Color.argb(70, Color.red(primaryCol), Color.green(primaryCol), Color.blue(primaryCol))
        })

        // Left Gradient Neon Accent Bar
        c.drawRoundRect(RectF(26f, 126f, 36f, h - 34f), 6f, 6f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.shader = LinearGradient(26f, 126f, 36f, h - 34f, primaryCol, secondaryCol, Shader.TileMode.CLAMP)
        })

        // Top-Left NovaPulse Logo + Brand
        val logo = loadAppLogoBitmap(context)
        val logoRect = RectF(42f, 32f, 96f, 86f)
        if (logo != null) {
            c.save()
            c.clipPath(Path().apply { addCircle(logoRect.centerX(), logoRect.centerY(), 27f, Path.Direction.CW) })
            c.drawBitmap(logo, null, logoRect, Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
            c.restore()
            logo.recycle()
        }
        c.drawCircle(logoRect.centerX(), logoRect.centerY(), 27f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.style = Paint.Style.STROKE
            this.strokeWidth = 3f
            this.shader = LinearGradient(logoRect.left, logoRect.top, logoRect.right, logoRect.bottom, primaryCol, secondaryCol, Shader.TileMode.CLAMP)
        })
        c.drawText("NOVAPULSE LIVE", 112f, 67f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = Color.parseColor("#E2E8F0")
            this.textSize = 21f
            this.typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            this.letterSpacing = 0.12f
        })

        // Top-Right VIBRANT COLORFUL GRADIENT TAG BOX (Rang-Birangi Pill Box!)
        val pillLabel = "● ${badgeStyle.tag}"
        val pillFg = if (badgeStyle.tag == "NOTICE") Color.parseColor("#030917") else Color.WHITE
        val pillTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = pillFg
            this.textSize = 23f
            this.typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            this.textAlign = Paint.Align.CENTER
            this.letterSpacing = 0.06f
        }
        val pillW = (pillTextPaint.measureText(pillLabel) + 60f).coerceAtLeast(188f)
        val pillRect = RectF(w - 34f - pillW, 33f, w - 34f, 85f)
        c.drawRoundRect(pillRect, 26f, 26f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.shader = LinearGradient(pillRect.left, pillRect.top, pillRect.right, pillRect.bottom, primaryCol, secondaryCol, Shader.TileMode.CLAMP)
        })
        c.drawRoundRect(pillRect, 26f, 26f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.style = Paint.Style.STROKE
            this.strokeWidth = 2.5f
            this.color = Color.argb(175, 255, 255, 255)
        })
        c.drawText(pillLabel, pillRect.centerX(), pillRect.centerY() + 8f, pillTextPaint)

        // Main Bold Heading
        val headPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = Color.WHITE
            this.textSize = 42f
            this.typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val cleanHead = TextUtils.ellipsize(heading.replace("**", ""), headPaint, w - 108f, TextUtils.TruncateAt.END).toString()
        c.drawText(cleanHead, 56f, 174f, headPaint)

        // Clean Body Lines (up to 3 wrapped lines so full message reads smoothly)
        val bodyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = Color.parseColor("#CBD5E1")
            this.textSize = 25f
        }
        val cleanBody = body.replace("**", "").trim()
        if (cleanBody.isNotEmpty()) {
            val maxW = w - 108f
            val words = cleanBody.split(Regex("\\s+"))
            val wrapped = mutableListOf(StringBuilder())
            for (word in words) {
                val cur = wrapped.last()
                val trial = if (cur.isEmpty()) word else "$cur $word"
                if (bodyPaint.measureText(trial) <= maxW || wrapped.size >= 3) {
                    if (cur.isNotEmpty()) cur.append(" ")
                    cur.append(word)
                } else {
                    wrapped.add(StringBuilder(word))
                }
            }
            val startY = 224f
            for (i in 0 until minOf(wrapped.size, 3)) {
                val rawLine = wrapped[i].toString()
                val lineOut = if (i == 2) {
                    TextUtils.ellipsize(rawLine, bodyPaint, maxW, TextUtils.TruncateAt.END).toString()
                } else rawLine
                c.drawText(lineOut, 56f, startY + (i * 36f), bodyPaint)
            }
        }

        c.restore()

        // Outer Luminous Gradient Border
        c.drawPath(cardPath, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.style = Paint.Style.STROKE
            this.strokeWidth = 4.5f
            this.shader = LinearGradient(0f, 0f, w.toFloat(), h.toFloat(), primaryCol, secondaryCol, Shader.TileMode.CLAMP)
        })
        return bmp
    }

    fun postBrandedAnnouncementNotification(
        context: Context,
        heading: String,
        body: String,
        badge: String = "NOTICE",
        notifId: Int = 711
    ) {
        val appCtx = context.applicationContext
        val style = resolveBadgeStyle(badge)
        val rawTitle = heading.trim().ifEmpty { "NovaPulse Announcement" }
        val cleanTitle = rawTitle.replace("**", "")
        val plainTitle = toUnicodeBold("[${style.tag}] $cleanTitle")
        val rawBody = body.trim().ifEmpty { "Tap to read full details in NovaPulse Bell Inbox." }
        val displayBody = formatPushBodyWithBold(rawBody)

        try {
            val nm = appCtx.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                nm.createNotificationChannel(
                    NotificationChannel(
                        PUSH_CHANNEL_ID,
                        "NovaPulse Announcements",
                        NotificationManager.IMPORTANCE_HIGH
                    ).apply {
                        enableLights(true)
                        lightColor = Color.parseColor(style.primaryHex)
                        enableVibration(true)
                    }
                )
            }
            val openPi = PendingIntent.getActivity(
                appCtx,
                notifId,
                Intent(appCtx, MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val highUiSupported = supportsHighUiNotifications(appCtx)

            // Path A: High-UI Mode (Colorful Tag Box in title + Vibrant Glassmorphic Card with Gradient Tag Box!)
            if (highUiSupported) {
                try {
                    val logoBmp = renderBrandedNotificationLogo(appCtx, style)
                    val richTitle = buildColorfulNotificationTitle(style, cleanTitle)
                    val bannerBmp = renderAnnouncementBanner(appCtx, style, cleanTitle, rawBody)

                    val richBuilder = NotificationCompat.Builder(appCtx, PUSH_CHANNEL_ID)
                        .setSmallIcon(R.drawable.ic_notif_system)
                        .setLargeIcon(logoBmp)
                        .setColor(Color.parseColor(style.primaryHex))
                        .setSubText("● ${style.tag}")
                        .setContentTitle(richTitle)
                        .setContentText(displayBody)
                        .setContentIntent(openPi)
                        .setAutoCancel(true)
                        .setDefaults(NotificationCompat.DEFAULT_ALL)
                        .setCategory(NotificationCompat.CATEGORY_MESSAGE)
                        .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
                        .setPriority(NotificationCompat.PRIORITY_HIGH)
                        .setStyle(
                            NotificationCompat.BigPictureStyle()
                                .bigPicture(bannerBmp)
                                .bigLargeIcon(null as Bitmap?)
                                .setBigContentTitle(richTitle)
                                .setSummaryText(displayBody)
                        )

                    nm.notify(notifId, richBuilder.build())
                    return
                } catch (_: Throwable) {
                    // Gracefully fall through to Path B (Normal Notification) on restrictive OEMs!
                }
            }

            // Path B: Universal Normal Notification Fallback (100% compatible with EVERY Android phone!)
            val normalBuilder = NotificationCompat.Builder(appCtx, PUSH_CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_notif_system)
                .setColor(Color.parseColor(style.primaryHex))
                .setSubText(style.tag)
                .setContentTitle(plainTitle)
                .setContentText(displayBody)
                .setStyle(
                    NotificationCompat.BigTextStyle()
                        .setBigContentTitle(plainTitle)
                        .bigText(displayBody)
                )
                .setContentIntent(openPi)
                .setAutoCancel(true)
                .setDefaults(NotificationCompat.DEFAULT_ALL)
                .setCategory(NotificationCompat.CATEGORY_MESSAGE)
                .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
                .setPriority(NotificationCompat.PRIORITY_HIGH)
            nm.notify(notifId, normalBuilder.build())
        } catch (_: Throwable) {
        }
    }

    // ================= SMART BAD WEATHER ALERT SYSTEM =================

    private data class BadWeatherAlert(
        val key: String,
        val severity: Int, // 2 = Moderate, 3 = Severe
        val badge: String,
        val title: String,
        val message: String,
        val accentHex: String
    )

    private fun evaluateBadWeather(w: WeatherData): BadWeatherAlert? {
        val city = w.cityName.ifBlank { "Your Area" }
        val desc = WeatherManager.describeCode(w.weatherCode)
        val statsLine = "${w.tempC}°C (Feels ${w.feelsLikeC}°C) • Wind ${w.windKmh} km/h • Rain ${w.rainChance}%"

        return when {
            w.weatherCode in setOf(95, 96, 99) -> BadWeatherAlert(
                key = "THUNDERSTORM",
                severity = 3,
                badge = "STORM ALERT",
                title = "Thunderstorm Alert • $city",
                message = "$desc ($statsLine). Tez bijli aur toofan ka khatra hai — ghar ke andar safe raho!",
                accentHex = "#EF4444"
            )
            w.weatherCode in setOf(65, 67, 82) || w.rainChance.toDouble() >= 85.0 -> BadWeatherAlert(
                key = "HEAVY_RAIN",
                severity = 3,
                badge = "HEAVY RAIN",
                title = "Heavy Rain Alert • $city",
                message = "$desc ($statsLine). Tez baarish hone wali hai — bahar jao to umbrella zaroor lena!",
                accentHex = "#38BDF8"
            )
            w.tempC.toDouble() >= 42.0 || w.feelsLikeC.toDouble() >= 45.0 -> BadWeatherAlert(
                key = "HEATWAVE",
                severity = 3,
                badge = "HEATWAVE",
                title = "Extreme Heat Alert • $city",
                message = "$statsLine. Bahut tez garmi aur loo chal rahi hai — paani pite raho aur dhoop se bacho!",
                accentHex = "#F97316"
            )
            w.windKmh.toDouble() >= 35.0 -> BadWeatherAlert(
                key = "HIGH_WIND",
                severity = 2,
                badge = "WIND ALERT",
                title = "Strong Wind / Aandhi • $city",
                message = "$desc ($statsLine). Tez hawa chal rahi hai — khidki band rakho aur dhyan se bahar niklo.",
                accentHex = "#FBBF24"
            )
            w.weatherCode in setOf(61, 63, 66, 80, 81) || w.rainChance.toDouble() >= 70.0 -> BadWeatherAlert(
                key = "RAIN",
                severity = 2,
                badge = "RAIN ALERT",
                title = "Rain Expected • $city",
                message = "$desc ($statsLine). Mausam kharab aur baarish ka chance hai — umbrella sath rakhna.",
                accentHex = "#38BDF8"
            )
            w.weatherCode in setOf(45, 48) || w.tempC.toDouble() <= 6.0 -> BadWeatherAlert(
                key = "FOG_COLD",
                severity = 2,
                badge = "COLD / FOG",
                title = if (w.weatherCode in setOf(45, 48)) "Dense Fog Alert • $city" else "Cold Wave Alert • $city",
                message = "$desc ($statsLine). Ghana kohra / tez thand hai — garam kapde pehno aur sambhal ke chalna!",
                accentHex = "#818CF8"
            )
            w.weatherCode in setOf(51, 53, 55, 56, 57) -> BadWeatherAlert(
                key = "DRIZZLE",
                severity = 2,
                badge = "WEATHER",
                title = "Drizzle & Bad Weather • $city",
                message = "$desc ($statsLine). Halki baarish shuru ho rahi hai — bahar jaane se pehle taiyar rehna.",
                accentHex = "#60A5FA"
            )
            else -> null
        }
    }

    /**
     * Checks live weather and posts a rich Bad Weather Alert notification when weather turns bad.
     * Built-in 4-hour smart cooldown prevents notification spam (unless severity escalates to Severe!).
     */
    fun checkAndNotifyBadWeather(context: Context, weather: WeatherData, forceTest: Boolean = false) {
        val appCtx = context.applicationContext
        val evaluated = evaluateBadWeather(weather)
        val alert = if (evaluated != null) {
            evaluated
        } else if (forceTest) {
            val city = weather.cityName.ifBlank { "Your City" }
            BadWeatherAlert(
                key = "TEST_STORM",
                severity = 3,
                badge = "WEATHER ALERT",
                title = "Bad Weather Alert (Test) • $city",
                message = "Live: ${weather.tempC}°C • Wind ${weather.windKmh} km/h • Rain ${weather.rainChance}%. Jab bhi baarish, aandhi, kohra ya tez garmi hogi, aisa alert aayega!",
                accentHex = "#38BDF8"
            )
        } else {
            return
        }

        val p = cloudPrefs(appCtx)
        val now = System.currentTimeMillis()
        if (!forceTest) {
            val lastKey = p.getString("last_bad_weather_key", "") ?: ""
            val lastMs = p.getLong("last_bad_weather_ms", 0L)
            val lastSev = p.getInt("last_bad_weather_sev", 0)
            val cooldownMs = 4L * 60L * 60L * 1000L // 4 hours cooldown for same/lower severity
            if ((now - lastMs) < cooldownMs && (alert.key == lastKey || alert.severity <= lastSev)) {
                return
            }
            p.edit()
                .putString("last_bad_weather_key", alert.key)
                .putLong("last_bad_weather_ms", now)
                .putInt("last_bad_weather_sev", alert.severity)
                .apply()
        }

        postBadWeatherNotificationInternal(appCtx, alert)
    }

    fun postTestBadWeatherAlert(context: Context, cached: WeatherData?) {
        if (cached != null) {
            checkAndNotifyBadWeather(context, cached, forceTest = true)
            return
        }
        val appCtx = context.applicationContext
        val sampleAlert = BadWeatherAlert(
            key = "TEST_STORM",
            severity = 3,
            badge = "WEATHER ALERT",
            title = "Bad Weather Alert (Test)",
            message = "Jab bhi baarish, tez aandhi, kohra ya tez garmi hogi, NovaPulse aapko turant aisa alert bhejega!",
            accentHex = "#38BDF8"
        )
        postBadWeatherNotificationInternal(appCtx, sampleAlert)
    }

    private fun postBadWeatherNotificationInternal(appCtx: Context, alert: BadWeatherAlert) {
        try {
            val nm = appCtx.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val accentColor = Color.parseColor(alert.accentHex)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                nm.createNotificationChannel(
                    NotificationChannel(
                        WEATHER_ALERT_CHANNEL_ID,
                        "Bad Weather Alerts",
                        NotificationManager.IMPORTANCE_HIGH
                    ).apply {
                        description = "Alerts for thunderstorm, heavy rain, dense fog, strong wind & heatwave"
                        enableLights(true)
                        lightColor = accentColor
                        enableVibration(true)
                    }
                )
            }

            val openIntent = Intent(appCtx, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
                putExtra(WidgetRefreshHelper.EXTRA_WIDGET_ACTION, WidgetRefreshHelper.ACTION_OPEN_WEATHER)
            }
            val openPi = PendingIntent.getActivity(
                appCtx,
                9812,
                openIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val boldTitle = toUnicodeBold(alert.title)
            val badgeStyle = BadgeStyle(alert.badge, alert.accentHex, "#38BDF8", "#FFFFFF", "#0E2A47", "FF38BDF8")
            val logoBmp = try { renderBrandedNotificationLogo(appCtx, badgeStyle) } catch (_: Throwable) { null }

            val builder = NotificationCompat.Builder(appCtx, WEATHER_ALERT_CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_notif_system)
                .setColor(accentColor)
                .setSubText(alert.badge)
                .setContentTitle(boldTitle)
                .setContentText(alert.message)
                .setStyle(
                    NotificationCompat.BigTextStyle()
                        .setBigContentTitle(boldTitle)
                        .bigText(alert.message)
                )
                .setContentIntent(openPi)
                .setAutoCancel(true)
                .setDefaults(NotificationCompat.DEFAULT_ALL)
                .setCategory(NotificationCompat.CATEGORY_ALARM)
                .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
                .setPriority(NotificationCompat.PRIORITY_HIGH)

            if (logoBmp != null) {
                builder.setLargeIcon(logoBmp)
            }
            nm.notify(9812, builder.build())
        } catch (_: Throwable) {
        }
    }

    /**
     * Background weather check invoked by CloudNotifSyncReceiver (throttled to 30 min to save battery & data).
     */
    fun checkBackgroundWeatherAlertOnce(appCtx: Context, onDone: () -> Unit = {}) {
        val p = cloudPrefs(appCtx)
        val now = System.currentTimeMillis()
        val lastCheck = p.getLong("last_bg_weather_check_ms", 0L)
        if ((now - lastCheck) < 30L * 60L * 1000L) {
            onDone()
            return
        }
        p.edit().putLong("last_bg_weather_check_ms", now).apply()
        try {
            val wm = WeatherManager(appCtx)
            val finished = AtomicBoolean(false)
            val finishSafe = {
                if (finished.compareAndSet(false, true)) {
                    try { wm.shutdown() } catch (_: Throwable) {}
                    onDone()
                }
            }
            mainHandler.postDelayed({ finishSafe() }, 6500L)
            wm.fetchRealTimeWeather { fresh ->
                if (fresh != null) {
                    checkAndNotifyBadWeather(appCtx, fresh, forceTest = false)
                }
                finishSafe()
            }
        } catch (_: Throwable) {
            onDone()
        }
    }

    fun triggerLocalAdminTestNotification(context: Context, heading: String, body: String, badge: String = "IMPORTANT") {
        if (!isCurrentUserAdmin()) return
        val h = heading.trim().ifEmpty { "Tomorrow Physics Test!" }
        val b = body.trim().ifEmpty { "Bring your **Admit Card** & formula sheet before **8:30 AM**." }
        postBrandedAnnouncementNotification(context, h, b, badge, notifId = 711)
    }

    fun addGlobalExamDate(
        subject: String,
        dateMillis: Long,
        onResult: (Boolean, String) -> Unit
    ) {
        if (!isCurrentUserAdmin()) {
            onResult(false, "Unauthorized: Admin access required")
            return
        }
        val cleanSub = subject.trim()
        if (cleanSub.isEmpty()) {
            onResult(false, "Enter subject name")
            return
        }
        try {
            val db = FirebaseDatabase.getInstance()
            val ref = db.getReference("global_datesheet").push()
            val idInt = ((System.currentTimeMillis() % 90000L).toInt()) + 1200
            val map = hashMapOf<String, Any>(
                "id" to idInt,
                "subject" to cleanSub,
                "dateMillis" to dateMillis
            )
            ref.setValue(map)
                .addOnSuccessListener { onResult(true, "Date-Sheet synced to all users!") }
                .addOnFailureListener { e -> onResult(false, "Failed: ${e.message}") }
        } catch (t: Throwable) {
            onResult(false, "Error: ${t.message}")
        }
    }

    fun removeGlobalExamDate(item: ExamSheetItem, onResult: (Boolean, String) -> Unit) {
        if (!isCurrentUserAdmin()) {
            onResult(false, "Unauthorized")
            return
        }
        try {
            val db = FirebaseDatabase.getInstance()
            db.getReference("global_datesheet").get().addOnSuccessListener { snap ->
                for (child in snap.children) {
                    val sub = child.child("subject").getValue(String::class.java)
                    val dt = child.child("dateMillis").getValue(Long::class.java)
                    if (sub == item.subject && dt == item.dateMillis) {
                        child.ref.removeValue()
                    }
                }
                onResult(true, "Removed from Global Date-Sheet")
            }.addOnFailureListener { e ->
                onResult(false, "Failed: ${e.message}")
            }
        } catch (t: Throwable) {
            onResult(false, "Error: ${t.message}")
        }
    }

    fun syncGlobalMusicApiUrl(url: String, onResult: (Boolean, String) -> Unit) {
        if (!isCurrentUserAdmin()) {
            onResult(false, "Unauthorized: Admin access required")
            return
        }
        val clean = url.trim().trimEnd('/')
        try {
            val db = FirebaseDatabase.getInstance()
            syncedMusicApiUrl = clean
            db.getReference("novapulse_global_config").child("music_api_url").setValue(clean)
            db.getReference("app_config")
                .child("music_api_url")
                .setValue(clean)
                .addOnSuccessListener {
                    onResult(true, if (clean.isBlank()) "Reset to built-in mirrors for all users!" else "API synced to all users!")
                }
                .addOnFailureListener { e ->
                    onResult(false, "Sync failed: ${e.message}")
                }
        } catch (t: Throwable) {
            onResult(false, "Error: ${t.message}")
        }
    }

    fun getInstalledVersionName(context: Context): String {
        return try {
            val pInfo = context.packageManager.getPackageInfo(context.packageName, 0)
            pInfo.versionName ?: "5.0"
        } catch (_: Throwable) {
            "5.0"
        }
    }

    private fun isNewerVersion(remoteVer: String, localVer: String): Boolean {
        val rParts = remoteVer.replace(Regex("[^0-9.]"), "").split(".").mapNotNull { it.toIntOrNull() }
        val lParts = localVer.replace(Regex("[^0-9.]"), "").split(".").mapNotNull { it.toIntOrNull() }
        val maxLen = maxOf(rParts.size, lParts.size)
        for (i in 0 until maxLen) {
            val r = rParts.getOrElse(i) { 0 }
            val l = lParts.getOrElse(i) { 0 }
            if (r > l) return true
            if (r < l) return false
        }
        return false
    }

    fun publishAppUpdate(
        versionName: String,
        changelog: String,
        apkUrl: String,
        onResult: (Boolean, String) -> Unit
    ) {
        if (!isCurrentUserAdmin()) {
            onResult(false, "Unauthorized: Admin access required")
            return
        }
        val cleanVer = versionName.trim().removePrefix("v").removePrefix("V")
        val cleanUrl = apkUrl.trim()
        if (cleanVer.isEmpty() || !cleanUrl.startsWith("http")) {
            onResult(false, "Enter valid Version (e.g. 5.1) and direct https:// APK URL")
            return
        }
        try {
            val payload = hashMapOf<String, Any>(
                "versionName" to cleanVer,
                "changelog" to changelog
                    .replace("\\r\\n", "\n")
                    .replace("\\n", "\n")
                    .replace("n`", "\n")
                    .replace("`n", "\n")
                    .replace("`", "")
                    .trim()
                    .ifEmpty { "Performance improvements & new features." },
                "apkUrl" to cleanUrl,
                "updatedAtMs" to System.currentTimeMillis()
            )
            FirebaseDatabase.getInstance()
                .getReference("app_config")
                .child("latest_update")
                .setValue(payload)
                .addOnSuccessListener { onResult(true, "Update v$cleanVer published to all users!") }
                .addOnFailureListener { e -> onResult(false, "Failed: ${e.message}") }
        } catch (t: Throwable) {
            onResult(false, "Error: ${t.message}")
        }
    }

    fun checkForAppUpdate(activity: Activity, silentOnLatest: Boolean = false) {
        val localVer = getInstalledVersionName(activity)
        if (!silentOnLatest) {
            Toast.makeText(activity, "Checking for updates (Current: v$localVer)...", Toast.LENGTH_SHORT).show()
        }
        try {
            FirebaseDatabase.getInstance()
                .getReference("app_config")
                .child("latest_update")
                .get()
                .addOnSuccessListener { snap ->
                    if (activity.isFinishing || activity.isDestroyed) return@addOnSuccessListener
                    val ver = snap.child("versionName").getValue(String::class.java)?.trim() ?: ""
                    val log = snap.child("changelog").getValue(String::class.java)?.trim() ?: ""
                    val url = snap.child("apkUrl").getValue(String::class.java)?.trim() ?: ""

                    if (ver.isNotEmpty() && url.startsWith("http") && isNewerVersion(ver, localVer)) {
                        showUpdateAvailableDialog(activity, localVer, AppUpdateInfo(ver, log, url))
                    } else if (!silentOnLatest) {
                        Toast.makeText(activity, "You are on the latest version (v$localVer)!", Toast.LENGTH_SHORT).show()
                    }
                }
                .addOnFailureListener { e ->
                    if (!silentOnLatest && !activity.isFinishing && !activity.isDestroyed) {
                        Toast.makeText(activity, "Update check failed: ${e.message}", Toast.LENGTH_SHORT).show()
                    }
                }
        } catch (_: Throwable) {
        }
    }

    /**
     * Crisp custom vector glyphs (arrow, checkmark, true 4-color Google G) — NEVER breaks on custom OEM fonts!
     */
    private class CloudVectorGlyph(
        private val kind: String,
        private val tint: Int = Color.WHITE
    ) : Drawable() {
        private val sp = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = tint
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
            strokeWidth = 2.4f
        }
        private val fp = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = tint
            style = Paint.Style.FILL
        }

        override fun draw(canvas: Canvas) {
            val b = bounds
            if (b.width() <= 0 || b.height() <= 0) return
            val side = minOf(b.width(), b.height()).toFloat()
            val sc = side / 24f
            canvas.save()
            canvas.translate(b.left + (b.width() - side) / 2f, b.top + (b.height() - side) / 2f)
            canvas.scale(sc, sc)
            when (kind) {
                "arrow_right" -> {
                    canvas.drawLine(4.5f, 12f, 19.2f, 12f, sp)
                    val head = Path().apply {
                        moveTo(13.5f, 6.5f)
                        lineTo(19.5f, 12f)
                        lineTo(13.5f, 17.5f)
                    }
                    canvas.drawPath(head, sp)
                }
                "check" -> {
                    val p = Path().apply {
                        moveTo(5.5f, 12.4f)
                        lineTo(10.1f, 17f)
                        lineTo(18.8f, 7.6f)
                    }
                    canvas.drawPath(p, sp)
                }
                "google_g" -> {
                    val arcRect = RectF(4.2f, 4.2f, 19.8f, 19.8f)
                    val arcPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        style = Paint.Style.STROKE
                        strokeWidth = 3.4f
                        strokeCap = Paint.Cap.BUTT
                    }
                    // Red top arc
                    arcPaint.color = Color.parseColor("#EA4335")
                    canvas.drawArc(arcRect, 200f, 118f, false, arcPaint)
                    // Yellow left arc
                    arcPaint.color = Color.parseColor("#FBBC05")
                    canvas.drawArc(arcRect, 145f, 62f, false, arcPaint)
                    // Green bottom arc
                    arcPaint.color = Color.parseColor("#34A853")
                    canvas.drawArc(arcRect, 38f, 112f, false, arcPaint)
                    // Blue right arc + horizontal bar
                    arcPaint.color = Color.parseColor("#4285F4")
                    canvas.drawArc(arcRect, -12f, 56f, false, arcPaint)
                    fp.color = Color.parseColor("#4285F4")
                    canvas.drawRoundRect(RectF(12f, 10.4f, 20.6f, 13.7f), 1.2f, 1.2f, fp)
                }
                "pyq_doc" -> {
                    val doc = Path().apply {
                        moveTo(6f, 3.5f); lineTo(14.2f, 3.5f); lineTo(18.5f, 7.8f)
                        lineTo(18.5f, 20.5f); lineTo(6f, 20.5f); close()
                    }
                    canvas.drawPath(doc, sp)
                    canvas.drawLine(9f, 11.5f, 15.2f, 11.5f, sp)
                    canvas.drawLine(9f, 15.5f, 13.5f, 15.5f, sp)
                }
                "music_note" -> {
                    val stem = Path().apply {
                        moveTo(9.5f, 16.8f); lineTo(9.5f, 6.4f); lineTo(18.5f, 4.4f); lineTo(18.5f, 14.8f)
                    }
                    canvas.drawPath(stem, sp)
                    canvas.drawCircle(7.2f, 16.8f, 2.5f, fp)
                    canvas.drawCircle(16.2f, 14.8f, 2.5f, fp)
                }
                "widgets_grid" -> {
                    canvas.drawRoundRect(RectF(4.2f, 4.2f, 10.6f, 10.6f), 2f, 2f, sp)
                    canvas.drawRoundRect(RectF(13.4f, 4.2f, 19.8f, 10.6f), 2f, 2f, sp)
                    canvas.drawRoundRect(RectF(4.2f, 13.4f, 10.6f, 19.8f), 2f, 2f, sp)
                    canvas.drawRoundRect(RectF(13.4f, 13.4f, 19.8f, 19.8f), 2f, 2f, sp)
                }
                "bell_live" -> {
                    val bell = Path().apply {
                        moveTo(17.8f, 8.8f)
                        cubicTo(17.8f, 5.4f, 15.2f, 3.2f, 12f, 3.2f)
                        cubicTo(8.8f, 3.2f, 6.2f, 5.4f, 6.2f, 8.8f)
                        cubicTo(6.2f, 13.8f, 4.2f, 15.8f, 4.2f, 15.8f)
                        lineTo(19.8f, 15.8f)
                        cubicTo(19.8f, 15.8f, 17.8f, 13.8f, 17.8f, 8.8f)
                    }
                    canvas.drawPath(bell, sp)
                    canvas.drawLine(10.2f, 19.2f, 13.8f, 19.2f, sp)
                }
                "shield_lock" -> {
                    val sh = Path().apply {
                        moveTo(12f, 3.2f); lineTo(18.6f, 5.8f); lineTo(18.6f, 11.4f)
                        cubicTo(18.6f, 15.6f, 15.7f, 18.8f, 12f, 20.6f)
                        cubicTo(8.3f, 18.8f, 5.4f, 15.6f, 5.4f, 11.4f)
                        lineTo(5.4f, 5.8f); close()
                    }
                    canvas.drawPath(sh, sp)
                    val tick = Path().apply {
                        moveTo(9.2f, 12.1f); lineTo(11.2f, 14.1f); lineTo(15.2f, 9.8f)
                    }
                    canvas.drawPath(tick, sp)
                }
            }
            canvas.restore()
        }

        override fun setAlpha(alpha: Int) {
            sp.alpha = alpha
            fp.alpha = alpha
        }

        override fun setColorFilter(cf: ColorFilter?) {
            sp.colorFilter = cf
            fp.colorFilter = cf
        }

        @Suppress("OVERRIDE_DEPRECATION")
        override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
    }

    /**
     * Brand-New Flagship Spotlight Update Window UI:
     * - Custom Vector Arrow between separate glass version chips (100% eliminates `'n` broken-font bug!)
     * - Smooth in-card download progress transformation + scrollable What's New checklist
     */
    private fun showUpdateAvailableDialog(activity: Activity, localVer: String, info: AppUpdateInfo) {
        val density = activity.resources.displayMetrics.density
        fun dp(v: Int): Int = (v * density).toInt()

        val card = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            background = GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                intArrayOf(
                    Color.parseColor("#FC0E244C"),
                    Color.parseColor("#FC061024"),
                    Color.parseColor("#FC0B1733")
                )
            ).apply {
                cornerRadius = dp(28).toFloat()
                setStroke(dp(1), Color.parseColor("#AA38BDF8"))
            }
            setPadding(dp(20), dp(20), dp(20), dp(18))
        }

        // Top Live Release Pill (Emerald Dot + "NEW RELEASE")
        val releasePill = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = GradientDrawable().apply {
                cornerRadius = dp(14).toFloat()
                setColor(Color.parseColor("#2210B981"))
                setStroke(dp(1), Color.parseColor("#6634D399"))
            }
            setPadding(dp(11), dp(4), dp(12), dp(4))
        }
        releasePill.addView(View(activity).apply {
            layoutParams = LinearLayout.LayoutParams(dp(7), dp(7)).apply { marginEnd = dp(6) }
            background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(Color.parseColor("#34D399")) }
        })
        releasePill.addView(TextView(activity).apply {
            text = "NEW RELEASE"
            setTextColor(Color.parseColor("#6EE7B7"))
            textSize = 9.5f
            setTypeface(null, Typeface.BOLD)
            letterSpacing = 0.16f
        })
        card.addView(releasePill)

        // Glowing Dual-Ring Emblem
        val outerHalo = FrameLayout(activity).apply {
            layoutParams = LinearLayout.LayoutParams(dp(74), dp(74)).apply { topMargin = dp(14) }
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.parseColor("#1A38BDF8"))
                setStroke(dp(1), Color.parseColor("#5538BDF8"))
            }
            setPadding(dp(6), dp(6), dp(6), dp(6))
        }
        val logoRing = FrameLayout(activity).apply {
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
            background = GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                intArrayOf(Color.parseColor("#38BDF8"), Color.parseColor("#818CF8"), Color.parseColor("#FDE047"))
            ).apply { shape = GradientDrawable.OVAL }
            setPadding(dp(2), dp(2), dp(2), dp(2))
            addView(ImageView(activity).apply {
                layoutParams = FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT,
                    FrameLayout.LayoutParams.MATCH_PARENT
                )
                setImageResource(R.drawable.ic_app_logo)
            })
        }
        outerHalo.addView(logoRing)
        card.addView(outerHalo)

        card.addView(TextView(activity).apply {
            text = "NovaPulse v${info.versionName}"
            setTextColor(Color.WHITE)
            textSize = 22f
            setTypeface(null, Typeface.BOLD)
            setPadding(0, dp(12), 0, dp(2))
        })

        // Version Jump Row: [ v6.7 ]  [Custom Vector Arrow]  [ v6.8 ] — ZERO Unicode arrow -> NEVER breaks!
        val versionJumpRow = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(8) }
        }
        versionJumpRow.addView(TextView(activity).apply {
            text = "v$localVer"
            setTextColor(Color.parseColor("#CBD5E1"))
            textSize = 11.5f
            setTypeface(null, Typeface.BOLD)
            background = GradientDrawable().apply {
                cornerRadius = dp(12).toFloat()
                setColor(Color.parseColor("#CC081730"))
                setStroke(dp(1), Color.parseColor("#5564748B"))
            }
            setPadding(dp(11), dp(4), dp(11), dp(4))
        })
        versionJumpRow.addView(ImageView(activity).apply {
            layoutParams = LinearLayout.LayoutParams(dp(18), dp(18)).apply {
                marginStart = dp(8)
                marginEnd = dp(8)
            }
            setImageDrawable(CloudVectorGlyph("arrow_right", Color.parseColor("#FDE047")))
        })
        versionJumpRow.addView(TextView(activity).apply {
            text = "v${info.versionName}"
            setTextColor(Color.parseColor("#030917"))
            textSize = 11.5f
            setTypeface(null, Typeface.BOLD)
            background = GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT,
                intArrayOf(Color.parseColor("#38BDF8"), Color.parseColor("#FDE047"))
            ).apply { cornerRadius = dp(12).toFloat() }
            setPadding(dp(12), dp(4), dp(12), dp(4))
        })
        card.addView(versionJumpRow)

        // Scrollable What's New Glass Card
        val notesCard = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            background = GradientDrawable().apply {
                cornerRadius = dp(18).toFloat()
                setColor(Color.parseColor("#CC040B18"))
                setStroke(dp(1), Color.parseColor("#4438BDF8"))
            }
            setPadding(dp(14), dp(12), dp(14), dp(12))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(14) }
        }
        notesCard.addView(TextView(activity).apply {
            text = "WHAT'S NEW"
            setTextColor(Color.parseColor("#FDE047"))
            textSize = 9.5f
            setTypeface(null, Typeface.BOLD)
            letterSpacing = 0.16f
            setPadding(0, 0, 0, dp(4))
        })

        val notesScroll = ScrollView(activity).apply {
            isVerticalScrollBarEnabled = false
            overScrollMode = View.OVER_SCROLL_NEVER
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }
        val notesList = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL }

        val cleanChangelog = info.changelog
            .replace("\\r\\n", "\n")
            .replace("\\n", "\n")
            .replace("\r\n", "\n")
            .replace("n`", "\n")
            .replace("`n", "\n")
            .replace("`", "")
        val lines = cleanChangelog.split("\n")
            .map { it.trim().trimStart('•', '-', '*').trim() }
            .filter { it.isNotEmpty() && !it.equals("n", ignoreCase = true) }

        val displayLines = lines.ifEmpty { listOf("Performance improvements & new features.") }.take(10)
        for (ln in displayLines) {
            val row = LinearLayout(activity).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.TOP
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { topMargin = dp(5) }
            }
            val tickCircle = FrameLayout(activity).apply {
                layoutParams = LinearLayout.LayoutParams(dp(16), dp(16)).apply {
                    topMargin = dp(2)
                    marginEnd = dp(8)
                }
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(Color.parseColor("#2638BDF8"))
                }
                addView(ImageView(activity).apply {
                    layoutParams = FrameLayout.LayoutParams(dp(11), dp(11), Gravity.CENTER)
                    setImageDrawable(CloudVectorGlyph("check", Color.parseColor("#38BDF8")))
                })
            }
            val tvLine = TextView(activity).apply {
                text = ln
                setTextColor(Color.parseColor("#E2E8F0"))
                textSize = 12.5f
                setLineSpacing(dp(2).toFloat(), 1.08f)
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            }
            row.addView(tickCircle)
            row.addView(tvLine)
            notesList.addView(row)
        }
        notesScroll.addView(notesList)
        notesCard.addView(notesScroll)
        card.addView(notesCard)

        card.addView(TextView(activity).apply {
            text = "Your Google login, Liked songs, PDFs & widgets stay 100% safe."
            setTextColor(Color.parseColor("#94A3B8"))
            textSize = 10.5f
            gravity = Gravity.CENTER
            setPadding(0, dp(10), 0, dp(14))
        })

        // In-Card Live Download Progress Panel (smoothly replaces buttons when Update Now is tapped!)
        val inlineDlBox = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            visibility = View.GONE
            background = GradientDrawable().apply {
                cornerRadius = dp(16).toFloat()
                setColor(Color.parseColor("#CC061329"))
                setStroke(dp(1), Color.parseColor("#6638BDF8"))
            }
            setPadding(dp(14), dp(12), dp(14), dp(12))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }
        val dlTop = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val tvInlineStatus = TextView(activity).apply {
            text = "Connecting to release server..."
            setTextColor(Color.parseColor("#CBD5E1"))
            textSize = 11.5f
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        val tvInlinePct = TextView(activity).apply {
            text = "0%"
            setTextColor(Color.parseColor("#030917"))
            textSize = 10.5f
            setTypeface(null, Typeface.BOLD)
            background = GradientDrawable().apply {
                cornerRadius = dp(10).toFloat()
                setColor(Color.parseColor("#FDE047"))
            }
            setPadding(dp(8), dp(2), dp(8), dp(2))
        }
        dlTop.addView(tvInlineStatus)
        dlTop.addView(tvInlinePct)

        val inlineBar = ProgressBar(activity, null, android.R.attr.progressBarStyleHorizontal).apply {
            max = 100
            progress = 0
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(7)).apply {
                topMargin = dp(8)
            }
            val bgTrack = GradientDrawable().apply { cornerRadius = dp(5).toFloat(); setColor(Color.parseColor("#3394A3B8")) }
            val fillTrack = GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT,
                intArrayOf(Color.parseColor("#38BDF8"), Color.parseColor("#FDE047"))
            ).apply { cornerRadius = dp(5).toFloat() }
            progressDrawable = LayerDrawable(arrayOf(bgTrack, ClipDrawable(fillTrack, Gravity.START, ClipDrawable.HORIZONTAL))).apply {
                setId(0, android.R.id.background)
                setId(1, android.R.id.progress)
            }
        }
        val inlineActRow = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.END
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                topMargin = dp(10)
            }
        }
        val btnInlineBrowser = TextView(activity).apply {
            text = "Open in Browser"
            setTextColor(Color.parseColor("#7DD3FC"))
            textSize = 11.5f
            setTypeface(null, Typeface.BOLD)
            setPadding(dp(10), dp(6), dp(10), dp(6))
        }
        val btnInlineCancel = TextView(activity).apply {
            text = "Cancel"
            setTextColor(Color.parseColor("#FCA5A5"))
            textSize = 11.5f
            setTypeface(null, Typeface.BOLD)
            background = GradientDrawable().apply {
                cornerRadius = dp(10).toFloat()
                setColor(Color.parseColor("#3B1219"))
                setStroke(dp(1), Color.parseColor("#66F87171"))
            }
            setPadding(dp(12), dp(6), dp(12), dp(6))
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                marginStart = dp(6)
            }
        }
        inlineActRow.addView(btnInlineBrowser)
        inlineActRow.addView(btnInlineCancel)
        inlineDlBox.addView(dlTop)
        inlineDlBox.addView(inlineBar)
        inlineDlBox.addView(inlineActRow)

        val dlg = AlertDialog.Builder(activity)
            .setView(card)
            .setCancelable(true)
            .create()

        // Action Row: [ Later ]  [ Update Now ]
        val btnRow = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }
        val btnLater = TextView(activity).apply {
            text = "Later"
            setTextColor(Color.parseColor("#CBD5E1"))
            textSize = 13f
            setTypeface(null, Typeface.BOLD)
            gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                cornerRadius = dp(16).toFloat()
                setColor(Color.parseColor("#CC081730"))
                setStroke(dp(1), Color.parseColor("#4464748B"))
            }
            setPadding(dp(12), dp(12), dp(12), dp(12))
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 0.8f).apply { marginEnd = dp(8) }
            setOnClickListener { dlg.dismiss() }
        }
        val cancelled = AtomicBoolean(false)
        val btnUpdate = TextView(activity).apply {
            text = "Update Now"
            setTextColor(Color.WHITE)
            textSize = 13.5f
            setTypeface(null, Typeface.BOLD)
            gravity = Gravity.CENTER
            background = RippleDrawable(
                ColorStateList.valueOf(Color.parseColor("#66FFFFFF")),
                GradientDrawable(
                    GradientDrawable.Orientation.LEFT_RIGHT,
                    intArrayOf(Color.parseColor("#38BDF8"), Color.parseColor("#2563EB"))
                ).apply {
                    cornerRadius = dp(16).toFloat()
                    setStroke(dp(1), Color.parseColor("#BAE6FD"))
                },
                null
            )
            setPadding(dp(12), dp(12), dp(12), dp(12))
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.35f)
            setOnClickListener {
                btnRow.visibility = View.GONE
                inlineDlBox.visibility = View.VISIBLE
                dlg.setCancelable(false)
                startInlineApkDownload(
                    activity = activity,
                    apkUrl = info.apkUrl,
                    versionName = info.versionName,
                    cancelled = cancelled,
                    onProgress = { pct, statusText ->
                        tvInlineStatus.text = statusText
                        tvInlinePct.text = if (pct >= 0) "$pct%" else "..."
                        if (pct >= 0) {
                            inlineBar.isIndeterminate = false
                            inlineBar.progress = pct
                        } else {
                            inlineBar.isIndeterminate = true
                        }
                    },
                    onComplete = { outApk, errMsg ->
                        try { dlg.dismiss() } catch (_: Throwable) {}
                        if (outApk != null) {
                            launchApkPackageInstaller(activity, outApk, info.apkUrl)
                        } else if (!cancelled.get()) {
                            Toast.makeText(activity, "Download failed (${errMsg ?: "error"}). Opening browser...", Toast.LENGTH_LONG).show()
                            openApkInBrowserFallback(activity, info.apkUrl)
                        }
                    }
                )
            }
        }
        btnInlineBrowser.setOnClickListener {
            cancelled.set(true)
            dlg.dismiss()
            openApkInBrowserFallback(activity, info.apkUrl)
        }
        btnInlineCancel.setOnClickListener {
            cancelled.set(true)
            dlg.dismiss()
        }

        btnRow.addView(btnLater)
        btnRow.addView(btnUpdate)
        card.addView(btnRow)
        card.addView(inlineDlBox)

        dlg.window?.apply {
            setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
            setDimAmount(0.72f)
        }
        dlg.show()
    }

    private fun startInlineApkDownload(
        activity: Activity,
        apkUrl: String,
        versionName: String,
        cancelled: AtomicBoolean,
        onProgress: (Int, String) -> Unit,
        onComplete: (File?, String?) -> Unit
    ) {
        bgExecutor.execute {
            var conn: HttpURLConnection? = null
            try {
                var currentUrl = apkUrl
                var redirects = 0
                while (redirects < 6) {
                    val c = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
                        instanceFollowRedirects = false
                        connectTimeout = 15000
                        readTimeout = 30000
                        setRequestProperty("User-Agent", "NovaPulse-Updater/7.0")
                    }
                    val code = c.responseCode
                    if (code in 301..308) {
                        val next = c.getHeaderField("Location") ?: break
                        c.disconnect()
                        currentUrl = URL(URL(currentUrl), next).toString()
                        redirects++
                    } else {
                        conn = c
                        break
                    }
                }
                val activeConn = conn ?: throw Exception("Could not follow download link")
                val status = activeConn.responseCode
                if (status !in 200..299) throw Exception("Server returned HTTP $status")

                val totalBytes = activeConn.contentLengthLong
                val updateDir = File(activity.cacheDir, "updates").apply { mkdirs() }
                val outApk = File(updateDir, "NovaPulse_v${versionName.replace(".", "_")}.apk")
                if (outApk.exists()) outApk.delete()

                activeConn.inputStream.use { input ->
                    FileOutputStream(outApk).use { output ->
                        val buf = ByteArray(16 * 1024)
                        var downloaded = 0L
                        var lastUiMs = 0L
                        while (true) {
                            if (cancelled.get()) return@execute
                            val n = input.read(buf)
                            if (n <= 0) break
                            output.write(buf, 0, n)
                            downloaded += n
                            val now = System.currentTimeMillis()
                            if (now - lastUiMs > 160L) {
                                lastUiMs = now
                                val dlMb = String.format(Locale.ENGLISH, "%.1f", downloaded / (1024.0 * 1024.0))
                                val pct = if (totalBytes > 0L) ((downloaded * 100L) / totalBytes).toInt().coerceIn(0, 100) else -1
                                val totalMb = if (totalBytes > 0L) String.format(Locale.ENGLISH, " / %.1f MB", totalBytes / (1024.0 * 1024.0)) else ""
                                val msg = if (pct >= 0) "Downloading $dlMb$totalMb" else "Downloading $dlMb MB..."
                                mainHandler.post {
                                    if (!activity.isFinishing && !activity.isDestroyed && !cancelled.get()) {
                                        onProgress(pct, msg)
                                    }
                                }
                            }
                        }
                        output.flush()
                    }
                }
                mainHandler.post {
                    if (!activity.isFinishing && !activity.isDestroyed) onComplete(outApk, null)
                }
            } catch (e: Exception) {
                mainHandler.post {
                    if (!activity.isFinishing && !activity.isDestroyed) onComplete(null, e.message)
                }
            } finally {
                conn?.disconnect()
            }
        }
    }

    /**
     * Brand-New Glassmorphism Update Downloader + Multi-Root FileProvider & Browser Fallback
     */
    fun downloadAndInstallApk(activity: Activity, apkUrl: String, versionName: String) {
        val density = activity.resources.displayMetrics.density
        fun dp(v: Int): Int = (v * density).toInt()

        val card = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            background = GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                intArrayOf(Color.parseColor("#FA0C2248"), Color.parseColor("#FA050E22"))
            ).apply {
                cornerRadius = dp(24).toFloat()
                setStroke(dp(1), Color.parseColor("#AA38BDF8"))
            }
            setPadding(dp(20), dp(20), dp(20), dp(18))
        }

        val headRow = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        headRow.addView(TextView(activity).apply {
            text = "Downloading v$versionName"
            setTextColor(Color.WHITE)
            textSize = 16.5f
            setTypeface(null, Typeface.BOLD)
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        })
        val tvPctBadge = TextView(activity).apply {
            text = "0%"
            setTextColor(Color.parseColor("#030917"))
            textSize = 11f
            setTypeface(null, Typeface.BOLD)
            background = GradientDrawable().apply {
                cornerRadius = dp(10).toFloat()
                setColor(Color.parseColor("#FDE047"))
            }
            setPadding(dp(9), dp(3), dp(9), dp(3))
        }
        headRow.addView(tvPctBadge)
        card.addView(headRow)

        val tvStatus = TextView(activity).apply {
            text = "Connecting to GitHub Release server..."
            setTextColor(Color.parseColor("#94A3B8"))
            textSize = 12f
            setPadding(0, dp(6), 0, dp(12))
        }
        card.addView(tvStatus)

        val progressBar = ProgressBar(activity, null, android.R.attr.progressBarStyleHorizontal).apply {
            max = 100
            progress = 0
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                dp(8)
            )
            val bgTrack = GradientDrawable().apply {
                cornerRadius = dp(5).toFloat()
                setColor(Color.parseColor("#3394A3B8"))
            }
            val fillTrack = GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT,
                intArrayOf(Color.parseColor("#38BDF8"), Color.parseColor("#FDE047"))
            ).apply { cornerRadius = dp(5).toFloat() }
            progressDrawable = LayerDrawable(arrayOf(bgTrack, ClipDrawable(fillTrack, Gravity.START, ClipDrawable.HORIZONTAL))).apply {
                setId(0, android.R.id.background)
                setId(1, android.R.id.progress)
            }
        }
        card.addView(progressBar)

        val cancelled = AtomicBoolean(false)
        val dlg = AlertDialog.Builder(activity)
            .setView(card)
            .setCancelable(false)
            .create()

        val btnRow = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.END
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(16) }
        }
        val btnBrowser = TextView(activity).apply {
            text = "Browser"
            setTextColor(Color.parseColor("#7DD3FC"))
            textSize = 12f
            setTypeface(null, Typeface.BOLD)
            setPadding(dp(12), dp(8), dp(12), dp(8))
            setOnClickListener {
                cancelled.set(true)
                dlg.dismiss()
                openApkInBrowserFallback(activity, apkUrl)
            }
        }
        val btnCancel = TextView(activity).apply {
            text = "Cancel"
            setTextColor(Color.parseColor("#FCA5A5"))
            textSize = 12f
            setTypeface(null, Typeface.BOLD)
            background = GradientDrawable().apply {
                cornerRadius = dp(12).toFloat()
                setColor(Color.parseColor("#3B1219"))
                setStroke(dp(1), Color.parseColor("#77F87171"))
            }
            setPadding(dp(14), dp(8), dp(14), dp(8))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { marginStart = dp(8) }
            setOnClickListener {
                cancelled.set(true)
                dlg.dismiss()
            }
        }
        btnRow.addView(btnBrowser)
        btnRow.addView(btnCancel)
        card.addView(btnRow)

        dlg.window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
        dlg.show()

        bgExecutor.execute {
            var conn: HttpURLConnection? = null
            try {
                var currentUrl = apkUrl
                var redirects = 0
                while (redirects < 6) {
                    val c = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
                        instanceFollowRedirects = false
                        connectTimeout = 15000
                        readTimeout = 30000
                        setRequestProperty("User-Agent", "NovaPulse-Updater/6.2")
                    }
                    val code = c.responseCode
                    if (code in 301..308) {
                        val next = c.getHeaderField("Location") ?: break
                        c.disconnect()
                        currentUrl = URL(URL(currentUrl), next).toString()
                        redirects++
                    } else {
                        conn = c
                        break
                    }
                }

                val activeConn = conn ?: throw Exception("Could not follow download link")
                val status = activeConn.responseCode
                if (status !in 200..299) {
                    throw Exception("Server returned HTTP $status")
                }

                val totalBytes = activeConn.contentLengthLong
                val updateDir = File(activity.cacheDir, "updates").apply { mkdirs() }
                val outApk = File(updateDir, "NovaPulse_v${versionName.replace(".", "_")}.apk")
                if (outApk.exists()) outApk.delete()

                activeConn.inputStream.use { input ->
                    FileOutputStream(outApk).use { output ->
                        val buf = ByteArray(16 * 1024)
                        var downloaded = 0L
                        var lastUiMs = 0L
                        while (true) {
                            if (cancelled.get()) return@execute
                            val n = input.read(buf)
                            if (n <= 0) break
                            output.write(buf, 0, n)
                            downloaded += n
                            val now = System.currentTimeMillis()
                            if (now - lastUiMs > 180L) {
                                lastUiMs = now
                                val dlMb = String.format(Locale.ENGLISH, "%.1f", downloaded / (1024.0 * 1024.0))
                                val pct = if (totalBytes > 0L) ((downloaded * 100L) / totalBytes).toInt().coerceIn(0, 100) else -1
                                val totalMb = if (totalBytes > 0L) String.format(Locale.ENGLISH, " / %.1f MB", totalBytes / (1024.0 * 1024.0)) else ""
                                mainHandler.post {
                                    if (!activity.isFinishing && !activity.isDestroyed) {
                                        tvStatus.text = if (pct >= 0) "Downloaded $dlMb$totalMb" else "Downloaded $dlMb MB..."
                                        tvPctBadge.text = if (pct >= 0) "$pct%" else "..."
                                        if (pct >= 0) {
                                            progressBar.isIndeterminate = false
                                            progressBar.progress = pct
                                        } else {
                                            progressBar.isIndeterminate = true
                                        }
                                    }
                                }
                            }
                        }
                        output.flush()
                    }
                }

                mainHandler.post {
                    if (activity.isFinishing || activity.isDestroyed) return@post
                    try { dlg.dismiss() } catch (_: Throwable) {}
                    launchApkPackageInstaller(activity, outApk, apkUrl)
                }
            } catch (e: Exception) {
                mainHandler.post {
                    if (activity.isFinishing || activity.isDestroyed) return@post
                    try { dlg.dismiss() } catch (_: Throwable) {}
                    Toast.makeText(activity, "In-app download failed (${e.message}). Opening browser...", Toast.LENGTH_LONG).show()
                    openApkInBrowserFallback(activity, apkUrl)
                }
            } finally {
                conn?.disconnect()
            }
        }
    }

    private fun openApkInBrowserFallback(activity: Activity, apkUrl: String) {
        try {
            activity.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(apkUrl)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            })
        } catch (_: Throwable) {
            Toast.makeText(activity, "Could not open browser download link", Toast.LENGTH_SHORT).show()
        }
    }

    private fun resolveFileProviderUriSafely(activity: Activity, apkFile: File): Uri? {
        val auth = "${activity.packageName}.fileprovider"
        // 1. Direct cache/updates file
        try {
            return FileProvider.getUriForFile(activity, auth, apkFile)
        } catch (_: Throwable) {
        }
        // 2. Try copying to externalCacheDir/updates or filesDir/updates in case file_paths only allows one of them
        val altDirs = listOfNotNull(activity.externalCacheDir, activity.filesDir, activity.getExternalFilesDir(null))
        for (dir in altDirs) {
            try {
                val altTarget = File(File(dir, "updates").apply { mkdirs() }, apkFile.name)
                apkFile.copyTo(altTarget, overwrite = true)
                return FileProvider.getUriForFile(activity, auth, altTarget)
            } catch (_: Throwable) {
            }
        }
        return null
    }

    private fun launchApkPackageInstaller(activity: Activity, apkFile: File, fallbackUrl: String = "") {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !activity.packageManager.canRequestPackageInstalls()) {
                Toast.makeText(
                    activity,
                    "Enable 'Allow from this source' once, then tap Update Now again!",
                    Toast.LENGTH_LONG
                ).show()
                val permIntent = Intent(
                    android.provider.Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                    Uri.parse("package:${activity.packageName}")
                )
                activity.startActivity(permIntent)
                return
            }

            val apkUri = resolveFileProviderUriSafely(activity, apkFile)
            if (apkUri == null) {
                if (fallbackUrl.startsWith("http")) {
                    Toast.makeText(activity, "Opening direct APK download in browser...", Toast.LENGTH_LONG).show()
                    openApkInBrowserFallback(activity, fallbackUrl)
                } else {
                    Toast.makeText(activity, "Update file_paths.xml to allow cache-path for direct install", Toast.LENGTH_LONG).show()
                }
                return
            }

            val installIntent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(apkUri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            activity.startActivity(installIntent)
        } catch (t: Throwable) {
            if (fallbackUrl.startsWith("http")) {
                Toast.makeText(activity, "Opening direct APK download in browser...", Toast.LENGTH_LONG).show()
                openApkInBrowserFallback(activity, fallbackUrl)
            } else {
                Toast.makeText(activity, "Installer error: ${t.message}", Toast.LENGTH_LONG).show()
            }
        }
    }

    // ================= ADMIN-CONTROLLED NEWS / SPOTLIGHT AD SLOTS ENGINE =================

    fun getAllNewsAds(): List<CloudNewsAd> = newsAdsList

    fun getActivePopupNewsAd(): CloudNewsAd? {
        return newsAdsList.firstOrNull { it.active && it.slot.equals("POPUP", ignoreCase = true) }
    }

    fun getActiveBannerForSlot(slotKey: String): CloudNewsAd? {
        val exact = newsAdsList.firstOrNull { it.active && it.slot.equals(slotKey, ignoreCase = true) }
        if (exact != null) return exact
        return newsAdsList.firstOrNull { it.active && it.slot.equals("ALL_BANNERS", ignoreCase = true) }
    }

    private fun saveCachedNewsAds(appCtx: Context, list: List<CloudNewsAd>) {
        try {
            val arr = JSONArray()
            for (ad in list.take(25)) {
                arr.put(
                    JSONObject().apply {
                        put("id", ad.id)
                        put("title", ad.title)
                        put("subtitle", ad.subtitle)
                        put("badge", ad.badge)
                        put("slot", ad.slot)
                        put("imageBase64", ad.imageBase64)
                        put("imageUrl", ad.imageUrl)
                        put("linkUrl", ad.linkUrl)
                        put("active", ad.active)
                        put("createdAtMs", ad.createdAtMs)
                    }
                )
            }
            val file = File(appCtx.filesDir, "novapulse_news_ads_cache.json")
            file.writeText(arr.toString(), Charsets.UTF_8)
        } catch (_: Throwable) {
        }
    }

    private fun loadCachedNewsAds(appCtx: Context) {
        try {
            val file = File(appCtx.filesDir, "novapulse_news_ads_cache.json")
            if (!file.exists()) return
            val arr = JSONArray(file.readText(Charsets.UTF_8))
            val out = mutableListOf<CloudNewsAd>()
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val id = o.optString("id")
                val title = o.optString("title")
                if (id.isBlank() || title.isBlank()) continue
                out.add(
                    CloudNewsAd(
                        id = id,
                        title = title,
                        subtitle = o.optString("subtitle", ""),
                        badge = o.optString("badge", "NEWS"),
                        slot = o.optString("slot", "POPUP"),
                        imageBase64 = o.optString("imageBase64", ""),
                        imageUrl = o.optString("imageUrl", ""),
                        linkUrl = o.optString("linkUrl", ""),
                        active = o.optBoolean("active", true),
                        createdAtMs = o.optLong("createdAtMs", 0L)
                    )
                )
            }
            if (out.isNotEmpty() && newsAdsList.isEmpty()) {
                newsAdsList = out.sortedByDescending { it.createdAtMs }
            }
        } catch (_: Throwable) {
        }
    }

    private fun compressPickedPhotoToBase64(context: Context, uri: Uri): String? {
        return try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, bounds)
            }
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

            val maxSide = 820
            var sample = 1
            while (bounds.outWidth / (sample * 2) >= maxSide || bounds.outHeight / (sample * 2) >= maxSide) {
                sample *= 2
            }
            val opts = BitmapFactory.Options().apply {
                inSampleSize = sample
                inPreferredConfig = Bitmap.Config.RGB_565
            }
            val raw = context.contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, opts)
            } ?: return null

            val scale = minOf(
                maxSide.toFloat() / raw.width.coerceAtLeast(1).toFloat(),
                maxSide.toFloat() / raw.height.coerceAtLeast(1).toFloat(),
                1f
            )
            val scaled = if (scale < 0.98f) {
                val nw = (raw.width * scale).toInt().coerceAtLeast(120)
                val nh = (raw.height * scale).toInt().coerceAtLeast(80)
                val sBmp = Bitmap.createScaledBitmap(raw, nw, nh, true)
                raw.recycle()
                sBmp
            } else raw

            val baos = ByteArrayOutputStream()
            scaled.compress(Bitmap.CompressFormat.JPEG, 76, baos)
            scaled.recycle()
            val bytes = baos.toByteArray()
            if (bytes.size > 480 * 1024) return null
            Base64.encodeToString(bytes, Base64.NO_WRAP)
        } catch (_: Throwable) {
            null
        }
    }

    fun decodeNewsAdBitmap(ad: CloudNewsAd): Bitmap? {
        if (ad.imageBase64.isBlank()) return null
        newsBitmapCache[ad.id]?.let { cached ->
            if (!cached.isRecycled) return cached
        }
        return try {
            val raw = Base64.decode(ad.imageBase64, Base64.NO_WRAP)
            val bmp = BitmapFactory.decodeByteArray(raw, 0, raw.size)
            if (bmp != null) {
                if (newsBitmapCache.size > 16) newsBitmapCache.clear()
                newsBitmapCache[ad.id] = bmp
            }
            bmp
        } catch (_: Throwable) {
            null
        }
    }

    fun publishNewsAdFromDevice(
        context: Context,
        title: String,
        subtitle: String,
        badge: String,
        slot: String,
        pickedPhotoUri: Uri?,
        imageUrl: String,
        linkUrl: String,
        onResult: (Boolean, String) -> Unit
    ) {
        if (!isCurrentUserAdmin()) {
            onResult(false, "Admin access required")
            return
        }
        val cleanTitle = title.trim()
        if (cleanTitle.isEmpty()) {
            onResult(false, "Enter a News / Headline Title first")
            return
        }
        val appCtx = context.applicationContext
        bgExecutor.execute {
            try {
                var encodedImg = ""
                if (pickedPhotoUri != null) {
                    val b64 = compressPickedPhotoToBase64(appCtx, pickedPhotoUri)
                    if (b64.isNullOrBlank()) {
                        mainHandler.post { onResult(false, "Could not compress selected photo — try another image") }
                        return@execute
                    }
                    encodedImg = b64
                }
                val cleanLink = linkUrl.trim().let {
                    if (it.isBlank()) ""
                    else if (it.startsWith("http://") || it.startsWith("https://") || it.startsWith("novapulse://")) it
                    else "https://$it"
                }
                val payload = hashMapOf<String, Any>(
                    "title" to cleanTitle,
                    "subtitle" to subtitle.trim(),
                    "badge" to badge.trim().uppercase(Locale.ENGLISH).ifBlank { "NEWS" },
                    "slot" to slot.trim().uppercase(Locale.ENGLISH).ifBlank { "POPUP" },
                    "imageBase64" to encodedImg,
                    "imageUrl" to imageUrl.trim(),
                    "linkUrl" to cleanLink,
                    "active" to true,
                    "createdAtMs" to System.currentTimeMillis()
                )
                FirebaseDatabase.getInstance().getReference("app_news_ads").push()
                    .setValue(payload)
                    .addOnSuccessListener {
                        mainHandler.post { onResult(true, "Published live to '$slot'!") }
                    }
                    .addOnFailureListener { e ->
                        mainHandler.post { onResult(false, "Publish failed: ${e.message}") }
                    }
            } catch (t: Throwable) {
                mainHandler.post { onResult(false, "Error: ${t.message}") }
            }
        }
    }

    fun toggleNewsAdActive(adId: String, active: Boolean, onDone: (Boolean, String) -> Unit) {
        if (!isCurrentUserAdmin()) {
            onDone(false, "Admin access required")
            return
        }
        try {
            FirebaseDatabase.getInstance().getReference("app_news_ads").child(adId).child("active")
                .setValue(active)
                .addOnSuccessListener { onDone(true, if (active) "News/Ad Activated" else "News/Ad Paused") }
                .addOnFailureListener { e -> onDone(false, "Failed: ${e.message}") }
        } catch (t: Throwable) {
            onDone(false, "Error: ${t.message}")
        }
    }

    fun deleteNewsAd(adId: String, onDone: (Boolean, String) -> Unit) {
        if (!isCurrentUserAdmin()) {
            onDone(false, "Admin access required")
            return
        }
        try {
            newsBitmapCache.remove(adId)
            FirebaseDatabase.getInstance().getReference("app_news_ads").child(adId)
                .removeValue()
                .addOnSuccessListener { onDone(true, "Deleted live for all users") }
                .addOnFailureListener { e -> onDone(false, "Delete failed: ${e.message}") }
        } catch (t: Throwable) {
            onDone(false, "Error: ${t.message}")
        }
    }

    private fun resolveNewsBadgeColors(badge: String): Pair<Int, Int> {
        return when (badge.uppercase(Locale.ENGLISH)) {
            "EXAM" -> Color.parseColor("#F97316") to Color.parseColor("#EF4444")
            "UPDATE" -> Color.parseColor("#38BDF8") to Color.parseColor("#6366F1")
            "NOTICE" -> Color.parseColor("#FDE047") to Color.parseColor("#F59E0B")
            "PROMO" -> Color.parseColor("#EC4899") to Color.parseColor("#A855F7")
            else -> Color.parseColor("#38BDF8") to Color.parseColor("#22C55E")
        }
    }

    /**
     * Triggers the Startup News / Spotlight Popup once per app open — ONLY if an active POPUP exists!
     * Clicking ANYWHERE on the popup opens its link (if link is provided).
     */
    fun showStartupPopupNewsIfAvailable(
        activity: Activity,
        onOpenLink: (String) -> Unit
    ) {
        if (startupPopupShownThisSession) return
        if (activity.isFinishing || activity.isDestroyed) return
        val popupAd = getActivePopupNewsAd() ?: return
        startupPopupShownThisSession = true
        showNewsAdPopupDialog(activity, popupAd, onOpenLink)
    }

    fun showNewsAdPopupDialog(
        activity: Activity,
        ad: CloudNewsAd,
        onOpenLink: (String) -> Unit
    ) {
        if (activity.isFinishing || activity.isDestroyed) return
        val density = activity.resources.displayMetrics.density
        fun dp(v: Int): Int = (v * density).toInt()
        val (c1, c2) = resolveNewsBadgeColors(ad.badge)
        val hasLink = ad.linkUrl.isNotBlank()

        val outerCard = FrameLayout(activity).apply {
            background = GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                intArrayOf(Color.parseColor("#FC0D2247"), Color.parseColor("#FC050D1E"))
            ).apply {
                cornerRadius = dp(26).toFloat()
                setStroke(dp(1), c1)
            }
            outlineProvider = object : ViewOutlineProvider() {
                override fun getOutline(view: View, outline: android.graphics.Outline) {
                    outline.setRoundRect(0, 0, view.width, view.height, dp(26).toFloat())
                }
            }
            clipToOutline = true
        }

        val contentCol = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }

        val hasPhoto = ad.imageBase64.isNotBlank() || ad.imageUrl.isNotBlank()
        if (hasPhoto) {
            val photoFrame = FrameLayout(activity).apply {
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(215))
            }
            val ivPhoto = ImageView(activity).apply {
                layoutParams = FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT,
                    FrameLayout.LayoutParams.MATCH_PARENT
                )
                scaleType = ImageView.ScaleType.CENTER_CROP
            }
            val decoded = decodeNewsAdBitmap(ad)
            if (decoded != null) {
                ivPhoto.setImageBitmap(decoded)
            } else if (ad.imageUrl.startsWith("http")) {
                try {
                    Glide.with(activity).load(ad.imageUrl).centerCrop().into(ivPhoto)
                } catch (_: Throwable) {
                }
            }
            val bottomFade = View(activity).apply {
                layoutParams = FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT,
                    dp(72),
                    Gravity.BOTTOM
                )
                background = GradientDrawable(
                    GradientDrawable.Orientation.TOP_BOTTOM,
                    intArrayOf(Color.TRANSPARENT, Color.parseColor("#F5050D1E"))
                )
            }
            photoFrame.addView(ivPhoto)
            photoFrame.addView(bottomFade)
            contentCol.addView(photoFrame)
        }

        val bodyCol = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), if (hasPhoto) dp(12) else dp(24), dp(18), dp(18))
        }

        val badgePill = TextView(activity).apply {
            text = "● ${ad.badge.uppercase(Locale.ENGLISH)}"
            setTextColor(if (ad.badge.equals("NOTICE", ignoreCase = true)) Color.parseColor("#030917") else Color.WHITE)
            textSize = 10f
            setTypeface(null, Typeface.BOLD)
            letterSpacing = 0.08f
            background = GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT,
                intArrayOf(c1, c2)
            ).apply { cornerRadius = dp(12).toFloat() }
            setPadding(dp(11), dp(4), dp(11), dp(4))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }
        bodyCol.addView(badgePill)

        bodyCol.addView(TextView(activity).apply {
            text = ad.title
            setTextColor(Color.WHITE)
            textSize = 19f
            setTypeface(null, Typeface.BOLD)
            setLineSpacing(dp(2).toFloat(), 1.06f)
            setPadding(0, dp(10), 0, 0)
        })

        if (ad.subtitle.isNotBlank()) {
            bodyCol.addView(TextView(activity).apply {
                text = ad.subtitle
                setTextColor(Color.parseColor("#CBD5E1"))
                textSize = 13f
                setLineSpacing(dp(2).toFloat(), 1.1f)
                setPadding(0, dp(6), 0, 0)
            })
        }

        val actionPill = TextView(activity).apply {
            text = if (hasLink) "Tap anywhere to open ↗" else "Close"
            setTextColor(if (hasLink) Color.WHITE else Color.parseColor("#CBD5E1"))
            textSize = 13f
            setTypeface(null, Typeface.BOLD)
            gravity = Gravity.CENTER
            background = if (hasLink) {
                GradientDrawable(
                    GradientDrawable.Orientation.LEFT_RIGHT,
                    intArrayOf(c1, c2)
                ).apply { cornerRadius = dp(18).toFloat() }
            } else {
                GradientDrawable().apply {
                    cornerRadius = dp(18).toFloat()
                    setColor(Color.parseColor("#CC0A1C3A"))
                    setStroke(dp(1), Color.parseColor("#5538BDF8"))
                }
            }
            setPadding(dp(14), dp(11), dp(14), dp(11))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(15) }
        }
        bodyCol.addView(actionPill)
        contentCol.addView(bodyCol)
        outerCard.addView(contentCol)

        // Floating top-right Close '✕' button (always closes cleanly without opening link!)
        val btnCloseX = TextView(activity).apply {
            text = "✕"
            setTextColor(Color.WHITE)
            textSize = 14f
            setTypeface(null, Typeface.BOLD)
            gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.parseColor("#CC030917"))
                setStroke(dp(1), Color.parseColor("#88FFFFFF"))
            }
            layoutParams = FrameLayout.LayoutParams(dp(34), dp(34), Gravity.TOP or Gravity.END).apply {
                topMargin = dp(12)
                marginEnd = dp(12)
            }
        }
        outerCard.addView(btnCloseX)

        val dlg = AlertDialog.Builder(activity)
            .setView(outerCard)
            .setCancelable(true)
            .create()

        btnCloseX.setOnClickListener { dlg.dismiss() }

        if (hasLink) {
            outerCard.setOnClickListener {
                dlg.dismiss()
                onOpenLink(ad.linkUrl)
            }
        } else {
            actionPill.setOnClickListener { dlg.dismiss() }
        }

        dlg.window?.apply {
            setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
            setDimAmount(0.76f)
        }
        dlg.show()
    }

    /**
     * Builds a ZERO-FOOTPRINT inline News / Spotlight Banner slot for Home, PYQ or Music tabs:
     * - If NO active news/ad exists for this slot -> View.GONE (0dp height, ZERO empty box!)
     * - If active -> sleek obsidian liquid-glass card with photo + title; clicking ANYWHERE opens link if set!
     */
    fun buildInlineNewsSlotView(
        activity: Activity,
        slotKey: String,
        onOpenLink: (String) -> Unit
    ): Pair<FrameLayout, () -> Unit> {
        val density = activity.resources.displayMetrics.density
        fun dp(v: Int): Int = (v * density).toInt()

        val container = FrameLayout(activity).apply {
            tag = "news_slot_$slotKey"
            visibility = View.GONE
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = dp(10)
                bottomMargin = dp(4)
            }
        }

        var lastRenderedSig = ""

        val refreshSlot: () -> Unit = {
            val ad = getActiveBannerForSlot(slotKey)
            if (ad == null) {
                if (lastRenderedSig != "EMPTY") {
                    lastRenderedSig = "EMPTY"
                    container.removeAllViews()
                    container.visibility = View.GONE
                }
            } else {
                val sig = "${ad.id}|${ad.title}|${ad.subtitle}|${ad.badge}|${ad.linkUrl}|${ad.imageBase64.length}|${ad.imageUrl}"
                if (sig != lastRenderedSig || container.childCount == 0) {
                    lastRenderedSig = sig
                    container.removeAllViews()
                    container.visibility = View.VISIBLE

                    val (c1, c2) = resolveNewsBadgeColors(ad.badge)
                    val hasLink = ad.linkUrl.isNotBlank()
                    val hasPhoto = ad.imageBase64.isNotBlank() || ad.imageUrl.isNotBlank()

                    val card = FrameLayout(activity).apply {
                        layoutParams = FrameLayout.LayoutParams(
                            FrameLayout.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.WRAP_CONTENT
                        )
                        background = GradientDrawable(
                            GradientDrawable.Orientation.TL_BR,
                            intArrayOf(Color.parseColor("#E60B1F40"), Color.parseColor("#EC050D1E"))
                        ).apply {
                            cornerRadius = dp(22).toFloat()
                            setStroke(dp(1), Color.argb(150, Color.red(c1), Color.green(c1), Color.blue(c1)))
                        }
                        outlineProvider = object : ViewOutlineProvider() {
                            override fun getOutline(view: View, outline: android.graphics.Outline) {
                                outline.setRoundRect(0, 0, view.width, view.height, dp(22).toFloat())
                            }
                        }
                        clipToOutline = true
                        if (hasLink) {
                            setOnClickListener { onOpenLink(ad.linkUrl) }
                        }
                    }

                    val col = LinearLayout(activity).apply {
                        orientation = LinearLayout.VERTICAL
                        layoutParams = FrameLayout.LayoutParams(
                            FrameLayout.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.WRAP_CONTENT
                        )
                    }

                    if (hasPhoto) {
                        val photoBox = FrameLayout(activity).apply {
                            layoutParams = LinearLayout.LayoutParams(
                                LinearLayout.LayoutParams.MATCH_PARENT,
                                dp(148)
                            )
                        }
                        val iv = ImageView(activity).apply {
                            layoutParams = FrameLayout.LayoutParams(
                                FrameLayout.LayoutParams.MATCH_PARENT,
                                FrameLayout.LayoutParams.MATCH_PARENT
                            )
                            scaleType = ImageView.ScaleType.CENTER_CROP
                        }
                        val bmp = decodeNewsAdBitmap(ad)
                        if (bmp != null) {
                            iv.setImageBitmap(bmp)
                        } else if (ad.imageUrl.startsWith("http")) {
                            try {
                                Glide.with(activity).load(ad.imageUrl).centerCrop().into(iv)
                            } catch (_: Throwable) {
                            }
                        }
                        val scrim = View(activity).apply {
                            layoutParams = FrameLayout.LayoutParams(
                                FrameLayout.LayoutParams.MATCH_PARENT,
                                dp(54),
                                Gravity.BOTTOM
                            )
                            background = GradientDrawable(
                                GradientDrawable.Orientation.TOP_BOTTOM,
                                intArrayOf(Color.TRANSPARENT, Color.parseColor("#EB061124"))
                            )
                        }
                        photoBox.addView(iv)
                        photoBox.addView(scrim)
                        col.addView(photoBox)
                    }

                    val infoRow = LinearLayout(activity).apply {
                        orientation = LinearLayout.HORIZONTAL
                        gravity = Gravity.CENTER_VERTICAL
                        setPadding(dp(14), dp(11), dp(14), dp(12))
                    }
                    val textCol = LinearLayout(activity).apply {
                        orientation = LinearLayout.VERTICAL
                        layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                            marginEnd = if (hasLink) dp(8) else 0
                        }
                    }

                    val badgeChip = TextView(activity).apply {
                        text = "● ${ad.badge.uppercase(Locale.ENGLISH)}"
                        setTextColor(if (ad.badge.equals("NOTICE", ignoreCase = true)) Color.parseColor("#030917") else Color.WHITE)
                        textSize = 9f
                        setTypeface(null, Typeface.BOLD)
                        letterSpacing = 0.08f
                        background = GradientDrawable(
                            GradientDrawable.Orientation.LEFT_RIGHT,
                            intArrayOf(c1, c2)
                        ).apply { cornerRadius = dp(10).toFloat() }
                        setPadding(dp(8), dp(2), dp(8), dp(2))
                        layoutParams = LinearLayout.LayoutParams(
                            ViewGroup.LayoutParams.WRAP_CONTENT,
                            ViewGroup.LayoutParams.WRAP_CONTENT
                        )
                    }
                    textCol.addView(badgeChip)
                    textCol.addView(TextView(activity).apply {
                        text = ad.title
                        setTextColor(Color.WHITE)
                        textSize = 14.5f
                        setTypeface(null, Typeface.BOLD)
                        maxLines = 2
                        ellipsize = TextUtils.TruncateAt.END
                        setPadding(0, dp(5), 0, 0)
                    })
                    if (ad.subtitle.isNotBlank()) {
                        textCol.addView(TextView(activity).apply {
                            text = ad.subtitle
                            setTextColor(Color.parseColor("#CBD5E1"))
                            textSize = 11.5f
                            maxLines = 2
                            ellipsize = TextUtils.TruncateAt.END
                            setPadding(0, dp(2), 0, 0)
                        })
                    }
                    infoRow.addView(textCol)

                    if (hasLink) {
                        infoRow.addView(TextView(activity).apply {
                            text = "Open ↗"
                            setTextColor(Color.WHITE)
                            textSize = 11f
                            setTypeface(null, Typeface.BOLD)
                            setSingleLine(true)
                            background = GradientDrawable(
                                GradientDrawable.Orientation.LEFT_RIGHT,
                                intArrayOf(c1, c2)
                            ).apply { cornerRadius = dp(14).toFloat() }
                            setPadding(dp(11), dp(6), dp(11), dp(6))
                        })
                    }

                    col.addView(infoRow)
                    card.addView(col)
                    container.addView(card)
                }
            }
        }

        refreshSlot()
        return Pair(container, refreshSlot)
    }

    // ================= LOCAL OFFLINE INBOX CACHE =================

    private fun saveCachedNotifications(appCtx: Context, list: List<CloudNotification>) {
        try {
            val arr = JSONArray()
            for (n in list.take(50)) {
                arr.put(
                    JSONObject().apply {
                        put("id", n.id)
                        put("heading", n.heading)
                        put("body", n.body)
                        put("createdAtMs", n.createdAtMs)
                        put("targetAtMs", n.targetAtMs)
                        put("senderEmail", n.senderEmail)
                        put("badge", n.badge)
                        put("format", n.format)
                        put("imageUrl", n.imageUrl)
                        put("ctaLabel", n.ctaLabel)
                        put("ctaLink", n.ctaLink)
                        val pArr = JSONArray()
                        n.pollOptions.forEach { pArr.put(it) }
                        put("pollOptions", pArr)
                    }
                )
            }
            cloudPrefs(appCtx).edit().putString("cached_notifs", arr.toString()).apply()
        } catch (_: Throwable) {
        }
    }

    private fun loadCachedNotifications(appCtx: Context) {
        try {
            val raw = cloudPrefs(appCtx).getString("cached_notifs", "[]") ?: "[]"
            val arr = JSONArray(raw)
            val out = mutableListOf<CloudNotification>()
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                out.add(
                    CloudNotification(
                        id = o.optString("id"),
                        heading = o.optString("heading"),
                        body = o.optString("body"),
                        createdAtMs = o.optLong("createdAtMs"),
                        targetAtMs = o.optLong("targetAtMs"),
                        senderEmail = o.optString("senderEmail"),
                        badge = o.optString("badge", "NOTICE").ifBlank { "NOTICE" },
                        format = o.optString("format", "NOTICE").ifBlank { "NOTICE" },
                        imageUrl = o.optString("imageUrl", ""),
                        ctaLabel = o.optString("ctaLabel", ""),
                        ctaLink = o.optString("ctaLink", ""),
                        pollOptions = (o.optJSONArray("pollOptions")?.let { pa ->
                            (0 until pa.length()).map { pa.optString(it) }.filter { it.isNotBlank() }
                        } ?: emptyList())
                    )
                )
            }
            notificationsList = out.sortedByDescending { it.createdAtMs }
        } catch (_: Throwable) {
        }
    }

    // ================= UI BUILDERS: LOGIN, BELL INBOX, ADMIN PANEL & HELP =================

    /**
     * Zero-Lag Static Obsidian Smoked-Glass Mesh + Nothing-Style Micro Dot Grid Backdrop.
     * Pre-caches all gradients ONCE on size change -> 0% per-frame allocations & 0% idle GPU/CPU drain!
     */
    private class NovaLoginBackdropView(context: Context) : View(context) {
        private val basePaint = Paint()
        private val glowSkyPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val glowMintPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val glowVioletPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#18E0F2FE")
            strokeCap = Paint.Cap.ROUND
        }
        private var cachedW = -1
        private var cachedH = -1
        private var dotPts = FloatArray(0)

        override fun onDraw(canvas: Canvas) {
            val w = width.toFloat()
            val h = height.toFloat()
            if (w <= 0f || h <= 0f) return

            if (width != cachedW || height != cachedH) {
                cachedW = width
                cachedH = height
                val d = resources.displayMetrics.density
                dotPaint.strokeWidth = 2.0f * d

                basePaint.shader = LinearGradient(
                    0f, 0f, 0f, h,
                    intArrayOf(
                        Color.parseColor("#FF090B11"),
                        Color.parseColor("#FF0C101A"),
                        Color.parseColor("#FF06070B")
                    ),
                    floatArrayOf(0f, 0.45f, 1f),
                    Shader.TileMode.CLAMP
                )
                glowSkyPaint.shader = RadialGradient(
                    w * 0.50f, h * 0.16f, w * 0.72f,
                    intArrayOf(Color.parseColor("#3838BDF8"), Color.parseColor("#147DD3FC"), Color.TRANSPARENT),
                    floatArrayOf(0f, 0.48f, 1f),
                    Shader.TileMode.CLAMP
                )
                glowMintPaint.shader = RadialGradient(
                    w * 0.88f, h * 0.44f, w * 0.52f,
                    intArrayOf(Color.parseColor("#241ED760"), Color.TRANSPARENT),
                    floatArrayOf(0f, 1f),
                    Shader.TileMode.CLAMP
                )
                glowVioletPaint.shader = RadialGradient(
                    w * 0.12f, h * 0.62f, w * 0.56f,
                    intArrayOf(Color.parseColor("#26818CF8"), Color.TRANSPARENT),
                    floatArrayOf(0f, 1f),
                    Shader.TileMode.CLAMP
                )

                val step = (24f * d).coerceAtLeast(36f)
                val pts = ArrayList<Float>(256)
                var y = step * 1.4f
                val maxY = h * 0.54f
                while (y < maxY) {
                    var x = step * 0.8f
                    while (x < w - step * 0.4f) {
                        pts.add(x)
                        pts.add(y)
                        x += step
                    }
                    y += step
                }
                dotPts = FloatArray(pts.size) { pts[it] }
            }

            canvas.drawRect(0f, 0f, w, h, basePaint)
            canvas.drawRect(0f, 0f, w, h, glowSkyPaint)
            canvas.drawRect(0f, 0f, w, h, glowMintPaint)
            canvas.drawRect(0f, 0f, w, h, glowVioletPaint)
            if (dotPts.isNotEmpty()) {
                canvas.drawPoints(dotPts, dotPaint)
            }
        }
    }

    @SuppressLint("ClickableViewAccessibility", "SetTextI18n")
    fun buildGoogleLoginOverlay(
        activity: Activity,
        rootFrame: FrameLayout,
        onLaunchGoogleSignIn: () -> Unit
    ): FrameLayout {
        val density = activity.resources.displayMetrics.density
        fun dp(v: Int): Int = (v * density).toInt()

        fun roundedOutline(rDp: Int) = object : ViewOutlineProvider() {
            val r = dp(rDp).toFloat()
            override fun getOutline(view: View, outline: Outline) {
                outline.setRoundRect(0, 0, view.width, view.height, r)
            }
        }

        // Pure GPU scaleX/scaleY tactile spring (ZERO .alpha() FBO lag!)
        fun springTouch(target: View, down: Float = 0.94f) {
            target.setOnTouchListener { v, ev ->
                when (ev.actionMasked) {
                    MotionEvent.ACTION_DOWN -> {
                        v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                        v.animate().cancel()
                        v.animate().scaleX(down).scaleY(down).setDuration(70L)
                            .setInterpolator(DecelerateInterpolator()).start()
                    }
                    MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                        v.animate().cancel()
                        v.animate().scaleX(1f).scaleY(1f).setDuration(180L)
                            .setInterpolator(OvershootInterpolator(1.85f)).start()
                    }
                }
                false
            }
        }

        val overlay = FrameLayout(activity).apply {
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
            setBackgroundColor(Color.parseColor("#FF07080D"))
            isClickable = true
            isFocusable = true
            visibility = if (isSignedIn()) View.GONE else View.VISIBLE
        }

        // 1. Static Single-Draw Obsidian Smoked-Glass Mesh Backdrop (0% idle GPU/CPU drain!)
        val meshBg = NovaLoginBackdropView(activity).apply {
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        }

        val mainScroll = ScrollView(activity).apply {
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
            isFillViewport = true
            isVerticalScrollBarEnabled = false
            overScrollMode = View.OVER_SCROLL_NEVER
        }

        val rootCol = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
            setPadding(dp(18), dp(48), dp(18), dp(24))
        }

        // 2. Compact Centered Glass Edition Pill (WRAP_CONTENT — never stretched full-width!)
        val topBadge = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = GradientDrawable().apply {
                cornerRadius = dp(18).toFloat()
                setColor(Color.parseColor("#CC141925"))
                setStroke(dp(1), Color.parseColor("#38BAE6FD"))
            }
            setPadding(dp(12), dp(5), dp(13), dp(5))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }
        topBadge.addView(View(activity).apply {
            layoutParams = LinearLayout.LayoutParams(dp(7), dp(7)).apply { marginEnd = dp(7) }
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.parseColor("#1ED760"))
            }
        })
        topBadge.addView(TextView(activity).apply {
            text = "v${getInstalledVersionName(activity)}  •  OBSIDIAN EDITION"
            setTextColor(Color.parseColor("#E2E8F0"))
            textSize = 9.8f
            setTypeface(Typeface.MONOSPACE, Typeface.BOLD)
            letterSpacing = 0.10f
        })
        rootCol.addView(topBadge)

        // 3. Clean iOS Squircle App Emblem (ZERO square-inside-circle corner clash!)
        val squircleHalo = FrameLayout(activity).apply {
            layoutParams = LinearLayout.LayoutParams(dp(86), dp(86)).apply { topMargin = dp(22) }
            background = GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                intArrayOf(Color.parseColor("#2A38BDF8"), Color.parseColor("#1A1ED760"))
            ).apply {
                cornerRadius = dp(26).toFloat()
                setStroke(dp(1), Color.parseColor("#55BAE6FD"))
            }
            setPadding(dp(6), dp(6), dp(6), dp(6))
        }
        val ivLogo = ImageView(activity).apply {
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
            scaleType = ImageView.ScaleType.CENTER_CROP
            setImageResource(R.drawable.ic_app_logo)
            outlineProvider = roundedOutline(20)
            clipToOutline = true
        }
        squircleHalo.addView(ivLogo)
        rootCol.addView(squircleHalo)

        // 4. Two-Tone Modern Wordmark + Brand-New Punchy Tagline
        val brandSpan = SpannableStringBuilder("NovaPulse").apply {
            setSpan(ForegroundColorSpan(Color.WHITE), 0, 4, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            setSpan(ForegroundColorSpan(Color.parseColor("#BAE6FD")), 4, 9, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        }
        rootCol.addView(TextView(activity).apply {
            text = brandSpan
            textSize = 32f
            setTypeface(null, Typeface.BOLD)
            letterSpacing = 0.02f
            gravity = Gravity.CENTER
            setPadding(0, dp(14), 0, dp(2))
        })
        rootCol.addView(TextView(activity).apply {
            text = "Focus Sharp. Sound Pure."
            setTextColor(Color.parseColor("#F8FAFC"))
            textSize = 14.5f
            setTypeface(null, Typeface.BOLD)
            letterSpacing = 0.03f
            gravity = Gravity.CENTER
        })
        rootCol.addView(TextView(activity).apply {
            text = "Class 12 study studio, 36 liquid widgets & synced music — all in one."
            setTextColor(Color.parseColor("#9DA3B4"))
            textSize = 11.8f
            gravity = Gravity.CENTER
            setLineSpacing(dp(2).toFloat(), 1.12f)
            setPadding(dp(10), dp(5), dp(10), 0)
        })

        // 5. Modern 2x2 Smoked-Glass Bento Feature Grid (Tap any tile to inspect its perk!)
        data class BentoPerk(
            val iconKind: String,
            val title: String,
            val shortSub: String,
            val detailLine: String,
            val accentHex: String
        )
        val perks = listOf(
            BentoPerk(
                iconKind = "pyq_doc",
                title = "PYQ & HD PDF",
                shortSub = "Board papers & formulas",
                detailLine = "Subject & year-wise Class 12 PYQs, Formula Bank & smooth 120Hz PDF Reader.",
                accentHex = "#38BDF8"
            ),
            BentoPerk(
                iconKind = "music_note",
                title = "NovaMusic Live",
                shortSub = "Friends & sync rooms",
                detailLine = "Ad-free music studio, adaptive Taste Engine, Friend Zone & real-time Live Rooms.",
                accentHex = "#1ED760"
            ),
            BentoPerk(
                iconKind = "widgets_grid",
                title = "36 Glass Widgets",
                shortSub = "100% free studio",
                detailLine = "Obsidian & pastel liquid-glass clocks, countdowns, polaroids & Google dock.",
                accentHex = "#FACC15"
            ),
            BentoPerk(
                iconKind = "bell_live",
                title = "Live Alerts",
                shortSub = "24H exam & weather",
                detailLine = "Pinned 24-hour exam countdown alerts, cloud date-sheet & bad-weather warnings.",
                accentHex = "#C4B5FD"
            )
        )

        var activePerkIdx = 0
        val bentoCards = ArrayList<LinearLayout>(4)
        val bentoGrid = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(20) }
        }

        // Dynamic Single-Line Frosted Perk Preview Strip below the 2x2 Bento Grid
        val perkStrip = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = GradientDrawable().apply {
                cornerRadius = dp(15).toFloat()
                setColor(Color.parseColor("#CC131722"))
                setStroke(dp(1), Color.parseColor("#2AFFFFFF"))
            }
            setPadding(dp(13), dp(10), dp(13), dp(10))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(9) }
        }
        val perkStripDot = View(activity).apply {
            layoutParams = LinearLayout.LayoutParams(dp(4), dp(26)).apply { marginEnd = dp(10) }
            background = GradientDrawable().apply {
                cornerRadius = dp(4).toFloat()
                setColor(Color.parseColor(perks[0].accentHex))
            }
        }
        val tvPerkDetail = TextView(activity).apply {
            text = perks[0].detailLine
            setTextColor(Color.parseColor("#CBD5E1"))
            textSize = 11.4f
            setLineSpacing(dp(2).toFloat(), 1.10f)
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        perkStrip.addView(perkStripDot)
        perkStrip.addView(tvPerkDetail)

        fun selectBentoPerk(index: Int) {
            activePerkIdx = index
            val selAccent = Color.parseColor(perks[index].accentHex)
            bentoCards.forEachIndexed { idx, cardView ->
                val isSel = idx == index
                val col = Color.parseColor(perks[idx].accentHex)
                cardView.background = GradientDrawable(
                    GradientDrawable.Orientation.TOP_BOTTOM,
                    intArrayOf(
                        if (isSel) Color.argb(40, Color.red(col), Color.green(col), Color.blue(col)) else Color.parseColor("#D6171C28"),
                        Color.parseColor("#E610131C")
                    )
                ).apply {
                    cornerRadius = dp(18).toFloat()
                    setStroke(
                        dp(1),
                        if (isSel) Color.argb(150, Color.red(col), Color.green(col), Color.blue(col)) else Color.parseColor("#1FFFFFFF")
                    )
                }
            }
            (perkStripDot.background as? GradientDrawable)?.setColor(selAccent)
            tvPerkDetail.text = perks[index].detailLine
        }

        for (r in 0..1) {
            val row = LinearLayout(activity).apply {
                orientation = LinearLayout.HORIZONTAL
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { if (r == 1) topMargin = dp(9) }
            }
            for (c in 0..1) {
                val idx = r * 2 + c
                val item = perks[idx]
                val accCol = Color.parseColor(item.accentHex)
                val tile = LinearLayout(activity).apply {
                    orientation = LinearLayout.VERTICAL
                    setPadding(dp(13), dp(12), dp(12), dp(12))
                    layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                        if (c == 0) marginEnd = dp(9)
                    }
                    setOnClickListener { selectBentoPerk(idx) }
                }
                val iconBox = FrameLayout(activity).apply {
                    layoutParams = LinearLayout.LayoutParams(dp(34), dp(34)).apply { bottomMargin = dp(9) }
                    background = GradientDrawable().apply {
                        cornerRadius = dp(11).toFloat()
                        setColor(Color.argb(34, Color.red(accCol), Color.green(accCol), Color.blue(accCol)))
                        setStroke(dp(1), Color.argb(72, Color.red(accCol), Color.green(accCol), Color.blue(accCol)))
                    }
                    addView(ImageView(activity).apply {
                        layoutParams = FrameLayout.LayoutParams(dp(18), dp(18), Gravity.CENTER)
                        setImageDrawable(CloudVectorGlyph(item.iconKind, accCol))
                    })
                }
                tile.addView(iconBox)
                tile.addView(TextView(activity).apply {
                    text = item.title
                    setTextColor(Color.WHITE)
                    textSize = 13.5f
                    setTypeface(null, Typeface.BOLD)
                    maxLines = 1
                    ellipsize = TextUtils.TruncateAt.END
                })
                tile.addView(TextView(activity).apply {
                    text = item.shortSub
                    setTextColor(Color.parseColor("#8B95AC"))
                    textSize = 10.6f
                    maxLines = 1
                    ellipsize = TextUtils.TruncateAt.END
                    setPadding(0, dp(2), 0, 0)
                })
                springTouch(tile, 0.95f)
                bentoCards.add(tile)
                row.addView(tile)
            }
            bentoGrid.addView(row)
        }
        selectBentoPerk(0)
        rootCol.addView(bentoGrid)
        rootCol.addView(perkStrip)

        // Balanced compact flexible spacer (no awkward giant void!)
        rootCol.addView(View(activity).apply {
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(16), 1f)
        })

        // 6. Floating Obsidian Smoked-Glass Sign-In Dock
        val dock = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            background = GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                intArrayOf(Color.parseColor("#F2151A26"), Color.parseColor("#FA0C0F16"))
            ).apply {
                cornerRadius = dp(28).toFloat()
                setStroke(dp(1), Color.parseColor("#34FFFFFF"))
            }
            setPadding(dp(18), dp(18), dp(18), dp(16))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }

        dock.addView(TextView(activity).apply {
            text = "Step Inside Your Space"
            setTextColor(Color.WHITE)
            textSize = 18.5f
            setTypeface(null, Typeface.BOLD)
            gravity = Gravity.CENTER
        })
        dock.addView(TextView(activity).apply {
            text = "One Google tap syncs your profile, Friend Zone, PYQs & live alerts."
            setTextColor(Color.parseColor("#9DA3B4"))
            textSize = 11.6f
            gravity = Gravity.CENTER
            setLineSpacing(dp(2).toFloat(), 1.08f)
            setPadding(dp(4), dp(4), dp(4), dp(15))
        })

        // Pure-White Flagship Pill Google Button (GPU-only scale spring — zero .alpha() lag!)
        val baseGoogleBg = GradientDrawable(
            GradientDrawable.Orientation.LEFT_RIGHT,
            intArrayOf(Color.parseColor("#FFFFFF"), Color.parseColor("#F1F5F9"))
        ).apply {
            cornerRadius = dp(26).toFloat()
        }

        val btnGoogle = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            isClickable = true
            isFocusable = true
            background = RippleDrawable(
                ColorStateList.valueOf(Color.parseColor("#3338BDF8")),
                baseGoogleBg,
                null
            )
            setPadding(dp(18), dp(14), dp(18), dp(14))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }

        val gBadge = ImageView(activity).apply {
            layoutParams = LinearLayout.LayoutParams(dp(22), dp(22)).apply { marginEnd = dp(11) }
            setImageDrawable(CloudVectorGlyph("google_g"))
        }
        val loginSpinner = ProgressBar(activity).apply {
            layoutParams = LinearLayout.LayoutParams(dp(20), dp(20)).apply { marginEnd = dp(10) }
            indeterminateTintList = ColorStateList.valueOf(Color.parseColor("#0284C7"))
            visibility = View.GONE
        }
        val tvBtn = TextView(activity).apply {
            text = "Continue with Google"
            setTextColor(Color.parseColor("#090D16"))
            textSize = 14.8f
            setTypeface(null, Typeface.BOLD)
        }
        val tvLoginStatus = TextView(activity).apply {
            text = "Opening Google account picker..."
            setTextColor(Color.parseColor("#BAE6FD"))
            textSize = 11.2f
            gravity = Gravity.CENTER
            visibility = View.GONE
            setPadding(0, dp(9), 0, 0)
        }

        btnGoogle.addView(gBadge)
        btnGoogle.addView(loginSpinner)
        btnGoogle.addView(tvBtn)

        var isSigningIn = false
        var timeoutRunnable: Runnable? = null

        val resetBtnUi: () -> Unit = {
            timeoutRunnable?.let { mainHandler.removeCallbacks(it) }
            timeoutRunnable = null
            isSigningIn = false
            btnGoogle.isEnabled = true
            gBadge.visibility = View.VISIBLE
            loginSpinner.visibility = View.GONE
            tvBtn.text = "Continue with Google"
            btnGoogle.animate().scaleX(1f).scaleY(1f).setDuration(160L).start()
            tvLoginStatus.visibility = View.GONE
        }
        resetLoginButtonCallback = resetBtnUi

        btnGoogle.setOnTouchListener { v, event ->
            if (!isSigningIn) {
                when (event.actionMasked) {
                    MotionEvent.ACTION_DOWN -> {
                        v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                        v.animate().cancel()
                        v.animate()
                            .scaleX(0.95f)
                            .scaleY(0.95f)
                            .setDuration(72L)
                            .setInterpolator(DecelerateInterpolator())
                            .start()
                    }
                    MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                        v.animate().cancel()
                        v.animate()
                            .scaleX(1f)
                            .scaleY(1f)
                            .setDuration(180L)
                            .setInterpolator(OvershootInterpolator(2.0f))
                            .start()
                    }
                }
            }
            false
        }

        btnGoogle.setOnClickListener {
            if (isSigningIn) return@setOnClickListener
            isSigningIn = true
            btnGoogle.isEnabled = false
            btnGoogle.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)

            gBadge.visibility = View.GONE
            loginSpinner.visibility = View.VISIBLE
            tvBtn.text = "Signing you in..."
            btnGoogle.animate().scaleX(0.97f).scaleY(0.97f).setDuration(95L).start()
            tvLoginStatus.visibility = View.VISIBLE

            val watchdog = Runnable {
                if (isSigningIn) resetBtnUi()
            }
            timeoutRunnable = watchdog
            mainHandler.postDelayed(watchdog, 12_000L)

            mainHandler.postDelayed({
                if (!activity.isFinishing && !activity.isDestroyed) {
                    onLaunchGoogleSignIn()
                } else {
                    resetBtnUi()
                }
            }, 90L)
        }

        dock.addView(btnGoogle)
        dock.addView(tvLoginStatus)

        // Clean Vector-Lock Privacy Footer
        val footRow = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(12) }
        }
        footRow.addView(ImageView(activity).apply {
            layoutParams = LinearLayout.LayoutParams(dp(13), dp(13)).apply { marginEnd = dp(5) }
            setImageDrawable(CloudVectorGlyph("shield_lock", Color.parseColor("#1ED760")))
        })
        footRow.addView(TextView(activity).apply {
            text = "Private Firebase Auth  •  Zero Ads  •  100% Free"
            setTextColor(Color.parseColor("#7D8597"))
            textSize = 10.2f
        })
        dock.addView(footRow)

        rootCol.addView(dock)
        mainScroll.addView(rootCol)

        overlay.addView(meshBg)
        overlay.addView(mainScroll)
        rootFrame.addView(overlay)

        // Single silky 320ms entrance slide when login screen is visible (ZERO infinite loops!)
        if (overlay.visibility == View.VISIBLE) {
            squircleHalo.scaleX = 0.84f; squircleHalo.scaleY = 0.84f
            squircleHalo.animate().scaleX(1f).scaleY(1f).setDuration(320L).setInterpolator(OvershootInterpolator(1.3f)).start()
            bentoGrid.translationY = dp(20).toFloat()
            bentoGrid.animate().translationY(0f).setDuration(300L).setInterpolator(DecelerateInterpolator()).start()
            dock.translationY = dp(28).toFloat()
            dock.animate().translationY(0f).setDuration(340L).setInterpolator(DecelerateInterpolator()).start()
        }

        return overlay
    }
    /**
     * Builds the sleek Notification Inbox Overlay:
     * - Left side of each card: Date & Time
     * - Right side of each card: Live Timer
     * - Bold Main Heading + clean Body Text (NO Room no. / Note clutter)
     */
    fun buildNotificationInboxOverlay(
        activity: Activity,
        rootFrame: FrameLayout,
        insertBefore: View,
        makeBackBtn: (() -> Unit) -> View,
        onActionLink: (String) -> Unit = {},
        onPremiumChanged: () -> Unit = {},
        onClose: () -> Unit
    ): Pair<FrameLayout, () -> Unit> {
        val density = activity.resources.displayMetrics.density
        fun dp(v: Int): Int = (v * density).toInt()

        val overlay = FrameLayout(activity).apply {
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
            setBackgroundColor(Color.parseColor("#FF050812"))
            visibility = View.GONE
            isClickable = true
            isFocusable = true
        }

        val scroll = ScrollView(activity).apply {
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
            isVerticalScrollBarEnabled = false
            overScrollMode = View.OVER_SCROLL_NEVER
        }

        val inner = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
            setPadding(dp(14), dp(22), dp(14), dp(34))
        }

        val topRow = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(48))
        }
        val btnBack = makeBackBtn { onClose() }
        val tvTitle = TextView(activity).apply {
            text = "NOTIFICATIONS"
            setTextColor(Color.parseColor("#BAE6FD"))
            textSize = 14f
            setTypeface(null, Typeface.BOLD)
            letterSpacing = 0.14f
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        val btnClearAll = TextView(activity).apply {
            text = "Clear All"
            setTextColor(Color.parseColor("#FCA5A5"))
            textSize = 10.5f
            setTypeface(null, Typeface.BOLD)
            gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                cornerRadius = dp(14).toFloat()
                setColor(Color.parseColor("#2B7F1D1D"))
                setStroke(dp(1), Color.parseColor("#77F87171"))
            }
            setPadding(dp(10), dp(6), dp(10), dp(6))
        }
        topRow.addView(btnBack)
        topRow.addView(tvTitle)
        topRow.addView(btnClearAll)
        inner.addView(topRow)

        var selectedInboxFilter = "ALL"
        val filterChipsMap = mutableMapOf<String, TextView>()
        val filterScroll = HorizontalScrollView(activity).apply {
            isHorizontalScrollBarEnabled = false
            overScrollMode = View.OVER_SCROLL_NEVER
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(8) }
        }
        val filterRow = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        filterScroll.addView(filterRow)
        inner.addView(filterScroll)

        val listContainer = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(8) }
        }
        inner.addView(listContainer)
        scroll.addView(inner)
        overlay.addView(scroll)

        val idx = rootFrame.indexOfChild(insertBefore).coerceAtLeast(0)
        rootFrame.addView(overlay, idx)

        var lastInboxSignature = ""
        data class LiveTimerBinding(val tv: TextView, val createdAtMs: Long, val targetAtMs: Long, val isDeadlineStrip: Boolean)
        val liveTimerBindings = ArrayList<LiveTimerBinding>()

        fun updateLiveTimersInPlace() {
            val now = System.currentTimeMillis()
            for (b in liveTimerBindings) {
                if (b.isDeadlineStrip) {
                    val rem = (b.targetAtMs - now).coerceAtLeast(0L)
                    if (rem <= 0L) {
                        b.tv.text = "DEADLINE REACHED"
                        b.tv.setTextColor(Color.parseColor("#FCA5A5"))
                    } else {
                        val dL = rem / 86_400_000L
                        val hL = (rem % 86_400_000L) / 3_600_000L
                        val mL = (rem % 3_600_000L) / 60_000L
                        val sL = (rem % 60_000L) / 1000L
                        b.tv.text = String.format(Locale.ENGLISH, "TIME LEFT   %02dd : %02dh : %02dm : %02ds", dL, hL, mL, sL)
                    }
                } else {
                    b.tv.text = formatRelativeOrTargetTimer(now, b.createdAtMs, b.targetAtMs)
                }
            }
        }

        lateinit var renderFn: () -> Unit

        fun updateFilterChipStyles() {
            for ((key, tv) in filterChipsMap) {
                val active = key == selectedInboxFilter
                val accent = when (key) {
                    "ALL" -> "#38BDF8"
                    "PAYMENTS" -> "#1ED760"
                    else -> resolveBadgeStyle(key).primaryHex
                }
                tv.background = GradientDrawable().apply {
                    cornerRadius = dp(16).toFloat()
                    if (active) setColor(Color.parseColor(accent))
                    else {
                        setColor(Color.parseColor("#CC0C1526"))
                        setStroke(dp(1), Color.parseColor("#3838BDF8"))
                    }
                }
                tv.setTextColor(if (active) Color.parseColor("#050812") else Color.parseColor("#CBD5E1"))
            }
        }

        val inboxFilters = listOf(
            "ALL" to "All",
            "IMPORTANT" to "Important",
            "PAYMENTS" to "Payments",
            "EXAM" to "Exam",
            "UPDATE" to "Update",
            "NOTICE" to "Notice",
            "EVENT" to "Event"
        )
        for ((key, label) in inboxFilters) {
            val chip = TextView(activity).apply {
                text = label
                textSize = 11f
                setTypeface(null, Typeface.BOLD)
                gravity = Gravity.CENTER
                setPadding(dp(13), dp(7), dp(13), dp(7))
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { marginEnd = dp(7) }
                setOnClickListener {
                    selectedInboxFilter = key
                    lastInboxSignature = ""
                    updateFilterChipStyles()
                    renderFn()
                }
            }
            filterChipsMap[key] = chip
            filterRow.addView(chip)
        }
        updateFilterChipStyles()

        btnClearAll.setOnClickListener {
            if (getVisibleNotifications(activity).isEmpty()) return@setOnClickListener
            AlertDialog.Builder(activity)
                .setTitle("Clear All Notifications?")
                .setMessage("All notifications will be removed from your inbox.")
                .setPositiveButton("Clear All") { _, _ ->
                    clearAllNotificationsLocally(activity)
                    lastInboxSignature = ""
                    renderFn()
                    Toast.makeText(activity, "Inbox cleared", Toast.LENGTH_SHORT).show()
                }
                .setNegativeButton("Cancel", null)
                .show()
        }

        renderFn = {
            val allVisible = getVisibleNotifications(activity)
            val isAdminNow = isCurrentUserAdmin()
            val payList = if (selectedInboxFilter == "ALL" || selectedInboxFilter == "PAYMENTS" || selectedInboxFilter == "IMPORTANT") {
                try {
                    NovaPremiumSystem.getCachedPaymentRequests()
                        .filter { if (isAdminNow) it.status == "pending" else true }
                        .take(if (isAdminNow) 10 else 4)
                } catch (_: Throwable) { emptyList() }
            } else emptyList()

            val items = when (selectedInboxFilter) {
                "ALL" -> allVisible
                "PAYMENTS" -> emptyList()
                else -> allVisible.filter { it.badge.equals(selectedInboxFilter, ignoreCase = true) }
            }

            val sig = buildString {
                append(selectedInboxFilter).append("|").append(isAdminNow).append("|")
                for (p in payList) append(p.reqId).append(":").append(p.status).append(",")
                append("|")
                for (n in items) {
                    append(n.id).append(":").append(n.format).append(":").append(n.pollVotes.values.sum()).append(",")
                }
            }

            if (sig == lastInboxSignature && listContainer.childCount > 0) {
                updateLiveTimersInPlace()
            } else {
                lastInboxSignature = sig
                liveTimerBindings.clear()
                listContainer.removeAllViews()
                btnClearAll.visibility = if (allVisible.isNotEmpty()) View.VISIBLE else View.INVISIBLE

                var renderedCount = 0

                for (req in payList) {
                    renderedCount++
                    val acc = when (req.status) {
                        "approved" -> Color.parseColor("#1ED760")
                        "declined" -> Color.parseColor("#F87171")
                        else -> Color.parseColor("#FACC15")
                    }
                    val card = LinearLayout(activity).apply {
                        orientation = LinearLayout.VERTICAL
                        background = GradientDrawable(
                            GradientDrawable.Orientation.TL_BR,
                            intArrayOf(Color.argb(42, Color.red(acc), Color.green(acc), Color.blue(acc)), Color.parseColor("#EE0E1422"))
                        ).apply {
                            cornerRadius = dp(20).toFloat()
                            setStroke(dp(1), Color.argb(125, Color.red(acc), Color.green(acc), Color.blue(acc)))
                        }
                        setPadding(dp(15), dp(13), dp(15), dp(13))
                        layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(10) }
                    }
                    card.addView(TextView(activity).apply {
                        text = when {
                            isAdminNow -> "PAYMENT APPROVAL  •  ₹${req.amount}"
                            req.status == "approved" -> "PAYMENT APPROVED  •  LIFETIME ACTIVE"
                            req.status == "declined" -> "PAYMENT DECLINED"
                            else -> "PAYMENT PENDING VERIFICATION"
                        }
                        setTextColor(acc); textSize = 9.8f; setTypeface(null, Typeface.BOLD); letterSpacing = 0.10f
                    })
                    card.addView(TextView(activity).apply {
                        val pName = NovaPremiumSystem.getPlanDisplayName(req.plan)
                        text = if (isAdminNow) "${req.name} (UID ${req.friendCode}) • $pName" else "$pName • ₹${req.amount} (UTR ${req.utr})"
                        setTextColor(Color.WHITE); textSize = 15.2f; setTypeface(null, Typeface.BOLD); setPadding(0, dp(4), 0, dp(3))
                    })
                    card.addView(TextView(activity).apply {
                        text = when {
                            isAdminNow -> "UTR: ${req.utr}  •  Tap Approve to auto-grant Lifetime plan + Lifafa"
                            req.status == "declined" && req.declineReason.isNotBlank() -> "Reason: ${req.declineReason}"
                            req.status == "approved" -> "Your Lifetime plan is active! Open NovaMusic to unbox your Golden Lifafa."
                            else -> "Waiting for Admin verification • UID ${req.friendCode}"
                        }
                        setTextColor(Color.parseColor("#CBD5E1")); textSize = 12f
                    })
                    if (isAdminNow && req.status == "pending") {
                        val bRow = LinearLayout(activity).apply {
                            orientation = LinearLayout.HORIZONTAL
                            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(10) }
                        }
                        val bApp = TextView(activity).apply {
                            text = "Approve & Grant"; setTextColor(Color.parseColor("#050812")); textSize = 12f; setTypeface(null, Typeface.BOLD); gravity = Gravity.CENTER
                            background = GradientDrawable().apply { cornerRadius = dp(13).toFloat(); setColor(Color.parseColor("#1ED760")) }
                            setPadding(dp(10), dp(9), dp(10), dp(9))
                            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.3f).apply { marginEnd = dp(8) }
                            setOnClickListener {
                                NovaPremiumSystem.approvePaymentRequest(activity, req) { ok, msg ->
                                    Toast.makeText(activity, msg, Toast.LENGTH_LONG).show()
                                    if (ok) { lastInboxSignature = ""; onPremiumChanged(); renderFn() }
                                }
                            }
                        }
                        val bDec = TextView(activity).apply {
                            text = "Decline"; setTextColor(Color.parseColor("#FCA5A5")); textSize = 12f; setTypeface(null, Typeface.BOLD); gravity = Gravity.CENTER
                            background = GradientDrawable().apply { cornerRadius = dp(13).toFloat(); setColor(Color.parseColor("#2B7F1D1D")); setStroke(dp(1), Color.parseColor("#77EF4444")) }
                            setPadding(dp(10), dp(9), dp(10), dp(9))
                            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 0.85f)
                            setOnClickListener {
                                val etR = EditText(activity).apply { hint = "Reason (optional)"; setSingleLine(true) }
                                AlertDialog.Builder(activity)
                                    .setTitle("Decline Payment?")
                                    .setView(etR)
                                    .setPositiveButton("Decline") { _, _ ->
                                        NovaPremiumSystem.declinePaymentRequest(activity, req, etR.text.toString()) { ok, msg ->
                                            Toast.makeText(activity, msg, Toast.LENGTH_SHORT).show()
                                            if (ok) { lastInboxSignature = ""; renderFn() }
                                        }
                                    }
                                    .setNegativeButton("Cancel", null)
                                    .show()
                            }
                        }
                        bRow.addView(bApp); bRow.addView(bDec)
                        card.addView(bRow)
                    }
                    listContainer.addView(card)
                }

                val dateTimeFmt = SimpleDateFormat("d MMM • h:mm a", Locale.ENGLISH)
                val now = System.currentTimeMillis()
                for (n in items) {
                    renderedCount++
                    val bStyle = resolveBadgeStyle(n.badge)
                    val accentInt = Color.parseColor(bStyle.primaryHex)

                    val outerCard = LinearLayout(activity).apply {
                        orientation = LinearLayout.HORIZONTAL
                        background = GradientDrawable(
                            GradientDrawable.Orientation.TL_BR,
                            intArrayOf(Color.parseColor("#F2121B2E"), Color.parseColor("#F50A101E"))
                        ).apply {
                            cornerRadius = dp(20).toFloat()
                            setStroke(dp(1), Color.argb(125, Color.red(accentInt), Color.green(accentInt), Color.blue(accentInt)))
                        }
                        layoutParams = LinearLayout.LayoutParams(
                            LinearLayout.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.WRAP_CONTENT
                        ).apply { topMargin = dp(10) }
                    }

                    val accentBar = View(activity).apply {
                        layoutParams = LinearLayout.LayoutParams(dp(4), ViewGroup.LayoutParams.MATCH_PARENT).apply {
                            setMargins(dp(8), dp(12), dp(10), dp(12))
                        }
                        background = GradientDrawable(
                            GradientDrawable.Orientation.TOP_BOTTOM,
                            intArrayOf(accentInt, Color.parseColor("#38BDF8"))
                        ).apply { cornerRadius = dp(4).toFloat() }
                    }

                    val contentCol = LinearLayout(activity).apply {
                        orientation = LinearLayout.VERTICAL
                        layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                        setPadding(0, dp(12), dp(12), dp(13))
                    }

                    val topMetaRow = LinearLayout(activity).apply {
                        orientation = LinearLayout.HORIZONTAL
                        gravity = Gravity.CENTER_VERTICAL
                    }
                    val tvBadgePill = TextView(activity).apply {
                        val fmtSuffix = if (n.format != "NOTICE") " • ${n.format}" else ""
                        text = "${bStyle.tag}$fmtSuffix"
                        setTextColor(if (bStyle.tag == "NOTICE") Color.parseColor("#050812") else Color.WHITE)
                        textSize = 9.2f
                        setTypeface(null, Typeface.BOLD)
                        letterSpacing = 0.06f
                        background = GradientDrawable(
                            GradientDrawable.Orientation.LEFT_RIGHT,
                            intArrayOf(accentInt, Color.parseColor(bStyle.secondaryHex))
                        ).apply { cornerRadius = dp(10).toFloat() }
                        setPadding(dp(8), dp(3), dp(8), dp(3))
                        layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { marginEnd = dp(6) }
                    }
                    val spacer = View(activity).apply { layoutParams = LinearLayout.LayoutParams(0, dp(1), 1f) }
                    val tvTimer = TextView(activity).apply {
                        text = formatRelativeOrTargetTimer(now, n.createdAtMs, n.targetAtMs)
                        setTextColor(Color.parseColor("#FDE047"))
                        textSize = 9.5f
                        setTypeface(Typeface.MONOSPACE, Typeface.BOLD)
                        background = GradientDrawable().apply {
                            cornerRadius = dp(10).toFloat()
                            setColor(Color.parseColor("#24FBBF24"))
                            setStroke(dp(1), Color.parseColor("#55FBBF24"))
                        }
                        setPadding(dp(7), dp(3), dp(7), dp(3))
                        layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { marginEnd = dp(6) }
                    }
                    liveTimerBindings.add(LiveTimerBinding(tvTimer, n.createdAtMs, n.targetAtMs, isDeadlineStrip = false))

                    val btnDelete = TextView(activity).apply {
                        text = "X"
                        setTextColor(Color.parseColor("#FCA5A5"))
                        textSize = 10f
                        setTypeface(null, Typeface.BOLD)
                        gravity = Gravity.CENTER
                        background = GradientDrawable().apply {
                            shape = GradientDrawable.OVAL
                            setColor(Color.parseColor("#2B7F1D1D"))
                            setStroke(dp(1), Color.parseColor("#66F87171"))
                        }
                        layoutParams = LinearLayout.LayoutParams(dp(23), dp(23))
                        setOnClickListener {
                            if (isAdminNow) {
                                AlertDialog.Builder(activity)
                                    .setTitle("Delete Notification")
                                    .setMessage("Remove from your phone only or delete globally for all users?")
                                    .setPositiveButton("Delete for All") { _, _ ->
                                        dismissNotificationLocally(activity, n.id)
                                        deleteNotificationGlobally(n.id) { _, msg -> Toast.makeText(activity, msg, Toast.LENGTH_SHORT).show() }
                                        lastInboxSignature = ""; renderFn()
                                    }
                                    .setNeutralButton("Delete for Me") { _, _ ->
                                        dismissNotificationLocally(activity, n.id)
                                        lastInboxSignature = ""; renderFn()
                                    }
                                    .setNegativeButton("Cancel", null)
                                    .show()
                            } else {
                                dismissNotificationLocally(activity, n.id)
                                lastInboxSignature = ""; renderFn()
                            }
                        }
                    }

                    topMetaRow.addView(tvBadgePill); topMetaRow.addView(spacer); topMetaRow.addView(tvTimer); topMetaRow.addView(btnDelete)
                    contentCol.addView(topMetaRow)

                    if (n.imageUrl.startsWith("http")) {
                        val ivBanner = ImageView(activity).apply {
                            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(142)).apply { topMargin = dp(9) }
                            scaleType = ImageView.ScaleType.CENTER_CROP
                            background = GradientDrawable().apply { cornerRadius = dp(13).toFloat(); setColor(Color.parseColor("#182236")) }
                            outlineProvider = object : ViewOutlineProvider() {
                                override fun getOutline(view: View, outline: Outline) { outline.setRoundRect(0, 0, view.width, view.height, dp(13).toFloat()) }
                            }
                            clipToOutline = true
                        }
                        try { Glide.with(activity).load(n.imageUrl).diskCacheStrategy(DiskCacheStrategy.AUTOMATIC).centerCrop().into(ivBanner) } catch (_: Throwable) {}
                        contentCol.addView(ivBanner)
                    }

                    contentCol.addView(TextView(activity).apply {
                        text = n.heading.replace("**", "")
                        setTextColor(Color.WHITE)
                        textSize = 16f
                        setTypeface(null, Typeface.BOLD)
                        setPadding(0, dp(8), 0, 0)
                    })

                    if (n.body.isNotBlank()) {
                        contentCol.addView(TextView(activity).apply {
                            text = formatRichInboxBody(n.body)
                            setTextColor(Color.parseColor("#CBD5E1"))
                            textSize = 12.8f
                            setLineSpacing(dp(2).toFloat(), 1.12f)
                            setPadding(0, dp(4), 0, 0)
                        })
                    }

                    if ((n.format == "DEADLINE" || n.targetAtMs > 0L) && n.targetAtMs > 0L) {
                        val tvDeadline = TextView(activity).apply {
                            setTextColor(Color.parseColor("#FDE047"))
                            textSize = 11.8f; setTypeface(Typeface.MONOSPACE, Typeface.BOLD); gravity = Gravity.CENTER
                            background = GradientDrawable().apply {
                                cornerRadius = dp(12).toFloat()
                                setColor(Color.parseColor("#22FACC15"))
                                setStroke(dp(1), Color.parseColor("#66FACC15"))
                            }
                            setPadding(dp(10), dp(8), dp(10), dp(8))
                            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(9) }
                        }
                        liveTimerBindings.add(LiveTimerBinding(tvDeadline, n.createdAtMs, n.targetAtMs, isDeadlineStrip = true))
                        contentCol.addView(tvDeadline)
                    }

                    if (n.format == "POLL" && n.pollOptions.isNotEmpty()) {
                        val myVote = cloudPrefs(activity).getInt("poll_vote_${n.id}", -1)
                        val totalVotes = n.pollVotes.values.sum().coerceAtLeast(0)
                        val pollBox = LinearLayout(activity).apply {
                            orientation = LinearLayout.VERTICAL
                            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(9) }
                        }
                        n.pollOptions.forEachIndexed { oIdx, optLabel ->
                            val vCnt = n.pollVotes[oIdx.toString()] ?: 0
                            val pct = if (totalVotes > 0) ((vCnt * 100) / totalVotes) else 0
                            val chosen = myVote == oIdx
                            val optRow = LinearLayout(activity).apply {
                                orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                                background = GradientDrawable().apply {
                                    cornerRadius = dp(11).toFloat()
                                    setColor(if (chosen) Color.parseColor("#2A38BDF8") else Color.parseColor("#18FFFFFF"))
                                    setStroke(dp(1), Color.parseColor(if (chosen) "#8838BDF8" else "#22FFFFFF"))
                                }
                                setPadding(dp(11), dp(8), dp(11), dp(8))
                                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(5) }
                                setOnClickListener {
                                    voteInNotificationPoll(activity, n.id, oIdx)
                                    Toast.makeText(activity, "Voted: $optLabel", Toast.LENGTH_SHORT).show()
                                    lastInboxSignature = ""; renderFn()
                                }
                            }
                            optRow.addView(TextView(activity).apply {
                                text = optLabel; setTextColor(Color.WHITE); textSize = 12.2f; setTypeface(null, if (chosen) Typeface.BOLD else Typeface.NORMAL)
                                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                            })
                            optRow.addView(TextView(activity).apply {
                                text = if (totalVotes > 0) "$pct% ($vCnt)" else "Vote"
                                setTextColor(if (chosen) Color.parseColor("#38BDF8") else Color.parseColor("#94A3B8"))
                                textSize = 11f; setTypeface(null, Typeface.BOLD)
                            })
                            pollBox.addView(optRow)
                        }
                        contentCol.addView(pollBox)
                    }

                    if (n.ctaLink.isNotBlank()) {
                        val btnCta = TextView(activity).apply {
                            text = n.ctaLabel.ifBlank { "Open Now" }
                            setTextColor(Color.parseColor("#050812")); textSize = 12.2f; setTypeface(null, Typeface.BOLD); gravity = Gravity.CENTER
                            background = GradientDrawable().apply { cornerRadius = dp(12).toFloat(); setColor(accentInt) }
                            setPadding(dp(12), dp(9), dp(12), dp(9))
                            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(9) }
                            setOnClickListener { onActionLink(n.ctaLink) }
                        }
                        contentCol.addView(btnCta)
                    }

                    contentCol.addView(TextView(activity).apply {
                        text = if (n.createdAtMs > 0L) dateTimeFmt.format(Date(n.createdAtMs)) else "Just now"
                        setTextColor(Color.parseColor("#64748B"))
                        textSize = 10.2f
                        setPadding(0, dp(6), 0, 0)
                    })

                    outerCard.addView(accentBar)
                    outerCard.addView(contentCol)
                    listContainer.addView(outerCard)
                }

                updateLiveTimersInPlace()

                if (renderedCount == 0) {
                    val emptyBox = LinearLayout(activity).apply {
                        orientation = LinearLayout.VERTICAL
                        gravity = Gravity.CENTER
                        background = GradientDrawable(
                            GradientDrawable.Orientation.TOP_BOTTOM,
                            intArrayOf(Color.parseColor("#CC0D182E"), Color.parseColor("#CC080E1C"))
                        ).apply {
                            cornerRadius = dp(20).toFloat()
                            setStroke(dp(1), Color.parseColor("#3838BDF8"))
                        }
                        setPadding(dp(20), dp(28), dp(20), dp(28))
                        layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(12) }
                    }
                    emptyBox.addView(ImageView(activity).apply {
                        layoutParams = LinearLayout.LayoutParams(dp(44), dp(44)).apply { bottomMargin = dp(10) }
                        setImageResource(R.drawable.ic_app_logo)
                    })
                    emptyBox.addView(TextView(activity).apply {
                        text = if (selectedInboxFilter == "ALL") "All Caught Up" else "No $selectedInboxFilter Alerts"
                        setTextColor(Color.WHITE); textSize = 15.5f; setTypeface(null, Typeface.BOLD)
                    })
                    emptyBox.addView(TextView(activity).apply {
                        text = "Live deadlines, polls, banners, exam alerts & payment updates appear right here."
                        setTextColor(Color.parseColor("#94A3B8")); textSize = 12f; gravity = Gravity.CENTER; setPadding(0, dp(5), 0, 0)
                    })
                    listContainer.addView(emptyBox)
                }
            }
        }

        NovaPremiumSystem.addPaymentRequestsListener {
            if (overlay.visibility == View.VISIBLE) {
                lastInboxSignature = ""
                renderFn()
            }
        }

        return Pair(overlay, renderFn)
    }

    private fun formatRelativeOrTargetTimer(nowMs: Long, createdAtMs: Long, targetAtMs: Long): String {
        if (targetAtMs > nowMs) {
            val rem = (targetAtMs - nowMs) / 1000L
            val h = rem / 3600L
            val m = (rem % 3600L) / 60L
            val s = rem % 60L
            return String.format(Locale.ENGLISH, "%02d:%02d:%02d", h, m, s)
        }
        if (createdAtMs <= 0L) return "LIVE"
        val diffSec = ((nowMs - createdAtMs) / 1000L).coerceAtLeast(0L)
        return when {
            diffSec < 60L -> "${diffSec}s ago"
            diffSec < 3600L -> "${diffSec / 60L}m ${diffSec % 60L}s ago"
            diffSec < 86400L -> "${diffSec / 3600L}h ${(diffSec % 3600L) / 60L}m ago"
            else -> "${diffSec / 86400L}d ago"
        }
    }

    /**
     * Builds the Full Admin Control Center (strictly accessible ONLY by moharshad687@gmail.com & mohammadarshad6307@gmail.com):
     * 1. Send Custom Notification (Bold Heading + Body Text + OneSignal Push + Test Notification)
     * 2. Global Date-Sheet Manager (Live synced to all users)
     * 3. Music API Sync (Live synced to all users)
     * 4. Registered Google Users Directory
     */
    fun buildAdminPanelOverlay(
        activity: Activity,
        rootFrame: FrameLayout,
        insertBefore: View,
        makeBackBtn: (() -> Unit) -> View,
        onTestApiUrl: (String, (Boolean, String) -> Unit) -> Unit,
        onPickPdfFile: ((Uri) -> Unit) -> Unit = {},
        onPickNewsPhoto: ((Uri) -> Unit) -> Unit = {},
        onOpenNewsLink: (String) -> Unit = {},
        onClose: () -> Unit
    ): Pair<FrameLayout, () -> Unit> {
        val density = activity.resources.displayMetrics.density
        fun dp(v: Int): Int = (v * density).toInt()

        val overlay = FrameLayout(activity).apply {
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
            setBackgroundColor(Color.parseColor("#FF030917"))
            visibility = View.GONE
            isClickable = true
            isFocusable = true
        }

        val scroll = ScrollView(activity).apply {
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
            isVerticalScrollBarEnabled = false
            overScrollMode = View.OVER_SCROLL_NEVER
        }

        val inner = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
            setPadding(dp(14), dp(22), dp(14), dp(34))
        }

        val topRow = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(48))
        }
        val btnBack = makeBackBtn { onClose() }
        val tvTitle = TextView(activity).apply {
            text = "ADMIN CONTROL CENTER"
            setTextColor(Color.parseColor("#FDE047"))
            textSize = 13.5f
            setTypeface(null, Typeface.BOLD)
            letterSpacing = 0.1f
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginEnd = dp(40)
            }
        }
        topRow.addView(btnBack)
        topRow.addView(tvTitle)
        inner.addView(topRow)

        // 4 Admin Tabs
        var activeAdminTab = 0
        val tabButtons = mutableListOf<TextView>()
        val tabContainers = mutableListOf<LinearLayout>()

        val tabScroll = HorizontalScrollView(activity).apply {
            isHorizontalScrollBarEnabled = false
            overScrollMode = View.OVER_SCROLL_NEVER
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(10) }
        }
        val tabRow = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val tabTitles = listOf("Notify", "News / Ads", "PYQ", "Date-Sheet", "API Sync", "Users", "Update")

        fun selectAdminTab(idx: Int) {
            activeAdminTab = idx
            for (i in tabButtons.indices) {
                val sel = i == idx
                tabButtons[i].background = GradientDrawable().apply {
                    cornerRadius = dp(14).toFloat()
                    if (sel) {
                        colors = intArrayOf(Color.parseColor("#FBBF24"), Color.parseColor("#D97706"))
                        orientation = GradientDrawable.Orientation.LEFT_RIGHT
                    } else {
                        setColor(Color.parseColor("#CC08152C"))
                        setStroke(dp(1), Color.parseColor("#4438BDF8"))
                    }
                }
                tabButtons[i].setTextColor(if (sel) Color.parseColor("#030917") else Color.WHITE)
                if (i < tabContainers.size) {
                    tabContainers[i].visibility = if (sel) View.VISIBLE else View.GONE
                }
            }
        }

        for ((i, label) in tabTitles.withIndex()) {
            val btn = TextView(activity).apply {
                text = label
                textSize = 11.5f
                setTypeface(null, Typeface.BOLD)
                gravity = Gravity.CENTER
                setPadding(dp(14), dp(9), dp(14), dp(9))
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply {
                    if (i < tabTitles.lastIndex) marginEnd = dp(6)
                }
                setOnClickListener { selectAdminTab(i) }
            }
            tabButtons.add(btn)
            tabRow.addView(btn)
        }
        tabScroll.addView(tabRow)
        inner.addView(tabScroll)

        // --- TAB 0: SEND CUSTOM NOTIFICATION ---
        val notifyBox = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            background = GradientDrawable().apply {
                cornerRadius = dp(18).toFloat()
                setColor(Color.parseColor("#CC071326"))
                setStroke(dp(1), Color.parseColor("#6638BDF8"))
            }
            setPadding(dp(14), dp(14), dp(14), dp(14))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(12) }
        }
        notifyBox.addView(TextView(activity).apply {
            text = "Broadcast Custom Notification"
            setTextColor(Color.parseColor("#7DD3FC"))
            textSize = 15f
            setTypeface(null, Typeface.BOLD)
        })
        notifyBox.addView(TextView(activity).apply {
            text = "Choose a Badge (Important / Update / Notice / Exam) — shows with NovaPulse Logo."
            setTextColor(Color.parseColor("#94A3B8"))
            textSize = 11f
            setPadding(0, dp(2), 0, dp(8))
        })

        var selectedBadge = "IMPORTANT"
        val badgePickerMap = mutableMapOf<String, TextView>()
        val badgeScroll = HorizontalScrollView(activity).apply {
            isHorizontalScrollBarEnabled = false
            overScrollMode = View.OVER_SCROLL_NEVER
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(10) }
        }
        val badgeRow = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        fun refreshBadgePickerStyles() {
            for ((tag, tv) in badgePickerMap) {
                val st = resolveBadgeStyle(tag)
                val active = tag == selectedBadge
                tv.background = GradientDrawable().apply {
                    cornerRadius = dp(14).toFloat()
                    if (active) {
                        setColor(Color.parseColor(st.primaryHex))
                    } else {
                        setColor(Color.parseColor("#99040C1C"))
                        setStroke(dp(1), Color.parseColor(st.primaryHex))
                    }
                }
                tv.setTextColor(if (active) Color.parseColor("#030917") else Color.parseColor(st.textHex))
            }
        }
        for (tag in NOTIFICATION_BADGES) {
            val tv = TextView(activity).apply {
                text = "● $tag"
                textSize = 10.5f
                setTypeface(null, Typeface.BOLD)
                setPadding(dp(11), dp(7), dp(11), dp(7))
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { marginEnd = dp(6) }
                setOnClickListener {
                    selectedBadge = tag
                    refreshBadgePickerStyles()
                }
            }
            badgePickerMap[tag] = tv
            badgeRow.addView(tv)
        }
        refreshBadgePickerStyles()
        badgeScroll.addView(badgeRow)
        notifyBox.addView(badgeScroll)

        val etHeading = EditText(activity).apply {
            hint = "Bold Main Heading (e.g. Tomorrow Physics Test!)"
            setHintTextColor(Color.parseColor("#94A3B8"))
            setTextColor(Color.WHITE)
            textSize = 13.5f
            setTypeface(null, Typeface.BOLD)
            background = GradientDrawable().apply {
                cornerRadius = dp(12).toFloat()
                setColor(Color.parseColor("#99040C1C"))
                setStroke(dp(1), Color.parseColor("#5538BDF8"))
            }
            setPadding(dp(12), dp(10), dp(12), dp(10))
        }
        val etBody = EditText(activity).apply {
            hint = "Write message text... (use **word** for bold)"
            setHintTextColor(Color.parseColor("#94A3B8"))
            setTextColor(Color.WHITE)
            textSize = 13f
            minLines = 3
            gravity = Gravity.TOP or Gravity.START
            background = GradientDrawable().apply {
                cornerRadius = dp(12).toFloat()
                setColor(Color.parseColor("#99040C1C"))
                setStroke(dp(1), Color.parseColor("#5538BDF8"))
            }
            setPadding(dp(12), dp(10), dp(12), dp(10))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(8) }
        }
        val etRestKey = EditText(activity).apply {
            hint = "OneSignal REST API Key (saved privately on your phone)"
            setHintTextColor(Color.parseColor("#94A3B8"))
            setTextColor(Color.parseColor("#FDE047"))
            textSize = 12f
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
            setText(getSavedOneSignalRestKey(activity))
            background = GradientDrawable().apply {
                cornerRadius = dp(12).toFloat()
                setColor(Color.parseColor("#99040C1C"))
                setStroke(dp(1), Color.parseColor("#44FBBF24"))
            }
            setPadding(dp(12), dp(10), dp(12), dp(10))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(8) }
        }

        // Rich Format Selector Chips & Inputs declared BEFORE btnSendAll (100% Kotlin scope safe!)
        var selectedNotifFormat = "NOTICE"
        var chosenDeadlineMs = System.currentTimeMillis() + 24L * 3_600_000L
        val fmtScroll = HorizontalScrollView(activity).apply {
            isHorizontalScrollBarEnabled = false; overScrollMode = View.OVER_SCROLL_NEVER
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(8) }
        }
        val fmtRow = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL }
        val fmtMap = LinkedHashMap<String, TextView>()

        val etBannerUrl = EditText(activity).apply {
            hint = "Banner Photo URL (https://...)"
            setHintTextColor(Color.parseColor("#94A3B8")); setTextColor(Color.WHITE); textSize = 12f; setSingleLine(true)
            visibility = View.GONE
            background = GradientDrawable().apply { cornerRadius = dp(12).toFloat(); setColor(Color.parseColor("#99040C1C")); setStroke(dp(1), Color.parseColor("#5538BDF8")) }
            setPadding(dp(12), dp(9), dp(12), dp(9))
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(8) }
        }
        val etPollOpts = EditText(activity).apply {
            hint = "Poll Options comma-separated (e.g. Physics, Maths, Chem)"
            setHintTextColor(Color.parseColor("#94A3B8")); setTextColor(Color.WHITE); textSize = 12f; setSingleLine(true)
            visibility = View.GONE
            background = GradientDrawable().apply { cornerRadius = dp(12).toFloat(); setColor(Color.parseColor("#99040C1C")); setStroke(dp(1), Color.parseColor("#5538BDF8")) }
            setPadding(dp(12), dp(9), dp(12), dp(9))
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(8) }
        }
        val btnPickDeadline = TextView(activity).apply {
            text = "Pick Deadline Date & Time (Default: +24h)"
            setTextColor(Color.parseColor("#FDE047")); textSize = 12f; setTypeface(null, Typeface.BOLD); gravity = Gravity.CENTER
            visibility = View.GONE
            background = GradientDrawable().apply { cornerRadius = dp(12).toFloat(); setColor(Color.parseColor("#24FACC15")); setStroke(dp(1), Color.parseColor("#66FACC15")) }
            setPadding(dp(12), dp(10), dp(12), dp(10))
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(8) }
            setOnClickListener {
                val c = Calendar.getInstance().apply { timeInMillis = chosenDeadlineMs }
                DatePickerDialog(activity, { _, y, m, d ->
                    TimePickerDialog(activity, { _, hr, min ->
                        val picked = Calendar.getInstance().apply { set(y, m, d, hr, min, 0) }
                        chosenDeadlineMs = picked.timeInMillis
                        text = "Deadline: ${SimpleDateFormat("d MMM yyyy • h:mm a", Locale.ENGLISH).format(Date(chosenDeadlineMs))}"
                    }, c.get(Calendar.HOUR_OF_DAY), c.get(Calendar.MINUTE), false).show()
                }, c.get(Calendar.YEAR), c.get(Calendar.MONTH), c.get(Calendar.DAY_OF_MONTH)).show()
            }
        }
        val etCtaLbl = EditText(activity).apply {
            hint = "Optional Button Text (e.g. Open Quiz / Buy Pro)"
            setHintTextColor(Color.parseColor("#94A3B8")); setTextColor(Color.WHITE); textSize = 12f; setSingleLine(true)
            background = GradientDrawable().apply { cornerRadius = dp(12).toFloat(); setColor(Color.parseColor("#99040C1C")); setStroke(dp(1), Color.parseColor("#4438BDF8")) }
            setPadding(dp(12), dp(9), dp(12), dp(9))
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(8) }
        }
        val etCtaLink = EditText(activity).apply {
            hint = "Optional Link (https://... or novapulse://quiz or novapulse://premium)"
            setHintTextColor(Color.parseColor("#94A3B8")); setTextColor(Color.parseColor("#7DD3FC")); textSize = 11.8f; setSingleLine(true)
            background = GradientDrawable().apply { cornerRadius = dp(12).toFloat(); setColor(Color.parseColor("#99040C1C")); setStroke(dp(1), Color.parseColor("#4438BDF8")) }
            setPadding(dp(12), dp(9), dp(12), dp(9))
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(6) }
        }

        fun refreshFmtStyles() {
            for ((fk, tv) in fmtMap) {
                val sel = fk == selectedNotifFormat
                tv.setTextColor(if (sel) Color.parseColor("#050812") else Color.parseColor("#CBD5E1"))
                tv.background = GradientDrawable().apply {
                    cornerRadius = dp(12).toFloat()
                    setColor(if (sel) Color.parseColor("#38BDF8") else Color.parseColor("#99040C1C"))
                    if (!sel) setStroke(dp(1), Color.parseColor("#4438BDF8"))
                }
            }
            etBannerUrl.visibility = if (selectedNotifFormat == "BANNER") View.VISIBLE else View.GONE
            etPollOpts.visibility = if (selectedNotifFormat == "POLL") View.VISIBLE else View.GONE
            btnPickDeadline.visibility = if (selectedNotifFormat == "DEADLINE") View.VISIBLE else View.GONE
        }
        for (fk in NOTIFICATION_FORMATS) {
            val tv = TextView(activity).apply {
                text = fk; textSize = 10.2f; setTypeface(null, Typeface.BOLD)
                setPadding(dp(11), dp(6), dp(11), dp(6))
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { marginEnd = dp(6) }
                setOnClickListener { selectedNotifFormat = fk; refreshFmtStyles() }
            }
            fmtMap[fk] = tv; fmtRow.addView(tv)
        }
        refreshFmtStyles()
        fmtScroll.addView(fmtRow)

        val btnRowNotify = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(12) }
        }
        val btnTestNotif = TextView(activity).apply {
            text = "Test (Only Me)"
            setTextColor(Color.parseColor("#FDE047"))
            textSize = 12f
            setTypeface(null, Typeface.BOLD)
            gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                cornerRadius = dp(14).toFloat()
                setColor(Color.parseColor("#33FBBF24"))
                setStroke(dp(1), Color.parseColor("#BBFBBF24"))
            }
            setPadding(dp(10), dp(11), dp(10), dp(11))
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginEnd = dp(6)
            }
            setOnClickListener {
                saveOneSignalRestKey(activity, etRestKey.text.toString())
                triggerLocalAdminTestNotification(
                    activity,
                    etHeading.text.toString(),
                    etBody.text.toString(),
                    selectedBadge
                )
                Toast.makeText(activity, "Test notification triggered on your device!", Toast.LENGTH_SHORT).show()
            }
        }
        val btnSendAll = TextView(activity).apply {
            text = "Send to All Users"
            setTextColor(Color.WHITE)
            textSize = 12.5f
            setTypeface(null, Typeface.BOLD)
            gravity = Gravity.CENTER
            background = GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT,
                intArrayOf(Color.parseColor("#38BDF8"), Color.parseColor("#0284C7"))
            ).apply {
                cornerRadius = dp(14).toFloat()
            }
            setPadding(dp(10), dp(11), dp(10), dp(11))
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.3f).apply {
                marginStart = dp(6)
            }
            setOnClickListener {
                saveOneSignalRestKey(activity, etRestKey.text.toString())
                val opts = etPollOpts.text.toString().split(",").map { it.trim() }.filter { it.isNotBlank() }
                publishCustomNotification(
                    context = activity,
                    heading = etHeading.text.toString(),
                    body = etBody.text.toString(),
                    badge = selectedBadge,
                    format = selectedNotifFormat,
                    targetAtMs = if (selectedNotifFormat == "DEADLINE") chosenDeadlineMs else 0L,
                    imageUrl = etBannerUrl.text.toString(),
                    ctaLabel = etCtaLbl.text.toString(),
                    ctaLink = etCtaLink.text.toString(),
                    pollOptions = opts
                ) { ok, msg ->
                    Toast.makeText(activity, msg, Toast.LENGTH_LONG).show()
                    if (ok) {
                        etHeading.setText("")
                        etBody.setText("")
                        etBannerUrl.setText("")
                        etPollOpts.setText("")
                        etCtaLbl.setText("")
                        etCtaLink.setText("")
                    }
                }
            }
        }
        btnRowNotify.addView(btnTestNotif)
        btnRowNotify.addView(btnSendAll)

        notifyBox.addView(fmtScroll)
        notifyBox.addView(etHeading)
        notifyBox.addView(etBody)
        notifyBox.addView(etBannerUrl)
        notifyBox.addView(etPollOpts)
        notifyBox.addView(btnPickDeadline)
        notifyBox.addView(etCtaLbl)
        notifyBox.addView(etCtaLink)
        notifyBox.addView(etRestKey)
        notifyBox.addView(btnRowNotify)
        tabContainers.add(notifyBox)
        inner.addView(notifyBox)

        // --- TAB 1: NEWS / AD SLOTS MANAGER (POPUP + INLINE BANNERS) ---
        val newsAdminBox = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            visibility = View.GONE
            background = GradientDrawable().apply {
                cornerRadius = dp(18).toFloat()
                setColor(Color.parseColor("#CC071326"))
                setStroke(dp(1), Color.parseColor("#6638BDF8"))
            }
            setPadding(dp(14), dp(14), dp(14), dp(14))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(12) }
        }
        newsAdminBox.addView(TextView(activity).apply {
            text = "News & Spotlight Ad Slots"
            setTextColor(Color.parseColor("#7DD3FC"))
            textSize = 15f
            setTypeface(null, Typeface.BOLD)
        })
        newsAdminBox.addView(TextView(activity).apply {
            text = "Publish a Popup (on app open) or Inline News Banner. When paused/deleted, ZERO empty slot shows!"
            setTextColor(Color.parseColor("#94A3B8"))
            textSize = 11f
            setPadding(0, dp(2), 0, dp(10))
        })

        var selectedNewsSlot = "POPUP"
        var selectedNewsBadge = "NEWS"
        var selectedNewsPhotoUri: Uri? = null
        var isPublishingNews = false

        newsAdminBox.addView(TextView(activity).apply {
            text = "SELECT PLACEMENT SLOT"
            setTextColor(Color.parseColor("#94A3B8"))
            textSize = 10f
            setTypeface(null, Typeface.BOLD)
            letterSpacing = 0.08f
            setPadding(dp(2), 0, 0, dp(5))
        })
        val newsSlotScroll = HorizontalScrollView(activity).apply {
            isHorizontalScrollBarEnabled = false
            overScrollMode = View.OVER_SCROLL_NEVER
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(10) }
        }
        val newsSlotRow = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL }
        val newsSlotChips = LinkedHashMap<String, TextView>()
        fun styleNewsSlotChips() {
            for ((sk, tv) in newsSlotChips) {
                val sel = sk == selectedNewsSlot
                tv.setTextColor(if (sel) Color.parseColor("#030917") else Color.parseColor("#CBD5E1"))
                tv.background = GradientDrawable().apply {
                    cornerRadius = dp(14).toFloat()
                    if (sel) setColor(Color.parseColor("#38BDF8"))
                    else {
                        setColor(Color.parseColor("#99040C1C"))
                        setStroke(dp(1), Color.parseColor("#4438BDF8"))
                    }
                }
            }
        }
        for ((sk, sl) in NEWS_AD_SLOTS) {
            val chip = TextView(activity).apply {
                text = sl
                textSize = 11f
                setTypeface(null, Typeface.BOLD)
                setSingleLine(true)
                setPadding(dp(12), dp(7), dp(12), dp(7))
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { marginEnd = dp(6) }
                setOnClickListener {
                    selectedNewsSlot = sk
                    styleNewsSlotChips()
                }
            }
            newsSlotChips[sk] = chip
            newsSlotRow.addView(chip)
        }
        styleNewsSlotChips()
        newsSlotScroll.addView(newsSlotRow)
        newsAdminBox.addView(newsSlotScroll)

        // Badge Chips
        val newsBadgeScroll = HorizontalScrollView(activity).apply {
            isHorizontalScrollBarEnabled = false
            overScrollMode = View.OVER_SCROLL_NEVER
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(10) }
        }
        val newsBadgeRow = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL }
        val newsBadgeChips = LinkedHashMap<String, TextView>()
        fun styleNewsBadgeChips() {
            for ((bk, tv) in newsBadgeChips) {
                val sel = bk == selectedNewsBadge
                val (c1, _) = resolveNewsBadgeColors(bk)
                tv.setTextColor(if (sel) Color.parseColor("#030917") else Color.parseColor("#E2E8F0"))
                tv.background = GradientDrawable().apply {
                    cornerRadius = dp(14).toFloat()
                    if (sel) setColor(c1)
                    else {
                        setColor(Color.parseColor("#99040C1C"))
                        setStroke(dp(1), c1)
                    }
                }
            }
        }
        for (bk in NEWS_AD_BADGES) {
            val chip = TextView(activity).apply {
                text = "● $bk"
                textSize = 10.5f
                setTypeface(null, Typeface.BOLD)
                setSingleLine(true)
                setPadding(dp(11), dp(6), dp(11), dp(6))
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { marginEnd = dp(6) }
                setOnClickListener {
                    selectedNewsBadge = bk
                    styleNewsBadgeChips()
                }
            }
            newsBadgeChips[bk] = chip
            newsBadgeRow.addView(chip)
        }
        styleNewsBadgeChips()
        newsBadgeScroll.addView(newsBadgeRow)
        newsAdminBox.addView(newsBadgeScroll)

        val etNewsTitle = EditText(activity).apply {
            hint = "News / Spotlight Title (required)"
            setHintTextColor(Color.parseColor("#94A3B8"))
            setTextColor(Color.WHITE)
            textSize = 13.5f
            setTypeface(null, Typeface.BOLD)
            background = GradientDrawable().apply {
                cornerRadius = dp(12).toFloat()
                setColor(Color.parseColor("#99040C1C"))
                setStroke(dp(1), Color.parseColor("#5538BDF8"))
            }
            setPadding(dp(12), dp(10), dp(12), dp(10))
        }
        val etNewsSub = EditText(activity).apply {
            hint = "Short Description / Details (optional)"
            setHintTextColor(Color.parseColor("#94A3B8"))
            setTextColor(Color.WHITE)
            textSize = 12.5f
            minLines = 2
            gravity = Gravity.TOP or Gravity.START
            background = GradientDrawable().apply {
                cornerRadius = dp(12).toFloat()
                setColor(Color.parseColor("#99040C1C"))
                setStroke(dp(1), Color.parseColor("#4438BDF8"))
            }
            setPadding(dp(12), dp(10), dp(12), dp(10))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(8) }
        }
        val etNewsLink = EditText(activity).apply {
            hint = "Click Link URL (optional — tap anywhere on card opens it)"
            setHintTextColor(Color.parseColor("#94A3B8"))
            setTextColor(Color.parseColor("#7DD3FC"))
            textSize = 12f
            setSingleLine(true)
            background = GradientDrawable().apply {
                cornerRadius = dp(12).toFloat()
                setColor(Color.parseColor("#99040C1C"))
                setStroke(dp(1), Color.parseColor("#4438BDF8"))
            }
            setPadding(dp(12), dp(10), dp(12), dp(10))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(8) }
        }

        // Photo Picker Preview Row
        val newsPhotoPreviewRow = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            visibility = View.GONE
            background = GradientDrawable().apply {
                cornerRadius = dp(12).toFloat()
                setColor(Color.parseColor("#2422C55E"))
                setStroke(dp(1), Color.parseColor("#7722C55E"))
            }
            setPadding(dp(8), dp(8), dp(10), dp(8))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(8) }
        }
        val ivPickedNewsThumb = ImageView(activity).apply {
            layoutParams = LinearLayout.LayoutParams(dp(48), dp(36)).apply { marginEnd = dp(10) }
            scaleType = ImageView.ScaleType.CENTER_CROP
        }
        val tvPickedNewsInfo = TextView(activity).apply {
            text = "Photo attached"
            setTextColor(Color.parseColor("#86EFAC"))
            textSize = 12f
            setTypeface(null, Typeface.BOLD)
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        val btnClearNewsPhoto = TextView(activity).apply {
            text = "Remove"
            setTextColor(Color.parseColor("#FCA5A5"))
            textSize = 11f
            setTypeface(null, Typeface.BOLD)
            setPadding(dp(8), dp(4), dp(4), dp(4))
            setOnClickListener {
                selectedNewsPhotoUri = null
                newsPhotoPreviewRow.visibility = View.GONE
            }
        }
        newsPhotoPreviewRow.addView(ivPickedNewsThumb)
        newsPhotoPreviewRow.addView(tvPickedNewsInfo)
        newsPhotoPreviewRow.addView(btnClearNewsPhoto)

        val btnPickNewsPhoto = TextView(activity).apply {
            text = "+ Choose Photo from Phone Gallery"
            setTextColor(Color.parseColor("#030917"))
            textSize = 12.5f
            setTypeface(null, Typeface.BOLD)
            gravity = Gravity.CENTER
            background = GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT,
                intArrayOf(Color.parseColor("#FDE047"), Color.parseColor("#F59E0B"))
            ).apply { cornerRadius = dp(13).toFloat() }
            setPadding(dp(12), dp(11), dp(12), dp(11))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(10) }
            setOnClickListener {
                onPickNewsPhoto { uri ->
                    selectedNewsPhotoUri = uri
                    newsPhotoPreviewRow.visibility = View.VISIBLE
                    tvPickedNewsInfo.text = "Gallery photo ready to upload"
                    try {
                        Glide.with(activity).load(uri).centerCrop().into(ivPickedNewsThumb)
                    } catch (_: Throwable) {
                    }
                }
            }
        }

        val etNewsImageUrl = EditText(activity).apply {
            hint = "Or paste Image URL (optional if photo picked)"
            setHintTextColor(Color.parseColor("#64748B"))
            setTextColor(Color.parseColor("#E2E8F0"))
            textSize = 11.5f
            setSingleLine(true)
            background = GradientDrawable().apply {
                cornerRadius = dp(12).toFloat()
                setColor(Color.parseColor("#80040C1C"))
                setStroke(dp(1), Color.parseColor("#3338BDF8"))
            }
            setPadding(dp(12), dp(9), dp(12), dp(9))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(8) }
        }

        val newsActionRow = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(12) }
        }
        val btnTestNewsPopup = TextView(activity).apply {
            text = "Preview Popup"
            setTextColor(Color.parseColor("#FDE047"))
            textSize = 12f
            setTypeface(null, Typeface.BOLD)
            gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                cornerRadius = dp(14).toFloat()
                setColor(Color.parseColor("#33FBBF24"))
                setStroke(dp(1), Color.parseColor("#BBFBBF24"))
            }
            setPadding(dp(10), dp(11), dp(10), dp(11))
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 0.9f).apply { marginEnd = dp(7) }
            setOnClickListener {
                val activePop = getActivePopupNewsAd()
                val preview = if (etNewsTitle.text.toString().isNotBlank()) {
                    CloudNewsAd(
                        id = "preview_temp",
                        title = etNewsTitle.text.toString().trim(),
                        subtitle = etNewsSub.text.toString().trim(),
                        badge = selectedNewsBadge,
                        slot = selectedNewsSlot,
                        imageUrl = etNewsImageUrl.text.toString().trim(),
                        linkUrl = etNewsLink.text.toString().trim()
                    )
                } else activePop
                if (preview != null) {
                    showNewsAdPopupDialog(activity, preview, onOpenNewsLink)
                } else {
                    Toast.makeText(activity, "Type a title or publish a Popup first", Toast.LENGTH_SHORT).show()
                }
            }
        }
        val btnPublishNews = TextView(activity).apply {
            text = "Publish Live"
            setTextColor(Color.WHITE)
            textSize = 12.5f
            setTypeface(null, Typeface.BOLD)
            gravity = Gravity.CENTER
            background = GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT,
                intArrayOf(Color.parseColor("#38BDF8"), Color.parseColor("#0284C7"))
            ).apply { cornerRadius = dp(14).toFloat() }
            setPadding(dp(12), dp(11), dp(12), dp(11))
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.3f)
            setOnClickListener {
                if (isPublishingNews) return@setOnClickListener
                isPublishingNews = true
                alpha = 0.6f
                text = "Publishing..."
                publishNewsAdFromDevice(
                    context = activity,
                    title = etNewsTitle.text.toString(),
                    subtitle = etNewsSub.text.toString(),
                    badge = selectedNewsBadge,
                    slot = selectedNewsSlot,
                    pickedPhotoUri = selectedNewsPhotoUri,
                    imageUrl = etNewsImageUrl.text.toString(),
                    linkUrl = etNewsLink.text.toString()
                ) { ok, msg ->
                    isPublishingNews = false
                    alpha = 1f
                    text = "Publish Live"
                    Toast.makeText(activity, msg, Toast.LENGTH_LONG).show()
                    if (ok) {
                        etNewsTitle.setText("")
                        etNewsSub.setText("")
                        etNewsLink.setText("")
                        etNewsImageUrl.setText("")
                        selectedNewsPhotoUri = null
                        newsPhotoPreviewRow.visibility = View.GONE
                    }
                }
            }
        }
        newsActionRow.addView(btnTestNewsPopup)
        newsActionRow.addView(btnPublishNews)

        val adminNewsListContainer = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(14) }
        }

        newsAdminBox.addView(etNewsTitle)
        newsAdminBox.addView(etNewsSub)
        newsAdminBox.addView(etNewsLink)
        newsAdminBox.addView(btnPickNewsPhoto)
        newsAdminBox.addView(newsPhotoPreviewRow)
        newsAdminBox.addView(etNewsImageUrl)
        newsAdminBox.addView(newsActionRow)
        newsAdminBox.addView(adminNewsListContainer)
        tabContainers.add(newsAdminBox)
        inner.addView(newsAdminBox)

        // --- TAB 2: DIRECT PYQ & IMPORTANT PDF UPLOADER (LIVE SYNC TO ALL USERS) ---
        val pyqAdminBox = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            visibility = View.GONE
            background = GradientDrawable().apply {
                cornerRadius = dp(18).toFloat()
                setColor(Color.parseColor("#CC071326"))
                setStroke(dp(1), Color.parseColor("#6638BDF8"))
            }
            setPadding(dp(14), dp(14), dp(14), dp(14))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(12) }
        }
        pyqAdminBox.addView(TextView(activity).apply {
            text = "PYQ & Important PDF Uploader"
            setTextColor(Color.parseColor("#7DD3FC"))
            textSize = 15f
            setTypeface(null, Typeface.BOLD)
        })
        pyqAdminBox.addView(TextView(activity).apply {
            text = "Upload any PDF directly from phone (up to 14 MB) or paste a Google Drive link — live for all users instantly."
            setTextColor(Color.parseColor("#94A3B8"))
            textSize = 11f
            setPadding(0, dp(2), 0, dp(10))
        })

        var pyqPublishMode = 0 // 0 = PYQ Paper, 1 = Important / Notes
        var selectedAdminSubOrCat = "Physics"
        var selectedPdfUri: Uri? = null
        var isUploadingPdf = false

        val pyqModeRow = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(10) }
        }
        val btnModePyqPaper = TextView(activity).apply {
            text = "PYQ Paper PDF"
            textSize = 11.5f
            setTypeface(null, Typeface.BOLD)
            gravity = Gravity.CENTER
            setPadding(dp(10), dp(9), dp(10), dp(9))
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp(6) }
        }
        val btnModeImpRule = TextView(activity).apply {
            text = "Important / Notes PDF"
            textSize = 11.5f
            setTypeface(null, Typeface.BOLD)
            gravity = Gravity.CENTER
            setPadding(dp(10), dp(9), dp(10), dp(9))
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        pyqModeRow.addView(btnModePyqPaper)
        pyqModeRow.addView(btnModeImpRule)
        pyqAdminBox.addView(pyqModeRow)

        // 1-Tap Subject / Category Selector Chips (Zero typos!)
        val tvSubPickerLbl = TextView(activity).apply {
            text = "SELECT SUBJECT"
            setTextColor(Color.parseColor("#94A3B8"))
            textSize = 10f
            setTypeface(null, Typeface.BOLD)
            letterSpacing = 0.08f
            setPadding(dp(2), 0, 0, dp(5))
        }
        pyqAdminBox.addView(tvSubPickerLbl)

        val adminSubScroll = HorizontalScrollView(activity).apply {
            isHorizontalScrollBarEnabled = false
            overScrollMode = View.OVER_SCROLL_NEVER
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(10) }
        }
        val adminSubChipRow = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        adminSubScroll.addView(adminSubChipRow)
        pyqAdminBox.addView(adminSubScroll)

        // Year & Set Code Row (visible in PYQ Paper mode)
        val yearSetRow = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(8) }
        }
        val etPyqYear = EditText(activity).apply {
            hint = "Year (e.g. 2026)"
            setText("2026")
            inputType = InputType.TYPE_CLASS_NUMBER
            setHintTextColor(Color.parseColor("#94A3B8"))
            setTextColor(Color.WHITE)
            textSize = 12.5f
            setSingleLine(true)
            background = GradientDrawable().apply {
                cornerRadius = dp(12).toFloat()
                setColor(Color.parseColor("#99040C1C"))
                setStroke(dp(1), Color.parseColor("#5538BDF8"))
            }
            setPadding(dp(12), dp(10), dp(12), dp(10))
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp(8) }
        }
        val etPyqSet = EditText(activity).apply {
            hint = "Set (e.g. 324(CX))"
            setHintTextColor(Color.parseColor("#94A3B8"))
            setTextColor(Color.WHITE)
            textSize = 12.5f
            setSingleLine(true)
            background = GradientDrawable().apply {
                cornerRadius = dp(12).toFloat()
                setColor(Color.parseColor("#99040C1C"))
                setStroke(dp(1), Color.parseColor("#5538BDF8"))
            }
            setPadding(dp(12), dp(10), dp(12), dp(10))
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.2f)
        }
        yearSetRow.addView(etPyqYear)
        yearSetRow.addView(etPyqSet)
        pyqAdminBox.addView(yearSetRow)

        val etPyqTitle = EditText(activity).apply {
            hint = "Paper Title (optional — auto-fills from PDF name)"
            setHintTextColor(Color.parseColor("#94A3B8"))
            setTextColor(Color.WHITE)
            textSize = 12.5f
            setSingleLine(true)
            background = GradientDrawable().apply {
                cornerRadius = dp(12).toFloat()
                setColor(Color.parseColor("#99040C1C"))
                setStroke(dp(1), Color.parseColor("#5538BDF8"))
            }
            setPadding(dp(12), dp(10), dp(12), dp(10))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(10) }
        }
        pyqAdminBox.addView(etPyqTitle)

        // Pick PDF Button + Selected File Pill
        val selectedFileRow = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            visibility = View.GONE
            background = GradientDrawable().apply {
                cornerRadius = dp(12).toFloat()
                setColor(Color.parseColor("#2422C55E"))
                setStroke(dp(1), Color.parseColor("#7722C55E"))
            }
            setPadding(dp(12), dp(9), dp(10), dp(9))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(8) }
        }
        val tvSelectedPdfInfo = TextView(activity).apply {
            text = ""
            setTextColor(Color.parseColor("#86EFAC"))
            textSize = 12f
            setTypeface(null, Typeface.BOLD)
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp(8) }
        }
        val btnClearPickedPdf = TextView(activity).apply {
            text = "Remove"
            setTextColor(Color.parseColor("#FCA5A5"))
            textSize = 11f
            setTypeface(null, Typeface.BOLD)
            setPadding(dp(8), dp(4), dp(4), dp(4))
            setOnClickListener {
                selectedPdfUri = null
                selectedFileRow.visibility = View.GONE
            }
        }
        selectedFileRow.addView(tvSelectedPdfInfo)
        selectedFileRow.addView(btnClearPickedPdf)

        val btnPickPdfPhone = TextView(activity).apply {
            text = "+ Choose PDF File from Phone"
            setTextColor(Color.parseColor("#030917"))
            textSize = 12.5f
            setTypeface(null, Typeface.BOLD)
            gravity = Gravity.CENTER
            background = GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT,
                intArrayOf(Color.parseColor("#FDE047"), Color.parseColor("#F59E0B"))
            ).apply { cornerRadius = dp(13).toFloat() }
            setPadding(dp(12), dp(11), dp(12), dp(11))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(8) }
            setOnClickListener {
                if (isUploadingPdf) return@setOnClickListener
                onPickPdfFile { pickedUri ->
                    selectedPdfUri = pickedUri
                    val (fName, fSize) = NovaPyqHub.inspectPickedPdf(activity, pickedUri)
                    tvSelectedPdfInfo.text = "$fName  •  ${NovaPyqHub.formatSize(fSize)}"
                    selectedFileRow.visibility = View.VISIBLE
                    if (etPyqTitle.text.isNullOrBlank()) {
                        etPyqTitle.setText(fName.removeSuffix(".pdf").removeSuffix(".PDF").replace("_", " ").trim())
                    }
                }
            }
        }
        pyqAdminBox.addView(btnPickPdfPhone)
        pyqAdminBox.addView(selectedFileRow)

        val etPyqPdfUrl = EditText(activity).apply {
            hint = "Optional: Paste Google Drive / Direct PDF URL (for >14 MB PDF)"
            setHintTextColor(Color.parseColor("#64748B"))
            setTextColor(Color.parseColor("#E2E8F0"))
            textSize = 11.5f
            setSingleLine(true)
            background = GradientDrawable().apply {
                cornerRadius = dp(12).toFloat()
                setColor(Color.parseColor("#80040C1C"))
                setStroke(dp(1), Color.parseColor("#3338BDF8"))
            }
            setPadding(dp(12), dp(9), dp(12), dp(9))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(8) }
        }
        pyqAdminBox.addView(etPyqPdfUrl)

        val uploadProgressBox = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            visibility = View.GONE
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(8) }
        }
        val tvUploadStatus = TextView(activity).apply {
            text = "Uploading..."
            setTextColor(Color.parseColor("#7DD3FC"))
            textSize = 11.5f
            setTypeface(null, Typeface.BOLD)
            setPadding(dp(2), 0, 0, dp(5))
        }
        val pbUploadPdf = ProgressBar(activity, null, android.R.attr.progressBarStyleHorizontal).apply {
            max = 100
            progress = 0
            progressTintList = ColorStateList.valueOf(Color.parseColor("#38BDF8"))
            progressBackgroundTintList = ColorStateList.valueOf(Color.parseColor("#2A94A3B8"))
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(7))
        }
        uploadProgressBox.addView(tvUploadStatus)
        uploadProgressBox.addView(pbUploadPdf)
        pyqAdminBox.addView(uploadProgressBox)

        fun renderAdminSubjectChips() {
            adminSubChipRow.removeAllViews()
            val list = if (pyqPublishMode == 0) {
                NovaPyqHub.PYQ_SUBJECTS.filter { it != "All" }
            } else {
                NovaPyqHub.IMPORTANT_CATEGORIES.filter { it != "All" }
            }
            if (selectedAdminSubOrCat !in list) selectedAdminSubOrCat = list.first()
            for (item in list) {
                val isSel = item == selectedAdminSubOrCat
                val chip = TextView(activity).apply {
                    text = item
                    textSize = 11.5f
                    setTypeface(null, Typeface.BOLD)
                    setTextColor(if (isSel) Color.parseColor("#030917") else Color.parseColor("#CBD5E1"))
                    background = GradientDrawable().apply {
                        cornerRadius = dp(14).toFloat()
                        if (isSel) setColor(Color.parseColor("#38BDF8"))
                        else {
                            setColor(Color.parseColor("#99040C1C"))
                            setStroke(dp(1), Color.parseColor("#4438BDF8"))
                        }
                    }
                    setPadding(dp(12), dp(6), dp(12), dp(6))
                    layoutParams = LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT
                    ).apply { marginEnd = dp(6) }
                    setOnClickListener {
                        selectedAdminSubOrCat = item
                        renderAdminSubjectChips()
                    }
                }
                adminSubChipRow.addView(chip)
            }
        }

        fun updatePyqModeUi() {
            val isPaper = pyqPublishMode == 0
            btnModePyqPaper.background = GradientDrawable().apply {
                cornerRadius = dp(12).toFloat()
                if (isPaper) setColor(Color.parseColor("#38BDF8"))
                else {
                    setColor(Color.parseColor("#99040C1C"))
                    setStroke(dp(1), Color.parseColor("#4438BDF8"))
                }
            }
            btnModePyqPaper.setTextColor(if (isPaper) Color.parseColor("#030917") else Color.WHITE)
            btnModeImpRule.background = GradientDrawable().apply {
                cornerRadius = dp(12).toFloat()
                if (!isPaper) setColor(Color.parseColor("#FDE047"))
                else {
                    setColor(Color.parseColor("#99040C1C"))
                    setStroke(dp(1), Color.parseColor("#44FBBF24"))
                }
            }
            btnModeImpRule.setTextColor(if (!isPaper) Color.parseColor("#030917") else Color.parseColor("#FDE047"))
            tvSubPickerLbl.text = if (isPaper) "SELECT SUBJECT" else "SELECT CATEGORY"
            yearSetRow.visibility = if (isPaper) View.VISIBLE else View.GONE
            renderAdminSubjectChips()
        }
        btnModePyqPaper.setOnClickListener { pyqPublishMode = 0; updatePyqModeUi() }
        btnModeImpRule.setOnClickListener { pyqPublishMode = 1; updatePyqModeUi() }
        updatePyqModeUi()

        val adminPyqListContainer = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(14) }
        }

        val btnPublishPyq = TextView(activity).apply {
            text = "Upload & Publish PDF Live"
            setTextColor(Color.WHITE)
            textSize = 13f
            setTypeface(null, Typeface.BOLD)
            gravity = Gravity.CENTER
            background = GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT,
                intArrayOf(Color.parseColor("#38BDF8"), Color.parseColor("#0284C7"))
            ).apply { cornerRadius = dp(14).toFloat() }
            setPadding(dp(12), dp(12), dp(12), dp(12))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(2) }
            setOnClickListener {
                if (isUploadingPdf) return@setOnClickListener
                val kind = if (pyqPublishMode == 0) "pyq" else "important"
                val yr = etPyqYear.text.toString().trim().ifBlank { "2026" }
                val setStr = etPyqSet.text.toString().trim()
                val titleStr = etPyqTitle.text.toString().trim()
                val urlStr = etPyqPdfUrl.text.toString().trim()
                val picked = selectedPdfUri

                if (picked != null) {
                    isUploadingPdf = true
                    alpha = 0.6f
                    uploadProgressBox.visibility = View.VISIBLE
                    pbUploadPdf.progress = 2
                    tvUploadStatus.text = "Preparing PDF upload..."
                    NovaPyqHub.uploadPdfFromDevice(
                        context = activity,
                        pdfUri = picked,
                        kind = kind,
                        subjectOrCat = selectedAdminSubOrCat,
                        year = yr,
                        setCode = setStr,
                        customTitle = titleStr,
                        onProgress = { pct, msg ->
                            pbUploadPdf.progress = pct
                            tvUploadStatus.text = msg
                        },
                        onResult = { ok, msg ->
                            isUploadingPdf = false
                            alpha = 1f
                            uploadProgressBox.visibility = View.GONE
                            Toast.makeText(activity, msg, Toast.LENGTH_LONG).show()
                            if (ok) {
                                selectedPdfUri = null
                                selectedFileRow.visibility = View.GONE
                                etPyqTitle.setText("")
                                etPyqSet.setText("")
                                etPyqPdfUrl.setText("")
                            }
                        }
                    )
                } else if (urlStr.isNotBlank()) {
                    NovaPyqHub.publishPdfFromUrl(
                        kind = kind,
                        subjectOrCat = selectedAdminSubOrCat,
                        year = yr,
                        setCode = setStr,
                        customTitle = titleStr,
                        rawUrl = urlStr
                    ) { ok, msg ->
                        Toast.makeText(activity, msg, Toast.LENGTH_LONG).show()
                        if (ok) {
                            etPyqTitle.setText("")
                            etPyqSet.setText("")
                            etPyqPdfUrl.setText("")
                        }
                    }
                } else {
                    Toast.makeText(activity, "Choose a PDF file from phone or paste a PDF link first", Toast.LENGTH_SHORT).show()
                }
            }
        }

        pyqAdminBox.addView(btnPublishPyq)
        pyqAdminBox.addView(adminPyqListContainer)
        tabContainers.add(pyqAdminBox)
        inner.addView(pyqAdminBox)

        // --- TAB 2: GLOBAL DATE-SHEET (SYNCED FOR ALL USERS) ---
        val dateSheetBox = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            visibility = View.GONE
            background = GradientDrawable().apply {
                cornerRadius = dp(18).toFloat()
                setColor(Color.parseColor("#CC071326"))
                setStroke(dp(1), Color.parseColor("#6638BDF8"))
            }
            setPadding(dp(14), dp(14), dp(14), dp(14))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(12) }
        }
        dateSheetBox.addView(TextView(activity).apply {
            text = "Global Exam Date-Sheet"
            setTextColor(Color.parseColor("#7DD3FC"))
            textSize = 15f
            setTypeface(null, Typeface.BOLD)
        })
        dateSheetBox.addView(TextView(activity).apply {
            text = "Add exam date & time here — it syncs live to every student's Home screen & schedules 24H countdown alerts."
            setTextColor(Color.parseColor("#94A3B8"))
            textSize = 11f
            setPadding(0, dp(2), 0, dp(10))
        })

        val etExamSub = EditText(activity).apply {
            hint = "Subject / Paper Name (e.g. Mathematics Paper 1)"
            setHintTextColor(Color.parseColor("#94A3B8"))
            setTextColor(Color.WHITE)
            textSize = 13f
            background = GradientDrawable().apply {
                cornerRadius = dp(12).toFloat()
                setColor(Color.parseColor("#99040C1C"))
                setStroke(dp(1), Color.parseColor("#5538BDF8"))
            }
            setPadding(dp(12), dp(10), dp(12), dp(10))
        }
        val cal = Calendar.getInstance().apply {
            add(Calendar.DAY_OF_YEAR, 1)
            set(Calendar.HOUR_OF_DAY, 8)
            set(Calendar.MINUTE, 30)
            set(Calendar.SECOND, 0)
        }
        val btnPickDt = TextView(activity).apply {
            text = "Date & Time: ${SimpleDateFormat("d MMM yyyy, h:mm a", Locale.ENGLISH).format(cal.time)}"
            setTextColor(Color.parseColor("#FDE047"))
            textSize = 12f
            setTypeface(null, Typeface.BOLD)
            gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                cornerRadius = dp(12).toFloat()
                setColor(Color.parseColor("#99040C1C"))
                setStroke(dp(1), Color.parseColor("#55FBBF24"))
            }
            setPadding(dp(12), dp(11), dp(12), dp(11))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(8) }
            setOnClickListener {
                DatePickerDialog(
                    activity,
                    { _, y, m, d ->
                        cal.set(Calendar.YEAR, y)
                        cal.set(Calendar.MONTH, m)
                        cal.set(Calendar.DAY_OF_MONTH, d)
                        TimePickerDialog(
                            activity,
                            { _, hr, min ->
                                cal.set(Calendar.HOUR_OF_DAY, hr)
                                cal.set(Calendar.MINUTE, min)
                                text = "Date & Time: ${SimpleDateFormat("d MMM yyyy, h:mm a", Locale.ENGLISH).format(cal.time)}"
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

        val adminExamListContainer = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(10) }
        }

        val btnPublishExam = TextView(activity).apply {
            text = "Publish Date-Sheet to All Users"
            setTextColor(Color.WHITE)
            textSize = 12.5f
            setTypeface(null, Typeface.BOLD)
            gravity = Gravity.CENTER
            background = GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT,
                intArrayOf(Color.parseColor("#38BDF8"), Color.parseColor("#0284C7"))
            ).apply {
                cornerRadius = dp(14).toFloat()
            }
            setPadding(dp(12), dp(11), dp(12), dp(11))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(10) }
            setOnClickListener {
                addGlobalExamDate(etExamSub.text.toString(), cal.timeInMillis) { ok, msg ->
                    Toast.makeText(activity, msg, Toast.LENGTH_SHORT).show()
                    if (ok) etExamSub.setText("")
                }
            }
        }

        dateSheetBox.addView(etExamSub)
        dateSheetBox.addView(btnPickDt)
        dateSheetBox.addView(btnPublishExam)
        dateSheetBox.addView(adminExamListContainer)
        tabContainers.add(dateSheetBox)
        inner.addView(dateSheetBox)

        // --- TAB 2: MUSIC API SYNC ---
        val apiBox = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            visibility = View.GONE
            background = GradientDrawable().apply {
                cornerRadius = dp(18).toFloat()
                setColor(Color.parseColor("#CC071326"))
                setStroke(dp(1), Color.parseColor("#6638BDF8"))
            }
            setPadding(dp(14), dp(14), dp(14), dp(14))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(12) }
        }
        apiBox.addView(TextView(activity).apply {
            text = "Global Music API Sync"
            setTextColor(Color.parseColor("#7DD3FC"))
            textSize = 15f
            setTypeface(null, Typeface.BOLD)
        })
        val tvCurrentApi = TextView(activity).apply {
            text = "Active Global API: Built-in Mirrors"
            setTextColor(Color.parseColor("#4ADE80"))
            textSize = 11.5f
            setPadding(0, dp(4), 0, dp(10))
        }
        val etApiUrl = EditText(activity).apply {
            hint = "https://saavn.dev"
            setHintTextColor(Color.parseColor("#94A3B8"))
            setTextColor(Color.WHITE)
            textSize = 13f
            setSingleLine(true)
            setText(getSyncedApiUrl())
            background = GradientDrawable().apply {
                cornerRadius = dp(12).toFloat()
                setColor(Color.parseColor("#99040C1C"))
                setStroke(dp(1), Color.parseColor("#5538BDF8"))
            }
            setPadding(dp(12), dp(10), dp(12), dp(10))
        }
        val btnSyncApi = TextView(activity).apply {
            text = "Test & Sync API to All Users"
            setTextColor(Color.WHITE)
            textSize = 12.5f
            setTypeface(null, Typeface.BOLD)
            gravity = Gravity.CENTER
            background = GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT,
                intArrayOf(Color.parseColor("#38BDF8"), Color.parseColor("#0284C7"))
            ).apply {
                cornerRadius = dp(14).toFloat()
            }
            setPadding(dp(12), dp(11), dp(12), dp(11))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(10) }
            setOnClickListener {
                val url = etApiUrl.text.toString().trim()
                if (url.isEmpty()) {
                    syncGlobalMusicApiUrl("") { _, msg ->
                        Toast.makeText(activity, msg, Toast.LENGTH_SHORT).show()
                    }
                    return@setOnClickListener
                }
                tvCurrentApi.text = "Testing server..."
                onTestApiUrl(url) { ok, testMsg ->
                    if (ok) {
                        syncGlobalMusicApiUrl(url) { _, syncMsg ->
                            tvCurrentApi.text = "Active Global API: $url"
                            Toast.makeText(activity, syncMsg, Toast.LENGTH_SHORT).show()
                        }
                    } else {
                        tvCurrentApi.text = "Error: $testMsg"
                        Toast.makeText(activity, testMsg, Toast.LENGTH_LONG).show()
                    }
                }
            }
        }
        val btnResetApi = TextView(activity).apply {
            text = "Reset to Built-in Mirrors (All Users)"
            setTextColor(Color.parseColor("#FDE047"))
            textSize = 11.5f
            setTypeface(null, Typeface.BOLD)
            gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                cornerRadius = dp(14).toFloat()
                setColor(Color.parseColor("#22FBBF24"))
                setStroke(dp(1), Color.parseColor("#66FBBF24"))
            }
            setPadding(dp(10), dp(9), dp(10), dp(9))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(8) }
            setOnClickListener {
                etApiUrl.setText("")
                syncGlobalMusicApiUrl("") { _, msg ->
                    tvCurrentApi.text = "Active Global API: Built-in Mirrors"
                    Toast.makeText(activity, msg, Toast.LENGTH_SHORT).show()
                }
            }
        }
        apiBox.addView(tvCurrentApi)
        apiBox.addView(etApiUrl)
        apiBox.addView(btnSyncApi)
        apiBox.addView(btnResetApi)

        // --- LIVE SHARE LINK DOMAIN SWITCH (PRIMARY VERCEL <-> FALLBACK GITHUB PAGES) ---
        apiBox.addView(View(activity).apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                dp(1)
            ).apply { topMargin = dp(16); bottomMargin = dp(12) }
            setBackgroundColor(Color.parseColor("#3338BDF8"))
        })
        apiBox.addView(TextView(activity).apply {
            text = "Share Website Link (Primary + Fallback)"
            setTextColor(Color.parseColor("#7DD3FC"))
            textSize = 14.5f
            setTypeface(null, Typeface.BOLD)
        })
        val tvCurrentShareDomain = TextView(activity).apply {
            text = "Active Share URL: ${NovaPyqHub.getActiveShareBaseUrl()}"
            setTextColor(Color.parseColor("#4ADE80"))
            textSize = 11f
            setPadding(0, dp(4), 0, dp(10))
        }
        val shareSwitchRow = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }
        val btnUseVercel = TextView(activity).apply {
            text = "Vercel (Primary)"
            setTextColor(Color.WHITE)
            textSize = 11.5f
            setTypeface(null, Typeface.BOLD)
            gravity = Gravity.CENTER
            background = GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT,
                intArrayOf(Color.parseColor("#38BDF8"), Color.parseColor("#0284C7"))
            ).apply { cornerRadius = dp(13).toFloat() }
            setPadding(dp(10), dp(10), dp(10), dp(10))
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginEnd = dp(6)
            }
            setOnClickListener {
                NovaPyqHub.syncGlobalShareBaseUrl(NovaPyqHub.PRIMARY_SHARE_BASE_URL) { _, msg ->
                    tvCurrentShareDomain.text = "Active Share URL: ${NovaPyqHub.getActiveShareBaseUrl()}"
                    Toast.makeText(activity, msg, Toast.LENGTH_SHORT).show()
                }
            }
        }
        val btnUseGithubFallback = TextView(activity).apply {
            text = "GitHub (Fallback)"
            setTextColor(Color.parseColor("#FDE047"))
            textSize = 11.5f
            setTypeface(null, Typeface.BOLD)
            gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                cornerRadius = dp(13).toFloat()
                setColor(Color.parseColor("#24FBBF24"))
                setStroke(dp(1), Color.parseColor("#77FBBF24"))
            }
            setPadding(dp(10), dp(10), dp(10), dp(10))
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            setOnClickListener {
                NovaPyqHub.syncGlobalShareBaseUrl(NovaPyqHub.FALLBACK_SHARE_BASE_URL) { _, msg ->
                    tvCurrentShareDomain.text = "Active Share URL: ${NovaPyqHub.getActiveShareBaseUrl()}"
                    Toast.makeText(activity, msg, Toast.LENGTH_SHORT).show()
                }
            }
        }
        shareSwitchRow.addView(btnUseVercel)
        shareSwitchRow.addView(btnUseGithubFallback)
        apiBox.addView(tvCurrentShareDomain)
        apiBox.addView(shareSwitchRow)

        // --- CHAT GIF API (LIVE REMOTE EDITABLE FOR ALL USERS) ---
        apiBox.addView(View(activity).apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                dp(1)
            ).apply { topMargin = dp(16); bottomMargin = dp(12) }
            setBackgroundColor(Color.parseColor("#3338BDF8"))
        })
        apiBox.addView(TextView(activity).apply {
            text = "Chat GIF API (Live Remote Sync)"
            setTextColor(Color.parseColor("#7DD3FC"))
            textSize = 14.5f
            setTypeface(null, Typeface.BOLD)
        })
        val tvCurrentGifApi = TextView(activity).apply {
            text = "Active GIF Engine: ${NovaChatEngine.formatGifApiStatusLabel(activity)}"
            setTextColor(Color.parseColor("#4ADE80"))
            textSize = 11f
            setPadding(0, dp(4), 0, dp(10))
        }
        val btnEditGifApi = TextView(activity).apply {
            text = "Configure / Edit GIF API (All Users)"
            setTextColor(Color.WHITE)
            textSize = 12f
            setTypeface(null, Typeface.BOLD)
            gravity = Gravity.CENTER
            background = GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT,
                intArrayOf(Color.parseColor("#6366F1"), Color.parseColor("#2563EB"))
            ).apply { cornerRadius = dp(14).toFloat() }
            setPadding(dp(12), dp(11), dp(12), dp(11))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
            setOnClickListener {
                NovaChatEngine.openGifApiConfigEditorDialog(activity, lightMode = false) {
                    tvCurrentGifApi.text = "Active GIF Engine: ${NovaChatEngine.formatGifApiStatusLabel(activity)}"
                }
            }
        }
        apiBox.addView(tvCurrentGifApi)
        apiBox.addView(btnEditGifApi)

        // --- INSTAGRAM AUTO-MEDIA API (MULTI-KEY AUTO-ROTATION FOR ALL USERS) ---
        apiBox.addView(View(activity).apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                dp(1)
            ).apply { topMargin = dp(16); bottomMargin = dp(12) }
            setBackgroundColor(Color.parseColor("#33DD2A7B"))
        })
        apiBox.addView(TextView(activity).apply {
            text = "Instagram Auto-Media API (Chat Links)"
            setTextColor(Color.parseColor("#F472B6"))
            textSize = 14.5f
            setTypeface(null, Typeface.BOLD)
        })
        val tvCurrentIgApi = TextView(activity).apply {
            text = "IG Engine: ${NovaIgBridge.formatStatusLabel(activity)}"
            setTextColor(Color.parseColor("#4ADE80"))
            textSize = 11f
            setPadding(0, dp(4), 0, dp(10))
        }
        val btnEditIgApi = TextView(activity).apply {
            text = "Configure / Edit IG API Keys (All Users)"
            setTextColor(Color.WHITE)
            textSize = 12f
            setTypeface(null, Typeface.BOLD)
            gravity = Gravity.CENTER
            background = GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT,
                intArrayOf(Color.parseColor("#DD2A7B"), Color.parseColor("#8134AF"))
            ).apply { cornerRadius = dp(14).toFloat() }
            setPadding(dp(12), dp(11), dp(12), dp(11))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
            setOnClickListener {
                NovaIgBridge.openIgApiConfigDialog(activity, lightMode = false)
                mainHandler.postDelayed({
                    tvCurrentIgApi.text = "IG Engine: ${NovaIgBridge.formatStatusLabel(activity)}"
                }, 400L)
            }
        }
        apiBox.addView(tvCurrentIgApi)
        apiBox.addView(btnEditIgApi)

        tabContainers.add(apiBox)
        inner.addView(apiBox)

        // --- TAB 3: REGISTERED USERS DIRECTORY ---
        val usersBox = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            visibility = View.GONE
            background = GradientDrawable().apply {
                cornerRadius = dp(18).toFloat()
                setColor(Color.parseColor("#CC071326"))
                setStroke(dp(1), Color.parseColor("#6638BDF8"))
            }
            setPadding(dp(14), dp(14), dp(14), dp(14))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(12) }
        }
        val tvUsersHeader = TextView(activity).apply {
            text = "Registered Google Users (0)"
            setTextColor(Color.parseColor("#7DD3FC"))
            textSize = 15f
            setTypeface(null, Typeface.BOLD)
        }
        val tvUsersVersionSummary = TextView(activity).apply {
            text = "Version breakdown loading..."
            setTextColor(Color.parseColor("#CBD5E1"))
            textSize = 11f
            background = GradientDrawable().apply {
                cornerRadius = dp(12).toFloat()
                setColor(Color.parseColor("#99040C1C"))
                setStroke(dp(1), Color.parseColor("#4438BDF8"))
            }
            setPadding(dp(11), dp(8), dp(11), dp(8))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(8) }
        }
        var activeUserVerFilter = "ALL"
        val userFilterRow = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(8) }
        }
        val userFilterChips = LinkedHashMap<String, TextView>()
        val usersListContainer = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(8) }
        }
        usersBox.addView(tvUsersHeader)
        usersBox.addView(tvUsersVersionSummary)
        usersBox.addView(userFilterRow)
        usersBox.addView(usersListContainer)
        tabContainers.add(usersBox)
        inner.addView(usersBox)

        // --- TAB 4: IN-APP UPDATE PUBLISHER ---
        val updateBox = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            visibility = View.GONE
            background = GradientDrawable().apply {
                cornerRadius = dp(18).toFloat()
                setColor(Color.parseColor("#CC071326"))
                setStroke(dp(1), Color.parseColor("#6638BDF8"))
            }
            setPadding(dp(14), dp(14), dp(14), dp(14))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(12) }
        }
        updateBox.addView(TextView(activity).apply {
            text = "Publish In-App OTA Update"
            setTextColor(Color.parseColor("#7DD3FC"))
            textSize = 15f
            setTypeface(null, Typeface.BOLD)
        })
        val tvCurPublished = TextView(activity).apply {
            text = "Installed: v${getInstalledVersionName(activity)}"
            setTextColor(Color.parseColor("#4ADE80"))
            textSize = 11.5f
            setPadding(0, dp(3), 0, dp(10))
        }
        val etUpdVer = EditText(activity).apply {
            hint = "New Version (e.g. 5.1)"
            setHintTextColor(Color.parseColor("#94A3B8"))
            setTextColor(Color.WHITE)
            textSize = 13f
            setSingleLine(true)
            background = GradientDrawable().apply {
                cornerRadius = dp(12).toFloat()
                setColor(Color.parseColor("#99040C1C"))
                setStroke(dp(1), Color.parseColor("#5538BDF8"))
            }
            setPadding(dp(12), dp(10), dp(12), dp(10))
        }
        val etUpdNotes = EditText(activity).apply {
            hint = "What's New (e.g. Smooth 120Hz scroll + Smart Room Link)"
            setHintTextColor(Color.parseColor("#94A3B8"))
            setTextColor(Color.WHITE)
            textSize = 12.5f
            minLines = 2
            background = GradientDrawable().apply {
                cornerRadius = dp(12).toFloat()
                setColor(Color.parseColor("#99040C1C"))
                setStroke(dp(1), Color.parseColor("#5538BDF8"))
            }
            setPadding(dp(12), dp(10), dp(12), dp(10))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(8) }
        }
        val etUpdApkUrl = EditText(activity).apply {
            hint = "Direct APK URL (https://github.com/.../NovaPulse.apk)"
            setHintTextColor(Color.parseColor("#94A3B8"))
            setTextColor(Color.parseColor("#FDE047"))
            textSize = 12.5f
            setSingleLine(true)
            background = GradientDrawable().apply {
                cornerRadius = dp(12).toFloat()
                setColor(Color.parseColor("#99040C1C"))
                setStroke(dp(1), Color.parseColor("#55FBBF24"))
            }
            setPadding(dp(12), dp(10), dp(12), dp(10))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(8) }
        }
        val btnPublishUpd = TextView(activity).apply {
            text = "Publish Update to All Users"
            setTextColor(Color.parseColor("#030917"))
            textSize = 12.5f
            setTypeface(null, Typeface.BOLD)
            gravity = Gravity.CENTER
            background = GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT,
                intArrayOf(Color.parseColor("#FDE047"), Color.parseColor("#F59E0B"))
            ).apply { cornerRadius = dp(14).toFloat() }
            setPadding(dp(12), dp(11), dp(12), dp(11))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(10) }
            setOnClickListener {
                publishAppUpdate(
                    etUpdVer.text.toString(),
                    etUpdNotes.text.toString(),
                    etUpdApkUrl.text.toString()
                ) { ok, msg ->
                    Toast.makeText(activity, msg, Toast.LENGTH_LONG).show()
                    if (ok) {
                        tvCurPublished.text = "Published Live: v${etUpdVer.text.toString().trim()}"
                    }
                }
            }
        }
        updateBox.addView(tvCurPublished)
        updateBox.addView(etUpdVer)
        updateBox.addView(etUpdNotes)
        updateBox.addView(etUpdApkUrl)
        updateBox.addView(btnPublishUpd)
        tabContainers.add(updateBox)
        inner.addView(updateBox)

        scroll.addView(inner)
        overlay.addView(scroll)

        val idx = rootFrame.indexOfChild(insertBefore).coerceAtLeast(0)
        rootFrame.addView(overlay, idx)
        selectAdminTab(0)

        val refreshAdminFn: () -> Unit = {
            val pub = latestAppUpdate
            if (pub != null) {
                tvCurPublished.text = "Installed: v${getInstalledVersionName(activity)}  •  Cloud Live: v${pub.versionName}"
                if (etUpdVer.text.isNullOrBlank()) etUpdVer.setText(pub.versionName)
                if (etUpdNotes.text.isNullOrBlank()) etUpdNotes.setText(pub.changelog)
                if (etUpdApkUrl.text.isNullOrBlank()) etUpdApkUrl.setText(pub.apkUrl)
            }
            val apiNow = getSyncedApiUrl()
            tvCurrentApi.text = if (apiNow.isBlank()) "Active Global API: Built-in Mirrors" else "Active Global API: $apiNow"
            tvCurrentShareDomain.text = "Active Share URL: ${NovaPyqHub.getActiveShareBaseUrl()}"

            // Refresh Published News / Ad Slots inside Admin Panel
            adminNewsListContainer.removeAllViews()
            val allAds = getAllNewsAds()
            adminNewsListContainer.addView(TextView(activity).apply {
                text = "Published News & Ad Slots (${allAds.size})"
                setTextColor(Color.parseColor("#94A3B8"))
                textSize = 11f
                setPadding(0, 0, 0, dp(4))
            })
            if (allAds.isEmpty()) {
                adminNewsListContainer.addView(TextView(activity).apply {
                    text = "No active news or ads — app shows zero empty slots."
                    setTextColor(Color.parseColor("#64748B"))
                    textSize = 11.5f
                    setPadding(dp(2), dp(4), dp(2), dp(4))
                })
            } else {
                for (ad in allAds) {
                    val adRow = LinearLayout(activity).apply {
                        orientation = LinearLayout.HORIZONTAL
                        gravity = Gravity.CENTER_VERTICAL
                        background = GradientDrawable().apply {
                            cornerRadius = dp(13).toFloat()
                            setColor(Color.parseColor("#99040C1C"))
                            setStroke(dp(1), Color.parseColor(if (ad.active) "#6638BDF8" else "#3364748B"))
                        }
                        setPadding(dp(10), dp(9), dp(10), dp(9))
                        layoutParams = LinearLayout.LayoutParams(
                            LinearLayout.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.WRAP_CONTENT
                        ).apply { topMargin = dp(7) }
                    }
                    val adCol = LinearLayout(activity).apply {
                        orientation = LinearLayout.VERTICAL
                        layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp(8) }
                    }
                    adCol.addView(TextView(activity).apply {
                        text = "[${ad.slot}] ${ad.title}"
                        setTextColor(if (ad.active) Color.WHITE else Color.parseColor("#94A3B8"))
                        textSize = 12f
                        setTypeface(null, Typeface.BOLD)
                        maxLines = 1
                        ellipsize = TextUtils.TruncateAt.END
                    })
                    val statusMeta = buildString {
                        append(if (ad.active) "LIVE" else "PAUSED")
                        append(" • ${ad.badge}")
                        if (ad.linkUrl.isNotBlank()) append(" • Has Link")
                        if (ad.imageBase64.isNotBlank() || ad.imageUrl.isNotBlank()) append(" • Photo")
                    }
                    adCol.addView(TextView(activity).apply {
                        text = statusMeta
                        setTextColor(Color.parseColor(if (ad.active) "#4ADE80" else "#FBBF24"))
                        textSize = 10f
                    })
                    val btnToggle = TextView(activity).apply {
                        text = if (ad.active) "Pause" else "Live"
                        setTextColor(Color.parseColor(if (ad.active) "#FDE047" else "#4ADE80"))
                        textSize = 10.5f
                        setTypeface(null, Typeface.BOLD)
                        setSingleLine(true)
                        background = GradientDrawable().apply {
                            cornerRadius = dp(10).toFloat()
                            setColor(Color.parseColor("#2238BDF8"))
                        }
                        setPadding(dp(9), dp(5), dp(9), dp(5))
                        layoutParams = LinearLayout.LayoutParams(
                            ViewGroup.LayoutParams.WRAP_CONTENT,
                            ViewGroup.LayoutParams.WRAP_CONTENT
                        ).apply { marginEnd = dp(6) }
                        setOnClickListener {
                            toggleNewsAdActive(ad.id, !ad.active) { _, m ->
                                Toast.makeText(activity, m, Toast.LENGTH_SHORT).show()
                            }
                        }
                    }
                    val btnDelAd = TextView(activity).apply {
                        text = "Del"
                        setTextColor(Color.parseColor("#F87171"))
                        textSize = 10.5f
                        setTypeface(null, Typeface.BOLD)
                        setSingleLine(true)
                        setPadding(dp(6), dp(5), dp(4), dp(5))
                        setOnClickListener {
                            deleteNewsAd(ad.id) { _, m ->
                                Toast.makeText(activity, m, Toast.LENGTH_SHORT).show()
                            }
                        }
                    }
                    adRow.addView(adCol)
                    adRow.addView(btnToggle)
                    adRow.addView(btnDelAd)
                    adminNewsListContainer.addView(adRow)
                }
            }

            // Refresh Published PYQ & Important PDFs inside Admin Panel
            adminPyqListContainer.removeAllViews()
            val liveDocs = NovaPyqHub.getAllDocs()
            val pyqCount = liveDocs.count { it.kind == "pyq" }
            val impCount = liveDocs.count { it.kind == "important" }
            adminPyqListContainer.addView(TextView(activity).apply {
                text = "Live PDFs: $pyqCount PYQ • $impCount Important"
                setTextColor(Color.parseColor("#94A3B8"))
                textSize = 11f
                setPadding(0, 0, 0, dp(4))
            })
            for (d in liveDocs) {
                val isPyq = d.kind == "pyq"
                val r = LinearLayout(activity).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    background = GradientDrawable().apply {
                        cornerRadius = dp(12).toFloat()
                        setColor(Color.parseColor("#99040C1C"))
                        setStroke(dp(1), Color.parseColor(if (isPyq) "#3838BDF8" else "#44FBBF24"))
                    }
                    setPadding(dp(10), dp(8), dp(10), dp(8))
                    layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT
                    ).apply { topMargin = dp(6) }
                }
                val col = LinearLayout(activity).apply {
                    orientation = LinearLayout.VERTICAL
                    layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                }
                col.addView(TextView(activity).apply {
                    text = (if (isPyq) "[PYQ] " else "[IMP] ") + d.title
                    setTextColor(if (isPyq) Color.WHITE else Color.parseColor("#FDE047"))
                    textSize = 12f
                    setTypeface(null, Typeface.BOLD)
                    maxLines = 1
                    ellipsize = TextUtils.TruncateAt.END
                })
                val metaLine = buildString {
                    append(d.subject)
                    if (isPyq) append(" • ${d.year}")
                    if (d.setCode.isNotBlank()) append(" • Set ${d.setCode}")
                    if (d.sizeBytes > 0L) append(" • ${NovaPyqHub.formatSize(d.sizeBytes)}")
                }
                col.addView(TextView(activity).apply {
                    text = metaLine
                    setTextColor(Color.parseColor("#7DD3FC"))
                    textSize = 10f
                })
                val btnDel = TextView(activity).apply {
                    text = "Delete"
                    setTextColor(Color.parseColor("#F87171"))
                    textSize = 11f
                    setTypeface(null, Typeface.BOLD)
                    setPadding(dp(8), dp(4), dp(4), dp(4))
                    setOnClickListener {
                        NovaPyqHub.deletePyqPdf(activity, d.id) { _, m ->
                            Toast.makeText(activity, m, Toast.LENGTH_SHORT).show()
                        }
                    }
                }
                r.addView(col)
                r.addView(btnDel)
                adminPyqListContainer.addView(r)
            }

            // Refresh Global Date-Sheet rows inside Admin Panel
            adminExamListContainer.removeAllViews()
            val exams = getGlobalDateSheet()
            val dtFmt = SimpleDateFormat("d MMM • h:mm a", Locale.ENGLISH)
            for (ex in exams) {
                val r = LinearLayout(activity).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    background = GradientDrawable().apply {
                        cornerRadius = dp(12).toFloat()
                        setColor(Color.parseColor("#99040C1C"))
                        setStroke(dp(1), Color.parseColor("#3838BDF8"))
                    }
                    setPadding(dp(10), dp(8), dp(10), dp(8))
                    layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT
                    ).apply { topMargin = dp(6) }
                }
                val col = LinearLayout(activity).apply {
                    orientation = LinearLayout.VERTICAL
                    layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                }
                col.addView(TextView(activity).apply {
                    text = ex.subject
                    setTextColor(Color.WHITE)
                    textSize = 12.5f
                    setTypeface(null, Typeface.BOLD)
                })
                col.addView(TextView(activity).apply {
                    text = dtFmt.format(Date(ex.dateMillis))
                    setTextColor(Color.parseColor("#94A3B8"))
                    textSize = 10.5f
                })
                val btnDel = TextView(activity).apply {
                    text = "Delete"
                    setTextColor(Color.parseColor("#F87171"))
                    textSize = 11f
                    setTypeface(null, Typeface.BOLD)
                    setPadding(dp(8), dp(4), dp(4), dp(4))
                    setOnClickListener {
                        removeGlobalExamDate(ex) { _, m ->
                            Toast.makeText(activity, m, Toast.LENGTH_SHORT).show()
                        }
                    }
                }
                r.addView(col)
                r.addView(btnDel)
                adminExamListContainer.addView(r)
            }

            // Refresh Registered Users list with Live App Version Tracking!
            val allUsers = getRegisteredUsers()
            val latestRefVer = latestAppUpdate?.versionName?.takeIf { it.isNotBlank() }
                ?: getInstalledVersionName(activity)

            fun isUserLatest(u: CloudUser): Boolean {
                if (u.appVersion.isBlank()) return false
                return !isNewerVersion(latestRefVer, u.appVersion)
            }

            fun formatSeenAgo(ms: Long): String {
                if (ms <= 0L) return "Unknown"
                val diff = (System.currentTimeMillis() - ms).coerceAtLeast(0L)
                val mins = diff / 60_000L
                val hrs = mins / 60L
                val days = hrs / 24L
                return when {
                    mins < 2L -> "Online now"
                    mins < 60L -> "${mins}m ago"
                    hrs < 24L -> "${hrs}h ago"
                    else -> "${days}d ago"
                }
            }

            val latestCnt = allUsers.count { isUserLatest(it) }
            val outdatedCnt = allUsers.count { it.appVersion.isNotBlank() && !isUserLatest(it) }
            val legacyCnt = allUsers.count { it.appVersion.isBlank() }

            val verCountsText = allUsers
                .groupBy { it.appVersion.ifBlank { "Old/Pre-track" } }
                .entries
                .sortedByDescending { it.value.size }
                .joinToString("  •  ") { (v, list) ->
                    val label = if (v.startsWith("Old")) v else "v$v"
                    "$label: ${list.size}"
                }

            tvUsersHeader.text = "Registered Users (${allUsers.size})  •  Latest v$latestRefVer"
            tvUsersVersionSummary.text = if (allUsers.isEmpty()) {
                "Waiting for users to sync..."
            } else {
                "Latest: $latestCnt  |  Outdated: $outdatedCnt  |  Older: $legacyCnt\nBreakdown: $verCountsText"
            }

            fun renderFilteredUsersList() {
                // Build/update filter chips once
                if (userFilterChips.isEmpty()) {
                    val fSpecs = listOf("ALL" to "All", "LATEST" to "Latest", "OUTDATED" to "Outdated")
                    for ((fk, fl) in fSpecs) {
                        val chip = TextView(activity).apply {
                            text = fl
                            textSize = 11f
                            setTypeface(null, Typeface.BOLD)
                            gravity = Gravity.CENTER
                            setPadding(dp(12), dp(6), dp(12), dp(6))
                            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                                if (fk != "OUTDATED") marginEnd = dp(6)
                            }
                            setOnClickListener {
                                activeUserVerFilter = fk
                                renderFilteredUsersList()
                            }
                        }
                        userFilterChips[fk] = chip
                        userFilterRow.addView(chip)
                    }
                }
                userFilterChips["ALL"]?.text = "All (${allUsers.size})"
                userFilterChips["LATEST"]?.text = "Latest ($latestCnt)"
                userFilterChips["OUTDATED"]?.text = "Old (${outdatedCnt + legacyCnt})"
                for ((fk, tv) in userFilterChips) {
                    val sel = fk == activeUserVerFilter
                    tv.setTextColor(if (sel) Color.parseColor("#030917") else Color.parseColor("#CBD5E1"))
                    tv.background = GradientDrawable().apply {
                        cornerRadius = dp(14).toFloat()
                        if (sel) {
                            setColor(Color.parseColor(if (fk == "OUTDATED") "#FBBF24" else "#38BDF8"))
                        } else {
                            setColor(Color.parseColor("#99040C1C"))
                            setStroke(dp(1), Color.parseColor("#4438BDF8"))
                        }
                    }
                }

                val filteredUsers = when (activeUserVerFilter) {
                    "LATEST" -> allUsers.filter { isUserLatest(it) }
                    "OUTDATED" -> allUsers.filter { !isUserLatest(it) }
                    else -> allUsers
                }

                usersListContainer.removeAllViews()
                if (filteredUsers.isEmpty()) {
                    usersListContainer.addView(TextView(activity).apply {
                        text = if (allUsers.isEmpty()) "No users synced yet." else "No users in this version filter."
                        setTextColor(Color.parseColor("#94A3B8"))
                        textSize = 12f
                        setPadding(dp(4), dp(8), dp(4), dp(8))
                    })
                    return
                }

                for (u in filteredUsers) {
                    val onLatest = isUserLatest(u)
                    val uRow = LinearLayout(activity).apply {
                        orientation = LinearLayout.HORIZONTAL
                        gravity = Gravity.CENTER_VERTICAL
                        background = GradientDrawable().apply {
                            cornerRadius = dp(14).toFloat()
                            setColor(Color.parseColor("#99040C1C"))
                            setStroke(dp(1), Color.parseColor(if (u.isAdmin) "#88FBBF24" else "#3838BDF8"))
                        }
                        setPadding(dp(10), dp(9), dp(10), dp(9))
                        layoutParams = LinearLayout.LayoutParams(
                            LinearLayout.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.WRAP_CONTENT
                        ).apply { topMargin = dp(7) }
                    }
                    val avatar = ImageView(activity).apply {
                        layoutParams = LinearLayout.LayoutParams(dp(40), dp(40)).apply { marginEnd = dp(10) }
                        setImageResource(R.drawable.ic_app_logo)
                    }
                    if (u.photoUrl.isNotBlank()) {
                        try {
                            Glide.with(activity).load(Uri.parse(u.photoUrl)).circleCrop().error(R.drawable.ic_app_logo).into(avatar)
                        } catch (_: Throwable) {
                        }
                    }
                    val uCol = LinearLayout(activity).apply {
                        orientation = LinearLayout.VERTICAL
                        layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                            marginEnd = dp(6)
                        }
                    }
                    uCol.addView(TextView(activity).apply {
                        text = u.name
                        setTextColor(Color.WHITE)
                        textSize = 12.5f
                        setTypeface(null, Typeface.BOLD)
                        maxLines = 1
                        ellipsize = TextUtils.TruncateAt.END
                    })
                    uCol.addView(TextView(activity).apply {
                        text = u.email
                        setTextColor(Color.parseColor("#94A3B8"))
                        textSize = 10f
                        maxLines = 1
                        ellipsize = TextUtils.TruncateAt.END
                    })
                    val metaParts = mutableListOf(formatSeenAgo(u.lastSeenMs))
                    if (u.deviceModel.isNotBlank()) metaParts.add(u.deviceModel)
                    uCol.addView(TextView(activity).apply {
                        text = metaParts.joinToString(" • ")
                        setTextColor(Color.parseColor("#64748B"))
                        textSize = 9.5f
                        maxLines = 1
                        ellipsize = TextUtils.TruncateAt.END
                        setPadding(0, dp(2), 0, 0)
                    })

                    val rightBadges = LinearLayout(activity).apply {
                        orientation = LinearLayout.VERTICAL
                        gravity = Gravity.END
                        layoutParams = LinearLayout.LayoutParams(
                            ViewGroup.LayoutParams.WRAP_CONTENT,
                            ViewGroup.LayoutParams.WRAP_CONTENT
                        )
                    }

                    val cleanVerStr = u.appVersion.trim().removePrefix("v").removePrefix("V")
                    val verText = if (cleanVerStr.isBlank()) "Old" else "v$cleanVerStr"
                    val verBadge = TextView(activity).apply {
                        text = verText
                        textSize = 10.5f
                        setTypeface(null, Typeface.BOLD)
                        setSingleLine(true)
                        maxLines = 1
                        ellipsize = null
                        includeFontPadding = false
                        gravity = Gravity.CENTER
                        minWidth = dp(56)
                        layoutParams = LinearLayout.LayoutParams(
                            ViewGroup.LayoutParams.WRAP_CONTENT,
                            ViewGroup.LayoutParams.WRAP_CONTENT
                        )
                        setTextColor(
                            Color.parseColor(
                                when {
                                    cleanVerStr.isBlank() -> "#94A3B8"
                                    onLatest -> "#4ADE80"
                                    else -> "#FBBF24"
                                }
                            )
                        )
                        background = GradientDrawable().apply {
                            cornerRadius = dp(11).toFloat()
                            setColor(
                                Color.parseColor(
                                    when {
                                        cleanVerStr.isBlank() -> "#22475569"
                                        onLatest -> "#2222C55E"
                                        else -> "#28F59E0B"
                                    }
                                )
                            )
                            setStroke(
                                dp(1),
                                Color.parseColor(
                                    when {
                                        cleanVerStr.isBlank() -> "#4464748B"
                                        onLatest -> "#7722C55E"
                                        else -> "#77F59E0B"
                                    }
                                )
                            )
                        }
                        setPadding(dp(10), dp(4), dp(10), dp(4))
                    }
                    val roleBadge = TextView(activity).apply {
                        text = if (u.isAdmin) "ADMIN" else "USER"
                        setTextColor(Color.parseColor(if (u.isAdmin) "#FDE047" else "#7DD3FC"))
                        textSize = 8.5f
                        setTypeface(null, Typeface.BOLD)
                        setSingleLine(true)
                        maxLines = 1
                        gravity = Gravity.CENTER
                        minWidth = dp(56)
                        background = GradientDrawable().apply {
                            cornerRadius = dp(8).toFloat()
                            setColor(Color.parseColor(if (u.isAdmin) "#33FBBF24" else "#152B49"))
                        }
                        setPadding(dp(8), dp(2), dp(8), dp(2))
                        layoutParams = LinearLayout.LayoutParams(
                            ViewGroup.LayoutParams.WRAP_CONTENT,
                            ViewGroup.LayoutParams.WRAP_CONTENT
                        ).apply { topMargin = dp(4) }
                    }

                    rightBadges.addView(verBadge)
                    rightBadges.addView(roleBadge)

                    uRow.addView(avatar)
                    uRow.addView(uCol)
                    uRow.addView(rightBadges)
                    usersListContainer.addView(uRow)
                }
            }

            renderFilteredUsersList()
        }

        return Pair(overlay, refreshAdminFn)
    }

    /**
     * Expanded Categorized Interactive Help Center Overlay
     */
    fun buildHelpOverlay(
        activity: Activity,
        rootFrame: FrameLayout,
        insertBefore: View,
        makeBackBtn: (() -> Unit) -> View,
        onClose: () -> Unit
    ): FrameLayout {
        val density = activity.resources.displayMetrics.density
        fun dp(v: Int): Int = (v * density).toInt()

        val overlay = FrameLayout(activity).apply {
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
            setBackgroundColor(Color.parseColor("#FF030917"))
            visibility = View.GONE
            isClickable = true
            isFocusable = true
        }

        val scroll = ScrollView(activity).apply {
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
            isVerticalScrollBarEnabled = false
            overScrollMode = View.OVER_SCROLL_NEVER
        }

        val inner = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
            setPadding(dp(14), dp(22), dp(14), dp(36))
        }

        val topRow = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(48))
        }
        val btnBack = makeBackBtn { onClose() }
        val tvTitle = TextView(activity).apply {
            text = "HELP & USER GUIDE"
            setTextColor(Color.parseColor("#7DD3FC"))
            textSize = 13.5f
            setTypeface(null, Typeface.BOLD)
            letterSpacing = 0.12f
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginEnd = dp(40)
            }
        }
        topRow.addView(btnBack)
        topRow.addView(tvTitle)
        inner.addView(topRow)

        // Hero Banner inside Help Center
        val hero = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            background = GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                intArrayOf(Color.parseColor("#DD0E254D"), Color.parseColor("#DD050F22"))
            ).apply {
                cornerRadius = dp(20).toFloat()
                setStroke(dp(1), Color.parseColor("#7738BDF8"))
            }
            setPadding(dp(16), dp(15), dp(16), dp(15))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(8) }
        }
        hero.addView(TextView(activity).apply {
            text = "NovaPulse v${getInstalledVersionName(activity)} Knowledge Base"
            setTextColor(Color.WHITE)
            textSize = 16.5f
            setTypeface(null, Typeface.BOLD)
        })
        hero.addView(TextView(activity).apply {
            text = "Everything about PYQ 1-Tap Solutions, Music Studio, Live Rooms, Widgets, Notifications & Troubleshooting."
            setTextColor(Color.parseColor("#94A3B8"))
            textSize = 11.5f
            setPadding(0, dp(4), 0, 0)
        })
        inner.addView(hero)

        val categories = listOf("All", "PYQ & Study", "Music & Rooms", "Widgets & Pill", "Alerts & Update")
        var selectedCat = "All"

        data class HelpItem(val cat: String, val q: String, val a: String)
        val allTopics = listOf(
            HelpItem(
                "PYQ & Study",
                "1. PYQ PDF Bank (Subject & Year Wise)",
                "Open the PYQ tab in the bottom bar to browse official previous year papers by Subject and Year. Tap any PDF to download once for instant offline reading inside NovaPulse's HD PDF Reader (with pinch-zoom, landscape mode & study timer), or tap the download icon to save a copy into Downloads/NovaPulse_PYQ."
            ),
            HelpItem(
                "PYQ & Study",
                "2. Important Tab (Rules & Hindi Vidhayein)",
                "Switch to 'Important' inside the PYQ tab for curated Hindi Vidhayein (गद्य/पद्य विधाएँ), English grammar rules, high-yield Physics/Chemistry/Maths points, and revision sheets. All papers and notes cache locally on your phone after first load."
            ),
            HelpItem(
                "PYQ & Study",
                "3. Auto Device PDF Library & Study Timer",
                "Open the Study tab and tap 'ALLOW' on All Files Access once so every NCERT & study PDF on your phone loads automatically with individual saved reading timers, Favorites filter, and 5x crisp vector zoom."
            ),
            HelpItem(
                "Music & Rooms",
                "4. Personalized Endless Music Feed & Vibe Mix",
                "NovaMusic learns from your Liked & Recent songs to build a fresh, duplicate-free Endless Feed every time you open the app. Tap 'Vibe Mix' for an instant multi-artist playlist without touching your search bar. Tap any song for zero-lag 160kbps fast-start streaming."
            ),
            HelpItem(
                "Music & Rooms",
                "5. Full Player Pro Tools (Up Next, Sleep Timer & Sound FX)",
                "Tap the mini-player to open the full player. Use 'Up Next' to view or jump inside the Smart Radio queue, tap 'Sleep' to auto-pause music after 15/30/45/60 min while studying at night, and tap 'FX' to switch between Normal, Bass+, Vocal Clear, and Warm Lo-Fi."
            ),
            HelpItem(
                "Music & Rooms",
                "6. Live Music Rooms & 24/7 Live Radio",
                "Tap 'Rooms' or 'Radio' in the Music header to create a synced listening room (Host Only or Open mode), share a 1-tap invite link or 6-letter code with friends, or tune into 24/7 Lo-Fi and chill radio streams."
            ),
            HelpItem(
                "Music & Rooms",
                "7. Save MP3 Offline Without Filling Storage",
                "Online songs stream directly without wasting storage on hidden caches. Whenever you love a song, tap the download icon or 'Save MP3' to store it permanently inside Music/NovaPulse."
            ),
            HelpItem(
                "Widgets & Pill",
                "8. Where Did Widgets & Style Move?",
                "Open the Left Sidebar Slider (top-left menu button) and tap 'Widgets & Style Studio'. From there you can pin any of the 10 3D cyber-HUD widgets, change neon themes, customize your Royal Signature, and configure Floating Pill settings."
            ),
            HelpItem(
                "Widgets & Pill",
                "9. Floating Pill & Anti-Kill Battery Setup",
                "Tap 'Start Overlay' on the Home tab to launch the floating clock, study tracker & music pill. In Settings, enable 'Anti-Kill Battery Mode' (Unrestricted) so HiOS/MIUI/HyperOS never stops your pill or widgets in the background."
            ),
            HelpItem(
                "Alerts & Update",
                "10. Bell Inbox, Colorful Tag Alerts & 24H Exam Countdown",
                "Tap the Bell icon on the top bar to view Admin announcements with category filters (Important, Update, Notice, Exam). Within 24 hours of any scheduled exam on the Date-Sheet, a pinned live countdown alert starts automatically."
            ),
            HelpItem(
                "Alerts & Update",
                "11. Seamless In-App Updates & Fixing Install Prompts",
                "NovaPulse checks for new releases automatically (or tap 'Check for Update' in Sidebar/Settings). On first in-app update, enable 'Allow from this source' when Android asks. If an older version ever hits an installer error, tap 'Browser' inside the updater to grab the APK cleanly."
            )
        )

        val chipScroll = HorizontalScrollView(activity).apply {
            isHorizontalScrollBarEnabled = false
            overScrollMode = View.OVER_SCROLL_NEVER
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(12) }
        }
        val chipRow = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        chipScroll.addView(chipRow)
        inner.addView(chipScroll)

        val listBox = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(6) }
        }
        inner.addView(listBox)

        lateinit var renderHelp: () -> Unit
        fun renderHelpChips() {
            chipRow.removeAllViews()
            for (c in categories) {
                val active = c == selectedCat
                val tv = TextView(activity).apply {
                    text = c
                    textSize = 11f
                    setTypeface(null, Typeface.BOLD)
                    setTextColor(if (active) Color.parseColor("#030917") else Color.parseColor("#CBD5E1"))
                    background = GradientDrawable().apply {
                        cornerRadius = dp(16).toFloat()
                        if (active) setColor(Color.parseColor("#38BDF8"))
                        else {
                            setColor(Color.parseColor("#CC08152C"))
                            setStroke(dp(1), Color.parseColor("#4438BDF8"))
                        }
                    }
                    setPadding(dp(12), dp(7), dp(12), dp(7))
                    layoutParams = LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT
                    ).apply { marginEnd = dp(7) }
                    setOnClickListener {
                        selectedCat = c
                        renderHelpChips()
                        renderHelp()
                    }
                }
                chipRow.addView(tv)
            }
        }

        renderHelp = {
            listBox.removeAllViews()
            val items = allTopics.filter { selectedCat == "All" || it.cat == selectedCat }
            for ((idxItem, item) in items.withIndex()) {
                val card = LinearLayout(activity).apply {
                    orientation = LinearLayout.VERTICAL
                    background = GradientDrawable(
                        GradientDrawable.Orientation.TL_BR,
                        intArrayOf(Color.parseColor("#DD0B1E3D"), Color.parseColor("#DD050E20"))
                    ).apply {
                        cornerRadius = dp(16).toFloat()
                        setStroke(dp(1), Color.parseColor("#5538BDF8"))
                    }
                    setPadding(dp(14), dp(13), dp(14), dp(13))
                    layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT
                    ).apply { topMargin = dp(9) }
                }
                val tvTag = TextView(activity).apply {
                    text = item.cat.uppercase(Locale.ENGLISH)
                    setTextColor(Color.parseColor("#7DD3FC"))
                    textSize = 9f
                    setTypeface(null, Typeface.BOLD)
                    letterSpacing = 0.12f
                }
                val tvA = TextView(activity).apply {
                    text = item.a
                    setTextColor(Color.parseColor("#CBD5E1"))
                    textSize = 12.5f
                    setLineSpacing(dp(2).toFloat(), 1.1f)
                    setPadding(0, dp(7), 0, 0)
                    visibility = if (idxItem < 2) View.VISIBLE else View.GONE
                }
                val tvQ = TextView(activity).apply {
                    text = item.q
                    setTextColor(Color.WHITE)
                    textSize = 14f
                    setTypeface(null, Typeface.BOLD)
                    setPadding(0, dp(2), 0, 0)
                }
                card.setOnClickListener {
                    tvA.visibility = if (tvA.visibility == View.VISIBLE) View.GONE else View.VISIBLE
                }
                card.addView(tvTag)
                card.addView(tvQ)
                card.addView(tvA)
                listBox.addView(card)
            }
        }
        renderHelpChips()
        renderHelp()

        scroll.addView(inner)
        overlay.addView(scroll)

        val idx = rootFrame.indexOfChild(insertBefore).coerceAtLeast(0)
        rootFrame.addView(overlay, idx)
        return overlay
    }

    /**
     * Brand-New Full-Screen Glassmorphism Terms & Privacy Overlay (Replaces plain AlertDialog!)
     */
    fun buildTermsOverlay(
        activity: Activity,
        rootFrame: FrameLayout,
        insertBefore: View,
        makeBackBtn: (() -> Unit) -> View,
        onAcceptMandatory: () -> Unit,
        onExitMandatory: () -> Unit,
        onClose: () -> Unit
    ): Pair<FrameLayout, (Boolean) -> Unit> {
        val density = activity.resources.displayMetrics.density
        fun dp(v: Int): Int = (v * density).toInt()

        val overlay = FrameLayout(activity).apply {
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
            setBackgroundColor(Color.parseColor("#FF030917"))
            visibility = View.GONE
            isClickable = true
            isFocusable = true
        }

        val scroll = ScrollView(activity).apply {
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
            isVerticalScrollBarEnabled = false
            overScrollMode = View.OVER_SCROLL_NEVER
        }

        val inner = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
            setPadding(dp(14), dp(22), dp(14), dp(36))
        }

        val topRow = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(48))
        }
        val btnBack = makeBackBtn { onClose() }
        val tvTitle = TextView(activity).apply {
            text = "TERMS & PRIVACY"
            setTextColor(Color.parseColor("#7DD3FC"))
            textSize = 13.5f
            setTypeface(null, Typeface.BOLD)
            letterSpacing = 0.14f
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginEnd = dp(40)
            }
        }
        topRow.addView(btnBack)
        topRow.addView(tvTitle)
        inner.addView(topRow)

        val hero = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                intArrayOf(Color.parseColor("#DD0E254D"), Color.parseColor("#DD050F22"))
            ).apply {
                cornerRadius = dp(20).toFloat()
                setStroke(dp(1), Color.parseColor("#7738BDF8"))
            }
            setPadding(dp(16), dp(14), dp(16), dp(14))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(8) }
        }
        hero.addView(ImageView(activity).apply {
            layoutParams = LinearLayout.LayoutParams(dp(44), dp(44)).apply { marginEnd = dp(12) }
            setImageResource(R.drawable.ic_app_logo)
        })
        val hCol = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        hCol.addView(TextView(activity).apply {
            text = "NovaPulse Privacy Commitment"
            setTextColor(Color.WHITE)
            textSize = 16f
            setTypeface(null, Typeface.BOLD)
        })
        hCol.addView(TextView(activity).apply {
            text = "Transparent, student-first & zero hidden tracking."
            setTextColor(Color.parseColor("#94A3B8"))
            textSize = 11.5f
        })
        hero.addView(hCol)
        inner.addView(hero)

        val sections = listOf(
            "1. Purpose & Student Scope" to
                "NovaPulse is a personal productivity companion built for UP Board & college students — uniting PYQ 1-tap solutions, HD PDF reading, 3D glass widgets, floating focus tools, exam countdowns, and music rooms.",
            "2. Local-First Data Privacy" to
                "Your PDF files, reading timers, study app usage stats, liked songs, and quick notes stay strictly on your own device. We NEVER upload your private documents, screen content, or personal phone storage to any external server.",
            "3. Cloud Sync & Google Sign-In" to
                "Google Sign-In is used only to identify your profile in Music Rooms and keep your Exam Date-Sheet, PYQ papers, and Bell Notifications synced in real time via Firebase.",
            "4. Why Permissions Are Requested" to
                "• Display Over Apps: Renders the optional floating pill & night shield.\n• Usage Access: Calculates your daily study goal locally.\n• Storage / Audio: Lists your device PDFs & local songs.\n• Location & Notifications: Powers live weather and 24-hour exam alerts.",
            "5. Open Audio & Content Fair Use" to
                "Online music streaming, live radio, and educational PYQ sheets are provided strictly for personal non-commercial study and entertainment use. © 2026 Mohammad Arshad (@Dark_eio)."
        )

        for ((head, desc) in sections) {
            val card = LinearLayout(activity).apply {
                orientation = LinearLayout.VERTICAL
                background = GradientDrawable(
                    GradientDrawable.Orientation.TL_BR,
                    intArrayOf(Color.parseColor("#CC0A1C3A"), Color.parseColor("#CC050E20"))
                ).apply {
                    cornerRadius = dp(16).toFloat()
                    setStroke(dp(1), Color.parseColor("#4438BDF8"))
                }
                setPadding(dp(14), dp(13), dp(14), dp(13))
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { topMargin = dp(9) }
            }
            card.addView(TextView(activity).apply {
                text = head
                setTextColor(Color.parseColor("#7DD3FC"))
                textSize = 13.5f
                setTypeface(null, Typeface.BOLD)
            })
            card.addView(TextView(activity).apply {
                text = desc
                setTextColor(Color.parseColor("#CBD5E1"))
                textSize = 12.2f
                setLineSpacing(dp(2).toFloat(), 1.1f)
                setPadding(0, dp(5), 0, 0)
            })
            inner.addView(card)
        }

        val mandatoryRow = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            visibility = View.GONE
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(16) }
        }
        val btnExit = TextView(activity).apply {
            text = "Exit"
            setTextColor(Color.parseColor("#FCA5A5"))
            textSize = 13f
            setTypeface(null, Typeface.BOLD)
            gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                cornerRadius = dp(16).toFloat()
                setColor(Color.parseColor("#3B1219"))
                setStroke(dp(1), Color.parseColor("#77F87171"))
            }
            setPadding(dp(12), dp(12), dp(12), dp(12))
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 0.7f).apply { marginEnd = dp(8) }
            setOnClickListener { onExitMandatory() }
        }
        val btnAccept = TextView(activity).apply {
            text = "Accept & Continue"
            setTextColor(Color.WHITE)
            textSize = 13.5f
            setTypeface(null, Typeface.BOLD)
            gravity = Gravity.CENTER
            background = GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT,
                intArrayOf(Color.parseColor("#38BDF8"), Color.parseColor("#2563EB"))
            ).apply { cornerRadius = dp(16).toFloat() }
            setPadding(dp(12), dp(12), dp(12), dp(12))
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.4f)
            setOnClickListener { onAcceptMandatory() }
        }
        mandatoryRow.addView(btnExit)
        mandatoryRow.addView(btnAccept)
        inner.addView(mandatoryRow)

        scroll.addView(inner)
        overlay.addView(scroll)

        val idx = rootFrame.indexOfChild(insertBefore).coerceAtLeast(0)
        rootFrame.addView(overlay, idx)

        val configureMandatory: (Boolean) -> Unit = { mandatory ->
            btnBack.visibility = if (mandatory) View.INVISIBLE else View.VISIBLE
            mandatoryRow.visibility = if (mandatory) View.VISIBLE else View.GONE
        }
        return Pair(overlay, configureMandatory)
    }

    /**
     * Brand-New Full-Screen Glassmorphism About NovaPulse Overlay (Replaces plain AlertDialog!)
     */
    fun buildAboutOverlay(
        activity: Activity,
        rootFrame: FrameLayout,
        insertBefore: View,
        makeBackBtn: (() -> Unit) -> View,
        onEditProfile: () -> Unit,
        onCheckUpdate: () -> Unit,
        onClose: () -> Unit
    ): FrameLayout {
        val density = activity.resources.displayMetrics.density
        fun dp(v: Int): Int = (v * density).toInt()

        val overlay = FrameLayout(activity).apply {
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
            setBackgroundColor(Color.parseColor("#FF030917"))
            visibility = View.GONE
            isClickable = true
            isFocusable = true
        }

        val scroll = ScrollView(activity).apply {
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
            isVerticalScrollBarEnabled = false
            overScrollMode = View.OVER_SCROLL_NEVER
        }

        val inner = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
            setPadding(dp(14), dp(22), dp(14), dp(36))
        }

        val topRow = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(48))
        }
        val btnBack = makeBackBtn { onClose() }
        val tvTitle = TextView(activity).apply {
            text = "ABOUT NOVAPULSE"
            setTextColor(Color.parseColor("#FDE047"))
            textSize = 13.5f
            setTypeface(null, Typeface.BOLD)
            letterSpacing = 0.14f
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginEnd = dp(40)
            }
        }
        topRow.addView(btnBack)
        topRow.addView(tvTitle)
        inner.addView(topRow)

        // Hero Brand Card
        val heroCard = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            background = GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                intArrayOf(Color.parseColor("#E6102954"), Color.parseColor("#E6050E22"))
            ).apply {
                cornerRadius = dp(22).toFloat()
                setStroke(dp(1), Color.parseColor("#88FBBF24"))
            }
            setPadding(dp(20), dp(22), dp(20), dp(20))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(8) }
        }
        heroCard.addView(FrameLayout(activity).apply {
            layoutParams = LinearLayout.LayoutParams(dp(74), dp(74))
            background = GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                intArrayOf(Color.parseColor("#38BDF8"), Color.parseColor("#FDE047"))
            ).apply { shape = GradientDrawable.OVAL }
            setPadding(dp(3), dp(3), dp(3), dp(3))
            addView(ImageView(activity).apply {
                layoutParams = FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT,
                    FrameLayout.LayoutParams.MATCH_PARENT
                )
                setImageResource(R.drawable.ic_app_logo)
            })
        })
        heroCard.addView(TextView(activity).apply {
            text = "NovaPulse Studio"
            setTextColor(Color.WHITE)
            textSize = 22f
            setTypeface(null, Typeface.BOLD)
            setPadding(0, dp(12), 0, dp(3))
        })
        heroCard.addView(TextView(activity).apply {
            text = "Version ${getInstalledVersionName(activity)} • Ultra Smooth Edition"
            setTextColor(Color.parseColor("#030917"))
            textSize = 11f
            setTypeface(null, Typeface.BOLD)
            background = GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT,
                intArrayOf(Color.parseColor("#38BDF8"), Color.parseColor("#FDE047"))
            ).apply { cornerRadius = dp(14).toFloat() }
            setPadding(dp(12), dp(4), dp(12), dp(4))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(4) }
        })
        heroCard.addView(TextView(activity).apply {
            text = "Crafted with passion by Mohammad Arshad (@Dark_eio)\nLakhimpur Kheri, Uttar Pradesh, India"
            setTextColor(Color.parseColor("#CBD5E1"))
            textSize = 12f
            gravity = Gravity.CENTER
            setLineSpacing(dp(2).toFloat(), 1.1f)
            setPadding(0, dp(12), 0, 0)
        })
        inner.addView(heroCard)

        // Feature Highlights Grid Cards
        val highlights = listOf(
            "PYQ Bank & Important" to "Clean question sheets with 1-tap hidden solutions, Hindi Vidhayein, grammar rules & on-device PDF export.",
            "NovaMusic Pro Studio" to "Personalized Endless Feed, smart Vibe Mix, Studio Sound FX (Bass+/Vocal/Lo-Fi), Sleep Timer & synced Music Rooms.",
            "HD Vector PDF Reader" to "Auto-loads every study PDF on your phone with 5x crisp vector zoom, night mode & per-PDF study timers.",
            "10 Cyber-HUD Widgets" to "3D glass clocks, weather, exam countdown rings, floating pill & 24-hour pinned exam alerts."
        )
        for ((hTitle, hDesc) in highlights) {
            val fCard = LinearLayout(activity).apply {
                orientation = LinearLayout.VERTICAL
                background = GradientDrawable(
                    GradientDrawable.Orientation.TL_BR,
                    intArrayOf(Color.parseColor("#CC0A1C3A"), Color.parseColor("#CC050E20"))
                ).apply {
                    cornerRadius = dp(16).toFloat()
                    setStroke(dp(1), Color.parseColor("#4438BDF8"))
                }
                setPadding(dp(14), dp(12), dp(14), dp(12))
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { topMargin = dp(9) }
            }
            fCard.addView(TextView(activity).apply {
                text = hTitle
                setTextColor(Color.parseColor("#7DD3FC"))
                textSize = 13.5f
                setTypeface(null, Typeface.BOLD)
            })
            fCard.addView(TextView(activity).apply {
                text = hDesc
                setTextColor(Color.parseColor("#CBD5E1"))
                textSize = 12f
                setPadding(0, dp(4), 0, 0)
            })
            inner.addView(fCard)
        }

        // Bottom Action Pills: [ Edit Profile ]  [ Check for Update ]
        val actRow = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(14) }
        }
        val btnEdit = TextView(activity).apply {
            text = "Edit Profile"
            setTextColor(Color.WHITE)
            textSize = 12.5f
            setTypeface(null, Typeface.BOLD)
            gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                cornerRadius = dp(14).toFloat()
                setColor(Color.parseColor("#CC0A1F3F"))
                setStroke(dp(1), Color.parseColor("#6638BDF8"))
            }
            setPadding(dp(12), dp(12), dp(12), dp(12))
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp(8) }
            setOnClickListener {
                onClose()
                onEditProfile()
            }
        }
        val btnUpd = TextView(activity).apply {
            text = "Check for Update"
            setTextColor(Color.parseColor("#030917"))
            textSize = 12.5f
            setTypeface(null, Typeface.BOLD)
            gravity = Gravity.CENTER
            background = GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT,
                intArrayOf(Color.parseColor("#FDE047"), Color.parseColor("#F59E0B"))
            ).apply { cornerRadius = dp(14).toFloat() }
            setPadding(dp(12), dp(12), dp(12), dp(12))
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            setOnClickListener { onCheckUpdate() }
        }
        actRow.addView(btnEdit)
        actRow.addView(btnUpd)
        inner.addView(actRow)

        scroll.addView(inner)
        overlay.addView(scroll)

        val idx = rootFrame.indexOfChild(insertBefore).coerceAtLeast(0)
        rootFrame.addView(overlay, idx)
        return overlay
    }

    // ================= HYBRID BACKUP & RESTORE STUDIO (GOOGLE DRIVE appDataFolder + ENCRYPTED LOCAL VAULT) =================

    private const val DRIVE_APPDATA_SCOPE = "https://www.googleapis.com/auth/drive.appdata"
    private const val BACKUP_PREFS = "novapulse_hybrid_backup_v1"
    private const val AUTO_FREQ_DAILY = "DAILY"
    private const val AUTO_FREQ_3DAYS = "3DAYS"
    private const val AUTO_FREQ_WEEKLY = "WEEKLY"
    private const val AUTO_FREQ_OFF = "OFF"

    @Volatile private var lastAutoBackupCheckMs: Long = 0L
    private val autoBackupInFlight = java.util.concurrent.atomic.AtomicBoolean(false)

    private fun backupPrefs(ctx: Context) =
        ctx.applicationContext.getSharedPreferences(BACKUP_PREFS, Context.MODE_PRIVATE)

    fun isHybridBackupEnabled(ctx: Context): Boolean =
        backupPrefs(ctx).getBoolean("backup_enabled_v1", false)

    fun setHybridBackupEnabled(ctx: Context, enabled: Boolean) {
        backupPrefs(ctx).edit().putBoolean("backup_enabled_v1", enabled).apply()
        if (enabled) maybeRunSmartAutoBackupAsync(ctx)
    }

    fun getAutoBackupFrequency(ctx: Context): String =
        backupPrefs(ctx).getString("auto_backup_freq_v1", AUTO_FREQ_DAILY) ?: AUTO_FREQ_DAILY

    fun setAutoBackupFrequency(ctx: Context, freq: String) {
        val clean = when (freq) {
            AUTO_FREQ_DAILY, AUTO_FREQ_3DAYS, AUTO_FREQ_WEEKLY, AUTO_FREQ_OFF -> freq
            else -> AUTO_FREQ_DAILY
        }
        backupPrefs(ctx).edit().putString("auto_backup_freq_v1", clean).apply()
    }

    fun isAutoBackupWifiOnly(ctx: Context): Boolean =
        backupPrefs(ctx).getBoolean("auto_backup_wifi_only_v1", false)

    fun setAutoBackupWifiOnly(ctx: Context, wifiOnly: Boolean) {
        backupPrefs(ctx).edit().putBoolean("auto_backup_wifi_only_v1", wifiOnly).apply()
    }

    private fun autoBackupIntervalMs(freq: String): Long = when (freq) {
        AUTO_FREQ_DAILY -> 24L * 3_600_000L
        AUTO_FREQ_3DAYS -> 72L * 3_600_000L
        AUTO_FREQ_WEEKLY -> 7L * 24L * 3_600_000L
        else -> Long.MAX_VALUE
    }

    private fun autoBackupFreqLabel(freq: String): String = when (freq) {
        AUTO_FREQ_DAILY -> "Auto Daily"
        AUTO_FREQ_3DAYS -> "Auto 3 Days"
        AUTO_FREQ_WEEKLY -> "Auto Weekly"
        else -> "Manual"
    }

    fun isNetworkReadyForBackup(ctx: Context, wifiOnly: Boolean): Boolean {
        return try {
            val cm = ctx.applicationContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? android.net.ConnectivityManager
                ?: return false
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                val net = cm.activeNetwork ?: return false
                val caps = cm.getNetworkCapabilities(net) ?: return false
                val hasInternet = caps.hasCapability(android.net.NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
                    caps.hasCapability(android.net.NetworkCapabilities.NET_CAPABILITY_VALIDATED)
                if (!hasInternet) return false
                if (wifiOnly) caps.hasTransport(android.net.NetworkCapabilities.TRANSPORT_WIFI) else true
            } else {
                @Suppress("DEPRECATION")
                val info = cm.activeNetworkInfo ?: return false
                @Suppress("DEPRECATION")
                if (!info.isConnected) return false
                @Suppress("DEPRECATION")
                if (wifiOnly) info.type == android.net.ConnectivityManager.TYPE_WIFI else true
            }
        } catch (_: Throwable) {
            false
        }
    }

    /**
     * Network-Aware Smart Auto-Backup:
     * - Runs silently off the UI thread ONLY when Backup is ON, due interval has elapsed, AND internet is actually available!
     * - If offline (or Wi-Fi-only enabled while on mobile data), skips cleanly with zero battery/CPU drain until next online check.
     */
    fun maybeRunSmartAutoBackupAsync(ctx: Context) {
        val app = ctx.applicationContext
        val now = System.currentTimeMillis()
        if (now - lastAutoBackupCheckMs < 10L * 60_000L) return
        val sp = backupPrefs(app)
        if (!sp.getBoolean("backup_enabled_v1", false)) return
        val freq = getAutoBackupFrequency(app)
        if (freq == AUTO_FREQ_OFF) return
        val interval = autoBackupIntervalMs(freq)
        val lastMs = sp.getLong("last_backup_ms", 0L)
        if (lastMs > 0L && (now - lastMs) < interval) return
        val wifiOnly = isAutoBackupWifiOnly(app)
        if (!isNetworkReadyForBackup(app, wifiOnly)) return
        if (!autoBackupInFlight.compareAndSet(false, true)) return
        lastAutoBackupCheckMs = now

        runHybridBackupNowAsync(
            ctx = app,
            incChats = sp.getBoolean("backup_inc_chats", true),
            incMedia = sp.getBoolean("backup_inc_media", false),
            incStickers = sp.getBoolean("backup_inc_stickers", true),
            incPlaylists = sp.getBoolean("backup_inc_playlists", true),
            incLikedSongs = sp.getBoolean("backup_inc_liked", true),
            onProgress = {},
            onDone = { _, _ -> autoBackupInFlight.set(false) }
        )
    }

    fun getHybridBackupStatusSummary(ctx: Context): String {
        val sp = backupPrefs(ctx)
        if (!sp.getBoolean("backup_enabled_v1", false)) {
            return "Backup is off • Tap to set up"
        }
        val freqTag = autoBackupFreqLabel(getAutoBackupFrequency(ctx))
        val lastMs = sp.getLong("last_backup_ms", 0L)
        return if (lastMs > 0L) {
            val dt = SimpleDateFormat("d MMM, h:mm a", Locale.ENGLISH).format(Date(lastMs))
            "$freqTag • Synced $dt"
        } else {
            "$freqTag • Ready for first backup"
        }
    }

    private fun resolveBackupAccountId(ctx: Context): String {
        val u = getCurrentUser()
        val raw = u?.uid?.takeIf { it.isNotBlank() }
            ?: u?.email?.lowercase(Locale.ENGLISH)?.takeIf { it.isNotBlank() }
            ?: try { NovaFriendZone.resolveMyUid(ctx) } catch (_: Throwable) { "local_user" }
        return raw.replace(Regex("[^A-Za-z0-9_-]"), "_").take(42).ifBlank { "local_user" }
    }

    private fun deriveBackupAesKey(accountId: String): SecretKeySpec {
        val digest = MessageDigest.getInstance("SHA-256")
            .digest("NovaPulseHybridVault_v1|$accountId".toByteArray(Charsets.UTF_8))
        return SecretKeySpec(digest, "AES")
    }

    private fun encryptVaultBytes(plain: ByteArray, accountId: String): ByteArray {
        val iv = ByteArray(12).also { SecureRandom().nextBytes(it) }
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, deriveBackupAesKey(accountId), GCMParameterSpec(128, iv))
        val enc = cipher.doFinal(plain)
        return ByteArrayOutputStream(8 + iv.size + enc.size).apply {
            write("NPV1".toByteArray(Charsets.US_ASCII))
            write(iv)
            write(enc)
        }.toByteArray()
    }

    private fun decryptVaultBytes(blob: ByteArray, accountId: String): ByteArray? {
        if (blob.size < 32) return null
        if (blob[0] != 'N'.code.toByte() || blob[1] != 'P'.code.toByte() || blob[2] != 'V'.code.toByte() || blob[3] != '1'.code.toByte()) {
            return null
        }
        return try {
            val iv = blob.copyOfRange(4, 16)
            val body = blob.copyOfRange(16, blob.size)
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, deriveBackupAesKey(accountId), GCMParameterSpec(128, iv))
            cipher.doFinal(body)
        } catch (_: Throwable) {
            null
        }
    }

    private fun acquireDriveAppDataTokenSync(ctx: Context): String? {
        return try {
            val acct = GoogleSignIn.getLastSignedInAccount(ctx) ?: return null
            val androidAcct = acct.account ?: return null
            val utilCls = Class.forName("com.google.android.gms.auth.GoogleAuthUtil")
            val m = utilCls.getMethod("getToken", Context::class.java, android.accounts.Account::class.java, String::class.java)
            (m.invoke(null, ctx.applicationContext, androidAcct, "oauth2:$DRIVE_APPDATA_SCOPE") as? String)?.takeIf { it.isNotBlank() }
        } catch (_: Throwable) {
            null
        }
    }

    private fun findDriveBackupFileIdSync(token: String, fileName: String): String? {
        var conn: HttpURLConnection? = null
        return try {
            val q = java.net.URLEncoder.encode("name='$fileName' and trashed=false", "UTF-8")
            val url = "https://www.googleapis.com/drive/v3/files?spaces=appDataFolder&fields=files(id,name,modifiedTime)&q=$q"
            conn = (URL(url).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 9000
                readTimeout = 12000
                setRequestProperty("Authorization", "Bearer $token")
            }
            if (conn.responseCode !in 200..299) return null
            val body = conn.inputStream.bufferedReader().use { it.readText() }
            val files = JSONObject(body).optJSONArray("files") ?: return null
            if (files.length() > 0) files.optJSONObject(0)?.optString("id", "")?.takeIf { it.isNotBlank() } else null
        } catch (_: Throwable) {
            null
        } finally {
            try { conn?.disconnect() } catch (_: Throwable) {}
        }
    }

    private fun uploadVaultToDriveAppDataSync(token: String, fileName: String, data: ByteArray): Boolean {
        var conn: HttpURLConnection? = null
        return try {
            val existingId = findDriveBackupFileIdSync(token, fileName)
            val boundary = "novapulse_vault_${System.currentTimeMillis()}"
            val metaJson = if (existingId != null) {
                JSONObject().put("name", fileName).toString()
            } else {
                JSONObject().put("name", fileName).put("parents", JSONArray().put("appDataFolder")).toString()
            }
            val endpoint = if (existingId != null) {
                "https://www.googleapis.com/upload/drive/v3/files/$existingId?uploadType=multipart"
            } else {
                "https://www.googleapis.com/upload/drive/v3/files?uploadType=multipart"
            }
            conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                requestMethod = if (existingId != null) "PATCH" else "POST"
                doOutput = true
                connectTimeout = 12000
                readTimeout = 35000
                setRequestProperty("Authorization", "Bearer $token")
                setRequestProperty("Content-Type", "multipart/related; boundary=$boundary")
            }
            conn.outputStream.use { os ->
                os.write("--$boundary\r\nContent-Type: application/json; charset=UTF-8\r\n\r\n".toByteArray(Charsets.UTF_8))
                os.write(metaJson.toByteArray(Charsets.UTF_8))
                os.write("\r\n--$boundary\r\nContent-Type: application/octet-stream\r\n\r\n".toByteArray(Charsets.UTF_8))
                os.write(data)
                os.write("\r\n--$boundary--\r\n".toByteArray(Charsets.UTF_8))
                os.flush()
            }
            conn.responseCode in 200..299
        } catch (_: Throwable) {
            false
        } finally {
            try { conn?.disconnect() } catch (_: Throwable) {}
        }
    }

    private fun downloadVaultFromDriveAppDataSync(token: String, fileName: String): ByteArray? {
        val fileId = findDriveBackupFileIdSync(token, fileName) ?: return null
        var conn: HttpURLConnection? = null
        return try {
            conn = (URL("https://www.googleapis.com/drive/v3/files/$fileId?alt=media").openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 10000
                readTimeout = 30000
                setRequestProperty("Authorization", "Bearer $token")
            }
            if (conn.responseCode !in 200..299) return null
            conn.inputStream.use { it.readBytes() }
        } catch (_: Throwable) {
            null
        } finally {
            try { conn?.disconnect() } catch (_: Throwable) {}
        }
    }

    private fun saveVaultToLocalDocumentsSync(ctx: Context, fileName: String, data: ByteArray): Boolean {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val relPath = "${Environment.DIRECTORY_DOCUMENTS}/NovaPulse/"
                val resolver = ctx.contentResolver
                val collection = MediaStore.Files.getContentUri("external")
                try {
                    resolver.delete(
                        collection,
                        "${MediaStore.MediaColumns.DISPLAY_NAME}=? AND ${MediaStore.MediaColumns.RELATIVE_PATH}=?",
                        arrayOf(fileName, relPath)
                    )
                } catch (_: Throwable) {}
                val cv = ContentValues().apply {
                    put(MediaStore.MediaColumns.DISPLAY_NAME, fileName)
                    put(MediaStore.MediaColumns.MIME_TYPE, "application/octet-stream")
                    put(MediaStore.MediaColumns.RELATIVE_PATH, relPath)
                }
                val uri = resolver.insert(collection, cv)
                if (uri != null) {
                    resolver.openOutputStream(uri, "wt")?.use { it.write(data); it.flush() }
                    return true
                }
            }
            @Suppress("DEPRECATION")
            val pubDir = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOCUMENTS), "NovaPulse")
            if (!pubDir.exists()) pubDir.mkdirs()
            val target = File(pubDir, fileName)
            FileOutputStream(target).use { it.write(data); it.flush() }
            true
        } catch (_: Throwable) {
            try {
                val fallback = File(ctx.filesDir, fileName)
                FileOutputStream(fallback).use { it.write(data); it.flush() }
                true
            } catch (_: Throwable) {
                false
            }
        }
    }

    private fun loadVaultFromLocalDocumentsSync(ctx: Context, fileName: String): ByteArray? {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val collection = MediaStore.Files.getContentUri("external")
                val proj = arrayOf(MediaStore.MediaColumns._ID)
                val sel = "${MediaStore.MediaColumns.DISPLAY_NAME}=?"
                ctx.contentResolver.query(collection, proj, sel, arrayOf(fileName), "${MediaStore.MediaColumns.DATE_MODIFIED} DESC")?.use { c ->
                    if (c.moveToFirst()) {
                        val id = c.getLong(0)
                        val uri = android.content.ContentUris.withAppendedId(collection, id)
                        ctx.contentResolver.openInputStream(uri)?.use { return it.readBytes() }
                    }
                }
            }
            @Suppress("DEPRECATION")
            val pubFile = File(File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOCUMENTS), "NovaPulse"), fileName)
            if (pubFile.exists() && pubFile.length() > 32L) return pubFile.readBytes()
            val privFile = File(ctx.filesDir, fileName)
            if (privFile.exists() && privFile.length() > 32L) return privFile.readBytes()
        } catch (_: Throwable) {}
        return null
    }

    private fun exportSharedPrefsToJson(ctx: Context, prefName: String, keyFilter: ((String) -> Boolean)? = null): JSONObject {
        val out = JSONObject()
        try {
            val all = ctx.applicationContext.getSharedPreferences(prefName, Context.MODE_PRIVATE).all
            for ((k, v) in all) {
                if (keyFilter != null && !keyFilter(k)) continue
                when (v) {
                    is Boolean -> out.put(k, JSONObject().put("t", "B").put("v", v))
                    is Int -> out.put(k, JSONObject().put("t", "I").put("v", v))
                    is Long -> out.put(k, JSONObject().put("t", "L").put("v", v))
                    is Float -> out.put(k, JSONObject().put("t", "F").put("v", v.toDouble()))
                    is String -> out.put(k, JSONObject().put("t", "S").put("v", v))
                    is Set<*> -> {
                        val arr = JSONArray()
                        v.forEach { if (it is String) arr.put(it) }
                        out.put(k, JSONObject().put("t", "SS").put("v", arr))
                    }
                }
            }
        } catch (_: Throwable) {}
        return out
    }

    private fun importSharedPrefsFromJson(ctx: Context, prefName: String, obj: JSONObject) {
        try {
            val ed = ctx.applicationContext.getSharedPreferences(prefName, Context.MODE_PRIVATE).edit()
            val it = obj.keys()
            while (it.hasNext()) {
                val k = it.next()
                val entry = obj.optJSONObject(k) ?: continue
                when (entry.optString("t")) {
                    "B" -> ed.putBoolean(k, entry.optBoolean("v"))
                    "I" -> ed.putInt(k, entry.optInt("v"))
                    "L" -> ed.putLong(k, entry.optLong("v"))
                    "F" -> ed.putFloat(k, entry.optDouble("v").toFloat())
                    "S" -> ed.putString(k, entry.optString("v"))
                    "SS" -> {
                        val arr = entry.optJSONArray("v")
                        val set = HashSet<String>()
                        if (arr != null) for (i in 0 until arr.length()) set.add(arr.optString(i))
                        ed.putStringSet(k, set)
                    }
                }
            }
            ed.apply()
        } catch (_: Throwable) {}
    }

    fun runHybridBackupNowAsync(
        ctx: Context,
        incChats: Boolean,
        incMedia: Boolean,
        incStickers: Boolean,
        incPlaylists: Boolean,
        incLikedSongs: Boolean,
        onProgress: (String) -> Unit,
        onDone: (Boolean, String) -> Unit
    ) {
        val app = ctx.applicationContext
        bgExecutor.execute {
            try {
                val accId = resolveBackupAccountId(app)
                val fileName = "NovaPulse_Vault_${accId}.npv"
                mainHandler.post { onProgress("Packing important settings & data...") }

                val baos = ByteArrayOutputStream()
                var totalChats = 0
                var totalMedia = 0
                var totalStickers = 0

                ZipOutputStream(baos).use { zos ->
                    // 1. ALWAYS include Important Settings (Mandatory & Locked ON!)
                    val settingsBundle = JSONObject().apply {
                        put("version", 1)
                        put("ts", System.currentTimeMillis())
                        put("accountId", accId)
                        put("pref_music_filter", exportSharedPrefsToJson(app, "novapulse_music_filter_v1"))
                        put("pref_taste", exportSharedPrefsToJson(app, "novapulse_spotify_taste_v1"))
                        put("pref_chat_settings", exportSharedPrefsToJson(app, "novapulse_friends_prefs_v1"))
                        put("pref_e2ee_keys", exportSharedPrefsToJson(app, "novapulse_e2ee_keys_v1"))
                        put("pref_main_settings", exportSharedPrefsToJson(app, "StudyPulsePrefs") { k ->
                            !k.contains("recent_tracks") && !k.contains("liked_tracks")
                        })
                    }
                    zos.putNextEntry(ZipEntry("settings.json"))
                    zos.write(settingsBundle.toString().toByteArray(Charsets.UTF_8))
                    zos.closeEntry()

                    // 2. Playlists
                    if (incPlaylists) {
                        val plObj = exportSharedPrefsToJson(app, "novapulse_user_playlists_v1")
                        zos.putNextEntry(ZipEntry("playlists.json"))
                        zos.write(plObj.toString().toByteArray(Charsets.UTF_8))
                        zos.closeEntry()
                    }

                    // 3. Liked & Saved Songs
                    if (incLikedSongs) {
                        val likedObj = exportSharedPrefsToJson(app, "StudyPulsePrefs") { k ->
                            k.contains("liked", ignoreCase = true) || k.contains("recent", ignoreCase = true)
                        }
                        zos.putNextEntry(ZipEntry("liked_songs.json"))
                        zos.write(likedObj.toString().toByteArray(Charsets.UTF_8))
                        zos.closeEntry()
                    }

                    // 4. Text Chats (with lightweight icon metadata when media is excluded)
                    if (incChats) {
                        val chatsDir = File(app.filesDir, "nova_chats_db_v2")
                        if (chatsDir.exists()) {
                            val chatFiles = chatsDir.listFiles()?.filter { it.isFile && it.name.endsWith(".json") }.orEmpty()
                            for (cf in chatFiles) {
                                try {
                                    val raw = cf.readText(Charsets.UTF_8)
                                    val contentBytes = if (incMedia) {
                                        raw.toByteArray(Charsets.UTF_8)
                                    } else {
                                        // Strip local binary paths while keeping mediaType icon tags clean!
                                        val arr = JSONArray(raw)
                                        for (i in 0 until arr.length()) {
                                            val o = arr.optJSONObject(i) ?: continue
                                            if (o.optString("mediaType").isNotBlank()) {
                                                o.put("mediaLocalPath", "")
                                            }
                                        }
                                        arr.toString().toByteArray(Charsets.UTF_8)
                                    }
                                    zos.putNextEntry(ZipEntry("chats/${cf.name}"))
                                    zos.write(contentBytes)
                                    zos.closeEntry()
                                    totalChats++
                                } catch (_: Throwable) {}
                            }
                        }
                    }

                    // 5. Chat Photos & Videos (bounded to 18 MB so Drive & Local backup stay snappy!)
                    if (incMedia) {
                        mainHandler.post { onProgress("Bundling chat photos & videos...") }
                        val mediaDir = File(app.filesDir, "nova_chat_media_v1")
                        if (mediaDir.exists()) {
                            var mediaBytes = 0L
                            val maxMediaTotal = 18L * 1024L * 1024L
                            val filesSorted = mediaDir.listFiles()?.filter { it.isFile && it.length() in 200L..(6L * 1024L * 1024L) }
                                ?.sortedByDescending { it.lastModified() }.orEmpty()
                            for (mf in filesSorted) {
                                if (mediaBytes + mf.length() > maxMediaTotal) break
                                try {
                                    zos.putNextEntry(ZipEntry("media/${mf.name}"))
                                    FileInputStream(mf).use { it.copyTo(zos, 32 * 1024) }
                                    zos.closeEntry()
                                    mediaBytes += mf.length()
                                    totalMedia++
                                } catch (_: Throwable) {}
                            }
                        }
                    }

                    // 6. Stickers & Packs
                    if (incStickers) {
                        mainHandler.post { onProgress("Bundling custom stickers & packs...") }
                        val stkDirs = listOf("nova_custom_stickers_v1", "nova_sticker_packs_v1")
                        var stkBytes = 0L
                        val maxStkTotal = 12L * 1024L * 1024L
                        for (dn in stkDirs) {
                            val dir = File(app.filesDir, dn)
                            if (!dir.exists()) continue
                            for (sf in dir.listFiles()?.filter { it.isFile }.orEmpty()) {
                                if (stkBytes + sf.length() > maxStkTotal) break
                                try {
                                    zos.putNextEntry(ZipEntry("stickers/$dn/${sf.name}"))
                                    FileInputStream(sf).use { it.copyTo(zos, 32 * 1024) }
                                    zos.closeEntry()
                                    stkBytes += sf.length()
                                    totalStickers++
                                } catch (_: Throwable) {}
                            }
                        }
                    }
                }

                mainHandler.post { onProgress("Encrypting AES-256 vault...") }
                val encrypted = encryptVaultBytes(baos.toByteArray(), accId)
                val sizeKb = (encrypted.size / 1024).coerceAtLeast(1)

                mainHandler.post { onProgress("Saving to Local Vault (Documents/NovaPulse)...") }
                val localOk = saveVaultToLocalDocumentsSync(app, fileName, encrypted)

                var driveOk = false
                if (isNetworkReadyForBackup(app, wifiOnly = false)) {
                    val token = acquireDriveAppDataTokenSync(app)
                    if (!token.isNullOrBlank()) {
                        mainHandler.post { onProgress("Uploading to Google Drive (Hidden AppData)...") }
                        driveOk = uploadVaultToDriveAppDataSync(token, fileName, encrypted)
                    }
                }

                val destLabel = when {
                    driveOk && localOk -> "Drive + Local Vault"
                    driveOk -> "Google Drive"
                    localOk -> "Local Vault"
                    else -> ""
                }
                if (destLabel.isNotBlank()) {
                    backupPrefs(app).edit()
                        .putLong("last_backup_ms", System.currentTimeMillis())
                        .putString("last_backup_dest", destLabel)
                        .putInt("last_backup_kb", sizeKb)
                        .apply()
                    val summary = "Backup complete ($sizeKb KB) -> $destLabel!\nChats: $totalChats • Media: $totalMedia • Stickers: $totalStickers"
                    mainHandler.post { onDone(true, summary) }
                } else {
                    mainHandler.post { onDone(false, "Backup failed — check storage or Google sign-in.") }
                }
            } catch (t: Throwable) {
                mainHandler.post { onDone(false, "Backup error: ${t.message}") }
            }
        }
    }

    fun runHybridRestoreNowAsync(
        ctx: Context,
        onProgress: (String) -> Unit,
        onDone: (Boolean, String) -> Unit
    ) {
        val app = ctx.applicationContext
        bgExecutor.execute {
            try {
                val accId = resolveBackupAccountId(app)
                val fileName = "NovaPulse_Vault_${accId}.npv"
                var sourceLabel = ""
                var encrypted: ByteArray? = null

                val token = acquireDriveAppDataTokenSync(app)
                if (!token.isNullOrBlank()) {
                    mainHandler.post { onProgress("Checking Google Drive AppData...") }
                    encrypted = downloadVaultFromDriveAppDataSync(token, fileName)
                    if (encrypted != null) sourceLabel = "Google Drive"
                }
                if (encrypted == null) {
                    mainHandler.post { onProgress("Checking Local Vault (Documents/NovaPulse)...") }
                    encrypted = loadVaultFromLocalDocumentsSync(app, fileName)
                    if (encrypted != null) sourceLabel = "Local Vault"
                }
                if (encrypted == null) {
                    mainHandler.post { onDone(false, "No backup found on Google Drive or Local Vault for this account.") }
                    return@execute
                }

                mainHandler.post { onProgress("Decrypting & restoring from $sourceLabel...") }
                val plainZip = decryptVaultBytes(encrypted, accId)
                if (plainZip == null) {
                    mainHandler.post { onDone(false, "Backup file could not be decrypted (wrong account or corrupted).") }
                    return@execute
                }

                var restoredChats = 0
                var restoredFiles = 0
                ZipInputStream(ByteArrayInputStream(plainZip)).use { zis ->
                    while (true) {
                        val entry = zis.nextEntry ?: break
                        val name = entry.name
                        if (name.contains("..")) continue
                        when {
                            name == "settings.json" -> {
                                val obj = JSONObject(zis.readBytes().toString(Charsets.UTF_8))
                                obj.optJSONObject("pref_music_filter")?.let { importSharedPrefsFromJson(app, "novapulse_music_filter_v1", it) }
                                obj.optJSONObject("pref_taste")?.let { importSharedPrefsFromJson(app, "novapulse_spotify_taste_v1", it) }
                                obj.optJSONObject("pref_chat_settings")?.let { importSharedPrefsFromJson(app, "novapulse_friends_prefs_v1", it) }
                                obj.optJSONObject("pref_e2ee_keys")?.let { importSharedPrefsFromJson(app, "novapulse_e2ee_keys_v1", it) }
                                obj.optJSONObject("pref_main_settings")?.let { importSharedPrefsFromJson(app, "StudyPulsePrefs", it) }
                            }
                            name == "playlists.json" -> {
                                val obj = JSONObject(zis.readBytes().toString(Charsets.UTF_8))
                                importSharedPrefsFromJson(app, "novapulse_user_playlists_v1", obj)
                            }
                            name == "liked_songs.json" -> {
                                val obj = JSONObject(zis.readBytes().toString(Charsets.UTF_8))
                                importSharedPrefsFromJson(app, "StudyPulsePrefs", obj)
                            }
                            name.startsWith("chats/") -> {
                                val fn = name.removePrefix("chats/")
                                val dir = File(app.filesDir, "nova_chats_db_v2").apply { if (!exists()) mkdirs() }
                                FileOutputStream(File(dir, fn)).use { zis.copyTo(it, 32 * 1024) }
                                restoredChats++
                            }
                            name.startsWith("media/") -> {
                                val fn = name.removePrefix("media/")
                                val dir = File(app.filesDir, "nova_chat_media_v1").apply { if (!exists()) mkdirs() }
                                FileOutputStream(File(dir, fn)).use { zis.copyTo(it, 32 * 1024) }
                                restoredFiles++
                            }
                            name.startsWith("stickers/") -> {
                                val sub = name.removePrefix("stickers/")
                                val dst = File(app.filesDir, sub)
                                dst.parentFile?.mkdirs()
                                FileOutputStream(dst).use { zis.copyTo(it, 32 * 1024) }
                                restoredFiles++
                            }
                        }
                        zis.closeEntry()
                    }
                }

                try { NovaSpotifyTasteEngine.reloadFromPrefs(app) } catch (_: Throwable) {}
                try { NovaChatEngine.reloadChatsAfterBackupRestore(app) } catch (_: Throwable) {}
                mainHandler.post {
                    onDone(true, "Restored LIVE from $sourceLabel! ($restoredChats chats, $restoredFiles media/stickers + all settings)")
                }
            } catch (t: Throwable) {
                mainHandler.post { onDone(false, "Restore failed: ${t.message}") }
            }
        }
    }

    /**
     * WhatsApp-Grade Obsidian Glass Backup & Restore Studio Dialog:
     * - Master Backup ON/OFF toggle (controls & Backup/Restore buttons appear ONLY when ON!)
     * - Important Settings is ALWAYS ON & Locked (cannot be disabled)
     * - User picks: Text (Chats), Photos & Videos, Stickers & Packs, Playlists, Liked & Saved Songs
     * - Dual Encrypted Engine: Google Drive (hidden appDataFolder) + Offline Local Vault (Documents/NovaPulse)
     */
    @SuppressLint("SetTextI18n")
    fun openBackupStudioDialog(activity: Activity, onUpdated: (() -> Unit)? = null) {
        val d = activity.resources.displayMetrics.density
        fun dp(v: Int): Int = (v * d).toInt()
        val sp = backupPrefs(activity)

        val dlg = android.app.Dialog(activity)
        dlg.requestWindowFeature(android.view.Window.FEATURE_NO_TITLE)

        val root = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            background = GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                intArrayOf(Color.parseColor("#FA131826"), Color.parseColor("#FC090C14"))
            ).apply {
                val r = dp(26).toFloat()
                cornerRadii = floatArrayOf(r, r, r, r, 0f, 0f, 0f, 0f)
                setStroke(dp(1), Color.parseColor("#441ED760"))
            }
            setPadding(dp(18), dp(12), dp(18), dp(22))
        }
        root.addView(View(activity).apply {
            layoutParams = LinearLayout.LayoutParams(dp(42), dp(4)).apply { gravity = Gravity.CENTER_HORIZONTAL; bottomMargin = dp(12) }
            background = GradientDrawable().apply { cornerRadius = dp(2).toFloat(); setColor(Color.parseColor("#55FFFFFF")) }
        })

        val headRow = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        val headCol = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        headCol.addView(TextView(activity).apply {
            text = "Backup & Restore Studio"
            setTextColor(Color.WHITE); textSize = 18.5f; setTypeface(null, Typeface.BOLD)
        })
        val tvBackupMeta = TextView(activity).apply {
            text = getHybridBackupStatusSummary(activity)
            setTextColor(Color.parseColor("#9DA3B4")); textSize = 11.2f; setPadding(0, dp(2), 0, 0)
        }
        headCol.addView(tvBackupMeta)
        val btnClose = TextView(activity).apply {
            text = "✕"; setTextColor(Color.WHITE); textSize = 14f; setTypeface(null, Typeface.BOLD); gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(dp(34), dp(34))
            background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(Color.parseColor("#22FFFFFF")) }
            setOnClickListener { dlg.dismiss() }
        }
        headRow.addView(headCol); headRow.addView(btnClose)
        root.addView(headRow)

        // Master Backup ON/OFF Switch Card
        val masterCard = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            background = GradientDrawable().apply {
                cornerRadius = dp(16).toFloat()
                setColor(Color.parseColor("#182032"))
                setStroke(dp(1), Color.parseColor("#441ED760"))
            }
            setPadding(dp(14), dp(12), dp(12), dp(12))
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                topMargin = dp(14)
            }
        }
        val mCol = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp(10) }
        }
        mCol.addView(TextView(activity).apply {
            text = "Enable Cloud Backup"
            setTextColor(Color.WHITE); textSize = 14.8f; setTypeface(null, Typeface.BOLD)
        })
        mCol.addView(TextView(activity).apply {
            text = "Encrypted Google Drive sync with offline safety copy"
            setTextColor(Color.parseColor("#7DD3FC")); textSize = 11f; setPadding(0, dp(2), 0, 0)
        })
        val swMaster = SwitchCompat(activity).apply {
            isChecked = isHybridBackupEnabled(activity)
        }
        masterCard.addView(mCol); masterCard.addView(swMaster)
        root.addView(masterCard)

        // Expandable Options + Action Panel (HIDDEN when Master Backup is OFF!)
        val optionsWrap = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            visibility = if (swMaster.isChecked) View.VISIBLE else View.GONE
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                topMargin = dp(12)
            }
        }

        // Auto-Backup Schedule Card (Network-Aware: waits for internet/Wi-Fi automatically!)
        optionsWrap.addView(TextView(activity).apply {
            text = "SMART AUTO-BACKUP"
            setTextColor(Color.parseColor("#7DD3FC")); textSize = 10.2f; setTypeface(null, Typeface.BOLD); letterSpacing = 0.12f
            setPadding(dp(4), 0, 0, dp(6))
        })
        val autoCard = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            background = GradientDrawable().apply {
                cornerRadius = dp(16).toFloat()
                setColor(Color.parseColor("#111624"))
                setStroke(dp(1), Color.parseColor("#2838BDF8"))
            }
            setPadding(dp(12), dp(10), dp(12), dp(10))
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = dp(12)
            }
        }
        val freqRow = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        }
        var curAutoFreq = getAutoBackupFrequency(activity)
        val freqBtns = LinkedHashMap<String, TextView>()
        val freqSpecs = listOf(
            AUTO_FREQ_DAILY to "Daily",
            AUTO_FREQ_3DAYS to "3 Days",
            AUTO_FREQ_WEEKLY to "Weekly",
            AUTO_FREQ_OFF to "Manual"
        )
        fun styleFreqPills() {
            for ((fk, tv) in freqBtns) {
                val sel = fk == curAutoFreq
                tv.setTextColor(if (sel) Color.parseColor("#080B12") else Color.parseColor("#CBD5E1"))
                tv.background = GradientDrawable().apply {
                    cornerRadius = dp(11).toFloat()
                    setColor(if (sel) Color.parseColor("#38BDF8") else Color.parseColor("#1B2234"))
                }
            }
        }
        for ((idx, pair) in freqSpecs.withIndex()) {
            val (fk, lbl) = pair
            val pill = TextView(activity).apply {
                text = lbl; textSize = 11.4f; setTypeface(null, Typeface.BOLD); gravity = Gravity.CENTER
                setPadding(dp(6), dp(8), dp(6), dp(8))
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                    if (idx < freqSpecs.lastIndex) marginEnd = dp(6)
                }
                setOnClickListener {
                    curAutoFreq = fk
                    setAutoBackupFrequency(activity, fk)
                    styleFreqPills()
                    tvBackupMeta.text = getHybridBackupStatusSummary(activity)
                    onUpdated?.invoke()
                }
            }
            freqBtns[fk] = pill
            freqRow.addView(pill)
        }
        styleFreqPills()
        autoCard.addView(freqRow)

        val wifiRow = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(2), dp(10), dp(0), dp(2))
        }
        val wifiCol = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp(8) }
        }
        wifiCol.addView(TextView(activity).apply {
            text = "Wi-Fi Only Auto-Backup"
            setTextColor(Color.WHITE); textSize = 13f; setTypeface(null, Typeface.BOLD)
        })
        val tvWifiSub = TextView(activity).apply {
            text = if (isAutoBackupWifiOnly(activity)) "ON • Waits for Wi-Fi before uploading to Drive" else "OFF • Auto-syncs on Wi-Fi or 5G/Mobile Data when online"
            setTextColor(Color.parseColor("#9DA3B4")); textSize = 10.6f; setPadding(0, dp(2), 0, 0)
        }
        wifiCol.addView(tvWifiSub)
        val swWifiOnly = SwitchCompat(activity).apply {
            isChecked = isAutoBackupWifiOnly(activity)
            setOnCheckedChangeListener { _, checked ->
                setAutoBackupWifiOnly(activity, checked)
                tvWifiSub.text = if (checked) "ON • Waits for Wi-Fi before uploading to Drive" else "OFF • Auto-syncs on Wi-Fi or 5G/Mobile Data when online"
            }
        }
        wifiRow.addView(wifiCol); wifiRow.addView(swWifiOnly)
        autoCard.addView(wifiRow)
        optionsWrap.addView(autoCard)

        optionsWrap.addView(TextView(activity).apply {
            text = "WHAT TO BACK UP"
            setTextColor(Color.parseColor("#9DA3B4")); textSize = 10.2f; setTypeface(null, Typeface.BOLD); letterSpacing = 0.12f
            setPadding(dp(4), 0, 0, dp(6))
        })

        val optsCard = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            background = GradientDrawable().apply {
                cornerRadius = dp(16).toFloat()
                setColor(Color.parseColor("#111624"))
                setStroke(dp(1), Color.parseColor("#22FFFFFF"))
            }
            setPadding(dp(13), dp(4), dp(12), dp(4))
        }

        fun addBackupOptionRow(
            title: String,
            sub: String,
            prefKey: String?,
            defaultVal: Boolean,
            lockedOn: Boolean = false,
            isLast: Boolean = false
        ): SwitchCompat {
            val row = LinearLayout(activity).apply {
                orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(2), dp(10), dp(0), dp(10))
            }
            val tc = LinearLayout(activity).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp(8) }
            }
            tc.addView(TextView(activity).apply {
                text = if (lockedOn) "$title  •  Always ON" else title
                setTextColor(if (lockedOn) Color.parseColor("#FDE047") else Color.WHITE)
                textSize = 13.6f; setTypeface(null, Typeface.BOLD)
            })
            tc.addView(TextView(activity).apply {
                text = sub; setTextColor(Color.parseColor("#9DA3B4")); textSize = 10.8f; setPadding(0, dp(2), 0, 0)
            })
            val sw = SwitchCompat(activity).apply {
                isChecked = if (lockedOn) true else (prefKey?.let { sp.getBoolean(it, defaultVal) } ?: defaultVal)
                isEnabled = !lockedOn
                alpha = if (lockedOn) 0.72f else 1f
                if (!lockedOn && prefKey != null) {
                    setOnCheckedChangeListener { _, checked -> sp.edit().putBoolean(prefKey, checked).apply() }
                }
            }
            row.addView(tc); row.addView(sw)
            optsCard.addView(row)
            if (!isLast) {
                optsCard.addView(View(activity).apply {
                    layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(1))
                    setBackgroundColor(Color.parseColor("#14FFFFFF"))
                })
            }
            return sw
        }

        addBackupOptionRow("Important Settings", "Theme, fonts, crossfade, taste, blocked list & preferences", null, true, lockedOn = true)
        val swChats = addBackupOptionRow("Text (Chats)", "All Friend Zone text messages (media saved as clean icon tags if OFF)", "backup_inc_chats", true)
        val swMedia = addBackupOptionRow("Photos & Videos", "Bundle recent chat photos & videos into encrypted vault", "backup_inc_media", false)
        val swStickers = addBackupOptionRow("Stickers & Packs", "All custom stickers & sticker packs", "backup_inc_stickers", true)
        val swPlaylists = addBackupOptionRow("Playlists", "All custom playlists & track lists", "backup_inc_playlists", true)
        val swLiked = addBackupOptionRow("Liked & Saved Songs", "Liked songs, recent history & replay mix", "backup_inc_liked", true, isLast = true)
        optionsWrap.addView(optsCard)

        val tvProg = TextView(activity).apply {
            text = ""
            setTextColor(Color.parseColor("#7DD3FC")); textSize = 11.4f; gravity = Gravity.CENTER
            visibility = View.GONE
            setPadding(dp(4), dp(10), dp(4), dp(2))
        }
        optionsWrap.addView(tvProg)

        val btnRow = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                topMargin = dp(12)
            }
        }
        val btnBackupNow = TextView(activity).apply {
            text = "Backup Now"; gravity = Gravity.CENTER; setTextColor(Color.parseColor("#080B12")); textSize = 13.4f; setTypeface(null, Typeface.BOLD)
            background = GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT,
                intArrayOf(Color.parseColor("#1ED760"), Color.parseColor("#34D399"))
            ).apply { cornerRadius = dp(15).toFloat() }
            setPadding(dp(12), dp(12), dp(12), dp(12))
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.2f).apply { marginEnd = dp(8) }
        }
        val btnRestoreNow = TextView(activity).apply {
            text = "Restore"; gravity = Gravity.CENTER; setTextColor(Color.WHITE); textSize = 13.4f; setTypeface(null, Typeface.BOLD)
            background = GradientDrawable().apply {
                cornerRadius = dp(15).toFloat(); setColor(Color.parseColor("#1E2538")); setStroke(dp(1), Color.parseColor("#4438BDF8"))
            }
            setPadding(dp(12), dp(12), dp(12), dp(12))
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }

        var busy = false
        btnBackupNow.setOnClickListener {
            if (busy) return@setOnClickListener
            busy = true
            tvProg.visibility = View.VISIBLE
            tvProg.text = "Starting encrypted backup..."
            btnBackupNow.alpha = 0.6f; btnRestoreNow.alpha = 0.6f
            runHybridBackupNowAsync(
                ctx = activity,
                incChats = swChats.isChecked,
                incMedia = swMedia.isChecked,
                incStickers = swStickers.isChecked,
                incPlaylists = swPlaylists.isChecked,
                incLikedSongs = swLiked.isChecked,
                onProgress = { msg -> tvProg.text = msg },
                onDone = { ok, msg ->
                    busy = false
                    btnBackupNow.alpha = 1f; btnRestoreNow.alpha = 1f
                    tvProg.text = msg
                    tvProg.setTextColor(if (ok) Color.parseColor("#4ADE80") else Color.parseColor("#FCA5A5"))
                    tvBackupMeta.text = getHybridBackupStatusSummary(activity)
                    onUpdated?.invoke()
                    Toast.makeText(activity, msg, Toast.LENGTH_LONG).show()
                }
            )
        }

        btnRestoreNow.setOnClickListener {
            if (busy) return@setOnClickListener
            busy = true
            tvProg.visibility = View.VISIBLE
            tvProg.text = "Searching Google Drive & Local Vault..."
            btnBackupNow.alpha = 0.6f; btnRestoreNow.alpha = 0.6f
            runHybridRestoreNowAsync(
                ctx = activity,
                onProgress = { msg -> tvProg.text = msg },
                onDone = { ok, msg ->
                    busy = false
                    btnBackupNow.alpha = 1f; btnRestoreNow.alpha = 1f
                    tvProg.text = msg
                    tvProg.setTextColor(if (ok) Color.parseColor("#4ADE80") else Color.parseColor("#FCA5A5"))
                    onUpdated?.invoke()
                    Toast.makeText(activity, msg, Toast.LENGTH_LONG).show()
                }
            )
        }

        btnRow.addView(btnBackupNow); btnRow.addView(btnRestoreNow)
        optionsWrap.addView(btnRow)
        root.addView(optionsWrap)

        swMaster.setOnCheckedChangeListener { _, checked ->
            setHybridBackupEnabled(activity, checked)
            optionsWrap.visibility = if (checked) View.VISIBLE else View.GONE
            tvBackupMeta.text = getHybridBackupStatusSummary(activity)
            onUpdated?.invoke()
        }

        val sc = ScrollView(activity).apply { isVerticalScrollBarEnabled = false; addView(root) }
        dlg.setContentView(sc)
        dlg.window?.apply {
            setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
            setGravity(Gravity.BOTTOM)
            setLayout(android.view.WindowManager.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            setDimAmount(0.68f)
        }
        dlg.show()
    }
}

/**
 * OneSignal v5 Background Notification Extension for Instant WA/IG/TG-Style Stacked Chat Notifications
 * Works even when NovaPulse is completely swiped away / closed!
 */
@androidx.annotation.Keep
class NovaChatPushExtension : INotificationServiceExtension {
    override fun onNotificationReceived(event: INotificationReceivedEvent) {
        var wl: android.os.PowerManager.WakeLock? = null
        try {
            val data = event.notification.additionalData ?: return
            if (data.optString("type") != "nova_chat_msg") return
            // Suppress OneSignal's default popup IMMEDIATELY so timeout/error NEVER leaks a fake raw "New message" alert!
            event.preventDefault()
            try {
                val pm = event.context.applicationContext.getSystemService(Context.POWER_SERVICE) as? android.os.PowerManager
                wl = pm?.newWakeLock(android.os.PowerManager.PARTIAL_WAKE_LOCK, "novapulse:chat_push_wake")
                wl?.setReferenceCounted(false)
                wl?.acquire(5500L)
            } catch (_: Throwable) {}
            try { NovaChatEngine.ensureChatNotificationChannel(event.context) } catch (_: Throwable) {}
            NovaFriendZone.handleIncomingPushFromBackground(event.context, data)
        } catch (_: Throwable) {
        } finally {
            try { if (wl?.isHeld == true) wl.release() } catch (_: Throwable) {}
        }
    }
}
