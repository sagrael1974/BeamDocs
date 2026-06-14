package com.rafaelpaula.beamdocs.core.file

import android.content.Context
import com.rafaelpaula.beamdocs.core.privacy.OperationalUri
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentItem
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.mockito.kotlin.mock
import org.mockito.kotlin.whenever
import java.io.File
import java.nio.file.Files

class ShareManagerTest {
    private lateinit var context: Context
    private lateinit var filesDir: File
    private lateinit var externalFilesDir: File
    private lateinit var shareManager: ShareManager

    @Before
    fun setUp() {
        val root = Files.createTempDirectory("beamdocs-share-test").toFile()
        filesDir = File(root, "files").also { it.mkdirs() }
        externalFilesDir = File(root, "external").also { it.mkdirs() }
        context = mock {
            on { packageName }.thenReturn("com.rafaelpaula.beamdocs")
            on { filesDir }.thenReturn(this@ShareManagerTest.filesDir)
            on { cacheDir }.thenReturn(File(this@ShareManagerTest.filesDir.parentFile, "cache").also { it.mkdirs() })
        }
        whenever(context.getExternalFilesDir(null)).thenReturn(externalFilesDir)
        shareManager = ShareManager(context, PlaintextTestDocumentStore)
    }

    @Test
    fun `share rejects thumbnail files even when they are readable`() {
        val thumbnail = File(filesDir, "Thumbnails/page.jpg").also {
            it.parentFile?.mkdirs()
            it.writeText("thumbnail")
        }

        assertNull(shareManager.buildShareIntent(document(thumbnail)))
    }

    @Test
    fun `share rejects pdf outside configured document roots`() {
        val outsidePdf = File(filesDir.parentFile, "outside.pdf").also {
            it.writeText("%PDF")
        }

        assertNull(shareManager.buildShareIntent(document(outsidePdf)))
    }

    @Test
    fun `share rejects non pdf inside documents root`() {
        val textFile = File(filesDir, "Documents/not-a-pdf.txt").also {
            it.parentFile?.mkdirs()
            it.writeText("not pdf")
        }

        assertNull(shareManager.buildShareIntent(document(textFile)))
    }

    private fun document(file: File): DocumentItem =
        DocumentItem(
            id = 42L,
            fileName = file.name,
            fileUri = file.absolutePath,
            thumbnailUri = null,
            createdAt = 0L,
            pageCount = 1
        )

    private object PlaintextTestDocumentStore : SecureDocumentStore {
        override fun savePdf(sourceUri: OperationalUri, fileName: String): String? = null
        override fun securePdf(plainPdfPath: String): String? = plainPdfPath
        override fun <T> withReadablePdf(
            pdfPath: String,
            purpose: ReadablePdfPurpose,
            block: (File) -> T
        ): T? = File(pdfPath).let(block)
        override suspend fun <T> withReadablePdfSuspending(
            pdfPath: String,
            purpose: ReadablePdfPurpose,
            block: suspend (File) -> T
        ): T? = block(File(pdfPath))
        override fun createShareablePdfCopy(pdfPath: String, purpose: ReadablePdfPurpose): File? = File(pdfPath)
        override fun isSecurePath(path: String): Boolean = false
        override fun exists(path: String): Boolean = File(path).exists()
        override fun validatePdf(pdfPath: String): PdfValidationResult =
            PdfValidationResult.Valid(pageCount = 1, sizeBytes = File(pdfPath).length())
        override fun generateThumbnail(pdfPath: String): String? = null
        override fun renamePdf(currentPath: String, newName: String): String? = currentPath
        override fun createDocumentFile(fileName: String): File = File(fileName)
        override fun deleteArtifact(path: String) = Unit
    }
}
