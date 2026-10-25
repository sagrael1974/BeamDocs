package com.rafaelpaula.beamdocs.documents.ui.detail

import android.content.Context
import android.content.ContextWrapper
import android.content.res.Configuration
import android.content.res.Resources
import androidx.activity.ComponentActivity
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ComposableTarget
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.core.ui.theme.ScannerAppTheme
import com.rafaelpaula.beamdocs.documents.domain.model.OcrStatus
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentDetailUiModel
import com.rafaelpaula.beamdocs.documents.ui.detail.components.DetailWorkspaceLayout
import com.rafaelpaula.beamdocs.documents.ui.detail.components.ProvideDetailLayoutMetrics
import com.rafaelpaula.beamdocs.documents.ui.detail.components.DetailEditorToolbarTag
import com.rafaelpaula.beamdocs.documents.ui.detail.components.DetailWorkspaceTestTags
import com.rafaelpaula.beamdocs.documents.ui.detail.components.rememberDetailWorkspaceLayout
import com.rafaelpaula.beamdocs.documents.ui.detail.content.DocumentDetailContentActions
import com.rafaelpaula.beamdocs.documents.ui.detail.content.DocumentDetailContentCallbacks
import com.rafaelpaula.beamdocs.documents.ui.detail.content.DocumentDetailContentHolders
import com.rafaelpaula.beamdocs.documents.ui.detail.content.DocumentDetailContentState
import com.rafaelpaula.beamdocs.documents.ui.detail.content.DocumentDetailSuccessContent
import com.rafaelpaula.beamdocs.documents.ui.detail.content.rememberInPlaceSigningSession
import com.rafaelpaula.beamdocs.documents.ui.viewer.rememberDocumentViewerState
import com.rafaelpaula.beamdocs.pdf.ui.viewer.PdfViewerUiState
import com.rafaelpaula.beamdocs.signing.ui.InPlaceSigningSession
import com.rafaelpaula.beamdocs.signing.ui.InPlaceSigningUi
import com.rafaelpaula.beamdocs.signing.ui.SelectionToolbarMode
import com.rafaelpaula.beamdocs.signing.ui.LocalInPlaceSigningUi
import com.rafaelpaula.beamdocs.signing.ui.SigningAddKind
import java.util.Locale
import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.Parameterized

/**
 * The loaded Detail content in a phone-landscape window: the dock sits beside the
 * page, every action stays reachable in Polish and German up to 200 % text even
 * when the column is shorter than the dock, and starting to sign never resizes
 * the page. Portrait keeps the stacked layout.
 *
 * The scene draws at density 1 so a 919 dp landscape window fits the test
 * activity in either orientation; the window itself is the configuration the
 * layout reads, not the device's. The real navigation-bar inset is still applied
 * in pixels, which at density 1 makes the scene shorter than the phone, never
 * taller. The signing UI is a stand-in whose bar height each test chooses.
 */
