package com.rafaelpaula.beamdocs.signatures.domain.model

/**
 * How many objects a signed copy may carry besides its signature (Fill and Sign Lite contract). The
 * only implementation of the rule: the save use case enforces it, and the signing surface asks it
 * whether Add is still allowed.
 */
object StampLimits {
    const val MAX_ADDED_PER_DOCUMENT = 20
    const val MAX_ADDED_PER_PAGE = 10

    fun isWithinLimits(stamps: List<PlacedStamp>): Boolean {
        val added = stamps.filter { it.content !is StampContent.Signature }
        if (added.size > MAX_ADDED_PER_DOCUMENT) return false
        return added.groupingBy { it.placement.pageIndex }.eachCount().values.all { it <= MAX_ADDED_PER_PAGE }
    }

    fun canAdd(stamps: List<PlacedStamp>, pageIndex: Int): Boolean {
        val added = stamps.filter { it.content !is StampContent.Signature }
        return added.size < MAX_ADDED_PER_DOCUMENT &&
            added.count { it.placement.pageIndex == pageIndex } < MAX_ADDED_PER_PAGE
    }
}
