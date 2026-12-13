package com.rafaelpaula.beamdocs.documents.ui.postscan.content

import android.graphics.Bitmap
import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.FontScale
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.WindowSize
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.test.then
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.theme.BeamColors
import com.rafaelpaula.beamdocs.core.ui.theme.BeamPalette
import com.rafaelpaula.beamdocs.core.ui.theme.BeamScreen
import com.rafaelpaula.beamdocs.core.ui.theme.BeamScreenTheme
import com.rafaelpaula.beamdocs.core.ui.theme.ScannerAppTheme
import com.rafaelpaula.beamdocs.documents.domain.model.SOURCE_TYPE_SCAN
import com.rafaelpaula.beamdocs.documents.domain.ocr.OcrStatus
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentDetailUiModel
import com.rafaelpaula.beamdocs.documents.ui.postscan.components.PostScanDocumentInfo
import com.rafaelpaula.beamdocs.documents.ui.postscan.components.PostScanReviewHeader
import com.rafaelpaula.beamdocs.documents.ui.postscan.components.PostScanReviewLayoutMode
import com.rafaelpaula.beamdocs.documents.ui.postscan.components.PostScanReviewTestTags
import com.rafaelpaula.beamdocs.documents.ui.postscan.components.PostScanSmartReviewCard
import com.rafaelpaula.beamdocs.documents.ui.postscan.components.PostScanSmartStripRole
import com.rafaelpaula.beamdocs.documents.ui.postscan.components.PostScanTwoPaneFormPaneTag
import com.rafaelpaula.beamdocs.documents.ui.postscan.components.postScanReviewLayoutModeFor
import com.rafaelpaula.beamdocs.documents.ui.postscan.postScanHandoffViewerState
import com.rafaelpaula.beamdocs.pdf.ui.viewer.PdfViewerPageSlot
import com.rafaelpaula.beamdocs.pdf.ui.viewer.PdfWorkspaceCallbacks
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/**
 * P4-AC2 (D1): the review in a 914 x 411 dp window (`DeviceConfigurationOverride.WindowSize`, which
 * also sets the configuration's screen size the mode reads; the emulator itself is not changed).
 * At 100 % two panes, and before any gesture the name card, the folder card, Discard and Save are
 * whole on screen and the preview pane holds the whole page. At 150 % and 200 % the mode is the one
 * B7 gives for the measured header and bar; with two panes the name and folder are reached by
 * swiping inside the form pane, and the actions stay whole and unclipped.
 */
class PostScanReviewLowWindowInstrumentedTest {

    @get:Rule val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val fontScale = mutableFloatStateOf(1f)
    private lateinit var palette: BeamPalette
    private lateinit var forced: Density

    @Test
    fun at100PercentEverythingIsVisibleAtEntryInTwoPanes() {
        show(1f)
        assertEquals("mode", PostScanReviewLayoutMode.TwoPane, shownMode())
        val root = tag(HOST)
        val bar = tag(PostScanReviewTestTags.SaveBar)
        listOf(PostScanReviewTestTags.NameCard, PostScanReviewTestTags.FolderCard).forEach {
            assertInside(it, Rect(root.left, root.top, root.right, bar.top), tag(it, unmerged = true))
        }
        listOf(PostScanReviewTestTags.DiscardAction, PostScanReviewTestTags.SaveAction).forEach {
            assertInside(it, bar, tag(it))
        }
        assertInside("whole page in the preview pane", tag(PostScanReviewTestTags.Preview), visiblePage())
        assertTrue("the form pane is beside the preview", tag(PostScanReviewTestTags.Preview).right <= tag(PostScanReviewTestTags.NameCard, unmerged = true).left)
        // Rafael 2026-12-13 „Bez linii”: in two panes the bar has no top divider, its top edge is page background.
        assertTrue("divider and background differ", !close(palette.divider, palette.bg))
        val pixels = composeRule.onRoot().captureToImage().toPixelMap()
        val edge = pixels[(bar.left + bar.width / 2).toInt(), bar.top.toInt()]
        assertTrue("no divider on the two-pane bar: $edge", close(edge, palette.bg))
    }

    @Test
    fun at150PercentTheFormPaneScrollsAndTheActionsStay() = assertLargeText(1.5f)

    @Test
    fun at200PercentTheFormPaneScrollsAndTheActionsStay() = assertLargeText(2f)

    private fun assertLargeText(scale: Float) {
        show(scale)
        val root = tag(HOST)
        val header = tag(PostScanReviewTestTags.Header)
        val bar = tag(PostScanReviewTestTags.SaveBar)
        val expected = postScanReviewLayoutModeFor(
            windowWidth = WINDOW.width,
            windowHeight = WINDOW.height,
            bodyHeight = dp(root.bottom - header.bottom),
            actionBarHeight = dp(bar.height)
        )
        assertEquals("$scale: B7 for the measured header and bar", expected, shownMode())
        if (expected != PostScanReviewLayoutMode.TwoPane) return
        val viewport = Rect(tag(PostScanTwoPaneFormPaneTag).left, header.bottom, root.right, bar.top)
        listOf(PostScanReviewTestTags.NameCard, PostScanReviewTestTags.FolderCard).forEach { card ->
            repeat(MAX_SWIPES) {
                if (!inside(viewport, tag(card, unmerged = true))) {
                    composeRule.onNode(hasTestTag(PostScanTwoPaneFormPaneTag)).performTouchInput { swipeUp() }
                    composeRule.waitForIdle()
                }
            }
            assertInside("$scale $card reached by scrolling the form pane", viewport, tag(card, unmerged = true))
            assertBarWhole(scale, root)
        }
    }

