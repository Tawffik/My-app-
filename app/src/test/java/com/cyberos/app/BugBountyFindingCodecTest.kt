package com.cyberos.app

import com.cyberos.app.data.BugBountyFinding
import com.cyberos.app.data.BugBountyFindingCodec
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

class BugBountyFindingCodecTest {

    @Test
    fun `old json without living-standard fields loads with safe defaults`() {
        // Shape written by v1.1.0: no cwe/cvss/platformRating/attackChain/scopeNote keys.
        val old = JSONObject().apply {
            put("id", 7L); put("programId", 3L); put("title", "Old finding")
            put("vulnerabilityType", "XSS"); put("severity", "Medium")
            put("status", "Draft"); put("asset", "example.com")
            put("endpoint", "/search"); put("description", "d")
            put("stepsToReproduce", "s"); put("impact", "i"); put("rootCause", "r")
            put("remediation", "fix"); put("evidenceNotes", "e")
            put("createdAt", 1000L); put("updatedAt", 2000L)
        }
        val f = BugBountyFindingCodec.fromJson(old)
        assertEquals("Old finding", f.title)
        assertEquals("", f.cwe)
        assertEquals("", f.cvssScore)
        assertEquals("", f.cvssVector)
        assertEquals("", f.platformRating)
        assertEquals("", f.attackChain)
        assertEquals("", f.scopeNote)
        assertEquals(1000L, f.createdAt)
    }

    @Test
    fun `full roundtrip preserves every field`() {
        val f = BugBountyFinding(
            id = 9, programId = 2, title = "Chain finding",
            vulnerabilityType = "IDOR", severity = "High", status = "Validated",
            asset = "api.example.com", endpoint = "/api/orders/1",
            description = "desc", stepsToReproduce = "steps", impact = "impact",
            rootCause = "cause", remediation = "fix", evidenceNotes = "notes",
            cwe = "CWE-639", cvssScore = "7.5",
            cvssVector = "CVSS:3.1/AV:N/AC:L/PR:N/UI:N/S:U/C:H/I:N/A:N",
            platformRating = "P2",
            attackChain = "read object | CONFIRMED\nwrite object | NOT EXECUTED",
            scopeNote = "asset B scope unverified",
            linkedResearchIds = listOf(4L, 5L),
            createdAt = 111L, updatedAt = 222L
        )
        val back = BugBountyFindingCodec.fromJson(BugBountyFindingCodec.toJson(f))
        assertEquals(f, back)
    }

    @Test
    fun `list roundtrip preserves count and entries`() {
        val items = listOf(
            BugBountyFinding(id = 1, title = "a", cwe = "CWE-79"),
            BugBountyFinding(id = 2, title = "b", attackChain = "x | CONFIRMED")
        )
        val back = BugBountyFindingCodec.parseList(BugBountyFindingCodec.listToJson(items))
        assertEquals(2, back.size)
        assertEquals(items, back)
    }

    @Test
    fun `unknown extra keys are ignored`() {
        val o = BugBountyFindingCodec.toJson(BugBountyFinding(id = 5, title = "t"))
        o.put("futureField", "future value")
        val f = BugBountyFindingCodec.fromJson(o)
        assertEquals("t", f.title)
    }
}
