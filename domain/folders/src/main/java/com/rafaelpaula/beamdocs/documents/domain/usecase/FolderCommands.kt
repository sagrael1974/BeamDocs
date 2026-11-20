package com.rafaelpaula.beamdocs.documents.domain.usecase

import com.rafaelpaula.beamdocs.documents.domain.model.FolderException
import com.rafaelpaula.beamdocs.documents.domain.model.FolderItem
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentCommands
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentQueries
import com.rafaelpaula.beamdocs.documents.domain.repository.FoldersRepository
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject

/** Maximum number of folders the user can pin. Owned here because the limit is a folder rule. */
const val MAX_PINNED_FOLDERS = 4

/**
 * Folder create, rename, pin, delete and move, as domain commands.
 *
 * Every command returns a result; none throws for a condition the UI is expected to handle.
 * Presentation concerns stay with the caller: string resources, analytics, selection state and
 * non-fatal logging are mapped from these results, not performed here.
 *
 * **Dispatcher.** The repositories own their IO dispatcher, so these commands add no dispatching of
 * their own and must be called from a coroutine, never from a composition.
 *
 * **Smart Organization.** [move] records the folder preference for each moved document, exactly as
 * the document list did before this type existed: preference only, no correction memory and no rule
 * demotion. Those belong to [RecordFolderLearningUseCase] and stay reserved for the Detail and
 * post-scan paths, which is a deliberate asymmetry, not an omission.
 */
class FolderCommands @Inject constructor(
    private val foldersRepository: FoldersRepository,
    private val documentCommands: DocumentCommands,
    private val documentQueries: DocumentQueries
) {

    fun observeFolders(): Flow<List<FolderItem>> = foldersRepository.getFolders()

    suspend fun documentCountIn(folderId: Long): FolderCountResult = try {
        FolderCountResult.Counted(documentQueries.getDocumentCountByFolder(folderId))
    } catch (e: Exception) {
        currentCoroutineContext().ensureActive()
        FolderCountResult.Failed(e)
    }

    /**
     * Creates a folder and reads the stored row back. [FolderCommandResult.Created.folder] is null
     * when the row cannot be read; the caller decides whether to synthesize one or stay silent.
     */
    suspend fun create(name: String): FolderCommandResult = create(name, loadCreated = true)

    /**
     * Creates a folder without reading it back, for callers that only need the id — a create that
     * exists solely to receive a move.
     */
    suspend fun createForMove(name: String): FolderCommandResult = create(name, loadCreated = false)

    suspend fun rename(folderId: Long, newName: String): FolderCommandResult = runFolderCommand {
        foldersRepository.renameFolder(folderId, newName)
        FolderCommandResult.Renamed
    }

    suspend fun setPinned(
        folderId: Long,
        pinned: Boolean,
        currentPinnedCount: Int
    ): FolderCommandResult {
        if (pinned && currentPinnedCount >= MAX_PINNED_FOLDERS) {
            return FolderCommandResult.Rejected(FolderCommandRejection.PIN_LIMIT_REACHED)
        }
        return runFolderCommand {
            foldersRepository.setFolderPinned(folderId, pinned)
            FolderCommandResult.PinChanged(pinned)
        }
    }

    /**
     * Deletes the folder and leaves its documents unfiled. The reported count is read before the
     * delete, so it describes what was in the folder.
     */
    suspend fun deleteKeepingDocuments(folderId: Long): FolderCommandResult = runFolderCommand {
        val documentCount = documentQueries.getDocumentCountByFolder(folderId)
        foldersRepository.deleteFolderKeepingDocuments(folderId)
        FolderCommandResult.Deleted(documentCount)
    }

    /**
     * Moves documents into [FolderMoveRequest.targetFolderId], or out of any folder when it is null.
     *
     * Documents that no longer exist are skipped. A move whose documents already sit in the target
     * performs no write and reports [FolderMoveResult.AlreadyInTarget].
     */
    suspend fun move(request: FolderMoveRequest): FolderMoveResult {
        if (request.documentIds.isEmpty()) return FolderMoveResult.NothingToMove

        return try {
            val documents = request.documentIds.mapNotNull { documentQueries.getDocument(it) }
            if (documents.isEmpty()) return FolderMoveResult.NothingToMove

            if (documents.all { it.folderId == request.targetFolderId }) {
                return FolderMoveResult.AlreadyInTarget(documents.size)
            }

            documentCommands.moveDocumentsToFolder(documents.map { it.id }, request.targetFolderId)
            documents.forEach { document ->
                foldersRepository.recordFolderPreference(document.category, request.targetFolderId)
            }
            val folderName = request.knownFolderName
                ?: foldersRepository.getFolderById(request.targetFolderId ?: UNFILED_LOOKUP_ID)?.name
            FolderMoveResult.Moved(documents.size, folderName)
        } catch (e: Exception) {
            currentCoroutineContext().ensureActive()
            FolderMoveResult.Failed(e)
        }
    }

    private suspend fun create(name: String, loadCreated: Boolean): FolderCommandResult =
        runFolderCommand {
            val folderId = foldersRepository.createFolder(name)
            val folder = if (loadCreated) foldersRepository.getFolderById(folderId) else null
            FolderCommandResult.Created(folderId, folder)
        }

    private suspend fun runFolderCommand(
        block: suspend () -> FolderCommandResult
    ): FolderCommandResult = try {
        block()
    } catch (e: FolderException.FolderAlreadyExists) {
        FolderCommandResult.Rejected(FolderCommandRejection.NAME_ALREADY_EXISTS)
    } catch (e: FolderException.FolderNameTooLong) {
        FolderCommandResult.Rejected(FolderCommandRejection.NAME_TOO_LONG)
    } catch (e: Exception) {
        currentCoroutineContext().ensureActive()
        FolderCommandResult.Failed(e)
    }

    private companion object {
        /** Sentinel kept from the list implementation: no folder has a negative id, so this misses. */
        const val UNFILED_LOOKUP_ID = -1L
    }
}

sealed interface FolderCommandResult {
    /** [folder] is null when the caller asked not to read it back, or when the read found nothing. */
    data class Created(val folderId: Long, val folder: FolderItem?) : FolderCommandResult
    data object Renamed : FolderCommandResult
    data class PinChanged(val pinned: Boolean) : FolderCommandResult
    data class Deleted(val documentCount: Int) : FolderCommandResult

    /** A condition the user can act on. */
    data class Rejected(val reason: FolderCommandRejection) : FolderCommandResult

    /** Unexpected failure. The caller logs [cause] as non-fatal and shows a generic message. */
    data class Failed(val cause: Throwable) : FolderCommandResult
}

enum class FolderCommandRejection {
    NAME_ALREADY_EXISTS,
    NAME_TOO_LONG,
    PIN_LIMIT_REACHED
}

sealed interface FolderCountResult {
    data class Counted(val documentCount: Int) : FolderCountResult
    data class Failed(val cause: Throwable) : FolderCountResult
}

data class FolderMoveRequest(
    val documentIds: List<Long>,
    val targetFolderId: Long?,
    /** Name of a folder created for this move, so the result needs no read-back. */
    val knownFolderName: String? = null
)

sealed interface FolderMoveResult {
    data class Moved(val documentCount: Int, val folderName: String?) : FolderMoveResult

    /** Every document already sat in the target. Nothing was written. */
    data class AlreadyInTarget(val documentCount: Int) : FolderMoveResult

    /** No ids, or none of them resolved to a document. Selection and state stay untouched. */
    data object NothingToMove : FolderMoveResult

    data class Failed(val cause: Throwable) : FolderMoveResult
}
