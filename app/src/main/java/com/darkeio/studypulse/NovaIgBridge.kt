package com.darkeio.studypulse

import android.annotation.SuppressLint
import android.app.Activity
import android.app.Dialog
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.SweepGradient
import android.graphics.Typeface
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.GradientDrawable
import android.os.Handler
import android.os.Looper
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.Window
import android.view.WindowManager
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.ValueEventListener
import org.json.JSONArray
import org.json.JSONObject
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors

/**
 * NovaIgBridge v1.0 — Auto-Detect Instagram Link -> Cute Animated Processing -> In-Place Photo / Album / Reel Morph
 * - Multi-Key RapidAPI Auto-Rotation & Failover (auto-switches key on HTTP 429 / 403 / timeout)
 * - Remote Firebase RTDB Sync (`novapulse_global_config/ig_api_config`) + In-App Menu Config Studio
 * - Zero-Alloc 144Hz Animated Processing View (`IgProcessingBadgeView`)
 */
object NovaIgBridge {

    data class IgMediaItem(
        val type: String, // "IMAGE" | "VIDEO"
        val url: String,
        val thumbnailUrl: String = "",
        val sizeBytes: Long = 0L
    )

    data class IgResolveResult(
        val ok: Boolean,
        val mediaType: String = "", // "IMAGE" | "VIDEO" | "ALBUM"
        val items: List<IgMediaItem> = emptyList(),
        val caption: String = "",
        val author: String = "",
        val error: String = ""
    )

    data class IgApiConfig(
        val endpointUrl: String = "https://ig-downloader-api.p.rapidapi.com/api/v2/instagram/links",
        val rapidApiHost: String = "ig-downloader-api.p.rapidapi.com",
        val apiKeys: List<String> = emptyList(),
        val enabled: Boolean = true
    )

    private const val PREFS_NAME = "novapulse_ig_bridge_v1"
    private val mainHandler = Handler(Looper.getMainLooper())
    private val igExec = Executors.newFixedThreadPool(3)
    val igProcessingMsgIds: MutableSet<String> = ConcurrentHashMap.newKeySet<String>()
    private val keyCooldownUntil = ConcurrentHashMap<String, Long>()
    @Volatile private var cachedConfig: IgApiConfig? = null
    @Volatile private var cloudSyncAttached = false

    fun formatStatusLabel(ctx: Context): String {
        val c = getConfig(ctx)
        return when {
            !c.enabled -> "Disabled"
            c.apiKeys.isEmpty() -> "No Keys Set (Tap to Add)"
            else -> "Active • ${c.apiKeys.size} Key${if (c.apiKeys.size == 1) "" else "s"} (Auto-Rotate)"
        }
    }

    private val IG_URL_RX = Regex(
        """https?://(?:www\.|m\.)?(?:instagram\.com|instagr\.am)/(?:reel|reels|p|tv|stories)/[A-Za-z0-9._/?=&%-]+""",
        RegexOption.IGNORE_CASE
    )

    fun extractInstagramUrl(text: String): String? {
        val m = IG_URL_RX.find(text.trim()) ?: return null
        return m.value.trimEnd('.', ',', ')', ']', '!', '?')
    }

    fun isPureInstagramLinkMessage(text: String): Boolean {
        val trimmed = text.trim()
        val hit = extractInstagramUrl(trimmed) ?: return false
        return trimmed.length <= hit.length + 12
    }

    private val IG_SC_RX = Regex(
        """/(?:reel|reels|p|tv|stories/[^/]+)/([A-Za-z0-9_-]{5,32})""",
        RegexOption.IGNORE_CASE
    )

    fun extractShortcodeKey(igUrl: String): String {
        val m = IG_SC_RX.find(igUrl)
        val raw = m?.groupValues?.getOrNull(1)?.trim().orEmpty()
        if (raw.length >= 5) return raw.replace(Regex("[^A-Za-z0-9_-]"), "").take(28)
        return try {
            val md = java.security.MessageDigest.getInstance("SHA-256").digest(igUrl.toByteArray(Charsets.UTF_8))
            md.take(8).joinToString("") { "%02x".format(it.toInt() and 0xFF) }
        } catch (_: Throwable) {
            (igUrl.hashCode().toLong() and 0xFFFFFFFFL).toString(16)
        }
    }

