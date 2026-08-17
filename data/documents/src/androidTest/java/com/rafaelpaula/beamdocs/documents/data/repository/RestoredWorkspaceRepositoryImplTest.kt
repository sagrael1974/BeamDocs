package com.rafaelpaula.beamdocs.documents.data.repository

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.rafaelpaula.beamdocs.core.common.CoroutineDispatchers
import com.rafaelpaula.beamdocs.core.artifact.ArtifactId
import com.rafaelpaula.beamdocs.core.artifact.ArtifactIdFactory
import com.rafaelpaula.beamdocs.core.artifact.ArtifactKind
import com.rafaelpaula.beamdocs.core.artifact.ArtifactOwnerType
import com.rafaelpaula.beamdocs.core.artifact.RandomArtifactIdFactory
import com.rafaelpaula.beamdocs.core.artifact.ArtifactState
import com.rafaelpaula.beamdocs.documents.data.local.AppDatabase
import com.rafaelpaula.beamdocs.documents.data.local.DocumentEntity
import com.rafaelpaula.beamdocs.documents.data.local.FolderEntity
import com.rafaelpaula.beamdocs.documents.data.local.artifact.ArtifactRegistryEntity
import com.rafaelpaula.beamdocs.documents.data.local.artifact.RestoredArtifactRegistryWriter
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentReminder
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentReminderOption
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentReminderSource
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentRemindersRepository
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentsRepository
import com.rafaelpaula.beamdocs.documents.domain.repository.RestoredDocumentWrite
import com.rafaelpaula.beamdocs.documents.domain.repository.RestoredFolderWrite
import com.rafaelpaula.beamdocs.documents.domain.repository.RestoredReminderWrite
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.any
import org.mockito.kotlin.mock
import org.mockito.kotlin.doAnswer
import org.mockito.kotlin.stub

@RunWith(AndroidJUnit4::class)
class RestoredWorkspaceRepositoryImplTest {

    private lateinit var database: AppDatabase
    private lateinit var documentsRepository: DocumentsRepository
    private lateinit var foldersRepository: FoldersRepositoryImpl
    private lateinit var remindersRepository: DocumentRemindersRepositoryImpl
    private lateinit var repository: RestoredWorkspaceRepositoryImpl

    @Before
    fun setUp() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        database = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        documentsRepository = mock()
        documentsRepository.stub {
            onBlocking { saveRestoredDocumentsAtomically(any()) } doAnswer { invocation ->
                val writes = invocation.getArgument<List<RestoredDocumentWrite>>(0)
                runBlocking {
                    database.documentsDao().insertAllAtomically(
                        writes.map { write ->
                            DocumentEntity(
                                fileName = write.fileName,
                                fileUri = write.fileUri,
                                thumbnailUri = write.thumbnailUri,
                                createdAt = write.createdAt,
                                pageCount = write.pageCount,
                                fileSizeBytes = write.fileSizeBytes,
                                folderId = write.folderId,
                                sourceType = write.sourceType,
                                isFavorite = write.isFavorite,
                                isPending = write.isPending
                            )
                        }
                    )
                }
            }
        }
        foldersRepository = FoldersRepositoryImpl(
            folderDao = database.folderDao(),
            folderPreferenceDao = database.folderPreferenceDao(),
            documentsDao = database.documentsDao(),
            database = database
        )
        remindersRepository = DocumentRemindersRepositoryImpl(database.documentReminderDao())
        repository = RestoredWorkspaceRepositoryImpl(
            database = database,
            documentsRepository = documentsRepository,
            foldersRepository = foldersRepository,
            remindersRepository = remindersRepository,
            restoredArtifactRegistryWriter = restoredArtifactRegistryWriter(),
            dispatchers = testDispatchers()
        )
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun restoreMergesFoldersPreservesExistingPinAndWritesReminderAtomically() = runBlocking {
        val existingFolderId = database.folderDao().insertFolder(
            FolderEntity(name = "Faktury", isPinned = false)
        )

        val result = repository.saveRestoredWorkspaceAtomically(
            folders = listOf(
                RestoredFolderWrite(
                    archiveRef = "folder-1",
                    name = "  faktury   ",
                    isPinned = true
                )
            ),
            documents = listOf(
                RestoredDocumentWrite(
                    archiveRef = "document-1",
                    fileName = "invoice.pdf",
                    fileUri = "secure/invoice.pdf",
                    thumbnailUri = null,
                    pageCount = 1,
                    sourceType = "restore",
                    folderRef = "folder-1",
                    isFavorite = true
                )
            ),
            reminders = listOf(
                RestoredReminderWrite(
                    documentRef = "document-1",
                    title = "Pay invoice",
                    dueDate = "2030-01-01",
                    reminderOption = DocumentReminderOption.SAME_DAY,
                    source = DocumentReminderSource.OCR_SUGGESTED,
                    createdAt = 10L,
                    updatedAt = 10L
                )
            )
        )

        val folder = database.folderDao().findFolderById(existingFolderId)
        val document = database.documentsDao().getById(result.documentIds.single())
        val reminder = database.documentReminderDao().getCommittedSnapshot().single()

        assertEquals("Faktury", folder?.name)
        assertFalse(folder?.isPinned == true)
        assertEquals(existingFolderId, document?.folderId)
        assertTrue(document?.isFavorite == true)
        assertEquals(document?.id, reminder.documentId)
        assertNotEquals("archive-reminder-id", reminder.reminderId)
    }

