package com.rafaelpaula.beamdocs.documents.data.repository

import com.rafaelpaula.beamdocs.core.artifact.ArtifactKind
import com.rafaelpaula.beamdocs.core.artifact.StagedPdfRef
import com.rafaelpaula.beamdocs.documents.data.local.DocumentsDao
import com.rafaelpaula.beamdocs.documents.data.local.PendingScanSessionDao
import com.rafaelpaula.beamdocs.documents.data.local.PendingScanSessionEntity
import com.rafaelpaula.beamdocs.documents.data.local.artifact.PendingScanArtifactAccess
import com.rafaelpaula.beamdocs.documents.domain.model.PendingScanSessionSourceType
import com.rafaelpaula.beamdocs.documents.domain.model.PendingScanSessionStatus
import com.rafaelpaula.beamdocs.documents.domain.model.StagedPreviewSource
import java.io.IOException
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.doAnswer
import org.mockito.kotlin.mock

/**
 * Retention cleanup of pending scan sessions, asked what is left afterwards rather than which
 * calls were made: which session rows remain, in which state, and which files are still stored.
 *
 * The session table and the files are stateful fakes, so a concurrent `markActive`, a failing or
 * silently ineffective removal and a cancellation can be placed between the steps of a pass.
 */
class PendingScanSessionCleanupTest {

    private val sessions = FakeSessionDao()
    private val files = FakeStagedFiles()
    private val livingDocuments = mutableSetOf<Long>()
    private var documentsReadFailure: Exception? = null
    private val documentsDao: DocumentsDao = mock {
        onBlocking { existingIds(any()) } doAnswer { invocation ->
            documentsReadFailure?.let { throw it }
            invocation.getArgument<List<Long>>(0).filter { it in livingDocuments }
        }
    }
    private val repository = PendingScanSessionRepositoryImpl(
        dao = sessions,
        documentsDao = documentsDao,
        artifacts = files
    )

    /** The defect: an orphan was skipped on every pass, and its staged PDF stayed forever. */
    @Test
    fun `a finalized session whose document is gone releases its staged pdf and row`() = runTest {
        givenSession("orphan", PendingScanSessionStatus.FINALIZED, documentId = 42L, updatedAt = NOW - DAY - 1L)

        val result = repository.cleanupExpiredSessions(NOW)

        assertEquals(1, result.deletedSessionCount)
        assertFalse("staged pdf released", files.isStored(staged("orphan")))
        assertNull("row removed", sessions.rows["orphan"])
        assertEquals(
            "the thumbnail belongs to the removed document, not to the session",
            emptyList<String>(),
            files.removedOfKind(ArtifactKind.DOCUMENT_THUMBNAIL)
        )
    }

    /** A retry cannot finalize a session that still names its document, so these are orphans too. */
    @Test
    fun `finalizing and failed sessions whose document is gone are released after one day`() = runTest {
        givenSession("finalizing", PendingScanSessionStatus.FINALIZING, documentId = 42L, updatedAt = NOW - DAY - 1L)
        givenSession("failed", PendingScanSessionStatus.FINALIZE_FAILED, documentId = 43L, updatedAt = NOW - DAY - 1L)

        val result = repository.cleanupExpiredSessions(NOW)

        assertEquals(2, result.deletedSessionCount)
        assertFalse(files.isStored(staged("finalizing")))
        assertFalse(files.isStored(staged("failed")))
        assertTrue(sessions.rows.isEmpty())
    }

    @Test
    fun `an orphan is kept for its first day`() = runTest {
        givenSession("finalized", PendingScanSessionStatus.FINALIZED, documentId = 42L, updatedAt = NOW - DAY + 1L)
        givenSession("finalizing", PendingScanSessionStatus.FINALIZING, documentId = 43L, updatedAt = NOW - DAY + 1L)
        givenSession("failed", PendingScanSessionStatus.FINALIZE_FAILED, documentId = 44L, updatedAt = NOW - DAY + 1L)

        val result = repository.cleanupExpiredSessions(NOW)

        assertEquals(0, result.deletedSessionCount)
        assertEquals(3, sessions.rows.size)
        assertTrue(files.isStored(staged("finalized")))
        assertTrue(files.isStored(staged("finalizing")))
        assertTrue(files.isStored(staged("failed")))
    }

