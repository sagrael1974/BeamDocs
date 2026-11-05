package com.rafaelpaula.beamdocs.documents.data.local.artifact

import androidx.room.Room
import androidx.room.testing.MigrationTestHelper
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.rafaelpaula.beamdocs.documents.data.local.AppDatabase
import com.rafaelpaula.beamdocs.documents.data.local.Version33Rows
import com.rafaelpaula.beamdocs.documents.data.local.Version33Rows.PATH
import com.rafaelpaula.beamdocs.documents.data.local.Version33Rows.pdfRef
import com.rafaelpaula.beamdocs.documents.data.local.Version33Rows.stagedRef
import com.rafaelpaula.beamdocs.documents.data.local.Version33Rows.textRef
import com.rafaelpaula.beamdocs.documents.data.local.Version33Rows.thumbRef
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * D2 and D3 group 5 against real SQLite. On a version-33 database (the only one that still has the
 * bridge tables, opened through [MigrationTestHelper]) every counter starts at zero, rises by
 * exactly one for the state it names and stays at zero for refs, blanks and refs it cannot decode.
 * On version 34 the key set loses the four `rows.*` keys. A database whose tables do not match its
 * version is refused instead of answered.
 */
@RunWith(AndroidJUnit4::class)
class TransitionalStateCensusTest {

    @get:Rule
    val helper = MigrationTestHelper(
        InstrumentationRegistry.getInstrumentation(),
        AppDatabase::class.java
    )

    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private lateinit var db: SupportSQLiteDatabase

    @Before
    fun setUp() {
        context.deleteDatabase(TEST_DB)
        db = helper.createDatabase(TEST_DB, 33)
    }

    @After
    fun tearDown() {
        db.close()
        context.deleteDatabase(TEST_DB)
    }

    @Test
    fun anEmptyVersion33DatabaseIsDrainedUnderTheFixedKeySet() {
        val counts = census()

        assertEquals(33, db.version)
        assertEquals(V33_KEYS, counts.counters.keys.toList())
        assertTrue(counts.isDrained)
        assertEquals("verdict=drained", counts.reportLines().last())
    }

