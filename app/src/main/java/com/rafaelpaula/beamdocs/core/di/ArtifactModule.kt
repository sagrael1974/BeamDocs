package com.rafaelpaula.beamdocs.core.di

import com.rafaelpaula.beamdocs.core.artifact.ArtifactRegistry
import com.rafaelpaula.beamdocs.core.file.DocumentArtifactStore
import com.rafaelpaula.beamdocs.documents.data.artifact.A4CopyRegistrar
import com.rafaelpaula.beamdocs.documents.data.artifact.ArtifactCommitStore
import com.rafaelpaula.beamdocs.documents.data.artifact.DocumentDeleter
import com.rafaelpaula.beamdocs.documents.data.artifact.DocumentDeletionCoordinator
import com.rafaelpaula.beamdocs.documents.data.artifact.DocumentDeletionSnapshotReader
import com.rafaelpaula.beamdocs.documents.data.artifact.DocumentDeletionStore
import com.rafaelpaula.beamdocs.documents.data.artifact.DocumentRevisionReader
import com.rafaelpaula.beamdocs.documents.data.artifact.DocumentRevisionRows
import com.rafaelpaula.beamdocs.documents.data.artifact.DocumentThumbnailRows
import com.rafaelpaula.beamdocs.documents.data.artifact.RevisionAssetReader
import com.rafaelpaula.beamdocs.documents.data.artifact.PendingScanDocumentRegistrar
import com.rafaelpaula.beamdocs.documents.data.local.artifact.ArtifactCommitJournalStore
import com.rafaelpaula.beamdocs.documents.data.local.artifact.ArtifactMaterializationStore
import com.rafaelpaula.beamdocs.documents.data.local.artifact.LegacyDeletionRecords
import com.rafaelpaula.beamdocs.documents.data.local.artifact.PendingScanArtifactAccess
import com.rafaelpaula.beamdocs.documents.data.local.artifact.RegistryPendingScanArtifactAccess
import com.rafaelpaula.beamdocs.documents.data.local.artifact.RoomArtifactCommitJournalStore
import com.rafaelpaula.beamdocs.documents.data.local.artifact.RoomArtifactCommitStore
import com.rafaelpaula.beamdocs.documents.data.local.artifact.RoomArtifactMaterializationStore
import com.rafaelpaula.beamdocs.documents.data.local.artifact.RoomArtifactRegistry
import com.rafaelpaula.beamdocs.documents.data.local.artifact.RoomDocumentArtifactStore
import com.rafaelpaula.beamdocs.documents.data.local.artifact.RoomDocumentDeletionSnapshotReader
import com.rafaelpaula.beamdocs.documents.data.local.artifact.RoomDocumentDeletionStore
import com.rafaelpaula.beamdocs.documents.data.local.artifact.RoomDocumentRevisionRows
import com.rafaelpaula.beamdocs.documents.data.local.artifact.RoomDocumentThumbnailRows
import com.rafaelpaula.beamdocs.documents.data.local.artifact.RoomLegacyDeletionRecords
import com.rafaelpaula.beamdocs.documents.data.local.artifact.OcrDerivedCacheRows
import com.rafaelpaula.beamdocs.documents.data.local.artifact.RoomOcrDerivedCacheRows
import com.rafaelpaula.beamdocs.documents.data.local.artifact.RoomSmartSummaryCleanupStore
import com.rafaelpaula.beamdocs.documents.data.local.artifact.SmartSummaryCleanupStore
import com.rafaelpaula.beamdocs.documents.data.repository.DocumentThumbnailRepair
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentA4CopyWriter
import com.rafaelpaula.beamdocs.documents.domain.repository.PendingScanDocumentWriter
import com.rafaelpaula.beamdocs.documents.domain.usecase.DocumentThumbnailRepairer
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

/**
 * The artifact registry and everything that writes through it: the commit
 * journal, materialization, the deletion coordinator and its Room-backed stores.
 */
@Module
@InstallIn(SingletonComponent::class)
abstract class ArtifactModule {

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
    abstract fun bindRevisionAssetReader(
        impl: DocumentRevisionReader
    ): RevisionAssetReader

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
    abstract fun bindOcrDerivedCacheRows(
        impl: RoomOcrDerivedCacheRows
    ): OcrDerivedCacheRows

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
    abstract fun bindDocumentRevisionRows(
        impl: RoomDocumentRevisionRows
    ): DocumentRevisionRows

    @Binds
    @Singleton
    abstract fun bindDocumentThumbnailRows(
        impl: RoomDocumentThumbnailRows
    ): DocumentThumbnailRows

    @Binds
    @Singleton
    abstract fun bindDocumentThumbnailRepairer(
        impl: DocumentThumbnailRepair
    ): DocumentThumbnailRepairer
}
