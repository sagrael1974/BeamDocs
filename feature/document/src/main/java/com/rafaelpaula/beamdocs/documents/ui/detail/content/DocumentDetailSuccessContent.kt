package com.rafaelpaula.beamdocs.documents.ui.detail.content

import android.widget.Toast
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.AnnotatedString
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentDetailAction
import com.rafaelpaula.beamdocs.documents.ui.detail.components.DetailCollapsedOcrDock
import com.rafaelpaula.beamdocs.documents.ui.detail.components.DetailControlPanelActions
import com.rafaelpaula.beamdocs.documents.ui.detail.components.DetailDocumentControlPanel
import com.rafaelpaula.beamdocs.documents.ui.detail.components.DetailDockStack
import com.rafaelpaula.beamdocs.documents.ui.detail.components.DetailOcrDockToRailGap
import com.rafaelpaula.beamdocs.documents.ui.detail.components.DetailOcrBottomPanel
import com.rafaelpaula.beamdocs.documents.ui.detail.components.DetailWorkspaceFrame
import com.rafaelpaula.beamdocs.documents.ui.detail.components.rememberDetailBottomChrome
import com.rafaelpaula.beamdocs.documents.ui.detail.components.rememberDetailWorkspaceLayout
import com.rafaelpaula.beamdocs.documents.ui.detail.components.documentWorkspaceTelemetry
import com.rafaelpaula.beamdocs.documents.ui.detail.rememberOcrBodyNestedScrollConnection
import com.rafaelpaula.beamdocs.documents.ui.contract.sharePlainText
import com.rafaelpaula.beamdocs.documents.ui.viewer.DocumentViewer
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentViewerEvent
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentViewerUiState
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
    // One arrangement for signing and for reading: the column beside the page keeps
    // its width in both, so starting to sign never resizes the page.
    val workspaceLayout = rememberDetailWorkspaceLayout()

    DocumentViewer(
        state = DocumentViewerUiState(panelPosition = holders.viewerState.panelPosition),
        viewerState = holders.viewerState,
        ocrActionFocusRequester = ocrActionFocusRequester,
        collapsedPanelBottomInset = DetailCollapsedOcrBottomInset,
        ocrPanelWidth = workspaceLayout.sideColumnWidth,
        ocrPanel = { _, _, dragHandleModifier ->
            DetailOcrPanelSlot(
                state = state,
                dragHandleModifier = dragHandleModifier,
                bodyNestedScrollConnection = ocrBodyNestedScrollConnection
            )
        }
    ) { isOcrPanelOpen ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .navigationBarsPadding()
        ) {
            DetailWorkspaceFrame(
                layout = workspaceLayout,
                preview = { previewModifier ->
                    DetailPreviewArea(
                        state = state,
                        holders = holders,
                        signingUi = signingUi,
                        signingSession = signingSession,
                        callbacks = callbacks,
                        isOcrPanelOpen = isOcrPanelOpen,
                        modifier = previewModifier
                    )
                },
                dock = {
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
            )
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

/** The recognized-text panel the viewer hosts. */
@Composable
private fun DetailOcrPanelSlot(
    state: DocumentDetailContentState,
    dragHandleModifier: Modifier,
    bodyNestedScrollConnection: NestedScrollConnection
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
        onShareText = { text -> sharePlainText(context, text) }
    )
}

/**
 * The bottom slot: the signing action bar once a signature is placed (or the
 * document cannot be signed), otherwise the OCR dock and the action rail. While
 * the signature source is still being chosen the rail stays, inert under the
 * source sheet, because dismissing that sheet returns to it. Both reserve the
 * same height so the shared viewer above never resizes when signing starts.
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
    if (signingUi != null && signingSession != null &&
        detailSigningPhase(signingSession) != DetailSigningPhase.ChoosingSource
    ) {
        // Stacked, the bar reserves the dock's height so the page above keeps its size.
        // Beside the page the column already holds the page's size; a reserve there
        // would only push the bar's own buttons further down the column.
        val reservesDockHeight = !rememberDetailWorkspaceLayout().isSideBySide
        val signingChromeHeight = rememberDetailBottomChrome().signingChromeHeight
        signingUi.ActionBar(
            session = signingSession,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = BeamUi.space20)
                .then(if (reservesDockHeight) Modifier.heightIn(min = signingChromeHeight) else Modifier)
        )
        return
    }
    val viewerState = holders.viewerState
    DetailDockStack(modifier = Modifier.detailInputBlocked(blocked = signingSession != null)) {
        DetailCollapsedOcrDock(
            document = state.document,
            interactive = viewerState.isCollapsedDockInteractive,
            focusRequester = ocrActionFocusRequester,
            onClick = { viewerState.onEvent(DocumentViewerEvent.ShowOcr) }
        )
        DetailRail(
            state = state,
            holders = holders,
            signingUi = signingUi,
            callbacks = callbacks,
            actions = actions,
            isOcrPanelOpen = isOcrPanelOpen
        )
    }
}

/** The four document actions under the OCR dock. */
@Composable
private fun DetailRail(
    state: DocumentDetailContentState,
    holders: DocumentDetailContentHolders,
    signingUi: InPlaceSigningUi?,
    callbacks: DocumentDetailContentCallbacks,
    actions: DocumentDetailContentActions,
    isOcrPanelOpen: Boolean
) {
    val viewerState = holders.viewerState
    val signing = holders.signing
    val overlays = holders.overlays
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
                    signing.signingMode = true
                }
            },
            onReminder = { overlays.showReminderSheet = true },
            onMore = { overlays.showOverflowSheet = true },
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

private val DetailBottomRailHeight = BeamUi.bottomNavShellHeight
private val DetailCollapsedOcrBottomInset =
    DetailBottomRailHeight + DetailOcrDockToRailGap
