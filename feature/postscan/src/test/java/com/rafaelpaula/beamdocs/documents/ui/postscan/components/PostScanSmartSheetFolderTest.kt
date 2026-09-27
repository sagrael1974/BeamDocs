package com.rafaelpaula.beamdocs.documents.ui.postscan.components

import com.rafaelpaula.beamdocs.documents.domain.model.FolderItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PostScanSmartSheetFolderTest {

    private val invoices = FolderItem(id = 7L, name = "Faktury", createdAt = 0L)
    private val contracts = FolderItem(id = 9L, name = "Umowy", createdAt = 0L)

    @Test
    fun `sheet opens on the proposal when the document has no folder yet`() {
        val input = input(proposedFolderName = "Faktury")

        assertEquals(PostScanSmartFolderOption.Proposed, postScanSmartSheetInitialFolderOption(input))
    }

    @Test
    fun `sheet keeps an explicit no-folder choice and a folder without a proposal`() {
        assertEquals(
            PostScanSmartFolderOption.NoFolder,
            postScanSmartSheetInitialFolderOption(input(proposedFolderName = "Faktury", explicitNoFolder = true))
        )
        assertEquals(
            PostScanSmartFolderOption.NoFolder,
            postScanSmartSheetInitialFolderOption(input(proposedFolderName = null))
        )
        assertEquals(
            PostScanSmartFolderOption.Existing(contracts.id),
            postScanSmartSheetInitialFolderOption(input(proposedFolderName = "Faktury", selectedFolderId = contracts.id))
        )
    }

    @Test
    fun `confirming a proposal that names an existing folder saves that folder`() {
        val input = input(proposedFolderName = " faktury ")

        val result = postScanSmartSheetFolderResult(input, PostScanSmartFolderOption.Proposed)

        assertEquals(invoices.id, result.folderId)
        assertEquals(PostScanSheetDecision.Confirmed, result.decision)
        assertNull(result.folderToCreate)
        assertFalse(result.explicitNoFolder)
    }

    @Test
    fun `an already applied existing proposal reopens as the proposal`() {
        val input = input(proposedFolderName = "Faktury", selectedFolderId = invoices.id)

        assertEquals(PostScanSmartFolderOption.Proposed, postScanSmartSheetInitialFolderOption(input))
        assertEquals(invoices.id, input.proposedExistingFolderId)
    }

    @Test
    fun `confirming a proposal without a matching folder creates it`() {
        val input = input(proposedFolderName = "Rachunki")

        val result = postScanSmartSheetFolderResult(input, PostScanSmartFolderOption.Proposed)

        assertNull(result.folderId)
        assertEquals(PostScanSheetDecision.Confirmed, result.decision)
        assertEquals("Rachunki", result.folderToCreate)
    }

    @Test
    fun `a proposal decided for a folder follows its id after a rename`() {
        val renamed = invoices.copy(name = "Rachunki za prąd")
        val input = PostScanSmartSheetFolderInput(
            proposedFolderName = "Faktury",
            folders = listOf(renamed, contracts),
            selectedFolderId = null,
            explicitNoFolder = false,
            proposedFolderId = invoices.id
        )

        val result = postScanSmartSheetFolderResult(input, PostScanSmartFolderOption.Proposed)

        assertEquals(invoices.id, result.folderId)
        assertEquals(PostScanSheetDecision.Confirmed, result.decision)
        assertNull(result.folderToCreate)
    }

    @Test
    fun `confirming a proposed folder that is gone creates nothing and keeps the choice`() {
        val input = PostScanSmartSheetFolderInput(
            proposedFolderName = "Faktury",
            folders = listOf(contracts),
            selectedFolderId = null,
            explicitNoFolder = false,
            proposedFolderId = invoices.id
        )

        val result = postScanSmartSheetFolderResult(input, PostScanSmartFolderOption.Proposed)

        assertNull(result.folderId)
        assertEquals(PostScanSheetDecision.None, result.decision)
        assertNull(result.folderToCreate)
        assertFalse(result.explicitNoFolder)
    }

    @Test
    fun `choosing no folder instead of the proposal is an explicit correction`() {
        val input = input(proposedFolderName = "Faktury")

        val result = postScanSmartSheetFolderResult(input, PostScanSmartFolderOption.NoFolder)

        assertNull(result.folderId)
        assertEquals(PostScanSheetDecision.Corrected, result.decision)
        assertNull(result.folderToCreate)
        assertTrue(result.explicitNoFolder)
    }

    @Test
    fun `keeping an explicit no-folder choice decides nothing new`() {
        val input = input(proposedFolderName = "Faktury", explicitNoFolder = true)

        val result = postScanSmartSheetFolderResult(input, PostScanSmartFolderOption.NoFolder)

        assertEquals(PostScanSheetDecision.None, result.decision)
        assertTrue(result.explicitNoFolder)
    }

    @Test
    fun `choosing another existing folder corrects the proposal`() {
        val input = input(proposedFolderName = "Faktury")

        val result = postScanSmartSheetFolderResult(input, PostScanSmartFolderOption.Existing(contracts.id))

        assertEquals(contracts.id, result.folderId)
        assertEquals(PostScanSheetDecision.Corrected, result.decision)
        assertNull(result.folderToCreate)
        assertFalse(result.explicitNoFolder)
    }

    @Test
    fun `no-folder pick with a proposal is explicit and a later folder pick clears it`() {
        assertEquals(
            PostScanSmartSuggestionState.ExplicitNoFolder,
            postScanSmartStateAfterFolderPick(PostScanSmartSuggestionState.Suggested, null, hasFolderProposal = true)
        )
        assertEquals(
            PostScanSmartSuggestionState.None,
            postScanSmartStateAfterFolderPick(PostScanSmartSuggestionState.None, null, hasFolderProposal = false)
        )
        assertEquals(
            PostScanSmartSuggestionState.Suggested,
            postScanSmartStateAfterFolderPick(PostScanSmartSuggestionState.ExplicitNoFolder, 7L, hasFolderProposal = true)
        )
        assertEquals(
            PostScanSmartSuggestionState.Dismissed,
            postScanSmartStateAfterFolderPick(PostScanSmartSuggestionState.Dismissed, null, hasFolderProposal = true)
        )
    }

    @Test
    fun `sheet no-folder result sets the explicit state and a folder result clears it`() {
        val noFolder = postScanSmartSheetFolderResult(input(proposedFolderName = "Faktury"), PostScanSmartFolderOption.NoFolder)
        val proposed = postScanSmartSheetFolderResult(input(proposedFolderName = "Faktury"), PostScanSmartFolderOption.Proposed)

        assertEquals(
            PostScanSmartSuggestionState.ExplicitNoFolder,
            noFolder.nextSmartState(PostScanSmartSuggestionState.Suggested)
        )
        assertEquals(
            PostScanSmartSuggestionState.Suggested,
            proposed.nextSmartState(PostScanSmartSuggestionState.ExplicitNoFolder)
        )
        assertEquals(
            PostScanSmartSuggestionState.Dismissed,
            noFolder.nextSmartState(PostScanSmartSuggestionState.Dismissed)
        )
    }

    private fun input(
        proposedFolderName: String?,
        selectedFolderId: Long? = null,
        explicitNoFolder: Boolean = false
    ) = PostScanSmartSheetFolderInput(
        proposedFolderName = proposedFolderName,
        folders = listOf(invoices, contracts),
        selectedFolderId = selectedFolderId,
        explicitNoFolder = explicitNoFolder
    )
}
