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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import com.rafaelpaula.beamdocs.core.ocr.OcrExtractionCoverage
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.icons.BeamIcons
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi

/**
 * The pages recognized text is missing, as 1-based page runs ready to show. Built only from the
 * coverage an artifact recorded: unknown coverage (artifacts older than canonical layout version
 * 2) and complete coverage both show nothing, so the viewer never claims more than it knows.
 */
data class OcrCoverageNotice(
    val failedPages: List<IntRange>,
    val skippedPages: List<IntRange>
) {
    companion object {
        fun from(coverage: OcrExtractionCoverage?): OcrCoverageNotice? {
            if (coverage == null || coverage.isComplete) return null
            return OcrCoverageNotice(
                failedPages = displayPageRuns(coverage.failedPageIndices),
                skippedPages = displayPageRuns(coverage.skippedPageIndices)
            )
        }
    }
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
