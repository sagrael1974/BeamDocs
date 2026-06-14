package com.rafaelpaula.beamdocs.documents.domain.intelligence

import org.junit.Assert.assertEquals
import org.junit.Test

class CorrectionMemoryTitlePatternPolicyTest {

    @Test
    fun `targetKeyForTitle normalizes generic title variants consistently`() {
        val expected = "TITLE_PATTERN_V1|FAKTURA|DATE"

        assertEquals(expected, CorrectionMemoryTitlePatternPolicy.targetKeyForTitle("faktura"))
        assertEquals(expected, CorrectionMemoryTitlePatternPolicy.targetKeyForTitle("Faktura"))
        assertEquals(expected, CorrectionMemoryTitlePatternPolicy.targetKeyForTitle("FAKTURA"))
        assertEquals(expected, CorrectionMemoryTitlePatternPolicy.targetKeyForTitle(" fąktura  "))
    }

    @Test
    fun `targetKeyForTitle only adds date token to allowlisted generic titles`() {
        assertEquals(
            "TITLE_PATTERN_V1|MANDAT|DATE",
            CorrectionMemoryTitlePatternPolicy.targetKeyForTitle("Mandat")
        )
        assertEquals(
            "TITLE_PATTERN_V1|KONTOAUSZUG|MONTH_YEAR",
            CorrectionMemoryTitlePatternPolicy.targetKeyForTitle("Kontoauszug")
        )
        assertEquals(
            "JAN",
            CorrectionMemoryTitlePatternPolicy.targetKeyForTitle("Umowa Jan")
        )
    }

    @Test
    fun `targetKeyForTitle does not add token to complete manual names`() {
        assertEquals("FAKTURA IKEA", CorrectionMemoryTitlePatternPolicy.targetKeyForTitle("Faktura IKEA 2026-06"))
        assertEquals(NO_TITLE_KEY, CorrectionMemoryTitlePatternPolicy.targetKeyForTitle("Faktura 12345"))
        assertEquals(NO_TITLE_KEY, CorrectionMemoryTitlePatternPolicy.targetKeyForTitle("AOK Schreiben 12.05.2026"))
    }

    @Test
    fun `suggestedTitleForTargetKey uses best title date without storing stale learned date`() {
        assertEquals(
            "Mandat 2026-06-01",
            CorrectionMemoryTitlePatternPolicy.suggestedTitleForTargetKey(
                targetKey = "TITLE_PATTERN_V1|MANDAT|DATE",
                analysisDate = "2026-06-01",
                createdAtMillis = 0L
            )
        )
        assertEquals(
            "Kontoauszug 2026-05",
            CorrectionMemoryTitlePatternPolicy.suggestedTitleForTargetKey(
                targetKey = "TITLE_PATTERN_V1|KONTOAUSZUG|MONTH_YEAR",
                analysisDate = "2026-05",
                createdAtMillis = 0L
            )
        )
    }

    @Test
    fun `userVisibleTitleForTargetKey omits shadow date pattern date`() {
        assertEquals(
            "Mandat",
            CorrectionMemoryTitlePatternPolicy.userVisibleTitleForTargetKey("TITLE_PATTERN_V1|MANDAT|DATE")
        )
        assertEquals(
            "Kontoauszug",
            CorrectionMemoryTitlePatternPolicy.userVisibleTitleForTargetKey("TITLE_PATTERN_V1|KONTOAUSZUG|MONTH_YEAR")
        )
    }

    @Test
    fun `suggestedTitleForTargetKey keeps known institution acronyms`() {
        assertEquals(
            "Mandat ZTM",
            CorrectionMemoryTitlePatternPolicy.suggestedTitleForTargetKey(
                targetKey = "MANDAT ZTM",
                analysisDate = null,
                createdAtMillis = null
            )
        )
    }
}
