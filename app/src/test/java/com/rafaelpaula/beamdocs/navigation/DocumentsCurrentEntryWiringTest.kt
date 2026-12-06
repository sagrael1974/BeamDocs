package com.rafaelpaula.beamdocs.navigation

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * App Flow "Return to Start" (vi): every documents destination hands its route the committed
 * current-entry signal of its own back stack entry, derived by [isCurrentBackStackEntry]. The input
 * is required, so a destination cannot omit it; this checks it is that derivation and not another
 * value. The derivation itself runs in `BackDuringTransitionInstrumentedTest` (:feature:document).
 */
class DocumentsCurrentEntryWiringTest {

    @Test
    fun everyDocumentsRouteGetsItsOwnEntrysCurrentSignal() {
        val source = File(DESTINATIONS).readText()
        val routes = Regex("""DocumentsRoute\(""").findAll(source).count()
        val chromes = source.split("DocumentsRouteChrome(").drop(1)

        assertTrue("documents destinations found", routes > 0)
        assertEquals("one chrome per documents route", routes, chromes.size)
        chromes.forEachIndexed { index, chrome ->
            // The chrome's arguments end where the route's next argument starts.
            val arguments = chrome.substringBefore("navigation =")
            assertTrue(
                "chrome $index derives the signal from its own entry",
                arguments.contains("isCurrentBackStackEntry = navController.isCurrentBackStackEntry(backStackEntry)")
            )
        }
    }

    private companion object {
        const val DESTINATIONS = "src/main/java/com/rafaelpaula/beamdocs/navigation/DocumentListDestinations.kt"
    }
}
