package com.rafaelpaula.beamdocs.core.billing

import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class FeatureManager @Inject constructor() {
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

    fun getCustomFolderLimit(isPro: Boolean): Int {
        return if (isPro) Int.MAX_VALUE else FREE_CUSTOM_FOLDER_LIMIT
    }

    fun hasReachedCustomFolderLimit(currentFolderCount: Int, isPro: Boolean): Boolean {
        return currentFolderCount >= getCustomFolderLimit(isPro)
    }

    fun getScanPageLimitPerSession(remainingPages: Int, isPro: Boolean): Int {
        return if (isPro) PRO_SCAN_PAGE_LIMIT_PER_SESSION else remainingPages.coerceAtLeast(1)
    }

    enum class Feature {
        MULTI_PAGE,
        RENAME_BEFORE_SAVE,
        ADVANCED_SORT,
        SMART_FILENAME,
        PDF_SIGNATURES
    }

    companion object {
        const val FREE_CUSTOM_FOLDER_LIMIT: Int = 3
        private const val PRO_SCAN_PAGE_LIMIT_PER_SESSION: Int = 30
    }
}
