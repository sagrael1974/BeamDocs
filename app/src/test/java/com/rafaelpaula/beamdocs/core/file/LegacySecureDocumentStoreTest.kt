package com.rafaelpaula.beamdocs.core.file

import android.net.Uri
import com.rafaelpaula.beamdocs.core.privacy.OperationalUri
import org.junit.Assert.assertEquals
import org.junit.Test
import org.mockito.kotlin.mock
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever
import java.io.File

class LegacySecureDocumentStoreTest {
    private val pdfFileManager: PdfFileManager = mock()
    private val store = LegacySecureDocumentStore(pdfFileManager)

    @Test
    fun `save pdf delegates to existing pdf manager`() {
        val uri: Uri = mock()
        val source = OperationalUri.from(uri)
        whenever(pdfFileManager.savePdf(uri, "scan.pdf")).thenReturn("/private/scan.pdf")

        assertEquals("/private/scan.pdf", store.savePdf(source, "scan.pdf"))
    }

    @Test
    fun `artifact operations delegate to existing pdf manager`() {
        val file = File("scan.pdf")
        whenever(pdfFileManager.createDocumentFile("scan.pdf")).thenReturn(file)
        whenever(pdfFileManager.generateThumbnail("/private/scan.pdf")).thenReturn("/private/scan.jpg")
        whenever(pdfFileManager.renameFile("/private/scan.pdf", "new.pdf")).thenReturn("/private/new.pdf")

        assertEquals(file, store.createDocumentFile("scan.pdf"))
        assertEquals("/private/scan.jpg", store.generateThumbnail("/private/scan.pdf"))
        assertEquals("/private/new.pdf", store.renamePdf("/private/scan.pdf", "new.pdf"))
        store.deleteArtifact("/private/scan.pdf")

        verify(pdfFileManager).deleteFile("/private/scan.pdf")
    }
}
