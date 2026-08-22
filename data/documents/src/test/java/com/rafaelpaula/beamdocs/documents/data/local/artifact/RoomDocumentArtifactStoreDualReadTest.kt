package com.rafaelpaula.beamdocs.documents.data.local.artifact

import com.rafaelpaula.beamdocs.core.artifact.ArtifactId
import com.rafaelpaula.beamdocs.core.artifact.ArtifactOwner
import com.rafaelpaula.beamdocs.core.artifact.ArtifactOwnerType
import com.rafaelpaula.beamdocs.core.artifact.ArtifactRecord
import com.rafaelpaula.beamdocs.core.artifact.ArtifactRegistry
import com.rafaelpaula.beamdocs.core.artifact.ArtifactState
import com.rafaelpaula.beamdocs.core.artifact.DocumentPdfRef
import com.rafaelpaula.beamdocs.core.artifact.DocumentThumbnailRef
import com.rafaelpaula.beamdocs.core.common.CoroutineDispatchers
import com.rafaelpaula.beamdocs.core.file.ArtifactFailure
import com.rafaelpaula.beamdocs.core.file.ArtifactReadResult
import com.rafaelpaula.beamdocs.core.file.ReadablePdfPurpose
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
import org.mockito.kotlin.whenever
import java.io.File

/**
 * Every document the 23 → 24 migration touched is `MIGRATION_PENDING`, and the store resolved only
 * materialised records — so a ref-based read of an existing document failed outright. These pin the
 * reads that now go through the legacy locator, and pin that they stay reads.
 */
class RoomDocumentArtifactStoreDualReadTest {

    private val id = ArtifactId("3f1a6b2c-9d4e-4a7b-8c1d-0e2f3a4b5c6d")
    private val ref = DocumentPdfRef(id)
    private val owner = ArtifactOwner(ArtifactOwnerType.DOCUMENT_PDF, 7L)
    private val legacyPath = "/data/SecureDocuments/invoice.bdpdf"

    private val registry: ArtifactRegistry = mock()
    private val locatorDao: LegacyArtifactLocatorDao = mock()
    private val escrowDao: ArtifactEscrowDao = mock()
    private val documentStore: SecureDocumentStore = mock()
    private val materialization: ArtifactMaterializationScheduler = mock()

    private fun store(scheduler: TestCoroutineScheduler): RoomDocumentArtifactStore {
        val dispatcher = StandardTestDispatcher(scheduler)
        val dispatchers = CoroutineDispatchers(main = dispatcher, io = dispatcher, default = dispatcher)
        return RoomDocumentArtifactStore(
            registry = registry,
            paths = ArtifactStoragePathResolver(registry, documentStore),
            readPaths = ArtifactReadPathResolver(
                locators = LegacyArtifactLocatorResolver(registry, locatorDao, dispatchers, escrowDao),
                materializedPaths = ArtifactStoragePathResolver(registry, documentStore),
                materialization = materialization
            ),
            documentStore = documentStore,
            dispatchers = dispatchers
        )
    }

    private suspend fun pendingWithLegacyFile() {
        whenever(registry.recordOf(ref)).thenReturn(
            ArtifactRecord(
                ref = ref,
                state = ArtifactState.MIGRATION_PENDING,
                legacyOwner = owner,
                updatedAtMillis = 1L
            )
        )
        whenever(escrowDao.pendingLocator(id.value)).thenReturn(legacyPath)
        whenever(documentStore.exists(legacyPath)).thenReturn(true)
    }

    @Test
    fun `a pending document opens its legacy file`() = runTest {
        pendingWithLegacyFile()
        whenever(
            documentStore.withReadablePdfSuspending<String>(any(), any(), any())
        ).thenReturn("page-1")

        val result = store(testScheduler)
            .withReadableArtifact(ref, ReadablePdfPurpose.VIEWER_SESSION) { file: File -> file.name }

        assertEquals(ArtifactReadResult.Success("page-1"), result)
    }

