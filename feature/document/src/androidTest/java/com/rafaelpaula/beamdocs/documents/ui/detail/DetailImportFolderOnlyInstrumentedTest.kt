package com.rafaelpaula.beamdocs.documents.ui.detail

import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.theme.ScannerAppTheme
import com.rafaelpaula.beamdocs.documents.domain.classifier.DocumentCategoryKeys
import com.rafaelpaula.beamdocs.documents.domain.intelligence.DocumentType
import com.rafaelpaula.beamdocs.documents.domain.model.OcrStatus
import com.rafaelpaula.beamdocs.documents.domain.model.SOURCE_TYPE_IMPORT
import com.rafaelpaula.beamdocs.documents.domain.model.SOURCE_TYPE_SCAN
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentDetailUiModel
import com.rafaelpaula.beamdocs.documents.ui.detail.components.DetailControlPanelActions
import com.rafaelpaula.beamdocs.documents.ui.detail.components.DetailDocumentControlPanel
import com.rafaelpaula.beamdocs.documents.ui.detail.components.ProvideDetailLayoutMetrics
import com.rafaelpaula.beamdocs.documents.ui.detail.components.SmartSuggestionEditSheet
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * An imported PDF keeps the name of the file the user picked. Detail proposes only its folder,
 * as PostScan does; a scan keeps its name proposal next to the folder.
 */
@RunWith(AndroidJUnit4::class)
class DetailImportFolderOnlyInstrumentedTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private fun string(id: Int): String = composeRule.activity.getString(id)

    @Test
    fun anImportRowProposesItsFolderAlone() {
        composeRule.setContent { PanelScene(document(SOURCE_TYPE_IMPORT)) }

        composeRule.onNodeWithText(string(R.string.smart_row_suggested_folder)).assertIsDisplayed()
        composeRule.onNodeWithText(FOLDER_NAME).assertIsDisplayed()
        composeRule.onNodeWithText(SUGGESTED_NAME).assertDoesNotExist()
        composeRule.onNodeWithText(string(R.string.smart_row_suggestions_found)).assertDoesNotExist()
    }

    @Test
    fun anImportWithoutAFolderShowsNoNameProposal() {
        composeRule.setContent { PanelScene(document(SOURCE_TYPE_IMPORT, folderName = null)) }

        composeRule.onNodeWithText(SUGGESTED_NAME).assertDoesNotExist()
        composeRule.onNodeWithText(string(R.string.smart_row_suggested_name)).assertDoesNotExist()
    }

    @Test
    fun aScanKeepsItsNameProposal() {
        composeRule.setContent { PanelScene(document(SOURCE_TYPE_SCAN, folderName = null)) }

        composeRule.onNodeWithText(string(R.string.smart_row_suggested_name)).assertIsDisplayed()
        composeRule.onNodeWithText(SUGGESTED_NAME).assertIsDisplayed()
    }

    @Test
    fun anImportSheetHasNoNameField() {
        composeRule.setContent { SheetScene(document(SOURCE_TYPE_IMPORT)) }

        composeRule.onNodeWithText(string(R.string.smart_edit_title)).assertIsDisplayed()
        composeRule.onNodeWithText(string(R.string.rename_hint)).assertDoesNotExist()
        composeRule.onNodeWithText(SUGGESTED_NAME).assertDoesNotExist()
    }

    @Test
    fun aScanSheetKeepsItsNameField() {
        composeRule.setContent { SheetScene(document(SOURCE_TYPE_SCAN)) }

        composeRule.onNodeWithText(string(R.string.rename_hint)).assertIsDisplayed()
        composeRule.onNodeWithText(SUGGESTED_NAME).assertIsDisplayed()
    }

    @Composable
    private fun PanelScene(document: DocumentDetailUiModel) {
        ScannerAppTheme {
            ProvideDetailLayoutMetrics {
                DetailDocumentControlPanel(
                    document = document,
                    isPreparingShare = false,
                    isSmartSuggestionHandled = false,
                    enabled = true,
                    actions = DetailControlPanelActions(
                        onSharePress = {},
                        onShare = {},
                        onSign = {},
                        onReminder = {},
                        onMore = {},
                        onReviewSmartSuggestion = {}
                    )
                )
            }
        }
    }

    @Composable
    private fun SheetScene(document: DocumentDetailUiModel) {
        ScannerAppTheme {
            SmartSuggestionEditSheet(
                document = document,
                folders = emptyList(),
                proposedFolderName = document.preferredFolderName,
                onApply = { _, _, _ -> },
                onIgnore = {},
                onDismiss = {}
            )
        }
    }

    private fun document(sourceType: String, folderName: String? = FOLDER_NAME) = DocumentDetailUiModel(
        id = 1L,
        fileName = "$FILE_NAME.pdf",
        displayName = FILE_NAME,
        formattedDate = "01 Mar 2026, 10:00",
        pageCount = 1,
        thumbnailUri = null,
        fileUri = "secure/tax.bdpdf",
        ocrStatus = OcrStatus.DONE,
        extractedText = null,
        category = DocumentCategoryKeys.TAX,
        categoryLabel = R.string.category_tax,
        suggestedName = SUGGESTED_NAME,
        preferredFolderName = folderName,
        sourceType = sourceType,
        analysisType = DocumentType.TAX.name,
        analysisIssuer = "Finanzamt",
        analysisConfidence = 0.9f
    )

    private companion object {
        const val FILE_NAME = "Tax notice"
        const val SUGGESTED_NAME = "Decyzja podatkowa"
        const val FOLDER_NAME = "Podatki"
    }
}
