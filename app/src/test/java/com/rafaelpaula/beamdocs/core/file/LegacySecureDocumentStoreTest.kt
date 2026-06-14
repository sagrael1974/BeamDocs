package com.rafaelpaula.beamdocs.core.file

import android.net.Uri
import com.rafaelpaula.beamdocs.core.privacy.OperationalUri
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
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

    @Test
    fun `plaintext compatibility exposes readable existing files`() {
        val file = kotlin.io.path.createTempFile(suffix = ".pdf").toFile()
        try {
            assertEquals(file.absolutePath, store.securePdf(file.absolutePath))
            assertEquals(
                file.absolutePath,
                store.withReadablePdf(file.absolutePath, ReadablePdfPurpose.VALIDATION) { it.absolutePath }
            )
            assertFalse(store.isSecurePath(file.absolutePath))
            assertEquals(true, store.exists(file.absolutePath))
        } finally {
            file.delete()
        }
    }

    @Test
    fun `plaintext compatibility rejects missing files`() {
        assertNull(store.securePdf("missing.pdf"))
        assertNull(store.withReadablePdf("missing.pdf", ReadablePdfPurpose.VALIDATION) { it })
        assertFalse(store.exists("missing.pdf"))
    }
}
