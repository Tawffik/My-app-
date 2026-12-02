package com.cyberos.app

import com.cyberos.app.methodology.MethodologyTemplates
import org.junit.Assert.*
import org.junit.Test

class MethodologyTemplatesTest {

    @Test
    fun `templates exist and are well formed`() {
        assertTrue(MethodologyTemplates.TEMPLATES.size >= 4)
        for (t in MethodologyTemplates.TEMPLATES) {
            assertTrue(t.id.isNotBlank())
            assertTrue(t.title.isNotBlank())
            assertTrue("template ${t.id} must name its source module", t.sourceModule.isNotBlank())
            assertTrue("template ${t.id} needs steps", t.steps.size >= 8)
            for (step in t.steps) {
                assertTrue("blank step in ${t.id}", step.isNotBlank())
                assertTrue("overlong step in ${t.id}", step.length <= 160)
            }
            val dupes = t.steps.groupBy { it }.filterValues { it.size > 1 }.keys
            assertEquals("duplicate steps in ${t.id}: $dupes", 0, dupes.size)
        }
    }

    @Test
    fun `template ids are unique`() {
        val ids = MethodologyTemplates.TEMPLATES.map { it.id }
        assertEquals(ids.size, ids.distinct().size)
    }

    @Test
    fun `templates cover the core hunting domains`() {
        val ids = MethodologyTemplates.TEMPLATES.map { it.id }.toSet()
        assertTrue("universal-loop" in ids)
        assertTrue("recon-surface" in ids)
        assertTrue("authz-idor" in ids)
        assertTrue("llm-agent" in ids)
    }
}
