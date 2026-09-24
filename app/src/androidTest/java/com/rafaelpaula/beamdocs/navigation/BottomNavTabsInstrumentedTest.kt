package com.rafaelpaula.beamdocs.navigation

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.rafaelpaula.beamdocs.core.preferences.ThemeMode
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.core.ui.theme.ScannerAppTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The tabs keep one contract in every `LabelledBarLayout` fallback: four accessible tabs with one
 * selected, every label shown, a touch target of at least 48 dp, and the selection indicator around
 * the icon only, with the label outside it.
 */
@RunWith(AndroidJUnit4::class)
class BottomNavTabsInstrumentedTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private data class Setup(val width: Dp, val fontScale: Float)

    private val setup = mutableStateOf(Setup(360.dp, 1f))

    @Test
    fun everyFallbackKeepsFourLabelledTabsAndTheIndicatorAroundTheIconOnly() {
        composeRule.setContent {
            val current = setup.value
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, current.fontScale)) {
                ScannerAppTheme(themeMode = ThemeMode.LIGHT) {
                    Box(Modifier.width(current.width)) {
                        BeamDocsBottomNavigation(
                            selectedDestination = BottomDestination.Folders,
                            actions = BottomNavActions({}, {}, {})
                        )
                    }
                }
            }
        }
        val labels = listOf(
            com.rafaelpaula.beamdocs.core.ui.R.string.bottom_nav_home,
            com.rafaelpaula.beamdocs.core.ui.R.string.folders,
            com.rafaelpaula.beamdocs.core.ui.R.string.favorites,
            com.rafaelpaula.beamdocs.core.ui.R.string.settings
        ).map { composeRule.activity.getString(it) }

        listOf(Setup(360.dp, 1f), Setup(320.dp, 1.5f), Setup(320.dp, 2f), Setup(280.dp, 2f)).forEach { next ->
            composeRule.runOnIdle { setup.value = next }
            composeRule.waitForIdle()

            assertEquals("$next tabs", 4, composeRule.accessibleTabCount())
            assertEquals("$next selected", 1, composeRule.accessibleTabCount(selectedOnly = true))
            labels.forEach { composeRule.onNodeWithText(it, useUnmergedTree = true).assertIsDisplayed() }
            composeRule.onAllNodes(
                SemanticsMatcher("tab") { it.config.getOrNull(SemanticsProperties.Role) == Role.Tab }
            ).fetchSemanticsNodes().forEach { tab ->
                val height = with(composeRule.density) { tab.boundsInRoot.height.toDp() }
                assertTrue("$next tab height $height", height >= BeamUi.minTouchTarget - 0.5.dp)
            }

            val indicator = composeRule.onNodeWithTag(BottomNavIndicatorTag, useUnmergedTree = true)
                .getUnclippedBoundsInRoot()
            val label = composeRule.onNodeWithText(labels[1], useUnmergedTree = true)
                .getUnclippedBoundsInRoot()
            assertTrue(
                "$next indicator ${indicator.right - indicator.left} wider than the icon capsule",
                indicator.right - indicator.left <= BeamUi.bottomNavSelectedItemWidth + 0.5.dp
            )
            val labelOutside = label.top >= indicator.bottom - 0.5.dp || label.left >= indicator.right - 0.5.dp
            assertTrue("$next label $label overlaps indicator $indicator", labelOutside)
        }
    }
}
