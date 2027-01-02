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

@Immutable
data class ChatThemePreset(
    val id: String,
    val label: String,
    val swatchColor: Color,
    val lightCanvas: Color,
    val darkCanvas: Color,
    val lightOutgoing: Color,
    val darkOutgoing: Color,
    val lightIncoming: Color,
    val darkIncoming: Color,
    val lightTopBar: Color,
    val darkTopBar: Color,
    val showDoodle: Boolean,
)

val ChatThemePresets: List<ChatThemePreset> = listOf(
    ChatThemePreset(
        id = "classic",
        label = "Classic",
        swatchColor = KuzEmerald,
        lightCanvas = LightChatCanvas,
        darkCanvas = DarkChatCanvas,
        lightOutgoing = LightOutgoingBubble,
        darkOutgoing = DarkOutgoingBubble,
        lightIncoming = LightIncomingBubble,
        darkIncoming = DarkIncomingBubble,
        lightTopBar = KuzEmerald,
        darkTopBar = DarkSurface,
        showDoodle = true,
    ),
    ChatThemePreset(
        id = "solid",
        label = "Minimal",
        swatchColor = Color(0xFF475569),
        lightCanvas = Color(0xFFF3F4F6),
        darkCanvas = Color(0xFF0E1418),
        lightOutgoing = Color(0xFFD1FAE5),
        darkOutgoing = Color(0xFF065F46),
        lightIncoming = Color.White,
        darkIncoming = Color(0xFF1F2933),
        lightTopBar = Color(0xFF334155),
        darkTopBar = Color(0xFF161E24),
        showDoodle = false,
    ),
    ChatThemePreset(
        id = "ocean",
        label = "Ocean",
        swatchColor = Color(0xFF0284C7),
        lightCanvas = Color(0xFFE0F2FE),
        darkCanvas = Color(0xFF081B29),
        lightOutgoing = Color(0xFFBAE6FD),
        darkOutgoing = Color(0xFF075985),
        lightIncoming = Color.White,
        darkIncoming = Color(0xFF132C3E),
        lightTopBar = Color(0xFF0369A1),
        darkTopBar = Color(0xFF0C2333),
        showDoodle = true,
    ),
    ChatThemePreset(
        id = "sunset",
        label = "Sunset",
        swatchColor = Color(0xFFD97706),
        lightCanvas = Color(0xFFFEF3C7),
        darkCanvas = Color(0xFF1F160B),
        lightOutgoing = Color(0xFFFDE68A),
        darkOutgoing = Color(0xFF92400E),
        lightIncoming = Color.White,
        darkIncoming = Color(0xFF2E2213),
        lightTopBar = Color(0xFFB45309),
        darkTopBar = Color(0xFF261C10),
        showDoodle = true,
    ),
    ChatThemePreset(
        id = "lavender",
        label = "Lavender",
        swatchColor = Color(0xFF7C3AED),
        lightCanvas = Color(0xFFEDE9FE),
        darkCanvas = Color(0xFF181129),
        lightOutgoing = Color(0xFFDDD6FE),
        darkOutgoing = Color(0xFF5B21B6),
        lightIncoming = Color.White,
        darkIncoming = Color(0xFF261C3D),
        lightTopBar = Color(0xFF6D28D9),
        darkTopBar = Color(0xFF1F1633),
        showDoodle = true,
    ),
    ChatThemePreset(
        id = "rose",
        label = "Rose",
        swatchColor = Color(0xFFDB2777),
        lightCanvas = Color(0xFFFCE7F3),
        darkCanvas = Color(0xFF24101B),
        lightOutgoing = Color(0xFFFBCFE8),
        darkOutgoing = Color(0xFF9D174D),
        lightIncoming = Color.White,
        darkIncoming = Color(0xFF361A29),
        lightTopBar = Color(0xFFBE185D),
        darkTopBar = Color(0xFF2B1320),
        showDoodle = true,
    ),
)

fun chatThemeById(id: String): ChatThemePreset =
    ChatThemePresets.firstOrNull { it.id == id } ?: ChatThemePresets.first()
