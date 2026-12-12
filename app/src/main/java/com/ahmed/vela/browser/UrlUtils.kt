package com.ahmed.vela.browser

import java.net.URLEncoder

/** Search engines supported by Vela. */
enum class SearchEngine(val id: String, val displayName: String, val searchUrl: String) {
    GOOGLE("google", "Google", "https://www.google.com/search?q="),
    DUCKDUCKGO("duckduckgo", "DuckDuckGo", "https://duckduckgo.com/?q="),
    BING("bing", "Bing", "https://www.bing.com/search?q=");

    companion object {
        fun fromId(id: String?): SearchEngine =
            entries.firstOrNull { it.id == id } ?: GOOGLE
    }
}

object UrlUtils {

    const val HOME_URL = "vela://home"

    private val SCHEME_REGEX = Regex("^[a-zA-Z][a-zA-Z0-9+.-]*://.*")
    private val DOMAIN_REGEX = Regex(
        "^([a-zA-Z0-9-]+\\.)+[a-zA-Z]{2,}(:[0-9]{1,5})?([/?#].*)?$"
    )
    private val IP_REGEX = Regex(
        "^([0-9]{1,3}\\.){3}[0-9]{1,3}(:[0-9]{1,5})?([/?#].*)?$"
    )
    private val LOCALHOST_REGEX = Regex("^localhost(:[0-9]{1,5})?([/?#].*)?$", RegexOption.IGNORE_CASE)

    /**
     * Turns whatever the user typed into a loadable URL:
     * full URLs pass through, bare domains get https://, everything else
     * becomes a search with the chosen engine.
     */
    fun normalize(input: String, engine: SearchEngine): String {
        val text = input.trim()
        if (text.isEmpty()) return HOME_URL
        if (text == HOME_URL) return HOME_URL
        if (SCHEME_REGEX.matches(text)) return text
        // about:blank and friends
        if (text.startsWith("about:", ignoreCase = true)) return text
        val hasSpace = text.any { it.isWhitespace() }
        if (!hasSpace && (DOMAIN_REGEX.matches(text) || IP_REGEX.matches(text) || LOCALHOST_REGEX.matches(text))) {
            return "https://$text"
        }
        return engine.searchUrl + URLEncoder.encode(text, "UTF-8")
    }

    /** True when [input] looks like a domain rather than a search query. */
    fun looksLikeDomain(input: String): Boolean {
        val text = input.trim()
        if (text.isEmpty() || text.any { it.isWhitespace() }) return false
        return SCHEME_REGEX.matches(text) ||
            DOMAIN_REGEX.matches(text) ||
            IP_REGEX.matches(text) ||
            LOCALHOST_REGEX.matches(text)
    }

    /** Host part of a URL, without "www." — for display and site settings. */
    fun hostOf(url: String?): String {
        if (url.isNullOrBlank() || url == HOME_URL) return ""
        val afterScheme = url.substringAfter("://", url)
        val hostPort = afterScheme.substringBefore('/').substringBefore('?').substringBefore('#')
        val host = hostPort.substringBefore(':').lowercase()
        return host.removePrefix("www.")
    }

    fun isSecure(url: String?): Boolean =
        url?.startsWith("https://", ignoreCase = true) == true

    fun isHome(url: String?): Boolean = url.isNullOrBlank() || url == HOME_URL

    /**
     * Display text for the address pill: the host plus a shortened path,
     * so long URLs stay readable on one line.
     */
    fun displayText(url: String?): String {
        if (isHome(url)) return ""
        val host = hostOf(url)
        if (host.isEmpty()) return url ?: ""
        val afterScheme = (url ?: "").substringAfter("://", url ?: "")
        val path = afterScheme.substringAfter('/', "")
            .substringBefore('?').substringBefore('#')
        return if (path.isBlank() || path == "/") host else "$host/$path"
    }
}
