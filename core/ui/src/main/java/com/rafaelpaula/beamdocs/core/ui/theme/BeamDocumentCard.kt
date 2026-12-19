package com.rafaelpaula.beamdocs.core.ui.theme

import androidx.compose.ui.unit.dp

/**
 * The sizes of the Redesign B document card (S3-B2b): the container, the 48x58 tray with its page
 * preview, the row-end marker and the selected check. Minimums are heights a card may grow past.
 * Roles come from `BeamColors.current`; nothing here is a colour.
 */
object BeamDocumentCard {
    /** Tray 58 + 2 x 10 padding: independent of the Quiet Professional row minimum (96 dp). */
    val minHeight = 78.dp

    /** Space between two cards of one group, where the Quiet Professional row draws its hairline. */
    val gap = 8.dp

    /** `document-row` token of `docs/design.md`. */
    val radius = 24.dp

    val paddingStart = 10.dp
    val paddingTop = 10.dp
    val paddingBottom = 10.dp
    val paddingEnd = 6.dp

    val trayWidth = 48.dp
    val trayHeight = 58.dp
    val trayRadius = 12.dp

    /** The page preview inside the tray: bottom-centred, cropped, top corners rounded. */
    val pageWidth = 40.dp
    val pageHeight = 52.dp
    val pageTopRadius = 8.dp

    /** Between the tray and the text column. */
    val textGap = 14.dp

    /** The favorite star at the row end, and the space between it and the menu. */
    val star = 22.dp
    val starGap = 2.dp

    /** The selected check at the tray's bottom end. */
    val check = 20.dp
    val checkInset = 2.dp

    /**
     * The folder badge in the meta line (S3-B3a1): the folder name in its tone, one line. The page
     * count follows it after [badgeGap], with no separator dot.
     */
    val badgePaddingHorizontal = 10.dp
    val badgePaddingVertical = 3.dp
    val badgeRadius = 10.dp
    val badgeGap = 8.dp

    /**
     * A Search match on the card (szukaj-b P5): the rounded fill behind matched characters of the
     * name and of the recognised-text line, and the text icon that starts that line.
     */
    val matchHighlightRadius = 4.dp
    val matchHighlightInset = 2.dp
    val textMatchIcon = 14.dp
    val textMatchIconGap = 8.dp
}
