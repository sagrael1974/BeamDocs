package com.rafaelpaula.beamdocs.documents.ui.list.components

import androidx.compose.ui.unit.dp
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BulkActionBarLayoutTest {

    @Test
    fun `shows labels when every action label fits its equal column`() {
        assertTrue(
            shouldShowBulkActionLabels(
                availableWidth = 360.dp,
                labelWidths = listOf(76.dp, 68.dp, 52.dp)
            )
        )
    }

    @Test
    fun `uses icon actions when a localized label would be clipped`() {
        assertFalse(
            shouldShowBulkActionLabels(
                availableWidth = 300.dp,
                labelWidths = listOf(164.dp, 76.dp, 64.dp)
            )
        )
    }

    @Test
    fun `uses icon actions when equal columns miss the touch target`() {
        assertFalse(
            shouldShowBulkActionLabels(
                availableWidth = 136.dp,
                labelWidths = listOf(36.dp, 36.dp, 36.dp)
            )
        )
    }
}
