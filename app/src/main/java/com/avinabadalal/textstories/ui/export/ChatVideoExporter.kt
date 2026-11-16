package com.avinabadalal.textstories.ui.export

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.net.Uri
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import androidx.media3.common.Effect
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.BitmapOverlay
import androidx.media3.effect.OverlayEffect
import androidx.media3.effect.TextureOverlay
import androidx.media3.transformer.Composition
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.Effects
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.ProgressHolder
import androidx.media3.transformer.Transformer
import com.avinabadalal.textstories.domain.player.PlaybackTimeline
import com.avinabadalal.textstories.domain.script.Script
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import javax.inject.Inject
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext

/**
 * Renders the playback of a script to an MP4 video and saves it to the user's Movies folder.
 *
 * Media3 Transformer does the encoding: it is given a blank still image as long as the playback, and calls
 * [ChatFrameRenderer] for every output frame to draw the chat at that moment.
 */
@OptIn(UnstableApi::class)
class ChatVideoExporter @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    /** Length of the video for [script], in milliseconds. */
    fun durationMs(script: Script): Long = PlaybackTimeline(script).totalMs

    /**
     * Renders [script] and returns the content uri of the saved video. [onProgress] gets values from 0 to 1.
     * Cancelling the calling coroutine stops the export and deletes the partial file.
     */
    suspend fun export(script: Script, onProgress: (Float) -> Unit): Uri {
        val timeline = PlaybackTimeline(script)
        val renderer = ChatFrameRenderer(script, timeline)
        val directory = File(context.cacheDir, "export").apply { mkdirs() }
        val output = File(directory, "video.mp4").apply { delete() }
        try {
            render(timeline, renderer, blankImage(directory, renderer), output, onProgress)
            return withContext(Dispatchers.IO) { saveToMovies(output, script.name) }
        } finally {
            output.delete()
        }
    }

    private suspend fun render(timeline: PlaybackTimeline, renderer: ChatFrameRenderer, blank: File, output: File, onProgress: (Float) -> Unit) {
        withContext(Dispatchers.Main) {
            suspendCancellableCoroutine { continuation ->
                val overlay = object : BitmapOverlay() {
                    override fun getBitmap(presentationTimeUs: Long): Bitmap = renderer.render(presentationTimeUs / 1000)
                }
                val item = EditedMediaItem.Builder(MediaItem.Builder().setUri(Uri.fromFile(blank)).setImageDurationMs(timeline.totalMs).build())
                    .setDurationUs(timeline.totalMs * 1000)
                    .setFrameRate(FRAME_RATE)
                    .setRemoveAudio(true)
                    .setEffects(Effects(listOf<AudioProcessor>(), listOf<Effect>(OverlayEffect(listOf<TextureOverlay>(overlay)))))
                    .build()
                val handler = Handler(Looper.getMainLooper())
                lateinit var transformer: Transformer
                val progressHolder = ProgressHolder()
                val poll = object : Runnable {
                    override fun run() {
                        if (transformer.getProgress(progressHolder) != Transformer.PROGRESS_STATE_NOT_STARTED) {
                            onProgress(progressHolder.progress / 100f)
                        }
                        handler.postDelayed(this, PROGRESS_POLL_MS)
                    }
                }
                transformer = Transformer.Builder(context)
                    .setVideoMimeType(MimeTypes.VIDEO_H264)
                    .addListener(object : Transformer.Listener {
                        override fun onCompleted(composition: Composition, exportResult: ExportResult) {
                            handler.removeCallbacks(poll)
                            continuation.resume(Unit)
                        }

                        override fun onError(composition: Composition, exportResult: ExportResult, exportException: ExportException) {
                            handler.removeCallbacks(poll)
                            continuation.resumeWithException(exportException)
                        }
                    })
                    .build()
                continuation.invokeOnCancellation {
                    handler.post {
                        handler.removeCallbacks(poll)
                        transformer.cancel()
                    }
                }
                transformer.start(item, output.absolutePath)
                handler.post(poll)
            }
        }
    }

    /** A black still image of the video's size; Transformer needs an input to play for the length of the video. */
    private fun blankImage(directory: File, renderer: ChatFrameRenderer): File {
        val file = File(directory, "blank-${renderer.width}x${renderer.height}.png")
        if (!file.exists()) {
            val bitmap = Bitmap.createBitmap(renderer.width, renderer.height, Bitmap.Config.ARGB_8888).apply { eraseColor(Color.BLACK) }
            file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
            bitmap.recycle()
        }
        return file
    }

    /** Copies [file] to `Movies/Text Stories` through MediaStore, which needs no storage permission. */
    private fun saveToMovies(file: File, scriptName: String): Uri {
        val safeName = scriptName.replace(Regex("[^A-Za-z0-9_-]+"), "_").trim('_').ifEmpty { "story" }
        val values = ContentValues().apply {
            put(MediaStore.Video.Media.DISPLAY_NAME, "$safeName-${System.currentTimeMillis()}.mp4")
            put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
            put(MediaStore.Video.Media.RELATIVE_PATH, Environment.DIRECTORY_MOVIES + "/Text Stories")
            put(MediaStore.Video.Media.IS_PENDING, 1)
        }
        val resolver = context.contentResolver
        val uri = checkNotNull(resolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values)) { "Could not create the video file" }
        try {
            resolver.openOutputStream(uri)!!.use { out -> file.inputStream().use { it.copyTo(out) } }
            resolver.update(uri, ContentValues().apply { put(MediaStore.Video.Media.IS_PENDING, 0) }, null, null)
        } catch (failure: Exception) {
            resolver.delete(uri, null, null)
            throw failure
        }
        return uri
    }

    private companion object {
        const val FRAME_RATE = 30
        const val PROGRESS_POLL_MS = 300L
    }
}
