package com.rafaelpaula.beamdocs.documents.data.repository

import com.rafaelpaula.beamdocs.documents.data.local.artifact.DocumentPdfSelector

import com.rafaelpaula.beamdocs.backup.domain.AutoBackupScheduler
import com.rafaelpaula.beamdocs.core.artifact.ArtifactId
import com.rafaelpaula.beamdocs.core.artifact.ArtifactOwner
import com.rafaelpaula.beamdocs.core.artifact.ArtifactOwnerType
import com.rafaelpaula.beamdocs.core.artifact.ArtifactRecord
import com.rafaelpaula.beamdocs.core.artifact.ArtifactRef
import com.rafaelpaula.beamdocs.core.artifact.ArtifactRefCodec
import com.rafaelpaula.beamdocs.core.artifact.ArtifactRegistry
import com.rafaelpaula.beamdocs.core.artifact.ArtifactState
import com.rafaelpaula.beamdocs.core.artifact.DocumentPdfRef
import com.rafaelpaula.beamdocs.core.artifact.DocumentTextArtifactRef
import com.rafaelpaula.beamdocs.core.artifact.DocumentThumbnailRef
import com.rafaelpaula.beamdocs.core.common.CoroutineDispatchers
import com.rafaelpaula.beamdocs.core.file.SecureDocumentStore
import com.rafaelpaula.beamdocs.core.file.SecureTextArtifactKind
import com.rafaelpaula.beamdocs.documents.data.artifact.DocumentDeleter
import com.rafaelpaula.beamdocs.documents.data.local.DocumentEntity
import com.rafaelpaula.beamdocs.documents.data.local.DocumentOcrArtifactEntity
import com.rafaelpaula.beamdocs.documents.data.local.DocumentOcrArtifactDao
import com.rafaelpaula.beamdocs.documents.data.local.DocumentOcrArtifactStatus
import com.rafaelpaula.beamdocs.documents.data.local.DocumentOcrDerivedCacheEntity
import com.rafaelpaula.beamdocs.documents.data.local.DocumentsDao
import com.rafaelpaula.beamdocs.documents.data.local.artifact.ArtifactReadPathResolver
import com.rafaelpaula.beamdocs.documents.data.local.artifact.ArtifactEscrowDao
import com.rafaelpaula.beamdocs.documents.domain.migration.ArtifactMaterializationScheduler
import com.rafaelpaula.beamdocs.documents.data.local.artifact.ArtifactStoragePathResolver
import com.rafaelpaula.beamdocs.documents.data.local.artifact.DocumentArtifactPaths
import com.rafaelpaula.beamdocs.documents.data.local.artifact.DocumentArtifactRefs
import com.rafaelpaula.beamdocs.documents.data.local.artifact.LegacyArtifactLocatorResolver
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentNameSource
import com.rafaelpaula.beamdocs.documents.domain.model.OcrStatus
import com.rafaelpaula.beamdocs.documents.domain.model.SOURCE_TYPE_IMPORT
import com.rafaelpaula.beamdocs.documents.domain.model.SOURCE_TYPE_RESTORE
import com.rafaelpaula.beamdocs.documents.domain.model.SOURCE_TYPE_SCAN
import com.rafaelpaula.beamdocs.documents.domain.repository.RestoredDocumentWrite
import com.rafaelpaula.beamdocs.documents.domain.repository.RestoredRevisionWrite
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentCreationLimit
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentCreationRequest
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentCreationResult
import com.rafaelpaula.beamdocs.documents.domain.repository.OcrArtifactWrite
import com.rafaelpaula.beamdocs.documents.domain.repository.OcrDerivedCacheWrite
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Before
import org.junit.Test
import org.mockito.kotlin.*
import java.io.File
import kotlin.coroutines.CoroutineContext

@OptIn(ExperimentalCoroutinesApi::class)
class DocumentsRepositoryImplTest {

    private lateinit var dao: DocumentsDao
    private lateinit var artifactDao: DocumentOcrArtifactDao
    private lateinit var documentStore: SecureDocumentStore
    private lateinit var registry: ArtifactRegistry
    private lateinit var escrowDao: ArtifactEscrowDao
    private lateinit var artifactPaths: DocumentArtifactPaths
    private lateinit var artifactRefs: DocumentArtifactRefs
    private lateinit var autoBackupScheduler: AutoBackupScheduler
    private lateinit var documentDeleter: DocumentDeleter
    private lateinit var repository: DocumentsRepositoryImpl

    @Before
    fun setup() {
        dao = mock()
        artifactDao = mock()
        documentStore = mock()
        registry = mock()
        escrowDao = mock()
        val materializationScheduler: ArtifactMaterializationScheduler = mock()
        val locators = LegacyArtifactLocatorResolver(
            registry = registry,
            escrowDao = escrowDao
        )
        artifactPaths = DocumentArtifactPaths(
            locators,
            ArtifactReadPathResolver(
                locators = locators,
                materializedPaths = ArtifactStoragePathResolver(registry, documentStore),
                materialization = materializationScheduler
            )
        )
        artifactRefs = DocumentArtifactRefs(locators = locators, registry = registry)
        autoBackupScheduler = mock()
        documentDeleter = mock()
        whenever(documentStore.exists(any())).thenAnswer { invocation ->
            File(invocation.arguments[0] as String).exists()
        }
        whenever(documentStore.readableThumbnailPath(any())).thenAnswer { invocation ->
            invocation.arguments[0] as String
        }
        whenever(documentStore.saveTextArtifact(any(), any(), any())).thenAnswer { invocation ->
            val kind = invocation.arguments[1] as SecureTextArtifactKind
            val text = invocation.arguments[2] as String
            secureRef(kind, text)
        }
        whenever(documentStore.readTextArtifact(anyOrNull())).thenAnswer { invocation ->
            invocation.arguments[0] as? String
        }
        repository = DocumentsRepositoryImpl(
            dao = dao,
            artifactDao = artifactDao,
            documentStore = documentStore,
            artifactPaths = artifactPaths,
            pdfSelector = DocumentPdfSelector(dao, artifactRefs, artifactPaths, documentStore, testDispatchers()),
            autoBackupScheduler = autoBackupScheduler,
            documentDeleter = documentDeleter,
            dispatchers = testDispatchers()
        )
    }

    @Test
    fun `saveDocument inserts entity into dao`() = runTest {
        val fileName = "test.pdf"
        val fileUri = "path/to/test.pdf"
        val thumbUri = "path/to/thumb.jpg"
        val pageCount = 5

        repository.saveDocument(fileName, fileUri, thumbUri, pageCount)

        verify(dao).insert(argThat {
            this.fileName == fileName &&
            this.nameSource == DocumentNameSource.GENERATED &&
            this.fileUri == fileUri &&
            this.thumbnailUri == thumbUri &&
            this.pageCount == pageCount
        })
        verify(autoBackupScheduler, never()).enqueueNewPdf(any())
    }

    @Test
    fun `saveDocument marks imports as generated names`() = runTest {
        repository.saveDocument(
            fileName = "import.pdf",
            fileUri = "secure/import.pdf",
            thumbnailUri = null,
            pageCount = 1,
            sourceType = SOURCE_TYPE_IMPORT
        )

        verify(dao).insert(argThat {
            fileName == "import.pdf" && nameSource == DocumentNameSource.GENERATED
        })
    }

    @Test
    fun `saveDocument can insert pending draft`() = runTest {
        repository.saveDocument(
            fileName = "draft.pdf",
            fileUri = "path/to/draft.pdf",
            thumbnailUri = null,
            pageCount = 2,
            isPending = true
        )

        verify(dao).insert(argThat {
            fileName == "draft.pdf" &&
                nameSource == DocumentNameSource.GENERATED &&
                isPending
        })
        verify(autoBackupScheduler, never()).enqueueNewPdf(any())
    }

