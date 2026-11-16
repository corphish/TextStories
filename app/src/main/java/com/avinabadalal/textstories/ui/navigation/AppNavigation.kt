package com.avinabadalal.textstories.ui.navigation

import androidx.compose.runtime.Composable
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import com.avinabadalal.textstories.ui.editor.EditorScreen
import com.avinabadalal.textstories.ui.player.PlayerScreen
import com.avinabadalal.textstories.ui.scripts.ScriptListScreen

/** Navigation graph of the signed-in app. [onSignOut] signs the user out. */
@Composable
fun AppNavigation(onSignOut: () -> Unit) {
    val backStack = rememberNavBackStack(ScriptListRoute)
    NavDisplay(
        backStack = backStack,
        onBack = { backStack.removeLastOrNull() },
        entryDecorators = listOf(
            rememberSaveableStateHolderNavEntryDecorator(),
            rememberViewModelStoreNavEntryDecorator(),
        ),
        entryProvider = entryProvider {
            entry<ScriptListRoute> {
                ScriptListScreen(
                    onPlay = { backStack.add(PlayerRoute(it)) },
                    onEdit = { backStack.add(EditorRoute(it)) },
                    onSignOut = onSignOut,
                )
            }
            entry<PlayerRoute> { route ->
                PlayerScreen(scriptId = route.scriptId, onBack = { backStack.removeLastOrNull() })
            }
            entry<EditorRoute> { route ->
                EditorScreen(scriptId = route.scriptId, onBack = { backStack.removeLastOrNull() })
            }
        },
    )
}
