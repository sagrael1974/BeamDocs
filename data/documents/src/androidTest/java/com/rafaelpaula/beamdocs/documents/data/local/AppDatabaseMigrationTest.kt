package com.rafaelpaula.beamdocs.documents.data.local

import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.room.testing.MigrationTestHelper
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.rafaelpaula.beamdocs.documents.data.local.artifact.TransitionalStateCensus
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * D3 group 5: `MIGRATION_33_34`, the only migration left, on real SQLite.
 *
 * A populated v33 database keeps every row of every kept table and loses the four bridge tables. A
 * database that still carries transitional state is refused before anything is dropped: each case
 * asserts its refusal code, because a rollback after any other failure would also leave
 * `user_version` 33 and the rows intact. An overdue commit-journal row alone is not a refusal.
 */
@RunWith(AndroidJUnit4::class)
class AppDatabaseMigrationTest {
    @get:Rule
    val helper = MigrationTestHelper(
        InstrumentationRegistry.getInstrumentation(),
        AppDatabase::class.java
    )

    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    @After
    fun tearDown() {
        context.deleteDatabase(TEST_DB)
    }

    @Test
    fun migrate33To34KeepsEveryKeptRowAndDropsTheBridgeTables() {
        val before = givenAVersion33Database { db -> populateKeptTables(db) }

        val db = helper.runMigrationsAndValidate(TEST_DB, 34, true, AppDatabase.MIGRATION_33_34)

        assertEquals(34, db.version)
        val after = Version33Rows.contents { sql -> db.query(sql) }
        assertEquals(
            "the bridge tables are gone",
            before.keys - TransitionalStateCensus.DROPPED_TABLES.toSet(),
            after.keys
        )
        after.forEach { (table, rows) ->
            assertEquals("$table keeps its rows", before.getValue(table), rows)
        }
        assertEquals(KEPT_TABLES, after.filterValues { it.isNotEmpty() }.keys)
    }

    @Test
    fun aMigratedDatabaseOpensInRoomAndReadsItsRows() = runBlocking {
        givenAVersion33Database { db -> populateKeptTables(db) }
        helper.runMigrationsAndValidate(TEST_DB, 34, true, AppDatabase.MIGRATION_33_34).close()

        val room = Room.databaseBuilder(context, AppDatabase::class.java, TEST_DB)
            .addMigrations(*AppDatabase.ALL_MIGRATIONS)
            .build()
        try {
            assertNotNull(room.documentsDao().getById(1L))
            assertNotNull(room.documentOcrArtifactDao().getByDocumentId(1L))
        } finally {
            room.close()
        }
    }

    @Test
    fun anOverdueCommitJournalRowAloneDoesNotRefuseAndKeepsItsContent() {
        val before = givenAVersion33Database { db ->
            Version33Rows.document(db, id = 1L)
            Version33Rows.journal(db, intentId = "overdue", createdAt = 0L)
        }

        val db = helper.runMigrationsAndValidate(TEST_DB, 34, true, AppDatabase.MIGRATION_33_34)

        val after = Version33Rows.contents { sql -> db.query(sql) }
        assertEquals(before.getValue("artifact_commit_journal"), after.getValue("artifact_commit_journal"))
        assertEquals(1, after.getValue("artifact_commit_journal").size)
    }

    @Test
    fun aRowInAnyDroppedTableRefuses() {
        TransitionalStateCensus.DROPPED_TABLES.forEach { table ->
            assertRefused(table, Migration33To34.TRANSITIONAL_ROWS) { db ->
                Version33Rows.document(db, id = 1L)
                Version33Rows.droppedTableRow(db, table, documentId = 1L)
            }
        }
    }

    @Test
    fun aPathInADocumentLocatorColumnRefuses() {
        assertRefused("fileUri", Migration33To34.DOCUMENT_PATHS) { db ->
            Version33Rows.document(db, id = 1L, fileUri = Version33Rows.PATH)
        }
        assertRefused("thumbnailUri", Migration33To34.DOCUMENT_PATHS) { db ->
            Version33Rows.document(db, id = 1L, thumbnailUri = Version33Rows.PATH)
        }
    }

    @Test
    fun aPathInASessionLocatorColumnRefuses() {
        assertRefused("stagedPdfRef", Migration33To34.SESSION_PATHS) { db ->
            Version33Rows.session(db, stagedPdfRef = Version33Rows.PATH)
        }
        assertRefused("thumbnailRef", Migration33To34.SESSION_PATHS) { db ->
            Version33Rows.session(db, thumbnailRef = Version33Rows.PATH)
        }
    }

    @Test
    fun aMigrationPendingRowRefusesWhetherItsOwnerIsKnownOrNot() {
        assertRefused("known owner", Migration33To34.MIGRATION_PENDING) { db ->
            Version33Rows.registry(db, state = "MIGRATION_PENDING", ownerType = "DOCUMENT_THUMBNAIL", ownerId = "1")
        }
        assertRefused("unknown owner", Migration33To34.MIGRATION_PENDING) { db ->
            Version33Rows.registry(db, state = "MIGRATION_PENDING", ownerType = "NOT_AN_OWNER", ownerId = "1")
        }
        assertRefused("no owner", Migration33To34.MIGRATION_PENDING) { db ->
            Version33Rows.registry(db, state = "MIGRATION_PENDING", ownerType = null, ownerId = null)
        }
    }

