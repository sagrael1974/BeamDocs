package com.rafaelpaula.beamdocs.core.ui.theme

import androidx.compose.ui.unit.dp

/**
 * The sizes of the folder interior (S3-B3c, sheet R2 a): the hero card and the outline sort pill of
 * the heading. Minimums are heights a control may grow past, never fixed heights. Colours come from
 * the folder's tone (`BeamFolderTone`) and `MaterialTheme.colorScheme`; nothing here is a colour.
 * The interior bar's round buttons use [BeamRootControls].
 */
object BeamFolderInterior {
    val heroRadius = 32.dp
    val heroPaddingVertical = 18.dp
    val heroSquircle = 64.dp
    val heroGlyph = 32.dp

    val sortPillRadius = 22.dp
    val sortPillMinHeight = 44.dp
    val sortPillChevron = 14.dp
}
