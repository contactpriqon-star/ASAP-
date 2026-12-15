package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

/**
 * Stable SQLite Room database dedicated exclusively to Guest Mode local persistence.
 * Signed-in Google accounts use Cloud Firestore (AsapRepository) instead.
 */
@Database(
    entities = [
        GuestProfileEntity::class,
        GuestApplicationEntity::class,
        GuestAnalysisEntity::class,
        GuestStudyProfileEntity::class,
        GuestStudyRoomEntity::class,
        GuestStudyMessageEntity::class,
        GuestStudyResourceEntity::class,
        GuestSyllabusChapterEntity::class,
        GuestFlashcardDeckEntity::class,
        GuestMockAttemptEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class AsapGuestDatabase : RoomDatabase() {

    abstract fun guestDao(): GuestRoomDao

    companion object {
        private const val DATABASE_NAME = "asap_guest_room.db"

        @Volatile
        private var INSTANCE: AsapGuestDatabase? = null

        fun getInstance(context: Context): AsapGuestDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AsapGuestDatabase::class.java,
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
