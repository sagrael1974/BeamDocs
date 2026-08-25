package com.rafaelpaula.beamdocs.documents.ui.detail

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.traversalIndex
import androidx.compose.ui.text.style.TextOverflow
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.icons.BeamIcons
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentDetailAction
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentDetailUiModel
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentDetailUiState
import com.rafaelpaula.beamdocs.documents.ui.contract.postScanPalette
import com.rafaelpaula.beamdocs.documents.ui.detail.components.DetailErrorContent
import com.rafaelpaula.beamdocs.documents.ui.detail.components.DetailFileNotFoundContent
import com.rafaelpaula.beamdocs.documents.ui.detail.components.DetailOpeningContent
import com.rafaelpaula.beamdocs.documents.ui.detail.components.detailSigningBottomChromeHeight
import com.rafaelpaula.beamdocs.documents.ui.detail.content.DocumentDetailContentActions
import com.rafaelpaula.beamdocs.documents.ui.detail.content.DocumentDetailContentCallbacks
import com.rafaelpaula.beamdocs.documents.ui.detail.content.DocumentDetailContentHolders
import com.rafaelpaula.beamdocs.documents.ui.detail.content.DocumentDetailContentState
import com.rafaelpaula.beamdocs.documents.ui.detail.content.DocumentDetailSuccessContent
import com.rafaelpaula.beamdocs.documents.ui.viewer.DocumentViewerBackResult
import com.rafaelpaula.beamdocs.documents.ui.viewer.DocumentViewerState
import com.rafaelpaula.beamdocs.documents.ui.viewer.PdfViewerPageSlot
import com.rafaelpaula.beamdocs.documents.ui.viewer.PdfViewerUiState
import com.rafaelpaula.beamdocs.signing.ui.LocalInPlaceSigningUi

/**
 * What the detail screen renders around the loaded document, computed once by the
 * screen and handed to every part that draws it.
 */
@androidx.compose.runtime.Stable
internal data class DocumentDetailChrome(
    val previewPdfState: PdfViewerUiState,
    val ocrText: String?,
    val detailChromeAlpha: Float
)

/**
 * The loaded workspace, wrapped in the column the scaffold reserves for it.
 */
@Composable
internal fun DocumentDetailScaffoldContent(
    state: DocumentDetailScreenState,
    chrome: DocumentDetailChrome,
    holders: DocumentDetailContentHolders,
    viewerCallbacks: DocumentDetailViewerCallbacks,
    telemetry: DocumentDetailTelemetryCallbacks,
    actions: DocumentDetailScreenActions,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier) {
        DocumentDetailBody(
            state = state,
            detailChromeAlpha = chrome.detailChromeAlpha,
            onOpeningControlPanelFirstDraw = telemetry.onOpeningControlPanelFirstDraw,
            onAction = actions.onAction
        ) { success ->
            DocumentDetailSuccessContent(
                state = DocumentDetailContentState(
                    document = success.document,
                    previewPdfState = chrome.previewPdfState,
                    ocrText = chrome.ocrText,
                    isPreparingShare = state.isPreparingShare,
                    isSmartSuggestionHandled = success.isSmartSuggestionHandled,
                    detailChromeVisible = state.detailChromeVisible,
                    detailChromeAlpha = chrome.detailChromeAlpha
                ),
                holders = holders,
                callbacks = DocumentDetailContentCallbacks(
                    onVisiblePageChanged = viewerCallbacks.onVisiblePageChanged,
                    onRequestPageScroll = viewerCallbacks.onRequestPageScroll,
                    onPageNeedsRender = viewerCallbacks.onPageNeedsRender,
                    onRetryPage = viewerCallbacks.onRetryPage,
                    onPdfFirstPageRendered = telemetry.onPdfFirstPageRendered,
                    onPreviewPanelFirstDraw = telemetry.onPreviewPanelFirstDraw,
                    onControlPanelFirstDraw = telemetry.onControlPanelFirstDraw
                ),
                actions = DocumentDetailContentActions(
                    onSharePress = actions.onSharePress,
                    onSignedCopySaved = actions.onSignedCopySaved,
                    onNavigateToSigningCapacityPaywall = actions.onNavigateToSigningCapacityPaywall,
                    onAction = actions.onAction
                )
            )
        }
    }
}

/**
 * The top bar back button. Signing mode and an open OCR panel each swallow one
 * back press before the screen navigates up, in that order.
 */
internal fun detailTopBarBackAction(
    signing: DocumentDetailSigningState,
    viewerState: DocumentViewerState,
    onAction: (DocumentDetailAction) -> Unit
): () -> Unit = {
    if (signing.signingMode) {
        signing.signingMode = false
    } else {
        when (viewerState.handleBack()) {
            DocumentViewerBackResult.OcrCollapsed -> Unit
            DocumentViewerBackResult.NavigateUp -> onAction(DocumentDetailAction.BackClick)
        }
    }
}

/**
 * The snackbar sits above the bottom slot, which is scaffold content rather than
 * `bottomBar`, so its height has to be reserved here by hand.
 */
@Composable
internal fun DetailSnackbarHost(snackbarHostState: SnackbarHostState) {
    SnackbarHost(
        hostState = snackbarHostState,
        modifier = Modifier
            .navigationBarsPadding()
            .padding(bottom = detailSigningBottomChromeHeight(LocalDensity.current.fontScale))
    )
}

/**
 * Reporting the loaded screen, and the reminder sheet a caller armed. The
 * reminder request is acknowledged as soon as it opens the sheet, so returning
 * to this document later does not reopen it.
 */
