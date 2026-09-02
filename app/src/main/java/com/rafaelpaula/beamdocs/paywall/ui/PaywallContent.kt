package com.rafaelpaula.beamdocs.paywall.ui

import androidx.annotation.StringRes
import androidx.compose.ui.graphics.vector.ImageVector
import com.rafaelpaula.beamdocs.R
import com.rafaelpaula.beamdocs.core.ui.R as CoreUiR
import com.rafaelpaula.beamdocs.core.ui.icons.BeamIcons
import com.rafaelpaula.beamdocs.paywall.PaywallSource

internal data class PaywallContent(
    @StringRes val contextLabelRes: Int,
    @StringRes val titleRes: Int,
    @StringRes val bodyRes: Int,
    @StringRes val ctaRes: Int,
    val benefits: List<PaywallBenefit>
)

internal data class PaywallBenefit(
    val kind: PaywallBenefitKind,
    @StringRes val titleRes: Int,
    @StringRes val bodyRes: Int
)

internal enum class PaywallBenefitKind(val icon: ImageVector) {
    Capacity(BeamIcons.PdfDocument),
    Privacy(BeamIcons.Success)
}

internal fun paywallContentFor(source: String): PaywallContent {
    val capacityBenefits = listOf(
        PaywallBenefit(
            PaywallBenefitKind.Capacity,
            R.string.paywall_value_unlimited_documents,
            R.string.paywall_value_unlimited_documents_body
        ),
        PaywallBenefit(
            PaywallBenefitKind.Privacy,
            R.string.paywall_value_existing_documents,
            R.string.paywall_value_existing_documents_body
        ),
        PaywallBenefit(
            PaywallBenefitKind.Privacy,
            CoreUiR.string.paywall_value_local_private,
            CoreUiR.string.paywall_value_local_private_body
        )
    )

    return when (source) {
        PaywallSource.DOCUMENT_LIMIT -> capacityPaywallContent(capacityBenefits)
        else -> capacityPaywallContent(capacityBenefits)
    }
}

private fun capacityPaywallContent(benefits: List<PaywallBenefit>) = PaywallContent(
    contextLabelRes = R.string.paywall_context_document_limit,
    titleRes = R.string.paywall_title_document_limit,
    bodyRes = R.string.paywall_body_document_limit,
    ctaRes = R.string.paywall_cta_unlock_unlimited_documents,
    benefits = benefits
)
