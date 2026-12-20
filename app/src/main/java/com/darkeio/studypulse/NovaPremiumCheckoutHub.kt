package com.darkeio.studypulse

import android.annotation.SuppressLint
import android.app.Activity
import android.app.Dialog
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.text.TextUtils
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.Window
import android.view.WindowManager
import android.view.animation.DecelerateInterpolator
import android.view.animation.OvershootInterpolator
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.core.app.NotificationCompat
import java.lang.reflect.InvocationHandler
import java.lang.reflect.Proxy
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.Executors

/**
 * NovaPremiumCheckoutHub v1.0
 * - Flagship Obsidian Liquid-Glass Upgrade Prompt Sheet (replaces plain AlertDialog!)
 * - Premium Plans + Buy Now Window with Auto-Fetched UID / Name / Email Deep Link to novamusic-premium.html
 * - Live Firebase RTDB Payment Request & Admin Approve / Decline System (/novapulse_payment_requests)
 * - Instant High-Priority System Notifications for Admin (new request) & User (Approved / Declined)
 */
object NovaPremiumCheckoutHub {

    private const val PREFS_CHECKOUT = "novapulse_checkout_hub_v1"
    private const val CHANNEL_ADMIN_PAY = "novapulse_admin_payments_v1"
    private const val CHANNEL_USER_PAY = "novapulse_user_payments_v1"
    private const val DEFAULT_CHECKOUT_URL = "https://getnovapulse.vercel.app/novamusic-premium.html"

    private val mainHandler = Handler(Looper.getMainLooper())
    private val ioExec = Executors.newSingleThreadExecutor()

    data class PaymentRequestItem(
        val reqId: String,
        val uid: String,
        val friendCode: String,
        val name: String,
        val email: String,
        val plan: String,
        val amount: Int,
        val utr: String,
        val upiUsed: String,
        val status: String, // "pending", "approved", "declined"
        val declineReason: String,
        val createdAt: Long,
        val resolvedAt: Long
    )

    data class PlanMeta(
        val id: String,
        val name: String,
        val priceInr: Int,
        val priceTag: String,
        val accentHex: String,
        val badge: String,
        val highlights: List<String>
    )

    val ALL_PLANS = listOf(
        PlanMeta(
            id = NovaPremiumSystem.TIER_LITE,
            name = "Nova Lite",
            priceInr = 49,
            priceTag = "₹49",
            accentHex = "#38BDF8",
            badge = "STARTER",
            highlights = listOf("High Audio 160 kbps", "5 Offline MP3 Downloads / week", "Blue Verified Seal Badge", "Lifetime Validity")
        ),
        PlanMeta(
            id = NovaPremiumSystem.TIER_PLUS,
            name = "Nova Plus",
            priceInr = 99,
            priceTag = "₹99",
            accentHex = "#A78BFA",
            badge = "CREATOR",
            highlights = listOf("HD Audio 320 kbps", "15 Offline MP3 Downloads / week", "Edit Profile Name & Photo", "Blue Verified Seal • Lifetime")
        ),
        PlanMeta(
            id = NovaPremiumSystem.TIER_PRO,
            name = "Nova Pro",
            priceInr = 499,
            priceTag = "₹499",
            accentHex = "#1ED760",
            badge = "MOST POPULAR",
            highlights = listOf("HD Audio 320 kbps • 35 DL/week", "Friend Zone & Live Music Rooms", "Special Profile Tags & Golden Seal", "Lifetime Validity")
        ),
        PlanMeta(
            id = NovaPremiumSystem.TIER_ULTRA,
            name = "Nova Ultra",
            priceInr = 9999,
            priceTag = "₹9,999",
            accentHex = "#FACC15",
            badge = "VIP LIFETIME",
            highlights = listOf("Ultra HD 320 kbps • Unlimited Downloads", "Host & Create Live Music Rooms", "Rare Custom Tags + Red VIP Seal", "Lifetime Priority Access")
        )
    )

    @Volatile private var adminWatcherAttached = false
    @Volatile private var userWatcherUid = ""
    @Volatile private var cachedCheckoutUrl = DEFAULT_CHECKOUT_URL
    private val cachedRequests = CopyOnWriteArrayList<PaymentRequestItem>()
    private val requestListeners = CopyOnWriteArrayList<() -> Unit>()

    fun addRequestsListener(listener: () -> Unit) {
        if (!requestListeners.contains(listener)) requestListeners.add(listener)
    }

    fun removeRequestsListener(listener: () -> Unit) {
        requestListeners.remove(listener)
    }

    private fun notifyRequestsChanged() {
        mainHandler.post {
            for (l in requestListeners) {
                try { l.invoke() } catch (_: Throwable) {}
            }
        }
    }

    fun getCachedPaymentRequests(): List<PaymentRequestItem> = cachedRequests.sortedByDescending { it.createdAt }

    fun getPendingCountForAdmin(): Int = cachedRequests.count { it.status == "pending" }

    private fun sp(ctx: Context) = ctx.applicationContext.getSharedPreferences(PREFS_CHECKOUT, Context.MODE_PRIVATE)

    fun getCheckoutBaseUrl(ctx: Context): String {
        val saved = sp(ctx).getString("checkout_base_url", "")?.trim().orEmpty()
        return saved.ifBlank { cachedCheckoutUrl.ifBlank { DEFAULT_CHECKOUT_URL } }
    }

    fun setCheckoutBaseUrl(ctx: Context, url: String) {
        val clean = url.trim().ifBlank { DEFAULT_CHECKOUT_URL }
        cachedCheckoutUrl = clean
        sp(ctx).edit().putString("checkout_base_url", clean).apply()
        ioExec.execute {
            try {
                val db = Class.forName("com.google.firebase.database.FirebaseDatabase").getMethod("getInstance").invoke(null)
                val ref = db.javaClass.getMethod("getReference", String::class.java).invoke(db, "novapulse_config/checkout_url")
                ref.javaClass.getMethod("setValue", Any::class.java).invoke(ref, clean)
            } catch (_: Throwable) {}
        }
    }

    fun syncCheckoutUrlFromCloud(ctx: Context) {
        ioExec.execute {
            try {
                val db = Class.forName("com.google.firebase.database.FirebaseDatabase").getMethod("getInstance").invoke(null)
                val ref = db.javaClass.getMethod("getReference", String::class.java).invoke(db, "novapulse_config/checkout_url")
                singleListen(ref) { snap ->
                    val u = snapValue(snap)?.toString()?.trim().orEmpty()
                    if (u.startsWith("http")) {
                        cachedCheckoutUrl = u
                        sp(ctx).edit().putString("checkout_base_url", u).apply()
                    }
                }
            } catch (_: Throwable) {}
        }
    }

