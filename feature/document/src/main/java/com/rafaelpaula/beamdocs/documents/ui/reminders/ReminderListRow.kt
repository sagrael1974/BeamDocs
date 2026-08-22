package com.rafaelpaula.beamdocs.documents.ui.reminders

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.clickable
import androidx.compose.material3.Icon
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import com.rafaelpaula.beamdocs.core.ui.icons.BeamIcons
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.theme.BeamColors
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi

@Composable
internal fun ReminderListRow(
    reminder: DocumentReminderUiModel,
    onClick: () -> Unit,
    showDelete: Boolean,
    onDeleteClick: () -> Unit,
    last: Boolean
) {
    val palette = BeamColors.current
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = BeamUi.minTouchTarget)
                .clickable(
                    role = Role.Button,
                    onClickLabel = stringResource(R.string.open_pdf),
                    onClick = onClick
                )
                .padding(BeamUi.space12),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(BeamUi.space12)
        ) {
            Icon(
                imageVector = BeamIcons.Reminder,
                contentDescription = null,
                tint = palette.badgeDeadlineContent,
                modifier = Modifier.size(BeamUi.iconMd)
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(BeamUi.space4)
            ) {
                Text(
                    text = reminder.title,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                if (shouldShowReminderDocumentName(reminder)) {
                    Text(
                        text = reminder.documentName,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Column(
                    verticalArrangement = Arrangement.spacedBy(BeamUi.space4)
                ) {
                    Text(
                        text = reminder.formattedDueDate,
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.badgeDeadlineContent,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = stringResource(reminder.status.labelRes),
                        style = MaterialTheme.typography.labelMedium,
                        color = if (reminder.status == ReminderStatus.OVERDUE) {
                            palette.badgeErrorContent
                        } else {
                            palette.badgeDeadlineContent
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            if (showDelete) {
                androidx.compose.material3.IconButton(onClick = onDeleteClick) {
                    Icon(
                        imageVector = BeamIcons.Delete,
                        contentDescription = stringResource(R.string.reminder_delete)
                    )
                }
            }
        }
        if (!last) {
            HorizontalDivider(
                modifier = Modifier.padding(
                    start = BeamUi.space12 + BeamUi.iconMd + BeamUi.space12
                ),
                color = palette.divider
            )
        }
    }
}

/**
 * The reminder title already identifies the document when both values only
 * differ by surrounding whitespace or letter case. Keep the document name
 * hidden in that case, while preserving distinct document names verbatim.
 */
internal fun shouldShowReminderDocumentName(reminder: DocumentReminderUiModel): Boolean {
    val documentName = reminder.documentName.trim()
    return documentName.isNotEmpty() &&
        !documentName.equals(reminder.title.trim(), ignoreCase = true)
}
