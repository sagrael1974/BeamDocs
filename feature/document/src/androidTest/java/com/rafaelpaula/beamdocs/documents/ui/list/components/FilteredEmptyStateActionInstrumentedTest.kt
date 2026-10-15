package com.rafaelpaula.beamdocs.documents.ui.list.components

import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.Density
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.rafaelpaula.beamdocs.core.preferences.ThemeMode
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.theme.ScannerAppTheme
import com.rafaelpaula.beamdocs.documents.domain.model.FolderFilter
import kotlin.math.abs
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * An empty folder offers one way out, "Show all documents". It is a secondary action like the
 * sibling "View all" and "Clear search" branches, so it is a text button: the screen background
 * shows through where a filled button would paint its primary container.
 */
@RunWith(AndroidJUnit4::class)
class FilteredEmptyStateActionInstrumentedTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun emptyFolder_showAllDocumentsIsATextButton() {
        var canvas = Color.Unspecified
        var primary = Color.Unspecified
        composeRule.setContent {
            ScannerAppTheme(themeMode = ThemeMode.LIGHT) {
                CompositionLocalProvider(LocalDensity provides Density(SceneDensity)) {
                    canvas = MaterialTheme.colorScheme.background
                    primary = MaterialTheme.colorScheme.primary
                    Box(Modifier.background(canvas)) {
                        FilteredEmptyState(
                            query = "",
                            documentListFilter = null,
                            currentFilter = FolderFilter.Folder(id = 1L, name = "Folder"),
                            quickFilter = null,
                            hasActiveViewFilter = false,
                            onClearSearch = {},
                            onResetFilters = {}
                        )
                    }
                }
            }
        }

        val label = composeRule.activity.getString(R.string.empty_folder_view_all_documents)
        val button = composeRule.onNodeWithText(label).captureToImage().toPixelMap()
        // A filled pill reaches its left edge at mid-height; a text button paints nothing there.
        val edge = button[EdgeInsetPx, button.height / 2]

        assertTrue("action edge is primary $edge, expected a text button", !close(edge, primary))
        assertTrue("action edge is $edge, expected canvas $canvas", close(edge, canvas))
    }

    private fun close(a: Color, b: Color): Boolean =
        abs(a.red - b.red) < Tolerance &&
            abs(a.green - b.green) < Tolerance &&
            abs(a.blue - b.blue) < Tolerance

    private companion object {
        const val SceneDensity = 2f
        const val EdgeInsetPx = 4
        const val Tolerance = 0.03f
    }
}
