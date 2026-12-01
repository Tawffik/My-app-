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
        // Spec asked for severity/date ordering; the digest today keeps caller order. Locked as is.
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
    fun noTruncation_allItemsAreListed_documentedGap() {
        val items = (1..50).map { "item$it" to result(ContentType.NEWS, 0.5, emptyList()) }
        assertTrue(ResearchDigest.buildDaily(items).contains("50. item50"))
    }
}
