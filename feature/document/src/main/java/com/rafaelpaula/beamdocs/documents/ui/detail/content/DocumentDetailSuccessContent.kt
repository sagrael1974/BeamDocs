package com.rafaelpaula.beamdocs.documents.ui.detail.content

import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.AnnotatedString
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.components.BeamBottomSheetDragHandle
import com.rafaelpaula.beamdocs.core.ui.components.BeamPageOverlaySurface
import com.rafaelpaula.beamdocs.core.ui.icons.BeamIcons
import com.rafaelpaula.beamdocs.core.ui.theme.BeamColors
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentDetailAction
import com.rafaelpaula.beamdocs.documents.ui.detail.components.DetailCollapsedOcrDock
import com.rafaelpaula.beamdocs.documents.ui.detail.components.DetailControlPanelActions
import com.rafaelpaula.beamdocs.documents.ui.detail.components.DetailDocumentControlPanel
import com.rafaelpaula.beamdocs.documents.ui.detail.components.DetailGoToLastPageHint
import com.rafaelpaula.beamdocs.documents.ui.detail.components.DetailOcrBottomPanel
import com.rafaelpaula.beamdocs.documents.ui.detail.components.DetailPreviewCallbacks
import com.rafaelpaula.beamdocs.documents.ui.detail.components.DetailPreviewPanel
import com.rafaelpaula.beamdocs.documents.ui.detail.components.detailSigningBottomChromeHeight
import com.rafaelpaula.beamdocs.documents.ui.detail.components.documentWorkspaceTelemetry
import com.rafaelpaula.beamdocs.documents.ui.detail.previewArtifactName
import com.rafaelpaula.beamdocs.documents.ui.detail.rememberOcrBodyNestedScrollConnection
import com.rafaelpaula.beamdocs.documents.ui.contract.sharePlainText
import com.rafaelpaula.beamdocs.documents.ui.viewer.DocumentViewer
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentViewerEvent
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentViewerUiState
import com.rafaelpaula.beamdocs.documents.ui.detail.DocumentDetailSigningState
import com.rafaelpaula.beamdocs.documents.ui.viewer.PdfViewerUiState
import com.rafaelpaula.beamdocs.signing.ui.InPlaceSigningSession
import com.rafaelpaula.beamdocs.signing.ui.InPlaceSigningUi
import com.rafaelpaula.beamdocs.signing.ui.LocalInPlaceSigningUi

/**
 * The detail screen once the document has loaded: the shared PDF viewer, the OCR
 * panel it hosts, and the bottom slot — which is either the OCR dock plus the
 * action rail, or the in-place signing action bar.
 *
 * This is the body of the `Success` branch and nothing else. Everything it draws
 * is a parameter; every interaction leaves through a callback or through the
 * state holders it shares with the screen.
 */
@Composable
internal fun DocumentDetailSuccessContent(
    state: DocumentDetailContentState,
    holders: DocumentDetailContentHolders,
    callbacks: DocumentDetailContentCallbacks,
    actions: DocumentDetailContentActions
) {
    // Signing lives in its own feature and is reached only through this contract, so
    // the document feature never depends on the signatures feature. Null means the
    // composition root did not install signing — the Sign affordance then stays off.
    val signingUi = LocalInPlaceSigningUi.current
    val signingSession = rememberInPlaceSigningSession(
        state = state,
        holders = holders,
        signingUi = signingUi,
        actions = actions
    )
    val ocrActionFocusRequester = remember { FocusRequester() }
    val ocrBodyNestedScrollConnection = rememberOcrBodyNestedScrollConnection(holders.viewerState)

    DocumentViewer(
        state = DocumentViewerUiState(panelPosition = holders.viewerState.panelPosition),
        viewerState = holders.viewerState,
        ocrActionFocusRequester = ocrActionFocusRequester,
        collapsedPanelBottomInset = DetailCollapsedOcrBottomInset,
        ocrPanel = { _, _, dragHandleModifier ->
            DetailOcrPanelSlot(
                state = state,
                dragHandleModifier = dragHandleModifier,
                bodyNestedScrollConnection = ocrBodyNestedScrollConnection,
                onAction = actions.onAction
            )
        }
    ) { isOcrPanelOpen ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .navigationBarsPadding()
        ) {
            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(BeamUi.space12)
            ) {
                DetailPreviewArea(
                    state = state,
                    holders = holders,
                    signingUi = signingUi,
                    signingSession = signingSession,
                    callbacks = callbacks,
                    isOcrPanelOpen = isOcrPanelOpen,
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .padding(horizontal = BeamUi.space20)
                )
                DetailBottomSlot(
                    state = state,
                    holders = holders,
                    signingUi = signingUi,
                    signingSession = signingSession,
                    callbacks = callbacks,
                    actions = actions,
                    isOcrPanelOpen = isOcrPanelOpen,
                    ocrActionFocusRequester = ocrActionFocusRequester
                )
            }
        }

        if (signingUi != null && signingSession != null && holders.signing.showSignatureSources) {
            DetailSignatureSourceSheet(
                signingUi = signingUi,
                session = signingSession,
                signing = holders.signing
            )
        }
    }
}

