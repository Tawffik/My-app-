package com.cyberos.app.data

data class ResearchItem(
    val id: Long,
    val sourceId: Long,
    val title: String,
    val link: String,
    val author: String = "",
    val summary: String = "",
    val category: String = "General",
    val tags: List<String> = emptyList(),
    /** Primary vulnerability class e.g. XSS, IDOR, SQLi — empty for non-writeup items. */
    val vulnerabilityType: String = "",
    val publishedAt: Long = 0L,
    val retrievedAt: Long = 0L,
    val read: Boolean = false,
    val bookmarked: Boolean = false
)

/**
 * Store-cap policy (pentest 2026-12-27 #4). The share receiver is exported,
 * so flooding must not evict the owner's bookmarks: oldest non-bookmarked
 * items go first; a bookmarked item is only evicted when nothing else is
 * left. Incoming items whose link already exists are dropped (dedupe).
 */
object ResearchItemCap {

    fun normalizeLink(link: String): String =
        link.trim().lowercase().removeSuffix("/")

    fun filterNewByLink(incoming: List<ResearchItem>, existing: List<ResearchItem>): List<ResearchItem> {
        val seen = existing.map { normalizeLink(it.link) }.filter { it.isNotBlank() }.toMutableSet()
        return incoming.filter { item ->
            val key = normalizeLink(item.link)
            key.isBlank() || seen.add(key)
        }
    }

    /** [items] is in insertion order (oldest first). Returns a capped copy. */
    fun evict(items: List<ResearchItem>, max: Int): List<ResearchItem> {
        val out = items.toMutableList()
        while (out.size > max) {
            val idx = out.indexOfFirst { !it.bookmarked }
            out.removeAt(if (idx >= 0) idx else 0)
        }
        return out
    }
}
