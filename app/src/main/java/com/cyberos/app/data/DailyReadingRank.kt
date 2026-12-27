package com.cyberos.app.data

/**
 * Daily Reading ranking, same shape as the Space daily list: one ranked
 * "today" list instead of storage order (Daily Brief) or date-only order
 * (Research). Pure logic, no Android, so it is unit-testable.
 *
 * Score /100 = importance 30 + source strength 25 + applicability 25
 *            + agentic 10 + recency 10.
 * Every point comes from a signal present in the item/source data
 * (category, vulnerabilityType, tags, title/summary keywords, source
 * trustLevel, publishedAt) — no invented reputation or engagement.
 *
 * Technical terms stay English in [RankedDailyReading.breakdown] and
 * [RankedDailyReading.reasons]; [RankedDailyReading.explanationAr] is the
 * Arabic explanation of why the item ranked where it did.
 */
data class DailyReadingScore(
    val importance: Int,
    val sourceStrength: Int,
    val applicability: Int,
    val agentic: Int,
    val recency: Int
) {
    val total: Int get() = importance + sourceStrength + applicability + agentic + recency

    /** English technical terms, shown verbatim in both languages. */
    fun breakdown(): String =
        "importance $importance/30 · source strength $sourceStrength/25 · " +
            "applicability $applicability/25 · agentic $agentic/10 · recency $recency/10"
}

data class RankedDailyReading(
    val item: ResearchItem,
    val rank: Int,
    val score: DailyReadingScore,
    /** English technical-term reasons, e.g. "Tier1 source", "RCE", "PoC". */
    val reasons: List<String>,
    /** Arabic explanation; technical terms inside it stay English. */
    val explanationAr: String
)

object DailyReadingRank {

    private const val DAY_MS = 24L * 3600_000L

    /** High-impact vulnerability classes (English terms, as stored). */
    private val HIGH_IMPACT = setOf(
        "RCE", "Auth", "Access Control", "SSRF", "SQLi", "OAuth", "JWT",
        "File Upload", "XXE", "Cloud Misconfig"
    )
    private val MEDIUM_IMPACT = setOf(
        "IDOR", "XSS", "Business Logic", "GraphQL", "API", "CSRF",
        "Info Disclosure", "Open Redirect"
    )

    private val IMPORTANCE_KEYWORDS = listOf(
        "critical", "account takeover", "auth bypass", "authentication bypass",
        "privilege escalation", "remote code execution", "zero-day", "0-day",
        "cve-", "chain", "bypass", "mass assignment", "idor", "bola"
    )

    private val APPLICABILITY_KEYWORDS = listOf(
        "writeup", "write-up", "how i found", "how i hacked", "poc",
        "proof of concept", "steps to reproduce", "disclosed", "bug bounty",
        "hackerone", "bugcrowd", "intigriti", "checklist", "methodology",
        "payload", "endpoint"
    )

    private val AGENTIC_KEYWORDS = listOf(
        "agentic", "agent", "llm", "prompt injection", "mcp",
        "tool use", "tool-use", "ai security", "jailbreak", "rag"
    )

    /** Strong research hosts, fallback when the item has no known source row. */
    private val STRONG_HOSTS = listOf(
        "portswigger.net", "blog.trailofbits.com", "labs.watchtowr.com",
        "projectdiscovery.io", "securitylabs.datadoghq.com",
        "blog.cloudflare.com", "labs.detectify.com", "blog.samcurry.net",
        "embracethered.com", "googleprojectzero.blogspot.com"
    )

