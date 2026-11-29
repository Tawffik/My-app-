package com.cyberos.ai

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GuardrailFilterTest {

    @Test fun confirmedRewritten() {
        val r = GuardrailFilter.apply("This is a confirmed vulnerability in the login form.", false)
        assertTrue(r.needsVerification)
        assertTrue(r.text.startsWith("Possible: "))
        assertTrue(r.text.contains("possible vulnerability"))
        assertFalse(r.text.contains("confirmed"))
    }

    @Test fun hedgedUnchanged() {
        val t = "The endpoint might be vulnerable, so test it."
        val r = GuardrailFilter.apply(t, false)
        assertEquals(t, r.text)
        assertFalse(r.needsVerification)
    }

    @Test fun verifiedAllowsConfirmed() {
        val t = "Confirmed vulnerability: exploit works."
        val r = GuardrailFilter.apply(t, true)
        assertEquals(t, r.text)
        assertFalse(r.needsVerification)
    }

    @Test fun arabicPhrasesCaught() {
        assertTrue(GuardrailFilter.apply("دي ثغرة مؤكدة في الـ API.", false).text.contains("ثغرة محتملة"))
        assertTrue(GuardrailFilter.apply("الـ exploit شغال على السيرفر", false).needsVerification)
        assertTrue(GuardrailFilter.apply("الثغرة موجودة هنا", false).text.startsWith("Possible: "))
    }

    @Test fun mixedParagraphsOnlyOffendingRewritten() {
        val r = GuardrailFilter.apply("Recon looks fine.\nThe host is vulnerable to SSRF.\nNext we check headers.", false)
        val lines = r.text.lines()
        assertEquals("Recon looks fine.", lines[0])
        assertTrue(lines[1].startsWith("Possible: ") && lines[1].contains("may be vulnerable"))
        assertEquals("Next we check headers.", lines[2])
    }

    @Test fun empty_noCrash() {
        val r = GuardrailFilter.apply("", false)
        assertEquals("", r.text)
        assertFalse(r.needsVerification)
        assertTrue(GuardrailFilter.wrapCopilot("", false).startsWith(GuardrailFilter.BANNER))
    }

    @Test fun caseInsensitive() {
        assertTrue(GuardrailFilter.apply("EXPLOIT WORKS against staging.", false).needsVerification)
        assertTrue(GuardrailFilter.apply("Server Is Vulnerable.", false).text.contains("may be vulnerable"))
    }

    @Test fun idempotent() {
        val once = GuardrailFilter.apply("The exploit works. The app is vulnerable.", false)
        val twice = GuardrailFilter.apply(once.text, false)
        assertEquals(once.text, twice.text)
        assertFalse(twice.needsVerification)
    }

    @Test fun copilotWrapper_alwaysHasBanner_unlessVerified() {
        assertTrue(GuardrailFilter.wrapCopilot("hello", false).startsWith(GuardrailFilter.BANNER))
        assertTrue(GuardrailFilter.wrapCopilot("The exploit works.", false).startsWith(GuardrailFilter.BANNER))
        assertEquals("hello", GuardrailFilter.wrapCopilot("hello", true))
    }
}
