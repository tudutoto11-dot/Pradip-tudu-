package com.example.data.ai

import com.example.data.model.AiImageResult
import com.example.data.model.AiReplyResult
import com.example.data.model.AppLanguage
import com.example.data.model.ChatMessage
import com.example.data.model.ImageAspectOption

/**
 * Default [AiRepository] used while Firebase AI Logic is not configured in this project.
 * Intentionally avoids returning fake/canned AI answers or hardcoded API keys, and instead
 * returns clear setup errors explaining that Firebase AI Logic is required.
 */
class PlaceholderAiRepository : AiRepository {
    override val isLiveAiConnected: Boolean = false
    override val isLiveImageEnabled: Boolean = false

    override suspend fun generateChatReply(
        prompt: String,
        history: List<ChatMessage>,
        language: AppLanguage,
        onPartialText: (String) -> Unit
    ): AiReplyResult {
        if (prompt.trim().isEmpty()) {
            return AiReplyResult.Error(
                if (language == AppLanguage.HINDI) "कृपया पहले कोई संदेश लिखें।"
                else "Please enter a message first."
            )
        }

        val message = if (language == AppLanguage.HINDI) {
            "Firebase कॉन्फ़िगर नहीं है। लाइव Gemini चैट के लिए Firebase AI Logic सेटअप आवश्यक है (app/google-services.json, Firebase AI Logic और App Check)।"
        } else {
            "Firebase is not configured. Live Gemini chat requires Firebase AI Logic setup (app/google-services.json, Firebase AI Logic, and App Check)."
        }
        return AiReplyResult.Error(message)
    }

    override suspend fun generateImage(
        prompt: String,
        style: String,
        aspectRatio: ImageAspectOption,
        language: AppLanguage
    ): AiImageResult {
        if (prompt.trim().isEmpty()) {
            return AiImageResult.Error(
                if (language == AppLanguage.HINDI) "कृपया इमेज का वर्णन लिखें।"
                else "Please describe the image you want to create."
            )
        }

        val message = if (language == AppLanguage.HINDI) {
            "Firebase कॉन्फ़िगर नहीं है। लाइव AI इमेज जनरेशन के लिए Firebase AI Logic और Blaze प्लान आवश्यक है।"
        } else {
            "Firebase is not configured. Live AI image generation requires Firebase AI Logic (with App Check and a Firebase Blaze billing plan)."
        }
        return AiImageResult.Error(message)
    }
}
