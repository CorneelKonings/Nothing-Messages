package com.example.data.repository

import android.content.Context
import com.example.data.database.AppDatabase
import com.example.data.model.ChatEntity
import com.example.data.model.MessageEntity
import com.example.data.model.PresetEntity
import com.example.data.model.NoteEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

class MessageRepository(private val context: Context) {
    private val database = AppDatabase.getDatabase(context)
    private val chatDao = database.chatDao()
    private val messageDao = database.messageDao()
    private val presetDao = database.presetDao()
    private val noteDao = database.noteDao()

    val allChats: Flow<List<ChatEntity>> = chatDao.getAllChats()
    val allPresets: Flow<List<PresetEntity>> = presetDao.getAllPresets()
    val allNotes: Flow<List<NoteEntity>> = noteDao.getAllNotes()
    val scheduledMessages: Flow<List<MessageEntity>> = messageDao.getScheduledMessages()

    fun getMessagesForChat(chatId: String): Flow<List<MessageEntity>> {
        return messageDao.getMessagesForChat(chatId)
    }

    suspend fun getMessageById(id: String): MessageEntity? = withContext(Dispatchers.IO) {
        messageDao.getMessageById(id)
    }

    suspend fun clearUnread(chatId: String) = withContext(Dispatchers.IO) {
        chatDao.clearUnreadCount(chatId)
        messageDao.markMessagesAsRead(chatId)
    }

    suspend fun insertMessage(message: MessageEntity) = withContext(Dispatchers.IO) {
        messageDao.insertMessage(message)
        // Update the chat last message and time
        val text = when (message.attachmentType) {
            "IMAGE" -> "📷 Photo attachment"
            "FILE" -> "📁 File attachment"
            "VOICE" -> "🎙️ Voice message"
            else -> message.text
        }
        chatDao.updateLastMessage(message.chatId, text, message.timestamp, 0)
    }

    suspend fun insertReceivedMessage(message: MessageEntity) = withContext(Dispatchers.IO) {
        messageDao.insertMessage(message)
        val text = when (message.attachmentType) {
            "IMAGE" -> "📷 Photo attachment"
            "FILE" -> "📁 File attachment"
            "VOICE" -> "🎙️ Voice message"
            else -> message.text
        }
        chatDao.updateLastMessage(message.chatId, text, message.timestamp, 1)
    }

    suspend fun deleteMessage(message: MessageEntity) = withContext(Dispatchers.IO) {
        messageDao.deleteMessage(message)
    }

    suspend fun updateMessage(message: MessageEntity) = withContext(Dispatchers.IO) {
        messageDao.insertMessage(message) // insert handles replace
    }

    suspend fun insertPreset(preset: PresetEntity) = withContext(Dispatchers.IO) {
        presetDao.insertPreset(preset)
    }

    suspend fun deletePreset(preset: PresetEntity) = withContext(Dispatchers.IO) {
        presetDao.deletePreset(preset)
    }

    suspend fun insertChat(chat: ChatEntity) = withContext(Dispatchers.IO) {
        chatDao.insertChat(chat)
    }

    suspend fun updateChat(chat: ChatEntity) = withContext(Dispatchers.IO) {
        chatDao.updateChat(chat)
    }

    suspend fun getChatById(id: String): ChatEntity? = withContext(Dispatchers.IO) {
        chatDao.getChatById(id)
    }

    suspend fun getChatByPhoneSync(phone: String): ChatEntity? = withContext(Dispatchers.IO) {
        chatDao.getChatByPhone(phone)
    }

    suspend fun insertChatSync(chat: ChatEntity) = withContext(Dispatchers.IO) {
        chatDao.insertChat(chat)
    }

    suspend fun updateLastMessageSync(chatId: String, text: String, time: Long, unread: Int) = withContext(Dispatchers.IO) {
        chatDao.updateLastMessage(chatId, text, time, 0)
    }

    suspend fun insertMessageSync(message: MessageEntity) = withContext(Dispatchers.IO) {
        // Check if message already exists by content and timestamp to avoid duplicate imports
        // In a real app we might use a unique ID from the system SMS provider
        messageDao.insertMessage(message)
    }

    suspend fun clearAllMessages() = withContext(Dispatchers.IO) {
        messageDao.deleteAllMessages()
    }

    suspend fun updateMessageStatus(id: String, status: String) = withContext(Dispatchers.IO) {
        messageDao.updateMessageStatus(id, status)
    }

    suspend fun deliverScheduledMessage(id: String, time: Long) = withContext(Dispatchers.IO) {
        val msg = messageDao.getMessageById(id)
        if (msg != null) {
            messageDao.deliverScheduledMessage(id, time)
            val text = when (msg.attachmentType) {
                "IMAGE" -> "📷 Photo attachment"
                "FILE" -> "📁 File attachment"
                "VOICE" -> "🎙️ Voice message"
                else -> msg.text
            }
            chatDao.updateLastMessage(msg.chatId, text, time, 0)
        }
    }

    suspend fun getNoteById(id: String): NoteEntity? = withContext(Dispatchers.IO) {
        noteDao.getNoteById(id)
    }

    suspend fun insertNote(note: NoteEntity) = withContext(Dispatchers.IO) {
        noteDao.insertNote(note)
    }

    suspend fun updateNote(note: NoteEntity) = withContext(Dispatchers.IO) {
        noteDao.updateNote(note)
    }

    suspend fun deleteNote(note: NoteEntity) = withContext(Dispatchers.IO) {
        noteDao.deleteNote(note)
    }

    // Populate initial database if empty
}