    private fun probeContentLengthBytes(urlStr: String): Long {
        if (!urlStr.startsWith("http")) return 0L
        var conn: HttpURLConnection? = null
        return try {
            conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                requestMethod = "HEAD"
                connectTimeout = 2_800
                readTimeout = 2_800
                instanceFollowRedirects = true
                setRequestProperty("User-Agent", "Mozilla/5.0")
            }
            val code = conn.responseCode
            if (code in 200..299) {
                val len = conn.contentLengthLong
                if (len > 0L) len else (conn.getHeaderField("Content-Length")?.trim()?.toLongOrNull() ?: 0L)
            } else 0L
        } catch (_: Throwable) {
            0L
        } finally {
            try { conn?.disconnect() } catch (_: Throwable) {}
        }
    }

    // ================= CONFIG & FIREBASE RTDB REMOTE SYNC =================

    private fun prefs(ctx: Context) =
        ctx.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun getConfig(ctx: Context): IgApiConfig {
        cachedConfig?.let { return it }
        val sp = prefs(ctx)
        val url = sp.getString("endpoint_url", "https://ig-downloader-api.p.rapidapi.com/api/v2/instagram/links")
            .orEmpty().trim().ifBlank { "https://ig-downloader-api.p.rapidapi.com/api/v2/instagram/links" }
        val host = sp.getString("rapid_host", "ig-downloader-api.p.rapidapi.com")
            .orEmpty().trim().ifBlank { extractHostFromUrl(url) }
        val keysRaw = sp.getString("api_keys_raw", "").orEmpty()
        val enabled = sp.getBoolean("enabled", true)
        val cfg = IgApiConfig(url, host, parseKeys(keysRaw), enabled)
        cachedConfig = cfg
        return cfg
    }

    fun saveConfigLocalAndCloud(
        ctx: Context,
        endpointUrl: String,
        rapidApiHost: String,
        keysRaw: String,
        enabled: Boolean,
        syncToCloud: Boolean = true,
        onDone: ((Boolean, String) -> Unit)? = null
    ) {
        val cleanUrl = endpointUrl.trim()
        val cleanHost = rapidApiHost.trim().ifBlank { extractHostFromUrl(cleanUrl) }
        val keys = parseKeys(keysRaw)
        val cfg = IgApiConfig(cleanUrl, cleanHost, keys, enabled)
        cachedConfig = cfg
        keyCooldownUntil.clear()

        prefs(ctx).edit()
            .putString("endpoint_url", cleanUrl)
            .putString("rapid_host", cleanHost)
            .putString("api_keys_raw", keys.joinToString("\n"))
            .putBoolean("enabled", enabled)
            .apply()

        if (!syncToCloud) {
            onDone?.invoke(true, "Saved locally (${keys.size} keys)")
            return
        }
        try {
            val ref = FirebaseDatabase.getInstance()
                .getReference("novapulse_global_config")
                .child("ig_api_config")
            val map = hashMapOf<String, Any>(
                "endpointUrl" to cleanUrl,
                "rapidApiHost" to cleanHost,
                "apiKeysRaw" to keys.joinToString("\n"),
                "enabled" to enabled,
                "updatedAt" to System.currentTimeMillis()
            )
            ref.setValue(map)
                .addOnSuccessListener {
                    mainHandler.post { onDone?.invoke(true, "IG API synced globally (${keys.size} keys)!") }
                }
                .addOnFailureListener { err ->
                    mainHandler.post { onDone?.invoke(true, "Saved locally (cloud: ${err.message ?: "offline"})") }
                }
        } catch (_: Throwable) {
            onDone?.invoke(true, "Saved locally (${keys.size} keys)")
        }
    }

    fun attachCloudConfigSync(ctx: Context) {
        if (cloudSyncAttached) return
        cloudSyncAttached = true
        val app = ctx.applicationContext
        try {
            val ref = FirebaseDatabase.getInstance()
                .getReference("novapulse_global_config")
                .child("ig_api_config")
            ref.addValueEventListener(object : ValueEventListener {
                override fun onDataChange(snapshot: DataSnapshot) {
                    val map = snapshot.value as? Map<*, *> ?: return
                    val url = map["endpointUrl"]?.toString()?.trim().orEmpty()
                    val host = map["rapidApiHost"]?.toString()?.trim().orEmpty()
                    val keysRaw = map["apiKeysRaw"]?.toString().orEmpty()
                    val en = (map["enabled"] as? Boolean) ?: true
                    if (url.startsWith("http")) {
                        val cfg = IgApiConfig(
                            endpointUrl = url,
                            rapidApiHost = host.ifBlank { extractHostFromUrl(url) },
                            apiKeys = parseKeys(keysRaw),
                            enabled = en
                        )
                        cachedConfig = cfg
                        prefs(app).edit()
                            .putString("endpoint_url", cfg.endpointUrl)
                            .putString("rapid_host", cfg.rapidApiHost)
                            .putString("api_keys_raw", cfg.apiKeys.joinToString("\n"))
                            .putBoolean("enabled", cfg.enabled)
                            .apply()
                    }
                }
                override fun onCancelled(error: DatabaseError) {}
            })
        } catch (_: Throwable) {}
    }

    private fun parseKeys(raw: String): List<String> =
        raw.split('\n', ',', ';', ' ')
            .map { it.trim() }
            .filter { it.length >= 12 }
            .distinct()

    private fun extractHostFromUrl(urlStr: String): String =
        try { URL(urlStr).host.orEmpty() } catch (_: Throwable) { "" }

    // ================= MULTI-KEY AUTO-ROTATING IG RESOLVER =================

    fun resolveInstagramMediaAsync(
        ctx: Context,
        igUrl: String,
        maxAutoRetries: Int = 2,
        onResult: (IgResolveResult) -> Unit
    ) {
        val app = ctx.applicationContext
        val cfg = getConfig(app)
        if (!cfg.enabled) {
            mainHandler.post { onResult(IgResolveResult(false, error = "IG Auto-Preview is OFF")) }
            return
        }
        if (cfg.apiKeys.isEmpty() || !cfg.endpointUrl.startsWith("http")) {
            mainHandler.post { onResult(IgResolveResult(false, error = "Set IG API key in App Menu first")) }
            return
        }

        igExec.execute {
            val totalRounds = (1 + maxAutoRetries.coerceIn(0, 2))
            val retryDelaysMs = longArrayOf(650L, 1400L)
            var lastErr = "Could not fetch media"

            for (round in 0 until totalRounds) {
                if (round > 0) {
                    try { Thread.sleep(retryDelaysMs.getOrElse(round - 1) { 1200L }) } catch (_: Throwable) {}
                }
                val now = System.currentTimeMillis()
                val orderedKeys = cfg.apiKeys.sortedBy { k ->
                    if ((keyCooldownUntil[k] ?: 0L) > now) 1 else 0
                }
                var allKeysBlocked = true

                for (apiKey in orderedKeys) {
                    var conn: HttpURLConnection? = null
                    try {
                        val bodyJson = JSONObject().put("url", igUrl).toString()
                        conn = (URL(cfg.endpointUrl).openConnection() as HttpURLConnection).apply {
                            requestMethod = "POST"
                            connectTimeout = 10_000
                            readTimeout = 20_000
                            doOutput = true
                            setRequestProperty("Content-Type", "application/json; charset=utf-8")
                            setRequestProperty("x-rapidapi-key", apiKey)
                            if (cfg.rapidApiHost.isNotBlank()) {
                                setRequestProperty("x-rapidapi-host", cfg.rapidApiHost)
                            }
                        }
                        OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use {
                            it.write(bodyJson)
                            it.flush()
                        }
                        val code = conn.responseCode
                        val respText = try {
                            (if (code in 200..299) conn.inputStream else conn.errorStream)
                                ?.bufferedReader()?.use { it.readText() }.orEmpty()
                        } catch (_: Throwable) { "" }

                        if (code == 429 || code == 403 || code == 401) {
                            keyCooldownUntil[apiKey] = System.currentTimeMillis() + 6L * 3_600_000L
                            lastErr = "Key limit/auth ($code), rotating..."
                            continue
                        }
                        allKeysBlocked = false
                        if (code in 200..299 && respText.isNotBlank()) {
                            val parsed = parseUniversalIgJson(respText)
                            if (parsed.ok && parsed.items.isNotEmpty()) {
                                keyCooldownUntil.remove(apiKey)
                                // Fill real file size (via lightweight HEAD Content-Length) when API omits video/photo size
                                val enrichedItems = parsed.items.mapIndexed { idx, item ->
                                    if (item.sizeBytes <= 0L && idx < 4) {
                                        val probed = probeContentLengthBytes(item.url)
                                        if (probed > 0L) item.copy(sizeBytes = probed) else item
                                    } else item
                                }
                                val finalRes = parsed.copy(items = enrichedItems)
                                mainHandler.post { onResult(finalRes) }
                                return@execute
                            } else {
                                lastErr = parsed.error.ifBlank { "No media found in response" }
                            }
                        } else {
                            lastErr = "HTTP $code"
                        }
                    } catch (e: Throwable) {
                        allKeysBlocked = false
                        lastErr = e.message ?: "Network error"
                    } finally {
                        try { conn?.disconnect() } catch (_: Throwable) {}
                    }
                }
                if (allKeysBlocked) break
            }
            mainHandler.post { onResult(IgResolveResult(false, error = lastErr)) }
        }
    }

    private fun parseUniversalIgJson(rawJson: String): IgResolveResult {
        return try {
            val root = JSONObject(rawJson)
            val resultObj = root.optJSONObject("result")
                ?: root.optJSONObject("data")
                ?: root

            val caption = resultObj.optString("caption", "")
                .ifBlank { resultObj.optString("title", "") }
                .trim().take(600)
            val author = resultObj.optJSONObject("owner")?.optString("username", "")
                ?.ifBlank { resultObj.optString("username", "") }
                .orEmpty().trim()

            val items = ArrayList<IgMediaItem>()
            fun collectFromArray(arr: JSONArray?) {
                if (arr == null) return
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val u = o.optString("url", "")
                        .ifBlank { o.optString("video_url", "") }
                        .ifBlank { o.optString("image_url", "") }
                        .ifBlank { o.optString("download_url", "") }
                        .trim()
                    if (!u.startsWith("http")) continue
                    val rawType = o.optString("type", "").lowercase(Locale.ENGLISH)
                    val isVid = rawType.contains("video") || rawType.contains("reel") ||
                        u.contains(".mp4", ignoreCase = true) || o.optDouble("duration", 0.0) > 0.0
                    val thumb = o.optString("thumbnailUrl", "")
                        .ifBlank { o.optString("thumbnail", "") }
                        .ifBlank { o.optString("thumb", "") }
                        .trim()
                    val sz = o.optLong("size", 0L)
                        .takeIf { it > 0L }
                        ?: o.optLong("sizeBytes", 0L)
                        .takeIf { it > 0L }
                        ?: 0L
                    items.add(IgMediaItem(if (isVid) "VIDEO" else "IMAGE", u, thumb, sz))
                }
            }

            // Priority 1: Exact IG Downloader API v2 `result.media[]`
            collectFromArray(resultObj.optJSONArray("media"))
            if (items.isEmpty()) collectFromArray(resultObj.optJSONArray("items"))
            if (items.isEmpty()) collectFromArray(root.optJSONArray("result"))
            if (items.isEmpty()) collectFromArray(root.optJSONArray("data"))
            if (items.isEmpty()) {
                val singleUrl = resultObj.optString("url", "")
                    .ifBlank { resultObj.optString("video_url", "") }
                    .ifBlank { resultObj.optString("image_url", "") }
                    .trim()
                if (singleUrl.startsWith("http")) {
                    val rawT = resultObj.optString("type", "").lowercase(Locale.ENGLISH)
                    val isVid = rawT.contains("video") || rawT.contains("reel") || singleUrl.contains(".mp4", ignoreCase = true)
                    val thumb = resultObj.optString("thumbnail", "").trim()
                    items.add(IgMediaItem(if (isVid) "VIDEO" else "IMAGE", singleUrl, thumb))
                }
            }

            if (items.isEmpty()) {
                IgResolveResult(false, error = "Unsupported or private Instagram post")
            } else {
                val mType = when {
                    items.size >= 2 -> "ALBUM"
                    items[0].type == "VIDEO" -> "VIDEO"
                    else -> "IMAGE"
                }
                IgResolveResult(
                    ok = true,
                    mediaType = mType,
                    items = items.take(10),
                    caption = caption,
                    author = author
                )
            }
        } catch (e: Throwable) {
            IgResolveResult(false, error = e.message ?: "Parse error")
        }
    }

    // ================= 144Hz CUTE ANIMATED IG PROCESSING BUBBLE VIEW =================

    class IgProcessingBadgeView(ctx: Context) : View(ctx) {
        private val d = ctx.resources.displayMetrics.density
        private val barRect = RectF()
        private val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = Color.parseColor("#33FFFFFF")
        }
        private val rimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 1.1f * d
            color = Color.parseColor("#55FFFFFF")
        }
        private val barPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
        }
        private var shaderBuilt = false

        override fun onDraw(canvas: Canvas) {
            val w = width.toFloat(); val h = height.toFloat()
            if (w <= 4f || h <= 4f) return
            val cx = w * 0.5f; val cy = h * 0.5f
            if (!shaderBuilt) {
                shaderBuilt = true
                barPaint.shader = LinearGradient(
                    0f, 0f, w, h,
                    intArrayOf(
                        Color.parseColor("#F58529"),
                        Color.parseColor("#DD2A7B"),
                        Color.parseColor("#8134AF"),
                        Color.parseColor("#38BDF8")
                    ),
                    null,
                    Shader.TileMode.CLAMP
                )
            }
            val outerR = minOf(w, h) * 0.46f
            canvas.drawCircle(cx, cy, outerR, bgPaint)
            canvas.drawCircle(cx, cy, outerR, rimPaint)

            val now = android.os.SystemClock.uptimeMillis()
            val t = now * 0.0068
            val barW = 3.2f * d
            val gap = 2.6f * d
            val totalW = barW * 3f + gap * 2f
            val startX = cx - totalW * 0.5f
            val maxBarH = outerR * 1.05f
            val minBarH = outerR * 0.34f
            for (i in 0 until 3) {
                val wave = (kotlin.math.sin(t + i * 1.15) * 0.5 + 0.5).toFloat()
                val bh = minBarH + (maxBarH - minBarH) * wave
                val left = startX + i * (barW + gap)
                barRect.set(left, cy - bh * 0.5f, left + barW, cy + bh * 0.5f)
                canvas.drawRoundRect(barRect, barW * 0.5f, barW * 0.5f, barPaint)
            }

            if (isAttachedToWindow && isShown && visibility == VISIBLE) {
                postInvalidateOnAnimation()
            }
        }
    }

    // ================= IN-APP MENU / ADMIN IG API CONFIG STUDIO =================

    @SuppressLint("SetTextI18n")
    fun openIgApiConfigDialog(activity: Activity, lightMode: Boolean = false) {
        val d = activity.resources.displayMetrics.density
        fun dp(v: Int): Int = (v * d).toInt()
        val cur = getConfig(activity)

        val bg = if (lightMode) Color.WHITE else Color.parseColor("#11141D")
        val ink = if (lightMode) Color.parseColor("#0F172A") else Color.parseColor("#F1F5F9")
        val sub = if (lightMode) Color.parseColor("#64748B") else Color.parseColor("#94A3B8")
        val fieldBg = if (lightMode) Color.parseColor("#F1F5F9") else Color.parseColor("#1A2030")
        val stroke = if (lightMode) Color.parseColor("#200F172A") else Color.parseColor("#33D4AF37")

        val dlg = Dialog(activity)
        dlg.requestWindowFeature(Window.FEATURE_NO_TITLE)

        val root = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            background = GradientDrawable().apply {
                cornerRadius = dp(24).toFloat()
                setColor(bg)
                setStroke(dp(1), stroke)
            }
            setPadding(dp(18), dp(16), dp(18), dp(18))
        }

        root.addView(TextView(activity).apply {
            text = "Instagram Auto-Media API"
            setTextColor(ink); textSize = 17f; setTypeface(null, Typeface.BOLD)
        })
        root.addView(TextView(activity).apply {
            text = "Paste RapidAPI Endpoint, Host & multiple Keys (1 per line). Auto-rotates on 429 limit!"
            setTextColor(sub); textSize = 11.4f; setPadding(0, dp(4), 0, dp(12))
        })

        fun makeInput(label: String, initial: String, hintTxt: String, multiLine: Boolean = false): EditText {
            root.addView(TextView(activity).apply {
                text = label; setTextColor(sub); textSize = 11f; setTypeface(null, Typeface.BOLD)
                setPadding(dp(2), dp(4), 0, dp(4))
            })
            val et = EditText(activity).apply {
                setText(initial)
                hint = hintTxt
                setTextColor(ink); setHintTextColor(sub); textSize = 13f
                background = GradientDrawable().apply {
                    cornerRadius = dp(12).toFloat(); setColor(fieldBg); setStroke(dp(1), stroke)
                }
                setPadding(dp(12), dp(9), dp(12), dp(9))
                if (multiLine) {
                    inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE
                    minLines = 3; maxLines = 5; gravity = Gravity.TOP or Gravity.START
                } else {
                    setSingleLine(true)
                }
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                    bottomMargin = dp(8)
                }
            }
            root.addView(et)
            return et
        }

        val etUrl = makeInput("Endpoint URL (POST)", cur.endpointUrl, "https://.../v2/download")
        val etHost = makeInput("RapidAPI Host", cur.rapidApiHost, "ig-downloader-api.p.rapidapi.com")
        val etKeys = makeInput("RapidAPI Keys (1 per line for auto-rotation)", cur.apiKeys.joinToString("\n"), "key_1\nkey_2\nkey_3", multiLine = true)

        var enabledNow = cur.enabled
        val btnToggle = TextView(activity).apply {
            text = if (enabledNow) "Auto-Process IG Links: ON" else "Auto-Process IG Links: OFF"
            gravity = Gravity.CENTER; textSize = 12.2f; setTypeface(null, Typeface.BOLD)
            setPadding(dp(12), dp(9), dp(12), dp(9))
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                topMargin = dp(4); bottomMargin = dp(10)
            }
        }
        fun styleToggle() {
            btnToggle.text = if (enabledNow) "Auto-Process IG Links: ON" else "Auto-Process IG Links: OFF"
            btnToggle.setTextColor(if (enabledNow) Color.parseColor("#10B981") else sub)
            btnToggle.background = GradientDrawable().apply {
                cornerRadius = dp(12).toFloat()
                setColor(if (enabledNow) Color.parseColor("#1F10B981") else fieldBg)
                setStroke(dp(1), if (enabledNow) Color.parseColor("#5510B981") else stroke)
            }
        }
        styleToggle()
        btnToggle.setOnClickListener { enabledNow = !enabledNow; styleToggle() }
        root.addView(btnToggle)

        val btnRow = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL }
        val btnCancel = TextView(activity).apply {
            text = "Cancel"; gravity = Gravity.CENTER; setTextColor(ink); textSize = 13f; setTypeface(null, Typeface.BOLD)
            background = GradientDrawable().apply { cornerRadius = dp(14).toFloat(); setColor(fieldBg) }
            setPadding(dp(12), dp(11), dp(12), dp(11))
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp(8) }
            setOnClickListener { dlg.dismiss() }
        }
        val btnSave = TextView(activity).apply {
            text = "Save & Sync"; gravity = Gravity.CENTER; setTextColor(Color.WHITE); textSize = 13f; setTypeface(null, Typeface.BOLD)
            background = GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT,
                intArrayOf(Color.parseColor("#DD2A7B"), Color.parseColor("#8134AF"))
            ).apply { cornerRadius = dp(14).toFloat() }
            setPadding(dp(12), dp(11), dp(12), dp(11))
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.3f)
            setOnClickListener {
                saveConfigLocalAndCloud(
                    ctx = activity,
                    endpointUrl = etUrl.text.toString(),
                    rapidApiHost = etHost.text.toString(),
                    keysRaw = etKeys.text.toString(),
                    enabled = enabledNow,
                    syncToCloud = true
                ) { _, msg ->
                    Toast.makeText(activity, msg, Toast.LENGTH_SHORT).show()
                    dlg.dismiss()
                }
            }
        }
        btnRow.addView(btnCancel); btnRow.addView(btnSave)
        root.addView(btnRow)

        val scrollWrap = ScrollView(activity).apply {
            isVerticalScrollBarEnabled = false
            addView(root)
        }
        dlg.setContentView(scrollWrap)
        dlg.window?.apply {
            setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
            setGravity(Gravity.CENTER)
            setLayout((activity.resources.displayMetrics.widthPixels * 0.90f).toInt(), ViewGroup.LayoutParams.WRAP_CONTENT)
            setDimAmount(0.62f)
        }
        dlg.show()
    }
}
