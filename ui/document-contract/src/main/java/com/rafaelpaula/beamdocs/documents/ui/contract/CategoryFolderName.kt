package com.rafaelpaula.beamdocs.documents.ui.contract

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.documents.domain.classifier.DocumentClassifier
import com.rafaelpaula.beamdocs.documents.domain.classifier.FolderSuggestion

@Composable
fun categoryFolderName(category: String): String = stringResource(
    when (category) {
        DocumentClassifier.KEY_INVOICE -> R.string.category_folder_invoice
        DocumentClassifier.KEY_RECEIPT -> R.string.category_folder_receipt
        DocumentClassifier.KEY_CONTRACT -> R.string.category_folder_contract
        DocumentClassifier.KEY_TAX -> R.string.category_folder_tax
        DocumentClassifier.KEY_NOTE -> R.string.category_folder_note
        DocumentClassifier.KEY_MEDICAL -> R.string.category_folder_medical
        DocumentClassifier.KEY_BANK -> R.string.category_folder_bank
        DocumentClassifier.KEY_INSURANCE -> R.string.category_folder_insurance
        DocumentClassifier.KEY_OFFICIAL_LETTER -> R.string.category_folder_official_letter
        DocumentClassifier.KEY_CAR -> R.string.category_folder_car
        DocumentClassifier.KEY_WORK -> R.string.category_folder_work
        else -> R.string.category_folder_other
    }
)

@Composable
fun folderSuggestionName(suggestion: FolderSuggestion): String? =
    when (suggestion) {
        is FolderSuggestion.Allowed -> categoryFolderName(suggestion.categoryKey)
        FolderSuggestion.None -> null
    }
