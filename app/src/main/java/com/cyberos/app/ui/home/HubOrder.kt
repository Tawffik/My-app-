package com.cyberos.app.ui.home

/**
 * Home "More" hub order by importance to the hunt chain
 * (scope -> radar -> recon -> plan -> hunt -> prove -> report -> reward):
 * 1. radar       - authorized targets/scope: the entry point of a hunt
 * 2. blogs_links - blogs/writeups/tips/tricks: learning input for the hunt
 * 3. resources   - reference links, consulted as needed
 * 4. system      - internal harness status, read-only, last
 *
 * Unknown ids keep their relative order after the known ones (stable sort),
 * so adding a hub option never silently jumps it to the front.
 */
object HubOrder {
    val ORDER: List<String> = listOf("radar", "blogs_links", "spaces", "sync_library", "resources", "system")

    fun rank(id: String): Int {
        val i = ORDER.indexOf(id)
        return if (i >= 0) i else ORDER.size
    }

    fun sort(options: List<HubOption>): List<HubOption> =
        options.sortedBy { rank(it.id) }
}
