package com.example.voice

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognitionService
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import com.example.data.model.AppLanguage
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class SpeechState(
    val isListening: Boolean = false,
    val partialText: String = "",
    val finalText: String = "",
    val rmsLevel: Float = 0f,
    val errorMessage: String? = null,
    val needsSystemFallback: Boolean = false
)

/**
 * Android SpeechRecognizer wrapper supporting Hindi (hi-IN) and English (en-IN).
 * Guards service lifecycle state to prevent "not connected to the recognition service"
 * errors when the recognizer isn't bound or has already ended, and signals fallback to
 * the system RecognizerIntent activity when inline recognition cannot bind.
 */
class MayaSpeechRecognizer(context: Context) {
    private val appContext = context.applicationContext
    private val mainHandler = Handler(Looper.getMainLooper())
    private var recognizer: SpeechRecognizer? = null
    private var isServiceConnected: Boolean = false
    private var isSessionActive: Boolean = false
    private var onFinalResultCallback: ((String) -> Unit)? = null

    private val _state = MutableStateFlow(SpeechState())
    val state: StateFlow<SpeechState> = _state.asStateFlow()

    fun isAvailable(): Boolean =
        resolveRecognitionComponent() != null || isOnDeviceAvailable()

    private fun isOnDeviceAvailable(): Boolean =
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            runCatching { SpeechRecognizer.isOnDeviceRecognitionAvailable(appContext) }.getOrDefault(false)

    private fun resolveRecognitionComponent(): ComponentName? {
        return runCatching {
            val queryIntent = Intent(RecognitionService.SERVICE_INTERFACE)
            val services = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                appContext.packageManager.queryIntentServices(
                    queryIntent,
                    PackageManager.ResolveInfoFlags.of(0L)
                )
            } else {
                @Suppress("DEPRECATION")
                appContext.packageManager.queryIntentServices(queryIntent, 0)
            }
            val info = services.firstOrNull()?.serviceInfo ?: return@runCatching null
            ComponentName(info.packageName, info.name)
        }.getOrNull()
    }

    fun startListening(language: AppLanguage, onResult: (String) -> Unit) {
        mainHandler.post {
            onFinalResultCallback = onResult

            val useOnDevice = isOnDeviceAvailable()
            val serviceComponent = if (!useOnDevice) resolveRecognitionComponent() else null

            if (!useOnDevice && serviceComponent == null) {
                // No inline RecognitionService installed — ask UI to try system voice activity
                _state.value = SpeechState(
                    isListening = false,
                    needsSystemFallback = true
                )
                return@post
            }

            destroyInternal()

            val sr = runCatching {
                when {
                    useOnDevice && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
                        SpeechRecognizer.createOnDeviceSpeechRecognizer(appContext)
                    }
                    serviceComponent != null -> {
                        SpeechRecognizer.createSpeechRecognizer(appContext, serviceComponent)
                    }
                    else -> null
                }
            }.getOrNull()

            if (sr == null) {
                _state.value = SpeechState(
                    isListening = false,
                    needsSystemFallback = true
                )
                return@post
            }

            recognizer = sr
            isServiceConnected = false
            isSessionActive = true

            sr.setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) {
                    isServiceConnected = true
                    _state.value = SpeechState(isListening = true)
                }

                override fun onBeginningOfSpeech() {
                    isServiceConnected = true
                    _state.value = _state.value.copy(isListening = true, errorMessage = null)
                }

                override fun onRmsChanged(rmsdB: Float) {
                    if (!isSessionActive) return
                    val normalized = ((rmsdB + 2f) / 12f).coerceIn(0f, 1f)
                    _state.value = _state.value.copy(rmsLevel = normalized)
                }

                override fun onBufferReceived(buffer: ByteArray?) = Unit

                override fun onEndOfSpeech() {
                    isSessionActive = false
                    _state.value = _state.value.copy(isListening = false, rmsLevel = 0f)
                }

                override fun onError(error: Int) {
                    isSessionActive = false
                    val wasConnected = isServiceConnected
                    isServiceConnected = false

                    val shouldFallback = error == SpeechRecognizer.ERROR_CLIENT ||
                        error == SpeechRecognizer.ERROR_SERVER ||
                        error == SpeechRecognizer.ERROR_RECOGNIZER_BUSY ||
                        (!wasConnected && error != SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS)

                    if (shouldFallback) {
                        destroyInternal()
                        _state.value = SpeechState(
                            isListening = false,
                            needsSystemFallback = true
                        )
                        return
                    }

                    val msg = when (error) {
                        SpeechRecognizer.ERROR_AUDIO -> "Audio recording error"
                        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Microphone permission required"
                        SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT ->
                            "Network issue during voice input"
                        SpeechRecognizer.ERROR_NO_MATCH ->
                            if (language == AppLanguage.HINDI) "आवाज़ साफ़ नहीं सुनाई दी, फिर से कोशिश करें।"
                            else "Didn't catch that. Tap mic and try again."
                        SpeechRecognizer.ERROR_SPEECH_TIMEOUT ->
                            if (language == AppLanguage.HINDI) "कोई आवाज़ नहीं मिली।"
                            else "No speech detected."
                        else -> "Voice input stopped. Please try again."
                    }
                    _state.value = SpeechState(isListening = false, errorMessage = msg)
                }

                override fun onResults(results: Bundle?) {
                    isSessionActive = false
                    isServiceConnected = false
                    val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    val best = matches?.firstOrNull()?.trim().orEmpty()
                    _state.value = SpeechState(isListening = false, finalText = best)
                    if (best.isNotEmpty()) {
                        onFinalResultCallback?.invoke(best)
                    }
                }

                override fun onPartialResults(partialResults: Bundle?) {
                    if (!isSessionActive) return
                    val matches = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    val partial = matches?.firstOrNull()?.trim().orEmpty()
                    if (partial.isNotEmpty()) {
                        _state.value = _state.value.copy(partialText = partial)
                    }
                }

                override fun onEvent(eventType: Int, params: Bundle?) = Unit
            })

            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, language.bcp47)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, language.bcp47)
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
            }

            runCatching {
                sr.startListening(intent)
            }.onFailure {
                isSessionActive = false
                isServiceConnected = false
                destroyInternal()
                _state.value = SpeechState(
                    isListening = false,
                    needsSystemFallback = true
                )
            }
        }
    }

    fun stopListening() {
        mainHandler.post {
            val sr = recognizer
            if (sr != null && isServiceConnected && isSessionActive) {
                runCatching { sr.stopListening() }
            }
            isSessionActive = false
            _state.value = _state.value.copy(isListening = false, rmsLevel = 0f)
        }
    }

    fun clearError() {
        _state.value = _state.value.copy(errorMessage = null, needsSystemFallback = false)
    }

    private fun destroyInternal() {
        val sr = recognizer
        recognizer = null
        val wasConnected = isServiceConnected
        isServiceConnected = false
        isSessionActive = false

        if (sr != null) {
            if (wasConnected) {
                runCatching { sr.cancel() }
            }
            runCatching { sr.destroy() }
        }
    }

    fun release() {
        mainHandler.post {
            destroyInternal()
            onFinalResultCallback = null
        }
    }
}
