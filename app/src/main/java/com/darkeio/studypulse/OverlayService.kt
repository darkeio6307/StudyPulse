package com.darkeio.studypulse

import android.annotation.SuppressLint
import android.app.Activity
import android.content.Context
import android.content.pm.ActivityInfo
import android.content.res.Configuration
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
 * NovaPyqHub v7.2 — Book-Page PYQ & Important Studio:
 * - Bulletproof KaTeX + mhchem LaTeX (Dual-CDN fallback + Bare-LaTeX Auto-Wrapper for raw \frac/\hat/\int/\underset!)
 * - Canonical Hindi/English Subject & Category matching (गणित->Maths, हिन्दी->Hindi, भौतिक->Physics, रसायन->Chemistry)
 * - Year -> PYQ clean drill-down inside PYQ tab
 * - Calm Editorial Book-Page UI (Warm Ivory / Midnight Ink, ZERO ugly yellow boxes!)
 * - Full Landscape Mode + 1-Tap Rotate Toggle + Responsive wide reading sheet
 * - Complete Multi-Format Parser (questions, sections, parts, subquestions) + Auto-Dim Ghost Timer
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
        val type: String = "written",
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

    val AI_PROMPT_PYQ_PAPER = """Convert the ENTIRE attached exam paper PDF/photos into STRICT valid JSON for the NovaPulse Book-Page PYQ Reader (KaTeX + mhchem LaTeX).
CRITICAL RULES:
1. Output ONLY raw valid JSON (no extra intro/outro text).
2. INCLUDE 100% OF ALL QUESTIONS AND EVERY SUB-PART (Q1 to the last question, every क/ख/ग/घ or a/b/c/d) — DO NOT skip, summarize, or omit ANY question!
3. Set "subject" strictly to one of: "Physics", "Chemistry", "Maths", "Hindi", or "English".
4. Wrap EVERY Maths, Physics & Chemistry expression in LaTeX delimiters:
   - Inline math: ${'$'}E = mc^2$, $\frac{x-1}{-3} = \frac{y-2}{2k}$, $3\hat{i} + 2\hat{j} - 8\hat{k}$, $\int \sqrt{\tan x}\,dx$
   - Display equations/chemistry reactions: $$...$$
   - Chemistry reactions with compound names BELOW formulas:
     $$\underset{\text{एथेनॉल}}{\text{C}_2\text{H}_5\text{OH}} \xrightarrow[443\text{ K}]{\text{Conc. H}_2\text{SO}_4} \underset{\text{एथीन}}{\text{CH}_2=\text{CH}_2} + \text{H}_2\text{O}$$
   - Always double-escape backslashes in JSON strings (\\frac, \\hat, \\int, \\sqrt, \\text, \\underset, \\xrightarrow).
5. For MCQs: set "type": "mcq", put choices in "options": [...], and "correct" as 0-based index (0, 1, 2, or 3).
6. For written/numerical/derivation questions: set "type": "written", optional main formula in "formula", crisp step-by-step solution in "sol" (use \n for new lines and **bold** for step headings), and final answer in "ans".

EXACT JSON FORMAT:
{
  "subject": "Maths",
  "year": "2026",
  "set": "324(CX)",
  "title": "यूपी बोर्ड कक्षा 12 गणित पेपर 2026",
  "questions": [
    {
      "num": "1(क)",
      "type": "mcq",
      "marks": "1 अंक",
      "q": "$\\int_0^{\\pi/2} \\sin x\\,dx$ का मान है:",
      "options": ["$0$", "$1$", "$-1$", "$\\frac{1}{2}$"],
      "correct": 1,
      "sol": "$[-\\cos x]_0^{\\pi/2} = 0 - (-1) = 1$",
      "ans": "$1$"
    },
    {
      "num": "3(घ)",
      "type": "written",
      "marks": "2 अंक",
      "repeated": "4x Imp",
      "q": "यदि रेखाएँ $\\frac{x-1}{-3} = \\frac{y-2}{2k} = \\frac{z-3}{2}$ एवं $\\frac{x-1}{3k} = \\frac{y-1}{1} = \\frac{z-6}{-5}$ परस्पर लम्बवत् हैं, तो ${'$'}k$ का मान ज्ञात कीजिए।",
      "formula": "$${'$'}a_1 a_2 + b_1 b_2 + c_1 c_2 = 0$$",
      "sol": "**दिया है:** ${'$'}a_1=-3, b_1=2k, c_1=2$ तथा ${'$'}a_2=3k, b_2=1, c_2=-5$\n**हल:** $(-3)(3k) + (2k)(1) + (2)(-5) = 0$\n$-9k + 2k - 10 = 0 \\Rightarrow -7k = 10$",
      "ans": "${'$'}k = -\\frac{10}{7}$"
    }
  ]
}"""

    val AI_PROMPT_IMPORTANT_NOTES = """Convert the attached notes, grammar rules, formulas, or Hindi Vidhayein PDF/photo into STRICT valid JSON for the NovaPulse Important tab (supports **bold** and KaTeX LaTeX $...$ / $$...$$).
RULES:
1. Output ONLY raw valid JSON (no extra intro/outro text).
2. Choose "category" strictly from: "Hindi Vidhayein", "English Rules", "Physics", "Chemistry", "Maths", or "General".
3. Use **word** to bold key terms, author names, or rule names, and wrap Science/Maths formulas in $...$ or $$...$$ (double-escape backslashes: \\frac, \\text, \\underset).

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
     * Maps both Hindi Devanagari & English subject names to canonical filter tabs
     * so Maths/गणित, Hindi/हिन्दी, Physics/भौतिक विज्ञान, Chemistry/रसायन विज्ञान NEVER show empty tabs!
     */
    fun normalizeSubjectKey(rawSubject: String, titleFallback: String = ""): String {
        val combined = "$rawSubject $titleFallback".lowercase(Locale.ENGLISH)
        return when {
            combined.contains("phys") || combined.contains("भौतिक") -> "Physics"
            combined.contains("chem") || combined.contains("रसायन") -> "Chemistry"
            combined.contains("math") || combined.contains("गणित") -> "Maths"
            combined.contains("hindi") || combined.contains("हिन्द") || combined.contains("हिंद") -> "Hindi"
            combined.contains("eng") || combined.contains("अंग्रे") || combined.contains("अँग्रे") -> "English"
            else -> rawSubject.trim().ifBlank { "General" }
        }
    }

    fun normalizeCategoryKey(rawCategory: String, titleFallback: String = ""): String {
        val combined = "$rawCategory $titleFallback".lowercase(Locale.ENGLISH)
        return when {
            combined.contains("vidha") || combined.contains("विधा") || combined.contains("हिन्द") || combined.contains("हिंद") || combined.contains("hindi") -> "Hindi Vidhayein"
            combined.contains("eng") || combined.contains("grammar") || combined.contains("अंग्रे") -> "English Rules"
            combined.contains("phys") || combined.contains("भौतिक") -> "Physics"
            combined.contains("chem") || combined.contains("रसायन") -> "Chemistry"
            combined.contains("math") || combined.contains("गणित") -> "Maths"
            else -> "General"
        }
    }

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

            db.getReference("pyq_papers").limitToLast(120)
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

            db.getReference("pyq_important").limitToLast(120)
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

    /**
     * Extracts questions cleanly from flat `questions`, nested `sections[].questions`,
     * or parent items with `parts` / `subquestions` so ZERO questions are ever dropped!
     */
    private fun collectQuestionObjectsFromJson(root: JSONObject): List<JSONObject> {
        val out = mutableListOf<JSONObject>()
        fun addArray(arr: JSONArray?, parentNum: String = "") {
            if (arr == null) return
            for (i in 0 until arr.length()) {
                val qObj = arr.optJSONObject(i) ?: continue
                val subArr = qObj.optJSONArray("parts")
                    ?: qObj.optJSONArray("subquestions")
                    ?: qObj.optJSONArray("sub_questions")
                    ?: qObj.optJSONArray("items")
                val ownText = qObj.optString("q", qObj.optString("question", qObj.optString("text", qObj.optString("statement", "")))).trim()
                val ownNum = qObj.optString("num", qObj.optString("no", if (parentNum.isEmpty()) "${i + 1}" else "$parentNum(${i + 1})")).trim()
                if (subArr != null && subArr.length() > 0 && ownText.isEmpty()) {
                    addArray(subArr, ownNum)
                } else {
                    if (ownText.isNotEmpty()) out.add(qObj)
                    if (subArr != null && subArr.length() > 0) addArray(subArr, ownNum)
                }
            }
        }
        addArray(root.optJSONArray("questions"))
        val secArr = root.optJSONArray("sections")
        if (secArr != null) {
            for (s in 0 until secArr.length()) {
                val sec = secArr.optJSONObject(s) ?: continue
                addArray(sec.optJSONArray("questions") ?: sec.optJSONArray("items"))
            }
        }
        return out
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
            val rawSub = obj.optString("subject", fallbackSubject).ifBlank { fallbackSubject }
            val title = obj.optString("title", fallbackTitle).ifBlank { fallbackTitle }
            val subject = rawSub.trim()
            val year = obj.optString("year", "2026").ifBlank { "2026" }.trim()
            val setCode = obj.optString("set", obj.optString("setCode", "")).trim()
            val qObjects = collectQuestionObjectsFromJson(obj)
            if (qObjects.isEmpty()) return null
            val questions = mutableListOf<PyqQuestion>()
            for ((i, qObj) in qObjects.withIndex()) {
                val rawQ = qObj.optString(
                    "q",
                    qObj.optString("question", qObj.optString("text", qObj.optString("statement", "")))
                ).trim()
                if (rawQ.isEmpty()) continue
                val num = qObj.optString("num", qObj.optString("no", "${i + 1}")).trim()
                val sol = qObj.optString("sol", qObj.optString("solution", qObj.optString("explanation", ""))).trim()
                val ans = qObj.optString("ans", qObj.optString("answer", "")).trim()
                val marks = qObj.optString("marks", "").trim()
                val rep = qObj.optString("repeated", qObj.optString("rep", "")).trim()
                val formula = qObj.optString("formula", qObj.optString("tip", "")).trim()

                val explicitOpts = mutableListOf<String>()
                val optArr = qObj.optJSONArray("options") ?: qObj.optJSONArray("choices")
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
            for (p in list.take(100)) {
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
            for (n in list.take(100)) {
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
            val canonicalSub = normalizeSubjectKey(parsed.subject, parsed.title)
            val ref = FirebaseDatabase.getInstance().getReference("pyq_papers").push()
            val payload = hashMapOf<String, Any>(
                "subject" to canonicalSub,
                "title" to parsed.title,
                "year" to parsed.year,
                "setCode" to parsed.setCode,
                "createdAtMs" to System.currentTimeMillis(),
                "payloadJson" to cleanJson
            )
            ref.setValue(payload)
                .addOnSuccessListener { onResult(true, "Published '${parsed.title}' (${parsed.questions.size} Qs) under $canonicalSub • ${parsed.year}!") }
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
            val canonicalCat = normalizeCategoryKey(parsed.category, parsed.title)
            val ref = FirebaseDatabase.getInstance().getReference("pyq_important").push()
            val payload = hashMapOf<String, Any>(
                "category" to canonicalCat,
                "title" to parsed.title,
                "createdAtMs" to System.currentTimeMillis(),
                "payloadJson" to cleanJson
            )
            ref.setValue(payload)
                .addOnSuccessListener { onResult(true, "Published '${parsed.title}' under $canonicalCat!") }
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
                "calendar" -> {
                    canvas.drawRoundRect(RectF(4f, 5.5f, 20f, 19.5f), 2.5f, 2.5f, sp)
                    canvas.drawLine(4f, 10f, 20f, 10f, sp)
                    canvas.drawLine(8.5f, 3.5f, 8.5f, 7f, sp)
                    canvas.drawLine(15.5f, 3.5f, 15.5f, 7f, sp)
                }
                "rotate" -> {
                    val arc = RectF(4.8f, 4.8f, 19.2f, 19.2f)
                    canvas.drawArc(arc, -45f, 265f, false, sp)
                    val arrow = Path().apply {
                        moveTo(15.2f, 4.2f)
                        lineTo(19.2f, 5.2f)
                        lineTo(18.2f, 9.2f)
                    }
                    canvas.drawPath(arrow, sp)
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
                "back" -> {
                    val p = Path().apply {
                        moveTo(14.8f, 6.5f)
                        lineTo(8.8f, 12f)
                        lineTo(14.8f, 17.5f)
                    }
                    canvas.drawPath(p, sp)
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

    private fun subjectIconKind(subject: String, titleFallback: String = ""): String {
        return when (normalizeSubjectKey(subject, titleFallback)) {
            "Physics" -> "atom"
            "Chemistry" -> "flask"
            "Maths" -> "pi"
            "Hindi" -> "hindi"
            "English" -> "english"
            else -> "paper"
        }
    }

    private fun subjectAccentHex(subject: String, titleFallback: String = ""): String {
        return when (normalizeSubjectKey(subject, titleFallback)) {
            "Physics" -> "#38BDF8"
            "Chemistry" -> "#34D399"
            "Maths" -> "#60A5FA"
            "Hindi" -> "#FB923C"
            "English" -> "#C084FC"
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

    // ================= BOOK-PAGE HTML + BULLETPROOF DUAL-CDN KATEX + BARE-LATEX AUTO-WRAPPER =================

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
        val escapedJson = safeJsonData.replace("</", "<\\/")
        return """<!DOCTYPE html>
