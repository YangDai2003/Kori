package org.yangdai.kori.presentation.component.note.markdown

import android.annotation.SuppressLint
import android.app.Activity
import android.content.Context
import android.graphics.Bitmap
import android.print.PrintAttributes
import android.print.PrintManager
import android.view.View
import android.view.ViewGroup
import android.webkit.JavascriptInterface
import android.webkit.RenderProcessGoneDetail
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.LocalActivity
import androidx.browser.customtabs.CustomTabsIntent
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.util.fastRoundToInt
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.webkit.WebViewAssetLoader
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.mapLatest
import org.yangdai.kori.presentation.component.dialog.ImageViewerDialog
import org.yangdai.kori.presentation.component.note.markdown.MarkdownDefaults.Placeholders
import org.yangdai.kori.presentation.component.note.markdown.MarkdownDefaults.coroutineCancellationToken
import org.yangdai.kori.presentation.component.note.markdown.MarkdownDefaults.createScrollToOffsetScript
import org.yangdai.kori.presentation.component.note.markdown.MarkdownDefaults.escaped
import org.yangdai.kori.presentation.component.note.markdown.MarkdownDefaults.processMarkdown
import org.yangdai.kori.presentation.theme.AppConfig
import org.yangdai.kori.presentation.util.toHexColor
import java.io.File
import kotlin.time.Duration.Companion.milliseconds

@OptIn(FlowPreview::class, ExperimentalCoroutinesApi::class)
@SuppressLint("SetJavaScriptEnabled")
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
        HTMLTemplate
            .replace(Placeholders.TEXT_COLOR, styles.hexTextColor)
            .replace(Placeholders.BACKGROUND_COLOR, styles.backgroundColor.toHexColor())
            .replace(Placeholders.CODE_BACKGROUND, styles.hexCodeBackgroundColor)
            .replace(Placeholders.PRE_BACKGROUND, styles.hexPreBackgroundColor)
            .replace(Placeholders.QUOTE_BACKGROUND, styles.hexQuoteBackgroundColor)
            .replace(Placeholders.LINK_COLOR, styles.hexLinkColor)
            .replace(Placeholders.BORDER_COLOR, styles.hexBorderColor)
            .replace(Placeholders.COLOR_SCHEME, if (appConfig.darkMode) "dark" else "light")
            .replace(Placeholders.FONT_SCALE, "${(appConfig.fontScale * 100).fastRoundToInt()}%")
    }
    var webView by remember { mutableStateOf<WebView?>(null) }
    var wvClient by remember { mutableStateOf<WVClient?>(null) }
    var webViewKey by remember { mutableIntStateOf(0) }
    var loadedTemplate by remember { mutableStateOf(template) }
    val renderProcessGone = remember { mutableStateOf(false) }
    val fallbackPageLoaded = remember { MutableStateFlow(false) }
    val pageLoaded by (wvClient?.pageLoaded
        ?: fallbackPageLoaded).collectAsStateWithLifecycle(false)
    var clickedImageUrl by remember { mutableStateOf<String?>(null) }
    val baseUrl = remember { "https://${WebViewAssetLoader.DEFAULT_DOMAIN}/" }

    key(webViewKey) {
        AndroidView(
            modifier = modifier,
            factory = { context ->
                WebView(context).apply {
                    setBackgroundColor(Color.Transparent.toArgb())
                    setLayerType(View.LAYER_TYPE_HARDWARE, null)
                    clipToOutline = true
                    layoutParams = ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT
                    )
                    webView = this
                    val client = WVClient(context) {
                        // Renderer died (crash or OOM). Returning true keeps the app alive;
                        // recreate the WebView so rendering can continue.
                        renderProcessGone.value = true
                        webView = null
                        wvClient = null
                        webViewKey++
                    }
                    wvClient = client
                    webViewClient = client
                    isVerticalScrollBarEnabled = true
                    isHorizontalScrollBarEnabled = false
                    settings.apply {
                        allowFileAccess = true
                        allowContentAccess = true
                        domStorageEnabled = true
                        javaScriptEnabled = true
                        loadsImagesAutomatically = true
                        builtInZoomControls = true
                        displayZoomControls = false
                        useWideViewPort = true
                        loadWithOverviewMode = false
                    }
                    addJavascriptInterface(
                        object {
                            @Suppress("unused")
                            @JavascriptInterface
                            fun onImageClick(urlStr: String) {
                                clickedImageUrl = urlStr
                            }
                        },
                        "imageInterface"
                    )
                    loadedTemplate = template
                    loadDataWithBaseURL(baseUrl, template, "text/html", "UTF-8", null)
                }
            },
            onReset = { deadWebView ->
                if (renderProcessGone.value) {
                    renderProcessGone.value = false
                    deadWebView.destroy()
                } else {
                    deadWebView.stopLoading()
                    deadWebView.loadUrl("about:blank")
                    deadWebView.clearHistory()
                }
                webView = null
            }
        )
    }

    // Every new WebView loads the template in its factory. Reload only when the template itself
    // changes (theme, font scale, ...). Keying on webViewKey instead of the nullable webView state
    // prevents a spurious second load on first composition: the factory sets webView during apply,
    // so an effect keyed on webView would first run with key null (reading the new view) and then
    // restart with key = view, issuing two consecutive loadDataWithBaseURL calls. That can swallow
    // the second onPageFinished callback, leaving pageLoaded false and the preview blank.
    LaunchedEffect(webViewKey, template) {
        val currentWebView = webView ?: return@LaunchedEffect
        if (loadedTemplate == template) return@LaunchedEffect
        loadedTemplate = template
        currentWebView.loadDataWithBaseURL(baseUrl, template, "text/html", "UTF-8", null)
    }

    LaunchedEffect(pageLoaded, webViewKey) {
        val currentWebView = webView ?: return@LaunchedEffect
        if (!pageLoaded) return@LaunchedEffect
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
                currentWebView.evaluateJavascript(script, null)
            }
    }

    LaunchedEffect(firstVisibleCharPositon, webView) {
        webView?.let {
            val source = MarkdownSource.from(textFieldState.text)
            val script = firstVisibleCharPositon.createScrollToOffsetScript(source)
            it.evaluateJavascript(script, null)
        }
    }

    val activity = LocalActivity.current
    LaunchedEffect(printTrigger.value) {
        if (!printTrigger.value) return@LaunchedEffect
        webView?.let { createWebPrintJob(it, activity) }
        printTrigger.value = false
    }

    clickedImageUrl?.let {
        ImageViewerDialog(
            onDismissRequest = { clickedImageUrl = null },
            imageUrl = it,
        )
    }
}

