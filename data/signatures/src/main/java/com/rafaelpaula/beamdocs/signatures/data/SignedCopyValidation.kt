package com.rafaelpaula.beamdocs.signatures.data

import com.rafaelpaula.beamdocs.core.file.PdfProcessingPolicy
import com.rafaelpaula.beamdocs.signatures.domain.model.PlacedStamp
import com.rafaelpaula.beamdocs.signatures.domain.model.SignedPdfOutcome

/** Checks a readable source against the stamps before anything is written. Pure, JVM-tested. */
internal object SignedCopyValidation {
    fun failureFor(pageCount: Int, stamps: List<PlacedStamp>): SignedPdfOutcome? = when {
        pageCount <= 0 -> SignedPdfOutcome.UnreadablePdf
        !PdfProcessingPolicy.isWithinSigningPageLimit(pageCount) -> SignedPdfOutcome.TooManyPages
        stamps.isEmpty() -> SignedPdfOutcome.InvalidPlacement
        stamps.any { it.placement.pageIndex !in 0 until pageCount } -> SignedPdfOutcome.InvalidPlacement
        else -> null
    }
}
