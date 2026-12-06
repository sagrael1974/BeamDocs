package com.rafaelpaula.beamdocs.documents.ui.list

import android.graphics.Bitmap
import android.util.Log
import androidx.activity.BackEventCompat
import androidx.activity.ComponentActivity
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.performClick
import androidx.lifecycle.Lifecycle
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.rafaelpaula.beamdocs.core.navigation.DocumentListFilter
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.theme.BeamPageTransition
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentItem
import com.rafaelpaula.beamdocs.folders.domain.model.FolderFilter
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Back while the surface it returns to is still composed: the documents routes as real `NavHost`
 * destinations with the app's shell page transition (`BeamPageTransition`), each under its own
 * destination lifecycle, the current-entry input derived from the back stack as the app derives it.
 * The clock is held from the navigation on; Back lands [TAKEOVER_FRAMES] frames after it, inside the
 * ~220 ms transition, once the opened list has claimed the shared state. App Flow "Return to Start"
 * (vi), the return during the transition. Synthetic documents only; logs carry frame data only.
 */
@RunWith(AndroidJUnit4::class)
class BackDuringTransitionInstrumentedTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val scene = StartReturnScene(composeRule)
    private lateinit var nav: NavHostController
    private var startRoute = START
    private val documents = StartReturnScene.documents(8)
    private val observer = CoroutineScope(Dispatchers.Main.immediate)
    private val image: File by lazy { syntheticImage() }

    private val guard get() = scene.viewModel.entryResetGuard

    @After
    fun tearDown() {
        observer.cancel()
        scene.tearDown()
        image.delete()
    }

    /**
     * Item 8: Start -> "Bez folderu" -> Back during the overlap. Before Back the list owns the state
     * while Start's composition is still present; from the return's first frame the same Start owns
     * it again with its own view, a selection made then survives the rest of the transition, and a
     * new card reaches it without leaving Start.
     */
    @Test
    fun backFromTheUnfiledListDuringTheOverlapReclaimsTheSameStart() {
        show()
        val start = scene.instances.getValue(startKey)
        assertOverlap(UNFILED, unfiledKey, start)

        val pending = mutableListOf<Boolean>()
        frames(RETURN_FRAMES, change = { nav.popBackStack() }) { frame ->
            pending += guard.isResetPending(startKey)
            if (frame == FIRST_RETURN_FRAME) {
                assertStartOwnsItsView("f$frame")
                composeRule.runOnUiThread { scene.viewModel.onAction(DocumentsAction.ToggleSelection(NEWEST)) }
            }
        }
        Log.i(TAG, "unfiled return: Start pending per frame ${pending.joinToString { if (it) "1" else "0" }}")
        release()

        assertSame("the same Start instance", start, scene.instances[startKey])
        assertEquals("the selection made on the return's first frame", setOf(NEWEST), scene.viewModel.selectedDocumentIds.value)
        composeRule.runOnUiThread { scene.viewModel.onAction(DocumentsAction.ClearSelection) }
        scene.settle()

        val withNew = StartReturnScene.documents(9)
        scene.repository.documents.value = withNew
        scene.recentReads.value = StartReturnScene.RecentRead.Documents(withNew)
        scene.settle()
        assertEquals("the new synthetic card on the same Start", 1, scene.cardCount(9L))
        assertSame("still the same Start instance", start, scene.instances[startKey])
    }

    /** The list's own Back, the app's callback: it pops the list's entry and the same Start reclaims. */
    @Test
    fun theListsBackButtonDuringTheOverlapPopsTheListAndStartReclaims() {
        show()
        val start = scene.instances.getValue(startKey)
        assertOverlap(UNFILED, unfiledKey, start)

        composeRule.onNode(hasContentDescription(scene.string(R.string.back)), useUnmergedTree = true).performClick()
        frames(RETURN_FRAMES) { frame -> if (frame == FIRST_RETURN_FRAME) assertStartOwnsItsView("f$frame") }
        assertEquals("the list's entry popped", START, nav.currentBackStackEntry?.destination?.route)
        release()
        assertSame("the same Start instance", start, scene.instances[startKey])
    }

    /**
     * Start -> "Wszystkie": the reset writes the values the list left, so only the ownership tells.
     * After the return a live query on Start shows its results instead of the held preview.
     */
    @Test
    fun backFromAllDuringTheOverlapFollowsLiveStateAfterTheReclaim() {
        assertReturnFollowsALiveQuery(ALL, DocumentListFilter.ALL)
    }

    /** "Ostatnie" has no Start launcher at this HEAD: route compatibility through the fixture only. */
    @Test
    fun backFromRecentDuringTheOverlapFollowsLiveStateAfterTheReclaim() {
        assertReturnFollowsALiveQuery(RECENT, DocumentListFilter.RECENT)
    }

    /** Foldery -> "Bez folderu" shortcut -> Back: the same Foldery instance owns again and follows the library. */
    @Test
    fun backFromTheFoldersShortcutDuringTheOverlapReclaimsTheSameFolders() {
        startRoute = FOLDERS
        show(expectStart = false)
        val folders = scene.instances.getValue(foldersKey)
        assertOverlap(FOLDERS_UNFILED, unfiledKey, folders)

        frames(RETURN_FRAMES, change = { nav.popBackStack() }) { frame ->
            if (frame == FIRST_RETURN_FRAME) {
                assertFalse("f$frame: Foldery owns", guard.isResetPending(foldersKey))
                assertEquals("f$frame: Foldery's folder", FolderFilter.All, scene.viewModel.currentFilter.value)
            }
        }
        release()
        assertSame("the same Foldery instance", folders, scene.instances[foldersKey])

        scene.repository.documents.value = StartReturnScene.documents(9)
        scene.settle()
        val shown = (scene.pageOf(foldersEntry)?.uiState as? DocumentsUiState.Success)?.documents?.map { it.id }.orEmpty()
        assertTrue("Foldery shows the new synthetic document", 9L in shown)
    }

    /** Back before the list's entry claimed: the list's late claim cannot leave Start pending. */
    @Test
    fun backBeforeTheListClaimedLeavesStartOwningTheState() {
        show()
        var listClaimedBeforeBack = false
        frames(1, change = { nav.navigate(UNFILED) })
        listClaimedBeforeBack = !guard.isResetPending(unfiledKey)
        frames(RETURN_FRAMES, change = { nav.popBackStack() })
        release()
        Log.i(TAG, "early back: list claimed before Back=$listClaimedBeforeBack")
        assertStartOwnsItsView("settled")
    }

    /** A claim by the leaving list after Start reclaimed, forced: Start, the current entry, claims again. */
    @Test
    fun aLateClaimByTheLeavingListIsTakenBackByTheCurrentStart() {
        show()
        assertOverlap(UNFILED, unfiledKey, scene.instances.getValue(startKey))
        frames(RETURN_FRAMES, change = { nav.popBackStack() })
        assertStartOwnsItsView("returned")

        // In the order of the route's claim: the state, then the guard.
        composeRule.runOnUiThread {
            scene.viewModel.enterDocumentList(DocumentListFilter.UNASSIGNED)
            guard.shouldResetOnEntry(unfiledKey)
        }
        frames(2)
        release()
        assertStartOwnsItsView("after the late claim")
    }

    /**
     * Back, then Ulubione before the returning Start left: Ulubione owns the state after the
     * returning Start is disposed; the next valid return to Start claims once.
     */
    @Test
    fun aThirdSurfaceDuringTheReturnKeepsTheStateAndTheNextReturnClaimsOnce() {
        show()
        val start = scene.instances.getValue(startKey)
        assertOverlap(UNFILED, unfiledKey, start)
        frames(2, change = { nav.popBackStack() })
        frames(RETURN_FRAMES, change = { nav.navigate(FAVORITES) })
        release()
        assertFalse("the returning Start left", start in scene.composedInstances)
        assertFalse("Ulubione owns", guard.isResetPending(favoritesKey))
        assertTrue("Start is pending", guard.isResetPending(startKey))

        val claims = startClaims()
        composeRule.runOnUiThread { nav.popBackStack() }
        scene.settle()
        assertEquals("Start's claims on the next return", 1, claims.size)
        assertStartOwnsItsView("next return")
    }

    /**
     * Detail opened above Start and Back during its transition, then a background cycle: the same
     * owner comes back, so the query, the filter and the selection stay.
     */
    @Test
    fun aSameOwnerReturnKeepsTheQueryFilterAndSelection() {
        show()
        composeRule.runOnUiThread {
            scene.viewModel.setSearchQuery(QUERY)
            scene.viewModel.onAction(DocumentsAction.SetQuickFilter(QuickFilter.Recent))
            scene.viewModel.onAction(DocumentsAction.ToggleSelection(NEWEST))
        }
        scene.settle()

        frames(TAKEOVER_FRAMES, change = { nav.navigate(DETAIL) })
        frames(RETURN_FRAMES, change = { nav.popBackStack() })
        release()
        assertSeededStateKept("Detail")

        composeRule.activityRule.scenario.moveToState(Lifecycle.State.CREATED)
        composeRule.activityRule.scenario.moveToState(Lifecycle.State.RESUMED)
        scene.settle()
        assertSeededStateKept("background")
    }

    /**
     * A predictive Back gesture over the list while Start is still composed: its progress and its
     * cancel change nothing, its commit pops the list and Start claims once. The gesture is the
     * nested list's own Back handler's (`DocumentsScreenBehavior`), which acts on commit only.
     */
    @Test
    fun aPredictiveBackChangesNothingUntilItCommits() {
        show()
        assertOverlap(UNFILED, unfiledKey, scene.instances.getValue(startKey))
        val claims = startClaims()
        val dispatcher = composeRule.activity.onBackPressedDispatcher

        frames(GESTURE_FRAMES, change = {
            dispatcher.dispatchOnBackStarted(backEvent(0.1f))
            dispatcher.dispatchOnBackProgressed(backEvent(0.6f))
        })
        assertListKeepsTheState("progress")
        frames(GESTURE_FRAMES, change = { dispatcher.dispatchOnBackCancelled() })
        assertListKeepsTheState("cancel")
        assertEquals("no Start claim before the commit", 0, claims.size)

        frames(RETURN_FRAMES, change = {
            dispatcher.dispatchOnBackStarted(backEvent(0.1f))
            dispatcher.onBackPressed()
        })
        release()
        assertEquals("the list popped on commit", START, nav.currentBackStackEntry?.destination?.route)
        assertEquals("Start's claims after the commit", 1, claims.size)
        assertStartOwnsItsView("committed")
    }

    /**
     * Start's preview fails while nothing collects it during the overlap. The return keeps the last
     * good page, reads once more, and that read failing too is the screen-wide error, not a loop.
     */
    @Test
    fun aPreviewFailingDuringTheOverlapRestartsOnceAfterTheReturn() {
        show()
        assertOverlap(UNFILED, unfiledKey, scene.instances.getValue(startKey))
        scene.recentReads.value = StartReturnScene.RecentRead.Fail
        scene.scheduler.runCurrent()
        val readsBefore = scene.previewReads

        val pages = mutableListOf<String>()
        frames(RETURN_FRAMES, change = { nav.popBackStack() }) { pages += scene.pageOf(startEntry).kind() }
        assertEquals("the last good page while the read is held", "Success(HomePreview)", pages.first())
        release()
        val readsAfterReturn = scene.previewReads - readsBefore
        Log.i(TAG, "failing preview: reads after Back=$readsAfterReturn pages=${pages.distinct()}")
        assertEquals("screen-wide error", "Error", scene.pageOf(startEntry).kind())
        scene.settle()
        assertEquals("no further read", readsBefore + readsAfterReturn, scene.previewReads)
        // The claim lands before Start collects again, so its collector arrives once: one restart read.
        assertEquals("one restart read on the return", 1, readsAfterReturn)
    }

    /**
     * App Flow "Return to Start" (iii) reversed: the leaving list asks for a newer ref, a late preview
     * emission still carries an older one; once the preview reads the current ref, settled Start
     * shows the current ref.
     */
    @Test
    fun theReversedOverlapSettlesStartOnTheCurrentThumbnailRef() {
        show()
        assertOverlap(UNFILED, unfiledKey, scene.instances.getValue(startKey))
        scene.repository.documents.value = withNewestRef(LIBRARY_REF)
        scene.scheduler.runCurrent()
        composeRule.runOnUiThread { scene.viewModel.requestThumbnail(NEWEST, LIBRARY_REF) }
        scene.scheduler.runCurrent()
        assertTrue("the list asked for its new ref", LIBRARY_REF in scene.repository.resolveRequests)

        frames(RETURN_FRAMES, change = { nav.popBackStack() })
        scene.recentReads.value = StartReturnScene.RecentRead.Documents(withNewestRef(OLD_REF))
        scene.scheduler.runCurrent()
        scene.repository.completeResolve(LIBRARY_REF, image.absolutePath)
        scene.scheduler.runCurrent()
        release()
        Log.i(TAG, "reversed thumbnails: after the late emission ref=${refLabel()}")

        val libraryReads = scene.repository.resolveRequests.count { it == LIBRARY_REF }
        scene.recentReads.value = StartReturnScene.RecentRead.Documents(withNewestRef(LIBRARY_REF))
        scene.settle()
        scene.repository.completeResolve(LIBRARY_REF, image.absolutePath)
        scene.settle()
        Log.i(TAG, "reversed thumbnails: reads of the current ref after the return=${scene.repository.resolveRequests.count { it == LIBRARY_REF } - libraryReads}")
        assertEquals("settled Start's thumbnail", LIBRARY_REF, scene.viewModel.resolvedThumbnails.value[NEWEST]?.ref)
    }

    private fun assertReturnFollowsALiveQuery(route: String, filter: DocumentListFilter) {
        show()
        val start = scene.instances.getValue(startKey)
        assertOverlap(route, RouteEntryResetGuard.SurfaceKey(DocumentsTopLevelMode.Home, filter), start)
        frames(RETURN_FRAMES, change = { nav.popBackStack() }) { frame ->
            if (frame == FIRST_RETURN_FRAME) assertStartOwnsItsView("f$frame")
        }
        release()
        assertSame("the same Start instance", start, scene.instances[startKey])

        composeRule.runOnUiThread { scene.viewModel.setSearchQuery(QUERY) }
        scene.settle()
        assertEquals("Start shows the query's results", "Success(Library)", scene.pageOf(startEntry).kind())
    }

    /** Opens [route] with the clock held; after [TAKEOVER_FRAMES] its surface owns the state and [leaving] is composed. */
    private fun assertOverlap(route: String, owner: RouteEntryResetGuard.SurfaceKey, leaving: DocumentsRouteTakeover) {
        frames(TAKEOVER_FRAMES, change = { nav.navigate(route) })
        assertFalse("the opened surface owns the state", guard.isResetPending(owner))
        assertTrue("the leaving surface is still composed", leaving in scene.composedInstances)
        assertTrue("the leaving surface has taken over before", leaving.hasTakenOver)
    }

    private fun assertStartOwnsItsView(phase: String) {
        assertFalse("$phase: Start owns the state", guard.isResetPending(startKey))
        assertEquals("$phase: folder", FolderFilter.All, scene.viewModel.currentFilter.value)
        assertEquals("$phase: query", "", scene.viewModel.searchQuery.value)
        assertEquals("$phase: category", null, scene.viewModel.categoryFilter.value)
        assertEquals("$phase: quick filter", null, scene.viewModel.quickFilter.value)
        assertEquals("$phase: selection", emptySet<Long>(), scene.viewModel.selectedDocumentIds.value)
    }

    private fun assertListKeepsTheState(phase: String) {
        assertEquals("$phase: the list is current", UNFILED, nav.currentBackStackEntry?.destination?.route)
        assertFalse("$phase: the list owns", guard.isResetPending(unfiledKey))
        assertEquals("$phase: the list's folder", FolderFilter.Unfiled, scene.viewModel.currentFilter.value)
    }

    private fun assertSeededStateKept(phase: String) {
        assertFalse("$phase: Start owns", guard.isResetPending(startKey))
        assertEquals("$phase: query", QUERY, scene.viewModel.searchQuery.value)
        assertEquals("$phase: quick filter", QuickFilter.Recent, scene.viewModel.quickFilter.value)
        assertEquals("$phase: selection", setOf(NEWEST), scene.viewModel.selectedDocumentIds.value)
    }

    /** Every time Start's entry stops being pending from now on. */
    private fun startClaims(): List<Unit> {
        val claims = mutableListOf<Unit>()
        var wasPending = guard.isResetPending(startKey)
        composeRule.runOnUiThread {
            observer.launch {
                guard.resetPendingOf(startKey).collect { pending ->
                    if (wasPending && !pending) claims += Unit
                    wasPending = pending
                }
            }
        }
        return claims
    }

    private fun show(expectStart: Boolean = true) {
        scene.start(documents, recent = StartReturnScene.RecentRead.Documents(documents)) { Host() }
        scene.settle()
        if (expectStart) assertEquals("settled Start", "Success(HomePreview)", scene.pageOf(startEntry).kind())
    }

    @Composable
    private fun Host() {
        val navController = rememberNavController()
        nav = navController
        NavHost(
            navController = navController,
            startDestination = startRoute,
            enterTransition = { BeamPageTransition.enter(reducedMotion = false) },
            exitTransition = { BeamPageTransition.exit(reducedMotion = false) },
            popEnterTransition = { BeamPageTransition.enter(reducedMotion = false) },
            popExitTransition = { BeamPageTransition.exit(reducedMotion = false) }
        ) {
            route(START, startEntry, navController)
            route(UNFILED, unfiledEntry, navController)
            route(ALL, DocumentsRouteEntry(DocumentsTopLevelMode.Home, DocumentListFilter.ALL), navController)
            route(RECENT, DocumentsRouteEntry(DocumentsTopLevelMode.Home, DocumentListFilter.RECENT), navController)
            route(FOLDERS, foldersEntry, navController)
            route(FOLDERS_UNFILED, unfiledEntry, navController)
            route(FAVORITES, DocumentsRouteEntry(DocumentsTopLevelMode.Favorites), navController)
            composable(DETAIL) { Text("Detail cover") }
        }
    }

    private fun androidx.navigation.NavGraphBuilder.route(
        name: String,
        entry: DocumentsRouteEntry,
        navController: NavHostController
    ) {
        composable(name) { backStackEntry -> scene.NavHostRoute(entry, navController, backStackEntry) }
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

    private fun withNewestRef(ref: String): List<DocumentItem> =
        documents.map { if (it.id == NEWEST) it.copy(thumbnailRef = ref) else it }

    private fun refLabel(): String = when (scene.viewModel.resolvedThumbnails.value[NEWEST]?.ref) {
        LIBRARY_REF -> "library"
        OLD_REF -> "old"
        null -> "none"
        else -> "other"
    }

    /** A tiny synthetic image the image loader can read. */
    private fun syntheticImage(): File {
        val file = File(InstrumentationRegistry.getInstrumentation().targetContext.cacheDir, "back-during-transition-test.png")
        val bitmap = Bitmap.createBitmap(4, 4, Bitmap.Config.ARGB_8888)
        file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        bitmap.recycle()
        return file
    }

    private companion object {
        const val TAG = "BackDuringTransition"
        const val START = "start"
        const val UNFILED = "list-unfiled"
        const val ALL = "list-all"
        const val RECENT = "list-recent"
        const val FOLDERS = "folders"
        const val FOLDERS_UNFILED = "folders-list-unfiled"
        const val FAVORITES = "favorites"
        const val DETAIL = "detail"
        const val NEWEST = 8L
        const val QUERY = "Document"
        const val LIBRARY_REF = "library-new"
        const val OLD_REF = "preview-old"

        /** Back lands this many frames after the navigation, inside the transition (as AC5(e)). */
        const val TAKEOVER_FRAMES = 4
        const val RETURN_FRAMES = 20
        const val GESTURE_FRAMES = 2

        /** The first frame after Back on which the returning surface owns the state again. */
        const val FIRST_RETURN_FRAME = 0

        val unfiledEntry = DocumentsRouteEntry(DocumentsTopLevelMode.Home, DocumentListFilter.UNASSIGNED)
        val foldersEntry = DocumentsRouteEntry(DocumentsTopLevelMode.Folders)
        val startKey = startEntry.surfaceKey
        val unfiledKey = unfiledEntry.surfaceKey
        val foldersKey = foldersEntry.surfaceKey
        val favoritesKey = DocumentsRouteEntry(DocumentsTopLevelMode.Favorites).surfaceKey
    }
}
