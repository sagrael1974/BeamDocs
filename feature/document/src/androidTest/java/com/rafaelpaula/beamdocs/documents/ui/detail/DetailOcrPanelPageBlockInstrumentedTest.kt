package com.rafaelpaula.beamdocs.documents.ui.detail

import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.rafaelpaula.beamdocs.core.ui.theme.ScannerAppTheme
import com.rafaelpaula.beamdocs.documents.domain.ocr.OcrStatus
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentDetailUiModel
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentViewerEvent
import com.rafaelpaula.beamdocs.documents.ui.contract.OcrPanelPosition
import com.rafaelpaula.beamdocs.documents.ui.detail.components.DetailWorkspaceTestTags
import com.rafaelpaula.beamdocs.documents.ui.detail.components.ProvideDetailLayoutMetrics
import com.rafaelpaula.beamdocs.documents.ui.detail.components.rememberDetailWorkspaceLayout
import com.rafaelpaula.beamdocs.documents.ui.detail.content.DocumentDetailContentActions
import com.rafaelpaula.beamdocs.documents.ui.detail.content.DocumentDetailContentCallbacks
import com.rafaelpaula.beamdocs.documents.ui.detail.content.DocumentDetailContentHolders
import com.rafaelpaula.beamdocs.documents.ui.detail.content.DocumentDetailContentState
import com.rafaelpaula.beamdocs.documents.ui.detail.content.DocumentDetailSuccessContent
import com.rafaelpaula.beamdocs.documents.ui.viewer.rememberDocumentViewerState
import com.rafaelpaula.beamdocs.pdf.ui.viewer.PdfViewerPageSlot
import com.rafaelpaula.beamdocs.pdf.ui.viewer.PdfViewerUiState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.Parameterized

/**
 * While the recognized-text panel is open (Half, or Expanded beside the side column), the part of the page it leaves uncovered
 * takes no gesture: a double tap or a pinch does not zoom it and a horizontal swipe does not
 * turn it, above the full-width sheet and beside the side column. The page also leaves the
 * accessibility tree while the panel is open, and comes back when it closes. With the panel
 * collapsed the same gestures still zoom and turn the page, so a shield left behind fails too.
 *
 * Hosts the real [DocumentDetailSuccessContent] on a synthetic 3-page document whose page
 * bitmaps carry a fine pattern, so any zoom, pan or page change shows in the pixels. The zoom
 * is read as the page's missing PageRight action: a zoomed page pans instead of turning.
 */
