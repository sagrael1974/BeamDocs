package com.rafaelpaula.beamdocs.documents.ui.postscan.components

import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.documents.domain.ocr.OcrStatus
import com.rafaelpaula.beamdocs.documents.domain.model.SOURCE_TYPE_IMPORT
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentDetailUiModel
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentDetailUiState
import com.rafaelpaula.beamdocs.documents.ui.postscan.reviewSource
import org.junit.Assert.assertEquals
import org.junit.Test

/** P2-AC10: the review's title by source (scope R5, B9), decided by [postScanTitleRes] alone. */
class PostScanTitleResTest {

    @Test
    fun aScanReadsTheScanTitle() {
        assertEquals(R.string.post_scan_review_scan_title, postScanTitleRes(PostScanReviewSource.Scan))
    }

    @Test
    fun anImportKeepsTheDocumentTitle() {
        assertEquals(R.string.post_scan_review_short_title, postScanTitleRes(PostScanReviewSource.Import))
    }

    @Test
    fun anUnknownSourceReadsTheNeutralTitle() {
        assertEquals(R.string.post_scan_review_short_title, postScanTitleRes(PostScanReviewSource.Unknown))
    }

    @Test
    fun theLiveReviewKnowsItsSourceOnlyOnceTheDocumentLoaded() {
        assertEquals(PostScanReviewSource.Unknown, DocumentDetailUiState.Loading.reviewSource())
        assertEquals(PostScanReviewSource.Unknown, DocumentDetailUiState.FileNotFound.reviewSource())
        assertEquals(PostScanReviewSource.Import, DocumentDetailUiState.Success(document(SOURCE_TYPE_IMPORT)).reviewSource())
        assertEquals(PostScanReviewSource.Scan, DocumentDetailUiState.Success(document("scan")).reviewSource())
    }

    private fun document(sourceType: String) = DocumentDetailUiModel(
        id = 7L, fileName = "scan-1.pdf", displayName = "Scan 1", pageCount = 2, formattedDate = "",
        thumbnailUri = null, fileUri = "", extractedText = null, sourceType = sourceType, ocrStatus = OcrStatus.DONE
    )
}
