package com.rafaelpaula.beamdocs.documents.domain.intelligence.components

import com.rafaelpaula.beamdocs.documents.domain.intelligence.ConfidenceBreakdown
import com.rafaelpaula.beamdocs.documents.domain.intelligence.DocumentEntities
import com.rafaelpaula.beamdocs.documents.domain.intelligence.DocumentType
import com.rafaelpaula.beamdocs.documents.domain.intelligence.RecognitionThresholds
import com.rafaelpaula.beamdocs.documents.domain.intelligence.components.GenericDocumentHeaderGrammar.HeaderClass
import com.rafaelpaula.beamdocs.documents.domain.naming.DocumentNamingMode
import com.rafaelpaula.beamdocs.documents.domain.naming.DocumentNameDecision
import com.rafaelpaula.beamdocs.documents.domain.naming.FieldCandidate
import com.rafaelpaula.beamdocs.documents.domain.naming.NamingTextKeys
import com.rafaelpaula.beamdocs.documents.domain.naming.ForbiddenNameCategory
import com.rafaelpaula.beamdocs.documents.domain.naming.PrivacySafetyEvaluator
import com.rafaelpaula.beamdocs.documents.domain.naming.PrivacySafetyBand
import com.rafaelpaula.beamdocs.documents.domain.naming.PrivacySafetyScore
import com.rafaelpaula.beamdocs.documents.domain.naming.SemanticConfidenceBand
import com.rafaelpaula.beamdocs.documents.domain.naming.SemanticConfidenceComponent
import com.rafaelpaula.beamdocs.documents.domain.naming.SemanticConfidenceScore
import com.rafaelpaula.beamdocs.documents.domain.naming.SmartNamingShadowStatsRecorder
import com.rafaelpaula.beamdocs.documents.domain.naming.StandaloneTitleSuggestion
import com.rafaelpaula.beamdocs.documents.domain.naming.SuggestedNameBasis
import com.rafaelpaula.beamdocs.documents.domain.naming.SuppressionPolicyResult
import java.text.Normalizer
import javax.inject.Inject

