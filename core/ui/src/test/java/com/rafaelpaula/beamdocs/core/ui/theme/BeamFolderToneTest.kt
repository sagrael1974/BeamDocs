package com.rafaelpaula.beamdocs.core.ui.theme

import org.junit.Assert.assertEquals
import org.junit.Test

class BeamFolderToneTest {

    @Test
    fun theSixSlotsReturnTheFolderPairsInTheOrderOfDesignMd() {
        MODES.forEach { (dark, folders) ->
            val palette = beamThemeValues(BeamDesign.RedesignB, dark).palette
            BeamFolderTone.slots.forEachIndexed { slot, tone ->
                assertEquals(
                    "dark=$dark slot $slot ($tone) must be ${SLOT_ORDER[slot]}",
                    folders.getValue(SLOT_ORDER[slot]),
                    tone.pairIn(palette)
                )
            }
        }
    }

    @Test
    fun theNeutralToneIsThePalettesFolderChipPairWhichIsBezFolderuUnderB() {
        MODES.forEach { (dark, folders) ->
            val palette = beamThemeValues(BeamDesign.RedesignB, dark).palette
            val neutral = BeamFolderTone.Neutral.pairIn(palette)
            assertEquals("dark=$dark", palette.folderChipContainer to palette.folderChipContent, neutral)
            assertEquals("dark=$dark", folders.getValue("bez-folderu"), neutral)
        }
    }

    @Test
    fun thereAreSixSlotsAndTheNeutralToneAllFourteenPairsDistinctPerMode() {
        assertEquals(6, BeamFolderTone.slots.size)
        assertEquals(BeamFolderTone.entries.toSet() - BeamFolderTone.Neutral, BeamFolderTone.slots.toSet())
        MODES.forEach { (dark, _) ->
            val palette = beamThemeValues(BeamDesign.RedesignB, dark).palette
            val pairs = BeamFolderTone.entries.map { it.pairIn(palette) }
            assertEquals("dark=$dark: seven distinct pairs", 7, pairs.toSet().size)
        }
    }

    private companion object {
        val SLOT_ORDER = listOf("dom", "finanse", "auto", "zdrowie", "praca", "gwarancje")
        val MODES = listOf(false to RedesignBColor.folderLight, true to RedesignBColor.folderDark)
    }
}
