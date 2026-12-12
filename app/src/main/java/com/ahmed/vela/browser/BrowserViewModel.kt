package com.ahmed.vela.browser

import android.annotation.SuppressLint
import android.app.Activity
import android.app.Application
import android.app.DownloadManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.net.Uri
import android.net.http.SslError
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.os.Message
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.DownloadListener
import android.webkit.SslErrorHandler
import android.webkit.URLUtil
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebStorage
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.getSystemService
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.webkit.WebSettingsCompat
import androidx.webkit.WebViewFeature
import com.ahmed.vela.data.Bookmark
import com.ahmed.vela.data.HistoryEntry
import com.ahmed.vela.data.SavedTab
import com.ahmed.vela.data.SettingsStore
import com.ahmed.vela.data.VelaSettings
import com.ahmed.vela.data.VelaStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayInputStream
import java.io.File
import java.io.FileOutputStream
import java.lang.ref.WeakReference
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger

enum class UiEvent {
    DOWNLOAD_STARTED, DATA_CLEARED, UPDATE_DONE, UPDATE_FAILED, HISTORY_CLEARED
}

class BrowserViewModel(application: Application) : AndroidViewModel(application) {

    private val appContext: Context = application.applicationContext
    val settingsStore = SettingsStore(appContext)
    private val store = VelaStore(appContext)
    private val statePrefs = appContext.getSharedPreferences("vela_state", Context.MODE_PRIVATE)

    val settings: StateFlow<VelaSettings> = settingsStore.settings

    val adBlocker = AdBlocker()
    var blocklistSize by mutableStateOf(0)
        private set
    var blocklistUpdating by mutableStateOf(false)
        private set

    val tabs = mutableStateListOf<BrowserTab>()
    var activeTabId by mutableStateOf<String?>(null)
        private set

    val activeTab: BrowserTab?
        get() = tabs.firstOrNull { it.id == activeTabId } ?: tabs.firstOrNull()

    private val webViews = ConcurrentHashMap<String, WebView>()
    private var activityRef: WeakReference<Activity>? = null

    private val _events = MutableSharedFlow<UiEvent>(extraBufferCapacity = 8)
    val events: SharedFlow<UiEvent> = _events.asSharedFlow()

    /** Long-pressed link waiting for the UI sheet. */
    var longPressedLink by mutableStateOf<String?>(null)

    // Find in page
    var findActive by mutableStateOf(false)
        private set
    var findQuery by mutableStateOf("")
    var findActiveMatch by mutableStateOf(0)
        private set
    var findTotalMatches by mutableStateOf(0)
        private set

    private val _bookmarks = MutableStateFlow<List<Bookmark>>(emptyList())
    val bookmarks: StateFlow<List<Bookmark>> = _bookmarks.asStateFlow()
    private val _history = MutableStateFlow<List<HistoryEntry>>(emptyList())
    val history: StateFlow<List<HistoryEntry>> = _history.asStateFlow()
    var activeBookmarked by mutableStateOf(false)
        private set

    // Blocked-counter batching (callbacks arrive on background threads)
    private val pendingBlocked = ConcurrentHashMap<String, AtomicInteger>()
    private val pendingTotal = AtomicInteger(0)
    private val mainHandler = Handler(Looper.getMainLooper())
    private var flushScheduled = false

    init {
        restoreTabs()
        loadBlocklist()
        refreshBookmarks()
        refreshHistory()
        maybeAutoUpdateBlocklist()
    }

    fun attachActivity(activity: Activity) {
        activityRef = WeakReference(activity)
    }

    // ------------------------------------------------------------------
    // Tabs
    // ------------------------------------------------------------------

    private fun restoreTabs() {
        val saved = runCatching { store.savedTabs() }.getOrDefault(emptyList())
        if (saved.isEmpty()) {
            val tab = BrowserTab()
            tabs.add(tab)
            activeTabId = tab.id
        } else {
            saved.forEach { s ->
                tabs.add(BrowserTab(id = s.id, initialUrl = s.url, initialTitle = s.title))
            }
            val savedActive = statePrefs.getString(KEY_ACTIVE_TAB, null)
            activeTabId = tabs.firstOrNull { it.id == savedActive }?.id ?: tabs.first().id
        }
        loadThumbnailsFromDisk()
        updateBookmarkedState()
    }

