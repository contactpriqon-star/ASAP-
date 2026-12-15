package com.example.export

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import androidx.core.content.FileProvider
import com.example.data.AnswerKeyAnalysis
import com.example.data.ExamApplication
import com.example.data.MockTestAttempt
import com.example.data.PracticeQuestionItem
import com.example.data.TopicPerformanceItem
import com.example.security.CredentialVaultCrypto
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

enum class MockPdfFormat(
    val title: String,
    val subtitle: String,
    val fileSuffix: String
) {
    EXECUTIVE_SCORECARD(
        title = "Executive Scorecard PDF",
        subtitle = "Concise visual scorecard with accuracy bar, outcome split & topic performance bars",
        fileSuffix = "Scorecard"
    ),
    DETAILED_REPORT(
        title = "Full Detailed Report PDF",
        subtitle = "Complete multi-page report with scorecard, topic bars & every question's solution",
        fileSuffix = "FullReport"
    ),
    MISTAKE_REVISION_SHEET(
        title = "Mistake & Revision Sheet PDF",
        subtitle = "Focused study sheet with only Wrong/Skipped questions & Needs-Focus topics",
        fileSuffix = "Revision"
    )
}

object PdfAndReportExporter {

    private const val PAGE_WIDTH = 595 // A4 points
    private const val PAGE_HEIGHT = 842
    private const val MARGIN = 40f
    private const val CONTENT_WIDTH = PAGE_WIDTH - (MARGIN * 2)

    private fun formatDateText(date: Date = Date()): String =
        SimpleDateFormat("dd MMM yyyy", Locale.US).format(date)

    private fun formatTimestamp(date: Date = Date()): String =
        SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(date)

    private fun exportDir(context: Context): File {
        val dir = File(context.cacheDir, "exports")
        if (!dir.exists()) dir.mkdirs()
        return dir
    }

