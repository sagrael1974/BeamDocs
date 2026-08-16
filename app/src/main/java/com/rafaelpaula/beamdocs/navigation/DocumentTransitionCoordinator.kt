package com.rafaelpaula.beamdocs.navigation

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.NavBackStackEntry
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentSharedElement
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentSharedKey
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentThumbnailHandoff
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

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

    var reverseTransitionUsesSharedThumbnail: Boolean by mutableStateOf(false)
        private set

    private var pendingReminderSheetDocumentId: Long? by mutableStateOf(null)

    private var pendingSigningDocumentId: Long? by mutableStateOf(null)

    private var pendingSignedCopyToastDocumentId: Long? by mutableStateOf(null)

    private var placedSourceThumbnailKeys: Set<DocumentSharedKey> by mutableStateOf(emptySet())

    fun begin(
        origin: DocumentTransitionOrigin,
        thumbnailHandoff: DocumentThumbnailHandoff
    ) {
        this.origin = origin
        this.thumbnailHandoff = thumbnailHandoff
        reverseTransitionUsesSharedThumbnail = false
        pendingReminderSheetDocumentId = null
        pendingSigningDocumentId = null
        chromeState = DocumentFlowChromeState.EnteringDetail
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
     * The return trip always uses a local Detail fade: growing or shrinking
     * the thumbnail in place reads as a loading glitch rather than motion, so
     * neither direction of the Detail transition uses the shared element.
     */
    fun beginReturnTransition(documentId: Long): Boolean {
        reverseTransitionUsesSharedThumbnail = false
        chromeState = DocumentFlowChromeState.ExitingDetail
        return reverseTransitionUsesSharedThumbnail
    }

    fun cancelReturnTransition() {
        if (chromeState == DocumentFlowChromeState.ExitingDetail) {
            reverseTransitionUsesSharedThumbnail = false
            chromeState = DocumentFlowChromeState.Detail
        }
    }

    fun onSourceThumbnailBoundsChanged(key: DocumentSharedKey, hasValidBounds: Boolean) {
        placedSourceThumbnailKeys = if (hasValidBounds) {
            placedSourceThumbnailKeys + key
        } else {
            placedSourceThumbnailKeys - key
        }
    }

    fun originFor(documentId: Long): DocumentTransitionOrigin? =
        origin?.takeIf { it.documentId == documentId }

    fun activeSharedThumbnailKeyFor(documentId: Long): DocumentSharedKey? =
        originFor(documentId)?.sharedThumbnailKey?.takeIf {
            chromeState == DocumentFlowChromeState.ExitingDetail && reverseTransitionUsesSharedThumbnail
        }

    fun thumbnailHandoffFor(documentId: Long): DocumentThumbnailHandoff? =
        thumbnailHandoff?.takeIf { originFor(documentId) != null }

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
     * Post-scan "Sign now" saves the document and then hands off to Detail, which
     * owns the only signing surface. This carries the "arm signing on arrival"
     * intent across that navigation, the same one-shot way the reminder sheet does.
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
     * the user lands on (documents list after post-scan, the signed copy in detail) — not
     * on the signing surface that is being torn down — so it rides across the navigation
     * as a one-shot, the same way [requestSigning] carries the "arm signing" intent.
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
        if (thumbnailHandoff != null && originFor(documentId) != null) {
            thumbnailHandoff = null
        }
    }

    /**
     * Keeps the source identity alive long enough for the revealed destination
     * to settle after popBackStack() completes its local Detail fade.
     */
    fun completeReturnTransition(documentId: Long) {
        viewModelScope.launch {
            delay(ReverseFallbackFadeSettleMillis)
            if (origin?.documentId == documentId) {
                clearAfterPop()
            } else {
                chromeState = DocumentFlowChromeState.List
            }
        }
    }

    private fun clearAfterPop() {
        origin = null
        thumbnailHandoff = null
        reverseTransitionUsesSharedThumbnail = false
        pendingReminderSheetDocumentId = null
        chromeState = DocumentFlowChromeState.List
    }

    fun clearForAppLock() = clearAfterPop()

    private companion object {
        const val ReverseFallbackFadeSettleMillis = 160L
    }
}

internal data class DocumentTransitionOrigin(
    val documentId: Long,
    val sourceBackStackEntry: NavBackStackEntry,
    val sourceItemKey: String,
    val contentScale: androidx.compose.ui.layout.ContentScale,
    val topLevelDestinationKey: TopLevelDestinationKey
) {
    val sharedThumbnailKey: DocumentSharedKey
        get() = DocumentSharedKey(
            documentId = documentId,
            sourceEntryId = sourceBackStackEntry.id,
            sourceItemKey = sourceItemKey,
            element = DocumentSharedElement.Thumbnail
        )
}

/** Single owner contract for the list shell and Detail chrome. */
internal enum class DocumentFlowChromeState {
    List,
    EnteringDetail,
    Detail,
    ExitingDetail
}
