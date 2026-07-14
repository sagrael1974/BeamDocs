package com.rafaelpaula.beamdocs.navigation

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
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

    fun begin(
        origin: DocumentTransitionOrigin,
        thumbnailHandoff: DocumentThumbnailHandoff
    ) {
        this.origin = origin
        this.thumbnailHandoff = thumbnailHandoff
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

    fun beginReturnTransition() {
        chromeState = DocumentFlowChromeState.ExitingDetail
    }

    fun cancelReturnTransition() {
        if (chromeState == DocumentFlowChromeState.ExitingDetail) {
            chromeState = DocumentFlowChromeState.Detail
        }
    }

    fun originFor(documentId: Long): DocumentTransitionOrigin? =
        origin?.takeIf { it.documentId == documentId }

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
        viewModelScope.launch {
            delay(ReturnTransitionSettleMillis)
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
        chromeState = DocumentFlowChromeState.List
    }

    fun clearForAppLock() = clearAfterPop()

    private companion object {
        const val ReturnTransitionSettleMillis = 240L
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
