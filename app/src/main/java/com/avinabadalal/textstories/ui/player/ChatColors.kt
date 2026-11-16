package com.avinabadalal.textstories.ui.player

import androidx.compose.ui.graphics.Color
import com.avinabadalal.textstories.domain.script.ChatTheme
import com.avinabadalal.textstories.domain.script.Script

/** Colors used to draw a chat, derived from the script. */
data class ChatColors(
    val background: Color,
    val headerBackground: Color,
    val primaryText: Color,
    val secondaryText: Color,
    val ourBubbleForeground: Color,
    val ourBubbleBackground: Color,
    val theirBubbleForeground: Color,
    val theirBubbleBackground: Color,
)

/** Parses a `#RRGGBB` string, returning [fallback] if it is malformed. */
fun parseHexColor(hex: String, fallback: Color): Color =
    runCatching { Color(android.graphics.Color.parseColor(hex)) }.getOrDefault(fallback)

/** Builds the [ChatColors] for this script. */
fun Script.chatColors(): ChatColors {
    val dark = theme == ChatTheme.DARK
    return ChatColors(
        background = if (dark) Color(0xFF121212) else Color.White,
        headerBackground = if (dark) Color(0xFF1E1E1E) else Color(0xFFF5F5F5),
        primaryText = if (dark) Color.White else Color.Black,
        secondaryText = if (dark) Color(0xFFB0B0B0) else Color(0xFF6B6B6B),
        ourBubbleForeground = parseHexColor(ourChatBubbleForegroundColor, Color.White),
        ourBubbleBackground = parseHexColor(ourChatBubbleBackgroundColor, Color(0xFF0B93F6)),
        theirBubbleForeground = parseHexColor(theirChatBubbleForegroundColor, Color.Black),
        theirBubbleBackground = parseHexColor(theirChatBubbleBackgroundColor, Color(0xFFE5E5EA)),
    )
}
