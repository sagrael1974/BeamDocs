package com.rafaelpaula.beamdocs.documents.domain.classifier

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
}
