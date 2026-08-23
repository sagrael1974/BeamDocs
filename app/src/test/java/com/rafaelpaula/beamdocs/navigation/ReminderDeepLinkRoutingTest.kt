package com.rafaelpaula.beamdocs.navigation

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ReminderDeepLinkRoutingTest {

    @Test
    fun `documents state without an acquisition consumes the request`() {
        assertTrue(
            shouldConsumeReminderDeepLink(
                startupState = StartupState.Documents,
                documentAcquisitionInProgress = false
            )
        )
    }

    @Test
    fun `loading locked and welcome keep the request`() {
        listOf(StartupState.Loading, StartupState.Locked, StartupState.Welcome).forEach { state ->
            assertFalse(
                "expected $state to keep the request",
                shouldConsumeReminderDeepLink(
                    startupState = state,
                    documentAcquisitionInProgress = false
                )
            )
        }
    }

    @Test
    fun `an active scan keeps the request`() {
        assertFalse(
            shouldConsumeReminderDeepLink(
                startupState = StartupState.Documents,
                documentAcquisitionInProgress = true
            )
        )
    }

    @Test
    fun `only the reminder action resolves a document`() {
        assertEquals(
            9L,
            ReminderDeepLinkIntent.resolveDocumentId(
                action = ReminderDeepLinkIntent.ACTION_OPEN_REMINDER,
                rawDocumentId = 9L
            )
        )
        assertNull(
            ReminderDeepLinkIntent.resolveDocumentId(
                action = "android.intent.action.MAIN",
                rawDocumentId = 9L
            )
        )
        assertNull(ReminderDeepLinkIntent.resolveDocumentId(action = null, rawDocumentId = 9L))
    }

    @Test
    fun `a missing document id resolves to nothing`() {
        assertNull(
            ReminderDeepLinkIntent.resolveDocumentId(
                action = ReminderDeepLinkIntent.ACTION_OPEN_REMINDER,
                rawDocumentId = -1L
            )
        )
    }
}
