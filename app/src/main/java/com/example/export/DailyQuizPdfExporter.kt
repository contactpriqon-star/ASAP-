package com.example.export

import android.content.Context
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import com.example.data.CachedQuizAttemptUi
import com.example.data.DailyQuizQuestion
import com.example.data.DailyQuizStats
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

enum class DailyQuizPdfFormat(
    val title: String,
    val subtitle: String,
    val fileSuffix: String
) {
    OFFLINE_PROGRESS_REPORT(
        title = "Offline Progress Report PDF",
        subtitle = "Daily streak, topic mastery bars, multi-day offline history & Firestore sync queue",
        fileSuffix = "OfflineProgress"
    ),
    DETAILED_RESULTS_SOLUTIONS(
        title = "Cached Results & Solutions PDF",
        subtitle = "Full question-by-question report with your answers, hints, sync status & explanations",
        fileSuffix = "ResultsSolutions"
    ),
    MISTAKE_REVISION_SHEET(
        title = "Mistake & Hint Revision PDF",
        subtitle = "Focused offline study sheet with only incorrect or hint-assisted questions",
        fileSuffix = "MistakeRevision"
    )
}

/**
 * Generates multi-page A4 PDF reports directly from locally cached Room Daily Practice Quiz
 * questions and attempts — works 100% offline with zero network dependency.
 */
object DailyQuizPdfExporter {

    private const val PAGE_WIDTH = 595
    private const val PAGE_HEIGHT = 842
    private const val MARGIN = 40f
    private const val CONTENT_WIDTH = PAGE_WIDTH - (MARGIN * 2)

    private fun exportDir(context: Context): File {
        val dir = File(context.cacheDir, "exports")
        if (!dir.exists()) dir.mkdirs()
        return dir
    }

