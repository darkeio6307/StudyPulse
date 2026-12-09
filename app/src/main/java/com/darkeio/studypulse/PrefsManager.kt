package com.darkeio.studypulse

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.ceil

data class ExamSheetItem(
    val id: Int,
    val subject: String,
    val dateMillis: Long,
    val timeText: String,
    val note: String,
    val remindBeforeMinutes: Int = 60
)

class PrefsManager(context: Context) {

    private val prefs = context.getSharedPreferences("studypulse_prefs", Context.MODE_PRIVATE)

    var termsAccepted: Boolean
        get() = prefs.getBoolean("terms_accepted", false)
        set(value) = prefs.edit().putBoolean("terms_accepted", value).apply()

    // ===== v4 Profile Mode & Theme Accent =====
    // "BOARD" or "MEDICAL"
    var appMode: String
        get() = prefs.getString("app_mode", MODE_BOARD) ?: MODE_BOARD
        set(value) = prefs.edit().putString("app_mode", value).apply()

    // "BLUE_GOLD", "EMERALD_CYAN", "ROSE_VIOLET"
    var themeStyle: String
        get() = prefs.getString("theme_style", THEME_BLUE_GOLD) ?: THEME_BLUE_GOLD
        set(value) = prefs.edit().putString("theme_style", value).apply()

    // ===== Floating Pill Preferences =====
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

    // ===== v4 Home Screen Custom Widgets Data =====
    var signatureName: String
        get() = prefs.getString("sig_name", "Mohammad Arshad") ?: "Mohammad Arshad"
        set(value) = prefs.edit().putString("sig_name", value.trim().ifEmpty { "NovaPulse User" }).apply()

    var signatureTagline: String
        get() = prefs.getString("sig_tagline", "DREAM • CODE • ACHIEVE") ?: "DREAM • CODE • ACHIEVE"
        set(value) = prefs.edit().putString("sig_tagline", value.trim()).apply()

    var quickNoteText: String
        get() = prefs.getString("quick_note_text", "Dream Bigger...") ?: "Dream Bigger..."
        set(value) = prefs.edit().putString("quick_note_text", value).apply()

    var photoWidgetUri: String?
        get() = prefs.getString("photo_widget_uri", null)
        set(value) = prefs.edit().putString("photo_widget_uri", value).apply()

    // Dost Special Social Widget Cute Labels
    var socialChatLabel: String
        get() = prefs.getString("social_chat_label", "Humari Baatein") ?: "Humari Baatein"
        set(value) = prefs.edit().putString("social_chat_label", value.trim().ifEmpty { "Humari Baatein" }).apply()

    var socialReelsLabel: String
        get() = prefs.getString("social_reels_label", "Reels Vibes") ?: "Reels Vibes"
        set(value) = prefs.edit().putString("social_reels_label", value.trim().ifEmpty { "Reels Vibes" }).apply()

    // Tracked Study App Packages (UsageStatsManager)
    var trackedStudyPackages: Set<String>
        get() {
            val saved = prefs.getStringSet("tracked_study_pkgs", null)
            return saved ?: setOf(
                "com.google.android.apps.bard",
                "com.google.android.googlequicksearchbox",
                "com.arivihan.app",
                "com.arivihan.student"
            )
        }
        set(value) = prefs.edit().putStringSet("tracked_study_pkgs", value).apply()

    // Built-in PDF Viewer State
    var lastPdfUri: String?
        get() = prefs.getString("last_pdf_uri", null)
        set(value) = prefs.edit().putString("last_pdf_uri", value).apply()

    var lastPdfTitle: String
        get() = prefs.getString("last_pdf_title", "No PDF Opened") ?: "No PDF Opened"
        set(value) = prefs.edit().putString("last_pdf_title", value).apply()

    var lastPdfPage: Int
        get() = prefs.getInt("last_pdf_page", 0)
        set(value) = prefs.edit().putInt("last_pdf_page", value.coerceAtLeast(0)).apply()

    var pdfDarkMode: Boolean
        get() = prefs.getBoolean("pdf_dark_mode", true)
        set(value) = prefs.edit().putBoolean("pdf_dark_mode", value).apply()

    // ===== Smart Developer / User Profile =====
    var devName: String
        get() = prefs.getString("dev_name", "Mohammad Arshad") ?: "Mohammad Arshad"
        set(value) = prefs.edit().putString("dev_name", value.trim().ifEmpty { "Mohammad Arshad" }).apply()

