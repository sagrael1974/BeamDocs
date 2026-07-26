package com.rafaelpaula.beamdocs.documents.ui.list.folders

import com.rafaelpaula.beamdocs.documents.domain.model.FolderItem
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentUiModel
import com.rafaelpaula.beamdocs.documents.ui.reminders.DocumentReminderUiModel
import com.rafaelpaula.beamdocs.documents.ui.reminders.ReminderStatus

data class FolderHubUiModel(
    val summary: FolderHubSummaryUiModel,
    val items: List<FolderHubItemUiModel>
)

data class FolderHubSummaryUiModel(
    val totalDocuments: Int,
    val unfiledDocuments: Int,
    val pendingSignatureDocuments: Int,
    val dueTodayReminders: Int,
    val upcomingReminders: Int,
    val customFolderCount: Int
)

data class FolderHubItemUiModel(
    val kind: FolderHubItemKind,
    val folder: FolderItem?,
    val name: String,
    val documentCount: Int,
    val pendingSignatureCount: Int,
    val isPinned: Boolean,
    val hasReminder: Boolean,
    val createdAt: Long,
    val latestDocumentCreatedAt: Long?
)

enum class FolderHubItemKind {
    SYSTEM_UNFILED,
    CUSTOM_FOLDER
}

object FolderHubUiMapper {
    fun map(
        documents: List<DocumentUiModel>,
        folders: List<FolderItem>,
        reminders: List<DocumentReminderUiModel>,
        unfiledName: String
    ): FolderHubUiModel {
        val unfiledDocuments = documents.filter { it.folderId == null }
        val documentsByFolderId = documents.groupBy { it.folderId }
        val documentFolderIdByDocumentId = documents.associate { it.id to it.folderId }
        val folderIdsWithReminders = reminders
            .mapNotNull { reminder -> documentFolderIdByDocumentId[reminder.documentId] }
            .toSet()
        val unfiledHasReminder = reminders.any { reminder ->
            documentFolderIdByDocumentId.containsKey(reminder.documentId) &&
                documentFolderIdByDocumentId[reminder.documentId] == null
        }
        val summary = FolderHubSummaryUiModel(
            totalDocuments = documents.size,
            unfiledDocuments = unfiledDocuments.size,
            pendingSignatureDocuments = documents.count { it.requiresSignature && !it.isSignedCopy },
            dueTodayReminders = reminders.count { it.status == ReminderStatus.TODAY },
            upcomingReminders = reminders.count {
                it.status == ReminderStatus.TOMORROW || it.status == ReminderStatus.UPCOMING
            },
            customFolderCount = folders.size
        )

        val systemUnfiled = FolderHubItemUiModel(
            kind = FolderHubItemKind.SYSTEM_UNFILED,
            folder = null,
            name = unfiledName,
            documentCount = unfiledDocuments.size,
            pendingSignatureCount = unfiledDocuments.count { it.requiresSignature && !it.isSignedCopy },
            isPinned = false,
            hasReminder = unfiledHasReminder,
            createdAt = Long.MIN_VALUE,
            latestDocumentCreatedAt = unfiledDocuments.maxOfOrNull { it.createdAtMillis }
        )

        val customFolders = folders
            .map { folder ->
                val folderDocuments = documentsByFolderId[folder.id].orEmpty()
                FolderHubItemUiModel(
                    kind = FolderHubItemKind.CUSTOM_FOLDER,
                    folder = folder,
                    name = folder.name,
                    documentCount = folderDocuments.size,
                    pendingSignatureCount = folderDocuments.count { it.requiresSignature && !it.isSignedCopy },
                    isPinned = folder.isPinned,
                    hasReminder = folder.id in folderIdsWithReminders,
                    createdAt = folder.createdAt,
                    latestDocumentCreatedAt = folderDocuments.maxOfOrNull { it.createdAtMillis }
                )
            }

        return FolderHubUiModel(
            summary = summary,
            items = listOf(systemUnfiled) + customFolders
        )
    }
}
