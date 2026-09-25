package com.rafaelpaula.beamdocs.documents.ui.postscan.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.icons.BeamIcons
import com.rafaelpaula.beamdocs.core.ui.theme.BeamRadius
import com.rafaelpaula.beamdocs.core.ui.theme.BeamType
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.documents.ui.contract.postScanPalette

/**
 * The two flat, editable values the review saves: name and folder.
 *
 * They are rendered unconditionally. These are the values the save contract will
 * commit, not an unapplied proposal, so a pending Smart suggestion sits below
 * them instead of taking their place.
 */
@Composable
internal fun PostScanReviewSummary(
    info: PostScanDocumentInfo,
    actions: PostScanDocumentInfoActions
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(BeamUi.space12)
    ) {
        PostScanReviewNameRow(
            name = info.name,
            onNameChange = actions.onNameChange
        )
        PostScanReviewFolderRow(
            selectedFolderName = info.selectedFolderName,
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
    var focused by remember { mutableStateOf(false) }
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = label,
            style = BeamType.cardMeta,
            color = palette.textMuted
        )
        // The field looks like a field: a boundary that follows focus, and a
        // caret in the primary ink. Same treatment as the inline search row, so
        // the review does not invent a second kind of text input.
        BasicTextField(
            value = name,
            onValueChange = onNameChange,
            singleLine = false,
            maxLines = 2,
            textStyle = BeamType.cardTitle.copy(color = palette.text),
            cursorBrush = SolidColor(palette.primary),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() }),
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = BeamUi.space4)
                .heightIn(min = BeamUi.minTouchTarget)
                .background(palette.surface, RoundedCornerShape(BeamRadius.lg))
                .border(
                    width = BeamUi.borderThin,
                    color = if (focused) palette.focusedBorder else palette.borderSoft,
                    shape = RoundedCornerShape(BeamRadius.lg)
                )
                .padding(horizontal = BeamUi.space12, vertical = BeamUi.space12)
                .onFocusChanged { focused = it.isFocused }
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
    onClick: () -> Unit
) {
    val palette = postScanPalette()
    // Exactly the folder Save writes. A Smart proposal is never substituted here;
    // it waits in the card below until the user applies it.
    val value = selectedFolderName ?: stringResource(R.string.no_folder)
    val isUnassigned = selectedFolderName == null
    val label = stringResource(R.string.review_folder_label)
    // One target for the whole row, chevron included: the picker is what the row
    // is for, so there is nothing here to hit beside it.
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(BeamRadius.lg))
            .clickable(onClick = onClick)
            .heightIn(min = BeamUi.minTouchTarget)
            .padding(vertical = BeamUi.space8)
            .semantics { contentDescription = "$label, $value" },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(BeamUi.space8)
    ) {
        Column(modifier = Modifier.weight(1f)) {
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
                overflow = TextOverflow.Ellipsis
            )
        }
        Icon(
            imageVector = BeamIcons.ChevronRight,
            contentDescription = null,
            tint = palette.textMuted,
            modifier = Modifier.size(BeamUi.iconSm)
        )
    }
}