/**
 * The in-place signing session, if signing is armed and installed.
 *
 * The source sheet exists to pick ink, so it opens only when the session has
 * none — gated on the load resolving, because on the loading frame `hasSignature`
 * is still false and deciding then flashes the sheet open and shut the moment the
 * saved default arrives.
 */
@Composable
private fun rememberInPlaceSigningSession(
    state: DocumentDetailContentState,
    holders: DocumentDetailContentHolders,
    signingUi: InPlaceSigningUi?,
    actions: DocumentDetailContentActions
): InPlaceSigningSession? {
    val signing = holders.signing
    val session: InPlaceSigningSession? = if (signing.signingMode && signingUi != null) {
        signingUi.rememberSession(
            documentId = state.document.id,
            currentPageIndex = state.previewPdfState.visiblePage,
            snackbarHostState = holders.snackbarHostState,
            onExit = { signing.signingMode = false },
            onSignedCopySaved = { newId ->
                actions.onSignedCopySaved(newId, signing.signingCameFromPostScan)
            },
            onNavigateToCapacityPaywall = actions.onNavigateToSigningCapacityPaywall
        )
    } else {
        null
    }
    LaunchedEffect(session?.isLoading, session?.hasSignature) {
        val loaded = session ?: return@LaunchedEffect
        if (loaded.isLoading) return@LaunchedEffect
        signing.showSignatureSources = !loaded.hasSignature
    }
    // Keep the signing VM's page synced to the viewer's authoritative visible
    // page (drives which page gets edited/saved). Effect-based rather than via
    // the onVisiblePageChanged callback so it stays reliable on manual swipes.
    LaunchedEffect(session, state.previewPdfState.visiblePage) {
        session?.onPageChanged(state.previewPdfState.visiblePage)
    }
    return session
}

/** The recognized-text panel the viewer hosts. */
@Composable
private fun DetailOcrPanelSlot(
    state: DocumentDetailContentState,
    dragHandleModifier: Modifier,
    bodyNestedScrollConnection: NestedScrollConnection,
    onAction: (DocumentDetailAction) -> Unit
) {
    val clipboardManager = LocalClipboardManager.current
    val context = LocalContext.current
    val textCopiedMessage = stringResource(R.string.ocr_text_copied)
    DetailOcrBottomPanel(
        document = state.document,
        text = state.ocrText,
        dragHandleModifier = dragHandleModifier,
        bodyNestedScrollConnection = bodyNestedScrollConnection,
        onCopyAll = { text ->
            clipboardManager.setText(AnnotatedString(text))
            Toast.makeText(context, textCopiedMessage, Toast.LENGTH_SHORT).show()
        },
        onShareText = { text -> sharePlainText(context, text) },
        onRetryOcr = { onAction(DocumentDetailAction.RetryOcr) }
    )
}

/**
 * The page preview and everything anchored to it: the signature overlay, the
 * affordance that reopens the source sheet, and the jump-to-last-page hint.
 */
