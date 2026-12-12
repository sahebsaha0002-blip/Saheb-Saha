package com.example.ui.screens

import android.media.MediaPlayer
import android.net.Uri
import android.widget.VideoView
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import coil.compose.AsyncImage
import com.example.R
import com.example.ui.components.ChatTimeFormatter
import com.example.ui.viewmodel.PendingMediaDraft
import com.example.ui.viewmodel.ViewerMediaItem
import kotlinx.coroutines.delay

@Composable
fun DraftMediaPreviewScreen(
    draft: PendingMediaDraft,
    recipientName: String,
    onDismiss: () -> Unit,
    onSend: (caption: String) -> Unit
) {
    BackHandler(onBack = onDismiss)

    var caption by remember { mutableStateOf("") }

    MediaPreviewScaffold(
        title = when (draft) {
            is PendingMediaDraft.Photo -> stringResource(R.string.preview_photo_title)
            is PendingMediaDraft.Video -> stringResource(R.string.preview_video_title)
        },
        subtitle = when (draft) {
            is PendingMediaDraft.Photo -> "To $recipientName" + if (draft.fileSizeLabel.isNotEmpty()) " • ${draft.fileSizeLabel}" else ""
            is PendingMediaDraft.Video -> "To $recipientName • ${draft.durationLabel}" + if (draft.fileSizeLabel.isNotEmpty()) " • ${draft.fileSizeLabel}" else ""
        },
        onClose = onDismiss,
        mediaContent = {
            when (draft) {
                is PendingMediaDraft.Photo -> ZoomablePhotoCanvas(uriString = draft.mediaUri)
                is PendingMediaDraft.Video -> InteractiveVideoPlayer(
                    uriString = draft.mediaUri,
                    fallbackDurationMs = draft.durationMs
                )
            }
        },
        bottomBar = {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            listOf(Color.Transparent, Color(0xE6050814))
                        )
                    )
                    .navigationBarsPadding()
                    .imePadding()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(26.dp),
                    color = Color(0xCC19233C)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 18.dp, vertical = 14.dp)
                    ) {
                        if (caption.isEmpty()) {
                            Text(
                                text = stringResource(R.string.caption_input_hint),
                                style = MaterialTheme.typography.bodyLarge,
                                color = Color(0xFF94A3B8)
                            )
                        }
                        BasicTextField(
                            value = caption,
                            onValueChange = { caption = it },
                            maxLines = 3,
                            textStyle = MaterialTheme.typography.bodyLarge.copy(color = Color.White),
                            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("media_preview_caption_input")
                        )
                    }
                }

                FloatingActionButton(
                    onClick = { onSend(caption) },
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.testTag("media_preview_send_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Send,
                        contentDescription = "Send media"
                    )
                }
            }
        }
    )
}

@Composable
fun FullScreenMediaViewer(
    item: ViewerMediaItem,
    onDismiss: () -> Unit
) {
    BackHandler(onBack = onDismiss)

    MediaPreviewScaffold(
        title = item.senderName,
        subtitle = ChatTimeFormatter.formatMessageTime(item.createdAt),
        onClose = onDismiss,
        mediaContent = {
            when (item) {
                is ViewerMediaItem.Photo -> ZoomablePhotoCanvas(uriString = item.mediaUri)
                is ViewerMediaItem.Video -> InteractiveVideoPlayer(
                    uriString = item.mediaUri,
                    fallbackDurationMs = item.durationMs
                )
            }
        },
        bottomBar = {
            if (item.caption.isNotBlank()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.verticalGradient(
                                listOf(Color.Transparent, Color(0xE6050814))
                            )
                        )
                        .navigationBarsPadding()
                        .padding(horizontal = 20.dp, vertical = 20.dp)
                ) {
                    Text(
                        text = item.caption,
                        style = MaterialTheme.typography.bodyLarge,
                        color = Color.White
                    )
                }
            }
        }
    )
}

@Composable
private fun MediaPreviewScaffold(
    title: String,
    subtitle: String,
    onClose: () -> Unit,
    mediaContent: @Composable () -> Unit,
    bottomBar: @Composable () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF050814))
            .testTag("media_preview_screen")
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            mediaContent()
        }

        // Top translucent bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter)
                .background(
                    Brush.verticalGradient(
                        listOf(Color(0xD9050814), Color.Transparent)
                    )
                )
                .statusBarsPadding()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onClose,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("media_preview_close_button")
            ) {
                Icon(
                    imageVector = Icons.Filled.Close,
                    contentDescription = "Close preview",
                    tint = Color.White
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = Color.White
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = Color(0xFFCBD5E1)
                )
            }
        }

        Box(modifier = Modifier.align(Alignment.BottomCenter)) {
            bottomBar()
        }
    }
}

@Composable
private fun ZoomablePhotoCanvas(uriString: String) {
    var scale by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                detectTransformGestures { _, pan, zoom, _ ->
                    val newScale = (scale * zoom).coerceIn(1f, 4f)
                    scale = newScale
                    offset = if (newScale > 1f) {
                        Offset(
                            x = (offset.x + pan.x).coerceIn(-600f, 600f),
                            y = (offset.y + pan.y).coerceIn(-800f, 800f)
                        )
                    } else {
                        Offset.Zero
                    }
                }
            }
            .pointerInput(Unit) {
                detectTapGestures(
                    onDoubleTap = {
                        if (scale > 1f) {
                            scale = 1f
                            offset = Offset.Zero
                        } else {
                            scale = 2.2f
                        }
                    }
                )
            },
        contentAlignment = Alignment.Center
    ) {
        AsyncImage(
            model = Uri.parse(uriString),
            contentDescription = "Photo preview",
            contentScale = ContentScale.Fit,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer(
                    scaleX = scale,
                    scaleY = scale,
                    translationX = offset.x,
                    translationY = offset.y
                )
        )
    }
}

