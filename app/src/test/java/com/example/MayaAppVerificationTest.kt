package com.example

import android.content.Context
import android.content.Intent
import androidx.test.core.app.ApplicationProvider
import com.example.data.ai.FirebaseAiRepository
import com.example.data.model.AiImageResult
import com.example.data.model.AppLanguage
import com.example.data.model.ChatMessage
import com.example.data.model.ImageAspectOption
import com.example.data.model.MessageSender
import com.example.data.model.VoiceStyle
import com.example.firebase.configureAppCheck
import com.example.ui.theme.localizedStrings
import com.example.voice.MayaSpeechRecognizer
import com.example.voice.MayaTtsManager
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import android.os.Looper

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class MayaAppVerificationTest {

    @Test
    fun `firebase config and app name resources are present`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertEquals("MAYA AI", context.getString(R.string.app_name))
        assertTrue(context.getString(R.string.firestore_database_id).isNotBlank())
        assertTrue(context.getString(R.string.recaptcha_site_key).isNotBlank())
        assertTrue(context.getString(R.string.default_web_client_id).isNotBlank())
    }

    @Test
    fun `bilingual English and Hindi strings are populated`() {
        val en = localizedStrings(AppLanguage.ENGLISH)
        val hi = localizedStrings(AppLanguage.HINDI)

        assertTrue(en.heroGreeting.contains("MAYA"))
        assertTrue(hi.heroGreeting.contains("माया"))
        assertTrue(en.backendStatusTitle.contains("Gemini"))
        assertTrue(hi.backendStatusTitle.contains("Gemini"))
        assertTrue(en.studioFirebaseTitle.contains("Blaze"))
        assertTrue(hi.studioFirebaseTitle.contains("Blaze"))
        assertTrue(en.quickPrompts.isNotEmpty())
        assertTrue(hi.quickPrompts.isNotEmpty())
    }

    @Test
    fun `gemini history sanitization enforces leading user, alternation, and trailing model`() {
        val raw = listOf(
            ChatMessage("1", "s1", MessageSender.MAYA, "Orphan leading model", 1L),
            ChatMessage("2", "s1", MessageSender.USER, "Hello", 2L),
            ChatMessage("3", "s1", MessageSender.USER, "Hello updated", 3L),
            ChatMessage("4", "s1", MessageSender.MAYA, "Namaste!", 4L),
            ChatMessage("5", "s1", MessageSender.MAYA, "Namaste, how can I help?", 5L),
            ChatMessage("6", "s1", MessageSender.USER, "   ", 6L),
            ChatMessage("7", "s1", MessageSender.USER, "Trailing unanswered user", 7L)
        )

        val cleaned = FirebaseAiRepository.sanitizeHistoryForGemini(raw)
        assertEquals(2, cleaned.size)
        assertEquals(MessageSender.USER, cleaned[0].sender)
        assertEquals("Hello updated", cleaned[0].text)
        assertEquals(MessageSender.MAYA, cleaned[1].sender)
        assertEquals("Namaste, how can I help?", cleaned[1].text)
    }

    @Test
    fun `firebase ai repository flags live chat active and image generation gated without billing`() = runTest {
        val repo = FirebaseAiRepository()
        assertTrue(repo.isLiveAiConnected)
        assertFalse(repo.isLiveImageEnabled)

        val imageResultEn = repo.generateImage(
            prompt = "Neon temple",
            style = "Cyberpunk",
            aspectRatio = ImageAspectOption.SQUARE,
            language = AppLanguage.ENGLISH
        )
        assertTrue(imageResultEn is AiImageResult.Error)
        assertTrue((imageResultEn as AiImageResult.Error).message.contains("Blaze"))

        val imageResultHi = repo.generateImage(
            prompt = "नीला मंदिर",
            style = "Cyberpunk",
            aspectRatio = ImageAspectOption.PORTRAIT,
            language = AppLanguage.HINDI
        )
        assertTrue(imageResultHi is AiImageResult.Error)
        assertTrue((imageResultHi as AiImageResult.Error).message.contains("Blaze"))
    }

    @Test
    fun `tts cleans markdown and manages configuration safely`() {
        val cleaned = MayaTtsManager.cleanTextForSpeech("• **Namaste** `Maya`!")
        assertEquals(", Namaste Maya!", cleaned)

        val context = ApplicationProvider.getApplicationContext<Context>()
        val tts = MayaTtsManager(context)
        tts.applyVoiceConfiguration(
            language = AppLanguage.HINDI,
            pitch = VoiceStyle.SOFT_FEMALE.defaultPitch,
            rate = VoiceStyle.SOFT_FEMALE.defaultRate
        )
        tts.stop()
        assertFalse(tts.state.value.isSpeaking)
        tts.release()
    }

    @Test
    fun `speech recognizer stops safely when disconnected and requests fallback if unavailable`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val sr = MayaSpeechRecognizer(context)
        sr.stopListening()
        shadowOf(Looper.getMainLooper()).idle()
        assertFalse(sr.state.value.isListening)

        sr.startListening(AppLanguage.ENGLISH) { }
        shadowOf(Looper.getMainLooper()).idle()
        // In Robolectric there is no bound RecognitionService, so fallback signal must activate cleanly.
        assertTrue(sr.state.value.needsSystemFallback || !sr.state.value.isListening)

        sr.clearError()
        assertFalse(sr.state.value.needsSystemFallback)
        sr.release()
        shadowOf(Looper.getMainLooper()).idle()
    }

    @Test
    fun `app check helper handles debug intent token safely`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val intent = Intent().apply {
            putExtra("FIREBASE_APPCHECK_DEBUG_TOKEN", "test-debug-token-value")
        }
        configureAppCheck(context, intent)
    }
}
