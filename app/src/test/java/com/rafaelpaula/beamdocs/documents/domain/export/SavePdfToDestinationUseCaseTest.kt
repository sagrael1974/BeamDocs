package com.rafaelpaula.beamdocs.documents.domain.export

import com.rafaelpaula.beamdocs.core.common.CoroutineDispatchers
import com.rafaelpaula.beamdocs.documents.domain.intelligence.DocumentType
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentPdfAccess
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentPdfPurpose
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentPdfReadResult
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentQueries
import java.util.concurrent.Executors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.flow.map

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
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import org.mockito.kotlin.mock
import java.io.File

/** The production io these use cases hard-coded before B2, so these tests keep their threading. */
private val appDispatchers = CoroutineDispatchers(main = Dispatchers.Unconfined, io = Dispatchers.IO, default = Dispatchers.Default)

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
            destinationWriter = writer,
            dispatchers = appDispatchers
        )

        val result = useCase(documentId = 7L, destination = destination)

        assertEquals(SavePdfToDestinationResult.Success, result)
        assertSame(destination, writer.destination)
        assertEquals(source, writer.sourcePdf)
    }

    /** B2: the export's file work runs on the injected io, not a hard-coded one. */
    @Test
    fun invoke_writesOnTheInjectedIo() = runBlocking {
        val source = File.createTempFile("beamdocs-export-source", ".pdf").apply {
            writeBytes(byteArrayOf(1, 2, 3))
            deleteOnExit()
        }
        val io = Executors.newSingleThreadExecutor { runnable -> Thread(runnable, "b2-injected-io") }
        try {
            val writer = RecordingWriter(SavePdfToDestinationResult.Success)
            // Unconfined, not a dispatcher nobody drains: a wrong choice then runs on the test
            // thread and fails the thread assertion instead of hanging runBlocking.
            val other = Dispatchers.Unconfined
            val useCase = SavePdfToDestinationUseCase(
                documentsRepository = FakeDocumentsRepository(document = document(source.absolutePath)),
                pdfAccess = FakeSecureDocumentStore(readableFile = source),
                destinationWriter = writer,
                dispatchers = CoroutineDispatchers(main = other, io = io.asCoroutineDispatcher(), default = other)
            )

            assertEquals(SavePdfToDestinationResult.Success, useCase(documentId = 7L, destination = OperationalUri.from(mock())))
            assertEquals("b2-injected-io", writer.thread)
        } finally {
            io.shutdownNow()
        }
    }

    @Test
    fun invoke_returnsDocumentMissingWithoutOpeningStore() = runTest {
        val useCase = SavePdfToDestinationUseCase(
            documentsRepository = FakeDocumentsRepository(document = null),
            pdfAccess = FakeSecureDocumentStore(readableFile = null),
            destinationWriter = RecordingWriter(SavePdfToDestinationResult.Success),
            dispatchers = appDispatchers
        )

        val result = useCase(documentId = 7L, destination = OperationalUri.from(mock()))

        assertEquals(SavePdfToDestinationResult.DocumentMissing, result)
    }

    @Test
    fun invoke_returnsSourceUnavailableWhenStoreCannotMaterializePdf() = runTest {
        val useCase = SavePdfToDestinationUseCase(
            documentsRepository = FakeDocumentsRepository(document = document("secure/document.bdpdf")),
            pdfAccess = FakeSecureDocumentStore(readableFile = null),
            destinationWriter = RecordingWriter(SavePdfToDestinationResult.Success),
            dispatchers = appDispatchers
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
            destinationWriter = RecordingWriter(SavePdfToDestinationResult.Success),
            dispatchers = appDispatchers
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
        var thread: String? = null

        override fun writePdf(destination: OperationalUri, sourcePdf: File): SavePdfToDestinationResult {
            // Coroutine debug mode appends " @coroutine#n" to the thread name.
            thread = Thread.currentThread().name.substringBefore(" @")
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
    ) : DocumentQueries {
        override fun getDocuments(): Flow<List<DocumentItem>> = emptyFlow()
        override suspend fun getDocument(id: Long): DocumentItem? = document
        override fun getDocumentFlow(id: Long, resolveReadableThumbnail: Boolean): Flow<DocumentItem?> = emptyFlow()
        override suspend fun getDocumentCountByFolder(folderId: Long): Int = 0

        override fun getRecentDocuments(limit: Int): Flow<List<DocumentItem>> =
            getDocuments().map { documents -> documents.take(limit.coerceAtLeast(0)) }
        override fun getDocumentCount(): Flow<Int> = getDocuments().map { documents -> documents.size }
        override suspend fun getDocumentSnapshot(id: Long, resolveReadableThumbnail: Boolean): DocumentItem? =
            getDocument(id)
        override suspend fun resolveReadableThumbnail(thumbnailRef: String?): String? = null
    }
}
