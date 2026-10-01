package com.rafaelpaula.beamdocs.documents.domain.naming.extractors

import com.rafaelpaula.beamdocs.documents.domain.intelligence.OcrDocumentText
import com.rafaelpaula.beamdocs.documents.domain.intelligence.OcrTextLine
import com.rafaelpaula.beamdocs.documents.domain.intelligence.OcrTextSource
import com.rafaelpaula.beamdocs.documents.domain.intelligence.components.IssuerValueGuard
import com.rafaelpaula.beamdocs.documents.domain.naming.FieldCandidate
import com.rafaelpaula.beamdocs.documents.domain.naming.ForbiddenNameCategory
import com.rafaelpaula.beamdocs.documents.domain.naming.PrivacySafetyBand
import com.rafaelpaula.beamdocs.documents.domain.naming.PrivacySafetyEvaluator
import com.rafaelpaula.beamdocs.documents.domain.naming.PrivacySafetyScore
import com.rafaelpaula.beamdocs.documents.domain.naming.SemanticConfidenceBand
import com.rafaelpaula.beamdocs.documents.domain.naming.SemanticConfidenceComponent
import com.rafaelpaula.beamdocs.documents.domain.naming.SemanticConfidenceScore
import java.util.Locale
import javax.inject.Inject

class IssuerFieldExtractor @Inject constructor(
    private val privacySafetyEvaluator: PrivacySafetyEvaluator
) {
    fun extract(text: OcrDocumentText): FieldCandidate<String>? =
        text.lines
            .asSequence()
            .take(MAX_LINES_SCANNED_FOR_ISSUER)
            .mapNotNull { line -> issuerCandidate(line, text) }
            .withCandidateBudget()
            .sortedWith(compareByDescending<IssuerScore> { it.score }.thenBy { it.line.lineIndex })
            .firstOrNull()
            ?.toFieldCandidate(privacySafetyEvaluator, PrivacySafetyEvaluator.FIELD_ISSUER)

    private fun issuerCandidate(line: OcrTextLine, text: OcrDocumentText): IssuerScore? {
        val cleaned = line.raw
            .replace(ISSUER_ANCHOR_PREFIX, "")
            .replace(Regex("\\s+"), " ")
            .trim(' ', ':', '-', '|')

        if (cleaned.length !in 3..64) return null
        if (isIssuerNoise(cleaned)) return null

        val normalized = line.normalized.lowercase(Locale.US)
        val anchor = ISSUER_ANCHORS.firstOrNull { normalized.contains(it) }
        var score = layoutScore(line, topWeighted = true)
        if (anchor != null) score += 28
        if (INSTITUTION_MARKERS.any { normalized.contains(it) }) score += 16
        if (cleaned.any(Char::isUpperCase)) score += 4
        if (text.source == OcrTextSource.NATIVE_PDF_TEXT) score += 3
        if (cleaned.count(Char::isDigit) > 3) score -= 16

        return IssuerScore(
            value = cleaned,
            line = line,
            score = score.coerceAtLeast(0),
            anchor = anchor
        ).takeIf { it.score >= 12 }
    }

    private data class IssuerScore(
        val value: String,
        val line: OcrTextLine,
        val score: Int,
        val anchor: String?
    ) {
        fun toFieldCandidate(
            evaluator: PrivacySafetyEvaluator,
            fieldKey: String
        ): FieldCandidate<String> {
            val privacy = evaluator.evaluate(value, fieldKey)
            return privacy.copy(
                semanticConfidence = issuerConfidence(anchored = anchor != null, value = value, line = line),
                anchor = anchor,
                format = "issuer_text",
                sourcePageIndex = line.pageIndex,
                sourceBlockIndex = line.blockIndex,
                sourceLineIndex = line.lineIndex
            )
        }
    }
}

