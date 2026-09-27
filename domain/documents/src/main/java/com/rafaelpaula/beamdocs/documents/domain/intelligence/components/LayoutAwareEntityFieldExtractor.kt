package com.rafaelpaula.beamdocs.documents.domain.intelligence.components

import com.rafaelpaula.beamdocs.documents.domain.intelligence.OcrDocumentText
import com.rafaelpaula.beamdocs.documents.domain.intelligence.OcrTextLine
import com.rafaelpaula.beamdocs.documents.domain.naming.FieldCandidate
import com.rafaelpaula.beamdocs.documents.domain.naming.PrivacySafetyBand
import com.rafaelpaula.beamdocs.documents.domain.naming.PrivacySafetyEvaluator
import com.rafaelpaula.beamdocs.documents.domain.naming.SemanticConfidenceBand
import com.rafaelpaula.beamdocs.documents.domain.naming.SemanticConfidenceScore
import com.rafaelpaula.beamdocs.documents.domain.naming.extractors.AmountFieldExtractor
import com.rafaelpaula.beamdocs.documents.domain.naming.extractors.DocumentDateFieldExtractor
import com.rafaelpaula.beamdocs.documents.domain.naming.extractors.DocumentNumberFieldExtractor
import com.rafaelpaula.beamdocs.documents.domain.naming.extractors.IssuerFieldExtractor
import javax.inject.Inject

/**
 * Bounded adapter between layout-aware naming candidates and legacy entity values.
 *
 * The naming extractors remain the single source for candidate privacy and semantic metadata.
 * This adapter only adopts high-confidence, privacy-safe candidates; legacy extractors remain
 * the fallback for sparse, low-quality or non-layout OCR.
 */
class LayoutAwareEntityFieldExtractor @Inject constructor(
    privacySafetyEvaluator: PrivacySafetyEvaluator
) {
    constructor() : this(PrivacySafetyEvaluator())

    private val issuerExtractor = IssuerFieldExtractor(privacySafetyEvaluator)
    private val dateExtractor = DocumentDateFieldExtractor()
    private val documentNumberExtractor = DocumentNumberFieldExtractor(privacySafetyEvaluator)
    private val amountExtractor = AmountFieldExtractor(privacySafetyEvaluator)

    fun extract(text: OcrDocumentText): LayoutAwareEntityFields {
        val boundedText = text.withLayoutCandidateBudget()
        val issuer = issuerExtractor.extract(boundedText).selectable()
        return LayoutAwareEntityFields(
            issuer = issuer?.value,
            issuerConfidence = issuer?.semanticConfidence,
            date = dateExtractor.extract(boundedText).takeIfSelectable(),
            documentNumber = documentNumberExtractor.extract(boundedText).takeIfSelectable(),
            // Amounts are deliberately retained as LOW-privacy evidence only. They are never
            // eligible for a Smart Name and DocumentNameGenerator suppresses them by policy.
            amount = amountExtractor.extract(boundedText)?.value
        )
    }

    private fun FieldCandidate<String>?.takeIfSelectable(): String? = selectable()?.value

    private fun FieldCandidate<String>?.selectable(): FieldCandidate<String>? =
        this
            ?.takeIf { it.privacySafety.band == PrivacySafetyBand.HIGH }
            ?.takeIf { it.semanticConfidence.band == SemanticConfidenceBand.HIGH }

    private fun OcrDocumentText.withLayoutCandidateBudget(): OcrDocumentText {
        val permittedPages = linkedSetOf<Int>()
        val linesPerPage = mutableMapOf<Int, Int>()
        val boundedLines = ArrayList<OcrTextLine>(MAX_PAGES * MAX_LINES_PER_PAGE)

        // Canonical OCR reading order is page-major. Stop as soon as the first
        // three pages are complete instead of scanning every line of a long PDF.
        for (line in lines) {
            val pageIndex = line.pageIndex ?: FIRST_PAGE_INDEX
            if (pageIndex !in permittedPages) {
                if (permittedPages.size == MAX_PAGES) break
                permittedPages += pageIndex
            }

            val acceptedLineCount = linesPerPage.getOrDefault(pageIndex, 0)
            if (acceptedLineCount < MAX_LINES_PER_PAGE) {
                boundedLines += line
                linesPerPage[pageIndex] = acceptedLineCount + 1
            }

            val allPermittedPagesFull = permittedPages.size == MAX_PAGES &&
                permittedPages.all { linesPerPage.getOrDefault(it, 0) >= MAX_LINES_PER_PAGE }
            if ((line.pageIndex == null && linesPerPage.getValue(FIRST_PAGE_INDEX) >= MAX_LINES_PER_PAGE) ||
                allPermittedPagesFull
            ) {
                break
            }
        }
        return copy(lines = boundedLines)
    }

    private companion object {
        const val FIRST_PAGE_INDEX = 0
        const val MAX_PAGES = 3
        const val MAX_LINES_PER_PAGE = 40
    }
}

data class LayoutAwareEntityFields(
    val issuer: String?,
    val issuerConfidence: SemanticConfidenceScore? = null,
    val date: String?,
    val documentNumber: String?,
    val amount: String?
)
