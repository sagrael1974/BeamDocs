package com.rafaelpaula.beamdocs.documents.data.local

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentCreationLimit
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentCreationResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

@RunWith(AndroidJUnit4::class)
class DocumentsDaoPendingVisibilityTest {

    private lateinit var database: AppDatabase
    private lateinit var dao: DocumentsDao

    @Before
    fun setUp() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        database = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        dao = database.documentsDao()
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun pendingDraftsStayHiddenFromHomeListSnapshotsAndSearch() = runBlocking {
        dao.insert(committedDocument(id = 1L, fileName = "Visible invoice.pdf", extractedText = "paid"))
        dao.insert(pendingDocument(id = 2L, fileName = "Hidden invoice.pdf", extractedText = "secret"))

        assertEquals(listOf(1L), dao.getAll().first().map { it.id })
        assertEquals(listOf(1L), dao.getAllSnapshot().map { it.id })
        assertEquals(listOf(1L), dao.searchByFileName("invoice").first().map { it.id })
        assertEquals(emptyList<Long>(), dao.searchFullText("secret").first().map { it.id })
    }

    @Test
    fun pendingDraftsStayHiddenFromFolderViewsAndCounts() = runBlocking {
        dao.insert(committedDocument(id = 1L, fileName = "Folder visible.pdf", folderId = 10L))
        dao.insert(pendingDocument(id = 2L, fileName = "Folder hidden.pdf", folderId = 10L))
        dao.insert(committedDocument(id = 3L, fileName = "Unfiled visible.pdf", folderId = null))
        dao.insert(pendingDocument(id = 4L, fileName = "Unfiled hidden.pdf", folderId = null))

        assertEquals(listOf(1L), dao.getByFolderId(10L).first().map { it.id })
        assertEquals(1, dao.getDocumentCountByFolder(10L))
        assertEquals(listOf(3L), dao.getUnfiled().first().map { it.id })
    }

    @Test
    fun simultaneousLimitedCreatesAtFiftyNineCommitExactlyOneDocument() = runBlocking {
        dao.insertAll((1L..59L).map(::committedDocument))
        val ready = CountDownLatch(2)
        val start = CountDownLatch(1)

        val results = coroutineScope {
            List(2) { index ->
                async(Dispatchers.Default) {
                    ready.countDown()
                    check(start.await(5, TimeUnit.SECONDS)) { "Timed out waiting to start concurrent write." }
                    dao.createCommittedDocumentWithinLimit(
                        entity = committedDocument(id = 100L + index),
                        limit = DocumentCreationLimit.Free(60)
                    )
                }
            }.also {
                assertTrue("Concurrent writers did not become ready.", ready.await(5, TimeUnit.SECONDS))
                start.countDown()
            }.awaitAll()
        }

        assertEquals(1, results.count { it is DocumentCreationResult.Created })
        assertEquals(1, results.count { it is DocumentCreationResult.LimitReached })
        assertEquals(60, dao.getCommittedCount())
    }

    @Test
    fun deletingCommittedDocumentReenablesFreeCreation() = runBlocking {
        dao.insertAll((1L..60L).map(::committedDocument))

        dao.deleteById(1L)
        val result = dao.createCommittedDocumentWithinLimit(
            entity = committedDocument(id = 61L),
            limit = DocumentCreationLimit.Free(60)
        )

        assertTrue(result is DocumentCreationResult.Created)
        assertEquals(60, dao.getCommittedCount())
    }

    @Test
    fun pendingDocumentsDoNotConsumeFreeCapacity() = runBlocking {
        dao.insertAll((1L..59L).map(::committedDocument))
        dao.insert(pendingDocument(id = 60L, fileName = "Pending review.pdf"))

        val result = dao.createCommittedDocumentWithinLimit(
            entity = committedDocument(id = 61L),
            limit = DocumentCreationLimit.Free(60)
        )

        assertTrue(result is DocumentCreationResult.Created)
        assertEquals(60, dao.getCommittedCount())
    }

    @Test
    fun bdbakRestoreCanExceedFreeCapacityThenDroppingBelowLimitReenablesFreeCreation() = runBlocking {
        dao.insertAllAtomically((1L..61L).map(::committedDocument))

        val blockedResult = dao.createCommittedDocumentWithinLimit(
            entity = committedDocument(id = 62L),
            limit = DocumentCreationLimit.Free(60)
        )

        assertEquals(DocumentCreationResult.LimitReached, blockedResult)
        assertEquals(61, dao.getCommittedCount())

        dao.deleteById(1L)
        dao.deleteById(2L)
        val allowedResult = dao.createCommittedDocumentWithinLimit(
            entity = committedDocument(id = 62L),
            limit = DocumentCreationLimit.Free(60)
        )

        assertTrue(allowedResult is DocumentCreationResult.Created)
        assertEquals(60, dao.getCommittedCount())
    }

    @Test
    fun folderRestoreCanExceedFreeCapacityThenDroppingBelowLimitReenablesFreeCreation() = runBlocking {
        (1L..61L).forEach { id -> dao.insert(committedDocument(id)) }

        val blockedResult = dao.createCommittedDocumentWithinLimit(
            entity = committedDocument(id = 62L),
            limit = DocumentCreationLimit.Free(60)
        )

        assertEquals(DocumentCreationResult.LimitReached, blockedResult)
        assertEquals(61, dao.getCommittedCount())

        dao.deleteById(1L)
        dao.deleteById(2L)
        val allowedResult = dao.createCommittedDocumentWithinLimit(
            entity = committedDocument(id = 62L),
            limit = DocumentCreationLimit.Free(60)
        )

        assertTrue(allowedResult is DocumentCreationResult.Created)
        assertEquals(60, dao.getCommittedCount())
    }

    private fun committedDocument(
        id: Long,
        fileName: String,
        folderId: Long? = null,
        extractedText: String? = null
    ) = document(
        id = id,
        fileName = fileName,
        folderId = folderId,
        extractedText = extractedText,
        isPending = false
    )

    private fun committedDocument(id: Long) = committedDocument(
        id = id,
        fileName = "Document $id.pdf"
    )

    private fun pendingDocument(
        id: Long,
        fileName: String,
        folderId: Long? = null,
        extractedText: String? = null
    ) = document(
        id = id,
        fileName = fileName,
        folderId = folderId,
        extractedText = extractedText,
        isPending = true
    )

    private fun document(
        id: Long,
        fileName: String,
        folderId: Long?,
        extractedText: String?,
        isPending: Boolean
    ) = DocumentEntity(
        id = id,
        fileName = fileName,
        fileUri = "secure/$id.bdpdf",
        thumbnailUri = null,
        createdAt = id,
        pageCount = 1,
        extractedText = extractedText,
        folderId = folderId,
        isPending = isPending
    )
}
