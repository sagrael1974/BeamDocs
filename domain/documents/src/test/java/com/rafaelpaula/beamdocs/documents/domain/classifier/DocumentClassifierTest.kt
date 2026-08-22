package com.rafaelpaula.beamdocs.documents.domain.classifier

import com.rafaelpaula.beamdocs.documents.domain.intelligence.DocumentType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DocumentClassifierTest {

    @Test
    fun `suggestName uses spaces between readable parts`() {
        val name = DocumentClassifier().suggestName(
            categoryKey = DocumentClassifier.KEY_RECEIPT,
            ocrText = "Biuro Obslugi Nieruchomosci\nBeleg\n07.05.2026"
        )

        assertFalse(name.contains("_"))
        assertTrue(name.contains(" "))
    }

    @Test
    fun `new intelligence types expose dedicated category keys`() {
        assertEquals(DocumentClassifier.KEY_INSURANCE, DocumentType.INSURANCE.categoryKey)
        assertEquals(DocumentClassifier.KEY_OFFICIAL_LETTER, DocumentType.OFFICIAL_LETTER.categoryKey)
        assertEquals(DocumentClassifier.KEY_CAR, DocumentType.CAR.categoryKey)
        assertEquals(DocumentClassifier.KEY_WORK, DocumentType.WORK.categoryKey)
    }
}
