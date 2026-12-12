package com.example.data.repository

import com.example.data.local.ConversationDao
import com.example.data.local.ConversationEntity
import com.example.data.local.DirectoryPersonDao
import com.example.data.local.DirectoryPersonEntity
import com.example.data.local.MessageDao
import com.example.data.local.MessageEntity
import com.example.data.local.MessageStatus
import com.example.data.local.MessageType
import com.example.data.prefs.UserPreferencesRepository
import com.example.notifications.RelayNotificationManager
import com.example.security.PasswordHasher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.util.UUID

class ChatRepository(
    private val conversationDao: ConversationDao,
    private val messageDao: MessageDao,
    private val directoryPersonDao: DirectoryPersonDao,
    private val prefsRepo: UserPreferencesRepository,
    private val notificationManager: RelayNotificationManager
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val activeConversationId = MutableStateFlow<String?>(null)

    fun setActiveConversation(conversationId: String?) {
        activeConversationId.value = conversationId
        if (conversationId != null) {
            notificationManager.cancelConversationNotification(conversationId)
            scope.launch {
                conversationDao.clearUnread(conversationId)
            }
        }
    }

    fun observeConversations(): Flow<List<ConversationEntity>> =
        conversationDao.observeAllConversations()

    fun observeConversation(conversationId: String): Flow<ConversationEntity?> =
        conversationDao.observeConversation(conversationId)

    fun observeMessages(conversationId: String): Flow<List<MessageEntity>> =
        messageDao.observeMessages(conversationId)

    fun observeSharedMedia(conversationId: String): Flow<List<MessageEntity>> =
        messageDao.observeSharedMedia(conversationId)

    fun observeDirectoryPeople(): Flow<List<DirectoryPersonEntity>> =
        directoryPersonDao.observeAllDirectoryPeople()

    fun searchDirectoryPeople(rawQuery: String): Flow<List<DirectoryPersonEntity>> {
        val cleaned = PasswordHasher.normalizeUsername(rawQuery)
        return if (cleaned.isEmpty()) {
            directoryPersonDao.observeAllDirectoryPeople()
        } else {
            directoryPersonDao.searchByUsernameOrName(cleaned)
        }
    }

    suspend fun ensureSeeded() {
        if (directoryPersonDao.countPeople() == 0) {
            val directoryPeople = listOf(
                DirectoryPersonEntity(
                    username = "maya_chen",
                    displayName = "Maya Chen",
                    roleOrBio = "Sound Designer • San Francisco",
                    avatarKey = "maya",
                    accentColorHex = 0xFF14B8A6,
                    isOnline = true,
                    conversationId = "conv_maya"
                ),
                DirectoryPersonEntity(
                    username = "alex_rivera",
                    displayName = "Alex Rivera",
                    roleOrBio = "Creative Director • Brooklyn",
                    avatarKey = "alex",
                    accentColorHex = 0xFF818CF8,
                    isOnline = true,
                    conversationId = "conv_alex"
                ),
                DirectoryPersonEntity(
                    username = "studio_sync",
                    displayName = "Studio Sync",
                    roleOrBio = "4 members • Maya, Alex, Liam, You",
                    avatarKey = "studio",
                    accentColorHex = 0xFFF59E0B,
                    isOnline = true,
                    isGroup = true,
                    conversationId = "conv_studio"
                ),
                DirectoryPersonEntity(
                    username = "liam_brooks",
                    displayName = "Liam Brooks",
                    roleOrBio = "Motion Artist • Austin",
                    avatarKey = "liam",
                    accentColorHex = 0xFF34D399,
                    isOnline = false,
                    conversationId = "conv_liam"
                ),
                DirectoryPersonEntity(
                    username = "elena_vance",
                    displayName = "Elena Vance",
                    roleOrBio = "Audio Engineer • Seattle",
                    avatarKey = "initials",
                    accentColorHex = 0xFF22D3EE,
                    isOnline = true,
                    conversationId = "conv_elena_vance"
                ),
                DirectoryPersonEntity(
                    username = "noah_patel",
                    displayName = "Noah Patel",
                    roleOrBio = "Mobile Architect • Toronto",
                    avatarKey = "initials",
                    accentColorHex = 0xFF6366F1,
                    isOnline = true,
                    conversationId = "conv_noah_patel"
                ),
                DirectoryPersonEntity(
                    username = "chloe_kim",
                    displayName = "Chloe Kim",
                    roleOrBio = "Visual Storyteller • Seoul",
                    avatarKey = "initials",
                    accentColorHex = 0xFFFB7185,
                    isOnline = true,
                    conversationId = "conv_chloe_kim"
                ),
                DirectoryPersonEntity(
                    username = "omar_farooq",
                    displayName = "Omar Farooq",
                    roleOrBio = "Cinematographer • London",
                    avatarKey = "initials",
                    accentColorHex = 0xFFF59E0B,
                    isOnline = false,
                    conversationId = "conv_omar_farooq"
                ),
                DirectoryPersonEntity(
                    username = "sofia_mendez",
                    displayName = "Sofia Mendez",
                    roleOrBio = "Product Lead • Madrid",
                    avatarKey = "initials",
                    accentColorHex = 0xFF10B981,
                    isOnline = true,
                    conversationId = "conv_sofia_mendez"
                ),
                DirectoryPersonEntity(
                    username = "kai_tanaka",
                    displayName = "Kai Tanaka",
                    roleOrBio = "3D Artist • Tokyo",
                    avatarKey = "initials",
                    accentColorHex = 0xFFA855F7,
                    isOnline = false,
                    conversationId = "conv_kai_tanaka"
                )
            )
            directoryPersonDao.upsertAll(directoryPeople)
        }

        if (conversationDao.getConversationCount() > 0) return

        val now = System.currentTimeMillis()
        val conversations = listOf(
            ConversationEntity(
                id = "conv_maya",
                username = "maya_chen",
                title = "Maya Chen",
                roleOrBio = "Sound Designer • San Francisco",
                avatarKey = "maya",
                accentColorHex = 0xFF14B8A6,
                isOnline = true,
                isPinned = true,
                unreadCount = 1,
                lastMessagePreview = "Just sent the new synth loop — check the waveform!",
                lastMessageType = MessageType.TEXT.name,
                lastMessageTime = now - 180_000L
            ),
            ConversationEntity(
                id = "conv_alex",
                username = "alex_rivera",
                title = "Alex Rivera",
                roleOrBio = "Creative Director • Brooklyn",
                avatarKey = "alex",
                accentColorHex = 0xFF818CF8,
                isOnline = true,
                unreadCount = 0,
                lastMessagePreview = "Can you drop the rooftop sunset shot?",
                lastMessageType = MessageType.TEXT.name,
                lastMessageTime = now - 2_400_000L
            ),
            ConversationEntity(
                id = "conv_studio",
                username = "studio_sync",
                title = "Studio Sync",
                roleOrBio = "4 members • Maya, Alex, Liam, You",
                avatarKey = "studio",
                accentColorHex = 0xFFF59E0B,
                isOnline = true,
                isGroup = true,
                unreadCount = 2,
                lastMessagePreview = "Liam: Uploading the behind-the-scenes clip next",
                lastMessageType = MessageType.TEXT.name,
                lastMessageTime = now - 5_400_000L
            ),
            ConversationEntity(
                id = "conv_liam",
                username = "liam_brooks",
                title = "Liam Brooks",
                roleOrBio = "Motion Artist • Austin",
                avatarKey = "liam",
                accentColorHex = 0xFF34D399,
                isOnline = false,
                unreadCount = 0,
                lastMessagePreview = "Let's test the 60fps render tomorrow morning.",
                lastMessageType = MessageType.TEXT.name,
                lastMessageTime = now - 43_200_000L
            )
        )

        val messages = listOf(
            MessageEntity(
                id = UUID.randomUUID().toString(),
                conversationId = "conv_maya",
                senderName = "Maya Chen",
                isFromMe = false,
                type = MessageType.TEXT.name,
                text = "Hey! Are you around for a quick audio check?",
                createdAt = now - 600_000L,
                status = MessageStatus.READ.name
            ),
            MessageEntity(
                id = UUID.randomUUID().toString(),
                conversationId = "conv_maya",
                senderName = "You",
                isFromMe = true,
                type = MessageType.TEXT.name,
                text = "Always! Send over the mix or drop a voice note.",
                createdAt = now - 420_000L,
                status = MessageStatus.READ.name
            ),
            MessageEntity(
                id = UUID.randomUUID().toString(),
                conversationId = "conv_maya",
                senderName = "Maya Chen",
                isFromMe = false,
                type = MessageType.TEXT.name,
                text = "Just sent the new synth loop — check the waveform!",
                createdAt = now - 180_000L,
                status = MessageStatus.DELIVERED.name
            ),
            MessageEntity(
                id = UUID.randomUUID().toString(),
                conversationId = "conv_alex",
                senderName = "Alex Rivera",
                isFromMe = false,
                type = MessageType.TEXT.name,
                text = "The storyboard frames look sharp.",
                createdAt = now - 3_200_000L,
                status = MessageStatus.READ.name
            ),
            MessageEntity(
                id = UUID.randomUUID().toString(),
                conversationId = "conv_alex",
                senderName = "Alex Rivera",
                isFromMe = false,
                type = MessageType.TEXT.name,
                text = "Can you drop the rooftop sunset shot?",
                createdAt = now - 2_400_000L,
                status = MessageStatus.READ.name
            ),
            MessageEntity(
                id = UUID.randomUUID().toString(),
                conversationId = "conv_studio",
                senderName = "Maya Chen",
                isFromMe = false,
                type = MessageType.TEXT.name,
                text = "Morning crew! Kickoff notes are pinned.",
                createdAt = now - 7_200_000L,
                status = MessageStatus.DELIVERED.name
            ),
            MessageEntity(
                id = UUID.randomUUID().toString(),
                conversationId = "conv_studio",
                senderName = "Liam Brooks",
                isFromMe = false,
                type = MessageType.TEXT.name,
                text = "Uploading the behind-the-scenes clip next",
                createdAt = now - 5_400_000L,
                status = MessageStatus.DELIVERED.name
            ),
            MessageEntity(
                id = UUID.randomUUID().toString(),
                conversationId = "conv_liam",
                senderName = "Liam Brooks",
                isFromMe = false,
                type = MessageType.TEXT.name,
                text = "Let's test the 60fps render tomorrow morning.",
                createdAt = now - 43_200_000L,
                status = MessageStatus.READ.name
            )
        )

        conversationDao.upsertAll(conversations)
        messageDao.insertMessages(messages)
    }

    suspend fun openOrCreateChatForDirectoryPerson(person: DirectoryPersonEntity): String {
        val existingById = conversationDao.getConversation(person.conversationId)
        if (existingById != null) return existingById.id

        val existingByUser = conversationDao.getConversationByUsername(person.username)
        if (existingByUser != null) return existingByUser.id

        val newConv = ConversationEntity(
            id = person.conversationId,
            username = person.username,
            title = person.displayName,
            roleOrBio = person.roleOrBio,
            avatarKey = person.avatarKey,
            accentColorHex = person.accentColorHex,
            isOnline = person.isOnline,
            isGroup = person.isGroup,
            lastMessagePreview = "Connected with @${person.username} offline",
            lastMessageType = MessageType.TEXT.name,
            lastMessageTime = System.currentTimeMillis()
        )
        conversationDao.upsertConversation(newConv)
        return newConv.id
    }

    suspend fun createOrOpenDirectChat(
        name: String,
        role: String,
        usernameRaw: String = ""
    ): String {
        val normalizedUser = if (usernameRaw.isNotBlank()) {
            PasswordHasher.normalizeUsername(usernameRaw)
        } else {
            PasswordHasher.normalizeUsername(name).replace(" ", "_").take(20)
        }

        if (normalizedUser.isNotBlank()) {
            val directoryMatch = directoryPersonDao.getByUsername(normalizedUser)
            if (directoryMatch != null) {
                return openOrCreateChatForDirectoryPerson(directoryMatch)
            }
            val existingByUser = conversationDao.getConversationByUsername(normalizedUser)
            if (existingByUser != null) return existingByUser.id
        }

        val existing = conversationDao.observeAllConversations().first()
            .firstOrNull { it.title.equals(name.trim(), ignoreCase = true) }
        if (existing != null) return existing.id

        val id = "conv_${UUID.randomUUID().toString().take(8)}"
        val palette = listOf(0xFF14B8A6, 0xFFF59E0B, 0xFF22D3EE, 0xFF818CF8, 0xFFFB7185)
        val accent = palette.random()
        val displayTitle = name.trim().ifEmpty { "@$normalizedUser" }
        val cleanRole = role.trim().ifEmpty { "Offline Contact" }

        if (normalizedUser.isNotBlank()) {
            directoryPersonDao.upsertPerson(
                DirectoryPersonEntity(
                    username = normalizedUser,
                    displayName = displayTitle,
                    roleOrBio = cleanRole,
                    avatarKey = "initials",
                    accentColorHex = accent,
                    isOnline = true,
                    conversationId = id
                )
            )
        }

        val newConv = ConversationEntity(
            id = id,
            username = normalizedUser,
            title = displayTitle,
            roleOrBio = cleanRole,
            avatarKey = "initials",
            accentColorHex = accent,
            isOnline = true,
            lastMessagePreview = if (normalizedUser.isNotBlank()) {
                "Say hello to @$normalizedUser!"
            } else {
                "Say hello to $displayTitle!"
            },
            lastMessageType = MessageType.TEXT.name,
            lastMessageTime = System.currentTimeMillis()
        )
        conversationDao.upsertConversation(newConv)
        return id
    }

    suspend fun togglePin(conversationId: String) {
        val conv = conversationDao.getConversation(conversationId) ?: return
        conversationDao.setPinned(conversationId, !conv.isPinned)
    }

    suspend fun toggleMute(conversationId: String) {
        val conv = conversationDao.getConversation(conversationId) ?: return
        conversationDao.setMuted(conversationId, !conv.isMuted)
    }

    suspend fun sendTextMessage(conversationId: String, text: String) {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return
        val senderName = prefsRepo.settings.first().displayName
        val now = System.currentTimeMillis()
        val msgId = UUID.randomUUID().toString()

        val msg = MessageEntity(
            id = msgId,
            conversationId = conversationId,
            senderName = senderName,
            isFromMe = true,
            type = MessageType.TEXT.name,
            text = trimmed,
            createdAt = now,
            status = MessageStatus.SENDING.name
        )
        insertAndUpdateConversation(msg, trimmed)
        scheduleReceiptAndReply(conversationId, msgId, MessageType.TEXT, trimmed)
    }

    suspend fun sendPhotoMessage(conversationId: String, mediaUri: String, caption: String) {
        val senderName = prefsRepo.settings.first().displayName
        val now = System.currentTimeMillis()
        val msgId = UUID.randomUUID().toString()
        val cleanCaption = caption.trim()
        val preview = if (cleanCaption.isNotEmpty()) "Photo: $cleanCaption" else "Photo"

        val msg = MessageEntity(
            id = msgId,
            conversationId = conversationId,
            senderName = senderName,
            isFromMe = true,
            type = MessageType.PHOTO.name,
            text = cleanCaption,
            mediaUri = mediaUri,
            createdAt = now,
            status = MessageStatus.SENDING.name
        )
        insertAndUpdateConversation(msg, preview)
        scheduleReceiptAndReply(conversationId, msgId, MessageType.PHOTO, cleanCaption)
    }

    suspend fun sendVideoMessage(
        conversationId: String,
        mediaUri: String,
        thumbnailUri: String?,
        durationMs: Long,
        caption: String
    ) {
        val senderName = prefsRepo.settings.first().displayName
        val now = System.currentTimeMillis()
        val msgId = UUID.randomUUID().toString()
        val cleanCaption = caption.trim()
        val preview = if (cleanCaption.isNotEmpty()) "Video: $cleanCaption" else "Video"

        val msg = MessageEntity(
            id = msgId,
            conversationId = conversationId,
            senderName = senderName,
            isFromMe = true,
            type = MessageType.VIDEO.name,
            text = cleanCaption,
            mediaUri = mediaUri,
            thumbnailUri = thumbnailUri,
            mediaDurationMs = durationMs,
            createdAt = now,
            status = MessageStatus.SENDING.name
        )
        insertAndUpdateConversation(msg, preview)
        scheduleReceiptAndReply(conversationId, msgId, MessageType.VIDEO, cleanCaption)
    }

    suspend fun sendVoiceMessage(
        conversationId: String,
        mediaUri: String,
        durationMs: Long,
        waveformCsv: String
    ) {
        val senderName = prefsRepo.settings.first().displayName
        val now = System.currentTimeMillis()
        val msgId = UUID.randomUUID().toString()
        val secs = (durationMs / 1000L).coerceAtLeast(1L)
        val preview = "Voice message (%d:%02d)".format(secs / 60L, secs % 60L)

        val msg = MessageEntity(
            id = msgId,
            conversationId = conversationId,
            senderName = senderName,
            isFromMe = true,
            type = MessageType.VOICE.name,
            mediaUri = mediaUri,
            mediaDurationMs = durationMs,
            waveformCsv = waveformCsv,
            createdAt = now,
            status = MessageStatus.SENDING.name
        )
        insertAndUpdateConversation(msg, preview)
        scheduleReceiptAndReply(conversationId, msgId, MessageType.VOICE, "")
    }

    suspend fun triggerInstantIncomingNotification(conversationId: String? = null) {
        val convs = conversationDao.observeAllConversations().first()
        val target = if (conversationId != null) {
            convs.firstOrNull { it.id == conversationId }
        } else {
            convs.firstOrNull { it.id != activeConversationId.value } ?: convs.firstOrNull()
        } ?: return

        val sampleAlerts = listOf(
            "Saved offline — ready whenever you want to review!",
            "Just finished recording a quick voice memo for you.",
            "Check out the framing on this shot when you have a sec.",
            "Let's catch up right here in Relay!"
        )
        deliverIncomingReply(target.id, sampleAlerts.random(), forceNotify = true)
    }

    private suspend fun insertAndUpdateConversation(message: MessageEntity, preview: String) {
        messageDao.insertMessage(message)
        val conv = conversationDao.getConversation(message.conversationId) ?: return
        conversationDao.upsertConversation(
            conv.copy(
                lastMessagePreview = preview,
                lastMessageType = message.type,
                lastMessageTime = message.createdAt,
                unreadCount = 0
            )
        )
    }

    private fun scheduleReceiptAndReply(
        conversationId: String,
        messageId: String,
        type: MessageType,
        captionOrText: String
    ) {
        scope.launch {
            delay(200L)
            messageDao.updateMessageStatus(messageId, MessageStatus.SENT.name)
            delay(300L)
            messageDao.updateMessageStatus(messageId, MessageStatus.DELIVERED.name)
            delay(400L)
            conversationDao.setTyping(conversationId, true)
            messageDao.markOutgoingRead(conversationId)
            delay(1100L)
            conversationDao.setTyping(conversationId, false)

            val replyText = buildContextualReply(type, captionOrText)
            deliverIncomingReply(conversationId, replyText, forceNotify = false)
        }
    }

    private suspend fun deliverIncomingReply(
        conversationId: String,
        replyText: String,
        forceNotify: Boolean
    ) {
        val conv = conversationDao.getConversation(conversationId) ?: return
        val now = System.currentTimeMillis()
        val sender = if (conv.isGroup) "Maya Chen" else conv.title
        val preview = if (conv.isGroup) "$sender: $replyText" else replyText

        val incoming = MessageEntity(
            id = UUID.randomUUID().toString(),
            conversationId = conversationId,
            senderName = sender,
            isFromMe = false,
            type = MessageType.TEXT.name,
            text = replyText,
            createdAt = now,
            status = MessageStatus.DELIVERED.name
        )
        messageDao.insertMessage(incoming)

        val isViewingThisChat = activeConversationId.value == conversationId
        val nextUnread = if (isViewingThisChat) 0 else conv.unreadCount + 1

        conversationDao.upsertConversation(
            conv.copy(
                isTyping = false,
                unreadCount = nextUnread,
                lastMessagePreview = preview,
                lastMessageType = MessageType.TEXT.name,
                lastMessageTime = now
            )
        )

        val settings = prefsRepo.settings.first()
        if (settings.notificationsEnabled && !conv.isMuted && (!isViewingThisChat || forceNotify)) {
            notificationManager.showIncomingMessageNotification(
                conversationId = conversationId,
                senderName = conv.title,
                messagePreview = preview,
                isGroup = conv.isGroup
            )
        }
    }

    private fun buildContextualReply(type: MessageType, text: String): String {
        return when (type) {
            MessageType.PHOTO -> if (text.isNotBlank()) {
                "Love that shot — \"$text\" fits the mood perfectly!"
            } else {
                "Whoa, super crisp photo! Saved right in our thread."
            }
            MessageType.VIDEO -> if (text.isNotBlank()) {
                "Watched the clip (\"$text\") — playback looks super smooth!"
            } else {
                "Just watched your video clip! The motion looks awesome."
            }
            MessageType.VOICE -> "Got your voice note! Loud and clear — sounds great."
            MessageType.TEXT -> {
                val lower = text.lowercase()
                when {
                    "hi" in lower || "hello" in lower || "hey" in lower ->
                        "Hey there! Good to hear from you — what's new?"
                    "?" in lower ->
                        "Yes, totally! Everything is saved locally and ready."
                    "photo" in lower || "pic" in lower || "video" in lower ->
                        "Send it over whenever you're ready — I'll check the preview!"
                    else ->
                        "Got it! Everything looks right on track."
                }
            }
        }
    }
}
