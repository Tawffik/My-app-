package com.cyberos.app

import com.cyberos.app.data.*
import org.junit.Assert.*
import org.junit.Test
import java.time.Instant

/** Real snapshot fixtures from the Target Radar agent (fresh, stale, tampered, empty) with the pinned sha256 manifest. */
class RadarFixturesTest {
    private fun res(n: String) = javaClass.classLoader!!.getResourceAsStream("radar/$n")!!.readBytes()
    private val manifest = res("radar_manifest.json").toString(Charsets.UTF_8)
    private val fresh = res("radar_snapshot.json")
    private val genMs = Instant.parse("2026-11-29T00:34:19Z").toEpochMilli()
    private fun h(n: Long) = n * 3_600_000L

    @Test fun `fresh snapshot passes the pin, parses, is sorted and FRESH`() {
        assertTrue(RadarCodec.verify(fresh, manifest))
        val s = RadarCodec.parse(fresh.toString(Charsets.UTF_8))
        assertTrue(s.targets.size > 500)
        assertEquals(s.targets.map { it.priority }.sortedDescending(), s.targets.map { it.priority })
        assertEquals(52, s.counts["ready"])
        assertEquals(RadarState.FRESH, RadarCodec.state(s, false, genMs + h(1)))
        assertEquals(s.targets.size, s.targets.map { it.key }.toSet().size)
    }

    @Test fun `tampered fixture fails the pinned hash`() {
        val t = res("fixture_tampered.json")
        assertFalse(RadarCodec.verify(t, manifest))
        // and the repository-level result is TAMPERED, never parsed output: verify is the only gate
        assertNotEquals(RadarCodec.sha256Hex(t), RadarCodec.sha256Hex(fresh))
    }

    @Test fun `stale fixture is STALE at 30 hours and EXPIRED at 80`() {
        val s = RadarCodec.parse(res("fixture_stale.json").toString(Charsets.UTF_8))
        val gen = Instant.parse(s.generatedAt).toEpochMilli()
        assertEquals(RadarState.STALE, RadarCodec.state(s, false, gen + h(30)))
        assertEquals(RadarState.EXPIRED, RadarCodec.state(s, false, gen + h(80)))
    }

    @Test fun `empty fixture is EMPTY and blocks every hunt`() {
        val s = RadarCodec.parse(res("fixture_empty.json").toString(Charsets.UTF_8))
        assertTrue(s.targets.isEmpty())
        assertEquals(RadarState.EMPTY, RadarCodec.state(s, false, genMs))
    }

    @Test fun `no target in the fresh snapshot can start a hunt without all four checks`() {
        val s = RadarCodec.parse(fresh.toString(Charsets.UTF_8))
        s.targets.forEach { assertNotEquals(HuntBlock.NONE, RadarCodec.huntBlock(it, RadarState.FRESH, 3)) }
        assertTrue(s.targets.any { RadarCodec.huntBlock(it, RadarState.FRESH, 4) == HuntBlock.NONE })
        assertTrue(s.targets.none { it.gate != "ready" && RadarCodec.huntBlock(it, RadarState.FRESH, 4) == HuntBlock.NONE })
    }
}
