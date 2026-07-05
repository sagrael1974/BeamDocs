package com.rafaelpaula.beamdocs.documents.ui.mapper

import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.documents.domain.classifier.DocumentClassifier

/**
 * Maps stable category keys (from [DocumentClassifier]) to string resource IDs.
 *
 * Category labels live here, in the UI layer – not in the domain classifier.
 * The domain classifier only knows stable keys like "invoice", "receipt", etc.
 */
object CategoryLabelMapper {

    /**
     * Returns the [R.string] resource ID for a given category key,
     * or null if the key is unknown.
     */
    fun labelResForKey(categoryKey: String?): Int? = when (categoryKey) {
        DocumentClassifier.KEY_INVOICE  -> R.string.category_invoice
        DocumentClassifier.KEY_CONTRACT -> R.string.category_contract
        DocumentClassifier.KEY_RECEIPT  -> R.string.category_receipt
        DocumentClassifier.KEY_TAX      -> R.string.category_tax
        DocumentClassifier.KEY_NOTE     -> R.string.category_note
        DocumentClassifier.KEY_MEDICAL  -> R.string.category_medical
        DocumentClassifier.KEY_BANK     -> R.string.category_bank
        DocumentClassifier.KEY_INSURANCE -> R.string.category_insurance
        DocumentClassifier.KEY_OFFICIAL_LETTER -> R.string.category_official_letter
        DocumentClassifier.KEY_CAR -> R.string.category_car
        DocumentClassifier.KEY_WORK -> R.string.category_work
        DocumentClassifier.KEY_OTHER    -> R.string.category_other
        else                            -> null
    }

    /**
     * Returns the suggested folder name resource ID for a category key,
     * i.e. the folder that Smart Organization would propose creating.
     */
    fun folderNameResForKey(categoryKey: String?): Int? = when (categoryKey) {
        DocumentClassifier.KEY_INVOICE  -> R.string.category_folder_invoice
        DocumentClassifier.KEY_CONTRACT -> R.string.category_folder_contract
        DocumentClassifier.KEY_RECEIPT  -> R.string.category_folder_receipt
        DocumentClassifier.KEY_TAX      -> R.string.category_folder_tax
        DocumentClassifier.KEY_NOTE     -> R.string.category_folder_note
        DocumentClassifier.KEY_MEDICAL  -> R.string.category_folder_medical
        DocumentClassifier.KEY_BANK     -> R.string.category_folder_bank
        DocumentClassifier.KEY_INSURANCE -> R.string.category_folder_insurance
        DocumentClassifier.KEY_OFFICIAL_LETTER -> R.string.category_folder_official_letter
        DocumentClassifier.KEY_CAR -> R.string.category_folder_car
        DocumentClassifier.KEY_WORK -> R.string.category_folder_work
        DocumentClassifier.KEY_OTHER    -> R.string.category_folder_other
        else                            -> null
    }
}
