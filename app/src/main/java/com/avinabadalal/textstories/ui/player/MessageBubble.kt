package com.avinabadalal.textstories.ui.player

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.avinabadalal.textstories.R
import com.avinabadalal.textstories.domain.player.ChatMessage
import com.avinabadalal.textstories.domain.player.EffectKind
import com.avinabadalal.textstories.domain.player.MessageEffect

private val BubbleShape = RoundedCornerShape(18.dp)
/** A bubble is at most this fraction of the chat width wide. */
private const val BUBBLE_MAX_WIDTH_FRACTION = 0.8f

/** Room reserved below a bubble for the lower half of its reactions. */
private val REACTION_OVERHANG = 12.dp
private const val ZOOM_SCALE = 1.25f
private const val SHAKE_OFFSET_PX = 14f
private const val SHAKE_CYCLES = 6

/**
 * A chat bubble with its sender name (group chats), time, reactions and read state.
 *
 * @param effect the current emphasis animation; only applied if it targets this message.
 * @param showSenderName whether to show the sender above their bubble.
 * @param fontSizeSp message text size.
 */
@Composable
fun MessageBubble(
    message: ChatMessage,
    colors: ChatColors,
    fontSizeSp: Int,
    showSenderName: Boolean,
    effect: MessageEffect?,
    modifier: Modifier = Modifier,
) {
    val scale = remember { Animatable(1f) }
    val shakeX = remember { Animatable(0f) }
    LaunchedEffect(effect?.token) {
        if (effect == null || effect.targetMessageId != message.id) return@LaunchedEffect
        when (effect.kind) {
            EffectKind.ZOOM -> {
                val half = (effect.durationMs / 2).toInt().coerceAtLeast(1)
                scale.animateTo(ZOOM_SCALE, tween(half))
                scale.animateTo(1f, tween(half))
            }
            EffectKind.SHAKE -> {
                val step = (effect.durationMs / (SHAKE_CYCLES + 1)).toInt().coerceAtLeast(1)
                repeat(SHAKE_CYCLES) { shakeX.animateTo(if (it % 2 == 0) SHAKE_OFFSET_PX else -SHAKE_OFFSET_PX, tween(step)) }
                shakeX.animateTo(0f, tween(step))
            }
        }
    }

    val alignment = if (message.isMine) Alignment.End else Alignment.Start
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val maxBubbleWidth = maxWidth * BUBBLE_MAX_WIDTH_FRACTION
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 2.dp),
            horizontalAlignment = alignment,
        ) {
            if (showSenderName && !message.isMine) {
                Text(message.sender, color = colors.secondaryText, fontSize = 12.sp, modifier = Modifier.padding(start = 8.dp))
            }
            val foreground = if (message.isMine) colors.ourBubbleForeground else colors.theirBubbleForeground
            val background = if (message.isMine) colors.ourBubbleBackground else colors.theirBubbleBackground
            val hasReactions = message.reactions.isNotEmpty()
            // The bubble and its reactions animate together; the reactions hang half their height below the bubble.
            Box(
                modifier = Modifier
                    .graphicsLayer {
                        scaleX = scale.value
                        scaleY = scale.value
                        translationX = shakeX.value
                    }
                    .widthIn(max = maxBubbleWidth)
                    .padding(bottom = if (hasReactions) REACTION_OVERHANG else 0.dp),
            ) {
                Column(
                    modifier = Modifier
                        .clip(BubbleShape)
                        .background(background)
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                ) {
                    if (message.isDeleted) {
                        Text(
                            stringResource(R.string.message_deleted),
                            color = foreground.copy(alpha = 0.7f),
                            fontStyle = FontStyle.Italic,
                            fontSize = fontSizeSp.sp,
                        )
                    } else {
                        Text(message.text, color = foreground, fontSize = fontSizeSp.sp)
                    }
                    Text(
                        message.timeSent,
                        color = foreground.copy(alpha = 0.7f),
                        fontSize = 10.sp,
                        modifier = Modifier.align(Alignment.End),
                    )
                }
                if (hasReactions) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                        modifier = Modifier
                            .align(if (message.isMine) Alignment.BottomEnd else Alignment.BottomStart)
                            .padding(horizontal = 8.dp)
                            // Move the emoji down so that its center sits on the bottom edge of the bubble.
                            .layout { measurable, constraints ->
                                val placeable = measurable.measure(constraints)
                                layout(placeable.width, placeable.height) { placeable.place(0, placeable.height / 2) }
                            }
                            .clip(RoundedCornerShape(12.dp))
                            .background(colors.background)
                            .padding(horizontal = 4.dp, vertical = 2.dp),
                    ) {
                        message.reactions.forEach { Text(it.emoji, fontSize = 14.sp) }
                    }
                }
            }
            if (message.isMine && message.isRead && !message.isDeleted) {
                Text(stringResource(R.string.message_read), color = colors.secondaryText, fontSize = 11.sp)
            }
        }
    }
}
