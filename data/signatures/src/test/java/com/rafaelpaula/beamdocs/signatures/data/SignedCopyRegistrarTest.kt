package com.rafaelpaula.beamdocs.signatures.data

import com.rafaelpaula.beamdocs.core.billing.ProAccessManager
import com.rafaelpaula.beamdocs.core.file.SecureDocumentStore
import com.rafaelpaula.beamdocs.core.file.PdfValidationResult
import com.rafaelpaula.beamdocs.core.file.PdfValidationError
import com.rafaelpaula.beamdocs.core.privacy.PrivacyLogger
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentItem
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentCreationLimit
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentCreationResult
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentsRepository
import com.rafaelpaula.beamdocs.documents.domain.usecase.CheckDocumentCreationCapacityUseCase
import com.rafaelpaula.beamdocs.documents.domain.usecase.DocumentCreationCapacity
import com.rafaelpaula.beamdocs.signatures.domain.model.SignedPdfOutcome
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.anyOrNull
import org.mockito.kotlin.eq
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

/**
 * The signed PDF and thumbnail remain registrar-owned until the ref-first commit succeeds. The
 * committer then owns source deletion; every declined or failed exit remains registrar-owned.
 */
class SignedCopyRegistrarTest {

    private lateinit var documentStore: SecureDocumentStore
    private lateinit var documentsRepository: DocumentsRepository
    private lateinit var artifactCommitter: FakeSignedCopyArtifactCommitter
    private lateinit var registrar: SignedCopyRegistrar

    private val capacity = DocumentCreationCapacity(
        limit = DocumentCreationLimit.Free(),
        hasCapacity = true
    )

    @Before
    fun setUp() {
        documentStore = mock()
        documentsRepository = mock()
        artifactCommitter = FakeSignedCopyArtifactCommitter()
        whenever(documentStore.validatePdf(STAMPED_PATH))
            .thenReturn(PdfValidationResult.Valid(pageCount = 2, sizeBytes = 1_024L))
        whenever(documentStore.generateThumbnail(STAMPED_PATH)).thenReturn(THUMBNAIL_PATH)
        val proAccessManager = mock<ProAccessManager>()
        whenever(proAccessManager.isProUnlockedFlow).thenReturn(flowOf(false))
        whenever(documentsRepository.getDocumentCount()).thenReturn(flowOf(0))
        registrar = SignedCopyRegistrar(
            documentStore = documentStore,
            documentsRepository = documentsRepository,
            artifactCommitter = artifactCommitter,
            checkDocumentCreationCapacity = CheckDocumentCreationCapacityUseCase(
                documentsRepository = documentsRepository,
                proAccessManager = proAccessManager
            ),
            privacyLogger = PrivacyLogger()
        )
    }

    @Test
    fun `committed copy owns fresh refs and clears the original flag in the committing callback`() = runTest {
        createdRow()
        whenever(documentsRepository.getDocument(SIGNED_ID)).thenReturn(signedDocument)

        val outcome = register()

        assertEquals(SignedPdfOutcome.Success::class, outcome::class)
        assertEquals(signedDocument, (outcome as SignedPdfOutcome.Success).result.document)
        verify(documentsRepository).saveSignedCopyWithinLimit(
            sourceDocumentId = eq(SOURCE_ID),
            fileName = any(),
            fileUri = eq(PDF_REF),
            thumbnailUri = eq(THUMBNAIL_REF),
            pageCount = any(),
            fileSizeBytes = anyOrNull(),
            limit = any()
        )
        verify(documentsRepository).updateRequiresSignature(SOURCE_ID, false)
        assertEquals(listOf(STAMPED_PATH to THUMBNAIL_PATH), artifactCommitter.sources)
        verify(documentStore, never()).deleteArtifact(any())
    }

    @Test
    fun `the copy stores the original name, not the de-duplicated physical file name`() = runTest {
        createdRow()

        register(sourceFileName = "Contract.pdf")

        verifyStoredName("Contract.pdf")
    }

    @Test
    fun `the stored name keeps underscores and replaces an upper-case or bdpdf extension`() = runTest {
        createdRow()

        register(sourceFileName = "Umowa_firma  A.PDF")
        register(sourceFileName = "Rachunek_2026.bdpdf")

        verifyStoredName("Umowa_firma  A.pdf")
        verifyStoredName("Rachunek_2026.pdf")
    }

    @Test
    fun `signing a signed copy keeps its name without stacking a suffix`() = runTest {
        createdRow()

        // A signed copy's stored name is the original's, so its own copy inherits it unchanged.
        register(sourceFileName = signedDocument.fileName)

        verifyStoredName("Contract.pdf")
    }

    @Test
    fun `artifact commit failure deletes the stamped pdf and its thumbnail`() = runTest {
        artifactCommitter.behavior = FakeSignedCopyArtifactCommitter.Behavior.ArtifactWriteFailed

        assertEquals(SignedPdfOutcome.SaveFailed, register())

        verify(documentStore).deleteArtifact(STAMPED_PATH)
        verify(documentStore).deleteArtifact(THUMBNAIL_PATH)
        verify(documentsRepository, never()).updateRequiresSignature(any(), any())
    }

    @Test
    fun `an invalid stamped pdf is deleted before any ref can be reserved`() = runTest {
        whenever(documentStore.validatePdf(STAMPED_PATH))
            .thenReturn(PdfValidationResult.Invalid(PdfValidationError.Unreadable))

        assertEquals(SignedPdfOutcome.SaveFailed, register())

        verify(documentStore).deleteArtifact(STAMPED_PATH)
        verify(documentStore, never()).generateThumbnail(any())
        assertEquals(emptyList<Pair<String, String?>>(), artifactCommitter.sources)
    }

