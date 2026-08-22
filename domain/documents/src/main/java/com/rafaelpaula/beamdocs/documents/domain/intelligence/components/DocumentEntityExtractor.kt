package com.rafaelpaula.beamdocs.documents.domain.intelligence.components

import com.rafaelpaula.beamdocs.documents.domain.intelligence.DocumentEntities
import com.rafaelpaula.beamdocs.documents.domain.intelligence.DetectedLanguage
import com.rafaelpaula.beamdocs.documents.domain.intelligence.DetectedLanguageConfidenceBand
import com.rafaelpaula.beamdocs.documents.domain.intelligence.DocumentType
import com.rafaelpaula.beamdocs.documents.domain.intelligence.OcrDocumentText
import com.rafaelpaula.beamdocs.documents.domain.intelligence.OcrTextLine
import javax.inject.Inject

class DocumentEntityExtractor @Inject constructor() {

    fun extract(
        text: OcrDocumentText,
        type: DocumentType,
        detectedLanguage: DetectedLanguage? = null
    ): DocumentEntities {
        val normalizedText = text.matchingReady
        val casedText = text.extractionReady
        val heuristicLanguage = inferDocumentLanguage(text.matchingReady)
        
        return DocumentEntities(
            issuer = extractIssuer(text),
            documentTitle = extractDocumentTitle(type, text),
            date = extractDate(text),
            amount = extractAmount(normalizedText),
            documentNumber = extractReference(type, casedText),
            language = chooseDocumentLanguage(detectedLanguage, heuristicLanguage)
        )
    }

    fun extract(text: TextCleaner.CleanedText, type: DocumentType): DocumentEntities {
        val documentText = OcrDocumentText(
            rawText = text.rawLines.joinToString("\n"),
            extractionReady = text.extractionReady,
            matchingReady = text.matchingReady,
            lines = text.rawLines.mapIndexed { index, rawLine ->
                OcrTextLine(
                    raw = rawLine,
                    normalized = text.lines.getOrElse(index) { rawLine },
                    lineIndex = index
                )
            }
        )
        return extract(documentText, type)
    }

    private fun chooseDocumentLanguage(
        detectedLanguage: DetectedLanguage?,
        heuristicLanguage: String?
    ): String? {
        val detectedCode = detectedLanguage?.code?.substringBefore("-")
        return when (detectedLanguage?.confidenceBand) {
            DetectedLanguageConfidenceBand.HIGH -> detectedCode
            DetectedLanguageConfidenceBand.MEDIUM -> heuristicLanguage ?: detectedCode
            DetectedLanguageConfidenceBand.LOW,
            null -> heuristicLanguage
        }
    }

    private fun extractDocumentTitle(type: DocumentType, text: OcrDocumentText): String? {
        return when (type) {
            DocumentType.BANK -> when {
                text.matchingReady.contains("umsatzdetails") -> "Umsatzdetails"
                text.matchingReady.contains("dyspozycja wkladow") &&
                    text.matchingReady.contains("wypadek smierci") ->
                    "Dyspozycja wkladow na wypadek smierci"
                text.matchingReady.contains("dyspozycja wkladow") ->
                    "Dyspozycja wkladow"
                else -> null
            }
            DocumentType.TAX -> when {
                text.matchingReady.contains("fatca") &&
                    text.matchingReady.contains("crs") &&
                    (text.matchingReady.contains("self certification") ||
                        text.matchingReady.contains("self-certification")) ->
                    "FATCA CRS Self-certification"
                else -> null
            }
            DocumentType.OFFICIAL_LETTER -> when {
                text.matchingReady.contains("verwarnung mit anhorung") ->
                    "Verwarnung mit Anhorung"
                text.matchingReady.contains("zahlungsaufforderung") ->
                    "Zahlungsaufforderung"
                text.matchingReady.contains("rejestru dluznikow big") ||
                    text.matchingReady.contains("powiadomienie o wpisaniu") ->
                    "Powiadomienie o wpisaniu do rejestru dluznikow"
                text.matchingReady.contains("pelnomocnictwo pocztowe") ||
                    looksLikePostalAuthorizationTitle(text.matchingReady) ->
                    "Pelnomocnictwo pocztowe"
                text.matchingReady.contains("pelnomocnictwo") ->
                    "Pelnomocnictwo"
                text.matchingReady.contains("upowaznienie") ->
                    "Upowaznienie"
                else -> null
            }
            else -> null
        }
    }

