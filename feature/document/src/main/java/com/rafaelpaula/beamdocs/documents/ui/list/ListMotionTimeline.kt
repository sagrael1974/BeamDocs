package com.rafaelpaula.beamdocs.documents.ui.list

import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import com.rafaelpaula.beamdocs.core.privacy.PrivacyMetadata
import com.rafaelpaula.beamdocs.core.privacy.PrivacySafeString
import com.rafaelpaula.beamdocs.documents.domain.model.FolderFilter

/**
 * L0 of `docs/codex/LIST_ENTRY_MOTION_PLAN.md`: a debug timeline of what a documents surface
 * presents, one event per change. Temporary - L1 replaces or removes it.
 *
 * It records the shape of the page only: surface, mode, an opaque per-timeline folder key, enum
 * keys, counts and booleans. Document ids, titles, folder ids and names, the search query and the
 * category stay in memory for comparison and are never part of an event.
 */
internal enum class ListMotionSurface {
    Start,
    Hub,
    List,
    Favorites,
    Reminders
}

/** What one composition presents. [toString] is redacted because [documents] carries titles. */
internal class ListMotionFrame(
    val pageKey: ListMotionPageKey,
    val homeStream: Boolean,
    val content: DocumentsContentState,
    val documents: List<DocumentUiModel>,
    val itemKeys: List<String>,
    val reminderCount: Int,
    val folderCount: Int
) {
    override fun equals(other: Any?): Boolean =
        other is ListMotionFrame &&
            pageKey == other.pageKey &&
            homeStream == other.homeStream &&
            content == other.content &&
            documents == other.documents &&
            itemKeys == other.itemKeys &&
            reminderCount == other.reminderCount &&
            folderCount == other.folderCount

    override fun hashCode(): Int = pageKey.hashCode() * 31 + documents.size

    override fun toString(): String = "[list-motion-frame]"
}

/**
 * The page the user asked for. Only a change of this key is a new request. A folder is keyed by its
 * id alone (see [listMotionFolderOf]), so a rename is not a new request.
 */
internal data class ListMotionPageKey(
    val surface: ListMotionSurface,
    val mode: DocumentsTopLevelMode?,
    val folderFilter: FolderFilter,
    val quickFilter: QuickFilter?,
    val categoryFilter: String?,
    val searchQuery: String,
    val sortOrder: SortOrder
) {
    override fun toString(): String = "[list-motion-page-key]"
}

/** One change of the presented page, made only of log-safe values. */
internal data class ListMotionEvent(
    val sequence: Int,
    val surface: ListMotionSurface,
    val mode: DocumentsTopLevelMode?,
    val homeStream: Boolean,
    val folderKey: String,
    val quickFilter: QuickFilter?,
    val categoryActive: Boolean,
    val queryActive: Boolean,
    val sortOrder: SortOrder,
    val content: DocumentsContentState,
    val requestChanged: Boolean,
    val firstResultForRequest: Boolean,
    val rowsMatchRequest: Boolean,
    val rowCount: Int,
    val headerItemCount: Int,
    val leadingItemCount: Int,
    val rowSetChanged: Boolean,
    val rowContentChanged: Boolean,
    val itemStructureChanged: Boolean,
    val reminderCount: Int,
    val folderCount: Int
)

/**
 * Turns consecutive frames into events. One instance per composed surface, so two routes composed
 * during a navigation cross-fade never diff against each other.
 */
internal class ListMotionTimeline {
    private val folderKeys = mutableMapOf<Long, String>()
    private var previous: ListMotionFrame? = null
    private var requestHasResult = false
    private var sequence = 0

    fun observe(frame: ListMotionFrame): ListMotionEvent? {
        val last = previous
        if (frame == last) return null
        previous = frame
        val requestChanged = last == null || frame.pageKey != last.pageKey
        if (requestChanged) requestHasResult = false
        val isResult = frame.content != DocumentsContentState.Loading &&
            frame.content != DocumentsContentState.HomeLoading
        val firstResultForRequest = isResult && !requestHasResult
        if (isResult) requestHasResult = true
        val rowIds = frame.documents.map(DocumentUiModel::id)
        val rowSetChanged = last == null || rowIds != last.documents.map(DocumentUiModel::id)
        sequence += 1
        return ListMotionEvent(
            sequence = sequence,
            surface = frame.pageKey.surface,
            mode = frame.pageKey.mode,
            homeStream = frame.homeStream,
            folderKey = folderKeyOf(frame.pageKey.folderFilter),
            quickFilter = frame.pageKey.quickFilter,
            categoryActive = frame.pageKey.categoryFilter != null,
            queryActive = frame.pageKey.searchQuery.isNotBlank(),
            sortOrder = frame.pageKey.sortOrder,
            content = frame.content,
            requestChanged = requestChanged,
            firstResultForRequest = firstResultForRequest,
            rowsMatchRequest = frame.documents.all { it.belongsTo(frame.pageKey) },
            rowCount = frame.documents.size,
            headerItemCount = frame.itemKeys.count { DocumentListItem.documentIdOf(it) == null },
            leadingItemCount = frame.itemKeys.indexOfFirst { DocumentListItem.documentIdOf(it) != null }
                .let { index -> if (index < 0) frame.itemKeys.size else index },
            rowSetChanged = rowSetChanged,
            rowContentChanged = !rowSetChanged && frame.documents != last?.documents,
            itemStructureChanged = last == null || frame.itemKeys != last.itemKeys,
            reminderCount = frame.reminderCount,
            folderCount = frame.folderCount
        )
    }

