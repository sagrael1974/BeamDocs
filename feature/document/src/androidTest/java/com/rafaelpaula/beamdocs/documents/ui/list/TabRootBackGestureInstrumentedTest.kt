package com.rafaelpaula.beamdocs.documents.ui.list

import android.util.Log
import androidx.activity.BackEventCompat
import androidx.activity.ComponentActivity
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.rafaelpaula.beamdocs.core.ui.theme.BeamPageTransition
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentItem
import com.rafaelpaula.beamdocs.folders.domain.model.FolderFilter
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * A predictive Back gesture held and cancelled on a tab root above Start, where no handler of the
 * tab takes Back, so the navigation host drives the gesture and composes Start under the finger.
 * The tabs are composed as the app composes them over a real `NavHost` with the app's page
 * transition: Terminy as a plain destination, Dokumenty as the documents route over the shared
 * [DocumentsViewModel]. Measured 2026-12-07 on BeamDocs_D1 (API 34), dispatcher-driven gestures;
 * the results are recorded, not fixed (App Flow, "Back on a tab root"). Synthetic documents only.
 */
@RunWith(AndroidJUnit4::class)
class TabRootBackGestureInstrumentedTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val scene = StartReturnScene(composeRule)
    private lateinit var nav: NavHostController

    private val guard get() = scene.viewModel.entryResetGuard

    @After
    fun tearDown() {
        composeRule.mainClock.autoAdvance = true
        scene.tearDown()
    }

    /**
     * m3a, measured 2026-12-07: with an empty library, Start composed under a held gesture on
     * Terminy reports its empty welcome while Terminy is still the committed entry, and the
     * cancel does not take the report back. In the app the shell keeps `homeEmptyWelcomeVisible`
     * set until the next route change, which hides Scan on Terminy.
     */
    @Test
    fun aCancelledGestureOnTerminyOverAnEmptyStartReportsStartsEmptyWelcome() {
        val reports = mutableListOf<Pair<String?, Boolean>>()
        scene.onHomeEmptyChanged = { surface, visible ->
            if (surface == startKey) reports += committedRoute() to visible
        }
        show(emptyList())
        switchTo(DUE_DATES)
        reports.clear()

        var startComposedUnderTheFinger = false
        val dispatcher = composeRule.activity.onBackPressedDispatcher
        frames(GESTURE_FRAMES, change = {
            dispatcher.dispatchOnBackStarted(backEvent(0.1f))
            dispatcher.dispatchOnBackProgressed(backEvent(0.6f))
        }) {
            scene.scheduler.runCurrent()
            startComposedUnderTheFinger = startComposedUnderTheFinger || startIsComposed()
        }
        frames(GESTURE_FRAMES, change = { dispatcher.dispatchOnBackCancelled() }) { scene.scheduler.runCurrent() }
        release()
        Log.i(TAG, "m3a: Start composed under the finger=$startComposedUnderTheFinger reports=$reports")

        assertEquals("Terminy stays the committed entry", DUE_DATES, committedRoute())
        assertTrue("Start is composed under the finger", startComposedUnderTheFinger)
        // Known defect, recorded as measured (plan WORK_ORDER_PLAN.md, S4b queue item (c)): a fix that
        // stops reports from an entry that is not committed turns this red on purpose; update it then.
        assertEquals(
            "known defect: Start reports its empty welcome under the finger, with Terminy committed",
            listOf(DUE_DATES to true),
            reports
        )
    }

    /**
     * m3b, measured 2026-12-07: the idle Dokumenty root owns the shared ViewModel's state and shows
     * its rows; Start composed under a held gesture does not claim the shared state before a commit,
     * so after the cancel Dokumenty's rows, filter and ownership are what they were. A ViewModel
     * filter (quick filter, folder, category) is not used here: it turns on the screen's own
     * drill-down Back handler, the root is then not idle and the host does not drive the gesture.
     */
    @Test
    fun aCancelledGestureOnDokumentyKeepsItsRowsFilterAndOwnership() {
        show(StartReturnScene.documents(LIBRARY_SIZE))
        switchTo(FOLDERS)
        val folders = scene.instances.getValue(foldersKey)
        val rowsBefore = foldersRows()
        assertDokumentyFilter()
        assertFalse("Dokumenty owns the state", guard.isResetPending(foldersKey))
        assertTrue("Start waits to claim on its return", guard.isResetPending(startKey))
        assertEquals("Dokumenty shows the library", LIBRARY_SIZE, rowsBefore.size)

        var startComposedUnderTheFinger = false
        var startOwnedUnderTheFinger = false
        val dispatcher = composeRule.activity.onBackPressedDispatcher
        frames(GESTURE_FRAMES, change = {
            dispatcher.dispatchOnBackStarted(backEvent(0.1f))
            dispatcher.dispatchOnBackProgressed(backEvent(0.6f))
        }) {
            scene.scheduler.runCurrent()
            startComposedUnderTheFinger = startComposedUnderTheFinger || startIsComposed()
            startOwnedUnderTheFinger = startOwnedUnderTheFinger || !guard.isResetPending(startKey)
        }
        frames(GESTURE_FRAMES, change = { dispatcher.dispatchOnBackCancelled() }) { scene.scheduler.runCurrent() }
        release()
        Log.i(
            TAG,
            "m3b: Start composed=$startComposedUnderTheFinger Start owned=$startOwnedUnderTheFinger " +
                "rows before=${rowsBefore.size} after=${foldersRows().size}"
        )

        assertEquals("Dokumenty stays the committed entry", FOLDERS, committedRoute())
        assertTrue("Start is composed under the finger", startComposedUnderTheFinger)
        assertFalse("Start does not claim under the finger", startOwnedUnderTheFinger)
        assertFalse("Dokumenty still owns the state", guard.isResetPending(foldersKey))
        assertDokumentyFilter()
        assertEquals("Dokumenty's rows", rowsBefore, foldersRows())
        assertSame("the same Dokumenty instance", folders, scene.instances[foldersKey])
    }

    private fun show(items: List<DocumentItem>) {
        scene.start(items, recent = StartReturnScene.RecentRead.Documents(items)) { Host() }
        scene.settle()
    }

    /** A tab switch as the app's makes it: Start stays below, one entry above it. */
    private fun switchTo(route: String) {
        composeRule.runOnUiThread {
            nav.navigate(route) {
                popUpTo(START) { saveState = true }
                launchSingleTop = true
                restoreState = true
            }
        }
        scene.settle()
        assertEquals(route, committedRoute())
        assertFalse("Start left the composition", startIsComposed())
    }

    private fun assertDokumentyFilter() {
        assertEquals("folder", FolderFilter.All, scene.viewModel.currentFilter.value)
        assertEquals("query", "", scene.viewModel.searchQuery.value)
        assertEquals("category", null, scene.viewModel.categoryFilter.value)
        assertEquals("quick filter", null, scene.viewModel.quickFilter.value)
    }

    private fun committedRoute(): String? = nav.currentBackStackEntry?.destination?.route

    private fun startIsComposed(): Boolean = scene.instances[startKey]?.let { it in scene.composedInstances } == true

    private fun foldersRows(): List<Long> =
        (scene.pageOf(foldersEntry)?.uiState as? DocumentsUiState.Success)?.documents?.map { it.id }.orEmpty()

    @Composable
    private fun Host() {
        val navController = rememberNavController()
        nav = navController
        NavHost(
            navController = navController,
            startDestination = START,
            enterTransition = { BeamPageTransition.enter(reducedMotion = false) },
            exitTransition = { BeamPageTransition.exit(reducedMotion = false) },
            popEnterTransition = { BeamPageTransition.enter(reducedMotion = false) },
            popExitTransition = { BeamPageTransition.exit(reducedMotion = false) }
        ) {
            composable(START) { entry -> scene.NavHostRoute(startEntry, navController, entry) }
            composable(FOLDERS) { entry -> scene.NavHostRoute(foldersEntry, navController, entry) }
            composable(DUE_DATES) { Text("Terminy") }
        }
    }

    /** Holds the clock, runs [change] and steps [count] frames, calling [eachFrame] after each. */
    private fun frames(count: Int, change: () -> Unit = {}, eachFrame: (Int) -> Unit = {}) {
        composeRule.mainClock.autoAdvance = false
        composeRule.runOnUiThread(change)
        repeat(count) { frame ->
            composeRule.mainClock.advanceTimeByFrame()
            eachFrame(frame)
        }
    }

    private fun release() {
        composeRule.mainClock.autoAdvance = true
        scene.settle()
    }

    private fun backEvent(progress: Float) = BackEventCompat(0f, 0f, progress, BackEventCompat.EDGE_LEFT)

    private companion object {
        const val TAG = "TabRootBackGesture"
        const val START = "documents"
        const val FOLDERS = "folders"
        const val DUE_DATES = "dueDates"
        const val GESTURE_FRAMES = 4

        const val LIBRARY_SIZE = 12

        val foldersEntry = DocumentsRouteEntry(DocumentsTopLevelMode.Folders)
        val startKey = startEntry.surfaceKey
        val foldersKey = foldersEntry.surfaceKey
    }
}
