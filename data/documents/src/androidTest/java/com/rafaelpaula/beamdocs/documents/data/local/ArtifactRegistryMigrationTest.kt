package com.rafaelpaula.beamdocs.documents.data.local

import androidx.room.migration.Migration
import androidx.room.testing.MigrationTestHelper
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.rafaelpaula.beamdocs.core.artifact.ArtifactId
import com.rafaelpaula.beamdocs.core.artifact.ArtifactIdFactory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Slice 4B. The migration is one-way for the user — no shipped build downgrades to 23 — so
 * restart-safety and idempotence are entry conditions for the commit, not nice-to-haves.
 */
@RunWith(AndroidJUnit4::class)
class ArtifactRegistryMigrationTest {

    @get:Rule
    val helper = MigrationTestHelper(
        InstrumentationRegistry.getInstrumentation(),
        AppDatabase::class.java
    )

    @Test
    fun migrate24To25AddsNullableStorageKeyWithoutChangingPendingRows() {
        helper.createDatabase(TEST_DB_24_25, 24).apply {
            execSQL(
                "INSERT INTO artifact_registry (artifactId, kind, state, ownerType, ownerId, updatedAt) " +
                    "VALUES ('$SURVIVING_ID', 'dpdf', 'MIGRATION_PENDING', 'DOCUMENT_PDF', '1', 5)"
            )
            close()
        }

        val db = helper.runMigrationsAndValidate(
            TEST_DB_24_25,
            25,
            true,
            AppDatabase.MIGRATION_24_25
        )

        db.query("SELECT storageKey, state, ownerId FROM artifact_registry WHERE artifactId = '$SURVIVING_ID'").use { cursor ->
            assertTrue(cursor.moveToFirst())
            assertTrue(cursor.isNull(0))
            assertEquals("MIGRATION_PENDING", cursor.getString(1))
            assertEquals("1", cursor.getString(2))
        }
    }

    /**
     * Slice S0-c0. The journal is the durable signal an interrupted ref-first commit leaves; an
     * upgrade that silently skipped the table would make recovery a no-op forever.
     */
    @Test
    fun migrate25To26CreatesAnEmptyCommitJournalAndKeepsRegistryRows() {
        helper.createDatabase(TEST_DB_25_26, 25).apply {
            execSQL(
                "INSERT INTO artifact_registry (artifactId, kind, state, storageKey, updatedAt) " +
                    "VALUES ('$SURVIVING_ID', 'dpdf', 'REGISTERED', 'dpdf-$SURVIVING_ID', 5)"
            )
            close()
        }

        val db = helper.runMigrationsAndValidate(
            TEST_DB_25_26,
            26,
            true,
            AppDatabase.MIGRATION_25_26
        )

        db.query("SELECT COUNT(*) FROM artifact_commit_journal").use { cursor ->
            assertTrue(cursor.moveToFirst())
            assertEquals(0, cursor.getInt(0))
        }
        db.query("SELECT state, storageKey FROM artifact_registry WHERE artifactId = '$SURVIVING_ID'").use { cursor ->
            assertTrue(cursor.moveToFirst())
            assertEquals("REGISTERED", cursor.getString(0))
            assertEquals("dpdf-$SURVIVING_ID", cursor.getString(1))
        }
    }

    /** The upgrade path is re-entered after an interrupted restart, so the step must be restart-safe. */
    @Test
    fun migrate25To26IsIdempotentWhenTheStepRunsAgain() {
        helper.createDatabase(TEST_DB_25_26_REPEAT, 25).apply { close() }

        val db = helper.runMigrationsAndValidate(
            TEST_DB_25_26_REPEAT,
            26,
            true,
            AppDatabase.MIGRATION_25_26
        )
        db.execSQL(
            "INSERT INTO artifact_commit_journal (intentId, artifactId, kind, storageKey, createdAt) " +
                "VALUES ('intent-1', '$SURVIVING_ID', 'dpdf', 'dpdf-$SURVIVING_ID', 7)"
        )

        AppDatabase.MIGRATION_25_26.migrate(db)

        db.query("SELECT intentId FROM artifact_commit_journal").use { cursor ->
            assertTrue(cursor.moveToFirst())
            assertEquals("intent-1", cursor.getString(0))
            assertFalse(cursor.moveToNext())
        }
    }

