package com.rafaelpaula.beamdocs.documents.data.local.artifact

import com.rafaelpaula.beamdocs.core.file.ArtifactFailure
import com.rafaelpaula.beamdocs.core.artifact.ArtifactId
import com.rafaelpaula.beamdocs.core.artifact.ArtifactKind
import com.rafaelpaula.beamdocs.core.artifact.ArtifactOwner
import com.rafaelpaula.beamdocs.core.artifact.ArtifactOwnerType
import com.rafaelpaula.beamdocs.core.artifact.ArtifactRecord
import com.rafaelpaula.beamdocs.core.artifact.ArtifactRegistry
import com.rafaelpaula.beamdocs.core.artifact.ArtifactState
import com.rafaelpaula.beamdocs.core.file.ArtifactWriteResult
import com.rafaelpaula.beamdocs.core.file.DocumentArtifactStore
import com.rafaelpaula.beamdocs.core.artifact.DocumentPdfRef
import com.rafaelpaula.beamdocs.core.artifact.StagedPdfRef
import com.rafaelpaula.beamdocs.core.common.CoroutineDispatchers
import com.rafaelpaula.beamdocs.core.file.SecureArtifactCopyResult
import com.rafaelpaula.beamdocs.core.file.SecureDocumentStore
import com.rafaelpaula.beamdocs.documents.domain.model.StagedPreviewSource
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestCoroutineScheduler
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.eq
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.verify
import org.mockito.kotlin.verifyNoInteractions
import org.mockito.kotlin.whenever

/**
 * The staged half of dual-read: registration, promotion into a saved document, and the removal
 * paths a discarded or expired session runs. Every failure exit here deletes a file or retires a
 * row, so each one is pinned.
 */
class RegistryPendingScanArtifactAccessTest {

    private val stagedId = ArtifactId("3f1a6b2c-9d4e-4a7b-8c1d-0e2f3a4b5c6d")
    private val documentId = ArtifactId("8b2c1d0e-2f3a-4b5c-6d7e-8f9a0b1c2d3e")
    private val stagedRef = StagedPdfRef(stagedId)
    private val stagedLocator = "spdf:${stagedId.value}"
    private val storageKey = "spdf-${stagedId.value}"
    private val stagedOwner = ArtifactOwner(ArtifactOwnerType.PENDING_SCAN_PDF, SESSION_ID)

    private val registry: ArtifactRegistry = mock()
    private val artifactStore: DocumentArtifactStore = mock()
    private val documentStore: SecureDocumentStore = mock()

    private fun access(scheduler: TestCoroutineScheduler): RegistryPendingScanArtifactAccess {
        val dispatcher = StandardTestDispatcher(scheduler)
        val dispatchers = CoroutineDispatchers(main = dispatcher, io = dispatcher, default = dispatcher)
        val locators = LegacyArtifactLocatorResolver()
        return RegistryPendingScanArtifactAccess(
            registry = registry,
            locators = locators,
            artifactPaths = DocumentArtifactPaths(
                locators = locators,
                storagePaths = ArtifactStoragePathResolver(registry, documentStore)
            ),
            artifactRefs = DocumentArtifactRefs(locators = locators),
            artifactStore = artifactStore,
            documentStore = documentStore,
            dispatchers = dispatchers
        )
    }

    private fun registeredStaged() = ArtifactRecord(
        ref = stagedRef,
        state = ArtifactState.REGISTERED,
        storageKey = storageKey,
        updatedAtMillis = 1L
    )

    @Test
    fun `registration returns the ref the copy landed under`() = runTest {
        whenever(registry.mint(ArtifactKind.STAGED_PDF)).thenReturn(stagedRef)
        whenever(registry.recordOf(stagedRef)).thenReturn(registeredStaged())
        whenever(documentStore.copyArtifactToStorageKey("staged.pdf", storageKey, ArtifactKind.STAGED_PDF))
            .thenReturn(SecureArtifactCopyResult.Created)

        assertEquals(stagedLocator, access(testScheduler).register("staged.pdf"))
    }

    /** A copy that never landed must retire its row rather than leave a ref pointing at nothing. */
    @Test
    fun `a failed copy retires the minted ref`() = runTest {
        whenever(registry.mint(ArtifactKind.STAGED_PDF)).thenReturn(stagedRef)
        whenever(registry.recordOf(stagedRef)).thenReturn(registeredStaged())
        whenever(documentStore.copyArtifactToStorageKey(any(), any(), any()))
            .thenReturn(SecureArtifactCopyResult.Failed)

        assertNull(access(testScheduler).register("staged.pdf"))
        verify(registry).updateState(stagedRef, ArtifactState.DELETED)
    }

    @Test
    fun `a registered staged pdf is promoted through the artifact store`() = runTest {
        whenever(registry.recordOf(stagedRef)).thenReturn(registeredStaged())
        whenever(artifactStore.promoteStaged(stagedRef, ArtifactKind.DOCUMENT_PDF))
            .thenReturn(ArtifactWriteResult.Written(DocumentPdfRef(documentId)))

        assertEquals(
            "dpdf:${documentId.value}",
            access(testScheduler).promoteToDocumentPdf(SESSION_ID, stagedLocator)
        )
        verify(documentStore, never()).securePdf(any())
    }

    @Test
    fun `a failed promotion reports no locator`() = runTest {
        whenever(registry.recordOf(stagedRef)).thenReturn(registeredStaged())
        whenever(artifactStore.promoteStaged(stagedRef, ArtifactKind.DOCUMENT_PDF))
            .thenReturn(ArtifactWriteResult.Failed(ArtifactFailure.IO_ERROR))

        assertNull(access(testScheduler).promoteToDocumentPdf(SESSION_ID, stagedLocator))
    }

