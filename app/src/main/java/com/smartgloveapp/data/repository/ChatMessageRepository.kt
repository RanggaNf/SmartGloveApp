package com.smartgloveapp.data.repository

import android.content.Context
import com.smartgloveapp.data.local.database.AppDatabase
import com.smartgloveapp.data.local.entity.ChatMessageEntity
import com.smartgloveapp.ui.screen.ChatMessage
import kotlinx.coroutines.flow.Flow

class ChatMessageRepository(context: Context) {
    private val database = AppDatabase.getInstance(context)
    private val chatMessageDao = database.chatMessageDao()

    // Save a new message
    suspend fun saveMessage(message: ChatMessage) {
        val entity = ChatMessageEntity(
            id = message.id,
            sender = message.sender,
            text = message.text,
            time = message.time,
            isVoiced = message.isVoiced,
            timestamp = System.currentTimeMillis()
        )
        chatMessageDao.insertMessage(entity)
    }

    // Save multiple messages
    suspend fun saveMessages(messages: List<ChatMessage>) {
        messages.forEach { message ->
            saveMessage(message)
        }
    }

    // Load all messages
    fun getAllMessages(): Flow<List<ChatMessageEntity>> {
        return chatMessageDao.getAllMessages()
    }

    // Load all messages synchronously
    suspend fun getAllMessagesSync(): List<ChatMessageEntity> {
        return chatMessageDao.getAllMessagesSync()
    }

    // Delete all messages
    suspend fun deleteAllMessages() {
        chatMessageDao.deleteAllMessages()
    }

    // Delete single message
    suspend fun deleteMessage(messageId: Long) {
        val message = chatMessageDao.getMessageById(messageId)
        if (message != null) {
            chatMessageDao.deleteMessage(message)
        }
    }

    // Convert entity to UI model
    fun entityToChatMessage(entity: ChatMessageEntity): ChatMessage {
        return ChatMessage(
            id = entity.id,
            sender = entity.sender,
            text = entity.text,
            time = entity.time,
            isVoiced = entity.isVoiced
        )
    }

    // Convert entities to UI models
    fun entitiesToChatMessages(entities: List<ChatMessageEntity>): List<ChatMessage> {
        return entities.map { entityToChatMessage(it) }
    }
}
