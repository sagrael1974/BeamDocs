package com.rafaelpaula.beamdocs.documents.ui.list.folders

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import com.rafaelpaula.beamdocs.core.common.CoroutineDispatchers
import com.rafaelpaula.beamdocs.core.platform.StringResourceProvider
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentItem
import com.rafaelpaula.beamdocs.folders.domain.model.FolderItem
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentQueries
import com.rafaelpaula.beamdocs.folders.domain.repository.FoldersRepository
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentListDateContext
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentListDateContextSource
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentCardDateSource
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentListItem
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentSearchMatch
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentSearchMatchTag
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentSearchMatcher
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentSearchMatches
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentSearchRevision
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentsResultIdentity
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentUiModel
import com.rafaelpaula.beamdocs.documents.ui.list.buildSearchResultItems
import com.rafaelpaula.beamdocs.documents.ui.list.toUiModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.StateFlow
import java.text.Collator
import java.util.Locale
import javax.inject.Inject

@HiltViewModel
class FolderHubSearchStateHolder @Inject constructor(
    private val savedStateHandle: SavedStateHandle,
    private val foldersRepository: FoldersRepository,
    private val documentsRepository: DocumentQueries,
    private val stringResourceProvider: StringResourceProvider,
    private val dispatchers: CoroutineDispatchers,
    private val dateContextSource: DocumentListDateContextSource
) : ViewModel() {

    val query: StateFlow<String> = savedStateHandle.getStateFlow(QueryKey, "")

    /** The last state [searchUiState] published, so a failing read can withdraw its match. */
    private var lastPublished: FolderHubSearchUiState? = null

    private val search = MutableStateFlow(DocumentSearchRevision.restored(query.value))

    /** The Search session and query revision of [query]; never saved. A match shows only for the current one. */
    val searchRevision: StateFlow<DocumentSearchRevision> = search.asStateFlow()

    @OptIn(ExperimentalCoroutinesApi::class)
    val searchUiState: StateFlow<FolderHubSearchUiState> = search
        .flatMapLatest { revision ->
            val rawQuery = revision.query
            val normalizedQuery = normalizeQuery(rawQuery)
            if (normalizedQuery.length < DocumentSearchMinimumLength) {
                combineSearchInputs().map { inputs ->
                    buildSearchUiState(
                        rawQuery = rawQuery,
                        normalizedQuery = normalizedQuery,
                        folders = inputs.folders,
                        documents = inputs.documents,
                        dateContext = inputs.dateContext,
                        documentSearchStatus = DocumentSearchStatus.BelowMinimumQueryLength
                    )
                }.flowOn(dispatchers.default)
            } else {
                combineSearchInputs()
                    .flatMapLatest { inputs ->
                        flow {
                            emit(
                                buildSearchUiState(
                                    rawQuery = rawQuery,
                                    normalizedQuery = normalizedQuery,
                                    folders = inputs.folders,
                                    documents = inputs.documents,
                                    dateContext = inputs.dateContext,
                                    documentSearchStatus = DocumentSearchStatus.Searching
                                )
                            )
                            delay(DocumentSearchDebounceMillis)
                            emit(
                                buildSearchUiState(
                                    rawQuery = rawQuery,
                                    normalizedQuery = normalizedQuery,
                                    folders = inputs.folders,
                                    documents = inputs.documents,
                                    dateContext = inputs.dateContext,
                                    documentSearchStatus = DocumentSearchStatus.Completed,
                                    revision = revision
                                )
                            )
                        }
                    }
                    .flowOn(dispatchers.default)
            }
        }
        .onEach { published -> lastPublished = published }
        .catch { failure ->
            // A failing read passes on as before (SR-20, observed); only the last result's match goes first.
            lastPublished?.let { emit(it.copy(documentMatches = null)) }
            throw failure
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = FolderHubSearchUiState()
        )

    fun setQuery(query: String) {
        search.value = search.value.next(query)
        savedStateHandle[QueryKey] = query
    }

    private fun combineSearchInputs() = combine(
        foldersRepository.getFolders(),
        documentsRepository.getDocuments(),
        // A search result list is short-lived; collecting it again re-reads the day.
        dateContextSource.contexts(refreshRequests = emptyFlow())
    ) { folders: List<FolderItem>, documents: List<DocumentItem>, dateContext: DocumentListDateContext ->
        FolderHubSearchInputs(folders = folders, documents = documents, dateContext = dateContext)
    }

    private fun buildSearchUiState(
        rawQuery: String,
        normalizedQuery: String,
        folders: List<FolderItem>,
        documents: List<DocumentItem>,
        dateContext: DocumentListDateContext,
        documentSearchStatus: DocumentSearchStatus,
        revision: DocumentSearchRevision? = null
    ): FolderHubSearchUiState {
        val folderResults = if (normalizedQuery.isBlank()) {
            emptyList()
        } else {
            folders
                .filter { folder ->
                    normalizeQuery(folder.name).contains(normalizedQuery)
                }
                .sortedWith(folderSearchComparator(normalizedQuery))
        }
        val folderNamesById = folders.associate { it.id to it.name }
        val documentResults = if (documentSearchStatus == DocumentSearchStatus.Completed) {
            documents.map { document ->
                document.toUiModel().copy(folderName = folderNamesById[document.folderId])
            }.filter { document ->
                val translatedCategory = document.categoryLabel?.let(stringResourceProvider::getString)
                DocumentSearchMatcher.matchesSearchQuery(
                    document = document,
                    query = rawQuery,
                    translatedCategory = translatedCategory
                )
            }
        } else {
            emptyList()
        }
        return FolderHubSearchUiState(
            rawQuery = rawQuery,
            normalizedQuery = normalizedQuery,
            folderResults = folderResults,
            documentResults = documentResults,
            // Results keep the repository's newest-added-first order: flat, each card with its date added.
            documentResultItems = buildSearchResultItems(
                documents = documentResults,
                source = DocumentCardDateSource.DateAdded,
                dateContext = dateContext
            ),
            documentSearchStatus = documentSearchStatus,
            createFolderName = FolderHubCreateFromQueryPolicy.candidate(rawQuery, folders),
            // Found documents only, once each, on the default dispatcher (flowOn below).
            documentMatches = revision?.let { current ->
                DocumentSearchMatches.of(
                    documentResults,
                    DocumentSearchMatchTag(DocumentsResultIdentity.DokumentySearch, current)
                )
            }
        )
    }

    private fun normalizeQuery(query: String): String =
        DocumentSearchMatcher.normalize(query)

    private fun folderSearchComparator(normalizedQuery: String): Comparator<FolderItem> {
        val collator = Collator.getInstance(Locale.getDefault()).apply {
            strength = Collator.PRIMARY
            decomposition = Collator.CANONICAL_DECOMPOSITION
        }
        return Comparator { left, right ->
            compareValues(folderMatchRank(left.name, normalizedQuery), folderMatchRank(right.name, normalizedQuery))
                .thenIfEqual { collator.compare(left.name, right.name) }
                .thenIfEqual { compareValues(left.id, right.id) }
        }
    }

    private fun folderMatchRank(name: String, normalizedQuery: String): Int {
        val normalizedName = normalizeQuery(name)
        return when {
            normalizedName == normalizedQuery -> 0
            normalizedName.startsWith(normalizedQuery) -> 1
            else -> 2
        }
    }

    private companion object {
        const val QueryKey = "folder_hub_search_query"
        const val DocumentSearchMinimumLength = 2
        const val DocumentSearchDebounceMillis = 200L
    }
}

