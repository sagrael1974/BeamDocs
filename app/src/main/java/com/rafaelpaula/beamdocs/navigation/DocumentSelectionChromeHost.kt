package com.rafaelpaula.beamdocs.navigation

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.rafaelpaula.beamdocs.documents.ui.contract.ChromeOwnerId
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentSelectionChrome

/**
 * App-shell state for document selection chrome.
 *
 * A stale route may dispose after another document destination has already
 * published its chrome. Cleanup is therefore accepted only from the active
 * [ChromeOwnerId].
 */
internal class DocumentSelectionChromeHost {
    var state by mutableStateOf(DocumentSelectionChromeHostState.Empty)
        private set

    val chrome: DocumentSelectionChrome?
        get() = state.chrome

    fun publish(ownerId: ChromeOwnerId, chrome: DocumentSelectionChrome?) {
        val updatedState = state.updated(ownerId, chrome)
        if (updatedState !== state) {
            state = updatedState
        }
    }
}

internal data class DocumentSelectionChromeHostState(
    val ownerId: ChromeOwnerId?,
    val chrome: DocumentSelectionChrome?
) {
    fun updated(
        ownerId: ChromeOwnerId,
        chrome: DocumentSelectionChrome?
    ): DocumentSelectionChromeHostState = when {
        chrome == null && this.ownerId != ownerId -> this
        chrome == null -> Empty
        this.ownerId == ownerId && this.chrome.hasSamePayload(chrome) -> this
        else -> DocumentSelectionChromeHostState(ownerId = ownerId, chrome = chrome)
    }

    companion object {
        val Empty = DocumentSelectionChromeHostState(ownerId = null, chrome = null)
    }
}

private fun DocumentSelectionChrome?.hasSamePayload(
    other: DocumentSelectionChrome
): Boolean = this != null &&
    selectedCount == other.selectedCount &&
    onClear === other.onClear &&
    onMove === other.onMove &&
    onShare === other.onShare &&
    onDelete === other.onDelete
