package com.rafaelpaula.beamdocs.backup.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.mockito.kotlin.mock

class AutoBackupManifestCodecTest {
    @Test
    fun merge_createsFirstMonthlyManifestWithRestoreSafeEntry() {
        val manifest = AutoBackupManifestCodec.merge(
            current = null,
            appVersion = "1.0.0",
            month = "2026-06",
            document = manifestDocument(
                documentId = 7L,
                relativePath = "Bills/Invoice_1000_7.pdf",
                backupFileName = "Invoice_1000_7.pdf"
            ),
            nowMillis = 1000L
        )
        val json = AutoBackupManifestCodec.build(manifest)

        assertTrue(json.contains("\"backupType\": \"auto\""))
        assertTrue(json.contains("\"month\": \"2026-06\""))
        assertTrue(json.contains("\"latestRestorableEntries\""))
        assertTrue(json.contains("\"relativePath\": \"Bills/Invoice_1000_7.pdf\""))
        assertFalse(json.contains("private OCR text"))
        assertFalse(json.contains("/private/path"))
    }

    @Test
    fun merge_updatesSameDocumentIdWithoutKeepingArchivalCopiesInManifest() {
        val first = AutoBackupManifestCodec.merge(
            current = null,
            appVersion = "1.0.0",
            month = "2026-06",
            document = manifestDocument(
                documentId = 7L,
                relativePath = "Bills/Invoice_1000_7.pdf",
                backupFileName = "Invoice_1000_7.pdf",
                backedUpAt = 1000L
            ),
            nowMillis = 1000L
        )

        val updated = AutoBackupManifestCodec.merge(
            current = first,
            appVersion = "1.0.0",
            month = "2026-06",
            document = manifestDocument(
                documentId = 7L,
                relativePath = "Bills/Invoice_2000_7.pdf",
                backupFileName = "Invoice_2000_7.pdf",
                backedUpAt = 2000L
            ),
            nowMillis = 2000L
        )

        assertEquals(1, updated.latestRestorableEntries.size)
        assertEquals("Bills/Invoice_2000_7.pdf", updated.latestRestorableEntries.single().relativePath)
    }

    @Test
    fun latestValid_ignoresNewerCorruptedManifest() {
        val older = AutoBackupManifestCodec.build(
            AutoBackupManifestCodec.merge(
                current = null,
                appVersion = "1.0.0",
                month = "2026-06",
                document = manifestDocument(documentId = 7L, backedUpAt = 1000L),
                nowMillis = 1000L
            )
        )
        val corruptedNewer = """
            {
              "schemaVersion": $BACKUP_SCHEMA_VERSION,
              "backupType": "auto",
              "month": "2026-06",
              "updatedAt": 2000,
              "latestRestorableEntries": [
            }
        """.trimIndent()

        val latest = AutoBackupManifestCodec.latestValid(listOf(older, corruptedNewer))

        assertNotNull(latest)
        assertEquals(1000L, latest!!.updatedAt)
        assertEquals(7L, latest.latestRestorableEntries.single().documentId)
    }

    @Test
    fun parse_roundTripsEscapedStrings() {
        val source = AutoBackupManifestCodec.merge(
            current = null,
            appVersion = "1.0.0",
            month = "2026-06",
            document = manifestDocument(
                documentId = 9L,
                folderName = "Bills \"June\"",
                relativePath = "Bills \"June\"/Invoice.pdf",
                backupFileName = "Invoice.pdf"
            ),
            nowMillis = 1000L
        )

        val parsed = AutoBackupManifestCodec.parse(AutoBackupManifestCodec.build(source))

        assertNotNull(parsed)
        assertEquals("Bills \"June\"", parsed!!.latestRestorableEntries.single().folderName)
        assertEquals("Bills \"June\"/Invoice.pdf", parsed.latestRestorableEntries.single().relativePath)
    }

    @Test
    fun backupSingleDocumentManifest_canBeParsedAndPreviewedByRestorePolicy() {
        val existingPdfUri = mock<android.net.Uri>()
        val exportedDocument = manifestDocument(
            documentId = 7L,
            relativePath = "Bills/Invoice_1000_7.pdf",
            backupFileName = "Invoice_1000_7.pdf",
            backedUpAt = 1000L
        )
        val writtenManifestJson = AutoBackupManifestCodec.build(
            AutoBackupManifestCodec.merge(
                current = null,
                appVersion = "1.0.0",
                month = "2026-06",
                document = exportedDocument,
                nowMillis = 1000L
            )
        )

        val restoredManifest = AutoBackupManifestCodec.parse(writtenManifestJson)
        val preview = AutoRestorePreviewPolicy.buildPreviewEntries(
            sourceLabel = "2026-06",
            expectedAutoMonth = "2026-06",
            entries = restoredManifest?.latestRestorableEntries.orEmpty(),
            resolvePdfUri = { path ->
                if (path == exportedDocument.relativePath) existingPdfUri else null
            }
        )

        assertNotNull(restoredManifest)
        assertEquals(1, restoredManifest!!.latestRestorableEntries.size)
        assertEquals(1, preview.validEntries.size)
        assertEquals(7L, preview.validEntries.single().manifestDocument.documentId)
    }

    private fun manifestDocument(
        documentId: Long,
        folderName: String? = "Bills",
        relativePath: String = "Bills/Invoice.pdf",
        backupFileName: String = "Invoice.pdf",
        backedUpAt: Long = 1000L
    ): BackupManifestDocument =
        BackupManifestDocument(
            documentId = documentId,
            folderId = 3L,
            folderName = folderName,
            relativePath = relativePath,
            backupFileName = backupFileName,
            mimeType = BACKUP_MIME_TYPE_PDF,
            byteSize = 123L,
            createdAt = 900L,
            backedUpAt = backedUpAt
        )
}
