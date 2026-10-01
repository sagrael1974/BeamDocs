package com.rafaelpaula.beamdocs.documents.domain.model

/**
 * Tracks ownership of the stored document name.
 *
 * Every source is shown as stored; a Smart suggestion is only offered, never
 * shown as the title, until the user accepts it. USER and SMART_APPLIED names
 * are user-owned and must not be replaced by background Smart Naming,
 * regardless of tier or confidence.
 */
enum class DocumentNameSource {
    GENERATED,
    USER,
    SMART_APPLIED
}
