package com.rafaelpaula.beamdocs.documents.data.local.artifact

import com.rafaelpaula.beamdocs.core.artifact.ArtifactId
import com.rafaelpaula.beamdocs.core.artifact.ArtifactIdFactory
import com.rafaelpaula.beamdocs.core.artifact.ArtifactKind
import com.rafaelpaula.beamdocs.core.artifact.ArtifactOwner
import com.rafaelpaula.beamdocs.core.artifact.ArtifactOwnerType
import com.rafaelpaula.beamdocs.core.artifact.ArtifactState
import com.rafaelpaula.beamdocs.core.artifact.ArtifactTransitionRejection
import com.rafaelpaula.beamdocs.core.artifact.ArtifactTransitionResult
import com.rafaelpaula.beamdocs.core.artifact.DocumentPdfRef
import com.rafaelpaula.beamdocs.core.common.CoroutineDispatchers
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestCoroutineScheduler
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.eq
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

class RoomArtifactRegistryTest {

    private val id = ArtifactId("3f1a6b2c-9d4e-4a7b-8c1d-0e2f3a4b5c6d")
    private val pdfRef = DocumentPdfRef(id)
    private val dao: ArtifactRegistryDao = mock()

    private fun registry(scheduler: TestCoroutineScheduler) = RoomArtifactRegistry(
        dao = dao,
        dispatchers = StandardTestDispatcher(scheduler).let {
            CoroutineDispatchers(main = it, io = it, default = it)
        },
        idFactory = ArtifactIdFactory { id },
        clock = { NOW }
    )

    @Test
    fun `minting stores a registered row`() = runTest {
        val ref = registry(testScheduler).mint(ArtifactKind.DOCUMENT_PDF)

        assertEquals(pdfRef, ref)
        verify(dao).insert(
            ArtifactRegistryEntity(
                artifactId = id.value,
                kind = "dpdf",
                state = "REGISTERED",
                storageKey = "dpdf-${id.value}",
                updatedAt = NOW
            )
        )
    }

    @Test
    fun `minting for a legacy owner stores the back reference`() = runTest {
        val owner = ArtifactOwner(ArtifactOwnerType.DOCUMENT_PDF, rowId = 42L)

        val ref = registry(testScheduler).mintPendingMigration(owner)

        assertEquals(pdfRef, ref)
        verify(dao).insert(
            ArtifactRegistryEntity(
                artifactId = id.value,
                kind = "dpdf",
                state = "MIGRATION_PENDING",
                ownerType = "DOCUMENT_PDF",
                ownerId = "42",
                updatedAt = NOW
            )
        )
    }

    @Test
    fun `minting twice for one owner returns the existing ref`() = runTest {
        val owner = ArtifactOwner(ArtifactOwnerType.DOCUMENT_PDF, rowId = 42L)
        whenever(dao.getByOwner("DOCUMENT_PDF", "42")).thenReturn(pendingEntity())

        val ref = registry(testScheduler).mintPendingMigration(owner)

        assertEquals(pdfRef, ref)
        verify(dao, never()).insert(any())
    }

    @Test
    fun `a ref read from the wrong kind is not resolved`() = runTest {
        whenever(dao.getById(id.value)).thenReturn(pendingEntity(kind = "dthumb"))

        assertNull(registry(testScheduler).recordOf(pdfRef))
    }

    @Test
    fun `a corrupt row reads as absent`() = runTest {
        whenever(dao.getById(id.value)).thenReturn(pendingEntity(state = "HALF_WRITTEN"))

        assertNull(registry(testScheduler).stateOf(pdfRef))
    }

    @Test
    fun `a rejected transition never reaches the database`() = runTest {
        whenever(dao.getById(id.value)).thenReturn(pendingEntity(state = "DELETED", ownerType = null, ownerId = null))

        val result = registry(testScheduler).updateState(pdfRef, ArtifactState.AVAILABLE)

        assertEquals(ArtifactTransitionResult.Rejected(ArtifactTransitionRejection.TERMINAL), result)
        verify(dao, never()).updateState(any(), any(), any(), any())
    }

