package com.rafaelpaula.beamdocs.documents.ui.smart

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.documents.domain.classifier.FolderSuggestion

@Composable
fun categoryFolderName(category: String): String = stringResource(
    when (category) {
        "invoice" -> R.string.category_folder_invoice
        "receipt" -> R.string.category_folder_receipt
        "contract" -> R.string.category_folder_contract
        "tax" -> R.string.category_folder_tax
        "note" -> R.string.category_folder_note
        "medical" -> R.string.category_folder_medical
        "bank" -> R.string.category_folder_bank
        else -> R.string.category_folder_other
    }
)

@Composable
fun folderSuggestionName(suggestion: FolderSuggestion): String? =
    when (suggestion) {
        is FolderSuggestion.Allowed -> categoryFolderName(suggestion.categoryKey)
        FolderSuggestion.None -> null
    }
