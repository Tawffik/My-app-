package com.cyberos.app

import com.cyberos.app.data.*
import org.junit.Assert.*
import org.junit.Test
import java.io.File

class ResourcesTest {
    private val asset = File("src/main/assets/resources.json")

    @Test fun bundledAssetParsesWithAllEntries() {
        val s = ResourcesCodec.parse(asset.readText())
        assertTrue(s.entries.size >= 20)
        assertTrue(s.entries.all { BlogsLinksCodec.isSafeUrl(it.url) })
        assertEquals(s.entries.size, s.entries.map { it.url }.toSet().size)
    }
    @Test fun everyBundledEntryWasVerifiedAndHasSource() {
        val s = ResourcesCodec.parse(asset.readText())
        assertTrue(s.entries.all { ResourcesCodec.isVerified(it) && it.source.isNotBlank() && it.checked.isNotBlank() })
    }
    @Test fun unsafeAndDuplicateUrlsDropped() {
        val e = { u: String -> """{"id":"a","section":"Labs","title":"t","url":"$u","note":"","source":"s","status":200,"checked":"d"}""" }
        val s = ResourcesCodec.parse("""{"entries":[${e("http://x.com/a")},${e("javascript:alert(1)")},${e("https://x.com/a")},${e("https://x.com/a")}]}""")
        assertTrue(s.entries.none { it.url.startsWith("javascript") })
        assertEquals(s.entries.map { it.url }.toSet().size, s.entries.size)
    }
    @Test fun groupedFollowsSectionOrderAndUnverifiedSortLast() {
        val mk = { id: String, sec: String, st: Int -> ResourceEntry(id, sec, id, "https://a.com/$id", "", "s", st, "d") }
        val g = ResourcesCodec.grouped(listOf(mk("b", "Platforms", 200), mk("a", "Mine", 200), mk("z", "Zzz", 200), mk("x", "Platforms", 0), mk("c", "Platforms", 200)))
        assertEquals(listOf("Mine", "Platforms", "Zzz"), g.map { it.first })
        assertEquals(listOf("b", "c", "x"), g[1].second.map { it.id })
    }
    @Test fun badJsonEntriesWithoutTitleSkipped() {
        val s = ResourcesCodec.parse("""{"entries":[{"url":"https://a.com/","title":""},5]}""")
        assertTrue(s.entries.isEmpty())
    }
}
