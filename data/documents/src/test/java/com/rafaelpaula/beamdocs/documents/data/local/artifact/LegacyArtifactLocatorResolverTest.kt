package com.rafaelpaula.beamdocs.documents.data.local.artifact

import com.rafaelpaula.beamdocs.core.artifact.ArtifactId
import com.rafaelpaula.beamdocs.core.artifact.ArtifactKind
import com.rafaelpaula.beamdocs.core.artifact.ArtifactOwner
import com.rafaelpaula.beamdocs.core.artifact.ArtifactOwnerType
import com.rafaelpaula.beamdocs.core.artifact.ArtifactRecord
import com.rafaelpaula.beamdocs.core.artifact.ArtifactRegistry
import com.rafaelpaula.beamdocs.core.artifact.ArtifactState
import com.rafaelpaula.beamdocs.core.artifact.DocumentPdfRef
import com.rafaelpaula.beamdocs.core.artifact.DocumentThumbnailRef
import com.rafaelpaula.beamdocs.core.artifact.StagedPdfRef
import com.rafaelpaula.beamdocs.core.common.CoroutineDispatchers
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.mockito.kotlin.mock
import org.mockito.kotlin.whenever

class LegacyArtifactLocatorResolverTest {

    private val id = ArtifactId("3f1a6b2c-9d4e-4a7b-8c1d-0e2f3a4b5c6d")
    private val pdfRef = DocumentPdfRef(id)
    private val registry: ArtifactRegistry = mock()
    private val locatorDao: LegacyArtifactLocatorDao = mock()
    private val escrowDao: ArtifactEscrowDao = mock()

    private fun resolver(scheduler: kotlinx.coroutines.test.TestCoroutineScheduler) =
        LegacyArtifactLocatorResolver(
            registry = registry,
            locatorDao = locatorDao,
            dispatchers = StandardTestDispatcher(scheduler).let {
                CoroutineDispatchers(main = it, io = it, default = it)
            },
            escrowDao = escrowDao
        )

    @Test
    fun `a legacy path is read as legacy`() = runTest {
        assertEquals(
            ArtifactLocator.Legacy("/data/SecureDocuments/invoice.bdpdf"),
            resolver(testScheduler).classify(
                "/data/SecureDocuments/invoice.bdpdf",
                ArtifactKind.DOCUMENT_PDF
            )
        )
    }

    @Test
    fun `an encoded ref is read as a ref`() = runTest {
        assertEquals(
            ArtifactLocator.Ref(pdfRef),
            resolver(testScheduler).classify("dpdf:${id.value}", ArtifactKind.DOCUMENT_PDF)
        )
    }

    /**
     * A value that decodes as a ref is never a file name, so a ref of the wrong kind must not fall
     * back to the legacy branch — that would resolve the wrong artifact instead of nothing.
     */
    @Test
    fun `a ref of another kind is absent rather than a legacy path`() = runTest {
        assertEquals(
            ArtifactLocator.Absent,
            resolver(testScheduler).classify("dthumb:${id.value}", ArtifactKind.DOCUMENT_PDF)
        )
    }

    @Test
    fun `nothing stored is absent`() = runTest {
        val resolver = resolver(testScheduler)

        assertEquals(ArtifactLocator.Absent, resolver.classify(null, ArtifactKind.DOCUMENT_PDF))
        assertEquals(ArtifactLocator.Absent, resolver.classify("   ", ArtifactKind.DOCUMENT_PDF))
    }

    @Test
    fun `a pending ref reads its escrow locator`() = runTest {
        whenever(registry.recordOf(pdfRef)).thenReturn(
            ArtifactRecord(
                ref = pdfRef,
                state = ArtifactState.MIGRATION_PENDING,
                legacyOwner = ArtifactOwner(ArtifactOwnerType.DOCUMENT_PDF, rowId = 42L),
                updatedAtMillis = 1L
            )
        )
        whenever(escrowDao.pendingLocator(id.value)).thenReturn("/data/SecureDocuments/invoice.bdpdf")

        assertEquals(
            "/data/SecureDocuments/invoice.bdpdf",
            resolver(testScheduler).legacyValueOf(pdfRef)
        )
    }

    @Test
    fun `a session keyed pending ref reads its escrow locator`() = runTest {
        val stagedRef = StagedPdfRef(id)
        whenever(registry.recordOf(stagedRef)).thenReturn(
            ArtifactRecord(
                ref = stagedRef,
                state = ArtifactState.MIGRATION_PENDING,
                legacyOwner = ArtifactOwner(ArtifactOwnerType.PENDING_SCAN_PDF, id = "session-1"),
                updatedAtMillis = 1L
            )
        )
        whenever(escrowDao.pendingLocator(id.value)).thenReturn("/data/Staging/import.pdf")

        assertEquals("/data/Staging/import.pdf", resolver(testScheduler).legacyValueOf(stagedRef))
    }

    @Test
    fun `a materialised ref has no legacy value left`() = runTest {
        whenever(registry.recordOf(pdfRef)).thenReturn(
            ArtifactRecord(ref = pdfRef, state = ArtifactState.AVAILABLE, updatedAtMillis = 1L)
        )

        assertNull(resolver(testScheduler).legacyValueOf(pdfRef))
    }

    @Test
    fun `an unknown ref has no legacy value`() = runTest {
        whenever(registry.recordOf(pdfRef)).thenReturn(null)

        assertNull(resolver(testScheduler).legacyValueOf(pdfRef))
    }

    /**
     * Once slice 4C rewrites a column to a ref, the back-reference no longer points at a legacy
     * locator. Returning the ref string as if it were a path would hand a caller a file name that
     * does not exist.
     */
    @Test
    fun `a column already rewritten to a ref is not returned as a legacy value`() = runTest {
        val thumbnailRef = DocumentThumbnailRef(id)
        whenever(registry.recordOf(thumbnailRef)).thenReturn(
            ArtifactRecord(
                ref = thumbnailRef,
                state = ArtifactState.MIGRATION_PENDING,
                legacyOwner = ArtifactOwner(ArtifactOwnerType.DOCUMENT_THUMBNAIL, rowId = 42L),
                updatedAtMillis = 1L
            )
        )
        whenever(escrowDao.pendingLocator(id.value)).thenReturn("dthumb:${id.value}")

        assertNull(resolver(testScheduler).legacyValueOf(thumbnailRef))
    }
}
