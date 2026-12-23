package com.rafaelpaula.beamdocs.navigation

import android.content.Intent
import com.rafaelpaula.beamdocs.applock.DeviceCredential

/** A device whose screen lock a test sets and removes; [reads] counts how often it was asked. */
internal class FakeDeviceCredential(
    var available: Boolean,
    var confirm: Intent? = if (available) Intent(CONFIRM_ACTION) else null,
    var setup: List<Intent> = SETUP_ACTIONS.map(::Intent)
) : DeviceCredential {
    var reads = 0
        private set

    override fun isAvailable(): Boolean {
        reads++
        return available
    }

    override fun confirmIntent(): Intent? = confirm

    override fun lockSetupIntents(): List<Intent> = setup

    companion object {
        /** Actions no app answers, so a leak past the recorders would fail loudly. */
        const val CONFIRM_ACTION = "beamdocs.test.CONFIRM_DEVICE_CREDENTIAL"
        val SETUP_ACTIONS = listOf("beamdocs.test.SETUP_1", "beamdocs.test.SETUP_2", "beamdocs.test.SETUP_3")
    }
}
