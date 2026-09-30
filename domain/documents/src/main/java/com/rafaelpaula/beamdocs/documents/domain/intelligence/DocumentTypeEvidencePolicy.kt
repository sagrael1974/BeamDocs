package com.rafaelpaula.beamdocs.documents.domain.intelligence

import com.rafaelpaula.beamdocs.documents.domain.intelligence.components.ReceiptQualityGuards

/**
 * Minimum evidence packs for user-facing Smart Recognition.
 *
 * Raw OCR/entity values stay outside this policy. It only reads stable rule
 * keys and typed evidence markers that are already safe for diagnostics.
 */
object DocumentTypeEvidencePolicy {

    fun hasMinimumEvidencePack(candidate: DocumentCandidate): Boolean {
        if (candidate.type == DocumentType.OTHER) return false

        val evidence = candidate.positiveEvidenceForType()
        val keys = evidence.map { it.text }.toSet()
        val evidenceTypes = evidence.map { it.evidenceType }.toSet()

        return when (candidate.type) {
            DocumentType.INVOICE -> keys.hasAny(INVOICE_ANCHORS) &&
                evidence.distinctSignalGroupCount(INVOICE_SIGNAL_GROUPS) >= 2
            DocumentType.RECEIPT -> keys.hasAny(RECEIPT_ANCHORS)
            DocumentType.BANK -> keys.hasAny(BANK_ANCHORS)
            DocumentType.INSURANCE -> keys.hasAny(INSURANCE_ANCHORS)
            DocumentType.OFFICIAL_LETTER -> keys.hasAny(OFFICIAL_ANCHORS)
            DocumentType.TAX -> keys.hasAny(TAX_ANCHORS)
            DocumentType.MEDICAL -> keys.hasAny(MEDICAL_ANCHORS)
            DocumentType.CAR -> keys.hasAny(CAR_ANCHORS)
            DocumentType.HOUSING_FEES -> keys.hasAny(HOUSING_ANCHORS)
            DocumentType.CONTRACT -> keys.hasAny(CONTRACT_ANCHORS)
            DocumentType.WORK -> keys.hasAny(WORK_ANCHORS)
            DocumentType.NOTE -> keys.hasAny(NOTE_ANCHORS)
            DocumentType.OTHER -> false
        } || EvidenceType.ISSUER_MATCH in evidenceTypes && candidate.type in ISSUER_ANCHORED_TYPES
    }

    fun strongConflictsFor(
        type: DocumentType,
        text: OcrDocumentText,
        evidence: List<EvidenceItem>
    ): List<EvidencePenalty> {
        val normalizedText = text.matchingReady
        val penalties = mutableListOf<EvidencePenalty>()

        if (type == DocumentType.INVOICE) {
            if (hasProFormaOrOfferContext(normalizedText)) {
                penalties += strongConflict(
                    type = type,
                    reason = "Invoice-like terms appear in pro forma or offer context",
                    key = "pro_forma_or_offer"
                )
            }
            if (hasReceiptContext(normalizedText) && !hasDirectInvoiceAnchor(evidence)) {
                penalties += strongConflict(
                    type = type,
                    reason = "Receipt context should not become an invoice from tax identifiers alone",
                    key = "receipt_tax_identifier"
                )
            }
        }

        if (type == DocumentType.OFFICIAL_LETTER && ReceiptQualityGuards.hasStrongReceiptContext(text)) {
            penalties += strongConflict(
                type = type,
                reason = "Receipt sales context should not become an official letter",
                key = "receipt_context_blocks_letter"
            )
        }

        if (type == DocumentType.BANK && hasOnlyGenericBankEvidence(evidence)) {
            penalties += strongConflict(
                type = type,
                reason = "Generic bank account identifiers are not enough for a bank document",
                key = "generic_bank_identifier_only"
            )
        }

        return penalties
    }

    private fun DocumentCandidate.positiveEvidenceForType(): List<EvidenceItem> =
        evidence.filter { it.documentType == type && it.weight > 0f }

    private fun Set<String>.hasAny(anchors: Set<String>): Boolean =
        any { key -> key in anchors }

    private fun List<EvidenceItem>.distinctSignalGroupCount(groups: List<Set<String>>): Int =
        groups.count { group -> any { it.text in group } }

    private fun hasProFormaOrOfferContext(text: String): Boolean =
        PRO_FORMA_OR_OFFER_TERMS.any(text::contains)

    private fun hasReceiptContext(text: String): Boolean =
        RECEIPT_ANCHORS.any(text::contains)

    private fun hasDirectInvoiceAnchor(evidence: List<EvidenceItem>): Boolean =
        evidence.any {
            it.documentType == DocumentType.INVOICE &&
                it.text in DIRECT_INVOICE_ANCHORS &&
                it.weight > 0f
        }

    private fun hasOnlyGenericBankEvidence(evidence: List<EvidenceItem>): Boolean {
        val bankKeys = evidence
            .filter { it.documentType == DocumentType.BANK && it.weight > 0f }
            .map { it.text }
            .toSet()

        return bankKeys.isNotEmpty() && bankKeys.all { it in GENERIC_BANK_IDENTIFIER_KEYS }
    }

    private fun strongConflict(
        type: DocumentType,
        reason: String,
        key: String
    ): EvidencePenalty =
        EvidencePenalty(
            type = type,
            reason = reason,
            weight = -SmartRecognitionThresholds.STRONG_CONFLICT_WEIGHT,
            text = key
        )

    private val DIRECT_INVOICE_ANCHORS = setOf(
        "faktura vat",
        "faktura",
        "invoice",
        "rechnung",
        "rechnungsnummer",
        "rechnungsdatum",
        "rechnungsbetrag",
        "invoice no",
        "facture",
        "factura",
        "fattura",
        "fatura",
        "factuur"
    )

