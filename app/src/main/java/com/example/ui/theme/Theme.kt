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
data class KuzExtendedColors(
    val chatCanvas: Color,
    val incomingBubble: Color,
    val outgoingBubble: Color,
    val onOutgoingBubble: Color,
    val unreadBadge: Color,
    val readTickBlue: Color,
    val divider: Color,
    val isDark: Boolean,
)

private val LightExtendedColors = KuzExtendedColors(
    chatCanvas = LightChatCanvas,
    incomingBubble = LightIncomingBubble,
    outgoingBubble = LightOutgoingBubble,
    onOutgoingBubble = LightTextPrimary,
    unreadBadge = KuzUnreadGreen,
    readTickBlue = KuzReadBlue,
    divider = LightDivider,
    isDark = false,
)

private val DarkExtendedColors = KuzExtendedColors(
    chatCanvas = DarkChatCanvas,
    incomingBubble = DarkIncomingBubble,
    outgoingBubble = DarkOutgoingBubble,
    onOutgoingBubble = DarkTextPrimary,
    unreadBadge = KuzUnreadGreen,
    readTickBlue = KuzReadBlue,
    divider = DarkDivider,
    isDark = true,
)

val LocalKuzColors = staticCompositionLocalOf { LightExtendedColors }

private val KuzLightColorScheme = lightColorScheme(
    primary = KuzEmerald,
    onPrimary = Color.White,
    primaryContainer = LightPillContainer,
    onPrimaryContainer = KuzTealDark,
    secondary = KuzEmeraldBright,
    onSecondary = Color.White,
    secondaryContainer = LightPillContainer,
    onSecondaryContainer = KuzTealDark,
    tertiary = KuzAmber,
    onTertiary = Color.White,
    background = LightBackground,
    onBackground = LightTextPrimary,
    surface = LightSurface,
    onSurface = LightTextPrimary,
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = LightTextSecondary,
    outline = LightDivider,
    outlineVariant = LightDivider,
    error = KuzCoral,
    onError = Color.White,
)

private val KuzDarkColorScheme = darkColorScheme(
    primary = KuzEmeraldBright,
    onPrimary = DarkBackground,
    primaryContainer = DarkPillContainer,
    onPrimaryContainer = KuzMint,
    secondary = KuzEmeraldBright,
    onSecondary = DarkBackground,
    secondaryContainer = DarkPillContainer,
    onSecondaryContainer = KuzMint,
    tertiary = KuzAmber,
    onTertiary = DarkBackground,
    background = DarkBackground,
    onBackground = DarkTextPrimary,
    surface = DarkSurface,
    onSurface = DarkTextPrimary,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = DarkTextSecondary,
    outline = DarkDivider,
    outlineVariant = DarkDivider,
    error = KuzCoral,
    onError = Color.White,
)

private val KuzShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun KuzChatTheme(
    themeMode: String = "system",
    content: @Composable () -> Unit,
) {
    val darkTheme = when (themeMode) {
        "dark" -> true
        "light" -> false
        else -> isSystemInDarkTheme()
    }
    val colorScheme = if (darkTheme) KuzDarkColorScheme else KuzLightColorScheme
    val extendedColors = if (darkTheme) DarkExtendedColors else LightExtendedColors

    CompositionLocalProvider(LocalKuzColors provides extendedColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = KuzTypography,
            shapes = KuzShapes,
            content = content,
        )
    }
}

object KuzTheme {
    val colors: KuzExtendedColors
        @Composable get() = LocalKuzColors.current
}