    private fun extractDate(text: OcrDocumentText): String? {
        extractDateAfterLabel(text, listOf("rechnungsdatum", "invoice date", "data wystawienia"))?.let {
            return it
        }

        text.lines
            .filterNot(::isNonDocumentDateLine)
            .filter(::isDocumentDateLine)
            .sortedWith(compareByDescending<OcrTextLine> { scoreDateLine(it) }.thenBy { it.lineIndex })
            .forEach { line ->
                findDate(line.normalized)?.let { return it }
            }

        text.lines
            .filterNot(::isNonDocumentDateLine)
            .filterNot { looksLikeTableRow(it.raw) }
            .sortedWith(compareByDescending<OcrTextLine> { scoreDateLine(it) }.thenBy { it.lineIndex })
            .forEach { line ->
                findDate(line.normalized)?.let { return it }
            }

        return text.lines
            .filterNot(::isNonDocumentDateLine)
            .joinToString(" ") { it.normalized }
            .takeIf { it.isNotBlank() }
            ?.let(::findDate)
    }

    private fun extractDateAfterLabel(text: OcrDocumentText, labels: List<String>): String? {
        text.lines
            .filter { line -> labels.any { line.normalized.contains(it) } }
            .sortedBy { it.lineIndex }
            .forEach { labelLine ->
                findDate(labelLine.normalized)?.let { return it }
                text.lines
                    .filter { it.lineIndex > labelLine.lineIndex }
                    .sortedBy { it.lineIndex }
                    .take(2)
                    .forEach { nextLine ->
                        findDate(nextLine.normalized)?.let { return it }
                    }
            }
        return null
    }

    private fun isDocumentDateLine(line: OcrTextLine): Boolean {
        val labels = listOf(
            "data:", "data wystawienia", "date issued", "invoice date", "statement date", "datum:", "elblag, dn", "dn "
        )
        return labels.any { line.normalized.contains(it) } ||
            LOCATION_POLISH_MONTH_DATE_REGEX.containsMatchIn(line.normalized)
    }

    private fun isNonDocumentDateLine(line: OcrTextLine): Boolean =
        isPersonalDateLine(line.normalized) ||
            (isPostalDateLine(line.normalized) && !LOCATION_POLISH_MONTH_DATE_REGEX.containsMatchIn(line.normalized))

    private fun scoreDateLine(line: OcrTextLine): Int {
        var score = layoutScore(line)
        if (isDocumentDateLine(line)) score += 18
        if (looksLikeTableRow(line.raw)) score -= 20
        return score
    }

    private fun findDate(text: String): String? {
        // Polish official letters often use an issue-place date: Warszawa, 27 czerwca 2024 r.
        LOCATION_POLISH_MONTH_DATE_REGEX.find(text)?.let {
            val month = POLISH_MONTHS[it.groupValues[2].lowercase()] ?: return@let
            return normalizeDate(it.groupValues[3], month.toString(), it.groupValues[1])
        }

        val candidates =
            ISO_DATE_REGEX.findAll(text).mapNotNull {
                normalizeDate(it.groupValues[1], it.groupValues[2], it.groupValues[3])
                    ?.let { date -> DateCandidate(date, scoreDateCandidate(text, it.range), it.range.first) }
            } + EUROPEAN_DATE_REGEX.findAll(text).mapNotNull {
                normalizeDate(it.groupValues[3], it.groupValues[2], it.groupValues[1])
                    ?.let { date -> DateCandidate(date, scoreDateCandidate(text, it.range), it.range.first) }
            } + COMPACT_EUROPEAN_DATE_REGEX.findAll(text).mapNotNull {
                normalizeDate(it.groupValues[3], it.groupValues[2], it.groupValues[1])
                    ?.let { date -> DateCandidate(date, scoreDateCandidate(text, it.range), it.range.first) }
            }

        return candidates
            .distinctBy { it.value }
            .sortedWith(compareByDescending<DateCandidate> { it.score }.thenBy { it.index })
            .firstOrNull()
            ?.value
    }

