package org.yangdai.kori.presentation.component.note.markdown

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.surfaceColorAtElevation
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.dp
import kmark.flavours.gfm.GFMFlavourDescriptor
import kmark.html.HtmlGenerator
import kmark.parser.CancellationToken
import kmark.parser.MarkdownParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import org.yangdai.kori.presentation.component.note.markdown.MarkdownStyles.Companion.toMarkdownStyles
import org.yangdai.kori.presentation.theme.AppConfig
import org.yangdai.kori.presentation.theme.LocalAppConfig
import org.yangdai.kori.presentation.theme.linkColor
import org.yangdai.kori.presentation.util.toHexColor

data class MarkdownStyles(
    val hexTextColor: String,
    val hexCodeBackgroundColor: String,
    val hexPreBackgroundColor: String,
    val hexQuoteBackgroundColor: String,
    val hexLinkColor: String,
    val hexBorderColor: String,
    val backgroundColor: Int
) {
    companion object {
        fun ColorScheme.toMarkdownStyles() = MarkdownStyles(
            hexTextColor = this.onSurface.toArgb().toHexColor(),
            hexCodeBackgroundColor = this.surfaceVariant.toArgb().toHexColor(),
            hexPreBackgroundColor = this.surfaceColorAtElevation(1.dp).toArgb().toHexColor(),
            hexQuoteBackgroundColor = this.secondaryContainer.toArgb().toHexColor(),
            hexLinkColor = linkColor.toArgb().toHexColor(),
            hexBorderColor = this.outline.toArgb().toHexColor(),
            backgroundColor = this.surface.toArgb()
        )
    }
}

object MarkdownDefaults {

    object Placeholders {
        const val TEXT_COLOR = "{{TEXT_COLOR}}"
        const val BACKGROUND_COLOR = "{{BACKGROUND_COLOR}}"
        const val CODE_BACKGROUND = "{{CODE_BACKGROUND}}"
        const val PRE_BACKGROUND = "{{PRE_BACKGROUND}}"
        const val QUOTE_BACKGROUND = "{{QUOTE_BACKGROUND}}"
        const val LINK_COLOR = "{{LINK_COLOR}}"
        const val BORDER_COLOR = "{{BORDER_COLOR}}"
        const val COLOR_SCHEME = "{{COLOR_SCHEME}}"
        const val FONT_SCALE = "{{FONT_SCALE}}"
        const val CONTENT = "{{CONTENT}}"
    }

    private val flavor = GFMFlavourDescriptor()
    val parser = MarkdownParser(flavor, true, CancellationToken.NonCancellable)

    /** Cancellation token tied to the calling coroutine, for use inside mapLatest. */
    suspend fun coroutineCancellationToken(): CancellationToken {
        val context = currentCoroutineContext()
        return CancellationToken { context.ensureActive() }
    }

    /**
     * Parses [content] and generates HTML. [cancellationToken] is checked during parsing;
     * pass a coroutine-backed token so cancelled/outdated parses stop early.
     */
    suspend fun processMarkdown(
        content: String,
        cancellationToken: CancellationToken = CancellationToken.NonCancellable
    ): String = withContext(Dispatchers.Default) {
        // kmark requires LF line endings; normalize CRLF/CR to LF before parsing.
        // Use the same normalized text for HTML generation so md-src-pos offsets stay consistent.
        val source = MarkdownSource.from(content)
        val parser = MarkdownParser(flavor, true, cancellationToken)
        val tree = parser.buildMarkdownTreeFromString(source.text as CharSequence)
        HtmlGenerator(source.text, tree, flavor, true).generateHtml()
    }

    /**
     * Escapes text for injection into a JavaScript template literal (`...`).
     * Single pass over the input; also escapes `<` so content containing `</script>`
     * cannot break out of the surrounding script tag.
     */
    fun String.escaped(): String = buildString(length) {
        for (ch in this@escaped) {
            when (ch) {
                '\\' -> append("\\\\")
                '`' -> append("\\`")
                '\'' -> append("\\'")
                '\n' -> append("\\n")
                '<' -> append("\\u003C")
                '\r' -> Unit // drop carriage returns
                else -> append(ch)
            }
        }
    }

    // 构建 JavaScript 脚本。HTML 中的 md-src-pos 来自规范化后的文本，
    // 因此把原始文本中的字符位置映射到规范化坐标后再注入。
    fun Int.createScrollToOffsetScript(source: MarkdownSource? = null): String = """
        (function(targetOffset) {
            if (document.readyState === 'complete' || document.readyState === 'interactive') {
                let bestMatch = null;
                let minDiff = Infinity;
                let closestPrecedingElement = null;
                let smallestNegativeDiff = -Infinity;

                // Single traversal: track both the tightest containing element and
                // the closest preceding element in one pass.
                document.querySelectorAll('[md-src-pos]').forEach(element => {
                    const rangeString = element.getAttribute('md-src-pos');
                    if (!rangeString) return;
                    const range = rangeString.split('..').map(Number);
                    if (range.length < 2 || isNaN(range[0]) || isNaN(range[1])) return;

                    const startOffset = range[0];
                    const endOffset = range[1];

                    if (targetOffset >= startOffset && targetOffset <= endOffset) {
                        const diff = targetOffset - startOffset;
                        if (diff < minDiff) {
                            minDiff = diff;
                            bestMatch = element;
                        }
                    }
                    if (startOffset <= targetOffset) {
                        const diff = startOffset - targetOffset;
                        if (diff > smallestNegativeDiff) {
                            smallestNegativeDiff = diff;
                            closestPrecedingElement = element;
                        }
                    }
                });

                const target = bestMatch || closestPrecedingElement;
                if (target) target.scrollIntoView({ behavior: 'smooth', block: 'start' });
            }
        })(${source?.normalizedOffset(this) ?: this}); // 注入规范化坐标的 targetOffset
    """.trimIndent()
}

@Composable
expect fun MarkdownViewer(
    modifier: Modifier,
    textFieldState: TextFieldState,
    firstVisibleCharPositon: Int,
    isSheetVisible: Boolean,
    printTrigger: MutableState<Boolean>,
    styles: MarkdownStyles = MaterialTheme.colorScheme.toMarkdownStyles(),
    appConfig: AppConfig = LocalAppConfig.current
)