    @Test
    fun `createDocumentWithinLimit delegates committed creation to atomic dao operation`() = runTest {
        whenever(dao.createCommittedDocumentWithinLimit(any(), any())).thenReturn(
            DocumentCreationResult.Created(42L)
        )

        val result = repository.createDocumentWithinLimit(
            request = DocumentCreationRequest(
                fileName = "new.pdf",
                fileUri = "secure/new.pdf",
                thumbnailUri = "secure/new.jpg",
                pageCount = 1
            ),
            limit = DocumentCreationLimit.Free(60)
        )

        org.junit.Assert.assertEquals(DocumentCreationResult.Created(42L), result)
        verify(dao).createCommittedDocumentWithinLimit(
            entity = argThat {
                fileName == "new.pdf" &&
                    fileUri == "secure/new.pdf" &&
                    thumbnailUri == "secure/new.jpg" &&
                    !isPending
            },
            limit = eq(DocumentCreationLimit.Free(60))
        )
    }

    @Test
    fun `saveRestoredDocumentsAtomically keeps restored names user owned`() = runTest {
        val restored = RestoredDocumentWrite(
            fileName = "Restored.pdf",
            fileRef = "dpdf:00000000-0000-4000-8000-000000000002",
            thumbnailRef = null,
            pageCount = 1,
            sourceType = SOURCE_TYPE_RESTORE,
            folderId = 7L,
            isFavorite = true
        )

        repository.saveRestoredDocumentsAtomically(listOf(restored))

        verify(dao).insertAllAtomically(argThat { entities ->
            entities.single().nameSource == DocumentNameSource.USER &&
                entities.single().folderId == 7L &&
                entities.single().isFavorite
        })
    }

    @Test
    fun `an edited restored document lands with its revision columns and a plain one at revision 0`() = runTest {
        val plain = RestoredDocumentWrite(
            fileName = "Plain.pdf",
            fileRef = "dpdf:00000000-0000-4000-8000-000000000001",
            thumbnailRef = null,
            pageCount = 1,
            sourceType = SOURCE_TYPE_RESTORE
        )
        val edited = plain.copy(
            fileName = "Filled.pdf",
            fileRef = "dpdf:00000000-0000-4000-8000-000000000002",
            revision = RestoredRevisionWrite(
                revision = 4,
                currentRef = "dpdf:00000000-0000-4000-8000-000000000003",
                elementsRef = "dtxt:00000000-0000-4000-8000-000000000004",
                signatureRef = "dthm:00000000-0000-4000-8000-000000000005"
            )
        )

        repository.saveRestoredDocumentsAtomically(listOf(plain, edited))

        verify(dao).insertAllAtomically(argThat { entities ->
            val (first, second) = entities
            first.revisionNumber == 0L && first.currentPdfRef == null && first.editingPayloadRef == null &&
                first.signatureSnapshotRef == null &&
                second.fileUri == "dpdf:00000000-0000-4000-8000-000000000002" && second.revisionNumber == 4L &&
                second.currentPdfRef == "dpdf:00000000-0000-4000-8000-000000000003" &&
                second.editingPayloadRef == "dtxt:00000000-0000-4000-8000-000000000004" &&
                second.signatureSnapshotRef == "dthm:00000000-0000-4000-8000-000000000005"
        })
    }

    @Test
    fun `commitPendingDocument marks document committed and enqueues auto backup`() = runTest {
        repository.commitPendingDocument(42L)

        verify(dao).markCommitted(42L)
        verify(autoBackupScheduler).enqueueNewPdf(42L)
    }

    @Test
    fun `commitPendingDocumentWithinLimit schedules backup only after an atomic commit`() = runTest {
        whenever(dao.commitPendingDocumentWithinLimit(42L, DocumentCreationLimit.Free(60))).thenReturn(
            DocumentCreationResult.Committed(42L)
        )

        val result = repository.commitPendingDocumentWithinLimit(
            id = 42L,
            limit = DocumentCreationLimit.Free(60)
        )

        org.junit.Assert.assertEquals(DocumentCreationResult.Committed(42L), result)
        verify(autoBackupScheduler).enqueueNewPdf(42L)
    }

    @Test
    fun `commitPendingDocumentWithinLimit does not schedule backup when capacity is reached`() = runTest {
        whenever(dao.commitPendingDocumentWithinLimit(42L, DocumentCreationLimit.Free(60))).thenReturn(
            DocumentCreationResult.LimitReached
        )

        val result = repository.commitPendingDocumentWithinLimit(
            id = 42L,
            limit = DocumentCreationLimit.Free(60)
        )

        org.junit.Assert.assertEquals(DocumentCreationResult.LimitReached, result)
        verify(autoBackupScheduler, never()).enqueueNewPdf(any())
    }

    @Test
    fun `getDocumentFlow observes single document updates`() = runTest {
        val entity = DocumentEntity(
            id = 5L,
            fileName = "observed.pdf",
            fileUri = "path/to/observed.pdf",
            thumbnailUri = null,
            createdAt = 10L,
            pageCount = 1
        )
        whenever(dao.observeById(5L)).thenReturn(flowOf(entity))
        whenever(documentStore.exists(entity.fileUri)).thenReturn(true)

        val observed = repository.getDocumentFlow(5L).first()

        org.junit.Assert.assertEquals(5L, observed?.id)
        org.junit.Assert.assertEquals("observed.pdf", observed?.fileName)
        org.junit.Assert.assertTrue(observed?.isFileAvailable == true)
        verify(dao).observeById(5L)
        verify(dao, never()).update(any())
        verify(documentStore, never()).generateThumbnail(any())
    }

    @Test
    fun `getDocuments keeps stored thumbnail refs without resolving readable thumbnails`() = runTest {
        val duplicateThumbnail = "thumbs/Scan 2026-05-28 07-40.jpg"
        val firstEntity = DocumentEntity(
            id = 1L,
            fileName = "First.pdf",
            fileUri = "missing-first.pdf",
            thumbnailUri = duplicateThumbnail,
            createdAt = 0L,
            pageCount = 1
        )
        val secondEntity = DocumentEntity(
            id = 2L,
            fileName = "Second.pdf",
            fileUri = "missing-second.pdf",
            thumbnailUri = duplicateThumbnail,
            createdAt = 1L,
            pageCount = 1
        )
        whenever(dao.getAll()).thenReturn(flowOf(listOf(firstEntity, secondEntity)))

        val documents = repository.getDocuments().first()

        org.junit.Assert.assertEquals(duplicateThumbnail, documents[0].thumbnailRef)
        org.junit.Assert.assertEquals(duplicateThumbnail, documents[1].thumbnailRef)
        org.junit.Assert.assertNull(documents[0].thumbnailUri)
        org.junit.Assert.assertNull(documents[1].thumbnailUri)
        verify(dao, never()).update(any())
        verify(documentStore, never()).generateThumbnail(any())
        verify(documentStore, never()).readableThumbnailPath(any())
    }

    @Test
    fun `getDocuments maps thumbnail refs on io dispatcher without resolving readable thumbnails`() = runTest {
        val ioDispatcher = RecordingDispatcher()
        repository = DocumentsRepositoryImpl(
            dao = dao,
            artifactDao = artifactDao,
            documentStore = documentStore,
            artifactPaths = artifactPaths,
            pdfSelector = DocumentPdfSelector(dao, artifactRefs, artifactPaths, documentStore, testDispatchers()),
            autoBackupScheduler = autoBackupScheduler,
            documentDeleter = documentDeleter,
            dispatchers = testDispatchers(io = ioDispatcher)
        )
        val entity = DocumentEntity(
            id = 1L,
            fileName = "First.pdf",
            fileUri = "secure/first.bdpdf",
            thumbnailUri = "secure/first.bdthumb",
            createdAt = 0L,
            pageCount = 1
        )
        whenever(dao.getAll()).thenReturn(flowOf(listOf(entity)))
        whenever(documentStore.readableThumbnailPath("secure/first.bdthumb")).thenReturn("cache/readable-first.jpg")

        val result = repository.getDocuments().first()

        org.junit.Assert.assertEquals("secure/first.bdthumb", result.single().thumbnailRef)
        org.junit.Assert.assertNull(result.single().thumbnailUri)
        org.junit.Assert.assertEquals(1, ioDispatcher.dispatchCount)
        verify(documentStore, never()).readableThumbnailPath(any())
    }

