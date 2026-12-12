package com.ahmed.vela

import com.ahmed.vela.browser.AdBlocker
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AdBlockerTest {

    private fun blockerWith(vararg domains: String): AdBlocker {
        val b = AdBlocker()
        b.load(domains.toList())
        return b
    }

    @Test
    fun exactDomainBlocked() {
        val b = blockerWith("doubleclick.net")
        assertTrue(b.isBlocked("doubleclick.net"))
    }

    @Test
    fun subdomainBlockedByParent() {
        val b = blockerWith("doubleclick.net")
        assertTrue(b.isBlocked("ads.doubleclick.net"))
        assertTrue(b.isBlocked("a.b.c.doubleclick.net"))
    }

    @Test
    fun unrelatedDomainAllowed() {
        val b = blockerWith("doubleclick.net")
        assertFalse(b.isBlocked("example.com"))
        assertFalse(b.isBlocked("notdoubleclick.net"))
        assertFalse(b.isBlocked("doubleclick.net.evil.com"))
    }

    @Test
    fun caseInsensitive() {
        val b = blockerWith("DoubleClick.NET")
        assertTrue(b.isBlocked("ADS.DOUBLECLICK.NET"))
    }

    @Test
    fun emptyAndNullAllowed() {
        val b = blockerWith("doubleclick.net")
        assertFalse(b.isBlocked(null))
        assertFalse(b.isBlocked(""))
        assertFalse(b.isBlocked("localhost"))
    }

    @Test
    fun commentsAndJunkIgnored() {
        val b = AdBlocker()
        b.load(listOf("# comment", "! comment", "", "  ", "not a domain", "*.ads.example.com", "www.tracker.com"))
        assertEquals(2, b.size)
        assertTrue(b.isBlocked("ads.example.com"))
        assertTrue(b.isBlocked("tracker.com"))
    }

    @Test
    fun mergeAddsDomains() {
        val b = blockerWith("a.com")
        b.merge(listOf("b.com"))
        assertTrue(b.isBlocked("a.com"))
        assertTrue(b.isBlocked("x.b.com"))
        assertEquals(2, b.size)
    }

    @Test
    fun sanitizeRejectsJunk() {
        assertNull(AdBlocker.sanitize(""))
        assertNull(AdBlocker.sanitize("# hi"))
        assertNull(AdBlocker.sanitize("no spaces allowed.com"))
        assertNull(AdBlocker.sanitize("localhost"))
        assertEquals("example.com", AdBlocker.sanitize("  EXAMPLE.com. "))
        assertEquals("ads.example.com", AdBlocker.sanitize("*.ads.example.com"))
    }

    @Test
    fun extractFromEasyList() {
        val text = """
            ! EasyList sample
            [Adblock Plus 2.0]
            ||doubleclick.net^
            ||ads.example.com^${'$'}third-party
            ||tracker.io/banner/*
            @@||allowed.example.com^
            example.com##.ad-banner
            ||*.wildcard.com^
            |https://specific.example.com/ads.js
        """.trimIndent()
        val domains = AdBlocker.extractDomainsFromFilterList(text)
        assertEquals(listOf("doubleclick.net", "ads.example.com", "tracker.io"), domains)
    }
}
