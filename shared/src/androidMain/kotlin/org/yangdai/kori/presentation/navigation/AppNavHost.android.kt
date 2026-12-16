package org.yangdai.kori.presentation.navigation

import android.content.Intent
import androidx.activity.compose.LocalActivity
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.net.toUri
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
import org.yangdai.kori.presentation.util.parseSharedContent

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
        sceneStrategies = listOf(DialogSceneStrategy(), SinglePaneSceneStrategy()),
        transitionSpec = {
            sharedAxisXIn(
                initialOffsetX = { (it * INITIAL_OFFSET_FACTOR).toInt() }
            ) togetherWith sharedAxisXOut(
                targetOffsetX = { -(it * INITIAL_OFFSET_FACTOR).toInt() }
            )
        },
        popTransitionSpec = {
            sharedAxisXIn(
                initialOffsetX = { -(it * INITIAL_OFFSET_FACTOR).toInt() }
            ) togetherWith sharedAxisXOut(
                targetOffsetX = { (it * INITIAL_OFFSET_FACTOR).toInt() }
            )
        },
        predictivePopTransitionSpec = { _ ->
            sharedAxisXIn(
                initialOffsetX = { -(it * INITIAL_OFFSET_FACTOR).toInt() }
            ) togetherWith sharedAxisXOut(
                targetOffsetX = { (it * INITIAL_OFFSET_FACTOR).toInt() }
            )
        },
        entryDecorators = listOf(
            rememberSaveableStateHolderNavEntryDecorator(),
            rememberViewModelStoreNavEntryDecorator()
        ),
        entryProvider = entryProvider {
            entry<Screen.Main> {
                MainScreen(mainViewModel, navigate)
                val activity = LocalActivity.current
                val context = LocalContext.current.applicationContext
                SideEffect {
                    val currentActivity = activity ?: return@SideEffect
                    val intent = currentActivity.intent ?: return@SideEffect
                    val destination = intent.extras?.getString("KEY_DESTINATION")
                    if (destination != null) {
                        if (destination.startsWith("note/"))
                            navigate(Screen.Note(id = destination.removePrefix("note/")))
                        else
                            navigate(
                                Screen.Note(
                                    noteType = destination.removePrefix("note?noteType=").toInt()
                                )
                            )
                    } else {
                        intent.apply {
                            when (action) {
                                Intent.ACTION_SEND, Intent.ACTION_VIEW, Intent.ACTION_EDIT -> {
                                    val sharedContent = parseSharedContent(context)
                                    if (sharedContent.uri != null) {
                                        navigate(Screen.File(path = sharedContent.uri.toString()))
                                    } else if (sharedContent.title.isNotEmpty() || sharedContent.text.isNotEmpty()) {
                                        navigate(
                                            Screen.Note(
                                                sharedContentTitle = sharedContent.title,
                                                sharedContentText = sharedContent.text,
                                                noteType = sharedContent.type.ordinal
                                            )
                                        )
                                    }
                                }

                                Intent.ACTION_CREATE_NOTE, "com.google.android.gms.actions.CREATE_NOTE" -> {
                                    navigate(Screen.Note())
                                }

                                else -> {}
                            }
                        }
                    }
                    currentActivity.intent = null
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
                val context = LocalContext.current.applicationContext
                FileScreen(
                    viewModel = koinViewModel {
                        parametersOf(
                            PlatformFile(
                                context,
                                file.path.toUri()
                            )
                        )
                    },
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
                        decorFitsSystemWindows = false
                    )
                )
            ) {
                val dialogWindow = (LocalView.current.parent as? DialogWindowProvider)?.window
                SideEffect {
                    dialogWindow?.apply { setDimAmount(0.32f) }
                }
                SettingsScreen(mainViewModel, navigateUp)
            }
            entry<Screen.Folders> {
                FoldersScreen(navigateUp = navigateUp)
            }
        }
    )
}
