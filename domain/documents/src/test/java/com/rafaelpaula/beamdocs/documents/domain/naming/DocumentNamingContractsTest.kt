package com.rafaelpaula.beamdocs.documents.domain.naming

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class DocumentNamingContractsTest {

    @Test
    fun shadowStatsSchemas_areVersionedWithClosedLabels() {
        assertEquals(
            listOf(
                1 to "smart_naming_shadow_v1",
                2 to "smart_naming_shadow_v2_layout_aware_fields",
                3 to "smart_naming_shadow_v3_privacy_evaluator_precision",
                4 to "smart_naming_shadow_v4_ui_name_language",
                5 to "smart_naming_shadow_v5_issuer_extraction_rules"
            ),
            SmartNamingShadowStatsSchema.entries.map { it.version to it.label }
        )
    }

    @Test
    fun `document naming modes default to private-first order`() {
        assertEquals(
            listOf(DocumentNamingMode.PRIVATE, DocumentNamingMode.DETAILED),
            DocumentNamingMode.entries.toList()
        )
    }

    @Test
    fun `semantic confidence components stay closed for v2 contract`() {
        assertEquals(
            setOf(
                SemanticConfidenceComponent.INPUT_QUALITY,
                SemanticConfidenceComponent.ANCHOR_STRENGTH,
                SemanticConfidenceComponent.FORMAT_VALIDITY,
                SemanticConfidenceComponent.LAYOUT_CONSISTENCY,
                SemanticConfidenceComponent.CROSS_FIELD_CONSISTENCY,
                SemanticConfidenceComponent.OCR_SIGNAL
            ),
            SemanticConfidenceComponent.entries.toSet()
        )
    }

    @Test
    fun `forbidden name categories include v2 privacy blockers`() {
        assertEquals(
            setOf(
                ForbiddenNameCategory.PERSON_NAME,
                ForbiddenNameCategory.EMAIL,
                ForbiddenNameCategory.IBAN,
                ForbiddenNameCategory.ACCOUNT_NUMBER,
                ForbiddenNameCategory.GOV_ID,
                ForbiddenNameCategory.LONG_IDENTIFIER,
                ForbiddenNameCategory.AMOUNT,
                ForbiddenNameCategory.MEDICAL_IDENTIFIER,
                ForbiddenNameCategory.REDACTED_TOKEN
            ),
            ForbiddenNameCategory.entries.toSet()
        )
    }

    @Test
    fun `suppression result does not allow detailed fields by default`() {
        val result = SuppressionPolicyResult()

        assertEquals(PrivacySafetyBand.LOW, result.finalPrivacyBand)
        assertFalse(result.canRenderDetailedFields)
    }
}
