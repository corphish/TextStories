package com.avinabadalal.textstories.ui.player

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.style.TextOverflow
import com.avinabadalal.textstories.domain.player.ChatEntry
import com.avinabadalal.textstories.domain.player.PlaybackState
import com.avinabadalal.textstories.domain.script.Script

/**
 * Draws a chat for [script] at the moment described by [state]: a header with the chat name and the
 * rows played so far, following the newest row.
 */
@Composable
fun ChatView(script: Script, state: PlaybackState, modifier: Modifier = Modifier) {
    val colors = script.chatColors()
    val listState = rememberLazyListState()
    val rowCount = state.entries.size + if (state.typingSender != null) 1 else 0
    // Keyed on the playback position too: a typing indicator is replaced by a taller message, or a reaction makes
    // the last bubble taller, without the row count changing, and the list still has to follow to the bottom.
    LaunchedEffect(rowCount, state.position, state.typingSender) {
        if (rowCount > 0) {
            listState.animateScrollToItem(rowCount - 1)
            // Then scroll as far as the content allows, so a tall last bubble ends up fully visible.
            listState.scrollBy(SCROLL_TO_END_PX)
        }
    }

    Column(modifier.background(colors.background)) {
        Box(Modifier.fillMaxWidth().background(colors.headerBackground).padding(16.dp), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    script.name,
                    color = colors.primaryText,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 18.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (script.isGroupChat && script.participants.isNotEmpty()) {
                    Text(script.participants.joinToString(), color = colors.secondaryText, fontSize = 12.sp)
                }
            }
        }
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            items(state.entries, key = { it.id }) { entry ->
                when (entry) {
                    is ChatEntry.MessageEntry -> MessageBubble(
                        message = entry.message,
                        colors = colors,
                        fontSizeSp = script.fontSize,
                        showSenderName = script.isGroupChat,
                        effect = state.effect,
                    )
                    is ChatEntry.DateDividerEntry -> CenteredLabel(entry.label, colors, FontWeight.Medium)
                    is ChatEntry.SystemNoticeEntry -> CenteredLabel(entry.text, colors, FontWeight.Normal)
                }
            }
            state.typingSender?.let { sender ->
                item(key = "typing") {
                    TypingIndicator(
                        sender = sender,
                        isMine = sender == Script.ME,
                        showSenderName = script.isGroupChat,
                        colors = colors,
                    )
                }
            }
        }
    }
}

@Composable
private fun CenteredLabel(text: String, colors: ChatColors, weight: FontWeight) {
    Text(
        text,
        color = colors.secondaryText,
        fontSize = 12.sp,
        fontWeight = weight,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 8.dp),
    )
}

/** More than any chat is tall; scrolling by it stops at the end of the content. */
private const val SCROLL_TO_END_PX = 1_000_000f
