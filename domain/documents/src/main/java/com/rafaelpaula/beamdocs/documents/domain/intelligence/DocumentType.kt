package com.rafaelpaula.beamdocs.documents.domain.intelligence

import com.rafaelpaula.beamdocs.documents.domain.classifier.DocumentClassifier

/**
 * Internal document types for the Intelligence pipeline.
 * Each type maps to a stable [categoryKey] used in the database and UI.
 */
enum class DocumentType(val categoryKey: String) {
    INVOICE(DocumentClassifier.KEY_INVOICE),
    RECEIPT(DocumentClassifier.KEY_RECEIPT),
    CONTRACT(DocumentClassifier.KEY_CONTRACT),
    TAX(DocumentClassifier.KEY_TAX),
    NOTE(DocumentClassifier.KEY_NOTE),
    
    // Intelligence types map to stable category keys used by folders and UI.
    INSURANCE(DocumentClassifier.KEY_INSURANCE),
    OFFICIAL_LETTER(DocumentClassifier.KEY_OFFICIAL_LETTER),
    MEDICAL(DocumentClassifier.KEY_MEDICAL),
    BANK(DocumentClassifier.KEY_BANK),
    CAR(DocumentClassifier.KEY_CAR),
    WORK(DocumentClassifier.KEY_WORK),
    HOUSING_FEES(DocumentClassifier.KEY_RECEIPT),
    
    OTHER(DocumentClassifier.KEY_OTHER)
}
