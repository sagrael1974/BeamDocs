package com.rafaelpaula.beamdocs.documents.ui.reminders

/** How a due date is worded on Start's reminder bar and on a card's deadline chip. */
internal enum class ReminderDueWording { Overdue, Today, Tomorrow, OnDate }

/**
 * Overdue is named in words as well as in the overdue colour. Today and tomorrow
 * read as words because a bare date makes the reader do the arithmetic; anything
 * later keeps the compact date. The bar and the card chip both read this, so they
 * never word the same due date differently.
 */
internal fun reminderDueWording(status: ReminderStatus): ReminderDueWording =
    when (status) {
        ReminderStatus.OVERDUE -> ReminderDueWording.Overdue
        ReminderStatus.TODAY -> ReminderDueWording.Today
        ReminderStatus.TOMORROW -> ReminderDueWording.Tomorrow
        ReminderStatus.UPCOMING,
        ReminderStatus.LATER -> ReminderDueWording.OnDate
    }
