package com.rafaelpaula.beamdocs.documents.ui.list.home

import android.os.Build
import android.view.ViewGroup
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.graphics.Insets
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.SdkSuppress
import com.rafaelpaula.beamdocs.core.ui.theme.BeamScreen
import com.rafaelpaula.beamdocs.core.ui.theme.BeamScreenTheme
import com.rafaelpaula.beamdocs.core.ui.theme.ScannerAppTheme
import com.rafaelpaula.beamdocs.documents.domain.ocr.OcrStatus
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentListTestTags
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentUiModel
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentsFilterBinding
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentsImportAction
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentsListCallbacks
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentsOverlayState
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentsScreen
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentsScreenBinding
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentsTopLevelMode
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentsUiState
import com.rafaelpaula.beamdocs.documents.ui.list.FolderHubSearchBinding
import com.rafaelpaula.beamdocs.documents.ui.list.HomeViewCounts
import com.rafaelpaula.beamdocs.documents.ui.list.SortOrder
import com.rafaelpaula.beamdocs.documents.ui.list.ThumbnailCallbacks
import com.rafaelpaula.beamdocs.documents.ui.list.folders.FolderHubSearchUiState
import com.rafaelpaula.beamdocs.folders.domain.model.FolderFilter
import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * AC1 of `start-scan-cancel-offset`: an activity on top that hides the status bar (the ML Kit
 * scanner) gives the hidden Start a frame with a 0 status bar while the bar's height ignoring
 * visibility stays. Start, scrolled to the end of its preview, keeps the same first card at the
 * same place in its viewport through that frame and after the bar comes back: the tab header lays
 * out on the status bar ignoring its visibility (`BeamSystemBarInsets.kt`). Below API 30 the header
 * follows the visible bar by contract, so the test starts at API 30.
 */
