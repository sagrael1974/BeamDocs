package com.rafaelpaula.beamdocs.documents.ui.list

import android.graphics.Bitmap
import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.rafaelpaula.beamdocs.core.preferences.ThemeMode
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.theme.BeamScreen
import com.rafaelpaula.beamdocs.core.ui.theme.BeamScreenTheme
import com.rafaelpaula.beamdocs.core.ui.theme.BeamSurface
import com.rafaelpaula.beamdocs.core.ui.theme.ScannerAppTheme
import com.rafaelpaula.beamdocs.documents.domain.ocr.OcrStatus
import com.rafaelpaula.beamdocs.documents.ui.list.components.DeleteConfirmDialog
import com.rafaelpaula.beamdocs.documents.ui.list.components.DeleteFolderConfirmDialog
import com.rafaelpaula.beamdocs.documents.ui.list.components.FolderOptionsBottomSheet
import com.rafaelpaula.beamdocs.documents.ui.list.components.MoveToFolderDialog
import com.rafaelpaula.beamdocs.documents.ui.list.components.RenameFolderDialog
import com.rafaelpaula.beamdocs.documents.ui.list.components.SortDialog
import com.rafaelpaula.beamdocs.documents.ui.list.folders.FolderUiSort
import com.rafaelpaula.beamdocs.documents.ui.list.folders.components.CreateFolderBottomSheet
import com.rafaelpaula.beamdocs.documents.ui.list.folders.components.FolderHubFilterSheet
import com.rafaelpaula.beamdocs.documents.ui.list.home.card.HomeDocumentMenu
import com.rafaelpaula.beamdocs.folders.domain.model.FolderItem
import kotlin.math.abs
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The sheets, dialogs and the row menu the Dokumenty tab hosts, inside
 * `BeamScreenTheme(BeamScreen.Folders)` under a root theme in the Quiet Professional default
 * (S3-B1, AC3). One test per surface; each renders the real composable the tab shows and reads the
 * colour of its container just inside the top-left corner of a text it holds (pattern of
 * `ShellBInstrumentedTest`); the row menu is a popup window and is read by role (see its test). Sheets read `surface-high` and the menu `surface-raised`,
 * the same literal in Redesign B (`#E6EBF5` light, `#1B2030` dark); dialogs are white in light and `surface-raised` in dark. All differ from Quiet
 * Professional (`#E8EDF3`, `#27334A`), so a surface that fell back to the root theme would fail.
 * Emulator `BeamDocs_D1` only, synthetic content.
 */
