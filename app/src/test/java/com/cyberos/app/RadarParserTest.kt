package com.cyberos.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RadarParserTest {
    private val sample = """
    {"schema_version":1,"generated_at":"2026-12-02T00:40:35+02:00","last_run":"2026-12-02 00:40 Cairo",
     "health":{"sources":51,"failed":1,"failed_ids":["x"]},
     "queue":[{"id":"Q1","layer":"A","title":"T","platform":"bugcrowd","source_url":"https://e.x","repo_urls":["https://github.com/a/b"],"fit":"f","safe_harbour":"s","payout":"p","dup_check":"d","score":7.5}],
     "queue_b":[{"id":"QB1","entity":"GHSA-x","cls":"c","score":5.9,"payout":"p","dup":"d","url":"https://u","why":"w"}],
     "silent_fix":[{"repo":"r","tag":"v1","date":"2026-09-06","hints":"h","url":"https://u"}],
     "wp_candidates":[{"slug":"s","name":"N","version":"1.0","installs":100000,"dup":"d","url":"https://u"}],
     "changes":[{"source":"s","new":2,"gone":1,"note":"n"}],
     "bench":[{"k":"k","v":"v"}],"board_url":"https://b","unknown_future_field":true}
    """.trimIndent()

    @Test fun parsesAllSections() {
        val f = RadarParser.parse(sample)
        assertEquals(51, f.sourcesTotal)
        assertEquals(listOf("x"), f.failedIds)
        assertEquals("Q1", f.queue[0].id)
        assertEquals(listOf("https://github.com/a/b"), f.queue[0].repoUrls)
        assertEquals(100000, f.wp[0].installs)
        assertEquals(2, f.changes[0].added)
        assertEquals("k" to "v", f.bench[0])
    }

    @Test fun emptySectionsAreFine() {
        val f = RadarParser.parse("""{"schema_version":1}""")
        assertTrue(f.queue.isEmpty() && f.wp.isEmpty())
    }

    @Test(expected = IllegalArgumentException::class) fun rejectsNewerSchema() {
        RadarParser.parse("""{"schema_version":2}""")
    }

    @Test fun parsesRealBoardFixture() {
        val text = javaClass.classLoader!!.getResourceAsStream("radar_board_fixture.json")!!
            .readBytes().toString(Charsets.UTF_8)
        val f = RadarParser.parse(text)
        assertTrue(f.sourcesTotal > 0)
        assertTrue(f.queue.isNotEmpty() && f.queue.all { it.id.isNotEmpty() && it.sourceUrl.startsWith("https://") })
        assertTrue(f.queueB.isNotEmpty() && f.wp.isNotEmpty() && f.silentFix.isNotEmpty())
        assertEquals(0, f.failedIds.size)
    }
}
