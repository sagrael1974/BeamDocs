package com.rafaelpaula.beamdocs.documents.domain.intelligence.components

import com.rafaelpaula.beamdocs.documents.domain.intelligence.OcrTextEntityScope
import com.rafaelpaula.beamdocs.documents.domain.intelligence.OcrTextEntitySpan
import com.rafaelpaula.beamdocs.documents.domain.intelligence.OcrTextEntityType
import com.rafaelpaula.beamdocs.documents.domain.intelligence.OcrTextLayout
import javax.inject.Inject

interface OcrTextEntityDetector {
    val scope: OcrTextEntityScope
    fun detect(layout: OcrTextLayout): List<OcrTextEntitySpan>
}

class OcrTextEntityDetectorRegistry(
    private val globalDetectors: List<OcrTextEntityDetector>,
    private val countrySpecificDetectors: Map<String, List<OcrTextEntityDetector>> = emptyMap()
) {
    fun detect(layout: OcrTextLayout, countryCode: String? = null): List<OcrTextEntitySpan> {
        val countryDetectors = countryCode
            ?.uppercase()
            ?.let { countrySpecificDetectors[it] }
            .orEmpty()

        return (globalDetectors + countryDetectors)
            .flatMap { it.detect(layout) }
            .dedupeOverlaps()
    }

    companion object {
        fun default(): OcrTextEntityDetectorRegistry =
            OcrTextEntityDetectorRegistry(
                globalDetectors = listOf(GlobalOcrTextEntityDetector()),
                countrySpecificDetectors = mapOf("PL" to listOf(PolishOcrTextEntityDetector()))
            )
    }
}

class GlobalOcrTextEntityDetector @Inject constructor() : OcrTextEntityDetector {

    override val scope: OcrTextEntityScope = OcrTextEntityScope.GLOBAL

    override fun detect(layout: OcrTextLayout): List<OcrTextEntitySpan> {
        val text = layout.plainText
        if (text.isBlank()) return emptyList()

        return buildList {
            addMatches(text, OcrTextEntityType.IBAN, GERMAN_IBAN_REGEX)
            addMatches(text, OcrTextEntityType.IBAN, IBAN_REGEX) { it.value.compactIban().isLikelyIban() }
            addMatches(text, OcrTextEntityType.IBAN, OCR_CONFUSED_GERMAN_IBAN_REGEX) {
                it.value.compactIban().normalizeGermanIbanOcrConfusions().isLikelyGermanIban()
            }
            addMatches(text, OcrTextEntityType.EMAIL, EMAIL_REGEX)
            addMatches(text, OcrTextEntityType.URL, URL_REGEX)
            addMatches(text, OcrTextEntityType.DATE, ISO_DATE_REGEX) { text.isUsefulDateMatch(it) }
            addMatches(text, OcrTextEntityType.DATE, EURO_DATE_REGEX) { text.isUsefulDateMatch(it) }
            addMatches(text, OcrTextEntityType.AMOUNT, AMOUNT_REGEX)
            addMatches(text, OcrTextEntityType.PHONE, PHONE_REGEX) { text.isLikelyPhoneMatch(it) }
            addReferenceMatches(text)
        }.dedupeOverlaps()
    }

    private fun MutableList<OcrTextEntitySpan>.addMatches(
        text: String,
        type: OcrTextEntityType,
        regex: Regex,
        include: (MatchResult) -> Boolean = { true }
    ) {
        regex.findAll(text)
            .filter(include)
            .forEach { match ->
                add(
                    OcrTextEntitySpan(
                        type = type,
                        startOffset = match.range.first,
                        endOffset = match.range.last + 1,
                        scope = scope
                    )
                )
            }
    }

    private fun MutableList<OcrTextEntitySpan>.addReferenceMatches(text: String) {
        REFERENCE_REGEX.findAll(text).forEach { match ->
            val group = match.groups[1] ?: return@forEach
            val value = group.value.trim()
            if (!value.isUsefulReferenceValue()) return@forEach

            add(
                OcrTextEntitySpan(
                    type = OcrTextEntityType.REFERENCE,
                    startOffset = group.range.first,
                    endOffset = group.range.last + 1,
                    scope = scope
                )
            )
        }
    }

