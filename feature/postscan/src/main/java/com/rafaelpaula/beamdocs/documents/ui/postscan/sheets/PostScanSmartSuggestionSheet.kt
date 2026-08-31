package com.rafaelpaula.beamdocs.documents.ui.postscan.sheets

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemColors
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.components.BeamBottomSheetDragHandle
import com.rafaelpaula.beamdocs.core.ui.icons.BeamIcons
import com.rafaelpaula.beamdocs.core.ui.theme.BeamColors
import com.rafaelpaula.beamdocs.core.ui.theme.BeamRadius
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.documents.domain.model.FolderItem
import com.rafaelpaula.beamdocs.documents.ui.postscan.components.PostScanSmartFolderOption
import com.rafaelpaula.beamdocs.documents.ui.postscan.components.PostScanSmartSheetActions
import com.rafaelpaula.beamdocs.documents.ui.postscan.components.PostScanSmartSheetInput
import com.rafaelpaula.beamdocs.documents.ui.postscan.components.PostScanSheetDecision

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun PostScanSmartSuggestionSheet(
    input: PostScanSmartSheetInput,
    folders: List<FolderItem>,
    actions: PostScanSmartSheetActions
) {
    val suggestedName = input.suggestedName
    val proposedFolderName = input.proposedFolderName
    val isAnalyzing = input.isAnalyzing
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val palette = BeamColors.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val initialFolderOption = remember(proposedFolderName, input.selectedFolderId) {
        when {
            input.selectedFolderId != null ->
                PostScanSmartFolderOption.Existing(input.selectedFolderId)
            else -> PostScanSmartFolderOption.NoFolder
        }
    }
    // Slice 4: the field is never empty when the document has a name. Falls back to
    // the current draft when there is no suggested name.
    val initialDraftName = remember(suggestedName, input.currentName) {
        suggestedName?.trim()?.takeIf { it.isNotBlank() } ?: input.currentName
    }
    var draftName by remember(initialDraftName) { mutableStateOf(initialDraftName) }
    var selectedFolderOption by remember(initialFolderOption) { mutableStateOf(initialFolderOption) }
    val canConfirm = !isAnalyzing && (
        draftName.isNotBlank() ||
            proposedFolderName?.isNotBlank() == true ||
            selectedFolderOption is PostScanSmartFolderOption.Existing ||
            selectedFolderOption == PostScanSmartFolderOption.NoFolder
        )
    val confirm = {
        val resolvedFolderId = when (val opt = selectedFolderOption) {
            is PostScanSmartFolderOption.Existing -> opt.folderId
            PostScanSmartFolderOption.NoFolder,
            PostScanSmartFolderOption.Proposed -> null
        }
        val nameEdited = draftName.trim() != initialDraftName.trim()
        val folderDecision = when {
            selectedFolderOption == initialFolderOption -> PostScanSheetDecision.None
            selectedFolderOption == PostScanSmartFolderOption.Proposed -> PostScanSheetDecision.Confirmed
            else -> PostScanSheetDecision.Corrected
        }
        actions.onConfirm(
            draftName.trim(),
            resolvedFolderId,
            if (nameEdited) PostScanSheetDecision.Corrected else PostScanSheetDecision.Confirmed,
            folderDecision,
            selectedFolderOption == PostScanSmartFolderOption.Proposed &&
                input.canCreateProposedFolder
        )
    }
    val listItemColors = ListItemDefaults.colors(
        containerColor = Color.Transparent,
        headlineColor = palette.text,
        supportingColor = palette.textSub,
        leadingIconColor = palette.textSub,
        trailingIconColor = palette.secondary
    )
    ModalBottomSheet(
        onDismissRequest = actions.onDismiss,
        sheetState = sheetState,
        dragHandle = { BeamBottomSheetDragHandle() },
        shape = RoundedCornerShape(topStart = BeamUi.sheetTopRadius, topEnd = BeamUi.sheetTopRadius),
        containerColor = palette.surfaceHigh,
        contentColor = palette.text
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = BeamUi.sheetHorizontalPadding)
                .padding(bottom = BeamUi.space24),
            verticalArrangement = Arrangement.spacedBy(BeamUi.space12)
        ) {
            SmartSheetHeader(isAnalyzing = isAnalyzing)

            SmartSheetNameField(
                draftName = draftName,
                onDraftNameChange = { draftName = it },
                enabled = !isAnalyzing,
                showNoSuggestionHint = !isAnalyzing && suggestedName.isNullOrBlank(),
                onKeyboardDone = { keyboardController?.hide() }
            )

            Text(
                text = stringResource(R.string.review_folder_label),
                style = MaterialTheme.typography.labelLarge,
                color = palette.text,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(top = BeamUi.space4)
            )

            SmartSheetFolderOptions(
                proposedFolderName = proposedFolderName,
                folders = folders,
                selectedOption = selectedFolderOption,
                onSelect = { selectedFolderOption = it },
                enabled = !isAnalyzing,
                colors = listItemColors
            )

            if (!isAnalyzing && suggestedName.isNullOrBlank() && proposedFolderName.isNullOrBlank()) {
                Text(
                    text = stringResource(R.string.smart_no_strong_suggestion),
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSub
                )
            }

            SmartSheetDecisionButtons(
                canConfirm = canConfirm,
                onConfirm = confirm,
                onReject = actions.onReject,
                onDismiss = actions.onDismiss
            )
        }
    }
}

