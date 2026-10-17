package com.rafaelpaula.beamdocs.signatures.ui

import androidx.lifecycle.SavedStateHandle
import com.rafaelpaula.beamdocs.signatures.domain.model.SignaturePlacement

/**
 * The part of the signing session that survives process death: the page shown, the signature's
 * placement per page and whether the user moved it. The one-off signature itself is deliberately
 * not kept, so neither is anything that depends on it.
 *
 * [SigningElementsReducer] stays pure; this is the only place that reads or writes these keys.
 */
internal class SigningPlacementStore(private val savedStateHandle: SavedStateHandle) {

    data class Restored(
        val pageIndex: Int,
        val placementByPage: Map<Int, SignaturePlacement>,
        val userMovedSignature: Boolean
    )

    /**
     * Prefers the page and placements that survived process death; otherwise seeds from the freshly
     * computed default. An [entryPageIndex] from the host wins over a restored page. The result is
     * written back, so the handle and the state start equal.
     */
    fun restore(
        pageCount: Int,
        entryPageIndex: Int?,
        defaultPageIndex: Int,
        defaultPlacement: SignaturePlacement
    ): Restored {
        val lastIndex = (pageCount - 1).coerceAtLeast(0)
        val restoredPage = entryPageIndex?.coerceIn(0, lastIndex)
            ?: savedStateHandle.get<Int>(KEY_PAGE_INDEX)?.coerceIn(0, lastIndex)
        val restored = Restored(
            pageIndex = restoredPage ?: defaultPageIndex,
            placementByPage = savedStateHandle.get<HashMap<Int, SignaturePlacement>>(KEY_PLACEMENTS)
                ?: mapOf(defaultPageIndex to defaultPlacement),
            userMovedSignature = savedStateHandle.get<Boolean>(KEY_USER_MOVED) ?: false
        )
        write(restored.pageIndex, restored.placementByPage, restored.userMovedSignature)
        return restored
    }

    fun save(state: SignDocumentUiState) {
        write(state.currentPageIndex, state.placementByPage, state.userMovedSignature)
    }

    private fun write(pageIndex: Int, placementByPage: Map<Int, SignaturePlacement>, userMoved: Boolean) {
        savedStateHandle[KEY_PAGE_INDEX] = pageIndex
        savedStateHandle[KEY_PLACEMENTS] = HashMap(placementByPage)
        savedStateHandle[KEY_USER_MOVED] = userMoved
    }

    private companion object {
        const val KEY_PAGE_INDEX = "sign_current_page_index"
        const val KEY_PLACEMENTS = "sign_placement_by_page"
        const val KEY_USER_MOVED = "sign_user_moved"
    }
}
