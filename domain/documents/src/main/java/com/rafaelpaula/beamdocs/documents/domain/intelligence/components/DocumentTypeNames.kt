package com.rafaelpaula.beamdocs.documents.domain.intelligence.components

import com.rafaelpaula.beamdocs.documents.domain.intelligence.DocumentType

internal object DocumentTypeNames {

    fun forLanguage(type: DocumentType, language: String?): String = when (language) {
        "de" -> german(type)
        "pl" -> polish(type)
        "fr" -> french(type)
        "es" -> spanish(type)
        "it" -> italian(type)
        "pt" -> portuguese(type)
        "nl" -> dutch(type)
        else -> english(type)
    }

    private fun polish(type: DocumentType): String = when (type) {
        DocumentType.INVOICE -> "Faktura"
        DocumentType.RECEIPT -> "Paragon"
        DocumentType.CONTRACT -> "Umowa"
        DocumentType.TAX -> "Podatek"
        DocumentType.INSURANCE -> "Ubezpieczenie"
        DocumentType.OFFICIAL_LETTER -> "Pismo"
        DocumentType.MEDICAL -> "Medyczne"
        DocumentType.BANK -> "Bank"
        DocumentType.CAR -> "Auto"
        DocumentType.WORK -> "Praca"
        DocumentType.HOUSING_FEES -> "Oplaty mieszkaniowe"
        DocumentType.NOTE -> "Notatka"
        DocumentType.OTHER -> "Dokument"
    }

    private fun english(type: DocumentType): String = when (type) {
        DocumentType.INVOICE -> "Invoice"
        DocumentType.RECEIPT -> "Receipt"
        DocumentType.CONTRACT -> "Contract"
        DocumentType.TAX -> "Tax"
        DocumentType.INSURANCE -> "Insurance"
        DocumentType.OFFICIAL_LETTER -> "Letter"
        DocumentType.MEDICAL -> "Medical"
        DocumentType.BANK -> "Bank"
        DocumentType.CAR -> "Car"
        DocumentType.WORK -> "Work"
        DocumentType.HOUSING_FEES -> "Housing Fees"
        DocumentType.NOTE -> "Note"
        DocumentType.OTHER -> "Document"
    }

    private fun german(type: DocumentType): String = when (type) {
        DocumentType.INVOICE -> "Rechnung"
        DocumentType.RECEIPT -> "Beleg"
        DocumentType.CONTRACT -> "Vertrag"
        DocumentType.TAX -> "Steuer"
        DocumentType.INSURANCE -> "Versicherung"
        DocumentType.OFFICIAL_LETTER -> "Schreiben"
        DocumentType.MEDICAL -> "Medizinisch"
        DocumentType.BANK -> "Bank"
        DocumentType.CAR -> "Auto"
        DocumentType.WORK -> "Arbeit"
        DocumentType.HOUSING_FEES -> "Wohnkosten"
        DocumentType.NOTE -> "Notiz"
        DocumentType.OTHER -> "Dokument"
    }

    private fun french(type: DocumentType): String = when (type) {
        DocumentType.INVOICE -> "Facture"
        DocumentType.RECEIPT -> "Ticket"
        DocumentType.CONTRACT -> "Contrat"
        DocumentType.TAX -> "Impot"
        DocumentType.INSURANCE -> "Assurance"
        DocumentType.OFFICIAL_LETTER -> "Lettre"
        DocumentType.MEDICAL -> "Medical"
        DocumentType.BANK -> "Banque"
        DocumentType.CAR -> "Auto"
        DocumentType.WORK -> "Travail"
        DocumentType.HOUSING_FEES -> "Charges logement"
        DocumentType.NOTE -> "Note"
        DocumentType.OTHER -> "Document"
    }

    private fun spanish(type: DocumentType): String = when (type) {
        DocumentType.INVOICE -> "Factura"
        DocumentType.RECEIPT -> "Recibo"
        DocumentType.CONTRACT -> "Contrato"
        DocumentType.TAX -> "Impuesto"
        DocumentType.INSURANCE -> "Seguro"
        DocumentType.OFFICIAL_LETTER -> "Carta"
        DocumentType.MEDICAL -> "Medico"
        DocumentType.BANK -> "Banco"
        DocumentType.CAR -> "Auto"
        DocumentType.WORK -> "Trabajo"
        DocumentType.HOUSING_FEES -> "Gastos vivienda"
        DocumentType.NOTE -> "Nota"
        DocumentType.OTHER -> "Documento"
    }

    private fun italian(type: DocumentType): String = when (type) {
        DocumentType.INVOICE -> "Fattura"
        DocumentType.RECEIPT -> "Ricevuta"
        DocumentType.CONTRACT -> "Contratto"
        DocumentType.TAX -> "Imposta"
        DocumentType.INSURANCE -> "Assicurazione"
        DocumentType.OFFICIAL_LETTER -> "Lettera"
        DocumentType.MEDICAL -> "Medico"
        DocumentType.BANK -> "Banca"
        DocumentType.CAR -> "Auto"
        DocumentType.WORK -> "Lavoro"
        DocumentType.HOUSING_FEES -> "Spese casa"
        DocumentType.NOTE -> "Nota"
        DocumentType.OTHER -> "Documento"
    }

    private fun portuguese(type: DocumentType): String = when (type) {
        DocumentType.INVOICE -> "Fatura"
        DocumentType.RECEIPT -> "Recibo"
        DocumentType.CONTRACT -> "Contrato"
        DocumentType.TAX -> "Imposto"
        DocumentType.INSURANCE -> "Seguro"
        DocumentType.OFFICIAL_LETTER -> "Carta"
        DocumentType.MEDICAL -> "Medico"
        DocumentType.BANK -> "Banco"
        DocumentType.CAR -> "Auto"
        DocumentType.WORK -> "Trabalho"
        DocumentType.HOUSING_FEES -> "Despesas habitacao"
        DocumentType.NOTE -> "Nota"
        DocumentType.OTHER -> "Documento"
    }

    private fun dutch(type: DocumentType): String = when (type) {
        DocumentType.INVOICE -> "Factuur"
        DocumentType.RECEIPT -> "Kassabon"
        DocumentType.CONTRACT -> "Contract"
        DocumentType.TAX -> "Belasting"
        DocumentType.INSURANCE -> "Verzekering"
        DocumentType.OFFICIAL_LETTER -> "Brief"
        DocumentType.MEDICAL -> "Medisch"
        DocumentType.BANK -> "Bank"
        DocumentType.CAR -> "Auto"
        DocumentType.WORK -> "Werk"
        DocumentType.HOUSING_FEES -> "Woonkosten"
        DocumentType.NOTE -> "Notitie"
        DocumentType.OTHER -> "Document"
    }
}
