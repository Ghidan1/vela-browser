package com.ahmed.vela

import com.ahmed.vela.browser.SearchEngine
import com.ahmed.vela.browser.UrlUtils
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UrlUtilsTest {

    @Test
    fun bareDomainGetsHttps() {
        assertEquals("https://example.com", UrlUtils.normalize("example.com", SearchEngine.GOOGLE))
        assertEquals("https://www.example.com/path?q=1", UrlUtils.normalize("www.example.com/path?q=1", SearchEngine.GOOGLE))
        assertEquals("https://sub.example.co.uk", UrlUtils.normalize("sub.example.co.uk", SearchEngine.GOOGLE))
    }

    @Test
    fun fullUrlPassesThrough() {
        assertEquals("http://example.com", UrlUtils.normalize("http://example.com", SearchEngine.GOOGLE))
        assertEquals("https://example.com/a b", UrlUtils.normalize("https://example.com/a b", SearchEngine.GOOGLE))
    }

    @Test
    fun searchQueryEncoded() {
        val url = UrlUtils.normalize("أفضل متصفح", SearchEngine.GOOGLE)
        assertTrue(url.startsWith("https://www.google.com/search?q="))
        assertFalse(url.contains(" "))
    }

    @Test
    fun singleWordIsSearch() {
        assertTrue(UrlUtils.normalize("wikipedia", SearchEngine.DUCKDUCKGO)
            .startsWith("https://duckduckgo.com/?q="))
    }

    @Test
    fun engineSelection() {
        assertTrue(UrlUtils.normalize("test query", SearchEngine.BING)
            .startsWith("https://www.bing.com/search?q="))
    }

    @Test
    fun emptyIsHome() {
        assertEquals(UrlUtils.HOME_URL, UrlUtils.normalize("   ", SearchEngine.GOOGLE))
    }

    @Test
    fun ipAndLocalhost() {
        assertEquals("https://192.168.1.1:8080", UrlUtils.normalize("192.168.1.1:8080", SearchEngine.GOOGLE))
        assertEquals("https://localhost:3000", UrlUtils.normalize("localhost:3000", SearchEngine.GOOGLE))
    }

    @Test
    fun hostOfStripsWwwAndPort() {
        assertEquals("example.com", UrlUtils.hostOf("https://www.example.com:443/path"))
        assertEquals("sub.example.com", UrlUtils.hostOf("https://sub.example.com/"))
        assertEquals("", UrlUtils.hostOf(UrlUtils.HOME_URL))
        assertEquals("", UrlUtils.hostOf(null))
    }

    @Test
    fun displayTextShortens() {
        assertEquals("example.com", UrlUtils.displayText("https://www.example.com/"))
        assertEquals("example.com/news", UrlUtils.displayText("https://example.com/news?id=5#top"))
        assertEquals("", UrlUtils.displayText(UrlUtils.HOME_URL))
    }

    @Test
    fun secureDetection() {
        assertTrue(UrlUtils.isSecure("https://example.com"))
        assertFalse(UrlUtils.isSecure("http://example.com"))
        assertFalse(UrlUtils.isSecure(null))
    }

    @Test
    fun looksLikeDomain() {
        assertTrue(UrlUtils.looksLikeDomain("example.com"))
        assertTrue(UrlUtils.looksLikeDomain("https://example.com"))
        assertFalse(UrlUtils.looksLikeDomain("hello world"))
        assertFalse(UrlUtils.looksLikeDomain("wikipedia"))
    }
}
