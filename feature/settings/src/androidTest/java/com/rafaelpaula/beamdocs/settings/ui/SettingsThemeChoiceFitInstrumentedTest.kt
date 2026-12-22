package com.rafaelpaula.beamdocs.settings.ui

import android.util.Log
import androidx.activity.ComponentActivity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.rafaelpaula.beamdocs.core.preferences.ThemeMode
import com.rafaelpaula.beamdocs.core.ui.components.BeamSegmentWidths
import com.rafaelpaula.beamdocs.core.ui.components.beamSegmentLabelsFit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * M1-AC4 on the real control inside the real Opcje root, Polish and German: at every width and font
 * scale every label is whole inside its option (one line in the switch, whole words in the radio
 * rows), and the radio rows show exactly when the rule, fed with the measured label widths and the
 * width the row gives the control, says a label does not fit its segment. Each language must show
 * both forms across its sizes, so a rule stuck on either answer fails. German fits the switch at
 * 360 and 412 dp up to font scale 2.0, so its radio side is proven at 320 dp (the narrowest common
 * phone width) and 2.0. Synthetic state only.
 */
@RunWith(AndroidJUnit4::class)
class SettingsThemeChoiceFitInstrumentedTest {
    @get:Rule val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val host = ThemeChoiceHost(composeRule)
    private val density get() = composeRule.density.density

    private fun formFollowsTheRule(localeTag: String, sizes: List<Pair<Int, Float>>) {
        host.show(localeTag, sizes.first().first, sizes.first().second)
        val forms = sizes.map { (width, scale) ->
            host.set(widthDp = width, fontScale = scale)
            val form = host.form()
            val widths = host.labelWidths
            val track = (host.group().boundsInRoot.width / density).dp
            val fits = beamSegmentLabelsFit(widths, track, BeamSegmentWidths.Proportional)
            val options = host.modes.joinToString { "%.1f".format(host.optionNode(it).boundsInRoot.width / density) }
            Log.i(TAG, "AC4 $localeTag ${width}dp x$scale: labels ${widths.joinToString { "%.1f".format(it.value) }} dp, track ${"%.1f".format(track.value)} dp, " +
                "rule fits $fits, form $form, option widths $options dp")
            assertEquals("$localeTag ${width}dp x$scale: form against the rule (fits $fits)", if (fits) "switch" else "radio", form)
            host.modes.forEach { mode -> assertWhole(mode, form, "$localeTag ${width}dp x$scale") }
            form
        }
        assertTrue("$localeTag shows no switch at $sizes: $forms", "switch" in forms)
        assertTrue("$localeTag shows no radio rows at $sizes: $forms", "radio" in forms)
    }

    /** The label is inside its option, not cut, on one line in the switch and broken only between words in the radio rows. */
    private fun assertWhole(mode: ThemeMode, form: String, at: String) {
        val node = host.labelNode(mode)
        assertNull("$at $form: label of $mode cut", node.textCut())
        assertTrue("$at $form: label of $mode outside its option", host.optionNode(mode).boundsInRoot.containsWithSlack(node.boundsInRoot))
        val layouts = mutableListOf<TextLayoutResult>()
        node.config[SemanticsActions.GetTextLayoutResult].action?.invoke(layouts)
        val layout = layouts.single()
        val text = layout.layoutInput.text.text
        if (form == "switch") assertEquals("$at switch: lines of '$text'", 1, layout.lineCount)
        (0 until layout.lineCount - 1).forEach { line ->
            val end = layout.getLineEnd(line)
            assertTrue("$at $form: '$text' broken mid-word at $end", text[end - 1].isWhitespace() || text.getOrNull(end)?.isWhitespace() == true)
        }
    }

    @Test fun polishFormFollowsTheRuleAndEveryLabelIsWhole() = formFollowsTheRule("pl", SIZES)

    @Test fun germanFormFollowsTheRuleAndEveryLabelIsWhole() = formFollowsTheRule("de", SIZES)

    /** Captures of the finished root for the product owner; pulled by the worker, never committed. */
    @Test fun capturesTheFinishedRoot() {
        host.show("pl", 412, 1f)
        listOf(ThemeMode.LIGHT, ThemeMode.DARK).forEach { look ->
            host.scene.update { host.scene.mode = look }
            host.reveal()
            host.save(CAPTURES, "root-412-pl-${look.name.lowercase()}-100")
        }
        host.scene.update { host.scene.mode = ThemeMode.LIGHT }
        listOf("pl", "de").forEach { tag ->
            listOf(1f, 1.3f, 1.5f, 2f).forEach { scale ->
                host.set(widthDp = 360, fontScale = scale, localeTag = tag)
                host.save(CAPTURES, "root-360-$tag-light-${(scale * 100).toInt()}-${host.form()}")
            }
        }
    }

    private companion object {
        const val TAG = "M1ThemeFit"
        const val CAPTURES = "opcje-b-m1"
        val SIZES = listOf(360 to 1f, 360 to 1.15f, 360 to 1.3f, 360 to 1.5f, 360 to 2f, 412 to 1f, 412 to 2f, 320 to 2f)
    }
}