@RunWith(Parameterized::class)
class DetailOcrPanelPageBlockInstrumentedTest(
    private val layout: Layout,
    private val panel: Panel,
    private val gesture: Gesture
) {

    enum class Layout { Portrait, SideBySide }
    enum class Panel { Collapsed, Half, Expanded }
    enum class Gesture { DoubleTap, Pinch, Swipe }

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private lateinit var holders: DocumentDetailContentHolders
    private var pdfState by mutableStateOf(
        PdfViewerUiState(
            pageCount = PageCount,
            slots = (0 until PageCount).associateWith { PdfViewerPageSlot.Ready(patternBitmap(it)) }
        )
    )

    @Test
    fun aGestureOnTheUncoveredPageFollowsThePanel() {
        setScene()
        if (panel != Panel.Collapsed) {
            composeRule.runOnIdle { holders.viewerState.onEvent(DocumentViewerEvent.ShowOcr) }
            composeRule.waitForIdle()
            composeRule.waitUntil(5_000) {
                holders.viewerState.panelPosition == OcrPanelPosition.Half &&
                    !holders.viewerState.isPanelAnimationRunning
            }
            if (panel == Panel.Expanded) {
                composeRule.runOnIdle {
                    holders.viewerState.onEvent(DocumentViewerEvent.SetOcrPanelPosition(OcrPanelPosition.Expanded))
                }
                composeRule.waitForIdle()
                composeRule.waitUntil(5_000) {
                    holders.viewerState.panelPosition == OcrPanelPosition.Expanded &&
                        !holders.viewerState.isPanelAnimationRunning
                }
            }
            composeRule.waitForIdle()
            assertEquals("the open panel hides the page's actions", 0, pageTurnActions())
        } else {
            assertTrue("the page offers its actions", pageTurnActions() > 0)
        }
        val region = uncoveredPage().deflate(Inset)
        val pageBefore = composeRule.runOnIdle { pdfState.visiblePage }
        val before = capture()

        perform(gesture, region)
        composeRule.mainClock.advanceTimeBy(1_000)
        composeRule.waitForIdle()

        val changed = changedFraction(before, capture(), region)
        val pageAfter = composeRule.runOnIdle { pdfState.visiblePage }
        if (panel != Panel.Collapsed) {
            composeRule.runOnIdle { holders.viewerState.onEvent(DocumentViewerEvent.CollapseOcr) }
            composeRule.waitForIdle()
        }
        val zoomed = pageTurnActions() == 0
        val result = "$layout $panel $gesture: changed=${"%.3f".format(changed)} " +
            "page=$pageBefore->$pageAfter zoomed=$zoomed"

        when (panel) {
            Panel.Half, Panel.Expanded -> {
                assertEquals("the page did not turn: $result", pageBefore, pageAfter)
                assertTrue("the page did not move: $result", changed <= ChangedThreshold)
                assertTrue("the page is back, not zoomed: $result", !zoomed)
            }
            Panel.Collapsed -> when (gesture) {
                Gesture.DoubleTap, Gesture.Pinch -> {
                    assertTrue("the page zoomed: $result", zoomed)
                    assertTrue("the page moved: $result", changed > ChangedThreshold)
                }
                Gesture.Swipe -> assertEquals("the page turned: $result", 1, pageAfter)
            }
        }
    }

    /** The part of the page the panel leaves visible: above the sheet, or all of it beside the column. */
    private fun uncoveredPage(): Rect {
        val preview = composeRule.onNodeWithTag(DetailWorkspaceTestTags.Preview).fetchSemanticsNode().boundsInRoot
        val sheet = panelBounds()
        return when {
            sheet == null -> preview
            sheet.left >= preview.right - 1f -> preview
            else -> Rect(preview.left, preview.top, preview.right, minOf(preview.bottom, sheet.top))
        }
    }

    private fun perform(gesture: Gesture, region: Rect) {
        val center = region.center
        composeRule.onRoot().performTouchInput {
            when (gesture) {
                Gesture.DoubleTap -> {
                    down(0, center); up(0)
                    advanceEventTime(DoubleTapGapMillis)
                    down(0, center); up(0)
                }
                Gesture.Pinch -> {
                    val startHalf = 40f
                    val endHalf = minOf(region.width / 2f - 4f, 160f)
                    down(0, center + Offset(-startHalf, 0f))
                    down(1, center + Offset(startHalf, 0f))
                    repeat(PinchSteps) { step ->
                        val half = startHalf + (endHalf - startHalf) * (step + 1) / PinchSteps
                        moveTo(0, center + Offset(-half, 0f))
                        moveTo(1, center + Offset(half, 0f))
                    }
                    up(1); up(0)
                }
                Gesture.Swipe -> swipe(
                    start = Offset(region.right - 4f, center.y),
                    end = Offset(region.left + 4f, center.y),
                    durationMillis = 300
                )
            }
        }
    }

    private fun panelBounds(): Rect? = composeRule.onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsProperties.PaneTitle))
        .fetchSemanticsNodes()
        .firstOrNull()
        ?.boundsInRoot

    private fun pageTurnActions(): Int = composeRule.onAllNodes(
        SemanticsMatcher.keyIsDefined(SemanticsActions.PageRight)
    ).fetchSemanticsNodes().size

    private fun capture(): Bitmap = composeRule.onRoot().captureToImage().asAndroidBitmap()
        .copy(Bitmap.Config.ARGB_8888, false)

    private fun changedFraction(a: Bitmap, b: Bitmap, region: Rect): Float {
        val left = region.left.toInt().coerceIn(0, a.width - 1)
        val right = region.right.toInt().coerceIn(left + 1, a.width)
        val top = region.top.toInt().coerceIn(0, a.height - 1)
        val bottom = region.bottom.toInt().coerceIn(top + 1, a.height)
        var changed = 0
        var total = 0
        for (y in top until bottom step 2) {
            for (x in left until right step 2) {
                total++
                if (a.getPixel(x, y) != b.getPixel(x, y)) changed++
            }
        }
        return if (total == 0) 0f else changed.toFloat() / total
    }

    private fun setScene() {
        composeRule.activityRule.scenario.onActivity {
            it.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        }
        composeRule.waitUntil(5_000) {
            composeRule.activity.resources.configuration.orientation == Configuration.ORIENTATION_PORTRAIT
        }
        composeRule.setContent {
            ScannerAppTheme {
                val viewerState = rememberDocumentViewerState()
                val sceneHolders = remember {
                    DocumentDetailContentHolders(
                        viewerState = viewerState,
                        signing = DocumentDetailSigningState(),
                        overlays = DocumentDetailOverlayState(),
                        snackbarHostState = SnackbarHostState()
                    )
                }
                holders = sceneHolders
                if (layout == Layout.Portrait) {
                    ProvideDetailLayoutMetrics { DetailScene(sceneHolders) }
                } else {
                    val baseConfiguration = LocalConfiguration.current
                    val configuration = remember(baseConfiguration) {
                        Configuration(baseConfiguration).apply {
                            screenWidthDp = LandscapeWidthDp
                            screenHeightDp = LandscapeHeightDp
                            orientation = Configuration.ORIENTATION_LANDSCAPE
                        }
                    }
                    CompositionLocalProvider(
                        LocalConfiguration provides configuration,
                        LocalDensity provides Density(density = 1f, fontScale = 1f)
                    ) {
                        ProvideDetailLayoutMetrics {
                            check(rememberDetailWorkspaceLayout().isSideBySide) { "expected side-by-side" }
                            Box(modifier = Modifier.size(width = LandscapeWidthDp.dp, height = LandscapeHeightDp.dp)) {
                                DetailScene(sceneHolders)
                            }
                        }
                    }
                }
            }
        }
        composeRule.waitForIdle()
    }

    @Composable
    private fun DetailScene(sceneHolders: DocumentDetailContentHolders) {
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
                ocrText = "Synthetic recognized text.",
                isPreparingShare = false,
                isSmartSuggestionHandled = true,
                detailChromeVisible = true,
                detailChromeAlpha = 1f
            ),
            holders = sceneHolders,
            callbacks = DocumentDetailContentCallbacks(
                onVisiblePageChanged = { page, _ -> pdfState = pdfState.copy(visiblePage = page) },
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

    companion object {
        private const val DocumentId = 1L
        private const val PageCount = 3
        private const val PinchSteps = 12
        private const val DoubleTapGapMillis = 80L
        private const val ChangedThreshold = 0.01f
        private const val Inset = 12f
        private const val LandscapeWidthDp = 919
        private const val LandscapeHeightDp = 411

        @JvmStatic
        @Parameterized.Parameters(name = "{0}_{1}_{2}")
        fun cases(): List<Array<Any>> = Layout.entries.flatMap { layout ->
            // Expanded covers the whole portrait workspace, so only the side column leaves a page to try.
            Panel.entries.filterNot { layout == Layout.Portrait && it == Panel.Expanded }.flatMap { panel ->
                Gesture.entries.map { gesture -> arrayOf<Any>(layout, panel, gesture) }
            }
        }

        /** A fine, page-specific pattern so any zoom, pan or page change shows in pixels. */
        private fun patternBitmap(page: Int): Bitmap {
            val bitmap = Bitmap.createBitmap(420, 594, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap)
            canvas.drawColor(android.graphics.Color.WHITE)
            val paint = Paint()
            val colors = intArrayOf(0xFFD32F2F.toInt(), 0xFF1976D2.toInt(), 0xFF388E3C.toInt())
            paint.color = colors[page % colors.size]
            var x = 0
            while (x < bitmap.width) {
                canvas.drawRect(x.toFloat(), 0f, (x + 6).toFloat(), bitmap.height.toFloat(), paint)
                x += 14
            }
            var y = 0
            while (y < bitmap.height) {
                canvas.drawRect(0f, y.toFloat(), bitmap.width.toFloat(), (y + 4).toFloat(), paint)
                y += 22
            }
            return bitmap
        }
    }
}
