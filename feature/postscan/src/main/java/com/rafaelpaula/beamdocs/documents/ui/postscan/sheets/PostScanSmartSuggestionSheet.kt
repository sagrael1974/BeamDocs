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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun PostScanSmartSuggestionSheet(
    suggestedName: String?,
    proposedFolderName: String?,
    folders: List<FolderItem>,
    selectedFolderId: Long?,
    isAnalyzing: Boolean,
    currentName: String,
    onConfirm: (name: String, folderId: Long?, explicitNoFolder: Boolean, corrected: Boolean) -> Unit,
    onReject: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val palette = BeamColors.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val initialFolderOption = remember(proposedFolderName, selectedFolderId) {
        when {
            !proposedFolderName.isNullOrBlank() -> PostScanSmartFolderOption.Proposed
            selectedFolderId != null -> PostScanSmartFolderOption.Existing(selectedFolderId)
            else -> PostScanSmartFolderOption.NoFolder
        }
    }
    // Slice 4: the field is never empty when the document has a name. Falls back to
    // the current draft when there is no suggested name.
    val initialDraftName = remember(suggestedName, currentName) {
        suggestedName?.trim()?.takeIf { it.isNotBlank() } ?: currentName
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
        val explicitNoFolder = selectedFolderOption == PostScanSmartFolderOption.NoFolder
        val resolvedFolderId = when (val opt = selectedFolderOption) {
            is PostScanSmartFolderOption.Existing -> opt.folderId
            PostScanSmartFolderOption.NoFolder,
            PostScanSmartFolderOption.Proposed -> null
        }
        val nameEdited = draftName.trim() != initialDraftName.trim()
        val folderEdited = selectedFolderOption != initialFolderOption
        onConfirm(draftName.trim(), resolvedFolderId, explicitNoFolder, nameEdited || folderEdited)
    }
    val listItemColors = ListItemDefaults.colors(
        containerColor = Color.Transparent,
        headlineColor = palette.text,
        supportingColor = palette.textSub,
        leadingIconColor = palette.textSub,
        trailingIconColor = palette.secondary
    )
    ModalBottomSheet(
        onDismissRequest = onDismiss,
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

            OutlinedTextField(
                value = draftName,
                onValueChange = { draftName = it },
                modifier = Modifier.fillMaxWidth(),
                label = { Text(stringResource(R.string.review_document_name_label)) },
                singleLine = false,
                maxLines = 2,
                enabled = !isAnalyzing,
                // Done only dismisses the keyboard — it must never trigger
                // Übernehmen. Keyboard submit with three differently-consequential
                // actions is an easy path to an accidental accept (§9).
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { keyboardController?.hide() }),
                supportingText = if (!isAnalyzing && suggestedName.isNullOrBlank()) {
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

            Text(
                text = stringResource(R.string.review_folder_label),
                style = MaterialTheme.typography.labelLarge,
                color = palette.text,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(top = BeamUi.space4)
            )

            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = palette.surface,
                shape = RoundedCornerShape(BeamRadius.lg),
                border = BorderStroke(BeamUi.borderThin, palette.borderSoft)
            ) {
                LazyColumn(
                    modifier = Modifier.heightIn(max = BeamUi.folderSheetListMaxHeight)
                ) {
                    if (!proposedFolderName.isNullOrBlank()) {
                        item {
                            PostScanSmartFolderOptionRow(
                                label = proposedFolderName,
                                supportingText = stringResource(R.string.smart_proposed_folder),
                                icon = BeamIcons.Sparkle,
                                selected = selectedFolderOption == PostScanSmartFolderOption.Proposed,
                                colors = listItemColors,
                                enabled = !isAnalyzing,
                                onClick = { selectedFolderOption = PostScanSmartFolderOption.Proposed }
                            )
                        }
                    }
                    item {
                        PostScanSmartFolderOptionRow(
                            label = stringResource(R.string.no_folder),
                            supportingText = stringResource(R.string.smart_no_folder_option_body),
                            icon = BeamIcons.FolderSelected,
                            selected = selectedFolderOption == PostScanSmartFolderOption.NoFolder,
                            colors = listItemColors,
                            enabled = !isAnalyzing,
                            onClick = { selectedFolderOption = PostScanSmartFolderOption.NoFolder }
                        )
                    }
                    items(folders, key = { it.id }) { folder ->
                        PostScanSmartFolderOptionRow(
                            label = folder.name,
                            supportingText = null,
                            icon = BeamIcons.Folder,
                            selected = selectedFolderOption == PostScanSmartFolderOption.Existing(folder.id),
                            colors = listItemColors,
                            enabled = !isAnalyzing,
                            onClick = { selectedFolderOption = PostScanSmartFolderOption.Existing(folder.id) }
                        )
                    }
                }
            }

            if (!isAnalyzing && suggestedName.isNullOrBlank() && proposedFolderName.isNullOrBlank()) {
                Text(
                    text = stringResource(R.string.smart_no_strong_suggestion),
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSub
                )
            }

            // Übernehmen (primary) / Vorschlag ablehnen (secondary, highlighted) /
            // Abbrechen (secondary, neutral). Reject carries a permanent effect
            // (ignored fingerprint), so it is visually and verbally distinct from
            // Abbrechen but not destructive-red — nothing is deleted (§9).
            Button(
                onClick = confirm,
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