    private companion object {
        val GERMAN_IBAN_REGEX = Regex("\\bDE\\d{2}(?:[ \\t-]?\\d{4}){4}[ \\t-]?\\d{2}\\b")
        val IBAN_REGEX = Regex("\\b[A-Z]{2}\\d{2}(?:[\\s-]?[A-Z0-9]{4}){3,7}\\b")
        val OCR_CONFUSED_GERMAN_IBAN_REGEX = Regex("\\bD[E3][A-Z0-9]{2}(?:[ \\t-]*[A-Z0-9]){14,30}\\b")
        val EMAIL_REGEX = Regex("\\b[A-Z0-9._%+-]+@[A-Z0-9.-]+\\.[A-Z]{2,}\\b", RegexOption.IGNORE_CASE)
        val URL_REGEX = Regex("\\b(?:https?://|www\\.)[^\\s<>()]+", RegexOption.IGNORE_CASE)
        val ISO_DATE_REGEX = Regex("\\b20\\d{2}[-/.](?:0?[1-9]|1[0-2])[-/.](?:0?[1-9]|[12]\\d|3[01])\\b")
        val EURO_DATE_REGEX = Regex("\\b(?:0?[1-9]|[12]\\d|3[01])[-/.](?:0?[1-9]|1[0-2])[-/.]20\\d{2}\\b")
        val AMOUNT_REGEX = Regex(
            "(?i)(?:(?:\\b\\d{1,3}(?:[ .]\\d{3})*[,.]\\d{2}|\\b\\d+[,.]\\d{2})\\s*(?:EUR|PLN|USD|GBP|CHF|€|zł|zl)|(?:\\b(?:EUR|PLN|USD|GBP|CHF)|€|zł|zl)\\s*(?:\\d{1,3}(?:[ .]\\d{3})*|\\d+)[,.]\\d{2})(?=$|\\s|[,.);])"
        )
        val PHONE_REGEX = Regex("(?<![A-Z0-9])(?:\\+\\d{1,3}[\\s-]?)?(?:\\(?\\d{2,4}\\)?[\\s-]?){2,5}\\d{2,4}(?![A-Z0-9])")
        val REFERENCE_REGEX = Regex(
            "(?i)\\b(?:invoice\\s*(?:no\\.?\\b|number|#)|rechnung(?:snummer)?|faktura\\s*(?:nr\\.?\\b|numer)?|nr\\.?\\b|no\\.?\\b|ref\\.?\\b|reference|umowa\\s*nr\\.?\\b)\\s*[:#-]?\\s*([A-Z0-9][A-Z0-9/._-]{2,24})\\b"
        )
    }
}

class PolishOcrTextEntityDetector @Inject constructor() : OcrTextEntityDetector {

    override val scope: OcrTextEntityScope = OcrTextEntityScope.COUNTRY_SPECIFIC

    override fun detect(layout: OcrTextLayout): List<OcrTextEntitySpan> {
        val text = layout.plainText
        if (text.isBlank()) return emptyList()

        return POLISH_BANK_ACCOUNT_REGEX.findAll(text)
            .filter { match -> text.isLikelyPolishBankAccountMatch(match) }
            .map { match ->
                OcrTextEntitySpan(
                    type = OcrTextEntityType.BANK_ACCOUNT,
                    startOffset = match.range.first,
                    endOffset = match.range.last + 1,
                    scope = scope
                )
            }
            .toList()
    }

    private companion object {
        val POLISH_BANK_ACCOUNT_REGEX = Regex("(?<!\\d)(?:\\d[ \\t-]*){25}\\d(?!\\d)")
    }
}

private fun List<OcrTextEntitySpan>.dedupeOverlaps(): List<OcrTextEntitySpan> =
    sortedWith(compareBy<OcrTextEntitySpan> { it.startOffset }.thenBy { it.priority() })
        .fold(emptyList<OcrTextEntitySpan>()) { accepted, candidate ->
            if (accepted.any { it.overlaps(candidate) }) {
                accepted
            } else {
                accepted + candidate
            }
        }
        .sortedBy { it.startOffset }

private fun OcrTextEntitySpan.overlaps(other: OcrTextEntitySpan): Boolean =
    startOffset < other.endOffset && other.startOffset < endOffset

private fun OcrTextEntitySpan.priority(): Int = when (type) {
    OcrTextEntityType.IBAN -> 0
    OcrTextEntityType.BANK_ACCOUNT -> 1
    OcrTextEntityType.EMAIL -> 2
    OcrTextEntityType.URL -> 3
    OcrTextEntityType.REFERENCE -> 4
    OcrTextEntityType.AMOUNT -> 5
    OcrTextEntityType.DATE -> 6
    OcrTextEntityType.PHONE -> 7
}

private fun String.compactIban(): String =
    filter { it.isLetterOrDigit() }.uppercase()

private fun String.isLikelyIban(): Boolean =
    length in 15..34 && take(2).all { it.isLetter() } && drop(2).take(2).all { it.isDigit() }

