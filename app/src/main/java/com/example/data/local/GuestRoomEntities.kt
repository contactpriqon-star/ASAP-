package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.example.data.AnswerKeyAnalysis
import com.example.data.ExamApplication
import com.example.data.FlashcardDeck
import com.example.data.FlashcardItem
import com.example.data.MockTestAttempt
import com.example.data.PracticeQuestionItem
import com.example.data.StudyMessage
import com.example.data.StudyProfile
import com.example.data.StudyResource
import com.example.data.StudyRoom
import com.example.data.SyllabusChapter
import com.example.data.TopicPerformanceItem
import com.example.data.UserProfile
import com.example.data.WeakTopicItem
import com.example.data.WrongQuestionItem
import com.google.firebase.Timestamp
import org.json.JSONArray
import org.json.JSONObject
import java.util.Date

@Entity(tableName = "guest_profile")
data class GuestProfileEntity(
    @PrimaryKey val userId: String,
    val displayName: String,
    val email: String,
    val targetExam: String,
    val dailyGoalMinutes: Long,
    val streakDays: Long,
    val lastBackupEpochMs: Long,
    val createdAtMs: Long,
    val updatedAtMs: Long
)

@Entity(tableName = "guest_applications")
data class GuestApplicationEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val examName: String,
    val conductingBody: String,
    val category: String,
    val applicationNumber: String,
    val loginPassword: String,
    val portalUrl: String,
    val status: String,
    val lastDateEpochMs: Long,
    val admitCardDateEpochMs: Long,
    val examDateEpochMs: Long,
    val resultDateEpochMs: Long,
    val answerKeyNotes: String,
    val resultSummary: String,
    val scoreObtained: Double,
    val totalMarks: Double,
    val percentile: Double,
    val questionPaperTitle: String,
    val questionPaperUri: String,
    val admitCardTitle: String,
    val admitCardUri: String,
    val notes: String,
    val alertsEnabled: Boolean,
    val calendarSynced: Boolean,
    val createdAtMs: Long,
    val updatedAtMs: Long
)

@Entity(tableName = "guest_analyses")
data class GuestAnalysisEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val applicationId: String,
    val examTitle: String,
    val examDateEpochMs: Long,
    val positiveMark: Double,
    val negativeMark: Double,
    val totalQuestions: Long,
    val correctCount: Long,
    val wrongCount: Long,
    val unattemptedCount: Long,
    val scoreObtained: Double,
    val maxScore: Double,
    val accuracyPercent: Double,
    val summary: String,
    val weakTopicsJson: String,
    val wrongQuestionsJson: String,
    val practiceQuestionsJson: String,
    val createdAtMs: Long,
    val updatedAtMs: Long
)

@Entity(tableName = "guest_study_profile")
data class GuestStudyProfileEntity(
    @PrimaryKey val userId: String,
    val displayName: String,
    val targetExam: String,
    val currentSubject: String,
    val studyMode: String,
    val availabilityStatus: String,
    val bio: String,
    val streakDays: Long,
    val publicVisible: Boolean,
    val createdAtMs: Long,
    val updatedAtMs: Long
)

@Entity(tableName = "guest_study_rooms")
data class GuestStudyRoomEntity(
    @PrimaryKey val id: String,
    val creatorId: String,
    val roomTitle: String,
    val targetExam: String,
    val currentTopic: String,
    val memberUidsJson: String,
    val memberNamesJson: String,
    val roomStatus: String,
    val focusMinutes: Long,
    val createdAtMs: Long,
    val updatedAtMs: Long
)

@Entity(tableName = "guest_study_messages")
data class GuestStudyMessageEntity(
    @PrimaryKey val id: String,
    val roomId: String,
    val senderId: String,
    val senderName: String,
    val text: String,
    val messageType: String,
    val memberUidsJson: String,
    val createdAtMs: Long
)

@Entity(tableName = "guest_study_resources")
data class GuestStudyResourceEntity(
    @PrimaryKey val id: String,
    val roomId: String,
    val senderId: String,
    val senderName: String,
    val title: String,
    val resourceType: String,
    val contentOrUrl: String,
    val memberUidsJson: String,
    val createdAtMs: Long
)

@Entity(tableName = "guest_syllabus_chapters")
data class GuestSyllabusChapterEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val examName: String,
    val subject: String,
    val chapterTitle: String,
    val status: String,
    val priority: String,
    val notes: String,
    val completed: Boolean,
    val createdAtMs: Long,
    val updatedAtMs: Long
)

