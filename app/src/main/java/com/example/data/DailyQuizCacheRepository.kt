package com.example.data

import android.content.Context
import com.example.data.local.CachedDailyQuizAttemptEntity
import com.example.data.local.DailyQuizCacheDatabase
import com.example.data.local.DailyQuizSyncStatus
import com.example.data.local.buildDailyQuizAttemptKey
import com.example.data.local.toCachedEntity
import com.example.data.local.toDomain
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

data class DailyQuizSyncSummary(
    val syncedCount: Int = 0,
    val remainingPendingCount: Int = 0,
    val lastSyncedEpochMs: Long = 0L,
    val errorMessage: String? = null
)

data class CachedQuizAttemptUi(
    val questionId: String,
    val dateKey: String = "",
    val topic: String = "",
    val selectedOptionIndex: Int,
    val answeredCorrectly: Boolean,
    val hintUsed: Boolean,
    val isPendingSync: Boolean,
    val attemptedAtMs: Long
)

/**
 * Offline-first repository backed by Room SQLite (`DailyQuizCacheDatabase`).
 * - Caches today's curated daily practice questions & AI-generated questions locally.
 * - Persists every quiz answer to Room immediately (zero-latency offline play).
 * - Syncs queued PENDING attempts to Cloud Firestore automatically when online/reconnected.
 */
class DailyQuizCacheRepository(context: Context) {
    private val dao = DailyQuizCacheDatabase.getInstance(context.applicationContext).dailyQuizCacheDao()

    fun observeCachedQuestions(dateKey: String = DailyQuizBank.todayDateKey()): Flow<List<DailyQuizQuestion>> =
        dao.observeQuestionsForDate(dateKey).map { entities ->
            entities.map { it.toDomain() }
        }

    fun observeTotalCachedQuestionCount(): Flow<Int> =
        dao.observeTotalCachedQuestionCount()

    fun observeTodayAttempts(
        userId: String,
        dateKey: String = DailyQuizBank.todayDateKey()
    ): Flow<Map<String, CachedQuizAttemptUi>> =
        dao.observeAttemptsForDate(userId, dateKey).map { list ->
            list.associate { entity ->
                entity.questionId to CachedQuizAttemptUi(
                    questionId = entity.questionId,
                    dateKey = entity.dateKey,
                    topic = entity.topic,
                    selectedOptionIndex = entity.selectedOptionIndex,
                    answeredCorrectly = entity.answeredCorrectly,
                    hintUsed = entity.hintUsed,
                    isPendingSync = entity.syncStatus == DailyQuizSyncStatus.PENDING,
                    attemptedAtMs = entity.attemptedAtMs
                )
            }
        }

    fun observeAllCachedAttempts(userId: String): Flow<List<CachedQuizAttemptUi>> =
        dao.observeAllAttemptsForUser(userId).map { list ->
            list.map { entity ->
                CachedQuizAttemptUi(
                    questionId = entity.questionId,
                    dateKey = entity.dateKey,
                    topic = entity.topic,
                    selectedOptionIndex = entity.selectedOptionIndex,
                    answeredCorrectly = entity.answeredCorrectly,
                    hintUsed = entity.hintUsed,
                    isPendingSync = entity.syncStatus == DailyQuizSyncStatus.PENDING,
                    attemptedAtMs = entity.attemptedAtMs
                )
            }
        }

    fun observePendingSyncCount(userId: String): Flow<Int> =
        dao.observePendingSyncCount(userId)

    /**
     * Seeds today's curated daily quiz questions into Room SQLite if not already cached
     * for today's calendar date, ensuring full offline availability.
     */
    suspend fun ensureTodayQuestionsCached(dateKey: String = DailyQuizBank.todayDateKey()) {
        val existingCount = dao.getCuratedQuestionCountForDate(dateKey)
        if (existingCount == 0) {
            val nowMs = System.currentTimeMillis()
            val todaysCurated = DailyQuizBank.getTodaysQuestions(dateKey)
            val entities = todaysCurated.mapIndexed { idx, q ->
                q.toCachedEntity(
                    dateKey = dateKey,
                    sortOrder = idx,
                    cachedAtMs = nowMs
                )
            }
            dao.upsertQuestions(entities)
            dao.pruneOldCuratedQuestions(dateKey)
        }
    }

    /**
     * Caches freshly generated Gemini AI daily quiz questions directly into Room so
     * they remain playable offline even after restarting the app.
     */
    suspend fun cacheAiGeneratedQuestions(
        questions: List<DailyQuizQuestion>,
        dateKey: String = DailyQuizBank.todayDateKey()
    ) {
        if (questions.isEmpty()) return
        val nowMs = System.currentTimeMillis()
        val entities = questions.mapIndexed { idx, q ->
            q.copy(isAiGenerated = true).toCachedEntity(
                dateKey = dateKey,
                sortOrder = idx,
                cachedAtMs = nowMs
            )
        }
        dao.upsertQuestions(entities)
    }

