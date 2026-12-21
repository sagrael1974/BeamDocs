package com.rafaelpaula.beamdocs.settings.ui

import android.util.Log
import androidx.activity.ComponentActivity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.isPopup
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.performClick
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.font.FontWeight
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.rafaelpaula.beamdocs.core.preferences.ThemeMode
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.settings.ui.components.SettingsThemeChoiceTags
import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * M1-AC3 on the real control inside the real Opcje root, in both forms: one group named "Motyw" (the
 * name read once), three `Role.RadioButton` options of which exactly one is selected and it follows
 * the stored mode, every option at least 48 dp in both directions, the selected option told apart
 * without colour, no value text, no other target on the row and no sheet. Synthetic state only.
 */
@RunWith(AndroidJUnit4::class)
class SettingsThemeChoiceSemanticsInstrumentedTest {
    @get:Rule val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val host = ThemeChoiceHost(composeRule)
    private val density get() = composeRule.density.density

    private fun semanticsOfTheForm(widthDp: Int, fontScale: Float, form: String) {
        host.show("pl", widthDp, fontScale)
        assertEquals(form, host.form())
        val tag = if (form == "switch") SettingsThemeChoiceTags.Switch else SettingsThemeChoiceTags.RadioRows
        // One node carries the name, it is the tagged selectable group, and nothing else reads "Motyw".
        val named = composeRule.onAllNodes(hasContentDescription(host.title), useUnmergedTree = true).fetchSemanticsNodes()
        assertEquals("nodes named '${host.title}'", 1, named.size)
        val group = named.single()
        assertEquals(tag, group.config.getOrElseNullable(SemanticsProperties.TestTag) { null })
        assertTrue("the named node is not a selectable group", SemanticsProperties.SelectableGroup in group.config)
        // The visible title is drawn, but under a node that clears its semantics, so accessibility skips it.
        val titleTexts = composeRule.onAllNodes(hasText(host.title), useUnmergedTree = true).fetchSemanticsNodes()
        assertEquals("visible title text nodes", 1, titleTexts.size)
        assertTrue("the visible title is not cleared from accessibility", titleTexts.single().parent?.config?.isClearingSemantics == true)
        assertEquals("merged nodes reading the title", 1, composeRule.onAllNodes(hasText(host.title) or hasContentDescription(host.title)).fetchSemanticsNodes().size)
        // Three radio options inside the group, named by their labels, exactly one selected.
        val radios = composeRule.onAllNodes(
            SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.RadioButton) and hasAnyAncestor(hasContentDescription(host.title))
        ).fetchSemanticsNodes()
        assertEquals("radio options in the group", 3, radios.size)
        host.modes.forEach { mode ->
            val merged = composeRule.onNode(hasTestTag(SettingsThemeChoiceTags.option(mode))).fetchSemanticsNode()
            assertEquals(Role.RadioButton, merged.config.getOrElseNullable(SemanticsProperties.Role) { null })
            assertEquals("name of $mode", host.label(mode), merged.textValue())
            val bounds = merged.boundsInRoot
            Log.i(TAG, "AC3 $form $mode option ${"%.1f".format(bounds.width / density)} x ${"%.1f".format(bounds.height / density)} dp")
            assertTrue("$mode width ${bounds.width / density} dp < 48", bounds.width >= BeamUi.minTouchTarget.value * density - 0.5f)
            assertTrue("$mode height ${bounds.height / density} dp < 48", bounds.height >= BeamUi.minTouchTarget.value * density - 0.5f)
        }
        listOf(ThemeMode.SYSTEM, ThemeMode.DARK, ThemeMode.LIGHT).forEach { stored ->
            host.scene.update { host.stored = stored }
            assertEquals("selected options with $stored stored", listOf(stored), host.modes.filter { host.isSelected(it) })
        }
        // No value text: the label of the stored mode is drawn once, inside its option.
        host.scene.update { host.stored = ThemeMode.SYSTEM }
        val systemTexts = composeRule.onAllNodes(hasText(host.label(ThemeMode.SYSTEM)) and HasTextLayout, useUnmergedTree = true).fetchSemanticsNodes()
        assertEquals("texts reading '${host.label(ThemeMode.SYSTEM)}'", 1, systemTexts.size)
        // No other target on the row: the only click targets from the title line down to the group's end are the options.
        val rowTop = group.boundsInRoot.top - BeamUi.settingsGroupedRowMinHeight.value * density
        val targets = composeRule.onAllNodes(hasClickAction()).fetchSemanticsNodes()
            .filter { it.boundsInRoot.center.y in rowTop..group.boundsInRoot.bottom }
            .map { it.config.getOrElse(SemanticsProperties.TestTag) { "untagged '${it.textValue()}'" } }
        assertEquals(host.modes.map { SettingsThemeChoiceTags.option(it) }.sorted(), targets.sorted())
        // No sheet: a tap stays on the row.
        host.option(ThemeMode.DARK).performClick()
        assertEquals(0, composeRule.onAllNodes(isDialog() or isPopup()).fetchSemanticsNodes().size)
        assertEquals(listOf(ThemeMode.DARK), host.calls())
    }

    @Test fun switchFormIsOneNamedGroupOfThreeRadioOptionsOfAtLeast48dp() = semanticsOfTheForm(412, 1f, "switch")

    @Test fun radioRowFormIsOneNamedGroupOfThreeRadioOptionsOfAtLeast48dp() = semanticsOfTheForm(360, 2f, "radio")

    /** The selected segment is a raised pill with the heavier label style: its label weight and, in light, its luminance differ. */
    @Test fun theSelectedSegmentDiffersByMoreThanColour() {
        host.show("pl", 412, 1f)
        assertEquals("switch", host.form())
        listOf(ThemeMode.LIGHT, ThemeMode.DARK).forEach { look ->
            host.scene.update { host.scene.mode = look }
            host.reveal()
            val selected = weight(ThemeMode.SYSTEM)
            val idle = weight(ThemeMode.LIGHT)
            val image = host.image()
            fun inside(mode: ThemeMode) = host.optionNode(mode).boundsInRoot.let { image.rgbAt(it.left + 4f * density, it.center.y) }
            val pill = luminanceOf(inside(ThemeMode.SYSTEM))
            val track = luminanceOf(inside(ThemeMode.DARK))
            Log.i(TAG, "AC3 switch $look: label weight selected $selected idle $idle, pill luminance ${"%.3f".format(pill)} track ${"%.3f".format(track)}")
            assertTrue("$look selected label weight $selected not heavier than $idle", selected > idle)
            if (look == ThemeMode.LIGHT) assertTrue("light pill luminance $pill equals track $track", abs(pill - track) >= 0.02)
        }
    }

    /** In the radio-row form the selected row carries the filled radio mark: its centre differs in luminance. */
    @Test fun theSelectedRadioRowCarriesItsMark() {
        host.show("pl", 360, 2f)
        assertEquals("radio", host.form())
        listOf(ThemeMode.LIGHT, ThemeMode.DARK).forEach { look ->
            host.scene.update { host.scene.mode = look }
            host.reveal()
            val image = host.image()
            // The radio mark is the row's first child: 2 dp padding around a 20 dp mark.
            fun mark(mode: ThemeMode) = host.optionNode(mode).boundsInRoot.let { luminanceOf(image.rgbAt(it.left + 12f * density, it.center.y)) }
            val on = mark(ThemeMode.SYSTEM)
            val offs = listOf(mark(ThemeMode.LIGHT), mark(ThemeMode.DARK))
            Log.i(TAG, "AC3 radio $look: mark centre luminance selected ${"%.3f".format(on)} others $offs")
            offs.forEach { assertTrue("$look selected mark $on vs unselected $it", abs(on - it) >= 0.1) }
        }
    }

    private fun weight(mode: ThemeMode): Int {
        val layouts = mutableListOf<TextLayoutResult>()
        host.labelNode(mode).config[SemanticsActions.GetTextLayoutResult].action?.invoke(layouts)
        return (layouts.single().layoutInput.style.fontWeight ?: FontWeight.Normal).weight
    }

    private companion object {
        const val TAG = "M1ThemeSemantics"
    }
}
