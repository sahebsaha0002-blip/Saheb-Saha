package com.example.ui.components

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Done
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.local.MessageStatus
import com.example.ui.theme.LocalRelayColors
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

@Composable
fun RelayAvatar(
    title: String,
    avatarKey: String,
    accentColorHex: Long,
    isOnline: Boolean,
    size: Dp = 52.dp,
    showOnlineBadge: Boolean = true,
    modifier: Modifier = Modifier
) {
    val relayColors = LocalRelayColors.current
    val drawableRes = when (avatarKey) {
        "maya" -> R.drawable.img_avatar_maya_1797094145642
        "alex" -> R.drawable.img_avatar_alex_1797094145624
        "studio" -> R.drawable.img_avatar_studio_1797094145565
        else -> null
    }
    val accent = Color(accentColorHex)

    Box(
        modifier = modifier.size(size),
        contentAlignment = Alignment.Center
    ) {
        if (drawableRes != null) {
            Image(
                painter = painterResource(id = drawableRes),
                contentDescription = "$title avatar",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .clip(CircleShape)
                    .border(1.5.dp, accent.copy(alpha = 0.5f), CircleShape)
            )
        } else {
            val initials = title
                .split(" ")
                .filter { it.isNotBlank() }
                .take(2)
                .joinToString("") { it.first().uppercaseChar().toString() }
                .ifEmpty { "R" }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(CircleShape)
                    .background(
                        Brush.linearGradient(
                            colors = listOf(
                                accent.copy(alpha = 0.85f),
                                accent.copy(alpha = 0.45f)
                            )
                        )
                    )
                    .border(1.5.dp, accent.copy(alpha = 0.65f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = initials,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontSize = (size.value * 0.34f).sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = Color.White
                )
            }
        }

        if (showOnlineBadge && isOnline) {
            val dotSize = (size.value * 0.25f).coerceIn(10f, 15f).dp
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .size(dotSize)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surface)
                    .padding(2.dp)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(CircleShape)
                        .background(relayColors.onlineDot)
                )
            }
        }
    }
}

@Composable
fun TypingIndicatorDots(
    dotColor: Color = MaterialTheme.colorScheme.primary,
    dotSize: Dp = 6.dp,
    modifier: Modifier = Modifier
) {
    val transition = rememberInfiniteTransition(label = "typing_dots")
    val offsets = List(3) { idx ->
        val anim by transition.animateFloat(
            initialValue = 0f,
            targetValue = -4f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 420, delayMillis = idx * 130),
                repeatMode = RepeatMode.Reverse
            ),
            label = "dot_$idx"
        )
        anim
    }

    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        offsets.forEach { offsetY ->
            Box(
                modifier = Modifier
                    .offset(y = offsetY.dp)
                    .size(dotSize)
                    .clip(CircleShape)
                    .background(dotColor)
            )
        }
    }
}

@Composable
fun MessageStatusTick(
    statusRaw: String,
    tint: Color,
    modifier: Modifier = Modifier
) {
    val status = MessageStatus.entries.firstOrNull { it.name == statusRaw } ?: MessageStatus.SENT
    val relayColors = LocalRelayColors.current
    val icon = when (status) {
        MessageStatus.SENDING -> Icons.Outlined.Schedule
        MessageStatus.SENT -> Icons.Filled.Done
        MessageStatus.DELIVERED -> Icons.Filled.DoneAll
        MessageStatus.READ -> Icons.Filled.DoneAll
    }
    val resolvedTint = if (status == MessageStatus.READ) relayColors.unreadBadge else tint.copy(alpha = 0.78f)
    Icon(
        imageVector = icon,
        contentDescription = status.name.lowercase(),
        tint = resolvedTint,
        modifier = modifier.size(15.dp)
    )
}

object ChatTimeFormatter {
    fun formatConversationTime(epochMs: Long): String {
        val now = Calendar.getInstance()
        val msg = Calendar.getInstance().apply { timeInMillis = epochMs }
        return if (
            now.get(Calendar.YEAR) == msg.get(Calendar.YEAR) &&
            now.get(Calendar.DAY_OF_YEAR) == msg.get(Calendar.DAY_OF_YEAR)
        ) {
            SimpleDateFormat("h:mm a", Locale.getDefault()).format(Date(epochMs))
        } else {
            SimpleDateFormat("MMM d", Locale.getDefault()).format(Date(epochMs))
        }
    }

    fun formatMessageTime(epochMs: Long): String {
        return SimpleDateFormat("h:mm a", Locale.getDefault()).format(Date(epochMs))
    }

    fun formatDuration(ms: Long): String {
        val totalSeconds = (ms / 1000L).coerceAtLeast(0L)
        val mins = totalSeconds / 60L
        val secs = totalSeconds % 60L
        return "%d:%02d".format(mins, secs)
    }

    fun formatRecordingTimer(ms: Long): String {
        val totalSeconds = (ms / 1000L).coerceAtLeast(0L)
        val mins = totalSeconds / 60L
        val secs = totalSeconds % 60L
        val tenths = (ms % 1000L) / 100L
        return "%02d:%02d.%d".format(mins, secs, tenths)
    }
}
