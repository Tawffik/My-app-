package com.cyberos.search

import com.cyberos.app.data.Note

/** A searchable document. Pure data: no Android types. */
data class Doc(val id: String, val title: String, val body: String, val tags: List<String> = emptyList(), val folder: String = "")

/** Adapter from the app's Note model. */
fun Note.toDoc(): Doc = Doc(id = "note:$id", title = title, body = body, tags = tags, folder = folder)

data class Hit(val doc: Doc, val score: Int)

/**
 * Offline, in-memory search index.
 * Tokens: lowercase, split on anything that is not a letter or digit (Arabic letters are letters, so they are kept).
 * Terms are ANDed. Score per term: title 3, tag 2, body 1 (a term counts once per field).
 * Filters in the query: `tag:xss` (exact tag, case-insensitive) and `folder:recon` (folder path starts with it).
 * `[[Some Title]]` matches a document with exactly that title and ranks it first.
 */
class SearchIndex {

    private class Entry(val doc: Doc, val title: Set<String>, val body: Set<String>, val tags: Set<String>)

    private val entries = LinkedHashMap<String, Entry>()

    fun add(doc: Doc) {
        entries[doc.id] = Entry(doc, tokens(doc.title).toSet(), tokens(doc.body).toSet(), doc.tags.flatMap { tokens(it) }.toSet())
    }

    fun remove(id: String) { entries.remove(id) }

    fun size(): Int = entries.size

    fun query(text: String, limit: Int = 50): List<Hit> {
        if (text.isBlank()) return emptyList()
        var rest = text
        val wiki = WIKI.findAll(rest).map { it.groupValues[1].trim().lowercase() }.toList()
        rest = WIKI.replace(rest, " ")
        var tagFilter: String? = null
        var folderFilter: String? = null
        val terms = mutableListOf<String>()
        for (raw in rest.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }) {
            val lower = raw.lowercase()
            when {
                lower.startsWith("tag:") && lower.length > 4 -> tagFilter = lower.substring(4)
                lower.startsWith("folder:") && lower.length > 7 -> folderFilter = lower.substring(7)
                else -> terms.addAll(tokens(raw))
            }
        }
        if (terms.isEmpty() && wiki.isEmpty() && tagFilter == null && folderFilter == null) return emptyList()
        val out = ArrayList<Hit>()
        for (e in entries.values) {
            if (tagFilter != null && e.doc.tags.none { it.lowercase() == tagFilter }) continue
            if (folderFilter != null && !e.doc.folder.lowercase().startsWith(folderFilter)) continue
            var score = 0
            var all = true
            for (t in terms) {
                var s = 0
                if (t in e.title) s += 3
                if (t in e.tags) s += 2
                if (t in e.body) s += 1
                if (s == 0) { all = false; break }
                score += s
            }
            if (!all) continue
            val exactWiki = wiki.any { it == e.doc.title.trim().lowercase() }
            if (wiki.isNotEmpty() && !exactWiki && terms.isEmpty()) continue
            if (exactWiki) score += 1000
            out.add(Hit(e.doc, score))
        }
        return out.sortedWith(compareByDescending<Hit> { it.score }.thenBy { it.doc.title.lowercase() }).take(limit)
    }

    companion object {
        private val WIKI = Regex("\\[\\[([^\\]]+)]]")

        fun tokens(s: String): List<String> {
            val out = ArrayList<String>()
            val sb = StringBuilder()
            for (ch in s.lowercase()) {
                if (ch.isLetterOrDigit()) sb.append(ch)
                else if (sb.isNotEmpty()) { out.add(sb.toString()); sb.setLength(0) }
            }
            if (sb.isNotEmpty()) out.add(sb.toString())
            return out
        }
    }
}
