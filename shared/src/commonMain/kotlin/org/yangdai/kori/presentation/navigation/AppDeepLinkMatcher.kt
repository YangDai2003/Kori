package org.yangdai.kori.presentation.navigation

import androidx.navigation3.runtime.deeplink.DeepLinkMatcher
import androidx.navigation3.runtime.deeplink.DeepLinkRequest
import org.yangdai.kori.presentation.util.parseExternalUri

internal object AppDeepLinkMatcher :
    DeepLinkMatcher<Screen, DeepLinkMatcher.MatchResult<Screen>>() {

    override fun matchRequest(request: DeepLinkRequest): MatchResult<Screen>? {
        val uri = request.uri?.toString() ?: return null
        return parseExternalUri(uri)?.let { MatchResult(it) }
    }
}