    @Test
    fun migrate23To24MintsOnePendingRefPerLegacyLocator() {
        helper.createDatabase(TEST_DB, 23).apply {
            seedVersion23Rows()
            close()
        }

        val db = helper.runMigrationsAndValidate(TEST_DB, 24, true, migration())

        assertEquals(
            mapOf(
                "DOCUMENT_PDF" to "dpdf",
                "DOCUMENT_THUMBNAIL" to "dthumb",
                "PENDING_SCAN_PDF" to "spdf",
                "PENDING_SCAN_THUMBNAIL" to "dthumb",
                "DOCUMENT_OCR_LAYOUT" to "dtext",
                "DOCUMENT_OCR_QUALITY_SUMMARY" to "dtext"
            ),
            db.ownerTypesToKinds()
        )

        db.query("SELECT artifactId, state, ownerId FROM artifact_registry").use { cursor ->
            var rows = 0
            while (cursor.moveToNext()) {
                rows += 1
                assertTrue(ArtifactId.isCanonical(cursor.getString(0)))
                assertEquals("MIGRATION_PENDING", cursor.getString(1))
                assertTrue(cursor.getString(2).isNotBlank())
            }
            assertEquals(6, rows)
        }

        assertEquals("1", db.ownerIdOf("DOCUMENT_PDF"))
        assertEquals("session-1", db.ownerIdOf("PENDING_SCAN_PDF"))
    }

    /**
     * `extractedTextSnapshot` holds the text inline here rather than a stored-artifact path. The
     * migration cannot ask the filesystem which one it is (ADR-3), so it matches the on-disk shape —
     * and inline text must not be given a ref it has no artifact for.
     */
    @Test
    fun migrate23To24LeavesInlineOcrTextAlone() {
        helper.createDatabase(TEST_DB, 23).apply {
            seedVersion23Rows()
            close()
        }

        val db = helper.runMigrationsAndValidate(TEST_DB, 24, true, migration())

        assertFalse(db.ownerTypesToKinds().containsKey("DOCUMENT_OCR_TEXT_SNAPSHOT"))
    }

    /**
     * A restart after a partially committed registry: one locator is already covered, the rest are
     * not. The re-run must adopt the existing row rather than mint a second ref for the same owner.
     */
    @Test
    fun migrate23To24IsRestartSafeWhenSomeRefsAlreadyExist() {
        helper.createDatabase(TEST_DB, 23).apply {
            seedVersion23Rows()
            execSQL(CREATE_REGISTRY_TABLE)
            execSQL(CREATE_REGISTRY_OWNER_INDEX)
            execSQL(
                "INSERT INTO artifact_registry " +
                    "(artifactId, kind, state, ownerType, ownerId, updatedAt) VALUES " +
                    "('$SURVIVING_ID', 'dpdf', 'MIGRATION_PENDING', 'DOCUMENT_PDF', '1', 5)"
            )
            close()
        }

        val db = helper.runMigrationsAndValidate(TEST_DB, 24, true, migration())

        assertEquals(6, db.registryRowCount())
        db.query(
            "SELECT artifactId, updatedAt FROM artifact_registry WHERE ownerType = 'DOCUMENT_PDF'"
        ).use { cursor ->
            assertTrue(cursor.moveToFirst())
            assertEquals(SURVIVING_ID, cursor.getString(0))
            assertEquals(5L, cursor.getLong(1))
            assertFalse(cursor.moveToNext())
        }
    }

    @Test
    fun migrate23To24IsIdempotentWhenTheStepRunsAgain() {
        helper.createDatabase(TEST_DB, 23).apply {
            seedVersion23Rows()
            close()
        }

        val db = helper.runMigrationsAndValidate(TEST_DB, 24, true, migration())
        val mintedIds = db.artifactIds()

        // A second application of the same step, which is what a re-entered upgrade path does.
        migration(startAt = 100).migrate(db)

        assertEquals(6, db.registryRowCount())
        assertEquals(mintedIds, db.artifactIds())
    }

    private fun migration(startAt: Int = 0): Migration =
        AppDatabase.artifactRegistryMigration(
            idFactory = SequentialArtifactIdFactory(startAt),
            nowMillis = { FIXED_NOW }
        )

    private fun SupportSQLiteDatabase.ownerTypesToKinds(): Map<String, String> {
        val result = mutableMapOf<String, String>()
        query("SELECT ownerType, kind FROM artifact_registry").use { cursor ->
            while (cursor.moveToNext()) {
                result[cursor.getString(0)] = cursor.getString(1)
            }
        }
        return result
    }

