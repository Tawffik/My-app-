package com.cyberos.app.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/**
 * Daily Idea Chaining: cluster synced research / writeups / tips by
 * mechanism and surface, then chain 2–3 complementary items into a ranked,
 * stored, testable hunt hypothesis for a named consumer cell.
 *
 * Deterministic and local: same items + same day + same history always
 * produce the same chains (no network, no LLM, no randomness). Every chain
 * carries hypothesis, consumer cell, falsifier, smallest test and a
 * duplicate note, so it can enter a hunt cell as-is or be killed cheaply.
 * Pure logic (except [IdeaChainStore]) so it is unit-testable.
 */
data class IdeaChain(
    /** Stable key: sorted item ids, e.g. "12+45+78". */
    val key: String,
    val dayKey: String,
    val rank: Int,
    /** 0..100, see [IdeaChaining] scoring. */
    val score: Int,
    val mechanism: String,
    val surface: String,
    val itemIds: List<Long>,
    val itemTitles: List<String>,
    val hypothesis: String,
    val hypothesisAr: String,
    /** Named consumer: the hunt cell that should pick this up. */
    val consumerCell: String,
    val falsifier: String,
    val smallestTest: String,
    val duplicateNote: String,
    val reasons: List<String>
)

object IdeaChaining {

    /** Mechanism taxonomy: label -> signals in vulnType/category/tags/text. */
    private val MECHANISMS: List<Pair<String, List<String>>> = listOf(
        "access-control" to listOf(
            "idor", "bola", "access control", "authorization", "authorisation",
            "privilege escalation", "tenant", "object level", "broken access"
        ),
        "auth-session" to listOf(
            "auth bypass", "authentication", "session", "jwt", "token",
            "password reset", "account takeover", "2fa", "mfa", "otp"
        ),
        "oauth-identity" to listOf(
            "oauth", "sso", "saml", "openid", "oidc", "identity provider"
        ),
        "injection" to listOf(
            "sqli", "sql injection", "nosql", "command injection", "ssti",
            "template injection", "xxe", "ldap injection", "injection"
        ),
        "ssrf-fetch" to listOf(
            "ssrf", "server-side request", "url fetch", "webhook fetch",
            "metadata endpoint", "internal service"
        ),
        "xss-rendering" to listOf(
            "xss", "cross-site scripting", "dom clobbering", "html injection",
            "sanitizer", "markdown rendering", "stored xss"
        ),
        "file-handling" to listOf(
            "file upload", "upload bypass", "path traversal", "lfi", "rfi",
            "zip slip", "archive extraction", "file read"
        ),
        "business-logic-state" to listOf(
            "business logic", "race condition", "state machine", "workflow bypass",
            "coupon", "price manipulation", "limit bypass", "replay"
        ),
        "cache-parser" to listOf(
            "cache poisoning", "cache deception", "request smuggling",
            "parser differential", "http desync", "cdn"
        ),
        "graphql-api" to listOf(
            "graphql", "mass assignment", "api abuse", "rate limit",
            "batching", "introspection"
        ),
        "llm-agent-tools" to listOf(
            "prompt injection", "llm", "agentic", "agent tool", "mcp",
            "tool use", "jailbreak", "rag poisoning"
        ),
        "csrf-cors" to listOf(
            "csrf", "cors", "cross-site request", "samesite", "clickjacking"
        ),
        "info-disclosure" to listOf(
            "info disclosure", "information disclosure", "data leak",
            "exposed", "debug endpoint", "source map"
        ),
        "open-redirect" to listOf("open redirect", "redirect bypass")
    )

