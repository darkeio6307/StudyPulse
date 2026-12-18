package com.darkeio.studypulse

import android.content.Context
import android.os.Handler
import android.os.Looper
import org.json.JSONArray
import org.json.JSONObject
import java.lang.reflect.InvocationHandler
import java.lang.reflect.Proxy
import java.util.Locale
import java.util.concurrent.Executors
import kotlin.math.abs

/**
 * NovaSpotifyTasteEngine v1.0
 * - 40%+ Positive Taste Boost (Artist + Mood + Language)
 * - 2-3% Early-Skip Penalty + 14-Day Cooldown Block
 * - 80%+ Owner Auto-Add to Cloud-Synced "Owner Playlist" (Realtime DB / Firestore via safe reflection)
 * - Cold-Start Mirroring: New users (< 4 qualified listens) inherit Owner Playlist & Owner Taste
 * - Adaptive Multi-Language Engine: 1st Language (default Hindi) + Auto-Learned 2nd Language (95/5 -> 60/40 max cap)
 * - Zero Poetry / Podcast / Status / Ringtone Junk Filter
 * - Priority User Queue (Play Next / Add to Queue / Remove / Auto-Next Integration)
 */
object NovaSpotifyTasteEngine {

    private const val PREFS_NAME = "novapulse_spotify_taste_v1"
    private const val OWNER_CACHE_PREFS = "novapulse_owner_playlist_v1"

