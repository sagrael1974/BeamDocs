package com.rafaelpaula.beamdocs.documents.ui.list.home

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.Locales
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.intl.LocaleList
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.theme.BeamScreen
import com.rafaelpaula.beamdocs.core.ui.theme.BeamScreenTheme
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.core.ui.theme.ScannerAppTheme
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentListTestTags
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The empty Start in a real window: the motif is a guest that leaves before either way to add a
 * document is pushed out of reach. The size rule itself is [HomeEmptyMotifRuleTest]; this checks
 * that the composable obeys it and that both actions stay reachable.
 */
@RunWith(AndroidJUnit4::class)
class HomeEmptyStateInstrumentedTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    /** At exactly the threshold, in every language on a 360 dp phone, nothing is left to scroll. */
    @Test
    fun theSmallestWindowWithTheMotifShowsBothActionsWithoutScrolling() {
        var language by mutableStateOf("en")
        composeRule.setContent {
            DeviceConfigurationOverride(DeviceConfigurationOverride.Locales(LocaleList(language))) {
                EmptyScene(height = HomeEmptyMotifMinHeight, fontScale = 1f)
            }
        }

        listOf("en", "de", "es", "fr", "it", "nl", "pl", "pt").forEach { tag ->
            composeRule.runOnIdle { language = tag }
            composeRule.onNodeWithTag(DocumentListTestTags.EmptyStateMotif).assertIsDisplayed()
            val overflow = composeRule.onNode(hasScrollAction()).fetchSemanticsNode()
                .config[SemanticsProperties.VerticalScrollAxisRange].maxValue()
            assertEquals("$tag: px left to scroll", 0f, overflow, 0f)
        }
    }

    /** The threshold is measured with a title and a body of two lines each, which a 250 dp column gives in German. */
    @Test
    fun theThresholdHoldsATwoLineTitleAndBody() {
        composeRule.setContent {
            DeviceConfigurationOverride(DeviceConfigurationOverride.Locales(LocaleList("de"))) {
                EmptyScene(height = HomeEmptyMotifMinHeight, fontScale = 1f, width = 250.dp)
            }
        }
        listOf("Noch keine Dokumente", "Scanne ein Dokument oder importiere eine PDF-Datei.").forEach { text ->
            val layouts = mutableListOf<TextLayoutResult>()
            composeRule.onNodeWithText(text).fetchSemanticsNode()
                .config[SemanticsActions.GetTextLayoutResult].action?.invoke(layouts)
            assertEquals("$text: lines", 2, layouts.single().lineCount)
        }
        val overflow = composeRule.onNode(hasScrollAction()).fetchSemanticsNode()
            .config[SemanticsProperties.VerticalScrollAxisRange].maxValue()
        val density = composeRule.density.density
        val top = composeRule.onNodeWithTag(DocumentListTestTags.EmptyStateMotif).fetchSemanticsNode().boundsInRoot.top
        println("PUSTE min height: overflow ${overflow / density} dp, motif top ${top / density} dp")
        assertEquals("px left to scroll", 0f, overflow, 0f)
    }

    @Test
    fun aShortWindowWithLargeTextDropsTheMotifAndKeepsBothActionsReachable() {
        composeRule.setContent { EmptyScene(height = 400.dp, fontScale = 2f) }

        composeRule.onNodeWithTag(DocumentListTestTags.EmptyStateMotif).assertDoesNotExist()
        composeRule.onNodeWithText(string(R.string.scan_paper_document))
            .performScrollTo()
            .assertIsDisplayed()
        composeRule.onNodeWithText(string(R.string.import_pdf))
            .performScrollTo()
            .assertIsDisplayed()
    }

    private fun string(id: Int): String = composeRule.activity.getString(id)

    @Composable
    private fun EmptyScene(height: Dp, fontScale: Float, width: Dp = 360.dp) {
        val density = LocalDensity.current.density
        ScannerAppTheme {
            BeamScreenTheme(BeamScreen.Start) {
                CompositionLocalProvider(LocalDensity provides Density(density, fontScale)) {
                    Box(modifier = Modifier.size(width, height).padding(horizontal = BeamUi.space16)) {
                        HomeEmptyState(onScanClick = {}, onImportPdfClick = {})
                    }
                }
            }
        }
    }
}
