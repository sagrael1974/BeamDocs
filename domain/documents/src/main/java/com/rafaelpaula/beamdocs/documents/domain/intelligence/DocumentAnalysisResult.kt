package com.rafaelpaula.beamdocs.documents.domain.intelligence

import com.rafaelpaula.beamdocs.documents.domain.naming.DocumentNameDecision
import com.rafaelpaula.beamdocs.documents.domain.naming.DocumentNamingMode
import com.rafaelpaula.beamdocs.documents.domain.naming.PrivacySafetyBand
import com.rafaelpaula.beamdocs.documents.domain.naming.PrivacySafetyScore
import com.rafaelpaula.beamdocs.documents.domain.naming.SemanticConfidenceBand
import com.rafaelpaula.beamdocs.documents.domain.naming.SemanticConfidenceScore
import com.rafaelpaula.beamdocs.documents.domain.naming.SuggestedNameBasis
import com.rafaelpaula.beamdocs.documents.domain.naming.SuppressionPolicyResult

/**
 * The final output of the Document Intelligence pipeline.
 */
data class DocumentAnalysisResult(
    val suggestedName: String?,
    val nameDecision: DocumentNameDecision = DocumentNameDecision(
        mode = DocumentNamingMode.PRIVATE,
        suggestedName = suggestedName,
        privacySafety = PrivacySafetyScore(1f, PrivacySafetyBand.HIGH),
        semanticConfidence = SemanticConfidenceScore(1f, SemanticConfidenceBand.HIGH),
        suppression = SuppressionPolicyResult(finalPrivacyBand = PrivacySafetyBand.HIGH),
        basis = if (suggestedName == null) SuggestedNameBasis.NONE else SuggestedNameBasis.CONCRETE_TITLE
    ),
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
        if (documentType == DocumentType.OTHER) SuggestionStrength.LOW else SuggestionStrength.HIGH,
    val analysisSignalFingerprint: String? = null,
    val modelSuggestedType: DocumentType? = null,
    val modelConfidence: Float = 0f
)
