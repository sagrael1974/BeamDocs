package com.rafaelpaula.beamdocs.documents.data.repository

import com.rafaelpaula.beamdocs.backup.domain.AutoBackupScheduler
import com.rafaelpaula.beamdocs.core.artifact.ArtifactRegistry
import com.rafaelpaula.beamdocs.core.common.CoroutineDispatchers
import com.rafaelpaula.beamdocs.core.file.SecureDocumentStore
import com.rafaelpaula.beamdocs.documents.data.artifact.DocumentDeleter
import com.rafaelpaula.beamdocs.documents.data.local.DocumentEntity
import com.rafaelpaula.beamdocs.documents.data.local.DocumentsDao
import com.rafaelpaula.beamdocs.documents.data.local.artifact.ArtifactEscrowDao
import com.rafaelpaula.beamdocs.documents.data.local.artifact.ArtifactReadPathResolver
import com.rafaelpaula.beamdocs.documents.data.local.artifact.ArtifactStoragePathResolver
import com.rafaelpaula.beamdocs.documents.data.local.artifact.DocumentArtifactPaths
import com.rafaelpaula.beamdocs.documents.data.local.artifact.DocumentArtifactRefs
import com.rafaelpaula.beamdocs.documents.data.local.artifact.DocumentPdfSelector
import com.rafaelpaula.beamdocs.documents.data.local.artifact.LegacyArtifactLocatorResolver
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentNameSource
import com.rafaelpaula.beamdocs.documents.domain.model.OcrStatus
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.yield
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.anyOrNull
import org.mockito.kotlin.doSuspendableAnswer
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.stub
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever
import java.io.File

/**
 * A write that owns a few columns must not put back the others. Each test lets a concurrent change
 * land between the repository's read and its write (or, where the write no longer reads, right
 * before it) and checks that the change survives. Room's own handling of the SQL is proven in
 * `DocumentsDaoTargetedWritesTest`; this proves which columns each operation claims.
 */
class DocumentRowWritesTest {

    private val dao: DocumentsDao = mock()
    private val documentStore: SecureDocumentStore = mock()
    private val registry: ArtifactRegistry = mock()
    private lateinit var repository: DocumentsRepositoryImpl
    private val tempFiles = mutableListOf<File>()

    @Before
    fun setup() {
        val locators = LegacyArtifactLocatorResolver(registry = registry, escrowDao = mock<ArtifactEscrowDao>())
        val paths = DocumentArtifactPaths(
            locators,
            ArtifactReadPathResolver(
                locators = locators,
                materializedPaths = ArtifactStoragePathResolver(registry, documentStore),
                materialization = mock()
            )
        )
        val dispatchers = CoroutineDispatchers(Dispatchers.Unconfined, Dispatchers.Unconfined, Dispatchers.Unconfined)
        whenever(documentStore.exists(any())).thenAnswer { File(it.arguments[0] as String).exists() }
        repository = DocumentsRepositoryImpl(
            dao = dao,
            artifactDao = mock(),
            documentStore = documentStore,
            artifactPaths = paths,
            pdfSelector = DocumentPdfSelector(dao, DocumentArtifactRefs(locators, registry), paths, documentStore, dispatchers),
            autoBackupScheduler = mock<AutoBackupScheduler>(),
            documentDeleter = mock<DocumentDeleter>(),
            dispatchers = dispatchers
        )
    }

    @After
    fun tearDown() {
        tempFiles.forEach { it.delete() }
    }

    @Test
    fun `an OCR status write leaves a Save that landed after OCR started in place`() = runTest {
        val row = RowBehindDao(
            draft().copy(extractedText = "old text", ocrStatus = OcrStatus.DONE, category = "bank", suggestedName = "Smart")
        )
        row.install()
        row.concurrently { it.copy(isPending = false, fileName = "Saved.pdf", nameSource = DocumentNameSource.USER, folderId = 3L) }

        repository.updateOcrStatus(ID, null, OcrStatus.PROCESSING)

        val stored = row.current
        assertFalse("the Save must stay committed", stored.isPending)
        assertEquals("Saved.pdf", stored.fileName)
        assertEquals(DocumentNameSource.USER, stored.nameSource)
        assertEquals(3L, stored.folderId)
        assertEquals(OcrStatus.PROCESSING, stored.ocrStatus)
        assertNull(stored.extractedText)
        assertNull("a status that is not DONE clears the analysis", stored.category)
        assertNull(stored.suggestedName)
    }

