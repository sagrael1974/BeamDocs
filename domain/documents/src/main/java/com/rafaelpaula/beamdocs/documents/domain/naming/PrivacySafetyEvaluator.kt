package com.rafaelpaula.beamdocs.documents.domain.naming

import java.util.Locale
import javax.inject.Inject

class PrivacySafetyEvaluator @Inject constructor() {

    fun evaluate(
        value: String,
        fieldKey: String = FIELD_GENERIC
    ): FieldCandidate<String> {
        val categories = forbiddenCategories(value, fieldKey)
        val band = when {
            categories.isEmpty() -> PrivacySafetyBand.HIGH
            categories.all { it == ForbiddenNameCategory.PERSON_NAME } -> PrivacySafetyBand.MEDIUM
            else -> PrivacySafetyBand.LOW
        }
        val score = when (band) {
            PrivacySafetyBand.HIGH -> 1f
            PrivacySafetyBand.MEDIUM -> 0.55f
            PrivacySafetyBand.LOW -> 0f
        }

        return FieldCandidate(
            value = value,
            fieldKey = fieldKey,
            privacySafety = PrivacySafetyScore(
                value = score,
                band = band,
                reasonCodes = categories.mapTo(mutableSetOf()) { it.name }
            ),
            semanticConfidence = SemanticConfidenceScore(
                value = 1f,
                band = SemanticConfidenceBand.HIGH
            ),
            forbiddenCategories = categories
        )
    }

    fun isSafeForPrivateName(value: String, fieldKey: String = FIELD_GENERIC): Boolean =
        evaluate(value, fieldKey).privacySafety.band == PrivacySafetyBand.HIGH

    private fun forbiddenCategories(value: String, fieldKey: String): Set<ForbiddenNameCategory> {
        val categories = linkedSetOf<ForbiddenNameCategory>()
        val normalized = value.lowercase(Locale.US)
        val compact = normalized.replace(Regex("[^a-z0-9]"), "")
        val digitTokens = value.split(DIGIT_TOKEN_SEPARATOR).filter { it.isNotBlank() }
        val valueWithoutDates = DATE_PATTERN.replace(value, " ")

        if (normalized.contains("redacted")) {
            categories += ForbiddenNameCategory.REDACTED_TOKEN
        }
        if (EMAIL_PATTERN.containsMatchIn(value)) {
            categories += ForbiddenNameCategory.EMAIL
        }
        if (IBAN_PATTERN.containsMatchIn(value) || compact.contains("iban")) {
            categories += ForbiddenNameCategory.IBAN
        }
        if (GOV_ID_MARKERS.any { compact.contains(it) }) {
            categories += ForbiddenNameCategory.GOV_ID
        }
        if (MEDICAL_ID_MARKERS.any { compact.contains(it) }) {
            categories += ForbiddenNameCategory.MEDICAL_IDENTIFIER
        }
        if (AMOUNT_PATTERN.containsMatchIn(valueWithoutDates)) {
            categories += ForbiddenNameCategory.AMOUNT
        }
        if (
            digitTokens.any { token -> token.count(Char::isDigit) >= ACCOUNT_NUMBER_DIGIT_THRESHOLD } ||
            PAYMENT_CARD_PATTERN.containsMatchIn(value)
        ) {
            categories += ForbiddenNameCategory.ACCOUNT_NUMBER
        }
        if (looksLikeLongIdentifier(value)) {
            categories += ForbiddenNameCategory.LONG_IDENTIFIER
        }
        // An issuer line that carries a title-family word (`Auto Servicebericht`) is a misread header, not a person.
        if (fieldKey == FIELD_ISSUER && looksLikePersonName(value) && !looksLikeInstitutionName(value) &&
            !DocumentTitleVocabulary.hasFamilyWord(value)
        ) {
            categories += ForbiddenNameCategory.PERSON_NAME
        }
        // A title candidate shaped like a name is a person unless it carries a title-family word,
        // so `Anna Testowska` is refused while `Allgemeine Geschäftsbedingungen` stays a title.
        if (fieldKey == FIELD_TITLE && looksLikePersonName(value) && !DocumentTitleVocabulary.hasFamilyWord(value)) {
            categories += ForbiddenNameCategory.PERSON_NAME
        }

        return categories
    }

