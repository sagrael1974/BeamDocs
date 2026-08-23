package com.rafaelpaula.beamdocs.documents.ui.contract

import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.documents.domain.classifier.DocumentCategoryKeys

/** Maps stable Smart Organization category keys to localized UI resources. */
object CategoryLabelMapper {
    fun labelResForKey(categoryKey: String?): Int? = when (categoryKey) {
        DocumentCategoryKeys.INVOICE -> R.string.category_invoice
        DocumentCategoryKeys.CONTRACT -> R.string.category_contract
        DocumentCategoryKeys.RECEIPT -> R.string.category_receipt
        DocumentCategoryKeys.TAX -> R.string.category_tax
        DocumentCategoryKeys.NOTE -> R.string.category_note
        DocumentCategoryKeys.MEDICAL -> R.string.category_medical
        DocumentCategoryKeys.BANK -> R.string.category_bank
        DocumentCategoryKeys.INSURANCE -> R.string.category_insurance
        DocumentCategoryKeys.OFFICIAL_LETTER -> R.string.category_official_letter
        DocumentCategoryKeys.CAR -> R.string.category_car
        DocumentCategoryKeys.WORK -> R.string.category_work
        DocumentCategoryKeys.OTHER -> R.string.category_other
        else -> null
    }

    fun folderNameResForKey(categoryKey: String?): Int? = when (categoryKey) {
        DocumentCategoryKeys.INVOICE -> R.string.category_folder_invoice
        DocumentCategoryKeys.CONTRACT -> R.string.category_folder_contract
        DocumentCategoryKeys.RECEIPT -> R.string.category_folder_receipt
        DocumentCategoryKeys.TAX -> R.string.category_folder_tax
        DocumentCategoryKeys.NOTE -> R.string.category_folder_note
        DocumentCategoryKeys.MEDICAL -> R.string.category_folder_medical
        DocumentCategoryKeys.BANK -> R.string.category_folder_bank
        DocumentCategoryKeys.INSURANCE -> R.string.category_folder_insurance
        DocumentCategoryKeys.OFFICIAL_LETTER -> R.string.category_folder_official_letter
        DocumentCategoryKeys.CAR -> R.string.category_folder_car
        DocumentCategoryKeys.WORK -> R.string.category_folder_work
        else -> null
    }
}
