package com.rafaelpaula.beamdocs.navigation

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * App Flow "Detail takes no input once it is not the current entry": the Detail destination hands
 * its route the current-entry signal of its own back stack entry, and the route forwards it into
 * the screen state the scaffold blocks on. The route needs Hilt, so these two handoffs are checked
 * at source level; the signal itself runs in `DetailExitInputBlockInstrumentedTest` and the block in
 * `DetailRouteHostInstrumentedTest` (:feature:document).
 */
class DetailTakesInputWiringTest {

    @Test
    fun theDetailDestinationPassesItsOwnEntrysSignal() {
        val routeArgs = File(DESTINATIONS).readText().split("DocumentDetailRouteArgs(").drop(1)

        assertEquals("one Detail route", 1, routeArgs.size)
        assertTrue(
            "the args take the signal of the destination's own entry",
            routeArgs.single().substringBefore("navigation =")
                .contains("takesInput = navController.rememberEntryTakesInput(backStackEntry)")
        )
    }

    @Test
    fun theRouteForwardsTheSignalIntoTheScreenState() {
        val screenStates = File(ROUTE).readText().split("DocumentDetailScreenState(").drop(1)

        assertEquals("one screen state", 1, screenStates.size)
        assertTrue(
            "the screen state takes the route's signal",
            screenStates.single().substringBefore("viewerCallbacks =").contains("takesInput = args.takesInput")
        )
    }

    private companion object {
        const val DESTINATIONS = "src/main/java/com/rafaelpaula/beamdocs/navigation/DocumentWorkspaceDestinations.kt"
        const val ROUTE =
            "../feature/document/src/main/java/com/rafaelpaula/beamdocs/documents/ui/detail/DocumentDetailRoute.kt"
    }
}
