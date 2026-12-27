package com.cyberos.app.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

class ResearchItemStore(context: Context) {

    private val file: File = File(context.filesDir, "research_items.json")
    private var cache: MutableList<ResearchItem> = load()
    @Synchronized fun reloadFromDisk() { cache = load() }

    fun all(): List<ResearchItem> = cache.sortedByDescending { it.publishedAt }
    fun get(id: Long): ResearchItem? = cache.firstOrNull { it.id == id }
    fun nextId(): Long = (cache.maxOfOrNull { it.id } ?: 0L) + 1L

    @Synchronized
    fun addAll(items: List<ResearchItem>) {
        // Dedupe by link (share-flood / refetch) and evict oldest
        // non-bookmarked first so flooding cannot evict bookmarks.
        cache.addAll(ResearchItemCap.filterNewByLink(items, cache))
        val capped = ResearchItemCap.evict(cache, 800)
        cache.clear(); cache.addAll(capped)
        persist()
    }

    @Synchronized
    fun toggleBookmark(id: Long) {
        val idx = cache.indexOfFirst { it.id == id }
        if (idx >= 0) { cache[idx] = cache[idx].copy(bookmarked = !cache[idx].bookmarked); persist() }
    }

    @Synchronized
    fun markRead(id: Long) {
        val idx = cache.indexOfFirst { it.id == id }
        if (idx >= 0 && !cache[idx].read) { cache[idx] = cache[idx].copy(read = true); persist() }
    }

    fun bookmarked(): List<ResearchItem> = cache.filter { it.bookmarked }.sortedByDescending { it.publishedAt }

    private fun toJson(): String {
        val a = JSONArray()
        cache.forEach { r ->
            a.put(JSONObject().apply {
                put("id", r.id); put("sourceId", r.sourceId); put("title", r.title)
                put("link", r.link); put("author", r.author); put("summary", r.summary)
                put("category", r.category); put("tags", JSONArray(r.tags))
                put("vulnerabilityType", r.vulnerabilityType)
                put("publishedAt", r.publishedAt); put("retrievedAt", r.retrievedAt)
                put("read", r.read); put("bookmarked", r.bookmarked)
            })
        }
        return a.toString()
    }

    
    /**
     * Merge curated writeups + channel hubs by URL.
     * Safe to call on every launch — only inserts missing links (never wipes user data).
     */
    @Synchronized
    fun seedCuratedIfNeeded() {
        val marker = "cyberos-curated-v2"
        val existingLinks = cache.map { it.link.trim().lowercase() }.toHashSet()
        val now = System.currentTimeMillis()
        var id = nextId()
        val toAdd = mutableListOf<ResearchItem>()

        for (e in CuratedWriteupLibrary.WRITEUPS + NotionCuratedLibrary.WRITEUPS + NotionCuratedLibrary.TIPS) {
            val link = e.link.trim()
            if (link.isEmpty() || link.lowercase() in existingLinks) continue
            existingLinks.add(link.lowercase())
            toAdd.add(
                ResearchItem(
                    id = id++,
                    sourceId = 0L,
                    title = e.title,
                    link = link,
                    author = "CyberOS Curated",
                    summary = e.summary,
                    category = e.category,
                    tags = (e.tags + listOf("writeup", "curated", marker)).distinct(),
                    vulnerabilityType = BugBountyFilters.detectVulnType(e.title, e.summary),
                    publishedAt = now,
                    retrievedAt = now
                )
            )
        }
        for ((name, url) in CuratedWriteupLibrary.CHANNEL_HINTS) {
            val link = url.trim()
            if (link.isEmpty() || link.lowercase() in existingLinks) continue
            existingLinks.add(link.lowercase())
            toAdd.add(
                ResearchItem(
                    id = id++,
                    sourceId = 0L,
                    title = "Follow: $name",
                    link = link,
                    author = "CyberOS Curated",
                    summary = "Live channel / site — open in browser (not auto-synced).",
                    category = "Tips",
                    tags = listOf("tips", "channel", "curated", marker),
                    vulnerabilityType = "",
                    publishedAt = now,
                    retrievedAt = now
                )
            )
        }
        // Refresh weak existing curated rows (title-only / empty summary or link)
        val byLink = (CuratedWriteupLibrary.WRITEUPS + NotionCuratedLibrary.WRITEUPS + NotionCuratedLibrary.TIPS).associateBy { it.link.trim().lowercase() }
        var updated = false
        for (i in cache.indices) {
            val item = cache[i]
            val key = item.link.trim().lowercase()
            val entry = byLink[key] ?: continue
            val weak = item.summary.isBlank() || item.summary.length < 12 || item.link.isBlank()
            if (weak || item.author.isBlank()) {
                cache[i] = item.copy(
                    title = entry.title.ifBlank { item.title },
                    link = entry.link.ifBlank { item.link },
                    summary = entry.summary.ifBlank { item.summary },
                    author = if (item.author.isBlank()) "CyberOS Curated" else item.author,
                    category = entry.category.ifBlank { item.category },
                    tags = (item.tags + entry.tags + listOf("writeup", "curated")).distinct()
                )
                updated = true
            }
        }
        if (toAdd.isEmpty() && !updated) return
        if (toAdd.isNotEmpty()) cache.addAll(toAdd)
        val capped = ResearchItemCap.evict(cache, 1200)
        cache.clear(); cache.addAll(capped)
        persist()
    }

    private fun persist() { try { file.writeTextAtomic(toJson()) } catch (_: Exception) { } }

    private fun load(): MutableList<ResearchItem> {
        if (!file.exists()) return mutableListOf()
        return try {
            val a = JSONArray(file.readText())
            val out = mutableListOf<ResearchItem>()
            for (i in 0 until a.length()) {
                val o = a.getJSONObject(i)
                val tags = mutableListOf<String>()
                o.optJSONArray("tags")?.let { t -> for (j in 0 until t.length()) tags.add(t.optString(j)) }
                out.add(
                    ResearchItem(
                        o.getLong("id"),
                        o.optLong("sourceId"),
                        o.optString("title"),
                        o.optString("link"),
                        o.optString("author"),
                        o.optString("summary"),
                        o.optString("category", "General"),
                        tags,
                        o.optString("vulnerabilityType", ""),
                        o.optLong("publishedAt"),
                        o.optLong("retrievedAt"),
                        o.optBoolean("read", false),
                        o.optBoolean("bookmarked", false)
                    )
                )
            }
            out
        } catch (_: Exception) {
            mutableListOf()
        }
    }
}
