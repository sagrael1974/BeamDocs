package com.rafaelpaula.beamdocs.navigation

import android.util.Log
import androidx.activity.BackEventCompat
import androidx.activity.ComponentActivity
import androidx.compose.material3.Text
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.rafaelpaula.beamdocs.core.navigation.Routes
import com.rafaelpaula.beamdocs.core.ui.theme.ScannerAppTheme
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentThumbnailHandoff
import com.rafaelpaula.beamdocs.documents.ui.contract.NormalizedBoundsUi
import kotlinx.coroutines.channels.Channel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Detail leaves once (BeamDocs_App_Flow.md -> Document Detail): a return from Detail acts only
 * while that Detail entry is the committed current back stack entry, so a second return inside
 * one exit transition does not pop the surface under Detail.
 *
 * Real production parts: [navigateBackFromDocumentDetail], [DocumentDetailListBackHandler],
 * [beginDocumentDetailNavigation] / [beginDocumentDetailFadeNavigation], the
 * [DocumentTransitionCoordinator] and the app's Detail motion.
 *
 * MODEL, not production: the Detail destination itself. The real one hosts
 * `DocumentDetailRoute`, whose view model needs Hilt and the data layer, which this
 * instrumented test cannot host. Two of its parts are modelled here from
 * `DocumentWorkspaceDestinations.kt`:
 * - `DocumentDetailEvents`' `LaunchedEffect(Unit)` collector that turns `NavigateBack` into
 *   `navigation.onNavigateBack` (here: a per-entry channel collected in `LaunchedEffect(Unit)`);
 * - the destination's `DisposableEffect` that reports composed/disposed Detail content to the
 *   coordinator.
 * Not covered: the real view model emitting `NavigateBack` (delete, orphan delete, `BackClick`)
 * and its telemetry; the production shell's own Back handling outside Detail.
 */
