package com.cyberos.app

import com.cyberos.app.data.*
import org.junit.Assert.*
import org.junit.Test
import java.io.File

class BlogsLinksTest {

    private val asset = File("src/main/assets/blogs_links.json")

    private fun entry(kind: String, title: String, url: String, extra: String = "") =
        """{"id":"x","kind":"$kind","own":false,"title":"$title","url":"$url","category":"","source":"","priority":"A","summary":""$extra}"""

    private fun doc(vararg e: String) = """{"schema":1,"source":"Notion","generatedAt":"2026-11-29","entries":[${e.joinToString(",")}]}"""

    @Test
    fun `unsafe schemes are dropped`() {
        val s = BlogsLinksCodec.parse(
            doc(
                entry("link", "ok", "https://example.com/a"),
                entry("link", "js", "javascript:alert(1)"),
                entry("link", "intent", "intent://x#Intent;end"),
                entry("link", "file", "file:///etc/passwd"),
                entry("link", "data", "data:text/html,hi"),
                entry("link", "space", "https://exa mple.com")
            )
        )
        assertEquals(listOf("ok"), s.entries.map { it.title })
    }

    @Test
    fun `duplicates blank titles and bad rows are skipped, parse never throws on missing fields`() {
        val s = BlogsLinksCodec.parse(
            doc(
                entry("blog", "a", "https://example.com/p"),
                entry("blog", "a again", "https://EXAMPLE.com/p/"),
                entry("link", " ", "https://example.com/q"),
                "{}", "42"
            )
        )
        assertEquals(1, s.entries.size)
        assertEquals(BlogLinkKind.BLOG, s.entries[0].kind)
        assertTrue(BlogsLinksCodec.parse("""{"schema":1}""").entries.isEmpty())
    }

    @Test
    fun `filter by kind query and priority`() {
        val s = BlogsLinksCodec.parse(
            doc(
                entry("blog", "SSRF in cloud", "https://a.example/x"),
                entry("link", "OSINT toolkit", "https://b.example/y"),
                entry("blog", "Zero Track", "https://c.example/z")
            )
        )
        assertEquals(2, BlogsLinksFilter.apply(s.entries, BlogLinkKind.BLOG).size)
        assertEquals(listOf("OSINT toolkit"), BlogsLinksFilter.apply(s.entries, query = "osint").map { it.title })
        assertEquals(0, BlogsLinksFilter.apply(s.entries, priority = "S").size)
        assertEquals("b.example", BlogsLinksFilter.host("https://www.b.example/y?q=1"))
    }

    @Test
    fun `bundled Notion snapshot is well formed`() {
        assertTrue("asset missing: ${asset.absolutePath}", asset.exists())
        val raw = asset.readText()
        val s = BlogsLinksCodec.parse(raw)
        // the codec must not have dropped anything the exporter wrote
        val written = org.json.JSONObject(raw).getJSONArray("entries").length()
        assertEquals("codec dropped rows from the shipped snapshot", written, s.entries.size)
        assertTrue(s.entries.size >= 100)
        assertTrue(s.entries.any { it.kind == BlogLinkKind.BLOG })
        assertTrue(s.entries.any { it.kind == BlogLinkKind.LINK })
        assertTrue("own blog first", s.entries.first().own)
        assertTrue(s.entries.all { BlogsLinksCodec.isSafeUrl(it.url) })
        assertEquals(s.entries.size, s.entries.map { it.url.lowercase().removeSuffix("/") }.toSet().size)
    }

    @Test
    fun `snapshot carries no secrets or tracking params`() {
        val raw = asset.readText()
        assertFalse(Regex("secret_[A-Za-z0-9]{20,}|ntn_[A-Za-z0-9]{20,}|ghp_[A-Za-z0-9]{20,}").containsMatchIn(raw))
        assertFalse(raw.contains("utm_source"))
        assertFalse(raw.contains("fbclid"))
    }
}

class BlogsLinksRankTest {
    private fun e(id: String, prio: String, own: Boolean = false, kind: BlogLinkKind = BlogLinkKind.BLOG, pub: String = "", sum: String = "") =
        BlogLinkEntry(id, kind, own, id, "https://x.example/$id", "", "", prio, sum, pub)

    @Test fun `tier dominates, own post and recency break ties, reasons are listed`() {
        val r = BlogsLinksRank.rank(listOf(e("b", "B", pub = "2026-01-01"), e("s", "S"), e("a-own", "A", own = true), e("a", "A")), 2026)
        assertEquals(listOf("s", "a-own", "a", "b"), r.map { it.entry.id })
        assertEquals(listOf(1, 2, 3, 4), r.map { it.rank })
        assertTrue(r[1].reasons.contains("your own post"))
        assertTrue(r[0].reasons.contains("Notion tier S"))
    }

    @Test fun `ranking is deterministic and total over all entries`() {
        val l = (1..50).map { e("e$it", listOf("S", "A", "B", "")[it % 4], pub = "202${it % 7}-01-01") }
        val a = BlogsLinksRank.rank(l, 2026); val b = BlogsLinksRank.rank(l.reversed(), 2026)
        assertEquals(a.map { it.entry.id }, b.map { it.entry.id })
        assertEquals(50, a.size)
    }
}
