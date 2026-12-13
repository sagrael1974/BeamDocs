package com.rafaelpaula.beamdocs.documents.ui.postscan.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import com.rafaelpaula.beamdocs.core.ui.theme.BeamColors
import com.rafaelpaula.beamdocs.core.ui.theme.BeamReviewMetrics

/**
 * The band under the post-scan review's actions (`postscan-b-screen`, board row 9, B5): the page
 * `background` under a 1 px `divider` line, padding 14 above and 20 below; the system navigation
 * inset stays below it, in the screen's own padding. The live review and the handoff curtain both
 * draw their actions in this one frame, so the two have the same geometry. In the two-pane low
 * window the band has no [divider] line: the buttons sit on the page background as on the board
 * `B-PostScan-Niskie-B` (Rafael 2026-12-13: „Bez linii”).
 */
@Composable
internal fun PostScanSaveBarFrame(
    horizontalPadding: Dp,
    divider: Boolean,
    content: @Composable () -> Unit
) {
    val palette = BeamColors.current
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .testTag(PostScanReviewTestTags.SaveBar)
            .background(palette.bg)
            .then(
                if (divider) {
                    Modifier.drawBehind {
                        // One device pixel, on the band's top edge.
                        drawLine(
                            color = palette.divider,
                            start = Offset(0f, DIVIDER_PX / 2),
                            end = Offset(size.width, DIVIDER_PX / 2),
                            strokeWidth = DIVIDER_PX
                        )
                    }
                } else {
                    Modifier
                }
            )
            .padding(
                start = horizontalPadding,
                end = horizontalPadding,
                top = BeamReviewMetrics.barPaddingTop,
                bottom = BeamReviewMetrics.barPaddingBottom
            )
    ) {
        content()
    }
}

private const val DIVIDER_PX = 1f
