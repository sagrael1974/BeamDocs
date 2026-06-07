package com.rafaelpaula.beamdocs.documents.domain.model

data class DocumentReminder(
    val reminderId: String,
    val documentId: Long,
    val title: String,
    val dueDate: String,
    val reminderOption: DocumentReminderOption,
    val source: DocumentReminderSource,
    val isPending: Boolean = false,
    val createdAt: Long,
    val updatedAt: Long
) {
    val reminderOffsetDays: Int?
        get() = reminderOption.offsetDays
}

enum class DocumentReminderSource {
    MANUAL,
    OCR_SUGGESTED
}

enum class DocumentReminderOption(val offsetDays: Int?) {
    NONE(null),
    SAME_DAY(0),
    ONE_DAY(1),
    THREE_DAYS(3),
    SEVEN_DAYS(7)
}
