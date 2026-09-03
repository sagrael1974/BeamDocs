package com.rafaelpaula.beamdocs.core.di

import android.content.Context
import androidx.room.Room
import com.rafaelpaula.beamdocs.BuildConfig
import com.rafaelpaula.beamdocs.core.common.CoroutineDispatchers
import com.rafaelpaula.beamdocs.documents.data.local.AppDatabase
import com.rafaelpaula.beamdocs.backup.data.WorkManagerAutoBackupScheduler
import com.rafaelpaula.beamdocs.backup.domain.AutoBackupScheduler
import com.rafaelpaula.beamdocs.backup.domain.BackupSnapshotRepository
import com.rafaelpaula.beamdocs.documents.data.local.DocumentsDao
import com.rafaelpaula.beamdocs.documents.data.local.DocumentReminderDao
import com.rafaelpaula.beamdocs.documents.data.local.DocumentOcrArtifactDao
import com.rafaelpaula.beamdocs.documents.data.local.FolderDao
import com.rafaelpaula.beamdocs.documents.data.local.FolderPreferenceDao
import com.rafaelpaula.beamdocs.documents.data.local.DocumentCorrectionPreferenceDao
import com.rafaelpaula.beamdocs.documents.data.local.PendingScanSessionDao
import com.rafaelpaula.beamdocs.documents.data.local.artifact.ArtifactRegistryDao
import com.rafaelpaula.beamdocs.documents.data.local.artifact.ArtifactCommitJournalDao
import com.rafaelpaula.beamdocs.documents.data.local.artifact.ArtifactEscrowDao
import com.rafaelpaula.beamdocs.documents.data.local.artifact.ArtifactCommitJournalStore
import com.rafaelpaula.beamdocs.documents.data.local.artifact.ArtifactMaterializationStore
import com.rafaelpaula.beamdocs.documents.data.local.artifact.SmartSummaryCleanupStore
import com.rafaelpaula.beamdocs.documents.data.local.artifact.RoomSmartSummaryCleanupStore
import com.rafaelpaula.beamdocs.documents.data.local.artifact.ArtifactOwnerReferenceDao
import com.rafaelpaula.beamdocs.documents.data.artifact.A4CopyRegistrar
import com.rafaelpaula.beamdocs.documents.data.artifact.PendingScanDocumentRegistrar
import com.rafaelpaula.beamdocs.documents.data.local.artifact.LegacyArtifactDeleteIntentDao
import com.rafaelpaula.beamdocs.documents.data.local.artifact.LegacyArtifactLocatorDao
import com.rafaelpaula.beamdocs.documents.data.local.artifact.PendingScanArtifactAccess
import com.rafaelpaula.beamdocs.documents.data.local.artifact.RegistryPendingScanArtifactAccess
import com.rafaelpaula.beamdocs.documents.data.local.artifact.RoomArtifactRegistry
import com.rafaelpaula.beamdocs.documents.data.artifact.ArtifactCommitStore
import com.rafaelpaula.beamdocs.documents.data.artifact.DocumentDeleter
import com.rafaelpaula.beamdocs.documents.data.artifact.DocumentDeletionCoordinator
import com.rafaelpaula.beamdocs.documents.data.artifact.DocumentDeletionSnapshotReader
import com.rafaelpaula.beamdocs.documents.data.artifact.DocumentDeletionStore
import com.rafaelpaula.beamdocs.documents.data.local.artifact.RoomArtifactCommitJournalStore
import com.rafaelpaula.beamdocs.documents.data.local.artifact.RoomArtifactCommitStore
import com.rafaelpaula.beamdocs.documents.data.local.artifact.LegacyDeletionRecords
import com.rafaelpaula.beamdocs.documents.data.local.artifact.RoomDocumentDeletionStore
import com.rafaelpaula.beamdocs.documents.data.local.artifact.RoomDocumentDeletionSnapshotReader
import com.rafaelpaula.beamdocs.documents.data.local.artifact.RoomLegacyDeletionRecords
import com.rafaelpaula.beamdocs.documents.data.local.artifact.RoomArtifactMaterializationStore
import com.rafaelpaula.beamdocs.documents.data.local.artifact.RoomDocumentArtifactStore
import com.rafaelpaula.beamdocs.core.artifact.ArtifactRegistry
import com.rafaelpaula.beamdocs.core.file.DocumentArtifactStore
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentA4CopyWriter
import com.rafaelpaula.beamdocs.documents.domain.repository.PendingScanDocumentWriter
import com.rafaelpaula.beamdocs.documents.data.repository.BackupSnapshotRepositoryImpl
import com.rafaelpaula.beamdocs.documents.data.repository.DocumentsRepositoryImpl
import com.rafaelpaula.beamdocs.documents.data.repository.DocumentRemindersRepositoryImpl
import com.rafaelpaula.beamdocs.documents.data.export.SafPdfDestinationWriter
import com.rafaelpaula.beamdocs.documents.data.repository.FoldersRepositoryImpl
import com.rafaelpaula.beamdocs.documents.data.repository.RestoredWorkspaceRepositoryImpl
import com.rafaelpaula.beamdocs.documents.data.repository.PendingScanSessionRepositoryImpl
import com.rafaelpaula.beamdocs.core.ocr.OcrTextExtractor
import com.rafaelpaula.beamdocs.documents.domain.intelligence.DocumentAnalyzer
import com.rafaelpaula.beamdocs.documents.domain.intelligence.DocumentIntelligenceAnalyzer
import com.rafaelpaula.beamdocs.documents.domain.intelligence.DocumentLanguageDetector
import com.rafaelpaula.beamdocs.documents.domain.intelligence.components.GlobalOcrTextEntityDetector
import com.rafaelpaula.beamdocs.documents.domain.intelligence.components.OcrTextEntityDetectorRegistry
import com.rafaelpaula.beamdocs.documents.domain.intelligence.components.PolishOcrTextEntityDetector
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentsRepository
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentRemindersRepository
import com.rafaelpaula.beamdocs.documents.domain.repository.RestoredWorkspaceRepository
import com.rafaelpaula.beamdocs.documents.domain.export.PdfDestinationWriter
import com.rafaelpaula.beamdocs.documents.domain.repository.FoldersRepository
import com.rafaelpaula.beamdocs.documents.domain.repository.CorrectionMemoryRepository
import com.rafaelpaula.beamdocs.documents.domain.repository.PendingScanSessionRepository
import com.rafaelpaula.beamdocs.core.platform.postscan.PendingScanSessionCreator
import com.rafaelpaula.beamdocs.documents.data.repository.CorrectionMemoryRepositoryImpl
import com.rafaelpaula.beamdocs.documents.data.worker.WorkManagerDocumentStorageMigrationScheduler
import com.rafaelpaula.beamdocs.worker.WorkManagerArtifactMaterializationScheduler
import com.rafaelpaula.beamdocs.documents.data.worker.WorkManagerDocumentThumbnailRepairScheduler
import com.rafaelpaula.beamdocs.documents.data.worker.WorkManagerPendingScanSessionFinalizeScheduler
import com.rafaelpaula.beamdocs.documents.data.worker.WorkManagerReminderScheduler
import com.rafaelpaula.beamdocs.core.file.AndroidKeystoreDocumentEncryptionKeyProvider
import com.rafaelpaula.beamdocs.core.file.AndroidSensitiveOperationCacheCleaner
import com.rafaelpaula.beamdocs.core.file.DocumentEncryptionKeyProvider
import com.rafaelpaula.beamdocs.core.file.AndroidLegacyDeletionStorageLayout
import com.rafaelpaula.beamdocs.core.file.EncryptedLegacyDeletionIntentStore
import com.rafaelpaula.beamdocs.core.file.FileSystemOrphanTextArtifactStore
import com.rafaelpaula.beamdocs.core.file.EncryptedSecureDocumentStore
import com.rafaelpaula.beamdocs.core.file.LegacyDeletionIntentStore
import com.rafaelpaula.beamdocs.core.file.LegacyDeletionStorageLayout
import com.rafaelpaula.beamdocs.core.file.OrphanTextArtifactStore
import com.rafaelpaula.beamdocs.core.file.PdfFileManager
import com.rafaelpaula.beamdocs.core.file.SecureDocumentMigrationStore
import com.rafaelpaula.beamdocs.core.file.SecureDocumentStore
import com.rafaelpaula.beamdocs.core.preferences.DocumentSettingsRepository
import com.rafaelpaula.beamdocs.core.preferences.SettingsRepository
import com.rafaelpaula.beamdocs.core.platform.AppVersionInfo
import com.rafaelpaula.beamdocs.core.platform.postscan.PendingScanSessionFinalizeScheduler
import com.rafaelpaula.beamdocs.core.platform.postscan.PendingScanSessionFinalizeWorkMonitor
import com.rafaelpaula.beamdocs.core.privacy.PrivacyLogger
import com.rafaelpaula.beamdocs.core.security.SensitiveOperationCacheCleaner
import com.rafaelpaula.beamdocs.documents.domain.migration.DocumentStorageMigrationScheduler
import com.rafaelpaula.beamdocs.documents.domain.migration.ArtifactMaterializationScheduler
import com.rafaelpaula.beamdocs.documents.domain.ocr.OcrScheduler
import com.rafaelpaula.beamdocs.documents.domain.ocr.PreSaveHeaderRecognizer
import com.rafaelpaula.beamdocs.documents.domain.reminders.ReminderScheduler
import com.rafaelpaula.beamdocs.documents.domain.usecase.DocumentThumbnailRepairScheduler
import com.rafaelpaula.beamdocs.ocr.data.AndroidMlKitLanguageDetector
import com.rafaelpaula.beamdocs.ocr.data.AndroidPreSaveHeaderRecognizer
import com.rafaelpaula.beamdocs.ocr.data.OcrManager
import com.rafaelpaula.beamdocs.ocr.data.worker.OcrFlowObserver
import com.rafaelpaula.beamdocs.ocr.data.worker.TimberOcrFlowObserver
import com.rafaelpaula.beamdocs.ocr.data.worker.WorkManagerOcrScheduler
import com.rafaelpaula.beamdocs.documents.data.scan.cleanup.AndroidPdfScanEnhancer
import com.rafaelpaula.beamdocs.documents.data.scan.cleanup.PdfScanEnhancer
import com.rafaelpaula.beamdocs.documents.data.scan.optimization.AndroidScanPdfOptimizer
import com.rafaelpaula.beamdocs.documents.data.scan.optimization.ScanPdfOptimizationPolicy
import com.rafaelpaula.beamdocs.documents.data.scan.optimization.ScanPdfOptimizer
import com.rafaelpaula.beamdocs.documents.data.staging.DataPendingScanSessionCreator
import com.rafaelpaula.beamdocs.documents.domain.naming.SmartNamingShadowStatsRepository
import com.rafaelpaula.beamdocs.settings.data.DataStoreSettingsRepository
import com.rafaelpaula.beamdocs.settings.data.DataStoreSmartNamingShadowStatsRepository
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    @Provides
    @Singleton
    fun provideAppDatabase(@ApplicationContext context: Context): AppDatabase =
        Room.databaseBuilder(
            context,
            AppDatabase::class.java,
            "scanner_db"
        ).addMigrations(
            AppDatabase.MIGRATION_1_2,
            AppDatabase.MIGRATION_2_3,
            AppDatabase.MIGRATION_3_4,
            AppDatabase.MIGRATION_4_5,
            AppDatabase.MIGRATION_5_6,
            AppDatabase.MIGRATION_6_7,
            AppDatabase.MIGRATION_7_8,
            AppDatabase.MIGRATION_8_9,
            AppDatabase.MIGRATION_9_10,
            AppDatabase.MIGRATION_10_11,
            AppDatabase.MIGRATION_11_12,
            AppDatabase.MIGRATION_12_13,
            AppDatabase.MIGRATION_13_14,
            AppDatabase.MIGRATION_14_15,
            AppDatabase.MIGRATION_15_16,
            AppDatabase.MIGRATION_16_17,
            AppDatabase.MIGRATION_17_18,
            AppDatabase.MIGRATION_18_19,
            AppDatabase.MIGRATION_19_20,
            AppDatabase.MIGRATION_20_21,
            AppDatabase.MIGRATION_21_22,
            AppDatabase.MIGRATION_22_23,
            AppDatabase.MIGRATION_23_24,
            AppDatabase.MIGRATION_24_25,
            AppDatabase.MIGRATION_25_26,
            AppDatabase.MIGRATION_26_27,
            AppDatabase.MIGRATION_27_28,
            AppDatabase.MIGRATION_28_29,
            AppDatabase.MIGRATION_29_30,
            AppDatabase.MIGRATION_30_31
        ).build()

    @Provides
    fun provideDocumentsDao(db: AppDatabase): DocumentsDao = db.documentsDao()

    @Provides
    fun provideDocumentOcrArtifactDao(db: AppDatabase): DocumentOcrArtifactDao =
        db.documentOcrArtifactDao()

    @Provides
    fun provideDocumentReminderDao(db: AppDatabase): DocumentReminderDao =
        db.documentReminderDao()

    @Provides
    fun provideFolderDao(db: AppDatabase): FolderDao = db.folderDao()

    @Provides
    fun provideFolderPreferenceDao(db: AppDatabase): FolderPreferenceDao = db.folderPreferenceDao()

    @Provides
    fun provideDocumentCorrectionPreferenceDao(db: AppDatabase): DocumentCorrectionPreferenceDao =
        db.documentCorrectionPreferenceDao()

    @Provides
    fun providePendingScanSessionDao(db: AppDatabase): PendingScanSessionDao =
        db.pendingScanSessionDao()

    @Provides
    fun provideArtifactRegistryDao(db: AppDatabase): ArtifactRegistryDao = db.artifactRegistryDao()

    @Provides
    fun provideLegacyArtifactLocatorDao(db: AppDatabase): LegacyArtifactLocatorDao =
        db.legacyArtifactLocatorDao()

    @Provides
    fun provideLegacyArtifactDeleteIntentDao(db: AppDatabase): LegacyArtifactDeleteIntentDao =
        db.legacyArtifactDeleteIntentDao()

    @Provides
    fun provideArtifactCommitJournalDao(db: AppDatabase): ArtifactCommitJournalDao =
        db.artifactCommitJournalDao()

    @Provides
    fun provideArtifactOwnerReferenceDao(db: AppDatabase): ArtifactOwnerReferenceDao =
        db.artifactOwnerReferenceDao()

    @Provides
    fun provideArtifactEscrowDao(db: AppDatabase): ArtifactEscrowDao = db.artifactEscrowDao()

    @Provides
    @Singleton
    fun providePdfFileManager(
        @ApplicationContext context: Context,
        privacyLogger: PrivacyLogger
    ): PdfFileManager =
        PdfFileManager(context, privacyLogger)

    @Provides
    @Singleton
    fun provideContentResolver(@ApplicationContext context: Context): android.content.ContentResolver =
        context.contentResolver

    @Provides
    @Singleton
    fun provideWorkManager(@ApplicationContext context: Context): androidx.work.WorkManager =
        androidx.work.WorkManager.getInstance(context)

    @Provides
    @Singleton
    fun provideOcrTextEntityDetectorRegistry(
        globalDetector: GlobalOcrTextEntityDetector,
        polishDetector: PolishOcrTextEntityDetector
    ): OcrTextEntityDetectorRegistry =
        OcrTextEntityDetectorRegistry(
            globalDetectors = listOf(globalDetector),
            countrySpecificDetectors = mapOf("PL" to listOf(polishDetector))
        )

    @OptIn(ExperimentalCoroutinesApi::class)
    @Provides
    @Singleton
    fun provideCoroutineDispatchers(): CoroutineDispatchers =
        CoroutineDispatchers(
            main = Dispatchers.Main,
            io = Dispatchers.IO,
            default = Dispatchers.Default,
            renderer = Dispatchers.Default.limitedParallelism(2)
        )

    @Provides
    @Singleton
    fun provideScanPdfOptimizationPolicy(): ScanPdfOptimizationPolicy =
        ScanPdfOptimizationPolicy(
            enabled = BuildConfig.DEBUG && BuildConfig.SCAN_PDF_OPTIMIZATION_ENABLED
        )

    @Provides
    @Singleton
    fun provideAppVersionInfo(): AppVersionInfo =
        AppVersionInfo(
            versionName = BuildConfig.VERSION_NAME,
            versionCode = BuildConfig.VERSION_CODE
        )
}


