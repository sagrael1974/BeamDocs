package com.rafaelpaula.beamdocs.documents.ui.list

import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performScrollToNode
import androidx.lifecycle.Lifecycle
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.rafaelpaula.beamdocs.core.navigation.DocumentListFilter
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentItem
import com.rafaelpaula.beamdocs.folders.domain.model.FolderFilter
import com.rafaelpaula.beamdocs.folders.domain.model.FolderItem
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * App Flow, Start / Home Route, "Return to Start", on a device: the route's production binding
 * ([StartReturnScene.ProductionBindingRoute]) with the real [DocumentsViewModel] over in-memory
 * fakes. The streams' mapping runs on a test dispatcher the test drives, independent of the Compose
 * clock, so a read after the return is held until every return frame is measured. No route fade:
 * f0 is the first frame after the surface change. Synthetic documents only.
 */
@RunWith(AndroidJUnit4::class)
class StartReturnInstrumentedTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val scene = StartReturnScene(composeRule)
    private var screen by mutableStateOf<Screen>(Screen.Start)

    /** Start's current-entry input; a Box host has no back stack, so the test sets it as NavHost would. */
    private var startCurrent by mutableStateOf(true)

    @After
    fun tearDown() = scene.tearDown()

    /** AC6(a) of the freshness slice: a document deleted while away is gone from the first frame. */
    @Test
    fun aDocumentDeletedWhileAwayIsGoneFromTheFirstReturnFrame() {
        show(StartReturnScene.documents(2))
        val field = searchFieldTop()
        assertCards(present = listOf(X, Y), absent = emptyList())

        leaveToOtherScreen()
        Thread.sleep(AWAY_MILLIS)
        scene.repository.documents.value = scene.repository.documents.value.filterNot { it.id == X }
        scene.settle()

        returnAndAssertEveryFrame("deleted while away") {
            assertCards(present = listOf(Y), absent = listOf(X))
            assertEquals("search field top", field, searchFieldTop(), onePixel)
        }
        assertCards(present = listOf(Y), absent = listOf(X))
    }

    /** The same, when Start's composition is kept and only stopped. */
    @Test
    fun aDocumentDeletedWhileStoppedIsGoneWhenTheKeptCompositionResumes() {
        show(StartReturnScene.documents(2))
        val field = searchFieldTop()

        composeRule.runOnUiThread { scene.lifecycle.moveTo(Lifecycle.State.CREATED) }
        composeRule.waitForIdle()
        Thread.sleep(AWAY_MILLIS)
        scene.repository.documents.value = scene.repository.documents.value.filterNot { it.id == X }
        scene.settle()

        returnAndAssertEveryFrame("deleted while stopped", resume = { scene.lifecycle.moveTo(Lifecycle.State.RESUMED) }) {
            assertCards(present = listOf(Y), absent = listOf(X))
            assertEquals("search field top", field, searchFieldTop(), onePixel)
        }
    }

    /** A plain return with nothing changed keeps the header and the anchor in place. */
    @Test
    fun aPlainReturnByBackKeepsTheHeaderAndTheScrolledAnchor() {
        show(StartReturnScene.documents(8))
        composeRule.onNodeWithTag(DocumentListTestTags.List).performScrollToNode(scene.card(ANCHOR))
        composeRule.waitForIdle()
        val anchorBefore = cardTop(ANCHOR)
        val field = searchFieldTop()

        leaveToOtherScreen()
        Thread.sleep(AWAY_MILLIS)
        scene.settle()

        returnAndAssertEveryFrame("plain return", resume = { composeRule.activity.onBackPressedDispatcher.onBackPressed() }) {
            assertEquals("anchor top", anchorBefore, cardTop(ANCHOR), onePixel)
            assertEquals("search field top", field, searchFieldTop(), onePixel)
        }
    }

    /**
     * AC1(a): Ulubione with "Ostatnie" -> Start. A document deleted while away, with every read
     * finished before the return, is gone from f0 and the bento counts are the new ones.
     */
    @Test
    fun startFromFavoritesWithTheRecentFilterIsSettledFromTheFirstFrame() {
        show(StartReturnScene.documents(8))
        val split = topBarBottom()
        composeRule.runOnUiThread { screen = Screen.Favorites }
        scene.settle()
        composeRule.runOnUiThread { scene.viewModel.onAction(DocumentsAction.SetQuickFilter(QuickFilter.Recent)) }
        scene.settle()
        scene.repository.documents.value = scene.repository.documents.value.filterNot { it.id == NEWEST }
        scene.settle()
        assertEquals("filter of the path", QuickFilter.Recent, scene.viewModel.quickFilter.value)

        val frames = returnToStartAndAssertSettledFrames("favorites with recent", split)

        frames.forEachIndexed { index, frame ->
            assertTrue("f$index: card of the deleted document", NEWEST !in frame.cards)
            assertTrue("f$index: library count", frame.libraryCount)
            assertTrue("f$index: unfiled count", frame.unfiledCount)
        }
    }

    /** AC1(b): Back from the nested "Wszystkie" list. */
    @Test
    fun startBackFromTheAllListIsSettledFromTheFirstFrame() = backFromNestedList(DocumentListFilter.ALL)

    /** AC1(b): Back from the nested "Ostatnio dodane" list. */
    @Test
    fun startBackFromTheRecentListIsSettledFromTheFirstFrame() = backFromNestedList(DocumentListFilter.RECENT)

    /** AC1(b): Back from the nested "Bez folderu" list. */
    @Test
    fun startBackFromTheUnfiledListIsSettledFromTheFirstFrame() = backFromNestedList(DocumentListFilter.UNASSIGNED)

    /**
     * AC1(c): Foldery with a folder open -> Start. The Folders owner is set up as its route's entry
     * effect does, without composing that route (its search needs `hiltViewModel()`).
     */
    @Test
    fun startFromFoldersWithAFolderOpenIsSettledFromTheFirstFrame() {
        show(StartReturnScene.documents(8))
        val split = topBarBottom()
        // As in NavHost, Start stops being the current entry before the next surface claims; its
        // composition is still present when Folders claims below.
        composeRule.runOnUiThread { startCurrent = false }
        composeRule.waitForIdle()
        composeRule.runOnUiThread {
            screen = Screen.Other
            val folders = RouteEntryResetGuard.SurfaceKey(DocumentsTopLevelMode.Folders, null)
            assertTrue("folders took over", scene.viewModel.entryResetGuard.shouldResetOnEntry(folders))
            scene.viewModel.enterTopLevel(DocumentsTopLevelMode.Folders)
            scene.viewModel.onAction(DocumentsAction.SetFilter(FolderFilter.Folder(id = FOLDER_ID, name = "Folder")))
        }
        scene.settle()
        assertTrue("filter of the path", scene.viewModel.currentFilter.value is FolderFilter.Folder)
        composeRule.runOnUiThread { startCurrent = true }

        returnToStartAndAssertSettledFrames("folders with a folder open", split)
    }

    /**
     * AC2(a): the last document deleted while the "Bez folderu" list was shown. Start is the empty
     * Start from f0 - its header has no field and no `Dodaj plik` - and the welcome arrives with
     * its own animation.
     */
    @Test
    fun anEmptiedLibraryReturnsToTheEmptyStartFromTheFirstFrame() {
        show(StartReturnScene.documents(1))
        composeRule.runOnUiThread { screen = Screen.Nested(DocumentListFilter.UNASSIGNED) }
        scene.settle()
        scene.repository.documents.value = emptyList()
        scene.settle()
        assertTrue("Start's entry is pending", scene.viewModel.entryResetGuard.isResetPending(startEntry.surfaceKey))

        stepReturnFrames("emptied library", resume = { screen = Screen.Start }) { frame ->
            assertEquals("f$frame: page", "Empty(HomePreview)", scene.pageOf(startEntry).kind())
            assertEquals("f$frame: header", StartReturnScene.StartHeader(topBar = 1, searchField = 0, addFile = 0, skeleton = 0), scene.startHeader())
            assertEquals("f$frame: cards", emptySet<Long>(), scene.composedCards())
        }
        assertEquals("welcome", 1, scene.count(hasText(scene.string(R.string.no_documents_title))))
    }

    /**
     * AC2(b): a library with folders and no documents. From f0 the page and the header are the
     * settled Start's.
     */
    @Test
    fun aStartWithOnlyFoldersReturnsAsTheSettledStartFromTheFirstFrame() {
        val folder = FolderItem(id = FOLDER_ID, name = "Folder", createdAt = 0L)
        show(emptyList(), FakeFoldersRepository(folders = MutableStateFlow(listOf(folder))))
        val settledPage = scene.pageOf(startEntry).kind()
        val settledHeader = scene.startHeader()
        val settledWelcome = scene.count(hasText(scene.string(R.string.no_documents_title)))
        assertEquals("settled page", "Success(HomePreview)", settledPage)
        composeRule.runOnUiThread { screen = Screen.Nested(DocumentListFilter.UNASSIGNED) }
        scene.settle()

        stepReturnFrames("only folders", resume = { screen = Screen.Start }) { frame ->
            assertEquals("f$frame: page", settledPage, scene.pageOf(startEntry).kind())
            assertEquals("f$frame: header", settledHeader, scene.startHeader())
        }
        assertEquals("welcome after its animation", settledWelcome, scene.count(hasText(scene.string(R.string.no_documents_title))))
        assertEquals("header after the return", settledHeader, scene.startHeader())
    }

    private fun backFromNestedList(filter: DocumentListFilter) {
        show(StartReturnScene.documents(8))
        val split = topBarBottom()
        composeRule.runOnUiThread { screen = Screen.Nested(filter) }
        scene.settle()
        val view = documentListEntryView(filter)
        assertEquals("filter of the path", view.currentFilter, scene.viewModel.currentFilter.value)
        assertEquals("quick filter of the path", view.quickFilter, scene.viewModel.quickFilter.value)

        returnToStartAndAssertSettledFrames("back from ${filter.routeKey}", split)
    }

    /**
     * AC1: returns to Start and checks every frame from f0: the presented page is Start's preview
     * result, never loading; the header has its field and `Dodaj plik`; the cards are the settled
     * Start's; the content band carries at least 95% of the settled frame's ink.
     */
    private fun returnToStartAndAssertSettledFrames(phase: String, split: Int): List<ReturnFrame> {
        assertTrue("$phase: Start's entry is pending", scene.viewModel.entryResetGuard.isResetPending(startEntry.surfaceKey))
        val frames = mutableListOf<ReturnFrame>()
        stepReturnFrames(phase, resume = { screen = Screen.Start }) {
            val image = scene.capture()
            frames += ReturnFrame(
                page = scene.pageOf(startEntry).kind(),
                header = scene.startHeader(),
                cards = scene.composedCards(),
                contentInk = scene.ink(image, split, image.height),
                libraryCount = bentoCountsMatch(onThisPhone = true),
                unfiledCount = bentoCountsMatch(onThisPhone = false)
            )
        }
        val settled = scene.capture()
        val settledInk = scene.ink(settled, split, settled.height)
        val settledCards = scene.composedCards()
        assertTrue("$phase: settled cards", settledCards.isNotEmpty())
        frames.forEachIndexed { index, frame ->
            val at = "$phase, f$index"
            assertEquals("$at: page", "Success(HomePreview)", frame.page)
            assertEquals("$at: header", StartReturnScene.StartHeader(topBar = 1, searchField = 1, addFile = 1, skeleton = 0), frame.header)
            assertEquals("$at: cards", settledCards, frame.cards)
            assertTrue("$at: content ink ${frame.contentInk / settledInk}", frame.contentInk >= CONTENT_INK_MIN * settledInk)
        }
        return frames
    }

    private fun bentoCountsMatch(onThisPhone: Boolean): Boolean {
        val count = scene.repository.documents.value.size
        val matcher = if (onThisPhone) {
            hasTestTag(DocumentListTestTags.HomeTileOnThisPhone) and
                hasContentDescription(scene.plural(R.plurals.home_tile_documents, count), substring = true)
        } else {
            hasTestTag(DocumentListTestTags.HomeTileUnfiled) and
                hasAnyDescendant(hasText(scene.plural(R.plurals.home_tile_unfiled, count), substring = true))
        }
        return scene.count(matcher) == 1
    }

    private fun show(items: List<DocumentItem>, folders: FakeFoldersRepository = FakeFoldersRepository()) {
        scene.start(items, folders) { Host() }
        scene.settle()
    }

    @Composable
    private fun Host() {
        val holder = rememberSaveableStateHolder()
        Box(modifier = Modifier.fillMaxSize()) {
            when (val current = screen) {
                Screen.Start -> holder.SaveableStateProvider("start") { scene.ProductionBindingRoute(startEntry, isCurrentBackStackEntry = startCurrent) }
                Screen.Favorites -> holder.SaveableStateProvider("favorites") {
                    scene.ProductionBindingRoute(DocumentsRouteEntry(topLevelMode = DocumentsTopLevelMode.Favorites), isCurrentBackStackEntry = true)
                }
                is Screen.Nested -> holder.SaveableStateProvider("nested-${current.filter.routeKey}") {
                    scene.ProductionBindingRoute(
                        DocumentsRouteEntry(topLevelMode = DocumentsTopLevelMode.Home, documentListFilter = current.filter),
                        isCurrentBackStackEntry = true
                    )
                }
                Screen.Other -> {
                    BackHandler { scene.lifecycle.moveTo(Lifecycle.State.RESUMED); screen = Screen.Start }
                    Text("Another screen")
                }
            }
        }
    }

    /** The route is stopped and leaves the composition, as a navigation to another screen does. */
    private fun leaveToOtherScreen() {
        composeRule.runOnUiThread {
            scene.lifecycle.moveTo(Lifecycle.State.CREATED)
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
        resume: () -> Unit = { scene.lifecycle.moveTo(Lifecycle.State.RESUMED); screen = Screen.Start },
        eachFrame: () -> Unit
    ) {
        stepReturnFrames(phase, resume) {
            assertEquals("loading skeleton", 0, scene.startHeader().skeleton)
            eachFrame()
        }
    }

    private fun stepReturnFrames(phase: String, resume: () -> Unit, eachFrame: (Int) -> Unit) =
        scene.stepFrames(phase, RETURN_FRAMES, resume, eachFrame)

    private fun assertCards(present: List<Long>, absent: List<Long>) {
        present.forEach { id -> assertEquals("cards of document $id", 1, scene.cardCount(id)) }
        absent.forEach { id -> assertEquals("cards of document $id", 0, scene.cardCount(id)) }
    }

    private fun cardTop(id: Long): Float {
        assertEquals("cards of document $id", 1, scene.cardCount(id))
        return composeRule.onNode(scene.card(id), useUnmergedTree = true).getUnclippedBoundsInRoot().top.value
    }

    private fun searchFieldTop(): Float {
        val field = hasTestTag(DocumentListTestTags.HomeSearchField) and hasAnyAncestor(hasTestTag(DocumentListTestTags.TopBar))
        assertTrue("search field", scene.count(field) == 1)
        return composeRule.onNode(field, useUnmergedTree = true).getUnclippedBoundsInRoot().top.value
    }

    /** The settled Start header's bottom edge in pixels: header band above, content band below. */
    private fun topBarBottom(): Int =
        composeRule.onAllNodes(hasTestTag(DocumentListTestTags.TopBar), useUnmergedTree = true)
            .fetchSemanticsNodes().single().boundsInRoot.bottom.toInt()

    private val onePixel: Float
        get() = 1f / composeRule.activity.resources.displayMetrics.density

    private class ReturnFrame(
        val page: String,
        val header: StartReturnScene.StartHeader,
        val cards: Set<Long>,
        val contentInk: Float,
        val libraryCount: Boolean,
        val unfiledCount: Boolean
    )

    private sealed interface Screen {
        data object Start : Screen
        data object Favorites : Screen
        data class Nested(val filter: DocumentListFilter) : Screen
        data object Other : Screen
    }

    private companion object {
        const val X = 2L
        const val Y = 1L
        const val NEWEST = 8L
        const val FOLDER_ID = 41L

        /** The fourth card of the eight-document Start: ids run 8 down to 3 in the preview. */
        const val ANCHOR = 5L

        /** Past the five seconds the preview used to keep reading for. */
        const val AWAY_MILLIS = 6_000L

        /** f0-f20 and the frames after them. */
        const val RETURN_FRAMES = 30
        const val CONTENT_INK_MIN = 0.95f
    }
}
