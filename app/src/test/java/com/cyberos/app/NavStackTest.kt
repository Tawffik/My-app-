package com.cyberos.app

import com.cyberos.app.ui.nav.Destination
import com.cyberos.app.ui.nav.NavStack
import com.cyberos.app.ui.nav.decodeDestination
import com.cyberos.app.ui.nav.encode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test

class NavStackTest {
    @Test fun searchOverlayPushPopReturnsHome() {
        val opened = NavStack().push(Destination.Search)
        assertEquals(Destination.Search, opened.current)
        assertEquals(Destination.Home, opened.pop().current)
    }

    @Test fun pushSameTopIsNoOpAndRootNeverPops() {
        val stack = NavStack().push(Destination.Search)
        assertSame(stack, stack.push(Destination.Search))
        assertEquals(listOf(Destination.Home), NavStack().pop().items)
    }

    @Test fun replaceRootResetsStack() {
        val stack = NavStack().push(Destination.Search).replaceRoot(Destination.Settings)
        assertEquals(listOf(Destination.Settings), stack.items)
    }

    @Test fun encodeDecodeRoundTripsEveryDestination() {
        val all = listOf(
            Destination.Home, Destination.Search, Destination.Settings,
            Destination.Spaces, Destination.SpaceDetail("research-lab"),
            Destination.NoteEdit(42L), Destination.Topic("idor"),
            Destination.ResearchItem(7L)
        )
        assertEquals(all, all.map { decodeDestination(it.encode()) })
        assertEquals(Destination.Home, decodeDestination("note:not-a-number"))
        assertEquals(Destination.Home, decodeDestination("unknown"))
    }
}
