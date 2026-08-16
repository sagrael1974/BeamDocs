package com.rafaelpaula.beamdocs.documents.ui.detail.content

import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material3.SnackbarHostState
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
import com.rafaelpaula.beamdocs.documents.ui.detail.DocumentDetailOverlayState
import com.rafaelpaula.beamdocs.documents.ui.detail.DocumentDetailSigningState
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentDetailUiModel
import com.rafaelpaula.beamdocs.documents.ui.detail.components.DetailCollapsedOcrDock
import com.rafaelpaula.beamdocs.documents.ui.detail.components.DetailDocumentControlPanel
import com.rafaelpaula.beamdocs.documents.ui.detail.components.DetailGoToLastPageHint
import com.rafaelpaula.beamdocs.documents.ui.detail.components.DetailOcrBottomPanel
import com.rafaelpaula.beamdocs.documents.ui.detail.components.DetailPreviewPanel
import com.rafaelpaula.beamdocs.documents.ui.detail.components.detailSigningBottomChromeHeight
import com.rafaelpaula.beamdocs.documents.ui.detail.components.documentWorkspaceTelemetry
import com.rafaelpaula.beamdocs.documents.ui.detail.previewArtifactName
import com.rafaelpaula.beamdocs.documents.ui.detail.rememberOcrBodyNestedScrollConnection
import com.rafaelpaula.beamdocs.documents.ui.contract.sharePlainText
import com.rafaelpaula.beamdocs.documents.ui.viewer.DocumentViewer
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentViewerEvent
import com.rafaelpaula.beamdocs.documents.ui.viewer.DocumentViewerState
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentViewerUiState
import com.rafaelpaula.beamdocs.documents.ui.viewer.PdfViewerUiState
import com.rafaelpaula.beamdocs.signing.ui.InPlaceSigningSession
import com.rafaelpaula.beamdocs.signing.ui.LocalInPlaceSigningUi