    @Test
    fun `getDocumentsByFolder keeps stored thumbnail refs without resolving readable thumbnails`() = runTest {
        val entity = DocumentEntity(
            id = 1L,
            fileName = "Folder doc.pdf",
            fileUri = "secure/folder-doc.bdpdf",
            thumbnailUri = "secure/folder-doc.bdthumb",
            createdAt = 0L,
            pageCount = 1,
            folderId = 10L
        )
        whenever(dao.getByFolderId(10L)).thenReturn(flowOf(listOf(entity)))
        whenever(documentStore.readableThumbnailPath("secure/folder-doc.bdthumb")).thenReturn("cache/folder-doc.jpg")

        val result = repository.getDocumentsByFolder(10L).first()

        org.junit.Assert.assertEquals("secure/folder-doc.bdthumb", result.single().thumbnailRef)
        org.junit.Assert.assertNull(result.single().thumbnailUri)
        verify(documentStore, never()).readableThumbnailPath(any())
    }

    @Test
    fun `getDocument resolves readable thumbnail and keeps stored thumbnail ref`() = runTest {
        val entity = DocumentEntity(
            id = 1L,
            fileName = "Detail.pdf",
            fileUri = "secure/detail.bdpdf",
            thumbnailUri = "secure/detail.bdthumb",
            createdAt = 0L,
            pageCount = 1
        )
        whenever(dao.getById(1L)).thenReturn(entity)
        whenever(documentStore.exists(entity.fileUri)).thenReturn(true)
        whenever(documentStore.readableThumbnailPath("secure/detail.bdthumb")).thenReturn("cache/detail.jpg")

        val result = repository.getDocument(1L)

        org.junit.Assert.assertEquals("secure/detail.bdthumb", result?.thumbnailRef)
        org.junit.Assert.assertEquals("cache/detail.jpg", result?.thumbnailUri)
        org.junit.Assert.assertTrue(result?.isFileAvailable == true)
        verify(documentStore).exists(entity.fileUri)
        verify(documentStore).readableThumbnailPath("secure/detail.bdthumb")
    }

    @Test
    fun `getDocumentSnapshot can skip readable thumbnail resolution for viewer warmup`() = runTest {
        val entity = DocumentEntity(
            id = 1L,
            fileName = "Detail.pdf",
            fileUri = "secure/detail.bdpdf",
            thumbnailUri = "secure/detail.bdthumb",
            createdAt = 0L,
            pageCount = 1
        )
        whenever(dao.getById(1L)).thenReturn(entity)
        whenever(documentStore.readableThumbnailPath("secure/detail.bdthumb")).thenReturn("cache/detail.jpg")

        val result = repository.getDocumentSnapshot(
            id = 1L,
            resolveReadableThumbnail = false
        )

        org.junit.Assert.assertEquals("secure/detail.bdthumb", result?.thumbnailRef)
        org.junit.Assert.assertNull(result?.thumbnailUri)
        verify(documentStore, never()).readableThumbnailPath(any())
    }

    @Test
    fun `getDocumentFlow resolves readable thumbnail and keeps stored thumbnail ref`() = runTest {
        val entity = DocumentEntity(
            id = 1L,
            fileName = "Detail flow.pdf",
            fileUri = "secure/detail-flow.bdpdf",
            thumbnailUri = "secure/detail-flow.bdthumb",
            createdAt = 0L,
            pageCount = 1
        )
        whenever(dao.observeById(1L)).thenReturn(flowOf(entity))
        whenever(documentStore.exists(entity.fileUri)).thenReturn(true)
        whenever(documentStore.readableThumbnailPath("secure/detail-flow.bdthumb")).thenReturn("cache/detail-flow.jpg")

        val result = repository.getDocumentFlow(1L).first()

        org.junit.Assert.assertEquals("secure/detail-flow.bdthumb", result?.thumbnailRef)
        org.junit.Assert.assertEquals("cache/detail-flow.jpg", result?.thumbnailUri)
        org.junit.Assert.assertTrue(result?.isFileAvailable == true)
        verify(documentStore).exists(entity.fileUri)
        verify(documentStore).readableThumbnailPath("secure/detail-flow.bdthumb")
    }

    @Test
    fun `getDocumentFlow can skip readable thumbnail resolution for preview-first detail`() = runTest {
        val entity = DocumentEntity(
            id = 1L,
            fileName = "Detail flow.pdf",
            fileUri = "secure/detail-flow.bdpdf",
            thumbnailUri = "secure/detail-flow.bdthumb",
            createdAt = 0L,
            pageCount = 1
        )
        whenever(dao.observeById(1L)).thenReturn(flowOf(entity))
        whenever(documentStore.exists(entity.fileUri)).thenReturn(true)
        whenever(documentStore.readableThumbnailPath("secure/detail-flow.bdthumb")).thenReturn("cache/detail-flow.jpg")

        val result = repository.getDocumentFlow(
            id = 1L,
            resolveReadableThumbnail = false
        ).first()

        org.junit.Assert.assertEquals("secure/detail-flow.bdthumb", result?.thumbnailRef)
        org.junit.Assert.assertNull(result?.thumbnailUri)
        org.junit.Assert.assertTrue(result?.isFileAvailable == true)
        verify(documentStore).exists(entity.fileUri)
        verify(documentStore, never()).readableThumbnailPath(any())
    }

    @Test
    fun `getDocumentFlow emits unavailable document without resolving its thumbnail`() = runTest {
        val entity = DocumentEntity(
            id = 1L,
            fileName = "Missing detail.pdf",
            fileUri = "secure/missing-detail.bdpdf",
            thumbnailUri = "secure/missing-detail.bdthumb",
            createdAt = 0L,
            pageCount = 1
        )
        whenever(dao.observeById(1L)).thenReturn(flowOf(entity))
        whenever(documentStore.exists(entity.fileUri)).thenReturn(false)

        val result = repository.getDocumentFlow(1L).first()

        org.junit.Assert.assertFalse(result?.isFileAvailable == true)
        org.junit.Assert.assertEquals("secure/missing-detail.bdthumb", result?.thumbnailRef)
        org.junit.Assert.assertNull(result?.thumbnailUri)
        verify(documentStore).exists(entity.fileUri)
        verify(documentStore, never()).readableThumbnailPath(any())
    }

    @Test
    fun `resolveReadableThumbnail returns null for null or blank refs without store work`() = runTest {
        org.junit.Assert.assertNull(repository.resolveReadableThumbnail(null))
        org.junit.Assert.assertNull(repository.resolveReadableThumbnail(""))
        org.junit.Assert.assertNull(repository.resolveReadableThumbnail("   "))

        verify(documentStore, never()).readableThumbnailPath(any())
        verify(documentStore, never()).generateThumbnail(any())
        verifyNoInteractions(dao)
    }

    @Test
    fun `resolveReadableThumbnail resolves through store on io dispatcher`() = runTest {
        val ioDispatcher = RecordingDispatcher()
        repository = DocumentsRepositoryImpl(
            dao = dao,
            artifactDao = artifactDao,
            documentStore = documentStore,
            artifactPaths = artifactPaths,
            pdfSelector = DocumentPdfSelector(dao, artifactRefs, artifactPaths, documentStore, testDispatchers()),
            autoBackupScheduler = autoBackupScheduler,
            documentDeleter = documentDeleter,
            dispatchers = testDispatchers(io = ioDispatcher)
        )
        whenever(documentStore.readableThumbnailPath("secure/first.bdthumb")).thenReturn("cache/readable-first.jpg")

        val result = repository.resolveReadableThumbnail("secure/first.bdthumb")

        org.junit.Assert.assertEquals("cache/readable-first.jpg", result)
        org.junit.Assert.assertEquals(1, ioDispatcher.dispatchCount)
        verify(documentStore).readableThumbnailPath("secure/first.bdthumb")
        verify(documentStore, never()).generateThumbnail(any())
        verifyNoInteractions(dao)
    }

    @Test
    fun `resolveReadableThumbnail returns null when store read fails`() = runTest {
        whenever(documentStore.readableThumbnailPath("secure/broken.bdthumb")).thenThrow(IllegalStateException("boom"))

        val result = repository.resolveReadableThumbnail("secure/broken.bdthumb")

        org.junit.Assert.assertNull(result)
        verify(documentStore).readableThumbnailPath("secure/broken.bdthumb")
        verify(documentStore, never()).generateThumbnail(any())
        verifyNoInteractions(dao)
    }