    fun newTab(isPrivate: Boolean = false, url: String? = null, select: Boolean = true): BrowserTab {
        val tab = BrowserTab(
            isPrivate = isPrivate,
            initialUrl = url ?: UrlUtils.HOME_URL
        )
        tabs.add(tab)
        if (select) selectTab(tab.id)
        persistTabs()
        return tab
    }

    fun selectTab(id: String) {
        val previous = activeTab
        if (previous != null && previous.id != id) captureThumbnail(previous)
        activeTabId = id
        statePrefs.edit().putString(KEY_ACTIVE_TAB, id).apply()
        updateBookmarkedState()
        closeFind()
    }

    fun closeTab(id: String) {
        val index = tabs.indexOfFirst { it.id == id }
        if (index < 0) return
        val tab = tabs[index]
        destroyWebView(tab)
        tabs.removeAt(index)
        pendingBlocked.remove(id)
        deleteThumbnailFile(id)
        if (tabs.isEmpty()) {
            val fresh = BrowserTab()
            tabs.add(fresh)
            activeTabId = fresh.id
        } else if (activeTabId == id) {
            val next = tabs.getOrElse(index) { tabs.last() }
            activeTabId = next.id
            statePrefs.edit().putString(KEY_ACTIVE_TAB, next.id).apply()
        }
        persistTabs()
        updateBookmarkedState()
    }

    private fun persistTabs() {
        val normal = tabs.filter { !it.isPrivate }
        val saved = normal.mapIndexed { i, tab ->
            SavedTab(id = tab.id, url = tab.url, title = tab.title, position = i)
        }
        viewModelScope.launch(Dispatchers.IO) {
            runCatching { store.saveTabs(saved) }
        }
    }

    // ------------------------------------------------------------------
    // Navigation
    // ------------------------------------------------------------------

    fun navigateActive(input: String) {
        val tab = activeTab ?: return
        val url = UrlUtils.normalize(input, settings.value.searchEngine)
        loadInTab(tab, url)
    }

    fun loadInTab(tab: BrowserTab, url: String) {
        if (UrlUtils.isHome(url)) {
            goHome(tab)
            return
        }
        if (tab.isHome) tab.cameFromHome = true
        tab.error = TabError.NONE
        tab.url = url
        tab.pendingLoad = url
        val webView = webViews[tab.id]
        if (webView != null) {
            tab.pendingLoad = null
            webView.loadUrl(url, mapOf("DNT" to "1"))
        }
        // If no WebView yet, the UI creates one (tab no longer home)
        // and obtainWebView() loads pendingLoad.
        persistTabs()
    }

    fun openUrl(url: String, isPrivate: Boolean = false) {
        val tab = newTab(isPrivate = isPrivate, url = url)
        tab.pendingLoad = url
    }

    fun goHome(tabArg: BrowserTab? = null) {
        val tab = tabArg ?: activeTab ?: return
        if (!tab.isHome) tab.urlBeforeHome = tab.url
        webViews[tab.id]?.stopLoading()
        tab.isLoading = false
        tab.progress = 0f
        tab.error = TabError.NONE
        tab.url = UrlUtils.HOME_URL
        tab.title = ""
        tab.blockedCount = 0
        persistTabs()
        updateBookmarkedState()
    }

    /** Returns true when the back press was consumed inside the browser. */
    fun handleBack(): Boolean {
        val tab = activeTab ?: return false
        if (findActive) {
            closeFind()
            return true
        }
        val webView = webViews[tab.id]
        if (tab.isHome) {
            val before = tab.urlBeforeHome
            if (before != null && webView != null) {
                tab.urlBeforeHome = null
                tab.url = webView.url ?: before
                updateNavState(tab)
                return true
            }
            return false
        }
        if (webView != null && webView.canGoBack()) {
            webView.goBack()
            return true
        }
        if (tab.cameFromHome) {
            tab.cameFromHome = false
            goHome(tab)
            return true
        }
        return false
    }

    fun goBack() {
        val tab = activeTab ?: return
        val webView = webViews[tab.id]
        if (tab.isHome) {
            handleBack()
        } else if (webView != null && webView.canGoBack()) {
            webView.goBack()
        } else if (tab.cameFromHome) {
            tab.cameFromHome = false
            goHome(tab)
        }
    }

    fun goForward() {
        val tab = activeTab ?: return
        webViews[tab.id]?.takeIf { it.canGoForward() }?.goForward()
    }