private inline fun Int.thenIfEqual(next: () -> Int): Int =
    if (this == 0) next() else this

data class FolderHubSearchUiState(
    val rawQuery: String = "",
    val normalizedQuery: String = "",
    val folderResults: List<FolderItem> = emptyList(),
    val documentResults: List<DocumentUiModel> = emptyList(),
    val documentResultItems: List<DocumentListItem> = emptyList(),
    val documentSearchStatus: DocumentSearchStatus = DocumentSearchStatus.BelowMinimumQueryLength,
    val createFolderName: String? = null,
    /** Where the query matches [documentResults], tagged with its Search; read through [matchesFor]. */
    val documentMatches: DocumentSearchMatches? = null
) {
    /** The matches Dokumenty may draw under the [current] Search: none for another session or revision. */
    fun matchesFor(current: DocumentSearchRevision): Map<Long, DocumentSearchMatch> =
        documentMatches?.forSearch(DocumentsResultIdentity.DokumentySearch, current).orEmpty()

    /** Redacted: the query, folder names, titles and recognised text are user content. */
    override fun toString(): String =
        "FolderHubSearchUiState(folders=${folderResults.size}, documents=${documentResults.size}, " +
            "status=$documentSearchStatus, matches=${documentMatches != null})"
}

enum class DocumentSearchStatus {
    BelowMinimumQueryLength,
    Searching,
    Completed
}

private data class FolderHubSearchInputs(
    val folders: List<FolderItem>,
    val documents: List<DocumentItem>,
    val dateContext: DocumentListDateContext
)
