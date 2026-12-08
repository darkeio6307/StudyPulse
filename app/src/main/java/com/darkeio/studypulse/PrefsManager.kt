package com.darkeio.studypulse

import android.content.Context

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

    var studyGifUri: String?
        get() = prefs.getString("study_gif_uri", null)
        set(value) = prefs.edit().putString("study_gif_uri", value).apply()

    var musicGifUri: String?
        get() = prefs.getString("music_gif_uri", null)
        set(value) = prefs.edit().putString("music_gif_uri", value).apply()

    var scratchpadText: String
        get() = prefs.getString("scratchpad_text", "") ?: ""
        set(value) = prefs.edit().putString("scratchpad_text", value).apply()

    companion object {
        private val formulaList = listOf(
            "Ohm's Law (ओम का नियम)" to "V = I × R  |  R = ρ(L/A)",
            "Coulomb's Law (कूलॉम का नियम)" to "F = (1 / 4πε₀) × (q₁q₂ / r²)  |  1/4πε₀ = 9×10⁹",
            "Gauss's Law (गॉस का प्रमेय)" to "Φ = ∮ E·dA = q / ε₀  |  ε₀ = 8.854×10⁻¹²",
            "Capacitor (संधारित्र)" to "C = Q/V = ε₀A/d  |  U = ½CV²",
            "Lens Maker Formula (लेंस मेकर सूत्र)" to "1/f = (n - 1)(1/R₁ - 1/R₂)  |  1/f = 1/v - 1/u",
            "Mirror Formula (दर्पण सूत्र)" to "1/f = 1/v + 1/u  |  m = -v/u",
            "Biot-Savart Law (बायो-सेवर्ट नियम)" to "dB = (μ₀/4π) × (I dl sinθ / r²)",
            "Faraday's Law (फैराडे का नियम)" to "e = -N (dΦ/dt)",
            "De Broglie Wavelength (डी-ब्रॉगली)" to "λ = h / p = h / mv  |  h = 6.626×10⁻³⁴ J·s",
            "Einstein Photoelectric" to "hν = φ₀ + K_max  |  K_max = eV₀",
            "Molarity (मोलरता - M)" to "M = (विलय के मोल) / (विलयन का आयतन लीटर में)",
            "Molality (मोललता - m)" to "m = (विलय के मोल) / (विलायक का द्रव्यमान kg में)",
            "Raoult's Law (राउल्ट का नियम)" to "P = P₁°X₁ + P₂°X₂  |  (P°-P)/P° = X_solute",
            "Nernst Equation (नर्नस्ट समीकरण)" to "E = E° - (0.0591 / n) log Q  (at 298K)",
            "First Order Reaction (प्रथम कोटि)" to "k = (2.303 / t) log(R₀ / R)  |  t½ = 0.693 / k",
            "Integration Basics (समाकलन)" to "∫xⁿ dx = xⁿ⁺¹/(n+1) + C  |  ∫(1/x) dx = log|x| + C",
            "Integration By Parts (खंडशः)" to "∫u·v dx = u∫v dx - ∫[(du/dx)·∫v dx] dx",
            "Derivative Basics (अवकलन)" to "d/dx(xⁿ) = nxⁿ⁻¹  |  d/dx(sin x) = cos x  |  d/dx(eˣ) = eˣ",
            "Vector Product (सदिश गुणनफल)" to "a·b = |a||b|cosθ  |  |a×b| = |a||b|sinθ",
            "Bayes Theorem (बेज प्रमेय)" to "P(Eᵢ|A) = [P(Eᵢ)P(A|Eᵢ)] / Σ[P(Eⱼ)P(A|Eⱼ)]"
        )

        fun searchFormulas(query: String): String {
            val q = query.trim().lowercase()
            if (q.isEmpty()) {
                return "Class 12 Physics, Chemistry, Maths formulas yahan search karein (jaise: ohm, gauss, lens, nernst, integration)."
            }
            val matches = formulaList.filter { (title, formula) ->
                title.lowercase().contains(q) || formula.lowercase().contains(q)
            }
            if (matches.isEmpty()) {
                return "Koi matching formula nahi mila. 'Circle to Search' se direct Google par dekh lein."
            }
            return matches.take(4).joinToString("\n\n") { (title, formula) ->
                "• $title\n$formula"
            }
        }
    }
}
