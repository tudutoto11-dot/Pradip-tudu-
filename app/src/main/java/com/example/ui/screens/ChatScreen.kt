package com.example.ui.screens

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.outlined.AddComment
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import coil.compose.AsyncImage
import com.example.R
import com.example.data.model.AppLanguage
import com.example.data.model.ChatMessage
import com.example.data.model.MessageSender
import com.example.data.model.UserSettings
import com.example.ui.components.AnimatedWaveBars
import com.example.ui.components.MayaAvatar
import com.example.ui.components.MayaConfirmDialog
import com.example.ui.components.SampleModeBanner
import com.example.ui.theme.MayaBubbleBorder
import com.example.ui.theme.MayaBubbleSurface
import com.example.ui.theme.UserBubbleEnd
import com.example.ui.theme.UserBubbleStart
import com.example.ui.theme.bodyFontFor
import com.example.ui.theme.localizedStrings
import com.example.voice.SpeechState
import com.example.voice.TtsState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun ChatScreen(
    messages: List<ChatMessage>,
    settings: UserSettings,
    ttsState: TtsState,
    speechState: SpeechState,
    isThinking: Boolean,
    streamingReply: String = "",
    isLiveAiConnected: Boolean,
    onSendMessage: (String, Boolean) -> Unit,
    onToggleSpeak: (ChatMessage) -> Unit,
    onStartVoice: ((String) -> Unit) -> Unit,
    onStopVoice: () -> Unit,
    onClearSpeechError: () -> Unit,
    onClearChat: () -> Unit,
    onNewChat: () -> Unit,
    onOpenVoiceHub: () -> Unit,
    onToggleLanguage: (AppLanguage) -> Unit,
    onShowMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val strings = localizedStrings(settings.language)
    val isHindi = settings.language == AppLanguage.HINDI
    var inputText by remember { mutableStateOf("") }
    var showClearDialog by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()

    val systemSpeechLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == android.app.Activity.RESULT_OK) {
            val matches = result.data?.getStringArrayListExtra(android.speech.RecognizerIntent.EXTRA_RESULTS)
            val recognized = matches?.firstOrNull()?.trim().orEmpty()
            if (recognized.isNotEmpty()) {
                inputText = ""
                onSendMessage(recognized, true)
            }
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            onStartVoice { recognized ->
                inputText = recognized
                onSendMessage(recognized, true)
                inputText = ""
            }
        } else {
            onShowMessage(strings.micPermissionDenied)
        }
    }

    LaunchedEffect(speechState.partialText) {
        if (speechState.isListening && speechState.partialText.isNotEmpty()) {
            inputText = speechState.partialText
        }
    }

    LaunchedEffect(speechState.errorMessage) {
        val err = speechState.errorMessage
        if (!err.isNullOrBlank()) {
            onShowMessage(err)
            onClearSpeechError()
        }
    }

    LaunchedEffect(speechState.needsSystemFallback) {
        if (speechState.needsSystemFallback) {
            onClearSpeechError()
            val intent = android.content.Intent(android.speech.RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(
                    android.speech.RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                    android.speech.RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
                )
                putExtra(android.speech.RecognizerIntent.EXTRA_LANGUAGE, settings.language.bcp47)
                putExtra(android.speech.RecognizerIntent.EXTRA_PROMPT, strings.listeningHint)
            }
            if (intent.resolveActivity(context.packageManager) != null) {
                systemSpeechLauncher.launch(intent)
            } else {
                onShowMessage(
                    if (isHindi) "इस डिवाइस पर वॉइस रिकग्निशन सेवा उपलब्ध नहीं है।"
                    else "Speech recognition service is not available on this device."
                )
            }
        }
    }

    LaunchedEffect(messages.size, isThinking, streamingReply.length) {
        val hasExtra = isThinking || streamingReply.isNotEmpty()
        val totalCount = messages.size + if (hasExtra) 1 else 0
        if (totalCount > 0) {
            listState.animateScrollToItem(totalCount - 1)
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .imePadding()
    ) {
        // Futuristic Top Bar
        Surface(
            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
            tonalElevation = 0.dp
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                MayaAvatar(
                    size = 44.dp,
                    isActive = isThinking,
                    isListening = speechState.isListening,
                    isSpeaking = ttsState.isSpeaking,
                    audioLevel = speechState.rmsLevel,
                    showStatusDot = true
                )
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "MAYA AI",
                        style = MaterialTheme.typography.titleLarge.copy(
                            color = MaterialTheme.colorScheme.onSurface,
                            fontWeight = FontWeight.Bold
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    val subtitleText = when {
                        speechState.isListening -> strings.listeningHint
                        isThinking -> strings.thinkingHint
                        ttsState.isSpeaking -> strings.speakingHint
                        else -> strings.onlineLabel
                    }
                    Text(
                        text = subtitleText,
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontFamily = bodyFontFor(isHindi),
                            color = if (speechState.isListening || ttsState.isSpeaking) {
                                MaterialTheme.colorScheme.secondary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                // Quick Language Pill
                Surface(
                    onClick = {
                        val next = if (settings.language == AppLanguage.ENGLISH) {
                            AppLanguage.HINDI
                        } else {
                            AppLanguage.ENGLISH
                        }
                        onToggleLanguage(next)
                    },
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier.testTag("language_toggle_chip")
                ) {
                    Box(
                        modifier = Modifier
                            .padding(horizontal = 10.dp, vertical = 10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (isHindi) "हिं" else "EN",
                            style = MaterialTheme.typography.labelMedium.copy(
                                color = MaterialTheme.colorScheme.secondary,
                                fontWeight = FontWeight.Bold
                            )
                        )
                    }
                }

                IconButton(
                    onClick = onNewChat,
                    modifier = Modifier.testTag("new_chat_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.AddComment,
                        contentDescription = stringResource(R.string.cd_new_chat),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(22.dp)
                    )
                }

                if (messages.isNotEmpty()) {
                    IconButton(
                        onClick = { showClearDialog = true },
                        modifier = Modifier.testTag("clear_chat_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.DeleteSweep,
                            contentDescription = stringResource(R.string.cd_clear_chat),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }
        }

        // Sample mode banner when Firebase AI Logic is not enabled
        if (!isLiveAiConnected) {
            SampleModeBanner(
                text = strings.sampleModeBanner,
                language = settings.language,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
            )
        }

        // Message List or Hero Empty State
        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            if (messages.isEmpty() && !isThinking) {
                ChatHeroEmptyState(
                    settings = settings,
                    onPromptClick = { onSendMessage(it, false) },
                    onOpenVoiceHub = onOpenVoiceHub,
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 600.dp)
                        .align(Alignment.Center)
                )
            } else {
                LazyColumn(
                    state = listState,
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 680.dp)
                        .align(Alignment.TopCenter)
                ) {
                    items(messages, key = { it.id }) { msg ->
                        ChatMessageBubble(
                            message = msg,
                            language = settings.language,
                            isSpeakingThis = ttsState.isSpeaking && ttsState.activeMessageId == msg.id,
                            onSpeakClick = { onToggleSpeak(msg) },
                            onCopyClick = {
                                copyToClipboard(context, msg.text)
                                onShowMessage(strings.copySuccess)
                            }
                        )
                    }

                    if (isThinking) {
                        item(key = "maya_thinking_indicator") {
                            if (streamingReply.isNotBlank()) {
                                ChatMessageBubble(
                                    message = ChatMessage(
                                        id = "streaming_preview",
                                        sessionId = "active",
                                        sender = MessageSender.MAYA,
                                        text = streamingReply,
                                        timestamp = System.currentTimeMillis()
                                    ),
                                    language = settings.language,
                                    isSpeakingThis = false,
                                    onSpeakClick = {},
                                    onCopyClick = {
                                        copyToClipboard(context, streamingReply)
                                        onShowMessage(strings.copySuccess)
                                    }
                                )
                            } else {
                                MayaThinkingBubble(text = strings.thinkingHint, isHindi = isHindi)
                            }
                        }
                    }
                }
            }
        }

        // Listening live bar
        AnimatedVisibility(
            visible = speechState.isListening,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.5f))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    AnimatedWaveBars(
                        isActive = true,
                        amplitude = (0.4f + speechState.rmsLevel * 0.6f),
                        maxHeight = 22.dp
                    )
                    Text(
                        text = speechState.partialText.ifEmpty { strings.listeningHint },
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontFamily = bodyFontFor(isHindi),
                            color = MaterialTheme.colorScheme.onSurface
                        ),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // Composer Input Bar
        Surface(
            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
            tonalElevation = 2.dp
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 680.dp)
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = inputText,
                    onValueChange = { inputText = it },
                    placeholder = {
                        Text(
                            text = strings.inputPlaceholder,
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontFamily = bodyFontFor(isHindi),
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                            )
                        )
                    },
                    textStyle = MaterialTheme.typography.bodyLarge.copy(
                        fontFamily = bodyFontFor(isHindi),
                        color = MaterialTheme.colorScheme.onSurface
                    ),
                    maxLines = 4,
                    shape = RoundedCornerShape(24.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                        unfocusedBorderColor = MaterialTheme.colorScheme.outline,
                        focusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainer
                    ),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                    keyboardActions = KeyboardActions(
                        onSend = {
                            if (inputText.isNotBlank() && !isThinking) {
                                onSendMessage(inputText, false)
                                inputText = ""
                            }
                        }
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("chat_input_field")
                )

                // Microphone Voice Button
                Surface(
                    onClick = {
                        if (speechState.isListening) {
                            onStopVoice()
                        } else {
                            val hasPerm = ContextCompat.checkSelfPermission(
                                context,
                                Manifest.permission.RECORD_AUDIO
                            ) == PackageManager.PERMISSION_GRANTED
                            if (hasPerm) {
                                onStartVoice { recognized ->
                                    inputText = ""
                                    onSendMessage(recognized, true)
                                }
                            } else {
                                permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                            }
                        }
                    },
                    shape = CircleShape,
                    color = if (speechState.isListening) {
                        MaterialTheme.colorScheme.error
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerHigh
                    },
                    border = BorderStroke(
                        1.dp,
                        if (speechState.isListening) MaterialTheme.colorScheme.error
                        else MaterialTheme.colorScheme.secondary.copy(alpha = 0.6f)
                    ),
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("voice_mic_button")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (speechState.isListening) Icons.Rounded.Stop else Icons.Rounded.Mic,
                            contentDescription = stringResource(
                                if (speechState.isListening) R.string.cd_stop_listening else R.string.cd_voice_input
                            ),
                            tint = if (speechState.isListening) Color.White else MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }

                // Send Gradient Button
                val canSend = inputText.isNotBlank() && !isThinking
                Surface(
                    onClick = {
                        if (canSend) {
                            onSendMessage(inputText, false)
                            inputText = ""
                        }
                    },
                    enabled = canSend,
                    shape = CircleShape,
                    color = Color.Transparent,
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(
                            if (canSend) {
                                Brush.linearGradient(
                                    listOf(
                                        MaterialTheme.colorScheme.primary,
                                        MaterialTheme.colorScheme.secondary
                                    )
                                )
                            } else {
                                Brush.linearGradient(
                                    listOf(
                                        MaterialTheme.colorScheme.surfaceContainerHigh,
                                        MaterialTheme.colorScheme.surfaceContainerHigh
                                    )
                                )
                            }
                        )
                        .testTag("send_message_button")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Send,
                            contentDescription = stringResource(R.string.cd_send_message),
                            tint = if (canSend) Color.White else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f),
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }
    }

    if (showClearDialog) {
        MayaConfirmDialog(
            title = strings.clearChatTitle,
            body = strings.clearChatBody,
            confirmLabel = strings.confirmClear,
            cancelLabel = strings.cancel,
            onConfirm = {
                showClearDialog = false
                onClearChat()
                onShowMessage(strings.chatCleared)
            },
            onDismiss = { showClearDialog = false }
        )
    }
}