    private fun scoreDateCandidate(text: String, range: IntRange): Int {
        val before = text.substring(0, range.first).takeLast(48)
        val after = text.substring(range.last + 1).take(48)
        val context = "$before $after"
        var score = 0

        if (Regex("\\b(?:dn|dnia|w dniu|data\\s*:?|data wystawienia|date issued)\\.?\\s*$").containsMatchIn(before)) {
            score += 10
        }
        if (before.contains("wezwanie")) {
            score += 8
        }
        if (Regex("\\bod\\s*$").containsMatchIn(before)) {
            score += 4
        }
        if (before.contains("nie pozniej niz do")) {
            score += 3
        }
        if (context.contains("na dzien") || context.contains("stan poprzedni")) {
            score -= 12
        }
        if (context.contains("bis spatestens") ||
            context.contains("bitte zahlen") ||
            context.contains("zahlungsfrist") ||
            context.contains("fallig")
        ) {
            score -= 18
        }
        if (context.contains("stawka") || context.contains("odczyt")) {
            score -= 16
        }

        return score
    }

    private fun isPersonalDateLine(line: String): Boolean {
        val personalDateLabels = listOf(
            "data urodzenia", "date of birth", "geburtsdatum", "urodz", "birthday"
        )
        return personalDateLabels.any { line.contains(it) }
    }

    private fun isPostalDateLine(line: String): Boolean {
        val postalDateLabels = listOf("nadano", "posted", "poststempel", "postmark")
        return postalDateLabels.any { line.contains(it) }
    }

