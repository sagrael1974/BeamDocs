package com.rafaelpaula.beamdocs.core.ui.theme

import androidx.compose.ui.unit.dp

/**
 * The failed-OCR marker on a list thumbnail (S3-B2b), shared by the Redesign B tray and the Quiet
 * Professional square: a small neutral circle at the thumbnail's top start. Roles come from
 * `BeamColors.current`; nothing here is a colour.
 */
object BeamThumbnailMarker {
    val size = 14.dp
    val glyph = 10.dp

    /** Distance from the Redesign B tray's top and start edges. */
    val trayInset = 2.dp
}