    @Test
    fun `getDocument resolves a pdf ref to the same path as the legacy column`() = runTest {
        val ref = DocumentPdfRef(ArtifactId("11111111-1111-4111-8111-111111111111"))
        val entity = DocumentEntity(
            id = 1L,
            fileName = "Detail.pdf",
            fileUri = ArtifactRefCodec.encode(ref),
            thumbnailUri = "secure/detail.bdthumb",
            createdAt = 0L,
            pageCount = 1
        )
        whenever(dao.getById(1L)).thenReturn(entity)
        whenever(registry.recordOf(ref)).thenReturn(pendingRecord(ref, ArtifactOwnerType.DOCUMENT_PDF, "1"))
        whenever(escrowDao.pendingLocator(ref.id.value)).thenReturn("secure/detail.bdpdf")
        whenever(documentStore.exists("secure/detail.bdpdf")).thenReturn(true)
        whenever(documentStore.readableThumbnailPath("secure/detail.bdthumb")).thenReturn("cache/detail.jpg")

        val result = repository.getDocument(1L)

        org.junit.Assert.assertTrue(result?.isFileAvailable == true)
        org.junit.Assert.assertEquals("cache/detail.jpg", result?.thumbnailUri)
        verify(documentStore).exists("secure/detail.bdpdf")
    }

    @Test
    fun `getDocument reports a materialised pdf ref as unavailable instead of guessing a path`() = runTest {
        val ref = DocumentPdfRef(ArtifactId("22222222-2222-4222-8222-222222222222"))
        val stored = ArtifactRefCodec.encode(ref)
        val entity = DocumentEntity(
            id = 1L,
            fileName = "Detail.pdf",
            fileUri = stored,
            thumbnailUri = null,
            createdAt = 0L,
            pageCount = 1
        )
        whenever(dao.getById(1L)).thenReturn(entity)
        whenever(registry.recordOf(ref)).thenReturn(
            ArtifactRecord(ref = ref, state = ArtifactState.REGISTERED, updatedAtMillis = 1L)
        )

        val result = repository.getDocument(1L)

        org.junit.Assert.assertFalse(result?.isFileAvailable == true)
        verify(documentStore, never()).exists(stored)
        verify(documentStore, never()).readableThumbnailPath(any())
    }

    @Test
    fun `getDocument exposes the same pdfPath for a ref column and its legacy twin`() = runTest {
        val ref = DocumentPdfRef(ArtifactId("66666666-6666-4666-8666-666666666666"))
        val legacyPath = "secure/viewer.bdpdf"
        val refEntity = DocumentEntity(
            id = 1L,
            fileName = "Viewer.pdf",
            fileUri = ArtifactRefCodec.encode(ref),
            thumbnailUri = null,
            createdAt = 0L,
            pageCount = 1
        )
        whenever(dao.getById(1L)).thenReturn(refEntity)
        whenever(registry.recordOf(ref)).thenReturn(pendingRecord(ref, ArtifactOwnerType.DOCUMENT_PDF, "1"))
        whenever(escrowDao.pendingLocator(ref.id.value)).thenReturn(legacyPath)
        whenever(documentStore.exists(legacyPath)).thenReturn(true)

        val throughRef = repository.getDocument(1L)

        whenever(dao.getById(2L)).thenReturn(
            refEntity.copy(id = 2L, fileUri = legacyPath)
        )

        val throughLegacyColumn = repository.getDocument(2L)

        org.junit.Assert.assertEquals(legacyPath, throughRef?.currentPdfPath)
        org.junit.Assert.assertEquals(throughLegacyColumn?.currentPdfPath, throughRef?.currentPdfPath)
        org.junit.Assert.assertEquals(throughLegacyColumn?.isFileAvailable, throughRef?.isFileAvailable)
        // The column value itself is untouched — only the resolved path is new.
        org.junit.Assert.assertEquals(ArtifactRefCodec.encode(ref), dao.getById(1L)?.fileUri)
    }

    @Test
    fun `getDocument exposes no pdfPath for a materialised ref`() = runTest {
        val ref = DocumentPdfRef(ArtifactId("77777777-7777-4777-8777-777777777777"))
        val entity = DocumentEntity(
            id = 1L,
            fileName = "Viewer.pdf",
            fileUri = ArtifactRefCodec.encode(ref),
            thumbnailUri = null,
            createdAt = 0L,
            pageCount = 1
        )
        whenever(dao.getById(1L)).thenReturn(entity)
        whenever(registry.recordOf(ref)).thenReturn(
            ArtifactRecord(ref = ref, state = ArtifactState.REGISTERED, updatedAtMillis = 1L)
        )

        val result = repository.getDocument(1L)

        org.junit.Assert.assertNull(result?.currentPdfPath)
        org.junit.Assert.assertFalse(result?.isFileAvailable == true)
    }

    @Test
    fun `getDocuments leaves pdfPath unresolved for list items`() = runTest {
        val entity = DocumentEntity(
            id = 1L,
            fileName = "List.pdf",
            fileUri = "secure/list.bdpdf",
            thumbnailUri = null,
            createdAt = 0L,
            pageCount = 1
        )
        whenever(dao.getAll()).thenReturn(flowOf(listOf(entity)))

        val documents = repository.getDocuments().first()

        // Resolving a list would mean one registry lookup per row once the columns hold refs,
        // so only the single-document reads carry a path.
        org.junit.Assert.assertNull(documents.single().currentPdfPath)
        org.junit.Assert.assertNull(documents.single().currentPdfArtifact)
        verifyNoInteractions(registry)
    }

    @Test
    fun `getDocument names the artifact a ref column already identifies`() = runTest {
        val ref = DocumentPdfRef(ArtifactId("88888888-8888-4888-8888-888888888888"))
        whenever(dao.getById(1L)).thenReturn(
            DocumentEntity(
                id = 1L,
                fileName = "Viewer.pdf",
                fileUri = ArtifactRefCodec.encode(ref),
                thumbnailUri = null,
                createdAt = 0L,
                pageCount = 1
            )
        )
        whenever(registry.recordOf(ref)).thenReturn(pendingRecord(ref, ArtifactOwnerType.DOCUMENT_PDF, "1"))

        val result = repository.getDocument(1L)

        org.junit.Assert.assertEquals(ref, result?.currentPdfArtifact)
        verify(registry, never()).mintPendingMigration(any())
    }

    /**
     * A document saved after the 23 -> 24 migration has no registry row, so without the lazy mint a
     * ref-taking contract could never be given this document at all.
     */
    @Test
    fun `getDocument mints the ref a legacy column has none for`() = runTest {
        val minted = DocumentPdfRef(ArtifactId("99999999-9999-4999-8999-999999999999"))
        val legacyPath = "secure/fresh.bdpdf"
        whenever(dao.getById(1L)).thenReturn(
            DocumentEntity(
                id = 1L,
                fileName = "Fresh.pdf",
                fileUri = legacyPath,
                thumbnailUri = null,
                createdAt = 0L,
                pageCount = 1
            )
        )
        whenever(registry.mintPendingMigration(ArtifactOwner(ArtifactOwnerType.DOCUMENT_PDF, 1L)))
            .thenReturn(minted)
        whenever(documentStore.exists(legacyPath)).thenReturn(true)

        val result = repository.getDocument(1L)

        org.junit.Assert.assertEquals(minted, result?.currentPdfArtifact)
        // The column itself is untouched: rewriting it is the materialiser's job, not a read's.
        org.junit.Assert.assertEquals(legacyPath, dao.getById(1L)?.fileUri)
        org.junit.Assert.assertEquals(legacyPath, result?.currentPdfPath)
    }

    @Test
    fun `getDocument reports no ref for a document whose column is empty`() = runTest {
        whenever(dao.getById(1L)).thenReturn(
            DocumentEntity(
                id = 1L,
                fileName = "Empty.pdf",
                fileUri = "",
                thumbnailUri = null,
                createdAt = 0L,
                pageCount = 1
            )
        )

        org.junit.Assert.assertNull(repository.getDocument(1L)?.currentPdfArtifact)
        verify(registry, never()).mintPendingMigration(any())
    }