    @Test
    fun `an orphan whose lease is still active is kept`() = runTest {
        givenSession(
            "orphan",
            PendingScanSessionStatus.FINALIZED,
            documentId = 42L,
            updatedAt = NOW - DAY - 1L,
            activeLeaseUntil = NOW + 1L
        )

        assertEquals(0, repository.cleanupExpiredSessions(NOW).deletedSessionCount)
        assertTrue(files.isStored(staged("orphan")))
        assertEquals(PendingScanSessionStatus.FINALIZED, sessions.rows["orphan"]?.status)
    }

    /** The document took the thumbnail over; the session releases only the staged PDF it owns. */
    @Test
    fun `a finalized session of a living document keeps every artifact the document owns`() = runTest {
        livingDocuments += 42L
        files.store(DOCUMENT_PDF)
        givenSession(
            "saved",
            PendingScanSessionStatus.FINALIZED,
            documentId = 42L,
            thumbnailRef = DOCUMENT_THUMBNAIL,
            updatedAt = NOW - DAY - 1L
        )

        val result = repository.cleanupExpiredSessions(NOW)

        assertEquals(1, result.deletedSessionCount)
        assertFalse("the session's staged pdf goes", files.isStored(staged("saved")))
        assertTrue("the document's thumbnail stays", files.isStored(DOCUMENT_THUMBNAIL))
        assertTrue("the document's pdf stays", files.isStored(DOCUMENT_PDF))
        assertEquals(listOf(staged("saved")), files.removed)
    }

    @Test
    fun `finalizing and failed sessions of a living document keep their old rules`() = runTest {
        livingDocuments += setOf(42L, 43L)
        givenSession("finalizing", PendingScanSessionStatus.FINALIZING, documentId = 42L, updatedAt = NOW - DAYS_14)
        givenSession("failed", PendingScanSessionStatus.FINALIZE_FAILED, documentId = 43L, updatedAt = NOW - DAY - 1L)

        assertEquals(0, repository.cleanupExpiredSessions(NOW).deletedSessionCount)
        assertEquals(2, sessions.rows.size)
        assertTrue(files.isStored(staged("finalizing")))
        assertTrue(files.isStored(staged("failed")))
    }

    /** "Absent" has to be an answer, never a failed read. */
    @Test
    fun `a failed document lookup releases nothing`() = runTest {
        documentsReadFailure = IOException("database unavailable")
        givenSession("finalized", PendingScanSessionStatus.FINALIZED, documentId = 42L, updatedAt = NOW - DAY - 1L)

        try {
            repository.cleanupExpiredSessions(NOW)
            fail("the read failure must reach the caller")
        } catch (expected: IOException) {
            assertSame(documentsReadFailure, expected)
        }
        assertTrue(files.isStored(staged("finalized")))
        assertEquals(PendingScanSessionStatus.FINALIZED, sessions.rows["finalized"]?.status)
    }

    /** PostScan opens the session after cleanup read it and before it claimed it. */
    @Test
    fun `a session opened after the read is not released`() = runTest {
        givenSession("orphan", PendingScanSessionStatus.FINALIZED, documentId = 42L, updatedAt = NOW - DAY - 1L)
        sessions.beforeClaim = { sessionId ->
            sessions.markActive(sessionId, lastOpenedAt = NOW, activeLeaseUntil = NOW + LEASE)
        }

        val result = repository.cleanupExpiredSessions(NOW)

        assertEquals(0, result.deletedSessionCount)
        assertTrue(files.isStored(staged("orphan")))
        val row = sessions.rows.getValue("orphan")
        assertEquals(PendingScanSessionStatus.FINALIZED, row.status)
        assertEquals(NOW + LEASE, row.activeLeaseUntil)
    }

    /**
     * The other order: cleanup already won the claim, then PostScan opens the session and its
     * recovery writes a status. Neither may revive the row while its files are being deleted.
     */
    @Test
    fun `a session opened after the claim stays discarded and is released`() = runTest {
        givenSession("orphan", PendingScanSessionStatus.FINALIZED, documentId = 42L, updatedAt = NOW - DAY - 1L)
        files.beforeRelease = {
            sessions.markActive("orphan", lastOpenedAt = NOW, activeLeaseUntil = NOW + LEASE)
            sessions.updateStatus("orphan", PendingScanSessionStatus.FINALIZE_FAILED, "recovery_document_missing", NOW)
            val reopened = sessions.rows.getValue("orphan")
            assertEquals(PendingScanSessionStatus.DISCARDED, reopened.status)
            assertNull("no lease on a claimed session", reopened.activeLeaseUntil)
        }

        assertEquals(1, repository.cleanupExpiredSessions(NOW).deletedSessionCount)
        assertFalse(files.isStored(staged("orphan")))
        assertNull(sessions.rows["orphan"])
    }

