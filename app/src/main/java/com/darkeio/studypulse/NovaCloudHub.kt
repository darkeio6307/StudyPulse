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
import android.content.Context
import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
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
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.animation.DecelerateInterpolator
import android.view.animation.OvershootInterpolator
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
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.ValueEventListener
import com.onesignal.OneSignal
import com.onesignal.debug.LogLevel
import org.json.JSONArray
import org.json.JSONObject
import androidx.core.content.FileProvider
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
        NovaCloudHub.initFromApplication(this)
    }
}

class CloudNotifSyncReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: ""
        if (action == Intent.ACTION_BOOT_COMPLETED || action == Intent.ACTION_MY_PACKAGE_REPLACED) {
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
        Handler(Looper.getMainLooper()).postDelayed({ finishSafely() }, 8500L)
        NovaCloudHub.checkDatabaseNotificationsOnce(context.applicationContext) {
            finishSafely()
        }
    }
}

object NovaCloudHub {

    const val ONESIGNAL_APP_ID = "4f232aa6-5657-4840-8ca4-1f090e68a73d"
    const val ACTION_SYNC_CLOUD_NOTIFS = "com.darkeio.studypulse.ACTION_SYNC_CLOUD_NOTIFS"
    private const val PUSH_CHANNEL_ID = "novapulse_announcements_v2"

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
        val badge: String = "NOTICE"
    )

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
        val isAdmin: Boolean
    )

    data class AppUpdateInfo(
        val versionName: String,
        val changelog: String,
        val apkUrl: String,
        val updatedAtMs: Long = 0L
    )

    private val bgExecutor = Executors.newSingleThreadExecutor()
    private val mainHandler = Handler(Looper.getMainLooper())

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
        return getVisibleNotifications(context).count { it.createdAtMs > lastRead }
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
            try {
                OneSignal.Debug.logLevel = LogLevel.NONE
                OneSignal.initWithContext(ctx, ONESIGNAL_APP_ID)
                try {
                    OneSignal.User.pushSubscription.optIn()
                } catch (_: Throwable) {
                }
            } catch (_: Throwable) {
            }
            loadCachedNotifications(ctx)
        }
        scheduleBackgroundDbSync(ctx)
        if (getCurrentUser() != null) {
            attachFirebaseListeners(ctx)
        }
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
            am.setInexactRepeating(
                AlarmManager.RTC_WAKEUP,
                System.currentTimeMillis() + 60_000L,
                AlarmManager.INTERVAL_FIFTEEN_MINUTES,
                pi
            )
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

        val user = getCurrentUser()
        if (user != null) {
            syncUserProfileToFirebase(appCtx, user)
            attachFirebaseListeners(appCtx)
        }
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
        } catch (_: Throwable) {
        }

        try {
            val db = FirebaseDatabase.getInstance()
            val userMap = hashMapOf<String, Any>(
                "uid" to user.uid,
                "name" to (user.displayName ?: email.substringBefore("@").ifBlank { "Student" }),
                "email" to email,
                "photoUrl" to (user.photoUrl?.toString() ?: ""),
                "lastSeenMs" to System.currentTimeMillis(),
                "isAdmin" to isAdmin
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
            val item = CloudNotification(id, heading, body, createdAt, targetAt, sender, badge)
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

        if (updateUiCache) {
            val sorted = list.sortedByDescending { it.createdAtMs }
            notificationsList = sorted
            saveCachedNotifications(appCtx, sorted)
            notifyUiChanged()
        }
    }

    fun attachFirebaseListeners(appCtx: Context) {
        if (listenersAttached) return
        listenersAttached = true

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
                        globalExamList = sortedExams
                        if (snapshot.exists()) {
                            val prefs = PrefsManager(appCtx)
                            prefs.saveExamSheetList(sortedExams)
                            try {
                                ExamReminderManager.rescheduleAll(appCtx)
                            } catch (_: Throwable) {
                            }
                        }
                        notifyUiChanged()
                    }

                    override fun onCancelled(error: DatabaseError) {}
                })

            // 3. Remote Music API Sync Listener
            db.getReference("app_config").child("music_api_url")
                .addValueEventListener(object : ValueEventListener {
                    override fun onDataChange(snapshot: DataSnapshot) {
                        val url = snapshot.getValue(String::class.java)?.trim() ?: ""
                        syncedMusicApiUrl = url
                        PrefsManager(appCtx).customMusicApiUrl = url
                        notifyUiChanged()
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

            // 4. Registered Users Listener (for Admin Panel)
            db.getReference("users").limitToLast(200)
                .addValueEventListener(object : ValueEventListener {
                    override fun onDataChange(snapshot: DataSnapshot) {
                        val users = mutableListOf<CloudUser>()
                        for (child in snapshot.children) {
                            val uid = child.key ?: continue
                            val name = child.child("name").getValue(String::class.java) ?: "Student"
                            val email = child.child("email").getValue(String::class.java) ?: ""
                            val photo = child.child("photoUrl").getValue(String::class.java) ?: ""
                            val lastSeen = child.child("lastSeenMs").getValue(Long::class.java) ?: 0L
                            val adminFlag = child.child("isAdmin").getValue(Boolean::class.java) ?: isAdminEmail(email)
                            users.add(CloudUser(uid, name, email, photo, lastSeen, adminFlag))
                        }
                        usersList = users.sortedByDescending { it.lastSeenMs }
                        notifyUiChanged()
                    }

                    override fun onCancelled(error: DatabaseError) {}
                })
        } catch (_: Throwable) {
        }
    }

    // ================= ADMIN ACTIONS (STRICTLY LOCKED TO ADMIN EMAILS) =================

    fun publishCustomNotification(
        context: Context,
        heading: String,
        body: String,
        badge: String = "NOTICE",
        onResult: (Boolean, String) -> Unit
    ) {
        if (!isCurrentUserAdmin()) {
            onResult(false, "Unauthorized: Admin access required")
            return
        }
        val cleanHead = heading.trim()
        val cleanBody = body.trim()
        val cleanBadge = resolveBadgeStyle(badge).tag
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
                "createdAtMs" to now,
                "targetAtMs" to 0L,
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
                        put("included_segments", JSONArray().put(seg))
                        put("headings", JSONObject().put("en", boldHeading))
                        put("contents", JSONObject().put("en", formattedBody))
                        put("android_accent_color", style.oneSignalHex)
                        put("large_icon", "ic_app_logo")
                        put("priority", 10)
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
                        .setSmallIcon(R.drawable.ic_clock)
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
                .setSmallIcon(R.drawable.ic_clock)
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
        try {
            FirebaseDatabase.getInstance()
                .getReference("app_config")
                .child("music_api_url")
                .setValue(url.trim())
                .addOnSuccessListener {
                    onResult(true, if (url.isBlank()) "Reset to built-in mirrors for all users!" else "API synced to all users!")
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
                "changelog" to changelog.trim().ifEmpty { "Performance improvements & new features." },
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

    private fun showUpdateAvailableDialog(activity: Activity, localVer: String, info: AppUpdateInfo) {
        val msg = "Installed: v$localVer  →  Latest: v${info.versionName}\n\n" +
            "What's New:\n${info.changelog}\n\n" +
            "Your login, liked songs, PDFs & widgets stay 100% safe."
        AlertDialog.Builder(activity)
            .setTitle("NovaPulse Update Available (v${info.versionName})")
            .setMessage(msg)
            .setPositiveButton("Update Now") { _, _ ->
                downloadAndInstallApk(activity, info.apkUrl, info.versionName)
            }
            .setNegativeButton("Later", null)
            .show()
    }

    /**
     * Downloads APK directly inside app cache (following GitHub Release redirects) & launches Android Installer
     */
    fun downloadAndInstallApk(activity: Activity, apkUrl: String, versionName: String) {
        val density = activity.resources.displayMetrics.density
        fun dp(v: Int): Int = (v * density).toInt()

        val box = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(22), dp(18), dp(22), dp(14))
        }
        val tvStatus = TextView(activity).apply {
            text = "Connecting to update server..."
            textSize = 13f
        }
        val progressBar = ProgressBar(activity, null, android.R.attr.progressBarStyleHorizontal).apply {
            max = 100
            progress = 0
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(12) }
        }
        box.addView(tvStatus)
        box.addView(progressBar)

        val cancelled = AtomicBoolean(false)
        val dlg = AlertDialog.Builder(activity)
            .setTitle("Downloading NovaPulse v$versionName")
            .setView(box)
            .setCancelable(false)
            .setNegativeButton("Cancel") { _, _ -> cancelled.set(true) }
            .create()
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
                        setRequestProperty("User-Agent", "NovaPulse-Updater/5.0")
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
                            if (now - lastUiMs > 220L) {
                                lastUiMs = now
                                val dlMb = String.format(Locale.ENGLISH, "%.1f", downloaded / (1024.0 * 1024.0))
                                val pct = if (totalBytes > 0L) ((downloaded * 100L) / totalBytes).toInt().coerceIn(0, 100) else -1
                                val totalMb = if (totalBytes > 0L) String.format(Locale.ENGLISH, " / %.1f MB", totalBytes / (1024.0 * 1024.0)) else ""
                                mainHandler.post {
                                    if (!activity.isFinishing && !activity.isDestroyed) {
                                        tvStatus.text = if (pct >= 0) "Downloaded $dlMb$totalMb ($pct%)" else "Downloaded $dlMb MB..."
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
                    try {
                        dlg.dismiss()
                    } catch (_: Throwable) {
                    }
                    launchApkPackageInstaller(activity, outApk)
                }
            } catch (e: Exception) {
                mainHandler.post {
                    if (activity.isFinishing || activity.isDestroyed) return@post
                    try {
                        dlg.dismiss()
                    } catch (_: Throwable) {
                    }
                    Toast.makeText(activity, "Download failed: ${e.message}", Toast.LENGTH_LONG).show()
                }
            } finally {
                conn?.disconnect()
            }
        }
    }

    private fun launchApkPackageInstaller(activity: Activity, apkFile: File) {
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

            val apkUri = FileProvider.getUriForFile(
                activity,
                "${activity.packageName}.fileprovider",
                apkFile
            )
            val installIntent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(apkUri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            activity.startActivity(installIntent)
        } catch (t: Throwable) {
            Toast.makeText(activity, "Installer error: ${t.message}", Toast.LENGTH_LONG).show()
        }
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
                        badge = o.optString("badge", "NOTICE").ifBlank { "NOTICE" }
                    )
                )
            }
            notificationsList = out.sortedByDescending { it.createdAtMs }
        } catch (_: Throwable) {
        }
    }

    // ================= UI BUILDERS: LOGIN, BELL INBOX, ADMIN PANEL & HELP =================

    @SuppressLint("ClickableViewAccessibility")
    fun buildGoogleLoginOverlay(
        activity: Activity,
        rootFrame: FrameLayout,
        onLaunchGoogleSignIn: () -> Unit
    ): FrameLayout {
        val density = activity.resources.displayMetrics.density
        fun dp(v: Int): Int = (v * density).toInt()

        val overlay = FrameLayout(activity).apply {
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
            setBackgroundColor(Color.parseColor("#FF030917"))
            isClickable = true
            isFocusable = true
            visibility = if (isSignedIn()) View.GONE else View.VISIBLE
        }

        val bgImg = ImageView(activity).apply {
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
            scaleType = ImageView.ScaleType.CENTER_CROP
        }
        val loginRes = activity.resources.getIdentifier("img_login_bg", "drawable", activity.packageName)
        val fallbackRes = if (loginRes != 0) loginRes else R.drawable.bg_app_cosmic
        try {
            Glide.with(activity)
                .load(fallbackRes)
                .override(540, 1080)
                .format(DecodeFormat.PREFER_RGB_565)
                .diskCacheStrategy(DiskCacheStrategy.RESOURCE)
                .centerCrop()
                .into(bgImg)
        } catch (_: Throwable) {
            bgImg.setImageResource(fallbackRes)
        }

        val scrim = View(activity).apply {
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
            background = GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                intArrayOf(Color.parseColor("#55030917"), Color.parseColor("#E6030917"))
            )
        }

        val card = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            background = GradientDrawable().apply {
                cornerRadius = dp(24).toFloat()
                setColor(Color.parseColor("#E6071326"))
                setStroke(dp(1), Color.parseColor("#8838BDF8"))
            }
            setPadding(dp(22), dp(26), dp(22), dp(24))
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.BOTTOM
            ).apply {
                marginStart = dp(18)
                marginEnd = dp(18)
                bottomMargin = dp(42)
            }
        }

        val logo = ImageView(activity).apply {
            layoutParams = LinearLayout.LayoutParams(dp(64), dp(64))
            setImageResource(R.drawable.ic_app_logo)
        }
        val tvTitle = TextView(activity).apply {
            text = "Welcome to NovaPulse"
            setTextColor(Color.WHITE)
            textSize = 22f
            setTypeface(null, Typeface.BOLD)
            gravity = Gravity.CENTER
            setPadding(0, dp(12), 0, dp(4))
        }
        val tvSub = TextView(activity).apply {
            text = "Sign in with Google to sync your Live Exam Date-Sheet, Bell Announcements, Music Rooms & Study Tools."
            setTextColor(Color.parseColor("#CBD5E1"))
            textSize = 12.5f
            gravity = Gravity.CENTER
            setLineSpacing(dp(2).toFloat(), 1.05f)
            setPadding(0, 0, 0, dp(20))
        }

        val baseGoogleBg = GradientDrawable(
            GradientDrawable.Orientation.LEFT_RIGHT,
            intArrayOf(Color.parseColor("#38BDF8"), Color.parseColor("#0284C7"))
        ).apply {
            cornerRadius = dp(24).toFloat()
            setStroke(dp(1), Color.parseColor("#FDE047"))
        }

        val btnGoogle = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            isClickable = true
            isFocusable = true
            elevation = dp(6).toFloat()
            background = RippleDrawable(
                ColorStateList.valueOf(Color.parseColor("#77FFFFFF")),
                baseGoogleBg,
                null
            )
            setPadding(dp(18), dp(14), dp(18), dp(14))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }

        val gBadge = TextView(activity).apply {
            text = "G"
            setTextColor(Color.parseColor("#030917"))
            textSize = 15f
            setTypeface(null, Typeface.BOLD)
            gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.WHITE)
            }
            layoutParams = LinearLayout.LayoutParams(dp(26), dp(26)).apply { marginEnd = dp(10) }
        }
        val loginSpinner = ProgressBar(activity).apply {
            layoutParams = LinearLayout.LayoutParams(dp(22), dp(22)).apply { marginEnd = dp(10) }
            indeterminateTintList = ColorStateList.valueOf(Color.WHITE)
            visibility = View.GONE
        }
        val tvBtn = TextView(activity).apply {
            text = "Continue with Google"
            setTextColor(Color.WHITE)
            textSize = 15f
            setTypeface(null, Typeface.BOLD)
        }
        val tvLoginStatus = TextView(activity).apply {
            text = "Opening Google account picker..."
            setTextColor(Color.parseColor("#7DD3FC"))
            textSize = 11.5f
            gravity = Gravity.CENTER
            alpha = 0f
            visibility = View.GONE
            setPadding(0, dp(10), 0, 0)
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
            btnGoogle.animate().scaleX(1f).scaleY(1f).alpha(1f).setDuration(160L).start()
            tvLoginStatus.animate().alpha(0f).setDuration(140L).withEndAction {
                tvLoginStatus.visibility = View.GONE
            }.start()
        }
        resetLoginButtonCallback = resetBtnUi

        // Tactile Spring Press + Haptic Feedback so every tap feels alive immediately
        btnGoogle.setOnTouchListener { v, event ->
            if (!isSigningIn) {
                when (event.actionMasked) {
                    MotionEvent.ACTION_DOWN -> {
                        v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                        v.animate()
                            .scaleX(0.95f)
                            .scaleY(0.95f)
                            .alpha(0.88f)
                            .setDuration(90L)
                            .setInterpolator(DecelerateInterpolator())
                            .start()
                    }
                    MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                        v.animate()
                            .scaleX(1f)
                            .scaleY(1f)
                            .alpha(1f)
                            .setDuration(170L)
                            .setInterpolator(OvershootInterpolator(2.2f))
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

            // Instant visual loading feedback: swap 'G' -> spinning loader + pulse status text
            gBadge.visibility = View.GONE
            loginSpinner.visibility = View.VISIBLE
            tvBtn.text = "Connecting to Google..."
            btnGoogle.animate()
                .scaleX(0.97f)
                .scaleY(0.97f)
                .alpha(0.92f)
                .setDuration(110L)
                .start()

            tvLoginStatus.visibility = View.VISIBLE
            tvLoginStatus.alpha = 0f
            tvLoginStatus.animate().alpha(1f).setDuration(200L).start()

            // Safety auto-reset if user dismisses picker or Play Services fails silently
            val watchdog = Runnable {
                if (isSigningIn) resetBtnUi()
            }
            timeoutRunnable = watchdog
            mainHandler.postDelayed(watchdog, 12_000L)

            // Tiny 110ms beat so the user clearly sees the click bounce & spinner before picker pops up
            mainHandler.postDelayed({
                if (!activity.isFinishing && !activity.isDestroyed) {
                    onLaunchGoogleSignIn()
                } else {
                    resetBtnUi()
                }
            }, 110L)
        }

        card.addView(logo)
        card.addView(tvTitle)
        card.addView(tvSub)
        card.addView(btnGoogle)
        card.addView(tvLoginStatus)

        overlay.addView(bgImg)
        overlay.addView(scrim)
        overlay.addView(card)
        rootFrame.addView(overlay)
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
            setPadding(dp(14), dp(22), dp(14), dp(30))
        }

        val topRow = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(48))
        }
        val btnBack = makeBackBtn { onClose() }
        val tvTitle = TextView(activity).apply {
            text = "NOTIFICATIONS"
            setTextColor(Color.parseColor("#7DD3FC"))
            textSize = 13.5f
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
                setColor(Color.parseColor("#33EF4444"))
                setStroke(dp(1), Color.parseColor("#77F87171"))
            }
            setPadding(dp(10), dp(6), dp(10), dp(6))
        }
        topRow.addView(btnBack)
        topRow.addView(tvTitle)
        topRow.addView(btnClearAll)
        inner.addView(topRow)

        // Category Filter Chips (All / Important / Update / Notice / Exam)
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

        lateinit var renderFn: () -> Unit

        fun updateFilterChipStyles() {
            for ((key, tv) in filterChipsMap) {
                val active = key == selectedInboxFilter
                val accent = if (key == "ALL") "#38BDF8" else resolveBadgeStyle(key).primaryHex
                tv.background = GradientDrawable().apply {
                    cornerRadius = dp(16).toFloat()
                    if (active) {
                        setColor(Color.parseColor(accent))
                    } else {
                        setColor(Color.parseColor("#CC08152C"))
                        setStroke(dp(1), Color.parseColor("#4438BDF8"))
                    }
                }
                tv.setTextColor(if (active) Color.parseColor("#030917") else Color.parseColor("#CBD5E1"))
            }
        }

        val inboxFilters = listOf("ALL" to "All", "IMPORTANT" to "Important", "UPDATE" to "Update", "NOTICE" to "Notice", "EXAM" to "Exam")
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
                    renderFn()
                    Toast.makeText(activity, "Inbox cleared", Toast.LENGTH_SHORT).show()
                }
                .setNegativeButton("Cancel", null)
                .show()
        }

        renderFn = {
            listContainer.removeAllViews()
            val allVisible = getVisibleNotifications(activity)
            btnClearAll.visibility = if (allVisible.isNotEmpty()) View.VISIBLE else View.INVISIBLE
            val items = if (selectedInboxFilter == "ALL") {
                allVisible
            } else {
                allVisible.filter { it.badge.equals(selectedInboxFilter, ignoreCase = true) }
            }

            if (items.isEmpty()) {
                val emptyBox = LinearLayout(activity).apply {
                    orientation = LinearLayout.VERTICAL
                    gravity = Gravity.CENTER
                    background = GradientDrawable(
                        GradientDrawable.Orientation.TOP_BOTTOM,
                        intArrayOf(Color.parseColor("#CC081832"), Color.parseColor("#CC040D1E"))
                    ).apply {
                        cornerRadius = dp(20).toFloat()
                        setStroke(dp(1), Color.parseColor("#4438BDF8"))
                    }
                    setPadding(dp(20), dp(28), dp(20), dp(28))
                    layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT
                    ).apply { topMargin = dp(14) }
                }
                emptyBox.addView(ImageView(activity).apply {
                    layoutParams = LinearLayout.LayoutParams(dp(44), dp(44)).apply { bottomMargin = dp(10) }
                    setImageResource(R.drawable.ic_app_logo)
                })
                emptyBox.addView(TextView(activity).apply {
                    text = if (selectedInboxFilter == "ALL") "All Caught Up" else "No $selectedInboxFilter Alerts"
                    setTextColor(Color.WHITE)
                    textSize = 15.5f
                    setTypeface(null, Typeface.BOLD)
                })
                emptyBox.addView(TextView(activity).apply {
                    text = "New announcements and live alerts from Admin will appear here."
                    setTextColor(Color.parseColor("#94A3B8"))
                    textSize = 12f
                    gravity = Gravity.CENTER
                    setPadding(0, dp(5), 0, 0)
                })
                listContainer.addView(emptyBox)
            } else {
                val dateTimeFmt = SimpleDateFormat("d MMM • h:mm a", Locale.ENGLISH)
                val now = System.currentTimeMillis()
                val isAdminNow = isCurrentUserAdmin()

                for (n in items) {
                    val bStyle = resolveBadgeStyle(n.badge)
                    val accentInt = Color.parseColor(bStyle.primaryHex)

                    val outerCard = LinearLayout(activity).apply {
                        orientation = LinearLayout.HORIZONTAL
                        background = GradientDrawable(
                            GradientDrawable.Orientation.TL_BR,
                            intArrayOf(Color.parseColor("#E60B1D3B"), Color.parseColor("#E6050E20"))
                        ).apply {
                            cornerRadius = dp(18).toFloat()
                            setStroke(dp(1), Color.argb(145, Color.red(accentInt), Color.green(accentInt), Color.blue(accentInt)))
                        }
                        layoutParams = LinearLayout.LayoutParams(
                            LinearLayout.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.WRAP_CONTENT
                        ).apply { topMargin = dp(10) }
                    }

                    // Badge-Colored Left Neon Accent Bar
                    val accentBar = View(activity).apply {
                        layoutParams = LinearLayout.LayoutParams(dp(4), ViewGroup.LayoutParams.MATCH_PARENT).apply {
                            setMargins(dp(8), dp(12), dp(10), dp(12))
                        }
                        background = GradientDrawable(
                            GradientDrawable.Orientation.TOP_BOTTOM,
                            intArrayOf(accentInt, Color.parseColor("#38BDF8"))
                        ).apply {
                            cornerRadius = dp(4).toFloat()
                        }
                    }

                    val contentCol = LinearLayout(activity).apply {
                        orientation = LinearLayout.VERTICAL
                        layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                        setPadding(0, dp(12), dp(12), dp(13))
                    }

                    // Top Branded Header Row: NovaPulse Logo + Glowing Category Badge Pill + Timer + Delete
                    val topMetaRow = LinearLayout(activity).apply {
                        orientation = LinearLayout.HORIZONTAL
                        gravity = Gravity.CENTER_VERTICAL
                        layoutParams = LinearLayout.LayoutParams(
                            LinearLayout.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.WRAP_CONTENT
                        )
                    }

                    val logoWrap = FrameLayout(activity).apply {
                        layoutParams = LinearLayout.LayoutParams(dp(26), dp(26)).apply { marginEnd = dp(8) }
                        background = GradientDrawable().apply {
                            shape = GradientDrawable.OVAL
                            setColor(Color.parseColor("#040B1B"))
                            setStroke(dp(1), accentInt)
                        }
                        addView(ImageView(activity).apply {
                            layoutParams = FrameLayout.LayoutParams(dp(18), dp(18), Gravity.CENTER)
                            setImageResource(R.drawable.ic_app_logo)
                        })
                    }

                    val tvBadgePill = TextView(activity).apply {
                        text = "● ${bStyle.tag}"
                        setTextColor(if (bStyle.tag == "NOTICE") Color.parseColor("#030917") else Color.WHITE)
                        textSize = 9.5f
                        setTypeface(null, Typeface.BOLD)
                        letterSpacing = 0.07f
                        background = GradientDrawable(
                            GradientDrawable.Orientation.LEFT_RIGHT,
                            intArrayOf(accentInt, Color.parseColor(bStyle.secondaryHex))
                        ).apply {
                            cornerRadius = dp(10).toFloat()
                            setStroke(dp(1), Color.argb(140, 255, 255, 255))
                        }
                        setPadding(dp(8), dp(3), dp(8), dp(3))
                        layoutParams = LinearLayout.LayoutParams(
                            ViewGroup.LayoutParams.WRAP_CONTENT,
                            ViewGroup.LayoutParams.WRAP_CONTENT
                        ).apply { marginEnd = dp(6) }
                    }

                    val spacer = View(activity).apply {
                        layoutParams = LinearLayout.LayoutParams(0, dp(1), 1f)
                    }

                    val timerText = formatRelativeOrTargetTimer(now, n.createdAtMs, n.targetAtMs)
                    val tvTimer = TextView(activity).apply {
                        text = "⏱ $timerText"
                        setTextColor(Color.parseColor("#FDE047"))
                        textSize = 9.5f
                        setTypeface(null, Typeface.BOLD)
                        background = GradientDrawable().apply {
                            cornerRadius = dp(10).toFloat()
                            setColor(Color.parseColor("#26FBBF24"))
                            setStroke(dp(1), Color.parseColor("#66FBBF24"))
                        }
                        setPadding(dp(7), dp(3), dp(7), dp(3))
                        layoutParams = LinearLayout.LayoutParams(
                            ViewGroup.LayoutParams.WRAP_CONTENT,
                            ViewGroup.LayoutParams.WRAP_CONTENT
                        ).apply { marginEnd = dp(6) }
                    }

                    val btnDelete = TextView(activity).apply {
                        text = "✕"
                        setTextColor(Color.parseColor("#FCA5A5"))
                        textSize = 11f
                        setTypeface(null, Typeface.BOLD)
                        gravity = Gravity.CENTER
                        background = GradientDrawable().apply {
                            shape = GradientDrawable.OVAL
                            setColor(Color.parseColor("#33EF4444"))
                            setStroke(dp(1), Color.parseColor("#77F87171"))
                        }
                        layoutParams = LinearLayout.LayoutParams(dp(24), dp(24))
                        setOnClickListener {
                            if (isAdminNow) {
                                AlertDialog.Builder(activity)
                                    .setTitle("Delete Notification")
                                    .setMessage("Choose whether to remove this from your phone only or delete it for all users.")
                                    .setPositiveButton("Delete for All") { _, _ ->
                                        dismissNotificationLocally(activity, n.id)
                                        deleteNotificationGlobally(n.id) { _, msg ->
                                            Toast.makeText(activity, msg, Toast.LENGTH_SHORT).show()
                                        }
                                        renderFn()
                                    }
                                    .setNeutralButton("Delete for Me") { _, _ ->
                                        dismissNotificationLocally(activity, n.id)
                                        renderFn()
                                        Toast.makeText(activity, "Removed from your inbox", Toast.LENGTH_SHORT).show()
                                    }
                                    .setNegativeButton("Cancel", null)
                                    .show()
                            } else {
                                dismissNotificationLocally(activity, n.id)
                                renderFn()
                                Toast.makeText(activity, "Notification deleted", Toast.LENGTH_SHORT).show()
                            }
                        }
                    }

                    topMetaRow.addView(logoWrap)
                    topMetaRow.addView(tvBadgePill)
                    topMetaRow.addView(spacer)
                    topMetaRow.addView(tvTimer)
                    topMetaRow.addView(btnDelete)
                    contentCol.addView(topMetaRow)

                    // Subtle glowing divider
                    contentCol.addView(View(activity).apply {
                        layoutParams = LinearLayout.LayoutParams(
                            LinearLayout.LayoutParams.MATCH_PARENT,
                            dp(1)
                        ).apply { topMargin = dp(8); bottomMargin = dp(7) }
                        background = GradientDrawable(
                            GradientDrawable.Orientation.LEFT_RIGHT,
                            intArrayOf(accentInt, Color.parseColor("#2238BDF8"), Color.TRANSPARENT)
                        )
                    })

                    // Bold Main Heading
                    contentCol.addView(TextView(activity).apply {
                        text = n.heading.replace("**", "")
                        setTextColor(Color.WHITE)
                        textSize = 16.5f
                        setTypeface(null, Typeface.BOLD)
                    })

                    // Rich Body Text (supports **bold** words)
                    if (n.body.isNotBlank()) {
                        contentCol.addView(TextView(activity).apply {
                            text = formatRichInboxBody(n.body)
                            setTextColor(Color.parseColor("#CBD5E1"))
                            textSize = 13f
                            setLineSpacing(dp(2).toFloat(), 1.08f)
                            setPadding(0, dp(4), 0, 0)
                        })
                    }

                    // Footer Date & Time stamp
                    contentCol.addView(TextView(activity).apply {
                        text = if (n.createdAtMs > 0L) dateTimeFmt.format(Date(n.createdAtMs)) else "Just now"
                        setTextColor(Color.parseColor("#64748B"))
                        textSize = 10.5f
                        setPadding(0, dp(6), 0, 0)
                    })

                    outerCard.addView(accentBar)
                    outerCard.addView(contentCol)
                    listContainer.addView(outerCard)
                }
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

        val tabRow = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(10) }
        }
        val tabTitles = listOf("Notify", "Date-Sheet", "API Sync", "Users", "Update")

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
                tabContainers[i].visibility = if (sel) View.VISIBLE else View.GONE
            }
        }

        for ((i, label) in tabTitles.withIndex()) {
            val btn = TextView(activity).apply {
                text = label
                textSize = 11.5f
                setTypeface(null, Typeface.BOLD)
                gravity = Gravity.CENTER
                setPadding(dp(6), dp(9), dp(6), dp(9))
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                    if (i < tabTitles.lastIndex) marginEnd = dp(6)
                }
                setOnClickListener { selectAdminTab(i) }
            }
            tabButtons.add(btn)
            tabRow.addView(btn)
        }
        inner.addView(tabRow)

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
                publishCustomNotification(
                    activity,
                    etHeading.text.toString(),
                    etBody.text.toString(),
                    selectedBadge
                ) { ok, msg ->
                    Toast.makeText(activity, msg, Toast.LENGTH_LONG).show()
                    if (ok) {
                        etHeading.setText("")
                        etBody.setText("")
                    }
                }
            }
        }
        btnRowNotify.addView(btnTestNotif)
        btnRowNotify.addView(btnSendAll)

        notifyBox.addView(etHeading)
        notifyBox.addView(etBody)
        notifyBox.addView(etRestKey)
        notifyBox.addView(btnRowNotify)
        tabContainers.add(notifyBox)
        inner.addView(notifyBox)

        // --- TAB 1: GLOBAL DATE-SHEET (SYNCED FOR ALL USERS) ---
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
        val usersListContainer = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(8) }
        }
        usersBox.addView(tvUsersHeader)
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

            // Refresh Registered Users list
            val allUsers = getRegisteredUsers()
            tvUsersHeader.text = "Registered Google Users (${allUsers.size})"
            usersListContainer.removeAllViews()
            if (allUsers.isEmpty()) {
                usersListContainer.addView(TextView(activity).apply {
                    text = "No users synced yet."
                    setTextColor(Color.parseColor("#94A3B8"))
                    textSize = 12f
                })
            } else {
                for (u in allUsers) {
                    val uRow = LinearLayout(activity).apply {
                        orientation = LinearLayout.HORIZONTAL
                        gravity = Gravity.CENTER_VERTICAL
                        background = GradientDrawable().apply {
                            cornerRadius = dp(12).toFloat()
                            setColor(Color.parseColor("#99040C1C"))
                            setStroke(dp(1), Color.parseColor(if (u.isAdmin) "#88FBBF24" else "#3838BDF8"))
                        }
                        setPadding(dp(10), dp(8), dp(10), dp(8))
                        layoutParams = LinearLayout.LayoutParams(
                            LinearLayout.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.WRAP_CONTENT
                        ).apply { topMargin = dp(6) }
                    }
                    val avatar = ImageView(activity).apply {
                        layoutParams = LinearLayout.LayoutParams(dp(38), dp(38)).apply { marginEnd = dp(10) }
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
                        textSize = 10.5f
                        maxLines = 1
                        ellipsize = TextUtils.TruncateAt.END
                    })
                    val roleBadge = TextView(activity).apply {
                        text = if (u.isAdmin) "ADMIN" else "USER"
                        setTextColor(Color.parseColor(if (u.isAdmin) "#FDE047" else "#7DD3FC"))
                        textSize = 9.5f
                        setTypeface(null, Typeface.BOLD)
                        background = GradientDrawable().apply {
                            cornerRadius = dp(10).toFloat()
                            setColor(Color.parseColor(if (u.isAdmin) "#33FBBF24" else "#152B49"))
                        }
                        setPadding(dp(8), dp(3), dp(8), dp(3))
                    }
                    uRow.addView(avatar)
                    uRow.addView(uCol)
                    uRow.addView(roleBadge)
                    usersListContainer.addView(uRow)
                }
            }
        }

        return Pair(overlay, refreshAdminFn)
    }

    /**
     * Builds the Dedicated Interactive Help Section Overlay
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
            setPadding(dp(14), dp(22), dp(14), dp(32))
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

        val topics = listOf(
            "1. Google Login & Live Cloud Sync" to
                "Sign in once with your Google account. Your Exam Date-Sheet, Bell Announcements, and Music Server API stay synced automatically in real time.",
            "2. Bell Icon & 24-Hour Pinned Exam Alerts" to
                "Tap the Bell icon on the top bar anytime to read announcements with Date, Time, and Live Timers. Within 24 hours of any scheduled exam, a pinned live countdown notification activates automatically (close it anytime using '✕ Dismiss').",
            "3. NovaMusic Background Playback & Save MP3" to
                "Pausing a song from the notification bar or mini-player keeps your track ready without killing the player. Online songs stream directly without filling phone storage; tap 'Save MP3' whenever you want to keep a song permanently in Music/NovaPulse.",
            "4. Auto Device PDF Library & Study Timer" to
                "Open the Study tab and tap 'ALLOW' on All Files Access once — all NCERT and study PDFs on your phone load automatically with individual saved reading timers.",
            "5. 3D Home Widgets & Anti-Kill Battery Setup" to
                "Go to the Widgets tab and tap 'Add' on any of the 10 cyber-HUD widgets to pin it to your Home Screen. Enable 'Anti-Kill Battery Mode' in Settings so MIUI/HyperOS/HiOS never stops your floating pill or widgets."
        )

        for ((q, a) in topics) {
            val card = LinearLayout(activity).apply {
                orientation = LinearLayout.VERTICAL
                background = GradientDrawable().apply {
                    cornerRadius = dp(16).toFloat()
                    setColor(Color.parseColor("#CC071326"))
                    setStroke(dp(1), Color.parseColor("#5538BDF8"))
                }
                setPadding(dp(14), dp(13), dp(14), dp(13))
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { topMargin = dp(10) }
            }
            val tvA = TextView(activity).apply {
                text = a
                setTextColor(Color.parseColor("#CBD5E1"))
                textSize = 12.5f
                setLineSpacing(dp(2).toFloat(), 1.05f)
                setPadding(0, dp(6), 0, 0)
            }
            val tvQ = TextView(activity).apply {
                text = q
                setTextColor(Color.WHITE)
                textSize = 14f
                setTypeface(null, Typeface.BOLD)
                setOnClickListener {
                    tvA.visibility = if (tvA.visibility == View.VISIBLE) View.GONE else View.VISIBLE
                }
            }
            card.addView(tvQ)
            card.addView(tvA)
            inner.addView(card)
        }

        scroll.addView(inner)
        overlay.addView(scroll)

        val idx = rootFrame.indexOfChild(insertBefore).coerceAtLeast(0)
        rootFrame.addView(overlay, idx)
        return overlay
    }
}
