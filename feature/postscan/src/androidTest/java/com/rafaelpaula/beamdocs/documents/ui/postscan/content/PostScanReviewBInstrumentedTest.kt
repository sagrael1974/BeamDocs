package com.rafaelpaula.beamdocs.documents.ui.postscan.content

import android.graphics.Bitmap
import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PixelMap
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.theme.BeamColors
import com.rafaelpaula.beamdocs.core.ui.theme.BeamFolderTone
import com.rafaelpaula.beamdocs.core.ui.theme.BeamPalette
import com.rafaelpaula.beamdocs.core.ui.theme.BeamReviewMetrics
import com.rafaelpaula.beamdocs.core.ui.theme.BeamScreen
import com.rafaelpaula.beamdocs.core.ui.theme.BeamScreenTheme
import com.rafaelpaula.beamdocs.core.ui.theme.BeamType
import com.rafaelpaula.beamdocs.core.ui.theme.ScannerAppTheme
import com.rafaelpaula.beamdocs.core.preferences.ThemeMode
import com.rafaelpaula.beamdocs.documents.domain.model.SOURCE_TYPE_IMPORT
import com.rafaelpaula.beamdocs.documents.domain.model.SOURCE_TYPE_SCAN
import com.rafaelpaula.beamdocs.documents.domain.ocr.OcrStatus
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentDetailUiModel
import com.rafaelpaula.beamdocs.documents.ui.contract.folders.folderVisualsOf
import com.rafaelpaula.beamdocs.documents.ui.postscan.components.ErrorContent
import com.rafaelpaula.beamdocs.documents.ui.postscan.components.PostScanDocumentInfo
import com.rafaelpaula.beamdocs.documents.ui.postscan.components.PostScanReviewHeader
import com.rafaelpaula.beamdocs.documents.ui.postscan.components.PostScanReviewSource
import com.rafaelpaula.beamdocs.documents.ui.postscan.components.PostScanReviewTestTags
import com.rafaelpaula.beamdocs.documents.ui.postscan.components.PostScanSmartReviewCard
import com.rafaelpaula.beamdocs.documents.ui.postscan.components.PostScanSmartStripRole
import com.rafaelpaula.beamdocs.documents.ui.postscan.components.postScanTitleRes
import com.rafaelpaula.beamdocs.documents.ui.postscan.postScanHandoffViewerState
import com.rafaelpaula.beamdocs.pdf.ui.viewer.PdfViewerPageSlot
import com.rafaelpaula.beamdocs.pdf.ui.viewer.PdfWorkspaceCallbacks
import kotlin.math.abs
import kotlin.math.roundToInt
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/**
 * P2-AC2 (a)-(e), (g) (the bar, (f), is `PostScanSaveBarBInstrumentedTest`): the finished review under `BeamScreenTheme(BeamScreen.PostScan)` (what
 * `PostScanTheme` provides in `:app`), light and dark, one synthetic scene: two pages, the name
 * "Umowa najmu mieszkania – 16.11.2026", the folder "Dom" and a Smart proposal. Colours are compared
 * with the roles the scene's own B theme provides, and the page with the `redesignB` literal, within
 * 3/255 per channel; distances within 1 px.
 */
class PostScanReviewBInstrumentedTest {

    @get:Rule val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val mode = mutableStateOf(ThemeMode.LIGHT)
    private val info = mutableStateOf(PostScanDocumentInfo(NAME, FOLDER_ID, "Dom"))
    private val sourceType = mutableStateOf(SOURCE_TYPE_SCAN)
    private val error = mutableStateOf(false)
    private var folderClicks = 0
    private lateinit var palette: BeamPalette
    private lateinit var headlineLarge: TextStyle
    private var colorError = Color.Unspecified
    private var resolvedTone = Color.Unspecified
    private var neutralTone = Color.Unspecified

    @Test
    fun theReviewIsRedesignBInBothModes() {
        show()
        listOf(ThemeMode.LIGHT to Color(0xFFF2F5FC), ThemeMode.DARK to Color(0xFF0C0F17)).forEach { (themeMode, page) ->
            mode.value = themeMode
            composeRule.waitForIdle()
            assertHeader(themeMode, page)
            assertNameCard(themeMode)
            assertFolderCard(themeMode)
            assertSmartCardAndGaps(themeMode)
        }
    }

