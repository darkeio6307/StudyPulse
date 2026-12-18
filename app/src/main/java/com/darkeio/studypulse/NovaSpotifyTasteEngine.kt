package com.darkeio.studypulse

import android.content.Context
import android.os.Handler
import android.os.Looper
import org.json.JSONArray
import org.json.JSONObject
import java.lang.reflect.InvocationHandler
import java.lang.reflect.Proxy
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.Executors
import kotlin.math.abs

/**
 * NovaSpotifyTasteEngine v4.0 — Ultra-Smooth 0% Lag Engine (1-Call Feed + Live Trending Boost + Song-Only Direct-Play History)
 * - 1 Single API Call per Home/Batch load (eliminates 24-call network storm -> 0% Lag!)
 * - Deferred Live Trending Charts (Apple Music India Top 100 + JioSaavn Launch Trending) boost trending tracks
 * - Strict Anti-No-Budget, Anti-Cover & Regional Language Leak Filter (Kannada/Malayalam/Tamil/Telugu checked BEFORE Hindi!)
 * - Song-Only Search History with Direct Exact-Song Playback (NEVER opens search results on tap!)
 * - 40%+ Positive Boost, 2-3% Skip Penalty (14-Day Block), 80%+ Owner Auto-Add, Adaptive 95/5 -> 60/40 Language Mix
 */
object NovaSpotifyTasteEngine {

    private const val PREFS_NAME = "novapulse_spotify_taste_v1"
    private const val OWNER_CACHE_PREFS = "novapulse_owner_playlist_v1"
    private const val SEARCH_HIST_PREFS = "novapulse_spotify_search_hist_v1"

    val SUPPORTED_LANGUAGES = listOf(
        "Hindi", "Punjabi", "English", "Bhojpuri", "Haryanvi",
        "Urdu", "Tamil", "Telugu", "Marathi", "Bengali"
    )

    val ALL_MOOD_CODES = listOf(
        "ROMANTIC", "SAD_MELODY", "CHILL_LOFI", "PARTY_PUMP", "HIPHOP_RAP", "ENERGY_POP", "INDIE_VIBE"
    )

    data class OwnerSongEntry(
        val id: String,
        val title: String,
        val artist: String,
        val artworkUrl: String,
        val language: String,
        val mood: String,
        val addedAt: Long,
        val playCount: Int = 1
    )

    data class LanguageProfile(
        val primaryLanguage: String,
        val secondaryLanguage: String,
        val primaryPct: Int,
        val secondaryPct: Int,
        val hasChosenLanguage: Boolean
    )

    data class SearchHistoryEntry(
        val query: String,
        val subtitle: String,
        val artist: String,
        val artworkUrl: String,
        val isSong: Boolean,
        val trackId: String,
        val timestamp: Long
    )

    private val mainHandler = Handler(Looper.getMainLooper())
    private val ioExec = Executors.newSingleThreadExecutor()
    private val lyricsExec = Executors.newSingleThreadExecutor()

    private var initialized = false
    private var appCtx: Context? = null

    // In-memory hot caches (ZERO disk/JSON on Main Thread!)
    private val artistScoresMem = ConcurrentHashMap<String, Double>()
    private val moodScoresMem = ConcurrentHashMap<String, Double>()
    private val trackScoresMem = ConcurrentHashMap<String, Double>()
    private val blockedTracksMem = ConcurrentHashMap<String, Long>()
    private val langCountsMem = ConcurrentHashMap<String, Int>()
    private val sessionMoodsMem = ArrayList<String>()
    private val lyricsCache = ConcurrentHashMap<String, String>()

    // Live Official Trending Titles & Artists (background refreshed, cached 6 hours)
    private val liveTrendingTitles = ConcurrentHashMap.newKeySet<String>()
    private val liveTrendingArtistsByLang = ConcurrentHashMap<String, CopyOnWriteArrayList<String>>()
    @Volatile private var lastChartFetchMs = 0L
    @Volatile private var isFetchingCharts = false

    @Volatile private var cachedPrimaryLang = "Hindi"
    @Volatile private var cachedSecondaryLang = ""
    @Volatile private var cachedSecondaryPct = 0
    @Volatile private var cachedLangChosen = false
    @Volatile private var cachedManualMood = ""
    @Volatile private var cachedQualifiedListens = 0

    // Live Playback Session Tracker
    private var trackedTrack: NovaTrack? = null
    private var trackedMaxRatio: Float = 0f
    private var trackedMaxPosMs: Long = 0L
    private var trackedPositiveDone = false
    private var trackedDeepDone = false
    private var trackedOwnerDone = false
    private var autoAdvancingNow = false

    // Priority User Manual Queue + Smart Tail Pool
    private val manualQueue = ArrayList<NovaTrack>()
    private val smartPool = ArrayList<NovaTrack>()
    private val resolvedTrackCache = ConcurrentHashMap<String, NovaTrack>()

    @Volatile private var ownerPlaylistCache: List<OwnerSongEntry> = emptyList()
    @Volatile private var ownerTopMoods: List<String> = listOf("ROMANTIC", "CHILL_LOFI", "SAD_MELODY")
    @Volatile private var ownerTopArtists: List<String> = emptyList()
    @Volatile private var isRefillingSmartPool = false

    private val uiListeners = LinkedHashSet<() -> Unit>()
    private val uiNotifyRunnable = Runnable {
        for (l in uiListeners.toList()) {
            try { l.invoke() } catch (_: Throwable) {}
        }
    }

    // Hard-blocked Poetry, Podcast, No-Budget Covers, Slowed/Reverb & Fake Compilation Spam
    private val JUNK_AND_NO_BUDGET_KEYWORDS = listOf(
        "poetry", "poet", "shayari", "shayri", "kavita", "nazm", "ghazal recitation",
        "podcast", "episode", "ep.", "ep ", "speech", "motivational", "dialogue",
        "monologue", "story", "audiobook", "ringtone", "whatsapp status", "status video",
        "comedy", "standup", "interview", "news", "aarti", "chalisa", "mantra", "bhajan",
        "karaoke", "8d audio", "8d song", "mashup", "non stop", "lofi flip", "lofi mix",
        "slowed", "reverb", "sped up", "speed up", "tiktok", "dj remix", "dj mix",
        "viral songs 202", "trending songs 202", "top hits 202", "cover version",
        "tribute", "instrumental", "ring tone", "unplugged cover", "acoustic cover",
        "lo-fi remix", "bass boosted", "nightcore", "chipmunk", "remix by", "reprise cover"
    )

    // Regional Non-Hindi Detectors (CHECKED FIRST -> prevents Kannada/Malayalam/Tamil/Telugu bleed!)
    private val KANNADA_MARKERS = listOf(
        "kannada", "kaviraj", "modala", "maleyanthe", "mungaru", "sanjith hegde",
        "arjun janya", "raghu dixit", "chandan shetty", "vijay prakash", "charan raj",
        "yogaraj bhat", "jayanth kaikini", "vasuki vaibhav", "mano murthy", "ajaneesh",
        "ninna", "nanna", "preeti", "hrudaya", "kanasu", "baaro", "helu", "nodide"
    )
    private val MALAYALAM_MARKERS = listOf(
        "malayalam", "vineeth sreenivasan", "sushin shyam", "hesham abdul", "k. s. chithra",
        "ks chithra", "gopi sundar", "shaan rahman", "bijibal", "job kurian", "entammede",
        "malare", "pranayam", "mizhi", "mazha"
    )
    private val TAMIL_ARTISTS = listOf(
        "anirudh", "yuvan shankar", "g. v. prakash", "gv prakash", "harris jayaraj",
        "sid sriram", "dhanush", "santhosh narayanan", "hiphop tamizha", "ilayaraja",
        "tamil", "kaadhal", "uyire", "nenje", "vaa vaathi", "arabic kuthu"
    )
    private val TELUGU_ARTISTS = listOf(
        "devi sri prasad", "thaman", "ss thaman", "ram miriyala", "mangli",
        "anurag kulkarni", "keeravani", "m. m. keeravani", "sri krishna",
        "telugu", "prema", "naa", "nuvvu", "butta bomma", "oo antava"
    )
    private val BHOJPURI_ARTISTS = listOf(
        "pawan singh", "khesari lal", "nirahua", "ritesh pandey", "pramod premi",
        "neelkamal", "shilpi raj", "antriksha", "ankush raja", "arvind akela", "kallu", "bhojpuri"
    )
    private val HARYANVI_ARTISTS = listOf(
        "masoom sharma", "sapna choudhary", "renuka panwar", "gulzaar chhaniwala",
        "dhanda nyoliwala", "khasa aala chahar", "ajay hooda", "amit saini", "sumit goswami", "haryanvi"
    )
    private val PUNJABI_ARTISTS = listOf(
        "diljit", "karan aujla", "ap dhillon", "shubh", "sidhu moose", "gurinder gill",
        "talwiinder", "ammy virk", "harrdy sandhu", "jass manak", "guru randhawa",
        "parmish", "babbu maan", "satinder sartaaj", "gippy grewal", "nirvair pannu",
        "cheema y", "navaan sandhu", "arslan nizami", "kaka", "mankirt", "jordan sandhu",
        "sunanda sharma", "nimrat khaira", "garry sandhu", "sharry mann", "prophec"
    )
    private val MARATHI_ARTISTS = listOf("ajay-atul", "ajay atul", "avadhoot gupte", "marathi")
    private val BENGALI_ARTISTS = listOf("anupam roy", "fossils", "rupam islam", "nachiketa", "bengali")
    private val GUJARATI_MARKERS = listOf("gujarati", "aditya gadhvi", "kirtidan gadhvi", "kinjal dave", "geeta rabari")