    private companion object {
        val LOCATION_POLISH_MONTH_DATE_REGEX = Regex(
            "\\b(?:warszawa|warsaawa|krakow|poznan|wroclaw|gdansk|elblag|lodz)\\s*,?\\s*(\\d{1,2})\\s+" +
                "(stycznia|lutego|marca|kwietnia|maja|czerwca|lipca|sierpnia|wrzesnia|pazdziernika|listopada|grudnia)\\s+" +
                "(20\\d{2})\\s*r?\\b"
        )
        val ISO_DATE_REGEX = Regex("\\b(20\\d{2})[-/.](\\d{1,2})[-/.](\\d{1,2})\\b")
        val EUROPEAN_DATE_REGEX = Regex("\\b(\\d{1,2})[-/.](\\d{1,2})[-/.](20\\d{2})\\b")
        val COMPACT_EUROPEAN_DATE_REGEX = Regex("\\b(\\d{1,2})[-/.](\\d{2})(20\\d{2})r?\\b")
        val POLISH_MONTHS = mapOf(
            "stycznia" to 1,
            "lutego" to 2,
            "marca" to 3,
            "kwietnia" to 4,
            "maja" to 5,
            "czerwca" to 6,
            "lipca" to 7,
            "sierpnia" to 8,
            "wrzesnia" to 9,
            "pazdziernika" to 10,
            "listopada" to 11,
            "grudnia" to 12
        )
        const val LANGUAGE_TIE_MARGIN = 1.5f
        val LANGUAGE_KEYWORDS = mapOf(
            "pl" to listOf(
                LanguageKeyword("faktura", 4f),
                LanguageKeyword("polisa", 4f),
                LanguageKeyword("ubezpieczenie", 4f),
                LanguageKeyword("urzad skarbowy", 5f),
                LanguageKeyword("do zaplaty", 3f),
                LanguageKeyword("data wystawienia", 3f),
                LanguageKeyword("paragon", 4f),
                LanguageKeyword("pelnomocnictwo", 4f),
                LanguageKeyword("nieruchomosci", 2f),
                LanguageKeyword("oplata", 3f),
                LanguageKeyword("oplat", 3f),
                LanguageKeyword("mieszkani", 3f),
                LanguageKeyword("umowa", 4f),
                LanguageKeyword("samochod", 4f),
                LanguageKeyword("serwis samochodowy", 5f),
                LanguageKeyword("pacjent", 3f),
                LanguageKeyword("lekarz", 3f),
                LanguageKeyword("karta wizyty", 5f),
                LanguageKeyword("praca", 2f),
                LanguageKeyword("zatrudnienie", 4f),
                LanguageKeyword("pracodawca", 3f)
            ),
            "de" to listOf(
                LanguageKeyword("rechnung", 4f),
                LanguageKeyword("versicherung", 4f),
                LanguageKeyword("finanzamt", 5f),
                LanguageKeyword("steuerbescheid", 5f),
                LanguageKeyword("kontoauszug", 4f),
                LanguageKeyword("umsatzdetails", 4f),
                LanguageKeyword("kundennummer", 2f),
                LanguageKeyword("gesamtbetrag", 2f)
            ),
            "en" to listOf(
                LanguageKeyword("invoice", 4f),
                LanguageKeyword("insurance", 4f),
                LanguageKeyword("tax office", 5f),
                LanguageKeyword("account statement", 5f),
                LanguageKeyword("receipt", 4f),
                LanguageKeyword("date issued", 3f),
                LanguageKeyword("total due", 3f),
                LanguageKeyword("policy", 2f)
            ),
            "fr" to listOf(
                LanguageKeyword("facture", 5f),
                LanguageKeyword("centre des impots", 6f),
                LanguageKeyword("assurance", 4f),
                LanguageKeyword("releve de compte", 5f),
                LanguageKeyword("montant tva", 3f),
                LanguageKeyword("ticket de caisse", 5f),
                LanguageKeyword("date d'emission", 3f)
            ),
            "es" to listOf(
                LanguageKeyword("factura", 5f),
                LanguageKeyword("hacienda", 6f),
                LanguageKeyword("seguro", 4f),
                LanguageKeyword("extracto bancario", 5f),
                LanguageKeyword("importe total", 3f),
                LanguageKeyword("recibo", 4f),
                LanguageKeyword("fecha de emision", 3f)
            ),
            "it" to listOf(
                LanguageKeyword("fattura", 5f),
                LanguageKeyword("agenzia entrate", 6f),
                LanguageKeyword("assicurazione", 4f),
                LanguageKeyword("estratto conto", 5f),
                LanguageKeyword("partita iva", 4f),
                LanguageKeyword("ricevuta", 4f),
                LanguageKeyword("data emissione", 3f)
            ),
            "pt" to listOf(
                LanguageKeyword("fatura", 5f),
                LanguageKeyword("autoridade tributaria", 6f),
                LanguageKeyword("seguro", 3f),
                LanguageKeyword("extrato bancario", 5f),
                LanguageKeyword("contribuinte", 4f),
                LanguageKeyword("recibo", 3f),
                LanguageKeyword("data de emissao", 3f)
            ),
            "nl" to listOf(
                LanguageKeyword("factuur", 5f),
                LanguageKeyword("belastingdienst", 6f),
                LanguageKeyword("verzekering", 4f),
                LanguageKeyword("rekeningafschrift", 5f),
                LanguageKeyword("btw", 3f),
                LanguageKeyword("kassabon", 5f),
                LanguageKeyword("uitgiftedatum", 3f)
            )
        )
    }

    private data class LanguageKeyword(
        val pattern: String,
        val weight: Float
    ) {
        fun score(text: String): Float = if (text.contains(pattern)) weight else 0f
    }

    private data class DateCandidate(
        val value: String,
        val score: Int,
        val index: Int
    )

    private fun extractAmount(text: String): String? {
        // Pattern for amounts: 1.234,56 or 1234.56 followed by currency or typical labels
        val patterns = listOf(
            Regex("(?i)(?:total|total due|balance due|suma|summe|gesamt|gesamtbetrag|betrag|razem|do zaplaty|zu zahlen|amount)\\s*[:\\-]?\\s*([\\d.,]{1,12})\\s*(?:eur|pln|usd|gbp|chf|€|zł)?"),
            Regex("([\\d.,]{1,12})\\s*(?:eur|pln|usd|gbp|chf|€|zł)")
        )
        
        return patterns.asSequence()
            .mapNotNull { it.find(text)?.groupValues?.getOrNull(1) }
            .map { it.trim('.', ',', ' ') }
            .firstOrNull { it.length >= 2 }
    }

