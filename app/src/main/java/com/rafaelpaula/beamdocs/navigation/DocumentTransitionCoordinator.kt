package com.rafaelpaula.beamdocs.navigation

import androidx.compose.ui.layout.ContentScale
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.NavBackStackEntry
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * In-memory handoff for a document transition. It deliberately has no saved
 * state: a recreated process must enter Detail using the normal PDF fallback.
 */
internal class DocumentTransitionCoordinator : ViewModel() {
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
    }

    fun originFor(documentId: Long): DocumentTransitionOrigin? =
        origin?.takeIf { it.documentId == documentId }

    fun releaseThumbnailHandoff(documentId: Long) {
        if (thumbnailHandoff?.documentId == documentId) {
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
            }
        }
    }

    private fun clearAfterPop() {
        origin = null
        thumbnailHandoff = null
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
    val contentScale: ContentScale
)

internal data class DocumentThumbnailHandoff(
    val documentId: Long,
    val cacheKey: String,
    val crop: DocumentThumbnailCrop
)

internal data class DocumentThumbnailCrop(
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float
) {
    companion object {
        val Full = DocumentThumbnailCrop(left = 0f, top = 0f, right = 1f, bottom = 1f)
    }
}
