package com.rafaelpaula.beamdocs.documents.data.local.artifact

import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.rafaelpaula.beamdocs.core.artifact.ArtifactId
import com.rafaelpaula.beamdocs.core.artifact.ArtifactRefCodec
import com.rafaelpaula.beamdocs.core.artifact.DocumentPdfRef
import com.rafaelpaula.beamdocs.core.artifact.DocumentTextArtifactRef
import com.rafaelpaula.beamdocs.core.artifact.DocumentThumbnailRef
import com.rafaelpaula.beamdocs.core.artifact.StagedPdfRef
import com.rafaelpaula.beamdocs.documents.data.local.AppDatabase
import com.rafaelpaula.beamdocs.documents.data.local.DocumentEntity
import com.rafaelpaula.beamdocs.documents.data.local.PendingScanSessionEntity
import com.rafaelpaula.beamdocs.documents.domain.model.PendingScanSessionSourceType
import com.rafaelpaula.beamdocs.documents.domain.model.PendingScanSessionStatus
import java.util.UUID
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * D2 against real Room: every counter of the drain census starts at zero, rises by exactly one for
 * the state it names and stays at zero for refs, blanks and refs it cannot decode.
 */
@RunWith(AndroidJUnit4::class)
class TransitionalStateCensusTest {

    private lateinit var database: AppDatabase
    private lateinit var db: SupportSQLiteDatabase

