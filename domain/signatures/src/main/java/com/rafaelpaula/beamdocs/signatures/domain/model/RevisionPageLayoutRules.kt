package com.rafaelpaula.beamdocs.signatures.domain.model

import com.rafaelpaula.beamdocs.documents.domain.model.PageLayout

/**
 * The page tools rules a revision save obeys (`PAGE_TOOLS_PLAN.md` K1, K2, P3-a), as pure
 * functions. The revision repository is their one caller for saving; the editor converts element
 * pages through [onDisplayPage] and [onSourcePage] once it shows a layout (R3).
 */
object RevisionPageLayoutRules {

    /**
     * K1: a save restores the source as current (reset) only when it keeps no element **and** the
     * layout is the source layout. A reorder or a rotation without elements is a real revision.
     */
    fun isReset(elements: List<RevisionElement>, layout: PageLayout): Boolean =
        elements.isEmpty() && layout.isSource

    /**
     * P3-a: a source page that carries an element keeps the extra rotation of the [committed]
     * layout; moving that page is allowed, since its elements travel with it (K2). Pages without an
     * element may rotate freely. [elementSourcePages] are the elements' `pageIndex` values, which
     * are source indices.
     */
    fun keepsRotationOfPagesWithElements(
        committed: PageLayout,
        proposed: PageLayout,
        elementSourcePages: Collection<Int>
    ): Boolean = committed.pageCount == proposed.pageCount &&
        elementSourcePages.all { page ->
            page in 0 until committed.pageCount && committed.extraRotationOf(page) == proposed.extraRotationOf(page)
        }
}

/** K2: the same placement on the page [layout] displays for this placement's source page. */
fun SignaturePlacement.onDisplayPage(layout: PageLayout): SignaturePlacement =
    copy(pageIndex = layout.displayIndexOf(pageIndex))

/** K2: the same placement on the source page that [layout] shows at this placement's display page. */
fun SignaturePlacement.onSourcePage(layout: PageLayout): SignaturePlacement =
    copy(pageIndex = layout.sourceIndexOf(pageIndex))
