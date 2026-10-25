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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.TouchInjectionScope
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.theme.ScannerAppTheme
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentPageZoomGestures
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentPageTransformState
import com.rafaelpaula.beamdocs.documents.ui.contract.ZoomableDocumentTransformBox
import com.rafaelpaula.beamdocs.signatures.domain.model.StampContent
import com.rafaelpaula.beamdocs.signatures.domain.model.TextStampKind
import com.rafaelpaula.beamdocs.signatures.domain.model.TextStampSpec
import com.rafaelpaula.beamdocs.signing.ui.SigningAddKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Who owns a gesture in the editor once the page can zoom: the real element frames in the
 * real page overlay, inside the real zoomable page box, with the session wired to
 * [SigningElementsReducer]. A gesture whose first finger lands on an element is the
 * element's, every finger of it; one whose first finger lands on the page is the page's.
 */
@RunWith(AndroidJUnit4::class)
class SigningGestureOwnershipInstrumentedTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private var state by mutableStateOf(SignDocumentUiState())
    private val selectionAnchor = SigningSelectionAnchor()
    private val transform = DocumentPageTransformState()
    private val aspect: (String) -> Float = { text -> 0.5f + text.length * 0.5f }

    @Test
    fun aPinchThatStartsOnAnElementScalesTheElementNotThePage() {
        setPage(signedSigningState())
        val before = signaturePlacement()
        val onSignature = signatureCenter()

        page().performTouchInput {
            down(0, onSignature)
            down(1, percentOffset(0.5f, 0.15f))
            spreadSecondFinger(away = Offset(0f, -PinchStepPx))
            up(1)
            up(0)
        }

        composeRule.runOnIdle {
            val after = signaturePlacement()
            assertTrue("element grew: $before -> $after", after.widthPercent > before.widthPercent)
            assertPageUntouched()
        }
    }

    @Test
    fun aPinchThatStartsOnThePageZoomsThePageAndLeavesALaterTouchedElementAlone() {
        val withText = checkNotNull(SigningElementsReducer.addText(signedSigningState(), "Berlin", TextStampKind.Text, aspect))
        setPage(withText)
        val selected = withText.selectedElementId
        val before = signaturePlacement()
        val onSignature = signatureCenter()

        page().performTouchInput {
            down(0, percentOffset(0.5f, 0.15f))
            down(1, onSignature)
            spreadFirstFinger(away = Offset(0f, -PinchStepPx))
            up(0)
            up(1)
        }

        composeRule.runOnIdle {
            assertTrue("page zoomed: ${transform.scale}", transform.scale > 1f)
            assertEquals("signature not moved", before, signaturePlacement())
            assertEquals("selection kept", selected, state.selectedElementId)
        }
    }

    @Test
    fun anElementKeepsTheGestureFromOneToTwoAndBackToOneFinger() {
        setPage(signedSigningState())
        val before = signaturePlacement()
        val onSignature = signatureCenter()

        page().performTouchInput {
            down(0, onSignature)
            down(1, percentOffset(0.5f, 0.15f))
            spreadSecondFinger(away = Offset(0f, -PinchStepPx))
            up(1)
            repeat(PinchSteps) { step ->
                moveTo(0, onSignature + Offset((step + 1) * PinchStepPx, 0f))
            }
            up(0)
        }

        composeRule.runOnIdle {
            val after = signaturePlacement()
            assertTrue("element grew: $before -> $after", after.widthPercent > before.widthPercent)
            assertTrue("element moved with the last finger: $before -> $after", after.xPercent > before.xPercent)
            assertPageUntouched()
        }
    }

    @Test
    fun aSecondFingerMovingLessThanTheSlopOverAnElementGestureLeavesThePageAlone() {
        setPage(signedSigningState())
        val before = signaturePlacement()
        val onSignature = signatureCenter()

        page().performTouchInput {
            down(0, onSignature)
            val beside = percentOffset(0.5f, 0.15f)
            down(1, beside)
            moveTo(1, beside + Offset(0f, -2f))
            moveTo(1, beside + Offset(0f, -4f))
            up(1)
            up(0)
        }

        composeRule.runOnIdle {
            assertEquals("element unchanged below the slop", before, signaturePlacement())
            assertPageUntouched()
        }
    }

    @Test
    fun aPinchOnThePageWithAnArmedToolPlacesNothing() {
        setPage(checkNotNull(SigningElementsReducer.arm(signedSigningState(), SigningAddKind.CheckMark)))

        page().performTouchInput {
            down(0, percentOffset(0.4f, 0.2f))
            down(1, percentOffset(0.6f, 0.3f))
            spreadSecondFinger(away = Offset(PinchStepPx, PinchStepPx))
            up(1)
            up(0)
        }

        composeRule.runOnIdle {
            assertTrue("page zoomed: ${transform.scale}", transform.scale > 1f)
            assertEquals("nothing placed", 1, state.elements.size)
            assertEquals("tool still armed", SigningAddKind.CheckMark, state.armedTool)
        }
    }

    @Test
    fun aOneFingerTapOnThePageStillPlacesTheArmedTool() {
        setPage(checkNotNull(SigningElementsReducer.arm(signedSigningState(), SigningAddKind.CheckMark)))

        page().performTouchInput {
            down(0, percentOffset(0.2f, 0.3f))
            up(0)
        }

        composeRule.runOnIdle {
            assertEquals(2, state.elements.size)
            assertEquals(TextStampSpec.CHECK_MARK, (state.elements.last().content as? StampContent.Text)?.text)
        }
    }

    private fun assertPageUntouched() {
        assertEquals("page scale", 1f, transform.scale)
        assertEquals("page offset", Offset.Zero, transform.offset)
    }

    private fun TouchInjectionScope.spreadSecondFinger(away: Offset) {
        val start = currentPosition(1) ?: return
        repeat(PinchSteps) { step -> moveTo(1, start + away * (step + 1).toFloat()) }
    }

    private fun TouchInjectionScope.spreadFirstFinger(away: Offset) {
        val start = currentPosition(0) ?: return
        repeat(PinchSteps) { step -> moveTo(0, start + away * (step + 1).toFloat()) }
    }

    /** The signature's centre in the page node's own coordinates. */
    private fun signatureCenter(): Offset {
        val pageBounds = page().fetchSemanticsNode().boundsInRoot
        val signature = composeRule.onNode(
            hasContentDescription(composeRule.activity.getString(R.string.signature_overlay_state, 1, 30, 70))
        ).fetchSemanticsNode().boundsInRoot
        return signature.center - pageBounds.topLeft
    }

    private fun signaturePlacement() = state.elements.first { it.id == TestSignatureId }.placement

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
                    onMove = { id, direction -> update(SigningElementsReducer.moveElement(state, id, direction)) },
                    onResize = { id, delta -> update(SigningElementsReducer.resizeElement(state, id, delta)) }
                ),
                onRemove = {},
                onArm = {},
                onClearSelection = { update(SigningElementsReducer.select(state, null)) },
                onAddCheckMark = { point ->
                    update(SigningElementsReducer.addText(state, TextStampSpec.CHECK_MARK, TextStampKind.Check, aspect, point))
                },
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
        const val PinchSteps = 8
        const val PinchStepPx = 20f
    }
}
