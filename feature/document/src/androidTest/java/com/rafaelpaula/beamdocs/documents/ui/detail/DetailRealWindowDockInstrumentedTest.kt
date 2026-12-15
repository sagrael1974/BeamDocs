package com.rafaelpaula.beamdocs.documents.ui.detail

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.systemBars
import androidx.compose.material3.SnackbarHostState
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.dp
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentDetailUiState
import com.rafaelpaula.beamdocs.documents.ui.detail.components.DetailBottomRailMaxWidth
import com.rafaelpaula.beamdocs.documents.ui.detail.components.DetailDockCapsuleTag
import com.rafaelpaula.beamdocs.documents.ui.detail.components.DetailOcrRowTag
import com.rafaelpaula.beamdocs.documents.ui.detail.components.DetailSmartTrayTestTag
import com.rafaelpaula.beamdocs.documents.ui.detail.components.DetailTopBarTag
import com.rafaelpaula.beamdocs.documents.ui.detail.components.DetailWorkspaceTestTags
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.Parameterized

/**
 * P2-AC4 (`podglad-b-screen`): the B dock in the device's own window, locale and font scale - nothing here
 * supplies a layout value. The run script sets the window (`wm size`), the system font scale and the app's
 * locale, then runs this class per configuration: Polish and German at 100, 150 and 200 % on a 360 dp portrait
 * window, a short landscape window, a wide window and a rotated window with three-button navigation. In each, every dock label and the OCR label are whole, the four actions
 * are 48 dp targets that do not overlap and sit inside the capsule, the capsule, the OCR row and the Smart
 * suggestion are inside the window and above one another, capsule and OCR row stay within 520 dp, Back stays clear
 * of a side navigation bar, and in a short landscape window the dock sits beside the page.
 */
@RunWith(Parameterized::class)
class DetailRealWindowDockInstrumentedTest(private val dark: Boolean) {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private var sideInsetsPx = 0 to 0

    private val case: String
        get() = composeRule.activity.resources.configuration.let {
            "${it.locales[0]} ${it.fontScale}x ${it.screenWidthDp}x${it.screenHeightDp}dp dark=$dark"
        }

    @Test
    fun theDockFitsThisWindowLocaleAndFontScale() {
        composeRule.setContent {
            val density = LocalDensity.current
            val direction = LocalLayoutDirection.current
            sideInsetsPx = WindowInsets.systemBars.getLeft(density, direction) to WindowInsets.systemBars.getRight(density, direction)
            HostedDetailInB(
                dark = dark,
                uiState = DocumentDetailUiState.Success(document = hostedSmartDocument(), isSmartSuggestionHandled = false),
                snackbarHostState = SnackbarHostState()
            )
        }
        composeRule.mainClock.advanceTimeBy(TraySettleMillis)
        composeRule.waitForIdle()

        val root = composeRule.onRoot().fetchSemanticsNode().boundsInRoot
        val capsule = bounds(DetailDockCapsuleTag)
        val row = bounds(DetailOcrRowTag)
        val tray = bounds(DetailSmartTrayTestTag)
        listOf("capsule" to capsule, "OCR row" to row, "Smart suggestion" to tray).forEach { (name, rect) ->
            assertTrue("$case: $name $rect inside $root", rect.left >= root.left - Tolerance && rect.right <= root.right + Tolerance &&
                rect.top >= root.top - Tolerance && rect.bottom <= root.bottom + Tolerance)
        }
        assertTrue("$case: tray over capsule", tray.bottom <= capsule.top + Tolerance)
        val maxRow = with(composeRule.density) { DetailBottomRailMaxWidth.toPx() }
        assertTrue("$case: capsule ${capsule.width} capped at $maxRow", capsule.width <= maxRow + Tolerance)
        assertTrue("$case: OCR row ${row.width} capped at $maxRow", row.width <= maxRow + Tolerance)
        val back = composeRule.onNode(
            hasContentDescription(string(R.string.cd_back_button)) and hasClickAction() and hasAnyAncestor(hasTestTag(DetailTopBarTag))
        ).fetchSemanticsNode().boundsInRoot
        assertTrue("$case: Back $back clear of the side bars $sideInsetsPx", back.left >= sideInsetsPx.first - Tolerance &&
            back.right <= root.right - sideInsetsPx.second + Tolerance)
        assertTrue("$case: OCR row over tray", row.bottom <= tray.top + Tolerance)

        val minimum = with(composeRule.density) { MinTarget.toPx() }
        val items = DockDescriptions.map { id ->
            composeRule.onNode(hasContentDescription(string(id)) and hasClickAction()).fetchSemanticsNode().boundsInRoot
        }
        items.forEachIndexed { index, item ->
            assertTrue("$case: item $index $item is a target", item.width >= minimum - 1 && item.height >= minimum - 1)
            assertTrue("$case: item $index $item inside $capsule", item.left >= capsule.left - Tolerance &&
                item.right <= capsule.right + Tolerance && item.top >= capsule.top - Tolerance && item.bottom <= capsule.bottom + Tolerance)
        }
        items.forEachIndexed { i, a ->
            items.drop(i + 1).forEach { b ->
                val shared = a.intersect(b)
                assertFalse("$case: $a overlaps $b", shared.width > Tolerance && shared.height > Tolerance)
            }
        }
        (DockLabels.map(::string) + ocrLabel()).forEach { label -> assertWhole(label) }

        if (root.width > root.height) {
            val column = bounds(DetailWorkspaceTestTags.SideColumn)
            val preview = bounds(DetailWorkspaceTestTags.Preview)
            assertTrue("$case: dock beside the page", preview.right <= column.left + Tolerance)
            assertTrue("$case: capsule in the side column", capsule.left >= column.left - Tolerance && capsule.right <= column.right + Tolerance)
        }
    }

    private fun assertWhole(label: String) {
        val node = composeRule.onNodeWithText(label, useUnmergedTree = true).fetchSemanticsNode()
        val layouts = mutableListOf<TextLayoutResult>()
        node.config[SemanticsActions.GetTextLayoutResult].action?.invoke(layouts)
        val layout = layouts.single()
        assertFalse("$case: '$label' ellipsized", layout.isLineEllipsized(layout.lineCount - 1))
        assertTrue("$case: '$label' cut ${layout.size} vs ${node.size}", layout.size.height <= node.size.height + 1)
    }

    private fun ocrLabel(): String = string(R.string.ocr_text_show)

    private fun bounds(tag: String): Rect = composeRule.onNodeWithTag(tag, useUnmergedTree = true).fetchSemanticsNode().boundsInRoot

    private fun string(id: Int): String = composeRule.activity.getString(id)

    companion object {
        private const val Tolerance = 1f
        private val MinTarget = 48.dp
        private const val TraySettleMillis = 2_000L
        private val DockDescriptions = listOf(
            R.string.cd_share_document,
            R.string.fill_sign_title,
            R.string.post_scan_action_add_reminder,
            R.string.post_scan_more_actions
        )
        private val DockLabels = listOf(
            R.string.post_scan_action_share,
            R.string.fill_sign_action_short,
            R.string.post_scan_action_add_reminder,
            R.string.post_scan_action_more
        )

        @JvmStatic
        @Parameterized.Parameters(name = "dark={0}")
        fun cases(): List<Array<Any>> = listOf(arrayOf(false), arrayOf(true))
    }
}
