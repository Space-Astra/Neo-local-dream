package io.github.xororz.localdream.navigation

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TopLevelNavigationTest {
    @Test
    fun topLevelRoutesContainExactlyFourPrimaryDestinations() {
        assertEquals(4, TopLevelDestination.entries.size)
        assertEquals(
            setOf(
                Screen.ModelList.route,
                Screen.History.route,
                Screen.Assets.route,
                Screen.Settings.route,
            ),
            TopLevelDestination.routes,
        )
    }

    @Test
    fun secondaryScreensAreNotMarkedTopLevel() {
        assertFalse(Screen.ModelRun.route in TopLevelDestination.routes)
        assertFalse(Screen.Upscale.route in TopLevelDestination.routes)
        assertFalse(Screen.RemoteLink.route in TopLevelDestination.routes)
        assertTrue(Screen.Assets.route in TopLevelDestination.routes)
        assertTrue(Screen.Settings.route in TopLevelDestination.routes)
    }
}
