package com.example.data.model

import androidx.compose.ui.graphics.Color

data class StickerItem(
    val id: String,
    val emoji: String,
    val label: String,
    val bgColor: Color,
    val textColor: Color = Color.White,
)

data class StickerPack(
    val id: String,
    val title: String,
    val icon: String,
    val stickers: List<StickerItem>,
)

val KuzStickerPacks: List<StickerPack> = listOf(
    StickerPack(
        id = "greetings",
        title = "Greetings",
        icon = "👋",
        stickers = listOf(
            StickerItem("g_hey", "👋", "HEY!", Color(0xFF008069)),
            StickerItem("g_gm", "☀️", "GOOD MORNING", Color(0xFFF59E0B)),
            StickerItem("g_gn", "🌙", "GOOD NIGHT", Color(0xFF312E81)),
            StickerItem("g_sup", "😎", "WHAT'S UP?", Color(0xFF0284C7)),
            StickerItem("g_bye", "✌️", "SEE YA!", Color(0xFF7C3AED)),
            StickerItem("g_welcome", "🎉", "WELCOME!", Color(0xFF059669)),
        ),
    ),
    StickerPack(
        id = "reactions",
        title = "Reactions",
        icon = "🔥",
        stickers = listOf(
            StickerItem("r_fire", "🔥", "SO LIT!", Color(0xFFEA580C)),
            StickerItem("r_lol", "😂", "LMAO!", Color(0xFFD97706)),
            StickerItem("r_wow", "🤩", "AMAZING!", Color(0xFF7C3AED)),
            StickerItem("r_100", "💯", "100%", Color(0xFFDC2626)),
            StickerItem("r_clap", "👏", "RESPECT!", Color(0xFF0F766E)),
            StickerItem("r_mind", "🤯", "NO WAY!", Color(0xFF4F46E5)),
        ),
    ),
    StickerPack(
        id = "love",
        title = "Love & Care",
        icon = "❤️",
        stickers = listOf(
            StickerItem("l_love", "❤️", "LOVE YOU", Color(0xFFE11D48)),
            StickerItem("l_thx", "🙏", "THANK YOU", Color(0xFF008069)),
            StickerItem("l_miss", "🥺", "MISS YOU", Color(0xFFDB2777)),
            StickerItem("l_hug", "🤗", "BIG HUG", Color(0xFF9333EA)),
            StickerItem("l_pride", "🫶", "GOT YOU!", Color(0xFF2563EB)),
            StickerItem("l_kiss", "😘", "XOXO", Color(0xFFBE185D)),
        ),
    ),
    StickerPack(
        id = "hustle",
        title = "Vibes & Work",
        icon = "🚀",
        stickers = listOf(
            StickerItem("h_go", "🚀", "LET'S GO!", Color(0xFF1D4ED8)),
            StickerItem("h_ok", "👌", "ON IT!", Color(0xFF059669)),
            StickerItem("h_busy", "⏳", "BUSY NOW", Color(0xFF475569)),
            StickerItem("h_coffee", "☕", "COFFEE?", Color(0xFF78350F)),
            StickerItem("h_call", "📞", "CALL ME", Color(0xFF008069)),
            StickerItem("h_party", "🥳", "PARTY TIME", Color(0xFFC026D3)),
        ),
    ),
)

fun findStickerByCode(code: String): StickerItem? =
    KuzStickerPacks.flatMap { it.stickers }.firstOrNull { it.id == code }
