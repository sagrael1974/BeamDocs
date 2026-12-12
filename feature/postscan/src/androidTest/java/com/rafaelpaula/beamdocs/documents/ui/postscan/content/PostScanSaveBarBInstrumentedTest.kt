package com.rafaelpaula.beamdocs.documents.ui.postscan.content

import android.graphics.Bitmap
import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PixelMap
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rafaelpaula.beamdocs.core.preferences.ThemeMode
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
import com.rafaelpaula.beamdocs.documents.ui.postscan.components.PostScanReviewTestTags
import com.rafaelpaula.beamdocs.documents.ui.postscan.components.PostScanSmartReviewCard
import com.rafaelpaula.beamdocs.documents.ui.postscan.components.PostScanSmartStripRole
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
 * P2-AC2 (f) and F09: the review's action bar under `BeamScreenTheme(BeamScreen.PostScan)`, light
 * and dark. B5 band (`background`, 1 px `divider` on top, padding 14 above and 20 below, screen
 * sides 16); B1 Discard (outlined pill in `outline-strong`, ink and icon in `error`); Save a filled
 * `primary` pill with the primary action label; both at least 60 dp; B4 one row at 100 % (Discard
 * at its own width, gap 10, Save the rest) and a stack at 200 % (Save above Discard, 12 apart).
 * F09: the same scene idle and busy keeps identical bounds and order. Distances within 1 px.
 */
class PostScanSaveBarBInstrumentedTest {

    @get:Rule val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val mode = mutableStateOf(ThemeMode.LIGHT)
    private val saving = mutableStateOf(false)
    private val fontScale = mutableFloatStateOf(1f)
    private lateinit var palette: BeamPalette

    @Test
    fun theBarIsRedesignBAsOneRowInBothModesAndKeepsItsGeometryWhileSaving() {
        show()
        listOf(ThemeMode.LIGHT, ThemeMode.DARK).forEach { themeMode ->
            mode.value = themeMode
            saving.value = false
            composeRule.waitForIdle()
            val bar = tag(PostScanReviewTestTags.SaveBar)
            val discard = tag(PostScanReviewTestTags.DiscardAction)
            val save = tag(PostScanReviewTestTags.SaveAction)
            assertBand(themeMode, bar, discard)
            assertNear("$themeMode Discard 14 dp under the band top", px(14.dp), discard.top - bar.top)
            assertNear("$themeMode 20 dp under the actions", px(20.dp), bar.bottom - maxOf(discard.bottom, save.bottom))
            assertNear("$themeMode start side", px(16.dp), discard.left - bar.left)
            assertNear("$themeMode gap 10", px(10.dp), save.left - discard.right)
            assertNear("$themeMode end side: Save takes the rest", px(16.dp), bar.right - save.right)
            assertTrue("$themeMode Discard at its own width, narrower than Save", discard.width < save.width)
            assertNear("$themeMode same row", discard.center.y, save.center.y)
            assertMinHeights(themeMode, discard, save)
            assertDiscard(themeMode, discard)
            assertSave(themeMode, save)

            saving.value = true
            composeRule.waitForIdle()
            composeRule.onNodeWithText(string(R.string.saving), useUnmergedTree = true).assertExists()
            assertEquals("$themeMode busy Discard bounds", discard, tag(PostScanReviewTestTags.DiscardAction))
            assertEquals("$themeMode busy Save bounds", save, tag(PostScanReviewTestTags.SaveAction))
            assertEquals("$themeMode busy band", bar, tag(PostScanReviewTestTags.SaveBar))
        }
    }

    @Test
    fun at200PercentTheActionsStackSaveFirstAndKeepTheirGeometryWhileSaving() {
        fontScale.floatValue = 2f
        show()
        listOf(ThemeMode.LIGHT, ThemeMode.DARK).forEach { themeMode ->
            mode.value = themeMode
            saving.value = false
            composeRule.waitForIdle()
            val bar = tag(PostScanReviewTestTags.SaveBar)
            val discard = tag(PostScanReviewTestTags.DiscardAction)
            val save = tag(PostScanReviewTestTags.SaveAction)
            assertTrue("$themeMode Save above Discard", save.bottom <= discard.top)
            assertNear("$themeMode stack gap 12", px(12.dp), discard.top - save.bottom)
            assertNear("$themeMode Save 14 dp under the band top", px(14.dp), save.top - bar.top)
            assertNear("$themeMode 20 dp under Discard", px(20.dp), bar.bottom - discard.bottom)
            listOf(save, discard).forEach {
                assertNear("$themeMode full width start", px(16.dp), it.left - bar.left)
                assertNear("$themeMode full width end", px(16.dp), bar.right - it.right)
            }
            assertMinHeights(themeMode, discard, save)
            assertBand(themeMode, bar, save)

            saving.value = true
            composeRule.waitForIdle()
            assertEquals("$themeMode busy Discard bounds", discard, tag(PostScanReviewTestTags.DiscardAction))
            assertEquals("$themeMode busy Save bounds", save, tag(PostScanReviewTestTags.SaveAction))
        }
    }

