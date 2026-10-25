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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.IntSize
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.core.ui.theme.ScannerAppTheme
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentPageTransformState
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentPageZoomGestures
import com.rafaelpaula.beamdocs.documents.ui.contract.ZoomableDocumentTransformBox
import com.rafaelpaula.beamdocs.signatures.domain.model.TextStampKind
import com.rafaelpaula.beamdocs.signatures.domain.model.TextStampSpec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The selected element's toolbar follows the element through the page's pan and zoom (plan
 * 2.4, variant A): the real overlay in the real zoomable page box, with the toolbar over the
 * box outside the zoom, as Detail lays it out. It sits right above the element, below it near
 * the page's top, and goes while the element is out of view.
 */
@RunWith(AndroidJUnit4::class)
class SigningSelectionToolbarInstrumentedTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private var state by mutableStateOf(SignDocumentUiState())
    private val selectionAnchor = SigningSelectionAnchor()
    private val transform = DocumentPageTransformState()
    private val aspect: (String) -> Float = { text -> 0.5f + text.length * 0.5f }

    private val dp: Float get() = composeRule.density.density

    @Test
    fun theToolbarStaysRightAboveTheElementThroughZoomAndPan() {
        setPage(withCheckMarkAt(0.5f, 0.5f))
        assertRightAbove("1x")

        zoom(2f)
        assertRightAbove("2x")

        val size = viewport()
        composeRule.runOnUiThread { transform.pan(Offset(-40 * dp, 30 * dp), size) }
        composeRule.waitForIdle()
        assertRightAbove("2x panned")
    }

    @Test
    fun theToolbarGoesWhileTheElementIsOutOfViewAndComesBackWithIt() {
        setPage(withCheckMarkAt(0.5f, 0.5f))
        zoom(3f)
        val size = viewport()

        // The page's right edge: the element in the middle is out of view.
        composeRule.runOnUiThread { transform.pan(Offset(-100_000f, 0f), size) }
        composeRule.waitForIdle()
        toolbar().assertDoesNotExist()
        composeRule.runOnIdle { assertEquals("still selected", checkMarkId(), state.selectedElementId) }

        // Back by exactly as far: the page's left edge would hide it on the other side.
        composeRule.runOnUiThread { transform.pan(-transform.offset, size) }
        composeRule.waitForIdle()
        assertRightAbove("back in view")
    }

    @Test
    fun atThePagesTopTheToolbarGoesBelowTheElement() {
        setPage(withCheckMarkAt(0.5f, 0f))

        val toolbar = toolbarBounds()
        val image = imageOnScreen("top")
        assertTrue("toolbar starts at ${toolbar.top}, element ends at ${image.bottom}", toolbar.top > image.bottom)
        val gap = toolbar.top - image.bottom
        assertTrue("toolbar ${gap / dp} dp below the element", gap < BeamUi.minTouchTarget.value * dp)
        assertEquals("centred on the element", image.center.x, toolbar.center.x, 1f)
    }

    /** Docked, the same actions stand in the host's column, and go with the selection. */
    @Test
    fun theDockedToolbarCarriesTheSameActionsAndGoesWithTheSelection() {
        state = withCheckMarkAt(0.5f, 0.5f)
        composeRule.setContent {
            ScannerAppTheme {
                SigningDockedSelectionToolbar(session = inertSigningSession(state, selectionAnchor), onChangeSignature = {})
            }
        }

        listOf(R.string.stamp_shrink, R.string.stamp_grow, R.string.stamp_remove_description, R.string.fill_sign_done)
            .forEach { id ->
                composeRule.onNode(
                    hasContentDescription(composeRule.activity.getString(id)) and hasClickAction()
                ).assertIsDisplayed()
            }
        composeRule.runOnIdle { state = state.copy(selectedElementId = null) }
        toolbar().assertDoesNotExist()
    }

    /** Above the element's image, a few dp from its frame, centred on it. */
    private fun assertRightAbove(label: String) {
        val toolbar = toolbarBounds()
        val image = imageOnScreen(label)
        assertTrue("$label: toolbar ends at ${toolbar.bottom}, element starts at ${image.top}", toolbar.bottom < image.top)
        val gap = image.top - toolbar.bottom
        assertTrue("$label: toolbar ${gap / dp} dp above the element", gap < BeamUi.minTouchTarget.value * dp / 2)
        // Within the toolbar's whole-pixel placement.
        assertEquals("$label: centred on the element", image.center.x, toolbar.center.x, 2f)
    }

    /**
     * The element's image as the frame reports it to the toolbar, checked against where the
     * element's own semantics say it is now, so a report left behind by a pan cannot pass.
     */
    private fun imageOnScreen(label: String): Rect {
        val image = composeRule.runOnIdle { checkNotNull(selectionAnchor.bounds) { "$label: nothing reported" }.inRoot }
        val element = checkMarkBounds()
        assertTrue(
            "$label: reported $image outside the element at $element",
            element.contains(image.center) && image.width <= element.width && image.height <= element.height
        )
        return image
    }

    private fun toolbar() = composeRule.onNodeWithTag(SigningSelectionToolbarTag)

    private fun toolbarBounds(): Rect = toolbar().fetchSemanticsNode().boundsInRoot

    private fun checkMarkBounds(): Rect = composeRule.onNode(
        hasContentDescription(composeRule.activity.getString(R.string.stamp_menu_check), substring = true)
    ).fetchSemanticsNode().boundsInRoot

    private fun checkMarkId() = state.elements.last().id

    private fun withCheckMarkAt(x: Float, y: Float): SignDocumentUiState = checkNotNull(
        SigningElementsReducer.addText(
            signedSigningState(),
            TextStampSpec.CHECK_MARK,
            TextStampKind.Check,
            aspect,
            PagePoint(x, y)
        )
    )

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
        val bounds = composeRule.onNodeWithTag(PageTag).fetchSemanticsNode().boundsInRoot
        return IntSize(bounds.width.toInt(), bounds.height.toInt())
    }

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
        val session = inertSigningSession(state, selectionAnchor)
        Box(modifier = Modifier.fillMaxWidth().aspectRatio(PageAspectRatio)) {
            Box(modifier = Modifier.fillMaxSize().testTag(PageTag)) {
                ZoomableDocumentTransformBox(
                    transformState = transform,
                    gestures = DocumentPageZoomGestures.PinchOnly,
                    modifier = Modifier.fillMaxSize()
                ) {
                    SigningPageOverlay(signing = session, pageIndex = 0, scale = transform.scale)
                }
            }
            SigningSelectionToolbar(session = session, onChangeSignature = {}, modifier = Modifier.matchParentSize())
        }
    }

    private companion object {
        const val PageAspectRatio = 0.7071f
        const val PageTag = "zoomable_page"
        const val PortraitTimeoutMillis = 5_000L
    }
}
