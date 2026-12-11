package com.darkeio.studypulse

import android.annotation.SuppressLint
import android.app.Activity
import android.content.ContentValues
import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorFilter
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.graphics.pdf.PdfDocument
import android.os.Build
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.TextPaint
import android.text.TextUtils
import android.text.style.StyleSpan
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.animation.DecelerateInterpolator
import android.view.animation.OvershootInterpolator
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
import java.io.File
import java.io.FileOutputStream
import java.util.Locale
import java.util.concurrent.Executors

/**
 * NovaPyqHub v6.3 — Ultra-Clean Board PYQ & Important Rules Engine:
 * - Tab 1: PYQ (Questions Only mode by default + 1-Tap Full Solution mode toggle + per-question Show/Hide + PDF export)
 * - Tab 2: Important (Rules, Hindi Vidhayein, English Grammar Rules, High-Yield Notes)
 * - Auto-Dimming Ghost Floating Study Timer inside Paper Reader (auto-fades while scrolling/idle, tap to wake)
 * - Ready-to-copy AI PDF-to-JSON Prompts for Admin Control Center
 * - Live Firebase Realtime DB sync + Local Offline Cache
 */
object NovaPyqHub {

    data class PyqQuestion(
        val num: String,
        val question: String,
        val solution: String,
        val answer: String = "",
        val marks: String = "",
        val repeated: String = "",
        val formula: String = ""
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

    const val AI_PROMPT_PYQ_PAPER = """Convert the attached exam paper PDF/photos into STRICT valid JSON for the NovaPulse Android app.
RULES:
1. Output ONLY raw valid JSON (no extra intro/outro text).
2. Keep the same language as the paper (Hindi Devanagari or English).
3. Use clean Unicode math symbols (², ³, √, π, θ, Ω, →, ×, ÷, ≤, ≥, Δ, λ, μ, ∞, °) — DO NOT use raw LaTeX like \frac or $.
4. Use **word** for bold headings/terms inside questions or solutions, and \n for step-by-step new lines.
5. Every question MUST include a clear, exam-ready step-by-step solution inside "sol" and crisp final answer in "ans".

EXACT JSON FORMAT:
{
  "subject": "Physics",
  "year": "2026",
  "set": "346(FY)",
  "title": "UP Board Physics Paper 2026",
  "questions": [
    {
      "num": "1(a)",
      "marks": "2 Marks",
      "repeated": "3x Imp",
      "q": "Full question text here...",
      "formula": "Key formula or rule used (optional)",
      "sol": "Step 1: Given values...\nStep 2: Formula calculation...\nStep 3: Final simplification...",
      "ans": "Final crisp answer with unit"
    }
  ]
}"""

    const val AI_PROMPT_IMPORTANT_NOTES = """Convert the attached notes/rules/Hindi Vidhayein PDF or photo into STRICT valid JSON for the NovaPulse Important tab.
RULES:
1. Output ONLY raw valid JSON (no extra intro/outro text).
2. Choose "category" from: "Hindi Vidhayein", "English Rules", "Physics", "Chemistry", "Maths", or "General".
3. Use **word** to bold key terms, author names, or rule names inside each point.
4. Keep every point crisp, exam-oriented, and easy to revise.

EXACT JSON FORMAT:
{
  "category": "Hindi Vidhayein",
  "title": "हिंदी गद्य की प्रमुख विधाएँ एवं रचनाएँ",
  "subtitle": "UP Board Class 12 High-Yield Revision",
  "points": [
    "**उपन्यास:** गोदान — मुंशी प्रेमचंद",
    "**निबंध:** अशोक के फूल — हजारी प्रसाद द्विवेदी",
    "**जीवनी:** कलम का सिपाही — अमृत राय"
  ]
}"""

    private val mainHandler = Handler(Looper.getMainLooper())
    private val pdfExecutor = Executors.newSingleThreadExecutor()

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
     * Automatically strips Markdown ```json ... ``` wrappers or leading chatter if an AI added them
     */
    private fun extractCleanJsonObject(raw: String): String {
        val trimmed = raw.trim()
        val fenced = Regex("""```(?:json|JSON)?\s*([\s\S]*?)\s*```""").find(trimmed)
        val candidate = fenced?.groupValues?.getOrNull(1)?.trim() ?: trimmed
        val firstBrace = candidate.indexOf('{')
        val lastBrace = candidate.lastIndexOf('}')
        return if (firstBrace >= 0 && lastBrace > firstBrace) {
            candidate.substring(firstBrace, lastBrace + 1).trim()
        } else {
            candidate
        }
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
                val qText = qObj.optString("q", qObj.optString("question", "")).trim()
                if (qText.isEmpty()) continue
                val num = qObj.optString("num", qObj.optString("no", "${i + 1}")).trim()
                val sol = qObj.optString("sol", qObj.optString("solution", "Solution coming soon.")).trim()
                val ans = qObj.optString("ans", qObj.optString("answer", "")).trim()
                val marks = qObj.optString("marks", "").trim()
                val rep = qObj.optString("repeated", qObj.optString("rep", "")).trim()
                val formula = qObj.optString("formula", qObj.optString("tip", "")).trim()
                questions.add(PyqQuestion(num, qText, sol, ans, marks, rep, formula))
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
                    qArr.put(JSONObject().apply {
                        put("num", q.num)
                        put("q", q.question)
                        put("sol", q.solution)
                        put("ans", q.answer)
                        put("marks", q.marks)
                        put("repeated", q.repeated)
                        put("formula", q.formula)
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
            onResult(false, "Invalid PYQ JSON code. Copy the AI Prompt above and ask any AI to generate valid JSON.")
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

    // ================= ON-DEVICE PDF GENERATOR (ZERO SERVER STORAGE!) =================

    fun exportPaperToDevicePdf(context: Context, paper: PyqPaper, onDone: (Boolean, String) -> Unit) {
        val appCtx = context.applicationContext
        pdfExecutor.execute {
            val doc = PdfDocument()
            try {
                val pageW = 595
                val pageH = 842
                val marginX = 42f
                val maxW = pageW - (marginX * 2f)

                val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                    this.color = Color.parseColor("#0F172A")
                    this.textSize = 16f
                    this.typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                }
                val subPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                    this.color = Color.parseColor("#475569")
                    this.textSize = 10.5f
                }
                val qPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                    this.color = Color.parseColor("#0F172A")
                    this.textSize = 11.5f
                    this.typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                }
                val formulaPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                    this.color = Color.parseColor("#7C3AED")
                    this.textSize = 10.5f
                    this.typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                }
                val solPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                    this.color = Color.parseColor("#1E293B")
                    this.textSize = 10.5f
                }
                val ansPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                    this.color = Color.parseColor("#0369A1")
                    this.textSize = 10.5f
                    this.typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                }
                val dividerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    this.color = Color.parseColor("#CBD5E1")
                    this.strokeWidth = 0.8f
                }

