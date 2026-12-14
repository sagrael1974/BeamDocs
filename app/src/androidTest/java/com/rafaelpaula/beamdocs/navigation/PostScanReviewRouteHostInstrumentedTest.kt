package com.rafaelpaula.beamdocs.navigation

import androidx.activity.ComponentActivity
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsNotFocused
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.test.espresso.Espresso
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.rafaelpaula.beamdocs.core.preferences.ThemeMode
import com.rafaelpaula.beamdocs.core.ui.R as CoreUiR
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.core.ui.theme.ScannerAppTheme
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentDetailAction
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentDetailEvent
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentDetailUiModel
import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * `postscan-b-screen` P2-AC6 (+ F14) and P2-AC9: the public `PostScanReviewRoute` in `PostScanTheme`
 * (as `PostScanDestinations.kt` hosts it) with a recording controller and synthetic pages.
 *
 * AC6: cancelling is not deciding. Dismissing Discard (toolbar Back, the button), the folder picker
 * (Back, drag), Create Folder (Cancel) and the Smart sheet after an edit inside it (Close, drag)
 * keeps the route, the edited name, the chosen folder and the suggestion, with zero discard, create,
 * apply or ignore calls; the Smart sheet hands focus back to the Smart card. Reject is a decision,
 * not a cancellation, and is not exercised here.
 *
 * AC9: the page is PostScan's Redesign B `background`; a save that fails (`ShowError`) keeps the
 * route, name and folder, cancels the exit once, leaves Save usable and shows its snackbar above the
 * Save bar.
 *
 * `postscan-name-clear` T1, T3 and T4: Clear empties the review's draft name through the existing edit
 * path and saves nothing; in the Smart sheet it empties only the sheet's input, and every way of
 * leaving the sheet without Apply keeps the review's draft. Runs on `BeamDocs_D2` (a real input
 * method), so the keyboard itself is observed.
 */