    /**
     * What each artifact is, and in which order it is removed, now belongs to
     * `DocumentDeletionCoordinator` — see `DocumentDeletionCoordinatorTest`. The repository must not
     * keep a second copy of that decision, so what is left to assert here is that it delegates and
     * removes nothing itself.
     */
    @Test
    fun `deleteDocument delegates and deletes no artifact of its own`() = runTest {
        repository.deleteDocument(1L)

        verify(documentDeleter).delete(1L)
        verify(documentStore, never()).deleteArtifact(any())
        verify(dao, never()).deleteByIds(any())
    }

    @Test
    fun `repairThumbnails leaves a thumbnail column that already holds a ref alone`() = runTest {
        val pdf = File.createTempFile("beamdocs-registered-thumb", ".pdf")
        val thumbnailRef = DocumentThumbnailRef(ArtifactId("55555555-5555-4555-8555-555555555555"))
        val entity = DocumentEntity(
            id = 3L,
            fileName = "Registered thumbnail.pdf",
            fileUri = pdf.absolutePath,
            thumbnailUri = ArtifactRefCodec.encode(thumbnailRef),
            createdAt = 2L,
            pageCount = 1
        )

        try {
            whenever(dao.getAllSnapshot()).thenReturn(listOf(entity))
            whenever(registry.recordOf(thumbnailRef)).thenReturn(
                ArtifactRecord(
                    ref = thumbnailRef,
                    state = ArtifactState.REGISTERED,
                    updatedAtMillis = 1L
                )
            )

            val repairCount = repository.repairThumbnails()

            org.junit.Assert.assertEquals(0, repairCount)
            verify(dao, never()).update(any())
            verify(documentStore, never()).generateThumbnail(any())
        } finally {
            pdf.delete()
        }
    }

    @Test
    fun `repairThumbnails repairs duplicate thumbnail paths`() = runTest {
        val firstPdf = File.createTempFile("beamdocs-first", ".pdf")
        val secondPdf = File.createTempFile("beamdocs-second", ".pdf")
        val duplicateThumbnail = File.createTempFile("beamdocs-duplicate-thumb", ".jpg")
        val firstEntity = DocumentEntity(
            id = 1L,
            fileName = "First.pdf",
            fileUri = firstPdf.absolutePath,
            thumbnailUri = duplicateThumbnail.absolutePath,
            createdAt = 0L,
            pageCount = 1
        )
        val secondEntity = DocumentEntity(
            id = 2L,
            fileName = "Second.pdf",
            fileUri = secondPdf.absolutePath,
            thumbnailUri = duplicateThumbnail.absolutePath,
            createdAt = 1L,
            pageCount = 1
        )

        try {
            whenever(dao.getAllSnapshot()).thenReturn(listOf(firstEntity, secondEntity))
            whenever(documentStore.generateThumbnail(firstPdf.absolutePath)).thenReturn("thumbs/First.jpg")
            whenever(documentStore.generateThumbnail(secondPdf.absolutePath)).thenReturn("thumbs/Second.jpg")

            val repairCount = repository.repairThumbnails()

            org.junit.Assert.assertEquals(2, repairCount)
            verify(dao).update(argThat { id == 1L && thumbnailUri == "thumbs/First.jpg" })
            verify(dao).update(argThat { id == 2L && thumbnailUri == "thumbs/Second.jpg" })
        } finally {
            firstPdf.delete()
            secondPdf.delete()
            duplicateThumbnail.delete()
        }
    }

    @Test
    fun `repairThumbnails regenerates missing thumbnail`() = runTest {
        val pdf = File.createTempFile("beamdocs-missing-thumb", ".pdf")
        val entity = DocumentEntity(
            id = 3L,
            fileName = "Missing thumbnail.pdf",
            fileUri = pdf.absolutePath,
            thumbnailUri = null,
            createdAt = 2L,
            pageCount = 1
        )

        try {
            whenever(dao.getAllSnapshot()).thenReturn(listOf(entity))
            whenever(documentStore.generateThumbnail(pdf.absolutePath)).thenReturn("thumbs/Missing thumbnail.jpg")

            val repairCount = repository.repairThumbnails()

            org.junit.Assert.assertEquals(1, repairCount)
            verify(dao).update(argThat { id == 3L && thumbnailUri == "thumbs/Missing thumbnail.jpg" })
        } finally {
            pdf.delete()
        }
    }

    @Test
    fun `repairThumbnails runs storage and database work on io dispatcher`() = runTest {
        val ioDispatcher = RecordingDispatcher()
        repository = DocumentsRepositoryImpl(
            dao = dao,
            artifactDao = artifactDao,
            documentStore = documentStore,
            artifactPaths = artifactPaths,
            pdfSelector = DocumentPdfSelector(dao, artifactRefs, artifactPaths, documentStore, testDispatchers()),
            autoBackupScheduler = autoBackupScheduler,
            documentDeleter = documentDeleter,
            dispatchers = testDispatchers(io = ioDispatcher)
        )
        whenever(dao.getAllSnapshot()).thenReturn(emptyList())

        repository.repairThumbnails()

        org.junit.Assert.assertEquals(1, ioDispatcher.dispatchCount)
    }

    @Test
    fun `renameDocument updates both file and database with user source`() = runTest {
        val id = 1L
        val oldPath = "old/path.pdf"
        val newName = "New Name"
        val newPath = "old/New Name.pdf"
        val oldThumbnail = "thumbs/Old Name.jpg"
        val entity = DocumentEntity(id, "Old Name", oldPath, oldThumbnail, 0L, 1)

        whenever(dao.getById(id)).thenReturn(entity)
        whenever(documentStore.renamePdf(oldPath, newName)).thenReturn(newPath)

        repository.renameDocument(id, newName)

        verify(documentStore).renamePdf(oldPath, newName)
        verify(documentStore, never()).generateThumbnail(any())
        verify(dao).update(argThat {
            this.fileName == "New Name.pdf" &&
                this.nameSource == DocumentNameSource.USER &&
                this.fileUri == newPath &&
                this.thumbnailUri == oldThumbnail
        })
    }

    @Test
    fun `renameDocumentWithNameSource updates file and database with smart applied source`() = runTest {
        val entity = DocumentEntity(
            id = 1L,
            fileName = "Old Name.pdf",
            fileUri = "secure/old.bdpdf",
            thumbnailUri = "secure/old.bdthumb",
            createdAt = 0L,
            pageCount = 1
        )
        whenever(dao.getById(1L)).thenReturn(entity)
        whenever(documentStore.renamePdf("secure/old.bdpdf", "Smart Name")).thenReturn("secure/Smart Name.pdf")

        repository.renameDocumentWithNameSource(
            id = 1L,
            newName = "Smart Name",
            nameSource = DocumentNameSource.SMART_APPLIED
        )

        verify(documentStore).renamePdf("secure/old.bdpdf", "Smart Name")
        verify(dao).update(argThat {
            fileName == "Smart Name.pdf" &&
                nameSource == DocumentNameSource.SMART_APPLIED &&
                fileUri == "secure/Smart Name.pdf" &&
                thumbnailUri == "secure/old.bdthumb"
        })
        verify(dao, never()).updateNameSource(any(), any())
    }

    @Test
    fun `renaming a materialised pdf ref keeps the ref and its storage-key file`() = runTest {
        val ref = DocumentPdfRef(ArtifactId("aaaaaaaa-aaaa-4aaa-8aaa-aaaaaaaaaaaa"))
        val stored = ArtifactRefCodec.encode(ref)
        val entity = DocumentEntity(
            id = 1L,
            fileName = "Old Name.pdf",
            fileUri = stored,
            thumbnailUri = "secure/old.bdthumb",
            createdAt = 0L,
            pageCount = 1
        )
        whenever(dao.getById(1L)).thenReturn(entity)
        whenever(registry.recordOf(ref)).thenReturn(
            ArtifactRecord(ref = ref, state = ArtifactState.REGISTERED, storageKey = "key-1", updatedAtMillis = 1L)
        )
        whenever(documentStore.artifactPath("key-1", ref.kind)).thenReturn("secure/artifacts/key-1.bdpdf")
        whenever(documentStore.renamePdf("secure/artifacts/key-1.bdpdf", "New Name"))
            .thenReturn("secure/New Name.bdpdf")

        repository.renameDocumentWithNameSource(1L, "New Name", DocumentNameSource.USER)

        verify(documentStore, never()).renamePdf(any(), any())
        verify(dao, never()).update(any())
        verify(dao).updateFileName(1L, "New Name.pdf", DocumentNameSource.USER)
        verify(registry, never()).updateState(any(), any())
        verify(registry, never()).markMaterialized(any(), any())
    }

