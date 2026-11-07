package com.rafaelpaula.beamdocs.documents.data.local

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import com.rafaelpaula.beamdocs.documents.data.local.artifact.ArtifactCommitJournalDao
import com.rafaelpaula.beamdocs.documents.data.local.artifact.ArtifactCommitJournalEntity
import com.rafaelpaula.beamdocs.documents.data.local.artifact.ArtifactOwnerReferenceDao
import com.rafaelpaula.beamdocs.documents.data.local.artifact.ArtifactRegistryDao
import com.rafaelpaula.beamdocs.documents.data.local.artifact.ArtifactRegistryEntity

@Database(
    entities = [
        DocumentEntity::class,
        DocumentOcrArtifactEntity::class,
        DocumentReminderEntity::class,
        FolderEntity::class,
        FolderPreferenceEntity::class,
        DocumentCorrectionPreferenceEntity::class,
        DocumentCorrectionMemoryRuleEntity::class,
        PendingScanSessionEntity::class,
        ArtifactRegistryEntity::class,
        ArtifactCommitJournalEntity::class
    ],
    version = 35,
    exportSchema = true
)
@TypeConverters(Converters::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun documentsDao(): DocumentsDao
    abstract fun documentOcrArtifactDao(): DocumentOcrArtifactDao
    abstract fun documentReminderDao(): DocumentReminderDao
    abstract fun folderDao(): FolderDao
    abstract fun folderPreferenceDao(): FolderPreferenceDao
    abstract fun documentCorrectionPreferenceDao(): DocumentCorrectionPreferenceDao
    abstract fun pendingScanSessionDao(): PendingScanSessionDao
    abstract fun artifactRegistryDao(): ArtifactRegistryDao
    abstract fun artifactCommitJournalDao(): ArtifactCommitJournalDao
    abstract fun artifactOwnerReferenceDao(): ArtifactOwnerReferenceDao

    companion object {
        /**
         * The only supported upgrade (maintainability plan, D3 group 5): from version 33, the one
         * version a kept install has ever reached. The migrations 1 -> 33 were removed with it, so an
         * older database cannot open; that is deliberate, and it never falls back to a destructive
         * migration.
         */
        val MIGRATION_33_34: Migration = Migration33To34

        /** BK0a: the document type provenance column, every existing row `AUTO`. */
        val MIGRATION_34_35: Migration = Migration34To35

        /** Every migration, as one list, so the Hilt provider and the tests reach the same set. */
        val ALL_MIGRATIONS: Array<Migration> = arrayOf(MIGRATION_33_34, MIGRATION_34_35)
    }
}
