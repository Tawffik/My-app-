package com.cyberos.search

import org.junit.Assert.*
import org.junit.Test

class SearchControllerTest {
    private val a = Doc("n1", "IDOR basics", "access control bug", listOf("idor"))
    private val b = Doc("n2", "XSS notes", "script injection", listOf("xss"))

    private fun controller(recent: List<Doc> = emptyList()): SearchController {
        val c = SearchController(recentProvider = { recent })
        c.indexAll(listOf(a, b))
        return c
    }

    @Test fun debounce_doesNotRunBeforeWindow() {
        val c = controller()
        c.onQueryChanged("idor", 1000)
        assertFalse(c.tick(1100))
        assertTrue(c.state is SearchState.Recent)
    }

    @Test fun debounce_runsAfterWindow() {
        val c = controller()
        c.onQueryChanged("idor", 1000)
        assertTrue(c.tick(1250))
        val s = c.state as SearchState.Results
        assertEquals("n1", s.hits.first().doc.id)
    }

    @Test fun debounce_newKeystrokeRestartsWindow() {
        val c = controller()
        c.onQueryChanged("id", 1000)
        c.onQueryChanged("idor", 1200)
        assertFalse(c.tick(1300))
        assertTrue(c.tick(1450))
        assertEquals("idor", (c.state as SearchState.Results).query)
    }

    @Test fun blankQuery_showsRecent() {
        val c = controller(recent = listOf(b, a))
        c.onQueryChanged("idor", 0); c.tick(300)
        c.onQueryChanged("   ", 400); c.tick(700)
        val s = c.state as SearchState.Recent
        assertEquals(listOf("n2", "n1"), s.items.map { it.id })
    }

    @Test fun noMatch_reportsNoResults() {
        val c = controller()
        c.onQueryChanged("zzzzz", 0); c.tick(300)
        assertEquals(SearchState.NoResults("zzzzz"), c.state)
    }

    @Test fun updateAfterEdit_newTextFound_oldTextGone() {
        val c = controller()
        c.onQueryChanged("idor", 0); c.tick(300)
        c.upsert(a.copy(title = "Authz basics", body = "bola", tags = listOf("bola")))
        assertTrue(c.tick(400))
        assertEquals(SearchState.NoResults("idor"), c.state)
        c.onQueryChanged("bola", 500); c.tick(800)
        assertEquals("n1", (c.state as SearchState.Results).hits.first().doc.id)
    }

    @Test fun deleteAfterSearch_removedFromResults() {
        val c = controller()
        c.onQueryChanged("xss", 0); c.tick(300)
        c.remove("n2")
        c.tick(400)
        assertEquals(SearchState.NoResults("xss"), c.state)
    }
}