    private fun formatDate(date: Date = Date()): String =
        SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.US).format(date)

    private fun formatFileStamp(date: Date = Date()): String =
        SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(date)

    fun generateDailyQuizPdf(
        context: Context,
        aspirantName: String,
        stats: DailyQuizStats,
        cachedQuestions: List<DailyQuizQuestion>,
        todayAttempts: Map<String, CachedQuizAttemptUi>,
        allCachedAttempts: List<CachedQuizAttemptUi>,
        pendingSyncCount: Int,
        isOnline: Boolean,
        format: DailyQuizPdfFormat
    ): File {
        val doc = PdfDocument()
        val headerTitle = when (format) {
            DailyQuizPdfFormat.OFFLINE_PROGRESS_REPORT -> "ASAP — Daily Quiz Offline Progress Report"
            DailyQuizPdfFormat.DETAILED_RESULTS_SOLUTIONS -> "ASAP — Daily Quiz Results & Solutions"
            DailyQuizPdfFormat.MISTAKE_REVISION_SHEET -> "ASAP — Daily Quiz Mistake Revision Sheet"
        }
        val writer = DailyPdfWriter(doc, headerTitle)

        val safeName = aspirantName.ifBlank { "ASAP Aspirant" }
        val syncModeLabel = when {
            !isOnline -> "Offline Mode (Room SQLite Cache)"
            pendingSyncCount > 0 -> "Online ($pendingSyncCount pending Firestore upload)"
            else -> "Online & Cloud Synced"
        }
        writer.writeSubtitle("Aspirant: $safeName  •  Generated ${formatDate()}")
        writer.writeSubtitle("Storage Status: $syncModeLabel  •  Cached Questions: ${cachedQuestions.size}")
        writer.space(10f)

        val effectiveAttempts = if (allCachedAttempts.isNotEmpty()) {
            allCachedAttempts
        } else {
            todayAttempts.values.toList()
        }
        val totalCachedAttempts = effectiveAttempts.size
        val totalCorrect = effectiveAttempts.count { it.answeredCorrectly }
        val totalWrong = totalCachedAttempts - totalCorrect
        val totalHintsUsed = effectiveAttempts.count { it.hintUsed }
        val overallAcc = if (totalCachedAttempts > 0) {
            ((totalCorrect * 100.0) / totalCachedAttempts).roundToInt()
        } else {
            stats.todayAccuracyPercent
        }
        val uploadedCount = effectiveAttempts.count { !it.isPendingSync }
        val pendingCount = effectiveAttempts.count { it.isPendingSync }.coerceAtLeast(pendingSyncCount)

        // 1. Summary KPI Card
        writer.drawSummaryCard(
            col1Label = "DAILY STREAK",
            col1Value = "${stats.dailyStreak} Days",
            col1Sub = "Today: ${stats.todayAnswered} solved (${stats.todayAccuracyPercent}%)",
            col2Label = "CACHED ACCURACY",
            col2Value = "$overallAcc%",
            col2Sub = "$totalCorrect correct • $totalWrong wrong",
            col3Label = "FIRESTORE SYNC",
            col3Value = if (pendingCount > 0) "$pendingCount Pending" else "All Synced",
            col3Sub = "$uploadedCount synced • $totalHintsUsed hints used"
        )

        // 2. Outcome Bar
        val unattemptedToday = (cachedQuestions.size - todayAttempts.size).coerceAtLeast(0)
        writer.drawOutcomeBar(
            correct = totalCorrect,
            wrong = totalWrong,
            unattempted = unattemptedToday
        )
        writer.space(8f)

        // 3. Topic-Wise Mastery Bars (computed from all cached Room attempts)
        val byTopic = effectiveAttempts.groupBy { it.topic.ifBlank { "General" } }
            .entries
            .sortedBy { (_, list) ->
                if (list.isEmpty()) 100.0 else (list.count { it.answeredCorrectly } * 100.0) / list.size
            }

        if (byTopic.isNotEmpty()) {
            writer.writeSectionHeader("Topic-Wise Offline Performance Breakdown")
            byTopic.forEach { (topic, list) ->
                val c = list.count { it.answeredCorrectly }
                val w = list.size - c
                val h = list.count { it.hintUsed }
                val pct = (c * 100.0) / list.size.coerceAtLeast(1)
                writer.drawTopicBar(
                    topic = topic,
                    correct = c,
                    wrong = w,
                    hintsUsed = h,
                    accuracyPercent = pct
                )
            }
            writer.divider()
        }

        // 4. Multi-Day Offline Progress History + Firestore Sync Queue (Offline Progress format)
        if (format == DailyQuizPdfFormat.OFFLINE_PROGRESS_REPORT) {
            writer.writeSectionHeader("Daily Practice Log (Room Cache History)")
            val byDate = effectiveAttempts.groupBy { it.dateKey.ifBlank { stats.todayDateKey } }
                .entries
                .sortedByDescending { it.key }

            if (byDate.isEmpty()) {
                writer.writeBody("No daily quiz attempts recorded in the local Room cache yet. Attempt questions offline or online to populate your progress log.")
            } else {
                byDate.forEach { (dateKey, attempts) ->
                    val c = attempts.count { it.answeredCorrectly }
                    val acc = ((c * 100.0) / attempts.size.coerceAtLeast(1)).roundToInt()
                    val pendingForDay = attempts.count { it.isPendingSync }
                    val syncTag = if (pendingForDay > 0) "$pendingForDay pending upload" else "All synced"
                    writer.writeBody(
                        "• $dateKey — ${attempts.size} Qs attempted  |  $c Correct ($acc%)  |  $syncTag",
                        bold = false
                    )
                }
            }

            writer.space(8f)
            writer.writeSectionHeader("Pending Offline Sync Queue (Firestore)")
            val pendingItems = effectiveAttempts.filter { it.isPendingSync }
            if (pendingItems.isEmpty()) {
                writer.writeBody("All cached daily practice quiz attempts are uploaded and synced with Cloud Firestore.")
            } else {
                writer.writeBody(
                    "${pendingItems.size} offline attempt(s) are safely stored in Room SQLite and queued for automatic upload once reconnected:",
                    bold = true
                )
                writer.space(4f)
                pendingItems.take(40).forEachIndexed { idx, item ->
                    val outcome = if (item.answeredCorrectly) "Correct" else "Incorrect"
                    val timeLabel = if (item.attemptedAtMs > 0L) {
                        SimpleDateFormat("dd MMM, hh:mm a", Locale.US).format(Date(item.attemptedAtMs))
                    } else item.dateKey
                    writer.writeBody(
                        "${idx + 1}. [${item.topic}] QID ${item.questionId} — $outcome ($timeLabel) [PENDING UPLOAD]"
                    )
                }
            }
        }

        // 5. Question-by-Question Review (Detailed or Mistake/Hint Revision)
        if (format == DailyQuizPdfFormat.DETAILED_RESULTS_SOLUTIONS ||
            format == DailyQuizPdfFormat.MISTAKE_REVISION_SHEET
        ) {
            val reviewTitle = if (format == DailyQuizPdfFormat.MISTAKE_REVISION_SHEET) {
                "Mistake & Hint-Assisted Revision Questions"
            } else {
                "Cached Daily Practice Questions & Solutions"
            }
            writer.writeSectionHeader(reviewTitle)

            val questionLookup = cachedQuestions.associateBy { it.id }
            val reviewQuestions = when (format) {
                DailyQuizPdfFormat.MISTAKE_REVISION_SHEET -> {
                    cachedQuestions.filter { q ->
                        val att = todayAttempts[q.id]
                        att != null && (!att.answeredCorrectly || att.hintUsed)
                    }
                }
                else -> {
                    // Prioritize attempted questions first, followed by remaining cached questions
                    val attempted = cachedQuestions.filter { it.id in todayAttempts }
                    val remaining = cachedQuestions.filter { it.id !in todayAttempts }
                    attempted + remaining
                }
            }

            if (reviewQuestions.isEmpty()) {
                writer.writeBody(
                    if (format == DailyQuizPdfFormat.MISTAKE_REVISION_SHEET) {
                        "No incorrect or hint-assisted questions found in today's cached session. Great accuracy!"
                    } else {
                        "No cached questions available to export."
                    }
                )
            } else {
                reviewQuestions.forEachIndexed { idx, q ->
                    val attempt = todayAttempts[q.id]
                    val (tagText, tagColor) = when {
                        attempt == null -> "UNATTEMPTED • ${q.topic.uppercase()}" to Color.rgb(100, 116, 139)
                        attempt.answeredCorrectly -> {
                            val syncBit = if (attempt.isPendingSync) "QUEUED" else "SYNCED"
                            "CORRECT • ${q.topic.uppercase()} • $syncBit" to Color.rgb(5, 150, 105)
                        }
                        else -> {
                            val syncBit = if (attempt.isPendingSync) "QUEUED" else "SYNCED"
                            "INCORRECT • ${q.topic.uppercase()} • $syncBit" to Color.rgb(220, 38, 38)
                        }
                    }

                    writer.writeTaggedHeading(
                        heading = "Q${idx + 1}. ${q.questionText}",
                        tag = tagText,
                        tagColor = tagColor
                    )

                    val correctLetter = ('A' + q.correctIndex.coerceIn(0, 3)).toString()
                    val correctOptionText = q.options.getOrNull(q.correctIndex).orEmpty()
                    if (attempt != null) {
                        val pickedLetter = ('A' + attempt.selectedOptionIndex.coerceIn(0, 3)).toString()
                        val pickedText = q.options.getOrNull(attempt.selectedOptionIndex).orEmpty()
                        val hintNote = if (attempt.hintUsed) "  |  Hint Used: Yes" else ""
                        writer.writeKeyValue("Your Answer", "$pickedLetter) $pickedText$hintNote")
                    }
                    writer.writeKeyValue("Correct Answer", "$correctLetter) $correctOptionText")
                    if (q.hint.isNotBlank()) {
                        writer.writeKeyValue("Instant Hint", q.hint)
                    }
                    if (q.explanation.isNotBlank()) {
                        writer.writeKeyValue("Explanation", q.explanation)
                    }
                    writer.divider()
                }
            }

            // Include any historical attempts from prior days whose question text isn't in today's cache
            val historicalOnly = effectiveAttempts.filter { it.questionId !in questionLookup }
            if (historicalOnly.isNotEmpty() && format == DailyQuizPdfFormat.DETAILED_RESULTS_SOLUTIONS) {
                writer.writeSectionHeader("Additional Cached History (${historicalOnly.size} Prior Attempts)")
                historicalOnly.take(30).forEachIndexed { idx, att ->
                    val status = if (att.answeredCorrectly) "Correct" else "Wrong"
                    val sync = if (att.isPendingSync) "Pending Sync" else "Synced"
                    writer.writeBody(
                        "${idx + 1}. ${att.dateKey} [${att.topic}] ${att.questionId} — $status ($sync)"
                    )
                }
            }
        }

        writer.finishCurrentPage()
        val file = File(
            exportDir(context),
            "ASAP_DailyQuiz_${format.fileSuffix}_${formatFileStamp()}.pdf"
        )
        FileOutputStream(file).use { doc.writeTo(it) }
        doc.close()
        return file
    }

    private class DailyPdfWriter(
        private val doc: PdfDocument,
        private val headerTitle: String
    ) {
        private var pageNumber = 0
        private var currentPage: PdfDocument.Page? = null
        private var y = MARGIN

        private val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 15f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        private val headerBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(15, 23, 42)
        }
        private val accentPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(29, 78, 216)
            textSize = 12.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        private val subtitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(71, 85, 105)
            textSize = 10f
            typeface = Typeface.SANS_SERIF
        }
        private val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(15, 23, 42)
            textSize = 10.5f
            typeface = Typeface.SANS_SERIF
        }
        private val boldBodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(15, 23, 42)
            textSize = 10.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        private val dividerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(203, 213, 225)
            strokeWidth = 1f
        }
        private val footerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(100, 116, 139)
            textSize = 9f
        }

        init {
            startNewPage()
        }

        private fun startNewPage() {
            finishCurrentPage()
            pageNumber++
            val info = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create()
            val page = doc.startPage(info)
            currentPage = page
            val canvas = page.canvas
            canvas.drawRect(0f, 0f, PAGE_WIDTH.toFloat(), 58f, headerBgPaint)
            canvas.drawText(headerTitle.take(64), MARGIN, 36f, titlePaint)
            canvas.drawText(
                "ASAP Daily Practice Quiz Offline Report  •  Page $pageNumber",
                MARGIN,
                PAGE_HEIGHT - 20f,
                footerPaint
            )
            y = 78f
        }

        fun finishCurrentPage() {
            currentPage?.let { doc.finishPage(it) }
            currentPage = null
        }

        private fun ensureSpace(needed: Float) {
            if (y + needed > PAGE_HEIGHT - 44f) {
                startNewPage()
            }
        }

        fun space(px: Float) {
            y += px
        }

        fun divider() {
            ensureSpace(16f)
            y += 6f
            currentPage?.canvas?.drawLine(MARGIN, y, PAGE_WIDTH - MARGIN, y, dividerPaint)
            y += 12f
        }

        fun writeSubtitle(text: String) {
            writeWrapped(text, subtitlePaint, 14f)
        }

        fun writeSectionHeader(text: String) {
            ensureSpace(24f)
            y += 4f
            currentPage?.canvas?.drawText(text.take(75), MARGIN, y, accentPaint)
            y += 18f
        }

        fun writeKeyValue(key: String, value: String) {
            writeWrapped("$key: $value", bodyPaint, 14.5f)
        }

        fun writeBody(text: String, bold: Boolean = false) {
            writeWrapped(text, if (bold) boldBodyPaint else bodyPaint, 14.5f)
        }

        fun writeTaggedHeading(heading: String, tag: String, tagColor: Int) {
            ensureSpace(24f)
            val tagPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = tagColor
                textSize = 9.5f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            }
            currentPage?.canvas?.drawText("[$tag]", MARGIN, y, tagPaint)
            y += 13f
            writeBody(heading, bold = true)
        }

        fun drawSummaryCard(
            col1Label: String,
            col1Value: String,
            col1Sub: String,
            col2Label: String,
            col2Value: String,
            col2Sub: String,
            col3Label: String,
            col3Value: String,
            col3Sub: String
        ) {
            ensureSpace(88f)
            val canvas = currentPage?.canvas ?: return
            val cardRect = RectF(MARGIN, y, PAGE_WIDTH - MARGIN, y + 76f)
            val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(241, 245, 249) }
            val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(203, 213, 225)
                style = Paint.Style.STROKE
                strokeWidth = 1f
            }
            canvas.drawRoundRect(cardRect, 10f, 10f, bgPaint)
            canvas.drawRoundRect(cardRect, 10f, 10f, borderPaint)

            val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(100, 116, 139)
                textSize = 8.5f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            }
            val valuePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(15, 23, 42)
                textSize = 14.5f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            }
            val accentValPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(29, 78, 216)
                textSize = 14.5f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            }

            val colW = CONTENT_WIDTH / 3f
            canvas.drawText(col1Label, MARGIN + 12f, y + 20f, labelPaint)
            canvas.drawText(col1Value, MARGIN + 12f, y + 39f, accentValPaint)
            canvas.drawText(col1Sub.take(26), MARGIN + 12f, y + 55f, subtitlePaint)

            canvas.drawText(col2Label, MARGIN + colW + 12f, y + 20f, labelPaint)
            canvas.drawText(col2Value, MARGIN + colW + 12f, y + 39f, valuePaint)
            canvas.drawText(col2Sub.take(26), MARGIN + colW + 12f, y + 55f, subtitlePaint)

            canvas.drawText(col3Label, MARGIN + (colW * 2f) + 12f, y + 20f, labelPaint)
            canvas.drawText(col3Value.take(18), MARGIN + (colW * 2f) + 12f, y + 39f, valuePaint)
            canvas.drawText(col3Sub.take(26), MARGIN + (colW * 2f) + 12f, y + 55f, subtitlePaint)

            y += 88f
        }

        fun drawOutcomeBar(correct: Int, wrong: Int, unattempted: Int) {
            ensureSpace(34f)
            val canvas = currentPage?.canvas ?: return
            val total = (correct + wrong + unattempted).coerceAtLeast(1).toFloat()
            val barH = 10f
            val trackRect = RectF(MARGIN, y, PAGE_WIDTH - MARGIN, y + barH)
            val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(226, 232, 240) }
            canvas.drawRoundRect(trackRect, 5f, 5f, trackPaint)

            var cursorX = MARGIN
            val segments = listOf(
                correct to Color.rgb(16, 185, 129),
                wrong to Color.rgb(239, 68, 68),
                unattempted to Color.rgb(148, 163, 184)
            )
            segments.forEach { (count, col) ->
                if (count > 0) {
                    val segW = (count / total) * CONTENT_WIDTH
                    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = col }
                    canvas.drawRect(cursorX, y, cursorX + segW, y + barH, paint)
                    cursorX += segW
                }
            }
            y += barH + 14f
            canvas.drawText(
                "Correct: $correct    |    Incorrect: $wrong    |    Remaining Cached Today: $unattempted",
                MARGIN,
                y,
                subtitlePaint
            )
            y += 10f
        }

        fun drawTopicBar(
            topic: String,
            correct: Int,
            wrong: Int,
            hintsUsed: Int,
            accuracyPercent: Double
        ) {
            ensureSpace(44f)
            val canvas = currentPage?.canvas ?: return
            val pct = accuracyPercent.coerceIn(0.0, 100.0)
            val barColor = when {
                pct >= 75.0 -> Color.rgb(5, 150, 105)
                pct >= 45.0 -> Color.rgb(217, 119, 6)
                else -> Color.rgb(220, 38, 38)
            }
            val band = when {
                pct >= 75.0 -> "Strong"
                pct >= 45.0 -> "Moderate"
                else -> "Needs Focus"
            }

            canvas.drawText(topic.take(46), MARGIN, y, boldBodyPaint)
            val rightLabel = "$band • ${String.format(Locale.US, "%.0f%%", pct)}"
            val tagPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = barColor
                textSize = 9.5f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            }
            val labelW = tagPaint.measureText(rightLabel)
            canvas.drawText(rightLabel, PAGE_WIDTH - MARGIN - labelW, y, tagPaint)

            y += 6f
            val trackRect = RectF(MARGIN, y, PAGE_WIDTH - MARGIN, y + 7f)
            val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(226, 232, 240) }
            canvas.drawRoundRect(trackRect, 3.5f, 3.5f, trackPaint)

            val fillW = ((pct / 100.0).toFloat() * CONTENT_WIDTH).coerceIn(0f, CONTENT_WIDTH)
            if (fillW > 1f) {
                val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = barColor }
                canvas.drawRoundRect(RectF(MARGIN, y, MARGIN + fillW, y + 7f), 3.5f, 3.5f, fillPaint)
            }

            y += 18f
            canvas.drawText(
                "Correct: $correct  •  Incorrect: $wrong  •  Hints Used: $hintsUsed",
                MARGIN,
                y,
                subtitlePaint
            )
            y += 12f
        }

        private fun writeWrapped(text: String, paint: Paint, lineHeight: Float) {
            val words = text.replace("\n", " ").split(Regex("\\s+"))
            val line = StringBuilder()
            for (word in words) {
                val candidate = if (line.isEmpty()) word else "$line $word"
                if (paint.measureText(candidate) > CONTENT_WIDTH) {
                    ensureSpace(lineHeight)
                    currentPage?.canvas?.drawText(line.toString(), MARGIN, y, paint)
                    y += lineHeight
                    line.clear()
                    line.append(word)
                } else {
                    line.clear()
                    line.append(candidate)
                }
            }
            if (line.isNotEmpty()) {
                ensureSpace(lineHeight)
                currentPage?.canvas?.drawText(line.toString(), MARGIN, y, paint)
                y += lineHeight
            }
        }
    }
}
