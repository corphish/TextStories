package com.avinabadalal.textstories.ui.export

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.text.TextUtils
import androidx.compose.ui.graphics.toArgb
import com.avinabadalal.textstories.domain.player.ChatEntry
import com.avinabadalal.textstories.domain.player.ChatMessage
import com.avinabadalal.textstories.domain.player.PlaybackState
import com.avinabadalal.textstories.domain.player.PlaybackTimeline
import com.avinabadalal.textstories.domain.player.TimelineStep
import com.avinabadalal.textstories.domain.script.Scene
import com.avinabadalal.textstories.domain.script.Script
import com.avinabadalal.textstories.ui.player.chatColors
import kotlin.math.max
import kotlin.math.min

/**
 * Draws the chat of a script at any moment of its [PlaybackTimeline] onto a bitmap, to be used as a video frame.
 *
 * It is a second renderer next to the live Compose chat, so it follows the same look: bubbles at most 80% of the
 * width, reactions centered on the bottom edge of the bubble, a one-line header, "Read" labels, deleted messages,
 * sender names in group chats, and the typing, zoom and shake animations. Every frame is a pure function of the time,
 * so the video is deterministic. All sizes are fixed (1080 px = 360 dp) and do not depend on the device's settings.
 *
 * Not thread safe; a renderer is used from one thread.
 */
class ChatFrameRenderer(private val script: Script, private val timeline: PlaybackTimeline) {

    /** Width of the video in pixels. */
    val width = 1080

    /** Height of the video in pixels. */
    val height = 1920

    private val colors = script.chatColors()
    private val background = colors.background.toArgb()
    private val headerBackground = colors.headerBackground.toArgb()
    private val primaryText = colors.primaryText.toArgb()
    private val secondaryText = colors.secondaryText.toArgb()

