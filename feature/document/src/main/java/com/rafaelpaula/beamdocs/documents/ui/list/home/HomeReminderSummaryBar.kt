package com.rafaelpaula.beamdocs.documents.ui.list.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.ui.text.style.TextOverflow
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.icons.BeamIcons
import com.rafaelpaula.beamdocs.core.ui.theme.BeamColors
import com.rafaelpaula.beamdocs.core.ui.theme.BeamRadius
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.documents.ui.reminders.DocumentReminderUiModel
import com.rafaelpaula.beamdocs.documents.ui.reminders.ReminderStatus

/**
 * Home's one entry into the due-date screen.
 *
 * Deliberately an aggregate, not a card section: every document with a due date
 * already carries its own pill in the recent list, so a second card for the same
 * document would show the same object twice on one screen. What Home was missing
 * is the total and a way in.
 *
 * [activeCount] counts every overdue and upcoming due date, while [nextReminder]
 * is the most urgent one - the two come from different helpers on purpose, since
 * the home preview list is capped and the count must not be.
 *
 * The surface stays a row, not a document card: `BeamDocs_UI_System.md` forbids a
 * helper surface next to a document list from reusing the card silhouette.
 */
@Composable
internal fun HomeReminderSummaryBar(
    activeCount: Int,
    nextReminder: DocumentReminderUiModel,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = BeamColors.current
    val isOverdue = nextReminder.status == ReminderStatus.OVERDUE
    val title = stringResource(R.string.reminders_screen_title)
    val statusLabel = stringResource(nextReminder.status.labelRes)
    val summary = "$statusLabel · ${nextReminder.compactDueDate}"
    val countLabel = pluralStringResource(
        R.plurals.cd_home_reminders_bar_count,
        activeCount,
        activeCount
    )

    Surface(
        onClick = onClick,
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = BeamUi.minTouchTarget)
            .semantics(mergeDescendants = true) {
                contentDescription = "$title, $countLabel, $summary"
            },
        color = palette.surfaceMuted,
        contentColor = palette.text,
        shape = RoundedCornerShape(BeamRadius.lg),
        border = BorderStroke(BeamUi.borderHairline, palette.borderSoft)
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
                tint = if (isOverdue) palette.warning else palette.iconSecondary,
                modifier = Modifier
                    .size(BeamUi.iconMd)
                    .clearAndSetSemantics {}
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.text,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = summary,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (isOverdue) palette.warning else palette.textSub,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            // Not cleared from the semantics tree even though the bar's own
            // contentDescription already spells the count out in words. The
            // explicit description on the merging parent is what TalkBack reads,
            // so clearing this changed nothing for a screen reader while making
            // the one number on the bar impossible to assert on.
            Text(
                text = activeCount.toString(),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = palette.text,
                maxLines = 1
            )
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
