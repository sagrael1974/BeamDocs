package com.rafaelpaula.beamdocs.ocr.data

import com.rafaelpaula.beamdocs.documents.domain.intelligence.DocumentAnalysisResult
import com.rafaelpaula.beamdocs.documents.domain.intelligence.DocumentType
import com.rafaelpaula.beamdocs.documents.domain.naming.PrivacySafetyBand
import com.rafaelpaula.beamdocs.documents.domain.naming.StandaloneTitleSuggestion

/**
 * The pre-save header proposal reuses the domain Smart Naming decision instead
 * of composing its own name, so both proposals follow one naming policy.
 */
internal object PreSaveHeaderNamePolicy {

    /**
     * The domain proposal when it names the same type the header shows and passed the privacy
     * evaluation; otherwise no name. The header never composes a name of its own (pre-save S3):
     * a generic type label appears only when the shared decision chose it.
     */
    fun candidate(
        analysis: DocumentAnalysisResult,
        userFacingType: DocumentType
    ): String? {
        val decision = analysis.nameDecision
        return decision.suggestedName?.trim()?.takeIf {
            it.isNotEmpty() &&
                analysis.documentType == userFacingType &&
                decision.privacySafety.band == PrivacySafetyBand.HIGH &&
                decision.suppression.finalPrivacyBand == PrivacySafetyBand.HIGH
        }
    }

    /**
     * The name of a header without a user-facing type: only what [StandaloneTitleSuggestion]
     * qualifies, the same contract the stored full-OCR name follows.
     */
    fun standalone(analysis: DocumentAnalysisResult): String? =
        analysis.nameDecision
            .takeIf(StandaloneTitleSuggestion::qualifies)
            ?.suggestedName
            ?.trim()
}