    val SUPPORTED_LANGUAGES = listOf(
        "Hindi", "Punjabi", "English", "Bhojpuri", "Haryanvi",
        "Urdu", "Tamil", "Telugu", "Marathi", "Bengali"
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

    private val mainHandler = Handler(Looper.getMainLooper())
    private val ioExec = Executors.newSingleThreadExecutor()

    private var initialized = false
    private var appCtx: Context? = null

    // Live Playback Session Tracker (0% CPU when paused)
    private var trackedTrack: NovaTrack? = null
    private var trackedMaxRatio: Float = 0f
    private var trackedMaxPosMs: Long = 0L
    private var trackedPositiveDone = false
    private var trackedDeepDone = false
    private var trackedOwnerDone = false
    private var autoAdvancingNow = false

    // Priority User Manual Queue ("Play Next" / "Add to Queue") + Smart Tail Pool
    private val manualQueue = ArrayList<NovaTrack>()
    private val smartPool = ArrayList<NovaTrack>()
    private val resolvedTrackCache = LinkedHashMap<String, NovaTrack>()

    @Volatile
    private var ownerPlaylistCache: List<OwnerSongEntry> = emptyList()
    @Volatile
    private var ownerTopMoods: List<String> = listOf("ROMANTIC", "CHILL_LOFI", "SAD_MELODY")
    @Volatile
    private var ownerTopArtists: List<String> = emptyList()
    @Volatile
    private var isRefillingSmartPool = false

    private val uiListeners = LinkedHashSet<() -> Unit>()

    // Hard-blocked Poetry / Podcast / Dialogue / Status / Ringtone junk keywords
    private val JUNK_KEYWORDS = listOf(
        "poetry", "poet", "shayari", "shayri", "kavita", "nazm", "ghazal recitation",
        "podcast", "episode", "ep.", "ep ", "speech", "motivational", "dialogue",
        "monologue", "story", "audiobook", "ringtone", "whatsapp status", "status video",
        "comedy", "standup", "interview", "news", "aarti", "chalisa", "mantra",
        "karaoke", "8d audio", "8d song", "mashup non stop", "lofi slowed reverb 1 hour"
    )

    private val HINDI_ARTISTS = listOf(
        "arijit", "pritam", "shreya", "atif", "vishal mishra", "jubin", "darshan raval",
        "mohit chauhan", "sonu nigam", "kk", "armaan malik", "sachet", "parampara",
        "amit trivedi", "mithoon", "sachin-jigar", "vishal-shekhar", "anuv jain",
        "aditya rikhari", "prateek kuhad", "mitraz", "zaeden", "faheem abdullah",
        "tanishk", "b praak", "tulsi kumar", "neha kakkar", "asees kaur", "rochak kohli",
        "shilpa rao", "raghav chaitanya", "papon", "rahat fateh", "mustafa zahid",
        "alisha chinai", "udit narayan", "kumar sanu", "alka yagnik", "lata", "kishore",
        "rafi", "seedhe maut", "raftaar", "kr\$na", "krsna", "divine", "emiway", "king"
    )

    private val PUNJABI_ARTISTS = listOf(
        "diljit", "karan aujla", "ap dhillon", "shubh", "sidhu moose", "gurinder gill",
        "talwiinder", "ammy virk", "harrdy sandhu", "jass manak", "guru randhawa",
        "parmish", "babbu maan", "satinder sartaaj", "gippy grewal", "nirvair pannu",
        "cheema y", "navaan sandhu", "arslan nizami", "kaka", "mankirt", "jordan sandhu",
        "sunanda sharma", "nimrat khaira", "garry sandhu", "sharry mann", "prophec"
    )

    private val ENGLISH_ARTISTS = listOf(
        "the weeknd", "weeknd", "billie eilish", "taylor swift", "ed sheeran", "drake",
        "justin bieber", "dua lipa", "alan walker", "charlie puth", "shawn mendes",
        "ariana grande", "bruno mars", "coldplay", "imagine dragons", "eminem", "travis scott",
        "post malone", "lana del rey", "arctic monkeys", "cigarettes after sex", "jvke",
        "harry styles", "olivia rodrigo", "sabrina carpenter", "sza", "kendrick", "future",
        "maroon 5", "chainsmokers", "avicii", "marshmello", "calvin harris", "adele", "zayn"
    )

    private val BHOJPURI_ARTISTS = listOf(
        "pawan singh", "khesari lal", "nirahua", "ritesh pandey", "pramod premi",
        "neelkamal", "shilpi raj", "antriksha", "ankush raja", "arvind akela", "kallu"
    )

    private val HARYANVI_ARTISTS = listOf(
        "masoom sharma", "sapna choudhary", "renuka panwar", "gulzaar chhaniwala",
        "dhanda nyoliwala", "khasa aala chahar", "ajay hooda", "amit saini", "sumit goswami"
    )

    private val TAMIL_ARTISTS = listOf(
        "anirudh", "yuvan shankar", "g. v. prakash", "gv prakash", "harris jayaraj",
        "sid sriram", "dhanush", "santhosh narayanan", "hiphop tamizha", "ilayaraja"
    )

    private val TELUGU_ARTISTS = listOf(
        "devi sri prasad", "thaman", "ss thaman", "ram miriyala", "mangli",
        "anurag kulkarni", "keeravani", "m. m. keeravani", "sri krishna"
    )

    private val MARATHI_ARTISTS = listOf("ajay-atul", "ajay atul", "avadhoot gupte", "aditya gadhvi")
    private val BENGALI_ARTISTS = listOf("anupam roy", "fossils", "rupam islam", "nachiketa")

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

                        // 1) >= 40% Listen -> Positive Taste Signal + Adaptive 2nd Language Learning!
                        if (!trackedPositiveDone && trackedMaxRatio >= 0.40f && (trackedMaxPosMs >= 15_000L || dur <= 40_000L)) {
                            trackedPositiveDone = true
                            recordPositiveListen(ctx, cur, isDeep = false)
                        }
                        // 2) >= 75% Listen -> Extra deep affinity boost
                        if (!trackedDeepDone && trackedMaxRatio >= 0.75f) {
                            trackedDeepDone = true
                            recordPositiveListen(ctx, cur, isDeep = true)
                        }
                        // 3) >= 80% Listen by Owner/Admin -> Auto-add to Cloud "Owner Playlist"!
                        if (!trackedOwnerDone && trackedMaxRatio >= 0.80f && !cur.isLocal && NovaCloudHub.isCurrentUserAdmin()) {
                            trackedOwnerDone = true
                            addTrackToOwnerPlaylist(ctx, cur)
                        }
                        // 4) Seamless Priority Queue / Language-Balanced Auto-Next Handoff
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
            if (track != null) {
                resolvedTrackCache[track.id] = track
            }
            val prev = trackedTrack
            if (track?.id != prev?.id) {
                if (prev != null) {
                    finalizeCurrentTrackSession(ctx)
                }
                trackedTrack = track
                trackedMaxRatio = 0f
                trackedMaxPosMs = 0L
                trackedPositiveDone = false
                trackedDeepDone = false
                trackedOwnerDone = false
                if (track != null) {
                    ensureSmartPoolWarm(ctx)
                }
            }
            mainHandler.removeCallbacks(progressWatcher)
            if (playing && track != null) {
                mainHandler.postDelayed(progressWatcher, 1000L)
            }
            notifyUiChanged()
        }
    }

    fun init(ctx: Context) {
        appCtx = ctx.applicationContext
        if (initialized) return
        initialized = true
        ownerPlaylistCache = loadLocalOwnerPlaylist(ctx.applicationContext)
        NovaMusicEngine.addListener(engineListener)
        syncOwnerPlaylistFromCloud(ctx.applicationContext)
    }

    fun addUiListener(listener: () -> Unit) {
        uiListeners.add(listener)
    }

    fun removeUiListener(listener: () -> Unit) {
        uiListeners.remove(listener)
    }

    private fun notifyUiChanged() {
        mainHandler.post {
            for (l in uiListeners.toList()) {
                try { l.invoke() } catch (_: Throwable) {}
            }
        }
    }

    private fun prefs(ctx: Context) =
        ctx.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private fun ownerPrefs(ctx: Context) =
        ctx.applicationContext.getSharedPreferences(OWNER_CACHE_PREFS, Context.MODE_PRIVATE)

    // ================= JUNK, LANGUAGE & MOOD CLASSIFIER =================

    fun isJunkOrPoetryTrack(track: NovaTrack): Boolean {
        val text = "${track.title} ${track.artist}".lowercase(Locale.ENGLISH)
        return JUNK_KEYWORDS.any { text.contains(it) }
    }

    fun detectLanguage(title: String, artist: String): String {
        val low = "$title $artist".lowercase(Locale.ENGLISH)
        if (low.any { it in '\u0900'..'\u097F' }) return "Hindi"
        if (low.any { it in '\u0A00'..'\u0A7F' }) return "Punjabi"
        if (low.any { it in '\u0B80'..'\u0BFF' }) return "Tamil"
        if (low.any { it in '\u0C00'..'\u0C7F' }) return "Telugu"
        if (low.any { it in '\u0980'..'\u09FF' }) return "Bengali"

        if (low.contains("bhojpuri") || BHOJPURI_ARTISTS.any { low.contains(it) }) return "Bhojpuri"
        if (low.contains("haryanvi") || HARYANVI_ARTISTS.any { low.contains(it) }) return "Haryanvi"
        if (low.contains("punjabi") || PUNJABI_ARTISTS.any { low.contains(it) } ||
            listOf("jatt", "pind", "sohniye", "mutiyare", "yaari", "chan", "kudi", "gabru", "patiala", "velly", "munde").any { low.contains(it) }
        ) return "Punjabi"
        if (low.contains("tamil") || TAMIL_ARTISTS.any { low.contains(it) }) return "Tamil"
        if (low.contains("telugu") || TELUGU_ARTISTS.any { low.contains(it) }) return "Telugu"
        if (low.contains("marathi") || MARATHI_ARTISTS.any { low.contains(it) }) return "Marathi"
        if (low.contains("bengali") || BENGALI_ARTISTS.any { low.contains(it) }) return "Bengali"
        if (low.contains("urdu") || low.contains("coke studio") || low.contains("kaavish") || low.contains("hasan raheem")) return "Urdu"
        if (HINDI_ARTISTS.any { low.contains(it) } ||
            listOf(
                "dil", "ishq", "pyaar", "pyar", "mohabbat", "tera", "teri", "mere", "meri", "tum",
                "tu ", "tujhe", "hum", "khuda", "yaad", "zindagi", "raat", "sapna", "duniya",
                "sajna", "maahi", "heeriye", "kesariya", "apna", "raanjhana", "khamosh", "dard",
                "deewana", "aashiqui", "junoon", "barish", "baarish", "chaand", "humsafar",
                "bollywood", "hindi"
            ).any { low.contains(it) }
        ) return "Hindi"
        if (ENGLISH_ARTISTS.any { low.contains(it) } ||
            listOf(
                "love", "night", "heart", "baby", "dream", "fire", "star", "lights", "dance",
                "broken", "stay", "forever", "alone", "mind", "eyes", "world", "time", "without",
                "feat.", "remix", "radio edit"
            ).any { low.contains(it) }
        ) return "English"
        return "UNKNOWN"
    }

    fun detectMood(title: String, artist: String): String {
        val low = "$title $artist".lowercase(Locale.ENGLISH)
        return when {
            listOf("sad", "dard", "bewafa", "judai", "tanha", "adhura", "broken", "cry", "tears", "khamosh", "lonely", "heartbreak", "b praak", "channa mereya", "agar tum saath").any { low.contains(it) } -> "SAD_MELODY"
            listOf("seedhe maut", "raftaar", "krsna", "kr\$na", "divine", "emiway", "shubh", "sidhu", "rap", "drill", "hip hop", "hiphop", "gang", "mafia", "hustle").any { low.contains(it) } -> "HIPHOP_RAP"
            listOf("party", "club", "dj", "dance", "bass", "honey singh", "badshah", "diljit", "karan aujla", "ap dhillon", "bhangra", "patola", "brown munde").any { low.contains(it) } -> "PARTY_PUMP"
            listOf("anuv jain", "prateek kuhad", "aditya rikhari", "zaeden", "mitraz", "acoustic", "unplugged", "chill", "lofi", "lo-fi", "midnight", "rain", "baarish", "husn", "jo tum mere ho").any { low.contains(it) } -> "CHILL_LOFI"
            listOf("ishq", "pyar", "pyaar", "love", "romantic", "mohabbat", "tere", "tum hi", "heeriye", "kesariya", "sajni", "arijit", "atif", "vishal mishra", "jubin").any { low.contains(it) } -> "ROMANTIC"
            listOf("weeknd", "dua lipa", "justin", "charlie puth", "alan walker", "taylor", "ed sheeran", "pop").any { low.contains(it) } -> "ENERGY_POP"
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

    // ================= LANGUAGE ENGINE (95/5 -> 60/40 MAX CAP) =================

    fun getLanguageProfile(ctx: Context): LanguageProfile {
        val p = prefs(ctx)
        val hasChosen = p.getBoolean("lang_chosen", false)
        val primary = p.getString("lang_primary", "Hindi")?.takeIf { it.isNotBlank() } ?: "Hindi"
        val secondary = p.getString("lang_secondary", "") ?: ""
        val secPct = if (secondary.isBlank() || secondary.equals(primary, true)) {
            0
        } else {
            p.getInt("lang_secondary_pct", 5).coerceIn(5, 40)
        }
        return LanguageProfile(
            primaryLanguage = primary,
            secondaryLanguage = if (secPct > 0) secondary else "",
            primaryPct = 100 - secPct,
            secondaryPct = secPct,
            hasChosenLanguage = hasChosen
        )
    }

    fun setPrimaryLanguage(ctx: Context, language: String) {
        val p = prefs(ctx)
        val oldSec = p.getString("lang_secondary", "") ?: ""
        val editor = p.edit()
            .putBoolean("lang_chosen", true)
            .putString("lang_primary", language)
        if (oldSec.equals(language, ignoreCase = true)) {
            editor.putString("lang_secondary", "").putInt("lang_secondary_pct", 0)
        }
        editor.apply()
        smartPool.clear()
        ensureSmartPoolWarm(ctx)
        notifyUiChanged()
    }

    private fun updateAdaptiveLanguageOnPositiveListen(ctx: Context, detectedLang: String) {
        if (detectedLang == "UNKNOWN" || detectedLang.isBlank()) return
        val p = prefs(ctx)
        val primary = p.getString("lang_primary", "Hindi")?.takeIf { it.isNotBlank() } ?: "Hindi"
        val curSec = p.getString("lang_secondary", "") ?: ""
        val curSecPct = p.getInt("lang_secondary_pct", 0)

        val countsJson = JSONObject(p.getString("lang_listen_counts", "{}") ?: "{}")
        val newCount = countsJson.optInt(detectedLang, 0) + 1
        countsJson.put(detectedLang, newCount)

        val ed = p.edit().putString("lang_listen_counts", countsJson.toString())

        if (detectedLang.equals(primary, ignoreCase = true)) {
            if (curSec.isNotBlank() && curSecPct > 10) {
                ed.putInt("lang_secondary_pct", (curSecPct - 1).coerceIn(5, 40))
            }
        } else if (curSec.isBlank()) {
            // Starts strictly at 95% Primary / 5% Secondary!
            ed.putString("lang_secondary", detectedLang)
                .putInt("lang_secondary_pct", 5)
        } else if (detectedLang.equals(curSec, ignoreCase = true)) {
            // Smooth curve: 5 -> 8 -> 12 -> 16 -> 21 -> 26 -> 31 -> 36 -> 40 (HARD CAP 40%!)
            val step = when {
                curSecPct < 12 -> 3
                curSecPct < 24 -> 4
                else -> 5
            }
            ed.putInt("lang_secondary_pct", (curSecPct + step).coerceIn(5, 40))
        } else {
            val curSecCount = countsJson.optInt(curSec, 1)
            if (newCount >= 3 && newCount > curSecCount) {
                ed.putString("lang_secondary", detectedLang)
                    .putInt("lang_secondary_pct", 10)
            }
        }
        ed.apply()
    }

    fun isTrackAllowedByLanguageAndQuality(ctx: Context, track: NovaTrack): Boolean {
        if (isJunkOrPoetryTrack(track)) return false
        if (isTrackBlocked(ctx, track.id)) return false
        val lang = detectLanguage(track.title, track.artist)
        if (lang == "UNKNOWN") return true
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
            val isInstantSkip = ratio <= 0.055f // catches exact 2-3% skips!
            recordSkipPenalty(ctx, prev, heavy = isInstantSkip)
        }
    }

    private fun recordPositiveListen(ctx: Context, track: NovaTrack, isDeep: Boolean) {
        ioExec.execute {
            try {
                val p = prefs(ctx)
                val artistKey = normalizeArtist(track.artist)
                val mood = detectMood(track.title, track.artist)
                val lang = detectLanguage(track.title, track.artist)

                val aMap = JSONObject(p.getString("artist_scores", "{}") ?: "{}")
                val mMap = JSONObject(p.getString("mood_scores", "{}") ?: "{}")
                val tMap = JSONObject(p.getString("track_scores", "{}") ?: "{}")

                val boostA = if (isDeep) 2.5 else 3.5
                val boostM = if (isDeep) 1.5 else 2.5
                val boostT = if (isDeep) 3.0 else 4.0

                if (artistKey.isNotBlank()) aMap.put(artistKey, (aMap.optDouble(artistKey, 0.0) + boostA).coerceIn(-30.0, 120.0))
                mMap.put(mood, (mMap.optDouble(mood, 0.0) + boostM).coerceIn(-20.0, 120.0))
                tMap.put(track.id, (tMap.optDouble(track.id, 0.0) + boostT).coerceIn(-30.0, 100.0))

                val recentMoods = (p.getString("session_moods", "") ?: "")
                    .split(",").filter { it.isNotBlank() }.toMutableList()
                if (!isDeep) {
                    recentMoods.add(0, mood)
                    while (recentMoods.size > 3) recentMoods.removeAt(recentMoods.lastIndex)
                }

                val qCount = if (isDeep) p.getInt("qualified_listens", 0) else p.getInt("qualified_listens", 0) + 1
                p.edit()
                    .putString("artist_scores", trimJsonMap(aMap, 80))
                    .putString("mood_scores", mMap.toString())
                    .putString("track_scores", trimJsonMap(tMap, 120))
                    .putString("session_moods", recentMoods.joinToString(","))
                    .putInt("qualified_listens", qCount)
                    .apply()

                if (!isDeep) {
                    updateAdaptiveLanguageOnPositiveListen(ctx, lang)
                }

                if (NovaCloudHub.isCurrentUserAdmin()) {
                    pushOwnerTasteProfileToCloud(ctx)
                }
                notifyUiChanged()
            } catch (_: Throwable) {
            }
        }
    }

    fun recordSkipPenalty(ctx: Context, track: NovaTrack, heavy: Boolean) {
        ioExec.execute {
            try {
                val p = prefs(ctx)
                val artistKey = normalizeArtist(track.artist)
                val mood = detectMood(track.title, track.artist)

                val aMap = JSONObject(p.getString("artist_scores", "{}") ?: "{}")
                val mMap = JSONObject(p.getString("mood_scores", "{}") ?: "{}")
                val tMap = JSONObject(p.getString("track_scores", "{}") ?: "{}")
                val blockMap = JSONObject(p.getString("blocked_tracks", "{}") ?: "{}")

                val penA = if (heavy) -3.5 else -1.5
                val penM = if (heavy) -2.0 else -0.8
                val penT = if (heavy) -8.0 else -4.0

                if (artistKey.isNotBlank()) aMap.put(artistKey, (aMap.optDouble(artistKey, 0.0) + penA).coerceIn(-30.0, 120.0))
                mMap.put(mood, (mMap.optDouble(mood, 0.0) + penM).coerceIn(-20.0, 120.0))
                tMap.put(track.id, (tMap.optDouble(track.id, 0.0) + penT).coerceIn(-30.0, 100.0))
                if (heavy) {
                    blockMap.put(track.id, System.currentTimeMillis() + 14L * 86_400_000L)
                }

                p.edit()
                    .putString("artist_scores", trimJsonMap(aMap, 80))
                    .putString("mood_scores", mMap.toString())
                    .putString("track_scores", trimJsonMap(tMap, 120))
                    .putString("blocked_tracks", trimJsonMap(blockMap, 100))
                    .apply()
                smartPool.removeAll { it.id == track.id }
                notifyUiChanged()
            } catch (_: Throwable) {
            }
        }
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
        if (NovaMusicEngine.currentTrack?.id == track.id) {
            playNextSmartOrQueued(ctx)
        }
    }

    private fun isTrackBlocked(ctx: Context, trackId: String): Boolean {
        val raw = prefs(ctx).getString("blocked_tracks", "{}") ?: "{}"
        return try {
            val exp = JSONObject(raw).optLong(trackId, 0L)
            exp > System.currentTimeMillis()
        } catch (_: Throwable) {
            false
        }
    }

    fun isColdStartUser(ctx: Context): Boolean {
        return !NovaCloudHub.isCurrentUserAdmin() && prefs(ctx).getInt("qualified_listens", 0) < 4
    }

    fun getActiveMoodCode(ctx: Context): String {
        val p = prefs(ctx)
        val session = (p.getString("session_moods", "") ?: "").split(",").filter { it.isNotBlank() }
        if (session.isNotEmpty()) return session.first()
        if (isColdStartUser(ctx) && ownerTopMoods.isNotEmpty()) return ownerTopMoods.first()
        return getTopMoods(ctx).firstOrNull() ?: "ROMANTIC"
    }

    fun getTopArtists(ctx: Context, limit: Int = 5): List<String> {
        if (isColdStartUser(ctx) && ownerTopArtists.isNotEmpty()) return ownerTopArtists.take(limit)
        return try {
            val map = JSONObject(prefs(ctx).getString("artist_scores", "{}") ?: "{}")
            val pairs = mutableListOf<Pair<String, Double>>()
            val keys = map.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                val v = map.optDouble(k, 0.0)
                if (v > 0.5) pairs.add(k to v)
            }
            pairs.sortedByDescending { it.second }.take(limit).map { it.first }
        } catch (_: Throwable) {
            emptyList()
        }
    }

    fun getTopMoods(ctx: Context, limit: Int = 3): List<String> {
        return try {
            val map = JSONObject(prefs(ctx).getString("mood_scores", "{}") ?: "{}")
            val pairs = mutableListOf<Pair<String, Double>>()
            val keys = map.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                val v = map.optDouble(k, 0.0)
                if (v > 0.0) pairs.add(k to v)
            }
            pairs.sortedByDescending { it.second }.take(limit).map { it.first }
        } catch (_: Throwable) {
            emptyList()
        }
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
        val p = prefs(ctx)
        val aMap = try { JSONObject(p.getString("artist_scores", "{}") ?: "{}") } catch (_: Throwable) { JSONObject() }
        val mMap = try { JSONObject(p.getString("mood_scores", "{}") ?: "{}") } catch (_: Throwable) { JSONObject() }
        val tMap = try { JSONObject(p.getString("track_scores", "{}") ?: "{}") } catch (_: Throwable) { JSONObject() }

        val artistKey = normalizeArtist(track.artist)
        val mood = detectMood(track.title, track.artist)
        val lang = detectLanguage(track.title, track.artist)
        val lp = getLanguageProfile(ctx)

        var score = 10.0
        score += aMap.optDouble(artistKey, 0.0) * 1.4
        score += mMap.optDouble(mood, 0.0) * 0.9
        score += tMap.optDouble(track.id, 0.0) * 1.1
        if (mood == getActiveMoodCode(ctx)) score += 6.0
        if (lang.equals(lp.primaryLanguage, ignoreCase = true)) {
            score += (lp.primaryPct / 10.0)
        } else if (lp.secondaryLanguage.isNotBlank() && lang.equals(lp.secondaryLanguage, ignoreCase = true)) {
            score += (lp.secondaryPct / 12.0)
        }
        return score
    }

    fun resetTasteProfile(ctx: Context) {
        val lp = getLanguageProfile(ctx)
        prefs(ctx).edit()
            .remove("artist_scores")
            .remove("mood_scores")
            .remove("track_scores")
            .remove("blocked_tracks")
            .remove("session_moods")
            .putInt("qualified_listens", 0)
            .putString("lang_secondary", "")
            .putInt("lang_secondary_pct", 0)
            .putString("lang_listen_counts", "{}")
            .putString("lang_primary", lp.primaryLanguage)
            .apply()
        smartPool.clear()
        notifyUiChanged()
    }

    // ================= PRIORITY MANUAL QUEUE + SMART AUTO-NEXT ENGINE =================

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
        if (index in manualQueue.indices) {
            manualQueue.removeAt(index)
            notifyUiChanged()
        }
    }

    fun moveUpInManualQueue(index: Int) {
        if (index > 0 && index < manualQueue.size) {
            val item = manualQueue.removeAt(index)
            manualQueue.add(index - 1, item)
            notifyUiChanged()
        }
    }

    fun clearManualQueue() {
        manualQueue.clear()
        notifyUiChanged()
    }

    fun getManualQueue(): List<NovaTrack> = manualQueue.toList()

    fun getSmartUpNextPreview(): List<NovaTrack> {
        val curId = NovaMusicEngine.currentTrack?.id
        val manualIds = manualQueue.map { it.id }.toSet()
        return smartPool.filter { it.id != curId && it.id !in manualIds }.take(14)
    }

    fun playTrackWithSmartQueue(ctx: Context, track: NovaTrack, contextList: List<NovaTrack> = emptyList()) {
        resolvedTrackCache[track.id] = track
        val combined = LinkedHashMap<String, NovaTrack>()
        combined[track.id] = track
        manualQueue.forEach { if (it.id != track.id) combined[it.id] = it }
        contextList.filter { it.id != track.id && !isJunkOrPoetryTrack(it) }.take(12).forEach { combined[it.id] = it }
        smartPool.filter { it.id != track.id && isTrackAllowedByLanguageAndQuality(ctx, it) }.take(10).forEach { combined[it.id] = it }
        NovaMusicEngine.playFromQueue(ctx, combined.values.toList(), 0)
        ensureSmartPoolWarm(ctx)
        notifyUiChanged()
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
            ensureSmartPoolWarm(ctx)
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
            ensureSmartPoolWarm(ctx)
            notifyUiChanged()
            return
        }

        ensureSmartPoolWarm(ctx)
        NovaMusicEngine.playNext(ctx)
    }

    fun fetchSmartTasteBatch(
        ctx: Context,
        excludeIds: Set<String>,
        batchIndex: Int,
        onResult: (List<NovaTrack>) -> Unit
    ) {
        val lp = getLanguageProfile(ctx)
        val pickSecondary = lp.secondaryLanguage.isNotBlank() &&
            ((batchIndex * 37 + 13) % 100) < lp.secondaryPct
        val targetLang = if (pickSecondary) lp.secondaryLanguage else lp.primaryLanguage

        val query = buildSmartQueryFor(ctx, targetLang, batchIndex)
        val page = ((batchIndex / 3) % 4) + 1

        NovaMusicEngine.searchOnlineJioSaavnPaged(ctx, query, page) { raw ->
            val filtered = raw
                .filter { it.id !in excludeIds }
                .filter { isTrackAllowedByLanguageAndQuality(ctx, it) }
                .sortedByDescending { scoreTrackForUser(ctx, it) }
            filtered.forEach { resolvedTrackCache[it.id] = it }
            onResult(filtered)
        }
    }

    private fun buildSmartQueryFor(ctx: Context, lang: String, batchIndex: Int): String {
        val mood = getActiveMoodCode(ctx)
        val topArtists = getTopArtists(ctx, 5)
        val matchingArtist = topArtists.firstOrNull { art ->
            val dl = detectLanguage("", art)
            dl == lang || dl == "UNKNOWN"
        }

        if (matchingArtist != null && batchIndex % 2 == 0) {
            return "$matchingArtist $lang songs"
        }

        val moodWords = when (mood) {
            "SAD_MELODY" -> listOf("sad heart touching", "emotional melody", "arijit sad")
            "HIPHOP_RAP" -> listOf("hip hop rap", "desi hip hop", "rap hits")
            "PARTY_PUMP" -> listOf("party dance hits", "latest club hits", "bass boost")
            "CHILL_LOFI" -> listOf("chill acoustic", "late night vibes", "unplugged")
            "ROMANTIC" -> listOf("romantic love hits", "best love songs", "melody hits")
            "ENERGY_POP" -> listOf("trending pop hits", "top chart songs", "viral hits")
            else -> listOf("indie chill hits", "trending songs", "top hits")
        }
        val mWord = moodWords[batchIndex % moodWords.size]
        return when (lang) {
            "Hindi" -> listOf("latest hindi $mWord", "bollywood $mWord", "top hindi songs 2026", "arijit singh vishal mishra hindi")[batchIndex % 4]
            "Punjabi" -> listOf("latest punjabi $mWord", "karan aujla diljit punjabi hits", "ap dhillon shubh punjabi")[batchIndex % 3]
            "English" -> listOf("top english $mWord", "the weeknd pop hits", "global viral english songs")[batchIndex % 3]
            "Bhojpuri" -> "latest bhojpuri hit songs"
            "Haryanvi" -> "latest haryanvi hit songs"
            "Urdu" -> "urdu acoustic coke studio hits"
            else -> "latest $lang hit songs"
        }
    }

    private fun ensureSmartPoolWarm(ctx: Context) {
        if (isRefillingSmartPool || smartPool.size >= 6) return
        isRefillingSmartPool = true
        val existing = (smartPool.map { it.id } + manualQueue.map { it.id } + listOfNotNull(NovaMusicEngine.currentTrack?.id)).toSet()
        val seedIdx = (System.currentTimeMillis() / 1000L).toInt() and 0xFF
        fetchSmartTasteBatch(ctx, existing, seedIdx) { batch ->
            isRefillingSmartPool = false
            if (batch.isNotEmpty()) {
                val curIds = smartPool.map { it.id }.toHashSet()
                for (t in batch) {
                    if (curIds.add(t.id)) smartPool.add(t)
                }
                while (smartPool.size > 28) smartPool.removeAt(smartPool.lastIndex)
                notifyUiChanged()
            }
        }
    }

    // ================= CLOUD-SYNCED "OWNER PLAYLIST" (80%+ AUTO-ADD) =================

    fun getOwnerPlaylist(): List<OwnerSongEntry> = ownerPlaylistCache

    fun addTrackToOwnerPlaylist(ctx: Context, track: NovaTrack) {
        if (track.isLocal) return
        resolvedTrackCache[track.id] = track
        val list = loadLocalOwnerPlaylist(ctx).toMutableList()
        val existing = list.firstOrNull { it.id == track.id }
        list.removeAll { it.id == track.id }
        val entry = OwnerSongEntry(
            id = track.id,
            title = track.title,
            artist = track.artist,
            artworkUrl = track.artworkUrl ?: "",
            language = detectLanguage(track.title, track.artist),
            mood = detectMood(track.title, track.artist),
            addedAt = System.currentTimeMillis(),
            playCount = (existing?.playCount ?: 0) + 1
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

    fun playOwnerPlaylistEntry(
        ctx: Context,
        entry: OwnerSongEntry,
        onStatus: ((String) -> Unit)? = null
    ) {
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
                out.add(
                    OwnerSongEntry(
                        id = id,
                        title = o.optString("title", "Untitled"),
                        artist = o.optString("artist", "Unknown"),
                        artworkUrl = o.optString("artworkUrl", ""),
                        language = o.optString("language", "Hindi"),
                        mood = o.optString("mood", "ROMANTIC"),
                        addedAt = o.optLong("addedAt", 0L),
                        playCount = o.optInt("playCount", 1)
                    )
                )
            }
        } catch (_: Throwable) {
        }
        return out.sortedByDescending { it.addedAt }
    }

    private fun saveLocalOwnerPlaylist(ctx: Context, list: List<OwnerSongEntry>) {
        val arr = JSONArray()
        for (e in list.take(60)) {
            arr.put(JSONObject().apply {
                put("id", e.id)
                put("title", e.title)
                put("artist", e.artist)
                put("artworkUrl", e.artworkUrl)
                put("language", e.language)
                put("mood", e.mood)
                put("addedAt", e.addedAt)
                put("playCount", e.playCount)
            })
        }
        ownerPrefs(ctx).edit().putString("owner_songs_json", arr.toString()).apply()
    }

    // ================= SAFE REFLECTION FIREBASE CLOUD SYNC =================

    private fun safeKey(raw: String): String =
        raw.replace(Regex("[^A-Za-z0-9_-]"), "_").take(64).ifBlank { "track" }

    private fun pushOwnerSongToCloud(entry: OwnerSongEntry) {
        ioExec.execute {
            val payload = HashMap<String, Any>().apply {
                put("id", entry.id)
                put("title", entry.title)
                put("artist", entry.artist)
                put("artworkUrl", entry.artworkUrl)
                put("language", entry.language)
                put("mood", entry.mood)
                put("addedAt", entry.addedAt)
                put("playCount", entry.playCount)
            }
            val key = safeKey(entry.id)
            try {
                val dbCls = Class.forName("com.google.firebase.database.FirebaseDatabase")
                val db = dbCls.getMethod("getInstance").invoke(null)
                val ref = db.javaClass.getMethod("getReference", String::class.java).invoke(db, "novapulse_owner_playlist")
                val child = ref.javaClass.getMethod("child", String::class.java).invoke(ref, key)
                child.javaClass.getMethod("setValue", Any::class.java).invoke(child, payload)
            } catch (_: Throwable) {
            }
            try {
                val fsCls = Class.forName("com.google.firebase.firestore.FirebaseFirestore")
                val fs = fsCls.getMethod("getInstance").invoke(null)
                val col = fs.javaClass.getMethod("collection", String::class.java).invoke(fs, "novapulse_owner_playlist")
                val doc = col.javaClass.getMethod("document", String::class.java).invoke(col, key)
                doc.javaClass.getMethod("set", Any::class.java).invoke(doc, payload)
            } catch (_: Throwable) {
            }
        }
    }

    private fun deleteOwnerSongFromCloud(trackId: String) {
        ioExec.execute {
            val key = safeKey(trackId)
            try {
                val dbCls = Class.forName("com.google.firebase.database.FirebaseDatabase")
                val db = dbCls.getMethod("getInstance").invoke(null)
                val ref = db.javaClass.getMethod("getReference", String::class.java).invoke(db, "novapulse_owner_playlist")
                val child = ref.javaClass.getMethod("child", String::class.java).invoke(ref, key)
                child.javaClass.getMethod("removeValue").invoke(child)
            } catch (_: Throwable) {}
            try {
                val fsCls = Class.forName("com.google.firebase.firestore.FirebaseFirestore")
                val fs = fsCls.getMethod("getInstance").invoke(null)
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
                put("moods", getTopMoods(ctx, 3).joinToString("|"))
                put("primaryLang", getLanguageProfile(ctx).primaryLanguage)
                put("updatedAt", System.currentTimeMillis())
            }
            try {
                val dbCls = Class.forName("com.google.firebase.database.FirebaseDatabase")
                val db = dbCls.getMethod("getInstance").invoke(null)
                val ref = db.javaClass.getMethod("getReference", String::class.java).invoke(db, "novapulse_owner_taste")
                ref.javaClass.getMethod("setValue", Any::class.java).invoke(ref, payload)
            } catch (_: Throwable) {}
        }
    }

    fun syncOwnerPlaylistFromCloud(ctx: Context) {
        ioExec.execute {
            try {
                val dbCls = Class.forName("com.google.firebase.database.FirebaseDatabase")
                val db = dbCls.getMethod("getInstance").invoke(null)
                val ref = db.javaClass.getMethod("getReference", String::class.java).invoke(db, "novapulse_owner_playlist")
                val listenerCls = Class.forName("com.google.firebase.database.ValueEventListener")
                val proxy = Proxy.newProxyInstance(
                    listenerCls.classLoader,
                    arrayOf(listenerCls),
                    InvocationHandler { _, method, args ->
                        if (method.name == "onDataChange" && args != null && args.isNotEmpty()) {
                            try {
                                val snap = args[0]
                                val children = snap.javaClass.getMethod("getChildren").invoke(snap) as? Iterable<*>
                                val parsed = mutableListOf<OwnerSongEntry>()
                                children?.forEach { ch ->
                                    if (ch != null) {
                                        val map = ch.javaClass.getMethod("getValue").invoke(ch) as? Map<*, *>
                                        if (map != null) {
                                            val id = map["id"]?.toString().orEmpty()
                                            if (id.isNotBlank()) {
                                                parsed.add(
                                                    OwnerSongEntry(
                                                        id = id,
                                                        title = map["title"]?.toString() ?: "Untitled",
                                                        artist = map["artist"]?.toString() ?: "Unknown",
                                                        artworkUrl = map["artworkUrl"]?.toString() ?: "",
                                                        language = map["language"]?.toString() ?: "Hindi",
                                                        mood = map["mood"]?.toString() ?: "ROMANTIC",
                                                        addedAt = (map["addedAt"] as? Number)?.toLong() ?: 0L,
                                                        playCount = (map["playCount"] as? Number)?.toInt() ?: 1
                                                    )
                                                )
                                            }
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
                    }
                )
                ref.javaClass.getMethod("addListenerForSingleValueEvent", listenerCls).invoke(ref, proxy)

                val tRef = db.javaClass.getMethod("getReference", String::class.java).invoke(db, "novapulse_owner_taste")
                val tProxy = Proxy.newProxyInstance(
                    listenerCls.classLoader,
                    arrayOf(listenerCls),
                    InvocationHandler { _, method, args ->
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
                    }
                )
                tRef.javaClass.getMethod("addListenerForSingleValueEvent", listenerCls).invoke(tRef, tProxy)
            } catch (_: Throwable) {
            }
        }
    }

    private fun normalizeArtist(raw: String): String {
        return raw.split(",", "&", "feat.", "ft.", "x ").firstOrNull()
            ?.trim()?.lowercase(Locale.ENGLISH)?.take(32).orEmpty()
    }

    private fun trimJsonMap(obj: JSONObject, maxEntries: Int): String {
        if (obj.length() <= maxEntries) return obj.toString()
        val list = mutableListOf<Pair<String, Double>>()
        val ks = obj.keys()
        while (ks.hasNext()) {
            val k = ks.next()
            list.add(k to obj.optDouble(k, 0.0))
        }
        val kept = list.sortedByDescending { abs(it.second) }.take(maxEntries)
        val out = JSONObject()
        for ((k, v) in kept) out.put(k, v)
        return out.toString()
    }
}
