package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class ExamCategory(val label: String) {
    UPSC("UPSC"),
    SSC("SSC"),
    BANKING("Banking"),
    ENGINEERING("Engineering / GATE / JEE"),
    MEDICAL("Medical / NEET"),
    STATE_PSC("State PSC"),
    DEFENCE("Defence / CDS / NDA"),
    OTHER("Other");

    companion object {
        fun fromRaw(raw: String): ExamCategory =
            entries.firstOrNull { it.name == raw } ?: OTHER
    }
}

enum class ApplicationStatus(val label: String, val stepIndex: Int) {
    DRAFT("Draft", 0),
    APPLIED("Applied", 1),
    ADMIT_CARD_OUT("Admit Card Out", 2),
    EXAM_COMPLETED("Exam Done", 3),
    ANSWER_KEY_OUT("Answer Key Out", 4),
    RESULT_DECLARED("Result Declared", 5);

    companion object {
        fun fromRaw(raw: String): ApplicationStatus =
            entries.firstOrNull { it.name == raw } ?: APPLIED
    }
}

enum class StudyMode(val label: String) {
    POMODORO("Pomodoro 50/10"),
    MOCK_REVIEW("Mock Review"),
    DOUBT_SOLVING("Doubt Solving"),
    ACCOUNTABILITY("Accountability");

    companion object {
        fun fromRaw(raw: String): StudyMode =
            entries.firstOrNull { it.name == raw } ?: POMODORO
    }
}

enum class AvailabilityStatus(val label: String) {
    ONLINE("Online Now"),
    IN_SESSION("In Focus Session"),
    OFFLINE("Offline");

