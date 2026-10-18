package com.rafaelpaula.beamdocs.documents.data.artifact

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ArtifactReaderGateTest {

    private val gate = ArtifactReaderGate()

    @Test
    fun `the gate is busy exactly while a reader is inside, nested readers included`() = runTest {
        assertTrue(gate.isIdle)
        val value = gate.reading {
            gate.reading { assertFalse(gate.isIdle) }
            assertFalse("the outer reader is still inside", gate.isIdle)
            42
        }
        assertEquals(42, value)
        assertTrue(gate.isIdle)
    }

    @Test
    fun `a failing or cancelled reader still leaves`() = runTest {
        runCatching { gate.reading { throw IllegalStateException("read failed") } }
        assertTrue(gate.isIdle)

        val entered = CompletableDeferred<Unit>()
        val reader = launch { gate.reading { entered.complete(Unit); CompletableDeferred<Unit>().await() } }
        entered.await()
        assertFalse(gate.isIdle)
        reader.cancel(CancellationException("screen closed"))
        reader.join()
        assertTrue(gate.isIdle)
    }
}
