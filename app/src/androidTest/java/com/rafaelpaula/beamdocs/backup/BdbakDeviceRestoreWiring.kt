package com.rafaelpaula.beamdocs.backup

import android.content.Context
import android.content.ContextWrapper
import androidx.room.Room
import androidx.work.WorkManager
import com.rafaelpaula.beamdocs.backup.data.AndroidSavedSignatureImageDecoder
import com.rafaelpaula.beamdocs.backup.data.AutoRestoreFollowUp
import com.rafaelpaula.beamdocs.backup.data.DataBackupRepository
import com.rafaelpaula.beamdocs.backup.data.EncryptedBackupRequestRegistry
import com.rafaelpaula.beamdocs.backup.data.ExternalPdfBackupReader
import com.rafaelpaula.beamdocs.backup.data.ExternalPdfBackupWriter
import com.rafaelpaula.beamdocs.backup.data.SafBackupFolderAccess
import com.rafaelpaula.beamdocs.backup.data.BdbakSavedSignatureAccess
import com.rafaelpaula.beamdocs.backup.data.RestoreFollowUpScheduler
import com.rafaelpaula.beamdocs.backup.data.RestoreStagingRuns
import com.rafaelpaula.beamdocs.backup.data.usecase.CommitBdbakRestoreUseCase
import com.rafaelpaula.beamdocs.backup.data.usecase.PreviewAutoRestoreUseCase
import com.rafaelpaula.beamdocs.backup.data.usecase.RunAutoRestoreUseCase
import com.rafaelpaula.beamdocs.backup.data.usecase.RunManualBackupUseCase
import com.rafaelpaula.beamdocs.backup.data.usecase.RunEncryptedRestoreUseCase
import com.rafaelpaula.beamdocs.backup.domain.AutoBackupScheduler
import com.rafaelpaula.beamdocs.backup.domain.EnqueueAutoBackupCatchUpUseCase
import com.rafaelpaula.beamdocs.core.artifact.ArtifactKind
import com.rafaelpaula.beamdocs.core.artifact.ArtifactRefCodec
import com.rafaelpaula.beamdocs.core.common.CoroutineDispatchers
import com.rafaelpaula.beamdocs.core.common.SystemDefaultZoneClock
import com.rafaelpaula.beamdocs.core.file.AndroidKeystoreDocumentEncryptionKeyProvider
import com.rafaelpaula.beamdocs.core.file.DocumentEnvelopeCipher
import com.rafaelpaula.beamdocs.core.file.EncryptedDocumentPayloadStore
import com.rafaelpaula.beamdocs.core.file.EncryptedSecureDocumentStore
import com.rafaelpaula.beamdocs.core.file.PdfFileManager
import com.rafaelpaula.beamdocs.core.file.ReadablePdfPurpose
import com.rafaelpaula.beamdocs.core.file.SecureDocumentStore
import com.rafaelpaula.beamdocs.core.settings.BackupSettings
import com.rafaelpaula.beamdocs.core.settings.SettingsRepository
import com.rafaelpaula.beamdocs.core.preferences.ThemeMode
import com.rafaelpaula.beamdocs.core.privacy.OperationalUri
import com.rafaelpaula.beamdocs.core.privacy.PrivacyLogger
import com.rafaelpaula.beamdocs.documents.data.artifact.ArtifactReaderGate
import com.rafaelpaula.beamdocs.documents.data.artifact.DocumentArtifactCommitter
import com.rafaelpaula.beamdocs.documents.data.artifact.DocumentRevisionCommitter
import com.rafaelpaula.beamdocs.documents.data.artifact.DocumentRevisionReader
import com.rafaelpaula.beamdocs.documents.data.artifact.LiveCommitIntents
import com.rafaelpaula.beamdocs.documents.data.artifact.LiveOcrResultWrites
import com.rafaelpaula.beamdocs.documents.data.local.AppDatabase
import com.rafaelpaula.beamdocs.documents.data.local.artifact.ArtifactCommitJournalRecovery
import com.rafaelpaula.beamdocs.documents.data.local.artifact.ArtifactStoragePathResolver
import com.rafaelpaula.beamdocs.documents.data.local.artifact.DocumentArtifactPaths
import com.rafaelpaula.beamdocs.documents.data.local.artifact.DocumentArtifactRefs
import com.rafaelpaula.beamdocs.documents.data.local.artifact.DocumentPdfSelector
import com.rafaelpaula.beamdocs.documents.data.local.artifact.LegacyArtifactLocatorResolver
import com.rafaelpaula.beamdocs.documents.data.local.artifact.RoomArtifactCommitJournalStore
import com.rafaelpaula.beamdocs.documents.data.local.artifact.RoomArtifactCommitStore
import com.rafaelpaula.beamdocs.documents.data.local.artifact.RoomArtifactRegistry
import com.rafaelpaula.beamdocs.documents.data.local.artifact.RoomDocumentDeletionSnapshotReader
import com.rafaelpaula.beamdocs.documents.data.local.artifact.RoomDocumentRevisionRows
import com.rafaelpaula.beamdocs.documents.data.repository.DocumentRemindersRepositoryImpl
import com.rafaelpaula.beamdocs.documents.data.repository.DocumentOcrStateImpl
import com.rafaelpaula.beamdocs.documents.data.repository.DocumentsRepositoryImpl
import com.rafaelpaula.beamdocs.documents.data.repository.FoldersRepositoryImpl
import com.rafaelpaula.beamdocs.documents.data.repository.RestoredLearningWriter
import com.rafaelpaula.beamdocs.documents.data.repository.RestoredWorkspaceRepositoryImpl
import com.rafaelpaula.beamdocs.documents.domain.migration.ArtifactMaterializationScheduler
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentReminder
import com.rafaelpaula.beamdocs.documents.domain.ocr.OcrScheduler
import com.rafaelpaula.beamdocs.documents.domain.reminders.ReminderScheduler
import com.rafaelpaula.beamdocs.documents.domain.usecase.EnqueueDocumentOcrUseCase
import com.rafaelpaula.beamdocs.signatures.data.DrawnSignatureRenderer
import com.rafaelpaula.beamdocs.signatures.data.SignatureRepository
import java.io.File
import kotlin.time.TimeSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf

