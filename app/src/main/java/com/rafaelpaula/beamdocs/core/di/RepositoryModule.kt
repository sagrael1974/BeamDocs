package com.rafaelpaula.beamdocs.core.di

import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentPdfAccess
import com.rafaelpaula.beamdocs.documents.data.local.artifact.DocumentPdfSelector

import com.rafaelpaula.beamdocs.backup.domain.BackupSnapshotRepository
import com.rafaelpaula.beamdocs.core.platform.postscan.PendingScanSessionCreator
import com.rafaelpaula.beamdocs.core.preferences.DocumentSettingsRepository
import com.rafaelpaula.beamdocs.core.settings.SettingsRepository
import com.rafaelpaula.beamdocs.documents.data.repository.BackupSnapshotRepositoryImpl
import com.rafaelpaula.beamdocs.documents.data.repository.CorrectionMemoryRepositoryImpl
import com.rafaelpaula.beamdocs.documents.data.repository.DocumentDeletionImpl
import com.rafaelpaula.beamdocs.documents.data.repository.DocumentOcrStateImpl
import com.rafaelpaula.beamdocs.documents.data.repository.DocumentRemindersRepositoryImpl
import com.rafaelpaula.beamdocs.documents.data.repository.DocumentsRepositoryImpl
import com.rafaelpaula.beamdocs.documents.data.repository.FoldersRepositoryImpl
import com.rafaelpaula.beamdocs.documents.data.repository.PendingScanSessionRepositoryImpl
import com.rafaelpaula.beamdocs.documents.data.repository.RestoredWorkspaceRepositoryImpl
import com.rafaelpaula.beamdocs.documents.data.staging.DataPendingScanSessionCreator
import com.rafaelpaula.beamdocs.documents.domain.naming.DocumentNamingSettings
import com.rafaelpaula.beamdocs.documents.domain.naming.SmartNamingShadowStatsRepository
import com.rafaelpaula.beamdocs.folders.domain.repository.CorrectionMemoryRepository
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentRemindersRepository
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentQueries
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentCommands
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentCreation
import com.rafaelpaula.beamdocs.documents.domain.repository.PendingDocuments
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentOcrState
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentDeletion
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentMaintenance
import com.rafaelpaula.beamdocs.folders.domain.repository.FoldersRepository
import com.rafaelpaula.beamdocs.documents.domain.repository.PendingScanSessionRepository
import com.rafaelpaula.beamdocs.documents.domain.repository.RestoredWorkspaceRepository
import com.rafaelpaula.beamdocs.documents.domain.usecase.FinalizedPendingScanDocumentVerifier
import com.rafaelpaula.beamdocs.documents.domain.usecase.VerifyFinalizedPendingScanDocumentUseCase
import com.rafaelpaula.beamdocs.settings.data.DataStoreSettingsRepository
import com.rafaelpaula.beamdocs.settings.data.DataStoreSmartNamingShadowStatsRepository
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

/**
 * Repository and settings contracts bound to their implementations. Artifact and
 * storage plumbing lives in [ArtifactModule] and [SecureStorageModule]; anything
 * that schedules work lives in [SchedulerModule].
 */
@Module
@InstallIn(SingletonComponent::class)
abstract class RepositoryModule {

    @Binds
    @Singleton
    abstract fun bindDocumentPdfAccess(
        impl: DocumentPdfSelector
    ): DocumentPdfAccess

    /**
     * One [DocumentsRepositoryImpl] behind every document role except [DocumentDeletion], which
     * [DocumentDeletionImpl] owns, and [DocumentOcrState], which [DocumentOcrStateImpl] owns: each class is a `@Singleton`, so each unscoped binding below
     * hands out that same instance.
     */
    @Binds
    abstract fun bindDocumentQueries(impl: DocumentsRepositoryImpl): DocumentQueries

    @Binds
    abstract fun bindDocumentCommands(impl: DocumentsRepositoryImpl): DocumentCommands

    @Binds
    abstract fun bindDocumentCreation(impl: DocumentsRepositoryImpl): DocumentCreation

    @Binds
    abstract fun bindPendingDocuments(impl: DocumentsRepositoryImpl): PendingDocuments

    @Binds
    abstract fun bindDocumentOcrState(impl: DocumentOcrStateImpl): DocumentOcrState

    @Binds
    abstract fun bindDocumentDeletion(impl: DocumentDeletionImpl): DocumentDeletion

    @Binds
    abstract fun bindDocumentMaintenance(impl: DocumentsRepositoryImpl): DocumentMaintenance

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
    abstract fun bindFinalizedPendingScanDocumentVerifier(
        impl: VerifyFinalizedPendingScanDocumentUseCase
    ): FinalizedPendingScanDocumentVerifier

    @Binds
    @Singleton
    abstract fun bindStringResourceProvider(
        impl: com.rafaelpaula.beamdocs.platform.StringResourceProviderImpl
    ): com.rafaelpaula.beamdocs.core.platform.StringResourceProvider

    @Binds
    @Singleton
    abstract fun bindSystemTimeChangeSignals(
        impl: com.rafaelpaula.beamdocs.platform.SystemTimeChangeSignalsImpl
    ): com.rafaelpaula.beamdocs.core.platform.SystemTimeChangeSignals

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
    abstract fun bindDocumentNamingSettings(
        impl: DataStoreSettingsRepository
    ): DocumentNamingSettings

    @Binds
    @Singleton
    abstract fun bindSmartNamingShadowStatsRepository(
        impl: DataStoreSmartNamingShadowStatsRepository
    ): SmartNamingShadowStatsRepository
}