    private fun extractReference(type: DocumentType, text: String): String? {
        val patterns = when (type) {
            DocumentType.INVOICE -> listOf(
                Regex("(?i)\\b(?:rechnungsnummer|invoice\\s*(?:no\\.?\\b|number)|invoice\\s*#)\\s*[:\\-]?\\s*([A-Z0-9][A-Z0-9/._-]{1,24})"),
                Regex("(?i)\\b(?:faktura|invoice|rechnung)\\s*(?:vat)?\\s*(?:nr\\.?\\b|no\\.?\\b|number|#)?\\s*[:\\-]?\\s*([A-Z0-9][A-Z0-9/._-]{1,24})"),
                Regex("(?i)\\b(?:nr\\.?\\b|no\\.?\\b|number)\\s*[:\\-]?\\s*([A-Z0-9][A-Z0-9/._-]{1,24})")
            )
            DocumentType.CONTRACT -> listOf(
                Regex("(?i)\\b(?:umowa|contract|agreement|vertrag)\\s*(?:nr\\.?\\b|no\\.?\\b|number|#)?\\s*[:\\-]?\\s*([A-Z0-9][A-Z0-9/._-]{1,24})")
            )
            DocumentType.INSURANCE -> listOf(
                Regex("(?i)\\b(?:wniosek/)?polisa\\s+seria\\s+[A-Z0-9/._-]{2,24}\\s+(?:nr\\.?\\b|no\\.?\\b|number|#)\\s*[:\\-]?\\s*([A-Z0-9][A-Z0-9/._-]{1,24})"),
                Regex("(?i)\\b(?:policy\\s*(?:no\\.?\\b|number)|versicherungsnummer)\\s*[:\\-]?\\s*([A-Z0-9][A-Z0-9/._-]{1,24})"),
                Regex("(?i)\\b(?:polisa|policy|versicherungsschein)\\s*(?:nr\\.?\\b|no\\.?\\b|number|#)?\\s*[:\\-]?\\s*([A-Z0-9][A-Z0-9/._-]{1,24})")
            )
            else -> listOf(
                Regex("(?i)\\b(?:nr\\.?\\b|no\\.?\\b|number|ref\\.?\\b|reference)\\s*[:\\-]?\\s*([A-Z0-9][A-Z0-9/._-]{1,24})")
            )
        }

        return patterns.asSequence()
            .mapNotNull { it.find(text)?.groupValues?.getOrNull(1) }
            .map { it.trim('.', '-', '_', '/', ' ') }
            .firstOrNull {
                it.length >= 2 &&
                    it.any { char -> char.isDigit() } &&
                    !it.equals("vat", ignoreCase = true) &&
                    !it.equals("kp", ignoreCase = true) &&
                    !it.startsWith("redacted", ignoreCase = true)
            }
    }

    private fun inferDocumentLanguage(text: String): String? {
        val scores = LANGUAGE_KEYWORDS
            .mapValues { (_, keywords) -> keywords.sumOf { it.score(text).toDouble() }.toFloat() }
            .filterValues { it > 0f }
            .toList()
            .sortedByDescending { it.second }

        val best = scores.firstOrNull() ?: return null
        val second = scores.getOrNull(1)
        if (second != null && best.second - second.second < LANGUAGE_TIE_MARGIN) return null

        return best.first
    }

