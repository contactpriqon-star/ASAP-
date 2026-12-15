package com.example.data

import android.content.Context
import android.util.Log
import com.example.data.local.AsapGuestDatabase
import com.example.data.local.GuestProfileEntity
import com.example.data.local.GuestRoomJsonCodec
import com.example.data.local.GuestStudyMessageEntity
import com.example.data.local.GuestStudyProfileEntity
import com.example.data.local.GuestStudyResourceEntity
import com.example.data.local.GuestStudyRoomEntity
import com.example.data.local.toDomain
import com.example.data.local.toEntity
import com.example.security.CredentialVaultCrypto
import com.google.firebase.Timestamp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.util.Date
import java.util.UUID

data class GuestMigrationSnapshot(
    val applications: List<ExamApplication>,
    val analyses: List<AnswerKeyAnalysis>,
    val syllabusChapters: List<SyllabusChapter>,
    val flashcardDecks: List<FlashcardDeck>,
    val mockAttempts: List<MockTestAttempt>
) {
    val isEmpty: Boolean
        get() = applications.isEmpty() &&
            analyses.isEmpty() &&
            syllabusChapters.isEmpty() &&
            flashcardDecks.isEmpty() &&
            mockAttempts.isEmpty()
}

/**
 * Room SQLite-backed local repository dedicated exclusively to Guest Mode.
 * Provides ACID transactional stability on-device (with AES-256-GCM encrypted passwords)
 * while never accessing Firebase Auth or Cloud Firestore until the guest signs in with Google.
 */
class GuestLocalRepository(context: Context) : AsapDataRepository {
    override val isGuestLocalOnly: Boolean = true

    private val appContext = context.applicationContext
    private val dao = AsapGuestDatabase.getInstance(appContext).guestDao()
    private val legacyJsonFile = File(appContext.filesDir, LEGACY_STORAGE_FILENAME)

    override fun observeUserProfile(userId: String): Flow<UserProfile?> =
        dao.observeProfile(GUEST_USER_ID).map { it?.toDomain() }

    override suspend fun ensureUserProfile(
        displayName: String,
        email: String,
        targetExam: String
    ): Result<Unit> = runCatching {
        migrateLegacyJsonIfPresent()
        val existing = dao.getProfileOnce(GUEST_USER_ID)
        if (existing == null) {
            val now = System.currentTimeMillis()
            dao.upsertProfile(
                GuestProfileEntity(
                    userId = GUEST_USER_ID,
                    displayName = displayName.trim().ifBlank { "Guest Aspirant" }.take(80),
                    email = "",
                    targetExam = targetExam.trim().take(80),
                    dailyGoalMinutes = 120L,
                    streakDays = 1L,
                    lastBackupEpochMs = 0L,
                    createdAtMs = now,
                    updatedAtMs = now
                )
            )
        }
    }

    override suspend fun updateUserProfile(
        displayName: String,
        targetExam: String,
        dailyGoalMinutes: Long,
        streakDays: Long,
        lastBackupEpochMs: Long?
    ): Result<Unit> = runCatching {
        val now = System.currentTimeMillis()
        val existing = dao.getProfileOnce(GUEST_USER_ID)
        dao.upsertProfile(
            GuestProfileEntity(
                userId = GUEST_USER_ID,
                displayName = displayName.trim().ifBlank { "Guest Aspirant" }.take(80),
                email = "",
                targetExam = targetExam.trim().take(80),
                dailyGoalMinutes = dailyGoalMinutes.coerceIn(0L, 1440L),
                streakDays = streakDays.coerceIn(0L, 10000L),
                lastBackupEpochMs = lastBackupEpochMs ?: existing?.lastBackupEpochMs ?: 0L,
                createdAtMs = existing?.createdAtMs ?: now,
                updatedAtMs = now
            )
        )
    }

    override fun observeApplications(userId: String): Flow<List<ExamApplication>> =
        dao.observeApplications().map { list -> list.map { it.toDomain() } }

