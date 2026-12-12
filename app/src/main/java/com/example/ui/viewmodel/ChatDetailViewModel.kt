package com.example.ui.viewmodel

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.ConversationEntity
import com.example.data.local.MessageEntity
import com.example.data.local.MessageType
import com.example.data.repository.ChatRepository
import com.example.media.MediaStorageHelper
import com.example.media.VoiceAudioEngine
import com.example.media.VoicePlaybackState
import com.example.media.VoiceRecordingState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface PendingMediaDraft {
    data class Photo(
        val mediaUri: String,
        val fileSizeLabel: String
    ) : PendingMediaDraft

    data class Video(
        val mediaUri: String,
        val thumbnailUri: String?,
        val durationMs: Long,
        val durationLabel: String,
        val fileSizeLabel: String
    ) : PendingMediaDraft
}

sealed interface ViewerMediaItem {
    val messageId: String
    val senderName: String
    val createdAt: Long
    val caption: String
    val mediaUri: String

    data class Photo(
        override val messageId: String,
        override val senderName: String,
        override val createdAt: Long,
        override val caption: String,
        override val mediaUri: String
    ) : ViewerMediaItem

    data class Video(
        override val messageId: String,
        override val senderName: String,
        override val createdAt: Long,
        override val caption: String,
        override val mediaUri: String,
        val durationMs: Long
    ) : ViewerMediaItem
}

data class ChatDetailUiState(
    val conversation: ConversationEntity? = null,
    val messages: List<MessageEntity> = emptyList(),
    val sharedMedia: List<MessageEntity> = emptyList()
)

