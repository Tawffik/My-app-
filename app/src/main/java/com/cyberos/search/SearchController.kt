package com.cyberos.search

/**
 * UI-facing search state. Pure Kotlin, no Android types, no coroutines.
 * Time is passed in (nowMs) so debounce is deterministic in tests.
 * The UI calls onQueryChanged on every keystroke and tick() from a timer/LaunchedEffect.
 */
sealed class SearchState {
    /** Blank query: show recent items (caller supplies them). */
    data class Recent(val items: List<Doc>) : SearchState()
    data class Results(val query: String, val hits: List<Hit>) : SearchState()
    data class NoResults(val query: String) : SearchState()
}

class SearchController(
    private val index: SearchIndex = SearchIndex(),
    private val debounceMs: Long = 250,
    private val recentLimit: Int = 10,
    private val recentProvider: () -> List<Doc> = { emptyList() }
) {
    private var pendingQuery: String? = null
    private var pendingSince: Long = 0
    private var dirty = false

    var state: SearchState = SearchState.Recent(emptyList())
        private set

    init { state = SearchState.Recent(recentProvider().take(recentLimit)) }

    fun onQueryChanged(text: String, nowMs: Long) {
        pendingQuery = text
        pendingSince = nowMs
    }

    /** Runs the query if the debounce window has passed. Returns true if state was recomputed. */
    fun tick(nowMs: Long): Boolean {
        val q = pendingQuery
        if (q != null && nowMs - pendingSince >= debounceMs) {
            pendingQuery = null
            lastQuery = q
            run(q)
            return true
        }
        if (q == null && dirty) {
            run(lastQuery)
            return true
        }
        return false
    }

    private var lastQuery: String = ""

    /** Call after a note/library item is added or edited. */
    fun upsert(doc: Doc) { index.add(doc); dirty = true }

    /** Call after a note/library item is deleted. */
    fun remove(id: String) { index.remove(id); dirty = true }

    fun indexAll(docs: List<Doc>) { docs.forEach { index.add(it) }; dirty = true }

    private fun run(q: String) {
        dirty = false
        state = if (q.isBlank()) {
            SearchState.Recent(recentProvider().take(recentLimit))
        } else {
            val hits = index.query(q)
            if (hits.isEmpty()) SearchState.NoResults(q) else SearchState.Results(q, hits)
        }
    }
}
