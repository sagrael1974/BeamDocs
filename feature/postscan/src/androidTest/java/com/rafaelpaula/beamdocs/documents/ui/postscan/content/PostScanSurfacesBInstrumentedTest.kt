package com.rafaelpaula.beamdocs.documents.ui.postscan.content

import android.graphics.Bitmap
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsNotFocused
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.text.TextLayoutResult
import com.rafaelpaula.beamdocs.core.preferences.ThemeMode
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.theme.BeamColors
import com.rafaelpaula.beamdocs.core.ui.theme.BeamMotion
import com.rafaelpaula.beamdocs.core.ui.theme.BeamPalette
import com.rafaelpaula.beamdocs.core.ui.theme.BeamScreen
import com.rafaelpaula.beamdocs.core.ui.theme.BeamScreenTheme
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.core.ui.theme.ScannerAppTheme
import com.rafaelpaula.beamdocs.documents.domain.model.PendingScanSessionSourceType
import com.rafaelpaula.beamdocs.documents.domain.model.PendingScanSessionStatus
import com.rafaelpaula.beamdocs.documents.domain.model.SOURCE_TYPE_SCAN
import com.rafaelpaula.beamdocs.documents.domain.ocr.OcrStatus
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentDetailUiModel
import com.rafaelpaula.beamdocs.documents.ui.postscan.PostScanReviewSessionMode
import com.rafaelpaula.beamdocs.documents.ui.postscan.PostScanReviewSessionScreen
import com.rafaelpaula.beamdocs.documents.ui.postscan.PostScanReviewSessionSummary
import com.rafaelpaula.beamdocs.documents.ui.postscan.PostScanReviewSessionUiState
import com.rafaelpaula.beamdocs.documents.ui.postscan.components.FolderPickerSheet
import com.rafaelpaula.beamdocs.documents.ui.postscan.components.PostScanDocumentInfo
import com.rafaelpaula.beamdocs.documents.ui.postscan.components.PostScanReviewTestTags
import com.rafaelpaula.beamdocs.documents.ui.postscan.components.PostScanSmartReviewCard
import com.rafaelpaula.beamdocs.documents.ui.postscan.components.PostScanSmartSheetActions
import com.rafaelpaula.beamdocs.documents.ui.postscan.components.PostScanSheetDecision
import com.rafaelpaula.beamdocs.documents.ui.postscan.components.PostScanSmartSheetFolderResult
import com.rafaelpaula.beamdocs.documents.ui.postscan.components.PostScanSmartSheetInput
import com.rafaelpaula.beamdocs.documents.ui.postscan.components.PostScanSmartStripRole
import com.rafaelpaula.beamdocs.documents.ui.postscan.postScanHandoffViewerState
import com.rafaelpaula.beamdocs.documents.ui.postscan.sheets.DiscardScanDialog
import com.rafaelpaula.beamdocs.documents.ui.postscan.sheets.PostScanSmartSuggestionSheet
import com.rafaelpaula.beamdocs.documents.ui.contract.CreateFolderDialog
import com.rafaelpaula.beamdocs.folders.domain.model.FolderItem
import com.rafaelpaula.beamdocs.pdf.ui.viewer.PdfViewerPageSlot
import com.rafaelpaula.beamdocs.pdf.ui.viewer.PdfWorkspaceCallbacks
import androidx.compose.material3.SnackbarHostState
import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/**
 * P2-AC3 (the review's hosted surfaces in B, light and dark) and P2-AC7 (the one name field on
 * the review and in the Smart sheet). Synthetic data only.
 */
class PostScanSurfacesBInstrumentedTest {

    @get:Rule val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val mode = mutableStateOf(ThemeMode.LIGHT)
    private lateinit var palette: BeamPalette

