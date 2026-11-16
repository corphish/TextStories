package com.avinabadalal.textstories.ui.share

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import com.avinabadalal.textstories.R
import com.avinabadalal.textstories.domain.script.Script
import com.avinabadalal.textstories.domain.script.ScriptCodec
import java.io.File

private const val JSON_MIME_TYPE = "application/json"

/** Opens the system share sheet with [script] attached as a `.json` file other TextStories users can open. */
fun shareScriptFile(context: Context, script: Script) {
    val directory = File(context.cacheDir, "shared").apply { mkdirs() }
    val fileName = script.name.replace(Regex("[^A-Za-z0-9_-]+"), "_").trim('_').ifEmpty { "script" } + ".json"
    val file = File(directory, fileName).apply { writeText(ScriptCodec.encode(script)) }
    val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    val send = Intent(Intent.ACTION_SEND).apply {
        type = JSON_MIME_TYPE
        putExtra(Intent.EXTRA_STREAM, uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(Intent.createChooser(send, null))
}

/** Opens the system share sheet with the deep [link] to a published script. */
fun shareScriptLink(context: Context, link: String, scriptName: String) {
    val send = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, context.getString(R.string.share_link_message, scriptName, link))
    }
    context.startActivity(Intent.createChooser(send, null))
}

/** Opens the system share sheet with the saved video at [uri]. */
fun shareVideo(context: Context, uri: Uri) {
    val send = Intent(Intent.ACTION_SEND).apply {
        type = "video/mp4"
        putExtra(Intent.EXTRA_STREAM, uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(Intent.createChooser(send, null))
}
