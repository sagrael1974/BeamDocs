package com.rafaelpaula.beamdocs.core.security

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

/** The gate's state and tap rules (`applock-no-device-lock`, AC1). */
class AppLockGatePolicyTest {
    private class StartFailure : RuntimeException()

    private val isStartFailure: (RuntimeException) -> Boolean = { it is StartFailure }
    private val launched = mutableListOf<String>()

    @Test
    fun `without a device credential the gate asks for a device lock`() {
        assertEquals(AppLockGateMode.DeviceLockRequired, AppLockGatePolicy.mode(deviceCredentialAvailable = false))
    }

    @Test
    fun `with a device credential the gate offers unlock`() {
        assertEquals(AppLockGateMode.Unlock, AppLockGatePolicy.mode(deviceCredentialAvailable = true))
    }

    @Test
    fun `an unlock tap without a prompt launches nothing and asks for a device lock`() {
        assertEquals(AppLockUnlockTap.DeviceLockRequired, unlockTap(prompt = null) { launched += it })
        assertEquals(emptyList<String>(), launched)
    }

    @Test
    fun `an unlock tap with a prompt launches it once`() {
        assertEquals(AppLockUnlockTap.PromptLaunched, unlockTap(prompt = "prompt") { launched += it })
        assertEquals(listOf("prompt"), launched)
    }

    @Test
    fun `a prompt that cannot start is reported as not started`() {
        assertEquals(AppLockUnlockTap.PromptNotStarted, unlockTap(prompt = "prompt") { throw StartFailure() })
    }

    @Test
    fun `any other failure of the prompt propagates`() {
        val defect = IllegalStateException()
        val thrown = assertThrows(IllegalStateException::class.java) { unlockTap(prompt = "prompt") { throw defect } }
        assertSame(defect, thrown)
    }

    @Test
    fun `the first lock setup screen that starts wins`() {
        assertTrue(startLockSetup(failing = emptySet()))
        assertEquals(listOf("first"), launched)
    }

    @Test
    fun `lock setup screens that cannot start are skipped in order`() {
        assertTrue(startLockSetup(failing = setOf("first", "second")))
        assertEquals(listOf("first", "second", "third"), launched)
    }

    @Test
    fun `when no lock setup screen starts each was tried once and none is reported`() {
        assertFalse(startLockSetup(failing = setOf("first", "second", "third")))
        assertEquals(listOf("first", "second", "third"), launched)
    }

    @Test
    fun `any other failure of a lock setup start propagates and stops the search`() {
        val defect = IllegalStateException()
        val thrown = assertThrows(IllegalStateException::class.java) {
            AppLockGatePolicy.startLockSetup(listOf("first", "second"), isStartFailure) {
                launched += it
                throw defect
            }
        }
        assertSame(defect, thrown)
        assertEquals(listOf("first"), launched)
    }

    private fun unlockTap(prompt: String?, launch: (String) -> Unit) =
        AppLockGatePolicy.unlockTap(prompt, isStartFailure, launch)

    /** Records every attempt; the [failing] ones throw what a failed start throws. */
    private fun startLockSetup(failing: Set<String>) =
        AppLockGatePolicy.startLockSetup(listOf("first", "second", "third"), isStartFailure) {
            launched += it
            if (it in failing) throw StartFailure()
        }
}
