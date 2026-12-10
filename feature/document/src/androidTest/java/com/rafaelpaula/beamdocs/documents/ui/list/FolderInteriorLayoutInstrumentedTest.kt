package com.rafaelpaula.beamdocs.documents.ui.list

import android.content.res.Configuration
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.FontScale
import androidx.compose.ui.test.Locales
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.then
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.intl.LocaleList
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.sp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.theme.ScannerAppTheme
import com.rafaelpaula.beamdocs.documents.ui.list.components.FolderInteriorTestTags
import com.rafaelpaula.beamdocs.documents.ui.list.folders.components.FolderHubTestTags
import com.rafaelpaula.beamdocs.folders.domain.model.FolderItem
import java.util.Locale
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * S3-B3c C3 (the 32-character name in the hero) and C4 (the sort pill's reflow) in the hosted
 * Dokumenty tab, at a forced width, font scale and locale (`DeviceConfigurationOverride`; the
 * emulator's own settings are not read). The 2.0 cases run on `BeamDocs_D1` and `BeamDocs_D2`.
 *
 * C4's longest labels, measured below in `labelLarge` at the forced configuration over every
 * [SortOrder]: Polish [SortOrder.DOCUMENT_DATE_DESC] (`Data dokumentu: od najnowszych`), German
 * [SortOrder.DOCUMENT_DATE_DESC] (`Dokumentdatum: neueste zuerst`). Shortest: [SortOrder.NAME_ASC].
 */
@RunWith(AndroidJUnit4::class)
class FolderInteriorLayoutInstrumentedTest {
    @get:Rule val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val scene = DocumentsHostedRouteScene(composeRule)

    /** Each sort order's label width in px, measured inside the forced configuration. */
    private var labelWidths: Map<SortOrder, Int> = emptyMap()

    /** The forced density, px per dp, of the current case. */
    private var forcedDensity = 1f

    @After
    fun tearDown() = scene.tearDown()

    @Test
    fun c3LongNamePolishAt412And1() = c3(PL, widthDp = 412, fontScale = 1f)

    @Test
    fun c3LongNameGermanAt412And1() = c3(DE, widthDp = 412, fontScale = 1f)

    @Test
    fun c3LongNamePolishAt360And2() = c3(PL, widthDp = 360, fontScale = 2f)

    @Test
    fun c3LongNameGermanAt360And2() = c3(DE, widthDp = 360, fontScale = 2f)

    @Test
    fun heroNameBreaksOnlyBetweenWordsPolishAt360And2() = assertNoBreakInsideAWord(PL)

    @Test
    fun heroNameBreaksOnlyBetweenWordsGermanAt360And2() = assertNoBreakInsideAWord(DE)

    @Test
    fun heroNameKeepsTheFirstRoleAt412And1() {
        open(PL, widthDp = 412, fontScale = 1f, order = SortOrder.DATE_DESC)
        val style = layoutOf(node(FolderInteriorTestTags.HeroName)).layoutInput.style
        assertEquals("font size", 34.sp, style.fontSize)
        assertEquals("line height", 40.sp, style.lineHeight)
    }

    /**
     * Rafael 2026-12-10: every line of the hero name ends at whitespace or at the end of the text.
     * A last line cut by the ellipsis is not read.
     */
    private fun assertNoBreakInsideAWord(locale: String) {
        open(locale, widthDp = 360, fontScale = 2f, order = SortOrder.DATE_DESC)
        val layout = layoutOf(node(FolderInteriorTestTags.HeroName))
        val text = layout.layoutInput.text.text
        Log.i(TAG, "hero name role ${layout.layoutInput.style.fontSize} / ${layout.layoutInput.style.lineHeight}, lines ${layout.lineCount}")
        (0 until layout.lineCount).filterNot { layout.isLineEllipsized(it) }.forEach { line ->
            val end = layout.getLineEnd(line)
            assertTrue(
                "line $line ends inside a word at $end (${layout.layoutInput.style.fontSize})",
                end >= text.length || text[end - 1].isWhitespace() || text[end].isWhitespace()
            )
        }
    }

    @Test
    fun c4ShortestLabelStandsOnTheHeadingLineAt412And1() {
        open(PL, widthDp = 412, fontScale = 1f, order = SortOrder.NAME_ASC)
        assertTrue("pill on the heading's line", pill().top < title().bottom)
        assertPillInFullAndOpensTheSortDialog(PL)
    }

    @Test
    fun c4LongestPolishLabelMovesUnderTheHeadingAt360And2() {
        open(PL, widthDp = 360, fontScale = 2f, order = SortOrder.DOCUMENT_DATE_DESC)
        assertLongest(SortOrder.DOCUMENT_DATE_DESC)
        assertTrue("pill under the heading", pill().top >= title().bottom)
        assertPillInFullAndOpensTheSortDialog(PL)
    }

    @Test
    fun c4LongestGermanLabelMovesUnderTheHeadingAt360And2() {
        open(DE, widthDp = 360, fontScale = 2f, order = SortOrder.DOCUMENT_DATE_DESC)
        assertLongest(SortOrder.DOCUMENT_DATE_DESC)
        assertTrue("pill under the heading", pill().top >= title().bottom)
        assertPillInFullAndOpensTheSortDialog(DE)
    }

    /** C3: at most three lines, the full name in semantics, nothing of the hero's text clipped. */
    private fun c3(locale: String, widthDp: Int, fontScale: Float) {
        open(locale, widthDp, fontScale, order = SortOrder.DATE_DESC)
        val name = node(FolderInteriorTestTags.HeroName)
        assertEquals(LONG_NAME, name.fetchSemanticsNode().config.getOrNull(SemanticsProperties.Text)?.joinToString())
        val layout = layoutOf(name)
        assertTrue("name lines ${layout.lineCount}", layout.lineCount <= 3)
        val hero = composeRule.onNodeWithTag(FolderInteriorTestTags.Hero).fetchSemanticsNode().boundsInRoot
        listOf(FolderInteriorTestTags.HeroName, FolderInteriorTestTags.HeroCount).forEach { tag ->
            val text = node(tag)
            val bounds = text.fetchSemanticsNode().boundsInRoot
            val textLayout = layoutOf(text)
            assertTrue("$tag inside the hero: $bounds in $hero", bounds.top >= hero.top && bounds.bottom <= hero.bottom)
            assertTrue("$tag laid out in its box", textLayout.size.height <= bounds.height + 1f)
        }
        // The name may end in an ellipsis on its third line (section 4: max 3 lines, ellipsis); the
        // count is never cut.
        assertFalse("count height overflow", layoutOf(node(FolderInteriorTestTags.HeroCount)).didOverflowHeight)
        if (layout.didOverflowHeight) {
            assertEquals("an ellipsized name uses its three lines", 3, layout.lineCount)
            assertTrue("the third line ends in an ellipsis", layout.isLineEllipsized(2))
        }
        assertEquals("count in one line", 1, layoutOf(node(FolderInteriorTestTags.HeroCount)).lineCount)
    }

    private fun assertPillInFullAndOpensTheSortDialog(locale: String) {
        val pillNode = composeRule.onNodeWithTag(FolderInteriorTestTags.SortPill, useUnmergedTree = true)
        val pillBounds = pillNode.fetchSemanticsNode().boundsInRoot
        assertTrue("pill target ${pillBounds.height / forcedDensity} dp", pillBounds.height / forcedDensity >= 48f - 0.5f)
        val root = composeRule.onRoot().fetchSemanticsNode().boundsInRoot
        assertTrue("pill inside the screen", pillBounds.right <= root.right + 1f && pillBounds.left >= 0f)
        val label = node(FolderInteriorTestTags.SortLabel)
        val layout = layoutOf(label)
        // didOverflowWidth reports true for wrap-content text that fits; the box comparison does not.
        val labelBounds = label.fetchSemanticsNode().boundsInRoot
        assertTrue("label laid out in its box", layout.size.width <= labelBounds.width + 1f)
        assertTrue("label inside the pill", labelBounds.left >= pillBounds.left && labelBounds.right <= pillBounds.right)
        assertFalse("label height overflow", layout.didOverflowHeight)
        (0 until layout.lineCount).forEach { line -> assertFalse("line $line ellipsized", layout.isLineEllipsized(line)) }

        pillNode.performClick()
        scene.settle()
        // The dialog's window may resolve its strings in the forced or in the activity's locale.
        val titles = setOf(localized(locale, R.string.sort_title), scene.string(R.string.sort_title))
        assertEquals("today's sort dialog", 1, titles.sumOf { scene.count(hasText(it)) })
        scene.dismissSheet()
    }

    private fun assertLongest(order: SortOrder) {
        val widest = labelWidths.maxBy { it.value }.key
        assertEquals("widest label among $labelWidths", order, widest)
    }

    private fun open(locale: String, widthDp: Int, fontScale: Float, order: SortOrder) {
        scene.start(folders = listOf(FolderItem(FOLDER, LONG_NAME, 1L)), documents = documents()) { content ->
            val metrics = composeRule.activity.resources.displayMetrics
            forcedDensity = metrics.widthPixels.toFloat() / widthDp
            DeviceConfigurationOverride(
                DeviceConfigurationOverride.FontScale(fontScale) then
                    DeviceConfigurationOverride.Locales(LocaleList(locale))
            ) {
                val base = LocalDensity.current
                CompositionLocalProvider(LocalDensity provides Density(forcedDensity, base.fontScale)) {
                    ScannerAppTheme {
                        val measurer = rememberTextMeasurer()
                        val style = MaterialTheme.typography.labelLarge
                        val labels = SortOrder.entries.associateWith { androidx.compose.ui.res.stringResource(it.labelRes()) }
                        labelWidths = labels.mapValues { (_, text) -> measurer.measure(text, style).size.width }
                        content()
                    }
                }
            }
        }
        composeRule.runOnUiThread { scene.viewModel.onAction(DocumentsAction.ChangeSortOrder(order)) }
        composeRule.onNodeWithTag(DocumentListTestTags.SegmentFolders).performClick()
        scene.settle()
        composeRule.onNodeWithTag(FolderHubTestTags.tile(FOLDER)).performClick()
        scene.settle()
    }

    private fun node(tag: String): SemanticsNodeInteraction = composeRule.onNodeWithTag(tag, useUnmergedTree = true)

    private fun pill(): Rect = node(FolderInteriorTestTags.SortPill).fetchSemanticsNode().boundsInRoot

    private fun title(): Rect = node(FolderInteriorTestTags.HeadingTitle).fetchSemanticsNode().boundsInRoot

    private fun layoutOf(node: SemanticsNodeInteraction): TextLayoutResult {
        val results = mutableListOf<TextLayoutResult>()
        node.fetchSemanticsNode().config[SemanticsActions.GetTextLayoutResult].action?.invoke(results)
        return results.single()
    }

    private fun localized(tag: String, id: Int): String = composeRule.activity.createConfigurationContext(
        Configuration(composeRule.activity.resources.configuration).apply { setLocale(Locale.forLanguageTag(tag)) }
    ).resources.getString(id)

    private companion object {
        const val PL = "pl-PL"
        const val DE = "de-DE"
        const val FOLDER = 1L
        const val LONG_NAME = "Dokumenty podatkowe za rok 2025!"
        const val TAG = "FolderInteriorLayout"

        fun documents() = (1L..4L).map { id -> viewModelTestDocument(id = id, thumbnailRef = null, folderId = FOLDER) }
    }
}
