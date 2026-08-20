package com.rafaelpaula.beamdocs.ocr.data

import com.rafaelpaula.beamdocs.core.file.ArtifactReadResult
import com.rafaelpaula.beamdocs.documents.domain.ocr.PreSaveHeaderRecognitionResult
import com.rafaelpaula.beamdocs.documents.domain.ocr.PreSaveHeaderRecognitionStatus
import kotlinx.coroutines.CancellationException

/**
 * The boundary between an artifact read and a pre-save header result.
 *
 * `DocumentArtifactStore` reports absence and unreadability as values but lets an I/O failure inside
 * the read throw, so the recogniser needs one place that turns all three into a status. The mapping
 * preserves what the path-based recogniser did:
 *
 * - [ArtifactReadResult.Missing] and [ArtifactReadResult.Failed] → [PreSaveHeaderRecognitionStatus.NO_SIGNAL],
 *   the "no readable PDF" answer the old `withReadablePdfSuspending(…) ?: NO_SIGNAL` gave.
 *   `UNREADABLE` is the only failure this path can actually observe today; the branch covers the
 *   whole type so a future reason cannot silently become a crash.
 * - a thrown non-cancellation error → [PreSaveHeaderRecognitionStatus.FAILED].
 * - [CancellationException] is rethrown, never swallowed into a terminal status.
 *
 * Kept free of ML Kit and of Android so every row above is testable.
 */
internal object PreSaveHeaderReadOutcome {

    /** Runs [read] and maps its outcome, including a throw, to a recognition result. */
    suspend fun of(
        read: suspend () -> ArtifactReadResult<PreSaveHeaderRecognitionResult>
    ): PreSaveHeaderRecognitionResult =
        try {
            of(read())
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (_: Exception) {
            PreSaveHeaderRecognitionResult(status = PreSaveHeaderRecognitionStatus.FAILED)
        }

    fun of(read: ArtifactReadResult<PreSaveHeaderRecognitionResult>): PreSaveHeaderRecognitionResult =
        when (read) {
            is ArtifactReadResult.Success -> read.value
            ArtifactReadResult.Missing,
            is ArtifactReadResult.Failed ->
                PreSaveHeaderRecognitionResult(status = PreSaveHeaderRecognitionStatus.NO_SIGNAL)
        }
}
