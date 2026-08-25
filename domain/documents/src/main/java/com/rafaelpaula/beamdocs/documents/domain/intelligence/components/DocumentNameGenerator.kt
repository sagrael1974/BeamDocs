package com.rafaelpaula.beamdocs.documents.domain.intelligence.components

import com.rafaelpaula.beamdocs.documents.domain.intelligence.ConfidenceBreakdown
import com.rafaelpaula.beamdocs.documents.domain.intelligence.DocumentEntities
import com.rafaelpaula.beamdocs.documents.domain.intelligence.DocumentType
import com.rafaelpaula.beamdocs.documents.domain.intelligence.RecognitionThresholds
import com.rafaelpaula.beamdocs.documents.domain.naming.DocumentNamingMode
import com.rafaelpaula.beamdocs.documents.domain.naming.DocumentNameDecision
import com.rafaelpaula.beamdocs.documents.domain.naming.FieldCandidate
import com.rafaelpaula.beamdocs.documents.domain.naming.ForbiddenNameCategory
import com.rafaelpaula.beamdocs.documents.domain.naming.PrivacySafetyEvaluator
import com.rafaelpaula.beamdocs.documents.domain.naming.PrivacySafetyBand
import com.rafaelpaula.beamdocs.documents.domain.naming.SemanticConfidenceBand
import com.rafaelpaula.beamdocs.documents.domain.naming.SemanticConfidenceComponent
import com.rafaelpaula.beamdocs.documents.domain.naming.SemanticConfidenceScore
import com.rafaelpaula.beamdocs.documents.domain.naming.SmartNamingShadowStatsRecorder
import com.rafaelpaula.beamdocs.documents.domain.naming.SuppressionPolicyResult
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import javax.inject.Inject