<html lang="hi">
<head>
<meta charset="UTF-8" />
<meta name="viewport" content="width=device-width, initial-scale=1.0, maximum-scale=2.0" />
<link id="katexCss" rel="stylesheet" href="https://cdn.jsdelivr.net/npm/katex@0.16.11/dist/katex.min.css" />
<style>
  :root {
    --bg: #0D1320;
    --ink: #E8EEF7;
    --muted: #8B9BB4;
    --rule: rgba(148, 163, 184, 0.16);
    --accent: #38BDF8;
    --accent-soft: rgba(56, 189, 248, 0.09);
    --sol-bg: rgba(148, 163, 184, 0.055);
    --formula-bg: rgba(56, 189, 248, 0.075);
    --formula-ink: #E0F2FE;
    --ok: #34D399;
    --ok-bg: rgba(52, 211, 153, 0.12);
    --bad: #FB7185;
    --bad-bg: rgba(251, 113, 133, 0.12);
    --tag-bg: rgba(148, 163, 184, 0.12);
    --tag-ink: #CBD5E1;
  }
  body.warm {
    --bg: #FAF7F0;
    --ink: #1C2026;
    --muted: #646E7D;
    --rule: rgba(28, 32, 38, 0.11);
    --accent: #0369A1;
    --accent-soft: rgba(3, 105, 161, 0.07);
    --sol-bg: rgba(15, 23, 42, 0.035);
    --formula-bg: rgba(3, 105, 161, 0.055);
    --formula-ink: #0C4A6E;
    --ok: #047857;
    --ok-bg: rgba(4, 120, 87, 0.09);
    --bad: #BE123C;
    --bad-bg: rgba(190, 18, 60, 0.09);
    --tag-bg: rgba(15, 23, 42, 0.06);
    --tag-ink: #475569;
  }
  * { box-sizing: border-box; -webkit-tap-highlight-color: transparent; }
  html, body {
    margin: 0; padding: 0;
    background: var(--bg);
    color: var(--ink);
    font-family: 'Noto Sans Devanagari', 'Noto Sans', -apple-system, BlinkMacSystemFont, sans-serif;
    font-size: 15.5px;
    line-height: 1.72;
    transition: background-color 160ms ease, color 160ms ease;
  }
  .page {
    max-width: 720px;
    margin: 0 auto;
    padding: 14px 18px 96px 18px;
  }
  @media (orientation: landscape) {
    .page {
      max-width: 980px;
      padding: 12px 32px 76px 32px;
    }
    html, body { font-size: 16px; line-height: 1.76; }
    .mcq-opts { grid-template-columns: 1fr 1fr !important; gap: 6px 16px !important; }
  }
  .masthead {
    text-align: center;
    padding: 4px 4px 13px 4px;
    border-bottom: 1.2px solid var(--rule);
    margin-bottom: 8px;
  }
  .masthead-kicker {
    font-size: 10.5px;
    font-weight: 700;
    letter-spacing: 0.13em;
    text-transform: uppercase;
    color: var(--accent);
    margin-bottom: 4px;
  }
  .masthead-title {
    font-size: 18.5px;
    font-weight: 700;
    line-height: 1.35;
    margin: 0;
  }
  .masthead-meta {
    margin-top: 4px;
    font-size: 12px;
    color: var(--muted);
  }
  .page-hint {
    font-size: 11.5px;
    color: var(--muted);
    text-align: center;
    margin: 7px 0 8px 0;
  }

  /* Continuous clean textbook question items — ZERO heavy boxes! */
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
    overflow-x: auto;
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
    font-size: 9.5px;
    font-weight: 700;
    color: var(--tag-ink);
    background: var(--tag-bg);
    padding: 2px 6px;
    border-radius: 6px;
    letter-spacing: 0.02em;
    white-space: nowrap;
  }
  .q-done {
    width: 21px;
    height: 21px;
    border-radius: 50%;
    border: 1.3px solid var(--rule);
    display: inline-flex;
    align-items: center;
    justify-content: center;
    font-size: 11.5px;
    color: transparent;
    transition: all 140ms ease;
    cursor: pointer;
  }
  .q-done.checked {
    border-color: var(--ok);
    background: var(--ok-bg);
    color: var(--ok);
  }

  /* Distinct MCQ UI: Clean Interactive Options List */
  .mcq-opts {
    margin: 9px 0 2px 26px;
    display: grid;
    grid-template-columns: 1fr;
    gap: 4px;
  }
  .mcq-opts.compact-grid {
    grid-template-columns: 1fr 1fr;
    gap: 6px 12px;
  }
  .mcq-opt {
    display: flex;
    align-items: baseline;
    gap: 8px;
    padding: 7px 10px;
    border-radius: 8px;
    border: 1px solid transparent;
    cursor: pointer;
    transition: background-color 140ms ease, border-color 140ms ease;
    font-size: 14.8px;
  }
  .mcq-opt:active { background: var(--accent-soft); }
  .mcq-opt-key {
    font-weight: 700;
    color: var(--muted);
    font-size: 13px;
    min-width: 22px;
    flex-shrink: 0;
  }
  .mcq-opt-text { flex: 1; min-width: 0; overflow-x: auto; }
  .mcq-opt-mark { font-weight: 700; font-size: 13px; margin-left: 4px; }
  .mcq-opt.is-correct {
    background: var(--ok-bg);
    border-color: rgba(52, 211, 153, 0.35);
  }
  .mcq-opt.is-correct .mcq-opt-key,
  .mcq-opt.is-correct .mcq-opt-mark { color: var(--ok); }
  .mcq-opt.is-wrong {
    background: var(--bad-bg);
    border-color: rgba(251, 113, 133, 0.35);
  }
  .mcq-opt.is-wrong .mcq-opt-key,
  .mcq-opt.is-wrong .mcq-opt-mark { color: var(--bad); }

  /* MCQ Concise Answer Strip */
  .mcq-explain {
    display: none;
    margin: 8px 0 2px 26px;
    padding: 7px 12px;
    border-left: 2.5px solid var(--ok);
    background: var(--ok-bg);
    border-radius: 0 8px 8px 0;
    font-size: 13.8px;
  }
  .mcq-explain.open { display: block; animation: fadeSoft 160ms ease; }
  .mcq-explain-ans { font-weight: 700; color: var(--ok); }

  /* Written / Derivation Solution — Clean Textbook Margin Style (Zero Yellow/Neon Clutter!) */
  .written-sol {
    display: none;
    margin: 10px 0 2px 18px;
    padding: 10px 13px 11px 14px;
    border-left: 2.5px solid var(--accent);
    background: var(--sol-bg);
    border-radius: 0 9px 9px 0;
    font-size: 14.8px;
  }
  .written-sol.open { display: block; animation: fadeSoft 160ms ease; }
  .sol-kicker {
    font-size: 10px;
    font-weight: 700;
    letter-spacing: 0.12em;
    color: var(--accent);
    margin-bottom: 5px;
  }
  .sol-formula {
    margin: 6px 0 9px 0;
    padding: 9px 11px;
    border-radius: 8px;
    background: var(--formula-bg);
    color: var(--formula-ink);
    overflow-x: auto;
    font-size: 14.8px;
    text-align: center;
  }
  .sol-steps { overflow-x: auto; }
  .sol-ans {
    margin-top: 9px;
    padding-top: 7px;
    border-top: 1px dashed var(--rule);
    font-weight: 700;
    color: var(--ok);
    font-size: 14.5px;
    overflow-x: auto;
  }

  /* Important Reference Sheet Points */
  .imp-list {
    margin: 8px 0 0 0;
    padding: 0;
    list-style: none;
  }
  .imp-point {
    padding: 12px 2px;
    border-bottom: 1px solid var(--rule);
    font-size: 15px;
    overflow-x: auto;
  }
  .imp-point:last-child { border-bottom: none; }

  /* KaTeX + Devanagari Crisp Typography */
  .katex { font-size: 1.06em; }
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

