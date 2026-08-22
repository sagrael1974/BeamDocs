package com.rafaelpaula.beamdocs.documents.data.repository

import com.rafaelpaula.beamdocs.core.artifact.ArtifactId
import com.rafaelpaula.beamdocs.core.artifact.DocumentThumbnailRef
import com.rafaelpaula.beamdocs.core.artifact.ArtifactKind
import com.rafaelpaula.beamdocs.core.artifact.StagedPdfRef
import com.rafaelpaula.beamdocs.documents.data.local.artifact.PendingScanArtifactAccess
import com.rafaelpaula.beamdocs.documents.data.local.PendingScanSessionDao
import com.rafaelpaula.beamdocs.documents.data.local.PendingScanSessionEntity
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentItem
import com.rafaelpaula.beamdocs.documents.domain.model.PendingScanSession
import com.rafaelpaula.beamdocs.documents.domain.model.PendingScanSessionSourceType
import com.rafaelpaula.beamdocs.documents.domain.model.PendingScanSessionStatus
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentsRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.argThat
import org.mockito.kotlin.eq
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

class PendingScanSessionRepositoryImplTest {

    private lateinit var dao: PendingScanSessionDao
    private lateinit var documentsRepository: DocumentsRepository
    private lateinit var artifacts: PendingScanArtifactAccess
    private lateinit var repository: PendingScanSessionRepositoryImpl

    @Before
    fun setUp() {
        dao = mock()
        documentsRepository = mock()
        artifacts = mock()
        repository = PendingScanSessionRepositoryImpl(
            dao = dao,
            documentsRepository = documentsRepository,
            artifacts = artifacts
        )
    }

    @Test
    fun `upsert stores complete pending scan session`() = runTest {
        repository.upsertSession(session())

        verify(dao).upsert(argThat {
            sessionId == "session-1" &&
                sourceType == PendingScanSessionSourceType.SCAN &&
                stagedPdfRef == "staged/session-1.pdf" &&
                displayName == "Scan 2026.pdf" &&
                pageCount == 2 &&
                requiresSignature &&
                status == PendingScanSessionStatus.READY_FOR_REVIEW &&
                documentId == null &&
                thumbnailRef == null &&
                errorCode == null &&
                createdAt == 100L &&
                updatedAt == 110L &&
                lastOpenedAt == 120L &&
                activeLeaseUntil == 180L
        })
    }

    @Test
    fun `get and observe map entity to domain session`() = runTest {
        whenever(dao.getById("session-1")).thenReturn(entity(status = PendingScanSessionStatus.FINALIZING))
        whenever(dao.observeById("session-1")).thenReturn(flowOf(entity(status = PendingScanSessionStatus.FINALIZED)))

        val loaded = repository.getSession("session-1")
        val observed = repository.observeSession("session-1").first()

        assertEquals(PendingScanSessionStatus.FINALIZING, loaded?.status)
        assertEquals(PendingScanSessionStatus.FINALIZED, observed?.status)
        assertEquals("staged/session-1.pdf", observed?.stagedPdfRef)
    }

    /**
     * The session model carries the staged artifact both ways: a path for whoever renders it and a
     * ref for whoever only has to name it. Both are resolved while mapping, so nothing above the
     * data layer ever classifies the stored column itself.
     */
    @Test
    fun `mapping resolves the staged artifact as a path and as a ref`() = runTest {
        val ref = StagedPdfRef(ArtifactId("55555555-5555-4555-8555-555555555555"))
        whenever(dao.getById("session-1"))
            .thenReturn(entity(status = PendingScanSessionStatus.READY_FOR_REVIEW))
        whenever(artifacts.stagedPdfPath("staged/session-1.pdf")).thenReturn("resolved/session-1.pdf")
        whenever(artifacts.stagedPdfRef("session-1", "staged/session-1.pdf")).thenReturn(ref)

        val loaded = repository.getSession("session-1")

        assertEquals("resolved/session-1.pdf", loaded?.stagedPdfPath)
        assertEquals(ref, loaded?.stagedPdf)
    }
    @Test
    fun `missing session maps to null`() = runTest {
        whenever(dao.getById("missing")).thenReturn(null)
        whenever(dao.observeById("missing")).thenReturn(flowOf(null))

        assertNull(repository.getSession("missing"))
        assertNull(repository.observeSession("missing").first())
    }

