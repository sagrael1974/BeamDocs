package com.rafaelpaula.beamdocs.signatures.domain.model

/**
 * Why a document cannot be opened for signing. Carries the data needed to
 * explain the block to the user (page count and limit for [TooManyPages]),
 * which a bare boolean could not.
 */
sealed interface SigningUnavailableReason {
    data class TooManyPages(val actual: Int, val limit: Int) : SigningUnavailableReason
    data object TooLarge : SigningUnavailableReason
    data object Unreadable : SigningUnavailableReason
}