    fun shareFile(context: Context, file: File, mimeType: String, chooserTitle: String) {
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, file.nameWithoutExtension)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        runCatching {
            context.startActivity(Intent.createChooser(shareIntent, chooserTitle))
        }
    }

    fun openPdfFile(context: Context, file: File) {
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
        val viewIntent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/pdf")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        try {
            context.startActivity(viewIntent)
        } catch (_: Exception) {
            shareFile(context, file, "application/pdf", "Open or Share PDF")
        }
    }

    // 1. Application Form & Credentials History PDF
    fun generateApplicationsPdf(
        context: Context,
        applications: List<ExamApplication>,
        includePasswords: Boolean = true,
        reportTitle: String = "ASAP — Exam Applications & Credentials Report"
    ): File {
        val doc = PdfDocument()
        val writer = PdfPageWriter(doc, reportTitle)
        writer.writeSubtitle("Generated ${formatDateText(Date())}  |  Total Forms: ${applications.size}")
        writer.space(10f)

        if (applications.isEmpty()) {
            writer.writeBody("No saved exam applications yet.")
        } else {
            applications.forEachIndexed { idx, app ->
                writer.writeSectionHeader("${idx + 1}. ${app.examName} (${app.categoryEnum.label})")
                writer.writeKeyValue("Conducting Body", app.conductingBody.ifBlank { "—" })
                writer.writeKeyValue("Current Status", app.statusEnum.label)
                writer.writeKeyValue("Application / Reg ID", app.applicationNumber.ifBlank { "Not saved" })
                val decryptedPass = CredentialVaultCrypto.decryptSecret(app.loginPassword)
                writer.writeKeyValue(
                    "Portal Password",
                    if (includePasswords) decryptedPass.ifBlank { "Not saved" } else "•••••••• (Encrypted Vault)"
                )
                if (app.portalUrl.isNotBlank()) {
                    writer.writeKeyValue("Portal URL", app.portalUrl)
                }
                val datesLine = buildString {
                    if (app.lastDateEpochMs > 0) append("Last Date: ${formatDate(app.lastDateEpochMs)}   ")
                    if (app.admitCardDateEpochMs > 0) append("Admit Card: ${formatDate(app.admitCardDateEpochMs)}   ")
                    if (app.examDateEpochMs > 0) append("Exam: ${formatDate(app.examDateEpochMs)}   ")
                    if (app.resultDateEpochMs > 0) append("Result: ${formatDate(app.resultDateEpochMs)}")
                }.ifBlank { "No dates set" }
                writer.writeKeyValue("Key Dates", datesLine)
                if (app.totalMarks > 0 && app.scoreObtained != 0.0) {
                    writer.writeKeyValue(
                        "Score / Percentile",
                        "${String.format(Locale.US, "%.2f", app.scoreObtained)} / ${String.format(Locale.US, "%.0f", app.totalMarks)}  (${String.format(Locale.US, "%.1f", app.percentile)}%ile)"
                    )
                }
                if (app.answerKeyNotes.isNotBlank()) {
                    writer.writeKeyValue("Answer Key Notes", app.answerKeyNotes)
                }
                if (app.resultSummary.isNotBlank()) {
                    writer.writeKeyValue("Result Summary", app.resultSummary)
                }
                if (app.notes.isNotBlank()) {
                    writer.writeKeyValue("Notes", app.notes)
                }
                writer.divider()
            }
        }

        writer.finishCurrentPage()
        val file = File(exportDir(context), "ASAP_Applications_${formatTimestamp(Date())}.pdf")
        FileOutputStream(file).use { doc.writeTo(it) }
        doc.close()
        return file
    }

    // 2. AI Answer Key Analysis PDF (Weak Topics + Wrong Questions with Answers)
    fun generateAnalysisPdf(context: Context, analysis: AnswerKeyAnalysis): File {
        val doc = PdfDocument()
        val writer = PdfPageWriter(doc, "ASAP AI Answer Key Report — ${analysis.examTitle}")
        writer.writeSubtitle(
            "Analyzed ${formatDate(analysis.examDateEpochMs)}  |  Scheme: +${analysis.positiveMark} / -${analysis.negativeMark}"
        )
        writer.space(8f)

        writer.writeSectionHeader("Executive Scorecard")
        writer.writeKeyValue(
            "Net Score",
            "${String.format(Locale.US, "%.2f", analysis.scoreObtained)} / ${String.format(Locale.US, "%.1f", analysis.maxScore)}"
        )
        writer.writeKeyValue(
            "Accuracy",
            "${String.format(Locale.US, "%.1f", analysis.accuracyPercent)}%"
        )
        writer.writeKeyValue(
            "Breakdown",
            "Correct: ${analysis.correctCount}  |  Wrong: ${analysis.wrongCount}  |  Skipped: ${analysis.unattemptedCount}  |  Total: ${analysis.totalQuestions}"
        )
        writer.space(4f)
        writer.writeBody(analysis.summary)
        writer.divider()

        writer.writeSectionHeader("Weak Topics & Study Plan (${analysis.weakTopics.size})")
        if (analysis.weakTopics.isEmpty()) {
            writer.writeBody("No weak topics flagged for this exam.")
        } else {
            analysis.weakTopics.forEachIndexed { i, topic ->
                writer.writeBody(
                    "${i + 1}. [${topic.severity}] ${topic.topic} — Accuracy: ${String.format(Locale.US, "%.0f", topic.accuracyPercent)}%",
                    bold = true
                )
                if (topic.recommendation.isNotBlank()) {
                    writer.writeBody("   Action: ${topic.recommendation}")
                }
                writer.space(4f)
            }
        }
        writer.divider()

        writer.writeSectionHeader("Wrong Questions with Correct Answers (${analysis.wrongQuestions.size})")
        if (analysis.wrongQuestions.isEmpty()) {
            writer.writeBody("Zero wrong questions recorded.")
        } else {
            analysis.wrongQuestions.forEach { q ->
                writer.writeBody("Q${q.questionNumber} [${q.topic}]: ${q.questionText}", bold = true)
                writer.writeBody("   Your Answer: ${q.userAnswer}   |   Official Answer: ${q.correctAnswer}")
                if (q.explanation.isNotBlank()) {
                    writer.writeBody("   Explanation: ${q.explanation}")
                }
                writer.space(6f)
            }
        }

        if (analysis.practiceQuestions.isNotEmpty()) {
            writer.divider()
            writer.writeSectionHeader("Targeted Practice Questions for Weak Topics")
            analysis.practiceQuestions.forEach { pq ->
                writer.writeBody("P${pq.questionNumber} [${pq.topic}]: ${pq.questionText}", bold = true)
                pq.options.forEach { opt -> writer.writeBody("   $opt") }
                writer.writeBody("   Answer: ${pq.correctAnswer} — ${pq.explanation}")
                writer.space(6f)
            }
        }

        writer.finishCurrentPage()
        val safeTitle = analysis.examTitle.replace(Regex("[^a-zA-Z0-9_]"), "_").take(28)
        val file = File(exportDir(context), "ASAP_Analysis_${safeTitle}_${formatTimestamp(Date())}.pdf")
        FileOutputStream(file).use { doc.writeTo(it) }
        doc.close()
        return file
    }

    // 3. Dedicated Questions Practice Sheet PDF (with Answer Key at the end)
    fun generateQuestionsPdf(
        context: Context,
        title: String,
        questions: List<PracticeQuestionItem>
    ): File {
        val doc = PdfDocument()
        val writer = PdfPageWriter(doc, "ASAP Practice Question Bank — $title")
        writer.writeSubtitle("Generated ${formatDateText(Date())}  |  ${questions.size} Targeted Questions")
        writer.space(8f)

        writer.writeSectionHeader("Questions")
        questions.forEachIndexed { idx, q ->
            val qNum = if (q.questionNumber > 0) q.questionNumber else (idx + 1).toLong()
            writer.writeBody("Q$qNum [${q.topic}]. ${q.questionText}", bold = true)
            q.options.forEach { opt -> writer.writeBody("   $opt") }
            writer.space(8f)
        }

        writer.divider()
        writer.writeSectionHeader("Answer Key & Explanations")
        questions.forEachIndexed { idx, q ->
            val qNum = if (q.questionNumber > 0) q.questionNumber else (idx + 1).toLong()
            writer.writeBody("Q$qNum: ${q.correctAnswer}", bold = true)
            if (q.explanation.isNotBlank()) {
                writer.writeBody("   ${q.explanation}")
            }
            writer.space(4f)
        }

        writer.finishCurrentPage()
        val safeTitle = title.replace(Regex("[^a-zA-Z0-9_]"), "_").take(28)
        val file = File(exportDir(context), "ASAP_Questions_${safeTitle}_${formatTimestamp(Date())}.pdf")
        FileOutputStream(file).use { doc.writeTo(it) }
        doc.close()
        return file
    }

    // 3b. Timed Mock Test Results Breakdown Multi-Format PDF (Scorecard / Full Report / Mistake Revision)
    fun generateMockTestPdf(
        context: Context,
        attempt: MockTestAttempt,
        questions: List<PracticeQuestionItem> = emptyList(),
        selectedOptionIndices: Map<Int, Int> = emptyMap(),
        format: MockPdfFormat = MockPdfFormat.DETAILED_REPORT
    ): File {
        val doc = PdfDocument()
        val headerLabel = when (format) {
            MockPdfFormat.EXECUTIVE_SCORECARD -> "ASAP Mock Scorecard — ${attempt.examTitle}"
            MockPdfFormat.DETAILED_REPORT -> "ASAP Full Mock Report — ${attempt.examTitle}"
            MockPdfFormat.MISTAKE_REVISION_SHEET -> "ASAP Mistake Revision — ${attempt.examTitle}"
        }
        val writer = PdfPageWriter(doc, headerLabel)
        val timeFmt = "${formatMmSs(attempt.timeTakenSeconds)} / ${formatMmSs(attempt.durationSeconds)}"
        writer.writeSubtitle(
            "Generated ${formatDateText(Date())}  |  Format: ${format.title}  |  Scheme: +${attempt.positiveMark} / -${attempt.negativeMark}"
        )
        writer.space(8f)

        // Visual Scorecard Banner
        val scorePct = if (attempt.maxScore > 0.0) {
            ((attempt.scoreObtained / attempt.maxScore) * 100.0).coerceIn(0.0, 100.0)
        } else 0.0
        writer.drawScoreSummaryCard(
            netScoreText = "${String.format(Locale.US, "%.2f", attempt.scoreObtained)} / ${String.format(Locale.US, "%.1f", attempt.maxScore)}",
            accuracyText = "${String.format(Locale.US, "%.1f%%", attempt.accuracyPercent)}",
            scoreRatioText = "${String.format(Locale.US, "%.0f%%", scorePct)} of max",
            timeTakenText = timeFmt,
            topicsText = attempt.topics.ifBlank { "General Syllabus" }
        )

        // Outcome distribution bar
        writer.drawOutcomeBar(
            correct = attempt.correctCount,
            wrong = attempt.wrongCount,
            skipped = attempt.unattemptedCount
        )
        writer.divider()

        // Topic-wise performance breakdown with visual progress bars
        val topicsToShow = when (format) {
            MockPdfFormat.MISTAKE_REVISION_SHEET -> {
                val weak = attempt.topicBreakdowns.filter { it.accuracyPercent < 75.0 || it.wrongCount > 0L || it.skippedCount > 0L }
                weak.ifEmpty { attempt.topicBreakdowns }
            }
            else -> attempt.topicBreakdowns
        }
        if (topicsToShow.isNotEmpty()) {
            val sectionTitle = if (format == MockPdfFormat.MISTAKE_REVISION_SHEET) {
                "Focus & Priority Topics (${topicsToShow.size})"
            } else {
                "Topic-Wise Performance Breakdown (${topicsToShow.size})"
            }
            writer.writeSectionHeader(sectionTitle)
            topicsToShow.forEach { topic ->
                writer.drawTopicProgressItem(topic)
            }
            writer.divider()
        }

        // Question-by-question breakdown (for Full Detailed Report or Mistake Revision Sheet)
        if (format != MockPdfFormat.EXECUTIVE_SCORECARD && questions.isNotEmpty()) {
            val indexedQuestions = questions.mapIndexed { idx, q ->
                val selIdx = selectedOptionIndices[idx]
                val selText = selIdx?.let { q.options.getOrNull(it) }
                val isCorrect = selIdx != null && selText != null && matchesCorrectOption(selText, q.correctAnswer, selIdx)
                Triple(idx, q, Triple(selIdx, selText, isCorrect))
            }
            val filtered = if (format == MockPdfFormat.MISTAKE_REVISION_SHEET) {
                indexedQuestions.filter { (_, _, meta) -> !meta.third }
            } else {
                indexedQuestions
            }

            val qHeader = if (format == MockPdfFormat.MISTAKE_REVISION_SHEET) {
                "Wrong & Skipped Questions for Revision (${filtered.size})"
            } else {
                "Question-by-Question Solutions (${filtered.size})"
            }
            writer.writeSectionHeader(qHeader)
            if (filtered.isEmpty()) {
                writer.writeBody("Flawless attempt! Zero wrong or skipped questions to review.")
            } else {
                filtered.forEach { (idx, q, meta) ->
                    val (selIdx, selText, isCorrect) = meta
                    val statusTag = when {
                        selIdx == null -> "SKIPPED"
                        isCorrect -> "CORRECT (+${attempt.positiveMark})"
                        else -> "WRONG (-${attempt.negativeMark})"
                    }
                    val statusColor = when {
                        selIdx == null -> Color.rgb(180, 83, 9)
                        isCorrect -> Color.rgb(5, 150, 105)
                        else -> Color.rgb(220, 38, 38)
                    }
                    writer.writeTaggedHeading(
                        heading = "Q${idx + 1} [${q.topic.ifBlank { "General" }}]: ${q.questionText}",
                        tag = statusTag,
                        tagColor = statusColor
                    )
                    if (format == MockPdfFormat.DETAILED_REPORT && q.options.isNotEmpty()) {
                        q.options.forEach { opt -> writer.writeBody("   $opt") }
                    }
                    writer.writeBody(
                        "   Your Answer: ${selText ?: "Not attempted"}   |   Correct Answer: ${q.correctAnswer}",
                        bold = !isCorrect
                    )
                    if (q.explanation.isNotBlank()) {
                        writer.writeBody("   Explanation: ${q.explanation}")
                    }
                    writer.space(7f)
                }
            }
        } else if (format == MockPdfFormat.EXECUTIVE_SCORECARD) {
            writer.writeSectionHeader("Performance Summary & Strategy")
            val verdict = when {
                attempt.accuracyPercent >= 85.0 -> "Excellent mastery! Maintain exam tempo and attempt full-length timed papers."
                attempt.accuracyPercent >= 70.0 -> "Strong accuracy. Review any remaining weak topics to push past 85%+."
                attempt.accuracyPercent >= 50.0 -> "Moderate performance. Focus on reducing negative marks and revising Moderate/Needs-Focus topics."
                else -> "Foundational revision recommended. Drill core concepts in Needs-Focus topics before retaking."
            }
            writer.writeBody(verdict)
        }

        writer.finishCurrentPage()
        val safeTitle = attempt.examTitle.replace(Regex("[^a-zA-Z0-9_]"), "_").take(26)
        val file = File(exportDir(context), "ASAP_Mock_${format.fileSuffix}_${safeTitle}_${formatTimestamp(Date())}.pdf")
        FileOutputStream(file).use { doc.writeTo(it) }
        doc.close()
        return file
    }

    fun exportMockAttemptMarkdown(
        context: Context,
        attempt: MockTestAttempt,
        questions: List<PracticeQuestionItem> = emptyList(),
        selectedOptionIndices: Map<Int, Int> = emptyMap()
    ): File {
        val md = buildString {
            appendLine("# ASAP Mock Test Score Report — ${attempt.examTitle}")
            appendLine("- **Date:** ${formatDateText(Date())}")
            appendLine("- **Net Score:** ${String.format(Locale.US, "%.2f / %.1f", attempt.scoreObtained, attempt.maxScore)}")
            appendLine("- **Accuracy:** ${String.format(Locale.US, "%.1f%%", attempt.accuracyPercent)}")
            appendLine("- **Counts:** Correct ${attempt.correctCount} | Wrong ${attempt.wrongCount} | Skipped ${attempt.unattemptedCount}")
            appendLine("- **Time Taken:** ${formatMmSs(attempt.timeTakenSeconds)} / ${formatMmSs(attempt.durationSeconds)}")
            appendLine()
            if (attempt.topicBreakdowns.isNotEmpty()) {
                appendLine("## Topic-Wise Performance Breakdown")
                attempt.topicBreakdowns.forEach { t ->
                    appendLine("- **${t.topic}:** ${String.format(Locale.US, "%.0f%%", t.accuracyPercent)} (Correct: ${t.correctCount}, Wrong: ${t.wrongCount}, Skipped: ${t.skippedCount})")
                }
                appendLine()
            }
            if (questions.isNotEmpty()) {
                appendLine("## Question-by-Question Solutions")
                questions.forEachIndexed { idx, q ->
                    val selIdx = selectedOptionIndices[idx]
                    val selText = selIdx?.let { q.options.getOrNull(it) } ?: "Skipped"
                    appendLine("### Q${idx + 1} (${q.topic.ifBlank { "General" }})")
                    appendLine(q.questionText)
                    appendLine("- Your Answer: $selText")
                    appendLine("- Correct Answer: ${q.correctAnswer}")
                    if (q.explanation.isNotBlank()) appendLine("- Explanation: ${q.explanation}")
                    appendLine()
                }
            }
        }
        val safeTitle = attempt.examTitle.replace(Regex("[^a-zA-Z0-9_]"), "_").take(26)
        val file = File(exportDir(context), "ASAP_Mock_${safeTitle}_${formatTimestamp(Date())}.md")
        file.writeText(md)
        return file
    }

    fun exportMockAttemptCsv(
        context: Context,
        attempt: MockTestAttempt
    ): File {
        val sb = StringBuilder()
        sb.appendLine("Topic,Total,Correct,Wrong,Skipped,AccuracyPercent")
        if (attempt.topicBreakdowns.isEmpty()) {
            sb.appendLine(
                listOf(
                    csvEsc(attempt.examTitle),
                    attempt.totalQuestions.toString(),
                    attempt.correctCount.toString(),
                    attempt.wrongCount.toString(),
                    attempt.unattemptedCount.toString(),
                    String.format(Locale.US, "%.1f", attempt.accuracyPercent)
                ).joinToString(",")
            )
        } else {
            attempt.topicBreakdowns.forEach { t ->
                sb.appendLine(
                    listOf(
                        csvEsc(t.topic),
                        t.totalCount.toString(),
                        t.correctCount.toString(),
                        t.wrongCount.toString(),
                        t.skippedCount.toString(),
                        String.format(Locale.US, "%.1f", t.accuracyPercent)
                    ).joinToString(",")
                )
            }
        }
        val safeTitle = attempt.examTitle.replace(Regex("[^a-zA-Z0-9_]"), "_").take(26)
        val file = File(exportDir(context), "ASAP_Mock_${safeTitle}_${formatTimestamp(Date())}.csv")
        file.writeText(sb.toString())
        return file
    }

    private fun formatMmSs(totalSeconds: Long): String {
        val safe = totalSeconds.coerceAtLeast(0L)
        return String.format(Locale.US, "%02d:%02d", safe / 60L, safe % 60L)
    }

    private fun matchesCorrectOption(selectedOption: String, correctAnswer: String, selectedIndex: Int): Boolean {
        val normSelected = selectedOption.trim().lowercase(Locale.US)
        val normCorrect = correctAnswer.trim().lowercase(Locale.US)
        if (normCorrect.isEmpty()) return false
        if (normSelected == normCorrect) return true
        val letter = ('a' + selectedIndex).toString()
        val matchLetter = Regex("""^(?:option\s*)?\(?([a-f])\)?(?:[\.\)\:\-\s]|$)""")
            .find(normCorrect)?.groupValues?.getOrNull(1)
        if (matchLetter != null && matchLetter == letter) return true
        val stripRegex = Regex("""^(?:[a-f][\.\)\:\-]\s*|\([a-f]\)\s*)""")
        val cleanSel = normSelected.replace(stripRegex, "").trim()
        val cleanCor = normCorrect.replace(stripRegex, "").trim()
        return cleanSel.isNotEmpty() && cleanSel == cleanCor
    }

    // 4. Exam Comparison & Analytics PDF
    fun generateComparisonPdf(
        context: Context,
        current: AnswerKeyAnalysis,
        previous: AnswerKeyAnalysis?,
        allAnalyses: List<AnswerKeyAnalysis>
    ): File {
        val doc = PdfDocument()
        val writer = PdfPageWriter(doc, "ASAP Performance Comparison & Analytics")
        writer.writeSubtitle("Generated ${formatDateText(Date())}  |  Total Tracked Exams: ${allAnalyses.size}")
        writer.space(8f)

        if (previous != null) {
            val scoreDelta = current.scoreObtained - previous.scoreObtained
            val accDelta = current.accuracyPercent - previous.accuracyPercent
            val wrongDelta = current.wrongCount - previous.wrongCount
            writer.writeSectionHeader("Head-to-Head Comparison")
            writer.writeKeyValue("Latest Exam", "${current.examTitle} (${formatDate(current.examDateEpochMs)})")
            writer.writeKeyValue("Previous Exam", "${previous.examTitle} (${formatDate(previous.examDateEpochMs)})")
            writer.writeKeyValue(
                "Score Change",
                "${String.format(Locale.US, "%+.2f", scoreDelta)} (${String.format(Locale.US, "%.2f", previous.scoreObtained)} -> ${String.format(Locale.US, "%.2f", current.scoreObtained)})"
            )
            writer.writeKeyValue(
                "Accuracy Change",
                "${String.format(Locale.US, "%+.1f%%", accDelta)} (${String.format(Locale.US, "%.1f%%", previous.accuracyPercent)} -> ${String.format(Locale.US, "%.1f%%", current.accuracyPercent)})"
            )
            writer.writeKeyValue(
                "Mistake Count Change",
                "${if (wrongDelta <= 0) "" else "+"}$wrongDelta (${previous.wrongCount} -> ${current.wrongCount} wrong)"
            )
            writer.divider()
        }

        writer.writeSectionHeader("Full Exam History")
        allAnalyses.forEachIndexed { i, item ->
            writer.writeBody(
                "${i + 1}. ${item.examTitle} (${formatDate(item.examDateEpochMs)}) — Score: ${String.format(Locale.US, "%.2f", item.scoreObtained)}/${String.format(Locale.US, "%.0f", item.maxScore)} | Accuracy: ${String.format(Locale.US, "%.1f%%", item.accuracyPercent)} | Wrong: ${item.wrongCount}"
            )
        }

        writer.finishCurrentPage()
        val file = File(exportDir(context), "ASAP_Comparison_${formatTimestamp(Date())}.pdf")
        FileOutputStream(file).use { doc.writeTo(it) }
        doc.close()
        return file
    }

    // 5. CSV Multi-Format Export
    fun exportApplicationsCsv(context: Context, applications: List<ExamApplication>): File {
        val sb = StringBuilder()
        sb.appendLine("Exam Name,Conducting Body,Category,Application ID,Status,Last Date,Admit Card Date,Exam Date,Result Date,Score,Total Marks,Percentile,Portal URL")
        applications.forEach { app ->
            sb.appendLine(
                listOf(
                    csvEsc(app.examName),
                    csvEsc(app.conductingBody),
                    csvEsc(app.categoryEnum.label),
                    csvEsc(app.applicationNumber),
                    csvEsc(app.statusEnum.label),
                    csvEsc(formatDate(app.lastDateEpochMs)),
                    csvEsc(formatDate(app.admitCardDateEpochMs)),
                    csvEsc(formatDate(app.examDateEpochMs)),
                    csvEsc(formatDate(app.resultDateEpochMs)),
                    app.scoreObtained.toString(),
                    app.totalMarks.toString(),
                    app.percentile.toString(),
                    csvEsc(app.portalUrl)
                ).joinToString(",")
            )
        }
        val file = File(exportDir(context), "ASAP_Applications_${formatTimestamp(Date())}.csv")
        file.writeText(sb.toString())
        return file
    }

    // 6. JSON Complete Backup Export
    fun exportFullJsonBackup(
        context: Context,
        applications: List<ExamApplication>,
        analyses: List<AnswerKeyAnalysis>
    ): File {
        val root = JSONObject().apply {
            put("app", "ASAP")
            put("exportedAtEpochMs", System.currentTimeMillis())
            put("applications", JSONArray().apply {
                applications.forEach { app ->
                    put(JSONObject().apply {
                        put("examName", app.examName)
                        put("conductingBody", app.conductingBody)
                        put("category", app.category)
                        put("applicationNumber", app.applicationNumber)
                        put("status", app.status)
                        put("portalUrl", app.portalUrl)
                        put("lastDateEpochMs", app.lastDateEpochMs)
                        put("admitCardDateEpochMs", app.admitCardDateEpochMs)
                        put("examDateEpochMs", app.examDateEpochMs)
                        put("resultDateEpochMs", app.resultDateEpochMs)
                        put("scoreObtained", app.scoreObtained)
                        put("totalMarks", app.totalMarks)
                        put("percentile", app.percentile)
                        put("notes", app.notes)
                    })
                }
            })
            put("analyses", JSONArray().apply {
                analyses.forEach { an ->
                    put(JSONObject().apply {
                        put("examTitle", an.examTitle)
                        put("examDateEpochMs", an.examDateEpochMs)
                        put("scoreObtained", an.scoreObtained)
                        put("maxScore", an.maxScore)
                        put("accuracyPercent", an.accuracyPercent)
                        put("correctCount", an.correctCount)
                        put("wrongCount", an.wrongCount)
                        put("unattemptedCount", an.unattemptedCount)
                        put("summary", an.summary)
                    })
                }
            })
        }
        val file = File(exportDir(context), "ASAP_Backup_${formatTimestamp(Date())}.json")
        file.writeText(root.toString(2))
        return file
    }

    // 7. Markdown Report Export
    fun exportAnalysisMarkdown(context: Context, analysis: AnswerKeyAnalysis): File {
        val md = buildString {
            appendLine("# ${analysis.examTitle} — AI Answer Key Report")
            appendLine()
            appendLine("- **Score:** ${String.format(Locale.US, "%.2f", analysis.scoreObtained)} / ${String.format(Locale.US, "%.1f", analysis.maxScore)}")
            appendLine("- **Accuracy:** ${String.format(Locale.US, "%.1f%%", analysis.accuracyPercent)}")
            appendLine("- **Breakdown:** ${analysis.correctCount} Correct | ${analysis.wrongCount} Wrong | ${analysis.unattemptedCount} Unattempted")
            appendLine()
            appendLine("## Summary")
            appendLine(analysis.summary)
            appendLine()
            appendLine("## Weak Topics")
            analysis.weakTopics.forEach { t ->
                appendLine("- **[${t.severity}] ${t.topic}** (${String.format(Locale.US, "%.0f%%", t.accuracyPercent)}): ${t.recommendation}")
            }
            appendLine()
            appendLine("## Wrong Questions & Solutions")
            analysis.wrongQuestions.forEach { q ->
                appendLine("### Q${q.questionNumber} (${q.topic})")
                appendLine("${q.questionText}")
                appendLine("- Your Answer: `${q.userAnswer}` | Official Answer: `${q.correctAnswer}`")
                appendLine("- Explanation: ${q.explanation}")
                appendLine()
            }
        }
        val file = File(exportDir(context), "ASAP_Report_${formatTimestamp(Date())}.md")
        file.writeText(md)
        return file
    }

    // 8. Batch Google Calendar (.ics) Export for all Deadlines
    fun exportCalendarIcs(context: Context, applications: List<ExamApplication>): File {
        val icsFmt = SimpleDateFormat("yyyyMMdd'T'HHmmss'Z'", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }
        val sb = StringBuilder()
        sb.appendLine("BEGIN:VCALENDAR")
        sb.appendLine("VERSION:2.0")
        sb.appendLine("PRODID:-//ASAP Exam Planner//EN")

        fun addEvent(uid: String, summary: String, epochMs: Long, description: String) {
            if (epochMs <= 0L) return
            val start = icsFmt.format(Date(epochMs))
            val end = icsFmt.format(Date(epochMs + 3600_000L))
            sb.appendLine("BEGIN:VEVENT")
            sb.appendLine("UID:$uid@asap.app")
            sb.appendLine("DTSTAMP:${icsFmt.format(Date())}")
            sb.appendLine("DTSTART:$start")
            sb.appendLine("DTEND:$end")
            sb.appendLine("SUMMARY:$summary")
            sb.appendLine("DESCRIPTION:$description")
            sb.appendLine("END:VEVENT")
        }

        applications.forEach { app ->
            val desc = "App ID: ${app.applicationNumber.ifBlank { "N/A" }} | Portal: ${app.portalUrl.ifBlank { "N/A" }}"
            addEvent("${app.id}-last", "[ASAP] Last Date: ${app.examName}", app.lastDateEpochMs, desc)
            addEvent("${app.id}-admit", "[ASAP] Admit Card: ${app.examName}", app.admitCardDateEpochMs, desc)
            addEvent("${app.id}-exam", "[ASAP] Exam Day: ${app.examName}", app.examDateEpochMs, desc)
            addEvent("${app.id}-result", "[ASAP] Result Date: ${app.examName}", app.resultDateEpochMs, desc)
        }
        sb.appendLine("END:VCALENDAR")
        val file = File(exportDir(context), "ASAP_Exam_Calendar_${formatTimestamp(Date())}.ics")
        file.writeText(sb.toString())
        return file
    }

    private fun csvEsc(value: String): String {
        val escaped = value.replace("\"", "\"\"").replace("\n", " ")
        return "\"$escaped\""
    }

    private fun formatDate(epochMs: Long): String =
        if (epochMs > 0L) formatDateText(Date(epochMs)) else "—"

    private class PdfPageWriter(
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
            canvas.drawText("ASAP Exam Companion  •  Page $pageNumber", MARGIN, PAGE_HEIGHT - 20f, footerPaint)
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

        fun drawScoreSummaryCard(
            netScoreText: String,
            accuracyText: String,
            scoreRatioText: String,
            timeTakenText: String,
            topicsText: String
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
                textSize = 9f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            }
            val valuePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(15, 23, 42)
                textSize = 15f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            }
            val accentValuePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(29, 78, 216)
                textSize = 15f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            }

            val colW = CONTENT_WIDTH / 3f
            canvas.drawText("NET SCORE", MARGIN + 12f, y + 20f, labelPaint)
            canvas.drawText(netScoreText, MARGIN + 12f, y + 39f, accentValuePaint)
            canvas.drawText(scoreRatioText, MARGIN + 12f, y + 54f, subtitlePaint)

            canvas.drawText("ACCURACY", MARGIN + colW + 12f, y + 20f, labelPaint)
            canvas.drawText(accuracyText, MARGIN + colW + 12f, y + 39f, valuePaint)
            canvas.drawText("Time: $timeTakenText", MARGIN + colW + 12f, y + 54f, subtitlePaint)

            canvas.drawText("TOPICS", MARGIN + (colW * 2f) + 12f, y + 20f, labelPaint)
            canvas.drawText(topicsText.take(26), MARGIN + (colW * 2f) + 12f, y + 39f, boldBodyPaint)

            y += 88f
        }

        fun drawOutcomeBar(correct: Long, wrong: Long, skipped: Long) {
            ensureSpace(34f)
            val canvas = currentPage?.canvas ?: return
            val total = (correct + wrong + skipped).coerceAtLeast(1L).toFloat()
            val barH = 10f
            val trackRect = RectF(MARGIN, y, PAGE_WIDTH - MARGIN, y + barH)
            val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(226, 232, 240) }
            canvas.drawRoundRect(trackRect, 5f, 5f, trackPaint)

            var cursorX = MARGIN
            val segments = listOf(
                correct to Color.rgb(16, 185, 129),
                wrong to Color.rgb(239, 68, 68),
                skipped to Color.rgb(245, 158, 11)
            )
            segments.forEach { (count, col) ->
                if (count > 0L) {
                    val segW = (count / total) * CONTENT_WIDTH
                    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = col }
                    canvas.drawRect(cursorX, y, cursorX + segW, y + barH, paint)
                    cursorX += segW
                }
            }
            y += barH + 14f
            canvas.drawText(
                "Correct: $correct    |    Wrong: $wrong    |    Skipped: $skipped    |    Total: ${correct + wrong + skipped}",
                MARGIN,
                y,
                subtitlePaint
            )
            y += 10f
        }

        fun drawTopicProgressItem(topic: TopicPerformanceItem) {
            ensureSpace(44f)
            val canvas = currentPage?.canvas ?: return
            val pct = topic.accuracyPercent.coerceIn(0.0, 100.0)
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

            canvas.drawText(topic.topic.take(48), MARGIN, y, boldBodyPaint)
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
                "Correct: ${topic.correctCount}  •  Wrong: ${topic.wrongCount}  •  Skipped: ${topic.skippedCount}",
                MARGIN,
                y,
                subtitlePaint
            )
            y += 12f
        }

        fun writeTaggedHeading(heading: String, tag: String, tagColor: Int) {
            ensureSpace(22f)
            val canvas = currentPage?.canvas
            val tagPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = tagColor
                textSize = 9.5f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            }
            canvas?.drawText("[$tag]", MARGIN, y, tagPaint)
            y += 13f
            writeBody(heading, bold = true)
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
