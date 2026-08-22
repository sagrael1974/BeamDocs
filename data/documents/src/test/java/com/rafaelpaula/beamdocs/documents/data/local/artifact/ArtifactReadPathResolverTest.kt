package com.rafaelpaula.beamdocs.documents.data.local.artifact

import com.rafaelpaula.beamdocs.core.artifact.ArtifactId
import com.rafaelpaula.beamdocs.core.artifact.ArtifactKind
import com.rafaelpaula.beamdocs.core.artifact.ArtifactOwner
import com.rafaelpaula.beamdocs.core.artifact.ArtifactOwnerType
import com.rafaelpaula.beamdocs.core.artifact.ArtifactRecord
import com.rafaelpaula.beamdocs.core.artifact.ArtifactRegistry
import com.rafaelpaula.beamdocs.core.artifact.ArtifactState
import com.rafaelpaula.beamdocs.core.artifact.DocumentPdfRef
import com.rafaelpaula.beamdocs.core.common.CoroutineDispatchers
import com.rafaelpaula.beamdocs.core.file.SecureDocumentStore
import com.rafaelpaula.beamdocs.documents.domain.migration.ArtifactMaterializationScheduler
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestCoroutineScheduler
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.verify
import org.mockito.kotlin.verifyNoInteractions
import org.mockito.kotlin.whenever

/**
 * The dual-read window has one rule the rest of the app depends on: a read locates an artifact and
 * changes nothing. Migration remains the materialiser's job, and this resolver may only ask for it.
 */
class ArtifactReadPathResolverTest {

    private val id = ArtifactId("3f1a6b2c-9d4e-4a7b-8c1d-0e2f3a4b5c6d")
    private val ref = DocumentPdfRef(id)
    private val owner = ArtifactOwner(ArtifactOwnerType.DOCUMENT_PDF, 7L)
    private val legacyPath = "/data/SecureDocuments/invoice.bdpdf"
    private val storageKey = "dpdf-${id.value}"
    private val materializedPath = "/data/SecureDocuments/$storageKey.bdpdf"

    private val registry: ArtifactRegistry = mock()
    private val locatorDao: LegacyArtifactLocatorDao = mock()
    private val escrowDao: ArtifactEscrowDao = mock()
    private val documentStore: SecureDocumentStore = mock()
    private val materialization: ArtifactMaterializationScheduler = mock()

    private fun resolver(scheduler: TestCoroutineScheduler): ArtifactReadPathResolver {
        val dispatcher = StandardTestDispatcher(scheduler)
        return ArtifactReadPathResolver(
            locators = LegacyArtifactLocatorResolver(
                registry = registry,
                locatorDao = locatorDao,
                dispatchers = CoroutineDispatchers(main = dispatcher, io = dispatcher, default = dispatcher),
                escrowDao = escrowDao
            ),
            materializedPaths = ArtifactStoragePathResolver(registry, documentStore),
            materialization = materialization
        )
    }

    private fun pendingRecord() = ArtifactRecord(
        ref = ref,
        state = ArtifactState.MIGRATION_PENDING,
        legacyOwner = owner,
        updatedAtMillis = 1L
    )

    private fun materializedRecord() = ArtifactRecord(
        ref = ref,
        state = ArtifactState.AVAILABLE,
        storageKey = storageKey,
        updatedAtMillis = 2L
    )

    @Test
    fun `a pending ref reads through its legacy locator`() = runTest {
        whenever(registry.recordOf(ref)).thenReturn(pendingRecord())
        whenever(escrowDao.pendingLocator(id.value)).thenReturn(legacyPath)

        assertEquals(legacyPath, resolver(testScheduler).readPathOf(ref))
    }

    /** The whole point of S0-b: before it, every legacy row failed every ref-based read. */
    @Test
    fun `a pending ref no longer resolves to nothing just because it has no storage key`() = runTest {
        whenever(registry.recordOf(ref)).thenReturn(pendingRecord())
        whenever(escrowDao.pendingLocator(id.value)).thenReturn(legacyPath)

        resolver(testScheduler).readPathOf(ref)

        verify(documentStore, never()).artifactPath(any(), any())
    }

