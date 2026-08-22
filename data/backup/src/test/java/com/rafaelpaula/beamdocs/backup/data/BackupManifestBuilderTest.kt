package com.rafaelpaula.beamdocs.backup.data

import com.rafaelpaula.beamdocs.documents.domain.model.DocumentItem
import org.junit.Assert.assertEquals
import org.junit.Test

class BackupManifestBuilderTest {
    @Test
    fun build_includesRestoreReadyDocumentMetadataWithoutOcrText() {
        val snapshot = BackupSnapshot(
            sessionId = "20260602_120000_000",
            backupType = "manual",
            createdAt = 1000L,
            appVersion = "1.0.0",
            documents = listOf(
                DocumentItem(
                    id = 7L,
                    fileName = "Invoice.pdf",
                    fileUri = "/private/path/Invoice.pdf",
                    thumbnailUri = null,
                    createdAt = 900L,
                    pageCount = 1,
                    extractedText = "private OCR text",
                    folderId = 3L
                )
            ),
            folders = emptyList()
        )
        val manifest = BackupManifestBuilder.build(
            snapshot = snapshot,
            documents = listOf(
                BackupManifestDocument(
                    documentId = 7L,
                    folderId = 3L,
                    folderName = "Bills",
                    relativePath = "Bills/Invoice.pdf",
                    backupFileName = "Invoice.pdf",
                    mimeType = BACKUP_MIME_TYPE_PDF,
                    byteSize = 123L,
                    createdAt = 900L,
                    backedUpAt = 1100L
                )
            )
        )

        assertEquals(true, manifest.contains("\"schemaVersion\": $BACKUP_SCHEMA_VERSION"))
        assertEquals(true, manifest.contains("\"backupType\": \"manual\""))
        assertEquals(true, manifest.contains("\"documentId\": 7"))
        assertEquals(true, manifest.contains("\"relativePath\": \"Bills/Invoice.pdf\""))
        assertEquals(false, manifest.contains("private OCR text"))
        assertEquals(false, manifest.contains("/private/path"))
    }
}
