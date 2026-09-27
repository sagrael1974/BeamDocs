package com.rafaelpaula.beamdocs.documents.domain.intelligence.components

import com.rafaelpaula.beamdocs.documents.domain.intelligence.DocumentType
import org.junit.Assert.assertEquals
import org.junit.Test

/** Type labels are user-visible names, so they keep the language's own spelling. */
class DocumentTypeNamesTest {

    @Test
    fun `polish labels keep diacritics`() {
        assertEquals("Opłaty mieszkaniowe", DocumentTypeNames.forLanguage(DocumentType.HOUSING_FEES, "pl"))
    }

    @Test
    fun `french labels keep diacritics`() {
        assertEquals("Impôt", DocumentTypeNames.forLanguage(DocumentType.TAX, "fr"))
        assertEquals("Médical", DocumentTypeNames.forLanguage(DocumentType.MEDICAL, "fr"))
    }

    @Test
    fun `spanish and portuguese medical labels keep the accent while italian has none`() {
        assertEquals("Médico", DocumentTypeNames.forLanguage(DocumentType.MEDICAL, "es"))
        assertEquals("Médico", DocumentTypeNames.forLanguage(DocumentType.MEDICAL, "pt"))
        assertEquals("Medico", DocumentTypeNames.forLanguage(DocumentType.MEDICAL, "it"))
    }
}
