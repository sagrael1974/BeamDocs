package com.rafaelpaula.beamdocs.navigation

import android.util.Log
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.rafaelpaula.beamdocs.core.preferences.ThemeMode
import com.rafaelpaula.beamdocs.core.ui.R as CoreUiR
import com.rafaelpaula.beamdocs.core.ui.theme.ScannerAppTheme
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * `postscan-b-screen` P2-AC8: the hosted review in PL / DE / EN x 360 / 412 dp x 100 / 150 / 200 %
 * with a two-line name. The title takes one or two lines and is never shortened (B6); the name and
 * the folder value are never clipped; the Save bar is one row (Discard first, Save the rest, 10 dp
 * apart, side by side) or a full-width stack (Save above Discard, 12 dp apart) as B4 decides: 150 %
 * and 200 % stack on these phone widths (today's font-scale policy, F09), at 100 % the measured
 * buttons decide. The observed matrix is logged under the tag `PostScanMatrix`.
 */
@RunWith(AndroidJUnit4::class)
class PostScanReviewLayoutMatrixInstrumentedTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun everyCellFitsAndTheBarIsARowOrAStack() {
        // Always a fixed width: the box below lays out unbounded, as the shell scene does for wide cells.
        val config = mutableStateOf(ShellConfig(width = 412.dp))
        val controller = RecordingReviewController(syntheticReviewDocument(name = LONG_NAME))
        val previewViewModel = syntheticPreviewViewModel()
        val counts = ReviewHostCounts()
        composeRule.setContent {
            val base = LocalContext.current
            val current = config.value
            val context = remember(base, current) { configuredContext(base, current) }
            CompositionLocalProvider(
                LocalContext provides context,
                LocalConfiguration provides context.resources.configuration,
                LocalDensity provides Density(context)
            ) {
                ScannerAppTheme(themeMode = ThemeMode.LIGHT) {
                    val width = current.width
                    Box(Modifier.fillMaxSize().wrapContentWidth(Alignment.Start, unbounded = true)) {
                        Box(Modifier.width(width ?: 412.dp).fillMaxHeight()) {
                            HostedPostScanReview(controller, previewViewModel, counts)
                        }
                    }
                }
            }
        }
        val cells = mutableListOf<String>()
        listOf("pl", "de", "en").forEach { language ->
            listOf(360.dp, 412.dp).forEach { width ->
                listOf(1f, 1.5f, 2f).forEach { scale ->
                    val cell = ShellConfig(width = width, fontScale = scale, locale = Locale.forLanguageTag(language))
                    composeRule.runOnIdle { config.value = cell }
                    composeRule.waitForIdle()
                    cells += assertCell("$language ${width.value.toInt()} dp x$scale", cell)
                }
            }
        }
        Log.i("PostScanMatrix", cells.joinToString("\n"))
    }

    private fun assertCell(what: String, cell: ShellConfig): String {
        val title = node(hasTestTag(PostScanTags.Title))
        val titleLayout = title.textLayout()
        assertTrue("$what title lines ${titleLayout.lineCount}", titleLayout.lineCount in 1..2)
        assertNotShortened("$what title", title)

        val name = node(hasTestTag(PostScanTags.NameField))
        assertNotShortened("$what name", name)
        assertInside("$what name in its card", node(hasTestTag(PostScanTags.NameCard)).boundsInRoot, name.boundsInRoot)

        val noFolder = configuredContext(composeRule.activity, cell).getString(CoreUiR.string.no_folder)
        val folderValue = node(hasText(noFolder) and hasAnyAncestor(hasTestTag(PostScanTags.FolderCard)))
        assertNotShortened("$what folder value", folderValue)
        assertInside("$what folder value in its card", node(hasTestTag(PostScanTags.FolderCard)).boundsInRoot, folderValue.boundsInRoot)

        val bar = node(hasTestTag(PostScanTags.SaveBar)).boundsInRoot
        val save = node(hasTestTag(PostScanTags.SaveAction)).boundsInRoot
        val discard = node(hasTestTag(PostScanTags.DiscardAction)).boundsInRoot
        assertInside("$what Save in the bar", bar, save)
        assertInside("$what Discard in the bar", bar, discard)
        val density = composeRule.density.density
        val stacked = save.bottom <= discard.top + 1f
        if (stacked) {
            assertEquals("$what stack gap", 12f * density, discard.top - save.bottom, 1.5f)
            assertEquals("$what stack: same width", save.width, discard.width, 1.5f)
        } else {
            assertEquals("$what row: same top", save.top, discard.top, 1.5f)
            assertEquals("$what row gap", 10f * density, save.left - discard.right, 1.5f)
            assertTrue("$what row: Discard narrower", discard.width < save.width)
        }
        if (cell.fontScale >= 1.5f) assertTrue("$what stacks (font-scale policy)", stacked)
        listOf(PostScanTags.SaveAction, PostScanTags.DiscardAction).forEach { tag ->
            val label = node(hasAnyAncestor(hasTestTag(tag)) and SemanticsMatcher("has text layout") { it.isText() })
            assertNotShortened("$what $tag label", label)
        }
        return "$what: title ${titleLayout.lineCount} line(s), bar ${if (stacked) "stack" else "row"}"
    }

    private fun SemanticsNode.isText(): Boolean =
        config.contains(androidx.compose.ui.semantics.SemanticsProperties.Text)

    private fun node(matcher: SemanticsMatcher): SemanticsNode {
        val nodes = composeRule.onAllNodes(matcher, useUnmergedTree = true).fetchSemanticsNodes()
        assertEquals("one ${matcher.description}", 1, nodes.size)
        return nodes.single()
    }

    private fun assertNotShortened(what: String, node: SemanticsNode) {
        val layout = node.textLayout()
        assertFalse("$what overflows its height", layout.didOverflowHeight)
        // Not `didOverflowWidth`: it reports overflow for wrap-content text that fits (as `hasVisualOverflow`).
        assertTrue("$what ellipsis", (0 until layout.lineCount).none { layout.isLineEllipsized(it) })
    }

    private fun assertInside(what: String, outer: Rect, inner: Rect) {
        val slack = 1f
        assertTrue(
            "$what: $inner outside $outer",
            inner.left >= outer.left - slack && inner.top >= outer.top - slack &&
                inner.right <= outer.right + slack && inner.bottom <= outer.bottom + slack
        )
    }

    private companion object {
        /** Wraps to two lines in the name card at 412 dp and 100 %. */
        const val LONG_NAME = "Umowa najmu mieszkania przy ulicy Przykładowej – 16.11.2026"
    }
}
