package com.rafaelpaula.beamdocs.signatures.ui

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.click
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.height
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.core.ui.theme.ScannerAppTheme
import com.rafaelpaula.beamdocs.signatures.domain.model.TextStampKind
import com.rafaelpaula.beamdocs.signatures.domain.model.TextStampSpec
import com.rafaelpaula.beamdocs.signing.ui.SigningAddKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The armed tool's instruction (plan R4): a pill in the context row with Cancel, there until a
 * tap places the element or the tool is put away. The session runs on [SigningElementsReducer]
 * and the page through [SigningPageOverlay], as in [SigningElementsInstrumentedTest].
 */
@RunWith(AndroidJUnit4::class)
class SigningPlacementHintInstrumentedTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private var state by mutableStateOf(SignDocumentUiState())
    private val aspect: (String) -> Float = { text -> 0.5f + text.length * 0.5f }

    private fun string(id: Int): String = composeRule.activity.getString(id)

    @Test
    fun theInstructionStaysUntilSomethingIsDone() {
        setSurface()
        arm(SigningAddKind.CheckMark)

        hintText(R.string.fill_sign_hint_check).assertIsDisplayed()
        hintCancel().assertIsDisplayed()
        // Nothing times it out.
        composeRule.mainClock.advanceTimeBy(TenSecondsMillis)
        hintText(R.string.fill_sign_hint_check).assertIsDisplayed()
    }

    /**
     * At the normal text size the pill fits the least Detail reserves for this slot above the
     * tools (`DetailOcrRowMinHeight`, 60 dp since `podglad-b-screen`; checked against the older 56 dp), even with the instruction on two lines, so
     * arming a tool does not move the page. Larger text is checked on the device.
     */
    @Test
    fun atTheNormalTextSizeThePillFitsTheSlotAboveTheTools() {
        setSurface()
        arm(SigningAddKind.Date)

        val height = composeRule.onNodeWithTag(SigningPlacementHintTag).getUnclippedBoundsInRoot().height
        assertTrue("pill $height over $SlotMinHeightDp dp", height.value <= SlotMinHeightDp + 0.5f)
        assertTrue("pill $height under a touch row", height.value >= BeamUi.minTouchTarget.value - 0.5f)
    }

    @Test
    fun cancelPutsTheToolAwayAndChangesNothing() {
        setSurface()
        val before = state
        arm(SigningAddKind.Text)

        hintCancel().performClick()

        composeRule.onNodeWithTag(SigningPlacementHintTag).assertDoesNotExist()
        pageTapLayer().performTouchInput { click(percentOffset(0.2f, 0.2f)) }
        composeRule.runOnIdle {
            assertEquals(null, state.armedTool)
            assertEquals(null, state.textDraft)
            assertEquals(before.elements, state.elements)
            assertEquals(before.canSave, state.canSave)
        }
    }

    @Test
    fun theInstructionGoesOnceTheElementIsPlaced() {
        setSurface()
        val count = state.elements.size
        arm(SigningAddKind.CheckMark)

        pageTapLayer().performTouchInput { click(percentOffset(0.2f, 0.2f)) }

        composeRule.onNodeWithTag(SigningPlacementHintTag).assertDoesNotExist()
        composeRule.runOnIdle { assertEquals(count + 1, state.elements.size) }
    }

    @Test
    fun aTextTapSwapsTheInstructionForTheKeyboardField() {
        setSurface()
        arm(SigningAddKind.Text)
        hintText(R.string.fill_sign_hint_text).assertIsDisplayed()

        pageTapLayer().performTouchInput { click(percentOffset(0.2f, 0.2f)) }

        composeRule.onNodeWithTag(SigningPlacementHintTag).assertDoesNotExist()
        composeRule.onNodeWithTag(SigningTextDraftPanelTag).assertIsDisplayed()
    }

    private fun setSurface() {
        state = signedSigningState()
        composeRule.setContent {
            ScannerAppTheme {
                // The device's own text size is not under test; the normal one is.
                val base = LocalDensity.current
                CompositionLocalProvider(LocalDensity provides Density(base.density, 1f)) { Surface() }
            }
        }
        composeRule.waitForIdle()
    }

    private fun arm(kind: SigningAddKind) {
        update(SigningElementsReducer.arm(state, kind))
        composeRule.waitForIdle()
    }

    @Composable
    private fun Surface() {
        val session = SignDocumentSession(
            state = state,
            onDrawSignature = {},
            onUseSavedSignature = {},
            onScanSignature = {},
            onPickSignature = {},
            elements = SigningSessionElements(
                actions = SigningElementActions(
                    onSelect = { id -> update(SigningElementsReducer.select(state, id)) },
                    onPlace = { _, _ -> },
                    onMove = { _, _ -> },
                    onResize = { _, _ -> }
                ),
                onRemove = {},
                onArm = { kind -> update(SigningElementsReducer.arm(state, kind)) },
                onClearSelection = { update(SigningElementsReducer.select(state, null)) },
                onAddCheckMark = { point ->
                    update(SigningElementsReducer.addText(state, TextStampSpec.CHECK_MARK, TextStampKind.Check, aspect, point))
                },
                textDraft = SigningTextDraftActions(
                    onOpen = { request -> update(SigningTextDraftReducer.open(state, request) { "" }) },
                    onTextChange = {},
                    onMove = {},
                    onApply = {},
                    onCancel = { update(SigningTextDraftReducer.cancel(state)) }
                ),
                textPreview = { null }
            ),
            onPageAspectRatio = { ratio -> update(SigningElementsReducer.pageAspectRatio(state, ratio)) },
            pageChanged = {},
            onSave = {},
            exit = SigningExitActions(onClose = {}, onSave = {}, onDiscard = {}, onKeepEditing = {}),
            onCancel = {},
            onSetPromoteOnSave = {},
            selectionAnchor = SigningSelectionAnchor()
        )
        Column(modifier = Modifier.fillMaxSize()) {
            Box(modifier = Modifier.fillMaxWidth().aspectRatio(PageAspectRatio)) {
                SigningPageOverlay(signing = session, pageIndex = 0, scale = 1f)
            }
            SigningContextRow(session = session, modifier = Modifier.fillMaxWidth())
        }
    }

    private fun update(next: SignDocumentUiState?) {
        if (next != null) state = next
    }

    private fun pageTapLayer() = composeRule.onNodeWithTag(SigningPageTapLayerTag)

    private fun hintText(id: Int) =
        composeRule.onNode(hasText(string(id)) and hasAnyAncestor(hasTestTag(SigningPlacementHintTag)))

    private fun hintCancel() = composeRule.onNode(
        hasText(string(R.string.cancel)) and hasClickAction() and hasAnyAncestor(hasTestTag(SigningPlacementHintTag))
    )

    private companion object {
        const val PageAspectRatio = 0.7071f
        const val TenSecondsMillis = 10_000L
        const val SlotMinHeightDp = 56f
    }
}
