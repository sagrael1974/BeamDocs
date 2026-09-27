package com.rafaelpaula.beamdocs.documents.domain.naming

import com.rafaelpaula.beamdocs.documents.domain.model.DocumentItem
import com.rafaelpaula.beamdocs.documents.domain.model.OcrStatus

/**
 * A name offered without a recognized document type: a concrete title (OCR naming quality plan,
 * slice 4d) or, since pre-save slice S2, an issuer whose role its own anchor confirms.
 *
 * The name passed its own ranking threshold, margin and the central privacy policy; the type stays
 * unrecognized. Such a name is only ever offered for manual review: it unlocks no folder, no
 * category, no learning and no automatic application, and it never raises the type confidence.
 * This object is the one place that decides both sides of the contract.
 */
object StandaloneTitleSuggestion {

    /**
     * The anchor component every anchored issuer source scores (explicit issuer label, legal form,
     * institution keyword; a known issuer scores higher). An unanchored header line scores 0.45.
     */
    const val MIN_ISSUER_ROLE_ANCHOR = 0.9f

    /** Whether an analysis without a user-facing type may still store and show its name. */
    fun qualifies(decision: DocumentNameDecision): Boolean =
        !decision.suggestedName.isNullOrBlank() &&
            decision.privacySafety.band == PrivacySafetyBand.HIGH &&
            decision.suppression.finalPrivacyBand == PrivacySafetyBand.HIGH &&
            when (decision.basis) {
                SuggestedNameBasis.CONCRETE_TITLE -> true
                SuggestedNameBasis.ISSUER -> confirmsIssuerRole(decision.sourceConfidence)
                SuggestedNameBasis.GENERIC_TYPE, SuggestedNameBasis.NONE -> false
            }

    /**
     * Whether the issuer's own evidence names it as the issuer, independently of any document type.
     * Header position and a name-sized value alone do not: they fit a recipient just as well.
     */
    fun confirmsIssuerRole(issuerConfidence: SemanticConfidenceScore?): Boolean =
        (issuerConfidence?.components?.get(SemanticConfidenceComponent.ANCHOR_STRENGTH) ?: 0f) >=
            MIN_ISSUER_ROLE_ANCHOR

    /**
     * Whether a stored document carries such a name. Every condition is required: an older row has
     * no stored origin, an unfinished or failed OCR is not DONE, and a row without privacy data has
     * no HIGH band, so none of them can qualify by accident. A stored issuer passed [qualifies]
     * before the write; the row keeps no issuer field for it.
     */
    fun isStoredOn(document: DocumentItem): Boolean =
        document.ocrStatus == OcrStatus.DONE &&
            !document.suggestedName.isNullOrBlank() &&
            document.suggestedNameBasis in STORED_BASES &&
            document.analysisType == null &&
            document.namingFinalPrivacyBand == PrivacySafetyBand.HIGH

    private val STORED_BASES = setOf(SuggestedNameBasis.CONCRETE_TITLE, SuggestedNameBasis.ISSUER)
}
