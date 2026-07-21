package com.rafaelpaula.beamdocs.documents.ui.list.components

import com.rafaelpaula.beamdocs.core.ui.icons.BeamIcons

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.semantics.hideFromAccessibility
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.components.BeamDropdownMenu
import com.rafaelpaula.beamdocs.core.ui.components.BeamMenuRow
import com.rafaelpaula.beamdocs.core.ui.theme.BeamRadius
import com.rafaelpaula.beamdocs.core.ui.theme.BeamColors
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.documents.domain.model.FolderFilter
import com.rafaelpaula.beamdocs.documents.domain.model.FolderItem
import com.rafaelpaula.beamdocs.documents.ui.list.HomeViewCounts
import com.rafaelpaula.beamdocs.documents.ui.list.QuickFilter
import com.rafaelpaula.beamdocs.documents.ui.list.SortOrder
import com.rafaelpaula.beamdocs.documents.ui.list.home.selectedViewLabel
import com.rafaelpaula.beamdocs.documents.ui.list.labelRes
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentListTestTags

@Composable
internal fun DocumentsHeaderToolbar(
    sortOrder: SortOrder,
    currentFilter: FolderFilter,
    activeQuickFilter: QuickFilter?,
    selectedDocumentCount: Int,
    counts: HomeViewCounts,
    folders: List<FolderItem>,
    onSortClick: () -> Unit,
    showOverflowMenu: Boolean = false,
    importPdfEnabled: Boolean = true,
    onImportPdfClick: () -> Unit = {},
    enabled: Boolean = true,
) {
    var overflowExpanded by remember { mutableStateOf(false) }
    val visibleDocumentCountLabel = pluralStringResource(
        R.plurals.folder_document_count,
        selectedDocumentCount,
        selectedDocumentCount
    )
    val documentCountLabel = if (selectedDocumentCount == counts.all) {
        visibleDocumentCountLabel
    } else {
        "$visibleDocumentCountLabel / ${
            pluralStringResource(
                R.plurals.folder_document_count,
                counts.all,
                counts.all
            )
        }"
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag(DocumentListTestTags.Section)
            .padding(horizontal = BeamUi.space16, vertical = BeamUi.space8)
            .alpha(if (enabled) 1f else 0.48f)
            .semantics { if (!enabled) hideFromAccessibility() },
        verticalArrangement = Arrangement.spacedBy(BeamUi.space12)
    ) {
        Text(
            text = documentCountLabel,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(BeamUi.space12),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = selectedViewLabel(currentFilter, activeQuickFilter, folders),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            if (showOverflowMenu) {
                Box(Modifier.size(BeamUi.minTouchTarget)) {
                    IconButton(
                        onClick = { overflowExpanded = true },
                        enabled = enabled,
                        modifier = Modifier.size(BeamUi.minTouchTarget)
                    ) {
                        Icon(
                            imageVector = BeamIcons.MoreVertical,
                            contentDescription = stringResource(R.string.post_scan_more_actions),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(BeamUi.iconMd)
                        )
                    }
                    BeamDropdownMenu(
                        expanded = overflowExpanded,
                        onDismissRequest = { overflowExpanded = false }
                    ) {
                        BeamMenuRow(
                            icon = BeamIcons.PdfDocument,
                            label = stringResource(R.string.import_pdf),
                            enabled = importPdfEnabled,
                            onClick = {
                                overflowExpanded = false
                                onImportPdfClick()
                            }
                        )
                        BeamMenuRow(
                            icon = BeamIcons.Filter,
                            label = stringResource(R.string.sort_title),
                            onClick = {
                                overflowExpanded = false
                                onSortClick()
                            }
                        )
                    }
                }
            } else {
                SortPill(
                    label = stringResource(sortOrder.labelRes()),
                    onClick = onSortClick,
                    enabled = enabled,
                    modifier = Modifier.heightIn(min = BeamUi.minTouchTarget)
                )
            }
        }
    }
}

@Composable
private fun SortPill(
    label: String,
    onClick: () -> Unit,
    enabled: Boolean,
    modifier: Modifier = Modifier
) {
    val palette = BeamColors.current
    Surface(
        modifier = modifier
            .testTag(DocumentListTestTags.Sort)
            .clickable(enabled = enabled, onClick = onClick),
        shape = RoundedCornerShape(BeamRadius.pill),
        color = palette.surfaceMuted,
        contentColor = MaterialTheme.colorScheme.onSurface,
        border = BorderStroke(BeamUi.borderThin, palette.borderSoft)
    ) {
        Box(
            modifier = Modifier.padding(horizontal = BeamUi.space12, vertical = BeamUi.space8),
            contentAlignment = Alignment.Center
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(BeamUi.space8),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(BeamRadius.pill),
                    color = palette.primaryCont,
                    contentColor = if (palette.isDark) palette.onPrimaryCont else palette.primaryPressed
                ) {
                    Icon(
                        imageVector = BeamIcons.Filter,
                        contentDescription = null,
                        modifier = Modifier
                            .padding(BeamUi.space4)
                            .size(BeamUi.iconSm)
                    )
                }
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = androidx.compose.ui.text.font.FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