    @Test
    fun theTitleFollowsTheSourceAndTheImportNoteAndErrorReadBRoles() {
        show()
        listOf(ThemeMode.LIGHT, ThemeMode.DARK).forEach { themeMode ->
            mode.value = themeMode
            sourceType.value = SOURCE_TYPE_IMPORT
            composeRule.waitForIdle()
            val title = composeRule.onNodeWithTag(PostScanReviewTestTags.Title)
            assertEquals(string(R.string.post_scan_review_short_title), title.text())
            val note = composeRule.onNodeWithTag(PostScanReviewTestTags.ImportNote).layout()
            assertColor("$themeMode import note", palette.textSub, note.layoutInput.style.color)

            sourceType.value = SOURCE_TYPE_SCAN
            error.value = true
            composeRule.waitForIdle()
            assertEquals(string(R.string.post_scan_review_scan_title), title.text())
            val message = composeRule.onNodeWithText(ERROR).layout()
            assertColor("$themeMode error", colorError, message.layoutInput.style.color)
            assertColor("$themeMode B error is the palette error", palette.error, colorError)
            error.value = false
        }
    }

    @Test
    fun aTwoLineNameFitsAndTheFieldTakesFocus() {
        show()
        info.value = info.value.copy(name = "$NAME – aneks nr 2")
        composeRule.waitForIdle()
        val field = composeRule.onNodeWithTag(PostScanReviewTestTags.NameField)
        val layout = field.layout()
        assertEquals("two-line name", 2, layout.lineCount)
        assertTrue("two-line name is not cut", !layout.didOverflowHeight)

        // P2-AC2 (b) focus, asserted apart from the rest state (assertNameCard): a 3 dp outline and a
        // 2 dp ring outside the card in `focused-border` at 40 %. Focus is requested through the
        // semantics action, not a tap: a tap also opens the cursor handle's popup (a second compose
        // root), and with it on D1 both the window capture and a UiAutomation screen shot came back
        // fully transparent (handoff-part-a2.md). The tap path itself is covered by
        // PostScanSurfacesBInstrumentedTest.
        field.performSemanticsAction(SemanticsActions.RequestFocus)
        composeRule.waitForIdle()
        field.assertIsFocused()
        listOf(ThemeMode.LIGHT, ThemeMode.DARK).forEach { themeMode ->
            mode.value = themeMode
            composeRule.waitForIdle()
            field.assertIsFocused()
            val card = composeRule.onNodeWithTag(PostScanReviewTestTags.NameCard, useUnmergedTree = true).boundsPx()
            val midY = card.center.y
            val pixels = capture()
            assertColor("$themeMode focused outline at 2.5 dp", palette.focusedBorder, pixels.at(card.left + px(2.5.dp), midY))
            assertColor("$themeMode inside the focused outline", palette.surface, pixels.at(card.left + px(3.5.dp), midY))
            val ring = palette.focusedBorder.copy(alpha = BeamReviewMetrics.FOCUS_RING_ALPHA).compositeOver(palette.bg)
            assertColor("$themeMode focus ring 1 dp outside", ring, pixels.at(card.left - px(1.dp), midY))
            assertColor("$themeMode page beyond the ring", palette.bg, pixels.at(card.left - px(3.dp), midY))
        }
    }

    private fun assertHeader(themeMode: ThemeMode, page: Color) {
        val pixels = capture()
        val form = composeRule.onNodeWithTag(PostScanReviewTestTags.Form).boundsPx()
        assertColor("$themeMode page", page, pixels.at(px(4.dp), form.top + px(4.dp)))
        val back = composeRule.onAllNodesWithContentDescription(string(R.string.cd_back_button))
        back.assertCountEquals(1)
        assertNear("$themeMode Back size", px(48.dp), back[0].boundsPx().width)
        val icon = composeRule.onAllNodesWithContentDescription(string(R.string.cd_back_button), useUnmergedTree = true)
            .fetchSemanticsNodes().map { it.boundsInRoot }
        assertTrue("$themeMode Back icon 22 dp: $icon", icon.any { abs(it.width - px(22.dp)) <= 1f })
        val title = composeRule.onNodeWithTag(PostScanReviewTestTags.Title)
        assertEquals(string(postScanTitleRes(PostScanReviewSource.Scan)), title.text())
        val style = title.layout().layoutInput.style
        assertEquals(26.sp, style.fontSize)
        assertEquals(FontWeight.W800, style.fontWeight)
        assertEquals(headlineLarge.fontFamily, style.fontFamily)
        assertColor("$themeMode title", palette.text, style.color)
    }

