package com.rafaelpaula.beamdocs.documents.ui.list.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.components.BeamBottomSheetDragHandle
import com.rafaelpaula.beamdocs.core.ui.theme.BeamColors
import com.rafaelpaula.beamdocs.core.ui.theme.BeamRadius
import com.rafaelpaula.beamdocs.core.ui.theme.BeamStateLayer
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.documents.ui.list.SortOrder

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SortDialog(currentOrder: SortOrder, onOrderSelected: (SortOrder) -> Unit, onDismiss: () -> Unit) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        dragHandle = { BeamBottomSheetDragHandle() },
        shape = RoundedCornerShape(topStart = BeamUi.sheetTopRadius, topEnd = BeamUi.sheetTopRadius),
        containerColor = BeamColors.current.surfaceHigh,
        contentColor = BeamColors.current.textPrimary
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = BeamUi.sheetHorizontalPadding, vertical = BeamUi.sheetVerticalPadding),
            verticalArrangement = Arrangement.spacedBy(BeamUi.space4)
        ) {
            Text(
                text = stringResource(R.string.sort_title),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(bottom = BeamUi.space8)
            )
            SortOption(SortOrder.DATE_DESC, currentOrder, onOrderSelected)
            SortOption(SortOrder.DATE_ASC, currentOrder, onOrderSelected)
            SortOption(SortOrder.DOCUMENT_DATE_DESC, currentOrder, onOrderSelected)
            SortOption(SortOrder.DOCUMENT_DATE_ASC, currentOrder, onOrderSelected)
            SortOption(SortOrder.NAME_ASC, currentOrder, onOrderSelected)
            SortOption(SortOrder.NAME_DESC, currentOrder, onOrderSelected)
            SortOption(SortOrder.PAGE_COUNT_DESC, currentOrder, onOrderSelected)
            Spacer(Modifier.height(BeamUi.space16))
        }
    }
}

@Composable
fun SortOption(order: SortOrder, current: SortOrder, onSelected: (SortOrder) -> Unit) {
    val palette = BeamColors.current
    val stateLayer = BeamStateLayer.current
    val selected = order == current
    val label = when (order) {
        SortOrder.DATE_DESC -> stringResource(R.string.sort_date_desc)
        SortOrder.DATE_ASC -> stringResource(R.string.sort_date_asc)
        SortOrder.DOCUMENT_DATE_DESC -> stringResource(R.string.sort_document_date_desc)
        SortOrder.DOCUMENT_DATE_ASC -> stringResource(R.string.sort_document_date_asc)
        SortOrder.NAME_ASC -> stringResource(R.string.sort_name_asc)
        SortOrder.NAME_DESC -> stringResource(R.string.sort_name_desc)
        SortOrder.PAGE_COUNT_DESC -> stringResource(R.string.sort_page_count)
    }
    Surface(
        color = if (selected) stateLayer.selectedContainer else Color.Transparent,
        contentColor = palette.textPrimary,
        shape = RoundedCornerShape(BeamRadius.md),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(BeamRadius.md))
            .clickable { onSelected(order) }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = BeamUi.space8, vertical = BeamUi.compactPillPaddingVertical)
                .heightIn(min = BeamUi.listRowMinHeight),
            verticalAlignment = Alignment.CenterVertically
        ) {
            RadioButton(selected = selected, onClick = null)
            Spacer(Modifier.width(BeamUi.space8))
            Text(
                text = label,
                style = MaterialTheme.typography.bodyLarge,
                color = if (selected) palette.textPrimary else palette.textSub,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

