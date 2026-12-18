package com.cyberos.ai

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ResearchDigestTest {

    private fun result(type: ContentType, conf: Double, tech: List<String>) =
        AnalysisResult(summary = "s", techniques = tech, contentType = type, topics = emptyList(), confidence = conf)

    @Test
    fun noItems_returnsStableEmptyMessage() {
        val a = ResearchDigest.buildDaily(emptyList())
        assertEquals("No research today. Save something from the browser share sheet.", a)
        assertEquals(a, ResearchDigest.buildDaily(emptyList()))
    }

    @Test
    fun items_keepInputOrderAndAreNumbered_noReordering() {
        // Caller order is kept on purpose.
        val out = ResearchDigest.buildDaily(listOf("B first" to result(ContentType.NEWS, 0.5, emptyList()), "A second" to result(ContentType.ADVISORY, 0.9, emptyList())))
        assertTrue(out.indexOf("1. B first") in 0 until out.indexOf("2. A second"))
    }

    @Test
    fun techniquesLine_onlyWhenPresent_andConfidenceIsPercent() {
        val out = ResearchDigest.buildDaily(listOf("t" to result(ContentType.WRITEUP, 0.73, listOf("SSRF", "IDOR")), "u" to result(ContentType.NEWS, 0.5, emptyList())))
        assertTrue(out.contains("confidence: 73%"))
        assertTrue(out.contains("techniques: SSRF, IDOR"))
        assertEquals(1, Regex("techniques:").findAll(out).count())
    }

    @Test
    fun overMax_truncatedWithMoreLine() {
        val items = (1..25).map { "item$it" to result(ContentType.NEWS, 0.5, emptyList()) }
        val out = ResearchDigest.buildDaily(items)
        assertTrue(out.contains("20. item20"))
        assertFalse(out.contains("21. item21"))
        assertTrue(out.contains("...and 5 more"))
    }

    @Test
    fun underMax_unchanged() {
        val items = (1..3).map { "item$it" to result(ContentType.NEWS, 0.5, emptyList()) }
        val out = ResearchDigest.buildDaily(items)
        assertTrue(out.contains("3. item3"))
        assertFalse(out.contains("more"))
        assertEquals(out, ResearchDigest.buildDaily(items, maxItems = 3))
    }

    @Test
    fun customMax_isRespected_andZeroListsNothingButCount() {
        val items = (1..4).map { "item$it" to result(ContentType.NEWS, 0.5, emptyList()) }
        assertTrue(ResearchDigest.buildDaily(items, maxItems = 2).contains("...and 2 more"))
        assertTrue(ResearchDigest.buildDaily(items, maxItems = 0).contains("...and 4 more"))
    }

    @Test
    fun negativeMax_meansNoCap() {
        val items = (1..30).map { "item$it" to result(ContentType.NEWS, 0.5, emptyList()) }
        assertTrue(ResearchDigest.buildDaily(items, maxItems = -1).contains("30. item30"))
    }
}
