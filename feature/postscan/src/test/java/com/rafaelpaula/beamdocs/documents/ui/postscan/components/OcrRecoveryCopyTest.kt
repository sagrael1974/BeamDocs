package com.rafaelpaula.beamdocs.documents.ui.postscan.components

import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.documents.domain.model.OcrStatus
import org.junit.Assert.assertEquals
import org.junit.Test

class OcrRecoveryCopyTest {

    @Test
    fun `failed OCR without readable text shows hard failure copy`() {
        val copy = ocrRecoveryCopy(
            status = OcrStatus.FAILED,
            hasReadableText = false
        )

        assertEquals(R.string.ocr_recovery_failed_title, copy.titleRes)
        assertEquals(R.string.ocr_recovery_failed_body, copy.bodyRes)
    }

    @Test
    fun `failed OCR with readable text shows partial OCR copy`() {
        val copy = ocrRecoveryCopy(
            status = OcrStatus.FAILED,
            hasReadableText = true
        )

        assertEquals(R.string.ocr_recovery_partial_title, copy.titleRes)
        assertEquals(R.string.ocr_recovery_partial_body, copy.bodyRes)
    }

    @Test
    fun `no text status keeps no text copy even if stale text exists`() {
        val copy = ocrRecoveryCopy(
            status = OcrStatus.NO_TEXT,
            hasReadableText = true
        )

        assertEquals(R.string.ocr_recovery_no_text_title, copy.titleRes)
        assertEquals(R.string.ocr_recovery_no_text_body, copy.bodyRes)
    }
}