@RunWith(AndroidJUnit4::class)
class DocumentsDokumentyBHostedSurfacesInstrumentedTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private var mode by mutableStateOf(ThemeMode.LIGHT)

    @Test
    fun theDocumentSortSheetIsRedesignB() = assertSurface("document sort sheet", string(R.string.sort_title)) {
        SortDialog(currentOrder = SortOrder.DATE_DESC, onOrderSelected = {}, onDismiss = {})
    }

    @Test
    fun theFolderSortAndShowSheetIsRedesignB() =
        assertSurface("folder sort and show sheet", string(R.string.folder_sort_filter_sheet_title)) {
            FolderHubFilterSheet(
                sort = FolderUiSort.NEWEST,
                showFilters = emptySet(),
                onSortChange = {},
                onShowFilterChange = {},
                onDismiss = {}
            )
        }

    @Test
    fun theCreateFolderSheetIsRedesignB() = assertSurface("create folder sheet", string(R.string.new_folder_title)) {
        CreateFolderBottomSheet(onDismiss = {}, onConfirm = {})
    }

    @Test
    fun theFolderOptionsSheetIsRedesignB() = assertSurface("folder options sheet", FOLDER_NAME) {
        FolderOptionsBottomSheet(
            folderName = FOLDER_NAME,
            documentCount = 2,
            isPinned = false,
            onTogglePinned = {},
            onRename = {},
            onDelete = {},
            onDismiss = {}
        )
    }

    @Test
    fun theMoveSheetIsRedesignB() = assertSurface("move sheet", string(R.string.move_to_folder)) {
        MoveToFolderDialog(
            folders = listOf(FolderItem(7L, FOLDER_NAME, 1L)),
            selectedFolderId = null,
            showSelectedFolderCheck = false,
            onMove = {},
            onCreateAndMove = {},
            onDismiss = {}
        )
    }

    @Test
    fun theRenameFolderDialogIsRedesignB() = assertSurface("rename folder dialog", string(R.string.rename_folder_title), DIALOG_LIGHT) {
        RenameFolderDialog(currentName = FOLDER_NAME, onConfirm = {}, onDismiss = {})
    }

    @Test
    fun theDeleteFolderDialogIsRedesignB() = assertSurface("delete folder dialog", string(R.string.delete_folder_title), DIALOG_LIGHT) {
        DeleteFolderConfirmDialog(folderName = FOLDER_NAME, documentCount = 2, onConfirm = {}, onDismiss = {})
    }

    @Test
    fun theDeleteDocumentsDialogIsRedesignB() {
        val title = composeRule.activity.resources.getQuantityString(R.plurals.delete_documents_confirm_title, 1, 1)
        assertSurface("delete documents dialog", title, DIALOG_LIGHT) {
            DeleteConfirmDialog(count = 1, onConfirm = {}, onDismiss = {})
        }
    }

    /**
     * A popup window is not captured on the headless emulator (the compose image and the screen both
     * read black), so the menu's container role is read where `BeamDropdownMenu` reads it: `containerColor
     * = BeamSurface.surfaceFloating`, evaluated in the composition around the menu. The real menu of the
     * row is opened too, so the test fails if it stops composing under the wrapper.
     */
    @Test
    fun theRowMenuIsRedesignB() {
        var floating = Color.Unspecified
        composeRule.setContent {
            ScannerAppTheme(themeMode = mode) {
                BeamScreenTheme(BeamScreen.Folders) {
                    floating = BeamSurface.surfaceFloating
                    HomeDocumentMenu(document = document(), reminder = null, onAction = {})
                }
            }
        }
        composeRule.onNodeWithContentDescription(string(R.string.cd_document_options)).performClick()
        composeRule.waitForIdle()
        composeRule.onAllNodesWithText(string(R.string.action_sign_now)).onFirst().assertExists()
        listOf(Triple(ThemeMode.LIGHT, B_LIGHT, QP_LIGHT), Triple(ThemeMode.DARK, B_DARK, QP_DARK)).forEach { (chosen, expected, quiet) ->
            composeRule.runOnIdle { mode = chosen }
            composeRule.waitForIdle()
            assertTrue("$chosen row menu container: ${hex(floating.toArgb())}, expected ${hex(expected.toArgb())}", floating.toArgb() == expected.toArgb())
            assertTrue("$chosen the literals must differ from Quiet Professional ${hex(quiet.toArgb())}", expected.toArgb() != quiet.toArgb())
        }
    }

    private fun assertSurface(
        label: String,
        text: String,
        light: Color = B_LIGHT,
        content: @Composable () -> Unit
    ) {
        composeRule.setContent {
            ScannerAppTheme(themeMode = mode) { BeamScreenTheme(BeamScreen.Folders) { content() } }
        }
        composeRule.waitForIdle()
        listOf(Triple(ThemeMode.LIGHT, light, QP_LIGHT), Triple(ThemeMode.DARK, B_DARK, QP_DARK)).forEach { (chosen, expected, quiet) ->
            composeRule.runOnIdle { mode = chosen }
            composeRule.waitForIdle()
            val image = composeRule.onAllNodesWithText(text).onFirst().captureToImage().asAndroidBitmap()
            assertPixel("$chosen $label container", expected, quiet, image)
        }
    }

    private fun assertPixel(label: String, expected: Color, quiet: Color, image: Bitmap, x: Int = 2, y: Int = 2) {
        assertTrue("$label: the Redesign B and Quiet Professional literals must differ", expected.toArgb() != quiet.toArgb())
        val actual = image.getPixel(x, y)
        assertTrue(
            "$label: ${hex(actual)}, expected ${hex(expected.toArgb())} (Quiet Professional ${hex(quiet.toArgb())})",
            distance(actual, expected.toArgb()) == 0
        )
    }

    private fun distance(actual: Int, want: Int): Int =
        listOf(16, 8, 0).maxOf { shift -> abs((actual shr shift and 0xFF) - (want shr shift and 0xFF)) }

    private fun hex(argb: Int): String = "#%06X".format(argb and 0xFFFFFF)

    private fun string(id: Int): String = composeRule.activity.getString(id)

    private fun document() = DocumentUiModel(
        id = 1L,
        fileName = "synthetic.pdf",
        displayName = "synthetic",
        formattedDate = "1. Jan 2026",
        pageCount = 3,
        thumbnailUri = null,
        fileUri = "file:///synthetic.pdf",
        formattedSize = "1 MB",
        ocrStatus = OcrStatus.DONE,
        extractedText = null,
        folderName = FOLDER_NAME,
        folderId = 7L
    )

    private companion object {
        const val FOLDER_NAME = "Synthetic Alpha"
        val B_LIGHT = Color(0xFFE6EBF5)
        val DIALOG_LIGHT = Color(0xFFFFFFFF)
        val B_DARK = Color(0xFF1B2030)
        val QP_LIGHT = Color(0xFFE8EDF3)
        val QP_DARK = Color(0xFF27334A)
    }
}
