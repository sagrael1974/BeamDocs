package com.rafaelpaula.beamdocs.documents.data.local

import androidx.room.testing.MigrationTestHelper
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class EditableRevisionMigrationTest {
    @get:Rule val helper = MigrationTestHelper(
        InstrumentationRegistry.getInstrumentation(), AppDatabase::class.java
    )

    @Test fun migration32To33PreservesEachPdfAndMetadataWithoutFollowingLegacyLinks() {
        helper.createDatabase(DB, 32).apply {
            execSQL("INSERT INTO folders (id, name, createdAt, isPinned) VALUES (4, 'Folder', 1, 0)")
            (1..3).forEach { id ->
                execSQL(
                    "INSERT INTO documents (id, fileName, fileUri, thumbnailUri, createdAt, pageCount, " +
                        "ocrStatus, requiresSignature, signatureSourceDocumentId, sourceType, folderId, " +
                        "namingSuppressedFieldCount, isFavorite, isPending, nameSource, extractedText) " +
                        "VALUES (?, ?, ?, ?, 100, 2, 'DONE', 1, ?, 'scan', 4, 0, 1, 0, 'USER', 'OCR')",
                    arrayOf(id, "Document $id.pdf", "existing-$id.bdpdf", "existing-$id.bdthumb",
                        if (id == 1) null else 1)
                )
            }
            close()
        }
        helper.runMigrationsAndValidate(DB, 33, true, AppDatabase.MIGRATION_32_33).use { db ->
            db.query("SELECT * FROM documents ORDER BY id").use { rows ->
                assertEquals(3, rows.count)
                (1..3).forEach { id ->
                    assertTrue(rows.moveToNext())
                    assertEquals(id.toLong(), rows.getLong(rows.getColumnIndexOrThrow("id")))
                    assertEquals("existing-$id.bdpdf", rows.getString(rows.getColumnIndexOrThrow("fileUri")))
                    assertEquals("existing-$id.bdthumb", rows.getString(rows.getColumnIndexOrThrow("thumbnailUri")))
                    assertEquals("Document $id.pdf", rows.getString(rows.getColumnIndexOrThrow("fileName")))
                    assertEquals("OCR", rows.getString(rows.getColumnIndexOrThrow("extractedText")))
                    assertEquals("DONE", rows.getString(rows.getColumnIndexOrThrow("ocrStatus")))
                    assertEquals(4, rows.getInt(rows.getColumnIndexOrThrow("folderId")))
                    assertEquals(1, rows.getInt(rows.getColumnIndexOrThrow("isFavorite")))
                    assertEquals(1, rows.getInt(rows.getColumnIndexOrThrow("requiresSignature")))
                    assertEquals(100, rows.getInt(rows.getColumnIndexOrThrow("createdAt")))
                    assertEquals(0, rows.getInt(rows.getColumnIndexOrThrow("revisionNumber")))
                    listOf("currentPdfRef", "editingPayloadRef", "signatureSnapshotRef", "sourceThumbnailRef",
                        "signatureSourceDocumentId").forEach { column ->
                        assertTrue(rows.isNull(rows.getColumnIndexOrThrow(column)))
                    }
                }
            }
        }
    }

    private companion object { const val DB = "editable-revision-migration" }
}
