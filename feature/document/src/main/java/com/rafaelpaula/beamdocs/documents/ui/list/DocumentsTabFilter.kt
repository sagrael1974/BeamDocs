package com.rafaelpaula.beamdocs.documents.ui.list

/** The two root segments of the Dokumenty tab. */
internal enum class DocumentsSegment {
    /** Every committed document, narrowed by at most one [DocumentsChip]. */
    All,

    /** The folder hub. */
    Folders
}

/**
 * The filter chips of the "Wszystkie" segment. One at a time; none means the whole library. They
 * are not the shared view filter ([DocumentsFilterBinding]), so Search and nested lists ignore them.
 */
internal enum class DocumentsChip {
    /** Documents marked important (`isFavorite`). */
    Important,

    /** Documents with a committed due date, past or future, with or without a notification. */
    WithDueDate,

    /** Documents in no folder. */
    Unfiled
}

/** How many documents of the unfiltered library each chip keeps. */
internal data class DocumentsChipCounts(
    val important: Int,
    val withDueDate: Int,
    val unfiled: Int
) {
    fun of(chip: DocumentsChip): Int =
        when (chip) {
            DocumentsChip.Important -> important
            DocumentsChip.WithDueDate -> withDueDate
            DocumentsChip.Unfiled -> unfiled
        }
}

/** What the "Wszystkie" segment renders: library total, chip totals and the rows the chip keeps. */
internal data class DocumentsAllSegment(
    val libraryCount: Int,
    val chipCounts: DocumentsChipCounts,
    val visible: DocumentListData
)

/**
 * The one owner of chip membership and counts over the committed library.
 *
 * [library] is the unfiltered library in its shown order, with the rows the list builder prepared
 * for it. [dueDateDocumentIds] are the documents with a committed due date; a due date whose
 * document is not in the library counts for nothing. Totals are always over the whole library,
 * whatever [chip] is selected. The kept rows are the builder's rows of the library with the other
 * documents removed and every heading left without a document dropped, so no stale card and no
 * empty heading reach the list.
 */
internal fun documentsAllSegmentOf(
    library: DocumentListData,
    dueDateDocumentIds: Set<Long>,
    chip: DocumentsChip?
): DocumentsAllSegment {
    val documents = library.documents
    val counts = DocumentsChipCounts(
        important = documents.count { it.matches(DocumentsChip.Important, dueDateDocumentIds) },
        withDueDate = documents.count { it.matches(DocumentsChip.WithDueDate, dueDateDocumentIds) },
        unfiled = documents.count { it.matches(DocumentsChip.Unfiled, dueDateDocumentIds) }
    )
    val visible = if (chip == null) {
        library
    } else {
        val kept = documents.filter { it.matches(chip, dueDateDocumentIds) }
        val keptIds = kept.mapTo(HashSet(kept.size)) { it.id }
        DocumentListData(documents = kept, items = library.items.keepingDocuments(keptIds))
    }
    return DocumentsAllSegment(libraryCount = documents.size, chipCounts = counts, visible = visible)
}

private fun DocumentUiModel.matches(chip: DocumentsChip, dueDateDocumentIds: Set<Long>): Boolean =
    when (chip) {
        DocumentsChip.Important -> isFavorite
        DocumentsChip.WithDueDate -> id in dueDateDocumentIds
        DocumentsChip.Unfiled -> folderId == null
    }

/** The rows of [keptIds] with the headings that still introduce at least one of them. */
private fun List<DocumentListItem>.keepingDocuments(keptIds: Set<Long>): List<DocumentListItem> {
    val kept = ArrayList<DocumentListItem>()
    var pendingHeader: DocumentListItem.Header? = null
    for (item in this) {
        when (item) {
            is DocumentListItem.Header -> pendingHeader = item
            is DocumentListItem.Document -> if (item.document.id in keptIds) {
                pendingHeader?.let(kept::add)
                pendingHeader = null
                kept += item
            }
        }
    }
    return kept
}
