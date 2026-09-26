package com.rafaelpaula.beamdocs.ocr.data

import com.rafaelpaula.beamdocs.documents.domain.intelligence.DocumentAnalysisResult
import com.rafaelpaula.beamdocs.documents.domain.intelligence.DocumentType
import com.rafaelpaula.beamdocs.documents.domain.intelligence.components.DocumentTypeNames
import com.rafaelpaula.beamdocs.documents.domain.naming.PrivacySafetyBand

/**
 * The pre-save header proposal reuses the domain Smart Naming decision instead
 * of composing its own name, so both proposals follow one naming policy.
 */
internal object PreSaveHeaderNamePolicy {

    /**
     * Returns the domain proposal when it names the same type the header shows
     * and passed the privacy evaluation; otherwise only the type label.
     */
    fun candidate(
        analysis: DocumentAnalysisResult,
        userFacingType: DocumentType,
        nameLanguage: String?
    ): String {
        val decision = analysis.nameDecision
        val domainName = decision.suggestedName?.trim()?.takeIf {
            it.isNotEmpty() &&
                analysis.documentType == userFacingType &&
                decision.privacySafety.band == PrivacySafetyBand.HIGH &&
                decision.suppression.finalPrivacyBand == PrivacySafetyBand.HIGH
        }
        return domainName ?: DocumentTypeNames.forLanguage(userFacingType, nameLanguage)
    }
}
