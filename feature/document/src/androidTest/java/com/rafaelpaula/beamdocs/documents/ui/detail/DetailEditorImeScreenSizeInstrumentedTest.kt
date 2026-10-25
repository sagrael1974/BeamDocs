package com.rafaelpaula.beamdocs.documents.ui.detail

import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.util.Log
import android.view.Choreographer
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.ui.Alignment
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import androidx.compose.foundation.layout.ime
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ComposableTarget
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.SoftwareKeyboardController
import androidx.compose.ui.test.TouchInjectionScope
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.test.espresso.Espresso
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
import com.rafaelpaula.beamdocs.signing.ui.LocalInPlaceSigningUi
import com.rafaelpaula.beamdocs.signing.ui.SelectionToolbarMode
import com.rafaelpaula.beamdocs.signing.ui.SigningAddKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/**
 * Fill and Sign R6b-R6c (O6, QA32): on the real Detail content and the real viewer, with the real
 * keyboard of the device, a synthetic element keeps its size on screen - in every frame, within
 * 1% - while the keyboard opens, on IME Back, after Done and on Done straight from the keyboard,
 * at 1x, 2x and 4x and at the bottom edge of the page, and it shows above the keyboard, in a
 * window as wide as the page was before (R6c), where at 2x it shows whole. A tap
 * on the compensated page lands on the page point under the finger. Through the keyboard cycles
 * the viewer asks for no render at a width other than the one it had at rest (R6d). Measurements
 * also go to logcat under [LogTag].
 *
 * Needs a device with a soft keyboard, so it does not run in CI; the geometry itself is
 * covered by `DocumentPageCompensationTest` on the JVM.
 */
