package com.rafaelpaula.beamdocs.signatures.policy

/**
 * Which pages the OCR signature-field scan should look at, and in what order.
 * Signature lines sit at the end of a document, so we scan last-page-first and
 * cap the work — ML Kit text recognition is not free.
 *
 * - `pageCount <= 3`: every page (still last-first).
 * - `pageCount > 3`: the last 3 pages.
 * - Never more than [MAX_SCAN_PAGES] pages per session.
 */
object SignatureFieldScanPolicy {
    const val MAX_SCAN_PAGES = 3

    fun pagesToScan(pageCount: Int): List<Int> {
        if (pageCount <= 0) return emptyList()
        val firstToScan = if (pageCount <= MAX_SCAN_PAGES) 0 else pageCount - MAX_SCAN_PAGES
        return (pageCount - 1 downTo firstToScan).toList()
    }
}
