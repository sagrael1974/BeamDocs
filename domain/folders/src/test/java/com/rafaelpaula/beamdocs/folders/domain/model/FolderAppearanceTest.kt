package com.rafaelpaula.beamdocs.folders.domain.model

import org.junit.Assert.assertEquals
import org.junit.Test

class FolderAppearanceTest {

    @Test
    fun idsOneToSevenTakeTheSixSlotsInOrderThenStartAgain() {
        val slots = (1L..7L).map { folderColorSlotOf(it).ordinal }

        assertEquals(listOf(0, 1, 2, 3, 4, 5, 0), slots)
    }

    @Test
    fun idZeroAndNegativeIdsGetAValidSlot() {
        assertEquals(FolderColorSlot.Six, folderColorSlotOf(0L))
        assertEquals(FolderColorSlot.Five, folderColorSlotOf(-1L))
        assertEquals(FolderColorSlot.Six, folderColorSlotOf(-6L))
        listOf(Long.MIN_VALUE, Long.MAX_VALUE).forEach { id ->
            assertEquals("slot of $id", true, folderColorSlotOf(id) in FolderColorSlot.entries)
        }
    }

    @Test
    fun thereAreSixSlots() {
        assertEquals(6, FolderColorSlot.entries.size)
    }
}