class DocumentDateFieldExtractor @Inject constructor() {
    fun extract(text: OcrDocumentText): FieldCandidate<String>? =
        text.lines
            .asSequence()
            .filterNot { isNonDocumentDateLine(it.normalized) }
            .flatMap { line -> dateMatches(line).asSequence() }
            .withCandidateBudget()
            .sortedWith(compareByDescending<DateScore> { it.score }.thenBy { it.line.lineIndex })
            .firstOrNull()
            ?.toFieldCandidate()

    private fun dateMatches(line: OcrTextLine): List<DateScore> {
        val normalized = line.normalized.lowercase(Locale.US)
        val anchor = DATE_ANCHORS.firstOrNull { normalized.contains(it) }
        val matches = ISO_DATE_REGEX.findAll(line.raw).mapNotNull {
            normalizeDate(it.groupValues[1], it.groupValues[2], it.groupValues[3])
                ?.let { date -> DateScore(date, line, "yyyy-mm-dd", anchor, scoreDate(line, anchor)) }
        } + EUROPEAN_DATE_REGEX.findAll(line.raw).mapNotNull {
            normalizeDate(it.groupValues[3], it.groupValues[2], it.groupValues[1])
                ?.let { date -> DateScore(date, line, "dd-mm-yyyy", anchor, scoreDate(line, anchor)) }
        }
        return matches.distinctBy { it.value }.toList()
    }

    private data class DateScore(
        val value: String,
        val line: OcrTextLine,
        val format: String,
        val anchor: String?,
        val score: Int
    ) {
        fun toFieldCandidate(): FieldCandidate<String> =
            FieldCandidate(
                value = value,
                fieldKey = PrivacySafetyEvaluator.FIELD_DOCUMENT_DATE,
                privacySafety = PrivacySafetyScore(1f, PrivacySafetyBand.HIGH),
                semanticConfidence = semanticConfidence(
                    inputQuality = 0.76f,
                    anchorStrength = if (anchor != null) 0.95f else 0.42f,
                    formatValidity = 0.95f,
                    layoutConsistency = if ((line.blockIndex ?: line.lineIndex) <= 12) 0.75f else 0.45f,
                    crossFieldConsistency = 0.62f
                ),
                anchor = anchor,
                format = format,
                sourcePageIndex = line.pageIndex,
                sourceBlockIndex = line.blockIndex,
                sourceLineIndex = line.lineIndex
            )
    }
}

class DocumentNumberFieldExtractor @Inject constructor(
    private val privacySafetyEvaluator: PrivacySafetyEvaluator
) {
    fun extract(text: OcrDocumentText): FieldCandidate<String>? =
        text.lines
            .asSequence()
            .flatMap { line -> numberMatches(line).asSequence() }
            .withCandidateBudget()
            .mapNotNull { score -> score.toFieldCandidate(privacySafetyEvaluator) }
            .filter { candidate ->
                val disallowed = candidate.forbiddenCategories - ForbiddenNameCategory.LONG_IDENTIFIER
                disallowed.isEmpty()
            }
            .sortedWith(
                compareByDescending<FieldCandidate<String>> { it.semanticConfidence.value }
                    .thenBy { it.sourceLineIndex ?: Int.MAX_VALUE }
            )
            .firstOrNull()

    private fun numberMatches(line: OcrTextLine): List<NumberScore> {
        val normalized = line.normalized.lowercase(Locale.US)
        val anchor = NUMBER_ANCHORS.firstOrNull { normalized.contains(it) } ?: return emptyList()
        if (containsForbiddenNumberContext(normalized)) return emptyList()

        return NUMBER_REGEX.findAll(line.raw).mapNotNull { match ->
            val raw = match.groupValues[1].trim('.', '-', '_', '/', ' ')
            val compact = raw.replace(Regex("[^A-Za-z0-9]"), "")
            if (compact.length !in 3..18 || !compact.any(Char::isDigit)) return@mapNotNull null
            if (compact.all(Char::isDigit) && compact.length > 8) return@mapNotNull null
            NumberScore(raw, line, anchor, scoreNumber(line, anchor))
        }.toList()
    }

    private data class NumberScore(
        val value: String,
        val line: OcrTextLine,
        val anchor: String,
        val score: Int
    ) {
        fun toFieldCandidate(evaluator: PrivacySafetyEvaluator): FieldCandidate<String>? {
            val privacy = evaluator.evaluate(value, PrivacySafetyEvaluator.FIELD_DOCUMENT_NUMBER)
            if (privacy.forbiddenCategories.contains(ForbiddenNameCategory.AMOUNT)) return null

            return privacy.copy(
                semanticConfidence = semanticConfidence(
                    inputQuality = 0.72f,
                    anchorStrength = 0.95f,
                    formatValidity = if (value.any(Char::isLetter)) 0.84f else 0.72f,
                    layoutConsistency = if ((line.blockIndex ?: line.lineIndex) <= 18) 0.72f else 0.42f,
                    crossFieldConsistency = 0.68f
                ),
                anchor = anchor,
                format = "anchored_identifier",
                sourcePageIndex = line.pageIndex,
                sourceBlockIndex = line.blockIndex,
                sourceLineIndex = line.lineIndex
            )
        }
    }
}

