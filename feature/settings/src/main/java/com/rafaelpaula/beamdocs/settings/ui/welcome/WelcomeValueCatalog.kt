package com.rafaelpaula.beamdocs.settings.ui.welcome

import com.rafaelpaula.beamdocs.core.ui.R

/**
 * The plan comparison shown on the welcome screen. It is plain content, not presentation: the rows
 * state which capabilities exist without Pro, so a change here is a promise to the user and is
 * covered by a test instead of a screenshot.
 */
internal data class WelcomeFeatureSection(
    val titleRes: Int,
    val rows: List<WelcomeFeatureRow>
)

internal data class WelcomeFeatureRow(
    val labelRes: Int,
    val freeRes: Int = R.string.welcome_value_plan_free_short,
    val proRes: Int = R.string.welcome_value_plan_pro_short,
    val freeAvailable: Boolean = true,
    val proAvailable: Boolean = true
)

internal fun welcomeFeatureSections(): List<WelcomeFeatureSection> = listOf(
    WelcomeFeatureSection(
        titleRes = R.string.welcome_value_section_scan_pdf,
        rows = listOf(
            WelcomeFeatureRow(R.string.welcome_value_feature_scan_pdf),
            WelcomeFeatureRow(R.string.welcome_value_feature_import_pdf),
            WelcomeFeatureRow(R.string.welcome_value_feature_cleanup),
            WelcomeFeatureRow(R.string.welcome_value_feature_sign),
            WelcomeFeatureRow(R.string.welcome_value_feature_share_print)
        )
    ),
    WelcomeFeatureSection(
        titleRes = R.string.welcome_value_section_organization,
        rows = listOf(
            WelcomeFeatureRow(R.string.welcome_value_feature_local_ocr),
            WelcomeFeatureRow(R.string.welcome_value_feature_smart),
            WelcomeFeatureRow(R.string.welcome_value_feature_folders_search)
        )
    ),
    WelcomeFeatureSection(
        titleRes = R.string.welcome_value_section_privacy,
        rows = listOf(
            WelcomeFeatureRow(R.string.welcome_value_feature_local_processing),
            WelcomeFeatureRow(R.string.welcome_value_feature_encrypted_storage),
            WelcomeFeatureRow(R.string.welcome_value_feature_app_lock),
            WelcomeFeatureRow(R.string.welcome_value_feature_backup_restore)
        )
    ),
    WelcomeFeatureSection(
        titleRes = R.string.welcome_value_section_limit,
        rows = listOf(
            WelcomeFeatureRow(
                labelRes = R.string.welcome_value_feature_saved_documents,
                freeRes = R.string.welcome_value_limit_free,
                proRes = R.string.welcome_value_limit_pro,
                freeAvailable = false,
                proAvailable = true
            )
        )
    )
)
