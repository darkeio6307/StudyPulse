package com.darkeio.studypulse

import android.annotation.SuppressLint
import android.app.Activity
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorFilter
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.print.PrintAttributes
import android.print.PrintManager
import android.text.TextUtils
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.animation.DecelerateInterpolator
import android.webkit.JavascriptInterface
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.ImageView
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
import java.util.Locale

/**
 * NovaPyqHub v7.0 — Book-Page PYQ & Important Studio:
 * - Real LaTeX (KaTeX + mhchem) for Maths, Physics & Chemistry (compound names neatly below formulas via \underset & \ce)
 * - Clean continuous Book-Page reader (NO heavy boxes around every question, NO clunky "Show Solution" buttons!)
 * - Tap directly on any question to reveal/hide its solution; interactive option-tap checking for MCQs
 * - Distinct clean UI for MCQs vs Written/Derivation answers + Warm Ivory Book / Calm Night Ink toggle
 * - Auto-dimming ghost floating study timer + 1-tap Full Solution toggle + real LaTeX PDF export via PrintManager
 * - Clean editorial PYQ paper list with crisp subject icons (zero cramped corner code boxes)
 */
object NovaPyqHub {

    data class PyqQuestion(
        val num: String,
        val question: String,
        val solution: String,
        val answer: String = "",
        val marks: String = "",
        val repeated: String = "",
        val formula: String = "",
        val type: String = "written", // "mcq" or "written"
        val options: List<String> = emptyList(),
        val correctIndex: Int = -1
    )

    data class PyqPaper(
        val id: String,
        val subject: String,
        val title: String,
        val year: String,
        val setCode: String,
        val createdAtMs: Long,
        val questions: List<PyqQuestion>
    )

    data class ImportantNote(
        val id: String,
        val category: String,
        val title: String,
        val subtitle: String,
        val points: List<String>,
        val createdAtMs: Long
    )

    val PYQ_SUBJECTS = listOf("All", "Physics", "Chemistry", "Maths", "Hindi", "English")
    val IMPORTANT_CATEGORIES = listOf("All", "Hindi Vidhayein", "English Rules", "Physics", "Chemistry", "Maths", "General")

    val AI_PROMPT_PYQ_PAPER = """Convert the attached exam paper PDF/photos into STRICT valid JSON for the NovaPulse Book-Page PYQ Reader (KaTeX + mhchem LaTeX supported).
RULES:
1. Output ONLY raw valid JSON (no extra intro/outro text).
2. Keep the exact exam language (Hindi Devanagari or English).
3. Use real LaTeX for ALL Maths, Physics & Chemistry expressions:
   - Inline math: ${'$'}E = mc^2$, $\frac{1}{f} = \frac{1}{v} - \frac{1}{u}$, $\int_0^{\pi/2} \sin x\,dx$
   - Display equations/derivations: $$...$$
   - Chemistry reactions with compound names BELOW formulas using \underset + \xrightarrow:
     $$\underset{\text{एथेनॉल}}{\text{C}_2\text{H}_5\text{OH}} \xrightarrow[\text{443 K}]{\text{Conc. H}_2\text{SO}_4} \underset{\text{एथीन}}{\text{CH}_2=\text{CH}_2} + \text{H}_2\text{O}$$
   - Remember to double-escape backslashes in JSON strings (\\frac, \\text, \\underset, \\xrightarrow, \\ce).
4. For MCQs, set "type": "mcq", put the 4 choices inside "options": [...], and set "correct" to the 0-based index (0, 1, 2, or 3). Keep MCQ "sol" short and crisp (1-2 lines).
5. For subjective/numerical/derivation questions, set "type": "written", put the main formula/reaction in "formula" (optional), step-by-step board solution in "sol" (use \n for new steps and **bold** for step labels), and crisp final answer in "ans".

EXACT JSON FORMAT:
{
  "subject": "Chemistry",
  "year": "2026",
  "set": "347(GA)",
  "title": "UP Board Class 12 Chemistry Paper 2026",
  "questions": [
    {
      "num": "1(क)",
      "type": "mcq",
      "marks": "1 अंक",
      "q": "शुद्ध जल की मोलरता होती है:",
      "options": ["$55.56\\text{ M}$", "$18\\text{ M}$", "$100\\text{ M}$", "$1\\text{ M}$"],
      "correct": 0,
      "sol": "$1000\\text{ g}$ जल में मोल $= \\frac{1000}{18} = 55.56\\text{ mol/L}$।",
      "ans": "$55.56\\text{ M}$"
    },
    {
      "num": "2(क)",
      "type": "written",
      "marks": "2 अंक",
      "repeated": "3x Imp",
      "q": "एथेनॉल से एथीन कैसे प्राप्त करेंगे? रासायनिक समीकरण लिखिए।",
      "formula": "$$\\underset{\\text{एथेनॉल}}{\\text{C}_2\\text{H}_5\\text{OH}} \\xrightarrow[443\\text{ K}]{\\text{Conc. H}_2\\text{SO}_4} \\underset{\\text{एथीन}}{\\text{CH}_2=\\text{CH}_2} + \\text{H}_2\\text{O}$$",
      "sol": "**विधि:** एथेनॉल को सांद्र $\\text{H}_2\\text{SO}_4$ की अधिकता के साथ $443\\text{ K}$ ($170^\\circ\\text{C}$) पर गर्म करने पर निर्जलीकरण होता है और एथीन गैस बनती है।",
      "ans": "एथीन ($\\text{CH}_2=\\text{CH}_2$)"
    }
  ]
}"""

    val AI_PROMPT_IMPORTANT_NOTES = """Convert the attached notes, grammar rules, formulas, or Hindi Vidhayein PDF/photo into STRICT valid JSON for the NovaPulse Important tab (supports **bold** and KaTeX LaTeX $...$ / $$...$$).
RULES:
1. Output ONLY raw valid JSON (no extra intro/outro text).
2. Choose "category" from: "Hindi Vidhayein", "English Rules", "Physics", "Chemistry", "Maths", or "General".
3. Use **word** to bold key terms, author names, or rule names, and real LaTeX ($...$ / $$...$$ with double-escaped backslashes) for Science/Maths formulas and Chemistry reactions with compound names below via \\underset.

EXACT JSON FORMAT:
{
  "category": "Hindi Vidhayein",
  "title": "हिंदी गद्य की प्रमुख विधाएँ एवं रचनाएँ",
  "subtitle": "UP Board Class 12 Revision Sheet",
  "points": [
    "**उपन्यास:** गोदान — मुंशी प्रेमचंद",
    "**निबंध:** अशोक के फूल — हजारी प्रसाद द्विवेदी",
    "**जीवनी:** कलम का सिपाही — अमृत राय"
  ]
}"""

    private val mainHandler = Handler(Looper.getMainLooper())

    @Volatile
    private var listenersAttached = false

    @Volatile
    private var papersList: List<PyqPaper> = emptyList()

    @Volatile
    private var importantList: List<ImportantNote> = emptyList()

    private var onDataChanged: (() -> Unit)? = null

    private fun pyqPrefs(context: Context) =
        context.applicationContext.getSharedPreferences("novapulse_pyq_hub_v1", Context.MODE_PRIVATE)

    fun getPapers(): List<PyqPaper> = papersList

    fun getImportantNotes(): List<ImportantNote> = importantList

    fun initAndSync(context: Context, onChanged: () -> Unit) {
        val appCtx = context.applicationContext
        onDataChanged = onChanged
        loadLocalCache(appCtx)
        attachFirebaseListeners(appCtx)
    }

    private fun notifyChanged() {
        mainHandler.post {
            try {
                onDataChanged?.invoke()
            } catch (_: Throwable) {
            }
        }
    }

    /**
     * Strips Markdown code fences and automatically repairs single-backslash LaTeX commands
     * (like \frac, \text, \underset, \xrightarrow, \ce, \beta, \int) inside JSON strings so AI output NEVER fails!
     */
    private fun extractCleanJsonObject(raw: String): String {
        val trimmed = raw.trim()
        val fenced = Regex("""```(?:json|JSON)?\s*([\s\S]*?)\s*```""").find(trimmed)
        val candidate = fenced?.groupValues?.getOrNull(1)?.trim() ?: trimmed
        val firstBrace = candidate.indexOf('{')
        val lastBrace = candidate.lastIndexOf('}')
        val sliced = if (firstBrace >= 0 && lastBrace > firstBrace) {
            candidate.substring(firstBrace, lastBrace + 1).trim()
        } else {
            candidate
        }
        return repairLatexBackslashesInJson(sliced)
    }

    private fun repairLatexBackslashesInJson(raw: String): String {
        val out = StringBuilder(raw.length + 64)
        var inStr = false
        var i = 0
        val n = raw.length
        val latexNPrefixes = listOf("neq", "nu", "nabla", "notin", "not", "newline", "newcommand", "ni", "natural", "nless", "ngtr")
        fun isHex(ch: Char): Boolean = (ch in '0'..'9') || (ch in 'a'..'f') || (ch in 'A'..'F')

        while (i < n) {
            val c = raw[i]
            if (!inStr) {
                out.append(c)
                if (c == '"') inStr = true
                i++
            } else {
                if (c == '"') {
                    out.append(c)
                    inStr = false
                    i++
                } else if (c == '\\') {
                    if (i + 1 >= n) {
                        out.append("\\\\")
                        i++
                    } else {
                        val nxt = raw[i + 1]
                        when (nxt) {
                            '\\', '"', '/' -> {
                                out.append('\\').append(nxt)
                                i += 2
                            }
                            'u' -> {
                                val validUnicode = (i + 5 < n) &&
                                    isHex(raw[i + 2]) && isHex(raw[i + 3]) && isHex(raw[i + 4]) && isHex(raw[i + 5])
                                if (validUnicode) out.append("\\u") else out.append("\\\\u")
                                i += 2
                            }
                            'n' -> {
                                val rest = raw.substring(i + 1, minOf(n, i + 12))
                                if (latexNPrefixes.any { rest.startsWith(it) }) {
                                    out.append("\\\\n")
                                } else {
                                    out.append("\\n")
                                }
                                i += 2
                            }
                            't', 'r', 'b', 'f' -> {
                                val nxt2 = if (i + 2 < n) raw[i + 2] else ' '
                                val isLetter = (nxt2 in 'a'..'z') || (nxt2 in 'A'..'Z')
                                if (isLetter) {
                                    out.append("\\\\").append(nxt)
                                } else {
                                    out.append('\\').append(nxt)
                                }
                                i += 2
                            }
                            else -> {
                                out.append("\\\\").append(nxt)
                                i += 2
                            }
                        }
                    }
                } else {
                    out.append(c)
                    i++
                }
            }
        }
        return out.toString()
    }

    // ================= FIREBASE LIVE SYNC + OFFLINE LOCAL CACHE =================

