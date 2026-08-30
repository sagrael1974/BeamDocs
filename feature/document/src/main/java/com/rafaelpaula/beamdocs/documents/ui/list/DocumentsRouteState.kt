package com.rafaelpaula.beamdocs.documents.ui.list

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.rafaelpaula.beamdocs.documents.domain.model.FolderItem
import com.rafaelpaula.beamdocs.documents.ui.list.folders.FolderHubCreatedFolderEvent
import com.rafaelpaula.beamdocs.documents.ui.reminders.DocumentReminderUiModel

/**
 * Route-local state that outlives a single event: the pending folder and delete confirmations, plus
 * the two version counters the screen watches for one-shot requests.
 *
 * The dialogs belong to the route rather than to the screen because the ViewModel asks for them
 * through events, not through UI state.
 */
@Stable
internal class DocumentsRouteState {
    var folderToDelete by mutableStateOf<Pair<FolderItem, Int>?>(null)
    var folderToRename by mutableStateOf<FolderItem?>(null)
    var optionsFolder by mutableStateOf<Pair<FolderItem, Int>?>(null)
    var documentsToDelete by mutableStateOf<List<Long>?>(null)
    var reminderToDelete by mutableStateOf<DocumentReminderUiModel?>(null)

    var bulkMoveRequestVersion by mutableStateOf(0)
        private set
    var folderCreatedFromSearch by mutableStateOf<FolderHubCreatedFolderEvent?>(null)
        private set

    private var folderCreatedFromSearchVersion = 0

    fun requestBulkMove() {
        bulkMoveRequestVersion += 1
    }

    fun onFolderCreatedFromSearch(folder: FolderItem) {
        folderCreatedFromSearchVersion += 1
        folderCreatedFromSearch = FolderHubCreatedFolderEvent(
            folder = folder,
            version = folderCreatedFromSearchVersion
        )
    }
}

@Composable
internal fun rememberDocumentsRouteState(): DocumentsRouteState = remember { DocumentsRouteState() }
