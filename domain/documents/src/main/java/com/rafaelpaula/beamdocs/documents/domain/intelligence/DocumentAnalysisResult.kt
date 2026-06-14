package com.rafaelpaula.beamdocs.documents.domain.intelligence

/**
 * The final output of the Document Intelligence pipeline.
 */
data class DocumentAnalysisResult(
    val suggestedName: String,
    val documentType: DocumentType,
    val entities: DocumentEntities,
    val confidence: ConfidenceBreakdown
)
