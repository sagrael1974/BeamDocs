package com.rafaelpaula.beamdocs.settings.ui

import android.content.res.Resources
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.click
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import androidx.compose.ui.unit.width
import com.rafaelpaula.beamdocs.core.settings.BackupFolderAccessState
import com.rafaelpaula.beamdocs.core.ui.R
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.Parameterized
import java.util.Locale

/**
 * Both Settings disclosures at twice the font size, once per shipped language: nothing is cut, the
 * list scrolls its last text fully into view, and a touch on each visible label - injected at the
 * label's own centre, so it goes through real hit testing rather than a semantics action - reaches
 * the control the label belongs to, whose target is at least 48 dp.
 *
 * The measured targets are logged under [TAG] for the per-language report.
 */
@RunWith(Parameterized::class)
class SettingsDisclosureLargeTextInstrumentedTest(private val languageTag: String) {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val locale: Locale = Locale.forLanguageTag(languageTag)
    private val fixture = BackupScreenFixture()
    private val resources: Resources by lazy { localizedContext(composeRule.activity, locale).resources }

    /** The longest lines the Backup screen can show: a lost folder under a switched-on mirror and an incomplete copy. */
    @Before
    fun longestBackupState() {
        fixture.settings = backupSettingsWithIssues().copy(
            autoBackupEnabled = true,
            folderAccessState = BackupFolderAccessState.ACCESS_LOST
        )
    }

    @Test
    fun backupCollapsed() {
        composeRule.setContent { SettingsTestScene(locale = locale, fontScale = 2f) { fixture.Content() } }

        assertNoTextCut(
            string(R.string.backup_choose_folder_again),
            string(R.string.backup_pdf_copies_desc),
            string(R.string.backup_auto_access_lost_enabled_desc),
            issuesText(),
            string(R.string.backup_android_folder_note)
        )
        // Since B1 the note sits under the folder in the first card; the last text is the collapsed status.
        assertScrollsFullyIntoView(issuesText())
        assertLabelTap(string(R.string.backup_choose_folder_again), "folder")
        assertLabelTap(string(R.string.backup_beamdocs_create_action), "create")
        assertLabelTap(string(R.string.backup_beamdocs_restore_action), "restoreFile")
        assertLabelToggles(string(R.string.backup_pdf_copies_title), R.string.settings_disclosure_expanded)
    }

    @Test
    fun backupExpanded() {
        composeRule.setContent { SettingsTestScene(locale = locale, fontScale = 2f) { fixture.Content() } }
        assertLabelToggles(string(R.string.backup_pdf_copies_title), R.string.settings_disclosure_expanded)

        assertNoTextCut(
            string(R.string.backup_pdf_auto_title),
            string(R.string.backup_auto_access_lost_enabled_desc),
            string(R.string.backup_pdf_copy_now_action),
            string(R.string.backup_pdf_restore_action),
            string(R.string.backup_android_folder_note)
        )
        assertScrollsFullyIntoView(string(R.string.backup_pdf_restore_action))
        assertLabelTap(string(R.string.backup_choose_folder_again), "folder")
        assertLabelTap(string(R.string.backup_pdf_auto_title), "auto:false")
        assertLabelTap(string(R.string.backup_auto_access_lost_enabled_desc), "auto:false")
        assertSwitchTap("auto:false")
        assertLabelTap(string(R.string.backup_pdf_copy_now_action), "copyNow")
        assertLabelTap(string(R.string.backup_pdf_restore_action), "restorePreview")
        assertLabelToggles(string(R.string.backup_pdf_copies_title), R.string.settings_disclosure_collapsed)
    }

