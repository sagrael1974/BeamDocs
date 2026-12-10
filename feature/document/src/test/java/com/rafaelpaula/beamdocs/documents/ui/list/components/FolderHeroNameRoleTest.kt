package com.rafaelpaula.beamdocs.documents.ui.list.components

import org.junit.Assert.assertEquals
import org.junit.Test

class FolderHeroNameRoleTest {
    @Test
    fun theFirstRoleWhenTheWidestWordFitsInIt() {
        val asked = mutableListOf<Int>()
        val index = folderHeroNameRoleIndex(candidateCount = 3, availableWidth = 200) { role ->
            asked += role
            listOf(180, 150, 120)[role]
        }
        assertEquals(0, index)
        assertEquals("smaller roles are not measured", listOf(0), asked)
    }

    @Test
    fun aWordAsWideAsTheColumnFits() {
        assertEquals(0, folderHeroNameRoleIndex(candidateCount = 2, availableWidth = 200) { listOf(200, 150)[it] })
    }

    @Test
    fun theLargestLaterRoleWhenTheWordFitsOnlyThere() {
        assertEquals(2, folderHeroNameRoleIndex(candidateCount = 4, availableWidth = 200) { listOf(260, 230, 190, 160)[it] })
    }

    @Test
    fun theLastRoleWhenTheWordFitsInNone() {
        assertEquals(2, folderHeroNameRoleIndex(candidateCount = 3, availableWidth = 100) { listOf(260, 230, 190)[it] })
    }

    @Test(expected = IllegalArgumentException::class)
    fun noCandidateIsRefused() {
        folderHeroNameRoleIndex(candidateCount = 0, availableWidth = 100) { 0 }
    }

    @Test
    fun wordsSplitOnAnyWhitespace() {
        assertEquals(
            listOf("Dokumenty", "podatkowe", "za", "rok", "2025!"),
            folderHeroNameWords("  Dokumenty podatkowe\tza  rok\n2025! ")
        )
    }

    @Test
    fun aNoBreakSpaceJoinsItsWordsAsTheLineBreakerDoes() {
        assertEquals(listOf("za rok"), folderHeroNameWords("za rok"))
    }
}
