package com.rafaelpaula.beamdocs.documents.domain.naming

import com.rafaelpaula.beamdocs.documents.domain.intelligence.DocumentType

enum class DocumentNamingMode {
    PRIVATE,
    DETAILED
}

/**
 * [suggestedName] is null when no candidate qualified: no suggestion is shown
 * and nothing replaces the current name. [basis] says which candidate won.
 */
data class DocumentNameDecision(
    val mode: DocumentNamingMode,
    val suggestedName: String?,
    val privacySafety: PrivacySafetyScore,
    val semanticConfidence: SemanticConfidenceScore,
    val suppression: SuppressionPolicyResult,
    val basis: SuggestedNameBasis,
    /**
     * The winning source's own confidence (title or issuer); null for a type label or no name.
     * [semanticConfidence] is the analysis confidence and says nothing about the source.
     */
    val sourceConfidence: SemanticConfidenceScore? = null
)

enum class SuggestedNameBasis {
    CONCRETE_TITLE,
    ISSUER,
    GENERIC_TYPE,
    NONE
}

data class PrivacySafetyScore(
    val value: Float,
    val band: PrivacySafetyBand,
    val reasonCodes: Set<String> = emptySet()
)

enum class PrivacySafetyBand {
    HIGH,
    MEDIUM,
    LOW
}

data class SemanticConfidenceScore(
    val value: Float,
    val band: SemanticConfidenceBand,
    val components: Map<SemanticConfidenceComponent, Float> = emptyMap()
)

enum class SemanticConfidenceBand {
    HIGH,
    MEDIUM,
    LOW
}

enum class SemanticConfidenceComponent {
    INPUT_QUALITY,
    ANCHOR_STRENGTH,
    FORMAT_VALIDITY,
    LAYOUT_CONSISTENCY,
    CROSS_FIELD_CONSISTENCY,
    OCR_SIGNAL
}

data class SuppressionPolicyResult(
    val keptFields: List<FieldCandidate<*>> = emptyList(),
    val suppressedForPrivacy: List<FieldCandidate<*>> = emptyList(),
    val suppressedForLowValidity: List<FieldCandidate<*>> = emptyList(),
    val suppressedForPolicy: List<FieldCandidate<*>> = emptyList(),
    val finalPrivacyBand: PrivacySafetyBand = PrivacySafetyBand.LOW,
    val canRenderDetailedFields: Boolean = false
)

data class NeutralNamePolicy(
    val canonicalDocumentDate: String? = null,
    val captureDate: String? = null,
    val documentType: DocumentType? = null,
    val fallbackName: String = "Document"
)

data class FieldCandidate<T>(
    val value: T,
    val fieldKey: String,
    val privacySafety: PrivacySafetyScore,
    val semanticConfidence: SemanticConfidenceScore,
    val forbiddenCategories: Set<ForbiddenNameCategory> = emptySet(),
    val anchor: String? = null,
    val format: String? = null,
    val sourcePageIndex: Int? = null,
    val sourceBlockIndex: Int? = null,
    val sourceLineIndex: Int? = null
)

enum class ForbiddenNameCategory {
    PERSON_NAME,
    EMAIL,
    IBAN,
    ACCOUNT_NUMBER,
    GOV_ID,
    LONG_IDENTIFIER,
    AMOUNT,
    MEDICAL_IDENTIFIER,
    REDACTED_TOKEN
}

enum class SmartNamingShadowEvent {
    SHOWN,
    APPLIED,
    EDITED,
    IGNORED,

    /** Auto-applied without the user reviewing it (Slice 3). */
    AUTO_APPLIED,

    /** A visible suggestion left unused, silenced without an explicit reject (Slice 3). */
    AUTO_IGNORED
}

data class SmartNamingLeakageMetrics(
    val privacyLeakageRate: Float = 0f,
    val identifierLeakageCount: Int = 0,
    val personNameLeakageCount: Int = 0,
    val forbiddenAmountInNameCount: Int = 0,
    val safeSuggestionCoverage: Float = 0f,
    val suppressionRate: Float = 0f
)

data class SmartNamingShadowStatsSnapshot(
    val eventCounts: Map<SmartNamingShadowEvent, Int> =
        SmartNamingShadowEvent.entries.associateWith { 0 },
    val decisionCount: Int = 0,
    val leakageMetrics: SmartNamingLeakageMetrics = SmartNamingLeakageMetrics(),
    val aggregateCounts: SmartNamingShadowAggregateCounts = SmartNamingShadowAggregateCounts()
)

data class SmartNamingShadowAggregateCounts(
    val privacyLeakageCount: Int = 0,
    val safeSuggestionCount: Int = 0,
    val suppressedFieldCount: Int = 0,
    val candidateFieldCount: Int = 0
)

/**
 * Closed persistence contract for aggregate-only Smart Naming diagnostics. Values deliberately
 * contain no document-derived text, identifiers, paths or URIs.
 */
enum class SmartNamingShadowStatsSchema(
    val version: Int,
    val label: String
) {
    V1(version = 1, label = "smart_naming_shadow_v1"),
    V2_LAYOUT_AWARE_FIELDS(version = 2, label = "smart_naming_shadow_v2_layout_aware_fields"),
    V3_PRIVACY_EVALUATOR_PRECISION(version = 3, label = "smart_naming_shadow_v3_privacy_evaluator_precision"),
    V4_UI_NAME_LANGUAGE(version = 4, label = "smart_naming_shadow_v4_ui_name_language"),
    V5_ISSUER_EXTRACTION_RULES(version = 5, label = "smart_naming_shadow_v5_issuer_extraction_rules")
}

data class SmartNamingShadowStatsPeriod(
    val statsSchemaVersion: Int,
    val schemaLabel: String,
    val collectionStartedAtEpochMillis: Long,
    val snapshot: SmartNamingShadowStatsSnapshot
)

data class SmartNamingShadowStatsHistory(
    val current: SmartNamingShadowStatsPeriod,
    val archived: List<SmartNamingShadowStatsPeriod> = emptyList()
)