    @Test
    fun welcomeDisclosure() {
        var continued = 0
        composeRule.setContent {
            SettingsTestScene(locale = locale, fontScale = 2f) {
                WelcomeValueScreen(mode = WelcomeValueMode.FirstRun, onContinue = { continued++ }, onClose = {})
            }
        }
        val label = string(R.string.welcome_value_details_toggle)
        list().performScrollToNode(hasText(label))
        composeRule.onNode(hasText(label) and HasTextLayout, useUnmergedTree = true).fetchSemanticsNode()
            .textCut()?.let { throw AssertionError("[$languageTag] cut: $it") }
        composeRule.onNode(hasText(label) and hasClickAction())
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button))
            .assert(hasState(R.string.settings_disclosure_collapsed))

        assertLabelToggles(label, R.string.settings_disclosure_expanded)
        list().performScrollToNode(hasText(label))
        assertLabelToggles(label, R.string.settings_disclosure_collapsed)

        composeRule.runOnIdle { assertEquals("[$languageTag] the disclosure must not continue", 0, continued) }
    }

    private fun assertNoTextCut(vararg mustInclude: String) {
        val seen = mutableSetOf<String>()
        val cut = linkedSetOf<String>()
        repeat(BACKUP_LIST_ITEMS) { index ->
            list().performScrollToIndex(index)
            composeRule.onAllNodes(HasTextLayout, useUnmergedTree = true).fetchSemanticsNodes().forEach { node ->
                seen += node.textValue()
                node.textCut()?.let(cut::add)
            }
        }
        log("texts checked ${seen.size}, cut ${cut.size}")
        assertTrue("[$languageTag] cut texts:\n${cut.joinToString("\n")}", cut.isEmpty())
        val missing = mustInclude.filterNot(seen::contains)
        assertTrue("[$languageTag] never rendered: $missing", missing.isEmpty())
    }

    private fun assertScrollsFullyIntoView(lastText: String) {
        list().performScrollToNode(hasText(lastText))
        repeat(END_SWIPES) { list().performTouchInput { swipeUp() } }
        composeRule.waitForIdle()
        val listBounds = list().getUnclippedBoundsInRoot()
        val bounds = composeRule.onNode(hasText(lastText) and HasTextLayout, useUnmergedTree = true)
            .getUnclippedBoundsInRoot()
        log("end of list: last text ${bounds.top}..${bounds.bottom}, list ${listBounds.top}..${listBounds.bottom}")
        assertTrue(
            "[$languageTag] '$lastText' spans ${bounds.top}..${bounds.bottom}, list ${listBounds.top}..${listBounds.bottom}",
            bounds.top >= listBounds.top && bounds.bottom <= listBounds.bottom
        )
    }

    /** Touches the visible label itself and expects exactly the call of the control it belongs to. */
    private fun assertLabelTap(label: String, expectedCall: String) {
        list().performScrollToNode(hasText(label))
        val labelNode = composeRule.onNode(hasText(label) and HasTextLayout, useUnmergedTree = true)
        labelNode.assertIsDisplayed()
        composeRule.runOnIdle { fixture.calls.clear() }
        labelNode.performTouchInput { click(center) }
        val calls = composeRule.runOnIdle { fixture.calls.toList() }
        val target = composeRule.onNode(hasText(label) and hasClickAction())
        assertTarget("'$label'", target, calls.toString())
        assertEquals("[$languageTag] touching the visible '$label'", listOf(expectedCall), calls)
    }

    /**
     * The switch draws 52 x 32 dp, and the row around it does the same thing. What matters is that
     * every touch in a 48 dp band centred on the switch reaches that one action, whether the switch or
     * the row takes it, so the band is touched at its centre and at both edges.
     */
    private fun assertSwitchTap(expectedCall: String) {
        list().performScrollToNode(isToggleable())
        val switch = composeRule.onNode(isToggleable())
        val bounds = switch.getUnclippedBoundsInRoot()
        val halfBand = with(composeRule.density) { (MinTouchTarget / 2 - 1.dp).toPx() }
        listOf(0f, -halfBand, halfBand).forEach { offset ->
            composeRule.runOnIdle { fixture.calls.clear() }
            switch.performTouchInput { click(Offset(center.x, center.y + offset)) }
            val calls = composeRule.runOnIdle { fixture.calls.toList() }
            log("touch switch ${bounds.width} x ${bounds.height} at centre ${offset.toInt()} px -> $calls")
            assertEquals("[$languageTag] touching ${offset.toInt()} px from the switch centre", listOf(expectedCall), calls)
        }
    }

    private fun assertLabelToggles(label: String, stateAfter: Int) {
        list().performScrollToNode(hasText(label))
        composeRule.onNode(hasText(label) and HasTextLayout, useUnmergedTree = true)
            .performTouchInput { click(center) }
        val toggle = composeRule.onNode(hasText(label) and hasClickAction())
        assertTarget("'$label'", toggle, string(stateAfter))
        toggle.assert(hasState(stateAfter))
    }

    private fun assertTarget(name: String, target: SemanticsNodeInteraction, outcome: String) {
        val bounds = target.getUnclippedBoundsInRoot()
        log("touch $name -> $outcome, target ${bounds.width} x ${bounds.height}")
        assertTrue(
            "[$languageTag] $name target is ${bounds.width} x ${bounds.height}",
            bounds.width >= MinTouchTarget - TouchTargetRounding && bounds.height >= MinTouchTarget - TouchTargetRounding
        )
    }

    private fun list(): SemanticsNodeInteraction = composeRule.onNode(hasScrollToNodeAction())

    private fun hasState(stateRes: Int): SemanticsMatcher =
        SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, string(stateRes))

    private fun string(id: Int, vararg args: Any): String = resources.getString(id, *args)

    private fun issuesText(): String =
        string(R.string.backup_last_completed_with_issues, BACKUP_EXPORTED, BACKUP_SKIPPED, BACKUP_FAILED)

    private fun log(message: String) {
        Log.i(TAG, "[$languageTag] $message")
    }

    companion object {
        const val TAG = "SettingsLargeText"
        private const val END_SWIPES = 3
        private val MinTouchTarget = 48.dp

        /** A height of 47.999992 dp is the same 48 dp, measured after the px round trip (Redesign B scene, API 33). */
        private val TouchTargetRounding = 0.01.dp

        /** Every shipped `values-*` directory; English is the default `values`. */
        @JvmStatic
        @Parameterized.Parameters(name = "{0}")
        fun languages(): List<String> = listOf("en", "de", "es", "fr", "it", "nl", "pl", "pt")
    }
}
