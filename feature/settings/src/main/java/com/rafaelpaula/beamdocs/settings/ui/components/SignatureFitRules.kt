package com.rafaelpaula.beamdocs.settings.ui.components

import androidx.compose.ui.unit.Dp
import com.rafaelpaula.beamdocs.core.ui.theme.BeamSubpage
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi

// Where the parts of the signature screen and its source sheet stand side by side (Options in B, P3).
// Every rule reads label widths measured in the shown language and font scale, never a locale or a scale.

/** The padding at each end of a signature button, and between a source tile's label and its edge. */
internal val SignatureButtonPadding: Dp = BeamUi.space24
internal val SignatureTilePadding: Dp = BeamUi.space8

/** Whether "replace" and "delete", each an icon and its label on one line, stand side by side in [available]. */
internal fun signatureActionsFitSideBySide(replaceLabel: Dp, deleteLabel: Dp, available: Dp): Boolean {
    val icons = (BeamUi.iconMd + BeamUi.space8) * 2
    return buttonWidth(replaceLabel) + buttonWidth(deleteLabel) + icons + BeamUi.space10 <= available
}

/**
 * Whether "add" stands at the end of the empty card's row in [available]: its label on one line and
 * the longest word of the description, [longestWord], whole between the icon disc and the button.
 */
internal fun signatureAddFitsBeside(longestWord: Dp, addLabel: Dp, available: Dp): Boolean =
    BeamUi.settingsRowIconDisc + BeamSubpage.signatureContentGap * 2 + longestWord + buttonWidth(addLabel) <= available

/** Whether each of [labels] fits on one line inside its tile when equal tiles share [available]. */
internal fun signatureSourceTilesFit(labels: List<Dp>, available: Dp): Boolean {
    val tile = (available - BeamUi.space10 * (labels.size - 1)) / labels.size
    return labels.all { it + SignatureTilePadding * 2 + PixelRounding <= tile }
}

private fun buttonWidth(label: Dp): Dp = label + SignatureButtonPadding * 2 + PixelRounding

/** Each padding, icon and gap is rounded to whole pixels when it is laid out; together less than this. */
private val PixelRounding: Dp = Dp(1f)