@Entity(tableName = "guest_flashcard_decks")
data class GuestFlashcardDeckEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val title: String,
    val subject: String,
    val sourceSnippet: String,
    val cardsJson: String,
    val masteredCount: Long,
    val createdAtMs: Long,
    val updatedAtMs: Long
)

@Entity(tableName = "guest_mock_attempts")
data class GuestMockAttemptEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val examTitle: String,
    val topics: String,
    val durationSeconds: Long,
    val timeTakenSeconds: Long,
    val positiveMark: Double,
    val negativeMark: Double,
    val totalQuestions: Long,
    val correctCount: Long,
    val wrongCount: Long,
    val unattemptedCount: Long,
    val scoreObtained: Double,
    val maxScore: Double,
    val accuracyPercent: Double,
    val topicBreakdownsJson: String,
    val createdAtMs: Long,
    val updatedAtMs: Long
)

private fun Long.toTimestampOrNull(): Timestamp? =
    if (this > 0L) Timestamp(Date(this)) else null

private fun Timestamp?.toEpochMs(fallback: Long = System.currentTimeMillis()): Long =
    this?.toDate()?.time ?: fallback

fun GuestProfileEntity.toDomain(): UserProfile = UserProfile(
    id = userId,
    userId = userId,
    displayName = displayName,
    email = email,
    targetExam = targetExam,
    dailyGoalMinutes = dailyGoalMinutes,
    streakDays = streakDays,
    lastBackupEpochMs = lastBackupEpochMs,
    createdAt = createdAtMs.toTimestampOrNull(),
    updatedAt = updatedAtMs.toTimestampOrNull()
)

fun UserProfile.toEntity(defaultUid: String): GuestProfileEntity {
    val now = System.currentTimeMillis()
    val uid = userId.ifBlank { defaultUid }
    return GuestProfileEntity(
        userId = uid,
        displayName = displayName,
        email = email,
        targetExam = targetExam,
        dailyGoalMinutes = dailyGoalMinutes,
        streakDays = streakDays,
        lastBackupEpochMs = lastBackupEpochMs,
        createdAtMs = createdAt.toEpochMs(now),
        updatedAtMs = updatedAt.toEpochMs(now)
    )
}

fun GuestApplicationEntity.toDomain(): ExamApplication = ExamApplication(
    id = id,
    userId = userId,
    examName = examName,
    conductingBody = conductingBody,
    category = category,
    applicationNumber = applicationNumber,
    loginPassword = loginPassword,
    portalUrl = portalUrl,
    status = status,
    lastDateEpochMs = lastDateEpochMs,
    admitCardDateEpochMs = admitCardDateEpochMs,
    examDateEpochMs = examDateEpochMs,
    resultDateEpochMs = resultDateEpochMs,
    answerKeyNotes = answerKeyNotes,
    resultSummary = resultSummary,
    scoreObtained = scoreObtained,
    totalMarks = totalMarks,
    percentile = percentile,
    questionPaperTitle = questionPaperTitle,
    questionPaperUri = questionPaperUri,
    admitCardTitle = admitCardTitle,
    admitCardUri = admitCardUri,
    notes = notes,
    alertsEnabled = alertsEnabled,
    calendarSynced = calendarSynced,
    createdAt = createdAtMs.toTimestampOrNull(),
    updatedAt = updatedAtMs.toTimestampOrNull()
)

fun ExamApplication.toEntity(nowMs: Long = System.currentTimeMillis()): GuestApplicationEntity =
    GuestApplicationEntity(
        id = id,
        userId = userId,
        examName = examName,
        conductingBody = conductingBody,
        category = category,
        applicationNumber = applicationNumber,
        loginPassword = loginPassword,
        portalUrl = portalUrl,
        status = status,
        lastDateEpochMs = lastDateEpochMs,
        admitCardDateEpochMs = admitCardDateEpochMs,
        examDateEpochMs = examDateEpochMs,
        resultDateEpochMs = resultDateEpochMs,
        answerKeyNotes = answerKeyNotes,
        resultSummary = resultSummary,
        scoreObtained = scoreObtained,
        totalMarks = totalMarks,
        percentile = percentile,
        questionPaperTitle = questionPaperTitle,
        questionPaperUri = questionPaperUri,
        admitCardTitle = admitCardTitle,
        admitCardUri = admitCardUri,
        notes = notes,
        alertsEnabled = alertsEnabled,
        calendarSynced = calendarSynced,
        createdAtMs = createdAt.toEpochMs(nowMs),
        updatedAtMs = updatedAt.toEpochMs(nowMs)
    )

