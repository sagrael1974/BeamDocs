package com.rafaelpaula.beamdocs.documents.ui.list

import com.rafaelpaula.beamdocs.documents.domain.model.OcrStatus
import org.junit.Assert.assertEquals
import org.junit.Test

class QuickFilterTest {
    @Test
    fun `applyQuickFilter should return only to sign documents`() {
        val documents = listOf(
            buildDocument(id = 1, requiresSignature = true, isSignedCopy = false),
            buildDocument(id = 2, requiresSignature = false, isSignedCopy = false),
            buildDocument(id = 3, requiresSignature = true, isSignedCopy = true)
        )

        val actualResult = applyQuickFilter(
            documents = documents,
            filter = QuickFilter.ToSign,
            nowMillis = NOW
        )

        assertEquals(listOf(1L), actualResult.map { it.id })
    }

    @Test
    fun `applyQuickFilter should return only current month documents`() {
        val documents = listOf(
            buildDocument(id = 1, createdAtMillis = NOW),
            buildDocument(id = 2, createdAtMillis = NOW - (40L * 24L * 60L * 60L * 1000L))
        )

        val actualResult = applyQuickFilter(
            documents = documents,
            filter = QuickFilter.ThisMonth,
            nowMillis = NOW
        )

        assertEquals(listOf(1L), actualResult.map { it.id })
    }

    @Test
    fun `applyQuickFilter should return only invoice documents`() {
        val documents = listOf(
            buildDocument(id = 1, category = "invoice"),
            buildDocument(id = 2, category = "receipt")
        )

        val actualResult = applyQuickFilter(
            documents = documents,
            filter = QuickFilter.Invoices,
            nowMillis = NOW
        )

        assertEquals(listOf(1L), actualResult.map { it.id })
    }

    @Test
    fun `applyQuickFilter should return only receipt documents`() {
        val documents = listOf(
            buildDocument(id = 1, category = "receipt"),
            buildDocument(id = 2, category = "invoice")
        )

        val actualResult = applyQuickFilter(
            documents = documents,
            filter = QuickFilter.Receipts,
            nowMillis = NOW
        )

        assertEquals(listOf(1L), actualResult.map { it.id })
    }

    @Test
    fun `applyQuickFilter should return only unfiled documents`() {
        val documents = listOf(
            buildDocument(id = 1, folderId = null),
            buildDocument(id = 2, folderId = 10L)
        )

        val actualResult = applyQuickFilter(
            documents = documents,
            filter = QuickFilter.Unfiled,
            nowMillis = NOW
        )

        assertEquals(listOf(1L), actualResult.map { it.id })
    }

    @Test
    fun `applyQuickFilter should return only recent documents`() {
        val documents = listOf(
            buildDocument(id = 1, createdAtMillis = NOW - (2L * 24L * 60L * 60L * 1000L)), // 2 days ago
            buildDocument(id = 2, createdAtMillis = NOW - (10L * 24L * 60L * 60L * 1000L)) // 10 days ago
        )

        val actualResult = applyQuickFilter(
            documents = documents,
            filter = QuickFilter.Recent,
            nowMillis = NOW
        )

        assertEquals(listOf(1L), actualResult.map { it.id })
    }

    @Test
    fun `applyQuickFilter should include filed documents in recent`() {
        val documents = listOf(
            buildDocument(id = 1, createdAtMillis = NOW, folderId = null),
            buildDocument(id = 2, createdAtMillis = NOW, folderId = 10L),
            buildDocument(id = 3, createdAtMillis = NOW - (10L * 24L * 60L * 60L * 1000L), folderId = null)
        )

        val actualResult = applyQuickFilter(
            documents = documents,
            filter = QuickFilter.Recent,
            nowMillis = NOW
        )

        assertEquals(listOf(1L, 2L), actualResult.map { it.id })
    }

    private fun buildDocument(
        id: Long,
        createdAtMillis: Long = NOW,
        category: String? = null,
        folderId: Long? = null,
        requiresSignature: Boolean = false,
        isSignedCopy: Boolean = false
    ): DocumentUiModel {
        return DocumentUiModel(
            id = id,
            fileName = "Document $id.pdf",
            displayName = "Document $id",
            createdAtMillis = createdAtMillis,
            formattedDate = "today",
            pageCount = 1,
            thumbnailUri = null,
            fileUri = "/tmp/document_$id.pdf",
            formattedSize = "1 KB",
            ocrStatus = OcrStatus.DONE,
            extractedText = null,
            folderId = folderId,
            folderName = null,
            category = category,
            categoryLabel = null,
            suggestedName = null,
            requiresSignature = requiresSignature,
            isSignedCopy = isSignedCopy
        )
    }

    companion object {
        private const val NOW = 1_746_900_000_000L
    }
}
