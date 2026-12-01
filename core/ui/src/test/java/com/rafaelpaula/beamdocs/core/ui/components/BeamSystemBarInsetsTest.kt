package com.rafaelpaula.beamdocs.core.ui.components

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * AC4 of `start-scan-cancel-offset`: the shell's bar insets choose their source by API level only.
 * Below API 30 they are exactly the visible insets, from API 30 the insets ignoring visibility.
 */
class BeamSystemBarInsetsTest {

    @Test
    fun belowApi30TheVisibleInsetsAreKept() {
        assertEquals(VISIBLE, stableSystemBarInsets(sdkInt = 29, visible = VISIBLE, ignoringVisibility = IGNORING))
        assertEquals(0, stableSystemBarInsets(sdkInt = 29, visible = 0, ignoringVisibility = 142))
    }

    @Test
    fun fromApi30TheInsetsIgnoringVisibilityAreUsed() {
        listOf(30, 34, 37).forEach { sdk ->
            assertEquals("API $sdk", IGNORING, stableSystemBarInsets(sdkInt = sdk, visible = VISIBLE, ignoringVisibility = IGNORING))
            assertEquals("API $sdk", 142, stableSystemBarInsets(sdkInt = sdk, visible = 0, ignoringVisibility = 142))
        }
    }

    private companion object {
        const val VISIBLE = "visible"
        const val IGNORING = "ignoring visibility"
    }
}
