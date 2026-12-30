package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.ai.AiRepository
import com.example.data.firestore.FirestoreChatRepository
import com.example.data.firestore.FirestoreSettingsRepository
import com.example.data.model.AiImageResult
import com.example.data.model.AiReplyResult
import com.example.data.model.AppLanguage
import com.example.data.model.ChatMessage
import com.example.data.model.ChatSession
import com.example.data.model.GeneratedImageRecord
import com.example.data.model.ImageAspectOption
import com.example.data.model.MessageSender
import com.example.data.model.UserSettings
import com.example.data.model.VoiceStyle
import com.example.di.AppContainer
import com.example.firebase.userFriendlyFirestoreMessage
import com.example.voice.MayaSpeechRecognizer
import com.example.voice.MayaTtsManager
import com.example.voice.SpeechState
import com.example.voice.TtsState
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.UUID

@OptIn(ExperimentalCoroutinesApi::class)
class MayaViewModel(
    private val currentUserId: String,
    private val chatRepository: FirestoreChatRepository,
    private val settingsRepository: FirestoreSettingsRepository,
    private val aiRepository: AiRepository,
    private val ttsManager: MayaTtsManager,
    private val speechRecognizer: MayaSpeechRecognizer
) : ViewModel() {

    val isLiveAiConnected: Boolean = aiRepository.isLiveAiConnected
    val currentUserEmail: String = Firebase.auth.currentUser?.email.orEmpty()

    private val _uiEvents = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val uiEvents: SharedFlow<String> = _uiEvents.asSharedFlow()

    val settings: StateFlow<UserSettings> = settingsRepository.observeSettings(currentUserId)
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            _uiEvents.tryEmit(
                userFriendlyFirestoreMessage(firestoreError ?: error, "Unable to sync settings.")
            )
            emit(UserSettings())
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = UserSettings()
        )

    val ttsState: StateFlow<TtsState> = ttsManager.state
    val speechState: StateFlow<SpeechState> = speechRecognizer.state

    private val _activeSessionId = MutableStateFlow(UUID.randomUUID().toString())
    val activeSessionId: StateFlow<String> = _activeSessionId.asStateFlow()

    val sessions: StateFlow<List<ChatSession>> = chatRepository.observeSessions(currentUserId)
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            _uiEvents.tryEmit(
                userFriendlyFirestoreMessage(firestoreError ?: error, "Unable to load chat history.")
            )
            emit(emptyList())
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyList()
        )

    val messages: StateFlow<List<ChatMessage>> = _activeSessionId
        .flatMapLatest { sessionId ->
            chatRepository.observeMessages(currentUserId, sessionId)
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    _uiEvents.tryEmit(
                        userFriendlyFirestoreMessage(
                            firestoreError ?: error,
                            "Unable to load messages."
                        )
                    )
                    emit(emptyList())
                }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyList()
        )

    val generatedImages: StateFlow<List<GeneratedImageRecord>> =
        chatRepository.observeGeneratedImages(currentUserId)
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                _uiEvents.tryEmit(
                    userFriendlyFirestoreMessage(
                        firestoreError ?: error,
                        "Unable to load studio records."
                    )
                )
                emit(emptyList())
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5_000),
                initialValue = emptyList()
            )

    private val _isThinking = MutableStateFlow(false)
    val isThinking: StateFlow<Boolean> = _isThinking.asStateFlow()

    private val _streamingReply = MutableStateFlow("")
    val streamingReply: StateFlow<String> = _streamingReply.asStateFlow()

    private val _isGeneratingImage = MutableStateFlow(false)
    val isGeneratingImage: StateFlow<Boolean> = _isGeneratingImage.asStateFlow()

    private val _lastVoiceTranscript = MutableStateFlow("")
    val lastVoiceTranscript: StateFlow<String> = _lastVoiceTranscript.asStateFlow()

    private val _lastMayaVoiceReply = MutableStateFlow("")
    val lastMayaVoiceReply: StateFlow<String> = _lastMayaVoiceReply.asStateFlow()

    private val _studioError = MutableStateFlow<String?>(null)
    val studioError: StateFlow<String?> = _studioError.asStateFlow()

    init {
        viewModelScope.launch {
            settingsRepository.ensureProfileExists().onFailure { error ->
                _uiEvents.emit(
                    userFriendlyFirestoreMessage(error, "Unable to initialize user profile.")
                )
            }
        }
    }

    fun sendMessage(rawText: String, fromVoice: Boolean = false) {
        val text = rawText.trim()
        if (text.isEmpty() || _isThinking.value) return

        val sessionId = _activeSessionId.value
        val currentSettings = settings.value

        if (fromVoice) {
            _lastVoiceTranscript.value = text
        }

        viewModelScope.launch {
            _isThinking.value = true
            _streamingReply.value = ""
            try {
                val historyBefore = chatRepository.getMessagesOnce(sessionId)
                    .getOrElse { emptyList() }

                val userWrite = chatRepository.appendMessage(
                    sessionId = sessionId,
                    sender = MessageSender.USER,
                    text = text,
                    language = currentSettings.language,
                    isSamplePreview = false
                )
                userWrite.onFailure { error ->
                    _uiEvents.emit(
                        userFriendlyFirestoreMessage(error, "Could not save message to cloud.")
                    )
                }

                val result = aiRepository.generateChatReply(
                    prompt = text,
                    history = historyBefore,
                    language = currentSettings.language,
                    onPartialText = { partial ->
                        _streamingReply.value = partial
                        if (fromVoice) {
                            _lastMayaVoiceReply.value = partial
                        }
                    }
                )

                when (result) {
                    is AiReplyResult.Success -> {
                        val savedId = chatRepository.appendMessage(
                            sessionId = sessionId,
                            sender = MessageSender.MAYA,
                            text = result.text,
                            language = currentSettings.language,
                            isSamplePreview = result.isSamplePreview
                        ).getOrElse { error ->
                            _uiEvents.emit(
                                userFriendlyFirestoreMessage(error, "Reply received, but cloud sync failed.")
                            )
                            ""
                        }

                        _streamingReply.value = ""
                        if (fromVoice) {
                            _lastMayaVoiceReply.value = result.text
                        }
                        if (currentSettings.autoSpeakReplies || fromVoice) {
                            ttsManager.speak(
                                text = result.text,
                                language = currentSettings.language,
                                pitch = currentSettings.voicePitch,
                                rate = currentSettings.speechRate,
                                messageId = savedId.ifBlank { null }
                            )
                        }
                    }

                    is AiReplyResult.Error -> {
                        _streamingReply.value = ""
                        if (fromVoice) {
                            _lastMayaVoiceReply.value = result.message
                        }
                        _uiEvents.emit(result.message)
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } finally {
                _streamingReply.value = ""
                _isThinking.value = false
            }
        }
    }

    fun startNewChat() {
        ttsManager.stop()
        speechRecognizer.stopListening()
        _streamingReply.value = ""
        _activeSessionId.value = UUID.randomUUID().toString()
    }

    fun selectSession(sessionId: String) {
        ttsManager.stop()
        _streamingReply.value = ""
        _activeSessionId.value = sessionId
    }

    fun clearActiveChat() {
        ttsManager.stop()
        _streamingReply.value = ""
        val sessionId = _activeSessionId.value
        viewModelScope.launch {
            chatRepository.clearSessionMessages(sessionId).onFailure { error ->
                _uiEvents.emit(userFriendlyFirestoreMessage(error, "Could not clear chat."))
            }
        }
    }

    fun deleteSession(sessionId: String) {
        viewModelScope.launch {
            chatRepository.deleteSession(sessionId).onFailure { error ->
                _uiEvents.emit(userFriendlyFirestoreMessage(error, "Could not delete chat."))
            }
            if (_activeSessionId.value == sessionId) {
                _activeSessionId.value = UUID.randomUUID().toString()
            }
        }
    }

    fun clearAllHistory() {
        ttsManager.stop()
        _streamingReply.value = ""
        viewModelScope.launch {
            chatRepository.clearAllHistory().onFailure { error ->
                _uiEvents.emit(userFriendlyFirestoreMessage(error, "Could not clear history."))
            }
            _activeSessionId.value = UUID.randomUUID().toString()
        }
    }

    fun toggleSpeechForMessage(message: ChatMessage) {
        val currentTts = ttsState.value
        if (currentTts.isSpeaking && currentTts.activeMessageId == message.id) {
            ttsManager.stop()
        } else {
            val s = settings.value
            ttsManager.speak(
                text = message.text,
                language = s.language,
                pitch = s.voicePitch,
                rate = s.speechRate,
                messageId = message.id
            )
        }
    }

    fun testFemaleVoice(sampleText: String) {
        val s = settings.value
        ttsManager.speak(
            text = sampleText,
            language = s.language,
            pitch = s.voicePitch,
            rate = s.speechRate,
            messageId = "voice_test_preview"
        )
    }

    fun stopSpeaking() {
        ttsManager.stop()
    }

    fun startVoiceListening(onRecognized: (String) -> Unit) {
        ttsManager.stop()
        speechRecognizer.startListening(settings.value.language) { transcript ->
            onRecognized(transcript)
        }
    }

    fun stopVoiceListening() {
        speechRecognizer.stopListening()
    }

    fun clearSpeechError() {
        speechRecognizer.clearError()
    }

    fun generateImagePreview(
        prompt: String,
        style: String,
        aspectRatio: ImageAspectOption
    ) {
        if (_isGeneratingImage.value) return
        _studioError.value = null
        val currentLang = settings.value.language
        viewModelScope.launch {
            _isGeneratingImage.value = true
            try {
                when (val result = aiRepository.generateImage(prompt, style, aspectRatio, currentLang)) {
                    is AiImageResult.PreviewReady -> Unit
                    is AiImageResult.Error -> {
                        _studioError.value = result.message
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } finally {
                _isGeneratingImage.value = false
            }
        }
    }

    fun deleteGeneratedImageRecord(id: String) {
        viewModelScope.launch {
            chatRepository.deleteGeneratedImageRecord(id).onFailure { error ->
                _uiEvents.emit(userFriendlyFirestoreMessage(error, "Could not delete prompt record."))
            }
        }
    }

    fun updateProfile(name: String, bio: String) {
        viewModelScope.launch {
            settingsRepository.updateProfile(name, bio).onFailure { error ->
                _uiEvents.emit(userFriendlyFirestoreMessage(error, "Could not save profile."))
            }
        }
    }

    fun setLanguage(language: AppLanguage) {
        viewModelScope.launch {
            settingsRepository.setLanguage(language).onFailure { error ->
                _uiEvents.emit(userFriendlyFirestoreMessage(error, "Could not save language."))
            }
            val s = settings.value
            ttsManager.applyVoiceConfiguration(language, s.voicePitch, s.speechRate)
        }
    }

    fun setAutoSpeak(enabled: Boolean) {
        viewModelScope.launch {
            settingsRepository.setAutoSpeak(enabled).onFailure { error ->
                _uiEvents.emit(userFriendlyFirestoreMessage(error, "Could not update voice setting."))
            }
            if (!enabled) ttsManager.stop()
        }
    }

    fun setVoiceStyle(style: VoiceStyle) {
        viewModelScope.launch {
            settingsRepository.setVoiceStyle(style).onFailure { error ->
                _uiEvents.emit(userFriendlyFirestoreMessage(error, "Could not save voice style."))
            }
            ttsManager.applyVoiceConfiguration(settings.value.language, style.defaultPitch, style.defaultRate)
        }
    }

    fun setVoicePitch(pitch: Float) {
        viewModelScope.launch {
            settingsRepository.setVoicePitch(pitch).onFailure { error ->
                _uiEvents.emit(userFriendlyFirestoreMessage(error, "Could not save pitch."))
            }
            ttsManager.applyVoiceConfiguration(settings.value.language, pitch, settings.value.speechRate)
        }
    }

    fun setSpeechRate(rate: Float) {
        viewModelScope.launch {
            settingsRepository.setSpeechRate(rate).onFailure { error ->
                _uiEvents.emit(userFriendlyFirestoreMessage(error, "Could not save speech rate."))
            }
            ttsManager.applyVoiceConfiguration(settings.value.language, settings.value.voicePitch, rate)
        }
    }

    companion object {
        fun provideFactory(
            userId: String,
            container: AppContainer
        ): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                MayaViewModel(
                    currentUserId = userId,
                    chatRepository = container.chatRepository,
                    settingsRepository = container.settingsRepository,
                    aiRepository = container.aiRepository,
                    ttsManager = container.ttsManager,
                    speechRecognizer = container.speechRecognizer
                )
            }
        }
    }
}
