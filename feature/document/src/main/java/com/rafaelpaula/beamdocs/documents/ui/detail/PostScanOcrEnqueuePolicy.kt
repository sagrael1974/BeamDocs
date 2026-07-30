package com.rafaelpaula.beamdocs.documents.ui.detail

import com.rafaelpaula.beamdocs.documents.domain.model.OcrStatus

/**
 * Decides whether saving a PostScan review should (re)queue OCR work.
 *
 * Two things this guard protects, in order of importance:
 *
 * 1. **The only OCR trigger for scans and imports must keep firing.** A document
 *    reaching PostScan today has [OcrStatus.NONE] – nothing queued OCR before
 *    this point. Suppressing the enqueue for that state silently disables OCR
 *    for every scanned and imported document.
 * 2. **Work already in flight must not be restarted or have its results wiped.**
 *    `WorkManagerOcrScheduler` enqueues with `ExistingWorkPolicy.REPLACE`, so a
 *    second enqueue cancels a running extraction and starts it from zero. And
 *    `DocumentsRepository.updateOcrStatus` clears the nine analysis columns for
 *    any status other than [OcrStatus.DONE], so re-queuing a finished document
 *    would throw away its analysis.
 */
internal object PostScanOcrEnqueuePolicy {

    /**
     * @param ocrStatus current persisted status of the document being saved.
     * @param hasExtractedText whether the document already holds non-blank
     *   extracted text; only meaningful when [ocrStatus] is [OcrStatus.DONE].
     */
    fun shouldEnqueuePostScanOcr(
        ocrStatus: OcrStatus,
        hasExtractedText: Boolean
    ): Boolean = when (ocrStatus) {
        // Nothing has been scheduled yet. This is the normal state for a fresh
        // scan or import, and the enqueue here is what actually starts OCR.
        OcrStatus.NONE -> true

        // Work is already scheduled or running – leave it alone. Re-queuing
        // would REPLACE (i.e. restart) it and reset the status in the process.
        OcrStatus.PENDING, OcrStatus.PROCESSING -> false

        // Finished with usable text: there is analysis to protect, so do not
        // touch it. Finished with nothing usable: no harm in another attempt.
        OcrStatus.DONE -> !hasExtractedText

        // Terminal failures and "there was no text": retrying costs nothing
        // because these documents carry no analysis to lose.
        OcrStatus.NO_TEXT, OcrStatus.FAILED -> true
    }
}
