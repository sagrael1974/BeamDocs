package com.rafaelpaula.beamdocs.documents.ui.intelligence

import com.rafaelpaula.beamdocs.R
import com.rafaelpaula.beamdocs.documents.domain.intelligence.RecognitionThresholds
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AnalysisSummaryUiTest {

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
}
