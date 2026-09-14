package com.rafaelpaula.beamdocs.pdf.ui.viewer

import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * What the pager does when the page it should be on arrives *after* it has composed.
 *
 * Every host that opens a file opens it asynchronously, so this is the normal case, not an edge
 * one. The pager reads its initial page once and then reports the page it is on back to the host -
 * so a page that is only written into `visiblePage` is not merely ignored, it is overwritten with
 * page one. `pageScrollRequest` is what moves the pager, and it also silences that report until it
 * has moved.
 *
 * A unit test on the host's state cannot see any of this: the state is correct in both worlds.
 */
@RunWith(AndroidJUnit4::class)
class PdfWorkspacePageRequestInstrumentedTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun thePagerFollowsAPageRequestedAfterAnAsynchronousOpen() {
        val reportedPages = mutableListOf<Int>()
        val renderRequests = mutableListOf<Int>()
        val state = mutableStateOf(PdfViewerUiState())

        composeRule.setContent {
            val uiState by state
            PdfWorkspaceContent(
                uiState = uiState,
                callbacks = PdfWorkspaceCallbacks(
                    onVisiblePageChanged = { pageIndex, _ -> reportedPages += pageIndex },
                    onPageNeedsRender = { pageIndex, _ -> renderRequests += pageIndex }
                ),
                config = PdfWorkspaceConfig(pageLayout = PdfWorkspacePageLayout.Horizontal)
            )
        }
        composeRule.waitForIdle()
        // Whatever the empty surface said about itself is not what this test is about.
        reportedPages.clear()
        renderRequests.clear()

        // The session opens on the page the user was handed - five pages, page three.
        state.value = PdfViewerUiState(
            pageCount = 5,
            visiblePage = 2,
            pageScrollRequest = PdfViewerPageScrollRequest(id = 1L, pageIndex = 2),
            slots = mapOf(2 to PdfViewerPageSlot.Loading)
        )
        composeRule.waitForIdle()

        assertFalse(
            "the pager reported page one back at the host after the open: $reportedPages (renders: $renderRequests)",
            reportedPages.contains(0)
        )
        assertEquals("renders: $renderRequests", 2, reportedPages.lastOrNull())
    }

    /** A host that is on page one asks for page one, and nothing about that is special. */
    @Test
    fun theFirstPageNeedsNoSpecialCase() {
        val reportedPages = mutableListOf<Int>()
        val renderRequests = mutableListOf<Int>()
        val state = mutableStateOf(PdfViewerUiState())

        composeRule.setContent {
            val uiState by state
            PdfWorkspaceContent(
                uiState = uiState,
                callbacks = PdfWorkspaceCallbacks(
                    onVisiblePageChanged = { pageIndex, _ -> reportedPages += pageIndex },
                    onPageNeedsRender = { pageIndex, _ -> renderRequests += pageIndex }
                ),
                config = PdfWorkspaceConfig(pageLayout = PdfWorkspacePageLayout.Horizontal)
            )
        }
        composeRule.waitForIdle()
        reportedPages.clear()
        renderRequests.clear()

        state.value = PdfViewerUiState(
            pageCount = 3,
            visiblePage = 0,
            pageScrollRequest = PdfViewerPageScrollRequest(id = 1L, pageIndex = 0),
            slots = mapOf(0 to PdfViewerPageSlot.Loading)
        )
        composeRule.waitForIdle()

        assertEquals("reported: $reportedPages, renders: $renderRequests", 0, reportedPages.lastOrNull())
    }

    /**
     * A still has one page it can show and no session to render the rest. Offering the swipe gave
     * the user 35 pages that stay empty forever, on a screen whose buttons do nothing either.
     */
    @Test
    fun aStillDoesNotLetTheUserSwipeToPagesNothingCanRender() {
        val reportedPages = mutableListOf<Int>()

        composeRule.setContent {
            PdfWorkspaceContent(
                uiState = PdfViewerUiState(
                    pageCount = 36,
                    visiblePage = 0,
                    slots = mapOf(0 to PdfViewerPageSlot.Loading)
                ),
                callbacks = PdfWorkspaceCallbacks(
                    onVisiblePageChanged = { pageIndex, _ -> reportedPages += pageIndex }
                ),
                config = PdfWorkspaceConfig(
                    pageLayout = PdfWorkspacePageLayout.Horizontal,
                    pagingEnabled = false
                )
            )
        }
        composeRule.waitForIdle()
        reportedPages.clear()

        composeRule.onRoot().performTouchInput { swipeLeft() }
        composeRule.waitForIdle()

        assertEquals(emptyList<Int>(), reportedPages)
    }

    /**
     * The curtain's case: the page is known before the first composition, and there is no session
     * to request anything. The pager has to start there rather than start at one and scroll.
     */
    @Test
    fun aStateKnownAtFirstCompositionStartsOnItsPage() {
        val reportedPages = mutableListOf<Int>()

        composeRule.setContent {
            PdfWorkspaceContent(
                uiState = PdfViewerUiState(
                    pageCount = 5,
                    visiblePage = 3,
                    slots = mapOf(3 to PdfViewerPageSlot.Loading)
                ),
                callbacks = PdfWorkspaceCallbacks(
                    onVisiblePageChanged = { pageIndex, _ -> reportedPages += pageIndex }
                ),
                config = PdfWorkspaceConfig(pageLayout = PdfWorkspacePageLayout.Horizontal)
            )
        }
        composeRule.waitForIdle()

        assertEquals(listOf(3), reportedPages.distinct())
    }
}
