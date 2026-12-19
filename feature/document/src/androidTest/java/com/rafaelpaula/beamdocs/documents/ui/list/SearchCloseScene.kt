package com.rafaelpaula.beamdocs.documents.ui.list

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.AndroidComposeTestRule
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.unit.dp
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.test.ext.junit.rules.ActivityScenarioRule
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.theme.ScannerAppTheme
import com.rafaelpaula.beamdocs.documents.domain.ocr.OcrStatus
import com.rafaelpaula.beamdocs.documents.ui.list.folders.FolderHubSearchUiState
import com.rafaelpaula.beamdocs.folders.domain.model.FolderFilter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import kotlin.math.abs

internal typealias SearchCloseRule = AndroidComposeTestRule<ActivityScenarioRule<ComponentActivity>, ComponentActivity>

/**
 * Start shown as the route shows it ([DocumentsRouteTestHost]), with the steps and
 * measurements of the search-close tests (App Flow, Start / Home Route, search overlay). The
 * reference is taken on the scrolled tab before the search opens; every later measurement is
 * compared with it. Synthetic documents only.
 */
internal class SearchCloseScene(private val rule: SearchCloseRule, val surface: Surface) {

    val results = DocumentsRouteTestResults(surface.result(surface.documents, query = ""))

    val onePixel: Float
        get() = 1f / rule.activity.resources.displayMetrics.density

    /**
     * [leading] is composed before the tab, first in focus order, as the app's own chrome is: a
     * focus the tab does not request itself lands there, not on the tab's first control.
     */
    fun show(restoration: StateRestorationTester? = null, leading: (@Composable () -> Unit)? = null) {
        val content: @Composable () -> Unit = {
            ScannerAppTheme {
                Column {
                    leading?.invoke()
                    Box(modifier = Modifier.size(width = 360.dp, height = 420.dp)) {
                        DocumentsRouteTestHost(entry = surface.entry, binding = binding(), results = results)
                    }
                }
            }
        }
        if (restoration != null) restoration.setContent(content) else rule.setContent(content)
        rule.waitForIdle()
    }

    /** Swipes until the list cannot move further: the anchor sits near the list end. */
    fun scrollToEnd() = repeat(EndSwipes) {
        rule.onNodeWithTag(DocumentListTestTags.List).performTouchInput { swipeUp() }
        rule.waitForIdle()
    }

    /** Scrolls to a row far from both ends: the saved position needs a long list to hold. */
    fun scrollToMiddle() {
        rule.onNodeWithTag(DocumentListTestTags.List).performScrollToIndex(MiddleIndex)
        rule.waitForIdle()
    }

    /** The tab's geometry before the search opens: the reference of every later check. */
    fun reference(): Reference {
        val anchor = surface.documents.firstNotNullOfOrNull { document ->
            anchorAt(document.displayName)?.takeIf { it.offsetInList >= -onePixel }
        }
        assertNotNull("no fully visible document to anchor on", anchor)
        assertTrue("the list was not scrolled", anchor!!.name != surface.documents.first().displayName)
        return Reference(anchor = anchor, header = header())
    }

    fun header(): Header = Header(
        bar = if (surface == Surface.Start) bounds(rule.onNodeWithTag(DocumentListTestTags.TopBar)) else null,
        // In selection the mark keeps its place invisibly and leaves the tree: no mark then.
        title = rule.onAllNodes(startTitle(), useUnmergedTree = true).fetchSemanticsNodes().singleOrNull()
            ?.let { bounds(rule.onNode(startTitle(), useUnmergedTree = true)) },
        field = rule.onAllNodes(startField(), useUnmergedTree = true).fetchSemanticsNodes().singleOrNull()
            ?.let { bounds(rule.onNode(startField(), useUnmergedTree = true)) }
    )

    fun startFieldCount(): Int = rule.onAllNodes(startField(), useUnmergedTree = true).fetchSemanticsNodes().size

    fun addFileCount(): Int = rule.onAllNodes(
        hasContentDescription(string(R.string.home_add_file)) and hasAnyAncestor(hasTestTag(DocumentListTestTags.TopBar)),
        useUnmergedTree = true
    ).fetchSemanticsNodes().size