    private fun assertNameCard(themeMode: ThemeMode) {
        val field = composeRule.onNodeWithTag(PostScanReviewTestTags.NameField)
        val bounds = composeRule.onNodeWithTag(PostScanReviewTestTags.NameCard, useUnmergedTree = true).boundsPx()
        val label = composeRule.onNodeWithTag(PostScanReviewTestTags.NameLabel, useUnmergedTree = true).boundsPx()
        assertTrue("$themeMode label inside the card", bounds.contains(label.topLeft) && bounds.contains(label.bottomRight))
        assertEquals(string(R.string.post_scan_name_label), field.fetchSemanticsNode().config
            .getOrNull(androidx.compose.ui.semantics.SemanticsProperties.ContentDescription)?.single())
        val value = field.layout().layoutInput.style
        assertEquals(19.sp, value.fontSize)
        assertEquals(FontWeight.W700, value.fontWeight)
        val pixels = capture()
        assertTrue(
            "$themeMode label ink is primary-label",
            pixels.any(label) { close(it, palette.primaryLabel) }
        )
        assertRadius24("$themeMode name card", pixels, bounds)
        val midY = bounds.center.y
        assertColor("$themeMode rest outline", palette.focusedBorder, pixels.at(bounds.left + px(1.dp), midY))
        assertColor("$themeMode inside the rest outline", palette.surface, pixels.at(bounds.left + px(2.5.dp), midY))
        assertColor("$themeMode no ring at rest", palette.bg, pixels.at(bounds.left - px(1.dp), midY))
    }

    private fun assertFolderCard(themeMode: ThemeMode) {
        val folderLabel = string(R.string.review_folder_label)
        listOf(
            PostScanDocumentInfo(NAME, FOLDER_ID, "Dom") to ("Dom" to resolvedTone),
            PostScanDocumentInfo(NAME, 99L, null) to (string(R.string.no_folder) to neutralTone),
            PostScanDocumentInfo(NAME, null, null) to (string(R.string.no_folder) to neutralTone)
        ).forEach { (folder, expected) ->
            info.value = folder
            composeRule.waitForIdle()
            val (value, tone) = expected
            val targets = composeRule.onAllNodes(hasClickAction() and hasContentDescription("$folderLabel, $value"))
            targets.assertCountEquals(1)
            val squircle = composeRule.onNodeWithTag(PostScanReviewTestTags.FolderSquircle, useUnmergedTree = true).boundsPx()
            assertColor("$themeMode ${folder.selectedFolderId} squircle", tone, capture().at(squircle.left + px(3.dp), squircle.center.y))
            val chevron = composeRule.onNodeWithTag(PostScanReviewTestTags.FolderChevron, useUnmergedTree = true).boundsPx()
            assertNear("$themeMode chevron", px(18.dp), chevron.width)
            assertRadius24("$themeMode folder card", capture(), composeRule.onNodeWithTag(PostScanReviewTestTags.FolderCard).boundsPx())
        }
        val before = folderClicks
        composeRule.onNodeWithTag(PostScanReviewTestTags.FolderCard).performClick()
        assertEquals(before + 1, folderClicks)
    }

    private fun assertSmartCardAndGaps(themeMode: ThemeMode) {
        composeRule.onNodeWithText(string(R.string.smart_row_suggested_name), useUnmergedTree = true).assertExists()
        composeRule.onNodeWithText(string(R.string.smart_row_suggested_folder), useUnmergedTree = true).assertExists()
        composeRule.onNodeWithText(string(R.string.smart_row_action_review), useUnmergedTree = true).assertExists()
        val smart = composeRule.onNodeWithTag(PostScanReviewTestTags.SmartCard).boundsPx()
        val pixels = capture()
        assertRadius24("$themeMode Smart card", pixels, smart)
        assertColor("$themeMode Smart card surface", palette.surface, pixels.at(smart.center.x, smart.top + px(3.dp)))

        val preview = composeRule.onNodeWithTag(PostScanReviewTestTags.Preview).boundsPx()
        val name = composeRule.onNodeWithTag(PostScanReviewTestTags.NameCard, useUnmergedTree = true).boundsPx()
        val folder = composeRule.onNodeWithTag(PostScanReviewTestTags.FolderCard).boundsPx()
        val root = composeRule.onRoot().boundsPx()
        assertNear("$themeMode preview to form", px(16.dp), name.top - preview.bottom)
        assertNear("$themeMode name to folder", px(8.dp), folder.top - name.bottom)
        assertNear("$themeMode folder to Smart", px(8.dp), smart.top - folder.bottom)
        assertNear("$themeMode start side", px(16.dp), name.left - root.left)
        assertNear("$themeMode end side", px(16.dp), root.right - name.right)
    }

    /** At 6 dp in from both edges of a corner, radius 24 leaves the page; radius 16 does not. */
    private fun assertRadius24(what: String, pixels: PixelMap, bounds: Rect) {
        assertColor("$what $bounds radius 24", palette.bg, pixels.at(bounds.left + px(6.dp), bounds.top + px(6.dp)))
        assertColor("$what radius 24 (end)", palette.bg, pixels.at(bounds.right - px(6.dp), bounds.bottom - px(6.dp)))
    }