@RunWith(Parameterized::class)
class DetailLandscapeWorkspaceInstrumentedTest(
    private val languageTag: String,
    private val fontScale: Float,
    private val contentHeightDp: Int
) {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private lateinit var holders: DocumentDetailContentHolders
    private lateinit var workspaceLayout: DetailWorkspaceLayout
    private var pdfState by mutableStateOf(PdfViewerUiState(pageCount = 1))

    private val locale: Locale get() = Locale.forLanguageTag(languageTag)

    private fun string(id: Int): String =
        localizedContext(composeRule.activity, locale).getString(id)

    private val case: String get() = "$languageTag ${fontScale}x ${contentHeightDp}dp"

    @Test
    fun theDockSitsBesideThePageAndThePageKeepsTheHeight() {
        setScene(LandscapeWidthDp, LandscapeHeightDp)

        val preview = bounds(DetailWorkspaceTestTags.Preview)
        val column = bounds(DetailWorkspaceTestTags.SideColumn)

        assertTrue("$case: page ${preview.right} runs into the column ${column.left}", preview.right <= column.left + 1f)
        assertEquals("$case: column width", workspaceLayout.sideColumnWidth.value, column.width, 1f)
        assertTrue(
            "$case: column ${column.width} outside [preferred, half the window]",
            column.width >= BeamUi.sidePanePreferredWidth.value - 1f && column.width <= LandscapeWidthDp / 2f + 1f
        )
        assertEquals("$case: the page takes the column's full height", column.height, preview.height, 1f)
        if (fontScale == 1f) {
            // Portrait holds the four actions on one row; the column must not cost
            // a second row at the default text size.
            val tops = railDescriptions().map { description ->
                composeRule.onNode(hasContentDescription(description) and hasClickAction())
                    .fetchSemanticsNode()
                    .boundsInRoot
                    .top
            }
            assertTrue("$case: rail rows at $tops", tops.all { abs(it - tops.first()) <= 1f })
        }
    }

    @Test
    fun everyActionStaysReachable() {
        setScene(LandscapeWidthDp, LandscapeHeightDp)
        val column = composeRule.onNodeWithTag(DetailWorkspaceTestTags.SideColumn).getUnclippedBoundsInRoot()

        actionDescriptions().forEach { description ->
            val action = composeRule.onNode(hasContentDescription(description) and hasClickAction())
            scrollIntoViewIfScrollable(action)
            action.assertIsDisplayed().assertIsEnabled()
            // Unclipped: a clipped rectangle always fits its parent, which is exactly
            // how an action pushed past the column's edge would hide.
            val bounds = action.getUnclippedBoundsInRoot()
            assertTrue(
                "$case: $description at $bounds is not wholly inside the column $column",
                bounds.top >= column.top - 1.dp && bounds.bottom <= column.bottom + 1.dp &&
                    bounds.left >= column.left - 1.dp && bounds.right <= column.right + 1.dp
            )
        }
        // A column that cannot scroll squeezes the dock instead of pushing it out:
        // everything stays inside, but the targets shrink and the labels are cut.
        // The scene draws at density 1, so layout pixels are dp here.
        railDescriptions().forEach { description ->
            val height = composeRule.onNode(hasContentDescription(description) and hasClickAction())
                .fetchSemanticsNode()
                .size
                .height
            assertTrue(
                "$case: $description is $height dp tall, under the touch target",
                height >= BeamUi.minTouchTarget.value
            )
        }
        railLabels().forEach { label ->
            val node = composeRule.onNodeWithText(label, useUnmergedTree = true)
            scrollIntoViewIfScrollable(node)
            assertNull("$case: label $label", node.cutDescription())
        }
    }

    @Test
    fun anOverflowingColumnShowsTheWholeRailWithoutScrolling() {
        setScene(LandscapeWidthDp, LandscapeHeightDp)
        val column = composeRule.onNodeWithTag(DetailWorkspaceTestTags.SideColumn).getUnclippedBoundsInRoot()

        // No scrolling here: this is what the column shows when it opens. The rail is
        // whole whenever it fits the column at all; a rail taller than the column
        // itself (two rows at 2x in the 220 dp scene) keeps its bottom row whole, and
        // the top is what is cut. Either way the column is showing its end.
        val actions = railDescriptions().map { description ->
            description to composeRule.onNode(hasContentDescription(description) and hasClickAction())
                .getUnclippedBoundsInRoot()
        }
        val railTop = actions.minOf { (_, bounds) -> bounds.top }
        val railBottom = actions.maxOf { (_, bounds) -> bounds.bottom }
        val railFitsColumn = railBottom - railTop <= column.bottom - column.top
        val mustBeWhole = if (railFitsColumn) {
            actions
        } else {
            actions.filter { (_, bounds) -> abs((bounds.bottom - railBottom).value) <= 1f }
        }
        mustBeWhole.forEach { (description, bounds) ->
            assertTrue(
                "$case: $description at $bounds is cut by the column $column (rail fits: $railFitsColumn)",
                bounds.top >= column.top - 1.dp && bounds.bottom <= column.bottom + 1.dp
            )
        }
    }

    @Test
    fun signingDoesNotResizeThePage() {
        setScene(LandscapeWidthDp, LandscapeHeightDp)
        val previewBefore = bounds(DetailWorkspaceTestTags.Preview)
        val columnBefore = composeRule.onAllNodesWithTag(DetailWorkspaceTestTags.SideColumn)
            .fetchSemanticsNodes()
            .singleOrNull()
            ?.boundsInRoot

        composeRule.runOnIdle { holders.signing.signingMode = true }
        composeRule.waitForIdle()

        // The page first: it is the promise, and it must hold before anything about the column.
        assertSameRect("$case: page", previewBefore, bounds(DetailWorkspaceTestTags.Preview))
        assertNotNull("$case: no column beside the page", columnBefore)
        val signingBar = composeRule.onNodeWithText(FakeSigningBarLabel)
        scrollIntoViewIfScrollable(signingBar)
        signingBar.assertIsDisplayed()
        assertSameRect("$case: column", columnBefore!!, bounds(DetailWorkspaceTestTags.SideColumn))
    }

    @Test
    fun theSigningBarBesideThePageKeepsItsOwnHeight() {
        setScene(LandscapeWidthDp, LandscapeHeightDp, signingUi = ShortSigningUi)

        composeRule.runOnIdle { holders.signing.signingMode = true }
        composeRule.waitForIdle()

        // Stacked, the host stretches the bar to the dock's height so the page keeps
        // its size. Beside the page that reserve would only push the buttons away.
        val height = composeRule.onNodeWithTag(FakeSigningBarTag).fetchSemanticsNode().size.height
        assertEquals("$case: signing bar height", ShortSigningBarHeight.value, height.toFloat(), 1f)
    }

    /**
     * The editor used to open on the signature source sheet whenever the document had
     * no signature yet, and dismissing it left editing. Now it opens on the document:
     * no sheet, the tools in place of the rail, and nothing over a page without elements.
     */
    @Test
    fun editingWithoutASignatureOpensOnTheDocument() {
        setScene(PortraitWidthDp, PortraitHeightDp, heightDp = PortraitContentHeightDp, signingUi = EmptySigningUi)

        composeRule.runOnIdle { holders.signing.signingMode = true }
        composeRule.waitForIdle()

        composeRule.runOnIdle { assertFalse("$case: sheet open on entry", holders.signing.showSignatureSources) }
        composeRule.onNodeWithTag(FakeSigningBarTag).assertExists()
        toolLabels().forEach { label ->
            composeRule.onNodeWithText(label, useUnmergedTree = true).assertExists()
        }
        railDescriptions().forEach { description ->
            composeRule.onAllNodes(hasContentDescription(description) and hasClickAction())
                .assertCountEquals(0)
        }
        assertEquals("$case: controls over a page without elements", 0, pageControlCount())
    }

    @Test
    fun theSignatureToolOpensTheSourceSheet() {
        setScene(PortraitWidthDp, PortraitHeightDp, heightDp = PortraitContentHeightDp, signingUi = EmptySigningUi)
        composeRule.runOnIdle { holders.signing.signingMode = true }
        composeRule.waitForIdle()

        val signature = composeRule.onNode(
            hasContentDescription(string(R.string.fill_sign_tool_signature)) and hasClickAction()
        )
        scrollIntoViewIfScrollable(signature)
        signature.performClick()

        composeRule.runOnIdle { assertTrue("$case: Signature did not open the sheet", holders.signing.showSignatureSources) }
    }

    @Test
    fun portraitKeepsTheStackedLayout() {
        setScene(PortraitWidthDp, PortraitHeightDp, heightDp = PortraitContentHeightDp)

        composeRule.onNodeWithTag(DetailWorkspaceTestTags.SideColumn).assertDoesNotExist()
        val preview = bounds(DetailWorkspaceTestTags.Preview)
        actionDescriptions().forEach { description ->
            val action = composeRule.onNode(hasContentDescription(description) and hasClickAction())
                .assertIsDisplayed()
                .fetchSemanticsNode()
                .boundsInRoot
            assertTrue("$case: $description sits under the page", action.top >= preview.bottom - 1f)
        }
    }

    @Test
    fun signingOnAnEarlierPageAddsNothingOverTheLandscapePage() {
        assertSigningOnAnEarlierPageAddsNothingOverThePage(LandscapeWidthDp, LandscapeHeightDp, contentHeightDp)
    }

    @Test
    fun signingOnAnEarlierPageAddsNothingOverThePortraitPage() {
        assertSigningOnAnEarlierPageAddsNothingOverThePage(PortraitWidthDp, PortraitHeightDp, PortraitContentHeightDp)
    }

    /**
     * Signing before the last page used to float a jump-to-last-page button over the
     * page, where the signature goes (removed by Rafael, 2026-09-14), and a corner
     * icon to change the signature read as a "signed" badge (moved onto the
     * signature's handle, 2026-10-16). Nothing but that handle and the selected
     * element's own toolbar (plan 2.4) sits over any page.
     */
    private fun assertSigningOnAnEarlierPageAddsNothingOverThePage(
        windowWidthDp: Int,
        windowHeightDp: Int,
        heightDp: Int
    ) {
        pdfState = PdfViewerUiState(pageCount = MultiPageCount, visiblePage = MultiPageCount - 1)
        setScene(windowWidthDp, windowHeightDp, heightDp = heightDp)
        composeRule.runOnIdle { holders.signing.signingMode = true }
        composeRule.waitForIdle()
        assertEquals("$case: controls besides the handle over the last page", 0, strayPageControlCount())

        composeRule.runOnIdle { pdfState = pdfState.copy(visiblePage = 0) }
        composeRule.waitForIdle()

        assertEquals("$case: controls besides the handle over the first of $MultiPageCount pages", 0, strayPageControlCount())
    }

    private fun strayPageControlCount(): Int =
        composeRule.onAllNodes(
            hasClickAction() and hasAnyAncestor(hasTestTag(DetailWorkspaceTestTags.Preview)) and
                !hasTestTag(FakeSignatureHandleTag) and !hasTestTag(FakeChangeTag)
        ).fetchSemanticsNodes().size

    /**
     * Beside the landscape page, narrower than the element toolbar, the column carries it docked
     * and nothing floats over the page; upright, it floats over the preview (A065 QA 2026-10-25).
     */
    @Test
    fun theElementToolbarDocksInTheColumnBesideTheLandscapePageAndFloatsUpright() {
        setScene(LandscapeWidthDp, LandscapeHeightDp)
        composeRule.runOnIdle { holders.signing.signingMode = true }
        composeRule.waitForIdle()
        // Unclipped: the tall stand-in bar scrolls the column, which may hide the toolbar's row.
        val column = composeRule.onNodeWithTag(DetailWorkspaceTestTags.SideColumn).getUnclippedBoundsInRoot()
        val docked = composeRule.onNodeWithTag(FakeDockedToolbarTag).getUnclippedBoundsInRoot()
        assertTrue(
            "$case: docked toolbar $docked outside the column $column",
            docked.left.value >= column.left.value - 0.5f && docked.right.value <= column.right.value + 0.5f
        )
        composeRule.onNodeWithTag(FakeFloatingToolbarTag).assertDoesNotExist()
    }

    /**
     * Beside the page the editor's Grafit bar is a card clear of the page's tray and level with
     * its bottom; full-bleed it ran square into the tray and ended below it (A065 QA 2026-10-25).
     */
    @Test
    fun besideThePageTheEditorBarIsACardClearOfThePageAndLevelWithIt() {
        setScene(LandscapeWidthDp, LandscapeHeightDp, signingUi = ShortSigningUi)
        composeRule.runOnIdle { holders.signing.signingMode = true }
        composeRule.waitForIdle()
        val preview = composeRule.onNodeWithTag(DetailWorkspaceTestTags.Preview).getUnclippedBoundsInRoot()
        val bar = composeRule.onNodeWithTag(DetailEditorToolbarTag).getUnclippedBoundsInRoot()
        // The preview's own bounds include its bottom padding; its tray ends that much higher.
        val trayBottom = preview.bottom.value - BeamUi.space12.value
        assertTrue(
            "$case: bar starts at ${bar.left}, page ends at ${preview.right}",
            bar.left.value >= preview.right.value + BeamUi.space12.value - 0.5f
        )
        assertEquals("$case: bar bottom vs tray bottom", trayBottom, bar.bottom.value, 1f)
    }

    @Test
    fun uprightTheElementToolbarFloatsOverThePreview() {
        setScene(PortraitWidthDp, PortraitHeightDp, heightDp = PortraitContentHeightDp)
        composeRule.runOnIdle { holders.signing.signingMode = true }
        composeRule.waitForIdle()
        val preview = bounds(DetailWorkspaceTestTags.Preview)
        assertTrue("$case: floating toolbar off the preview", preview.contains(bounds(FakeFloatingToolbarTag).center))
        composeRule.onNodeWithTag(FakeDockedToolbarTag).assertDoesNotExist()
    }

    @Test
    fun changeInTheSelectionToolbarReopensTheSourceSheet() {
        setScene(PortraitWidthDp, PortraitHeightDp, heightDp = PortraitContentHeightDp)
        composeRule.runOnIdle { holders.signing.signingMode = true }
        composeRule.waitForIdle()
        composeRule.runOnIdle { assertFalse("$case: sheet open with a signature placed", holders.signing.showSignatureSources) }

        val change = composeRule.onNodeWithTag(FakeChangeTag)
        scrollIntoViewIfScrollable(change)
        change.performClick()

        composeRule.runOnIdle { assertTrue("$case: Change did not reopen the sheet", holders.signing.showSignatureSources) }
    }

    private fun pageControlCount(): Int =
        composeRule.onAllNodes(hasClickAction() and hasAnyAncestor(hasTestTag(DetailWorkspaceTestTags.Preview)))
            .fetchSemanticsNodes()
            .size

    private fun setScene(
        windowWidthDp: Int,
        windowHeightDp: Int,
        heightDp: Int = contentHeightDp,
        signingUi: InPlaceSigningUi = TallSigningUi
    ) {
        composeRule.setContent {
            ScannerAppTheme {
                val baseContext = LocalContext.current
                val context = remember(baseContext) { localizedContext(baseContext, locale) }
                val configuration = remember(context) {
                    Configuration(context.resources.configuration).apply {
                        screenWidthDp = windowWidthDp
                        screenHeightDp = windowHeightDp
                        orientation = if (windowWidthDp > windowHeightDp) {
                            Configuration.ORIENTATION_LANDSCAPE
                        } else {
                            Configuration.ORIENTATION_PORTRAIT
                        }
                    }
                }
                val viewerState = rememberDocumentViewerState()
                val sceneHolders = remember {
                    DocumentDetailContentHolders(
                        viewerState = viewerState,
                        signing = DocumentDetailSigningState(),
                        overlays = DocumentDetailOverlayState(),
                        snackbarHostState = SnackbarHostState()
                    )
                }
                holders = sceneHolders
                CompositionLocalProvider(
                    LocalContext provides context,
                    LocalConfiguration provides configuration,
                    LocalResources provides context.resources,
                    LocalDensity provides Density(density = 1f, fontScale = fontScale),
                    LocalInPlaceSigningUi provides signingUi
                ) {
                    ProvideDetailLayoutMetrics {
                        workspaceLayout = rememberDetailWorkspaceLayout()
                        Box(modifier = Modifier.size(width = windowWidthDp.dp, height = heightDp.dp)) {
                            DetailScene(sceneHolders)
                        }
                    }
                }
            }
        }
        composeRule.waitForIdle()
    }

    /** The screen's part: it holds the session and hands it to the content in the holders. */
    @Composable
    private fun DetailScene(sceneHolders: DocumentDetailContentHolders) {
        val session = rememberInPlaceSigningSession(
            documentId = 1L,
            visiblePage = pdfState.visiblePage,
            signing = sceneHolders.signing,
            signingUi = LocalInPlaceSigningUi.current,
            snackbarHostState = sceneHolders.snackbarHostState,
            onRevisionSaved = {}
        )
        DocumentDetailSuccessContent(
            state = DocumentDetailContentState(
                document = DocumentDetailUiModel(
                    id = 1L,
                    fileName = "Synthetic.pdf",
                    displayName = "Synthetic",
                    formattedDate = "14 Sep 2026, 12:00",
                    pageCount = 1,
                    thumbnailUri = null,
                    fileUri = "",
                    ocrStatus = OcrStatus.DONE,
                    extractedText = null
                ),
                previewPdfState = pdfState,
                ocrText = null,
                isPreparingShare = false,
                isSmartSuggestionHandled = true,
                detailChromeVisible = true,
                detailChromeAlpha = 1f
            ),
            holders = DocumentDetailContentHolders(
                viewerState = sceneHolders.viewerState,
                signing = sceneHolders.signing,
                overlays = sceneHolders.overlays,
                snackbarHostState = sceneHolders.snackbarHostState,
                signingSession = session
            ),
            callbacks = DocumentDetailContentCallbacks(
                onVisiblePageChanged = { _, _ -> },
                onPageNeedsRender = { _, _ -> },
                onRetryPage = { _, _ -> },
                onPdfFirstPageRendered = {},
                onPreviewPanelFirstDraw = {},
                onControlPanelFirstDraw = {}
            ),
            actions = DocumentDetailContentActions(
                onSharePress = {},
                onRevisionSaved = {},
                onAction = {}
            )
        )
    }

    /** The OCR row and the four rail actions, by the descriptions they announce. */
    private fun actionDescriptions(): List<String> = listOf(
        string(R.string.ocr_text_show),
        string(R.string.cd_share_document),
        string(R.string.fill_sign_title),
        string(R.string.post_scan_action_add_reminder),
        string(R.string.post_scan_more_actions)
    )

    private fun railDescriptions(): List<String> = actionDescriptions().drop(1)

    /** The editor's tools, by the labels it shows. */
    private fun toolLabels(): List<String> = listOf(
        string(R.string.stamp_menu_text),
        string(R.string.stamp_menu_date),
        string(R.string.fill_sign_tool_check),
        string(R.string.fill_sign_tool_signature)
    )

    private fun railLabels(): List<String> = listOf(
        string(R.string.post_scan_action_share),
        string(R.string.fill_sign_action_short),
        string(R.string.post_scan_action_add_reminder),
        string(R.string.post_scan_action_more)
    )

    private fun bounds(tag: String): Rect =
        composeRule.onNodeWithTag(tag).fetchSemanticsNode().boundsInRoot

    private fun assertSameRect(message: String, expected: Rect, actual: Rect) {
        val drift = listOf(
            expected.left - actual.left,
            expected.top - actual.top,
            expected.width - actual.width,
            expected.height - actual.height
        ).maxOf { abs(it) }
        assertTrue("$message moved from $expected to $actual", drift <= 1f)
    }

    /**
     * Scrolls the node's container when there is one. A dock that fits needs no
     * scroll container, and reachability must not depend on having one.
     */
    private fun scrollIntoViewIfScrollable(node: SemanticsNodeInteraction) {
        try {
            node.performScrollTo()
        } catch (error: AssertionError) {
            if (error.message?.contains("Scroll SemanticsAction") != true) throw error
        }
    }

    /** Null when the whole text fits; otherwise which line is cut and how. */
    private fun SemanticsNodeInteraction.cutDescription(): String? {
        val layouts = mutableListOf<TextLayoutResult>()
        fetchSemanticsNode().config[SemanticsActions.GetTextLayoutResult].action?.invoke(layouts)
        val layout = layouts.firstOrNull() ?: return "no text layout"
        val cutLine = (0 until layout.lineCount).firstOrNull { line ->
            layout.isLineEllipsized(line) ||
                layout.getLineRight(line) - layout.getLineLeft(line) > layout.size.width + 1f
        }
        if (cutLine == null && !layout.didOverflowHeight) return null
        return "line $cutLine of ${layout.lineCount}, height overflow ${layout.didOverflowHeight}"
    }

    /** [hasSignature] decides whether the fake overlay draws a signature handle. */
    private class FakeSession(val hasSignature: Boolean) : InPlaceSigningSession {
        override val isLoading: Boolean = false
        override val isUnavailable: Boolean = false
        override val canSave: Boolean = false
        override val isSaving: Boolean = false
        override val canAddElement: Boolean = true
        override fun onPageChanged(pageIndex: Int) = Unit
        override val armedTool: SigningAddKind? = null
        override val isEditingText: Boolean = false
        override fun armTool(kind: SigningAddKind) = Unit
        override fun save() = Unit
        override fun close() = Unit
    }

    /** A signing surface whose bar is exactly [barHeight] tall unless the host stretches it. */
    private class FakeSigningUi(
        private val barHeight: Dp,
        private val session: InPlaceSigningSession = FakeSession(hasSignature = true)
    ) : InPlaceSigningUi {
        @Composable
        @ComposableTarget("androidx.compose.ui.UiComposable")
        override fun rememberSession(
            documentId: Long,
            currentPageIndex: Int?,
            snackbarHostState: SnackbarHostState,
            onExit: () -> Unit,
            onRevisionSaved: (Long) -> Unit
        ): InPlaceSigningSession = session

        @Composable
        @ComposableTarget("androidx.compose.ui.UiComposable")
        override fun PageOverlay(session: InPlaceSigningSession, pageIndex: Int, scale: Float) {
            // Stands in for the signature itself, the only touchable thing over the page.
            if ((session as FakeSession).hasSignature) {
                Box(modifier = Modifier.size(48.dp).testTag(FakeSignatureHandleTag).clickable {})
            }
        }

        @Composable
        @ComposableTarget("androidx.compose.ui.UiComposable")
        override fun SourceSheetContent(session: InPlaceSigningSession, onSourceChosen: () -> Unit, modifier: Modifier) =
            Unit

        @Composable
        @ComposableTarget("androidx.compose.ui.UiComposable")
        override fun SelectionToolbar(
            session: InPlaceSigningSession,
            mode: SelectionToolbarMode,
            onChangeSignature: () -> Unit,
            modifier: Modifier
        ) {
            // Stands in for the selected signature's Change in its toolbar, over the page or docked.
            if ((session as FakeSession).hasSignature) {
                val tag = if (mode == SelectionToolbarMode.Docked) FakeDockedToolbarTag else FakeFloatingToolbarTag
                Box(modifier = modifier.testTag(tag)) {
                    Box(modifier = Modifier.size(48.dp).testTag(FakeChangeTag).clickable(onClick = onChangeSignature))
                }
            }
        }

        @Composable
        @ComposableTarget("androidx.compose.ui.UiComposable")
        override fun ContextRow(session: InPlaceSigningSession, modifier: Modifier) {
            // The host's modifier comes first, so a reserve it adds still wins over the bar's own height.
            Box(modifier = modifier.testTag(FakeSigningBarTag).height(barHeight)) {
                Text(FakeSigningBarLabel)
            }
        }
    }

    companion object {
        /** A065 in landscape; the content height below it is what the scaffold leaves. */
        private const val LandscapeWidthDp = 919
        private const val LandscapeHeightDp = 411
        private const val PortraitWidthDp = 411
        private const val PortraitHeightDp = 919
        private const val PortraitContentHeightDp = 780
        private const val MultiPageCount = 3
        private const val FakeSigningBarLabel = "Synthetic signing bar"
        private const val FakeSigningBarTag = "synthetic_signing_bar"
        private const val FakeSignatureHandleTag = "synthetic_signature_handle"
        private const val FakeChangeTag = "synthetic_signature_change"
        private const val FakeFloatingToolbarTag = "synthetic_floating_toolbar"
        private const val FakeDockedToolbarTag = "synthetic_docked_toolbar"

        /** Far taller than the column: the worst case for the page size. */
        private val TallSigningUi = FakeSigningUi(barHeight = 400.dp)

        /** Shorter than the dock's reserve, so a stretched bar is visible. */
        private val ShortSigningBarHeight = 40.dp
        private val ShortSigningUi = FakeSigningUi(barHeight = ShortSigningBarHeight)

        /** Editing a document that has no signature yet. */
        private val EmptySigningUi = FakeSigningUi(
            barHeight = ShortSigningBarHeight,
            session = FakeSession(hasSignature = false)
        )

        @JvmStatic
        @Parameterized.Parameters(name = "{0} {1}x {2}dp")
        fun cases(): List<Array<Any>> =
            listOf("pl", "de", "en").flatMap { tag ->
                listOf(1f, 1.5f, 2f).flatMap { scale ->
                    // 280 dp is what A065 leaves under the top bar; 220 dp is tighter
                    // than any phone and overflows the dock at a large text scale.
                    listOf(280, 220).map { height -> arrayOf<Any>(tag, scale, height) }
                }
            }

        private fun localizedContext(base: Context, locale: Locale): Context {
            val configuration = Configuration(base.resources.configuration).apply { setLocale(locale) }
            val localized: Resources = base.createConfigurationContext(configuration).resources
            return object : ContextWrapper(base) {
                override fun getResources(): Resources = localized
            }
        }
    }
}
