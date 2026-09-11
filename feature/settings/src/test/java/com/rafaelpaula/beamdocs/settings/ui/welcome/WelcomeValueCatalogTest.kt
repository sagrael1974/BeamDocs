package com.rafaelpaula.beamdocs.settings.ui.welcome

import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.settings.ui.WelcomeValueMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The welcome content is a promise about what the app does without Pro, so the catalog is asserted
 * here instead of only being read off a screenshot.
 */
class WelcomeValueCatalogTest {
    @Test
    fun theFeatureList_groupsWhatTheAppDoes_withoutAPlanOrLimitSection() {
        assertEquals(
            listOf(
                R.string.welcome_value_section_scan_pdf,
                R.string.welcome_value_section_organization,
                R.string.welcome_value_section_privacy
            ),
            welcomeFeatureSections().map { it.titleRes }
        )
    }

    @Test
    fun everySectionListsFeatures() {
        welcomeFeatureSections().forEach { section ->
            assertTrue("section ${section.titleRes} is empty", section.featureRes.isNotEmpty())
        }
    }

    @Test
    fun noFeatureIsListedTwice() {
        val features = welcomeFeatureSections().flatMap { it.featureRes }
        assertEquals("a feature appears twice", features.distinct(), features)
    }

    /** Free and Pro differ only in capacity: the comparison is exactly the two limits. */
    @Test
    fun thePlanComparison_isFreeWithItsLimitAndProUnlimited() {
        assertEquals(
            listOf(
                WelcomePlanCapacity(R.string.welcome_value_plan_free_short, R.string.welcome_value_limit_free),
                WelcomePlanCapacity(R.string.welcome_value_plan_pro_short, R.string.welcome_value_limit_pro)
            ),
            welcomePlanCapacities()
        )
    }

    /** The capacity is stated once, in the comparison, and never again as a feature. */
    @Test
    fun theSavedDocumentLimit_isNotRepeatedInTheFeatureList() {
        assertFalse(
            welcomeFeatureSections()
                .flatMap { it.featureRes }
                .contains(R.string.welcome_value_feature_saved_documents)
        )
    }

    @Test
    fun firstRun_opensWithTheDetailsCollapsed() {
        assertFalse(welcomeDetailsInitiallyExpanded(WelcomeValueMode.FirstRun))
    }

    @Test
    fun settings_opensWithTheDetailsExpanded() {
        assertTrue(welcomeDetailsInitiallyExpanded(WelcomeValueMode.Settings))
    }
}
