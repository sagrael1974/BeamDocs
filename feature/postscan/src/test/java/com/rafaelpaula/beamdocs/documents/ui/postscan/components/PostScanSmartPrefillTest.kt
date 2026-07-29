package com.rafaelpaula.beamdocs.documents.ui.postscan.components

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PostScanSmartPrefillTest {

    @Test
    fun `new visible suggestion moves empty post scan smart state to suggested`() {
        val state = postScanSmartStateForSuggestionAvailability(
            current = PostScanSmartSuggestionState.None,
            hasVisibleSuggestion = true
        )

        assertEquals(PostScanSmartSuggestionState.Suggested, state)
        assertTrue(postScanAllowsSmartStrip(state))
        assertTrue(postScanAllowsProposedFolder(state))
    }

    @Test
    fun `dismissed post scan smart state hides strip and proposed folder`() {
        val state = postScanSmartStateForSuggestionAvailability(
            current = PostScanSmartSuggestionState.Dismissed,
            hasVisibleSuggestion = true
        )

        assertEquals(PostScanSmartSuggestionState.Dismissed, state)
        assertFalse(postScanAllowsSmartStrip(state))
        assertFalse(postScanAllowsProposedFolder(state))
        assertEquals(
            null,
            postScanSaveProposedFolderName(
                state = state,
                selectedFolderId = null,
                proposedFolderName = "Invoices"
            )
        )
    }

    @Test
    fun `auto prefill undo role wins over review suggestion`() {
        val role = postScanSmartStripRole(
            state = PostScanSmartSuggestionState.AutoApplied,
            hasAutoPrefillUndo = true,
            hasReviewSuggestion = true
        )

        assertEquals(PostScanSmartStripRole.AutoPrefillUndo, role)
    }

    @Test
    fun `dismissed smart state hides review suggestion role`() {
        val role = postScanSmartStripRole(
            state = PostScanSmartSuggestionState.Dismissed,
            hasAutoPrefillUndo = false,
            hasReviewSuggestion = true
        )

        assertEquals(PostScanSmartStripRole.Hidden, role)
    }

    @Test
    fun `visible suggestion uses review role when undo is unavailable`() {
        val role = postScanSmartStripRole(
            state = PostScanSmartSuggestionState.Suggested,
            hasAutoPrefillUndo = false,
            hasReviewSuggestion = true
        )

        assertEquals(PostScanSmartStripRole.ReviewSuggestion, role)
    }

    @Test
    fun `smart strip stays hidden without undo or review suggestion`() {
        val role = postScanSmartStripRole(
            state = PostScanSmartSuggestionState.Suggested,
            hasAutoPrefillUndo = false,
            hasReviewSuggestion = false
        )

        assertEquals(PostScanSmartStripRole.Hidden, role)
    }

    @Test
    fun `explicit no folder keeps smart strip available but blocks proposed folder save`() {
        val state = postScanSmartStateForSuggestionAvailability(
            current = PostScanSmartSuggestionState.ExplicitNoFolder,
            hasVisibleSuggestion = true
        )

        assertEquals(PostScanSmartSuggestionState.ExplicitNoFolder, state)
        assertTrue(postScanAllowsSmartStrip(state))
        assertFalse(postScanAllowsProposedFolder(state))
        assertEquals(
            null,
            postScanSaveProposedFolderName(
                state = state,
                selectedFolderId = null,
                proposedFolderName = "Invoices"
            )
        )
    }

    @Test
    fun `suggested state saves proposed folder only when no real folder is selected`() {
        assertEquals(
            "Invoices",
            postScanSaveProposedFolderName(
                state = PostScanSmartSuggestionState.Suggested,
                selectedFolderId = null,
                proposedFolderName = "Invoices"
            )
        )
        assertEquals(
            null,
            postScanSaveProposedFolderName(
                state = PostScanSmartSuggestionState.Suggested,
                selectedFolderId = 8L,
                proposedFolderName = "Invoices"
            )
        )
    }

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