@Composable
private fun DetailPreviewArea(
    state: DocumentDetailContentState,
    holders: DocumentDetailContentHolders,
    signingUi: InPlaceSigningUi?,
    signingSession: InPlaceSigningSession?,
    callbacks: DocumentDetailContentCallbacks,
    isOcrPanelOpen: Boolean,
    modifier: Modifier = Modifier
) {
    val signing = holders.signing
    val previewPdfState = state.previewPdfState
    var firstPageContentSettledReported by remember(state.document.id) { mutableStateOf(false) }
    Box(modifier = modifier) {
        DetailPreviewPanel(
            document = state.document,
            previewPdfState = previewPdfState,
            callbacks = DetailPreviewCallbacks(
                onVisiblePageChanged = callbacks.onVisiblePageChanged,
                onPageNeedsRender = callbacks.onPageNeedsRender,
                onRetryPage = callbacks.onRetryPage,
                onFirstPageContentSettled = {
                    if (!firstPageContentSettledReported) {
                        firstPageContentSettledReported = true
                        callbacks.onPdfFirstPageRendered()
                    }
                },
                onFirstDraw = {
                    callbacks.onPreviewPanelFirstDraw(previewArtifactName(previewPdfState))
                }
            ),
            chromeAlpha = state.detailChromeAlpha,
            zoomEnabled = !signing.signingMode,
            pageOverlay = { pageIndex ->
                // Show the signature on the page the viewer is actually showing
                // (authoritative), following manual swipes. Its placement is that
                // page's own (or the per-page default).
                if (signingUi != null && signingSession != null && signingSession.hasSignature &&
                    pageIndex == previewPdfState.visiblePage
                ) {
                    signingUi.PageOverlay(session = signingSession, pageIndex = pageIndex)
                }
            },
            modifier = Modifier
                .fillMaxSize()
                .then(
                    if (isOcrPanelOpen && !signing.signingMode) {
                        Modifier
                            .pointerInput(Unit) {
                                awaitPointerEventScope {
                                    while (true) {
                                        val event = awaitPointerEvent()
                                        event.changes.forEach { it.consume() }
                                    }
                                }
                            }
                            .clearAndSetSemantics { }
                    } else {
                        Modifier
                    }
                )
        )

        if (signingSession != null) {
            DetailSigningPreviewAffordances(
                previewPdfState = previewPdfState,
                onChangeSignature = { signing.showSignatureSources = true },
                onRequestPageScroll = callbacks.onRequestPageScroll
            )
        }
    }
}

/**
 * What signing adds on top of the preview. The jump-to-last-page hint is anchored
 * to the viewport, not to a page: routing it through `pageOverlay` would render it
 * against the page cell and could briefly double during a swipe. It sits at
 * BottomCenter so it can never collide with the TopEnd page indicator.
 */
@Composable
private fun BoxScope.DetailSigningPreviewAffordances(
    previewPdfState: PdfViewerUiState,
    onChangeSignature: () -> Unit,
    onRequestPageScroll: (Int) -> Unit
) {
    // Re-open the source sheet to change/add a signature — never resizes the document.
    BeamPageOverlaySurface(
        onClick = onChangeSignature,
        modifier = Modifier
            .align(Alignment.TopStart)
            .padding(BeamUi.space8),
        contentPadding = PaddingValues(BeamUi.space8)
    ) {
        Icon(
            BeamIcons.Signature,
            contentDescription = stringResource(R.string.add_signature_prompt),
            modifier = Modifier.size(BeamUi.iconSm)
        )
    }
    // Move/resize controls are tethered to the signature inside SignatureOverlay
    // (WCAG 2.5.7 non-drag alternative), so no screen-docked bar here.
    val lastPageIndex = previewPdfState.pageCount - 1
    DetailGoToLastPageHint(
        visible = previewPdfState.pageCount > 1 && previewPdfState.visiblePage < lastPageIndex,
        onClick = { onRequestPageScroll(lastPageIndex) },
        modifier = Modifier.align(Alignment.BottomCenter)
    )
}

