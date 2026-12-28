package com.cyberos.app.data

import com.cyberos.app.learning.CyberCurriculum
import com.cyberos.app.methodology.Methodology
import com.cyberos.search.SearchIndex
import com.cyberos.search.toDoc

object GlobalSearch {

    data class Hit(val kind: String, val ref: String, val title: String, val subtitle: String)

    private const val LIMIT = 8

    fun search(
        q: String, notes: List<Note>, tasks: List<Task>, projects: List<Project>, meths: List<Methodology>,
        research: List<ResearchItem> = emptyList(),
        links: List<BlogLinkEntry> = emptyList(),
        resources: List<ResourceEntry> = emptyList()
    ): List<Hit> {
        val query = q.trim().lowercase()
        if (query.isEmpty()) return emptyList()
        val out = mutableListOf<Hit>()

        var topicCount = 0
        for (p in CyberCurriculum.allPaths()) {
            for (t in p.topics) {
                if (topicCount >= LIMIT) break
                if (t.title.lowercase().contains(query) || t.summary.lowercase().contains(query)) {
                    out.add(Hit("topic", t.id, t.title, t.summary))
                    topicCount++
                }
            }
        }

        // Notes go through the offline SearchIndex: ranked title/tag/body,
        // multi-term AND, tag:/folder: filters and [[exact title]]. That
        // package was previously compiled and unit-tested but called by
        // nothing. Substring hits the tokeniser cannot produce (partial
        // words) are appended after the ranked hits, so no note that
        // matched before stops matching; structured queries skip the
        // fallback so a filter cannot leak unfiltered notes back in.
        val index = SearchIndex()
        notes.forEach { index.add(it.toDoc()) }
        val byId = notes.associateBy { "note:${it.id}" }
        val ranked = index.query(query, LIMIT).mapNotNull { byId[it.doc.id] }
        val seen = ranked.map { it.id }.toSet()
        val structured = query.contains("tag:") || query.contains("folder:") || query.contains("[[")
        val substring = if (structured) emptyList() else notes.filter { n ->
            n.id !in seen && (n.title.lowercase().contains(query) || n.body.lowercase().contains(query) ||
                n.tags.any { it.lowercase().contains(query) })
        }
        (ranked + substring).take(LIMIT)
            .forEach { n -> out.add(Hit("note", n.id.toString(), n.title.ifBlank { "Untitled" }, "Note")) }

        tasks.filter { t -> t.title.lowercase().contains(query) || t.notes.lowercase().contains(query) }
            .take(LIMIT).forEach { t -> out.add(Hit("task", t.id.toString(), t.title, "Task")) }

        projects.filter { p -> p.title.lowercase().contains(query) }
            .take(LIMIT).forEach { p -> out.add(Hit("project", p.id.toString(), p.title, "Project")) }

        meths.filter { m -> m.title.lowercase().contains(query) || m.steps.any { it.objective.lowercase().contains(query) } }
            .take(LIMIT).forEach { m -> out.add(Hit("methodology", m.id.toString(), m.title, "Methodology")) }

        // Study sources (2026-12-28): research/writeups, blogs-links and
        // resources were the main reading surfaces yet invisible to global
        // search. Bookmarked research ranks first; link/resource hits carry
        // the URL as ref and open through BrowserLauncher (https-only).
        research.filter { r ->
            r.title.lowercase().contains(query) || r.summary.lowercase().contains(query) ||
                r.category.lowercase().contains(query) || r.vulnerabilityType.lowercase().contains(query) ||
                r.tags.any { it.lowercase().contains(query) }
        }.sortedByDescending { it.bookmarked }.take(LIMIT)
            .forEach { r -> out.add(Hit("research", r.id.toString(), r.title, r.category)) }

        links.filter { e ->
            e.title.lowercase().contains(query) || e.summary.lowercase().contains(query) ||
                e.category.lowercase().contains(query) || e.source.lowercase().contains(query)
        }.take(LIMIT).forEach { e -> out.add(Hit("link", e.url, e.title, e.category)) }

        resources.filter { e ->
            e.title.lowercase().contains(query) || e.note.lowercase().contains(query) ||
                e.section.lowercase().contains(query) || e.source.lowercase().contains(query)
        }.take(LIMIT).forEach { e -> out.add(Hit("resource", e.url, e.title, e.section)) }

        return out
    }
}
