package com.example.data.local

import kotlinx.coroutines.flow.Flow

class ConversationRepository(private val dao: AssistantDao) {
    val conversations: Flow<List<ConversationEntity>> = dao.observeConversations()

    fun observeMessages(conversationId: Long): Flow<List<MessageEntity>> =
        dao.observeMessages(conversationId)

    suspend fun getMessagesSnapshot(conversationId: Long): List<MessageEntity> =
        dao.getMessagesForConversation(conversationId)

    suspend fun createConversation(title: String): Long {
        val now = System.currentTimeMillis()
        return dao.insertConversation(
            ConversationEntity(
                title = title,
                preview = "",
                createdAt = now,
                updatedAt = now
            )
        )
    }

    suspend fun addMessage(
        conversationId: Long,
        role: MessageRole,
        content: String,
        localImagePath: String? = null,
        isVoiceInput: Boolean = false,
        isSampleResponse: Boolean = false
    ) {
        val now = System.currentTimeMillis()
        dao.insertMessage(
            MessageEntity(
                conversationId = conversationId,
                role = role.name,
                content = content,
                localImagePath = localImagePath,
                isVoiceInput = isVoiceInput,
                isSampleResponse = isSampleResponse,
                timestamp = now
            )
        )
        val existing = dao.getConversationById(conversationId)
        val newTitle = if (existing == null || existing.title == "New chat") {
            if (role == MessageRole.USER) {
                content.trim().take(42).let { if (content.trim().length > 42) "$it…" else it }
            } else {
                existing?.title ?: "New chat"
            }
        } else {
            existing.title
        }
        val preview = content.trim().replace("\n", " ").take(80)
        dao.updateConversationSummary(
            id = conversationId,
            title = newTitle.ifBlank { "New chat" },
            preview = preview,
            updatedAt = now
        )
    }

    suspend fun deleteConversation(id: Long) {
        dao.deleteConversation(id)
    }

    suspend fun clearAll() {
        dao.deleteAllConversations()
    }
}
