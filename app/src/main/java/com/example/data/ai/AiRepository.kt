package com.example.data.ai

import com.example.data.model.AiImageResult
import com.example.data.model.AiReplyResult
import com.example.data.model.AppLanguage
import com.example.data.model.ChatMessage
import com.example.data.model.ImageAspectOption

/**
 * Single abstraction for all MAYA AI capabilities (streaming chat and image generation).
 * Backed by [FirebaseAiRepository] using Firebase AI Logic + App Check.
 */
interface AiRepository {
    val isLiveAiConnected: Boolean
    val isLiveImageEnabled: Boolean

    suspend fun generateChatReply(
        prompt: String,
        history: List<ChatMessage>,
        language: AppLanguage,
        onPartialText: (String) -> Unit = {}
    ): AiReplyResult

    suspend fun generateImage(
        prompt: String,
        style: String,
        aspectRatio: ImageAspectOption,
        language: AppLanguage
    ): AiImageResult
}