fun GuestAnalysisEntity.toDomain(): AnswerKeyAnalysis = AnswerKeyAnalysis(
    id = id,
    userId = userId,
    applicationId = applicationId,
    examTitle = examTitle,
    examDateEpochMs = examDateEpochMs,
    positiveMark = positiveMark,
    negativeMark = negativeMark,
    totalQuestions = totalQuestions,
    correctCount = correctCount,
    wrongCount = wrongCount,
    unattemptedCount = unattemptedCount,
    scoreObtained = scoreObtained,
    maxScore = maxScore,
    accuracyPercent = accuracyPercent,
    summary = summary,
    weakTopics = GuestRoomJsonCodec.decodeWeakTopics(weakTopicsJson),
    wrongQuestions = GuestRoomJsonCodec.decodeWrongQuestions(wrongQuestionsJson),
    practiceQuestions = GuestRoomJsonCodec.decodePracticeQuestions(practiceQuestionsJson),
    createdAt = createdAtMs.toTimestampOrNull(),
    updatedAt = updatedAtMs.toTimestampOrNull()
)

fun AnswerKeyAnalysis.toEntity(nowMs: Long = System.currentTimeMillis()): GuestAnalysisEntity =
    GuestAnalysisEntity(
        id = id,
        userId = userId,
        applicationId = applicationId,
        examTitle = examTitle,
        examDateEpochMs = examDateEpochMs,
        positiveMark = positiveMark,
        negativeMark = negativeMark,
        totalQuestions = totalQuestions,
        correctCount = correctCount,
        wrongCount = wrongCount,
        unattemptedCount = unattemptedCount,
        scoreObtained = scoreObtained,
        maxScore = maxScore,
        accuracyPercent = accuracyPercent,
        summary = summary,
        weakTopicsJson = GuestRoomJsonCodec.encodeWeakTopics(weakTopics),
        wrongQuestionsJson = GuestRoomJsonCodec.encodeWrongQuestions(wrongQuestions),
        practiceQuestionsJson = GuestRoomJsonCodec.encodePracticeQuestions(practiceQuestions),
        createdAtMs = createdAt.toEpochMs(nowMs),
        updatedAtMs = updatedAt.toEpochMs(nowMs)
    )

fun GuestStudyProfileEntity.toDomain(): StudyProfile = StudyProfile(
    id = userId,
    userId = userId,
    displayName = displayName,
    targetExam = targetExam,
    currentSubject = currentSubject,
    studyMode = studyMode,
    availabilityStatus = availabilityStatus,
    bio = bio,
    streakDays = streakDays,
    publicVisible = publicVisible,
    createdAt = createdAtMs.toTimestampOrNull(),
    updatedAt = updatedAtMs.toTimestampOrNull()
)

fun GuestStudyRoomEntity.toDomain(): StudyRoom = StudyRoom(
    id = id,
    creatorId = creatorId,
    roomTitle = roomTitle,
    targetExam = targetExam,
    currentTopic = currentTopic,
    memberUids = GuestRoomJsonCodec.decodeStringList(memberUidsJson),
    memberNames = GuestRoomJsonCodec.decodeStringList(memberNamesJson),
    roomStatus = roomStatus,
    focusMinutes = focusMinutes,
    createdAt = createdAtMs.toTimestampOrNull(),
    updatedAt = updatedAtMs.toTimestampOrNull()
)

fun GuestStudyMessageEntity.toDomain(): StudyMessage = StudyMessage(
    id = id,
    roomId = roomId,
    senderId = senderId,
    senderName = senderName,
    text = text,
    messageType = messageType,
    memberUids = GuestRoomJsonCodec.decodeStringList(memberUidsJson),
    createdAt = createdAtMs.toTimestampOrNull()
)

fun GuestStudyResourceEntity.toDomain(): StudyResource = StudyResource(
    id = id,
    roomId = roomId,
    senderId = senderId,
    senderName = senderName,
    title = title,
    resourceType = resourceType,
    contentOrUrl = contentOrUrl,
    memberUids = GuestRoomJsonCodec.decodeStringList(memberUidsJson),
    createdAt = createdAtMs.toTimestampOrNull()
)

fun GuestSyllabusChapterEntity.toDomain(): SyllabusChapter = SyllabusChapter(
    id = id,
    userId = userId,
    examName = examName,
    subject = subject,
    chapterTitle = chapterTitle,
    status = status,
    priority = priority,
    notes = notes,
    completed = completed,
    createdAt = createdAtMs.toTimestampOrNull(),
    updatedAt = updatedAtMs.toTimestampOrNull()
)

