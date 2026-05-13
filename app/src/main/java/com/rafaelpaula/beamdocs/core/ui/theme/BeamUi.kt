package com.rafaelpaula.beamdocs.core.ui.theme

import androidx.compose.ui.unit.dp

/**
 * Layout and shape tokens for BeamDocs UI. Baseline described in
 * `BeamDocs_Project_Memory.md` (8dp grid, M3 surfaces). Use in new code and when
 * touching existing composables; migrating the whole app is incremental.
 */
object BeamUi {
    val iconSm = 16.dp
    val iconMd = 20.dp
    val iconLg = 24.dp

    val minTouchTarget = 48.dp

    val screenPaddingHorizontal = 16.dp
    val sectionSpacing = 24.dp
    val sectionSpacingLoose = 32.dp

    val cardRadius = 18.dp
    val cardRadiusSm = 16.dp
    val cardPadding = 14.dp

    val buttonHeight = 52.dp
    val buttonRadius = 14.dp

    val inputHeight = 56.dp
    val inputRadius = 14.dp

    val sheetTopRadius = 24.dp

    val pillRadius = 18.dp
}
