package com.rafaelpaula.beamdocs.navigation

import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi

/**
 * Where the bottom shell puts Scan and how its tabs sit (`docs/design.md` -> Large font, step 2
 * slice 2.3a). Measured, in three steps:
 *
 * - [ScanBeside] (A): Scan beside the pill, every label on one line in its tab.
 * - [ScanAbove] (B): when A does not fit, or always from [BeamUi.shellLargeTextFontScale]: Scan
 *   floats above a full-width pill.
 * - [ScanAboveTwoRows] (C): when B does not fit either: as B, the tabs in a 2 x 2 grid.
 */
internal enum class ShellBarVariant { ScanBeside, ScanAbove, ScanAboveTwoRows }

/**
 * The one measurement of the bottom shell: the variant, and from it how far Scan stands above the
 * slot and where lists end. It is taken as if Scan were shown on every tab, so hiding Scan
 * (Settings, the first empty Start, search, selection, Detail) never changes the pill, the slot or
 * the list end.
 */
internal data class ShellBarLayout(val variant: ShellBarVariant) {
    val scanBeside: Boolean get() = variant == ShellBarVariant.ScanBeside

    /** How far Scan stands above the slot: none beside the pill, its size plus the gap above it otherwise. */
    val scanOverhangDp: Float
        get() = if (scanBeside) 0f else BeamUi.shellScanFabSize.value + BeamUi.shellFabAboveBar.value

    /** A top-level list's end padding: what stands above the slot plus the list-end gap. */
    val listEndPaddingDp: Float get() = scanOverhangDp + BeamUi.shellListEndGap.value
}

/**
 * Picks the [ShellBarVariant] for a slot [widthDp] wide (navigation-bar insets excluded) at
 * [fontScale], with every tab label measured at its selected weight and capped size
 * ([labelWidthsDp]). A tab fits when it is at least a touch target wide and every label fits in it
 * on one line; the pill's own padding is taken off first.
 */
internal fun shellBarLayoutFor(widthDp: Float, fontScale: Float, labelWidthsDp: List<Float>): ShellBarLayout {
    val fullPill = widthDp - 2 * BeamUi.shellEdgeMargin.value
    val besidePill = fullPill - BeamUi.shellBarFabGap.value - BeamUi.shellScanFabSize.value
    val variant = when {
        fontScale < BeamUi.shellLargeTextFontScale && tabsFit(besidePill, labelWidthsDp) -> ShellBarVariant.ScanBeside
        tabsFit(fullPill, labelWidthsDp) -> ShellBarVariant.ScanAbove
        else -> ShellBarVariant.ScanAboveTwoRows
    }
    return ShellBarLayout(variant)
}

/** The width of one of four tabs in a pill [pillWidthDp] wide. */
internal fun shellTabWidthDp(pillWidthDp: Float): Float =
    (pillWidthDp - 2 * BeamUi.shellNavBarPadding.value) / bottomDestinations.size

private fun tabsFit(pillWidthDp: Float, labelWidthsDp: List<Float>): Boolean {
    val tab = shellTabWidthDp(pillWidthDp)
    return tab >= BeamUi.minTouchTarget.value && labelWidthsDp.all { it <= tab }
}