    @Test
    fun `renaming a migration-pending pdf ref leaves the escrowed legacy file in place`() = runTest {
        val ref = DocumentPdfRef(ArtifactId("bbbbbbbb-bbbb-4bbb-8bbb-bbbbbbbbbbbb"))
        val entity = DocumentEntity(
            id = 1L,
            fileName = "Old Name.pdf",
            fileUri = ArtifactRefCodec.encode(ref),
            thumbnailUri = null,
            createdAt = 0L,
            pageCount = 1
        )
        whenever(dao.getById(1L)).thenReturn(entity)
        whenever(registry.recordOf(ref)).thenReturn(pendingRecord(ref, ArtifactOwnerType.DOCUMENT_PDF, "1"))
        whenever(escrowDao.pendingLocator(ref.id.value)).thenReturn("secure/old.bdpdf")
        whenever(documentStore.renamePdf("secure/old.bdpdf", "New Name")).thenReturn("secure/New Name.bdpdf")

        repository.renameDocumentWithNameSource(1L, "New Name.pdf", DocumentNameSource.SMART_APPLIED)

        verify(documentStore, never()).renamePdf(any(), any())
        verify(dao, never()).update(any())
        verify(dao).updateFileName(1L, "New Name.pdf", DocumentNameSource.SMART_APPLIED)
    }

    @Test
    fun `renameDocument keeps thumbnail and runs storage rename on io dispatcher`() = runTest {
        val ioDispatcher = RecordingDispatcher()
        repository = DocumentsRepositoryImpl(
            dao = dao,
            artifactDao = artifactDao,
            documentStore = documentStore,
            artifactPaths = artifactPaths,
            pdfSelector = DocumentPdfSelector(dao, artifactRefs, artifactPaths, documentStore, testDispatchers()),
            autoBackupScheduler = autoBackupScheduler,
            documentDeleter = documentDeleter,
            dispatchers = testDispatchers(io = ioDispatcher)
        )
        val entity = DocumentEntity(
            id = 1L,
            fileName = "Old Name.pdf",
            fileUri = "secure/old.bdpdf",
            thumbnailUri = "secure/old.bdthumb",
            createdAt = 0L,
            pageCount = 1
        )
        whenever(dao.getById(1L)).thenReturn(entity)
        whenever(documentStore.renamePdf("secure/old.bdpdf", "New Name")).thenReturn("secure/new.bdpdf")

        repository.renameDocument(1L, "New Name")

        org.junit.Assert.assertEquals(1, ioDispatcher.dispatchCount)
        verify(documentStore, never()).generateThumbnail(any())
        verify(dao).update(argThat {
            fileUri == "secure/new.bdpdf" &&
                nameSource == DocumentNameSource.USER &&
                thumbnailUri == "secure/old.bdthumb"
        })
    }

    @Test
    fun `renameDocument keeps current storage when physical rename fails`() = runTest {
        val entity = DocumentEntity(
            id = 1L,
            fileName = "Old Name.pdf",
            fileUri = "secure/old.bdpdf",
            thumbnailUri = "secure/old.bdthumb",
            createdAt = 0L,
            pageCount = 1
        )
        whenever(dao.getById(1L)).thenReturn(entity)
        whenever(documentStore.renamePdf("secure/old.bdpdf", "New Name")).thenReturn(null)

        repository.renameDocument(1L, "New Name")

        verify(documentStore, never()).generateThumbnail(any())
        verify(dao).update(argThat {
            fileName == "New Name.pdf" &&
                nameSource == DocumentNameSource.USER &&
                fileUri == "secure/old.bdpdf" &&
                thumbnailUri == "secure/old.bdthumb"
        })
    }

    @Test
    fun `updateDocumentStorage delegates storage path update to dao`() = runTest {
        repository.updateDocumentStorage(
            id = 7L,
            fileUri = "secure/Document.bdpdf",
            thumbnailUri = "thumbs/Document.jpg"
        )

        verify(dao).updateDocumentStorage(
            id = 7L,
            fileUri = "secure/Document.bdpdf",
            thumbnailUri = "thumbs/Document.jpg"
        )
        verify(documentStore, never()).deleteArtifact(any())
    }

    @Test
    fun `updateDocumentStorage refuses to write a path over a registered column`() = runTest {
        val pdfRef = DocumentPdfRef(ArtifactId("66666666-6666-4666-8666-666666666666"))
        whenever(dao.getById(7L)).thenReturn(
            DocumentEntity(
                id = 7L,
                fileName = "Registered.pdf",
                fileUri = ArtifactRefCodec.encode(pdfRef),
                thumbnailUri = null,
                createdAt = 0L,
                pageCount = 1
            )
        )

        runCatching {
            repository.updateDocumentStorage(
                id = 7L,
                fileUri = "secure/Document.bdpdf",
                thumbnailUri = "thumbs/Document.jpg"
            )
        }

        verify(dao, never()).updateDocumentStorage(any(), any(), anyOrNull())
    }

    @Test
    fun `getDocumentStorageLocations resolves a pending ref to its legacy path`() = runTest {
        val pdfRef = DocumentPdfRef(ArtifactId("77777777-7777-4777-8777-777777777777"))
        val thumbnailRef = DocumentThumbnailRef(ArtifactId("88888888-8888-4888-8888-888888888888"))
        whenever(dao.getAllSnapshot()).thenReturn(
            listOf(
                DocumentEntity(
                    id = 1L,
                    fileName = "Legacy.pdf",
                    fileUri = "path/to/file.pdf",
                    thumbnailUri = "path/to/thumb.jpg",
                    createdAt = 0L,
                    pageCount = 1
                ),
                DocumentEntity(
                    id = 2L,
                    fileName = "Registered.pdf",
                    fileUri = ArtifactRefCodec.encode(pdfRef),
                    thumbnailUri = ArtifactRefCodec.encode(thumbnailRef),
                    createdAt = 1L,
                    pageCount = 1
                )
            )
        )
        whenever(registry.recordOf(pdfRef))
            .thenReturn(pendingRecord(pdfRef, ArtifactOwnerType.DOCUMENT_PDF, "2"))
        whenever(registry.recordOf(thumbnailRef))
            .thenReturn(pendingRecord(thumbnailRef, ArtifactOwnerType.DOCUMENT_THUMBNAIL, "2"))
        whenever(escrowDao.pendingLocator(pdfRef.id.value)).thenReturn("path/to/file.pdf")
        whenever(escrowDao.pendingLocator(thumbnailRef.id.value)).thenReturn("path/to/thumb.jpg")

        val locations = repository.getDocumentStorageLocations()

        org.junit.Assert.assertEquals("path/to/file.pdf", locations[0].pdfPath)
        org.junit.Assert.assertEquals("path/to/thumb.jpg", locations[0].thumbnailPath)
        org.junit.Assert.assertFalse(locations[0].isRegistryOwned)
        org.junit.Assert.assertEquals(locations[0].pdfPath, locations[1].pdfPath)
        org.junit.Assert.assertEquals(locations[0].thumbnailPath, locations[1].thumbnailPath)
        org.junit.Assert.assertTrue(locations[1].isRegistryOwned)
    }

    @Test
    fun `updateFavorite delegates favorite flag update to dao`() = runTest {
        repository.updateFavorite(id = 7L, isFavorite = true)

        verify(dao).updateFavorite(7L, true)
        verify(documentStore, never()).deleteArtifact(any())
        verify(autoBackupScheduler, never()).enqueueNewPdf(any())
    }

