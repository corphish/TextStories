package com.avinabadalal.textstories.ui.navigation

import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable

/** Screens of the signed-in app. */
@Serializable
data object ScriptListRoute : NavKey

/** Read-only player of the script with [scriptId]. */
@Serializable
data class PlayerRoute(val scriptId: String) : NavKey