    /** Surface taxonomy: where on a target the mechanism would be tried. */
    private val SURFACES: List<Pair<String, List<String>>> = listOf(
        "api" to listOf("api", "endpoint", "rest", "json"),
        "graphql" to listOf("graphql"),
        "upload-import" to listOf("upload", "import", "attachment", "csv import", "file"),
        "oauth-login" to listOf("oauth", "login", "sso", "sign in", "authentication"),
        "admin" to listOf("admin", "dashboard", "internal panel", "backoffice"),
        "billing" to listOf("billing", "payment", "checkout", "subscription", "invoice", "coupon"),
        "profile-account" to listOf("profile", "account settings", "user settings", "avatar"),
        "webhook-integration" to listOf("webhook", "integration", "callback", "third-party"),
        "export-report" to listOf("export", "report generation", "download", "pdf"),
        "search" to listOf("search", "filter", "query parameter"),
        "sharing-invite" to listOf("invite", "sharing", "share link", "team member", "workspace"),
        "mobile" to listOf("android", "ios", "mobile app", "deep link")
    )

    private fun textOf(item: ResearchItem): String =
        (item.title + " " + item.summary + " " + item.category + " " +
            item.vulnerabilityType + " " + item.tags.joinToString(" ")).lowercase()

    /** (mechanisms, surfaces) an item belongs to; empty = no chain signal. */
    fun classify(item: ResearchItem): Pair<Set<String>, Set<String>> {
        val text = textOf(item)
        val mechanisms = MECHANISMS.filter { (_, signals) ->
            signals.any { text.contains(it) }
        }.map { it.first }.toSet()
        val surfaces = SURFACES.filter { (_, signals) ->
            signals.any { text.contains(it) }
        }.map { it.first }.toSet()
        return mechanisms to surfaces
    }

    /** Cluster key "mechanism × surface" -> item ids (both signals required). */
    fun clusters(items: List<ResearchItem>): Map<String, List<Long>> {
        val out = sortedMapOf<String, MutableList<Long>>()
        for (item in items) {
            val (mechanisms, surfaces) = classify(item)
            for (m in mechanisms) for (s in surfaces) {
                out.getOrPut("$m × $s") { mutableListOf() }.add(item.id)
            }
        }
        return out.mapValues { it.value.distinct().sorted() }
    }

    /** Fingerprint of the synced pool; a sync that changes it refreshes chains. */
    fun fingerprint(items: List<ResearchItem>): String {
        var h = 1125899906842597L
        for (item in items.sortedBy { it.id }) {
            h = h * 31 + item.id
            h = h * 31 + item.retrievedAt
            h = h * 31 + item.title.hashCode()
        }
        return items.size.toString() + ":" + h.toString(16)
    }

    /** Daily auto-refresh: new day, or the synced pool changed. */
    fun shouldRefresh(
        storedDayKey: String?, storedFingerprint: String?,
        dayKey: String, items: List<ResearchItem>
    ): Boolean =
        storedDayKey != dayKey || storedFingerprint != fingerprint(items)

    private fun hostOf(link: String): String =
        link.lowercase().substringAfter("://", "").substringBefore("/")

    private fun titleTokens(title: String): Set<String> =
        title.lowercase().split(Regex("[^a-z0-9]+")).filter { it.length > 2 }.toSet()

    private fun nearDuplicate(a: ResearchItem, b: ResearchItem): Boolean {
        if (a.link.isNotBlank() && a.link.trim().lowercase().removeSuffix("/") ==
            b.link.trim().lowercase().removeSuffix("/")
        ) return true
        val ta = titleTokens(a.title); val tb = titleTokens(b.title)
        if (ta.isEmpty() || tb.isEmpty()) return false
        val jaccard = ta.intersect(tb).size.toDouble() / ta.union(tb).size
        return jaccard >= 0.8
    }

    private class Candidate(
        val items: List<ResearchItem>,
        val mechanism: String,
        val surface: String,
        val score: Int,
        val reasons: List<String>
    ) {
        val key: String get() = items.map { it.id }.sorted().joinToString("+")
    }

