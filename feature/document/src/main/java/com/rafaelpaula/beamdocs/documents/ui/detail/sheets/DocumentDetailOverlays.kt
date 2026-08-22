package com.rafaelpaula.beamdocs.documents.ui.detail.sheets

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.rafaelpaula.beamdocs.core.file.DisplayNameFormatter
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.components.BeamBottomSheetDragHandle
import com.rafaelpaula.beamdocs.core.ui.components.BeamDestructiveConfirmDialog
import com.rafaelpaula.beamdocs.core.ui.theme.BeamColors
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.documents.domain.classifier.FolderSuggestionConfidence
import com.rafaelpaula.beamdocs.documents.domain.classifier.FolderSuggestionPolicy
import com.rafaelpaula.beamdocs.documents.domain.intelligence.DocumentType
import com.rafaelpaula.beamdocs.documents.domain.model.FolderItem
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentDetailAction
import com.rafaelpaula.beamdocs.documents.ui.contract.ReminderNotificationHost
import com.rafaelpaula.beamdocs.documents.ui.contract.onSaveRequested
import com.rafaelpaula.beamdocs.documents.ui.detail.DocumentDetailOverlayState
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentDetailUiModel
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentDetailUiState
import com.rafaelpaula.beamdocs.documents.ui.detail.components.DetailDocumentInfoSheet
import com.rafaelpaula.beamdocs.documents.ui.detail.components.DetailOverflowActions
import com.rafaelpaula.beamdocs.documents.ui.detail.components.DetailOverflowSheetContent
import com.rafaelpaula.beamdocs.documents.ui.detail.components.DetailRenameDialog
import com.rafaelpaula.beamdocs.documents.ui.detail.components.DocumentTypePickerDialog
import com.rafaelpaula.beamdocs.documents.ui.detail.components.SmartSuggestionEditSheet
import com.rafaelpaula.beamdocs.documents.ui.list.components.MoveToFolderDialog
import com.rafaelpaula.beamdocs.documents.ui.contract.folderSuggestionName

/**
 * Every dialog and bottom sheet the detail screen puts over its own content.
 * They sit outside the Scaffold, each gated on a flag in [overlays], and each
 * closing itself before it dispatches. Nothing here draws unless a flag is set.
 */
@Composable
internal fun DocumentDetailOverlays(
    successState: DocumentDetailUiState.Success?,
    folders: List<FolderItem>,
    overlays: DocumentDetailOverlayState,
    reminderNotificationHost: ReminderNotificationHost,
    onAction: (DocumentDetailAction) -> Unit
) {
    val doc = successState?.document
    DetailOverflowSheet(successState = successState, overlays = overlays, onAction = onAction)
    DetailOrganizeOverlays(
        document = doc,
        folders = folders,
        overlays = overlays,
        onAction = onAction
    )
    DetailReminderAndDeleteOverlays(
        document = doc,
        overlays = overlays,
        reminderNotificationHost = reminderNotificationHost,
        onAction = onAction
    )
    DetailEditOverlays(
        document = doc,
        folders = folders,
        overlays = overlays,
        onAction = onAction
    )
}

/** The overflow sheet. Every entry closes the sheet before it acts. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DetailOverflowSheet(
    successState: DocumentDetailUiState.Success?,
    overlays: DocumentDetailOverlayState,
    onAction: (DocumentDetailAction) -> Unit
) {
    val overflowSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    if (!overlays.showOverflowSheet || successState == null) return
    val sheetDocument = successState.document
    ModalBottomSheet(
        onDismissRequest = { overlays.showOverflowSheet = false },
        sheetState = overflowSheetState,
        dragHandle = { BeamBottomSheetDragHandle() },
        shape = RoundedCornerShape(topStart = BeamUi.sheetTopRadius, topEnd = BeamUi.sheetTopRadius),
        containerColor = BeamColors.current.surfaceHigh,
        contentColor = BeamColors.current.text
    ) {
        DetailOverflowSheetContent(
            document = sheetDocument,
            actions = DetailOverflowActions(
                onMoveToFolder = {
                    overlays.showOverflowSheet = false
                    overlays.showMoveFolderDialog = true
                },
                onDocumentInfo = {
                    overlays.showOverflowSheet = false
                    overlays.showDocumentInfoSheet = true
                },
                onChangeDocumentType = {
                    overlays.showOverflowSheet = false
                    overlays.showDocumentTypeDialog = true
                },
                onForgetCorrectionMemory = {
                    overlays.showOverflowSheet = false
                    overlays.showForgetCorrectionMemoryDialog = true
                },
                onRename = {
                    overlays.showOverflowSheet = false
                    overlays.showRenameDialog = true
                },
                onOpenExternally = {
                    overlays.showOverflowSheet = false
                    onAction(DocumentDetailAction.OpenPdfClick)
                },
                onPrint = {
                    overlays.showOverflowSheet = false
                    onAction(DocumentDetailAction.PrintClick)
                },
                onToggleFavorite = {
                    overlays.showOverflowSheet = false
                    onAction(DocumentDetailAction.ToggleFavorite(!sheetDocument.isFavorite))
                },
                onDelete = {
                    overlays.showOverflowSheet = false
                    overlays.showDeleteDialog = true
                }
            )
        )
    }
}

/**
 * Where the document belongs: folder, type, the issuer correction memory that
 * feeds those, and the read-only info sheet.
 */
