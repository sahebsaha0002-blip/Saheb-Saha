package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface UserAccountDao {
    @Query("SELECT * FROM user_accounts WHERE username = :username LIMIT 1")
    suspend fun getAccount(username: String): UserAccountEntity?

    @Query("SELECT * FROM user_accounts WHERE username = :username LIMIT 1")
    fun observeAccount(username: String): Flow<UserAccountEntity?>

    @Query("SELECT username FROM user_accounts ORDER BY createdAt DESC")
    fun observeRegisteredUsernames(): Flow<List<String>>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertAccount(account: UserAccountEntity)

    @Query("UPDATE user_accounts SET displayName = :displayName WHERE username = :username")
    suspend fun updateDisplayName(username: String, displayName: String)
}

@Dao
interface DirectoryPersonDao {
    @Query("SELECT * FROM directory_people ORDER BY isOnline DESC, displayName ASC")
    fun observeAllDirectoryPeople(): Flow<List<DirectoryPersonEntity>>

    @Query(
        """
        SELECT * FROM directory_people
        WHERE username LIKE '%' || :normalizedQuery || '%'
           OR displayName LIKE '%' || :normalizedQuery || '%'
        ORDER BY
          CASE WHEN username = :normalizedQuery THEN 0
               WHEN username LIKE :normalizedQuery || '%' THEN 1
               ELSE 2 END,
          isOnline DESC,
          displayName ASC
        """
    )
    fun searchByUsernameOrName(normalizedQuery: String): Flow<List<DirectoryPersonEntity>>

    @Query("SELECT * FROM directory_people WHERE username = :username LIMIT 1")
    suspend fun getByUsername(username: String): DirectoryPersonEntity?

    @Query("SELECT COUNT(*) FROM directory_people")
    suspend fun countPeople(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(people: List<DirectoryPersonEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPerson(person: DirectoryPersonEntity)
}

@Dao
interface ConversationDao {
    @Query(
        """
        SELECT * FROM conversations
        ORDER BY isPinned DESC, lastMessageTime DESC
        """
    )
    fun observeAllConversations(): Flow<List<ConversationEntity>>

    @Query("SELECT * FROM conversations WHERE id = :conversationId LIMIT 1")
    fun observeConversation(conversationId: String): Flow<ConversationEntity?>

    @Query("SELECT * FROM conversations WHERE id = :conversationId LIMIT 1")
    suspend fun getConversation(conversationId: String): ConversationEntity?

    @Query("SELECT * FROM conversations WHERE username = :username LIMIT 1")
    suspend fun getConversationByUsername(username: String): ConversationEntity?

    @Query("SELECT COUNT(*) FROM conversations")
    suspend fun getConversationCount(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertConversation(conversation: ConversationEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(conversations: List<ConversationEntity>)

    @Query("UPDATE conversations SET unreadCount = 0 WHERE id = :conversationId")
    suspend fun clearUnread(conversationId: String)

    @Query("UPDATE conversations SET isTyping = :isTyping WHERE id = :conversationId")
    suspend fun setTyping(conversationId: String, isTyping: Boolean)

    @Query("UPDATE conversations SET isPinned = :pinned WHERE id = :conversationId")
    suspend fun setPinned(conversationId: String, pinned: Boolean)

    @Query("UPDATE conversations SET isMuted = :muted WHERE id = :conversationId")
    suspend fun setMuted(conversationId: String, muted: Boolean)

    @Query("DELETE FROM conversations WHERE id = :conversationId")
    suspend fun deleteConversation(conversationId: String)
}

@Dao
interface MessageDao {
    @Query("SELECT * FROM messages WHERE conversationId = :conversationId ORDER BY createdAt ASC")
    fun observeMessages(conversationId: String): Flow<List<MessageEntity>>

    @Query(
        """
        SELECT * FROM messages
        WHERE conversationId = :conversationId AND (type = 'PHOTO' OR type = 'VIDEO')
        ORDER BY createdAt DESC
        """
    )
    fun observeSharedMedia(conversationId: String): Flow<List<MessageEntity>>

    @Query("SELECT * FROM messages WHERE id = :messageId LIMIT 1")
    suspend fun getMessageById(messageId: String): MessageEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMessage(message: MessageEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMessages(messages: List<MessageEntity>)

    @Query("UPDATE messages SET status = :status WHERE id = :messageId")
    suspend fun updateMessageStatus(messageId: String, status: String)

    @Query("UPDATE messages SET status = 'READ' WHERE conversationId = :conversationId AND isFromMe = 1")
    suspend fun markOutgoingRead(conversationId: String)

    @Query("DELETE FROM messages WHERE id = :messageId")
    suspend fun deleteMessage(messageId: String)

    @Query("DELETE FROM messages WHERE conversationId = :conversationId")
    suspend fun deleteMessagesForConversation(conversationId: String)
}
