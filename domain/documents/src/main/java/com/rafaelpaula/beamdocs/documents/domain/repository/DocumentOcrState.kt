package com.rafaelpaula.beamdocs.documents.domain.repository

import com.rafaelpaula.beamdocs.documents.domain.ocr.OcrArtifactWrite
import com.rafaelpaula.beamdocs.documents.domain.ocr.OcrStatus
import com.rafaelpaula.beamdocs.documents.domain.naming.PrivacySafetyBand
import com.rafaelpaula.beamdocs.documents.domain.naming.SuggestedNameBasis

/** A document's OCR status, its result and the stored layout. */
interface DocumentOcrState {
    suspend fun getReadyOcrLayoutJson(id: Long): String?
    suspend fun updateOcrStatus(id: Long, text: String?, status: OcrStatus)

    /**
     * Marks [id] `PENDING` and calls [request], but only if [shouldRequest] says so for the OCR state
     * read under the document's OCR write lock, the lock every status and result write takes. A
     * running recognition's `PROCESSING` or a committed `DONE` therefore cannot land between the
     * read and the `PENDING` write. A read that fails, or finds no row, reaches [shouldRequest] as
     * `null`.
     *
     * Up to and including [shouldRequest] the caller's cancellation stops the call: nothing is
     * written and [request] is not called. Once [shouldRequest] returned `true`, the `PENDING`
     * write, [request] and the failure fallback finish under any cancellation: a failure of either
     * is reported through [onRequestFailed], then the row is marked `FAILED` (a failed `FAILED`
     * write is dropped; a throwing [onRequestFailed] still gets `FAILED` written before its
     * exception reaches the caller, SEC2o). The caller's cancellation reaches it after that.
     *
     * [request] and [onRequestFailed] run while the document's lock is held, and the lock is not
     * reentrant: neither may call back into this interface for the same document, or it waits
     * forever. [request] is meant to hand the work to a scheduler and return.
     */
    suspend fun requestOcrIf(
        id: Long,
        shouldRequest: (OcrRequestState?) -> Boolean,
        request: () -> Unit,
        onRequestFailed: (Throwable) -> Unit
    )
    suspend fun updateOcrSuccessWithArtifact(
        id: Long,
        text: String,
        category: String?,
        suggestedName: String?,
        analysisType: String?,
        analysisIssuer: String?,
        analysisDate: String?,
        analysisConfidence: Float?,
        analysisSignalFingerprint: String? = null,
        namingFinalPrivacyBand: PrivacySafetyBand? = null,
        namingSuppressedFieldCount: Int = 0,
        suggestedNameBasis: SuggestedNameBasis? = null,
        artifact: OcrArtifactWrite
    )
}

/** The OCR state a conditional request decides on ([DocumentOcrState.requestOcrIf]). */
data class OcrRequestState(val status: OcrStatus, val hasExtractedText: Boolean)