function isDeva(ch) {
  const code = ch.charCodeAt(0);
  return code >= 0x0900 && code <= 0x097F;
}

function isAlpha(ch) {
  return (ch >= 'a' && ch <= 'z') || (ch >= 'A' && ch <= 'Z');
}

function isDigit(ch) {
  return ch >= '0' && ch <= '9';
}

function isMathOp(ch) {
  return '+-=*/^_<>()[]|!\'°'.indexOf(ch) >= 0;
}

function consumeBalanced(s, i, openC, closeC) {
  let depth = 0, j = i, n = s.length;
  while (j < n) {
    if (s[j] === '\\' && j + 1 < n) { j += 2; continue; }
    if (s[j] === openC) depth++;
    else if (s[j] === closeC) {
      depth--;
      if (depth === 0) return j + 1;
    }
    j++;
  }
  return j;
}

const SHORT_PROSE_WORDS = new Set(['is','to','of','in','or','on','at','by','as','if','be','do','so','no','an','we','he','it']);
const MATH_WORDS = new Set(['sin','cos','tan','cot','sec','csc','log','lim','det','mod','exp','max','min']);

function peekMathToken(s, j) {
  const n = s.length;
  if (j >= n) return -1;
  const c = s[j];
  if (isDeva(c) || ',;।:?\n'.indexOf(c) >= 0) return -1;
  if (c === '\\' && j + 1 < n && (isAlpha(s[j + 1]) || '{}[]|,;:! '.indexOf(s[j + 1]) >= 0)) {
    let k = j + 1;
    if (isAlpha(s[k])) {
      while (k < n && isAlpha(s[k])) k++;
    } else {
      k++;
    }
    while (k < n) {
      if (s[k] === '{') k = consumeBalanced(s, k, '{', '}');
      else if (s[k] === '[') k = consumeBalanced(s, k, '[', ']');
      else break;
    }
    return k;
  }
  if (c === '{') return consumeBalanced(s, j, '{', '}');
  if (isDigit(c)) {
    let k = j + 1;
    while (k < n && (isDigit(s[k]) || (s[k] === '.' && k + 1 < n && isDigit(s[k + 1])))) k++;
    return k;
  }
  if (isMathOp(c)) return j + 1;
  if (isAlpha(c)) {
    let k = j + 1;
    while (k < n && isAlpha(s[k])) k++;
    const word = s.slice(j, k);
    const low = word.toLowerCase();
    if ((word.length <= 2 && !SHORT_PROSE_WORDS.has(low)) || MATH_WORDS.has(low)) {
      return k;
    }
    return -1;
  }
  return -1;
}

