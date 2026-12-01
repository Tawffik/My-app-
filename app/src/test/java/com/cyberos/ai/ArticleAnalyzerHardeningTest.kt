package com.cyberos.ai

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Characterization tests: lock today's behaviour of ArticleAnalyzer. Fixtures are synthetic. */
class ArticleAnalyzerHardeningTest {

    private val analyzer = ArticleAnalyzer()

    @Test
    fun sqlInjectionText_isDetectedAsSqliAndTypeStaysUnknownWithoutTypeWords() {
        val r = analyzer.analyze("Blind sql injection in a login form", "The parameter is concatenated into a query.")
        assertTrue(r.techniques.contains("SQLi"))
        assertEquals(ContentType.UNKNOWN, r.contentType)
    }

    @Test
    fun emptyInput_returnsDefaultsWithoutCrash() {
        val r = analyzer.analyze("", "")
        assertEquals(ContentType.UNKNOWN, r.contentType)
        assertTrue(r.techniques.isEmpty())
        assertTrue(r.topics.isEmpty())
        assertEquals("", r.summary)
        assertEquals(0.5, r.confidence, 1e-9)
    }

    @Test
    fun unicodeAndArabicText_doesNotThrow() {
        val r = analyzer.analyze("ثغرة XSS في تطبيق ويب", "شرح كامل للثغرة مع \uD83D\uDE80 emoji and cross-site scripting")
        assertTrue(r.techniques.contains("XSS"))
        assertTrue(r.summary.isNotEmpty())
    }

    @Test
    fun repeatedKeywords_areDeduplicated() {
        val r = analyzer.analyze("xss xss XSS", "cross-site scripting and xss again")
        assertEquals(1, r.techniques.count { it == "XSS" })
    }

    @Test
    fun keywordMatching_isCaseInsensitive() {
        val r = analyzer.analyze("SSRF And IDOR", "Request Smuggling")
        assertTrue(r.techniques.containsAll(listOf("SSRF", "IDOR", "HTTP Request Smuggling")))
    }

    @Test
    fun veryLongInput_100kChars_completesQuicklyAndCapsTechniques() {
        val body = "ssrf idor xss rce oauth frida ".repeat(3500)
        val t0 = System.nanoTime()
        val r = analyzer.analyze("long", body)
        val ms = (System.nanoTime() - t0) / 1_000_000
        assertTrue("took $ms ms", ms < 1000)
        assertTrue(r.techniques.size <= 6)
        assertTrue(r.confidence <= 0.97)
    }
}
