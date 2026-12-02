package com.rafaelpaula.beamdocs.documents.ui.list

import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.viewModelScope
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.rafaelpaula.beamdocs.core.ui.theme.ScannerAppTheme
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentItem
import com.rafaelpaula.beamdocs.documents.ui.contract.ChromeOwnerId
import kotlinx.coroutines.cancel
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestCoroutineScheduler
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * App Flow, Start / Home Route, "Return to Start", on a device: the real [DocumentsRoute] with the
 * real [DocumentsViewModel] over in-memory fakes. The streams' mapping runs on a test dispatcher the
 * test drives, independent of the Compose clock, so a read after the return is held until every
 * return frame is measured. Synthetic documents only.
 */
@RunWith(AndroidJUnit4::class)
class StartReturnInstrumentedTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val scheduler = TestCoroutineScheduler()
    private lateinit var repository: FakeDocumentsRepository
    private lateinit var viewModel: DocumentsViewModel
    private lateinit var routeLifecycle: RouteLifecycle
    private var screen by mutableStateOf(Screen.Start)

    @After
    fun tearDown() {
        if (::viewModel.isInitialized) composeRule.runOnUiThread { viewModel.viewModelScope.cancel() }
    }

    /** AC6(a): a document deleted while Start was away is gone from the first revealed frame. */
    @Test
    fun aDocumentDeletedWhileAwayIsGoneFromTheFirstReturnFrame() {
        show(documents(2))
        val field = searchFieldTop()
        assertCards(present = listOf(X, Y), absent = emptyList())

        leaveToOtherScreen()
        Thread.sleep(AWAY_MILLIS)
        repository.documents.value = repository.documents.value.filterNot { it.id == X }
        settle()

        returnAndAssertEveryFrame("deleted while away") {
            assertCards(present = listOf(Y), absent = listOf(X))
            assertEquals("search field top", field, searchFieldTop(), onePixel)
        }
        assertCards(present = listOf(Y), absent = listOf(X))
    }

    /** AC6(d): the same, when Start's composition is kept and only stopped. */
    @Test
    fun aDocumentDeletedWhileStoppedIsGoneWhenTheKeptCompositionResumes() {
        show(documents(2))
        val field = searchFieldTop()

        composeRule.runOnUiThread { routeLifecycle.moveTo(Lifecycle.State.CREATED) }
        composeRule.waitForIdle()
        Thread.sleep(AWAY_MILLIS)
        repository.documents.value = repository.documents.value.filterNot { it.id == X }
        settle()

        returnAndAssertEveryFrame("deleted while stopped", resume = { routeLifecycle.moveTo(Lifecycle.State.RESUMED) }) {
            assertCards(present = listOf(Y), absent = listOf(X))
            assertEquals("search field top", field, searchFieldTop(), onePixel)
        }
    }

    /** AC6(b) and (e): a plain return with nothing changed keeps the header and the anchor in place. */
    @Test
    fun aPlainReturnByBackKeepsTheHeaderAndTheScrolledAnchor() {
        show(documents(8))
        composeRule.onNodeWithTag(DocumentListTestTags.List).performTouchInput { swipeUp(startY = bottom * 0.6f, endY = bottom * 0.45f) }
        composeRule.waitForIdle()
        val anchorBefore = cardTop(ANCHOR)
        val field = searchFieldTop()

        leaveToOtherScreen()
        Thread.sleep(AWAY_MILLIS)
        settle()

        returnAndAssertEveryFrame("plain return", resume = { composeRule.activity.onBackPressedDispatcher.onBackPressed() }) {
            assertEquals("anchor top", anchorBefore, cardTop(ANCHOR), onePixel)
            assertEquals("search field top", field, searchFieldTop(), onePixel)
        }
    }

    /** AC6(c), diagnostic: back to Start from another tab that has a filter active. */
    @Test
    fun returnFromATabWithAnActiveFilterShowsNoLoadingFrame() {
        show(documents(2))
        composeRule.runOnUiThread { screen = Screen.Favorites }
        composeRule.waitForIdle()
        composeRule.runOnUiThread { viewModel.onAction(DocumentsAction.SetQuickFilter(QuickFilter.Recent)) }
        settle()

        returnAndAssertEveryFrame("tab with a filter", resume = { screen = Screen.Start }) {
            assertCards(present = listOf(X, Y), absent = emptyList())
        }
    }

    private fun show(items: List<DocumentItem>) {
        repository = FakeDocumentsRepository(items)
        composeRule.runOnUiThread {
            routeLifecycle = RouteLifecycle()
            viewModel = createDocumentsViewModel(dispatcher = StandardTestDispatcher(scheduler), repository = repository)
        }
        composeRule.setContent { ScannerAppTheme { Host() } }
        settle()
    }

    @Composable
    private fun Host() {
        val holder = rememberSaveableStateHolder()
        Box(modifier = Modifier.size(width = 360.dp, height = 640.dp)) {
            when (screen) {
                Screen.Start -> holder.SaveableStateProvider("start") { Route(DocumentsTopLevelMode.Home) }
                Screen.Favorites -> holder.SaveableStateProvider("favorites") { Route(DocumentsTopLevelMode.Favorites) }
                Screen.Other -> {
                    BackHandler { routeLifecycle.moveTo(Lifecycle.State.RESUMED); screen = Screen.Start }
                    Text("Another screen")
                }
            }
        }
    }

    @Composable
    private fun Route(mode: DocumentsTopLevelMode) {
        val snackbar = remember { SnackbarHostState() }
        CompositionLocalProvider(LocalLifecycleOwner provides routeLifecycle) {
            DocumentsRoute(
                entry = DocumentsRouteEntry(topLevelMode = mode),
                chrome = DocumentsRouteChrome(
                    snackbarHostState = snackbar,
                    selectionChromeOwnerId = ChromeOwnerId("start-return-test"),
                    onSelectionChromeChanged = { _, _ -> },
                    onScanClick = {},
                    onImportPdfClick = {}
                ),
                navigation = DocumentsRouteNavigation(
                    onNavigateToDetail = { _, _ -> },
                    onNavigateToDocumentReminder = { _, _ -> },
                    onNavigateToReminders = {},
                    onNavigateToSettings = {},
                    onNavigateToSignDocument = { _, _ -> }
                ),
                viewModel = viewModel
            )
        }
    }

    /** The route is stopped and leaves the composition, as a navigation to another screen does. */
    private fun leaveToOtherScreen() {
        composeRule.runOnUiThread {
            routeLifecycle.moveTo(Lifecycle.State.CREATED)
            screen = Screen.Other
        }
        composeRule.waitForIdle()
    }

    /**
     * Returns with the clock held and checks [eachFrame] on every frame from the first one; the
     * reads the return starts are held until all frames are measured, then run.
     */
    private fun returnAndAssertEveryFrame(
        phase: String,
        resume: () -> Unit = { routeLifecycle.moveTo(Lifecycle.State.RESUMED); screen = Screen.Start },
        eachFrame: () -> Unit
    ) {
        composeRule.mainClock.autoAdvance = false
        composeRule.runOnUiThread(resume)
        repeat(RETURN_FRAMES) { frame ->
            composeRule.mainClock.advanceTimeByFrame()
            val loading = composeRule.onAllNodes(hasTestTag(DocumentListTestTags.HomeLoadingSkeleton), useUnmergedTree = true)
                .fetchSemanticsNodes().size
            assertEquals("$phase, frame $frame: loading skeleton", 0, loading)
            try {
                eachFrame()
            } catch (failure: AssertionError) {
                throw AssertionError("$phase, frame $frame: ${failure.message}", failure)
            }
        }
        composeRule.mainClock.autoAdvance = true
        settle()
    }

    /** Runs the streams' held work and lets the main thread deliver it, a few rounds deep. */
    private fun settle() {
        repeat(SETTLE_ROUNDS) {
            scheduler.advanceTimeBy(SETTLE_STEP_MILLIS)
            scheduler.runCurrent()
            composeRule.waitForIdle()
        }
    }

    private fun assertCards(present: List<Long>, absent: List<Long>) {
        present.forEach { id -> assertEquals("cards of document $id", 1, cardCount(id)) }
        absent.forEach { id -> assertEquals("cards of document $id", 0, cardCount(id)) }
    }

    private fun cardCount(id: Long): Int =
        composeRule.onAllNodes(card(id), useUnmergedTree = true).fetchSemanticsNodes().size

    private fun cardTop(id: Long): Float {
        assertEquals("cards of document $id", 1, cardCount(id))
        return composeRule.onNode(card(id), useUnmergedTree = true).getUnclippedBoundsInRoot().top.value
    }

    private fun searchFieldTop(): Float {
        val field = hasTestTag(DocumentListTestTags.HomeSearchField) and hasAnyAncestor(hasTestTag(DocumentListTestTags.TopBar))
        assertTrue("search field", composeRule.onAllNodes(field, useUnmergedTree = true).fetchSemanticsNodes().size == 1)
        return composeRule.onNode(field, useUnmergedTree = true).getUnclippedBoundsInRoot().top.value
    }

    private fun card(id: Long): SemanticsMatcher =
        hasTestTag(DocumentListTestTags.HomeRecentCard) and hasAnyDescendant(hasText("Document $id", substring = true))

    private val onePixel: Float
        get() = 1f / composeRule.activity.resources.displayMetrics.density

    /** Newest first, as the recent query returns them; synthetic, without thumbnails. */
    private fun documents(count: Int): List<DocumentItem> =
        (count.toLong() downTo 1L).map { id -> viewModelTestDocument(id = id, thumbnailRef = null) }

    private enum class Screen { Start, Favorites, Other }

    /** The route's own lifecycle, which the test stops and resumes as the navigation would. */
    private class RouteLifecycle : LifecycleOwner {
        private val registry = LifecycleRegistry(this).apply { currentState = Lifecycle.State.RESUMED }
        override val lifecycle: Lifecycle get() = registry

        fun moveTo(state: Lifecycle.State) {
            registry.currentState = state
        }
    }

    private companion object {
        const val X = 2L
        const val Y = 1L

        /** The fourth card of the eight-document Start: ids run 8 down to 3 in the preview. */
        const val ANCHOR = 5L

        /** Past the five seconds the preview used to keep reading for. */
        const val AWAY_MILLIS = 6_000L
        const val RETURN_FRAMES = 30
        const val SETTLE_ROUNDS = 6
        const val SETTLE_STEP_MILLIS = 500L
    }
}
