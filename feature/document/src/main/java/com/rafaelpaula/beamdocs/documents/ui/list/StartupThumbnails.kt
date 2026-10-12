package com.rafaelpaula.beamdocs.documents.ui.list

import androidx.compose.foundation.lazy.LazyListItemInfo
import androidx.compose.runtime.Stable
import androidx.compose.runtime.mutableStateMapOf

/**
 * Which document cards show their final thumbnail, for the start-up splash (COLD_START_REVEAL_PLAN
 * section 4.2). A card is settled when it has no thumbnail - its placeholder is final - or the image
 * for its readable copy loaded or failed; a failed load shows its placeholder for good. A card still
 * waiting for that copy is open. Snapshot state: a reader recomposes when a thumbnail settles.
 *
 * Cards report themselves while they are composed and until the splash lifts ([isActive], read
 * from effects, so it observes nothing); only the cards on the first screen count.
 */
@Stable
internal class StartupThumbnails(private val isActive: () -> Boolean) {
    private val cards = mutableStateMapOf<Long, CardThumbnail>()
    private val settledImages = mutableStateMapOf<String, Unit>()

    fun card(documentId: Long, thumbnailRef: String?, thumbnailUri: String?) {
        if (!isActive()) return
        val next = CardThumbnail(hasThumbnail = thumbnailRef != null || thumbnailUri != null, thumbnailUri = thumbnailUri)
        if (cards[documentId] != next) cards[documentId] = next
    }

    fun imageSettled(thumbnailUri: String) {
        if (!isActive()) return
        if (thumbnailUri !in settledImages) settledImages[thumbnailUri] = Unit
    }

    /** Whether each of [documentIds] has reported and shows its final thumbnail. */
    fun allSettled(documentIds: Collection<Long>): Boolean = documentIds.all { documentId ->
        val card = cards[documentId] ?: return@all false
        !card.hasThumbnail || (card.thumbnailUri != null && card.thumbnailUri in settledImages)
    }

    private data class CardThumbnail(val hasThumbnail: Boolean, val thumbnailUri: String?)
}

/** The documents among the laid-out items of a list: the first screen, once it is laid out. */
internal fun List<LazyListItemInfo>.visibleDocumentIds(): List<Long> =
    mapNotNull { item -> DocumentListItem.documentIdOf(item.key) }

/** A list surface whose cards report their thumbnails to [startup]. */
internal fun DocumentsScreenBinding.withStartupThumbnails(startup: StartupThumbnails): DocumentsScreenBinding =
    copy(callbacks = callbacks.copy(thumbnails = callbacks.thumbnails.copy(startup = startup)))
