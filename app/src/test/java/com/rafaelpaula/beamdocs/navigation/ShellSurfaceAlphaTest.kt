package com.rafaelpaula.beamdocs.navigation

import androidx.compose.runtime.mutableFloatStateOf
import org.junit.Assert.assertEquals
import org.junit.Test

class ShellSurfaceAlphaTest {

    @Test
    fun `a live layer swapping with another keeps the surface opaque`() {
        assertEquals(1f, shellSurfaceAlpha(layer(active = true, alpha = 0.2f), layer(active = false, alpha = 0.6f)), 0f)
    }

    @Test
    fun `tabs returning with the list bring the surface with them`() {
        val returning = layer(active = true, alpha = 0.3f, followsList = true)

        assertEquals(0.3f, shellSurfaceAlpha(returning, layer(active = false, alpha = 0f)), 0f)
    }

    @Test
    fun `the surface fades out with the last layer`() {
        assertEquals(0.4f, shellSurfaceAlpha(layer(active = false, alpha = 0.4f), layer(active = false, alpha = 0f)), 0f)
    }

    private fun layer(active: Boolean, alpha: Float, followsList: Boolean = false) = ShellLayerMotion(
        active = active,
        reducedMotion = false,
        alphaState = mutableFloatStateOf(alpha),
        shiftState = mutableFloatStateOf(0f),
        followsList = followsList
    )
}
