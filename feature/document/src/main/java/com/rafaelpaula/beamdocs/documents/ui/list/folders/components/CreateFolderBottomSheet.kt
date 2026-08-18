package com.rafaelpaula.beamdocs.documents.ui.list.folders.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.components.BeamBottomSheetDragHandle
import com.rafaelpaula.beamdocs.core.ui.theme.BeamColors
import com.rafaelpaula.beamdocs.core.ui.theme.BeamRadius
import com.rafaelpaula.beamdocs.core.ui.theme.BeamType
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.documents.domain.model.MAX_FOLDER_NAME_LENGTH
import com.rafaelpaula.beamdocs.documents.ui.list.folders.FolderNameValidationIssue
import com.rafaelpaula.beamdocs.documents.ui.list.folders.canSubmitFolderName
import com.rafaelpaula.beamdocs.documents.ui.list.folders.errorTextRes
import com.rafaelpaula.beamdocs.documents.ui.list.folders.folderNameValidationIssue

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun CreateFolderBottomSheet(
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    val palette = BeamColors.current
    var folderName by remember { mutableStateOf("") }
    var folderNameWasFocused by remember { mutableStateOf(false) }
    var folderNameLostFocus by remember { mutableStateOf(false) }
    var createAttempted by remember { mutableStateOf(false) }
    val trimmedName = folderName.trim()
    val validationIssue = folderNameValidationIssue(
        folderName = folderName,
        revealEmptyError = createAttempted || folderNameLostFocus
    )
    val canCreateFolder = canSubmitFolderName(folderName)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        dragHandle = { BeamBottomSheetDragHandle() },
        shape = RoundedCornerShape(topStart = BeamUi.sheetTopRadius, topEnd = BeamUi.sheetTopRadius),
        containerColor = palette.surfaceHigh,
        contentColor = palette.text
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = BeamUi.space20)
                .padding(top = BeamUi.space4)
                .padding(bottom = BeamUi.space32),
            verticalArrangement = Arrangement.spacedBy(BeamUi.space16)
        ) {
            Text(
                text = stringResource(R.string.new_folder_title),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
            CreateFolderNameField(
                folderName = folderName,
                validationIssue = validationIssue,
                onFolderNameChange = { folderName = it },
                onFocused = { folderNameWasFocused = true },
                onFocusLost = {
                    if (folderNameWasFocused) {
                        folderNameLostFocus = true
                    }
                }
            )
            CreateFolderActions(
                confirmEnabled = validationIssue != FolderNameValidationIssue.TOO_LONG,
                onDismiss = onDismiss,
                onConfirm = {
                    createAttempted = true
                    if (canCreateFolder) {
                        onConfirm(trimmedName)
                    }
                }
            )
        }
    }
}

/**
 * Name input with its counter. The error text is driven by the caller's issue, so
 * an empty field stays silent until submit or blur reveals it.
 */
@Composable
private fun CreateFolderNameField(
    folderName: String,
    validationIssue: FolderNameValidationIssue?,
    onFolderNameChange: (String) -> Unit,
    onFocused: () -> Unit,
    onFocusLost: () -> Unit
) {
    val palette = BeamColors.current
    Column(verticalArrangement = Arrangement.spacedBy(BeamUi.space8)) {
        Text(
            text = stringResource(R.string.folder_name_label),
            style = BeamType.cardMeta,
            fontWeight = FontWeight.SemiBold,
            color = palette.textSub
        )
        OutlinedTextField(
            value = folderName,
            onValueChange = onFolderNameChange,
            placeholder = { Text(stringResource(R.string.folder_name_placeholder)) },
            singleLine = true,
            isError = validationIssue != null,
            supportingText = {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (validationIssue != null) {
                        Text(
                            text = stringResource(validationIssue.errorTextRes()),
                            modifier = Modifier.weight(1f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(Modifier.width(BeamUi.space8))
                    } else {
                        Spacer(Modifier.weight(1f))
                    }
                    Text(
                        text = "${folderName.length}/$MAX_FOLDER_NAME_LENGTH",
                        textAlign = TextAlign.End
                    )
                }
            },
            modifier = Modifier
                .fillMaxWidth()
                .onFocusChanged { focusState ->
                    if (focusState.isFocused) {
                        onFocused()
                    } else {
                        onFocusLost()
                    }
                }
        )
    }
}

/** Cancel and create, both full-height so the sheet keeps one action grid. */
@Composable
private fun CreateFolderActions(
    confirmEnabled: Boolean,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    val palette = BeamColors.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(BeamUi.space8),
        verticalAlignment = Alignment.CenterVertically
    ) {
        TextButton(
            onClick = onDismiss,
            modifier = Modifier
                .weight(1f)
                .heightIn(min = BeamUi.buttonHeight),
            shape = RoundedCornerShape(BeamRadius.pill)
        ) {
            Text(text = stringResource(R.string.cancel))
        }
        Button(
            onClick = onConfirm,
            enabled = confirmEnabled,
            modifier = Modifier
                .weight(1f)
                .heightIn(min = BeamUi.buttonHeight),
            shape = RoundedCornerShape(BeamRadius.pill),
            colors = ButtonDefaults.buttonColors(
                containerColor = palette.primary,
                contentColor = palette.onPrimary,
                disabledContainerColor = palette.surfaceMuted,
                disabledContentColor = palette.textMuted
            )
        ) {
            Text(text = stringResource(R.string.smart_create_folder))
        }
    }
}
