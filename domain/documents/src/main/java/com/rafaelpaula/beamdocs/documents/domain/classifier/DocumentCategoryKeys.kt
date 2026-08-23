package com.rafaelpaula.beamdocs.documents.domain.classifier

/**
 * Stable category keys persisted with documents and consumed by folder and UI policies.
 *
 * These values are a compatibility contract; changing one would break existing documents.
 */
object DocumentCategoryKeys {
    const val INVOICE = "invoice"
    const val CONTRACT = "contract"
    const val RECEIPT = "receipt"
    const val TAX = "tax"
    const val NOTE = "note"
    const val MEDICAL = "medical"
    const val BANK = "bank"
    const val INSURANCE = "insurance"
    const val OFFICIAL_LETTER = "official_letter"
    const val CAR = "car"
    const val WORK = "work"
    const val OTHER = "other"
}
