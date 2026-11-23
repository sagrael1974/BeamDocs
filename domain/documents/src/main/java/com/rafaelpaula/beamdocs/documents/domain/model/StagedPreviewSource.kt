package com.rafaelpaula.beamdocs.documents.domain.model

/**
 * Whether the staged PDF of a session may be opened while its finalization runs.
 *
 * Promotion is not one behaviour. A materialized staged ref is promoted by copy and the staged
 * artifact is deliberately left in place, which is what makes a failed finalization retryable. A
 * legacy staged path is encrypted *in place*: the plaintext stops existing the moment the in-place encryption
 * returns, so the file a preview would be reading disappears underneath it.
 *
 * Shortening the read does not close that window, it only makes the collision rarer and harder to
 * reproduce. The rule is therefore availability-based, and the answer comes from the data layer:
 * nothing above it classifies a locator to work this out.
 */
sealed interface StagedPreviewSource {

    /** The readable staged file, or `null` when there is none. */
    val pdfPath: String?

    /** Readable, and promotion of this session leaves the file where it is. */
    data class Stable(override val pdfPath: String) : StagedPreviewSource

    /**
     * Readable right now, but finalization consumes this file in place. Safe to open while the
     * session is still awaiting review; never once finalization is active.
     */
    data class Consumable(override val pdfPath: String) : StagedPreviewSource

    /**
     * No readable staged file at all. This is the error case and keeps that meaning: a source that
     * merely cannot be read *right now* is [Consumable] during finalization, which the UI shows as
     * loading rather than as a failure.
     */
    data object Unavailable : StagedPreviewSource {
        override val pdfPath: String? = null
    }
}
