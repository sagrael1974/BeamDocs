package com.rafaelpaula.beamdocs.documents.data.local

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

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