    /**
     * Records a quiz answer immediately into Room with PENDING status.
     * If the user is signed in and online, immediately attempts to sync to Firestore and
     * marks the Room record SYNCED upon success; otherwise it remains queued for reconnect sync.
     */
    suspend fun recordAttemptOfflineFirst(
        userId: String,
        question: DailyQuizQuestion,
        selectedOptionIndex: Int,
        hintUsed: Boolean,
        isOnline: Boolean,
        cloudRepository: AsapDataRepository,
        dateKey: String = DailyQuizBank.todayDateKey()
    ): Boolean {
        val nowMs = System.currentTimeMillis()
        val isCorrect = selectedOptionIndex == question.correctIndex
        val attemptKey = buildDailyQuizAttemptKey(userId, dateKey, question.id)
        val localEntity = CachedDailyQuizAttemptEntity(
            attemptKey = attemptKey,
            userId = userId,
            dateKey = dateKey,
            questionId = question.id,
            topic = question.topic.ifBlank { "General" },
            selectedOptionIndex = selectedOptionIndex,
            answeredCorrectly = isCorrect,
            hintUsed = hintUsed,
            attemptedAtMs = nowMs,
            syncStatus = DailyQuizSyncStatus.PENDING,
            syncedAtMs = 0L
        )
        dao.upsertAttempt(localEntity)

        if (!cloudRepository.isGuestLocalOnly && isOnline) {
            val cloudPayload = CloudDailyQuizAttempt(
                userId = userId,
                dateKey = dateKey,
                questionId = question.id,
                topic = localEntity.topic,
                selectedOptionIndex = selectedOptionIndex.toLong(),
                answeredCorrectly = isCorrect,
                hintUsed = hintUsed,
                attemptedAtMs = nowMs
            )
            val pushRes = runCatching { cloudRepository.saveDailyQuizAttempt(cloudPayload) }
                .getOrElse { err ->
                    if (err is CancellationException) throw err
                    Result.failure(err)
                }
            if (pushRes.isSuccess) {
                dao.markAttemptSynced(attemptKey, System.currentTimeMillis())
                return true
            }
        }
        return false
    }

    /**
     * Pushes all PENDING offline daily quiz attempts in Room up to Cloud Firestore.
     */
    suspend fun syncPendingAttemptsToCloud(
        userId: String,
        cloudRepository: AsapDataRepository
    ): DailyQuizSyncSummary {
        val pending = dao.getPendingAttempts(userId)
        if (pending.isEmpty()) {
            return DailyQuizSyncSummary(
                syncedCount = 0,
                remainingPendingCount = 0,
                lastSyncedEpochMs = System.currentTimeMillis()
            )
        }
        if (cloudRepository.isGuestLocalOnly) {
            return DailyQuizSyncSummary(
                syncedCount = 0,
                remainingPendingCount = pending.size,
                errorMessage = "Sign in with Google to sync offline quiz progress to cloud."
            )
        }

        var synced = 0
        var lastError: String? = null
        for (item in pending) {
            val payload = CloudDailyQuizAttempt(
                userId = userId,
                dateKey = item.dateKey,
                questionId = item.questionId,
                topic = item.topic,
                selectedOptionIndex = item.selectedOptionIndex.toLong(),
                answeredCorrectly = item.answeredCorrectly,
                hintUsed = item.hintUsed,
                attemptedAtMs = item.attemptedAtMs
            )
            val res = try {
                cloudRepository.saveDailyQuizAttempt(payload)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Result.failure(e)
            }
            if (res.isSuccess) {
                dao.markAttemptSynced(item.attemptKey, System.currentTimeMillis())
                synced++
            } else {
                lastError = res.exceptionOrNull()?.localizedMessage ?: "Cloud sync interrupted"
            }
        }

        val remaining = dao.getPendingAttempts(userId).size
        return DailyQuizSyncSummary(
            syncedCount = synced,
            remainingPendingCount = remaining,
            lastSyncedEpochMs = if (synced > 0) System.currentTimeMillis() else 0L,
            errorMessage = lastError
        )
    }

    /**
     * Merges remote Cloud Firestore daily quiz attempts into local Room cache without
     * overwriting any newer un-synced local offline attempts.
     */
    suspend fun mergeCloudAttemptsIntoLocalCache(
        userId: String,
        cloudAttempts: List<CloudDailyQuizAttempt>
    ) {
        if (cloudAttempts.isEmpty()) return
        val nowMs = System.currentTimeMillis()
        val entities = cloudAttempts.mapNotNull { remote ->
            val qId = remote.questionId.trim()
            val dKey = remote.dateKey.trim()
            if (qId.isBlank() || dKey.isBlank()) return@mapNotNull null
            CachedDailyQuizAttemptEntity(
                attemptKey = buildDailyQuizAttemptKey(userId, dKey, qId),
                userId = userId,
                dateKey = dKey,
                questionId = qId,
                topic = remote.topic.ifBlank { "General" },
                selectedOptionIndex = remote.selectedOptionIndex.toInt().coerceAtLeast(0),
                answeredCorrectly = remote.answeredCorrectly,
                hintUsed = remote.hintUsed,
                attemptedAtMs = remote.attemptedAtMs.coerceAtLeast(0L),
                syncStatus = DailyQuizSyncStatus.SYNCED,
                syncedAtMs = nowMs
            )
        }
        if (entities.isNotEmpty()) {
            dao.insertCloudAttemptsIfMissing(entities)
        }
    }

    suspend fun clearAttemptsForRetry(
        userId: String,
        questionIds: List<String>,
        dateKey: String = DailyQuizBank.todayDateKey()
    ) {
        if (questionIds.isEmpty()) return
        dao.deleteAttemptsForQuestions(userId, dateKey, questionIds)
    }
}
