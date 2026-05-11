package com.rafaelpaula.beamdocs.core.billing

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FeatureManagerTest {
    private val featureManager = FeatureManager()

    @Test
    fun `isFeatureEnabled should disable advanced sort for free`() {
        val actualResult = featureManager.isFeatureEnabled(FeatureManager.Feature.ADVANCED_SORT, isPro = false)
        assertFalse(actualResult)
    }

    @Test
    fun `getCustomFolderLimit should return free limit for free users`() {
        val actualResult = featureManager.getCustomFolderLimit(isPro = false)
        assertEquals(3, actualResult)
    }

    @Test
    fun `hasReachedCustomFolderLimit should detect free limit`() {
        val actualResult = featureManager.hasReachedCustomFolderLimit(currentFolderCount = 3, isPro = false)
        assertTrue(actualResult)
    }

    @Test
    fun `getScanPageLimitPerSession should use remaining pages for free users`() {
        val actualResult = featureManager.getScanPageLimitPerSession(remainingPages = 5, isPro = false)
        assertEquals(5, actualResult)
    }

    @Test
    fun `getScanPageLimitPerSession should use pro cap for pro users`() {
        val actualResult = featureManager.getScanPageLimitPerSession(remainingPages = 5, isPro = true)
        assertEquals(30, actualResult)
    }
}
