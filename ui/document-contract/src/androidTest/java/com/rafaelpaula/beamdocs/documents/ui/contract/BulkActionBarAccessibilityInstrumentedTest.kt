package com.rafaelpaula.beamdocs.documents.ui.contract

import android.content.res.Configuration
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.rafaelpaula.beamdocs.core.preferences.ThemeMode
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.theme.BeamScreen
import com.rafaelpaula.beamdocs.core.ui.theme.BeamScreenTheme
import com.rafaelpaula.beamdocs.core.ui.theme.ScannerAppTheme
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Slice 3 of `SELECTION_ACTION_BAR_PLAN.md`: every bar action is one Button node with a decorative
 * icon and a 48 dp target, and its label is never cut or broken inside a word, from a phone at
 * 100 % to a narrow window at 200 %. Locale and font scale are provided to the composition, so the
 * checks do not depend on the phone's own settings (A065 caps font scale at 1.15). Since slice 2.3b
 * the bar renders in `BeamScreen.Shell`, as the shell's slot wraps it.
 */
@RunWith(AndroidJUnit4::class)
class BulkActionBarAccessibilityInstrumentedTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private data class Scenario(val language: String, val fontScale: Float, val width: Dp) {
        override fun toString() = "$language ${(fontScale * 100).toInt()}% ${width.value.toInt()}dp"
    }

    private data class BarAction(val label: String, val name: String)

    private val scenarios = listOf(
        Scenario("pl", 1f, 360.dp),
        Scenario("de", 1f, 360.dp),
        Scenario("en", 1f, 360.dp),
        Scenario("pl", 1.5f, 360.dp),
        Scenario("de", 1.5f, 320.dp),
        Scenario("pl", 2f, 320.dp),
        Scenario("de", 2f, 320.dp),
        Scenario("en", 2f, 320.dp),
        Scenario("de", 1f, 640.dp)
    )

    @Test
    fun everyActionIsOneLabelledButtonWithAFullTarget() {
        forEachScenario { scenario, actions ->
            actions.forEach { action ->
                val merged = composeRule.onAllNodes(hasContentDescription(action.name))
                    .fetchSemanticsNodes()
                assertEquals("$scenario: one node named ${action.name}", 1, merged.size)
                val node = merged.single()
                assertEquals(
                    "$scenario: ${action.name} role",
                    Role.Button,
                    node.config.getOrNull(SemanticsProperties.Role)
                )
                assertTrue(
                    "$scenario: ${action.name} is clickable",
                    node.config.getOrNull(SemanticsActions.OnClick) != null
                )
                assertTargetSize(scenario, action.name, node)
                // A decorative icon adds no second node carrying the same name.
                assertEquals(
                    "$scenario: ${action.name} is named once in the unmerged tree",
                    1,
                    composeRule.onAllNodes(hasContentDescription(action.name), useUnmergedTree = true)
                        .fetchSemanticsNodes().size
                )
            }
        }
    }

    @Test
    fun labelsAreNeverCutOrBrokenInsideAWord() {
        forEachScenario { scenario, actions ->
            actions.forEach { action ->
                val text = composeRule.onAllNodes(hasText(action.label), useUnmergedTree = true)
                    .fetchSemanticsNodes()
                assertEquals("$scenario: label ${action.label} is shown once", 1, text.size)
                assertLabelIntact(scenario, action.label, text.single())
            }
        }
    }

    @Test
    fun columnsAtPhoneWidthAndRowsWhenAColumnCannotHoldAWord() {
        val phone = Scenario("pl", 1f, 360.dp)
        setBar(phone)
        assertEquals("$phone: columns", 1, actionTops(actionsFor()).distinct().size)

        val narrowLarge = Scenario("de", 2f, 320.dp)
        setBar(narrowLarge)
        assertEquals("$narrowLarge: rows", 3, actionTops(actionsFor()).distinct().size)
    }

    private fun forEachScenario(check: (Scenario, List<BarAction>) -> Unit) {
        scenarios.forEach { scenario ->
            setBar(scenario)
            check(scenario, actionsFor())
        }
    }

    private var current: Scenario? = null

    private fun setBar(scenario: Scenario) {
        current = scenario
        if (!contentSet) {
            composeRule.setContent { ScenarioHost(scenarioState.value) }
            contentSet = true
        }
        composeRule.runOnIdle { scenarioState.value = scenario }
        composeRule.waitForIdle()
    }

    private var contentSet = false
    private val scenarioState = mutableStateOf(Scenario("pl", 1f, 360.dp))

    @Composable
    private fun ScenarioHost(scenario: Scenario) {
        val base = LocalContext.current
        val configuration = Configuration(LocalConfiguration.current).apply {
            setLocale(Locale.forLanguageTag(scenario.language))
            fontScale = scenario.fontScale
        }
        val localized = base.createConfigurationContext(configuration)
        val density = LocalDensity.current
        CompositionLocalProvider(
            LocalContext provides localized,
            LocalConfiguration provides configuration,
            LocalDensity provides Density(density.density, scenario.fontScale)
        ) {
            ScannerAppTheme(themeMode = ThemeMode.LIGHT) {
                BeamScreenTheme(BeamScreen.Shell) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
                        BulkActionBar(
                            onMoveClick = {},
                            onShareClick = {},
                            onDeleteClick = {},
                            modifier = Modifier.width(scenario.width)
                        )
                    }
                }
            }
        }
    }

    private fun actionsFor(): List<BarAction> {
        val scenario = checkNotNull(current)
        val configuration = Configuration(composeRule.activity.resources.configuration).apply {
            setLocale(Locale.forLanguageTag(scenario.language))
        }
        val resources = composeRule.activity.createConfigurationContext(configuration).resources
        return listOf(
            BarAction(resources.getString(R.string.bulk_action_share), resources.getString(R.string.cd_bulk_share)),
            BarAction(resources.getString(R.string.bulk_action_move_short), resources.getString(R.string.bulk_action_move)),
            BarAction(resources.getString(R.string.bulk_action_more), resources.getString(R.string.cd_bulk_more))
        )
    }

    private fun actionTops(actions: List<BarAction>): List<Float> = actions.map { action ->
        composeRule.onAllNodes(hasContentDescription(action.name)).fetchSemanticsNodes()
            .single().boundsInRoot.top
    }

    private fun assertTargetSize(scenario: Scenario, name: String, node: SemanticsNode) {
        val density = composeRule.density
        val minimum = with(density) { 48.dp.toPx() } - 0.5f
        val size = node.size
        assertTrue(
            "$scenario: $name target ${size.width}x${size.height}px < 48dp ($minimum px)",
            size.width >= minimum && size.height >= minimum
        )
    }

    private fun assertLabelIntact(scenario: Scenario, label: String, node: SemanticsNode) {
        val results = mutableListOf<TextLayoutResult>()
        val getLayout = checkNotNull(node.config.getOrNull(SemanticsActions.GetTextLayoutResult)) {
            "$scenario: $label has no text layout"
        }
        getLayout.action?.invoke(results)
        val layout = results.single()
        val glyphs = (0 until layout.lineCount).map { line ->
            layout.getLineRight(line) - layout.getLineLeft(line)
        }
        val facts = "lines=${layout.lineCount} glyphs=$glyphs box=${node.size.width}x${node.size.height}"
        assertFalse("$scenario: $label cut in height ($facts)", layout.didOverflowHeight)
        (0 until layout.lineCount).forEach { line ->
            assertFalse("$scenario: $label ellipsized ($facts)", layout.isLineEllipsized(line))
            assertTrue(
                "$scenario: $label line $line wider than its box ($facts)",
                glyphs[line] <= node.size.width + 1f
            )
            if (line > 0) {
                val breakAt = layout.getLineStart(line)
                assertTrue(
                    "$scenario: $label broken inside a word at $breakAt ($facts)",
                    label[breakAt - 1].isWhitespace()
                )
            }
        }
    }
}