    override suspend fun saveApplication(app: ExamApplication): Result<String> {
        val safeName = app.examName.trim().take(120)
        if (safeName.isEmpty()) return Result.failure(IllegalArgumentException("Exam name cannot be empty."))

        return runCatching {
            val id = app.id.ifBlank { "guest_app_${UUID.randomUUID().toString().take(12)}" }
            val nowMs = System.currentTimeMillis()
            val existing = dao.getApplicationById(id)
            val encryptedPassword = CredentialVaultCrypto.encryptSecret(app.loginPassword).take(512)
            val sanitized = app.copy(
                id = id,
                userId = GUEST_USER_ID,
                examName = safeName,
                conductingBody = app.conductingBody.trim().take(120),
                category = ExamCategory.fromRaw(app.category).name,
                applicationNumber = app.applicationNumber.trim().take(100),
                loginPassword = encryptedPassword,
                portalUrl = app.portalUrl.trim().take(300),
                status = ApplicationStatus.fromRaw(app.status).name,
                answerKeyNotes = app.answerKeyNotes.trim().take(3000),
                resultSummary = app.resultSummary.trim().take(1000),
                notes = app.notes.trim().take(2000),
                createdAt = existing?.createdAtMs?.let { Timestamp(Date(it)) } ?: Timestamp(Date(nowMs)),
                updatedAt = Timestamp(Date(nowMs))
            )
            dao.upsertApplication(sanitized.toEntity(nowMs))
            id
        }
    }

    override suspend fun updateApplicationStatus(applicationId: String, status: ApplicationStatus): Result<Unit> =
        runCatching {
            dao.updateApplicationStatus(applicationId, status.name, System.currentTimeMillis())
        }

    override suspend fun markCalendarSynced(applicationId: String): Result<Unit> =
        runCatching {
            dao.markApplicationCalendarSynced(applicationId, System.currentTimeMillis())
        }

    override suspend fun deleteApplication(applicationId: String): Result<Unit> =
        runCatching {
            dao.deleteApplication(applicationId)
        }

    override fun observeAnalyses(userId: String): Flow<List<AnswerKeyAnalysis>> =
        dao.observeAnalyses().map { list -> list.map { it.toDomain() } }

    override suspend fun saveAnalysis(analysis: AnswerKeyAnalysis): Result<String> = runCatching {
        val id = analysis.id.ifBlank { "guest_ana_${UUID.randomUUID().toString().take(12)}" }
        val nowMs = System.currentTimeMillis()
        val sanitized = analysis.copy(
            id = id,
            userId = GUEST_USER_ID,
            examTitle = analysis.examTitle.trim().ifBlank { "Exam Analysis" }.take(120),
            summary = analysis.summary.trim().take(3000),
            weakTopics = analysis.weakTopics.take(30),
            wrongQuestions = analysis.wrongQuestions.take(100),
            practiceQuestions = analysis.practiceQuestions.take(30),
            createdAt = analysis.createdAt ?: Timestamp(Date(nowMs)),
            updatedAt = Timestamp(Date(nowMs))
        )
        dao.upsertAnalysis(sanitized.toEntity(nowMs))
        id
    }

    override suspend fun deleteAnalysis(analysisId: String): Result<Unit> = runCatching {
        dao.deleteAnalysis(analysisId)
    }

    override fun observePublicStudyProfiles(userId: String): Flow<List<StudyProfile>> =
        flowOf(emptyList())

    override fun observeMyStudyProfile(userId: String): Flow<StudyProfile?> =
        dao.observeStudyProfile(GUEST_USER_ID).map { it?.toDomain() }

