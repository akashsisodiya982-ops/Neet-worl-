package com.example.data

import android.content.Context
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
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

class ProfNeetRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireOwner(expectedUid: String): String {
        val current = auth.currentUser?.uid
            ?: throw IllegalStateException("Please sign in with Google to sync your NEET notebook.")
        check(current == expectedUid) { "Account changed; refusing cross-user access." }
        return current
    }

    private fun sanitizeId(raw: String, fallback: String): String {
        val cleaned = raw.replace(Regex("[^a-zA-Z0-9_\\-]"), "").take(120)
        return cleaned.ifBlank { fallback }
    }

    // --- Profile ---

    fun observeProfile(userId: String): Flow<UserProfile?> = flow {
        val uid = requireOwner(userId)
        val path = "users/$uid"
        emitAll(
            db.collection("users").document(uid)
                .snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(
                            UserProfile::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    } else null
                }
                .catch { error ->
                    val fsErr = error.findFirestoreCause()
                    if (fsErr == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fsErr ?: error, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    suspend fun ensureProfile(
        userId: String,
        displayName: String,
    ): Result<Unit> = runFirestoreWrite(OperationType.CREATE, "users/$userId") {
        val uid = requireOwner(userId)
        val ref = db.collection("users").document(uid)
        val existing = ref.get().await()
        if (!existing.exists()) {
            val safeName = displayName.trim().take(80).ifBlank { "NEET Aspirant" }
            ref.set(
                mapOf(
                    "userId" to uid,
                    "displayName" to safeName,
                    "preferredLanguage" to TeachingLanguage.ENGLISH.name,
                    "targetYear" to 2027L,
                    "questionsSolved" to 0L,
                    "correctAnswers" to 0L,
                    "currentStreak" to 0L,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
        }
    }

    suspend fun updateLanguage(userId: String, language: TeachingLanguage): Result<Unit> =
        runFirestoreWrite(OperationType.UPDATE, "users/$userId") {
            val uid = requireOwner(userId)
            db.collection("users").document(uid).update(
                mapOf(
                    "preferredLanguage" to language.name,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
        }

    suspend fun updateTargetYear(userId: String, year: Long): Result<Unit> =
        runFirestoreWrite(OperationType.UPDATE, "users/$userId") {
            val uid = requireOwner(userId)
            val clamped = year.coerceIn(2025L, 2035L)
            db.collection("users").document(uid).update(
                mapOf(
                    "targetYear" to clamped,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
        }

    // --- Sessions & Messages ---

    fun observeSessions(userId: String): Flow<List<StudySession>> = flow {
        val uid = requireOwner(userId)
        val path = "users/$uid/sessions"
        emitAll(
            db.collection("users").document(uid).collection("sessions")
                .orderBy("updatedAt", Query.Direction.DESCENDING)
                .limit(40)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        StudySession::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val fsErr = error.findFirestoreCause()
                    if (fsErr == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fsErr ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeMessages(userId: String, sessionId: String): Flow<List<SessionMessage>> = flow {
        val uid = requireOwner(userId)
        val safeSessionId = sanitizeId(sessionId, "invalid")
        val path = "users/$uid/sessions/$safeSessionId/messages"
        emitAll(
            db.collection("users").document(uid)
                .collection("sessions").document(safeSessionId)
                .collection("messages")
                .orderBy("createdAt", Query.Direction.ASCENDING)
                .limit(120)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        SessionMessage::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val fsErr = error.findFirestoreCause()
                    if (fsErr == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fsErr ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun createSession(
        userId: String,
        title: String,
        subject: NeetSubject,
        chapter: String,
        language: TeachingLanguage,
        preview: String,
    ): Result<String> = runFirestoreWrite(OperationType.CREATE, "users/$userId/sessions") {
        val uid = requireOwner(userId)
        val docRef = db.collection("users").document(uid).collection("sessions").document()
        docRef.set(
            mapOf(
                "userId" to uid,
                "title" to title.trim().take(120).ifBlank { "Prof. NEET Session" },
                "subject" to subject.name,
                "chapter" to chapter.trim().take(120),
                "language" to language.name,
                "messageCount" to 0L,
                "lastPreview" to preview.trim().take(240),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
        ).await()
        docRef.id
    }

    suspend fun appendMessage(
        userId: String,
        sessionId: String,
        role: String,
        text: String,
        hasImage: Boolean,
        nextMessageCount: Long,
        updatedTitle: String? = null,
    ): Result<Unit> = runFirestoreWrite(
        OperationType.WRITE,
        "users/$userId/sessions/$sessionId/messages"
    ) {
        val uid = requireOwner(userId)
        val safeRole = if (role == "MODEL") "MODEL" else "USER"
        val safeText = text.trim().take(20000).ifBlank { "(empty)" }
        val sessionRef = db.collection("users").document(uid)
            .collection("sessions").document(sessionId)
        val msgRef = sessionRef.collection("messages").document()

        val sessionUpdates = mutableMapOf<String, Any>(
            "messageCount" to nextMessageCount.coerceIn(0L, 500L),
            "lastPreview" to safeText.replace("\n", " ").take(240),
            "updatedAt" to FieldValue.serverTimestamp(),
        )
        if (!updatedTitle.isNullOrBlank()) {
            sessionUpdates["title"] = updatedTitle.trim().take(120)
        }

        val batch = db.batch()
        batch.set(
            msgRef,
            mapOf(
                "userId" to uid,
                "role" to safeRole,
                "text" to safeText,
                "hasImage" to hasImage,
                "createdAt" to FieldValue.serverTimestamp(),
            )
        )
        batch.update(sessionRef, sessionUpdates)
        batch.commit().await()
    }

    suspend fun deleteSession(userId: String, sessionId: String): Result<Unit> =
        runFirestoreWrite(OperationType.DELETE, "users/$userId/sessions/$sessionId") {
            val uid = requireOwner(userId)
            val sessionRef = db.collection("users").document(uid)
                .collection("sessions").document(sessionId)
            val msgs = sessionRef.collection("messages").limit(200).get().await()
            val batch = db.batch()
            for (doc in msgs.documents) {
                batch.delete(doc.reference)
            }
            batch.delete(sessionRef)
            batch.commit().await()
        }

    // --- Revision Bookmarks ---

    fun observeBookmarks(userId: String): Flow<List<RevisionBookmark>> = flow {
        val uid = requireOwner(userId)
        val path = "users/$uid/bookmarks"
        emitAll(
            db.collection("users").document(uid).collection("bookmarks")
                .orderBy("updatedAt", Query.Direction.DESCENDING)
                .limit(100)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        RevisionBookmark::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val fsErr = error.findFirestoreCause()
                    if (fsErr == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fsErr ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun saveBookmark(
        userId: String,
        title: String,
        subject: NeetSubject,
        chapter: String,
        kind: BookmarkKind,
        content: String,
        ncertRef: String? = null,
        trick: String? = null,
    ): Result<String> = runFirestoreWrite(OperationType.CREATE, "users/$userId/bookmarks") {
        val uid = requireOwner(userId)
        val docRef = db.collection("users").document(uid).collection("bookmarks").document()
        val payload = buildMap<String, Any?> {
            put("userId", uid)
            put("title", title.trim().take(140).ifBlank { "Saved Note" })
            put("subject", subject.name)
            put("chapter", chapter.trim().take(120))
            put("kind", kind.name)
            put("content", content.trim().take(16000).ifBlank { "—" })
            val cleanNcert = ncertRef?.trim()?.take(200)?.takeIf { it.isNotEmpty() }
            if (cleanNcert != null) put("ncertRef", cleanNcert)
            val cleanTrick = trick?.trim()?.take(2000)?.takeIf { it.isNotEmpty() }
            if (cleanTrick != null) put("trick", cleanTrick)
            put("mastered", false)
            put("createdAt", FieldValue.serverTimestamp())
            put("updatedAt", FieldValue.serverTimestamp())
        }.filterValues { it != null }
        docRef.set(payload).await()
        docRef.id
    }

    suspend fun toggleBookmarkMastered(
        userId: String,
        bookmarkId: String,
        mastered: Boolean,
    ): Result<Unit> = runFirestoreWrite(
        OperationType.UPDATE,
        "users/$userId/bookmarks/$bookmarkId"
    ) {
        val uid = requireOwner(userId)
        db.collection("users").document(uid)
            .collection("bookmarks").document(bookmarkId)
            .update(
                mapOf(
                    "mastered" to mastered,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
    }

    suspend fun deleteBookmark(userId: String, bookmarkId: String): Result<Unit> =
        runFirestoreWrite(OperationType.DELETE, "users/$userId/bookmarks/$bookmarkId") {
            val uid = requireOwner(userId)
            db.collection("users").document(uid)
                .collection("bookmarks").document(bookmarkId)
                .delete().await()
        }

    // --- Drill Attempts & Aggregate Stats ---

    fun observeDrillAttempts(userId: String): Flow<List<DrillAttempt>> = flow {
        val uid = requireOwner(userId)
        val path = "users/$uid/drillAttempts"
        emitAll(
            db.collection("users").document(uid).collection("drillAttempts")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(50)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        DrillAttempt::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val fsErr = error.findFirestoreCause()
                    if (fsErr == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fsErr ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun recordDrillAttempt(
        userId: String,
        question: GeneratedDrillQuestion,
        selectedOption: String,
        correct: Boolean,
    ): Result<Unit> = runFirestoreWrite(OperationType.WRITE, "users/$userId/drillAttempts") {
        val uid = requireOwner(userId)
        val coreSubject = if (question.subject == NeetSubject.GENERAL) {
            NeetSubject.BIOLOGY
        } else {
            question.subject
        }
        val userRef = db.collection("users").document(uid)
        val attemptRef = userRef.collection("drillAttempts").document()

        db.runTransaction { tx ->
            val profileSnap = tx.get(userRef)
            val prevSolved = (profileSnap.getLong("questionsSolved") ?: 0L).coerceAtLeast(0L)
            val prevCorrect = (profileSnap.getLong("correctAnswers") ?: 0L).coerceAtLeast(0L)
            val prevStreak = (profileSnap.getLong("currentStreak") ?: 0L).coerceAtLeast(0L)

            val newSolved = prevSolved + 1L
            val newCorrect = if (correct) prevCorrect + 1L else prevCorrect
            val newStreak = if (correct) prevStreak + 1L else 0L

            tx.set(
                attemptRef,
                mapOf(
                    "userId" to uid,
                    "subject" to coreSubject.name,
                    "chapter" to question.chapter.trim().take(120).ifBlank { "General" },
                    "questionType" to question.questionType.name,
                    "questionText" to question.questionText.trim().take(2000).ifBlank { "Question" },
                    "selectedOption" to selectedOption.trim().take(40).ifBlank { "A" },
                    "correctOption" to question.correctOption.trim().take(40).ifBlank { "A" },
                    "correct" to correct,
                    "trapNote" to question.trapNote.trim().take(1000),
                    "shortcut" to question.shortcut.trim().take(1000),
                    "createdAt" to FieldValue.serverTimestamp(),
                )
            )
            if (profileSnap.exists()) {
                tx.update(
                    userRef,
                    mapOf(
                        "questionsSolved" to newSolved,
                        "correctAnswers" to newCorrect.coerceAtMost(newSolved),
                        "currentStreak" to newStreak,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                )
            }
        }.await()
    }

    private suspend fun <T> runFirestoreWrite(
        op: OperationType,
        path: String,
        block: suspend () -> T,
    ): Result<T> = try {
        Result.success(block())
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, op, path)
        Result.failure(e)
    }

    private fun Throwable.findFirestoreCause(): FirebaseFirestoreException? =
        generateSequence(this) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
}
