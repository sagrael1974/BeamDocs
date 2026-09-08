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
import org.junit.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.eq
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.verify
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
    private val escrowDao: ArtifactEscrowDao = mock()
    private val artifactStore: DocumentArtifactStore = mock()
    private val documentStore: SecureDocumentStore = mock()

    private fun access(scheduler: TestCoroutineScheduler): RegistryPendingScanArtifactAccess {
        val dispatcher = StandardTestDispatcher(scheduler)
        val dispatchers = CoroutineDispatchers(main = dispatcher, io = dispatcher, default = dispatcher)
        val locators = LegacyArtifactLocatorResolver(registry, escrowDao)
        return RegistryPendingScanArtifactAccess(
            registry = registry,
            locators = locators,
            artifactPaths = DocumentArtifactPaths(
                locators = locators,
                readPaths = ArtifactReadPathResolver(
                    locators = locators,
                    materializedPaths = ArtifactStoragePathResolver(registry, documentStore),
                    materialization = mock()
                )
            ),
            artifactRefs = DocumentArtifactRefs(locators = locators, registry = registry),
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

    /** A session created before this slice still holds a path, and keeps the pre-slice behaviour. */
    @Test
    fun `a legacy staged path is still encrypted in place`() = runTest {
        whenever(documentStore.securePdf("staged.pdf")).thenReturn("secure.bdpdf")
        whenever(registry.mintPendingMigration(stagedOwner)).thenReturn(stagedRef)

        assertEquals(
            "secure.bdpdf",
            access(testScheduler).promoteToDocumentPdf(SESSION_ID, "staged.pdf")
        )
        verify(artifactStore, never()).promoteStaged(any(), any())
    }

    /**
     * `securePdf` deletes the plaintext it encrypted, so the pending row minted for that path
     * would otherwise survive as a migration the materialiser can never finish - and
     * `stagingPendingCount()`, which slice 4F waits on, would never reach zero.
     */
    @Test
    fun `promoting a legacy staged path retires the ref that named it`() = runTest {
        whenever(documentStore.securePdf("staged.pdf")).thenReturn("secure.bdpdf")
        whenever(registry.mintPendingMigration(stagedOwner)).thenReturn(stagedRef)

        access(testScheduler).promoteToDocumentPdf(SESSION_ID, "staged.pdf")

        verify(registry).updateState(stagedRef, ArtifactState.DELETED)
    }

    /** A promotion that produced nothing consumed nothing: the staged artifact stays. */
    @Test
    fun `a legacy staged path that cannot be secured keeps its ref`() = runTest {
        whenever(documentStore.securePdf("staged.pdf")).thenReturn(null)

        assertNull(access(testScheduler).promoteToDocumentPdf(SESSION_ID, "staged.pdf"))

        verify(registry, never()).updateState(any(), eq(ArtifactState.DELETED))
    }

    /**
     * The discard path of a session that never finalized. Deleting the plaintext is only half
     * of it: the pending row minted for that path has to go too, or it stays in
     * `stagingPendingCount()` forever pointing at a file nobody can produce again.
     */
    @Test
    fun `removing the staged pdf of a session retires its pending ref too`() = runTest {
        whenever(registry.mintPendingMigration(stagedOwner)).thenReturn(stagedRef)

        access(testScheduler).removeStagedPdf(SESSION_ID, "staged.pdf")

        verify(documentStore).deleteArtifact("staged.pdf")
        verify(registry).updateState(stagedRef, ArtifactState.DELETED)
    }

    @Test
    fun `removing a legacy value deletes the file it names`() = runTest {
        access(testScheduler).remove("staged.pdf", ArtifactKind.STAGED_PDF)

        verify(documentStore).deleteArtifact("staged.pdf")
        verify(artifactStore, never()).delete(any())
    }

    /**
     * A ref that has not materialised yet still points at a legacy file. Flipping the row to
     * `DELETED` without removing that file would orphan it for good.
     */
    @Test
    fun `removing a pending ref deletes the legacy file it still points at`() = runTest {
        whenever(registry.recordOf(stagedRef)).thenReturn(
            ArtifactRecord(
                ref = stagedRef,
                state = ArtifactState.MIGRATION_PENDING,
                legacyOwner = ArtifactOwner(ArtifactOwnerType.PENDING_SCAN_PDF, id = "session-1"),
                updatedAtMillis = 1L
            )
        )
        whenever(escrowDao.pendingLocator(stagedId.value)).thenReturn("staged.pdf")

        access(testScheduler).remove(stagedLocator, ArtifactKind.STAGED_PDF)

        verify(documentStore).deleteArtifact("staged.pdf")
        verify(artifactStore).delete(stagedRef)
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
     * The three shapes the preview source has to tell apart are the three branches promotion
     * itself takes, so they are pinned against the same fixtures.
     *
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

    /** `securePdf` encrypts a legacy path in place and deletes the original, so it is consumable. */
    @Test
    fun `a legacy staged path is a consumable preview source`() = runTest {
        assertEquals(
            StagedPreviewSource.Consumable("staged.pdf"),
            access(testScheduler).stagedPreviewSource("staged.pdf")
        )
    }

    /**
     * The trap: a ref that still carries a legacy value looks materialized but takes the legacy
     * promotion branch, because `materializedStagedRef` rejects it. Reporting it stable would let
     * a preview read exactly the file `securePdf` is about to delete.
     */
    @Test
    fun `a ref that still resolves to a legacy value is consumable, not stable`() = runTest {
        whenever(registry.recordOf(stagedRef)).thenReturn(
            ArtifactRecord(
                ref = stagedRef,
                state = ArtifactState.MIGRATION_PENDING,
                legacyOwner = stagedOwner,
                updatedAtMillis = 1L
            )
        )
        whenever(escrowDao.pendingLocator(stagedId.value)).thenReturn("staged.pdf")

        assertEquals(
            StagedPreviewSource.Consumable("staged.pdf"),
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

    private companion object {
        const val SESSION_ID = "session-1"
    }
}
