package com.rafaelpaula.beamdocs.documents.domain.intelligence.components

import com.rafaelpaula.beamdocs.documents.domain.intelligence.OcrDocumentText
import com.rafaelpaula.beamdocs.documents.domain.intelligence.OcrTextLine
import com.rafaelpaula.beamdocs.documents.domain.naming.SemanticConfidenceScore
import com.rafaelpaula.beamdocs.documents.domain.naming.extractors.issuerConfidence
import com.rafaelpaula.beamdocs.documents.domain.naming.extractors.semanticConfidence
import javax.inject.Inject

/** An issuer value with its own confidence (OCR naming quality plan, slice 4). */
data class ScoredIssuer(
    val value: String,
    val confidence: SemanticConfidenceScore
)

/**
 * Extracts an issuer from document headers without making document-type decisions.
 *
 * Extraction is rule based. Institution names are never branched on in this file: the only
 * name-specific knowledge lives in [KnownIssuerOverrides], which is bounded data and proven by
 * one fixture per entry.
 *
 * The selected value remains subject to the naming privacy policy before it can
 * appear in a suggestion.
 */
class IssuerExtractor @Inject constructor() {

    fun extract(text: OcrDocumentText): String? = extractScored(text)?.value

    /**
     * The issuer with its confidence. A known override is proven by its fixture;
     * every rule-based value is scored by [issuerConfidence] from where it was found.
     */
    fun extractScored(text: OcrDocumentText): ScoredIssuer? {
        KnownIssuerOverrides.resolve(text.matchingReady)?.let {
            return ScoredIssuer(it.canonicalName, KNOWN_ISSUER_CONFIDENCE)
        }
        return extractScoredWithoutOverrides(text)
    }

    /**
     * Rule-only extraction.
     *
     * Exposed so the override contract test can prove that every entry in [KnownIssuerOverrides]
     * covers a case the general rules cannot already recover.
     */
    internal fun extractWithoutOverrides(text: OcrDocumentText): String? = extractScoredWithoutOverrides(text)?.value

    private fun extractScoredWithoutOverrides(text: OcrDocumentText): ScoredIssuer? {
        extractPracticeIssuer(text)?.let { return it }
        extractServiceCompanyIssuer(text)?.let { return it }

        return text.lines
            .filter { it.raw.length in 3..60 }
            .take(MAX_HEADER_LINES)
            .filterNot { isNoise(it.raw.lowercase()) }
            .filterNot { isRecipientOrPatientLine(it, text.lines) }
            .mapNotNull { line ->
                val candidate = sanitizeIssuerCandidate(line.raw)
                    ?.takeUnless(ReceiptQualityGuards::isBlockedReceiptIssuer)
                    ?.takeUnless(IssuerValueGuard::isPaymentTerm)
                    ?.takeUnless(IssuerValueGuard::isPageNumber)
                    ?.takeUnless(IssuerValueGuard::isRecipientLabel)
                    ?: return@mapNotNull null
                IssuerCandidate(line = line, value = candidate)
            }
            .maxByOrNull { scoreIssuer(it.line) }
            ?.let { candidate ->
                ScoredIssuer(
                    value = candidate.value,
                    confidence = issuerConfidence(
                        anchored = isAnchored(candidate.line.raw),
                        value = candidate.value,
                        line = candidate.line
                    )
                )
            }
    }

    /** A label, a legal form or an institution keyword names the issuer explicitly. */
    private fun isAnchored(raw: String): Boolean =
        ISSUER_LABEL_PREFIX.containsMatchIn(raw) ||
            COMPANY_SUFFIX.containsMatchIn(raw) ||
            INSTITUTION_KEYWORD.containsMatchIn(raw)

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

    /**
     * Header line naming a practice, clinic or pharmacy.
     *
     * These letters put the institution keyword in the header and the generic scorer would
     * otherwise prefer a longer body line. The rule matches the institution keyword class, never
     * a specific practice or practitioner.
     */
    private fun extractPracticeIssuer(text: OcrDocumentText): ScoredIssuer? {
        val line = text.lines
            .take(MAX_HEADER_LINES)
            .firstOrNull { PRACTICE_KEYWORD.containsMatchIn(it.raw) && !IssuerValueGuard.isPaymentTerm(it.raw) }
            ?: return null
        val value = line.raw
            .replace(SENDER_LINE_PREFIX, "")
            .replace(Regex("\\s+"), " ")
            .trim()
            .takeIf { it.isNotBlank() }
            ?: return null
        return ScoredIssuer(value, issuerConfidence(anchored = true, value = value, line = line))
    }