    override suspend fun upsertMyStudyProfile(
        displayName: String,
        targetExam: String,
        currentSubject: String,
        studyMode: StudyMode,
        availabilityStatus: AvailabilityStatus,
        bio: String,
        streakDays: Long,
        publicVisible: Boolean
    ): Result<Unit> = runCatching {
        val nowMs = System.currentTimeMillis()
        val existing = dao.getStudyProfileOnce(GUEST_USER_ID)
        dao.upsertStudyProfile(
            GuestStudyProfileEntity(
                userId = GUEST_USER_ID,
                displayName = displayName.trim().ifBlank { "Guest Aspirant" }.take(80),
                targetExam = targetExam.trim().ifBlank { "Competitive Exam" }.take(80),
                currentSubject = currentSubject.trim().take(100),
                studyMode = studyMode.name,
                availabilityStatus = availabilityStatus.name,
                bio = bio.trim().take(240),
                streakDays = streakDays.coerceIn(0L, 10000L),
                publicVisible = false,
                createdAtMs = existing?.createdAtMs ?: nowMs,
                updatedAtMs = nowMs
            )
        )
    }

    override fun observeMyStudyRooms(userId: String): Flow<List<StudyRoom>> =
        dao.observeStudyRooms().map { list -> list.map { it.toDomain() } }

    override suspend fun createStudyRoom(
        myName: String,
        partner: StudyProfile?,
        roomTitle: String,
        targetExam: String,
        topic: String,
        focusMinutes: Long
    ): Result<String> = runCatching {
        val roomId = "guest_room_${UUID.randomUUID().toString().take(12)}"
        val nowMs = System.currentTimeMillis()
        val safeName = myName.trim().ifBlank { "Guest Aspirant" }.take(80)
        val memberUidsJson = GuestRoomJsonCodec.encodeStringList(listOf(GUEST_USER_ID))
        val memberNamesJson = GuestRoomJsonCodec.encodeStringList(listOf(safeName))

        dao.upsertStudyRoom(
            GuestStudyRoomEntity(
                id = roomId,
                creatorId = GUEST_USER_ID,
                roomTitle = roomTitle.trim().ifBlank { "Solo Focus Room" }.take(120),
                targetExam = targetExam.trim().ifBlank { "Competitive Exam" }.take(80),
                currentTopic = topic.trim().take(120),
                memberUidsJson = memberUidsJson,
                memberNamesJson = memberNamesJson,
                roomStatus = "ACTIVE",
                focusMinutes = focusMinutes.coerceIn(5L, 240L),
                createdAtMs = nowMs,
                updatedAtMs = nowMs
            )
        )
        dao.insertRoomMessage(
            GuestStudyMessageEntity(
                id = "guest_msg_${UUID.randomUUID().toString().take(12)}",
                roomId = roomId,
                senderId = GUEST_USER_ID,
                senderName = safeName,
                text = "Started local focus room for ${targetExam.ifBlank { "exam prep" }}. Sign in with Google anytime to match with live partners!",
                messageType = "SYSTEM",
                memberUidsJson = memberUidsJson,
                createdAtMs = nowMs
            )
        )
        roomId
    }

    override suspend fun updateStudyRoomFocus(roomId: String, topic: String, focusMinutes: Long): Result<Unit> =
        runCatching {
            dao.updateStudyRoomFocus(
                roomId = roomId,
                topic = topic.trim().take(120),
                focusMinutes = focusMinutes.coerceIn(5L, 240L),
                updatedAtMs = System.currentTimeMillis()
            )
        }

    override suspend fun endStudyRoom(roomId: String): Result<Unit> = runCatching {
        dao.endStudyRoom(roomId, System.currentTimeMillis())
    }

    override fun observeRoomMessages(roomId: String, userId: String): Flow<List<StudyMessage>> =
        dao.observeRoomMessages(roomId).map { list -> list.map { it.toDomain() } }

