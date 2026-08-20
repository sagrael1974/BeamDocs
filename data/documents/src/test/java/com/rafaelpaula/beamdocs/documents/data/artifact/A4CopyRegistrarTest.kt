package com.rafaelpaula.beamdocs.documents.data.artifact

import com.rafaelpaula.beamdocs.core.common.CoroutineDispatchers
import com.rafaelpaula.beamdocs.core.file.PdfA4NormalizationFailureReason
import com.rafaelpaula.beamdocs.core.file.PdfA4NormalizationResult
import com.rafaelpaula.beamdocs.core.file.PdfA4Normalizer
import com.rafaelpaula.beamdocs.core.file.PdfPageFormatInspector
import com.rafaelpaula.beamdocs.core.file.PdfValidationResult
import com.rafaelpaula.beamdocs.core.file.ReadablePdfPurpose
import com.rafaelpaula.beamdocs.core.file.SecureDocumentStore
import com.rafaelpaula.beamdocs.core.privacy.OperationalUri
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentItem
import com.rafaelpaula.beamdocs.documents.domain.model.SOURCE_TYPE_IMPORT
import com.rafaelpaula.beamdocs.documents.domain.model.SOURCE_TYPE_SCAN
import com.rafaelpaula.beamdocs.documents.domain.repository.A4CopyOutcome
import com.rafaelpaula.beamdocs.documents.domain.repository.A4CopyRejection
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentCreationLimit
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentCreationResult
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentsRepository
import java.io.File
import java.nio.file.Files
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.argThat
import org.mockito.kotlin.eq
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

/**
 * The cleanup contract of the A4 copy: every branch that does not commit a row deletes exactly what
 * it created, and no branch ever deletes the source. [assertSourceArtifactKept] runs in every case
 * so that assertion cannot be dropped from one of them silently.
 */
class A4CopyRegistrarTest {
    private val dispatcher = StandardTestDispatcher()
    private lateinit var repository: DocumentsRepository
    private lateinit var documentStore: FakeSecureDocumentStore
    private lateinit var normalizer: PdfA4Normalizer
    private lateinit var registrar: A4CopyRegistrar
    private lateinit var sourceDocument: DocumentItem

    @Before
    fun setUp() {
        repository = mock()
        documentStore = FakeSecureDocumentStore()
        normalizer = mock()
        registrar = A4CopyRegistrar(
            documentsRepository = repository,
            documentStore = documentStore,
            pdfA4Normalizer = normalizer,
            eligibilityInspector = A4CopyEligibilityInspector(
                documentStore = documentStore,
                pdfPageFormatInspector = PdfPageFormatInspector()
            ),
            dispatchers = CoroutineDispatchers(dispatcher, dispatcher, dispatcher)
        )
        sourceDocument = DocumentItem(
            id = 7L,
            fileName = "Invoice.pdf",
            fileUri = "dpdf:11111111-1111-4111-8111-111111111111",
            pdfPath = documentStore.sourceFile.absolutePath,
            thumbnailUri = "original-thumb.jpg",
            createdAt = 0L,
            pageCount = 1,
            sourceType = SOURCE_TYPE_IMPORT
        )
    }

    @Test
    fun `success commits the A4 copy and leaves the source untouched`() = runTest(dispatcher) {
        whenever(
            normalizer.normalize(
                eq(documentStore.sourceFile),
                argThat { name == "Invoice - A4.pdf" },
                any()
            )
        ).thenReturn(PdfA4NormalizationResult.SuccessRasterizedA4(pageCount = 1))
        whenever(repository.createDocumentWithinLimit(any(), any())).thenReturn(
            DocumentCreationResult.Created(42L)
        )

        val outcome = registrar.createA4Copy(sourceDocument, DocumentCreationLimit.Unlimited)

        assertEquals(A4CopyOutcome.Created(documentId = 42L), outcome)
        verify(repository).createDocumentWithinLimit(
            argThat {
                fileName == "Invoice - A4.pdf" &&
                    fileUri == "secure-a4.pdf" &&
                    thumbnailUri == "thumb-a4.jpg" &&
                    pageCount == 1 &&
                    !requiresSignature &&
                    sourceType == SOURCE_TYPE_IMPORT
            },
            eq(DocumentCreationLimit.Unlimited)
        )
        assertEquals(emptyList<String>(), documentStore.deletedArtifacts)
        assertEquals(listOf(documentStore.sourceFile.absolutePath), documentStore.readablePdfRequests)
        assertSourceArtifactKept()
    }

