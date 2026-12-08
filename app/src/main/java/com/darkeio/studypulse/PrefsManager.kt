package com.darkeio.studypulse

import android.content.Context
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.ceil

class PrefsManager(context: Context) {

    private val prefs = context.getSharedPreferences("studypulse_prefs", Context.MODE_PRIVATE)

    var termsAccepted: Boolean
        get() = prefs.getBoolean("terms_accepted", false)
        set(value) = prefs.edit().putBoolean("terms_accepted", value).apply()

    var showAnime: Boolean
        get() = prefs.getBoolean("show_anime", true)
        set(value) = prefs.edit().putBoolean("show_anime", value).apply()

    var showTime: Boolean
        get() = prefs.getBoolean("show_time", true)
        set(value) = prefs.edit().putBoolean("show_time", value).apply()

    var keepScreenAwake: Boolean
        get() = prefs.getBoolean("keep_awake", false)
        set(value) = prefs.edit().putBoolean("keep_awake", value).apply()

    var autoShrinkEnabled: Boolean
        get() = prefs.getBoolean("auto_shrink", true)
        set(value) = prefs.edit().putBoolean("auto_shrink", value).apply()

    var autoShrinkSeconds: Int
        get() = prefs.getInt("auto_shrink_sec", 10)
        set(value) = prefs.edit().putInt("auto_shrink_sec", value.coerceIn(5, 30)).apply()

    var smartGlowEnabled: Boolean
        get() = prefs.getBoolean("smart_glow", true)
        set(value) = prefs.edit().putBoolean("smart_glow", value).apply()

    var ghostModeEnabled: Boolean
        get() = prefs.getBoolean("ghost_mode", false)
        set(value) = prefs.edit().putBoolean("ghost_mode", value).apply()

    var nightShieldEnabled: Boolean
        get() = prefs.getBoolean("night_shield", false)
        set(value) = prefs.edit().putBoolean("night_shield", value).apply()

    var autoStartOnBoot: Boolean
        get() = prefs.getBoolean("auto_start_boot", true)
        set(value) = prefs.edit().putBoolean("auto_start_boot", value).apply()

    var overlayWasRunning: Boolean
        get() = prefs.getBoolean("overlay_was_running", false)
        set(value) = prefs.edit().putBoolean("overlay_was_running", value).apply()

    var manualCity: String
        get() = prefs.getString("manual_city", "") ?: ""
        set(value) = prefs.edit().putString("manual_city", value.trim()).apply()

    var studyGifUri: String?
        get() = prefs.getString("study_gif_uri", null)
        set(value) = prefs.edit().putString("study_gif_uri", value).apply()

    var musicGifUri: String?
        get() = prefs.getString("music_gif_uri", null)
        set(value) = prefs.edit().putString("music_gif_uri", value).apply()

    var scratchpadText: String
        get() = prefs.getString("scratchpad_text", "") ?: ""
        set(value) = prefs.edit().putString("scratchpad_text", value).apply()

    // ===== Smart Developer Profile =====
    var devName: String
        get() = prefs.getString("dev_name", "Mohammad Arshad") ?: "Mohammad Arshad"
        set(value) = prefs.edit().putString("dev_name", value.trim().ifEmpty { "Mohammad Arshad" }).apply()

    var devHandle: String
        get() = prefs.getString("dev_handle", "@Dark_eio") ?: "@Dark_eio"
        set(value) = prefs.edit().putString("dev_handle", value.trim().ifEmpty { "@Dark_eio" }).apply()

    var devBio: String
        get() = prefs.getString("dev_bio", "Creator of StudyPulse • Student & Tech Builder")
            ?: "Creator of StudyPulse • Student & Tech Builder"
        set(value) = prefs.edit().putString("dev_bio", value.trim()).apply()

    var devPhotoUri: String?
        get() = prefs.getString("dev_photo_uri", null)
        set(value) = prefs.edit().putString("dev_photo_uri", value).apply()