                var pageNum = 1
                var page = doc.startPage(PdfDocument.PageInfo.Builder(pageW, pageH, pageNum).create())
                var canvas = page.canvas
                var y = 46f

                fun ensureSpace(needed: Float) {
                    if (y + needed > pageH - 46f) {
                        doc.finishPage(page)
                        pageNum++
                        page = doc.startPage(PdfDocument.PageInfo.Builder(pageW, pageH, pageNum).create())
                        canvas = page.canvas
                        y = 46f
                    }
                }

                fun drawWrapped(text: String, paint: TextPaint, lineH: Float) {
                    val clean = text.replace("**", "")
                    for (para in clean.split("\n")) {
                        val words = para.trim().split(Regex("\\s+"))
                        if (words.isEmpty() || (words.size == 1 && words[0].isEmpty())) {
                            y += lineH * 0.5f
                            continue
                        }
                        val line = StringBuilder()
                        for (w in words) {
                            val trial = if (line.isEmpty()) w else "$line $w"
                            if (paint.measureText(trial) <= maxW) {
                                if (line.isNotEmpty()) line.append(" ")
                                line.append(w)
                            } else {
                                ensureSpace(lineH)
                                canvas.drawText(line.toString(), marginX, y, paint)
                                y += lineH
                                line.clear()
                                line.append(w)
                            }
                        }
                        if (line.isNotEmpty()) {
                            ensureSpace(lineH)
                            canvas.drawText(line.toString(), marginX, y, paint)
                            y += lineH
                        }
                    }
                }

                canvas.drawText(paper.title, marginX, y, titlePaint)
                y += 18f
                val meta = "${paper.subject} • ${paper.year}" +
                    (if (paper.setCode.isNotBlank()) " • Set ${paper.setCode}" else "") +
                    "  |  NovaPulse PYQ"
                canvas.drawText(meta, marginX, y, subPaint)
                y += 12f
                canvas.drawLine(marginX, y, pageW - marginX, y, dividerPaint)
                y += 18f

                for (q in paper.questions) {
                    ensureSpace(56f)
                    val mTag = if (q.marks.isNotBlank()) " [${q.marks}]" else ""
                    drawWrapped("Q${q.num}. ${q.question}$mTag", qPaint, 16f)
                    y += 3f
                    if (q.formula.isNotBlank()) {
                        drawWrapped("Formula / Key Rule: ${q.formula}", formulaPaint, 14.5f)
                        y += 2f
                    }
                    drawWrapped("Solution: ${q.solution}", solPaint, 14.5f)
                    if (q.answer.isNotBlank()) {
                        drawWrapped("Final Answer: ${q.answer}", ansPaint, 15f)
                    }
                    y += 8f
                    canvas.drawLine(marginX, y, pageW - marginX, y, dividerPaint)
                    y += 14f
                }

                doc.finishPage(page)

