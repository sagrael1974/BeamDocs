package com.rafaelpaula.beamdocs.documents.ui.list.folders

import com.rafaelpaula.beamdocs.documents.domain.model.FolderItem
import com.rafaelpaula.beamdocs.documents.domain.model.MAX_FOLDER_NAME_LENGTH
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class FolderHubCreateFromQueryPolicyTest {
    @Test
    fun `candidate trims and collapses repeated spaces`() {
        val actual = FolderHubCreateFromQueryPolicy.candidate(
            query = "  Tax   Documents  ",
            existingFolders = emptyList()
        )

        assertEquals("Tax Documents", actual)
    }

    @Test
    fun `candidate rejects blank punctuation only and too long names`() {
        assertNull(FolderHubCreateFromQueryPolicy.candidate("   ", emptyList()))
        assertNull(FolderHubCreateFromQueryPolicy.candidate(" --- ", emptyList()))
        assertNull(
            FolderHubCreateFromQueryPolicy.candidate(
                query = "A".repeat(MAX_FOLDER_NAME_LENGTH + 1),
                existingFolders = emptyList()
            )
        )
    }

    @Test
    fun `candidate rejects duplicate names case insensitively without stripping diacritics`() {
        val folders = listOf(folder(id = 1L, name = "Rachunki"))

        assertNull(FolderHubCreateFromQueryPolicy.candidate("rachunki", folders))
        assertEquals(
            "Rąchunki",
            FolderHubCreateFromQueryPolicy.candidate("Rąchunki", folders)
        )
    }

    private fun folder(id: Long, name: String): FolderItem =
        FolderItem(id = id, name = name, createdAt = id)
}