    private fun attachFirebaseListeners(appCtx: Context) {
        if (listenersAttached) return
        listenersAttached = true
        try {
            val db = FirebaseDatabase.getInstance()

            db.getReference("pyq_papers").limitToLast(100)
                .addValueEventListener(object : ValueEventListener {
                    override fun onDataChange(snapshot: DataSnapshot) {
                        val out = mutableListOf<PyqPaper>()
                        for (child in snapshot.children) {
                            val id = child.key ?: continue
                            val rawJson = child.child("payloadJson").getValue(String::class.java)
                            val fallbackSub = child.child("subject").getValue(String::class.java) ?: "Physics"
                            val fallbackTitle = child.child("title").getValue(String::class.java) ?: "PYQ Paper"
                            val createdAt = child.child("createdAtMs").getValue(Long::class.java) ?: 0L
                            if (!rawJson.isNullOrBlank()) {
                                parsePaperJson(id, rawJson, fallbackSub, fallbackTitle, createdAt)?.let { out.add(it) }
                            }
                        }
                        val sorted = out.sortedByDescending { it.createdAtMs }
                        papersList = sorted
                        savePapersCache(appCtx, sorted)
                        notifyChanged()
                    }

                    override fun onCancelled(error: DatabaseError) {}
                })

            db.getReference("pyq_important").limitToLast(100)
                .addValueEventListener(object : ValueEventListener {
                    override fun onDataChange(snapshot: DataSnapshot) {
                        val out = mutableListOf<ImportantNote>()
                        for (child in snapshot.children) {
                            val id = child.key ?: continue
                            val rawJson = child.child("payloadJson").getValue(String::class.java)
                            val fallbackCat = child.child("category").getValue(String::class.java) ?: "Hindi Vidhayein"
                            val fallbackTitle = child.child("title").getValue(String::class.java) ?: "Important Notes"
                            val createdAt = child.child("createdAtMs").getValue(Long::class.java) ?: 0L
                            if (!rawJson.isNullOrBlank()) {
                                parseImportantJson(id, rawJson, fallbackCat, fallbackTitle, createdAt)?.let { out.add(it) }
                            }
                        }
                        val sorted = out.sortedByDescending { it.createdAtMs }
                        importantList = sorted
                        saveImportantCache(appCtx, sorted)
                        notifyChanged()
                    }

                    override fun onCancelled(error: DatabaseError) {}
                })
        } catch (_: Throwable) {
        }
    }

    /**
     * Auto-detects MCQs even in older uploaded papers where (i)/(ii)/(iii)/(iv) or (a)/(b)/(c)/(d)
     * were written inside `q` instead of a separate `options` array!
     */
    private fun extractInlineMcqOptions(rawQuestion: String): Pair<String, List<String>> {
        val lines = rawQuestion.split("\n").map { it.trim() }.filter { it.isNotEmpty() }
        if (lines.size < 3) return rawQuestion to emptyList()
        val optRegex = Regex("""^(?:\((?:i{1,3}|iv|v|a|b|c|d|A|B|C|D|क|ख|ग|घ|1|2|3|4)\)|(?:[a-dA-D]|[1-4])[.)])\s+(.+)$""")
        val stemLines = mutableListOf<String>()
        val opts = mutableListOf<String>()
        var hitOpt = false
        for (ln in lines) {
            val m = optRegex.matchEntire(ln)
            if (m != null) {
                hitOpt = true
                opts.add(m.groupValues[1].trim())
            } else if (!hitOpt) {
                stemLines.add(ln)
            } else {
                // Non-option trailing line -> treat as written question to be safe
                return rawQuestion to emptyList()
            }
        }
        return if (opts.size in 2..6 && stemLines.isNotEmpty()) {
            stemLines.joinToString("\n") to opts
        } else {
            rawQuestion to emptyList()
        }
    }

    private fun inferCorrectOptionIndex(rawCorrect: Any?, ans: String, sol: String, options: List<String>): Int {
        if (options.isEmpty()) return -1
        if (rawCorrect is Number) {
            val v = rawCorrect.toInt()
            if (v in options.indices) return v
        }
        val corrStr = rawCorrect?.toString()?.trim()?.lowercase(Locale.ENGLISH) ?: ""
        val combined = listOf(corrStr, ans.trim(), sol.trim()).filter { it.isNotBlank() }

        // 1. Direct marker match: (i)/(ii)/(iii)/(iv) or (a)/(b)/(c)/(d) or (क)/(ख)/(ग)/(घ)
        val markers = listOf(
            listOf("(i)", "(a)", "(क)", "a)", "1)"),
            listOf("(ii)", "(b)", "(ख)", "b)", "2)"),
            listOf("(iii)", "(c)", "(ग)", "c)", "3)"),
            listOf("(iv)", "(d)", "(घ)", "d)", "4)")
        )
        for (src in combined.take(2)) {
            val low = src.lowercase(Locale.ENGLISH)
            for (idx in markers.indices) {
                if (idx < options.size && markers[idx].any { low.contains(it) }) {
                    return idx
                }
            }
        }
        // 2. Match exact option text inside ans or first line of sol
        for (src in combined) {
            val cleanSrc = src.replace("**", "").lowercase(Locale.ENGLISH)
            for ((idx, opt) in options.withIndex()) {
                val cleanOpt = opt.replace("**", "").trim().lowercase(Locale.ENGLISH)
                if (cleanOpt.length >= 2 && cleanSrc.contains(cleanOpt)) {
                    return idx
                }
            }
        }
        return -1
    }

    fun parsePaperJson(
        id: String,
        rawJson: String,
        fallbackSubject: String,
        fallbackTitle: String,
        createdAtMs: Long
    ): PyqPaper? {
        return try {
            val cleaned = extractCleanJsonObject(rawJson)
            val obj = JSONObject(cleaned)
            val subject = obj.optString("subject", fallbackSubject).ifBlank { fallbackSubject }
            val title = obj.optString("title", fallbackTitle).ifBlank { fallbackTitle }
            val year = obj.optString("year", "2026").ifBlank { "2026" }
            val setCode = obj.optString("set", obj.optString("setCode", "")).trim()
            val qArr = obj.optJSONArray("questions") ?: return null
            val questions = mutableListOf<PyqQuestion>()
            for (i in 0 until qArr.length()) {
                val qObj = qArr.optJSONObject(i) ?: continue
                val rawQ = qObj.optString("q", qObj.optString("question", "")).trim()
                if (rawQ.isEmpty()) continue
                val num = qObj.optString("num", qObj.optString("no", "${i + 1}")).trim()
                val sol = qObj.optString("sol", qObj.optString("solution", "")).trim()
                val ans = qObj.optString("ans", qObj.optString("answer", "")).trim()
                val marks = qObj.optString("marks", "").trim()
                val rep = qObj.optString("repeated", qObj.optString("rep", "")).trim()
                val formula = qObj.optString("formula", qObj.optString("tip", "")).trim()

                val explicitOpts = mutableListOf<String>()
                val optArr = qObj.optJSONArray("options")
                if (optArr != null) {
                    for (j in 0 until optArr.length()) {
                        val o = optArr.optString(j, "").trim()
                        if (o.isNotEmpty()) explicitOpts.add(o)
                    }
                }

                val (cleanQ, finalOpts) = if (explicitOpts.isNotEmpty()) {
                    rawQ to explicitOpts
                } else {
                    extractInlineMcqOptions(rawQ)
                }

                val explicitType = qObj.optString("type", "").trim().lowercase(Locale.ENGLISH)
                val finalType = if (explicitType == "mcq" || finalOpts.size >= 2) "mcq" else "written"
                val rawCorrect = if (qObj.has("correct")) qObj.opt("correct") else null
                val correctIdx = if (finalType == "mcq") inferCorrectOptionIndex(rawCorrect, ans, sol, finalOpts) else -1

                questions.add(
                    PyqQuestion(
                        num = num,
                        question = cleanQ,
                        solution = sol.ifBlank { if (ans.isNotBlank()) ans else "Solution coming soon." },
                        answer = ans,
                        marks = marks,
                        repeated = rep,
                        formula = formula,
                        type = finalType,
                        options = finalOpts,
                        correctIndex = correctIdx
                    )
                )
            }
            if (questions.isEmpty()) return null
            PyqPaper(id, subject, title, year, setCode, createdAtMs, questions)
        } catch (_: Throwable) {
            null
        }
    }

    fun parseImportantJson(
        id: String,
        rawJson: String,
        fallbackCategory: String,
        fallbackTitle: String,
        createdAtMs: Long
    ): ImportantNote? {
        return try {
            val cleaned = extractCleanJsonObject(rawJson)
            val obj = JSONObject(cleaned)
            val category = obj.optString("category", fallbackCategory).ifBlank { fallbackCategory }
            val title = obj.optString("title", fallbackTitle).ifBlank { fallbackTitle }
            val subtitle = obj.optString("subtitle", "").trim()
            val pArr = obj.optJSONArray("points") ?: obj.optJSONArray("items") ?: JSONArray()
            val pts = mutableListOf<String>()
            for (i in 0 until pArr.length()) {
                val p = pArr.optString(i, "").trim()
                if (p.isNotEmpty()) pts.add(p)
            }
            val bodyStr = obj.optString("body", "").trim()
            if (pts.isEmpty() && bodyStr.isNotEmpty()) {
                bodyStr.split("\n").map { it.trim() }.filter { it.isNotEmpty() }.forEach { pts.add(it) }
            }
            if (pts.isEmpty()) return null
            ImportantNote(id, category, title, subtitle, pts, createdAtMs)
        } catch (_: Throwable) {
            null
        }
    }

    private fun savePapersCache(appCtx: Context, list: List<PyqPaper>) {
        try {
            val arr = JSONArray()
            for (p in list.take(80)) {
                val qArr = JSONArray()
                for (q in p.questions) {
                    val oArr = JSONArray()
                    q.options.forEach { oArr.put(it) }
                    qArr.put(JSONObject().apply {
                        put("num", q.num)
                        put("type", q.type)
                        put("q", q.question)
                        put("sol", q.solution)
                        put("ans", q.answer)
                        put("marks", q.marks)
                        put("repeated", q.repeated)
                        put("formula", q.formula)
                        if (q.options.isNotEmpty()) put("options", oArr)
                        if (q.correctIndex >= 0) put("correct", q.correctIndex)
                    })
                }
                arr.put(JSONObject().apply {
                    put("id", p.id)
                    put("subject", p.subject)
                    put("title", p.title)
                    put("year", p.year)
                    put("setCode", p.setCode)
                    put("createdAtMs", p.createdAtMs)
                    put("questions", qArr)
                })
            }
            pyqPrefs(appCtx).edit().putString("cached_pyq_papers", arr.toString()).apply()
        } catch (_: Throwable) {
        }
    }

    private fun saveImportantCache(appCtx: Context, list: List<ImportantNote>) {
        try {
            val arr = JSONArray()
            for (n in list.take(80)) {
                val pArr = JSONArray()
                n.points.forEach { pArr.put(it) }
                arr.put(JSONObject().apply {
                    put("id", n.id)
                    put("category", n.category)
                    put("title", n.title)
                    put("subtitle", n.subtitle)
                    put("points", pArr)
                    put("createdAtMs", n.createdAtMs)
                })
            }
            pyqPrefs(appCtx).edit().putString("cached_pyq_important", arr.toString()).apply()
        } catch (_: Throwable) {
        }
    }

