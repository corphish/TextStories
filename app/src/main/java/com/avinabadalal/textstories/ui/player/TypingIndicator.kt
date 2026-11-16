package com.avinabadalal.textstories.ui.player

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.StartOffset
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private const val DOT_COUNT = 3
private const val DOT_CYCLE_MS = 900
private const val DOT_STAGGER_MS = 150
private const val DOT_DIM_ALPHA = 0.3f

/** An animated "typing…" bubble for [sender]; the name is shown only when [showSenderName] is true. */
@Composable
fun TypingIndicator(
    sender: String,
    isMine: Boolean,
    showSenderName: Boolean,
    colors: ChatColors,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 2.dp),
        horizontalAlignment = if (isMine) Alignment.End else Alignment.Start,
    ) {
        if (showSenderName && !isMine) {
            Text(sender, color = colors.secondaryText, fontSize = 12.sp, modifier = Modifier.padding(start = 8.dp))
        }
        val foreground = if (isMine) colors.ourBubbleForeground else colors.theirBubbleForeground
        val background = if (isMine) colors.ourBubbleBackground else colors.theirBubbleBackground
        val transition = rememberInfiniteTransition(label = "typing")
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(18.dp))
                .background(background)
                .padding(horizontal = 14.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            repeat(DOT_COUNT) { index ->
                val dotAlpha by transition.animateFloat(
                    initialValue = DOT_DIM_ALPHA,
                    targetValue = DOT_DIM_ALPHA,
                    animationSpec = infiniteRepeatable(
                        animation = keyframes {
                            durationMillis = DOT_CYCLE_MS
                            DOT_DIM_ALPHA at 0
                            1f at DOT_CYCLE_MS / 3
                            DOT_DIM_ALPHA at 2 * DOT_CYCLE_MS / 3
                        },
                        repeatMode = RepeatMode.Restart,
                        initialStartOffset = StartOffset(index * DOT_STAGGER_MS),
                    ),
                    label = "dot$index",
                )
                Box(Modifier.size(8.dp).alpha(dotAlpha).clip(CircleShape).background(foreground))
            }
        }
    }
}
