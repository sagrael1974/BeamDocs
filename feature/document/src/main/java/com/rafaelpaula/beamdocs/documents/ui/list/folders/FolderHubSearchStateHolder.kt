package com.rafaelpaula.beamdocs.documents.ui.list.folders

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import com.rafaelpaula.beamdocs.core.common.CoroutineDispatchers
import com.rafaelpaula.beamdocs.core.platform.StringResourceProvider
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentItem
import com.rafaelpaula.beamdocs.documents.domain.model.FolderItem
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentsRepository
import com.rafaelpaula.beamdocs.documents.domain.repository.FoldersRepository
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentListDateContext
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentListDateContextSource
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentListGrouping
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentListItem
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentSearchMatcher
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentUiModel
import com.rafaelpaula.beamdocs.documents.ui.list.buildDocumentListItems
import com.rafaelpaula.beamdocs.documents.ui.list.toUiModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.StateFlow
import java.text.Collator
import java.util.Locale
import javax.inject.Inject

@HiltViewModel
class FolderHubSearchStateHolder @Inject constructor(
    private val savedStateHandle: SavedStateHandle,
    private val foldersRepository: FoldersRepository,
    private val documentsRepository: DocumentsRepository,
    private val stringResourceProvider: StringResourceProvider,
    private val dispatchers: CoroutineDispatchers,
    private val dateContextSource: DocumentListDateContextSource
) : ViewModel() {

    val query: StateFlow<String> = savedStateHandle.getStateFlow(QueryKey, "")

    @OptIn(ExperimentalCoroutinesApi::class)
    val searchUiState: StateFlow<FolderHubSearchUiState> = query
        .flatMapLatest { rawQuery ->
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
                                    documentSearchStatus = DocumentSearchStatus.Completed
                                )
                            )
                        }
                    }
                    .flowOn(dispatchers.default)
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = FolderHubSearchUiState()
        )

    fun setQuery(query: String) {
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
        documentSearchStatus: DocumentSearchStatus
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
            // Results keep the repository's newest-added-first order, so they group by day added.
            documentResultItems = buildDocumentListItems(
                documents = documentResults,
                grouping = DocumentListGrouping.DateAdded,
                dateContext = dateContext
            ),
            documentSearchStatus = documentSearchStatus,
            createFolderName = FolderHubCreateFromQueryPolicy.candidate(rawQuery, folders)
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
    val createFolderName: String? = null
)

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