    override suspend fun sendRoomMessage(
        room: StudyRoom,
        senderName: String,
        text: String,
        messageType: String
    ): Result<Unit> {
        val cleanText = text.trim().take(1000)
        if (cleanText.isEmpty()) return Result.failure(IllegalArgumentException("Message cannot be empty."))

        return runCatching {
            val nowMs = System.currentTimeMillis()
            dao.insertRoomMessage(
                GuestStudyMessageEntity(
                    id = "guest_msg_${UUID.randomUUID().toString().take(12)}",
                    roomId = room.id,
                    senderId = GUEST_USER_ID,
                    senderName = senderName.trim().ifBlank { "Guest Aspirant" }.take(80),
                    text = cleanText,
                    messageType = messageType.take(30),
                    memberUidsJson = GuestRoomJsonCodec.encodeStringList(listOf(GUEST_USER_ID)),
                    createdAtMs = nowMs
                )
            )
            dao.touchStudyRoom(room.id, nowMs)
        }
    }

    override fun observeRoomResources(roomId: String, userId: String): Flow<List<StudyResource>> =
        dao.observeRoomResources(roomId).map { list -> list.map { it.toDomain() } }

    override suspend fun shareRoomResource(
        room: StudyRoom,
        senderName: String,
        title: String,
        resourceType: StudyResourceType,
        contentOrUrl: String
    ): Result<Unit> {
        val safeTitle = title.trim().take(120)
        val safeContent = contentOrUrl.trim().take(1500)
        if (safeTitle.isEmpty() || safeContent.isEmpty()) {
            return Result.failure(IllegalArgumentException("Title and content are required."))
        }

        return runCatching {
            val nowMs = System.currentTimeMillis()
            val memberUidsJson = GuestRoomJsonCodec.encodeStringList(listOf(GUEST_USER_ID))
            dao.insertRoomResource(
                GuestStudyResourceEntity(
                    id = "guest_res_${UUID.randomUUID().toString().take(12)}",
                    roomId = room.id,
                    senderId = GUEST_USER_ID,
                    senderName = senderName.trim().ifBlank { "Guest Aspirant" }.take(80),
                    title = safeTitle,
                    resourceType = resourceType.name,
                    contentOrUrl = safeContent,
                    memberUidsJson = memberUidsJson,
                    createdAtMs = nowMs
                )
            )
            dao.insertRoomMessage(
                GuestStudyMessageEntity(
                    id = "guest_msg_${UUID.randomUUID().toString().take(12)}",
                    roomId = room.id,
                    senderId = GUEST_USER_ID,
                    senderName = senderName.trim().ifBlank { "Guest Aspirant" }.take(80),
                    text = "Saved ${resourceType.label}: $safeTitle",
                    messageType = "RESOURCE",
                    memberUidsJson = memberUidsJson,
                    createdAtMs = nowMs
                )
            )
            dao.touchStudyRoom(room.id, nowMs)
        }
    }

    override suspend fun deleteRoomResource(roomId: String, resourceId: String): Result<Unit> =
        runCatching {
            dao.deleteRoomResource(roomId, resourceId)
        }

    // ---- Syllabus Checklist (Room SQLite) ----

    override fun observeSyllabusChapters(userId: String): Flow<List<SyllabusChapter>> =
        dao.observeSyllabusChapters().map { list -> list.map { it.toDomain() } }

    override suspend fun saveSyllabusChapter(chapter: SyllabusChapter): Result<String> {
        val safeTitle = chapter.chapterTitle.trim().take(160)
        if (safeTitle.isEmpty()) return Result.failure(IllegalArgumentException("Chapter title cannot be empty."))

        return runCatching {
            val id = chapter.id.ifBlank { "guest_syl_${UUID.randomUUID().toString().take(12)}" }
            val nowMs = System.currentTimeMillis()
            val statusEnum = ChapterStatus.fromRaw(chapter.status)
            val existing = dao.getSyllabusChapterById(id)
            val sanitized = chapter.copy(
                id = id,
                userId = GUEST_USER_ID,
                examName = chapter.examName.trim().ifBlank { "General Exam" }.take(120),
                subject = chapter.subject.trim().ifBlank { "Core Syllabus" }.take(80),
                chapterTitle = safeTitle,
                status = statusEnum.name,
                priority = ChapterPriority.fromRaw(chapter.priority).name,
                notes = chapter.notes.trim().take(1000),
                completed = statusEnum.isDone,
                createdAt = existing?.createdAtMs?.let { Timestamp(Date(it)) } ?: Timestamp(Date(nowMs)),
                updatedAt = Timestamp(Date(nowMs))
            )
            dao.upsertSyllabusChapter(sanitized.toEntity(nowMs))
            id
        }
    }

