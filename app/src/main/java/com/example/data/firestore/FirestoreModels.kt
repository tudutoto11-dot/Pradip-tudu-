package com.example.data.firestore

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class MayaUserProfileDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val userName: String = "Maya User",
    val userBio: String = "Exploring futuristic AI",
    val languageCode: String = "en",
    val autoSpeakReplies: Boolean = true,
    val voiceStyleId: String = "soft",
    val voicePitch: Double = 1.12,
    val speechRate: Double = 0.96,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class MayaChatSessionDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "New Chat",
    val preview: String = "",
    val languageCode: String = "en",
    val messageCount: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class MayaChatMessageDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val sessionId: String = "",
    val sender: String = "USER",
    val text: String = "",
    val samplePreview: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class MayaStudioPromptDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val prompt: String = "",
    val style: String = "Cyberpunk",
    val aspectRatioId: String = "1:1",
    val statusNote: String = "",
    val samplePreview: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null
)
