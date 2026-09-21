package com.rafaelpaula.beamdocs.documents.ui.list.folders.components

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.rafaelpaula.beamdocs.core.preferences.ThemeMode
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.core.ui.theme.ScannerAppTheme
import com.rafaelpaula.beamdocs.documents.ui.list.folders.FolderHubItemKind
import com.rafaelpaula.beamdocs.documents.ui.list.folders.FolderHubItemUiModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * An empty folder shows its `0` count on the same meta line as any other folder,
 * so it is never shorter than its counted neighbours and the Foldery list does
 * not read as ragged. The scene runs at a large font scale, where the counted
 * row outgrows `folderHubRowMinHeight` and a missing line would actually show.
 */
@RunWith(AndroidJUnit4::class)
class FolderRowMetaLineInstrumentedTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun emptyFolderRowStaysAsTallAsACountedRow() {
        renderRows()

        val counted = rowHeight(COUNTED)
        val empty = rowHeight(EMPTY)

        assertTrue(
            "the counted row must outgrow the row minimum, otherwise both rows " +
                "are only as tall as it and the comparison proves nothing: $counted",
            counted > BeamUi.folderHubRowMinHeight
        )
        assertEquals(counted.value, empty.value, Tolerance)
    }

    private fun renderRows() {
        composeRule.setContent {
            ScannerAppTheme(themeMode = ThemeMode.DARK) {
                CompositionLocalProvider(
                    LocalDensity provides Density(density = SceneDensity, fontScale = SceneFontScale)
                ) {
                    Column(modifier = Modifier.width(RowWidth)) {
                        Row(tag = COUNTED, name = "Verträge", documentCount = 3)
                        Row(tag = EMPTY, name = "Rechnungen", documentCount = 0)
                    }
                }
            }
        }
        composeRule.waitForIdle()
    }

    @Composable
    private fun Row(tag: String, name: String, documentCount: Int) {
        val item = FolderHubItemUiModel(
            kind = FolderHubItemKind.CUSTOM_FOLDER,
            folder = null,
            name = name,
            documentCount = documentCount,
            isPinned = false,
            hasReminder = false,
            createdAt = 0L,
            latestDocumentCreatedAt = null
        )
        Column(modifier = Modifier.testTag(tag)) {
            FolderHubRowContent(
                state = FolderHubRowContentState(
                    item = item,
                    isSystemFolder = false,
                    isPinned = false,
                    showPinnedIndicator = false,
                    metaLabel = "$documentCount documents",
                    selected = false,
                    revealProgress = 0f,
                    optionsAlpha = 1f
                ),
                onOptionsClick = {}
            )
        }
    }

    private fun rowHeight(tag: String): Dp =
        composeRule.onNodeWithTag(tag).getUnclippedBoundsInRoot().height

    private companion object {
        const val COUNTED = "folder-row-counted"
        const val EMPTY = "folder-row-empty"
        const val SceneDensity = 2f
        const val SceneFontScale = 2f
        const val Tolerance = 0.5f
        val RowWidth = 320.dp
    }
}
