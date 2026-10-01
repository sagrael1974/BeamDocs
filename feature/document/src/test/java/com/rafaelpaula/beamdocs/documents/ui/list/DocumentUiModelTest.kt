package com.rafaelpaula.beamdocs.documents.ui.list

import com.rafaelpaula.beamdocs.documents.domain.model.DocumentItem
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentNameSource
import com.rafaelpaula.beamdocs.documents.domain.model.OcrStatus
import com.rafaelpaula.beamdocs.documents.domain.naming.PrivacySafetyBand
import com.rafaelpaula.beamdocs.documents.ui.contract.toDetailUiModel
import java.nio.file.Files
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DocumentUiModelTest {
    @Test
    fun `toUiModel does not derive formatted size from filesystem`() {
        val pdf = Files.createTempFile("beamdocs-size-mapping", ".pdf").toFile()
        pdf.writeBytes(ByteArray(2048))

        val uiModel = DocumentItem(
            id = 1L,
            fileName = "Invoice.pdf",
            fileUri = pdf.absolutePath,
            thumbnailUri = null,
            createdAt = 0L,
            pageCount = 1,
            isFavorite = true
        ).toUiModel()

        assertEquals("", uiModel.formattedSize)
        assertEquals(true, uiModel.isFavorite)
    }

    @Test
    fun `toUiModel keeps the stored name as list title despite a safe suggestion`() {
        val uiModel = DocumentItem(
            id = 1L,
            fileName = "Scan 2026-07-05.pdf",
            fileUri = "/tmp/document.pdf",
            thumbnailUri = null,
            createdAt = 0L,
            pageCount = 1,
            ocrStatus = OcrStatus.DONE,
            suggestedName = "Faktura 2026-07-05",
            analysisConfidence = 0.7f,
            namingFinalPrivacyBand = PrivacySafetyBand.HIGH,
            nameSource = DocumentNameSource.GENERATED
        ).toUiModel()

        assertEquals("Scan 2026-07-05", uiModel.displayName)
        assertEquals("Scan 2026-07-05", uiModel.listTitle)
    }

    @Test
    fun `toUiModel formats a valid document date only`() {
        val uiModel = DocumentItem(
            id = 1L,
            fileName = "Invoice.pdf",
            fileUri = "/tmp/document.pdf",
            thumbnailUri = null,
            createdAt = 0L,
            pageCount = 1,
            analysisDate = "2026-05-26"
        ).toUiModel()

        assertNotNull(uiModel.formattedDocumentDate)
        assertTrue(uiModel.formattedDocumentDate.orEmpty().startsWith("26."))
    }

    @Test
    fun `signed status agrees between list and detail for the same document row`() {
        val signed = signedCopyCandidate(
            fileName = "Contract - signed.pdf",
            signatureSourceDocumentId = 42L
        )
        // A name that merely looks signed: an import or a manual rename. Detail
        // used to trust the name and disagree with the list; both must now read
        // the foreign key only.
        val namedLikeSigned = signedCopyCandidate(
            fileName = "Contract - signed.pdf",
            signatureSourceDocumentId = null
        )
        val plain = signedCopyCandidate(
            fileName = "Contract.pdf",
            signatureSourceDocumentId = null
        )

        listOf(signed, namedLikeSigned, plain).forEach { document ->
            assertEquals(
                "signed status must match for ${document.fileName}",
                document.toUiModel().isSignedCopy,
                document.toDetailUiModel().isSignedCopy
            )
        }

        assertEquals(true, signed.toUiModel().isSignedCopy)
        assertEquals(false, namedLikeSigned.toUiModel().isSignedCopy)
        assertEquals(false, plain.toUiModel().isSignedCopy)
    }

    private fun signedCopyCandidate(
        fileName: String,
        signatureSourceDocumentId: Long?
    ) = DocumentItem(
        id = 1L,
        fileName = fileName,
        fileUri = "/tmp/document.pdf",
        thumbnailUri = null,
        createdAt = 0L,
        pageCount = 1,
        signatureSourceDocumentId = signatureSourceDocumentId
    )
}
