package com.rafaelpaula.beamdocs.documents.ui.list.home

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.rafaelpaula.beamdocs.R
import com.rafaelpaula.beamdocs.core.ui.components.BeamSectionHeader
import com.rafaelpaula.beamdocs.core.ui.theme.BeamRadius
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.documents.domain.model.FolderItem

@Composable
internal fun FoldersSection(
    folders: List<FolderItem>,
    unfiledCount: Int,
    folderDocumentCounts: Map<Long, Int>,
    onUnfiledClick: () -> Unit,
    onFolderClick: (FolderItem) -> Unit,
    onFolderOptionsClick: (FolderItem) -> Unit,
    onNewFolderClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(BeamUi.space8)
    ) {
        BeamSectionHeader(title = stringResource(R.string.folders))
        HomeFolderRow(
            name = stringResource(R.string.unfiled_documents),
            count = unfiledCount,
            color = MaterialTheme.colorScheme.primary,
            onClick = onUnfiledClick,
            onOptionsClick = null
        )
        folders.forEach { folder ->
            HomeFolderRow(
                name = folder.name,
                count = folderDocumentCounts[folder.id] ?: 0,
                color = folderAccentColor(folder.id, MaterialTheme.colorScheme),
                onClick = { onFolderClick(folder) },
                onOptionsClick = { onFolderOptionsClick(folder) }
            )
        }
        NewFolderButton(onClick = onNewFolderClick)
    }
}

@Composable
internal fun NewFolderButton(onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .widthIn(min = 210.dp)
            .height(BeamUi.buttonHeight)
            .clip(RoundedCornerShape(BeamRadius.md))
            .border(
                width = 1.dp,
                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.45f),
                shape = RoundedCornerShape(BeamRadius.md)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = BeamUi.space16),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = Icons.Default.Add,
            contentDescription = null, // decorative
            tint = MaterialTheme.colorScheme.primary
        )
        Spacer(Modifier.width(BeamUi.space12))
        Text(
            text = stringResource(R.string.new_folder_title),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.primary,
            fontWeight = FontWeight.Medium
        )
    }
}

internal fun folderAccentColor(folderId: Long, scheme: androidx.compose.material3.ColorScheme): Color {
    val accents = listOf(
        scheme.primary,
        scheme.secondary,
        scheme.tertiary
    )
    return accents[(folderId % accents.size).toInt()]
}
