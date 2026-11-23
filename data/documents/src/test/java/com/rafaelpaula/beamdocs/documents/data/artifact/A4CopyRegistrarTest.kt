package com.rafaelpaula.beamdocs.documents.data.artifact

import com.rafaelpaula.beamdocs.core.artifact.ArtifactKind
import com.rafaelpaula.beamdocs.core.common.CoroutineDispatchers
import com.rafaelpaula.beamdocs.core.file.PdfA4NormalizationFailureReason
import com.rafaelpaula.beamdocs.core.file.PdfA4NormalizationResult
import com.rafaelpaula.beamdocs.core.file.PdfA4Normalizer
import com.rafaelpaula.beamdocs.core.file.PdfPageFormatInspector
import com.rafaelpaula.beamdocs.core.file.PdfValidationResult
import com.rafaelpaula.beamdocs.core.file.ReadablePdfPurpose
import com.rafaelpaula.beamdocs.core.file.SecureArtifactCopyResult
import com.rafaelpaula.beamdocs.core.file.SecureDocumentStore
import com.rafaelpaula.beamdocs.core.file.SecureTextArtifactKind
import com.rafaelpaula.beamdocs.core.privacy.OperationalUri
import com.rafaelpaula.beamdocs.documents.data.local.artifact.ArtifactCommitJournalRecovery
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentItem
import com.rafaelpaula.beamdocs.documents.domain.model.SOURCE_TYPE_IMPORT
import com.rafaelpaula.beamdocs.documents.domain.model.SOURCE_TYPE_SCAN
import com.rafaelpaula.beamdocs.documents.domain.repository.A4CopyOutcome
import com.rafaelpaula.beamdocs.documents.domain.repository.A4CopyRejection
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentCreation
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentCreationLimit
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentCreationResult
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
 *
 * The commit runs through a real [DocumentArtifactCommitter] over a hand-built database rather than
 * a stubbed one, because the split of responsibility is the thing worth pinning: the committer takes
 * back the refs and copies *it* created, and this class takes back the two source files *it*
 * produced. A stub would let either side quietly stop doing its half.
 */
class A4CopyRegistrarTest {
    private val dispatcher = StandardTestDispatcher()
    private lateinit var repository: DocumentCreation
    private lateinit var documentStore: FakeSecureDocumentStore
    private lateinit var database: FakeArtifactCommitDatabase
    private lateinit var normalizer: PdfA4Normalizer
    private lateinit var registrar: A4CopyRegistrar
    private lateinit var sourceDocument: DocumentItem

    @Before
    fun setUp() {
        repository = mock()
        documentStore = FakeSecureDocumentStore()
        database = FakeArtifactCommitDatabase()
        normalizer = mock()
        val dispatchers = CoroutineDispatchers(dispatcher, dispatcher, dispatcher)
        registrar = A4CopyRegistrar(
            documentsRepository = repository,
            documentStore = documentStore,
            pdfA4Normalizer = normalizer,
            eligibilityInspector = A4CopyEligibilityInspector(
                documentStore = documentStore,
                pdfPageFormatInspector = PdfPageFormatInspector()
            ),
            committer = DocumentArtifactCommitter(
                store = database,
                recovery = ArtifactCommitJournalRecovery(
                    journal = database,
                    documentStore = documentStore,
                    dispatchers = dispatchers,
                    clock = { FakeArtifactCommitDatabase.NOW },
                    graceWindowMillis = 0L
                ),
                documentStore = documentStore,
                dispatchers = dispatchers,
                intentIds = { "a4-copy-intent" }
            ),
            dispatchers = dispatchers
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
    fun `success commits the copy under fresh refs and leaves the source untouched`() = runTest(dispatcher) {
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
                    fileUri.startsWith("dpdf:") &&
                    thumbnailUri?.startsWith("dthumb:") == true &&
                    pageCount == 1 &&
                    !requiresSignature &&
                    sourceType == SOURCE_TYPE_IMPORT
            },
            eq(DocumentCreationLimit.Unlimited)
        )
        assertEquals(emptyList<String>(), database.openIntents())
        assertEquals(
            "the plaintext copy and its thumbnail are duplicates once the row owns the refs",
            listOf(documentStore.createdOutput.absolutePath, THUMBNAIL_PATH),
            documentStore.deletedArtifacts
        )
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
        assertNothingReserved()
        assertSourceArtifactKept()
    }

