package com.rafaelpaula.beamdocs.documents.domain.repository

data class OcrArtifactWrite(
    val status: String,
    val errorCode: String?,
    val needsReprocess: Boolean,
    val lastProcessedAt: Long?,
    val sourceKind: String?,
    val engine: String?,
    val engineVersion: String?,
    val artifactVersion: Int,
    val layoutVersion: Int,
    val readingOrderVersion: Int,
    val derivedTextVersion: Int,
    val layoutHash: String?,
    val extractedTextHash: String?,
    val qualitySummaryJson: String?,
    val layoutJson: String?,
    val extractedTextSnapshot: String?
)
