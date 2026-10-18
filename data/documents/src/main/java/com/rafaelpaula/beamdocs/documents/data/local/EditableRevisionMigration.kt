package com.rafaelpaula.beamdocs.documents.data.local

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/** SQL only: an old flattened copy is its own source, never a link to another row's clean PDF. */
internal object EditableRevisionMigration : Migration(32, 33) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE documents ADD COLUMN revisionNumber INTEGER NOT NULL DEFAULT 0")
        db.execSQL("ALTER TABLE documents ADD COLUMN currentPdfRef TEXT DEFAULT NULL")
        db.execSQL("ALTER TABLE documents ADD COLUMN editingPayloadRef TEXT DEFAULT NULL")
        db.execSQL("ALTER TABLE documents ADD COLUMN signatureSnapshotRef TEXT DEFAULT NULL")
        db.execSQL("ALTER TABLE documents ADD COLUMN sourceThumbnailRef TEXT DEFAULT NULL")
        db.execSQL("UPDATE documents SET signatureSourceDocumentId = NULL")
    }
}
