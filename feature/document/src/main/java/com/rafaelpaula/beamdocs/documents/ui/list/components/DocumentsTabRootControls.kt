package com.rafaelpaula.beamdocs.documents.ui.list.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.theme.BeamColors
import com.rafaelpaula.beamdocs.core.ui.theme.BeamElevation
import com.rafaelpaula.beamdocs.core.ui.theme.BeamRootControls
import com.rafaelpaula.beamdocs.core.ui.theme.BeamStateAlpha
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentListTestTags
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentsChip
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentsChipCounts
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentsSegment

/**
 * The "Wszystkie N / Foldery M" pill switch of the Dokumenty root. A count is null while the library
 * is still read, so no false number shows; once read, the count shows on both segments. Disabled
 * while selecting: the selection stays on one result.
 */
@Composable
internal fun DocumentsSegmentSwitch(
    selected: DocumentsSegment,
    documentCount: Int?,
    folderCount: Int?,
    enabled: Boolean,
    onSelect: (DocumentsSegment) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = BeamRootControls.switchTrackMinHeight)
            .height(IntrinsicSize.Min)
            .clip(RoundedCornerShape(BeamRootControls.switchTrackRadius))
            .background(BeamColors.current.surfaceLow)
            .padding(BeamRootControls.switchPadding)
            .selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(BeamRootControls.switchGap)
    ) {
        DocumentsSegment.entries.forEach { segment ->
            val label = stringResource(segment.labelRes)
            val count = if (segment == DocumentsSegment.All) documentCount else folderCount
            val description = when {
                count == null -> label
                segment == DocumentsSegment.All ->
                    pluralStringResource(R.plurals.documents_option_documents_a11y, count, label, count)
                else -> pluralStringResource(R.plurals.documents_option_folders_a11y, count, label, count)
            }
            SwitchSegment(
                label = label,
                count = count,
                description = description,
                selected = segment == selected,
                enabled = enabled,
                onClick = { onSelect(segment) },
                modifier = Modifier.weight(1f).testTag(segment.testTag)
            )
        }
    }
}

@Composable
private fun SwitchSegment(
    label: String,
    count: Int?,
    description: String,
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
            .semantics { contentDescription = description }
            .selectable(selected = selected, enabled = enabled, role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = BeamUi.space8),
        contentAlignment = Alignment.Center
    ) {
        OptionLabelAndCount(
            label = label,
            count = count,
            labelStyle = if (selected) BeamRootControls.optionLabelSelected else BeamRootControls.optionLabelIdle,
            labelColor = labelColor,
            countColor = if (enabled) palette.textSub else palette.disabledContent
        )
    }
}

/**
 * The chips over "Wszystkie": always all three, single-select, each with its total over the whole
 * library. They wrap rather than shrink at a large font; each is a 48 dp target around a 40 dp pill.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun DocumentsChipRow(
    selected: DocumentsChip?,
    counts: DocumentsChipCounts?,
    enabled: Boolean,
    onToggle: (DocumentsChip) -> Unit,
    modifier: Modifier = Modifier
) {
    FlowRow(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(BeamRootControls.chipSpacing)
    ) {
        DocumentsChip.entries.forEach { chip ->
            val label = stringResource(chip.labelRes)
            val count = counts?.of(chip)
            val description = if (count == null) {
                label
            } else {
                pluralStringResource(R.plurals.documents_option_documents_a11y, count, label, count)
            }
            RootChip(
                label = label,
                count = count,
                description = description,
                withStar = chip == DocumentsChip.Important,
                selected = chip == selected,
                enabled = enabled,
                onClick = { onToggle(chip) },
                modifier = Modifier.testTag(DocumentListTestTags.chip(chip.name))
            )
        }
    }
}

@Composable
private fun RootChip(
    label: String,
    count: Int?,
    description: String,
    withStar: Boolean,
    selected: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = BeamColors.current
    val shape = RoundedCornerShape(BeamRootControls.chipRadius)
    val interaction = remember { MutableInteractionSource() }
    val ink = when {
        selected -> palette.onPrimary
        !enabled -> palette.disabledContent
        else -> palette.text
    }
    val countInk = when {
        selected -> palette.onPrimary
        !enabled -> palette.disabledContent
        else -> palette.textSub
    }
    Box(
        modifier = modifier
            .heightIn(min = BeamRootControls.chipTarget)
            .semantics { contentDescription = description }
            .selectable(
                selected = selected,
                enabled = enabled,
                role = Role.Checkbox,
                interactionSource = interaction,
                indication = null,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        Row(
            modifier = Modifier
                .heightIn(min = BeamRootControls.chipMinHeight)
                .then(if (selected && !enabled) Modifier.alpha(BeamStateAlpha.DisabledContent) else Modifier)
                .clip(shape)
                .background(if (selected) palette.primary else palette.surface)
                .border(BorderStroke(BeamUi.borderThin, if (selected) palette.primary else palette.outline), shape)
                .indication(interaction, ripple())
                .padding(
                    start = if (withStar) BeamRootControls.chipStarPaddingStart else BeamRootControls.chipPadding,
                    end = BeamRootControls.chipPadding,
                    top = BeamUi.space8,
                    bottom = BeamUi.space8
                ),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (withStar) {
                ImportantChipStar(selected = selected, enabled = enabled, selectedColor = palette.onPrimary)
                Spacer(Modifier.width(BeamRootControls.optionCountGap))
            }
            OptionLabelAndCount(
                label = label,
                count = count,
                labelStyle = BeamRootControls.optionLabelIdle,
                labelColor = ink,
                countColor = countInk
            )
        }
    }
}

private val DocumentsSegment.labelRes: Int
    get() = when (this) {
        DocumentsSegment.All -> R.string.documents_segment_all
        DocumentsSegment.Folders -> R.string.folders
    }

private val DocumentsSegment.testTag: String
    get() = when (this) {
        DocumentsSegment.All -> DocumentListTestTags.SegmentAll
        DocumentsSegment.Folders -> DocumentListTestTags.SegmentFolders
    }

private val DocumentsChip.labelRes: Int
    get() = when (this) {
        DocumentsChip.Important -> R.string.favorites
        DocumentsChip.WithDueDate -> R.string.documents_filter_with_due_date
        DocumentsChip.Unfiled -> R.string.no_folder
    }
