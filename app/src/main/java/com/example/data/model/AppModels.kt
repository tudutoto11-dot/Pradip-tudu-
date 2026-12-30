package com.example.data.model

enum class AppLanguage(
    val code: String,
    val bcp47: String,
    val displayName: String,
    val nativeName: String
) {
    ENGLISH("en", "en-IN", "English", "English"),
    HINDI("hi", "hi-IN", "Hindi", "हिन्दी");

    companion object {
        fun fromCode(code: String?): AppLanguage =
            entries.firstOrNull { it.code == code } ?: ENGLISH
    }
}

enum class VoiceStyle(
    val id: String,
    val labelEn: String,
    val labelHi: String,
    val defaultPitch: Float,
    val defaultRate: Float
) {
    SOFT_FEMALE("soft", "Soft & Calm", "सौम्य और शांत", 1.12f, 0.94f),
    WARM_FEMALE("warm", "Warm & Natural", "मधुर और स्वाभाविक", 1.04f, 0.98f),
    BRIGHT_FEMALE("bright", "Bright & Expressive", "स्पष्ट और ऊर्जावान", 1.18f, 1.04f);

    companion object {
        fun fromId(id: String?): VoiceStyle =
            entries.firstOrNull { it.id == id } ?: SOFT_FEMALE
    }
}

enum class ImageAspectOption(val id: String, val label: String) {
    SQUARE("1:1", "1:1"),
    LANDSCAPE("16:9", "16:9"),
    PORTRAIT("3:4", "3:4");

    companion object {
        fun fromId(id: String?): ImageAspectOption =
            entries.firstOrNull { it.id == id } ?: SQUARE
    }
}

enum class MessageSender {
    USER,
    MAYA
}

data class UserSettings(
    val userName: String = "Maya User",
    val userBio: String = "Exploring futuristic AI",
    val language: AppLanguage = AppLanguage.ENGLISH,
    val autoSpeakReplies: Boolean = true,
    val voiceStyle: VoiceStyle = VoiceStyle.SOFT_FEMALE,
    val voicePitch: Float = 1.12f,
    val speechRate: Float = 0.96f
)

data class ChatSession(
    val id: String,
    val title: String,
    val preview: String,
    val language: AppLanguage,
    val updatedAt: Long,
    val messageCount: Int
)

data class ChatMessage(
    val id: String = "",
    val sessionId: String,
    val sender: MessageSender,
    val text: String,
    val timestamp: Long,
    val isSamplePreview: Boolean = false
)

data class GeneratedImageRecord(
    val id: String = "",
    val prompt: String,
    val style: String,
    val aspectRatio: ImageAspectOption,
    val statusNote: String,
    val createdAt: Long,
    val isSamplePreview: Boolean = true
)

sealed interface AiReplyResult {
    data class Success(
        val text: String,
        val isSamplePreview: Boolean
    ) : AiReplyResult

    data class Error(val message: String) : AiReplyResult
}

sealed interface AiImageResult {
    data class PreviewReady(
        val enhancedPrompt: String,
        val statusNote: String,
        val isSamplePreview: Boolean
    ) : AiImageResult

    data class Error(val message: String) : AiImageResult
}