    // ===== Board Exam Countdown =====
    var boardExamTitle: String
        get() = prefs.getString("board_exam_title", "UP Board Class 12 Exam") ?: "UP Board Class 12 Exam"
        set(value) = prefs.edit().putString("board_exam_title", value.trim().ifEmpty { "UP Board Class 12 Exam" }).apply()

    var boardExamDateMillis: Long
        get() {
            val saved = prefs.getLong("board_exam_millis", -1L)
            if (saved > 0L) return saved
            return Calendar.getInstance().apply {
                set(2027, Calendar.FEBRUARY, 5, 0, 0, 0)
                set(Calendar.MILLISECOND, 0)
            }.timeInMillis
        }
        set(value) = prefs.edit().putLong("board_exam_millis", value).apply()

    fun getDaysUntilExam(): Int {
        val now = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        val diff = boardExamDateMillis - now
        if (diff <= 0L) return 0
        return ceil(diff / 86_400_000.0).toInt()
    }

    fun getFormattedExamDate(): String {
        return SimpleDateFormat("d MMM yyyy", Locale.ENGLISH).format(Date(boardExamDateMillis))
    }

    fun getCountdownProgress(): Int {
        val totalWindowDays = 180f
        val left = getDaysUntilExam().toFloat()
        val done = (totalWindowDays - left).coerceIn(0f, totalWindowDays)
        return ((done / totalWindowDays) * 100f).toInt().coerceIn(5, 100)
    }

    // ===== Daily Study Tracker =====
    var dailyGoalMinutes: Int
        get() = prefs.getInt("daily_goal_min", 240)
        set(value) = prefs.edit().putInt("daily_goal_min", value.coerceIn(30, 720)).apply()

    fun getTodayStudySeconds(): Long {
        val todayKey = SimpleDateFormat("yyyy-MM-dd", Locale.ENGLISH).format(Date())
        val savedKey = prefs.getString("study_day_key", "")
        if (savedKey != todayKey) {
            prefs.edit().putString("study_day_key", todayKey).putLong("study_today_sec", 0L).apply()
            return 0L
        }
        return prefs.getLong("study_today_sec", 0L)
    }

    fun addStudySeconds(deltaSec: Long) {
        if (deltaSec <= 0L) return
        val current = getTodayStudySeconds()
        prefs.edit().putLong("study_today_sec", current + deltaSec).apply()
    }

    // ===== 3-Layer Cached Weather =====
    fun saveWeather(data: WeatherData) {
        prefs.edit()
            .putBoolean("w_has_cache", true)
            .putInt("w_temp", data.tempC)
            .putInt("w_code", data.weatherCode)
            .putBoolean("w_is_day", data.isDay)
            .putInt("w_feels", data.feelsLikeC)
            .putInt("w_humidity", data.humidity)
            .putInt("w_wind", data.windKmh)
            .putInt("w_min", data.minTempC)
            .putInt("w_max", data.maxTempC)
            .putInt("w_rain", data.rainChance)
            .putString("w_city", data.cityName)
            .putLong("w_updated", data.updatedAt)
            .apply()
    }

    fun getCachedWeather(): WeatherData? {
        if (!prefs.getBoolean("w_has_cache", false)) return null
        return WeatherData(
            tempC = prefs.getInt("w_temp", 24),
            weatherCode = prefs.getInt("w_code", 1),
            isDay = prefs.getBoolean("w_is_day", true),
            feelsLikeC = prefs.getInt("w_feels", 24),
            humidity = prefs.getInt("w_humidity", 50),
            windKmh = prefs.getInt("w_wind", 8),
            minTempC = prefs.getInt("w_min", 18),
            maxTempC = prefs.getInt("w_max", 28),
            rainChance = prefs.getInt("w_rain", 0),
            cityName = prefs.getString("w_city", "Local Weather") ?: "Local Weather",
            updatedAt = prefs.getLong("w_updated", System.currentTimeMillis())
        )
    }