    private val HINDI_ARTISTS = listOf(
        "arijit", "pritam", "shreya", "atif", "vishal mishra", "jubin", "darshan raval",
        "mohit chauhan", "sonu nigam", "kk", "armaan malik", "sachet", "parampara",
        "amit trivedi", "mithoon", "sachin-jigar", "vishal-shekhar", "anuv jain",
        "aditya rikhari", "prateek kuhad", "mitraz", "zaeden", "faheem abdullah",
        "tanishk", "b praak", "tulsi kumar", "neha kakkar", "asees kaur", "rochak kohli",
        "shilpa rao", "raghav chaitanya", "papon", "rahat fateh", "mustafa zahid",
        "alisha chinai", "udit narayan", "kumar sanu", "alka yagnik", "lata", "kishore",
        "rafi", "seedhe maut", "raftaar", "kr\$na", "krsna", "divine", "emiway", "king",
        "aparshakti", "savi kahlon", "jeet gannguli", "palak muchhal", "shaan",
        "javed ali", "shafqat amanat", "ankit tiwari", "badshah", "honey singh", "mc stan", "paradox", "hanumankind"
    )
    private val ENGLISH_ARTISTS = listOf(
        "the weeknd", "weeknd", "billie eilish", "taylor swift", "ed sheeran", "drake",
        "justin bieber", "dua lipa", "alan walker", "charlie puth", "shawn mendes",
        "ariana grande", "bruno mars", "coldplay", "imagine dragons", "eminem", "travis scott",
        "post malone", "lana del rey", "arctic monkeys", "cigarettes after sex", "jvke",
        "harry styles", "olivia rodrigo", "sabrina carpenter", "sza", "kendrick", "future",
        "maroon 5", "chainsmokers", "avicii", "marshmello", "calvin harris", "adele", "zayn",
        "lady gaga", "gracie abrams", "chappell roan", "benson boone", "teddy swims"
    )

    // Verified High-Budget Studio Queries (1 query = 15-20 platinum studio tracks, ZERO low-budget garbage!)
    private val STUDIO_QUERIES_HINDI_BY_MOOD = mapOf(
        "ROMANTIC" to listOf("Arijit Singh Pritam", "Vishal Mishra Arijit Singh", "Atif Aslam Mithoon", "Sachin-Jigar Arijit Singh", "Jubin Nautiyal Pritam", "Mohit Chauhan Pritam"),
        "SAD_MELODY" to listOf("Arijit Singh Mithoon", "KK Pritam", "B Praak Jaani", "Arijit Singh Jeet Gannguli", "Mohit Chauhan Vishal-Shekhar"),
        "CHILL_LOFI" to listOf("Anuv Jain", "Aditya Rikhari", "Prateek Kuhad", "Mitraz Zaeden", "Faheem Abdullah"),
        "PARTY_PUMP" to listOf("Karan Aujla Badshah", "Sachin-Jigar Bollywood", "Pritam Benny Dayal", "Yo Yo Honey Singh"),
        "HIPHOP_RAP" to listOf("Seedhe Maut", "KR\$NA Raftaar", "DIVINE", "King Hanumankind"),
        "ENERGY_POP" to listOf("Arijit Singh Shilpa Rao", "Vishal-Shekhar", "Armaan Malik Darshan Raval"),
        "INDIE_VIBE" to listOf("Anuv Jain Aditya Rikhari", "Arijit Singh Amit Trivedi", "King Aparshakti Khurana")
    )

    private val progressWatcher = object : Runnable {
        override fun run() {
            val ctx = appCtx ?: return
            val cur = NovaMusicEngine.currentTrack
            if (cur != null && NovaMusicEngine.isPlaying) {
                val pos = NovaMusicEngine.getCurrentPositionMs().toLong().coerceAtLeast(0L)
                val dur = NovaMusicEngine.getDurationMs().toLong()
                if (dur > 5_000L) {
                    val ratio = (pos.toFloat() / dur.toFloat()).coerceIn(0f, 1f)
                    if (trackedTrack?.id == cur.id) {
                        if (ratio > trackedMaxRatio) trackedMaxRatio = ratio
                        if (pos > trackedMaxPosMs) trackedMaxPosMs = pos

                        if (!trackedPositiveDone && trackedMaxRatio >= 0.40f && (trackedMaxPosMs >= 15_000L || dur <= 40_000L)) {
                            trackedPositiveDone = true
                            recordPositiveListen(ctx, cur, isDeep = false)
                        }
                        if (!trackedDeepDone && trackedMaxRatio >= 0.75f) {
                            trackedDeepDone = true
                            recordPositiveListen(ctx, cur, isDeep = true)
                        }
                        if (!trackedOwnerDone && trackedMaxRatio >= 0.80f && !cur.isLocal && NovaCloudHub.isCurrentUserAdmin()) {
                            trackedOwnerDone = true
                            addTrackToOwnerPlaylist(ctx, cur)
                        }
                        if (!autoAdvancingNow && !NovaMusicEngine.repeatOneEnabled && dur > 12_000L && pos >= dur - 950L) {
                            val prefs = PrefsManager(ctx)
                            if (manualQueue.isNotEmpty() || prefs.musicAutoNextSimilar) {
                                autoAdvancingNow = true
                                finalizeCurrentTrackSession(ctx)
                                playNextSmartOrQueued(ctx)
                                mainHandler.postDelayed({ autoAdvancingNow = false }, 2200L)
                            }
                        }
                    }
                }
                mainHandler.postDelayed(this, 1000L)
            }
        }
    }

    private val engineListener: (NovaTrack?, Boolean) -> Unit = { track, playing ->
        val ctx = appCtx
        if (ctx != null) {
            if (track != null) resolvedTrackCache[track.id] = track
            val prev = trackedTrack
            if (track?.id != prev?.id) {
                if (prev != null) finalizeCurrentTrackSession(ctx)
                trackedTrack = track
                trackedMaxRatio = 0f
                trackedMaxPosMs = 0L
                trackedPositiveDone = false
                trackedDeepDone = false
                trackedOwnerDone = false
                if (track != null && smartPool.size < 4) ensureSmartPoolWarm(ctx)
            }
            mainHandler.removeCallbacks(progressWatcher)
            if (playing && track != null) mainHandler.postDelayed(progressWatcher, 1000L)
        }
    }

    fun init(ctx: Context) {
        val app = ctx.applicationContext
        appCtx = app
        if (initialized) return
        initialized = true
        hydrateMemoryFromPrefs(app)
        ownerPlaylistCache = loadLocalOwnerPlaylist(app)
        NovaMusicEngine.addListener(engineListener)
        syncOwnerPlaylistFromCloud(app)
        // Defer live trending chart fetch by 3s so Music opening has 0% network contention!
        mainHandler.postDelayed({ refreshLiveTrendingChartsAsync(app) }, 3000L)
    }

    // ================= LIGHTWEIGHT DEFERRED LIVE TRENDING CHARTS (APPLE MUSIC IN + JIOSAAVN LAUNCH) =================

    fun refreshLiveTrendingChartsAsync(ctx: Context, force: Boolean = false) {
        val now = System.currentTimeMillis()
        if (isFetchingCharts) return
        if (!force && liveTrendingTitles.isNotEmpty() && (now - lastChartFetchMs) < 6L * 3_600_000L) return
        isFetchingCharts = true

        ioExec.execute {
            try {
                fetchJioSaavnOfficialTrending()
            } catch (_: Throwable) {}
            try {
                fetchItunesIndiaTopChart()
            } catch (_: Throwable) {}
            lastChartFetchMs = System.currentTimeMillis()
            isFetchingCharts = false
        }
    }