    private fun folderKeyOf(filter: FolderFilter): String = when (filter) {
        FolderFilter.All -> "all"
        FolderFilter.Unfiled -> "unfiled"
        is FolderFilter.Folder -> folderKeys.getOrPut(filter.id) { "f${folderKeys.size + 1}" }
    }
}

/** Whether a presented row can belong to the requested view; category, quick filter and query are not checked. */
private fun DocumentUiModel.belongsTo(key: ListMotionPageKey): Boolean = when (key.mode) {
    DocumentsTopLevelMode.Favorites -> isFavorite
    else -> when (val filter = key.folderFilter) {
        FolderFilter.All -> true
        FolderFilter.Unfiled -> folderId == null
        is FolderFilter.Folder -> folderId == filter.id
    }
}

/** The folder part of a page key: its id without its name. */
internal fun listMotionFolderOf(filter: FolderFilter): FolderFilter =
    if (filter is FolderFilter.Folder) filter.copy(name = "") else filter

internal fun ListMotionEvent.toPrivacyMetadata(): PrivacyMetadata = PrivacyMetadata.of(
    "seq" to PrivacySafeString.count(sequence),
    "surface" to PrivacySafeString.safe(surface.name.lowercase()),
    "mode" to PrivacySafeString.safe(mode?.name?.lowercase() ?: "none"),
    "stream" to PrivacySafeString.safe(if (homeStream) "home" else "library"),
    "folder" to PrivacySafeString.safe(folderKey),
    "quickFilter" to PrivacySafeString.safe(quickFilter?.name?.lowercase() ?: "none"),
    "categoryActive" to PrivacySafeString.flag(categoryActive),
    "queryActive" to PrivacySafeString.flag(queryActive),
    "sort" to PrivacySafeString.safe(sortOrder.name.lowercase()),
    "content" to PrivacySafeString.safe(content.name.lowercase()),
    "requestChanged" to PrivacySafeString.flag(requestChanged),
    "firstResult" to PrivacySafeString.flag(firstResultForRequest),
    "rowsMatch" to PrivacySafeString.flag(rowsMatchRequest),
    "rows" to PrivacySafeString.count(rowCount),
    "headers" to PrivacySafeString.count(headerItemCount),
    "leading" to PrivacySafeString.count(leadingItemCount),
    "rowSetChanged" to PrivacySafeString.flag(rowSetChanged),
    "rowContentChanged" to PrivacySafeString.flag(rowContentChanged),
    "structureChanged" to PrivacySafeString.flag(itemStructureChanged),
    "reminders" to PrivacySafeString.count(reminderCount),
    "folders" to PrivacySafeString.count(folderCount)
)

/** The documents route's frame, read from the same inputs the screen renders. */
internal fun documentsListMotionFrame(
    binding: DocumentsScreenBinding,
    uiState: DocumentsUiState,
    selectedIds: Set<Long>,
    homeStream: Boolean
): ListMotionFrame {
    val filters = binding.filters
    val modes = documentsScreenModesOf(
        topLevelMode = binding.topLevelMode,
        uiState = uiState,
        forceDocumentList = binding.forceDocumentList,
        searchQuery = filters.searchQuery,
        selectedIds = selectedIds,
        currentFilter = filters.currentFilter,
        categoryFilter = filters.categoryFilter,
        quickFilter = filters.quickFilter
    )
    val success = uiState as? DocumentsUiState.Success
    return ListMotionFrame(
        pageKey = ListMotionPageKey(
            surface = when {
                binding.topLevelMode == DocumentsTopLevelMode.Favorites -> ListMotionSurface.Favorites
                modes.isFoldersRoot -> ListMotionSurface.Hub
                modes.isHomeRoot -> ListMotionSurface.Start
                else -> ListMotionSurface.List
            },
            mode = binding.topLevelMode,
            folderFilter = listMotionFolderOf(filters.currentFilter),
            quickFilter = filters.quickFilter,
            categoryFilter = filters.categoryFilter,
            searchQuery = filters.searchQuery,
            sortOrder = filters.sortOrder
        ),
        homeStream = homeStream,
        content = modes.contentState,
        documents = success?.documents.orEmpty(),
        itemKeys = success?.listItems.orEmpty().map(DocumentListItem::key),
        reminderCount = success?.allReminders?.size ?: 0,
        folderCount = binding.folders.size
    )
}

/** The due-date screen's frame: only its state and reminder count; its rows are not documents. */
internal fun remindersListMotionFrame(uiState: DocumentsUiState): ListMotionFrame {
    val success = uiState as? DocumentsUiState.Success
    return ListMotionFrame(
        pageKey = ListMotionPageKey(
            surface = ListMotionSurface.Reminders,
            mode = null,
            folderFilter = FolderFilter.All,
            quickFilter = null,
            categoryFilter = null,
            searchQuery = "",
            sortOrder = SortOrder.DATE_DESC
        ),
        homeStream = false,
        content = when (uiState) {
            DocumentsUiState.Loading -> DocumentsContentState.Loading
            DocumentsUiState.Empty -> DocumentsContentState.Empty
            is DocumentsUiState.Success -> DocumentsContentState.Success
            is DocumentsUiState.Error -> DocumentsContentState.Error
        },
        documents = emptyList(),
        itemKeys = emptyList(),
        reminderCount = success?.allReminders?.size ?: 0,
        folderCount = 0
    )
}

/** Reports each change of [frame] after the composition that presents it has been applied. */
@Composable
internal fun ListMotionTimelineEffect(
    frame: ListMotionFrame,
    onEvent: (ListMotionEvent) -> Unit
) {
    val timeline = remember { ListMotionTimeline() }
    SideEffect {
        timeline.observe(frame)?.let(onEvent)
    }
}