@RunWith(AndroidJUnit4::class)
class DetailReturnOnceInstrumentedTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private lateinit var nav: NavHostController
    private val coordinator = DocumentTransitionCoordinator()
    private val eventChannels = mutableMapOf<String, Channel<Unit>>()
    private var returnCalls = 0

    /** AC1: system Back during the delete tail, then the delete's NavigateBack, over Start. */
    @Test
    fun backThenNavigateBackOverStartKeepsTheSameStartEntry() {
        setHost()
        val startId = currentEntryId()
        val detailId = openDetail(TopLevelDestinationKey.Home)

        backThenNavigateBackDuringExit(detailId)

        assertEquals("both returns delivered", 2, returnCalls)
        assertCurrent(Routes.DOCUMENTS, startId)
        assertNull("nothing under Start", previousRoute())
    }

    /** AC2: the same over Folders (Start -> Folders -> Detail). */
    @Test
    fun backThenNavigateBackOverFoldersKeepsTheSameFoldersEntry() {
        setHost()
        val foldersId = openFolders()
        val detailId = openDetail(TopLevelDestinationKey.Folders)

        backThenNavigateBackDuringExit(detailId)

        assertEquals("both returns delivered", 2, returnCalls)
        assertCurrent(Routes.FOLDERS, foldersId)
        assertEquals(Routes.DOCUMENTS, previousRoute())
    }

    /** AC3: two NavigateBack events within one exit over Folders (item 12's double tap, modelled). */
    @Test
    fun twoNavigateBacksInOneExitOverFoldersLeaveOnce() {
        setHost()
        val foldersId = openFolders()
        val detailId = openDetail(TopLevelDestinationKey.Folders)

        composeRule.mainClock.autoAdvance = false
        composeRule.runOnIdle { sendNavigateBack(detailId) }
        advanceIntoExit()
        composeRule.runOnIdle {
            assertTrue("old Detail still animating out", coordinator.detailOnScreen)
            sendNavigateBack(detailId)
        }
        finishMotion()

        assertEquals("both returns delivered", 2, returnCalls)
        assertCurrent(Routes.FOLDERS, foldersId)
        assertEquals(Routes.DOCUMENTS, previousRoute())
    }

    /** AC4: an old Detail's late return after a newer Detail entry of the same document is current. */
    @Test
    fun aLateReturnFromAnOldDetailLeavesTheNewerDetailAndItsHandoff() {
        setHost()
        val oldDetailId = openDetail(TopLevelDestinationKey.Home)

        composeRule.mainClock.autoAdvance = false
        composeRule.runOnIdle { composeRule.activity.onBackPressedDispatcher.onBackPressed() }
        advanceIntoExit()
        composeRule.runOnIdle {
            beginDocumentDetailFadeNavigation(nav, coordinator, DocumentId, thumbnailUri = ThumbnailUri)
        }
        composeRule.mainClock.advanceTimeByFrame()
        val newDetailId = currentEntryId()
        composeRule.runOnIdle {
            assertFalse("a newer Detail entry", newDetailId == oldDetailId)
            assertEquals(Routes.DOCUMENT_DETAIL, nav.currentDestination?.route)
            sendNavigateBack(oldDetailId)
        }
        finishMotion()

        assertEquals("both returns delivered", 2, returnCalls)
        assertCurrent(Routes.DOCUMENT_DETAIL, newDetailId)
        composeRule.runOnIdle {
            assertNotNull("newer handoff kept", coordinator.thumbnailHandoffFor(DocumentId))
        }
    }

    /** AC5: the current Detail with nothing beneath it still reaches the origin fallback once. */
    @Test
    fun aCurrentDetailWithNothingBeneathFallsBackToItsOrigin() {
        setHost()
        // Detail as the only entry, with a Folders origin, as after a deep entry with the list gone.
        composeRule.runOnIdle {
            coordinator.begin(
                origin = DocumentTransitionOrigin(DocumentId, TopLevelDestinationKey.Folders),
                thumbnailHandoff = DocumentThumbnailHandoff(
                    cacheKey = "test-thumbnail",
                    thumbnailUri = ThumbnailUri,
                    crop = NormalizedBoundsUi(0f, 0f, 1f, 1f)
                )
            )
            nav.navigate(Routes.documentDetail(DocumentId)) {
                popUpTo(Routes.DOCUMENTS) { inclusive = true }
            }
        }
        composeRule.waitForIdle()
        val detailId = currentEntryId()
        composeRule.runOnIdle {
            assertEquals(Routes.DOCUMENT_DETAIL, nav.currentDestination?.route)
            assertNull("nothing beneath Detail", nav.previousBackStackEntry)
        }

        composeRule.runOnIdle { sendNavigateBack(detailId) }
        composeRule.waitForIdle()

        assertEquals("one return", 1, returnCalls)
        composeRule.runOnIdle { assertEquals(Routes.FOLDERS, nav.currentDestination?.route) }
    }

    /**
     * AC6: after a pop the navigation host owns (it does not call `beginReturnTransition`), a
     * stale return during the exit leaves the coordinator untouched; disposal still clears it.
     */
    @Test
    fun aStaleReturnDuringTheExitLeavesTheCoordinatorToDisposal() {
        setHost()
        val startId = currentEntryId()
        val detailId = openDetail(TopLevelDestinationKey.Home)
        composeRule.runOnIdle { coordinator.completeDetailEntry() }

        composeRule.mainClock.autoAdvance = false
        composeRule.runOnIdle { nav.popBackStack() }
        advanceIntoExit()
        val before = composeRule.runOnIdle { coordinatorSnapshot() }
        composeRule.runOnIdle {
            assertTrue("old Detail still animating out", coordinator.detailOnScreen)
            sendNavigateBack(detailId)
        }
        composeRule.mainClock.advanceTimeByFrame()
        composeRule.runOnIdle {
            assertEquals("stale return left the coordinator", before, coordinatorSnapshot())
            assertEquals(DocumentFlowChromeState.Detail, coordinator.chromeState)
        }
        finishMotion()

        assertEquals("stale return delivered", 1, returnCalls)
        assertCurrent(Routes.DOCUMENTS, startId)
        composeRule.runOnIdle {
            assertFalse("Detail disposed", coordinator.detailOnScreen)
            assertEquals("list chrome restored", DocumentFlowChromeState.List, coordinator.chromeState)
            assertNull("old handoff cleared", coordinator.thumbnailHandoffFor(DocumentId))
            assertNull("origin cleared", coordinator.origin)
        }
    }

    /**
     * AC7: a held then cancelled Back gesture through the real list Back handler and the real
     * helper keeps the same Detail entry and handoff; a fresh committed Back then returns once.
     */
    @Test
    fun aCancelledGestureKeepsDetailAndAFreshBackReturnsOnce() {
        setHost()
        val foldersId = openFolders()
        val detailId = openDetail(TopLevelDestinationKey.Folders)
        val dispatcher = composeRule.activity.onBackPressedDispatcher

        composeRule.runOnIdle {
            dispatcher.dispatchOnBackStarted(backEvent(progress = 0f))
            dispatcher.dispatchOnBackProgressed(backEvent(progress = 0.6f))
            dispatcher.dispatchOnBackCancelled()
        }
        composeRule.waitForIdle()

        assertEquals("no return on cancel", 0, returnCalls)
        assertCurrent(Routes.DOCUMENT_DETAIL, detailId)
        composeRule.runOnIdle {
            assertNotNull("handoff kept", coordinator.thumbnailHandoffFor(DocumentId))
            assertFalse(coordinator.chromeState == DocumentFlowChromeState.ExitingDetail)
        }

        composeRule.runOnIdle {
            dispatcher.dispatchOnBackStarted(backEvent(progress = 0f))
            dispatcher.dispatchOnBackProgressed(backEvent(progress = 0.6f))
            dispatcher.onBackPressed()
        }
        composeRule.waitForIdle()

        assertEquals("one return", 1, returnCalls)
        assertCurrent(Routes.FOLDERS, foldersId)
        assertEquals(Routes.DOCUMENTS, previousRoute())
        assertFalse(composeRule.activity.isFinishing)
    }

    /**
     * A Detail still on the back stack but covered by another destination (the paywall in the
     * app, a stand-in route here) does not return: its late return no longer pops the cover.
     */
    @Test
    fun aReturnFromACoveredDetailLeavesTheCoverInPlace() {
        setHost()
        val detailId = openDetail(TopLevelDestinationKey.Home)

        composeRule.mainClock.autoAdvance = false
        composeRule.runOnIdle { nav.navigate(CoverRoute) }
        composeRule.mainClock.advanceTimeByFrame()
        val coverId = currentEntryId()
        composeRule.runOnIdle {
            assertTrue("covered Detail still composed", coordinator.detailOnScreen)
            sendNavigateBack(detailId)
        }
        finishMotion()

        assertEquals("return delivered", 1, returnCalls)
        assertCurrent(CoverRoute, coverId)
        assertEquals(Routes.DOCUMENT_DETAIL, previousRoute())
        composeRule.runOnIdle {
            assertNotNull("handoff kept", coordinator.thumbnailHandoffFor(DocumentId))
            assertFalse(coordinator.chromeState == DocumentFlowChromeState.ExitingDetail)
        }
    }
    private fun backThenNavigateBackDuringExit(detailId: String) {
        composeRule.mainClock.autoAdvance = false
        composeRule.runOnIdle { composeRule.activity.onBackPressedDispatcher.onBackPressed() }
        advanceIntoExit()
        composeRule.runOnIdle {
            assertTrue("old Detail still animating out", coordinator.detailOnScreen)
            sendNavigateBack(detailId)
        }
        finishMotion()
    }

    /** About a fifth of the Detail exit: the popped Detail is still composed. */
    private fun advanceIntoExit() {
        composeRule.mainClock.advanceTimeByFrame()
        composeRule.mainClock.advanceTimeBy(ExitStepMillis)
    }

    private fun finishMotion() {
        composeRule.mainClock.advanceTimeBy(ExitStepMillis)
        composeRule.mainClock.autoAdvance = true
        composeRule.waitForIdle()
    }

    private fun sendNavigateBack(detailEntryId: String) {
        assertTrue(eventChannels.getValue(detailEntryId).trySend(Unit).isSuccess)
    }

    private fun openFolders(): String {
        composeRule.runOnIdle { nav.navigate(Routes.FOLDERS) }
        composeRule.waitForIdle()
        return currentEntryId()
    }

    private fun openDetail(originKey: TopLevelDestinationKey): String {
        composeRule.runOnIdle {
            beginDocumentDetailNavigation(
                navController = nav,
                documentTransitionCoordinator = coordinator,
                documentId = DocumentId,
                thumbnailUri = ThumbnailUri,
                originKey = originKey
            )
        }
        composeRule.waitForIdle()
        composeRule.runOnIdle { assertEquals(Routes.DOCUMENT_DETAIL, nav.currentDestination?.route) }
        return currentEntryId()
    }

    private fun currentEntryId(): String = composeRule.runOnIdle { nav.currentBackStackEntry!!.id }

    private fun previousRoute(): String? =
        composeRule.runOnIdle { nav.previousBackStackEntry?.destination?.route }

    private fun assertCurrent(expectedRoute: String, expectedEntryId: String) {
        val (route, id) = composeRule.runOnIdle {
            nav.currentDestination?.route to nav.currentBackStackEntry?.id
        }
        // Routes and frames only; no document data exists in this test.
        Log.i(LogTag, "returns=$returnCalls route=$route sameEntry=${id == expectedEntryId}")
        assertEquals("route", expectedRoute, route)
        assertEquals("same entry", expectedEntryId, id)
    }

    private fun coordinatorSnapshot() = listOf(
        coordinator.chromeState,
        coordinator.origin,
        coordinator.thumbnailHandoffFor(DocumentId),
        coordinator.detailOnScreen
    )

    private fun backEvent(progress: Float) = BackEventCompat(
        touchX = 10f,
        touchY = 500f,
        progress = progress,
        swipeEdge = BackEventCompat.EDGE_LEFT
    )

    private fun setHost() {
        val motion = DocumentDetailMotion(reducedMotion = false, shiftPx = ShiftPx)
        composeRule.setContent {
            ScannerAppTheme {
                nav = rememberNavController()
                NavHost(navController = nav, startDestination = Routes.DOCUMENTS) {
                    composable(
                        route = Routes.DOCUMENTS,
                        exitTransition = { documentDetailSourceExit(motion) },
                        popEnterTransition = { documentDetailSourcePopEnter(motion) }
                    ) { Text("start") }
                    composable(
                        route = Routes.FOLDERS,
                        exitTransition = { documentDetailSourceExit(motion) },
                        popEnterTransition = { documentDetailSourcePopEnter(motion) }
                    ) { Text("folders") }
                    composable(CoverRoute) { Text("cover") }
                    composable(
                        route = Routes.DOCUMENT_DETAIL,
                        arguments = listOf(navArgument("id") { type = NavType.LongType }),
                        enterTransition = { documentDetailEnter(motion) },
                        popExitTransition = { documentDetailPopExit(motion) }
                    ) { entry ->
                        val id = entry.arguments!!.getLong("id")
                        val onNavigateBack = {
                            returnCalls += 1
                            navigateBackFromDocumentDetail(
                                navController = nav,
                                documentTransitionCoordinator = coordinator,
                                documentId = id,
                                detailEntryId = entry.id
                            )
                        }
                        // Model of the destination's DisposableEffect in DocumentWorkspaceDestinations.
                        DisposableEffect(entry.id) {
                            coordinator.onDetailContentComposed(entry.id)
                            onDispose {
                                coordinator.onDetailContentDisposed(
                                    entryId = entry.id,
                                    entryPopped = runCatching {
                                        nav.getBackStackEntry(Routes.DOCUMENT_DETAIL).id != entry.id
                                    }.getOrDefault(true),
                                    detailStillCurrent =
                                        nav.currentDestination?.route == Routes.DOCUMENT_DETAIL
                                )
                            }
                        }
                        val previousRoute = remember(entry.id) {
                            nav.previousBackStackEntry?.destination?.route
                        }
                        DocumentDetailListBackHandler(previousRoute = previousRoute) { onNavigateBack() }
                        // Model of DocumentDetailEvents' LaunchedEffect(Unit) NavigateBack collector.
                        val events = remember(entry.id) {
                            Channel<Unit>(Channel.UNLIMITED).also { eventChannels[entry.id] = it }
                        }
                        LaunchedEffect(Unit) {
                            for (event in events) onNavigateBack()
                        }
                        Text("detail")
                    }
                }
            }
        }
        composeRule.waitForIdle()
    }
}

private const val DocumentId = 7L
private const val ShiftPx = 120
private const val ExitStepMillis = 48L
private const val ThumbnailUri = "content://test/thumbnail"
private const val LogTag = "DetailReturnOnce"
/** Stand-in for a destination that covers Detail, such as the paywall. */
private const val CoverRoute = "cover"
