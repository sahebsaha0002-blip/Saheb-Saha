package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.ConversationEntity
import com.example.data.local.DirectoryPersonEntity
import com.example.data.repository.ChatRepository
import com.example.security.PasswordHasher
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class ChatFilter(val label: String) {
    ALL("All"),
    UNREAD("Unread"),
    PINNED("Pinned")
}

data class ChatsUiState(
    val conversations: List<ConversationEntity> = emptyList(),
    val activeContacts: List<ConversationEntity> = emptyList(),
    val directoryMatches: List<DirectoryPersonEntity> = emptyList(),
    val peopleDirectory: List<DirectoryPersonEntity> = emptyList(),
    val searchQuery: String = "",
    val peopleSearchQuery: String = "",
    val selectedFilter: ChatFilter = ChatFilter.ALL,
    val totalUnreadCount: Int = 0
)

class ChatsViewModel(
    private val chatRepository: ChatRepository
) : ViewModel() {

    private val searchQuery = MutableStateFlow("")
    private val peopleSearchQuery = MutableStateFlow("")
    private val selectedFilter = MutableStateFlow(ChatFilter.ALL)

    @OptIn(ExperimentalCoroutinesApi::class)
    private val peopleDirectoryFlow = peopleSearchQuery.flatMapLatest { query ->
        chatRepository.searchDirectoryPeople(query)
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    private val chatsDirectoryMatchesFlow = searchQuery.flatMapLatest { query ->
        chatRepository.searchDirectoryPeople(query)
    }

    val uiState: StateFlow<ChatsUiState> = combine(
        chatRepository.observeConversations(),
        chatsDirectoryMatchesFlow,
        peopleDirectoryFlow,
        searchQuery,
        peopleSearchQuery,
        selectedFilter
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        val allConvs = values[0] as List<ConversationEntity>
        @Suppress("UNCHECKED_CAST")
        val chatDirMatches = values[1] as List<DirectoryPersonEntity>
        @Suppress("UNCHECKED_CAST")
        val peopleList = values[2] as List<DirectoryPersonEntity>
        val query = values[3] as String
        val peopleQuery = values[4] as String
        val filter = values[5] as ChatFilter

        val trimmed = query.trim()
        val normalizedQuery = PasswordHasher.normalizeUsername(trimmed)

        val filtered = allConvs.filter { conv ->
            val matchesQuery = trimmed.isEmpty() ||
                conv.title.contains(trimmed, ignoreCase = true) ||
                (normalizedQuery.isNotEmpty() && conv.username.contains(normalizedQuery, ignoreCase = true)) ||
                conv.lastMessagePreview.contains(trimmed, ignoreCase = true)
            val matchesFilter = when (filter) {
                ChatFilter.ALL -> true
                ChatFilter.UNREAD -> conv.unreadCount > 0
                ChatFilter.PINNED -> conv.isPinned
            }
            matchesQuery && matchesFilter
        }

        val visibleDirectoryMatches = if (trimmed.isEmpty()) {
            emptyList()
        } else {
            val existingUsernames = filtered.map { it.username }.toSet()
            chatDirMatches.filter { it.username !in existingUsernames }
        }

        ChatsUiState(
            conversations = filtered,
            activeContacts = allConvs.filter { it.isOnline },
            directoryMatches = visibleDirectoryMatches,
            peopleDirectory = peopleList,
            searchQuery = query,
            peopleSearchQuery = peopleQuery,
            selectedFilter = filter,
            totalUnreadCount = allConvs.sumOf { it.unreadCount }
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = ChatsUiState()
    )

    fun onSearchQueryChange(query: String) {
        searchQuery.value = query
    }

    fun onPeopleSearchQueryChange(query: String) {
        peopleSearchQuery.value = query
    }

    fun onFilterSelected(filter: ChatFilter) {
        selectedFilter.value = filter
    }

    fun togglePin(conversationId: String) {
        viewModelScope.launch {
            chatRepository.togglePin(conversationId)
        }
    }

    fun toggleMute(conversationId: String) {
        viewModelScope.launch {
            chatRepository.toggleMute(conversationId)
        }
    }

    fun openDirectoryPerson(person: DirectoryPersonEntity, onReady: (String) -> Unit) {
        viewModelScope.launch {
            val id = chatRepository.openOrCreateChatForDirectoryPerson(person)
            onReady(id)
        }
    }

    fun createOrOpenChat(
        name: String,
        role: String,
        username: String = "",
        onReady: (String) -> Unit
    ) {
        if (name.isBlank() && username.isBlank()) return
        viewModelScope.launch {
            val id = chatRepository.createOrOpenDirectChat(name, role, username)
            onReady(id)
        }
    }

    fun triggerIncomingNotificationDemo() {
        viewModelScope.launch {
            chatRepository.triggerInstantIncomingNotification()
        }
    }
}
