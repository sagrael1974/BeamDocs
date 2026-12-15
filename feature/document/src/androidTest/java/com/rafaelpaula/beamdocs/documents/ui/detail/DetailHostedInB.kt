package com.rafaelpaula.beamdocs.documents.ui.detail

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import com.rafaelpaula.beamdocs.core.preferences.ThemeMode
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.theme.BeamColors
import com.rafaelpaula.beamdocs.core.ui.theme.BeamPalette
import com.rafaelpaula.beamdocs.core.ui.theme.BeamScreen
import com.rafaelpaula.beamdocs.core.ui.theme.BeamScreenTheme
import com.rafaelpaula.beamdocs.core.ui.theme.ScannerAppTheme
import com.rafaelpaula.beamdocs.documents.domain.classifier.DocumentCategoryKeys
import com.rafaelpaula.beamdocs.documents.domain.intelligence.DocumentType
import com.rafaelpaula.beamdocs.documents.domain.model.SOURCE_TYPE_SCAN
import com.rafaelpaula.beamdocs.documents.domain.ocr.OcrStatus
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentDetailAction
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentDetailUiModel
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentDetailUiState
import com.rafaelpaula.beamdocs.documents.ui.contract.ReminderNotificationHost
import com.rafaelpaula.beamdocs.documents.ui.contract.ReminderNotificationState
import com.rafaelpaula.beamdocs.pdf.ui.viewer.PdfViewerUiState

/**
 * Detail hosted as `DocumentWorkspaceDestinations.kt` hosts it (`podglad-b-screen`): the screen inside
 * `BeamScreenTheme(BeamScreen.Detail)` under the app theme. [onPalette] hands the test the palette the
 * wrapper provides, so expected colours are the B roles, not copied values. No signing UI is provided.
 */
@Composable
internal fun HostedDetailInB(
    dark: Boolean,
    uiState: DocumentDetailUiState,
    snackbarHostState: SnackbarHostState,
    showsOriginal: Boolean = false,
    onAction: (DocumentDetailAction) -> Unit = {},
    onPalette: (BeamPalette) -> Unit = {}
) {
    ScannerAppTheme(themeMode = if (dark) ThemeMode.DARK else ThemeMode.LIGHT) {
        BeamScreenTheme(BeamScreen.Detail) {
            onPalette(BeamColors.current)
            DocumentDetailScreen(
                state = DocumentDetailScreenState(
                    documentId = HostedDocumentId,
                    uiState = uiState,
                    pdfViewerState = PdfViewerUiState(pageCount = HostedPageCount),
                    folders = emptyList(),
                    navigationOwnsCollapsedBack = true,
                    showsOriginal = showsOriginal
                ),
                viewerCallbacks = DocumentDetailViewerCallbacks(
                    onVisiblePageChanged = { _, _ -> },
                    onPageNeedsRender = { _, _ -> },
                    onRetryPage = { _, _ -> },
                    onEditingChanged = {}
                ),
                telemetry = DocumentDetailTelemetryCallbacks(),
                actions = DocumentDetailScreenActions(
                    onSharePress = {},
                    onNavigateBack = {},
                    onAction = onAction,
                    onShowOriginal = {},
                    onShowCurrent = {},
                    onOpenReminderSheetConsumed = {},
                    onStartSigningConsumed = {}
                ),
                reminderNotificationHost = ReminderNotificationHost(
                    state = { ReminderNotificationState.Available },
                    requestPermission = { it() },
                    openSettings = {}
                ),
                snackbarHostState = snackbarHostState
            )
        }
    }
}

/** A synthetic four-page document, loaded, with the OCR state the test needs. */
internal fun hostedDocument(
    ocrStatus: OcrStatus = OcrStatus.DONE,
    extractedText: String? = null,
    name: String = HostedDocumentName
) = DocumentDetailUiModel(
    id = HostedDocumentId,
    fileName = "$name.pdf",
    displayName = name,
    formattedDate = "15 Dec 2026, 12:00",
    pageCount = HostedPageCount,
    thumbnailUri = null,
    fileUri = "",
    ocrStatus = ocrStatus,
    extractedText = extractedText,
    hasOriginal = true
)

/** A loaded scan whose Smart suggestion shows: a tax type with an issuer, a name and a folder proposal. */
internal fun hostedSmartDocument() = hostedDocument().copy(
    category = DocumentCategoryKeys.TAX,
    categoryLabel = R.string.category_tax,
    suggestedName = "Decyzja testowa",
    preferredFolderName = "Folder testowy",
    sourceType = SOURCE_TYPE_SCAN,
    analysisType = DocumentType.TAX.name,
    analysisIssuer = "Urząd testowy",
    analysisConfidence = 0.9f
)

internal const val HostedDocumentId = 7L
internal const val HostedPageCount = 4
internal const val HostedDocumentName = "Umowa najmu – mieszkanie"