    /**
     * Generate today's ranked chains. [previous] is stored history from
     * earlier days: exact repeats are penalised and same mechanism×surface
     * chains are flagged in the duplicate note.
     */
    fun generate(
        items: List<ResearchItem>,
        sources: List<ResearchSource> = emptyList(),
        dayKey: String,
        nowMs: Long = System.currentTimeMillis(),
        limit: Int = 5,
        previous: List<IdeaChain> = emptyList()
    ): List<IdeaChain> {
        if (items.size < 2 || limit <= 0) return emptyList()
        val bySource = sources.associateBy { it.id }
        val dailyScore = items.associate {
            it.id to DailyReadingRank.score(it, bySource[it.sourceId], nowMs).first.total
        }
        // Pool: deduped, classifiable, strongest 60 — bounds pair search.
        val pool = items
            .groupBy {
                it.link.trim().lowercase().removeSuffix("/")
                    .ifBlank { "title:" + it.title.trim().lowercase() }
            }
            .values.map { group -> group.maxByOrNull { dailyScore[it.id] ?: 0 }!! }
            .filter { val (m, s) = classify(it); m.isNotEmpty() || s.isNotEmpty() }
            .sortedWith(
                compareByDescending<ResearchItem> { dailyScore[it.id] ?: 0 }
                    .thenBy { it.id }
            )
            .take(60)
        if (pool.size < 2) return emptyList()

        val classified = pool.associate { it.id to classify(it) }
        val previousKeys = previous.map { it.key }.toSet()

        fun candidate(group: List<ResearchItem>): Candidate? {
            val mechFreq = group.flatMap { classified[it.id]!!.first }
                .groupingBy { it }.eachCount()
            val surfFreq = group.flatMap { classified[it.id]!!.second }
                .groupingBy { it }.eachCount()
            val mechanism = mechFreq.entries
                .filter { it.value >= 2 }
                .sortedWith(compareByDescending<Map.Entry<String, Int>> { it.value }.thenBy { it.key })
                .firstOrNull()?.key ?: ""
            val surface = surfFreq.entries
                .filter { it.value >= 2 }
                .sortedWith(compareByDescending<Map.Entry<String, Int>> { it.value }.thenBy { it.key })
                .firstOrNull()?.key ?: ""
            if (mechanism.isEmpty() && surface.isEmpty()) return null

            val reasons = mutableListOf<String>()
            var score = 0
            if (mechanism.isNotEmpty()) { score += 25; reasons.add("shared mechanism: $mechanism") }
            if (surface.isNotEmpty()) { score += 20; reasons.add("shared surface: $surface") }
            val distinctVulns = group.map { it.vulnerabilityType }.filter { it.isNotBlank() }.distinct()
            val distinctMechs = group.flatMap { classified[it.id]!!.first }.distinct()
            if (distinctVulns.size >= 2 || distinctMechs.size >= 2) {
                score += 15; reasons.add("complementary primitives")
            }
            score += (group.sumOf { dailyScore[it.id] ?: 0 } / group.size) * 20 / 100
            val dayMs = 24L * 3600_000L
            if (group.any {
                    val ts = if (it.publishedAt > 0) it.publishedAt else it.retrievedAt
                    ts > 0 && nowMs - ts <= 7 * dayMs
                }
            ) { score += 10; reasons.add("fresh input (<=7d)") }
            if (group.map { hostOf(it.link) }.filter { it.isNotBlank() }.distinct().size >= 2) {
                score += 5; reasons.add("independent sources")
            } else if (group.size >= 2) {
                score -= 8; reasons.add("same host penalty")
            }
            val kinds = group.map {
                when {
                    it.tags.contains("writeup") || it.category == "Bug Bounty" -> "writeup"
                    it.category == "Tips" || it.tags.contains("tips") -> "tip"
                    else -> "research"
                }
            }.distinct()
            if (kinds.size >= 2) { score += 5; reasons.add("writeup/tip/research mix") }
            if (group.size == 3) { score += 5; reasons.add("3-item chain") }
            val key = group.map { it.id }.sorted().joinToString("+")
            if (key in previousKeys) { score -= 30; reasons.add("repeat of a stored chain") }
            return Candidate(
                group, mechanism.ifBlank { "mixed-mechanism" },
                surface.ifBlank { "mixed-surface" },
                score.coerceIn(0, 100), reasons
            )
        }

        val candidates = mutableListOf<Candidate>()
        for (i in pool.indices) for (j in i + 1 until pool.size) {
            val a = pool[i]; val b = pool[j]
            if (nearDuplicate(a, b)) continue
            val pair = candidate(listOf(a, b)) ?: continue
            candidates.add(pair)
            // Extend to a triple with the best compatible third item.
            val third = pool.filter { c ->
                c.id != a.id && c.id != b.id &&
                    !nearDuplicate(c, a) && !nearDuplicate(c, b)
            }.mapNotNull { c -> candidate(listOf(a, b, c)) }
                .maxWithOrNull(compareBy<Candidate> { it.score }.thenBy { it.key })
            if (third != null && third.score >= pair.score + 3) candidates.add(third)
        }

        // Greedy ranked selection, each item used once per day for diversity.
        val order = compareByDescending<Candidate> { it.score }
            .thenByDescending { it.items.size }.thenBy { it.key }
        val used = mutableSetOf<Long>()
        val picked = mutableListOf<Candidate>()
        for (c in candidates.sortedWith(order)) {
            if (picked.size >= limit) break
            if (c.items.any { it.id in used }) continue
            picked.add(c); used.addAll(c.items.map { it.id })
        }

        return picked.mapIndexed { idx, c ->
            toChain(c, dayKey, idx + 1, previous)
        }
    }