@Module
@InstallIn(SingletonComponent::class)
abstract class RepositoryModule {

    @Binds
    @Singleton
    abstract fun bindDocumentsRepository(
        impl: DocumentsRepositoryImpl
    ): DocumentsRepository

    @Binds
    @Singleton
    abstract fun bindDocumentA4CopyWriter(
        impl: A4CopyRegistrar
    ): DocumentA4CopyWriter

    @Binds
    @Singleton
    abstract fun bindPendingScanDocumentWriter(
        impl: PendingScanDocumentRegistrar
    ): PendingScanDocumentWriter

    @Binds
    @Singleton
    abstract fun bindArtifactRegistry(
        impl: RoomArtifactRegistry
    ): ArtifactRegistry

    @Binds
    @Singleton
    abstract fun bindDocumentArtifactStore(
        impl: RoomDocumentArtifactStore
    ): DocumentArtifactStore

    @Binds
    @Singleton
    abstract fun bindPendingScanArtifactAccess(
        impl: RegistryPendingScanArtifactAccess
    ): PendingScanArtifactAccess

    @Binds
    @Singleton
    abstract fun bindArtifactMaterializationStore(
        impl: RoomArtifactMaterializationStore
    ): ArtifactMaterializationStore

    @Binds
    @Singleton
    abstract fun bindSmartSummaryCleanupStore(
        impl: RoomSmartSummaryCleanupStore
    ): SmartSummaryCleanupStore

