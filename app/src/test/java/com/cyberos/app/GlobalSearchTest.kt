package com.cyberos.app

import com.cyberos.app.data.*
import com.cyberos.app.methodology.Methodology
import com.cyberos.app.methodology.MethodologyStep
import org.junit.Assert.*
import org.junit.Test

class GlobalSearchTest {
    private val n = listOf(Note(1, "OAuth r", "t"))
    private val t = listOf(Task(2, "JWT", "", "TODO", "HIGH", null, null))
    private val p = listOf(Project(3, "bounty", "x"))
    private val m = listOf(Methodology(4, "api", listOf(MethodologyStep(10, "idor", false))))

    @Test fun topic() { assertTrue(GlobalSearch.search("oauth", n, t, p, m).any { it.kind == "topic" }) }
    @Test fun note() { assertTrue(GlobalSearch.search("t", n, t, p, m).any { it.kind == "note" }) }
    @Test fun task() { assertTrue(GlobalSearch.search("jwt", n, t, p, m).any { it.kind == "task" }) }
    @Test fun project() { assertTrue(GlobalSearch.search("bounty", n, t, p, m).any { it.kind == "project" }) }
    @Test fun meth() { assertTrue(GlobalSearch.search("idor", n, t, p, m).any { it.kind == "methodology" }) }
    @Test fun empty() { assertEquals(0, GlobalSearch.search("  ", n, t, p, m).size) }

    private val r = listOf(
        ResearchItem(5, 1, "SSRF writeup", "https://x.example/a", category = "Bug Bounty", vulnerabilityType = "SSRF"),
        ResearchItem(6, 1, "SSRF pinned", "https://x.example/b", bookmarked = true)
    )
    private val l = listOf(BlogLinkEntry("l1", BlogLinkKind.BLOG, false, "PortSwigger SSRF", "https://portswigger.net/ssrf", "Web", "PortSwigger", "high", "server side", "2026"))
    private val res = listOf(ResourceEntry("r1", "tools", "Burp Suite", "https://portswigger.net/burp", "proxy", "official", "ok", "200", "2026-12-28"))

    @Test fun researchByVulnTypeBookmarkedFirst() {
        val hits = GlobalSearch.search("ssrf", n, t, p, m, r, l, res).filter { it.kind == "research" }
        assertEquals(listOf("6", "5"), hits.map { it.ref })
    }
    @Test fun linkCarriesUrlRef() {
        val hit = GlobalSearch.search("portswigger", n, t, p, m, r, l, res).first { it.kind == "link" }
        assertEquals("https://portswigger.net/ssrf", hit.ref)
    }
    @Test fun resourceByNote() {
        assertTrue(GlobalSearch.search("proxy", n, t, p, m, r, l, res).any { it.kind == "resource" })
    }
    @Test fun newSourcesDefaultEmptyBackCompat() {
        assertTrue(GlobalSearch.search("ssrf", n, t, p, m).none { it.kind in setOf("research", "link", "resource") })
    }
}
