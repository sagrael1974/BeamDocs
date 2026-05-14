package com.rafaelpaula.beamdocs.documents.domain.intelligence.components

import com.rafaelpaula.beamdocs.documents.domain.intelligence.DocumentType
import javax.inject.Inject

class DocumentTypeClassifier @Inject constructor() {
    
    companion object {
        private val KEYWORDS_INVOICE = listOf("faktura", "invoice", "rechnung", "vat", "tax id", "nip")
        private val KEYWORDS_CONTRACT = listOf("umowa", "contract", "agreement", "stipulation", "vertrag")
        private val KEYWORDS_RECEIPT = listOf(
            "rachunek", "receipt", "paragon", "quittung", "beleg", "total", "suma",
            "oplata", "oplaty", "total amount", "gesamtbetrag", "do zaplaty"
        )
        private val KEYWORDS_TAX = listOf("podat", "tax", "steuer", "urzad skarbowy", "finanzamt")
        private val KEYWORDS_INSURANCE = listOf("versicherung", "ubezpieczenie", "polisa", "insurance", "policy")
        private val KEYWORDS_NOTE = listOf("notatka", "note", "notiz")
    }

    data class ClassificationResult(
        val type: DocumentType,
        val confidence: Float
    )

    fun classify(text: TextCleaner.CleanedText): ClassificationResult {
        val scores = mutableMapOf<DocumentType, Float>()
        
        val lines = text.lines
        val lineCount = lines.size
        
        lines.forEachIndexed { index, line ->
            val positionWeight = if (index < lineCount * 0.2) 2.0f else 1.0f
            
            if (KEYWORDS_INVOICE.any { line.contains(it) }) scores[DocumentType.INVOICE] = (scores[DocumentType.INVOICE] ?: 0f) + positionWeight
            if (KEYWORDS_CONTRACT.any { line.contains(it) }) scores[DocumentType.CONTRACT] = (scores[DocumentType.CONTRACT] ?: 0f) + positionWeight
            if (KEYWORDS_RECEIPT.any { line.contains(it) }) scores[DocumentType.RECEIPT] = (scores[DocumentType.RECEIPT] ?: 0f) + positionWeight
            if (KEYWORDS_TAX.any { line.contains(it) }) scores[DocumentType.TAX] = (scores[DocumentType.TAX] ?: 0f) + positionWeight
            if (KEYWORDS_INSURANCE.any { line.contains(it) }) scores[DocumentType.INSURANCE] = (scores[DocumentType.INSURANCE] ?: 0f) + positionWeight
            if (KEYWORDS_NOTE.any { line.contains(it) }) scores[DocumentType.NOTE] = (scores[DocumentType.NOTE] ?: 0f) + positionWeight
        }
        
        val bestEntry = scores.maxByOrNull { it.value }
        
        return if (bestEntry != null && bestEntry.value >= 1.0f) {
            val confidence = (bestEntry.value / 4.0f + 0.2f).coerceAtMost(1.0f)
            ClassificationResult(bestEntry.key, confidence)
        } else {
            ClassificationResult(DocumentType.OTHER, 0.1f)
        }
    }
}