    @Test
    fun anEmptyVersion34DatabaseIsDrainedUnderTheKeySetWithoutTheDroppedTables() {
        val room = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).build()
        try {
            val v34 = room.openHelper.writableDatabase
            val counts = TransitionalStateCensus.count(v34, NOW)

            assertEquals(34, v34.version)
            assertEquals(V34_KEYS, counts.counters.keys.toList())
            assertTrue(counts.isDrained)
        } finally {
            room.close()
        }
    }

    @Test
    fun aVersion33DatabaseWithoutADroppedTableIsRefused() {
        db.execSQL("DROP TABLE `pending_smart_summary_cleanup`")

        val mismatch = assertThrows(TransitionalCensusMismatchException::class.java) { census() }

        assertEquals(TransitionalCensusMismatchException.TABLE_MISSING, mismatch.code)
    }

    @Test
    fun aVersion34DatabaseWithADroppedTableIsRefused() {
        val room = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).build()
        try {
            val v34 = room.openHelper.writableDatabase
            v34.execSQL("CREATE TABLE `pending_artifact_locators` (`artifactId` TEXT NOT NULL PRIMARY KEY)")

            val mismatch = assertThrows(TransitionalCensusMismatchException::class.java) {
                TransitionalStateCensus.count(v34, NOW)
            }

            assertEquals(TransitionalCensusMismatchException.TABLE_PRESENT, mismatch.code)
        } finally {
            room.close()
        }
    }

    @Test
    fun aVersionTheCensusDoesNotKnowIsRefused() {
        val mismatch = assertThrows(TransitionalCensusMismatchException::class.java) {
            TransitionalStateCensus.count(db, NOW, schema = 32)
        }

        assertEquals(TransitionalCensusMismatchException.UNKNOWN_SCHEMA, mismatch.code)
    }

    @Test
    fun refsInEveryLocatorColumnCountNothing() {
        insertDocument(id = 1L, fileUri = pdfRef(), thumbnailUri = thumbRef(), allRevisionRefs = true)
        Version33Rows.session(db, stagedPdfRef = stagedRef(), thumbnailRef = thumbRef())
        Version33Rows.registry(db, state = "REGISTERED", ownerType = null, ownerId = null)

        assertTrue(census().isDrained)
    }

    @Test
    fun blankValuesAndUndecodableRefsAreNotPaths() {
        insertDocument(id = 1L, fileUri = "dpdf:not-a-uuid", thumbnailUri = "   ")
        Version33Rows.session(db, stagedPdfRef = "", thumbnailRef = "dthumb:broken")

        assertTrue(census().isDrained)
    }

    @Test
    fun aMigrationPendingRowCountsUnderItsOwnerType() {
        Version33Rows.registry(db, state = "MIGRATION_PENDING", ownerType = "PENDING_SCAN_THUMBNAIL", ownerId = "s")

        assertOnly("migration_pending.pending_scan_thumbnail")
    }

    @Test
    fun aMigrationPendingRowWithAnUnknownOrMissingOwnerCountsAsUnknown() {
        Version33Rows.registry(db, state = "MIGRATION_PENDING", ownerType = "NOT_AN_OWNER", ownerId = "1")
        Version33Rows.registry(db, state = "MIGRATION_PENDING", ownerType = null, ownerId = null)

        assertOnly("migration_pending.unknown", expected = 2)
    }

    @Test
    fun aRegistryRowInAnotherStateIsNotPending() {
        Version33Rows.registry(db, state = "REGISTERED", ownerType = "DOCUMENT_THUMBNAIL", ownerId = "1")

        assertTrue(census().isDrained)
    }

    @Test
    fun aFileUriPathWithoutARegistryRowIsUnminted() {
        insertDocument(id = 7L, fileUri = PATH)

        assertOnly("paths.documents.fileUri.unminted")
    }

    @Test
    fun aFileUriPathWithItsPendingRowIsMinted() {
        insertDocument(id = 7L, fileUri = PATH)
        Version33Rows.registry(db, state = "MIGRATION_PENDING", ownerType = "DOCUMENT_PDF", ownerId = "7")

        val counts = census().counters
        assertEquals(1, counts.getValue("paths.documents.fileUri.minted"))
        assertEquals(1, counts.getValue("migration_pending.document_pdf"))
        assertEquals(2, counts.values.sum())
    }

    @Test
    fun neitherAnotherDocumentsRowNorAnotherOwnerTypeMintsAFileUriPath() {
        insertDocument(id = 8L, fileUri = PATH)
        Version33Rows.registry(db, state = "MIGRATION_PENDING", ownerType = "DOCUMENT_THUMBNAIL", ownerId = "8")
        Version33Rows.registry(db, state = "MIGRATION_PENDING", ownerType = "DOCUMENT_PDF", ownerId = "9")

        val counts = census().counters
        assertEquals(1, counts.getValue("paths.documents.fileUri.unminted"))
        assertEquals(1, counts.getValue("migration_pending.document_thumbnail"))
        assertEquals(1, counts.getValue("migration_pending.document_pdf"))
        assertEquals(3, counts.values.sum())
    }

    @Test
    fun eachDocumentLocatorColumnCountsItsOwnPath() {
        val columns = listOf(
            "thumbnailUri",
            "currentPdfRef",
            "editingPayloadRef",
            "signatureSnapshotRef",
            "sourceThumbnailRef"
        )
        columns.forEach { column ->
            db.execSQL("DELETE FROM documents")
            insertDocument(id = 1L, fileUri = pdfRef(), pathIn = column)

            assertOnly("paths.documents.$column")
        }
    }

    @Test
    fun eachSessionLocatorColumnCountsItsOwnPath() {
        Version33Rows.session(db, stagedPdfRef = PATH, thumbnailRef = thumbRef())
        assertOnly("paths.pending_scan_sessions.stagedPdfRef")

        db.execSQL("DELETE FROM pending_scan_sessions")
        Version33Rows.session(db, stagedPdfRef = stagedRef(), thumbnailRef = PATH)
        assertOnly("paths.pending_scan_sessions.thumbnailRef")
    }

    @Test
    fun eachTransitionalTableCountsItsRows() {
        insertDocument(id = 1L, fileUri = pdfRef())
        TransitionalStateCensus.DROPPED_TABLES.forEach { table ->
            Version33Rows.droppedTableRow(db, table, documentId = 1L)
            assertOnly("rows.$table")
            db.execSQL("DELETE FROM `$table`")
        }
    }

    @Test
    fun aCommitJournalRowCountsOnlyOnceItIsPastTheGraceWindow() {
        val dueBefore = NOW - ArtifactCommitJournalRecovery.DEFAULT_GRACE_WINDOW_MILLIS
        Version33Rows.journal(db, intentId = "fresh", createdAt = dueBefore + 1)
        assertTrue(census().isDrained)

        Version33Rows.journal(db, intentId = "due", createdAt = dueBefore)
        assertOnly("commit_journal.overdue")
    }

    @Test
    fun theReportCarriesNoStoredValue() {
        val secret = "/data/user/0/app/files/Documents/Secret Title.pdf"
        insertDocument(id = 41L, fileUri = secret, thumbnailUri = secret)
        Version33Rows.registry(db, state = "MIGRATION_PENDING", ownerType = "Secret Title", ownerId = "41")

        val counts = census()
        val printed = counts.reportLines() + counts.toString()

        assertFalse(counts.isDrained)
        assertEquals("verdict=not_drained", counts.reportLines().last())
        printed.forEach { line ->
            assertFalse(line, line.contains("Secret", ignoreCase = true))
            assertFalse(line, line.contains("/data/"))
            assertFalse(line, line.contains("41"))
        }
    }

    private fun census() = TransitionalStateCensus.count(db, NOW)

    private fun assertOnly(key: String, expected: Int = 1) {
        val counters = census().counters
        assertEquals(key, expected, counters.getValue(key))
        assertEquals("$key alone: $counters", expected, counters.values.sum())
    }

    private fun insertDocument(
        id: Long,
        fileUri: String,
        thumbnailUri: String? = null,
        allRevisionRefs: Boolean = false,
        pathIn: String? = null
    ) {
        fun column(name: String, ref: () -> String?): String? =
            if (pathIn == name) PATH else if (allRevisionRefs) ref() else null
        Version33Rows.document(
            db,
            id = id,
            fileUri = fileUri,
            thumbnailUri = if (pathIn == "thumbnailUri") PATH else thumbnailUri,
            currentPdfRef = column("currentPdfRef", ::pdfRef),
            editingPayloadRef = column("editingPayloadRef", ::textRef),
            signatureSnapshotRef = column("signatureSnapshotRef", ::thumbRef),
            sourceThumbnailRef = column("sourceThumbnailRef", ::thumbRef)
        )
    }

    private companion object {
        const val TEST_DB = "census-test"
        const val NOW = 1_800_000_000_000L

        val V34_KEYS = listOf(
            "migration_pending.document_pdf",
            "migration_pending.document_thumbnail",
            "migration_pending.pending_scan_pdf",
            "migration_pending.pending_scan_thumbnail",
            "migration_pending.document_ocr_layout",
            "migration_pending.document_ocr_text_snapshot",
            "migration_pending.document_ocr_quality_summary",
            "migration_pending.unknown",
            "paths.documents.fileUri.minted",
            "paths.documents.fileUri.unminted",
            "paths.documents.thumbnailUri",
            "paths.documents.currentPdfRef",
            "paths.documents.editingPayloadRef",
            "paths.documents.signatureSnapshotRef",
            "paths.documents.sourceThumbnailRef",
            "paths.pending_scan_sessions.stagedPdfRef",
            "paths.pending_scan_sessions.thumbnailRef",
            "commit_journal.overdue"
        )

        val V33_KEYS = V34_KEYS.dropLast(1) + listOf(
            "rows.document_ocr_derived_caches",
            "rows.pending_artifact_locators",
            "rows.pending_smart_summary_cleanup",
            "rows.legacy_artifact_delete_intents",
            "commit_journal.overdue"
        )
    }
}
