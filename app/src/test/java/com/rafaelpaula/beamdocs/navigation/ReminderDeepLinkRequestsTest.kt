package com.rafaelpaula.beamdocs.navigation

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ReminderDeepLinkRequestsTest {

    @Test
    fun `submit exposes the requested document`() {
        val requests = ReminderDeepLinkRequests()

        requests.submit(documentId = 42L)

        assertEquals(42L, requests.pending.value?.documentId)
    }

    @Test
    fun `consumeIfMatches clears the request it identifies`() {
        val requests = ReminderDeepLinkRequests()
        requests.submit(documentId = 42L)
        val token = requireNotNull(requests.pending.value).token

        requests.consumeIfMatches(token)

        assertNull(requests.pending.value)
    }

    @Test
    fun `a newer request survives consumption of the older one`() {
        val requests = ReminderDeepLinkRequests()
        requests.submit(documentId = 42L)
        val staleToken = requireNotNull(requests.pending.value).token
        requests.submit(documentId = 7L)

        requests.consumeIfMatches(staleToken)

        assertEquals(7L, requests.pending.value?.documentId)
    }

    @Test
    fun `the same document tapped twice yields a fresh request`() {
        val requests = ReminderDeepLinkRequests()
        requests.submit(documentId = 42L)
        val firstToken = requireNotNull(requests.pending.value).token
        requests.submit(documentId = 42L)

        requests.consumeIfMatches(firstToken)

        assertEquals(42L, requests.pending.value?.documentId)
    }
}
