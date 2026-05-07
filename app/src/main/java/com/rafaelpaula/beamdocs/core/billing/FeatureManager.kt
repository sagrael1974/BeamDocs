package com.rafaelpaula.beamdocs.core.billing

import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class FeatureManager @Inject constructor(
    private val purchaseManager: PurchaseManager
) {
    /**
     * Centralized feature gating.
     * Returns true if the given [feature] is available for the current user.
     */
    fun isFeatureEnabled(feature: Feature, isPro: Boolean): Boolean {
        return when (feature) {
            Feature.MULTI_PAGE -> isPro
            Feature.RENAME_BEFORE_SAVE -> isPro
            Feature.ADVANCED_SORT -> isPro
            Feature.SMART_FILENAME -> isPro
            Feature.PDF_SIGNATURES -> isPro
        }
    }

    enum class Feature {
        MULTI_PAGE,
        RENAME_BEFORE_SAVE,
        ADVANCED_SORT,
        SMART_FILENAME,
        PDF_SIGNATURES
    }
}
