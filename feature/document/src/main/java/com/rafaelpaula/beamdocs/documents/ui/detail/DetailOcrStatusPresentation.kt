package com.rafaelpaula.beamdocs.documents.ui.detail

import androidx.compose.ui.graphics.Color
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.theme.BeamPalette
import com.rafaelpaula.beamdocs.documents.domain.ocr.OcrStatus

/**
 * The OCR row carries one icon for every status, so the non-colour channel is the
 * localized label — one string per status. The state circle's colour roles and the
 * label are pinned together by `DetailOcrStatusPresentationTest`.
 */
internal fun detailOcrPreviewCompactLabel(status: OcrStatus): Int = when (status) {
    OcrStatus.DONE -> R.string.detail_meta_text_detected
    OcrStatus.PENDING,
    OcrStatus.PROCESSING -> R.string.detail_meta_ocr_running
    OcrStatus.FAILED -> R.string.detail_meta_ocr_failed
    OcrStatus.NO_TEXT,
    OcrStatus.NONE -> R.string.detail_meta_no_text
}

/** The OCR row's state circle: its fill and the icon on it. */
internal data class DetailOcrCircleColors(val container: Color, val content: Color)

/**
 * Circle roles per state (`podglad-b-screen` row 14, board `B-OCR-Stany`): recognized or
 * running text on `primary-container`, a failure on `error-container`, no text on
 * `surface-variant` (the palette's `surfaceRaised`, which B's Material `surfaceVariant` reads),
 * each with its own content colour.
 */
internal fun detailOcrCircleColors(status: OcrStatus, palette: BeamPalette): DetailOcrCircleColors =
    when (status) {
        OcrStatus.DONE,
        OcrStatus.PENDING,
        OcrStatus.PROCESSING -> DetailOcrCircleColors(palette.primaryCont, palette.onPrimaryCont)
        OcrStatus.FAILED -> DetailOcrCircleColors(palette.errorCont, palette.onErrorCont)
        OcrStatus.NO_TEXT,
        OcrStatus.NONE -> DetailOcrCircleColors(palette.surfaceRaised, palette.textSub)
    }
