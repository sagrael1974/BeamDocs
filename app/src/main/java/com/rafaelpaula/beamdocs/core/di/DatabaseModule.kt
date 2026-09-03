package com.rafaelpaula.beamdocs.core.di

import android.content.Context
import androidx.room.Room
import com.rafaelpaula.beamdocs.documents.data.local.AppDatabase
import com.rafaelpaula.beamdocs.documents.data.local.DocumentCorrectionPreferenceDao
import com.rafaelpaula.beamdocs.documents.data.local.DocumentOcrArtifactDao
import com.rafaelpaula.beamdocs.documents.data.local.DocumentReminderDao
import com.rafaelpaula.beamdocs.documents.data.local.DocumentsDao
import com.rafaelpaula.beamdocs.documents.data.local.FolderDao
import com.rafaelpaula.beamdocs.documents.data.local.FolderPreferenceDao
import com.rafaelpaula.beamdocs.documents.data.local.PendingScanSessionDao
import com.rafaelpaula.beamdocs.documents.data.local.artifact.ArtifactCommitJournalDao
import com.rafaelpaula.beamdocs.documents.data.local.artifact.ArtifactEscrowDao
import com.rafaelpaula.beamdocs.documents.data.local.artifact.ArtifactOwnerReferenceDao
import com.rafaelpaula.beamdocs.documents.data.local.artifact.ArtifactRegistryDao
import com.rafaelpaula.beamdocs.documents.data.local.artifact.LegacyArtifactDeleteIntentDao
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

/**
 * The Room database and the DAOs it hands out. Nothing else belongs here: a DAO
 * provider is a one-line delegation, and mixing them with platform singletons is
 * what grew the single app module past 500 lines.
 */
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
        ).addMigrations(*AppDatabase.ALL_MIGRATIONS).build()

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
}
