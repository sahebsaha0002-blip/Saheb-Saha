package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

@Immutable
data class RelayExtendedColors(
    val onlineDot: Color,
    val outgoingBubbleStart: Color,
    val outgoingBubbleEnd: Color,
    val onOutgoingBubble: Color,
    val incomingBubble: Color,
    val onIncomingBubble: Color,
    val mediaOverlay: Color,
    val unreadBadge: Color,
    val onUnreadBadge: Color,
    val glassBar: Color
)

private val DarkExtended = RelayExtendedColors(
    onlineDot = EmeraldLive,
    outgoingBubbleStart = Color(0xFF0E7490),
    outgoingBubbleEnd = Color(0xFF4338CA),
    onOutgoingBubble = Color(0xFFF8FAFC),
    incomingBubble = DarkSurfaceVariant,
    onIncomingBubble = TextPrimaryDark,
    mediaOverlay = Color(0x99050814),
    unreadBadge = CyanElectric,
    onUnreadBadge = OnCyanDark,
    glassBar = Color(0xE610172A)
)

private val LightExtended = RelayExtendedColors(
    onlineDot = EmeraldDeep,
    outgoingBubbleStart = Color(0xFF0891B2),
    outgoingBubbleEnd = Color(0xFF4F46E5),
    onOutgoingBubble = Color.White,
    incomingBubble = Color(0xFFFFFFFF),
    onIncomingBubble = TextPrimaryLight,
    mediaOverlay = Color(0x990F172A),
    unreadBadge = IndigoDeep,
    onUnreadBadge = Color.White,
    glassBar = Color(0xF2FFFFFF)
)

val LocalRelayColors = staticCompositionLocalOf { DarkExtended }

private val RelayDarkColorScheme = darkColorScheme(
    primary = CyanElectric,
    onPrimary = OnCyanDark,
    primaryContainer = CyanContainerDark,
    onPrimaryContainer = Color(0xFFA5F3FC),
    secondary = IndigoGlow,
    onSecondary = Color(0xFF1E1B4B),
    secondaryContainer = IndigoContainerDark,
    onSecondaryContainer = OnIndigoDark,
    tertiary = CoralPulse,
    onTertiary = Color(0xFF4C0519),
    tertiaryContainer = CoralContainerDark,
    onTertiaryContainer = Color(0xFFFFE4E6),
    background = DarkBackground,
    onBackground = TextPrimaryDark,
    surface = DarkSurface,
    onSurface = TextPrimaryDark,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = TextSecondaryDark,
    surfaceContainerLow = DarkSurface,
    surfaceContainer = DarkSurfaceVariant,
    surfaceContainerHigh = DarkSurfaceElevated,
    outline = DarkOutline,
    outlineVariant = DarkOutlineVariant,
    error = CoralPulse,
    onError = Color(0xFF4C0519)
)

private val RelayLightColorScheme = lightColorScheme(
    primary = CyanDeep,
    onPrimary = Color.White,
    primaryContainer = CyanContainerLight,
    onPrimaryContainer = OnCyanLight,
    secondary = IndigoDeep,
    onSecondary = Color.White,
    secondaryContainer = IndigoContainerLight,
    onSecondaryContainer = OnIndigoLight,
    tertiary = CoralDeep,
    onTertiary = Color.White,
    tertiaryContainer = CoralContainerLight,
    onTertiaryContainer = Color(0xFF881337),
    background = LightBackground,
    onBackground = TextPrimaryLight,
    surface = LightSurface,
    onSurface = TextPrimaryLight,
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = TextSecondaryLight,
    surfaceContainerLow = LightSurface,
    surfaceContainer = LightSurfaceElevated,
    surfaceContainerHigh = LightSurfaceVariant,
    outline = LightOutline,
    outlineVariant = LightOutlineVariant,
    error = CoralDeep,
    onError = Color.White
)

private val RelayShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(30.dp)
)

@Composable
fun RelayTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) RelayDarkColorScheme else RelayLightColorScheme
    val extendedColors = if (darkTheme) DarkExtended else LightExtended

    CompositionLocalProvider(LocalRelayColors provides extendedColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = RelayTypography,
            shapes = RelayShapes,
            content = content
        )
    }
}