    @Test
    fun `a copy that fails takes back the copy that already landed and both sources`() = runTest(dispatcher) {
        whenever(normalizer.normalize(any(), any(), any())).thenReturn(
            PdfA4NormalizationResult.SuccessRasterizedA4(pageCount = 1)
        )
        documentStore.failCopyOf(ArtifactKind.DOCUMENT_THUMBNAIL)

        val outcome = registrar.createA4Copy(sourceDocument, DocumentCreationLimit.Unlimited)

        assertEquals(A4CopyOutcome.Rejected(A4CopyRejection.SecureStoreFailed), outcome)
        verify(repository, never()).createDocumentWithinLimit(any(), any())
        assertCommitLeftNothingBehind()
        assertSourceArtifactKept()
    }

    @Test
    fun `repository failure deletes the committed copies and keeps the original`() = runTest(dispatcher) {
        whenever(normalizer.normalize(any(), any(), any())).thenReturn(
            PdfA4NormalizationResult.SuccessRasterizedA4(pageCount = 1)
        )
        whenever(repository.createDocumentWithinLimit(any(), any()))
            .thenThrow(IllegalStateException("database unavailable"))

        val outcome = registrar.createA4Copy(sourceDocument, DocumentCreationLimit.Unlimited)

        assertEquals(A4CopyOutcome.Rejected(A4CopyRejection.SaveFailed), outcome)
        assertCommitLeftNothingBehind()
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
        assertCommitLeftNothingBehind()
        assertSourceArtifactKept()
    }

    @Test
    fun `missing resolved pdf path fails without treating the stored ref as a path`() = runTest(dispatcher) {
        val unresolvedSource = sourceDocument.copy(pdfPath = null)

        val outcome = registrar.createA4Copy(unresolvedSource, DocumentCreationLimit.Unlimited)

        assertEquals(A4CopyOutcome.Rejected(A4CopyRejection.SourceUnavailable), outcome)
        assertEquals(emptyList<String>(), documentStore.readablePdfRequests)
        verify(normalizer, never()).normalize(any(), any(), any())
        assertNothingReserved()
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
        assertNothingReserved()
        assertSourceArtifactKept()
    }

    @Test
    fun `cancelled commit propagates and still takes back copies and sources`() = runTest(dispatcher) {
        whenever(normalizer.normalize(any(), any(), any())).thenReturn(
            PdfA4NormalizationResult.SuccessRasterizedA4(pageCount = 1)
        )
        whenever(repository.createDocumentWithinLimit(any(), any()))
            .thenThrow(CancellationException("scope cancelled"))

        val thrown = runCatching {
            registrar.createA4Copy(sourceDocument, DocumentCreationLimit.Unlimited)
        }.exceptionOrNull()

        assertTrue("cancellation must not become a rejection", thrown is CancellationException)
        assertCommitLeftNothingBehind()
        assertSourceArtifactKept()
    }

    @Test
    fun `eligibility refuses a document the policy excludes without opening it`() = runTest(dispatcher) {
        val scanned = sourceDocument.copy(sourceType = SOURCE_TYPE_SCAN)

        assertFalse(registrar.isA4CopyEligible(scanned))

        assertEquals(emptyList<String>(), documentStore.readablePdfRequests)
        assertNothingReserved()
        assertSourceArtifactKept()
    }

