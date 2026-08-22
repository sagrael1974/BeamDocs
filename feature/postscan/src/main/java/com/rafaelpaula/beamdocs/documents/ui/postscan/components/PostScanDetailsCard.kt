package com.rafaelpaula.beamdocs.documents.ui.postscan.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.icons.BeamIcons
import com.rafaelpaula.beamdocs.core.ui.theme.BeamRadius
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.documents.ui.contract.postScanPalette

/**
 * Name, folder and due date as three rows of the same shape: label, value, an
 * optional Smart hint and a chevron. Only the name row is edited in place; the
 * other two hand over to their own surface.
 */
@Composable
internal fun PostScanDetailsCard(
    info: PostScanDocumentInfo,
    actions: PostScanDocumentInfoActions
) {
    val palette = postScanPalette()
    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        val policy = BeamUi.adaptivePolicyFor(
            width = maxWidth,
            fontScale = LocalDensity.current.fontScale
        )
        val rowMinHeight = if (policy.useLargeTextRows) {
            BeamUi.largeTextRowMinHeight
        } else {
            BeamUi.minTouchTarget
        }
        val wrapLabels = policy.allowFunctionalTextWrap

        Surface(
            modifier = Modifier.fillMaxWidth(),
            color = palette.surface,
            shape = RoundedCornerShape(BeamRadius.lg),
            border = BorderStroke(BeamUi.borderThin, palette.borderSoft)
        ) {
            Column {
                PostScanDetailsNameRow(
                    name = info.name,
                    onNameChange = actions.onNameChange,
                    rowMinHeight = rowMinHeight,
                    wrapLabels = wrapLabels
                )
                HorizontalDivider(color = palette.borderSoft)
                PostScanDetailsFolderRow(
                    info = info,
                    onClick = actions.onFolderClick,
                    rowMinHeight = rowMinHeight,
                    wrapLabels = wrapLabels
                )
                HorizontalDivider(color = palette.borderSoft)
                PostScanDetailsDueDateRow(
                    info = info,
                    onClick = actions.onDueDateClick,
                    rowMinHeight = rowMinHeight,
                    wrapLabels = wrapLabels
                )
            }
        }
    }
}

@Composable
private fun PostScanDetailsNameRow(
    name: String,
    onNameChange: (String) -> Unit,
    rowMinHeight: Dp,
    wrapLabels: Boolean
) {
    val palette = postScanPalette()
    PostScanDetailsRow(
        icon = BeamIcons.PdfDocument,
        rowMinHeight = rowMinHeight,
        trailingIcon = BeamIcons.Edit,
        trailingTint = palette.primary
    ) {
        PostScanDetailsLabel(
            text = stringResource(R.string.review_document_name_label),
            wrapLabels = wrapLabels
        )
        BasicTextField(
            value = name,
            onValueChange = onNameChange,
            singleLine = false,
            maxLines = 2,
            textStyle = MaterialTheme.typography.bodyMedium.copy(
                color = palette.text,
                fontWeight = FontWeight.SemiBold
            ),
            modifier = Modifier.fillMaxWidth(),
            decorationBox = { innerTextField ->
                Box {
                    if (name.isBlank()) {
                        Text(
                            text = stringResource(R.string.rename_empty_error),
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.danger,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    innerTextField()
                }
            }
        )
    }
}

@Composable
private fun PostScanDetailsFolderRow(
    info: PostScanDocumentInfo,
    onClick: () -> Unit,
    rowMinHeight: Dp,
    wrapLabels: Boolean
) {
    val palette = postScanPalette()
    val hasProposedFolder = info.selectedFolderName == null && info.proposedFolderName != null
    Surface(onClick = onClick, color = palette.surface) {
        PostScanDetailsRow(
            icon = BeamIcons.Folder,
            rowMinHeight = rowMinHeight,
            trailingIcon = BeamIcons.ChevronRight,
            trailingTint = palette.textTertiary
        ) {
            PostScanDetailsLabel(
                text = stringResource(R.string.review_folder_label),
                wrapLabels = wrapLabels
            )
            PostScanDetailsValue(
                text = info.selectedFolderName
                    ?: info.proposedFolderName
                    ?: stringResource(R.string.no_folder),
                muted = info.selectedFolderName == null && !hasProposedFolder
            )
            if (hasProposedFolder) {
                PostScanDetailsHint(
                    text = stringResource(R.string.smart_proposed_folder),
                    wrapLabels = wrapLabels
                )
            }
        }
    }
}

@Composable
private fun PostScanDetailsDueDateRow(
    info: PostScanDocumentInfo,
    onClick: () -> Unit,
    rowMinHeight: Dp,
    wrapLabels: Boolean
) {
    val palette = postScanPalette()
    Surface(onClick = onClick, color = palette.surface) {
        PostScanDetailsRow(
            icon = BeamIcons.Reminder,
            rowMinHeight = rowMinHeight,
            trailingIcon = BeamIcons.ChevronRight,
            trailingTint = palette.textTertiary
        ) {
            PostScanDetailsLabel(
                text = stringResource(R.string.reminder_due_date_label),
                wrapLabels = wrapLabels
            )
            PostScanDetailsValue(
                text = info.dueDateValue ?: stringResource(R.string.post_scan_due_date_add),
                muted = info.dueDateValue == null
            )
            if (info.dueDateIsSuggested) {
                PostScanDetailsHint(
                    text = stringResource(R.string.reminder_ocr_suggestion_title),
                    wrapLabels = wrapLabels
                )
            }
        }
    }
}

@Composable
private fun PostScanDetailsRow(
    icon: ImageVector,
    rowMinHeight: Dp,
    trailingIcon: ImageVector,
    trailingTint: Color,
    content: @Composable () -> Unit
) {
    val palette = postScanPalette()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = rowMinHeight)
            .padding(horizontal = BeamUi.space12, vertical = BeamUi.space8),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(BeamUi.space12)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = palette.textMuted,
            modifier = Modifier.size(BeamUi.iconSm)
        )
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(BeamUi.space4)
        ) {
            content()
        }
        Icon(
            imageVector = trailingIcon,
            contentDescription = null,
            tint = trailingTint,
            modifier = Modifier.size(BeamUi.iconSm)
        )
    }
}

@Composable
private fun PostScanDetailsLabel(text: String, wrapLabels: Boolean) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall,
        color = postScanPalette().textMuted,
        fontWeight = FontWeight.SemiBold,
        maxLines = if (wrapLabels) 2 else 1,
        overflow = TextOverflow.Ellipsis
    )
}

@Composable
private fun PostScanDetailsValue(text: String, muted: Boolean) {
    val palette = postScanPalette()
    Text(
        text = text,
        style = MaterialTheme.typography.bodyMedium,
        fontWeight = FontWeight.SemiBold,
        color = if (muted) palette.textMuted else palette.text,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis
    )
}

@Composable
private fun PostScanDetailsHint(text: String, wrapLabels: Boolean) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall,
        color = postScanPalette().primary,
        maxLines = if (wrapLabels) 2 else 1,
        overflow = TextOverflow.Ellipsis
    )
}
