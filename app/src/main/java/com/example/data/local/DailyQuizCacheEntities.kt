package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.example.data.DailyQuizQuestion
import org.json.JSONArray

object DailyQuizSyncStatus {
    const val PENDING = "PENDING"
    const val SYNCED = "SYNCED"
}

/**
 * Local Room SQLite cache for daily practice quiz questions (both curated daily bank
 * and Gemini AI-generated questions) so aspirants can practice completely offline.
 */
@Entity(tableName = "cached_daily_quiz_questions")
data class CachedDailyQuizQuestionEntity(
    @PrimaryKey val id: String,
    val dateKey: String,
    val topic: String,
    val subTopic: String,
    val difficulty: String,
    val questionText: String,
    val optionsJson: String,
    val correctIndex: Int,
    val hint: String,
    val explanation: String,
    val isAiGenerated: Boolean,
    val sortOrder: Int,
    val cachedAtMs: Long
)

/**
 * Local Room SQLite record of a user's daily practice quiz attempt with explicit
 * offline sync state (PENDING -> SYNCED) so offline attempts are queued and synced
 * automatically to Cloud Firestore upon reconnection.
 */
@Entity(tableName = "cached_daily_quiz_attempts")
data class CachedDailyQuizAttemptEntity(
    @PrimaryKey val attemptKey: String,
    val userId: String,
    val dateKey: String,
    val questionId: String,
    val topic: String,
    val selectedOptionIndex: Int,
    val answeredCorrectly: Boolean,
    val hintUsed: Boolean,
    val attemptedAtMs: Long,
    val syncStatus: String,
    val syncedAtMs: Long = 0L
)

fun CachedDailyQuizQuestionEntity.toDomain(): DailyQuizQuestion {
    val decodedOptions = runCatching {
        val arr = JSONArray(optionsJson.ifBlank { "[]" })
        (0 until arr.length()).map { arr.optString(it) }
    }.getOrDefault(emptyList())
    return DailyQuizQuestion(
        id = id,
        topic = topic,
        subTopic = subTopic,
        difficulty = difficulty,
        questionText = questionText,
        options = decodedOptions,
        correctIndex = correctIndex,
        hint = hint,
        explanation = explanation,
        isAiGenerated = isAiGenerated
    )
}

fun DailyQuizQuestion.toCachedEntity(
    dateKey: String,
    sortOrder: Int,
    cachedAtMs: Long = System.currentTimeMillis()
): CachedDailyQuizQuestionEntity {
    val arr = JSONArray()
    options.forEach { arr.put(it) }
    return CachedDailyQuizQuestionEntity(
        id = id,
        dateKey = dateKey,
        topic = topic,
        subTopic = subTopic,
        difficulty = difficulty,
        questionText = questionText,
        optionsJson = arr.toString(),
        correctIndex = correctIndex,
        hint = hint,
        explanation = explanation,
        isAiGenerated = isAiGenerated,
        sortOrder = sortOrder,
        cachedAtMs = cachedAtMs
    )
}

fun buildDailyQuizAttemptKey(userId: String, dateKey: String, questionId: String): String =
    "${userId}_${dateKey}_${questionId}"

fun buildFirestoreDailyQuizDocId(dateKey: String, questionId: String): String {
    val raw = "${dateKey}_${questionId}"
    return raw.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(120).ifBlank { "dq_attempt" }
}
