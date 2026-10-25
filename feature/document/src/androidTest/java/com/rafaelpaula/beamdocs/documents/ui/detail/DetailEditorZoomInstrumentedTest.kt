package com.rafaelpaula.beamdocs.documents.ui.detail

import android.content.pm.ActivityInfo
import android.content.res.Configuration
import androidx.activity.ComponentActivity
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ComposableTarget
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.TouchInjectionScope
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.theme.ScannerAppTheme
import com.rafaelpaula.beamdocs.documents.domain.model.OcrStatus
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentDetailUiModel
import com.rafaelpaula.beamdocs.documents.ui.detail.components.DetailWorkspaceTestTags
import com.rafaelpaula.beamdocs.documents.ui.detail.components.ProvideDetailLayoutMetrics
import com.rafaelpaula.beamdocs.documents.ui.detail.content.DocumentDetailContentActions
import com.rafaelpaula.beamdocs.documents.ui.detail.content.DocumentDetailContentCallbacks
import com.rafaelpaula.beamdocs.documents.ui.detail.content.DocumentDetailContentHolders
import com.rafaelpaula.beamdocs.documents.ui.detail.content.DocumentDetailContentState
import com.rafaelpaula.beamdocs.documents.ui.detail.content.DocumentDetailSuccessContent
import com.rafaelpaula.beamdocs.documents.ui.detail.content.rememberInPlaceSigningSession
import com.rafaelpaula.beamdocs.documents.ui.viewer.rememberDocumentViewerState
import com.rafaelpaula.beamdocs.pdf.ui.viewer.PdfViewerUiState
import com.rafaelpaula.beamdocs.signing.ui.InPlaceSigningSession
import com.rafaelpaula.beamdocs.signing.ui.InPlaceSigningUi
import com.rafaelpaula.beamdocs.signing.ui.SelectionToolbarMode
import com.rafaelpaula.beamdocs.signing.ui.LocalInPlaceSigningUi
import com.rafaelpaula.beamdocs.signing.ui.SigningAddKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/**
 * Zoom in the Fill and Sign editor, on the real Detail content and the real viewer: pinch
 * only, no double tap, a pan that follows the finger, a pager that stays put while the page is
 * zoomed, a zoom that lasts until the editor is really left, and "Fit page" in the editor only
 * (plan 2.4, R6e). The signing UI is a stand-in
 * whose page overlay records the zoom it is given, where it sits and where it was tapped.
 */
class DetailEditorZoomInstrumentedTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private lateinit var holders: DocumentDetailContentHolders
    private var pdfState by mutableStateOf(PdfViewerUiState(pageCount = PageCount))
    private val visiblePages = mutableListOf<Int>()
    private val overlay = RecordingOverlay()
    private val signingUi = RecordingSigningUi(overlay)

    @Test
    fun theEditorZoomsByPinch() {
        setScene()

        pinch(fromHalfSpan = 60f, toHalfSpan = 120f)

        composeRule.runOnIdle { assertTrue("scale ${overlay.scale}", overlay.scale > 1.5f) }
    }

    @Test
    fun aDoubleTapInTheEditorDoesNotZoomAndBothTapsArriveAtOnce() {
        setScene()

        preview().performTouchInput {
            down(0, center)
            up(0)
            advanceEventTime(DoubleTapGapMillis)
            down(0, center)
            up(0)
        }

        composeRule.runOnIdle {
            assertEquals("scale", 1f, overlay.scale)
            assertEquals("taps reported", 2, overlay.taps.size)
        }
    }

    @Test
    fun aTapAtTwoTimesLandsWhereItWasOnThePage() {
        setScene()
        pinch(fromHalfSpan = 60f, toHalfSpan = 120f)
        val tapInPreview = Offset(30f, -50f)

        val tapInRoot = previewCenter() + tapInPreview
        preview().performTouchInput {
            down(0, center + tapInPreview)
            up(0)
        }

        composeRule.runOnIdle {
            val tap = overlay.taps.last()
            val topLeft = overlay.topLeftInRoot()
            val size = overlay.size
            val expected = Offset(
                (tapInRoot.x - topLeft.x) / (size.x * overlay.scale),
                (tapInRoot.y - topLeft.y) / (size.y * overlay.scale)
            )
            assertEquals("x fraction", expected.x, tap.x, FractionTolerance)
            assertEquals("y fraction", expected.y, tap.y, FractionTolerance)
        }
    }

    @Test
    fun aPanAtTwoTimesFollowsTheFingerExactly() {
        setScene()
        pinch(fromHalfSpan = 60f, toHalfSpan = 120f)
        val before = composeRule.runOnIdle { overlay.topLeftInRoot() }

        preview().performTouchInput {
            down(0, center)
            repeat(PanSteps) { step -> moveTo(0, center + Offset(PanStepPx * (step + 1), 0f)) }
            up(0)
        }

        composeRule.runOnIdle {
            val moved = overlay.topLeftInRoot() - before
            assertEquals("x follows the finger", PanSteps * PanStepPx, moved.x, PixelTolerance)
            assertEquals("y stays", 0f, moved.y, PixelTolerance)
        }
    }

    @Test
    fun aZoomedPageDoesNotTurnEvenPastItsEdge() {
        setScene()
        pinch(fromHalfSpan = 60f, toHalfSpan = 120f)

        // Far beyond the pan limit, more than once.
        repeat(3) { preview().performTouchInput { swipeLeft() } }

        composeRule.runOnIdle {
            assertTrue("still zoomed", overlay.scale > 1f)
            assertEquals("page", 0, visiblePages.lastOrNull() ?: 0)
        }
    }

    @Test
    fun aZoomedPageOffersNoPageTurnToTalkBack() {
        setScene()
        assertTrue("1x offers the next page", pageTurnActions() > 0)

        pinch(fromHalfSpan = 60f, toHalfSpan = 120f)

        assertEquals("no page turn while zoomed", 0, pageTurnActions())
    }

    @Test
    fun pinchingBackToOneTimesDoesNotTurnThePageAndThenPagingWorksAgain() {
        setScene()
        pinch(fromHalfSpan = 60f, toHalfSpan = 120f)

        // Back to 1x while the fingers also drift left, the way a pinch rarely stays still.
        preview().performTouchInput {
            val c = center
            down(0, c + Offset(-120f, 0f))
            down(1, c + Offset(120f, 0f))
            repeat(PinchSteps) { step ->
                val t = (step + 1).toFloat() / PinchSteps
                val half = 120f - 100f * t
                val drift = -200f * t
                moveTo(0, c + Offset(-half + drift, 0f))
                moveTo(1, c + Offset(half + drift, 0f))
            }
            up(1)
            moveTo(0, c + Offset(-400f, 0f))
            up(0)
        }
        composeRule.runOnIdle {
            assertEquals("back at 1x", 1f, overlay.scale)
            assertEquals("page", 0, visiblePages.lastOrNull() ?: 0)
        }

        preview().performTouchInput { swipeLeft() }
        composeRule.runOnIdle { assertEquals("pages again at 1x", 1, visiblePages.last()) }
    }

    @Test
    fun theZoomLastsThroughAFailedSaveAndEndsWithASuccessfulOne() {
        setScene()
        pinch(fromHalfSpan = 60f, toHalfSpan = 120f)
        val zoomed = composeRule.runOnIdle { overlay.scale }

        // A failed save reports nothing to the host: the editor stays, and so does the view.
        composeRule.runOnIdle { signingUi.session.save() }
        composeRule.runOnIdle {
            assertTrue("still editing", holders.signing.signingMode)
            assertEquals("view kept", zoomed, overlay.scale)
        }

        composeRule.runOnIdle { signingUi.onRevisionSaved(DocumentId) }
        composeRule.runOnIdle { holders.signing.signingMode = true }
        composeRule.runOnIdle { assertEquals("reset after the save", 1f, overlay.scale) }
    }

    @Test
    fun fitPagePutsTheEditorsPageBackWholeAndItPagesAgain() {
        setScene()
        val fit = composeRule.activity.getString(R.string.fill_sign_fit_page)
        composeRule.onAllNodesWithText(fit).assertCountEquals(0)
        pinch(fromHalfSpan = 60f, toHalfSpan = 120f)

        composeRule.onNode(hasText(fit) and hasClickAction()).performClick()

        composeRule.runOnIdle {
            assertEquals("fitted", 1f, overlay.scale)
            assertTrue("still editing", holders.signing.signingMode)
        }
        composeRule.onAllNodesWithText(fit).assertCountEquals(0)
        preview().performTouchInput { swipeLeft() }
        composeRule.runOnIdle { assertEquals("pages again", 1, visiblePages.last()) }
    }

    @Test
    fun thePlainViewerOffersNoFitPage() {
        setScene(editing = false)
        assertTrue("1x offers the next page", pageTurnActions() > 0)

        pinch(fromHalfSpan = 60f, toHalfSpan = 120f)

        assertEquals("zoomed", 0, pageTurnActions())
        composeRule.onAllNodesWithText(composeRule.activity.getString(R.string.fill_sign_fit_page))
            .assertCountEquals(0)
    }

    @Test
    fun leavingTheEditorResetsTheZoom() {
        setScene()
        pinch(fromHalfSpan = 60f, toHalfSpan = 120f)

        composeRule.runOnIdle { signingUi.onExit() }
        composeRule.runOnIdle { holders.signing.signingMode = true }

        composeRule.runOnIdle { assertEquals("reset after leaving", 1f, overlay.scale) }
    }

    private fun pinch(fromHalfSpan: Float, toHalfSpan: Float) {
        preview().performTouchInput { pinchAboutCenter(fromHalfSpan, toHalfSpan) }
        composeRule.waitForIdle()
    }

    private fun TouchInjectionScope.pinchAboutCenter(fromHalfSpan: Float, toHalfSpan: Float) {
        val c = center
        down(0, c + Offset(-fromHalfSpan, 0f))
        down(1, c + Offset(fromHalfSpan, 0f))
        repeat(PinchSteps) { step ->
            val half = fromHalfSpan + (toHalfSpan - fromHalfSpan) * (step + 1) / PinchSteps
            moveTo(0, c + Offset(-half, 0f))
            moveTo(1, c + Offset(half, 0f))
        }
        up(1)
        up(0)
    }

    private fun preview() = composeRule.onNodeWithTag(DetailWorkspaceTestTags.Preview)

    /** The pager's page turns, which TalkBack offers as scroll actions. */
    private fun pageTurnActions(): Int = composeRule.onAllNodes(
        SemanticsMatcher.keyIsDefined(SemanticsActions.PageRight)
    ).fetchSemanticsNodes().size

    private fun previewCenter(): Offset = preview().fetchSemanticsNode().boundsInRoot.center

    private fun setScene(editing: Boolean = true) {
        composeRule.activityRule.scenario.onActivity {
            it.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        }
        composeRule.waitUntil(PortraitTimeoutMillis) {
            composeRule.activity.resources.configuration.orientation == Configuration.ORIENTATION_PORTRAIT
        }
        composeRule.setContent {
            ScannerAppTheme {
                val viewerState = rememberDocumentViewerState()
                val sceneHolders = remember {
                    DocumentDetailContentHolders(
                        viewerState = viewerState,
                        signing = DocumentDetailSigningState().apply { signingMode = editing },
                        overlays = DocumentDetailOverlayState(),
                        snackbarHostState = SnackbarHostState()
                    )
                }
                holders = sceneHolders
                CompositionLocalProvider(LocalInPlaceSigningUi provides signingUi) {
                    ProvideDetailLayoutMetrics { DetailScene(sceneHolders) }
                }
            }
        }
        composeRule.waitForIdle()
    }

    /** The screen's part: it holds the session and hands it to the content in the holders. */
    @Composable
    private fun DetailScene(sceneHolders: DocumentDetailContentHolders) {
        val session = rememberInPlaceSigningSession(
            documentId = DocumentId,
            visiblePage = pdfState.visiblePage,
            signing = sceneHolders.signing,
            signingUi = LocalInPlaceSigningUi.current,
            snackbarHostState = sceneHolders.snackbarHostState,
            onRevisionSaved = {}
        )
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
            holders = DocumentDetailContentHolders(
                viewerState = sceneHolders.viewerState,
                signing = sceneHolders.signing,
                overlays = sceneHolders.overlays,
                snackbarHostState = sceneHolders.snackbarHostState,
                signingSession = session
            ),
            callbacks = DocumentDetailContentCallbacks(
                onVisiblePageChanged = { page, _ ->
                    visiblePages += page
                    pdfState = pdfState.copy(visiblePage = page)
                },
                onPageNeedsRender = { _, _ -> },
                onRetryPage = { _, _ -> },
                onPdfFirstPageRendered = {},
                onPreviewPanelFirstDraw = {},
                onControlPanelFirstDraw = {}
            ),
            actions = DocumentDetailContentActions(
                onSharePress = {},
                onRevisionSaved = {},
                onAction = {}
            )
        )
    }

    /** What the page overlay was last given and where it sits, read on the main thread. */
    private class RecordingOverlay {
        var scale = 1f
        var coordinates: LayoutCoordinates? = null
        val taps = mutableListOf<Offset>()
        val size: Offset
            get() = checkNotNull(coordinates).size.let { Offset(it.width.toFloat(), it.height.toFloat()) }

        fun topLeftInRoot(): Offset = checkNotNull(coordinates).localToRoot(Offset.Zero)
    }

    /** A loaded, editable session that never saves on its own. */
    private class StillSession : InPlaceSigningSession {
        override val isLoading: Boolean = false
        override val isUnavailable: Boolean = false
        override val canSave: Boolean = true
        override val isSaving: Boolean = false
        override val canAddElement: Boolean = true
        override val armedTool: SigningAddKind? = null
        override val isEditingText: Boolean = false
        override fun onPageChanged(pageIndex: Int) = Unit
        override fun armTool(kind: SigningAddKind) = Unit
        override fun save() = Unit
        override fun close() = Unit
    }

    /** Records the host's callbacks and draws an overlay that records what it is given. */
    private class RecordingSigningUi(private val overlay: RecordingOverlay) : InPlaceSigningUi {
        val session = StillSession()
        var onExit: () -> Unit = {}
        var onRevisionSaved: (Long) -> Unit = {}

        @Composable
        @ComposableTarget("androidx.compose.ui.UiComposable")
        override fun rememberSession(
            documentId: Long,
            currentPageIndex: Int?,
            snackbarHostState: SnackbarHostState,
            onExit: () -> Unit,
            onRevisionSaved: (Long) -> Unit
        ): InPlaceSigningSession {
            this.onExit = onExit
            this.onRevisionSaved = onRevisionSaved
            return session
        }

        @Composable
        @ComposableTarget("androidx.compose.ui.UiComposable")
        override fun PageOverlay(session: InPlaceSigningSession, pageIndex: Int, scale: Float) {
            overlay.scale = scale
            // Reports a tap without consuming the down, as the real overlay does for the page.
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .onGloballyPositioned { overlay.coordinates = it }
                    .pointerInput(Unit) {
                        awaitEachGesture {
                            awaitFirstDown(requireUnconsumed = false)
                            val up = waitForUpOrCancellation() ?: return@awaitEachGesture
                            overlay.taps += Offset(up.position.x / size.width, up.position.y / size.height)
                        }
                    }
            )
        }

        @Composable
        @ComposableTarget("androidx.compose.ui.UiComposable")
        override fun SourceSheetContent(session: InPlaceSigningSession, onSourceChosen: () -> Unit, modifier: Modifier) =
            Unit

        @Composable
        @ComposableTarget("androidx.compose.ui.UiComposable")
        override fun SelectionToolbar(
            session: InPlaceSigningSession,
            mode: SelectionToolbarMode,
            onChangeSignature: () -> Unit,
            modifier: Modifier
        ) =
            Unit

        @Composable
        @ComposableTarget("androidx.compose.ui.UiComposable")
        override fun ContextRow(session: InPlaceSigningSession, modifier: Modifier) = Unit
    }

    private companion object {
        const val DocumentId = 1L
        const val PageCount = 3
        const val PortraitTimeoutMillis = 5_000L
        const val PinchSteps = 10
        const val PanSteps = 8
        const val PanStepPx = 12f
        const val DoubleTapGapMillis = 80L
        const val PixelTolerance = 1.5f
        const val FractionTolerance = 0.01f
    }
}
