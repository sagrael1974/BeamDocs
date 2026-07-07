package com.rafaelpaula.beamdocs.documents.ui.detail

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DetailSmartSuggestionPolicyTest {

    @Test
    fun `saved smart-applied document with matching name and no folder shows folder-only action`() {
        val decision = DetailSmartSuggestionPolicy.evaluate(
            suggestedName = "Receipt",
            displayName = "Receipt",
            folderId = null,
            proposedFolderName = "Receipts"
        )

        assertFalse(decision.hasActionableName)
        assertTrue(decision.hasActionableFolder)
        assertEquals(DetailSmartSuggestionVariant.FolderOnly, decision.variant)
        assertTrue(decision.shouldShow)
    }

    @Test
    fun `existing folder suppresses folder-only action when name is not actionable`() {
        val decision = DetailSmartSuggestionPolicy.evaluate(
            suggestedName = "Receipt",
            displayName = "Receipt",
            folderId = 42L,
            proposedFolderName = "Receipts"
        )

        assertFalse(decision.hasActionableName)
        assertFalse(decision.hasActionableFolder)
        assertEquals(DetailSmartSuggestionVariant.None, decision.variant)
        assertFalse(decision.shouldShow)
    }

    @Test
    fun `actionable name without folder stays name-only`() {
        val decision = DetailSmartSuggestionPolicy.evaluate(
            suggestedName = "Receipt 2026",
            displayName = "Scan 2026-07-06",
            folderId = null,
            proposedFolderName = null
        )

        assertTrue(decision.hasActionableName)
        assertFalse(decision.hasActionableFolder)
        assertEquals(DetailSmartSuggestionVariant.NameOnly, decision.variant)
        assertTrue(decision.shouldShow)
    }

    @Test
    fun `actionable name and folder shows combined action`() {
        val decision = DetailSmartSuggestionPolicy.evaluate(
            suggestedName = "Receipt 2026",
            displayName = "Scan 2026-07-06",
            folderId = null,
            proposedFolderName = "Receipts"
        )

        assertTrue(decision.hasActionableName)
        assertTrue(decision.hasActionableFolder)
        assertEquals(DetailSmartSuggestionVariant.NameAndFolder, decision.variant)
        assertTrue(decision.shouldShow)
    }
}
