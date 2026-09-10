package com.rafaelpaula.beamdocs.documents.ui.reminders

import androidx.annotation.StringRes
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentReminder
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentUiModel
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException
import java.time.format.FormatStyle
import java.util.Locale

data class DocumentReminderUiModel(
    val reminderId: String,
    val documentId: Long,
    val title: String,
    val documentName: String,
    val dueDateIso: String,
    val formattedDueDate: String,
    /** Locale-independent short form for compact surfaces: `30.08`, or `30.08.27` in another year. */
    val compactDueDate: String,
    val status: ReminderStatus
)

enum class ReminderStatus(
    @StringRes val labelRes: Int,
    val group: ReminderGroup
) {
    OVERDUE(R.string.reminder_status_overdue, ReminderGroup.OVERDUE),
    TODAY(R.string.reminder_status_today, ReminderGroup.UPCOMING),
    TOMORROW(R.string.reminder_status_tomorrow, ReminderGroup.UPCOMING),
    UPCOMING(R.string.reminder_status_upcoming, ReminderGroup.UPCOMING),
    LATER(R.string.reminder_status_later, ReminderGroup.LATER)
}

enum class ReminderGroup(@StringRes val titleRes: Int) {
    OVERDUE(R.string.reminder_group_overdue),
    UPCOMING(R.string.reminder_group_upcoming),
    LATER(R.string.reminder_group_later)
}

data class ReminderGroupUiModel(
    val group: ReminderGroup,
    val reminders: List<DocumentReminderUiModel>
)

fun buildReminderUiModels(
    reminders: List<DocumentReminder>,
    documents: List<DocumentUiModel>,
    today: LocalDate = LocalDate.now(),
    includeMissingDocuments: Boolean = false
): List<DocumentReminderUiModel> {
    val documentsById = documents.associateBy { it.id }
    return reminders
        .filterNot { it.isPending }
        .mapNotNull { reminder ->
            val dueDate = reminder.dueDate.toLocalDateOrNull() ?: return@mapNotNull null
            val document = documentsById[reminder.documentId]
                ?: if (includeMissingDocuments) null else return@mapNotNull null
            DocumentReminderUiModel(
                reminderId = reminder.reminderId,
                documentId = reminder.documentId,
                title = reminder.title,
                documentName = document?.displayName.orEmpty(),
                dueDateIso = reminder.dueDate,
                formattedDueDate = dueDate.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM)),
                compactDueDate = dueDate.toCompactDueDate(today),
                status = dueDate.toReminderStatus(today)
            )
        }
}

/**
 * The count and the most urgent due date Start's summary bar shows.
 *
 * Both halves read one set - [reminders] is what the full reminder list and the
 * Foldery shortcut read too - so the number on Start is the number of entries the
 * tap leads to. `Later` due dates count as well: the bar is labelled
 * `Przypomnienia`, not a seven-day window.
 */
data class ReminderSummary(
    val count: Int,
    val mostUrgent: DocumentReminderUiModel
)

/** `null` when there is nothing to summarize, which is also when Start hides the bar. */
fun reminderSummary(reminders: List<DocumentReminderUiModel>): ReminderSummary? =
    reminders.minWithOrNull(reminderUrgencyComparator())?.let { mostUrgent ->
        ReminderSummary(count = reminders.size, mostUrgent = mostUrgent)
    }

fun groupedReminders(reminders: List<DocumentReminderUiModel>): List<ReminderGroupUiModel> =
    ReminderGroup.entries.mapNotNull { group ->
        val groupReminders = reminders
            .filter { it.status.group == group }
            .sortedBy { it.dueDateIso }
        groupReminders.takeIf { it.isNotEmpty() }?.let {
            ReminderGroupUiModel(group = group, reminders = it)
        }
    }

private fun reminderUrgencyComparator(): Comparator<DocumentReminderUiModel> =
    compareBy<DocumentReminderUiModel> {
        when (it.status.group) {
            ReminderGroup.OVERDUE -> 0
            ReminderGroup.UPCOMING -> 1
            ReminderGroup.LATER -> 2
        }
    }.thenBy { it.dueDateIso }

private val compactDueDateFormatter: DateTimeFormatter =
    DateTimeFormatter.ofPattern("dd.MM", Locale.ROOT)
private val compactDueDateWithYearFormatter: DateTimeFormatter =
    DateTimeFormatter.ofPattern("dd.MM.yy", Locale.ROOT)

private fun LocalDate.toCompactDueDate(today: LocalDate): String =
    if (year == today.year) {
        format(compactDueDateFormatter)
    } else {
        format(compactDueDateWithYearFormatter)
    }

private fun LocalDate.toReminderStatus(today: LocalDate): ReminderStatus =
    when {
        isBefore(today) -> ReminderStatus.OVERDUE
        isEqual(today) -> ReminderStatus.TODAY
        isEqual(today.plusDays(1)) -> ReminderStatus.TOMORROW
        !isAfter(today.plusDays(7)) -> ReminderStatus.UPCOMING
        else -> ReminderStatus.LATER
    }

private fun String.toLocalDateOrNull(): LocalDate? =
    try {
        LocalDate.parse(this)
    } catch (_: DateTimeParseException) {
        null
    }
