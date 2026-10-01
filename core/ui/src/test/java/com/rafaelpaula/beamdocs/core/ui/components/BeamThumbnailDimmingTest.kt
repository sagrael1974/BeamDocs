package com.rafaelpaula.beamdocs.core.ui.components

import com.rafaelpaula.beamdocs.core.ui.theme.BeamPaletteDark
import com.rafaelpaula.beamdocs.core.ui.theme.BeamPaletteLight
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** White paper is dimmed in dark mode only, so it stops being the brightest thing on the screen. */
class BeamThumbnailDimmingTest {

    @Test
    fun lightModeShowsThePageAsItIs() {
        assertEquals(1f, BeamPaletteLight.thumbnailBrightness)
        assertNull(thumbnailDimming(BeamPaletteLight.thumbnailBrightness))
    }

    @Test
    fun darkModeDimsThePageWithinTheAgreedRange() {
        val brightness = BeamPaletteDark.thumbnailBrightness
        assertTrue("dark thumbnail brightness $brightness outside 0.8..0.95", brightness in 0.8f..0.95f)
        assertNotNull(thumbnailDimming(brightness))
    }
}