    @Test
    fun `a thumbnail failure deletes the stamped pdf before any ref can be reserved`() = runTest {
        whenever(documentStore.generateThumbnail(STAMPED_PATH))
            .thenAnswer { throw IllegalStateException("thumbnail unavailable") }

        assertEquals(SignedPdfOutcome.SaveFailed, register())

        verify(documentStore).deleteArtifact(STAMPED_PATH)
        assertEquals(emptyList<Pair<String, String?>>(), artifactCommitter.sources)
    }

    @Test
    fun `a full library declines the row and keeps the original marked for signing`() = runTest {
        whenever(documentsRepository.saveSignedCopyWithinLimit(any(), any(), any(), anyOrNull(), any(), anyOrNull(), any()))
            .thenReturn(DocumentCreationResult.LimitReached)

        assertEquals(SignedPdfOutcome.LimitReached, register())

        verify(documentStore).deleteArtifact(STAMPED_PATH)
        verify(documentStore).deleteArtifact(THUMBNAIL_PATH)
        verify(documentsRepository, never()).updateRequiresSignature(any(), any())
    }

    @Test
    fun `a throwing row write discards sources and leaves the original marked for signing`() = runTest {
        whenever(documentsRepository.saveSignedCopyWithinLimit(any(), any(), any(), anyOrNull(), any(), anyOrNull(), any()))
            .thenAnswer { throw IllegalStateException("database is gone") }

        assertEquals(SignedPdfOutcome.SaveFailed, register())

        verify(documentStore).deleteArtifact(STAMPED_PATH)
        verify(documentStore).deleteArtifact(THUMBNAIL_PATH)
        verify(documentsRepository, never()).updateRequiresSignature(any(), any())
    }

    @Test
    fun `an unexpected creation result declines the row and discards sources`() = runTest {
        whenever(documentsRepository.saveSignedCopyWithinLimit(any(), any(), any(), anyOrNull(), any(), anyOrNull(), any()))
            .thenReturn(DocumentCreationResult.NotFound)

        assertEquals(SignedPdfOutcome.SaveFailed, register())

        verify(documentStore).deleteArtifact(STAMPED_PATH)
        verify(documentStore).deleteArtifact(THUMBNAIL_PATH)
        verify(documentsRepository, never()).updateRequiresSignature(any(), any())
    }

    @Test
    fun `a missing thumbnail deletes only the stamped pdf after a failed commit`() = runTest {
        whenever(documentStore.generateThumbnail(STAMPED_PATH)).thenReturn(null)
        artifactCommitter.behavior = FakeSignedCopyArtifactCommitter.Behavior.ArtifactWriteFailed

        assertEquals(SignedPdfOutcome.SaveFailed, register())

        verify(documentStore).deleteArtifact(STAMPED_PATH)
        verify(documentStore, never()).deleteArtifact(THUMBNAIL_PATH)
    }

    private suspend fun verifyStoredName(name: String) {
        verify(documentsRepository).saveSignedCopyWithinLimit(
            sourceDocumentId = any(),
            fileName = eq(name),
            fileUri = any(),
            thumbnailUri = anyOrNull(),
            pageCount = any(),
            fileSizeBytes = anyOrNull(),
            limit = any()
        )
    }

    private suspend fun createdRow() {
        whenever(documentsRepository.saveSignedCopyWithinLimit(any(), any(), any(), anyOrNull(), any(), anyOrNull(), any()))
            .thenReturn(DocumentCreationResult.Created(SIGNED_ID))
    }

    private suspend fun register(sourceFileName: String = "Contract.pdf"): SignedPdfOutcome = registrar.register(
        sourceDocumentId = SOURCE_ID,
        stampedPdfPath = STAMPED_PATH,
        sourceFileName = sourceFileName,
        pageCount = 2,
        capacity = capacity
    )

    private val signedDocument = DocumentItem(
        id = SIGNED_ID,
        fileName = "Contract.pdf",
        fileUri = PDF_REF,
        thumbnailUri = THUMBNAIL_REF,
        createdAt = 1_000L,
        pageCount = 2,
        signatureSourceDocumentId = SOURCE_ID
    )

    private class FakeSignedCopyArtifactCommitter : SignedCopyArtifactCommitter {
        val sources = mutableListOf<Pair<String, String?>>()
        var behavior = Behavior.Commit

        override suspend fun commit(
            pdfSourcePath: String,
            thumbnailSourcePath: String?,
            writeRow: suspend (pdfRef: String, thumbnailRef: String?) -> Long?
        ): SignedCopyCommitResult {
            sources += pdfSourcePath to thumbnailSourcePath
            return when (behavior) {
                Behavior.Commit -> writeRow(PDF_REF, thumbnailSourcePath?.let { THUMBNAIL_REF })
                    ?.let(SignedCopyCommitResult::Committed)
                    ?: SignedCopyCommitResult.RowNotWritten
                Behavior.ArtifactWriteFailed -> SignedCopyCommitResult.ArtifactWriteFailed
            }
        }

        enum class Behavior { Commit, ArtifactWriteFailed }
    }

    private companion object {
        const val SOURCE_ID = 7L
        const val SIGNED_ID = 42L
        // The store de-duplicated the physical file; that name must never become the title.
        const val STAMPED_PATH = "plain/Contract (1).pdf"
        const val THUMBNAIL_PATH = "plain/Contract (1).thumb"
        const val PDF_REF = "dpdf:00000000-0000-4000-8000-000000000042"
        const val THUMBNAIL_REF = "dthumb:00000000-0000-4000-8000-000000000042"
    }
}
