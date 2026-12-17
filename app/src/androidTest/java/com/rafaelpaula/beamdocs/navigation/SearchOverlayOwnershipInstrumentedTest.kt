package com.rafaelpaula.beamdocs.navigation

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * App Flow Search, report ownership (szukaj-b P1-AC2, hosted): a real NavHost with the shell's own
 * [AppShellUiState], whose stand-in list destinations report their search exactly as
 * `DocumentsSearchOverlayHost` does (an effect per change, a clear on dispose) through
 * [rememberSearchOverlayReport]. Every frame records the shell's answer and the answer of the old
 * rule (one flag, the last report wins), so the cases show where the two differ, and that the new
 * rule never shows the tabs over the list in a frame in which the old one hid them.
 */
@RunWith(AndroidJUnit4::class)
class SearchOverlayOwnershipInstrumentedTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val searchOpen = mutableStateMapOf<String, Boolean>()
    private val lastReport = mutableStateOf(false)
    private val frames = mutableListOf<Frame>()
    private lateinit var navController: NavHostController

    @Test
    fun aLateClearFromTheLeavingEntryDoesNotBringTheTabsBack() {
        searchOpen[START] = true
        searchOpen[DOKUMENTY] = true
        host()
        navigate { navController.navigate(DOKUMENTY) }

        val onDokumenty = frames.filter { it.route == DOKUMENTY }
        val firstHidden = onDokumenty.indexOfFirst { it.hidden }
        assertTrue("the new entry reported", firstHidden >= 0)
        assertTrue("hidden from its report on", onDokumenty.drop(firstHidden).all { it.hidden })
        assertFalse("the leaving entry's clear came last (old rule shows the tabs)", frames.last().oldHidden)
    }

    @Test
    fun aLeavingSearchDoesNotLeaveTheTabsHiddenOnTheNextTab() {
        searchOpen[START] = true
        host()
        navigate { navController.navigate(DOKUMENTY) }

        val onDokumenty = frames.filter { it.route == DOKUMENTY }
        assertTrue("the next tab is never covered", onDokumenty.none { it.hidden })
        assertTrue("the entries overlapped (old rule hid the next tab)", onDokumenty.any { it.oldHidden })
    }

    @Test
    fun detailFromSearchAndBackNeverShowsTheTabsWhereTheOldRuleHid() {
        searchOpen[START] = true
        host()
        navigate { navController.navigate(DETAIL) }
        navigate { navController.popBackStack() }

        frames.forEachIndexed { index, frame ->
            val listShown = frame.route != DETAIL
            assertFalse("frame $index $frame", listShown && !frame.hidden && frame.oldHidden)
        }
        assertEquals("back on the list", START, frames.last().route)
        assertTrue("hidden again over the list's search", frames.last().hidden)
    }

    private fun host() {
        composeRule.mainClock.autoAdvance = false
        composeRule.setContent {
            val controller = rememberNavController().also { navController = it }
            val shell = rememberAppShellUiState()
            LaunchedEffect(Unit) {
                while (true) {
                    withFrameNanos {
                        frames += Frame(
                            route = controller.currentBackStackEntry?.destination?.route,
                            hidden = shell.searchOverlayCoversCurrentEntry(controller::isCurrentEntry),
                            oldHidden = lastReport.value
                        )
                    }
                }
            }
            NavHost(navController = controller, startDestination = START) {
                composable(START) { ListStandIn(it, shell, searchOpen[START] == true, lastReport) }
                composable(DOKUMENTY) { ListStandIn(it, shell, searchOpen[DOKUMENTY] == true, lastReport) }
                composable(DETAIL) { Box(Modifier.fillMaxSize()) }
            }
        }
        settle()
        frames.clear()
    }

    private fun navigate(action: () -> Unit) {
        composeRule.runOnUiThread(action)
        settle()
    }

    private fun settle() {
        repeat(SETTLE_FRAMES) { composeRule.mainClock.advanceTimeByFrame() }
    }

    private data class Frame(val route: String?, val hidden: Boolean, val oldHidden: Boolean)

    private companion object {
        const val START = "start"
        const val DOKUMENTY = "dokumenty"
        const val DETAIL = "detail"
        /** Past NavHost's default 700 ms crossfade at 16 ms a frame. */
        const val SETTLE_FRAMES = 90
    }
}

@Composable
private fun ListStandIn(
    entry: NavBackStackEntry,
    shell: AppShellUiState,
    searchOpen: Boolean,
    lastReport: MutableState<Boolean>
) {
    val report = rememberSearchOverlayReport(rememberSelectionChromeOwnerId(entry), shell.onSearchOverlayChanged)
    val latest by rememberUpdatedState { visible: Boolean ->
        report(visible)
        lastReport.value = visible
    }
    LaunchedEffect(searchOpen) { latest(searchOpen) }
    DisposableEffect(Unit) { onDispose { latest(false) } }
    Box(Modifier.fillMaxSize())
}