    @Before
    fun setUp() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        database = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).build()
        db = database.openHelper.writableDatabase
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun anEmptyDatabaseIsDrainedUnderTheFixedKeySet() {
        val counts = census()

        assertEquals(ALL_KEYS, counts.counters.keys.toList())
        assertTrue(counts.isDrained)
        assertEquals("verdict=drained", counts.reportLines().last())
    }

    @Test
    fun refsInEveryLocatorColumnCountNothing() = runBlocking {
        insertDocument(id = 1L, fileUri = pdfRef(), thumbnailUri = thumbRef(), allRevisionRefs = true)
        insertSession(stagedPdfRef = stagedRef(), thumbnailRef = thumbRef())
        insertRegistry(state = "REGISTERED", ownerType = null, ownerId = null)

        assertTrue(census().isDrained)
    }

    @Test
    fun blankValuesAndUndecodableRefsAreNotPaths() = runBlocking {
        insertDocument(id = 1L, fileUri = "dpdf:not-a-uuid", thumbnailUri = "   ")
        insertSession(stagedPdfRef = "", thumbnailRef = "dthumb:broken")

        assertTrue(census().isDrained)
    }

    @Test
    fun aMigrationPendingRowCountsUnderItsOwnerType() {
        insertRegistry(state = "MIGRATION_PENDING", ownerType = "PENDING_SCAN_THUMBNAIL", ownerId = "s")

        assertOnly("migration_pending.pending_scan_thumbnail")
    }

    @Test
    fun aMigrationPendingRowWithAnUnknownOrMissingOwnerCountsAsUnknown() {
        insertRegistry(state = "MIGRATION_PENDING", ownerType = "NOT_AN_OWNER", ownerId = "1")
        insertRegistry(state = "MIGRATION_PENDING", ownerType = null, ownerId = null)

        assertOnly("migration_pending.unknown", expected = 2)
    }

    @Test
    fun aRegistryRowInAnotherStateIsNotPending() {
        insertRegistry(state = "REGISTERED", ownerType = "DOCUMENT_THUMBNAIL", ownerId = "1")

        assertTrue(census().isDrained)
    }

    @Test
    fun aFileUriPathWithoutARegistryRowIsUnminted() = runBlocking {
        insertDocument(id = 7L, fileUri = PATH)

        assertOnly("paths.documents.fileUri.unminted")
    }

    @Test
    fun aFileUriPathWithItsPendingRowIsMinted() = runBlocking {
        insertDocument(id = 7L, fileUri = PATH)
        insertRegistry(state = "MIGRATION_PENDING", ownerType = "DOCUMENT_PDF", ownerId = "7")

        val counts = census().counters
        assertEquals(1, counts.getValue("paths.documents.fileUri.minted"))
        assertEquals(1, counts.getValue("migration_pending.document_pdf"))
        assertEquals(2, counts.values.sum())
    }

    @Test
    fun neitherAnotherDocumentsRowNorAnotherOwnerTypeMintsAFileUriPath() = runBlocking {
        insertDocument(id = 8L, fileUri = PATH)
        insertRegistry(state = "MIGRATION_PENDING", ownerType = "DOCUMENT_THUMBNAIL", ownerId = "8")
        insertRegistry(state = "MIGRATION_PENDING", ownerType = "DOCUMENT_PDF", ownerId = "9")

        val counts = census().counters
        assertEquals(1, counts.getValue("paths.documents.fileUri.unminted"))
        assertEquals(1, counts.getValue("migration_pending.document_thumbnail"))
        assertEquals(1, counts.getValue("migration_pending.document_pdf"))
        assertEquals(3, counts.values.sum())
    }

    @Test
    fun eachDocumentLocatorColumnCountsItsOwnPath() = runBlocking {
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
    fun eachSessionLocatorColumnCountsItsOwnPath() = runBlocking {
        insertSession(stagedPdfRef = PATH, thumbnailRef = thumbRef())
        assertOnly("paths.pending_scan_sessions.stagedPdfRef")

        db.execSQL("DELETE FROM pending_scan_sessions")
        insertSession(stagedPdfRef = stagedRef(), thumbnailRef = PATH)
        assertOnly("paths.pending_scan_sessions.thumbnailRef")
    }

    @Test
    fun eachTransitionalTableCountsItsRows() = runBlocking {
        insertDocument(id = 1L, fileUri = pdfRef())
        db.execSQL(
            "INSERT INTO document_ocr_derived_caches (documentId, sourceLayoutHash, " +
                "entityExtractorVersion, segmenterVersion, intelligenceVersion, entitiesJson, " +
                "segmentsJson, createdAt, updatedAt) VALUES (1, 'h', 1, 1, 1, NULL, NULL, 0, 0)"
        )
        assertOnly("rows.document_ocr_derived_caches")
        db.execSQL("DELETE FROM document_ocr_derived_caches")

        db.execSQL("INSERT INTO pending_artifact_locators (artifactId, locator) VALUES ('a', '$PATH')")
        assertOnly("rows.pending_artifact_locators")
        db.execSQL("DELETE FROM pending_artifact_locators")

        db.execSQL("INSERT INTO pending_smart_summary_cleanup (documentId, locator) VALUES (1, '$PATH')")
        assertOnly("rows.pending_smart_summary_cleanup")
        db.execSQL("DELETE FROM pending_smart_summary_cleanup")

        db.execSQL(
            "INSERT INTO legacy_artifact_delete_intents (intentId, kind, artifactId, createdAt, " +
                "lastAttemptAt) VALUES ('i', 'dpdf', NULL, 0, 0)"
        )
        assertOnly("rows.legacy_artifact_delete_intents")
    }

    @Test
    fun aCommitJournalRowCountsOnlyOnceItIsPastTheGraceWindow() {
        val dueBefore = NOW - ArtifactCommitJournalRecovery.DEFAULT_GRACE_WINDOW_MILLIS
        insertJournal(intentId = "fresh", createdAt = dueBefore + 1)
        assertTrue(census().isDrained)

        insertJournal(intentId = "due", createdAt = dueBefore)
        assertOnly("commit_journal.overdue")
    }

    @Test
    fun theReportCarriesNoStoredValue() = runBlocking {
        val secret = "/data/user/0/app/files/Documents/Secret Title.pdf"
        insertDocument(id = 41L, fileUri = secret, thumbnailUri = secret)
        insertRegistry(state = "MIGRATION_PENDING", ownerType = "Secret Title", ownerId = "41")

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

    private suspend fun insertDocument(
        id: Long,
        fileUri: String,
        thumbnailUri: String? = null,
        allRevisionRefs: Boolean = false,
        pathIn: String? = null
    ) {
        fun column(name: String, ref: () -> String?): String? =
            if (pathIn == name) PATH else if (allRevisionRefs) ref() else null
        database.documentsDao().insert(
            DocumentEntity(
                id = id,
                fileName = "Document.pdf",
                fileUri = fileUri,
                thumbnailUri = if (pathIn == "thumbnailUri") PATH else thumbnailUri,
                createdAt = 0L,
                pageCount = 1,
                currentPdfRef = column("currentPdfRef", ::pdfRef),
                editingPayloadRef = column("editingPayloadRef", ::textRef),
                signatureSnapshotRef = column("signatureSnapshotRef", ::thumbRef),
                sourceThumbnailRef = column("sourceThumbnailRef", ::thumbRef)
            )
        )
    }

    private suspend fun insertSession(stagedPdfRef: String, thumbnailRef: String?) {
        database.pendingScanSessionDao().upsert(
            PendingScanSessionEntity(
                sessionId = UUID.randomUUID().toString(),
                sourceType = PendingScanSessionSourceType.SCAN,
                stagedPdfRef = stagedPdfRef,
                displayName = "Scan",
                pageCount = 1,
                requiresSignature = false,
                status = PendingScanSessionStatus.READY_FOR_REVIEW,
                thumbnailRef = thumbnailRef,
                createdAt = 0L,
                updatedAt = 0L
            )
        )
    }

    private fun insertRegistry(state: String, ownerType: String?, ownerId: String?) {
        db.execSQL(
            "INSERT INTO artifact_registry (artifactId, kind, state, storageKey, ownerType, ownerId, " +
                "updatedAt) VALUES (?, 'dpdf', ?, NULL, ?, ?, 0)",
            arrayOf<Any?>(newId().value, state, ownerType, ownerId)
        )
    }

    private fun insertJournal(intentId: String, createdAt: Long) {
        db.execSQL(
            "INSERT INTO artifact_commit_journal (intentId, artifactId, kind, storageKey, createdAt) " +
                "VALUES (?, ?, 'dpdf', 'k', ?)",
            arrayOf<Any?>(intentId, newId().value, createdAt)
        )
    }

    private fun newId() = ArtifactId(UUID.randomUUID().toString())
    private fun pdfRef() = ArtifactRefCodec.encode(DocumentPdfRef(newId()))
    private fun thumbRef() = ArtifactRefCodec.encode(DocumentThumbnailRef(newId()))
    private fun textRef() = ArtifactRefCodec.encode(DocumentTextArtifactRef(newId()))
    private fun stagedRef() = ArtifactRefCodec.encode(StagedPdfRef(newId()))

    private companion object {
        const val NOW = 1_800_000_000_000L
        const val PATH = "/data/user/0/com.rafaelpaula.beamdocs/files/Documents/a.pdf"

        val ALL_KEYS = listOf(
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
            "rows.document_ocr_derived_caches",
            "rows.pending_artifact_locators",
            "rows.pending_smart_summary_cleanup",
            "rows.legacy_artifact_delete_intents",
            "commit_journal.overdue"
        )
    }
}
