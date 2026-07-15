package com.rafaelpaula.beamdocs.navigation

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.Lifecycle
import androidx.navigation.NavBackStackEntry
import com.rafaelpaula.beamdocs.documents.ui.viewer.DocumentSharedElement
import com.rafaelpaula.beamdocs.documents.ui.viewer.DocumentSharedKey
import com.rafaelpaula.beamdocs.documents.ui.viewer.DocumentThumbnailHandoff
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

    private var placedSourceThumbnailKeys: Set<DocumentSharedKey> by mutableStateOf(emptySet())

    fun begin(
        origin: DocumentTransitionOrigin,
        thumbnailHandoff: DocumentThumbnailHandoff
    ) {
        this.origin = origin
        this.thumbnailHandoff = thumbnailHandoff
        reverseTransitionUsesSharedThumbnail = false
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
     * Chooses the reverse transition before navigation pops the Detail entry.
     * A shared element is safe only while the exact originating thumbnail is
     * still measured in the source destination; every other case falls back to
     * a local Detail fade.
     */
    fun beginReturnTransition(documentId: Long): Boolean {
        reverseTransitionUsesSharedThumbnail = canRunReverseSharedTransition(documentId)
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
            chromeState == DocumentFlowChromeState.EnteringDetail ||
                chromeState == DocumentFlowChromeState.Detail ||
                (chromeState == DocumentFlowChromeState.ExitingDetail && reverseTransitionUsesSharedThumbnail)
        }

    fun thumbnailHandoffFor(documentId: Long): DocumentThumbnailHandoff? =
        thumbnailHandoff?.takeIf { originFor(documentId) != null }

    fun releaseThumbnailHandoff(documentId: Long) {
        if (thumbnailHandoff != null && originFor(documentId) != null) {
            thumbnailHandoff = null
        }
    }

    /**
     * Keeps the source identity alive long enough for the revealed destination
     * to participate in the reverse shared transition after popBackStack().
     */
    fun completeReturnTransition(documentId: Long) {
        val settleMillis = if (reverseTransitionUsesSharedThumbnail) {
            ReverseSharedTransitionSettleMillis
        } else {
            ReverseFallbackFadeSettleMillis
        }
        viewModelScope.launch {
            delay(settleMillis)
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
        chromeState = DocumentFlowChromeState.List
    }

    fun clearForAppLock() = clearAfterPop()

    private companion object {
        const val ReverseSharedTransitionSettleMillis = 300L
        const val ReverseFallbackFadeSettleMillis = 160L
    }

    private fun canRunReverseSharedTransition(documentId: Long): Boolean {
        val currentOrigin = originFor(documentId) ?: return false
        return currentOrigin.sourceBackStackEntry.lifecycle.currentState != Lifecycle.State.DESTROYED &&
            currentOrigin.sharedThumbnailKey in placedSourceThumbnailKeys
    }
}

internal data class DocumentTransitionOrigin(
    val documentId: Long,
    val sourceBackStackEntry: NavBackStackEntry,
    val sourceItemKey: String,
    val contentScale: androidx.compose.ui.layout.ContentScale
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
