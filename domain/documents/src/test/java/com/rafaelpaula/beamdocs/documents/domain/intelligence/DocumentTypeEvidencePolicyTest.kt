package com.rafaelpaula.beamdocs.documents.domain.intelligence

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DocumentTypeEvidencePolicyTest {

    @Test
    fun `minimum evidence packs pass for prioritized document types`() {
        listOf(
            candidate(DocumentType.INVOICE, "faktura vat", "nip"),
            candidate(DocumentType.RECEIPT, "paragon"),
            candidate(DocumentType.BANK, "kontoauszug"),
            candidate(DocumentType.INSURANCE, "polisa"),
            candidate(DocumentType.OFFICIAL_LETTER, "pelnomocnictwo"),
            candidate(DocumentType.TAX, "urzad skarbowy"),
            candidate(DocumentType.MEDICAL, "karta wizyty"),
            candidate(DocumentType.CAR, "samochod"),
            candidate(DocumentType.HOUSING_FEES, "miesieczny wymiar oplat"),
            candidate(DocumentType.CONTRACT, "umowa"),
            candidate(DocumentType.WORK, "zatrudnienie")
        ).forEach { candidate ->
            assertTrue(
                "${candidate.type} should satisfy its minimum pack",
                DocumentTypeEvidencePolicy.hasMinimumEvidencePack(candidate)
            )
        }
    }

    @Test
    fun `invoice cannot be created from amount or structure without an invoice anchor`() {
        val candidate = candidate(
            type = DocumentType.INVOICE,
            evidence = listOf(
                evidence(DocumentType.INVOICE, EvidenceType.ENTITY, "AMOUNT"),
                evidence(DocumentType.INVOICE, EvidenceType.STRUCTURE, "PAYMENT")
            )
        )

        assertFalse(DocumentTypeEvidencePolicy.hasMinimumEvidencePack(candidate))
    }

    @Test
    fun `bank cannot be created from iban only`() {
        val candidate = candidate(DocumentType.BANK, "iban")

        assertFalse(DocumentTypeEvidencePolicy.hasMinimumEvidencePack(candidate))
    }

    private fun candidate(
        type: DocumentType,
        vararg keys: String
    ): DocumentCandidate =
        candidate(type, keys.map { evidence(type, EvidenceType.KEYWORD, it) })

    private fun candidate(
        type: DocumentType,
        evidence: List<EvidenceItem>
    ): DocumentCandidate =
        DocumentCandidate(
            type = type,
            score = evidence.sumOf { it.weight.toDouble() }.toFloat(),
            confidence = 0.9f,
            entities = DocumentEntities(),
            evidence = evidence,
            isSelected = true
        )

    private fun evidence(
        type: DocumentType,
        evidenceType: EvidenceType,
        key: String
    ): EvidenceItem =
        EvidenceItem(
            documentType = type,
            evidenceType = evidenceType,
            text = key,
            weight = 4f,
            reason = "Test evidence"
        )
}