@Composable
internal fun DocumentDetailScreenEffects(
    documentId: Long?,
    openReminderSheet: Boolean,
    firstPageSlot: PdfViewerPageSlot?,
    overlays: DocumentDetailOverlayState,
    telemetry: DocumentDetailTelemetryCallbacks,
    onOpenReminderSheetConsumed: () -> Unit
) {
    LaunchedEffect(openReminderSheet, documentId) {
        if (openReminderSheet && documentId != null) {
            overlays.showReminderSheet = true
            onOpenReminderSheetConsumed()
        }
    }
    SideEffect {
        if (documentId != null) {
            telemetry.onDetailSuccessComposed()
        }
    }
    LaunchedEffect(firstPageSlot) {
        if (firstPageSlot is PdfViewerPageSlot.Ready) {
            telemetry.onPdfFirstPageStateReady()
        }
    }
}

/**
 * The OCR text the panel shows. A finished document keeps its text on screen
 * while a later state carries none, so re-running recognition does not blank the
 * panel the user is reading.
 */
@Composable
internal fun rememberRetainedOcrText(document: DocumentDetailUiModel?): String? {
    val currentOcrText = document?.extractedText?.takeIf { it.isNotBlank() }
    var retainedOcrText by remember(document?.id) { mutableStateOf<String?>(null) }
    LaunchedEffect(document?.id, currentOcrText) {
        if (currentOcrText != null) {
            retainedOcrText = currentOcrText
        }
    }
    return currentOcrText ?: retainedOcrText
}

/**
 * Post-scan "Sign now" saves the document and lands here with signing armed, so
 * the app has one signing surface instead of a second screen after the save form.
 * The request is consumed even when signing is not installed, otherwise it would
 * survive and fire on some later visit to this document.
 */
@Composable
internal fun DocumentDetailSigningEntry(
    startSigning: Boolean,
    documentId: Long?,
    signing: DocumentDetailSigningState,
    onCollapseOcr: () -> Unit,
    onConsumed: () -> Unit
) {
    val signingUi = LocalInPlaceSigningUi.current
    LaunchedEffect(startSigning, documentId) {
        if (!startSigning || documentId == null) return@LaunchedEffect
        if (signingUi != null) {
            onCollapseOcr()
            signing.signingCameFromPostScan = true
            signing.signingMode = true
        }
        onConsumed()
    }
    // Leaving signing mode always closes the source picker. Whether it *opens* is
    // decided where the session is hosted, once the session has loaded — opening it
    // here would flash it over a session that already carries a saved signature.
    LaunchedEffect(signing.signingMode) {
        if (!signing.signingMode) signing.showSignatureSources = false
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun DocumentDetailTopBar(
    title: String,
    detailChromeVisible: Boolean,
    detailChromeAlpha: Float,
    showOverflow: Boolean,
    onBack: () -> Unit,
    onMore: () -> Unit
) {
    val palette = postScanPalette()
    CenterAlignedTopAppBar(
        modifier = Modifier
            .alpha(detailChromeAlpha)
            .then(
                if (detailChromeVisible) {
                    Modifier.semantics {
                        isTraversalGroup = true
                        traversalIndex = DetailTopBarTraversalIndex
                    }
                } else {
                    Modifier.clearAndSetSemantics { }
                }
            ),
        title = {
            Text(
                text = title,
                maxLines = 1,
                overflow = TextOverflow.MiddleEllipsis,
                style = MaterialTheme.typography.titleSmall
            )
        },
        navigationIcon = {
            IconButton(
                enabled = detailChromeVisible,
                onClick = onBack
            ) {
                Icon(
                    BeamIcons.Back,
                    contentDescription = stringResource(R.string.cd_back_button)
                )
            }
        },
        actions = {
            if (showOverflow) {
                IconButton(
                    enabled = detailChromeVisible,
                    onClick = onMore
                ) {
                    Icon(
                        BeamIcons.MoreVertical,
                        contentDescription = stringResource(R.string.post_scan_more_actions)
                    )
                }
            }
        },
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = palette.bg,
            navigationIconContentColor = palette.text,
            actionIconContentColor = palette.text
        )
    )
}

/** One body per load state; only `Success` draws the workspace. */
@Composable
internal fun ColumnScope.DocumentDetailBody(
    state: DocumentDetailScreenState,
    detailChromeAlpha: Float,
    onOpeningControlPanelFirstDraw: () -> Unit,
    onAction: (DocumentDetailAction) -> Unit,
    successContent: @Composable (DocumentDetailUiState.Success) -> Unit
) {
    when (val loadState = state.uiState) {
        is DocumentDetailUiState.Loading -> DetailOpeningContent(
            thumbnailUri = state.thumbnailHandoff?.thumbnailUri,
            detailChromeAlpha = detailChromeAlpha,
            onOpeningControlPanelFirstDraw = onOpeningControlPanelFirstDraw,
            modifier = Modifier.fillMaxSize()
        )
        is DocumentDetailUiState.FileNotFound -> DetailFileNotFoundContent(
            onDeleteOrphan = { onAction(DocumentDetailAction.DeleteOrphanClick) },
            onBack = { onAction(DocumentDetailAction.BackClick) }
        )
        is DocumentDetailUiState.Error -> DetailErrorContent(message = loadState.message)
        is DocumentDetailUiState.Success -> successContent(loadState)
    }
}

private const val DetailTopBarTraversalIndex = 0f