@Composable
private fun InteractiveVideoPlayer(
    uriString: String,
    fallbackDurationMs: Long
) {
    var videoViewRef by remember { mutableStateOf<VideoView?>(null) }
    var mediaPlayerRef by remember { mutableStateOf<MediaPlayer?>(null) }
    var isPlaying by remember { mutableStateOf(true) }
    var isMuted by remember { mutableStateOf(false) }
    var durationMs by remember { mutableLongStateOf(fallbackDurationMs.coerceAtLeast(1000L)) }
    var positionMs by remember { mutableLongStateOf(0L) }
    var isDraggingSlider by remember { mutableStateOf(false) }

    LaunchedEffect(isPlaying, videoViewRef) {
        while (isPlaying && videoViewRef != null) {
            val view = videoViewRef
            if (view != null && !isDraggingSlider) {
                val dur = view.duration.toLong()
                if (dur > 0L) durationMs = dur
                positionMs = view.currentPosition.toLong().coerceIn(0L, durationMs)
            }
            delay(100L)
        }
    }

    DisposableEffect(uriString) {
        onDispose {
            try {
                videoViewRef?.stopPlayback()
            } catch (_: Exception) {
            }
            mediaPlayerRef = null
            videoViewRef = null
        }
    }

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        AndroidView(
            factory = { ctx ->
                VideoView(ctx).apply {
                    setVideoURI(Uri.parse(uriString))
                    setOnPreparedListener { mp ->
                        mediaPlayerRef = mp
                        mp.isLooping = true
                        val vol = if (isMuted) 0f else 1f
                        mp.setVolume(vol, vol)
                        if (mp.duration > 0) durationMs = mp.duration.toLong()
                        start()
                        isPlaying = true
                    }
                    setOnErrorListener { _, _, _ ->
                        isPlaying = false
                        true
                    }
                    videoViewRef = this
                }
            },
            modifier = Modifier.fillMaxSize()
        )

        // Tap anywhere on video to play/pause
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clickable(
                    interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                    indication = null
                ) {
                    val view = videoViewRef ?: return@clickable
                    if (view.isPlaying) {
                        view.pause()
                        isPlaying = false
                    } else {
                        view.start()
                        isPlaying = true
                    }
                }
        )

        if (!isPlaying) {
            Box(
                modifier = Modifier
                    .size(72.dp)
                    .clip(CircleShape)
                    .background(Color(0x99050814))
                    .clickable {
                        videoViewRef?.start()
                        isPlaying = true
                    },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.PlayArrow,
                    contentDescription = "Play video",
                    tint = Color.White,
                    modifier = Modifier.size(40.dp)
                )
            }
        }

        // Video transport controls positioned cleanly above bottom bar
        Surface(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(start = 16.dp, end = 16.dp, bottom = 104.dp)
                .fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
            color = Color(0xB30F172A)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = {
                        val view = videoViewRef ?: return@IconButton
                        if (view.isPlaying) {
                            view.pause()
                            isPlaying = false
                        } else {
                            view.start()
                            isPlaying = true
                        }
                    },
                    modifier = Modifier.size(44.dp)
                ) {
                    Icon(
                        imageVector = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                        contentDescription = if (isPlaying) "Pause" else "Play",
                        tint = Color.White
                    )
                }

                Text(
                    text = ChatTimeFormatter.formatDuration(positionMs),
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White
                )

                Slider(
                    value = (positionMs.toFloat() / durationMs.coerceAtLeast(1L).toFloat()).coerceIn(0f, 1f),
                    onValueChange = { frac ->
                        isDraggingSlider = true
                        positionMs = (frac * durationMs).toLong()
                    },
                    onValueChangeFinished = {
                        isDraggingSlider = false
                        videoViewRef?.seekTo(positionMs.toInt())
                    },
                    colors = SliderDefaults.colors(
                        thumbColor = MaterialTheme.colorScheme.primary,
                        activeTrackColor = MaterialTheme.colorScheme.primary,
                        inactiveTrackColor = Color.White.copy(alpha = 0.25f)
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 6.dp)
                )

                Text(
                    text = ChatTimeFormatter.formatDuration(durationMs),
                    style = MaterialTheme.typography.labelSmall,
                    color = Color(0xFFCBD5E1)
                )

                IconButton(
                    onClick = {
                        isMuted = !isMuted
                        val vol = if (isMuted) 0f else 1f
                        try {
                            mediaPlayerRef?.setVolume(vol, vol)
                        } catch (_: Exception) {
                        }
                    },
                    modifier = Modifier.size(44.dp)
                ) {
                    Icon(
                        imageVector = if (isMuted) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp,
                        contentDescription = if (isMuted) "Unmute" else "Mute",
                        tint = Color.White
                    )
                }
            }
        }
    }
}