    @Test
    fun aVersion33DatabaseWithoutADroppedTableRefuses() {
        TransitionalStateCensus.DROPPED_TABLES.forEach { table ->
            assertRefused("without $table", Migration33To34.TABLE_MISSING) { db ->
                Version33Rows.document(db, id = 1L)
                db.execSQL("DROP TABLE `$table`")
            }
        }
    }

    @Test
    fun theRefusalMessageNamesCodesOnly() {
        givenAVersion33Database { db ->
            Version33Rows.document(db, id = 41L, fileUri = SECRET_PATH, thumbnailUri = SECRET_PATH)
            Version33Rows.registry(db, state = "MIGRATION_PENDING", ownerType = "Secret Title", ownerId = "41")
        }

        val refusal = refusalOf { helper.runMigrationsAndValidate(TEST_DB, 34, true, AppDatabase.MIGRATION_33_34) }

        assertEquals(
            "MIGRATION_33_34 refused: ${Migration33To34.DOCUMENT_PATHS},${Migration33To34.MIGRATION_PENDING}",
            refusal.message
        )
        assertFalse(refusal.message.orEmpty().contains("Secret", ignoreCase = true))
        assertFalse(refusal.message.orEmpty().contains("41"))
    }

    /** Fresh v33 database per case: its content, the refusal code, version 33 and unchanged rows. */
    private fun assertRefused(case: String, code: String, seed: (SupportSQLiteDatabase) -> Unit) {
        context.deleteDatabase(TEST_DB)
        val before = givenAVersion33Database(seed)

        val refusal = refusalOf { helper.runMigrationsAndValidate(TEST_DB, 34, true, AppDatabase.MIGRATION_33_34) }

        assertEquals(case, setOf(code), refusal.codes)
        val file = SQLiteDatabase.openDatabase(
            context.getDatabasePath(TEST_DB).path,
            null,
            SQLiteDatabase.OPEN_READONLY
        )
        try {
            assertEquals("$case: the database stays at 33", 33, file.version)
            assertEquals("$case: no row changed", before, Version33Rows.contents { sql -> file.rawQuery(sql, null) })
        } finally {
            file.close()
        }
    }

    private fun refusalOf(block: () -> Unit): Schema34MigrationRefusedException {
        val thrown = runCatching(block).exceptionOrNull()
            ?: throw AssertionError("the migration did not refuse")
        return generateSequence(thrown) { it.cause }
            .filterIsInstance<Schema34MigrationRefusedException>()
            .firstOrNull()
            ?: throw AssertionError("expected a refusal, got ${thrown.javaClass.name}", thrown)
    }

    private fun givenAVersion33Database(seed: (SupportSQLiteDatabase) -> Unit): Map<String, List<String>> {
        val db = helper.createDatabase(TEST_DB, 33)
        try {
            seed(db)
            return Version33Rows.contents { sql -> db.query(sql) }
        } finally {
            db.close()
        }
    }

    /** One row of every kept table, with refs in every locator column and no transitional state. */
    private fun populateKeptTables(db: SupportSQLiteDatabase) {
        Version33Rows.folder(db, id = 3L, name = "Bills")
        Version33Rows.document(
            db,
            id = 1L,
            thumbnailUri = Version33Rows.thumbRef(),
            currentPdfRef = Version33Rows.pdfRef(),
            editingPayloadRef = Version33Rows.textRef(),
            signatureSnapshotRef = Version33Rows.thumbRef(),
            folderId = 3L
        )
        Version33Rows.ocrArtifact(db, documentId = 1L, layoutJson = "/legacy/ocr-layout.bdtxt")
        Version33Rows.reminder(db, reminderId = "r1", documentId = 1L)
        Version33Rows.folderPreference(db, folderId = 3L)
        Version33Rows.correctionPreference(db, folderId = 3L)
        Version33Rows.correctionMemoryRule(db, ruleId = "rule-1")
        Version33Rows.session(db, sessionId = "s1", thumbnailRef = Version33Rows.thumbRef())
        Version33Rows.registry(db, state = "REGISTERED", ownerType = "DOCUMENT_PDF", ownerId = "1", storageKey = "k")
        Version33Rows.journal(db, intentId = "fresh", createdAt = System.currentTimeMillis())
    }

    private companion object {
        const val TEST_DB = "migration-test"
        const val SECRET_PATH = "/data/user/0/app/files/Documents/Secret Title.pdf"

        val KEPT_TABLES = setOf(
            "documents",
            "document_ocr_artifacts",
            "document_reminders",
            "folders",
            "folder_preferences",
            "document_correction_preferences",
            "document_correction_memory_rules",
            "pending_scan_sessions",
            "artifact_registry",
            "artifact_commit_journal"
        )
    }
}