    @Test
    fun sheetsAndDialogsShareOneSurfaceAndTheirTextsReadBRoles() {
        val surface = mutableStateOf(Surface.Picker)
        host {
            when (surface.value) {
                Surface.Picker -> FolderPickerSheet(
                    folders = listOf(FolderItem(3L, "Dom", 0L)), selectedFolderId = 3L, canCreateFolder = true,
                    onPick = {}, onCreateFolderClick = {}, onDismiss = {}
                )
                Surface.Smart -> PostScanSmartSuggestionSheet(
                    input = smartInput(isAnalyzing = false),
                    folders = listOf(FolderItem(3L, "Dom", 0L)),
                    actions = PostScanSmartSheetActions(onConfirm = { _, _, _ -> }, onReject = {}, onDismiss = {})
                )
                Surface.CreateFolder -> CreateFolderDialog(onDismiss = {}, onConfirm = {})
                Surface.Discard -> DiscardScanDialog(sourceType = SOURCE_TYPE_SCAN, onDismiss = {}, onConfirm = {})
                Surface.Recovery -> PostScanReviewSessionScreen(
                    uiState = failedSession(),
                    snackbarHostState = remember { SnackbarHostState() },
                    previewCallbacks = PdfWorkspaceCallbacks(onVisiblePageChanged = { _, _ -> }),
                    onBack = {}, onRetryFinalize = {}, onDiscard = {}
                )
            }
        }
        listOf(ThemeMode.LIGHT, ThemeMode.DARK).forEach { themeMode ->
            mode.value = themeMode
            surface.value = Surface.Picker
            composeRule.waitForIdle()
            assertColor("$themeMode picker", sheetSurface(), backgroundOf(text(R.string.review_folder_picker_title)))
            assertColor("$themeMode picker new folder", palette.text, colorOf(text(R.string.new_folder_option)))
            assertColor("$themeMode picker selected folder", palette.onPrimaryCont, colorOf(composeRule.onNodeWithText("Dom", useUnmergedTree = true)))

            surface.value = Surface.Smart
            composeRule.waitForIdle()
            val close = text(R.string.smart_sheet_close).performScrollTo()
            assertColor("$themeMode Smart sheet", sheetSurface(), backgroundOf(close))
            assertColor("$themeMode Smart Close", palette.textSub, colorOf(text(R.string.smart_sheet_close)))
            assertColor("$themeMode Smart Reject", palette.primaryLabel, colorOf(text(R.string.smart_reject_suggestion)))

            surface.value = Surface.CreateFolder
            composeRule.waitForIdle()
            assertColor("$themeMode create-folder dialog", sheetSurface(), backgroundOf(text(R.string.new_folder_title)))

            surface.value = Surface.Discard
            composeRule.waitForIdle()
            assertColor("$themeMode discard dialog", sheetSurface(), backgroundOf(text(R.string.post_scan_discard_title)))

            surface.value = Surface.Recovery
            composeRule.waitForIdle()
            assertColor("$themeMode recovery Discard", palette.primaryLabel, colorOf(text(R.string.post_scan_action_discard)))
        }
    }

    @Test
    fun theReviewFieldShowsTheBlankErrorDisablesSaveAndDoneOnlyClosesTheKeyboard() {
        val name = mutableStateOf(NAME)
        var saves = 0
        host {
            PostScanReviewFormColumn(
                state = formState(name.value),
                actions = PostScanReviewFormActions(
                    onOpenSmartSheet = {}, onNameChange = { name.value = it }, onFolderClick = {},
                    onSave = { saves += 1 }, onDiscard = {}, onActionsHeightChanged = {}
                ),
                smartStripFocusRequester = remember { FocusRequester() }
            )
        }
        val field = composeRule.onNodeWithTag(PostScanReviewTestTags.NameField)
        field.performTextClearance()
        composeRule.onNodeWithText(string(R.string.rename_empty_error), useUnmergedTree = true).assertExists()
        composeRule.onNodeWithTag(PostScanReviewTestTags.SaveAction).assertIsNotEnabled()

        // D1 (an ATD image) has no input method, so the keyboard itself cannot be observed: Done
        // clearing the field's focus is what closes it in production.
        field.performClick()
        field.assertIsFocused()
        field.performImeAction()
        field.assertIsNotFocused()
        assertEquals("Done does not save", 0, saves)
    }