    fun openSearch() {
        when (surface) {
            Surface.Start -> rule.onNode(startField(), useUnmergedTree = true).performClick()
        }
        rule.waitForIdle()
        rule.onNodeWithTag(DocumentListTestTags.SearchOverlay).assertExists()
    }

    /** Types [Query] and emits its result as the view model does; the overlay shows exactly [hits]. */
    fun search(hits: List<DocumentUiModel>, allInLibrary: Int = surface.documents.size) {
        openSearch()
        queryField().performTextInput(Query)
        rule.runOnIdle { assertEquals(Query, results.query) }
        if (surface == Surface.Start) emit(DocumentsUiState.Loading)
        emit(surface.result(hits, Query, allInLibrary))
        assertOverlayShowsExactly(hits)
    }

    fun assertOverlayShowsExactly(hits: List<DocumentUiModel>) {
        (surface.documents + MatchingOutsideTheView).forEach { document ->
            val node = rule.onNodeWithTag(DocumentListTestTags.card(document.id))
            if (document in hits) node.assertExists() else node.assertDoesNotExist()
        }
    }

    /** The overlay's text field; its row carries the field tag and merges it. */
    fun queryField(): SemanticsNodeInteraction = rule.onNode(
        hasSetTextAction() and hasAnyAncestor(hasTestTag(DocumentListTestTags.SearchField)),
        useUnmergedTree = true
    )

    fun closeWithArrow() {
        rule.onNodeWithContentDescription(string(R.string.cd_search_close)).performClick()
        rule.waitForIdle()
        assertSearchClosed()
    }

    /**
     * Back as the dispatcher sends it, by the rule of szukaj-b P4: with the keyboard up the first
     * press only hides it and the query stays, focused; without it the first press closes.
     */
    fun closeWithBack() {
        if (keyboardVisible()) {
            pressBack()
            rule.waitUntil(KeyboardTimeoutMillis) { !keyboardVisible() }
            rule.onNodeWithTag(DocumentListTestTags.SearchOverlay).assertExists()
            queryField().assert(hasText(Query))
            queryField().assert(SemanticsMatcher.expectValue(SemanticsProperties.Focused, true))
        }
        pressBack()
        assertSearchClosed()
    }

    private fun keyboardVisible(): Boolean {
        var visible = false
        rule.activityRule.scenario.onActivity { activity ->
            visible = ViewCompat.getRootWindowInsets(activity.window.decorView)
                ?.isVisible(WindowInsetsCompat.Type.ime()) == true
        }
        return visible
    }

    private fun pressBack() {
        rule.runOnUiThread { rule.activity.onBackPressedDispatcher.onBackPressed() }
        rule.waitForIdle()
    }

    fun assertSearchClosed() {
        rule.onNodeWithTag(DocumentListTestTags.SearchOverlay).assertDoesNotExist()
        rule.runOnIdle { assertEquals("", results.query) }
    }

    fun emit(state: DocumentsUiState) {
        rule.runOnIdle { results.result = state }
        rule.waitForIdle()
    }

    /**
     * Start reloads its preview: loading is held past the skeleton delay, so the loading header is
     * the one on screen, and [whileLoading] checks it. The clock stays held for [returnPreview].
     */
    fun holdStartLoading(whileLoading: () -> Unit = {}) {
        rule.mainClock.autoAdvance = false
        rule.runOnIdle { results.result = DocumentsUiState.Loading }
        rule.mainClock.advanceTimeBy(LoadingHoldMs)
        rule.onNodeWithTag(DocumentListTestTags.HomeLoadingSkeleton).assertExists()
        whileLoading()
    }

