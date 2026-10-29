package com.rafaelpaula.beamdocs.backup

import com.rafaelpaula.beamdocs.documents.data.local.artifact.DocumentPdfSelector
import com.rafaelpaula.beamdocs.documents.domain.usecase.EnqueueDocumentOcrUseCase

import android.content.ContentResolver
import android.content.Context
import android.content.ContextWrapper
import android.graphics.Color
import android.graphics.pdf.PdfDocument
import android.net.Uri
import androidx.core.content.FileProvider
import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.rafaelpaula.beamdocs.backup.data.BackupDocumentChild
import com.rafaelpaula.beamdocs.backup.data.BackupDocumentTree
import com.rafaelpaula.beamdocs.backup.data.BdbakDestinationWriter
import com.rafaelpaula.beamdocs.backup.data.RestoreFollowUpScheduler
import com.rafaelpaula.beamdocs.backup.data.usecase.CommitBdbakRestoreUseCase
import com.rafaelpaula.beamdocs.backup.data.usecase.RunEncryptedBackupUseCase
import com.rafaelpaula.beamdocs.backup.data.usecase.RunEncryptedRestoreUseCase
import com.rafaelpaula.beamdocs.backup.domain.AutoBackupScheduler
import com.rafaelpaula.beamdocs.backup.domain.BackupWorkspaceSnapshot
import com.rafaelpaula.beamdocs.backup.domain.EncryptedBackupResult
import com.rafaelpaula.beamdocs.backup.domain.EncryptedRestoreResult
import com.rafaelpaula.beamdocs.backup.domain.EnqueueAutoBackupCatchUpUseCase
import com.rafaelpaula.beamdocs.backup.domain.WipeablePassword
import com.rafaelpaula.beamdocs.core.artifact.ArtifactKind
import com.rafaelpaula.beamdocs.core.artifact.ArtifactRefCodec
import com.rafaelpaula.beamdocs.core.common.CoroutineDispatchers
import com.rafaelpaula.beamdocs.core.file.AndroidKeystoreDocumentEncryptionKeyProvider
import com.rafaelpaula.beamdocs.core.file.DocumentEnvelopeCipher
import com.rafaelpaula.beamdocs.core.file.EncryptedDocumentPayloadStore
import com.rafaelpaula.beamdocs.documents.data.artifact.DocumentRevisionReader
import com.rafaelpaula.beamdocs.core.file.EncryptedSecureDocumentStore
import com.rafaelpaula.beamdocs.core.file.PdfFileManager
import com.rafaelpaula.beamdocs.core.file.ReadablePdfPurpose
import com.rafaelpaula.beamdocs.core.preferences.BackupSettings
import com.rafaelpaula.beamdocs.core.preferences.SettingsRepository
import com.rafaelpaula.beamdocs.core.preferences.ThemeMode
import com.rafaelpaula.beamdocs.core.privacy.OperationalUri
import com.rafaelpaula.beamdocs.core.privacy.PrivacyLogger
import com.rafaelpaula.beamdocs.documents.data.artifact.DocumentArtifactCommitter
import com.rafaelpaula.beamdocs.documents.data.artifact.DocumentDeleter
import com.rafaelpaula.beamdocs.documents.data.local.AppDatabase
import com.rafaelpaula.beamdocs.documents.data.local.DocumentEntity
import com.rafaelpaula.beamdocs.documents.data.local.artifact.ArtifactCommitJournalRecovery
import com.rafaelpaula.beamdocs.documents.data.local.artifact.ArtifactReadPathResolver
import com.rafaelpaula.beamdocs.documents.data.local.artifact.ArtifactStoragePathResolver
import com.rafaelpaula.beamdocs.documents.data.local.artifact.DocumentArtifactPaths
import com.rafaelpaula.beamdocs.documents.data.local.artifact.DocumentArtifactRefs
import com.rafaelpaula.beamdocs.documents.data.local.artifact.LegacyArtifactLocatorResolver
import com.rafaelpaula.beamdocs.documents.data.local.artifact.RoomArtifactCommitJournalStore
import com.rafaelpaula.beamdocs.documents.data.local.artifact.RoomArtifactCommitStore
import com.rafaelpaula.beamdocs.documents.data.local.artifact.RoomArtifactRegistry
import com.rafaelpaula.beamdocs.documents.data.repository.BackupSnapshotRepositoryImpl
import com.rafaelpaula.beamdocs.documents.data.repository.DocumentRemindersRepositoryImpl
import com.rafaelpaula.beamdocs.documents.data.repository.DocumentsRepositoryImpl
import com.rafaelpaula.beamdocs.documents.data.repository.FoldersRepositoryImpl
import com.rafaelpaula.beamdocs.documents.data.repository.RestoredWorkspaceRepositoryImpl
import com.rafaelpaula.beamdocs.documents.domain.migration.ArtifactMaterializationScheduler
import com.rafaelpaula.beamdocs.documents.domain.naming.DocumentNamingMode
import com.rafaelpaula.beamdocs.documents.domain.ocr.OcrScheduler
import com.rafaelpaula.beamdocs.documents.domain.reminders.ReminderScheduler
import java.io.File
import java.io.OutputStream
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Device-level backup proof. The destination is a real MediaStore URI, while the isolated source
 * and target contexts prevent the test from reading or modifying a developer's application data.
 */