/**
 * The bottom slot: the signing action bar while signing, otherwise the OCR dock
 * and the action rail. Both reserve the same height so the shared viewer above
 * never resizes when signing starts.
 */
@Composable
private fun ColumnScope.DetailBottomSlot(
    state: DocumentDetailContentState,
    holders: DocumentDetailContentHolders,
    signingUi: InPlaceSigningUi?,
    signingSession: InPlaceSigningSession?,
    callbacks: DocumentDetailContentCallbacks,
    actions: DocumentDetailContentActions,
    isOcrPanelOpen: Boolean,
    ocrActionFocusRequester: FocusRequester
) {
    if (signingUi != null && signingSession != null) {
        signingUi.ActionBar(
            session = signingSession,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = BeamUi.space20)
                .heightIn(min = detailSigningBottomChromeHeight(LocalDensity.current.fontScale))
        )
        return
    }
    val viewerState = holders.viewerState
    val signing = holders.signing
    val overlays = holders.overlays
    DetailCollapsedOcrDock(
        document = state.document,
        interactive = viewerState.isCollapsedDockInteractive,
        focusRequester = ocrActionFocusRequester,
        onClick = { viewerState.onEvent(DocumentViewerEvent.ShowOcr) }
    )
    DetailDocumentControlPanel(
        document = state.document,
        isPreparingShare = state.isPreparingShare,
        isSmartSuggestionHandled = state.isSmartSuggestionHandled,
        enabled = state.detailChromeVisible && !isOcrPanelOpen,
        actions = DetailControlPanelActions(
            onSharePress = actions.onSharePress,
            onShare = { actions.onAction(DocumentDetailAction.ShareClick) },
            onSign = {
                if (signingUi != null) {
                    viewerState.collapseOcr()
                    // In-detail signing returns to the signed copy, not home.
                    signing.signingCameFromPostScan = false
                    signing.signingMode = true
                }
            },
            onReminder = { overlays.showReminderSheet = true },
            onMore = { overlays.showOverflowSheet = true },
            onApplySmartName = { name ->
                actions.onAction(DocumentDetailAction.ApplySmartName(name))
            },
            onApplySmartFolder = { folderName ->
                actions.onAction(DocumentDetailAction.ApplySmartFolder(folderName))
            },
            onReviewSmartSuggestion = { overlays.showSmartEditSheet = true }
        ),
        modifier = Modifier
            .documentWorkspaceTelemetry(
                onPlaced = {},
                onFirstDraw = callbacks.onControlPanelFirstDraw
            )
            .alpha(state.detailChromeAlpha)
            .then(
                if (!state.detailChromeVisible || isOcrPanelOpen) {
                    Modifier.clearAndSetSemantics { }
                } else {
                    Modifier
                }
            )
    )
}

/** Where the signature comes from. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DetailSignatureSourceSheet(
    signingUi: InPlaceSigningUi,
    session: InPlaceSigningSession,
    signing: DocumentDetailSigningState
) {
    val signatureSourceSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = {
            // Two-close rule: no signature yet → leave signing entirely
            // (no dead-end); signature placed → just close the sheet.
            if (session.hasSignature) {
                signing.showSignatureSources = false
            } else {
                signing.signingMode = false
            }
        },
        sheetState = signatureSourceSheetState,
        dragHandle = { BeamBottomSheetDragHandle() },
        shape = RoundedCornerShape(
            topStart = BeamUi.sheetTopRadius,
            topEnd = BeamUi.sheetTopRadius
        ),
        containerColor = BeamColors.current.surfaceHigh,
        contentColor = BeamColors.current.text
    ) {
        signingUi.SourceSheetContent(
            session = session,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = BeamUi.space20)
                .navigationBarsPadding()
                .padding(bottom = BeamUi.space16)
        )
    }
}

private val DetailBottomRailHeight = BeamUi.bottomNavShellHeight
private val DetailCollapsedOcrBottomInset =
    DetailBottomRailHeight + BeamUi.space12
