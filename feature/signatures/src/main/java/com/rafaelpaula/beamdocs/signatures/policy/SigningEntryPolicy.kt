package com.rafaelpaula.beamdocs.signatures.policy

import com.rafaelpaula.beamdocs.core.file.PdfProcessingPolicy
import com.rafaelpaula.beamdocs.signatures.domain.model.SigningUnavailableReason

/**
 * Decides, from document metadata alone, whether a document may enter the
 * signing preview. Runs before any rendering so an over-limit document is
 * rejected immediately instead of after a full rasterization pass.
 *
 * Uses the same signing thresholds as the save path ([PdfProcessingPolicy]),
 * closing the gap where the preview accepted up to 150 pages but the save
 * rejected anything over 30.
 */
object SigningEntryPolicy {
    val signingPageLimit: Int get() = PdfProcessingPolicy.MAX_SIGNING_PAGES

    /**
     * @return the reason the document cannot be signed, or `null` when its
     * page count and file size are within the signing limits. A too-large file
     * takes precedence over page count because it blocks the same way but is
     * harder to remedy.
     */
    fun evaluate(pageCount: Int, fileSizeBytes: Long?): SigningUnavailableReason? {
        if (fileSizeBytes != null && !PdfProcessingPolicy.isWithinFileSizeLimit(fileSizeBytes)) {
            return SigningUnavailableReason.TooLarge
        }
        if (pageCount > PdfProcessingPolicy.MAX_SIGNING_PAGES) {
            return SigningUnavailableReason.TooManyPages(
                actual = pageCount,
                limit = PdfProcessingPolicy.MAX_SIGNING_PAGES
            )
        }
        return null
    }
}
