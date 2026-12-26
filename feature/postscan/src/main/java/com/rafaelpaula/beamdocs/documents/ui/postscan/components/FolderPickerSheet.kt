package com.rafaelpaula.beamdocs.documents.ui.postscan.components

import com.rafaelpaula.beamdocs.core.ui.components.BeamBottomSheet

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.documents.ui.contract.folders.FolderChoiceDivider
import com.rafaelpaula.beamdocs.documents.ui.contract.folders.FolderChoiceRow
import com.rafaelpaula.beamdocs.documents.ui.contract.folders.FolderChoiceTitle
import com.rafaelpaula.beamdocs.documents.ui.contract.folders.NewFolderChoiceRow
import com.rafaelpaula.beamdocs.folders.domain.model.FolderItem
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun FolderPickerSheet(
    folders: List<FolderItem>,
    selectedFolderId: Long?,
    canCreateFolder: Boolean,
    onPick: (Long?) -> Unit,
    onCreateFolderClick: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    BeamBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        // One scrolling area: every row stays reachable at any folder count, font scale or orientation.
        LazyColumn(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(bottom = BeamUi.bottomSheetBottomPadding)
        ) {
            item { FolderChoiceTitle(stringResource(R.string.review_folder_picker_title)) }
            item {
                FolderChoiceRow(
                    folderId = null,
                    label = stringResource(R.string.no_folder),
                    selected = selectedFolderId == null,
                    onClick = {
                        scope.launch { sheetState.hide() }
                        onPick(null)
                    }
                )
            }
            items(folders, key = { it.id }) { folder ->
                FolderChoiceRow(
                    folderId = folder.id,
                    label = folder.name,
                    selected = selectedFolderId == folder.id,
                    onClick = {
                        scope.launch { sheetState.hide() }
                        onPick(folder.id)
                    }
                )
            }
            if (canCreateFolder) {
                item {
                    FolderChoiceDivider()
                    NewFolderChoiceRow(
                        onClick = {
                            scope.launch { sheetState.hide() }
                            onCreateFolderClick()
                        }
                    )
                }
            }
        }
    }
}