private fun String.isLikelyGermanIban(): Boolean =
    length == GERMAN_IBAN_LENGTH &&
        startsWith("DE") &&
        drop(2).all { it.isDigit() }

private fun String.normalizeGermanIbanOcrConfusions(): String {
    if (length < 2) return this
    val country = take(2)
        .replace('3', 'E')
    val account = drop(2).map { char ->
        when (char) {
            'O', 'Q', 'D' -> '0'
            'I', 'L' -> '1'
            'Z' -> '2'
            'S' -> '5'
            'G' -> '6'
            'B' -> '8'
            else -> char
        }
    }.joinToString("")
    return country + account
}

private fun String.digitCount(): Int = count { it.isDigit() }

private fun String.isUsefulReferenceValue(): Boolean {
    val normalized = lowercase().trim('.', '-', '_', '/', ' ')
    return any { it.isDigit() } &&
        length >= 4 &&
        normalized !in REFERENCE_REJECT_VALUES &&
        REFERENCE_REJECT_PREFIXES.none { normalized.startsWith(it) }
}

private fun String.isLikelyPhoneMatch(match: MatchResult): Boolean {
    val value = match.value.trim()
    if (value.digitCount() !in 7..15) return false
    if (value.startsWith("+")) return true

    val contextStart = (match.range.first - PHONE_CONTEXT_CHARS).coerceAtLeast(0)
    val context = substring(contextStart, match.range.first).lowercase()
    return PHONE_LABELS.any { context.contains(it) } &&
        PHONE_REJECT_CONTEXT.none { context.contains(it) }
}

private fun String.isLikelyPolishBankAccountMatch(match: MatchResult): Boolean {
    if (match.value.digitCount() != POLISH_BANK_ACCOUNT_DIGITS) return false

    val contextStart = (match.range.first - BANK_ACCOUNT_CONTEXT_CHARS).coerceAtLeast(0)
    val context = substring(contextStart, match.range.first).lowercase()
    return BANK_ACCOUNT_LABELS.any { context.contains(it) }
}

private fun String.isUsefulDateMatch(match: MatchResult): Boolean {
    val line = lineAround(match.range.first)
    val normalizedLine = line.lowercase()
    val dateCount = DATE_REGEXES.sumOf { it.findAll(line).count() }
    if (dateCount <= 1) return true

    val hasUsefulDateLabel = USEFUL_DATE_LABELS.any { normalizedLine.contains(it) }
    val hasTableContext = DATE_TABLE_CONTEXT.any { normalizedLine.contains(it) }
    return hasUsefulDateLabel && !hasTableContext
}

private fun String.lineAround(offset: Int): String {
    val start = lastIndexOf('\n', startIndex = offset).let { if (it == -1) 0 else it + 1 }
    val end = indexOf('\n', startIndex = offset).let { if (it == -1) length else it }
    return substring(start, end)
}

private const val PHONE_CONTEXT_CHARS = 24
private const val BANK_ACCOUNT_CONTEXT_CHARS = 64
private const val POLISH_BANK_ACCOUNT_DIGITS = 26
private const val GERMAN_IBAN_LENGTH = 22

private val PHONE_LABELS = listOf(
    "tel", "telefon", "phone", "mobile", "kontakt", "contact"
)

private val BANK_ACCOUNT_LABELS = listOf(
    "rachunek bankowy",
    "rachunek",
    "konto",
    "nr konta",
    "nr rachunku",
    "bankowy nr",
    "bankowego nr",
    "account"
)

private val PHONE_REJECT_CONTEXT = listOf(
    "licznik", "licznika", "ident", "nr bud", "odczyt", "stan"
)

private val REFERENCE_REJECT_VALUES = setOf(
    "licznik", "licznika", "bud", "budynek", "ident", "data", "date", "datum"
)

private val REFERENCE_REJECT_PREFIXES = listOf(
    "licznik", "licznika", "bud", "ident"
)

private val USEFUL_DATE_LABELS = listOf(
    "data", "date", "datum", "dn", "na dzien", "na dzień", "termin", "deadline", "nie pozniej", "nie później"
)

private val DATE_TABLE_CONTEXT = listOf(
    "stan poprzedni", "stan aktualny", "koszty", "stawka", "odczyt", "licznik", "licznika"
)

private val DATE_REGEXES = listOf(
    Regex("\\b20\\d{2}[-/.](?:0?[1-9]|1[0-2])[-/.](?:0?[1-9]|[12]\\d|3[01])\\b"),
    Regex("\\b(?:0?[1-9]|[12]\\d|3[01])[-/.](?:0?[1-9]|1[0-2])[-/.]20\\d{2}\\b")
)