function wrapPlainBareLatex(s) {
  if (s.indexOf('\\') < 0) return s;
  const n = s.length;
  const cmdRe = /\\[a-zA-Z]{2,}/g;
  const spans = [];
  let pos = 0;
  while (pos < n) {
    cmdRe.lastIndex = pos;
    const m = cmdRe.exec(s);
    if (!m) break;
    const start = m.index;
    let b = start;
    while (b > 0) {
      let t = b - 1;
      while (t >= 0 && s[t] === ' ') t--;
      if (t < 0) break;
      const ch = s[t];
      if (isDeva(ch) || ',;।:?\n'.indexOf(ch) >= 0) break;
      if (isDigit(ch) || '+-=([|'.indexOf(ch) >= 0) {
        b = t;
        continue;
      }
      if (isAlpha(ch)) {
        let ws = t;
        while (ws > 0 && isAlpha(s[ws - 1])) ws--;
        const word = s.slice(ws, t + 1);
        if (word.length === 1 && (ws === 0 || ' +-=([,'.indexOf(s[ws - 1]) >= 0)) {
          b = ws;
          continue;
        }
      }
      break;
    }
    while (b < start && s[b] === ' ') b++;

    let e = peekMathToken(s, start);
    if (e <= start) { pos = cmdRe.lastIndex; continue; }
    while (e < n) {
      let sp = e;
      while (sp < n && s[sp] === ' ') sp++;
      const nxtEnd = peekMathToken(s, sp);
      if (nxtEnd > sp) e = nxtEnd;
      else break;
    }
    while (e > b && s[e - 1] === ' ') e--;
    if (spans.length > 0 && b <= spans[spans.length - 1][1]) {
      spans[spans.length - 1][1] = Math.max(spans[spans.length - 1][1], e);
    } else {
      spans.push([b, e]);
    }
    pos = e;
  }
  if (spans.length === 0) return s;
  let out = '', cur = 0;
  for (let i = 0; i < spans.length; i++) {
    const b = spans[i][0], e = spans[i][1];
    out += s.slice(cur, b) + '$' + s.slice(b, e) + '$';
    cur = e;
  }
  out += s.slice(cur);
  return out;
}

