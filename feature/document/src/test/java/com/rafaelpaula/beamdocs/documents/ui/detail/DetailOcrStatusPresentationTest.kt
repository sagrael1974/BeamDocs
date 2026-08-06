package com.rafaelpaula.beamdocs.documents.ui.detail

import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.theme.BeamColors
import com.rafaelpaula.beamdocs.documents.domain.model.OcrStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

/**
 * The inline OCR chip is the only place the detail screen states OCR status, so
 * every status needs both an approved semantic colour and its own localized
 * label — colour alone is not an accessible signal.
 */
class DetailOcrStatusPresentationTest {

    private val palette = BeamColors.onPaper

    @Test
    fun `every status maps to its label`() {
        val expected = mapOf(
            OcrStatus.DONE to R.string.detail_meta_text_detected,
            OcrStatus.PENDING to R.string.detail_meta_ocr_running,
            OcrStatus.PROCESSING to R.string.detail_meta_ocr_running,
            OcrStatus.FAILED to R.string.detail_meta_ocr_failed,
            OcrStatus.NO_TEXT to R.string.detail_meta_no_text,
            OcrStatus.NONE to R.string.detail_meta_no_text
        )

        OcrStatus.entries.forEach { status ->
            assertEquals(
                "Unexpected OCR label for $status",
                expected.getValue(status),
                detailOcrPreviewCompactLabel(status)
            )
        }
    }

    @Test
    fun `every status maps to its semantic colour`() {
        val expected = mapOf(
            OcrStatus.DONE to palette.secondary,
            OcrStatus.PENDING to palette.secondary,
            OcrStatus.PROCESSING to palette.secondary,
            OcrStatus.FAILED to palette.danger,
            OcrStatus.NO_TEXT to palette.textSub,
            OcrStatus.NONE to palette.textSub
        )

        OcrStatus.entries.forEach { status ->
            assertEquals(
                "Unexpected OCR colour for $status",
                expected.getValue(status),
                detailOcrPreviewColor(status, palette)
            )
        }
    }

    @Test
    fun `colour never carries a distinction the label lacks`() {
        val statuses = OcrStatus.entries
        statuses.forEach { first ->
            statuses.forEach { second ->
                if (detailOcrPreviewColor(first, palette) != detailOcrPreviewColor(second, palette)) {
                    assertNotEquals(
                        "$first and $second differ in colour, so they must differ in label too",
                        detailOcrPreviewCompactLabel(first),
                        detailOcrPreviewCompactLabel(second)
                    )
                }
            }
        }
    }
}
