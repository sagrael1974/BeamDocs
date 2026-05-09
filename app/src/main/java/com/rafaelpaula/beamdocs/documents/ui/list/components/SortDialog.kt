package com.rafaelpaula.beamdocs.documents.ui.list.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.rafaelpaula.beamdocs.R
import com.rafaelpaula.beamdocs.documents.domain.model.FolderItem
import com.rafaelpaula.beamdocs.documents.ui.list.SortOrder

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SortDialog(currentOrder: SortOrder, onOrderSelected: (SortOrder) -> Unit, onDismiss: () -> Unit) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = stringResource(R.string.sort_title),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(bottom = 8.dp)
            )
            SortOption(SortOrder.DATE_DESC, currentOrder, onOrderSelected)
            SortOption(SortOrder.DATE_ASC, currentOrder, onOrderSelected)
            SortOption(SortOrder.NAME_ASC, currentOrder, onOrderSelected)
            SortOption(SortOrder.NAME_DESC, currentOrder, onOrderSelected)
            SortOption(SortOrder.PAGE_COUNT_DESC, currentOrder, onOrderSelected)
            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
fun SortOption(order: SortOrder, current: SortOrder, onSelected: (SortOrder) -> Unit) {
    val label = when (order) {
        SortOrder.DATE_DESC -> stringResource(R.string.sort_date_desc)
        SortOrder.DATE_ASC -> stringResource(R.string.sort_date_asc)
        SortOrder.NAME_ASC -> stringResource(R.string.sort_name_asc)
        SortOrder.NAME_DESC -> stringResource(R.string.sort_name_desc)
        SortOrder.PAGE_COUNT_DESC -> stringResource(R.string.sort_page_count)
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable { onSelected(order) }
            .padding(horizontal = 4.dp, vertical = 2.dp)
            .heightIn(min = 56.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        RadioButton(selected = order == current, onClick = null)
        Spacer(Modifier.width(8.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

