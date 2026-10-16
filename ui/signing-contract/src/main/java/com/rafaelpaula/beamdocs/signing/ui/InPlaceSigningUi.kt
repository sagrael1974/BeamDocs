package com.rafaelpaula.beamdocs.signing.ui

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ComposableTarget
import androidx.compose.runtime.Stable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier

/**
 * The in-place signing surface as seen by a *host* screen (today: document detail).
 *
 * Signing lives in `:feature:signatures`, the host in `:feature:document`, and one
 * feature must not depend on another. So the host only knows this contract; the
 * composition root binds the real implementation through [LocalInPlaceSigningUi].
 *
 * The host owns the shared PDF viewer and draws it itself — this contract just hands
 * back the pieces that get injected into it: the per-page overlay, the source sheet
 * body and the bottom action bar, all driven by one [InPlaceSigningSession].
 *
 * Every composable here is pinned to the UI applier: the Compose applier inference
 * cannot resolve an open composable across module boundaries and crashes on the
 * caller's side without the explicit target.
 *
 * No parameter here may carry a default value. The Compose compiler gives the
 * *override* an extra `$default` mask parameter while the abstract method keeps
 * none, so the override silently stops overriding and the generated
 * `ComposeDefaultImpls` bridge throws `AbstractMethodError` at runtime. Callers
 * pass every argument explicitly instead.
 */
interface InPlaceSigningUi {

    /**
     * Starts (and keeps alive) a signing session for [documentId]. Call this only
     * while signing is active; the session owns the signing ViewModel, its event
     * collection, the scan/image pickers and the draw + signed-copy dialogs.
     *
     * [currentPageIndex] seeds the entry page once — ongoing page changes go through
     * [InPlaceSigningSession.onPageChanged].
     *
     * [onSignedCopySaved] is the terminal success path: the [SignedCopy] now exists.
     * The host decides where to go (home vs. swap the viewer to the
     * copy) and how to confirm it — the signing feature stays ignorant of the entry
     * intent. [onExit] is the cancel/back-out path (no copy was produced).
     */
    @Composable
    @ComposableTarget("androidx.compose.ui.UiComposable")
    fun rememberSession(
        documentId: Long,
        currentPageIndex: Int?,
        snackbarHostState: SnackbarHostState,
        onExit: () -> Unit,
        onSignedCopySaved: (SignedCopy) -> Unit,
        onNavigateToCapacityPaywall: () -> Unit,
    ): InPlaceSigningSession

    /**
     * The draggable/resizable signature for [pageIndex], meant for the viewer's page
     * overlay slot. Renders nothing while the session has no ink. The host decides
     * *which* page gets the overlay (the visible one).
     *
     * [onChangeSignature] is the signature's own Change control: the host owns the
     * source sheet, so it decides how to reopen it.
     */
    @Composable
    @ComposableTarget("androidx.compose.ui.UiComposable")
    fun PageOverlay(
        session: InPlaceSigningSession,
        pageIndex: Int,
        onChangeSignature: () -> Unit,
    )

    /** Source picker (draw / saved / gallery / photo) for the host's source sheet. */
    @Composable
    @ComposableTarget("androidx.compose.ui.UiComposable")
    fun SourceSheetContent(
        session: InPlaceSigningSession,
        modifier: Modifier,
    )

    /**
     * Docked Save/Cancel bar for the placement phase, for the host's bottom slot. For
     * an unavailable session it shows the reason and a way back out of signing.
     */
    @Composable
    @ComposableTarget("androidx.compose.ui.UiComposable")
    fun ActionBar(
        session: InPlaceSigningSession,
        modifier: Modifier,
    )
}

/**
 * A signed copy that now exists. [thumbnailUri] is its first-page thumbnail, already
 * readable because the save resolved it, or null; the host shows it while the
 * copy's first page renders, as every other way into a document does.
 */
data class SignedCopy(
    val documentId: Long,
    val thumbnailUri: String?
)

/**
 * Opaque handle to a running signing session. The host reads only what it needs to
 * drive its own chrome; everything else stays inside the signing feature.
 */
@Stable
interface InPlaceSigningSession {
    /** The session is still resolving the document and the saved default signature. */
    val isLoading: Boolean

    /** Ink is selected and placed — drives the overlay and the "two-close rule". */
    val hasSignature: Boolean

    /**
     * The document cannot be signed (over the page or size limit, or unreadable).
     * The action bar then explains why instead of offering Save, so the host must
     * not open the source sheet or offer to change the signature.
     */
    val isUnavailable: Boolean

    /** Reports the viewer's authoritative visible page; decides what gets signed. */
    fun onPageChanged(pageIndex: Int)
}

/**
 * Bound once in the composition root. `null` means signing is not installed in this
 * build — hosts must degrade instead of crashing.
 */
val LocalInPlaceSigningUi = staticCompositionLocalOf<InPlaceSigningUi?> { null }
