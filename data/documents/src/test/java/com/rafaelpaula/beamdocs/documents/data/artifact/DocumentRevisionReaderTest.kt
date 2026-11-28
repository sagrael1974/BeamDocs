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
import com.rafaelpaula.beamdocs.documents.domain.repository.CommittedPageLayout
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentPdfAccess
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentRevisionSnapshot
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.verify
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

    /**
     * Page tools R3c AC8: the layout-only read never decrypts the signature snapshot, even when it
     * is registered and readable, so a signature read would be visible to both recorders.
     */
    @Test fun `the layout read requests no signature snapshot and wipes what it borrowed`() = runTest(dispatcher) {
        whenever(access.revisionSnapshot(ID)).thenReturn(snapshot(revision = 3, elements = PAYLOAD, signature = SIGNATURE))
        registered(PAYLOAD.id, "payload-key")
        registered(SIGNATURE.id, "signature-key")
        stored["payload-key"] = byteArrayOf(4, 5, 6)
        stored["signature-key"] = byteArrayOf(7, 7, 7)
        var seen: Triple<Long, DocumentPdfRef, List<Byte>?>? = null

        val result = recordingReader.withLayoutPayload(ID) { revision, source, payload ->
            seen = Triple(revision, source, payload?.toList())
            CommittedPageLayout.Unknown
        }

        assertSame(CommittedPageLayout.Unknown, result)
        assertEquals(Triple(3L, SOURCE, listOf<Byte>(4, 5, 6)), seen)
        assertEquals(listOf(EncryptedPayloadKind.EDITING_ELEMENTS), requestedKinds)
        verify(registry, never()).recordOf(SIGNATURE)
        assertWiped()

        // Control: the full read of the same snapshot does request the signature through both seams.
        recordingReader.read(ID)
        assertEquals(EncryptedPayloadKind.SIGNATURE_SNAPSHOT, requestedKinds.last())
        verify(registry).recordOf(SIGNATURE)

        whenever(registry.recordOf(SIGNATURE)).thenReturn(null)
        assertTrue("the full read still needs its signature", reader.read(ID) is CommittedRevisionRead.Unreadable)
    }

    /** The decoder is not in this module: `CommittedLayoutReaderTest` wipes decoded and undecodable bytes. */
    @Test fun `the borrowed payload is wiped whatever the block returns`() = runTest(dispatcher) {
        whenever(access.revisionSnapshot(ID)).thenReturn(snapshot(revision = 3, elements = PAYLOAD, signature = null))
        registered(PAYLOAD.id, "payload-key")
        listOf(byteArrayOf(1, 2, 3), byteArrayOf(9)).forEach { bytes ->
            stored["payload-key"] = bytes
            recordingReader.withLayoutPayload(ID) { _, _, _ -> CommittedPageLayout.Source }
            recordingReader.withLayoutPayload(ID) { _, _, _ -> CommittedPageLayout.Unknown }
        }

        assertEquals(4, delivered.size)
        assertWiped()
    }

    @Test fun `a missing row or an unreadable payload is unknown without calling the block`() = runTest(dispatcher) {
        val block: (Long, DocumentPdfRef, ByteArray?) -> CommittedPageLayout = { _, _, _ -> error("not called") }
        whenever(access.revisionSnapshot(ID)).thenReturn(null)
        assertSame(CommittedPageLayout.Unknown, recordingReader.withLayoutPayload(ID, block))

        whenever(access.revisionSnapshot(ID)).thenReturn(snapshot(revision = 3, elements = PAYLOAD, signature = null))
        assertSame(CommittedPageLayout.Unknown, recordingReader.withLayoutPayload(ID, block))
    }

    @Test fun `a source-current revision hands the block no payload`() = runTest(dispatcher) {
        whenever(access.revisionSnapshot(ID)).thenReturn(snapshot(revision = 2, elements = null, signature = null))

        val result = recordingReader.withLayoutPayload(ID) { revision, _, payload ->
            assertEquals(2L, revision)
            assertNull(payload)
            CommittedPageLayout.Source
        }

        assertSame(CommittedPageLayout.Source, result)
        assertEquals(emptyList<EncryptedPayloadKind>(), requestedKinds)
    }

    /**
     * Separate IO and caller threads: the block returns while the caller's thread is held busy, so
     * the result waits for delivery; the caller is then cancelled and never receives it.
     */
    @Test fun `a caller cancelled after the read and the block finished gets cancellation and the payload is wiped`() {
        val ioExecutor = Executors.newSingleThreadExecutor()
        val callerExecutor = Executors.newSingleThreadExecutor()
        try {
            val io = ioExecutor.asCoroutineDispatcher()
            val subject = DocumentRevisionReader(access, registry, ::recordedRead, CoroutineDispatchers(io, io, io))
            runBlocking {
                whenever(access.revisionSnapshot(ID)).thenReturn(snapshot(revision = 3, elements = PAYLOAD, signature = null))
                registered(PAYLOAD.id, "payload-key")
            }
            stored["payload-key"] = byteArrayOf(7, 7)
            val callerReleased = CountDownLatch(1)
            val blockFinished = CountDownLatch(1)
            val thrown = AtomicReference<Throwable?>()
            val caller = CoroutineScope(callerExecutor.asCoroutineDispatcher()).launch {
                try {
                    subject.withLayoutPayload(ID) { _, _, _ ->
                        callerExecutor.execute { callerReleased.await() }
                        blockFinished.countDown()
                        CommittedPageLayout.Source
                    }
                } catch (failure: Throwable) {
                    thrown.set(failure)
                }
            }
            assertTrue(blockFinished.await(5, TimeUnit.SECONDS))
            val deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(2)
            while (delivered.any { bytes -> bytes.any { it != 0.toByte() } } && System.nanoTime() < deadline) {
                Thread.sleep(5)
            }

            caller.cancel()
            callerReleased.countDown()
            runBlocking { caller.join() }

            assertTrue("${thrown.get()}", thrown.get() is CancellationException)
            assertWiped()
        } finally {
            ioExecutor.shutdownNow()
            callerExecutor.shutdownNow()
        }
    }

    @Test fun `a throwing block propagates and the payload is wiped`() = runTest(dispatcher) {
        whenever(access.revisionSnapshot(ID)).thenReturn(snapshot(revision = 3, elements = PAYLOAD, signature = null))
        registered(PAYLOAD.id, "payload-key")
        stored["payload-key"] = byteArrayOf(8, 8)

        val failure = runCatching {
            recordingReader.withLayoutPayload(ID) { _, _, _ -> throw IllegalStateException("synthetic") }
        }.exceptionOrNull()

        assertTrue("$failure", failure is IllegalStateException)
        assertWiped()
    }

    private val requestedKinds = mutableListOf<EncryptedPayloadKind>()
    private val delivered = mutableListOf<ByteArray>()

    /** Hands out the stored bytes themselves, so a test can see whether the reader wiped them. */
    private fun recordedRead(key: String, kind: EncryptedPayloadKind): ByteArray? {
        requestedKinds += kind
        return stored[key]?.copyOf()?.also { delivered += it }
    }

    private val recordingReader = DocumentRevisionReader(
        access = access,
        registry = registry,
        readPayload = ::recordedRead,
        dispatchers = CoroutineDispatchers(dispatcher, dispatcher, dispatcher)
    )

    private fun assertWiped() {
        assertTrue(delivered.isNotEmpty())
        delivered.forEach { bytes -> assertTrue(bytes.all { it == 0.toByte() }) }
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
