package com.rafaelpaula.beamdocs.documents.ui.mapper

import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.documents.domain.classifier.DocumentCategoryKeys

/**
 * Maps stable category keys (from [DocumentCategoryKeys]) to string resource IDs.
 *
 * Category labels live here, in the UI layer. The domain layer only exposes
 * stable keys like "invoice" and "receipt".
 */
object CategoryLabelMapper {

    /**
     * Returns the [R.string] resource ID for a given category key,
     * or null if the key is unknown.
     */
    fun labelResForKey(categoryKey: String?): Int? = when (categoryKey) {
        DocumentCategoryKeys.INVOICE  -> R.string.category_invoice
        DocumentCategoryKeys.CONTRACT -> R.string.category_contract
        DocumentCategoryKeys.RECEIPT  -> R.string.category_receipt
        DocumentCategoryKeys.TAX      -> R.string.category_tax
        DocumentCategoryKeys.NOTE     -> R.string.category_note
        DocumentCategoryKeys.MEDICAL  -> R.string.category_medical
        DocumentCategoryKeys.BANK     -> R.string.category_bank
        DocumentCategoryKeys.INSURANCE -> R.string.category_insurance
        DocumentCategoryKeys.OFFICIAL_LETTER -> R.string.category_official_letter
        DocumentCategoryKeys.CAR -> R.string.category_car
        DocumentCategoryKeys.WORK -> R.string.category_work
        DocumentCategoryKeys.OTHER    -> R.string.category_other
        else                            -> null
    }

    /**
     * Returns the suggested folder name resource ID for a category key,
     * i.e. the folder that Smart Organization would propose creating.
     */
    fun folderNameResForKey(categoryKey: String?): Int? = when (categoryKey) {
        DocumentCategoryKeys.INVOICE  -> R.string.category_folder_invoice
        DocumentCategoryKeys.CONTRACT -> R.string.category_folder_contract
        DocumentCategoryKeys.RECEIPT  -> R.string.category_folder_receipt
        DocumentCategoryKeys.TAX      -> R.string.category_folder_tax
        DocumentCategoryKeys.NOTE     -> R.string.category_folder_note
        DocumentCategoryKeys.MEDICAL  -> R.string.category_folder_medical
        DocumentCategoryKeys.BANK     -> R.string.category_folder_bank
        DocumentCategoryKeys.INSURANCE -> R.string.category_folder_insurance
        DocumentCategoryKeys.OFFICIAL_LETTER -> R.string.category_folder_official_letter
        DocumentCategoryKeys.CAR -> R.string.category_folder_car
        DocumentCategoryKeys.WORK -> R.string.category_folder_work
        DocumentCategoryKeys.OTHER    -> R.string.category_folder_other
        else                            -> null
    }
}
