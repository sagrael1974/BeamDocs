package com.rafaelpaula.beamdocs.documents.ui.reminders

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Event
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.components.BeamSectionHeader
import com.rafaelpaula.beamdocs.core.ui.theme.BeamColors
import com.rafaelpaula.beamdocs.core.ui.theme.BeamRadius
import com.rafaelpaula.beamdocs.core.ui.theme.BeamSurface
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi

@Composable
internal fun HomeUpcomingRemindersSection(
    reminders: List<DocumentReminderUiModel>,
    showViewAll: Boolean,
    onViewAllClick: () -> Unit,
    onReminderClick: (DocumentReminderUiModel) -> Unit
) {
    if (reminders.isEmpty()) return

    Column {
        BeamSectionHeader(
            title = stringResource(R.string.reminders_home_title),
            actionText = if (showViewAll) stringResource(R.string.view_all) else null,
            onActionClick = if (showViewAll) onViewAllClick else null
        )
        Spacer(Modifier.height(BeamUi.space12))
        Column(verticalArrangement = Arrangement.spacedBy(BeamUi.space8)) {
            reminders.forEach { reminder ->
                ReminderListRow(
                    reminder = reminder,
                    onClick = { onReminderClick(reminder) },
                    showDelete = false,
                    onDeleteClick = {}
                )
            }
        }
    }
}

@Composable
internal fun ReminderListRow(
    reminder: DocumentReminderUiModel,
    onClick: () -> Unit,
    showDelete: Boolean,
    onDeleteClick: () -> Unit
) {
    val palette = BeamColors.current
    Surface(
        modifier = Modifier.fillMaxWidth(),
        onClick = onClick,
        shape = RoundedCornerShape(BeamRadius.lg),
        color = BeamSurface.surfaceRaised,
        border = BorderStroke(BeamUi.borderThin, BeamSurface.borderSubtle)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = BeamUi.minTouchTarget)
                .padding(BeamUi.space12),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(BeamUi.space12)
        ) {
            Icon(
                imageVector = Icons.Default.Event,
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
                if (reminder.documentName.isNotBlank()) {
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
                        imageVector = Icons.Default.DeleteOutline,
                        contentDescription = stringResource(R.string.reminder_delete)
                    )
                }
            }
        }
    }
}