@RunWith(AndroidJUnit4::class)
class EncryptedBackupRestoreDeviceE2eTest {

    private lateinit var appContext: Context
    private lateinit var testRoot: File
    private lateinit var sourceContext: Context
    private lateinit var restoreContext: Context
    private lateinit var destinationTree: ContentResolverBackupDocumentTree
    private val openDatabases = mutableListOf<AppDatabase>()

    @Before
    fun setUp() {
        appContext = InstrumentationRegistry.getInstrumentation().targetContext
        testRoot = File(appContext.filesDir, "qa-bdbak-e2e-${UUID.randomUUID()}").also(File::mkdirs)
        sourceContext = IsolatedStorageContext(appContext, File(testRoot, "source"))
        restoreContext = IsolatedStorageContext(appContext, File(testRoot, "restore"))
        destinationTree = ContentResolverBackupDocumentTree(appContext)
    }

    @After
    fun tearDown() {
        openDatabases.forEach { database -> runCatching(database::close) }
        openDatabases.clear()
        if (::destinationTree.isInitialized) destinationTree.deleteAll()
        if (::testRoot.isInitialized) testRoot.deleteRecursively()
    }

    @Test
    fun encryptedBackupToContentResolverUriRestoresCleanWorkspaceWithoutPlaintextResidue() = runBlocking {
        val sourceDatabase = database(sourceContext)
        val sourceStore = secureStore(sourceContext)
        val originalBytes = onePagePdf(File(sourceContext.filesDir, "synthetic.pdf"))
        val encryptedSource = requireNotNull(sourceStore.securePdf(File(sourceContext.filesDir, "synthetic.pdf").absolutePath))
        sourceDatabase.documentsDao().insert(
            DocumentEntity(
                fileName = DOCUMENT_NAME,
                fileUri = encryptedSource,
                thumbnailUri = null,
                createdAt = CREATED_AT,
                pageCount = 1,
                fileSizeBytes = originalBytes.size.toLong(),
                isFavorite = true
            )
        )

        val pdfAccess = pdfAccess(sourceDatabase, sourceStore)
        val backup = RunEncryptedBackupUseCase(
            context = sourceContext,
            backupSnapshotRepository = BackupSnapshotRepositoryImpl(
                database = sourceDatabase,
                documentsDao = sourceDatabase.documentsDao(),
                folderDao = sourceDatabase.folderDao(),
                reminderDao = sourceDatabase.documentReminderDao(),
                pdfSelector = pdfAccess.first,
                artifactPaths = pdfAccess.second,
                dispatchers = dispatchers
            ),
            destinationWriter = BdbakDestinationWriter(destinationTree),
            documentStore = sourceStore,
            revisionAssets = revisionAssets(sourceDatabase, sourceStore, pdfAccess.first)
        )

        val backedUp = backup(
            treeUri = OperationalUri.from(destinationTree.treeUri),
            password = WipeablePassword.from(PASSWORD.toCharArray())
        )

        assertEquals(EncryptedBackupResult(exported = 1, skipped = 0, error = null), backedUp)
        val archiveUri = requireNotNull(destinationTree.finishedArchiveUri)
        assertEquals("content", archiveUri.scheme)
        assertTrue("archive must be readable through ContentResolver", appContext.contentResolver.openInputStream(archiveUri)?.use { it.read() } != null)
        assertFalse("the archive must be promoted from .part", destinationTree.displayNameOf(archiveUri).endsWith(".part"))
        assertFalse("source plaintext is removed after envelope encryption", File(sourceContext.filesDir, "synthetic.pdf").exists())

        val restoreDatabase = database(restoreContext)
        val restoreStore = secureStore(restoreContext)
        val restoredDocuments = documentsRepository(restoreDatabase, restoreStore)
        val commit = CommitBdbakRestoreUseCase(
            documentsRepository = restoredDocuments,
            restoredWorkspaceRepository = RestoredWorkspaceRepositoryImpl(
                database = restoreDatabase,
                documentsRepository = restoredDocuments,
                foldersRepository = FoldersRepositoryImpl(
                    folderDao = restoreDatabase.folderDao(),
                    folderPreferenceDao = restoreDatabase.folderPreferenceDao(),
                    documentsDao = restoreDatabase.documentsDao(),
                    database = restoreDatabase
                ),
                remindersRepository = DocumentRemindersRepositoryImpl(restoreDatabase.documentReminderDao()),
                dispatchers = dispatchers
            ),
            documentStore = restoreStore,
            committer = committer(restoreDatabase, restoreStore),
            followUps = followUps(restoredDocuments),
            payloads = payloads(restoreStore)
        )
        val restored = RunEncryptedRestoreUseCase(restoreContext, commit)(
            source = OperationalUri.from(archiveUri),
            password = WipeablePassword.from(PASSWORD.toCharArray())
        )

        assertEquals(EncryptedRestoreResult(restored = 1, failed = 0, error = null), restored)
        val row = restoreDatabase.documentsDao().getAllSnapshot().single()
        assertEquals(DOCUMENT_NAME, row.fileName)
        assertEquals(CREATED_AT, row.createdAt)
        assertTrue(row.isFavorite)
        val ref = requireNotNull(ArtifactRefCodec.decodeOrNull(row.fileUri, ArtifactKind.DOCUMENT_PDF))
        val storageKey = requireNotNull(restoreDatabase.artifactRegistryDao().getById(ref.id.value)?.storageKey)
        val encryptedRestored = requireNotNull(restoreStore.artifactPath(storageKey, ArtifactKind.DOCUMENT_PDF))
        val restoredBytes = requireNotNull(
            restoreStore.withReadablePdf(encryptedRestored, ReadablePdfPurpose.VALIDATION) { it.readBytes() }
        )
        assertArrayEquals(originalBytes, restoredBytes)
        assertEquals("workspace row and artifacts commit together", 0, restoreDatabase.artifactCommitJournalDao().openCount())
        assertNull("staging is wiped on successful restore", File(restoreContext.cacheDir, "BdbakRestoreStaging").takeIf(File::exists))
        assertFalse("clean target contains no loose source PDF", File(restoreContext.filesDir, "synthetic.pdf").exists())
    }

