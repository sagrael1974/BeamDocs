package com.rafaelpaula.beamdocs.documents.ui.detail

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.traversalIndex
import androidx.compose.ui.text.style.TextOverflow
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.components.BeamSnackbarHost
import com.rafaelpaula.beamdocs.core.ui.icons.BeamIcons
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentDetailAction
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentDetailUiModel
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentDetailUiState
import com.rafaelpaula.beamdocs.documents.ui.contract.postScanPalette
import com.rafaelpaula.beamdocs.documents.ui.detail.components.DetailErrorContent
import com.rafaelpaula.beamdocs.documents.ui.detail.components.DetailFileNotFoundContent
import com.rafaelpaula.beamdocs.documents.ui.detail.components.DetailOpeningContent
import com.rafaelpaula.beamdocs.documents.ui.detail.components.rememberDetailBottomChrome
import com.rafaelpaula.beamdocs.documents.ui.detail.components.rememberDetailWorkspaceLayout
import com.rafaelpaula.beamdocs.documents.ui.detail.content.DocumentDetailContentActions
import com.rafaelpaula.beamdocs.documents.ui.detail.content.DocumentDetailContentCallbacks
import com.rafaelpaula.beamdocs.documents.ui.detail.content.DocumentDetailContentHolders
import com.rafaelpaula.beamdocs.documents.ui.detail.content.DocumentDetailContentState
import com.rafaelpaula.beamdocs.documents.ui.detail.content.DocumentDetailSuccessContent
import com.rafaelpaula.beamdocs.documents.ui.viewer.DocumentViewerBackResult
import com.rafaelpaula.beamdocs.documents.ui.viewer.DocumentViewerState
import com.rafaelpaula.beamdocs.pdf.ui.viewer.PdfViewerPageSlot
import com.rafaelpaula.beamdocs.pdf.ui.viewer.PdfViewerUiState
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
                    detailChromeAlpha = chrome.detailChromeAlpha,
                    showsOriginal = state.showsOriginal
                ),
                holders = holders,
                callbacks = DocumentDetailContentCallbacks(
                    onVisiblePageChanged = viewerCallbacks.onVisiblePageChanged,
                    onPageNeedsRender = viewerCallbacks.onPageNeedsRender,
                    onRetryPage = viewerCallbacks.onRetryPage,
                    onPdfFirstPageRendered = telemetry.onPdfFirstPageRendered,
                    onPreviewPanelFirstDraw = telemetry.onPreviewPanelFirstDraw,
                    onControlPanelFirstDraw = telemetry.onControlPanelFirstDraw
                ),
                actions = DocumentDetailContentActions(
                    onSharePress = actions.onSharePress,
                    onRevisionSaved = actions.onRevisionSaved,
                    onAction = actions.onAction,
                    onShowCurrent = actions.onShowCurrent
                )
            )
        }
    }
}

/**
 * The document's name on one line, shortened in the middle. With [onClick] the
 * name is the rename entry: the minimum touch height is the tap target, the look is
 * unchanged and TalkBack announces it as a button that renames.
 */
@Composable
private fun DocumentDetailTitle(title: String, onClick: (() -> Unit)?) {
    val renameLabel = stringResource(R.string.rename)
    Text(
        text = title,
        maxLines = 1,
        overflow = TextOverflow.MiddleEllipsis,
        style = MaterialTheme.typography.titleSmall,
        modifier = if (onClick != null) {
            Modifier
                .heightIn(min = BeamUi.minTouchTarget)
                .clickable(onClickLabel = renameLabel, role = Role.Button, onClick = onClick)
                .wrapContentHeight(Alignment.CenterVertically)
        } else {
            Modifier
        }
    )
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
 * The top bar back button while the document loads. There is no signing or OCR
 * to close yet and no reason to wait for the view model: the tap is reported and
 * the screen navigates up directly.
 */
internal fun detailLoadingBackAction(
    onBackTap: () -> Unit,
    onNavigateBack: () -> Unit
): () -> Unit = {
    onBackTap()
    onNavigateBack()
}

/**
 * The snackbar sits above the bottom slot, which is scaffold content rather than
 * `bottomBar`, so its height has to be reserved here by hand. Beside the page the
 * slot is a column at the end edge, and the snackbar stays over that column
 * instead of spreading across the page.
 */
@Composable
internal fun DetailSnackbarHost(snackbarHostState: SnackbarHostState) {
    val workspace = rememberDetailWorkspaceLayout()
    val hostModifier = Modifier
        .navigationBarsPadding()
        .padding(bottom = rememberDetailBottomChrome().signingChromeHeight)
    if (!workspace.isSideBySide) {
        BeamSnackbarHost(hostState = snackbarHostState, modifier = hostModifier)
        return
    }
    Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.BottomEnd) {
        BeamSnackbarHost(
            hostState = snackbarHostState,
            modifier = hostModifier.width(workspace.sideColumnWidth)
        )
    }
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
 * Signing is entered from the detail dock, or armed by a document card menu that
 * opened this document to sign it. The request is consumed even when signing is not
 * installed, otherwise it would survive and fire on some later visit.
 */
@Composable
internal fun DocumentDetailSigningEntry(
    startSigning: Boolean,
    documentId: Long?,
    signing: DocumentDetailSigningState,
    onCollapseOcr: () -> Unit,
    onConsumed: () -> Unit,
    onEditingChanged: (Boolean) -> Unit
) {
    val signingUi = LocalInPlaceSigningUi.current
    LaunchedEffect(startSigning, documentId) {
        if (!startSigning || documentId == null) return@LaunchedEffect
        if (signingUi != null) {
            onCollapseOcr()
            signing.signingMode = true
        }
        onConsumed()
    }
    // Leaving signing mode always closes the source picker. Whether it *opens* is
    // decided where the session is hosted, once the session has loaded â€” opening it
    // here would flash it over a session that already carries a saved signature.
    LaunchedEffect(signing.signingMode) {
        if (!signing.signingMode) signing.showSignatureSources = false
        onEditingChanged(signing.signingMode)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun DocumentDetailTopBar(
    title: String,
    detailChromeVisible: Boolean,
    detailChromeAlpha: Float,
    onBack: () -> Unit,
    backLabel: String = stringResource(R.string.cd_back_button),
    onTitleClick: (() -> Unit)? = null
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
            DocumentDetailTitle(
                title = title,
                onClick = onTitleClick.takeIf { detailChromeVisible }
            )
        },
        navigationIcon = {
            IconButton(
                enabled = detailChromeVisible,
                onClick = onBack
            ) {
                Icon(
                    BeamIcons.Back,
                    contentDescription = backLabel
                )
            }
        },
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = palette.bg,
            navigationIconContentColor = palette.text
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

internal const val DetailTopBarTraversalIndex = 0f
