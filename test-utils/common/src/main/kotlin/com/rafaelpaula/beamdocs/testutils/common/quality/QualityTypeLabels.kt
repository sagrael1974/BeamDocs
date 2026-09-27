package com.rafaelpaula.beamdocs.testutils.common.quality

/**
 * The harness's own generic type labels per app language, kept apart from production
 * `DocumentTypeNames` so a generic-type expectation cannot be satisfied by whatever the
 * generator happens to print. Display spelling keeps accents; a product label that drops them
 * is reported as a mismatch, not silently accepted.
 */
object QualityTypeLabels {
    private val labels: Map<QualityLanguage, Map<String, String>> = mapOf(
        QualityLanguage.EN to mapOf(
            "INVOICE" to "Invoice", "RECEIPT" to "Receipt", "CONTRACT" to "Contract", "TAX" to "Tax",
            "INSURANCE" to "Insurance", "OFFICIAL_LETTER" to "Letter", "MEDICAL" to "Medical",
            "BANK" to "Bank", "CAR" to "Car", "WORK" to "Work", "HOUSING_FEES" to "Housing Fees",
            "NOTE" to "Note", "OTHER" to "Document"
        ),
        QualityLanguage.PL to mapOf(
            "INVOICE" to "Faktura", "RECEIPT" to "Paragon", "CONTRACT" to "Umowa", "TAX" to "Podatek",
            "INSURANCE" to "Ubezpieczenie", "OFFICIAL_LETTER" to "Pismo", "MEDICAL" to "Medyczne",
            "BANK" to "Bank", "CAR" to "Auto", "WORK" to "Praca", "HOUSING_FEES" to "Opłaty mieszkaniowe",
            "NOTE" to "Notatka", "OTHER" to "Dokument"
        ),
        QualityLanguage.DE to mapOf(
            "INVOICE" to "Rechnung", "RECEIPT" to "Beleg", "CONTRACT" to "Vertrag", "TAX" to "Steuer",
            "INSURANCE" to "Versicherung", "OFFICIAL_LETTER" to "Schreiben", "MEDICAL" to "Medizinisch",
            "BANK" to "Bank", "CAR" to "Auto", "WORK" to "Arbeit", "HOUSING_FEES" to "Wohnkosten",
            "NOTE" to "Notiz", "OTHER" to "Dokument"
        ),
        QualityLanguage.ES to mapOf(
            "INVOICE" to "Factura", "RECEIPT" to "Recibo", "CONTRACT" to "Contrato", "TAX" to "Impuesto",
            "INSURANCE" to "Seguro", "OFFICIAL_LETTER" to "Carta", "MEDICAL" to "Médico",
            "BANK" to "Banco", "CAR" to "Auto", "WORK" to "Trabajo", "HOUSING_FEES" to "Gastos de vivienda",
            "NOTE" to "Nota", "OTHER" to "Documento"
        ),
        QualityLanguage.FR to mapOf(
            "INVOICE" to "Facture", "RECEIPT" to "Ticket", "CONTRACT" to "Contrat", "TAX" to "Impôt",
            "INSURANCE" to "Assurance", "OFFICIAL_LETTER" to "Lettre", "MEDICAL" to "Médical",
            "BANK" to "Banque", "CAR" to "Auto", "WORK" to "Travail", "HOUSING_FEES" to "Charges logement",
            "NOTE" to "Note", "OTHER" to "Document"
        ),
        QualityLanguage.IT to mapOf(
            "INVOICE" to "Fattura", "RECEIPT" to "Ricevuta", "CONTRACT" to "Contratto", "TAX" to "Imposta",
            "INSURANCE" to "Assicurazione", "OFFICIAL_LETTER" to "Lettera", "MEDICAL" to "Medico",
            "BANK" to "Banca", "CAR" to "Auto", "WORK" to "Lavoro", "HOUSING_FEES" to "Spese casa",
            "NOTE" to "Nota", "OTHER" to "Documento"
        ),
        QualityLanguage.PT to mapOf(
            "INVOICE" to "Fatura", "RECEIPT" to "Recibo", "CONTRACT" to "Contrato", "TAX" to "Imposto",
            "INSURANCE" to "Seguro", "OFFICIAL_LETTER" to "Carta", "MEDICAL" to "Médico",
            "BANK" to "Banco", "CAR" to "Auto", "WORK" to "Trabalho", "HOUSING_FEES" to "Despesas de habitação",
            "NOTE" to "Nota", "OTHER" to "Documento"
        ),
        QualityLanguage.NL to mapOf(
            "INVOICE" to "Factuur", "RECEIPT" to "Kassabon", "CONTRACT" to "Contract", "TAX" to "Belasting",
            "INSURANCE" to "Verzekering", "OFFICIAL_LETTER" to "Brief", "MEDICAL" to "Medisch",
            "BANK" to "Bank", "CAR" to "Auto", "WORK" to "Werk", "HOUSING_FEES" to "Woonkosten",
            "NOTE" to "Notitie", "OTHER" to "Document"
        )
    )

    val typeKeys: Set<String> get() = labels.getValue(QualityLanguage.EN).keys

    fun label(language: QualityLanguage, typeKey: String): String =
        labels.getValue(language).getValue(typeKey)

    /** The type key whose app-language label equals [name], or null. */
    fun typeKeyFor(language: QualityLanguage, name: String): String? =
        labels.getValue(language).entries.firstOrNull { QualityMatchKey.same(it.value, name) }?.key
}