/** The production dispatchers the backup classes hard-coded before B2, so these tests keep their threading. */
private val backupDispatchers = CoroutineDispatchers(main = Dispatchers.Unconfined, io = Dispatchers.IO, default = Dispatchers.Default)

/**
 * The real backup and restore wiring of the device tests: an in-memory Room [AppDatabase] at the
 * current schema (or, for BK4, a named on-disk one), the Keystore-backed document store and the production restore use cases. Only
 * schedulers and settings are inert. Each database it opens is closed by [close].
 */
internal class BdbakDeviceRestoreWiring : AutoCloseable {
    private val openDatabases = mutableListOf<AppDatabase>()

    /** One process's live commits: every committer and recovery of this wiring shares it. */
    private val liveIntents = LiveCommitIntents()

    fun database(context: Context): AppDatabase =
        Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
            .also(openDatabases::add)

    /**
     * BK4: a named Room database in the app's databases directory, so it outlives the test process
     * and is gone only with the install. Every other caller keeps [database] in memory.
     */
    fun onDiskDatabase(context: Context, name: String): AppDatabase =
        Room.databaseBuilder(context, AppDatabase::class.java, name)
            .allowMainThreadQueries()
            .build()
            .also(openDatabases::add)

    fun secureStore(context: Context): EncryptedSecureDocumentStore = EncryptedSecureDocumentStore(
        context = context,
        pdfFileManager = PdfFileManager(context, clock = SystemDefaultZoneClock),
        cipher = DocumentEnvelopeCipher(AndroidKeystoreDocumentEncryptionKeyProvider()),
        clock = SystemDefaultZoneClock,
        monotonic = TimeSource.Monotonic
    )

    fun payloads(store: EncryptedSecureDocumentStore) = EncryptedDocumentPayloadStore(
        documentStore = store,
        cipher = DocumentEnvelopeCipher(AndroidKeystoreDocumentEncryptionKeyProvider())
    )

    fun revisionAssets(
        database: AppDatabase,
        store: EncryptedSecureDocumentStore,
        selector: DocumentPdfSelector
    ) = DocumentRevisionReader(
        access = selector,
        registry = RoomArtifactRegistry(database.artifactRegistryDao(), dispatchers, clock = SystemDefaultZoneClock),
        payloads = payloads(store),
        dispatchers = dispatchers
    )

    fun pdfAccess(database: AppDatabase, store: EncryptedSecureDocumentStore): Pair<DocumentPdfSelector, DocumentArtifactPaths> {
        val registry = RoomArtifactRegistry(database.artifactRegistryDao(), dispatchers, clock = SystemDefaultZoneClock)
        val locators = LegacyArtifactLocatorResolver()
        val paths = DocumentArtifactPaths(locators, ArtifactStoragePathResolver(registry, store))
        return DocumentPdfSelector(database.documentsDao(), DocumentArtifactRefs(locators), paths, store, dispatchers) to paths
    }

