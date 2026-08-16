package com.rafaelpaula.beamdocs.navigation

import com.rafaelpaula.beamdocs.documents.ui.contract.ChromeOwnerId
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentSelectionChrome
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Test

class DocumentSelectionChromeHostTest {

    @Test
    fun `cleanup from a stale owner preserves chrome published by the active owner`() {
        val oldOwner = ChromeOwnerId("documents")
        val activeOwner = ChromeOwnerId("favorites")
        val host = DocumentSelectionChromeHost()
        val activeChrome = chrome(selectedCount = 2)

        host.publish(oldOwner, chrome(selectedCount = 1))
        host.publish(activeOwner, activeChrome)
        host.publish(oldOwner, null)

        assertEquals(activeOwner, host.state.ownerId)
        assertSame(activeChrome, host.chrome)
    }

    @Test
    fun `unchanged owner count and actions do not publish a new shell state`() {
        val owner = ChromeOwnerId("documents")
        val chrome = chrome(selectedCount = 2)
        val host = DocumentSelectionChromeHost()

        host.publish(owner, chrome)
        val publishedState = host.state
        host.publish(owner, chrome)

        assertSame(publishedState, host.state)
    }

    @Test
    fun `process recreation starts without selection chrome and rotation can republish retained selection`() {
        val owner = ChromeOwnerId("documents")
        val retainedSelectionChrome = chrome(selectedCount = 3)
        val recreatedHost = DocumentSelectionChromeHost()

        assertNull(recreatedHost.chrome)

        recreatedHost.publish(owner, retainedSelectionChrome)

        assertEquals(3, recreatedHost.chrome?.selectedCount)
    }

    private fun chrome(selectedCount: Int): DocumentSelectionChrome = DocumentSelectionChrome(
        selectedCount = selectedCount,
        onClear = {},
        onMove = {},
        onShare = {},
        onDelete = {}
    )
}
