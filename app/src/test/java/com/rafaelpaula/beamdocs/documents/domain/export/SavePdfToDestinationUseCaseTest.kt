package com.rafaelpaula.beamdocs.documents.domain.export

import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentPdfAccess
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentPdfPurpose
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentPdfReadResult

import com.rafaelpaula.beamdocs.documents.domain.naming.SuggestedNameBasis
import android.net.Uri
import com.rafaelpaula.beamdocs.core.file.PdfValidationError
import com.rafaelpaula.beamdocs.core.file.PdfValidationResult
import com.rafaelpaula.beamdocs.core.file.ReadablePdfPurpose
import com.rafaelpaula.beamdocs.core.file.SecureDocumentStore
import com.rafaelpaula.beamdocs.core.privacy.OperationalUri
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentItem
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentNameSource
import com.rafaelpaula.beamdocs.documents.domain.model.OcrStatus
import com.rafaelpaula.beamdocs.documents.domain.naming.PrivacySafetyBand
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentsRepository
import com.rafaelpaula.beamdocs.documents.domain.repository.OcrArtifactWrite
import com.rafaelpaula.beamdocs.documents.domain.repository.OcrDerivedCacheWrite
import com.rafaelpaula.beamdocs.documents.domain.repository.RestoredDocumentWrite
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import org.mockito.kotlin.mock
import java.io.File

class SavePdfToDestinationUseCaseTest {
    @Test
    fun invoke_writesReadablePdfToOperationalDestination() = runTest {
        val source = File.createTempFile("beamdocs-export-source", ".pdf").apply {
            writeBytes(byteArrayOf(1, 2, 3))
            deleteOnExit()
        }
        val destination = OperationalUri.from(mock<Uri>())
        val writer = RecordingWriter(SavePdfToDestinationResult.Success)
        val useCase = SavePdfToDestinationUseCase(
            documentsRepository = FakeDocumentsRepository(document = document(source.absolutePath)),
            pdfAccess = FakeSecureDocumentStore(readableFile = source),
            destinationWriter = writer
        )

        val result = useCase(documentId = 7L, destination = destination)

        assertEquals(SavePdfToDestinationResult.Success, result)
        assertSame(destination, writer.destination)
        assertEquals(source, writer.sourcePdf)
    }

    @Test
    fun invoke_returnsDocumentMissingWithoutOpeningStore() = runTest {
        val useCase = SavePdfToDestinationUseCase(
            documentsRepository = FakeDocumentsRepository(document = null),
            pdfAccess = FakeSecureDocumentStore(readableFile = null),
            destinationWriter = RecordingWriter(SavePdfToDestinationResult.Success)
        )

        val result = useCase(documentId = 7L, destination = OperationalUri.from(mock()))

        assertEquals(SavePdfToDestinationResult.DocumentMissing, result)
    }

    @Test
    fun invoke_returnsSourceUnavailableWhenStoreCannotMaterializePdf() = runTest {
        val useCase = SavePdfToDestinationUseCase(
            documentsRepository = FakeDocumentsRepository(document = document("secure/document.bdpdf")),
            pdfAccess = FakeSecureDocumentStore(readableFile = null),
            destinationWriter = RecordingWriter(SavePdfToDestinationResult.Success)
        )

        val result = useCase(documentId = 7L, destination = OperationalUri.from(mock()))

        assertEquals(SavePdfToDestinationResult.SourceUnavailable, result)
    }

    @Test
    fun invoke_returnsSourceUnavailableWithoutOpeningStoreWhenArtifactDoesNotResolve() = runTest {
        val store = FakeSecureDocumentStore(readableFile = null)
        val useCase = SavePdfToDestinationUseCase(
            documentsRepository = FakeDocumentsRepository(document = document(path = null)),
            pdfAccess = store,
            destinationWriter = RecordingWriter(SavePdfToDestinationResult.Success)
        )

        val result = useCase(documentId = 7L, destination = OperationalUri.from(mock()))

        assertEquals(SavePdfToDestinationResult.SourceUnavailable, result)
        assertEquals(0, store.readableOpenCount)
    }

    @Test
    fun defaultExportContractMatchesSafPdfCreateDocument() {
        assertEquals("beamdocs-export.pdf", SavePdfToDestinationUseCase.DEFAULT_EXPORT_FILE_NAME)
        assertEquals("application/pdf", SavePdfToDestinationUseCase.PDF_MIME_TYPE)
    }

    private fun document(path: String?) = DocumentItem(
        id = 7L,
        fileName = "Document.pdf",
        fileUri = "pdf:11111111-1111-4111-8111-111111111111",
        pdfPath = path,
        thumbnailUri = null,
        createdAt = 100L,
        pageCount = 1
    )

    private class RecordingWriter(
        private val result: SavePdfToDestinationResult
    ) : PdfDestinationWriter {
        var destination: OperationalUri? = null
        var sourcePdf: File? = null

        override fun writePdf(destination: OperationalUri, sourcePdf: File): SavePdfToDestinationResult {
            this.destination = destination
            this.sourcePdf = sourcePdf
            return result
        }
    }

