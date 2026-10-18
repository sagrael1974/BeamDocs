package com.rafaelpaula.beamdocs.documents.ui.detail.content

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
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
 * The in-place signing session, if signing is armed and installed.
 *
 * The source sheet exists to pick ink, so it opens only when the session has
 * none — gated on the load resolving, because on the loading frame `hasSignature`
 * is still false and deciding then flashes the sheet open and shut the moment the
 * saved default arrives. A document that cannot be signed gets no sheet: the
 * action bar explains why instead.
 */
@Composable
internal fun rememberInPlaceSigningSession(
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
            // Editing ends only with a save that succeeded; the document stays open.
            onRevisionSaved = { documentId ->
                signing.signingMode = false
                actions.onRevisionSaved(documentId)
            }
        )
    } else {
        null
    }
    LaunchedEffect(session?.isLoading, session?.hasSignature, session?.isUnavailable) {
        val loaded = session ?: return@LaunchedEffect
        signatureSourcesAfterLoad(loaded)?.let { signing.showSignatureSources = it }
    }
    // Keep the signing VM's page synced to the viewer's authoritative visible
    // page (drives which page gets edited/saved). Effect-based rather than via
    // the onVisiblePageChanged callback so it stays reliable on manual swipes.
    LaunchedEffect(session, state.previewPdfState.visiblePage) {
        session?.onPageChanged(state.previewPdfState.visiblePage)
    }
    return session
}

/**
 * The step in-place signing is in. Each step shows only its own controls, so the
 * screen behind the source sheet is the one that dismissing the sheet returns to.
 */
internal enum class DetailSigningPhase {
    /** Loading, or no signature yet: the source sheet is the only signing control. */
    ChoosingSource,

    /** A signature is on the page: save, cancel and change-signature apply. */
    Placing,

    /** The document cannot be signed: the action bar says why. */
    Unavailable
}

internal fun detailSigningPhase(session: InPlaceSigningSession): DetailSigningPhase = when {
    session.isLoading -> DetailSigningPhase.ChoosingSource
    session.isUnavailable -> DetailSigningPhase.Unavailable
    session.hasSignature -> DetailSigningPhase.Placing
    else -> DetailSigningPhase.ChoosingSource
}

/**
 * Whether the source sheet is open once [session] has loaded, or `null` while it is
 * still loading and nothing may be decided yet.
 */
internal fun signatureSourcesAfterLoad(session: InPlaceSigningSession): Boolean? =
    if (session.isLoading) null else detailSigningPhase(session) == DetailSigningPhase.ChoosingSource

/** Where the signature comes from. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun DetailSignatureSourceSheet(
    signingUi: InPlaceSigningUi,
    session: InPlaceSigningSession,
    signing: DocumentDetailSigningState
) {
    val signatureSourceSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    BeamBottomSheet(
        onDismissRequest = {
            // Two-close rule: no signature yet → leave signing entirely
            // (no dead-end); signature placed → just close the sheet.
            if (session.hasSignature) {
                signing.showSignatureSources = false
            } else {
                signing.signingMode = false
            }
        },
        sheetState = signatureSourceSheetState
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
