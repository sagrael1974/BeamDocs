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
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.icons.BeamIcons
import com.rafaelpaula.beamdocs.core.ui.theme.BeamRadius
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.documents.ui.contract.postScanPalette

@Composable
internal fun PostScanDetailsCard(
    name: String,
    onNameChange: (String) -> Unit,
    selectedFolderName: String?,
    proposedFolderName: String?,
    dueDateValue: String?,
    dueDateIsSuggested: Boolean,
    onFolderClick: () -> Unit,
    onDueDateClick: () -> Unit
) {
    val palette = postScanPalette()
    val hasProposedFolder = selectedFolderName == null && proposedFolderName != null
    val folderValue = selectedFolderName
        ?: proposedFolderName
        ?: stringResource(R.string.no_folder)
    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        val policy = BeamUi.adaptivePolicyFor(
            width = maxWidth,
            fontScale = LocalDensity.current.fontScale
        )
        val rowMinHeight = if (policy.useLargeTextRows) BeamUi.largeTextRowMinHeight else BeamUi.minTouchTarget

        Surface(
            modifier = Modifier.fillMaxWidth(),
            color = palette.surface,
            shape = RoundedCornerShape(BeamRadius.lg),
            border = BorderStroke(BeamUi.borderThin, palette.borderSoft)
        ) {
            Column {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = rowMinHeight)
                        .padding(horizontal = BeamUi.space12, vertical = BeamUi.space8),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(BeamUi.space12)
                ) {
                    Icon(
                        imageVector = BeamIcons.PdfDocument,
                        contentDescription = null,
                        tint = palette.textMuted,
                        modifier = Modifier.size(BeamUi.iconSm)
                    )
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(BeamUi.space4)
                    ) {
                        Text(
                            text = stringResource(R.string.review_document_name_label),
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.textMuted,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = if (policy.allowFunctionalTextWrap) 2 else 1,
                            overflow = TextOverflow.Ellipsis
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
                    Icon(
                        imageVector = BeamIcons.Edit,
                        contentDescription = null,
                        tint = palette.primary,
                        modifier = Modifier.size(BeamUi.iconSm)
                    )
                }

                HorizontalDivider(color = palette.borderSoft)

                Surface(
                    onClick = onFolderClick,
                    color = palette.surface
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = rowMinHeight)
                            .padding(horizontal = BeamUi.space12, vertical = BeamUi.space8),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(BeamUi.space12)
                    ) {
                        Icon(
                            imageVector = BeamIcons.Folder,
                            contentDescription = null,
                            tint = palette.textMuted,
                            modifier = Modifier.size(BeamUi.iconSm)
                        )
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(BeamUi.space4)
                        ) {
                            Text(
                                text = stringResource(R.string.review_folder_label),
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.textMuted,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = if (policy.allowFunctionalTextWrap) 2 else 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = folderValue,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = if (selectedFolderName == null && !hasProposedFolder) {
                                    palette.textMuted
                                } else {
                                    palette.text
                                },
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (hasProposedFolder) {
                                Text(
                                    text = stringResource(R.string.smart_proposed_folder),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.primary,
                                    maxLines = if (policy.allowFunctionalTextWrap) 2 else 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        Icon(
                            imageVector = BeamIcons.ChevronRight,
                            contentDescription = null,
                            tint = palette.textTertiary,
                            modifier = Modifier.size(BeamUi.iconSm)
                        )
                    }
                }

                HorizontalDivider(color = palette.borderSoft)

                Surface(
                    onClick = onDueDateClick,
                    color = palette.surface
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = rowMinHeight)
                            .padding(horizontal = BeamUi.space12, vertical = BeamUi.space8),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(BeamUi.space12)
                    ) {
                        Icon(
                            imageVector = BeamIcons.Reminder,
                            contentDescription = null,
                            tint = palette.textMuted,
                            modifier = Modifier.size(BeamUi.iconSm)
                        )
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(BeamUi.space4)
                        ) {
                            Text(
                                text = stringResource(R.string.reminder_due_date_label),
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.textMuted,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = if (policy.allowFunctionalTextWrap) 2 else 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = dueDateValue ?: stringResource(R.string.post_scan_due_date_add),
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = if (dueDateValue == null) palette.textMuted else palette.text,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (dueDateIsSuggested) {
                                Text(
                                    text = stringResource(R.string.reminder_ocr_suggestion_title),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.primary,
                                    maxLines = if (policy.allowFunctionalTextWrap) 2 else 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        Icon(
                            imageVector = BeamIcons.ChevronRight,
                            contentDescription = null,
                            tint = palette.textTertiary,
                            modifier = Modifier.size(BeamUi.iconSm)
                        )
                    }
                }
            }
        }
    }
}
