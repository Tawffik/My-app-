package com.cyberos.ai

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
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
    fun malformedJson_returnsEmpty() {
        assertTrue(c.parseHacktivity("{not json").isEmpty())
    }

    @Test
    fun emptyString_returnsEmpty() {
        assertTrue(c.parseHacktivity("").isEmpty())
        assertTrue(c.parseHacktivity("[1,2]").isEmpty())   // non-object root
    }

    @Test
    fun badNode_skippedOthersKept() {
        val r = c.parseHacktivity("""{"reports":[{"id":"a"},"oops",7,null,{"id":"b"}]}""")
        assertEquals(setOf("a", "b"), r.map { it.id }.toSet())
    }

    @Test
    fun unknownSeverity_mapsToNone() {
        val r = c.parseHacktivity("""{"reports":[{"id":"x","severity":"catastrophic"}]}""").single()
        assertEquals(Severity.NONE, r.severity)
    }

    @Test
    fun duplicateIds_keptOnce_firstWins() {
        val r = c.parseHacktivity("""{"reports":[{"id":"d","reward":1,"title":"first"},{"id":"d","reward":2,"title":"second"}]}""")
        assertEquals(1, r.size)
        assertEquals("first", r.single().title)
    }

    @Test
    fun differentIds_allKept_generatedIdsDoNotCollide() {
        val r = c.parseHacktivity("""{"reports":[{"id":"x"},{"id":"y"},{},{}]}""")
        assertEquals(4, r.size)
        assertEquals(setOf("x", "y", "h1-2", "h1-3"), r.map { it.id }.toSet())
    }

    @Test
    fun bySeverityThenReward_ordersSeverityFirstThenReward() {
        val r = c.parseHacktivity("""{"reports":[
            {"id":"l","severity":"low","reward":9000},{"id":"c1","severity":"critical","reward":10},
            {"id":"c2","severity":"critical","reward":500},{"id":"n"},{"id":"h","severity":"high","reward":1}]}""")
        assertEquals(listOf("c2", "c1", "h", "l", "n"), c.bySeverityThenReward(r).map { it.id })
        assertEquals("l", r.first().id)   // default sort unchanged: reward desc
    }

    @Test
    fun bySeverityThenReward_emptyAndStable() {
        assertTrue(c.bySeverityThenReward(emptyList()).isEmpty())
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

    @Test
    fun nonArrayReportsKey_returnsEmpty() {
        assertTrue(c.parseHacktivity("""{"reports":"nope"}""").isEmpty())
        assertTrue(c.parseHacktivity("{}").isEmpty())
    }

    @Test
    fun rewardZeroIsKeptAsZero_missingRewardIsNull() {
        val r = c.parseHacktivity("""{"reports":[{"id":"z","reward":0},{"id":"m"}]}""")
        assertEquals(0, r.first { it.id == "z" }.reward)
        assertNull(r.first { it.id == "m" }.reward)
    }
}