    private val INVOICE_ANCHORS = DIRECT_INVOICE_ANCHORS + setOf(
        "dowod wplaty",
        "wplata na wezwanie",
        "zarzad komunikacji miejskiej"
    )

    private val INVOICE_SIGNAL_GROUPS = listOf(
        INVOICE_ANCHORS,
        setOf("nip", "tax id", "vat", "tva", "btw", "partita iva"),
        setOf("AMOUNT", "REFERENCE"),
        setOf("PAYMENT", "TABLE_LIKE"),
        setOf("bitte zahlen")
    )

    private val RECEIPT_ANCHORS = setOf(
        "paragon",
        "receipt",
        "quittung",
        "kassenbon",
        "ticket",
        "recibo",
        "ricevuta",
        "bonnetje",
        "kassabon",
        "beleg"
    )

    private val BANK_ANCHORS = setOf(
        "dyspozycja wkladow",
        "account statement",
        "kundendaten mit auslandsbezug",
        "rachunk.*bankow",
        "bnp paribas",
        "ing-diba",
        "ing-dibo",
        "ing-di8o",
        "kontoauszug",
        "umsatzdetails",
        "uberweisung",
        "releve de compte",
        "extracto bancario",
        "estratto conto",
        "extrato bancario",
        "rekeningafschrift",
        "wyciag z rachunku",
        "extracto de cuenta",
        "extrato de conta",
        "transfer confirmation",
        "potwierdzenie przelewu",
        "justificante de transferencia",
        "confirmation de virement",
        "conferma di bonifico",
        "comprovativo de transferencia",
        "bevestiging overboeking"
    )

    private val INSURANCE_ANCHORS = setOf(
        "interrisk",
        "bezpieczny dom",
        "ubezpieczenie",
        "polisa",
        "insurance",
        "policy",
        "versicherung",
        "versicherungsnummer",
        "assurance",
        "seguro",
        "assicurazione",
        "verzekering"
    )

    private val OFFICIAL_ANCHORS = setOf(
        "pelnomocnictwo pocztowe",
        "pelno?n?mocn\\w*\\s+poczt\\w*",
        "pelnomocnictwo",
        "upowaznienie",
        "big infomonitor",
        "rejestru dluznikow big",
        "powiadomienie o wpisaniu",
        "verwarnung mit anhorung",
        "verwarnung",
        "zahlungsaufforderung",
        "tatvorwurf",
        "kontrollentgelt",
        "vertragsstrafe",
        "bussgeldstelle",
        "buĂźgeldstelle",
        "ordnungswidrigkeit"
    )

    private val TAX_ANCHORS = setOf(
        "urzad skarbowy",
        "finanzamt",
        "steuerbescheid",
        "podatek",
        "tax office",
        "income tax",
        "fatca crs",
        "fatca",
        "crs",
        "self-certification",
        "centre des impots",
        "hacienda",
        "agenzia entrate",
        "autoridade tributaria",
        "belastingdienst",
        "property tax",
        "podatku od nieruchomosci",
        "podatek od nieruchomosci",
        "grundsteuer",
        "impuesto de bienes inmuebles",
        "impuesto sobre bienes inmuebles",
        "taxe fonciere",
        "imposta municipale",
        "imposto municipal sobre imoveis",
        "onroerendezaakbelasting"
    )

    private val MEDICAL_ANCHORS = setOf(
        "eskierowanie",
        "skierowanie",
        "pracownia diagnostyczna",
        "pracowni diagnostycznej",
        "pracownia tomografii komputerowej",
        "tomografii komputerowej",
        "diagnostycznej",
        "klinika",
        "otolaryngologiczny",
        "karta wizyty",
        "panda med",
        "pacjent",
        "lekarz",
        "przychodnia",
        "szpital",
        "patient",
        "doctor",
        "clinic",
        "arzt",
        "praxis"
    )

    private val CAR_ANCHORS = setOf("samochod", "auto")

    private val HOUSING_ANCHORS = setOf(
        "miesieczny wymiar oplat",
        "biuro obslugi nieruchomosci",
        "administraca domow",
        "administracja domow",
        "zarzad budynkow komunalnych",
        "rozliczenie zuzycia mediow",
        "oplat zaliczkowych",
        "zawiadomienie o wysokosci oplat",
        "wymiarze oplat",
        "eksploatacja i media",
        "ogolem oplaty",
        "wspolnota",
        "fundusz remontowy",
        "nebenkosten",
        "hausgeld",
        "betriebskosten"
    )

    private val CONTRACT_ANCHORS = setOf("umowa", "contract", "agreement", "vertrag")

    private val WORK_ANCHORS = setOf(
        "zatrudnienie",
        "pracodawca",
        "vermittlungsvorschlag",
        "agentur fur arbeit",
        "agentur fuer arbeit",
        "stellenangebot",
        "arbeitgeber",
        "arbeitsplatz"
    )

    private val NOTE_ANCHORS = setOf("notatka", "note")

    private val ISSUER_ANCHORED_TYPES = setOf(
        DocumentType.BANK,
        DocumentType.INSURANCE,
        DocumentType.OFFICIAL_LETTER,
        DocumentType.HOUSING_FEES
    )

    private val PRO_FORMA_OR_OFFER_TERMS = setOf(
        "pro forma",
        "proforma",
        "oferta",
        "angebot",
        "offer",
        "quotation",
        "quote",
        "kostenvoranschlag"
    )

    private val GENERIC_BANK_IDENTIFIER_KEYS = setOf(
        "bank",
        "konto",
        "iban",
        "swift",
        "IBAN",
        "BANK_ACCOUNT"
    )
}