fun SyllabusChapter.toEntity(nowMs: Long = System.currentTimeMillis()): GuestSyllabusChapterEntity =
    GuestSyllabusChapterEntity(
        id = id,
        userId = userId,
        examName = examName,
        subject = subject,
        chapterTitle = chapterTitle,
        status = status,
        priority = priority,
        notes = notes,
        completed = completed,
        createdAtMs = createdAt.toEpochMs(nowMs),
        updatedAtMs = updatedAt.toEpochMs(nowMs)
    )

fun GuestFlashcardDeckEntity.toDomain(): FlashcardDeck = FlashcardDeck(
    id = id,
    userId = userId,
    title = title,
    subject = subject,
    sourceSnippet = sourceSnippet,
    cards = GuestRoomJsonCodec.decodeFlashcards(cardsJson),
    masteredCount = masteredCount,
    createdAt = createdAtMs.toTimestampOrNull(),
    updatedAt = updatedAtMs.toTimestampOrNull()
)

fun FlashcardDeck.toEntity(nowMs: Long = System.currentTimeMillis()): GuestFlashcardDeckEntity =
    GuestFlashcardDeckEntity(
        id = id,
        userId = userId,
        title = title,
        subject = subject,
        sourceSnippet = sourceSnippet,
        cardsJson = GuestRoomJsonCodec.encodeFlashcards(cards),
        masteredCount = masteredCount,
        createdAtMs = createdAt.toEpochMs(nowMs),
        updatedAtMs = updatedAt.toEpochMs(nowMs)
    )

fun GuestMockAttemptEntity.toDomain(): MockTestAttempt = MockTestAttempt(
    id = id,
    userId = userId,
    examTitle = examTitle,
    topics = topics,
    durationSeconds = durationSeconds,
    timeTakenSeconds = timeTakenSeconds,
    positiveMark = positiveMark,
    negativeMark = negativeMark,
    totalQuestions = totalQuestions,
    correctCount = correctCount,
    wrongCount = wrongCount,
    unattemptedCount = unattemptedCount,
    scoreObtained = scoreObtained,
    maxScore = maxScore,
    accuracyPercent = accuracyPercent,
    topicBreakdowns = GuestRoomJsonCodec.decodeTopicBreakdowns(topicBreakdownsJson),
    createdAt = createdAtMs.toTimestampOrNull(),
    updatedAt = updatedAtMs.toTimestampOrNull()
)

fun MockTestAttempt.toEntity(nowMs: Long = System.currentTimeMillis()): GuestMockAttemptEntity =
    GuestMockAttemptEntity(
        id = id,
        userId = userId,
        examTitle = examTitle,
        topics = topics,
        durationSeconds = durationSeconds,
        timeTakenSeconds = timeTakenSeconds,
        positiveMark = positiveMark,
        negativeMark = negativeMark,
        totalQuestions = totalQuestions,
        correctCount = correctCount,
        wrongCount = wrongCount,
        unattemptedCount = unattemptedCount,
        scoreObtained = scoreObtained,
        maxScore = maxScore,
        accuracyPercent = accuracyPercent,
        topicBreakdownsJson = GuestRoomJsonCodec.encodeTopicBreakdowns(topicBreakdowns),
        createdAtMs = createdAt.toEpochMs(nowMs),
        updatedAtMs = updatedAt.toEpochMs(nowMs)
    )

object GuestRoomJsonCodec {
    fun encodeStringList(list: List<String>): String {
        val arr = JSONArray()
        list.forEach { arr.put(it) }
        return arr.toString()
    }

    fun decodeStringList(raw: String): List<String> = runCatching {
        val arr = JSONArray(raw.ifBlank { "[]" })
        (0 until arr.length()).map { arr.optString(it) }
    }.getOrDefault(emptyList())

    fun encodeWeakTopics(items: List<WeakTopicItem>): String {
        val arr = JSONArray()
        items.forEach { w ->
            arr.put(
                JSONObject().apply {
                    put("topic", w.topic)
                    put("accuracyPercent", w.accuracyPercent)
                    put("severity", w.severity)
                    put("recommendation", w.recommendation)
                }
            )
        }
        return arr.toString()
    }

    fun decodeWeakTopics(raw: String): List<WeakTopicItem> = runCatching {
        val arr = JSONArray(raw.ifBlank { "[]" })
        (0 until arr.length()).mapNotNull { i ->
            val o = arr.optJSONObject(i) ?: return@mapNotNull null
            WeakTopicItem(
                topic = o.optString("topic"),
                accuracyPercent = o.optDouble("accuracyPercent", 0.0),
                severity = o.optString("severity", "MEDIUM"),
                recommendation = o.optString("recommendation")
            )
        }
    }.getOrDefault(emptyList())

