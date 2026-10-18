package com.rafaelpaula.beamdocs.documents.data.artifact

import com.rafaelpaula.beamdocs.core.artifact.ArtifactId
import com.rafaelpaula.beamdocs.core.artifact.ArtifactRecord
import com.rafaelpaula.beamdocs.core.artifact.ArtifactRegistry
import com.rafaelpaula.beamdocs.core.artifact.ArtifactState
import com.rafaelpaula.beamdocs.core.artifact.DocumentPdfRef
import com.rafaelpaula.beamdocs.core.artifact.DocumentTextArtifactRef
import com.rafaelpaula.beamdocs.core.artifact.DocumentThumbnailRef
import com.rafaelpaula.beamdocs.core.common.CoroutineDispatchers
import com.rafaelpaula.beamdocs.core.file.EncryptedPayloadKind
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentPdfAccess
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentRevisionSnapshot
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.mock
import org.mockito.kotlin.whenever

class DocumentRevisionReaderTest {
    private val access = mock<DocumentPdfAccess>()
    private val registry = mock<ArtifactRegistry>()
    private val stored = mutableMapOf<String, ByteArray>()
    private val dispatcher = UnconfinedTestDispatcher()
    private val reader = DocumentRevisionReader(
        access = access,
        registry = registry,
        readPayload = { key, _: EncryptedPayloadKind -> stored[key]?.copyOf() },
        dispatchers = CoroutineDispatchers(dispatcher, dispatcher, dispatcher)
    )

    @Test fun `a document whose source is current reopens with nothing to edit`() = runTest(dispatcher) {
        whenever(access.revisionSnapshot(ID)).thenReturn(snapshot(revision = 2, elements = null, signature = null))
        val read = (reader.read(ID) as CommittedRevisionRead.Read).revision
        assertEquals(2L, read.revision)
        assertNull(read.elements)
        assertNull(read.signaturePng)
    }

    @Test fun `an edited revision returns its own payload and snapshot`() = runTest(dispatcher) {
        whenever(access.revisionSnapshot(ID)).thenReturn(snapshot(revision = 3, elements = PAYLOAD, signature = SIGNATURE))
        registered(PAYLOAD.id, "payload-key")
        registered(SIGNATURE.id, "signature-key")
        stored["payload-key"] = byteArrayOf(1)
        stored["signature-key"] = byteArrayOf(2)

        val read = (reader.read(ID) as CommittedRevisionRead.Read).revision

        assertArrayEquals(byteArrayOf(1), read.elements)
        assertArrayEquals(byteArrayOf(2), read.signaturePng)
        assertEquals(SIGNATURE, read.signature)
    }

    @Test fun `a missing payload, snapshot or retired record is unreadable, never empty`() = runTest(dispatcher) {
        whenever(access.revisionSnapshot(ID)).thenReturn(snapshot(revision = 3, elements = PAYLOAD, signature = SIGNATURE))
        assertTrue(reader.read(ID) is CommittedRevisionRead.Unreadable)

        registered(PAYLOAD.id, "payload-key")
        stored["payload-key"] = byteArrayOf(1)
        assertTrue("the snapshot has no record", reader.read(ID) is CommittedRevisionRead.Unreadable)

        registered(SIGNATURE.id, "signature-key", ArtifactState.DELETED)
        stored["signature-key"] = byteArrayOf(2)
        assertTrue(reader.read(ID) is CommittedRevisionRead.Unreadable)

        whenever(access.revisionSnapshot(ID)).thenReturn(null)
        assertTrue(reader.read(ID) is CommittedRevisionRead.Unreadable)
    }

    private suspend fun registered(id: ArtifactId, key: String, state: ArtifactState = ArtifactState.REGISTERED) {
        val ref = if (id == PAYLOAD.id) PAYLOAD else SIGNATURE
        whenever(registry.recordOf(ref)).thenReturn(ArtifactRecord(ref, state, key, updatedAtMillis = 1))
    }

    private fun snapshot(revision: Long, elements: DocumentTextArtifactRef?, signature: DocumentThumbnailRef?) =
        DocumentRevisionSnapshot(
            ID, revision, SOURCE,
            current = elements?.let { DocumentPdfRef(id(9)) },
            elements = elements, signature = signature, sourceThumbnail = null, currentThumbnail = null
        )

    private companion object {
        const val ID = 7L
        fun id(value: Int) = ArtifactId("00000000-0000-4000-8000-%012d".format(value))
        val SOURCE = DocumentPdfRef(id(1))
        val PAYLOAD = DocumentTextArtifactRef(id(2))
        val SIGNATURE = DocumentThumbnailRef(id(3))
    }
}
