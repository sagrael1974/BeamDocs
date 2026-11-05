package com.rafaelpaula.beamdocs.documents.data.local

import android.database.Cursor
import androidx.sqlite.db.SupportSQLiteDatabase
import com.rafaelpaula.beamdocs.core.artifact.ArtifactId
import com.rafaelpaula.beamdocs.core.artifact.ArtifactRefCodec
import com.rafaelpaula.beamdocs.core.artifact.DocumentPdfRef
import com.rafaelpaula.beamdocs.core.artifact.DocumentTextArtifactRef
import com.rafaelpaula.beamdocs.core.artifact.DocumentThumbnailRef
import com.rafaelpaula.beamdocs.core.artifact.StagedPdfRef
import java.util.UUID

/**
 * Synthetic rows for a schema-33 database opened through `MigrationTestHelper`, written in plain SQL
 * because the version-34 DAOs and entities no longer describe that schema. Every value is
 * invented; nothing here comes from a real library.
 */
internal object Version33Rows {

    const val PATH = "/data/user/0/com.rafaelpaula.beamdocs/files/Documents/a.pdf"

    fun newId(): ArtifactId = ArtifactId(UUID.randomUUID().toString())
    fun pdfRef(): String = ArtifactRefCodec.encode(DocumentPdfRef(newId()))
    fun thumbRef(): String = ArtifactRefCodec.encode(DocumentThumbnailRef(newId()))
    fun textRef(): String = ArtifactRefCodec.encode(DocumentTextArtifactRef(newId()))
    fun stagedRef(): String = ArtifactRefCodec.encode(StagedPdfRef(newId()))

    fun document(
        db: SupportSQLiteDatabase,
        id: Long,
        fileUri: String = pdfRef(),
        thumbnailUri: String? = null,
        currentPdfRef: String? = null,
        editingPayloadRef: String? = null,
        signatureSnapshotRef: String? = null,
        sourceThumbnailRef: String? = null,
        folderId: Long? = null
    ) {
        db.execSQL(
            "INSERT INTO documents (id, fileName, fileUri, thumbnailUri, createdAt, pageCount, " +
                "ocrStatus, folderId, requiresSignature, sourceType, namingSuppressedFieldCount, " +
                "isFavorite, isPending, nameSource, revisionNumber, currentPdfRef, editingPayloadRef, " +
                "signatureSnapshotRef, sourceThumbnailRef) " +
                "VALUES (?, ?, ?, ?, 1000, 1, 'DONE', ?, 0, 'scan', 0, 1, 0, 'USER', 2, ?, ?, ?, ?)",
            arrayOf<Any?>(
                id, "Document $id.pdf", fileUri, thumbnailUri, folderId,
                currentPdfRef, editingPayloadRef, signatureSnapshotRef, sourceThumbnailRef
            )
        )
    }

    fun ocrArtifact(db: SupportSQLiteDatabase, documentId: Long, layoutJson: String) {
        db.execSQL(
            "INSERT INTO document_ocr_artifacts (documentId, status, needsReprocess, artifactVersion, " +
                "layoutVersion, readingOrderVersion, derivedTextVersion, layoutHash, layoutJson, " +
                "extractedTextSnapshot, qualitySummaryJson, createdAt, updatedAt) " +
                "VALUES (?, 'SUCCESS', 0, 1, 1, 1, 1, 'hash', ?, 'inline text', NULL, 1000, 2000)",
            arrayOf<Any?>(documentId, layoutJson)
        )
    }

    fun reminder(db: SupportSQLiteDatabase, reminderId: String, documentId: Long) {
        db.execSQL(
            "INSERT INTO document_reminders (reminderId, documentId, title, dueDate, reminderTime, " +
                "reminderOption, source, isPending, createdAt, updatedAt) " +
                "VALUES (?, ?, 'Pay', '2026-12-01', '09:00', 'ON_DAY', 'MANUAL', 0, 1000, 2000)",
            arrayOf<Any?>(reminderId, documentId)
        )
    }

    fun folder(db: SupportSQLiteDatabase, id: Long, name: String) {
        db.execSQL(
            "INSERT INTO folders (id, name, createdAt, isPinned) VALUES (?, ?, 1000, 1)",
            arrayOf<Any?>(id, name)
        )
    }

    fun folderPreference(db: SupportSQLiteDatabase, folderId: Long) {
        db.execSQL(
            "INSERT INTO folder_preferences (category, folderId, count, lastUsedAt) VALUES ('INVOICE', ?, 3, 1000)",
            arrayOf<Any?>(folderId)
        )
    }

    fun correctionPreference(db: SupportSQLiteDatabase, folderId: Long) {
        db.execSQL(
            "INSERT INTO document_correction_preferences (analysisType, normalizedIssuerKey, " +
                "normalizedTitleKey, folderId, count, createdAt, lastUsedAt) " +
                "VALUES ('INVOICE', 'issuer', 'title', ?, 2, 1000, 2000)",
            arrayOf<Any?>(folderId)
        )
    }