    @Test
    fun `a status written after the read keeps the session`() = runTest {
        givenSession("ready", PendingScanSessionStatus.READY_FOR_REVIEW, documentId = null, updatedAt = NOW - DAYS_14 - 1L)
        sessions.beforeClaim = { sessionId ->
            sessions.updateStatus(sessionId, PendingScanSessionStatus.FINALIZING, null, NOW)
        }

        assertEquals(0, repository.cleanupExpiredSessions(NOW).deletedSessionCount)
        assertTrue(files.isStored(staged("ready")))
        assertEquals(PendingScanSessionStatus.FINALIZING, sessions.rows["ready"]?.status)
    }

    /**
     * The row outlives a failed release as a claimed DISCARDED row with no lease, the others are
     * still released, and the next pass finishes the job.
     */
    @Test
    fun `a failed release keeps a claimed row that the next pass releases`() = runTest {
        givenSession("broken", PendingScanSessionStatus.FINALIZED, documentId = 42L, updatedAt = NOW - DAY - 1L)
        givenSession("fine", PendingScanSessionStatus.FINALIZED, documentId = 43L, updatedAt = NOW - DAY - 1L)
        val failure = IOException("delete failed")
        files.failOn[staged("broken")] = failure

        try {
            repository.cleanupExpiredSessions(NOW)
            fail("the release failure must reach the caller")
        } catch (expected: IOException) {
            assertSame(failure, expected)
        }

        assertTrue(files.isStored(staged("broken")))
        val claimed = sessions.rows.getValue("broken")
        assertEquals(PendingScanSessionStatus.DISCARDED, claimed.status)
        assertNull(claimed.activeLeaseUntil)
        assertNull("the other session was still released", sessions.rows["fine"])
        assertFalse(files.isStored(staged("fine")))

        files.failOn.clear()
        assertEquals(1, repository.cleanupExpiredSessions(NOW + 1L).deletedSessionCount)
        assertFalse(files.isStored(staged("broken")))
        assertNull(sessions.rows["broken"])
    }

    @Test
    fun `a cancelled release keeps a claimed row that the next pass releases`() = runTest {
        givenSession("orphan", PendingScanSessionStatus.FINALIZED, documentId = 42L, updatedAt = NOW - DAY - 1L)
        files.failOn[staged("orphan")] = CancellationException("left the screen")

        try {
            repository.cleanupExpiredSessions(NOW)
            fail("cancellation must propagate")
        } catch (_: CancellationException) {
        }
        assertTrue(files.isStored(staged("orphan")))
        assertEquals(PendingScanSessionStatus.DISCARDED, sessions.rows["orphan"]?.status)

        files.failOn.clear()
        assertEquals(1, repository.cleanupExpiredSessions(NOW + 1L).deletedSessionCount)
        assertFalse(files.isStored(staged("orphan")))
        assertNull(sessions.rows["orphan"])
    }

    /** Removal confirms nothing; a file that survived it must keep a row naming it. */
    @Test
    fun `a staged pdf that survives removal keeps its row`() = runTest {
        givenSession("orphan", PendingScanSessionStatus.FINALIZED, documentId = 42L, updatedAt = NOW - DAY - 1L)
        files.undeletable += staged("orphan")

        assertEquals(0, repository.cleanupExpiredSessions(NOW).deletedSessionCount)
        assertTrue(files.isStored(staged("orphan")))
        assertEquals(PendingScanSessionStatus.DISCARDED, sessions.rows["orphan"]?.status)
    }

    @Test
    fun `an unfinalized session's thumbnail that survives removal keeps its row`() = runTest {
        givenSession("ready", PendingScanSessionStatus.READY_FOR_REVIEW, documentId = null, updatedAt = NOW - DAYS_14 - 1L)
        files.undeletable += thumbnail("ready")

        assertEquals(0, repository.cleanupExpiredSessions(NOW).deletedSessionCount)
        assertFalse(files.isStored(staged("ready")))
        assertTrue(files.isStored(thumbnail("ready")))
        assertEquals(PendingScanSessionStatus.DISCARDED, sessions.rows["ready"]?.status)
    }

