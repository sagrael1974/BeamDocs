package com.rafaelpaula.beamdocs.documents.data.local.artifact

import com.rafaelpaula.beamdocs.core.file.ArtifactFailure
import com.rafaelpaula.beamdocs.core.artifact.ArtifactId
import com.rafaelpaula.beamdocs.core.artifact.ArtifactKind
import com.rafaelpaula.beamdocs.core.artifact.ArtifactRecord
import com.rafaelpaula.beamdocs.core.artifact.ArtifactRegistry
import com.rafaelpaula.beamdocs.core.artifact.ArtifactState
import com.rafaelpaula.beamdocs.core.file.ArtifactWriteResult
import com.rafaelpaula.beamdocs.core.artifact.DocumentPdfRef
import com.rafaelpaula.beamdocs.core.artifact.StagedPdfRef
import com.rafaelpaula.beamdocs.core.common.CoroutineDispatchers
import com.rafaelpaula.beamdocs.core.file.SecureArtifactCopyResult
import com.rafaelpaula.beamdocs.core.file.SecureDocumentStore
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestCoroutineScheduler
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

/**
 * Promotion is the staged-to-saved handoff. Its failure exits mint a ref before the bytes land, so
 * each one has to retire that ref instead of leaving a document artifact pointing at nothing.
 */
class RoomDocumentArtifactStorePromotionTest {

    private val stagedId = ArtifactId("3f1a6b2c-9d4e-4a7b-8c1d-0e2f3a4b5c6d")
    private val documentId = ArtifactId("8b2c1d0e-2f3a-4b5c-6d7e-8f9a0b1c2d3e")
    private val stagedRef = StagedPdfRef(stagedId)
    private val documentRef = DocumentPdfRef(documentId)
    private val stagedKey = "spdf-${stagedId.value}"
    private val documentKey = "dpdf-${documentId.value}"
    private val stagedPath = "/data/SecureDocuments/$stagedKey.bdpdf"

    private val registry: ArtifactRegistry = mock()
    private val documentStore: SecureDocumentStore = mock()

    private fun store(scheduler: TestCoroutineScheduler): RoomDocumentArtifactStore {
        val dispatcher = StandardTestDispatcher(scheduler)
        val dispatchers = CoroutineDispatchers(main = dispatcher, io = dispatcher, default = dispatcher)
        return RoomDocumentArtifactStore(
            registry = registry,
            paths = ArtifactStoragePathResolver(registry, documentStore),
            readPaths = ArtifactReadPathResolver(
                locators = LegacyArtifactLocatorResolver(registry, mock(), dispatchers),
                materializedPaths = ArtifactStoragePathResolver(registry, documentStore),
                materialization = mock()
            ),
            documentStore = documentStore,
            dispatchers = dispatchers
        )
    }

    private suspend fun stagedSourceIsReadable() {
        whenever(registry.recordOf(stagedRef)).thenReturn(
            ArtifactRecord(
                ref = stagedRef,
                state = ArtifactState.REGISTERED,
                storageKey = stagedKey,
                updatedAtMillis = 1L
            )
        )
        whenever(documentStore.artifactPath(stagedKey, ArtifactKind.STAGED_PDF)).thenReturn(stagedPath)
        whenever(documentStore.exists(stagedPath)).thenReturn(true)
        whenever(registry.mint(ArtifactKind.DOCUMENT_PDF)).thenReturn(documentRef)
        whenever(registry.recordOf(documentRef)).thenReturn(
            ArtifactRecord(
                ref = documentRef,
                state = ArtifactState.REGISTERED,
                storageKey = documentKey,
                updatedAtMillis = 1L
            )
        )
    }

    @Test
    fun `promotion copies the staged artifact and leaves the staged ref alone`() = runTest {
        stagedSourceIsReadable()
        whenever(documentStore.copyArtifactToStorageKey(stagedPath, documentKey, ArtifactKind.DOCUMENT_PDF))
            .thenReturn(SecureArtifactCopyResult.Created)

        assertEquals(
            ArtifactWriteResult.Written(documentRef),
            store(testScheduler).promoteStaged(stagedRef, ArtifactKind.DOCUMENT_PDF)
        )
        verify(registry, never()).updateState(stagedRef, ArtifactState.DELETED)
    }

    @Test
    fun `a copy failure retires the ref it minted`() = runTest {
        stagedSourceIsReadable()
        whenever(documentStore.copyArtifactToStorageKey(any(), any(), any()))
            .thenReturn(SecureArtifactCopyResult.Failed)

        assertEquals(
            ArtifactWriteResult.Failed(ArtifactFailure.IO_ERROR),
            store(testScheduler).promoteStaged(stagedRef, ArtifactKind.DOCUMENT_PDF)
        )
        verify(registry).updateState(documentRef, ArtifactState.DELETED)
    }

    /** No source, no mint: nothing may be registered for an artifact that cannot be produced. */
    @Test
    fun `an unreadable staged artifact is never promoted`() = runTest {
        whenever(registry.recordOf(stagedRef)).thenReturn(null)

        assertEquals(
            ArtifactWriteResult.Failed(ArtifactFailure.UNREADABLE),
            store(testScheduler).promoteStaged(stagedRef, ArtifactKind.DOCUMENT_PDF)
        )
        verify(registry, never()).mint(any())
    }
}
