package com.rafaelpaula.beamdocs.navigation

import android.graphics.Bitmap
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.LocalSaveableStateRegistry
import androidx.compose.runtime.saveable.SaveableStateRegistry
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.WindowSize
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.doubleClick
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import com.rafaelpaula.beamdocs.core.common.CoroutineDispatchers
import com.rafaelpaula.beamdocs.core.file.PdfViewerPageRenderResult
import com.rafaelpaula.beamdocs.core.file.PdfViewerSession
import com.rafaelpaula.beamdocs.core.file.PdfViewerSessionGateway
import com.rafaelpaula.beamdocs.core.file.PdfViewerSessionOpenResult
import com.rafaelpaula.beamdocs.core.file.ReadablePdfPurpose
import com.rafaelpaula.beamdocs.core.preferences.ThemeMode
import com.rafaelpaula.beamdocs.core.ui.R as CoreUiR
import com.rafaelpaula.beamdocs.core.ui.theme.ScannerAppTheme
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentDetailEvent
import com.rafaelpaula.beamdocs.documents.ui.postscan.PostScanPreviewSessionOwner
import com.rafaelpaula.beamdocs.documents.ui.postscan.PostScanPreviewViewModel
import java.util.concurrent.atomic.AtomicInteger
import kotlin.math.abs
import kotlinx.coroutines.Dispatchers
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/**
 * `postscan-b-lowwindow` (P4) on D1, sizes by `DeviceConfigurationOverride.WindowSize` (the
 * configuration's screen size included; the emulator itself is not changed).
 *
 * P4-AC3 (F22): the hosted review at 914 x 411 dp, moved to page 2, zoomed in, the name edited and
 * a folder picked, is turned to a 412 dp portrait window and back - each turn a real save and
 * restore of the saveable state, as a rotation recreates the activity, around the same view model.
 * Draft and page are kept, the zoom is back to fit after each mode switch (F22: a page's zoom is
 * `remember`ed with the page, not saved, so the recomposed review starts at fit), the preview
 * session was opened once. The portrait window is the single column (P2's layout); then a save error puts its
 * message above the form pane's bar.
 *
 * P4-AC4: P2-AC5's box-for-box check of the curtain against the live review at 914 x 411 dp: both
 * in two panes, page, header, cards and bar in the same place within 1 px.
 */
class PostScanReviewTwoPaneInstrumentedTest {

    @get:Rule val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val window = mutableStateOf(LANDSCAPE)
    private val shown = mutableStateOf(true)
    private val generation = mutableIntStateOf(0)
    private var saved: Map<String, List<Any?>>? = null
    private var registry: SaveableStateRegistry? = null
    private val opens = AtomicInteger()
    private val counts = ReviewHostCounts()
    private lateinit var controller: RecordingReviewController
    private lateinit var previewViewModel: PostScanPreviewViewModel

    @Test
    fun turningTheWindowBothWaysKeepsTheDraftAndThePage() {
        showReview()
        assertMode("landscape", twoPanes = true)
        composeRule.onNode(hasTestTag(PostScanTags.Preview)).performTouchInput { swipeLeft() }
        composeRule.waitUntil(WAIT_MILLIS) { previewViewModel.uiState.value.visiblePage == 1 }
        waitForPage()
        zoomIn("landscape")
        composeRule.onNodeWithTag(PostScanTags.NameField).performTextReplacement(EDITED)
        composeRule.onNodeWithTag(PostScanTags.FolderCard).performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Rachunki").performClick()
        composeRule.waitForIdle()

        turnTo(PORTRAIT)
        assertMode("portrait", twoPanes = false)
        assertKept("portrait")
        assertPortraitIsTheSingleColumn()
        zoomIn("portrait")

        turnTo(LANDSCAPE)
        assertMode("landscape again", twoPanes = true)
        assertKept("landscape again")

        composeRule.runOnIdle { controller.emitted.tryEmit(DocumentDetailEvent.ShowError(CoreUiR.string.error_save_changes_failed)) }
        val message = string(CoreUiR.string.error_save_changes_failed)
        composeRule.waitUntil(WAIT_MILLIS) { composeRule.onAllNodes(hasTextExactly(message)).fetchSemanticsNodes().isNotEmpty() }
        val snackbar = composeRule.onNode(hasTextExactly(message)).fetchSemanticsNode().boundsInRoot
        val bar = bounds(hasTestTag(PostScanTags.SaveBar))
        assertTrue("snackbar $snackbar above the form pane's bar $bar", snackbar.bottom <= bar.top + 1f)
        // The bar's box starts where the preview pane ends; the gap is the form pane's own padding.
        assertTrue("the bar is the form pane's", bar.left >= bounds(hasTestTag(PostScanTags.Preview)).right - 1f)
    }

