package com.rafaelpaula.beamdocs.signatures.data

import com.rafaelpaula.beamdocs.core.billing.ProAccessManager
import com.rafaelpaula.beamdocs.core.file.PdfValidationResult
import com.rafaelpaula.beamdocs.core.file.SecureDocumentStore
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
 * The destructive half of signing: the stamped file exists on disk before the row that owns it, so
 * every exit that does not commit a row has to take the file — and its thumbnail — back down.
 */
class SignedCopyRegistrarTest {

    private lateinit var documentStore: SecureDocumentStore
    private lateinit var documentsRepository: DocumentsRepository
    private lateinit var registrar: SignedCopyRegistrar

    private val capacity = DocumentCreationCapacity(
        limit = DocumentCreationLimit.Free(),
        hasCapacity = true
    )

    @Before
    fun setUp() {
        documentStore = mock()
        documentsRepository = mock()
        val proAccessManager = mock<ProAccessManager>()
        whenever(proAccessManager.isProUnlockedFlow).thenReturn(flowOf(false))
        whenever(documentsRepository.getDocumentCount()).thenReturn(flowOf(0))
        registrar = SignedCopyRegistrar(
            documentStore = documentStore,
            documentsRepository = documentsRepository,
            checkDocumentCreationCapacity = CheckDocumentCreationCapacityUseCase(
                documentsRepository = documentsRepository,
                proAccessManager = proAccessManager
            ),
            privacyLogger = PrivacyLogger()
        )
    }

    @Test
    fun `committed copy keeps its artifacts and clears the original signature flag`() = runTest {
        stampedArtifacts()
        whenever(
            documentsRepository.saveSignedCopyWithinLimit(
                sourceDocumentId = eq(SOURCE_ID),
                fileName = any(),
                fileUri = any(),
                thumbnailUri = anyOrNull(),
                pageCount = any(),
                fileSizeBytes = anyOrNull(),
                limit = any()
            )
        ).thenReturn(DocumentCreationResult.Created(SIGNED_ID))
        whenever(documentsRepository.getDocument(SIGNED_ID)).thenReturn(signedDocument)

        val outcome = register()

        assertEquals(SignedPdfOutcome.Success::class, outcome::class)
        assertEquals(signedDocument, (outcome as SignedPdfOutcome.Success).result.document)
        verify(documentsRepository).updateRequiresSignature(SOURCE_ID, false)
        verify(documentStore, never()).deleteArtifact(any())
    }

    @Test
    fun `securing the copy failing deletes the stamped pdf and its thumbnail`() = runTest {
        stampedArtifacts(securePdf = null)

        assertEquals(SignedPdfOutcome.SaveFailed, register())

        verify(documentStore).deleteArtifact(STAMPED_PATH)
        verify(documentStore).deleteArtifact(THUMBNAIL_PATH)
        verify(documentsRepository, never()).updateRequiresSignature(any(), any())
    }

    @Test
    fun `a full library discards the secured copy and reports the limit`() = runTest {
        stampedArtifacts()
        whenever(
            documentsRepository.saveSignedCopyWithinLimit(
                sourceDocumentId = any(),
                fileName = any(),
                fileUri = any(),
                thumbnailUri = anyOrNull(),
                pageCount = any(),
                fileSizeBytes = anyOrNull(),
                limit = any()
            )
        ).thenReturn(DocumentCreationResult.LimitReached)

        assertEquals(SignedPdfOutcome.LimitReached, register())

        verify(documentStore).deleteArtifact(SECURE_PATH)
        verify(documentStore).deleteArtifact(THUMBNAIL_PATH)
        verify(documentsRepository, never()).updateRequiresSignature(any(), any())
    }

    @Test
    fun `a throwing repository discards the secured copy and leaves the original unsigned`() = runTest {
        stampedArtifacts()
        whenever(
            documentsRepository.saveSignedCopyWithinLimit(
                sourceDocumentId = any(),
                fileName = any(),
                fileUri = any(),
                thumbnailUri = anyOrNull(),
                pageCount = any(),
                fileSizeBytes = anyOrNull(),
                limit = any()
            )
        ).thenAnswer { throw IllegalStateException("database is gone") }

        assertEquals(SignedPdfOutcome.SaveFailed, register())

        verify(documentStore).deleteArtifact(SECURE_PATH)
        verify(documentStore).deleteArtifact(THUMBNAIL_PATH)
        verify(documentsRepository, never()).updateRequiresSignature(any(), any())
    }

    @Test
    fun `an unexpected creation result discards the secured copy`() = runTest {
        stampedArtifacts()
        whenever(
            documentsRepository.saveSignedCopyWithinLimit(
                sourceDocumentId = any(),
                fileName = any(),
                fileUri = any(),
                thumbnailUri = anyOrNull(),
                pageCount = any(),
                fileSizeBytes = anyOrNull(),
                limit = any()
            )
        ).thenReturn(DocumentCreationResult.NotFound)

        assertEquals(SignedPdfOutcome.SaveFailed, register())

        verify(documentStore).deleteArtifact(SECURE_PATH)
        verify(documentsRepository, never()).updateRequiresSignature(any(), any())
    }

    @Test
    fun `a copy without a thumbnail still deletes the pdf it created`() = runTest {
        stampedArtifacts(thumbnail = null, securePdf = null)

        assertEquals(SignedPdfOutcome.SaveFailed, register())

        verify(documentStore).deleteArtifact(STAMPED_PATH)
        verify(documentStore, never()).deleteArtifact(THUMBNAIL_PATH)
    }

    private suspend fun register(): SignedPdfOutcome = registrar.register(
        sourceDocumentId = SOURCE_ID,
        stampedPdfPath = STAMPED_PATH,
        fileName = "Contract - signed.pdf",
        pageCount = 2,
        capacity = capacity
    )

    private fun stampedArtifacts(
        thumbnail: String? = THUMBNAIL_PATH,
        securePdf: String? = SECURE_PATH
    ) {
        whenever(documentStore.validatePdf(STAMPED_PATH))
            .thenReturn(PdfValidationResult.Valid(pageCount = 2, sizeBytes = 1_024L))
        whenever(documentStore.generateThumbnail(STAMPED_PATH)).thenReturn(thumbnail)
        whenever(documentStore.securePdf(STAMPED_PATH)).thenReturn(securePdf)
    }

    private val signedDocument = DocumentItem(
        id = SIGNED_ID,
        fileName = "Contract - signed.pdf",
        fileUri = SECURE_PATH,
        thumbnailUri = THUMBNAIL_PATH,
        createdAt = 1_000L,
        pageCount = 2,
        signatureSourceDocumentId = SOURCE_ID
    )

    private companion object {
        const val SOURCE_ID = 7L
        const val SIGNED_ID = 42L
        const val STAMPED_PATH = "plain/Contract - signed.pdf"
        const val SECURE_PATH = "secure/Contract - signed.bdpdf"
        const val THUMBNAIL_PATH = "secure/Contract - signed.bdthumb"
    }
}
