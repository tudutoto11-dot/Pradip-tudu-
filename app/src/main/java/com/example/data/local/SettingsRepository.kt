package com.example.data.local

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.AppLanguage
import com.example.data.model.UserSettings
import com.example.data.model.VoiceStyle
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.mayaDataStore by preferencesDataStore(name = "maya_settings")

class SettingsRepository(private val context: Context) {

    private object Keys {
        val USER_NAME = stringPreferencesKey("user_name")
        val USER_BIO = stringPreferencesKey("user_bio")
        val LANGUAGE = stringPreferencesKey("language_code")
        val AUTO_SPEAK = booleanPreferencesKey("auto_speak_replies")
        val VOICE_STYLE = stringPreferencesKey("voice_style_id")
        val VOICE_PITCH = floatPreferencesKey("voice_pitch")
        val SPEECH_RATE = floatPreferencesKey("speech_rate")
    }

    val settingsFlow: Flow<UserSettings> = context.mayaDataStore.data.map { prefs ->
        val voiceStyle = VoiceStyle.fromId(prefs[Keys.VOICE_STYLE])
        UserSettings(
            userName = prefs[Keys.USER_NAME] ?: "Maya User",
            userBio = prefs[Keys.USER_BIO] ?: "Exploring futuristic AI",
            language = AppLanguage.fromCode(prefs[Keys.LANGUAGE]),
            autoSpeakReplies = prefs[Keys.AUTO_SPEAK] ?: true,
            voiceStyle = voiceStyle,
            voicePitch = prefs[Keys.VOICE_PITCH] ?: voiceStyle.defaultPitch,
            speechRate = prefs[Keys.SPEECH_RATE] ?: voiceStyle.defaultRate
        )
    }

    suspend fun updateProfile(name: String, bio: String) {
        context.mayaDataStore.edit { prefs ->
            prefs[Keys.USER_NAME] = name.trim().ifEmpty { "Maya User" }
            prefs[Keys.USER_BIO] = bio.trim().ifEmpty { "Exploring futuristic AI" }
        }
    }

    suspend fun setLanguage(language: AppLanguage) {
        context.mayaDataStore.edit { prefs ->
            prefs[Keys.LANGUAGE] = language.code
        }
    }

    suspend fun setAutoSpeak(enabled: Boolean) {
        context.mayaDataStore.edit { prefs ->
            prefs[Keys.AUTO_SPEAK] = enabled
        }
    }

    suspend fun setVoiceStyle(style: VoiceStyle) {
        context.mayaDataStore.edit { prefs ->
            prefs[Keys.VOICE_STYLE] = style.id
            prefs[Keys.VOICE_PITCH] = style.defaultPitch
            prefs[Keys.SPEECH_RATE] = style.defaultRate
        }
    }

    suspend fun setVoicePitch(pitch: Float) {
        context.mayaDataStore.edit { prefs ->
            prefs[Keys.VOICE_PITCH] = pitch.coerceIn(0.8f, 1.4f)
        }
    }

    suspend fun setSpeechRate(rate: Float) {
        context.mayaDataStore.edit { prefs ->
            prefs[Keys.SPEECH_RATE] = rate.coerceIn(0.65f, 1.35f)
        }
    }
}