class DocumentNameGenerator @Inject constructor(
    private val privacySafetyEvaluator: PrivacySafetyEvaluator,
    private val shadowStatsRecorder: SmartNamingShadowStatsRecorder
) {

    fun generate(
        type: DocumentType,
        entities: DocumentEntities,
        confidence: ConfidenceBreakdown,
        mode: DocumentNamingMode = DocumentNamingMode.PRIVATE,
        nameLanguage: String? = null
    ): String? = decide(type, entities, confidence, mode, nameLanguage).suggestedName

    fun decide(
        type: DocumentType,
        entities: DocumentEntities,
        confidence: ConfidenceBreakdown,
        mode: DocumentNamingMode = DocumentNamingMode.PRIVATE,
        nameLanguage: String? = null
    ): DocumentNameDecision {
        val trustedContext = RecognitionThresholds.isVisible(confidence.overall)
        val privacyContext = NamingPrivacyContext.of(type, entities.contentSensitivity)
        // A document without type evidence carries its issuer apart (pre-save S2), so it never
        // counted towards the type confidence; it faces the same privacy and confidence rules.
        val issuerConfidence = if (entities.issuer != null) {
            entities.issuerConfidence
        } else {
            entities.standaloneIssuerConfidence
        }
        val issuerCandidate = (entities.issuer ?: entities.standaloneIssuer)
            ?.let { sanitizeIssuer(it) }
            ?.takeIf { it.isNotBlank() }
            ?.let { privacySafetyEvaluator.evaluate(it, PrivacySafetyEvaluator.FIELD_ISSUER) }
            ?.copy(semanticConfidence = issuerConfidence ?: UNSCORED)
        // Without a trusted type, only an issuer whose own anchor confirms the role may name an
        // OTHER document; the decision stays review-only (StandaloneTitleSuggestion).
        val issuerContext = trustedContext || (
            type == DocumentType.OTHER &&
                StandaloneTitleSuggestion.confirmsIssuerRole(issuerCandidate?.semanticConfidence)
            )
        val issuer = issuerCandidate
            ?.takeIf { it.privacySafety.band == PrivacySafetyBand.HIGH }
            ?.takeIf { it.isConfidentIssuer() }
            ?.takeIf { privacyContext.admitsIssuer() }
            ?.value
        val headerClass = entities.documentTitle
            ?.let(GenericDocumentHeaderGrammar::classify)
            ?: HeaderClass.NOT_GENERIC
        val documentTitleCandidate = entities.documentTitle
            ?.let { displayTitle(it) }
            ?.takeIf { it.isNotBlank() }
            ?.let { privacySafetyEvaluator.evaluate(it, PrivacySafetyEvaluator.FIELD_TITLE) }
            ?.copy(semanticConfidence = entities.documentTitleConfidence ?: UNSCORED)
        val concreteTitle = documentTitleCandidate
            ?.takeIf { headerClass == HeaderClass.NOT_GENERIC }
            ?.takeIf { it.isConfidentTitle() }
            ?.takeIf { it.privacySafety.band == PrivacySafetyBand.HIGH }
            ?.takeIf { privacyContext.admitsTitle(it.value) }
            // The printed title passed every gate; its controlled short form (S4.3) is what shows.
            ?.let { entities.documentTitleShortForm ?: it.value }
        val genericTypeLabel = DocumentTypeNames.forLanguage(type, nameLanguage ?: entities.language)
            .takeIf { type != DocumentType.OTHER && trustedContext }
        val documentNumberCandidate = entities.documentNumber
            ?.let { sanitizedDocumentNumber(it) }
            ?.takeIf { it.isNotBlank() }
            ?.let { privacySafetyEvaluator.evaluate(it, PrivacySafetyEvaluator.FIELD_DOCUMENT_NUMBER) }
        val detailedDocumentNumberCandidate = documentNumberCandidate
            ?.takeIf { mode == DocumentNamingMode.DETAILED }
            ?.takeIf { isDetailedDocumentNumberSafe(it.value, confidence) }
            ?.let { candidate ->
                val shortened = shortenDocumentNumber(candidate.value)
                privacySafetyEvaluator.evaluate(shortened, PrivacySafetyEvaluator.FIELD_DOCUMENT_NUMBER)
                    .takeIf { it.privacySafety.band == PrivacySafetyBand.HIGH }
            }
        val amountCandidate = entities.amount
            ?.let { sanitize(it) }
            ?.takeIf { it.isNotBlank() }
            ?.let { privacySafetyEvaluator.evaluate(it, PrivacySafetyEvaluator.FIELD_AMOUNT) }

        val choice = DocumentNamingPolicy.choose(
            concreteTitle = concreteTitle,
            issuer = issuer?.takeIf { issuerContext },
            genericTypeLabel = genericTypeLabel
        )
        val nameWithNumber = choice?.let { chosen ->
            detailedDocumentNumberCandidate
                ?.let { DocumentNamingPolicy.appendIfFits(chosen.text, "#${it.value}") }
        }
        val renderedDocumentNumber = detailedDocumentNumberCandidate.takeIf { nameWithNumber != null }
        val suggestedName = nameWithNumber ?: choice?.text
        val finalNamePrivacy = suggestedName
            ?.let { privacySafetyEvaluator.evaluate(it, PrivacySafetyEvaluator.FIELD_SUGGESTED_NAME).privacySafety }
            ?: PrivacySafetyScore(value = 1f, band = PrivacySafetyBand.HIGH)
        val suppression = suppressionResult(
            basis = choice?.basis ?: SuggestedNameBasis.NONE,
            privacyContext = privacyContext,
            issuerCandidate = issuerCandidate,
            documentTitleCandidate = documentTitleCandidate,
            headerClass = headerClass,
            documentNumberCandidate = documentNumberCandidate,
            renderedDocumentNumber = renderedDocumentNumber,
            amountCandidate = amountCandidate,
            mode = mode,
            confidence = confidence,
            finalName = suggestedName,
            finalNamePrivacyBand = finalNamePrivacy.band
        )
        val decision = DocumentNameDecision(
            mode = mode,
            suggestedName = suggestedName,
            privacySafety = finalNamePrivacy
                .takeUnless { suppression.finalPrivacyBand == PrivacySafetyBand.LOW }
                ?: finalNamePrivacy.copy(band = PrivacySafetyBand.LOW, value = 0f),
            semanticConfidence = semanticConfidence(confidence),
            suppression = suppression,
            basis = choice?.basis ?: SuggestedNameBasis.NONE,
            sourceConfidence = when (choice?.basis) {
                SuggestedNameBasis.CONCRETE_TITLE -> documentTitleCandidate?.semanticConfidence
                SuggestedNameBasis.ISSUER -> issuerCandidate?.semanticConfidence
                else -> null
            }
        )
        shadowStatsRecorder.recordDecision(decision)
        return decision
    }

    private fun suppressionResult(
        basis: SuggestedNameBasis,
        privacyContext: NamingPrivacyContext,
        issuerCandidate: FieldCandidate<String>?,
        documentTitleCandidate: FieldCandidate<String>?,
        headerClass: HeaderClass,
        documentNumberCandidate: FieldCandidate<String>?,
        renderedDocumentNumber: FieldCandidate<String>?,
        amountCandidate: FieldCandidate<String>?,
        mode: DocumentNamingMode,
        confidence: ConfidenceBreakdown,
        finalName: String?,
        finalNamePrivacyBand: PrivacySafetyBand
    ): SuppressionPolicyResult {
        val kept = listOfNotNull(
            issuerCandidate.takeIf { basis == SuggestedNameBasis.ISSUER },
            documentTitleCandidate.takeIf { basis == SuggestedNameBasis.CONCRETE_TITLE },
            renderedDocumentNumber
        )
        val suppressedForPrivacy = listOfNotNull(
            issuerCandidate?.takeIf { it.privacySafety.band != PrivacySafetyBand.HIGH },
            documentTitleCandidate?.takeIf { it.privacySafety.band != PrivacySafetyBand.HIGH },
            documentNumberCandidate?.takeIf {
                mode == DocumentNamingMode.DETAILED &&
                    renderedDocumentNumber == null &&
                    it.hasPrivacyBlockingCategory()
            }
        )
        val brokenHeaderTitle = documentTitleCandidate?.takeIf {
            headerClass == HeaderClass.BROKEN_NUMBER && it.privacySafety.band == PrivacySafetyBand.HIGH
        }
        val unconfidentTitle = documentTitleCandidate?.takeIf {
            headerClass == HeaderClass.NOT_GENERIC &&
                it.privacySafety.band == PrivacySafetyBand.HIGH &&
                !it.isConfidentTitle()
        }
        val unconfidentIssuer = issuerCandidate?.takeIf {
            it.privacySafety.band == PrivacySafetyBand.HIGH && !it.isConfidentIssuer()
        }
        val suppressedForLowValidity = listOfNotNull(
            brokenHeaderTitle,
            unconfidentTitle,
            unconfidentIssuer,
            documentNumberCandidate?.takeIf {
                mode == DocumentNamingMode.DETAILED &&
                    renderedDocumentNumber == null &&
                    !it.hasPrivacyBlockingCategory() &&
                    !hasValidDetailedNumberFormat(it.value, confidence)
            }
        )
        val genericHeaderTitle = documentTitleCandidate?.takeIf {
            headerClass == HeaderClass.GENERIC && it.privacySafety.band == PrivacySafetyBand.HIGH
        }
        val suppressedPrivateValues = listOfNotNull(
            documentNumberCandidate.takeIf { mode == DocumentNamingMode.PRIVATE },
            amountCandidate
        )
        // Safe on their own, but the document's context (medical, identity) refuses them.
        val suppressedForContext = listOfNotNull(
            issuerCandidate?.takeIf {
                it.privacySafety.band == PrivacySafetyBand.HIGH && !privacyContext.admitsIssuer()
            },
            documentTitleCandidate?.takeIf {
                headerClass == HeaderClass.NOT_GENERIC &&
                    it.privacySafety.band == PrivacySafetyBand.HIGH &&
                    !privacyContext.admitsTitle(it.value)
            }
        )
        // A generic header such as `Faktura` may legitimately equal the rendered
        // type label, so only privacy-bearing values count as a rendered leak.
        val renderedSuppressed = finalName != null &&
            (suppressedForPrivacy + suppressedForLowValidity + suppressedPrivateValues + suppressedForContext)
                .any { candidate -> candidate.value.isNotBlank() && finalName.contains(candidate.value, ignoreCase = true) }
        val finalPrivacyBand = when {
            renderedSuppressed -> PrivacySafetyBand.LOW
            finalNamePrivacyBand == PrivacySafetyBand.LOW ->
                PrivacySafetyBand.LOW
            else -> PrivacySafetyBand.HIGH
        }

        return SuppressionPolicyResult(
            keptFields = kept,
            suppressedForPrivacy = suppressedForPrivacy,
            suppressedForLowValidity = suppressedForLowValidity,
            suppressedForPolicy = suppressedPrivateValues + suppressedForContext + listOfNotNull(genericHeaderTitle),
            finalPrivacyBand = finalPrivacyBand,
            canRenderDetailedFields = mode == DocumentNamingMode.DETAILED && finalPrivacyBand == PrivacySafetyBand.HIGH
        )
    }

    private fun FieldCandidate<String>.isConfidentIssuer(): Boolean =
        semanticConfidence.value >= DocumentNamingPolicy.MIN_ISSUER_CONFIDENCE

    private fun FieldCandidate<String>.isConfidentTitle(): Boolean =
        semanticConfidence.value >= DocumentNamingPolicy.MIN_TITLE_CONFIDENCE

    private fun FieldCandidate<String>.hasPrivacyBlockingCategory(): Boolean {
        val allowedDetailedCategories = setOf(ForbiddenNameCategory.LONG_IDENTIFIER)
        return (forbiddenCategories - allowedDetailedCategories).isNotEmpty()
    }

    private fun semanticConfidence(confidence: ConfidenceBreakdown): SemanticConfidenceScore =
        SemanticConfidenceScore(
            value = confidence.overall,
            band = when {
                confidence.overall >= 0.7f -> SemanticConfidenceBand.HIGH
                confidence.overall >= 0.4f -> SemanticConfidenceBand.MEDIUM
                else -> SemanticConfidenceBand.LOW
            },
            components = mapOf(
                SemanticConfidenceComponent.INPUT_QUALITY to confidence.overall,
                SemanticConfidenceComponent.ANCHOR_STRENGTH to confidence.type,
                SemanticConfidenceComponent.FORMAT_VALIDITY to maxOf(confidence.date, confidence.number),
                SemanticConfidenceComponent.CROSS_FIELD_CONSISTENCY to confidence.issuer
            )
        )

    private fun sanitize(value: String): String {
        return Normalizer.normalize(value, Normalizer.Form.NFC)
            .replace(Regex("[^\\p{L}\\p{N}._-]+"), " ")
            .replace(Regex("\\s+"), " ")
            .replace(Regex("(?i)\\s+s\\s*p\\s*\\.?\\s*(?:z\\s*\\.?\\s*[o0]\\s*\\.?\\s*[o0]\\s*\\.?)?\\s*\\.?$"), "")
            .trim()
    }

    /**
     * A title keeps its spelling, accents and inner punctuation (`Lettre d'orientation`); only
     * spacing is unified and stray symbols at either end are dropped.
     */
    private fun displayTitle(value: String): String =
        NamingTextKeys.display(value).trim { !it.isLetterOrDigit() && it != ')' }

    private fun sanitizeIssuer(value: String): String {
        return KnownIssuerOverrides.canonicalizeBankIssuer(value) ?: sanitize(value)
    }

    private fun sanitizedDocumentNumber(value: String): String =
        value
            .replace(Regex("[^A-Za-z0-9._/-]+"), "")
            .trim('.', '-', '_', '/', ' ')

    private fun isDetailedDocumentNumberSafe(value: String, confidence: ConfidenceBreakdown): Boolean {
        if (!hasValidDetailedNumberFormat(value, confidence)) return false
        val rawPrivacy = privacySafetyEvaluator.evaluate(value, PrivacySafetyEvaluator.FIELD_DOCUMENT_NUMBER)
        val disallowedRawCategories = rawPrivacy.forbiddenCategories - ForbiddenNameCategory.LONG_IDENTIFIER
        if (disallowedRawCategories.isNotEmpty()) return false

        val shortened = shortenDocumentNumber(value)
        return privacySafetyEvaluator.isSafeForPrivateName(shortened, PrivacySafetyEvaluator.FIELD_DOCUMENT_NUMBER)
    }

    private fun hasValidDetailedNumberFormat(value: String, confidence: ConfidenceBreakdown): Boolean {
        val compact = value.replace(Regex("[^A-Za-z0-9]"), "")
        if (compact.length !in 4..18) return false
        if (!compact.any(Char::isDigit)) return false
        if (compact.all(Char::isDigit) && compact.length > 8) return false
        if (confidence.number < MIN_DETAILED_NUMBER_CONFIDENCE) return false
        return true
    }

    private fun shortenDocumentNumber(value: String): String {
        val compact = value.replace(Regex("[^A-Za-z0-9]"), "")
        return compact.takeLast(DETAILED_NUMBER_SUFFIX_LENGTH)
    }

    private companion object {
        private const val MIN_DETAILED_NUMBER_CONFIDENCE = 0.7f
        private val UNSCORED = SemanticConfidenceScore(value = 0f, band = SemanticConfidenceBand.LOW)
        private const val DETAILED_NUMBER_SUFFIX_LENGTH = 6
    }

}
