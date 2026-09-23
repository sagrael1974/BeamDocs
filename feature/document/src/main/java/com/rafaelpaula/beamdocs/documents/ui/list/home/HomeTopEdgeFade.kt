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
 * Mirrors the bottom-shell fade for the scrolled Start list: clear
 * [BeamUi.topLevelTopEdgeFadeBelow] below the pinned Import/Search row and opaque only at the
 * list's top edge, so content stays partly visible beside the actions and dissolves before the
 * status bar instead of ending in a hard cut. It only draws; the actions are drawn after the list.
 */
internal fun Modifier.homeTopEdgeFade(listState: LazyListState, color: Color): Modifier =
    drawWithCache {
        val clearY = (BeamUi.topLevelHeaderMinHeight + BeamUi.topLevelTopEdgeFadeBelow).toPx()
        val brush = BeamEdgeFade.brush(color, clearY = clearY, opaqueY = 0f)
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
