package com.example.data.model

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "chats")
data class ChatEntity(
    @PrimaryKey val id: String,
    val contactName: String,
    val contactPhone: String,
    val avatarColor: Int,
    val isPinned: Boolean = false,
    val isArchived: Boolean = false,
    val unreadCount: Int = 0,
    val lastMessage: String = "",
    val lastMessageTime: Long = System.currentTimeMillis(),
    val customBgColorHex: String? = null,
    val customPatternType: String? = null,
    val contactPhotoUri: String? = null,
    val email: String? = null,
    val address: String? = null,
    val isMe: Boolean = false
)

@Entity(tableName = "messages")
data class MessageEntity(
    @PrimaryKey val id: String,
    val chatId: String,
    val senderId: String, // "me" or "contact"
    val text: String,
    val timestamp: Long,
    val isRead: Boolean = false,
    val attachmentPath: String? = null,
    val attachmentType: String = "NONE", // "IMAGE", "FILE", "VOICE", "NONE"
    val voiceDurationSec: Int = 0,
    val isScheduled: Boolean = false,
    val scheduledTime: Long = 0,
    val reactions: String = "", // comma separated emojis, e.g. "❤️,👍"
    val replyToId: String? = null,
    val replyToText: String? = null,
    val status: String = "SENT" // SENT, DELIVERED
)

@Entity(tableName = "presets")
data class PresetEntity(
    @PrimaryKey val id: String,
    val name: String,
    val iconName: String, // "work", "chat", "email", "edit", "star"
    val prompt: String
)