    private fun database(context: Context): AppDatabase =
        Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
            .also(openDatabases::add)

    private fun secureStore(context: Context): EncryptedSecureDocumentStore = EncryptedSecureDocumentStore(
        context = context,
        pdfFileManager = PdfFileManager(context),
        cipher = DocumentEnvelopeCipher(AndroidKeystoreDocumentEncryptionKeyProvider())
    )

    private fun payloads(store: EncryptedSecureDocumentStore) = EncryptedDocumentPayloadStore(
        documentStore = store,
        cipher = DocumentEnvelopeCipher(AndroidKeystoreDocumentEncryptionKeyProvider())
    )

    private fun revisionAssets(
        database: AppDatabase,
        store: EncryptedSecureDocumentStore,
        selector: DocumentPdfSelector
    ) = DocumentRevisionReader(
        access = selector,
        registry = RoomArtifactRegistry(database.artifactRegistryDao(), dispatchers),
        payloads = payloads(store),
        dispatchers = dispatchers
    )

    private fun pdfAccess(database: AppDatabase, store: EncryptedSecureDocumentStore): Pair<DocumentPdfSelector, DocumentArtifactPaths> {
        val registry = RoomArtifactRegistry(database.artifactRegistryDao(), dispatchers)
        val locators = LegacyArtifactLocatorResolver(registry)
        val paths = DocumentArtifactPaths(locators, ArtifactReadPathResolver(locators, ArtifactStoragePathResolver(registry, store), object : ArtifactMaterializationScheduler {
            override fun enqueue() = Unit
        }))
        return DocumentPdfSelector(database.documentsDao(), DocumentArtifactRefs(locators, registry), paths, store, dispatchers) to paths
    }
    private fun documentsRepository(
        database: AppDatabase,
        documentStore: EncryptedSecureDocumentStore
    ): DocumentsRepositoryImpl {
        val registry = RoomArtifactRegistry(database.artifactRegistryDao(), dispatchers)
        val locators = LegacyArtifactLocatorResolver(registry)
        val paths = DocumentArtifactPaths(
            locators = locators,
            readPaths = ArtifactReadPathResolver(
                locators = locators,
                materializedPaths = ArtifactStoragePathResolver(registry, documentStore),
                materialization = object : ArtifactMaterializationScheduler {
                    override fun enqueue() = Unit
                }
            )
        )
        return DocumentsRepositoryImpl(
            dao = database.documentsDao(),
            artifactDao = database.documentOcrArtifactDao(),
            documentStore = documentStore,
            artifactPaths = paths,
            pdfSelector = DocumentPdfSelector(database.documentsDao(), DocumentArtifactRefs(locators, registry), paths, documentStore, dispatchers),
            autoBackupScheduler = object : AutoBackupScheduler {
                override fun enqueueNewPdf(documentId: Long) = Unit
            },
            // Nothing in a backup or a restore deletes a document. A no-op would let a future case
            // that does reach this pass while deleting nothing, so it fails instead.
            documentDeleter = object : DocumentDeleter {
                override suspend fun delete(documentId: Long) =
                    error("Backup and restore must not delete document $documentId.")

                override suspend fun delete(documentIds: Collection<Long>) =
                    error("Backup and restore must not delete documents $documentIds.")

                override suspend fun deleteExpiredDraft(documentId: Long, cutoffMillis: Long) =
                    error("Backup and restore must not delete draft $documentId.")
            },
            dispatchers = dispatchers
        )
    }

