package com.rafaelpaula.beamdocs.documents.ui.list.folders.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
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
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.components.BeamBottomSheet
import com.rafaelpaula.beamdocs.core.ui.components.BeamDialogAction
import com.rafaelpaula.beamdocs.core.ui.components.BeamDialogFieldInput
import com.rafaelpaula.beamdocs.core.ui.components.BeamDialogFieldStatus
import com.rafaelpaula.beamdocs.core.ui.components.BeamDialogTextField
import com.rafaelpaula.beamdocs.core.ui.components.BeamNeutralCancelButton
import com.rafaelpaula.beamdocs.core.ui.components.BeamNeutralConfirmButton
import com.rafaelpaula.beamdocs.core.ui.theme.BeamSheetTokens
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.documents.ui.list.folders.FolderNameValidationIssue
import com.rafaelpaula.beamdocs.documents.ui.list.folders.canSubmitFolderName
import com.rafaelpaula.beamdocs.documents.ui.list.folders.errorTextRes
import com.rafaelpaula.beamdocs.documents.ui.list.folders.folderNameValidationIssue
import com.rafaelpaula.beamdocs.folders.domain.model.MAX_FOLDER_NAME_LENGTH

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun CreateFolderBottomSheet(
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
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
    BeamBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                // The buttons are the last row: large text over an open keyboard must not push them out of reach.
                .verticalScroll(rememberScrollState())
                .padding(horizontal = BeamSheetTokens.contentInset)
                .padding(top = BeamSheetTokens.titlePaddingTop)
                .padding(bottom = BeamUi.space32),
            verticalArrangement = Arrangement.spacedBy(BeamUi.space16)
        ) {
            Text(
                text = stringResource(R.string.new_folder_title),
                style = MaterialTheme.typography.headlineMedium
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
    BeamDialogTextField(
        value = folderName,
        onValueChange = onFolderNameChange,
        label = stringResource(R.string.folder_name_label),
        // The field is the only focus target inside, so this reports the field's own focus.
        modifier = Modifier.onFocusChanged { focusState ->
            if (focusState.hasFocus) onFocused() else onFocusLost()
        },
        status = BeamDialogFieldStatus(
            errorText = validationIssue?.let { issue -> stringResource(issue.errorTextRes()) },
            counter = "${folderName.length}/$MAX_FOLDER_NAME_LENGTH"
        ),
        input = BeamDialogFieldInput(placeholder = stringResource(R.string.folder_name_placeholder))
    )
}

/** Cancel and create as in a neutral dialog: end aligned, and one under the other when both do not fit. */
@Composable
private fun CreateFolderActions(
    confirmEnabled: Boolean,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(BeamUi.space8, Alignment.End),
        verticalArrangement = Arrangement.spacedBy(BeamUi.space8)
    ) {
        BeamNeutralCancelButton(onClick = onDismiss, modifier = Modifier.align(Alignment.CenterVertically))
        BeamNeutralConfirmButton(
            action = BeamDialogAction(
                label = stringResource(R.string.smart_create_folder),
                onClick = onConfirm,
                enabled = confirmEnabled
            ),
            modifier = Modifier.align(Alignment.CenterVertically)
        )
    }
}