    private fun loadLocalCache(appCtx: Context) {
        try {
            val rawP = pyqPrefs(appCtx).getString("cached_pyq_papers", "[]") ?: "[]"
            val arrP = JSONArray(rawP)
            val pOut = mutableListOf<PyqPaper>()
            for (i in 0 until arrP.length()) {
                val o = arrP.optJSONObject(i) ?: continue
                val id = o.optString("id")
                if (id.isBlank()) continue
                parsePaperJson(id, o.toString(), o.optString("subject"), o.optString("title"), o.optLong("createdAtMs"))?.let {
                    pOut.add(it)
                }
            }
            if (pOut.isNotEmpty() && papersList.isEmpty()) {
                papersList = pOut.sortedByDescending { it.createdAtMs }
            }

            val rawI = pyqPrefs(appCtx).getString("cached_pyq_important", "[]") ?: "[]"
            val arrI = JSONArray(rawI)
            val iOut = mutableListOf<ImportantNote>()
            for (i in 0 until arrI.length()) {
                val o = arrI.optJSONObject(i) ?: continue
                val id = o.optString("id")
                if (id.isBlank()) continue
                parseImportantJson(id, o.toString(), o.optString("category"), o.optString("title"), o.optLong("createdAtMs"))?.let {
                    iOut.add(it)
                }
            }
            if (iOut.isNotEmpty() && importantList.isEmpty()) {
                importantList = iOut.sortedByDescending { it.createdAtMs }
            }
        } catch (_: Throwable) {
        }
    }

    // ================= ADMIN PUBLISH & DELETE API =================

    fun publishPyqPaperFromCode(
        subjectFallback: String,
        rawJsonCode: String,
        onResult: (Boolean, String) -> Unit
    ) {
        if (!NovaCloudHub.isCurrentUserAdmin()) {
            onResult(false, "Admin access required")
            return
        }
        val cleanJson = extractCleanJsonObject(rawJsonCode)
        val parsed = parsePaperJson("preview", cleanJson, subjectFallback, "PYQ Paper", System.currentTimeMillis())
        if (parsed == null) {
            onResult(false, "Invalid PYQ JSON code. Copy the AI Prompt above and generate valid JSON.")
            return
        }
        try {
            val ref = FirebaseDatabase.getInstance().getReference("pyq_papers").push()
            val payload = hashMapOf<String, Any>(
                "subject" to parsed.subject,
                "title" to parsed.title,
                "year" to parsed.year,
                "setCode" to parsed.setCode,
                "createdAtMs" to System.currentTimeMillis(),
                "payloadJson" to cleanJson
            )
            ref.setValue(payload)
                .addOnSuccessListener { onResult(true, "Published '${parsed.title}' (${parsed.questions.size} Qs) live!") }
                .addOnFailureListener { e -> onResult(false, "Upload failed: ${e.message}") }
        } catch (t: Throwable) {
            onResult(false, "Error: ${t.message}")
        }
    }

    fun publishImportantFromCode(
        categoryFallback: String,
        rawJsonCode: String,
        onResult: (Boolean, String) -> Unit
    ) {
        if (!NovaCloudHub.isCurrentUserAdmin()) {
            onResult(false, "Admin access required")
            return
        }
        val cleanJson = extractCleanJsonObject(rawJsonCode)
        val parsed = parseImportantJson("preview", cleanJson, categoryFallback, "Important Notes", System.currentTimeMillis())
        if (parsed == null) {
            onResult(false, "Invalid Important JSON code. Copy the AI Prompt above to generate valid JSON.")
            return
        }
        try {
            val ref = FirebaseDatabase.getInstance().getReference("pyq_important").push()
            val payload = hashMapOf<String, Any>(
                "category" to parsed.category,
                "title" to parsed.title,
                "createdAtMs" to System.currentTimeMillis(),
                "payloadJson" to cleanJson
            )
            ref.setValue(payload)
                .addOnSuccessListener { onResult(true, "Published '${parsed.title}' to Important tab!") }
                .addOnFailureListener { e -> onResult(false, "Upload failed: ${e.message}") }
        } catch (t: Throwable) {
            onResult(false, "Error: ${t.message}")
        }
    }

    fun deletePyqPaper(paperId: String, onDone: (Boolean, String) -> Unit) {
        if (!NovaCloudHub.isCurrentUserAdmin()) {
            onDone(false, "Admin access required")
            return
        }
        try {
            FirebaseDatabase.getInstance().getReference("pyq_papers").child(paperId).removeValue()
                .addOnSuccessListener { onDone(true, "PYQ paper removed") }
                .addOnFailureListener { e -> onDone(false, "Failed: ${e.message}") }
        } catch (t: Throwable) {
            onDone(false, "Error: ${t.message}")
        }
    }

    fun deleteImportantNote(noteId: String, onDone: (Boolean, String) -> Unit) {
        if (!NovaCloudHub.isCurrentUserAdmin()) {
            onDone(false, "Admin access required")
            return
        }
        try {
            FirebaseDatabase.getInstance().getReference("pyq_important").child(noteId).removeValue()
                .addOnSuccessListener { onDone(true, "Important note removed") }
                .addOnFailureListener { e -> onDone(false, "Failed: ${e.message}") }
        } catch (t: Throwable) {
            onDone(false, "Error: ${t.message}")
        }
    }

    // ================= CRISP SUBJECT & UI VECTOR ICONS =================