    companion object {
        fun fromRaw(raw: String): AvailabilityStatus =
            entries.firstOrNull { it.name == raw } ?: ONLINE
    }
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val email: String = "",
    val targetExam: String = "",
    val dailyGoalMinutes: Long = 120L,
    val streakDays: Long = 1L,
    val lastBackupEpochMs: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ExamApplication(
    @DocumentId val id: String = "",
    val userId: String = "",
    val examName: String = "",
    val conductingBody: String = "",
    val category: String = ExamCategory.OTHER.name,
    val applicationNumber: String = "",
    val loginPassword: String = "",
    val portalUrl: String = "",
    val status: String = ApplicationStatus.APPLIED.name,
    val lastDateEpochMs: Long = 0L,
    val admitCardDateEpochMs: Long = 0L,
    val examDateEpochMs: Long = 0L,
    val resultDateEpochMs: Long = 0L,
    val answerKeyNotes: String = "",
    val resultSummary: String = "",
    val scoreObtained: Double = 0.0,
    val totalMarks: Double = 100.0,
    val percentile: Double = 0.0,
    val questionPaperTitle: String = "",
    val questionPaperUri: String = "",
    val admitCardTitle: String = "",
    val admitCardUri: String = "",
    val notes: String = "",
    val alertsEnabled: Boolean = true,
    val calendarSynced: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val categoryEnum: ExamCategory get() = ExamCategory.fromRaw(category)
    val statusEnum: ApplicationStatus get() = ApplicationStatus.fromRaw(status)
}

@Keep
@IgnoreExtraProperties
data class WeakTopicItem(
    val topic: String = "",
    val accuracyPercent: Double = 0.0,
    val severity: String = "MEDIUM",
    val recommendation: String = ""
) {
    fun toMap(): Map<String, Any> = mapOf(
        "topic" to topic.take(120),
        "accuracyPercent" to accuracyPercent.coerceIn(0.0, 100.0),
        "severity" to severity.take(20),
        "recommendation" to recommendation.take(400)
    )
}

@Keep
@IgnoreExtraProperties
data class WrongQuestionItem(
    val questionNumber: Long = 0L,
    val questionText: String = "",
    val userAnswer: String = "",
    val correctAnswer: String = "",
    val topic: String = "",
    val explanation: String = ""
) {
    fun toMap(): Map<String, Any> = mapOf(
        "questionNumber" to questionNumber,
        "questionText" to questionText.take(500),
        "userAnswer" to userAnswer.take(80),
        "correctAnswer" to correctAnswer.take(80),
        "topic" to topic.take(120),
        "explanation" to explanation.take(800)
    )
}

@Keep
@IgnoreExtraProperties
data class PracticeQuestionItem(
    val questionNumber: Long = 0L,
    val topic: String = "",
    val questionText: String = "",
    val options: List<String> = emptyList(),
    val correctAnswer: String = "",
    val explanation: String = ""
) {
    fun toMap(): Map<String, Any> = mapOf(
        "questionNumber" to questionNumber,
        "topic" to topic.take(120),
        "questionText" to questionText.take(500),
        "options" to options.take(6).map { it.take(160) },
        "correctAnswer" to correctAnswer.take(80),
        "explanation" to explanation.take(600)
    )
}

@Keep
@IgnoreExtraProperties
data class AnswerKeyAnalysis(
    @DocumentId val id: String = "",
    val userId: String = "",
    val applicationId: String = "",
    val examTitle: String = "",
    val examDateEpochMs: Long = 0L,
    val positiveMark: Double = 2.0,
    val negativeMark: Double = 0.5,
    val totalQuestions: Long = 0L,
    val correctCount: Long = 0L,
    val wrongCount: Long = 0L,
    val unattemptedCount: Long = 0L,
    val scoreObtained: Double = 0.0,
    val maxScore: Double = 100.0,
    val accuracyPercent: Double = 0.0,
    val summary: String = "",
    val weakTopics: List<WeakTopicItem> = emptyList(),
    val wrongQuestions: List<WrongQuestionItem> = emptyList(),
    val practiceQuestions: List<PracticeQuestionItem> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class StudyProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val targetExam: String = "",
    val currentSubject: String = "",
    val studyMode: String = StudyMode.POMODORO.name,
    val availabilityStatus: String = AvailabilityStatus.ONLINE.name,
    val bio: String = "",
    val streakDays: Long = 1L,
    val publicVisible: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val studyModeEnum: StudyMode get() = StudyMode.fromRaw(studyMode)
    val availabilityEnum: AvailabilityStatus get() = AvailabilityStatus.fromRaw(availabilityStatus)
}

@Keep
@IgnoreExtraProperties
data class StudyRoom(
    @DocumentId val id: String = "",
    val creatorId: String = "",
    val roomTitle: String = "",
    val targetExam: String = "",
    val currentTopic: String = "",
    val memberUids: List<String> = emptyList(),
    val memberNames: List<String> = emptyList(),
    val roomStatus: String = "ACTIVE",
    val focusMinutes: Long = 50L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class StudyMessage(
    @DocumentId val id: String = "",
    val roomId: String = "",
    val senderId: String = "",
    val senderName: String = "",
    val text: String = "",
    val messageType: String = "CHAT",
    val memberUids: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null
)

enum class StudyResourceType(val label: String) {
    NOTE("Study Note"),
    FORMULA("Formula / Fact"),
    LINK("Web Resource"),
    PDF_LINK("PDF Link"),
    MOCK_TIP("Mock Tip");

    companion object {
        fun fromRaw(raw: String): StudyResourceType =
            entries.firstOrNull { it.name == raw } ?: NOTE
    }
}

@Keep
@IgnoreExtraProperties
data class StudyResource(
    @DocumentId val id: String = "",
    val roomId: String = "",
    val senderId: String = "",
    val senderName: String = "",
    val title: String = "",
    val resourceType: String = StudyResourceType.NOTE.name,
    val contentOrUrl: String = "",
    val memberUids: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null
) {
    val resourceTypeEnum: StudyResourceType get() = StudyResourceType.fromRaw(resourceType)
}

enum class ChapterStatus(val label: String) {
    NOT_STARTED("To Do"),
    IN_PROGRESS("Studying"),
    COMPLETED("Completed"),
    REVISED("Revised");

    val isDone: Boolean get() = this == COMPLETED || this == REVISED

    companion object {
        fun fromRaw(raw: String): ChapterStatus =
            entries.firstOrNull { it.name == raw } ?: NOT_STARTED
    }
}

enum class ChapterPriority(val label: String) {
    HIGH("High"),
    MEDIUM("Medium"),
    LOW("Low");

    companion object {
        fun fromRaw(raw: String): ChapterPriority =
            entries.firstOrNull { it.name == raw } ?: MEDIUM
    }
}

@Keep
@IgnoreExtraProperties
data class SyllabusChapter(
    @DocumentId val id: String = "",
    val userId: String = "",
    val examName: String = "",
    val subject: String = "",
    val chapterTitle: String = "",
    val status: String = ChapterStatus.NOT_STARTED.name,
    val priority: String = ChapterPriority.MEDIUM.name,
    val notes: String = "",
    val completed: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val statusEnum: ChapterStatus get() = ChapterStatus.fromRaw(status)
    val priorityEnum: ChapterPriority get() = ChapterPriority.fromRaw(priority)
}

@Keep
@IgnoreExtraProperties
data class FlashcardItem(
    val front: String = "",
    val back: String = "",
    val topic: String = "",
    val difficulty: String = "MEDIUM",
    val mastered: Boolean = false
) {
    fun toMap(): Map<String, Any> = mapOf(
        "front" to front.take(400),
        "back" to back.take(800),
        "topic" to topic.take(100),
        "difficulty" to difficulty.take(20),
        "mastered" to mastered
    )
}

@Keep
@IgnoreExtraProperties
data class FlashcardDeck(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val subject: String = "",
    val sourceSnippet: String = "",
    val cards: List<FlashcardItem> = emptyList(),
    val masteredCount: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class TopicPerformanceItem(
    val topic: String = "",
    val totalCount: Long = 0L,
    val correctCount: Long = 0L,
    val wrongCount: Long = 0L,
    val skippedCount: Long = 0L,
    val accuracyPercent: Double = 0.0
) {
    fun toMap(): Map<String, Any> = mapOf(
        "topic" to topic.take(120),
        "totalCount" to totalCount.coerceIn(0L, 200L),
        "correctCount" to correctCount.coerceIn(0L, 200L),
        "wrongCount" to wrongCount.coerceIn(0L, 200L),
        "skippedCount" to skippedCount.coerceIn(0L, 200L),
        "accuracyPercent" to accuracyPercent.coerceIn(0.0, 100.0)
    )
}

@Keep
@IgnoreExtraProperties
data class MockTestAttempt(
    @DocumentId val id: String = "",
    val userId: String = "",
    val examTitle: String = "",
    val topics: String = "",
    val durationSeconds: Long = 600L,
    val timeTakenSeconds: Long = 0L,
    val positiveMark: Double = 2.0,
    val negativeMark: Double = 0.5,
    val totalQuestions: Long = 0L,
    val correctCount: Long = 0L,
    val wrongCount: Long = 0L,
    val unattemptedCount: Long = 0L,
    val scoreObtained: Double = 0.0,
    val maxScore: Double = 0.0,
    val accuracyPercent: Double = 0.0,
    val topicBreakdowns: List<TopicPerformanceItem> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

enum class SubscriptionPlanTier(
    val displayName: String,
    val tagline: String,
    val monthlyPriceLabel: String,
    val yearlyPriceLabel: String,
    val dailyAiCredits: Int,
    val monthlyAiCredits: Int,
    val pdfStorageQuotaMb: Int,
    val maxCloudFormsLabel: String
) {
    FREE(
        displayName = "Starter Free",
        tagline = "Room local + basic cloud sync",
        monthlyPriceLabel = "₹0 / mo",
        yearlyPriceLabel = "₹0 / yr",
        dailyAiCredits = 20,
        monthlyAiCredits = 200,
        pdfStorageQuotaMb = 50,
        maxCloudFormsLabel = "Up to 5 synced exam forms"
    ),
    PRO(
        displayName = "ASAP Pro",
        tagline = "Firestore sync, 2 GB PDF Vault & Preloaded AI",
        monthlyPriceLabel = "₹149 / mo",
        yearlyPriceLabel = "₹1,199 / yr",
        dailyAiCredits = 150,
        monthlyAiCredits = 2500,
        pdfStorageQuotaMb = 2048,
        maxCloudFormsLabel = "Unlimited synced forms & prep decks"
    ),
    SCHOLAR(
        displayName = "ASAP Scholar",
        tagline = "10 GB PDF Vault & Priority Preloaded AI",
        monthlyPriceLabel = "₹299 / mo",
        yearlyPriceLabel = "₹2,399 / yr",
        dailyAiCredits = 500,
        monthlyAiCredits = 10000,
        pdfStorageQuotaMb = 10240,
        maxCloudFormsLabel = "Unlimited cloud sync + priority backup"
    );

    companion object {
        fun fromRaw(raw: String): SubscriptionPlanTier =
            entries.firstOrNull { it.name == raw } ?: FREE
    }
}

enum class BillingCycle(val label: String) {
    MONTHLY("Monthly"),
    YEARLY("Yearly (Save 33%)");

    companion object {
        fun fromRaw(raw: String): BillingCycle =
            entries.firstOrNull { it.name == raw } ?: MONTHLY
    }
}

@Keep
@IgnoreExtraProperties
data class UserSubscription(
    @DocumentId val id: String = "current",
    val userId: String = "",
    val planTier: String = SubscriptionPlanTier.FREE.name,
    val billingCycle: String = BillingCycle.MONTHLY.name,
    val status: String = "ACTIVE",
    val preloadedAiEnabled: Boolean = true,
    val dailyAiCredits: Long = SubscriptionPlanTier.FREE.dailyAiCredits.toLong(),
    val monthlyAiCredits: Long = SubscriptionPlanTier.FREE.monthlyAiCredits.toLong(),
    val pdfStorageQuotaMb: Long = SubscriptionPlanTier.FREE.pdfStorageQuotaMb.toLong(),
    val pdfStorageUsedBytes: Long = 0L,
    val renewAtEpochMs: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val tierEnum: SubscriptionPlanTier get() = SubscriptionPlanTier.fromRaw(planTier)
    val billingCycleEnum: BillingCycle get() = BillingCycle.fromRaw(billingCycle)
}

enum class PdfVaultCategory(val label: String) {
    ADMIT_CARD("Admit Card"),
    QUESTION_PAPER("Question Paper"),
    ANSWER_KEY("Answer Key"),
    RESULT_REPORT("Result Report"),
    NOTES("Study Notes");

    companion object {
        fun fromRaw(raw: String): PdfVaultCategory =
            entries.firstOrNull { it.name == raw } ?: NOTES
    }
}

@Keep
@IgnoreExtraProperties
data class CloudPdfDocument(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val category: String = PdfVaultCategory.NOTES.name,
    val examName: String = "",
    val sizeBytes: Long = 0L,
    val payloadBase64: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val categoryEnum: PdfVaultCategory get() = PdfVaultCategory.fromRaw(category)
}

object CommunityExamCategories {
    val PRESETS: List<String> = listOf(
        "UPSC CSE",
        "GATE CS",
        "SSC CGL",
        "NEET UG",
        "JEE Main",
        "Banking PO",
        "CAT",
        "State PSC",
        "General"
    )

    fun inferFromTitle(title: String): String {
        val lower = title.lowercase()
        return when {
            "upsc" in lower || "ias" in lower || "civil" in lower -> "UPSC CSE"
            "gate" in lower -> "GATE CS"
            "ssc" in lower || "cgl" in lower || "chsl" in lower -> "SSC CGL"
            "neet" in lower -> "NEET UG"
            "jee" in lower || "iit" in lower -> "JEE Main"
            "ibps" in lower || "sbi" in lower || "bank" in lower || "rbi" in lower -> "Banking PO"
            "cat" in lower || "mba" in lower -> "CAT"
            "psc" in lower || "state" in lower -> "State PSC"
            else -> "General"
        }
    }
}

@Keep
@IgnoreExtraProperties
data class CommunityMockTest(
    @DocumentId val id: String = "",
    val creatorId: String = "",
    val creatorName: String = "",
    val creatorPlanTier: String = SubscriptionPlanTier.PRO.name,
    val examCategory: String = "General",
    val examTitle: String = "",
    val topics: String = "",
    val durationSeconds: Long = 600L,
    val positiveMark: Double = 2.0,
    val negativeMark: Double = 0.5,
    val questionCount: Long = 0L,
    val questions: List<PracticeQuestionItem> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class TestLeaderboardEntry(
    @DocumentId val id: String = "",
    val testId: String = "",
    val userId: String = "",
    val aspirantName: String = "",
    val examCategory: String = "General",
    val scoreObtained: Double = 0.0,
    val maxScore: Double = 0.0,
    val accuracyPercent: Double = 0.0,
    val correctCount: Long = 0L,
    val wrongCount: Long = 0L,
    val unattemptedCount: Long = 0L,
    val timeTakenSeconds: Long = 0L,
    val attemptCount: Long = 1L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CloudDailyQuizAttempt(
    @DocumentId val id: String = "",
    val userId: String = "",
    val dateKey: String = "",
    val questionId: String = "",
    val topic: String = "",
    val selectedOptionIndex: Long = 0L,
    val answeredCorrectly: Boolean = false,
    val hintUsed: Boolean = false,
    val attemptedAtMs: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)




