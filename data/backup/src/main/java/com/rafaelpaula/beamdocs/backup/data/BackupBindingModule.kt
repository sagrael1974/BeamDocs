package com.rafaelpaula.beamdocs.backup.data

import com.rafaelpaula.beamdocs.core.platform.backup.BackupRepository
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class BackupBindingModule {
    @Binds
    @Singleton
    abstract fun bindBackupRepository(repository: DataBackupRepository): BackupRepository

    @Binds
    abstract fun bindSavedSignatureImageDecoder(decoder: AndroidSavedSignatureImageDecoder): SavedSignatureImageDecoder
}
