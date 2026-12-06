package com.rafaelpaula.beamdocs.documents.ui.list

import com.rafaelpaula.beamdocs.core.navigation.DocumentListFilter
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RouteEntryResetGuardTest {

    private val home = RouteEntryResetGuard.SurfaceKey(DocumentsTopLevelMode.Home, null)
    private val folders = RouteEntryResetGuard.SurfaceKey(DocumentsTopLevelMode.Folders, null)
    private val allList = RouteEntryResetGuard.SurfaceKey(DocumentsTopLevelMode.Home, DocumentListFilter.ALL)

    @Test
    fun `first entry resets the surface`() {
        assertTrue(RouteEntryResetGuard().shouldResetOnEntry(home))
    }

    @Test
    fun `returning from a screen opened above the surface keeps its query and filters`() {
        val guard = RouteEntryResetGuard()
        guard.shouldResetOnEntry(home)

        // Detail covered Start and Back recomposed it; a rotation recomposes it the same way.
        assertFalse(guard.shouldResetOnEntry(home))
    }

    @Test
    fun `returning to a tab after another tab owned the state resets again`() {
        val guard = RouteEntryResetGuard()
        guard.shouldResetOnEntry(home)
        guard.shouldResetOnEntry(folders)

        assertTrue(guard.shouldResetOnEntry(home))
    }

    @Test
    fun `a nested list and its parent tab are different surfaces`() {
        val guard = RouteEntryResetGuard()
        guard.shouldResetOnEntry(folders)

        assertTrue(guard.shouldResetOnEntry(allList))
        assertFalse(guard.shouldResetOnEntry(allList))
        assertTrue(guard.shouldResetOnEntry(folders))
    }

    @Test
    fun `the pending state of a surface is observed through every change of owner`() = runTest {
        val guard = RouteEntryResetGuard()
        guard.shouldResetOnEntry(home)
        val seen = mutableListOf<Boolean>()
        val job = launch(UnconfinedTestDispatcher(testScheduler)) {
            guard.resetPendingOf(home).collect { seen += it }
        }

        guard.shouldResetOnEntry(allList)
        guard.shouldResetOnEntry(allList)
        guard.shouldResetOnEntry(home)
        job.cancel()

        // A claim of the same owner again changes nothing; reads in composition stay plain reads.
        assertEquals(listOf(false, true, false), seen)
        assertFalse(guard.isResetPending(home))
    }
}