    private fun looksLikeLongIdentifier(value: String): Boolean {
        val words = value.split(Regex("\\s+")).filter { it.isNotBlank() }
        if (words.size > 1) return false

        val compact = value.replace(Regex("[^A-Za-z0-9]"), "")
        return compact.length >= LONG_IDENTIFIER_LENGTH &&
            compact.any(Char::isLetter) &&
            compact.any(Char::isDigit)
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

    /**
     * An issuer carries an institution or company word as a whole word (`Gemeente Nieuwveld`,
     * `Acme S.A.`) or as the end of a compound (`Stadtverwaltung`, `Finanzamt`). Markers never
     * match inside a word, so `Agata` or `Barbara` stay person names.
     */
    private fun looksLikeInstitutionName(value: String): Boolean {
        val words = NamingTextKeys.dictionaryKey(value)
            .split(WHITESPACE)
            .map { word -> word.filter(Char::isLetterOrDigit) }
            .filter { it.isNotEmpty() }
        return words.any { word ->
            word in INSTITUTION_WORDS || INSTITUTION_COMPOUND_ENDINGS.any { word.length > it.length && word.endsWith(it) }
        } || words.windowed(2).any { (first, second) -> "$first$second" in INSTITUTION_WORDS }
    }

    companion object {
        const val FIELD_GENERIC = "generic"
        const val FIELD_ISSUER = "issuer"
        /** A concrete title candidate before it is chosen. */
        const val FIELD_TITLE = "title"

        /** The rendered name, built only from candidates that already passed their own field checks. */
        const val FIELD_SUGGESTED_NAME = "suggested_name"
        const val FIELD_DOCUMENT_NUMBER = "document_number"
        const val FIELD_DOCUMENT_DATE = "document_date"
        const val FIELD_AMOUNT = "amount"

        private const val ACCOUNT_NUMBER_DIGIT_THRESHOLD = 11
        private const val LONG_IDENTIFIER_LENGTH = 12

        private val DIGIT_TOKEN_SEPARATOR = Regex("\\s+")
        private val EMAIL_PATTERN = Regex("[A-Z0-9._%+-]+@[A-Z0-9.-]+\\.[A-Z]{2,}", RegexOption.IGNORE_CASE)
        private val IBAN_PATTERN = Regex("\\b[A-Z]{2}\\d{2}(?:[\\s-]?[A-Z0-9]){10,30}\\b", RegexOption.IGNORE_CASE)
        private val DATE_PATTERN = Regex(
            "\\b(?:\\d{4}[-/.]\\d{1,2}[-/.]\\d{1,2}|\\d{1,2}[-/.]\\d{1,2}[-/.]\\d{2,4})\\b"
        )
        private val AMOUNT_PATTERN = Regex("\\b\\d+[,.]\\d{2}\\s?(?:pln|eur|usd|gbp|chf|zl|zloty|euro)?\\b", RegexOption.IGNORE_CASE)
        private val PAYMENT_CARD_PATTERN = Regex("\\b(?:\\d{4}[ -]?){3}\\d{4}\\b")

        private val GOV_ID_MARKERS = setOf("pesel", "nip", "regon", "idnumber", "identitynumber")
        private val MEDICAL_ID_MARKERS = setOf("patientid", "patientnumber", "medicalrecord", "mrn")
        private val WHITESPACE = Regex("\\s+")

        /** Whole words in [NamingTextKeys.dictionaryKey] form, punctuation removed (`s.a.` is `sa`). */
        private val INSTITUTION_WORDS = setOf(
            // Legal forms
            "gmbh", "ag", "kg", "ug", "ev", "inc", "ltd", "llc", "plc", "sa", "sp", "spzoo", "sl", "srl", "spa",
            "sarl", "sas", "lda", "bv", "nv",
            // Sector and trade words
            "bank", "banca", "banco", "banque", "bar", "cafe", "insurance", "assurance", "seguro", "seguros",
            "ubezpieczenie", "ubezpieczenia", "clinic", "klinika", "praxis", "med", "service", "services",
            "servicos", "servizi", "agentur", "marche", "taller", "energy", "energia", "energie", "media",
            "telecom", "group", "grupa", "gruppe", "company", "holding",
            // Public bodies and offices
            "council", "city", "county", "municipality", "authority", "office", "department", "agency",
            "urzad", "gmina", "miasta", "starostwo", "poczta", "biuro", "administracja", "zarzad",
            "nieruchomosci", "obslugi", "spoldzielnia", "wspolnota",
            "stadt", "gemeinde", "verwaltung", "finanzamt", "landratsamt", "kreis",
            "ayuntamiento", "agencia", "hacienda", "consejeria", "diputacion",
            "mairie", "prefecture", "caisse", "tresor",
            "comune", "agenzia", "regione", "provincia", "questura",
            "camara", "municipal", "junta", "freguesia", "autoridade", "tributaria",
            "gemeente", "belastingdienst", "provincie", "waterschap"
        )

        /** German compounds name their institution at the end: `Stadtverwaltung`, `Krankenkasse`. */
        private val INSTITUTION_COMPOUND_ENDINGS = setOf(
            "amt", "verwaltung", "werke", "kasse", "versicherung", "bank", "gericht", "behorde"
        )
    }
}
