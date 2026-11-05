package com.rafaelpaula.beamdocs.documents.data.local.artifact

import com.rafaelpaula.beamdocs.core.artifact.*
import com.rafaelpaula.beamdocs.documents.data.local.DocumentEntity
import com.rafaelpaula.beamdocs.documents.data.local.DocumentOcrArtifactDao
import com.rafaelpaula.beamdocs.documents.data.local.DocumentsDao
import kotlinx.coroutines.test.runTest
import org.junit.Assert.*
import org.junit.Test
import org.mockito.kotlin.*

class RevisionDeletionSnapshotTest {
    private val documents = mock<DocumentsDao>()
    private val ocr = mock<DocumentOcrArtifactDao>()
    private val registry = mock<ArtifactRegistryDao>()
    private val subject = RoomDocumentDeletionSnapshotReader(
        documents, ocr, LegacyArtifactLocatorResolver(), registry
    )
    private val refs = listOf(
        ArtifactKind.DOCUMENT_PDF, ArtifactKind.DOCUMENT_THUMBNAIL, ArtifactKind.DOCUMENT_PDF,
        ArtifactKind.DOCUMENT_TEXT_ARTIFACT, ArtifactKind.DOCUMENT_THUMBNAIL, ArtifactKind.DOCUMENT_THUMBNAIL
    ).mapIndexed { index, kind -> kind.refOf(ArtifactId("00000000-0000-4000-8000-%012d".format(index))) }

    @Test fun `deletion snapshots every owned revision asset through the existing journal path`() = runTest {
        whenever(documents.getById(7)).thenReturn(document())
        refs.forEach { ref -> whenever(registry.getById(ref.id.value)).thenReturn(
            ArtifactRegistryEntity(ref.id.value, ref.kind.token, "AVAILABLE", "key-${ref.id.value}", updatedAt = 0)
        ) }
        val snapshot = requireNotNull(subject.snapshot(7))
        assertEquals(refs.toSet(), snapshot.typedArtifacts.map { it.ref }.toSet())
        assertEquals(6, snapshot.typedArtifacts.size)
        assertTrue(snapshot.ocrTextValues.isEmpty())
    }

    @Test fun `duplicate snapshot image refs retire once and malformed revision refs never become paths`() = runTest {
        whenever(documents.getById(7)).thenReturn(document().copy(
            currentPdfRef = "/not-a-revision-ref.pdf", signatureSnapshotRef = encoded(1), sourceThumbnailRef = encoded(1)
        ))
        refs.forEach { ref -> whenever(registry.getById(ref.id.value)).thenReturn(
            ArtifactRegistryEntity(ref.id.value, ref.kind.token, "AVAILABLE", "key-${ref.id.value}", updatedAt = 0)
        ) }
        val snapshot = requireNotNull(subject.snapshot(7))
        assertEquals(setOf(refs[0], refs[1], refs[3]), snapshot.typedArtifacts.map { it.ref }.toSet())
        assertEquals(3, snapshot.typedArtifacts.size)
    }

    /** D3 group 2: a path names nothing, so the deletion has nothing to journal or remove for it. */
    @Test fun `a legacy path in the pdf or thumbnail column owns nothing a deletion removes`() = runTest {
        whenever(documents.getById(7)).thenReturn(
            DocumentEntity(
                id = 7, fileName = "Document.pdf", fileUri = "/files/Documents/old.pdf",
                thumbnailUri = "/files/Thumbnails/old.jpg", createdAt = 1, pageCount = 1
            )
        )

        val snapshot = requireNotNull(subject.snapshot(7))

        assertTrue(snapshot.typedArtifacts.isEmpty())
        assertTrue(snapshot.isEmpty)
        verify(registry, never()).getByOwner(any(), any())
        verify(registry, never()).getById(any())
    }

    private fun document() = DocumentEntity(
        id = 7, fileName = "Document.pdf", fileUri = encoded(0), thumbnailUri = encoded(1),
        createdAt = 1, pageCount = 1, revisionNumber = 2, currentPdfRef = encoded(2),
        editingPayloadRef = encoded(3), signatureSnapshotRef = encoded(4), sourceThumbnailRef = encoded(5)
    )
    private fun encoded(index: Int) = ArtifactRefCodec.encode(refs[index])
}
