package com.rafaelpaula.beamdocs.documents.ui.list

import androidx.annotation.StringRes
import com.rafaelpaula.beamdocs.core.analytics.AnalyticsTracker
import com.rafaelpaula.beamdocs.core.errors.ErrorTracker
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.documents.domain.model.FolderItem
import com.rafaelpaula.beamdocs.documents.domain.usecase.FolderCommandRejection
import com.rafaelpaula.beamdocs.documents.domain.usecase.FolderCommandResult
import com.rafaelpaula.beamdocs.documents.domain.usecase.FolderCommands
import com.rafaelpaula.beamdocs.documents.domain.usecase.FolderCountResult
import com.rafaelpaula.beamdocs.documents.domain.usecase.FolderMoveRequest
import com.rafaelpaula.beamdocs.documents.domain.usecase.FolderMoveResult
import com.rafaelpaula.beamdocs.documents.ui.list.folders.FolderHubCreateFromQueryPolicy
import java.time.Clock
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject

/**
 * The folder actions of the documents list, mapped onto screen events.
 *
 * Every rule stays in [FolderCommands]; this only decides what the user is told and which
 * analytics an outcome carries. The learning asymmetry is not repeated here either: a move made
 * from the list records preference only, which is deliberately less than an explicit move from
 * the detail screen records.
 *
 * **Dispatcher.** [FolderCommands] owns its IO; these must be called from a coroutine.
 */
