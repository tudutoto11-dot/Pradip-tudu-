package com.example.data.local

import com.example.data.model.AppLanguage
import com.example.data.model.ChatMessage
import com.example.data.model.ChatSession
import com.example.data.model.GeneratedImageRecord
import com.example.data.model.ImageAspectOption
import com.example.data.model.MessageSender
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class ChatRepository(private val dao: MayaDao) {

    fun observeSessions(): Flow<List<ChatSession>> =
        dao.observeSessions().map { list ->
            list.map { entity ->
                ChatSession(
                    id = entity.id,
                    title = entity.title,
                    preview = entity.preview,
                    language = AppLanguage.fromCode(entity.languageCode),
                    updatedAt = entity.updatedAt,
                    messageCount = entity.messageCount
                )
            }
        }

    fun observeMessages(sessionId: String): Flow<List<ChatMessage>> =
        dao.observeMessages(sessionId).map { list ->
            list.map { entity ->
                ChatMessage(
                    id = entity.id.toString(),
                    sessionId = entity.sessionId,
                    sender = if (entity.isFromUser) MessageSender.USER else MessageSender.MAYA,
                    text = entity.text,
                    timestamp = entity.timestamp,
                    isSamplePreview = entity.isSamplePreview
                )
            }
        }

    suspend fun getMessagesOnce(sessionId: String): List<ChatMessage> =
        dao.getMessagesOnce(sessionId).map { entity ->
            ChatMessage(
                id = entity.id.toString(),
                sessionId = entity.sessionId,
                sender = if (entity.isFromUser) MessageSender.USER else MessageSender.MAYA,
                text = entity.text,
                timestamp = entity.timestamp,
                isSamplePreview = entity.isSamplePreview
            )
        }

    suspend fun ensureSession(
        sessionId: String,
        title: String,
        preview: String,
        language: AppLanguage,
        timestamp: Long = System.currentTimeMillis()
    ) {
        val existingCount = dao.getMessagesOnce(sessionId).size
        dao.upsertSession(
            ChatSessionEntity(
                id = sessionId,
                title = title.take(54).trim().ifEmpty { "New Chat" },
                preview = preview.take(120).trim(),
                languageCode = language.code,
                updatedAt = timestamp,
                messageCount = existingCount
            )
        )
    }

    suspend fun appendMessage(
        sessionId: String,
        sender: MessageSender,
        text: String,
        language: AppLanguage,
        isSamplePreview: Boolean = false
    ): Long {
        val now = System.currentTimeMillis()
        val existingMessages = dao.getMessagesOnce(sessionId)
        val isFirstUserMessage = sender == MessageSender.USER && existingMessages.none { it.isFromUser }
        val title = when {
            isFirstUserMessage -> text.take(48).trim().ifEmpty { "New Chat" }
            existingMessages.isNotEmpty() -> {
                existingMessages.firstOrNull { it.isFromUser }?.text?.take(48)?.trim() ?: text.take(48).trim()
            }
            else -> text.take(48).trim().ifEmpty { "New Chat" }
        }
        val newCount = existingMessages.size + 1

        dao.upsertSession(
            ChatSessionEntity(
                id = sessionId,
                title = title,
                preview = text.replace("\n", " ").take(110).trim(),
                languageCode = language.code,
                updatedAt = now,
                messageCount = newCount
            )
        )

        return dao.insertMessage(
            ChatMessageEntity(
                sessionId = sessionId,
                isFromUser = sender == MessageSender.USER,
                text = text,
                timestamp = now,
                isSamplePreview = isSamplePreview
            )
        )
    }

    suspend fun clearSessionMessages(sessionId: String) {
        dao.clearMessagesForSession(sessionId)
        dao.updateSessionSummary(
            sessionId = sessionId,
            preview = "",
            updatedAt = System.currentTimeMillis(),
            count = 0
        )
    }

    suspend fun deleteSession(sessionId: String) {
        dao.deleteSession(sessionId)
    }

    suspend fun clearAllHistory() {
        dao.deleteAllSessions()
    }

    fun observeGeneratedImages(): Flow<List<GeneratedImageRecord>> =
        dao.observeGeneratedImages().map { list ->
            list.map { entity ->
                GeneratedImageRecord(
                    id = entity.id.toString(),
                    prompt = entity.prompt,
                    style = entity.style,
                    aspectRatio = ImageAspectOption.fromId(entity.aspectRatioId),
                    statusNote = entity.statusNote,
                    createdAt = entity.createdAt,
                    isSamplePreview = entity.isSamplePreview
                )
            }
        }

    suspend fun saveGeneratedImageRecord(
        prompt: String,
        style: String,
        aspectRatio: ImageAspectOption,
        statusNote: String,
        isSamplePreview: Boolean
    ): Long = dao.insertGeneratedImage(
        GeneratedImageEntity(
            prompt = prompt,
            style = style,
            aspectRatioId = aspectRatio.id,
            statusNote = statusNote,
            createdAt = System.currentTimeMillis(),
            isSamplePreview = isSamplePreview
        )
    )

    suspend fun deleteGeneratedImageRecord(id: String) {
        id.toLongOrNull()?.let { dao.deleteGeneratedImage(it) }
    }
}
