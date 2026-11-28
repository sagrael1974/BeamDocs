package com.rafaelpaula.beamdocs.documents.domain.repository

import com.rafaelpaula.beamdocs.documents.domain.model.PageLayout

/**
 * The page layout of the one committed revision a screen shows (page tools R3c): Detail maps the
 * OCR coverage notice's source page indices to displayed page numbers with it. The caller names
 * the revision and page count it shows, so a newer or different revision never lends its order.
 */
interface CommittedPageLayoutQuery {
    suspend fun read(documentId: Long, expectedRevision: Long, pageCount: Int): CommittedPageLayout
}

/** What the displayed page order of a committed revision is known to be. */
sealed interface CommittedPageLayout {
    /** Nothing committed beyond the source, or a committed source-order layout. */
    data object Source : CommittedPageLayout

    /** A reordered or rotated revision; map through [PageLayout.displayIndexOf] only (K3). */
    class Applied(val layout: PageLayout) : CommittedPageLayout {
        override fun equals(other: Any?): Boolean = other is Applied && other.layout == layout
        override fun hashCode(): Int = layout.hashCode()
        override fun toString(): String = "Applied($layout)"
    }

    /** The order cannot be trusted: missing, unreadable, undecodable or another revision. */
    data object Unknown : CommittedPageLayout
}