    /**
     * Reading is not migrating. The legacy file is opened where it lies: nothing is copied, the
     * record keeps its state, and no caller of this resolver becomes a hidden writer.
     */
    @Test
    fun `serving a legacy read writes no registry state`() = runTest {
        whenever(registry.recordOf(ref)).thenReturn(pendingRecord())
        whenever(escrowDao.pendingLocator(id.value)).thenReturn(legacyPath)

        resolver(testScheduler).readPathOf(ref)

        verify(registry, never()).updateState(any(), any())
        verify(registry, never()).markMaterialized(any(), any())
        verify(documentStore, never()).copyArtifactToStorageKey(any(), any(), any())
        verify(documentStore, never()).deleteArtifact(any())
    }

    /** So the pending set drains and `hasPendingMigrations()` can reach false. */
    @Test
    fun `a legacy hit asks the materialiser to run`() = runTest {
        whenever(registry.recordOf(ref)).thenReturn(pendingRecord())
        whenever(escrowDao.pendingLocator(id.value)).thenReturn(legacyPath)

        resolver(testScheduler).readPathOf(ref)

        verify(materialization).enqueue()
    }

    /**
     * The enqueue is a maintenance hint, not part of the read. A scheduler that throws — WorkManager
     * unavailable, the process shutting down — must not cost the user a document whose file was
     * found. Nothing is logged: the throwable could carry an artifact identity.
     */
    @Test
    fun `a throwing scheduler does not fail the read`() = runTest {
        whenever(registry.recordOf(ref)).thenReturn(pendingRecord())
        whenever(escrowDao.pendingLocator(id.value)).thenReturn(legacyPath)
        whenever(materialization.enqueue()).thenThrow(IllegalStateException("scheduler unavailable"))

        assertEquals(legacyPath, resolver(testScheduler).readPathOf(ref))

        verify(registry, never()).updateState(any(), any())
        verify(registry, never()).markMaterialized(any(), any())
        verify(documentStore, never()).copyArtifactToStorageKey(any(), any(), any())
        verify(documentStore, never()).deleteArtifact(any())
    }

    /**
     * `MIGRATION_PENDING` → `MISSING` is the materialiser's decision. A read that cannot find the
     * legacy value returns nothing and leaves the record exactly as it was.
     */
    @Test
    fun `a pending ref without a legacy value stays pending`() = runTest {
        whenever(registry.recordOf(ref)).thenReturn(pendingRecord())
        whenever(escrowDao.pendingLocator(id.value)).thenReturn(null)

        assertNull(resolver(testScheduler).readPathOf(ref))

        verify(registry, never()).updateState(any(), any())
        verifyNoInteractions(materialization)
    }

    @Test
    fun `a materialised ref resolves through its storage key`() = runTest {
        whenever(registry.recordOf(ref)).thenReturn(materializedRecord())
        whenever(documentStore.artifactPath(storageKey, ArtifactKind.DOCUMENT_PDF))
            .thenReturn(materializedPath)

        assertEquals(materializedPath, resolver(testScheduler).readPathOf(ref))
    }

    /** A materialised record has no back-reference left, so it must not queue a migration pass. */
    @Test
    fun `a materialised ref does not ask the materialiser to run`() = runTest {
        whenever(registry.recordOf(ref)).thenReturn(materializedRecord())
        whenever(documentStore.artifactPath(storageKey, ArtifactKind.DOCUMENT_PDF))
            .thenReturn(materializedPath)

        resolver(testScheduler).readPathOf(ref)

        verifyNoInteractions(materialization)
    }

    @Test
    fun `an unknown ref resolves to nothing`() = runTest {
        whenever(registry.recordOf(ref)).thenReturn(null)

        assertNull(resolver(testScheduler).readPathOf(ref))
        verifyNoInteractions(materialization)
    }
}