    @Binds
    @Singleton
    abstract fun bindArtifactCommitJournalStore(
        impl: RoomArtifactCommitJournalStore
    ): ArtifactCommitJournalStore

    @Binds
    @Singleton
    abstract fun bindArtifactCommitStore(
        impl: RoomArtifactCommitStore
    ): ArtifactCommitStore

    @Binds
    @Singleton
    abstract fun bindDocumentDeletionStore(
        impl: RoomDocumentDeletionStore
    ): DocumentDeletionStore

    @Binds
    @Singleton
    abstract fun bindLegacyDeletionRecords(
        impl: RoomLegacyDeletionRecords
    ): LegacyDeletionRecords

    @Binds
    @Singleton
    abstract fun bindDocumentDeletionSnapshotReader(
        impl: RoomDocumentDeletionSnapshotReader
    ): DocumentDeletionSnapshotReader

    @Binds
    @Singleton
    abstract fun bindDocumentDeleter(
        impl: DocumentDeletionCoordinator
    ): DocumentDeleter

    @Binds
    @Singleton
    abstract fun bindFoldersRepository(
        impl: FoldersRepositoryImpl
    ): FoldersRepository

    @Binds
    @Singleton
    abstract fun bindBackupSnapshotRepository(
        impl: BackupSnapshotRepositoryImpl
    ): BackupSnapshotRepository

