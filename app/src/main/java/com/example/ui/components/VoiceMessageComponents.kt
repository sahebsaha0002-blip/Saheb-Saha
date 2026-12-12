package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.local.MessageEntity
import com.example.media.VoicePlaybackState
import com.example.media.VoiceRecordingState

@Composable
fun VoiceMessageBubbleContent(
    message: MessageEntity,
    playbackState: VoicePlaybackState,
    contentColor: Color,
    accentColor: Color,
    onTogglePlay: () -> Unit,
    onSeek: (Float) -> Unit,
    onCycleSpeed: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isThisMessageActive = playbackState.activeMessageId == message.id
    val isPlaying = isThisMessageActive && playbackState.isPlaying
    val progress = if (isThisMessageActive) playbackState.progress else 0f
    val displayTimeMs = if (isThisMessageActive && playbackState.positionMs > 0L) {
        playbackState.positionMs
    } else {
        message.mediaDurationMs
    }

    val bars = remember(message.waveformCsv) {
        message.waveformCsv
            .split(",")
            .mapNotNull { it.trim().toIntOrNull() }
            .ifEmpty { List(28) { idx -> 25 + ((idx * 17) % 60) } }
    }

    Row(
        modifier = modifier
            .width(236.dp)
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(CircleShape)
                .background(contentColor.copy(alpha = 0.18f))
                .clickable(onClick = onTogglePlay)
                .testTag("voice_play_button_${message.id}"),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                contentDescription = if (isPlaying) "Pause voice note" else "Play voice note",
                tint = contentColor,
                modifier = Modifier.size(24.dp)
            )
        }

        Spacer(modifier = Modifier.width(10.dp))

        Column(modifier = Modifier.weight(1f)) {
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(28.dp)
                    .pointerInput(message.id, isThisMessageActive) {
                        detectTapGestures { offset ->
                            if (isThisMessageActive && size.width > 0) {
                                onSeek((offset.x / size.width.toFloat()).coerceIn(0f, 1f))
                            } else {
                                onTogglePlay()
                            }
                        }
                    }
            ) {
                val count = bars.size
                val slotWidth = size.width / count.toFloat()
                val barWidth = (slotWidth * 0.56f).coerceAtLeast(3f)
                val centerY = size.height / 2f

                bars.forEachIndexed { idx, amp ->
                    val fraction = idx.toFloat() / count.toFloat()
                    val isFilled = fraction <= progress
                    val barHeight = (size.height * (amp / 100f)).coerceIn(6f, size.height)
                    val x = idx * slotWidth + (slotWidth - barWidth) / 2f
                    drawRoundRect(
                        color = if (isFilled) accentColor else contentColor.copy(alpha = 0.34f),
                        topLeft = Offset(x, centerY - barHeight / 2f),
                        size = Size(barWidth, barHeight),
                        cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f)
                    )
                }
            }

            Spacer(modifier = Modifier.height(4.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = ChatTimeFormatter.formatDuration(displayTimeMs),
                    style = MaterialTheme.typography.labelSmall,
                    color = contentColor.copy(alpha = 0.85f)
                )

                if (isThisMessageActive) {
                    Surface(
                        onClick = onCycleSpeed,
                        shape = RoundedCornerShape(8.dp),
                        color = contentColor.copy(alpha = 0.18f)
                    ) {
                        Text(
                            text = "${playbackState.playbackSpeed}x",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = contentColor,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun VoiceRecordingComposerBar(
    recordingState: VoiceRecordingState,
    onCancel: () -> Unit,
    onSend: () -> Unit,
    modifier: Modifier = Modifier
) {
    val transition = rememberInfiniteTransition(label = "rec_pulse")
    val pulseAlpha by transition.animateFloat(
        initialValue = 1f,
        targetValue = 0.3f,
        animationSpec = infiniteRepeatable(
            animation = tween(550),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse_alpha"
    )
    val barColor by animateColorAsState(
        targetValue = MaterialTheme.colorScheme.tertiary,
        label = "rec_bar_color"
    )

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 8.dp),
        shape = RoundedCornerShape(28.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        tonalElevation = 4.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onCancel,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("cancel_recording_button")
            ) {
                Icon(
                    imageVector = Icons.Filled.DeleteOutline,
                    contentDescription = "Discard voice recording",
                    tint = MaterialTheme.colorScheme.error
                )
            }

            Box(
                modifier = Modifier
                    .size(10.dp)
                    .alpha(pulseAlpha)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.error)
            )

            Spacer(modifier = Modifier.width(8.dp))

            Text(
                text = ChatTimeFormatter.formatRecordingTimer(recordingState.elapsedMs),
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface
            )

            Spacer(modifier = Modifier.width(12.dp))

            // Live scrolling waveform bars
            val samples = recordingState.liveAmplitudes
            Canvas(
                modifier = Modifier
                    .weight(1f)
                    .height(30.dp)
            ) {
                val maxSlots = 28
                val slotWidth = size.width / maxSlots.toFloat()
                val barWidth = (slotWidth * 0.52f).coerceAtLeast(3f)
                val centerY = size.height / 2f
                val offsetIndex = (maxSlots - samples.size).coerceAtLeast(0)

                for (i in 0 until maxSlots) {
                    val amp = if (i >= offsetIndex) {
                        samples.getOrElse(i - offsetIndex) { 18 }
                    } else {
                        16
                    }
                    val barHeight = (size.height * (amp / 100f)).coerceIn(5f, size.height)
                    val x = i * slotWidth + (slotWidth - barWidth) / 2f
                    drawRoundRect(
                        color = if (i >= offsetIndex) barColor else barColor.copy(alpha = 0.25f),
                        topLeft = Offset(x, centerY - barHeight / 2f),
                        size = Size(barWidth, barHeight),
                        cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f)
                    )
                }
            }

            Spacer(modifier = Modifier.width(8.dp))

            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary)
                    .clickable(onClick = onSend)
                    .testTag("send_recording_button"),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.Send,
                    contentDescription = "Send voice message",
                    tint = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.size(22.dp)
                )
            }
        }
    }
}
