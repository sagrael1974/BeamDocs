package com.rafaelpaula.beamdocs.documents.domain.intelligence.components

import com.rafaelpaula.beamdocs.documents.domain.intelligence.ConfidenceBreakdown
import com.rafaelpaula.beamdocs.documents.domain.intelligence.DocumentEntities
import com.rafaelpaula.beamdocs.documents.domain.intelligence.DocumentType
import org.junit.Assert.assertEquals
import org.junit.Test

class DocumentNameGeneratorTest {

    private val generator = DocumentNameGenerator()

    @Test
    fun `should generate high confidence invoice name`() {
        val entities = DocumentEntities(
            issuer = "Apple",
            date = "2026-05-14",
            documentNumber = "FV-123"
        )
        val confidence = ConfidenceBreakdown(0.9f, 0.9f, 0.9f, 0.9f, 0.9f, 0f)
        
        val name = generator.generate(DocumentType.INVOICE, entities, confidence, 0L)
        assertEquals("Apple Invoice 2026-05-14 FV-123", name)
    }

    @Test
    fun `should fallback for low confidence`() {
        val entities = DocumentEntities(date = "2026-05-14")
        val confidence = ConfidenceBreakdown(0.1f, 0f, 0f, 0f, 0f, 0f)
        
        val name = generator.generate(DocumentType.OTHER, entities, confidence, 0L)
        assertEquals("Document 2026-05-14", name)
    }
}
