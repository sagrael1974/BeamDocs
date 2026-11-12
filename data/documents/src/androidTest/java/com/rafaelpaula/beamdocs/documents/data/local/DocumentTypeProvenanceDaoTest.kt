package com.rafaelpaula.beamdocs.documents.data.local

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentTypeSource
import com.rafaelpaula.beamdocs.documents.domain.model.OcrStatus
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * BK0a on real SQLite: a manual type (`typeSource = USER`) survives every OCR and Smart write,
 * because each `UPDATE` checks the marker when it writes. An `AUTO` type is overwritten and
 * cleared as before schema 35. Every step reads the row back.
 */
@RunWith(AndroidJUnit4::class)
class DocumentTypeProvenanceDaoTest {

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
    fun theManualTypeChangeWritesTypeCategoryAndMarkerOnly() = runBlocking {
        dao.insert(analysedRow())
        val before = row()

        dao.updateManualDocumentType(ID, MANUAL_TYPE, MANUAL_CATEGORY)

        assertEquals(
            before.copy(analysisType = MANUAL_TYPE, category = MANUAL_CATEGORY, typeSource = DocumentTypeSource.USER),
            row()
        )
    }

    @Test
    fun anAutoTypeIsOverwrittenAndClearedAsBefore() = runBlocking {
        dao.insert(analysedRow())

        writeOcrSuccess(type = "BANK", category = "bank")
        assertEquals("BANK" to "bank", row().typeAndCategory())

        dao.updateSmartMetadata(ID, "work", "Smart")
        assertEquals("BANK" to "work", row().typeAndCategory())

        dao.updateOcrStatus(ID, null, OcrStatus.PROCESSING, clearAnalysis = true)
        assertEquals(null to null, row().typeAndCategory())
        assertEquals(DocumentTypeSource.AUTO, row().typeSource)
    }

    @Test
    fun aManualTypeSurvivesProcessingSuccessAndFailureOfAReRunOcr() = runBlocking {
        dao.insert(analysedRow())
        dao.updateManualDocumentType(ID, MANUAL_TYPE, MANUAL_CATEGORY)

        dao.updateOcrStatus(ID, null, OcrStatus.PROCESSING, clearAnalysis = true)
        val processing = row()
        assertEquals(MANUAL, processing.typeAndCategory())
        assertEquals("the rest of the analysis clears as today", clearedAnalysisOf(processing), processing)

        writeOcrSuccess(type = "BANK", category = "bank")
        val done = row()
        assertEquals(MANUAL, done.typeAndCategory())
        assertEquals("fresh text", done.extractedText)
        assertEquals("Fresh issuer", done.analysisIssuer)
        assertEquals("fresh-fp", done.analysisSignalFingerprint)
        assertEquals("Fresh name", done.suggestedName)

        dao.updateOcrStatus(ID, "partial", OcrStatus.FAILED, clearAnalysis = true)
        val failed = row()
        assertEquals(MANUAL, failed.typeAndCategory())
        assertEquals(OcrStatus.FAILED, failed.ocrStatus)
        assertEquals(null, failed.analysisIssuer)
        assertEquals(DocumentTypeSource.USER, failed.typeSource)
    }

    @Test
    fun aManualTypeIsNotClearedByAnyNonDoneStatus() = runBlocking {
        dao.insert(analysedRow())
        dao.updateManualDocumentType(ID, MANUAL_TYPE, MANUAL_CATEGORY)

        listOf(OcrStatus.PENDING, OcrStatus.PROCESSING, OcrStatus.FAILED, OcrStatus.NO_TEXT).forEach { status ->
            dao.updateOcrStatus(ID, null, status, clearAnalysis = true)
            assertEquals("$status", MANUAL, row().typeAndCategory())
        }
    }

    @Test
    fun aSmartWriteCarryingTheOldCategoryKeepsTheManualCategory() = runBlocking {
        dao.insert(analysedRow())
        dao.updateManualDocumentType(ID, MANUAL_TYPE, MANUAL_CATEGORY)

        dao.updateSmartMetadata(ID, "bank", "Accepted name")

        val stored = row()
        assertEquals(MANUAL, stored.typeAndCategory())
        assertEquals("suggestedName is written as today", "Accepted name", stored.suggestedName)
    }

    @Test
    fun aManualChangeAfterOcrKeepsTheManualTypeAndTheFreshOcrFields() = runBlocking {
        dao.insert(analysedRow())
        writeOcrSuccess(type = "BANK", category = "bank")
        val afterOcr = row()

        dao.updateManualDocumentType(ID, MANUAL_TYPE, MANUAL_CATEGORY)

        assertEquals(
            afterOcr.copy(analysisType = MANUAL_TYPE, category = MANUAL_CATEGORY, typeSource = DocumentTypeSource.USER),
            row()
        )
    }

    private suspend fun writeOcrSuccess(type: String, category: String) {
        dao.updateOcrSuccessWithAnalysis(
            id = ID,
            text = "fresh text",
            category = category,
            suggestedName = "Fresh name",
            analysisType = type,
            analysisIssuer = "Fresh issuer",
            analysisDate = "2026-11-01",
            analysisConfidence = 0.9f,
            analysisSignalFingerprint = "fresh-fp",
            namingFinalPrivacyBand = "HIGH",
            namingSuppressedFieldCount = 0,
            suggestedNameBasis = "DOCUMENT_TYPE"
        )
    }

    private suspend fun row(): DocumentEntity = requireNotNull(dao.getById(ID))

    private fun DocumentEntity.typeAndCategory() = analysisType to category

    private fun clearedAnalysisOf(entity: DocumentEntity) = entity.copy(
        suggestedName = null,
        analysisIssuer = null,
        analysisDate = null,
        analysisConfidence = null,
        analysisSignalFingerprint = null,
        namingFinalPrivacyBand = null,
        namingSuppressedFieldCount = 0
    )

    private fun analysedRow() = DocumentEntity(
        id = ID,
        fileName = "Draft.pdf",
        fileUri = "secure/draft.bdpdf",
        thumbnailUri = "thumbs/draft.bdthumb",
        createdAt = 1L,
        pageCount = 1,
        extractedText = "old text",
        ocrStatus = OcrStatus.DONE,
        category = "receipt",
        suggestedName = "Old name",
        analysisType = "RECEIPT",
        analysisIssuer = "Old issuer",
        analysisDate = "2026-10-01",
        analysisConfidence = 0.6f,
        analysisSignalFingerprint = "old-fp",
        namingFinalPrivacyBand = "SAFE",
        namingSuppressedFieldCount = 1
    )

    private companion object {
        const val ID = 7L
        const val MANUAL_TYPE = "INSURANCE"
        const val MANUAL_CATEGORY = "insurance"
        val MANUAL = MANUAL_TYPE to MANUAL_CATEGORY
    }
}