    @Test
    fun theSheetFieldDoneDoesNotApply() {
        val confirmed = mutableListOf<String>()
        host {
            PostScanSmartSuggestionSheet(
                input = smartInput(isAnalyzing = false),
                folders = listOf(FolderItem(3L, "Dom", 0L)),
                actions = PostScanSmartSheetActions(
                    onConfirm = { savedName, _, _ -> confirmed += savedName }, onReject = {}, onDismiss = {}
                )
            )
        }
        val field = composeRule.onNodeWithTag(PostScanReviewTestTags.NameField)
        field.performClick()
        field.assertIsFocused()
        field.performImeAction()
        field.assertIsNotFocused()
        assertEquals("Done does not apply", emptyList<String>(), confirmed)
    }

    /**
     * P2-AC7 "blank input keeps the current name on apply" and records no name decision
     * (`PostScanSmartSheetInput.nameResult`, Rafael 12.12.2026).
     */
    @Test
    fun aBlankSheetInputKeepsTheCurrentNameOnApply() {
        val confirmed = mutableListOf<Pair<String, PostScanSheetDecision>>()
        host {
            PostScanSmartSuggestionSheet(
                input = smartInput(isAnalyzing = false),
                folders = listOf(FolderItem(3L, "Dom", 0L)),
                actions = PostScanSmartSheetActions(
                    onConfirm = { savedName, decision, _ -> confirmed += savedName to decision },
                    onReject = {},
                    onDismiss = {}
                )
            )
        }
        composeRule.onNodeWithTag(PostScanReviewTestTags.NameField).performTextClearance()
        text(R.string.smart_apply).performScrollTo().performClick()
        composeRule.runOnIdle {
            assertEquals(
                "a blank input keeps the current name",
                listOf(NAME to PostScanSheetDecision.None),
                confirmed
            )
        }
    }

    @Test
    fun whileAnalysingTheSheetFieldCannotBeEdited() {
        host {
            PostScanSmartSuggestionSheet(
                input = smartInput(isAnalyzing = true),
                folders = emptyList(),
                actions = PostScanSmartSheetActions(onConfirm = { _, _, _ -> }, onReject = {}, onDismiss = {})
            )
        }
        composeRule.onNodeWithTag(PostScanReviewTestTags.NameField).assertIsNotEnabled()
    }

    /**
     * `postscan-name-clear` T2: Clear in the sheet empties only the sheet's input, shows no error, and
     * Apply then keeps the review's current name with no name decision while the folder proposal is
     * confirmed as before.
     */
    @Test
    fun sheetClearEmptiesOnlyTheInputAndApplyKeepsTheCurrentName() {
        val confirmed = mutableListOf<Triple<String, PostScanSheetDecision, PostScanSmartSheetFolderResult>>()
        host {
            PostScanSmartSuggestionSheet(
                input = smartInput(isAnalyzing = false),
                folders = listOf(FolderItem(3L, "Dom", 0L)),
                actions = PostScanSmartSheetActions(
                    onConfirm = { name, decision, folder -> confirmed += Triple(name, decision, folder) },
                    onReject = {},
                    onDismiss = {}
                )
            )
        }
        assertEquals("seeded with the suggestion", "Umowa najmu", sheetFieldValue())
        composeRule.onNode(clearMatcher()).performClick()
        composeRule.waitForIdle()
        assertEquals("the sheet input is empty", "", sheetFieldValue())
        composeRule.onAllNodes(hasText(R.string.rename_empty_error)).assertCountEquals(0)
        assertEquals("Clear confirms nothing", 0, confirmed.size)
        text(R.string.smart_apply).performScrollTo().performClick()
        composeRule.runOnIdle {
            assertEquals(
                "one confirmation: current name, no name decision, the proposed folder confirmed",
                listOf(Triple(NAME, PostScanSheetDecision.None, PostScanSmartSheetFolderResult(3L, PostScanSheetDecision.Confirmed, null, false))),
                confirmed
            )
        }
    }