@Composable
private fun ChatHeroEmptyState(
    settings: UserSettings,
    onPromptClick: (String) -> Unit,
    onOpenVoiceHub: () -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = localizedStrings(settings.language)
    val isHindi = settings.language == AppLanguage.HINDI
    val previewPainter = if (LocalInspectionMode.current) {
        painterResource(R.drawable.img_maya_hero_bg_1798600234322)
    } else null

    LazyColumn(
        modifier = modifier,
        contentPadding = PaddingValues(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(28.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f))
            ) {
                Box(modifier = Modifier.fillMaxWidth()) {
                    AsyncImage(
                        model = R.drawable.img_maya_hero_bg_1798600234322,
                        contentDescription = stringResource(R.string.cd_hero_background),
                        placeholder = previewPainter,
                        error = previewPainter,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(250.dp)
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(250.dp)
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(
                                        Color.Black.copy(alpha = 0.25f),
                                        MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.90f)
                                    )
                                )
                            )
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        MayaAvatar(
                            size = 104.dp,
                            isActive = true,
                            showStatusDot = true
                        )
                        Spacer(Modifier.height(14.dp))
                        Text(
                            text = strings.heroGreeting,
                            style = MaterialTheme.typography.headlineMedium.copy(
                                fontFamily = if (isHindi) bodyFontFor(true) else MaterialTheme.typography.headlineMedium.fontFamily,
                                color = MaterialTheme.colorScheme.onSurface,
                                fontWeight = FontWeight.Bold
                            )
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = strings.heroSubtitle,
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontFamily = bodyFontFor(isHindi),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            ),
                            modifier = Modifier.padding(horizontal = 8.dp)
                        )
                        Spacer(Modifier.height(16.dp))
                        Surface(
                            onClick = onOpenVoiceHub,
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.18f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.6f)),
                            modifier = Modifier.testTag("hero_voice_hub_button")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 18.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.GraphicEq,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.secondary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = strings.voiceTitle,
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        fontFamily = bodyFontFor(isHindi),
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                )
                            }
                        }
                    }
                }
            }
        }

        items(strings.quickPrompts) { prompt ->
            Surface(
                onClick = { onPromptClick(prompt) },
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.65f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("quick_prompt_card")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = prompt,
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontFamily = bodyFontFor(isHindi),
                            color = MaterialTheme.colorScheme.onSurface
                        ),
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
private fun ChatMessageBubble(
    message: ChatMessage,
    language: AppLanguage,
    isSpeakingThis: Boolean,
    onSpeakClick: () -> Unit,
    onCopyClick: () -> Unit
) {
    val isUser = message.sender == MessageSender.USER
    val isHindi = language == AppLanguage.HINDI || message.text.any { it in '\u0900'..'\u097F' }
    val timeText = remember(message.timestamp) {
        SimpleDateFormat("h:mm a", Locale.getDefault()).format(Date(message.timestamp))
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start,
        verticalAlignment = Alignment.Top
    ) {
        if (!isUser) {
            MayaAvatar(
                size = 34.dp,
                isSpeaking = isSpeakingThis,
                modifier = Modifier.padding(top = 4.dp, end = 8.dp)
            )
        }

        Column(
            horizontalAlignment = if (isUser) Alignment.End else Alignment.Start,
            modifier = Modifier.widthIn(max = 310.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(
                    topStart = if (isUser) 20.dp else 6.dp,
                    topEnd = if (isUser) 6.dp else 20.dp,
                    bottomStart = 20.dp,
                    bottomEnd = 20.dp
                ),
                color = if (isUser) Color.Transparent else MayaBubbleSurface,
                border = if (isUser) null else BorderStroke(1.dp, MayaBubbleBorder)
            ) {
                Box(
                    modifier = if (isUser) {
                        Modifier
                            .background(Brush.linearGradient(listOf(UserBubbleStart, UserBubbleEnd)))
                            .padding(horizontal = 14.dp, vertical = 11.dp)
                    } else {
                        Modifier.padding(horizontal = 14.dp, vertical = 11.dp)
                    }
                ) {
                    Text(
                        text = message.text,
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontFamily = bodyFontFor(isHindi),
                            color = if (isUser) Color.White else MaterialTheme.colorScheme.onSurface
                        )
                    )
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
            ) {
                Text(
                    text = timeText,
                    style = MaterialTheme.typography.labelSmall.copy(
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                    )
                )
                if (!isUser) {
                    IconButton(
                        onClick = onSpeakClick,
                        modifier = Modifier.testTag("speak_message_button")
                    ) {
                        Icon(
                            imageVector = if (isSpeakingThis) Icons.Rounded.Stop else Icons.AutoMirrored.Rounded.VolumeUp,
                            contentDescription = stringResource(
                                if (isSpeakingThis) R.string.cd_stop_speaking else R.string.cd_speak_message
                            ),
                            tint = if (isSpeakingThis) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    IconButton(
                        onClick = onCopyClick,
                        modifier = Modifier.testTag("copy_message_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.ContentCopy,
                            contentDescription = stringResource(R.string.cd_copy_message),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MayaThinkingBubble(text: String, isHindi: Boolean) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        MayaAvatar(size = 34.dp, isActive = true)
        Surface(
            shape = RoundedCornerShape(topStart = 6.dp, topEnd = 20.dp, bottomStart = 20.dp, bottomEnd = 20.dp),
            color = MayaBubbleSurface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f))
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                AnimatedWaveBars(isActive = true, maxHeight = 18.dp, amplitude = 0.8f)
                Text(
                    text = text,
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontFamily = bodyFontFor(isHindi),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                )
            }
        }
    }
}

private fun copyToClipboard(context: Context, text: String) {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
    cm.setPrimaryClip(ClipData.newPlainText("MAYA AI", text))
}
