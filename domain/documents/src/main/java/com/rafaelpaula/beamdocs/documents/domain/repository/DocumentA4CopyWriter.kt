package com.rafaelpaula.beamdocs.documents.domain.repository

import com.rafaelpaula.beamdocs.documents.domain.model.DocumentItem

/**
 * Produces the A4 copy of a document and commits the row that owns it.
 *
 * The whole choreography — reading the source, normalising, validating, thumbnailing, securing and
 * committing, plus the cleanup of every branch that does not commit — belongs to the data layer.
 * No path enters or leaves this contract: the caller passes the resolved [DocumentItem] it already
 * holds and receives an [A4CopyOutcome], so the feature never names a file.
 */
interface DocumentA4CopyWriter {

    /**
     * Whether [document] physically needs an A4 copy.
     *
     * Takes the already-resolved [DocumentItem] rather than an id so the detail screen does not pay
     * for a second row read on every open; opening the PDF stays inside the data layer.
     */
    suspend fun isA4CopyEligible(document: DocumentItem): Boolean

    /**
     * Creates the A4 copy of [source] and commits it within [limit].
     *
     * Eligibility and library capacity are the caller's preflight, not this contract's: [source] is
     * already a document that exists and was found eligible by [isA4CopyEligible], so the PDF is
     * opened for inspection once per user action rather than twice.
     */
    suspend fun createA4Copy(source: DocumentItem, limit: DocumentCreationLimit): A4CopyOutcome
}

sealed interface A4CopyOutcome {
    data class Created(val documentId: Long) : A4CopyOutcome
    data class Rejected(val reason: A4CopyRejection) : A4CopyOutcome
}

enum class A4CopyRejection {
    SourceUnavailable,
    NormalizationFailed,
    OutputMissing,
    ValidationFailed,
    SecureStoreFailed,
    LimitReached,
    SaveFailed
}
