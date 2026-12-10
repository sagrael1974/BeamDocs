package com.rafaelpaula.beamdocs.documents.ui.list

import com.rafaelpaula.beamdocs.core.navigation.DocumentListFilter
import com.rafaelpaula.beamdocs.folders.domain.model.FolderFilter

/**
 * The one place that decides from the kind of list, never from its documents, whether a document
 * list is scoped to one folder (S3-B3a1, S3-B3c): a folder drill-down ([FolderFilter.Folder]), the
 * nested `Bez folderu` route ([DocumentListFilter.UNASSIGNED]) and the unfiled list the Move
 * snackbar's `Pokaż` opens ([FolderFilter.Unfiled]). `Wszystkie`, `Ostatnie` and the `Bez folderu`
 * chip of `Wszystkie` (a quick filter over the whole library) are not.
 *
 * Consumers: the card binding (no folder badge), the list's hero and heading items, and the folder
 * interior's bar. None of them repeats the condition.
 */
internal fun isScopedToOneFolder(
    currentFilter: FolderFilter,
    documentListFilter: DocumentListFilter?
): Boolean =
    currentFilter is FolderFilter.Folder ||
        currentFilter is FolderFilter.Unfiled ||
        documentListFilter == DocumentListFilter.UNASSIGNED
