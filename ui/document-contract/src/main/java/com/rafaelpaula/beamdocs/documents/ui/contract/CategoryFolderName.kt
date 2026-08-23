package com.rafaelpaula.beamdocs.documents.ui.contract

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.documents.domain.classifier.DocumentCategoryKeys
import com.rafaelpaula.beamdocs.documents.domain.classifier.FolderSuggestion

@Composable
fun categoryFolderName(category: String): String = stringResource(
    when (category) {
        DocumentCategoryKeys.INVOICE -> R.string.category_folder_invoice
        DocumentCategoryKeys.RECEIPT -> R.string.category_folder_receipt
        DocumentCategoryKeys.CONTRACT -> R.string.category_folder_contract
        DocumentCategoryKeys.TAX -> R.string.category_folder_tax
        DocumentCategoryKeys.NOTE -> R.string.category_folder_note
        DocumentCategoryKeys.MEDICAL -> R.string.category_folder_medical
        DocumentCategoryKeys.BANK -> R.string.category_folder_bank
        DocumentCategoryKeys.INSURANCE -> R.string.category_folder_insurance
        DocumentCategoryKeys.OFFICIAL_LETTER -> R.string.category_folder_official_letter
        DocumentCategoryKeys.CAR -> R.string.category_folder_car
        DocumentCategoryKeys.WORK -> R.string.category_folder_work
        else -> R.string.category_folder_other
    }
)

@Composable
fun folderSuggestionName(suggestion: FolderSuggestion): String? =
    when (suggestion) {
        is FolderSuggestion.Allowed -> categoryFolderName(suggestion.categoryKey)
        FolderSuggestion.None -> null
    }
