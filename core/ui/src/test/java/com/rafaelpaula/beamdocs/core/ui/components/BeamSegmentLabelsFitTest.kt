package com.rafaelpaula.beamdocs.core.ui.components

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.rafaelpaula.beamdocs.core.ui.theme.BeamRootControls
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The fallback rule of the theme row (M1): the switch shows only when every label fits on one line in
 * its segment. Widths are label widths as measured; the oracle below adds the track's own padding,
 * gaps and each segment's padding by hand.
 */
class BeamSegmentLabelsFitTest {

    /** "Systemowy / Jasny / Ciemny" at font scale 1.0, roughly as measured on D2 (part R2). */
    private val polish = listOf(74.3.dp, 37.dp, 45.dp)

    private fun proportionalNeed(labels: List<Dp>): Dp =
        labels.fold(0.dp) { sum, label -> sum + label + BeamUi.space8 * 2 } +
            BeamRootControls.switchPadding * 2 + BeamRootControls.switchGap * (labels.size - 1)

    @Test
    fun `proportional segments fit exactly from the width the labels and paddings need`() {
        val need = proportionalNeed(polish)
        assertTrue(beamSegmentLabelsFit(polish, need + 0.5.dp, BeamSegmentWidths.Proportional))
        assertFalse(beamSegmentLabelsFit(polish, need - 0.5.dp, BeamSegmentWidths.Proportional))
    }

    @Test
    fun `equal segments fail first on the longest label where proportional segments still fit`() {
        val track = proportionalNeed(polish) + 2.dp
        assertTrue(beamSegmentLabelsFit(polish, track, BeamSegmentWidths.Proportional))
        assertFalse(beamSegmentLabelsFit(polish, track, BeamSegmentWidths.Equal))
    }

    @Test
    fun `a wide track fits both widths and a narrow one fits neither`() {
        assertTrue(beamSegmentLabelsFit(polish, 400.dp, BeamSegmentWidths.Equal))
        assertTrue(beamSegmentLabelsFit(polish, 400.dp, BeamSegmentWidths.Proportional))
        assertFalse(beamSegmentLabelsFit(polish, 150.dp, BeamSegmentWidths.Equal))
        assertFalse(beamSegmentLabelsFit(polish, 150.dp, BeamSegmentWidths.Proportional))
    }

    @Test
    fun `proportional weights are each label plus its padding and equal weights are one`() {
        assertEquals(listOf(1f, 1f, 1f), beamSegmentWeights(polish, BeamSegmentWidths.Equal))
        val padding = (BeamUi.space8 * 2).value
        assertEquals(
            polish.map { it.value + padding },
            beamSegmentWeights(polish, BeamSegmentWidths.Proportional)
        )
    }
}