    private val bitmaps = arrayOf(Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888), Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888))
    private var nextBitmap = 0

    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val rect = RectF()
    private val messageSize = script.fontSize * PX_PER_DP
    private val maxBubbleWidth = width * BUBBLE_MAX_FRACTION

    private val layouts = HashMap<String, StaticLayout>()
    private val layoutsByStep = HashMap<Int, RowsLayout>()

    private val headerHeight = dp(HEADER_INSET_DP + HEADER_DP)
    private val viewportTop = headerHeight
    private val viewportBottom = height - dp(BOTTOM_MARGIN_DP)

    /** Draws the chat at [timeMs] and returns the bitmap; the bitmap is reused two frames later. */
    fun render(timeMs: Long): Bitmap {
        val bitmap = bitmaps[nextBitmap]
        nextBitmap = 1 - nextBitmap
        val canvas = Canvas(bitmap)
        canvas.drawColor(background)

        val step = timeline.stepAt(timeMs)
        val rows = rowsFor(step)
        val scroll = scrollAt(timeMs, step)

        canvas.save()
        canvas.clipRect(0f, viewportTop, width.toFloat(), viewportBottom)
        canvas.translate(0f, viewportTop - scroll + dp(CONTENT_PADDING_DP))
        for (row in rows.rows) drawRow(canvas, row, step, timeMs)
        canvas.restore()

        drawHeader(canvas)
        return bitmap
    }

    // ---- layout ----------------------------------------------------------------------------------------------

    private sealed interface Row {
        val y: Float
        val height: Float
    }

    private class MessageRow(override val y: Float, override val height: Float, val message: ChatMessage, val bubbleTop: Float) : Row
    private class CenteredRow(override val y: Float, override val height: Float, val text: String, val bold: Boolean) : Row
    private class TypingRow(override val y: Float, override val height: Float, val sender: String, val bubbleTop: Float) : Row

    private class RowsLayout(val rows: List<Row>, val contentHeight: Float)

    private fun rowsFor(step: TimelineStep?): RowsLayout {
        val key = step?.index ?: -1
        return layoutsByStep.getOrPut(key) { layoutRows(step?.state ?: PlaybackState(total = script.scenes.size)) }
    }

    private fun layoutRows(state: PlaybackState): RowsLayout {
        val rows = ArrayList<Row>()
        var y = 0f
        for (entry in state.entries) {
            val row: Row = when (entry) {
                is ChatEntry.MessageEntry -> messageRow(y, entry.message)
                is ChatEntry.DateDividerEntry -> CenteredRow(y, dp(CENTERED_ROW_DP), entry.label, bold = true)
                is ChatEntry.SystemNoticeEntry -> CenteredRow(y, dp(CENTERED_ROW_DP), entry.text, bold = false)
            }
            rows += row
            y += row.height + dp(ROW_GAP_DP)
        }
        state.typingSender?.let { sender ->
            val senderLabel = if (script.isGroupChat && sender != Script.ME) dp(SENDER_LABEL_DP) else 0f
            val row = TypingRow(y, senderLabel + dp(TYPING_BUBBLE_DP), sender, y + senderLabel)
            rows += row
            y += row.height + dp(ROW_GAP_DP)
        }
        return RowsLayout(rows, y)
    }

    private fun messageRow(y: Float, message: ChatMessage): MessageRow {
        val senderLabel = if (script.isGroupChat && !message.isMine) dp(SENDER_LABEL_DP) else 0f
        val bubble = bubbleSize(message)
        val overhang = if (message.reactions.isNotEmpty()) dp(REACTION_OVERHANG_DP) else 0f
        val read = if (message.isMine && message.isRead && !message.isDeleted) dp(READ_LABEL_DP) else 0f
        return MessageRow(y, senderLabel + bubble.second + overhang + read, message, y + senderLabel)
    }

    /** The width and height of the bubble of [message]. */
    private fun bubbleSize(message: ChatMessage): Pair<Float, Float> {
        val layout = textLayout(message)
        val textWidth = (0 until layout.lineCount).maxOf { layout.getLineWidth(it) }
        val timeWidth = timePaint.measureText(message.timeSent)
        val w = max(textWidth, timeWidth) + 2 * dp(BUBBLE_PAD_H_DP)
        val h = layout.height + dp(TIME_LINE_DP) + 2 * dp(BUBBLE_PAD_V_DP)
        return w to h
    }

    private fun textLayout(message: ChatMessage): StaticLayout {
        val key = if (message.isDeleted) "deleted:${message.isMine}" else "${message.id}:${message.isMine}"
        return layouts.getOrPut(key) {
            val paint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                textSize = messageSize
                color = (if (message.isMine) colors.ourBubbleForeground else colors.theirBubbleForeground).toArgb()
                if (message.isDeleted) {
                    typeface = Typeface.create(Typeface.DEFAULT, Typeface.ITALIC)
                    alpha = (255 * DELETED_ALPHA).toInt()
                }
            }
            val text = if (message.isDeleted) DELETED_TEXT else message.text
            val textMaxWidth = (maxBubbleWidth - 2 * dp(BUBBLE_PAD_H_DP)).toInt()
            StaticLayout.Builder.obtain(text, 0, text.length, paint, textMaxWidth).setAlignment(Layout.Alignment.ALIGN_NORMAL).build()
        }
    }

    private fun scrollAt(timeMs: Long, step: TimelineStep?): Float {
        fun target(rows: RowsLayout) = max(0f, rows.contentHeight + 2 * dp(CONTENT_PADDING_DP) - (viewportBottom - viewportTop))
        if (step == null) return 0f
        val previous = if (step.index == 0) 0f else target(rowsFor(timeline.steps[step.index - 1]))
        val current = target(rowsFor(step))
        val progress = ((timeMs - step.startMs) / SCROLL_MS).coerceIn(0f, 1f)
        return previous + (current - previous) * smooth(progress)
    }

    // ---- drawing ---------------------------------------------------------------------------------------------

    private fun drawHeader(canvas: Canvas) {
        fillPaint.color = headerBackground
        canvas.drawRect(0f, 0f, width.toFloat(), headerHeight, fillPaint)
        val title = TextUtils.ellipsize(script.name, titlePaint, width - 2 * dp(HEADER_SIDE_DP), TextUtils.TruncateAt.END).toString()
        val hasSubtitle = script.isGroupChat && script.participants.isNotEmpty()
        val titleY = dp(HEADER_INSET_DP) + dp(HEADER_DP) / 2 + if (hasSubtitle) -dp(4f) else titlePaint.textSize / 3
        canvas.drawText(title, (width - titlePaint.measureText(title)) / 2, titleY, titlePaint)
        if (hasSubtitle) {
            val subtitle = TextUtils.ellipsize(script.participants.joinToString(), subtitlePaint, width - 2 * dp(HEADER_SIDE_DP), TextUtils.TruncateAt.END).toString()
            canvas.drawText(subtitle, (width - subtitlePaint.measureText(subtitle)) / 2, titleY + dp(16f), subtitlePaint)
        }
    }

    private fun drawRow(canvas: Canvas, row: Row, step: TimelineStep?, timeMs: Long) {
        when (row) {
            is CenteredRow -> {
                val paint = if (row.bold) dividerPaint else noticePaint
                val text = TextUtils.ellipsize(row.text, paint, width - 2 * dp(24f), TextUtils.TruncateAt.END).toString()
                canvas.drawText(text, (width - paint.measureText(text)) / 2, row.y + row.height / 2 + paint.textSize / 3, paint)
            }
            is TypingRow -> drawTyping(canvas, row, timeMs)
            is MessageRow -> drawMessage(canvas, row, step, timeMs)
        }
    }

    private fun drawMessage(canvas: Canvas, row: MessageRow, step: TimelineStep?, timeMs: Long) {
        val message = row.message
        val (bubbleWidth, bubbleHeight) = bubbleSize(message)
        val side = dp(SIDE_MARGIN_DP)
        val left = if (message.isMine) width - side - bubbleWidth else side
        val top = row.bubbleTop

        if (script.isGroupChat && !message.isMine) {
            canvas.drawText(message.sender, left + dp(8f), row.y + dp(SENDER_LABEL_DP) - dp(5f), senderPaint)
        }

        canvas.save()
        applyEffect(canvas, message, step, timeMs, left + bubbleWidth / 2, top + bubbleHeight / 2)

        fillPaint.color = (if (message.isMine) colors.ourBubbleBackground else colors.theirBubbleBackground).toArgb()
        rect.set(left, top, left + bubbleWidth, top + bubbleHeight)
        canvas.drawRoundRect(rect, dp(BUBBLE_RADIUS_DP), dp(BUBBLE_RADIUS_DP), fillPaint)

        val layout = textLayout(message)
        canvas.save()
        canvas.translate(left + dp(BUBBLE_PAD_H_DP), top + dp(BUBBLE_PAD_V_DP))
        layout.draw(canvas)
        canvas.restore()

        val foreground = (if (message.isMine) colors.ourBubbleForeground else colors.theirBubbleForeground).toArgb()
        timePaint.color = foreground
        timePaint.alpha = (255 * TIME_ALPHA).toInt()
        canvas.drawText(
            message.timeSent,
            left + bubbleWidth - dp(BUBBLE_PAD_H_DP) - timePaint.measureText(message.timeSent),
            top + dp(BUBBLE_PAD_V_DP) + layout.height + dp(TIME_LINE_DP) - dp(3f),
            timePaint,
        )

        if (message.reactions.isNotEmpty()) drawReactions(canvas, message, left, bubbleWidth, top + bubbleHeight)
        canvas.restore()

        if (message.isMine && message.isRead && !message.isDeleted) {
            val y = top + bubbleHeight + (if (message.reactions.isNotEmpty()) dp(REACTION_OVERHANG_DP) else 0f) + dp(READ_LABEL_DP) - dp(3f)
            canvas.drawText(READ_TEXT, width - side - readPaint.measureText(READ_TEXT), y, readPaint)
        }
    }

    /** Centers a pill with the message's reactions on the bottom edge of the bubble. */
    private fun drawReactions(canvas: Canvas, message: ChatMessage, bubbleLeft: Float, bubbleWidth: Float, bubbleBottom: Float) {
        val gap = dp(2f)
        val emojiWidths = message.reactions.map { emojiPaint.measureText(it.emoji) }
        val pillWidth = emojiWidths.sum() + gap * (emojiWidths.size - 1) + 2 * dp(4f)
        val pillHeight = emojiPaint.textSize + 2 * dp(2f)
        val pillLeft = if (message.isMine) bubbleLeft + bubbleWidth - dp(8f) - pillWidth else bubbleLeft + dp(8f)
        val pillTop = bubbleBottom - pillHeight / 2
        fillPaint.color = background
        rect.set(pillLeft, pillTop, pillLeft + pillWidth, pillTop + pillHeight)
        canvas.drawRoundRect(rect, dp(12f), dp(12f), fillPaint)
        var x = pillLeft + dp(4f)
        message.reactions.forEachIndexed { index, reaction ->
            canvas.drawText(reaction.emoji, x, pillTop + dp(2f) + emojiPaint.textSize * 0.82f, emojiPaint)
            x += emojiWidths[index] + gap
        }
    }

    private fun drawTyping(canvas: Canvas, row: TypingRow, timeMs: Long) {
        val isMine = row.sender == Script.ME
        val dot = dp(8f)
        val bubbleWidth = 3 * dot + 2 * dp(4f) + 2 * dp(14f)
        val bubbleHeight = dp(TYPING_BUBBLE_DP)
        val side = dp(SIDE_MARGIN_DP)
        val left = if (isMine) width - side - bubbleWidth else side
        if (script.isGroupChat && !isMine) canvas.drawText(row.sender, left + dp(8f), row.y + dp(SENDER_LABEL_DP) - dp(5f), senderPaint)
        fillPaint.color = (if (isMine) colors.ourBubbleBackground else colors.theirBubbleBackground).toArgb()
        rect.set(left, row.bubbleTop, left + bubbleWidth, row.bubbleTop + bubbleHeight)
        canvas.drawRoundRect(rect, dp(BUBBLE_RADIUS_DP), dp(BUBBLE_RADIUS_DP), fillPaint)
        val foreground = (if (isMine) colors.ourBubbleForeground else colors.theirBubbleForeground).toArgb()
        for (index in 0 until 3) {
            fillPaint.color = foreground
            fillPaint.alpha = (255 * dotAlpha(timeMs, index)).toInt()
            canvas.drawCircle(left + dp(14f) + dot / 2 + index * (dot + dp(4f)), row.bubbleTop + bubbleHeight / 2, dot / 2, fillPaint)
        }
        fillPaint.alpha = 255
    }

    /** The zoom or shake of the step that is playing, applied around the bubble center (cx, cy). */
    private fun applyEffect(canvas: Canvas, message: ChatMessage, step: TimelineStep?, timeMs: Long, cx: Float, cy: Float) {
        val scene = step?.scene ?: return
        val (target, duration) = when (scene) {
            is Scene.Zoom -> scene.targetMessageId to scene.durationMs
            is Scene.Shake -> scene.targetMessageId to scene.durationMs
            else -> return
        }
        if (target != message.id || duration <= 0) return
        val progress = ((timeMs - step.startMs).toFloat() / duration).coerceIn(0f, 1f)
        if (scene is Scene.Zoom) {
            val half = if (progress < 0.5f) progress * 2 else (1 - progress) * 2
            val scale = 1f + (ZOOM_SCALE - 1f) * smooth(half)
            canvas.scale(scale, scale, cx, cy)
        } else {
            val targets = floatArrayOf(1f, -1f, 1f, -1f, 1f, -1f, 0f)
            val position = progress * targets.size
            val segment = min(position.toInt(), targets.lastIndex)
            val from = if (segment == 0) 0f else targets[segment - 1]
            canvas.translate((from + (targets[segment] - from) * smooth(position - segment)) * SHAKE_OFFSET_PX, 0f)
        }
    }

    /** One typing dot pulses between dim and bright, each dot a little later than the one before. */
    private fun dotAlpha(timeMs: Long, index: Int): Float {
        val phase = ((timeMs + index * 150L) % DOT_CYCLE_MS).toFloat()
        return when {
            phase < DOT_CYCLE_MS / 3 -> DOT_DIM + (1f - DOT_DIM) * phase / (DOT_CYCLE_MS / 3)
            phase < 2 * DOT_CYCLE_MS / 3 -> 1f - (1f - DOT_DIM) * (phase - DOT_CYCLE_MS / 3) / (DOT_CYCLE_MS / 3)
            else -> DOT_DIM
        }
    }

    // ---- paints and units ------------------------------------------------------------------------------------

    private fun dp(value: Float) = value * PX_PER_DP

    private fun smooth(x: Float) = x * x * (3 - 2 * x)

    private val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        textSize = dp(18f)
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        color = primaryText
    }
    private val subtitlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { textSize = dp(12f); color = secondaryText }
    private val senderPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { textSize = dp(12f); color = secondaryText }
    private val readPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { textSize = dp(11f); color = secondaryText }
    private val timePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { textSize = dp(10f) }
    private val emojiPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { textSize = dp(14f) }
    private val dividerPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        textSize = dp(12f)
        color = secondaryText
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }
    private val noticePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { textSize = dp(12f); color = secondaryText }

    private companion object {
        const val PX_PER_DP = 3f
        const val BUBBLE_MAX_FRACTION = 0.8f
        const val HEADER_INSET_DP = 28f
        const val HEADER_DP = 64f
        const val HEADER_SIDE_DP = 56f
        const val BOTTOM_MARGIN_DP = 24f
        const val CONTENT_PADDING_DP = 8f
        const val SIDE_MARGIN_DP = 12f
        const val ROW_GAP_DP = 4f
        const val BUBBLE_PAD_H_DP = 12f
        const val BUBBLE_PAD_V_DP = 8f
        const val BUBBLE_RADIUS_DP = 18f
        const val TIME_LINE_DP = 14f
        const val SENDER_LABEL_DP = 16f
        const val READ_LABEL_DP = 16f
        const val REACTION_OVERHANG_DP = 12f
        const val CENTERED_ROW_DP = 28f
        const val TYPING_BUBBLE_DP = 36f
        const val SCROLL_MS = 250f
        const val ZOOM_SCALE = 1.25f
        const val SHAKE_OFFSET_PX = 14f
        const val DOT_CYCLE_MS = 900L
        const val DOT_DIM = 0.3f
        const val TIME_ALPHA = 0.7f
        const val DELETED_ALPHA = 0.7f
        const val DELETED_TEXT = "This message was deleted"
        const val READ_TEXT = "Read"
    }
}