    @Test
    fun `status lease finalized artifacts and delete delegate to dao`() = runTest {
        whenever(dao.getById("session-1")).thenReturn(
            entity(status = PendingScanSessionStatus.DISCARDED, documentId = null)
        )

        repository.updateStatus(
            sessionId = "session-1",
            status = PendingScanSessionStatus.FINALIZE_FAILED,
            errorCode = "storage_failed",
            updatedAt = 200L
        )
        repository.markSessionActive(
            sessionId = "session-1",
            lastOpenedAt = 220L,
            activeLeaseUntil = 280L
        )
        repository.attachFinalizedArtifacts(
            sessionId = "session-1",
            documentId = 42L,
            thumbnail = DocumentThumbnailRef(ArtifactId(THUMBNAIL_ID)),
            updatedAt = 300L
        )
        repository.deleteSession("session-1")

        verify(dao).updateStatus(
            sessionId = eq("session-1"),
            status = eq(PendingScanSessionStatus.FINALIZE_FAILED),
            errorCode = eq("storage_failed"),
            updatedAt = eq(200L)
        )
        verify(dao).markActive(
            sessionId = eq("session-1"),
            lastOpenedAt = eq(220L),
            activeLeaseUntil = eq(280L)
        )
        verify(dao).attachFinalizedArtifacts(
            sessionId = eq("session-1"),
            status = eq(PendingScanSessionStatus.FINALIZED),
            documentId = eq(42L),
            thumbnailRef = eq("dthumb:$THUMBNAIL_ID"),
            updatedAt = eq(300L)
        )
        verify(artifacts).removeStagedPdf("session-1", "staged/session-1.pdf")
        verify(dao).deleteById("session-1")
    }

    @Test
    fun `cleanup deletes discarded session immediately after active lease expires`() = runTest {
        whenever(dao.getByStatuses(any())).thenReturn(
            listOf(
                entity(
                    sessionId = "discarded",
                    status = PendingScanSessionStatus.DISCARDED,
                    documentId = null,
                    stagedPdfRef = "staged/discarded.pdf",
                    thumbnailRef = "thumb/discarded.bdthumb",
                    updatedAt = NOW,
                    activeLeaseUntil = NOW
                )
            )
        )

        val result = repository.cleanupExpiredSessions(NOW)

        assertEquals(1, result.deletedSessionCount)
        verify(artifacts).removeStagedPdf("discarded", "staged/discarded.pdf")
        verify(artifacts).remove("thumb/discarded.bdthumb", ArtifactKind.DOCUMENT_THUMBNAIL)
        verify(dao).deleteById("discarded")
    }

    @Test
    fun `cleanup protects session while active lease is valid`() = runTest {
        whenever(dao.getByStatuses(any())).thenReturn(
            listOf(
                entity(
                    sessionId = "active-ready",
                    status = PendingScanSessionStatus.READY_FOR_REVIEW,
                    updatedAt = NOW - DAYS_14 - 1L,
                    activeLeaseUntil = NOW + 1L
                )
            )
        )

        val result = repository.cleanupExpiredSessions(NOW)

        assertEquals(0, result.deletedSessionCount)
        verify(artifacts, never()).remove(any(), any())
        verify(dao, never()).deleteById("active-ready")
    }

    @Test
    fun `cleanup deletes finalized session after one day only when document row exists`() = runTest {
        whenever(documentsRepository.getDocument(42L)).thenReturn(mock<DocumentItem>())
        whenever(dao.getByStatuses(any())).thenReturn(
            listOf(
                entity(
                    sessionId = "finalized",
                    status = PendingScanSessionStatus.FINALIZED,
                    documentId = 42L,
                    stagedPdfRef = "staged/finalized.pdf",
                    thumbnailRef = "thumb/finalized.bdthumb",
                    updatedAt = NOW - DAY - 1L
                )
            )
        )

        val result = repository.cleanupExpiredSessions(NOW)

        assertEquals(1, result.deletedSessionCount)
        verify(artifacts).removeStagedPdf("finalized", "staged/finalized.pdf")
        verify(artifacts, never()).remove("thumb/finalized.bdthumb", ArtifactKind.DOCUMENT_THUMBNAIL)
        verify(dao).deleteById("finalized")
    }

