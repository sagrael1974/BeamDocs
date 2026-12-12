package com.rafaelpaula.beamdocs.documents.ui.postscan.sheets

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItemColors
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.components.BeamBottomSheet
import com.rafaelpaula.beamdocs.core.ui.icons.BeamIcons
import com.rafaelpaula.beamdocs.core.ui.theme.BeamColors
import com.rafaelpaula.beamdocs.core.ui.theme.BeamRadius
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.folders.domain.model.FolderItem
import com.rafaelpaula.beamdocs.documents.ui.postscan.components.PostScanNameField
import com.rafaelpaula.beamdocs.documents.ui.postscan.components.PostScanSmartFolderOption
import com.rafaelpaula.beamdocs.documents.ui.postscan.components.PostScanSmartSheetActions
import com.rafaelpaula.beamdocs.documents.ui.postscan.components.PostScanSmartSheetInput
import com.rafaelpaula.beamdocs.documents.ui.postscan.components.PostScanSheetDecision
import com.rafaelpaula.beamdocs.documents.ui.postscan.components.PostScanSmartSheetFolderInput
import com.rafaelpaula.beamdocs.documents.ui.postscan.components.postScanSmartSheetFolderResult
import com.rafaelpaula.beamdocs.documents.ui.postscan.components.postScanSmartSheetInitialFolderOption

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
    val folderInput = remember(
        proposedFolderName,
        input.proposedFolderId,
        folders,
        input.selectedFolderId,
        input.explicitNoFolder
    ) {
        PostScanSmartSheetFolderInput(
            proposedFolderName = proposedFolderName,
            folders = folders,
            selectedFolderId = input.selectedFolderId,
            explicitNoFolder = input.explicitNoFolder,
            proposedFolderId = input.proposedFolderId
        )
    }
    val initialFolderOption = remember(folderInput) { postScanSmartSheetInitialFolderOption(folderInput) }
    // Slice 4: the field is never empty when the document has a name. Falls back to
    // the current draft when there is no suggested name.
    val initialDraftName = input.initialName
    var draftName by remember(initialDraftName) { mutableStateOf(initialDraftName) }
    var selectedFolderOption by remember(initialFolderOption) { mutableStateOf(initialFolderOption) }
    val canConfirm = !isAnalyzing && (
        draftName.isNotBlank() ||
            proposedFolderName?.isNotBlank() == true ||
            selectedFolderOption is PostScanSmartFolderOption.Existing ||
            selectedFolderOption == PostScanSmartFolderOption.NoFolder
        )
    val confirm = {
        val nameResult = input.nameResult(draftName)
        actions.onConfirm(
            nameResult.name,
            nameResult.decision,
            postScanSmartSheetFolderResult(folderInput, selectedFolderOption)
        )
    }
    val listItemColors = ListItemDefaults.colors(
        containerColor = Color.Transparent,
        headlineColor = palette.text,
        supportingColor = palette.textSub,
        leadingIconColor = palette.textSub,
        trailingIconColor = palette.secondary
    )
    BeamBottomSheet(
        onDismissRequest = actions.onDismiss,
        sheetState = sheetState
    ) {
        // Header, name, folders and actions are one scrolling area: at 200% text or
        // with the keyboard up, every folder and all three actions stay reachable
        // without a second, nested list competing for the same gesture.
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = BeamUi.sheetHorizontalPadding)
                .padding(bottom = BeamUi.space24),
            verticalArrangement = Arrangement.spacedBy(BeamUi.space12)
        ) {
            SmartSheetHeader(isAnalyzing = isAnalyzing, allowsNameSuggestion = input.allowsNameSuggestion)

            if (input.allowsNameSuggestion) PostScanNameField(
                value = draftName,
                onValueChange = { draftName = it },
                enabled = !isAnalyzing,
                // A blank name here keeps the current one; it is not an error.
                blankIsError = false,
                supportingText = if (!isAnalyzing && suggestedName.isNullOrBlank()) {
                    stringResource(R.string.smart_no_strong_suggestion)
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

            SmartSheetFolderOptions(
                proposedFolderName = folderInput.proposal,
                // The existing folder a proposal names is listed once, as the proposal.
                folders = folders.filter { it.id != folderInput.proposedExistingFolderId },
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
private fun SmartSheetHeader(isAnalyzing: Boolean, allowsNameSuggestion: Boolean) {
    val palette = BeamColors.current
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(BeamUi.space8)
    ) {
        Icon(
            imageVector = BeamIcons.Sparkle,
            contentDescription = null,
            tint = palette.smart,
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
        } else if (!allowsNameSuggestion) {
            stringResource(R.string.smart_postscan_banner_body)
        } else {
            stringResource(R.string.smart_postscan_sheet_body)
        },
        style = MaterialTheme.typography.bodyMedium,
        color = palette.textSub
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
        // Rows of the sheet's own scroll, not a capped list inside it.
        Column {
            if (!proposedFolderName.isNullOrBlank()) {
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
            PostScanSmartFolderOptionRow(
                label = stringResource(R.string.no_folder),
                supportingText = stringResource(R.string.smart_no_folder_option_body),
                icon = BeamIcons.FolderSelected,
                selected = selectedOption == PostScanSmartFolderOption.NoFolder,
                colors = colors,
                enabled = enabled,
                onClick = { onSelect(PostScanSmartFolderOption.NoFolder) }
            )
            folders.forEach { folder ->
                key(folder.id) {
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
}

@Composable
private fun SmartSheetDecisionButtons(
    canConfirm: Boolean,
    onConfirm: () -> Unit,
    onReject: () -> Unit,
    onDismiss: () -> Unit
) {
    val palette = BeamColors.current
    // Apply (primary) / reject the suggestion (outlined) / close (neutral text).
    // Reject carries a permanent effect - an ignored fingerprint - so it is
    // visually and verbally distinct from close, but not destructive-red: nothing
    // is deleted. Labels wrap instead of truncating; the buttons grow with them.
    Button(
        onClick = onConfirm,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = BeamUi.buttonHeight),
        enabled = canConfirm,
        shape = RoundedCornerShape(BeamUi.dialogButtonRadius)
    ) {
        Text(text = stringResource(R.string.smart_apply), textAlign = TextAlign.Center)
    }
    OutlinedButton(
        onClick = onReject,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = BeamUi.minTouchTarget),
        shape = RoundedCornerShape(BeamUi.dialogButtonRadius),
        colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.primaryLabel)
    ) {
        Text(text = stringResource(R.string.smart_reject_suggestion), textAlign = TextAlign.Center)
    }
    TextButton(
        onClick = onDismiss,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = BeamUi.minTouchTarget),
        colors = ButtonDefaults.textButtonColors(contentColor = palette.textSub)
    ) {
        Text(text = stringResource(R.string.smart_sheet_close), textAlign = TextAlign.Center)
    }
    // Close is the only action with no effect, which is not obvious next to the
    // other two: the suggestion stays on the review card until it is decided.
    Text(
        text = stringResource(R.string.smart_sheet_close_hint),
        style = MaterialTheme.typography.bodySmall,
        color = palette.textSub,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth()
    )
}
