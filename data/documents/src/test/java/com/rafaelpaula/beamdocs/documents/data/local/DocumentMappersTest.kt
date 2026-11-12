package com.rafaelpaula.beamdocs.documents.data.local

import com.rafaelpaula.beamdocs.documents.domain.model.DocumentItem
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentNameSource
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentTypeSource
import com.rafaelpaula.beamdocs.documents.domain.model.OcrStatus
import org.junit.Assert.assertEquals
import org.junit.Test

class DocumentMappersTest {

    @Test
    fun `entity to domain preserves analysis fields`() {
        val entity = DocumentEntity(
            id = 42L,
            fileName = "Invoice.pdf",
            nameSource = DocumentNameSource.SMART_APPLIED,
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
            analysisConfidence = 0.91f,
            analysisSignalFingerprint = "fingerprint-v1",
            isFavorite = true
        )

        val item = entity.toDomain()

        assertEquals("/thumbs/Invoice.jpg", item.thumbnailRef)
        assertEquals("/thumbs/Invoice.jpg", item.thumbnailUri)
        assertEquals(DocumentNameSource.SMART_APPLIED, item.nameSource)
        assertEquals("INVOICE", item.analysisType)
        assertEquals("Energa", item.analysisIssuer)
        assertEquals("2026-05", item.analysisDate)
        assertEquals(0.91f, item.analysisConfidence)
        assertEquals("fingerprint-v1", item.analysisSignalFingerprint)
        assertEquals(true, item.isFavorite)
    }

    @Test
    fun `entity to domain carries the revision number Detail offers the original by`() {
        val entity = DocumentEntity(
            id = 42L,
            fileName = "Form.pdf",
            fileUri = "/docs/Form.pdf",
            thumbnailUri = null,
            createdAt = 123L,
            pageCount = 1
        )

        assertEquals(0L, entity.toDomain().revision)
        assertEquals(3L, entity.copy(revisionNumber = 3).toDomain().revision)
    }

    @Test
    fun `domain to entity preserves analysis fields`() {
        val item = DocumentItem(
            id = 42L,
            fileName = "Insurance.pdf",
            nameSource = DocumentNameSource.GENERATED,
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
            sourceType = "import",
            analysisType = "INSURANCE",
            analysisIssuer = "AOK",
            analysisDate = "2026-05",
            analysisConfidence = 0.72f,
            analysisSignalFingerprint = "fingerprint-v2",
            isFavorite = true
        )

        val entity = item.toEntity(fileRef = "/docs/Insurance.pdf")

        assertEquals("/thumbs/Insurance.jpg", entity.thumbnailUri)
        assertEquals(DocumentNameSource.GENERATED, entity.nameSource)
        assertEquals("INSURANCE", entity.analysisType)
        assertEquals("AOK", entity.analysisIssuer)
        assertEquals("2026-05", entity.analysisDate)
        assertEquals(0.72f, entity.analysisConfidence)
        assertEquals("fingerprint-v2", entity.analysisSignalFingerprint)
        assertEquals(true, entity.isFavorite)
    }

    /** BK2a: the export reads provenance through the domain model; a round trip never resets it. */
    @Test
    fun `type provenance survives entity to domain and back`() {
        val manual = DocumentEntity(
            id = 42L,
            fileName = "Form.pdf",
            fileUri = "dpdf:00000000-0000-4000-8000-000000000001",
            thumbnailUri = null,
            createdAt = 123L,
            pageCount = 1,
            analysisType = "INVOICE",
            category = "invoices",
            typeSource = DocumentTypeSource.USER
        )

        assertEquals(DocumentTypeSource.USER, manual.toDomain().typeSource)
        assertEquals(DocumentTypeSource.USER, manual.toDomain().toEntity(manual.fileUri).typeSource)
        assertEquals(DocumentTypeSource.AUTO, manual.copy(typeSource = DocumentTypeSource.AUTO).toDomain().typeSource)
    }

    @Test
    fun `domain to entity falls back to thumbnail ref when display uri is absent`() {
        val item = DocumentItem(
            id = 42L,
            fileName = "Insurance.pdf",
            nameSource = DocumentNameSource.GENERATED,
            fileUri = "/docs/Insurance.pdf",
            thumbnailUri = null,
            thumbnailRef = "/secure/Insurance.bdthumb",
            createdAt = 123L,
            pageCount = 1
        )

        val entity = item.toEntity(fileRef = "/docs/Insurance.pdf")

        assertEquals("/secure/Insurance.bdthumb", entity.thumbnailUri)
    }
}