    @Binds
    @Singleton
    abstract fun bindDocumentRemindersRepository(
        impl: DocumentRemindersRepositoryImpl
    ): DocumentRemindersRepository

    @Binds
    @Singleton
    abstract fun bindRestoredWorkspaceRepository(
        impl: RestoredWorkspaceRepositoryImpl
    ): RestoredWorkspaceRepository

    @Binds
    @Singleton
    abstract fun bindCorrectionMemoryRepository(
        impl: CorrectionMemoryRepositoryImpl
    ): CorrectionMemoryRepository

    @Binds
    @Singleton
    abstract fun bindPendingScanSessionRepository(
        impl: PendingScanSessionRepositoryImpl
    ): PendingScanSessionRepository

    @Binds
    @Singleton
    abstract fun bindPendingScanSessionCreator(
        impl: DataPendingScanSessionCreator
    ): PendingScanSessionCreator

    @Binds
    @Singleton
    abstract fun bindStringResourceProvider(
        impl: com.rafaelpaula.beamdocs.core.common.StringResourceProviderImpl
    ): com.rafaelpaula.beamdocs.core.platform.StringResourceProvider

    @Binds
    @Singleton
    abstract fun bindDocumentSettingsRepository(
        impl: DataStoreSettingsRepository
    ): DocumentSettingsRepository

