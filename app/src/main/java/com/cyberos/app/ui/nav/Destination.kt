package com.cyberos.app.ui.nav

/**
 * Destination — sealed navigation stack replacing ~35 boolean/id overlay
 * states in CyberOSApp. Smallest slice: pure stack logic + destinations for
 * existing overlays; CyberOSApp migrates one overlay at a time
 * (behavior-preserving), BackHandler pops the stack top.
 *
 * Kill rule (study): if migration breaks nav twice, revert to booleans +
 * generated reachability check.
 */
sealed interface Destination {
    data object Home : Destination
    data object Search : Destination
    data object Settings : Destination
    data object Spaces : Destination
    data class SpaceDetail(val slug: String) : Destination
    data class NoteEdit(val id: Long) : Destination
    data class Topic(val id: String) : Destination
    data class ResearchItem(val id: Long) : Destination
}

/** Immutable stack; top is last. Root can never be popped. */
data class NavStack(val items: List<Destination> = listOf(Destination.Home)) {
    val current: Destination get() = items.last()
    fun push(d: Destination): NavStack =
        if (current == d) this else NavStack(items + d)
    fun pop(): NavStack =
        if (items.size <= 1) this else NavStack(items.dropLast(1))
    fun replaceRoot(d: Destination): NavStack = NavStack(listOf(d))
}