class DocumentNameGenerator @Inject constructor(
    private val privacySafetyEvaluator: PrivacySafetyEvaluator,
    private val shadowStatsRecorder: SmartNamingShadowStatsRecorder
) {

    fun generate(
        type: DocumentType,
        entities: DocumentEntities,
        confidence: ConfidenceBreakdown,
        createdAtMillis: Long,
        mode: DocumentNamingMode = DocumentNamingMode.PRIVATE,
        nameLanguage: String? = null
    ): String = decide(type, entities, confidence, createdAtMillis, mode, nameLanguage).suggestedName

    fun decide(
        type: DocumentType,
        entities: DocumentEntities,
        confidence: ConfidenceBreakdown,
        createdAtMillis: Long,
        mode: DocumentNamingMode = DocumentNamingMode.PRIVATE,
        nameLanguage: String? = null
    ): DocumentNameDecision {
        val importDate = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(createdAtMillis))
        val issuerCandidate = entities.issuer
            ?.let { sanitizeIssuer(it) }
            ?.takeIf { it.isNotBlank() }
            ?.let { privacySafetyEvaluator.evaluate(it, PrivacySafetyEvaluator.FIELD_ISSUER) }
        val issuer = issuerCandidate
            ?.takeIf { it.privacySafety.band == PrivacySafetyBand.HIGH }
            ?.value
        val typeName = DocumentTypeNames.forLanguage(type, nameLanguage ?: entities.language)
        val documentTitleCandidate = entities.documentTitle
            ?.let { sanitize(it) }
            ?.takeIf { it.isNotBlank() }
            ?.let { privacySafetyEvaluator.evaluate(it, PrivacySafetyEvaluator.FIELD_TITLE) }
        val documentTitle = documentTitleCandidate
            ?.takeIf { it.privacySafety.band == PrivacySafetyBand.HIGH }
            ?.value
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
        val detailedDocumentNumber = detailedDocumentNumberCandidate?.let { "#${it.value}" }
        val amountCandidate = entities.amount
            ?.let { sanitize(it) }
            ?.takeIf { it.isNotBlank() }
            ?.let { privacySafetyEvaluator.evaluate(it, PrivacySafetyEvaluator.FIELD_AMOUNT) }

        val parts = when {
            RecognitionThresholds.isDetected(confidence.overall) ->
                DocumentNamingPolicy.highConfidenceParts(
                    type = type,
                    issuer = issuer,
                    typeName = typeName,
                    documentTitle = documentTitle,
                    documentDate = entities.date,
                    importDate = importDate
                )
            RecognitionThresholds.isVisible(confidence.overall) ->
                DocumentNamingPolicy.mediumConfidenceParts(
                    type = type,
                    issuer = issuer,
                    typeName = typeName,
                    documentTitle = documentTitle,
                    documentDate = entities.date,
                    importDate = importDate
                )
            else ->
                DocumentNamingPolicy.lowConfidenceParts(documentTitle, importDate)
        }
        val suggestedName = truncateAtSegmentBoundary(parts + listOfNotNull(detailedDocumentNumber))
        val finalNamePrivacy = privacySafetyEvaluator
            .evaluate(suggestedName, PrivacySafetyEvaluator.FIELD_TITLE)
            .privacySafety
        val suppression = suppressionResult(
            issuerCandidate = issuerCandidate,
            renderedIssuer = issuer,
            documentTitleCandidate = documentTitleCandidate,
            renderedDocumentTitle = documentTitle,
            documentNumberCandidate = documentNumberCandidate,
            renderedDocumentNumber = detailedDocumentNumberCandidate,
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
            suppression = suppression
        )
        shadowStatsRecorder.recordDecision(decision)
        return decision
    }

    private fun suppressionResult(
        issuerCandidate: FieldCandidate<String>?,
        renderedIssuer: String?,
        documentTitleCandidate: FieldCandidate<String>?,
        renderedDocumentTitle: String?,
        documentNumberCandidate: FieldCandidate<String>?,
        renderedDocumentNumber: FieldCandidate<String>?,
        amountCandidate: FieldCandidate<String>?,
        mode: DocumentNamingMode,
        confidence: ConfidenceBreakdown,
        finalName: String,
        finalNamePrivacyBand: PrivacySafetyBand
    ): SuppressionPolicyResult {
        val kept = listOfNotNull(
            issuerCandidate.takeIfRendered(renderedIssuer),
            documentTitleCandidate.takeIfRendered(renderedDocumentTitle),
            renderedDocumentNumber
        )
        val suppressedForPrivacy = listOfNotNull(
            issuerCandidate.takeIfSuppressedForPrivacy(renderedIssuer),
            documentTitleCandidate.takeIfSuppressedForPrivacy(renderedDocumentTitle),
            documentNumberCandidate?.takeIf {
                mode == DocumentNamingMode.DETAILED &&
                    renderedDocumentNumber == null &&
                    it.hasPrivacyBlockingCategory()
            }
        )
        val suppressedForLowValidity = listOfNotNull(
            documentNumberCandidate?.takeIf {
                mode == DocumentNamingMode.DETAILED &&
                    renderedDocumentNumber == null &&
                    !it.hasPrivacyBlockingCategory() &&
                    !hasValidDetailedNumberFormat(it.value, confidence)
            }
        )
        val suppressedForPolicy = listOfNotNull(
            documentNumberCandidate.takeIf { mode == DocumentNamingMode.PRIVATE },
            amountCandidate
        )
        val renderedSuppressed = (suppressedForPrivacy + suppressedForLowValidity + suppressedForPolicy)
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
            suppressedForPolicy = suppressedForPolicy,
            finalPrivacyBand = finalPrivacyBand,
            canRenderDetailedFields = mode == DocumentNamingMode.DETAILED && finalPrivacyBand == PrivacySafetyBand.HIGH
        )
    }

    private fun FieldCandidate<String>?.takeIfRendered(renderedValue: String?): FieldCandidate<String>? =
        this?.takeIf { renderedValue != null && it.value == renderedValue }

    private fun FieldCandidate<String>?.takeIfSuppressedForPrivacy(renderedValue: String?): FieldCandidate<String>? =
        this?.takeIf { renderedValue == null && it.privacySafety.band != PrivacySafetyBand.HIGH }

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
        return value
            .replace(Regex("[^\\p{L}\\p{N}._-]+"), " ")
            .replace(Regex("\\s+"), " ")
            .replace(Regex("(?i)\\s+s\\s*p\\s*\\.?\\s*(?:z\\s*\\.?\\s*[o0]\\s*\\.?\\s*[o0]\\s*\\.?)?\\s*\\.?$"), "")
            .trim()
    }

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

    private fun truncateAtSegmentBoundary(segments: List<String>): String {
        val retainedSegments = mutableListOf<String>()
        segments.forEach { segment ->
            val normalizedSegment = normalizeName(segment)
            if (normalizedSegment.isBlank()) return@forEach

            val candidate = (retainedSegments + normalizedSegment).joinToString(" ")
            if (candidate.length <= MAX_SUGGESTED_NAME_LENGTH) {
                retainedSegments += normalizedSegment
            }
        }
        return retainedSegments.joinToString(" ")
    }

    private fun normalizeName(value: String): String {
        return value
            .replace(Regex("\\s+"), " ")
            .replace(Regex("(?i)(\\p{L})(20\\d{2}[-/.]\\d{1,2}[-/.]\\d{1,2})"), "$1 $2")
            .replace(Regex("\\b(20\\d{2})[-/.](\\d{1,2})[-/.](\\d{1,2})\\b")) {
                "%s-%02d-%02d".format(
                    Locale.US,
                    it.groupValues[1],
                    it.groupValues[2].toInt(),
                    it.groupValues[3].toInt()
                )
            }
            .trim()
    }

    private companion object {
        private const val MIN_DETAILED_NUMBER_CONFIDENCE = 0.7f
        private const val DETAILED_NUMBER_SUFFIX_LENGTH = 6
        private const val MAX_SUGGESTED_NAME_LENGTH = 72
    }

}
