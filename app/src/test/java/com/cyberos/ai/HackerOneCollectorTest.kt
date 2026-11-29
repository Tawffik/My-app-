package com.cyberos.ai

import org.json.JSONException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

/** Characterization tests for HackerOneCollector.parseHacktivity. Synthetic JSON only. */
class HackerOneCollectorTest {

    private val c = HackerOneCollector()

    @Test
    fun validJson_mapsAllFields() {
        val json = """{"reports":[{"id":"r1","title":"IDOR in orders","url":"https://example.test/r1","weakness":"IDOR",
            "severity":"High","reward":1500,"program":"acme","excerpt":"ex","published_at":"2026-01-02","tags":"a, b ,,c"}]}"""
        val r = c.parseHacktivity(json).single()
        assertEquals("r1", r.id)
        assertEquals("IDOR in orders", r.title)
        assertEquals("https://example.test/r1", r.url)
        assertEquals(ReportSource.HACKERONE, r.source)
        assertEquals("IDOR", r.vulnerabilityType)
        assertEquals(Severity.HIGH, r.severity)
        assertEquals(1500, r.reward)
        assertEquals("acme", r.programName)
        assertEquals(listOf("a", "b", "c"), r.techniquesUsed)
    }

    @Test
    fun missingOptionalFields_useDefaults() {
        val r = c.parseHacktivity("""{"data":[{}]}""").single()
        assertEquals("h1-0", r.id)
        assertEquals("Untitled report", r.title)
        assertEquals("OTHER", r.vulnerabilityType)
        assertEquals(Severity.NONE, r.severity)
        assertNull(r.reward)
        assertEquals("unknown", r.programName)
        assertTrue(r.techniquesUsed.isEmpty())
    }

    @Test
    fun malformedJson_currentlyThrows_documentedGap() {
        // Today a malformed payload throws JSONException instead of returning an empty list.
        // If the collector is hardened to return emptyList(), change this test in the same commit.
        try {
            c.parseHacktivity("{not json")
            fail("expected JSONException")
        } catch (e: JSONException) {
            // current behaviour
        }
    }

    @Test
    fun unknownSeverity_mapsToNone() {
        val r = c.parseHacktivity("""{"reports":[{"id":"x","severity":"catastrophic"}]}""").single()
        assertEquals(Severity.NONE, r.severity)
    }

    @Test
    fun duplicateReportIds_currentlyKeptTwice_documentedGap() {
        val r = c.parseHacktivity("""{"reports":[{"id":"d","reward":1},{"id":"d","reward":2}]}""")
        assertEquals(2, r.size)
        assertEquals(listOf(2, 1), r.map { it.reward })   // sorted by reward, no dedup
    }

    @Test
    fun highValueAndTrending_filterAndOrder() {
        val reports = c.parseHacktivity("""{"reports":[
            {"id":"a","reward":100,"published_at":"2026-01-01"},
            {"id":"b","reward":900,"published_at":"2026-03-01"},
            {"id":"c","published_at":"2026-02-01"}]}""")
        assertEquals(listOf("b"), c.highValue(reports, 500).map { it.id })
        assertEquals(listOf("b", "c"), c.trending(reports, 2).map { it.id })
    }
}
