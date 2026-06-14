package com.rafaelpaula.beamdocs.scanner.ui

import androidx.annotation.StringRes
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.paywall.PaywallSource

sealed interface ScanError {
    data object NoStorage : ScanError
    data object ProLimitReached : ScanError
    data object FreePageLimitReached : ScanError
    data object ScannerUnavailable : ScanError
    data object SaveFailed : ScanError
    data object ScanFailed : ScanError
    data object PdfUnreadable : ScanError
    data object PdfTooLarge : ScanError
    data object PdfTooManyPages : ScanError
}

@StringRes
fun ScanError.toMessageRes(): Int {
    return when (this) {
        ScanError.NoStorage -> R.string.error_no_storage
        ScanError.ProLimitReached -> R.string.error_pro_limit_reached
        ScanError.FreePageLimitReached -> R.string.error_free_page_limit_reached
        ScanError.ScannerUnavailable -> R.string.error_scanner_unavailable
        ScanError.SaveFailed -> R.string.error_save_failed
        ScanError.ScanFailed -> R.string.error_scan_failed
        ScanError.PdfUnreadable -> R.string.error_pdf_unreadable
        ScanError.PdfTooLarge -> R.string.error_pdf_too_large
        ScanError.PdfTooManyPages -> R.string.error_pdf_too_many_pages
    }
}

@StringRes
fun ScanError.toActionRes(): Int? {
    return when (this) {
        ScanError.FreePageLimitReached -> R.string.upsell_snackbar_action
        else -> null
    }
}

fun ScanError.toPaywallSource(): String? {
    return when (this) {
        ScanError.FreePageLimitReached -> PaywallSource.SCAN_PAGE_LIMIT
        else -> null
    }
}
