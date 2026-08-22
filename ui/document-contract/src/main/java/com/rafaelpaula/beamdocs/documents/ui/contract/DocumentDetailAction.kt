package com.rafaelpaula.beamdocs.documents.ui.contract

import com.rafaelpaula.beamdocs.documents.domain.intelligence.DocumentType

/**
 * How one field's Smart suggestion ended up when a PostScan review was saved.
 *
 * Deliberately distinguishes silent acceptance from a reviewed one (principle
 * 8): auto-applying a name the user never looked at is not the same signal as
 * confirming it. Computed per field, never stored (see postScanFieldOutcome).
 */
enum class SmartOutcome {
    /** No visible suggestion existed for this field. */
    NONE,

    /** Auto-applied, and the user took no decision on it. */
    AUTO_APPLIED_UNREVIEWED,

    /** A visible suggestion was shown, left unused, no decision taken. */
    IGNORED_IMPLICIT,

    /** Confirmed in the sheet without editing. */
    CONFIRMED,

    /** The user changed the value away from the suggestion. */
    CORRECTED,

    /** Explicitly rejected via "Vorschlag ablehnen". */
    REJECTED
}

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

    /** Direct apply of a high-confidence suggested name from a visible CTA. */
    data class ApplySmartName(val name: String) : DocumentDetailAction()

    /**
     * Direct apply of a high-confidence folder proposal. [category] is only
     * non-null when the user explicitly confirmed it (e.g. in the review
     * dialog); the plain CTA passes null and leaves the category untouched.
     */
    data class ApplySmartFolder(
        val folderName: String,
        val category: String? = null
    ) : DocumentDetailAction()

    /** User reviewed/edited the suggestion and confirmed this exact set. */
    data class ApplySmartEditedSuggestion(
        val name: String,
        val category: String?,
        val folderName: String?,
        val visibleProposedFolderName: String? = folderName
    ) : DocumentDetailAction()

    /**
     * Ignores the visible Smart suggestion as one product decision. Name and
     * folder fingerprints are persisted when they are part of that suggestion;
     * category remains internal metadata and is not a standalone visible choice.
     */
    data class IgnoreSmartSuggestion(
        val proposedFolderName: String? = null,
        val suggestedName: String? = null
    ) : DocumentDetailAction()

    /** Legacy alias kept for older call sites during the Smart suggestion migration. */
    data object IgnoreSmartName : DocumentDetailAction()
    data class SavePostScanReview(
        val name: String,
        val folderId: Long?,
        val requiresSignature: Boolean,
        val signNow: Boolean,
        /**
         * When [folderId] is null but the Smart flow proposed a folder name that
         * does not yet exist locally, this carries that proposed name so the
         * ViewModel can create the folder lazily (respecting the Free/Pro folder
         * limit) and record the category preference on save.
         *
         * Null when no Smart suggestion applies or when the user explicitly
         * cleared/changed the folder selection.
         */
        val proposedFolderName: String? = null,
        /**
         * What Smart actually showed for the name, so the ViewModel records the
         * decision against the value the user saw (F10). Null when nothing was
         * shown.
         */
        val visibleSuggestedName: String? = null,
        /**
         * The folder name Smart proposed, recorded as the fingerprint key for the
         * folder decision ([folderOutcome]) whether the user accepted or rejected
         * it. Kept separate from [proposedFolderName], which only drives lazy
         * folder creation, so rejecting never resurrects a folder. Null when there
         * was no folder suggestion.
         */
        val folderSuggestionName: String? = null,
        /**
         * Per-field outcomes (Slice 3). [SmartOutcome.NONE] means no visible
         * suggestion for that field, so nothing is recorded for it.
         */
        val nameOutcome: SmartOutcome = SmartOutcome.NONE,
        val folderOutcome: SmartOutcome = SmartOutcome.NONE
    ) : DocumentDetailAction()
    data object DiscardPostScanReview : DocumentDetailAction()
    data class MoveToFolder(val folderId: Long?) : DocumentDetailAction()
    data class CreateFolder(val name: String) : DocumentDetailAction()
    data class CreateAndMoveToFolder(val name: String) : DocumentDetailAction()
    data class AddDocumentReminder(
        val existingReminderId: String? = null,
        val title: String,
        val dueDate: String,
        /** Local `HH:mm`, or null for the default 09:00. */
        val reminderTime: String?,
        val reminderOption: com.rafaelpaula.beamdocs.documents.domain.model.DocumentReminderOption,
        val source: com.rafaelpaula.beamdocs.documents.domain.model.DocumentReminderSource,
        /**
         * How the shell answered about notification availability at save time, or null when no
         * reminder was requested at all. The confirmation names the switch that is actually off.
         */
        val notification: ReminderNotificationState?
    ) : DocumentDetailAction()
    data class DeleteDocumentReminder(val reminderId: String) : DocumentDetailAction()
}
