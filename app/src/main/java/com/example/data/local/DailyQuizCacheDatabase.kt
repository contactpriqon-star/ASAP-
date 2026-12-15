package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

/**
 * Dedicated local Room SQLite cache database for Daily Practice Quizzes.
 * Persists today's curated questions, AI-generated daily questions, and offline user
 * attempts (with PENDING / SYNCED status) across app restarts for both signed-in and guest users.
 */
@Database(
    entities = [
        CachedDailyQuizQuestionEntity::class,
        CachedDailyQuizAttemptEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class DailyQuizCacheDatabase : RoomDatabase() {

    abstract fun dailyQuizCacheDao(): DailyQuizCacheDao

    companion object {
        private const val DATABASE_NAME = "asap_daily_quiz_cache.db"

        @Volatile
        private var INSTANCE: DailyQuizCacheDatabase? = null

        fun getInstance(context: Context): DailyQuizCacheDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    DailyQuizCacheDatabase::class.java,
                    DATABASE_NAME
                )
                    .setJournalMode(JournalMode.WRITE_AHEAD_LOGGING)
                    .fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
