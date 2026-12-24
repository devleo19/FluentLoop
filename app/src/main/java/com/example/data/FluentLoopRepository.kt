package com.example.data

import android.content.Context
import com.example.R
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.Calendar

class FluentLoopRepository(private val db: FirebaseFirestore) {

    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private val auth = FirebaseAuth.getInstance()

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
    }

    private fun sanitizeName(name: String?): String {
        val cleaned = name?.trim().orEmpty().take(60)
        return cleaned.ifEmpty { "Learner" }
    }

    suspend fun ensureUserProfile(displayName: String?): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid"
        return try {
            val docRef = db.collection("users").document(uid)
            val snap = docRef.get().await()
            if (!snap.exists()) {
                val payload = mapOf(
                    "userId" to uid,
                    "displayName" to sanitizeName(displayName ?: auth.currentUser?.displayName),
                    "preferredLanguage" to "English",
                    "proficiencyLevel" to "Intermediate",
                    "interests" to listOf("Travel", "Daily Life", "Tech"),
                    "subscriptionTier" to "FREE",
                    "dailyAiSessionsUsed" to 0L,
                    "totalSpeakingMinutes" to 0L,
                    "completedConversations" to 0L,
                    "completedInterviews" to 0L,
                    "vocabScore" to 52L,
                    "grammarScore" to 55L,
                    "confidenceScore" to 48L,
                    "streakDays" to 1L,
                    "weeklyMinutes" to listOf(0L, 0L, 0L, 0L, 0L, 0L, 0L),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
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

    fun observeProfile(): Flow<UserProfile> = flow {
        val uid = requireUserId()
        val path = "users/$uid"
        emitAll(
            db.collection("users").document(uid)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        ?: UserProfile(id = uid, userId = uid)
                }
                .catch { error ->
                    logStreamError(error, OperationType.GET, path, uid)
                    throw error
                }
        )
    }

    fun observeSessions(): Flow<List<PracticeSession>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/sessions"
        emitAll(
            db.collection("users").document(uid).collection("sessions")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(25)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(PracticeSession::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    logStreamError(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    fun observeBlockedUserIds(): Flow<Set<String>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/blocks"
        emitAll(
            db.collection("users").document(uid).collection("blocks")
                .snapshots()
                .map { snapshot ->
                    snapshot.documents.map { it.id }.toSet()
                }
                .catch { error ->
                    logStreamError(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    suspend fun updatePreferences(
        displayName: String,
        preferredLanguage: String,
        proficiencyLevel: String,
        interests: List<String>
    ): Result<Unit> {
        var path = "users/unknown"
        return try {
            val uid = requireUserId()
            path = "users/$uid"
            db.collection("users").document(uid).update(
                mapOf(
                    "displayName" to sanitizeName(displayName),
                    "preferredLanguage" to preferredLanguage.take(40),
                    "proficiencyLevel" to proficiencyLevel,
                    "interests" to interests.take(8),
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

    /** Uses today's interview. A transaction, so it fails when offline instead of queueing. */
    suspend fun claimInterview(): Result<Unit> {
        var path = "users/unknown"
        return try {
            val uid = requireUserId()
            path = "users/$uid"
            val userRef = db.collection("users").document(uid)
            db.runTransaction { transaction ->
                transaction.update(
                    userRef,
                    mapOf(
                        "lastInterviewAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                null
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun incrementAiSessionsUsed(): Result<Unit> {
        var path = "users/unknown"
        return try {
            val uid = requireUserId()
            path = "users/$uid"
            db.collection("users").document(uid).update(
                mapOf(
                    "dailyAiSessionsUsed" to FieldValue.increment(1L),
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

    suspend fun saveSessionAndProgress(
        report: SessionFeedbackReport,
        currentProfile: UserProfile
    ): Result<Unit> {
        var path = "users/unknown/sessions"
        return try {
            val uid = requireUserId()
            val userRef = db.collection("users").document(uid)
            val sessionRef = userRef.collection("sessions").document()
            path = sessionRef.path

            val sessionPayload = mapOf(
                "userId" to uid,
                "sessionType" to report.sessionType,
                "title" to report.title.take(120).ifBlank { "Speaking Practice" },
                "category" to report.category.take(60).ifBlank { "General" },
                "language" to report.language.take(40).ifBlank { "English" },
                "proficiencyLevel" to report.proficiencyLevel.take(40).ifBlank { "Intermediate" },
                "durationSeconds" to report.durationSeconds.coerceIn(0L, 7200L),
                "messageCount" to report.messageCount.coerceIn(0L, 500L),
                "confidenceScore" to report.confidenceScore.coerceIn(0, 100).toLong(),
                "grammarScore" to report.grammarScore.coerceIn(0, 100).toLong(),
                "vocabularyScore" to report.vocabularyScore.coerceIn(0, 100).toLong(),
                "fluencySummary" to report.fluencySummary.take(1500),
                "strengths" to report.strengths.take(10),
                "improvements" to report.improvements.take(10),
                "betterStructureTip" to report.betterStructureTip.take(1000),
                "corrections" to report.corrections.take(12),
                "createdAt" to FieldValue.serverTimestamp()
            )
            sessionRef.set(sessionPayload).await()

            val addedMinutes = (report.durationSeconds / 60L).coerceAtLeast(1L)
            val dayIndex = ((Calendar.getInstance().get(Calendar.DAY_OF_WEEK) + 5) % 7) // Mon=0..Sun=6
            val updatedWeekly = currentProfile.weeklyMinutes
                .take(7)
                .toMutableList()
                .apply {
                    while (size < 7) add(0L)
                    this[dayIndex] = this[dayIndex] + addedMinutes
                }

            val newConfidence = ((currentProfile.confidenceScore * 0.65) + (report.confidenceScore * 0.35))
                .toLong().coerceIn(0L, 100L)
            val newGrammar = ((currentProfile.grammarScore * 0.65) + (report.grammarScore * 0.35))
                .toLong().coerceIn(0L, 100L)
            val newVocab = ((currentProfile.vocabScore * 0.65) + (report.vocabularyScore * 0.35))
                .toLong().coerceIn(0L, 100L)

            val isInterview = report.sessionType == "AI_INTERVIEW"
            userRef.update(
                mapOf(
                    "totalSpeakingMinutes" to FieldValue.increment(addedMinutes),
                    "completedConversations" to FieldValue.increment(if (isInterview) 0L else 1L),
                    "completedInterviews" to FieldValue.increment(if (isInterview) 1L else 0L),
                    "vocabScore" to newVocab,
                    "grammarScore" to newGrammar,
                    "confidenceScore" to newConfidence,
                    "streakDays" to currentProfile.streakDays.coerceAtLeast(1L),
                    "weeklyMinutes" to updatedWeekly,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    // --- Smart Speaking Matchmaking ---

    fun observeMyQueueEntry(): Flow<MatchQueueEntry?> = flow {
        val uid = requireUserId()
        val path = "matchQueue/$uid"
        emitAll(
            db.collection("matchQueue").document(uid)
                .snapshots()
                .map { snap ->
                    if (!snap.exists()) null
                    else snap.toObject(MatchQueueEntry::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    logStreamError(error, OperationType.GET, path, uid)
                    throw error
                }
        )
    }

    fun observeWaitingPartners(): Flow<List<MatchQueueEntry>> = flow {
        val uid = requireUserId()
        val path = "matchQueue"
        emitAll(
            db.collection("matchQueue")
                .whereEqualTo("status", "WAITING")
                .limit(20)
                .snapshots()
                .map { snap ->
                    snap.toObjects(MatchQueueEntry::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .filter { it.userId != uid }
                }
                .catch { error ->
                    logStreamError(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    /**
     * Attempts to automatically pair with a compatible waiting partner;
     * otherwise joins the waiting queue so another learner can match automatically.
     * Returns matched roomId if instantly paired, or null if now waiting.
     */
    suspend fun findPartnerOrEnqueue(
        displayName: String,
        language: String,
        proficiencyLevel: String,
        activityType: String,
        sessionMinutes: Int,
        interests: List<String>,
        blockedIds: Set<String>
    ): Result<String?> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        var path = "matchQueue"
        return try {
            val waitingSnap = db.collection("matchQueue")
                .whereEqualTo("status", "WAITING")
                .limit(20)
                .get()
                .await()

            val candidates = waitingSnap.toObjects(
                MatchQueueEntry::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            ).filter { entry ->
                entry.userId != uid &&
                    entry.userId !in blockedIds &&
                    entry.language == language
            }.sortedByDescending { entry ->
                var score = 0
                if (entry.proficiencyLevel == proficiencyLevel) score += 3
                if (entry.activityType == activityType) score += 3
                if (entry.sessionMinutes.toInt() == sessionMinutes) score += 1
                score += entry.interests.intersect(interests.toSet()).size
                score
            }

            val bestMatch = candidates.firstOrNull()
            if (bestMatch != null) {
                val roomRef = db.collection("rooms").document()
                val roomId = roomRef.id
                path = roomRef.path
                val topic = FluentLoopCatalog.starterPromptForActivity(activityType)
                val myName = sanitizeName(displayName)
                val partnerName = sanitizeName(bestMatch.displayName)

                val roomPayload = mapOf(
                    "memberUids" to listOf(uid, bestMatch.userId),
                    "memberNames" to listOf(myName, partnerName),
                    "hostUserId" to uid,
                    "language" to language,
                    "proficiencyLevel" to proficiencyLevel,
                    "activityType" to activityType,
                    "topicPrompt" to topic,
                    "durationMinutes" to sessionMinutes.toLong(),
                    "status" to "ACTIVE",
                    "videoEnabled" to false,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                roomRef.set(roomPayload).await()

                // Update partner's queue entry to MATCHED with roomId
                db.collection("matchQueue").document(bestMatch.userId).update(
                    mapOf(
                        "status" to "MATCHED",
                        "roomId" to roomId,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()

                // Record own queue entry as MATCHED (or clean up if it existed)
                db.collection("matchQueue").document(uid).set(
                    mapOf(
                        "userId" to uid,
                        "displayName" to myName,
                        "language" to language,
                        "proficiencyLevel" to proficiencyLevel,
                        "activityType" to activityType,
                        "sessionMinutes" to sessionMinutes.toLong(),
                        "interests" to interests.take(8),
                        "status" to "MATCHED",
                        "roomId" to roomId,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()

                Result.success(roomId)
            } else {
                val queueRef = db.collection("matchQueue").document(uid)
                path = queueRef.path
                queueRef.set(
                    mapOf(
                        "userId" to uid,
                        "displayName" to sanitizeName(displayName),
                        "language" to language,
                        "proficiencyLevel" to proficiencyLevel,
                        "activityType" to activityType,
                        "sessionMinutes" to sessionMinutes.toLong(),
                        "interests" to interests.take(8),
                        "status" to "WAITING",
                        "roomId" to "",
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                Result.success(null)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun cancelQueue(): Result<Unit> {
        var path = "matchQueue/unknown"
        return try {
            val uid = requireUserId()
            path = "matchQueue/$uid"
            db.collection("matchQueue").document(uid).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- Live Conversation Rooms ---

    fun observeActiveRooms(): Flow<List<ConversationRoom>> = flow {
        val uid = requireUserId()
        val path = "rooms"
        emitAll(
            db.collection("rooms")
                .whereArrayContains("memberUids", uid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(ConversationRoom::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .filter { it.status == "ACTIVE" }
                }
                .catch { error ->
                    logStreamError(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    fun observeRoom(roomId: String): Flow<ConversationRoom?> = flow {
        val uid = requireUserId()
        val path = "rooms/$roomId"
        emitAll(
            db.collection("rooms").document(roomId)
                .snapshots()
                .map { snap ->
                    if (!snap.exists()) null
                    else snap.toObject(ConversationRoom::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    logStreamError(error, OperationType.GET, path, uid)
                    throw error
                }
        )
    }

    fun observeRoomMessages(roomId: String): Flow<List<RoomMessage>> = flow {
        val uid = requireUserId()
        val path = "rooms/$roomId/messages"
        emitAll(
            db.collection("rooms").document(roomId).collection("messages")
                .whereArrayContains("memberUids", uid)
                .orderBy("createdAt", Query.Direction.ASCENDING)
                .snapshots()
                .map { snap ->
                    snap.toObjects(RoomMessage::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    logStreamError(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    suspend fun sendRoomMessage(
        roomId: String,
        memberUids: List<String>,
        senderName: String,
        text: String
    ): Result<Unit> {
        var path = "rooms/$roomId/messages"
        return try {
            val uid = requireUserId()
            val cleaned = text.trim().take(1000)
            require(cleaned.isNotEmpty())
            val msgRef = db.collection("rooms").document(roomId).collection("messages").document()
            path = msgRef.path
            msgRef.set(
                mapOf(
                    "memberUids" to memberUids,
                    "senderId" to uid,
                    "senderName" to sanitizeName(senderName),
                    "text" to cleaned,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleRoomVideo(roomId: String, enabled: Boolean): Result<Unit> {
        val path = "rooms/$roomId"
        return try {
            requireUserId()
            db.collection("rooms").document(roomId).update(
                mapOf(
                    "videoEnabled" to enabled,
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

    suspend fun updateRoomTopic(roomId: String, topic: String): Result<Unit> {
        val path = "rooms/$roomId"
        return try {
            requireUserId()
            db.collection("rooms").document(roomId).update(
                mapOf(
                    "topicPrompt" to topic.take(300),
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

    suspend fun completeRoom(roomId: String): Result<Unit> {
        val path = "rooms/$roomId"
        return try {
            requireUserId()
            db.collection("rooms").document(roomId).update(
                mapOf(
                    "status" to "COMPLETED",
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

    // --- Safety & Moderation ---

    suspend fun blockUser(blockedUserId: String, reason: String): Result<Unit> {
        var path = "users/unknown/blocks/$blockedUserId"
        return try {
            val uid = requireUserId()
            require(blockedUserId.isNotBlank() && blockedUserId != uid)
            path = "users/$uid/blocks/$blockedUserId"
            db.collection("users").document(uid).collection("blocks").document(blockedUserId).set(
                mapOf(
                    "userId" to uid,
                    "blockedUserId" to blockedUserId,
                    "reason" to reason.take(200),
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun submitReport(
        reportedUserId: String,
        roomId: String?,
        reason: String,
        details: String
    ): Result<Unit> {
        var path = "reports"
        return try {
            val uid = requireUserId()
            require(reportedUserId.isNotBlank() && reportedUserId != uid)
            val reportRef = db.collection("reports").document()
            path = reportRef.path
            val payload = mutableMapOf<String, Any>(
                "reporterId" to uid,
                "reportedUserId" to reportedUserId,
                "reason" to reason.take(80),
                "details" to details.take(500),
                "createdAt" to FieldValue.serverTimestamp()
            )
            if (!roomId.isNullOrBlank()) {
                payload["roomId"] = roomId
            }
            reportRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    private fun logStreamError(error: Throwable, op: OperationType, path: String, uid: String) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) return
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(exceptionToLog, op, path)
        }
    }
}
