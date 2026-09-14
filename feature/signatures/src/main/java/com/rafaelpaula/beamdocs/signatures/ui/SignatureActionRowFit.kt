package com.rafaelpaula.beamdocs.signatures.ui

import androidx.compose.ui.unit.Dp
import com.rafaelpaula.beamdocs.core.ui.layout.beamLabelAvailableWidth
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi

/** Cancel takes one share of the row and Save two: Save is the primary action. */
internal const val SignatureCancelActionWeight = 1
internal const val SignatureSaveActionWeight = 2

/** The gap between Cancel and Save when they share a row. */
internal val SignatureActionRowGap = BeamUi.space8

/** Material's horizontal content padding for both Button and OutlinedButton. */
internal val SignatureActionLabelPadding = BeamUi.space24

/**
 * Cancel and Save share one row only while each label fits its own share on one
 * line. A label that wraps inside its button - "Abbrech/en" in the column beside a
 * landscape page, or on a 360 dp phone - is the failure this prevents: the actions
 * stack instead, the way PostScan's Save and Discard do. The room each label gets
 * comes from the shared [beamLabelAvailableWidth], so the padding arithmetic is not
 * repeated here.
 *
 * [saveContentWidth] is Save's whole content - its icon, the gap and the label.
 */
internal fun signatureActionsFitOneRow(
    rowWidth: Dp,
    cancelLabelWidth: Dp,
    saveContentWidth: Dp
): Boolean {
    val shares = SignatureCancelActionWeight + SignatureSaveActionWeight
    val sharedWidth = rowWidth - SignatureActionRowGap
    val cancelRoom = beamLabelAvailableWidth(
        barInnerWidth = sharedWidth * SignatureCancelActionWeight,
        columnCount = shares,
        itemHorizontalPadding = SignatureActionLabelPadding
    )
    val saveRoom = beamLabelAvailableWidth(
        barInnerWidth = sharedWidth * SignatureSaveActionWeight,
        columnCount = shares,
        itemHorizontalPadding = SignatureActionLabelPadding
    )
    return cancelLabelWidth <= cancelRoom && saveContentWidth <= saveRoom
}