    private fun extractIssuer(text: OcrDocumentText): String? {
        extractKnownIssuer(text)?.let { return it }
        extractServiceCompanyIssuer(text)?.let { return it }

        // Look at the first few lines of the original (cased) text
        return text.lines
            .filter { it.raw.length in 3..60 }
            .take(15) // First 15 lines
            .filterNot { isNoise(it.raw.lowercase()) }
            .filterNot { isRecipientOrPatientLine(it, text.lines) }
            .mapNotNull { line ->
                val candidate = sanitizeIssuerCandidate(line.raw)
                    ?.takeUnless(ReceiptQualityGuards::isBlockedReceiptIssuer)
                    ?: return@mapNotNull null
                IssuerCandidate(line = line, value = candidate)
            }
            .maxByOrNull { scoreIssuer(it.line) }
            ?.value
    }

    private data class IssuerCandidate(
        val line: OcrTextLine,
        val value: String
    )

    private fun sanitizeIssuerCandidate(raw: String): String? =
        raw
            .replace(Regex("(?i)^(seller|vendor|sprzedawca|wystawca|issuer|firma|company|anbieter|aussteller|rechnungsaussteller)\\s*:?\\s*"), "")
            .replace(Regex("\\s+"), " ")
            .trim()
            .takeIf { it.isNotBlank() }

    private fun extractKnownIssuer(text: OcrDocumentText): String? {
        return when {
            text.matchingReady.contains("intaxo") ||
                text.matchingReady.startsWith("ntaxo ") -> "Intaxo"
            text.matchingReady.contains("big infomonitor") -> "BIG InfoMonitor"
            text.matchingReady.contains("poczta polska") -> "Poczta Polska"
            text.matchingReady.contains("ing-diba") ||
                text.matchingReady.contains("ing-dibo") ||
                text.matchingReady.contains("ing-diro") ||
                text.matchingReady.contains("ing-di8o") ||
                text.matchingReady.contains(" ing ") ||
                text.matchingReady.startsWith("ing ") -> "ING"
            text.matchingReady.contains("biuro obs") &&
                text.matchingReady.contains("nieruchomo") -> "Biuro Obslugi Nieruchomosci"
            text.matchingReady.contains("administracja domow miejskich") -> "Administracja Domow Miejskich"
            looksLikeHousingAdministrationIssuer(text.matchingReady) -> "Administracja Domow Mieszkalnych"
            text.matchingReady.contains("interrisk") -> "InterRisk"
            text.matchingReady.contains("zarzad budynkow komunalnych") -> "Zarzad Budynkow Komunalnych"
            text.matchingReady.contains("zarzad komunikacji miejskiej") -> "Zarzad Komunikacji Miejskiej"
            text.matchingReady.contains("agentur fur arbeit") ||
                text.matchingReady.contains("agentur fuer arbeit") ->
                "Agentur fur Arbeit"
            text.matchingReady.contains("zentrale bussgeldstelle") ||
                text.matchingReady.contains("zentrale bußgeldstelle") ->
                "Zentrale Bussgeldstelle"
            text.matchingReady.contains("parkraum service") -> "Parkraum Service"
            text.matchingReady.contains("sliwowski") ||
                text.matchingReady.contains("zahnarztpraxis") ||
                text.matchingReady.contains("zanartztpraxis") ->
                extractDentalPracticeIssuer(text)
            else -> null
        }
    }

    private fun extractDentalPracticeIssuer(text: OcrDocumentText): String {
        val selectedLine = text.rawLines.firstOrNull(::isDentalPracticeLine)
            ?: text.rawLines.firstOrNull { line ->
                line.contains("sliwowski", ignoreCase = true) && !line.contains("redacted_address", ignoreCase = true)
            }

        return selectedLine
            ?.replace(Regex("(?i)^\\s*frau\\s+"), "")
            ?.replace(Regex("(?i)^\\s*abs\\.?:\\s*"), "")
            ?.replace(Regex("\\s+"), " ")
            ?.trim()
            ?.takeIf { it.isNotBlank() }
            ?: "Zahnarztpraxis"
    }

    private fun isDentalPracticeLine(line: String): Boolean =
        line.contains("zahnarztpraxis", ignoreCase = true) ||
            line.contains("zanartztpraxis", ignoreCase = true)

