package com.rafaelpaula.beamdocs.signatures.data

import android.content.Context
import com.rafaelpaula.beamdocs.core.common.CoroutineDispatchers
import com.rafaelpaula.beamdocs.core.file.DocumentEnvelopeCipher
import com.rafaelpaula.beamdocs.core.privacy.PrivacyLogger
import java.io.File
import kotlin.coroutines.CoroutineContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.mockito.kotlin.any
import org.mockito.kotlin.mock
import org.mockito.kotlin.whenever

/**
 * Revision save wipe AC8 (I4): [SignatureRepository.loadSignatureBytes] hands a decrypted array to
 * its caller intact, and zeroes one that `withContext` drops at its exit because the caller was
 * cancelled after the decryption finished. Mirrors the `DocumentRevisionReader` boundary tests.
 */
class SignatureLoadHandOffTest {

    @get:Rule val folder = TemporaryFolder()

    private val cipher = mock<DocumentEnvelopeCipher>()
    private val delivered = mutableListOf<ByteArray>()

    private fun repository(dispatchers: CoroutineDispatchers) = SignatureRepository(
        context = mock<Context>(),
        drawnSignatureRenderer = mock<DrawnSignatureRenderer>(),
        cipher = cipher,
        privacyLogger = PrivacyLogger(),
        files = SignatureFileWriter(),
        dispatchers = dispatchers
    )

    private fun encryptedSignature(): String {
        whenever(cipher.decryptBytes(any<File>())).thenAnswer { FIXTURE.copyOf().also { delivered += it } }
        return folder.newFile("default_signature.enc").absolutePath
    }

    @Test fun `a returned load hands over the decrypted array intact`() {
        val ref = encryptedSignature()
        val io = ManualDispatcher()
        val caller = ManualDispatcher()
        var returned: ByteArray? = null
        CoroutineScope(caller).launch { returned = repository(CoroutineDispatchers(io, io, io)).loadSignatureBytes(ref) }

        caller.runQueued()
        io.runQueued()
        caller.runQueued()

        assertSame(delivered.single(), returned)
        assertArrayEquals(FIXTURE, returned)
    }

    /**
     * The caller runs on [ManualDispatcher] `caller`, the load's IO block on `io`. Running `io`
     * finishes the decryption and enqueues the one continuation that resumes the load after
     * `withContext`; the caller is cancelled before it runs, so the finished result is dropped.
     */
    @Test fun `a load dropped at the dispatcher boundary wipes the decrypted array`() {
        val ref = encryptedSignature()
        val io = ManualDispatcher()
        val caller = ManualDispatcher()
        var returned: ByteArray? = null
        var caught: Throwable? = null
        var wipedWhenCaught = false
        val job = CoroutineScope(caller).launch {
            try {
                returned = repository(CoroutineDispatchers(io, io, io)).loadSignatureBytes(ref)
            } catch (failure: Throwable) {
                caught = failure
                wipedWhenCaught = delivered.single().all { it == 0.toByte() }
                throw failure
            }
        }

        caller.runQueued()
        assertEquals("the IO block was dispatched", 1, io.dispatches)
        val callerDispatchesBefore = caller.dispatches
        io.runQueued()
        assertEquals("the load's resumption is enqueued", callerDispatchesBefore + 1, caller.dispatches)
        assertArrayEquals("finished, not yet delivered", FIXTURE, delivered.single())
        job.cancel()
        caller.runQueued()

        assertTrue(job.isCompleted)
        assertNull("no array reached the caller", returned)
        assertTrue("$caught", caught is CancellationException)
        assertTrue("the undelivered array is zeroed", wipedWhenCaught)
    }

    @Test fun `a missing signature file decrypts nothing`() = runBlocking {
        val missing = File(folder.root, "absent.enc").absolutePath
        val io = Dispatchers.Unconfined

        assertNull(repository(CoroutineDispatchers(io, io, io)).loadSignatureBytes(missing))
        assertTrue(delivered.isEmpty())
    }

    /** Queues every dispatched block until the test runs it, and counts the dispatches. */
    private class ManualDispatcher : CoroutineDispatcher() {
        private val queue = ArrayDeque<Runnable>()
        var dispatches = 0
            private set

        override fun isDispatchNeeded(context: CoroutineContext): Boolean = true

        override fun dispatch(context: CoroutineContext, block: Runnable) {
            dispatches++
            queue.addLast(block)
        }

        fun runQueued() {
            while (queue.isNotEmpty()) queue.removeFirst().run()
        }
    }

    private companion object {
        val FIXTURE = byteArrayOf(31, 32, 33, 34)
    }
}
