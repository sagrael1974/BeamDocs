package com.rafaelpaula.beamdocs.core.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.IntrinsicMeasurable
import androidx.compose.ui.layout.IntrinsicMeasureScope
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasurePolicy
import androidx.compose.ui.layout.MeasureResult
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.constrainHeight
import androidx.compose.ui.unit.constrainWidth
import com.rafaelpaula.beamdocs.core.ui.theme.BeamCountBadgeTokens
import com.rafaelpaula.beamdocs.core.ui.theme.BeamColors
import com.rafaelpaula.beamdocs.core.ui.theme.BeamPalette
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi

/** The owner supplies the full count and owns the surrounding action's semantics. */
enum class BeamCountBadgeVariant { Primary, Secondary }

@Composable
fun BeamCountBadge(
    count: Int,
    variant: BeamCountBadgeVariant,
    modifier: Modifier = Modifier
) {
    val (container, content) = BeamColors.current.countBadgeColors(variant)
    Layout(
        modifier = modifier.background(container, RoundedCornerShape(percent = 50)),
        content = {
            Text(
                text = count.toString(),
                style = BeamCountBadgeTokens.label,
                color = content,
                softWrap = false,
                modifier = Modifier.padding(horizontal = BeamUi.space8, vertical = BeamUi.space4)
            )
        },
        measurePolicy = CountBadgeMeasurePolicy
    )
}

/**
 * Tonal container/content pairs: the count supports its label and never
 * outweighs it. The solid primary/secondary fills were the loudest mark on
 * Foldery and Start.
 */
internal fun BeamPalette.countBadgeColors(variant: BeamCountBadgeVariant): Pair<Color, Color> =
    when (variant) {
        BeamCountBadgeVariant.Primary -> primaryCont to onPrimaryCont
        BeamCountBadgeVariant.Secondary -> secondaryCont to onSecondaryCont
    }

/** FlowRow asks for intrinsic widths before assigning a weighted tile its column. */
private object CountBadgeMeasurePolicy : MeasurePolicy {
    override fun MeasureScope.measure(measurables: List<Measurable>, constraints: Constraints): MeasureResult {
        val label = measurables.single().measure(constraints.copy(minWidth = 0, minHeight = 0))
        val height = constraints.constrainHeight(maxOf(BeamCountBadgeTokens.minimumHeight.roundToPx(), label.height))
        // A single digit stays square even when the text scale increases. Longer numbers widen it.
        val width = constraints.constrainWidth(maxOf(height, label.width))
        return layout(width, height) {
            label.placeRelative((width - label.width) / 2, (height - label.height) / 2)
        }
    }

    override fun IntrinsicMeasureScope.minIntrinsicWidth(measurables: List<IntrinsicMeasurable>, height: Int): Int =
        maxOf(
            BeamCountBadgeTokens.minimumHeight.roundToPx(),
            measurables.single().minIntrinsicHeight(Constraints.Infinity),
            measurables.single().minIntrinsicWidth(height)
        )

    override fun IntrinsicMeasureScope.maxIntrinsicWidth(measurables: List<IntrinsicMeasurable>, height: Int): Int =
        maxOf(
            BeamCountBadgeTokens.minimumHeight.roundToPx(),
            measurables.single().maxIntrinsicHeight(Constraints.Infinity),
            measurables.single().maxIntrinsicWidth(height)
        )

    override fun IntrinsicMeasureScope.minIntrinsicHeight(measurables: List<IntrinsicMeasurable>, width: Int): Int =
        maxOf(BeamCountBadgeTokens.minimumHeight.roundToPx(), measurables.single().minIntrinsicHeight(width))

    override fun IntrinsicMeasureScope.maxIntrinsicHeight(measurables: List<IntrinsicMeasurable>, width: Int): Int =
        maxOf(BeamCountBadgeTokens.minimumHeight.roundToPx(), measurables.single().maxIntrinsicHeight(width))
}
