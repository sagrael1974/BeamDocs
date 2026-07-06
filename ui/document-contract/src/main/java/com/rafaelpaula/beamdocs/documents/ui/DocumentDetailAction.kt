package com.rafaelpaula.beamdocs.documents.ui.detail

import com.rafaelpaula.beamdocs.documents.domain.intelligence.DocumentType

/**
 * All user actions from DocumentDetailScreen funneled through a single sealed class.
 */
sealed class DocumentDetailAction {
    data object BackClick : DocumentDetailAction()
    data object OpenPdfClick : DocumentDetailAction()
    data object ShareClick : DocumentDetailAction()
    data object PrintClick : DocumentDetailAction()
    data object CreateA4Copy : DocumentDetailAction()
    data object SignClick : DocumentDetailAction()
    data class ToggleFavorite(val isFavorite: Boolean) : DocumentDetailAction()
    data class RenameConfirm(val newName: String) : DocumentDetailAction()
    data class ChangeDocumentType(val documentType: DocumentType) : DocumentDetailAction()
    data object ForgetCorrectionMemoryForIssuer : DocumentDetailAction()
    data object DeleteClick : DocumentDetailAction()
    data object DeleteOrphanClick : DocumentDetailAction()
    data object RetryOcr : DocumentDetailAction()
    data object StartPreSaveHeaderRecognition : DocumentDetailAction()
    data object CancelPreSaveHeaderRecognition : DocumentDetailAction()
    data class SeedPreSaveHeaderRecognition(
        val seed: PreSaveHeaderRecognitionSeed
    ) : DocumentDetailAction()
    data class ApplySuggestedName(val name: String) : DocumentDetailAction()
    data class ApplySmartSuggestion(
        val name: String,
        val category: String?,
        val folderName: String?
    ) : DocumentDetailAction()
    data class SavePostScanReview(
        val name: String,
        val folderId: Long?,
        val requiresSignature: Boolean,
        val signNow: Boolean,
        val recordTitleCorrection: Boolean = false,
        /**
         * When [folderId] is null but the Smart flow proposed a folder name that
         * does not yet exist locally, this carries that proposed name so the
         * ViewModel can create the folder lazily (respecting the Free/Pro folder
         * limit) and record the category preference on save.
         *
         * Null when no Smart suggestion applies or when the user explicitly
         * cleared/changed the folder selection.
         */
        val proposedFolderName: String? = null
    ) : DocumentDetailAction()
    data object DiscardPostScanReview : DocumentDetailAction()
    data class MoveToFolder(val folderId: Long?) : DocumentDetailAction()
    data class CreateFolder(val name: String) : DocumentDetailAction()
    data class AddDocumentReminder(
        val existingReminderId: String? = null,
        val title: String,
        val dueDate: String,
        val reminderOption: com.rafaelpaula.beamdocs.documents.domain.model.DocumentReminderOption,
        val source: com.rafaelpaula.beamdocs.documents.domain.model.DocumentReminderSource,
        val notificationsEnabled: Boolean
    ) : DocumentDetailAction()
    data class DeleteDocumentReminder(val reminderId: String) : DocumentDetailAction()
    data class ToggleSignature(val enabled: Boolean) : DocumentDetailAction()
    data object MarkRequiresSignature : DocumentDetailAction()
    data object RemoveRequiresSignature : DocumentDetailAction()
    data object IgnoreSmartSuggestion : DocumentDetailAction()
}
