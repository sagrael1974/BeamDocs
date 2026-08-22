package com.rafaelpaula.beamdocs.documents.domain.model

/**
 * Tracks ownership of the stored document name.
 *
 * GENERATED names may be visually supplemented by a safe Smart suggestion.
 * USER and SMART_APPLIED names are user-owned and must not be replaced by
 * background Smart Naming, regardless of tier or confidence.
 */
enum class DocumentNameSource {
    GENERATED,
    USER,
    SMART_APPLIED
}