    /**
     * Emits the tab's own result and checks every frame of its crossfade: from the first frame
     * that composes the list, the anchor is there, at its reference offset in the list and on the
     * screen. A frame without the anchor once the list is composed fails.
     */
    fun returnAndAssertAnchor(reference: Reference) {
        rule.mainClock.autoAdvance = false
        rule.runOnIdle { results.result = surface.result(surface.documents, query = "") }
        var measured = false
        repeat(CrossfadeFrames) { frame ->
            rule.mainClock.advanceTimeByFrame()
            if (rule.onAllNodes(hasTestTag(DocumentListTestTags.List)).fetchSemanticsNodes().size != 1) return@repeat
            val anchor = anchorAt(reference.anchor.name)
                ?: throw AssertionError("anchor ${reference.anchor.name} is not composed in return frame $frame")
            assertAnchor("return frame $frame ${frameFacts()}", reference.anchor, anchor)
            measured = true
        }
        rule.mainClock.autoAdvance = true
        rule.waitForIdle()
        assertTrue("the list never came back", measured)
        val settled = anchorAt(reference.anchor.name)
        assertNotNull("anchor ${reference.anchor.name} is not visible after closing search", settled)
        assertAnchor("settled", reference.anchor, settled!!)
    }

    /** Where the header and the list are in a frame, for a failure message. */
    private fun frameFacts(): String {
        val bars = rule.onAllNodes(hasTestTag(DocumentListTestTags.TopBar), useUnmergedTree = true).fetchSemanticsNodes()
            .joinToString { "${it.boundsInRoot.top / rule.density.density}..${it.boundsInRoot.bottom / rule.density.density}" }
        val listTop = rule.onNodeWithTag(DocumentListTestTags.List).getUnclippedBoundsInRoot().top.value
        return "(bars $bars, list top $listTop, start fields ${startFieldCount()})"
    }

    fun assertAnchor(phase: String, expected: Anchor, actual: Anchor) {
        assertEquals("anchor offset in the list, $phase", expected.offsetInList, actual.offsetInList, onePixel)
        assertEquals("anchor top on the screen, $phase", expected.top, actual.top, onePixel)
    }

    fun assertSameBounds(phase: String, expected: Bounds?, actual: Bounds?) {
        assertNotNull("$phase: missing", actual)
        assertTrue(
            "$phase moved from $expected to $actual",
            abs(expected!!.top - actual!!.top) <= onePixel &&
                abs(expected.bottom - actual.bottom) <= onePixel &&
                abs(expected.left - actual.left) <= onePixel &&
                abs(expected.right - actual.right) <= onePixel
        )
    }

    /** [name]'s card measured against the list and the screen, or null unless exactly one is composed. */
    fun anchorAt(name: String): Anchor? {
        val matcher = card(name)
        if (rule.onAllNodes(matcher, useUnmergedTree = true).fetchSemanticsNodes().size != 1) return null
        if (rule.onAllNodes(hasTestTag(DocumentListTestTags.List)).fetchSemanticsNodes().size != 1) return null
        val listTop = rule.onNodeWithTag(DocumentListTestTags.List).getUnclippedBoundsInRoot().top.value
        val top = rule.onNode(matcher, useUnmergedTree = true).getUnclippedBoundsInRoot().top.value
        return Anchor(name = name, offsetInList = top - listTop, top = top)
    }

    /** Retry of the screen-wide error, by its click action: the error page centres it near the box edge. */
    fun retry() {
        rule.onNode(hasText(string(R.string.retry)) and hasClickAction()).performSemanticsAction(SemanticsActions.OnClick)
        rule.waitForIdle()
    }

    fun longPressCard(document: DocumentUiModel) {
        rule.onNodeWithTag(DocumentListTestTags.card(document.id)).performTouchInput { longClick() }
        rule.waitForIdle()
    }

    fun string(id: Int): String = rule.activity.getString(id)

    private fun card(name: String): SemanticsMatcher {
        val tag = when (surface) {
            Surface.Start -> hasTestTag(DocumentListTestTags.HomeRecentCard)
        }
        return tag and hasAnyDescendant(hasText(name)) and
            !hasAnyAncestor(hasTestTag(DocumentListTestTags.SearchOverlay))
    }

    private fun startTitle() = hasText("BeamDocs") and hasAnyAncestor(hasTestTag(DocumentListTestTags.TopBar))

    private fun startField() =
        hasTestTag(DocumentListTestTags.HomeSearchField) and hasAnyAncestor(hasTestTag(DocumentListTestTags.TopBar))