    override suspend fun updateSyllabusChapterStatus(chapterId: String, status: ChapterStatus): Result<Unit> =
        runCatching {
            dao.updateSyllabusChapterStatus(
                id = chapterId,
                status = status.name,
                completed = status.isDone,
                updatedAtMs = System.currentTimeMillis()
            )
        }

    override suspend fun deleteSyllabusChapter(chapterId: String): Result<Unit> = runCatching {
        dao.deleteSyllabusChapter(chapterId)
    }

    // ---- Flashcard Decks (Room SQLite) ----

    override fun observeFlashcardDecks(userId: String): Flow<List<FlashcardDeck>> =
        dao.observeFlashcardDecks().map { list -> list.map { it.toDomain() } }

    override suspend fun saveFlashcardDeck(deck: FlashcardDeck): Result<String> {
        val safeTitle = deck.title.trim().take(120)
        if (safeTitle.isEmpty()) return Result.failure(IllegalArgumentException("Deck title cannot be empty."))

        return runCatching {
            val id = deck.id.ifBlank { "guest_fc_${UUID.randomUUID().toString().take(12)}" }
            val nowMs = System.currentTimeMillis()
            val safeCards = deck.cards.take(50)
            val masteredCount = safeCards.count { it.mastered }.toLong()
            val existing = dao.getFlashcardDeckById(id)
            val sanitized = deck.copy(
                id = id,
                userId = GUEST_USER_ID,
                title = safeTitle,
                subject = deck.subject.trim().ifBlank { "General Revision" }.take(80),
                sourceSnippet = deck.sourceSnippet.trim().take(300),
                cards = safeCards,
                masteredCount = masteredCount,
                createdAt = existing?.createdAtMs?.let { Timestamp(Date(it)) } ?: Timestamp(Date(nowMs)),
                updatedAt = Timestamp(Date(nowMs))
            )
            dao.upsertFlashcardDeck(sanitized.toEntity(nowMs))
            id
        }
    }

    override suspend fun updateFlashcardDeckCards(deckId: String, cards: List<FlashcardItem>): Result<Unit> =
        runCatching {
            val safeCards = cards.take(50)
            val masteredCount = safeCards.count { it.mastered }.toLong()
            dao.updateFlashcardDeckCards(
                id = deckId,
                cardsJson = GuestRoomJsonCodec.encodeFlashcards(safeCards),
                masteredCount = masteredCount,
                updatedAtMs = System.currentTimeMillis()
            )
        }

    override suspend fun deleteFlashcardDeck(deckId: String): Result<Unit> = runCatching {
        dao.deleteFlashcardDeck(deckId)
    }

    // ---- Mock Test Attempts (Room SQLite) ----

    override fun observeMockAttempts(userId: String): Flow<List<MockTestAttempt>> =
        dao.observeMockAttempts().map { list -> list.map { it.toDomain() } }