private class WVClient(
    context: Context,
    private val onRenderProcessGone: () -> Unit
) : WebViewClient() {

    private val _pageLoaded = MutableStateFlow(false)
    val pageLoaded = _pageLoaded.asStateFlow()

    private val assetLoader = WebViewAssetLoader.Builder()
        // composeResources/files is packaged under this namespace in the APK assets.
        // Map /assets/ to it so the HTML template's /assets/... paths keep working
        // without keeping a duplicate copy in androidMain/assets.
        .addPathHandler("/assets/") { path ->
            val assetPath = "$COMPOSE_FILES_ASSET_PREFIX$path"
            try {
                val stream = context.assets.open(assetPath)
                WebResourceResponse(mimeForPath(path), null, stream)
            } catch (_: Exception) {
                // Return an empty 404 so WebView does not fall back to the network.
                WebResourceResponse(null, null, null)
            }
        }
        .addPathHandler(
            "/files/",
            WebViewAssetLoader.InternalStoragePathHandler(context, File(context.filesDir, ""))
        )
        .build()

    private fun mimeForPath(path: String): String = when (path.substringAfterLast('.', "")) {
        "css" -> "text/css"
        "js" -> "application/javascript"
        "woff" -> "font/woff"
        "woff2" -> "font/woff2"
        "ttf" -> "font/ttf"
        "html", "htm" -> "text/html"
        "png" -> "image/png"
        "jpg", "jpeg" -> "image/jpeg"
        "svg" -> "image/svg+xml"
        else -> "application/octet-stream"
    }

    companion object {
        private const val COMPOSE_FILES_ASSET_PREFIX =
            "composeResources/kori.shared.generated.resources/files/"
    }

    private val customTabsIntent = CustomTabsIntent.Builder().setShowTitle(true).build()

    override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
        val url = request.url.toString()
        if (!url.startsWith("https://${WebViewAssetLoader.DEFAULT_DOMAIN}")) {
            customTabsIntent.launchUrl(view.context, request.url)
        }
        return true
    }

    override fun shouldInterceptRequest(
        view: WebView,
        request: WebResourceRequest
    ): WebResourceResponse? {
        return assetLoader.shouldInterceptRequest(request.url)
    }

    override fun onPageStarted(view: WebView, url: String, favicon: Bitmap?) {
        super.onPageStarted(view, url, favicon)
        _pageLoaded.value = false
    }

    override fun onPageFinished(view: WebView, url: String) {
        super.onPageFinished(view, url)
        _pageLoaded.value = true
    }

    override fun onRenderProcessGone(view: WebView, detail: RenderProcessGoneDetail): Boolean {
        // Returning false (the default) makes the system kill the whole app.
        // detail.didCrash() distinguishes a crash from an OOM kill; both need a fresh WebView.
        _pageLoaded.value = false
        onRenderProcessGone()
        return true
    }
}

private fun createWebPrintJob(webView: WebView, activity: Activity?) {
    (activity?.getSystemService(Context.PRINT_SERVICE) as? PrintManager)?.let { printManager ->
        val printAdapter = webView.createPrintDocumentAdapter("markdown_export")
        val builder = PrintAttributes.Builder()
            // 一般为 1 英寸的边距
            .setMinMargins(PrintAttributes.Margins(1000, 1000, 1000, 1000))
            .setColorMode(PrintAttributes.COLOR_MODE_COLOR)
            .setMediaSize(PrintAttributes.MediaSize.ISO_A4)
        printManager.print("Markdown PDF", printAdapter, builder.build())
    }
}