    private fun bounds(node: SemanticsNodeInteraction): Bounds =
        node.getUnclippedBoundsInRoot().let { Bounds(it.left.value, it.top.value, it.right.value, it.bottom.value) }

    private fun binding() = DocumentsScreenBinding(
        topLevelMode = surface.entry.topLevelMode,
        forceDocumentList = false,
        sortOrder = SortOrder.DATE_DESC,
        folders = emptyList(),
        filters = filters(query = ""),
        importAction = DocumentsImportAction(enabled = true, onClick = {}),
        folderSearch = FolderHubSearchBinding(
            query = "",
            uiState = FolderHubSearchUiState(),
            createdFromSearch = null,
            tabReselectionVersion = 0,
            onQueryChange = {}
        ),
        callbacks = DocumentsListCallbacks(
            onAction = results::onAction,
            onDocumentPressStart = {},
            thumbnails = ThumbnailCallbacks(),
            onDocumentMenuExpandedChange = {}
        ),
        canNavigateBackFromDocumentList = false,
        onNavigateBack = {}
    )

    enum class Surface(val entry: DocumentsRouteEntry, val documents: List<DocumentUiModel>) {
        Start(DocumentsRouteEntry(topLevelMode = DocumentsTopLevelMode.Home), StartDocuments);

        /**
         * A result as the stream emits it: identified by the view it was computed for, with the
         * library's whole count. A library result with no hits is still a success, as the stream
         * gives it; an empty result is the empty library.
         */
        fun result(documents: List<DocumentUiModel>, query: String, allInLibrary: Int = this.documents.size): DocumentsUiState =
            DocumentsUiState.Success(
                documents = documents,
                // As the library stream fills it: the overlay draws a query's results from here (Szukaj in B).
                searchResultItems = if (query.isNotBlank()) documents.map { DocumentListItem.Document(it) } else emptyList(),
                homeViewCounts = HomeViewCounts(all = allInLibrary),
                identity = requestedIdentityOf(entry, filters(query))
            )

        fun emptyResult(query: String): DocumentsUiState =
            DocumentsUiState.Empty(identity = requestedIdentityOf(entry, filters(query)))
    }

    data class Anchor(val name: String, val offsetInList: Float, val top: Float)

    data class Bounds(val left: Float, val top: Float, val right: Float, val bottom: Float)

    data class Header(val bar: Bounds?, val title: Bounds?, val field: Bounds?)

    data class Reference(val anchor: Anchor, val header: Header)

    companion object {
        const val Query = "Beta"
        const val EndSwipes = 8
        const val MiddleIndex = 3

        /** Past the 150 ms skeleton delay, so the loading Start is on screen with its header. */
        const val LoadingHoldMs = 400L

        /** Frames past the 220 ms page fade, at 16 ms each. */
        const val CrossfadeFrames = 30

        fun filters(query: String) = DocumentsFilterBinding(
            searchQuery = query,
            documentListFilter = null,
            currentFilter = FolderFilter.All,
            categoryFilter = null,
            quickFilter = null,
            sortOrder = SortOrder.DATE_DESC
        )

        fun document(id: Long, name: String, isFavorite: Boolean = false) = DocumentUiModel(
            id = id,
            fileName = "document-$id.pdf",
            displayName = name,
            formattedDate = "1. Jan 2026",
            pageCount = 1,
            thumbnailUri = null,
            fileUri = "file:///document-$id.pdf",
            formattedSize = "1 MB",
            ocrStatus = OcrStatus.DONE,
            extractedText = null,
            folderName = null,
            folderId = null,
            isFavorite = isFavorite
        )

        val StartDocuments: List<DocumentUiModel> =
            (1L..12L).map { id -> document(id, if (id == 2L) "Synthetic note $Query" else "Synthetic document $id") }
        val StartHits: List<DocumentUiModel> = listOf(StartDocuments[1])

        val MatchingOutsideTheView = document(id = 200L, name = "Plain note $Query")
    }
}

/** How long a Back that hides the soft keyboard may take to show it gone. */
private const val KeyboardTimeoutMillis = 5_000L
