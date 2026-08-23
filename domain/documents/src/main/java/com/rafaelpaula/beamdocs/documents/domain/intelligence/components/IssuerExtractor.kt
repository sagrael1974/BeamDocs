package com.rafaelpaula.beamdocs.documents.domain.intelligence.components

import com.rafaelpaula.beamdocs.documents.domain.intelligence.OcrDocumentText
import com.rafaelpaula.beamdocs.documents.domain.intelligence.OcrTextLine
import javax.inject.Inject

/**
 * Extracts an issuer from document headers without making document-type decisions.
 *
 * The selected value remains subject to the naming privacy policy before it can
 * appear in a suggestion.
 */
class IssuerExtractor @Inject constructor() {

    fun extract(text: OcrDocumentText): String? {
        extractKnownIssuer(text)?.let { return it }
        extractServiceCompanyIssuer(text)?.let { return it }

        return text.lines
            .filter { it.raw.length in 3..60 }
            .take(MAX_HEADER_LINES)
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
            .replace(ISSUER_LABEL_PREFIX, "")
            .replace(Regex("\\s+"), " ")
            .trim()
            .takeIf { it.isNotBlank() }

    private fun extractKnownIssuer(text: OcrDocumentText): String? = when {
        text.matchingReady.contains("intaxo") || text.matchingReady.startsWith("ntaxo ") -> "Intaxo"
        text.matchingReady.contains("big infomonitor") -> "BIG InfoMonitor"
        text.matchingReady.contains("poczta polska") -> "Poczta Polska"
        text.matchingReady.contains("ing-diba") ||
            text.matchingReady.contains("ing-dibo") ||
            text.matchingReady.contains("ing-diro") ||
            text.matchingReady.contains("ing-di8o") ||
            text.matchingReady.contains(" ing ") ||
            text.matchingReady.startsWith("ing ") -> "ING"
        text.matchingReady.contains("biuro obs") && text.matchingReady.contains("nieruchomo") ->
            "Biuro Obslugi Nieruchomosci"
        text.matchingReady.contains("administracja domow miejskich") -> "Administracja Domow Miejskich"
        looksLikeHousingAdministrationIssuer(text.matchingReady) -> "Administracja Domow Mieszkalnych"
        text.matchingReady.contains("interrisk") -> "InterRisk"
        text.matchingReady.contains("zarzad budynkow komunalnych") -> "Zarzad Budynkow Komunalnych"
        text.matchingReady.contains("zarzad komunikacji miejskiej") -> "Zarzad Komunikacji Miejskiej"
        text.matchingReady.contains("agentur fur arbeit") || text.matchingReady.contains("agentur fuer arbeit") ->
            "Agentur fur Arbeit"
        text.matchingReady.contains("zentrale bussgeldstelle") || text.matchingReady.contains("zentrale bußgeldstelle") ->
            "Zentrale Bussgeldstelle"
        text.matchingReady.contains("parkraum service") -> "Parkraum Service"
        text.matchingReady.contains("sliwowski") ||
            text.matchingReady.contains("zahnarztpraxis") ||
            text.matchingReady.contains("zanartztpraxis") -> extractDentalPracticeIssuer(text)
        else -> null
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
        line.contains("zahnarztpraxis", ignoreCase = true) || line.contains("zanartztpraxis", ignoreCase = true)

    private fun looksLikeHousingAdministrationIssuer(text: String): Boolean {
        val hasAdministration = Regex("\\b(?:a?d?ministrac\\w*|aministrac\\w*)\\b").containsMatchIn(text)
        val hasHomes = Regex("\\b(?:domow|donmow|domn?ow)\\b").containsMatchIn(text)
        val hasResidential = Regex("\\b(?:miesz\\w*|miesk\\w*|miok\\w*|mio?kal\\w*)\\b").containsMatchIn(text)
        return hasAdministration && hasHomes && hasResidential
    }

    private fun extractServiceCompanyIssuer(text: OcrDocumentText): String? {
        val serviceCompanyPattern = Regex("(?i)\\b(?:firma\\s+)?(?:us[lł]?ugowa|usugowa)\\s+(.+)$")

        return text.rawLines.take(8).firstNotNullOfOrNull { rawLine ->
            val suffix = serviceCompanyPattern.find(rawLine)?.groupValues?.getOrNull(1)
                ?: return@firstNotNullOfOrNull null
            val nameTokens = suffix
                .split(Regex("\\s+"))
                .takeWhile { token -> !token.equals("redacted", ignoreCase = true) && !token.any { it.isDigit() } }
                .filter { it.length >= 2 }

            nameTokens.takeIf { it.isNotEmpty() }?.joinToString(" ", prefix = "Usugowa ")
        }
    }

    private fun isNoise(line: String): Boolean {
        val normalizedLine = java.text.Normalizer.normalize(line.lowercase(), java.text.Normalizer.Form.NFD)
            .replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "")
            .replace("ł", "l")

        if (containsRedactedSensitiveToken(normalizedLine)) return true
        if (line.contains(COMPANY_SUFFIX)) return false

        return ISSUER_NOISE.any { normalizedLine.contains(it) } ||
            line.count { it.isDigit() } > line.length / 2 ||
            looksLikeTechnicalCode(normalizedLine)
    }

    private fun containsRedactedSensitiveToken(line: String): Boolean =
        REDACTED_SENSITIVE_TOKENS.any(line::contains)

    private fun isRecipientOrPatientLine(line: OcrTextLine, lines: List<OcrTextLine>): Boolean {
        val normalized = line.normalized
        val previous = lines.filter { it.lineIndex < line.lineIndex }.maxByOrNull { it.lineIndex }?.normalized

        return normalized.startsWith("frau ") || normalized.startsWith("herr ") ||
            previous == "frau" || previous == "herr" ||
            previous?.contains("behandelte person") == true ||
            normalized.startsWith("behandelte person") || normalized.startsWith("geburtsdatum") ||
            normalized.startsWith("sehr geehrte") || normalized.startsWith("jean-paul-str")
    }

    private fun looksLikeTechnicalCode(line: String): Boolean {
        val compact = line.replace(Regex("[^a-z0-9]"), "")
        val hasLetters = compact.any { it.isLetter() }
        val hasDigits = compact.any { it.isDigit() }

        return compact.length >= 8 && hasLetters && hasDigits && compact.count { it.isDigit() } >= 3 &&
            !compact.contains("ingdiba") && !compact.contains("ingdibo") &&
            !compact.contains("ingdiro") && !compact.contains("ingdi8o")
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
        var score = scoreIssuerText(raw) + layoutScore(line)
        if (looksLikeTableRow(raw)) score -= 28
        return score
    }

    private fun scoreIssuerText(line: String): Int {
        val lower = line.lowercase()
        var score = line.count { it.isUpperCase() } * 2
        if (line.contains(COMPANY_SUFFIX)) score += 10
        if (line.contains(Regex("(?i)\\b(inc\\.?|llc|limited)\\b"))) score += 8
        if (lower.contains("bank") || lower.contains("bnp") || lower.contains("paribas")) score += 12
        if (lower.contains("biuro") || lower.contains("zarzad") || lower.contains("zarząd")) score += 8
        if (lower.contains("nieruchomosci") || lower.contains("nieruchomości")) score += 8
        if (lower.contains("wspolnota") || lower.contains("wspólnota")) score += 8
        if (lower.contains("panda med")) score += 15
        if (line.count { it.isLetter() } > 5) score += 2
        if (line.contains(Regex("[@:/]"))) score -= 5
        if (line.length > 42 && !line.contains(COMPANY_SUFFIX)) score -= 4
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

    private companion object {
        const val MAX_HEADER_LINES = 15
        val ISSUER_LABEL_PREFIX = Regex(
            "(?i)^(seller|vendor|supplier|sprzedawca|wystawca|issuer|firma|company|anbieter|aussteller|" +
                "lieferant|fournisseur|vendeur|proveedor|fornitore|fornecedor|leverancier|rechnungsaussteller)\\s*:?\\s*"
        )
        val COMPANY_SUFFIX = Regex("(?i)\\b(gmbh|sp\\. z o\\.o|s\\.a\\.|ltd|ag|kg|ug|inc\\.?|llc|limited)\\b")
        val REDACTED_SENSITIVE_TOKENS = listOf(
            "redacted_person", "redacted_address", "redacted_iban", "redacted_number", "redacted_bic", "redacted_date"
        )
        val ISSUER_NOISE = listOf(
            "faktura", "invoice", "rechnung", "receipt", "paragon", "quittung", "beleg", "facture", "factura",
            "fattura", "fatura", "factuur", "ticket de caisse", "recibo", "ricevuta", "kassabon", "bonnetje",
            "total", "suma", "razem", "summe", "gesamt", "betrag", "amount", "zu zahlen", "date", "datum", "data",
            "importe", "montant", "totale", "totaal", "btw", "tva", "customer", "kunde", "client", "nip", "tax id",
            "iban", "bic", "konto", "phone", "email", "www.", "versicherung", "ubezpieczenie", "polisa", "insurance",
            "policy", "vertrag", "contract", "assurance", "seguro", "assicurazione", "verzekering", "zawiad", "zaliczki",
            "zaliczka", "obowiazuja", "miesieczny wymiar", "wymiar oplat", "od dnia", "do zaplaty", "slownie",
            "fundusz remontowy", "zimna woda", "ciepla woda", "koszty", "wywoz", "oswietlenie", "pozar",
            "dane posiadacza", "posiadacza", "oswiadczam", "postanowienia", "adres zamieszkania", "dyspozycja wkladow",
            "wypadek smierci", "karta wizyty", "lekarz", "pacjent", "zawiadomienie", "informacja", "rozliczenie",
            "dokument", "wizyty"
        )
    }
}