    private fun shortTitle(title: String): String =
        title.trim().ifBlank { "Untitled" }.take(90)

    private fun toChain(
        c: Candidate, dayKey: String, rank: Int, previous: List<IdeaChain>
    ): IdeaChain {
        val titles = c.items.map { shortTitle(it.title) }
        val chainText = titles.joinToString("  →  ")
        val hypothesis = "On a target exposing ${c.surface}, the ${c.mechanism} " +
            "primitive from \"${titles.first()}\" combined with " +
            titles.drop(1).joinToString(" + ") { "\"$it\"" } +
            " may reach a state neither item reaches alone (other tenant/object, " +
            "privileged action, or data outside the caller's scope). Chain: $chainText"
        val hypothesisAr = "فرضية قابلة للاختبار: دمج ${c.mechanism} على سطح " +
            "${c.surface} من العناصر دي ممكن يوصل لحالة أخطر من كل عنصر لوحده؛ " +
            "تتأكد أو تتنفي بأصغر اختبار تحت، على حساباتنا بس."
        val consumerCell = "hunt-cell/$dayKey/${c.mechanism}-${c.surface}"
        val falsifier = "Falsified if, with own A/B accounts and a canary object, " +
            "the combined steps behave exactly like the single-primitive control " +
            "(same status/body/owner) on 2 fresh objects — then close NEGATIVE " +
            "and backlink the verdict to this chain key ${c.key}."
        val smallestTest = "Smallest test (own accounts/canary only, in scope): " +
            "1) control: A performs the ${c.surface} action on A's own object; " +
            "2) attack: A repeats it with B's object id/state from the chained " +
            "primitive; 3) negative: random non-existent id; 4) fresh: new object, " +
            "repeat attack. Record status + owner fields for all four arms."
        val sameCluster = previous.filter {
            it.mechanism == c.mechanism && it.surface == c.surface
        }
        val duplicateNote = when {
            previous.any { it.key == c.key } ->
                "Duplicate risk HIGH: identical chain already stored " +
                    "(${previous.first { it.key == c.key }.dayKey}); only rerun on a " +
                    "new target/sibling, check the program duplicate floor first."
            sameCluster.isNotEmpty() ->
                "Duplicate risk MEDIUM: ${sameCluster.size} stored chain(s) share " +
                    "${c.mechanism} × ${c.surface} (latest ${sameCluster.maxOf { it.dayKey }}); " +
                    "different items, but check disclosed/duplicate floor before filing."
            else ->
                "Duplicate risk LOW locally: no stored chain shares " +
                    "${c.mechanism} × ${c.surface} in history; still check the " +
                    "program's disclosed reports / duplicate floor before filing."
        }
        return IdeaChain(
            key = c.key, dayKey = dayKey, rank = rank, score = c.score,
            mechanism = c.mechanism, surface = c.surface,
            itemIds = c.items.map { it.id }, itemTitles = titles,
            hypothesis = hypothesis, hypothesisAr = hypothesisAr,
            consumerCell = consumerCell, falsifier = falsifier,
            smallestTest = smallestTest, duplicateNote = duplicateNote,
            reasons = c.reasons
        )
    }

