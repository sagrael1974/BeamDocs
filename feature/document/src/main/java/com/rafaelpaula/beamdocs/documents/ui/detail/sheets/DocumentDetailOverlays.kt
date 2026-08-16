package com.rafaelpaula.beamdocs.documents.ui.detail.sheets

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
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
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentReminderOption
import com.rafaelpaula.beamdocs.documents.domain.model.FolderItem
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentDetailAction
import com.rafaelpaula.beamdocs.documents.ui.detail.DocumentDetailOverlayState
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentDetailUiModel
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentDetailUiState
import com.rafaelpaula.beamdocs.documents.ui.detail.components.DetailDocumentInfoSheet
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
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun DocumentDetailOverlays(
    successState: DocumentDetailUiState.Success?,
    folders: List<FolderItem>,
    overlays: DocumentDetailOverlayState,
    onAction: (DocumentDetailAction) -> Unit
) {
    val context = LocalContext.current
    val doc = successState?.document
    val overflowSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    if (overlays.showOverflowSheet && successState != null) {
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
        }
    }

    if (overlays.showMoveFolderDialog && doc != null) {
        MoveToFolderDialog(
            folders = folders,
            selectedFolderId = doc.folderId,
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

    if (overlays.showDocumentTypeDialog && doc != null) {
        DocumentTypePickerDialog(
            selectedType = doc.currentDocumentType(),
            onTypeSelected = { type ->
                onAction(DocumentDetailAction.ChangeDocumentType(type))
                overlays.showDocumentTypeDialog = false
            },
            onDismiss = { overlays.showDocumentTypeDialog = false }
        )
    }

    if (overlays.showForgetCorrectionMemoryDialog && doc != null) {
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

    if (overlays.showDocumentInfoSheet && doc != null) {
        DetailDocumentInfoSheet(
            document = doc,
            onDismiss = { overlays.showDocumentInfoSheet = false }
        )
    }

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

    if (overlays.showReminderSheet && doc != null) {
        AddOrEditReminderSheet(
            document = doc,
            onDismiss = { overlays.showReminderSheet = false },
            onDelete = { reminder ->
                overlays.reminderToDelete = reminder
                overlays.showReminderSheet = false
            },
            onSave = { reminderId, dueDate, reminderOption, source ->
                onAction(
                    DocumentDetailAction.AddDocumentReminder(
                        existingReminderId = reminderId,
                        title = doc.displayName,
                        dueDate = dueDate,
                        reminderOption = reminderOption,
                        source = source,
                        notificationsEnabled = reminderOption == DocumentReminderOption.NONE ||
                            android.os.Build.VERSION.SDK_INT < 33 ||
                            androidx.core.content.ContextCompat.checkSelfPermission(
                                context,
                                android.Manifest.permission.POST_NOTIFICATIONS
                            ) == android.content.pm.PackageManager.PERMISSION_GRANTED
                    )
                )
                overlays.showReminderSheet = false
            }
        )
    }

    overlays.reminderToDelete?.let { reminder ->
        BeamDestructiveConfirmDialog(
            title = stringResource(R.string.reminder_delete_title),
            message = stringResource(
                R.string.reminder_delete_body,
                doc?.displayName ?: reminder.formattedDueDate
            ),
            confirmLabel = stringResource(R.string.reminder_delete),
            onConfirm = {
                onAction(DocumentDetailAction.DeleteDocumentReminder(reminder.reminderId))
                overlays.reminderToDelete = null
            },
            onDismiss = { overlays.reminderToDelete = null }
        )
    }

    if (overlays.showRenameDialog) {
        val currentName = doc
            ?.let { document ->
                document.displayName.ifBlank {
                    DisplayNameFormatter.fromPdfFileName(document.fileName)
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

    if (overlays.showSmartEditSheet && doc != null) {
        val proposedFolderName = doc.preferredFolderName
            ?: folderSuggestionName(
                FolderSuggestionPolicy.computeFolderSuggestion(
                    categoryKey = doc.category,
                    confidence = FolderSuggestionConfidence.fromAnalysisConfidence(doc.analysisConfidence)
                )
            )
        SmartSuggestionEditSheet(
            document = doc,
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
