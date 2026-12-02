package com.cyberos.app

import com.cyberos.app.data.*
import org.junit.Assert.*
import org.junit.Test
import java.time.Instant

class RadarSnapshotTest {
    private val text = javaClass.classLoader!!.getResourceAsStream("radar_fixture.json")!!.readBytes().toString(Charsets.UTF_8)
    private val gen = Instant.parse("2026-11-29T00:05:04Z").toEpochMilli()
    private fun h(n: Long) = n * 3_600_000L

    @Test fun `parse sorts by priority, drops dup and keyless rows, blanks unsafe urls`() {
        val s = RadarCodec.parse(text)
        assertEquals(listOf("h1:fanduel", "h1:indrive", "h1:hyatt"), s.targets.map { it.key })
        assertEquals("", s.targets[1].policyUrl)
        assertEquals(2, s.counts["ready"])
    }

    @Test fun `freshness states`() {
        val s = RadarCodec.parse(text)
        assertEquals(RadarState.FRESH, RadarCodec.state(s, false, gen + h(3)))
        assertEquals(RadarState.STALE, RadarCodec.state(s, false, gen + h(30)))
        assertEquals(RadarState.EXPIRED, RadarCodec.state(s, false, gen + h(80)))
        assertEquals(RadarState.EXPIRED, RadarCodec.state(s, false, gen - h(1)))   // clock in the past
        assertEquals(RadarState.TAMPERED, RadarCodec.state(s, true, gen))
        assertEquals(RadarState.EMPTY, RadarCodec.state(RadarSnapshot.EMPTY, false, gen))
    }

    @Test fun `sha pin accepts only the exact bytes`() {
        val b = text.toByteArray()
        val manifest = """{"sha256":"${RadarCodec.sha256Hex(b)}"}"""
        assertTrue(RadarCodec.verify(b, manifest))
        assertFalse(RadarCodec.verify((text + " ").toByteArray(), manifest))
        assertFalse(RadarCodec.verify(b, null))
        assertFalse(RadarCodec.verify(b, "not json"))
        assertFalse(RadarCodec.verify(b, """{"sha256":"abc"}"""))
    }

    @Test fun `hunt is blocked unless snapshot ok, gate ready, policy readable and all 4 checks done`() {
        val t = RadarCodec.parse(text).targets.associateBy { it.key }
        val ok = t["h1:fanduel"]!!
        assertEquals(HuntBlock.NONE, RadarCodec.huntBlock(ok, RadarState.FRESH, 4))
        assertEquals(HuntBlock.NONE, RadarCodec.huntBlock(ok, RadarState.STALE, 4))
        assertEquals(HuntBlock.SNAPSHOT_NOT_FRESH, RadarCodec.huntBlock(ok, RadarState.EXPIRED, 4))
        assertEquals(HuntBlock.SNAPSHOT_NOT_FRESH, RadarCodec.huntBlock(ok, RadarState.TAMPERED, 4))
        assertEquals(HuntBlock.CHECKLIST_INCOMPLETE, RadarCodec.huntBlock(ok, RadarState.FRESH, 3))
        assertEquals(HuntBlock.NOT_READY_GATE, RadarCodec.huntBlock(t["h1:indrive"]!!, RadarState.FRESH, 4))
        assertEquals(HuntBlock.NOT_READY_GATE, RadarCodec.huntBlock(t["h1:hyatt"]!!, RadarState.FRESH, 4))
        // a "ready" row whose policy text is a JS shell is still blocked
        assertEquals(HuntBlock.POLICY_UNREADABLE, RadarCodec.huntBlock(ok.copy(policyTextChars = 9), RadarState.FRESH, 4))
    }

    @Test fun `garbage and empty targets never crash`() {
        assertTrue(RadarCodec.parse("""{"targets":"x"}""").targets.isEmpty())
        assertTrue(RadarCodec.parse("{}").targets.isEmpty())
    }
}
