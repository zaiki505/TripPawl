package com.zaiki.trippawl.ui.navigation

import org.junit.Assert.assertEquals
import org.junit.Test

class PageTransitionTest {

    private val tabs = listOf("home", "riders", "history", "settings")

    @Test
    fun `a page comes from the side its tab is on`() {
        assertEquals(1, pageDirection("home", "riders", tabs))
        assertEquals(1, pageDirection("home", "settings", tabs))
        assertEquals(-1, pageDirection("settings", "history", tabs))
        assertEquals(-1, pageDirection("history", "home", tabs))
    }

    @Test
    fun `a page that is not on the bar only fades`() {
        assertEquals(0, pageDirection("home", "log_trip", tabs))
        assertEquals(0, pageDirection("log_trip", "settings", tabs))
        assertEquals(0, pageDirection(null, "home", tabs))
    }
}