const MATH_SPLIT_RE = /(\$\$[\s\S]*?\$\$|\$(?:\\.|[^$\\])+\$|\\\[[\s\S]*?\\\]|\\\([\s\S]*?\\\))/g;

function formatRichText(raw) {
  const str = String(raw || '');
  const parts = str.split(MATH_SPLIT_RE);
  let html = '';
  for (let i = 0; i < parts.length; i++) {
    const seg = parts[i];
    if (!seg) continue;
    if (i % 2 === 1) {
      // Existing math block: NEVER turn \n into <br/> or touch ** inside LaTeX!
      html += escHtml(seg);
    } else {
      // Auto-wrap bare LaTeX (\frac, \hat, \int, \underset, etc.) before escaping!
      const wrapped = wrapPlainBareLatex(seg);
      const subParts = wrapped.split(MATH_SPLIT_RE);
      for (let j = 0; j < subParts.length; j++) {
        const sp = subParts[j];
        if (!sp) continue;
        if (j % 2 === 1) {
          html += escHtml(sp);
        } else {
          let plain = escHtml(sp);
          plain = plain.replace(/\*\*([^*]+)\*\*/g, '<strong>$1</strong>');
          plain = plain.replace(/\n/g, '<br/>');
          html += plain;
        }
      }
    }
  }
  return html;
}

function romanOptLabel(i) {
  return ['(i)', '(ii)', '(iii)', '(iv)', '(v)', '(vi)'][i] || '(' + (i + 1) + ')';
}

let katexRenderedDone = false;
function renderLatexNow() {
  if (typeof renderMathInElement === 'function' && typeof katex !== 'undefined') {
    try {
      renderMathInElement(document.getElementById('app'), {
        delimiters: [
          { left: '$$', right: '$$', display: true },
          { left: '$', right: '$', display: false },
          { left: '\\[', right: '\\]', display: true },
          { left: '\\(', right: '\\)', display: false }
        ],
        throwOnError: false,
        strict: false
      });
      katexRenderedDone = true;
    } catch (e) {}
  }
}

// Resilient Dual-CDN Loader: jsDelivr -> automatic fallback to Cloudflare cdnjs!
function loadScriptSeq(urls, onDone, onFail) {
  let idx = 0;
  function next() {
    if (idx >= urls.length) { onDone(); return; }
    const sc = document.createElement('script');
    sc.src = urls[idx++];
    sc.onload = next;
    sc.onerror = function() { if (onFail) onFail(); };
    document.head.appendChild(sc);
  }
  next();
}

