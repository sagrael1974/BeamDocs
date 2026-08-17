package com.rafaelpaula.beamdocs.documents.ui.contract

import com.rafaelpaula.beamdocs.documents.domain.model.DocumentItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DocumentShareMappingTest {

    @Test
    fun `shares the resolved artifact path, not the stored column`() {
        val legacy = document(
            fileUri = "/data/documents/scan.pdf",
            pdfPath = "/data/documents/scan.pdf"
        )
        val registered = document(
            fileUri = "pdf:11111111-1111-4111-8111-111111111111",
            pdfPath = "/data/documents/scan.pdf"
        )

        val fromLegacy = legacy.toShareableDocument()
        val fromRegistered = registered.toShareableDocument()

        assertEquals(fromLegacy, fromRegistered)
        assertEquals("/data/documents/scan.pdf", fromRegistered?.pdfPath)
    }

    @Test
    fun `a document without a resolved path has nothing to share`() {
        val unresolved = document(
            fileUri = "pdf:11111111-1111-4111-8111-111111111111",
            pdfPath = null
        )

        assertNull(unresolved.toShareableDocument())
    }

    @Test
    fun `a list row is never shareable on its own`() {
        // List mappings leave pdfPath unresolved on purpose (slice 4C-3), so the share paths have
        // to re-read the row instead of handing the column value to FileProvider.
        val listRow = document(fileUri = "/data/documents/scan.pdf", pdfPath = null)

        assertNull(listRow.toShareableDocument())
    }

    private fun document(fileUri: String, pdfPath: String?) = DocumentItem(
        id = 7L,
        fileName = "scan.pdf",
        fileUri = fileUri,
        thumbnailUri = null,
        createdAt = 0L,
        pageCount = 1,
        pdfPath = pdfPath
    )
}
