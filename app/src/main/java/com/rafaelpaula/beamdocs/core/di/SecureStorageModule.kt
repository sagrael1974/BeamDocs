package com.rafaelpaula.beamdocs.core.di

import com.rafaelpaula.beamdocs.core.file.AndroidKeystoreDocumentEncryptionKeyProvider
import com.rafaelpaula.beamdocs.core.file.AndroidLegacyDeletionStorageLayout
import com.rafaelpaula.beamdocs.core.file.AndroidSensitiveOperationCacheCleaner
import com.rafaelpaula.beamdocs.core.file.DocumentEncryptionKeyProvider
import com.rafaelpaula.beamdocs.core.file.EncryptedLegacyDeletionIntentStore
import com.rafaelpaula.beamdocs.core.file.EncryptedSecureDocumentStore
import com.rafaelpaula.beamdocs.core.file.FileSystemOrphanTextArtifactStore
import com.rafaelpaula.beamdocs.core.file.FileSystemRetiredOcrCacheArtifactStore
import com.rafaelpaula.beamdocs.core.file.LegacyDeletionIntentStore
import com.rafaelpaula.beamdocs.core.file.LegacyDeletionStorageLayout
import com.rafaelpaula.beamdocs.core.file.OrphanTextArtifactStore
import com.rafaelpaula.beamdocs.core.file.PdfViewerSessionGateway
import com.rafaelpaula.beamdocs.core.file.PdfViewerSessionManager
import com.rafaelpaula.beamdocs.core.file.RetiredOcrCacheArtifactStore
import com.rafaelpaula.beamdocs.core.file.SecureDocumentMigrationStore
import com.rafaelpaula.beamdocs.core.file.SecureDocumentStore
import com.rafaelpaula.beamdocs.core.security.SensitiveOperationCacheCleaner
import com.rafaelpaula.beamdocs.documents.data.export.SafPdfDestinationWriter
import com.rafaelpaula.beamdocs.documents.domain.export.PdfDestinationWriter
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

/**
 * Encrypted document storage and the boundaries around it: the key provider, the
 * legacy deletion journal, orphan text artifacts, the sensitive-cache cleaner and
 * the SAF export writer.
 */
@Module
@InstallIn(SingletonComponent::class)
abstract class SecureStorageModule {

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
    abstract fun bindRetiredOcrCacheArtifactStore(
        impl: FileSystemRetiredOcrCacheArtifactStore
    ): RetiredOcrCacheArtifactStore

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
    abstract fun bindPdfDestinationWriter(
        impl: SafPdfDestinationWriter
    ): PdfDestinationWriter

    @Binds
    @Singleton
    abstract fun bindPdfViewerSessionGateway(
        impl: PdfViewerSessionManager
    ): PdfViewerSessionGateway
}