    fun buildAutoFilledCheckoutUrl(ctx: Context, planTier: String): String {
        val base = getCheckoutBaseUrl(ctx)
        val cleanTier = NovaPremiumSystem.normalizeTier(planTier).let {
            if (it == NovaPremiumSystem.TIER_FREE) NovaPremiumSystem.TIER_PRO else it
        }
        val uid5 = NovaFriendZone.getMyFriendCode(ctx)
        val appUid = NovaFriendZone.resolveMyUid(ctx)
        val user = NovaCloudHub.getCurrentUser()
        val name = try {
            WidgetRefreshHelper.resolveFullUserName(ctx, PrefsManager(ctx)).ifBlank { user?.displayName ?: "Student" }
        } catch (_: Throwable) {
            user?.displayName ?: "Student"
        }
        val email = user?.email.orEmpty()
        val sep = if (base.contains("?")) "&" else "?"
        fun enc(v: String): String = try { URLEncoder.encode(v, "UTF-8") } catch (_: Throwable) { v }
        return "${base}${sep}plan=${enc(cleanTier)}&uid=${enc(uid5)}&name=${enc(name)}&email=${enc(email)}&app_uid=${enc(appUid)}"
    }

    fun launchWebCheckout(activity: Activity, planTier: String) {
        val url = buildAutoFilledCheckoutUrl(activity, planTier)
        try {
            activity.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            })
        } catch (_: Throwable) {
            Toast.makeText(activity, "Could not open browser for checkout", Toast.LENGTH_LONG).show()
        }
    }

    fun planPriceInr(tier: String): Int = when (NovaPremiumSystem.normalizeTier(tier)) {
        NovaPremiumSystem.TIER_LITE -> 49
        NovaPremiumSystem.TIER_PLUS -> 99
        NovaPremiumSystem.TIER_PRO -> 499
        NovaPremiumSystem.TIER_ULTRA -> 9999
        else -> 0
    }

    // ================= FIREBASE REFLECTION HELPERS =================

    private fun payRootRef(): Any? = try {
        val db = Class.forName("com.google.firebase.database.FirebaseDatabase").getMethod("getInstance").invoke(null)
        db.javaClass.getMethod("getReference", String::class.java).invoke(db, "novapulse_payment_requests")
    } catch (_: Throwable) { null }

    private fun child(parent: Any?, key: String): Any? = try {
        parent?.javaClass?.getMethod("child", String::class.java)?.invoke(parent, key)
    } catch (_: Throwable) { null }

    private fun setVal(ref: Any?, value: Any?) {
        try { ref?.javaClass?.getMethod("setValue", Any::class.java)?.invoke(ref, value) } catch (_: Throwable) {}
    }

    private fun snapValue(snap: Any?): Any? = try { snap?.javaClass?.getMethod("getValue")?.invoke(snap) } catch (_: Throwable) { null }
    private fun snapChildren(snap: Any?): Iterable<*>? = try { snap?.javaClass?.getMethod("getChildren")?.invoke(snap) as? Iterable<*> } catch (_: Throwable) { null }

    private fun liveListen(ref: Any?, onSnap: (Any?) -> Unit) {
        if (ref == null) return
        try {
            val lCls = Class.forName("com.google.firebase.database.ValueEventListener")
            val proxy = Proxy.newProxyInstance(lCls.classLoader, arrayOf(lCls), InvocationHandler { _, m, args ->
                if (m.name == "onDataChange" && args != null && args.isNotEmpty()) {
                    try { onSnap(args[0]) } catch (_: Throwable) {}
                }
                null
            })
            ref.javaClass.getMethod("addValueEventListener", lCls).invoke(ref, proxy)
        } catch (_: Throwable) {}
    }

    private fun singleListen(ref: Any?, onSnap: (Any?) -> Unit) {
        if (ref == null) return
        try {
            val lCls = Class.forName("com.google.firebase.database.ValueEventListener")
            val proxy = Proxy.newProxyInstance(lCls.classLoader, arrayOf(lCls), InvocationHandler { _, m, args ->
                if (m.name == "onDataChange" && args != null && args.isNotEmpty()) {
                    try { onSnap(args[0]) } catch (_: Throwable) {}
                }
                null
            })
            ref.javaClass.getMethod("addListenerForSingleValueEvent", lCls).invoke(ref, proxy)
        } catch (_: Throwable) {}
    }

    private fun parseRequestMap(m: Map<*, *>): PaymentRequestItem? {
        val reqId = m["reqId"]?.toString().orEmpty()
        if (reqId.isBlank()) return null
        return PaymentRequestItem(
            reqId = reqId,
            uid = m["uid"]?.toString().orEmpty(),
            friendCode = m["friendCode"]?.toString().orEmpty(),
            name = m["name"]?.toString()?.ifBlank { "Student" } ?: "Student",
            email = m["email"]?.toString().orEmpty(),
            plan = NovaPremiumSystem.normalizeTier(m["plan"]?.toString()),
            amount = (m["amount"] as? Number)?.toInt() ?: planPriceInr(m["plan"]?.toString().orEmpty()),
            utr = m["utr"]?.toString().orEmpty(),
            upiUsed = m["upiUsed"]?.toString().orEmpty(),
            status = m["status"]?.toString()?.lowercase(Locale.ENGLISH)?.ifBlank { "pending" } ?: "pending",
            declineReason = m["declineReason"]?.toString().orEmpty(),
            createdAt = (m["createdAt"] as? Number)?.toLong() ?: 0L,
            resolvedAt = (m["resolvedAt"] as? Number)?.toLong() ?: 0L
        )
    }

    // ================= SUBMIT PAYMENT REQUEST + ADMIN & USER LIVE WATCHERS =================

    fun submitPaymentRequest(
        ctx: Context,
        planTier: String,
        utrRaw: String,
        upiUsed: String,
        explicitCode5: String = "",
        explicitName: String = "",
        onDone: (Boolean, String) -> Unit
    ) {
        val cleanTier = NovaPremiumSystem.normalizeTier(planTier)
        if (cleanTier == NovaPremiumSystem.TIER_FREE) {
            onDone(false, "Please choose a valid Premium plan")
            return
        }
        val cleanUtr = utrRaw.filter { it.isDigit() }
        if (cleanUtr.length < 8) {
            onDone(false, "Enter a valid 12-digit UTR / Reference number")
            return
        }
        val app = ctx.applicationContext
        val myUid = NovaFriendZone.resolveMyUid(app)
        val myCode = explicitCode5.filter { it.isDigit() }.takeIf { it.length == 5 } ?: NovaFriendZone.getMyFriendCode(app)
        val user = NovaCloudHub.getCurrentUser()
        val dispName = explicitName.trim().ifBlank {
            try { WidgetRefreshHelper.resolveFullUserName(app, PrefsManager(app)) } catch (_: Throwable) { user?.displayName ?: "Student" }
        }
        val email = user?.email.orEmpty()
        val now = System.currentTimeMillis()
        val reqId = "pay_${myCode}_${now}"
        val amount = planPriceInr(cleanTier)

        ioExec.execute {
            val root = payRootRef()
            if (root == null) {
                mainHandler.post { onDone(false, "Network unavailable — try again") }
                return@execute
            }
            val payload = HashMap<String, Any>().apply {
                put("reqId", reqId)
                put("uid", myUid)
                put("friendCode", myCode)
                put("name", dispName)
                put("email", email)
                put("plan", cleanTier)
                put("amount", amount)
                put("utr", cleanUtr)
                put("upiUsed", upiUsed.trim().ifBlank { "mohammad-arshad.io@ptyes" })
                put("status", "pending")
                put("declineReason", "")
                put("createdAt", now)
                put("resolvedAt", 0L)
            }
            setVal(child(root, reqId), payload)
            mainHandler.post {
                onDone(true, "Payment request sent to Admin! You will get an instant notification once verified.")
            }
        }
    }

    fun startAdminPaymentWatcher(ctx: Context) {
        if (!NovaPremiumSystem.isAdminUser()) return
        val app = ctx.applicationContext
        ensureNotificationChannels(app)
        if (adminWatcherAttached) return
        adminWatcherAttached = true

        ioExec.execute {
            val root = payRootRef() ?: run { adminWatcherAttached = false; return@execute }
            liveListen(root) { snap ->
                val list = ArrayList<PaymentRequestItem>()
                snapChildren(snap)?.forEach { ch ->
                    val m = snapValue(ch) as? Map<*, *> ?: return@forEach
                    parseRequestMap(m)?.let { list.add(it) }
                }
                cachedRequests.clear()
                cachedRequests.addAll(list.sortedByDescending { it.createdAt })
                notifyRequestsChanged()

                // Fire high-priority Android Notification for any unseen pending request!
                val seenSet = (sp(app).getStringSet("admin_seen_pay_reqs", emptySet()) ?: emptySet()).toMutableSet()
                var changed = false
                for (req in list) {
                    if (req.status == "pending" && seenSet.add(req.reqId)) {
                        changed = true
                        postAdminPaymentNotification(app, req)
                    }
                }
                if (changed) {
                    sp(app).edit().putStringSet("admin_seen_pay_reqs", seenSet.takeLast(80).toSet()).apply()
                }
            }
        }
    }

    fun startUserPaymentStatusWatcher(ctx: Context) {
        val app = ctx.applicationContext
        val myUid = NovaFriendZone.resolveMyUid(app)
        val myCode = NovaFriendZone.getMyFriendCode(app)
        if (myUid == userWatcherUid) return
        userWatcherUid = myUid
        ensureNotificationChannels(app)

        ioExec.execute {
            val root = payRootRef() ?: return@execute
            liveListen(root) { snap ->
                val myReqs = ArrayList<PaymentRequestItem>()
                snapChildren(snap)?.forEach { ch ->
                    val m = snapValue(ch) as? Map<*, *> ?: return@forEach
                    val item = parseRequestMap(m) ?: return@forEach
                    if (item.uid == myUid || (myCode.length == 5 && item.friendCode == myCode)) {
                        myReqs.add(item)
                    }
                }
                if (!NovaPremiumSystem.isAdminUser()) {
                    cachedRequests.clear()
                    cachedRequests.addAll(myReqs.sortedByDescending { it.createdAt })
                    notifyRequestsChanged()
                }
                val notified = (sp(app).getStringSet("user_notified_pay_states", emptySet()) ?: emptySet()).toMutableSet()
                var changed = false
                for (r in myReqs) {
                    if (r.status == "approved" || r.status == "declined") {
                        val key = "${r.reqId}:${r.status}"
                        if (notified.add(key)) {
                            changed = true
                            postUserPaymentStatusNotification(app, r)
                            if (r.status == "approved") {
                                NovaPremiumSystem.syncFromCloud(app)
                            }
                        }
                    }
                }
                if (changed) {
                    sp(app).edit().putStringSet("user_notified_pay_states", notified.takeLast(60).toSet()).apply()
                }
            }
        }
    }

    fun approvePaymentRequest(
        ctx: Context,
        req: PaymentRequestItem,
        onDone: (Boolean, String) -> Unit
    ) {
        if (!NovaPremiumSystem.isAdminUser()) {
            onDone(false, "Admin permission required")
            return
        }
        NovaPremiumSystem.adminGrantPlanToUser(
            ctx = ctx,
            targetUid = req.uid,
            targetCode = req.friendCode,
            targetName = req.name,
            planTier = req.plan,
            customSpecialTag = "",
            giftNote = "Payment Approved (UTR ${req.utr})! Welcome to ${NovaPremiumSystem.getPlanDisplayName(req.plan)} Lifetime!"
        ) { ok, grantMsg ->
            if (!ok) {
                onDone(false, grantMsg)
                return@adminGrantPlanToUser
            }
            ioExec.execute {
                val root = payRootRef()
                if (root != null) {
                    val node = child(root, req.reqId)
                    setVal(child(node, "status"), "approved")
                    setVal(child(node, "resolvedAt"), System.currentTimeMillis())
                    setVal(child(node, "resolvedBy"), NovaCloudHub.getCurrentUser()?.email ?: "admin")
                }
                mainHandler.post {
                    onDone(true, "Approved! ${NovaPremiumSystem.getPlanDisplayName(req.plan)} granted to ${req.name} (UID ${req.friendCode})")
                }
            }
        }
    }

    fun declinePaymentRequest(
        ctx: Context,
        req: PaymentRequestItem,
        reason: String,
        onDone: (Boolean, String) -> Unit
    ) {
        if (!NovaPremiumSystem.isAdminUser()) {
            onDone(false, "Admin permission required")
            return
        }
        val cleanReason = reason.trim().ifBlank { "UTR could not be verified — please check and resubmit." }
        ioExec.execute {
            val root = payRootRef()
            if (root == null) {
                mainHandler.post { onDone(false, "Network error") }
                return@execute
            }
            val node = child(root, req.reqId)
            setVal(child(node, "status"), "declined")
            setVal(child(node, "declineReason"), cleanReason)
            setVal(child(node, "resolvedAt"), System.currentTimeMillis())
            setVal(child(node, "resolvedBy"), NovaCloudHub.getCurrentUser()?.email ?: "admin")
            mainHandler.post { onDone(true, "Declined payment request for UID ${req.friendCode}") }
        }
    }

    private fun ensureNotificationChannels(ctx: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        try {
            val nm = ctx.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            if (nm.getNotificationChannel(CHANNEL_ADMIN_PAY) == null) {
                nm.createNotificationChannel(
                    NotificationChannel(CHANNEL_ADMIN_PAY, "Admin Payment Approvals", NotificationManager.IMPORTANCE_HIGH).apply {
                        description = "Instant alerts when a user submits a Premium UPI payment for Approve/Decline"
                    }
                )
            }
            if (nm.getNotificationChannel(CHANNEL_USER_PAY) == null) {
                nm.createNotificationChannel(
                    NotificationChannel(CHANNEL_USER_PAY, "Premium Payment Updates", NotificationManager.IMPORTANCE_HIGH).apply {
                        description = "Instant approval or decline alerts for your NovaMusic Premium plan"
                    }
                )
            }
        } catch (_: Throwable) {}
    }

    private fun postAdminPaymentNotification(ctx: Context, req: PaymentRequestItem) {
        try {
            val nm = ctx.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val openIntent = Intent(ctx, MainActivity::class.java).apply {
                action = Intent.ACTION_VIEW
                data = Uri.parse("novapulse://admin_payments?req=${req.reqId}")
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            }
            val pi = PendingIntent.getActivity(
                ctx, (req.reqId.hashCode() and 0x7FFF), openIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val planLabel = NovaPremiumSystem.getPlanDisplayName(req.plan)
            val notif = NotificationCompat.Builder(ctx, CHANNEL_ADMIN_PAY)
                .setSmallIcon(R.drawable.ic_app_logo)
                .setContentTitle("Approve / Decline • ₹${req.amount} $planLabel")
                .setContentText("${req.name} (UID ${req.friendCode}) • UTR: ${req.utr}")
                .setStyle(
                    NotificationCompat.BigTextStyle().bigText(
                        "${req.name} (UID: ${req.friendCode}) paid ₹${req.amount} for $planLabel.\nUTR: ${req.utr} • UPI: ${req.upiUsed}\nTap to Approve or Decline now."
                    )
                )
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setAutoCancel(true)
                .setContentIntent(pi)
                .build()
            nm.notify(88200 + (req.reqId.hashCode() and 0x0FFF), notif)
        } catch (_: Throwable) {}
    }

    private fun postUserPaymentStatusNotification(ctx: Context, req: PaymentRequestItem) {
        try {
            val nm = ctx.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val openIntent = Intent(ctx, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            }
            val pi = PendingIntent.getActivity(
                ctx, (req.reqId.hashCode() and 0x7FFF) + 9, openIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val planLabel = NovaPremiumSystem.getPlanDisplayName(req.plan)
            val approved = req.status == "approved"
            val title = if (approved) "Payment Approved • $planLabel Live!" else "Payment Declined • $planLabel"
            val body = if (approved) {
                "Your $planLabel Lifetime plan is now active for UID ${req.friendCode}. Open NovaMusic to unbox your Golden Lifafa!"
            } else {
                "UTR ${req.utr} was declined: ${req.declineReason.ifBlank { "Please contact Admin or retry." }}"
            }
            val notif = NotificationCompat.Builder(ctx, CHANNEL_USER_PAY)
                .setSmallIcon(R.drawable.ic_app_logo)
                .setContentTitle(title)
                .setContentText(body)
                .setStyle(NotificationCompat.BigTextStyle().bigText(body))
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setAutoCancel(true)
                .setContentIntent(pi)
                .build()
            nm.notify(89200 + (req.reqId.hashCode() and 0x0FFF), notif)
        } catch (_: Throwable) {}
    }

    // ================= FLAGSHIP LIQUID-GLASS UPGRADE PROMPT (REPLACES UGLY SYSTEM ALERTDIALOG!) =================

    @SuppressLint("ClickableViewAccessibility")
    private fun spring(v: View, scale: Float = 0.94f) {
        v.setOnTouchListener { target, ev ->
            when (ev.actionMasked) {
                MotionEvent.ACTION_DOWN -> target.animate().scaleX(scale).scaleY(scale).setDuration(70L).start()
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> target.animate().scaleX(1f).scaleY(1f).setDuration(190L).setInterpolator(OvershootInterpolator(1.7f)).start()
            }
            false
        }
    }

    fun showPremiumUpgradeSheet(
        activity: Activity,
        featureTitle: String,
        reason: String,
        recommendedTier: String = NovaPremiumSystem.TIER_PLUS,
        onOpenPlans: () -> Unit
    ) {
        val d = activity.resources.displayMetrics.density
        fun dp(v: Int): Int = (v * d).toInt()

        val normTier = NovaPremiumSystem.normalizeTier(recommendedTier).let {
            if (it == NovaPremiumSystem.TIER_FREE) NovaPremiumSystem.TIER_PLUS else it
        }
        val planMeta = ALL_PLANS.firstOrNull { it.id == normTier } ?: ALL_PLANS[1]
        val acc = Color.parseColor(planMeta.accentHex)

        val dlg = Dialog(activity)
        dlg.requestWindowFeature(Window.FEATURE_NO_TITLE)

        val sheet = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            background = GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                intArrayOf(Color.parseColor("#FC151B28"), Color.parseColor("#FE090B12"))
            ).apply {
                val r = dp(28).toFloat()
                cornerRadii = floatArrayOf(r, r, r, r, 0f, 0f, 0f, 0f)
                setStroke(dp(1), Color.argb(135, Color.red(acc), Color.green(acc), Color.blue(acc)))
            }
            setPadding(dp(20), dp(12), dp(20), dp(24))
            layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        }

        // Top Handle Bar
        sheet.addView(View(activity).apply {
            layoutParams = LinearLayout.LayoutParams(dp(44), dp(4)).apply {
                gravity = Gravity.CENTER_HORIZONTAL; bottomMargin = dp(16)
            }
            background = GradientDrawable().apply { cornerRadius = dp(3).toFloat(); setColor(Color.parseColor("#55FFFFFF")) }
        })

        // Glowing Badge Row
        val badgeRow = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(12) }
        }
        val sealBox = FrameLayout(activity).apply {
            layoutParams = LinearLayout.LayoutParams(dp(44), dp(44)).apply { marginEnd = dp(12) }
            background = GradientDrawable().apply {
                cornerRadius = dp(14).toFloat()
                setColor(Color.argb(38, Color.red(acc), Color.green(acc), Color.blue(acc)))
                setStroke(dp(1), Color.argb(120, Color.red(acc), Color.green(acc), Color.blue(acc)))
            }
            val badgeDr = NovaPremiumSystem.createVerifiedBadgeDrawable(normTier)
            if (badgeDr != null) {
                addView(ImageView(activity).apply {
                    layoutParams = FrameLayout.LayoutParams(dp(24), dp(24), Gravity.CENTER)
                    setImageDrawable(badgeDr)
                })
            }
        }
        val headCol = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL; layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f) }
        headCol.addView(TextView(activity).apply {
            text = "${planMeta.name.uppercase(Locale.ENGLISH)}  •  ${planMeta.priceTag} LIFETIME"
            setTextColor(acc); textSize = 10f; setTypeface(null, Typeface.BOLD); letterSpacing = 0.12f
        })
        headCol.addView(TextView(activity).apply {
            text = featureTitle
            setTextColor(Color.WHITE); textSize = 20f; setTypeface(null, Typeface.BOLD)
            setPadding(0, dp(2), 0, 0)
        })
        badgeRow.addView(sealBox); badgeRow.addView(headCol)
        sheet.addView(badgeRow)

        sheet.addView(TextView(activity).apply {
            text = reason
            setTextColor(Color.parseColor("#CBD5E1")); textSize = 13.4f
            setLineSpacing(dp(3).toFloat(), 1.15f)
            setPadding(0, 0, 0, dp(14))
        })

        // Highlights Box
        val hlBox = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            background = GradientDrawable().apply {
                cornerRadius = dp(16).toFloat()
                setColor(Color.parseColor("#14FFFFFF"))
                setStroke(dp(1), Color.parseColor("#22FFFFFF"))
            }
            setPadding(dp(14), dp(11), dp(14), dp(11))
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(16) }
        }
        for (h in planMeta.highlights) {
            val row = LinearLayout(activity).apply {
                orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                setPadding(0, dp(3), 0, dp(3))
            }
            row.addView(View(activity).apply {
                layoutParams = LinearLayout.LayoutParams(dp(6), dp(6)).apply { marginEnd = dp(9) }
                background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(acc) }
            })
            row.addView(TextView(activity).apply { text = h; setTextColor(Color.WHITE); textSize = 12.2f })
            hlBox.addView(row)
        }
        sheet.addView(hlBox)

        // Action Row: Not Now + View Plans & Buy
        val btnRow = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL }
        val btnLater = TextView(activity).apply {
            text = "Not Now"; setTextColor(Color.parseColor("#9DA3B4")); textSize = 13f; setTypeface(null, Typeface.BOLD); gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                cornerRadius = dp(16).toFloat(); setColor(Color.parseColor("#1DFFFFFF")); setStroke(dp(1), Color.parseColor("#24FFFFFF"))
            }
            setPadding(dp(14), dp(13), dp(14), dp(13))
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 0.85f).apply { marginEnd = dp(10) }
            setOnClickListener { dlg.dismiss() }
        }
        val btnUpgrade = TextView(activity).apply {
            text = "Buy ${planMeta.name} (${planMeta.priceTag})"
            setTextColor(Color.parseColor("#080A10")); textSize = 13.5f; setTypeface(null, Typeface.BOLD); gravity = Gravity.CENTER
            background = GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT,
                intArrayOf(acc, Color.parseColor("#FFFFFF"))
            ).apply { cornerRadius = dp(16).toFloat() }
            setPadding(dp(14), dp(13), dp(14), dp(13))
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.45f)
            setOnClickListener {
                dlg.dismiss()
                onOpenPlans()
            }
        }
        spring(btnLater, 0.94f); spring(btnUpgrade, 0.94f)
        btnRow.addView(btnLater); btnRow.addView(btnUpgrade)
        sheet.addView(btnRow)

        dlg.setContentView(sheet)
        dlg.window?.apply {
            setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
            setGravity(Gravity.BOTTOM)
            setLayout(WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.WRAP_CONTENT)
            setDimAmount(0.72f)
        }
        dlg.show()
        sheet.translationY = dp(220).toFloat(); sheet.alpha = 0f
        sheet.animate().translationY(0f).alpha(1f).setDuration(220L).setInterpolator(DecelerateInterpolator()).start()
    }

    // ================= FLAGSHIP PREMIUM PLANS & BUY NOW WINDOW (AUTO-UID + RANDOM UPI WEB CHECKOUT!) =================

    fun openPremiumPlansAndBuySheet(
        activity: Activity,
        initialTier: String = NovaPremiumSystem.TIER_PRO,
        onUpdated: () -> Unit = {},
        onOpenAdminGrant: (() -> Unit)? = null,
        onOpenAdminApprovals: (() -> Unit)? = null
    ) {
        val d = activity.resources.displayMetrics.density
        fun dp(v: Int): Int = (v * d).toInt()

        val curPlan = NovaPremiumSystem.getMusicPlan(activity)
        val myCode = NovaFriendZone.getMyFriendCode(activity)
        var selectedPlanId = NovaPremiumSystem.normalizeTier(initialTier).let {
            if (it == NovaPremiumSystem.TIER_FREE) NovaPremiumSystem.TIER_PRO else it
        }

        val dlg = Dialog(activity)
        dlg.requestWindowFeature(Window.FEATURE_NO_TITLE)
        val sheetH = (activity.resources.displayMetrics.heightPixels * 0.90f).toInt()

        val root = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            background = GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                intArrayOf(Color.parseColor("#FC131824"), Color.parseColor("#FE080A10"))
            ).apply {
                val r = dp(28).toFloat()
                cornerRadii = floatArrayOf(r, r, r, r, 0f, 0f, 0f, 0f)
                setStroke(dp(1), Color.parseColor("#38FFFFFF"))
            }
            setPadding(dp(18), dp(10), dp(18), dp(16))
            layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, sheetH)
        }

        root.addView(View(activity).apply {
            layoutParams = LinearLayout.LayoutParams(dp(44), dp(4)).apply { gravity = Gravity.CENTER_HORIZONTAL; bottomMargin = dp(10) }
            background = GradientDrawable().apply { cornerRadius = dp(3).toFloat(); setColor(Color.parseColor("#55FFFFFF")) }
        })

        // Header
        val head = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(12) }
        }
        val hCol = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL; layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f) }
        hCol.addView(TextView(activity).apply {
            text = "NovaMusic Premium"
            setTextColor(Color.WHITE); textSize = 20.5f; setTypeface(null, Typeface.BOLD)
        })
        hCol.addView(TextView(activity).apply {
            text = "Current: ${NovaPremiumSystem.getPlanDisplayName(curPlan)}  •  UID: $myCode"
            setTextColor(Color.parseColor("#38BDF8")); textSize = 11.5f; setTypeface(null, Typeface.BOLD)
        })
        val btnClose = TextView(activity).apply {
            text = "X"; setTextColor(Color.WHITE); textSize = 14f; setTypeface(null, Typeface.BOLD); gravity = Gravity.CENTER
            background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(Color.parseColor("#22FFFFFF")) }
            layoutParams = LinearLayout.LayoutParams(dp(34), dp(34))
            setOnClickListener { dlg.dismiss() }
        }
        head.addView(hCol); head.addView(btnClose)
        root.addView(head)

        val sc = ScrollView(activity).apply {
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f)
            isVerticalScrollBarEnabled = false; overScrollMode = View.OVER_SCROLL_NEVER
        }
        val body = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL; setPadding(0, 0, 0, dp(10)) }
        sc.addView(body)
        root.addView(sc)

        // Sticky Bottom Buy CTA Container
        val buyBar = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(8) }
        }
        val btnBuyNow = TextView(activity).apply {
            textSize = 14.2f; setTypeface(null, Typeface.BOLD); gravity = Gravity.CENTER
            setPadding(dp(16), dp(14), dp(16), dp(14))
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        }
        spring(btnBuyNow, 0.95f)

        val subActRow = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(8) }
        }
        val btnSubmitUtr = TextView(activity).apply {
            text = "Already Paid? Submit UTR"
            setTextColor(Color.parseColor("#BAE6FD")); textSize = 11.8f; setTypeface(null, Typeface.BOLD); gravity = Gravity.CENTER
            background = GradientDrawable().apply { cornerRadius = dp(13).toFloat(); setColor(Color.parseColor("#1D38BDF8")); setStroke(dp(1), Color.parseColor("#4438BDF8")) }
            setPadding(dp(12), dp(9), dp(12), dp(9))
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            setOnClickListener {
                showInAppUtrSubmitDialog(activity, selectedPlanId)
            }
        }
        spring(btnSubmitUtr, 0.95f)
        subActRow.addView(btnSubmitUtr)

        if (NovaPremiumSystem.isAdminUser()) {
            val btnAdminRow = TextView(activity).apply {
                val pCnt = getPendingCountForAdmin()
                text = if (pCnt > 0) "Approvals ($pCnt)" else "Admin Grant"
                setTextColor(Color.parseColor("#0B0C10")); textSize = 11.5f; setTypeface(null, Typeface.BOLD); gravity = Gravity.CENTER
                background = GradientDrawable().apply { cornerRadius = dp(13).toFloat(); setColor(Color.parseColor("#FACC15")) }
                setPadding(dp(12), dp(9), dp(12), dp(9))
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { marginStart = dp(8) }
                setOnClickListener {
                    dlg.dismiss()
                    if (pCnt > 0 && onOpenAdminApprovals != null) onOpenAdminApprovals()
                    else onOpenAdminGrant?.invoke()
                }
            }
            spring(btnAdminRow, 0.94f)
            subActRow.addView(btnAdminRow)
        }

        buyBar.addView(btnBuyNow)
        buyBar.addView(subActRow)
        root.addView(buyBar)

        fun renderPlans() {
            body.removeAllViews()
            val selPlan = ALL_PLANS.firstOrNull { it.id == selectedPlanId } ?: ALL_PLANS[2]
            val selAcc = Color.parseColor(selPlan.accentHex)

            btnBuyNow.text = "Buy ${selPlan.name} • ${selPlan.priceTag} (Auto UPI QR)"
            btnBuyNow.setTextColor(Color.parseColor("#080A10"))
            btnBuyNow.background = GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT,
                intArrayOf(selAcc, Color.parseColor("#F8FAFC"))
            ).apply { cornerRadius = dp(18).toFloat() }
            btnBuyNow.setOnClickListener {
                it.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                launchWebCheckout(activity, selPlan.id)
            }

            // Auto-UID Live Card
            val uidBanner = LinearLayout(activity).apply {
                orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                background = GradientDrawable().apply {
                    cornerRadius = dp(15).toFloat(); setColor(Color.parseColor("#16FFFFFF")); setStroke(dp(1), Color.parseColor("#28FFFFFF"))
                }
                setPadding(dp(13), dp(10), dp(11), dp(10))
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(12) }
            }
            val uCol = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL; layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f) }
            uCol.addView(TextView(activity).apply {
                text = "AUTO-LINKED UID: $myCode"
                setTextColor(Color.WHITE); textSize = 12f; setTypeface(Typeface.MONOSPACE, Typeface.BOLD)
            })
            uCol.addView(TextView(activity).apply {
                text = "Your UID & Plan auto-fill on UPI checkout — zero typing!"
                setTextColor(Color.parseColor("#9DA3B4")); textSize = 10.5f
            })
            val btnCp = TextView(activity).apply {
                text = "Copy"; setTextColor(Color.parseColor("#1ED760")); textSize = 11f; setTypeface(null, Typeface.BOLD)
                background = GradientDrawable().apply { cornerRadius = dp(10).toFloat(); setColor(Color.parseColor("#201ED760")) }
                setPadding(dp(10), dp(6), dp(10), dp(6))
                setOnClickListener {
                    val cm = activity.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    cm.setPrimaryClip(ClipData.newPlainText("NovaPulse UID", myCode))
                    Toast.makeText(activity, "Copied UID: $myCode", Toast.LENGTH_SHORT).show()
                }
            }
            uidBanner.addView(uCol); uidBanner.addView(btnCp)
            body.addView(uidBanner)

            // 4 Interactive Plan Cards
            for (p in ALL_PLANS) {
                val isSel = p.id == selectedPlanId
                val isOwned = curPlan == p.id
                val acc = Color.parseColor(p.accentHex)
                val card = LinearLayout(activity).apply {
                    orientation = LinearLayout.VERTICAL
                    background = GradientDrawable(
                        GradientDrawable.Orientation.TL_BR,
                        if (isSel) {
                            intArrayOf(Color.argb(56, Color.red(acc), Color.green(acc), Color.blue(acc)), Color.parseColor("#F0141720"))
                        } else {
                            intArrayOf(Color.parseColor("#E6161A25"), Color.parseColor("#F010131C"))
                        }
                    ).apply {
                        cornerRadius = dp(20).toFloat()
                        setStroke(dp(if (isSel) 2 else 1), if (isSel) acc else Color.parseColor("#24FFFFFF"))
                    }
                    setPadding(dp(15), dp(13), dp(15), dp(13))
                    layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(10) }
                    setOnClickListener {
                        selectedPlanId = p.id
                        renderPlans()
                    }
                }
                spring(card, 0.97f)

                val topR = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
                val badgeDr = NovaPremiumSystem.createVerifiedBadgeDrawable(p.id)
                if (badgeDr != null) {
                    topR.addView(ImageView(activity).apply {
                        layoutParams = LinearLayout.LayoutParams(dp(22), dp(22)).apply { marginEnd = dp(9) }
                        setImageDrawable(badgeDr)
                    })
                }
                val tCol = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL; layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f) }
                val titleLine = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
                titleLine.addView(TextView(activity).apply {
                    text = p.name; setTextColor(Color.WHITE); textSize = 16.5f; setTypeface(null, Typeface.BOLD)
                })
                titleLine.addView(TextView(activity).apply {
                    text = if (isOwned) "ACTIVE" else p.badge
                    setTextColor(if (isOwned) Color.parseColor("#080A10") else acc)
                    textSize = 8.6f; setTypeface(null, Typeface.BOLD); letterSpacing = 0.08f
                    background = GradientDrawable().apply {
                        cornerRadius = dp(7).toFloat()
                        setColor(if (isOwned) Color.parseColor("#1ED760") else Color.argb(34, Color.red(acc), Color.green(acc), Color.blue(acc)))
                    }
                    setPadding(dp(7), dp(3), dp(7), dp(3))
                    layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { marginStart = dp(8) }
                })
                tCol.addView(titleLine)
                topR.addView(tCol)

                val priceCol = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.END }
                priceCol.addView(TextView(activity).apply {
                    text = p.priceTag; setTextColor(acc); textSize = 20f; setTypeface(null, Typeface.BOLD)
                })
                priceCol.addView(TextView(activity).apply {
                    text = "LIFETIME"; setTextColor(Color.parseColor("#9DA3B4")); textSize = 8.5f; setTypeface(null, Typeface.BOLD); letterSpacing = 0.10f
                })
                topR.addView(priceCol)
                card.addView(topR)

                // Compact Highlights
                val hlWrap = LinearLayout(activity).apply {
                    orientation = LinearLayout.VERTICAL
                    setPadding(0, dp(8), 0, 0)
                }
                for (h in p.highlights) {
                    hlWrap.addView(TextView(activity).apply {
                        text = "•  $h"
                        setTextColor(if (isSel) Color.parseColor("#F1F5F9") else Color.parseColor("#9DA3B4"))
                        textSize = 11.8f; setPadding(0, dp(2), 0, dp(2))
                    })
                }
                card.addView(hlWrap)
                body.addView(card)
            }
        }

        renderPlans()
        dlg.setContentView(root)
        dlg.window?.apply {
            setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
            setGravity(Gravity.BOTTOM)
            setLayout(WindowManager.LayoutParams.MATCH_PARENT, sheetH)
            setDimAmount(0.75f)
        }
        dlg.show()
        root.translationY = dp(260).toFloat(); root.alpha = 0f
        root.animate().translationY(0f).alpha(1f).setDuration(230L).setInterpolator(DecelerateInterpolator()).start()
    }

    fun showInAppUtrSubmitDialog(activity: Activity, planTier: String) {
        val d = activity.resources.displayMetrics.density
        fun dp(v: Int): Int = (v * d).toInt()
        val cleanTier = NovaPremiumSystem.normalizeTier(planTier).let {
            if (it == NovaPremiumSystem.TIER_FREE) NovaPremiumSystem.TIER_PRO else it
        }
        val myCode = NovaFriendZone.getMyFriendCode(activity)
        val price = planPriceInr(cleanTier)
        val planName = NovaPremiumSystem.getPlanDisplayName(cleanTier)

        val box = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(14), dp(20), dp(6))
        }
        box.addView(TextView(activity).apply {
            text = "Plan: $planName (₹$price Lifetime)\nYour Auto-Fetched UID: $myCode"
            textSize = 12.5f; setTypeface(null, Typeface.BOLD); setPadding(0, 0, 0, dp(10))
        })
        val etUtr = EditText(activity).apply {
            hint = "Enter 12-digit UPI UTR / Ref Number"
            inputType = android.text.InputType.TYPE_CLASS_NUMBER
            setSingleLine(true)
        }
        val etUpi = EditText(activity).apply {
            hint = "UPI ID paid to (optional)"
            setText("mohammad-arshad.io@ptyes")
            setSingleLine(true)
        }
        box.addView(etUtr)
        box.addView(etUpi)

        AlertDialog.Builder(activity)
            .setTitle("Submit Payment for Approval")
            .setView(box)
            .setPositiveButton("Send to Admin") { _, _ ->
                submitPaymentRequest(
                    ctx = activity,
                    planTier = cleanTier,
                    utrRaw = etUtr.text.toString(),
                    upiUsed = etUpi.text.toString()
                ) { ok, msg ->
                    Toast.makeText(activity, msg, Toast.LENGTH_LONG).show()
                }
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    // ================= ADMIN PAYMENT APPROVALS OVERLAY (APPROVE / DECLINE + CHECKOUT URL) =================

    fun buildAdminPaymentApprovalsOverlay(
        activity: Activity,
        rootFrame: FrameLayout,
        insertBefore: View,
        makeBackBtn: (() -> Unit) -> View,
        onPremiumChanged: () -> Unit,
        onClose: () -> Unit
    ): Pair<FrameLayout, () -> Unit> {
        val d = activity.resources.displayMetrics.density
        fun dp(v: Int): Int = (v * d).toInt()
        val timeFmt = SimpleDateFormat("d MMM • hh:mm a", Locale.ENGLISH)
        var filterStatus = "pending"

        val overlay = FrameLayout(activity).apply {
            layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
            setBackgroundColor(Color.parseColor("#FF060912"))
            visibility = View.GONE
            isClickable = true; isFocusable = true
        }

        val col = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(14), dp(26), dp(14), dp(18))
            layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
        }

        val topRow = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(48))
        }
        topRow.addView(makeBackBtn { onClose() })
        val headCol = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginStart = dp(10) }
        }
        headCol.addView(TextView(activity).apply {
            text = "PAYMENT APPROVALS"; setTextColor(Color.parseColor("#FACC15")); textSize = 14f; setTypeface(null, Typeface.BOLD); letterSpacing = 0.09f
        })
        headCol.addView(TextView(activity).apply {
            text = "1-Tap Approve (Auto-Grant) or Decline User UPI Proofs"; setTextColor(Color.parseColor("#9DA3B4")); textSize = 10.5f
        })
        topRow.addView(headCol)
        col.addView(topRow)

        // Editable Checkout HTML URL Bar
        val urlRow = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(10); bottomMargin = dp(10) }
        }
        val etUrl = EditText(activity).apply {
            setText(getCheckoutBaseUrl(activity))
            hint = "Hosted novamusic-premium.html URL"
            setTextColor(Color.WHITE); setHintTextColor(Color.parseColor("#64748B")); textSize = 11.5f; setSingleLine(true)
            background = GradientDrawable().apply { cornerRadius = dp(12).toFloat(); setColor(Color.parseColor("#161A26")); setStroke(dp(1), Color.parseColor("#28FFFFFF")) }
            setPadding(dp(11), dp(8), dp(11), dp(8))
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp(7) }
        }
        val btnSaveUrl = TextView(activity).apply {
            text = "Save URL"; setTextColor(Color.parseColor("#080A10")); textSize = 11f; setTypeface(null, Typeface.BOLD)
            background = GradientDrawable().apply { cornerRadius = dp(12).toFloat(); setColor(Color.parseColor("#38BDF8")) }
            setPadding(dp(11), dp(9), dp(11), dp(9))
            setOnClickListener {
                setCheckoutBaseUrl(activity, etUrl.text.toString())
                Toast.makeText(activity, "Checkout URL synced globally!", Toast.LENGTH_SHORT).show()
            }
        }
        urlRow.addView(etUrl); urlRow.addView(btnSaveUrl)
        col.addView(urlRow)

        // Filter Chips: Pending | Approved | Declined
        val chipRow = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(10) }
        }
        val chipBtns = LinkedHashMap<String, TextView>()
        val listScroll = ScrollView(activity).apply {
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f)
            isVerticalScrollBarEnabled = false; overScrollMode = View.OVER_SCROLL_NEVER
        }
        val listCol = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL }
        listScroll.addView(listCol)

        lateinit var renderList: () -> Unit
        renderList = {
            for ((k, tv) in chipBtns) {
                val sel = k == filterStatus
                tv.setTextColor(if (sel) Color.parseColor("#080A10") else Color.parseColor("#CBD5E1"))
                tv.background = GradientDrawable().apply {
                    cornerRadius = dp(14).toFloat()
                    setColor(if (sel) Color.parseColor("#FACC15") else Color.parseColor("#161A26"))
                    if (!sel) setStroke(dp(1), Color.parseColor("#24FFFFFF"))
                }
            }
            listCol.removeAllViews()
            val items = getCachedPaymentRequests().filter { it.status == filterStatus }
            if (items.isEmpty()) {
                listCol.addView(TextView(activity).apply {
                    text = "No $filterStatus payment requests right now."
                    setTextColor(Color.parseColor("#9DA3B4")); textSize = 13f; gravity = Gravity.CENTER; setPadding(dp(12), dp(28), dp(12), dp(28))
                })
            } else {
                for (req in items) {
                    val acc = NovaPremiumSystem.getPlanAccentColor(req.plan)
                    val card = LinearLayout(activity).apply {
                        orientation = LinearLayout.VERTICAL
                        background = GradientDrawable().apply {
                            cornerRadius = dp(18).toFloat()
                            setColor(Color.parseColor("#141824"))
                            setStroke(dp(1), Color.argb(95, Color.red(acc), Color.green(acc), Color.blue(acc)))
                        }
                        setPadding(dp(14), dp(12), dp(14), dp(12))
                        layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(10) }
                    }
                    val topLine = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
                    val info = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL; layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f) }
                    info.addView(TextView(activity).apply {
                        text = "${req.name}  •  UID ${req.friendCode}"
                        setTextColor(Color.WHITE); textSize = 14.5f; setTypeface(null, Typeface.BOLD)
                    })
                    info.addView(TextView(activity).apply {
                        text = "${NovaPremiumSystem.getPlanDisplayName(req.plan)} (₹${req.amount})  •  ${if (req.createdAt > 0L) timeFmt.format(Date(req.createdAt)) else "Now"}"
                        setTextColor(acc); textSize = 11.5f; setTypeface(null, Typeface.BOLD)
                    })
                    topLine.addView(info)
                    card.addView(topLine)

                    val utrRow = LinearLayout(activity).apply {
                        orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                        background = GradientDrawable().apply { cornerRadius = dp(10).toFloat(); setColor(Color.parseColor("#1AFFFFFF")) }
                        setPadding(dp(10), dp(7), dp(10), dp(7))
                        layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(8) }
                        setOnClickListener {
                            val cm = activity.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            cm.setPrimaryClip(ClipData.newPlainText("UTR", req.utr))
                            Toast.makeText(activity, "Copied UTR: ${req.utr}", Toast.LENGTH_SHORT).show()
                        }
                    }
                    utrRow.addView(TextView(activity).apply {
                        text = "UTR: ${req.utr}  •  ${req.upiUsed}"
                        setTextColor(Color.parseColor("#E2E8F0")); textSize = 11f; setTypeface(Typeface.MONOSPACE, Typeface.BOLD)
                        maxLines = 1; ellipsize = TextUtils.TruncateAt.END
                        layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                    })
                    utrRow.addView(TextView(activity).apply { text = "COPY"; setTextColor(Color.parseColor("#38BDF8")); textSize = 9.5f; setTypeface(null, Typeface.BOLD) })
                    card.addView(utrRow)

                    if (req.status == "pending") {
                        val actRow = LinearLayout(activity).apply {
                            orientation = LinearLayout.HORIZONTAL
                            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(10) }
                        }
                        val btnApp = TextView(activity).apply {
                            text = "Approve & Grant"; setTextColor(Color.parseColor("#080A10")); textSize = 12.2f; setTypeface(null, Typeface.BOLD); gravity = Gravity.CENTER
                            background = GradientDrawable().apply { cornerRadius = dp(13).toFloat(); setColor(Color.parseColor("#1ED760")) }
                            setPadding(dp(10), dp(10), dp(10), dp(10))
                            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.3f).apply { marginEnd = dp(8) }
                            setOnClickListener {
                                approvePaymentRequest(activity, req) { ok, msg ->
                                    Toast.makeText(activity, msg, Toast.LENGTH_LONG).show()
                                    if (ok) { onPremiumChanged(); renderList() }
                                }
                            }
                        }
                        val btnDec = TextView(activity).apply {
                            text = "Decline"; setTextColor(Color.parseColor("#FCA5A5")); textSize = 12f; setTypeface(null, Typeface.BOLD); gravity = Gravity.CENTER
                            background = GradientDrawable().apply { cornerRadius = dp(13).toFloat(); setColor(Color.parseColor("#2B7F1D1D")); setStroke(dp(1), Color.parseColor("#77EF4444")) }
                            setPadding(dp(10), dp(10), dp(10), dp(10))
                            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 0.9f)
                            setOnClickListener {
                                val etR = EditText(activity).apply { hint = "Reason (e.g. UTR not found)"; setSingleLine(true) }
                                AlertDialog.Builder(activity)
                                    .setTitle("Decline Payment?")
                                    .setView(etR)
                                    .setPositiveButton("Decline") { _, _ ->
                                        declinePaymentRequest(activity, req, etR.text.toString()) { ok, msg ->
                                            Toast.makeText(activity, msg, Toast.LENGTH_LONG).show()
                                            if (ok) renderList()
                                        }
                                    }
                                    .setNegativeButton("Cancel", null)
                                    .show()
                            }
                        }
                        spring(btnApp, 0.94f); spring(btnDec, 0.94f)
                        actRow.addView(btnApp); actRow.addView(btnDec)
                        card.addView(actRow)
                    } else if (req.status == "declined" && req.declineReason.isNotBlank()) {
                        card.addView(TextView(activity).apply {
                            text = "Reason: ${req.declineReason}"
                            setTextColor(Color.parseColor("#FCA5A5")); textSize = 11f; setPadding(0, dp(6), 0, 0)
                        })
                    }
                    listCol.addView(card)
                }
            }
        }

        for ((k, lbl) in listOf("pending" to "Pending", "approved" to "Approved", "declined" to "Declined")) {
            val tv = TextView(activity).apply {
                text = lbl; textSize = 11.8f; setTypeface(null, Typeface.BOLD); gravity = Gravity.CENTER
                setPadding(dp(12), dp(8), dp(12), dp(8))
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                    if (k != "declined") marginEnd = dp(7)
                }
                setOnClickListener { filterStatus = k; renderList() }
            }
            chipBtns[k] = tv
            chipRow.addView(tv)
        }
        col.addView(chipRow)
        col.addView(listScroll)
        overlay.addView(col)

        addRequestsListener {
            if (overlay.visibility == View.VISIBLE) renderList()
        }

        val idx = rootFrame.indexOfChild(insertBefore).coerceAtLeast(0)
        rootFrame.addView(overlay, idx)
        return overlay to {
            startAdminPaymentWatcher(activity)
            etUrl.setText(getCheckoutBaseUrl(activity))
            renderList()
        }
    }
}
