package com.rafaelpaula.beamdocs.documents.domain.intelligence

import com.rafaelpaula.beamdocs.documents.domain.classifier.DocumentCategoryKeys

/**
 * Internal document types for the Intelligence pipeline.
 * Each type maps to a stable [categoryKey] used in the database and UI.
 */
enum class DocumentType(val categoryKey: String) {
    INVOICE(DocumentCategoryKeys.INVOICE),
    RECEIPT(DocumentCategoryKeys.RECEIPT),
    CONTRACT(DocumentCategoryKeys.CONTRACT),
    TAX(DocumentCategoryKeys.TAX),
    NOTE(DocumentCategoryKeys.NOTE),
    
    // Intelligence types map to stable category keys used by folders and UI.
    INSURANCE(DocumentCategoryKeys.INSURANCE),
    OFFICIAL_LETTER(DocumentCategoryKeys.OFFICIAL_LETTER),
    MEDICAL(DocumentCategoryKeys.MEDICAL),
    BANK(DocumentCategoryKeys.BANK),
    CAR(DocumentCategoryKeys.CAR),
    WORK(DocumentCategoryKeys.WORK),
    HOUSING_FEES(DocumentCategoryKeys.RECEIPT),
    
    OTHER(DocumentCategoryKeys.OTHER)
}
