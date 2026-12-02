package com.cyberos.app

import com.cyberos.app.data.*
import org.junit.Assert.*
import org.junit.Test
import java.io.File

class ResourcesTest {
    private val asset = File("src/main/assets/resources.json")

    @Test fun bundledAssetParsesWithAllEntries() {
        val s = ResourcesCodec.parse(asset.readText())
        assertTrue(s.entries.size >= 150)
        assertTrue(s.entries.all { BlogsLinksCodec.isSafeUrl(it.url) })
        assertEquals(s.entries.size, s.entries.map { it.url }.toSet().size)
    }
    @Test fun everyBundledEntryWasVerifiedAndHasSource() {
        val s = ResourcesCodec.parse(asset.readText())
        assertTrue(s.entries.all { (ResourcesCodec.isVerified(it) || ResourcesCodec.needsBrowser(it)) && it.source.isNotBlank() && it.checked.isNotBlank() })
        assertTrue(s.entries.none { it.status == "dead" || it.status == "unreachable" || it.status == "down" })
        assertTrue(s.entries.all { e -> s.sections.any { it.id == e.section } })
    }
    @Test fun unsafeAndDuplicateUrlsDropped() {
        val e = { u: String -> """{"id":"a","section":"x","title":"t","url":"$u","note":"","source":"s","status":"ok","http":"200","checked":"d"}""" }
        val s = ResourcesCodec.parse("""{"entries":[${e("http://x.com/a")},${e("javascript:alert(1)")},${e("https://x.com/a")},${e("https://x.com/a")}]}""")
        assertTrue(s.entries.none { it.url.startsWith("javascript") })
        assertEquals(s.entries.map { it.url }.toSet().size, s.entries.size)
    }
    @Test fun groupedFollowsSectionOrderAndBlockedSortLast() {
        val mk = { id: String, sec: String, st: String -> ResourceEntry(id, sec, id, "https://a.com/$id", "", "s", st, "200", "d") }
        val secs = listOf(ResourceSection("m", "Mine"), ResourceSection("p", "Platforms"))
        val g = ResourcesCodec.grouped(listOf(mk("b", "p", "ok"), mk("a", "m", "ok"), mk("z", "zz", "ok"), mk("x", "p", "blocked"), mk("c", "p", "ok")), secs)
        assertEquals(listOf("m", "p", "zz"), g.map { it.first })
        assertEquals("Platforms", g[1].second)
        assertEquals(listOf("b", "c", "x"), g[1].third.map { it.id })
    }
    @Test fun blockedAndAuthWallFlaggedNotVerified() {
        val e = ResourceEntry("i", "s", "t", "https://a.com/", "", "s", "blocked", "403", "d")
        assertFalse(ResourcesCodec.isVerified(e)); assertTrue(ResourcesCodec.needsBrowser(e))
        assertTrue(ResourcesCodec.needsBrowser(e.copy(status = "auth-wall")))
    }
    @Test fun badJsonEntriesWithoutTitleSkipped() {
        val s = ResourcesCodec.parse("""{"entries":[{"url":"https://a.com/","title":""},5]}""")
        assertTrue(s.entries.isEmpty())
    }
}