@RunWith(AndroidJUnit4::class)
@SdkSuppress(minSdkVersion = Build.VERSION_CODES.R)
class StartBarVisibilityInstrumentedTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    /** The status bar top Compose saw on the last composition, and the one last injected, in px. */
    private var seenStatusBarTop = -1
    private var injectedStatusBarTop = -1

    private val onePixel: Float
        get() = 1f / composeRule.activity.resources.displayMetrics.density

    @Test
    fun hiddenStatusBarKeepsTheEndOfTheListOnTheSameCard() {
        composeRule.setContent { StartScene() }
        composeRule.waitForIdle()
        // The window's own status bar, or a 24 dp one on an image without system UI (ATD).
        val barPx = composeRule.runOnIdle {
            ViewCompat.getRootWindowInsets(composeView())!!
                .getInsetsIgnoringVisibility(WindowInsetsCompat.Type.statusBars()).top
                .takeIf { it > 0 } ?: (24 / onePixel).toInt()
        }
        injectStatusBar(visibleTopPx = barPx, barPx = barPx)
        val cardHeight = bounds(card(Documents.first().displayName)).height

        scrollToTheEnd()
        val anchor = firstCard()
        val list = listBounds()
        assertTrue(
            "the first card ${anchor.name} must be partly above the viewport (top ${anchor.bottom - cardHeight}, list ${list.top})",
            anchor.bottom - cardHeight < list.top - onePixel && anchor.bottom > list.top
        )
        val expected = anchor.bottom - list.top

        injectStatusBar(visibleTopPx = 0, barPx = barPx)
        assertAnchor("with the status bar hidden", anchor.name, expected)

        injectStatusBar(visibleTopPx = barPx, barPx = barPx)
        assertAnchor("after the status bar came back", anchor.name, expected)
    }

    /**
     * Gives the Compose view the window's insets with the status bar at [visibleTopPx] (hidden at
     * 0) and [barPx] ignoring visibility, as the system does under an activity that hides the bars,
     * and checks Compose sees it.
     */
    private fun injectStatusBar(visibleTopPx: Int, barPx: Int) {
        composeRule.runOnIdle {
            val view = composeView()
            val statusBars = WindowInsetsCompat.Type.statusBars()
            val insets = WindowInsetsCompat.Builder(ViewCompat.getRootWindowInsets(view)!!)
                .setInsets(statusBars, Insets.of(0, visibleTopPx, 0, 0))
                .setInsetsIgnoringVisibility(statusBars, Insets.of(0, barPx, 0, 0))
                .setVisible(statusBars, visibleTopPx > 0)
                .build()
            ViewCompat.dispatchApplyWindowInsets(view, insets)
        }
        injectedStatusBarTop = visibleTopPx
        composeRule.waitForIdle()
        assertInjectionHolds()
    }

    private fun composeView(): ViewGroup =
        composeRule.activity.findViewById<ViewGroup>(android.R.id.content).getChildAt(0) as ViewGroup

    private fun scrollToTheEnd() {
        var previous: Float? = null
        repeat(MaxSwipes) {
            composeRule.onNodeWithTag(DocumentListTestTags.List).performTouchInput { swipeUp() }
            composeRule.waitForIdle()
            // At the end a further swipe moves nothing: the first card stays where it was.
            val top = firstCard().bottom
            if (previous != null && abs(previous!! - top) <= onePixel) return
            previous = top
        }
        error("the list did not reach its end in $MaxSwipes swipes")
    }

    /** The system may re-send the real insets; every measurement checks Compose still sees the injected ones. */
    private fun assertInjectionHolds() {
        composeRule.runOnIdle { assertEquals("status bar top seen by Compose", injectedStatusBarTop, seenStatusBarTop) }
    }

    private fun assertAnchor(step: String, name: String, expected: Float) {
        assertInjectionHolds()
        val first = firstCard()
        assertEquals("$step: first card", name, first.name)
        assertEquals("$step: bottom of $name below the viewport top", expected, first.bottom - listBounds().top, onePixel)
    }

    /** The topmost card that reaches into the viewport. */
    private fun firstCard(): CardEdge {
        val list = listBounds()
        return Documents.mapNotNull { document ->
            val nodes = composeRule.onAllNodes(cardMatcher(document.displayName), useUnmergedTree = true).fetchSemanticsNodes()
            if (nodes.size != 1) return@mapNotNull null
            val bottom = bounds(card(document.displayName)).bottom
            if (bottom > list.top) CardEdge(document.displayName, bottom) else null
        }.minByOrNull { it.bottom } ?: error("no card reaches into the list viewport")
    }

    private fun cardMatcher(name: String) = hasTestTag(DocumentListTestTags.HomeRecentCard) and hasAnyDescendant(hasText(name))

    private fun card(name: String): SemanticsNodeInteraction = composeRule.onNode(cardMatcher(name), useUnmergedTree = true)

    private fun listBounds(): Rect = bounds(composeRule.onNodeWithTag(DocumentListTestTags.List))

    private fun bounds(node: SemanticsNodeInteraction): Rect =
        node.getUnclippedBoundsInRoot().let { Rect(it.left.value, it.top.value, it.right.value, it.bottom.value) }

    @Composable
    private fun StartScene() {
        val statusBarTop = WindowInsets.statusBars.getTop(LocalDensity.current)
        SideEffect { seenStatusBarTop = statusBarTop }
        ScannerAppTheme {
            Box(modifier = Modifier.size(width = SceneWidth, height = SceneHeight)) {
                BeamScreenTheme(BeamScreen.Start) {
                    DocumentsScreen(
                        binding = binding(),
                        uiState = DocumentsUiState.Success(
                            documents = Documents,
                            homeViewCounts = HomeViewCounts(all = Documents.size)
                        ),
                        selectedIds = emptySet(),
                        overlays = DocumentsOverlayState(isScanning = false, isSaving = false)
                    )
                }
            }
        }
    }

    private fun binding() = DocumentsScreenBinding(
        topLevelMode = DocumentsTopLevelMode.Home,
        forceDocumentList = false,
        sortOrder = SortOrder.DATE_DESC,
        folders = emptyList(),
        filters = DocumentsFilterBinding(
            searchQuery = "",
            documentListFilter = null,
            currentFilter = FolderFilter.All,
            categoryFilter = null,
            quickFilter = null,
            sortOrder = SortOrder.DATE_DESC
        ),
        importAction = DocumentsImportAction(enabled = true, onClick = {}),
        folderSearch = FolderHubSearchBinding(
            query = "",
            uiState = FolderHubSearchUiState(),
            createdFromSearch = null,
            tabReselectionVersion = 0,
            onQueryChange = {}
        ),
        callbacks = DocumentsListCallbacks(
            onAction = {},
            onDocumentPressStart = {},
            thumbnails = ThumbnailCallbacks(),
            onDocumentMenuExpandedChange = {}
        ),
        canNavigateBackFromDocumentList = false,
        onNavigateBack = {}
    )

    private data class CardEdge(val name: String, val bottom: Float)

    private companion object {
        const val MaxSwipes = 10
        val SceneWidth: Dp = 360.dp
        val SceneHeight: Dp = 560.dp

        /** Six cards, the Start preview's limit, one date so the group headings never change. */
        val Documents: List<DocumentUiModel> = (1..6).map { index ->
            DocumentUiModel(
                id = index.toLong(),
                fileName = "document-$index.pdf",
                displayName = "Synthetic document $index",
                formattedDate = "1. Jan 2026",
                pageCount = 1,
                thumbnailUri = null,
                fileUri = "file:///document-$index.pdf",
                formattedSize = "1 MB",
                ocrStatus = OcrStatus.DONE,
                extractedText = null,
                folderName = null,
                folderId = null
            )
        }
    }
}