    private fun committer(database: AppDatabase, store: EncryptedSecureDocumentStore): DocumentArtifactCommitter =
        DocumentArtifactCommitter(
            store = RoomArtifactCommitStore(
                database = database,
                registryDao = database.artifactRegistryDao(),
                journalDao = database.artifactCommitJournalDao()
            ),
            recovery = ArtifactCommitJournalRecovery(
                journal = RoomArtifactCommitJournalStore(
                    database = database,
                    journalDao = database.artifactCommitJournalDao(),
                    registryDao = database.artifactRegistryDao(),
                    ownerReferences = database.artifactOwnerReferenceDao()
                ),
                documentStore = store,
                dispatchers = dispatchers
            ),
            documentStore = store,
            dispatchers = dispatchers
        )

    private fun followUps(documents: DocumentsRepositoryImpl): RestoreFollowUpScheduler =
        RestoreFollowUpScheduler(
            enqueueDocumentOcr = EnqueueDocumentOcrUseCase(
                documentsRepository = documents,
                ocrScheduler = object : OcrScheduler {
                    override fun enqueue(documentId: Long) = Unit
                    override fun cancel(documentId: Long) = Unit
                }
            ),
            reminderScheduler = object : ReminderScheduler {
                override fun schedule(reminder: com.rafaelpaula.beamdocs.documents.domain.model.DocumentReminder) = Unit
                override fun cancel(reminderId: String) = Unit
            },
            enqueueAutoBackupCatchUp = EnqueueAutoBackupCatchUpUseCase(
                documentsRepository = documents,
                autoBackupScheduler = object : AutoBackupScheduler {
                    override fun enqueueNewPdf(documentId: Long) = Unit
                }
            ),
            settingsRepository = DisabledSettingsRepository,
            privacyLogger = PrivacyLogger()
        )

    private fun onePagePdf(target: File): ByteArray {
        val document = PdfDocument()
        val page = document.startPage(PdfDocument.PageInfo.Builder(595, 842, 1).create())
        page.canvas.drawColor(Color.WHITE)
        document.finishPage(page)
        target.outputStream().use(document::writeTo)
        document.close()
        return target.readBytes()
    }

    private class IsolatedStorageContext(base: Context, private val root: File) : ContextWrapper(base) {
        override fun getFilesDir(): File = File(root, "files").also(File::mkdirs)
        override fun getCacheDir(): File = File(root, "cache").also(File::mkdirs)
    }