    /** Nothing this call created survives it: no artifact under a storage key, no open journal row. */
    private fun assertCommitLeftNothingBehind() {
        assertEquals(emptyList<String>(), documentStore.storageKeyFilesLeft())
        assertEquals(emptyList<String>(), database.openIntents())
        assertTrue(
            "the produced copy and thumbnail belong to the registrar and must be discarded",
            documentStore.deletedArtifacts.containsAll(
                listOf(documentStore.createdOutput.absolutePath, THUMBNAIL_PATH)
            )
        )
    }

    private fun assertNothingReserved() {
        assertEquals(emptyList<String>(), database.openIntents())
        assertEquals(emptyList<String>(), documentStore.storageKeyFilesLeft())
    }

    private fun assertSourceArtifactKept() {
        assertFalse(
            "the source artifact must survive every branch",
            documentStore.deletedArtifacts.any { deleted ->
                deleted == sourceDocument.currentPdfPath ||
                    deleted == sourceDocument.thumbnailUri ||
                    deleted == documentStore.sourceFile.absolutePath
            }
        )
    }

    private companion object {
        const val THUMBNAIL_PATH = "thumb-a4.jpg"
    }

    /**
     * Files addressed either by the path the registrar produced or by the storage key the committer
     * copied them under, so a test can tell "the copy survived" apart from "the source survived" —
     * the distinction every rollback branch turns on.
     */
    private class FakeSecureDocumentStore : SecureDocumentStore {
        override fun saveTextArtifact(documentId: Long, kind: SecureTextArtifactKind, text: String): String? =
            error("text artifact call on a PDF-only test double")

        override fun readTextArtifact(ref: String?): String? = error("text artifact call on a PDF-only test double")

        override fun deleteTextArtifact(ref: String?) {
            error("text artifact call on a PDF-only test double")
        }

        private val root = Files.createTempDirectory("beamdocs-a4-copy-test").toFile()
        val sourceFile = File(root, "source.pdf").also { it.writeText("%PDF") }
        val createdOutput = File(root, "Invoice - A4.pdf")
        val deletedArtifacts = mutableListOf<String>()
        val readablePdfRequests = mutableListOf<String>()
        private val files = mutableSetOf(sourceFile.absolutePath)
        private val storageKeyPaths = mutableSetOf<String>()
        private var failingCopyKind: ArtifactKind? = null

        fun failCopyOf(kind: ArtifactKind) {
            failingCopyKind = kind
        }

        fun storageKeyFilesLeft(): List<String> = storageKeyPaths.filter { it in files }.sorted()

        override fun savePdf(sourceUri: OperationalUri, fileName: String): String? = null
        override fun securePdf(plainPdfPath: String): String? = null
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

        override fun artifactPath(storageKey: String, kind: ArtifactKind): String =
            File(root, "secure-$storageKey").absolutePath

        override fun copyArtifactToStorageKey(
            sourcePath: String,
            storageKey: String,
            kind: ArtifactKind
        ): SecureArtifactCopyResult {
            if (sourcePath !in files) return SecureArtifactCopyResult.SourceMissing
            if (kind == failingCopyKind) return SecureArtifactCopyResult.Failed
            val destination = artifactPath(storageKey, kind)
            storageKeyPaths += destination
            files += destination
            return SecureArtifactCopyResult.Created
        }

        override fun createShareablePdfCopy(pdfPath: String, purpose: ReadablePdfPurpose): File? = null
        override fun isSecurePath(path: String): Boolean = false
        override fun exists(path: String): Boolean = path in files
        override fun validatePdf(pdfPath: String): PdfValidationResult =
            PdfValidationResult.Valid(pageCount = 1, sizeBytes = 100L)

        override fun generateThumbnail(pdfPath: String): String {
            files += THUMBNAIL_PATH
            return THUMBNAIL_PATH
        }

        override fun renamePdf(currentPath: String, newName: String): String? = null

        /** The normalizer is a mock, so registering the output here is what "it wrote the file" means. */
        override fun createDocumentFile(fileName: String): File {
            files += createdOutput.absolutePath
            return createdOutput
        }

        override fun deleteArtifact(path: String): Boolean {
            deletedArtifacts += path
            files -= path
            return true
        }
    }
}
