package com.rafaelpaula.beamdocs.documents.ui.detail

import com.rafaelpaula.beamdocs.documents.domain.model.FolderException
import com.rafaelpaula.beamdocs.documents.domain.model.FolderItem
import com.rafaelpaula.beamdocs.documents.domain.repository.FoldersRepository
import com.rafaelpaula.beamdocs.documents.domain.usecase.FolderLearningInput
import com.rafaelpaula.beamdocs.documents.domain.usecase.RecordFolderLearningUseCase
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentDetailUiModel
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject

/**
 * Folder actions of a single opened document: move, create, and create-then-move.
 *
 * **Smart Organization.** Every move here goes through [RecordFolderLearningUseCase], which records
 * the folder preference *and* correction memory, and can demote a corrected rule. That is
 * deliberately more than the document list does through
 * [com.rafaelpaula.beamdocs.documents.domain.usecase.FolderCommands], which records preference only:
 * a bulk move of many documents must not weigh as many corrections. The two paths stay distinct.
 *
 * An explicit move from the detail screen never demotes before the move
 * (`demoteBeforeMove = false`) — only an accepted smart suggestion does, and that lives in
 * [DocumentSmartOrganizationCommands].
 *
 * **Dispatcher.** The repository owns its IO dispatcher; these commands add none and must be called
 * from a coroutine.
 */
class DocumentDetailFolderCommands @Inject constructor(
    private val foldersRepository: FoldersRepository,
    private val recordFolderLearning: RecordFolderLearningUseCase
) {

    fun observeFolders(): Flow<List<FolderItem>> = foldersRepository.getFolders()

    /**
     * Moves the document into [FolderLearningInput.selectedFolderId], or out of any folder when it
     * is null. A name conflict cannot arise here, so this never reports a rejection.
     */
    suspend fun move(input: FolderLearningInput): DetailFolderCommandResult = try {
        applyMove(input)
        DetailFolderCommandResult.Moved
    } catch (e: Exception) {
        currentCoroutineContext().ensureActive()
        DetailFolderCommandResult.Failed(e)
    }

    /** Creates a folder without moving anything into it. */
    suspend fun create(name: String): DetailFolderCommandResult = runFolderCommand {
        DetailFolderCommandResult.Created(foldersRepository.createFolder(name))
    }

    /**
     * Creates a folder and moves the document into it. [input] is completed with the new folder id,
     * so its [FolderLearningInput.selectedFolderId] is ignored.
     */
    suspend fun createAndMove(
        name: String,
        input: FolderLearningInput
    ): DetailFolderCommandResult = runFolderCommand {
        val folderId = foldersRepository.createFolder(name)
        applyMove(input.copy(selectedFolderId = folderId))
        DetailFolderCommandResult.Moved
    }

    private suspend fun applyMove(input: FolderLearningInput) {
        // This is the generic overflow move, not a response to a visible Smart
        // proposal. Its rule id must never reach the learner as a demotion cue.
        recordFolderLearning.moveAndRecord(
            input.copy(preferredFolderMemoryRuleId = null),
            demoteBeforeMove = false
        )
    }

    private suspend fun runFolderCommand(
        block: suspend () -> DetailFolderCommandResult
    ): DetailFolderCommandResult = try {
        block()
    } catch (e: FolderException.FolderAlreadyExists) {
        DetailFolderCommandResult.NameAlreadyExists
    } catch (e: FolderException.FolderNameTooLong) {
        DetailFolderCommandResult.NameTooLong
    } catch (e: Exception) {
        currentCoroutineContext().ensureActive()
        DetailFolderCommandResult.Failed(e)
    }
}

sealed interface DetailFolderCommandResult {
    data object Moved : DetailFolderCommandResult
    data class Created(val folderId: Long) : DetailFolderCommandResult

    /** Conditions the user can act on. Reported, never logged as failures. */
    data object NameAlreadyExists : DetailFolderCommandResult
    data object NameTooLong : DetailFolderCommandResult

    /** Unexpected failure. The caller logs [cause] as non-fatal and shows a generic message. */
    data class Failed(val cause: Throwable) : DetailFolderCommandResult
}

/**
 * Learning input for an explicit folder choice on this document. [category] is passed separately
 * because an accepted smart suggestion can carry a category the document does not have yet.
 */
internal fun DocumentDetailUiModel.toFolderLearningInput(
    category: String?,
    selectedFolderId: Long?,
    visibleFolderMemoryRuleId: String? = null
) = FolderLearningInput(
    documentId = id,
    category = category,
    analysisType = analysisType,
    issuer = analysisIssuer,
    confidence = analysisConfidence,
    selectedFolderId = selectedFolderId,
    preferredFolderId = preferredFolderId,
    preferredFolderMemoryRuleId = visibleFolderMemoryRuleId
)
