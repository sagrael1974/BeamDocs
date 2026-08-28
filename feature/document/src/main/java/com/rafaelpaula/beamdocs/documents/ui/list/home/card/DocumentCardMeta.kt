package com.rafaelpaula.beamdocs.documents.ui.list.home.card

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.icons.BeamIcons
import com.rafaelpaula.beamdocs.core.ui.theme.BeamColors
import com.rafaelpaula.beamdocs.core.ui.theme.BeamRadius
import com.rafaelpaula.beamdocs.core.ui.theme.BeamType
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentUiModel
import com.rafaelpaula.beamdocs.documents.ui.reminders.DocumentReminderUiModel
import com.rafaelpaula.beamdocs.documents.ui.reminders.ReminderStatus

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun DocumentMetadataIndicators(
    folderName: String,
    isUnfiled: Boolean,
    unfiledNeedsAttention: Boolean,
    reminder: DocumentReminderUiModel?,
    isFavorite: Boolean,
    isSignedCopy: Boolean,
    modifier: Modifier = Modifier
) {
    FlowRow(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(BeamUi.space8),
        verticalArrangement = Arrangement.spacedBy(BeamUi.space8),
        itemVerticalAlignment = Alignment.CenterVertically
    ) {
        DocumentFolderInfoPill(
            folderName = folderName,
            isUnfiledAttention = isUnfiled && unfiledNeedsAttention
        )
        reminder?.let { DocumentReminderPill(reminder = it) }
        if (isFavorite) {
            DocumentFavoritePill()
        }
        if (isSignedCopy) {
            DocumentSignedPill()
        }
    }
}

@Composable
internal fun DocumentDateAndPageRow(
    formattedDate: String,
    isDocumentDate: Boolean,
    pageCount: Int,
    allowDateWrap: Boolean,
    modifier: Modifier = Modifier
) {
    val pageCountDescription = pluralStringResource(R.plurals.cd_page_count, pageCount, pageCount)
    val metadataColor = MaterialTheme.colorScheme.onSurfaceVariant
    if (allowDateWrap) {
        Column(
            modifier = modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(BeamUi.space4)
        ) {
            Text(
                text = stringResource(if (isDocumentDate) R.string.document_date else R.string.document_added_date, formattedDate),
                style = BeamType.cardMeta,
                color = metadataColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            DocumentPageCountMeta(
                pageCount = pageCount,
                pageCountDescription = pageCountDescription,
                metadataColor = metadataColor
            )
        }
        return
    }
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = stringResource(if (isDocumentDate) R.string.document_date else R.string.document_added_date, formattedDate),
            style = BeamType.cardMeta,
            color = metadataColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false)
        )
        Text(
            text = " \u00B7 ",
            style = BeamType.cardMeta,
            color = metadataColor
        )
        DocumentPageCountMeta(
            pageCount = pageCount,
            pageCountDescription = pageCountDescription,
            metadataColor = metadataColor
        )
    }
}

@Composable
private fun DocumentPageCountMeta(
    pageCount: Int,
    pageCountDescription: String,
    metadataColor: Color
) {
    Row(
        modifier = Modifier.clearAndSetSemantics {
            contentDescription = pageCountDescription
        },
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = BeamIcons.PagesStack,
            contentDescription = null,
            tint = metadataColor,
            modifier = Modifier.size(16.dp)
        )
        Spacer(Modifier.width(BeamUi.space4))
        Text(
            text = pageCount.toString(),
            style = BeamType.cardMeta,
            color = metadataColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            softWrap = false
        )
    }
}

@Composable
private fun DocumentFolderInfoPill(
    folderName: String,
    isUnfiledAttention: Boolean,
    modifier: Modifier = Modifier
) {
    val palette = BeamColors.current
    DocumentMetadataPill(
        leadingIcon = BeamIcons.Folder,
        contentDescription = folderName,
        text = folderName,
        containerColor = if (isUnfiledAttention) palette.warningCont else palette.folderChipContainer,
        contentColor = if (isUnfiledAttention) palette.warning else palette.folderChipContent,
        borderColor = if (isUnfiledAttention) {
            palette.warning.copy(alpha = if (palette.isDark) 0.48f else 0.36f)
        } else {
            palette.documentPillBorder
        },
        modifier = modifier
    )
}

@Composable
private fun DocumentReminderPill(reminder: DocumentReminderUiModel) {
    val palette = BeamColors.current
    val isOverdue = reminder.status == ReminderStatus.OVERDUE
    DocumentMetadataPill(
        leadingIcon = BeamIcons.Reminder,
        contentDescription = reminder.formattedDueDate,
        text = reminder.formattedDueDate,
        containerColor = if (isOverdue) palette.overdueContainer else palette.badgeDeadlineContainer,
        contentColor = if (isOverdue) palette.overdueContent else palette.badgeDeadlineContent,
        borderColor = if (isOverdue) {
            palette.overdueBorder
        } else {
            palette.borderSoft.copy(alpha = if (palette.isDark) 0.60f else 0.72f)
        }
    )
}

@Composable
private fun DocumentFavoritePill() {
    DocumentMetadataPill(
        leadingIcon = BeamIcons.FavoriteFilled,
        contentDescription = stringResource(R.string.favorites),
        contentColor = BeamColors.current.badgeFavoriteContent
    )
}

@Composable
private fun DocumentSignedPill() {
    val palette = BeamColors.current
    DocumentMetadataPill(
        leadingIcon = BeamIcons.Signature,
        contentDescription = stringResource(R.string.signed_status),
        containerColor = palette.successCont,
        contentColor = palette.onSuccessCont
    )
}

@Composable
private fun DocumentMetadataPill(
    leadingIcon: ImageVector,
    contentDescription: String,
    text: String? = null,
    modifier: Modifier = Modifier,
    containerColor: Color = BeamColors.current.documentPillContainer,
    contentColor: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    borderColor: Color? = BeamColors.current.documentPillBorder
) {
    val pillDescription = contentDescription
    Surface(
        modifier = modifier
            .heightIn(min = BeamUi.documentMetadataItemMinHeight)
            .semantics { this.contentDescription = pillDescription },
        color = containerColor,
        contentColor = contentColor,
        shape = RoundedCornerShape(BeamRadius.pill),
        border = borderColor?.let { BorderStroke(BeamUi.borderHairline, it) }
    ) {
        Row(
            modifier = Modifier.padding(
                horizontal = BeamUi.space8,
                vertical = BeamUi.compactPillPaddingVertical
            ),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = leadingIcon,
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier.size(BeamUi.documentChipIcon)
            )
            if (text != null) {
                Spacer(Modifier.width(BeamUi.space4))
                Text(
                    text = text,
                    style = BeamType.caption,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    softWrap = false
                )
            }
        }
    }
}

internal fun DocumentUiModel.isUnfiledAttentionState(
    nowMillis: Long = System.currentTimeMillis()
): Boolean =
    folderId == null &&
        createdAtMillis > 0L &&
        nowMillis - createdAtMillis >= UNFILED_ATTENTION_THRESHOLD_MILLIS

private const val UNFILED_ATTENTION_THRESHOLD_DAYS = 3L
private const val UNFILED_ATTENTION_THRESHOLD_MILLIS =
    UNFILED_ATTENTION_THRESHOLD_DAYS * 24L * 60L * 60L * 1000L
