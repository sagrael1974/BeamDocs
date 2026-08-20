package com.rafaelpaula.beamdocs.documents.data.local.artifact

import com.rafaelpaula.beamdocs.core.artifact.ArtifactId
import com.rafaelpaula.beamdocs.core.artifact.ArtifactIdFactory
import com.rafaelpaula.beamdocs.core.artifact.ArtifactRefCodec
import com.rafaelpaula.beamdocs.core.artifact.ArtifactRegistry
import com.rafaelpaula.beamdocs.core.artifact.DocumentPdfRef
import com.rafaelpaula.beamdocs.core.artifact.DocumentThumbnailRef
import com.rafaelpaula.beamdocs.core.artifact.StagedPdfRef
import com.rafaelpaula.beamdocs.core.common.CoroutineDispatchers
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestCoroutineScheduler
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.eq
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

/**
 * The read-side half of the ref seam: every document and session has to be nameable as an artifact,
 * including the rows created after the 23 → 24 migration, which carry no registry row at all.
 *
 * Two properties are load-bearing and are asserted through a real [RoomArtifactRegistry] over a
 * mocked DAO rather than through a mocked registry, because both are properties of the *row* and
 * not of a call: a column that already holds a ref writes nothing, and a legacy column that already
 * has its ref gets that ref back rather than a second one.
 */
class DocumentArtifactRefsTest {

    private val id = ArtifactId("3f1a6b2c-9d4e-4a7b-8c1d-0e2f3a4b5c6d")
    private val otherId = ArtifactId("8c1d0e2f-3a4b-4c6d-9d4e-3f1a6b2c5c6d")
    private val legacyPath = "/data/SecureDocuments/invoice.bdpdf"
    private val sessionId = "session-1"

    private val dao: ArtifactRegistryDao = mock()
    private val locatorDao: LegacyArtifactLocatorDao = mock()

    private fun refs(scheduler: TestCoroutineScheduler): DocumentArtifactRefs {
        val dispatcher = StandardTestDispatcher(scheduler)
        val dispatchers = CoroutineDispatchers(main = dispatcher, io = dispatcher, default = dispatcher)
        val registry: ArtifactRegistry = RoomArtifactRegistry(
            dao = dao,
            dispatchers = dispatchers,
            idFactory = ArtifactIdFactory { id },
            clock = { NOW }
        )
        return DocumentArtifactRefs(
            locators = LegacyArtifactLocatorResolver(
                registry = registry,
                locatorDao = locatorDao,
                dispatchers = dispatchers
            ),
            registry = registry
        )
    }

    private fun pendingRow(artifactId: String, ownerType: String, ownerId: String, kind: String) =
        ArtifactRegistryEntity(
            artifactId = artifactId,
            kind = kind,
            state = "MIGRATION_PENDING",
            ownerType = ownerType,
            ownerId = ownerId,
            updatedAt = NOW
        )

    @Test
    fun `a column that already holds a ref decodes to it`() = runTest {
        val stored = ArtifactRefCodec.encode(DocumentPdfRef(id))

        assertEquals(DocumentPdfRef(id), refs(testScheduler).pdfRef(documentId = 7L, stored = stored))
    }

    /** A read may mint identity, but only for a row that has none. A ref column already has one. */
    @Test
    fun `a column that already holds a ref writes nothing`() = runTest {
        val stored = ArtifactRefCodec.encode(DocumentPdfRef(id))

        refs(testScheduler).pdfRef(documentId = 7L, stored = stored)

        verify(dao, never()).insert(any())
        verify(dao, never()).getByOwner(any(), any())
    }

    @Test
    fun `a legacy column with no registry row mints exactly one pending ref`() = runTest {
        whenever(dao.getByOwner(eq("DOCUMENT_PDF"), eq("7"))).thenReturn(null)

        val ref = refs(testScheduler).pdfRef(documentId = 7L, stored = legacyPath)

        assertEquals(DocumentPdfRef(id), ref)
        verify(dao).insert(pendingRow(id.value, "DOCUMENT_PDF", "7", kind = "dpdf"))
    }

