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
    
    // New types mapped to "other" for Phase 1 (MVP)
    INSURANCE(DocumentClassifier.KEY_OTHER),
    OFFICIAL_LETTER(DocumentClassifier.KEY_OTHER),
    MEDICAL(DocumentClassifier.KEY_OTHER),
    BANK(DocumentClassifier.KEY_OTHER),
    CAR(DocumentClassifier.KEY_OTHER),
    WORK(DocumentClassifier.KEY_OTHER),
    
    OTHER(DocumentClassifier.KEY_OTHER)
}
