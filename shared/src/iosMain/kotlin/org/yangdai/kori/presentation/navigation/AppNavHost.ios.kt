package org.yangdai.kori.presentation.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.scene.DialogSceneStrategy
import androidx.navigation3.scene.SinglePaneSceneStrategy
import androidx.navigation3.ui.NavDisplay
import kfile.PlatformFile
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf
import org.yangdai.kori.presentation.screen.file.FileScreen
import org.yangdai.kori.presentation.screen.folders.FoldersScreen
import org.yangdai.kori.presentation.screen.main.MainScreen
import org.yangdai.kori.presentation.screen.main.MainViewModel
import org.yangdai.kori.presentation.screen.note.NoteScreen
import org.yangdai.kori.presentation.screen.settings.SettingsScreen
import org.yangdai.kori.presentation.screen.template.TemplateScreen
import org.yangdai.kori.presentation.util.ExternalUriHandler
import platform.Foundation.NSURL

@OptIn(ExperimentalComposeUiApi::class)
@Composable
actual fun AppNavHostCore(
    modifier: Modifier,
    mainViewModel: MainViewModel,
    backStack: NavBackStack<NavKey>
) {
    val navigate: (Screen) -> Unit = { backStack.add(it) }
    val navigateUp: () -> Unit = { backStack.removeLastOrNull() }

    NavDisplay(
        backStack = backStack,
        modifier = modifier,
        onBack = navigateUp,
        entryDecorators = listOf(
            rememberSaveableStateHolderNavEntryDecorator(),
            rememberViewModelStoreNavEntryDecorator()
        ),
        sceneStrategies = listOf(DialogSceneStrategy(), SinglePaneSceneStrategy()),
        entryProvider = entryProvider {
            entry<Screen.Main> {
                MainScreen(mainViewModel, navigate)
                DisposableEffect(Unit) {
                    ExternalUriHandler.listener = { uri ->
                        if (uri.startsWith("file://")) navigate(Screen.File(uri))
                        else runCatching { Screen.Note(id = uri) }.onSuccess { navigate(it) }
                    }
                    onDispose { ExternalUriHandler.listener = null }
                }
            }
            entry<Screen.Note> { note ->
                NoteScreen(
                    viewModel = koinViewModel { parametersOf(note) },
                    navigateToScreen = navigate,
                    navigateUp = navigateUp
                )
            }
            entry<Screen.File> { file ->
                val url = NSURL.URLWithString(file.path) ?: return@entry
                FileScreen(
                    viewModel = koinViewModel { parametersOf(PlatformFile(url)) },
                    navigateToScreen = navigate,
                    navigateUp = navigateUp
                )
            }
            entry<Screen.Template> { template ->
                TemplateScreen(
                    viewModel = koinViewModel { parametersOf(template) },
                    navigateToScreen = navigate,
                    navigateUp = navigateUp
                )
            }
            entry<Screen.Settings>(
                metadata = DialogSceneStrategy.dialog(
                    DialogProperties(
                        dismissOnBackPress = false,
                        dismissOnClickOutside = false,
                        usePlatformDefaultWidth = false,
                        usePlatformInsets = false,
                        useSoftwareKeyboardInset = false,
                        scrimColor = Color.Black.copy(alpha = 0.32f),
                        animateTransition = false
                    )
                )
            ) {
                SettingsScreen(mainViewModel, navigateUp)
            }
            entry<Screen.Folders> {
                FoldersScreen(navigateUp = navigateUp)
            }
        }
    )
}
