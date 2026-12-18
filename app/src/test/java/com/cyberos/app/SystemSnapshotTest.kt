package com.cyberos.app

import com.cyberos.app.data.SystemCodec
import com.cyberos.app.data.SystemFileState
import com.cyberos.app.data.SystemSnapshot
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant

class SystemSnapshotTest {

    private fun json(generatedAt: String = Instant.now().toString()) = """
        {
          "generated_at": "$generatedAt",
          "mode": "sandbox",
          "stages": [
            {"id":"radar","state":"running","last_run":"2026-12-18T02:00:00Z","summary":"625 targets","count":625,"unit":"targets"},
            {"id":"artex","state":"PAUSED","summary":"no endpoint"},
            {"id":"report","state":"failed","detail":"no template","count":0,"unit":"reports"}
          ],
          "endpoints": [
            {"name":"ARTEX","url":"http://127.0.0.1:8787","reachable":true,"note":"local only"},
            {"name":"VPS","url":"javascript:alert(1)","reachable":false}
          ],
          "notes": "written by the harness"
        }
    """.trimIndent()

    @Test
    fun parsesStagesAndEndpoints() {
        val s = SystemCodec.parse(json())
        assertEquals(3, s.stages.size)
        assertEquals("radar", s.stages[0].id)
        assertEquals(625, s.stages[0].count)
        assertEquals("targets", s.stages[0].unit)
        assertTrue(s.stages[0].isLive)
        assertEquals("sandbox", s.mode)
        assertEquals(2, s.endpoints.size)
        assertEquals(1, s.running)
        assertEquals(1, s.stopped)
    }

    @Test
    fun unknownStateIsNormalisedNotGuessed() {
        val s = SystemCodec.parse(json())
        assertEquals("unknown", s.stages[1].state)
        assertFalse(s.stages[1].isLive)
        assertFalse(s.stages[1].isProblem)
    }

    @Test
    fun unsafeEndpointUrlIsDropped() {
        val s = SystemCodec.parse(json())
        assertEquals("", s.endpoints[1].url)
    }

    @Test
    fun verifyRejectsAMismatchAndAcceptsThePinnedHash() {
        val bytes = json().toByteArray()
        val good = JSONObject().put("sha256", SystemCodec.sha256Hex(bytes)).toString()
        val bad = JSONObject().put("sha256", "0".repeat(64)).toString()
        assertTrue(SystemCodec.verify(bytes, good))
        assertFalse(SystemCodec.verify(bytes, bad))
        assertFalse(SystemCodec.verify(bytes, null))
    }

    @Test
    fun stateFollowsTheAgeOfTheFile() {
        val fresh = SystemCodec.parse(json(Instant.now().minusSeconds(3600).toString()))
        val stale = SystemCodec.parse(json(Instant.now().minusSeconds(30 * 3600).toString()))
        val expired = SystemCodec.parse(json(Instant.now().minusSeconds(80 * 3600).toString()))
        val now = System.currentTimeMillis()
        assertEquals(SystemFileState.FRESH, SystemCodec.state(fresh, false, now))
        assertEquals(SystemFileState.STALE, SystemCodec.state(stale, false, now))
        assertEquals(SystemFileState.EXPIRED, SystemCodec.state(expired, false, now))
    }

    @Test
    fun emptyAndTamperedAreDistinct() {
        val now = System.currentTimeMillis()
        assertEquals(SystemFileState.EMPTY, SystemCodec.state(SystemSnapshot.EMPTY, false, now))
        assertEquals(SystemFileState.TAMPERED, SystemCodec.state(SystemSnapshot.EMPTY, true, now))
    }
}