    /** A true content-URI archive target used only by this device test. */
    private class ContentResolverBackupDocumentTree(
        private val context: Context
    ) : BackupDocumentTree {
        private val resolver: ContentResolver = context.contentResolver
        val treeUri: Uri = Uri.parse("content://beamdocs.test.backup/tree/root")
        private val root = File(context.filesDir, "Documents/BeamDocsQa-${UUID.randomUUID()}").also(File::mkdirs)
        private val documents = linkedMapOf<Uri, BackupDocumentChild>()
        private val files = linkedMapOf<Uri, File>()
        var finishedArchiveUri: Uri? = null
            private set

        override fun hasPersistedWritePermission(treeUri: Uri): Boolean = treeUri == this.treeUri
        override fun rootDocumentUri(treeUri: Uri): Uri? = treeUri.takeIf { it == this.treeUri }
        override fun findChild(parentUri: Uri, displayName: String, mimeType: String): Uri? =
            documents.values.firstOrNull { it.displayName == displayName && it.mimeType == mimeType }?.uri
        override fun listChildren(parentUri: Uri): List<BackupDocumentChild> = documents.values.toList()

        override fun createDocument(parentUri: Uri, mimeType: String, displayName: String): Uri? {
            val file = File(root, displayName)
            if (!file.createNewFile()) return null
            val uri = uriFor(file)
            documents[uri] = BackupDocumentChild(uri, displayName, mimeType)
            files[uri] = file
            return uri
        }

        override fun renameDocument(uri: Uri, displayName: String): Uri? {
            val file = files[uri] ?: return null
            val renamed = File(root, displayName)
            if (!file.renameTo(renamed)) return null
            val child = documents[uri] ?: return null
            val renamedUri = uriFor(renamed)
            documents.remove(uri)
            files.remove(uri)
            documents[renamedUri] = child.copy(uri = renamedUri, displayName = displayName)
            files[renamedUri] = renamed
            if (!displayName.endsWith(".part")) finishedArchiveUri = renamedUri
            return renamedUri
        }

        override fun openOutputStream(uri: Uri, mode: String): OutputStream? = resolver.openOutputStream(uri, mode)
        override fun queryDisplayName(uri: Uri): String? = documents[uri]?.displayName
        override fun querySize(uri: Uri): Long? = files[uri]?.length()

        override fun deleteDocument(uri: Uri) {
            files.remove(uri)?.delete()
            documents.remove(uri)
        }

        fun displayNameOf(uri: Uri): String = requireNotNull(documents[uri]?.displayName)
        fun deleteAll() {
            documents.keys.toList().forEach(::deleteDocument)
            root.deleteRecursively()
        }

        private fun uriFor(file: File): Uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.provider",
            file
        )
    }

    private object DisabledSettingsRepository : SettingsRepository {
        override val languageFlow: Flow<String> = flowOf("en")
        override val isProUnlockedFlow: Flow<Boolean> = flowOf(false)
        override val themeModeFlow: Flow<ThemeMode> = flowOf(ThemeMode.SYSTEM)
        override val documentNamingModeFlow: Flow<DocumentNamingMode> = flowOf(DocumentNamingMode.PRIVATE)
        override val appLockEnabledFlow: Flow<Boolean> = flowOf(false)
        override val screenshotsAllowedFlow: Flow<Boolean> = flowOf(false)
        override val hasSeenWelcomeValueFlow: Flow<Boolean> = flowOf(true)
        override val backupSettingsFlow: Flow<BackupSettings> = flowOf(BackupSettings())
        override val analyticsEnabledFlow: Flow<Boolean> = flowOf(false)
        override val reminderPermissionPromptedFlow: Flow<Boolean> = flowOf(false)
        override suspend fun setLanguage(language: String) = Unit
        override suspend fun setThemeMode(mode: ThemeMode) = Unit
        override suspend fun setDocumentNamingMode(mode: DocumentNamingMode) = Unit
        override suspend fun setAppLockEnabled(enabled: Boolean) = Unit
        override suspend fun setScreenshotsAllowed(enabled: Boolean) = Unit
        override suspend fun markWelcomeValueSeen() = Unit
        override suspend fun saveBackupFolder(uri: OperationalUri, persistableFlags: Int, folderDisplayName: String?, releasePreviousPermission: Boolean) = Unit
        override suspend fun setAutoBackupEnabled(enabled: Boolean) = Unit
        override suspend fun updateBackupFolderAccessState(state: com.rafaelpaula.beamdocs.core.preferences.BackupFolderAccessState) = Unit
        override suspend fun updateBackupOutcome(outcome: com.rafaelpaula.beamdocs.core.preferences.BackupLastOutcomeState, exportedCount: Int, skippedCount: Int, failedCount: Int, errorType: String?, initialFullBackupCompleted: Boolean) = Unit
        override suspend fun updateEncryptedBackupOutcome(outcome: com.rafaelpaula.beamdocs.core.preferences.BackupLastOutcomeState, exportedCount: Int, skippedCount: Int, errorType: String?) = Unit
        override suspend fun setAnalyticsEnabled(enabled: Boolean) = Unit
        override suspend fun markReminderPermissionPrompted() = Unit
    }

    private companion object {
        val dispatchers = CoroutineDispatchers(Dispatchers.IO, Dispatchers.IO, Dispatchers.IO)
        const val PASSWORD = "test-password"
        const val DOCUMENT_NAME = "Quarterly report.pdf"
        const val CREATED_AT = 1_725_000_000_000L
    }
}
