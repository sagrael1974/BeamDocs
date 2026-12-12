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
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.Density
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.rafaelpaula.beamdocs.core.navigation.DocumentListFilter
import com.rafaelpaula.beamdocs.core.preferences.ThemeMode
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.theme.BeamColors
import com.rafaelpaula.beamdocs.core.ui.theme.ScannerAppTheme
import com.rafaelpaula.beamdocs.folders.domain.model.FolderFilter
import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * An empty folder offers one way out, "Show all documents" (S3-B3c): a tonal pill button, filled
 * with the tonal container (`primaryCont`), neither the screen background nor the filled primary.
 * Its action is the list's reset of all four filters (C8, hosted test).
 */
@RunWith(AndroidJUnit4::class)
class FilteredEmptyStateActionInstrumentedTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun emptyFolder_showAllDocumentsIsATonalPillButton() {
        var canvas = Color.Unspecified
        var primary = Color.Unspecified
        var tonal = Color.Unspecified
        var clicks = 0
        composeRule.setContent {
            ScannerAppTheme(themeMode = ThemeMode.LIGHT) {
                CompositionLocalProvider(LocalDensity provides Density(SceneDensity)) {
                    canvas = MaterialTheme.colorScheme.background
                    primary = MaterialTheme.colorScheme.primary
                    tonal = BeamColors.current.primaryCont
                    Box(Modifier.background(canvas)) {
                        FolderEmptyState(onViewAll = { clicks += 1 })
                    }
                }
            }
        }

        val label = composeRule.activity.getString(R.string.empty_folder_view_all_documents)
        composeRule.onNodeWithText(label).assertExists()
        val buttonNode = composeRule.onNodeWithTag(FolderInteriorTestTags.ViewAllButton)
        val button = buttonNode.captureToImage().toPixelMap()
        // Inside the pill's rounded start, before the label: the fill.
        val fill = button[button.height / 2, button.height / 2]

        assertTrue("action fill is primary $fill, expected the tonal container", !close(fill, primary))
        assertTrue("action fill is canvas $fill, expected a filled pill", !close(fill, canvas))
        assertTrue("action fill $fill, expected tonal $tonal", close(fill, tonal))
        buttonNode.performClick()
        composeRule.waitForIdle()
        assertTrue("one tap, one call of the reset: $clicks", clicks == 1)
    }

    /** AC7, rule M1: an eligible empty folder list draws the text link, and its click is the reset. */
    @Test
    fun emptyFolderKindWithTheResetDrawsTheLinkAndItsClickReachesTheReset() {
        var resets = 0
        showFilteredFolderEmptyState(documentListFilter = null, onResetFilters = { resets += 1 })

        val link = composeRule.activity.getString(R.string.empty_folder_view_all_documents)
        composeRule.onNode(hasText(link) and hasClickAction()).assertExists().performClick()
        composeRule.waitForIdle()
        assertEquals("one tap, one call of the reset", 1, resets)
    }

    /** AC7, rule M1: without the reset (a nested list) the empty folder kind draws no link at all. */
    @Test
    fun emptyFolderKindWithoutTheResetDrawsNoLink() {
        showFilteredFolderEmptyState(documentListFilter = DocumentListFilter.UNASSIGNED, onResetFilters = null)

        val folderLink = composeRule.activity.getString(R.string.empty_folder_view_all_documents)
        val viewAll = composeRule.activity.getString(R.string.view_all)
        composeRule.onNodeWithText(folderLink).assertDoesNotExist()
        composeRule.onNodeWithText(viewAll).assertDoesNotExist()
        composeRule.onNode(hasClickAction()).assertDoesNotExist()
    }

    /** AC7, rule M1: the empty folder with a `null` click keeps motif and sentence and draws no pill. */
    @Test
    fun folderEmptyStateWithANullClickDrawsNoPill() {
        composeRule.setContent {
            ScannerAppTheme(themeMode = ThemeMode.LIGHT) {
                FolderEmptyState(onViewAll = null)
            }
        }

        composeRule.onNodeWithTag(FolderInteriorTestTags.EmptyFolder).assertExists()
        composeRule.onNodeWithTag(FolderInteriorTestTags.ViewAllButton).assertDoesNotExist()
        val label = composeRule.activity.getString(R.string.empty_folder_view_all_documents)
        composeRule.onNodeWithText(label).assertDoesNotExist()
    }

    private fun showFilteredFolderEmptyState(
        documentListFilter: DocumentListFilter?,
        onResetFilters: (() -> Unit)?
    ) {
        composeRule.setContent {
            ScannerAppTheme(themeMode = ThemeMode.LIGHT) {
                FilteredEmptyState(
                    query = "",
                    documentListFilter = documentListFilter,
                    currentFilter = FolderFilter.Folder(id = 7L, name = "Synthetic folder"),
                    quickFilter = null,
                    hasActiveViewFilter = true,
                    onClearSearch = {},
                    onResetFilters = onResetFilters
                )
            }
        }
    }

    private fun close(a: Color, b: Color): Boolean =
        abs(a.red - b.red) < Tolerance &&
            abs(a.green - b.green) < Tolerance &&
            abs(a.blue - b.blue) < Tolerance

    private companion object {
        const val SceneDensity = 2f
        const val Tolerance = 0.03f
    }
}
