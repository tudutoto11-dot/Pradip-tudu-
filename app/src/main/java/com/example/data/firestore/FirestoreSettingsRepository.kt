package com.example.data.firestore

import com.example.data.model.AppLanguage
import com.example.data.model.UserSettings
import com.example.data.model.VoiceStyle
import com.example.firebase.OperationType
import com.example.firebase.handleFirestoreError
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class FirestoreSettingsRepository(
    private val db: FirebaseFirestore
) {
    private val auth get() = Firebase.auth

    private fun requireUserId(): String =
        auth.currentUser?.uid?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")

    fun observeSettings(uid: String): Flow<UserSettings> = flow {
        if (uid.isBlank()) {
            emit(UserSettings())
            return@flow
        }
        val docRef = db.collection("users").document(uid)
        val path = docRef.path
        emitAll(
            docRef.snapshots()
                .map { snapshot ->
                    val doc = if (snapshot.exists()) {
                        snapshot.toObject(
                            MayaUserProfileDoc::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    } else {
                        null
                    }
                    if (doc == null) {
                        val fallbackName = auth.currentUser?.displayName
                            ?.trim()
                            ?.take(60)
                            ?.ifEmpty { "Maya User" } ?: "Maya User"
                        UserSettings(userName = fallbackName)
                    } else {
                        val voiceStyle = VoiceStyle.fromId(doc.voiceStyleId)
                        UserSettings(
                            userName = doc.userName.ifBlank { "Maya User" },
                            userBio = doc.userBio.ifBlank { "Exploring futuristic AI" },
                            language = AppLanguage.fromCode(doc.languageCode),
                            autoSpeakReplies = doc.autoSpeakReplies,
                            voiceStyle = voiceStyle,
                            voicePitch = doc.voicePitch.toFloat().coerceIn(0.85f, 1.35f),
                            speechRate = doc.speechRate.toFloat().coerceIn(0.70f, 1.25f)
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
                        handleFirestoreError(toLog, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    suspend fun ensureProfileExists(): Result<Unit> {
        val currentUid = auth.currentUser?.uid
        val path = "users/${currentUid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid)
            val existing = docRef.get().await()
            if (!existing.exists()) {
                val defaultName = auth.currentUser?.displayName
                    ?.trim()
                    ?.take(60)
                    ?.ifEmpty { "Maya User" } ?: "Maya User"
                val payload = mapOf(
                    "userId" to uid,
                    "userName" to defaultName,
                    "userBio" to "Exploring futuristic AI",
                    "languageCode" to AppLanguage.ENGLISH.code,
                    "autoSpeakReplies" to true,
                    "voiceStyleId" to VoiceStyle.SOFT_FEMALE.id,
                    "voicePitch" to VoiceStyle.SOFT_FEMALE.defaultPitch.toDouble(),
                    "speechRate" to VoiceStyle.SOFT_FEMALE.defaultRate.toDouble(),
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

    private suspend fun updateProfileFields(fields: Map<String, Any>): Result<Unit> {
        val currentUid = auth.currentUser?.uid
        val path = "users/${currentUid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid)
            val snapshot = docRef.get().await()
            if (!snapshot.exists()) {
                val defaultName = auth.currentUser?.displayName
                    ?.trim()
                    ?.take(60)
                    ?.ifEmpty { "Maya User" } ?: "Maya User"
                val createPayload = mutableMapOf<String, Any>(
                    "userId" to uid,
                    "userName" to defaultName,
                    "userBio" to "Exploring futuristic AI",
                    "languageCode" to AppLanguage.ENGLISH.code,
                    "autoSpeakReplies" to true,
                    "voiceStyleId" to VoiceStyle.SOFT_FEMALE.id,
                    "voicePitch" to VoiceStyle.SOFT_FEMALE.defaultPitch.toDouble(),
                    "speechRate" to VoiceStyle.SOFT_FEMALE.defaultRate.toDouble(),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                createPayload.putAll(fields)
                docRef.set(createPayload).await()
            } else {
                val updatePayload = fields.toMutableMap()
                updatePayload["updatedAt"] = FieldValue.serverTimestamp()
                docRef.update(updatePayload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateProfile(name: String, bio: String): Result<Unit> {
        val safeName = name.trim().take(60).ifEmpty { "Maya User" }
        val safeBio = bio.trim().take(160)
        return updateProfileFields(
            mapOf(
                "userName" to safeName,
                "userBio" to safeBio
            )
        )
    }

    suspend fun setLanguage(language: AppLanguage): Result<Unit> =
        updateProfileFields(mapOf("languageCode" to language.code))

    suspend fun setAutoSpeak(enabled: Boolean): Result<Unit> =
        updateProfileFields(mapOf("autoSpeakReplies" to enabled))

    suspend fun setVoiceStyle(style: VoiceStyle): Result<Unit> =
        updateProfileFields(
            mapOf(
                "voiceStyleId" to style.id,
                "voicePitch" to style.defaultPitch.toDouble().coerceIn(0.80, 1.40),
                "speechRate" to style.defaultRate.toDouble().coerceIn(0.65, 1.35)
            )
        )

    suspend fun setVoicePitch(pitch: Float): Result<Unit> =
        updateProfileFields(
            mapOf("voicePitch" to pitch.toDouble().coerceIn(0.80, 1.40))
        )

    suspend fun setSpeechRate(rate: Float): Result<Unit> =
        updateProfileFields(
            mapOf("speechRate" to rate.toDouble().coerceIn(0.65, 1.35))
        )
}
