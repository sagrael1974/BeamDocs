package com.rafaelpaula.beamdocs.documents.ui.reminders

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.components.BeamSectionHeader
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
