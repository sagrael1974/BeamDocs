package com.rafaelpaula.beamdocs.documents.ui.contract

import com.rafaelpaula.beamdocs.documents.domain.model.DocumentItem
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentNameSource
import com.rafaelpaula.beamdocs.documents.domain.model.OcrStatus
import com.rafaelpaula.beamdocs.documents.domain.naming.PrivacySafetyBand
import java.time.LocalDate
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

    @Test
    fun `a user name is shared as the stored name without its extension`() {
        val shareable = document(fileName = "QA-a.pdf").toShareableDocument()

        assertEquals("QA-a", shareable?.displayName)
    }

    @Test
    fun `a lowercase stored name is shared with the capital letter the list shows`() {
        listOf(DocumentNameSource.USER, DocumentNameSource.SMART_APPLIED, DocumentNameSource.GENERATED)
            .forEach { source ->
                val shareable = document(fileName = "bilet.pdf").copy(nameSource = source).toShareableDocument()

                assertEquals(source.name, "Bilet", shareable?.displayName)
            }
    }

    @Test
    fun `a generated name with an unaccepted Smart suggestion is shared under the stored name`() {
        val shareable = smartDocument().toShareableDocument()

        assertEquals("Scan 2026-09-24", shareable?.displayName)
    }

    @Test
    fun `the detail mapper shares under the same stored name`() {
        val detail = smartDocument().toDetailUiModel(today = LocalDate.now())

        assertEquals("Scan 2026-09-24", detail.toDomainForShare().toShareableDocument()?.displayName)
    }

    private fun smartDocument() = document(fileName = "Scan_2026-09-24.pdf").copy(
        nameSource = DocumentNameSource.GENERATED,
        suggestedName = "Allegro · Faktura",
        ocrStatus = OcrStatus.DONE,
        analysisConfidence = 0.9f,
        namingFinalPrivacyBand = PrivacySafetyBand.HIGH
    )

    private fun document(
        fileUri: String = "pdf:11111111-1111-4111-8111-111111111111",
        pdfPath: String? = "/data/documents/scan.pdf",
        fileName: String = "scan.pdf"
    ) = DocumentItem(
        id = 7L,
        fileName = fileName,
        fileUri = fileUri,
        thumbnailUri = null,
        createdAt = 0L,
        pageCount = 1,
        pdfPath = pdfPath
    )
}