    @Test
    fun `an allowed transition is applied with a compare and set on the previous state`() = runTest {
        whenever(dao.getById(id.value))
            .thenReturn(pendingEntity(state = "REGISTERED", ownerType = null, ownerId = null))
        whenever(dao.updateState(id.value, "REGISTERED", "AVAILABLE", NOW)).thenReturn(1)

        val result = registry(testScheduler).updateState(pdfRef, ArtifactState.AVAILABLE)

        assertEquals(ArtifactTransitionResult.Applied(ArtifactState.AVAILABLE), result)
    }

    /** Someone else moved the row between the read and the write; nothing is overwritten. */
    @Test
    fun `a lost compare and set is reported as rejected`() = runTest {
        whenever(dao.getById(id.value))
            .thenReturn(pendingEntity(state = "REGISTERED", ownerType = null, ownerId = null))
        whenever(dao.updateState(any(), any(), any(), any())).thenReturn(0)

        val result = registry(testScheduler).updateState(pdfRef, ArtifactState.AVAILABLE)

        assertEquals(
            ArtifactTransitionResult.Rejected(ArtifactTransitionRejection.NOT_ALLOWED),
            result
        )
    }

    @Test
    fun `materialising flips the state and drops the back reference in one statement`() = runTest {
        whenever(dao.getById(id.value)).thenReturn(pendingEntity())
        whenever(dao.markMaterialized(id.value, "MIGRATION_PENDING", "REGISTERED", "dpdf-test", NOW))
            .thenReturn(1)

        val result = registry(testScheduler).markMaterialized(pdfRef, "dpdf-test")

        assertEquals(ArtifactTransitionResult.Applied(ArtifactState.REGISTERED), result)
        verify(dao, never()).updateState(any(), any(), any(), any())
    }

    @Test
    fun `pending migrations are the completion signal`() = runTest {
        whenever(dao.existsInState("MIGRATION_PENDING")).thenReturn(true)
        assertTrue(registry(testScheduler).hasPendingMigrations())

        whenever(dao.existsInState("MIGRATION_PENDING")).thenReturn(false)
        assertFalse(registry(testScheduler).hasPendingMigrations())
    }

    @Test
    fun `listing a state maps the kind token and skips corrupt rows`() = runTest {
        whenever(dao.inState("MIGRATION_PENDING", "dpdf", 10))
            .thenReturn(listOf(pendingEntity(), pendingEntity(artifactId = "not-a-uuid")))

        val refs = registry(testScheduler)
            .refsIn(ArtifactState.MIGRATION_PENDING, ArtifactKind.DOCUMENT_PDF, limit = 10)

        assertEquals(listOf(pdfRef), refs)
    }

    @Test
    fun `an empty page is not queried`() = runTest {
        val refs = registry(testScheduler).refsIn(ArtifactState.REGISTERED, limit = 0)

        assertEquals(emptyList<Nothing>(), refs)
        verify(dao, never()).inState(any(), any(), any())
    }

    @Test
    fun `pruning covers both retired states`() = runTest {
        whenever(dao.pruneRetired(any(), eq(NOW))).thenReturn(3)

        assertEquals(3, registry(testScheduler).pruneRetired(NOW))
        verify(dao).pruneRetired(listOf("DELETED", "EXPIRED"), NOW)
    }

    private fun pendingEntity(
        artifactId: String = id.value,
        kind: String = "dpdf",
        state: String = "MIGRATION_PENDING",
        ownerType: String? = "DOCUMENT_PDF",
        ownerId: String? = "42"
    ) = ArtifactRegistryEntity(
        artifactId = artifactId,
        kind = kind,
        state = state,
        ownerType = ownerType,
        ownerId = ownerId,
        updatedAt = 1L
    )

    private companion object {
        const val NOW = 1_700_000_000_000L
    }
}