    /** D3 group 2: a legacy path names nothing, so removing it deletes nothing. */
    @Test
    fun `removing a legacy value deletes nothing`() = runTest {
        access(testScheduler).remove("staged.pdf", ArtifactKind.STAGED_PDF)

        verify(documentStore, never()).deleteArtifact(any())
        verify(artifactStore, never()).delete(any())
    }

    @Test
    fun `removing nothing touches no storage`() = runTest {
        access(testScheduler).remove(null, ArtifactKind.STAGED_PDF)

        verify(documentStore, never()).deleteArtifact(any())
        verify(artifactStore, never()).delete(any())
    }

    @Test
    fun `a staged path resolves through the registry storage key`() = runTest {
        whenever(registry.recordOf(stagedRef)).thenReturn(registeredStaged())
        whenever(documentStore.artifactPath(eq(storageKey), eq(ArtifactKind.STAGED_PDF)))
            .thenReturn("/data/SecureDocuments/$storageKey.bdpdf")

        assertEquals(
            "/data/SecureDocuments/$storageKey.bdpdf",
            access(testScheduler).stagedPdfPath(stagedLocator)
        )
    }

    /**
     * A materialized ref is promoted by copy and the staged file is left in place - a preview may
     * keep reading it while finalization runs.
     */
    @Test
    fun `a materialized staged ref is a stable preview source`() = runTest {
        whenever(registry.recordOf(stagedRef)).thenReturn(registeredStaged())
        whenever(documentStore.artifactPath(eq(storageKey), eq(ArtifactKind.STAGED_PDF)))
            .thenReturn("/data/SecureDocuments/$storageKey.bdpdf")

        assertEquals(
            StagedPreviewSource.Stable("/data/SecureDocuments/$storageKey.bdpdf"),
            access(testScheduler).stagedPreviewSource(stagedLocator)
        )
    }

    @Test
    fun `nothing staged is no preview source at all`() = runTest {
        assertEquals(
            StagedPreviewSource.Unavailable,
            access(testScheduler).stagedPreviewSource(null)
        )
    }

    private fun pendingStaged() = ArtifactRecord(
        ref = stagedRef,
        state = ArtifactState.MIGRATION_PENDING,
        legacyOwner = stagedOwner,
        updatedAtMillis = 1L
    )

    /**
     * D3 group 1: a legacy staged path is never promoted. Nothing is encrypted, copied, minted or
     * retired, so the save fails before it writes anything and the session keeps its file.
     */
    @Test
    fun `a legacy staged path is not promoted and touches nothing`() = runTest {
        assertNull(access(testScheduler).promoteToDocumentPdf(SESSION_ID, "staged.pdf"))

        verifyNoInteractions(documentStore)
        verify(artifactStore, never()).promoteStaged(any(), any())
        verify(registry, never()).mint(any())
        verify(registry, never()).updateState(any(), any())
    }

    @Test
    fun `a legacy staged path identifies no ref and no preview`() = runTest {
        val access = access(testScheduler)

        assertNull(access.stagedPdfRef(SESSION_ID, "staged.pdf"))
        assertNull(access.stagedPdfPath("staged.pdf"))
        assertEquals(StagedPreviewSource.Unavailable, access.stagedPreviewSource("staged.pdf"))
        verify(registry, never()).mint(any())
    }

    /** The escrow is no longer read: a pending ref has no storage key and resolves to nothing. */
    @Test
    fun `a pending staged ref resolves to no path and no preview`() = runTest {
        whenever(registry.recordOf(stagedRef)).thenReturn(pendingStaged())
        val access = access(testScheduler)

        assertNull(access.stagedPdfPath(stagedLocator))
        assertEquals(StagedPreviewSource.Unavailable, access.stagedPreviewSource(stagedLocator))
        verify(documentStore, never()).artifactPath(any(), any())
    }

    /** Removing a pending ref retires it; the file only its escrow named is not deleted. */
    @Test
    fun `removing a pending staged ref retires it without deleting any file`() = runTest {
        whenever(registry.recordOf(stagedRef)).thenReturn(pendingStaged())

        access(testScheduler).remove(stagedLocator, ArtifactKind.STAGED_PDF)

        verify(artifactStore).delete(stagedRef)
        verify(documentStore, never()).deleteArtifact(any())
    }

    /** D3 group 2: a legacy staged path names nothing; it deletes, mints and retires nothing. */
    @Test
    fun `removing the legacy staged pdf of a session deletes nothing and writes no registry state`() = runTest {
        access(testScheduler).removeStagedPdf(SESSION_ID, "staged.pdf")

        verify(documentStore, never()).deleteArtifact(any())
        verify(registry, never()).updateState(any(), any())
        verify(artifactStore, never()).delete(any())
    }

    /** The session row may go: no file it names is left, because a legacy path names none. */
    @Test
    fun `releasing a legacy staged pdf answers true and deletes nothing`() = runTest {
        assertTrue(access(testScheduler).releaseStagedPdf(SESSION_ID, "staged.pdf"))

        verify(documentStore, never()).deleteArtifact(any())
        verify(artifactStore, never()).delete(any())
    }

    @Test
    fun `releasing a legacy session thumbnail answers true and deletes nothing`() = runTest {
        assertTrue(access(testScheduler).releaseThumbnail("thumb.jpg"))

        verify(documentStore, never()).deleteArtifact(any())
        verify(artifactStore, never()).delete(any())
    }

    private companion object {
        const val SESSION_ID = "session-1"
    }
}