    @Test
    fun `updateDocumentNameSource delegates source update to dao`() = runTest {
        repository.updateDocumentNameSource(7L, DocumentNameSource.SMART_APPLIED)

        verify(dao).updateNameSource(7L, DocumentNameSource.SMART_APPLIED)
        verify(documentStore, never()).deleteArtifact(any())
        verify(autoBackupScheduler, never()).enqueueNewPdf(any())
    }


    @Test
    fun `deleteDocument runs storage and database work on io dispatcher`() = runTest {
        val ioDispatcher = RecordingDispatcher()
        repository = DocumentsRepositoryImpl(
            dao = dao,
            artifactDao = artifactDao,
            documentStore = documentStore,
            artifactPaths = artifactPaths,
            pdfSelector = DocumentPdfSelector(dao, artifactRefs, artifactPaths, documentStore, testDispatchers()),
            autoBackupScheduler = autoBackupScheduler,
            documentDeleter = documentDeleter,
            dispatchers = testDispatchers(io = ioDispatcher)
        )
        whenever(dao.getById(1L)).thenReturn(null)

        repository.deleteDocument(1L)

        org.junit.Assert.assertEquals(1, ioDispatcher.dispatchCount)
    }


    @Test
    fun `cleanupPendingDocumentsOlderThan deletes pending files and returns ids`() = runTest {
        val oldDraft = DocumentEntity(
            id = 10L,
            fileName = "draft.pdf",
            fileUri = "path/to/draft.pdf",
            thumbnailUri = "path/to/draft.jpg",
            createdAt = 100L,
            pageCount = 1,
            isPending = true
        )
        whenever(dao.getPendingOlderThan(1_000L)).thenReturn(listOf(oldDraft))

        val deletedIds = repository.cleanupPendingDocumentsOlderThan(1_000L)

        verify(documentDeleter).delete(10L)
        verify(documentStore).cleanupExpiredCaches()
        verify(documentStore, never()).deleteArtifact(any())
        org.junit.Assert.assertEquals(listOf(10L), deletedIds)
    }

    @Test
    fun `cleanupPendingDocumentsOlderThan runs startup cache cleanup on io dispatcher`() = runTest {
        val ioDispatcher = RecordingDispatcher()
        repository = DocumentsRepositoryImpl(
            dao = dao,
            artifactDao = artifactDao,
            documentStore = documentStore,
            artifactPaths = artifactPaths,
            pdfSelector = DocumentPdfSelector(dao, artifactRefs, artifactPaths, documentStore, testDispatchers()),
            autoBackupScheduler = autoBackupScheduler,
            documentDeleter = documentDeleter,
            dispatchers = testDispatchers(io = ioDispatcher)
        )
        whenever(dao.getPendingOlderThan(1_000L)).thenReturn(emptyList())

        repository.cleanupPendingDocumentsOlderThan(1_000L)

        org.junit.Assert.assertEquals(1, ioDispatcher.dispatchCount)
        verify(documentStore).cleanupExpiredCaches()
    }

    @Test
    fun `updateOcrStatus clears smart metadata when status is not done`() = runTest {
        val entity = recognizedEntity()
        listOf(
            OcrStatus.NONE,
            OcrStatus.PENDING,
            OcrStatus.PROCESSING,
            OcrStatus.NO_TEXT,
            OcrStatus.FAILED
        ).forEach { status ->
            reset(dao)
            whenever(dao.getById(entity.id)).thenReturn(entity)

            repository.updateOcrStatus(entity.id, null, status)

            verify(dao).update(argThat {
                id == entity.id &&
                    extractedText == null &&
                    ocrStatus == status &&
                    category == null &&
                    suggestedName == null &&
            analysisType == null &&
            analysisIssuer == null &&
            analysisDate == null &&
            analysisConfidence == null &&
            analysisSignalFingerprint == null
            })
        }
    }

    @Test
    fun `updateOcrStatus keeps partial text but clears smart metadata on failure`() = runTest {
        val entity = recognizedEntity()
        whenever(dao.getById(entity.id)).thenReturn(entity)

        repository.updateOcrStatus(entity.id, "partial readable text", OcrStatus.FAILED)

        verify(dao).update(argThat {
            id == entity.id &&
                extractedText == "partial readable text" &&
                ocrStatus == OcrStatus.FAILED &&
                category == null &&
                suggestedName == null &&
                analysisType == null &&
                analysisIssuer == null &&
                analysisDate == null &&
                analysisConfidence == null &&
                analysisSignalFingerprint == null &&
                namingFinalPrivacyBand == null &&
                namingSuppressedFieldCount == 0
        })
    }

    @Test
    fun `updateOcrSuccessWithAnalysis delegates atomic done state to dao`() = runTest {
        repository.updateOcrSuccessWithAnalysis(
            id = 7L,
            text = "recognized text",
            category = "bank",
            suggestedName = "BNP PARIBAS Dyspozycja 2026-05-10",
            analysisType = "BANK",
            analysisIssuer = "BNP PARIBAS",
            analysisDate = "2026-05-10",
            analysisConfidence = 0.91f,
            analysisSignalFingerprint = "fingerprint-v1"
        )

        verify(dao).updateOcrSuccessWithAnalysis(
            id = 7L,
            text = "recognized text",
            category = "bank",
            suggestedName = "BNP PARIBAS Dyspozycja 2026-05-10",
            analysisType = "BANK",
            analysisIssuer = "BNP PARIBAS",
            analysisDate = "2026-05-10",
            analysisConfidence = 0.91f,
            analysisSignalFingerprint = "fingerprint-v1",
            namingFinalPrivacyBand = null,
            namingSuppressedFieldCount = 0,
            suggestedNameBasis = null
        )
    }

    @Test
    fun `updateOcrSuccessWithArtifact delegates document and artifact write atomically to dao`() = runTest {
        val artifact = OcrArtifactWrite(
            status = DocumentOcrArtifactStatus.READY,
            errorCode = null,
            needsReprocess = false,
            lastProcessedAt = 456L,
            sourceKind = "OCR",
            engine = "ML_KIT_TEXT_RECOGNITION_LATIN",
            engineVersion = "bundled-latin-v1",
            artifactVersion = 1,
            layoutVersion = 1,
            readingOrderVersion = 1,
            derivedTextVersion = 1,
            layoutHash = "layout-hash",
            extractedTextHash = "text-hash",
            qualitySummaryJson = null,
            layoutJson = """{"layoutVersion":1}""",
            extractedTextSnapshot = "recognized\ntext"
        )

        repository.updateOcrSuccessWithArtifact(
            id = 7L,
            text = "recognized text",
            category = "bank",
            suggestedName = "BNP PARIBAS Dyspozycja 2026-05-10",
            analysisType = "BANK",
            analysisIssuer = "BNP PARIBAS",
            analysisDate = "2026-05-10",
            analysisConfidence = 0.91f,
            analysisSignalFingerprint = "fingerprint-v1",
            artifact = artifact
        )

        verify(dao).updateOcrSuccessWithArtifact(
            id = eq(7L),
            text = eq("recognized text"),
            category = eq("bank"),
            suggestedName = eq("BNP PARIBAS Dyspozycja 2026-05-10"),
            analysisType = eq("BANK"),
            analysisIssuer = eq("BNP PARIBAS"),
            analysisDate = eq("2026-05-10"),
            analysisConfidence = eq(0.91f),
            analysisSignalFingerprint = eq("fingerprint-v1"),
            namingFinalPrivacyBand = isNull(),
            namingSuppressedFieldCount = eq(0),
            suggestedNameBasis = isNull(),
            artifact = argThat {
                documentId == 7L &&
                    status == DocumentOcrArtifactStatus.READY &&
                    sourceKind == "OCR" &&
                    engine == "ML_KIT_TEXT_RECOGNITION_LATIN" &&
                    layoutHash == "layout-hash" &&
                    extractedTextHash == "text-hash" &&
                    layoutJson == secureRef(SecureTextArtifactKind.OCR_LAYOUT, """{"layoutVersion":1}""") &&
                    extractedTextSnapshot == secureRef(SecureTextArtifactKind.OCR_TEXT_SNAPSHOT, "recognized\ntext") &&
                    createdAt > 0L &&
                    updatedAt == createdAt
            },
            derivedCache = isNull()
        )
    }

