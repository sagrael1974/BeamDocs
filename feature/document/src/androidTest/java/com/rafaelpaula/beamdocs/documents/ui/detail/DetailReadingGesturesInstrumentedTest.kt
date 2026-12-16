package com.rafaelpaula.beamdocs.documents.ui.detail

import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.doubleClick
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.swipeRight
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.theme.BeamScreen
import com.rafaelpaula.beamdocs.core.ui.theme.BeamScreenTheme
import com.rafaelpaula.beamdocs.core.ui.theme.ScannerAppTheme
import com.rafaelpaula.beamdocs.documents.domain.ocr.OcrStatus
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentDetailUiModel
import com.rafaelpaula.beamdocs.documents.ui.detail.components.DetailWorkspaceTestTags
import com.rafaelpaula.beamdocs.documents.ui.detail.components.ProvideDetailLayoutMetrics
import com.rafaelpaula.beamdocs.documents.ui.detail.content.DocumentDetailContentActions
import com.rafaelpaula.beamdocs.documents.ui.detail.content.DocumentDetailContentCallbacks
import com.rafaelpaula.beamdocs.documents.ui.detail.content.DocumentDetailContentHolders
import com.rafaelpaula.beamdocs.documents.ui.detail.content.DocumentDetailContentState
import com.rafaelpaula.beamdocs.documents.ui.detail.content.DocumentDetailSuccessContent
import com.rafaelpaula.beamdocs.documents.ui.viewer.rememberDocumentViewerState
import com.rafaelpaula.beamdocs.pdf.ui.viewer.PdfViewerPageSlot
import com.rafaelpaula.beamdocs.pdf.ui.viewer.PdfViewerUiState
import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/**
 * Reading Detail's page gestures on a synthetic 4-page document, hosted in `BeamScreen.Detail` as the
 * app hosts it (podglad-b P5-AC2): a swipe turns the page, a double tap zooms, a zoomed pan never
 * turns the page, paging resumes at 1x, and a saved-state round trip from page 3 keeps the page. The
 * round trip logs page and zoom under [LogTag], so the same test on the base and on the branch can
 * be compared.
 */
class DetailReadingGesturesInstrumentedTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private var pdfState by mutableStateOf(
        PdfViewerUiState(pageCount = PageCount, slots = (0 until PageCount).associateWith { PdfViewerPageSlot.Ready(page()) })
    )

    @Test
    fun aSwipeTurnsADoubleTapZoomsAZoomedPanStaysAndPagingResumesAtOneTimes() {
        lockPortrait()
        composeRule.setContent { Scene() }
        composeRule.waitForIdle()
        val fitWidth = visiblePageWidth()

        preview().performTouchInput { swipeLeft() }
        composeRule.waitForIdle()
        assertEquals("a swipe turns the page", 1, pdfState.visiblePage)
        composeRule.onNodeWithContentDescription(spoken(2)).assertExists()

        preview().performTouchInput { doubleClick(center) }
        composeRule.waitForIdle()
        assertTrue("a double tap zooms", visiblePageWidth() > fitWidth * ZoomedAtLeast)

        repeat(2) { preview().performTouchInput { swipeLeft() } }
        repeat(2) { preview().performTouchInput { swipeRight() } }
        composeRule.waitForIdle()
        assertEquals("a zoomed pan turned the page", 1, pdfState.visiblePage)

        preview().performTouchInput { doubleClick(center) }
        composeRule.waitForIdle()
        assertEquals("a second double tap fits the page", fitWidth, visiblePageWidth(), PixelTolerance)
        preview().performTouchInput { swipeLeft() }
        composeRule.waitForIdle()
        assertEquals("paging resumes at 1x", 2, pdfState.visiblePage)
    }

    @Test
    fun aSavedStateRoundTripFromPageThreeKeepsThePage() {
        lockPortrait()
        val restoration = StateRestorationTester(composeRule)
        restoration.setContent { Scene() }
        composeRule.waitForIdle()
        val fitWidth = visiblePageWidth()
        repeat(2) {
            preview().performTouchInput { swipeLeft() }
            composeRule.waitForIdle()
        }
        preview().performTouchInput { doubleClick(center) }
        composeRule.waitForIdle()
        val before = Reading(pdfState.visiblePage, visiblePageWidth() / fitWidth)

        restoration.emulateSavedInstanceStateRestore()
        composeRule.waitForIdle()
        val after = Reading(pdfState.visiblePage, visiblePageWidth() / fitWidth)
        Log.i(LogTag, "before page=${before.page} zoom=${"%.3f".format(before.zoom)} after page=${after.page} zoom=${"%.3f".format(after.zoom)}")

        assertEquals("page before the round trip", 2, before.page)
        assertEquals("page after the round trip", 2, after.page)
        composeRule.onNodeWithContentDescription(spoken(3)).assertExists()
    }

    @Composable
    private fun Scene() {
        ScannerAppTheme {
            BeamScreenTheme(BeamScreen.Detail) {
                val viewerState = rememberDocumentViewerState()
                val holders = remember {
                    DocumentDetailContentHolders(
                        viewerState = viewerState,
                        signing = DocumentDetailSigningState(),
                        overlays = DocumentDetailOverlayState(),
                        snackbarHostState = SnackbarHostState()
                    )
                }
                ProvideDetailLayoutMetrics {
                    DocumentDetailSuccessContent(
                        state = DocumentDetailContentState(
                            document = DocumentDetailUiModel(
                                id = DocumentId,
                                fileName = "Synthetic.pdf",
                                displayName = "Synthetic",
                                formattedDate = "14 Sep 2026, 12:00",
                                pageCount = PageCount,
                                thumbnailUri = null,
                                fileUri = "",
                                ocrStatus = OcrStatus.DONE,
                                extractedText = null
                            ),
                            previewPdfState = pdfState,
                            ocrText = null,
                            isPreparingShare = false,
                            isSmartSuggestionHandled = true,
                            detailChromeVisible = true,
                            detailChromeAlpha = 1f
                        ),
                        holders = holders,
                        callbacks = DocumentDetailContentCallbacks(
                            onVisiblePageChanged = { page, _ -> pdfState = pdfState.copy(visiblePage = page) },
                            onPageNeedsRender = { _, _ -> },
                            onRetryPage = { _, _ -> },
                            onPdfFirstPageRendered = {},
                            onPreviewPanelFirstDraw = {},
                            onControlPanelFirstDraw = {}
                        ),
                        actions = DocumentDetailContentActions(onSharePress = {}, onRevisionSaved = {}, onAction = {})
                    )
                }
            }
        }
    }

    private fun lockPortrait() {
        composeRule.activityRule.scenario.onActivity { it.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT }
        composeRule.waitUntil(PortraitTimeoutMillis) {
            composeRule.activity.resources.configuration.orientation == Configuration.ORIENTATION_PORTRAIT
        }
    }

    private fun preview() = composeRule.onNodeWithTag(DetailWorkspaceTestTags.Preview)

    /**
     * The on-screen width, in px, of the page nearest the preview's centre. The zoom is a layer on
     * the page inside its clipped window, so the page's own edges are mapped through that layer:
     * semantics bounds would keep the unzoomed size.
     */
    private fun visiblePageWidth(): Float {
        val centerX = preview().fetchSemanticsNode().boundsInRoot.center.x
        val pages = composeRule.onAllNodesWithContentDescription(composeRule.activity.getString(R.string.cd_document_thumbnail), useUnmergedTree = true)
            .fetchSemanticsNodes()
        return composeRule.runOnIdle {
            pages.map { node ->
                val coordinates = node.layoutInfo.coordinates
                val left = coordinates.localToRoot(Offset.Zero).x
                val right = coordinates.localToRoot(Offset(coordinates.size.width.toFloat(), 0f)).x
                left to right
            }.minBy { (left, right) -> abs((left + right) / 2 - centerX) }
                .let { (left, right) -> right - left }
        }
    }

    private fun spoken(page: Int): String = composeRule.activity.getString(R.string.pdf_viewer_page_indicator_a11y, page, PageCount)

    private fun page(): Bitmap = Bitmap.createBitmap(PageShortPx, PageLongPx, Bitmap.Config.ARGB_8888).apply { eraseColor(AndroidColor.WHITE) }

    private data class Reading(val page: Int, val zoom: Float)

    private companion object {
        const val DocumentId = 1L
        const val PageCount = 4
        const val PageShortPx = 707
        const val PageLongPx = 1000
        const val PortraitTimeoutMillis = 5_000L
        const val ZoomedAtLeast = 1.5f
        const val PixelTolerance = 3f
        const val LogTag = "P5AC2"
    }
}
