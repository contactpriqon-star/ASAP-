package com.example.data

import android.content.Context
import android.util.Base64
import com.example.R
import com.example.firebase.OperationType
import com.example.firebase.handleFirestoreError
import com.example.security.CredentialVaultCrypto
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.FirebaseFirestoreSettings
import com.google.firebase.firestore.PersistentCacheSettings
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class AsapRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) : AsapDataRepository {
    override val isGuestLocalOnly: Boolean = false

    constructor(context: Context) : this(
        createConfiguredFirestore(context.applicationContext)
    )

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")

    // --- USER PROFILE ---
    override fun observeUserProfile(userId: String): Flow<UserProfile?> = flow {
        val path = "users/$userId"
        emitAll(
            db.collection("users").document(userId)
                .snapshots()
                .map { snap ->
                    if (snap.exists()) {
                        snap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    } else null
                }
                .catch { error ->
                    logStreamErrorIfActive(error, OperationType.GET, path, userId)
                    throw error
                }
        )
    }

    override suspend fun ensureUserProfile(
        displayName: String,
        email: String,
        targetExam: String
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid"
        return try {
            val docRef = db.collection("users").document(uid)
            val snap = docRef.get().await()
            if (!snap.exists()) {
                val safeName = displayName.trim().ifBlank { "Aspirant" }.take(80)
                val payload = buildMap<String, Any> {
                    put("userId", uid)
                    put("displayName", safeName)
                    if (email.isNotBlank()) put("email", email.trim().take(160))
                    put("targetExam", targetExam.trim().take(80))
                    put("dailyGoalMinutes", 120L)
                    put("streakDays", 1L)
                    put("lastBackupEpochMs", System.currentTimeMillis())
                    put("createdAt", FieldValue.serverTimestamp())
                    put("updatedAt", FieldValue.serverTimestamp())
                }
                docRef.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    override suspend fun updateUserProfile(
        displayName: String,
        targetExam: String,
        dailyGoalMinutes: Long,
        streakDays: Long,
        lastBackupEpochMs: Long?
    ): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            path = "users/$uid"
            val docRef = db.collection("users").document(uid)
            val updates = buildMap<String, Any> {
                put("displayName", displayName.trim().ifBlank { "Aspirant" }.take(80))
                put("targetExam", targetExam.trim().take(80))
                put("dailyGoalMinutes", dailyGoalMinutes.coerceIn(0L, 1440L))
                put("streakDays", streakDays.coerceIn(0L, 10000L))
                if (lastBackupEpochMs != null) {
                    put("lastBackupEpochMs", lastBackupEpochMs.coerceAtLeast(0L))
                }
                put("updatedAt", FieldValue.serverTimestamp())
            }
            docRef.update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- APPLIED FORMS & CREDENTIAL VAULT ---
    override fun observeApplications(userId: String): Flow<List<ExamApplication>> = flow {
        val path = "users/$userId/applications"
        emitAll(
            db.collection("users").document(userId).collection("applications")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        ExamApplication::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.updatedAt ?: it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    logStreamErrorIfActive(error, OperationType.LIST, path, userId)
                    throw error
                }
        )
    }

    override suspend fun saveApplication(app: ExamApplication): Result<String> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/applications"
        return try {
            val uid = requireUserId()
            val safeName = app.examName.trim().take(120)
            require(safeName.isNotEmpty()) { "Exam name cannot be empty." }

            val colRef = db.collection("users").document(uid).collection("applications")
            val isNew = app.id.isBlank()
            val docRef = if (isNew) colRef.document() else colRef.document(app.id)
            path = docRef.path

            val encryptedPassword = CredentialVaultCrypto.encryptSecret(app.loginPassword).take(512)
            val baseFields = mapOf<String, Any>(
                "examName" to safeName,
                "conductingBody" to app.conductingBody.trim().take(120),
                "category" to ExamCategory.fromRaw(app.category).name,
                "applicationNumber" to app.applicationNumber.trim().take(100),
                "loginPassword" to encryptedPassword,
                "portalUrl" to app.portalUrl.trim().take(300),
                "status" to ApplicationStatus.fromRaw(app.status).name,
                "lastDateEpochMs" to app.lastDateEpochMs.coerceIn(0L, 4102444800000L),
                "admitCardDateEpochMs" to app.admitCardDateEpochMs.coerceIn(0L, 4102444800000L),
                "examDateEpochMs" to app.examDateEpochMs.coerceIn(0L, 4102444800000L),
                "resultDateEpochMs" to app.resultDateEpochMs.coerceIn(0L, 4102444800000L),
                "answerKeyNotes" to app.answerKeyNotes.trim().take(3000),
                "resultSummary" to app.resultSummary.trim().take(1000),
                "scoreObtained" to app.scoreObtained.coerceIn(-1000.0, 10000.0),
                "totalMarks" to app.totalMarks.coerceIn(0.0, 10000.0),
                "percentile" to app.percentile.coerceIn(0.0, 100.0),
                "questionPaperTitle" to app.questionPaperTitle.trim().take(200),
                "questionPaperUri" to app.questionPaperUri.trim().take(500),
                "admitCardTitle" to app.admitCardTitle.trim().take(200),
                "admitCardUri" to app.admitCardUri.trim().take(500),
                "notes" to app.notes.trim().take(2000),
                "alertsEnabled" to app.alertsEnabled,
                "calendarSynced" to app.calendarSynced,
                "updatedAt" to FieldValue.serverTimestamp()
            )

            if (isNew) {
                val createPayload = baseFields + mapOf(
                    "userId" to uid,
                    "createdAt" to FieldValue.serverTimestamp()
                )
                docRef.set(createPayload).await()
            } else {
                docRef.update(baseFields).await()
            }
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (app.id.isBlank()) OperationType.CREATE else OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    override suspend fun updateApplicationStatus(applicationId: String, status: ApplicationStatus): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/applications/$applicationId"
        return try {
            val uid = requireUserId()
            require(applicationId.isNotBlank()) { "Application ID is required." }
            val docRef = db.collection("users").document(uid).collection("applications").document(applicationId)
            path = docRef.path
            docRef.update(
                mapOf(
                    "status" to status.name,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    override suspend fun markCalendarSynced(applicationId: String): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/applications/$applicationId"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid).collection("applications").document(applicationId)
            path = docRef.path
            docRef.update(
                mapOf(
                    "calendarSynced" to true,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    override suspend fun deleteApplication(applicationId: String): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/applications/$applicationId"
        return try {
            val uid = requireUserId()
            require(applicationId.isNotBlank()) { "Application ID is required." }
            val docRef = db.collection("users").document(uid).collection("applications").document(applicationId)
            path = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- AI ANSWER KEY ANALYSES ---
    override fun observeAnalyses(userId: String): Flow<List<AnswerKeyAnalysis>> = flow {
        val path = "users/$userId/analyses"
        emitAll(
            db.collection("users").document(userId).collection("analyses")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        AnswerKeyAnalysis::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.examDateEpochMs.takeIf { d -> d > 0L } ?: (it.createdAt?.seconds?.times(1000L) ?: 0L) }
                }
                .catch { error ->
                    logStreamErrorIfActive(error, OperationType.LIST, path, userId)
                    throw error
                }
        )
    }

    override suspend fun saveAnalysis(analysis: AnswerKeyAnalysis): Result<String> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/analyses"
        return try {
            val uid = requireUserId()
            val safeTitle = analysis.examTitle.trim().take(120)
            require(safeTitle.isNotEmpty()) { "Exam title cannot be empty." }

            val docRef = db.collection("users").document(uid).collection("analyses").document()
            path = docRef.path
            val payload = mapOf<String, Any>(
                "userId" to uid,
                "applicationId" to analysis.applicationId.trim().take(128),
                "examTitle" to safeTitle,
                "examDateEpochMs" to analysis.examDateEpochMs.coerceIn(0L, 4102444800000L),
                "positiveMark" to analysis.positiveMark.coerceIn(0.0, 100.0),
                "negativeMark" to analysis.negativeMark.coerceIn(0.0, 100.0),
                "totalQuestions" to analysis.totalQuestions.coerceIn(0L, 1000L),
                "correctCount" to analysis.correctCount.coerceIn(0L, 1000L),
                "wrongCount" to analysis.wrongCount.coerceIn(0L, 1000L),
                "unattemptedCount" to analysis.unattemptedCount.coerceIn(0L, 1000L),
                "scoreObtained" to analysis.scoreObtained.coerceIn(-1000.0, 10000.0),
                "maxScore" to analysis.maxScore.coerceIn(0.0, 10000.0),
                "accuracyPercent" to analysis.accuracyPercent.coerceIn(0.0, 100.0),
                "summary" to analysis.summary.trim().take(3000),
                "weakTopics" to analysis.weakTopics.take(30).map { it.toMap() },
                "wrongQuestions" to analysis.wrongQuestions.take(100).map { it.toMap() },
                "practiceQuestions" to analysis.practiceQuestions.take(30).map { it.toMap() },
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    override suspend fun deleteAnalysis(analysisId: String): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/analyses/$analysisId"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid).collection("analyses").document(analysisId)
            path = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- INSTANT STUDY PARTNERS (PUBLIC ZERO-PII PROFILES) ---
    override fun observePublicStudyProfiles(userId: String): Flow<List<StudyProfile>> = flow {
        val path = "study_profiles"
        emitAll(
            db.collection("study_profiles")
                .whereEqualTo("publicVisible", true)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        StudyProfile::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.updatedAt ?: it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    logStreamErrorIfActive(error, OperationType.LIST, path, userId)
                    throw error
                }
        )
    }

    override fun observeMyStudyProfile(userId: String): Flow<StudyProfile?> = flow {
        val path = "study_profiles/$userId"
        emitAll(
            db.collection("study_profiles").document(userId)
                .snapshots()
                .map { snap ->
                    if (snap.exists()) {
                        snap.toObject(StudyProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    } else null
                }
                .catch { error ->
                    logStreamErrorIfActive(error, OperationType.GET, path, userId)
                    throw error
                }
        )
    }

    override suspend fun upsertMyStudyProfile(
        displayName: String,
        targetExam: String,
        currentSubject: String,
        studyMode: StudyMode,
        availabilityStatus: AvailabilityStatus,
        bio: String,
        streakDays: Long,
        publicVisible: Boolean
    ): Result<Unit> {
        var path = "study_profiles/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("study_profiles").document(uid)
            path = docRef.path
            val snap = docRef.get().await()

            val common = mapOf<String, Any>(
                "displayName" to displayName.trim().ifBlank { "Aspirant" }.take(60),
                "targetExam" to targetExam.trim().ifBlank { "General Competitive" }.take(80),
                "currentSubject" to currentSubject.trim().ifBlank { "Revision" }.take(100),
                "studyMode" to studyMode.name,
                "availabilityStatus" to availabilityStatus.name,
                "bio" to bio.trim().take(240),
                "streakDays" to streakDays.coerceIn(0L, 10000L),
                "publicVisible" to publicVisible,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (!snap.exists()) {
                docRef.set(
                    common + mapOf(
                        "userId" to uid,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.update(common).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    // --- STUDY ROOMS & LIVE CHAT ---
    override fun observeMyStudyRooms(userId: String): Flow<List<StudyRoom>> = flow {
        val path = "study_rooms"
        emitAll(
            db.collection("study_rooms")
                .whereArrayContains("memberUids", userId)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        StudyRoom::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.updatedAt ?: it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    logStreamErrorIfActive(error, OperationType.LIST, path, userId)
                    throw error
                }
        )
    }

    override suspend fun createStudyRoom(
        myName: String,
        partner: StudyProfile?,
        roomTitle: String,
        targetExam: String,
        topic: String,
        focusMinutes: Long
    ): Result<String> {
        var path = "study_rooms"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("study_rooms").document()
            path = docRef.path

            val safeMyName = myName.trim().ifBlank { "Aspirant" }.take(60)
            val hasDistinctPartner = partner != null && partner.userId.isNotBlank() && partner.userId != uid
            val memberUids = if (hasDistinctPartner) {
                listOf(uid, partner.userId)
            } else {
                listOf(uid)
            }
            val memberNames = if (hasDistinctPartner) {
                listOf(safeMyName, partner.displayName.trim().ifBlank { "Partner" }.take(60))
            } else {
                listOf(safeMyName)
            }

            val payload = mapOf<String, Any>(
                "creatorId" to uid,
                "roomTitle" to roomTitle.trim().ifBlank { "Study Sprint" }.take(100),
                "targetExam" to targetExam.trim().ifBlank { "Competitive Exam" }.take(80),
                "currentTopic" to topic.trim().take(120),
                "memberUids" to memberUids,
                "memberNames" to memberNames,
                "roomStatus" to "ACTIVE",
                "focusMinutes" to focusMinutes.coerceIn(5L, 180L),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    override suspend fun updateStudyRoomFocus(roomId: String, topic: String, focusMinutes: Long): Result<Unit> {
        val path = "study_rooms/$roomId"
        return try {
            requireUserId()
            db.collection("study_rooms").document(roomId).update(
                mapOf(
                    "currentTopic" to topic.trim().take(120),
                    "focusMinutes" to focusMinutes.coerceIn(5L, 180L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    override suspend fun endStudyRoom(roomId: String): Result<Unit> {
        val path = "study_rooms/$roomId"
        return try {
            requireUserId()
            db.collection("study_rooms").document(roomId).update(
                mapOf(
                    "roomStatus" to "ENDED",
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    override fun observeRoomMessages(roomId: String, userId: String): Flow<List<StudyMessage>> = flow {
        val path = "study_rooms/$roomId/messages"
        emitAll(
            db.collection("study_rooms").document(roomId).collection("messages")
                .whereArrayContains("memberUids", userId)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        StudyMessage::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedBy { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    logStreamErrorIfActive(error, OperationType.LIST, path, userId)
                    throw error
                }
        )
    }

    override suspend fun sendRoomMessage(
        room: StudyRoom,
        senderName: String,
        text: String,
        messageType: String
    ): Result<Unit> {
        val path = "study_rooms/${room.id}/messages"
        return try {
            val uid = requireUserId()
            val cleanText = text.trim().take(1000)
            require(cleanText.isNotEmpty()) { "Message cannot be empty." }
            val safeType = if (messageType in listOf("CHAT", "CHECKPOINT", "QUIZ_PROMPT")) messageType else "CHAT"
            val docRef = db.collection("study_rooms").document(room.id).collection("messages").document()
            val payload = mapOf<String, Any>(
                "roomId" to room.id,
                "senderId" to uid,
                "senderName" to senderName.trim().ifBlank { "Aspirant" }.take(60),
                "text" to cleanText,
                "messageType" to safeType,
                "memberUids" to room.memberUids,
                "createdAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    override fun observeRoomResources(roomId: String, userId: String): Flow<List<StudyResource>> = flow {
        val path = "study_rooms/$roomId/resources"
        emitAll(
            db.collection("study_rooms").document(roomId).collection("resources")
                .whereArrayContains("memberUids", userId)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        StudyResource::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    logStreamErrorIfActive(error, OperationType.LIST, path, userId)
                    throw error
                }
        )
    }

    override suspend fun shareRoomResource(
        room: StudyRoom,
        senderName: String,
        title: String,
        resourceType: StudyResourceType,
        contentOrUrl: String
    ): Result<Unit> {
        val path = "study_rooms/${room.id}/resources"
        return try {
            val uid = requireUserId()
            val cleanTitle = title.trim().take(120)
            require(cleanTitle.isNotEmpty()) { "Resource title cannot be empty." }
            val rawContent = contentOrUrl.trim().take(1000)
            require(rawContent.isNotEmpty()) { "Please enter a note, formula, or link." }

            val normalizedContent = if (resourceType == StudyResourceType.LINK || resourceType == StudyResourceType.PDF_LINK) {
                val withScheme = if (!rawContent.contains("://") && rawContent.contains(".")) {
                    "https://$rawContent"
                } else {
                    rawContent
                }
                require(CredentialVaultCrypto.isSafeWebUrl(withScheme)) {
                    "Please enter a valid public https:// or http:// link."
                }
                withScheme.take(1000)
            } else {
                rawContent
            }

            val docRef = db.collection("study_rooms").document(room.id).collection("resources").document()
            val payload = mapOf<String, Any>(
                "roomId" to room.id,
                "senderId" to uid,
                "senderName" to senderName.trim().ifBlank { "Aspirant" }.take(60),
                "title" to cleanTitle,
                "resourceType" to resourceType.name,
                "contentOrUrl" to normalizedContent,
                "memberUids" to room.memberUids,
                "createdAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    override suspend fun deleteRoomResource(roomId: String, resourceId: String): Result<Unit> {
        val path = "study_rooms/$roomId/resources/$resourceId"
        return try {
            requireUserId()
            db.collection("study_rooms").document(roomId)
                .collection("resources").document(resourceId)
                .delete()
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- CHAPTER-WISE SYLLABUS CHECKLIST ---
    override fun observeSyllabusChapters(userId: String): Flow<List<SyllabusChapter>> = flow {
        val path = "users/$userId/syllabus"
        emitAll(
            db.collection("users").document(userId).collection("syllabus")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        SyllabusChapter::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedWith(
                        compareBy<SyllabusChapter> { it.examName.lowercase() }
                            .thenBy { it.subject.lowercase() }
                            .thenBy { it.completed }
                            .thenBy { it.chapterTitle.lowercase() }
                    )
                }
                .catch { error ->
                    logStreamErrorIfActive(error, OperationType.LIST, path, userId)
                    throw error
                }
        )
    }

    override suspend fun saveSyllabusChapter(chapter: SyllabusChapter): Result<String> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/syllabus"
        return try {
            val uid = requireUserId()
            val safeExam = chapter.examName.trim().take(120)
            val safeSubject = chapter.subject.trim().take(100)
            val safeTitle = chapter.chapterTitle.trim().take(160)
            require(safeExam.isNotEmpty() && safeSubject.isNotEmpty() && safeTitle.isNotEmpty()) {
                "Exam, subject, and chapter title are required."
            }
            val statusEnum = ChapterStatus.fromRaw(chapter.status)
            val priorityEnum = ChapterPriority.fromRaw(chapter.priority)
            val colRef = db.collection("users").document(uid).collection("syllabus")
            val isNew = chapter.id.isBlank()
            val docRef = if (isNew) colRef.document() else colRef.document(chapter.id)
            path = docRef.path

            val baseFields = mapOf<String, Any>(
                "examName" to safeExam,
                "subject" to safeSubject,
                "chapterTitle" to safeTitle,
                "status" to statusEnum.name,
                "priority" to priorityEnum.name,
                "notes" to chapter.notes.trim().take(500),
                "completed" to statusEnum.isDone,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (isNew) {
                docRef.set(baseFields + mapOf("userId" to uid, "createdAt" to FieldValue.serverTimestamp())).await()
            } else {
                docRef.update(baseFields).await()
            }
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (chapter.id.isBlank()) OperationType.CREATE else OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    override suspend fun updateSyllabusChapterStatus(chapterId: String, status: ChapterStatus): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/syllabus/$chapterId"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid).collection("syllabus").document(chapterId)
            path = docRef.path
            docRef.update(
                mapOf(
                    "status" to status.name,
                    "completed" to status.isDone,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    override suspend fun deleteSyllabusChapter(chapterId: String): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/syllabus/$chapterId"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid).collection("syllabus").document(chapterId)
            path = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- AI FLASHCARD DECKS ---
    override fun observeFlashcardDecks(userId: String): Flow<List<FlashcardDeck>> = flow {
        val path = "users/$userId/flashcards"
        emitAll(
            db.collection("users").document(userId).collection("flashcards")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        FlashcardDeck::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.updatedAt ?: it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    logStreamErrorIfActive(error, OperationType.LIST, path, userId)
                    throw error
                }
        )
    }

    override suspend fun saveFlashcardDeck(deck: FlashcardDeck): Result<String> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/flashcards"
        return try {
            val uid = requireUserId()
            val safeTitle = deck.title.trim().take(120)
            require(safeTitle.isNotEmpty() && deck.cards.isNotEmpty()) { "Deck title and flashcards are required." }
            val boundedCards = deck.cards.take(30)
            val mastered = boundedCards.count { it.mastered }.toLong().coerceIn(0L, 30L)
            val docRef = db.collection("users").document(uid).collection("flashcards").document()
            path = docRef.path
            val payload = mapOf<String, Any>(
                "userId" to uid,
                "title" to safeTitle,
                "subject" to deck.subject.trim().take(100),
                "sourceSnippet" to deck.sourceSnippet.trim().take(500),
                "cards" to boundedCards.map { it.toMap() },
                "masteredCount" to mastered,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    override suspend fun updateFlashcardDeckCards(deckId: String, cards: List<FlashcardItem>): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/flashcards/$deckId"
        return try {
            val uid = requireUserId()
            val bounded = cards.take(30)
            require(bounded.isNotEmpty()) { "Deck must contain at least one card." }
            val docRef = db.collection("users").document(uid).collection("flashcards").document(deckId)
            path = docRef.path
            docRef.update(
                mapOf(
                    "cards" to bounded.map { it.toMap() },
                    "masteredCount" to bounded.count { it.mastered }.toLong().coerceIn(0L, 30L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    override suspend fun deleteFlashcardDeck(deckId: String): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/flashcards/$deckId"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid).collection("flashcards").document(deckId)
            path = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- TIMED MOCK TEST ATTEMPTS ---
    override fun observeMockAttempts(userId: String): Flow<List<MockTestAttempt>> = flow {
        val path = "users/$userId/mock_attempts"
        emitAll(
            db.collection("users").document(userId).collection("mock_attempts")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        MockTestAttempt::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    logStreamErrorIfActive(error, OperationType.LIST, path, userId)
                    throw error
                }
        )
    }

    override suspend fun saveMockAttempt(attempt: MockTestAttempt): Result<String> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/mock_attempts"
        return try {
            val uid = requireUserId()
            val safeTitle = attempt.examTitle.trim().take(120)
            require(safeTitle.isNotEmpty() && attempt.totalQuestions >= 1L) { "Invalid mock test attempt." }
            val docRef = db.collection("users").document(uid).collection("mock_attempts").document()
            path = docRef.path
            val payload = mapOf<String, Any>(
                "userId" to uid,
                "examTitle" to safeTitle,
                "topics" to attempt.topics.trim().take(200),
                "durationSeconds" to attempt.durationSeconds.coerceIn(60L, 14400L),
                "timeTakenSeconds" to attempt.timeTakenSeconds.coerceIn(0L, 14400L),
                "positiveMark" to attempt.positiveMark.coerceIn(0.0, 100.0),
                "negativeMark" to attempt.negativeMark.coerceIn(0.0, 100.0),
                "totalQuestions" to attempt.totalQuestions.coerceIn(1L, 200L),
                "correctCount" to attempt.correctCount.coerceIn(0L, 200L),
                "wrongCount" to attempt.wrongCount.coerceIn(0L, 200L),
                "unattemptedCount" to attempt.unattemptedCount.coerceIn(0L, 200L),
                "scoreObtained" to attempt.scoreObtained.coerceIn(-1000.0, 10000.0),
                "maxScore" to attempt.maxScore.coerceIn(0.0, 10000.0),
                "accuracyPercent" to attempt.accuracyPercent.coerceIn(0.0, 100.0),
                "topicBreakdowns" to attempt.topicBreakdowns.take(30).map { it.toMap() },
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    override suspend fun deleteMockAttempt(attemptId: String): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/mock_attempts/$attemptId"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid).collection("mock_attempts").document(attemptId)
            path = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- CLOUD SUBSCRIPTION PLAN ---
    override fun observeSubscription(userId: String): Flow<UserSubscription?> = flow {
        val path = "users/$userId/subscription/current"
        emitAll(
            db.collection("users").document(userId)
                .collection("subscription").document("current")
                .snapshots()
                .map { snapshot ->
                    if (!snapshot.exists()) null
                    else snapshot.toObject(
                        UserSubscription::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    logStreamErrorIfActive(error, OperationType.GET, path, userId)
                    throw error
                }
        )
    }

    override suspend fun upsertSubscriptionPlan(
        tier: SubscriptionPlanTier,
        billingCycle: BillingCycle,
        pdfStorageUsedBytes: Long?
    ): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/subscription/current"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid)
                .collection("subscription").document("current")
            path = docRef.path
            val existing = docRef.get().await()
            val existingUsed = existing.getLong("pdfStorageUsedBytes") ?: 0L
            val finalUsed = (pdfStorageUsedBytes ?: existingUsed).coerceIn(0L, MAX_PDF_VAULT_BYTES)
            val durationDays = if (billingCycle == BillingCycle.YEARLY) 365L else 30L
            val renewAt = if (tier == SubscriptionPlanTier.FREE) {
                0L
            } else {
                System.currentTimeMillis() + durationDays * 24L * 3600L * 1000L
            }

            if (existing.exists()) {
                docRef.update(
                    mapOf<String, Any>(
                        "planTier" to tier.name,
                        "billingCycle" to billingCycle.name,
                        "status" to "ACTIVE",
                        "preloadedAiEnabled" to true,
                        "dailyAiCredits" to tier.dailyAiCredits.toLong().coerceIn(5L, 5000L),
                        "monthlyAiCredits" to tier.monthlyAiCredits.toLong().coerceIn(50L, 50000L),
                        "pdfStorageQuotaMb" to tier.pdfStorageQuotaMb.toLong().coerceIn(10L, 51200L),
                        "pdfStorageUsedBytes" to finalUsed,
                        "renewAtEpochMs" to renewAt,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.set(
                    mapOf<String, Any>(
                        "userId" to uid,
                        "planTier" to tier.name,
                        "billingCycle" to billingCycle.name,
                        "status" to "ACTIVE",
                        "preloadedAiEnabled" to true,
                        "dailyAiCredits" to tier.dailyAiCredits.toLong().coerceIn(5L, 5000L),
                        "monthlyAiCredits" to tier.monthlyAiCredits.toLong().coerceIn(50L, 50000L),
                        "pdfStorageQuotaMb" to tier.pdfStorageQuotaMb.toLong().coerceIn(10L, 51200L),
                        "pdfStorageUsedBytes" to finalUsed,
                        "renewAtEpochMs" to renewAt,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    // --- CLOUD PDF VAULT ---
    override fun observeCloudPdfVault(userId: String): Flow<List<CloudPdfDocument>> = flow {
        val path = "users/$userId/pdf_vault"
        emitAll(
            db.collection("users").document(userId).collection("pdf_vault")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        CloudPdfDocument::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    logStreamErrorIfActive(error, OperationType.LIST, path, userId)
                    throw error
                }
        )
    }

    override suspend fun uploadCloudPdfDocument(
        title: String,
        category: PdfVaultCategory,
        examName: String,
        pdfBytes: ByteArray,
        currentQuotaMb: Long,
        currentUsedBytes: Long
    ): Result<String> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/pdf_vault"
        return try {
            val uid = requireUserId()
            val safeTitle = title.trim().ifBlank { "Untitled Exam Document.pdf" }.take(160)
            require(pdfBytes.isNotEmpty()) { "Selected PDF file is empty." }
            require(pdfBytes.size <= MAX_SINGLE_PDF_BYTES) {
                "PDF exceeds the 512 KB per-file cloud document limit. Please pick a smaller PDF."
            }
            val quotaBytes = currentQuotaMb.coerceAtLeast(10L) * 1024L * 1024L
            require(currentUsedBytes + pdfBytes.size <= quotaBytes) {
                "Cloud PDF Vault storage quota reached. Upgrade your plan to store more PDFs."
            }
            val encoded = Base64.encodeToString(pdfBytes, Base64.NO_WRAP)
            require(encoded.length <= MAX_BASE64_LENGTH) {
                "Encoded PDF exceeds maximum cloud payload size."
            }

            val docRef = db.collection("users").document(uid).collection("pdf_vault").document()
            path = docRef.path
            docRef.set(
                mapOf<String, Any>(
                    "userId" to uid,
                    "title" to safeTitle,
                    "category" to category.name,
                    "examName" to examName.trim().take(120),
                    "sizeBytes" to pdfBytes.size.toLong(),
                    "payloadBase64" to encoded,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            val nextUsedBytes = (currentUsedBytes + pdfBytes.size.toLong()).coerceIn(0L, MAX_PDF_VAULT_BYTES)
            val subRef = db.collection("users").document(uid)
                .collection("subscription").document("current")
            if (subRef.get().await().exists()) {
                subRef.update(
                    mapOf<String, Any>(
                        "pdfStorageUsedBytes" to nextUsedBytes,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                upsertSubscriptionPlan(
                    tier = SubscriptionPlanTier.FREE,
                    billingCycle = BillingCycle.MONTHLY,
                    pdfStorageUsedBytes = nextUsedBytes
                )
            }
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    override suspend fun deleteCloudPdfDocument(
        pdfId: String,
        sizeBytes: Long,
        currentUsedBytes: Long
    ): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/pdf_vault/$pdfId"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid).collection("pdf_vault").document(pdfId)
            path = docRef.path
            docRef.delete().await()

            val nextUsedBytes = (currentUsedBytes - sizeBytes).coerceAtLeast(0L)
            val subRef = db.collection("users").document(uid)
                .collection("subscription").document("current")
            if (subRef.get().await().exists()) {
                subRef.update(
                    mapOf<String, Any>(
                        "pdfStorageUsedBytes" to nextUsedBytes,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- SHARED COMMUNITY CLOUD TEST SERIES & RANKED LEADERBOARD ---
    override fun observeCommunityMockTests(): Flow<List<CommunityMockTest>> = flow {
        val uid = auth.currentUser?.uid
        if (uid.isNullOrBlank()) {
            emit(emptyList())
            return@flow
        }
        val path = "community_mock_tests"
        emitAll(
            db.collection("community_mock_tests")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        CommunityMockTest::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    logStreamErrorIfActive(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    override suspend fun publishCommunityMockTest(test: CommunityMockTest): Result<String> {
        var path = "community_mock_tests"
        return try {
            val uid = requireUserId()
            val boundedQuestions = test.questions.take(50)
            require(boundedQuestions.isNotEmpty()) { "Test must include at least 1 question." }
            val safeTitle = test.examTitle.trim().ifBlank { "Community Mock Test" }.take(120)
            val safeCategory = test.examCategory.trim().ifBlank {
                CommunityExamCategories.inferFromTitle(safeTitle)
            }.take(60)
            val safeCreatorName = test.creatorName.trim().ifBlank { "ASAP Subscriber" }.take(80)
            val safeTier = if (test.creatorPlanTier == SubscriptionPlanTier.SCHOLAR.name) {
                SubscriptionPlanTier.SCHOLAR.name
            } else {
                SubscriptionPlanTier.PRO.name
            }

            val docRef = db.collection("community_mock_tests").document()
            path = docRef.path
            docRef.set(
                mapOf<String, Any>(
                    "creatorId" to uid,
                    "creatorName" to safeCreatorName,
                    "creatorPlanTier" to safeTier,
                    "examCategory" to safeCategory,
                    "examTitle" to safeTitle,
                    "topics" to test.topics.trim().take(200),
                    "durationSeconds" to test.durationSeconds.coerceIn(60L, 14400L),
                    "positiveMark" to test.positiveMark.coerceIn(0.0, 100.0),
                    "negativeMark" to test.negativeMark.coerceIn(0.0, 100.0),
                    "questionCount" to boundedQuestions.size.toLong(),
                    "questions" to boundedQuestions.map { it.toMap() },
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    override suspend fun deleteCommunityMockTest(testId: String): Result<Unit> {
        var path = "community_mock_tests/$testId"
        return try {
            requireUserId()
            val docRef = db.collection("community_mock_tests").document(testId)
            path = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    override fun observeTestLeaderboard(testId: String): Flow<List<TestLeaderboardEntry>> = flow {
        val uid = auth.currentUser?.uid
        if (uid.isNullOrBlank() || testId.isBlank()) {
            emit(emptyList())
            return@flow
        }
        val path = "community_mock_tests/$testId/leaderboard"
        emitAll(
            db.collection("community_mock_tests").document(testId)
                .collection("leaderboard")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        TestLeaderboardEntry::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedWith(
                        compareByDescending<TestLeaderboardEntry> { it.scoreObtained }
                            .thenByDescending { it.accuracyPercent }
                            .thenBy { it.timeTakenSeconds }
                    )
                }
                .catch { error ->
                    logStreamErrorIfActive(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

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
    ): Result<Unit> {
        var path = "community_mock_tests/$testId/leaderboard/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            val safeName = aspirantName.trim().ifBlank { "ASAP Aspirant" }.take(80)
            val safeCategory = examCategory.trim().ifBlank { "General" }.take(60)
            val safeScore = scoreObtained.coerceIn(-1000.0, 10000.0)
            val safeMax = maxScore.coerceIn(1.0, 10000.0)
            val safeAccuracy = accuracyPercent.coerceIn(0.0, 100.0)
            val safeCorrect = correctCount.coerceIn(0L, 50L)
            val safeWrong = wrongCount.coerceIn(0L, 50L)
            val safeUnattempted = unattemptedCount.coerceIn(0L, 50L)
            val safeTime = timeTakenSeconds.coerceIn(0L, 14400L)

            val docRef = db.collection("community_mock_tests").document(testId)
                .collection("leaderboard").document(uid)
            path = docRef.path
            val existing = docRef.get().await()

            if (existing.exists()) {
                val prevScore = existing.getDouble("scoreObtained") ?: Double.NEGATIVE_INFINITY
                val prevAccuracy = existing.getDouble("accuracyPercent") ?: 0.0
                val prevTime = existing.getLong("timeTakenSeconds") ?: Long.MAX_VALUE
                val prevAttempts = (existing.getLong("attemptCount") ?: 1L).coerceIn(1L, 999L)
                val isImproved = safeScore > prevScore ||
                    (safeScore == prevScore && safeAccuracy > prevAccuracy) ||
                    (safeScore == prevScore && safeAccuracy == prevAccuracy && safeTime <= prevTime)

                val updatePayload = if (isImproved) {
                    mapOf<String, Any>(
                        "aspirantName" to safeName,
                        "scoreObtained" to safeScore,
                        "maxScore" to safeMax,
                        "accuracyPercent" to safeAccuracy,
                        "correctCount" to safeCorrect,
                        "wrongCount" to safeWrong,
                        "unattemptedCount" to safeUnattempted,
                        "timeTakenSeconds" to safeTime,
                        "attemptCount" to (prevAttempts + 1L),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                } else {
                    mapOf<String, Any>(
                        "aspirantName" to safeName,
                        "attemptCount" to (prevAttempts + 1L),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                }
                docRef.update(updatePayload).await()
            } else {
                docRef.set(
                    mapOf<String, Any>(
                        "testId" to testId,
                        "userId" to uid,
                        "aspirantName" to safeName,
                        "examCategory" to safeCategory,
                        "scoreObtained" to safeScore,
                        "maxScore" to safeMax,
                        "accuracyPercent" to safeAccuracy,
                        "correctCount" to safeCorrect,
                        "wrongCount" to safeWrong,
                        "unattemptedCount" to safeUnattempted,
                        "timeTakenSeconds" to safeTime,
                        "attemptCount" to 1L,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    // --- DAILY PRACTICE QUIZ CLOUD SYNC ---
    override fun observeDailyQuizAttempts(userId: String): Flow<List<CloudDailyQuizAttempt>> = flow {
        val path = "users/$userId/daily_quiz_attempts"
        emitAll(
            db.collection("users").document(userId).collection("daily_quiz_attempts")
                .snapshots()
                .map { snap ->
                    snap.documents.mapNotNull { doc ->
                        doc.toObject(
                            CloudDailyQuizAttempt::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    }.sortedByDescending { it.attemptedAtMs }
                }
                .catch { error ->
                    logStreamErrorIfActive(error, OperationType.LIST, path, userId)
                    throw error
                }
        )
    }

    override suspend fun saveDailyQuizAttempt(attempt: CloudDailyQuizAttempt): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/daily_quiz_attempts"
        return try {
            val uid = requireUserId()
            val safeDateKey = attempt.dateKey.trim().ifBlank { DailyQuizBank.todayDateKey() }.take(20)
            val safeQuestionId = attempt.questionId.trim().ifBlank { "dq_unknown" }.take(100)
            val docId = com.example.data.local.buildFirestoreDailyQuizDocId(safeDateKey, safeQuestionId)
            path = "users/$uid/daily_quiz_attempts/$docId"
            val docRef = db.collection("users").document(uid)
                .collection("daily_quiz_attempts").document(docId)

            val safeTopic = attempt.topic.trim().ifBlank { "General" }.take(80)
            val safeOptionIdx = attempt.selectedOptionIndex.coerceIn(0L, 10L)
            val safeAttemptedAt = attempt.attemptedAtMs.coerceIn(0L, 4_102_444_800_000L)

            val existingSnap = docRef.get().await()
            if (existingSnap.exists()) {
                docRef.update(
                    mapOf<String, Any>(
                        "topic" to safeTopic,
                        "selectedOptionIndex" to safeOptionIdx,
                        "answeredCorrectly" to attempt.answeredCorrectly,
                        "hintUsed" to attempt.hintUsed,
                        "attemptedAtMs" to safeAttemptedAt,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.set(
                    mapOf<String, Any>(
                        "userId" to uid,
                        "dateKey" to safeDateKey,
                        "questionId" to safeQuestionId,
                        "topic" to safeTopic,
                        "selectedOptionIndex" to safeOptionIdx,
                        "answeredCorrectly" to attempt.answeredCorrectly,
                        "hintUsed" to attempt.hintUsed,
                        "attemptedAtMs" to safeAttemptedAt,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    private fun logStreamErrorIfActive(
        error: Throwable,
        op: OperationType,
        path: String,
        uid: String
    ) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) return
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(exceptionToLog, op, path)
        }
    }

    companion object {
        const val MAX_SINGLE_PDF_BYTES = 524_288 // 512 KB per cloud PDF document
        private const val MAX_BASE64_LENGTH = 750_000
        private const val MAX_PDF_VAULT_BYTES = 53_687_091_200L

        fun createConfiguredFirestore(appContext: Context): FirebaseFirestore {
            val databaseId = appContext.getString(R.string.firestore_database_id)
            val instance = FirebaseFirestore.getInstance(databaseId)
            try {
                val settings = FirebaseFirestoreSettings.Builder()
                    .setLocalCacheSettings(
                        PersistentCacheSettings.newBuilder()
                            .setSizeBytes(FirebaseFirestoreSettings.CACHE_SIZE_UNLIMITED)
                            .build()
                    )
                    .build()
                instance.firestoreSettings = settings
            } catch (_: IllegalStateException) {
                // Already configured on an existing instance
            }
            return instance
        }
    }
}
