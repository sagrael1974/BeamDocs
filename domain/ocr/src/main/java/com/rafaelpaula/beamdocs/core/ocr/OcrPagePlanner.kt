package com.rafaelpaula.beamdocs.core.ocr

/**
 * Turns per-page source triage into the work extraction does. Pages that need bitmap OCR claim
 * slots of the budget in document order; once the budget is spent, later pages are skipped.
 * Native pages never use a slot, and a claimed page keeps its slot whether its recognition finds
 * text, finds nothing or fails - internal retries of that page stay inside the same slot.
 */
object OcrPagePlanner {

    fun plan(
        report: OcrSourceTriageReport,
        pageCount: Int,
        bitmapOcrBudget: Int
    ): List<OcrPlannedPage> {
        require(bitmapOcrBudget >= 0) { "bitmapOcrBudget must not be negative" }
        val decisions = report.pageDecisions.associateBy { it.pageIndex }
        var claimedSlots = 0
        return (0 until pageCount).map { pageIndex ->
            val decision = decisions[pageIndex]
            val route = when {
                decision?.selectedSource == OcrExtractionSource.NATIVE_PDF_TEXT -> OcrPageRoute.NATIVE_TEXT
                claimedSlots < bitmapOcrBudget -> {
                    claimedSlots++
                    OcrPageRoute.BITMAP_OCR
                }
                else -> OcrPageRoute.SKIPPED_BY_BUDGET
            }
            OcrPlannedPage(
                pageIndex = pageIndex,
                route = route,
                replacesEncodingSuspectText =
                    decision?.reason == OcrSourceFallbackReason.NATIVE_TEXT_ENCODING_SUSPECT
            )
        }
    }
}

data class OcrPlannedPage(
    val pageIndex: Int,
    val route: OcrPageRoute,
    /** The page's native text was rejected as suspect encoding; its OCR candidate must be validated. */
    val replacesEncodingSuspectText: Boolean = false
)

enum class OcrPageRoute {
    NATIVE_TEXT,
    BITMAP_OCR,
    SKIPPED_BY_BUDGET
}
