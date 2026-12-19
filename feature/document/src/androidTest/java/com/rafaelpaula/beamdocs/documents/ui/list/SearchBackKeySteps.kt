package com.rafaelpaula.beamdocs.documents.ui.list

import android.util.Log
import android.view.KeyEvent
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.isSelected
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.test.espresso.Espresso
import androidx.test.platform.app.InstrumentationRegistry
import com.rafaelpaula.beamdocs.core.navigation.DocumentListFilter
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.documents.ui.list.components.FolderInteriorTestTags
import com.rafaelpaula.beamdocs.documents.ui.list.folders.components.FolderHubTestTags
import com.rafaelpaula.beamdocs.folders.domain.model.FolderItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue

/** The five places Search opens from (szukaj-b P4-AC2): three overlay hosts and two nested list bars. */
internal enum class SearchHost(val overlay: Boolean, val hitQuery: String) {
    Start(overlay = true, hitQuery = "Document"),
    DokumentyAll(overlay = true, hitQuery = "Document"),
    DokumentyFolders(overlay = true, hitQuery = "Synthetic"),
    NestedList(overlay = false, hitQuery = "Document"),
    FolderInterior(overlay = false, hitQuery = "Document")
}

/**
 * The shared steps of the hosted Back / ESC proofs (szukaj-b P4): one host is opened over
 * [DocumentsHostedRouteScene] with the device's REAL soft keyboard; Back is a key event through
 * the IME (Espresso), ESC a hardware key event. After every press the keyboard (window insets), the
 * query and Search are asserted. Synthetic documents and folder names only.
 */
internal class SearchBackKeySteps(private val composeRule: StartReturnRule) {
    val scene = DocumentsHostedRouteScene(composeRule)
    val instrumentation = InstrumentationRegistry.getInstrumentation()

    fun tearDown() {
        instrumentation.setInTouchMode(true)
        scene.tearDown()
    }

    /** Starts the scene on [host]'s screen, Search still closed. */
    fun start(host: SearchHost, restoration: StateRestorationTester? = null) {
        when (host) {
            SearchHost.Start, SearchHost.NestedList ->
                scene.start(folders = emptyList(), documents = DOCUMENTS, startOnHome = true, restoration = restoration)
            else -> scene.start(folders = FOLDERS, documents = DOCUMENTS, folderSearch = true, restoration = restoration)
        }
        when (host) {
            SearchHost.NestedList -> scene.openList(DocumentListFilter.ALL)
            SearchHost.DokumentyFolders -> clickAndSettle(composeRule.onNode(hasTestTag(DocumentListTestTags.SegmentFolders)))
            SearchHost.FolderInterior -> {
                clickAndSettle(composeRule.onNode(hasTestTag(DocumentListTestTags.SegmentFolders)))
                clickAndSettle(composeRule.onNode(hasTestTag(FolderHubTestTags.tile(FOLDER_ID))))
            }
            else -> Unit
        }
    }

    /** The control that opened Search on [host], which a key close focuses again (P4-AC6). */
    fun opener(host: SearchHost): SemanticsMatcher = when (host) {
        SearchHost.Start -> hasTestTag(DocumentListTestTags.HomeSearchField) and hasAnyAncestor(hasTestTag(DocumentListTestTags.TopBar))
        SearchHost.DokumentyAll, SearchHost.DokumentyFolders ->
            hasContentDescription(scene.string(R.string.folder_search_placeholder))
        SearchHost.NestedList ->
            hasContentDescription(scene.string(R.string.search_documents_pro)) and hasAnyAncestor(hasTestTag(DocumentListTestTags.TopBar))
        SearchHost.FolderInterior ->
            hasContentDescription(scene.string(R.string.search_documents_pro)) and hasAnyAncestor(hasTestTag(FolderInteriorTestTags.Bar))
    }

    /** Opens Search by touch on [host] and types [query]; the keyboard is up afterwards. */
    fun openSearch(host: SearchHost, query: String) {
        clickAndSettle(composeRule.onNode(opener(host), useUnmergedTree = host == SearchHost.Start))
        if (query.isNotEmpty()) {
            field().performTextInput(query)
            scene.settle()
        }
        awaitKeyboard(true)
    }

    fun openerIsFocused(host: SearchHost): Boolean = scene.count(opener(host) and isFocused()) > 0 ||
        composeRule.onAllNodes(opener(host) and isFocused()).fetchSemanticsNodes().isNotEmpty()

    fun field() = composeRule.onNode(hasSetTextAction() and hasAnyAncestor(hasTestTag(DocumentListTestTags.SearchField)))