    fun correctionMemoryRule(db: SupportSQLiteDatabase, ruleId: String) {
        db.execSQL(
            "INSERT INTO document_correction_memory_rules (ruleId, analysisType, normalizedIssuerKey, " +
                "normalizedTitleKey, targetKind, targetKey, positiveCount, negativeCount, createdAt, " +
                "lastUsedAt) VALUES (?, 'INVOICE', 'issuer', 'title', 'FOLDER', 'f', 4, 1, 1000, 2000)",
            arrayOf<Any?>(ruleId)
        )
    }

    fun session(
        db: SupportSQLiteDatabase,
        sessionId: String = UUID.randomUUID().toString(),
        stagedPdfRef: String = stagedRef(),
        thumbnailRef: String? = null
    ) {
        db.execSQL(
            "INSERT INTO pending_scan_sessions (sessionId, sourceType, stagedPdfRef, displayName, " +
                "pageCount, requiresSignature, status, thumbnailRef, createdAt, updatedAt) " +
                "VALUES (?, 'SCAN', ?, 'Scan', 1, 0, 'READY_FOR_REVIEW', ?, 1000, 2000)",
            arrayOf<Any?>(sessionId, stagedPdfRef, thumbnailRef)
        )
    }

    fun registry(
        db: SupportSQLiteDatabase,
        state: String,
        ownerType: String?,
        ownerId: String?,
        storageKey: String? = null
    ) {
        db.execSQL(
            "INSERT INTO artifact_registry (artifactId, kind, state, storageKey, ownerType, ownerId, " +
                "updatedAt) VALUES (?, 'dpdf', ?, ?, ?, ?, 0)",
            arrayOf<Any?>(newId().value, state, storageKey, ownerType, ownerId)
        )
    }

    fun journal(db: SupportSQLiteDatabase, intentId: String, createdAt: Long) {
        db.execSQL(
            "INSERT INTO artifact_commit_journal (intentId, artifactId, kind, storageKey, createdAt) " +
                "VALUES (?, ?, 'dpdf', 'k', ?)",
            arrayOf<Any?>(intentId, newId().value, createdAt)
        )
    }

    /** One row in the named dropped table; [documentId] must exist for the derived cache. */
    fun droppedTableRow(db: SupportSQLiteDatabase, table: String, documentId: Long) {
        when (table) {
            "document_ocr_derived_caches" -> db.execSQL(
                "INSERT INTO document_ocr_derived_caches (documentId, sourceLayoutHash, " +
                    "entityExtractorVersion, segmenterVersion, intelligenceVersion, entitiesJson, " +
                    "segmentsJson, createdAt, updatedAt) VALUES (?, 'h', 1, 1, 1, NULL, NULL, 0, 0)",
                arrayOf<Any?>(documentId)
            )
            "pending_artifact_locators" -> db.execSQL(
                "INSERT INTO pending_artifact_locators (artifactId, locator) VALUES ('a', ?)",
                arrayOf<Any?>(PATH)
            )
            "pending_smart_summary_cleanup" -> db.execSQL(
                "INSERT INTO pending_smart_summary_cleanup (documentId, locator) VALUES (?, ?)",
                arrayOf<Any?>(documentId, PATH)
            )
            "legacy_artifact_delete_intents" -> db.execSQL(
                "INSERT INTO legacy_artifact_delete_intents (intentId, kind, artifactId, createdAt, " +
                    "lastAttemptAt) VALUES ('i', 'dpdf', NULL, 0, 0)"
            )
            else -> error("not a dropped table: $table")
        }
    }

    /**
     * Every user table and its rows, each row rendered in column order and the rows sorted, so two
     * reads of the same content compare equal whatever order SQLite returns them in.
     */
    fun contents(query: (String) -> Cursor): Map<String, List<String>> {
        val tables = query(
            "SELECT name FROM sqlite_master WHERE type = 'table' AND name NOT LIKE 'sqlite_%' " +
                "AND name NOT IN ('android_metadata', 'room_master_table') ORDER BY name"
        ).use { cursor -> buildList { while (cursor.moveToNext()) add(cursor.getString(0)) } }
        return tables.associateWith { table ->
            query("SELECT * FROM `$table`").use { cursor ->
                buildList {
                    while (cursor.moveToNext()) {
                        add((0 until cursor.columnCount).joinToString("|") { index ->
                            "${cursor.getColumnName(index)}=${valueOf(cursor, index)}"
                        })
                    }
                }.sorted()
            }
        }
    }

    private fun valueOf(cursor: Cursor, index: Int): String = when (cursor.getType(index)) {
        Cursor.FIELD_TYPE_NULL -> "null"
        Cursor.FIELD_TYPE_INTEGER -> "i:${cursor.getLong(index)}"
        Cursor.FIELD_TYPE_FLOAT -> "f:${cursor.getDouble(index)}"
        Cursor.FIELD_TYPE_BLOB -> "b:${cursor.getBlob(index).contentToString()}"
        else -> "s:${cursor.getString(index)}"
    }
}