    override suspend fun saveMockAttempt(attempt: MockTestAttempt): Result<String> = runCatching {
        val id = attempt.id.ifBlank { "guest_mock_${UUID.randomUUID().toString().take(12)}" }
        val nowMs = System.currentTimeMillis()
        val sanitized = attempt.copy(
            id = id,
            userId = GUEST_USER_ID,
            examTitle = attempt.examTitle.trim().ifBlank { "Mock Test" }.take(120),
            topics = attempt.topics.trim().take(200),
            durationSeconds = attempt.durationSeconds.coerceIn(30L, 18000L),
            timeTakenSeconds = attempt.timeTakenSeconds.coerceIn(0L, 18000L),
            positiveMark = attempt.positiveMark.coerceIn(0.0, 20.0),
            negativeMark = attempt.negativeMark.coerceIn(0.0, 20.0),
            totalQuestions = attempt.totalQuestions.coerceIn(0L, 500L),
            correctCount = attempt.correctCount.coerceIn(0L, 500L),
            wrongCount = attempt.wrongCount.coerceIn(0L, 500L),
            unattemptedCount = attempt.unattemptedCount.coerceIn(0L, 500L),
            scoreObtained = attempt.scoreObtained.coerceIn(-1000.0, 10000.0),
            maxScore = attempt.maxScore.coerceIn(0.0, 10000.0),
            accuracyPercent = attempt.accuracyPercent.coerceIn(0.0, 100.0),
            topicBreakdowns = attempt.topicBreakdowns.take(30),
            createdAt = attempt.createdAt ?: Timestamp(Date(nowMs)),
            updatedAt = Timestamp(Date(nowMs))
        )
        dao.upsertMockAttempt(sanitized.toEntity(nowMs))
        id
    }

    override suspend fun deleteMockAttempt(attemptId: String): Result<Unit> = runCatching {
        dao.deleteMockAttempt(attemptId)
    }

    // ---- Subscription & Cloud PDF Vault (Google Sign-In required) ----

    override fun observeSubscription(userId: String): Flow<UserSubscription?> =
        flowOf(
            UserSubscription(
                id = "current",
                userId = GUEST_USER_ID,
                planTier = SubscriptionPlanTier.FREE.name,
                billingCycle = BillingCycle.MONTHLY.name,
                status = "ACTIVE",
                preloadedAiEnabled = true,
                dailyAiCredits = SubscriptionPlanTier.FREE.dailyAiCredits.toLong(),
                monthlyAiCredits = SubscriptionPlanTier.FREE.monthlyAiCredits.toLong(),
                pdfStorageQuotaMb = SubscriptionPlanTier.FREE.pdfStorageQuotaMb.toLong(),
                pdfStorageUsedBytes = 0L,
                renewAtEpochMs = 0L
            )
        )

    override suspend fun upsertSubscriptionPlan(
        tier: SubscriptionPlanTier,
        billingCycle: BillingCycle,
        pdfStorageUsedBytes: Long?
    ): Result<Unit> = Result.failure(
        IllegalStateException("Sign in with Google to activate Cloud Subscription Plans.")
    )

    override fun observeCloudPdfVault(userId: String): Flow<List<CloudPdfDocument>> =
        flowOf(emptyList())

    override suspend fun uploadCloudPdfDocument(
        title: String,
        category: PdfVaultCategory,
        examName: String,
        pdfBytes: ByteArray,
        currentQuotaMb: Long,
        currentUsedBytes: Long
    ): Result<String> = Result.failure(
        IllegalStateException("Sign in with Google to upload PDFs to Cloud PDF Vault.")
    )

    override suspend fun deleteCloudPdfDocument(
        pdfId: String,
        sizeBytes: Long,
        currentUsedBytes: Long
    ): Result<Unit> = Result.failure(
        IllegalStateException("Sign in with Google to manage Cloud PDF Vault.")
    )

    override fun observeCommunityMockTests(): Flow<List<CommunityMockTest>> =
        flowOf(emptyList())

    override suspend fun publishCommunityMockTest(test: CommunityMockTest): Result<String> =
        Result.failure(
            IllegalStateException("Sign in with Google & subscribe to publish tests to Cloud Test Series.")
        )

    override suspend fun deleteCommunityMockTest(testId: String): Result<Unit> =
        Result.failure(
            IllegalStateException("Sign in with Google to manage published tests.")
        )

    override fun observeTestLeaderboard(testId: String): Flow<List<TestLeaderboardEntry>> =
        flowOf(emptyList())

