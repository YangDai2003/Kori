package org.yangdai.kori

import android.content.Intent
import android.os.Bundle
import android.webkit.WebView
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.net.toUri
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.koin.compose.viewmodel.koinViewModel
import org.yangdai.kori.presentation.navigation.AppNavHost
import org.yangdai.kori.presentation.screen.LoginOverlayScreen
import org.yangdai.kori.presentation.screen.main.MainViewModel
import org.yangdai.kori.presentation.screen.settings.AppTheme
import org.yangdai.kori.presentation.theme.KoriTheme
import org.yangdai.kori.presentation.util.AppLockManager
import org.yangdai.kori.presentation.util.Constants
import org.yangdai.kori.presentation.util.ExternalUriHandler
import org.yangdai.kori.presentation.util.parseSharedContent

class MainActivity : AppCompatActivity() {
    private lateinit var webView: WebView   // 预热 webview
    private var externalIntentJob: Job? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        window.isNavigationBarContrastEnforced = false
        super.onCreate(savedInstanceState)
        handleExternalIntent(intent)
        webView = WebView(this)
        webView.loadUrl("about:blank")
        setContent {
            val mainViewModel: MainViewModel = koinViewModel<MainViewModel>()
            val stylePaneState by mainViewModel.stylePaneState.collectAsStateWithLifecycle()
            val securityPaneState by mainViewModel.securityPaneState.collectAsStateWithLifecycle()
            val isUnlocked by AppLockManager.isUnlocked.collectAsStateWithLifecycle()

            LaunchedEffect(securityPaneState.isScreenProtected) {
                window.let { window ->
                    if (securityPaneState.isScreenProtected) {
                        window.addFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE)
                    } else {
                        window.clearFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE)
                    }
                }
            }

            LaunchedEffect(securityPaneState.keepScreenOn) {
                window.let { window ->
                    if (securityPaneState.keepScreenOn) {
                        window.addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                    } else {
                        window.clearFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                    }
                }
            }

            val isSystemInDarkTheme = isSystemInDarkTheme()
            val darkMode by remember(isSystemInDarkTheme) {
                derivedStateOf {
                    when (stylePaneState.theme) {
                        AppTheme.SYSTEM -> isSystemInDarkTheme
                        AppTheme.DARK -> true
                        AppTheme.LIGHT -> false
                    }
                }
            }

            KoriTheme(
                darkMode = darkMode,
                color = stylePaneState.color,
                amoledMode = stylePaneState.isAppInAmoledMode,
                fontScale = stylePaneState.fontSize
            ) {
                val showPassScreen by remember {
                    derivedStateOf {
                        (securityPaneState.password.isNotEmpty() && !isUnlocked) ||
                                securityPaneState.isCreatingPass
                    }
                }
                AppNavHost(
                    mainViewModel = mainViewModel,
                    showPassScreen = showPassScreen
                )
                if (showPassScreen) {
                    LoginOverlayScreen(
                        storedPassword = securityPaneState.password,
                        biometricAuthEnabled = securityPaneState.isBiometricEnabled,
                        isCreatingPassword = securityPaneState.isCreatingPass,
                        onCreatingCanceled = {
                            mainViewModel.putPreferenceValue(
                                Constants.Preferences.IS_CREATING_PASSWORD,
                                false
                            )
                        },
                        onPassCreated = {
                            mainViewModel.putPreferenceValue(
                                Constants.Preferences.PASSWORD,
                                it
                            )
                            mainViewModel.putPreferenceValue(
                                Constants.Preferences.IS_CREATING_PASSWORD,
                                false
                            )
                            AppLockManager.unlock()
                        },
                        onAuthenticated = {
                            AppLockManager.unlock()
                        },
                        onAuthenticationNotEnrolled = {
                            mainViewModel.putPreferenceValue(
                                Constants.Preferences.IS_BIOMETRIC_ENABLED,
                                false
                            )
                        }
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleExternalIntent(intent)
    }

    private fun handleExternalIntent(intent: Intent?) {
        if (intent == null) return
        externalIntentJob?.cancel()
        externalIntentJob = lifecycleScope.launch {
            // ContentResolver / file / DocumentFile reads must not run on the main thread.
            val externalUri = withContext(Dispatchers.IO) { intent.toExternalUri() }
            if (externalUri != null) {
                ExternalUriHandler.onNewUri(externalUri)
                setIntent(null)
            }
        }
    }

    private fun Intent.toExternalUri(): String? {
        data?.toString()
            ?.takeIf { it.startsWith(Constants.DEEP_LINK, ignoreCase = true) }
            ?.let { return it }

        extras?.getString("KEY_DESTINATION")?.let { destination ->
            return if (destination.startsWith("note/")) {
                "${Constants.DEEP_LINK}/${destination}"
            } else {
                "${Constants.DEEP_LINK}/note?${destination.removePrefix("note?")}"
            }
        }

        return when (action) {
            Intent.ACTION_SEND, Intent.ACTION_VIEW, Intent.ACTION_EDIT -> {
                val sharedContent = parseSharedContent(this@MainActivity)
                when {
                    sharedContent.uri != null -> Constants.DEEP_LINK.toUri().buildUpon()
                        .appendPath("file")
                        .appendQueryParameter("path", sharedContent.uri.toString())
                        .build()
                        .toString()

                    sharedContent.title.isNotEmpty() || sharedContent.text.isNotEmpty() ->
                        Constants.DEEP_LINK.toUri().buildUpon()
                            .appendPath("note")
                            .appendQueryParameter("noteType", sharedContent.type.ordinal.toString())
                            .appendQueryParameter("title", sharedContent.title)
                            .appendQueryParameter("text", sharedContent.text)
                            .build()
                            .toString()

                    else -> null
                }
            }

            Intent.ACTION_CREATE_NOTE, "com.google.android.gms.actions.CREATE_NOTE" ->
                "${Constants.DEEP_LINK}/note"

            else -> null
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        webView.destroy()
    }
}