    fun reloadOrStop() {
        val tab = activeTab ?: return
        val webView = webViews[tab.id] ?: return
        if (tab.isLoading) {
            webView.stopLoading()
            tab.isLoading = false
        } else {
            tab.error = TabError.NONE
            webView.reload()
        }
    }

    fun retryAfterError() {
        val tab = activeTab ?: return
        tab.error = TabError.NONE
        val webView = webViews[tab.id]
        if (webView != null) webView.reload() else tab.pendingLoad?.let { loadInTab(tab, it) }
    }

    private fun updateNavState(tab: BrowserTab) {
        val webView = webViews[tab.id] ?: return
        tab.canGoBack = webView.canGoBack() || tab.cameFromHome || tab.urlBeforeHome != null
        tab.canGoForward = webView.canGoForward()
    }

    // ------------------------------------------------------------------
    // WebView creation & clients
    // ------------------------------------------------------------------

    @SuppressLint("SetJavaScriptEnabled")
    fun obtainWebView(tab: BrowserTab): WebView {
        webViews[tab.id]?.let { existing ->
            (existing.parent as? ViewGroup)?.removeView(existing)
            return existing
        }
        val context = activityRef?.get() ?: appContext
        val webView = WebView(context)
        webViews[tab.id] = webView

        webView.layoutParams = ViewGroup.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.MATCH_PARENT
        )
        with(webView.settings) {
            javaScriptEnabled = true
            domStorageEnabled = true
            databaseEnabled = true
            loadWithOverviewMode = true
            useWideViewPort = true
            builtInZoomControls = true
            displayZoomControls = false
            setSupportZoom(true)
            setSupportMultipleWindows(true)
            javaScriptCanOpenWindowsAutomatically = false
            mediaPlaybackRequiresUserGesture = true
            mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
            cacheMode = if (tab.isPrivate) WebSettings.LOAD_NO_CACHE else WebSettings.LOAD_DEFAULT
            if (android.os.Build.VERSION.SDK_INT >= 26) {
                safeBrowsingEnabled = true
            }
        }
        applySettingsToWebView(webView)
        CookieManager.getInstance().setAcceptCookie(true)
        CookieManager.getInstance().setAcceptThirdPartyCookies(
            webView, settings.value.thirdPartyCookies
        )

        webView.webViewClient = VelaWebViewClient(tab.id)
        webView.webChromeClient = VelaChromeClient(tab.id)
        webView.setDownloadListener(VelaDownloadListener(tab.id))
        webView.setOnLongClickListener {
            val hit = webView.hitTestResult
            val extra = hit.extra
            if ((hit.type == WebView.HitTestResult.SRC_ANCHOR_TYPE ||
                    hit.type == WebView.HitTestResult.SRC_IMAGE_ANCHOR_TYPE) &&
                !extra.isNullOrBlank()
            ) {
                longPressedLink = extra
                true
            } else {
                false
            }
        }
        webView.setFindListener { activeMatch, totalMatches, _ ->
            findActiveMatch = if (totalMatches == 0) 0 else activeMatch + 1
            findTotalMatches = totalMatches
        }

