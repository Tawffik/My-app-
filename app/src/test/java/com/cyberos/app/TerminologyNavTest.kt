package com.cyberos.app

import com.cyberos.app.ui.home.HubOption
import com.cyberos.app.ui.home.HubOrder
import com.cyberos.app.ui.lang.Terms
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Owner terminology rule (2026-12-27): technical terms stay English
 * (writeup, tips, tricks, blog, research, radar, methodology, bug bounty,
 * agentic AI); Arabic is explanation only. Hub options are ordered by
 * importance to the hunt chain.
 */
class TerminologyNavTest {

    @Test
    fun `canonical terms stay English`() {
        assertEquals("writeup", Terms.WRITEUP)
        assertEquals("tips", Terms.TIPS)
        assertEquals("tricks", Terms.TRICKS)
        assertEquals("blog", Terms.BLOG)
        assertEquals("Research", Terms.RESEARCH)
        assertEquals("Radar", Terms.RADAR)
        assertEquals("Methodology", Terms.METHODOLOGY)
        assertEquals("Bug Bounty", Terms.BUG_BOUNTY)
        assertEquals("Agentic AI", Terms.AGENTIC_AI)
    }

    @Test
    fun `no Arabicized technical label remains in UI sources`() {
        val uiRoot = File("src/main/java/com/cyberos/app/ui")
        assertTrue("ui sources not found from ${File(".").absolutePath}", uiRoot.isDirectory)
        val offenders = mutableListOf<String>()
        uiRoot.walkTopDown()
            .filter { it.isFile && it.extension == "kt" && it.name != "Terms.kt" }
            .forEach { file ->
                val text = file.readText(Charsets.UTF_8)
                Terms.BANNED_ARABICIZED.forEach { banned ->
                    if (text.contains(banned)) offenders += "${file.path}: $banned"
                }
            }
        assertTrue("Arabicized technical labels found: $offenders", offenders.isEmpty())
    }

    @Test
    fun `hub options order by importance, unknown ids last and stable`() {
        fun opt(id: String) = HubOption(id, id, "") {}
        val shuffled = listOf(
            opt("system"), opt("resources"), opt("sync_library"), opt("spaces"), opt("blogs_links"), opt("radar"),
            opt("future_a"), opt("future_b")
        )
        assertEquals(
            listOf("radar", "blogs_links", "spaces", "sync_library", "resources", "system", "future_a", "future_b"),
            HubOrder.sort(shuffled).map { it.id }
        )
        assertEquals(listOf("radar", "blogs_links", "spaces", "sync_library", "resources", "system"), HubOrder.ORDER)
    }
}