    /** Opening a legacy file is not a migration step: nothing is copied and no state is written. */
    @Test
    fun `reading a pending document leaves the record pending`() = runTest {
        pendingWithLegacyFile()
        whenever(
            documentStore.withReadablePdfSuspending<String>(any(), any(), any())
        ).thenReturn("page-1")

        store(testScheduler).withReadableArtifact(ref, ReadablePdfPurpose.VIEWER_SESSION) { it.name }

        verify(registry, never()).updateState(any(), any())
        verify(registry, never()).markMaterialized(any(), any())
        verify(documentStore, never()).copyArtifactToStorageKey(any(), any(), any())
        verify(documentStore, never()).deleteArtifact(any())
    }

    @Test
    fun `a pending document reports its plaintext size`() = runTest {
        pendingWithLegacyFile()
        whenever(documentStore.plaintextSizeOf(legacyPath)).thenReturn(2_048L)

        assertEquals(2_048L, store(testScheduler).plaintextSizeOf(ref))
    }

    /**
     * The legacy file is gone. The read reports absence; deciding that the artifact is `MISSING`
     * belongs to [ArtifactMaterializer], which runs off the enqueue this read already requested.
     */
    @Test
    fun `a pending document whose legacy file vanished reads as missing without a state write`() = runTest {
        pendingWithLegacyFile()
        whenever(documentStore.exists(legacyPath)).thenReturn(false)

        val result = store(testScheduler).withReadableArtifact(ref, ReadablePdfPurpose.VIEWER_SESSION) { it.name }

        assertEquals(ArtifactReadResult.Missing, result)
        verify(registry, never()).updateState(any(), any())
    }

    @Test
    fun `a pending document with no legacy locator left reads as missing`() = runTest {
        whenever(registry.recordOf(ref)).thenReturn(
            ArtifactRecord(
                ref = ref,
                state = ArtifactState.MIGRATION_PENDING,
                legacyOwner = owner,
                updatedAtMillis = 1L
            )
        )
        whenever(locatorDao.documentPdf(7L)).thenReturn(null)

        assertEquals(
            ArtifactReadResult.Missing,
            store(testScheduler).withReadableArtifact(ref, ReadablePdfPurpose.VIEWER_SESSION) { it.name }
        )
        assertNull(store(testScheduler).plaintextSizeOf(ref))
        verify(registry, never()).updateState(any(), any())
    }

    /**
     * Dual-read locates a thumbnail just as well, but the PDF-shaped read still refuses it: the
     * fallback widens which records resolve, never which kinds may be opened as a PDF.
     */
    @Test
    fun `a pending thumbnail is still not readable as a pdf`() = runTest {
        val thumbnailRef = DocumentThumbnailRef(id)
        whenever(registry.recordOf(thumbnailRef)).thenReturn(
            ArtifactRecord(
                ref = thumbnailRef,
                state = ArtifactState.MIGRATION_PENDING,
                legacyOwner = ArtifactOwner(ArtifactOwnerType.DOCUMENT_THUMBNAIL, 7L),
                updatedAtMillis = 1L
            )
        )
        whenever(escrowDao.pendingLocator(id.value)).thenReturn(legacyPath)
        whenever(documentStore.exists(legacyPath)).thenReturn(true)

        assertEquals(
            ArtifactReadResult.Failed(ArtifactFailure.UNREADABLE),
            store(testScheduler).withReadableArtifact(thumbnailRef, ReadablePdfPurpose.VIEWER_SESSION) { it.name }
        )
    }

    /**
     * `verify` is the one path that may write state, and it must keep its hands off a pending
     * record: flipping it to `AVAILABLE` off a legacy file would drop the back-reference the
     * materialiser still needs.
     */
    @Test
    fun `verify reports a pending record without touching it`() = runTest {
        pendingWithLegacyFile()

        assertEquals(ArtifactState.MIGRATION_PENDING, store(testScheduler).verify(ref))
        verify(registry, never()).updateState(any(), any())
    }
}
