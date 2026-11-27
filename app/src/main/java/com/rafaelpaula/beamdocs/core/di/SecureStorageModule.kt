package com.rafaelpaula.beamdocs.core.di

import com.rafaelpaula.beamdocs.core.file.AndroidKeystoreDocumentEncryptionKeyProvider
import com.rafaelpaula.beamdocs.core.file.AndroidSensitiveOperationCacheCleaner
import com.rafaelpaula.beamdocs.core.file.AndroidTextArtifactStorageLayout
import com.rafaelpaula.beamdocs.core.file.DocumentEncryptionKeyProvider
import com.rafaelpaula.beamdocs.core.file.EditingBaseLeftoverOwner
import com.rafaelpaula.beamdocs.core.file.EncryptedSecureDocumentStore
import com.rafaelpaula.beamdocs.core.file.ExternalScannerCache
import com.rafaelpaula.beamdocs.core.file.FileSystemOrphanTextArtifactStore
import com.rafaelpaula.beamdocs.core.file.FileSystemOrphanThumbnailStore
import com.rafaelpaula.beamdocs.core.file.FileSystemRetiredOcrCacheArtifactStore
import com.rafaelpaula.beamdocs.core.file.FirstPagePreviewTempOwner
import com.rafaelpaula.beamdocs.core.file.OrphanTextArtifactStore
import com.rafaelpaula.beamdocs.core.file.OrphanThumbnailStore
import com.rafaelpaula.beamdocs.core.file.PdfViewerSessionGateway
import com.rafaelpaula.beamdocs.core.file.PdfViewerSessionManager
import com.rafaelpaula.beamdocs.core.file.PlaintextPdfLeftoverOwner
import com.rafaelpaula.beamdocs.core.file.PlaintextThumbnailLeftoverOwner
import com.rafaelpaula.beamdocs.core.file.ProcessLeftoverOwner
import com.rafaelpaula.beamdocs.core.file.ProcessLeftoverSweep
import com.rafaelpaula.beamdocs.core.file.ReadablePdfDecryptTempOwner
import com.rafaelpaula.beamdocs.core.file.RetiredOcrCacheArtifactStore
import com.rafaelpaula.beamdocs.core.file.SecureDocumentStore
import com.rafaelpaula.beamdocs.core.file.SecureTextArtifactTempOwner
import com.rafaelpaula.beamdocs.core.file.TextArtifactStorageLayout
import com.rafaelpaula.beamdocs.core.security.SensitiveOperationCacheCleaner
import com.rafaelpaula.beamdocs.scanner.cache.AndroidScannerOutputCleaner
import com.rafaelpaula.beamdocs.scanner.cache.MlKitScannerAppLockCache
import com.rafaelpaula.beamdocs.scanner.cache.MlKitScannerOutputOwner
import com.rafaelpaula.beamdocs.scanner.scannerapi.ScannerOutputCleaner
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.IntoSet
import javax.inject.Singleton

/**
 * Encrypted document storage and the boundaries around it: the key provider, the
 * text-artifact layout, orphan text artifacts and the sensitive-cache cleaner, which also sweeps
 * the plaintext temps a killed process left behind. Each `:core:storage` temp family joins that
 * sweep here; the signature temp joins it from `SignaturesBindingModule`. The ML Kit scanner's
 * cleaner, leftover owner and App Lock directory come from `:core:scanner` (SEC2i-b).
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
    abstract fun bindTextArtifactStorageLayout(
        impl: AndroidTextArtifactStorageLayout
    ): TextArtifactStorageLayout

    @Binds
    @Singleton
    abstract fun bindOrphanTextArtifactStore(
        impl: FileSystemOrphanTextArtifactStore
    ): OrphanTextArtifactStore

    @Binds
    @Singleton
    abstract fun bindOrphanThumbnailStore(
        impl: FileSystemOrphanThumbnailStore
    ): OrphanThumbnailStore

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
    abstract fun bindProcessLeftoverSweep(
        impl: AndroidSensitiveOperationCacheCleaner
    ): ProcessLeftoverSweep

    @Binds
    @IntoSet
    abstract fun bindReadablePdfDecryptTempOwner(impl: ReadablePdfDecryptTempOwner): ProcessLeftoverOwner

    @Binds
    @IntoSet
    abstract fun bindFirstPagePreviewTempOwner(impl: FirstPagePreviewTempOwner): ProcessLeftoverOwner

    @Binds
    @IntoSet
    abstract fun bindSecureTextArtifactTempOwner(impl: SecureTextArtifactTempOwner): ProcessLeftoverOwner

    @Binds
    @IntoSet
    abstract fun bindPlaintextPdfLeftoverOwner(impl: PlaintextPdfLeftoverOwner): ProcessLeftoverOwner

    @Binds
    @IntoSet
    abstract fun bindPlaintextThumbnailLeftoverOwner(impl: PlaintextThumbnailLeftoverOwner): ProcessLeftoverOwner

    @Binds
    @IntoSet
    abstract fun bindEditingBaseLeftoverOwner(impl: EditingBaseLeftoverOwner): ProcessLeftoverOwner

    @Binds
    @IntoSet
    abstract fun bindMlKitScannerOutputOwner(impl: MlKitScannerOutputOwner): ProcessLeftoverOwner

    /** SEC2i-b: the App Lock wipe reaches the ML Kit directory only through this contribution. */
    @Binds
    @IntoSet
    abstract fun bindMlKitScannerAppLockCache(impl: MlKitScannerAppLockCache): ExternalScannerCache

    @Binds
    @Singleton
    abstract fun bindScannerOutputCleaner(impl: AndroidScannerOutputCleaner): ScannerOutputCleaner

    @Binds
    @Singleton
    abstract fun bindPdfViewerSessionGateway(
        impl: PdfViewerSessionManager
    ): PdfViewerSessionGateway
}