    private fun looksLikeHousingAdministrationIssuer(text: String): Boolean {
        val hasAdministration = Regex("\\b(?:a?d?ministrac\\w*|aministrac\\w*)\\b").containsMatchIn(text)
        val hasHomes = Regex("\\b(?:domow|donmow|domn?ow)\\b").containsMatchIn(text)
        val hasResidential = Regex("\\b(?:miesz\\w*|miesk\\w*|miok\\w*|mio?kal\\w*)\\b").containsMatchIn(text)
        return hasAdministration && hasHomes && hasResidential
    }

    private fun looksLikePostalAuthorizationTitle(text: String): Boolean =
        Regex("\\bpelno?n?mocn\\w*\\s+poczt\\w*\\b").containsMatchIn(text)

    private fun extractServiceCompanyIssuer(text: OcrDocumentText): String? {
        val serviceCompanyPattern = Regex(
            "(?i)\\b(?:firma\\s+)?(?:us[lł]?ugowa|usugowa)\\s+(.+)$"
        )

        return text.rawLines
            .take(8)
            .firstNotNullOfOrNull { rawLine ->
                val suffix = serviceCompanyPattern.find(rawLine)?.groupValues?.getOrNull(1)
                    ?: return@firstNotNullOfOrNull null
                val nameTokens = suffix
                    .split(Regex("\\s+"))
                    .takeWhile { token ->
                        !token.equals("redacted", ignoreCase = true) &&
                            !token.any { it.isDigit() }
                    }
                    .filter { it.length >= 2 }

                nameTokens
                    .takeIf { it.isNotEmpty() }
                    ?.joinToString(" ", prefix = "Usugowa ")
            }
    }

    private fun isNoise(line: String): Boolean {
        val normalizedLine = java.text.Normalizer.normalize(line.lowercase(), java.text.Normalizer.Form.NFD)
            .replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "")
            .replace("ł", "l")

        if (containsRedactedSensitiveToken(normalizedLine)) {
            return true
        }

        if (line.contains(Regex("(?i)\\b(gmbh|sp\\. z o\\.o|s\\.a\\.|ltd|ag|kg|ug|inc\\.?|llc|limited)\\b"))) {
            return false
        }

