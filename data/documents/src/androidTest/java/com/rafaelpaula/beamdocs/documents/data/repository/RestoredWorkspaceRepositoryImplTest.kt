package com.rafaelpaula.beamdocs.documents.data.repository

import com.rafaelpaula.beamdocs.documents.domain.intelligence.DocumentType
import com.rafaelpaula.beamdocs.documents.domain.model.FolderException
import com.rafaelpaula.beamdocs.documents.domain.model.MAX_FOLDER_NAME_LENGTH
import com.rafaelpaula.beamdocs.documents.domain.naming.SuggestedNameBasis
import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.rafaelpaula.beamdocs.core.common.CoroutineDispatchers
import com.rafaelpaula.beamdocs.core.artifact.ArtifactKind
import com.rafaelpaula.beamdocs.core.artifact.ArtifactState
import com.rafaelpaula.beamdocs.documents.data.local.AppDatabase
import com.rafaelpaula.beamdocs.documents.data.local.DocumentEntity
import com.rafaelpaula.beamdocs.documents.data.local.FolderEntity
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentNameSource
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentItem
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentReminder
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentReminderOption
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentReminderSource
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentRemindersRepository
import com.rafaelpaula.beamdocs.documents.domain.model.OcrStatus
import com.rafaelpaula.beamdocs.documents.domain.naming.PrivacySafetyBand
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentsRepository
import com.rafaelpaula.beamdocs.documents.domain.repository.FoldersRepository
import com.rafaelpaula.beamdocs.documents.domain.repository.OcrArtifactWrite
import com.rafaelpaula.beamdocs.documents.domain.repository.RestoredDocumentWrite
import com.rafaelpaula.beamdocs.documents.domain.repository.RestoredFolderWrite
import com.rafaelpaula.beamdocs.documents.domain.repository.RestoredCorrectionPreferenceWrite
import com.rafaelpaula.beamdocs.documents.domain.repository.RestoredCorrectionRuleWrite
import com.rafaelpaula.beamdocs.documents.domain.repository.RestoredFolderPreferenceWrite
import com.rafaelpaula.beamdocs.documents.domain.repository.RestoredLearningWrite
import com.rafaelpaula.beamdocs.documents.domain.repository.RestoredReminderWrite
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import kotlinx.coroutines.flow.map

@RunWith(AndroidJUnit4::class)
class RestoredWorkspaceRepositoryImplTest {

    private lateinit var database: AppDatabase
    private lateinit var documentsRepository: RestoringDocumentsRepository
    private lateinit var foldersRepository: FoldersRepositoryImpl
    private lateinit var remindersRepository: DocumentRemindersRepositoryImpl
    private lateinit var repository: RestoredWorkspaceRepositoryImpl