    fun score(
        item: ResearchItem,
        source: ResearchSource?,
        nowMs: Long
    ): Pair<DailyReadingScore, List<String>> {
        val text = (item.title + " " + item.summary + " " +
            item.tags.joinToString(" ")).lowercase()
        val reasons = ArrayList<String>()

        // importance /30 — impact class first, then impact keywords.
        var importance = when (item.vulnerabilityType) {
            in HIGH_IMPACT -> { reasons.add(item.vulnerabilityType); 22 }
            in MEDIUM_IMPACT -> { reasons.add(item.vulnerabilityType); 15 }
            else -> 6
        }
        val kw = IMPORTANCE_KEYWORDS.count { text.contains(it) }
        if (kw > 0) {
            importance += minOf(8, kw * 4)
            reasons.add("high-impact signal")
        }
        if (item.category == "Vulnerabilities" || item.category == "Research") {
            importance += 2
        }
        importance = importance.coerceIn(0, 30)

        // source strength /25 — the source row's own trustLevel.
        val sourceStrength = when {
            source?.trustLevel == "Tier1" -> { reasons.add("Tier1 source"); 25 }
            source?.trustLevel == "Tier2" -> { reasons.add("Tier2 source"); 13 }
            source != null -> 8
            STRONG_HOSTS.any { item.link.lowercase().contains(it) } -> {
                reasons.add("strong research host"); 20
            }
            item.tags.contains("curated") -> { reasons.add("curated library"); 12 }
            else -> 5
        }

        // applicability /25 — can this be applied on a hunt today?
        var applicability = 0
        if (item.vulnerabilityType.isNotBlank() && item.vulnerabilityType != "Other") {
            applicability += 8
        }
        if (item.tags.contains("writeup") || item.category == "Bug Bounty") {
            applicability += 6
            reasons.add("writeup")
        }
        val appKw = APPLICABILITY_KEYWORDS.count { text.contains(it) }
        if (appKw > 0) {
            applicability += minOf(8, appKw * 3)
            if (text.contains("poc") || text.contains("proof of concept")) {
                reasons.add("PoC")
            }
        }
        if (item.summary.length >= 120) applicability += 3
        applicability = applicability.coerceIn(0, 25)

        // agentic /10 — AI/agent security relevance.
        var agentic = 0
        if (item.category == "AI Security") agentic += 6
        val agKw = AGENTIC_KEYWORDS.count { text.contains(it) }
        if (agKw > 0) {
            agentic += minOf(6, agKw * 3)
            reasons.add("agentic / LLM")
        }
        agentic = agentic.coerceIn(0, 10)

        // recency /10 — publishedAt, falling back to retrievedAt.
        val ts = if (item.publishedAt > 0L) item.publishedAt else item.retrievedAt
        val recency = when {
            ts <= 0L -> 1
            nowMs - ts <= DAY_MS -> { reasons.add("today"); 10 }
            nowMs - ts <= 3 * DAY_MS -> 8
            nowMs - ts <= 7 * DAY_MS -> 5
            nowMs - ts <= 30 * DAY_MS -> 2
            else -> 0
        }

        return DailyReadingScore(
            importance, sourceStrength, applicability, agentic, recency
        ) to reasons.distinct()
    }

    /** Arabic explanation; technical terms (Tier1, RCE, PoC, agentic) stay English. */
    fun explanationAr(score: DailyReadingScore, reasons: List<String>): String {
        val parts = ArrayList<String>()
        if (score.sourceStrength >= 20) parts.add("مصدر قوي (source strength عالي)")
        else if (score.sourceStrength >= 12) parts.add("مصدر متوسط القوة")
        if (score.importance >= 22) parts.add("الأهمية عالية لأن التأثير كبير")
        else if (score.importance >= 14) parts.add("أهمية متوسطة لعالية")
        if (score.applicability >= 16) parts.add("قابل للتطبيق مباشرة في الـ hunt")
        else if (score.applicability >= 8) parts.add("فيه جزء قابل للتطبيق")
        if (score.agentic > 0) parts.add("ليه علاقة بـ agentic / LLM security")
        when {
            score.recency >= 8 -> parts.add("جديد، يستاهل يبقى في قراءة النهاردة")
            score.recency >= 5 -> parts.add("لسه حديث نسبيًا")
            score.recency == 0 -> parts.add("قديم، فترتيبه نازل رغم قيمته")
        }
        if (parts.isEmpty()) parts.add("إشاراته ضعيفة مقارنة بباقي قائمة النهاردة")
        val terms = if (reasons.isEmpty()) "" else " (${reasons.joinToString(" · ")})"
        return parts.joinToString("، ") + terms
    }

    /**
     * Ranked today list. Fresh items (<=14 days, undated, or bookmarked)
     * are the pool; if that pool is thinner than [limit], older items fill
     * the rest by score so the list is never empty just because feeds are
     * quiet. Duplicates collapse by normalized link (title when no link),
     * keeping the higher-scored copy. Ties: newer first, then title.
     */
    fun rankToday(
        items: List<ResearchItem>,
        sources: List<ResearchSource> = emptyList(),
        nowMs: Long = System.currentTimeMillis(),
        limit: Int = 10
    ): List<RankedDailyReading> {
        if (items.isEmpty() || limit <= 0) return emptyList()
        val byId = sources.associateBy { it.id }

        val scored = items.map { item ->
            val (s, why) = score(item, byId[item.sourceId], nowMs)
            Triple(item, s, why)
        }
        val deduped = scored
            .groupBy { (item, _, _) ->
                item.link.trim().lowercase().removeSuffix("/")
                    .ifBlank { "title:" + item.title.trim().lowercase() }
            }
            .values.map { group -> group.maxByOrNull { it.second.total }!! }

        val order = compareByDescending<Triple<ResearchItem, DailyReadingScore, List<String>>> {
            it.second.total
        }.thenByDescending { it.first.publishedAt }
            .thenBy { it.first.title.lowercase() }

        fun isFresh(item: ResearchItem): Boolean {
            val ts = if (item.publishedAt > 0L) item.publishedAt else item.retrievedAt
            return item.bookmarked || ts <= 0L || nowMs - ts <= 14 * DAY_MS
        }

        val fresh = deduped.filter { isFresh(it.first) }.sortedWith(order)
        val older = deduped.filterNot { isFresh(it.first) }.sortedWith(order)
        val picked = (fresh + older).take(limit)

        return picked.mapIndexed { i, (item, s, why) ->
            RankedDailyReading(
                item = item,
                rank = i + 1,
                score = s,
                reasons = why,
                explanationAr = explanationAr(s, why)
            )
        }
    }
}