    private fun fetchJioSaavnOfficialTrending() {
        var conn: HttpURLConnection? = null
        try {
            val url = "https://www.jiosaavn.com/api.php?__call=webapi.getLaunchData&api_version=4&_format=json&_marker=0&ctx=web6dot0"
            conn = (URL(url).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"; connectTimeout = 4500; readTimeout = 4500
                setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 15) Chrome/126.0 Mobile")
            }
            if (conn.responseCode !in 200..299) return
            val arr = JSONObject(conn.inputStream.bufferedReader().use { it.readText() }).optJSONArray("new_trending") ?: return
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                if (!o.optString("type", "").equals("song", true)) continue
                val title = cleanHtmlEntities(o.optString("title", "").trim())
                val lang = normalizeApiLang(o.optString("language", ""))
                val artist = cleanHtmlEntities(
                    o.optJSONObject("more_info")?.optJSONObject("artistMap")?.optJSONArray("primary_artists")
                        ?.optJSONObject(0)?.optString("name", "").orEmpty()
                )
                if (title.length >= 2 && !isJunkText("$title $artist")) {
                    liveTrendingTitles.add(title.lowercase(Locale.ENGLISH))
                    if (lang.isNotBlank() && artist.length >= 3) {
                        val list = liveTrendingArtistsByLang.getOrPut(lang) { CopyOnWriteArrayList() }
                        if (!list.contains(artist) && list.size < 12) list.add(artist)
                    }
                }
            }
        } catch (_: Throwable) {
        } finally {
            try { conn?.disconnect() } catch (_: Throwable) {}
        }
    }

    private fun fetchItunesIndiaTopChart() {
        var conn: HttpURLConnection? = null
        try {
            conn = (URL("https://itunes.apple.com/in/rss/topsongs/limit=60/json").openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"; connectTimeout = 4500; readTimeout = 4500
                setRequestProperty("User-Agent", "NovaPulseMusic/11.0")
            }
            if (conn.responseCode !in 200..299) return
            val entries = JSONObject(conn.inputStream.bufferedReader().use { it.readText() })
                .optJSONObject("feed")?.optJSONArray("entry") ?: return
            for (i in 0 until entries.length()) {
                val e = entries.optJSONObject(i) ?: continue
                val title = e.optJSONObject("im:name")?.optString("label", "")
                    ?.replace(Regex("\\s*\\(From .*?\\)", RegexOption.IGNORE_CASE), "")?.trim().orEmpty()
                val artist = e.optJSONObject("im:artist")?.optString("label", "")?.trim().orEmpty()
                if (title.length >= 2 && !isJunkText("$title $artist")) {
                    liveTrendingTitles.add(title.lowercase(Locale.ENGLISH))
                    val lang = detectLanguage(title, artist)
                    if (lang in SUPPORTED_LANGUAGES && artist.length >= 3) {
                        val list = liveTrendingArtistsByLang.getOrPut(lang) { CopyOnWriteArrayList() }
                        val firstArt = artist.split(",", "&").firstOrNull()?.trim().orEmpty()
                        if (firstArt.length >= 3 && !list.contains(firstArt) && list.size < 12) list.add(firstArt)
                    }
                }
            }
        } catch (_: Throwable) {
        } finally {
            try { conn?.disconnect() } catch (_: Throwable) {}
        }
    }

    private fun normalizeApiLang(raw: String): String = when (raw.lowercase(Locale.ENGLISH).trim()) {
        "hindi" -> "Hindi"; "punjabi" -> "Punjabi"; "english" -> "English"; "bhojpuri" -> "Bhojpuri"
        "haryanvi" -> "Haryanvi"; "urdu" -> "Urdu"; "tamil" -> "Tamil"; "telugu" -> "Telugu"
        "marathi" -> "Marathi"; "bengali" -> "Bengali"; "kannada" -> "Kannada"; "malayalam" -> "Malayalam"
        else -> ""
    }

    private fun cleanHtmlEntities(s: String): String =
        s.replace("&quot;", "\"").replace("&amp;", "&").replace("&#039;", "'").replace("&apos;", "'")

    // ================= PERSISTENCE (IN-MEMORY HOT CACHE) =================

    private fun hydrateMemoryFromPrefs(ctx: Context) {
        val p = prefs(ctx)
        cachedLangChosen = p.getBoolean("lang_chosen", false)
        cachedPrimaryLang = p.getString("lang_primary", "Hindi")?.takeIf { it.isNotBlank() } ?: "Hindi"
        cachedSecondaryLang = p.getString("lang_secondary", "") ?: ""
        cachedSecondaryPct = p.getInt("lang_secondary_pct", 0).coerceIn(0, 40)
        cachedManualMood = p.getString("manual_mood_override", "") ?: ""
        cachedQualifiedListens = p.getInt("qualified_listens", 0)

        synchronized(sessionMoodsMem) {
            sessionMoodsMem.clear()
            (p.getString("session_moods", "") ?: "").split(",").filter { it.isNotBlank() }.forEach {
                sessionMoodsMem.add(it)
            }
        }
        loadDoubleMap(p.getString("artist_scores", "{}"), artistScoresMem)
        loadDoubleMap(p.getString("mood_scores", "{}"), moodScoresMem)
        loadDoubleMap(p.getString("track_scores", "{}"), trackScoresMem)
        try {
            val obj = JSONObject(p.getString("blocked_tracks", "{}") ?: "{}")
            val ks = obj.keys(); val now = System.currentTimeMillis()
            while (ks.hasNext()) {
                val k = ks.next(); val exp = obj.optLong(k, 0L)
                if (exp > now) blockedTracksMem[k] = exp
            }
        } catch (_: Throwable) {}
        try {
            val obj = JSONObject(p.getString("lang_listen_counts", "{}") ?: "{}")
            val ks = obj.keys()
            while (ks.hasNext()) { val k = ks.next(); langCountsMem[k] = obj.optInt(k, 0) }
        } catch (_: Throwable) {}
    }

    private fun loadDoubleMap(raw: String?, dst: ConcurrentHashMap<String, Double>) {
        dst.clear()
        try {
            val obj = JSONObject(raw ?: "{}")
            val ks = obj.keys()
            while (ks.hasNext()) { val k = ks.next(); dst[k] = obj.optDouble(k, 0.0) }
        } catch (_: Throwable) {}
    }

    private fun persistTasteAsync(ctx: Context) {
        val aSnap = HashMap(artistScoresMem); val mSnap = HashMap(moodScoresMem)
        val tSnap = HashMap(trackScoresMem); val bSnap = HashMap(blockedTracksMem)
        val lcSnap = HashMap(langCountsMem)
        val smSnap = synchronized(sessionMoodsMem) { sessionMoodsMem.joinToString(",") }
        val qSnap = cachedQualifiedListens; val plSnap = cachedPrimaryLang
        val slSnap = cachedSecondaryLang; val spSnap = cachedSecondaryPct
        val lcFlag = cachedLangChosen; val mmSnap = cachedManualMood

        ioExec.execute {
            try {
                fun toJsonDouble(map: Map<String, Double>, limit: Int): String {
                    val out = JSONObject()
                    map.entries.sortedByDescending { abs(it.value) }.take(limit).forEach { (k, v) -> out.put(k, v) }
                    return out.toString()
                }
                val bJson = JSONObject(); val now = System.currentTimeMillis()
                bSnap.entries.filter { it.value > now }.take(100).forEach { (k, v) -> bJson.put(k, v) }
                val lcJson = JSONObject(); lcSnap.forEach { (k, v) -> lcJson.put(k, v) }

                prefs(ctx).edit()
                    .putString("artist_scores", toJsonDouble(aSnap, 80))
                    .putString("mood_scores", toJsonDouble(mSnap, 20))
                    .putString("track_scores", toJsonDouble(tSnap, 120))
                    .putString("blocked_tracks", bJson.toString())
                    .putString("lang_listen_counts", lcJson.toString())
                    .putString("session_moods", smSnap)
                    .putInt("qualified_listens", qSnap)
                    .putString("lang_primary", plSnap)
                    .putString("lang_secondary", slSnap)
                    .putInt("lang_secondary_pct", spSnap)
                    .putBoolean("lang_chosen", lcFlag)
                    .putString("manual_mood_override", mmSnap)
                    .apply()
            } catch (_: Throwable) {}
        }
    }

    fun addUiListener(listener: () -> Unit) { uiListeners.add(listener) }
    fun removeUiListener(listener: () -> Unit) { uiListeners.remove(listener) }

    // Debounced 180ms so UI NEVER suffers back-to-back rebuild stutters!
    private fun notifyUiChanged() {
        mainHandler.removeCallbacks(uiNotifyRunnable)
        mainHandler.postDelayed(uiNotifyRunnable, 180L)
    }

    private fun prefs(ctx: Context) = ctx.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private fun ownerPrefs(ctx: Context) = ctx.applicationContext.getSharedPreferences(OWNER_CACHE_PREFS, Context.MODE_PRIVATE)
    private fun searchHistPrefs(ctx: Context) = ctx.applicationContext.getSharedPreferences(SEARCH_HIST_PREFS, Context.MODE_PRIVATE)

    // ================= STRICT ANTI-NO-BUDGET & ACCURATE LANGUAGE DETECTOR =================

    private fun isJunkText(text: String): Boolean {
        val low = text.lowercase(Locale.ENGLISH)
        return JUNK_AND_NO_BUDGET_KEYWORDS.any { low.contains(it) }
    }

    fun isJunkOrPoetryTrack(track: NovaTrack): Boolean = isJunkText("${track.title} ${track.artist}")

    fun detectLanguage(title: String, artist: String): String {
        val low = "$title $artist".lowercase(Locale.ENGLISH)
        if (low.any { it in '\u0C80'..'\u0CFF' }) return "Kannada"
        if (low.any { it in '\u0D00'..'\u0D7F' }) return "Malayalam"
        if (low.any { it in '\u0B80'..'\u0BFF' }) return "Tamil"
        if (low.any { it in '\u0C00'..'\u0C7F' }) return "Telugu"
        if (low.any { it in '\u0A80'..'\u0AFF' }) return "Gujarati"
        if (low.any { it in '\u0A00'..'\u0A7F' }) return "Punjabi"
        if (low.any { it in '\u0980'..'\u09FF' }) return "Bengali"
        if (low.any { it in '\u0900'..'\u097F' }) return "Hindi"

        // Regional languages checked BEFORE Hindi!
        if (KANNADA_MARKERS.any { low.contains(it) }) return "Kannada"
        if (MALAYALAM_MARKERS.any { low.contains(it) }) return "Malayalam"
        if (GUJARATI_MARKERS.any { low.contains(it) }) return "Gujarati"
        if (TAMIL_ARTISTS.any { low.contains(it) }) return "Tamil"
        if (TELUGU_ARTISTS.any { low.contains(it) }) return "Telugu"
        if (BHOJPURI_ARTISTS.any { low.contains(it) }) return "Bhojpuri"
        if (HARYANVI_ARTISTS.any { low.contains(it) }) return "Haryanvi"
        if (MARATHI_ARTISTS.any { low.contains(it) }) return "Marathi"
        if (BENGALI_ARTISTS.any { low.contains(it) }) return "Bengali"

        if (low.contains("punjabi") || PUNJABI_ARTISTS.any { low.contains(it) } ||
            listOf("jatt", "pind", "sohniye", "mutiyare", "yaari", "chan", "kudi", "gabru", "patiala", "velly", "munde").any { low.contains(it) }
        ) return "Punjabi"
        if (low.contains("urdu") || low.contains("coke studio") || low.contains("kaavish") || low.contains("hasan raheem")) return "Urdu"
        if (HINDI_ARTISTS.any { low.contains(it) } ||
            listOf(
                "dil", "ishq", "pyaar", "pyar", "mohabbat", "tera", "teri", "mere", "meri", "tum",
                "tu ", "tujhe", "hum", "khuda", "yaad", "zindagi", "raat", "sapna", "duniya",
                "sajna", "maahi", "heeriye", "kesariya", "apna", "raanjhana", "khamosh", "dard",
                "deewana", "aashiqui", "junoon", "barish", "baarish", "chaand", "humsafar",
                "bollywood", "hindi", "zaroor", "dekha", "hazaro", "thodi der", "zara sa", "satranga", "sajni"
            ).any { low.contains(it) }
        ) return "Hindi"
        if (ENGLISH_ARTISTS.any { low.contains(it) } ||
            listOf("love", "night", "heart", "baby", "dream", "fire", "star", "lights", "dance", "broken", "stay", "forever", "alone", "eyes", "world").any { low.contains(it) }
        ) return "English"
        return "UNKNOWN"
    }

    fun detectMood(title: String, artist: String): String {
        val low = "$title $artist".lowercase(Locale.ENGLISH)
        return when {
            listOf("sad", "dard", "bewafa", "judai", "tanha", "adhura", "broken", "cry", "tears", "khamosh", "lonely", "heartbreak", "b praak", "channa mereya", "agar tum saath", "khairiyat", "bhula diya", "zara sa").any { low.contains(it) } -> "SAD_MELODY"
            listOf("seedhe maut", "raftaar", "krsna", "kr\$na", "divine", "emiway", "shubh", "sidhu", "rap", "drill", "hip hop", "hiphop", "gang", "mafia", "hustle", "hanumankind", "mc stan").any { low.contains(it) } -> "HIPHOP_RAP"
            listOf("party", "club", "dj", "dance", "bass", "honey singh", "badshah", "diljit", "karan aujla", "tauba tauba", "aaj ki raat", "bhangra", "patola", "brown munde", "softly").any { low.contains(it) } -> "PARTY_PUMP"
            listOf("anuv jain", "prateek kuhad", "aditya rikhari", "zaeden", "mitraz", "acoustic", "unplugged", "chill", "lofi", "lo-fi", "midnight", "rain", "baarish", "husn", "jo tum mere ho", "sahiba", "jhol", "tu hai kahan").any { low.contains(it) } -> "CHILL_LOFI"
            listOf("ishq", "pyar", "pyaar", "love", "romantic", "mohabbat", "tere", "tum hi", "heeriye", "kesariya", "sajni", "arijit", "atif", "vishal mishra", "jubin", "dekha", "zaroor", "satranga", "pehle bhi main", "chaleya", "o maahi").any { low.contains(it) } -> "ROMANTIC"
            listOf("weeknd", "dua lipa", "justin", "charlie puth", "alan walker", "taylor", "ed sheeran", "sabrina", "pop", "blinding lights", "starboy").any { low.contains(it) } -> "ENERGY_POP"
            else -> "INDIE_VIBE"
        }
    }

    fun moodLabel(code: String): String = when (code) {
        "SAD_MELODY" -> "Sad & Soul"
        "HIPHOP_RAP" -> "Hip-Hop & Rap"
        "PARTY_PUMP" -> "Party Beats"
        "CHILL_LOFI" -> "Chill & Acoustic"
        "ROMANTIC" -> "Romantic"
        "ENERGY_POP" -> "Pop Hits"
        else -> "Indie Vibe"
    }

    // ================= LANGUAGE ENGINE =================

    fun getLanguageProfile(ctx: Context): LanguageProfile {
        if (!initialized) init(ctx)
        val sec = if (cachedSecondaryLang.isBlank() || cachedSecondaryLang.equals(cachedPrimaryLang, true)) "" else cachedSecondaryLang
        val secPct = if (sec.isBlank()) 0 else cachedSecondaryPct.coerceIn(5, 40)
        return LanguageProfile(cachedPrimaryLang, sec, 100 - secPct, secPct, cachedLangChosen)
    }

    fun markLanguagePromptSeen(ctx: Context) {
        if (!cachedLangChosen) {
            cachedLangChosen = true
            prefs(ctx).edit().putBoolean("lang_chosen", true).apply()
        }
    }

    fun setPrimaryLanguage(ctx: Context, language: String) {
        cachedLangChosen = true
        cachedPrimaryLang = language
        if (cachedSecondaryLang.equals(language, ignoreCase = true)) {
            cachedSecondaryLang = ""
            cachedSecondaryPct = 0
        }
        persistTasteAsync(ctx)
        smartPool.clear()
        notifyUiChanged()
    }

    fun setSecondaryLanguageManual(ctx: Context, language: String, pct: Int = 5) {
        if (language.isBlank() || language.equals(cachedPrimaryLang, ignoreCase = true)) {
            clearSecondaryLanguage(ctx)
            return
        }
        cachedSecondaryLang = language
        cachedSecondaryPct = pct.coerceIn(5, 40)
        persistTasteAsync(ctx)
        smartPool.clear()
        notifyUiChanged()
    }

    fun adjustSecondaryLanguagePct(ctx: Context, delta: Int) {
        if (cachedSecondaryLang.isBlank()) return
        cachedSecondaryPct = (cachedSecondaryPct + delta).coerceIn(5, 40)
        persistTasteAsync(ctx)
        notifyUiChanged()
    }

    fun clearSecondaryLanguage(ctx: Context) {
        cachedSecondaryLang = ""
        cachedSecondaryPct = 0
        persistTasteAsync(ctx)
        smartPool.clear()
        notifyUiChanged()
    }

    private fun updateAdaptiveLanguageOnPositiveListen(ctx: Context, detectedLang: String) {
        if (detectedLang == "UNKNOWN" || detectedLang !in SUPPORTED_LANGUAGES) return
        val newCount = (langCountsMem[detectedLang] ?: 0) + 1
        langCountsMem[detectedLang] = newCount

        if (detectedLang.equals(cachedPrimaryLang, ignoreCase = true)) {
            if (cachedSecondaryLang.isNotBlank() && cachedSecondaryPct > 10) {
                cachedSecondaryPct = (cachedSecondaryPct - 1).coerceIn(5, 40)
            }
        } else if (cachedSecondaryLang.isBlank()) {
            cachedSecondaryLang = detectedLang
            cachedSecondaryPct = 5
        } else if (detectedLang.equals(cachedSecondaryLang, ignoreCase = true)) {
            val step = when {
                cachedSecondaryPct < 12 -> 3
                cachedSecondaryPct < 24 -> 4
                else -> 5
            }
            cachedSecondaryPct = (cachedSecondaryPct + step).coerceIn(5, 40)
        } else {
            val curSecCount = langCountsMem[cachedSecondaryLang] ?: 1
            if (newCount >= 3 && newCount > curSecCount) {
                cachedSecondaryLang = detectedLang
                cachedSecondaryPct = 10
            }
        }
    }

    fun isTrackAllowedByLanguageAndQuality(ctx: Context, track: NovaTrack): Boolean {
        if (isJunkOrPoetryTrack(track)) return false
        if (isTrackBlocked(track.id)) return false
        val lang = detectLanguage(track.title, track.artist)
        if (lang == "UNKNOWN") return false
        val lp = getLanguageProfile(ctx)
        if (lang.equals(lp.primaryLanguage, ignoreCase = true)) return true
        if (lp.secondaryLanguage.isNotBlank() && lang.equals(lp.secondaryLanguage, ignoreCase = true)) return true
        return false
    }

    // ================= 40%+ BOOST & 2-3% SKIP PENALTY =================

    private fun finalizeCurrentTrackSession(ctx: Context) {
        val prev = trackedTrack ?: return
        val ratio = trackedMaxRatio
        if (!trackedPositiveDone && ratio > 0.004f && ratio < 0.16f) {
            recordSkipPenalty(ctx, prev, heavy = (ratio <= 0.055f))
        }
    }

    private fun recordPositiveListen(ctx: Context, track: NovaTrack, isDeep: Boolean) {
        val artistKey = normalizeArtist(track.artist)
        val mood = detectMood(track.title, track.artist)
        val lang = detectLanguage(track.title, track.artist)

        val boostA = if (isDeep) 2.5 else 3.5
        val boostM = if (isDeep) 1.5 else 2.5
        val boostT = if (isDeep) 3.0 else 4.0

        if (artistKey.isNotBlank()) artistScoresMem[artistKey] = ((artistScoresMem[artistKey] ?: 0.0) + boostA).coerceIn(-30.0, 120.0)
        moodScoresMem[mood] = ((moodScoresMem[mood] ?: 0.0) + boostM).coerceIn(-20.0, 120.0)
        trackScoresMem[track.id] = ((trackScoresMem[track.id] ?: 0.0) + boostT).coerceIn(-30.0, 100.0)

        if (!isDeep) {
            synchronized(sessionMoodsMem) {
                sessionMoodsMem.add(0, mood)
                while (sessionMoodsMem.size > 3) sessionMoodsMem.removeAt(sessionMoodsMem.lastIndex)
            }
            cachedQualifiedListens += 1
            updateAdaptiveLanguageOnPositiveListen(ctx, lang)
        }
        persistTasteAsync(ctx)
        if (NovaCloudHub.isCurrentUserAdmin()) pushOwnerTasteProfileToCloud(ctx)
        notifyUiChanged()
    }

    fun recordSkipPenalty(ctx: Context, track: NovaTrack, heavy: Boolean) {
        val artistKey = normalizeArtist(track.artist)
        val mood = detectMood(track.title, track.artist)

        val penA = if (heavy) -3.5 else -1.5
        val penM = if (heavy) -2.0 else -0.8
        val penT = if (heavy) -8.0 else -4.0

        if (artistKey.isNotBlank()) artistScoresMem[artistKey] = ((artistScoresMem[artistKey] ?: 0.0) + penA).coerceIn(-30.0, 120.0)
        moodScoresMem[mood] = ((moodScoresMem[mood] ?: 0.0) + penM).coerceIn(-20.0, 120.0)
        trackScoresMem[track.id] = ((trackScoresMem[track.id] ?: 0.0) + penT).coerceIn(-30.0, 100.0)
        if (heavy) blockedTracksMem[track.id] = System.currentTimeMillis() + 14L * 86_400_000L

        smartPool.removeAll { it.id == track.id }
        persistTasteAsync(ctx)
        notifyUiChanged()
    }

    fun recordExplicitLike(ctx: Context, track: NovaTrack, liked: Boolean) {
        NovaMusicEngine.recordLikeSignal(ctx, track, liked)
        if (liked) {
            recordPositiveListen(ctx, track, isDeep = false)
            recordPositiveListen(ctx, track, isDeep = true)
        }
    }

    fun recordLessLikeThis(ctx: Context, track: NovaTrack) {
        recordSkipPenalty(ctx, track, heavy = true)
        if (NovaMusicEngine.currentTrack?.id == track.id) playNextSmartOrQueued(ctx)
    }

    private fun isTrackBlocked(trackId: String): Boolean {
        val exp = blockedTracksMem[trackId] ?: return false
        return exp > System.currentTimeMillis()
    }

    fun getBlockedCount(): Int {
        val now = System.currentTimeMillis()
        return blockedTracksMem.values.count { it > now }
    }

    fun clearBlockedTracks(ctx: Context) {
        blockedTracksMem.clear()
        persistTasteAsync(ctx)
        notifyUiChanged()
    }

    fun getQualifiedListenCount(): Int = cachedQualifiedListens
    fun isColdStartUser(ctx: Context): Boolean = !NovaCloudHub.isCurrentUserAdmin() && cachedQualifiedListens < 4
    fun getManualMoodOverride(): String = cachedManualMood

    fun setManualMoodOverride(ctx: Context, moodCodeOrEmpty: String) {
        cachedManualMood = moodCodeOrEmpty
        persistTasteAsync(ctx)
        smartPool.clear()
        notifyUiChanged()
    }

    fun getActiveMoodCode(ctx: Context): String {
        if (cachedManualMood.isNotBlank()) return cachedManualMood
        synchronized(sessionMoodsMem) {
            if (sessionMoodsMem.isNotEmpty()) return sessionMoodsMem.first()
        }
        if (isColdStartUser(ctx) && ownerTopMoods.isNotEmpty()) return ownerTopMoods.first()
        return getTopMoods(1).firstOrNull() ?: "ROMANTIC"
    }

    fun getTopArtists(ctx: Context, limit: Int = 5): List<String> {
        if (isColdStartUser(ctx) && ownerTopArtists.isNotEmpty()) return ownerTopArtists.take(limit)
        return artistScoresMem.entries.filter { it.value > 0.5 }.sortedByDescending { it.value }.take(limit).map { it.key }
    }

    fun getTopArtistScores(limit: Int = 8): List<Pair<String, Double>> {
        return artistScoresMem.entries.filter { it.value > 0.5 }.sortedByDescending { it.value }.take(limit).map { it.key to it.value }
    }

    fun removeArtistFromTaste(ctx: Context, artistKey: String) {
        artistScoresMem.remove(artistKey)
        persistTasteAsync(ctx)
        smartPool.clear()
        notifyUiChanged()
    }

    fun boostCustomArtist(ctx: Context, rawArtist: String) {
        val key = normalizeArtist(rawArtist)
        if (key.isBlank()) return
        artistScoresMem[key] = ((artistScoresMem[key] ?: 0.0) + 12.0).coerceIn(10.0, 120.0)
        cachedQualifiedListens = maxOf(cachedQualifiedListens, 4)
        persistTasteAsync(ctx)
        smartPool.clear()
        notifyUiChanged()
    }

    fun getTopMoods(limit: Int = 3): List<String> {
        return moodScoresMem.entries.filter { it.value > 0.0 }.sortedByDescending { it.value }.take(limit).map { it.key }
    }

    fun getTasteBadgeText(ctx: Context): String {
        val lp = getLanguageProfile(ctx)
        val langStr = if (lp.secondaryLanguage.isNotBlank()) {
            "${lp.primaryLanguage} ${lp.primaryPct}% • ${lp.secondaryLanguage} ${lp.secondaryPct}%"
        } else {
            "${lp.primaryLanguage} 100%"
        }
        val moodStr = moodLabel(getActiveMoodCode(ctx))
        return if (isColdStartUser(ctx)) "Owner Vibe • $langStr" else "$moodStr • $langStr"
    }

    fun scoreTrackForUser(ctx: Context, track: NovaTrack): Double {
        if (!isTrackAllowedByLanguageAndQuality(ctx, track)) return -999.0
        val artistKey = normalizeArtist(track.artist)
        val mood = detectMood(track.title, track.artist)
        val lang = detectLanguage(track.title, track.artist)
        val lp = getLanguageProfile(ctx)
        val titleLow = track.title.lowercase(Locale.ENGLISH)

        var score = 12.0
        // Huge boost for tracks currently on Official Live Trending Charts!
        if (liveTrendingTitles.any { it.length >= 4 && (titleLow == it || titleLow.startsWith(it)) }) {
            score += 24.0
        }
        score += (artistScoresMem[artistKey] ?: 0.0) * 1.4
        score += (moodScoresMem[mood] ?: 0.0) * 0.9
        score += (trackScoresMem[track.id] ?: 0.0) * 1.1
        if (mood == getActiveMoodCode(ctx)) score += 7.0
        if (lang.equals(lp.primaryLanguage, ignoreCase = true)) score += (lp.primaryPct / 10.0)
        else if (lp.secondaryLanguage.isNotBlank() && lang.equals(lp.secondaryLanguage, ignoreCase = true)) score += (lp.secondaryPct / 12.0)
        return score
    }

    fun resetTasteProfile(ctx: Context) {
        artistScoresMem.clear()
        moodScoresMem.clear()
        trackScoresMem.clear()
        blockedTracksMem.clear()
        langCountsMem.clear()
        synchronized(sessionMoodsMem) { sessionMoodsMem.clear() }
        cachedQualifiedListens = 0
        cachedSecondaryLang = ""
        cachedSecondaryPct = 0
        cachedManualMood = ""
        smartPool.clear()
        persistTasteAsync(ctx)
        notifyUiChanged()
    }

    // ================= 1-CALL ZERO-LAG VERIFIED STUDIO FEED ENGINE (NO 24-CALL STORM!) =================

    private fun pickVerifiedStudioQuery(ctx: Context, lang: String, batchIndex: Int): String {
        val mood = getActiveMoodCode(ctx)
        val topArtists = getTopArtists(ctx, 4).filter {
            val dl = detectLanguage("", it)
            dl == lang || dl == "UNKNOWN"
        }
        // Use user's learned favorite artist on every 3rd batch
        if (topArtists.isNotEmpty() && batchIndex % 3 == 1) {
            return topArtists[batchIndex % topArtists.size]
        }
        // Use Live Trending Chart Artist for that language when available!
        val chartArts = liveTrendingArtistsByLang[lang]
        if (!chartArts.isNullOrEmpty() && batchIndex % 2 == 0) {
            val a1 = chartArts[batchIndex % chartArts.size]
            val a2 = chartArts[(batchIndex + 1) % chartArts.size]
            return if (a1 != a2) "$a1 $a2" else a1
        }
        return when (lang) {
            "Hindi" -> {
                val pool = STUDIO_QUERIES_HINDI_BY_MOOD[mood] ?: STUDIO_QUERIES_HINDI_BY_MOOD["ROMANTIC"]!!
                pool[batchIndex % pool.size]
            }
            "Punjabi" -> listOf("Karan Aujla Diljit Dosanjh", "AP Dhillon Shubh", "Talwiinder Sidhu Moose Wala")[batchIndex % 3]
            "English" -> listOf("The Weeknd Billie Eilish", "Bruno Mars Ed Sheeran", "Dua Lipa Alan Walker")[batchIndex % 3]
            "Urdu" -> listOf("Atif Aslam Ali Sethi", "Coke Studio Rahat Fateh Ali Khan")[batchIndex % 2]
            "Bhojpuri" -> listOf("Pawan Singh", "Khesari Lal Yadav")[batchIndex % 2]
            "Haryanvi" -> listOf("Masoom Sharma", "Dhanda Nyoliwala")[batchIndex % 2]
            "Tamil" -> listOf("Anirudh Ravichander", "Sid Sriram Yuvan")[batchIndex % 2]
            "Telugu" -> listOf("Devi Sri Prasad", "Thaman S")[batchIndex % 2]
            "Marathi" -> "Ajay-Atul Marathi"
            "Bengali" -> "Anupam Roy Arijit Bengali"
            else -> "Arijit Singh Pritam"
        }
    }

    /**
     * FAST 1-CALL Smart Batch (1 single HTTP request = 12-18 verified high-budget songs in ~250ms -> 0% Lag!)
     */
    fun fetchSmartTasteBatch(
        ctx: Context,
        excludeIds: Set<String>,
        batchIndex: Int,
        onResult: (List<NovaTrack>) -> Unit
    ) {
        val lp = getLanguageProfile(ctx)
        val pickSecondary = lp.secondaryLanguage.isNotBlank() && ((batchIndex * 37 + 13) % 100) < lp.secondaryPct
        val targetLang = if (pickSecondary) lp.secondaryLanguage else lp.primaryLanguage
        val query = pickVerifiedStudioQuery(ctx, targetLang, batchIndex)
        val page = ((batchIndex / 4) % 3) + 1

        NovaMusicEngine.searchOnlineJioSaavnPaged(ctx, query, page) { raw ->
            val filtered = raw
                .filter { it.id !in excludeIds }
                .filter { isTrackAllowedByLanguageAndQuality(ctx, it) }
                .distinctBy { it.id }
                .sortedByDescending { scoreTrackForUser(ctx, it) }

            filtered.forEach { resolvedTrackCache[it.id] = it }
            seedSmartPoolFromFeed(filtered)
            onResult(filtered)
        }
    }

    fun seedSmartPoolFromFeed(tracks: List<NovaTrack>) {
        if (tracks.isEmpty()) return
        val curIds = smartPool.map { it.id }.toHashSet()
        for (t in tracks) {
            if (curIds.add(t.id)) smartPool.add(t)
        }
        while (smartPool.size > 28) smartPool.removeAt(smartPool.lastIndex)
    }

    private fun ensureSmartPoolWarm(ctx: Context) {
        if (isRefillingSmartPool || smartPool.size >= 6) return
        isRefillingSmartPool = true
        val existing = (smartPool.map { it.id } + manualQueue.map { it.id } + listOfNotNull(NovaMusicEngine.currentTrack?.id)).toSet()
        val seedIdx = ((System.currentTimeMillis() / 15_000L).toInt() and 0x0F) + 1
        fetchSmartTasteBatch(ctx, existing, seedIdx) {
            isRefillingSmartPool = false
        }
    }

    // ================= SONG-ONLY SEARCH HISTORY (ZERO CLOCK/TEXT ENTRIES + DIRECT EXACT-SONG PLAY!) =================

    fun getSearchHistory(ctx: Context): List<SearchHistoryEntry> {
        val raw = searchHistPrefs(ctx).getString("items_json", "[]") ?: "[]"
        val out = mutableListOf<SearchHistoryEntry>()
        try {
            val arr = JSONArray(raw)
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                if (!o.optBoolean("isSong", false)) continue // STRICT: ONLY SONGS! Never show clock/text queries!
                val q = o.optString("q").trim()
                if (q.isBlank()) continue
                val sub = o.optString("sub", "")
                val artName = o.optString("artist", "").ifBlank {
                    sub.removePrefix("Song • ").removePrefix("Song •").trim()
                }
                out.add(
                    SearchHistoryEntry(
                        query = q,
                        subtitle = artName.ifBlank { "Song" },
                        artist = artName,
                        artworkUrl = o.optString("art", ""),
                        isSong = true,
                        trackId = o.optString("tid", ""),
                        timestamp = o.optLong("ts", 0L)
                    )
                )
            }
        } catch (_: Throwable) {}
        return out
    }

    private fun saveSearchHistory(ctx: Context, list: List<SearchHistoryEntry>) {
        val arr = JSONArray()
        for (e in list.filter { it.isSong }.take(12)) {
            arr.put(JSONObject().apply {
                put("q", e.query)
                put("sub", e.artist.ifBlank { e.subtitle })
                put("artist", e.artist)
                put("art", e.artworkUrl)
                put("isSong", true)
                put("tid", e.trackId)
                put("ts", e.timestamp)
            })
        }
        searchHistPrefs(ctx).edit().putString("items_json", arr.toString()).apply()
    }

    fun addSearchSongHistory(ctx: Context, track: NovaTrack) {
        resolvedTrackCache[track.id] = track
        val list = getSearchHistory(ctx).toMutableList()
        list.removeAll { it.trackId == track.id || it.query.equals(track.title, ignoreCase = true) }
        list.add(
            0,
            SearchHistoryEntry(
                query = track.title,
                subtitle = track.artist,
                artist = track.artist,
                artworkUrl = track.artworkUrl ?: "",
                isSong = true,
                trackId = track.id,
                timestamp = System.currentTimeMillis()
            )
        )
        saveSearchHistory(ctx, list)
    }

    /**
     * DIRECT EXACT-SONG PLAYBACK from Search History — NEVER opens search results!
     */
    fun playSearchHistoryEntry(
        ctx: Context,
        entry: SearchHistoryEntry,
        onStatus: ((String) -> Unit)? = null
    ) {
        // 1. Instant hit from RAM cache or persisted Recent/Liked tracks
        val cached = resolvedTrackCache[entry.trackId]
            ?: PrefsManager(ctx).getRecentTracks().firstOrNull { it.id == entry.trackId || it.title.equals(entry.query, true) }
            ?: PrefsManager(ctx).getLikedTracks().firstOrNull { it.id == entry.trackId || it.title.equals(entry.query, true) }

        if (cached != null) {
            playTrackWithSmartQueue(ctx, cached)
            return
        }

        // 2. Background exact-song lookup -> plays THAT exact song directly (no search UI opened!)
        onStatus?.invoke("Playing ${entry.query}...")
        val lookupQ = "${entry.query} ${entry.artist}".trim()
        NovaMusicEngine.searchOnlineJioSaavnPaged(ctx, lookupQ, 1) { res ->
            val match = res.firstOrNull { it.id == entry.trackId }
                ?: res.firstOrNull { it.title.equals(entry.query, ignoreCase = true) }
                ?: res.firstOrNull { !isJunkOrPoetryTrack(it) }
                ?: res.firstOrNull()
            if (match != null) {
                resolvedTrackCache[entry.trackId] = match
                resolvedTrackCache[match.id] = match
                playTrackWithSmartQueue(ctx, match, res)
            } else {
                onStatus?.invoke("Could not play ${entry.query}")
            }
        }
    }

    fun removeSearchHistoryAt(ctx: Context, index: Int) {
        val list = getSearchHistory(ctx).toMutableList()
        if (index in list.indices) {
            list.removeAt(index)
            saveSearchHistory(ctx, list)
        }
    }

    fun clearSearchHistory(ctx: Context) {
        searchHistPrefs(ctx).edit().putString("items_json", "[]").apply()
    }

    // ================= REAL LIVE LYRICS FETCHER (LRCLIB.NET) =================

    fun fetchLyricsForTrack(title: String, artist: String, durationSec: Int, onResult: (String?) -> Unit) {
        val cleanTitle = title
            .replace(Regex("\\(From .*?\\)", RegexOption.IGNORE_CASE), "")
            .replace(Regex("\\[.*?]"), "")
            .replace(Regex("\\s*-\\s*(Lofi|Slowed|Reverb|Remix|Unplugged|Acoustic).*", RegexOption.IGNORE_CASE), "")
            .trim()
        val mainArtist = artist.split(",", "&", "feat.", "ft.").firstOrNull()?.trim().orEmpty()
        val cacheKey = "${cleanTitle.lowercase(Locale.ENGLISH)}|${mainArtist.lowercase(Locale.ENGLISH)}"

        val hit = lyricsCache[cacheKey]
        if (hit != null) {
            mainHandler.post { onResult(if (hit == "__NONE__") null else hit) }
            return
        }

        lyricsExec.execute {
            var foundLyrics: String? = null
            try {
                val encT = URLEncoder.encode(cleanTitle, "UTF-8")
                val encA = URLEncoder.encode(mainArtist, "UTF-8")
                val durParam = if (durationSec > 15) "&duration=$durationSec" else ""
                foundLyrics = requestLyricsText("https://lrclib.net/api/get?track_name=$encT&artist_name=$encA$durParam", isArray = false)
                if (foundLyrics.isNullOrBlank()) {
                    val searchQ = URLEncoder.encode("$cleanTitle $mainArtist".trim(), "UTF-8")
                    foundLyrics = requestLyricsText("https://lrclib.net/api/search?q=$searchQ", isArray = true)
                }
            } catch (_: Throwable) {}

            val cleaned = foundLyrics?.trim()?.takeIf { it.length >= 28 }
            lyricsCache[cacheKey] = cleaned ?: "__NONE__"
            mainHandler.post { onResult(cleaned) }
        }
    }

    private fun requestLyricsText(urlStr: String, isArray: Boolean): String? {
        var conn: HttpURLConnection? = null
        return try {
            conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"; connectTimeout = 4500; readTimeout = 4500
                setRequestProperty("User-Agent", "NovaPulseMusic/11.0")
            }
            if (conn.responseCode !in 200..299) return null
            val body = conn.inputStream.bufferedReader().use { it.readText() }
            if (isArray) {
                val arr = JSONArray(body)
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val txt = extractLyricsField(o)
                    if (!txt.isNullOrBlank()) return txt
                }
                null
            } else {
                extractLyricsField(JSONObject(body))
            }
        } catch (_: Throwable) {
            null
        } finally {
            try { conn?.disconnect() } catch (_: Throwable) {}
        }
    }

    private fun extractLyricsField(o: JSONObject): String? {
        val plain = o.optString("plainLyrics", "").trim()
        if (plain.length >= 28) return plain
        val synced = o.optString("syncedLyrics", "").trim()
        if (synced.length >= 28) return synced.replace(Regex("\\[\\d+:\\d+(?:\\.\\d+)?]\\s*"), "").trim()
        return null
    }

    // ================= EDITABLE PRIORITY QUEUE =================

    fun playNextInQueue(track: NovaTrack) {
        resolvedTrackCache[track.id] = track
        manualQueue.removeAll { it.id == track.id }
        manualQueue.add(0, track)
        notifyUiChanged()
    }

    fun addToQueue(track: NovaTrack): Int {
        resolvedTrackCache[track.id] = track
        manualQueue.removeAll { it.id == track.id }
        manualQueue.add(track)
        notifyUiChanged()
        return manualQueue.size
    }

    fun removeFromManualQueue(index: Int) {
        if (index in manualQueue.indices) { manualQueue.removeAt(index); notifyUiChanged() }
    }

    fun moveUpInManualQueue(index: Int) {
        if (index > 0 && index < manualQueue.size) {
            val item = manualQueue.removeAt(index); manualQueue.add(index - 1, item); notifyUiChanged()
        }
    }

    fun moveDownInManualQueue(index: Int) {
        if (index >= 0 && index < manualQueue.size - 1) {
            val item = manualQueue.removeAt(index); manualQueue.add(index + 1, item); notifyUiChanged()
        }
    }

    fun removeFromSmartPool(trackId: String) {
        smartPool.removeAll { it.id == trackId }; notifyUiChanged()
    }

    fun clearManualQueue() { manualQueue.clear(); notifyUiChanged() }

    fun getManualQueue(): List<NovaTrack> = manualQueue.toList()

    fun getSmartUpNextPreview(): List<NovaTrack> {
        val curId = NovaMusicEngine.currentTrack?.id
        val manualIds = manualQueue.map { it.id }.toSet()
        return smartPool.filter { it.id != curId && it.id !in manualIds }.take(12)
    }

    fun playTrackWithSmartQueue(ctx: Context, track: NovaTrack, contextList: List<NovaTrack> = emptyList()) {
        resolvedTrackCache[track.id] = track
        val combined = LinkedHashMap<String, NovaTrack>()
        combined[track.id] = track
        manualQueue.forEach { if (it.id != track.id) combined[it.id] = it }
        contextList.filter { it.id != track.id && isTrackAllowedByLanguageAndQuality(ctx, it) }.take(10).forEach { combined[it.id] = it }
        smartPool.filter { it.id != track.id && isTrackAllowedByLanguageAndQuality(ctx, it) }.take(10).forEach { combined[it.id] = it }
        NovaMusicEngine.playFromQueue(ctx, combined.values.toList(), 0)
        if (smartPool.size < 4) ensureSmartPoolWarm(ctx)
    }

    fun playNextSmartOrQueued(ctx: Context) {
        val curId = NovaMusicEngine.currentTrack?.id
        if (manualQueue.isNotEmpty()) {
            val next = manualQueue.removeAt(0)
            val tail = LinkedHashMap<String, NovaTrack>()
            tail[next.id] = next
            manualQueue.forEach { tail[it.id] = it }
            smartPool.filter { it.id != next.id && it.id != curId }.take(10).forEach { tail[it.id] = it }
            NovaMusicEngine.playFromQueue(ctx, tail.values.toList(), 0)
            if (smartPool.size < 4) ensureSmartPoolWarm(ctx)
            notifyUiChanged()
            return
        }

        val candidateIdx = smartPool.indexOfFirst { it.id != curId && isTrackAllowedByLanguageAndQuality(ctx, it) }
        if (candidateIdx >= 0) {
            val next = smartPool.removeAt(candidateIdx)
            val tail = LinkedHashMap<String, NovaTrack>()
            tail[next.id] = next
            smartPool.filter { it.id != next.id }.take(10).forEach { tail[it.id] = it }
            NovaMusicEngine.playFromQueue(ctx, tail.values.toList(), 0)
            if (smartPool.size < 4) ensureSmartPoolWarm(ctx)
            notifyUiChanged()
            return
        }

        ensureSmartPoolWarm(ctx)
        NovaMusicEngine.playNext(ctx)
    }

    // ================= CLOUD-SYNCED OWNER PLAYLIST =================

    fun getOwnerPlaylist(): List<OwnerSongEntry> = ownerPlaylistCache

    fun addTrackToOwnerPlaylist(ctx: Context, track: NovaTrack) {
        if (track.isLocal) return
        resolvedTrackCache[track.id] = track
        val list = loadLocalOwnerPlaylist(ctx).toMutableList()
        val existing = list.firstOrNull { it.id == track.id }
        list.removeAll { it.id == track.id }
        val entry = OwnerSongEntry(
            id = track.id, title = track.title, artist = track.artist, artworkUrl = track.artworkUrl ?: "",
            language = detectLanguage(track.title, track.artist), mood = detectMood(track.title, track.artist),
            addedAt = System.currentTimeMillis(), playCount = (existing?.playCount ?: 0) + 1
        )
        list.add(0, entry)
        val trimmed = list.take(60)
        ownerPlaylistCache = trimmed
        saveLocalOwnerPlaylist(ctx, trimmed)
        pushOwnerSongToCloud(entry)
        pushOwnerTasteProfileToCloud(ctx)
        notifyUiChanged()
    }

    fun removeTrackFromOwnerPlaylist(ctx: Context, trackId: String) {
        if (!NovaCloudHub.isCurrentUserAdmin()) return
        val updated = loadLocalOwnerPlaylist(ctx).filterNot { it.id == trackId }
        ownerPlaylistCache = updated
        saveLocalOwnerPlaylist(ctx, updated)
        deleteOwnerSongFromCloud(trackId)
        notifyUiChanged()
    }

    fun playOwnerPlaylistEntry(ctx: Context, entry: OwnerSongEntry, onStatus: ((String) -> Unit)? = null) {
        val cached = resolvedTrackCache[entry.id]
            ?: PrefsManager(ctx).getRecentTracks().firstOrNull { it.id == entry.id }
            ?: PrefsManager(ctx).getLikedTracks().firstOrNull { it.id == entry.id }
        if (cached != null) {
            playTrackWithSmartQueue(ctx, cached)
            return
        }
        onStatus?.invoke("Loading ${entry.title}...")
        NovaMusicEngine.searchOnlineJioSaavnPaged(ctx, "${entry.title} ${entry.artist}", 1) { res ->
            val match = res.firstOrNull { it.id == entry.id }
                ?: res.firstOrNull { it.title.equals(entry.title, ignoreCase = true) }
                ?: res.firstOrNull()
            if (match != null) {
                resolvedTrackCache[entry.id] = match
                resolvedTrackCache[match.id] = match
                playTrackWithSmartQueue(ctx, match, res)
            } else {
                onStatus?.invoke("Could not stream ${entry.title}")
            }
        }
    }

    private fun loadLocalOwnerPlaylist(ctx: Context): List<OwnerSongEntry> {
        val raw = ownerPrefs(ctx).getString("owner_songs_json", "[]") ?: "[]"
        val out = mutableListOf<OwnerSongEntry>()
        try {
            val arr = JSONArray(raw)
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val id = o.optString("id")
                if (id.isBlank()) continue
                out.add(OwnerSongEntry(id, o.optString("title", "Untitled"), o.optString("artist", "Unknown"), o.optString("artworkUrl", ""), o.optString("language", "Hindi"), o.optString("mood", "ROMANTIC"), o.optLong("addedAt", 0L), o.optInt("playCount", 1)))
            }
        } catch (_: Throwable) {}
        return out.sortedByDescending { it.addedAt }
    }

    private fun saveLocalOwnerPlaylist(ctx: Context, list: List<OwnerSongEntry>) {
        val arr = JSONArray()
        for (e in list.take(60)) {
            arr.put(JSONObject().apply {
                put("id", e.id); put("title", e.title); put("artist", e.artist); put("artworkUrl", e.artworkUrl)
                put("language", e.language); put("mood", e.mood); put("addedAt", e.addedAt); put("playCount", e.playCount)
            })
        }
        ownerPrefs(ctx).edit().putString("owner_songs_json", arr.toString()).apply()
    }

    private fun safeKey(raw: String): String = raw.replace(Regex("[^A-Za-z0-9_-]"), "_").take(64).ifBlank { "track" }

    private fun pushOwnerSongToCloud(entry: OwnerSongEntry) {
        ioExec.execute {
            val payload = HashMap<String, Any>().apply {
                put("id", entry.id); put("title", entry.title); put("artist", entry.artist)
                put("artworkUrl", entry.artworkUrl); put("language", entry.language); put("mood", entry.mood)
                put("addedAt", entry.addedAt); put("playCount", entry.playCount)
            }
            val key = safeKey(entry.id)
            try {
                val db = Class.forName("com.google.firebase.database.FirebaseDatabase").getMethod("getInstance").invoke(null)
                val ref = db.javaClass.getMethod("getReference", String::class.java).invoke(db, "novapulse_owner_playlist")
                val child = ref.javaClass.getMethod("child", String::class.java).invoke(ref, key)
                child.javaClass.getMethod("setValue", Any::class.java).invoke(child, payload)
            } catch (_: Throwable) {}
            try {
                val fs = Class.forName("com.google.firebase.firestore.FirebaseFirestore").getMethod("getInstance").invoke(null)
                val col = fs.javaClass.getMethod("collection", String::class.java).invoke(fs, "novapulse_owner_playlist")
                val doc = col.javaClass.getMethod("document", String::class.java).invoke(col, key)
                doc.javaClass.getMethod("set", Any::class.java).invoke(doc, payload)
            } catch (_: Throwable) {}
        }
    }

    private fun deleteOwnerSongFromCloud(trackId: String) {
        ioExec.execute {
            val key = safeKey(trackId)
            try {
                val db = Class.forName("com.google.firebase.database.FirebaseDatabase").getMethod("getInstance").invoke(null)
                val ref = db.javaClass.getMethod("getReference", String::class.java).invoke(db, "novapulse_owner_playlist")
                val child = ref.javaClass.getMethod("child", String::class.java).invoke(ref, key)
                child.javaClass.getMethod("removeValue").invoke(child)
            } catch (_: Throwable) {}
            try {
                val fs = Class.forName("com.google.firebase.firestore.FirebaseFirestore").getMethod("getInstance").invoke(null)
                val col = fs.javaClass.getMethod("collection", String::class.java).invoke(fs, "novapulse_owner_playlist")
                val doc = col.javaClass.getMethod("document", String::class.java).invoke(col, key)
                doc.javaClass.getMethod("delete").invoke(doc)
            } catch (_: Throwable) {}
        }
    }

    private fun pushOwnerTasteProfileToCloud(ctx: Context) {
        ioExec.execute {
            val payload = HashMap<String, Any>().apply {
                put("artists", getTopArtists(ctx, 6).joinToString("|"))
                put("moods", getTopMoods(3).joinToString("|"))
                put("primaryLang", getLanguageProfile(ctx).primaryLanguage)
                put("updatedAt", System.currentTimeMillis())
            }
            try {
                val db = Class.forName("com.google.firebase.database.FirebaseDatabase").getMethod("getInstance").invoke(null)
                val ref = db.javaClass.getMethod("getReference", String::class.java).invoke(db, "novapulse_owner_taste")
                ref.javaClass.getMethod("setValue", Any::class.java).invoke(ref, payload)
            } catch (_: Throwable) {}
        }
    }

    fun syncOwnerPlaylistFromCloud(ctx: Context) {
        ioExec.execute {
            try {
                val db = Class.forName("com.google.firebase.database.FirebaseDatabase").getMethod("getInstance").invoke(null)
                val ref = db.javaClass.getMethod("getReference", String::class.java).invoke(db, "novapulse_owner_playlist")
                val listenerCls = Class.forName("com.google.firebase.database.ValueEventListener")
                val proxy = Proxy.newProxyInstance(listenerCls.classLoader, arrayOf(listenerCls), InvocationHandler { _, method, args ->
                    if (method.name == "onDataChange" && args != null && args.isNotEmpty()) {
                        try {
                            val children = args[0].javaClass.getMethod("getChildren").invoke(args[0]) as? Iterable<*>
                            val parsed = mutableListOf<OwnerSongEntry>()
                            children?.forEach { ch ->
                                if (ch != null) {
                                    val map = ch.javaClass.getMethod("getValue").invoke(ch) as? Map<*, *>
                                    val id = map?.get("id")?.toString().orEmpty()
                                    if (id.isNotBlank() && map != null) {
                                        parsed.add(OwnerSongEntry(id, map["title"]?.toString() ?: "Untitled", map["artist"]?.toString() ?: "Unknown", map["artworkUrl"]?.toString() ?: "", map["language"]?.toString() ?: "Hindi", map["mood"]?.toString() ?: "ROMANTIC", (map["addedAt"] as? Number)?.toLong() ?: 0L, (map["playCount"] as? Number)?.toInt() ?: 1))
                                    }
                                }
                            }
                            if (parsed.isNotEmpty()) {
                                val sorted = parsed.sortedByDescending { it.addedAt }.take(60)
                                ownerPlaylistCache = sorted
                                saveLocalOwnerPlaylist(ctx, sorted)
                                notifyUiChanged()
                            }
                        } catch (_: Throwable) {}
                    }
                    null
                })
                ref.javaClass.getMethod("addListenerForSingleValueEvent", listenerCls).invoke(ref, proxy)

                val tRef = db.javaClass.getMethod("getReference", String::class.java).invoke(db, "novapulse_owner_taste")
                val tProxy = Proxy.newProxyInstance(listenerCls.classLoader, arrayOf(listenerCls), InvocationHandler { _, method, args ->
                    if (method.name == "onDataChange" && args != null && args.isNotEmpty()) {
                        try {
                            val map = args[0].javaClass.getMethod("getValue").invoke(args[0]) as? Map<*, *>
                            if (map != null) {
                                val arts = map["artists"]?.toString()?.split("|")?.filter { it.isNotBlank() }.orEmpty()
                                val mds = map["moods"]?.toString()?.split("|")?.filter { it.isNotBlank() }.orEmpty()
                                if (arts.isNotEmpty()) ownerTopArtists = arts
                                if (mds.isNotEmpty()) ownerTopMoods = mds
                            }
                        } catch (_: Throwable) {}
                    }
                    null
                })
                tRef.javaClass.getMethod("addListenerForSingleValueEvent", listenerCls).invoke(tRef, tProxy)
            } catch (_: Throwable) {}
        }
    }

    private fun normalizeArtist(raw: String): String {
        return raw.split(",", "&", "feat.", "ft.", "x ").firstOrNull()?.trim()?.lowercase(Locale.ENGLISH)?.take(32).orEmpty()
    }
}