    @Binds
    @Singleton
    abstract fun bindSettingsRepository(
        impl: DataStoreSettingsRepository
    ): SettingsRepository

    @Binds
    @Singleton
    abstract fun bindSmartNamingShadowStatsRepository(
        impl: DataStoreSmartNamingShadowStatsRepository
    ): SmartNamingShadowStatsRepository

    @Binds
    @Singleton
    abstract fun bindOcrScheduler(
        impl: WorkManagerOcrScheduler
    ): OcrScheduler

    @Binds
    @Singleton
    abstract fun bindAutoBackupScheduler(
        impl: WorkManagerAutoBackupScheduler
    ): AutoBackupScheduler

    @Binds
    @Singleton
    abstract fun bindReminderScheduler(
        impl: WorkManagerReminderScheduler
    ): ReminderScheduler

    @Binds
    @Singleton
    abstract fun bindOcrTextExtractor(
        impl: OcrManager
    ): OcrTextExtractor

    @Binds
    @Singleton
    abstract fun bindPreSaveHeaderRecognizer(
        impl: AndroidPreSaveHeaderRecognizer
    ): PreSaveHeaderRecognizer

    @Binds
    @Singleton
    abstract fun bindDocumentLanguageDetector(
        impl: AndroidMlKitLanguageDetector
    ): DocumentLanguageDetector

