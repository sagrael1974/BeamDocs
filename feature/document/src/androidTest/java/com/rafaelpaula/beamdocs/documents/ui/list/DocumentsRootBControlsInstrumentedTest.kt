package com.rafaelpaula.beamdocs.documents.ui.list

import android.graphics.Bitmap
import androidx.activity.ComponentActivity
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.rafaelpaula.beamdocs.core.preferences.ThemeMode
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentItem
import java.io.IOException
import java.util.concurrent.atomic.AtomicInteger
import kotlin.math.abs
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * S3-B2a, the Dokumenty root controls in Redesign B (A2, A3, A5): the production root binding over
 * the fakes, in the B theme, synthetic documents only. Expected colours are hex literals from
 * `docs/design.md` (`redesignB`), never read from a palette. Run it at the emulator's system font
 * scale 1.0 and 2.0 (`settings put system font_scale`): the four-digit cells then are the 100% and
 * the 200% proof.
 */
@RunWith(AndroidJUnit4::class)
class DocumentsRootBControlsInstrumentedTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val r = DocumentsRootBScene(composeRule)
    private val density: Float get() = composeRule.density.density

    @After
    fun tearDown() = r.scene.tearDown()

    // ---- A2: header actions ------------------------------------------------------------------

    @Test
    fun searchOpensSearchOnce() {
        r.show(folderSearch = true)
        composeRule.onNodeWithContentDescription(r.string(R.string.folder_search_placeholder)).performClick()
        r.scene.settle()
        composeRule.onAllNodesWithTag(DocumentListTestTags.SearchOverlay).assertCountEquals(1)
        back()
    }

    private fun assertSortButtons(expected: Int) =
        composeRule.onAllNodes(hasContentDescription(r.string(R.string.sort_title))).assertCountEquals(expected)

    private fun failedRead(): MutableStateFlow<List<DocumentItem>?> {
        val failing = MutableStateFlow<List<DocumentItem>?>(DocumentsRootBScene.seed())
        r.show(librarySource = failing.map { it ?: throw IOException("synthetic read failure") })
        failing.value = null
        r.scene.settle()
        return failing
    }

    @Test
    fun sortIsOfferedWhileTheRootLoads() {
        r.show(librarySource = flow { awaitCancellation() })
        assertSortButtons(1)
    }

    @Test
    fun sortIsOfferedOnAnEmptyLibrary() {
        r.show(items = emptyList())
        assertSortButtons(1)
    }

    @Test
    fun sortIsOfferedOnAnEmptyChipResult() {
        r.show(items = DocumentsRootBScene.seed().map { it.copy(isFavorite = false) })
        chip(DocumentsChip.Important).performClick()
        r.scene.settle()
        composeRule.onNodeWithTag(DocumentListTestTags.FilterEmpty).assertExists()
        assertSortButtons(1)
    }

    @Test
    fun sortIsOfferedOnALoadError() {
        failedRead()
        composeRule.onNodeWithText(r.string(R.string.retry)).assertExists()
        assertSortButtons(1)
    }

    @Test
    fun sortIsOfferedOnAListAndHiddenInSelectionMode() {
        r.show()
        assertSortButtons(1)
        composeRule.onNodeWithTag(DocumentListTestTags.card(6L)).performTouchInput { longClick() }
        r.scene.settle()
        assertSortButtons(0)
    }

    @Test
    fun sortSheetDismissChangesNothingAndAPickChangesOnce() {
        r.show()
        val changes = mutableListOf<SortOrder>()
        r.scene.actionObserver = { if (it is DocumentsAction.ChangeSortOrder) changes += it.order }
        composeRule.onNodeWithContentDescription(r.string(R.string.sort_title)).performClick()
        r.scene.settle()
        composeRule.onAllNodesWithText(sheet(R.string.sort_title)).assertCountEquals(1)
        back()
        composeRule.onAllNodesWithText(sheet(R.string.sort_title)).assertCountEquals(0)
        assertEquals("dismiss sends no ChangeSortOrder", emptyList<SortOrder>(), changes)
        composeRule.onNodeWithContentDescription(r.string(R.string.sort_title)).performClick()
        r.scene.settle()
        composeRule.onNodeWithText(sheet(SortOrder.NAME_ASC.labelRes())).performClick()
        r.scene.settle()
        assertEquals("one ChangeSortOrder for one pick", listOf(SortOrder.NAME_ASC), changes)
        composeRule.onAllNodesWithText(sheet(R.string.sort_title)).assertCountEquals(0)
    }

    @Test
    fun folderSortAndShowButtonOpensItsSheetAndShowsTheActiveDot() {
        r.show()
        composeRule.onNodeWithTag(DocumentListTestTags.SegmentFolders).performClick()
        r.scene.settle()
        val button = { composeRule.onNodeWithContentDescription(r.string(R.string.folder_filter_sort)) }
        val active = r.string(R.string.folder_filter_state_active)
        button().performClick()
        r.scene.settle()
        composeRule.onNodeWithText(sheet(R.string.folder_sort_filter_sheet_title)).assertExists()
        back()
        composeRule.onAllNodesWithText(sheet(R.string.folder_sort_filter_sheet_title)).assertCountEquals(0)
        button().assert(SemanticsMatcher.keyNotDefined(SemanticsProperties.StateDescription))
        button().performClick()
        r.scene.settle()
        composeRule.onNodeWithText(sheet(R.string.folder_sort_name_asc)).performClick()
        r.scene.settle()
        back()
        button().assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, active))
    }

    @Test
    fun headerButtonsAreRound48dpOnSurfaceInBothModes() {
        r.show()
        listOf(ThemeMode.LIGHT to B_LIGHT, ThemeMode.DARK to B_DARK).forEach { (chosen, b) ->
            r.update { r.mode = chosen }
            listOf(R.string.folder_search_placeholder, R.string.sort_title).forEach { id ->
                val node = composeRule.onNodeWithContentDescription(r.string(id))
                val bounds = node.fetchSemanticsNode().boundsInRoot
                assertEquals("$chosen $id width dp", 48f, bounds.width / density, 1f / density)
                assertEquals("$chosen $id height dp", 48f, bounds.height / density, 1f / density)
                val image = capture()
                assertPixel("$chosen $id circle on surface", b.surface, image, bounds.left + 4.dp.px, bounds.center.y)
                assertPixel("$chosen $id corner is the page", b.page, image, bounds.left + 1f, bounds.top + 1f)
            }
        }
    }

    // ---- A3: switch and chips ----------------------------------------------------------------

    @Test
    fun loadedCountsShowOnBothSegmentsAndEveryChipAndZeroToo() {
        r.show()
        assertVisibleCount(DocumentListTestTags.SegmentAll, "6")
        assertVisibleCount(DocumentListTestTags.SegmentFolders, "2")
        assertVisibleCount(DocumentListTestTags.chip(DocumentsChip.Important.name), "2")
        assertVisibleCount(DocumentListTestTags.chip(DocumentsChip.WithDueDate.name), "0")
        assertVisibleCount(DocumentListTestTags.chip(DocumentsChip.Unfiled.name), "2")
        composeRule.onNodeWithTag(DocumentListTestTags.SegmentFolders).performClick()
        r.scene.settle()
        assertVisibleCount(DocumentListTestTags.SegmentAll, "6")
        assertVisibleCount(DocumentListTestTags.SegmentFolders, "2")
    }

    @Test
    fun zeroCountsShowOnAnEmptyLibrary() {
        r.show(items = emptyList())
        assertVisibleCount(DocumentListTestTags.SegmentAll, "0")
        assertVisibleCount(DocumentListTestTags.chip(DocumentsChip.Important.name), "0")
    }

    @Test
    fun noCountWhileLoadingAndTheDescriptionIsTheBareLabel() {
        r.show(librarySource = flow { awaitCancellation() })
        val all = r.string(R.string.documents_segment_all)
        segmentAll().assert(hasContentDescription(all))
        segmentFolders().assert(hasContentDescription(r.string(R.string.folders)))
        listOf(DocumentListTestTags.SegmentAll, DocumentListTestTags.SegmentFolders).forEach { tag ->
            assertEquals("$tag digits while loading", 0, countTexts(tag))
        }
        DocumentsChip.entries.forEach { chip ->
            assertEquals("${chip.name} digits while loading", 0, countTexts(DocumentListTestTags.chip(chip.name)))
            chip(chip).assertIsNotEnabled()
        }
        segmentAll().assertIsEnabled()
    }

    @Test
    fun loadedDescriptionsAreOnePluralPhraseAndOneSegmentIsSelected() {
        r.show()
        segmentAll().assertIsSelected().assert(hasContentDescription(r.optionPhrase(R.string.documents_segment_all, 6)))
        segmentFolders().assertIsNotSelected()
            .assert(hasContentDescription(r.optionPhrase(R.string.folders, 2, folders = true)))
        chip(DocumentsChip.Important).assert(hasContentDescription(r.optionPhrase(R.string.favorites, 2)))
        chip(DocumentsChip.Important).performClick()
        r.scene.settle()
        chip(DocumentsChip.Important).assertIsSelected()
        chip(DocumentsChip.Unfiled).performClick()
        r.scene.settle()
        chip(DocumentsChip.Important).assertIsNotSelected()
        chip(DocumentsChip.Unfiled).assertIsSelected().performClick()
        r.scene.settle()
        chip(DocumentsChip.Unfiled).assertIsNotSelected()
    }

    @Test
    fun selectionModeDisablesBothAndDrawsTheDisabledInk() {
        r.show()
        composeRule.onNodeWithTag(DocumentListTestTags.card(6L)).performTouchInput { longClick() }
        r.scene.settle()
        listOf(DocumentListTestTags.SegmentAll, DocumentListTestTags.SegmentFolders).forEach {
            composeRule.onNodeWithTag(it).assertIsNotEnabled()
        }
        DocumentsChip.entries.forEach { chip(it).assertIsNotEnabled() }
        listOf(ThemeMode.LIGHT to B_LIGHT, ThemeMode.DARK to B_DARK).forEach { (chosen, b) ->
            r.update { r.mode = chosen }
            val ink = listOf(
                DocumentListTestTags.SegmentAll,
                DocumentListTestTags.SegmentFolders,
                DocumentListTestTags.chip(DocumentsChip.WithDueDate.name)
            ).flatMap { tag -> textsOf(tag) }
            assertTrue("texts found", ink.size >= 6)
            ink.forEach { (text, color) ->
                assertEquals("$chosen disabled ink of '$text'", b.disabled.toArgb(), color.toArgb())
            }
        }
    }

    @Test
    fun targetsAre48dpAndTheSelectedChipIsPrimaryOnPrimaryWithOneColourStar() {
        r.show()
        (listOf(DocumentListTestTags.SegmentAll, DocumentListTestTags.SegmentFolders) +
            DocumentsChip.entries.map { DocumentListTestTags.chip(it.name) }).forEach {
            composeRule.onNodeWithTag(it).assertHeightIsAtLeast(48.dp)
        }
        listOf(ThemeMode.LIGHT to B_LIGHT, ThemeMode.DARK to B_DARK).forEach { (chosen, b) ->
            r.update { r.mode = chosen }
            val tag = DocumentListTestTags.chip(DocumentsChip.Important.name)
            val idle = bounds(tag)
            assertPixel("$chosen idle chip surface", b.surface, capture(), idle.right - 7.dp.px, idle.center.y)
            assertPixel("$chosen idle chip outline", b.outline, capture(), idle.left + 1f, idle.center.y, tolerance = 8)
            // The pill grows with a large font (and non-linearly on Android 14): its 40 dp is exact at 100% only.
            if (composeRule.density.fontScale <= 1.01f) {
                assertPixel("$chosen pill is 40 dp: page above it", b.page, capture(), idle.center.x, idle.center.y - 21.dp.px)
            }
            assertPixel("$chosen idle star fill", GOLD, capture(), idle.left + 19.dp.px, idle.center.y, tolerance = 24)
            chip(DocumentsChip.Important).performClick()
            r.scene.settle()
            val selected = bounds(tag)
            chip(DocumentsChip.Important).assertIsSelected()
            assertPixel("$chosen selected chip container", b.primary, capture(), selected.right - 7.dp.px, selected.center.y)
            assertPixel("$chosen selected star is onPrimary", WHITE, capture(), selected.left + 19.dp.px, selected.center.y, tolerance = 24)
            val nodes = composeRule.onAllNodes(hasAnyAncestor(hasTestTag(tag)), useUnmergedTree = true).fetchSemanticsNodes()
            assertEquals("two text nodes: label and count", 2, nodes.count { it.config.contains(SemanticsProperties.Text) })
            assertEquals("no star, no check: nothing is described", 0, nodes.count {
                it.config.contains(SemanticsProperties.ContentDescription) || it.config.contains(SemanticsProperties.Role)
            })
            textsOf(tag).forEach { (text, color) ->
                assertEquals("$chosen selected ink of '$text'", WHITE.toArgb(), color.toArgb())
            }
            chip(DocumentsChip.Important).performClick()
            r.scene.settle()
        }
    }

    @Test
    fun theSwitchIsATrackWithASelectedPillInBothModes() {
        r.show()
        listOf(ThemeMode.LIGHT to B_LIGHT, ThemeMode.DARK to B_DARK).forEach { (chosen, b) ->
            r.update { r.mode = chosen }
            val all = bounds(DocumentListTestTags.SegmentAll)
            val folders = bounds(DocumentListTestTags.SegmentFolders)
            val image = capture()
            assertPixel("$chosen selected pill", b.surface, image, all.left + 6.dp.px, all.center.y)
            assertPixel("$chosen idle segment sits on the track", b.track, image, folders.left + 6.dp.px, folders.center.y)
        }
    }

    @Test
    fun fourDigitCountsAreNotClippedAt360InPolish() = fourDigitCellAt360("pl-PL")

    @Test
    fun fourDigitCountsAreNotClippedAt360InGerman() = fourDigitCellAt360("de-DE")

    private fun fourDigitCellAt360(tag: String) {
        run {
            r.localeTag = tag
            r.widthDp = 360
            r.show(items = DocumentsRootBScene.many(1234))
            val window = bounds(DocumentListTestTags.SegmentAll)
            val options = listOf(DocumentListTestTags.SegmentAll, DocumentListTestTags.SegmentFolders) +
                DocumentsChip.entries.map { DocumentListTestTags.chip(it.name) }
            options.forEach { option ->
                val box = bounds(option)
                assertTrue("$tag $option inside 360 dp: $box", box.left >= -0.5f && box.right <= 360.dp.px + 0.5f)
                textNodes(option).forEach { node ->
                    val layout = layoutOf(node)
                    val lines = (0 until layout.lineCount)
                    assertTrue("$tag $option ellipsized", lines.none { layout.isLineEllipsized(it) })
                    assertTrue("$tag $option overflow height", !layout.didOverflowHeight)
                    lines.forEach { line ->
                        assertTrue(
                            "$tag $option glyphs ${layout.getLineRight(line) - layout.getLineLeft(line)} in ${node.size.width}",
                            layout.getLineRight(line) - layout.getLineLeft(line) <= node.size.width + 1f
                        )
                    }
                }
            }
            val chips = DocumentsChip.entries.map { bounds(DocumentListTestTags.chip(it.name)) }
            chips.forEachIndexed { i, a ->
                chips.drop(i + 1).forEach { b -> assertTrue("$tag chips overlap: $a $b", !a.overlaps(b)) }
            }
            assertTrue("window bounds known $window", window.width > 0f)
            assertVisibleCount(DocumentListTestTags.SegmentAll, "1234")
        }
    }

    // ---- A5: count line and Retry ------------------------------------------------------------

    @Test
    fun theCountLineIsTextOnlyWithTheInsetTypeAndColour() {
        r.show()
        listOf(ThemeMode.LIGHT to B_LIGHT, ThemeMode.DARK to B_DARK).forEach { (chosen, b) ->
            r.update { r.mode = chosen }
            val line = composeRule.onNodeWithTag(DocumentListTestTags.CountLine)
            line.assertTextEquals(r.resources().getQuantityString(R.plurals.folder_document_count, 6, 6))
            val layout = layoutOf(line.fetchSemanticsNode())
            assertEquals("$chosen count colour", b.textSub.toArgb(), layout.layoutInput.style.color.toArgb())
            assertEquals("$chosen count size", 14.sp, layout.layoutInput.style.fontSize)
            assertEquals("$chosen count weight", 600, layout.layoutInput.style.fontWeight?.weight)
            val inset = (line.fetchSemanticsNode().boundsInRoot.left -
                bounds(DocumentListTestTags.chip(DocumentsChip.Important.name)).left) / density
            assertEquals("$chosen count line inset dp", 4f, inset, 1f)
        }
    }

    private fun assertCountLines(expected: Int) =
        composeRule.onAllNodesWithTag(DocumentListTestTags.CountLine).assertCountEquals(expected)

    @Test
    fun noCountLineWhileLoading() {
        r.show(librarySource = flow { awaitCancellation() })
        assertCountLines(0)
    }

    @Test
    fun noCountLineOnAnEmptyLibrary() {
        r.show(items = emptyList())
        assertCountLines(0)
    }

    @Test
    fun noCountLineOnAnEmptyChipResultAndItReturnsWithTheList() {
        r.show(items = DocumentsRootBScene.seed().map { it.copy(isFavorite = false) })
        assertCountLines(1)
        chip(DocumentsChip.Important).performClick()
        r.scene.settle()
        assertCountLines(0)
    }

    @Test
    fun noCountLineOnAnError() {
        failedRead()
        assertCountLines(0)
    }

    @Test
    fun theCountLineStaysInSelectionMode() {
        r.show()
        assertCountLines(1)
        composeRule.onNodeWithTag(DocumentListTestTags.card(6L)).performTouchInput { longClick() }
        r.scene.settle()
        assertCountLines(1)
    }

    @Test
    fun retryReadsOnceAndReturnsToTheSameChipAndResult() {
        val source = MutableStateFlow<List<DocumentItem>?>(DocumentsRootBScene.seed())
        val reads = AtomicInteger()
        r.show(
            librarySource = source.map { it ?: throw IOException("synthetic read failure") }.onStart { reads.incrementAndGet() }
        )
        chip(DocumentsChip.Important).performClick()
        r.scene.settle()
        composeRule.onNodeWithTag(DocumentListTestTags.CountLine)
            .assertTextEquals(r.resources().getQuantityString(R.plurals.folder_document_count, 2, 2))
        source.value = null
        r.scene.settle()
        val retry = composeRule.onNodeWithText(r.string(R.string.retry))
        retry.assertExists()
        source.value = DocumentsRootBScene.seed()
        val before = reads.get()
        retry.performClick()
        r.scene.settle()
        assertEquals("one read for one Retry", before + 1, reads.get())
        chip(DocumentsChip.Important).assertIsSelected()
        composeRule.onNodeWithTag(DocumentListTestTags.CountLine)
            .assertTextEquals(r.resources().getQuantityString(R.plurals.folder_document_count, 2, 2))
    }

    // ---- helpers -----------------------------------------------------------------------------

    private fun segmentAll(): SemanticsNodeInteraction = composeRule.onNodeWithTag(DocumentListTestTags.SegmentAll)

    private fun segmentFolders(): SemanticsNodeInteraction = composeRule.onNodeWithTag(DocumentListTestTags.SegmentFolders)

    private fun chip(chip: DocumentsChip): SemanticsNodeInteraction =
        composeRule.onNodeWithTag(DocumentListTestTags.chip(chip.name))

    /** A sheet is its own window, which the scene's locale override does not reach: the activity's strings. */
    private fun sheet(id: Int): String = composeRule.activity.getString(id)

    /** Back as the key reaches the focused window: a sheet is its own window and takes it first. */
    private fun back() {
        androidx.test.espresso.Espresso.pressBack()
        r.scene.settle()
    }

    private fun bounds(tag: String): Rect = composeRule.onNodeWithTag(tag).fetchSemanticsNode().boundsInRoot

    private fun textNodes(tag: String) =
        composeRule.onAllNodes(hasAnyAncestor(hasTestTag(tag)) and SemanticsMatcher.keyIsDefined(SemanticsProperties.Text), useUnmergedTree = true)
            .fetchSemanticsNodes()

    private fun countTexts(tag: String): Int = textNodes(tag).count { node ->
        node.config.getOrNull(SemanticsProperties.Text)?.any { text -> text.text.any(Char::isDigit) } == true
    }

    private fun textsOf(tag: String): List<Pair<String, Color>> = textNodes(tag).map { node ->
        node.config[SemanticsProperties.Text].joinToString { it.text } to layoutOf(node).layoutInput.style.color
    }

    private fun layoutOf(node: androidx.compose.ui.semantics.SemanticsNode): TextLayoutResult {
        val results = mutableListOf<TextLayoutResult>()
        node.config[SemanticsActions.GetTextLayoutResult].action!!.invoke(results)
        return results.first()
    }

    private fun assertVisibleCount(tag: String, count: String) {
        composeRule.onNode(hasText(count) and hasAnyAncestor(hasTestTag(tag)), useUnmergedTree = true).assertIsDisplayed()
    }

    private fun capture(): Bitmap = composeRule.onRoot().captureToImage().asAndroidBitmap()

    private fun assertPixel(label: String, expected: Color, image: Bitmap, x: Float, y: Float, tolerance: Int = 2) {
        val actual = image.getPixel(x.toInt(), y.toInt())
        val worst = listOf(16, 8, 0).maxOf { shift -> abs((actual shr shift and 0xFF) - (expected.toArgb() shr shift and 0xFF)) }
        assertTrue("$label: #%06X, expected #%06X".format(actual and 0xFFFFFF, expected.toArgb() and 0xFFFFFF), worst <= tolerance)
    }

    private val androidx.compose.ui.unit.Dp.px: Float get() = value * density

    private class Roles(
        val page: Color,
        val surface: Color,
        val track: Color,
        val outline: Color,
        val primary: Color,
        val textSub: Color,
        val disabled: Color
    )

    private companion object {
        val WHITE = Color(0xFFFFFFFF)
        val GOLD = Color(0xFFE0A100)
        val B_LIGHT = Roles(
            page = Color(0xFFF2F5FC), surface = Color(0xFFFFFFFF), track = Color(0xFFE6EBF5), outline = Color(0xFFB4C0DE),
            primary = Color(0xFF1D4ED8), textSub = Color(0xFF3E4A66), disabled = Color(0xFF8A93AD)
        )
        val B_DARK = Roles(
            page = Color(0xFF0C0F17), surface = Color(0xFF151924), track = Color(0xFF1B2030), outline = Color(0xFF343B4D),
            primary = Color(0xFF3D6BF0), textSub = Color(0xFFA7AEC2), disabled = Color(0xFF626A80)
        )
    }
}
