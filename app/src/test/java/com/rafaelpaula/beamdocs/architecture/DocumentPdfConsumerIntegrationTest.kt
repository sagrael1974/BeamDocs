package com.rafaelpaula.beamdocs.architecture

import com.rafaelpaula.beamdocs.core.artifact.*
import com.rafaelpaula.beamdocs.core.common.CoroutineDispatchers
import com.rafaelpaula.beamdocs.core.common.SystemDefaultZoneClock
import com.rafaelpaula.beamdocs.core.file.*
import com.rafaelpaula.beamdocs.core.ocr.OcrTextExtractor
import com.rafaelpaula.beamdocs.documents.data.artifact.A4CopyEligibilityInspector
import com.rafaelpaula.beamdocs.documents.data.local.DocumentEntity
import com.rafaelpaula.beamdocs.documents.data.local.DocumentsDao
import com.rafaelpaula.beamdocs.documents.data.local.artifact.*
import com.rafaelpaula.beamdocs.documents.data.repository.DocumentThumbnailRepair
import com.rafaelpaula.beamdocs.documents.data.repository.DocumentsRepositoryImpl
import com.rafaelpaula.beamdocs.documents.domain.model.SOURCE_TYPE_IMPORT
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
        val f = fixture(testScheduler)

        // This same mapping supplies ShareManager's share, open-with and print operations.
        assertEquals(f.currentFile.absolutePath, f.repository.getDocument(7)?.toShareableDocument()?.pdfPath)
        val extractor = mock<OcrTextExtractor>()
        OcrDocumentExtraction(f.selector, extractor).extract(7, mock())
        verify(extractor).extract(eq(f.sourceFile.absolutePath), any())
        assertEquals(listOf(f.sourceFile.absolutePath), f.opened)

        f.currentFile.delete()
        assertFalse(f.repository.getDocument(7)!!.isFileAvailable)
        assertEquals(DocumentPdfReadResult.Unavailable, f.selector.withPdf(7, DocumentPdfPurpose.SHARE) { "never" })
        assertEquals(listOf(f.sourceFile.absolutePath, f.currentFile.absolutePath), f.opened)
    }

    @Test fun a4CopyAndThumbnailRepairReadTheCurrentRevisionNotTheSource() = runTest {
        val f = fixture(testScheduler, row = { it.copy(sourceType = SOURCE_TYPE_IMPORT, thumbnailUri = "/missing-thumbnail.png") })

        // A4 eligibility and the A4 copy both read DocumentItem.currentPdfPath of this same read.
        val document = checkNotNull(f.repository.getDocument(7))
        assertEquals(f.currentFile.absolutePath, document.currentPdfPath)
        assertFalse(A4CopyEligibilityInspector(f.store, PdfPageFormatInspector()).isEligible(document))
        assertEquals(listOf(f.currentFile.absolutePath), f.opened)

        whenever(f.dao.getAllSnapshot()).thenReturn(listOf(f.row))
        f.thumbnailRepair.repairAll()
        verify(f.backing).generateThumbnail(f.currentFile.absolutePath)
        verify(f.backing, never()).generateThumbnail(f.sourceFile.absolutePath)
    }

    private class Fixture(
        val sourceFile: File,
        val currentFile: File,
        val row: DocumentEntity,
        val dao: DocumentsDao,
        val backing: SecureDocumentStore,
        val store: SecureDocumentStore,
        val opened: MutableList<String>,
        val selector: DocumentPdfSelector,
        val repository: DocumentsRepositoryImpl,
        val thumbnailRepair: DocumentThumbnailRepair
    )

    /** Validation reads (A4) are recorded but not run: PdfRenderer does not exist on the JVM. */
    private suspend fun fixture(
        scheduler: TestCoroutineScheduler,
        row: (DocumentEntity) -> DocumentEntity = { it }
    ): Fixture {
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
                if (purpose == ReadablePdfPurpose.VALIDATION) return null
                return File(path).takeIf { it.isFile }?.let { block(it) }
            }
        }
        listOf(source to sourceFile, current to currentFile).forEach { (ref, file) ->
            whenever(registry.recordOf(ref)).thenReturn(ArtifactRecord(ref, ArtifactState.AVAILABLE, ref.id.value, updatedAtMillis = 1))
            whenever(backing.artifactPath(ref.id.value, ref.kind)).thenReturn(file.absolutePath)
        }
        val entity = row(DocumentEntity(
            id = 7, fileName = "Document.pdf", fileUri = ArtifactRefCodec.encode(source), thumbnailUri = null,
            createdAt = 1, pageCount = 1, revisionNumber = 1, currentPdfRef = ArtifactRefCodec.encode(current),
            editingPayloadRef = ArtifactRefCodec.encode(payload)
        ))
        whenever(dao.getById(7)).thenReturn(entity)
        val dispatcher = StandardTestDispatcher(scheduler)
        val dispatchers = CoroutineDispatchers(dispatcher, dispatcher, dispatcher)
        val locators = LegacyArtifactLocatorResolver()
        val paths = DocumentArtifactPaths(locators, ArtifactStoragePathResolver(registry, store))
        val selector = DocumentPdfSelector(dao, DocumentArtifactRefs(locators), paths, store, dispatchers)
        val repository = DocumentsRepositoryImpl(dao, mock(), store, paths, selector, mock(), mock(), dispatchers, clock = SystemDefaultZoneClock)
        val thumbnailRepair = DocumentThumbnailRepair(dao, store, paths, selector, mock(), dispatchers)
        return Fixture(sourceFile, currentFile, entity, dao, backing, store, opened, selector, repository, thumbnailRepair)
    }

    private fun id(value: Int) = ArtifactId("00000000-0000-4000-8000-%012d".format(value))
}
