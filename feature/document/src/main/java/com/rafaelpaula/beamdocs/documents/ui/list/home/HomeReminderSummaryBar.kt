package com.rafaelpaula.beamdocs.documents.ui.list.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.components.BeamCountBadge
import com.rafaelpaula.beamdocs.core.ui.components.BeamCountBadgeVariant
import com.rafaelpaula.beamdocs.core.ui.icons.BeamIcons
import com.rafaelpaula.beamdocs.core.ui.theme.BeamColors
import com.rafaelpaula.beamdocs.core.ui.theme.BeamRadius
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.documents.ui.list.home.card.DOCUMENT_META_SEPARATOR
import com.rafaelpaula.beamdocs.documents.ui.reminders.ReminderStatus
import com.rafaelpaula.beamdocs.documents.ui.reminders.ReminderSummary

/**
 * Home's one entry into the due-date screen.
 *
 * Deliberately an aggregate, not a card section: every document with a due date
 * already carries its own pill in the recent list, so a second card for the same
 * document would show the same object twice on one screen. What Home was missing
 * is the total and a way in.
 *
 * The first line carries the total, the second the most urgent due date, so the
 * two never read as one number. Both come from one [ReminderSummary].
 *
 * The surface stays a row, not a document card: `BeamDocs_UI_System.md` forbids a
 * helper surface next to a document list from reusing the card silhouette.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun HomeReminderSummaryBar(
    summary: ReminderSummary,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = BeamColors.current
    val mostUrgent = summary.mostUrgent
    val isOverdue = mostUrgent.status == ReminderStatus.OVERDUE
    val screenTitle = stringResource(R.string.reminders_screen_title)
    val nextLine = when (reminderSummaryLine(mostUrgent.status)) {
        ReminderSummaryLine.Overdue ->
            stringResource(R.string.reminder_status_overdue) +
                DOCUMENT_META_SEPARATOR +
                mostUrgent.compactDueDate
        ReminderSummaryLine.Today -> stringResource(R.string.home_reminders_next_today)
        ReminderSummaryLine.Tomorrow -> stringResource(R.string.home_reminders_next_tomorrow)
        ReminderSummaryLine.OnDate ->
            stringResource(R.string.home_reminders_next_date, mostUrgent.compactDueDate)
    }
    val countLabel = pluralStringResource(
        R.plurals.cd_home_reminders_bar_count,
        summary.count,
        summary.count
    )

    Surface(
        onClick = onClick,
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = BeamUi.minTouchTarget)
            .semantics(mergeDescendants = true) {
                contentDescription = "$screenTitle, $countLabel, $nextLine"
            },
        color = palette.surfaceMuted,
        contentColor = palette.text,
        shape = RoundedCornerShape(BeamRadius.lg),
        border = if (palette.isDark) null else BorderStroke(BeamUi.borderHairline, palette.borderSoft)
    ) {
        Row(
            modifier = Modifier.padding(
                horizontal = BeamUi.space16,
                vertical = BeamUi.space12
            ),
            horizontalArrangement = Arrangement.spacedBy(BeamUi.space12),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = BeamIcons.Reminder,
                contentDescription = null,
                tint = if (isOverdue) palette.overdueContent else palette.iconSecondary,
                modifier = Modifier
                    .size(BeamUi.iconMd)
                    .clearAndSetSemantics {}
            )
            Column(modifier = Modifier.weight(1f).clearAndSetSemantics {}) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(BeamUi.space8),
                    verticalArrangement = Arrangement.spacedBy(BeamUi.space4),
                    itemVerticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = screenTitle,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.text
                    )
                    BeamCountBadge(count = summary.count, variant = BeamCountBadgeVariant.Primary)
                }
                Text(
                    text = nextLine,
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp, lineHeight = 18.sp),
                    color = if (isOverdue) palette.overdueContent else palette.textSub
                )
            }
            Icon(
                imageVector = BeamIcons.ChevronRight,
                contentDescription = null,
                tint = palette.iconSecondary,
                modifier = Modifier
                    .size(BeamUi.iconSm)
                    .clearAndSetSemantics {}
            )
        }
    }
}

/** Which sentence the bar's second line uses for the most urgent due date. */
internal enum class ReminderSummaryLine { Overdue, Today, Tomorrow, OnDate }

/**
 * Overdue is named in words as well as in the overdue colour the card pill uses. Today and tomorrow
 * read as words because a bare date makes the reader do the arithmetic; anything
 * later keeps the compact date the card pill shows.
 */
internal fun reminderSummaryLine(status: ReminderStatus): ReminderSummaryLine =
    when (status) {
        ReminderStatus.OVERDUE -> ReminderSummaryLine.Overdue
        ReminderStatus.TODAY -> ReminderSummaryLine.Today
        ReminderStatus.TOMORROW -> ReminderSummaryLine.Tomorrow
        ReminderStatus.UPCOMING,
        ReminderStatus.LATER -> ReminderSummaryLine.OnDate
    }
