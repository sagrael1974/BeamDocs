package com.rafaelpaula.beamdocs.architecture

import com.rafaelpaula.beamdocs.core.artifact.*
import com.rafaelpaula.beamdocs.core.common.CoroutineDispatchers
import com.rafaelpaula.beamdocs.core.file.*
import com.rafaelpaula.beamdocs.core.ocr.OcrTextExtractor
import com.rafaelpaula.beamdocs.documents.data.local.DocumentEntity
import com.rafaelpaula.beamdocs.documents.data.local.DocumentsDao
import com.rafaelpaula.beamdocs.documents.data.local.artifact.*
import com.rafaelpaula.beamdocs.documents.data.repository.DocumentsRepositoryImpl
import com.rafaelpaula.beamdocs.documents.domain.repository.*
import com.rafaelpaula.beamdocs.documents.ui.contract.toShareableDocument
import com.rafaelpaula.beamdocs.ocr.data.worker.OcrDocumentExtraction
import kotlinx.coroutines.test.*
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.mockito.kotlin.*
import java.io.File

class DocumentPdfConsumerIntegrationTest {
    @get:Rule val folder = TemporaryFolder()

    @Test fun realRepositoryFeedsCurrentToExternalActionsAndRecognitionReadsSourceWithoutFallback() = runTest {
        val sourceFile = folder.newFile("source.pdf")
        val currentFile = folder.newFile("current.pdf")
        val source = DocumentPdfRef(id(1))
        val current = DocumentPdfRef(id(2))
        val payload = DocumentTextArtifactRef(id(3))
        val dao = mock<DocumentsDao>()
        val registry = mock<ArtifactRegistry>()
        val backing = mock<SecureDocumentStore>()
        val opened = mutableListOf<String>()
        val store = object : SecureDocumentStore by backing {
            override fun exists(path: String) = File(path).isFile
            override suspend fun <T> withReadablePdfSuspending(path: String, purpose: ReadablePdfPurpose, block: suspend (File) -> T): T? {
                opened += path
                return File(path).takeIf { it.isFile }?.let { block(it) }
            }
        }
        listOf(source to sourceFile, current to currentFile).forEach { (ref, file) ->
            whenever(registry.recordOf(ref)).thenReturn(ArtifactRecord(ref, ArtifactState.AVAILABLE, ref.id.value, updatedAtMillis = 1))
            whenever(backing.artifactPath(ref.id.value, ref.kind)).thenReturn(file.absolutePath)
        }
        whenever(dao.getById(7)).thenReturn(DocumentEntity(
            id = 7, fileName = "Document.pdf", fileUri = ArtifactRefCodec.encode(source), thumbnailUri = null,
            createdAt = 1, pageCount = 1, revisionNumber = 1, currentPdfRef = ArtifactRefCodec.encode(current),
            editingPayloadRef = ArtifactRefCodec.encode(payload)
        ))
        val dispatcher = StandardTestDispatcher(testScheduler)
        val dispatchers = CoroutineDispatchers(dispatcher, dispatcher, dispatcher)
        val locators = LegacyArtifactLocatorResolver(registry)
        val paths = DocumentArtifactPaths(locators, ArtifactReadPathResolver(locators, ArtifactStoragePathResolver(registry, store), mock()))
        val selector = DocumentPdfSelector(dao, DocumentArtifactRefs(locators, registry), paths, store, dispatchers)
        val repository = DocumentsRepositoryImpl(dao, mock(), store, paths, selector, mock(), mock(), dispatchers)

        // This same mapping supplies ShareManager's share, open-with and print operations.
        assertEquals(currentFile.absolutePath, repository.getDocument(7)?.toShareableDocument()?.pdfPath)
        val extractor = mock<OcrTextExtractor>()
        OcrDocumentExtraction(selector, extractor).extract(7, mock())
        verify(extractor).extract(eq(sourceFile.absolutePath), any())
        assertEquals(listOf(sourceFile.absolutePath), opened)

        currentFile.delete()
        assertFalse(repository.getDocument(7)!!.isFileAvailable)
        assertEquals(DocumentPdfReadResult.Unavailable, selector.withPdf(7, DocumentPdfPurpose.SHARE) { "never" })
        assertEquals(listOf(sourceFile.absolutePath, currentFile.absolutePath), opened)
    }

    private fun id(value: Int) = ArtifactId("00000000-0000-4000-8000-%012d".format(value))
}
