package com.rafaelpaula.beamdocs.documents.ui.list.home

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import com.rafaelpaula.beamdocs.core.ui.theme.BeamEdgeFade
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi

/**
 * How strongly the top edge fade covers the Start list: none while the header rests at the top,
 * growing as the header scrolls out, full once it has left. The header dissolves into the fade
 * instead of the fade appearing over it in one step.
 */
internal fun homeTopEdgeFadeAlpha(
    firstVisibleItemIndex: Int,
    firstVisibleItemScrollOffset: Int,
    headerHeightPx: Int
): Float = when {
    firstVisibleItemIndex > 0 -> 1f
    headerHeightPx <= 0 -> 0f
    else -> (firstVisibleItemScrollOffset.toFloat() / headerHeightPx).coerceIn(0f, 1f)
}

/**
 * Covers the rows of the scrolled Start list that pass under the pinned Import/Search actions,
 * so the list no longer ends in a hard cut under the status bar and no card or its menu shows
 * beside the actions. Opaque across the header row, then [BeamEdgeFade] over
 * [BeamUi.topLevelTopEdgeFadeBelow]. It only draws; the pinned actions are drawn after the list.
 */
internal fun Modifier.homeTopEdgeFade(listState: LazyListState, color: Color): Modifier =
    drawWithCache {
        val opaqueY = BeamUi.topLevelHeaderMinHeight.toPx()
        val clearY = opaqueY + BeamUi.topLevelTopEdgeFadeBelow.toPx()
        val brush = BeamEdgeFade.brush(color, clearY = clearY, opaqueY = opaqueY)
        onDrawWithContent {
            drawContent()
            val alpha = homeTopEdgeFadeAlpha(
                firstVisibleItemIndex = listState.firstVisibleItemIndex,
                firstVisibleItemScrollOffset = listState.firstVisibleItemScrollOffset,
                headerHeightPx = listState.layoutInfo.visibleItemsInfo
                    .firstOrNull { it.index == 0 }?.size ?: 0
            )
            if (alpha > 0f) {
                drawRect(
                    brush = brush,
                    topLeft = Offset.Zero,
                    size = Size(size.width, clearY.coerceAtMost(size.height)),
                    alpha = alpha
                )
            }
        }
    }