    /** T2: analysis starting while Clear shows takes it away at once; a tap during its fade clears nothing. */
    @Test
    fun sheetClearCannotClearDuringItsExitFadeWhenAnalysisStarts() {
        val analysing = mutableStateOf(false)
        host {
            PostScanSmartSuggestionSheet(
                input = smartInput(isAnalyzing = analysing.value),
                folders = listOf(FolderItem(3L, "Dom", 0L)),
                actions = PostScanSmartSheetActions(onConfirm = { _, _, _ -> }, onReject = {}, onDismiss = {})
            )
        }
        composeRule.onAllNodes(clearMatcher()).assertCountEquals(1)
        val card = composeRule.onNodeWithTag(PostScanReviewTestTags.NameCard, useUnmergedTree = true)
        composeRule.mainClock.autoAdvance = false
        composeRule.runOnUiThread { analysing.value = true }
        composeRule.mainClock.advanceTimeBy(BeamMotion.durationFast / 2L)
        composeRule.onAllNodes(clearMatcher()).assertCountEquals(0)
        card.performTouchInput { click(slotCentre(width.toFloat(), height.toFloat())) }
        composeRule.onNode(clearGlyphMatcher(), useUnmergedTree = true).assertDoesNotExist()
        assertEquals("a tap during the fade clears nothing", "Umowa najmu", sheetFieldValue())
        composeRule.mainClock.autoAdvance = true
        composeRule.waitForIdle()
        assertEquals("nothing cleared after the fade", "Umowa najmu", sheetFieldValue())
        composeRule.onAllNodes(clearMatcher()).assertCountEquals(0)
    }

    /** T2: a folder-only sheet has no name field, so no Clear either. */
    @Test
    fun aFolderOnlySheetHasNoNameFieldAndNoClear() {
        host {
            PostScanSmartSuggestionSheet(
                input = smartInput(isAnalyzing = false).copy(allowsNameSuggestion = false),
                folders = listOf(FolderItem(3L, "Dom", 0L)),
                actions = PostScanSmartSheetActions(onConfirm = { _, _, _ -> }, onReject = {}, onDismiss = {})
            )
        }
        composeRule.onAllNodes(hasTestTag(PostScanReviewTestTags.NameField)).assertCountEquals(0)
        composeRule.onAllNodes(hasContentDescription(string(R.string.post_scan_name_clear))).assertCountEquals(0)
    }

    private fun clearMatcher(): SemanticsMatcher =
        hasContentDescription(string(R.string.post_scan_name_clear)) and hasClickAction()

    /** Nothing in the slot carries a label or an action while it fades. */
    private fun clearGlyphMatcher(): SemanticsMatcher = hasContentDescription(string(R.string.post_scan_name_clear))

    private fun hasText(id: Int): SemanticsMatcher = androidx.compose.ui.test.hasText(string(id))

    private fun sheetFieldValue(): String =
        composeRule.onNodeWithTag(PostScanReviewTestTags.NameField).fetchSemanticsNode().config
            .getOrNull(SemanticsProperties.EditableText)?.text.orEmpty()

    /** The Clear slot's centre in the card's own pixels: [BeamUi.space4] in from the end, a touch target wide. */
    private fun slotCentre(width: Float, height: Float): Offset = with(composeRule.density) {
        Offset(width - (BeamUi.space4 + BeamUi.minTouchTarget / 2).toPx(), height / 2f)
    }

