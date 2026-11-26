package com.avinabadalal.textstories.ui.navigation

import android.content.Intent
import com.avinabadalal.textstories.domain.script.SHARE_LINK_HOST
import com.avinabadalal.textstories.domain.script.SHARE_LINK_PATH

/** A script another app asked this app to open. */
sealed interface IncomingContent {
    /** A published script, opened through a `https://<share host>/s/{shareId}` App Link. */
    data class PublishedScript(val shareId: String) : IncomingContent

    /** A `.json` script file at [uri]. */
    data class ScriptFile(val uri: String) : IncomingContent
}

/** Extracts the script this view intent asks to open, or null if it asks for nothing this app handles. */
fun Intent.toIncomingContent(): IncomingContent? {
    val data = data ?: return null
    if (action != Intent.ACTION_VIEW) return null
    if (data.scheme == "https") {
        if (data.host != SHARE_LINK_HOST) return null
        val shareId = data.path?.takeIf { it.startsWith(SHARE_LINK_PATH) }?.removePrefix(SHARE_LINK_PATH)?.trimEnd('/')
        return shareId?.takeIf { it.isNotEmpty() && '/' !in it }?.let(IncomingContent::PublishedScript)
    }
    return IncomingContent.ScriptFile(data.toString())
}

internal fun IncomingContent.toRoute(): SharedScriptRoute = when (this) {
    is IncomingContent.PublishedScript -> SharedScriptRoute(shareId = shareId)
    is IncomingContent.ScriptFile -> SharedScriptRoute(fileUri = uri)
}
