package com.rafaelpaula.beamdocs.documents.domain.naming

import com.rafaelpaula.beamdocs.documents.domain.model.DocumentItem
import com.rafaelpaula.beamdocs.documents.domain.model.OcrStatus

/**
 * A concrete title offered without a recognized document type (OCR naming quality plan, slice 4d).
 *
 * The title passed its own ranking threshold, margin and the central privacy policy; the type stays
 * unrecognized. Such a name is only ever offered for manual review: it unlocks no folder, no
 * category, no learning and no automatic application. This object is the one place that decides
 * both sides of the contract.
 */
object StandaloneTitleSuggestion {

    /** Whether an analysis without a user-facing type may still store its name. */
    fun qualifies(decision: DocumentNameDecision): Boolean =
        decision.basis == SuggestedNameBasis.CONCRETE_TITLE &&
            !decision.suggestedName.isNullOrBlank() &&
            decision.privacySafety.band == PrivacySafetyBand.HIGH &&
            decision.suppression.finalPrivacyBand == PrivacySafetyBand.HIGH

    /**
     * Whether a stored document carries such a name. Every condition is required: an older row has
     * no stored origin, an unfinished or failed OCR is not DONE, and a row without privacy data has
     * no HIGH band, so none of them can qualify by accident.
     */
    fun isStoredOn(document: DocumentItem): Boolean =
        document.ocrStatus == OcrStatus.DONE &&
            !document.suggestedName.isNullOrBlank() &&
            document.suggestedNameBasis == SuggestedNameBasis.CONCRETE_TITLE &&
            document.analysisType == null &&
            document.namingFinalPrivacyBand == PrivacySafetyBand.HIGH
}
