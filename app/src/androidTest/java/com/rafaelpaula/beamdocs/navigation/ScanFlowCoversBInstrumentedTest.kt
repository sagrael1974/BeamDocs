package com.rafaelpaula.beamdocs.navigation

import android.graphics.Bitmap
import android.os.SystemClock
import android.view.MotionEvent
import android.view.ViewGroup
import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.PixelMap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.hasProgressBarRangeInfo
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.Density
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.dp
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.rafaelpaula.beamdocs.R
import com.rafaelpaula.beamdocs.core.preferences.ThemeMode
import com.rafaelpaula.beamdocs.core.ui.R as CoreUiR
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.core.ui.theme.ScannerAppTheme
import com.rafaelpaula.beamdocs.documents.domain.model.SOURCE_TYPE_IMPORT
import com.rafaelpaula.beamdocs.documents.domain.model.SOURCE_TYPE_SCAN
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentDetailAction
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentDetailUiModel
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentDetailUiState
import com.rafaelpaula.beamdocs.documents.ui.postscan.PostScanHandoffPreview
import java.io.File
import java.util.Locale
import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Slice 2.3c (`docs/design.md` -> Screen opt-in (step 2), invariant 4): the scan-flow covers in the
 * production order of `ScanFlowOverlays`, each alone over an active, clickable page.
 *
 * AC1: under `ScannerAppTheme`, light and dark, the plain covers paint the `redesignB` literals of
 * `docs/design.md` (within 1/255 per channel): page `background`, message card `surface-highest`,
 * text `on-surface`, spinner `primary`, the right message or no card. The review handoff curtain
 * paints PostScan's Redesign B page (`background`, `PostScanTheme` since `postscan-b-screen`), and a
 * ready review without a preview paints nothing.
 *
 * AC2: every message fits its card and the card its viewport in Polish and German at 150% and 200%
 * font scale, 320 dp and 412 dp wide - full text, no ellipsis, no height overflow.
 *
 * AC3: a physical tap (a window-level touch) under each cover. `ScanFlowShell` eats it in every
 * state - without a preview, under the review handoff curtain, while the curtain fades and when the
 * final review is ready without a preview - and so does `PreparingReviewOverlay`. The external
 * capture cover and the exit cover pass it through: the count of 1 was measured on base efdaca9b
 * with this scene before the covers moved to Redesign B, and is pinned here.
 *
 * `postscan-b-screen` P2-AC5 (+ F13): the curtain over the hosted live review at the handover, a
 * two-page synthetic scan: page, counter, header, name and folder cards and the Save bar have the
 * same bounds (1 px) in both; the curtain eats taps while it is up and the first tap after the
 * shell is gone reaches the review (one folder picker). P2-AC10 hosted titles: the scan curtain and
 * its review both read "Sprawdź skan", a fast import with a curtain "Sprawdź dokument" in both and
 * after the reveal (the recovery screen's neutral title: `PostScanReviewSessionScreenInstrumentedTest`).
 * `postscan-b-preview` P3-AC4 (F13): the same handover with the board's preview - the page and the
 * counter pill keep their boxes, the curtain's still shows no peek and the live review's page 1 does
 * (the allowed still differences: no peek, no shadow animation).
 */
@RunWith(AndroidJUnit4::class)
class ScanFlowCoversBInstrumentedTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val scene = CoverScene()

    private class Literals(val page: Color, val card: Color, val text: Color, val spinner: Color, val curtain: Color)

    private val light = Literals(
        page = Color(0xFFF2F5FC), card = Color(0xFFDBE2F2), text = Color(0xFF0B1530), spinner = Color(0xFF1D4ED8),
        curtain = Color(0xFFF2F5FC)
    )

    private val dark = Literals(
        page = Color(0xFF0C0F17), card = Color(0xFF212739), text = Color(0xFFE8EBF2), spinner = Color(0xFF3D6BF0),
        curtain = Color(0xFF0C0F17)
    )

    @Test
    fun lightCoversAreRedesignB() = assertCovers(ThemeMode.LIGHT, light)

    @Test
    fun darkCoversAreRedesignB() = assertCovers(ThemeMode.DARK, dark)

    private class Case(val name: String, val message: String?, val page: Color, val cover: @Composable () -> Unit)

    private fun assertCovers(mode: ThemeMode, expected: Literals) {
        scene.mode = mode
        val activity = composeRule.activity
        val preview = syntheticPreview()
        val scanning = activity.getString(CoreUiR.string.scanner_loading)
        val scan = activity.getString(R.string.preparing_review_scan)
        val import = activity.getString(R.string.preparing_review_import)
        val longer = activity.getString(R.string.preparing_review_taking_longer)
        val cases = listOf(
            Case("scanner_loading", scanning, expected.page) { ScanFlowShell(ScanFlowStage.LaunchingScanner, null, scan, false, PreparingReviewSource.Scan) },
            Case("waiting", scanning, expected.page) { ScanFlowShell(ScanFlowStage.WaitingForResult, null, scan, false, PreparingReviewSource.Scan) },
            Case("scan preparing", scan, expected.page) { ScanFlowShell(ScanFlowStage.PreparingReview, null, scan, false, PreparingReviewSource.Scan) },
            Case("import preparing", import, expected.page) { ScanFlowShell(ScanFlowStage.PreparingReview, null, import, false, PreparingReviewSource.Import) },
            Case("route loading", import, expected.page) { ScanFlowShell(ScanFlowStage.ReviewRouteLoading, null, import, false, PreparingReviewSource.Import) },
            Case("preparing overlay", null, expected.page) {
                PreparingReviewOverlay(PreparingReviewTransition(source = PreparingReviewSource.Import))
            },
            Case("taking_longer", longer, expected.page) {
                PreparingReviewOverlay(PreparingReviewTransition(source = PreparingReviewSource.Import, tookLong = true))
            },
            Case("external capture", null, expected.page) { ExternalCaptureCover() },
            Case("exit_cover", null, expected.page) { PostScanExitCover() },
            Case("curtain preparing", null, expected.curtain) { ScanFlowShell(ScanFlowStage.PreparingReview, preview, scan, false, PreparingReviewSource.Scan) },
            Case("curtain route loading", null, expected.curtain) {
                ScanFlowShell(ScanFlowStage.ReviewRouteLoading, preview, scan, false, PreparingReviewSource.Scan)
            },
            Case("final ready", null, CoverPageColor) { ScanFlowShell(ScanFlowStage.ReviewRouteLoading, null, scan, true, PreparingReviewSource.Scan) }
        )
        composeRule.setContent { scene.Content() }
        cases.forEach { case ->
            composeRule.runOnIdle { scene.cover.value = case.cover }
            composeRule.waitForIdle()
            val what = "$mode ${case.name}"
            val pixels = composeRule.onRoot().captureToImage().toPixelMap()
            pixels.assertNear("$what page top end", case.page, pixels.width - 3, 3)
            if (!case.name.startsWith("curtain")) pixels.assertNear("$what page bottom start", case.page, 3, pixels.height - 3)
            val cards = composeRule.onAllNodesWithTag(ScanCoverMessageTag, useUnmergedTree = true).fetchSemanticsNodes()
            if (case.message == null) {
                assertEquals("$what has no message card", 0, cards.size)
            } else {
                assertCard(what, case.message, expected, pixels)
            }
            captureForAc8("${case.name}_${mode.name.lowercase()}")
        }
    }

    private fun assertCard(what: String, message: String, expected: Literals, pixels: PixelMap) {
        val card = composeRule.onNodeWithTag(ScanCoverMessageTag, useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        pixels.assertNear("$what card", expected.card, card.left.toInt() + 4.dp.px(), card.center.y.toInt())
        val text = composeRule.onNodeWithText(message, useUnmergedTree = true).fetchSemanticsNode()
        assertEquals("$what text", expected.text, text.textLayout().layoutInput.style.color)
        val spinner = composeRule.onNode(hasProgressBarRangeInfo(ProgressBarRangeInfo.Indeterminate), useUnmergedTree = true)
            .fetchSemanticsNode().boundsInRoot
        val ink = (spinner.left.toInt() until spinner.right.toInt()).flatMap { x ->
            (spinner.top.toInt() until spinner.bottom.toInt()).map { y -> pixels[x, y] }
        }.maxBy { abs(it.red - expected.card.red) + abs(it.green - expected.card.green) + abs(it.blue - expected.card.blue) }
        assertColorNear("$what spinner", expected.spinner, ink)
    }

    @Test
    fun messagesFitAt150Percent() = assertMessagesFit(1.5f)

    @Test
    fun messagesFitAt200Percent() = assertMessagesFit(2.0f)

    private fun assertMessagesFit(scale: Float) {
        composeRule.setContent { scene.Content() }
        val window = composeRule.onRoot().fetchSemanticsNode().boundsInRoot
        listOf("pl", "de").forEach { language ->
            listOf(320.dp, 412.dp).forEach { width ->
                val config = ShellConfig(width = width, fontScale = scale, locale = Locale.forLanguageTag(language))
                val context = configuredContext(composeRule.activity, config)
                val scan = context.getString(R.string.preparing_review_scan)
                val import = context.getString(R.string.preparing_review_import)
                listOf<Pair<String, @Composable () -> Unit>>(
                    context.getString(CoreUiR.string.scanner_loading) to {
                        ScanFlowShell(ScanFlowStage.LaunchingScanner, null, scan, false, PreparingReviewSource.Scan)
                    },
                    scan to { ScanFlowShell(ScanFlowStage.PreparingReview, null, scan, false, PreparingReviewSource.Scan) },
                    import to { ScanFlowShell(ScanFlowStage.PreparingReview, null, import, false, PreparingReviewSource.Import) },
                    context.getString(R.string.preparing_review_taking_longer) to {
                        PreparingReviewOverlay(PreparingReviewTransition(source = PreparingReviewSource.Import, tookLong = true))
                    }
                ).forEachIndexed { index, (message, cover) ->
                    composeRule.runOnIdle {
                        scene.config.value = config
                        scene.cover.value = cover
                    }
                    composeRule.waitForIdle()
                    val what = "$language ${width.value.toInt()} dp x$scale message $index"
                    val text = composeRule.onNodeWithText(message, useUnmergedTree = true).fetchSemanticsNode()
                    val layout = text.textLayout()
                    assertEquals("$what full text", message, layout.layoutInput.text.text)
                    assertFalse("$what height overflow", layout.didOverflowHeight)
                    assertTrue("$what ellipsis", (0 until layout.lineCount).none { layout.isLineEllipsized(it) })
                    val card = composeRule.onNodeWithTag(ScanCoverMessageTag, useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
                    val viewport = composeRule.onNodeWithTag(CoverViewportTag).fetchSemanticsNode().boundsInRoot
                    assertInside("$what text in card", card, text.boundsInRoot)
                    assertInside("$what card in viewport", viewport, card)
                    assertInside("$what card in window", window, card)
                    if (index == 2 && width == 412.dp && scale == 2.0f) captureForAc8("import_preparing_200_$language")
                }
            }
        }
    }

    private fun assertInside(what: String, outer: Rect, inner: Rect) {
        val slack = 0.5f
        assertTrue(
            "$what: $inner outside $outer",
            inner.left >= outer.left - slack && inner.top >= outer.top - slack &&
                inner.right <= outer.right + slack && inner.bottom <= outer.bottom + slack
        )
    }

    private fun androidx.compose.ui.unit.Dp.px(): Int = with(composeRule.density) { roundToPx() }

    private fun PixelMap.assertNear(what: String, expected: Color, x: Int, y: Int) = assertColorNear("$what at ($x, $y)", expected, this[x, y])

    private fun assertColorNear(what: String, expected: Color, actual: Color) {
        val channels = listOf(expected.red to actual.red, expected.green to actual.green, expected.blue to actual.blue)
        assertTrue("$what: expected $expected, was $actual", channels.all { (e, a) -> abs(e - a) <= CHANNEL_TOLERANCE })
    }

    /** AC8 renders, only when the run passes `scanCoverCaptures=true`; synthetic content only. */
    private fun captureForAc8(name: String) {
        if (InstrumentationRegistry.getArguments().getString("scanCoverCaptures") != "true") return
        val bitmap = composeRule.onRoot().captureToImage().asAndroidBitmap()
        val directory = File(composeRule.activity.getExternalFilesDir(null), "scan-covers-ac8").apply { mkdirs() }
        File(directory, "$name.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test
    fun theShellEatsATapInEveryState() {
        val preview = syntheticPreview()
        val states = listOf<Pair<String, @Composable () -> Unit>>(
            "launching" to { ScanFlowShell(ScanFlowStage.LaunchingScanner, null, "Preparing", false, PreparingReviewSource.Scan) },
            "waiting" to { ScanFlowShell(ScanFlowStage.WaitingForResult, null, "Preparing", false, PreparingReviewSource.Scan) },
            "preparing without preview" to { ScanFlowShell(ScanFlowStage.PreparingReview, null, "Preparing", false, PreparingReviewSource.Scan) },
            "curtain" to { ScanFlowShell(ScanFlowStage.PreparingReview, preview, "Preparing", false, PreparingReviewSource.Scan) },
            "final ready without preview" to { ScanFlowShell(ScanFlowStage.ReviewRouteLoading, null, "Preparing", true, PreparingReviewSource.Scan) }
        )
        composeRule.setContent { scene.Content() }
        states.forEach { (name, cover) ->
            assertEquals("tap under the shell, $name", 0, tapsUnder(EATING_TAPS, cover))
        }
    }

    @Test
    fun theShellEatsATapWhileTheCurtainFades() {
        val preview = syntheticPreview()
        val ready = mutableStateOf(false)
        scene.cover.value = { ScanFlowShell(ScanFlowStage.ReviewRouteLoading, preview, "Preparing", ready.value, PreparingReviewSource.Scan) }
        composeRule.setContent { scene.Content() }
        composeRule.waitForIdle()
        composeRule.mainClock.autoAdvance = false
        composeRule.runOnIdle { ready.value = true }
        composeRule.mainClock.advanceTimeBy(REVIEW_HANDOFF_CLEAR_AFTER_MILLIS / 2)
        EATING_TAPS.forEach { physicalTap(it) }
        assertEquals("tap during the curtain's fade", 0, scene.taps)
        composeRule.mainClock.advanceTimeBy(REVIEW_HANDOFF_CLEAR_AFTER_MILLIS)
        EATING_TAPS.forEach { physicalTap(it) }
        assertEquals("tap after the curtain's fade", 0, scene.taps)
    }

    @Test
    fun thePreparingOverlayEatsATap() {
        composeRule.setContent { scene.Content() }
        listOf(false, true).forEach { tookLong ->
            val transition = PreparingReviewTransition(source = PreparingReviewSource.Import, tookLong = tookLong)
            assertEquals("tap under the preparing overlay, tookLong=$tookLong", 0, tapsUnder(EATING_TAPS) { PreparingReviewOverlay(transition) })
        }
    }

    /** Measured on base efdaca9b with this scene and a centre tap: both covers let the tap through (1 each). */
    @Test
    fun theExternalCaptureAndExitCoversKeepTheirBaseTouchResult() {
        composeRule.setContent { scene.Content() }
        assertEquals("tap on the page without a cover", 1, tapsUnder { })
        assertEquals("tap under the external capture cover", BASE_PASS_THROUGH_TAPS, tapsUnder { ExternalCaptureCover() })
        assertEquals("tap under the exit cover", BASE_PASS_THROUGH_TAPS, tapsUnder { PostScanExitCover() })
    }

    @Test
    fun theCurtainHandsOverToTheReviewBoxForBox() {
        val handover = Handover(syntheticReviewDocument(), PreparingReviewSource.Scan)
        handover.show()
        val pairs = listOf<Pair<String, SemanticsMatcher>>(
            "preview" to hasTestTag(PostScanTags.Preview),
            "counter" to hasContentDescription(string(CoreUiR.string.pdf_viewer_page_indicator_a11y, 1, 2)),
            "header" to hasTestTag(PostScanTags.Header),
            "title" to hasTestTag(PostScanTags.Title),
            "back" to hasContentDescription(string(CoreUiR.string.cd_back_button)),
            "name card" to hasTestTag(PostScanTags.NameCard),
            "folder card" to hasTestTag(PostScanTags.FolderCard),
            "save bar" to hasTestTag(PostScanTags.SaveBar),
            "save" to hasTestTag(PostScanTags.SaveAction),
            "discard" to hasTestTag(PostScanTags.DiscardAction)
        )
        pairs.forEach { (what, matcher) ->
            assertSameBox(what, boundsIn(CurtainLayer, matcher), boundsIn(ReviewLayer, matcher))
        }
        val curtainPage = visiblePage(CurtainLayer)
        assertSameBox("page", curtainPage, visiblePage(ReviewLayer))
        // P3-AC4 (F13): the still has no peek beside its page.
        assertEquals("curtain peek", 0, notTrayBesidePage(CurtainLayer))
        listOf(PostScanTags.SmartCard, PostScanTags.ImportNote).forEach { tag ->
            assertEquals("matched fixture: no $tag", 0, nodesIn(ReviewLayer, hasTestTag(tag)).size)
        }

        // Inert while the curtain is up: a tap on the folder card and on Save reaches nothing (the
        // review's own start-up actions, such as pre-save recognition, are not taps).
        val startup = handover.controller.actions.toList()
        val folder = boundsIn(ReviewLayer, hasTestTag(PostScanTags.FolderCard))
        val save = boundsIn(ReviewLayer, hasTestTag(PostScanTags.SaveAction))
        tapAtPx(folder.center.x, folder.center.y)
        tapAtPx(save.center.x, save.center.y)
        composeRule.waitForIdle()
        composeRule.onAllNodesWithText(string(CoreUiR.string.review_folder_picker_title)).assertCountEquals(0)
        assertEquals("no action while the curtain is up", startup, handover.controller.actions)
        assertEquals("no exit while the curtain is up", 0, handover.counts.exitStarted)

        // The curtain fades, then the shell goes; the first tap reaches the review: one picker.
        handover.reveal()
        assertEquals("the shell is gone", 0, nodesIn(CurtainLayer, hasTestTag(PostScanTags.Header)).size)
        // P3-AC4 (F13): the live review peeks at page 2, and its page is where the curtain's was.
        assertSameBox("page after the reveal", curtainPage, visiblePage(ReviewLayer))
        assertTrue("no live peek beside the page", notTrayBesidePage(ReviewLayer) > MIN_PEEK_PIXELS)
        tapAtPx(folder.center.x, folder.center.y)
        composeRule.waitForIdle()
        composeRule.onAllNodesWithText(string(CoreUiR.string.review_folder_picker_title)).assertCountEquals(1)
        assertEquals("the tap only opened the picker", startup, handover.controller.actions)
    }

    /**
     * `postscan-name-clear` T5: the curtain draws the review's Clear glyph but its slot has no node, no
     * action and eats a finger's tap before and during the fade (no clear, no focus, no keyboard in
     * either layer); the name's text is laid out alike in both; after the reveal one tap clears.
     */
    @Test
    fun theCurtainsClearSlotIsInertAndTheLiveClearWorksAfterTheReveal() {
        val handover = Handover(syntheticReviewDocument(), PreparingReviewSource.Scan)
        handover.show()
        val clearLabel = string(CoreUiR.string.post_scan_name_clear)
        assertEquals("no Clear node in the curtain", 0, nodesIn(CurtainLayer, hasContentDescription(clearLabel)).size)
        assertEquals("the live review has its Clear", 1, nodesIn(ReviewLayer, hasContentDescription(clearLabel)).size)
        val card = boundsIn(CurtainLayer, hasTestTag(PostScanTags.NameCard))
        val slot = slotCentre(card)
        val actionsInSlot = nodesIn(CurtainLayer, hasClickAction()).map { it.boundsInRoot }
            .filter { it.contains(slot) && it.width < card.width - 1f }
        assertEquals("no click action in the curtain's slot", emptyList<Rect>(), actionsInSlot)
        val curtainText = nameFieldIn(CurtainLayer).textLayout()
        assertSameText("curtain and review", curtainText, nameFieldIn(ReviewLayer).textLayout())

        tapAtPx(slot.x, slot.y)
        composeRule.waitForIdle()
        assertNameUntouched("a tap on the curtain's slot", handover)

        composeRule.mainClock.autoAdvance = false
        handover.startFade()
        composeRule.mainClock.advanceTimeBy(REVIEW_HANDOFF_CLEAR_AFTER_MILLIS / 2)
        tapAtPx(slot.x, slot.y)
        // One frame, still well inside the fade, so a clear or a focus the tap caused is composed.
        composeRule.mainClock.advanceTimeByFrame()
        assertNameUntouched("a tap during the curtain's fade", handover)
        composeRule.mainClock.autoAdvance = true

        handover.reveal()
        assertSameText("across the reveal", curtainText, nameFieldIn(ReviewLayer).textLayout())
        assertSameBox("name card across the reveal", card, boundsIn(ReviewLayer, hasTestTag(PostScanTags.NameCard)))
        tapAtPx(slot.x, slot.y)
        composeRule.waitForIdle()
        assertEquals("one tap clears the live name", "", nameFieldIn(ReviewLayer).editableText())
    }

    /** T5: an empty curtain name and the populated review differ by the glyph only: same room for the text. */
    @Test
    fun anEmptyCurtainNameKeepsTheTextRoomOfThePopulatedReview() {
        val handover = Handover(syntheticReviewDocument(), PreparingReviewSource.Scan, stillName = "")
        handover.show()
        assertEquals("empty curtain name", "", nameFieldIn(CurtainLayer).editableText())
        val card = boundsIn(CurtainLayer, hasTestTag(PostScanTags.NameCard))
        val room = card.width - with(composeRule.density) { (BeamUi.space16 + BeamUi.space4 + BeamUi.minTouchTarget).toPx() }
        val curtainWidth = nameFieldIn(CurtainLayer).textLayout().layoutInput.constraints.maxWidth
        val reviewWidth = nameFieldIn(ReviewLayer).textLayout().layoutInput.constraints.maxWidth
        assertEquals("text room: empty curtain vs populated review", curtainWidth, reviewWidth)
        assertEquals("text room is the card less the start padding and the slot", room, curtainWidth.toFloat(), 1.5f)
    }

    private fun nameFieldIn(layer: String): SemanticsNode = nodesIn(layer, hasTestTag(PostScanTags.NameField)).single()

    private fun SemanticsNode.editableText(): String = config.getOrNull(SemanticsProperties.EditableText)?.text.orEmpty()

    private fun SemanticsNode.isFocused(): Boolean = config.getOrNull(SemanticsProperties.Focused) == true

    /** The Clear slot's centre: [BeamUi.space4] in from the card's end, a touch target wide, centred. */
    private fun slotCentre(card: Rect): Offset = with(composeRule.density) {
        Offset(card.right - (BeamUi.space4 + BeamUi.minTouchTarget / 2).toPx(), card.center.y)
    }

    private fun assertSameText(what: String, expected: TextLayoutResult, actual: TextLayoutResult) {
        assertEquals("$what: text room", expected.layoutInput.constraints.maxWidth, actual.layoutInput.constraints.maxWidth)
        assertEquals("$what: text size", expected.size, actual.size)
        assertEquals("$what: lines", expected.lineCount, actual.lineCount)
    }

    private fun assertNameUntouched(what: String, handover: Handover) {
        assertEquals("$what: review name", SyntheticReviewName, nameFieldIn(ReviewLayer).editableText())
        if (nodesIn(CurtainLayer, hasTestTag(PostScanTags.NameField)).isNotEmpty()) {
            assertEquals("$what: curtain name", SyntheticReviewName, nameFieldIn(CurtainLayer).editableText())
            assertFalse("$what: curtain field focused", nameFieldIn(CurtainLayer).isFocused())
        }
        assertFalse("$what: review field focused", nameFieldIn(ReviewLayer).isFocused())
        assertEquals("$what: no save", 0, handover.controller.actions.filterIsInstance<DocumentDetailAction.SavePostScanReview>().size)
        // The keyboard would open asynchronously after a focus; give it time to show.
        SystemClock.sleep(IME_SETTLE_MILLIS)
        val decor = composeRule.activity.window.decorView
        val imeVisible = composeRule.runOnUiThread { ViewCompat.getRootWindowInsets(decor)?.isVisible(WindowInsetsCompat.Type.ime()) == true }
        assertFalse("$what: keyboard shown", imeVisible)
    }

    /** F13: live-only content after the reveal may shrink the preview; nothing above it moves. */
    @Test
    fun liveOnlyContentAfterTheRevealMovesNothingAboveThePreview() {
        val handover = Handover(syntheticReviewDocument(), PreparingReviewSource.Scan)
        handover.show()
        handover.reveal()
        val header = boundsIn(ReviewLayer, hasTestTag(PostScanTags.Header))
        val preview = boundsIn(ReviewLayer, hasTestTag(PostScanTags.Preview))
        composeRule.runOnIdle {
            handover.controller.uiState.value =
                DocumentDetailUiState.Success(syntheticReviewDocument(sourceType = SOURCE_TYPE_IMPORT))
        }
        composeRule.waitUntil(WAIT_MILLIS) { nodesIn(ReviewLayer, hasTestTag(PostScanTags.ImportNote)).size == 1 }
        assertSameBox("header", header, boundsIn(ReviewLayer, hasTestTag(PostScanTags.Header)))
        val after = boundsIn(ReviewLayer, hasTestTag(PostScanTags.Preview))
        assertEquals("preview top", preview.top, after.top, 1f)
        assertTrue("the preview may only shrink: $preview -> $after", after.height <= preview.height + 1f)
    }

    @Test
    fun aScanCurtainAndItsReviewBothSayReviewScan() =
        assertHostedTitle(SOURCE_TYPE_SCAN, PreparingReviewSource.Scan, "Sprawdź skan")

    @Test
    fun aFastImportCurtainAndItsReviewBothSayReviewDocument() =
        assertHostedTitle(SOURCE_TYPE_IMPORT, PreparingReviewSource.Import, "Sprawdź dokument")

    private fun assertHostedTitle(sourceType: String, source: PreparingReviewSource, expected: String) {
        val handover = Handover(syntheticReviewDocument(sourceType = sourceType), source, Locale.forLanguageTag("pl"))
        handover.show()
        assertEquals("curtain title", expected, titleIn(CurtainLayer))
        assertEquals("review title under the curtain", expected, titleIn(ReviewLayer))
        handover.reveal()
        assertEquals("review title after the reveal", expected, titleIn(ReviewLayer))
    }

    private fun titleIn(layer: String): String {
        val node = nodesIn(layer, hasTestTag(PostScanTags.Title)).single()
        return node.textLayout().layoutInput.text.text
    }

    /** The hosted review with the shell's curtain over it, in the production order of the shell. */
    private inner class Handover(
        document: DocumentDetailUiModel,
        private val source: PreparingReviewSource,
        private val locale: Locale? = null,
        stillName: String = SyntheticReviewName
    ) {
        val controller = RecordingReviewController(document)
        val counts = ReviewHostCounts()
        private val previewViewModel = syntheticPreviewViewModel()
        private val still = syntheticHandoffPreview(stillName)
        private val ready = mutableStateOf(false)
        private val shellUp = mutableStateOf(true)

        fun show() {
            composeRule.setContent {
                val base = LocalContext.current
                val context = remember(base) { configuredContext(base, ShellConfig(locale = locale)) }
                CompositionLocalProvider(
                    LocalContext provides context,
                    LocalConfiguration provides context.resources.configuration
                ) {
                    ScannerAppTheme(themeMode = ThemeMode.LIGHT) {
                        Box(Modifier.fillMaxSize()) {
                            Box(Modifier.fillMaxSize().testTag(ReviewLayer)) {
                                HostedPostScanReview(controller, previewViewModel, counts)
                            }
                            if (shellUp.value) {
                                Box(Modifier.fillMaxSize().testTag(CurtainLayer)) {
                                    ScanFlowShell(ScanFlowStage.ReviewRouteLoading, still, "Preparing", ready.value, source)
                                }
                            }
                        }
                    }
                }
            }
            // The review's page has rendered, as when the host lifts the curtain.
            val thumbnail = configuredContext(composeRule.activity, ShellConfig(locale = locale))
                .getString(CoreUiR.string.cd_document_thumbnail)
            composeRule.waitUntil(WAIT_MILLIS) { runCatching { visiblePage(ReviewLayer, thumbnail) }.isSuccess }
            composeRule.waitForIdle()
        }

        /** The final review is ready: the curtain starts to fade (the test drives the clock). */
        fun startFade() {
            composeRule.runOnUiThread { ready.value = true }
        }

        /** The final review is ready: the curtain fades out, then the shell itself is removed. */
        fun reveal() {
            composeRule.runOnIdle { ready.value = true }
            composeRule.mainClock.advanceTimeBy(REVIEW_HANDOFF_CLEAR_AFTER_MILLIS)
            composeRule.waitForIdle()
            composeRule.runOnIdle { shellUp.value = false }
            composeRule.waitForIdle()
        }
    }

    private fun string(id: Int, vararg args: Any): String = composeRule.activity.getString(id, *args)

    private fun nodesIn(layer: String, matcher: SemanticsMatcher) =
        composeRule.onAllNodes(matcher and hasAnyAncestor(hasTestTag(layer)), useUnmergedTree = true)
            .fetchSemanticsNodes()

    private fun boundsIn(layer: String, matcher: SemanticsMatcher): Rect {
        val nodes = nodesIn(layer, matcher)
        assertEquals("one ${matcher.description} in $layer", 1, nodes.size)
        return nodes.single().boundsInRoot
    }

    /** The page on screen: the pager may compose a neighbour, clipped to nothing. */
    private fun visiblePage(layer: String, description: String = string(CoreUiR.string.cd_document_thumbnail)): Rect {
        val pages = nodesIn(layer, hasContentDescription(description))
            .map { it.boundsInRoot }
            .filter { it.width > 1f && it.height > 1f }
        assertEquals("one visible page in $layer: $pages", 1, pages.size)
        return pages.single()
    }

    /**
     * Pixels right of the page in [layer] - past its shadow, short of the container's arc - that are
     * not the container's colour (read in the page's left margin, where nothing else is drawn).
     */
    private fun notTrayBesidePage(layer: String): Int {
        val page = visiblePage(layer)
        val preview = boundsIn(layer, hasTestTag(PostScanTags.Preview))
        val pixels = composeRule.onRoot().captureToImage().toPixelMap()
        val tray = pixels[((preview.left + page.left) / 2).toInt(), page.center.y.toInt()]
        val from = page.right.toInt() + PAGE_SHADOW_MARGIN.px()
        val to = preview.right.toInt() - ARC_EDGE_PX
        return (page.top.toInt() until page.bottom.toInt() step 4).sumOf { y ->
            (from until to).count { x ->
                val pixel = pixels[x, y]
                abs(pixel.red - tray.red) + abs(pixel.green - tray.green) + abs(pixel.blue - tray.blue) > TRAY_TOLERANCE
            }
        }
    }

    private fun assertSameBox(what: String, curtain: Rect, review: Rect) {
        val edges = listOf(curtain.left to review.left, curtain.top to review.top, curtain.right to review.right, curtain.bottom to review.bottom)
        assertTrue("$what: curtain $curtain, review $review", edges.all { (c, r) -> abs(c - r) <= 1f })
    }

    /** A down and up injected into the window at ([x], [y]) px of the content view. */
    private fun tapAtPx(x: Float, y: Float) {
        val size = IntArray(2)
        composeRule.runOnUiThread {
            val content = composeRule.activity.findViewById<ViewGroup>(android.R.id.content)
            size[0] = content.width
            size[1] = content.height
        }
        physicalTap(x / size[0] to y / size[1])
    }

    /**
     * Taps at [points] (fractions of the content view) under [cover]. A cover that eats taps is also
     * tapped beside its message card, because the card's own surface blocks a tap at the centre.
     */
    private fun tapsUnder(points: List<Pair<Float, Float>> = listOf(CENTRE), cover: @Composable () -> Unit): Int {
        composeRule.runOnIdle {
            scene.cover.value = cover
            scene.taps = 0
        }
        composeRule.waitForIdle()
        points.forEach { physicalTap(it) }
        return composeRule.runOnIdle { scene.taps }
    }

    /** A down and up injected into the window at [at] (fractions of the content view), as a finger would. */
    private fun physicalTap(at: Pair<Float, Float> = CENTRE) {
        val location = IntArray(2)
        val size = IntArray(2)
        composeRule.runOnUiThread {
            val content = composeRule.activity.findViewById<ViewGroup>(android.R.id.content)
            content.getLocationOnScreen(location)
            size[0] = content.width
            size[1] = content.height
        }
        val x = location[0] + size[0] * at.first
        val y = location[1] + size[1] * at.second
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val down = SystemClock.uptimeMillis()
        listOf(MotionEvent.ACTION_DOWN to down, MotionEvent.ACTION_UP to down + 40).forEach { (action, time) ->
            val event = MotionEvent.obtain(down, time, action, x, y, 0)
            instrumentation.sendPointerSync(event)
            event.recycle()
        }
    }

    private fun syntheticPreview(): PostScanHandoffPreview {
        val bitmap = Bitmap.createBitmap(120, 170, Bitmap.Config.ARGB_8888).apply { eraseColor(android.graphics.Color.WHITE) }
        return PostScanHandoffPreview(bitmap = bitmap, pageIndex = 0, pageCount = 1, documentName = "Synthetic")
    }

    private companion object {
        const val BASE_PASS_THROUGH_TAPS = 1
        const val ReviewLayer = "handover_review"
        const val CurtainLayer = "handover_curtain"
        const val WAIT_MILLIS = 5_000L
        const val IME_SETTLE_MILLIS = 600L
        val CENTRE = 0.5f to 0.5f
        val EATING_TAPS = listOf(CENTRE, 0.08f to 0.92f)

        /** Beside the page: past its shadow, short of the arc, and how far a pixel may be off the tray. */
        val PAGE_SHADOW_MARGIN = 16.dp
        const val ARC_EDGE_PX = 8
        const val TRAY_TOLERANCE = 12f / 255f
        const val MIN_PEEK_PIXELS = 200

        /** 1/255 per channel, plus float rounding. */
        const val CHANNEL_TOLERANCE = 1.5f / 255f
    }
}

/** A clickable page under one cover, in the given theme, width, font scale and language. */
internal class CoverScene {
    var mode: ThemeMode = ThemeMode.LIGHT
    val config = mutableStateOf(ShellConfig())
    val cover = mutableStateOf<@Composable () -> Unit>({})
    var taps = 0

    @Composable
    fun Content() {
        val base = LocalContext.current
        val current = config.value
        val context = remember(base, current) { configuredContext(base, current) }
        CompositionLocalProvider(
            LocalContext provides context,
            LocalConfiguration provides context.resources.configuration,
            LocalDensity provides Density(context)
        ) {
            ScannerAppTheme(themeMode = mode) {
                val width = current.width
                // A width wider than the window still lays out at that width, from the start edge.
                val outer = if (width == null) Modifier.fillMaxSize() else Modifier.fillMaxSize().wrapContentWidth(Alignment.Start, unbounded = true)
                Box(outer) {
                    Box((if (width == null) Modifier.fillMaxSize() else Modifier.width(width).fillMaxHeight()).testTag(CoverViewportTag)) {
                        Box(Modifier.fillMaxSize().background(CoverPageColor).clickable { taps++ })
                        cover.value()
                    }
                }
            }
        }
    }
}

internal const val CoverViewportTag = "cover_viewport"
internal val CoverPageColor = Color(0xFF7A1FA2)
