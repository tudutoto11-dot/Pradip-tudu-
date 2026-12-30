package com.example.voice

import android.content.Context
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
import com.example.data.model.AppLanguage
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.util.Locale
import java.util.UUID

data class TtsState(
    val isReady: Boolean = false,
    val isSpeaking: Boolean = false,
    val activeMessageId: String? = null,
    val selectedVoiceName: String? = null,
    val error: String? = null
)

/**
 * Android TextToSpeech manager tuned for a natural female AI voice in English (en-IN/en-US)
 * and Hindi (hi-IN).
 */
class MayaTtsManager(context: Context) : TextToSpeech.OnInitListener {
    private val appContext = context.applicationContext
    private var tts: TextToSpeech? = TextToSpeech(appContext, this)

    private val _state = MutableStateFlow(TtsState())
    val state: StateFlow<TtsState> = _state.asStateFlow()

    @Volatile
    private var currentLanguage: AppLanguage = AppLanguage.ENGLISH
    @Volatile
    private var currentPitch: Float = 1.12f
    @Volatile
    private var currentRate: Float = 0.96f

    private val femaleVoiceHints = listOf(
        "female", "heera", "priya", "lekha", "veena", "raveena", "aditi",
        "samantha", "karen", "moira", "tessa", "sfg", "hif", "hid", "ene",
        "eng-ind", "hin-ind", "iol", "iog", "tpc", "tpd", "f-us", "f-in"
    )

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                override fun onStart(utteranceId: String?) {
                    _state.update { it.copy(isSpeaking = true, error = null) }
                }

                override fun onDone(utteranceId: String?) {
                    _state.update { it.copy(isSpeaking = false, activeMessageId = null) }
                }

                @Deprecated("Deprecated in Java")
                override fun onError(utteranceId: String?) {
                    _state.update {
                        it.copy(
                            isSpeaking = false,
                            activeMessageId = null,
                            error = "Voice playback error"
                        )
                    }
                }

                override fun onError(utteranceId: String?, errorCode: Int) {
                    _state.update {
                        it.copy(
                            isSpeaking = false,
                            activeMessageId = null,
                            error = "Voice playback error ($errorCode)"
                        )
                    }
                }
            })
            _state.update { it.copy(isReady = true, error = null) }
            applyVoiceConfiguration(currentLanguage, currentPitch, currentRate)
        } else {
            _state.update {
                it.copy(
                    isReady = false,
                    error = "Text-to-Speech engine unavailable on this device."
                )
            }
        }
    }

    fun applyVoiceConfiguration(language: AppLanguage, pitch: Float, rate: Float) {
        currentLanguage = language
        currentPitch = pitch.coerceIn(0.8f, 1.4f)
        currentRate = rate.coerceIn(0.65f, 1.35f)

        val engine = tts ?: return
        if (!_state.value.isReady) return

        val targetLocale = when (language) {
            AppLanguage.HINDI -> Locale.forLanguageTag("hi-IN")
            AppLanguage.ENGLISH -> Locale.forLanguageTag("en-IN")
        }

        val langResult = runCatching { engine.setLanguage(targetLocale) }.getOrDefault(TextToSpeech.LANG_NOT_SUPPORTED)
        if (langResult == TextToSpeech.LANG_MISSING_DATA || langResult == TextToSpeech.LANG_NOT_SUPPORTED) {
            runCatching {
                if (language == AppLanguage.ENGLISH) {
                    engine.setLanguage(Locale.US)
                } else {
                    engine.setLanguage(Locale.forLanguageTag("hi"))
                }
            }
        }

        val chosenVoice = pickBestFemaleVoice(engine, language)
        if (chosenVoice != null) {
            val assigned = runCatching {
                engine.voice = chosenVoice
                true
            }.getOrDefault(false)
            if (assigned) {
                _state.update { it.copy(selectedVoiceName = chosenVoice.name) }
            }
        }

        runCatching {
            engine.setPitch(currentPitch)
            engine.setSpeechRate(currentRate)
        }
    }

    private fun pickBestFemaleVoice(engine: TextToSpeech, language: AppLanguage): Voice? {
        val available = runCatching { engine.voices }.getOrNull() ?: return null
        val targetLangPrefix = if (language == AppLanguage.HINDI) "hi" else "en"
        val candidates = available.filter {
            it.locale.language.equals(targetLangPrefix, ignoreCase = true) && !it.isNetworkConnectionRequired
        }.ifEmpty {
            available.filter { it.locale.language.equals(targetLangPrefix, ignoreCase = true) }
        }
        if (candidates.isEmpty()) return null

        return candidates.maxByOrNull { voice ->
            val nameLower = voice.name.lowercase()
            val featuresLower = voice.features?.joinToString(" ")?.lowercase().orEmpty()
            var score = 0
            if (language == AppLanguage.ENGLISH && voice.locale.country.equals("IN", ignoreCase = true)) {
                score += 20
            }
            if (language == AppLanguage.HINDI && voice.locale.country.equals("IN", ignoreCase = true)) {
                score += 30
            }
            if (femaleVoiceHints.any { it in nameLower || it in featuresLower }) {
                score += 50
            }
            if ("male" in nameLower && "female" !in nameLower) {
                score -= 60
            }
            if (!voice.isNetworkConnectionRequired) {
                score += 10
            }
            score += voice.quality / 100
            score
        }
    }

    fun speak(
        text: String,
        language: AppLanguage,
        pitch: Float,
        rate: Float,
        messageId: String? = null
    ) {
        val engine = tts ?: return
        if (!_state.value.isReady) {
            _state.update { it.copy(error = "Voice engine is initializing...") }
            return
        }

        val cleanedText = cleanTextForSpeech(text)
        if (cleanedText.isEmpty()) return

        applyVoiceConfiguration(language, pitch, rate)
        val utteranceId = UUID.randomUUID().toString()
        val params = Bundle()
        _state.update {
            it.copy(
                isSpeaking = true,
                activeMessageId = messageId,
                error = null
            )
        }
        val result = runCatching {
            engine.speak(cleanedText, TextToSpeech.QUEUE_FLUSH, params, utteranceId)
        }.getOrDefault(TextToSpeech.ERROR)
        if (result == TextToSpeech.ERROR) {
            _state.update {
                it.copy(
                    isSpeaking = false,
                    activeMessageId = null,
                    error = "Unable to start speech playback."
                )
            }
        }
    }

    fun stop() {
        runCatching { tts?.stop() }
        _state.update { it.copy(isSpeaking = false, activeMessageId = null) }
    }

    fun release() {
        stop()
        runCatching { tts?.shutdown() }
        tts = null
    }

    companion object {
        internal fun cleanTextForSpeech(text: String): String =
            text
                .replace("•", ",")
                .replace("*", "")
                .replace("`", "")
                .trim()
    }
}
