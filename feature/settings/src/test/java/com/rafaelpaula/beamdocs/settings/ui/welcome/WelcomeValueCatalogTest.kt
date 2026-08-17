package com.rafaelpaula.beamdocs.settings.ui.welcome

import com.rafaelpaula.beamdocs.core.ui.R
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The welcome comparison is a promise about what the app does without Pro, so the catalog is
 * asserted here instead of only being read off a screenshot.
 */
class WelcomeValueCatalogTest {
    @Test
    fun sections_areOrderedFromWhatTheAppDoesToWhatItLimits() {
        assertEquals(
            listOf(
                R.string.welcome_value_section_scan_pdf,
                R.string.welcome_value_section_organization,
                R.string.welcome_value_section_privacy,
                R.string.welcome_value_section_limit
            ),
            welcomeFeatureSections().map { it.titleRes }
        )
    }

    @Test
    fun everySectionHasRows() {
        welcomeFeatureSections().forEach { section ->
            assertTrue("section ${section.titleRes} is empty", section.rows.isNotEmpty())
        }
    }

    /** No feature may be advertised as Pro-only here; the only gate on the table is the count. */
    @Test
    fun theSavedDocumentCount_isTheOnlyRowUnavailableOnFree() {
        val limited = welcomeFeatureSections()
            .flatMap { it.rows }
            .filterNot { it.freeAvailable }

        assertEquals(listOf(R.string.welcome_value_feature_saved_documents), limited.map { it.labelRes })
    }

    @Test
    fun everyRowIsAvailableOnPro() {
        assertTrue(welcomeFeatureSections().flatMap { it.rows }.all { it.proAvailable })
    }

    /** The limit row states both counts; every other row reuses the short plan labels. */
    @Test
    fun onlyTheLimitRowOverridesThePlanLabels() {
        welcomeFeatureSections().flatMap { it.rows }.forEach { row ->
            val overrides = row.freeRes != R.string.welcome_value_plan_free_short ||
                row.proRes != R.string.welcome_value_plan_pro_short
            assertEquals(
                "row ${row.labelRes} disagrees on labels and availability",
                row.labelRes == R.string.welcome_value_feature_saved_documents,
                overrides
            )
        }
    }

    @Test
    fun noFeatureIsListedTwice() {
        val labels = welcomeFeatureSections().flatMap { section -> section.rows.map { it.labelRes } }
        assertFalse("a feature appears in two sections", labels.size != labels.distinct().size)
    }
}
