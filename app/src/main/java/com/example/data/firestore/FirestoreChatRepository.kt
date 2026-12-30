package com.example.data.firestore

import com.example.data.model.AppLanguage
import com.example.data.model.ChatMessage
import com.example.data.model.ChatSession
import com.example.data.model.GeneratedImageRecord
import com.example.data.model.ImageAspectOption
import com.example.data.model.MessageSender
import com.example.firebase.OperationType
import com.example.firebase.handleFirestoreError
import com.google.firebase.Firebase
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

class FirestoreChatRepository(
    private val db: FirebaseFirestore
) {
    private val auth get() = Firebase.auth

    private fun requireUserId(): String =
        auth.currentUser?.uid?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")

    private fun sessionsCollection(uid: String) =
        db.collection("users").document(uid).collection("sessions")

    private fun messagesCollection(uid: String, sessionId: String) =
        sessionsCollection(uid).document(sessionId).collection("messages")

    private fun studioPromptsCollection(uid: String) =
        db.collection("users").document(uid).collection("studioPrompts")

    fun observeSessions(uid: String): Flow<List<ChatSession>> = flow {
        if (uid.isBlank()) {
            emit(emptyList())
            return@flow
        }
        val path = "users/$uid/sessions"
        emitAll(
            sessionsCollection(uid)
                .orderBy("updatedAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.documents.mapNotNull { docSnap ->
                        val doc = docSnap.toObject(
                            MayaChatSessionDoc::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        ) ?: return@mapNotNull null
                        ChatSession(
                            id = doc.id.ifBlank { docSnap.id },
                            title = doc.title,
                            preview = doc.preview,
                            language = AppLanguage.fromCode(doc.languageCode),
                            updatedAt = doc.updatedAt?.toDate()?.time ?: System.currentTimeMillis(),
                            messageCount = doc.messageCount.toInt().coerceAtLeast(0)
                        )
                    }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val toLog = firestoreError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeMessages(uid: String, sessionId: String): Flow<List<ChatMessage>> = flow {
        if (uid.isBlank() || sessionId.isBlank()) {
            emit(emptyList())
            return@flow
        }
        val path = "users/$uid/sessions/$sessionId/messages"
        emitAll(
            messagesCollection(uid, sessionId)
                .orderBy("createdAt", Query.Direction.ASCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.documents.mapNotNull { docSnap ->
                        val doc = docSnap.toObject(
                            MayaChatMessageDoc::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        ) ?: return@mapNotNull null
                        val sender = MessageSender.entries.firstOrNull { it.name == doc.sender }
                            ?: MessageSender.MAYA
                        ChatMessage(
                            id = doc.id.ifBlank { docSnap.id },
                            sessionId = doc.sessionId.ifBlank { sessionId },
                            sender = sender,
                            text = doc.text,
                            timestamp = doc.createdAt?.toDate()?.time ?: System.currentTimeMillis(),
                            isSamplePreview = doc.samplePreview
                        )
                    }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val toLog = firestoreError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun getMessagesOnce(sessionId: String): Result<List<ChatMessage>> {
        val currentUid = auth.currentUser?.uid
        val path = "users/${currentUid ?: "unauthenticated"}/sessions/$sessionId/messages"
        return try {
            val uid = requireUserId()
            val snapshot = messagesCollection(uid, sessionId)
                .orderBy("createdAt", Query.Direction.ASCENDING)
                .get()
                .await()
            val list = snapshot.documents.mapNotNull { docSnap ->
                val doc = docSnap.toObject(
                    MayaChatMessageDoc::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ) ?: return@mapNotNull null
                val sender = MessageSender.entries.firstOrNull { it.name == doc.sender }
                    ?: MessageSender.MAYA
                ChatMessage(
                    id = doc.id.ifBlank { docSnap.id },
                    sessionId = doc.sessionId.ifBlank { sessionId },
                    sender = sender,
                    text = doc.text,
                    timestamp = doc.createdAt?.toDate()?.time ?: System.currentTimeMillis(),
                    isSamplePreview = doc.samplePreview
                )
            }
            Result.success(list)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, path)
            Result.failure(e)
        }
    }

    suspend fun appendMessage(
        sessionId: String,
        sender: MessageSender,
        text: String,
        language: AppLanguage,
        isSamplePreview: Boolean = false
    ): Result<String> {
        val currentUid = auth.currentUser?.uid
        var opPath = "users/${currentUid ?: "unauthenticated"}/sessions/$sessionId"
        return try {
            val uid = requireUserId()
            val safeText = text.trim().take(12000)
            require(safeText.isNotEmpty()) { "Message text cannot be blank" }

            val sessionRef = sessionsCollection(uid).document(sessionId)
            val existingSession = sessionRef.get().await()

            val preview = safeText.replace("\n", " ").take(110).trim()
            if (!existingSession.exists()) {
                val title = safeText.replace("\n", " ").take(48).trim().ifEmpty { "New Chat" }
                val createSessionPayload = mapOf(
                    "userId" to uid,
                    "title" to title,
                    "preview" to preview,
                    "languageCode" to language.code,
                    "messageCount" to 1L,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                opPath = sessionRef.path
                sessionRef.set(createSessionPayload).await()
            } else {
                val currentTitle = existingSession.getString("title").orEmpty()
                val currentCount = (existingSession.getLong("messageCount") ?: 0L).coerceIn(0L, 4999L)
                val updatedTitle = if (sender == MessageSender.USER && currentTitle.isBlank()) {
                    safeText.replace("\n", " ").take(48).trim().ifEmpty { "New Chat" }
                } else {
                    currentTitle.ifBlank { "New Chat" }
                }
                opPath = sessionRef.path
                sessionRef.update(
                    mapOf(
                        "title" to updatedTitle.take(120),
                        "preview" to preview,
                        "languageCode" to language.code,
                        "messageCount" to currentCount + 1L,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }

            val messageRef = messagesCollection(uid, sessionId).document()
            opPath = messageRef.path
            val messagePayload = mapOf(
                "userId" to uid,
                "sessionId" to sessionId,
                "sender" to sender.name,
                "text" to safeText,
                "samplePreview" to isSamplePreview,
                "createdAt" to FieldValue.serverTimestamp()
            )
            messageRef.set(messagePayload).await()
            Result.success(messageRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, opPath)
            Result.failure(e)
        }
    }

    suspend fun clearSessionMessages(sessionId: String): Result<Unit> {
        val currentUid = auth.currentUser?.uid
        val path = "users/${currentUid ?: "unauthenticated"}/sessions/$sessionId"
        return try {
            val uid = requireUserId()
            val msgsSnap = messagesCollection(uid, sessionId).get().await()
            deleteDocumentsInChunks(msgsSnap.documents.map { it.reference })

            val sessionRef = sessionsCollection(uid).document(sessionId)
            val sessionSnap = sessionRef.get().await()
            if (sessionSnap.exists()) {
                sessionRef.update(
                    mapOf(
                        "preview" to "",
                        "messageCount" to 0L,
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

    suspend fun deleteSession(sessionId: String): Result<Unit> {
        val currentUid = auth.currentUser?.uid
        val path = "users/${currentUid ?: "unauthenticated"}/sessions/$sessionId"
        return try {
            val uid = requireUserId()
            val msgsSnap = messagesCollection(uid, sessionId).get().await()
            deleteDocumentsInChunks(msgsSnap.documents.map { it.reference })
            sessionsCollection(uid).document(sessionId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun clearAllHistory(): Result<Unit> {
        val currentUid = auth.currentUser?.uid
        val path = "users/${currentUid ?: "unauthenticated"}/sessions"
        return try {
            val uid = requireUserId()
            val sessionsSnap = sessionsCollection(uid).get().await()
            for (sessionDoc in sessionsSnap.documents) {
                val msgsSnap = messagesCollection(uid, sessionDoc.id).get().await()
                deleteDocumentsInChunks(msgsSnap.documents.map { it.reference })
                sessionDoc.reference.delete().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    fun observeGeneratedImages(uid: String): Flow<List<GeneratedImageRecord>> = flow {
        if (uid.isBlank()) {
            emit(emptyList())
            return@flow
        }
        val path = "users/$uid/studioPrompts"
        emitAll(
            studioPromptsCollection(uid)
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.documents.mapNotNull { docSnap ->
                        val doc = docSnap.toObject(
                            MayaStudioPromptDoc::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        ) ?: return@mapNotNull null
                        GeneratedImageRecord(
                            id = doc.id.ifBlank { docSnap.id },
                            prompt = doc.prompt,
                            style = doc.style,
                            aspectRatio = ImageAspectOption.fromId(doc.aspectRatioId),
                            statusNote = doc.statusNote,
                            createdAt = doc.createdAt?.toDate()?.time ?: System.currentTimeMillis(),
                            isSamplePreview = doc.samplePreview
                        )
                    }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val toLog = firestoreError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun deleteGeneratedImageRecord(promptId: String): Result<Unit> {
        val currentUid = auth.currentUser?.uid
        val path = "users/${currentUid ?: "unauthenticated"}/studioPrompts/$promptId"
        return try {
            val uid = requireUserId()
            studioPromptsCollection(uid).document(promptId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    private suspend fun deleteDocumentsInChunks(
        refs: List<com.google.firebase.firestore.DocumentReference>
    ) {
        refs.chunked(400).forEach { chunk ->
            val batch = db.batch()
            chunk.forEach { batch.delete(it) }
            batch.commit().await()
        }
    }
}
