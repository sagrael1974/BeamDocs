package com.rafaelpaula.beamdocs.documents.domain.intelligence

import org.junit.Assert.assertEquals
import org.junit.Test

class CorrectionMemoryKeyNormalizerTest {

    @Test
    fun `normalizeIssuer - trims and uppercases`() {
        assertEquals("GOOG", CorrectionMemoryKeyNormalizer.normalizeIssuer(" goog "))
    }

    @Test
    fun `normalizeIssuer - removes diacritics`() {
        assertEquals("LODZ", CorrectionMemoryKeyNormalizer.normalizeIssuer("Łódź"))
    }

    @Test
    fun `normalizeIssuer - removes common suffixes`() {
        assertEquals("ORANGE", CorrectionMemoryKeyNormalizer.normalizeIssuer("Orange sp. z o.o."))
        assertEquals("ORANGE", CorrectionMemoryKeyNormalizer.normalizeIssuer("Orange SP Z O O"))
        assertEquals("APPLE", CorrectionMemoryKeyNormalizer.normalizeIssuer("Apple S.A."))
        assertEquals("MBANK", CorrectionMemoryKeyNormalizer.normalizeIssuer("mBank S.A."))
    }

    @Test
    fun `normalizeIssuer - handles special aliases`() {
        assertEquals("BNP PARIBAS", CorrectionMemoryKeyNormalizer.normalizeIssuer("BNP PARIBAS BANK POLSKA S.A."))
        assertEquals("PANDA MED", CorrectionMemoryKeyNormalizer.normalizeIssuer("Panda Med sp. z o.o."))
    }

    @Test
    fun `normalizeIssuer - returns NO_ISSUER_KEY for empty or blank`() {
        assertEquals(NO_ISSUER_KEY, CorrectionMemoryKeyNormalizer.normalizeIssuer(""))
        assertEquals(NO_ISSUER_KEY, CorrectionMemoryKeyNormalizer.normalizeIssuer("   "))
        assertEquals(NO_ISSUER_KEY, CorrectionMemoryKeyNormalizer.normalizeIssuer(null))
    }

    @Test
    fun `normalizeIssuer - removes special characters`() {
        assertEquals("XYZ 123", CorrectionMemoryKeyNormalizer.normalizeIssuer("XYZ-123!"))
    }

    @Test
    fun `normalizeIssuer - person like issuer returns no issuer key`() {
        assertEquals(NO_ISSUER_KEY, CorrectionMemoryKeyNormalizer.normalizeIssuer("Jan Kowalski"))
    }

    @Test
    fun `normalizeTitlePattern - strips dates amounts and generic words`() {
        assertEquals(
            "ACME",
            CorrectionMemoryKeyNormalizer.normalizeTitlePattern("Invoice ACME 2026-05-10 123,45 EUR")
        )
    }

    @Test
    fun `normalizeTitlePattern - person like title is not persisted`() {
        assertEquals(NO_TITLE_KEY, CorrectionMemoryKeyNormalizer.normalizeTitlePattern("Jan Kowalski"))
    }

    @Test
    fun `normalizeTitlePattern - keeps safe document title with institution token`() {
        assertEquals("MANDAT ZTM", CorrectionMemoryKeyNormalizer.normalizeTitlePattern("Mandat ZTM"))
        assertEquals("FAKTURA IKEA", CorrectionMemoryKeyNormalizer.normalizeTitlePattern("Faktura IKEA"))
        assertEquals("RACHUNEK AOK", CorrectionMemoryKeyNormalizer.normalizeTitlePattern("Rachunek AOK"))
    }

    @Test
    fun `normalizeTitlePattern - keeps person guard ahead of document token`() {
        assertEquals(NO_TITLE_KEY, CorrectionMemoryKeyNormalizer.normalizeTitlePattern("Anna Nowak"))
        assertEquals(NO_TITLE_KEY, CorrectionMemoryKeyNormalizer.normalizeTitlePattern("Mandat Jan Kowalski"))
    }
}
