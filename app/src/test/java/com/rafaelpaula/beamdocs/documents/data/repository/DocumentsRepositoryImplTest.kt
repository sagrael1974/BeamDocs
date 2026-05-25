package com.rafaelpaula.beamdocs.documents.data.repository

import com.rafaelpaula.beamdocs.core.file.PdfFileManager
import com.rafaelpaula.beamdocs.documents.data.local.DocumentEntity
import com.rafaelpaula.beamdocs.documents.data.local.DocumentsDao
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runTest
import org.junit.Before
import org.junit.Test
import org.mockito.kotlin.*

@OptIn(ExperimentalCoroutinesApi::class)
class DocumentsRepositoryImplTest {

    private lateinit var dao: DocumentsDao
    private lateinit var pdfFileManager: PdfFileManager
    private lateinit var repository: DocumentsRepositoryImpl

    @Before
    fun setup() {
        dao = mock()
        pdfFileManager = mock()
        repository = DocumentsRepositoryImpl(dao, pdfFileManager)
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
            this.fileUri == fileUri &&
            this.thumbnailUri == thumbUri &&
            this.pageCount == pageCount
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
            fileName == "draft.pdf" && isPending
        })
    }

    @Test
    fun `commitPendingDocument marks document committed`() = runTest {
        repository.commitPendingDocument(42L)

        verify(dao).markCommitted(42L)
    }

    @Test
    fun `renameDocument updates both file and database`() = runTest {
        val id = 1L
        val oldPath = "old/path.pdf"
        val newName = "New Name"
        val newPath = "old/New Name.pdf"
        val entity = DocumentEntity(id, "Old Name", oldPath, null, 0L, 1)

        whenever(dao.getById(id)).thenReturn(entity)
        whenever(pdfFileManager.renameFile(oldPath, newName)).thenReturn(newPath)

        repository.renameDocument(id, newName)

        verify(pdfFileManager).renameFile(oldPath, newName)
        verify(dao).update(argThat {
            this.fileName == "New Name.pdf" && this.fileUri == newPath
        })
    }

    @Test
    fun `deleteDocument deletes files and database entry`() = runTest {
        val id = 1L
        val fileUri = "path/to/file.pdf"
        val thumbUri = "path/to/thumb.jpg"
        val entity = DocumentEntity(id, "test", fileUri, thumbUri, 0L, 1)

        whenever(dao.getById(id)).thenReturn(entity)

        repository.deleteDocument(id)

        verify(pdfFileManager).deleteFile(fileUri)
        verify(pdfFileManager).deleteFile(thumbUri)
        verify(dao).deleteById(id)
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

        verify(pdfFileManager).deleteFile("path/to/draft.pdf")
        verify(pdfFileManager).deleteFile("path/to/draft.jpg")
        verify(dao).deleteById(10L)
        org.junit.Assert.assertEquals(listOf(10L), deletedIds)
    }
}
