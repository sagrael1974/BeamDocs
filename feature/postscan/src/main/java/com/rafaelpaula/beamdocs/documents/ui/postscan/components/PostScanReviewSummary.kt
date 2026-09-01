package com.rafaelpaula.beamdocs.documents.ui.postscan.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.theme.BeamType
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.documents.ui.contract.postScanPalette

/** The two flat, editable values the review saves: name and folder. */
@Composable
internal fun PostScanReviewSummary(
    info: PostScanDocumentInfo,
    actions: PostScanDocumentInfoActions
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        PostScanReviewNameRow(
            name = info.name,
            onNameChange = actions.onNameChange
        )
        PostScanReviewFolderRow(
            selectedFolderName = info.selectedFolderName,
            proposedFolderName = info.proposedFolderName,
            onClick = actions.onFolderClick
        )
    }
}

@Composable
private fun PostScanReviewNameRow(
    name: String,
    onNameChange: (String) -> Unit
) {
    val palette = postScanPalette()
    val focusManager = LocalFocusManager.current
    val label = stringResource(R.string.review_document_name_label)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = BeamUi.minTouchTarget)
            .padding(vertical = BeamUi.space8)
    ) {
        Text(
            text = label,
            style = BeamType.cardMeta,
            color = palette.textMuted
        )
        BasicTextField(
            value = name,
            onValueChange = onNameChange,
            singleLine = false,
            maxLines = 2,
            textStyle = BeamType.cardTitle.copy(color = palette.text),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() }),
            modifier = Modifier
                .fillMaxWidth()
                .semantics { contentDescription = label },
            decorationBox = { innerTextField ->
                if (name.isBlank()) {
                    Text(
                        text = stringResource(R.string.rename_empty_error),
                        style = BeamType.cardTitle,
                        color = palette.danger,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                innerTextField()
            }
        )
    }
}

@Composable
private fun PostScanReviewFolderRow(
    selectedFolderName: String?,
    proposedFolderName: String?,
    onClick: () -> Unit
) {
    val palette = postScanPalette()
    val value = selectedFolderName ?: proposedFolderName ?: stringResource(R.string.no_folder)
    val isUnassigned = selectedFolderName == null && proposedFolderName == null
    val label = stringResource(R.string.review_folder_label)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = BeamUi.minTouchTarget)
            .clickable(onClick = onClick)
            .padding(vertical = BeamUi.space8)
            .semantics { contentDescription = "$label, $value" }
    ) {
        Text(
            text = label,
            style = BeamType.cardMeta,
            color = palette.textMuted
        )
        Text(
            text = value,
            style = BeamType.cardTitle,
            color = if (isUnassigned) palette.primary else palette.text,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.clearAndSetSemantics { }
        )
    }
}
