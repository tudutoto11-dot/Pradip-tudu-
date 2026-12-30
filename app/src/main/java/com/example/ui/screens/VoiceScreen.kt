package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.R
import com.example.data.model.AppLanguage
import com.example.data.model.UserSettings
import com.example.ui.components.AnimatedWaveBars
import com.example.ui.components.MayaAvatar
import com.example.ui.components.SampleModeBanner
import com.example.ui.theme.bodyFontFor
import com.example.ui.theme.localizedStrings
import com.example.voice.SpeechState
import com.example.voice.TtsState

@Composable
fun VoiceScreen(
    settings: UserSettings,
    speechState: SpeechState,
    ttsState: TtsState,
    isThinking: Boolean,
    lastTranscript: String,
    lastMayaReply: String,
    isLiveAiConnected: Boolean,
    onStartVoice: () -> Unit,
    onStopVoice: () -> Unit,
    onStopSpeaking: () -> Unit,
    onSpeechResult: (String) -> Unit,
    onClearSpeechError: () -> Unit,
    onSelectLanguage: (AppLanguage) -> Unit,
    onShowMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val strings = localizedStrings(settings.language)
    val isHindi = settings.language == AppLanguage.HINDI

    val systemSpeechLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == android.app.Activity.RESULT_OK) {
            val matches = result.data?.getStringArrayListExtra(android.speech.RecognizerIntent.EXTRA_RESULTS)
            val recognized = matches?.firstOrNull()?.trim().orEmpty()
            if (recognized.isNotEmpty()) {
                onSpeechResult(recognized)
            }
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            onStartVoice()
        } else {
            onShowMessage(strings.micPermissionDenied)
        }
    }

    androidx.compose.runtime.LaunchedEffect(speechState.errorMessage) {
        val err = speechState.errorMessage
        if (!err.isNullOrBlank()) {
            onShowMessage(err)
            onClearSpeechError()
        }
    }

    androidx.compose.runtime.LaunchedEffect(speechState.needsSystemFallback) {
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

    val infinite = rememberInfiniteTransition(label = "voice_orb_halo")
    val ringExpand by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1900, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "ring_expand"
    )

    val statusText = when {
        speechState.isListening -> strings.voiceListening
        isThinking -> strings.voiceThinking
        ttsState.isSpeaking -> strings.voiceSpeaking
        else -> strings.voiceTapToSpeak
    }

    val primary = MaterialTheme.colorScheme.primary
    val secondary = MaterialTheme.colorScheme.secondary
    val tertiary = MaterialTheme.colorScheme.tertiary

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = strings.voiceTitle,
            style = MaterialTheme.typography.headlineLarge.copy(
                fontFamily = if (isHindi) bodyFontFor(true) else MaterialTheme.typography.headlineLarge.fontFamily,
                color = MaterialTheme.colorScheme.onSurface
            )
        )
        Text(
            text = strings.voiceSubtitle,
            style = MaterialTheme.typography.bodyMedium.copy(
                fontFamily = bodyFontFor(isHindi),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        )

        Spacer(Modifier.height(14.dp))

        // Language Switcher Segmented Pill
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(18.dp))
                .background(MaterialTheme.colorScheme.surfaceContainer)
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            AppLanguage.entries.forEach { lang ->
                val selected = settings.language == lang
                Surface(
                    onClick = { onSelectLanguage(lang) },
                    shape = RoundedCornerShape(14.dp),
                    color = if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.28f) else Color.Transparent,
                    border = if (selected) BorderStroke(1.dp, MaterialTheme.colorScheme.primary) else null,
                    modifier = Modifier.testTag("voice_lang_${lang.code}")
                ) {
                    Text(
                        text = lang.nativeName,
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontFamily = bodyFontFor(lang == AppLanguage.HINDI),
                            color = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
                        ),
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp)
                    )
                }
            }
        }

        if (!isLiveAiConnected) {
            Spacer(Modifier.height(12.dp))
            SampleModeBanner(
                text = strings.sampleModeBanner,
                language = settings.language,
                modifier = Modifier.widthIn(max = 520.dp)
            )
        }

        Spacer(Modifier.height(26.dp))

        // Holographic Reactive Avatar Orb
        Box(
            modifier = Modifier.size(256.dp),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val maxR = size.minDimension / 2f
                val active = speechState.isListening || ttsState.isSpeaking || isThinking
                val color = when {
                    speechState.isListening -> secondary
                    ttsState.isSpeaking -> tertiary
                    else -> primary
                }
                if (active) {
                    val r1 = maxR * (0.62f + ringExpand * 0.36f)
                    val a1 = (1f - ringExpand) * 0.45f
                    drawCircle(
                        color = color.copy(alpha = a1),
                        radius = r1,
                        style = Stroke(width = 3f)
                    )
                    val phase2 = (ringExpand + 0.5f) % 1f
                    val r2 = maxR * (0.62f + phase2 * 0.36f)
                    val a2 = (1f - phase2) * 0.35f
                    drawCircle(
                        color = primary.copy(alpha = a2),
                        radius = r2,
                        style = Stroke(width = 2f)
                    )
                } else {
                    drawCircle(
                        color = primary.copy(alpha = 0.16f),
                        radius = maxR * 0.90f,
                        style = Stroke(width = 2f)
                    )
                }
            }

            MayaAvatar(
                size = 186.dp,
                isActive = isThinking,
                isListening = speechState.isListening,
                isSpeaking = ttsState.isSpeaking,
                audioLevel = speechState.rmsLevel,
                showStatusDot = true
            )
        }

        Spacer(Modifier.height(16.dp))

        AnimatedWaveBars(
            isActive = speechState.isListening || ttsState.isSpeaking || isThinking,
            amplitude = if (speechState.isListening) (0.45f + speechState.rmsLevel * 0.55f) else 0.85f,
            maxHeight = 36.dp,
            barCount = 9
        )

        Spacer(Modifier.height(12.dp))

        Text(
            text = statusText,
            style = MaterialTheme.typography.titleMedium.copy(
                fontFamily = bodyFontFor(isHindi),
                color = when {
                    speechState.isListening -> secondary
                    ttsState.isSpeaking -> tertiary
                    else -> MaterialTheme.colorScheme.onSurface
                },
                fontWeight = FontWeight.SemiBold
            ),
            textAlign = TextAlign.Center
        )

        Spacer(Modifier.height(18.dp))

        // Live Transcript / Maya Reply Card
        val liveInput = speechState.partialText.ifEmpty { lastTranscript }
        if (liveInput.isNotBlank() || lastMayaReply.isNotBlank()) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 520.dp),
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.7f))
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (liveInput.isNotBlank()) {
                        Text(
                            text = "“$liveInput”",
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontFamily = bodyFontFor(isHindi),
                                color = secondary
                            )
                        )
                    }
                    if (lastMayaReply.isNotBlank()) {
                        Text(
                            text = lastMayaReply,
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontFamily = bodyFontFor(isHindi),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        )
                    }
                }
            }
            Spacer(Modifier.height(22.dp))
        }

        // Primary Talk / Stop Orb Button
        val isBusyListening = speechState.isListening
        val isBusySpeaking = ttsState.isSpeaking
        Surface(
            onClick = {
                when {
                    isBusyListening -> onStopVoice()
                    isBusySpeaking -> onStopSpeaking()
                    else -> {
                        val hasPerm = ContextCompat.checkSelfPermission(
                            context,
                            Manifest.permission.RECORD_AUDIO
                        ) == PackageManager.PERMISSION_GRANTED
                        if (hasPerm) {
                            onStartVoice()
                        } else {
                            permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                        }
                    }
                }
            },
            shape = CircleShape,
            color = Color.Transparent,
            modifier = Modifier
                .size(84.dp)
                .clip(CircleShape)
                .background(
                    Brush.linearGradient(
                        if (isBusyListening || isBusySpeaking) {
                            listOf(MaterialTheme.colorScheme.error, tertiary)
                        } else {
                            listOf(primary, secondary)
                        }
                    )
                )
                .testTag("voice_orb_action_button")
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = if (isBusyListening || isBusySpeaking) Icons.Rounded.Stop else Icons.Rounded.Mic,
                    contentDescription = stringResource(
                        if (isBusyListening || isBusySpeaking) R.string.cd_stop_listening else R.string.cd_voice_input
                    ),
                    tint = Color.White,
                    modifier = Modifier.size(34.dp)
                )
            }
        }
    }
}
