package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface GuestRoomDao {

    // ---- Profile ----
    @Query("SELECT * FROM guest_profile WHERE userId = :userId LIMIT 1")
    fun observeProfile(userId: String): Flow<GuestProfileEntity?>

    @Query("SELECT * FROM guest_profile WHERE userId = :userId LIMIT 1")
    suspend fun getProfileOnce(userId: String): GuestProfileEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProfile(entity: GuestProfileEntity)

    // ---- Exam Applications ----
    @Query("SELECT * FROM guest_applications ORDER BY updatedAtMs DESC")
    fun observeApplications(): Flow<List<GuestApplicationEntity>>

    @Query("SELECT * FROM guest_applications ORDER BY updatedAtMs DESC")
    suspend fun getApplicationsOnce(): List<GuestApplicationEntity>

    @Query("SELECT * FROM guest_applications WHERE id = :id LIMIT 1")
    suspend fun getApplicationById(id: String): GuestApplicationEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertApplication(entity: GuestApplicationEntity)

    @Query("UPDATE guest_applications SET status = :status, updatedAtMs = :updatedAtMs WHERE id = :id")
    suspend fun updateApplicationStatus(id: String, status: String, updatedAtMs: Long)

    @Query("UPDATE guest_applications SET calendarSynced = 1, updatedAtMs = :updatedAtMs WHERE id = :id")
    suspend fun markApplicationCalendarSynced(id: String, updatedAtMs: Long)

    @Query("DELETE FROM guest_applications WHERE id = :id")
    suspend fun deleteApplication(id: String)

    // ---- Answer Key Analyses ----
    @Query("SELECT * FROM guest_analyses ORDER BY createdAtMs DESC")
    fun observeAnalyses(): Flow<List<GuestAnalysisEntity>>

    @Query("SELECT * FROM guest_analyses ORDER BY createdAtMs DESC")
    suspend fun getAnalysesOnce(): List<GuestAnalysisEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAnalysis(entity: GuestAnalysisEntity)

    @Query("DELETE FROM guest_analyses WHERE id = :id")
    suspend fun deleteAnalysis(id: String)

    // ---- Study Profile ----
    @Query("SELECT * FROM guest_study_profile WHERE userId = :userId LIMIT 1")
    fun observeStudyProfile(userId: String): Flow<GuestStudyProfileEntity?>

    @Query("SELECT * FROM guest_study_profile WHERE userId = :userId LIMIT 1")
    suspend fun getStudyProfileOnce(userId: String): GuestStudyProfileEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertStudyProfile(entity: GuestStudyProfileEntity)

    // ---- Study Rooms ----
    @Query("SELECT * FROM guest_study_rooms ORDER BY updatedAtMs DESC")
    fun observeStudyRooms(): Flow<List<GuestStudyRoomEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertStudyRoom(entity: GuestStudyRoomEntity)

    @Query("UPDATE guest_study_rooms SET currentTopic = :topic, focusMinutes = :focusMinutes, updatedAtMs = :updatedAtMs WHERE id = :roomId")
    suspend fun updateStudyRoomFocus(roomId: String, topic: String, focusMinutes: Long, updatedAtMs: Long)

    @Query("UPDATE guest_study_rooms SET roomStatus = 'COMPLETED', updatedAtMs = :updatedAtMs WHERE id = :roomId")
    suspend fun endStudyRoom(roomId: String, updatedAtMs: Long)

    @Query("UPDATE guest_study_rooms SET updatedAtMs = :updatedAtMs WHERE id = :roomId")
    suspend fun touchStudyRoom(roomId: String, updatedAtMs: Long)

    // ---- Study Messages ----
    @Query("SELECT * FROM guest_study_messages WHERE roomId = :roomId ORDER BY createdAtMs ASC")
    fun observeRoomMessages(roomId: String): Flow<List<GuestStudyMessageEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRoomMessage(entity: GuestStudyMessageEntity)

    // ---- Study Resources ----
    @Query("SELECT * FROM guest_study_resources WHERE roomId = :roomId ORDER BY createdAtMs DESC")
    fun observeRoomResources(roomId: String): Flow<List<GuestStudyResourceEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRoomResource(entity: GuestStudyResourceEntity)

    @Query("DELETE FROM guest_study_resources WHERE id = :resourceId AND roomId = :roomId")
    suspend fun deleteRoomResource(roomId: String, resourceId: String)

    // ---- Syllabus Chapters ----
    @Query("SELECT * FROM guest_syllabus_chapters ORDER BY createdAtMs DESC")
    fun observeSyllabusChapters(): Flow<List<GuestSyllabusChapterEntity>>

    @Query("SELECT * FROM guest_syllabus_chapters ORDER BY createdAtMs DESC")
    suspend fun getSyllabusChaptersOnce(): List<GuestSyllabusChapterEntity>

    @Query("SELECT * FROM guest_syllabus_chapters WHERE id = :id LIMIT 1")
    suspend fun getSyllabusChapterById(id: String): GuestSyllabusChapterEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSyllabusChapter(entity: GuestSyllabusChapterEntity)

    @Query("UPDATE guest_syllabus_chapters SET status = :status, completed = :completed, updatedAtMs = :updatedAtMs WHERE id = :id")
    suspend fun updateSyllabusChapterStatus(id: String, status: String, completed: Boolean, updatedAtMs: Long)

    @Query("DELETE FROM guest_syllabus_chapters WHERE id = :id")
    suspend fun deleteSyllabusChapter(id: String)

    // ---- Flashcard Decks ----
    @Query("SELECT * FROM guest_flashcard_decks ORDER BY updatedAtMs DESC")
    fun observeFlashcardDecks(): Flow<List<GuestFlashcardDeckEntity>>

    @Query("SELECT * FROM guest_flashcard_decks ORDER BY updatedAtMs DESC")
    suspend fun getFlashcardDecksOnce(): List<GuestFlashcardDeckEntity>

    @Query("SELECT * FROM guest_flashcard_decks WHERE id = :id LIMIT 1")
    suspend fun getFlashcardDeckById(id: String): GuestFlashcardDeckEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertFlashcardDeck(entity: GuestFlashcardDeckEntity)

    @Query("UPDATE guest_flashcard_decks SET cardsJson = :cardsJson, masteredCount = :masteredCount, updatedAtMs = :updatedAtMs WHERE id = :id")
    suspend fun updateFlashcardDeckCards(id: String, cardsJson: String, masteredCount: Long, updatedAtMs: Long)

    @Query("DELETE FROM guest_flashcard_decks WHERE id = :id")
    suspend fun deleteFlashcardDeck(id: String)

    // ---- Mock Test Attempts ----
    @Query("SELECT * FROM guest_mock_attempts ORDER BY createdAtMs DESC")
    fun observeMockAttempts(): Flow<List<GuestMockAttemptEntity>>

    @Query("SELECT * FROM guest_mock_attempts ORDER BY createdAtMs DESC")
    suspend fun getMockAttemptsOnce(): List<GuestMockAttemptEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMockAttempt(entity: GuestMockAttemptEntity)

    @Query("DELETE FROM guest_mock_attempts WHERE id = :id")
    suspend fun deleteMockAttempt(id: String)

    // ---- Atomic Clear After Cloud Migration ----
    @Query("DELETE FROM guest_profile")
    suspend fun clearProfile()

    @Query("DELETE FROM guest_applications")
    suspend fun clearApplications()

    @Query("DELETE FROM guest_analyses")
    suspend fun clearAnalyses()

    @Query("DELETE FROM guest_study_profile")
    suspend fun clearStudyProfile()

    @Query("DELETE FROM guest_study_rooms")
    suspend fun clearStudyRooms()

    @Query("DELETE FROM guest_study_messages")
    suspend fun clearStudyMessages()

    @Query("DELETE FROM guest_study_resources")
    suspend fun clearStudyResources()

    @Query("DELETE FROM guest_syllabus_chapters")
    suspend fun clearSyllabusChapters()

    @Query("DELETE FROM guest_flashcard_decks")
    suspend fun clearFlashcardDecks()

    @Query("DELETE FROM guest_mock_attempts")
    suspend fun clearMockAttempts()

    @Transaction
    suspend fun clearAllGuestTables() {
        clearProfile()
        clearApplications()
        clearAnalyses()
        clearStudyProfile()
        clearStudyRooms()
        clearStudyMessages()
        clearStudyResources()
        clearSyllabusChapters()
        clearFlashcardDecks()
        clearMockAttempts()
    }
}