                val safeName = "${paper.subject}_${paper.year}_${paper.title}"
                    .replace(Regex("[^a-zA-Z0-9_-]"), "_")
                    .take(46) + ".pdf"

                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    val values = ContentValues().apply {
                        put(MediaStore.Downloads.DISPLAY_NAME, safeName)
                        put(MediaStore.Downloads.MIME_TYPE, "application/pdf")
                        put(MediaStore.Downloads.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/NovaPulse_PYQ")
                        put(MediaStore.Downloads.IS_PENDING, 1)
                    }
                    val uri = appCtx.contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                        ?: throw Exception("Could not create PDF file")
                    appCtx.contentResolver.openOutputStream(uri)?.use { out -> doc.writeTo(out) }
                    appCtx.contentResolver.update(uri, ContentValues().apply { put(MediaStore.Downloads.IS_PENDING, 0) }, null, null)
                } else {
                    @Suppress("DEPRECATION")
                    val dir = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), "NovaPulse_PYQ")
                    if (!dir.exists()) dir.mkdirs()
                    FileOutputStream(File(dir, safeName)).use { out -> doc.writeTo(out) }
                }

                mainHandler.post { onDone(true, "Saved to Downloads/NovaPulse_PYQ/$safeName") }
            } catch (t: Throwable) {
                mainHandler.post { onDone(false, "PDF save failed: ${t.message}") }
            } finally {
                try { doc.close() } catch (_: Throwable) {}
            }
        }
    }

    // ================= VECTOR ICONS & RICH FORMATTING =================

    private class PyqGlyphDrawable(
        private val kind: String,
        private val tintColor: Int,
        private val stroke24: Float = 2.1f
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

        override fun draw(canvas: Canvas) {
            val b = bounds
            if (b.width() <= 0 || b.height() <= 0) return
            val side = minOf(b.width(), b.height()).toFloat()
            val sc = side / 24f
            canvas.save()
            canvas.translate(b.left + (b.width() - side) / 2f, b.top + (b.height() - side) / 2f)
            canvas.scale(sc, sc)
            when (kind) {
                "book" -> {
                    val p = Path().apply {
                        moveTo(4f, 5.5f)
                        cubicTo(7f, 4f, 10f, 4.5f, 12f, 6.2f)
                        cubicTo(14f, 4.5f, 17f, 4f, 20f, 5.5f)
                        lineTo(20f, 18.5f)
                        cubicTo(17f, 17f, 14f, 17.5f, 12f, 19.2f)
                        cubicTo(10f, 17.5f, 7f, 17f, 4f, 18.5f)
                        close()
                    }
                    canvas.drawPath(p, sp)
                    canvas.drawLine(12f, 6.2f, 12f, 19.2f, sp)
                }
                "spark" -> {
                    val p = Path().apply {
                        moveTo(12f, 2.5f)
                        lineTo(14.3f, 9.7f)
                        lineTo(21.5f, 12f)
                        lineTo(14.3f, 14.3f)
                        lineTo(12f, 21.5f)
                        lineTo(9.7f, 14.3f)
                        lineTo(2.5f, 12f)
                        lineTo(9.7f, 9.7f)
                        close()
                    }
                    canvas.drawPath(p, fp)
                }
                "eye" -> {
                    val p = Path().apply {
                        moveTo(2.5f, 12f)
                        cubicTo(6f, 6.2f, 18f, 6.2f, 21.5f, 12f)
                        cubicTo(18f, 17.8f, 6f, 17.8f, 2.5f, 12f)
                        close()
                    }
                    canvas.drawPath(p, sp)
                    canvas.drawCircle(12f, 12f, 2.6f, fp)
                }
                "clock" -> {
                    canvas.drawCircle(12f, 12f, 8.2f, sp)
                    canvas.drawLine(12f, 7.5f, 12f, 12f, sp)
                    canvas.drawLine(12f, 12f, 15.2f, 14f, sp)
                }
                "check" -> {
                    val p = Path().apply {
                        moveTo(5.5f, 12.5f)
                        lineTo(10f, 17f)
                        lineTo(18.5f, 7.5f)
                    }
                    canvas.drawPath(p, sp)
                }
                "download" -> {
                    canvas.drawLine(12f, 4f, 12f, 15f, sp)
                    val a = Path().apply {
                        moveTo(8f, 11.5f)
                        lineTo(12f, 15.5f)
                        lineTo(16f, 11.5f)
                    }
                    canvas.drawPath(a, sp)
                    val t = Path().apply {
                        moveTo(5f, 17.5f)
                        lineTo(5f, 19.5f)
                        lineTo(19f, 19.5f)
                        lineTo(19f, 17.5f)
                    }
                    canvas.drawPath(t, sp)
                }
                "chevron_right" -> {
                    val p = Path().apply {
                        moveTo(9f, 6f)
                        lineTo(15.5f, 12f)
                        lineTo(9f, 18f)
                    }
                    canvas.drawPath(p, sp)
                }
                "chevron_down" -> {
                    val p = Path().apply {
                        moveTo(6.5f, 9.5f)
                        lineTo(12f, 15f)
                        lineTo(17.5f, 9.5f)
                    }
                    canvas.drawPath(p, sp)
                }
            }
            canvas.restore()
        }

        override fun setAlpha(alpha: Int) {
            sp.alpha = alpha
            fp.alpha = alpha
        }

        override fun setColorFilter(cf: ColorFilter?) {
            sp.colorFilter = cf
            fp.colorFilter = cf
        }

        @Suppress("OVERRIDE_DEPRECATION")
        override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
    }

    private fun formatBoldSpans(input: String): CharSequence {
        val ssb = SpannableStringBuilder()
        val rx = Regex("""\*\*(.+?)\*\*""")
        var cur = 0
        for (m in rx.findAll(input)) {
            if (m.range.first > cur) ssb.append(input.substring(cur, m.range.first))
            val inner = m.groupValues[1]
            val st = ssb.length
            ssb.append(inner)
            ssb.setSpan(StyleSpan(Typeface.BOLD), st, ssb.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            cur = m.range.last + 1
        }
        if (cur < input.length) ssb.append(input.substring(cur))
        return ssb
    }

    private fun formatTimerHms(totalSec: Long): String {
        val s = totalSec.coerceAtLeast(0L)
        val h = s / 3600L
        val m = (s % 3600L) / 60L
        val sec = s % 60L
        return if (h > 0L) String.format(Locale.ENGLISH, "%d:%02d:%02d", h, m, sec)
        else String.format(Locale.ENGLISH, "%02d:%02d", m, sec)
    }

    private fun subjectAccentHex(subject: String): String {
        return when (subject.lowercase(Locale.ENGLISH)) {
            "physics" -> "#38BDF8"
            "chemistry" -> "#22C55E"
            "maths", "mathematics" -> "#FBBF24"
            "hindi", "hindi vidhayein" -> "#F97316"
            "english", "english rules" -> "#C084FC"
            else -> "#7DD3FC"
        }
    }

    // ================= MAIN PYQ + IMPORTANT TAB UI & PAPER READER OVERLAY =================

    @SuppressLint("ClickableViewAccessibility")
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
                        v.animate().scaleX(0.96f).scaleY(0.96f).alpha(0.92f).setDuration(80L)
                            .setInterpolator(DecelerateInterpolator()).start()
                    }
                    MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                        v.animate().scaleX(1f).scaleY(1f).alpha(1f).setDuration(155L)
                            .setInterpolator(OvershootInterpolator(2.0f)).start()
                    }
                }
                false
            }
        }

        // ---- 1. TAB SCROLL CONTAINER ----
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

        // Clean Glass Segmented Switcher: [ PYQ Bank ]  |  [ Important ]
        var activeSubTab = 0 // 0 = PYQ, 1 = Important
        var selectedSubject = "All"
        var selectedCategory = "All"

        val switcherRow = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            background = GradientDrawable().apply {
                cornerRadius = dp(18).toFloat()
                setColor(Color.parseColor("#CC071428"))
                setStroke(dp(1), Color.parseColor("#5538BDF8"))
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
            setPadding(dp(10), dp(10), dp(10), dp(10))
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        val ivSubPyq = ImageView(activity).apply {
            layoutParams = LinearLayout.LayoutParams(dp(15), dp(15)).apply { marginEnd = dp(7) }
        }
        val tvSubPyq = TextView(activity).apply {
            text = "PYQ Bank"
            textSize = 12.5f
            setTypeface(null, Typeface.BOLD)
        }
        btnSubPyq.addView(ivSubPyq)
        btnSubPyq.addView(tvSubPyq)

        val btnSubImp = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setPadding(dp(10), dp(10), dp(10), dp(10))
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

        // ---- 2. FULL-SCREEN PYQ PAPER READER + FULL SOLUTION MODE + AUTO-DIM FLOATING TIMER ----
        val readerOverlay = FrameLayout(activity).apply {
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
            setBackgroundColor(Color.parseColor("#FF030917"))
            visibility = View.GONE
            isClickable = true
            isFocusable = true
        }
        val readerScroll = ScrollView(activity).apply {
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
            isVerticalScrollBarEnabled = false
            overScrollMode = View.OVER_SCROLL_NEVER
        }
        val readerInner = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
            setPadding(dp(14), dp(24), dp(14), dp(88))
        }
        readerScroll.addView(readerInner)
        readerOverlay.addView(readerScroll)

        // ---- AUTO-DIMMING / GHOST-FADING FLOATING STUDY TIMER PILL ----
        var timerRunning = false
        var timerSeconds = 0L
        var activeTimerPaperId = ""
        var timerTicker: Runnable? = null
        var timerAutoDimRunnable: Runnable? = null

        val timerPill = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT,
                intArrayOf(Color.parseColor("#EE0A1F40"), Color.parseColor("#EE050D1E"))
            ).apply {
                cornerRadius = dp(22).toFloat()
                setStroke(dp(1), Color.parseColor("#AA38BDF8"))
            }
            setPadding(dp(11), dp(7), dp(11), dp(7))
            elevation = dp(8).toFloat()
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.BOTTOM or Gravity.END
            ).apply {
                marginEnd = dp(16)
                bottomMargin = dp(22)
            }
        }
        val timerLiveDot = View(activity).apply {
            layoutParams = LinearLayout.LayoutParams(dp(7), dp(7)).apply { marginEnd = dp(7) }
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.parseColor("#4ADE80"))
            }
        }
        val tvTimerDigits = TextView(activity).apply {
            text = "00:00"
            setTextColor(Color.WHITE)
            textSize = 12.5f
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
            background = GradientDrawable().apply {
                cornerRadius = dp(10).toFloat()
                setColor(Color.parseColor("#2E3B2809"))
                setStroke(dp(1), Color.parseColor("#66FBBF24"))
            }
            setPadding(dp(8), dp(4), dp(8), dp(4))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { marginEnd = dp(6) }
        }
        val btnTimerReset = TextView(activity).apply {
            text = "Reset"
            setTextColor(Color.parseColor("#FCA5A5"))
            textSize = 10.5f
            setTypeface(null, Typeface.BOLD)
            background = GradientDrawable().apply {
                cornerRadius = dp(10).toFloat()
                setColor(Color.parseColor("#2E3B1219"))
                setStroke(dp(1), Color.parseColor("#66F87171"))
            }
            setPadding(dp(8), dp(4), dp(8), dp(4))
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
            btnTimerToggle.setTextColor(Color.parseColor(if (timerRunning) "#FDE047" else "#4ADE80"))
            timerLiveDot.background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.parseColor(if (timerRunning) "#4ADE80" else "#FBBF24"))
            }
        }

        fun dimTimerToGhostMode() {
            timerControlsRow.visibility = View.GONE
            timerPill.animate()
                .alpha(0.24f)
                .scaleX(0.90f)
                .scaleY(0.90f)
                .setDuration(260L)
                .setInterpolator(DecelerateInterpolator())
                .start()
        }

        fun wakeTimerAndScheduleAutoDim() {
            timerAutoDimRunnable?.let { mainHandler.removeCallbacks(it) }
            timerControlsRow.visibility = View.VISIBLE
            timerPill.animate()
                .alpha(0.96f)
                .scaleX(1.0f)
                .scaleY(1.0f)
                .setDuration(170L)
                .setInterpolator(DecelerateInterpolator())
                .start()
            val dimTask = Runnable {
                if (readerOverlay.visibility == View.VISIBLE) {
                    dimTimerToGhostMode()
                }
            }
            timerAutoDimRunnable = dimTask
            mainHandler.postDelayed(dimTask, 3800L)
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
            if (timerControlsRow.visibility != View.VISIBLE) {
                wakeTimerAndScheduleAutoDim()
            } else {
                dimTimerToGhostMode()
            }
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
            Toast.makeText(activity, "Paper timer reset", Toast.LENGTH_SHORT).show()
        }

        // Auto-dim immediately when the student scrolls so timer stays ultra-light & never disturbs reading!
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            readerScroll.setOnScrollChangeListener { _, _, _, _, _ ->
                if (timerControlsRow.visibility == View.VISIBLE) {
                    timerAutoDimRunnable?.let { mainHandler.removeCallbacks(it) }
                    dimTimerToGhostMode()
                }
            }
        }

        val insertIdx = rootFrame.indexOfChild(insertReaderBefore).coerceAtLeast(0)
        rootFrame.addView(readerOverlay, insertIdx)

        fun closePaperReader() {
            stopTimerTicker()
            if (readerOverlay.visibility != View.VISIBLE) return
            readerOverlay.animate().alpha(0f).translationY(dp(18).toFloat()).setDuration(155L)
                .withEndAction {
                    readerOverlay.visibility = View.GONE
                    readerOverlay.translationY = 0f
                }.start()
        }

        fun openPaperReader(paper: PyqPaper) {
            readerInner.removeAllViews()
            val accentHex = subjectAccentHex(paper.subject)
            val accentInt = Color.parseColor(accentHex)

            val doneKey = "done_qs_${paper.id}"
            val doneSet = (pyqPrefs(activity).getStringSet(doneKey, emptySet()) ?: emptySet()).toMutableSet()

            // Restore & start per-paper live study timer
            activeTimerPaperId = paper.id
            timerSeconds = pyqPrefs(activity).getLong("pyq_timer_${paper.id}", 0L)
            updateTimerDotAndLabel()

            // Top Reader Bar: [Back] [Paper Title + Meta] [PDF]
            val topBar = LinearLayout(activity).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            }
            val btnBack = makeBackBtn { closePaperReader() }
            val titleCol = LinearLayout(activity).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                    marginStart = dp(10); marginEnd = dp(8)
                }
            }
            titleCol.addView(TextView(activity).apply {
                text = paper.title
                setTextColor(Color.WHITE)
                textSize = 15.5f
                setTypeface(null, Typeface.BOLD)
                maxLines = 1
                ellipsize = TextUtils.TruncateAt.END
            })
            val subLine = "${paper.subject} • ${paper.year}" +
                (if (paper.setCode.isNotBlank()) " • Set ${paper.setCode}" else "") +
                " • ${paper.questions.size} Questions"
            titleCol.addView(TextView(activity).apply {
                text = subLine
                setTextColor(accentInt)
                textSize = 10.5f
                setTypeface(null, Typeface.BOLD)
            })

            val btnPdf = LinearLayout(activity).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER
                background = GradientDrawable().apply {
                    cornerRadius = dp(14).toFloat()
                    setColor(Color.parseColor("#2638BDF8"))
                    setStroke(dp(1), Color.parseColor("#8838BDF8"))
                }
                setPadding(dp(10), dp(7), dp(11), dp(7))
                setOnClickListener {
                    Toast.makeText(activity, "Generating Solved PDF...", Toast.LENGTH_SHORT).show()
                    exportPaperToDevicePdf(activity, paper) { _, msg ->
                        Toast.makeText(activity, msg, Toast.LENGTH_LONG).show()
                    }
                }
            }
            btnPdf.addView(ImageView(activity).apply {
                layoutParams = LinearLayout.LayoutParams(dp(14), dp(14)).apply { marginEnd = dp(5) }
                setImageDrawable(PyqGlyphDrawable("download", Color.parseColor("#7DD3FC")))
            })
            btnPdf.addView(TextView(activity).apply {
                text = "PDF"
                setTextColor(Color.parseColor("#7DD3FC"))
                textSize = 11f
                setTypeface(null, Typeface.BOLD)
            })
            applySpring(btnPdf)

            topBar.addView(btnBack)
            topBar.addView(titleCol)
            topBar.addView(btnPdf)
            readerInner.addView(topBar)

            // ---- BRAND-NEW MODE BAR: [ Questions Only ]  |  [ Full Solution ] ----
            var isFullSolutionMode = false
            val solutionRowControls = mutableListOf<Triple<LinearLayout, TextView, ImageView>>()

            val modeBar = LinearLayout(activity).apply {
                orientation = LinearLayout.HORIZONTAL
                background = GradientDrawable().apply {
                    cornerRadius = dp(16).toFloat()
                    setColor(Color.parseColor("#CC071428"))
                    setStroke(dp(1), Color.parseColor("#5538BDF8"))
                }
                setPadding(dp(4), dp(4), dp(4), dp(4))
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { topMargin = dp(12) }
            }
            val btnModeQOnly = TextView(activity).apply {
                text = "Questions Only"
                textSize = 11.5f
                setTypeface(null, Typeface.BOLD)
                gravity = Gravity.CENTER
                setPadding(dp(10), dp(9), dp(10), dp(9))
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            }
            val btnModeFullSol = TextView(activity).apply {
                text = "Full Solution"
                textSize = 11.5f
                setTypeface(null, Typeface.BOLD)
                gravity = Gravity.CENTER
                setPadding(dp(10), dp(9), dp(10), dp(9))
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            }
            modeBar.addView(btnModeQOnly)
            modeBar.addView(btnModeFullSol)
            readerInner.addView(modeBar)

            val tvProg = TextView(activity).apply {
                text = "Solved ${doneSet.size} / ${paper.questions.size} • Practice Mode"
                setTextColor(Color.parseColor("#94A3B8"))
                textSize = 11f
                setPadding(dp(4), dp(9), dp(4), dp(4))
            }
            readerInner.addView(tvProg)

            fun applyReaderMode(fullSol: Boolean) {
                isFullSolutionMode = fullSol
                btnModeQOnly.background = if (!fullSol) {
                    GradientDrawable(
                        GradientDrawable.Orientation.LEFT_RIGHT,
                        intArrayOf(Color.parseColor("#38BDF8"), Color.parseColor("#0284C7"))
                    ).apply { cornerRadius = dp(12).toFloat() }
                } else null
                btnModeQOnly.setTextColor(if (!fullSol) Color.WHITE else Color.parseColor("#94A3B8"))

                btnModeFullSol.background = if (fullSol) {
                    GradientDrawable(
                        GradientDrawable.Orientation.LEFT_RIGHT,
                        intArrayOf(Color.parseColor("#FDE047"), Color.parseColor("#F59E0B"))
                    ).apply { cornerRadius = dp(12).toFloat() }
                } else null
                btnModeFullSol.setTextColor(if (fullSol) Color.parseColor("#030917") else Color.parseColor("#FDE047"))

                tvProg.text = if (fullSol) {
                    "Full Solved Paper • ${paper.questions.size} Solutions Expanded"
                } else {
                    "Solved ${doneSet.size} / ${paper.questions.size} • Tap 'Show Solution' when needed"
                }

                for ((solBox, tvSolLbl, ivEye) in solutionRowControls) {
                    if (fullSol) {
                        solBox.visibility = View.VISIBLE
                        solBox.alpha = 1f
                        tvSolLbl.text = "Hide Solution"
                        tvSolLbl.setTextColor(Color.parseColor("#FDE047"))
                        ivEye.setImageDrawable(PyqGlyphDrawable("eye", Color.parseColor("#FDE047")))
                    } else {
                        solBox.visibility = View.GONE
                        tvSolLbl.text = "Show Solution"
                        tvSolLbl.setTextColor(Color.parseColor("#7DD3FC"))
                        ivEye.setImageDrawable(PyqGlyphDrawable("eye", Color.parseColor("#7DD3FC")))
                    }
                }
            }

            btnModeQOnly.setOnClickListener { applyReaderMode(false) }
            btnModeFullSol.setOnClickListener { applyReaderMode(true) }

            // Render Questions with 1-Tap Expandable Solution Cards (Clean by default, expandable individually OR all at once!)
            for ((idx, q) in paper.questions.withIndex()) {
                val qKey = "${idx}_${q.num}"
                var isDone = doneSet.contains(qKey)

                val qCard = LinearLayout(activity).apply {
                    orientation = LinearLayout.VERTICAL
                    background = GradientDrawable(
                        GradientDrawable.Orientation.TL_BR,
                        intArrayOf(Color.parseColor("#DD0B1E3D"), Color.parseColor("#DD050E20"))
                    ).apply {
                        cornerRadius = dp(18).toFloat()
                        setStroke(dp(1), Color.parseColor(if (isDone) "#8822C55E" else "#4438BDF8"))
                    }
                    setPadding(dp(14), dp(13), dp(14), dp(13))
                    layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT
                    ).apply { topMargin = dp(10) }
                }

                val metaRow = LinearLayout(activity).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                }
                metaRow.addView(TextView(activity).apply {
                    text = "Q${q.num}"
                    setTextColor(Color.parseColor("#030917"))
                    textSize = 10.5f
                    setTypeface(null, Typeface.BOLD)
                    background = GradientDrawable().apply {
                        cornerRadius = dp(8).toFloat()
                        setColor(accentInt)
                    }
                    setPadding(dp(8), dp(3), dp(8), dp(3))
                    layoutParams = LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT
                    ).apply { marginEnd = dp(6) }
                })
                if (q.marks.isNotBlank()) {
                    metaRow.addView(TextView(activity).apply {
                        text = q.marks
                        setTextColor(Color.parseColor("#CBD5E1"))
                        textSize = 10f
                        setTypeface(null, Typeface.BOLD)
                        background = GradientDrawable().apply {
                            cornerRadius = dp(8).toFloat()
                            setColor(Color.parseColor("#2694A3B8"))
                        }
                        setPadding(dp(7), dp(3), dp(7), dp(3))
                        layoutParams = LinearLayout.LayoutParams(
                            ViewGroup.LayoutParams.WRAP_CONTENT,
                            ViewGroup.LayoutParams.WRAP_CONTENT
                        ).apply { marginEnd = dp(6) }
                    })
                }
                if (q.repeated.isNotBlank()) {
                    metaRow.addView(TextView(activity).apply {
                        text = q.repeated
                        setTextColor(Color.parseColor("#FDE047"))
                        textSize = 10f
                        setTypeface(null, Typeface.BOLD)
                        background = GradientDrawable().apply {
                            cornerRadius = dp(8).toFloat()
                            setColor(Color.parseColor("#2E3B2809"))
                            setStroke(dp(1), Color.parseColor("#66FBBF24"))
                        }
                        setPadding(dp(7), dp(3), dp(7), dp(3))
                    })
                }
                metaRow.addView(View(activity).apply {
                    layoutParams = LinearLayout.LayoutParams(0, dp(1), 1f)
                })

                val btnDone = FrameLayout(activity).apply {
                    layoutParams = LinearLayout.LayoutParams(dp(28), dp(28))
                    background = GradientDrawable().apply {
                        shape = GradientDrawable.OVAL
                        setColor(Color.parseColor(if (isDone) "#3322C55E" else "#2264748B"))
                        setStroke(dp(1), Color.parseColor(if (isDone) "#4ADE80" else "#4494A3B8"))
                    }
                }
                val ivDone = ImageView(activity).apply {
                    layoutParams = FrameLayout.LayoutParams(dp(15), dp(15), Gravity.CENTER)
                    setImageDrawable(PyqGlyphDrawable("check", Color.parseColor(if (isDone) "#4ADE80" else "#64748B"), 2.4f))
                }
                btnDone.addView(ivDone)
                btnDone.setOnClickListener {
                    isDone = !isDone
                    if (isDone) doneSet.add(qKey) else doneSet.remove(qKey)
                    pyqPrefs(activity).edit().putStringSet(doneKey, doneSet).apply()
                    if (!isFullSolutionMode) {
                        tvProg.text = "Solved ${doneSet.size} / ${paper.questions.size} • Tap 'Show Solution' when needed"
                    }
                    btnDone.background = GradientDrawable().apply {
                        shape = GradientDrawable.OVAL
                        setColor(Color.parseColor(if (isDone) "#3322C55E" else "#2264748B"))
                        setStroke(dp(1), Color.parseColor(if (isDone) "#4ADE80" else "#4494A3B8"))
                    }
                    ivDone.setImageDrawable(PyqGlyphDrawable("check", Color.parseColor(if (isDone) "#4ADE80" else "#64748B"), 2.4f))
                    qCard.background = GradientDrawable(
                        GradientDrawable.Orientation.TL_BR,
                        intArrayOf(Color.parseColor("#DD0B1E3D"), Color.parseColor("#DD050E20"))
                    ).apply {
                        cornerRadius = dp(18).toFloat()
                        setStroke(dp(1), Color.parseColor(if (isDone) "#8822C55E" else "#4438BDF8"))
                    }
                }
                metaRow.addView(btnDone)
                qCard.addView(metaRow)

                qCard.addView(TextView(activity).apply {
                    text = formatBoldSpans(q.question)
                    setTextColor(Color.WHITE)
                    textSize = 14.2f
                    setLineSpacing(dp(3).toFloat(), 1.12f)
                    setPadding(0, dp(10), 0, dp(10))
                })

                // Solution Box (Clean Step-by-Step + Optional Formula Pill + Final Answer Box)
                val solBox = LinearLayout(activity).apply {
                    orientation = LinearLayout.VERTICAL
                    visibility = View.GONE
                    background = GradientDrawable().apply {
                        cornerRadius = dp(14).toFloat()
                        setColor(Color.parseColor("#CC040B18"))
                        setStroke(dp(1), Color.parseColor("#5538BDF8"))
                    }
                    setPadding(dp(12), dp(11), dp(12), dp(11))
                    layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT
                    ).apply { bottomMargin = dp(10) }
                }
                solBox.addView(TextView(activity).apply {
                    text = "STEP-BY-STEP SOLUTION"
                    setTextColor(Color.parseColor("#7DD3FC"))
                    textSize = 9.5f
                    setTypeface(null, Typeface.BOLD)
                    letterSpacing = 0.14f
                })
                if (q.formula.isNotBlank()) {
                    solBox.addView(TextView(activity).apply {
                        text = formatBoldSpans("Formula / Rule: ${q.formula}")
                        setTextColor(Color.parseColor("#D8B4FE"))
                        textSize = 12f
                        setTypeface(null, Typeface.BOLD)
                        background = GradientDrawable().apply {
                            cornerRadius = dp(10).toFloat()
                            setColor(Color.parseColor("#29A855F7"))
                            setStroke(dp(1), Color.parseColor("#66C084FC"))
                        }
                        setPadding(dp(10), dp(6), dp(10), dp(6))
                        layoutParams = LinearLayout.LayoutParams(
                            LinearLayout.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.WRAP_CONTENT
                        ).apply { topMargin = dp(7) }
                    })
                }
                solBox.addView(TextView(activity).apply {
                    text = formatBoldSpans(q.solution)
                    setTextColor(Color.parseColor("#E2E8F0"))
                    textSize = 13f
                    setLineSpacing(dp(3).toFloat(), 1.14f)
                    setPadding(0, dp(6), 0, 0)
                })
                if (q.answer.isNotBlank()) {
                    solBox.addView(TextView(activity).apply {
                        text = "Answer: ${q.answer}"
                        setTextColor(Color.parseColor("#4ADE80"))
                        textSize = 12.5f
                        setTypeface(null, Typeface.BOLD)
                        background = GradientDrawable().apply {
                            cornerRadius = dp(10).toFloat()
                            setColor(Color.parseColor("#22143B2E"))
                            setStroke(dp(1), Color.parseColor("#664ADE80"))
                        }
                        setPadding(dp(10), dp(7), dp(10), dp(7))
                        layoutParams = LinearLayout.LayoutParams(
                            LinearLayout.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.WRAP_CONTENT
                        ).apply { topMargin = dp(8) }
                    })
                }
                qCard.addView(solBox)

                val btnSolToggle = LinearLayout(activity).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER
                    background = RippleDrawable(
                        ColorStateList.valueOf(Color.parseColor("#44FFFFFF")),
                        GradientDrawable().apply {
                            cornerRadius = dp(13).toFloat()
                            setColor(Color.parseColor("#2638BDF8"))
                            setStroke(dp(1), Color.parseColor("#6638BDF8"))
                        },
                        null
                    )
                    setPadding(dp(12), dp(8), dp(14), dp(8))
                    layoutParams = LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT
                    )
                }
                val ivEye = ImageView(activity).apply {
                    layoutParams = LinearLayout.LayoutParams(dp(15), dp(15)).apply { marginEnd = dp(7) }
                    setImageDrawable(PyqGlyphDrawable("eye", Color.parseColor("#7DD3FC")))
                }
                val tvSolLbl = TextView(activity).apply {
                    text = "Show Solution"
                    setTextColor(Color.parseColor("#7DD3FC"))
                    textSize = 11.5f
                    setTypeface(null, Typeface.BOLD)
                }
                btnSolToggle.addView(ivEye)
                btnSolToggle.addView(tvSolLbl)
                applySpring(btnSolToggle)

                solutionRowControls.add(Triple(solBox, tvSolLbl, ivEye))

                btnSolToggle.setOnClickListener {
                    val reveal = solBox.visibility != View.VISIBLE
                    if (reveal) {
                        solBox.visibility = View.VISIBLE
                        solBox.alpha = 0f
                        solBox.animate().alpha(1f).setDuration(180L).start()
                        tvSolLbl.text = "Hide Solution"
                        tvSolLbl.setTextColor(Color.parseColor("#FDE047"))
                        ivEye.setImageDrawable(PyqGlyphDrawable("eye", Color.parseColor("#FDE047")))
                    } else {
                        solBox.visibility = View.GONE
                        tvSolLbl.text = "Show Solution"
                        tvSolLbl.setTextColor(Color.parseColor("#7DD3FC"))
                        ivEye.setImageDrawable(PyqGlyphDrawable("eye", Color.parseColor("#7DD3FC")))
                    }
                }
                qCard.addView(btnSolToggle)
                readerInner.addView(qCard)
            }

            applyReaderMode(false)
            readerScroll.scrollTo(0, 0)
            readerOverlay.visibility = View.VISIBLE
            readerOverlay.alpha = 0f
            readerOverlay.translationY = dp(24).toFloat()
            readerOverlay.animate().alpha(1f).translationY(0f).setDuration(200L)
                .setInterpolator(DecelerateInterpolator()).start()

            // Launch live timer & schedule auto-dim to ghost mode after 3.8s!
            startTimerTicker()
            wakeTimerAndScheduleAutoDim()
        }

        // ---- 3. RENDER FUNCTION FOR BOTH PYQ & IMPORTANT SUB-TABS ----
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
                            setColor(Color.parseColor("#CC08152C"))
                            setStroke(dp(1), Color.parseColor("#4438BDF8"))
                        }
                    }
                    setPadding(dp(13), dp(7), dp(13), dp(7))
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
                ).apply { cornerRadius = dp(14).toFloat() }
            } else null
            tvSubPyq.setTextColor(if (isPyq) Color.WHITE else Color.parseColor("#94A3B8"))
            ivSubPyq.setImageDrawable(PyqGlyphDrawable("book", if (isPyq) Color.WHITE else Color.parseColor("#94A3B8")))

            btnSubImp.background = if (!isPyq) {
                GradientDrawable(
                    GradientDrawable.Orientation.LEFT_RIGHT,
                    intArrayOf(Color.parseColor("#FDE047"), Color.parseColor("#F59E0B"))
                ).apply { cornerRadius = dp(14).toFloat() }
            } else null
            tvSubImp.setTextColor(if (!isPyq) Color.parseColor("#030917") else Color.parseColor("#FDE047"))
            ivSubImp.setImageDrawable(PyqGlyphDrawable("spark", if (!isPyq) Color.parseColor("#030917") else Color.parseColor("#FDE047")))
        }

        fun buildComingSoonCard(title: String, subtitle: String, accentHex: String): LinearLayout {
            return LinearLayout(activity).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                background = GradientDrawable(
                    GradientDrawable.Orientation.TL_BR,
                    intArrayOf(Color.parseColor("#DD0A1D3D"), Color.parseColor("#DD040C1C"))
                ).apply {
                    cornerRadius = dp(22).toFloat()
                    setStroke(dp(1), Color.parseColor(accentHex))
                }
                setPadding(dp(22), dp(34), dp(22), dp(34))
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { topMargin = dp(14) }

                addView(FrameLayout(activity).apply {
                    layoutParams = LinearLayout.LayoutParams(dp(54), dp(54)).apply { bottomMargin = dp(12) }
                    background = GradientDrawable().apply {
                        shape = GradientDrawable.OVAL
                        setColor(Color.parseColor("#2638BDF8"))
                        setStroke(dp(1), Color.parseColor(accentHex))
                    }
                    addView(ImageView(activity).apply {
                        layoutParams = FrameLayout.LayoutParams(dp(24), dp(24), Gravity.CENTER)
                        setImageDrawable(PyqGlyphDrawable(if (activeSubTab == 0) "book" else "spark", Color.parseColor(accentHex)))
                    })
                })
                addView(TextView(activity).apply {
                    text = "COMING SOON"
                    setTextColor(Color.parseColor(accentHex))
                    textSize = 10.5f
                    setTypeface(null, Typeface.BOLD)
                    letterSpacing = 0.2f
                })
                addView(TextView(activity).apply {
                    text = title
                    setTextColor(Color.WHITE)
                    textSize = 17f
                    setTypeface(null, Typeface.BOLD)
                    gravity = Gravity.CENTER
                    setPadding(0, dp(5), 0, dp(5))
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
                            "Previous Year Questions with 1-Tap & Full Solutions will appear here automatically as soon as uploaded.",
                            "#38BDF8"
                        )
                    )
                } else {
                    for (paper in filtered) {
                        val accentHex = subjectAccentHex(paper.subject)
                        val accentInt = Color.parseColor(accentHex)
                        val isNew = (System.currentTimeMillis() - paper.createdAtMs) < (72L * 3600_000L)
                        val savedSec = pyqPrefs(activity).getLong("pyq_timer_${paper.id}", 0L)

                        val card = LinearLayout(activity).apply {
                            orientation = LinearLayout.HORIZONTAL
                            gravity = Gravity.CENTER_VERTICAL
                            background = GradientDrawable(
                                GradientDrawable.Orientation.TL_BR,
                                intArrayOf(Color.parseColor("#DD0B1E3D"), Color.parseColor("#DD050E20"))
                            ).apply {
                                cornerRadius = dp(18).toFloat()
                                setStroke(dp(1), Color.argb(120, Color.red(accentInt), Color.green(accentInt), Color.blue(accentInt)))
                            }
                            setPadding(dp(12), dp(12), dp(12), dp(12))
                            layoutParams = LinearLayout.LayoutParams(
                                LinearLayout.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.WRAP_CONTENT
                            ).apply { topMargin = dp(9) }
                            setOnClickListener { openPaperReader(paper) }
                        }
                        applySpring(card)

                        val yearBox = LinearLayout(activity).apply {
                            orientation = LinearLayout.VERTICAL
                            gravity = Gravity.CENTER
                            layoutParams = LinearLayout.LayoutParams(dp(50), dp(50)).apply { marginEnd = dp(12) }
                            background = GradientDrawable().apply {
                                cornerRadius = dp(13).toFloat()
                                setColor(Color.parseColor("#CC040B18"))
                                setStroke(dp(1), accentInt)
                            }
                        }
                        yearBox.addView(TextView(activity).apply {
                            text = paper.year
                            setTextColor(accentInt)
                            textSize = 13.5f
                            setTypeface(null, Typeface.BOLD)
                        })
                        yearBox.addView(TextView(activity).apply {
                            text = "PYQ"
                            setTextColor(Color.parseColor("#94A3B8"))
                            textSize = 8.5f
                            setTypeface(null, Typeface.BOLD)
                        })

                        val col = LinearLayout(activity).apply {
                            orientation = LinearLayout.VERTICAL
                            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp(8) }
                        }
                        val topRow = LinearLayout(activity).apply {
                            orientation = LinearLayout.HORIZONTAL
                            gravity = Gravity.CENTER_VERTICAL
                        }
                        topRow.addView(TextView(activity).apply {
                            text = paper.title
                            setTextColor(Color.WHITE)
                            textSize = 14.5f
                            setTypeface(null, Typeface.BOLD)
                            maxLines = 1
                            ellipsize = TextUtils.TruncateAt.END
                            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                        })
                        if (isNew) {
                            topRow.addView(TextView(activity).apply {
                                text = "NEW"
                                setTextColor(Color.parseColor("#030917"))
                                textSize = 8.5f
                                setTypeface(null, Typeface.BOLD)
                                background = GradientDrawable().apply {
                                    cornerRadius = dp(6).toFloat()
                                    setColor(Color.parseColor("#4ADE80"))
                                }
                                setPadding(dp(5), dp(2), dp(5), dp(2))
                                layoutParams = LinearLayout.LayoutParams(
                                    ViewGroup.LayoutParams.WRAP_CONTENT,
                                    ViewGroup.LayoutParams.WRAP_CONTENT
                                ).apply { marginStart = dp(6) }
                            })
                        }
                        col.addView(topRow)

                        val metaStr = buildString {
                            append(paper.subject)
                            if (paper.setCode.isNotBlank()) append(" • Set ").append(paper.setCode)
                            append(" • ").append(paper.questions.size).append(" Qs")
                            if (savedSec > 0L) append(" • ⏱ ").append(formatTimerHms(savedSec))
                        }
                        col.addView(TextView(activity).apply {
                            text = metaStr
                            setTextColor(Color.parseColor(if (savedSec > 0L) "#7DD3FC" else "#94A3B8"))
                            textSize = 11f
                            setPadding(0, dp(3), 0, 0)
                        })

                        val arrow = ImageView(activity).apply {
                            layoutParams = LinearLayout.LayoutParams(dp(18), dp(18))
                            setImageDrawable(PyqGlyphDrawable("chevron_right", accentInt, 2.3f))
                        }

                        card.addView(yearBox)
                        card.addView(col)
                        card.addView(arrow)
                        contentList.addView(card)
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
                            "Hindi Vidhayein, Grammar Rules, Key Formulas & High-Yield Notes will appear here as soon as uploaded.",
                            "#FBBF24"
                        )
                    )
                } else {
                    for (note in filtered) {
                        val accentHex = subjectAccentHex(note.category)
                        val accentInt = Color.parseColor(accentHex)

                        val card = LinearLayout(activity).apply {
                            orientation = LinearLayout.VERTICAL
                            background = GradientDrawable(
                                GradientDrawable.Orientation.TL_BR,
                                intArrayOf(Color.parseColor("#DD0B1E3D"), Color.parseColor("#DD050E20"))
                            ).apply {
                                cornerRadius = dp(18).toFloat()
                                setStroke(dp(1), Color.argb(125, Color.red(accentInt), Color.green(accentInt), Color.blue(accentInt)))
                            }
                            setPadding(dp(14), dp(13), dp(14), dp(13))
                            layoutParams = LinearLayout.LayoutParams(
                                LinearLayout.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.WRAP_CONTENT
                            ).apply { topMargin = dp(9) }
                        }

                        val headRow = LinearLayout(activity).apply {
                            orientation = LinearLayout.HORIZONTAL
                            gravity = Gravity.CENTER_VERTICAL
                        }
                        val titleCol = LinearLayout(activity).apply {
                            orientation = LinearLayout.VERTICAL
                            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp(8) }
                        }
                        titleCol.addView(TextView(activity).apply {
                            text = note.category.uppercase(Locale.ENGLISH)
                            setTextColor(accentInt)
                            textSize = 9.5f
                            setTypeface(null, Typeface.BOLD)
                            letterSpacing = 0.12f
                        })
                        titleCol.addView(TextView(activity).apply {
                            text = note.title
                            setTextColor(Color.WHITE)
                            textSize = 15f
                            setTypeface(null, Typeface.BOLD)
                            setPadding(0, dp(2), 0, 0)
                        })
                        if (note.subtitle.isNotBlank()) {
                            titleCol.addView(TextView(activity).apply {
                                text = note.subtitle
                                setTextColor(Color.parseColor("#94A3B8"))
                                textSize = 11f
                            })
                        }
                        val chev = ImageView(activity).apply {
                            layoutParams = LinearLayout.LayoutParams(dp(18), dp(18))
                            setImageDrawable(PyqGlyphDrawable("chevron_down", accentInt, 2.2f))
                        }
                        headRow.addView(titleCol)
                        headRow.addView(chev)
                        card.addView(headRow)

                        val pointsBox = LinearLayout(activity).apply {
                            orientation = LinearLayout.VERTICAL
                            visibility = View.GONE
                            layoutParams = LinearLayout.LayoutParams(
                                LinearLayout.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.WRAP_CONTENT
                            ).apply { topMargin = dp(10) }
                        }
                        for (pt in note.points) {
                            pointsBox.addView(TextView(activity).apply {
                                text = formatBoldSpans("•  $pt")
                                setTextColor(Color.parseColor("#E2E8F0"))
                                textSize = 13f
                                setLineSpacing(dp(2).toFloat(), 1.1f)
                                setPadding(dp(2), dp(4), dp(2), dp(4))
                            })
                        }
                        card.addView(pointsBox)

                        card.setOnClickListener {
                            val open = pointsBox.visibility != View.VISIBLE
                            pointsBox.visibility = if (open) View.VISIBLE else View.GONE
                            chev.animate().rotation(if (open) 180f else 0f).setDuration(170L).start()
                        }
                        contentList.addView(card)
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
