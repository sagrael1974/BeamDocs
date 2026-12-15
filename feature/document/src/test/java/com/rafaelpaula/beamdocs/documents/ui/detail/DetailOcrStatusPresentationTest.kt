package com.rafaelpaula.beamdocs.documents.ui.detail

import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.theme.BeamColors
import com.rafaelpaula.beamdocs.documents.domain.ocr.OcrStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

/**
 * The OCR row is the only place the detail screen states OCR status, so every
 * status needs both its circle roles and its own localized label — colour alone
 * is not an accessible signal. The rendered B colours are checked on the device
 * (`DetailOcrRowInstrumentedTest`).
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
    fun `every status maps to its circle roles`() {
        palette.let { colors ->
            val ready = DetailOcrCircleColors(colors.primaryCont, colors.onPrimaryCont)
            val expected = mapOf(
                OcrStatus.DONE to ready,
                OcrStatus.PENDING to ready,
                OcrStatus.PROCESSING to ready,
                OcrStatus.FAILED to DetailOcrCircleColors(colors.errorCont, colors.onErrorCont),
                OcrStatus.NO_TEXT to DetailOcrCircleColors(colors.surfaceRaised, colors.textSub),
                OcrStatus.NONE to DetailOcrCircleColors(colors.surfaceRaised, colors.textSub)
            )

            OcrStatus.entries.forEach { status ->
                assertEquals(
                    "Unexpected OCR circle for $status",
                    expected.getValue(status),
                    detailOcrCircleColors(status, colors)
                )
            }
        }
    }

    @Test
    fun `colour never carries a distinction the label lacks`() {
        val statuses = OcrStatus.entries
        statuses.forEach { first ->
            statuses.forEach { second ->
                if (detailOcrCircleColors(first, palette) != detailOcrCircleColors(second, palette)) {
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
