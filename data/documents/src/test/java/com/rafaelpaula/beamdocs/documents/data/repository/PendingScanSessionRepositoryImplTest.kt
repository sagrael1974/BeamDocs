package com.rafaelpaula.beamdocs.documents.data.repository

import com.rafaelpaula.beamdocs.core.artifact.ArtifactId
import com.rafaelpaula.beamdocs.core.artifact.StagedPdfRef
import com.rafaelpaula.beamdocs.documents.data.local.artifact.PendingScanArtifactAccess
import com.rafaelpaula.beamdocs.documents.data.local.DocumentsDao
import com.rafaelpaula.beamdocs.documents.data.local.PendingScanSessionDao
import com.rafaelpaula.beamdocs.documents.data.local.PendingScanSessionEntity
import com.rafaelpaula.beamdocs.documents.domain.model.PendingScanSession
import com.rafaelpaula.beamdocs.documents.domain.model.PendingScanSessionSourceType
import com.rafaelpaula.beamdocs.documents.domain.model.PendingScanSessionStatus
import com.rafaelpaula.beamdocs.documents.domain.model.StagedPreviewSource
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.mockito.kotlin.anyOrNull
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.argThat
import org.mockito.kotlin.eq
import org.mockito.kotlin.mock
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

class PendingScanSessionRepositoryImplTest {

    private lateinit var dao: PendingScanSessionDao
    private lateinit var documentsDao: DocumentsDao
    private lateinit var artifacts: PendingScanArtifactAccess
    private lateinit var repository: PendingScanSessionRepositoryImpl

    @Before
    fun setUp() {
        dao = mock()
        documentsDao = mock()
        // The mapper resolves the preview source for every session it maps, and the return type is
        // not nullable: an unstubbed suspend call would hand the mapper a null and NPE the caller.
        artifacts = mock {
            onBlocking { stagedPreviewSource(anyOrNull()) } doReturn StagedPreviewSource.Unavailable
        }
        repository = PendingScanSessionRepositoryImpl(
            dao = dao,
            documentsDao = documentsDao,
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
     * ref for whoever only has to name it, and whether that file survives promotion. All three come
     * from one resolution while mapping, so nothing above the data layer ever classifies the stored
     * column itself.
     */
    @Test
    fun `mapping resolves the staged artifact as a path, a ref and a preview source`() = runTest {
        val ref = StagedPdfRef(ArtifactId("55555555-5555-4555-8555-555555555555"))
        val source = StagedPreviewSource.Stable("resolved/session-1.pdf")
        whenever(dao.getById("session-1"))
            .thenReturn(entity(status = PendingScanSessionStatus.READY_FOR_REVIEW))
        whenever(artifacts.stagedPreviewSource("staged/session-1.pdf")).thenReturn(source)
        whenever(artifacts.stagedPdfRef("session-1", "staged/session-1.pdf")).thenReturn(ref)

        val loaded = repository.getSession("session-1")

        assertEquals("resolved/session-1.pdf", loaded?.stagedPdfPath)
        assertEquals(ref, loaded?.stagedPdf)
        assertEquals(source, loaded?.stagedPreviewSource)
    }
    @Test
    fun `missing session maps to null`() = runTest {
        whenever(dao.getById("missing")).thenReturn(null)
        whenever(dao.observeById("missing")).thenReturn(flowOf(null))

        assertNull(repository.getSession("missing"))
        assertNull(repository.observeSession("missing").first())
    }

    @Test
    fun `status lease and delete delegate to dao`() = runTest {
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
        verify(artifacts).removeStagedPdf("session-1", "staged/session-1.pdf")
        verify(dao).deleteById("session-1")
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
}
