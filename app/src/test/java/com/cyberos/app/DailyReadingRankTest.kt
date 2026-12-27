package com.cyberos.app

import com.cyberos.app.data.*
import org.junit.Assert.*
import org.junit.Test

class DailyReadingRankTest {

    private val now = 1_800_000_000_000L
    private val day = 24L * 3600_000L

    private fun item(
        id: Long,
        title: String,
        sourceId: Long = 0L,
        category: String = "Bug Bounty",
        vuln: String = "",
        summary: String = "",
        tags: List<String> = emptyList(),
        publishedAt: Long = now,
        link: String = "https://example.com/$id",
        bookmarked: Boolean = false
    ) = ResearchItem(
        id = id, sourceId = sourceId, title = title, link = link,
        summary = summary, category = category, tags = tags,
        vulnerabilityType = vuln, publishedAt = publishedAt,
        retrievedAt = publishedAt, bookmarked = bookmarked
    )

    private val tier1 = ResearchSource(21, "Trail of Bits Blog", "https://blog.trailofbits.com/feed/", trustLevel = "Tier1", category = "Research")
    private val tier2 = ResearchSource(28, "Medium @0xNotNull", "https://medium.com/feed/@0xNotNull", trustLevel = "Tier2", category = "Bug Bounty")

    @Test
    fun `score is importance plus source strength plus applicability plus agentic plus recency`() {
        val strong = item(
            1, "Agentic LLM prompt injection to RCE — writeup with PoC",
            sourceId = 21, category = "AI Security", vuln = "RCE",
            summary = "How I found a critical account takeover chain. " +
                "Steps to reproduce with payload and endpoint details for the bug bounty program, disclosed on HackerOne.",
            tags = listOf("writeup")
        )
        val (score, reasons) = DailyReadingRank.score(strong, tier1, now)
        assertEquals(
            score.importance + score.sourceStrength + score.applicability +
                score.agentic + score.recency,
            score.total
        )
        assertTrue("importance ${score.importance}", score.importance >= 22)
        assertEquals(25, score.sourceStrength)
        assertTrue("applicability ${score.applicability}", score.applicability >= 16)
        assertEquals(10, score.agentic)
        assertEquals(10, score.recency)
        assertTrue(reasons.contains("Tier1 source"))
        assertTrue(reasons.contains("RCE"))
        // Technical terms stay English in the breakdown.
        val breakdown = score.breakdown()
        assertTrue(breakdown.contains("importance"))
        assertTrue(breakdown.contains("source strength"))
        assertTrue(breakdown.contains("applicability"))
        assertTrue(breakdown.contains("agentic"))
        assertTrue(breakdown.contains("recency"))
        // Arabic explanation, English technical terms inside it.
        val ar = DailyReadingRank.explanationAr(score, reasons)
        assertTrue(ar.any { it in '؀'..'ۿ' })
        assertTrue(ar.contains("Tier1"))
        assertTrue(ar.contains("agentic"))
    }

    @Test
    fun `tier1 fresh applicable beats tier2 old generic`() {
        val fresh = item(1, "SSRF writeup PoC", sourceId = 21, vuln = "SSRF",
            summary = "How I found SSRF, steps to reproduce, disclosed bug bounty.",
            tags = listOf("writeup"), publishedAt = now - day)
        val old = item(2, "Some general security thoughts", sourceId = 28,
            category = "General", publishedAt = now - 90 * day)
        val ranked = DailyReadingRank.rankToday(listOf(old, fresh), listOf(tier1, tier2), now)
        assertEquals(listOf(1L, 2L), ranked.map { it.item.id })
        assertEquals(listOf(1, 2), ranked.map { it.rank })
        assertTrue(ranked[0].score.total > ranked[1].score.total)
    }

    @Test
    fun `recency decays and unknown date is not punished as old`() {
        fun recency(ts: Long) =
            DailyReadingRank.score(item(1, "x", publishedAt = ts), null, now).first.recency
        assertEquals(10, recency(now))
        assertEquals(8, recency(now - 2 * day))
        assertEquals(5, recency(now - 6 * day))
        assertEquals(2, recency(now - 20 * day))
        assertEquals(0, recency(now - 60 * day))
        assertEquals(1, recency(0L))
    }

