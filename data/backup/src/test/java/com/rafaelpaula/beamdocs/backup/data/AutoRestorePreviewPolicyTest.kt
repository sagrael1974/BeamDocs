package com.rafaelpaula.beamdocs.backup.data

import android.net.Uri
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import org.mockito.kotlin.mock

class AutoRestorePreviewPolicyTest {
    @Test
    fun normalizeRelativePath_acceptsOnlyMonthRelativePdfPaths() {
        assertEquals(
            "Bills/Invoice.pdf",
            AutoRestorePreviewPolicy.normalizeRelativePath("Bills\\Invoice.pdf")
        )
        assertNull(AutoRestorePreviewPolicy.normalizeRelativePath("../Invoice.pdf"))
        assertNull(AutoRestorePreviewPolicy.normalizeRelativePath("/Bills/Invoice.pdf"))
        assertNull(AutoRestorePreviewPolicy.normalizeRelativePath("Bills/Invoice.txt"))
        assertNull(AutoRestorePreviewPolicy.normalizeRelativePath("Bills//Invoice.pdf"))
    }

    @Test
    fun buildPreviewEntries_countsValidMissingInvalidAndConflicts() {
        val existingPdfUri = mock<Uri>()
        val manifest = AutoBackupManifest(
            appVersion = "1.0.0",
            month = "2026-06",
            createdAt = 1000L,
            updatedAt = 2000L,
            latestRestorableEntries = listOf(
                manifestDocument(documentId = 1L, relativePath = "Bills/A.pdf"),
                manifestDocument(documentId = 2L, relativePath = "Bills/Missing.pdf"),
                manifestDocument(documentId = 3L, relativePath = "Bills/A.pdf"),
                manifestDocument(documentId = 4L, relativePath = "../Bad.pdf"),
                manifestDocument(documentId = 5L, relativePath = "Bills/Text.pdf", mimeType = "text/plain")
            )
        )

        val preview = AutoRestorePreviewPolicy.buildPreviewEntries(
            sourceLabel = "2026-06",
            expectedAutoMonth = "2026-06",
            entries = manifest.latestRestorableEntries,
            resolvePdfUri = { path -> if (path == "Bills/A.pdf") existingPdfUri else null }
        )

        assertEquals(1, preview.validEntries.size)
        assertEquals(1, preview.missingCount)
        assertEquals(2, preview.invalidCount)
        assertEquals(1, preview.conflictCount)
        assertEquals(1L, preview.validEntries.single().manifestDocument.documentId)
    }

    @Test
    fun buildPreviewEntries_rejectsManifestWithMismatchedMonth() {
        val preview = AutoRestorePreviewPolicy.buildPreviewEntries(
            sourceLabel = "2026-06",
            expectedAutoMonth = "2026-07",
            entries = AutoBackupManifest(
                appVersion = "1.0.0",
                month = "2026-06",
                createdAt = 1000L,
                updatedAt = 2000L,
                latestRestorableEntries = listOf(manifestDocument(documentId = 1L))
            ).latestRestorableEntries,
            resolvePdfUri = { mock<Uri>() }
        )

        assertEquals(0, preview.validEntries.size)
        assertEquals(1, preview.invalidCount)
    }

    @Test
    fun buildPreviewEntries_keepsFolderMetadataForValidEntries() {
        val preview = AutoRestorePreviewPolicy.buildPreviewEntries(
            sourceLabel = "2026-06",
            expectedAutoMonth = "2026-06",
            entries = AutoBackupManifest(
                appVersion = "1.0.0",
                month = "2026-06",
                createdAt = 1000L,
                updatedAt = 2000L,
                latestRestorableEntries = listOf(
                    manifestDocument(documentId = 1L, folderName = "Taxes")
                )
            ).latestRestorableEntries,
            resolvePdfUri = { mock<Uri>() }
        )

        assertNotNull(preview.validEntries.single().pdfUri)
        assertEquals("Taxes", preview.validEntries.single().manifestDocument.folderName)
    }

    private fun manifestDocument(
        documentId: Long,
        folderName: String? = "Bills",
        relativePath: String = "Bills/Invoice.pdf",
        mimeType: String = BACKUP_MIME_TYPE_PDF
    ): BackupManifestDocument =
        BackupManifestDocument(
            documentId = documentId,
            folderId = 3L,
            folderName = folderName,
            relativePath = relativePath,
            backupFileName = relativePath.substringAfterLast('/'),
            mimeType = mimeType,
            byteSize = 123L,
            createdAt = 900L,
            backedUpAt = 1000L
        )
}
