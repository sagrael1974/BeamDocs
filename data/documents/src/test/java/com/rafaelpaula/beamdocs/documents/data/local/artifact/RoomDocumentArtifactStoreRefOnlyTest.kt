package com.rafaelpaula.beamdocs.documents.data.local.artifact

import com.rafaelpaula.beamdocs.core.artifact.ArtifactId
import com.rafaelpaula.beamdocs.core.artifact.ArtifactOwner
import com.rafaelpaula.beamdocs.core.artifact.ArtifactOwnerType
import com.rafaelpaula.beamdocs.core.artifact.ArtifactRecord
import com.rafaelpaula.beamdocs.core.artifact.ArtifactRegistry
import com.rafaelpaula.beamdocs.core.artifact.ArtifactState
import com.rafaelpaula.beamdocs.core.artifact.DocumentPdfRef
import com.rafaelpaula.beamdocs.core.common.CoroutineDispatchers
import com.rafaelpaula.beamdocs.core.file.ArtifactReadResult
import com.rafaelpaula.beamdocs.core.file.ReadablePdfPurpose
import com.rafaelpaula.beamdocs.core.file.SecureDocumentStore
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
import org.mockito.kotlin.whenever
import java.io.File

/**
 * Since D3 group 1 the store reads a ref only through its storage key. A `MIGRATION_PENDING` record
 * has none, and the 26 -> 27 escrow that once served it is not read, so such a ref is missing for
 * every read; a registered ref reads exactly as before.
 */
class RoomDocumentArtifactStoreRefOnlyTest {

    private val id = ArtifactId("3f1a6b2c-9d4e-4a7b-8c1d-0e2f3a4b5c6d")
    private val ref = DocumentPdfRef(id)
    private val storedPath = "/data/SecureDocuments/dpdf-key.bdpdf"

    private val registry: ArtifactRegistry = mock()
    private val documentStore: SecureDocumentStore = mock()

    private fun store(scheduler: TestCoroutineScheduler): RoomDocumentArtifactStore {
        val dispatcher = StandardTestDispatcher(scheduler)
        val dispatchers = CoroutineDispatchers(main = dispatcher, io = dispatcher, default = dispatcher)
        return RoomDocumentArtifactStore(
            registry = registry,
            paths = ArtifactStoragePathResolver(registry, documentStore),
            documentStore = documentStore,
            dispatchers = dispatchers
        )
    }

    private suspend fun pending() {
        whenever(registry.recordOf(ref)).thenReturn(
            ArtifactRecord(
                ref = ref,
                state = ArtifactState.MIGRATION_PENDING,
                legacyOwner = ArtifactOwner(ArtifactOwnerType.DOCUMENT_PDF, 7L),
                updatedAtMillis = 1L
            )
        )
        // Any file would be readable: only the missing storage key keeps a pending ref unread.
        whenever(documentStore.exists(any())).thenReturn(true)
        whenever(documentStore.withReadablePdfSuspending<String>(any(), any(), any())).thenReturn("opened")
        whenever(documentStore.plaintextSizeOf(any())).thenReturn(42L)
    }

    private suspend fun registered() {
        whenever(registry.recordOf(ref)).thenReturn(
            ArtifactRecord(ref = ref, state = ArtifactState.REGISTERED, storageKey = "dpdf-key", updatedAtMillis = 1L)
        )
        whenever(documentStore.artifactPath("dpdf-key", ref.kind)).thenReturn(storedPath)
        whenever(documentStore.exists(storedPath)).thenReturn(true)
    }

    @Test
    fun `a pending ref is missing and opens nothing`() = runTest {
        pending()

        val result = store(testScheduler).withReadableArtifact(ref, ReadablePdfPurpose.VIEW) { it.name }

        assertEquals(ArtifactReadResult.Missing, result)
        verify(documentStore, never()).withReadablePdfSuspending<String>(any(), any(), any())
    }

    @Test
    fun `a pending ref reports no plaintext size`() = runTest {
        pending()

        assertNull(store(testScheduler).plaintextSizeOf(ref))
        verify(documentStore, never()).plaintextSizeOf(any())
    }

    /** `verify` must keep its hands off a pending record, exactly as before. */
    @Test
    fun `verify reports a pending record without touching it`() = runTest {
        pending()

        assertEquals(ArtifactState.MIGRATION_PENDING, store(testScheduler).verify(ref))
        verify(registry, never()).updateState(any(), any())
    }

    @Test
    fun `a registered ref opens its storage-key file`() = runTest {
        registered()
        whenever(
            documentStore.withReadablePdfSuspending<String>(
                org.mockito.kotlin.eq(storedPath),
                org.mockito.kotlin.eq(ReadablePdfPurpose.VIEW),
                any()
            )
        ).thenReturn("opened")

        val result = store(testScheduler).withReadableArtifact(ref, ReadablePdfPurpose.VIEW) { file: File -> file.name }

        assertEquals(ArtifactReadResult.Success("opened"), result)
    }

    @Test
    fun `a registered ref reports the plaintext size of its storage-key file`() = runTest {
        registered()
        whenever(documentStore.plaintextSizeOf(storedPath)).thenReturn(42L)

        assertEquals(42L, store(testScheduler).plaintextSizeOf(ref))
    }
}
