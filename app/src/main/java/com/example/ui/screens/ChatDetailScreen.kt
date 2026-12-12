package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Collections
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.R
import com.example.data.local.MessageEntity
import com.example.data.local.MessageType
import com.example.media.VoicePlaybackState
import com.example.ui.components.ChatTimeFormatter
import com.example.ui.components.MessageStatusTick
import com.example.ui.components.RelayAvatar
import com.example.ui.components.TypingIndicatorDots
import com.example.ui.components.VoiceMessageBubbleContent
import com.example.ui.components.VoiceRecordingComposerBar
import com.example.ui.theme.LocalRelayColors
import com.example.ui.viewmodel.ChatDetailViewModel
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatDetailScreen(
    viewModel: ChatDetailViewModel,
    enableHaptics: Boolean,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val composerText by viewModel.composerText.collectAsStateWithLifecycle()
    val recordingState by viewModel.recordingState.collectAsStateWithLifecycle()
    val playbackState by viewModel.playbackState.collectAsStateWithLifecycle()
    val pendingMedia by viewModel.pendingMedia.collectAsStateWithLifecycle()
    val viewerMedia by viewModel.viewerMedia.collectAsStateWithLifecycle()
    val isPreparingMedia by viewModel.isPreparingMedia.collectAsStateWithLifecycle()
    val statusBanner by viewModel.statusBanner.collectAsStateWithLifecycle()

    var showAttachSheet by remember { mutableStateOf(false) }
    var showSharedGallerySheet by remember { mutableStateOf(false) }
    var pendingCameraPhotoUri by remember { mutableStateOf<Uri?>(null) }
    var pendingCameraVideoUri by remember { mutableStateOf<Uri?>(null) }
    var pendingCameraAction by remember { mutableStateOf<String?>(null) }

    val listState = rememberLazyListState()

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> viewModel.onResumeScreen()
                Lifecycle.Event.ON_PAUSE -> viewModel.onPauseScreen()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(uiState.messages.size) {
        if (uiState.messages.isNotEmpty()) {
            listState.animateScrollToItem(uiState.messages.lastIndex)
        }
    }

    LaunchedEffect(statusBanner, recordingState.errorMessage) {
        val msg = statusBanner ?: recordingState.errorMessage
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearStatusBanner()
        }
    }

    // Photo & Video Picker (zero storage permission, Google Play compliant)
    val photoVideoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) viewModel.onVisualMediaPicked(uri)
    }

    // Camera Photo Capture
    val takePhotoLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        val uri = pendingCameraPhotoUri
        pendingCameraPhotoUri = null
        if (success && uri != null) {
            viewModel.onCameraPhotoCaptured(uri)
        }
    }

    // Camera Short Video Capture
    val captureVideoLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CaptureVideo()
    ) { success ->
        val uri = pendingCameraVideoUri
        pendingCameraVideoUri = null
        if (success && uri != null) {
            viewModel.onCameraVideoCaptured(uri)
        }
    }

    fun launchCameraPhoto() {
        val uri = viewModel.createCameraPhotoUri()
        pendingCameraPhotoUri = uri
        takePhotoLauncher.launch(uri)
    }

    fun launchCameraVideo() {
        val uri = viewModel.createCameraVideoUri()
        pendingCameraVideoUri = uri
        captureVideoLauncher.launch(uri)
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        val action = pendingCameraAction
        pendingCameraAction = null
        if (granted) {
            if (action == "video") launchCameraVideo() else launchCameraPhoto()
        } else {
            scope.launch {
                snackbarHostState.showSnackbar(context.getString(R.string.permission_camera_needed))
            }
        }
    }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            if (enableHaptics) haptics.performHapticFeedback(HapticFeedbackType.LongPress)
            viewModel.startVoiceRecording()
        } else {
            scope.launch {
                snackbarHostState.showSnackbar(context.getString(R.string.permission_mic_needed))
            }
        }
    }

    fun requestCameraAndRun(mode: String) {
        val hasPerm = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.CAMERA
        ) == PackageManager.PERMISSION_GRANTED
        if (hasPerm) {
            if (mode == "video") launchCameraVideo() else launchCameraPhoto()
        } else {
            pendingCameraAction = mode
            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    fun requestMicAndRecord() {
        val hasPerm = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (hasPerm) {
            if (enableHaptics) haptics.performHapticFeedback(HapticFeedbackType.LongPress)
            viewModel.startVoiceRecording()
        } else {
            micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    val conversation = uiState.conversation

    Box(modifier = Modifier.fillMaxSize()) {
        Scaffold(
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            snackbarHost = { SnackbarHost(snackbarHostState) },
            containerColor = MaterialTheme.colorScheme.background,
            topBar = {
                Surface(
                    color = LocalRelayColors.current.glassBar,
                    tonalElevation = 2.dp
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .statusBarsPadding()
                            .padding(horizontal = 8.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = onBack,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("chat_back_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Back to chats"
                            )
                        }

                        if (conversation != null) {
                            RelayAvatar(
                                title = conversation.title,
                                avatarKey = conversation.avatarKey,
                                accentColorHex = conversation.accentColorHex,
                                isOnline = conversation.isOnline,
                                size = 42.dp
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = conversation.title,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (conversation.isTyping) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                                    ) {
                                        TypingIndicatorDots(dotSize = 4.dp)
                                        Text(
                                            text = stringResource(R.string.typing_indicator),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                } else {
                                    Text(
                                        text = if (conversation.isGroup) {
                                            conversation.roleOrBio
                                        } else if (conversation.isOnline) {
                                            stringResource(R.string.online_status)
                                        } else {
                                            stringResource(R.string.offline_status)
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = if (conversation.isOnline && !conversation.isGroup) {
                                            LocalRelayColors.current.onlineDot
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        } else {
                            Spacer(modifier = Modifier.weight(1f))
                        }

                        IconButton(
                            onClick = { showSharedGallerySheet = true },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("shared_media_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Collections,
                                contentDescription = "Shared photos and videos",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            },
            bottomBar = {
                Surface(
                    color = LocalRelayColors.current.glassBar,
                    tonalElevation = 4.dp
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .imePadding()
                    ) {
                        AnimatedContent(
                            targetState = recordingState.isRecording,
                            label = "composer_mode"
                        ) { isRecording ->
                            if (isRecording) {
                                VoiceRecordingComposerBar(
                                    recordingState = recordingState,
                                    onCancel = { viewModel.cancelVoiceRecording() },
                                    onSend = {
                                        if (enableHaptics) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        viewModel.finishAndSendVoiceRecording()
                                    }
                                )
                            } else {
                                ChatTextMediaComposerBar(
                                    text = composerText,
                                    onTextChange = viewModel::onComposerTextChange,
                                    onOpenAttach = { showAttachSheet = true },
                                    onQuickCamera = { requestCameraAndRun("photo") },
                                    onSendText = { viewModel.sendTextMessage() },
                                    onStartVoice = { requestMicAndRecord() }
                                )
                            }
                        }
                    }
                }
            }
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentAlignment = Alignment.TopCenter
            ) {
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 760.dp),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    itemsIndexed(
                        items = uiState.messages,
                        key = { _, item -> item.id }
                    ) { idx, msg ->
                        val prev = uiState.messages.getOrNull(idx - 1)
                        val showSenderHeader = !msg.isFromMe &&
                            (conversation?.isGroup == true) &&
                            (prev == null || prev.senderName != msg.senderName || prev.isFromMe)
                        val isGroupedWithNext = uiState.messages.getOrNull(idx + 1)?.isFromMe == msg.isFromMe

                        MessageBubbleRow(
                            message = msg,
                            showSenderName = showSenderHeader,
                            isGroupedWithNext = isGroupedWithNext,
                            playbackState = playbackState,
                            formatDuration = viewModel::formatDuration,
                            onMediaClick = { viewModel.openMediaViewer(msg) },
                            onToggleVoicePlay = { viewModel.toggleVoicePlayback(msg) },
                            onSeekVoice = { frac -> viewModel.seekVoice(msg.id, frac) },
                            onCycleSpeed = { viewModel.cyclePlaybackSpeed() }
                        )
                    }

                    if (conversation?.isTyping == true) {
                        item(key = "typing_row") {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 4.dp),
                                horizontalArrangement = Arrangement.Start
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(18.dp),
                                    color = LocalRelayColors.current.incomingBubble,
                                    tonalElevation = 1.dp
                                ) {
                                    TypingIndicatorDots(
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                if (isPreparingMedia) {
                    Surface(
                        modifier = Modifier.align(Alignment.Center),
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        tonalElevation = 6.dp
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 20.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.5.dp)
                            Text("Preparing media preview…", style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            }
        }

        // Attachment Modal Bottom Sheet
        if (showAttachSheet) {
            ModalBottomSheet(
                onDismissRequest = { showAttachSheet = false }
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp)
                        .padding(bottom = 28.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = stringResource(R.string.attach_media_title),
                        style = MaterialTheme.typography.titleLarge,
                        modifier = Modifier.padding(bottom = 4.dp)
                    )
                    AttachOptionRow(
                        icon = Icons.Filled.PhotoLibrary,
                        title = stringResource(R.string.action_gallery),
                        subtitle = "Choose photos or short videos from your device",
                        accent = MaterialTheme.colorScheme.primary,
                        tag = "attach_gallery_option",
                        onClick = {
                            showAttachSheet = false
                            photoVideoPicker.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)
                            )
                        }
                    )
                    AttachOptionRow(
                        icon = Icons.Filled.PhotoCamera,
                        title = stringResource(R.string.action_take_photo),
                        subtitle = "Capture a crisp shot and preview before sending",
                        accent = MaterialTheme.colorScheme.secondary,
                        tag = "attach_camera_photo_option",
                        onClick = {
                            showAttachSheet = false
                            requestCameraAndRun("photo")
                        }
                    )
                    AttachOptionRow(
                        icon = Icons.Filled.Videocam,
                        title = stringResource(R.string.action_record_video),
                        subtitle = "Film a quick video clip to share in chat",
                        accent = MaterialTheme.colorScheme.tertiary,
                        tag = "attach_camera_video_option",
                        onClick = {
                            showAttachSheet = false
                            requestCameraAndRun("video")
                        }
                    )
                }
            }
        }

        // Shared Media Sheet
        if (showSharedGallerySheet) {
            ModalBottomSheet(
                onDismissRequest = { showSharedGallerySheet = false }
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp)
                        .padding(bottom = 28.dp)
                ) {
                    Text(
                        text = stringResource(R.string.shared_media_title),
                        style = MaterialTheme.typography.titleLarge
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "${uiState.sharedMedia.size} photos & videos in this chat",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(14.dp))

                    if (uiState.sharedMedia.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(140.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "No photos or videos shared yet.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    } else {
                        LazyVerticalGrid(
                            columns = GridCells.Fixed(3),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(320.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(uiState.sharedMedia, key = { "grid_${it.id}" }) { item ->
                                val thumb = item.thumbnailUri ?: item.mediaUri
                                Box(
                                    modifier = Modifier
                                        .aspectRatio(1f)
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(MaterialTheme.colorScheme.surfaceVariant)
                                        .clickable {
                                            showSharedGallerySheet = false
                                            viewModel.openMediaViewer(item)
                                        }
                                ) {
                                    if (thumb != null) {
                                        AsyncImage(
                                            model = Uri.parse(thumb),
                                            contentDescription = "Shared media",
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                    }
                                    if (item.type == MessageType.VIDEO.name) {
                                        Box(
                                            modifier = Modifier
                                                .align(Alignment.Center)
                                                .size(34.dp)
                                                .clip(CircleShape)
                                                .background(Color(0x99050814)),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.PlayArrow,
                                                contentDescription = "Video",
                                                tint = Color.White,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Media Preview Overlay (Composer Draft Preview)
        AnimatedVisibility(
            visible = pendingMedia != null,
            enter = fadeIn() + slideInVertically { it / 8 },
            exit = fadeOut() + slideOutVertically { it / 8 }
        ) {
            pendingMedia?.let { draft ->
                DraftMediaPreviewScreen(
                    draft = draft,
                    recipientName = conversation?.title ?: "Chat",
                    onDismiss = { viewModel.discardPendingMedia() },
                    onSend = { caption -> viewModel.confirmSendPendingMedia(caption) }
                )
            }
        }

        // Full-Screen Media Viewer Overlay (Viewing sent/received photo or video)
        AnimatedVisibility(
            visible = viewerMedia != null,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            viewerMedia?.let { item ->
                FullScreenMediaViewer(
                    item = item,
                    onDismiss = { viewModel.closeMediaViewer() }
                )
            }
        }
    }
}

@Composable
private fun ChatTextMediaComposerBar(
    text: String,
    onTextChange: (String) -> Unit,
    onOpenAttach: () -> Unit,
    onQuickCamera: () -> Unit,
    onSendText: () -> Unit,
    onStartVoice: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.Bottom,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        IconButton(
            onClick = onOpenAttach,
            modifier = Modifier
                .size(48.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surfaceVariant)
                .testTag("attach_media_button")
        ) {
            Icon(
                imageVector = Icons.Filled.Add,
                contentDescription = "Attach photo or video",
                tint = MaterialTheme.colorScheme.primary
            )
        }

        Surface(
            modifier = Modifier.weight(1f),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.85f)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .padding(vertical = 6.dp)
                ) {
                    if (text.isEmpty()) {
                        Text(
                            text = stringResource(R.string.message_input_hint),
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    BasicTextField(
                        value = text,
                        onValueChange = onTextChange,
                        maxLines = 5,
                        textStyle = MaterialTheme.typography.bodyLarge.copy(
                            color = MaterialTheme.colorScheme.onSurface
                        ),
                        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("message_text_input")
                    )
                }

                IconButton(
                    onClick = onQuickCamera,
                    modifier = Modifier
                        .size(40.dp)
                        .testTag("quick_camera_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.CameraAlt,
                        contentDescription = "Quick camera",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(21.dp)
                    )
                }
            }
        }

        val hasText = text.isNotBlank()
        Box(
            modifier = Modifier
                .size(48.dp)
                .clip(CircleShape)
                .background(
                    if (hasText) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.secondaryContainer
                )
                .clickable {
                    if (hasText) onSendText() else onStartVoice()
                }
                .testTag(if (hasText) "send_message_button" else "record_voice_button"),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = if (hasText) Icons.AutoMirrored.Filled.Send else Icons.Filled.Mic,
                contentDescription = if (hasText) "Send message" else "Record voice message",
                tint = if (hasText) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSecondaryContainer,
                modifier = Modifier.size(22.dp)
            )
        }
    }
}

@Composable
private fun AttachOptionRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    accent: Color,
    tag: String,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier
            .fillMaxWidth()
            .testTag(tag)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(accent.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(24.dp)
                )
            }
            Spacer(modifier = Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(text = title, style = MaterialTheme.typography.titleMedium)
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun MessageBubbleRow(
    message: MessageEntity,
    showSenderName: Boolean,
    isGroupedWithNext: Boolean,
    playbackState: VoicePlaybackState,
    formatDuration: (Long) -> String,
    onMediaClick: () -> Unit,
    onToggleVoicePlay: () -> Unit,
    onSeekVoice: (Float) -> Unit,
    onCycleSpeed: () -> Unit
) {
    val relayColors = LocalRelayColors.current
    val isMe = message.isFromMe
    val msgType = MessageType.entries.firstOrNull { it.name == message.type } ?: MessageType.TEXT

    val bubbleShape = RoundedCornerShape(
        topStart = 20.dp,
        topEnd = 20.dp,
        bottomStart = if (isMe || isGroupedWithNext) 20.dp else 6.dp,
        bottomEnd = if (!isMe || isGroupedWithNext) 20.dp else 6.dp
    )

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = if (isMe) Alignment.End else Alignment.Start
    ) {
        if (showSenderName) {
            Text(
                text = message.senderName,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(start = 10.dp, bottom = 3.dp, top = 4.dp)
            )
        }

        val contentColor = if (isMe) relayColors.onOutgoingBubble else relayColors.onIncomingBubble
        val bubbleModifier = Modifier
            .widthIn(max = 304.dp)
            .clip(bubbleShape)
            .then(
                if (isMe) {
                    Modifier.background(
                        Brush.linearGradient(
                            listOf(relayColors.outgoingBubbleStart, relayColors.outgoingBubbleEnd)
                        )
                    )
                } else {
                    Modifier.background(relayColors.incomingBubble)
                }
            )
            .testTag("message_bubble_${message.id}")

        Box(modifier = bubbleModifier) {
            Column(
                modifier = Modifier.padding(
                    horizontal = if (msgType == MessageType.PHOTO || msgType == MessageType.VIDEO) 6.dp else 14.dp,
                    vertical = if (msgType == MessageType.PHOTO || msgType == MessageType.VIDEO) 6.dp else 9.dp
                )
            ) {
                when (msgType) {
                    MessageType.PHOTO -> {
                        val uri = message.mediaUri
                        if (uri != null) {
                            AsyncImage(
                                model = Uri.parse(uri),
                                contentDescription = "Shared photo",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(210.dp)
                                    .clip(RoundedCornerShape(15.dp))
                                    .clickable(onClick = onMediaClick)
                                    .testTag("photo_bubble_${message.id}")
                            )
                        }
                        if (message.text.isNotBlank()) {
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = message.text,
                                style = MaterialTheme.typography.bodyLarge,
                                color = contentColor,
                                modifier = Modifier.padding(horizontal = 6.dp)
                            )
                        }
                    }

                    MessageType.VIDEO -> {
                        val previewUri = message.thumbnailUri ?: message.mediaUri
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(210.dp)
                                .clip(RoundedCornerShape(15.dp))
                                .background(Color(0xFF0A0F1E))
                                .clickable(onClick = onMediaClick)
                                .testTag("video_bubble_${message.id}")
                        ) {
                            if (previewUri != null) {
                                AsyncImage(
                                    model = Uri.parse(previewUri),
                                    contentDescription = "Shared video thumbnail",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(Color(0x44000000))
                            )
                            Box(
                                modifier = Modifier
                                    .size(54.dp)
                                    .align(Alignment.Center)
                                    .clip(CircleShape)
                                    .background(Color(0xB3050814)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.PlayArrow,
                                    contentDescription = "Play video",
                                    tint = Color.White,
                                    modifier = Modifier.size(32.dp)
                                )
                            }
                            Surface(
                                modifier = Modifier
                                    .align(Alignment.TopStart)
                                    .padding(8.dp),
                                shape = RoundedCornerShape(50),
                                color = Color(0xB3050814)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Videocam,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(13.dp)
                                    )
                                    Text(
                                        text = formatDuration(message.mediaDurationMs),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White
                                    )
                                }
                            }
                        }
                        if (message.text.isNotBlank()) {
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = message.text,
                                style = MaterialTheme.typography.bodyLarge,
                                color = contentColor,
                                modifier = Modifier.padding(horizontal = 6.dp)
                            )
                        }
                    }

                    MessageType.VOICE -> {
                        VoiceMessageBubbleContent(
                            message = message,
                            playbackState = playbackState,
                            contentColor = contentColor,
                            accentColor = if (isMe) Color(0xFFA5F3FC) else MaterialTheme.colorScheme.primary,
                            onTogglePlay = onToggleVoicePlay,
                            onSeek = onSeekVoice,
                            onCycleSpeed = onCycleSpeed
                        )
                    }

                    MessageType.TEXT -> {
                        Text(
                            text = message.text,
                            style = MaterialTheme.typography.bodyLarge,
                            color = contentColor
                        )
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))

                Row(
                    modifier = Modifier
                        .align(Alignment.End)
                        .padding(
                            horizontal = if (msgType == MessageType.PHOTO || msgType == MessageType.VIDEO) 6.dp else 0.dp
                        ),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = ChatTimeFormatter.formatMessageTime(message.createdAt),
                        style = MaterialTheme.typography.labelSmall,
                        color = contentColor.copy(alpha = 0.72f)
                    )
                    if (isMe) {
                        MessageStatusTick(
                            statusRaw = message.status,
                            tint = contentColor
                        )
                    }
                }
            }
        }
    }
}