class DetailEditorImeScreenSizeInstrumentedTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val probe = Probe()
    private val signingUi = ProbeSigningUi(probe)

    @Test
    fun atOneTimesTheElementKeepsItsScreenSize() = measure("1x-centre", ElementCentreY, toHalfSpan = null)

    /** R6c: in a window as wide as the tray, the 30% element at 2x shows whole. */
    @Test
    fun atTwoTimesTheElementKeepsItsScreenSize() =
        measure("2x-centre", ElementCentreY, toHalfSpan = 120f, showsWhole = true)

    @Test
    fun atFourTimesTheElementKeepsItsScreenSize() = measure("4x-centre", ElementCentreY, toHalfSpan = 240f)

    @Test
    fun atTheBottomEdgeTheElementKeepsItsScreenSizeAndStaysInView() =
        measure("1x-bottom", ElementBottomY, toHalfSpan = null)

    @Test
    fun aTapOnTheCompensatedPageLandsOnThePagePointUnderTheFinger() {
        probe.elementTop = ElementCentreY - ElementHeight / 2f
        probe.recordsTaps = true
        setScene()
        composeRule.runOnIdle { signingUi.session.editing = true }
        composeRule.waitUntil(KeyboardTimeoutMillis) { probe.imeBottom > 0 }
        val keyboard = settled("tap keyboard") { probe.imeBottom > 0 }
        assertTrue("compensated: $keyboard", keyboard.scale > 1f + Tolerance)

        val target = Offset(ElementLeft + ElementWidth / 3f, ElementCentreY)
        val onScreen = composeRule.runOnIdle {
            val page = checkNotNull(probe.page)
            page.localToRoot(Offset(target.x * page.size.width, target.y * page.size.height))
        }
        val preview = composeRule.onNodeWithTag(DetailWorkspaceTestTags.Preview).fetchSemanticsNode().boundsInRoot
        composeRule.onNodeWithTag(DetailWorkspaceTestTags.Preview)
            .performTouchInput { click(onScreen - preview.topLeft) }
        composeRule.waitForIdle()

        val tap = composeRule.runOnIdle { checkNotNull(probe.tap) }
        Log.i(LogTag, "tap at $onScreen landed on $tap, aimed at $target")
        assertEquals("x", target.x, tap.x, TapTolerance)
        assertEquals("y", target.y, tap.y, TapTolerance)
    }

    private fun measure(label: String, elementY: Float, toHalfSpan: Float?, showsWhole: Boolean = false) {
        probe.elementTop = elementY - ElementHeight / 2f
        setScene()
        if (toHalfSpan != null) pinch(fromHalfSpan = 60f, toHalfSpan = toHalfSpan)
        val before = settled("$label before")
        val width = before.element.width
        val atRest = composeRule.runOnIdle { probe.renders.toList().also { probe.renders.clear() } }

        // O6: Edit -> keyboard -> IME Back -> Done.
        sampled("$label opening", width) { composeRule.runOnIdle { signingUi.session.editing = true } }
        composeRule.waitUntil(KeyboardTimeoutMillis) { probe.imeBottom > 0 }
        val keyboard = settled("$label keyboard") { probe.imeBottom > 0 }
        sampled("$label IME Back", width) { Espresso.pressBack() }
        val imeBack = settled("$label IME Back") { probe.imeBottom == 0 }
        composeRule.runOnIdle { signingUi.session.editing = false }
        val done = settled("$label Done")

        // Done straight from the keyboard, which the panel hides as it applies.
        composeRule.runOnIdle { signingUi.session.editing = true }
        composeRule.waitUntil(KeyboardTimeoutMillis) { probe.imeBottom > 0 }
        settled("$label keyboard again") { probe.imeBottom > 0 }
        sampled("$label Done on the keyboard", width) {
            composeRule.runOnIdle {
                probe.keyboard?.hide()
                signingUi.session.editing = false
            }
        }
        val doneOnKeyboard = settled("$label Done on the keyboard") { probe.imeBottom == 0 }
        val inTheCycle = composeRule.runOnIdle { probe.renders.toList() }
        Log.i(LogTag, "$label render requests at rest $atRest, in the keyboard cycle $inTheCycle")

        assertEquals("$label width with the keyboard", width, keyboard.element.width, width * Tolerance)
        assertEquals("$label width after IME Back", width, imeBack.element.width, width * Tolerance)
        assertEquals("$label width after Done", width, done.element.width, width * Tolerance)
        assertEquals("$label width after Done on the keyboard", width, doneOnKeyboard.element.width, width * Tolerance)
        // R6c: the keyboard takes height, not width - the window stays as wide as the page was.
        assertTrue(
            "$label window with the keyboard: $keyboard, before: $before",
            keyboard.window.width >= before.window.width - Pixel
        )
        assertShownAboveTheKeyboard(label, keyboard, showsWhole)
        // R6d: the page is drawn at its resting size, so the keyboard asks for no other bitmap.
        val restingWidth = atRest.last().widthPx
        assertTrue(
            "$label render requests in the keyboard cycle $inTheCycle, at rest $restingWidth",
            inTheCycle.all { it.widthPx == restingWidth }
        )
    }

    /**
     * The element shows the reveal margin inside the page's window; one wider than the window
     * covers it instead, moved no further than that, unless it must [showWhole]. Vertically it
     * always fits here.
     */
    private fun assertShownAboveTheKeyboard(label: String, shot: Shot, showWhole: Boolean) {
        val margin = with(composeRule.density) { BeamUi.space16.toPx() }
        val window = shot.window
        val element = shot.element
        if (showWhole || element.width <= window.width - 2 * margin) {
            assertTrue("$label left: $shot", element.left >= window.left + margin - Pixel)
            assertTrue("$label right: $shot", element.right <= window.right - margin + Pixel)
        } else {
            assertTrue("$label covers the window: $shot", element.left <= window.left + margin + Pixel)
            assertTrue("$label covers the window: $shot", element.right >= window.right - margin - Pixel)
        }
        assertTrue("$label top: $shot", element.top >= window.top + margin - Pixel)
        assertTrue("$label bottom: $shot", element.bottom <= window.bottom - margin + Pixel)
    }

    /**
     * Runs [action] and checks the element's narrowest and widest frame until things settle:
     * a flag that reaches the page late shows here first, as frames at the shrunk size.
     */
    private fun sampled(label: String, width: Float, action: () -> Unit) {
        composeRule.runOnIdle { probe.startSampling() }
        action()
        settled("$label (sampling)")
        val (min, max, frames) = composeRule.runOnIdle {
            probe.sampling = false
            Triple(probe.minWidth, probe.maxWidth, probe.frames)
        }
        Log.i(
            LogTag,
            "$label frames $frames width min ${"%.1f".format(min)} max ${"%.1f".format(max)} " +
                "against ${"%.1f".format(width)} (${"%+.1f".format((min / width - 1f) * 100f)}% / " +
                "${"%+.1f".format((max / width - 1f) * 100f)}%)"
        )
        assertTrue("$label sampled no frame", frames > 0)
        assertEquals("$label narrowest frame", width, min, width * Tolerance)
        assertEquals("$label widest frame", width, max, width * Tolerance)
    }

    private data class Shot(val element: Rect, val window: Rect, val scale: Float, val imeBottom: Int) {
        override fun toString() =
            "element ${element.width.r()}x${element.height.r()} at (${element.left.r()},${element.top.r()}) " +
                "window ${window.width.r()}x${window.height.r()} at (${window.left.r()},${window.top.r()}) " +
                "scale ${"%.3f".format(scale)} ime $imeBottom"

        private fun Float.r() = "%.0f".format(this)
    }

    /** Waits until [ready] and two frames agree, then records and logs the element and the page window. */
    private fun settled(label: String, ready: () -> Boolean = { true }): Shot {
        var last: Shot? = null
        var stable = 0
        composeRule.waitUntil(SettleTimeoutMillis) {
            val shot = composeRule.runOnIdle { probe.shot() }
            if (ready() && shot == last) stable++ else stable = 0
            last = shot
            stable >= StableReads
        }
        val shot = checkNotNull(last)
        Log.i(LogTag, "$label: $shot")
        return shot
    }

    private fun Probe.shot(): Shot {
        val element = checkNotNull(element)
        val page = checkNotNull(page)
        val topLeft = element.localToRoot(Offset.Zero)
        val bottomRight = element.localToRoot(Offset(element.size.width.toFloat(), element.size.height.toFloat()))
        return Shot(
            element = Rect(topLeft, bottomRight),
            window = page.boundsInRoot(),
            scale = scale,
            imeBottom = imeBottom
        )
    }

    private fun pinch(fromHalfSpan: Float, toHalfSpan: Float) {
        composeRule.onNodeWithTag(DetailWorkspaceTestTags.Preview)
            .performTouchInput { pinchAboutCenter(fromHalfSpan, toHalfSpan) }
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

    private fun setScene() {
        composeRule.activityRule.scenario.onActivity {
            it.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
            // As the app's activity: edge to edge, the keyboard reported as an inset.
            WindowCompat.setDecorFitsSystemWindows(it.window, false)
            @Suppress("DEPRECATION")
            it.window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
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
                        signing = DocumentDetailSigningState().apply { signingMode = true },
                        overlays = DocumentDetailOverlayState(),
                        snackbarHostState = SnackbarHostState()
                    )
                }
                CompositionLocalProvider(LocalInPlaceSigningUi provides signingUi) {
                    ProvideDetailLayoutMetrics { DetailScene(sceneHolders) }
                }
            }
        }
        composeRule.waitForIdle()
    }

    @Composable
    private fun DetailScene(sceneHolders: DocumentDetailContentHolders) {
        val pdfState = remember { PdfViewerUiState(pageCount = PageCount) }
        val session = rememberInPlaceSigningSession(
            documentId = DocumentId,
            visiblePage = pdfState.visiblePage,
            signing = sceneHolders.signing,
            signingUi = LocalInPlaceSigningUi.current,
            snackbarHostState = sceneHolders.snackbarHostState,
            onRevisionSaved = {}
        )
        // As DocumentDetailScaffold while editing: the editor's top bar, no content insets.
        Scaffold(
            topBar = { DetailEditorTopBar(session = session ?: signingUi.session) },
            contentWindowInsets = WindowInsets(0, 0, 0, 0)
        ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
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
                onVisiblePageChanged = { page, width -> probe.renders += RenderRequest("visible", page, width) },
                onPageNeedsRender = { page, width -> probe.renders += RenderRequest("needs", page, width) },
                onRetryPage = { page, width -> probe.renders += RenderRequest("retry", page, width) },
                onPdfFirstPageRendered = {},
                onPreviewPanelFirstDraw = {},
                onControlPanelFirstDraw = {}
            ),
            actions = DocumentDetailContentActions(onSharePress = {}, onRevisionSaved = {}, onAction = {})
        )
        }
        }
    }

    /** What the overlay and the field last saw, read on the main thread. */
    private class Probe {
        var elementTop = 0f
        var element: LayoutCoordinates? = null
        var page: LayoutCoordinates? = null
        var scale = 1f
        var imeBottom = 0
        var keyboard: SoftwareKeyboardController? = null
        var recordsTaps = false
        var tap: Offset? = null
        var sampling = false
        var minWidth = 0f
        var maxWidth = 0f
        var frames = 0
        val renders = mutableListOf<RenderRequest>()

        // A Choreographer callback rather than a frame loop in composition, which would keep
        // Compose from ever going idle. Runs on the main thread, once per frame, while sampling.
        private val frameCallback = object : Choreographer.FrameCallback {
            override fun doFrame(frameTimeNanos: Long) {
                if (!sampling) return
                sample()
                Choreographer.getInstance().postFrameCallback(this)
            }
        }

        fun startSampling() {
            minWidth = Float.MAX_VALUE
            maxWidth = 0f
            frames = 0
            sampling = true
            Choreographer.getInstance().postFrameCallback(frameCallback)
        }

        private fun sample() {
            val coordinates = element?.takeIf { it.isAttached } ?: return
            val width = coordinates.localToRoot(Offset(coordinates.size.width.toFloat(), 0f)).x -
                coordinates.localToRoot(Offset.Zero).x
            minWidth = minOf(minWidth, width)
            maxWidth = maxOf(maxWidth, width)
            frames++
        }
    }

    /** A render the viewer asked its host for: which callback, which page, at what bitmap width. */
    private data class RenderRequest(val kind: String, val page: Int, val widthPx: Int) {
        override fun toString() = "$kind $page@$widthPx"
    }

    /** A loaded session typing one synthetic element in the middle of the page's width. */
    private class ProbeSession(private val probe: Probe) : InPlaceSigningSession {
        var editing by mutableStateOf(false)
        override val isLoading: Boolean = false
        override val isUnavailable: Boolean = false
        override val canSave: Boolean = true
        override val isSaving: Boolean = false
        override val canAddElement: Boolean = true
        override val armedTool: SigningAddKind? = null
        override val isEditingText: Boolean get() = editing
        override val editingBounds: Rect?
            get() = if (editing) {
                Rect(ElementLeft, probe.elementTop, ElementLeft + ElementWidth, probe.elementTop + ElementHeight)
            } else {
                null
            }
        override fun onPageChanged(pageIndex: Int) = Unit
        override fun armTool(kind: SigningAddKind) = Unit
        override fun save() = Unit
        override fun close() = Unit
    }

    /** Draws the page grid and the element, and a field that takes the keyboard while typing. */
    private class ProbeSigningUi(private val probe: Probe) : InPlaceSigningUi {
        val session = ProbeSession(probe)

        @Composable
        @ComposableTarget("androidx.compose.ui.UiComposable")
        override fun rememberSession(
            documentId: Long,
            currentPageIndex: Int?,
            snackbarHostState: SnackbarHostState,
            onExit: () -> Unit,
            onRevisionSaved: (Long) -> Unit
        ): InPlaceSigningSession = session

        @Composable
        @ComposableTarget("androidx.compose.ui.UiComposable")
        override fun PageOverlay(session: InPlaceSigningSession, pageIndex: Int, scale: Float) {
            probe.scale = scale
            // Only where taps are the point: a tap detector takes the first finger of a pinch.
            val taps = if (probe.recordsTaps) {
                Modifier.pointerInput(Unit) {
                    detectTapGestures { probe.tap = Offset(it.x / size.width, it.y / size.height) }
                }
            } else {
                Modifier
            }
            Box(Modifier.fillMaxSize().onGloballyPositioned { probe.page = it }.then(taps)) {
                PageGrid()
                Box(
                    Modifier
                        .fractionalRect(ElementLeft, probe.elementTop, ElementWidth, ElementHeight)
                        .background(Color(0x553D7A5C))
                        .border(2.dp, Color(0xFF3D7A5C))
                        .onGloballyPositioned { probe.element = it }
                )
            }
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
        ) = Unit

        @Composable
        @ComposableTarget("androidx.compose.ui.UiComposable")
        override fun ContextRow(session: InPlaceSigningSession, modifier: Modifier) {
            probe.imeBottom = WindowInsets.ime.getBottom(LocalDensity.current)
            if (!this.session.editing) return
            var text by remember { mutableStateOf("Synthetic") }
            val focus = remember { FocusRequester() }
            val keyboard = LocalSoftwareKeyboardController.current
            probe.keyboard = keyboard
            // The layout of SigningTextDraftPanel, so the page gets what the real panel leaves it.
            Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(BeamUi.space8)) {
                Text(text = "Text", style = MaterialTheme.typography.titleSmall)
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    label = { Text("Field") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().focusRequester(focus)
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(BeamUi.space8, Alignment.End)
                ) {
                    TextButton(onClick = {}, modifier = Modifier.heightIn(min = BeamUi.minTouchTarget)) { Text("Cancel") }
                    TextButton(onClick = {}, modifier = Modifier.heightIn(min = BeamUi.minTouchTarget)) { Text("Done") }
                }
            }
            LaunchedEffect(Unit) {
                focus.requestFocus()
                keyboard?.show()
            }
        }
    }

    private companion object {
        const val LogTag = "R6"
        const val DocumentId = 1L
        const val PageCount = 1
        const val ElementLeft = 0.35f
        const val ElementWidth = 0.3f
        const val ElementHeight = 0.04f
        const val ElementCentreY = 0.5f
        const val ElementBottomY = 0.93f
        const val PinchSteps = 10
        const val StableReads = 3
        // O6: the element's width on screen within 1%; R6P measured at most 0.3% in any frame.
        const val Tolerance = 0.01f
        const val Pixel = 1f
        // Half a percent of the page, about 5 px on A065: finger rounding, not a mapping error.
        const val TapTolerance = 0.005f
        const val PortraitTimeoutMillis = 5_000L
        const val KeyboardTimeoutMillis = 10_000L
        const val SettleTimeoutMillis = 10_000L
    }
}

/** A box at a fraction of its parent: left, top, width and height of the parent's size. */
private fun Modifier.fractionalRect(left: Float, top: Float, width: Float, height: Float): Modifier =
    layout { measurable, constraints ->
        val w = (constraints.maxWidth * width).toInt()
        val h = (constraints.maxHeight * height).toInt()
        val placeable = measurable.measure(constraints.copy(minWidth = w, maxWidth = w, minHeight = h, maxHeight = h))
        layout(constraints.maxWidth, constraints.maxHeight) {
            placeable.place((constraints.maxWidth * left).toInt(), (constraints.maxHeight * top).toInt())
        }
    }

/** Lines every tenth of the page, so a recording shows how large the page is drawn. */
@Composable
private fun BoxScope.PageGrid() {
    for (i in 1 until 10) {
        Box(Modifier.fractionalRect(i / 10f, 0f, 0.003f, 1f).background(Color(0x33000000)))
        Box(Modifier.fractionalRect(0f, i / 10f, 1f, 0.002f).background(Color(0x33000000)))
    }
}