    private fun SupportSQLiteDatabase.ownerIdOf(ownerType: String): String? =
        query("SELECT ownerId FROM artifact_registry WHERE ownerType = '$ownerType'").use { cursor ->
            if (cursor.moveToFirst()) cursor.getString(0) else null
        }

    private fun SupportSQLiteDatabase.registryRowCount(): Int =
        query("SELECT COUNT(*) FROM artifact_registry").use { cursor ->
            cursor.moveToFirst()
            cursor.getInt(0)
        }

    private fun SupportSQLiteDatabase.artifactIds(): Set<String> {
        val ids = mutableSetOf<String>()
        query("SELECT artifactId FROM artifact_registry").use { cursor ->
            while (cursor.moveToNext()) ids += cursor.getString(0)
        }
        return ids
    }

    private fun SupportSQLiteDatabase.seedVersion23Rows() {
        execSQL(
            """
            INSERT INTO documents (
                id, fileName, fileUri, thumbnailUri, createdAt, pageCount, ocrStatus,
                requiresSignature, sourceType, namingSuppressedFieldCount, isFavorite, isPending,
                nameSource
            ) VALUES (
                1, 'invoice.pdf', '/data/SecureDocuments/invoice.bdpdf',
                '/data/SecureThumbnails/invoice.bdthumb', 100, 2, 'DONE', 0, 'scan', 0, 0, 0,
                'GENERATED'
            )
            """.trimIndent()
        )
        // A document without a thumbnail: no locator, therefore no ref.
        execSQL(
            """
            INSERT INTO documents (
                id, fileName, fileUri, createdAt, pageCount, ocrStatus, requiresSignature,
                sourceType, namingSuppressedFieldCount, isFavorite, isPending, nameSource
            ) VALUES (
                2, 'note.pdf', '', 110, 1, 'NONE', 0, 'scan', 0, 0, 0, 'USER'
            )
            """.trimIndent()
        )
        execSQL(
            """
            INSERT INTO pending_scan_sessions (
                sessionId, sourceType, stagedPdfRef, displayName, pageCount, requiresSignature,
                status, thumbnailRef, createdAt, updatedAt
            ) VALUES (
                'session-1', 'IMPORT', '/data/Staging/import.pdf', 'Import.pdf', 3, 0,
                'READY_FOR_REVIEW', '/data/Staging/import.bdthumb', 200, 210
            )
            """.trimIndent()
        )
        execSQL(
            """
            INSERT INTO document_ocr_artifacts (
                documentId, status, needsReprocess, artifactVersion, layoutVersion,
                readingOrderVersion, derivedTextVersion, layoutJson, extractedTextSnapshot,
                qualitySummaryJson, createdAt, updatedAt
            ) VALUES (
                1, 'READY', 0, 1, 1, 1, 1,
                '/data/user/0/app/files/SecureTextArtifacts/document_1_ocr_layout.bdtxt',
                '{"text":"inline, not a stored artifact"}',
                '/data/user/0/app/files/SecureTextArtifacts/document_1_ocr_quality_summary.bdtxt',
                300, 310
            )
            """.trimIndent()
        )
    }

    private class SequentialArtifactIdFactory(startAt: Int) : ArtifactIdFactory {
        private var next = startAt

        override fun newId(): ArtifactId =
            ArtifactId("00000000-0000-4000-8000-%012d".format(next++))
    }

    private companion object {
        const val TEST_DB = "beamdocs-artifact-registry-migration-test"
        const val TEST_DB_24_25 = "beamdocs-artifact-storage-key-migration-test"
        const val TEST_DB_25_26 = "beamdocs-artifact-commit-journal-migration-test"
        const val TEST_DB_25_26_REPEAT = "beamdocs-artifact-commit-journal-restart-test"
        const val FIXED_NOW = 1_700_000_000_000L
        const val SURVIVING_ID = "11111111-1111-4111-8111-111111111111"

        const val CREATE_REGISTRY_TABLE =
            "CREATE TABLE IF NOT EXISTS `artifact_registry` (" +
                "`artifactId` TEXT NOT NULL, `kind` TEXT NOT NULL, `state` TEXT NOT NULL, " +
                "`ownerType` TEXT, `ownerId` TEXT, `updatedAt` INTEGER NOT NULL, " +
                "PRIMARY KEY(`artifactId`))"

        const val CREATE_REGISTRY_OWNER_INDEX =
            "CREATE UNIQUE INDEX IF NOT EXISTS `index_artifact_registry_ownerType_ownerId` " +
                "ON `artifact_registry` (`ownerType`, `ownerId`)"
    }
}