    @Before
    fun setUp() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        database = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        // Hand-written rather than mocked: Mockito's inline mock maker cannot run on a device.
        documentsRepository = RestoringDocumentsRepository(database)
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
            learningWriter = RestoredLearningWriter(database.documentCorrectionPreferenceDao(), database.folderPreferenceDao()),
            dispatchers = testDispatchers()
        )
    }

    /**
     * BK2b: learning resolves its folder refs through the same map as the documents. A row whose
     * folder did not resolve (a blank archived name) is skipped; a non-folder rule is written with
     * its archived values and a ruleId rebuilt from the key.
     */
    @Test
    fun learningWhoseFolderDidNotResolveIsSkipped() = runBlocking {
        val learning = RestoredLearningWrite(
            correctionRules = listOf(
                RestoredCorrectionRuleWrite("INVOICE", "SYNTHETIC ISSUER", "__NONE__", "FOLDER", "folder-blank", 3, 0, 1_000L, 2_000L),
                RestoredCorrectionRuleWrite("INVOICE", "SYNTHETIC ISSUER", "__NONE__", "TITLE", "Synthetic {date}", 2, 1, 1_100L, 2_100L)
            ),
            correctionPreferences = listOf(
                RestoredCorrectionPreferenceWrite("INVOICE", "SYNTHETIC ISSUER", "__NONE__", "folder-blank", 4, 1_200L, 2_200L)
            ),
            folderPreferences = listOf(RestoredFolderPreferenceWrite("finance", "folder-blank", 5, 2_300L))
        )

        repository.saveRestoredWorkspaceAtomically(
            folders = listOf(RestoredFolderWrite(archiveRef = "folder-blank", name = "   ", isPinned = false)),
            documents = emptyList(),
            reminders = emptyList(),
            learning = learning
        )

        val rules = database.documentCorrectionPreferenceDao().getAllRulesSnapshot()
        assertEquals(listOf("INVOICE|SYNTHETIC ISSUER|__NONE__|TITLE|Synthetic {date}"), rules.map { it.ruleId })
        assertEquals(listOf(2, 1), rules.single().let { listOf(it.positiveCount, it.negativeCount) })
        assertEquals(listOf(1_100L, 2_100L), rules.single().let { listOf(it.createdAt, it.lastUsedAt) })
        assertTrue(database.documentCorrectionPreferenceDao().getAllPreferencesSnapshot().isEmpty())
        assertTrue(database.folderPreferenceDao().getAllSnapshot().isEmpty())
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
                    fileRef = PDF_REF,
                    thumbnailRef = null,
                    pageCount = 1,
                    nameSource = DocumentNameSource.USER,
                    requiresSignature = false,
                    sourceType = "restore",
                    manualType = null,
                    folderRef = "folder-1",
                    isFavorite = true
                )
            ),
            reminders = listOf(
                RestoredReminderWrite(
                    documentRef = "document-1",
                    title = "Pay invoice",
                    dueDate = "2030-01-01",
                    reminderTime = "18:45",
                    reminderOption = DocumentReminderOption.SAME_DAY,
                    source = DocumentReminderSource.OCR_SUGGESTED,
                    createdAt = 10L,
                    updatedAt = 10L
                )
            ),
            learning = RestoredLearningWrite.NONE
        )

        val folder = database.folderDao().findFolderById(existingFolderId)
        val document = database.documentsDao().getById(result.documentIds.single())
        val reminder = database.documentReminderDao().getCommittedSnapshot().single()

        assertEquals("Faktury", folder?.name)
        assertFalse(folder?.isPinned == true)
        assertEquals(existingFolderId, document?.folderId)
        assertTrue(document?.isFavorite == true)
        assertEquals(document?.id, reminder.documentId)
        assertEquals("18:45", reminder.reminderTime)
        assertTrue(reminder.reminderId.isNotBlank())
    }

    @Test
    fun restoreKeepsOneReminderPerDocumentUsingTheMigrationOrder() = runBlocking {
        val result = repository.saveRestoredWorkspaceAtomically(
            folders = emptyList(),
            documents = listOf(
                restoredDocument(archiveRef = "document-1", fileName = "invoice.pdf"),
                restoredDocument(archiveRef = "document-2", fileName = "contract.pdf")
            ),
            reminders = listOf(
                // Document 1 is decided by the due date, document 2 ties on it and is settled by
                // createdAt - the order the 27 to 28 migration uses.
                restoredReminder("document-1", dueDate = "2030-02-01", createdAt = 10L),
                restoredReminder("document-1", dueDate = "2030-01-01", createdAt = 90L),
                restoredReminder("document-2", dueDate = "2030-03-01", createdAt = 200L),
                restoredReminder("document-2", dueDate = "2030-03-01", createdAt = 100L)
            ),
            learning = RestoredLearningWrite.NONE
        )

        val documentOne = result.documentIdsByArchiveRef.getValue("document-1")
        val documentTwo = result.documentIdsByArchiveRef.getValue("document-2")
        val remindersOne = database.documentReminderDao().getByDocumentId(documentOne)
        val remindersTwo = database.documentReminderDao().getByDocumentId(documentTwo)

        assertEquals(1, remindersOne.size)
        assertEquals("2030-01-01", remindersOne.single().dueDate)
        assertEquals(1, remindersTwo.size)
        assertEquals(100L, remindersTwo.single().createdAt)
        assertEquals(2, result.reminders.size)
    }

    private fun restoredDocument(archiveRef: String, fileName: String) = RestoredDocumentWrite(
        archiveRef = archiveRef,
        fileName = fileName,
        fileRef = PDF_REF,
        thumbnailRef = null,
        pageCount = 1,
        nameSource = DocumentNameSource.USER,
        requiresSignature = false,
        sourceType = "restore",
        manualType = null,
        folderRef = null,
        isFavorite = false
    )

    private fun restoredReminder(
        documentRef: String,
        dueDate: String,
        createdAt: Long
    ) = RestoredReminderWrite(
        documentRef = documentRef,
        title = "Due",
        dueDate = dueDate,
        reminderTime = null,
        reminderOption = DocumentReminderOption.SAME_DAY,
        source = DocumentReminderSource.MANUAL,
        createdAt = createdAt,
        updatedAt = createdAt
    )

    @Test
    fun invalidFolderNameFallsBackToUnfiled() = runBlocking {
        val result = repository.saveRestoredWorkspaceAtomically(
            folders = listOf(RestoredFolderWrite("folder-1", "   ", isPinned = true)),
            documents = listOf(
                RestoredDocumentWrite(
                    archiveRef = "document-1",
                    fileName = "invoice.pdf",
                    fileRef = PDF_REF,
                    thumbnailRef = null,
                    pageCount = 1,
                    nameSource = DocumentNameSource.USER,
                    requiresSignature = false,
                    sourceType = "restore",
                    manualType = null,
                    folderRef = "folder-1"
                )
            ),
            reminders = emptyList(),
            learning = RestoredLearningWrite.NONE
        )

        val document = database.documentsDao().getById(result.documentIds.single())
        assertTrue(database.folderDao().getAllFoldersSnapshot().isEmpty())
        assertNull(document?.folderId)
    }

    @Test
    fun restoreOwnsTheRefsItWasHandedAndMintsNoRegistryRowOfItsOwn() = runBlocking {
        // S0-c4b: the document rows arrive already owning committed refs, so this transaction adds
        // no MIGRATION_PENDING row - a restored artifact never enters the migration pool.
        val result = repository.saveRestoredWorkspaceAtomically(
            folders = emptyList(),
            documents = listOf(
                RestoredDocumentWrite(
                    archiveRef = "document-1",
                    fileName = "invoice.pdf",
                    fileRef = PDF_REF,
                    thumbnailRef = THUMBNAIL_REF,
                    pageCount = 1,
                    nameSource = DocumentNameSource.USER,
                    requiresSignature = false,
                    sourceType = "restore",
                    manualType = null
                )
            ),
            reminders = emptyList(),
            learning = RestoredLearningWrite.NONE
        )

        val document = database.documentsDao().getById(result.documentIds.single())

        assertEquals(PDF_REF, document?.fileUri)
        assertEquals(THUMBNAIL_REF, document?.thumbnailUri)
        assertTrue(
            "restore must not mint a pending ref for a document that already owns one",
            database.artifactRegistryDao().inState(
                state = ArtifactState.MIGRATION_PENDING.name,
                kind = null,
                limit = 10
            ).isEmpty()
        )
    }

    @Test
    fun reminderFailureRollsBackFoldersAndDocuments() = runBlocking {
        val failingRepository = RestoredWorkspaceRepositoryImpl(
            database = database,
            documentsRepository = documentsRepository,
            foldersRepository = foldersRepository,
            remindersRepository = FailingRemindersRepository(),
            learningWriter = RestoredLearningWriter(database.documentCorrectionPreferenceDao(), database.folderPreferenceDao()),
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
                        fileRef = PDF_REF,
                        thumbnailRef = null,
                        pageCount = 1,
                        nameSource = DocumentNameSource.USER,
                        requiresSignature = false,
                        sourceType = "restore",
                        manualType = null,
                        folderRef = "folder-1"
                    )
                ),
                reminders = listOf(
                    RestoredReminderWrite(
                        documentRef = "document-1",
                        title = "Renew contract",
                        dueDate = "2030-01-01",
                        reminderTime = null,
                        reminderOption = DocumentReminderOption.NONE,
                        source = DocumentReminderSource.MANUAL,
                        createdAt = 10L,
                        updatedAt = 10L
                    )
                ),
                learning = RestoredLearningWrite.NONE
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

    /** Cancelled while a folder is refused: the cancellation wins over the folder fallback. */
    @Test
    fun cancellationWhileAFolderIsRefusedStopsTheRestoreBeforeItsDocuments() = runBlocking {
        lateinit var caller: Job
        val refusing = object : FoldersRepository by foldersRepository {
            override suspend fun createFolder(name: String): Long {
                caller.cancel()
                throw FolderException.FolderNameTooLong(MAX_FOLDER_NAME_LENGTH)
            }
        }
        val restore = RestoredWorkspaceRepositoryImpl(
            database = database,
            documentsRepository = documentsRepository,
            foldersRepository = refusing,
            remindersRepository = remindersRepository,
            learningWriter = RestoredLearningWriter(database.documentCorrectionPreferenceDao(), database.folderPreferenceDao()),
            dispatchers = testDispatchers()
        )

        caller = launch {
            restore.saveRestoredWorkspaceAtomically(
                folders = listOf(RestoredFolderWrite(archiveRef = "folder-1", name = "Umowy", isPinned = false)),
                documents = listOf(restoredDocument(archiveRef = "document-1", fileName = "contract.pdf")),
                reminders = emptyList(),
                learning = RestoredLearningWrite.NONE
            )
        }
        caller.join()

        assertTrue(caller.isCancelled)
        assertEquals("no document write after the cancellation", 0, documentsRepository.saveCalls)
    }

    private fun testDispatchers() = CoroutineDispatchers(
        main = Dispatchers.Unconfined,
        io = Dispatchers.Unconfined,
        default = Dispatchers.Unconfined
    )

    private companion object {
        const val PDF_REF = "dpdf:00000000-0000-4000-8000-000000000002"
        const val THUMBNAIL_REF = "dthumb:00000000-0000-4000-8000-000000000003"
    }

    /**
     * Only the one call this transaction makes is real; it inserts through the same DAO the
     * production repository uses, so the rows the restore writes are the rows Room actually holds.
     * Everything else is out of scope and says so instead of returning a silent default.
     */
    private class RestoringDocumentsRepository(
        private val database: AppDatabase
    ) : DocumentsRepository {

        var saveCalls = 0
            private set

        override suspend fun saveRestoredDocumentsAtomically(
            documents: List<RestoredDocumentWrite>
        ): List<Long> {
            saveCalls++
            return database.documentsDao().insertAllAtomically(
                documents.map { write ->
                    DocumentEntity(
                        fileName = write.fileName,
                        fileUri = write.fileRef,
                        thumbnailUri = write.thumbnailRef,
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

        override fun getDocuments(): Flow<List<DocumentItem>> = unsupported()
        override suspend fun getDocument(id: Long): DocumentItem? = unsupported()
        override fun getDocumentFlow(id: Long, resolveReadableThumbnail: Boolean): Flow<DocumentItem?> = unsupported()
        override suspend fun getReadyOcrLayoutJson(id: Long): String? = unsupported()
        override suspend fun saveDocument(
            fileName: String,
            fileUri: String,
            thumbnailUri: String?,
            pageCount: Int,
            fileSizeBytes: Long?,
            requiresSignature: Boolean,
            sourceType: String,
            isPending: Boolean
        ): Long = unsupported()
        override suspend fun renameDocumentWithNameSource(
            id: Long,
            newName: String,
            nameSource: DocumentNameSource
        ): Unit = unsupported()
        override suspend fun getExpiredPendingDraftIds(cutoffMillis: Long): List<Long> = unsupported()
        override suspend fun cleanupExpiredCaches(): Unit = unsupported()
        override suspend fun updateOcrStatus(id: Long, text: String?, status: OcrStatus): Unit = unsupported()
        override suspend fun moveDocumentsToFolder(ids: List<Long>, folderId: Long?): Unit = unsupported()
        override suspend fun updateRequiresSignature(id: Long, requiresSignature: Boolean): Unit = unsupported()
        override suspend fun updateFavorite(id: Long, isFavorite: Boolean): Unit = unsupported()
        override suspend fun getDocumentCountByFolder(folderId: Long): Int = unsupported()
        override suspend fun updateSmartMetadata(id: Long, category: String?, suggestedName: String?): Unit =
            unsupported()
        override suspend fun updateOcrSuccessWithArtifact(
            id: Long,
            text: String,
            category: String?,
            suggestedName: String?,
            analysisType: String?,
            analysisIssuer: String?,
            analysisDate: String?,
            analysisConfidence: Float?,
            analysisSignalFingerprint: String?,
            namingFinalPrivacyBand: PrivacySafetyBand?,
            namingSuppressedFieldCount: Int,
            suggestedNameBasis: SuggestedNameBasis?,
            artifact: OcrArtifactWrite
        ): Unit = unsupported()
        override suspend fun updateManualDocumentType(id: Long, documentType: DocumentType): Unit = unsupported()

        private fun unsupported(): Nothing =
            throw UnsupportedOperationException("Not used in this test")

        override fun getRecentDocuments(limit: Int): Flow<List<DocumentItem>> =
            getDocuments().map { documents -> documents.take(limit.coerceAtLeast(0)) }
        override fun getDocumentCount(): Flow<Int> = getDocuments().map { documents -> documents.size }
        override suspend fun getDocumentSnapshot(id: Long, resolveReadableThumbnail: Boolean): DocumentItem? =
            getDocument(id)
        override suspend fun resolveReadableThumbnail(thumbnailRef: String?): String? = null
        override suspend fun createDocumentWithinLimit(
            request: com.rafaelpaula.beamdocs.documents.domain.repository.DocumentCreationRequest,
            limit: com.rafaelpaula.beamdocs.documents.domain.repository.DocumentCreationLimit
        ): com.rafaelpaula.beamdocs.documents.domain.repository.DocumentCreationResult = com.rafaelpaula.beamdocs.documents.domain.repository.DocumentCreationResult.LimitReached
        override suspend fun getPendingDocumentIdForSession(pendingSessionId: String): Long? = null
        override suspend fun renameDocument(id: Long, newName: String) =
            renameDocumentWithNameSource(id, newName, DocumentNameSource.USER)
        override suspend fun commitPendingDocumentWithinLimit(
            id: Long,
            limit: com.rafaelpaula.beamdocs.documents.domain.repository.DocumentCreationLimit
        ): com.rafaelpaula.beamdocs.documents.domain.repository.DocumentCreationResult = com.rafaelpaula.beamdocs.documents.domain.repository.DocumentCreationResult.NotFound
    }

    private class FailingRemindersRepository : DocumentRemindersRepository {
        override fun observeCommittedReminders(): Flow<List<DocumentReminder>> = emptyFlow()

        override suspend fun getCommittedReminders(): List<DocumentReminder> = emptyList()

        override fun observeDocumentReminders(documentId: Long): Flow<List<DocumentReminder>> = emptyFlow()

        override suspend fun getDocumentReminders(documentId: Long): List<DocumentReminder> = emptyList()

        override suspend fun getReminder(reminderId: String): DocumentReminder? = null

        override suspend fun upsertReminder(reminder: DocumentReminder): List<String> {
            error("Reminder write failed")
        }

        override suspend fun commitPendingReminders(documentId: Long) = Unit

        override suspend fun deleteReminder(reminderId: String) = Unit
    }
}
