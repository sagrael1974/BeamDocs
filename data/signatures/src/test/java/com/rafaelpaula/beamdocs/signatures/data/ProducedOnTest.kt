package com.rafaelpaula.beamdocs.signatures.data

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.yield
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Plaintext a revision render made must not outlive a caller that stopped waiting for it. */
class ProducedOnTest {

    private val dispatcher = StandardTestDispatcher()

    @Test
    fun `an output finished as the caller is cancelled is discarded`() = runTest(dispatcher) {
        val discarded = mutableListOf<String>()
        lateinit var caller: Job

        caller = launch {
            producedOn<String>(dispatcher, discard = { discarded.add(it) }) {
                caller.cancel()
                OUTPUT
            }
        }
        caller.join()

        assertTrue(caller.isCancelled)
        assertEquals(listOf(OUTPUT), discarded)
    }

    @Test
    fun `a discard that suspends and fails still runs and leaves the caller's cancellation`() = runTest(dispatcher) {
        val discarded = mutableListOf<String>()
        var thrown: Throwable? = null
        lateinit var caller: Job

        caller = launch {
            thrown = runCatching {
                producedOn<String>(
                    dispatcher,
                    discard = {
                        yield()
                        discarded.add(it)
                        error("discard")
                    }
                ) {
                    caller.cancel()
                    OUTPUT
                }
            }.exceptionOrNull()
        }
        caller.join()

        assertTrue(thrown is CancellationException)
        assertEquals(listOf(OUTPUT), discarded)
    }

    @Test
    fun `a delivered output is the caller's and nothing is discarded`() = runTest(dispatcher) {
        val discarded = mutableListOf<String>()

        val output = producedOn<String>(dispatcher, discard = { discarded.add(it) }) { OUTPUT }

        assertEquals(OUTPUT, output)
        assertTrue(discarded.isEmpty())
    }

    @Test
    fun `cancellation before anything was produced discards nothing and propagates`() = runTest(dispatcher) {
        val discarded = mutableListOf<String?>()

        val thrown = runCatching {
            producedOn<String?>(dispatcher, discard = { discarded.add(it) }) {
                throw CancellationException("closed")
            }
        }.exceptionOrNull()

        assertTrue(thrown is CancellationException)
        assertTrue(discarded.isEmpty())
    }

    private companion object {
        const val OUTPUT = "/plain/out.pdf"
    }
}