@Composable
private fun DetailOrganizeOverlays(
    document: DocumentDetailUiModel?,
    folders: List<FolderItem>,
    overlays: DocumentDetailOverlayState,
    onAction: (DocumentDetailAction) -> Unit
) {
    if (document == null) return
    if (overlays.showMoveFolderDialog) {
        MoveToFolderDialog(
            folders = folders,
            selectedFolderId = document.folderId,
            showSelectedFolderCheck = true,
            onMove = { folderId ->
                onAction(DocumentDetailAction.MoveToFolder(folderId))
                overlays.showMoveFolderDialog = false
            },
            onCreateAndMove = { name ->
                onAction(DocumentDetailAction.CreateAndMoveToFolder(name))
                overlays.showMoveFolderDialog = false
            },
            onDismiss = { overlays.showMoveFolderDialog = false }
        )
    }

    if (overlays.showDocumentTypeDialog) {
        DocumentTypePickerDialog(
            selectedType = document.currentDocumentType(),
            onTypeSelected = { type ->
                onAction(DocumentDetailAction.ChangeDocumentType(type))
                overlays.showDocumentTypeDialog = false
            },
            onDismiss = { overlays.showDocumentTypeDialog = false }
        )
    }

    if (overlays.showForgetCorrectionMemoryDialog) {
        BeamDestructiveConfirmDialog(
            title = stringResource(R.string.correction_memory_forget_issuer_title),
            message = stringResource(R.string.correction_memory_forget_issuer_body),
            confirmLabel = stringResource(R.string.correction_memory_forget_issuer_confirm),
            onConfirm = {
                onAction(DocumentDetailAction.ForgetCorrectionMemoryForIssuer)
                overlays.showForgetCorrectionMemoryDialog = false
            },
            onDismiss = { overlays.showForgetCorrectionMemoryDialog = false }
        )
    }

    if (overlays.showDocumentInfoSheet) {
        DetailDocumentInfoSheet(
            document = document,
            onDismiss = { overlays.showDocumentInfoSheet = false }
        )
    }
}

/**
 * Deleting the document, and the reminder sheet with its own delete confirm.
 * The delete dialog is the one overlay that does not need a loaded document —
 * a deletion already in flight must still be confirmable.
 */
@Composable
private fun DetailReminderAndDeleteOverlays(
    document: DocumentDetailUiModel?,
    overlays: DocumentDetailOverlayState,
    reminderNotificationHost: ReminderNotificationHost,
    onAction: (DocumentDetailAction) -> Unit
) {
    if (overlays.showDeleteDialog) {
        BeamDestructiveConfirmDialog(
            title = stringResource(R.string.delete_confirm_title),
            message = stringResource(R.string.delete_confirm_message),
            confirmLabel = stringResource(R.string.delete),
            onConfirm = {
                onAction(DocumentDetailAction.DeleteClick)
                overlays.showDeleteDialog = false
            },
            onDismiss = { overlays.showDeleteDialog = false }
        )
    }

    if (overlays.showReminderSheet && document != null) {
        DetailReminderSheet(
            document = document,
            overlays = overlays,
            reminderNotificationHost = reminderNotificationHost,
            onAction = onAction
        )
    }

    overlays.reminderToDelete?.let { reminder ->
        BeamDestructiveConfirmDialog(
            title = stringResource(R.string.reminder_delete_title),
            message = stringResource(
                R.string.reminder_delete_body,
                document?.displayName ?: reminder.formattedDueDate
            ),
            confirmLabel = stringResource(R.string.reminder_delete),
            onConfirm = {
                onAction(DocumentDetailAction.DeleteDocumentReminder(reminder.reminderId))
                overlays.reminderToDelete = null
            },
            onDismiss = { overlays.reminderToDelete = null }
        )
    }
}

