package com.cyberos.app

import com.cyberos.app.data.SpacesSync
import com.cyberos.app.data.StoreRegistry
import com.cyberos.app.ui.nav.Destination
import com.cyberos.app.ui.nav.NavStack
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

/** Build-proof tests for the 2026-12-28 slices: StoreRegistry, NavStack, SpacesSync. */
class SlicesBuildTest {

    @Test
    fun storeRegistry_reloadsAllAndNamesFailures() {
        val registry = StoreRegistry()
        val reloaded = mutableListOf<String>()
        registry.register("notes") { reloaded += "notes" }
        registry.register("broken") { throw IllegalStateException("disk") }
        registry.register("tasks") { reloaded += "tasks" }
        assertEquals(listOf("notes", "broken", "tasks"), registry.names())
        assertEquals(listOf("broken"), registry.reloadAll())
        assertEquals(listOf("notes", "tasks"), reloaded)
    }

    @Test
    fun storeRegistry_rejectsDuplicateRegistration() {
        val registry = StoreRegistry()
        registry.register("notes") {}
        try {
            registry.register("notes") {}
            fail("duplicate registration must throw")
        } catch (expected: IllegalArgumentException) {
            assertTrue(expected.message!!.contains("notes"))
        }
    }

    @Test
    fun navStack_pushPopAndRootProtection() {
        val root = NavStack()
        assertEquals(Destination.Home, root.current)
        assertEquals(root, root.pop())
        val pushed = root.push(Destination.Spaces).push(Destination.SpaceDetail("research-lab"))
        assertEquals(Destination.SpaceDetail("research-lab"), pushed.current)
        assertEquals(Destination.Spaces, pushed.pop().current)
        // Re-pushing the current destination is a no-op (no duplicate overlays).
        assertEquals(pushed, pushed.push(Destination.SpaceDetail("research-lab")))
        assertEquals(listOf(Destination.Search), pushed.replaceRoot(Destination.Search).items)
    }

    @Test
    fun spacesSync_parsesResearchLabExportShape() {
        // Shape of data/spaces/research-lab.json (export 2026-12-28).
        val json = """
            {"exported_at":"2026-12-28T09:17:00.335112+00:00",
             "counts":{"opportunities":29,"signals":30,"research_items":470,"intersections":7,"slices":8},
             "board":{"opportunities":[{"title":"A"},{"title":"B"}]}}
        """.trimIndent()
        val summary = SpacesSync.parseResearchLab(json)
        assertEquals("2026-12-28T09:17:00.335112+00:00", summary.exportedAt)
        assertEquals(29, summary.opportunities)
        assertEquals(30, summary.signals)
        assertEquals(470, summary.researchItems)
        assertEquals(7, summary.intersections)
        assertEquals(listOf("A", "B"), summary.topOpportunityTitles)
    }
}
