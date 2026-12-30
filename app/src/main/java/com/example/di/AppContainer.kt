package com.example.di

import android.content.Context
import com.example.R
import com.example.data.ai.AiRepository
import com.example.data.ai.FirebaseAiRepository
import com.example.data.firestore.FirestoreChatRepository
import com.example.data.firestore.FirestoreSettingsRepository
import com.example.voice.MayaSpeechRecognizer
import com.example.voice.MayaTtsManager
import com.google.firebase.firestore.FirebaseFirestore

class AppContainer(context: Context) {
    private val appContext = context.applicationContext

    // Always pass the provisioned named database ID (never parameterless Firebase.firestore / getInstance()).
    val firestore: FirebaseFirestore by lazy {
        FirebaseFirestore.getInstance(
            appContext.getString(R.string.firestore_database_id)
        )
    }

    val chatRepository: FirestoreChatRepository by lazy { FirestoreChatRepository(firestore) }
    val settingsRepository: FirestoreSettingsRepository by lazy { FirestoreSettingsRepository(firestore) }
    val aiRepository: AiRepository by lazy { FirebaseAiRepository() }
    val ttsManager: MayaTtsManager by lazy { MayaTtsManager(appContext) }
    val speechRecognizer: MayaSpeechRecognizer by lazy { MayaSpeechRecognizer(appContext) }

    fun release() {
        ttsManager.release()
        speechRecognizer.release()
    }
}
