package com.rafaelpaula.beamdocs.documents.data.local.artifact

import com.rafaelpaula.beamdocs.core.artifact.ArtifactId
import com.rafaelpaula.beamdocs.core.artifact.ArtifactOwner
import com.rafaelpaula.beamdocs.core.artifact.ArtifactOwnerType
import com.rafaelpaula.beamdocs.core.artifact.ArtifactRecord
import com.rafaelpaula.beamdocs.core.artifact.ArtifactRef
import com.rafaelpaula.beamdocs.core.artifact.ArtifactRefCodec
import com.rafaelpaula.beamdocs.core.artifact.ArtifactRegistry
import com.rafaelpaula.beamdocs.core.artifact.ArtifactState
import com.rafaelpaula.beamdocs.core.artifact.DocumentPdfRef
import com.rafaelpaula.beamdocs.core.artifact.DocumentTextArtifactRef
import com.rafaelpaula.beamdocs.core.artifact.DocumentThumbnailRef
import com.rafaelpaula.beamdocs.core.artifact.StagedPdfRef
import com.rafaelpaula.beamdocs.core.file.SecureDocumentStore
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

/**
 * What a locator column resolves to since D3 group 1: only a ref with a storage key. A legacy path
 * and a `MIGRATION_PENDING` ref (no storage key; its escrow is no longer read) resolve to nothing.
 * The OCR text columns keep paths and inline text (D1 F1), and the storage migration keeps its own
 * view of paths until D3 group 3.
 */
class DocumentArtifactPathsTest {

    private val id = ArtifactId("3f1a6b2c-9d4e-4a7b-8c1d-0e2f3a4b5c6d")
    private val registry: ArtifactRegistry = mock()
    private val store: SecureDocumentStore = mock()
    private val paths = DocumentArtifactPaths(
        locators = LegacyArtifactLocatorResolver(),
        storagePaths = ArtifactStoragePathResolver(registry, store)
    )

    private suspend fun registered(ref: ArtifactRef, path: String) {
        val key = "key-${ref.kind.token}"
        whenever(registry.recordOf(ref)).thenReturn(
            ArtifactRecord(ref = ref, state = ArtifactState.REGISTERED, storageKey = key, updatedAtMillis = 1L)
        )
        whenever(store.artifactPath(key, ref.kind)).thenReturn(path)
    }

    private suspend fun pending(ref: ArtifactRef, ownerType: ArtifactOwnerType) {
        whenever(registry.recordOf(ref)).thenReturn(
            ArtifactRecord(
                ref = ref,
                state = ArtifactState.MIGRATION_PENDING,
                legacyOwner = ArtifactOwner(ownerType, rowId = 7L),
                updatedAtMillis = 1L
            )
        )
    }

    @Test
    fun `a legacy path in a pdf, staged or thumbnail column resolves to nothing`() = runTest {
        assertNull(paths.pdfPath("/files/Documents/imported.pdf"))
        assertNull(paths.stagedPdfPath("/files/Staging/import.pdf"))
        assertNull(paths.thumbnailPath("/files/Thumbnails/imported.jpg"))
        verify(store, never()).artifactPath(any(), any())
    }

    @Test
    fun `a registered ref resolves to its storage-key file in every column`() = runTest {
        registered(DocumentPdfRef(id), "/secure/pdf.bdpdf")
        registered(StagedPdfRef(id), "/secure/staged.bdpdf")
        registered(DocumentThumbnailRef(id), "/secure/thumb.bdthumb")

        assertEquals("/secure/pdf.bdpdf", paths.pdfPath(ArtifactRefCodec.encode(DocumentPdfRef(id))))
        assertEquals("/secure/staged.bdpdf", paths.stagedPdfPath(ArtifactRefCodec.encode(StagedPdfRef(id))))
        assertEquals(
            "/secure/thumb.bdthumb",
            paths.thumbnailPath(ArtifactRefCodec.encode(DocumentThumbnailRef(id)))
        )
    }

    @Test
    fun `a migration-pending ref has no storage key and resolves to nothing`() = runTest {
        pending(DocumentPdfRef(id), ArtifactOwnerType.DOCUMENT_PDF)

        assertNull(paths.pdfPath(ArtifactRefCodec.encode(DocumentPdfRef(id))))
        verify(store, never()).artifactPath(any(), any())
    }

    @Test
    fun `an OCR path and inline OCR text pass through untouched`() = runTest {
        val path = "/files/SecureTextArtifacts/document_7_ocr_layout.bdtxt"

        assertEquals(path, paths.ocrTextValue(path))
        assertEquals("""{"pages":[]}""", paths.ocrTextValue("""{"pages":[]}"""))
        assertNull(paths.ocrTextValue(null))
    }

    @Test
    fun `ref-shaped inline OCR text without a registry owner remains inline`() = runTest {
        val inline = ArtifactRefCodec.encode(DocumentTextArtifactRef(id))
        whenever(registry.recordOf(any())).thenReturn(null)

        assertEquals(inline, paths.ocrTextValue(inline))
    }

    @Test
    fun `a registered OCR ref resolves to its storage-key file`() = runTest {
        registered(DocumentTextArtifactRef(id), "/secure/layout.bdtxt")

        assertEquals(
            "/secure/layout.bdtxt",
            paths.ocrTextValue(ArtifactRefCodec.encode(DocumentTextArtifactRef(id)))
        )
    }

    @Test
    fun `a migration-pending OCR ref resolves to nothing instead of reading its escrow`() = runTest {
        pending(DocumentTextArtifactRef(id), ArtifactOwnerType.DOCUMENT_OCR_LAYOUT)

        assertNull(paths.ocrTextValue(ArtifactRefCodec.encode(DocumentTextArtifactRef(id))))
    }

    @Test
    fun `the storage migration still sees legacy paths and resolves refs like everyone else`() = runTest {
        registered(DocumentPdfRef(id), "/secure/pdf.bdpdf")

        assertEquals("/files/Documents/plain.pdf", paths.storageMigrationPdfPath("/files/Documents/plain.pdf"))
        assertEquals(
            "/files/Thumbnails/plain.jpg",
            paths.storageMigrationThumbnailPath("/files/Thumbnails/plain.jpg")
        )
        assertEquals(
            "/secure/pdf.bdpdf",
            paths.storageMigrationPdfPath(ArtifactRefCodec.encode(DocumentPdfRef(id)))
        )
        assertNull(paths.storageMigrationPdfPath(null))
    }

    @Test
    fun `the storage migration resolves no pending ref either`() = runTest {
        pending(DocumentThumbnailRef(id), ArtifactOwnerType.DOCUMENT_THUMBNAIL)

        assertNull(
            paths.storageMigrationThumbnailPath(ArtifactRefCodec.encode(DocumentThumbnailRef(id)))
        )
    }

    @Test
    fun `registration is decided by the ref shape alone`() {
        assertTrue(paths.isPdfRegistered(ArtifactRefCodec.encode(DocumentPdfRef(id))))
        assertFalse(paths.isPdfRegistered("/files/Documents/plain.pdf"))
        assertTrue(paths.isThumbnailRegistered(ArtifactRefCodec.encode(DocumentThumbnailRef(id))))
        assertFalse(paths.isThumbnailRegistered(null))
    }
}