    /**
     * The production restore path into [database]: stage, plan, prepare, one commit intent.
     * [commitStore] is the file store the commit copies through; a test wraps [store] there to stop
     * a restore after its reservation (BK3). Everything else uses [store].
     */
    fun restoreUseCase(
        context: Context,
        database: AppDatabase,
        store: EncryptedSecureDocumentStore,
        commitStore: SecureDocumentStore = store
    ): RunEncryptedRestoreUseCase {
        val documents = documentsRepository(database, store)
        val commit = CommitBdbakRestoreUseCase(
            documentsRepository = documents,
            restoredWorkspaceRepository = RestoredWorkspaceRepositoryImpl(
                database = database,
                documentsRepository = documents,
                foldersRepository = foldersRepository(database),
                remindersRepository = DocumentRemindersRepositoryImpl(database.documentReminderDao(), clock = SystemDefaultZoneClock),
                learningWriter = RestoredLearningWriter(database.documentCorrectionPreferenceDao(), database.folderPreferenceDao()),
                dispatchers = dispatchers
            ),
            documentStore = commitStore,
            committer = committer(database, store, commitStore),
            followUps = followUps(documents, ocrState(database, store)),
            payloads = payloads(store),
            dispatchers = backupDispatchers
        )
        return RunEncryptedRestoreUseCase(context, commit, signatureAccess(context), RestoreStagingRuns(PrivacyLogger()), dispatchers = backupDispatchers)
    }

    /**
     * B4: the production [DataBackupRepository] over this wiring, so a hosted Backup route restores
     * through the real repository into [database] and [store]. Its folder, PDF-copy and create
     * paths are wired the production way and stay unused by the restore cases.
     */
    fun backupRepository(context: Context, database: AppDatabase, store: EncryptedSecureDocumentStore): DataBackupRepository {
        val documents = documentsRepository(database, store)
        val folders = foldersRepository(database)
        val writer = ExternalPdfBackupWriter(context, pdfAccess(database, store).first, PrivacyLogger(), dispatchers, SystemDefaultZoneClock)
        val reader = ExternalPdfBackupReader(context, dispatchers)
        return DataBackupRepository(
            writer = writer,
            runManualBackup = RunManualBackupUseCase(documents, folders, writer, SystemDefaultZoneClock),
            previewAutoRestore = PreviewAutoRestoreUseCase(reader),
            runAutoRestore = RunAutoRestoreUseCase(
                reader = reader,
                documentsRepository = documents,
                documentStore = store,
                committer = committer(database, store),
                followUp = AutoRestoreFollowUp(folders, documents, enqueueOcr(ocrState(database, store))),
                privacyLogger = PrivacyLogger(),
                dispatchers = dispatchers
            ),
            runEncryptedRestore = restoreUseCase(context, database, store),
            requestRegistry = EncryptedBackupRequestRegistry(),
            folderAccess = SafBackupFolderAccess(context, dispatchers),
            workManager = WorkManager.getInstance(context)
        )
    }

    private fun foldersRepository(database: AppDatabase) = FoldersRepositoryImpl(
        folderDao = database.folderDao(),
        folderPreferenceDao = database.folderPreferenceDao(),
        documentsDao = database.documentsDao(),
        database = database,
        clock = SystemDefaultZoneClock
    )

    /** The production saved-signature repository on [context]'s isolated files directory. */
    fun signatures(context: Context): SignatureRepository =
        SignatureRepository(
            context,
            DrawnSignatureRenderer(),
            DocumentEnvelopeCipher(AndroidKeystoreDocumentEncryptionKeyProvider()),
            PrivacyLogger(),
            CoroutineDispatchers(Dispatchers.Main, Dispatchers.IO, Dispatchers.Default)
        )

    /** The backup's door to the signature, with the real decoder (BK2c). */
    fun signatureAccess(context: Context): BdbakSavedSignatureAccess =
        BdbakSavedSignatureAccess(signatures(context), AndroidSavedSignatureImageDecoder())

    /** The plaintext of a restored PDF, read back through the registry and the encrypted store. */
    suspend fun restoredPdfBytes(database: AppDatabase, store: EncryptedSecureDocumentStore, encodedRef: String?): ByteArray {
        val storageKey = storageKeyOf(database, encodedRef, ArtifactKind.DOCUMENT_PDF)
        val encrypted = requireNotNull(store.artifactPath(storageKey, ArtifactKind.DOCUMENT_PDF))
        return requireNotNull(store.withReadablePdf(encrypted, ReadablePdfPurpose.VALIDATION) { it.readBytes() })
    }

