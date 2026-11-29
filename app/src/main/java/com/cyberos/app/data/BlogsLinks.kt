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
