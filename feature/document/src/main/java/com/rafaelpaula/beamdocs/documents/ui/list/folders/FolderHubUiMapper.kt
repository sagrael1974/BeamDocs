package com.rafaelpaula.beamdocs.documents.ui.list.folders

import com.rafaelpaula.beamdocs.documents.domain.model.FolderItem
import com.rafaelpaula.beamdocs.core.navigation.DocumentListFilter
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentUiModel
import com.rafaelpaula.beamdocs.documents.ui.list.QuickFilter
import com.rafaelpaula.beamdocs.documents.ui.list.applyQuickFilter
import com.rafaelpaula.beamdocs.documents.ui.reminders.DocumentReminderUiModel
import com.rafaelpaula.beamdocs.documents.ui.reminders.ReminderStatus
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class FolderHubUiModel(
    val summary: FolderHubSummaryUiModel,
    val items: List<FolderHubItemUiModel>,
    val smartCollections: List<FolderSmartCollectionUiModel>,
    val activity: List<FolderActivityUiModel>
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

data class FolderSmartCollectionUiModel(
    val id: String,
    val labelRes: Int,
    val count: Int,
    val priority: Int,
    val markType: FolderSmartCollectionMarkType,
    val target: FolderSmartCollectionTarget,
    val selected: Boolean,
    val style: FolderSmartCollectionStyle
)

enum class FolderSmartCollectionMarkType {
    Recent,
    Unfiled,
    Deadlines
}

enum class FolderSmartCollectionStyle {
    PRIMARY,
    SECONDARY
}

sealed interface FolderSmartCollectionTarget {
    data class DocumentList(val filter: DocumentListFilter) : FolderSmartCollectionTarget
    data object Reminders : FolderSmartCollectionTarget
}

data class FolderActivityUiModel(
    val id: String,
    val title: String,
    val actionRes: Int,
    val place: String,
    val timeLabel: String,
    val kind: FolderActivityKind,
    val target: FolderActivityTarget?
)

enum class FolderActivityKind {
    RECENT_DOCUMENT,
    FOLDER_CREATED,
    REMINDER
}

sealed interface FolderActivityTarget {
    data class Document(val documentId: Long) : FolderActivityTarget
    data class Folder(val folder: FolderItem) : FolderActivityTarget
    data object Reminders : FolderActivityTarget
}

object FolderHubUiMapper {
    fun map(
        documents: List<DocumentUiModel>,
        folders: List<FolderItem>,
        reminders: List<DocumentReminderUiModel>,
        unfiledName: String,
        foldersName: String,
        remindersName: String,
        nowMillis: Long = System.currentTimeMillis()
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
        val folderNamesById = folders.associate { it.id to it.name }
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
            items = listOf(systemUnfiled) + customFolders,
            smartCollections = buildSmartCollections(
                documents = documents,
                reminders = reminders,
                unfiledCount = unfiledDocuments.size,
                nowMillis = nowMillis
            ),
            activity = buildActivity(
                documents = documents,
                folders = folders,
                reminders = reminders,
                folderNamesById = folderNamesById,
                unfiledName = unfiledName,
                foldersName = foldersName,
                remindersName = remindersName
            )
        )
    }

    private fun buildSmartCollections(
        documents: List<DocumentUiModel>,
        reminders: List<DocumentReminderUiModel>,
        unfiledCount: Int,
        nowMillis: Long
    ): List<FolderSmartCollectionUiModel> {
        val primary = listOf(
            quickFilterCollection(
                id = "recent",
                labelRes = R.string.quick_filter_recent,
                count = applyQuickFilter(documents, QuickFilter.Recent, nowMillis).size,
                priority = 0,
                markType = FolderSmartCollectionMarkType.Recent,
                filter = DocumentListFilter.RECENT
            ),
            quickFilterCollection(
                id = "unfiled",
                labelRes = R.string.unfiled_documents,
                count = unfiledCount,
                priority = 2,
                markType = FolderSmartCollectionMarkType.Unfiled,
                filter = DocumentListFilter.UNASSIGNED
            )
        )
        val secondary = buildList {
            if (reminders.isNotEmpty()) {
                add(
                    FolderSmartCollectionUiModel(
                        id = "deadlines",
                        labelRes = R.string.reminders_screen_title,
                        count = reminders.size,
                        priority = 10,
                        markType = FolderSmartCollectionMarkType.Deadlines,
                        target = FolderSmartCollectionTarget.Reminders,
                        selected = false,
                        style = FolderSmartCollectionStyle.SECONDARY
                    )
                )
            }
        }
        return (primary + secondary).sortedBy { it.priority }
    }

    private fun quickFilterCollection(
        id: String,
        labelRes: Int,
        count: Int,
        priority: Int,
        markType: FolderSmartCollectionMarkType,
        filter: DocumentListFilter
    ): FolderSmartCollectionUiModel =
        FolderSmartCollectionUiModel(
            id = id,
            labelRes = labelRes,
            count = count,
            priority = priority,
            markType = markType,
            target = FolderSmartCollectionTarget.DocumentList(filter),
            selected = false,
            style = FolderSmartCollectionStyle.PRIMARY
        )

    private fun buildActivity(
        documents: List<DocumentUiModel>,
        folders: List<FolderItem>,
        reminders: List<DocumentReminderUiModel>,
        folderNamesById: Map<Long, String>,
        unfiledName: String,
        foldersName: String,
        remindersName: String
    ): List<FolderActivityUiModel> {
        val documentRows = documents
            .asSequence()
            .filter { it.listTitle.isNotBlank() && it.formattedDate.isNotBlank() }
            .sortedByDescending { it.createdAtMillis }
            .map { document ->
                val place = document.folderName
                    ?: document.folderId?.let(folderNamesById::get)
                    ?: unfiledName
                FolderActivityCandidate(
                    sortMillis = document.createdAtMillis,
                    row = FolderActivityUiModel(
                        id = "document-${document.id}",
                        title = document.listTitle,
                        actionRes = R.string.folders_activity_added_to,
                        place = place,
                        timeLabel = document.formattedDate,
                        kind = FolderActivityKind.RECENT_DOCUMENT,
                        target = FolderActivityTarget.Document(document.id)
                    )
                )
            }

        val folderRows = folders
            .asSequence()
            .filter { it.name.isNotBlank() && it.createdAt > 0L }
            .sortedByDescending { it.createdAt }
            .map { folder ->
                FolderActivityCandidate(
                    sortMillis = folder.createdAt,
                    row = FolderActivityUiModel(
                        id = "folder-${folder.id}",
                        title = folder.name,
                        actionRes = R.string.folders_activity_created_in,
                        place = foldersName,
                        timeLabel = formatActivityDate(folder.createdAt),
                        kind = FolderActivityKind.FOLDER_CREATED,
                        target = FolderActivityTarget.Folder(folder)
                    )
                )
            }

        val reminderRows = reminders
            .asSequence()
            .filter { it.status == ReminderStatus.TODAY || it.status == ReminderStatus.TOMORROW || it.status == ReminderStatus.UPCOMING }
            .filter { it.documentName.isNotBlank() && it.formattedDueDate.isNotBlank() }
            .map { reminder ->
                FolderActivityCandidate(
                    sortMillis = Long.MIN_VALUE,
                    row = FolderActivityUiModel(
                        id = "reminder-${reminder.reminderId}",
                        title = reminder.documentName,
                        actionRes = R.string.folders_activity_due_in,
                        place = remindersName,
                        timeLabel = reminder.formattedDueDate,
                        kind = FolderActivityKind.REMINDER,
                        target = FolderActivityTarget.Document(reminder.documentId)
                    )
                )
            }

        return (documentRows + folderRows + reminderRows)
            .sortedByDescending { it.sortMillis }
            .map { it.row }
            .distinctBy { it.id }
            .take(MaxActivityRows)
            .toList()
    }

    private fun formatActivityDate(millis: Long): String =
        activityDateFormatter.format(Date(millis))

    private data class FolderActivityCandidate(
        val sortMillis: Long,
        val row: FolderActivityUiModel
    )

    private const val MaxActivityRows = 3
    private val activityDateFormatter = SimpleDateFormat("d. MMM yyyy", Locale.getDefault())
}
