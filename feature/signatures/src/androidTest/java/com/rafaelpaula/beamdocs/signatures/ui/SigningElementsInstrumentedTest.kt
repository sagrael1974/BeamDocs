package com.rafaelpaula.beamdocs.signatures.ui

import android.content.pm.ActivityInfo
import android.content.res.Configuration
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.theme.ScannerAppTheme
import com.rafaelpaula.beamdocs.signatures.domain.model.DateStampFormat
import com.rafaelpaula.beamdocs.signatures.domain.model.SignaturePlacement
import com.rafaelpaula.beamdocs.signatures.domain.model.StampLimits
import com.rafaelpaula.beamdocs.signatures.domain.model.TextStampKind
import com.rafaelpaula.beamdocs.signatures.domain.model.TextStampSpec
import com.rafaelpaula.beamdocs.signing.ui.SigningAddKind
import java.time.Clock
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Fill and Sign Lite on the real signing composables: the session's add calls, the
 * text dialog, one frame per element with the handle on the selected one,
 * selection by touch, the topmost element winning an overlap, the limit and TalkBack.
 *
 * The session is wired to [SigningElementsReducer] directly - the reducer the
 * ViewModel commits through - so the test needs no repositories; the overlay goes
 * through [SigningPageOverlay], the same wiring the document viewer uses.
 */
