package com.rafaelpaula.beamdocs.core.ui.components

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.performClick
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import androidx.compose.ui.unit.sp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.rafaelpaula.beamdocs.core.preferences.ThemeMode
import com.rafaelpaula.beamdocs.core.ui.icons.BeamIcons
import com.rafaelpaula.beamdocs.core.ui.theme.BeamDesign
import com.rafaelpaula.beamdocs.core.ui.theme.ScannerAppTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** The sheet's action row under Redesign B: 56 dp, label 62 dp in, B roles, and a long label that grows the row. */
@RunWith(AndroidJUnit4::class)
class BeamActionSheetItemInstrumentedTest {
    @get:Rule val composeRule = createAndroidComposeRule<ComponentActivity>()

    private var mode by mutableStateOf(ThemeMode.LIGHT)
    private val clicks = mutableListOf<String>()

    @Test
    fun theRowFollowsTheBoardAndGrowsWithItsLabel() {
        composeRule.setContent {
            ScannerAppTheme(themeMode = mode, design = BeamDesign.RedesignB) {
                Column(Modifier.width(320.dp)) {
                    BeamActionSheetItem(BeamIcons.Edit, PLAIN, onClick = { clicks += PLAIN })
                    BeamActionSheetItem(BeamIcons.Delete, DELETE, onClick = { clicks += DELETE }, isDestructive = true)
                    BeamActionSheetItem(BeamIcons.Edit, LONG, onClick = { clicks += LONG })
                }
            }
        }
        listOf(
            Triple(ThemeMode.LIGHT, Color(0xFF0B1530), Color(0xFFB3261E)),
            Triple(ThemeMode.DARK, Color(0xFFE8EBF2), Color(0xFFF2B8B5))
        ).forEach { (chosen, ink, error) ->
            composeRule.runOnIdle { mode = chosen }
            composeRule.waitForIdle()
            listOf(PLAIN to ink, DELETE to error).forEach { (label, color) ->
                val style = layout(label).layoutInput.style
                assertEquals("$chosen $label", color, style.color)
                assertEquals(16.sp, style.fontSize)
                assertEquals(FontWeight(600), style.fontWeight)
                assertEquals(56f, row(label).getUnclippedBoundsInRoot().height.value, 0.5f)
                assertEquals(62f, text(label).getUnclippedBoundsInRoot().left.value, 0.5f)
            }
        }
        val long = layout(LONG)
        assertTrue("the long label wraps", long.lineCount >= 3)
        assertTrue("the long label is whole", !long.hasVisualOverflow)
        assertTrue("the row grew", row(LONG).getUnclippedBoundsInRoot().height > 66.dp)

        listOf(PLAIN, DELETE, LONG).forEach { row(it).performClick() }
        composeRule.runOnIdle { assertEquals(listOf(PLAIN, DELETE, LONG), clicks) }
    }

    private fun row(label: String) = composeRule.onNode(hasText(label) and hasClickAction())

    private fun text(label: String) = composeRule.onNode(hasText(label), useUnmergedTree = true)

    private fun layout(label: String): TextLayoutResult = mutableListOf<TextLayoutResult>().also { results ->
        text(label).fetchSemanticsNode().config.getOrNull(SemanticsActions.GetTextLayoutResult)?.action?.invoke(results)
    }.single()

    private companion object {
        const val PLAIN = "Zmień nazwę"
        const val DELETE = "Usuń"
        const val LONG = "Otwórz ten dokument zewnętrznie w innej aplikacji zainstalowanej na tym telefonie albo tablecie"
    }
}
