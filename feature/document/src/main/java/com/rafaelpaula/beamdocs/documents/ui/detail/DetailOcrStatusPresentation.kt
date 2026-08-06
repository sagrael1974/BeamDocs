package com.rafaelpaula.beamdocs.documents.ui.detail

import androidx.compose.ui.graphics.Color
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.theme.BeamPalette
import com.rafaelpaula.beamdocs.documents.domain.model.OcrStatus

/**
 * The inline OCR chip carries one icon for every status, so the non-colour
 * channel is the localized label — one string per status. Colour and label are
 * pinned together by `DetailOcrStatusPresentationTest`.
 */
internal fun detailOcrPreviewCompactLabel(status: OcrStatus): Int = when (status) {
    OcrStatus.DONE -> R.string.detail_meta_text_detected
    OcrStatus.PENDING,
    OcrStatus.PROCESSING -> R.string.detail_meta_ocr_running
    OcrStatus.FAILED -> R.string.detail_meta_ocr_failed
    OcrStatus.NO_TEXT,
    OcrStatus.NONE -> R.string.detail_meta_no_text
}

internal fun detailOcrPreviewColor(status: OcrStatus, palette: BeamPalette): Color = when (status) {
    OcrStatus.DONE -> palette.secondary
    OcrStatus.PENDING,
    OcrStatus.PROCESSING -> palette.secondary
    OcrStatus.FAILED -> palette.danger
    OcrStatus.NO_TEXT,
    OcrStatus.NONE -> palette.textSub
}
