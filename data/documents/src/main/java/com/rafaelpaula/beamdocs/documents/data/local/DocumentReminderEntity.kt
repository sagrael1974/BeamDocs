package com.rafaelpaula.beamdocs.documents.data.local

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentReminderOption
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentReminderSource

@Entity(
    tableName = "document_reminders",
    foreignKeys = [
        ForeignKey(
            entity = DocumentEntity::class,
            parentColumns = ["id"],
            childColumns = ["documentId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["documentId"], unique = true),
        Index("dueDate"),
        Index("isPending")
    ]
)
data class DocumentReminderEntity(
    @PrimaryKey val reminderId: String,
    val documentId: Long,
    val title: String,
    val dueDate: String,
    val reminderTime: String? = null,
    val reminderOption: DocumentReminderOption,
    val source: DocumentReminderSource,
    val isPending: Boolean,
    val createdAt: Long,
    val updatedAt: Long
)