    @Test
    fun invalidFolderNameFallsBackToUnfiled() = runBlocking {
        val result = repository.saveRestoredWorkspaceAtomically(
            folders = listOf(RestoredFolderWrite("folder-1", "   ", isPinned = true)),
            documents = listOf(
                RestoredDocumentWrite(
                    archiveRef = "document-1",
                    fileName = "invoice.pdf",
                    fileUri = "secure/invoice.pdf",
                    thumbnailUri = null,
                    pageCount = 1,
                    sourceType = "restore",
                    folderRef = "folder-1"
                )
            ),
            reminders = emptyList()
        )

        val document = database.documentsDao().getById(result.documentIds.single())
        assertTrue(database.folderDao().getAllFoldersSnapshot().isEmpty())
        assertNull(document?.folderId)
    }

    @Test
    fun restoreMintsPendingRefsAndNeverRevivesDeletedIdentity() = runBlocking {
        val deletedId = "00000000-0000-4000-8000-000000000001"
        val restoredPdfId = "00000000-0000-4000-8000-000000000002"
        val restoredThumbnailId = "00000000-0000-4000-8000-000000000003"
        database.artifactRegistryDao().insert(
            ArtifactRegistryEntity(
                artifactId = deletedId,
                kind = ArtifactKind.DOCUMENT_PDF.token,
                state = ArtifactState.DELETED.name,
                updatedAt = 1L
            )
        )
        val repository = repositoryWithArtifactIds(deletedId, restoredPdfId, restoredThumbnailId)

        val result = repository.saveRestoredWorkspaceAtomically(
            folders = emptyList(),
            documents = listOf(
                RestoredDocumentWrite(
                    archiveRef = "document-1",
                    fileName = "invoice.pdf",
                    fileUri = "secure/invoice.bdpdf",
                    thumbnailUri = "secure/invoice.bdthumb",
                    pageCount = 1,
                    sourceType = "restore"
                )
            ),
            reminders = emptyList()
        )

        val documentId = result.documentIds.single()
        val pdfRef = database.artifactRegistryDao().getByOwner(
            ArtifactOwnerType.DOCUMENT_PDF.name,
            documentId.toString()
        )
        val thumbnailRef = database.artifactRegistryDao().getByOwner(
            ArtifactOwnerType.DOCUMENT_THUMBNAIL.name,
            documentId.toString()
        )
        val deleted = database.artifactRegistryDao().getById(deletedId)

        assertEquals(ArtifactState.DELETED.name, deleted?.state)
        assertEquals(restoredPdfId, pdfRef?.artifactId)
        assertEquals(ArtifactState.MIGRATION_PENDING.name, pdfRef?.state)
        assertEquals(restoredThumbnailId, thumbnailRef?.artifactId)
        assertEquals(ArtifactState.MIGRATION_PENDING.name, thumbnailRef?.state)
    }