    @Test
    fun `normalization failure deletes temp output and does not create Room row`() = runTest(dispatcher) {
        whenever(normalizer.normalize(any(), any(), any())).thenReturn(
            PdfA4NormalizationResult.Failure(PdfA4NormalizationFailureReason.PAGE_RENDER_FAILED)
        )

        val outcome = registrar.createA4Copy(sourceDocument, DocumentCreationLimit.Unlimited)

        assertEquals(A4CopyOutcome.Rejected(A4CopyRejection.NormalizationFailed), outcome)
        verify(repository, never()).createDocumentWithinLimit(any(), any())
        assertEquals(listOf(documentStore.createdOutput.absolutePath), documentStore.deletedArtifacts)
        assertSourceArtifactKept()
    }

    @Test
    fun `secure store failure cleans temp and thumbnail and does not create Room row`() = runTest(dispatcher) {
        whenever(normalizer.normalize(any(), any(), any())).thenReturn(
            PdfA4NormalizationResult.SuccessRasterizedA4(pageCount = 1)
        )
        documentStore.securePdfResult = null

        val outcome = registrar.createA4Copy(sourceDocument, DocumentCreationLimit.Unlimited)

        assertEquals(A4CopyOutcome.Rejected(A4CopyRejection.SecureStoreFailed), outcome)
        verify(repository, never()).createDocumentWithinLimit(any(), any())
        assertEquals(
            listOf(documentStore.createdOutput.absolutePath, "thumb-a4.jpg"),
            documentStore.deletedArtifacts
        )
        assertSourceArtifactKept()
    }

    @Test
    fun `repository failure deletes secure pdf and thumbnail but keeps original unchanged`() = runTest(dispatcher) {
        whenever(normalizer.normalize(any(), any(), any())).thenReturn(
            PdfA4NormalizationResult.SuccessRasterizedA4(pageCount = 1)
        )
        whenever(repository.createDocumentWithinLimit(any(), any()))
            .thenThrow(IllegalStateException("database unavailable"))

        val outcome = registrar.createA4Copy(sourceDocument, DocumentCreationLimit.Unlimited)

        assertEquals(A4CopyOutcome.Rejected(A4CopyRejection.SaveFailed), outcome)
        assertEquals(listOf("secure-a4.pdf", "thumb-a4.jpg"), documentStore.deletedArtifacts)
        assertSourceArtifactKept()
    }

    @Test
    fun `late capacity rejection cleans copy artifacts and keeps source`() = runTest(dispatcher) {
        whenever(normalizer.normalize(any(), any(), any())).thenReturn(
            PdfA4NormalizationResult.SuccessRasterizedA4(pageCount = 1)
        )
        whenever(repository.createDocumentWithinLimit(any(), any())).thenReturn(
            DocumentCreationResult.LimitReached
        )

        val outcome = registrar.createA4Copy(sourceDocument, DocumentCreationLimit.Free())

        assertEquals(A4CopyOutcome.Rejected(A4CopyRejection.LimitReached), outcome)
        assertEquals(listOf("secure-a4.pdf", "thumb-a4.jpg"), documentStore.deletedArtifacts)
        assertSourceArtifactKept()
    }

    @Test
    fun `missing resolved pdf path fails without treating the stored ref as a path`() = runTest(dispatcher) {
        val unresolvedSource = sourceDocument.copy(pdfPath = null)

        val outcome = registrar.createA4Copy(unresolvedSource, DocumentCreationLimit.Unlimited)

        assertEquals(A4CopyOutcome.Rejected(A4CopyRejection.SourceUnavailable), outcome)
        assertEquals(emptyList<String>(), documentStore.readablePdfRequests)
        verify(normalizer, never()).normalize(any(), any(), any())
        assertSourceArtifactKept()
    }

