package com.rafaelpaula.beamdocs.documents.data.repository

import com.rafaelpaula.beamdocs.core.artifact.ArtifactId
import com.rafaelpaula.beamdocs.core.artifact.ArtifactKind
import com.rafaelpaula.beamdocs.core.artifact.ArtifactOwner
import com.rafaelpaula.beamdocs.core.artifact.ArtifactOwnerType
import com.rafaelpaula.beamdocs.core.artifact.ArtifactRecord
import com.rafaelpaula.beamdocs.core.artifact.ArtifactRefCodec
import com.rafaelpaula.beamdocs.core.artifact.ArtifactRegistry
import com.rafaelpaula.beamdocs.core.artifact.ArtifactState
import com.rafaelpaula.beamdocs.core.artifact.DocumentPdfRef
import com.rafaelpaula.beamdocs.core.artifact.DocumentThumbnailRef
import com.rafaelpaula.beamdocs.core.common.CoroutineDispatchers
import com.rafaelpaula.beamdocs.core.file.SecureDocumentStore
import com.rafaelpaula.beamdocs.documents.data.artifact.DocumentThumbnailReplacer
import com.rafaelpaula.beamdocs.documents.data.local.DocumentEntity
import com.rafaelpaula.beamdocs.documents.data.local.DocumentsDao
import com.rafaelpaula.beamdocs.documents.data.local.artifact.ArtifactEscrowDao
import com.rafaelpaula.beamdocs.documents.data.local.artifact.ArtifactReadPathResolver
import com.rafaelpaula.beamdocs.documents.data.local.artifact.ArtifactStoragePathResolver
import com.rafaelpaula.beamdocs.documents.data.local.artifact.DocumentArtifactPaths
import com.rafaelpaula.beamdocs.documents.data.local.artifact.DocumentArtifactRefs
import com.rafaelpaula.beamdocs.documents.data.local.artifact.DocumentPdfSelector
import com.rafaelpaula.beamdocs.documents.data.local.artifact.LegacyArtifactLocatorResolver
import java.io.File
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.anyOrNull
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.verify
import org.mockito.kotlin.verifyBlocking
import org.mockito.kotlin.whenever
import kotlin.coroutines.CoroutineContext

/** Which rows a repair pass touches. What a replacement does is `DocumentThumbnailReplacerTest`. */
class DocumentThumbnailRepairTest {

    private val dao: DocumentsDao = mock()
    private val documentStore: SecureDocumentStore = mock()
    private val registry: ArtifactRegistry = mock()
    private val replacer: DocumentThumbnailReplacer = mock()
    private val pdf: File = File.createTempFile("beamdocs-repair", ".pdf")
    private lateinit var repair: DocumentThumbnailRepair

    @Before
    fun setup() = runTest {
        repair = repair(CoroutineDispatchers(Dispatchers.Unconfined, Dispatchers.Unconfined, Dispatchers.Unconfined))
        whenever(registry.recordOf(PDF_REF)).thenReturn(
            ArtifactRecord(PDF_REF, ArtifactState.REGISTERED, PDF_KEY, updatedAtMillis = 1L)
        )
        whenever(documentStore.artifactPath(PDF_KEY, ArtifactKind.DOCUMENT_PDF)).thenReturn(pdf.absolutePath)
        whenever(documentStore.exists(pdf.absolutePath)).thenReturn(true)
        whenever(documentStore.generateThumbnail(pdf.absolutePath)).thenReturn(RENDERED)
        whenever(replacer.replace(any(), any())).thenReturn(true)
    }

    @After
    fun tearDown() {
        pdf.delete()
    }

    @Test
    fun `a path-shaped thumbnail is replaced even though its file is fine`() = runTest {
        val row = row(thumbnail = "/files/Thumbnails/old.jpg")
        whenever(dao.getAllSnapshot()).thenReturn(listOf(row))
        whenever(documentStore.exists("/files/Thumbnails/old.jpg")).thenReturn(true)

        assertEquals(1, repair.repairAll())

        verifyBlocking(replacer) { replace(row, RENDERED) }
    }

    @Test
    fun `an empty thumbnail column is filled`() = runTest {
        val row = row(thumbnail = null)
        whenever(dao.getAllSnapshot()).thenReturn(listOf(row))

        assertEquals(1, repair.repairAll())

        verifyBlocking(replacer) { replace(row, RENDERED) }
    }

    @Test
    fun `a thumbnail column that already holds a ref is left alone`() = runTest {
        whenever(dao.getAllSnapshot()).thenReturn(listOf(row(thumbnail = ArtifactRefCodec.encode(THUMBNAIL_REF))))

        assertEquals(0, repair.repairAll())

        verify(documentStore, never()).generateThumbnail(any())
        verifyBlocking(replacer, never()) { replace(any(), any()) }
    }