function bootKatexCdn() {
  const primary = [
    'https://cdn.jsdelivr.net/npm/katex@0.16.11/dist/katex.min.js',
    'https://cdn.jsdelivr.net/npm/katex@0.16.11/dist/contrib/mhchem.min.js',
    'https://cdn.jsdelivr.net/npm/katex@0.16.11/dist/contrib/auto-render.min.js'
  ];
  const backup = [
    'https://cdnjs.cloudflare.com/ajax/libs/KaTeX/0.16.9/katex.min.js',
    'https://cdnjs.cloudflare.com/ajax/libs/KaTeX/0.16.9/contrib/mhchem.min.js',
    'https://cdnjs.cloudflare.com/ajax/libs/KaTeX/0.16.9/contrib/auto-render.min.js'
  ];
  loadScriptSeq(primary, function() {
    renderLatexNow();
  }, function() {
    const css = document.getElementById('katexCss');
    if (css) css.href = 'https://cdnjs.cloudflare.com/ajax/libs/KaTeX/0.16.9/katex.min.css';
    loadScriptSeq(backup, function() {
      renderLatexNow();
    }, function() {});
  });
}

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
      ? 'सभी प्रश्नों के हल खुले हैं'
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
    renderLatexNow();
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
  renderLatexNow();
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
bootKatexCdn();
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

        // ---- 1. PYQ TAB (Subject Chips -> Year Folders -> PYQ Papers!) ----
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
        var selectedYearFolder: String? = null // null = show Years list; non-null = inside that Year's PYQs!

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

        // ---- 2. CLEAN BOOK-PAGE WEBVIEW READER (CALM INK CHROME + LANDSCAPE MODE + AUTO-DIM TIMER) ----
        val readerOverlay = FrameLayout(activity).apply {
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
            setBackgroundColor(Color.parseColor("#FF0D1320"))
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

        val topBar = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(12), dp(26), dp(12), dp(9))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }

        var warmBookMode = pyqPrefs(activity).getBoolean("pyq_warm_book_mode", false)
        var currentReaderPaper: PyqPaper? = null
        var isFullSolutionMode = false
        var isLandscapeForced = false

        var timerRunning = false
        var timerSeconds = 0L
        var activeTimerPaperId = ""
        var timerTicker: Runnable? = null
        var timerAutoDimRunnable: Runnable? = null

        lateinit var closeReaderFn: () -> Unit

        val btnBack = FrameLayout(activity).apply {
            layoutParams = LinearLayout.LayoutParams(dp(36), dp(36))
            setOnClickListener { closeReaderFn() }
        }
        val ivBackIcon = ImageView(activity).apply {
            layoutParams = FrameLayout.LayoutParams(dp(18), dp(18), Gravity.CENTER)
        }
        btnBack.addView(ivBackIcon)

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
            setTextColor(Color.parseColor("#8B9BB4"))
            textSize = 10.5f
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
        }
        readerTitleCol.addView(tvReaderTitle)
        readerTitleCol.addView(tvReaderSub)

        // 1-Tap Landscape / Portrait Rotate Button
        val btnRotate = FrameLayout(activity).apply {
            layoutParams = LinearLayout.LayoutParams(dp(33), dp(33)).apply { marginEnd = dp(6) }
        }
        val ivRotateIcon = ImageView(activity).apply {
            layoutParams = FrameLayout.LayoutParams(dp(16), dp(16), Gravity.CENTER)
        }
        btnRotate.addView(ivRotateIcon)

        // Subtle Paper Theme Toggle (Warm Book vs Calm Night Ink)
        val btnThemeToggle = FrameLayout(activity).apply {
            layoutParams = LinearLayout.LayoutParams(dp(33), dp(33)).apply { marginEnd = dp(6) }
        }
        val ivThemeIcon = ImageView(activity).apply {
            layoutParams = FrameLayout.LayoutParams(dp(16), dp(16), Gravity.CENTER)
        }
        btnThemeToggle.addView(ivThemeIcon)

        // Calm Editorial Solutions Toggle Pill (ZERO tacky yellow box!)
        val btnSolMode = TextView(activity).apply {
            text = "Solutions"
            textSize = 11f
            setTypeface(null, Typeface.BOLD)
            gravity = Gravity.CENTER
            includeFontPadding = false
            setPadding(dp(11), dp(7), dp(11), dp(7))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { marginEnd = dp(6) }
        }

        // Crisp Save PDF Icon Button
        val btnPrintPdf = FrameLayout(activity).apply {
            layoutParams = LinearLayout.LayoutParams(dp(33), dp(33))
        }
        val ivPdfIcon = ImageView(activity).apply {
            layoutParams = FrameLayout.LayoutParams(dp(16), dp(16), Gravity.CENTER)
        }
        btnPrintPdf.addView(ivPdfIcon)

        topBar.addView(btnBack)
        topBar.addView(readerTitleCol)
        topBar.addView(btnRotate)
        topBar.addView(btnThemeToggle)
        topBar.addView(btnSolMode)
        topBar.addView(btnPrintPdf)

        val topDivider = View(activity).apply {
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(1))
            setBackgroundColor(Color.parseColor("#1E94A3B8"))
        }

        val readerWebView = WebView(activity).apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                0,
                1f
            )
            setBackgroundColor(Color.parseColor("#FF0D1320"))
            overScrollMode = View.OVER_SCROLL_NEVER
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            settings.cacheMode = WebSettings.LOAD_DEFAULT
            settings.builtInZoomControls = false
            settings.displayZoomControls = false
            settings.textZoom = 100
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                settings.mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
            }
            webViewClient = WebViewClient()
        }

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

        // ---- FLOATING AUTO-DIMMING GHOST TIMER PILL (BOTTOM-LEFT SO IT NEVER OVERLAPS MARKS!) ----
        val timerPill = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = GradientDrawable().apply {
                cornerRadius = dp(18).toFloat()
                setColor(Color.parseColor("#E0111A2C"))
                setStroke(dp(1), Color.parseColor("#4494A3B8"))
            }
            setPadding(dp(10), dp(6), dp(10), dp(6))
            elevation = dp(4).toFloat()
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.BOTTOM or Gravity.START
            ).apply {
                marginStart = dp(14)
                bottomMargin = dp(18)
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
            textSize = 11.5f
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
            setTextColor(Color.parseColor("#7DD3FC"))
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
            btnTimerToggle.setTextColor(Color.parseColor(if (timerRunning) "#7DD3FC" else "#34D399"))
            timerLiveDot.background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.parseColor(if (timerRunning) "#34D399" else "#94A3B8"))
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
                .alpha(0.94f)
                .scaleX(1.0f)
                .scaleY(1.0f)
                .setDuration(150L)
                .setInterpolator(DecelerateInterpolator())
                .start()
            val dimTask = Runnable {
                if (readerOverlay.visibility == View.VISIBLE) dimTimerToGhostMode()
            }
            timerAutoDimRunnable = dimTask
            mainHandler.postDelayed(dimTask, 3400L)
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

        fun adjustTopBarForOrientation() {
            val isLand = activity.resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
            topBar.setPadding(
                dp(if (isLand) 18 else 12),
                dp(if (isLand) 10 else 28),
                dp(if (isLand) 18 else 12),
                dp(if (isLand) 8 else 10)
            )
        }

        fun applyReaderChromeTheme() {
            val bgCol = Color.parseColor(if (warmBookMode) "#FFFAF7F0" else "#FF0D1320")
            val inkCol = Color.parseColor(if (warmBookMode) "#1C2026" else "#E8EEF7")
            val subCol = Color.parseColor(if (warmBookMode) "#646E7D" else "#8B9BB4")
            val iconCircleBg = Color.parseColor(if (warmBookMode) "#121C2026" else "#16E8EEF7")
            val iconCircleStroke = Color.parseColor(if (warmBookMode) "#221C2026" else "#2894A3B8")
            val iconTint = Color.parseColor(if (warmBookMode) "#334155" else "#CBD5E1")
            val divCol = Color.parseColor(if (warmBookMode) "#1C1C2026" else "#2494A3B8")

            readerOverlay.setBackgroundColor(bgCol)
            topBar.setBackgroundColor(bgCol)
            topDivider.setBackgroundColor(divCol)
            readerWebView.setBackgroundColor(bgCol)
            tvReaderTitle.setTextColor(inkCol)
            tvReaderSub.setTextColor(subCol)

            fun styleCircleBtn(box: FrameLayout) {
                box.background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(iconCircleBg)
                    setStroke(dp(1), iconCircleStroke)
                }
            }
            styleCircleBtn(btnBack)
            styleCircleBtn(btnRotate)
            styleCircleBtn(btnThemeToggle)
            styleCircleBtn(btnPrintPdf)

            ivBackIcon.setImageDrawable(PyqGlyphDrawable("back", inkCol, 2.1f))
            ivRotateIcon.setImageDrawable(PyqGlyphDrawable("rotate", iconTint, 1.9f))
            ivThemeIcon.setImageDrawable(PyqGlyphDrawable(if (warmBookMode) "moon" else "sun", iconTint, 1.9f))
            ivPdfIcon.setImageDrawable(PyqGlyphDrawable("download", iconTint, 1.9f))

            // Update ghost timer styling to harmonize gently with Warm Book / Night Ink
            timerPill.background = GradientDrawable().apply {
                cornerRadius = dp(18).toFloat()
                setColor(Color.parseColor(if (warmBookMode) "#E61E293B" else "#E6111A2C"))
                setStroke(dp(1), Color.parseColor("#4494A3B8"))
            }
            adjustTopBarForOrientation()
        }

        fun updateSolModePillUi() {
            // Calm monochrome / ink pill — ZERO ugly yellow box!
            if (isFullSolutionMode) {
                btnSolMode.text = "Hide All"
                btnSolMode.setTextColor(Color.parseColor(if (warmBookMode) "#FFFFFF" else "#0D1320"))
                btnSolMode.background = GradientDrawable().apply {
                    cornerRadius = dp(16).toFloat()
                    setColor(Color.parseColor(if (warmBookMode) "#1E293B" else "#38BDF8"))
                }
            } else {
                btnSolMode.text = "Solutions"
                btnSolMode.setTextColor(Color.parseColor(if (warmBookMode) "#1E293B" else "#E2E8F0"))
                btnSolMode.background = GradientDrawable().apply {
                    cornerRadius = dp(16).toFloat()
                    setColor(Color.parseColor(if (warmBookMode) "#101E293B" else "#1A94A3B8"))
                    setStroke(dp(1), Color.parseColor(if (warmBookMode) "#331E293B" else "#4094A3B8"))
                }
            }
        }

        btnRotate.setOnClickListener {
            val currentlyLand = activity.resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
            if (currentlyLand) {
                isLandscapeForced = false
                activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
            } else {
                isLandscapeForced = true
                activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
            }
            mainHandler.postDelayed({ adjustTopBarForOrientation() }, 180L)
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
            // Restore portrait cleanly when leaving PYQ Book-Page Reader
            isLandscapeForced = false
            activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
            if (readerOverlay.visibility == View.VISIBLE) {
                readerOverlay.animate().alpha(0f).setDuration(140L)
                    .withEndAction {
                        readerOverlay.visibility = View.GONE
                        readerOverlay.alpha = 1f
                    }.start()
            }
        }
        readerOverlay.tag = closeReaderFn

        val insertIdx = rootFrame.indexOfChild(insertReaderBefore).coerceAtLeast(0)
        rootFrame.addView(readerOverlay, insertIdx)

        fun openPaperInBookReader(paper: PyqPaper) {
            currentReaderPaper = paper
            isFullSolutionMode = false
            activeTimerPaperId = paper.id
            timerSeconds = pyqPrefs(activity).getLong("pyq_timer_${paper.id}", 0L)
            updateTimerDotAndLabel()

            // Unlock full auto-rotation + manual landscape inside PYQ Book-Page Reader!
            activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED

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
            activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED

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

        // ---- 3. YEAR -> PYQ FOLDER LIST & IMPORTANT NOTES LIST ----
        lateinit var renderContent: () -> Unit

        // Expose folder back handler on scroll.tag so MainActivity hardware Back exits Year folder cleanly!
        val handleYearFolderBack: () -> Boolean = {
            if (activeSubTab == 0 && selectedYearFolder != null) {
                selectedYearFolder = null
                renderContent()
                true
            } else {
                false
            }
        }
        scroll.tag = handleYearFolderBack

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
                        if (activeSubTab == 0) {
                            selectedSubject = item
                            selectedYearFolder = null
                        } else {
                            selectedCategory = item
                        }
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
                    intArrayOf(Color.parseColor("#38BDF8"), Color.parseColor("#6366F1"))
                ).apply { cornerRadius = dp(13).toFloat() }
            } else null
            tvSubImp.setTextColor(if (!isPyq) Color.WHITE else Color.parseColor("#94A3B8"))
            ivSubImp.setImageDrawable(PyqGlyphDrawable("spark", if (!isPyq) Color.WHITE else Color.parseColor("#94A3B8")))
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

        fun addPaperRow(paper: PyqPaper) {
            val canonicalSub = normalizeSubjectKey(paper.subject, paper.title)
            val accentHex = subjectAccentHex(canonicalSub)
            val accentInt = Color.parseColor(accentHex)
            val iconKind = subjectIconKind(canonicalSub)
            val isNew = (System.currentTimeMillis() - paper.createdAtMs) < (72L * 3600_000L)
            val savedSec = pyqPrefs(activity).getLong("pyq_timer_${paper.id}", 0L)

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

            val kickerRow = LinearLayout(activity).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
            }
            val kickerText = buildString {
                append(canonicalSub.uppercase(Locale.ENGLISH))
                if (paper.setCode.isNotBlank()) append(" • Set ").append(paper.setCode)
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

            col.addView(TextView(activity).apply {
                text = paper.title
                setTextColor(Color.WHITE)
                textSize = 14.5f
                setTypeface(null, Typeface.BOLD)
                maxLines = 2
                ellipsize = TextUtils.TruncateAt.END
                setPadding(0, dp(2), 0, dp(3))
            })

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

        renderContent = {
            contentList.removeAllViews()
            if (activeSubTab == 0) {
                // Canonical Hindi+English subject matching (Fixes empty Physics/Maths/Hindi tabs!)
                val filteredBySub = papersList.filter { p ->
                    selectedSubject == "All" || normalizeSubjectKey(p.subject, p.title).equals(selectedSubject, ignoreCase = true)
                }

                if (filteredBySub.isEmpty()) {
                    selectedYearFolder = null
                    val label = if (selectedSubject == "All") "PYQ Papers Coming Soon" else "$selectedSubject PYQs Coming Soon"
                    contentList.addView(
                        buildComingSoonCard(
                            label,
                            "Previous year papers with LaTeX, Chemistry reactions & 1-tap book solutions will appear here automatically.",
                            "#38BDF8"
                        )
                    )
                } else {
                    val groupedByYear = filteredBySub.groupBy { it.year.ifBlank { "2026" } }
                        .toSortedMap(compareByDescending { it.toIntOrNull() ?: 0 })

                    val activeYear = selectedYearFolder
                    if (activeYear == null || !groupedByYear.containsKey(activeYear)) {
                        selectedYearFolder = null
                        // STEP 1: YEAR CARDS (Year -> tap to view PYQs inside!)
                        for ((yr, yrPapers) in groupedByYear) {
                            val subSummary = yrPapers.map { normalizeSubjectKey(it.subject, it.title) }.distinct().joinToString(" • ")
                            val totalQs = yrPapers.sumOf { it.questions.size }

                            val yearCard = LinearLayout(activity).apply {
                                orientation = LinearLayout.HORIZONTAL
                                gravity = Gravity.CENTER_VERTICAL
                                background = GradientDrawable(
                                    GradientDrawable.Orientation.TL_BR,
                                    intArrayOf(Color.parseColor("#DD0C1F3E"), Color.parseColor("#DD071225"))
                                ).apply {
                                    cornerRadius = dp(18).toFloat()
                                    setStroke(dp(1), Color.parseColor("#5538BDF8"))
                                }
                                setPadding(dp(14), dp(14), dp(14), dp(14))
                                layoutParams = LinearLayout.LayoutParams(
                                    LinearLayout.LayoutParams.MATCH_PARENT,
                                    ViewGroup.LayoutParams.WRAP_CONTENT
                                ).apply { topMargin = dp(9) }
                                setOnClickListener {
                                    selectedYearFolder = yr
                                    renderContent()
                                }
                            }
                            applySpring(yearCard)

                            val calDisc = FrameLayout(activity).apply {
                                layoutParams = LinearLayout.LayoutParams(dp(46), dp(46)).apply { marginEnd = dp(13) }
                                background = GradientDrawable().apply {
                                    cornerRadius = dp(14).toFloat()
                                    setColor(Color.parseColor("#2438BDF8"))
                                    setStroke(dp(1), Color.parseColor("#7738BDF8"))
                                }
                                addView(ImageView(activity).apply {
                                    layoutParams = FrameLayout.LayoutParams(dp(22), dp(22), Gravity.CENTER)
                                    setImageDrawable(PyqGlyphDrawable("calendar", Color.parseColor("#7DD3FC"), 2.0f))
                                })
                            }

                            val col = LinearLayout(activity).apply {
                                orientation = LinearLayout.VERTICAL
                                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp(8) }
                            }
                            col.addView(TextView(activity).apply {
                                text = "Board Exam $yr"
                                setTextColor(Color.WHITE)
                                textSize = 15.5f
                                setTypeface(null, Typeface.BOLD)
                            })
                            col.addView(TextView(activity).apply {
                                text = subSummary
                                setTextColor(Color.parseColor("#7DD3FC"))
                                textSize = 11.5f
                                setTypeface(null, Typeface.BOLD)
                                maxLines = 1
                                ellipsize = TextUtils.TruncateAt.END
                                setPadding(0, dp(2), 0, dp(2))
                            })
                            col.addView(TextView(activity).apply {
                                text = "${yrPapers.size} ${if (yrPapers.size == 1) "Paper" else "Papers"}  •  $totalQs Questions"
                                setTextColor(Color.parseColor("#94A3B8"))
                                textSize = 11f
                            })

                            val arrow = ImageView(activity).apply {
                                layoutParams = LinearLayout.LayoutParams(dp(18), dp(18))
                                setImageDrawable(PyqGlyphDrawable("chevron_right", Color.parseColor("#7DD3FC"), 2.2f))
                            }

                            yearCard.addView(calDisc)
                            yearCard.addView(col)
                            yearCard.addView(arrow)
                            contentList.addView(yearCard)
                        }
                    } else {
                        // STEP 2: INSIDE SELECTED YEAR -> Clean Breadcrumb Bar + PYQ Papers!
                        val yrPapers = groupedByYear[activeYear] ?: emptyList()

                        val crumbBar = LinearLayout(activity).apply {
                            orientation = LinearLayout.HORIZONTAL
                            gravity = Gravity.CENTER_VERTICAL
                            background = GradientDrawable().apply {
                                cornerRadius = dp(14).toFloat()
                                setColor(Color.parseColor("#B8091A34"))
                                setStroke(dp(1), Color.parseColor("#4438BDF8"))
                            }
                            setPadding(dp(10), dp(9), dp(12), dp(9))
                            layoutParams = LinearLayout.LayoutParams(
                                LinearLayout.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.WRAP_CONTENT
                            ).apply { topMargin = dp(4); bottomMargin = dp(4) }
                            setOnClickListener {
                                selectedYearFolder = null
                                renderContent()
                            }
                        }
                        crumbBar.addView(ImageView(activity).apply {
                            layoutParams = LinearLayout.LayoutParams(dp(17), dp(17)).apply { marginEnd = dp(8) }
                            setImageDrawable(PyqGlyphDrawable("back", Color.parseColor("#7DD3FC"), 2.2f))
                        })
                        crumbBar.addView(TextView(activity).apply {
                            text = "All Years  /  $activeYear PYQs"
                            setTextColor(Color.WHITE)
                            textSize = 13f
                            setTypeface(null, Typeface.BOLD)
                            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                        })
                        crumbBar.addView(TextView(activity).apply {
                            text = "${yrPapers.size} Papers"
                            setTextColor(Color.parseColor("#7DD3FC"))
                            textSize = 11f
                            setTypeface(null, Typeface.BOLD)
                        })
                        contentList.addView(crumbBar)

                        for (paper in yrPapers) {
                            addPaperRow(paper)
                        }
                    }
                }
            } else {
                val filtered = importantList.filter { n ->
                    selectedCategory == "All" || normalizeCategoryKey(n.category, n.title).equals(selectedCategory, ignoreCase = true)
                }
                if (filtered.isEmpty()) {
                    val label = if (selectedCategory == "All") "Important Rules & Vidhayein Coming Soon" else "$selectedCategory Coming Soon"
                    contentList.addView(
                        buildComingSoonCard(
                            label,
                            "Hindi Vidhayein, English Grammar Rules, Physics/Chem Formulas & Revision Sheets will appear here.",
                            "#38BDF8"
                        )
                    )
                } else {
                    for (note in filtered) {
                        val canonicalCat = normalizeCategoryKey(note.category, note.title)
                        val accentHex = subjectAccentHex(canonicalCat)
                        val accentInt = Color.parseColor(accentHex)
                        val iconKind = subjectIconKind(canonicalCat)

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
                            text = canonicalCat.uppercase(Locale.ENGLISH)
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
                selectedYearFolder = null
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
            adjustTopBarForOrientation()
            renderChips()
            renderContent()
        }
        return Triple(scroll, readerOverlay, refreshAll)
    }
}