    private fun assertBand(themeMode: ThemeMode, bar: Rect, firstAction: Rect) {
        val pixels = capture()
        val x = bar.left + px(4.dp)
        assertColor("$themeMode 1 px divider", palette.divider, pixels.at(x, bar.top))
        assertColor("$themeMode band background under the divider", palette.bg, pixels.at(x, bar.top + 2f))
        assertColor("$themeMode band background above the actions", palette.bg, pixels.at(x, (bar.top + firstAction.top) / 2))
        assertColor("$themeMode band background below the actions", palette.bg, pixels.at(x, bar.bottom - px(10.dp)))
    }

    private fun assertMinHeights(themeMode: ThemeMode, discard: Rect, save: Rect) {
        assertTrue("$themeMode Discard at least 60 dp: ${discard.height}", discard.height >= px(60.dp) - 1f)
        assertTrue("$themeMode Save at least 60 dp: ${save.height}", save.height >= px(60.dp) - 1f)
    }

    private fun assertDiscard(themeMode: ThemeMode, discard: Rect) {
        val pixels = capture()
        assertColor("$themeMode Discard outline-strong", palette.outlineStrong, pixels.at(discard.center.x, discard.top + 0.5f))
        assertColor("$themeMode Discard inside the outline", palette.bg, pixels.at(discard.center.x, discard.top + px(4.dp)))
        val icon = Rect(discard.left + px(22.dp), discard.center.y - px(10.dp), discard.left + px(42.dp), discard.center.y + px(10.dp))
        assertTrue("$themeMode Discard icon in error", pixels.any(icon) { close(it, palette.error) })
        val label = composeRule.onNodeWithText(string(R.string.post_scan_action_discard), useUnmergedTree = true).layout()
        assertColor("$themeMode Discard label in error", palette.error, label.layoutInput.style.color)
        assertEquals("$themeMode Discard titleSmall 15", 15.sp, label.layoutInput.style.fontSize)
        assertEquals(1, label.lineCount)
    }

    private fun assertSave(themeMode: ThemeMode, save: Rect) {
        assertColor("$themeMode Save fill primary", palette.primary, capture().at(save.left + px(12.dp), save.center.y))
        val label = composeRule.onNodeWithText(string(R.string.post_scan_save), useUnmergedTree = true).layout()
        val style = label.layoutInput.style
        assertEquals("$themeMode Save label 18", 18.sp, style.fontSize)
        assertEquals("$themeMode Save label 800", FontWeight.W800, style.fontWeight)
        assertColor("$themeMode Save label on-primary", palette.onPrimary, style.color)
    }

    private fun show() {
        composeRule.setContent {
            val base = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(base.density, fontScale.floatValue)) {
                ScannerAppTheme(themeMode = mode.value) {
                    BeamScreenTheme(BeamScreen.PostScan) {
                        palette = BeamColors.current
                        Box(Modifier.fillMaxSize().background(BeamColors.current.bg)) {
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
        isSaving = saving.value,
        isNameValid = true,
        stripRole = PostScanSmartStripRole.Hidden,
        info = PostScanDocumentInfo(NAME, 3L, "Dom"),
        smartCard = PostScanSmartReviewCard(suggestedName = null, suggestedFolderName = null),
        isOverlayOpen = false
    )

    private fun tag(tag: String): Rect = composeRule.onNodeWithTag(tag).fetchSemanticsNode().boundsInRoot

    private fun string(id: Int) = composeRule.activity.getString(id)

    private fun px(dp: Dp): Float = with(composeRule.density) { dp.toPx() }

    private fun capture(): PixelMap = composeRule.onRoot().captureToImage().toPixelMap()

    private fun SemanticsNodeInteraction.layout(): TextLayoutResult {
        val results = mutableListOf<TextLayoutResult>()
        fetchSemanticsNode().config.getOrNull(SemanticsActions.GetTextLayoutResult)?.action?.invoke(results)
        return results.single()
    }

    private fun PixelMap.at(x: Float, y: Float): Color = this[x.roundToInt(), y.toInt()]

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
        const val TOLERANCE = 3f / 255f
        val PAGE: Bitmap = Bitmap.createBitmap(300, 420, Bitmap.Config.ARGB_8888).apply { eraseColor(android.graphics.Color.WHITE) }
    }
}
