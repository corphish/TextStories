package com.avinabadalal.textstories.ui.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import com.avinabadalal.textstories.ui.ai.AiStatusScreen
import com.avinabadalal.textstories.ui.editor.EditorScreen
import com.avinabadalal.textstories.ui.player.PlayerScreen
import com.avinabadalal.textstories.ui.scripts.ScriptListScreen
import com.avinabadalal.textstories.ui.shared.SharedScriptScreen

/**
 * Navigation graph of the signed-in app.
 *
 * @param onSignOut signs the user out.
 * @param incoming a script another app asked to open, or null; opened as soon as it is set.
 * @param onIncomingHandled called after [incoming] was opened.
 */
@Composable
fun AppNavigation(onSignOut: () -> Unit, incoming: IncomingContent?, onIncomingHandled: () -> Unit) {
    val backStack = rememberNavBackStack(ScriptListRoute)
    LaunchedEffect(incoming) {
        incoming?.let {
            backStack.add(it.toRoute())
            onIncomingHandled()
        }
    }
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
                    onAiStatus = { backStack.add(AiStatusRoute) },
                    onSignOut = onSignOut,
                )
            }
            entry<PlayerRoute> { route ->
                PlayerScreen(scriptId = route.scriptId, onBack = { backStack.removeLastOrNull() })
            }
            entry<SharedScriptRoute> { route ->
                SharedScriptScreen(
                    shareId = route.shareId,
                    fileUri = route.fileUri,
                    onBack = { backStack.removeLastOrNull() },
                )
            }
            entry<AiStatusRoute> { AiStatusScreen(onBack = { backStack.removeLastOrNull() }) }
            entry<EditorRoute> { route ->
                EditorScreen(scriptId = route.scriptId, onBack = { backStack.removeLastOrNull() })
            }
        },
    )
}
