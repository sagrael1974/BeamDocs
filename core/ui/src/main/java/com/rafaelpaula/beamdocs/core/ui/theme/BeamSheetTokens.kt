package com.rafaelpaula.beamdocs.core.ui.theme

import androidx.compose.ui.unit.dp

/**
 * The rows and buttons of the bottom sheets in Redesign B (boards B-Akcje, B-Przenies and
 * B-Przypomnienie). The sheet's fill is [BeamDialogTokens.container]. Minimums are heights a part may
 * grow past with its text, never fixed heights.
 */
object BeamSheetTokens {
    /** From the sheet's side to its title, its text and an action row's icon. */
    val contentInset = BeamUi.space24

    /** From the sheet's side to a row or tile that has a shape of its own. */
    val shapeInset = BeamUi.space12

    val titlePaddingTop = BeamUi.space4
    val titlePaddingBottom = BeamUi.space10
    val dividerPaddingVertical = BeamUi.space6

    val actionMinHeight = BeamUi.listRowMinHeight
    val actionIcon = 22.dp

    /** From an icon or square to the label beside it. */
    val rowGap = BeamUi.space16

    /** Keeps a label that wraps off the row's edge; one line still fits the minimum. */
    val rowPaddingVertical = BeamUi.space8

    val folderRowMinHeight = 60.dp
    val folderRowRadius = BeamRadius.xl
    val folderGlyph = 19.dp

    /** The square a row or tile starts with, and its icon. */
    val iconTile = 40.dp
    val iconTileRadius = BeamRadius.md
    val iconTileIcon = 22.dp

    /** The reminder sheet's content; with the handle above it the board draws 760 dp. */
    val reminderMaxHeight = 724.dp
    val reminderTileInset = BeamUi.space16
    val reminderTileMinHeight = 64.dp
    val reminderTileRadius = BeamRadius.xl
    val reminderTilePadding = 14.dp
    val reminderTileGap = BeamUi.space8
    val reminderOptionMinHeight = 52.dp

    /** The radio's own 48 dp target already holds space around the circle, which stands at [contentInset]. */
    val reminderOptionInset = BeamUi.space10

    val reminderButtonMinHeight = 56.dp
    val reminderButtonGap = BeamUi.space10
    val reminderButtonsPaddingTop = 14.dp
    val reminderSavePadding = BeamUi.space24
}
