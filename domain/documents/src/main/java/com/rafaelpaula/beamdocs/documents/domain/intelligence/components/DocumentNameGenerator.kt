package com.rafaelpaula.beamdocs.documents.domain.intelligence.components

import com.rafaelpaula.beamdocs.documents.domain.intelligence.ConfidenceBreakdown
import com.rafaelpaula.beamdocs.documents.domain.intelligence.DocumentEntities
import com.rafaelpaula.beamdocs.documents.domain.intelligence.DocumentType
import com.rafaelpaula.beamdocs.documents.domain.intelligence.RecognitionThresholds
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import javax.inject.Inject

class DocumentNameGenerator @Inject constructor() {

    fun generate(
        type: DocumentType,
        entities: DocumentEntities,
        confidence: ConfidenceBreakdown,
        createdAtMillis: Long
    ): String {
        val date = entities.date ?: SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(createdAtMillis))
        val issuer = entities.issuer
            ?.let { sanitizeIssuer(it) }
            ?.takeUnless(::looksPrivacyUnsafeIssuer)
        val typeName = getTypeName(type, entities.language)
        val documentTitle = entities.documentTitle
            ?.let { sanitize(it) }
            ?.takeUnless(::looksPrivacyUnsafeNamePart)

        val name = when {
            RecognitionThresholds.isDetected(confidence.overall) ->
                DocumentNamingPolicy.highConfidenceParts(type, issuer, typeName, documentTitle, date)
                    .joinToString(" ")
            RecognitionThresholds.isVisible(confidence.overall) ->
                DocumentNamingPolicy.mediumConfidenceParts(type, issuer, typeName, documentTitle, date)
                    .joinToString(" ")
            else ->
                DocumentNamingPolicy.lowConfidenceParts(documentTitle, date)
                    .joinToString(" ")
        }

        return normalizeName(name).take(72).trim()
    }

    private fun getTypeName(type: DocumentType, language: String?): String = when (language) {
        "pl" -> getPolishTypeName(type)
        "fr" -> getFrenchTypeName(type)
        "es" -> getSpanishTypeName(type)
        "it" -> getItalianTypeName(type)
        "pt" -> getPortugueseTypeName(type)
        "nl" -> getDutchTypeName(type)
        else -> getEnglishTypeName(type)
    }

    private fun getPolishTypeName(type: DocumentType): String = when (type) {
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

    private fun getEnglishTypeName(type: DocumentType): String = when (type) {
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

    private fun getFrenchTypeName(type: DocumentType): String = when (type) {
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

    private fun getSpanishTypeName(type: DocumentType): String = when (type) {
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

    private fun getItalianTypeName(type: DocumentType): String = when (type) {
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

    private fun getPortugueseTypeName(type: DocumentType): String = when (type) {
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

    private fun getDutchTypeName(type: DocumentType): String = when (type) {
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

    private fun sanitize(value: String): String {
        return value
            .replace(Regex("[^\\p{L}\\p{N}._-]+"), " ")
            .replace(Regex("\\s+"), " ")
            .replace(Regex("(?i)\\s+s\\s*p\\s*\\.?\\s*(?:z\\s*\\.?\\s*[o0]\\s*\\.?\\s*[o0]\\s*\\.?)?\\s*\\.?$"), "")
            .trim()
    }

    private fun sanitizeIssuer(value: String): String {
        val sanitized = sanitize(value)
        return when {
            sanitized.contains("BNP PARIBAS", ignoreCase = true) -> "BNP PARIBAS"
            sanitized.contains(Regex("(?i)\\bING[-\\s]?(?:DiBa|DiBo|DiRo)?\\b")) -> "ING"
            else -> sanitized
        }
    }

    private fun looksPrivacyUnsafeIssuer(value: String): Boolean =
        looksPrivacyUnsafeNamePart(value) ||
            (looksLikePersonName(value) && !looksLikeInstitutionName(value))

    private fun looksPrivacyUnsafeNamePart(value: String): Boolean {
        val normalized = value.lowercase(Locale.US)
        val compact = normalized.replace(Regex("[^a-z0-9]"), "")
        val digits = value.filter { it.isDigit() }

        return normalized.contains("redacted") ||
            normalized.contains("@") ||
            Regex("\\b[A-Z]{2}\\d{2}[A-Z0-9]{10,30}\\b", RegexOption.IGNORE_CASE).containsMatchIn(value) ||
            digits.length >= 11 ||
            compact.contains("pesel") ||
            compact.contains("iban")
    }

    private fun looksLikePersonName(value: String): Boolean {
        val words = value
            .split(Regex("\\s+"))
            .filter { it.any(Char::isLetter) }
            .filterNot { it.length <= 2 }

        return words.size in 2..3 &&
            words.all { word ->
                word.firstOrNull()?.isUpperCase() == true &&
                    word.drop(1).any(Char::isLowerCase)
            }
    }

    private fun looksLikeInstitutionName(value: String): Boolean {
        val normalized = value.lowercase(Locale.US)
        return listOf(
            "bank",
            "insurance",
            "assurance",
            "seguro",
            "ubezpieczenie",
            "urzad",
            "poczta",
            "clinic",
            "klinika",
            "praxis",
            "med",
            "service",
            "agentur",
            "administracja",
            "zarzad",
            "gmbh",
            "inc",
            "ltd",
            "llc",
            "sp",
            "s.a",
            "ag"
        ).any { normalized.contains(it) }
    }

    private fun normalizeName(value: String): String {
        return value
            .replace(Regex("\\s+"), " ")
            .replace(Regex("(?i)(\\p{L})(20\\d{2}[-/.]\\d{1,2}[-/.]\\d{1,2})"), "$1 $2")
            .replace(Regex("\\b(20\\d{2})[-/.](\\d{1,2})[-/.](\\d{1,2})\\b")) {
                "%s-%02d-%02d".format(
                    Locale.US,
                    it.groupValues[1],
                    it.groupValues[2].toInt(),
                    it.groupValues[3].toInt()
                )
            }
            .trim()
    }

    private fun looksLikeTechnicalCode(value: String): Boolean {
        val compact = value.replace(Regex("[^A-Za-z0-9]"), "")
        return compact.length >= 8 &&
            compact.any { it.isLetter() } &&
            compact.any { it.isDigit() } &&
            compact.count { it.isDigit() } >= 3
    }

    private fun looksLikeDocumentReference(value: String): Boolean {
        val normalized = value.lowercase(Locale.US)
        val compact = normalized.replace(Regex("[^a-z0-9]"), "")
        val blockedFragments = setOf("ered", "erred", "for", "tionality", "seria", "nr", "no")
        return compact.any { it.isDigit() } &&
            compact !in blockedFragments &&
            !normalized.startsWith("redacted")
    }
}
