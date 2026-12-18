package com.cyberos.search

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SearchIndexTest {

    private fun idx(vararg d: Doc) = SearchIndex().also { i -> d.forEach { i.add(it) } }
    private fun ids(i: SearchIndex, q: String) = i.query(q).map { it.doc.id }

    @Test fun singleTerm_titleAndBody() {
        val i = idx(Doc("1", "IDOR basics", "intro"), Doc("2", "Notes", "found an idor here"), Doc("3", "Other", "nothing"))
        assertEquals(setOf("1", "2"), ids(i, "idor").toSet())
    }

    @Test fun multiTerm_requiresAll() {
        val i = idx(Doc("1", "SSRF cloud", "metadata"), Doc("2", "SSRF", "plain"))
        assertEquals(listOf("1"), ids(i, "ssrf metadata"))
    }

    @Test fun titleRanksAboveBody() {
        val i = idx(Doc("b", "Misc", "xss appears in body"), Doc("t", "XSS cheatsheet", "list"))
        assertEquals(listOf("t", "b"), ids(i, "xss"))
    }

    @Test fun tagFilter_onlyTagged() {
        val i = idx(Doc("1", "A", "xss", tags = listOf("xss")), Doc("2", "B", "xss", tags = listOf("recon")))
        assertEquals(listOf("1"), ids(i, "tag:XSS xss"))
    }

    @Test fun folderFilter_onlyFolder() {
        val i = idx(Doc("1", "A", "scan", folder = "Recon/Subdomains"), Doc("2", "B", "scan", folder = "Web"))
        assertEquals(listOf("1"), ids(i, "folder:recon scan"))
    }

    @Test fun arabicTerm_matches() {
        val i = idx(Doc("1", "ثغرة حقن", "شرح ثغرة SQL"), Doc("2", "other", "x"))
        assertEquals(listOf("1"), ids(i, "ثغرة"))
    }

    @Test fun noMatch_empty() {
        assertTrue(idx(Doc("1", "A", "b")).query("zzz").isEmpty())
    }

    @Test fun blankQuery_empty() {
        val i = idx(Doc("1", "A", "b"))
        assertTrue(i.query("").isEmpty())
        assertTrue(i.query("   ").isEmpty())
    }

    @Test fun updateDoc_replacesTokens() {
        val i = idx(Doc("1", "A", "old words"))
        i.add(Doc("1", "A", "new words"))
        assertTrue(i.query("old").isEmpty())
        assertEquals(listOf("1"), ids(i, "new"))
        assertEquals(1, i.size())
    }

    @Test fun removeDoc_noLongerReturned() {
        val i = idx(Doc("1", "A", "word"))
        i.remove("1")
        assertTrue(i.query("word").isEmpty())
    }

    @Test fun wikiTitle_exactFirst() {
        val i = idx(Doc("1", "Race condition", "x"), Doc("2", "Notes", "see race condition writeup race"))
        assertEquals("1", i.query("[[Race Condition]]").first().doc.id)
        assertEquals("1", i.query("[[race condition]] race").first().doc.id)
    }

    @Test fun perf_5000docs_under500ms() {
        val i = SearchIndex()
        for (n in 0 until 5000) i.add(Doc("d$n", "title $n idor", "body text with words $n and some more filler content here", listOf("t${n % 20}")))
        val t0 = System.nanoTime()
        val r = i.query("idor filler", limit = 5000)
        val ms = (System.nanoTime() - t0) / 1_000_000
        assertEquals(5000, r.size)
        assertTrue("took $ms ms", ms < 500)
    }
}
