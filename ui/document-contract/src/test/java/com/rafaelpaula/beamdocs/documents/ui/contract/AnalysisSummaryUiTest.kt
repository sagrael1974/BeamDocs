package com.rafaelpaula.beamdocs.documents.ui.contract

import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.documents.domain.intelligence.RecognitionThresholds
import com.rafaelpaula.beamdocs.documents.domain.model.OcrStatus
import com.rafaelpaula.beamdocs.documents.domain.naming.PrivacySafetyBand
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AnalysisSummaryUiTest {

    @Test
    fun `a stand-alone title is shown without a type summary but never auto-prefilled`() {
        val gate = AnalysisSummaryUi.buildSuggestionGate(
            ocrStatus = OcrStatus.DONE,
            confidence = null,
            hasAnalysisSummary = false,
            suggestedName = "Świadectwo pracy",
            currentName = "Scan",
            hasCategoryLabel = false,
            isStandaloneTitle = true
        )

        assertTrue(gate.showSmartSuggestion)
        assertFalse(gate.canAutoPrefill)
        assertFalse(gate.showFreeHint)
    }

    @Test
    fun `a stand-alone title stays hidden before OCR is done or when it is already the name`() {
        OcrStatus.entries.filter { it != OcrStatus.DONE }.forEach { status ->
            val gate = AnalysisSummaryUi.buildSuggestionGate(
                ocrStatus = status,
                confidence = null,
                hasAnalysisSummary = false,
                suggestedName = "Świadectwo pracy",
                currentName = "Scan",
                hasCategoryLabel = false,
                isStandaloneTitle = true
            )
            assertFalse(status.name, gate.showSmartSuggestion)
        }
        val sameName = AnalysisSummaryUi.buildSuggestionGate(
            ocrStatus = OcrStatus.DONE,
            confidence = null,
            hasAnalysisSummary = false,
            suggestedName = "Świadectwo pracy",
            currentName = "Świadectwo pracy",
            hasCategoryLabel = false,
            isStandaloneTitle = true
        )
        assertFalse(sameName.showSmartSuggestion)
    }

    @Test
    fun `hides summary below confidence threshold`() {
        val summary = AnalysisSummaryUi.buildSummary(
            confidence = 0.39f,
            issuer = "AOK",
            typeLabel = "insurance",
            date = "2026-05",
        )

        assertNull(summary)
    }

    @Test
    fun `uses possible prefix for medium confidence`() {
        val summary = AnalysisSummaryUi.buildSummary(
            confidence = RecognitionThresholds.MIN_VISIBLE_CONFIDENCE,
            issuer = "AOK",
            typeLabel = "insurance",
            date = "2026-05",
        )

        assertEquals(R.string.analysis_possible_prefix, summary?.prefixRes)
        assertEquals(listOf("AOK", "insurance", "2026-05"), summary?.parts)
    }

    @Test
    fun `uses detected prefix for high confidence`() {
        val summary = AnalysisSummaryUi.buildSummary(
            confidence = RecognitionThresholds.MIN_DETECTED_CONFIDENCE,
            issuer = "Energa",
            typeLabel = "invoice",
            date = "2026-05-14",
        )

        assertEquals(R.string.analysis_detected_prefix, summary?.prefixRes)
        assertEquals(listOf("Energa", "invoice", "2026-05-14"), summary?.parts)
    }

    @Test
    fun `skips missing issuer and unknown type`() {
        val summary = AnalysisSummaryUi.buildSummary(
            confidence = 0.8f,
            issuer = null,
            typeLabel = null,
            date = "2026-05-14",
        )

        assertEquals(listOf("2026-05-14"), summary?.parts)
    }

    @Test
    fun `suggestion gate hides low confidence smart suggestions`() {
        val gate = AnalysisSummaryUi.buildSuggestionGate(
            ocrStatus = OcrStatus.DONE,
            confidence = RecognitionThresholds.MIN_VISIBLE_CONFIDENCE - 0.01f,
            hasAnalysisSummary = false,
            suggestedName = "Invoice 2026",
            currentName = "Scan",
            hasCategoryLabel = true
        )

        assertFalse(gate.showSmartSuggestion)
        assertFalse(gate.canAutoPrefill)
        assertFalse(gate.showFreeHint)
    }

    @Test
    fun `recognition state maps low or ambiguous result to no strong suggestion`() {
        val state = AnalysisSummaryUi.buildRecognitionState(
            ocrStatus = OcrStatus.DONE,
            confidence = RecognitionThresholds.MIN_VISIBLE_CONFIDENCE - 0.01f,
            typeLabel = "invoice",
            hasUserFacingSmartSuggestion = false
        )

        assertEquals(SmartRecognitionUiState.NoStrongSuggestion, state)
    }

    @Test
    fun `recognition state exposes medium user facing suggestion`() {
        val state = AnalysisSummaryUi.buildRecognitionState(
            ocrStatus = OcrStatus.DONE,
            confidence = RecognitionThresholds.MIN_VISIBLE_CONFIDENCE,
            typeLabel = "invoice",
            hasUserFacingSmartSuggestion = true
        )

        assertEquals(
            SmartRecognitionUiState.Suggestion("invoice", SmartRecognitionUiStrength.MEDIUM),
            state
        )
    }

    @Test
    fun `recognition state exposes high user facing suggestion`() {
        val state = AnalysisSummaryUi.buildRecognitionState(
            ocrStatus = OcrStatus.DONE,
            confidence = RecognitionThresholds.MIN_DETECTED_CONFIDENCE,
            typeLabel = "invoice",
            hasUserFacingSmartSuggestion = true
        )

        assertEquals(
            SmartRecognitionUiState.Suggestion("invoice", SmartRecognitionUiStrength.HIGH),
            state
        )
    }

    @Test
    fun `recognition state stays hidden while OCR is not done`() {
        val state = AnalysisSummaryUi.buildRecognitionState(
            ocrStatus = OcrStatus.PROCESSING,
            confidence = RecognitionThresholds.MIN_DETECTED_CONFIDENCE,
            typeLabel = "invoice",
            hasUserFacingSmartSuggestion = true
        )

        assertNull(state)
    }

    @Test
    fun `suggestion gate allows visible medium suggestions but not auto prefill`() {
        val gate = AnalysisSummaryUi.buildSuggestionGate(
            ocrStatus = OcrStatus.DONE,
            confidence = RecognitionThresholds.MIN_VISIBLE_CONFIDENCE,
            hasAnalysisSummary = true,
            suggestedName = "Invoice 2026",
            currentName = "Scan",
            hasCategoryLabel = true
        )

        assertTrue(gate.showSmartSuggestion)
        assertFalse(gate.canAutoPrefill)
        assertTrue(gate.showFreeHint)
    }

    @Test
    fun `suggestion gate allows auto prefill only for detected confidence`() {
        val gate = AnalysisSummaryUi.buildSuggestionGate(
            ocrStatus = OcrStatus.DONE,
            confidence = RecognitionThresholds.MIN_DETECTED_CONFIDENCE,
            hasAnalysisSummary = true,
            suggestedName = "Invoice 2026",
            currentName = "Scan",
            hasCategoryLabel = true
        )

        assertTrue(gate.showSmartSuggestion)
        assertTrue(gate.canAutoPrefill)
    }

    @Test
    fun `suggestion gate hides suggestions while OCR is not done`() {
        val gate = AnalysisSummaryUi.buildSuggestionGate(
            ocrStatus = OcrStatus.PROCESSING,
            confidence = 0.95f,
            hasAnalysisSummary = true,
            suggestedName = "Invoice 2026",
            currentName = "Scan",
            hasCategoryLabel = true
        )

        assertFalse(gate.showSmartSuggestion)
        assertFalse(gate.canAutoPrefill)
        assertFalse(gate.showFreeHint)
    }

    @Test
    fun `name privacy state shows kept private for suppressed safe decision`() {
        val state = AnalysisSummaryUi.buildNamePrivacyState(
            ocrStatus = OcrStatus.DONE,
            finalPrivacyBand = PrivacySafetyBand.HIGH,
            suppressedFieldCount = 2,
            hasAnalysisSummary = true,
            hasVisibleSmartSuggestion = false,
            hasLearnedTitleProposal = false
        )

        assertEquals(SmartNamePrivacyUiState.KeptPrivate, state)
    }

    @Test
    fun `name privacy state stays hidden when actionable suggestion exists`() {
        val state = AnalysisSummaryUi.buildNamePrivacyState(
            ocrStatus = OcrStatus.DONE,
            finalPrivacyBand = PrivacySafetyBand.HIGH,
            suppressedFieldCount = 1,
            hasAnalysisSummary = true,
            hasVisibleSmartSuggestion = true,
            hasLearnedTitleProposal = false
        )

        assertNull(state)
    }

    @Test
    fun `name privacy state does not expose low privacy decision`() {
        val state = AnalysisSummaryUi.buildNamePrivacyState(
            ocrStatus = OcrStatus.DONE,
            finalPrivacyBand = PrivacySafetyBand.LOW,
            suppressedFieldCount = 1,
            hasAnalysisSummary = true,
            hasVisibleSmartSuggestion = false,
            hasLearnedTitleProposal = false
        )

        assertNull(state)
    }
}
