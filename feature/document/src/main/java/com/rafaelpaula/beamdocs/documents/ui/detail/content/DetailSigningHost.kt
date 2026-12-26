package com.rafaelpaula.beamdocs.documents.ui.detail.content

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import com.rafaelpaula.beamdocs.core.ui.components.BeamBottomSheet
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.documents.ui.detail.DocumentDetailSigningState
import com.rafaelpaula.beamdocs.signing.ui.InPlaceSigningSession
import com.rafaelpaula.beamdocs.signing.ui.InPlaceSigningUi

/**
 * The in-place editing session for [documentId], if editing is armed, signing is
 * installed and the document has loaded. The screen holds it, so the top row, the page
 * and the bottom slot all drive the same session.
 *
 * Entering opens no sheet: the editor starts on the document, and the signature is one
 * of its tools.
 */
@Composable
internal fun rememberInPlaceSigningSession(
    documentId: Long?,
    visiblePage: Int,
    signing: DocumentDetailSigningState,
    signingUi: InPlaceSigningUi?,
    snackbarHostState: SnackbarHostState,
    onRevisionSaved: (Long) -> Unit
): InPlaceSigningSession? {
    val session: InPlaceSigningSession? = if (documentId != null && signing.signingMode && signingUi != null) {
        signingUi.rememberSession(
            documentId = documentId,
            currentPageIndex = visiblePage,
            snackbarHostState = snackbarHostState,
            onExit = { signing.signingMode = false },
            // Editing ends only with a save that succeeded; the document stays open.
            onRevisionSaved = { savedId ->
                signing.signingMode = false
                onRevisionSaved(savedId)
            }
        )
    } else {
        null
    }
    // Keep the signing VM's page synced to the viewer's authoritative visible
    // page (drives which page gets edited/saved). Effect-based rather than via
    // the onVisiblePageChanged callback so it stays reliable on manual swipes.
    LaunchedEffect(session, visiblePage) {
        session?.onPageChanged(visiblePage)
    }
    return session
}

/** The step in-place editing is in. Each step shows only its own controls. */
internal enum class DetailSigningPhase {
    /** The session is resolving the document: the editor's chrome is there, inert. */
    Loading,

    /** The elements are on the page and the tools apply, with or without a signature. */
    Editing,

    /** The document cannot be edited: the context row says why. */
    Unavailable
}

internal fun detailSigningPhase(session: InPlaceSigningSession): DetailSigningPhase = when {
    session.isLoading -> DetailSigningPhase.Loading
    session.isUnavailable -> DetailSigningPhase.Unavailable
    else -> DetailSigningPhase.Editing
}

/**
 * Where the signature comes from. Opened by the Signature tool or the signature's
 * Change; dismissing it, or picking a source, returns to editing.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun DetailSignatureSourceSheet(
    signingUi: InPlaceSigningUi,
    session: InPlaceSigningSession,
    signing: DocumentDetailSigningState
) {
    val signatureSourceSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    BeamBottomSheet(
        onDismissRequest = { signing.showSignatureSources = false },
        sheetState = signatureSourceSheetState
    ) {
        signingUi.SourceSheetContent(
            session = session,
            onSourceChosen = { signing.showSignatureSources = false },
            modifier = Modifier
                .fillMaxWidth()
                // Large text can make the content taller than the window.
                .verticalScroll(rememberScrollState())
                .padding(horizontal = BeamUi.sheetHorizontalPadding, vertical = BeamUi.sheetContentSpacing)
                .navigationBarsPadding()
                .padding(bottom = BeamUi.space8)
        )
    }
}
