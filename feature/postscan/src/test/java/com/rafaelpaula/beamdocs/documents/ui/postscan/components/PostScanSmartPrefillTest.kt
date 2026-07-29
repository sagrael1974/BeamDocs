package com.rafaelpaula.beamdocs.documents.ui.postscan.components

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PostScanSmartPrefillTest {

    @Test
    fun `undo of name and folder restores both baselines`() {
        val patch = postScanUndoPatch(
            nameAutoFilled = true,
            folderAutoFilled = true,
            currentName = "Invoice 2026",
            currentFolderId = 8L,
            baselineName = "Scan 2026-07-28",
            baselineFolderId = null
        )

        assertEquals("Scan 2026-07-28", patch.name)
        assertEquals(null, patch.folderId)
        assertTrue(patch.clearProposedFolder)
    }

    @Test
    fun `name-only auto-prefill keeps selected folder but clears proposed folder`() {
        val patch = postScanUndoPatch(
            nameAutoFilled = true,
            folderAutoFilled = false,
            currentName = "Invoice 2026",
            currentFolderId = 42L,
            baselineName = "Scan 2026-07-28",
            baselineFolderId = null
        )

        assertEquals("Scan 2026-07-28", patch.name)
        assertEquals(42L, patch.folderId)
        assertTrue(patch.clearProposedFolder)
    }

    @Test
    fun `folder-only auto-prefill keeps a manually edited name`() {
        val patch = postScanUndoPatch(
            nameAutoFilled = false,
            folderAutoFilled = true,
            currentName = "My renamed doc",
            currentFolderId = 8L,
            baselineName = "Scan 2026-07-28",
            baselineFolderId = 3L
        )

        assertEquals("My renamed doc", patch.name)
        assertEquals(3L, patch.folderId)
        assertTrue(patch.clearProposedFolder)
    }

    @Test
    fun `nothing auto-filled leaves the whole form untouched`() {
        val patch = postScanUndoPatch(
            nameAutoFilled = false,
            folderAutoFilled = false,
            currentName = "My renamed doc",
            currentFolderId = 42L,
            baselineName = "Scan 2026-07-28",
            baselineFolderId = null
        )

        assertEquals("My renamed doc", patch.name)
        assertEquals(42L, patch.folderId)
        assertFalse(patch.clearProposedFolder)
    }
}