class AmountFieldExtractor @Inject constructor(
    private val privacySafetyEvaluator: PrivacySafetyEvaluator
) {
    fun extract(text: OcrDocumentText): FieldCandidate<String>? =
        text.lines
            .asSequence()
            .flatMap { line -> amountMatches(line).asSequence() }
            .withCandidateBudget()
            .sortedWith(compareByDescending<AmountScore> { it.score }.thenBy { it.line.lineIndex })
            .firstOrNull()
            ?.toFieldCandidate(privacySafetyEvaluator)

    private fun amountMatches(line: OcrTextLine): List<AmountScore> {
        val normalized = line.normalized.lowercase(Locale.US)
        val anchor = AMOUNT_ANCHORS.firstOrNull { normalized.contains(it) }

        return AMOUNT_REGEX.findAll(line.raw).mapNotNull { match ->
            val amount = match.value.replace(Regex("\\s+"), " ").trim()
            if (!amount.any(Char::isDigit)) return@mapNotNull null
            if (anchor == null && !amount.contains(CURRENCY_MARKER_REGEX)) return@mapNotNull null
            AmountScore(amount, line, anchor, scoreAmount(line, anchor))
        }.toList()
    }

    private data class AmountScore(
        val value: String,
        val line: OcrTextLine,
        val anchor: String?,
        val score: Int
    ) {
        fun toFieldCandidate(evaluator: PrivacySafetyEvaluator): FieldCandidate<String> {
            val privacy = evaluator.evaluate(value, PrivacySafetyEvaluator.FIELD_AMOUNT)
            return privacy.copy(
                semanticConfidence = semanticConfidence(
                    inputQuality = 0.72f,
                    anchorStrength = if (anchor != null) 0.9f else 0.36f,
                    formatValidity = 0.9f,
                    layoutConsistency = if ((line.blockIndex ?: line.lineIndex) <= 24) 0.68f else 0.36f,
                    crossFieldConsistency = 0.58f
                ),
                anchor = anchor,
                format = "currency_amount",
                sourcePageIndex = line.pageIndex,
                sourceBlockIndex = line.blockIndex,
                sourceLineIndex = line.lineIndex
            )
        }
    }
}

/**
 * Slice 4a candidate budget: every layout-aware extractor inspects at most this many candidates
 * per document, in document order. Candidates beyond the budget are never scored, so extraction
 * cost stays bounded regardless of page count. Applied together with the page and line budgets
 * enforced by LayoutAwareEntityFieldExtractor.
 */
internal const val MAX_CANDIDATES_PER_EXTRACTOR = 12

private const val MAX_LINES_SCANNED_FOR_ISSUER = 16

private fun <T> Sequence<T>.withCandidateBudget(): Sequence<T> =
    take(MAX_CANDIDATES_PER_EXTRACTOR)