    companion object {
        private data class FormulaItem(val subject: String, val title: String, val formula: String)

        private val formulaBank = listOf(
            FormulaItem("PHY", "Ohm's Law (ओम का नियम)", "V = I × R  |  R = ρ(L/A)"),
            FormulaItem("PHY", "Coulomb's Law (कूलॉम का नियम)", "F = (1 / 4πε₀) × (q₁q₂ / r²)  |  1/4πε₀ = 9×10⁹"),
            FormulaItem("PHY", "Gauss's Law (गॉस का प्रमेय)", "Φ = ∮ E·dA = q / ε₀  |  ε₀ = 8.854×10⁻¹²"),
            FormulaItem("PHY", "Capacitor (संधारित्र)", "C = Q/V = ε₀A/d  |  U = ½CV²"),
            FormulaItem("PHY", "Lens Maker Formula (लेंस मेकर)", "1/f = (n - 1)(1/R₁ - 1/R₂)  |  1/f = 1/v - 1/u"),
            FormulaItem("PHY", "Mirror Formula (दर्पण सूत्र)", "1/f = 1/v + 1/u  |  m = -v/u"),
            FormulaItem("PHY", "Biot-Savart Law (बायो-सेवर्ट)", "dB = (μ₀/4π) × (I dl sinθ / r²)"),
            FormulaItem("PHY", "Faraday's Law (फैराडे का नियम)", "e = -N (dΦ/dt)"),
            FormulaItem("PHY", "De Broglie Wavelength", "λ = h / p = h / mv  |  h = 6.626×10⁻³⁴ J·s"),
            FormulaItem("PHY", "Einstein Photoelectric", "hν = φ₀ + K_max  |  K_max = eV₀"),
            FormulaItem("CHEM", "Molarity (मोलरता - M)", "M = विलय के मोल / विलयन का आयतन (L)"),
            FormulaItem("CHEM", "Molality (मोललता - m)", "m = विलय के मोल / विलायक का द्रव्यमान (kg)"),
            FormulaItem("CHEM", "Raoult's Law (राउल्ट का नियम)", "P = P₁°X₁ + P₂°X₂  |  (P°-P)/P° = X_solute"),
            FormulaItem("CHEM", "Nernst Equation (नर्नस्ट)", "E = E° - (0.0591 / n) log Q  (at 298K)"),
            FormulaItem("CHEM", "First Order Reaction", "k = (2.303 / t) log(R₀ / R)  |  t½ = 0.693 / k"),
            FormulaItem("CHEM", "Arrhenius Equation", "k = A · e^(-Ea / RT)"),
            FormulaItem("MATH", "Integration Basics (समाकलन)", "∫xⁿ dx = xⁿ⁺¹/(n+1) + C  |  ∫(1/x) dx = log|x| + C"),
            FormulaItem("MATH", "Integration By Parts (खंडशः)", "∫u·v dx = u∫v dx - ∫[(du/dx)·∫v dx] dx"),
            FormulaItem("MATH", "Derivative Basics (अवकलन)", "d/dx(xⁿ) = nxⁿ⁻¹  |  d/dx(sin x) = cos x  |  d/dx(eˣ) = eˣ"),
            FormulaItem("MATH", "Vector Product (सदिश गुणनफल)", "a·b = |a||b|cosθ  |  |a×b| = |a||b|sinθ"),
            FormulaItem("MATH", "Bayes Theorem (बेज प्रमेय)", "P(Eᵢ|A) = [P(Eᵢ)P(A|Eᵢ)] / Σ[P(Eⱼ)P(A|Eⱼ)]"),
            FormulaItem("MATH", "3D Line Angle", "cosθ = |b₁·b₂| / (|b₁||b₂|)")
        )

        fun searchFormulas(query: String, subject: String = "ALL"): String {
            val q = query.trim().lowercase()
            val pool = if (subject == "ALL") formulaBank else formulaBank.filter { it.subject == subject }
            val matches = if (q.isEmpty()) {
                pool.take(6)
            } else {
                pool.filter {
                    it.title.lowercase().contains(q) || it.formula.lowercase().contains(q)
                }.take(6)
            }
            if (matches.isEmpty()) {
                return "Koi matching formula nahi mila. 'Circle to Search' se direct Google par dekh lein."
            }
            return matches.joinToString("\n\n") { "[${it.subject}] ${it.title}\n  ${it.formula}" }
        }
    }
}