    /** The 23 → 24 migration already minted for this row; a read must not mint a second identity. */
    @Test
    fun `a legacy column whose row already exists returns that ref without minting`() = runTest {
        whenever(dao.getByOwner(eq("DOCUMENT_PDF"), eq("7")))
            .thenReturn(pendingRow(otherId.value, "DOCUMENT_PDF", "7", kind = "dpdf"))

        val ref = refs(testScheduler).pdfRef(documentId = 7L, stored = legacyPath)

        assertEquals(DocumentPdfRef(otherId), ref)
        verify(dao, never()).insert(any())
    }

    /** The materialiser rewrites the column mid-window; both shapes have to name one artifact. */
    @Test
    fun `the legacy shape and the ref shape of one row agree`() = runTest {
        whenever(dao.getByOwner(eq("DOCUMENT_PDF"), eq("7"))).thenReturn(null)
        val subject = refs(testScheduler)

        val fromLegacy = subject.pdfRef(documentId = 7L, stored = legacyPath)
        val fromRef = subject.pdfRef(
            documentId = 7L,
            stored = ArtifactRefCodec.encode(DocumentPdfRef(id))
        )

        assertEquals(fromLegacy, fromRef)
    }

    /**
     * The detail screen reads one row as a snapshot and as a flow, so two mints for one owner can
     * race. The loser must adopt the winner's ref, not surface the constraint rejection.
     */
    @Test
    fun `a mint that loses the owner race adopts the winning ref`() = runTest {
        val winner = pendingRow(otherId.value, "DOCUMENT_PDF", "7", kind = "dpdf")
        whenever(dao.getByOwner(eq("DOCUMENT_PDF"), eq("7"))).thenReturn(null, winner)
        whenever(dao.insert(any())).thenThrow(IllegalStateException("UNIQUE constraint failed"))

        val ref = refs(testScheduler).pdfRef(documentId = 7L, stored = legacyPath)

        assertEquals(DocumentPdfRef(otherId), ref)
    }

    /** A row that cannot be named is still a row that reads: the caller falls back to its path. */
    @Test
    fun `a mint that keeps failing resolves to nothing instead of throwing`() = runTest {
        whenever(dao.getByOwner(eq("DOCUMENT_PDF"), eq("7"))).thenReturn(null)
        whenever(dao.insert(any())).thenThrow(IllegalStateException("disk full"))

        assertNull(refs(testScheduler).pdfRef(documentId = 7L, stored = legacyPath))
    }

    @Test
    fun `a blank column resolves to nothing`() = runTest {
        val subject = refs(testScheduler)

        assertNull(subject.pdfRef(documentId = 7L, stored = "   "))
        assertNull(subject.pdfRef(documentId = 7L, stored = null))
        verify(dao, never()).insert(any())
    }

    /** A ref read from the wrong column is not a file name, so it must not fall back to a mint. */
    @Test
    fun `a well formed ref of another kind resolves to nothing`() = runTest {
        val stored = ArtifactRefCodec.encode(DocumentThumbnailRef(id))

        assertNull(refs(testScheduler).pdfRef(documentId = 7L, stored = stored))
        verify(dao, never()).insert(any())
    }

    /** An unsaved row has no owner key, and `ArtifactOwner` rejects one — so never build it. */
    @Test
    fun `a document with no row id resolves to nothing`() = runTest {
        assertNull(refs(testScheduler).pdfRef(documentId = 0L, stored = legacyPath))
        verify(dao, never()).insert(any())
    }

    @Test
    fun `a staged column mints against the session key`() = runTest {
        whenever(dao.getByOwner(eq("PENDING_SCAN_PDF"), eq(sessionId))).thenReturn(null)

        val ref = refs(testScheduler).stagedPdfRef(sessionId = sessionId, stored = legacyPath)

        assertEquals(StagedPdfRef(id), ref)
        verify(dao).insert(pendingRow(id.value, "PENDING_SCAN_PDF", sessionId, kind = "spdf"))
    }

    @Test
    fun `a staged column that already holds a ref decodes to it`() = runTest {
        val stored = ArtifactRefCodec.encode(StagedPdfRef(id))

        assertEquals(
            StagedPdfRef(id),
            refs(testScheduler).stagedPdfRef(sessionId = sessionId, stored = stored)
        )
        verify(dao, never()).insert(any())
    }

    @Test
    fun `a session with no id resolves to nothing`() = runTest {
        assertNull(refs(testScheduler).stagedPdfRef(sessionId = "", stored = legacyPath))
        verify(dao, never()).insert(any())
    }

    private companion object {
        const val NOW = 1_700_000_000_000L
    }
}
