package com.rafaelpaula.beamdocs.documents.ui.list.home

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.theme.ScannerAppTheme
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentListTestTags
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

    @Test
    fun aRoomyWindowShowsTheMotifAndBothActionsWithoutScrolling() {
        composeRule.setContent { EmptyScene(height = 480.dp, fontScale = 1f) }

        composeRule.onNodeWithTag(DocumentListTestTags.EmptyStateMotif).assertIsDisplayed()
        composeRule.onNodeWithText(string(R.string.scan_paper_document)).assertIsDisplayed()
        composeRule.onNodeWithText(string(R.string.import_pdf)).assertIsDisplayed()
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
    private fun EmptyScene(height: Dp, fontScale: Float) {
        val density = LocalDensity.current.density
        ScannerAppTheme {
            CompositionLocalProvider(LocalDensity provides Density(density, fontScale)) {
                Box(modifier = Modifier.fillMaxWidth().height(height)) {
                    HomeEmptyState(onScanClick = {}, onImportPdfClick = {})
                }
            }
        }
    }
}