    @Test
    fun `a row whose PDF is still a path keeps its thumbnail and gets its PDF ref minted`() = runTest {
        val row = row(pdfColumn = "/files/Documents/plain.pdf", thumbnail = "/files/Thumbnails/old.jpg")
        whenever(dao.getAllSnapshot()).thenReturn(listOf(row))
        whenever(registry.mintPendingMigration(any())).thenReturn(PDF_REF)

        assertEquals(0, repair.repairAll())

        verifyBlocking(registry) { mintPendingMigration(ArtifactOwner(ArtifactOwnerType.DOCUMENT_PDF, ID)) }
        verify(documentStore, never()).generateThumbnail(any())
        verifyBlocking(replacer, never()) { replace(any(), any()) }
    }

    @Test
    fun `a revised row whose source is a path mints the source, not the current PDF`() = runTest {
        val row = row(pdfColumn = "/files/Documents/plain.pdf", thumbnail = null).copy(
            revisionNumber = 1L,
            currentPdfRef = ArtifactRefCodec.encode(PDF_REF)
        )
        whenever(dao.getAllSnapshot()).thenReturn(listOf(row))
        whenever(registry.mintPendingMigration(any())).thenReturn(PDF_REF)

        repair.repairAll()

        verifyBlocking(registry) { mintPendingMigration(ArtifactOwner(ArtifactOwnerType.DOCUMENT_PDF, ID)) }
    }

    @Test
    fun `a row with no readable PDF is skipped`() = runTest {
        whenever(dao.getAllSnapshot()).thenReturn(listOf(row(thumbnail = null)))
        whenever(documentStore.exists(pdf.absolutePath)).thenReturn(false)

        assertEquals(0, repair.repairAll())

        verify(documentStore, never()).generateThumbnail(any())
    }

    @Test
    fun `a render that produced nothing is skipped`() = runTest {
        whenever(dao.getAllSnapshot()).thenReturn(listOf(row(thumbnail = null)))
        whenever(documentStore.generateThumbnail(pdf.absolutePath)).thenReturn(null)

        assertEquals(0, repair.repairAll())

        verifyBlocking(replacer, never()) { replace(any(), any()) }
    }

    @Test
    fun `a replacement that lost does not count and does not stop the next row`() = runTest {
        val lost = row(thumbnail = null)
        val next = row(thumbnail = null).copy(id = ID + 1)
        whenever(dao.getAllSnapshot()).thenReturn(listOf(lost, next))
        whenever(replacer.replace(lost, RENDERED)).thenReturn(false)
        whenever(replacer.replace(next, RENDERED)).thenReturn(true)

        assertEquals(1, repair.repairAll())

        verifyBlocking(replacer) { replace(next, RENDERED) }
    }

    @Test
    fun `a pass runs on the io dispatcher`() = runTest {
        val io = RecordingDispatcher()
        whenever(dao.getAllSnapshot()).thenReturn(emptyList())

        repair(CoroutineDispatchers(Dispatchers.Unconfined, io, Dispatchers.Unconfined)).repairAll()

        assertEquals(1, io.dispatchCount)
    }

    private fun repair(dispatchers: CoroutineDispatchers): DocumentThumbnailRepair {
        val locators = LegacyArtifactLocatorResolver(registry = registry, escrowDao = mock<ArtifactEscrowDao>())
        val paths = DocumentArtifactPaths(
            locators,
            ArtifactReadPathResolver(
                locators = locators,
                materializedPaths = ArtifactStoragePathResolver(registry, documentStore),
                materialization = mock()
            )
        )
        val selector = DocumentPdfSelector(dao, DocumentArtifactRefs(locators, registry), paths, documentStore, dispatchers)
        return DocumentThumbnailRepair(dao, documentStore, paths, selector, replacer, dispatchers)
    }

    private fun row(pdfColumn: String = ArtifactRefCodec.encode(PDF_REF), thumbnail: String?) = DocumentEntity(
        id = ID,
        fileName = "Synthetic.pdf",
        fileUri = pdfColumn,
        thumbnailUri = thumbnail,
        createdAt = 1L,
        pageCount = 1
    )

    private class RecordingDispatcher : CoroutineDispatcher() {
        var dispatchCount = 0
            private set

        override fun dispatch(context: CoroutineContext, block: Runnable) {
            dispatchCount += 1
            block.run()
        }
    }

    private companion object {
        const val ID = 7L
        const val PDF_KEY = "spdf-key"
        const val RENDERED = "/files/SecureThumbnails/rendered.bdthumb"
        val PDF_REF = DocumentPdfRef(ArtifactId("66666666-6666-4666-8666-666666666666"))
        val THUMBNAIL_REF = DocumentThumbnailRef(ArtifactId("55555555-5555-4555-8555-555555555555"))
    }
}