/**
 * The reminder sheet. Availability is resolved by the shell at save time, not when the option
 * is picked: the runtime prompt belongs on the deliberate action, and asking earlier would spend
 * the one prompt Android grants on a sheet the user may still cancel.
 */
@Composable
private fun DetailReminderSheet(
    document: DocumentDetailUiModel,
    overlays: DocumentDetailOverlayState,
    reminderNotificationHost: ReminderNotificationHost,
    onAction: (DocumentDetailAction) -> Unit
) {
    AddOrEditReminderSheet(
        document = document,
        onDismiss = { overlays.showReminderSheet = false },
        onDelete = { reminder ->
            overlays.reminderToDelete = reminder
            overlays.showReminderSheet = false
        },
        onSave = { draft ->
            reminderNotificationHost.onSaveRequested(draft.reminderOption) { notification ->
                onAction(
                    DocumentDetailAction.AddDocumentReminder(
                        existingReminderId = draft.existingReminderId,
                        title = document.displayName,
                        dueDate = draft.dueDate,
                        reminderTime = draft.reminderTime,
                        reminderOption = draft.reminderOption,
                        source = draft.source,
                        notification = notification
                    )
                )
                overlays.showReminderSheet = false
            }
        }
    )
}

/** Renaming, and the smart suggestion the user edits before applying or ignoring. */
@Composable
private fun DetailEditOverlays(
    document: DocumentDetailUiModel?,
    folders: List<FolderItem>,
    overlays: DocumentDetailOverlayState,
    onAction: (DocumentDetailAction) -> Unit
) {
    if (overlays.showRenameDialog) {
        val currentName = document
            ?.let { doc ->
                doc.displayName.ifBlank {
                    DisplayNameFormatter.fromPdfFileName(doc.fileName)
                }
            }
            .orEmpty()
        DetailRenameDialog(
            currentName = currentName,
            onConfirm = { newName ->
                onAction(DocumentDetailAction.RenameConfirm(newName))
                overlays.showRenameDialog = false
            },
            onDismiss = { overlays.showRenameDialog = false }
        )
    }

    if (overlays.showSmartEditSheet && document != null) {
        // The visible proposal is passed back on apply and on ignore: the
        // fingerprint that gets accepted or ignored has to be the one the user
        // actually saw, not one recomputed later from changed inputs.
        val proposedFolderName = document.preferredFolderName
            ?: folderSuggestionName(
                FolderSuggestionPolicy.computeFolderSuggestion(
                    categoryKey = document.category,
                    confidence = FolderSuggestionConfidence.fromAnalysisConfidence(
                        document.analysisConfidence
                    )
                )
            )
        SmartSuggestionEditSheet(
            document = document,
            folders = folders,
            proposedFolderName = proposedFolderName,
            onApply = { name, category, folderName ->
                onAction(
                    DocumentDetailAction.ApplySmartEditedSuggestion(
                        name = name,
                        category = category,
                        folderName = folderName,
                        visibleProposedFolderName = proposedFolderName
                    )
                )
                overlays.showSmartEditSheet = false
            },
            onIgnore = {
                onAction(DocumentDetailAction.IgnoreSmartSuggestion(proposedFolderName))
                overlays.showSmartEditSheet = false
            },
            onDismiss = { overlays.showSmartEditSheet = false }
        )
    }
}

private fun DocumentDetailUiModel.currentDocumentType(): DocumentType? =
    analysisType
        ?.let { typeName -> DocumentType.entries.firstOrNull { it.name == typeName } }
        ?: category?.let { categoryKey ->
            DocumentType.entries.firstOrNull { it.categoryKey == categoryKey }
        }