    @Test
    fun `cancelled normalization propagates and still deletes the temp output`() = runTest(dispatcher) {
        whenever(normalizer.normalize(any(), any(), any()))
            .thenThrow(CancellationException("scope cancelled"))

        val thrown = runCatching {
            registrar.createA4Copy(sourceDocument, DocumentCreationLimit.Unlimited)
        }.exceptionOrNull()

        assertTrue("cancellation must not become a rejection", thrown is CancellationException)
        verify(repository, never()).createDocumentWithinLimit(any(), any())
        assertEquals(listOf(documentStore.createdOutput.absolutePath), documentStore.deletedArtifacts)
        assertSourceArtifactKept()
    }

    @Test
    fun `cancelled commit propagates and still deletes secure pdf and thumbnail`() = runTest(dispatcher) {
        whenever(normalizer.normalize(any(), any(), any())).thenReturn(
            PdfA4NormalizationResult.SuccessRasterizedA4(pageCount = 1)
        )
        whenever(repository.createDocumentWithinLimit(any(), any()))
            .thenThrow(CancellationException("scope cancelled"))

        val thrown = runCatching {
            registrar.createA4Copy(sourceDocument, DocumentCreationLimit.Unlimited)
        }.exceptionOrNull()

        assertTrue("cancellation must not become a rejection", thrown is CancellationException)
        assertEquals(listOf("secure-a4.pdf", "thumb-a4.jpg"), documentStore.deletedArtifacts)
        assertSourceArtifactKept()
    }

    @Test
    fun `eligibility refuses a document the policy excludes without opening it`() = runTest(dispatcher) {
        val scanned = sourceDocument.copy(sourceType = SOURCE_TYPE_SCAN)

        assertFalse(registrar.isA4CopyEligible(scanned))

        assertEquals(emptyList<String>(), documentStore.readablePdfRequests)
        assertSourceArtifactKept()
    }

    private fun assertSourceArtifactKept() {
        assertFalse(
            "the source artifact must survive every branch",
            documentStore.deletedArtifacts.any { deleted ->
                deleted == sourceDocument.fileUri ||
                    deleted == sourceDocument.thumbnailUri ||
                    deleted == documentStore.sourceFile.absolutePath
            }
        )
    }

    private class FakeSecureDocumentStore : SecureDocumentStore {
        private val root = Files.createTempDirectory("beamdocs-a4-copy-test").toFile()
        val sourceFile = File(root, "source.pdf").also { it.writeText("%PDF") }
        val createdOutput = File(root, "Invoice - A4.pdf")
        val deletedArtifacts = mutableListOf<String>()
        val readablePdfRequests = mutableListOf<String>()
        var securePdfResult: String? = "secure-a4.pdf"

        override fun savePdf(sourceUri: OperationalUri, fileName: String): String? = null
        override fun securePdf(plainPdfPath: String): String? = securePdfResult
        override fun <T> withReadablePdf(
            pdfPath: String,
            purpose: ReadablePdfPurpose,
            block: (File) -> T
        ): T? {
            readablePdfRequests += pdfPath
            return block(sourceFile)
        }

        override suspend fun <T> withReadablePdfSuspending(
            pdfPath: String,
            purpose: ReadablePdfPurpose,
            block: suspend (File) -> T
        ): T? {
            readablePdfRequests += pdfPath
            return block(sourceFile)
        }

        override fun createShareablePdfCopy(pdfPath: String, purpose: ReadablePdfPurpose): File? = null
        override fun isSecurePath(path: String): Boolean = false
        override fun exists(path: String): Boolean = true
        override fun validatePdf(pdfPath: String): PdfValidationResult =
            PdfValidationResult.Valid(pageCount = 1, sizeBytes = 100L)

        override fun generateThumbnail(pdfPath: String): String? = "thumb-a4.jpg"
        override fun renamePdf(currentPath: String, newName: String): String? = null
        override fun createDocumentFile(fileName: String): File = createdOutput
        override fun deleteArtifact(path: String) {
            deletedArtifacts += path
        }
    }
}
