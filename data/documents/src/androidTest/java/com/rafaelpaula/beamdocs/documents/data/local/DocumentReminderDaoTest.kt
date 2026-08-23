package com.rafaelpaula.beamdocs.documents.data.local

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentReminderOption
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentReminderSource
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The one-reminder invariant at the level that enforces it. A document owns exactly one reminder,
 * so a write both replaces the sibling row and names it, which is what lets the caller cancel the
 * work that no longer has a record.
 */
@RunWith(AndroidJUnit4::class)
class DocumentReminderDaoTest {

    private lateinit var database: AppDatabase
    private lateinit var dao: DocumentReminderDao

    @Before
    fun setUp() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        database = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        dao = database.documentReminderDao()
        runBlocking {
            database.documentsDao().insert(document(id = 1L))
            database.documentsDao().insert(document(id = 2L))
        }
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun replaceForDocumentReportsAndRemovesTheDisplacedReminder() = runBlocking {
        dao.replaceForDocument(reminder("first", documentId = 1L, dueDate = "2026-06-01"))

        val displaced = dao.replaceForDocument(
            reminder("second", documentId = 1L, dueDate = "2026-07-01")
        )

        assertEquals(listOf("first"), displaced)
        assertEquals(listOf("second"), dao.getByDocumentId(1L).map { it.reminderId })
    }

    @Test
    fun replaceForDocumentReportsNothingWhenTheSameReminderIsEdited() = runBlocking {
        dao.replaceForDocument(reminder("only", documentId = 1L, dueDate = "2026-06-01"))

        val displaced = dao.replaceForDocument(
            reminder("only", documentId = 1L, dueDate = "2026-09-09")
        )

        assertEquals(emptyList<String>(), displaced)
        assertEquals("2026-09-09", dao.getById("only")?.dueDate)
    }

    @Test
    fun replaceForDocumentLeavesOtherDocumentsAlone() = runBlocking {
        dao.replaceForDocument(reminder("other", documentId = 2L, dueDate = "2026-06-01"))

        val displaced = dao.replaceForDocument(
            reminder("mine", documentId = 1L, dueDate = "2026-06-02")
        )

        assertEquals(emptyList<String>(), displaced)
        assertEquals(listOf("other"), dao.getByDocumentId(2L).map { it.reminderId })
    }

    private fun reminder(
        reminderId: String,
        documentId: Long,
        dueDate: String,
        isPending: Boolean = false
    ) = DocumentReminderEntity(
        reminderId = reminderId,
        documentId = documentId,
        title = "Due",
        dueDate = dueDate,
        reminderOption = DocumentReminderOption.ONE_DAY,
        source = DocumentReminderSource.MANUAL,
        isPending = isPending,
        createdAt = 100L,
        updatedAt = 100L
    )

    private fun document(id: Long) = DocumentEntity(
        id = id,
        fileName = "Document $id.pdf",
        fileUri = "secure/$id.bdpdf",
        thumbnailUri = null,
        createdAt = id,
        pageCount = 1,
        extractedText = null,
        folderId = null,
        isPending = false
    )
}
