package com.rafaelpaula.beamdocs.navigation

import android.os.SystemClock
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Spacer
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.rafaelpaula.beamdocs.core.navigation.Routes
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentsReadiness
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The reveal wired to a real navigation host: the lock lifts the splash before any host exists,
 * a tapped reminder lifts it on Detail rather than on Start, and a recreated activity whose Start
 * is ready in its first layout holds the splash for at most the frame the host needs to resolve
 * its entry.
 */
@RunWith(AndroidJUnit4::class)
class StartupRevealInstrumentedTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val revealed = mutableListOf<StartupRevealReason>()
    private val gate = StartupRevealGate(
        startedAtUptimeMillis = SystemClock.uptimeMillis(),
        // Nothing here may lean on the cap.
        capMillis = Long.MAX_VALUE,
        onRevealed = { reason -> revealed += reason }
    )
    private lateinit var navController: NavHostController

    @Test
    fun theLockLiftsTheSplashWithoutANavigationHost() {
        composeRule.setContent {
            StartupRevealEffect(
                gate = gate,
                startupState = StartupState.Locked,
                backStackEntry = null,
                acquisitionInProgress = false,
                deepLinkPending = false
            )
        }

        composeRule.runOnIdle { assertEquals(listOf(StartupRevealReason.LOCKED), revealed) }
    }

    @Test
    fun aTappedReminderLiftsTheSplashOnDetailNotOnStart() {
        composeRule.setContent { Shell(deepLinkPending = true) }
        composeRule.runOnIdle {
            assertTrue("Start reported ready, but Detail is on its way", gate.holding)
        }

        composeRule.runOnIdle { navController.navigate(Routes.documentDetail(1L)) }

        composeRule.runOnIdle { assertEquals(listOf(StartupRevealReason.OTHER_ROUTE), revealed) }
    }

    @Test
    fun aStartReadyInItsFirstLayoutHoldsAtMostTheFrameTheHostNeeds() {
        composeRule.mainClock.autoAdvance = false
        composeRule.setContent { Shell(deepLinkPending = false) }

        var frames = 0
        while (gate.holding && frames < MaxFrames) {
            composeRule.mainClock.advanceTimeByFrame()
            frames++
        }

        assertEquals(listOf(StartupRevealReason.READY), revealed)
        assertTrue("held for $frames frames", frames <= 1)
    }

    /** The shell's part of the reveal over a host whose Start reports itself ready once placed. */
    @Composable
    private fun Shell(deepLinkPending: Boolean) {
        navController = rememberNavController()
        val entry by navController.currentBackStackEntryAsState()
        StartupRevealEffect(
            gate = gate,
            startupState = StartupState.Documents,
            backStackEntry = entry,
            acquisitionInProgress = false,
            deepLinkPending = deepLinkPending
        )
        NavHost(navController = navController, startDestination = Routes.DOCUMENTS) {
            composable(Routes.DOCUMENTS) { backStackEntry ->
                Spacer(
                    modifier = Modifier.onPlaced {
                        gate.report(backStackEntry.id, DocumentsReadiness.SETTLED)
                    }
                )
            }
            composable(Routes.DOCUMENT_DETAIL) { }
        }
    }

    private companion object {
        const val MaxFrames = 10
    }
}