/**
 * The issuer's own confidence, the same for every issuer source: an explicit
 * anchor (label, legal form, institution keyword), a name-sized value and a
 * header position. Returning text alone earns only the neutral components.
 */
internal fun issuerConfidence(anchored: Boolean, value: String, line: OcrTextLine): SemanticConfidenceScore =
    semanticConfidence(
        inputQuality = 0.72f,
        anchorStrength = if (anchored) 0.9f else 0.45f,
        formatValidity = if (value.length <= 48) 0.82f else 0.62f,
        layoutConsistency = if ((line.blockIndex ?: line.lineIndex) <= 4) 0.86f else 0.45f,
        crossFieldConsistency = 0.62f
    )

/** The shared field confidence: the plain average of its components, banded. */
internal fun semanticConfidence(
    inputQuality: Float,
    anchorStrength: Float,
    formatValidity: Float,
    layoutConsistency: Float,
    crossFieldConsistency: Float
): SemanticConfidenceScore {
    val components = linkedMapOf(
        SemanticConfidenceComponent.INPUT_QUALITY to inputQuality,
        SemanticConfidenceComponent.ANCHOR_STRENGTH to anchorStrength,
        SemanticConfidenceComponent.FORMAT_VALIDITY to formatValidity,
        SemanticConfidenceComponent.LAYOUT_CONSISTENCY to layoutConsistency,
        SemanticConfidenceComponent.CROSS_FIELD_CONSISTENCY to crossFieldConsistency
    )
    val value = components.values.average().toFloat().coerceIn(0f, 1f)
    val band = when {
        value >= 0.78f -> SemanticConfidenceBand.HIGH
        value >= 0.52f -> SemanticConfidenceBand.MEDIUM
        else -> SemanticConfidenceBand.LOW
    }
    return SemanticConfidenceScore(value = value, band = band, components = components)
}

private fun layoutScore(line: OcrTextLine, topWeighted: Boolean): Int {
    val page = line.pageIndex ?: 0
    val block = line.blockIndex ?: line.lineIndex
    var score = if (page == 0) 8 else -page * 3
    if (topWeighted) {
        score += when {
            block <= 0 -> 16
            block <= 3 -> 10
            block <= 8 -> 4
            else -> -8
        }
        score += when {
            line.lineIndex <= 3 -> 8
            line.lineIndex <= 10 -> 3
            else -> -4
        }
    }
    return score
}

private fun scoreDate(line: OcrTextLine, anchor: String?): Int =
    layoutScore(line, topWeighted = false) + if (anchor != null) 28 else 6

private fun scoreNumber(line: OcrTextLine, anchor: String): Int =
    layoutScore(line, topWeighted = false) + 32 + anchor.length.coerceAtMost(12)

private fun scoreAmount(line: OcrTextLine, anchor: String?): Int =
    layoutScore(line, topWeighted = false) + if (anchor != null) 24 else 8

private fun normalizeDate(year: String, month: String, day: String): String? {
    val parsedMonth = month.toIntOrNull() ?: return null
    val parsedDay = day.toIntOrNull() ?: return null
    if (parsedMonth !in 1..12 || parsedDay !in 1..31) return null
    return "%s-%02d-%02d".format(Locale.US, year, parsedMonth, parsedDay)
}

private fun isNonDocumentDateLine(line: String): Boolean =
    NON_DOCUMENT_DATE_MARKERS.any { line.lowercase(Locale.US).contains(it) }

private fun isIssuerNoise(value: String): Boolean {
    val normalized = value.lowercase(Locale.US)
    if (normalized.contains("redacted")) return true
    if (normalized.contains("@") || normalized.contains("iban")) return true
    if (ISSUER_NOISE.any { normalized.contains(it) }) return true
    if (IssuerValueGuard.isPaymentTerm(value)) return true
    if (IssuerValueGuard.isPageNumber(value)) return true
    if (IssuerValueGuard.isRecipientLabel(value)) return true
    val digits = value.count(Char::isDigit)
    return digits > value.length / 3
}

