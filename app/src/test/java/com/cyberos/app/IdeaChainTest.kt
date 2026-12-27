package com.cyberos.app

import com.cyberos.app.data.*
import org.junit.Assert.*
import org.junit.Test

class IdeaChainTest {

    private val now = 1_800_000_000_000L
    private val day = 24L * 3600_000L

    private fun item(
        id: Long, title: String, vuln: String = "", summary: String = "",
        category: String = "Bug Bounty", tags: List<String> = listOf("writeup"),
        publishedAt: Long = now, link: String = "https://host$id.example.com/$id"
    ) = ResearchItem(
        id = id, sourceId = 0L, title = title, link = link, summary = summary,
        category = category, tags = tags, vulnerabilityType = vuln,
        publishedAt = publishedAt, retrievedAt = publishedAt
    )

    private val pool = listOf(
        item(1, "IDOR in workspace invite API lets member read other tenant objects",
            vuln = "IDOR", summary = "Broken access control on the invite endpoint, PoC steps to reproduce."),
        item(2, "Mass assignment on profile API escalates member to admin",
            vuln = "API", summary = "GraphQL and REST api mass assignment writeup with payload."),
        item(3, "Stored XSS via avatar upload markdown rendering",
            vuln = "XSS", summary = "File upload then stored xss in profile rendering, disclosed writeup."),
        item(4, "SSRF through webhook integration URL fetch to metadata endpoint",
            vuln = "SSRF", summary = "Webhook callback fetches attacker URL, internal service reached."),
        item(5, "OAuth redirect bypass on login steals authorization code",
            vuln = "OAuth", summary = "Open redirect in oauth login flow, account takeover chain."),
        item(6, "Race condition coupon reuse at checkout billing",
            vuln = "Business Logic", summary = "Business logic race condition, coupon limit bypass at payment."),
        item(7, "Tip: check export report download for IDOR object level checks",
            vuln = "IDOR", category = "Tips", tags = listOf("tips"),
            summary = "Export endpoint missing authorization on report id."),
        item(8, "Prompt injection in LLM agent tool use exfiltrates workspace data",
            vuln = "", category = "AI Security",
            summary = "Agentic prompt injection, MCP tool use, rag poisoning writeup.")
    )

    @Test
    fun `classify and cluster by mechanism and surface`() {
        val (mechanisms, surfaces) = IdeaChaining.classify(pool[0])
        assertTrue(mechanisms.contains("access-control"))
        assertTrue(surfaces.contains("sharing-invite"))
        val clusters = IdeaChaining.clusters(pool)
        assertTrue(clusters.keys.any { it.startsWith("access-control ×") })
        assertTrue(clusters.values.all { it == it.sorted() })
    }

    @Test
    fun `chains are 2 to 3 items ranked with hypothesis consumer falsifier smallest test duplicate note`() {
        val chains = IdeaChaining.generate(pool, dayKey = "2026-12-27", nowMs = now)
        assertTrue("expected chains, got $chains", chains.isNotEmpty())
        assertEquals((1..chains.size).toList(), chains.map { it.rank })
        assertEquals(chains.map { it.score }.sortedDescending(), chains.map { it.score })
        for (c in chains) {
            assertTrue(c.itemIds.size in 2..3)
            assertEquals(c.itemIds.size, c.itemTitles.size)
            assertTrue(c.hypothesis.isNotBlank())
            assertTrue(c.hypothesisAr.isNotBlank())
            assertTrue(c.consumerCell.startsWith("hunt-cell/2026-12-27/"))
            assertTrue(c.falsifier.contains("Falsified if"))
            assertTrue(c.smallestTest.contains("own accounts"))
            assertTrue(c.duplicateNote.contains("Duplicate risk"))
            assertTrue(c.score in 0..100)
        }
        // No item reused across today's chains.
        val allIds = chains.flatMap { it.itemIds }
        assertEquals(allIds.size, allIds.distinct().size)
    }

    @Test
    fun `generation is deterministic regardless of input order`() {
        val a = IdeaChaining.generate(pool, dayKey = "2026-12-27", nowMs = now)
        val b = IdeaChaining.generate(pool.reversed(), dayKey = "2026-12-27", nowMs = now)
        assertEquals(a.map { it.key to it.score }, b.map { it.key to it.score })
        assertEquals(a, b)
    }

    @Test
    fun `stored repeat is penalised and flagged high duplicate risk`() {
        val first = IdeaChaining.generate(pool, dayKey = "2026-12-26", nowMs = now - day)
        assertTrue(first.isNotEmpty())
        val next = IdeaChaining.generate(
            pool, dayKey = "2026-12-27", nowMs = now, previous = first
        )
        // Same pool next day must not simply repeat yesterday's top chain first.
        assertNotEquals(first.first().key, next.firstOrNull()?.key)
        val repeated = next.filter { c -> first.any { it.key == c.key } }
        for (c in repeated) {
            assertTrue(c.duplicateNote.contains("HIGH"))
            val before = first.first { it.key == c.key }
            assertTrue("repeat score ${c.score} !< ${before.score}", c.score < before.score)
        }
    }

    @Test
    fun `unrelated or tiny pools produce no chains`() {
        assertTrue(IdeaChaining.generate(emptyList(), dayKey = "2026-12-27", nowMs = now).isEmpty())
        assertTrue(IdeaChaining.generate(listOf(pool[0]), dayKey = "2026-12-27", nowMs = now).isEmpty())
        val unrelated = listOf(
            item(11, "Cooking recipes for winter soups", category = "General", tags = emptyList()),
            item(12, "Gardening tips for tomato plants", category = "General", tags = emptyList())
        )
        assertTrue(IdeaChaining.generate(unrelated, dayKey = "2026-12-27", nowMs = now).isEmpty())
    }

    @Test
    fun `near duplicate items are never chained together`() {
        val dupes = listOf(
            item(21, "IDOR in workspace invite API read other tenant", vuln = "IDOR",
                link = "https://a.example.com/x"),
            item(22, "IDOR in workspace invite API read other tenant", vuln = "IDOR",
                link = "https://a.example.com/x")
        )
        assertTrue(IdeaChaining.generate(dupes, dayKey = "2026-12-27", nowMs = now).isEmpty())
    }

    @Test
    fun `daily auto refresh on new day or changed pool only`() {
        val fp = IdeaChaining.fingerprint(pool)
        assertFalse(IdeaChaining.shouldRefresh("2026-12-27", fp, "2026-12-27", pool))
        assertTrue(IdeaChaining.shouldRefresh("2026-12-26", fp, "2026-12-27", pool))
        assertTrue(IdeaChaining.shouldRefresh("2026-12-27", fp, "2026-12-27", pool + pool[0].copy(id = 99)))
        assertTrue(IdeaChaining.shouldRefresh(null, null, "2026-12-27", pool))
        // Order of the synced pool does not change the fingerprint.
        assertEquals(fp, IdeaChaining.fingerprint(pool.reversed()))
    }

    @Test
    fun `encode decode round trip preserves stored chains`() {
        val chains = IdeaChaining.generate(pool, dayKey = "2026-12-27", nowMs = now)
        assertEquals(chains, IdeaChaining.decode(IdeaChaining.encode(chains)))
        assertTrue(IdeaChaining.decode(null).isEmpty())
        assertTrue(IdeaChaining.decode("not json").isEmpty())
    }
}
