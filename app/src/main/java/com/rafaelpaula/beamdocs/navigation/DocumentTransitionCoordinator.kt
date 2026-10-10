package com.rafaelpaula.beamdocs.navigation

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentThumbnailHandoff

/**
 * In-memory handoff for a document transition. It deliberately has no saved
 * state: a recreated process must enter Detail using the normal PDF fallback.
 */
internal class DocumentTransitionCoordinator : ViewModel() {
    var chromeState: DocumentFlowChromeState by mutableStateOf(DocumentFlowChromeState.List)
        private set

    var origin: DocumentTransitionOrigin? by mutableStateOf(null)
        private set

    var thumbnailHandoff: DocumentThumbnailHandoff? by mutableStateOf(null)
        private set

    /** The document [thumbnailHandoff] pictures; an entry without a list origin has one too. */
    private var handoffDocumentId: Long? by mutableStateOf(null)

    private var pendingReminderSheetDocumentId: Long? by mutableStateOf(null)

    private var pendingSigningDocumentId: Long? by mutableStateOf(null)

    private var pendingSignedCopyToastDocumentId: Long? by mutableStateOf(null)

    /** Detail back-stack entries whose content is still composed, including one animating out. */
    private var composedDetailEntryIds: Set<String> by mutableStateOf(emptySet())

    /**
     * True while any Detail content is on screen. A popped Detail keeps its
     * content composed until its exit animation finishes, although the current
     * route is already the list underneath it.
     */
    val detailOnScreen: Boolean
        get() = composedDetailEntryIds.isNotEmpty()

    fun begin(
        origin: DocumentTransitionOrigin,
        thumbnailHandoff: DocumentThumbnailHandoff
    ) {
        this.origin = origin
        this.thumbnailHandoff = thumbnailHandoff
        handoffDocumentId = origin.documentId
        pendingReminderSheetDocumentId = null
        pendingSigningDocumentId = null
        chromeState = DocumentFlowChromeState.EnteringDetail
    }

    /**
     * A Detail entry without a list origin - the due-date list, or a card menu opening the
     * reminder sheet or signing. It keeps the origin it has, but the card's thumbnail still
     * stands in for the page until the render covers it, as on a row tap.
     */
    fun beginDetailEntry(documentId: Long, thumbnailHandoff: DocumentThumbnailHandoff?) {
        this.thumbnailHandoff = thumbnailHandoff
        handoffDocumentId = documentId
        beginDetailEntry()
    }

    /** Applies the same contract to Detail entries without a thumbnail origin. */
    fun beginDetailEntry() {
        if (chromeState == DocumentFlowChromeState.List) {
            chromeState = DocumentFlowChromeState.EnteringDetail
        }
    }

    fun completeDetailEntry() {
        if (chromeState == DocumentFlowChromeState.EnteringDetail) {
            chromeState = DocumentFlowChromeState.Detail
        }
    }

    /**
     * The in-app Back button leaves Detail. The system gesture pops through the
     * navigation host without calling this, so nothing may depend on it; the
     * cleanup belongs to [onDetailContentDisposed].
     */
    fun beginReturnTransition() {
        chromeState = DocumentFlowChromeState.ExitingDetail
    }

    fun onDetailContentComposed(entryId: String) {
        composedDetailEntryIds = composedDetailEntryIds + entryId
    }

    /**
     * Detail content left composition. That is the end of the navigation, not
     * its start: a popped entry is disposed only after its exit animation, and a
     * cancelled Back gesture never disposes it.
     *
     * [entryPopped] is false when the entry is still on the back stack under
     * another screen, and [detailStillCurrent] is true when a new Detail took
     * its place (a quick reopen, or the signed copy replacing the original).
     * Neither may clear the transition state the current Detail still reads.
     */
    fun onDetailContentDisposed(
        entryId: String,
        entryPopped: Boolean,
        detailStillCurrent: Boolean
    ) {
        composedDetailEntryIds = composedDetailEntryIds - entryId
        if (entryPopped && !detailStillCurrent) {
            clearAfterPop()
        }
    }

    fun originFor(documentId: Long): DocumentTransitionOrigin? =
        origin?.takeIf { it.documentId == documentId }

    fun thumbnailHandoffFor(documentId: Long): DocumentThumbnailHandoff? =
        thumbnailHandoff?.takeIf { handoffDocumentId == documentId }

    fun requestReminderSheet(documentId: Long) {
        pendingReminderSheetDocumentId = documentId
    }

    fun shouldOpenReminderSheet(documentId: Long): Boolean =
        pendingReminderSheetDocumentId == documentId

    fun consumeReminderSheetRequest(documentId: Long) {
        if (pendingReminderSheetDocumentId == documentId) {
            pendingReminderSheetDocumentId = null
        }
    }

    fun clearReminderSheetRequest() {
        pendingReminderSheetDocumentId = null
    }

    /**
     * "Sign" in a document card menu opens Detail, which owns the only signing
     * surface, with signing armed on arrival. It rides across the navigation the
     * same one-shot way the reminder sheet request does.
     */
    fun requestSigning(documentId: Long) {
        pendingSigningDocumentId = documentId
    }

    fun shouldStartSigning(documentId: Long): Boolean =
        pendingSigningDocumentId == documentId

    fun consumeSigningRequest(documentId: Long) {
        if (pendingSigningDocumentId == documentId) {
            pendingSigningDocumentId = null
        }
    }

    fun clearSigningRequest() {
        pendingSigningDocumentId = null
    }

    /**
     * A signed copy was just saved. The confirmation snackbar belongs on the destination
     * the user lands on (the signed copy in detail) — not on the signing surface that
     * is being torn down — so it rides across the navigation as a one-shot, the same
     * way the reminder-sheet request does.
     */
    fun requestSignedCopyToast(documentId: Long) {
        pendingSignedCopyToastDocumentId = documentId
    }

    /** Snapshot-backed so the app shell can observe it and fire the toast on arrival. */
    val signedCopyToastPending: Long?
        get() = pendingSignedCopyToastDocumentId

    /**
     * Returns the signed-copy id awaiting a confirmation toast and clears it, so the
     * toast fires exactly once on the destination. `null` when nothing is pending.
     */
    fun consumeSignedCopyToast(): Long? {
        val pending = pendingSignedCopyToastDocumentId
        pendingSignedCopyToastDocumentId = null
        return pending
    }

    fun clearSignedCopyToast() {
        pendingSignedCopyToastDocumentId = null
    }

    fun releaseThumbnailHandoff(documentId: Long) {
        if (thumbnailHandoff != null && handoffDocumentId == documentId) {
            thumbnailHandoff = null
        }
    }

    private fun clearAfterPop() {
        origin = null
        thumbnailHandoff = null
        handoffDocumentId = null
        pendingReminderSheetDocumentId = null
        pendingSigningDocumentId = null
        chromeState = DocumentFlowChromeState.List
    }

    fun clearForAppLock() = clearAfterPop()
}

internal data class DocumentTransitionOrigin(
    val documentId: Long,
    val topLevelDestinationKey: TopLevelDestinationKey
)

/** Single owner contract for the list shell and Detail chrome. */
internal enum class DocumentFlowChromeState {
    List,
    EnteringDetail,
    Detail,
    ExitingDetail
}