    suspend fun storageKeyOf(database: AppDatabase, encodedRef: String?, kind: ArtifactKind): String {
        val ref = requireNotNull(ArtifactRefCodec.decodeOrNull(encodedRef, kind)) { "not a $kind ref" }
        return requireNotNull(database.artifactRegistryDao().getById(ref.id.value)?.storageKey)
    }

    override fun close() {
        openDatabases.forEach { database -> runCatching(database::close) }
        openDatabases.clear()
    }

    /** The production document queries over [database], as a revision save reads its document. */
    fun documentsRepository(
        database: AppDatabase,
        documentStore: EncryptedSecureDocumentStore
    ): DocumentsRepositoryImpl {
        val registry = RoomArtifactRegistry(database.artifactRegistryDao(), dispatchers, clock = SystemDefaultZoneClock)
        val locators = LegacyArtifactLocatorResolver()
        val paths = DocumentArtifactPaths(
            locators = locators,
            storagePaths = ArtifactStoragePathResolver(registry, documentStore)
        )
        return DocumentsRepositoryImpl(
            dao = database.documentsDao(),
            documentStore = documentStore,
            artifactPaths = paths,
            pdfSelector = DocumentPdfSelector(database.documentsDao(), DocumentArtifactRefs(locators), paths, documentStore, dispatchers),
            autoBackupScheduler = object : AutoBackupScheduler {
                override fun enqueueNewPdf(documentId: Long) = Unit
            },
            dispatchers = dispatchers,
            clock = SystemDefaultZoneClock
        )
    }

    /** The production artifact committer over [database]: what a save or a restore commits through. */
    fun committer(
        database: AppDatabase,
        store: EncryptedSecureDocumentStore,
        commitStore: SecureDocumentStore = store
    ): DocumentArtifactCommitter =
        DocumentArtifactCommitter(
            store = RoomArtifactCommitStore(
                database = database,
                registryDao = database.artifactRegistryDao(),
                journalDao = database.artifactCommitJournalDao(),
                clock = SystemDefaultZoneClock
            ),
            recovery = journalRecovery(database, store),
            documentStore = commitStore,
            dispatchers = dispatchers,
            liveIntents = liveIntents
        )

    /** BK4: the production revision commit, what saving an edited document publishes through. */
    fun revisionCommitter(database: AppDatabase, store: EncryptedSecureDocumentStore): DocumentRevisionCommitter {
        val registry = RoomArtifactRegistry(database.artifactRegistryDao(), dispatchers, clock = SystemDefaultZoneClock)
        return DocumentRevisionCommitter(
            artifacts = committer(database, store),
            rows = RoomDocumentRevisionRows(
                dao = database.documentsDao(),
                selector = pdfAccess(database, store).first,
                artifacts = RoomDocumentDeletionSnapshotReader(
                    dao = database.documentsDao(),
                    artifactDao = database.documentOcrArtifactDao(),
                    locators = LegacyArtifactLocatorResolver(),
                    registryDao = database.artifactRegistryDao()
                ),
                registry = registry,
                journalDao = database.artifactCommitJournalDao(),
                clock = SystemDefaultZoneClock
            ),
            payloads = payloads(store),
            journalRecovery = journalRecovery(database, store),
            readers = ArtifactReaderGate(),
            // A first revision retires nothing; a later one would have to materialize nothing.
            materialization = object : ArtifactMaterializationScheduler {
                override fun enqueue() = Unit
            }
        )
    }

    private fun journalRecovery(database: AppDatabase, store: EncryptedSecureDocumentStore) =
        ArtifactCommitJournalRecovery(
            journal = RoomArtifactCommitJournalStore(
                database = database,
                journalDao = database.artifactCommitJournalDao(),
                registryDao = database.artifactRegistryDao(),
                ownerReferences = database.artifactOwnerReferenceDao()
            ),
            documentStore = store,
            dispatchers = dispatchers,
            clock = SystemDefaultZoneClock,
            liveIntents = liveIntents
        )