/**
 * The detail screen once the document has loaded: the shared PDF viewer, the OCR
 * panel it hosts, and the bottom slot — which is either the OCR dock plus the
 * action rail, or the in-place signing action bar.
 *
 * This is the body of the `Success` branch and nothing else. Everything it draws
 * is a parameter; every interaction leaves through a callback or through the two
 * state holders it shares with the screen.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun DocumentDetailSuccessContent(
    document: DocumentDetailUiModel,
    previewPdfStateWithHandoff: PdfViewerUiState,
    viewerState: DocumentViewerState,
    signing: DocumentDetailSigningState,
    overlays: DocumentDetailOverlayState,
    ocrText: String?,
    snackbarHostState: SnackbarHostState,
    isPreparingShare: Boolean,
    detailChromeVisible: Boolean,
    detailChromeAlpha: Float,
    onVisiblePageChanged: (Int, Int) -> Unit,
    onRequestPageScroll: (Int) -> Unit,
    onPageNeedsRender: (Int, Int) -> Unit,
    onRetryPage: (Int, Int) -> Unit,
    onPdfFirstPageRendered: () -> Unit,
    onPreviewPanelFirstDraw: (String) -> Unit,
    onControlPanelFirstDraw: () -> Unit,
    onSharePress: () -> Unit,
    onSignedCopySaved: (newDocumentId: Long, cameFromPostScan: Boolean) -> Unit,
    onNavigateToSigningCapacityPaywall: () -> Unit,
    onAction: (DocumentDetailAction) -> Unit
) {
    // Signing lives in its own feature and is reached only through this contract, so
    // the document feature never depends on the signatures feature. Null means the
    // composition root did not install signing — the Sign affordance then stays off.
    val signingUi = LocalInPlaceSigningUi.current
    val clipboardManager = LocalClipboardManager.current
    val context = LocalContext.current
    val textCopiedMessage = stringResource(R.string.ocr_text_copied)
    val ocrActionFocusRequester = remember { FocusRequester() }
    val ocrBodyNestedScrollConnection = rememberOcrBodyNestedScrollConnection(viewerState)
    val signatureSourceSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var firstPageContentSettledReported by remember(document.id) { mutableStateOf(false) }

    // In-place signing (1A): overlay the interactive signature onto the
    // SAME shared viewer rather than mounting a second pager. The session
    // owns the ViewModel/events/launchers/dialogs; here we only inject the
    // overlay, swap the bottom slot, and drive the source sheet.
    val signingSession: InPlaceSigningSession? = if (signing.signingMode && signingUi != null) {
        signingUi.rememberSession(
            documentId = document.id,
            currentPageIndex = previewPdfStateWithHandoff.visiblePage,
            snackbarHostState = snackbarHostState,
            onExit = { signing.signingMode = false },
            onSignedCopySaved = { newId ->
                onSignedCopySaved(newId, signing.signingCameFromPostScan)
            },
            onNavigateToCapacityPaywall = onNavigateToSigningCapacityPaywall
        )
    } else {
        null
    }
    // The source sheet exists to pick ink, so it opens only when the session
    // has none. A saved default signature is already loaded by the session,
    // which means signing opens straight into placement and the sheet waits
    // for the floating "change signature" affordance.
    //
    // Gated on the load resolving: on the loading frame hasSignature is still
    // false, so deciding then flashes the sheet open and shut again the moment
    // the default arrives — the user never gets to use it.
    LaunchedEffect(signingSession?.isLoading, signingSession?.hasSignature) {
        val session = signingSession ?: return@LaunchedEffect
        if (session.isLoading) return@LaunchedEffect
        signing.showSignatureSources = !session.hasSignature
    }
    // Keep the signing VM's page synced to the viewer's authoritative visible
    // page (drives which page gets edited/saved). Effect-based rather than via
    // the onVisiblePageChanged callback so it stays reliable on manual swipes.
    LaunchedEffect(signingSession, previewPdfStateWithHandoff.visiblePage) {
        signingSession?.onPageChanged(previewPdfStateWithHandoff.visiblePage)
    }

    DocumentViewer(
        state = DocumentViewerUiState(panelPosition = viewerState.panelPosition),
        viewerState = viewerState,
        ocrActionFocusRequester = ocrActionFocusRequester,
        collapsedPanelBottomInset = DetailCollapsedOcrBottomInset,
        ocrPanel = { _, _, dragHandleModifier ->
            DetailOcrBottomPanel(
                document = document,
                text = ocrText,
                dragHandleModifier = dragHandleModifier,
                bodyNestedScrollConnection = ocrBodyNestedScrollConnection,
                onCopyAll = { text ->
                    clipboardManager.setText(AnnotatedString(text))
                    Toast.makeText(context, textCopiedMessage, Toast.LENGTH_SHORT).show()
                },
                onShareText = { text -> sharePlainText(context, text) },
                onRetryOcr = { onAction(DocumentDetailAction.RetryOcr) }
            )
        }
    ) { isOcrPanelOpen ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .navigationBarsPadding()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(BeamUi.space12)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .padding(horizontal = BeamUi.space20)
                ) {
                    DetailPreviewPanel(
                        document = document,
                        previewPdfState = previewPdfStateWithHandoff,
                        onVisiblePageChanged = onVisiblePageChanged,
                        onPageNeedsRender = onPageNeedsRender,
                        onRetryPage = onRetryPage,
                        onFirstPageContentSettled = {
                            if (!firstPageContentSettledReported) {
                                firstPageContentSettledReported = true
                                onPdfFirstPageRendered()
                            }
                        },
                        onFirstDraw = {
                            onPreviewPanelFirstDraw(previewArtifactName(previewPdfStateWithHandoff))
                        },
                        chromeAlpha = detailChromeAlpha,
                        zoomEnabled = !signing.signingMode,
                        pageOverlay = { pageIndex ->
                            val ui = signingUi
                            val session = signingSession
                            // Show the signature on the page the viewer is actually
                            // showing (authoritative), following manual swipes. Its
                            // placement is that page's own (or the per-page default).
                            if (ui != null && session != null && session.hasSignature &&
                                pageIndex == previewPdfStateWithHandoff.visiblePage
                            ) {
                                ui.PageOverlay(session = session, pageIndex = pageIndex)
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
                        // Re-open the source sheet to change/add a signature —
                        // never resizes the document.
                        BeamPageOverlaySurface(
                            onClick = { signing.showSignatureSources = true },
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
                        // Move/resize controls are now tethered to the signature
                        // inside SignatureOverlay (WCAG 2.5.7 non-drag alternative),
                        // so no screen-docked bar here.

                        // "Sign where you are" (v2.3): for multi-page docs, a discreet
                        // non-blocking hint to jump to the last page (contracts). Tapping
                        // scrolls there; it naturally disappears once on the last page.
                        // Anchored to the viewport bottom, not per page: routing it
                        // through pageOverlay would render it against the page cell and
                        // could briefly double during a swipe. It sits at BottomCenter
                        // so it can never collide with the TopEnd page indicator.
                        val lastPageIndex = previewPdfStateWithHandoff.pageCount - 1
                        DetailGoToLastPageHint(
                            visible = previewPdfStateWithHandoff.pageCount > 1 &&
                                previewPdfStateWithHandoff.visiblePage < lastPageIndex,
                            onClick = { onRequestPageScroll(lastPageIndex) },
                            modifier = Modifier.align(Alignment.BottomCenter)
                        )
                    }
                }
                if (signingUi != null && signingSession != null) {
                    // Bottom slot swapped for signing: reserve the same height as
                    // the OCR dock + rail so the shared viewer above never resizes.
                    signingUi.ActionBar(
                        session = signingSession,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = BeamUi.space20)
                            .heightIn(
                                min = detailSigningBottomChromeHeight(
                                    LocalDensity.current.fontScale
                                )
                            )
                    )
                } else {
                    DetailCollapsedOcrDock(
                        document = document,
                        interactive = viewerState.isCollapsedDockInteractive,
                        focusRequester = ocrActionFocusRequester,
                        onClick = { viewerState.onEvent(DocumentViewerEvent.ShowOcr) }
                    )
                    DetailDocumentControlPanel(
                        document = document,
                        isPreparingShare = isPreparingShare,
                        enabled = detailChromeVisible && !isOcrPanelOpen,
                        onSharePress = onSharePress,
                        onShare = { onAction(DocumentDetailAction.ShareClick) },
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
                            onAction(DocumentDetailAction.ApplySmartName(name))
                        },
                        onApplySmartFolder = { folderName ->
                            onAction(DocumentDetailAction.ApplySmartFolder(folderName))
                        },
                        onReviewSmartSuggestion = { overlays.showSmartEditSheet = true },
                        modifier = Modifier
                            .documentWorkspaceTelemetry(
                                onPlaced = {},
                                onFirstDraw = onControlPanelFirstDraw
                            )
                            .alpha(detailChromeAlpha)
                            .then(
                                if (!detailChromeVisible || isOcrPanelOpen) {
                                    Modifier.clearAndSetSemantics { }
                                } else {
                                    Modifier
                                }
                            )
                    )
                }
            }
        }

        if (signingUi != null && signingSession != null && signing.showSignatureSources) {
            ModalBottomSheet(
                onDismissRequest = {
                    // Two-close rule: no signature yet → leave signing entirely
                    // (no dead-end); signature placed → just close the sheet.
                    if (signingSession.hasSignature) {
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
                    session = signingSession,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = BeamUi.space20)
                        .navigationBarsPadding()
                        .padding(bottom = BeamUi.space16)
                )
            }
        }
    }
}

private val DetailBottomRailHeight = BeamUi.bottomNavShellHeight
private val DetailCollapsedOcrBottomInset =
    DetailBottomRailHeight + BeamUi.space12