    private fun show() {
        composeRule.setContent {
            ScannerAppTheme(themeMode = mode.value) {
                BeamScreenTheme(BeamScreen.PostScan) {
                    palette = BeamColors.current
                    headlineLarge = MaterialTheme.typography.headlineLarge
                    colorError = MaterialTheme.colorScheme.error
                    resolvedTone = folderVisualsOf(FOLDER_ID, "Dom").tone.content
                    neutralTone = BeamFolderTone.Neutral.content
                    Column(Modifier.fillMaxSize().background(BeamColors.current.bg)) {
                        PostScanReviewHeader(
                            title = string(postScanTitleRes(if (sourceType.value == SOURCE_TYPE_IMPORT) PostScanReviewSource.Import else PostScanReviewSource.Scan)),
                            onBack = {}
                        )
                        Box(Modifier.weight(1f)) {
                            if (error.value) ErrorContent(ERROR) else PostScanReviewFormColumn(
                                state = formState(),
                                actions = PostScanReviewFormActions(
                                    onOpenSmartSheet = {},
                                    onNameChange = { info.value = info.value.copy(name = it) },
                                    onFolderClick = { folderClicks += 1 },
                                    onSave = {},
                                    onDiscard = {},
                                    onActionsHeightChanged = {}
                                ),
                                smartStripFocusRequester = remember { FocusRequester() }
                            )
                        }
                    }
                }
            }
        }
        composeRule.waitForIdle()
    }

    private fun formState() = PostScanReviewFormState(
        document = DocumentDetailUiModel(
            id = 7L, fileName = "scan-1.pdf", displayName = NAME, pageCount = 2, formattedDate = "",
            thumbnailUri = null, fileUri = "", extractedText = null, sourceType = sourceType.value,
            ocrStatus = OcrStatus.DONE
        ),
        preview = PostScanReviewPreview(
            state = postScanHandoffViewerState(0, 2, PdfViewerPageSlot.Ready(PAGE)),
            callbacks = PdfWorkspaceCallbacks(onVisiblePageChanged = { _, _ -> })
        ),
        isSaving = false,
        isNameValid = info.value.name.isNotBlank(),
        stripRole = PostScanSmartStripRole.Smart,
        info = info.value,
        smartCard = PostScanSmartReviewCard(suggestedName = "Umowa najmu", suggestedFolderName = "Dom"),
        isOverlayOpen = false
    )

    private fun string(id: Int) = composeRule.activity.getString(id)

    private fun px(dp: Dp): Float = with(composeRule.density) { dp.toPx() }

    private fun capture(): PixelMap = composeRule.onRoot().captureToImage().toPixelMap()

    private fun SemanticsNodeInteraction.boundsPx(): Rect = fetchSemanticsNode().boundsInRoot

    private fun SemanticsNodeInteraction.layout(): TextLayoutResult {
        val results = mutableListOf<TextLayoutResult>()
        fetchSemanticsNode().config.getOrNull(SemanticsActions.GetTextLayoutResult)?.action?.invoke(results)
        return results.single()
    }

    private fun SemanticsNodeInteraction.text(): String =
        fetchSemanticsNode().config.getOrNull(androidx.compose.ui.semantics.SemanticsProperties.Text)
            ?.joinToString("") { it.text }.orEmpty()

    private fun PixelMap.at(x: Float, y: Float): Color = this[x.roundToInt(), y.roundToInt()]

    private fun PixelMap.any(bounds: Rect, predicate: (Color) -> Boolean): Boolean {
        for (x in bounds.left.toInt() until bounds.right.toInt()) {
            for (y in bounds.top.toInt() until bounds.bottom.toInt()) if (predicate(this[x, y])) return true
        }
        return false
    }

    private fun close(actual: Color, expected: Color): Boolean =
        abs(actual.red - expected.red) <= TOLERANCE && abs(actual.green - expected.green) <= TOLERANCE &&
            abs(actual.blue - expected.blue) <= TOLERANCE

    private fun assertColor(what: String, expected: Color, actual: Color) =
        assertTrue("$what: expected $expected, was $actual", close(actual, expected))

    private fun assertNear(what: String, expected: Float, actual: Float) =
        assertTrue("$what: expected $expected px, was $actual px", abs(expected - actual) <= 1f)

    private companion object {
        const val NAME = "Umowa najmu mieszkania – 16.11.2026"
        const val FOLDER_ID = 3L
        const val ERROR = "Synthetic error"
        const val TOLERANCE = 3f / 255f
        val PAGE: Bitmap = Bitmap.createBitmap(300, 420, Bitmap.Config.ARGB_8888).apply { eraseColor(android.graphics.Color.WHITE) }
    }
}