    @Test
    fun reminderFailureRollsBackFoldersAndDocuments() = runBlocking {
        val failingRepository = RestoredWorkspaceRepositoryImpl(
            database = database,
            documentsRepository = documentsRepository,
            foldersRepository = foldersRepository,
            remindersRepository = FailingRemindersRepository(),
            restoredArtifactRegistryWriter = restoredArtifactRegistryWriter(),
            dispatchers = testDispatchers()
        )

        var failure: Throwable? = null
        try {
            failingRepository.saveRestoredWorkspaceAtomically(
                folders = listOf(RestoredFolderWrite("folder-1", "Contracts", isPinned = true)),
                documents = listOf(
                    RestoredDocumentWrite(
                        archiveRef = "document-1",
                        fileName = "contract.pdf",
                        fileUri = "secure/contract.pdf",
                        thumbnailUri = null,
                        pageCount = 1,
                        sourceType = "restore",
                        folderRef = "folder-1"
                    )
                ),
                reminders = listOf(
                    RestoredReminderWrite(
                        documentRef = "document-1",
                        title = "Renew contract",
                        dueDate = "2030-01-01",
                        reminderOption = DocumentReminderOption.NONE,
                        source = DocumentReminderSource.MANUAL,
                        createdAt = 10L,
                        updatedAt = 10L
                    )
                )
            )
        } catch (error: Throwable) {
            failure = error
        }

        assertTrue(failure is IllegalStateException)
        assertTrue(database.folderDao().getAllFoldersSnapshot().isEmpty())
        assertTrue(database.documentsDao().getAllSnapshot().isEmpty())
        assertTrue(database.documentReminderDao().getCommittedSnapshot().isEmpty())
        assertTrue(database.artifactRegistryDao().inState(
            state = ArtifactState.MIGRATION_PENDING.name,
            kind = null,
            limit = 10
        ).isEmpty())
    }

    private fun repositoryWithArtifactIds(vararg ids: String): RestoredWorkspaceRepositoryImpl {
        val iterator = ids.iterator()
        return RestoredWorkspaceRepositoryImpl(
            database = database,
            documentsRepository = documentsRepository,
            foldersRepository = foldersRepository,
            remindersRepository = remindersRepository,
            restoredArtifactRegistryWriter = restoredArtifactRegistryWriter(
                artifactIdFactory = ArtifactIdFactory { ArtifactId(iterator.next()) },
                nowMillis = { 10L }
            ),
            dispatchers = testDispatchers()
        )
    }

    private fun restoredArtifactRegistryWriter(
        artifactIdFactory: ArtifactIdFactory = RandomArtifactIdFactory,
        nowMillis: () -> Long = System::currentTimeMillis
    ) = RestoredArtifactRegistryWriter(
        artifactRegistryDao = database.artifactRegistryDao(),
        artifactIdFactory = artifactIdFactory,
        nowMillis = nowMillis
    )

    private fun testDispatchers() = CoroutineDispatchers(
        main = Dispatchers.Unconfined,
        io = Dispatchers.Unconfined,
        default = Dispatchers.Unconfined
    )

    private class FailingRemindersRepository : DocumentRemindersRepository {
        override fun observeCommittedReminders(): Flow<List<DocumentReminder>> = emptyFlow()

        override fun observeDocumentReminders(documentId: Long): Flow<List<DocumentReminder>> = emptyFlow()

        override suspend fun getDocumentReminders(documentId: Long): List<DocumentReminder> = emptyList()

        override suspend fun getReminder(reminderId: String): DocumentReminder? = null

        override suspend fun upsertReminder(reminder: DocumentReminder) {
            error("Reminder write failed")
        }

        override suspend fun commitPendingReminders(documentId: Long) = Unit

        override suspend fun deleteReminder(reminderId: String) = Unit
    }
}
