package com.rafaelpaula.beamdocs.documents.ui.postscan.components

import org.junit.Assert.assertEquals
import org.junit.Test

/** The Smart sheet's name decision (`PostScanSmartSheetInput.nameResult`). */
class PostScanSmartSheetInputTest {
    private val input = PostScanSmartSheetInput(
        suggestedName = "Smart name",
        proposedFolderName = "Dom",
        currentName = "Current name",
        selectedFolderId = null,
        explicitNoFolder = false,
        isAnalyzing = false,
        proposedFolderId = 3L
    )

    @Test
    fun `a blank name keeps the current name and records no name decision`() {
        listOf("", "   ", "\n\t").forEach { blank ->
            assertEquals(
                PostScanSmartSheetNameResult("Current name", PostScanSheetDecision.None),
                input.nameResult(blank)
            )
        }
    }

    @Test
    fun `the suggestion unchanged is confirmed and an edit is corrected`() {
        assertEquals(
            PostScanSmartSheetNameResult("Smart name", PostScanSheetDecision.Confirmed),
            input.nameResult(" Smart name ")
        )
        assertEquals(
            PostScanSmartSheetNameResult("Edited", PostScanSheetDecision.Corrected),
            input.nameResult("Edited ")
        )
    }

    @Test
    fun `a blank name without a name suggestion also keeps the current name`() {
        assertEquals(
            PostScanSmartSheetNameResult("Current name", PostScanSheetDecision.None),
            input.copy(allowsNameSuggestion = false).nameResult("")
        )
    }
}
