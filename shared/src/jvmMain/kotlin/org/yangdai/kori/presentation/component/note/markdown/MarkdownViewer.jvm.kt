package org.yangdai.kori.presentation.component.note.markdown

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.awt.SwingPanel
import androidx.compose.ui.util.fastRoundToInt
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kori.shared.generated.resources.Res
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.mapLatest
import org.yangdai.kori.presentation.component.note.markdown.MarkdownDefaults.Placeholders
import org.yangdai.kori.presentation.component.note.markdown.MarkdownDefaults.coroutineCancellationToken
import org.yangdai.kori.presentation.component.note.markdown.MarkdownDefaults.createScrollToOffsetScript
import org.yangdai.kori.presentation.component.note.markdown.MarkdownDefaults.escaped
import org.yangdai.kori.presentation.component.note.markdown.MarkdownDefaults.processMarkdown
import org.yangdai.kori.presentation.theme.AppConfig
import org.yangdai.kori.presentation.util.AppLockManager
import org.yangdai.kori.presentation.util.toHexColor
import java.awt.Desktop
import java.net.URI
import kotlin.time.Duration.Companion.milliseconds

private object StaticUris {
    val MERMAID = Res.getUri("files/mermaid.min.js")
    val KATEX = Res.getUri("files/katex/katex.min.js")
    val KATEX_CSS = Res.getUri("files/katex/katex.min.css")
    val KATEX_RENDER = Res.getUri("files/katex/auto-render.min.js")
    val PRISM = Res.getUri("files/prism/prism.js")
    val PRISM_LIGHT_CSS = Res.getUri("files/prism/prism-theme-light.css")
    val PRISM_DARK_CSS = Res.getUri("files/prism/prism-theme-dark.css")
}

private fun String.processHtml(styles: MarkdownStyles, appConfig: AppConfig) = this
    .replace(Placeholders.TEXT_COLOR, styles.hexTextColor)
    .replace(Placeholders.BACKGROUND_COLOR, styles.backgroundColor.toHexColor())
    .replace(Placeholders.CODE_BACKGROUND, styles.hexCodeBackgroundColor)
    .replace(Placeholders.PRE_BACKGROUND, styles.hexPreBackgroundColor)
    .replace(Placeholders.QUOTE_BACKGROUND, styles.hexQuoteBackgroundColor)
    .replace(Placeholders.LINK_COLOR, styles.hexLinkColor)
    .replace(Placeholders.BORDER_COLOR, styles.hexBorderColor)
    .replace(Placeholders.COLOR_SCHEME, if (appConfig.darkMode) "dark" else "light")
    .replace(Placeholders.FONT_SCALE, "${(appConfig.fontScale * 100).fastRoundToInt()}%")
    .replace("{{MERMAID}}", StaticUris.MERMAID)
    .replace("{{KATEX}}", StaticUris.KATEX)
    .replace("{{KATEX-CSS}}", StaticUris.KATEX_CSS)
    .replace("{{KATEX-RENDER}}", StaticUris.KATEX_RENDER)
    .replace("{{PRISM}}", StaticUris.PRISM)
    .replace("{{PRISM-LIGHT-CSS}}", StaticUris.PRISM_LIGHT_CSS)
    .replace("{{PRISM-DARK-CSS}}", StaticUris.PRISM_DARK_CSS)

@OptIn(FlowPreview::class, ExperimentalCoroutinesApi::class)
@Composable
actual fun MarkdownViewer(
    modifier: Modifier,
    textFieldState: TextFieldState,
    firstVisibleCharPositon: Int,
    isSheetVisible: Boolean,
    printTrigger: MutableState<Boolean>,
    styles: MarkdownStyles,
    appConfig: AppConfig
) {
    val template = remember(styles, appConfig) {
        HTMLTemplate.processHtml(styles, appConfig)
    }

    val pageLoaded = remember { MutableStateFlow(false) }
    val panel = remember(textFieldState) {
        JavaFxMarkdownView(object : JavaFxMarkdownView.Listener {
            override fun onSucceeded() {
                pageLoaded.value = true
            }

            override fun onFailed() {
                pageLoaded.value = false
                println("WebView failed to load content.")
            }

            override fun onExternalLink(url: String) {
                try {
                    if (Desktop.isDesktopSupported()
                        && Desktop.getDesktop().isSupported(Desktop.Action.BROWSE)
                    ) {
                        Desktop.getDesktop().browse(URI(url))
                    }
                } catch (e: Exception) {
                    e.printStackTrace()
                }
            }
        })
    }
    val isPageLoaded by pageLoaded.collectAsStateWithLifecycle()

    LaunchedEffect(isPageLoaded, panel) {
        if (!isPageLoaded) return@LaunchedEffect
        snapshotFlow { textFieldState.text }
            .debounce(200L.milliseconds)
            .mapLatest { markdownText ->
                processMarkdown(markdownText.toString(), coroutineCancellationToken()).escaped()
            }
            .flowOn(Dispatchers.Default)
            .collect { escapedHtml ->
                val script = """
                if (typeof updateMarkdownContent === 'function') {
                    updateMarkdownContent(`$escapedHtml`);
                } else {
                    console.error('updateMarkdownContent function not found');
                }
            """.trimIndent()
                panel.executeScript(script)
            }
    }

    DisposableEffect(panel) {
        onDispose { panel.clear() }
    }

    val panelBackground = MaterialTheme.colorScheme.background
    SwingPanel(
        factory = {
            panel.setHtmlBackground(
                java.awt.Color(
                    (panelBackground.red * 255).toInt(),
                    (panelBackground.green * 255).toInt(),
                    (panelBackground.blue * 255).toInt(),
                    (panelBackground.alpha * 255).toInt()
                )
            )
            panel
        },
        modifier = modifier
    )

    LaunchedEffect(template) {
        pageLoaded.value = false
        panel.setContent(template)
    }

    LaunchedEffect(firstVisibleCharPositon) {
        val source = MarkdownSource.from(textFieldState.text)
        panel.executeScript(firstVisibleCharPositon.createScrollToOffsetScript(source))
    }

    val isUnlocked by AppLockManager.isUnlocked.collectAsStateWithLifecycle()
    LaunchedEffect(isSheetVisible, isUnlocked) {
        if (isSheetVisible || !isUnlocked) {
            panel.disableMouseEvents()
        } else {
            panel.enableMouseEvents()
        }
    }

    LaunchedEffect(printTrigger.value) {
        if (!printTrigger.value) return@LaunchedEffect
        panel.print()
        printTrigger.value = false
    }
}
