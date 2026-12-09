package com.rafaelpaula.beamdocs.documents.ui.list.folders

import com.rafaelpaula.beamdocs.core.ui.theme.BeamFolderTone
import org.junit.Assert.assertEquals
import org.junit.Test

class FolderVisualsTest {

    @Test
    fun folderIdsOneToSevenMapToTheSixTonesInOrderThenStartAgain() {
        assertEquals(
            listOf(
                BeamFolderTone.Dom,
                BeamFolderTone.Finanse,
                BeamFolderTone.Auto,
                BeamFolderTone.Zdrowie,
                BeamFolderTone.Praca,
                BeamFolderTone.Gwarancje,
                BeamFolderTone.Dom
            ),
            (1L..7L).map(::folderToneOf)
        )
    }

    @Test
    fun noFolderIsTheNeutralTone() {
        assertEquals(BeamFolderTone.Neutral, folderToneOf(null))
    }

    /** A card that cannot name its folder says `Bez folderu`, so it takes the neutral pair too. */
    @Test
    fun aDocumentWhoseFolderNameIsNotResolvedTakesTheNeutralTone() {
        assertEquals(BeamFolderTone.Finanse, documentFolderToneOf(folderId = 2L, folderName = "Finanse"))
        assertEquals(BeamFolderTone.Neutral, documentFolderToneOf(folderId = 2L, folderName = null))
        assertEquals(BeamFolderTone.Neutral, documentFolderToneOf(folderId = null, folderName = null))
    }

    @Test
    fun anyIdGetsAFolderToneNeverTheNeutralOne() {
        listOf(0L, -1L, Long.MIN_VALUE, Long.MAX_VALUE).forEach { id ->
            assertEquals("id $id", true, folderToneOf(id) in BeamFolderTone.slots)
        }
    }
}
