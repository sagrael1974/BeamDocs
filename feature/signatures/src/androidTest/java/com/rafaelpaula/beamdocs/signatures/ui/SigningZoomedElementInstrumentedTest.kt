package com.rafaelpaula.beamdocs.signatures.ui

import android.content.pm.ActivityInfo
import android.content.res.Configuration
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.IntSize
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.theme.BeamSigningOnPaper
import com.rafaelpaula.beamdocs.core.ui.theme.ScannerAppTheme
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentPageTransformState
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentPageZoomGestures
import com.rafaelpaula.beamdocs.documents.ui.contract.ZoomableDocumentTransformBox
import com.rafaelpaula.beamdocs.signatures.domain.model.TextStampKind
import com.rafaelpaula.beamdocs.signatures.domain.model.TextStampSpec
import com.rafaelpaula.beamdocs.signatures.policy.SignatureGrabPolicy
import com.rafaelpaula.beamdocs.signatures.policy.SignaturePageFrame
import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * An element on a zoomed page keeps its touch target, its frame and its slop on the
 * screen: the real frames in the real overlay inside the real zoomable page box, measured
 * on screen at 1x and 3x, in the middle of the page and at its edge.
 */
@RunWith(AndroidJUnit4::class)
class SigningZoomedElementInstrumentedTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private var state by mutableStateOf(SignDocumentUiState())
    private val selectionAnchor = SigningSelectionAnchor()
    private val transform = DocumentPageTransformState()
    private val frameColor = BeamSigningOnPaper.frame
    private val aspect: (String) -> Float = { text -> 0.5f + text.length * 0.5f }

    private val dp: Float get() = composeRule.density.density

    @Test
    fun aSmallElementsTouchTargetIs48dpOnScreenAtOneAndThreeTimes() {
        setPage(withCheckMarkAt(0.5f, 0.5f))
        assertTouchTargetOnScreen("1x")

        zoom(3f)
        assertTouchTargetOnScreen("3x")
    }

    @Test
    fun theTouchTargetEndsWhereItSaysOnScreen() {
        setPage(withCheckMarkAt(0.5f, 0.5f))
        zoom(3f)
        val bounds = checkMarkBounds()
        val pageTopLeft = pageBounds().topLeft

        // Just outside the target is the page: the tap clears the selection.
        tapOnScreen(Offset(bounds.left - 6 * dp, bounds.center.y) - pageTopLeft)
        composeRule.runOnIdle { assertNull("outside the target", state.selectedElementId) }
        // Just inside it is the element.
        tapOnScreen(Offset(bounds.left + 2 * dp, bounds.center.y) - pageTopLeft)
        composeRule.runOnIdle { assertEquals("inside the target", checkMarkId(), state.selectedElementId) }
    }

    @Test
    fun atThePageEdgeAZoomedElementStillAnswersAcrossHalfATarget() {
        setPage(withCheckMarkAt(0.99f, 0.5f))
        zoom(3f)
        // Show the right edge of the page.
        val size = viewport()
        composeRule.runOnUiThread { transform.pan(Offset(-100_000f, 0f), size) }
        composeRule.waitForIdle()
        val bounds = checkMarkBounds()

        assertTrue("height ${bounds.height / dp} dp", bounds.height >= TargetDp * dp - 1f)
        assertTrue("width ${bounds.width / dp} dp", bounds.width >= TargetDp / 2 * dp - 1f)
        tapOnScreen(Offset(bounds.left + 2 * dp, bounds.center.y) - pageBounds().topLeft)
        composeRule.runOnIdle { assertEquals(checkMarkId(), state.selectedElementId) }
    }

    @Test
    fun theFramesStrokeAndKnobKeepTheirSizeOnScreen() {
        setPage(withCheckMarkAt(0.5f, 0.5f))
        val strokeAt1x = strokeThicknessPx()
        val knobAt1x = knobChordPx()

        zoom(3f)

        val strokeAt3x = strokeThicknessPx()
        val knobAt3x = knobChordPx()
        assertTrue("stroke drawn: $strokeAt1x", strokeAt1x > 0)
        assertTrue("stroke 1x $strokeAt1x px, 3x $strokeAt3x px", abs(strokeAt3x - strokeAt1x) <= PixelTolerance)
        assertTrue("knob drawn: $knobAt1x", knobAt1x > 0)
        assertTrue("knob 1x $knobAt1x px, 3x $knobAt3x px", abs(knobAt3x - knobAt1x) <= PixelTolerance + 1)
    }

    @Test
    fun theKnobAndTheFrameLeaveTheElementUncoveredAtOneAndThreeTimes() {
        setPage(withCheckMarkAt(0.5f, 0.5f))
        assertElementUncovered("1x")

        zoom(3f)
        assertElementUncovered("3x")
    }

    @Test
    fun inTheBottomEndPageCornerTheKnobResizesWhereItIsDrawn() {
        // The reducer keeps the element inside the page's safe margin, so the knob
        // has only just room beyond its corner.
        setPage(withCheckMarkAt(1f, 1f))
        val before = checkMark().placement
        val knob = knobOnScreen()
        val pixels = page().captureToImage().toPixelMap()
        val local = knob - pageBounds().topLeft
        val ring = ((SignatureFrameStyle.knobRadius - SignatureFrameStyle.stroke / 2).value * dp).toInt()
        assertTrue("knob drawn on the page", pixels[local.x.toInt(), local.y.toInt()].isNear(BeamSigningOnPaper.knob, KnobTolerance))
        assertTrue("its ring drawn below the frame", pixels[local.x.toInt(), local.y.toInt() + ring].isNear(frameColor, StrokeTolerance))

        dragOnScreen(local, Offset(-20 * dp, -20 * dp))

        composeRule.runOnIdle {
            assertNotEquals("resized from the drawn knob", before.widthPercent, checkMark().placement.widthPercent)
        }
    }

    /**
     * Each step of a resize recomposes the overlay. A fresh view configuration there
     * used to restart the frame's pointer input and cut the drag off after a few steps,
     * and the frame's own coordinates, shifting as it grew, left the knob behind the
     * finger. The check mark has about 60 dp of room before its height cap.
     */
    @Test
    fun oneDragOfTheKnobFollowsTheFingerAllTheWay() {
        setPage(withCheckMarkAt(0.3f, 0.3f))
        val before = checkMarkImageOnScreen()
        val start = knobOnScreen() - pageBounds().topLeft

        dragOnScreen(start, Offset(DragDp * dp, 0f), steps = 20)

        // The touch slop is not part of the resize.
        val grown = (checkMarkImageOnScreen().width - before.width) / dp
        val expected = DragDp - slopDp()
        assertTrue("grew $grown dp, expected $expected", abs(grown - expected) <= 3f)
    }

    @Test
    fun oneDragOfAnElementFollowsTheFingerAllTheWay() {
        setPage(withCheckMarkAt(0.3f, 0.3f))
        val before = checkMarkImageOnScreen()
        val start = before.center - pageBounds().topLeft

        dragOnScreen(start, Offset(DragDp * dp, 0f), steps = 20)

        val moved = (checkMarkImageOnScreen().left - before.left) / dp
        val expected = DragDp - slopDp()
        assertTrue("moved $moved dp, expected $expected", abs(moved - expected) <= 3f)
    }

    private fun slopDp(): Float =
        android.view.ViewConfiguration.get(composeRule.activity).scaledTouchSlop / dp

    @Test
    fun atThreeTimesAMoveStartsAfterTheSlopOnScreen() {
        setPage(withCheckMarkAt(0.5f, 0.5f))
        zoom(3f)
        val before = checkMark().placement
        val start = checkMarkImageOnScreen().center - pageBounds().topLeft
        val slop = composeRule.activity.let { android.view.ViewConfiguration.get(it).scaledTouchSlop.toFloat() }

        dragOnScreen(start, Offset(slop * 1.5f, 0f))

        composeRule.runOnIdle {
            assertNotEquals("moved after 1.5 slop on screen", before.xPercent, checkMark().placement.xPercent)
            assertEquals("page untouched", 3f, transform.scale)
        }
    }

    @Test
    fun atThreeTimesAResizeStartsAfterTheSlopOnScreen() {
        setPage(withCheckMarkAt(0.5f, 0.5f))
        zoom(3f)
        val before = checkMark().placement
        val onHandle = knobOnScreen() - pageBounds().topLeft
        val slop = composeRule.activity.let { android.view.ViewConfiguration.get(it).scaledTouchSlop.toFloat() }

        dragOnScreen(onHandle, Offset(slop * 1.5f, slop * 1.5f))

        composeRule.runOnIdle {
            assertNotEquals("resized after 1.5 slop on screen", before.widthPercent, checkMark().placement.widthPercent)
        }
    }

    private fun assertTouchTargetOnScreen(label: String) {
        val bounds = checkMarkBounds()
        val minPx = TargetDp * dp - 1f
        val maxPx = 2 * TargetDp * dp
        assertTrue("$label width ${bounds.width / dp} dp", bounds.width in minPx..maxPx)
        assertTrue("$label height ${bounds.height / dp} dp", bounds.height in minPx..maxPx)
    }

    /** No pixel of the check mark's image, inset by a pixel of rounding, is the frame's colour. */
    private fun assertElementUncovered(label: String) {
        val image = checkMarkImageOnScreen()
        val page = pageBounds()
        val pixels = page().captureToImage().toPixelMap()
        val covered = ((image.left - page.left).toInt() + 1 until (image.right - page.left).toInt() - 1).sumOf { x ->
            ((image.top - page.top).toInt() + 1 until (image.bottom - page.top).toInt() - 1).count { y ->
                pixels[x, y].isNear(frameColor, KnobTolerance)
            }
        }
        assertEquals("$label pixels of the frame on the element", 0, covered)
    }

    /** Rows of the frame's top edge, down the middle of the check mark's image. */
    private fun strokeThicknessPx(): Int {
        val image = checkMarkImageOnScreen()
        val page = pageBounds()
        val pixels = page().captureToImage().toPixelMap()
        val x = (image.center.x - page.left).toInt()
        val frameTop = (image.top - page.top - SignatureFrameStyle.padding.value * dp).toInt()
        return (frameTop - (3 * dp).toInt()..frameTop + (3 * dp).toInt()).count { y ->
            y in 0 until pixels.height && pixels[x, y].isNear(frameColor, StrokeTolerance)
        }
    }

    /**
     * The knob's width, across its ring: its widest row from its centre down, below the frame's bottom
     * edge, which would run into it. A pixel of rounding in where the centre lands moves
     * that row only a little.
     */
    private fun knobChordPx(): Int {
        val knob = knobOnScreen()
        val page = pageBounds()
        val pixels = page().captureToImage().toPixelMap()
        val cx = (knob.x - page.left).toInt()
        val cy = (knob.y - page.top).toInt()
        val reach = (KnobWindowDp * dp).toInt()
        fun isRing(x: Int, y: Int) =
            x in 0 until pixels.width && y in 0 until pixels.height && pixels[x, y].isNear(frameColor, KnobTolerance)
        return (cy..cy + reach).maxOf { y ->
            val left = (cx - reach..cx + reach).firstOrNull { isRing(it, y) } ?: return@maxOf 0
            val right = (cx - reach..cx + reach).last { isRing(it, y) }
            if (left <= cx - reach) 0 else right - left + 1
        }
    }

    private fun Color.isNear(other: Color, tolerance: Float): Boolean =
        abs(red - other.red) + abs(green - other.green) + abs(blue - other.blue) < tolerance

    /** The check mark's image, from its placement through the page's zoom, in root pixels. */
    private fun checkMarkImageOnScreen(): Rect {
        val page = pageBounds()
        val element = checkMark()
        val p = element.placement
        val left = page.width * p.xPercent
        val top = page.height * p.yPercent
        val width = page.width * p.widthPercent
        val height = width / element.aspectRatio
        return Rect(toScreen(Offset(left, top)), toScreen(Offset(left + width, top + height)))
    }

    /** The knob's centre where the frame's own geometry puts it, in root pixels. */
    private fun knobOnScreen(): Offset {
        val page = pageBounds()
        val element = checkMark()
        val zones = SignatureGrabPolicy.zones(
            placement = element.placement,
            frame = SignaturePageFrame(page.width, page.height, element.aspectRatio, element.sizeBounds),
            metrics = SignatureFrameStyle.metrics(dp, transform.scale)
        )
        return toScreen(Offset(zones.knob.centerX, zones.knob.centerY))
    }

    /** A point of the unzoomed page through the page's zoom, in root pixels. */
    private fun toScreen(local: Offset): Offset {
        val page = pageBounds()
        val center = Offset(page.width / 2f, page.height / 2f)
        return page.topLeft + center + (local - center) * transform.scale + transform.offset
    }

    private fun checkMarkBounds(): Rect = composeRule.onNode(
        hasContentDescription(composeRule.activity.getString(R.string.stamp_menu_check), substring = true)
    ).fetchSemanticsNode().boundsInRoot

    private fun checkMark() = state.elements.last()

    private fun checkMarkId() = checkMark().id

    private fun withCheckMarkAt(x: Float, y: Float): SignDocumentUiState = checkNotNull(
        SigningElementsReducer.addText(
            signedSigningState(),
            TextStampSpec.CHECK_MARK,
            TextStampKind.Check,
            aspect,
            PagePoint(x, y)
        )
    )

    private fun tapOnScreen(position: Offset) {
        page().performTouchInput {
            down(0, position)
            up(0)
        }
        composeRule.waitForIdle()
    }

    private fun dragOnScreen(start: Offset, by: Offset, steps: Int = DragSteps) {
        page().performTouchInput {
            down(0, start)
            repeat(steps) { step -> moveTo(0, start + by * ((step + 1).toFloat() / steps)) }
            up(0)
        }
        composeRule.waitForIdle()
    }

    private fun zoom(scale: Float) {
        val size = viewport()
        composeRule.runOnUiThread {
            transform.transform(
                centroid = Offset(size.width / 2f, size.height / 2f),
                pan = Offset.Zero,
                zoom = scale / transform.scale,
                viewportSize = size
            )
        }
        composeRule.waitForIdle()
    }

    private fun viewport(): IntSize {
        val bounds = pageBounds()
        return IntSize(bounds.width.toInt(), bounds.height.toInt())
    }

    private fun pageBounds(): Rect = page().fetchSemanticsNode().boundsInRoot

    private fun page() = composeRule.onNodeWithTag(PageTag)

    private fun setPage(initial: SignDocumentUiState) {
        state = initial
        composeRule.activityRule.scenario.onActivity {
            it.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        }
        composeRule.waitUntil(PortraitTimeoutMillis) {
            composeRule.activity.resources.configuration.orientation == Configuration.ORIENTATION_PORTRAIT
        }
        composeRule.setContent { ScannerAppTheme { ZoomablePage() } }
        composeRule.waitForIdle()
    }

    @Composable
    private fun ZoomablePage() {
        val session = SignDocumentSession(
            state = state,
            onDrawSignature = {},
            onUseSavedSignature = {},
            onScanSignature = {},
            onPickSignature = {},
            elements = SigningSessionElements(
                actions = SigningElementActions(
                    onSelect = { id -> update(SigningElementsReducer.select(state, id)) },
                    onPlace = { id, placement -> update(SigningElementsReducer.placeElement(state, id, placement)) },
                    onMove = { _, _ -> },
                    onResize = { _, _ -> }
                ),
                onRemove = {},
                onArm = {},
                onClearSelection = { update(SigningElementsReducer.select(state, null)) },
                onAddCheckMark = {},
                textDraft = SigningTextDraftActions(onOpen = {}, onTextChange = {}, onMove = {}, onApply = {}, onCancel = {}),
                textPreview = { null }
            ),
            onPageAspectRatio = { ratio -> update(SigningElementsReducer.pageAspectRatio(state, ratio)) },
            pageChanged = {},
            onSave = {},
            exit = SigningExitActions(onClose = {}, onSave = {}, onDiscard = {}, onKeepEditing = {}),
            onCancel = {},
            onSetPromoteOnSave = {},
            selectionAnchor = selectionAnchor
        )
        Box(modifier = Modifier.fillMaxWidth().aspectRatio(PageAspectRatio).testTag(PageTag)) {
            ZoomableDocumentTransformBox(
                transformState = transform,
                gestures = DocumentPageZoomGestures.PinchOnly,
                modifier = Modifier.fillMaxSize()
            ) {
                SigningPageOverlay(signing = session, pageIndex = 0, scale = transform.scale)
            }
        }
    }

    private fun update(next: SignDocumentUiState?) {
        if (next != null) state = next
    }

    private companion object {
        const val PageAspectRatio = 0.7071f
        const val PageTag = "zoomable_page"
        const val PortraitTimeoutMillis = 5_000L
        const val TargetDp = 48f
        const val DragSteps = 6
        const val PixelTolerance = 2
        const val StrokeTolerance = 0.35f
        const val KnobTolerance = 0.2f
        const val KnobWindowDp = 12f
        const val DragDp = 40f
    }
}
