package com.rafaelpaula.beamdocs.documents.ui.list.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentListTestTags
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentsChip
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentsChipCounts
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentsSegment

/**
 * The "Wszystkie N / Foldery M" switch of the Dokumenty root. A count is null while the library is
 * still read, so no false number shows. Disabled while selecting: the selection stays on one result.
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
    val segments = DocumentsSegment.entries
    SingleChoiceSegmentedButtonRow(modifier = modifier.fillMaxWidth()) {
        segments.forEachIndexed { index, segment ->
            val label = stringResource(segment.labelRes)
            val count = if (segment == DocumentsSegment.All) documentCount else folderCount
            val description = when {
                count == null -> label
                segment == DocumentsSegment.All ->
                    pluralStringResource(R.plurals.documents_option_documents_a11y, count, label, count)
                else -> pluralStringResource(R.plurals.documents_option_folders_a11y, count, label, count)
            }
            SegmentedButton(
                selected = segment == selected,
                onClick = { onSelect(segment) },
                enabled = enabled,
                shape = SegmentedButtonDefaults.itemShape(index = index, count = segments.size),
                modifier = Modifier
                    .heightIn(min = BeamUi.minTouchTarget)
                    .testTag(segment.testTag)
                    .semantics { contentDescription = description },
                label = { OptionLabel(label = label, count = count) }
            )
        }
    }
}

/**
 * The chips over "Wszystkie": always all three, single-select, each with its total over the whole
 * library. They wrap rather than shrink at a large font.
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
        horizontalArrangement = Arrangement.spacedBy(BeamUi.space8)
    ) {
        DocumentsChip.entries.forEach { chip ->
            val label = stringResource(chip.labelRes)
            val count = counts?.of(chip)
            val description = if (count == null) {
                label
            } else {
                pluralStringResource(R.plurals.documents_option_documents_a11y, count, label, count)
            }
            FilterChip(
                selected = chip == selected,
                onClick = { onToggle(chip) },
                enabled = enabled,
                modifier = Modifier
                    .heightIn(min = BeamUi.minTouchTarget)
                    .testTag(DocumentListTestTags.chip(chip.name))
                    .semantics { contentDescription = description },
                label = { OptionLabel(label = label, count = count) }
            )
        }
    }
}

/** Label and count as two texts; the parent's description reads them once, as one phrase. */
@Composable
private fun OptionLabel(label: String, count: Int?) {
    Row(
        modifier = Modifier.clearAndSetSemantics {},
        horizontalArrangement = Arrangement.spacedBy(BeamUi.space6)
    ) {
        Text(text = label, style = MaterialTheme.typography.labelLarge)
        if (count != null) {
            Text(
                text = count.toString(),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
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