    override suspend fun submitTestLeaderboardEntry(
        testId: String,
        examCategory: String,
        aspirantName: String,
        scoreObtained: Double,
        maxScore: Double,
        accuracyPercent: Double,
        correctCount: Long,
        wrongCount: Long,
        unattemptedCount: Long,
        timeTakenSeconds: Long
    ): Result<Unit> = Result.failure(
        IllegalStateException("Sign in with Google (Free) to record your rank on the Community Leaderboard.")
    )

    /**
     * Reads all durable local Room records so AsapViewModel can seamlessly migrate them
     * into Cloud Firestore when a Guest signs in with Google.
     */
    suspend fun snapshotForCloudMigration(): GuestMigrationSnapshot {
        migrateLegacyJsonIfPresent()
        return GuestMigrationSnapshot(
            applications = dao.getApplicationsOnce().map { it.toDomain() },
            analyses = dao.getAnalysesOnce().map { it.toDomain() },
            syllabusChapters = dao.getSyllabusChaptersOnce().map { it.toDomain() },
            flashcardDecks = dao.getFlashcardDecksOnce().map { it.toDomain() },
            mockAttempts = dao.getMockAttemptsOnce().map { it.toDomain() }
        )
    }

    suspend fun clearLocalGuestData() {
        dao.clearAllGuestTables()
        withContext(Dispatchers.IO) {
            if (legacyJsonFile.exists()) legacyJsonFile.delete()
        }
    }

    /**
     * One-time automatic migration from the earlier JSON guest vault file into Room SQLite,
     * ensuring existing guest users seamlessly keep their saved data.
     */
    private suspend fun migrateLegacyJsonIfPresent() = withContext(Dispatchers.IO) {
        if (!legacyJsonFile.exists()) return@withContext
        try {
            val raw = legacyJsonFile.readText()
            if (raw.isBlank()) {
                legacyJsonFile.delete()
                return@withContext
            }
            val root = JSONObject(raw)
            val nowMs = System.currentTimeMillis()

            root.optJSONArray("applications")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val id = o.optString("id").ifBlank { "guest_app_${UUID.randomUUID().toString().take(12)}" }
                    val app = ExamApplication(
                        id = id,
                        userId = GUEST_USER_ID,
                        examName = o.optString("examName"),
                        conductingBody = o.optString("conductingBody"),
                        category = o.optString("category", ExamCategory.OTHER.name),
                        applicationNumber = o.optString("applicationNumber"),
                        loginPassword = o.optString("loginPassword"),
                        portalUrl = o.optString("portalUrl"),
                        status = o.optString("status", ApplicationStatus.APPLIED.name),
                        lastDateEpochMs = o.optLong("lastDateEpochMs", 0L),
                        admitCardDateEpochMs = o.optLong("admitCardDateEpochMs", 0L),
                        examDateEpochMs = o.optLong("examDateEpochMs", 0L),
                        resultDateEpochMs = o.optLong("resultDateEpochMs", 0L),
                        answerKeyNotes = o.optString("answerKeyNotes"),
                        resultSummary = o.optString("resultSummary"),
                        scoreObtained = o.optDouble("scoreObtained", 0.0),
                        totalMarks = o.optDouble("totalMarks", 100.0),
                        percentile = o.optDouble("percentile", 0.0),
                        questionPaperTitle = o.optString("questionPaperTitle"),
                        questionPaperUri = o.optString("questionPaperUri"),
                        admitCardTitle = o.optString("admitCardTitle"),
                        admitCardUri = o.optString("admitCardUri"),
                        notes = o.optString("notes"),
                        alertsEnabled = o.optBoolean("alertsEnabled", true),
                        calendarSynced = o.optBoolean("calendarSynced", false)
                    )
                    if (app.examName.isNotBlank()) {
                        dao.upsertApplication(app.toEntity(o.optLong("updatedAtMs", nowMs)))
                    }
                }
            }

