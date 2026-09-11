package com.rafaelpaula.beamdocs.settings.ui.welcome

import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.settings.ui.WelcomeValueMode

/*
 * What the welcome screen says, as plain content. Every feature is in both plans and the plans
 * differ only in how many documents can be saved, so the screen lists the features once and states
 * the capacity once. A change here is a promise to the user and is covered by a test instead of a
 * screenshot.
 */

/** The three reasons shown before anything else; each adds something the others do not say. */
internal enum class WelcomeBenefit(val titleRes: Int, val bodyRes: Int) {
    ScanOrImport(R.string.welcome_value_benefit_scan_title, R.string.welcome_value_benefit_scan_body),
    Organize(R.string.welcome_value_benefit_organize_title, R.string.welcome_value_benefit_organize_body),
    Local(R.string.welcome_value_benefit_local_title, R.string.welcome_value_benefit_local_body)
}

internal data class WelcomePlanCapacity(
    val planRes: Int,
    val limitRes: Int
)

/** The only difference between the plans. */
internal fun welcomePlanCapacities(): List<WelcomePlanCapacity> = listOf(
    WelcomePlanCapacity(R.string.welcome_value_plan_free_short, R.string.welcome_value_limit_free),
    WelcomePlanCapacity(R.string.welcome_value_plan_pro_short, R.string.welcome_value_limit_pro)
)

internal data class WelcomeFeatureSection(
    val titleRes: Int,
    val featureRes: List<Int>
)

internal fun welcomeFeatureSections(): List<WelcomeFeatureSection> = listOf(
    WelcomeFeatureSection(
        titleRes = R.string.welcome_value_section_scan_pdf,
        featureRes = listOf(
            R.string.welcome_value_feature_scan_pdf,
            R.string.welcome_value_feature_import_pdf,
            R.string.welcome_value_feature_cleanup,
            R.string.welcome_value_feature_sign,
            R.string.welcome_value_feature_share_print
        )
    ),
    WelcomeFeatureSection(
        titleRes = R.string.welcome_value_section_organization,
        featureRes = listOf(
            R.string.welcome_value_feature_local_ocr,
            R.string.welcome_value_feature_smart,
            R.string.welcome_value_feature_folders_search
        )
    ),
    WelcomeFeatureSection(
        titleRes = R.string.welcome_value_section_privacy,
        featureRes = listOf(
            R.string.welcome_value_feature_local_processing,
            R.string.welcome_value_feature_encrypted_storage,
            R.string.welcome_value_feature_app_lock,
            R.string.welcome_value_feature_backup_restore
        )
    )
)

/**
 * Opened from Settings the user asked for exactly this information, so the feature list is already
 * open; on first run it stays one tap away below the benefits.
 */
internal fun welcomeDetailsInitiallyExpanded(mode: WelcomeValueMode): Boolean =
    mode == WelcomeValueMode.Settings
