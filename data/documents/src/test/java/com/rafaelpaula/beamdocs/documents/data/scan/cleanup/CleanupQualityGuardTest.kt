package com.rafaelpaula.beamdocs.documents.data.scan.cleanup

import org.junit.Assert.assertTrue
import org.junit.Test

class CleanupQualityGuardTest {

    @Test
    fun `guard rejects nearly white output`() {
        val guard = CleanupQualityGuard()
        val input = IntArray(100) { index -> if (index < 10) 40 else 180 }
        val output = IntArray(100) { 255 }

        val result = guard.evaluate(input, output, width = 10, height = 10)

        assertTrue(result is CleanupGuardResult.Rejected)
    }

    @Test
    fun `guard rejects large dark content loss`() {
        val guard = CleanupQualityGuard()
        val input = IntArray(100) { index -> if (index < 20) 45 else 190 }
        val output = IntArray(100) { index -> if (index < 3) 45 else 220 }

        val result = guard.evaluate(input, output, width = 10, height = 10)

        assertTrue(result is CleanupGuardResult.Rejected)
    }

    @Test
    fun `guard rejects suspicious midtone loss`() {
        val guard = CleanupQualityGuard()
        val input = IntArray(100) { index -> if (index < 30) 150 else 230 }
        val output = IntArray(100) { 245 }

        val result = guard.evaluate(input, output, width = 10, height = 10)

        assertTrue(result is CleanupGuardResult.Rejected)
    }

    @Test
    fun `guard rejects wrong dimensions`() {
        val guard = CleanupQualityGuard()
        val input = IntArray(100) { 180 }
        val output = IntArray(99) { 180 }

        val result = guard.evaluate(input, output, width = 10, height = 10)

        assertTrue(result is CleanupGuardResult.Rejected)
    }

    @Test
    fun `guard accepts conservative cleanup output`() {
        val guard = CleanupQualityGuard()
        val input = IntArray(100) { index ->
            when {
                index < 10 -> 45
                index < 35 -> 150
                else -> 190
            }
        }
        val output = IntArray(100) { index ->
            when {
                index < 9 -> 45
                index < 20 -> 170
                else -> 238
            }
        }

        val result = guard.evaluate(input, output, width = 10, height = 10)

        assertTrue(result is CleanupGuardResult.Accepted)
    }
}