private fun containsForbiddenNumberContext(line: String): Boolean =
    NUMBER_FORBIDDEN_CONTEXT.any { line.contains(it) }

private val ISSUER_ANCHOR_PREFIX =
    Regex("(?i)^\\s*(seller|vendor|sprzedawca|wystawca|issuer|firma|company|anbieter|aussteller)\\s*:?\\s*")

private val ISSUER_ANCHORS = listOf(
    "seller",
    "vendor",
    "sprzedawca",
    "wystawca",
    "issuer",
    "firma",
    "company",
    "anbieter",
    "aussteller"
)

private val INSTITUTION_MARKERS = listOf(
    "bank",
    "gmbh",
    "sp. z o.o",
    "s.a.",
    "ltd",
    "inc",
    "clinic",
    "praxis",
    "insurance",
    "ubezpieczenie",
    "urzad",
    "finanzamt",
    "poczta"
)

private val ISSUER_NOISE = listOf(
    "invoice",
    "rechnung",
    "faktura",
    "receipt",
    "total",
    "amount",
    "summe",
    "razem",
    "customer",
    "kunde",
    "client",
    "phone",
    "www."
)

private val DATE_ANCHORS = listOf(
    "invoice date",
    "date issued",
    "data wystawienia",
    "data dokumentu",
    "rechnungsdatum",
    "datum",
    "fecha de emision",
    "date d'emission",
    "data emissione"
)

private val NON_DOCUMENT_DATE_MARKERS = listOf(
    "date of birth",
    "data urodzenia",
    "geburtsdatum",
    "birthday",
    "due date",
    "termin platnosci",
    "zahlungsfrist",
    "fallig"
)

private val NUMBER_ANCHORS = listOf(
    "invoice no",
    "invoice number",
    "invoice #",
    "rechnungsnummer",
    "faktura nr",
    "nr faktury",
    "document no",
    "document number",
    "reference",
    "ref.",
    "policy no",
    "contract no",
    "umowa nr"
)

private val NUMBER_FORBIDDEN_CONTEXT = listOf(
    "iban",
    "account",
    "konto",
    "bankverbindung",
    "pesel",
    "nip",
    "regon",
    "patient",
    "geburtsdatum"
)

private val AMOUNT_ANCHORS = listOf(
    "total",
    "total due",
    "amount",
    "balance due",
    "razem",
    "do zaplaty",
    "summe",
    "gesamtbetrag",
    "zu zahlen",
    "montant",
    "importe",
    "totale"
)

private val ISO_DATE_REGEX = Regex("\\b(20\\d{2})[-/.](\\d{1,2})[-/.](\\d{1,2})\\b")
private val EUROPEAN_DATE_REGEX = Regex("\\b(\\d{1,2})[-/.](\\d{1,2})[-/.](20\\d{2})\\b")
private val NUMBER_REGEX =
    Regex("(?i)(?:invoice\\s*(?:no\\.?|number|#)|rechnungsnummer|faktura\\s*nr\\.?|nr\\s*faktury|document\\s*(?:no\\.?|number)|reference|ref\\.?|policy\\s*no\\.?|contract\\s*no\\.?|umowa\\s*nr\\.?)\\s*[:#-]?\\s*([A-Z0-9][A-Z0-9/._-]{2,24})")
private val AMOUNT_REGEX =
    Regex("(?i)\\b\\d{1,3}(?:[ .]\\d{3})*[,.]\\d{2}\\s?(?:eur|pln|usd|gbp|chf|zl|zloty|euro)?\\b|\\b\\d+[,.]\\d{2}\\s?(?:eur|pln|usd|gbp|chf|zl|zloty|euro)\\b")
private val CURRENCY_MARKER_REGEX = Regex("(?i)\\b(eur|pln|usd|gbp|chf|zl|zloty|euro)\\b")
