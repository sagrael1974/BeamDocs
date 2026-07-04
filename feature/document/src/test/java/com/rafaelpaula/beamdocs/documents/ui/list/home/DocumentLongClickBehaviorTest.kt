package com.rafaelpaula.beamdocs.documents.ui.list.home

import org.junit.Assert.assertEquals
import org.junit.Test

class DocumentLongClickBehaviorTest {

    @Test
    fun `folder search and favorites document rows use long press for selection`() {
        assertEquals(
            DocumentLongClickBehavior.ToggleSelection,
            documentLongClickBehavior(
                openQuickActionMenuOnLongClick = false,
                isSelectionMode = false
            )
        )
    }

    @Test
    fun `home carousel can open document quick action menu from long press`() {
        assertEquals(
            DocumentLongClickBehavior.OpenQuickActionMenu,
            documentLongClickBehavior(
                openQuickActionMenuOnLongClick = true,
                isSelectionMode = false
            )
        )
    }

    @Test
    fun `selection mode keeps long press on selection even for home carousel cards`() {
        assertEquals(
            DocumentLongClickBehavior.ToggleSelection,
            documentLongClickBehavior(
                openQuickActionMenuOnLongClick = true,
                isSelectionMode = true
            )
        )
    }
}