    private fun host(content: @Composable () -> Unit) {
        composeRule.setContent {
            ScannerAppTheme(themeMode = mode.value) {
                BeamScreenTheme(BeamScreen.PostScan) {
                    palette = BeamColors.current
                    Box(Modifier.fillMaxSize()) { content() }
                }
            }
        }
        composeRule.waitForIdle()
    }

    private fun smartInput(isAnalyzing: Boolean) = PostScanSmartSheetInput(
        suggestedName = "Umowa najmu",
        proposedFolderName = "Dom",
        currentName = NAME,
        selectedFolderId = null,
        explicitNoFolder = false,
        isAnalyzing = isAnalyzing,
        proposedFolderId = 3L
    )

    private fun formState(name: String) = PostScanReviewFormState(
        document = DocumentDetailUiModel(
            id = 7L, fileName = "scan-1.pdf", displayName = NAME, pageCount = 2, formattedDate = "",
            thumbnailUri = null, fileUri = "", extractedText = null, sourceType = SOURCE_TYPE_SCAN,
            ocrStatus = OcrStatus.DONE
        ),
        preview = PostScanReviewPreview(
            state = postScanHandoffViewerState(0, 2, PdfViewerPageSlot.Ready(PAGE)),
            callbacks = PdfWorkspaceCallbacks(onVisiblePageChanged = { _, _ -> })
        ),
        isSaving = false,
        isNameValid = name.isNotBlank(),
        stripRole = PostScanSmartStripRole.Hidden,
        info = PostScanDocumentInfo(name, 3L, "Dom"),
        smartCard = PostScanSmartReviewCard(suggestedName = null, suggestedFolderName = null),
        isOverlayOpen = false
    )

    private fun failedSession() = PostScanReviewSessionUiState(
        isLoading = false,
        session = PostScanReviewSessionSummary(
            sessionId = "session-3", sourceType = PendingScanSessionSourceType.SCAN, displayName = "Scan 3",
            pageCount = 2, requiresSignature = false, status = PendingScanSessionStatus.FINALIZE_FAILED,
            documentId = null
        ),
        mode = PostScanReviewSessionMode.FinalizeFailed
    )

    private fun text(id: Int) = composeRule.onNodeWithText(string(id), useUnmergedTree = true)

    private fun string(id: Int) = composeRule.activity.getString(id)

    /** The container of sheets and dialogs: white in light, the raised step in dark. */
    private fun sheetSurface(): Color = if (palette.isDark) palette.surfaceRaised else palette.surface

    /** The colour most of a node's captured pixels have: the surface behind a short text or a text button. */
    private fun backgroundOf(node: SemanticsNodeInteraction): Color {
        val pixels = node.captureToImage().toPixelMap()
        val counts = HashMap<Color, Int>()
        for (x in 0 until pixels.width) for (y in 0 until pixels.height) counts.merge(pixels[x, y], 1, Int::plus)
        return counts.maxBy { it.value }.key
    }

    private fun colorOf(node: SemanticsNodeInteraction): Color {
        val results = mutableListOf<TextLayoutResult>()
        node.fetchSemanticsNode().config.getOrNull(SemanticsActions.GetTextLayoutResult)?.action?.invoke(results)
        return results.single().layoutInput.style.color
    }

    private fun assertColor(what: String, expected: Color, actual: Color) = assertTrue(
        "$what: expected $expected, was $actual",
        abs(actual.red - expected.red) <= TOLERANCE && abs(actual.green - expected.green) <= TOLERANCE &&
            abs(actual.blue - expected.blue) <= TOLERANCE
    )

    private enum class Surface { Picker, Smart, CreateFolder, Discard, Recovery }

    private companion object {
        const val NAME = "Umowa najmu mieszkania – 16.11.2026"
        const val TOLERANCE = 3f / 255f
        val PAGE: Bitmap = Bitmap.createBitmap(300, 420, Bitmap.Config.ARGB_8888).apply { eraseColor(android.graphics.Color.WHITE) }
    }
}