    @Binds
    @Singleton
    abstract fun bindPdfScanEnhancer(
        impl: AndroidPdfScanEnhancer
    ): PdfScanEnhancer

    @Binds
    @Singleton
    abstract fun bindScanPdfOptimizer(
        impl: AndroidScanPdfOptimizer
    ): ScanPdfOptimizer

    @Binds
    @Singleton
    abstract fun bindSecureDocumentStore(
        impl: EncryptedSecureDocumentStore
    ): SecureDocumentStore

    @Binds
    @Singleton
    abstract fun bindSecureDocumentMigrationStore(
        impl: EncryptedSecureDocumentStore
    ): SecureDocumentMigrationStore

    @Binds
    @Singleton
    abstract fun bindLegacyDeletionStorageLayout(
        impl: AndroidLegacyDeletionStorageLayout
    ): LegacyDeletionStorageLayout

    @Binds
    @Singleton
    abstract fun bindLegacyDeletionIntentStore(
        impl: EncryptedLegacyDeletionIntentStore
    ): LegacyDeletionIntentStore

    @Binds
    @Singleton
    abstract fun bindOrphanTextArtifactStore(
        impl: FileSystemOrphanTextArtifactStore
    ): OrphanTextArtifactStore

    @Binds
    @Singleton
    abstract fun bindDocumentStorageMigrationScheduler(
        impl: WorkManagerDocumentStorageMigrationScheduler
    ): DocumentStorageMigrationScheduler

    @Binds
    @Singleton
    abstract fun bindArtifactMaterializationScheduler(
        impl: WorkManagerArtifactMaterializationScheduler
    ): ArtifactMaterializationScheduler

    @Binds
    @Singleton
    abstract fun bindDocumentThumbnailRepairScheduler(
        impl: WorkManagerDocumentThumbnailRepairScheduler
    ): DocumentThumbnailRepairScheduler

    @Binds
    @Singleton
    abstract fun bindPendingScanSessionFinalizeScheduler(
        impl: WorkManagerPendingScanSessionFinalizeScheduler
    ): PendingScanSessionFinalizeScheduler

    @Binds
    @Singleton
    abstract fun bindPendingScanSessionFinalizeWorkMonitor(
        impl: WorkManagerPendingScanSessionFinalizeScheduler
    ): PendingScanSessionFinalizeWorkMonitor

    @Binds
    @Singleton
    abstract fun bindDocumentEncryptionKeyProvider(
        impl: AndroidKeystoreDocumentEncryptionKeyProvider
    ): DocumentEncryptionKeyProvider

    @Binds
    @Singleton
    abstract fun bindSensitiveOperationCacheCleaner(
        impl: AndroidSensitiveOperationCacheCleaner
    ): SensitiveOperationCacheCleaner

    @Binds
    @Singleton
    abstract fun bindOcrFlowObserver(
        impl: TimberOcrFlowObserver
    ): OcrFlowObserver

    @Binds
    @Singleton
    abstract fun bindPdfDestinationWriter(
        impl: SafPdfDestinationWriter
    ): PdfDestinationWriter

    @Binds
    @Singleton
    abstract fun bindDocumentIntelligenceAnalyzer(
        impl: DocumentAnalyzer
    ): DocumentIntelligenceAnalyzer
}