    fun encode(chains: List<IdeaChain>): String {
        val a = JSONArray()
        chains.forEach { c ->
            a.put(JSONObject().apply {
                put("key", c.key); put("dayKey", c.dayKey); put("rank", c.rank)
                put("score", c.score); put("mechanism", c.mechanism)
                put("surface", c.surface)
                put("itemIds", JSONArray(c.itemIds))
                put("itemTitles", JSONArray(c.itemTitles))
                put("hypothesis", c.hypothesis); put("hypothesisAr", c.hypothesisAr)
                put("consumerCell", c.consumerCell); put("falsifier", c.falsifier)
                put("smallestTest", c.smallestTest)
                put("duplicateNote", c.duplicateNote)
                put("reasons", JSONArray(c.reasons))
            })
        }
        return a.toString()
    }

    fun decode(raw: String?): List<IdeaChain> {
        if (raw.isNullOrBlank()) return emptyList()
        return try {
            val a = JSONArray(raw)
            (0 until a.length()).map { i ->
                val o = a.getJSONObject(i)
                fun strings(name: String): List<String> {
                    val arr = o.optJSONArray(name) ?: return emptyList()
                    return (0 until arr.length()).map { arr.optString(it) }
                }
                val ids = o.optJSONArray("itemIds")
                IdeaChain(
                    key = o.optString("key"), dayKey = o.optString("dayKey"),
                    rank = o.optInt("rank"), score = o.optInt("score"),
                    mechanism = o.optString("mechanism"),
                    surface = o.optString("surface"),
                    itemIds = if (ids == null) emptyList()
                        else (0 until ids.length()).map { ids.optLong(it) },
                    itemTitles = strings("itemTitles"),
                    hypothesis = o.optString("hypothesis"),
                    hypothesisAr = o.optString("hypothesisAr"),
                    consumerCell = o.optString("consumerCell"),
                    falsifier = o.optString("falsifier"),
                    smallestTest = o.optString("smallestTest"),
                    duplicateNote = o.optString("duplicateNote"),
                    reasons = strings("reasons")
                )
            }
        } catch (_: Exception) {
            emptyList()
        }
    }
}

/**
 * Stored chains + history (SharedPreferences). Today's chains survive
 * restarts; history (last ~14 days of chains) feeds novelty/duplicate
 * checks. Refresh is driven by [IdeaChaining.shouldRefresh].
 */
class IdeaChainStore(context: Context) {
    private val prefs =
        context.getSharedPreferences("idea_chains", Context.MODE_PRIVATE)

    fun storedDayKey(): String? = prefs.getString("day", null)
    fun storedFingerprint(): String? = prefs.getString("fingerprint", null)
    fun today(): List<IdeaChain> = IdeaChaining.decode(prefs.getString("today", null))
    fun history(): List<IdeaChain> =
        IdeaChaining.decode(prefs.getString("history", null))

    fun save(dayKey: String, fingerprint: String, chains: List<IdeaChain>) {
        val history = (history().filter { it.dayKey != dayKey } + chains)
            .sortedWith(compareBy<IdeaChain> { it.dayKey }.thenBy { it.rank })
            .takeLast(70)
        prefs.edit()
            .putString("day", dayKey)
            .putString("fingerprint", fingerprint)
            .putString("today", IdeaChaining.encode(chains))
            .putString("history", IdeaChaining.encode(history))
            .apply()
    }
}
