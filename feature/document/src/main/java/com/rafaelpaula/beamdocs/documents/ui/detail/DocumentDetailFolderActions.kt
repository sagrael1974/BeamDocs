package com.rafaelpaula.beamdocs.documents.ui.detail

import com.rafaelpaula.beamdocs.core.errors.ErrorTracker
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentDetailEvent
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentDetailUiModel
import javax.inject.Inject

/**
 * The folder actions of the detail screen, mapped onto screen events.
 *
 * The learning rule stays in [DocumentDetailFolderCommands]: an explicit move from the detail
 * screen records preference *and* correction memory, which is deliberately more than a list move
 * does. This only decides what the user is told.
 *
 * **Dispatcher.** The commands own their IO; these must be called from a coroutine.
 */
class DocumentDetailFolderActions @Inject constructor(
    private val folderCommands: DocumentDetailFolderCommands,
    private val errorTracker: ErrorTracker
) {

    suspend fun move(
        events: DocumentDetailEventEmitter,
        doc: DocumentDetailUiModel,
        folderId: Long?
    ) = folderCommands.move(doc.toFolderLearningInput(doc.category, folderId))
        .emitOutcome(events, "detail_move_to_folder_failed", R.string.error_move_failed)

    suspend fun create(events: DocumentDetailEventEmitter, name: String) =
        folderCommands.create(name)
            .emitOutcome(
                events = events,
                failureCode = "post_scan_create_folder_failed",
                failureMessage = R.string.error_folder_create_failed
            ) { folderId ->
                events.send(DocumentDetailEvent.FolderCreated(folderId))
            }

    suspend fun createAndMove(
        events: DocumentDetailEventEmitter,
        doc: DocumentDetailUiModel,
        name: String
    ) = folderCommands.createAndMove(name, doc.toFolderLearningInput(doc.category, null))
        .emitOutcome(events, "detail_create_and_move_folder_failed", R.string.error_move_failed)

    /**
     * Maps a folder command result onto the screen. A name conflict is the user's to fix and is
     * never logged; anything unexpected is logged under [failureCode].
     */
    private suspend fun DetailFolderCommandResult.emitOutcome(
        events: DocumentDetailEventEmitter,
        failureCode: String,
        failureMessage: Int,
        onCreated: (suspend (Long) -> Unit)? = null
    ) {
        when (this) {
            DetailFolderCommandResult.Moved -> Unit
            is DetailFolderCommandResult.Created -> onCreated?.invoke(folderId)
            DetailFolderCommandResult.NameAlreadyExists ->
                events.send(DocumentDetailEvent.ShowError(R.string.error_folder_already_exists))
            DetailFolderCommandResult.NameTooLong ->
                events.send(DocumentDetailEvent.ShowError(R.string.error_folder_name_too_long))
            is DetailFolderCommandResult.Failed -> {
                errorTracker.logNonFatal(cause, failureCode)
                events.send(DocumentDetailEvent.ShowError(failureMessage))
            }
        }
    }
}