    @Test
    fun `sessions without a document release staged pdf and thumbnail after their window`() = runTest {
        givenSession("discarded", PendingScanSessionStatus.DISCARDED, documentId = null, updatedAt = NOW, activeLeaseUntil = NOW)
        givenSession("failed", PendingScanSessionStatus.FINALIZE_FAILED, documentId = null, updatedAt = NOW - DAYS_7 - 1L)
        givenSession("ready", PendingScanSessionStatus.READY_FOR_REVIEW, documentId = null, updatedAt = NOW - DAYS_14 - 1L)
        givenSession("young", PendingScanSessionStatus.READY_FOR_REVIEW, documentId = null, updatedAt = NOW - DAYS_14 + 1L)
        givenSession("creating", PendingScanSessionStatus.CREATING, documentId = null, updatedAt = NOW - DAYS_14 - 1L)
        givenSession("in-flight", PendingScanSessionStatus.FINALIZING, documentId = null, updatedAt = NOW - DAYS_14 - 1L)

        assertEquals(3, repository.cleanupExpiredSessions(NOW).deletedSessionCount)

        listOf("discarded", "failed", "ready").forEach { id ->
            assertFalse(files.isStored(staged(id)))
            assertFalse(files.isStored(thumbnail(id)))
            assertNull(sessions.rows[id])
        }
        listOf("young", "creating", "in-flight").forEach { id ->
            assertTrue(files.isStored(staged(id)))
            assertTrue(files.isStored(thumbnail(id)))
            assertTrue(id in sessions.rows)
        }
    }

    /**
     * Startup maintenance removes stale drafts first, then cleans sessions. The draft's session is
     * released in that same pass once its own day has passed, and by the first pass after it
     * otherwise - opening the review moves the session's window, not the draft's.
     */
    @Test
    fun `a session whose stale draft was just removed is released once its own window passed`() = runTest {
        livingDocuments += setOf(42L, 43L)
        givenSession("old", PendingScanSessionStatus.FINALIZED, documentId = 42L, updatedAt = NOW - DAY - 1L)
        givenSession("reopened", PendingScanSessionStatus.FINALIZED, documentId = 43L, updatedAt = NOW - HOUR)

        livingDocuments.clear() // the draft cleanup that runs first in the same pass
        assertEquals(1, repository.cleanupExpiredSessions(NOW).deletedSessionCount)
        assertFalse(files.isStored(staged("old")))
        assertTrue(files.isStored(staged("reopened")))

        assertEquals(1, repository.cleanupExpiredSessions(NOW + DAY).deletedSessionCount)
        assertFalse(files.isStored(staged("reopened")))
        assertTrue(sessions.rows.isEmpty())
    }

    private fun givenSession(
        sessionId: String,
        status: PendingScanSessionStatus,
        documentId: Long?,
        updatedAt: Long,
        thumbnailRef: String = thumbnail(sessionId),
        activeLeaseUntil: Long? = null
    ) {
        files.store(staged(sessionId))
        files.store(thumbnailRef)
        sessions.rows[sessionId] = PendingScanSessionEntity(
            sessionId = sessionId,
            sourceType = PendingScanSessionSourceType.SCAN,
            stagedPdfRef = staged(sessionId),
            displayName = "Scan.pdf",
            pageCount = 1,
            requiresSignature = false,
            status = status,
            documentId = documentId,
            thumbnailRef = thumbnailRef,
            createdAt = updatedAt,
            updatedAt = updatedAt,
            activeLeaseUntil = activeLeaseUntil
        )
    }

    private fun staged(sessionId: String) = "staged/$sessionId"

    private fun thumbnail(sessionId: String) = "thumb/$sessionId"

    /** The session table, with the claim behaving as its SQL does. */
    private class FakeSessionDao : PendingScanSessionDao {
        val rows = linkedMapOf<String, PendingScanSessionEntity>()
        var beforeClaim: (suspend (String) -> Unit)? = null

        override suspend fun upsert(entity: PendingScanSessionEntity) {
            rows[entity.sessionId] = entity
        }

        override suspend fun getById(sessionId: String) = rows[sessionId]

        override fun observeById(sessionId: String): Flow<PendingScanSessionEntity?> = flowOf(rows[sessionId])

        override suspend fun getByStatuses(statuses: List<PendingScanSessionStatus>) =
            rows.values.filter { it.status in statuses }

        override suspend fun updateStatus(
            sessionId: String,
            status: PendingScanSessionStatus,
            errorCode: String?,
            updatedAt: Long
        ) {
            rows.computeIfPresent(sessionId) { _, row ->
                if (row.status == PendingScanSessionStatus.DISCARDED && status != PendingScanSessionStatus.DISCARDED) {
                    row
                } else {
                    row.copy(status = status, errorCode = errorCode, updatedAt = updatedAt)
                }
            }
        }

