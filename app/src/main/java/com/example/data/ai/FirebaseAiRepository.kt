package com.example.data.ai

import android.util.Log
import com.example.data.model.AiImageResult
import com.example.data.model.AiReplyResult
import com.example.data.model.AppLanguage
import com.example.data.model.ChatMessage
import com.example.data.model.ImageAspectOption
import com.example.data.model.MessageSender
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout

private const val TAG = "FirebaseAiRepository"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L
private const val MAX_HISTORY_MESSAGES = 16

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

private const val MAYA_SYSTEM_INSTRUCTION = """
You are MAYA, a warm, intelligent, futuristic female AI assistant built for Android.
- Speak naturally, clearly, and concisely so replies sound great when read aloud by a female voice assistant.
- When the user writes in Hindi (Devanagari or Hinglish) or selects Hindi language mode, reply fluently in clear Hindi (Devanagari script) unless asked otherwise.
- When the user selects English, reply in warm, crisp English.
- Avoid excessive markdown tables or symbol clutter since responses are often spoken via Text-to-Speech.
- Stay helpful, honest, and respectful.
"""

/**
 * Real Firebase AI Logic implementation powered by Gemini free-tier models:
 * - Primary: gemini-4-hydrogen (ThinkingLevel.LOW)
 * - Automatic failover: gemini-3.5-flash-lite (ThinkingLevel.MINIMAL)
 *
 * Image generation (gemini-nano-banana-2.1) requires the Firebase Blaze billing plan,
 * so it stays cleanly gated until the user explicitly confirms paid billing.
 */
class FirebaseAiRepository : AiRepository {
    override val isLiveAiConnected: Boolean = true
    override val isLiveImageEnabled: Boolean = false

    private fun createModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            },
            systemInstruction = content { text(MAYA_SYSTEM_INSTRUCTION.trim()) }
        )

    private val primaryModel by lazy {
        // gemini-4-hydrogen defaults to HIGH and rejects MINIMAL with HTTP 400; LOW keeps latency crisp.
        createModel(modelName = "gemini-4-hydrogen", level = ThinkingLevel.LOW)
    }

    private val fallbackModel by lazy {
        createModel(modelName = "gemini-3.5-flash-lite", level = ThinkingLevel.MINIMAL)
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primaryModel) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallbackModel) }
    }

    private fun buildHistory(history: List<ChatMessage>): List<Content> =
        sanitizeHistoryForGemini(history).map { msg ->
            val role = if (msg.sender == MessageSender.USER) "user" else "model"
            content(role) { text(msg.text.trim()) }
        }

    companion object {
        /**
         * Ensures chat history sent to Gemini `startChat(history)` always:
         * 1. Excludes blank messages and keeps at most [MAX_HISTORY_MESSAGES] recent turns.
         * 2. Starts with a USER turn.
         * 3. Strictly alternates USER / MODEL turns (collapsing duplicate consecutive roles).
         * 4. Ends with a MODEL turn so the new USER message never creates back-to-back USER turns.
         */
        internal fun sanitizeHistoryForGemini(history: List<ChatMessage>): List<ChatMessage> {
            val nonBlank = history.filter { it.text.isNotBlank() }.takeLast(MAX_HISTORY_MESSAGES)
            val alternating = mutableListOf<ChatMessage>()
            for (msg in nonBlank) {
                if (alternating.isEmpty()) {
                    if (msg.sender == MessageSender.USER) {
                        alternating.add(msg)
                    }
                } else {
                    val last = alternating.last()
                    if (last.sender == msg.sender) {
                        // Replace duplicate role turn with the latest message of that role.
                        alternating[alternating.lastIndex] = msg
                    } else {
                        alternating.add(msg)
                    }
                }
            }
            if (alternating.isNotEmpty() && alternating.last().sender == MessageSender.USER) {
                alternating.removeAt(alternating.lastIndex)
            }
            return alternating
        }
    }

    override suspend fun generateChatReply(
        prompt: String,
        history: List<ChatMessage>,
        language: AppLanguage,
        onPartialText: (String) -> Unit
    ): AiReplyResult {
        val cleaned = prompt.trim()
        if (cleaned.isEmpty()) {
            return AiReplyResult.Error(
                if (language == AppLanguage.HINDI) "कृपया एक संदेश लिखें या बोलें।"
                else "Please enter or speak a message."
            )
        }

        val effectivePrompt = if (language == AppLanguage.HINDI) {
            "[Language preference: Hindi (Devanagari)]\n$cleaned"
        } else {
            cleaned
        }

        val chatHistory = buildHistory(history)

        return try {
            val fullText = runWithFallback { model ->
                val chat = model.startChat(history = chatHistory)
                val accumulated = StringBuilder()
                chat.sendMessageStream(effectivePrompt).collect { chunk ->
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) {
                        accumulated.append(delta)
                        onPartialText(accumulated.toString())
                    }
                }
                accumulated.toString().trim()
            }

            if (fullText.isNotBlank()) {
                AiReplyResult.Success(text = fullText, isSamplePreview = false)
            } else {
                AiReplyResult.Error(
                    if (language == AppLanguage.HINDI) "Gemini ने खाली उत्तर लौटाया। कृपया पुनः प्रयास करें।"
                    else "Gemini returned an empty response. Please try again."
                )
            }
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Gemini chat request timed out after failover", e)
            AiReplyResult.Error(
                if (language == AppLanguage.HINDI) "अनुरोध का समय समाप्त हो गया। कृपया पुनः प्रयास करें।"
                else "Request timed out. Please check your connection and try again."
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Firebase AI chat generation failed", e)
            val detail = e.localizedMessage?.takeIf { it.isNotBlank() } ?: e.javaClass.simpleName
            AiReplyResult.Error(
                if (language == AppLanguage.HINDI) "MAYA AI उत्तर नहीं मिल सका: $detail"
                else "MAYA AI error: $detail"
            )
        }
    }

    override suspend fun generateImage(
        prompt: String,
        style: String,
        aspectRatio: ImageAspectOption,
        language: AppLanguage
    ): AiImageResult {
        return AiImageResult.Error(
            if (language == AppLanguage.HINDI) {
                "लाइव AI इमेज जनरेशन (gemini-nano-banana-2.1) के लिए Firebase Blaze (पे-एज़-यू-गो) बिलिंग प्लान आवश्यक है। आपकी पुष्टि के बिना पेड बिलिंग सक्षम नहीं की गई है।"
            } else {
                "Live AI image generation (gemini-nano-banana-2.1) requires the Firebase Blaze pay-as-you-go billing plan. Paid billing has not been enabled without your confirmation."
            }
        )
    }
}
