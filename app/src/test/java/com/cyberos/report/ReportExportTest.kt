package com.cyberos.report

import com.cyberos.app.data.BugBountyFinding
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ReportExportTest {

    private val t0 = 1_767_225_600_000L // 2026-01-01 UTC

    private fun finding(title: String = "IDOR in orders", steps: String = "1. login\n2. change the id", impact: String = "reads other users orders") =
        BugBountyFinding(id = 1, title = title, vulnerabilityType = "IDOR", severity = "High", asset = "api.example.test",
            description = "Order id is not checked.", stepsToReproduce = steps, impact = impact, remediation = "Check ownership.",
            createdAt = t0, updatedAt = t0)

    @Test fun allFields_producesCoreSectionsAndFileName() {
        val e = ReportExport.build(finding(), "acme", now = t0)
        assertEquals("idor-in-orders-20260101.md", e.fileName)
        for (h in listOf("# IDOR in orders", "**Program:** acme", "## Summary", "## Steps to Reproduce", "## Impact", "## Remediation"))
            assertTrue("missing $h", e.markdown.contains(h))
        assertFalse(e.markdown.contains("Hypothesis"))
    }

    @Test fun missingSections_neverRenderNullText() {
        val e = ReportExport.build(BugBountyFinding(id = 2, title = "Bare", createdAt = t0, updatedAt = t0), now = t0)
        assertFalse(e.markdown.contains("null"))
        assertTrue(e.markdown.contains("_Not provided._"))
    }

    @Test fun steps_areKeptInOrderAsWritten() {
        val md = ReportExport.build(finding(steps = "1. one\n2. two\n3. three"), now = t0).markdown
        assertTrue(md.indexOf("1. one") < md.indexOf("2. two") && md.indexOf("2. two") < md.indexOf("3. three"))
    }

    @Test fun titleSpecialChars_areEscaped() {
        val first = ReportExport.build(finding(title = "## <b>*bold*</b> a_b"), now = t0).markdown.lines().first()
        assertTrue(first.startsWith("# "))
        assertFalse(first.startsWith("## "))
        assertEquals("# \\<b\\>\\*bold\\*\\</b\\> a\\_b", first)
    }

    @Test fun aiUnverified_getsHypothesisHeadingFirst() {
        val md = ReportExport.build(finding(), aiSourced = true, userVerified = false, now = t0).markdown
        assertTrue(md.startsWith(ReportExport.HYPOTHESIS_HEADING))
    }

    @Test fun aiVerified_hasNoHypothesisHeading() {
        val md = ReportExport.build(finding(), aiSourced = true, userVerified = true, now = t0).markdown
        assertFalse(md.contains("Hypothesis"))
    }

    @Test fun slug_symbolsCollapseToSingleDashes() {
        assertEquals("xss-in-a-b-c", ReportExport.slug("  XSS!! in a/b\\c ??"))
        assertEquals("report", ReportExport.slug("???"))
    }

    @Test fun slug_arabicIsKept() {
        assertEquals("ثغرة-idor", ReportExport.slug("ثغرة IDOR"))
    }

    @Test fun slug_longTitle_cappedAt80_noTrailingDash() {
        val s = ReportExport.slug("a".repeat(79) + " bbbbbbbb")
        assertTrue(s.length <= 80)
        assertFalse(s.endsWith("-"))
    }

    @Test fun redaction_bearerApiKeyAndPassword() {
        val e = ReportExport.build(finding(steps = "curl -H 'Authorization: Bearer abcdef123456' https://x.test\napi_key=SUPERSECRET99\npassword=hunter2hunter2"), now = t0)
        assertFalse(e.markdown.contains("abcdef123456"))
        assertFalse(e.markdown.contains("SUPERSECRET99"))
        assertFalse(e.markdown.contains("hunter2hunter2"))
        assertTrue(e.redactions >= 3)
    }
}
