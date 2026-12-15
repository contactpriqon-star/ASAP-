package com.example.data

import kotlinx.coroutines.flow.Flow

interface AsapDataRepository {
    val isGuestLocalOnly: Boolean

    fun observeUserProfile(userId: String): Flow<UserProfile?>
    suspend fun ensureUserProfile(
        displayName: String,
        email: String,
        targetExam: String = "UPSC / Competitive Exams"
    ): Result<Unit>

    suspend fun updateUserProfile(
        displayName: String,
        targetExam: String,
        dailyGoalMinutes: Long,
        streakDays: Long,
        lastBackupEpochMs: Long? = null
    ): Result<Unit>

    fun observeApplications(userId: String): Flow<List<ExamApplication>>
    suspend fun saveApplication(app: ExamApplication): Result<String>
    suspend fun updateApplicationStatus(applicationId: String, status: ApplicationStatus): Result<Unit>
    suspend fun markCalendarSynced(applicationId: String): Result<Unit>
    suspend fun deleteApplication(applicationId: String): Result<Unit>

    fun observeAnalyses(userId: String): Flow<List<AnswerKeyAnalysis>>
    suspend fun saveAnalysis(analysis: AnswerKeyAnalysis): Result<String>
    suspend fun deleteAnalysis(analysisId: String): Result<Unit>

    fun observePublicStudyProfiles(userId: String): Flow<List<StudyProfile>>
    fun observeMyStudyProfile(userId: String): Flow<StudyProfile?>
    suspend fun upsertMyStudyProfile(
        displayName: String,
        targetExam: String,
        currentSubject: String,
        studyMode: StudyMode,
        availabilityStatus: AvailabilityStatus,
        bio: String,
        streakDays: Long,
        publicVisible: Boolean
    ): Result<Unit>

    fun observeMyStudyRooms(userId: String): Flow<List<StudyRoom>>
    suspend fun createStudyRoom(
        myName: String,
        partner: StudyProfile?,
        roomTitle: String,
        targetExam: String,
        topic: String,
        focusMinutes: Long = 50L
    ): Result<String>

    suspend fun updateStudyRoomFocus(roomId: String, topic: String, focusMinutes: Long): Result<Unit>
    suspend fun endStudyRoom(roomId: String): Result<Unit>

    fun observeRoomMessages(roomId: String, userId: String): Flow<List<StudyMessage>>
    suspend fun sendRoomMessage(
        room: StudyRoom,
        senderName: String,
        text: String,
        messageType: String = "CHAT"
    ): Result<Unit>

    fun observeRoomResources(roomId: String, userId: String): Flow<List<StudyResource>>
    suspend fun shareRoomResource(
        room: StudyRoom,
        senderName: String,
        title: String,
        resourceType: StudyResourceType,
        contentOrUrl: String
    ): Result<Unit>

    suspend fun deleteRoomResource(roomId: String, resourceId: String): Result<Unit>

    fun observeSyllabusChapters(userId: String): Flow<List<SyllabusChapter>>
    suspend fun saveSyllabusChapter(chapter: SyllabusChapter): Result<String>
    suspend fun updateSyllabusChapterStatus(chapterId: String, status: ChapterStatus): Result<Unit>
    suspend fun deleteSyllabusChapter(chapterId: String): Result<Unit>

    fun observeFlashcardDecks(userId: String): Flow<List<FlashcardDeck>>
    suspend fun saveFlashcardDeck(deck: FlashcardDeck): Result<String>
    suspend fun updateFlashcardDeckCards(deckId: String, cards: List<FlashcardItem>): Result<Unit>
    suspend fun deleteFlashcardDeck(deckId: String): Result<Unit>

    fun observeMockAttempts(userId: String): Flow<List<MockTestAttempt>>
    suspend fun saveMockAttempt(attempt: MockTestAttempt): Result<String>
    suspend fun deleteMockAttempt(attemptId: String): Result<Unit>

    fun observeSubscription(userId: String): Flow<UserSubscription?>
    suspend fun upsertSubscriptionPlan(
        tier: SubscriptionPlanTier,
        billingCycle: BillingCycle,
        pdfStorageUsedBytes: Long? = null
    ): Result<Unit>

    fun observeCloudPdfVault(userId: String): Flow<List<CloudPdfDocument>>
    suspend fun uploadCloudPdfDocument(
        title: String,
        category: PdfVaultCategory,
        examName: String,
        pdfBytes: ByteArray,
        currentQuotaMb: Long,
        currentUsedBytes: Long
    ): Result<String>

    suspend fun deleteCloudPdfDocument(
        pdfId: String,
        sizeBytes: Long,
        currentUsedBytes: Long
    ): Result<Unit>

    fun observeCommunityMockTests(): Flow<List<CommunityMockTest>>
    suspend fun publishCommunityMockTest(test: CommunityMockTest): Result<String>
    suspend fun deleteCommunityMockTest(testId: String): Result<Unit>

    fun observeTestLeaderboard(testId: String): Flow<List<TestLeaderboardEntry>>
    suspend fun submitTestLeaderboardEntry(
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
    ): Result<Unit>

    fun observeDailyQuizAttempts(userId: String): Flow<List<CloudDailyQuizAttempt>>
    suspend fun saveDailyQuizAttempt(attempt: CloudDailyQuizAttempt): Result<Unit>
}