    var devHandle: String
        get() = prefs.getString("dev_handle", "@Dark_eio") ?: "@Dark_eio"
        set(value) = prefs.edit().putString("dev_handle", value.trim().ifEmpty { "@Dark_eio" }).apply()

    var devBio: String
        get() = prefs.getString("dev_bio", "Creator of NovaPulse • Student & Tech Builder")
            ?: "Creator of NovaPulse • Student & Tech Builder"
        set(value) = prefs.edit().putString("dev_bio", value.trim()).apply()

    var devPhotoUri: String?
        get() = prefs.getString("dev_photo_uri", null)
        set(value) = prefs.edit().putString("dev_photo_uri", value).apply()

    // ===== Board / Medical Exam Countdown =====
    var boardExamTitle: String
        get() {
            val defaultTitle = if (appMode == MODE_MEDICAL) "B.Sc. Semester / Viva Exam" else "UP Board Class 12 Exam"
            return prefs.getString("board_exam_title", defaultTitle) ?: defaultTitle
        }
        set(value) = prefs.edit().putString("board_exam_title", value.trim().ifEmpty { "Target Exam" }).apply()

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

    // ===== Exam Date-Sheet Notification List =====
    fun getExamSheetList(): List<ExamSheetItem> {
        val raw = prefs.getString("exam_sheet_json", null) ?: return emptyList()
        val result = mutableListOf<ExamSheetItem>()
        try {
            val arr = JSONArray(raw)
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                result.add(
                    ExamSheetItem(
                        id = obj.getInt("id"),
                        subject = obj.getString("subject"),
                        dateMillis = obj.getLong("dateMillis"),
                        timeText = obj.optString("timeText", "08:30 AM"),
                        note = obj.optString("note", ""),
                        remindBeforeMinutes = obj.optInt("remindBeforeMinutes", 60)
                    )
                )
            }
        } catch (_: Exception) {
        }
        return result.sortedBy { it.dateMillis }
    }

    fun saveExamSheetList(items: List<ExamSheetItem>) {
        val arr = JSONArray()
        for (item in items) {
            val obj = JSONObject().apply {
                put("id", item.id)
                put("subject", item.subject)
                put("dateMillis", item.dateMillis)
                put("timeText", item.timeText)
                put("note", item.note)
                put("remindBeforeMinutes", item.remindBeforeMinutes)
            }
            arr.put(obj)
        }
        prefs.edit().putString("exam_sheet_json", arr.toString()).apply()
    }

    // ===== Daily Study Tracker (App + PDF) =====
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
        const val MODE_BOARD = "BOARD"
        const val MODE_MEDICAL = "MEDICAL"

        const val THEME_BLUE_GOLD = "BLUE_GOLD"
        const val THEME_EMERALD_CYAN = "EMERALD_CYAN"
        const val THEME_ROSE_VIOLET = "ROSE_VIOLET"

        private data class FormulaItem(val subject: String, val title: String, val formula: String)

        private val formulaBank = listOf(
            FormulaItem("PHY", "Ohm's Law (ओम का नियम)", "V = I × R  |  R = ρ(L/A)"),
            FormulaItem("PHY", "Coulomb's Law (कूलॉम का नियम)", "F = (1 / 4πε₀) × (q₁q₂ / r²)  |  9×10⁹"),
            FormulaItem("PHY", "Gauss's Law (गॉस का प्रमेय)", "Φ = ∮ E·dA = q / ε₀  |  ε₀ = 8.854×10⁻¹²"),
            FormulaItem("PHY", "Capacitor (संधारित्र)", "C = Q/V = ε₀A/d  |  U = ½CV²"),
            FormulaItem("PHY", "Lens Maker Formula", "1/f = (n - 1)(1/R₁ - 1/R₂)  |  1/f = 1/v - 1/u"),
            FormulaItem("PHY", "Biot-Savart Law", "dB = (μ₀/4π) × (I dl sinθ / r²)"),
            FormulaItem("PHY", "Faraday's Law", "e = -N (dΦ/dt)"),
            FormulaItem("PHY", "De Broglie Wavelength", "λ = h / p = h / mv  |  h = 6.626×10⁻³⁴ J·s"),
            FormulaItem("CHEM", "Molarity (मोलरता - M)", "M = विलेय के मोल / विलयन का आयतन (L)"),
            FormulaItem("CHEM", "Raoult's Law", "P = P₁°X₁ + P₂°X₂  |  (P°-P)/P° = X_solute"),
            FormulaItem("CHEM", "Nernst Equation", "E = E° - (0.0591 / n) log Q  (at 298K)"),
            FormulaItem("CHEM", "First Order Reaction", "k = (2.303 / t) log(R₀ / R)  |  t½ = 0.693 / k"),
            FormulaItem("MATH", "Integration Basics", "∫xⁿ dx = xⁿ⁺¹/(n+1) + C  |  ∫(1/x) dx = log|x| + C"),
            FormulaItem("MATH", "Derivative Basics", "d/dx(xⁿ) = nxⁿ⁻¹  |  d/dx(sin x) = cos x"),
            FormulaItem("MATH", "Vector Product", "a·b = |a||b|cosθ  |  |a×b| = |a||b|sinθ"),
            FormulaItem("MATH", "Bayes Theorem", "P(Eᵢ|A) = [P(Eᵢ)P(A|Eᵢ)] / Σ[P(Eⱼ)P(A|Eⱼ)]")
        )

        private val medicalBank = listOf(
            FormulaItem("LAB", "Hemoglobin (Hb)", "Male: 13.5–17.5 g/dL  |  Female: 12.0–15.5 g/dL"),
            FormulaItem("LAB", "WBC & Platelets", "WBC: 4,000–11,000 /µL  |  Platelets: 1.5–4.5 Lakh /µL"),
            FormulaItem("LAB", "Blood Pressure & Pulse", "Normal BP: 120/80 mmHg  |  HR: 60–100 bpm"),
            FormulaItem("LAB", "SpO2 & Temp", "SpO2: 95–100%  |  Body Temp: 98.6°F (37°C)"),
            FormulaItem("LAB", "Blood Glucose", "Fasting: 70–100 mg/dL  |  PP (2hr): <140 mg/dL"),
            FormulaItem("LAB", "Electrolytes (Na+ / K+)", "Sodium: 135–145 mEq/L  |  Potassium: 3.5–5.0 mEq/L"),
            FormulaItem("LAB", "KFT (Creatinine / Urea)", "Creatinine: 0.6–1.2 mg/dL  |  BUN: 7–20 mg/dL"),
            FormulaItem("LAB", "LFT (Bilirubin / ALT)", "Total Bilirubin: 0.1–1.2 mg/dL  |  ALT: 7–56 U/L"),
            FormulaItem("RX", "Dosage Abbreviations", "OD: Once daily | BD: Twice | TDS: 3x | QID: 4x | SOS: If needed"),
            FormulaItem("RX", "Timing Abbreviations", "AC: Before meal | PC: After meal | HS: At bedtime | STAT: Immediately"),
            FormulaItem("RX", "Routes of Admin", "PO: Oral | IV: Intravenous | IM: Intramuscular | SC: Subcutaneous"),
            FormulaItem("CALC", "BMI Formula", "BMI = Weight (kg) / [Height (m)]²  |  Normal: 18.5–24.9"),
            FormulaItem("CALC", "IV Drip Rate (gtt/min)", "(Volume in mL × Drop Factor) / Time in minutes"),
            FormulaItem("CALC", "Mean Arterial Pressure", "MAP = (SBP + 2 × DBP) / 3  |  Normal: 70–100 mmHg")
        )

        fun searchFormulas(query: String, subject: String = "ALL", medicalMode: Boolean = false): String {
            val bank = if (medicalMode) medicalBank else formulaBank
            val q = query.trim().lowercase()
            val pool = if (subject == "ALL") bank else bank.filter { it.subject == subject }
            val matches = if (q.isEmpty()) {
                pool.take(7)
            } else {
                pool.filter {
                    it.title.lowercase().contains(q) ||
                        it.formula.lowercase().contains(q) ||
                        it.subject.lowercase().contains(q)
                }.take(7)
            }
            if (matches.isEmpty()) {
                return "Koi match nahi mila. 'Circle to Search' se direct scan kar sakte ho."
            }
            return matches.joinToString("\n\n") { "[${it.subject}] ${it.title}\n  ${it.formula}" }
        }
    }
}