    fun query(host: SearchHost): String = if (host == SearchHost.DokumentyAll || host == SearchHost.DokumentyFolders) {
        requireNotNull(scene.folderSearchHolder).query.value
    } else {
        scene.viewModel.searchQuery.value
    }

    fun isOpen(host: SearchHost): Boolean = if (host.overlay) {
        scene.count(hasTestTag(DocumentListTestTags.SearchOverlay)) > 0
    } else {
        scene.count(hasSetTextAction() and hasAnyAncestor(hasTestTag(DocumentListTestTags.SearchField))) > 0
    }

    fun backKey() {
        Espresso.pressBackUnconditionally()
        scene.settle()
    }

    fun escKey() {
        instrumentation.sendKeyDownUpSync(KeyEvent.KEYCODE_ESCAPE)
        scene.settle()
    }

    fun enterKey() {
        instrumentation.sendKeyDownUpSync(KeyEvent.KEYCODE_ENTER)
        scene.settle()
    }

    /** Leaves touch mode, as a hardware key does, and moves focus to [node]. */
    fun focusByKeyboard(node: SemanticsNodeInteraction) {
        instrumentation.setInTouchMode(false)
        scene.settle()
        node.performSemanticsAction(SemanticsActions.RequestFocus)
        scene.settle()
    }

    fun assertStep(host: SearchHost, step: String, keyboard: Boolean, open: Boolean, query: String) {
        if (!keyboard) awaitKeyboard(false)
        val searchOpen = isOpen(host)
        val seen = "$host keyboard=${imeVisible()} open=$searchOpen query='${query(host)}'"
        Log.i(LOG_TAG, "$step: $seen")
        assertEquals("$host $step: keyboard ($seen)", keyboard, imeVisible())
        assertEquals("$host $step: Search open ($seen)", open, searchOpen)
        assertEquals("$host $step: query ($seen)", if (open) query else "", query(host))
        if (open && query.isNotEmpty()) {
            assertEquals("$host $step: the field keeps the query", 1, scene.count(hasSetTextAction() and hasText(query)))
        }
    }

    fun awaitKeyboard(visible: Boolean) {
        val reached = runCatching { composeRule.waitUntil(KEYBOARD_TIMEOUT_MILLIS) { imeVisible() == visible } }.isSuccess
        assertTrue("the soft keyboard never became visible=$visible; the window needs focus", reached)
    }

    fun imeVisible(): Boolean {
        var visible = false
        composeRule.activityRule.scenario.onActivity { activity ->
            visible = ViewCompat.getRootWindowInsets(activity.window.decorView)
                ?.isVisible(WindowInsetsCompat.Type.ime()) == true
        }
        return visible
    }

    /** A document hit of Search on a host that lists documents. */
    fun hit(id: Long, overlay: Boolean): SemanticsMatcher =
        if (!overlay) {
            hasTestTag(DocumentListTestTags.card(id))
        } else {
            inOverlay() and (hasTestTag(DocumentListTestTags.card(id)) or
                (hasTestTag(DocumentListTestTags.HomeRecentCard) and hasAnyDescendant(hasText("Document $id", substring = true))))
        }

    fun selectedHits(overlay: Boolean): Set<Long> = IDS.filter { id ->
        scene.count(isSelected() and (hit(id, overlay) or hasAnyAncestor(hit(id, overlay)))) > 0
    }.toSet()

    fun inOverlay(): SemanticsMatcher = hasAnyAncestor(hasTestTag(DocumentListTestTags.SearchOverlay))

    fun clickAndSettle(node: SemanticsNodeInteraction) {
        node.performClick()
        scene.settle()
    }

    companion object {
        const val QUERY = "Document"
        const val NO_HIT_QUERY = "zzqx"
        const val LOG_TAG = "SearchBackKeyHosted"
        const val KEYBOARD_TIMEOUT_MILLIS = 5_000L
        const val FOLDER_ID = 10L
        const val FOLDER_NAME = "Synthetic Alpha"
        val IDS = setOf(1L, 2L, 3L)
        val FOLDERS = listOf(FolderItem(FOLDER_ID, FOLDER_NAME, 1L), FolderItem(11L, "Synthetic Beta", 2L))

        /** Newest first, as the recent query returns them; synthetic, without thumbnails; 1 and 2 in the folder. */
        val DOCUMENTS = listOf(3L, 2L, 1L).map { id ->
            viewModelTestDocument(id = id, thumbnailRef = null, folderId = FOLDER_ID.takeIf { id < 3L })
        }
    }
}