@RunWith(AndroidJUnit4::class)
class SigningElementsInstrumentedTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private var state by mutableStateOf(SignDocumentUiState())
    private var request by mutableStateOf<StampTextRequest?>(null)
    private var changeTaps = 0

    // One unit of width per character plus padding: aspects the frames can draw.
    private val aspect: (String) -> Float = { text -> 0.5f + text.length * 0.5f }

    private fun string(id: Int, vararg args: Any): String = composeRule.activity.getString(id, *args)

    @Test
    fun addTextThroughTheToolAndTheDialogPlacesASelectedFrame() {
        setSurface(signedState())

        tool(R.string.stamp_menu_text).performClick()
        composeRule.onNodeWithText(string(R.string.stamp_dialog_text_title)).assertIsDisplayed()
        okButton().assertIsNotEnabled()
        textField().performTextInput("Zażółć gęślą jaźń")
        okButton().assertIsEnabled().performClick()

        element("Zażółć gęślą jaźń").assertIsSelected()
        signature().assertIsNotSelected()
        handleAction(R.string.stamp_edit_description).assertIsDisplayed()
        handleAction(R.string.stamp_remove_description).assertIsDisplayed()
        assertTrue(handleActions(R.string.signature_change_description).isEmpty())
    }

    @Test
    fun okStaysDisabledForWhitespace() {
        setSurface(signedState())

        tool(R.string.stamp_menu_text).performClick()
        textField().performTextInput("   ")

        okButton().assertIsNotEnabled()
    }

    @Test
    fun dateOpensPrefilledWithTodayInTheAppLanguage() {
        setSurface(signedState())
        val locale = composeRule.activity.resources.configuration.locales[0]

        tool(R.string.stamp_menu_date).performClick()

        val today = DateStampFormat.today(locale, Clock.systemUTC(), ZoneId.systemDefault())
        textField().assert(hasText(today))
        okButton().performClick()
        composeRule.onNode(hasContentDescription(string(R.string.stamp_menu_date), substring = true) and
            hasContentDescription(today, substring = true)).assertIsSelected()
    }

    @Test
    fun editReopensWithTheTextAndReplacesIt() {
        setSurface(withText(signedState(), "Berlin"))

        handleAction(R.string.stamp_edit_description).performClick()
        composeRule.onNodeWithText(string(R.string.stamp_dialog_edit_title)).assertIsDisplayed()
        textField().assert(hasText("Berlin"))
        textField().performTextReplacement("Hamburg")
        okButton().performClick()

        element("Hamburg").assertIsSelected()
        assertTrue(elements("Berlin").isEmpty())
    }

    @Test
    fun removeDeletesTheElementAndATouchSelectsTheSignatureAgain() {
        setSurface(withText(signedState(), "Berlin"))

        handleAction(R.string.stamp_remove_description).performClick()

        assertTrue(elements("Berlin").isEmpty())
        signature().assertIsNotSelected()
        assertTrue(handleActions(R.string.signature_change_description).isEmpty())
        signature().performTouchInput { click(center) }
        signature().assertIsSelected()
        handleAction(R.string.signature_change_description).performClick()
        composeRule.runOnIdle { assertEquals(1, changeTaps) }
    }

    @Test
    fun aCheckMarkIsPlacedAtOnceAndOffersOnlyRemove() {
        setSurface(signedState())

        tool(R.string.stamp_menu_check).performClick()

        composeRule.runOnIdle { assertEquals(null, request) }
        composeRule.onNode(hasContentDescription(string(R.string.stamp_menu_check), substring = true))
            .assertIsSelected()
        handleAction(R.string.stamp_remove_description).assertIsDisplayed()
        assertTrue(handleActions(R.string.stamp_edit_description).isEmpty())
    }

    @Test
    fun touchingAnotherElementSelectsIt() {
        setSurface(withText(signedState(), "Berlin"))

        // Low on the signature: the element just above it reaches down with its touch margin.
        signature().performTouchInput { click(percentOffset(0.5f, 0.8f)) }

        signature().assertIsSelected()
        element("Berlin").assertIsNotSelected()
        handleAction(R.string.signature_change_description).assertIsDisplayed()
    }

    @Test
    fun aTouchOnOverlappingElementsSelectsTheTopmost() {
        val spot = SignaturePlacement(pageIndex = 0, xPercent = 0.3f, yPercent = 0.2f, widthPercent = 0.2f)
        var overlapping = withText(withText(signedState(), "Low"), "Top")
        overlapping = SigningElementsReducer.placeElement(overlapping, 2L, spot) ?: overlapping
        overlapping = SigningElementsReducer.placeElement(overlapping, 3L, spot) ?: overlapping
        overlapping = SigningElementsReducer.select(overlapping, TestSignatureId) ?: overlapping
        assertEquals(overlapping.elements[1].placement, overlapping.elements[2].placement)
        setSurface(overlapping)

        element("Low").performTouchInput { click(center) }

        element("Top").assertIsSelected()
        element("Low").assertIsNotSelected()
    }

    @Test
    fun theToolsAreOffAtTheLimitAndTheContextRowSaysWhy() {
        var full = signedState()
        repeat(StampLimits.MAX_ADDED_PER_PAGE) { full = withText(full, "Item $it") }
        setSurface(full)

        tool(R.string.stamp_menu_text).assertIsNotEnabled()
        composeRule.onNodeWithText(
            string(R.string.stamp_limit_reached, StampLimits.MAX_ADDED_PER_PAGE, StampLimits.MAX_ADDED_PER_DOCUMENT)
        ).assertIsDisplayed()
    }

    @Test
    fun theSelectedElementsActionsSitUnderThePageNotOverIt() {
        setSurface(withText(signedState(), "Berlin"))

        listOf(R.string.stamp_shrink, R.string.stamp_grow, R.string.stamp_edit_description, R.string.stamp_remove_description)
            .forEach { id ->
                composeRule.onNode(
                    hasContentDescription(string(id)) and hasClickAction() and !hasAnyAncestor(hasTestTag(PageTag))
                ).assertIsDisplayed()
                assertTrue(
                    "'${string(id)}' over the page",
                    composeRule.onAllNodes(
                        hasContentDescription(string(id)) and hasClickAction() and hasAnyAncestor(hasTestTag(PageTag))
                    ).fetchSemanticsNodes().isEmpty()
                )
            }
    }

    @Test
    fun theSignatureCanBeResizedAndRemovedFromTheContextRow() {
        setSurface(signedState())
        val before = state.elements.single().placement

        handleAction(R.string.signature_grow).performClick()
        composeRule.runOnIdle {
            assertTrue("grew", state.elements.single().placement.widthPercent > before.widthPercent)
        }
        handleAction(R.string.stamp_remove_description).performClick()

        composeRule.runOnIdle {
            assertTrue("signature still there", state.elements.isEmpty())
            assertEquals(null, state.signaturePreview)
        }
    }

    @Test
    fun talkBackCanSelectMoveAndResizeAnElementWithoutDragging() {
        var two = withText(signedState(), "Berlin")
        two = SigningElementsReducer.select(two, TestSignatureId) ?: two
        setSurface(two)
        val before = state.elements.last().placement

        element("Berlin").performClick()
        element("Berlin").assertIsSelected()
        element("Berlin").runCustomAction(string(R.string.stamp_nudge_down))
        element("Berlin").runCustomAction(string(R.string.stamp_grow))

        composeRule.runOnIdle {
            val after = state.elements.last().placement
            assertTrue("moved down: $before -> $after", after.yPercent > before.yPercent)
            assertTrue("grew: $before -> $after", after.widthPercent > before.widthPercent)
        }
    }

    private fun signedState(): SignDocumentUiState = signedSigningState()

    private fun withText(from: SignDocumentUiState, text: String): SignDocumentUiState =
        checkNotNull(SigningElementsReducer.addText(from, text, TextStampKind.Text, aspect))

    private fun setSurface(initial: SignDocumentUiState) {
        state = initial
        holdPortrait()
        composeRule.setContent {
            ScannerAppTheme { SigningSurface() }
        }
        composeRule.waitForIdle()
    }

    @Composable
    private fun SigningSurface() {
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
                onRemove = { id -> update(SigningElementsReducer.remove(state, id)) },
                onAddCheckMark = {
                    update(SigningElementsReducer.addText(state, TextStampSpec.CHECK_MARK, TextStampKind.Check, aspect))
                },
                onOpenTextDialog = { request = it },
                textPreview = { null }
            ),
            onPageAspectRatio = { ratio -> update(SigningElementsReducer.pageAspectRatio(state, ratio)) },
            pageChanged = {},
            onSave = {},
            onCancelSave = {},
            onCancel = {},
            onSetPromoteOnSave = {}
        )
        Column(modifier = Modifier.fillMaxSize()) {
            Box(modifier = Modifier.fillMaxWidth().aspectRatio(PageAspectRatio).testTag(PageTag)) {
                SigningPageOverlay(signing = session, pageIndex = 0)
            }
            SigningContextRow(session = session, onChangeSignature = { changeTaps++ })
            SessionTools(session)
        }
        request?.let { current ->
            StampTextDialogHost(
                request = current,
                state = state,
                onAddText = { text, kind -> update(SigningElementsReducer.addText(state, text, kind, aspect)) },
                onEditText = { id, text -> update(SigningElementsReducer.editText(state, id, text, aspect)) },
                onClose = { request = null }
            )
        }
    }

    /**
     * Stands in for the host's tool bar, which lives in Detail: the same calls into the
     * session, nothing of the host's chrome.
     */
    @Composable
    private fun SessionTools(session: SignDocumentSession) {
        Row {
            listOf(
                R.string.stamp_menu_text to SigningAddKind.Text,
                R.string.stamp_menu_date to SigningAddKind.Date,
                R.string.stamp_menu_check to SigningAddKind.CheckMark
            ).forEach { (label, kind) ->
                TextButton(onClick = { session.addElement(kind) }, enabled = session.canAddElement) {
                    Text(stringResource(label))
                }
            }
        }
    }

    /**
     * The surface is a phone held upright: a page as wide as the window, the action bar below
     * it, and touch margins measured against that page. A phone lying on its side with
     * auto-rotate on starts the activity in landscape, where that page is taller than the window
     * and pushes the bar, Add included, off the screen. Requesting portrait recreates the
     * activity, so the content is set only once the new configuration is in.
     */
    private fun holdPortrait() {
        composeRule.activityRule.scenario.onActivity {
            it.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        }
        composeRule.waitUntil(PortraitTimeoutMillis) {
            composeRule.activity.resources.configuration.orientation == Configuration.ORIENTATION_PORTRAIT
        }
    }

    /** What TalkBack does with a custom action: run it by its label, no touch involved. */
    private fun SemanticsNodeInteraction.runCustomAction(label: String) {
        val action = fetchSemanticsNode().config[SemanticsActions.CustomActions].first { it.label == label }
        composeRule.runOnUiThread { action.action() }
        composeRule.waitForIdle()
    }

    private fun update(next: SignDocumentUiState?) {
        if (next != null) state = next
    }

    private fun tool(id: Int) = composeRule.onNode(hasText(string(id)) and hasClickAction())

    private fun okButton() =
        composeRule.onNode(hasText(string(R.string.stamp_dialog_confirm)) and hasClickAction())

    private fun textField() = composeRule.onNode(hasSetTextAction())

    private fun element(text: String) =
        composeRule.onNode(hasContentDescription(string(R.string.stamp_menu_text), substring = true) and
            hasContentDescription(text, substring = true))

    private fun elements(text: String) =
        composeRule.onAllNodes(hasContentDescription(text, substring = true)).fetchSemanticsNodes()

    private fun signature() =
        composeRule.onNode(hasContentDescription(string(R.string.signature_overlay_state, 1, 30, 70)))

    private fun handleAction(id: Int) =
        composeRule.onNode(hasContentDescription(string(id)) and hasClickAction())

    private fun handleActions(id: Int) =
        composeRule.onAllNodes(hasContentDescription(string(id)) and hasClickAction()).fetchSemanticsNodes()

    private companion object {
        const val PageAspectRatio = 0.7071f
        const val PageTag = "page"
        const val PortraitTimeoutMillis = 5_000L
    }
}