class DocumentsFolderActions @Inject constructor(
    private val folderCommands: FolderCommands,
    private val analytics: AnalyticsTracker,
    private val errorTracker: ErrorTracker,
    private val clock: Clock
) {

    fun observeFolders(): Flow<List<FolderItem>> = folderCommands.observeFolders()

    suspend fun moveSelection(
        events: DocumentsListEventEmitter,
        ids: List<Long>,
        folderId: Long?,
        clearSelection: () -> Unit
    ) {
        if (ids.isEmpty()) return
        moveDocuments(
            events = events,
            ids = ids,
            folderId = folderId,
            clearSelection = clearSelection,
            analyticsSource = MoveAnalyticsSource.Bulk
        )
    }

    suspend fun createAndMoveSelection(
        events: DocumentsListEventEmitter,
        ids: List<Long>,
        name: String,
        clearSelection: () -> Unit
    ) {
        if (ids.isEmpty()) return
        when (val result = folderCommands.createForMove(name)) {
            is FolderCommandResult.Created -> moveDocuments(
                events = events,
                ids = ids,
                folderId = result.folderId,
                clearSelection = clearSelection,
                analyticsSource = MoveAnalyticsSource.Bulk,
                knownFolderName = name
            )
            else -> events.emitFolderFailure(result, "create_move_failed", R.string.error_folder_create_failed)
        }
    }

    suspend fun moveDocument(
        events: DocumentsListEventEmitter,
        documentId: Long,
        folderId: Long?
    ) {
        moveDocuments(
            events = events,
            ids = listOf(documentId),
            folderId = folderId,
            clearSelection = null,
            analyticsSource = MoveAnalyticsSource.Single
        )
    }

    suspend fun createAndMoveDocument(
        events: DocumentsListEventEmitter,
        documentId: Long,
        name: String
    ) {
        when (val result = folderCommands.createForMove(name)) {
            is FolderCommandResult.Created -> moveDocuments(
                events = events,
                ids = listOf(documentId),
                folderId = result.folderId,
                clearSelection = null,
                analyticsSource = MoveAnalyticsSource.Single,
                knownFolderName = name
            )
            else -> events.emitFolderFailure(result, "create_single_move_failed", R.string.error_folder_create_failed)
        }
    }

    private suspend fun moveDocuments(
        events: DocumentsListEventEmitter,
        ids: List<Long>,
        folderId: Long?,
        clearSelection: (() -> Unit)?,
        analyticsSource: MoveAnalyticsSource,
        knownFolderName: String? = null
    ) {
        val result = folderCommands.move(
            FolderMoveRequest(
                documentIds = ids,
                targetFolderId = folderId,
                knownFolderName = knownFolderName
            )
        )

        when (result) {
            is FolderMoveResult.NothingToMove -> Unit
            is FolderMoveResult.AlreadyInTarget -> {
                trackMoveCompleted(analyticsSource, result.documentCount, MOVE_TARGET_SAME_NOOP)
                clearSelection?.invoke()
            }
            is FolderMoveResult.Moved -> {
                trackMoveCompleted(analyticsSource, result.documentCount, moveTargetType(folderId))
                events.send(
                    DocumentsEvent.DocumentsMoved(result.documentCount, result.folderName, folderId)
                )
                clearSelection?.invoke()
            }
            is FolderMoveResult.Failed -> {
                errorTracker.logNonFatal(result.cause, "move_documents_failed")
                events.send(DocumentsEvent.Error(R.string.error_move_failed))
            }
        }
    }

    suspend fun requestDelete(events: DocumentsListEventEmitter, folder: FolderItem) {
        when (val result = folderCommands.documentCountIn(folder.id)) {
            is FolderCountResult.Counted ->
                events.send(DocumentsEvent.ShowFolderOptions(folder, result.documentCount))
            is FolderCountResult.Failed -> {
                errorTracker.logNonFatal(result.cause, "request_delete_folder_failed")
                events.send(DocumentsEvent.Error(R.string.error_load_failed))
            }
        }
    }

    /**
     * [onDeleted] runs before the deletion is announced: a filter pointing at the deleted folder
     * has to be left before the list is told the folder is gone.
     */
    suspend fun confirmDelete(
        events: DocumentsListEventEmitter,
        folderId: Long,
        onDeleted: () -> Unit
    ) {
        when (val result = folderCommands.deleteKeepingDocuments(folderId)) {
            is FolderCommandResult.Deleted -> {
                onDeleted()
                events.send(DocumentsEvent.FolderDeleted(result.documentCount))
            }
            else -> events.emitFolderFailure(result, "confirm_delete_folder_failed", R.string.error_delete_failed)
        }
    }

    suspend fun rename(events: DocumentsListEventEmitter, folderId: Long, newName: String) {
        when (val result = folderCommands.rename(folderId, newName)) {
            is FolderCommandResult.Renamed -> events.send(DocumentsEvent.FolderRenamed)
            else -> events.emitFolderFailure(result, "rename_folder_failed", R.string.error_folder_rename_failed)
        }
    }

    suspend fun setPinned(
        events: DocumentsListEventEmitter,
        folderId: Long,
        pinned: Boolean,
        currentPinnedCount: Int
    ) {
        val result = folderCommands.setPinned(
            folderId = folderId,
            pinned = pinned,
            currentPinnedCount = currentPinnedCount
        )
        when (result) {
            is FolderCommandResult.PinChanged ->
                events.send(DocumentsEvent.FolderPinnedChanged(result.pinned))
            else -> events.emitFolderFailure(result, "set_folder_pinned_failed", R.string.error_save_changes_failed)
        }
    }

    suspend fun create(events: DocumentsListEventEmitter, name: String) {
        when (val result = folderCommands.create(name)) {
            is FolderCommandResult.Created -> {
                val folder = result.folder ?: return
                events.send(DocumentsEvent.FolderCreated(folder))
            }
            else -> events.emitFolderFailure(result, "create_folder_failed", R.string.error_folder_create_failed)
        }
    }

    suspend fun createFromSearch(
        events: DocumentsListEventEmitter,
        query: String,
        existingFolders: List<FolderItem>
    ) {
        val folderName = FolderHubCreateFromQueryPolicy.candidate(query, existingFolders)
        if (folderName == null) {
            events.send(DocumentsEvent.Error(R.string.error_folder_create_from_search_invalid))
            return
        }
        when (val result = folderCommands.create(folderName)) {
            is FolderCommandResult.Created -> {
                val folder = result.folder ?: FolderItem(
                    id = result.folderId,
                    name = folderName,
                    createdAt = clock.millis()
                )
                events.send(DocumentsEvent.FolderCreatedFromSearch(folder))
            }
            else -> events.emitFolderFailure(result, "create_folder_from_search_failed", R.string.error_folder_create_failed)
        }
    }

    /** Maps a rejected or failed folder command to the message the list already showed for it. */
    private suspend fun DocumentsListEventEmitter.emitFolderFailure(
        result: FolderCommandResult,
        errorCode: String,
        @StringRes genericMessageRes: Int
    ) {
        val messageRes = when (result) {
            is FolderCommandResult.Rejected -> when (result.reason) {
                FolderCommandRejection.NAME_ALREADY_EXISTS -> R.string.error_folder_already_exists
                FolderCommandRejection.NAME_TOO_LONG -> R.string.error_folder_name_too_long
                FolderCommandRejection.PIN_LIMIT_REACHED -> R.string.folder_pin_limit_reached
            }
            is FolderCommandResult.Failed -> {
                errorTracker.logNonFatal(result.cause, errorCode)
                genericMessageRes
            }
            else -> return
        }
        send(DocumentsEvent.Error(messageRes))
    }

    private fun trackMoveCompleted(source: MoveAnalyticsSource, count: Int, targetType: String) {
        when (source) {
            MoveAnalyticsSource.Bulk -> analytics.trackBulkMoveCompleted(count, targetType)
            MoveAnalyticsSource.Single -> analytics.trackSingleMoveCompleted(targetType)
        }
    }

    private fun moveTargetType(folderId: Long?): String {
        return if (folderId == null) MOVE_TARGET_UNFILED else MOVE_TARGET_FOLDER
    }
}

private const val MOVE_TARGET_FOLDER = "folder"
private const val MOVE_TARGET_UNFILED = "unfiled"
private const val MOVE_TARGET_SAME_NOOP = "same_target_noop"

private enum class MoveAnalyticsSource {
    Bulk,
    Single
}
