package com.rafaelpaula.beamdocs.core.di

import com.rafaelpaula.beamdocs.backup.data.WorkManagerAutoBackupScheduler
import com.rafaelpaula.beamdocs.backup.domain.AutoBackupScheduler
import com.rafaelpaula.beamdocs.core.platform.postscan.PendingScanSessionFinalizeScheduler
import com.rafaelpaula.beamdocs.core.platform.postscan.PendingScanSessionFinalizeWorkMonitor
import com.rafaelpaula.beamdocs.documents.data.worker.WorkManagerDocumentStorageMigrationScheduler
import com.rafaelpaula.beamdocs.documents.data.worker.WorkManagerDocumentThumbnailRepairScheduler
import com.rafaelpaula.beamdocs.documents.data.worker.WorkManagerPendingScanSessionFinalizeScheduler
import com.rafaelpaula.beamdocs.documents.data.worker.WorkManagerReminderScheduler
import com.rafaelpaula.beamdocs.documents.domain.migration.ArtifactMaterializationScheduler
import com.rafaelpaula.beamdocs.documents.domain.migration.DocumentStorageMigrationScheduler
import com.rafaelpaula.beamdocs.documents.domain.ocr.OcrScheduler
import com.rafaelpaula.beamdocs.documents.domain.reminders.ReminderScheduler
import com.rafaelpaula.beamdocs.documents.domain.usecase.DocumentThumbnailRepairScheduler
import com.rafaelpaula.beamdocs.ocr.data.worker.WorkManagerOcrScheduler
import com.rafaelpaula.beamdocs.worker.WorkManagerArtifactMaterializationScheduler
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

/**
 * Every domain scheduling contract answered by a WorkManager implementation.
 */
@Module
@InstallIn(SingletonComponent::class)
abstract class SchedulerModule {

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
}