    @Test
    fun `an OCR status write leaves a revision change that landed after OCR started in place`() = runTest {
        val row = RowBehindDao(committed())
        row.install()
        row.concurrently { it.copy(revisionNumber = 2L, currentPdfRef = "dpdf:current", requiresSignature = true) }

        repository.updateOcrStatus(ID, "partial", OcrStatus.FAILED)

        assertEquals(2L, row.current.revisionNumber)
        assertEquals("dpdf:current", row.current.currentPdfRef)
        assertTrue(row.current.requiresSignature)
        assertEquals("partial", row.current.extractedText)
    }

    @Test
    fun `a legacy rename leaves a folder move and OCR result that landed after its read in place`() = runTest {
        val legacy = tempFile("legacy", ".pdf")
        val row = RowBehindDao(committed().copy(fileUri = legacy.absolutePath))
        row.install()
        row.concurrently { it.copy(folderId = 4L, ocrStatus = OcrStatus.DONE, extractedText = "text", isFavorite = true) }
        whenever(documentStore.renamePdf(legacy.absolutePath, "New Name")).thenReturn("secure/New Name.bdpdf")

        repository.renameDocument(ID, "New Name")

        val stored = row.current
        assertEquals("New Name.bdpdf", stored.fileName)
        assertEquals("secure/New Name.bdpdf", stored.fileUri)
        assertEquals(DocumentNameSource.USER, stored.nameSource)
        assertEquals(4L, stored.folderId)
        assertEquals(OcrStatus.DONE, stored.ocrStatus)
        assertEquals("text", stored.extractedText)
        assertTrue(stored.isFavorite)
    }

    private fun draft() = committed().copy(isPending = true)

    private fun committed() = DocumentEntity(
        id = ID,
        fileName = "Draft.pdf",
        fileUri = "drafts/draft.pdf",
        thumbnailUri = null,
        createdAt = 1L,
        pageCount = 1
    )

    private fun tempFile(prefix: String, suffix: String): File =
        File.createTempFile("beamdocs-$prefix", suffix).also(tempFiles::add)

    /**
     * One documents row (plus [others] for the snapshot reads) behind the mocked DAO. A concurrent
     * change set with [concurrently] lands right after the next read, or right before the next write
     * when the operation no longer reads at all. Each targeted write applies only the columns its
     * SQL names.
     */
    private inner class RowBehindDao(
        var current: DocumentEntity,
        others: List<DocumentEntity> = emptyList()
    ) {
        var others: List<DocumentEntity> = others
            private set
        private var pending: ((DocumentEntity) -> DocumentEntity)? = null

        fun concurrently(change: (DocumentEntity) -> DocumentEntity) {
            pending = change
        }

        private fun land() {
            pending?.let { change -> current = change(current) }
            pending = null
        }

        private fun write(id: Long, change: (DocumentEntity) -> DocumentEntity) {
            land()
            if (id == current.id) {
                current = change(current)
            } else {
                others = others.map { if (it.id == id) change(it) else it }
            }
        }

        private fun rowOf(id: Long): DocumentEntity? = if (id == current.id) current else others.firstOrNull { it.id == id }

        suspend fun install() {
            whenever(dao.getById(any())).thenAnswer { invocation ->
                val snapshot = rowOf(invocation.arguments[0] as Long)
                land()
                snapshot
            }
            whenever(dao.getAllSnapshot()).thenAnswer {
                val snapshot = listOf(current) + others
                land()
                snapshot
            }
            whenever(dao.updateOcrStatus(any(), anyOrNull(), any(), any())).thenAnswer { invocation ->
                val clear = invocation.arguments[3] as Boolean
                write(invocation.arguments[0] as Long) { row ->
                    row.copy(
                        extractedText = invocation.arguments[1] as String?,
                        ocrStatus = invocation.arguments[2] as OcrStatus,
                        category = row.category.takeUnless { clear },
                        suggestedName = row.suggestedName.takeUnless { clear },
                        analysisType = row.analysisType.takeUnless { clear },
                        analysisIssuer = row.analysisIssuer.takeUnless { clear },
                        analysisDate = row.analysisDate.takeUnless { clear },
                        analysisConfidence = row.analysisConfidence.takeUnless { clear },
                        analysisSignalFingerprint = row.analysisSignalFingerprint.takeUnless { clear },
                        namingFinalPrivacyBand = row.namingFinalPrivacyBand.takeUnless { clear },
                        namingSuppressedFieldCount = if (clear) 0 else row.namingSuppressedFieldCount
                    )
                }
            }
            whenever(dao.updateLegacyRename(any(), any(), any(), any())).thenAnswer { invocation ->
                write(invocation.arguments[0] as Long) { row ->
                    row.copy(
                        fileName = invocation.arguments[1] as String,
                        nameSource = invocation.arguments[2] as DocumentNameSource,
                        fileUri = invocation.arguments[3] as String
                    )
                }
            }
        }
    }

    private companion object {
        const val ID = 7L
        const val OTHER_ID = 8L
    }
}
