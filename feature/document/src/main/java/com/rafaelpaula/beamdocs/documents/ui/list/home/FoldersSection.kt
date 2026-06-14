package com.rafaelpaula.beamdocs.documents.ui.list.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.components.BeamSectionHeader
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
        BeamSectionHeader(
            title = stringResource(R.string.folders),
            actionText = stringResource(R.string.new_folder_title),
            onActionClick = onNewFolderClick
        )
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