    @Test
    fun theCurtainHandsOverToTheTwoPaneReviewBoxForBox() {
        previewViewModel = countingPreviewViewModel()
        controller = RecordingReviewController(syntheticReviewDocument())
        val still = syntheticHandoffPreview()
        composeRule.setContent {
            DeviceConfigurationOverride(DeviceConfigurationOverride.WindowSize(LANDSCAPE)) {
                ScannerAppTheme(themeMode = ThemeMode.LIGHT) {
                    Box(Modifier.fillMaxSize()) {
                        Box(Modifier.fillMaxSize().testTag(REVIEW)) { HostedPostScanReview(controller, previewViewModel, counts) }
                        Box(Modifier.fillMaxSize().testTag(CURTAIN)) {
                            ScanFlowShell(ScanFlowStage.ReviewRouteLoading, still, "Preparing", false, PreparingReviewSource.Scan)
                        }
                    }
                }
            }
        }
        waitForPage(REVIEW)
        listOf(REVIEW, CURTAIN).forEach { layer ->
            assertEquals("$layer in two panes", 1, nodes(hasTestTag(FORM_PANE), layer).size)
        }
        listOf(
            PostScanTags.Preview, PostScanTags.Header, PostScanTags.Title, PostScanTags.NameCard,
            PostScanTags.FolderCard, PostScanTags.SaveBar, PostScanTags.SaveAction, PostScanTags.DiscardAction
        ).forEach { tag ->
            assertSameBox(tag, bounds(hasTestTag(tag), CURTAIN), bounds(hasTestTag(tag), REVIEW))
        }
        assertSameBox("page", visiblePage(CURTAIN), visiblePage(REVIEW))
        assertSameBox(
            "counter",
            bounds(hasContentDescription(string(CoreUiR.string.pdf_viewer_page_indicator_a11y, 1, 2)), CURTAIN),
            bounds(hasContentDescription(string(CoreUiR.string.pdf_viewer_page_indicator_a11y, 1, 2)), REVIEW)
        )
    }

    private fun showReview() {
        previewViewModel = countingPreviewViewModel()
        controller = RecordingReviewController(syntheticReviewDocument())
        composeRule.setContent {
            if (shown.value) {
                val restoring = remember(generation.intValue) { SaveableStateRegistry(saved) { true } }
                registry = restoring
                CompositionLocalProvider(LocalSaveableStateRegistry provides restoring) {
                    DeviceConfigurationOverride(DeviceConfigurationOverride.WindowSize(window.value)) {
                        ScannerAppTheme(themeMode = ThemeMode.LIGHT) {
                            Box(Modifier.fillMaxSize().testTag(REVIEW)) { HostedPostScanReview(controller, previewViewModel, counts) }
                        }
                    }
                }
            }
        }
        waitForPage()
    }

    /** A rotation: the saveable state is saved, the content goes, and comes back in [size]. */
    private fun turnTo(size: DpSize) {
        composeRule.runOnIdle {
            saved = registry!!.performSave()
            shown.value = false
        }
        composeRule.waitForIdle()
        composeRule.runOnIdle {
            window.value = size
            generation.intValue += 1
            shown.value = true
        }
        composeRule.waitForIdle()
        waitForPage()
    }

    private fun assertKept(what: String) {
        val name = composeRule.onNodeWithTag(PostScanTags.NameField).fetchSemanticsNode().config
            .getOrNull(SemanticsProperties.EditableText)?.text.orEmpty()
        assertEquals("$what: name", EDITED, name)
        val folder = composeRule.onNodeWithTag(PostScanTags.FolderCard).fetchSemanticsNode().config.let { config ->
            (config.getOrNull(SemanticsProperties.Text).orEmpty().map { it.text } +
                config.getOrNull(SemanticsProperties.ContentDescription).orEmpty()).joinToString(" ")
        }
        assertTrue("$what: folder Rachunki in '$folder'", folder.contains("Rachunki"))
        assertEquals("$what: page 2", 1, previewViewModel.uiState.value.visiblePage)
        composeRule.onNode(hasContentDescription(string(CoreUiR.string.pdf_viewer_page_indicator_a11y, 2, 2))).assertExists()
        assertFalse("$what: zoom back to fit", isZoomedIn())
        assertEquals("$what: one preview session", 1, opens.get())
    }

    /** P2's single column: the form under the preview, 16 dp apart, 16 dp from both sides. */
    private fun assertPortraitIsTheSingleColumn() {
        val root = bounds(hasTestTag(REVIEW))
        val preview = bounds(hasTestTag(PostScanTags.Preview))
        val name = bounds(hasTestTag(PostScanTags.NameCard))
        assertNear("preview to form", 16f, dp(name.top - preview.bottom))
        assertNear("start side", 16f, dp(name.left - root.left))
        assertNear("end side", 16f, dp(root.right - name.right))
    }

    private fun assertMode(what: String, twoPanes: Boolean) =
        assertEquals("$what: two panes", if (twoPanes) 1 else 0, nodes(hasTestTag(FORM_PANE), REVIEW).size)

