package com.rafaelpaula.beamdocs.documents.ui.list.home.card

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.hideFromAccessibility
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.icons.BeamIcons
import com.rafaelpaula.beamdocs.core.ui.theme.BeamColors
import com.rafaelpaula.beamdocs.core.ui.theme.BeamType
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.documents.ui.reminders.DocumentReminderUiModel
import com.rafaelpaula.beamdocs.documents.ui.reminders.ReminderDueWording
import com.rafaelpaula.beamdocs.documents.ui.reminders.ReminderStatus
import com.rafaelpaula.beamdocs.documents.ui.reminders.reminderDueWording

/**
 * The status region under a card's folder line, in the text column. The deadline is its only status;
 * the favorite star is not one, it ends the folder line (2026-10-01). It wraps within that column when
 * its marks do not fit and is absent when there is nothing to show. A mark is an icon and coloured
 * text with no pill behind it, like Luma's clock and amber time (2026-10-01): no border, shadow,
 * container or button role.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun DocumentCardStatusRegion(
    reminder: DocumentReminderUiModel?,
    modifier: Modifier = Modifier
) {
    if (reminder == null) return
    FlowRow(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = BeamUi.space8),
        horizontalArrangement = Arrangement.spacedBy(BeamUi.space12),
        verticalArrangement = Arrangement.spacedBy(BeamUi.space8),
        itemVerticalAlignment = Alignment.CenterVertically
    ) {
        DocumentDeadlineMark(reminder = reminder)
    }
}

/**
 * The due date of one document. A future or today's date reads in amber: today and tomorrow in
 * words, like Start's due-date tile ([deadlineWords]), later dates as the compact date; overdue
 * keeps the overdue colour and names the state in words. A screen reader hears the state and the
 * full date once: the mark carries the description and its visible text is hidden from
 * accessibility, while staying in the semantics tree for tests.
 */
@Composable
private fun DocumentDeadlineMark(reminder: DocumentReminderUiModel) {
    val palette = BeamColors.current
    val style = BeamType.documentCardStatus
    val words = deadlineWords(reminder)
    DocumentStatusMark(
        contentColor = if (words.label == null) palette.badgeDeadlineContent else palette.overdueContent,
        description = words.description
    ) {
        StatusIcon(imageVector = BeamIcons.Reminder)
        if (words.label == null) {
            Text(
                text = words.value,
                modifier = SpokenByTheMark,
                style = style,
                maxLines = 1,
                softWrap = false
            )
        } else {
            StatusLabelAndValue(label = words.label, value = words.value, style = style)
        }
    }
}

/**
 * What a due date says: the visible [label] (only for an overdue date) and [value], and the
 * [description] a screen reader hears once - the state and the full date. The one owner of the
 * deadline wording; the card's mark and Start's due-date tile both read it.
 */
internal data class DeadlineWords(val label: String?, val value: String, val description: String) {
    /** [label] and [value] on one line, as the mark writes them when they fit. */
    val oneLine: String get() = if (label == null) value else label + DOCUMENT_META_SEPARATOR + value
}

/**
 * Today and tomorrow read in words ([reminderDueWording]), later dates as the compact date; overdue
 * names the state in words before the compact date.
 */
@Composable
internal fun deadlineWords(reminder: DocumentReminderUiModel): DeadlineWords {
    if (reminder.status == ReminderStatus.OVERDUE) {
        val statusLabel = stringResource(R.string.reminder_status_overdue)
        return DeadlineWords(
            label = statusLabel,
            value = reminder.compactDueDate,
            description = "$statusLabel, ${reminder.formattedDueDate}"
        )
    }
    val value = when (reminderDueWording(reminder.status)) {
        ReminderDueWording.Today -> stringResource(R.string.reminder_status_today)
        ReminderDueWording.Tomorrow -> stringResource(R.string.reminder_status_tomorrow)
        ReminderDueWording.Overdue,
        ReminderDueWording.OnDate -> reminder.compactDueDate
    }
    return DeadlineWords(label = null, value = value, description = reminder.formattedDueDate)
}

/**
 * One status: icon and text in [contentColor], straight on the card. The minimum height stays from
 * the chip it replaced, so the card does not jump.
 */
@Composable
private fun DocumentStatusMark(
    contentColor: Color,
    description: String,
    content: @Composable RowScope.() -> Unit
) {
    CompositionLocalProvider(LocalContentColor provides contentColor) {
        Row(
            modifier = Modifier
                .heightIn(min = BeamUi.documentMetadataItemMinHeight)
                .semantics { contentDescription = description },
            verticalAlignment = Alignment.CenterVertically,
            content = content
        )
    }
}

/** The status icon takes the mark's colour from [LocalContentColor]. */
@Composable
private fun StatusIcon(imageVector: ImageVector) {
    Icon(
        imageVector = imageVector,
        contentDescription = null,
        modifier = Modifier.size(BeamUi.documentChipIcon)
    )
    Spacer(Modifier.width(BeamUi.space4))
}

/**
 * A label and its value inside one mark, e.g. `Po terminie · 31.08`. Neither half may be lost to an
 * ellipsis - the label is the state, the value the date - so when the pair does not fit on one line
 * the value moves under the label.
 */
@Composable
private fun StatusLabelAndValue(label: String, value: String, style: TextStyle) {
    val density = LocalDensity.current
    val textMeasurer = rememberTextMeasurer()
    val singleLineText = label + DOCUMENT_META_SEPARATOR + value
    BoxWithConstraints {
        val staysOnOneLine = remember(singleLineText, style, density, constraints.maxWidth) {
            documentMetaFitsOneLine(
                measuredWidthPx = textMeasurer.measure(
                    text = AnnotatedString(singleLineText),
                    style = style,
                    maxLines = 1,
                    softWrap = false
                ).size.width,
                availableWidthPx = constraints.maxWidth
            )
        }
        if (staysOnOneLine) {
            Text(text = singleLineText, modifier = SpokenByTheMark, style = style, maxLines = 1, softWrap = false)
            return@BoxWithConstraints
        }
        Column {
            Text(text = label, modifier = SpokenByTheMark, style = style)
            Text(text = value, modifier = SpokenByTheMark, style = style)
        }
    }
}

/** Visible mark text whose meaning the mark already announces in its content description. */
private val SpokenByTheMark = Modifier.semantics { hideFromAccessibility() }
