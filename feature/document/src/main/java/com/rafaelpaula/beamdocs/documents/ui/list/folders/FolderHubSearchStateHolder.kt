package com.rafaelpaula.beamdocs.documents.ui.list.folders

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.StateFlow
import javax.inject.Inject

@HiltViewModel
class FolderHubSearchStateHolder @Inject constructor(
    private val savedStateHandle: SavedStateHandle
) : ViewModel() {

    val query: StateFlow<String> = savedStateHandle.getStateFlow(QueryKey, "")

    fun setQuery(query: String) {
        savedStateHandle[QueryKey] = query
    }

    private companion object {
        const val QueryKey = "folder_hub_search_query"
    }
}