    private class FakeSecureDocumentStore(
        private val readableFile: File?
    ) : SecureDocumentStore, DocumentPdfAccess {
        var readableOpenCount: Int = 0
            private set

        override suspend fun select(documentId: Long, purpose: DocumentPdfPurpose) = error("not used")
        override suspend fun revisionSnapshot(documentId: Long) = null
        override suspend fun pdfPath(documentId: Long, purpose: DocumentPdfPurpose): String? = null
        override suspend fun <T> withPdf(documentId: Long, purpose: DocumentPdfPurpose, block: suspend (File) -> T): DocumentPdfReadResult<T> {
            assertEquals(DocumentPdfPurpose.EXPORT, purpose)
            val file = readableFile ?: return DocumentPdfReadResult.Unavailable
            return DocumentPdfReadResult.Read(block(file))
        }
        override fun savePdf(sourceUri: OperationalUri, fileName: String): String? = null
        override fun securePdf(plainPdfPath: String): String? = plainPdfPath
        override fun <T> withReadablePdf(
            pdfPath: String,
            purpose: ReadablePdfPurpose,
            block: (File) -> T
        ): T? = readableFile?.let(block)
        override suspend fun <T> withReadablePdfSuspending(
            pdfPath: String,
            purpose: ReadablePdfPurpose,
            block: suspend (File) -> T
        ): T? {
            readableOpenCount += 1
            return readableFile?.let { block(it) }
        }
        override fun createShareablePdfCopy(pdfPath: String, purpose: ReadablePdfPurpose): File? = readableFile
        override fun isSecurePath(path: String): Boolean = path.endsWith(".bdpdf")
        override fun exists(path: String): Boolean = readableFile?.exists() == true
        override fun validatePdf(pdfPath: String): PdfValidationResult =
            PdfValidationResult.Invalid(PdfValidationError.Unreadable)
        override fun generateThumbnail(pdfPath: String): String? = null
        override fun renamePdf(currentPath: String, newName: String): String? = null
        override fun createDocumentFile(fileName: String): File = File(fileName)
        override fun deleteArtifact(path: String) = Unit
    }

    private class FakeDocumentsRepository(
        private val document: DocumentItem?
    ) : DocumentsRepository {
        override fun getDocuments(): Flow<List<DocumentItem>> = emptyFlow()
        override suspend fun getDocument(id: Long): DocumentItem? = document
        override fun getDocumentFlow(id: Long): Flow<DocumentItem?> = emptyFlow()
        override suspend fun getReadyOcrLayoutJson(id: Long): String? = null
        override suspend fun repairThumbnails(): Int = 0
        override suspend fun saveDocument(
            fileName: String,
            fileUri: String,
            thumbnailUri: String?,
            pageCount: Int,
            fileSizeBytes: Long?,
            requiresSignature: Boolean,
            sourceType: String,
            isPending: Boolean
        ): Long = error("unused")
        override suspend fun saveRestoredDocumentsAtomically(documents: List<RestoredDocumentWrite>): List<Long> =
            error("unused")
        override suspend fun renameDocument(id: Long, newName: String) = Unit
        override suspend fun renameDocumentWithNameSource(
            id: Long,
            newName: String,
            nameSource: DocumentNameSource
        ) = Unit
        override suspend fun updateDocumentNameSource(id: Long, nameSource: DocumentNameSource) = Unit
        override suspend fun deleteDocument(id: Long) = Unit
        override suspend fun deleteDocuments(ids: Collection<Long>) = Unit
        override suspend fun getExpiredPendingDraftIds(cutoffMillis: Long): List<Long> =
            throw UnsupportedOperationException("startup cleanup is not part of these tests")
        override suspend fun deleteExpiredPendingDraft(id: Long, cutoffMillis: Long): Boolean =
            throw UnsupportedOperationException("startup cleanup is not part of these tests")
        override suspend fun cleanupExpiredCaches(): Unit =
            throw UnsupportedOperationException("startup cleanup is not part of these tests")
        override suspend fun commitPendingDocument(id: Long) = Unit
        override suspend fun updateOcrStatus(id: Long, text: String?, status: OcrStatus) = Unit
        override suspend fun moveDocumentsToFolder(ids: List<Long>, folderId: Long?) = Unit
        override suspend fun updateRequiresSignature(id: Long, requiresSignature: Boolean) = Unit
        override suspend fun updateFavorite(id: Long, isFavorite: Boolean) = Unit
        override suspend fun updateDocumentStorage(id: Long, fileUri: String, thumbnailUri: String?) = Unit
        override fun getDocumentsByFolder(folderId: Long?): Flow<List<DocumentItem>> = emptyFlow()
        override suspend fun getDocumentCountByFolder(folderId: Long): Int = 0
        override suspend fun updateSmartMetadata(id: Long, category: String?, suggestedName: String?) = Unit
        override suspend fun updateOcrSuccessWithAnalysis(
            id: Long,
            text: String,
            category: String?,
            suggestedName: String?,
            analysisType: String?,
            analysisIssuer: String?,
            analysisDate: String?,
            analysisConfidence: Float?,
            analysisSignalFingerprint: String?,
            namingFinalPrivacyBand: PrivacySafetyBand?,
            namingSuppressedFieldCount: Int,
            suggestedNameBasis: SuggestedNameBasis?
        ) = Unit
        override suspend fun updateOcrSuccessWithArtifact(
            id: Long,
            text: String,
            category: String?,
            suggestedName: String?,
            analysisType: String?,
            analysisIssuer: String?,
            analysisDate: String?,
            analysisConfidence: Float?,
            analysisSignalFingerprint: String?,
            namingFinalPrivacyBand: PrivacySafetyBand?,
            namingSuppressedFieldCount: Int,
            suggestedNameBasis: SuggestedNameBasis?,
            artifact: OcrArtifactWrite,
            derivedCache: OcrDerivedCacheWrite?
        ) = Unit
        override suspend fun updateDocumentAnalysis(
            id: Long,
            category: String?,
            suggestedName: String?,
            analysisType: String?,
            analysisIssuer: String?,
            analysisDate: String?,
            analysisConfidence: Float?,
            analysisSignalFingerprint: String?,
            namingFinalPrivacyBand: PrivacySafetyBand?,
            namingSuppressedFieldCount: Int
        ) = Unit
    }
}
