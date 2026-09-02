package com.rafaelpaula.beamdocs.paywall.ui

import com.rafaelpaula.beamdocs.R
import com.rafaelpaula.beamdocs.core.ui.R as CoreUiR
import com.rafaelpaula.beamdocs.paywall.PaywallSource
import org.junit.Assert.assertEquals
import org.junit.Test

class PaywallContentTest {

    @Test
    fun `document limit content preserves the existing capacity upgrade promise`() {
        val content = paywallContentFor(PaywallSource.DOCUMENT_LIMIT)

        assertEquals(R.string.paywall_context_document_limit, content.contextLabelRes)
        assertEquals(R.string.paywall_title_document_limit, content.titleRes)
        assertEquals(R.string.paywall_body_document_limit, content.bodyRes)
        assertEquals(R.string.paywall_cta_unlock_unlimited_documents, content.ctaRes)
        assertEquals(
            listOf(
                R.string.paywall_value_unlimited_documents,
                R.string.paywall_value_existing_documents,
                CoreUiR.string.paywall_value_local_private
            ),
            content.benefits.map(PaywallBenefit::titleRes)
        )
    }

    @Test
    fun `unknown source retains the existing document limit fallback`() {
        assertEquals(
            paywallContentFor(PaywallSource.DOCUMENT_LIMIT),
            paywallContentFor(PaywallSource.UNKNOWN)
        )
    }
}
