package com.rafaelpaula.beamdocs.documents.domain.naming

import com.rafaelpaula.beamdocs.documents.domain.model.DocumentItem
import com.rafaelpaula.beamdocs.documents.domain.model.OcrStatus
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Slice 4d and pre-save S2: which names count as a qualified name without a recognized type. */
class StandaloneTitleSuggestionTest {

    @Test
    fun `a high-privacy concrete title decision qualifies`() {
        assertTrue(StandaloneTitleSuggestion.qualifies(decision()))
    }

    @Test
    fun `an issuer qualifies only when its own anchor confirms the role`() {
        assertTrue(StandaloneTitleSuggestion.qualifies(decision(basis = SuggestedNameBasis.ISSUER, source = anchor(0.9f))))
        assertTrue(StandaloneTitleSuggestion.qualifies(decision(basis = SuggestedNameBasis.ISSUER, source = anchor(0.95f))))
        listOf(null, anchor(0.45f), SemanticConfidenceScore(0.9f, SemanticConfidenceBand.HIGH)).forEach { source ->
            assertFalse(
                source.toString(),
                StandaloneTitleSuggestion.qualifies(decision(basis = SuggestedNameBasis.ISSUER, source = source))
            )
        }
    }

    @Test
    fun `other sources, blank names and weaker privacy do not qualify`() {
        listOf(
            decision(basis = SuggestedNameBasis.ISSUER),
            decision(basis = SuggestedNameBasis.ISSUER, source = anchor(0.9f), privacy = PrivacySafetyBand.MEDIUM),
            decision(basis = SuggestedNameBasis.GENERIC_TYPE),
            decision(basis = SuggestedNameBasis.NONE),
            decision(name = null),
            decision(name = "  "),
            decision(privacy = PrivacySafetyBand.MEDIUM),
            decision(finalBand = PrivacySafetyBand.LOW)
        ).forEach { decision ->
            assertFalse(decision.toString(), StandaloneTitleSuggestion.qualifies(decision))
        }
    }

    @Test
    fun `a stored qualified title or issuer is recognized`() {
        assertTrue(StandaloneTitleSuggestion.isStoredOn(stored()))
        assertTrue(StandaloneTitleSuggestion.isStoredOn(stored(basis = SuggestedNameBasis.ISSUER)))
    }

    @Test
    fun `an older or restored row without a stored origin never qualifies`() {
        assertFalse(StandaloneTitleSuggestion.isStoredOn(stored(basis = null)))
    }

    @Test
    fun `unfinished or failed OCR never qualifies`() {
        OcrStatus.entries.filter { it != OcrStatus.DONE }.forEach { status ->
            assertFalse(status.name, StandaloneTitleSuggestion.isStoredOn(stored(status = status)))
        }
    }

    @Test
    fun `missing or weaker privacy data never qualifies`() {
        listOf(null, PrivacySafetyBand.MEDIUM, PrivacySafetyBand.LOW).forEach { band ->
            assertFalse(band.toString(), StandaloneTitleSuggestion.isStoredOn(stored(band = band)))
        }
    }

    @Test
    fun `a recognized type, another origin or no name is not a stand-alone title`() {
        assertFalse(StandaloneTitleSuggestion.isStoredOn(stored(analysisType = "CONTRACT")))
        assertFalse(StandaloneTitleSuggestion.isStoredOn(stored(basis = SuggestedNameBasis.GENERIC_TYPE)))
        assertFalse(StandaloneTitleSuggestion.isStoredOn(stored(basis = SuggestedNameBasis.NONE)))
        assertFalse(StandaloneTitleSuggestion.isStoredOn(stored(name = null)))
        assertFalse(StandaloneTitleSuggestion.isStoredOn(stored(name = " ")))
    }

    private fun decision(
        name: String? = "Świadectwo pracy",
        basis: SuggestedNameBasis = SuggestedNameBasis.CONCRETE_TITLE,
        privacy: PrivacySafetyBand = PrivacySafetyBand.HIGH,
        finalBand: PrivacySafetyBand = PrivacySafetyBand.HIGH,
        source: SemanticConfidenceScore? = null
    ) = DocumentNameDecision(
        mode = DocumentNamingMode.PRIVATE,
        suggestedName = name,
        privacySafety = PrivacySafetyScore(1f, privacy),
        semanticConfidence = SemanticConfidenceScore(0.85f, SemanticConfidenceBand.HIGH),
        suppression = SuppressionPolicyResult(finalPrivacyBand = finalBand),
        basis = basis,
        sourceConfidence = source
    )

    private fun anchor(value: Float) = SemanticConfidenceScore(
        value = 0.75f,
        band = SemanticConfidenceBand.MEDIUM,
        components = mapOf(SemanticConfidenceComponent.ANCHOR_STRENGTH to value)
    )

    private fun stored(
        status: OcrStatus = OcrStatus.DONE,
        name: String? = "Świadectwo pracy",
        basis: SuggestedNameBasis? = SuggestedNameBasis.CONCRETE_TITLE,
        analysisType: String? = null,
        band: PrivacySafetyBand? = PrivacySafetyBand.HIGH
    ) = DocumentItem(
        id = 1L,
        fileName = "Scan.pdf",
        fileUri = "dpdf:1",
        thumbnailUri = null,
        createdAt = 0L,
        pageCount = 1,
        ocrStatus = status,
        suggestedName = name,
        suggestedNameBasis = basis,
        analysisType = analysisType,
        namingFinalPrivacyBand = band
    )
}
