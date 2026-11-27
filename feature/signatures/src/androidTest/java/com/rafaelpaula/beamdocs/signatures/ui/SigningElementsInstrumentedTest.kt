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
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.core.ui.theme.ScannerAppTheme
import com.rafaelpaula.beamdocs.documents.domain.model.PageLayout
import com.rafaelpaula.beamdocs.signatures.domain.model.DateStampFormat
import com.rafaelpaula.beamdocs.signatures.domain.model.EditableRevision
import com.rafaelpaula.beamdocs.signatures.domain.model.SignaturePlacement
import com.rafaelpaula.beamdocs.signatures.domain.model.StampLimits
import com.rafaelpaula.beamdocs.signatures.domain.model.TextStampKind
import com.rafaelpaula.beamdocs.signatures.domain.model.TextStampSpec
import com.rafaelpaula.beamdocs.signatures.policy.SignatureScalePolicy
import com.rafaelpaula.beamdocs.signatures.policy.StampSizeBounds
import com.rafaelpaula.beamdocs.signing.ui.SigningAddKind
import java.time.Clock
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Fill and Sign Lite on the real signing composables: the session's add calls, the
 * keyboard field, one frame per element with the selected one's actions under the page,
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
    private var changeTaps = 0
    private val selectionAnchor = SigningSelectionAnchor()
    private var surfaceSession: SignDocumentSession? = null
    private val exits = mutableListOf<String>()

    // One unit of width per character plus padding: aspects the frames can draw.
    private val aspect: (String) -> Float = { text -> 0.5f + text.length * 0.5f }

    private fun string(id: Int, vararg args: Any): String = composeRule.activity.getString(id, *args)

    @Test
    fun addTextThroughTheToolAndTheKeyboardFieldPlacesASelectedFrame() {
        setSurface(signedState())

        placeWith(R.string.stamp_menu_text)
        composeRule.onNodeWithText(string(R.string.stamp_dialog_text_title)).assertIsDisplayed()
        textField().assertIsFocused()
        doneButton().assertIsNotEnabled()
        textField().performTextInput("Zażółć gęślą jaźń")

        // Typed text shows on the page at once, but is not in the session until Done.
        element("Zażółć gęślą jaźń").assertIsDisplayed()
        composeRule.runOnIdle {
            assertEquals(1, state.elements.size)
            assertFalse("Save before Done", state.canSave)
        }
        doneButton().assertIsEnabled().performClick()

        composeRule.onNodeWithTag(SigningTextDraftPanelTag).assertDoesNotExist()
        composeRule.runOnIdle {
            assertEquals(2, state.elements.size)
            assertTrue("Save after Done", state.canSave)
        }
        element("Zażółć gęślą jaźń").assertIsSelected()
        signature().assertIsNotSelected()
        handleAction(R.string.stamp_edit_description).assertIsDisplayed()
        handleAction(R.string.stamp_remove_description).assertIsDisplayed()
        assertTrue(handleActions(R.string.signature_change_description).isEmpty())
    }

    @Test
    fun doneStaysDisabledForWhitespace() {
        setSurface(signedState())

        placeWith(R.string.stamp_menu_text)
        textField().performTextInput("   ")

        doneButton().assertIsNotEnabled()
    }

    @Test
    fun cancelAddsNothingAndKeepsAnEditedText() {
        setSurface(withText(signedState(), "Berlin"))

        placeWith(R.string.stamp_menu_text)
        textField().performTextInput("Jan")
        cancelButton().performClick()
        composeRule.onNodeWithTag(SigningTextDraftPanelTag).assertDoesNotExist()
        assertTrue(elements("Jan").isEmpty())

        element("Berlin").performTouchInput { click(center) }
        handleAction(R.string.stamp_edit_description).performClick()
        textField().performTextReplacement("")
        doneButton().assertIsNotEnabled()
        cancelButton().performClick()

        element("Berlin").assertIsDisplayed()
        composeRule.runOnIdle { assertEquals(null, state.textDraft) }
    }

    @Test
    fun closingAnUnchangedSessionLeavesWithoutAsking() {
        setSurface(savedSignedState())

        close()

        exitQuestion().assertDoesNotExist()
        composeRule.runOnIdle { assertEquals(listOf("leave"), exits) }
    }

    @Test
    fun closingWhileTypingAsksAndKeepEditingReturnsToTheText() {
        setSurface(savedSignedState())
        placeWith(R.string.stamp_menu_text)
        textField().performTextInput("Anna")

        close()
        exitQuestion().assertIsDisplayed()
        listOf(R.string.fill_sign_save, R.string.fill_sign_exit_discard, R.string.fill_sign_exit_keep_editing)
            .forEach { id -> exitAnswer(id).assertIsDisplayed() }
        exitAnswer(R.string.fill_sign_exit_keep_editing).performClick()

        exitQuestion().assertDoesNotExist()
        composeRule.onNodeWithTag(SigningTextDraftPanelTag).assertIsDisplayed()
        composeRule.runOnIdle {
            assertEquals("Anna", state.textDraft?.text)
            assertTrue("left on Keep editing: $exits", exits.isEmpty())
        }
    }

    @Test
    fun theQuestionsSaveAppliesTheTypedTextThenSaves() {
        setSurface(savedSignedState())
        placeWith(R.string.stamp_menu_text)
        textField().performTextInput("Anna")

        close()
        exitAnswer(R.string.fill_sign_save).performClick()

        exitQuestion().assertDoesNotExist()
        composeRule.onNodeWithTag(SigningTextDraftPanelTag).assertDoesNotExist()
        element("Anna").assertIsDisplayed()
        composeRule.runOnIdle {
            assertEquals(listOf("save"), exits)
            assertEquals(2, state.elements.size)
            assertTrue("saved a state Save would refuse", state.canSave)
        }
    }

    @Test
    fun theQuestionsSaveReturnsToAFieldWithNothingTyped() {
        // The signature is new: the session has a change, and the field is still empty.
        setSurface(signedState())
        placeWith(R.string.stamp_menu_text)

        close()
        exitAnswer(R.string.fill_sign_save).performClick()

        exitQuestion().assertDoesNotExist()
        composeRule.onNodeWithTag(SigningTextDraftPanelTag).assertIsDisplayed()
        composeRule.runOnIdle {
            assertTrue("left or saved: $exits", exits.isEmpty())
            assertEquals(1, state.elements.size)
        }
    }

    @Test
    fun discardDropsTheTypedTextAndLeaves() {
        setSurface(savedSignedState())
        placeWith(R.string.stamp_menu_text)
        textField().performTextInput("Anna")

        close()
        exitAnswer(R.string.fill_sign_exit_discard).performClick()

        exitQuestion().assertDoesNotExist()
        composeRule.runOnIdle {
            assertEquals(listOf("leave"), exits)
            assertEquals(null, state.textDraft)
            assertEquals(1, state.elements.size)
        }
    }

    @Test
    fun aTapOnThePageAfterDoneAddsNoSecondElement() {
        setSurface(signedState())

        placeWith(R.string.stamp_menu_text)
        textField().performTextInput("Jan")
        doneButton().performClick()
        pageTapLayer().performTouchInput { click(percentOffset(0.6f, 0.15f)) }

        composeRule.runOnIdle {
            assertEquals(2, state.elements.size)
            assertEquals(null, state.textDraft)
        }
    }

    @Test
    fun dateOpensPrefilledWithTodayInTheAppLanguage() {
        setSurface(signedState())
        val locale = composeRule.activity.resources.configuration.locales[0]

        placeWith(R.string.stamp_menu_date)

        val today = DateStampFormat.today(locale, Clock.systemUTC(), ZoneId.systemDefault())
        textField().assert(hasText(today))
        doneButton().performClick()
        composeRule.onNode(hasContentDescription(string(R.string.stamp_menu_date), substring = true) and
            hasContentDescription(today, substring = true)).assertIsSelected()
    }

    @Test
    fun aCheckMarkLandsWhereThePageWasTappedAndTheToolIsPutAway() {
        setSurface(signedState())

        // Armed, the context row says where to tap; tapping the tool again puts it away.
        tool(R.string.stamp_menu_check).performClick()
        composeRule.onNodeWithText(string(R.string.fill_sign_hint_check)).assertIsDisplayed()
        tool(R.string.stamp_menu_check).performClick()
        pageTapLayer().performTouchInput { click(percentOffset(0.2f, 0.3f)) }
        composeRule.runOnIdle { assertEquals("a tool put away still placed", 1, state.elements.size) }

        placeWith(R.string.stamp_menu_check, x = 0.2f, y = 0.3f)
        composeRule.runOnIdle {
            val check = state.elements.last()
            val height = SignatureScalePolicy.heightPercent(check.placement.widthPercent, check.aspectRatio, state.currentPageAspectRatio)
            assertEquals(0.2f, check.placement.xPercent + check.placement.widthPercent / 2, 0.02f)
            assertEquals(0.3f, check.placement.yPercent + height / 2, 0.02f)
            assertEquals(null, state.armedTool)
        }

        // The tool is put away: another tap on the page only lets go of the selection. Away
        // from the new check mark's toolbar, which lies over the page right above it.
        pageTapLayer().performTouchInput { click(percentOffset(0.8f, 0.5f)) }
        composeRule.runOnIdle {
            assertEquals("a second tap added another element", 2, state.elements.size)
            assertEquals(null, state.selectedElementId)
        }
    }

    @Test
    fun talkBackAddsInTheMiddleOfThePage() {
        setSurface(signedState())
        tool(R.string.stamp_menu_check).performClick()

        pageTapLayer()
            .assert(hasContentDescription(string(R.string.fill_sign_hint_check)))
            .performSemanticsAction(SemanticsActions.OnClick)

        composeRule.runOnIdle {
            val check = state.elements.last()
            assertEquals(0.5f, check.placement.xPercent + check.placement.widthPercent / 2, 0.02f)
            assertEquals(null, state.armedTool)
        }
    }

    @Test
    fun theEmptyPageOffersNothingToTalkBackWithoutAnArmedTool() {
        setSurface(signedState())

        pageTapLayer().assert(!hasClickAction())
    }

    @Test
    fun editReopensWithTheTextAndReplacesIt() {
        setSurface(withText(signedState(), "Berlin"))

        handleAction(R.string.stamp_edit_description).performClick()
        composeRule.onNodeWithText(string(R.string.stamp_dialog_edit_title)).assertIsDisplayed()
        textField().assert(hasText("Berlin"))
        textField().performTextReplacement("Hamburg")
        doneButton().performClick()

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

        placeWith(R.string.stamp_menu_check)

        composeRule.runOnIdle { assertEquals(null, state.textDraft) }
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

    /**
     * A text's toolbar sits right above it with Edit, −, +, Remove and Done in that order, each
     * a full target; it is not part of the page, so the page's zoom never scales it.
     */
    @Test
    fun theSelectedElementsToolbarFloatsRightAboveItWithItsActionsInOrder() {
        setSurface(withText(signedState(), "Berlin"))

        val toolbar = composeRule.onNodeWithTag(SigningSelectionToolbarTag).fetchSemanticsNode().boundsInRoot
        val berlin = element("Berlin").fetchSemanticsNode().boundsInRoot
        val order = listOf(
            R.string.stamp_edit_description,
            R.string.stamp_shrink,
            R.string.stamp_grow,
            R.string.stamp_remove_description,
            R.string.fill_sign_done
        ).map { id ->
            val action = composeRule.onNode(
                hasContentDescription(string(id)) and hasClickAction() and hasAnyAncestor(hasTestTag(SigningSelectionToolbarTag))
            )
            action.assertIsDisplayed()
            assertTrue(
                "'${string(id)}' inside the page",
                composeRule.onAllNodes(hasContentDescription(string(id)) and hasAnyAncestor(hasTestTag(PageTag)))
                    .fetchSemanticsNodes().isEmpty()
            )
            val bounds = action.fetchSemanticsNode().boundsInRoot
            assertTrue("'${string(id)}' ${bounds.width} x ${bounds.height} px", bounds.width >= minTarget() && bounds.height >= minTarget())
            bounds.left
        }
        assertEquals("actions in order", order.sorted(), order)
        assertTrue("toolbar ends at ${toolbar.bottom}, element starts at ${berlin.top}", toolbar.bottom < berlin.center.y)
        assertTrue("toolbar ${berlin.top - toolbar.bottom} px above", berlin.top - toolbar.bottom < minTarget())
        assertEquals("centred on the element", berlin.center.x, toolbar.center.x, minTarget() / 2)
    }

    @Test
    fun doneOnTheToolbarClearsTheSelectionAndTheToolbarGoes() {
        setSurface(withText(signedState(), "Berlin"))

        handleAction(R.string.fill_sign_done).performClick()

        composeRule.runOnIdle { assertEquals(null, state.selectedElementId) }
        element("Berlin").assertIsNotSelected()
        composeRule.onNodeWithTag(SigningSelectionToolbarTag).assertDoesNotExist()
        composeRule.runOnIdle { assertTrue("nothing saved", exits.isEmpty()) }
    }

    @Test
    fun armingAToolPutsTheSelectedElementsToolbarAway() {
        setSurface(withText(signedState(), "Berlin"))
        composeRule.onNodeWithTag(SigningSelectionToolbarTag).assertIsDisplayed()

        tool(R.string.stamp_menu_date).performClick()

        composeRule.onNodeWithTag(SigningSelectionToolbarTag).assertDoesNotExist()
        element("Berlin").assertIsNotSelected()
    }

    @Test
    fun theToolbarIsNotThereWhileATextIsTyped() {
        setSurface(withText(signedState(), "Berlin"))

        handleAction(R.string.stamp_edit_description).performClick()

        textField().assertIsDisplayed()
        composeRule.onNodeWithTag(SigningSelectionToolbarTag).assertDoesNotExist()
    }

    @Test
    fun theSignatureCanBeResizedAndRemovedFromItsToolbar() {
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

    /**
     * Pressing − until it turns off ends at the readability floor of the page as measured, and
     * there − is off in the toolbar and gone from the element's TalkBack actions, so neither
     * offers a press that does nothing; one + brings both back.
     */
    @Test
    fun atTheReadabilityFloorShrinkIsOffInTheToolbarAndForTalkBack() {
        setSurface(withText(signedState(), "Berlin"))

        var presses = 0
        while (SemanticsProperties.Disabled !in handleAction(R.string.stamp_shrink).fetchSemanticsNode().config) {
            handleAction(R.string.stamp_shrink).performClick()
            presses++
            assertTrue("− never turned off", presses <= 30)
        }
        composeRule.runOnIdle {
            val berlin = state.elements.last()
            val height = SignatureScalePolicy.heightPercent(
                berlin.placement.widthPercent,
                berlin.aspectRatio,
                state.currentPageAspectRatio
            )
            assertEquals(StampSizeBounds.Text.minHeightPercent, height, 0.0001f)
        }

        handleAction(R.string.stamp_shrink).assertIsNotEnabled()
        handleAction(R.string.stamp_grow).assertIsEnabled()
        assertEquals(listOf(R.string.stamp_grow), resizeActions(element("Berlin")))

        handleAction(R.string.stamp_grow).performClick()

        handleAction(R.string.stamp_shrink).assertIsEnabled()
        assertEquals(listOf(R.string.stamp_grow, R.string.stamp_shrink), resizeActions(element("Berlin")))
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

    // The signature already saved and reopened the way the ViewModel loads a revision: committed
    // elements count as placed by hand, so measuring the page re-sizes nothing, and the session
    // has no changes.
    private fun savedSignedState(): SignDocumentUiState {
        val signed = signedState()
        val loaded = signed.withRevision(EditableRevision(1L, signed.revisionElements(), null, PageLayout.identity(20)), signed.signaturePreview)
        return loaded.copy(opened = EditableRevision(1L, loaded.revisionElements(), null, PageLayout.identity(20)))
    }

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
                onArm = { kind -> update(SigningElementsReducer.arm(state, kind)) },
                onClearSelection = { update(SigningElementsReducer.select(state, null)) },
                onAddCheckMark = { point ->
                    update(SigningElementsReducer.addText(state, TextStampSpec.CHECK_MARK, TextStampKind.Check, aspect, point))
                },
                textDraft = SigningTextDraftActions(
                    onOpen = { request -> update(SigningTextDraftReducer.open(state, request) { today() }) },
                    onTextChange = { text -> update(SigningTextDraftReducer.type(state, text)) },
                    onMove = { point -> update(SigningTextDraftReducer.moveTo(state, point)) },
                    onApply = { update(SigningTextDraftReducer.apply(state, aspect)) },
                    onCancel = { update(SigningTextDraftReducer.cancel(state)) }
                ),
                textPreview = { null }
            ),
            onPageAspectRatio = { ratio -> update(SigningElementsReducer.pageAspectRatio(state, ratio)) },
            pageChanged = {},
            onSave = {},
            exit = SigningExitActions(
                onClose = { runExit(SigningExitReducer.close(state, aspect)) },
                onSave = { runExit(SigningExitReducer.save(state, aspect)) },
                onDiscard = { runExit(SigningExitReducer.discard(state)) },
                onKeepEditing = { runExit(SigningExitReducer.keepEditing(state)) }
            ),
            onCancel = {},
            onSetPromoteOnSave = {},
            selectionAnchor = selectionAnchor,
            shown = SigningTextDraftReducer.shown(state, aspect)
        )
        surfaceSession = session
        SigningExitDialog(session)
        Column(modifier = Modifier.fillMaxSize()) {
            Box(modifier = Modifier.fillMaxWidth().aspectRatio(PageAspectRatio)) {
                Box(modifier = Modifier.fillMaxSize().testTag(PageTag)) {
                    SigningPageOverlay(signing = session, pageIndex = 0, scale = 1f)
                }
                // Over the page and outside it in the tree, as Detail lays it over its preview.
                SigningSelectionToolbar(
                    session = session,
                    onChangeSignature = { changeTaps++ },
                    modifier = Modifier.matchParentSize()
                )
            }
            SigningContextRow(session = session)
            // Detail hides its tools while a text is typed; so does the stand-in.
            if (!session.isEditingText) SessionTools(session)
        }
    }

    private fun today(): String = DateStampFormat.today(
        composeRule.activity.resources.configuration.locales[0],
        Clock.systemUTC(),
        ZoneId.systemDefault()
    )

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
                TextButton(
                    onClick = { session.armTool(kind) },
                    enabled = session.canAddElement || session.armedTool == kind
                ) {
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

    /** What the ViewModel does with an exit step; the save and the navigation are only recorded. */
    private fun runExit(step: SigningExitStep) {
        when (step) {
            SigningExitStep.AbortSave -> exits += "abort save"
            is SigningExitStep.Stay -> state = step.state
            is SigningExitStep.Save -> {
                state = step.state
                exits += "save"
            }
            is SigningExitStep.Leave -> {
                state = step.state
                exits += "leave"
            }
        }
    }

    /** Back or the top row's close, as Detail calls it. */
    private fun close() {
        composeRule.runOnUiThread { checkNotNull(surfaceSession).close() }
        composeRule.waitForIdle()
    }

    private fun exitQuestion() = composeRule.onNodeWithText(string(R.string.fill_sign_exit_title))

    private fun exitAnswer(id: Int) = composeRule.onNode(hasText(string(id)) and hasClickAction())

    private fun tool(id: Int) = composeRule.onNode(hasText(string(id)) and hasClickAction())

    private fun pageTapLayer() = composeRule.onNodeWithTag(SigningPageTapLayerTag)

    /** Arms the tool and taps the page where nothing is: above and left of the signature. */
    private fun placeWith(toolLabel: Int, x: Float = 0.15f, y: Float = 0.2f) {
        tool(toolLabel).performClick()
        pageTapLayer().performTouchInput { click(percentOffset(x, y)) }
        composeRule.waitForIdle()
    }

    private fun doneButton() =
        composeRule.onNode(hasText(string(R.string.fill_sign_done)) and hasClickAction())

    private fun cancelButton() =
        composeRule.onNode(hasText(string(R.string.cancel)) and hasClickAction())

    private fun textField() = composeRule.onNode(hasSetTextAction())

    private fun element(text: String) =
        composeRule.onNode(hasContentDescription(string(R.string.stamp_menu_text), substring = true) and
            hasContentDescription(text, substring = true))

    private fun elements(text: String) =
        composeRule.onAllNodes(hasContentDescription(text, substring = true)).fetchSemanticsNodes()

    private fun signature() =
        composeRule.onNode(hasContentDescription(string(R.string.signature_overlay_state, 1, 30, 70)))

    private fun resizeActions(node: SemanticsNodeInteraction): List<Int> {
        val labels = node.fetchSemanticsNode().config[SemanticsActions.CustomActions].map { it.label }
        return listOf(R.string.stamp_grow, R.string.stamp_shrink).filter { string(it) in labels }
    }

    private fun minTarget(): Float = BeamUi.minTouchTarget.value * composeRule.density.density - 1f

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
