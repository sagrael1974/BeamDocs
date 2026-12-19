package com.rafaelpaula.beamdocs.documents.ui.list

import com.rafaelpaula.beamdocs.documents.domain.model.LatestScanSummary
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentItem
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentReminder
import com.rafaelpaula.beamdocs.folders.domain.model.FolderFilter
import com.rafaelpaula.beamdocs.folders.domain.model.FolderItem
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow

/**
 * The list state the ViewModel owns and [DocumentsListStreams.library] reads.
 * Passed as one object so the stream entry point stays inside the parameter budget.
 */
class DocumentsListStreamInputs(
    /** The typed query with its Search session and revision; the stream reads it 300 ms after typing. */
    val search: StateFlow<DocumentSearchRevision>,
    val sortOrder: Flow<SortOrder>,
    val topLevelMode: Flow<DocumentsTopLevelMode>,
    val folderFilter: Flow<FolderFilter>,
    val categoryFilter: Flow<String?>,
    val quickFilter: Flow<QuickFilter?>,
    val folders: Flow<List<FolderItem>>,
    val thumbnails: Flow<Map<Long, ResolvedThumbnail>>,
    val dateContext: Flow<DocumentListDateContext>,
    /** Starts at 0; each Retry increments it and the stream reads again. */
    val loadAttempts: Flow<Int>
)

/** What [DocumentsListStreams.home] reads besides the repositories; see [DocumentsListStreamInputs]. */
class HomeStreamInputs(
    val folders: Flow<List<FolderItem>>,
    val thumbnails: Flow<Map<Long, ResolvedThumbnail>>,
    val dateContext: Flow<DocumentListDateContext>,
    val resolvePreviewThumbnails: suspend (List<DocumentItem>) -> Map<Long, ResolvedThumbnail>?,
    /** True once the prewarmed library reads the whole library and so owns the resolver's refs. */
    val libraryOwnsThumbnailRefs: () -> Boolean,
    val loadAttempts: Flow<Int>
)

internal data class FilterInputs(
    val topLevelMode: DocumentsTopLevelMode,
    val folderFilter: FolderFilter,
    val categoryFilter: String?,
    val folders: List<FolderItem>,
    val quickFilter: QuickFilter?
)

internal data class DocumentsSourceData(
    val documents: List<DocumentItem>,
    val reminders: List<DocumentReminder>,
    val thumbnails: Map<Long, ResolvedThumbnail>
)

internal data class DocumentsUiStateEmission(
    val state: DocumentsUiState,
    val documents: List<DocumentItem>,
    val isCompleteLibrary: Boolean
)

internal data class HomeRecentDocuments(
    val previewDocs: List<DocumentItem>,
    val recentDocs: List<DocumentItem>,
    val dateContext: DocumentListDateContext
)

/** The whole-library reads of Start, read together so Start stays loading until all have arrived. */
internal data class HomeLibraryFacts(
    val documentCount: Int,
    val unfiledCount: Int,
    val latestScan: LatestScanSummary?
)
