package com.rafaelpaula.beamdocs.settings.ui

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Switch
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.click
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.rafaelpaula.beamdocs.core.ui.icons.BeamIcons
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Every way `GroupedSettingsRow` is called today, at normal and at twice the font size: which part
 * is the touch target, and what a touch on each visible text does.
 *
 * The configurations mirror the call sites: navigation rows (Data & Backup, Privacy protection), a
 * value (theme, language), an external icon (About), a switch at the end (App Lock, screenshots, QA),
 * a trailing label and a trailing switch that are not at the end (the Backup folder and automatic
 * copies rows), and an informational row without a click (the signature privacy note).
 */
@RunWith(AndroidJUnit4::class)
class GroupedSettingsRowInstrumentedTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private var fontScale by mutableStateOf(1f)
    private var rowClicks = 0
    private var switchChanges = 0

    @Test
    fun aNavigationRow_isOneTargetOverTheWholeRow() = atBothScales({
        GroupedSettingsRow(icon = BeamIcons.Backup, title = TITLE, subtitle = SUBTITLE, last = true, onClick = { rowClicks++ })
    }) { scale ->
        assertWholeRowIsTheTarget(scale)
        assertEveryTextTapsTheRow(scale)
    }

    @Test
    fun aValueRow_isOneTargetOverTheWholeRow() = atBothScales({
        GroupedSettingsRow(
            icon = BeamIcons.Theme,
            title = TITLE,
            trailing = GroupedRowTrailing(value = VALUE),
            last = true,
            onClick = { rowClicks++ }
        )
    }) { scale ->
        assertWholeRowIsTheTarget(scale)
        assertEveryTextTapsTheRow(scale)
    }

    @Test
    fun anExternalRow_isOneTargetOverTheWholeRow() = atBothScales({
        GroupedSettingsRow(
            icon = null,
            title = TITLE,
            trailing = GroupedRowTrailing(icon = BeamIcons.External),
            last = true,
            onClick = { rowClicks++ }
        )
    }) { scale ->
        assertWholeRowIsTheTarget(scale)
        assertEveryTextTapsTheRow(scale)
    }

    /** Unchanged behaviour: with the switch at the end, the switch owns the touch and the row has none. */
    @Test
    fun aSwitchAtTheEnd_ownsTheTouch() = atBothScales({
        GroupedSettingsRow(
            icon = BeamIcons.Lock,
            title = TITLE,
            subtitle = SUBTITLE,
            trailing = GroupedRowTrailing(content = { TestSwitch() }, atEnd = true),
            last = true,
            onClick = { rowClicks++ }
        )
    }) { scale ->
        composeRule.onAllNodes(IsButton).assertCountEquals(0)
        assertTextTapsDoNothing(scale)
        assertSwitchTapChangesOnlyTheSwitch(scale)
    }

    /** At twice the font size the label drops below the labels; it must stay part of the target. */
    @Test
    fun aTrailingLabel_staysInsideTheTargetWhenItMovesBelowTheRow() = atBothScales({
        GroupedSettingsRow(
            icon = null,
            title = TITLE,
            subtitle = SUBTITLE,
            trailing = GroupedRowTrailing(content = { androidx.compose.material3.Text(LABEL) }),
            last = true,
            onClick = { rowClicks++ }
        )
    }) { scale ->
        assertWholeRowIsTheTarget(scale)
        assertEveryTextTapsTheRow(scale)
    }

    @Test
    fun aTrailingSwitchNotAtTheEnd_keepsItsOwnTouchInsideTheRowTarget() = atBothScales({
        GroupedSettingsRow(
            icon = null,
            title = TITLE,
            subtitle = SUBTITLE,
            forceExpandedText = true,
            trailing = GroupedRowTrailing(content = { TestSwitch() }),
            last = true,
            onClick = { rowClicks++ }
        )
    }) { scale ->
        assertWholeRowIsTheTarget(scale)
        assertEveryTextTapsTheRow(scale)
        assertSwitchTapChangesOnlyTheSwitch(scale)
    }

    @Test
    fun anInformationalRow_hasNoTarget() = atBothScales({
        GroupedSettingsRow(icon = BeamIcons.Lock, title = TITLE, subtitle = SUBTITLE, forceExpandedText = true, last = true)
    }) { scale ->
        composeRule.onAllNodes(hasClickAction()).assertCountEquals(0)
        assertTextTapsDoNothing(scale)
    }

    /**
     * P2-AC2 (Options in B): a one-line row is 64 dp at 1x, whatever its content needs (the 44 dp
     * disc and the padding need 60), and the large-text minimum at 2x.
     */
    @Test
    fun aOneLineRow_isAtLeast64dpAt1x() = atBothScales({
        GroupedSettingsRow(
            icon = BeamIcons.Theme,
            title = VALUE,
            trailing = GroupedRowTrailing(value = VALUE),
            last = true,
            onClick = { rowClicks++ }
        )
    }) { scale ->
        val height = composeRule.onNodeWithTag(HOST).getUnclippedBoundsInRoot().height
        val minimum = if (scale == 1f) 64.dp else 88.dp
        assertTrue("x$scale: row $height, minimum $minimum", height >= minimum)
    }

    private fun atBothScales(row: @Composable () -> Unit, check: (Float) -> Unit) {
        composeRule.setContent {
            SettingsTestScene(fontScale = fontScale) {
                Column(modifier = Modifier.fillMaxWidth().testTag(HOST)) { row() }
            }
        }
        listOf(1f, 2f).forEach { scale ->
            composeRule.runOnIdle { fontScale = scale }
            composeRule.waitForIdle()
            check(scale)
        }
    }

    private fun assertWholeRowIsTheTarget(scale: Float) {
        val host = composeRule.onNodeWithTag(HOST).getUnclippedBoundsInRoot()
        val target = composeRule.onNode(IsButton).getUnclippedBoundsInRoot()
        val message = "x$scale: target $target, row $host"
        assertEquals(message, host.top.value, target.top.value, 0.5f)
        assertEquals(message, host.bottom.value, target.bottom.value, 0.5f)
        assertEquals(message, host.left.value, target.left.value, 0.5f)
        assertEquals(message, host.right.value, target.right.value, 0.5f)
        assertTrue(message, target.height >= 48.dp)
    }

    private fun assertEveryTextTapsTheRow(scale: Float) {
        texts().forEach { text ->
            val before = composeRule.runOnIdle { rowClicks }
            tapText(text)
            assertEquals("x$scale: touching '$text'", before + 1, composeRule.runOnIdle { rowClicks })
        }
    }

    private fun assertTextTapsDoNothing(scale: Float) {
        texts().forEach { text ->
            tapText(text)
            assertEquals("x$scale: touching '$text'", 0, composeRule.runOnIdle { rowClicks })
        }
    }

    private fun assertSwitchTapChangesOnlyTheSwitch(scale: Float) {
        val clicksBefore = composeRule.runOnIdle { rowClicks }
        val changesBefore = composeRule.runOnIdle { switchChanges }
        composeRule.onNode(isToggleable()).performTouchInput { click(center) }
        composeRule.runOnIdle {
            assertEquals("x$scale: switch changes", changesBefore + 1, switchChanges)
            assertEquals("x$scale: row clicks after the switch", clicksBefore, rowClicks)
        }
    }

    private fun texts(): List<String> =
        composeRule.onAllNodes(HasTextLayout, useUnmergedTree = true).fetchSemanticsNodes()
            .map { it.textValue() }
            .also { assertTrue("no text rendered", it.isNotEmpty()) }

    private fun tapText(text: String) {
        composeRule.onNode(hasText(text) and HasTextLayout, useUnmergedTree = true)
            .performTouchInput { click(center) }
        composeRule.waitForIdle()
    }

    @Composable
    private fun TestSwitch() {
        Switch(checked = false, onCheckedChange = { switchChanges++ })
    }

    private companion object {
        const val HOST = "row-host"
        const val TITLE = "Folder kopii zapasowych dokumentów na tym urządzeniu"
        const val SUBTITLE = "Utracono dostęp. Wybierz folder ponownie, aby kopie znów działały."
        const val VALUE = "Systemowy"
        const val LABEL = "Wybierz ponownie"
        val IsButton = SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button)
    }
}
