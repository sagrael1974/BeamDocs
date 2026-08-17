package com.rafaelpaula.beamdocs.documents.ui.list.home.hero

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SmartSnapSceneTest {
    @Test
    fun `scene starts fully hidden`() {
        val scene = smartSnapSceneOf(progress = 0f)

        assertEquals(0f, scene.documentAlpha, TOLERANCE)
        assertEquals(0f, scene.scanAlpha, TOLERANCE)
        assertEquals(0f, scene.badgeProgress, TOLERANCE)
        assertEquals(18f, scene.documentY, TOLERANCE)
        assertEquals(-1.4f, scene.documentRotation, TOLERANCE)
    }

    @Test
    fun `scene ends fully settled`() {
        val scene = smartSnapSceneOf(progress = 1f)

        assertEquals(1f, scene.documentAlpha, TOLERANCE)
        assertEquals(1f, scene.scanAlpha, TOLERANCE)
        assertEquals(1f, scene.badgeProgress, TOLERANCE)
        assertEquals(0f, scene.documentY, TOLERANCE)
        assertEquals(0f, scene.documentRotation, TOLERANCE)
    }

    @Test
    fun `document appears before the badge`() {
        val scene = smartSnapSceneOf(progress = 0.2f)

        assertTrue(scene.documentAlpha > 0f)
        assertEquals(0f, scene.badgeProgress, TOLERANCE)
    }

    @Test
    fun `staged progress clamps outside its window`() {
        assertEquals(0f, stagedProgress(0.05f, start = 0.1f, end = 0.2f), TOLERANCE)
        assertEquals(1f, stagedProgress(0.9f, start = 0.1f, end = 0.2f), TOLERANCE)
    }

    @Test
    fun `corners settle in order`() {
        val progress = 0.4f
        val staggered = (0..3).map { index -> staggeredCornerProgress(progress, index) }

        assertEquals(staggered, staggered.sortedDescending())
    }

    private companion object {
        private const val TOLERANCE = 0.0001f
    }
}