    private class PyqGlyphDrawable(
        private val kind: String,
        private val tintColor: Int,
        private val stroke24: Float = 2.0f
    ) : Drawable() {
        private val sp = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = tintColor
            this.style = Paint.Style.STROKE
            this.strokeCap = Paint.Cap.ROUND
            this.strokeJoin = Paint.Join.ROUND
            this.strokeWidth = stroke24
        }
        private val fp = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = tintColor
            this.style = Paint.Style.FILL
        }
        private val tp = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = tintColor
            this.textAlign = Paint.Align.CENTER
            this.typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
            this.textSize = 14.5f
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
                "paper" -> {
                    val doc = Path().apply {
                        moveTo(6f, 3.2f)
                        lineTo(14.8f, 3.2f)
                        lineTo(18.8f, 7.2f)
                        lineTo(18.8f, 20.8f)
                        lineTo(6f, 20.8f)
                        close()
                    }
                    canvas.drawPath(doc, sp)
                    canvas.drawLine(9f, 11.2f, 15.6f, 11.2f, sp)
                    canvas.drawLine(9f, 15.2f, 14f, 15.2f, sp)
                }
                "spark" -> {
                    val p = Path().apply {
                        moveTo(12f, 3f)
                        lineTo(14.1f, 9.9f)
                        lineTo(21f, 12f)
                        lineTo(14.1f, 14.1f)
                        lineTo(12f, 21f)
                        lineTo(9.9f, 14.1f)
                        lineTo(3f, 12f)
                        lineTo(9.9f, 9.9f)
                        close()
                    }
                    canvas.drawPath(p, fp)
                }
                "atom" -> {
                    canvas.drawCircle(12f, 12f, 2.2f, fp)
                    canvas.save()
                    canvas.rotate(35f, 12f, 12f)
                    canvas.drawOval(RectF(3.2f, 8.2f, 20.8f, 15.8f), sp)
                    canvas.rotate(60f, 12f, 12f)
                    canvas.drawOval(RectF(3.2f, 8.2f, 20.8f, 15.8f), sp)
                    canvas.rotate(60f, 12f, 12f)
                    canvas.drawOval(RectF(3.2f, 8.2f, 20.8f, 15.8f), sp)
                    canvas.restore()
                }
                "flask" -> {
                    val p = Path().apply {
                        moveTo(9.2f, 3.5f)
                        lineTo(14.8f, 3.5f)
                        moveTo(10.2f, 3.5f)
                        lineTo(10.2f, 9.4f)
                        lineTo(5.2f, 18.6f)
                        cubicTo(4.7f, 19.6f, 5.4f, 20.5f, 6.5f, 20.5f)
                        lineTo(17.5f, 20.5f)
                        cubicTo(18.6f, 20.5f, 19.3f, 19.6f, 18.8f, 18.6f)
                        lineTo(13.8f, 9.4f)
                        lineTo(13.8f, 3.5f)
                    }
                    canvas.drawPath(p, sp)
                    canvas.drawLine(7.8f, 15.4f, 16.2f, 15.4f, sp)
                }
                "pi" -> {
                    canvas.drawText("π", 12f, 16.5f, tp)
                }
                "hindi" -> {
                    tp.textSize = 14f
                    canvas.drawText("अ", 12f, 16.8f, tp)
                }
                "english" -> {
                    tp.textSize = 12.2f
                    canvas.drawText("Aa", 12f, 16.2f, tp)
                }
                "sun" -> {
                    canvas.drawCircle(12f, 12f, 4.2f, sp)
                    for (deg in 0 until 360 step 45) {
                        val rad = Math.toRadians(deg.toDouble())
                        val sx = (12.0 + 7.2 * kotlin.math.cos(rad)).toFloat()
                        val sy = (12.0 + 7.2 * kotlin.math.sin(rad)).toFloat()
                        val ex = (12.0 + 9.4 * kotlin.math.cos(rad)).toFloat()
                        val ey = (12.0 + 9.4 * kotlin.math.sin(rad)).toFloat()
                        canvas.drawLine(sx, sy, ex, ey, sp)
                    }
                }
                "moon" -> {
                    val p = Path().apply {
                        moveTo(19.2f, 14.6f)
                        cubicTo(17.8f, 17.6f, 14.7f, 19.5f, 11.4f, 19.3f)
                        cubicTo(7.4f, 19.1f, 4.3f, 15.7f, 4.5f, 11.7f)
                        cubicTo(4.7f, 8.2f, 7.1f, 5.4f, 10.4f, 4.7f)
                        cubicTo(8.9f, 7.4f, 9.3f, 10.9f, 11.6f, 13.1f)
                        cubicTo(13.7f, 15.1f, 16.7f, 15.6f, 19.2f, 14.6f)
                        close()
                    }
                    canvas.drawPath(p, sp)
                }
                "download" -> {
                    canvas.drawLine(12f, 4.2f, 12f, 14.8f, sp)
                    val a = Path().apply {
                        moveTo(8.2f, 11.4f)
                        lineTo(12f, 15.2f)
                        lineTo(15.8f, 11.4f)
                    }
                    canvas.drawPath(a, sp)
                    val t = Path().apply {
                        moveTo(5.2f, 17.6f)
                        lineTo(5.2f, 19.4f)
                        lineTo(18.8f, 19.4f)
                        lineTo(18.8f, 17.6f)
                    }
                    canvas.drawPath(t, sp)
                }
                "chevron_right" -> {
                    val p = Path().apply {
                        moveTo(9.2f, 6.5f)
                        lineTo(15.2f, 12f)
                        lineTo(9.2f, 17.5f)
                    }
                    canvas.drawPath(p, sp)
                }
            }
            canvas.restore()
        }

        override fun setAlpha(alpha: Int) {
            sp.alpha = alpha
            fp.alpha = alpha
            tp.alpha = alpha
        }

        override fun setColorFilter(cf: ColorFilter?) {
            sp.colorFilter = cf
            fp.colorFilter = cf
            tp.colorFilter = cf
        }

        @Suppress("OVERRIDE_DEPRECATION")
        override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
    }

    private fun subjectIconKind(subject: String): String {
        val low = subject.lowercase(Locale.ENGLISH)
        return when {
            low.contains("phys") -> "atom"
            low.contains("chem") -> "flask"
            low.contains("math") -> "pi"
            low.contains("hindi") || low.contains("हिन्द") || low.contains("हिंद") -> "hindi"
            low.contains("eng") -> "english"
            else -> "paper"
        }
    }

    private fun subjectAccentHex(subject: String): String {
        val low = subject.lowercase(Locale.ENGLISH)
        return when {
            low.contains("phys") -> "#38BDF8"
            low.contains("chem") -> "#34D399"
            low.contains("math") -> "#FBBF24"
            low.contains("hindi") || low.contains("हिन्द") || low.contains("हिंद") -> "#FB923C"
            low.contains("eng") -> "#C084FC"
            else -> "#7DD3FC"
        }
    }

    private fun formatTimerHms(totalSec: Long): String {
        val s = totalSec.coerceAtLeast(0L)
        val h = s / 3600L
        val m = (s % 3600L) / 60L
        val sec = s % 60L
        return if (h > 0L) String.format(Locale.ENGLISH, "%d:%02d:%02d", h, m, sec)
        else String.format(Locale.ENGLISH, "%02d:%02d", m, sec)
    }

    // ================= BOOK-PAGE HTML + KATEX + MHCHEM RENDERER =================

    private fun buildPaperBookHtml(paper: PyqPaper, doneSet: Set<String>, warmBookMode: Boolean): String {
        val payloadObj = JSONObject().apply {
            put("mode", "paper")
            put("title", paper.title)
            put("subject", paper.subject)
            put("year", paper.year)
            put("setCode", paper.setCode)
            put("warm", warmBookMode)
            val qArr = JSONArray()
            for ((idx, q) in paper.questions.withIndex()) {
                val qKey = "${idx}_${q.num}"
                val oArr = JSONArray()
                q.options.forEach { oArr.put(it) }
                qArr.put(JSONObject().apply {
                    put("key", qKey)
                    put("num", q.num)
                    put("type", q.type)
                    put("marks", q.marks)
                    put("repeated", q.repeated)
                    put("q", q.question)
                    put("formula", q.formula)
                    put("sol", q.solution)
                    put("ans", q.answer)
                    put("options", oArr)
                    put("correct", q.correctIndex)
                    put("done", doneSet.contains(qKey))
                })
            }
            put("questions", qArr)
        }
        return wrapInBookPageTemplate(payloadObj.toString())
    }

    private fun buildImportantBookHtml(note: ImportantNote, warmBookMode: Boolean): String {
        val payloadObj = JSONObject().apply {
            put("mode", "important")
            put("title", note.title)
            put("category", note.category)
            put("subtitle", note.subtitle)
            put("warm", warmBookMode)
            val pArr = JSONArray()
            note.points.forEach { pArr.put(it) }
            put("points", pArr)
        }
        return wrapInBookPageTemplate(payloadObj.toString())
    }

    private fun wrapInBookPageTemplate(safeJsonData: String): String {
        // Safely escape </script> if it ever appeared in user content
        val escapedJson = safeJsonData.replace("</", "<\\/")
        return """<!DOCTYPE html>
<html lang="hi">
<head>
<meta charset="UTF-8" />
<meta name="viewport" content="width=device-width, initial-scale=1.0, maximum-scale=1.0, user-scalable=no" />
<link rel="stylesheet" href="https://cdn.jsdelivr.net/npm/katex@0.16.11/dist/katex.min.css" />
<script defer src="https://cdn.jsdelivr.net/npm/katex@0.16.11/dist/katex.min.js"></script>
<script defer src="https://cdn.jsdelivr.net/npm/katex@0.16.11/dist/contrib/mhchem.min.js"></script>
<script defer src="https://cdn.jsdelivr.net/npm/katex@0.16.11/dist/contrib/auto-render.min.js" onload="window.__katexReady && window.__katexReady()"></script>
<style>
  :root {
    --bg: #0B1220;
    --ink: #E6EDF7;
    --muted: #8FA3BF;
    --rule: rgba(148, 163, 184, 0.16);
    --accent: #38BDF8;
    --accent-soft: rgba(56, 189, 248, 0.09);
    --sol-bg: rgba(148, 163, 184, 0.055);
    --formula-bg: rgba(168, 85, 247, 0.11);
    --formula-ink: #DDD6FE;
    --ok: #34D399;
    --ok-bg: rgba(52, 211, 153, 0.13);
    --bad: #FB7185;
    --bad-bg: rgba(251, 113, 133, 0.13);
    --imp: #FBBF24;
  }
  body.warm {
    --bg: #FAF6EE;
    --ink: #1C1F26;
    --muted: #5F6878;
    --rule: rgba(28, 31, 38, 0.12);
    --accent: #0284C7;
    --accent-soft: rgba(2, 132, 199, 0.08);
    --sol-bg: rgba(2, 132, 199, 0.045);
    --formula-bg: rgba(124, 58, 237, 0.07);
    --formula-ink: #5B21B6;
    --ok: #059669;
    --ok-bg: rgba(5, 150, 105, 0.11);
    --bad: #E11D48;
    --bad-bg: rgba(225, 29, 72, 0.10);
    --imp: #B45309;
  }
  * { box-sizing: border-box; -webkit-tap-highlight-color: transparent; }
  html, body {
    margin: 0; padding: 0;
    background: var(--bg);
    color: var(--ink);
    font-family: 'Noto Sans Devanagari', 'Noto Sans', -apple-system, BlinkMacSystemFont, sans-serif;
    font-size: 15.5px;
    line-height: 1.68;
    transition: background-color 180ms ease, color 180ms ease;
  }
  .page {
    max-width: 720px;
    margin: 0 auto;
    padding: 14px 18px 96px 18px;
  }
  .masthead {
    text-align: center;
    padding: 6px 4px 14px 4px;
    border-bottom: 1.5px solid var(--rule);
    margin-bottom: 10px;
  }
  .masthead-kicker {
    font-size: 11px;
    font-weight: 700;
    letter-spacing: 0.12em;
    text-transform: uppercase;
    color: var(--accent);
    margin-bottom: 4px;
  }
  .masthead-title {
    font-size: 19px;
    font-weight: 700;
    line-height: 1.35;
    margin: 0;
  }
  .masthead-meta {
    margin-top: 5px;
    font-size: 12px;
    color: var(--muted);
  }
  .page-hint {
    font-size: 11.5px;
    color: var(--muted);
    text-align: center;
    margin: 8px 0 10px 0;
  }

  /* Continuous book-page question items — ZERO heavy boxes! */
  .q-item {
    padding: 15px 0 14px 0;
    border-bottom: 1px solid var(--rule);
  }
  .q-item:last-child { border-bottom: none; }

  .q-head {
    display: flex;
    align-items: flex-start;
    gap: 8px;
    cursor: pointer;
    user-select: none;
  }
  .q-num {
    font-weight: 700;
    color: var(--accent);
    white-space: nowrap;
    flex-shrink: 0;
    font-size: 15px;
    padding-top: 1px;
  }
  .q-body {
    flex: 1;
    min-width: 0;
    font-size: 15.5px;
    font-weight: 500;
    word-wrap: break-word;
  }
  .q-right {
    display: flex;
    align-items: center;
    gap: 6px;
    flex-shrink: 0;
    padding-top: 2px;
  }
  .q-marks {
    font-size: 11.5px;
    font-weight: 600;
    color: var(--muted);
    white-space: nowrap;
  }
  .q-imp {
    font-size: 10px;
    font-weight: 700;
    color: var(--imp);
    letter-spacing: 0.03em;
  }
  .q-done {
    width: 22px;
    height: 22px;
    border-radius: 50%;
    border: 1.4px solid var(--rule);
    display: inline-flex;
    align-items: center;
    justify-content: center;
    font-size: 12px;
    color: transparent;
    transition: all 140ms ease;
    cursor: pointer;
  }
  .q-done.checked {
    border-color: var(--ok);
    background: var(--ok-bg);
    color: var(--ok);
  }

  /* Distinct MCQ UI: Clean Interactive Options List (NOT clunky boxes) */
  .mcq-opts {
    margin: 9px 0 2px 26px;
    display: grid;
    grid-template-columns: 1fr;
    gap: 5px;
  }
  .mcq-opts.compact-grid {
    grid-template-columns: 1fr 1fr;
    gap: 6px 10px;
  }
  .mcq-opt {
    display: flex;
    align-items: baseline;
    gap: 8px;
    padding: 7px 10px;
    border-radius: 9px;
    border: 1px solid transparent;
    background: transparent;
    cursor: pointer;
    transition: background-color 140ms ease, border-color 140ms ease;
    font-size: 14.5px;
  }
  .mcq-opt:active { background: var(--accent-soft); }
  .mcq-opt-key {
    font-weight: 700;
    color: var(--muted);
    font-size: 13px;
    min-width: 22px;
    flex-shrink: 0;
  }
  .mcq-opt-text { flex: 1; min-width: 0; }
  .mcq-opt-mark { font-weight: 700; font-size: 13px; margin-left: 4px; }
  .mcq-opt.is-correct {
    background: var(--ok-bg);
    border-color: rgba(52, 211, 153, 0.45);
  }
  .mcq-opt.is-correct .mcq-opt-key,
  .mcq-opt.is-correct .mcq-opt-mark { color: var(--ok); }
  .mcq-opt.is-wrong {
    background: var(--bad-bg);
    border-color: rgba(251, 113, 133, 0.45);
  }
  .mcq-opt.is-wrong .mcq-opt-key,
  .mcq-opt.is-wrong .mcq-opt-mark { color: var(--bad); }

  /* MCQ Concise Answer Strip (Distinct from long Written Solution) */
  .mcq-explain {
    display: none;
    margin: 8px 0 2px 26px;
    padding: 7px 11px;
    border-left: 2.5px solid var(--ok);
    background: var(--ok-bg);
    border-radius: 0 8px 8px 0;
    font-size: 13.5px;
  }
  .mcq-explain.open { display: block; animation: fadeSoft 160ms ease; }
  .mcq-explain-ans { font-weight: 700; color: var(--ok); }

  /* Written / Derivation Solution (Clean Textbook Margin Note — No Box!) */
  .written-sol {
    display: none;
    margin: 10px 0 2px 20px;
    padding: 9px 12px 10px 13px;
    border-left: 2.5px solid var(--accent);
    background: var(--sol-bg);
    border-radius: 0 10px 10px 0;
    font-size: 14.5px;
  }
  .written-sol.open { display: block; animation: fadeSoft 160ms ease; }
  .sol-kicker {
    font-size: 10.5px;
    font-weight: 700;
    letter-spacing: 0.1em;
    color: var(--accent);
    margin-bottom: 5px;
  }
  .sol-formula {
    margin: 6px 0 8px 0;
    padding: 8px 10px;
    border-radius: 8px;
    background: var(--formula-bg);
    color: var(--formula-ink);
    overflow-x: auto;
    font-size: 14.5px;
  }
  .sol-steps { white-space: pre-wrap; }
  .sol-ans {
    margin-top: 8px;
    padding-top: 7px;
    border-top: 1px dashed var(--rule);
    font-weight: 700;
    color: var(--ok);
    font-size: 14.2px;
  }

  /* Important Reference Sheet Points */
  .imp-list {
    margin: 8px 0 0 0;
    padding: 0;
    list-style: none;
  }
  .imp-point {
    padding: 11px 2px;
    border-bottom: 1px solid var(--rule);
    font-size: 15px;
  }
  .imp-point:last-child { border-bottom: none; }

  /* Crisp KaTeX + Devanagari Typography */
  .katex { font-size: 1.04em; }
  .katex-display {
    margin: 8px 0;
    overflow-x: auto;
    overflow-y: hidden;
    padding: 3px 0;
  }
  .katex .text, .katex .mord.text {
    font-family: 'Noto Sans Devanagari', 'Noto Sans', sans-serif !important;
  }
  @keyframes fadeSoft {
    from { opacity: 0; transform: translateY(3px); }
    to { opacity: 1; transform: translateY(0); }
  }
  @media print {
    body { background: #FFFFFF !important; color: #111827 !important; }
    .page-hint, .q-done { display: none !important; }
    .written-sol, .mcq-explain { display: block !important; }
  }
</style>
</head>
<body>
<div class="page" id="app"></div>
<script>
const DATA = $escapedJson;
let fullSolutionMode = false;

function escHtml(s) {
  return String(s || '')
    .replace(/&/g, '&amp;')
    .replace(/</g, '&lt;')
    .replace(/>/g, '&gt;');
}

function formatRichText(raw) {
  let s = escHtml(raw);
  // Bold **word** safely without breaking LaTeX
  s = s.replace(/\*\*([^*]+)\*\*/g, '<strong>$1</strong>');
  s = s.replace(/\n/g, '<br/>');
  return s;
}

function romanOptLabel(i) {
  return ['(i)', '(ii)', '(iii)', '(iv)', '(v)', '(vi)'][i] || '(' + (i + 1) + ')';
}

function renderLatex(container) {
  if (typeof renderMathInElement === 'function') {
    try {
      renderMathInElement(container, {
        delimiters: [
          { left: '$$', right: '$$', display: true },
          { left: '$', right: '$', display: false },
          { left: '\\[', right: '\\]', display: true },
          { left: '\\(', right: '\\)', display: false }
        ],
        throwOnError: false,
        strict: false
      });
    } catch (e) {}
  }
}

window.__katexReady = function() {
  renderLatex(document.getElementById('app'));
};

window.setWarmTheme = function(isWarm) {
  if (isWarm) document.body.classList.add('warm');
  else document.body.classList.remove('warm');
};

window.setFullSolution = function(enabled) {
  fullSolutionMode = !!enabled;
  if (DATA.mode !== 'paper') return;
  document.querySelectorAll('.q-item').forEach(function(item) {
    const type = item.getAttribute('data-type');
    if (type === 'mcq') {
      const exp = item.querySelector('.mcq-explain');
      const corr = parseInt(item.getAttribute('data-correct'), 10);
      item.querySelectorAll('.mcq-opt').forEach(function(optEl, idx) {
        optEl.classList.remove('is-wrong');
        const mark = optEl.querySelector('.mcq-opt-mark');
        if (enabled && idx === corr) {
          optEl.classList.add('is-correct');
          if (mark) mark.textContent = '✓';
        } else if (!enabled) {
          optEl.classList.remove('is-correct');
          if (mark) mark.textContent = '';
        }
      });
      if (exp) exp.classList.toggle('open', enabled);
    } else {
      const sol = item.querySelector('.written-sol');
      if (sol) sol.classList.toggle('open', enabled);
    }
  });
  const hint = document.getElementById('pageHint');
  if (hint) {
    hint.textContent = enabled
      ? 'Full Solution Mode • सभी प्रश्नों के उत्तर खुले हैं'
      : 'किसी भी प्रश्न पर टैप करें — हल वहीं खुल जाएगा';
  }
};

function renderPage() {
  if (DATA.warm) document.body.classList.add('warm');
  const root = document.getElementById('app');

  if (DATA.mode === 'important') {
    let html = '<div class="masthead">';
    html += '<div class="masthead-kicker">' + escHtml(DATA.category) + '</div>';
    html += '<h1 class="masthead-title">' + escHtml(DATA.title) + '</h1>';
    if (DATA.subtitle) html += '<div class="masthead-meta">' + escHtml(DATA.subtitle) + '</div>';
    html += '</div><ul class="imp-list">';
    (DATA.points || []).forEach(function(pt) {
      html += '<li class="imp-point">' + formatRichText(pt) + '</li>';
    });
    html += '</ul>';
    root.innerHTML = html;
    renderLatex(root);
    return;
  }

  let metaParts = [DATA.subject, DATA.year];
  if (DATA.setCode) metaParts.push('Set ' + DATA.setCode);
  metaParts.push((DATA.questions || []).length + ' Questions');

  let html = '<div class="masthead">';
  html += '<div class="masthead-kicker">' + escHtml(DATA.subject) + ' • ' + escHtml(DATA.year) + '</div>';
  html += '<h1 class="masthead-title">' + escHtml(DATA.title) + '</h1>';
  html += '<div class="masthead-meta">' + escHtml(metaParts.join('  •  ')) + '</div>';
  html += '</div>';
  html += '<div class="page-hint" id="pageHint">किसी भी प्रश्न पर टैप करें — हल वहीं खुल जाएगा</div>';

  (DATA.questions || []).forEach(function(q, qIdx) {
    const isMcq = q.type === 'mcq' && q.options && q.options.length >= 2;
    const isShortOpts = isMcq && q.options.every(function(o) { return o.length <= 20; });

    html += '<div class="q-item" data-idx="' + qIdx + '" data-type="' + (isMcq ? 'mcq' : 'written') + '" data-correct="' + (q.correct ?? -1) + '">';
    html += '<div class="q-head" onclick="toggleQuestion(' + qIdx + ')">';
    html += '<div class="q-num">Q' + escHtml(q.num) + '.</div>';
    html += '<div class="q-body">' + formatRichText(q.q) + '</div>';
    html += '<div class="q-right">';
    if (q.repeated) html += '<span class="q-imp">' + escHtml(q.repeated) + '</span>';
    if (q.marks) html += '<span class="q-marks">' + escHtml(q.marks) + '</span>';
    html += '<span class="q-done ' + (q.done ? 'checked' : '') + '" onclick="event.stopPropagation(); toggleDone(this, \'' + escHtml(q.key) + '\')">✓</span>';
    html += '</div></div>';

    if (isMcq) {
      html += '<div class="mcq-opts' + (isShortOpts ? ' compact-grid' : '') + '">';
      q.options.forEach(function(opt, oIdx) {
        html += '<div class="mcq-opt" onclick="pickMcqOption(' + qIdx + ', ' + oIdx + ', this)">';
        html += '<span class="mcq-opt-key">' + romanOptLabel(oIdx) + '</span>';
        html += '<span class="mcq-opt-text">' + formatRichText(opt) + '</span>';
        html += '<span class="mcq-opt-mark"></span>';
        html += '</div>';
      });
      html += '</div>';
      html += '<div class="mcq-explain">';
      if (q.ans) html += '<div class="mcq-explain-ans">उत्तर: ' + formatRichText(q.ans) + '</div>';
      if (q.sol && q.sol !== q.ans) html += '<div style="margin-top:3px;">' + formatRichText(q.sol) + '</div>';
      html += '</div>';
    } else {
      html += '<div class="written-sol">';
      html += '<div class="sol-kicker">SOLUTION</div>';
      if (q.formula) html += '<div class="sol-formula">' + formatRichText(q.formula) + '</div>';
      if (q.sol) html += '<div class="sol-steps">' + formatRichText(q.sol) + '</div>';
      if (q.ans) html += '<div class="sol-ans">उत्तर / Answer: ' + formatRichText(q.ans) + '</div>';
      html += '</div>';
    }
    html += '</div>';
  });

  root.innerHTML = html;
  renderLatex(root);
}

window.toggleQuestion = function(qIdx) {
  const item = document.querySelector('.q-item[data-idx="' + qIdx + '"]');
  if (!item) return;
  const type = item.getAttribute('data-type');
  if (type === 'mcq') {
    const exp = item.querySelector('.mcq-explain');
    const corr = parseInt(item.getAttribute('data-correct'), 10);
    const willOpen = exp && !exp.classList.contains('open');
    if (exp) exp.classList.toggle('open', willOpen);
    item.querySelectorAll('.mcq-opt').forEach(function(optEl, idx) {
      optEl.classList.remove('is-wrong');
      const mark = optEl.querySelector('.mcq-opt-mark');
      if (willOpen && idx === corr) {
        optEl.classList.add('is-correct');
        if (mark) mark.textContent = '✓';
      } else if (!willOpen) {
        optEl.classList.remove('is-correct');
        if (mark) mark.textContent = '';
      }
    });
  } else {
    const sol = item.querySelector('.written-sol');
    if (sol) sol.classList.toggle('open');
  }
};

window.pickMcqOption = function(qIdx, pickedIdx, el) {
  const item = document.querySelector('.q-item[data-idx="' + qIdx + '"]');
  if (!item) return;
  const corr = parseInt(item.getAttribute('data-correct'), 10);
  const opts = item.querySelectorAll('.mcq-opt');
  opts.forEach(function(o) {
    o.classList.remove('is-correct', 'is-wrong');
    const m = o.querySelector('.mcq-opt-mark');
    if (m) m.textContent = '';
  });
  if (corr >= 0 && corr < opts.length) {
    if (pickedIdx === corr) {
      el.classList.add('is-correct');
      const m = el.querySelector('.mcq-opt-mark');
      if (m) m.textContent = '✓';
    } else {
      el.classList.add('is-wrong');
      const wm = el.querySelector('.mcq-opt-mark');
      if (wm) wm.textContent = '✗';
      opts[corr].classList.add('is-correct');
      const cm = opts[corr].querySelector('.mcq-opt-mark');
      if (cm) cm.textContent = '✓';
    }
  } else {
    el.classList.add('is-correct');
  }
  const exp = item.querySelector('.mcq-explain');
  if (exp) exp.classList.add('open');
};

window.toggleDone = function(el, qKey) {
  const isNow = !el.classList.contains('checked');
  el.classList.toggle('checked', isNow);
  if (window.NovaBridge && window.NovaBridge.onToggleDone) {
    window.NovaBridge.onToggleDone(qKey, isNow);
  }
};

renderPage();
</script>
</body>
</html>"""
    }

    // ================= MAIN PYQ + IMPORTANT TAB UI & BOOK-PAGE READER OVERLAY =================

    @SuppressLint("ClickableViewAccessibility", "SetJavaScriptEnabled")
    fun buildPyqTabAndReader(
        activity: Activity,
        rootFrame: FrameLayout,
        insertReaderBefore: View,
        makeBackBtn: (() -> Unit) -> View
    ): Triple<ScrollView, FrameLayout, () -> Unit> {
        val density = activity.resources.displayMetrics.density
        fun dp(v: Int): Int = (v * density).toInt()

        fun applySpring(target: View) {
            target.setOnTouchListener { v, ev ->
                when (ev.actionMasked) {
                    MotionEvent.ACTION_DOWN -> {
                        v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                        v.animate().scaleX(0.975f).scaleY(0.975f).alpha(0.90f).setDuration(75L)
                            .setInterpolator(DecelerateInterpolator()).start()
                    }
                    MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                        v.animate().scaleX(1f).scaleY(1f).alpha(1f).setDuration(140L)
                            .setInterpolator(DecelerateInterpolator()).start()
                    }
                }
                false
            }
        }

        // ---- 1. CLEAN PYQ & IMPORTANT LIST TAB ----
        val scroll = ScrollView(activity).apply {
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
            isVerticalScrollBarEnabled = false
            isSmoothScrollingEnabled = true
            overScrollMode = View.OVER_SCROLL_NEVER
            visibility = View.GONE
        }

        val inner = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
            setPadding(dp(14), dp(12), dp(14), dp(96))
        }

        var activeSubTab = 0 // 0 = PYQ, 1 = Important
        var selectedSubject = "All"
        var selectedCategory = "All"

        val switcherRow = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            background = GradientDrawable().apply {
                cornerRadius = dp(16).toFloat()
                setColor(Color.parseColor("#CC08152B"))
                setStroke(dp(1), Color.parseColor("#3838BDF8"))
            }
            setPadding(dp(4), dp(4), dp(4), dp(4))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }

        val btnSubPyq = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setPadding(dp(10), dp(9), dp(10), dp(9))
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        val ivSubPyq = ImageView(activity).apply {
            layoutParams = LinearLayout.LayoutParams(dp(15), dp(15)).apply { marginEnd = dp(7) }
        }
        val tvSubPyq = TextView(activity).apply {
            text = "PYQ Papers"
            textSize = 12.5f
            setTypeface(null, Typeface.BOLD)
        }
        btnSubPyq.addView(ivSubPyq)
        btnSubPyq.addView(tvSubPyq)

        val btnSubImp = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setPadding(dp(10), dp(9), dp(10), dp(9))
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        val ivSubImp = ImageView(activity).apply {
            layoutParams = LinearLayout.LayoutParams(dp(15), dp(15)).apply { marginEnd = dp(7) }
        }
        val tvSubImp = TextView(activity).apply {
            text = "Important"
            textSize = 12.5f
            setTypeface(null, Typeface.BOLD)
        }
        btnSubImp.addView(ivSubImp)
        btnSubImp.addView(tvSubImp)

        switcherRow.addView(btnSubPyq)
        switcherRow.addView(btnSubImp)
        inner.addView(switcherRow)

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

        val contentList = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(10) }
        }
        inner.addView(contentList)
        scroll.addView(inner)

        // ---- 2. CLEAN BOOK-PAGE WEBVIEW READER (KATEX + MHCHEM + AUTO-DIM TIMER) ----
        val readerOverlay = FrameLayout(activity).apply {
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
            setBackgroundColor(Color.parseColor("#FF0B1220"))
            visibility = View.GONE
            isClickable = true
            isFocusable = true
        }

        val readerColumn = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        }

        // Minimal Calm Top Bar inside Reader
        val topBar = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(12), dp(28), dp(12), dp(10))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }

        var warmBookMode = pyqPrefs(activity).getBoolean("pyq_warm_book_mode", false)
        var currentReaderPaper: PyqPaper? = null
        var isFullSolutionMode = false

        // Auto-Dimming Ghost Timer state
        var timerRunning = false
        var timerSeconds = 0L
        var activeTimerPaperId = ""
        var timerTicker: Runnable? = null
        var timerAutoDimRunnable: Runnable? = null

        lateinit var closeReaderFn: () -> Unit

        val btnBack = makeBackBtn { closeReaderFn() }

        val readerTitleCol = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginStart = dp(10); marginEnd = dp(8)
            }
        }
        val tvReaderTitle = TextView(activity).apply {
            text = "PYQ Paper"
            setTextColor(Color.WHITE)
            textSize = 14.5f
            setTypeface(null, Typeface.BOLD)
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
        }
        val tvReaderSub = TextView(activity).apply {
            text = ""
            setTextColor(Color.parseColor("#8FA3BF"))
            textSize = 10.5f
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
        }
        readerTitleCol.addView(tvReaderTitle)
        readerTitleCol.addView(tvReaderSub)

        // Subtle Paper Theme Toggle (Book Ivory vs Calm Night Ink)
        val btnThemeToggle = FrameLayout(activity).apply {
            layoutParams = LinearLayout.LayoutParams(dp(34), dp(34)).apply { marginEnd = dp(6) }
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.parseColor("#2238BDF8"))
                setStroke(dp(1), Color.parseColor("#4438BDF8"))
            }
        }
        val ivThemeIcon = ImageView(activity).apply {
            layoutParams = FrameLayout.LayoutParams(dp(17), dp(17), Gravity.CENTER)
        }
        btnThemeToggle.addView(ivThemeIcon)

        // Minimal 1-Tap Full Solution Toggle Pill
        val btnSolMode = TextView(activity).apply {
            text = "Solutions"
            setTextColor(Color.parseColor("#FDE047"))
            textSize = 11f
            setTypeface(null, Typeface.BOLD)
            gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                cornerRadius = dp(14).toFloat()
                setColor(Color.parseColor("#24FBBF24"))
                setStroke(dp(1), Color.parseColor("#66FBBF24"))
            }
            setPadding(dp(10), dp(7), dp(10), dp(7))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { marginEnd = dp(6) }
        }

        // Crisp Save PDF Icon Button (exports real LaTeX PDF via Android PrintManager!)
        val btnPrintPdf = FrameLayout(activity).apply {
            layoutParams = LinearLayout.LayoutParams(dp(34), dp(34))
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.parseColor("#2238BDF8"))
                setStroke(dp(1), Color.parseColor("#5538BDF8"))
            }
            addView(ImageView(activity).apply {
                layoutParams = FrameLayout.LayoutParams(dp(16), dp(16), Gravity.CENTER)
                setImageDrawable(PyqGlyphDrawable("download", Color.parseColor("#7DD3FC")))
            })
        }

        topBar.addView(btnBack)
        topBar.addView(readerTitleCol)
        topBar.addView(btnThemeToggle)
        topBar.addView(btnSolMode)
        topBar.addView(btnPrintPdf)

        val topDivider = View(activity).apply {
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(1))
            setBackgroundColor(Color.parseColor("#2294A3B8"))
        }

        val readerWebView = WebView(activity).apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                0,
                1f
            )
            setBackgroundColor(Color.parseColor("#FF0B1220"))
            overScrollMode = View.OVER_SCROLL_NEVER
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            settings.cacheMode = WebSettings.LOAD_CACHE_ELSE_NETWORK
            settings.builtInZoomControls = false
            settings.displayZoomControls = false
            settings.textZoom = 100
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                settings.mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
            }
            webViewClient = WebViewClient()
        }

        // Bridge for saving Done ticks cleanly from Book Page JS into SharedPreferences
        readerWebView.addJavascriptInterface(object {
            @JavascriptInterface
            fun onToggleDone(qKey: String, isDone: Boolean) {
                val p = currentReaderPaper ?: return
                val doneKey = "done_qs_${p.id}"
                val set = (pyqPrefs(activity).getStringSet(doneKey, emptySet()) ?: emptySet()).toMutableSet()
                if (isDone) set.add(qKey) else set.remove(qKey)
                pyqPrefs(activity).edit().putStringSet(doneKey, set).apply()
            }
        }, "NovaBridge")

        readerColumn.addView(topBar)
        readerColumn.addView(topDivider)
        readerColumn.addView(readerWebView)
        readerOverlay.addView(readerColumn)

        // ---- FLOATING AUTO-DIMMING GHOST TIMER PILL ----
        val timerPill = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = GradientDrawable().apply {
                cornerRadius = dp(20).toFloat()
                setColor(Color.parseColor("#E60F1C33"))
                setStroke(dp(1), Color.parseColor("#5538BDF8"))
            }
            setPadding(dp(10), dp(6), dp(10), dp(6))
            elevation = dp(6).toFloat()
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.BOTTOM or Gravity.END
            ).apply {
                marginEnd = dp(14)
                bottomMargin = dp(20)
            }
        }
        val timerLiveDot = View(activity).apply {
            layoutParams = LinearLayout.LayoutParams(dp(6), dp(6)).apply { marginEnd = dp(6) }
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.parseColor("#34D399"))
            }
        }
        val tvTimerDigits = TextView(activity).apply {
            text = "00:00"
            setTextColor(Color.WHITE)
            textSize = 12f
            setTypeface(Typeface.MONOSPACE, Typeface.BOLD)
        }
        val timerControlsRow = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { marginStart = dp(8) }
        }
        val btnTimerToggle = TextView(activity).apply {
            text = "Pause"
            setTextColor(Color.parseColor("#FDE047"))
            textSize = 10.5f
            setTypeface(null, Typeface.BOLD)
            setPadding(dp(7), dp(3), dp(7), dp(3))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { marginEnd = dp(4) }
        }
        val btnTimerReset = TextView(activity).apply {
            text = "Reset"
            setTextColor(Color.parseColor("#FB7185"))
            textSize = 10.5f
            setTypeface(null, Typeface.BOLD)
            setPadding(dp(7), dp(3), dp(5), dp(3))
        }
        timerControlsRow.addView(btnTimerToggle)
        timerControlsRow.addView(btnTimerReset)
        timerPill.addView(timerLiveDot)
        timerPill.addView(tvTimerDigits)
        timerPill.addView(timerControlsRow)
        readerOverlay.addView(timerPill)

        fun persistCurrentPaperTimer() {
            if (activeTimerPaperId.isNotBlank()) {
                pyqPrefs(activity).edit().putLong("pyq_timer_$activeTimerPaperId", timerSeconds).apply()
            }
        }

        fun updateTimerDotAndLabel() {
            tvTimerDigits.text = formatTimerHms(timerSeconds)
            btnTimerToggle.text = if (timerRunning) "Pause" else "Start"
            btnTimerToggle.setTextColor(Color.parseColor(if (timerRunning) "#FDE047" else "#34D399"))
            timerLiveDot.background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.parseColor(if (timerRunning) "#34D399" else "#FBBF24"))
            }
        }

        fun dimTimerToGhostMode() {
            timerControlsRow.visibility = View.GONE
            timerPill.animate()
                .alpha(0.22f)
                .scaleX(0.90f)
                .scaleY(0.90f)
                .setDuration(240L)
                .setInterpolator(DecelerateInterpolator())
                .start()
        }

        fun wakeTimerAndScheduleAutoDim() {
            timerAutoDimRunnable?.let { mainHandler.removeCallbacks(it) }
            timerControlsRow.visibility = View.VISIBLE
            timerPill.animate()
                .alpha(0.95f)
                .scaleX(1.0f)
                .scaleY(1.0f)
                .setDuration(150L)
                .setInterpolator(DecelerateInterpolator())
                .start()
            val dimTask = Runnable {
                if (readerOverlay.visibility == View.VISIBLE) dimTimerToGhostMode()
            }
            timerAutoDimRunnable = dimTask
            mainHandler.postDelayed(dimTask, 3500L)
        }

        fun stopTimerTicker() {
            timerTicker?.let { mainHandler.removeCallbacks(it) }
            timerTicker = null
            timerAutoDimRunnable?.let { mainHandler.removeCallbacks(it) }
            timerAutoDimRunnable = null
            timerRunning = false
            persistCurrentPaperTimer()
        }

        fun startTimerTicker() {
            timerTicker?.let { mainHandler.removeCallbacks(it) }
            timerRunning = true
            updateTimerDotAndLabel()
            val tick = object : Runnable {
                override fun run() {
                    if (activity.isFinishing || activity.isDestroyed || readerOverlay.visibility != View.VISIBLE) {
                        stopTimerTicker()
                        return
                    }
                    if (timerRunning) {
                        timerSeconds++
                        tvTimerDigits.text = formatTimerHms(timerSeconds)
                        if (timerSeconds % 5L == 0L) persistCurrentPaperTimer()
                        mainHandler.postDelayed(this, 1000L)
                    }
                }
            }
            timerTicker = tick
            mainHandler.postDelayed(tick, 1000L)
        }

        timerPill.setOnClickListener {
            if (timerControlsRow.visibility != View.VISIBLE) wakeTimerAndScheduleAutoDim()
            else dimTimerToGhostMode()
        }
        btnTimerToggle.setOnClickListener {
            if (timerRunning) {
                timerRunning = false
                timerTicker?.let { mainHandler.removeCallbacks(it) }
                persistCurrentPaperTimer()
                updateTimerDotAndLabel()
            } else {
                startTimerTicker()
            }
            wakeTimerAndScheduleAutoDim()
        }
        btnTimerReset.setOnClickListener {
            timerSeconds = 0L
            persistCurrentPaperTimer()
            updateTimerDotAndLabel()
            wakeTimerAndScheduleAutoDim()
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            readerWebView.setOnScrollChangeListener { _, _, _, _, _ ->
                if (timerPill.visibility == View.VISIBLE && timerControlsRow.visibility == View.VISIBLE) {
                    timerAutoDimRunnable?.let { mainHandler.removeCallbacks(it) }
                    dimTimerToGhostMode()
                }
            }
        }

        fun applyReaderChromeTheme() {
            val bgCol = Color.parseColor(if (warmBookMode) "#FFFAF6EE" else "#FF0B1220")
            val inkCol = Color.parseColor(if (warmBookMode) "#1C1F26" else "#FFFFFF")
            val subCol = Color.parseColor(if (warmBookMode) "#5F6878" else "#8FA3BF")
            readerOverlay.setBackgroundColor(bgCol)
            topBar.setBackgroundColor(bgCol)
            readerWebView.setBackgroundColor(bgCol)
            tvReaderTitle.setTextColor(inkCol)
            tvReaderSub.setTextColor(subCol)
            ivThemeIcon.setImageDrawable(
                PyqGlyphDrawable(
                    if (warmBookMode) "moon" else "sun",
                    Color.parseColor(if (warmBookMode) "#0284C7" else "#FDE047")
                )
            )
        }

        fun updateSolModePillUi() {
            if (isFullSolutionMode) {
                btnSolMode.text = "Questions"
                btnSolMode.setTextColor(Color.parseColor("#030917"))
                btnSolMode.background = GradientDrawable().apply {
                    cornerRadius = dp(14).toFloat()
                    setColor(Color.parseColor("#FDE047"))
                }
            } else {
                btnSolMode.text = "Full Solution"
                btnSolMode.setTextColor(Color.parseColor(if (warmBookMode) "#B45309" else "#FDE047"))
                btnSolMode.background = GradientDrawable().apply {
                    cornerRadius = dp(14).toFloat()
                    setColor(Color.parseColor("#24FBBF24"))
                    setStroke(dp(1), Color.parseColor("#66FBBF24"))
                }
            }
        }

        btnThemeToggle.setOnClickListener {
            warmBookMode = !warmBookMode
            pyqPrefs(activity).edit().putBoolean("pyq_warm_book_mode", warmBookMode).apply()
            applyReaderChromeTheme()
            updateSolModePillUi()
            readerWebView.evaluateJavascript("window.setWarmTheme($warmBookMode);", null)
        }

        btnSolMode.setOnClickListener {
            isFullSolutionMode = !isFullSolutionMode
            updateSolModePillUi()
            readerWebView.evaluateJavascript("window.setFullSolution($isFullSolutionMode);", null)
        }

        btnPrintPdf.setOnClickListener {
            val jobTitle = tvReaderTitle.text?.toString()?.ifBlank { "NovaPulse_PYQ" } ?: "NovaPulse_PYQ"
            try {
                val pm = activity.getSystemService(Context.PRINT_SERVICE) as PrintManager
                val adapter = readerWebView.createPrintDocumentAdapter(jobTitle)
                pm.print(jobTitle, adapter, PrintAttributes.Builder().build())
            } catch (t: Throwable) {
                Toast.makeText(activity, "PDF export unavailable: ${t.message}", Toast.LENGTH_SHORT).show()
            }
        }

        closeReaderFn = {
            stopTimerTicker()
            if (readerOverlay.visibility == View.VISIBLE) {
                readerOverlay.animate().alpha(0f).setDuration(140L)
                    .withEndAction {
                        readerOverlay.visibility = View.GONE
                        readerOverlay.alpha = 1f
                    }.start()
            }
        }
        // Tag close callback on overlay so hardware back press can invoke it cleanly!
        readerOverlay.tag = closeReaderFn

        val insertIdx = rootFrame.indexOfChild(insertReaderBefore).coerceAtLeast(0)
        rootFrame.addView(readerOverlay, insertIdx)

        fun openPaperInBookReader(paper: PyqPaper) {
            currentReaderPaper = paper
            isFullSolutionMode = false
            activeTimerPaperId = paper.id
            timerSeconds = pyqPrefs(activity).getLong("pyq_timer_${paper.id}", 0L)
            updateTimerDotAndLabel()

            tvReaderTitle.text = paper.title
            tvReaderSub.text = "${paper.subject} • ${paper.year}" +
                (if (paper.setCode.isNotBlank()) " • Set ${paper.setCode}" else "")
            btnSolMode.visibility = View.VISIBLE
            timerPill.visibility = View.VISIBLE
            applyReaderChromeTheme()
            updateSolModePillUi()

            val doneSet = pyqPrefs(activity).getStringSet("done_qs_${paper.id}", emptySet()) ?: emptySet()
            val html = buildPaperBookHtml(paper, doneSet, warmBookMode)
            readerWebView.loadDataWithBaseURL("https://cdn.jsdelivr.net/", html, "text/html", "UTF-8", null)

            readerOverlay.visibility = View.VISIBLE
            readerOverlay.alpha = 0f
            readerOverlay.animate().alpha(1f).setDuration(165L).start()

            startTimerTicker()
            wakeTimerAndScheduleAutoDim()
        }

        fun openImportantInBookReader(note: ImportantNote) {
            currentReaderPaper = null
            stopTimerTicker()
            tvReaderTitle.text = note.title
            tvReaderSub.text = note.category
            btnSolMode.visibility = View.GONE
            timerPill.visibility = View.GONE
            applyReaderChromeTheme()

            val html = buildImportantBookHtml(note, warmBookMode)
            readerWebView.loadDataWithBaseURL("https://cdn.jsdelivr.net/", html, "text/html", "UTF-8", null)

            readerOverlay.visibility = View.VISIBLE
            readerOverlay.alpha = 0f
            readerOverlay.animate().alpha(1f).setDuration(165L).start()
        }

        // ---- 3. CLEAN EDITORIAL PAPER & IMPORTANT LIST ----
        lateinit var renderContent: () -> Unit

        fun renderChips() {
            chipRow.removeAllViews()
            val list = if (activeSubTab == 0) PYQ_SUBJECTS else IMPORTANT_CATEGORIES
            val activeKey = if (activeSubTab == 0) selectedSubject else selectedCategory
            for (item in list) {
                val isSel = item == activeKey
                val accent = if (item == "All") "#38BDF8" else subjectAccentHex(item)
                val chip = TextView(activity).apply {
                    text = item
                    textSize = 11.5f
                    setTypeface(null, Typeface.BOLD)
                    setTextColor(if (isSel) Color.parseColor("#030917") else Color.parseColor("#CBD5E1"))
                    background = GradientDrawable().apply {
                        cornerRadius = dp(16).toFloat()
                        if (isSel) {
                            setColor(Color.parseColor(accent))
                        } else {
                            setColor(Color.parseColor("#B808152B"))
                            setStroke(dp(1), Color.parseColor("#3338BDF8"))
                        }
                    }
                    setPadding(dp(13), dp(6), dp(13), dp(6))
                    layoutParams = LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT
                    ).apply { marginEnd = dp(7) }
                    setOnClickListener {
                        if (activeSubTab == 0) selectedSubject = item else selectedCategory = item
                        renderChips()
                        renderContent()
                    }
                }
                chipRow.addView(chip)
            }
        }

        fun updateSwitcherStyles() {
            val isPyq = activeSubTab == 0
            btnSubPyq.background = if (isPyq) {
                GradientDrawable(
                    GradientDrawable.Orientation.LEFT_RIGHT,
                    intArrayOf(Color.parseColor("#38BDF8"), Color.parseColor("#0284C7"))
                ).apply { cornerRadius = dp(13).toFloat() }
            } else null
            tvSubPyq.setTextColor(if (isPyq) Color.WHITE else Color.parseColor("#94A3B8"))
            ivSubPyq.setImageDrawable(PyqGlyphDrawable("paper", if (isPyq) Color.WHITE else Color.parseColor("#94A3B8")))

            btnSubImp.background = if (!isPyq) {
                GradientDrawable(
                    GradientDrawable.Orientation.LEFT_RIGHT,
                    intArrayOf(Color.parseColor("#FDE047"), Color.parseColor("#F59E0B"))
                ).apply { cornerRadius = dp(13).toFloat() }
            } else null
            tvSubImp.setTextColor(if (!isPyq) Color.parseColor("#030917") else Color.parseColor("#FDE047"))
            ivSubImp.setImageDrawable(PyqGlyphDrawable("spark", if (!isPyq) Color.parseColor("#030917") else Color.parseColor("#FDE047")))
        }

        fun buildComingSoonCard(title: String, subtitle: String, accentHex: String): LinearLayout {
            return LinearLayout(activity).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                background = GradientDrawable().apply {
                    cornerRadius = dp(20).toFloat()
                    setColor(Color.parseColor("#CC08152B"))
                    setStroke(dp(1), Color.parseColor("#3838BDF8"))
                }
                setPadding(dp(22), dp(32), dp(22), dp(32))
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { topMargin = dp(14) }

                addView(FrameLayout(activity).apply {
                    layoutParams = LinearLayout.LayoutParams(dp(48), dp(48)).apply { bottomMargin = dp(12) }
                    background = GradientDrawable().apply {
                        shape = GradientDrawable.OVAL
                        setColor(Color.parseColor("#2238BDF8"))
                    }
                    addView(ImageView(activity).apply {
                        layoutParams = FrameLayout.LayoutParams(dp(22), dp(22), Gravity.CENTER)
                        setImageDrawable(PyqGlyphDrawable(if (activeSubTab == 0) "paper" else "spark", Color.parseColor(accentHex)))
                    })
                })
                addView(TextView(activity).apply {
                    text = "COMING SOON"
                    setTextColor(Color.parseColor(accentHex))
                    textSize = 10f
                    setTypeface(null, Typeface.BOLD)
                    letterSpacing = 0.2f
                })
                addView(TextView(activity).apply {
                    text = title
                    setTextColor(Color.WHITE)
                    textSize = 16.5f
                    setTypeface(null, Typeface.BOLD)
                    gravity = Gravity.CENTER
                    setPadding(0, dp(5), 0, dp(4))
                })
                addView(TextView(activity).apply {
                    text = subtitle
                    setTextColor(Color.parseColor("#94A3B8"))
                    textSize = 12f
                    gravity = Gravity.CENTER
                    setLineSpacing(dp(2).toFloat(), 1.08f)
                })
            }
        }

        renderContent = {
            contentList.removeAllViews()
            if (activeSubTab == 0) {
                val filtered = papersList.filter {
                    selectedSubject == "All" || it.subject.equals(selectedSubject, ignoreCase = true)
                }
                if (filtered.isEmpty()) {
                    val label = if (selectedSubject == "All") "PYQ Papers Coming Soon" else "$selectedSubject PYQs Coming Soon"
                    contentList.addView(
                        buildComingSoonCard(
                            label,
                            "Previous year papers with LaTeX, Chemistry reactions & 1-tap book solutions will appear here automatically.",
                            "#38BDF8"
                        )
                    )
                } else {
                    for (paper in filtered) {
                        val accentHex = subjectAccentHex(paper.subject)
                        val accentInt = Color.parseColor(accentHex)
                        val iconKind = subjectIconKind(paper.subject)
                        val isNew = (System.currentTimeMillis() - paper.createdAtMs) < (72L * 3600_000L)
                        val savedSec = pyqPrefs(activity).getLong("pyq_timer_${paper.id}", 0L)

                        // Sleek Editorial Row (NO awkward cramped corner year box!)
                        val row = LinearLayout(activity).apply {
                            orientation = LinearLayout.HORIZONTAL
                            gravity = Gravity.CENTER_VERTICAL
                            background = GradientDrawable().apply {
                                cornerRadius = dp(16).toFloat()
                                setColor(Color.parseColor("#CC0A182E"))
                                setStroke(dp(1), Color.argb(62, Color.red(accentInt), Color.green(accentInt), Color.blue(accentInt)))
                            }
                            setPadding(dp(12), dp(12), dp(12), dp(12))
                            layoutParams = LinearLayout.LayoutParams(
                                LinearLayout.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.WRAP_CONTENT
                            ).apply { topMargin = dp(8) }
                            setOnClickListener { openPaperInBookReader(paper) }
                        }
                        applySpring(row)

                        // Clean Subject Icon Disc (Atom / Flask / Pi / अ / Aa)
                        val iconDisc = FrameLayout(activity).apply {
                            layoutParams = LinearLayout.LayoutParams(dp(44), dp(44)).apply { marginEnd = dp(12) }
                            background = GradientDrawable().apply {
                                cornerRadius = dp(13).toFloat()
                                setColor(Color.argb(34, Color.red(accentInt), Color.green(accentInt), Color.blue(accentInt)))
                                setStroke(dp(1), Color.argb(110, Color.red(accentInt), Color.green(accentInt), Color.blue(accentInt)))
                            }
                            addView(ImageView(activity).apply {
                                layoutParams = FrameLayout.LayoutParams(dp(22), dp(22), Gravity.CENTER)
                                setImageDrawable(PyqGlyphDrawable(iconKind, accentInt, 2.0f))
                            })
                        }

                        val col = LinearLayout(activity).apply {
                            orientation = LinearLayout.VERTICAL
                            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp(8) }
                        }

                        // Subtle Top Tag Line: SUBJECT • YEAR [• SET] [• NEW]
                        val kickerRow = LinearLayout(activity).apply {
                            orientation = LinearLayout.HORIZONTAL
                            gravity = Gravity.CENTER_VERTICAL
                        }
                        val kickerText = buildString {
                            append(paper.subject.uppercase(Locale.ENGLISH))
                            append(" • ").append(paper.year)
                            if (paper.setCode.isNotBlank()) append(" • ").append(paper.setCode)
                        }
                        kickerRow.addView(TextView(activity).apply {
                            text = kickerText
                            setTextColor(accentInt)
                            textSize = 10f
                            setTypeface(null, Typeface.BOLD)
                            letterSpacing = 0.05f
                        })
                        if (isNew) {
                            kickerRow.addView(TextView(activity).apply {
                                text = "NEW"
                                setTextColor(Color.parseColor("#34D399"))
                                textSize = 9f
                                setTypeface(null, Typeface.BOLD)
                                background = GradientDrawable().apply {
                                    cornerRadius = dp(5).toFloat()
                                    setColor(Color.parseColor("#2234D399"))
                                }
                                setPadding(dp(5), dp(1), dp(5), dp(1))
                                layoutParams = LinearLayout.LayoutParams(
                                    ViewGroup.LayoutParams.WRAP_CONTENT,
                                    ViewGroup.LayoutParams.WRAP_CONTENT
                                ).apply { marginStart = dp(6) }
                            })
                        }
                        col.addView(kickerRow)

                        // Main Paper Title
                        col.addView(TextView(activity).apply {
                            text = paper.title
                            setTextColor(Color.WHITE)
                            textSize = 14.5f
                            setTypeface(null, Typeface.BOLD)
                            maxLines = 2
                            ellipsize = TextUtils.TruncateAt.END
                            setPadding(0, dp(2), 0, dp(3))
                        })

                        // Clean Footer Meta: Questions count + Timer (if practiced)
                        val footStr = buildString {
                            append("${paper.questions.size} Questions")
                            if (savedSec > 0L) append("  •  ${formatTimerHms(savedSec)}")
                        }
                        col.addView(TextView(activity).apply {
                            text = footStr
                            setTextColor(Color.parseColor("#94A3B8"))
                            textSize = 11f
                        })

                        val arrow = ImageView(activity).apply {
                            layoutParams = LinearLayout.LayoutParams(dp(16), dp(16))
                            setImageDrawable(PyqGlyphDrawable("chevron_right", Color.parseColor("#64748B"), 2.1f))
                        }

                        row.addView(iconDisc)
                        row.addView(col)
                        row.addView(arrow)
                        contentList.addView(row)
                    }
                }
            } else {
                val filtered = importantList.filter {
                    selectedCategory == "All" || it.category.equals(selectedCategory, ignoreCase = true)
                }
                if (filtered.isEmpty()) {
                    val label = if (selectedCategory == "All") "Important Rules & Vidhayein Coming Soon" else "$selectedCategory Coming Soon"
                    contentList.addView(
                        buildComingSoonCard(
                            label,
                            "Hindi Vidhayein, English Grammar Rules, Physics/Chem Formulas & Revision Sheets will appear here.",
                            "#FBBF24"
                        )
                    )
                } else {
                    for (note in filtered) {
                        val accentHex = subjectAccentHex(note.category)
                        val accentInt = Color.parseColor(accentHex)
                        val iconKind = subjectIconKind(note.category)

                        val row = LinearLayout(activity).apply {
                            orientation = LinearLayout.HORIZONTAL
                            gravity = Gravity.CENTER_VERTICAL
                            background = GradientDrawable().apply {
                                cornerRadius = dp(16).toFloat()
                                setColor(Color.parseColor("#CC0A182E"))
                                setStroke(dp(1), Color.argb(62, Color.red(accentInt), Color.green(accentInt), Color.blue(accentInt)))
                            }
                            setPadding(dp(12), dp(12), dp(12), dp(12))
                            layoutParams = LinearLayout.LayoutParams(
                                LinearLayout.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.WRAP_CONTENT
                            ).apply { topMargin = dp(8) }
                            setOnClickListener { openImportantInBookReader(note) }
                        }
                        applySpring(row)

                        val iconDisc = FrameLayout(activity).apply {
                            layoutParams = LinearLayout.LayoutParams(dp(44), dp(44)).apply { marginEnd = dp(12) }
                            background = GradientDrawable().apply {
                                cornerRadius = dp(13).toFloat()
                                setColor(Color.argb(34, Color.red(accentInt), Color.green(accentInt), Color.blue(accentInt)))
                                setStroke(dp(1), Color.argb(110, Color.red(accentInt), Color.green(accentInt), Color.blue(accentInt)))
                            }
                            addView(ImageView(activity).apply {
                                layoutParams = FrameLayout.LayoutParams(dp(22), dp(22), Gravity.CENTER)
                                setImageDrawable(PyqGlyphDrawable(iconKind, accentInt, 2.0f))
                            })
                        }

                        val col = LinearLayout(activity).apply {
                            orientation = LinearLayout.VERTICAL
                            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp(8) }
                        }
                        col.addView(TextView(activity).apply {
                            text = note.category.uppercase(Locale.ENGLISH)
                            setTextColor(accentInt)
                            textSize = 10f
                            setTypeface(null, Typeface.BOLD)
                            letterSpacing = 0.06f
                        })
                        col.addView(TextView(activity).apply {
                            text = note.title
                            setTextColor(Color.WHITE)
                            textSize = 14.5f
                            setTypeface(null, Typeface.BOLD)
                            maxLines = 2
                            ellipsize = TextUtils.TruncateAt.END
                            setPadding(0, dp(2), 0, dp(2))
                        })
                        val subMeta = if (note.subtitle.isNotBlank()) "${note.subtitle} • ${note.points.size} Points" else "${note.points.size} Key Points"
                        col.addView(TextView(activity).apply {
                            text = subMeta
                            setTextColor(Color.parseColor("#94A3B8"))
                            textSize = 11f
                        })

                        val arrow = ImageView(activity).apply {
                            layoutParams = LinearLayout.LayoutParams(dp(16), dp(16))
                            setImageDrawable(PyqGlyphDrawable("chevron_right", Color.parseColor("#64748B"), 2.1f))
                        }

                        row.addView(iconDisc)
                        row.addView(col)
                        row.addView(arrow)
                        contentList.addView(row)
                    }
                }
            }
        }

        applySpring(btnSubPyq)
        applySpring(btnSubImp)
        btnSubPyq.setOnClickListener {
            if (activeSubTab != 0) {
                activeSubTab = 0
                updateSwitcherStyles()
                renderChips()
                renderContent()
            }
        }
        btnSubImp.setOnClickListener {
            if (activeSubTab != 1) {
                activeSubTab = 1
                updateSwitcherStyles()
                renderChips()
                renderContent()
            }
        }

        updateSwitcherStyles()
        renderChips()
        renderContent()

        val refreshAll: () -> Unit = {
            renderChips()
            renderContent()
        }
        return Triple(scroll, readerOverlay, refreshAll)
    }
}