        override suspend fun markActive(sessionId: String, lastOpenedAt: Long, activeLeaseUntil: Long) {
            rows.computeIfPresent(sessionId) { _, row ->
                if (row.status == PendingScanSessionStatus.DISCARDED) {
                    row
                } else {
                    row.copy(lastOpenedAt = lastOpenedAt, activeLeaseUntil = activeLeaseUntil, updatedAt = lastOpenedAt)
                }
            }
        }

        override suspend fun finalizeIfUnclaimed(
            sessionId: String,
            documentId: Long,
            thumbnailRef: String?,
            updatedAt: Long
        ): Int = error("not used by cleanup")

        override suspend fun claimForRelease(
            sessionId: String,
            seenStatus: PendingScanSessionStatus,
            seenUpdatedAt: Long,
            seenLeaseUntil: Long?,
            claimedAt: Long
        ): Int {
            beforeClaim?.invoke(sessionId)
            val row = rows[sessionId] ?: return 0
            val lease = row.activeLeaseUntil
            if (row.status != seenStatus || row.updatedAt != seenUpdatedAt || lease != seenLeaseUntil) return 0
            if (lease != null && lease > claimedAt) return 0
            rows[sessionId] = row.copy(
                status = PendingScanSessionStatus.DISCARDED,
                activeLeaseUntil = null,
                updatedAt = claimedAt
            )
            return 1
        }

        override suspend fun deleteById(sessionId: String) {
            rows.remove(sessionId)
        }

        override suspend fun deleteDiscarded(sessionId: String): Int =
            if (rows[sessionId]?.status == PendingScanSessionStatus.DISCARDED) {
                rows.remove(sessionId)
                1
            } else {
                0
            }
    }

    /** Stored files by locator; removal can fail, be cancelled, or silently leave the file. */
    private class FakeStagedFiles : PendingScanArtifactAccess {
        private val stored = mutableSetOf<String>()
        private val removedWithKind = mutableListOf<Pair<String, ArtifactKind>>()
        val failOn = mutableMapOf<String, Exception>()
        val undeletable = mutableSetOf<String>()
        var beforeRelease: (suspend () -> Unit)? = null
        val removed: List<String> get() = removedWithKind.map { it.first }

        fun store(locator: String) {
            stored += locator
        }

        fun isStored(locator: String) = locator in stored

        fun removedOfKind(kind: ArtifactKind) = removedWithKind.filter { it.second == kind }.map { it.first }

        override suspend fun remove(stored: String?, kind: ArtifactKind) {
            stored ?: return
            failOn[stored]?.let { throw it }
            removedWithKind += stored to kind
            if (stored !in undeletable) this.stored -= stored
        }

        override suspend fun removeStagedPdf(sessionId: String, stored: String?) =
            remove(stored, ArtifactKind.STAGED_PDF)

        override suspend fun releaseStagedPdf(sessionId: String, stored: String?): Boolean =
            release(stored, ArtifactKind.STAGED_PDF)

        override suspend fun releaseThumbnail(stored: String?): Boolean =
            release(stored, ArtifactKind.DOCUMENT_THUMBNAIL)

        /** As the real owner: the file goes first, and only a confirmed removal counts. */
        private suspend fun release(stored: String?, kind: ArtifactKind): Boolean {
            beforeRelease?.invoke()
            remove(stored, kind)
            return stored == null || stored !in this.stored
        }

        override suspend fun stagedPdfPath(stored: String?): String? = stored

        override suspend fun stagedPreviewSource(stored: String?) = StagedPreviewSource.Unavailable

        override suspend fun stagedPdfRef(sessionId: String, stored: String?): StagedPdfRef? = null

        override suspend fun register(stagedPath: String): String? = error("not used by cleanup")

        override suspend fun promoteToDocumentPdf(sessionId: String, stored: String?): String? =
            error("not used by cleanup")
    }

    private companion object {
        const val HOUR = 60L * 60L * 1000L
        const val DAY = 24L * HOUR
        const val DAYS_7 = 7L * DAY
        const val DAYS_14 = 14L * DAY
        const val LEASE = 10L * 60L * 1000L
        const val NOW = 2_000_000_000L
        const val DOCUMENT_PDF = "dpdf/42"
        const val DOCUMENT_THUMBNAIL = "dthumb/42"
    }
}