    @Test
    fun `duplicates collapse by link keeping higher score, limit respected`() {
        val a = item(1, "IDOR writeup", sourceId = 28, vuln = "IDOR", link = "https://example.com/post/")
        val dup = item(2, "IDOR writeup copy", sourceId = 21, vuln = "IDOR", link = "https://EXAMPLE.com/post")
        val other = item(3, "XSS notes", sourceId = 28, vuln = "XSS")
        val ranked = DailyReadingRank.rankToday(listOf(a, dup, other), listOf(tier1, tier2), now, limit = 10)
        assertEquals(2, ranked.size)
        assertEquals("higher-scored copy kept", 2L, ranked.first { it.item.link.contains("post", true) }.item.id)
        assertEquals(1, DailyReadingRank.rankToday(listOf(a, other), listOf(tier2), now, limit = 1).size)
        assertTrue(DailyReadingRank.rankToday(emptyList(), emptyList(), now).isEmpty())
    }

    @Test
    fun `fresh pool first, older fills only when fresh is thin`() {
        val freshWeak = item(1, "General note", category = "General", publishedAt = now)
        val oldStrong = item(2, "RCE writeup PoC disclosed", sourceId = 21, vuln = "RCE",
            summary = "How I found critical RCE. Steps to reproduce, payload, endpoint, bug bounty disclosed.",
            tags = listOf("writeup"), publishedAt = now - 60 * day)
        // limit 1: fresh pool wins the single slot even though old scores higher.
        val one = DailyReadingRank.rankToday(listOf(oldStrong, freshWeak), listOf(tier1), now, limit = 1)
        assertEquals(listOf(1L), one.map { it.item.id })
        // limit 10: older fills the rest so the list is never empty.
        val both = DailyReadingRank.rankToday(listOf(oldStrong, freshWeak), listOf(tier1), now, limit = 10)
        assertEquals(listOf(1L, 2L), both.map { it.item.id })
    }

    @Test
    fun `queue order frozen for the day, progress resume and read next`() {
        val items = (1L..4L).map { item(it, "Post $it", vuln = "IDOR") }
        val ranked = DailyReadingRank.rankToday(items, emptyList(), now)
        // Snapshot says study order is 3,1,2,4 even if ranking changed.
        val plan = DailyReadingQueue.plan(
            ranked = ranked,
            snapshotIds = listOf(3L, 1L, 2L, 4L),
            doneIds = setOf(3L),
            lastOpenedId = 1L
        )
        assertEquals(listOf(3L, 1L, 2L, 4L), plan.ordered.map { it.item.id })
        assertEquals(listOf(1, 2, 3, 4), plan.ordered.map { it.rank })
        assertEquals(1, plan.doneCount)
        assertEquals(4, plan.total)
        assertEquals(25, plan.percent)
        assertEquals("resume last opened unfinished", 1L, plan.resume?.item?.id)
        assertEquals("read next after resume", 2L, plan.readNext?.item?.id)
    }

    @Test
    fun `resume falls to first undone when last opened is done, all done gives nulls`() {
        val items = (1L..3L).map { item(it, "Post $it") }
        val ranked = DailyReadingRank.rankToday(items, emptyList(), now)
        val plan = DailyReadingQueue.plan(ranked, emptyList(), setOf(1L), lastOpenedId = 1L)
        assertEquals(2L, plan.resume?.item?.id)
        assertEquals(3L, plan.readNext?.item?.id)

        val done = DailyReadingQueue.plan(ranked, emptyList(), setOf(1L, 2L, 3L), lastOpenedId = 2L)
        assertNull(done.resume)
        assertNull(done.readNext)
        assertEquals(100, done.percent)
    }

    @Test
    fun `vanished snapshot items are replaced by new ranked fill`() {
        val items = (1L..3L).map { item(it, "Post $it") }
        val ranked = DailyReadingRank.rankToday(items, emptyList(), now, limit = 2)
        val plan = DailyReadingQueue.plan(ranked, listOf(99L, 2L), emptySet(), lastOpenedId = 0L)
        assertEquals(2, plan.total)
        assertEquals("snapshot survivor keeps first position", 2L, plan.ordered[0].item.id)
    }

    @Test
    fun `id codec and reading options fall back safely`() {
        assertEquals(listOf(3L, 1L, 2L), DailyReadingQueue.decodeIds("3,1,2,2,0,-5,junk"))
        assertEquals(emptyList<Long>(), DailyReadingQueue.decodeIds(null))
        assertEquals("3,1,2", DailyReadingQueue.encodeIds(listOf(3L, 1L, 2L)))
        assertEquals(ReadingLighting.SOFT_DARK, ReadingLighting.fromName("nope"))
        assertEquals(ReadingLighting.SEPIA, ReadingLighting.fromName("SEPIA"))
        assertEquals(ReadingTextSize.COMFORTABLE, ReadingTextSize.fromName(null))
        assertTrue(ReadingTextSize.EXTRA_LARGE.fontSp > ReadingTextSize.COMFORTABLE.fontSp)
        assertTrue(ReadingTextSize.COMFORTABLE.lineSp > ReadingTextSize.COMFORTABLE.fontSp)
    }
}
