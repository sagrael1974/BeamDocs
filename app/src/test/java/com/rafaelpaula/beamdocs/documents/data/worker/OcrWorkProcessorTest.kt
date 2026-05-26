package com.rafaelpaula.beamdocs.documents.data.worker

import com.rafaelpaula.beamdocs.core.ocr.OcrExtractionResult
import com.rafaelpaula.beamdocs.core.ocr.OcrTextExtractor
import com.rafaelpaula.beamdocs.documents.domain.intelligence.ConfidenceBreakdown
import com.rafaelpaula.beamdocs.documents.domain.intelligence.DocumentAnalysisResult
import com.rafaelpaula.beamdocs.documents.domain.intelligence.DocumentEntities
import com.rafaelpaula.beamdocs.documents.domain.intelligence.DocumentIntelligenceAnalyzer
import com.rafaelpaula.beamdocs.documents.domain.intelligence.DocumentType
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentItem
import com.rafaelpaula.beamdocs.documents.domain.model.OcrStatus
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentsRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class OcrWorkProcessorTest {

    @Test
    fun `process stores atomic success with normalized text and analysis`() = runTest {
        val repository = FakeDocumentsRepository()
        val extractor = FakeOcrTextExtractor(
            result = OcrExtractionResult(
                text = "Invoice\n\nTotal 123 PLN",
                pageCount = 1,
                successfulPages = 1,
                failedPages = 0
            )
        )
        val analyzer = FakeAnalyzer(
            result = analysisResult(
                type = DocumentType.INVOICE,
                suggestedName = "Acme Invoice 2026-05-26"
            )
        )

        val outcome = processor(repository, extractor, analyzer).process(DOCUMENT_ID, runAttemptCount = 0)

        assertEquals(OcrWorkOutcome.SUCCESS, outcome)
        assertEquals(StatusUpdate(DOCUMENT_ID, null, OcrStatus.PROCESSING), repository.statusUpdates.single())
        assertEquals(
            SuccessUpdate(
                id = DOCUMENT_ID,
                text = "Invoice Total 123 PLN",
                category = "invoice",
                suggestedName = "Acme Invoice 2026-05-26",
                analysisType = "INVOICE",
                analysisIssuer = "Acme",
                analysisDate = "2026-05-26",
                analysisConfidence = 0.82f
            ),
            repository.successUpdate
        )
        assertEquals("Invoice\n\nTotal 123 PLN", analyzer.receivedText)
    }

    @Test
    fun `process marks no text when extraction is blank`() = runTest {
        val repository = FakeDocumentsRepository()
        val extractor = FakeOcrTextExtractor(
            result = OcrExtractionResult(text = "   ", pageCount = 1, successfulPages = 1, failedPages = 0)
        )

        val outcome = processor(repository, extractor).process(DOCUMENT_ID, runAttemptCount = 0)

        assertEquals(OcrWorkOutcome.SUCCESS, outcome)
        assertEquals(
            listOf(
                StatusUpdate(DOCUMENT_ID, null, OcrStatus.PROCESSING),
                StatusUpdate(DOCUMENT_ID, null, OcrStatus.NO_TEXT)
            ),
            repository.statusUpdates
        )
        assertNull(repository.successUpdate)
    }

    @Test
    fun `process marks failed when extraction returns null`() = runTest {
        val repository = FakeDocumentsRepository()
        val extractor = FakeOcrTextExtractor(result = null)

        val outcome = processor(repository, extractor).process(DOCUMENT_ID, runAttemptCount = 0)

        assertEquals(OcrWorkOutcome.SUCCESS, outcome)
        assertEquals(
            listOf(
                StatusUpdate(DOCUMENT_ID, null, OcrStatus.PROCESSING),
                StatusUpdate(DOCUMENT_ID, null, OcrStatus.FAILED)
            ),
            repository.statusUpdates
        )
    }

    @Test
    fun `process keeps readable text but marks failed on partial page failure`() = runTest {
        val repository = FakeDocumentsRepository()
        val extractor = FakeOcrTextExtractor(
            result = OcrExtractionResult(
                text = "Page one text",
                pageCount = 2,
                successfulPages = 1,
                failedPages = 1
            )
        )

        val outcome = processor(repository, extractor).process(DOCUMENT_ID, runAttemptCount = 0)

        assertEquals(OcrWorkOutcome.SUCCESS, outcome)
        assertEquals(
            listOf(
                StatusUpdate(DOCUMENT_ID, null, OcrStatus.PROCESSING),
                StatusUpdate(DOCUMENT_ID, "Page one text", OcrStatus.FAILED)
            ),
            repository.statusUpdates
        )
        assertNull(repository.successUpdate)
    }

    @Test
    fun `process keeps readable text but marks failed when analysis throws`() = runTest {
        val repository = FakeDocumentsRepository()
        val extractor = FakeOcrTextExtractor(
            result = OcrExtractionResult(
                text = "Readable text",
                pageCount = 1,
                successfulPages = 1,
                failedPages = 0
            )
        )
        val analyzer = FakeAnalyzer(error = IllegalStateException("analysis failed"))

        val outcome = processor(repository, extractor, analyzer).process(DOCUMENT_ID, runAttemptCount = 0)

        assertEquals(OcrWorkOutcome.SUCCESS, outcome)
        assertEquals(
            listOf(
                StatusUpdate(DOCUMENT_ID, null, OcrStatus.PROCESSING),
                StatusUpdate(DOCUMENT_ID, "Readable text", OcrStatus.FAILED)
            ),
            repository.statusUpdates
        )
        assertNull(repository.successUpdate)
    }

    @Test
    fun `process retries transient crashes before final attempt`() = runTest {
        val repository = FakeDocumentsRepository()
        val extractor = FakeOcrTextExtractor(error = IllegalStateException("temporary"))

        val outcome = processor(repository, extractor).process(DOCUMENT_ID, runAttemptCount = 0)

        assertEquals(OcrWorkOutcome.RETRY, outcome)
        assertEquals(listOf(StatusUpdate(DOCUMENT_ID, null, OcrStatus.PROCESSING)), repository.statusUpdates)
    }

    @Test
    fun `process marks failed on final crash attempt`() = runTest {
        val repository = FakeDocumentsRepository()
        val extractor = FakeOcrTextExtractor(error = IllegalStateException("final"))

        val outcome = processor(repository, extractor).process(DOCUMENT_ID, runAttemptCount = 2)

        assertEquals(OcrWorkOutcome.SUCCESS, outcome)
        assertEquals(
            listOf(
                StatusUpdate(DOCUMENT_ID, null, OcrStatus.PROCESSING),
                StatusUpdate(DOCUMENT_ID, null, OcrStatus.FAILED)
            ),
            repository.statusUpdates
        )
    }

    private fun processor(
        repository: FakeDocumentsRepository,
        extractor: FakeOcrTextExtractor,
        analyzer: FakeAnalyzer = FakeAnalyzer()
    ) = OcrWorkProcessor(repository, extractor, analyzer)

    private fun analysisResult(
        type: DocumentType = DocumentType.INVOICE,
        suggestedName: String = "Suggested name"
    ) = DocumentAnalysisResult(
        suggestedName = suggestedName,
        documentType = type,
        entities = DocumentEntities(
            issuer = "Acme",
            date = "2026-05-26"
        ),
        confidence = ConfidenceBreakdown(
            overall = 0.82f,
            type = 0.9f,
            issuer = 0.8f,
            date = 0.7f,
            number = 0.0f,
            amount = 0.0f
        )
    )

    private class FakeOcrTextExtractor(
        private val result: OcrExtractionResult? = OcrExtractionResult(
            text = "Readable text",
            pageCount = 1,
            successfulPages = 1,
            failedPages = 0
        ),
        private val error: Exception? = null
    ) : OcrTextExtractor {
        override suspend fun extract(pdfPath: String): OcrExtractionResult? {
            error?.let { throw it }
            return result
        }
    }

    private class FakeAnalyzer(
        private val result: DocumentAnalysisResult = DocumentAnalysisResult(
            suggestedName = "Suggested name",
            documentType = DocumentType.OTHER,
            entities = DocumentEntities(),
            confidence = ConfidenceBreakdown.zero()
        ),
        private val error: Exception? = null
    ) : DocumentIntelligenceAnalyzer {
        var receivedText: String? = null
            private set

        override fun analyze(ocrText: String, createdAtMillis: Long): DocumentAnalysisResult {
            error?.let { throw it }
            receivedText = ocrText
            return result
        }
    }

    private class FakeDocumentsRepository : DocumentsRepository {
        val statusUpdates = mutableListOf<StatusUpdate>()
        var successUpdate: SuccessUpdate? = null

        override fun getDocuments(): Flow<List<DocumentItem>> = emptyFlow()

        override suspend fun getDocument(id: Long): DocumentItem? = DocumentItem(
            id = id,
            fileName = "scan.pdf",
            fileUri = "path/to/scan.pdf",
            thumbnailUri = null,
            createdAt = 123L,
            pageCount = 1
        )

        override fun getDocumentFlow(id: Long): Flow<DocumentItem?> = unsupported()

        override suspend fun updateOcrStatus(id: Long, text: String?, status: OcrStatus) {
            statusUpdates += StatusUpdate(id, text, status)
        }

        override suspend fun updateOcrSuccessWithAnalysis(
            id: Long,
            text: String,
            category: String?,
            suggestedName: String?,
            analysisType: String?,
            analysisIssuer: String?,
            analysisDate: String?,
            analysisConfidence: Float?
        ) {
            successUpdate = SuccessUpdate(
                id = id,
                text = text,
                category = category,
                suggestedName = suggestedName,
                analysisType = analysisType,
                analysisIssuer = analysisIssuer,
                analysisDate = analysisDate,
                analysisConfidence = analysisConfidence
            )
        }

        override suspend fun saveDocument(
            fileName: String,
            fileUri: String,
            thumbnailUri: String?,
            pageCount: Int,
            requiresSignature: Boolean,
            sourceType: String,
            isPending: Boolean
        ): Long = unsupported()

        override suspend fun saveSignedCopy(
            sourceDocumentId: Long,
            fileName: String,
            fileUri: String,
            thumbnailUri: String?,
            pageCount: Int
        ): Long = unsupported()

        override suspend fun renameDocument(id: Long, newName: String): Unit = unsupported()
        override suspend fun deleteDocument(id: Long): Unit = unsupported()
        override suspend fun cleanupPendingDocumentsOlderThan(cutoffMillis: Long): List<Long> = unsupported()
        override suspend fun commitPendingDocument(id: Long): Unit = unsupported()
        @Deprecated("Superseded by in-memory filtering in ViewModel using DocumentSearchMatcher")
        override fun searchDocuments(query: String, includeContent: Boolean): Flow<List<DocumentItem>> = unsupported()
        override suspend fun moveDocumentsToFolder(ids: List<Long>, folderId: Long?): Unit = unsupported()
        override suspend fun updateRequiresSignature(id: Long, requiresSignature: Boolean): Unit = unsupported()
        override fun getDocumentsByFolder(folderId: Long?): Flow<List<DocumentItem>> = unsupported()
        override suspend fun getDocumentCountByFolder(folderId: Long): Int = unsupported()
        override suspend fun updateSmartMetadata(id: Long, category: String?, suggestedName: String?): Unit = unsupported()
        override suspend fun updateDocumentAnalysis(
            id: Long,
            category: String?,
            suggestedName: String?,
            analysisType: String?,
            analysisIssuer: String?,
            analysisDate: String?,
            analysisConfidence: Float?
        ): Unit = unsupported()

        private fun unsupported(): Nothing = throw UnsupportedOperationException("Not used in this test")
    }

    private data class StatusUpdate(
        val id: Long,
        val text: String?,
        val status: OcrStatus
    )

    private data class SuccessUpdate(
        val id: Long,
        val text: String,
        val category: String?,
        val suggestedName: String?,
        val analysisType: String?,
        val analysisIssuer: String?,
        val analysisDate: String?,
        val analysisConfidence: Float?
    )

    private companion object {
        private const val DOCUMENT_ID = 42L
    }
}
