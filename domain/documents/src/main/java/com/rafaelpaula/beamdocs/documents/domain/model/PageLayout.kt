package com.rafaelpaula.beamdocs.documents.domain.model

/**
 * The page layout of a document revision (page tools K1): the display order as a full permutation
 * of the immutable source's page indices, and an extra clockwise rotation per **source** page index
 * (0, 90, 180 or 270 degrees), added to the `/Rotate` that page has in the source. No page is
 * dropped or repeated.
 *
 * This is the one mapping between a displayed page index and a source page index (K2, K3): every
 * caller converts through [sourceIndexOf] and [displayIndexOf], never with its own arithmetic.
 */
class PageLayout private constructor(
    /** Display index -> source index. */
    val displayOrder: List<Int>,
    /** Source index -> extra rotation in degrees. */
    val extraRotations: List<Int>
) {
    private val displayIndexBySource: List<Int> =
        MutableList(displayOrder.size) { 0 }.also { inverse ->
            displayOrder.forEachIndexed { display, source -> inverse[source] = display }
        }

    val pageCount: Int get() = displayOrder.size

    /** Source order and no extra rotation: the layout of an unedited source. */
    val isSource: Boolean =
        displayOrder.withIndex().all { (display, source) -> display == source } && extraRotations.all { it == 0 }

    fun sourceIndexOf(displayIndex: Int): Int = displayOrder[displayIndex]

    fun displayIndexOf(sourceIndex: Int): Int = displayIndexBySource[sourceIndex]

    fun extraRotationOf(sourceIndex: Int): Int = extraRotations[sourceIndex]

    override fun equals(other: Any?): Boolean =
        other is PageLayout && other.displayOrder == displayOrder && other.extraRotations == extraRotations

    override fun hashCode(): Int = 31 * displayOrder.hashCode() + extraRotations.hashCode()

    override fun toString(): String = "PageLayout(pageCount=$pageCount, isSource=$isSource)"

    companion object {
        /** The extra rotations a page may have, in degrees clockwise. */
        val EXTRA_ROTATIONS: Set<Int> = setOf(0, 90, 180, 270)

        /** The source layout of a [pageCount]-page document. */
        fun identity(pageCount: Int): PageLayout {
            require(pageCount > 0) { "A layout needs at least one page." }
            return PageLayout(List(pageCount) { it }, List(pageCount) { 0 })
        }

        /**
         * A layout from [displayOrder] (display index -> source index) and [extraRotations]
         * (source index -> degrees), or `null` unless the order is a full permutation of
         * `0 until size`, both lists have the same non-zero size and every rotation is one of
         * [EXTRA_ROTATIONS].
         */
        fun of(displayOrder: List<Int>, extraRotations: List<Int>): PageLayout? {
            val size = displayOrder.size
            if (size == 0 || extraRotations.size != size) return null
            if (displayOrder.any { it !in 0 until size } || displayOrder.toSet().size != size) return null
            if (extraRotations.any { it !in EXTRA_ROTATIONS }) return null
            return PageLayout(displayOrder.toList(), extraRotations.toList())
        }
    }
}