        val noise = listOf(
            "faktura", "invoice", "rechnung", "receipt", "paragon", "quittung", "beleg",
            "facture", "factura", "fattura", "fatura", "factuur", "ticket de caisse",
            "recibo", "ricevuta", "kassabon", "bonnetje",
            "total", "suma", "razem", "summe", "gesamt", "betrag", "amount", "zu zahlen", "date", "datum", "data",
            "importe", "montant", "totale", "totaal", "btw", "tva",
            "customer", "kunde", "client", "nip", "tax id", "iban", "bic", "konto", "phone", "email", "www.",
            "versicherung", "ubezpieczenie", "polisa", "insurance", "policy", "vertrag", "contract",
            "assurance", "seguro", "assicurazione", "verzekering",
            "zawiad", "zaliczki", "zaliczka", "obowiazuja", "miesieczny wymiar",
            "wymiar oplat", "od dnia", "do zaplaty", "slownie", "fundusz remontowy",
            "zimna woda", "ciepla woda", "koszty", "wywoz", "oswietlenie", "pozar",
            "dane posiadacza", "posiadacza", "oswiadczam", "postanowienia", "adres zamieszkania",
            "dyspozycja wkladow", "wypadek smierci", "karta wizyty", "lekarz", "pacjent",
            "zawiadomienie", "informacja", "rozliczenie", "dokument", "wizyty"
        )
        return noise.any { normalizedLine.contains(it) } ||
            line.count { it.isDigit() } > line.length / 2 ||
            looksLikeTechnicalCode(normalizedLine)
    }

    private fun containsRedactedSensitiveToken(line: String): Boolean =
        listOf(
            "redacted_person",
            "redacted_address",
            "redacted_iban",
            "redacted_number",
            "redacted_bic",
            "redacted_date"
        ).any(line::contains)

    private fun isRecipientOrPatientLine(line: OcrTextLine, lines: List<OcrTextLine>): Boolean {
        val normalized = line.normalized
        val previous = lines
            .filter { it.lineIndex < line.lineIndex }
            .maxByOrNull { it.lineIndex }
            ?.normalized

        return normalized.startsWith("frau ") ||
            normalized.startsWith("herr ") ||
            previous == "frau" ||
            previous == "herr" ||
            previous?.contains("behandelte person") == true ||
            normalized.startsWith("behandelte person") ||
            normalized.startsWith("geburtsdatum") ||
            normalized.startsWith("sehr geehrte") ||
            normalized.startsWith("jean-paul-str")
    }

    private fun looksLikeTechnicalCode(line: String): Boolean {
        val compact = line.replace(Regex("[^a-z0-9]"), "")
        val hasLetters = compact.any { it.isLetter() }
        val hasDigits = compact.any { it.isDigit() }

        return compact.length >= 8 &&
            hasLetters &&
            hasDigits &&
            compact.count { it.isDigit() } >= 3 &&
            !compact.contains("ingdiba") &&
            !compact.contains("ingdibo") &&
            !compact.contains("ingdiro") &&
            !compact.contains("ingdi8o")
    }

    private fun looksLikeTableRow(line: String): Boolean {
        val numericTokens = Regex("\\b\\d+[,.]?\\d*\\b").findAll(line).count()
        val moneyLikeValues = Regex("\\b\\d+[,.]\\d{2}\\b").findAll(line).count()
        val unitTokens = Regex("(?i)\\b(m3|m2|os\\.?|szt\\.?|zl|zł|eur|pln)\\b").findAll(line).count()

        return (numericTokens >= 3 || moneyLikeValues >= 2 || (numericTokens >= 2 && unitTokens >= 1)) &&
            !line.contains(Regex("(?i)\\b(sp\\. z o\\.o|s\\.a\\.|ltd)\\b"))
    }

    private fun scoreIssuer(line: OcrTextLine): Int {
        val raw = line.raw
        var score = scoreIssuerText(raw)
        score += layoutScore(line)
        if (looksLikeTableRow(raw)) score -= 28
        return score
    }

    private fun scoreIssuerText(line: String): Int {
        val lower = line.lowercase()
        var score = 0
        // More uppercase = likely a brand/header
        score += line.count { it.isUpperCase() } * 2
        
        if (line.contains(Regex("(?i)\\b(gmbh|sp\\. z o\\.o|s\\.a\\.|ltd|ag|kg|ug)\\b"))) score += 10
        if (line.contains(Regex("(?i)\\b(inc\\.?|llc|limited)\\b"))) score += 8
        if (lower.contains("bank") || lower.contains("bnp") || lower.contains("paribas")) score += 12
        if (lower.contains("biuro") || lower.contains("zarzad") || lower.contains("zarząd")) score += 8
        if (lower.contains("nieruchomosci") || lower.contains("nieruchomości")) score += 8
        if (lower.contains("wspolnota") || lower.contains("wspólnota")) score += 8
        if (lower.contains("panda med")) score += 15
        if (line.count { it.isLetter() } > 5) score += 2
        
        // Penalize lines with too many numbers or special chars
        if (line.contains(Regex("[@:/]"))) score -= 5
        if (line.length > 42 && !line.contains(Regex("(?i)\\b(gmbh|sp\\. z o\\.o|s\\.a\\.|ltd|ag|kg|ug)\\b"))) score -= 4
        
        return score
    }

    private fun layoutScore(line: OcrTextLine): Int {
        var score = 0
        val page = line.pageIndex ?: 0
        val block = line.blockIndex ?: line.lineIndex

        if (page == 0) score += 8 else score -= page * 2
        score += when {
            block <= 0 -> 10
            block <= 2 -> 6
            block <= 5 -> 2
            else -> -4
        }
        score += when {
            line.lineIndex <= 2 -> 6
            line.lineIndex <= 8 -> 2
            else -> -2
        }
        return score
    }

    private fun normalizeDate(year: String, month: String, day: String): String? {
        val m = month.toIntOrNull() ?: return null
        val d = day.toIntOrNull() ?: return null
        if (m !in 1..12 || d !in 1..31) return null
        return "%s-%02d-%02d".format(year, m, d)
    }
}