    @Test
    fun `cleanup skips finalized session when document row is missing`() = runTest {
        whenever(documentsRepository.getDocument(42L)).thenReturn(null)
        whenever(dao.getByStatuses(any())).thenReturn(
            listOf(
                entity(
                    sessionId = "finalized-missing-row",
                    status = PendingScanSessionStatus.FINALIZED,
                    documentId = 42L,
                    updatedAt = NOW - DAY - 1L
                )
            )
        )

        val result = repository.cleanupExpiredSessions(NOW)

        assertEquals(0, result.deletedSessionCount)
        verify(artifacts, never()).remove(any(), any())
        verify(dao, never()).deleteById("finalized-missing-row")
    }

    @Test
    fun `cleanup deletes inactive finalize failed session after seven days`() = runTest {
        whenever(dao.getByStatuses(any())).thenReturn(
            listOf(
                entity(
                    sessionId = "failed",
                    status = PendingScanSessionStatus.FINALIZE_FAILED,
                    documentId = null,
                    stagedPdfRef = "staged/failed.pdf",
                    thumbnailRef = "thumb/failed.bdthumb",
                    updatedAt = NOW - DAYS_7 - 1L
                )
            )
        )

        val result = repository.cleanupExpiredSessions(NOW)

        assertEquals(1, result.deletedSessionCount)
        verify(artifacts).removeStagedPdf("failed", "staged/failed.pdf")
        verify(artifacts).remove("thumb/failed.bdthumb", ArtifactKind.DOCUMENT_THUMBNAIL)
        verify(dao).deleteById("failed")
    }

    @Test
    fun `cleanup deletes inactive ready for review session after fourteen days`() = runTest {
        whenever(dao.getByStatuses(any())).thenReturn(
            listOf(
                entity(
                    sessionId = "ready",
                    status = PendingScanSessionStatus.READY_FOR_REVIEW,
                    documentId = null,
                    stagedPdfRef = "staged/ready.pdf",
                    updatedAt = NOW - DAYS_14 - 1L
                )
            )
        )

        val result = repository.cleanupExpiredSessions(NOW)

        assertEquals(1, result.deletedSessionCount)
        verify(artifacts).removeStagedPdf("ready", "staged/ready.pdf")
        verify(dao).deleteById("ready")
    }

    @Test
    fun `cleanup leaves non cleanup statuses untouched`() = runTest {
        whenever(dao.getByStatuses(any())).thenReturn(
            listOf(
                entity(
                    sessionId = "creating",
                    status = PendingScanSessionStatus.CREATING,
                    updatedAt = NOW - DAYS_14 - 1L
                ),
                entity(
                    sessionId = "finalizing",
                    status = PendingScanSessionStatus.FINALIZING,
                    updatedAt = NOW - DAYS_14 - 1L
                )
            )
        )

        val result = repository.cleanupExpiredSessions(NOW)

        assertEquals(0, result.deletedSessionCount)
        verify(artifacts, never()).remove(any(), any())
        verify(dao, never()).deleteById(any())
    }

    private fun session() = PendingScanSession(
        sessionId = "session-1",
        sourceType = PendingScanSessionSourceType.SCAN,
        stagedPdfRef = "staged/session-1.pdf",
        displayName = "Scan 2026.pdf",
        pageCount = 2,
        requiresSignature = true,
        status = PendingScanSessionStatus.READY_FOR_REVIEW,
        createdAt = 100L,
        updatedAt = 110L,
        lastOpenedAt = 120L,
        activeLeaseUntil = 180L
    )

    private fun entity(
        sessionId: String = "session-1",
        status: PendingScanSessionStatus,
        documentId: Long? = 42L,
        stagedPdfRef: String = "staged/session-1.pdf",
        thumbnailRef: String? = "thumb/session-1.bdthumb",
        updatedAt: Long = 110L,
        activeLeaseUntil: Long? = 180L
    ) = PendingScanSessionEntity(
        sessionId = sessionId,
        sourceType = PendingScanSessionSourceType.IMPORT,
        stagedPdfRef = stagedPdfRef,
        displayName = "Import.pdf",
        pageCount = 3,
        requiresSignature = false,
        status = status,
        documentId = documentId,
        thumbnailRef = thumbnailRef,
        errorCode = null,
        createdAt = 100L,
        updatedAt = updatedAt,
        lastOpenedAt = 120L,
        activeLeaseUntil = activeLeaseUntil
    )

    private companion object {
        const val THUMBNAIL_ID = "22222222-2222-4222-8222-222222222222"
        const val HOUR = 60L * 60L * 1000L
        const val DAY = 24L * HOUR
        const val DAYS_7 = 7L * DAY
        const val DAYS_14 = 14L * DAY
        const val NOW = 2_000_000_000L
    }
}
