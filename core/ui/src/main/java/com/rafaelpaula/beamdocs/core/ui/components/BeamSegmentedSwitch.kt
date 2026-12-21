package com.rafaelpaula.beamdocs.core.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import com.rafaelpaula.beamdocs.core.ui.theme.BeamColors
import com.rafaelpaula.beamdocs.core.ui.theme.BeamElevation
import com.rafaelpaula.beamdocs.core.ui.theme.BeamRootControls
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi

/**
 * One option of a [BeamSegmentedSwitch]. [contentDescription], when given, is the one phrase a
 * screen reader gets for the option (the Dokumenty counts); otherwise the label is its name.
 * [modifier] is applied to the option itself, for its test tag.
 */
@Immutable
data class BeamSegmentOption(
    val label: String,
    val selected: Boolean,
    val count: Int? = null,
    val contentDescription: String? = null,
    val modifier: Modifier = Modifier
)

/** How a [BeamSegmentedSwitch] shares its track between the options. */
enum class BeamSegmentWidths {
    /** Every segment is equally wide (the Dokumenty root). */
    Equal,

    /** Each segment is as wide as its label needs on one line, plus its padding; together they fill the track. */
    Proportional
}

/**
 * The pill switch of the root controls: a track with one raised `surface` pill on the selected
 * option. Each option is a `Role.RadioButton` target of at least 48 dp inside one selectable group.
 * Stateless: it shows the options' `selected` and reports a tap by the option's index. Disabled, every
 * label and count takes the disabled colour and no option takes a tap.
 */
@Composable
fun BeamSegmentedSwitch(
    options: List<BeamSegmentOption>,
    enabled: Boolean,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    widths: BeamSegmentWidths = BeamSegmentWidths.Equal,
    trackColor: Color = BeamColors.current.surfaceLow
) {
    val weights = when (widths) {
        BeamSegmentWidths.Equal -> options.map { 1f }
        BeamSegmentWidths.Proportional ->
            beamSegmentWeights(rememberBeamSegmentLabelWidths(options.map { it.label }), widths)
    }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = BeamRootControls.switchTrackMinHeight)
            .height(IntrinsicSize.Min)
            .clip(RoundedCornerShape(BeamRootControls.switchTrackRadius))
            .background(trackColor)
            .padding(BeamRootControls.switchPadding)
            .selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(BeamRootControls.switchGap)
    ) {
        options.forEachIndexed { index, option ->
            SwitchSegment(
                label = option.label,
                count = option.count,
                description = option.contentDescription,
                selected = option.selected,
                enabled = enabled,
                onClick = { onSelect(index) },
                modifier = Modifier.weight(weights[index]).then(option.modifier)
            )
        }
    }
}

/**
 * Each label's single-line width in the wider of the two segment label styles, plus one pixel for
 * the rounding of the segment weights, so a label measured to fit is not wrapped by half a pixel.
 */
@Composable
fun rememberBeamSegmentLabelWidths(labels: List<String>): List<Dp> {
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val styles = listOf(BeamRootControls.optionLabelSelected, BeamRootControls.optionLabelIdle)
    return remember(labels, density, measurer, styles) {
        labels.map { label ->
            val widest = styles.maxOf { style ->
                measurer.measure(label, style, softWrap = false, maxLines = 1, density = density).size.width
            }
            with(density) { (widest + 1).toDp() }
        }
    }
}

/** The weight of each segment: equal, or its label's width plus the segment padding on both sides. */
fun beamSegmentWeights(labelWidths: List<Dp>, widths: BeamSegmentWidths): List<Float> = when (widths) {
    BeamSegmentWidths.Equal -> labelWidths.map { 1f }
    BeamSegmentWidths.Proportional -> labelWidths.map { (it + SegmentPadding * 2).value }
}

/**
 * Whether every label, [labelWidths] as [rememberBeamSegmentLabelWidths] measures them, fits on one
 * line inside its segment of a switch [trackWidth] wide with the given [widths].
 */
fun beamSegmentLabelsFit(labelWidths: List<Dp>, trackWidth: Dp, widths: BeamSegmentWidths): Boolean {
    if (labelWidths.isEmpty()) return true
    val weights = beamSegmentWeights(labelWidths, widths)
    val inner = trackWidth - BeamRootControls.switchPadding * 2 - BeamRootControls.switchGap * (labelWidths.size - 1)
    return labelWidths.indices.all { index ->
        inner * (weights[index] / weights.sum()) - SegmentPadding * 2 >= labelWidths[index]
    }
}

private val SegmentPadding: Dp = BeamUi.space8

@Composable
private fun SwitchSegment(
    label: String,
    count: Int?,
    description: String?,
    selected: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = BeamColors.current
    val shape = RoundedCornerShape(BeamRootControls.segmentRadius)
    val labelColor = when {
        !enabled -> palette.disabledContent
        selected -> palette.text
        else -> palette.textSub
    }
    Box(
        modifier = modifier
            .fillMaxHeight()
            .heightIn(min = BeamRootControls.segmentMinHeight)
            .then(
                if (selected) {
                    Modifier.shadow(
                        elevation = BeamElevation.raised,
                        shape = shape,
                        ambientColor = BeamRootControls.segmentSelectedShadowColor,
                        spotColor = BeamRootControls.segmentSelectedShadowColor
                    )
                } else {
                    Modifier
                }
            )
            .clip(shape)
            .then(if (selected) Modifier.background(palette.surface) else Modifier)
            .then(if (description != null) Modifier.semantics { contentDescription = description } else Modifier)
            .selectable(selected = selected, enabled = enabled, role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = SegmentPadding),
        contentAlignment = Alignment.Center
    ) {
        BeamOptionLabelAndCount(
            label = label,
            count = count,
            labelStyle = if (selected) BeamRootControls.optionLabelSelected else BeamRootControls.optionLabelIdle,
            labelColor = labelColor,
            countColor = if (enabled) palette.textSub else palette.disabledContent
        )
    }
}

/**
 * Label and count of one option (a segment or a chip) as two texts, both visible to tests: the
 * option's own `contentDescription` is the one phrase a screen reader gets. When the pair does not
 * fit one line the count stacks under the label; neither is clipped or ellipsized.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BeamOptionLabelAndCount(
    label: String,
    count: Int?,
    labelStyle: TextStyle,
    labelColor: Color,
    countColor: Color,
    modifier: Modifier = Modifier
) {
    FlowRow(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(BeamRootControls.optionCountGap, Alignment.CenterHorizontally),
        verticalArrangement = Arrangement.Center,
        itemVerticalAlignment = Alignment.CenterVertically
    ) {
        Text(text = label, style = labelStyle, color = labelColor)
        if (count != null) {
            Text(text = count.toString(), style = BeamRootControls.optionCount, color = countColor)
        }
    }
}