@Composable
private fun SmartSheetHeader(isAnalyzing: Boolean) {
    val palette = BeamColors.current
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(BeamUi.space8)
    ) {
        Icon(
            imageVector = BeamIcons.Sparkle,
            contentDescription = null,
            tint = palette.secondary,
            modifier = Modifier.size(BeamUi.iconMd)
        )
        Text(
            text = stringResource(R.string.smart_edit_title),
            style = MaterialTheme.typography.titleMedium,
            color = palette.text,
            fontWeight = FontWeight.SemiBold,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
    Text(
        text = if (isAnalyzing) {
            stringResource(R.string.smart_analyzing_body)
        } else {
            stringResource(R.string.smart_postscan_sheet_body)
        },
        style = MaterialTheme.typography.bodyMedium,
        color = palette.textSub
    )
}

@Composable
private fun SmartSheetNameField(
    draftName: String,
    onDraftNameChange: (String) -> Unit,
    enabled: Boolean,
    showNoSuggestionHint: Boolean,
    onKeyboardDone: () -> Unit
) {
    OutlinedTextField(
        value = draftName,
        onValueChange = onDraftNameChange,
        modifier = Modifier.fillMaxWidth(),
        label = { Text(stringResource(R.string.review_document_name_label)) },
        singleLine = false,
        maxLines = 2,
        enabled = enabled,
        // Done only dismisses the keyboard - it must never trigger the apply
        // action. Keyboard submit with three differently-consequential actions is
        // an easy path to an accidental accept.
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
        keyboardActions = KeyboardActions(onDone = { onKeyboardDone() }),
        supportingText = if (showNoSuggestionHint) {
            {
                Text(
                    text = stringResource(R.string.smart_no_strong_suggestion),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        } else {
            null
        }
    )
}

@Composable
private fun SmartSheetFolderOptions(
    proposedFolderName: String?,
    folders: List<FolderItem>,
    selectedOption: PostScanSmartFolderOption,
    onSelect: (PostScanSmartFolderOption) -> Unit,
    enabled: Boolean,
    colors: ListItemColors
) {
    val palette = BeamColors.current
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = palette.surface,
        shape = RoundedCornerShape(BeamRadius.lg),
        border = BorderStroke(BeamUi.borderThin, palette.borderSoft)
    ) {
        LazyColumn(modifier = Modifier.heightIn(max = BeamUi.folderSheetListMaxHeight)) {
            if (!proposedFolderName.isNullOrBlank()) {
                item {
                    PostScanSmartFolderOptionRow(
                        label = proposedFolderName,
                        supportingText = stringResource(R.string.smart_proposed_folder),
                        icon = BeamIcons.Sparkle,
                        selected = selectedOption == PostScanSmartFolderOption.Proposed,
                        colors = colors,
                        enabled = enabled,
                        onClick = { onSelect(PostScanSmartFolderOption.Proposed) }
                    )
                }
            }
            item {
                PostScanSmartFolderOptionRow(
                    label = stringResource(R.string.no_folder),
                    supportingText = stringResource(R.string.smart_no_folder_option_body),
                    icon = BeamIcons.FolderSelected,
                    selected = selectedOption == PostScanSmartFolderOption.NoFolder,
                    colors = colors,
                    enabled = enabled,
                    onClick = { onSelect(PostScanSmartFolderOption.NoFolder) }
                )
            }
            items(folders, key = { it.id }) { folder ->
                PostScanSmartFolderOptionRow(
                    label = folder.name,
                    supportingText = null,
                    icon = BeamIcons.Folder,
                    selected = selectedOption == PostScanSmartFolderOption.Existing(folder.id),
                    colors = colors,
                    enabled = enabled,
                    onClick = { onSelect(PostScanSmartFolderOption.Existing(folder.id)) }
                )
            }
        }
    }
}

@Composable
private fun SmartSheetDecisionButtons(
    canConfirm: Boolean,
    onConfirm: () -> Unit,
    onReject: () -> Unit,
    onDismiss: () -> Unit
) {
    // Apply (primary) / reject the suggestion (secondary, highlighted) / cancel
    // (secondary, neutral). Reject carries a permanent effect - an ignored
    // fingerprint - so it is visually and verbally distinct from cancel, but not
    // destructive-red: nothing is deleted.
    Button(
        onClick = onConfirm,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = BeamUi.buttonHeight),
        enabled = canConfirm,
        shape = RoundedCornerShape(BeamUi.dialogButtonRadius)
    ) {
        Text(stringResource(R.string.smart_apply))
    }
    OutlinedButton(
        onClick = onReject,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = BeamUi.minTouchTarget),
        shape = RoundedCornerShape(BeamUi.dialogButtonRadius)
    ) {
        Text(
            text = stringResource(R.string.smart_reject_suggestion),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
    TextButton(
        onClick = onDismiss,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = BeamUi.minTouchTarget)
    ) {
        Text(stringResource(R.string.cancel))
    }
}

@Composable
private fun PostScanSmartFolderOptionRow(
    label: String,
    supportingText: String?,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    selected: Boolean,
    colors: ListItemColors,
    enabled: Boolean,
    onClick: () -> Unit
) {
    val palette = BeamColors.current
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .semantics { this.selected = selected },
        onClick = onClick,
        enabled = enabled,
        color = if (selected) palette.secondaryCont else Color.Transparent
    ) {
        ListItem(
            headlineContent = {
                Text(
                    text = label,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
                )
            },
            supportingContent = supportingText?.let {
                {
                    Text(
                        text = it,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            },
            leadingContent = {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (selected) palette.secondary else palette.textSub
                )
            },
            trailingContent = {
                RadioButton(
                    selected = selected,
                    onClick = onClick,
                    enabled = enabled
                )
            },
            colors = colors
        )
    }
}