    private fun extractServiceCompanyIssuer(text: OcrDocumentText): ScoredIssuer? {
        val serviceCompanyPattern = Regex("(?i)\\b(?:firma\\s+)?(?:us[lł]?ugowa|usugowa)\\s+(.+)$")

        return text.lines.take(8).firstNotNullOfOrNull { line ->
            val rawLine = line.raw
            if (IssuerValueGuard.isPaymentTerm(rawLine)) return@firstNotNullOfOrNull null
            val suffix = serviceCompanyPattern.find(rawLine)?.groupValues?.getOrNull(1)
                ?: return@firstNotNullOfOrNull null
            val nameTokens = suffix
                .split(Regex("\\s+"))
                .takeWhile { token -> !token.equals("redacted", ignoreCase = true) && !token.any { it.isDigit() } }
                .filter { it.length >= 2 }

            nameTokens.takeIf { it.isNotEmpty() }
                ?.joinToString(" ", prefix = "Usugowa ")
                ?.let { value -> ScoredIssuer(value, issuerConfidence(anchored = true, value = value, line = line)) }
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
            normalized.startsWith("sehr geehrte") || STREET_LINE_PREFIX.containsMatchIn(normalized)
    }

    private fun looksLikeTechnicalCode(line: String): Boolean {
        val compact = line.replace(Regex("[^a-z0-9]"), "")
        val hasLetters = compact.any { it.isLetter() }
        val hasDigits = compact.any { it.isDigit() }

        return compact.length >= 8 && hasLetters && hasDigits && compact.count { it.isDigit() } >= 3 &&
            KnownIssuerOverrides.compactedTokens.none { compact.contains(it) }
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
        if (lower.contains("bank")) score += 12
        if (lower.contains("biuro") || lower.contains("zarzad") || lower.contains("zarząd")) score += 8
        if (lower.contains("nieruchomosci") || lower.contains("nieruchomości")) score += 8
        if (lower.contains("wspolnota") || lower.contains("wspólnota")) score += 8
        if (INSTITUTION_KEYWORD.containsMatchIn(lower)) score += 15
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
        /** Known overrides are bounded data, each proven by a fixture: a curated, strong anchor. */
        val KNOWN_ISSUER_CONFIDENCE: SemanticConfidenceScore = semanticConfidence(
            inputQuality = 0.8f,
            anchorStrength = 0.95f,
            formatValidity = 0.9f,
            layoutConsistency = 0.86f,
            crossFieldConsistency = 0.8f
        )

        const val MAX_HEADER_LINES = 15
        val ISSUER_LABEL_PREFIX = Regex(
            "(?i)^(seller|vendor|supplier|sprzedawca|wystawca|issuer|firma|company|anbieter|aussteller|" +
                "lieferant|fournisseur|vendeur|proveedor|fornitore|fornecedor|leverancier|rechnungsaussteller)\\s*:?\\s*"
        )
        val COMPANY_SUFFIX = Regex("(?i)\\b(gmbh|sp\\. z o\\.o|s\\.a\\.|ltd|ag|kg|ug|inc\\.?|llc|limited)\\b")

        /** Institution keyword class used by [extractPracticeIssuer] and header scoring. */
        val PRACTICE_KEYWORD = Regex(
            "(?i)(praxis|prax1s|klinik|klinika|przychodni|poradni|gabinet|ambulator|apotheke|apteka|" +
                "kanzlei|notariat)"
        )
        val INSTITUTION_KEYWORD = PRACTICE_KEYWORD

        /** Sender or salutation prefix in front of an institution header line. */
        val SENDER_LINE_PREFIX = Regex("(?i)^\\s*(?:abs\\.?:\\s*|frau\\s+|herr\\s+|herrn\\s+)+")

        /** Street line shape, so a sender or recipient address never wins as issuer. */
        val STREET_LINE_PREFIX = Regex(
            "(?i)^[\\p{L}.\\-]{2,}(?:str\\.?|strasse|straße|weg|allee|platz|gasse|ring)\\b"
        )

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