    private fun assertBarWhole(scale: Float, root: Rect) {
        val bar = tag(PostScanReviewTestTags.SaveBar)
        assertInside("$scale bar on screen", root, bar)
        listOf(
            PostScanReviewTestTags.DiscardAction to R.string.post_scan_action_discard,
            PostScanReviewTestTags.SaveAction to R.string.post_scan_save
        ).forEach { (action, label) ->
            val button = tag(action)
            assertInside("$scale $action", bar, button)
            val text = composeRule.onNode(
                hasAnyAncestor(hasTestTag(action)) and androidx.compose.ui.test.hasText(string(label)),
                useUnmergedTree = true
            ).boundsPx()
            assertInside("$scale $action label not clipped", button, text)
        }
    }

    private fun shownMode(): PostScanReviewLayoutMode =
        if (composeRule.onAllNodes(hasTestTag(PostScanTwoPaneFormPaneTag)).fetchSemanticsNodes().size == 1) {
            PostScanReviewLayoutMode.TwoPane
        } else {
            PostScanReviewLayoutMode.SingleColumn
        }

    private fun show(scale: Float) {
        fontScale.floatValue = scale
        composeRule.setContent {
            DeviceConfigurationOverride(
                DeviceConfigurationOverride.FontScale(fontScale.floatValue) then
                    DeviceConfigurationOverride.WindowSize(WINDOW)
            ) {
                ScannerAppTheme {
                    BeamScreenTheme(BeamScreen.PostScan) {
                        forced = LocalDensity.current
                        palette = BeamColors.current
                        Column(Modifier.fillMaxSize().testTag(HOST).background(BeamColors.current.bg)) {
                            PostScanReviewHeader(title = string(R.string.post_scan_review_scan_title), onBack = {})
                            Box(Modifier.weight(1f)) {
                                PostScanReviewFormColumn(
                                    state = formState(),
                                    actions = PostScanReviewFormActions(
                                        onOpenSmartSheet = {},
                                        onNameChange = {},
                                        onFolderClick = {},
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
        }
        composeRule.waitForIdle()
    }

    private fun formState() = PostScanReviewFormState(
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
        isNameValid = true,
        stripRole = PostScanSmartStripRole.Hidden,
        info = PostScanDocumentInfo(NAME, 3L, "Dom"),
        smartCard = PostScanSmartReviewCard(suggestedName = null, suggestedFolderName = null),
        isOverlayOpen = false
    )

    private fun visiblePage(): Rect {
        val pages = composeRule.onAllNodes(hasContentDescription(string(R.string.cd_document_thumbnail)), useUnmergedTree = true)
            .fetchSemanticsNodes().map { it.boundsInRoot }.filter { it.width > 1f && it.height > 1f }
        assertEquals("one visible page: $pages", 1, pages.size)
        return pages.single()
    }

    private fun tag(tag: String, unmerged: Boolean = false): Rect =
        composeRule.onNode(hasTestTag(tag), useUnmergedTree = unmerged).boundsPx()

    private fun SemanticsNodeInteraction.boundsPx(): Rect = fetchSemanticsNode().boundsInRoot

    private fun dp(px: Float) = with(forced) { px.toDp() }

    private fun string(id: Int) = composeRule.activity.getString(id)

    private fun close(actual: Color, expected: Color): Boolean =
        kotlin.math.abs(actual.red - expected.red) <= TOLERANCE && kotlin.math.abs(actual.green - expected.green) <= TOLERANCE &&
            kotlin.math.abs(actual.blue - expected.blue) <= TOLERANCE

    private fun inside(outer: Rect, inner: Rect) =
        inner.left >= outer.left - 1f && inner.top >= outer.top - 1f &&
            inner.right <= outer.right + 1f && inner.bottom <= outer.bottom + 1f

    private fun assertInside(what: String, outer: Rect, inner: Rect) =
        assertTrue("$what: $inner not inside $outer", inside(outer, inner))

    private companion object {
        const val NAME = "Umowa najmu mieszkania – 16.11.2026"
        const val MAX_SWIPES = 6
        const val TOLERANCE = 3f / 255f
        const val HOST = "low_window_host"
        val WINDOW = DpSize(914.dp, 411.dp)
        val PAGE: Bitmap = Bitmap.createBitmap(300, 424, Bitmap.Config.ARGB_8888).apply { eraseColor(android.graphics.Color.WHITE) }
    }
}
