package com.rafaelpaula.beamdocs.documents.data.local

import com.rafaelpaula.beamdocs.documents.domain.model.DocumentItem
import com.rafaelpaula.beamdocs.documents.domain.model.OcrStatus
import org.junit.Assert.assertEquals
import org.junit.Test

class DocumentMappersTest {

    @Test
    fun `entity to domain preserves analysis fields`() {
        val entity = DocumentEntity(
            id = 42L,
            fileName = "Invoice.pdf",
            fileUri = "/docs/Invoice.pdf",
            thumbnailUri = "/thumbs/Invoice.jpg",
            createdAt = 123L,
            pageCount = 2,
            extractedText = "OCR",
            ocrStatus = OcrStatus.DONE,
            folderId = 7L,
            category = "invoice",
            suggestedName = "Energa Invoice 2026-05",
            requiresSignature = true,
            signatureSourceDocumentId = 9L,
            sourceType = "scan",
            analysisType = "INVOICE",
            analysisIssuer = "Energa",
            analysisDate = "2026-05",
            analysisConfidence = 0.91f
        )

        val item = entity.toDomain()

        assertEquals("INVOICE", item.analysisType)
        assertEquals("Energa", item.analysisIssuer)
        assertEquals("2026-05", item.analysisDate)
        assertEquals(0.91f, item.analysisConfidence)
    }

    @Test
    fun `domain to entity preserves analysis fields`() {
        val item = DocumentItem(
            id = 42L,
            fileName = "Insurance.pdf",
            fileUri = "/docs/Insurance.pdf",
            thumbnailUri = "/thumbs/Insurance.jpg",
            createdAt = 123L,
            pageCount = 1,
            extractedText = "OCR",
            ocrStatus = OcrStatus.DONE,
            folderId = null,
            category = "other",
            suggestedName = "AOK Insurance 2026-05",
            requiresSignature = false,
            signatureSourceDocumentId = null,
            sourceType = "import",
            analysisType = "INSURANCE",
            analysisIssuer = "AOK",
            analysisDate = "2026-05",
            analysisConfidence = 0.72f
        )

        val entity = item.toEntity()

        assertEquals("INSURANCE", entity.analysisType)
        assertEquals("AOK", entity.analysisIssuer)
        assertEquals("2026-05", entity.analysisDate)
        assertEquals(0.72f, entity.analysisConfidence)
    }
}
