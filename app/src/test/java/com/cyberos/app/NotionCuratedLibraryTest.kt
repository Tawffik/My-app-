package com.cyberos.app

import com.cyberos.app.data.CuratedWriteupLibrary
import com.cyberos.app.data.NotionCuratedLibrary
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Integrity checks for the generated Notion import seed.
 * Guards against bad regeneration: broken links, duplicates, empty fields,
 * or categories the Research UI does not know how to filter.
 */
class NotionCuratedLibraryTest {

    private val all = CuratedWriteupLibrary.WRITEUPS + NotionCuratedLibrary.WRITEUPS + NotionCuratedLibrary.TIPS

    private fun normalize(url: String): String =
        url.trim().lowercase().removeSuffix("/").substringBefore("#")

    @Test
    fun `import produced content`() {
        assertTrue(NotionCuratedLibrary.WRITEUPS.isNotEmpty())
        assertTrue(NotionCuratedLibrary.TIPS.isNotEmpty())
    }

    @Test
    fun `no duplicate links across hand-curated and imported entries`() {
        val links = all.map { normalize(it.link) }
        val dupes = links.groupBy { it }.filterValues { it.size > 1 }.keys
        assertEquals("duplicate links: $dupes", 0, dupes.size)
    }

    @Test
    fun `every entry is well formed`() {
        val allowed = setOf(
            "AI Security", "Bug Bounty", "Web Security", "API Security",
            "Authentication", "Authorization", "Cloud", "Mobile", "OSINT",
            "Vulnerabilities", "Tips", "General", "Threat Intelligence",
            "Pentesting", "Supply Chain", "CVE"
        )
        for (e in all) {
            assertTrue("blank title", e.title.isNotBlank())
            assertTrue("bad link: ${e.link}", e.link.startsWith("https://") || e.link.startsWith("http://"))
            assertTrue("blank summary for ${e.title}", e.summary.isNotBlank())
            assertTrue("unexpected category ${e.category}", e.category in allowed)
            assertTrue("no tags for ${e.title}", e.tags.isNotEmpty())
        }
    }

    @Test
    fun `imported entries keep provenance and priority tags`() {
        for (e in NotionCuratedLibrary.WRITEUPS) {
            assertTrue("missing notion provenance tag", e.tags.contains("notion"))
            assertTrue(
                "missing priority tag on ${e.title}",
                e.tags.contains("priority-s") || e.tags.contains("priority-a")
            )
        }
        for (e in NotionCuratedLibrary.TIPS) {
            assertTrue("missing notion provenance tag", e.tags.contains("notion"))
            assertEquals("Tips", e.category)
        }
    }
}
