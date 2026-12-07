package com.rafaelpaula.beamdocs.navigation

import android.content.Context
import android.content.res.Configuration
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.rafaelpaula.beamdocs.core.preferences.ThemeMode
import com.rafaelpaula.beamdocs.core.ui.theme.ScannerAppTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.util.Locale

/**
 * What an accessibility service is given for the four tabs, in Polish and German, in the bar and
 * in the rail: one reachable `Role.Tab` node per destination, in the declared order, named by its
 * label, and exactly the lit tab reported as selected. A plain uiautomator dump lists the label
 * text nodes, not the merged tab node, so it cannot show the selected state.
 */
@RunWith(AndroidJUnit4::class)
class ShellTabSemanticsInstrumentedTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val selected = mutableStateOf(BottomDestination.Start)
    private val locale = mutableStateOf(Locale.forLanguageTag("pl-PL"))

    @Test
    fun theBarNamesEachTabAndSelectsOnlyTheLitOneInPolishAndGerman() {
        composeRule.setContent {
            Localized(locale.value) {
                BeamDocsBottomNavigation(
                    selectedDestination = selected.value,
                    onDestinationClick = {},
                    variant = ShellBarVariant.ScanAbove
                )
            }
        }
        assertEveryLocaleAndSelection()
    }

    @Test
    fun theRailNamesEachTabAndSelectsOnlyTheLitOneInPolishAndGerman() {
        composeRule.setContent {
            Localized(locale.value) {
                Box(Modifier.fillMaxWidth().height(411.dp)) {
                    ShellNavigationRail(
                        selectedDestination = selected.value,
                        selectionChrome = null,
                        normalShellVisible = true,
                        enabled = true,
                        scan = RailScanState(
                            visible = true,
                            enabled = true,
                            actions = BottomNavActions(
                                onDestinationClick = {},
                                onScanClick = {},
                                onImportPdfClick = {}
                            ),
                            importMenuDismissKey = Unit
                        ),
                        onDestinationClick = {}
                    )
                }
            }
        }
        assertEveryLocaleAndSelection()
    }

    private fun assertEveryLocaleAndSelection() {
        listOf("pl-PL", "de-DE").forEach { tag ->
            val target = Locale.forLanguageTag(tag)
            val expected = bottomDestinations.map { localizedContext(target).getString(it.labelRes) }
            BottomDestination.entries.forEach { destination ->
                composeRule.runOnIdle {
                    locale.value = target
                    selected.value = destination
                }
                composeRule.waitForIdle()
                val tabs = reachableTabs()
                assertEquals("$tag tab names in order", expected, tabs.map { it.name() })
                assertEquals(
                    "$tag selected tab with ${destination.name} lit",
                    listOf(expected[bottomDestinations.indexOf(destination)]),
                    tabs.filter { it.config.getOrNull(SemanticsProperties.Selected) == true }.map { it.name() }
                )
            }
        }
    }

    private fun reachableTabs(): List<SemanticsNode> =
        composeRule.onAllNodes(
            SemanticsMatcher("a tab") { it.config.getOrNull(SemanticsProperties.Role) == Role.Tab }
        ).fetchSemanticsNodes()
            .filter { it.isAccessible() }
            .sortedWith(compareBy({ it.boundsInRoot.top }, { it.boundsInRoot.left }))

    private fun SemanticsNode.name(): String =
        (config.getOrNull(SemanticsProperties.ContentDescription).orEmpty() +
            config.getOrNull(SemanticsProperties.Text).orEmpty().map { it.text }).joinToString(" ")

    private fun localizedContext(target: Locale): Context {
        val configuration = Configuration(composeRule.activity.resources.configuration)
        configuration.setLocale(target)
        return composeRule.activity.createConfigurationContext(configuration)
    }

    @Composable
    private fun Localized(target: Locale, content: @Composable () -> Unit) {
        val context = localizedContext(target)
        CompositionLocalProvider(
            LocalContext provides context,
            LocalConfiguration provides context.resources.configuration
        ) {
            ScannerAppTheme(themeMode = ThemeMode.LIGHT) {
                ShellTheme { content() }
            }
        }
    }
}
