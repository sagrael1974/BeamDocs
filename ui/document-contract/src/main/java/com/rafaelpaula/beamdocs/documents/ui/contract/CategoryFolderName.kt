package com.rafaelpaula.beamdocs.documents.ui.contract

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.documents.domain.classifier.FolderSuggestion

@Composable
fun categoryFolderName(category: String): String = stringResource(
    CategoryLabelMapper.folderNameResForKey(category) ?: R.string.category_folder_other
)

@Composable
fun folderSuggestionName(suggestion: FolderSuggestion): String? =
    when (suggestion) {
        is FolderSuggestion.Allowed -> categoryFolderName(suggestion.categoryKey)
        FolderSuggestion.None -> null
    }