    /** F22's precondition: a double tap on the page zooms it in (the page is at fit before it). */
    private fun zoomIn(what: String) {
        assertFalse("$what: at fit before the zoom", isZoomedIn())
        composeRule.onNode(hasContentDescription(string(CoreUiR.string.cd_document_thumbnail)) and hasAnyAncestor(hasTestTag(REVIEW)) and
            SemanticsMatcher("visible") { it.boundsInRoot.width > 1f }, useUnmergedTree = true).performTouchInput { doubleClick() }
        composeRule.waitForIdle()
        assertTrue("$what: zoomed in", isZoomedIn())
    }

    /**
     * The page window clips the zoom, so the tray beside it never shows it. The synthetic page has a
     * dark frame: 5 % in from the page's start edge, at its middle, that frame shows at fit and the
     * paper shows once the page is zoomed in about its centre.
     */
    private fun isZoomedIn(): Boolean {
        val page = visiblePage(REVIEW)
        val pixels = composeRule.onRoot().captureToImage().toPixelMap()
        return isPaper(pixels[(page.left + page.width * 0.05f).toInt(), page.center.y.toInt()])
    }

    private fun isPaper(color: Color) = color.red > 0.97f && color.green > 0.97f && color.blue > 0.97f

    private fun waitForPage(layer: String = REVIEW) {
        composeRule.waitUntil(WAIT_MILLIS) { runCatching { visiblePage(layer) }.isSuccess }
        composeRule.waitForIdle()
    }

    private fun hasTextExactly(text: String) = androidx.compose.ui.test.hasText(text, substring = false)

    private fun nodes(matcher: SemanticsMatcher, layer: String) =
        composeRule.onAllNodes(matcher and hasAnyAncestor(hasTestTag(layer)), useUnmergedTree = true).fetchSemanticsNodes()

    private fun bounds(matcher: SemanticsMatcher, layer: String? = null): Rect {
        val found = if (layer == null) {
            composeRule.onAllNodes(matcher, useUnmergedTree = true).fetchSemanticsNodes()
        } else {
            nodes(matcher, layer)
        }
        assertEquals("one ${matcher.description} in $layer", 1, found.size)
        return found.single().boundsInRoot
    }

    private fun visiblePage(layer: String): Rect {
        val pages = nodes(hasContentDescription(string(CoreUiR.string.cd_document_thumbnail)), layer)
            .map { it.boundsInRoot }.filter { it.width > 1f && it.height > 1f }
        assertEquals("one visible page in $layer: $pages", 1, pages.size)
        return pages.single()
    }

    private fun assertSameBox(what: String, curtain: Rect, review: Rect) {
        val edges = listOf(curtain.left to review.left, curtain.top to review.top, curtain.right to review.right, curtain.bottom to review.bottom)
        assertTrue("$what: curtain $curtain, review $review", edges.all { (c, r) -> abs(c - r) <= 1f })
    }

    private fun assertNear(what: String, expected: Float, actual: Float) =
        assertTrue("$what: expected $expected dp, was $actual dp", abs(expected - actual) <= 1f)

    /** px to dp in the overridden window's density (the window is scaled to fit the screen). */
    private fun dp(px: Float): Float = px / (bounds(hasTestTag(REVIEW)).width / window.value.width.value)

    private fun string(id: Int, vararg args: Any): String = composeRule.activity.getString(id, *args)

    private fun countingPreviewViewModel() = PostScanPreviewViewModel(
        PostScanPreviewSessionOwner(
            gateway = object : PdfViewerSessionGateway {
                override suspend fun openSession(pdfPath: String, purpose: ReadablePdfPurpose): PdfViewerSessionOpenResult {
                    opens.incrementAndGet()
                    return PdfViewerSessionOpenResult.Success(
                        object : PdfViewerSession {
                            override val pageCount = 2
                            override suspend fun renderPage(pageIndex: Int, targetWidthPx: Int): PdfViewerPageRenderResult =
                                PdfViewerPageRenderResult.Ready(
                                    framedPage(targetWidthPx)
                                )
                            override fun close() = Unit
                        }
                    )
                }
            },
            dispatchers = CoroutineDispatchers(main = Dispatchers.Main, io = Dispatchers.IO, default = Dispatchers.Default)
        )
    )

    /** A white page with a dark frame a tenth of its width thick: see [isZoomedIn]. */
    private fun framedPage(width: Int): Bitmap {
        val page = Bitmap.createBitmap(width, width * 1754 / 1240, Bitmap.Config.ARGB_8888)
        page.eraseColor(android.graphics.Color.BLACK)
        val frame = width / 10f
        android.graphics.Canvas(page).drawRect(
            frame, frame, page.width - frame, page.height - frame,
            android.graphics.Paint().apply { color = android.graphics.Color.WHITE }
        )
        return page
    }

    private companion object {
        val LANDSCAPE = DpSize(914.dp, 411.dp)
        val PORTRAIT = DpSize(412.dp, 892.dp)
        const val EDITED = "Umowa najmu – kopia"
        const val REVIEW = "two_pane_review"
        const val CURTAIN = "two_pane_curtain"
        const val FORM_PANE = "post_scan_two_pane_form_pane"
        const val WAIT_MILLIS = 5_000L
    }
}
