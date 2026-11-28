package com.rafaelpaula.beamdocs.documents.ui.contract

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import com.rafaelpaula.beamdocs.core.ocr.OcrExtractionCoverage
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.icons.BeamIcons
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.documents.domain.model.PageLayout
import com.rafaelpaula.beamdocs.documents.domain.repository.CommittedPageLayout

/**
 * The pages recognized text is missing, as 1-based page runs ready to show. Built only from the
 * coverage an artifact recorded: unknown coverage (artifacts older than canonical layout version
 * 2) and complete coverage both show nothing, so the viewer never claims more than it knows.
 *
 * OCR runs on the source pages (P5-a), so the page numbers are the **displayed** numbers of the
 * revision shown (page tools R3c), mapped through [PageLayout.displayIndexOf] only (K3). An
 * unknown order, an index the layout does not hold, or coverage of another page count than the
 * layout gives the title alone with no page lists.
 */
data class OcrCoverageNotice(
    val failedPages: List<IntRange>,
    val skippedPages: List<IntRange>
) {
    companion object {
        fun from(
            coverage: OcrExtractionCoverage?,
            pageLayout: CommittedPageLayout = CommittedPageLayout.Source
        ): OcrCoverageNotice? {
            // Coverage first: absent or complete coverage shows nothing, whatever the layout.
            if (coverage == null || coverage.isComplete) return null
            val failed = coverage.failedPageIndices.toDisplayIndices(coverage.totalPages, pageLayout)
            val skipped = coverage.skippedPageIndices.toDisplayIndices(coverage.totalPages, pageLayout)
            if (failed == null || skipped == null) return TITLE_ONLY
            return OcrCoverageNotice(failedPages = displayPageRuns(failed), skippedPages = displayPageRuns(skipped))
        }

        private val TITLE_ONLY = OcrCoverageNotice(failedPages = emptyList(), skippedPages = emptyList())
    }
}

/**
 * Source page indices as displayed indices, or `null` when the order is not known for all of them:
 * an applied layout maps only coverage recorded for the same number of pages.
 */
private fun List<Int>.toDisplayIndices(coveredPages: Int, pageLayout: CommittedPageLayout): List<Int>? =
    when (pageLayout) {
        CommittedPageLayout.Source -> this
        CommittedPageLayout.Unknown -> null
        is CommittedPageLayout.Applied -> {
            val layout = pageLayout.layout
            val fits = coveredPages == layout.pageCount && all { it in 0 until layout.pageCount }
            if (fits) map(layout::displayIndexOf) else null
        }
    }

/**
 * The notice the panel shows (page tools R3c, variant B of R3C-15). Coverage is paired with the
 * current layout only when it was prepared from the current OCR JSON. While they differ (the plain
 * document before its enrichment, or a re-preparation in flight) the last notice computed from a
 * matching pair stays, so old coverage is never labelled with a new layout.
 */
internal fun chooseOcrCoverageNotice(
    preparedLayoutJson: String?,
    preparedCoverage: OcrExtractionCoverage?,
    currentLayoutJson: String?,
    currentPageLayout: CommittedPageLayout,
    lastMatchingNotice: OcrCoverageNotice?
): OcrCoverageNotice? = if (preparedLayoutJson == currentLayoutJson) {
    OcrCoverageNotice.from(preparedCoverage, currentPageLayout)
} else {
    lastMatchingNotice
}

/**
 * [chooseOcrCoverageNotice] across frames, for the panel: the prepared text's JSON and coverage
 * against the current JSON and layout, remembering the last notice computed from a matching pair.
 */
@Composable
internal fun rememberOcrCoverageNotice(
    preparedLayoutJson: String?,
    preparedCoverage: OcrExtractionCoverage?,
    currentLayoutJson: String?,
    currentPageLayout: CommittedPageLayout
): OcrCoverageNotice? {
    val lastMatchingNotice = remember { arrayOfNulls<OcrCoverageNotice>(1) }
    val notice = chooseOcrCoverageNotice(
        preparedLayoutJson, preparedCoverage, currentLayoutJson, currentPageLayout, lastMatchingNotice[0]
    )
    SideEffect { lastMatchingNotice[0] = notice }
    return notice
}

/** Zero-based page indices as ascending 1-based runs: 2, 6, 7, 8 become 3 and 7..9. */
internal fun displayPageRuns(pageIndices: List<Int>): List<IntRange> {
    val runs = mutableListOf<IntRange>()
    pageIndices.map { it + 1 }.distinct().sorted().forEach { page ->
        val last = runs.lastOrNull()
        if (last != null && last.last + 1 == page) {
            runs[runs.lastIndex] = last.first..page
        } else {
            runs += page..page
        }
    }
    return runs
}

/** "3, 7–9": digits and an en dash, identical in every app language. */
fun List<IntRange>.toPageRunLabel(): String =
    joinToString(separator = ", ") { run ->
        if (run.first == run.last) "${run.first}" else "${run.first}–${run.last}"
    }

@Composable
internal fun OcrCoverageNoticeView(
    notice: OcrCoverageNotice,
    palette: PostScanPalette,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) {},
        horizontalArrangement = Arrangement.spacedBy(BeamUi.space8),
        verticalAlignment = Alignment.Top
    ) {
        Icon(
            imageVector = BeamIcons.Info,
            contentDescription = null,
            tint = palette.textMuted,
            modifier = Modifier.size(BeamUi.iconSm)
        )
        Column(verticalArrangement = Arrangement.spacedBy(BeamUi.space4)) {
            Text(
                text = stringResource(R.string.ocr_coverage_incomplete_title),
                style = MaterialTheme.typography.labelLarge,
                color = palette.text
            )
            if (notice.failedPages.isNotEmpty()) {
                Text(
                    text = stringResource(R.string.ocr_coverage_failed_pages, notice.failedPages.toPageRunLabel()),
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSub
                )
            }
            if (notice.skippedPages.isNotEmpty()) {
                Text(
                    text = stringResource(R.string.ocr_coverage_skipped_pages, notice.skippedPages.toPageRunLabel()),
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSub
                )
            }
        }
    }
}
