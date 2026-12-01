package com.rafaelpaula.beamdocs.navigation

import android.util.Log
import androidx.activity.ComponentActivity
import androidx.compose.material3.SnackbarDuration
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.click
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpRect
import androidx.compose.ui.unit.dp
import androidx.test.espresso.Espresso
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.rafaelpaula.beamdocs.core.ui.R as CoreUiR
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentSelectionChrome
import com.rafaelpaula.beamdocs.documents.ui.contract.SelectionBarPillTag
import java.util.Locale
import kotlin.math.abs
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * AC3 and AC7 of slice 2.3b: the selection bar in Redesign B stands in the shell's slot as a pill on
 * the tabs' line. At 100% with one row the pill is exactly 72 dp; the slot keeps the height it had
 * on the base commit 27708fbd for A (PL 412/1.0) and B (PL 412/1.5); entering selection, opening
 * and closing More and leaving keeps the slot, the viewport, the list end and Scan; the bar shares
 * the pill's bottom edge and, in A, the pill's start and Scan's end, in B/C both sides. The
 * snackbar clears the selection pill, then the tabs (A) or Scan (B/C), then nothing.
 */
@RunWith(AndroidJUnit4::class)
class BottomShellSelectionBarInstrumentedTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val scene = ShellScene()
    private val scans = mutableIntStateOf(0)

    /** A string as the scene shows it, in the scene's configured language. */
    private fun string(id: Int): String = configuredContext(composeRule.activity, scene.config.value).getString(id)

    /** A string of the More sheet: its window takes the activity's own context, as in the app. */
    private fun sheetString(id: Int): String = composeRule.activity.getString(id)

    private fun bounds(tag: String): DpRect = composeRule.onNodeWithTag(tag).getUnclippedBoundsInRoot()

    private fun scanBounds(): DpRect =
        composeRule.onNodeWithContentDescription(string(CoreUiR.string.cd_scan_fab)).getUnclippedBoundsInRoot()

    private val onePx: Dp get() = with(composeRule.density) { 1.toDp() }

    private fun start(config: ShellConfig) {
        scene.config.value = config
        scene.onScan = { scans.intValue += 1 }
        composeRule.setContent { ShellOverList(scene) }
        composeRule.waitForIdle()
    }

    private fun select(active: Boolean) {
        composeRule.runOnIdle { scene.selection.value = if (active) chrome else null }
        composeRule.waitForIdle()
    }

    private val chrome = DocumentSelectionChrome(selectedCount = 1, onClear = {}, onMove = {}, onShare = {}, onDelete = {})

    private fun slotDp(): Float = with(composeRule.density) { scene.anchor.slotHeightPx.toDp().value }

    @Test
    fun atOneHundredPercentTheSelectionPillIsSeventyTwoDp() {
        start(A)
        select(true)
        val pill = bounds(SelectionBarPillTag)
        assertNear("selection pill height", 72.dp, pill.bottom - pill.top)
    }

    @Test
    fun theSlotKeepsTheBaseHeightInAAndBAndThePinnedHeightInC() {
        // Measured on the base commit 27708fbd with this scene (anchor slot height, BeamDocs_D1,
        // density 2.625): A 231 px = 88.00 dp, B 234 px = 89.14 dp, C 432 px = 164.57 dp. C's bar has
        // three rows; it now stands 16 dp above the inset like the tabs, so its slot is pinned at the
        // new height (+19.81 dp) and the difference to the base goes to the AC8 list.
        listOf(A to 88.0f, B to 89.14f, C to C_SLOT_DP).forEach { (config, expected) ->
            scene.config.value = config
            if (config == A) composeRule.setContent { ShellOverList(scene) }
            composeRule.waitForIdle()
            val idle = slotDp()
            select(true)
            val selecting = slotDp()
            select(false)
            Log.i("SelectionBarSlot", "$config slot idle=$idle selecting=$selecting")
            assertEquals("$config slot", expected, idle, SlotToleranceDp)
            assertEquals("$config slot in selection", idle, selecting, onePx.value)
        }
    }

    @Test
    fun enteringSelectionOpeningMoreAndLeavingKeepsTheShellStill() {
        start(A)
        listOf(A, B, C).forEach { config ->
            composeRule.runOnIdle { scene.config.value = config }
            composeRule.waitForIdle()
            val shell = bounds(BottomShellTag)
            val list = bounds(ShellListTag)
            val listEnd = scene.listEndPadding
            val scan = scanBounds()
            val tabs = bounds(ShellNavPillTag)

            select(true)
            assertStill("$config entering", shell, list)
            composeRule.assertNoAccessibleNode(string(CoreUiR.string.cd_scan_fab))
            composeRule.onRoot().performTouchInput {
                click(Offset(((scan.left + scan.right) / 2).toPx(), ((scan.top + scan.bottom) / 2).toPx()))
            }
            assertEdges(config, bounds(SelectionBarPillTag), tabs, scan)

            composeRule.onNodeWithContentDescription(string(CoreUiR.string.cd_bulk_more)).performClick()
            composeRule.waitForIdle()
            composeRule.onNodeWithText(sheetString(CoreUiR.string.bulk_action_delete)).assertExists()
            assertStill("$config with More open", shell, list)
            Espresso.pressBack()
            composeRule.waitForIdle()
            composeRule.onAllNodesWithText(sheetString(CoreUiR.string.bulk_action_delete)).fetchSemanticsNodes().let {
                assertTrue("$config More closed", it.isEmpty())
            }
            assertStill("$config More closed", shell, list)

            select(false)
            assertStill("$config leaving", shell, list)
            assertEquals("$config list end", listEnd.value, scene.listEndPadding.value, onePx.value)
            val scanAfter = scanBounds()
            assertNear("$config Scan top", scan.top, scanAfter.top)
            assertNear("$config Scan start", scan.left, scanAfter.left)
        }
        assertEquals("Scan took no tap in selection", 0, scans.intValue)
    }

    @Test
    fun theSnackbarClearsTheSelectionPillThenTheTabsOrScanThenNothing() {
        listOf(A, B).forEach { config ->
            scene.config.value = config
            if (config == A) composeRule.setContent { ShellOverList(scene) }
            composeRule.waitForIdle()
            val tabs = bounds(ShellNavPillTag)
            val scan = scanBounds()
            select(true)
            val job = CoroutineScope(Dispatchers.Main).launch {
                scene.snackbar.showSnackbar("Moved", duration = SnackbarDuration.Indefinite)
            }
            composeRule.waitForIdle()
            val pill = bounds(SelectionBarPillTag)
            fun message(): DpRect = composeRule.onNodeWithText("Moved").getUnclippedBoundsInRoot()
            assertTrue("$config snackbar ${message().bottom} over the selection pill ${pill.top}", message().bottom <= pill.top + onePx)

            select(false)
            val cleared = if (config == A) tabs.top else scan.top
            assertTrue("$config snackbar ${message().bottom} over $cleared", message().bottom <= cleared + onePx)

            composeRule.runOnIdle { scene.normalShellVisible.value = false }
            composeRule.waitForIdle()
            assertEquals("$config nothing to clear with search open", 0, scene.anchor.clearancePx)
            assertTrue("$config snackbar left the old anchor", message().bottom > cleared + onePx)
            composeRule.runOnIdle { job.cancel(); scene.normalShellVisible.value = true }
            composeRule.waitForIdle()
        }
    }

    private fun assertStill(what: String, shell: DpRect, list: DpRect) {
        assertRectNear("$what slot", shell, bounds(BottomShellTag))
        assertRectNear("$what viewport", list, bounds(ShellListTag))
    }

    /** The selection pill shares the tabs' bottom; in A the pill's start and Scan's end, in B/C both sides. */
    private fun assertEdges(config: ShellConfig, selection: DpRect, tabs: DpRect, scan: DpRect) {
        assertNear("$config bottom", tabs.bottom, selection.bottom)
        assertNear("$config start", tabs.left, selection.left)
        val end = if (scene.anchor.barLayout?.scanBeside == true) scan.right else tabs.right
        assertNear("$config end", end, selection.right)
    }

    private fun assertRectNear(what: String, expected: DpRect, actual: DpRect) {
        assertNear("$what top", expected.top, actual.top)
        assertNear("$what bottom", expected.bottom, actual.bottom)
    }

    private fun assertNear(what: String, expected: Dp, actual: Dp) {
        assertTrue("$what: expected $expected, was $actual", abs((expected - actual).value) <= onePx.value + 0.01f)
    }

    private companion object {
        val PL: Locale = Locale.forLanguageTag("pl")
        val DE: Locale = Locale.forLanguageTag("de")
        val A = ShellConfig(width = 412.dp, fontScale = 1f, locale = PL)
        val B = ShellConfig(width = 412.dp, fontScale = 1.5f, locale = PL)
        val C = ShellConfig(width = 280.dp, fontScale = 2f, locale = DE)

        /** C after 2.3b (three rows), measured on BeamDocs_D1: 484 px at 2.625 = 184.38 dp. */
        const val C_SLOT_DP = 184.38f
        const val SlotToleranceDp = 0.5f
    }
}
