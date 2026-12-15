package com.example.ai

import android.graphics.Bitmap
import android.util.Base64
import android.util.Log
import com.example.data.AnswerKeyAnalysis
import com.example.data.DailyQuizQuestion
import com.example.data.FlashcardItem
import com.example.data.PracticeQuestionItem
import com.example.data.WeakTopicItem
import com.example.data.WrongQuestionItem
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale

private const val TAG = "AnswerKeyAiService"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

data class UploadedAnswerKeyDocument(
    val fileName: String,
    val mimeType: String,
    val bytes: ByteArray
)

class AnswerKeyAiService {

    private val analysisSchema = Schema.obj(
        properties = mapOf(
            "totalQuestions" to Schema.integer(description = "Total questions evaluated"),
            "correctCount" to Schema.integer(description = "Number of correct answers"),
            "wrongCount" to Schema.integer(description = "Number of wrong answers"),
            "unattemptedCount" to Schema.integer(description = "Number of skipped or unattempted questions"),
            "scoreObtained" to Schema.double(description = "Net score calculated using positiveMark and negativeMark"),
            "maxScore" to Schema.double(description = "Maximum possible score for evaluated questions"),
            "accuracyPercent" to Schema.double(description = "Accuracy percentage between 0 and 100"),
            "summary" to Schema.string(description = "Concise 2-4 sentence diagnostic summary with actionable exam strategy"),
            "weakTopics" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "topic" to Schema.string(description = "Topic or chapter name"),
                        "accuracyPercent" to Schema.double(description = "Estimated topic accuracy 0..100"),
                        "severity" to Schema.enumeration(
                            values = listOf("HIGH", "MEDIUM", "LOW"),
                            description = "Priority level of weakness"
                        ),
                        "recommendation" to Schema.string(description = "Targeted study tip")
                    )
                ),
                description = "Weak topics identified from wrong/unattempted questions"
            ),
            "wrongQuestions" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "questionNumber" to Schema.integer(description = "Question number"),
                        "questionText" to Schema.string(description = "Question stem or concise summary"),
                        "userAnswer" to Schema.string(description = "Candidate's marked answer"),
                        "correctAnswer" to Schema.string(description = "Official answer key correct option/value"),
                        "topic" to Schema.string(description = "Topic/subject of the question"),
                        "explanation" to Schema.string(description = "Clear step-by-step solution explaining why the official answer is right")
                    )
                ),
                description = "All incorrect questions with correct answers and explanations"
            ),
            "practiceQuestions" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "questionNumber" to Schema.integer(description = "Practice question number starting at 1"),
                        "topic" to Schema.string(description = "Weak topic being drilled"),
                        "questionText" to Schema.string(description = "Exam-style practice question"),
                        "options" to Schema.array(
                            items = Schema.string(),
                            description = "4 answer choices labeled A, B, C, D"
                        ),
                        "correctAnswer" to Schema.string(description = "Correct option label and answer"),
                        "explanation" to Schema.string(description = "Brief solution explanation")
                    )
                ),
                description = "5 targeted MCQ practice questions focusing on the candidate's weak topics"
            )
        )
    )

    private val practiceBankSchema = Schema.obj(
        properties = mapOf(
            "questions" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "questionNumber" to Schema.integer(description = "Question number starting at 1"),
                        "topic" to Schema.string(description = "Sub-topic"),
                        "questionText" to Schema.string(description = "Competitive exam question"),
                        "options" to Schema.array(
                            items = Schema.string(),
                            description = "4 answer choices labeled A, B, C, D"
                        ),
                        "correctAnswer" to Schema.string(description = "Correct option"),
                        "explanation" to Schema.string(description = "Concise explanation")
                    )
                ),
                description = "Generated practice questions"
            )
        )
    )

    private fun analysisConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = analysisSchema
        maxOutputTokens = 8192
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private fun practiceConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = practiceBankSchema
        maxOutputTokens = 8192
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val primaryAnalysisModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = analysisConfig(ThinkingLevel.LOW)
        )
    }

    private val fallbackAnalysisModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = analysisConfig(ThinkingLevel.MINIMAL)
        )
    }

    private val flashcardSchema = Schema.obj(
        properties = mapOf(
            "cards" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "front" to Schema.string(description = "Concise exam-style question, term, or prompt for the front of the card"),
                        "back" to Schema.string(description = "Clear, high-yield answer, formula, or memory cue for the back of the card"),
                        "topic" to Schema.string(description = "Short sub-topic label"),
                        "difficulty" to Schema.enumeration(
                            values = listOf("EASY", "MEDIUM", "HARD"),
                            description = "Card difficulty level"
                        )
                    )
                ),
                description = "Interactive revision flashcards extracted from the study notes"
            )
        )
    )

    private fun flashcardConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = flashcardSchema
        maxOutputTokens = 8192
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val dailyQuizSchema = Schema.obj(
        properties = mapOf(
            "questions" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "topic" to Schema.string(description = "Primary topic label (e.g. Polity, Economy, Quant, Algorithms)"),
                        "subTopic" to Schema.string(description = "Specific sub-topic"),
                        "difficulty" to Schema.enumeration(
                            values = listOf("EASY", "MEDIUM", "HARD"),
                            description = "Difficulty tier"
                        ),
                        "questionText" to Schema.string(description = "Exam-style multiple-choice question"),
                        "options" to Schema.array(
                            items = Schema.string(),
                            description = "Exactly 4 concise answer options without A/B/C/D prefix"
                        ),
                        "correctIndex" to Schema.integer(description = "Zero-based index (0, 1, 2, or 3) of the correct option"),
                        "hint" to Schema.string(description = "Helpful instant hint or elimination clue without directly stating the answer letter"),
                        "explanation" to Schema.string(description = "Clear, concise concept explanation")
                    )
                ),
                description = "Daily practice quiz questions with instant hints"
            )
        )
    )

    private fun dailyQuizConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = dailyQuizSchema
        maxOutputTokens = 8192
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val primaryPracticeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = practiceConfig(ThinkingLevel.LOW)
        )
    }

    private val fallbackPracticeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = practiceConfig(ThinkingLevel.MINIMAL)
        )
    }

    private val primaryDailyQuizModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = dailyQuizConfig(ThinkingLevel.LOW)
        )
    }

    private val fallbackDailyQuizModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = dailyQuizConfig(ThinkingLevel.MINIMAL)
        )
    }

    private val primaryFlashcardModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = flashcardConfig(ThinkingLevel.LOW)
        )
    }

    private val fallbackFlashcardModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = flashcardConfig(ThinkingLevel.MINIMAL)
        )
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) throw e
            Log.w(TAG, "Primary model hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    suspend fun analyzeAnswerKey(
        examTitle: String,
        applicationId: String,
        positiveMark: Double,
        negativeMark: Double,
        userResponsesText: String,
        officialKeyText: String,
        questionContextText: String,
        attachedBitmap: Bitmap? = null,
        attachedDocument: UploadedAnswerKeyDocument? = null,
        customApiKeyOverride: String? = null,
        onStatusProgress: (String) -> Unit = {}
    ): AnswerKeyAnalysis {
        val promptText = buildString {
            appendLine("You are an expert competitive exam analyst for ASAP.")
            appendLine("Scan and analyze the candidate's responses against the uploaded or pasted official answer key accurately.")
            appendLine("Exam: $examTitle")
            appendLine("Marking scheme: +$positiveMark per correct answer, -$negativeMark per wrong answer, 0 for unattempted.")
            if (attachedDocument != null) {
                appendLine("Attached Answer Key Document: ${attachedDocument.fileName} (${attachedDocument.mimeType}) — extract all questions, candidate responses, and official key entries visible in this uploaded document.")
            }
            if (attachedBitmap != null) {
                appendLine("Attached OMR / Answer Sheet Photo provided — scan all marked answers and official key entries visible in the image.")
            }
            appendLine()
            if (questionContextText.isNotBlank()) {
                appendLine("QUESTION PAPER / TOPIC CONTEXT:")
                appendLine(questionContextText.take(6000))
                appendLine()
            }
            appendLine("CANDIDATE RESPONSES:")
            appendLine(userResponsesText.ifBlank { "(Scan candidate responses from attached PDF/image if provided)" }.take(4000))
            appendLine()
            appendLine("OFFICIAL ANSWER KEY:")
            appendLine(officialKeyText.ifBlank { "(Scan official answer key from attached PDF/image or infer carefully from the question sheet)" }.take(4000))
            appendLine()
            appendLine("Requirements:")
            appendLine("1. Compare every question strictly. Compute exact totalQuestions, correctCount, wrongCount, unattemptedCount, scoreObtained, maxScore, accuracyPercent.")
            appendLine("2. Automatically identify and list EVERY incorrect answer in wrongQuestions with clear topic tagging, marked vs official answer, and concise step-by-step explanation.")
            appendLine("3. Group mistakes into weakTopics sorted from highest severity to lowest (HIGH, MEDIUM, LOW) with accurate accuracyPercent and actionable study recommendations.")
            appendLine("4. Generate 5 high-yield exam-style practiceQuestions specifically targeting the identified weakTopics.")
            if (!customApiKeyOverride.isNullOrBlank()) {
                appendLine("Return ONLY valid JSON with keys: totalQuestions, correctCount, wrongCount, unattemptedCount, scoreObtained, maxScore, accuracyPercent, summary, weakTopics (array of {topic, accuracyPercent, severity, recommendation}), wrongQuestions (array of {questionNumber, questionText, userAnswer, correctAnswer, topic, explanation}), practiceQuestions (array of {questionNumber, topic, questionText, options, correctAnswer, explanation}).")
            }
        }

        val jsonString = if (!customApiKeyOverride.isNullOrBlank()) {
            onStatusProgress("Scanning answer key via your active Gemini API Key...")
            generateJsonWithCustomApiKey(customApiKeyOverride, promptText, attachedBitmap, attachedDocument)
        } else {
            val inputContent = content {
                if (attachedBitmap != null) {
                    image(attachedBitmap)
                }
                if (attachedDocument != null) {
                    inlineData(attachedDocument.bytes, attachedDocument.mimeType)
                }
                text(promptText)
            }

            runWithFallback(
                primary = primaryAnalysisModel,
                fallback = fallbackAnalysisModel
            ) { model ->
                onStatusProgress(
                    if (attachedDocument != null || attachedBitmap != null) {
                        "Scanning uploaded answer key with Gemini AI..."
                    } else {
                        "Evaluating answer key with Gemini AI..."
                    }
                )
                val buffer = StringBuilder()
                var chunkCount = 0
                model.generateContentStream(inputContent).collect { chunk ->
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) {
                        buffer.append(delta)
                        chunkCount++
                        if (chunkCount % 4 == 0) {
                            onStatusProgress("Diagnosing weak topics & solutions (${buffer.length} chars)...")
                        }
                    }
                }
                buffer.toString()
            }
        }

        if (jsonString.isBlank()) {
            throw IllegalStateException("AI model returned an empty response. Please try again.")
        }

        val json = JSONObject(jsonString)
        val totalQ = json.optLong("totalQuestions", 0L).coerceIn(0L, 1000L)
        val correct = json.optLong("correctCount", 0L).coerceIn(0L, 1000L)
        val wrong = json.optLong("wrongCount", 0L).coerceIn(0L, 1000L)
        val unattempted = json.optLong("unattemptedCount", 0L).coerceIn(0L, 1000L)
        val score = json.optDouble("scoreObtained", correct * positiveMark - wrong * negativeMark)
            .coerceIn(-1000.0, 10000.0)
        val maxScore = json.optDouble("maxScore", totalQ * positiveMark)
            .coerceIn(0.0, 10000.0)
        val attempted = correct + wrong
        val fallbackAccuracy = if (attempted > 0) (correct.toDouble() / attempted.toDouble()) * 100.0 else 0.0
        val accuracy = json.optDouble("accuracyPercent", fallbackAccuracy).coerceIn(0.0, 100.0)
        val summary = json.optString("summary", "Analysis complete.").take(3000)

        val weakTopics = parseWeakTopics(json.optJSONArray("weakTopics"))
        val wrongQuestions = parseWrongQuestions(json.optJSONArray("wrongQuestions"))
        val practiceQuestions = parsePracticeQuestions(json.optJSONArray("practiceQuestions"))

        return AnswerKeyAnalysis(
            applicationId = applicationId,
            examTitle = examTitle.trim().take(120),
            examDateEpochMs = System.currentTimeMillis(),
            positiveMark = positiveMark,
            negativeMark = negativeMark,
            totalQuestions = totalQ,
            correctCount = correct,
            wrongCount = wrong,
            unattemptedCount = unattempted,
            scoreObtained = score,
            maxScore = maxScore,
            accuracyPercent = accuracy,
            summary = summary,
            weakTopics = weakTopics,
            wrongQuestions = wrongQuestions,
            practiceQuestions = practiceQuestions
        )
    }

    suspend fun generatePracticeQuestions(
        examTitle: String,
        topics: String,
        questionCount: Int = 8,
        customApiKeyOverride: String? = null
    ): List<PracticeQuestionItem> {
        val count = questionCount.coerceIn(3, 15)
        val prompt = buildString {
            appendLine("Generate $count high-quality competitive exam multiple-choice practice questions.")
            appendLine("Target Exam: $examTitle")
            appendLine("Focus Topics: $topics")
            appendLine("Each question must have 4 options (A, B, C, D), the exact correctAnswer, and a concise explanation.")
            if (!customApiKeyOverride.isNullOrBlank()) {
                appendLine("Return ONLY valid JSON: {\"questions\": [{\"questionNumber\": 1, \"topic\": \"...\", \"questionText\": \"...\", \"options\": [\"A. ...\", \"B. ...\", \"C. ...\", \"D. ...\"], \"correctAnswer\": \"A. ...\", \"explanation\": \"...\"}]}")
            }
        }

        val jsonString = if (!customApiKeyOverride.isNullOrBlank()) {
            generateJsonWithCustomApiKey(customApiKeyOverride, prompt, null)
        } else {
            runWithFallback(
                primary = primaryPracticeModel,
                fallback = fallbackPracticeModel
            ) { model ->
                val buffer = StringBuilder()
                model.generateContentStream(prompt).collect { chunk ->
                    buffer.append(chunk.text.orEmpty())
                }
                buffer.toString()
            }
        }

        if (jsonString.isBlank()) {
            throw IllegalStateException("AI model returned an empty question set.")
        }

        val json = JSONObject(jsonString)
        return parsePracticeQuestions(json.optJSONArray("questions"))
    }

    suspend fun generateDailyQuizQuestions(
        examTitle: String,
        focusTopics: String,
        questionCount: Int = 6,
        customApiKeyOverride: String? = null
    ): List<DailyQuizQuestion> {
        val count = questionCount.coerceIn(3, 12)
        val prompt = buildString {
            appendLine("Generate $count fresh daily practice MCQs for competitive exam preparation.")
            appendLine("Target Exam: $examTitle")
            appendLine("Topics to cover: $focusTopics")
            appendLine("Requirements:")
            appendLine("- Distribute questions cleanly across the requested topics with crisp short topic labels.")
            appendLine("- Provide exactly 4 clear options per question (do NOT prefix options with 'A.', 'B.', etc.).")
            appendLine("- Set correctIndex to 0, 1, 2, or 3 matching the right option.")
            appendLine("- Provide a genuinely helpful 'hint' that guides the aspirant's reasoning or eliminates a distractor without giving away the answer.")
            appendLine("- Provide a crisp exam-level explanation.")
            if (!customApiKeyOverride.isNullOrBlank()) {
                appendLine("Return ONLY valid JSON: {\"questions\": [{\"topic\": \"Polity\", \"subTopic\": \"Rights\", \"difficulty\": \"MEDIUM\", \"questionText\": \"...\", \"options\": [\"...\", \"...\", \"...\", \"...\"], \"correctIndex\": 1, \"hint\": \"...\", \"explanation\": \"...\"}]}")
            }
        }

        val jsonString = if (!customApiKeyOverride.isNullOrBlank()) {
            generateJsonWithCustomApiKey(customApiKeyOverride, prompt, null)
        } else {
            runWithFallback(
                primary = primaryDailyQuizModel,
                fallback = fallbackDailyQuizModel
            ) { model ->
                val buffer = StringBuilder()
                model.generateContentStream(prompt).collect { chunk ->
                    buffer.append(chunk.text.orEmpty())
                }
                buffer.toString()
            }
        }

        if (jsonString.isBlank()) {
            throw IllegalStateException("AI model returned an empty daily quiz set.")
        }

        val json = JSONObject(jsonString)
        val arr = json.optJSONArray("questions") ?: JSONArray()
        val nowStamp = System.currentTimeMillis()
        val parsed = mutableListOf<DailyQuizQuestion>()
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val qText = obj.optString("questionText").trim()
            val optsArr = obj.optJSONArray("options")
            val opts = mutableListOf<String>()
            if (optsArr != null) {
                for (j in 0 until optsArr.length()) {
                    val text = optsArr.optString(j).trim()
                        .replace(Regex("^[A-Da-d][.):\\-\\s]+"), "")
                    if (text.isNotBlank()) opts.add(text)
                }
            }
            if (qText.isBlank() || opts.size < 2) continue
            val correctIdx = obj.optInt("correctIndex", 0).coerceIn(0, opts.lastIndex)
            val diff = obj.optString("difficulty", "MEDIUM").uppercase(Locale.US).let {
                if (it in setOf("EASY", "MEDIUM", "HARD")) it else "MEDIUM"
            }
            parsed.add(
                DailyQuizQuestion(
                    id = "ai_dq_${nowStamp}_$i",
                    topic = obj.optString("topic", "General").trim().ifBlank { "General" }.take(32),
                    subTopic = obj.optString("subTopic", examTitle).trim().take(48),
                    difficulty = diff,
                    questionText = qText,
                    options = opts.take(4),
                    correctIndex = correctIdx,
                    hint = obj.optString("hint", "Focus on eliminating the two options that contradict the core principle.").trim(),
                    explanation = obj.optString("explanation", "").trim(),
                    isAiGenerated = true
                )
            )
        }
        return parsed
    }

    suspend fun generateFlashcardsFromNotes(
        deckTitle: String,
        subject: String,
        studyNotes: String,
        cardCount: Int = 8,
        customApiKeyOverride: String? = null
    ): List<FlashcardItem> {
        val count = cardCount.coerceIn(4, 20)
        val prompt = buildString {
            appendLine("You are an expert exam coach converting raw study notes into high-retention active-recall flashcards.")
            appendLine("Deck Title: $deckTitle")
            if (subject.isNotBlank()) appendLine("Subject / Exam: $subject")
            appendLine("Generate exactly $count crisp, exam-focused flashcards based strictly on these notes:")
            appendLine()
            appendLine(studyNotes.trim().take(7000))
            appendLine()
            appendLine("Guidelines:")
            appendLine("- Keep 'front' punchy (a clear active-recall question, definition prompt, or fill-in-the-blank).")
            appendLine("- Keep 'back' concise, accurate, and easy to memorize with key facts/formulas.")
            appendLine("- Tag each card with a short 'topic' and 'difficulty' (EASY, MEDIUM, HARD).")
            if (!customApiKeyOverride.isNullOrBlank()) {
                appendLine("Return ONLY valid JSON: {\"cards\": [{\"front\": \"...\", \"back\": \"...\", \"topic\": \"...\", \"difficulty\": \"MEDIUM\"}]}")
            }
        }

        val jsonString = if (!customApiKeyOverride.isNullOrBlank()) {
            generateJsonWithCustomApiKey(customApiKeyOverride, prompt, null)
        } else {
            runWithFallback(
                primary = primaryFlashcardModel,
                fallback = fallbackFlashcardModel
            ) { model ->
                val buffer = StringBuilder()
                model.generateContentStream(prompt).collect { chunk ->
                    buffer.append(chunk.text.orEmpty())
                }
                buffer.toString()
            }
        }

        if (jsonString.isBlank()) {
            throw IllegalStateException("AI model returned an empty flashcard set.")
        }

        val json = JSONObject(jsonString)
        return parseFlashcards(json.optJSONArray("cards"), subject.ifBlank { "Concept" })
    }

    suspend fun generateFlashcardsFromWeakTopics(
        analysis: AnswerKeyAnalysis,
        cardCount: Int = 8,
        customApiKeyOverride: String? = null
    ): List<FlashcardItem> {
        val targetCount = cardCount.coerceIn(4, 16)
        val weakTopicsSummary = buildString {
            if (analysis.weakTopics.isNotEmpty()) {
                appendLine("IDENTIFIED WEAK TOPICS (prioritize HIGH severity first):")
                analysis.weakTopics.take(12).forEach { wt ->
                    appendLine(
                        "- ${wt.topic} [Severity: ${wt.severity}, Accuracy: ${
                            String.format(Locale.US, "%.0f%%", wt.accuracyPercent)
                        }]${if (wt.recommendation.isNotBlank()) " — Focus: ${wt.recommendation}" else ""}"
                    )
                }
            }
            if (analysis.wrongQuestions.isNotEmpty()) {
                appendLine()
                appendLine("INCORRECT ANSWERS TO TURN INTO ACTIVE-RECALL FLASHCARDS:")
                analysis.wrongQuestions.take(12).forEach { wq ->
                    appendLine(
                        "- Q${wq.questionNumber} [${wq.topic.ifBlank { "General" }}]: ${
                            wq.questionText.ifBlank { "Missed question #${wq.questionNumber}" }
                        } | Candidate chose: ${wq.userAnswer} | Official Answer: ${wq.correctAnswer}${
                            if (wq.explanation.isNotBlank()) " | Why: ${wq.explanation}" else ""
                        }"
                    )
                }
            }
        }.trim()

        val prompt = buildString {
            appendLine("You are an elite competitive exam tutor creating targeted active-recall flashcards to fix a student's weak topics from an answer key analysis.")
            appendLine("Exam: ${analysis.examTitle}")
            appendLine("Overall Accuracy: ${String.format(Locale.US, "%.1f%%", analysis.accuracyPercent)}")
            if (analysis.summary.isNotBlank()) {
                appendLine("Diagnostic Summary: ${analysis.summary}")
            }
            appendLine()
            appendLine(weakTopicsSummary.ifBlank { "Exam revision topics for ${analysis.examTitle}" }.take(7000))
            appendLine()
            appendLine("Generate exactly $targetCount high-retention interactive flashcards that directly repair these weak topics and recurring mistakes.")
            appendLine("Guidelines:")
            appendLine("- Each 'front' must be a sharp active-recall question, misconception trap, concept contrast, or formula prompt.")
            appendLine("- Each 'back' must give the crisp correct answer, key rule/formula, and a 1-line memory cue so the mistake won't happen again.")
            appendLine("- Set 'topic' to the matching weak topic name.")
            appendLine("- Set 'difficulty' to HARD for HIGH-severity weak topics, MEDIUM for MEDIUM-severity, and EASY for quick recall facts.")
            if (!customApiKeyOverride.isNullOrBlank()) {
                appendLine("Return ONLY valid JSON: {\"cards\": [{\"front\": \"...\", \"back\": \"...\", \"topic\": \"...\", \"difficulty\": \"HARD\"}]}")
            }
        }

        val jsonString = if (!customApiKeyOverride.isNullOrBlank()) {
            generateJsonWithCustomApiKey(customApiKeyOverride, prompt, null)
        } else {
            runWithFallback(
                primary = primaryFlashcardModel,
                fallback = fallbackFlashcardModel
            ) { model ->
                val buffer = StringBuilder()
                model.generateContentStream(prompt).collect { chunk ->
                    buffer.append(chunk.text.orEmpty())
                }
                buffer.toString()
            }
        }

        if (jsonString.isBlank()) {
            throw IllegalStateException("AI model returned an empty weak-topic flashcard set.")
        }

        val json = JSONObject(jsonString)
        val defaultTopic = analysis.weakTopics.firstOrNull()?.topic?.ifBlank { analysis.examTitle } ?: analysis.examTitle
        return parseFlashcards(json.optJSONArray("cards"), defaultTopic)
    }

    private fun parseFlashcards(arr: JSONArray?, fallbackTopic: String): List<FlashcardItem> {
        if (arr == null) return emptyList()
        return (0 until arr.length().coerceAtMost(30)).mapNotNull { idx ->
            val obj = arr.optJSONObject(idx) ?: return@mapNotNull null
            val front = obj.optString("front", "").trim().take(400)
            val back = obj.optString("back", "").trim().take(800)
            if (front.isEmpty() || back.isEmpty()) return@mapNotNull null
            val diff = obj.optString("difficulty", "MEDIUM").uppercase().let {
                if (it in listOf("EASY", "MEDIUM", "HARD")) it else "MEDIUM"
            }
            FlashcardItem(
                front = front,
                back = back,
                topic = obj.optString("topic", fallbackTopic).trim().ifBlank { fallbackTopic }.take(100),
                difficulty = diff,
                mastered = false
            )
        }
    }

    private fun parseWeakTopics(arr: JSONArray?): List<WeakTopicItem> {
        if (arr == null) return emptyList()
        return (0 until arr.length().coerceAtMost(30)).mapNotNull { idx ->
            val obj = arr.optJSONObject(idx) ?: return@mapNotNull null
            WeakTopicItem(
                topic = obj.optString("topic", "General").take(120),
                accuracyPercent = obj.optDouble("accuracyPercent", 0.0).coerceIn(0.0, 100.0),
                severity = obj.optString("severity", "MEDIUM").uppercase().let {
                    if (it in listOf("HIGH", "MEDIUM", "LOW")) it else "MEDIUM"
                },
                recommendation = obj.optString("recommendation", "").take(400)
            )
        }
    }

    private fun parseWrongQuestions(arr: JSONArray?): List<WrongQuestionItem> {
        if (arr == null) return emptyList()
        return (0 until arr.length().coerceAtMost(100)).mapNotNull { idx ->
            val obj = arr.optJSONObject(idx) ?: return@mapNotNull null
            WrongQuestionItem(
                questionNumber = obj.optLong("questionNumber", (idx + 1).toLong()),
                questionText = obj.optString("questionText", "").take(500),
                userAnswer = obj.optString("userAnswer", "-").take(80),
                correctAnswer = obj.optString("correctAnswer", "-").take(80),
                topic = obj.optString("topic", "General").take(120),
                explanation = obj.optString("explanation", "").take(800)
            )
        }
    }

    private fun parsePracticeQuestions(arr: JSONArray?): List<PracticeQuestionItem> {
        if (arr == null) return emptyList()
        return (0 until arr.length().coerceAtMost(30)).mapNotNull { idx ->
            val obj = arr.optJSONObject(idx) ?: return@mapNotNull null
            val optsArr = obj.optJSONArray("options")
            val opts = if (optsArr != null) {
                (0 until optsArr.length().coerceAtMost(6)).map { optsArr.optString(it) }
            } else emptyList()
            PracticeQuestionItem(
                questionNumber = obj.optLong("questionNumber", (idx + 1).toLong()),
                topic = obj.optString("topic", "Revision").take(120),
                questionText = obj.optString("questionText", "").take(500),
                options = opts,
                correctAnswer = obj.optString("correctAnswer", "").take(80),
                explanation = obj.optString("explanation", "").take(600)
            )
        }
    }

    /**
     * Direct REST invocation using the end-user's custom Gemini API key when they explicitly
     * turn ON the Active chip in Settings -> Gemini API Key & Credits.
     */
    private suspend fun generateJsonWithCustomApiKey(
        apiKey: String,
        promptText: String,
        attachedBitmap: Bitmap?,
        attachedDocument: UploadedAnswerKeyDocument? = null
    ): String = withTimeout(FALLBACK_TIMEOUT_MS) {
        withContext(Dispatchers.IO) {
            val endpoint = URL("https://generativelanguage.googleapis.com/v1beta/models/gemini-2.5-flash:generateContent")
            val conn = (endpoint.openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 15_000
                readTimeout = 30_000
                doOutput = true
                setRequestProperty("Content-Type", "application/json; charset=UTF-8")
                setRequestProperty("x-goog-api-key", apiKey.trim())
            }
            try {
                val parts = JSONArray()
                if (attachedBitmap != null) {
                    val baos = ByteArrayOutputStream()
                    attachedBitmap.compress(Bitmap.CompressFormat.JPEG, 82, baos)
                    val b64 = Base64.encodeToString(baos.toByteArray(), Base64.NO_WRAP)
                    parts.put(
                        JSONObject().put(
                            "inline_data",
                            JSONObject()
                                .put("mime_type", "image/jpeg")
                                .put("data", b64)
                        )
                    )
                }
                if (attachedDocument != null) {
                    val docB64 = Base64.encodeToString(attachedDocument.bytes, Base64.NO_WRAP)
                    parts.put(
                        JSONObject().put(
                            "inline_data",
                            JSONObject()
                                .put("mime_type", attachedDocument.mimeType)
                                .put("data", docB64)
                        )
                    )
                }
                parts.put(JSONObject().put("text", promptText))

                val body = JSONObject()
                    .put("contents", JSONArray().put(JSONObject().put("parts", parts)))
                    .put(
                        "generationConfig",
                        JSONObject().put("responseMimeType", "application/json")
                    )

                conn.outputStream.use { os ->
                    os.write(body.toString().toByteArray(Charsets.UTF_8))
                }

                val code = conn.responseCode
                val stream = if (code in 200..299) conn.inputStream else conn.errorStream
                val rawResponse = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
                if (code !in 200..299) {
                    val errMsg = runCatching {
                        JSONObject(rawResponse).optJSONObject("error")?.optString("message")
                    }.getOrNull()
                    throw IllegalStateException(
                        errMsg?.takeIf { it.isNotBlank() }
                            ?: "Custom Gemini API key rejected (HTTP $code). Check your key or quota in Settings."
                    )
                }

                val root = JSONObject(rawResponse)
                val text = root.optJSONArray("candidates")
                    ?.optJSONObject(0)
                    ?.optJSONObject("content")
                    ?.optJSONArray("parts")
                    ?.optJSONObject(0)
                    ?.optString("text")
                    .orEmpty()
                text.trim().removePrefix("```json").removePrefix("```").removeSuffix("```").trim()
            } finally {
                conn.disconnect()
            }
        }
    }

    suspend fun verifyCustomApiKey(apiKey: String): Result<String> = withContext(Dispatchers.IO) {
        val cleanKey = apiKey.trim()
        if (cleanKey.length < 20) {
            return@withContext Result.failure(IllegalArgumentException("API key looks too short. Paste a valid Google AI Studio key."))
        }
        runCatching {
            val url = URL("https://generativelanguage.googleapis.com/v1beta/models?pageSize=1")
            val conn = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 10_000
                readTimeout = 10_000
                setRequestProperty("x-goog-api-key", cleanKey)
            }
            try {
                val code = conn.responseCode
                if (code in 200..299) {
                    "Verified! Gemini API key is valid and ready."
                } else {
                    val err = conn.errorStream?.bufferedReader()?.use { it.readText() }.orEmpty()
                    val msg = runCatching {
                        JSONObject(err).optJSONObject("error")?.optString("message")
                    }.getOrNull().orEmpty()
                    throw IllegalStateException(msg.ifBlank { "Key verification failed (HTTP $code)." })
                }
            } finally {
                conn.disconnect()
            }
        }
    }
}
