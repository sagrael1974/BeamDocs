package com.rafaelpaula.beamdocs.documents.domain.intelligence.components

import com.rafaelpaula.beamdocs.documents.domain.intelligence.DocumentEntities
import com.rafaelpaula.beamdocs.documents.domain.intelligence.DocumentType
import com.rafaelpaula.beamdocs.documents.domain.intelligence.OcrDocumentText
import com.rafaelpaula.beamdocs.documents.domain.intelligence.OcrTextLine
import javax.inject.Inject

class DocumentEntityExtractor @Inject constructor() {

    fun extract(text: OcrDocumentText, type: DocumentType): DocumentEntities {
        val normalizedText = text.matchingReady
        val casedText = text.extractionReady
        
        return DocumentEntities(
            issuer = extractIssuer(text),
            documentTitle = extractDocumentTitle(type, text),
            date = extractDate(text),
            amount = extractAmount(normalizedText),
            documentNumber = extractReference(type, casedText)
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

    private fun extractDocumentTitle(type: DocumentType, text: OcrDocumentText): String? {
        return when (type) {
            DocumentType.BANK -> when {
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
                text.matchingReady.contains("rejestru dluznikow big") ||
                    text.matchingReady.contains("powiadomienie o wpisaniu") ->
                    "Powiadomienie o wpisaniu do rejestru dluznikow"
                text.matchingReady.contains("pelnomocnictwo pocztowe") ->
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
        text.normalizedLines
            .filterNot(::isPersonalDateLine)
            .filter(::isDocumentDateLine)
            .forEach { line ->
                findDate(line)?.let { return it }
            }

        text.normalizedLines
            .filterNot(::isPersonalDateLine)
            .forEach { line ->
                findDate(line)?.let { return it }
            }

        return findDate(text.matchingReady)
    }

    private fun isDocumentDateLine(line: String): Boolean {
        val labels = listOf(
            "data:", "data wystawienia", "date issued", "statement date", "datum:", "elblag, dn", "dn "
        )
        return labels.any { line.contains(it) }
    }

    private fun findDate(text: String): String? {
        // ISO format: yyyy-MM-dd
        Regex("\\b(20\\d{2})[-/.](\\d{1,2})[-/.](\\d{1,2})\\b").find(text)?.let {
            return normalizeDate(it.groupValues[1], it.groupValues[2], it.groupValues[3])
        }

        // Common European format: dd.MM.yyyy
        Regex("\\b(\\d{1,2})[-/.](\\d{1,2})[-/.](20\\d{2})\\b").find(text)?.let {
            return normalizeDate(it.groupValues[3], it.groupValues[2], it.groupValues[1])
        }

        return null
    }

    private fun isPersonalDateLine(line: String): Boolean {
        val personalDateLabels = listOf(
            "data urodzenia", "date of birth", "geburtsdatum", "urodz", "birthday"
        )
        return personalDateLabels.any { line.contains(it) }
    }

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
                Regex("(?i)\\b(?:rechnungsnummer|invoice\\s*(?:no\\.?|number)|invoice\\s*#)\\s*[:\\-]?\\s*([A-Z0-9][A-Z0-9/._-]{1,24})"),
                Regex("(?i)\\b(?:faktura|invoice|rechnung)\\s*(?:vat)?\\s*(?:nr\\.?|no\\.?|number|#)?\\s*[:\\-]?\\s*([A-Z0-9][A-Z0-9/._-]{1,24})"),
                Regex("(?i)\\b(?:nr\\.?|no\\.?|number)\\s*[:\\-]?\\s*([A-Z0-9][A-Z0-9/._-]{1,24})")
            )
            DocumentType.CONTRACT -> listOf(
                Regex("(?i)\\b(?:umowa|contract|agreement|vertrag)\\s*(?:nr\\.?|no\\.?|number|#)?\\s*[:\\-]?\\s*([A-Z0-9][A-Z0-9/._-]{1,24})")
            )
            DocumentType.INSURANCE -> listOf(
                Regex("(?i)\\b(?:policy\\s*(?:no\\.?|number)|versicherungsnummer)\\s*[:\\-]?\\s*([A-Z0-9][A-Z0-9/._-]{1,24})"),
                Regex("(?i)\\b(?:polisa|policy|versicherungsschein)\\s*(?:nr\\.?|no\\.?|number|#)?\\s*[:\\-]?\\s*([A-Z0-9][A-Z0-9/._-]{1,24})")
            )
            else -> listOf(
                Regex("(?i)\\b(?:nr\\.?|no\\.?|number|ref\\.?|reference)\\s*[:\\-]?\\s*([A-Z0-9][A-Z0-9/._-]{1,24})")
            )
        }

        return patterns.asSequence()
            .mapNotNull { it.find(text)?.groupValues?.getOrNull(1) }
            .map { it.trim('.', '-', '_', '/', ' ') }
            .firstOrNull {
                it.length >= 2 &&
                    !it.equals("vat", ignoreCase = true) &&
                    !it.equals("kp", ignoreCase = true) &&
                    !it.startsWith("redacted", ignoreCase = true)
            }
    }

    private fun extractIssuer(text: OcrDocumentText): String? {
        extractKnownIssuer(text)?.let { return it }

        // Look at the first few lines of the original (cased) text
        return text.rawLines
            .filter { it.length in 3..60 }
            .take(15) // First 15 lines
            .filterNot { isNoise(it.lowercase()) }
            .filterNot(::looksLikeTableRow)
            .maxByOrNull { scoreIssuer(it) }
            ?.replace(Regex("(?i)^(seller|vendor|sprzedawca|wystawca|issuer|firma|company|anbieter|aussteller|rechnungsaussteller)\\s*:?\\s*"), "")
            ?.replace(Regex("\\s+"), " ")
            ?.trim()
    }

    private fun extractKnownIssuer(text: OcrDocumentText): String? {
        return when {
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
            text.matchingReady.contains("interrisk") -> "InterRisk"
            text.matchingReady.contains("zarzad budynkow komunalnych") -> "Zarzad Budynkow Komunalnych"
            text.matchingReady.contains("zarzad komunikacji miejskiej") -> "Zarzad Komunikacji Miejskiej"
            else -> null
        }
    }

    private fun isNoise(line: String): Boolean {
        val normalizedLine = java.text.Normalizer.normalize(line.lowercase(), java.text.Normalizer.Form.NFD)
            .replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "")
            .replace("ł", "l")

        if (line.contains(Regex("(?i)\\b(gmbh|sp\\. z o\\.o|s\\.a\\.|ltd|ag|kg|ug|inc\\.?|llc|limited)\\b"))) {
            return false
        }

        val noise = listOf(
            "faktura", "invoice", "rechnung", "receipt", "paragon", "quittung", "beleg",
            "total", "suma", "razem", "summe", "gesamt", "betrag", "amount", "zu zahlen", "date", "datum", "data",
            "customer", "kunde", "client", "nip", "tax id", "iban", "bic", "konto", "phone", "email", "www.",
            "versicherung", "ubezpieczenie", "polisa", "insurance", "policy", "vertrag", "contract",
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

    private fun scoreIssuer(line: String): Int {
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

    private fun normalizeDate(year: String, month: String, day: String): String? {
        val m = month.toIntOrNull() ?: return null
        val d = day.toIntOrNull() ?: return null
        if (m !in 1..12 || d !in 1..31) return null
        return "%s-%02d-%02d".format(year, m, d)
    }
}
