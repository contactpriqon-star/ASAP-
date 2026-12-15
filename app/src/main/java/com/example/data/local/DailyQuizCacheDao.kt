package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface DailyQuizCacheDao {

    // ---- Cached Daily Quiz Questions ----

    @Query(
        """
        SELECT * FROM cached_daily_quiz_questions
        WHERE dateKey = :dateKey OR isAiGenerated = 1
        ORDER BY isAiGenerated DESC, sortOrder ASC, cachedAtMs DESC
        """
    )
    fun observeQuestionsForDate(dateKey: String): Flow<List<CachedDailyQuizQuestionEntity>>

    @Query("SELECT COUNT(*) FROM cached_daily_quiz_questions WHERE dateKey = :dateKey AND isAiGenerated = 0")
    suspend fun getCuratedQuestionCountForDate(dateKey: String): Int

    @Query("SELECT COUNT(*) FROM cached_daily_quiz_questions")
    fun observeTotalCachedQuestionCount(): Flow<Int>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertQuestions(questions: List<CachedDailyQuizQuestionEntity>)

    @Query("DELETE FROM cached_daily_quiz_questions WHERE isAiGenerated = 0 AND dateKey != :keepDateKey")
    suspend fun pruneOldCuratedQuestions(keepDateKey: String)

    // ---- Offline-First Daily Quiz Attempts & Sync Queue ----

    @Query(
        """
        SELECT * FROM cached_daily_quiz_attempts
        WHERE userId = :userId AND dateKey = :dateKey
        ORDER BY attemptedAtMs DESC
        """
    )
    fun observeAttemptsForDate(userId: String, dateKey: String): Flow<List<CachedDailyQuizAttemptEntity>>

    @Query(
        """
        SELECT * FROM cached_daily_quiz_attempts
        WHERE userId = :userId
        ORDER BY attemptedAtMs DESC
        """
    )
    fun observeAllAttemptsForUser(userId: String): Flow<List<CachedDailyQuizAttemptEntity>>

    @Query("SELECT COUNT(*) FROM cached_daily_quiz_attempts WHERE userId = :userId AND syncStatus = 'PENDING'")
    fun observePendingSyncCount(userId: String): Flow<Int>

    @Query(
        """
        SELECT * FROM cached_daily_quiz_attempts
        WHERE userId = :userId AND syncStatus = 'PENDING'
        ORDER BY attemptedAtMs ASC
        """
    )
    suspend fun getPendingAttempts(userId: String): List<CachedDailyQuizAttemptEntity>

    @Query("SELECT * FROM cached_daily_quiz_attempts WHERE attemptKey = :attemptKey LIMIT 1")
    suspend fun getAttemptByKey(attemptKey: String): CachedDailyQuizAttemptEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAttempt(attempt: CachedDailyQuizAttemptEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertCloudAttemptsIfMissing(attempts: List<CachedDailyQuizAttemptEntity>)

    @Query(
        """
        UPDATE cached_daily_quiz_attempts
        SET syncStatus = 'SYNCED', syncedAtMs = :syncedAtMs
        WHERE attemptKey = :attemptKey
        """
    )
    suspend fun markAttemptSynced(attemptKey: String, syncedAtMs: Long)

    @Query(
        """
        DELETE FROM cached_daily_quiz_attempts
        WHERE userId = :userId AND dateKey = :dateKey AND questionId IN (:questionIds)
        """
    )
    suspend fun deleteAttemptsForQuestions(
        userId: String,
        dateKey: String,
        questionIds: List<String>
    )
}
