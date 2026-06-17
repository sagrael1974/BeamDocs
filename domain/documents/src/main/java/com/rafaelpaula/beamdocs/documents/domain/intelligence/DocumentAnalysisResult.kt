package com.rafaelpaula.beamdocs.documents.domain.intelligence

/**
 * The final output of the Document Intelligence pipeline.
 */
data class DocumentAnalysisResult(
    val suggestedName: String,
    val documentType: DocumentType,
    val entities: DocumentEntities,
    val confidence: ConfidenceBreakdown,
    val recognitionStatus: RecognitionSuggestionStatus =
        if (documentType == DocumentType.OTHER) {
            RecognitionSuggestionStatus.NO_STRONG_SUGGESTION
        } else {
            RecognitionSuggestionStatus.SUGGESTION
        },
    val recognitionSuggestedType: DocumentType? = documentType.takeIf { it != DocumentType.OTHER },
    val recognitionStrength: SuggestionStrength =
        if (documentType == DocumentType.OTHER) SuggestionStrength.LOW else SuggestionStrength.HIGH
)
