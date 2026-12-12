package com.ahmed.vela.browser

import android.graphics.Bitmap
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.util.UUID

enum class TabError { NONE, PAGE, SSL }

/**
 * One browser tab. Observable fields are Compose snapshot state so the
 * UI recomposes exactly where needed (progress bar, counter pill, …)
 * without copying lists on every WebView callback.
 */
class BrowserTab(
    val id: String = UUID.randomUUID().toString(),
    val isPrivate: Boolean = false,
    initialUrl: String = UrlUtils.HOME_URL,
    initialTitle: String = ""
) {
    var url by mutableStateOf(initialUrl)
    var title by mutableStateOf(initialTitle)
    var isLoading by mutableStateOf(false)
    var progress by mutableFloatStateOf(0f)
    var canGoBack by mutableStateOf(false)
    var canGoForward by mutableStateOf(false)
    var blockedCount by mutableIntStateOf(0)
    var error by mutableStateOf(TabError.NONE)
    var favicon by mutableStateOf<Bitmap?>(null)
    var thumbnail by mutableStateOf<Bitmap?>(null)

    /** URL waiting to be loaded when the WebView is first created. */
    var pendingLoad: String? = if (UrlUtils.isHome(initialUrl)) null else initialUrl

    /** True when this tab reached its page from the home dashboard. */
    var cameFromHome: Boolean = false

    /** Page shown before the user pressed Home (for Back from home). */
    var urlBeforeHome: String? = null

    val isHome: Boolean get() = UrlUtils.isHome(url)
    val host: String get() = UrlUtils.hostOf(url)
}
