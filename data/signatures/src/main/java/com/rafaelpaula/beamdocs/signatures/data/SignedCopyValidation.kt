package com.rafaelpaula.beamdocs.signatures.data

import com.rafaelpaula.beamdocs.core.file.PdfProcessingPolicy
import com.rafaelpaula.beamdocs.documents.domain.model.PageLayout
import com.rafaelpaula.beamdocs.signatures.domain.model.PlacedStamp
import com.rafaelpaula.beamdocs.signatures.domain.model.SignedPdfOutcome

/**
 * Checks a readable source against the stamps and the page layout before anything is written: the
 * one rule for file size, page limits and stamps of every save, with or without a layout. Pure,
 * JVM-tested.
 */
internal object SignedCopyValidation {

    /**
     * [pageCount] reads the source's real page count and runs only once the file size passed.
     * [layout] is the page layout applied to the output, `null` for none (the source layout). Stamp
     * page indices are output pages. Without stamps only a layout makes a save meaningful; such a
     * save may reach [PdfProcessingPolicy.MAX_PDF_PAGES], any stamp keeps the signing page limit.
     */
    fun failureFor(
        fileBytes: Long,
        layout: PageLayout?,
        stamps: List<PlacedStamp>,
        pageCount: () -> Int
    ): SignedPdfOutcome? {
        if (!PdfProcessingPolicy.isWithinFileSizeLimit(fileBytes)) return SignedPdfOutcome.TooLarge
        val pages = pageCount()
        val withinPageLimit = if (layout != null && stamps.isEmpty()) {
            PdfProcessingPolicy.isWithinPageLimit(pages)
        } else {
            PdfProcessingPolicy.isWithinSigningPageLimit(pages)
        }
        return when {
            pages <= 0 -> SignedPdfOutcome.UnreadablePdf
            // The source does not match the record the layout was built for.
            layout != null && layout.pageCount != pages -> SignedPdfOutcome.UnreadablePdf
            !withinPageLimit -> SignedPdfOutcome.TooManyPages
            stamps.isEmpty() && layout == null -> SignedPdfOutcome.InvalidPlacement
            stamps.any { it.placement.pageIndex !in 0 until pages } -> SignedPdfOutcome.InvalidPlacement
            else -> null
        }
    }
}
