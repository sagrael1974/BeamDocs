package com.rafaelpaula.beamdocs.documents.ui.detail

import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.theme.ScannerAppTheme
import com.rafaelpaula.beamdocs.documents.domain.model.OcrStatus
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentDetailUiModel
import com.rafaelpaula.beamdocs.documents.ui.detail.components.DetailControlPanelActions
import com.rafaelpaula.beamdocs.documents.ui.detail.components.DetailDocumentControlPanel
import com.rafaelpaula.beamdocs.documents.ui.detail.components.ProvideDetailLayoutMetrics
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * A signed copy cannot be signed again, so Detail switches Sign off. Before this
 * the screen said nothing about why: the control was simply dead and the fact
 * that the document is a signed copy appeared nowhere on the screen.
 */
@RunWith(AndroidJUnit4::class)
class SignedCopyMarkerInstrumentedTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private fun string(id: Int): String = composeRule.activity.getString(id)

    @Test
    fun aSignedCopyIsMarkedBesideTheTitle() {
        composeRule.setContent { TitleScene(isSignedCopy = true) }

        composeRule
            .onNodeWithContentDescription(string(R.string.signed_status))
            .assertIsDisplayed()
    }

    @Test
    fun anOrdinaryDocumentCarriesNoSignedMarker() {
        composeRule.setContent { TitleScene(isSignedCopy = false) }

        composeRule
            .onNodeWithContentDescription(string(R.string.signed_status))
            .assertDoesNotExist()
    }

    @Test
    fun theDisabledSignActionSaysWhyItIsOff() {
        composeRule.setContent { DockScene(isSignedCopy = true) }

        composeRule
            .onNodeWithContentDescription(string(R.string.cd_sign_document_already_signed))
            .assertIsNotEnabled()
    }

    @Test
    fun anOrdinaryDocumentKeepsThePlainSignAction() {
        composeRule.setContent { DockScene(isSignedCopy = false) }

        composeRule
            .onNodeWithContentDescription(string(R.string.sign_document_action))
            .assertIsDisplayed()
        composeRule
            .onNodeWithContentDescription(string(R.string.cd_sign_document_already_signed))
            .assertDoesNotExist()
    }

    @Composable
    private fun TitleScene(isSignedCopy: Boolean) {
        ScannerAppTheme {
            DocumentDetailTopBar(
                title = DOCUMENT_NAME,
                isSignedCopy = isSignedCopy,
                detailChromeVisible = true,
                detailChromeAlpha = 1f,
                onBack = {}
            )
        }
    }

    @Composable
    private fun DockScene(isSignedCopy: Boolean) {
        ScannerAppTheme {
            ProvideDetailLayoutMetrics {
                DetailDocumentControlPanel(
                    document = document(isSignedCopy = isSignedCopy),
                    isPreparingShare = false,
                    isSmartSuggestionHandled = true,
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

    private fun document(isSignedCopy: Boolean) = DocumentDetailUiModel(
        id = 1L,
        fileName = "$DOCUMENT_NAME.pdf",
        displayName = DOCUMENT_NAME,
        formattedDate = "01 Mar 2026, 10:00",
        pageCount = 1,
        thumbnailUri = null,
        fileUri = "secure/contract.bdpdf",
        ocrStatus = OcrStatus.DONE,
        extractedText = null,
        isSignedCopy = isSignedCopy
    )

    private companion object {
        const val DOCUMENT_NAME = "Umowa"
    }
}
