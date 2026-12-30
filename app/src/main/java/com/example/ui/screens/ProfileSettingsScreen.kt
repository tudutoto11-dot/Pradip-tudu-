package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.AppLanguage
import com.example.data.model.UserSettings
import com.example.data.model.VoiceStyle
import com.example.ui.components.GradientActionButton
import com.example.ui.components.MayaAvatar
import com.example.ui.theme.AmberNotice
import com.example.ui.theme.MintPulse
import com.example.ui.theme.bodyFontFor
import com.example.ui.theme.localizedStrings
import com.example.voice.TtsState
import java.util.Locale

@Composable
fun ProfileSettingsScreen(
    settings: UserSettings,
    ttsState: TtsState,
    isLiveAiConnected: Boolean,
    userEmail: String = "",
    onSaveProfile: (String, String) -> Unit,
    onSelectLanguage: (AppLanguage) -> Unit,
    onSetAutoSpeak: (Boolean) -> Unit,
    onSelectVoiceStyle: (VoiceStyle) -> Unit,
    onSetPitch: (Float) -> Unit,
    onSetSpeechRate: (Float) -> Unit,
    onTestVoice: (String) -> Unit,
    onStopVoice: () -> Unit,
    onSignOut: () -> Unit = {},
    onShowMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = localizedStrings(settings.language)
    val isHindi = settings.language == AppLanguage.HINDI

    var nameInput by remember { mutableStateOf(settings.userName) }
    var bioInput by remember { mutableStateOf(settings.userBio) }
    var pitchSlider by remember { mutableStateOf(settings.voicePitch) }
    var rateSlider by remember { mutableStateOf(settings.speechRate) }

    LaunchedEffect(settings.userName, settings.userBio) {
        nameInput = settings.userName
        bioInput = settings.userBio
    }
    LaunchedEffect(settings.voicePitch) {
        pitchSlider = settings.voicePitch
    }
    LaunchedEffect(settings.speechRate) {
        rateSlider = settings.speechRate
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        item {
            Text(
                text = strings.profileTitle,
                style = MaterialTheme.typography.headlineLarge.copy(
                    fontFamily = if (isHindi) bodyFontFor(true) else MaterialTheme.typography.headlineLarge.fontFamily,
                    color = MaterialTheme.colorScheme.onSurface
                ),
                modifier = Modifier.fillMaxWidth().widthIn(max = 640.dp)
            )
        }

        // Profile Card
        item {
            Surface(
                modifier = Modifier.fillMaxWidth().widthIn(max = 640.dp),
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f))
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        MayaAvatar(
                            size = 64.dp,
                            isSpeaking = ttsState.isSpeaking,
                            showStatusDot = true
                        )
                        Column {
                            Text(
                                text = settings.userName,
                                style = MaterialTheme.typography.titleLarge.copy(
                                    color = MaterialTheme.colorScheme.onSurface,
                                    fontWeight = FontWeight.Bold
                                )
                            )
                            Text(
                                text = settings.userBio,
                                style = MaterialTheme.typography.bodySmall.copy(
                                    color = MaterialTheme.colorScheme.secondary
                                )
                            )
                            if (userEmail.isNotBlank()) {
                                Text(
                                    text = userEmail,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f)
                                    )
                                )
                            }
                        }
                    }

                    OutlinedTextField(
                        value = nameInput,
                        onValueChange = { nameInput = it },
                        label = {
                            Text(
                                text = strings.profileNameLabel,
                                style = MaterialTheme.typography.labelMedium.copy(fontFamily = bodyFontFor(isHindi))
                            )
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = MaterialTheme.colorScheme.primary,
                            unfocusedBorderColor = MaterialTheme.colorScheme.outline
                        ),
                        modifier = Modifier.fillMaxWidth().testTag("profile_name_input")
                    )

                    OutlinedTextField(
                        value = bioInput,
                        onValueChange = { bioInput = it },
                        label = {
                            Text(
                                text = strings.profileBioLabel,
                                style = MaterialTheme.typography.labelMedium.copy(fontFamily = bodyFontFor(isHindi))
                            )
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = MaterialTheme.colorScheme.primary,
                            unfocusedBorderColor = MaterialTheme.colorScheme.outline
                        ),
                        modifier = Modifier.fillMaxWidth().testTag("profile_bio_input")
                    )

                    GradientActionButton(
                        text = strings.saveProfile,
                        icon = Icons.Rounded.CheckCircle,
                        onClick = {
                            onSaveProfile(nameInput, bioInput)
                            onShowMessage(strings.profileSaved)
                        },
                        testTag = "save_profile_button",
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }

        // Language Selection Card
        item {
            Surface(
                modifier = Modifier.fillMaxWidth().widthIn(max = 640.dp),
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.7f))
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Icon(
                            imageVector = Icons.Rounded.Language,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = strings.settingsLanguage,
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontFamily = bodyFontFor(isHindi),
                                color = MaterialTheme.colorScheme.onSurface,
                                fontWeight = FontWeight.SemiBold
                            )
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        AppLanguage.entries.forEach { lang ->
                            val selected = settings.language == lang
                            Surface(
                                onClick = { onSelectLanguage(lang) },
                                shape = RoundedCornerShape(16.dp),
                                color = if (selected) {
                                    MaterialTheme.colorScheme.primary.copy(alpha = 0.24f)
                                } else {
                                    MaterialTheme.colorScheme.surface
                                },
                                border = BorderStroke(
                                    1.dp,
                                    if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("settings_lang_${lang.code}")
                            ) {
                                Box(
                                    modifier = Modifier.padding(vertical = 14.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        Text(
                                            text = lang.nativeName,
                                            style = MaterialTheme.typography.titleMedium.copy(
                                                fontFamily = bodyFontFor(lang == AppLanguage.HINDI),
                                                color = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                        )
                                        Text(
                                            text = lang.bcp47,
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                color = MaterialTheme.colorScheme.secondary
                                            )
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Female Voice Engine Settings Card
        item {
            Surface(
                modifier = Modifier.fillMaxWidth().widthIn(max = 640.dp),
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.7f))
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.VolumeUp,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.tertiary,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = strings.settingsVoiceSection,
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontFamily = bodyFontFor(isHindi),
                                color = MaterialTheme.colorScheme.onSurface,
                                fontWeight = FontWeight.SemiBold
                            )
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = strings.settingsAutoSpeak,
                                style = MaterialTheme.typography.bodyLarge.copy(
                                    fontFamily = bodyFontFor(isHindi),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            )
                            Text(
                                text = strings.settingsAutoSpeakDesc,
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontFamily = bodyFontFor(isHindi),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            )
                        }
                        Switch(
                            checked = settings.autoSpeakReplies,
                            onCheckedChange = onSetAutoSpeak,
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                                checkedTrackColor = MaterialTheme.colorScheme.primary
                            ),
                            modifier = Modifier.testTag("auto_speak_switch")
                        )
                    }

                    Text(
                        text = strings.settingsVoiceStyle,
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontFamily = bodyFontFor(isHindi),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        VoiceStyle.entries.forEach { style ->
                            val selected = settings.voiceStyle == style
                            Surface(
                                onClick = { onSelectVoiceStyle(style) },
                                shape = RoundedCornerShape(14.dp),
                                color = if (selected) {
                                    MaterialTheme.colorScheme.tertiary.copy(alpha = 0.22f)
                                } else {
                                    MaterialTheme.colorScheme.surface
                                },
                                border = BorderStroke(
                                    1.dp,
                                    if (selected) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.outline
                                ),
                                modifier = Modifier.weight(1f)
                            ) {
                                Box(
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 12.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = if (isHindi) style.labelHi else style.labelEn,
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontFamily = bodyFontFor(isHindi),
                                            color = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                                            fontWeight = FontWeight.Medium
                                        ),
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }

                    Column {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(
                                text = strings.settingsPitch,
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontFamily = bodyFontFor(isHindi),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            )
                            Text(
                                text = String.format(Locale.US, "%.2fx", pitchSlider),
                                style = MaterialTheme.typography.labelSmall.copy(color = MaterialTheme.colorScheme.secondary)
                            )
                        }
                        Slider(
                            value = pitchSlider,
                            onValueChange = { pitchSlider = it },
                            onValueChangeFinished = { onSetPitch(pitchSlider) },
                            valueRange = 0.85f..1.35f,
                            colors = SliderDefaults.colors(
                                thumbColor = MaterialTheme.colorScheme.secondary,
                                activeTrackColor = MaterialTheme.colorScheme.primary
                            ),
                            modifier = Modifier.testTag("voice_pitch_slider")
                        )
                    }

                    Column {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(
                                text = strings.settingsSpeed,
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontFamily = bodyFontFor(isHindi),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            )
                            Text(
                                text = String.format(Locale.US, "%.2fx", rateSlider),
                                style = MaterialTheme.typography.labelSmall.copy(color = MaterialTheme.colorScheme.secondary)
                            )
                        }
                        Slider(
                            value = rateSlider,
                            onValueChange = { rateSlider = it },
                            onValueChangeFinished = { onSetSpeechRate(rateSlider) },
                            valueRange = 0.70f..1.25f,
                            colors = SliderDefaults.colors(
                                thumbColor = MaterialTheme.colorScheme.secondary,
                                activeTrackColor = MaterialTheme.colorScheme.primary
                            ),
                            modifier = Modifier.testTag("voice_speed_slider")
                        )
                    }

                    GradientActionButton(
                        text = if (ttsState.isSpeaking) strings.stopVoiceBtn else strings.testVoiceBtn,
                        icon = if (ttsState.isSpeaking) Icons.Rounded.Stop else Icons.AutoMirrored.Rounded.VolumeUp,
                        onClick = {
                            if (ttsState.isSpeaking) onStopVoice()
                            else onTestVoice(strings.testVoiceSample)
                        },
                        testTag = "test_voice_button",
                        modifier = Modifier.fillMaxWidth()
                    )

                    if (!ttsState.selectedVoiceName.isNullOrBlank()) {
                        Text(
                            text = "Voice: ${ttsState.selectedVoiceName}",
                            style = MaterialTheme.typography.labelSmall.copy(
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                            )
                        )
                    }
                }
            }
        }

        // Security & Backend Status Card
        item {
            Surface(
                modifier = Modifier.fillMaxWidth().widthIn(max = 640.dp),
                shape = RoundedCornerShape(24.dp),
                color = if (isLiveAiConnected) MintPulse.copy(alpha = 0.08f) else AmberNotice.copy(alpha = 0.08f),
                border = BorderStroke(
                    1.dp,
                    if (isLiveAiConnected) MintPulse.copy(alpha = 0.38f) else AmberNotice.copy(alpha = 0.38f)
                )
            ) {
                Row(
                    modifier = Modifier.padding(18.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Icon(
                        imageVector = if (isLiveAiConnected) Icons.Rounded.Security else Icons.Rounded.CloudOff,
                        contentDescription = null,
                        tint = if (isLiveAiConnected) MintPulse else AmberNotice,
                        modifier = Modifier.size(22.dp)
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = strings.backendStatusTitle,
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontFamily = bodyFontFor(isHindi),
                                color = MaterialTheme.colorScheme.onSurface,
                                fontWeight = FontWeight.SemiBold
                            )
                        )
                        Text(
                            text = strings.backendStatusBody,
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontFamily = bodyFontFor(isHindi),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        )
                    }
                }
            }
        }

        // Build & APK Signing Card
        item {
            Surface(
                modifier = Modifier.fillMaxWidth().widthIn(max = 640.dp),
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, MintPulse.copy(alpha = 0.35f))
            ) {
                Row(
                    modifier = Modifier.padding(18.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Security,
                        contentDescription = null,
                        tint = MintPulse,
                        modifier = Modifier.size(22.dp)
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = strings.buildReadyTitle,
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontFamily = bodyFontFor(isHindi),
                                color = MaterialTheme.colorScheme.onSurface,
                                fontWeight = FontWeight.SemiBold
                            )
                        )
                        Text(
                            text = strings.buildReadyBody,
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontFamily = bodyFontFor(isHindi),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        )
                    }
                }
            }
        }

        // Google Account Sign-Out Button
        item {
            OutlinedButton(
                onClick = onSignOut,
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.55f)),
                colors = ButtonDefaults.outlinedButtonColors(
                    contentColor = MaterialTheme.colorScheme.error
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 640.dp)
                    .height(52.dp)
                    .testTag("sign_out_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.Logout,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.size(8.dp))
                Text(
                    text = if (isHindi) "Google खाते से साइन आउट करें" else "Sign out of Google",
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontFamily = bodyFontFor(isHindi),
                        fontWeight = FontWeight.SemiBold
                    )
                )
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}
