package com.example.data.repository

import com.example.data.local.ConversationDao
import com.example.data.local.ConversationEntity
import com.example.data.local.MemoryDao
import com.example.data.local.MemoryEntity
import com.example.data.local.MessageEntity
import kotlinx.coroutines.flow.Flow

class ConversationRepository(private val dao: ConversationDao) {
    val conversations: Flow<List<ConversationEntity>> = dao.observeConversations()

    fun observeMessages(conversationId: Long): Flow<List<MessageEntity>> =
        dao.observeMessages(conversationId)

    suspend fun createConversation(title: String, languageCode: String): Long {
        val now = System.currentTimeMillis()
        return dao.insertConversation(
            ConversationEntity(
                title = title,
                languageCode = languageCode,
                createdAt = now,
                updatedAt = now
            )
        )
    }

    suspend fun ensureActiveConversation(languageCode: String): Long {
        return dao.getLatestConversation()?.id
            ?: createConversation("Offline Voice Session", languageCode)
    }

    suspend fun addMessage(
        conversationId: Long,
        isUser: Boolean,
        content: String,
        languageCode: String,
        inferenceMs: Long? = null
    ) {
        val now = System.currentTimeMillis()
        dao.insertMessage(
            MessageEntity(
                conversationId = conversationId,
                isUser = isUser,
                content = content,
                languageCode = languageCode,
                inferenceMs = inferenceMs,
                timestamp = now
            )
        )
        if (isUser) {
            val previewTitle = content.trim().take(36).ifBlank { "Voice Session" }
            val existing = dao.getRecentMessages(conversationId, 3)
            if (existing.size <= 1) {
                dao.updateTitleAndTime(conversationId, previewTitle, now)
            } else {
                dao.touchConversation(conversationId, now)
            }
        } else {
            dao.touchConversation(conversationId, now)
        }
    }

    suspend fun getRecentMessages(conversationId: Long, limit: Int = 6): List<MessageEntity> =
        dao.getRecentMessages(conversationId, limit).reversed()

    suspend fun deleteConversation(id: Long) = dao.deleteConversation(id)

    suspend fun clearAllHistory() {
        dao.deleteAllMessages()
        dao.deleteAllConversations()
    }
}

class MemoryRepository(private val dao: MemoryDao) {
    val memories: Flow<List<MemoryEntity>> = dao.observeMemories()

    suspend fun getActiveMemories(limit: Int = 8): List<MemoryEntity> =
        dao.getActiveMemories(limit)

    suspend fun addMemory(content: String, category: String = "Personal") {
        val trimmed = content.trim()
        if (trimmed.isEmpty()) return
        val now = System.currentTimeMillis()
        dao.insertMemory(
            MemoryEntity(
                content = trimmed,
                category = category,
                pinned = true,
                createdAt = now,
                updatedAt = now
            )
        )
    }

    suspend fun togglePinned(memory: MemoryEntity) {
        dao.updateMemory(
            memory.copy(
                pinned = !memory.pinned,
                updatedAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun deleteMemory(id: Long) = dao.deleteMemory(id)

    suspend fun clearAllMemories() = dao.deleteAllMemories()
}
