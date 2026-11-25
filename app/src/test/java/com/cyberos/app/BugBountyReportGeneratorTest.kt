package com.cyberos.app

import com.cyberos.app.data.BugBountyFinding
import com.cyberos.app.data.BugBountyReportGenerator
import org.junit.Assert.*
import org.junit.Test

class BugBountyReportGeneratorTest {
    @Test
    fun markdown_contains_core_sections() {
        val f = BugBountyFinding(
            id = 1,
            title = "IDOR on /api/profile",
            vulnerabilityType = "IDOR",
            severity = "High",
            status = "Draft",
            endpoint = "/api/profile",
            description = "Object id not authorized",
            stepsToReproduce = "1. Login\n2. Change id",
            impact = "Read other profiles",
            remediation = "Check ownership"
        )
        val md = BugBountyReportGenerator.toMarkdown(f, "Acme BB")
        assertTrue(md.contains("# IDOR on /api/profile"))
        assertTrue(md.contains("**Program:** Acme BB"))
        assertTrue(md.contains("## Steps to Reproduce"))
        assertTrue(md.contains("## Impact"))
        assertTrue(md.contains("CyberOS"))
    }

    @Test
    fun `living standard sections and metadata block render`() {
        val f = BugBountyFinding(
            id = 2,
            title = "SSRF in /render",
            severity = "High",
            asset = "example.com",
            endpoint = "/render",
            cwe = "CWE-918",
            cvssScore = "8.2",
            cvssVector = "CVSS:3.1/AV:N/AC:L/PR:N/UI:N/S:U/C:H/I:L/A:N",
            platformRating = "P1",
            description = "d",
            impact = "i",
            scopeNote = "scope verified on current list"
        )
        val md = BugBountyReportGenerator.toMarkdown(f)
        assertTrue(md.contains("## Metadata"))
        assertTrue(md.contains("| CWE | CWE-918 |"))
        assertTrue(md.contains("| CVSS 3.1 | 8.2 (CVSS:3.1/AV:N/AC:L/PR:N/UI:N/S:U/C:H/I:L/A:N) |"))
        assertTrue(md.contains("| Severity | High — P1 |"))
        assertTrue(md.contains("## Disclosure Integrity"))
        assertTrue(md.contains("## Pre-submission Checklist"))
        assertTrue(md.contains("## Scope Note"))
    }

    @Test
    fun `empty cvss and cwe render Not recorded, never invented`() {
        val md = BugBountyReportGenerator.toMarkdown(BugBountyFinding(id = 3, title = "t"))
        assertTrue(md.contains("| CWE | Not recorded |"))
        assertTrue(md.contains("| CVSS 3.1 | Not recorded |"))
        assertFalse(md.contains("CVSS:3.1/"))
    }

    @Test
    fun `attack chain defaults to NOT EXECUTED and honors explicit CONFIRMED only`() {
        val f = BugBountyFinding(
            id = 4,
            title = "t",
            attackChain = "read other object | CONFIRMED\n" +
                "write other object | NOT EXECUTED\n" +
                "escalate to admin | confirmed\n" +
                "exfiltrate data\n" +
                "unclear step | maybe"
        )
        val chain = BugBountyReportGenerator.parseChain(f.attackChain)
        assertEquals(5, chain.size)
        assertTrue(chain[0].confirmed)          // exact CONFIRMED
        assertFalse(chain[1].confirmed)         // explicit NOT EXECUTED
        assertTrue(chain[2].confirmed)          // explicit marker, case-insensitive
        assertFalse(chain[3].confirmed)         // missing status fails safe
        assertFalse(chain[4].confirmed)         // unknown status fails safe
        val md = BugBountyReportGenerator.toMarkdown(f)
        assertTrue(md.contains("| 1 | read other object | CONFIRMED |"))
        assertTrue(md.contains("| 5 | unclear step | NOT EXECUTED |"))
    }
}
