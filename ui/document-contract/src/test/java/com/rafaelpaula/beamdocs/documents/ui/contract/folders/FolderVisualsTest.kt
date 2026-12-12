package com.rafaelpaula.beamdocs.documents.ui.contract.folders

import com.rafaelpaula.beamdocs.core.ui.icons.BeamIcons
import com.rafaelpaula.beamdocs.core.ui.theme.BeamFolderTone
import com.rafaelpaula.beamdocs.folders.domain.model.FolderGlyph
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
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

    /** Section 5 of the word table: the vector of every glyph, written out here. */
    @Test
    fun everyFolderGlyphDrawsTheVectorTheWordTableNames() {
        val expected = mapOf(
            FolderGlyph.Receipt to BeamIcons.Receipt,
            FolderGlyph.Contract to BeamIcons.Contract,
            FolderGlyph.Percent to BeamIcons.Percent,
            FolderGlyph.Pencil to BeamIcons.Edit,
            FolderGlyph.Heart to BeamIcons.Heart,
            FolderGlyph.Wallet to BeamIcons.Wallet,
            FolderGlyph.Umbrella to BeamIcons.Umbrella,
            FolderGlyph.Envelope to BeamIcons.Envelope,
            FolderGlyph.Car to BeamIcons.Car,
            FolderGlyph.Briefcase to BeamIcons.Briefcase,
            FolderGlyph.House to BeamIcons.Home,
            FolderGlyph.ShieldCheck to BeamIcons.ShieldCheck,
            FolderGlyph.Folder to BeamIcons.Folder
        )
        assertEquals(FolderGlyph.entries.toSet(), expected.keys)
        FolderGlyph.entries.forEach { assertSame("$it", expected.getValue(it), folderGlyphVector(it)) }
    }

    @Test
    fun theThirteenGlyphsAndTheArchiveAreFourteenDistinctVectors() {
        val vectors = FolderGlyph.entries.map(::folderGlyphVector) + BeamIcons.Archive
        assertEquals(14, vectors.toSet().size)
    }

    @Test
    fun aFolderTakesTheToneOfItsIdAndTheGlyphOfItsName() {
        assertEquals(FolderVisuals(BeamFolderTone.Dom, BeamIcons.Home), folderVisualsOf(1L, "Dom"))
        assertEquals(FolderVisuals(BeamFolderTone.Dom, BeamIcons.Percent), folderVisualsOf(1L, "Podatki"))
        assertEquals(FolderVisuals(BeamFolderTone.Finanse, BeamIcons.Folder), folderVisualsOf(2L, "Wakacje 2025"))
        assertEquals(FolderVisuals(BeamFolderTone.Finanse, BeamIcons.Folder), folderVisualsOf(2L, null))
    }

    @Test
    fun noFolderIsNeutralWithTheArchiveGlyphWhateverTheName() {
        assertEquals(FolderVisuals(BeamFolderTone.Neutral, BeamIcons.Archive), folderVisualsOf(null, null))
        assertEquals(FolderVisuals(BeamFolderTone.Neutral, BeamIcons.Archive), folderVisualsOf(null, "Faktury"))
    }

    @Test
    fun anyIdGetsAFolderToneNeverTheNeutralOne() {
        listOf(0L, -1L, Long.MIN_VALUE, Long.MAX_VALUE).forEach { id ->
            assertEquals("id $id", true, folderToneOf(id) in BeamFolderTone.slots)
        }
    }
}