    @Test
    fun `updateOcrSuccessWithArtifact can include derived cache in the same dao call`() = runTest {
        repository.updateOcrSuccessWithArtifact(
            id = 7L,
            text = "recognized text",
            category = "bank",
            suggestedName = null,
            analysisType = "BANK",
            analysisIssuer = null,
            analysisDate = null,
            analysisConfidence = 0.7f,
            analysisSignalFingerprint = "fingerprint-v2",
            artifact = OcrArtifactWrite(
                status = DocumentOcrArtifactStatus.READY,
                errorCode = null,
                needsReprocess = false,
                lastProcessedAt = 456L,
                sourceKind = "OCR",
                engine = "ML_KIT_TEXT_RECOGNITION_LATIN",
                engineVersion = "bundled-latin-v1",
                artifactVersion = 1,
                layoutVersion = 1,
                readingOrderVersion = 1,
                derivedTextVersion = 1,
                layoutHash = "layout-hash",
                extractedTextHash = "text-hash",
                qualitySummaryJson = null,
                layoutJson = "{}",
                extractedTextSnapshot = "recognized text"
            ),
            derivedCache = OcrDerivedCacheWrite(
                sourceLayoutHash = "layout-hash",
                entityExtractorVersion = 1,
                segmenterVersion = 0,
                intelligenceVersion = 0,
                entitiesJson = """{"containsRawValues":false}""",
                segmentsJson = null,
                smartSummaryJson = null
            )
        )

        verify(dao).updateOcrSuccessWithArtifact(
            id = eq(7L),
            text = eq("recognized text"),
            category = eq("bank"),
            suggestedName = isNull(),
            analysisType = eq("BANK"),
            analysisIssuer = isNull(),
            analysisDate = isNull(),
            analysisConfidence = eq(0.7f),
            analysisSignalFingerprint = eq("fingerprint-v2"),
            namingFinalPrivacyBand = isNull(),
            namingSuppressedFieldCount = eq(0),
            suggestedNameBasis = isNull(),
            artifact = any(),
            derivedCache = argThat {
                documentId == 7L &&
                    sourceLayoutHash == "layout-hash" &&
                    entityExtractorVersion == 1 &&
                    segmenterVersion == 0 &&
                    intelligenceVersion == 0 &&
                    entitiesJson == secureRef(
                        SecureTextArtifactKind.OCR_DERIVED_ENTITIES,
                        """{"containsRawValues":false}"""
                    ) &&
                    createdAt > 0L &&
                    updatedAt == createdAt
            }
        )
    }

    @Test
    fun `getReadyOcrLayoutJson reads secure artifact ref through document store`() = runTest {
        val ioDispatcher = RecordingDispatcher()
        repository = DocumentsRepositoryImpl(
            dao = dao,
            artifactDao = artifactDao,
            documentStore = documentStore,
            artifactPaths = artifactPaths,
            pdfSelector = DocumentPdfSelector(dao, artifactRefs, artifactPaths, documentStore, testDispatchers()),
            autoBackupScheduler = autoBackupScheduler,
            documentDeleter = documentDeleter,
            dispatchers = testDispatchers(io = ioDispatcher)
        )
        whenever(artifactDao.getByDocumentId(7L)).thenReturn(
            DocumentOcrArtifactEntity(
                documentId = 7L,
                status = DocumentOcrArtifactStatus.READY,
                artifactVersion = 1,
                layoutVersion = 1,
                readingOrderVersion = 1,
                derivedTextVersion = 1,
                layoutJson = "secure-layout-ref",
                createdAt = 1L,
                updatedAt = 1L
            )
        )
        whenever(documentStore.readTextArtifact("secure-layout-ref")).thenReturn("""{"layoutVersion":1}""")

        val layoutJson = repository.getReadyOcrLayoutJson(7L)

        org.junit.Assert.assertEquals("""{"layoutVersion":1}""", layoutJson)
        org.junit.Assert.assertEquals(1, ioDispatcher.dispatchCount)
        verify(documentStore).readTextArtifact("secure-layout-ref")
    }

    @Test
    fun `getReadyOcrLayoutJson reads the same layout through a ref column as through a path`() = runTest {
        val layoutRef = DocumentTextArtifactRef(ArtifactId("88888888-8888-4888-8888-888888888888"))
        whenever(artifactDao.getByDocumentId(7L)).thenReturn(
            readyArtifact(layoutJson = "secure-layout-ref")
        )
        val throughLegacyColumn = repository.getReadyOcrLayoutJson(7L)

        whenever(artifactDao.getByDocumentId(7L)).thenReturn(
            readyArtifact(layoutJson = ArtifactRefCodec.encode(layoutRef))
        )
        whenever(registry.recordOf(layoutRef))
            .thenReturn(pendingRecord(layoutRef, ArtifactOwnerType.DOCUMENT_OCR_LAYOUT, "7"))
        whenever(escrowDao.pendingLocator(layoutRef.id.value)).thenReturn("secure-layout-ref")

        org.junit.Assert.assertEquals("secure-layout-ref", throughLegacyColumn)
        org.junit.Assert.assertEquals(throughLegacyColumn, repository.getReadyOcrLayoutJson(7L))
    }

    @Test
    fun `getReadyOcrLayoutJson reads nothing for a materialised layout ref`() = runTest {
        val layoutRef = DocumentTextArtifactRef(ArtifactId("99999999-9999-4999-8999-999999999999"))
        whenever(artifactDao.getByDocumentId(7L)).thenReturn(
            readyArtifact(layoutJson = ArtifactRefCodec.encode(layoutRef))
        )
        whenever(registry.recordOf(layoutRef)).thenReturn(
            ArtifactRecord(ref = layoutRef, state = ArtifactState.REGISTERED, updatedAtMillis = 1L)
        )

        org.junit.Assert.assertNull(repository.getReadyOcrLayoutJson(7L))
        // The ref itself must never reach the store: it would come back as if it were inline text.
        verify(documentStore, never()).readTextArtifact(anyOrNull())
    }

    private fun readyArtifact(layoutJson: String) = DocumentOcrArtifactEntity(
        documentId = 7L,
        status = DocumentOcrArtifactStatus.READY,
        artifactVersion = 1,
        layoutVersion = 1,
        readingOrderVersion = 1,
        derivedTextVersion = 1,
        layoutJson = layoutJson,
        createdAt = 1L,
        updatedAt = 1L
    )

    private fun recognizedEntity() = DocumentEntity(
        id = 7L,
        fileName = "recognized.pdf",
        fileUri = "path/to/recognized.pdf",
        thumbnailUri = null,
        createdAt = 123L,
        pageCount = 1,
        extractedText = "old text",
        ocrStatus = OcrStatus.DONE,
        category = "bank",
        suggestedName = "Old smart name",
        analysisType = "BANK",
        analysisIssuer = "BNP PARIBAS",
        analysisDate = "2026-05-10",
        analysisConfidence = 0.91f,
        analysisSignalFingerprint = "fingerprint-v1"
    )

    private fun pendingRecord(
        ref: ArtifactRef,
        ownerType: ArtifactOwnerType,
        ownerId: String
    ): ArtifactRecord = ArtifactRecord(
        ref = ref,
        state = ArtifactState.MIGRATION_PENDING,
        legacyOwner = ArtifactOwner(ownerType, ownerId),
        updatedAtMillis = 1L
    )

    private fun secureRef(kind: SecureTextArtifactKind, text: String): String =
        "secure://${kind.name}/${text.hashCode()}"

    private fun testDispatchers(
        io: kotlinx.coroutines.CoroutineDispatcher = Dispatchers.Unconfined
    ): CoroutineDispatchers =
        CoroutineDispatchers(
            main = Dispatchers.Unconfined,
            io = io,
            default = Dispatchers.Unconfined
        )

    private class RecordingDispatcher : CoroutineDispatcher() {
        var dispatchCount: Int = 0
            private set

        override fun dispatch(context: CoroutineContext, block: Runnable) {
            dispatchCount += 1
            block.run()
        }
    }
}