class ChatDetailViewModel(
    private val conversationId: String,
    private val chatRepository: ChatRepository,
    private val mediaStorageHelper: MediaStorageHelper,
    private val voiceAudioEngine: VoiceAudioEngine
) : ViewModel() {

    val uiState: StateFlow<ChatDetailUiState> = combine(
        chatRepository.observeConversation(conversationId),
        chatRepository.observeMessages(conversationId),
        chatRepository.observeSharedMedia(conversationId)
    ) { conversation, messages, sharedMedia ->
        ChatDetailUiState(
            conversation = conversation,
            messages = messages,
            sharedMedia = sharedMedia
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = ChatDetailUiState()
    )

    val recordingState: StateFlow<VoiceRecordingState> = voiceAudioEngine.recordingState
    val playbackState: StateFlow<VoicePlaybackState> = voiceAudioEngine.playbackState

    private val _composerText = MutableStateFlow("")
    val composerText: StateFlow<String> = _composerText.asStateFlow()

    private val _pendingMedia = MutableStateFlow<PendingMediaDraft?>(null)
    val pendingMedia: StateFlow<PendingMediaDraft?> = _pendingMedia.asStateFlow()

    private val _viewerMedia = MutableStateFlow<ViewerMediaItem?>(null)
    val viewerMedia: StateFlow<ViewerMediaItem?> = _viewerMedia.asStateFlow()

    private val _isPreparingMedia = MutableStateFlow(false)
    val isPreparingMedia: StateFlow<Boolean> = _isPreparingMedia.asStateFlow()

    private val _statusBanner = MutableStateFlow<String?>(null)
    val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

    init {
        chatRepository.setActiveConversation(conversationId)
    }

    fun onResumeScreen() {
        chatRepository.setActiveConversation(conversationId)
    }

    fun onPauseScreen() {
        chatRepository.setActiveConversation(null)
    }

    fun onComposerTextChange(value: String) {
        _composerText.value = value
    }

    fun sendTextMessage() {
        val text = _composerText.value.trim()
        if (text.isEmpty()) return
        _composerText.value = ""
        viewModelScope.launch {
            chatRepository.sendTextMessage(conversationId, text)
        }
    }

    fun createCameraPhotoUri(): Uri = mediaStorageHelper.createCameraImageUri()

    fun createCameraVideoUri(): Uri = mediaStorageHelper.createCameraVideoUri()

    fun onVisualMediaPicked(uri: Uri) {
        if (mediaStorageHelper.isVideoUri(uri)) {
            prepareVideoPreview(uri)
        } else {
            preparePhotoPreview(uri)
        }
    }

    fun onCameraPhotoCaptured(uri: Uri) {
        preparePhotoPreview(uri)
    }

    fun onCameraVideoCaptured(uri: Uri) {
        prepareVideoPreview(uri)
    }

    private fun preparePhotoPreview(sourceUri: Uri) {
        viewModelScope.launch {
            _isPreparingMedia.value = true
            mediaStorageHelper.persistPhoto(sourceUri)
                .onSuccess { localUri ->
                    _pendingMedia.value = PendingMediaDraft.Photo(
                        mediaUri = localUri,
                        fileSizeLabel = mediaStorageHelper.formatFileSize(localUri)
                    )
                }
                .onFailure {
                    _statusBanner.value = "Could not load selected photo."
                }
            _isPreparingMedia.value = false
        }
    }

    private fun prepareVideoPreview(sourceUri: Uri) {
        viewModelScope.launch {
            _isPreparingMedia.value = true
            mediaStorageHelper.persistVideo(sourceUri)
                .onSuccess { prepared ->
                    _pendingMedia.value = PendingMediaDraft.Video(
                        mediaUri = prepared.mediaUri,
                        thumbnailUri = prepared.thumbnailUri,
                        durationMs = prepared.durationMs,
                        durationLabel = mediaStorageHelper.formatDuration(prepared.durationMs),
                        fileSizeLabel = mediaStorageHelper.formatFileSize(prepared.mediaUri)
                    )
                }
                .onFailure {
                    _statusBanner.value = "Could not load selected video."
                }
            _isPreparingMedia.value = false
        }
    }

    fun confirmSendPendingMedia(caption: String) {
        val draft = _pendingMedia.value ?: return
        _pendingMedia.value = null
        viewModelScope.launch {
            when (draft) {
                is PendingMediaDraft.Photo -> {
                    chatRepository.sendPhotoMessage(conversationId, draft.mediaUri, caption)
                }
                is PendingMediaDraft.Video -> {
                    chatRepository.sendVideoMessage(
                        conversationId = conversationId,
                        mediaUri = draft.mediaUri,
                        thumbnailUri = draft.thumbnailUri,
                        durationMs = draft.durationMs,
                        caption = caption
                    )
                }
            }
        }
    }

    fun discardPendingMedia() {
        _pendingMedia.value = null
    }

    fun openMediaViewer(message: MessageEntity) {
        val uri = message.mediaUri ?: return
        val type = MessageType.entries.firstOrNull { it.name == message.type } ?: return
        _viewerMedia.value = when (type) {
            MessageType.PHOTO -> ViewerMediaItem.Photo(
                messageId = message.id,
                senderName = message.senderName,
                createdAt = message.createdAt,
                caption = message.text,
                mediaUri = uri
            )
            MessageType.VIDEO -> ViewerMediaItem.Video(
                messageId = message.id,
                senderName = message.senderName,
                createdAt = message.createdAt,
                caption = message.text,
                mediaUri = uri,
                durationMs = message.mediaDurationMs
            )
            else -> null
        }
    }

    fun closeMediaViewer() {
        _viewerMedia.value = null
    }

    fun startVoiceRecording(): Boolean = voiceAudioEngine.startRecording()

    fun cancelVoiceRecording() {
        voiceAudioEngine.cancelRecording()
    }

    fun finishAndSendVoiceRecording() {
        val clip = voiceAudioEngine.stopAndFinishRecording()
        if (clip == null) {
            _statusBanner.value = "Voice recording was too short or unavailable."
            return
        }
        viewModelScope.launch {
            chatRepository.sendVoiceMessage(
                conversationId = conversationId,
                mediaUri = clip.mediaUri,
                durationMs = clip.durationMs,
                waveformCsv = clip.waveformCsv
            )
        }
    }

    fun toggleVoicePlayback(message: MessageEntity) {
        voiceAudioEngine.togglePlayback(
            messageId = message.id,
            mediaUri = message.mediaUri,
            fallbackDurationMs = message.mediaDurationMs
        )
    }

    fun seekVoice(messageId: String, fraction: Float) {
        voiceAudioEngine.seekTo(messageId, fraction)
    }

    fun cyclePlaybackSpeed() {
        voiceAudioEngine.cycleSpeed()
    }

    fun clearStatusBanner() {
        _statusBanner.value = null
        voiceAudioEngine.clearError()
    }

    fun formatDuration(ms: Long): String = mediaStorageHelper.formatDuration(ms)

    override fun onCleared() {
        super.onCleared()
        chatRepository.setActiveConversation(null)
        voiceAudioEngine.stopPlayback()
        if (recordingState.value.isRecording) {
            voiceAudioEngine.cancelRecording()
        }
    }
}
