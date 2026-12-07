package com.rafaelpaula.beamdocs.documents.ui.list

import com.rafaelpaula.beamdocs.documents.domain.ocr.OcrStatus
import java.time.LocalDate
import java.time.ZoneOffset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class DocumentsTabFilterTest {

    private val today = LocalDate.of(2026, 12, 7)
    private val dateContext = DocumentListDateContext(today = today, zoneId = ZoneOffset.UTC)

    // Two days, newest first. Membership overlaps: 1 is in all three chips, 4 in none.
    private val library = listOf(
        document(id = 1L, day = today, favorite = true, folderId = null),
        document(id = 2L, day = today, favorite = true, folderId = FOLDER),
        document(id = 3L, day = today.minusDays(3), favorite = false, folderId = null),
        document(id = 4L, day = today.minusDays(3), favorite = false, folderId = FOLDER),
        document(id = 5L, day = today.minusDays(3), favorite = false, folderId = FOLDER)
    )

    // 1 has a future due date, 5 a past one; 99 is a due date whose document is gone.
    private val dueDateIds = setOf(1L, 5L, 99L)

    @Test
    fun `chip totals count the whole library whatever chip is selected`() {
        DocumentsChip.entries.map<DocumentsChip, DocumentsChip?> { it }.plus(null).forEach { chip ->
            val segment = segmentOf(chip)

            assertEquals(5, segment.libraryCount)
            assertEquals(DocumentsChipCounts(important = 2, withDueDate = 2, unfiled = 2), segment.chipCounts)
        }
    }

    @Test
    fun `no chip keeps the library rows unchanged`() {
        val data = libraryData()

        assertSame(data, documentsAllSegmentOf(data, dueDateIds, chip = null).visible)
    }

    @Test
    fun `important keeps the marked documents`() {
        assertEquals(listOf(1L, 2L), segmentOf(DocumentsChip.Important).visibleIds())
    }

    @Test
    fun `with due date keeps past and future due dates and ignores a due date without its document`() {
        assertEquals(listOf(1L, 5L), segmentOf(DocumentsChip.WithDueDate).visibleIds())
    }

    @Test
    fun `unfiled keeps the documents in no folder`() {
        assertEquals(listOf(1L, 3L), segmentOf(DocumentsChip.Unfiled).visibleIds())
    }

    @Test
    fun `kept rows are the builder's rows for the kept documents, without an empty heading`() {
        DocumentsChip.entries.forEach { chip ->
            val visible = segmentOf(chip).visible

            assertEquals(
                buildDocumentListItems(visible.documents, DocumentListGrouping.DateAdded, dateContext),
                visible.items
            )
        }
        // Important keeps only today's documents: the older day's heading goes with them.
        val important = segmentOf(DocumentsChip.Important).visible.items
        assertEquals(1, important.count { it is DocumentListItem.Header })
    }

    @Test
    fun `undated grouping keeps its heading only above a kept undated document`() {
        val undated = DocumentListData(
            documents = library,
            items = listOf(
                DocumentListItem.Document(library[0]),
                DocumentListItem.UndatedDocumentDateHeader,
                DocumentListItem.Document(library[3])
            )
        )

        val kept = documentsAllSegmentOf(undated, dueDateIds, DocumentsChip.Unfiled).visible.items

        assertEquals(listOf<DocumentListItem>(DocumentListItem.Document(library[0])), kept)
    }

    @Test
    fun `a chip that keeps nothing gives an empty result with the totals`() {
        val noneImportant = library.map { it.copy(isFavorite = false) }
        val data = DocumentListData(
            documents = noneImportant,
            items = buildDocumentListItems(noneImportant, DocumentListGrouping.DateAdded, dateContext)
        )

        val segment = documentsAllSegmentOf(data, dueDateIds, DocumentsChip.Important)

        assertTrue(segment.visible.documents.isEmpty())
        assertTrue(segment.visible.items.isEmpty())
        assertEquals(0, segment.chipCounts.important)
        assertEquals(5, segment.libraryCount)
    }

    private fun segmentOf(chip: DocumentsChip?): DocumentsAllSegment =
        documentsAllSegmentOf(libraryData(), dueDateIds, chip)

    private fun libraryData(): DocumentListData =
        DocumentListData(
            documents = library,
            items = buildDocumentListItems(library, DocumentListGrouping.DateAdded, dateContext)
        )

    private fun DocumentsAllSegment.visibleIds(): List<Long> {
        val fromRows = visible.items.filterIsInstance<DocumentListItem.Document>().map { it.document.id }
        assertEquals(visible.documents.map { it.id }, fromRows)
        return fromRows
    }

    private fun document(id: Long, day: LocalDate, favorite: Boolean, folderId: Long?): DocumentUiModel =
        DocumentUiModel(
            id = id,
            fileName = "Synthetic $id.pdf",
            displayName = "Synthetic $id",
            createdAtMillis = day.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli() + id,
            formattedDate = day.toString(),
            pageCount = 1,
            thumbnailUri = null,
            fileUri = "/synthetic/$id.pdf",
            formattedSize = "1 KB",
            ocrStatus = OcrStatus.DONE,
            extractedText = null,
            folderId = folderId,
            isFavorite = favorite
        )

    private companion object {
        const val FOLDER = 7L
    }
}