        val pending = tab.pendingLoad
        if (pending != null) {
            tab.pendingLoad = null
            webView.loadUrl(pending, mapOf("DNT" to "1"))
        }
        return webView
    }

    private fun destroyWebView(tab: BrowserTab) {
        val webView = webViews.remove(tab.id) ?: return
        (webView.parent as? ViewGroup)?.removeView(webView)
        webView.stopLoading()
        webView.webChromeClient = null
        webView.setDownloadListener(null)
        if (tab.isPrivate) {
            webView.clearCache(true)
            webView.clearHistory()
            webView.clearFormData()
        }
        webView.removeAllViews()
        webView.destroy()
    }

    private fun applySettingsToWebView(webView: WebView) {
        val s = settings.value
        // Desktop mode
        val currentUa = webView.settings.userAgentString ?: ""
        val isDesktopUa = currentUa.contains("X11; Linux")
        if (s.desktopMode && !isDesktopUa) {
            webView.settings.userAgentString = DESKTOP_UA
        } else if (!s.desktopMode && isDesktopUa) {
            webView.settings.userAgentString = null // back to default
        }
        // Force-dark pages
        if (WebViewFeature.isFeatureSupported(WebViewFeature.ALGORITHMIC_DARKENING)) {
            WebSettingsCompat.setAlgorithmicDarkeningAllowed(webView.settings, s.darkPages)
        }
        CookieManager.getInstance().setAcceptThirdPartyCookies(webView, s.thirdPartyCookies)
    }

    /** Applies a settings change to every live WebView; reloads active if needed. */
    fun applySettingsToAll(reloadActive: Boolean = false) {
        webViews.values.forEach { applySettingsToWebView(it) }
        if (reloadActive) {
            activeTab?.let { tab ->
                if (!tab.isHome) webViews[tab.id]?.reload()
            }
        }
    }

    private inner class VelaWebViewClient(private val tabId: String) : WebViewClient() {

        private fun tab(): BrowserTab? = tabs.firstOrNull { it.id == tabId }

        override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
            val url = request.url.toString()
            val scheme = request.url.scheme?.lowercase() ?: return false
            return when (scheme) {
                "http", "https", "about", "data", "blob" -> false
                else -> {
                    openExternal(url)
                    true
                }
            }
        }

        override fun shouldInterceptRequest(
            view: WebView,
            request: WebResourceRequest
        ): WebResourceResponse? {
            if (request.isForMainFrame) return null
            val s = settings.value
            if (!s.adBlockEnabled) return null
            val tab = tab() ?: return null
            val pageHost = UrlUtils.hostOf(tab.url)
            if (pageHost.isNotEmpty() && settingsStore.isSiteAllowed(pageHost)) return null
            val host = request.url.host ?: return null
            if (!adBlocker.isBlocked(host)) return null
            onBlocked(tabId)
            return WebResourceResponse(
                "text/plain", "utf-8", 204, "No Content",
                mapOf("Cache-Control" to "no-store"),
                ByteArrayInputStream(ByteArray(0))
            )
        }

        override fun onPageStarted(view: WebView, url: String?, favicon: Bitmap?) {
            val tab = tab() ?: return
            if (url != null && !UrlUtils.isHome(url)) {
                val previousHost = tab.host
                tab.url = url
                if (UrlUtils.hostOf(url) != previousHost) tab.favicon = null
            }
            tab.isLoading = true
            tab.progress = 0f
            tab.error = TabError.NONE
            tab.blockedCount = 0
            pendingBlocked[tabId]?.set(0)
            updateNavState(tab)
        }

        override fun onPageFinished(view: WebView, url: String?) {
            val tab = tab() ?: return
            if (url != null && !UrlUtils.isHome(url)) tab.url = url
            tab.isLoading = false
            tab.progress = 1f
            view.title?.takeIf { it.isNotBlank() }?.let { tab.title = it }
            updateNavState(tab)
            if (tab.id == activeTabId) updateBookmarkedState()
            persistTabs()
            mainHandler.postDelayed({ captureThumbnail(tab) }, 350)
        }

        override fun doUpdateVisitedHistory(view: WebView, url: String?, isReload: Boolean) {
            val tab = tab() ?: return
            if (url != null && !UrlUtils.isHome(url)) {
                tab.url = url
                updateNavState(tab)
                if (!tab.isPrivate && (url.startsWith("http://") || url.startsWith("https://"))) {
                    val title = view.title?.takeIf { it.isNotBlank() } ?: tab.title
                    viewModelScope.launch(Dispatchers.IO) {
                        runCatching { store.addHistory(url, title) }
                        refreshHistory()
                    }
                }
                persistTabs()
            }
        }

        override fun onReceivedError(
            view: WebView,
            request: WebResourceRequest,
            error: WebResourceError
        ) {
            if (!request.isForMainFrame) return
            val tab = tab() ?: return
            // Ignore errors for a URL we already navigated away from.
            if (request.url.toString() != tab.url && tab.isLoading.not()) return
            tab.isLoading = false
            tab.error = TabError.PAGE
        }

        override fun onReceivedSslError(view: WebView, handler: SslErrorHandler, error: SslError) {
            // Never auto-accept: cancel and show a clear Arabic warning.
            handler.cancel()
            val tab = tab() ?: return
            tab.isLoading = false
            tab.error = TabError.SSL
        }
    }

    private inner class VelaChromeClient(private val tabId: String) : WebChromeClient() {

        private fun tab(): BrowserTab? = tabs.firstOrNull { it.id == tabId }

        override fun onProgressChanged(view: WebView, newProgress: Int) {
            val tab = tab() ?: return
            tab.progress = newProgress / 100f
            tab.isLoading = newProgress < 100
        }

        override fun onReceivedTitle(view: WebView, title: String?) {
            val tab = tab() ?: return
            if (!title.isNullOrBlank()) {
                tab.title = title
                persistTabs()
            }
        }

        override fun onReceivedIcon(view: WebView, icon: Bitmap?) {
            val tab = tab() ?: return
            if (icon != null) {
                tab.favicon = icon
                val host = tab.host
                if (host.isNotEmpty() && !tab.isPrivate) {
                    viewModelScope.launch(Dispatchers.IO) { saveFavicon(host, icon) }
                }
            }
        }

        override fun onCreateWindow(
            view: WebView,
            isDialog: Boolean,
            isUserGesture: Boolean,
            resultMsg: Message?
        ): Boolean {
            if (!isUserGesture) {
                // Pop-up ad: block and count it.
                onBlocked(tabId)
                return false
            }
            val parent = tab()
            val newTab = newTab(isPrivate = parent?.isPrivate ?: false, select = true)
            val newWebView = obtainWebView(newTab)
            val transport = resultMsg?.obj as? WebView.WebViewTransport ?: return false
            transport.webView = newWebView
            resultMsg.sendToTarget()
            return true
        }

        override fun onCloseWindow(window: WebView) {
            val tab = tabs.firstOrNull { webViews[it.id] === window } ?: return
            closeTab(tab.id)
        }
    }

    private inner class VelaDownloadListener(private val tabId: String) : DownloadListener {
        override fun onDownloadStart(
            url: String?,
            userAgent: String?,
            contentDisposition: String?,
            mimeType: String?,
            contentLength: Long
        ) {
            if (url.isNullOrBlank()) return
            runCatching {
                val fileName = URLUtil.guessFileName(url, contentDisposition, mimeType)
                val request = DownloadManager.Request(Uri.parse(url)).apply {
                    setMimeType(mimeType)
                    addRequestHeader("User-Agent", userAgent)
                    CookieManager.getInstance().getCookie(url)?.let {
                        addRequestHeader("Cookie", it)
                    }
                    setTitle(fileName)
                    setDescription(url)
                    setNotificationVisibility(
                        DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED
                    )
                    runCatching {
                        setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, fileName)
                    }
                }
                val manager = appContext.getSystemService<DownloadManager>()
                manager?.enqueue(request)
                _events.tryEmit(UiEvent.DOWNLOAD_STARTED)
            }
        }
    }

    private fun openExternal(url: String) {
        runCatching {
            val intent = if (url.startsWith("intent:", ignoreCase = true)) {
                Intent.parseUri(url, Intent.URI_INTENT_SCHEME)
            } else {
                Intent(Intent.ACTION_VIEW, Uri.parse(url))
            }
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            // Never let a page launch our own activity via intent:// tricks.
            if (intent.component?.packageName == appContext.packageName) return
            appContext.startActivity(intent)
        }
    }

    // ------------------------------------------------------------------
    // Blocked counters
    // ------------------------------------------------------------------

    private fun onBlocked(tabId: String) {
        pendingBlocked.getOrPut(tabId) { AtomicInteger(0) }.incrementAndGet()
        pendingTotal.incrementAndGet()
        synchronized(this) {
            if (!flushScheduled) {
                flushScheduled = true
                mainHandler.postDelayed({ flushBlocked() }, 300)
            }
        }
    }

    private fun flushBlocked() {
        synchronized(this) { flushScheduled = false }
        for ((tabId, counter) in pendingBlocked) {
            val count = counter.getAndSet(0)
            if (count > 0) {
                tabs.firstOrNull { it.id == tabId }?.let { it.blockedCount += count }
            }
        }
        val total = pendingTotal.getAndSet(0)
        if (total > 0) settingsStore.addBlocked(total)
    }

    // ------------------------------------------------------------------
    // Blocklist loading & updating
    // ------------------------------------------------------------------

    private fun loadBlocklist() {
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                val bundled = appContext.assets.open("blocklist.txt")
                    .bufferedReader().readLines()
                adBlocker.load(bundled)
                val updated = updatedBlocklistFile()
                if (updated.exists()) {
                    adBlocker.merge(updated.readLines())
                }
            }
            withContext(Dispatchers.Main) { blocklistSize = adBlocker.size }
        }
    }

    private fun updatedBlocklistFile(): File = File(appContext.filesDir, "blocklist_updated.txt")

    private fun maybeAutoUpdateBlocklist() {
        val s = settings.value
        if (!s.autoUpdateBlocklist) return
        val weekMs = 7L * 24 * 60 * 60 * 1000
        if (System.currentTimeMillis() - s.blocklistUpdatedAt > weekMs) {
            updateBlocklist(silent = true)
        }
    }

    /**
     * Downloads EasyList + EasyPrivacy, extracts plain domain rules and
     * merges them over the bundled list. Manual button in settings and
     * a weekly silent auto-update share this path.
     */
    fun updateBlocklist(silent: Boolean = false) {
        if (blocklistUpdating) return
        blocklistUpdating = true
        viewModelScope.launch(Dispatchers.IO) {
            val ok = runCatching {
                val domains = HashSet<String>()
                for (url in EASYLIST_URLS) {
                    val text = downloadText(url)
                    domains.addAll(AdBlocker.extractDomainsFromFilterList(text))
                }
                check(domains.size > 1000) { "suspiciously small list" }
                updatedBlocklistFile().writeText(domains.sorted().joinToString("\n"))
                val bundled = appContext.assets.open("blocklist.txt")
                    .bufferedReader().readLines()
                adBlocker.load(bundled)
                adBlocker.merge(domains)
            }.isSuccess
            withContext(Dispatchers.Main) {
                blocklistUpdating = false
                blocklistSize = adBlocker.size
                if (ok) {
                    settingsStore.setBlocklistUpdatedAt(System.currentTimeMillis())
                    if (!silent) _events.tryEmit(UiEvent.UPDATE_DONE)
                } else if (!silent) {
                    _events.tryEmit(UiEvent.UPDATE_FAILED)
                }
            }
        }
    }

    private fun downloadText(url: String): String {
        val connection = URL(url).openConnection() as HttpURLConnection
        connection.connectTimeout = 15_000
        connection.readTimeout = 30_000
        connection.setRequestProperty("User-Agent", "Vela/1.0 (Android)")
        try {
            check(connection.responseCode in 200..299) { "HTTP ${connection.responseCode}" }
            return connection.inputStream.bufferedReader().readText()
        } finally {
            connection.disconnect()
        }
    }

    // ------------------------------------------------------------------
    // Bookmarks & history
    // ------------------------------------------------------------------

    fun refreshBookmarks() {
        viewModelScope.launch(Dispatchers.IO) {
            _bookmarks.value = runCatching { store.bookmarks() }.getOrDefault(emptyList())
        }
    }

    fun refreshHistory() {
        viewModelScope.launch(Dispatchers.IO) {
            _history.value = runCatching { store.history() }.getOrDefault(emptyList())
        }
    }

    private fun updateBookmarkedState() {
        val tab = activeTab
        if (tab == null || tab.isHome) {
            activeBookmarked = false
            return
        }
        val url = tab.url
        viewModelScope.launch(Dispatchers.IO) {
            val marked = runCatching { store.isBookmarked(url) }.getOrDefault(false)
            withContext(Dispatchers.Main) {
                if (activeTab?.url == url) activeBookmarked = marked
            }
        }
    }

    fun toggleBookmark() {
        val tab = activeTab ?: return
        if (tab.isHome) return
        val url = tab.url
        val title = tab.title.ifBlank { tab.host }
        viewModelScope.launch(Dispatchers.IO) {
            if (store.isBookmarked(url)) store.removeBookmark(url)
            else store.addBookmark(url, title)
            refreshBookmarks()
            withContext(Dispatchers.Main) { updateBookmarkedState() }
        }
    }

    fun removeBookmark(url: String) {
        viewModelScope.launch(Dispatchers.IO) {
            runCatching { store.removeBookmark(url) }
            refreshBookmarks()
            withContext(Dispatchers.Main) { updateBookmarkedState() }
        }
    }

    fun deleteHistoryEntry(id: Long) {
        viewModelScope.launch(Dispatchers.IO) {
            runCatching { store.deleteHistory(id) }
            refreshHistory()
        }
    }

    fun clearHistory() {
        viewModelScope.launch(Dispatchers.IO) {
            runCatching { store.clearHistory() }
            refreshHistory()
            _events.tryEmit(UiEvent.HISTORY_CLEARED)
        }
    }

    fun clearBrowsingData() {
        viewModelScope.launch(Dispatchers.IO) {
            runCatching { store.clearHistory() }
            refreshHistory()
        }
        CookieManager.getInstance().removeAllCookies(null)
        CookieManager.getInstance().flush()
        WebStorage.getInstance().deleteAllData()
        webViews.values.forEach { webView ->
            webView.clearCache(true)
            webView.clearHistory()
            webView.clearFormData()
        }
        _events.tryEmit(UiEvent.DATA_CLEARED)
    }

    // ------------------------------------------------------------------
    // Find in page
    // ------------------------------------------------------------------

    fun openFind() {
        findActive = true
    }

    fun closeFind() {
        if (!findActive) return
        findActive = false
        findQuery = ""
        findActiveMatch = 0
        findTotalMatches = 0
        activeTab?.let { webViews[it.id]?.clearMatches() }
    }

    fun updateFindQuery(query: String) {
        findQuery = query
        val webView = activeTab?.let { webViews[it.id] } ?: return
        if (query.isBlank()) {
            webView.clearMatches()
            findActiveMatch = 0
            findTotalMatches = 0
        } else {
            webView.findAllAsync(query)
        }
    }

    fun findNext(forward: Boolean) {
        activeTab?.let { webViews[it.id]?.findNext(forward) }
    }

    // ------------------------------------------------------------------
    // Thumbnails & favicons
    // ------------------------------------------------------------------

    fun captureThumbnail(tab: BrowserTab) {
        if (tab.isHome) return
        val webView = webViews[tab.id] ?: return
        if (webView.width <= 0 || webView.height <= 0) return
        runCatching {
            val targetWidth = 360
            val scale = targetWidth.toFloat() / webView.width
            val targetHeight = (webView.height * scale).toInt().coerceIn(1, 640)
            val bitmap = Bitmap.createBitmap(targetWidth, targetHeight, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap)
            canvas.scale(scale, scale)
            webView.draw(canvas)
            tab.thumbnail = bitmap
            if (!tab.isPrivate) {
                viewModelScope.launch(Dispatchers.IO) {
                    runCatching {
                        val file = thumbnailFile(tab.id)
                        file.parentFile?.mkdirs()
                        FileOutputStream(file).use {
                            bitmap.compress(Bitmap.CompressFormat.PNG, 80, it)
                        }
                    }
                }
            }
        }
    }

    private fun thumbnailFile(tabId: String): File =
        File(File(appContext.cacheDir, "thumbs"), "$tabId.png")

    private fun deleteThumbnailFile(tabId: String) {
        viewModelScope.launch(Dispatchers.IO) {
            runCatching { thumbnailFile(tabId).delete() }
        }
    }

    private fun loadThumbnailsFromDisk() {
        viewModelScope.launch(Dispatchers.IO) {
            for (tab in tabs) {
                val file = thumbnailFile(tab.id)
                if (file.exists()) {
                    val bitmap = runCatching {
                        android.graphics.BitmapFactory.decodeFile(file.absolutePath)
                    }.getOrNull()
                    if (bitmap != null) {
                        withContext(Dispatchers.Main) { tab.thumbnail = bitmap }
                    }
                }
            }
        }
    }

    private fun faviconFile(host: String): File =
        File(File(appContext.cacheDir, "favicons"), host.replace('/', '_') + ".png")

    private fun saveFavicon(host: String, icon: Bitmap) {
        runCatching {
            val file = faviconFile(host)
            file.parentFile?.mkdirs()
            FileOutputStream(file).use { icon.compress(Bitmap.CompressFormat.PNG, 90, it) }
        }
    }

    /** Cached favicon bitmap for a host (home favorites), or null. */
    fun cachedFavicon(host: String): Bitmap? {
        if (host.isBlank()) return null
        val file = faviconFile(host)
        if (!file.exists()) return null
        return runCatching {
            android.graphics.BitmapFactory.decodeFile(file.absolutePath)
        }.getOrNull()
    }

    override fun onCleared() {
        mainHandler.removeCallbacksAndMessages(null)
        tabs.forEach { destroyWebView(it) }
        super.onCleared()
    }

    companion object {
        private const val KEY_ACTIVE_TAB = "active_tab_id"
        private const val DESKTOP_UA =
            "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) " +
                "Chrome/131.0.0.0 Safari/537.36"
        private val EASYLIST_URLS = listOf(
            "https://easylist.to/easylist/easylist.txt",
            "https://easylist.to/easylist/easyprivacy.txt"
        )
    }
}
