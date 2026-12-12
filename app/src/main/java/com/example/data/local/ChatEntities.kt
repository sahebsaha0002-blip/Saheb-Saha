package com.example.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

enum class MessageType {
    TEXT,
    PHOTO,
    VIDEO,
    VOICE
}

enum class MessageStatus {
    SENDING,
    SENT,
    DELIVERED,
    READ
}

@Entity(tableName = "user_accounts")
data class UserAccountEntity(
    @PrimaryKey val username: String,
    val displayName: String,
    val roleOrBio: String,
    val passwordHash: String,
    val passwordSalt: String,
    val accentColorHex: Long,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "directory_people")
data class DirectoryPersonEntity(
    @PrimaryKey val username: String,
    val displayName: String,
    val roleOrBio: String,
    val avatarKey: String,
    val accentColorHex: Long,
    val isOnline: Boolean = true,
    val isGroup: Boolean = false,
    val conversationId: String
)

@Entity(tableName = "conversations")
data class ConversationEntity(
    @PrimaryKey val id: String,
    val username: String = "",
    val title: String,
    val roleOrBio: String,
    val avatarKey: String,
    val accentColorHex: Long,
    val isOnline: Boolean = true,
    val isGroup: Boolean = false,
    val isPinned: Boolean = false,
    val isMuted: Boolean = false,
    val isTyping: Boolean = false,
    val unreadCount: Int = 0,
    val lastMessagePreview: String = "",
    val lastMessageType: String = MessageType.TEXT.name,
    val lastMessageTime: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "messages",
    indices = [Index(value = ["conversationId", "createdAt"])]
)
data class MessageEntity(
    @PrimaryKey val id: String,
    val conversationId: String,
    val senderName: String,
    val isFromMe: Boolean,
    val type: String,
    val text: String = "",
    val mediaUri: String? = null,
    val thumbnailUri: String? = null,
    val mediaDurationMs: Long = 0L,
    val waveformCsv: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val status: String = MessageStatus.SENT.name
)