@RunWith(AndroidJUnit4::class)
class PostScanReviewRouteHostInstrumentedTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val counts = ReviewHostCounts()
    private lateinit var controller: RecordingReviewController

    @Test
    fun cancellingDiscardKeepsTheRouteAndTheDraft() {
        show()
        editNameAndPickDom()
        listOf<Pair<String, () -> Unit>>(
            "toolbar Back" to { composeRule.onNodeWithContentDescription(string(CoreUiR.string.cd_back_button)).performClick() },
            "Discard" to { composeRule.onNodeWithTag(PostScanTags.DiscardAction).performClick() }
        ).forEach { (what, open) ->
            open()
            composeRule.onAllNodesWithText(string(CoreUiR.string.post_scan_discard_title)).assertCountEquals(1)
            composeRule.onNodeWithText(string(CoreUiR.string.cancel)).performClick()
            composeRule.waitForIdle()
            composeRule.onAllNodesWithText(string(CoreUiR.string.post_scan_discard_title)).assertCountEquals(0)
            assertDraftKept("after cancelling Discard from $what")
        }
    }

    @Test
    fun dismissingThePickerAndCancellingCreateFolderKeepTheDraft() {
        show()
        editNameAndPickDom()
        listOf<Pair<String, () -> Unit>>(
            "Back" to { Espresso.pressBack() },
            "drag" to { dragDown(composeRule.onNodeWithText(string(CoreUiR.string.review_folder_picker_title))) }
        ).forEach { (what, dismiss) ->
            openPicker()
            dismiss()
            composeRule.waitForIdle()
            composeRule.onAllNodesWithText(string(CoreUiR.string.review_folder_picker_title)).assertCountEquals(0)
            assertDraftKept("after dismissing the picker by $what")
        }
        openPicker()
        composeRule.onNodeWithText(string(CoreUiR.string.new_folder_option)).performClick()
        composeRule.onAllNodesWithText(string(CoreUiR.string.new_folder_title)).assertCountEquals(1)
        composeRule.onNodeWithText(string(CoreUiR.string.cancel)).performClick()
        composeRule.waitForIdle()
        composeRule.onAllNodesWithText(string(CoreUiR.string.new_folder_title)).assertCountEquals(0)
        assertDraftKept("after cancelling Create Folder")
    }

    @Test
    fun closingTheSmartSheetAfterAnEditChangesNothing() {
        show(syntheticReviewDocument().copy(suggestedName = SUGGESTED, isStandaloneTitleSuggestion = true, analysisConfidence = 0.95f))
        composeRule.onAllNodes(hasTestTag(PostScanTags.SmartCard), useUnmergedTree = true).assertCountEquals(1)
        val before = controller.actions.toList()
        // Close and the card are driven through their click actions, as TalkBack or a keyboard does:
        // outside touch mode the card can take focus back (a clickable is not focusable in touch
        // mode, so after the drag only the sheet's state is asserted).
        InstrumentationRegistry.getInstrumentation().setInTouchMode(false)
        listOf<Pair<String, () -> Unit>>(
            "Close" to {
                composeRule.onNodeWithText(string(CoreUiR.string.smart_sheet_close)).performSemanticsAction(SemanticsActions.OnClick)
            },
            "drag" to { dragDown(composeRule.onNodeWithText(string(CoreUiR.string.smart_apply))) }
        ).forEach { (what, close) ->
            composeRule.onNodeWithTag(PostScanTags.SmartCard).performSemanticsAction(SemanticsActions.OnClick)
            composeRule.onAllNodesWithText(string(CoreUiR.string.smart_apply)).assertCountEquals(1)
            composeRule.onNode(hasTestTag(PostScanTags.NameField) and hasText(SUGGESTED)).performTextReplacement("Edited in the sheet")
            close()
            composeRule.waitForIdle()
            composeRule.onAllNodesWithText(string(CoreUiR.string.smart_apply)).assertCountEquals(0)
            assertEquals("$what: name", SyntheticReviewName, nameValue())
            assertTrue("$what: no folder", folderText().contains(string(CoreUiR.string.no_folder)))
            assertEquals("$what: no apply, ignore or other call", before, controller.actions)
            composeRule.onAllNodes(hasTestTag(PostScanTags.SmartCard), useUnmergedTree = true).assertCountEquals(1)
            if (what == "Close") composeRule.onNodeWithTag(PostScanTags.SmartCard).assertIsFocused()
            assertEquals("$what: still on the review", 0, counts.navigateBack + counts.navigateToDocuments)
        }
    }

    @Test
    fun theReviewIsBAndASaveErrorKeepsItUsableWithTheSnackbarAboveTheBar() {
        show()
        val pixels = composeRule.onRoot().captureToImage().toPixelMap()
        val corner = pixels[pixels.width - 3, pixels.height / 3]
        assertColorNear("PostScan B background", Color(0xFFF2F5FC), corner)

        editNameAndPickDom()
        composeRule.onNodeWithTag(PostScanTags.SaveAction).performClick()
        composeRule.waitForIdle()
        assertEquals("one save", 1, saves().size)
        assertEquals("saved name", EDITED, saves().single().name)
        assertEquals("saved folder", DOM_ID, saves().single().folderId)
        assertEquals("exit started", 1, counts.exitStarted)

        composeRule.runOnIdle { controller.emitted.tryEmit(DocumentDetailEvent.ShowError(CoreUiR.string.error_save_changes_failed)) }
        val message = string(CoreUiR.string.error_save_changes_failed)
        composeRule.waitUntil(WAIT_MILLIS) { composeRule.onAllNodesWithText(message).fetchSemanticsNodes().isNotEmpty() }
        assertEquals("exit cancelled once", 1, counts.exitCancelled)
        assertDraftKept("after a save error")
        val snackbar = composeRule.onNodeWithText(message).fetchSemanticsNode().boundsInRoot
        val bar = composeRule.onNodeWithTag(PostScanTags.SaveBar, useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        assertTrue("snackbar $snackbar above the bar $bar", snackbar.bottom <= bar.top + 1f)

        composeRule.onNodeWithTag(PostScanTags.SaveAction).assertIsEnabled().performClick()
        composeRule.waitForIdle()
        assertEquals("Save works again", 2, saves().size)
    }

    /** T1 + T4: Clear on the review, from an unfocused populated field. */
    @Test
    fun clearEmptiesTheDraftNameFocusesTheFieldAndOnlyAnExplicitSaveSends() {
        show()
        val field = composeRule.onNodeWithTag(PostScanTags.NameField)
        field.assertIsNotFocused()
        // T4: Clear is its own Button node with its own label; the field keeps its label.
        val clear = composeRule.onNode(clearMatcher())
        clear.assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button))
        val fieldLabels = field.fetchSemanticsNode().config.getOrNull(SemanticsProperties.ContentDescription).orEmpty()
        assertEquals("the field's own label", listOf(string(CoreUiR.string.post_scan_name_label)), fieldLabels)

        clear.performClick()
        composeRule.waitForIdle()
        assertEquals("cleared", "", nameValue())
        composeRule.onNodeWithText(string(CoreUiR.string.rename_empty_error), useUnmergedTree = true).assertExists()
        composeRule.onNodeWithTag(PostScanTags.SaveAction).assertIsNotEnabled()
        assertEquals("Clear saves nothing", 0, saves().size)
        field.assertIsFocused()
        awaitKeyboard(true, "after Clear from an unfocused field")
        composeRule.onAllNodes(clearMatcher()).assertCountEquals(0)

        field.performTextReplacement(EDITED)
        assertEquals("the replacement", EDITED, nameValue())
        composeRule.onAllNodesWithText(string(CoreUiR.string.rename_empty_error), useUnmergedTree = true).assertCountEquals(0)
        composeRule.onNodeWithTag(PostScanTags.SaveAction).assertIsEnabled()
        composeRule.onAllNodes(clearMatcher()).assertCountEquals(1)

        field.performImeAction()
        field.assertIsNotFocused()
        awaitKeyboard(false, "after Done")
        assertEquals("Done saves nothing", 0, saves().size)

        composeRule.onNodeWithTag(PostScanTags.SaveAction).performClick()
        composeRule.waitForIdle()
        assertEquals("one explicit save of the replacement", listOf(EDITED), saves().map { it.name })
    }

    /** T1: from a focused field whose keyboard was put away, Clear brings the keyboard back. */
    @Test
    fun clearOpensTheKeyboardFromAFocusedFieldWithTheKeyboardHidden() {
        show()
        val field = composeRule.onNodeWithTag(PostScanTags.NameField)
        field.performClick()
        field.assertIsFocused()
        awaitKeyboard(true, "after tapping the field")
        Espresso.closeSoftKeyboard()
        awaitKeyboard(false, "after hiding the keyboard")
        field.assertIsFocused()

        composeRule.onNode(clearMatcher()).performClick()
        composeRule.waitForIdle()
        assertEquals("cleared", "", nameValue())
        field.assertIsFocused()
        awaitKeyboard(true, "after Clear from a focused field")
        assertEquals("Clear saves nothing", 0, saves().size)
    }

    /**
     * The card stays the field's touch target: with the name empty and Clear gone, a finger on the
     * slot's place (and on the card's start padding) focuses the field.
     */
    @Test
    fun aTapWhereClearWasFocusesTheEmptyField() {
        show()
        val field = composeRule.onNodeWithTag(PostScanTags.NameField)
        composeRule.onNode(clearMatcher()).performClick()
        field.performImeAction()
        field.assertIsNotFocused()
        composeRule.onAllNodes(clearMatcher()).assertCountEquals(0)
        val card = composeRule.onNodeWithTag(PostScanTags.NameCard, useUnmergedTree = true)
        val slot = with(composeRule.density) { (BeamUi.space4 + BeamUi.minTouchTarget / 2).toPx() }
        card.performTouchInput { click(Offset(width - slot, height / 2f)) }
        composeRule.waitForIdle()
        field.assertIsFocused()
        field.performImeAction()
        field.assertIsNotFocused()
        val start = with(composeRule.density) { (BeamUi.space16 / 2).toPx() }
        card.performTouchInput { click(Offset(start, height / 2f)) }
        composeRule.waitForIdle()
        field.assertIsFocused()
        assertEquals("nothing saved", 0, saves().size)
    }

    /** T4: the accessibility action clears the field like a tap. */
    @Test
    fun clearsClickActionClearsTheField() {
        show()
        composeRule.onNode(clearMatcher()).performSemanticsAction(SemanticsActions.OnClick)
        composeRule.waitForIdle()
        assertEquals("cleared", "", nameValue())
        assertEquals("nothing saved", 0, saves().size)
    }

    /**
     * T3: Clear in the Smart sheet, then Close, a drag and Back (in steps) leave without Apply: the
     * review's draft and folder stay, no decision is recorded, and reopening seeds the suggestion again.
     * The document also proposes a folder, so an accidental Apply would show in the folder card.
     */
    @Test
    fun leavingTheSmartSheetAfterClearKeepsTheReviewDraft() {
        show(
            syntheticReviewDocument().copy(
                suggestedName = SUGGESTED, isStandaloneTitleSuggestion = true, analysisConfidence = 0.95f,
                preferredFolderName = "Rachunki", suggestedFolderId = RACHUNKI_ID
            )
        )
        val folderBefore = folderText()
        assertFalse("the proposed folder is still pending: '$folderBefore'", folderBefore.contains("Rachunki"))
        val before = controller.actions.toList()
        InstrumentationRegistry.getInstrumentation().setInTouchMode(false)
        listOf<Pair<String, () -> Unit>>(
            "Close" to {
                composeRule.onNodeWithText(string(CoreUiR.string.smart_sheet_close)).performSemanticsAction(SemanticsActions.OnClick)
            },
            "drag" to { dragDown(composeRule.onNodeWithText(string(CoreUiR.string.smart_apply))) },
            "Back" to {
                // The first Back only puts the keyboard away; the sheet stays open.
                Espresso.pressBack()
                awaitKeyboard(false, "after the first Back")
                composeRule.onAllNodesWithText(string(CoreUiR.string.smart_apply)).assertCountEquals(1)
                Espresso.pressBack()
            }
        ).forEach { (what, leave) ->
            openSmartSheet()
            composeRule.onAllNodes(hasTestTag(PostScanTags.NameField) and hasText(SUGGESTED)).assertCountEquals(1)
            composeRule.onNode(clearMatcher() and hasAnyAncestor(hasAnyDescendant(hasText(string(CoreUiR.string.smart_apply)))))
                .performClick()
            composeRule.waitForIdle()
            composeRule.onAllNodes(hasTestTag(PostScanTags.NameField) and hasText(SUGGESTED)).assertCountEquals(0)
            if (what == "Back") awaitKeyboard(true, "after Clear in the sheet")
            leave()
            composeRule.waitForIdle()
            composeRule.onAllNodesWithText(string(CoreUiR.string.smart_apply)).assertCountEquals(0)
            assertEquals("$what: review name", SyntheticReviewName, nameValue())
            assertEquals("$what: review folder", folderBefore, folderText())
            assertEquals("$what: no apply, reject or other call", before, controller.actions)
            assertEquals("$what: still on the review", 0, counts.navigateBack + counts.navigateToDocuments)
            if (what == "Close") composeRule.onNodeWithTag(PostScanTags.SmartCard).assertIsFocused()
        }
        openSmartSheet()
        composeRule.onAllNodes(hasTestTag(PostScanTags.NameField) and hasText(SUGGESTED)).assertCountEquals(1)
    }

    private fun openSmartSheet() {
        composeRule.onNodeWithTag(PostScanTags.SmartCard).performSemanticsAction(SemanticsActions.OnClick)
        composeRule.waitForIdle()
        composeRule.onAllNodesWithText(string(CoreUiR.string.smart_apply)).assertCountEquals(1)
    }

    private fun clearMatcher(): SemanticsMatcher =
        hasContentDescription(string(CoreUiR.string.post_scan_name_clear)) and hasClickAction()

    /** Waits for the input method to show or hide, read from the window's insets. */
    private fun awaitKeyboard(visible: Boolean, what: String) {
        val decor = composeRule.activity.window.decorView
        runCatching {
            composeRule.waitUntil(WAIT_MILLIS) {
                ViewCompat.getRootWindowInsets(decor)?.isVisible(WindowInsetsCompat.Type.ime()) == visible
            }
        }.onFailure { throw AssertionError("$what: keyboard visible should be $visible", it) }
    }

    private fun show(document: DocumentDetailUiModel = syntheticReviewDocument()) {
        controller = RecordingReviewController(document)
        val previewViewModel = syntheticPreviewViewModel()
        composeRule.setContent {
            ScannerAppTheme(themeMode = ThemeMode.LIGHT) {
                HostedPostScanReview(controller, previewViewModel, counts)
            }
        }
        val thumbnail = string(CoreUiR.string.cd_document_thumbnail)
        composeRule.waitUntil(WAIT_MILLIS) {
            composeRule.onAllNodes(hasContentDescription(thumbnail), useUnmergedTree = true)
                .fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.waitForIdle()
    }

    private fun editNameAndPickDom() {
        composeRule.onNodeWithTag(PostScanTags.NameField).performTextReplacement(EDITED)
        openPicker()
        composeRule.onNodeWithText("Dom").performClick()
        composeRule.waitForIdle()
        assertDraftKept("after editing and picking")
    }

    private fun openPicker() {
        composeRule.onNodeWithTag(PostScanTags.FolderCard).performClick()
        composeRule.waitForIdle()
        composeRule.onAllNodesWithText(string(CoreUiR.string.review_folder_picker_title)).assertCountEquals(1)
    }

    /** A fast drag from [node] down past the bottom of the screen, as a finger dismisses a sheet. */
    private fun dragDown(node: SemanticsNodeInteraction) {
        node.performTouchInput { swipe(start = center, end = Offset(center.x, center.y + 2_000f), durationMillis = 150) }
    }

    private fun assertDraftKept(what: String) {
        assertEquals("$what: name", EDITED, nameValue())
        assertTrue("$what: folder Dom in '${folderText()}'", folderText().contains("Dom"))
        val decisions = controller.actions.filter {
            it is DocumentDetailAction.DiscardPostScanReview || it is DocumentDetailAction.CreateFolder ||
                it is DocumentDetailAction.IgnoreSmartSuggestion
        }
        assertEquals("$what: no discard, create or ignore", emptyList<DocumentDetailAction>(), decisions)
        assertEquals("$what: still on the review", 0, counts.navigateBack + counts.navigateToDocuments)
    }

    private fun saves() = controller.actions.filterIsInstance<DocumentDetailAction.SavePostScanReview>()

    private fun nameValue(): String =
        composeRule.onNodeWithTag(PostScanTags.NameField).fetchSemanticsNode().config
            .getOrNull(SemanticsProperties.EditableText)?.text.orEmpty()

    private fun folderText(): String {
        val config = composeRule.onNodeWithTag(PostScanTags.FolderCard).fetchSemanticsNode().config
        val texts = config.getOrNull(SemanticsProperties.Text).orEmpty().map { it.text }
        val descriptions = config.getOrNull(SemanticsProperties.ContentDescription).orEmpty()
        return (texts + descriptions).joinToString(" ")
    }

    private fun string(id: Int): String = composeRule.activity.getString(id)

    private fun assertColorNear(what: String, expected: Color, actual: Color) {
        val channels = listOf(expected.red to actual.red, expected.green to actual.green, expected.blue to actual.blue)
        assertTrue("$what: expected $expected, was $actual", channels.all { (e, a) -> abs(e - a) <= 1.5f / 255f })
    }

    private companion object {
        const val EDITED = "Umowa najmu – edycja"
        const val SUGGESTED = "Umowa najmu"
        const val DOM_ID = 3L
        const val RACHUNKI_ID = 4L
        const val WAIT_MILLIS = 5_000L
    }
}
