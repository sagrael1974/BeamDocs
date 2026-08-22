package com.rafaelpaula.beamdocs.documents.domain.repository

data class OcrDerivedCacheWrite(
    val sourceLayoutHash: String,
    val entityExtractorVersion: Int,
    val segmenterVersion: Int,
    val intelligenceVersion: Int,
    val entitiesJson: String?,
    val segmentsJson: String?,
    val smartSummaryJson: String?
)
