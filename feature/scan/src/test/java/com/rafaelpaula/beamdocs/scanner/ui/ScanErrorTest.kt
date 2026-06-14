package com.rafaelpaula.beamdocs.scanner.ui

import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.paywall.PaywallSource
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ScanErrorTest {
    @Test
    fun `toMessageRes should map free page limit error`() {
        val actualResult = ScanError.FreePageLimitReached.toMessageRes()
        assertEquals(R.string.error_free_page_limit_reached, actualResult)
    }

    @Test
    fun `toActionRes should map free page limit upsell action`() {
        val actualResult = ScanError.FreePageLimitReached.toActionRes()
        assertEquals(R.string.upsell_snackbar_action, actualResult)
    }

    @Test
    fun `toPaywallSource should map free page limit source`() {
        val actualResult = ScanError.FreePageLimitReached.toPaywallSource()
        assertEquals(PaywallSource.SCAN_PAGE_LIMIT, actualResult)
    }

    @Test
    fun `toPaywallSource should return null for non upsell errors`() {
        val actualResult = ScanError.SaveFailed.toPaywallSource()
        assertNull(actualResult)
    }

    @Test
    fun `toMessageRes should map pdf validation errors`() {
        assertEquals(R.string.error_pdf_unreadable, ScanError.PdfUnreadable.toMessageRes())
        assertEquals(R.string.error_pdf_too_large, ScanError.PdfTooLarge.toMessageRes())
        assertEquals(R.string.error_pdf_too_many_pages, ScanError.PdfTooManyPages.toMessageRes())
    }
}