            root.optJSONArray("syllabus")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val title = o.optString("chapterTitle")
                    if (title.isBlank()) continue
                    val status = ChapterStatus.fromRaw(o.optString("status", ChapterStatus.NOT_STARTED.name))
                    val ch = SyllabusChapter(
                        id = o.optString("id").ifBlank { "guest_syl_${UUID.randomUUID().toString().take(12)}" },
                        userId = GUEST_USER_ID,
                        examName = o.optString("examName"),
                        subject = o.optString("subject"),
                        chapterTitle = title,
                        status = status.name,
                        priority = o.optString("priority", ChapterPriority.MEDIUM.name),
                        notes = o.optString("notes"),
                        completed = status.isDone
                    )
                    dao.upsertSyllabusChapter(ch.toEntity(o.optLong("updatedAtMs", nowMs)))
                }
            }

            root.optJSONArray("flashcards")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val title = o.optString("title")
                    if (title.isBlank()) continue
                    val cards = GuestRoomJsonCodec.decodeFlashcards(o.optJSONArray("cards")?.toString() ?: "[]")
                    val deck = FlashcardDeck(
                        id = o.optString("id").ifBlank { "guest_fc_${UUID.randomUUID().toString().take(12)}" },
                        userId = GUEST_USER_ID,
                        title = title,
                        subject = o.optString("subject"),
                        sourceSnippet = o.optString("sourceSnippet"),
                        cards = cards,
                        masteredCount = cards.count { it.mastered }.toLong()
                    )
                    dao.upsertFlashcardDeck(deck.toEntity(o.optLong("updatedAtMs", nowMs)))
                }
            }

            root.optJSONArray("mockAttempts")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val attempt = MockTestAttempt(
                        id = o.optString("id").ifBlank { "guest_mock_${UUID.randomUUID().toString().take(12)}" },
                        userId = GUEST_USER_ID,
                        examTitle = o.optString("examTitle", "Mock Test"),
                        topics = o.optString("topics"),
                        durationSeconds = o.optLong("durationSeconds", 600L),
                        timeTakenSeconds = o.optLong("timeTakenSeconds", 0L),
                        positiveMark = o.optDouble("positiveMark", 2.0),
                        negativeMark = o.optDouble("negativeMark", 0.5),
                        totalQuestions = o.optLong("totalQuestions", 0L),
                        correctCount = o.optLong("correctCount", 0L),
                        wrongCount = o.optLong("wrongCount", 0L),
                        unattemptedCount = o.optLong("unattemptedCount", 0L),
                        scoreObtained = o.optDouble("scoreObtained", 0.0),
                        maxScore = o.optDouble("maxScore", 0.0),
                        accuracyPercent = o.optDouble("accuracyPercent", 0.0),
                        topicBreakdowns = GuestRoomJsonCodec.decodeTopicBreakdowns(
                            o.optJSONArray("topicBreakdowns")?.toString() ?: "[]"
                        )
                    )
                    dao.upsertMockAttempt(attempt.toEntity(o.optLong("updatedAtMs", nowMs)))
                }
            }

            legacyJsonFile.delete()
            Log.i(TAG, "Migrated legacy guest JSON vault into Room SQLite database")
        } catch (e: Exception) {
            Log.w(TAG, "Legacy guest JSON migration skipped", e)
        }
    }

    override fun observeDailyQuizAttempts(userId: String): Flow<List<CloudDailyQuizAttempt>> =
        kotlinx.coroutines.flow.flowOf(emptyList())

    override suspend fun saveDailyQuizAttempt(attempt: CloudDailyQuizAttempt): Result<Unit> =
        Result.failure(IllegalStateException("Sign in with Google to sync daily quiz attempts to Cloud Firestore."))

    companion object {
        const val GUEST_USER_ID = "local_guest_user"
        private const val LEGACY_STORAGE_FILENAME = "asap_guest_vault_v1.json"
        private const val TAG = "GuestLocalRepository"
    }
}
