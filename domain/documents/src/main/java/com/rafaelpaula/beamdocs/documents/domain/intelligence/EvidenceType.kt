package com.rafaelpaula.beamdocs.documents.domain.intelligence

/**
 * Type of evidence found during document analysis.
 */
enum class EvidenceType {
    KEYWORD,
    PHRASE,
    REGEX,
    ISSUER_MATCH,
    ENTITY,
    STRUCTURE,
    IGNORED
}