    fun encodeWrongQuestions(items: List<WrongQuestionItem>): String {
        val arr = JSONArray()
        items.forEach { q ->
            arr.put(
                JSONObject().apply {
                    put("questionNumber", q.questionNumber)
                    put("questionText", q.questionText)
                    put("userAnswer", q.userAnswer)
                    put("correctAnswer", q.correctAnswer)
                    put("topic", q.topic)
                    put("explanation", q.explanation)
                }
            )
        }
        return arr.toString()
    }

    fun decodeWrongQuestions(raw: String): List<WrongQuestionItem> = runCatching {
        val arr = JSONArray(raw.ifBlank { "[]" })
        (0 until arr.length()).mapNotNull { i ->
            val o = arr.optJSONObject(i) ?: return@mapNotNull null
            WrongQuestionItem(
                questionNumber = o.optLong("questionNumber", 0L),
                questionText = o.optString("questionText"),
                userAnswer = o.optString("userAnswer"),
                correctAnswer = o.optString("correctAnswer"),
                topic = o.optString("topic"),
                explanation = o.optString("explanation")
            )
        }
    }.getOrDefault(emptyList())

    fun encodePracticeQuestions(items: List<PracticeQuestionItem>): String {
        val arr = JSONArray()
        items.forEach { p ->
            arr.put(
                JSONObject().apply {
                    put("questionNumber", p.questionNumber)
                    put("topic", p.topic)
                    put("questionText", p.questionText)
                    put("options", JSONArray(p.options))
                    put("correctAnswer", p.correctAnswer)
                    put("explanation", p.explanation)
                }
            )
        }
        return arr.toString()
    }

    fun decodePracticeQuestions(raw: String): List<PracticeQuestionItem> = runCatching {
        val arr = JSONArray(raw.ifBlank { "[]" })
        (0 until arr.length()).mapNotNull { i ->
            val o = arr.optJSONObject(i) ?: return@mapNotNull null
            val optsArr = o.optJSONArray("options")
            val opts = if (optsArr != null) {
                (0 until optsArr.length()).map { optsArr.optString(it) }
            } else emptyList()
            PracticeQuestionItem(
                questionNumber = o.optLong("questionNumber", 0L),
                topic = o.optString("topic"),
                questionText = o.optString("questionText"),
                options = opts,
                correctAnswer = o.optString("correctAnswer"),
                explanation = o.optString("explanation")
            )
        }
    }.getOrDefault(emptyList())

    fun encodeFlashcards(items: List<FlashcardItem>): String {
        val arr = JSONArray()
        items.forEach { c ->
            arr.put(
                JSONObject().apply {
                    put("front", c.front)
                    put("back", c.back)
                    put("topic", c.topic)
                    put("difficulty", c.difficulty)
                    put("mastered", c.mastered)
                }
            )
        }
        return arr.toString()
    }

    fun decodeFlashcards(raw: String): List<FlashcardItem> = runCatching {
        val arr = JSONArray(raw.ifBlank { "[]" })
        (0 until arr.length()).mapNotNull { i ->
            val o = arr.optJSONObject(i) ?: return@mapNotNull null
            FlashcardItem(
                front = o.optString("front"),
                back = o.optString("back"),
                topic = o.optString("topic"),
                difficulty = o.optString("difficulty", "MEDIUM"),
                mastered = o.optBoolean("mastered", false)
            )
        }
    }.getOrDefault(emptyList())

    fun encodeTopicBreakdowns(items: List<TopicPerformanceItem>): String {
        val arr = JSONArray()
        items.forEach { t ->
            arr.put(
                JSONObject().apply {
                    put("topic", t.topic)
                    put("totalCount", t.totalCount)
                    put("correctCount", t.correctCount)
                    put("wrongCount", t.wrongCount)
                    put("skippedCount", t.skippedCount)
                    put("accuracyPercent", t.accuracyPercent)
                }
            )
        }
        return arr.toString()
    }

    fun decodeTopicBreakdowns(raw: String): List<TopicPerformanceItem> = runCatching {
        val arr = JSONArray(raw.ifBlank { "[]" })
        (0 until arr.length()).mapNotNull { i ->
            val o = arr.optJSONObject(i) ?: return@mapNotNull null
            TopicPerformanceItem(
                topic = o.optString("topic"),
                totalCount = o.optLong("totalCount", 0L),
                correctCount = o.optLong("correctCount", 0L),
                wrongCount = o.optLong("wrongCount", 0L),
                skippedCount = o.optLong("skippedCount", 0L),
                accuracyPercent = o.optDouble("accuracyPercent", 0.0)
            )
        }
    }.getOrDefault(emptyList())
}
