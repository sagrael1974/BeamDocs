package com.rafaelpaula.beamdocs.documents.data.local

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentNameSource
import com.rafaelpaula.beamdocs.documents.domain.model.OcrStatus
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The targeted writes that replaced the full-row `@Update`, run through SQLite: each one changes the
 * columns it names and leaves every other column exactly as the row held it.
 */
@RunWith(AndroidJUnit4::class)
class DocumentsDaoTargetedWritesTest {

    private lateinit var database: AppDatabase
    private lateinit var dao: DocumentsDao

    @Before
    fun setUp() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        database = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).build()
        dao = database.documentsDao()
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun anOcrStatusWriteAfterASaveLeavesTheSaveInPlace() = runBlocking {
        dao.insert(analysedRow().copy(isPending = true))
        dao.markCommitted(ID)
        dao.updateFileName(ID, "Saved.pdf", DocumentNameSource.USER)
        dao.updateDocumentsFolder(listOf(ID), 9L)
        val saved = requireNotNull(dao.getById(ID))

        dao.updateOcrStatus(ID, null, OcrStatus.PROCESSING, clearAnalysis = true)

        assertEquals(
            saved.copy(
                extractedText = null,
                ocrStatus = OcrStatus.PROCESSING,
                category = null,
                suggestedName = null,
                analysisType = null,
                analysisIssuer = null,
                analysisDate = null,
                analysisConfidence = null,
                analysisSignalFingerprint = null,
                namingFinalPrivacyBand = null,
                namingSuppressedFieldCount = 0
            ),
            dao.getById(ID)
        )
    }

    @Test
    fun anOcrStatusWriteThatKeepsTheAnalysisChangesOnlyTextAndStatus() = runBlocking {
        dao.insert(analysedRow())
        val before = requireNotNull(dao.getById(ID))

        dao.updateOcrStatus(ID, "new text", OcrStatus.DONE, clearAnalysis = false)

        assertEquals(before.copy(extractedText = "new text", ocrStatus = OcrStatus.DONE), dao.getById(ID))
    }

    @Test
    fun aLegacyRenameChangesOnlyNameSourceAndFile() = runBlocking {
        dao.insert(analysedRow())
        val before = requireNotNull(dao.getById(ID))

        dao.updateLegacyRename(ID, "Renamed.pdf", DocumentNameSource.SMART_APPLIED, "secure/Renamed.bdpdf")

        assertEquals(
            before.copy(
                fileName = "Renamed.pdf",
                nameSource = DocumentNameSource.SMART_APPLIED,
                fileUri = "secure/Renamed.bdpdf"
            ),
            dao.getById(ID)
        )
    }

    @Test
    fun aThumbnailCompareAndSetWinsOnlyAgainstTheValueItRead() = runBlocking {
        dao.insert(analysedRow().copy(thumbnailUri = null))
        val before = requireNotNull(dao.getById(ID))

        assertEquals("a NULL column matches a NULL expectation", 1, dao.replaceThumbnail(ID, null, "thumbs/first.bdthumb"))
        assertEquals(before.copy(thumbnailUri = "thumbs/first.bdthumb"), dao.getById(ID))
        assertEquals("thumbs/first.bdthumb", dao.storedThumbnailLocator(ID))

        assertEquals("a stale expectation loses", 0, dao.replaceThumbnail(ID, null, "thumbs/second.bdthumb"))
        assertEquals(0, dao.replaceThumbnail(ID, "thumbs/other.bdthumb", "thumbs/second.bdthumb"))
        assertEquals("thumbs/first.bdthumb", dao.storedThumbnailLocator(ID))

        assertEquals(1, dao.replaceThumbnail(ID, "thumbs/first.bdthumb", "thumbs/second.bdthumb"))
        assertEquals("thumbs/second.bdthumb", dao.storedThumbnailLocator(ID))
        assertEquals("a missing row is a lost compare-and-set", 0, dao.replaceThumbnail(404L, null, "thumbs/x.bdthumb"))
    }

    private fun analysedRow() = DocumentEntity(
        id = ID,
        fileName = "Draft.pdf",
        fileUri = "secure/draft.bdpdf",
        thumbnailUri = "thumbs/draft.bdthumb",
        createdAt = 1L,
        pageCount = 2,
        fileSizeBytes = 4096L,
        folderId = 3L,
        extractedText = "old text",
        ocrStatus = OcrStatus.DONE,
        category = "bank",
        suggestedName = "Smart name",
        suggestedNameBasis = "ISSUER",
        analysisType = "BANK",
        analysisIssuer = "Issuer",
        analysisDate = "2026-10-01",
        analysisConfidence = 0.75f,
        analysisSignalFingerprint = "fp",
        namingFinalPrivacyBand = "SAFE",
        namingSuppressedFieldCount = 1,
        isFavorite = true,
        requiresSignature = true,
        revisionNumber = 1L,
        currentPdfRef = "dpdf:00000000-0000-4000-8000-000000000001"
    )

    private companion object {
        const val ID = 5L
    }
}
