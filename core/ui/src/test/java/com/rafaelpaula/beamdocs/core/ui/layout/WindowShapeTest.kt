package com.rafaelpaula.beamdocs.core.ui.layout

import androidx.compose.ui.unit.dp
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WindowShapeTest {

    @Test
    fun aPhoneInLandscapeIsWideAndOfCompactHeight() {
        assertTrue(isWideCompactHeightWindow(width = 919.dp, height = 411.dp))
    }

    @Test
    fun aPhoneInPortraitIsNot() {
        assertFalse(isWideCompactHeightWindow(width = 411.dp, height = 919.dp))
    }

    @Test
    fun theWidthBreakpointIsTheFirstWideWidth() {
        assertTrue(isWideCompactHeightWindow(BeamUi.mediumWidthBreakpoint, 400.dp))
        assertFalse(isWideCompactHeightWindow(BeamUi.mediumWidthBreakpoint - 1.dp, 400.dp))
    }

    @Test
    fun theHeightBreakpointIsTheFirstRegularHeight() {
        assertFalse(isWideCompactHeightWindow(1280.dp, BeamUi.compactHeightBreakpoint))
        assertTrue(isWideCompactHeightWindow(1280.dp, BeamUi.compactHeightBreakpoint - 1.dp))
    }
}
