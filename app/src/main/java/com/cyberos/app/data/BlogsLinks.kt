package com.cyberos.app.data

import android.content.Context
import org.json.JSONObject

enum class BlogLinkKind { BLOG, LINK }

data class BlogLinkEntry(
    val id: String,
    val kind: BlogLinkKind,
    val own: Boolean,
    val title: String,
    val url: String,
    val category: String,
    val source: String,
    val priority: String,
    val summary: String,
    val published: String
)

data class BlogsLinksSnapshot(
    val source: String,
    val generatedAt: String,
    val entries: List<BlogLinkEntry>
) {
    companion object { val EMPTY = BlogsLinksSnapshot("", "", emptyList()) }
}

/**
 * Blogs and Links data. Read-only snapshot of the owner's Notion libraries, produced by
 * scripts/notion_links_export.py into assets/blogs_links.json. The app never talks to
 * Notion and holds no Notion credential, so nothing here can modify or delete Notion content.
 */
object BlogsLinksCodec {

    /** Only plain web links open from this screen. Blocks javascript:, intent:, file:, data: etc. */
    fun isSafeUrl(url: String): Boolean {
        val u = url.trim().lowercase()
        return (u.startsWith("https://") || u.startsWith("http://")) && u.length > 8 && !u.contains(' ')
    }

    fun parse(text: String): BlogsLinksSnapshot {
        val root = JSONObject(text)
        val arr = root.optJSONArray("entries") ?: return BlogsLinksSnapshot.EMPTY
        val seen = HashSet<String>()
        val out = ArrayList<BlogLinkEntry>(arr.length())
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val url = o.optString("url").trim()
            val title = o.optString("title").trim()
            if (title.isEmpty() || !isSafeUrl(url)) continue
            if (!seen.add(url.lowercase().removeSuffix("/"))) continue
            out.add(
                BlogLinkEntry(
                    id = o.optString("id"),
                    kind = if (o.optString("kind") == "blog") BlogLinkKind.BLOG else BlogLinkKind.LINK,
                    own = o.optBoolean("own", false),
                    title = title, url = url,
                    category = o.optString("category"),
                    source = o.optString("source"),
                    priority = o.optString("priority"),
                    summary = o.optString("summary"),
                    published = o.optString("published")
                )
            )
        }
        return BlogsLinksSnapshot(root.optString("source"), root.optString("generatedAt"), out)
    }
}

/** One entry with its global rank and the reasons behind it (shown in the UI). */
data class RankedEntry(val entry: BlogLinkEntry, val rank: Int, val score: Int, val reasons: List<String>)

/**
 * Ranking by strength and importance, from signals present in the data only (no invented source reputation):
 * the owner's own Notion priority tier (S 300, A 200, B 100), own post (+60), blog over link (+20),
 * recency (published within 1 y +15, within 2 y +8), has a summary (+5). Ties: newer first, then title.
 */
object BlogsLinksRank {
    private val tier = mapOf("S" to 300, "A" to 200, "B" to 100)

    fun score(e: BlogLinkEntry, nowYear: Int): Pair<Int, List<String>> {
        var sc = 0; val why = ArrayList<String>()
        tier[e.priority]?.let { sc += it; why.add("Notion tier ${e.priority}") }
        if (e.own) { sc += 60; why.add("your own post") }
        if (e.kind == BlogLinkKind.BLOG) { sc += 20; why.add("blog") }
        val y = e.published.take(4).toIntOrNull()
        if (y != null) when {
            nowYear - y <= 1 -> { sc += 15; why.add("recent (${e.published.take(7)})") }
            nowYear - y <= 2 -> { sc += 8; why.add("published ${e.published.take(4)}") }
        }
        if (e.summary.isNotBlank()) { sc += 5; why.add("has summary") }
        return sc to why
    }

    fun rank(entries: List<BlogLinkEntry>, nowYear: Int = java.time.Year.now().value): List<RankedEntry> =
        entries.map { it to score(it, nowYear) }
            .sortedWith(compareByDescending<Pair<BlogLinkEntry, Pair<Int, List<String>>>> { it.second.first }
                .thenByDescending { it.first.published }.thenBy { it.first.title })
            .mapIndexed { i, (e, sw) -> RankedEntry(e, i + 1, sw.first, sw.second) }
}

object BlogsLinksFilter {
    fun apply(
        entries: List<BlogLinkEntry>,
        kind: BlogLinkKind? = null,
        query: String = "",
        priority: String = ""
    ): List<BlogLinkEntry> {
        val q = query.trim().lowercase()
        return entries.filter { e ->
            (kind == null || e.kind == kind) &&
                (priority.isEmpty() || e.priority == priority) &&
                (q.isEmpty() || e.title.lowercase().contains(q) || e.source.lowercase().contains(q) ||
                    e.category.lowercase().contains(q) || e.summary.lowercase().contains(q) || e.url.lowercase().contains(q))
        }
    }

    fun host(url: String): String =
        url.substringAfter("://").substringBefore('/').substringBefore('?').removePrefix("www.")
}

class BlogsLinksRepository(private val context: Context) {
    fun load(): BlogsLinksSnapshot = try {
        context.assets.open("blogs_links.json").bufferedReader().use { BlogsLinksCodec.parse(it.readText()) }
    } catch (_: Exception) {
        BlogsLinksSnapshot.EMPTY
    }
}