    private fun ocrState(database: AppDatabase, store: EncryptedSecureDocumentStore): DocumentOcrStateImpl {
        val registry = RoomArtifactRegistry(database.artifactRegistryDao(), dispatchers, clock = SystemDefaultZoneClock)
        return DocumentOcrStateImpl(
            dao = database.documentsDao(),
            artifactDao = database.documentOcrArtifactDao(),
            documentStore = store,
            artifactPaths = DocumentArtifactPaths(LegacyArtifactLocatorResolver(), ArtifactStoragePathResolver(registry, store)),
            liveWrites = LiveOcrResultWrites(),
            dispatchers = dispatchers,
            clock = SystemDefaultZoneClock,
            privacyLogger = PrivacyLogger()
        )
    }

    private fun enqueueOcr(ocrState: DocumentOcrStateImpl) = EnqueueDocumentOcrUseCase(
        documentOcrState = ocrState,
        ocrScheduler = object : OcrScheduler {
            override fun enqueue(documentId: Long) = Unit
            override fun cancel(documentId: Long) = Unit
        }
    )

    private fun followUps(documents: DocumentsRepositoryImpl, ocrState: DocumentOcrStateImpl): RestoreFollowUpScheduler =
        RestoreFollowUpScheduler(
            enqueueDocumentOcr = enqueueOcr(ocrState),
            reminderScheduler = object : ReminderScheduler {
                override fun schedule(reminder: DocumentReminder) = Unit
                override fun cancel(reminderId: String) = Unit
            },
            enqueueAutoBackupCatchUp = EnqueueAutoBackupCatchUpUseCase(
                documentsRepository = documents,
                autoBackupScheduler = object : AutoBackupScheduler {
                    override fun enqueueNewPdf(documentId: Long) = Unit
                }
            ),
            settingsRepository = DisabledSettingsRepository,
            privacyLogger = PrivacyLogger(),
            clock = SystemDefaultZoneClock
        )

    /** Keeps a test's files and cache inside its own root, away from the app's real data. */
    class IsolatedStorageContext(base: Context, private val root: File) : ContextWrapper(base) {
        override fun getFilesDir(): File = File(root, "files").also(File::mkdirs)
        override fun getCacheDir(): File = File(root, "cache").also(File::mkdirs)
    }

    /** Settings that hold nothing and write nothing: never the installed app's own DataStore. */
    object DisabledSettingsRepository : SettingsRepository {
        override val languageFlow: Flow<String> = flowOf("en")
        override val isProUnlockedFlow: Flow<Boolean> = flowOf(false)
        override val themeModeFlow: Flow<ThemeMode> = flowOf(ThemeMode.SYSTEM)
        override val appLockEnabledFlow: Flow<Boolean> = flowOf(false)
        override val screenshotsAllowedFlow: Flow<Boolean> = flowOf(false)
        override val hasSeenWelcomeValueFlow: Flow<Boolean> = flowOf(true)
        override val backupSettingsFlow: Flow<BackupSettings> = flowOf(BackupSettings())
        override val analyticsEnabledFlow: Flow<Boolean> = flowOf(false)
        override val reminderPermissionPromptedFlow: Flow<Boolean> = flowOf(false)
        override suspend fun setLanguage(language: String) = Unit
        override suspend fun setThemeMode(mode: ThemeMode) = Unit
        override suspend fun setAppLockEnabled(enabled: Boolean) = Unit
        override suspend fun setScreenshotsAllowed(enabled: Boolean) = Unit
        override suspend fun markWelcomeValueSeen() = Unit
        override suspend fun saveBackupFolder(uri: OperationalUri, persistableFlags: Int, folderDisplayName: String?, releasePreviousPermission: Boolean) = Unit
        override suspend fun setAutoBackupEnabled(enabled: Boolean) = Unit
        override suspend fun updateBackupFolderAccessState(state: com.rafaelpaula.beamdocs.core.settings.BackupFolderAccessState) = Unit
        override suspend fun updateBackupOutcome(outcome: com.rafaelpaula.beamdocs.core.settings.BackupLastOutcomeState, exportedCount: Int, skippedCount: Int, failedCount: Int, errorType: String?, initialFullBackupCompleted: Boolean) = Unit
        override suspend fun updateEncryptedBackupOutcome(outcome: com.rafaelpaula.beamdocs.core.settings.BackupLastOutcomeState, exportedCount: Int, skippedCount: Int, signatureSkipped: Boolean, errorType: String?) = Unit
        override suspend fun setAnalyticsEnabled(enabled: Boolean) = Unit
        override suspend fun markReminderPermissionPrompted() = Unit
    }

    companion object {
        val dispatchers = CoroutineDispatchers(Dispatchers.IO, Dispatchers.IO, Dispatchers.IO)
    }
}
