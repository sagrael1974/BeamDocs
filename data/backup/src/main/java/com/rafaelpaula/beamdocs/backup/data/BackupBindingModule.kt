package com.rafaelpaula.beamdocs.backup.data

import com.rafaelpaula.beamdocs.core.file.LiveRunLeftoverOwner
import com.rafaelpaula.beamdocs.core.platform.backup.BackupRepository
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.IntoSet
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class BackupBindingModule {
    @Binds
    @Singleton
    abstract fun bindBackupRepository(repository: DataBackupRepository): BackupRepository

    @Binds
    abstract fun bindSavedSignatureImageDecoder(decoder: AndroidSavedSignatureImageDecoder): SavedSignatureImageDecoder

    /** The startup sweep removes dead restore runs' staging files through the same registry the restores use. */
    @Binds
    @IntoSet
    abstract fun bindRestoreStagingRuns(impl: RestoreStagingRuns): LiveRunLeftoverOwner
}
