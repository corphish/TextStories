package com.avinabadalal.textstories.ui.navigation

import android.content.Intent

/** A script another app asked this app to open. */
sealed interface IncomingContent {
    /** A published script, opened through a `textstories://script/{shareId}` link. */
    data class PublishedScript(val shareId: String) : IncomingContent

    /** A `.json` script file at [uri]. */
    data class ScriptFile(val uri: String) : IncomingContent
}

/** Extracts the script this view intent asks to open, or null if it asks for nothing this app handles. */
fun Intent.toIncomingContent(): IncomingContent? {
    val data = data ?: return null
    if (action != Intent.ACTION_VIEW) return null
    return if (data.scheme == "textstories" && data.host == "script") {
        data.lastPathSegment?.let(IncomingContent::PublishedScript)
    } else {
        IncomingContent.ScriptFile(data.toString())
    }
}

internal fun IncomingContent.toRoute(): SharedScriptRoute = when (this) {
    is IncomingContent.PublishedScript -> SharedScriptRoute(shareId = shareId)
    is IncomingContent.ScriptFile -> SharedScriptRoute(fileUri = uri)
}
