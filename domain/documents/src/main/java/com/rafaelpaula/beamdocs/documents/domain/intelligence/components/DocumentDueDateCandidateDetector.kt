package com.rafaelpaula.beamdocs.documents.domain.intelligence.components

import com.rafaelpaula.beamdocs.documents.domain.intelligence.DocumentDueDateCandidate
import com.rafaelpaula.beamdocs.documents.domain.intelligence.OcrTextEntityType
import java.text.Normalizer
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException
import javax.inject.Inject

class DocumentDueDateCandidateDetector @Inject constructor(
    private val entityReader: OcrTextEntityReader
) {

    fun detect(
        rawText: String?,
        documentIssueDateIso: String? = null
    ): DocumentDueDateCandidate? {
        val text = rawText?.takeIf { it.isNotBlank() } ?: return null
        val lines = text.toIndexedLines()
        val read = entityReader.read(text)
        val entityDates = read.entities
            .filter { it.type == OcrTextEntityType.DATE }
            .mapNotNull { span ->
                val value = text.substring(span.startOffset, span.endOffset)
                val dueDate = parseDate(value) ?: return@mapNotNull null
                RawDateCandidate(span.startOffset, span.endOffset, value, dueDate)
            }
        val regexDates = DATE_CANDIDATE.findAll(text)
            .mapNotNull { match ->
                val dueDate = parseDate(match.value) ?: return@mapNotNull null
                RawDateCandidate(match.range.first, match.range.last + 1, match.value, dueDate)
            }
        val concreteDueDate = (entityDates + regexDates)
            .distinctBy { "${it.dueDate}|${it.startOffset}|${it.endOffset}" }
            .mapNotNull { date ->
                val lineIndex = lines.indexOfLine(date.startOffset) ?: return@mapNotNull null
                val contextLines = lines.windowAround(lineIndex)
                val score = scoreContext(
                    dateLine = lines[lineIndex].text,
                    contextLines = contextLines.map { it.text }
                )
                if (score <= 0f) return@mapNotNull null
                ScoredCandidate(
                    candidate = DocumentDueDateCandidate(
                        dueDate = date.dueDate.format(DateTimeFormatter.ISO_DATE),
                        sourceText = date.sourceText,
                        confidence = (score / MAX_SCORE).coerceIn(0f, 1f)
                    ),
                    score = score
                )
            }
            .sortedByDescending { it.score }

        selectConcreteDueDate(concreteDueDate)?.let { return it }

        val issueDate = parseTrustedIssueDate(documentIssueDateIso)
            ?: findTrustedIssueDate(lines)
            ?: return null
        val relativeTerms = findRelativeDueTerms(text)
        if (relativeTerms.size != 1) return null
        val relativeTerm = relativeTerms.single()
        val dueDate = issueDate.plusDays(relativeTerm.days.toLong())
        return DocumentDueDateCandidate(
            dueDate = dueDate.format(DateTimeFormatter.ISO_DATE),
            sourceText = relativeTerm.sourceText,
            confidence = RELATIVE_TERM_CONFIDENCE
        )
    }

    private fun selectConcreteDueDate(scored: List<ScoredCandidate>): DocumentDueDateCandidate? {
        val winner = scored.firstOrNull() ?: return null
        if (winner.score < MIN_WINNER_SCORE) return null
        if (scored.drop(1).any { it.score >= MIN_WINNER_SCORE }) return null
        val runnerUp = scored.getOrNull(1)
        if (runnerUp != null && winner.score - runnerUp.score < MIN_SCORE_GAP) return null
        return winner.candidate
    }

    private fun scoreContext(dateLine: String, contextLines: List<String>): Float {
        val normalizedDateLine = dateLine.normalizedForMatch()
        if (REJECT_LABELS.any { normalizedDateLine.contains(it) }) return 0f
        val normalizedContext = contextLines
            .joinToString(" ") { it.normalizedForMatch() }

        var score = 0f
        STRONG_DUE_PHRASES.forEach { phrase ->
            if (normalizedContext.contains(phrase)) {
                score += 3f
                score += if (normalizedDateLine.contains(phrase)) 2f else 1f
            }
        }
        DUE_WORDS.forEach { word ->
            if (normalizedContext.contains(word)) score += 2f
        }
        PAYMENT_WORDS.forEach { word ->
            if (normalizedContext.contains(word)) score += 1f
        }
        if (INVOICE_CONTEXT_WORDS.any { normalizedContext.contains(it) }) score += 2f
        if (AMOUNT_HINT.containsMatchIn(normalizedContext)) score += 1f
        return score.coerceAtMost(MAX_SCORE)
    }

    private fun parseDate(value: String): LocalDate? {
        ISO_FORMATTERS.forEach { formatter ->
            runCatching { LocalDate.parse(value.replace('/', '-').replace('.', '-'), formatter) }
                .getOrNull()
                ?.let { return it }
        }

        val match = EURO_DATE.matchEntire(value.trim()) ?: return null
        val day = match.groupValues[1].toIntOrNull() ?: return null
        val month = match.groupValues[2].toIntOrNull() ?: return null
        val year = match.groupValues[3].toIntOrNull() ?: return null
        return try {
            LocalDate.of(year, month, day)
        } catch (_: DateTimeParseException) {
            null
        } catch (_: RuntimeException) {
            null
        }
    }

    private fun parseTrustedIssueDate(documentIssueDateIso: String?): LocalDate? =
        documentIssueDateIso
            ?.takeIf { ISO_DATE_ONLY.matches(it) }
            ?.let {
                try {
                    LocalDate.parse(it, DateTimeFormatter.ISO_DATE)
                } catch (_: DateTimeParseException) {
                    null
                }
            }

    private fun findTrustedIssueDate(lines: List<IndexedLine>): LocalDate? {
        val allowPaymentNoticeDate = hasTrustedPaymentNoticeContext(lines)
        val candidates = lines.mapIndexedNotNull { index, line ->
            val normalized = line.text.normalizedForMatch()
            if (REJECT_BASE_DATE_LABELS.any { normalized.contains(it) }) return@mapIndexedNotNull null
            val label = TRUSTED_BASE_DATE_LABELS.firstOrNull { normalized.contains(it) }
                ?: PAYMENT_NOTICE_BASE_DATE_LABELS.firstOrNull { allowPaymentNoticeDate && normalized.contains(it) }
                ?: return@mapIndexedNotNull null
            val windowText = lines
                .subList(index, (index + BASE_DATE_LOOKAHEAD_LINES).coerceAtMost(lines.lastIndex) + 1)
                .joinToString("\n") { it.text }
            val date = firstDateIn(windowText) ?: return@mapIndexedNotNull null
            BaseDateCandidate(date = date, label = label, lineIndex = index)
        }
        return candidates
            .distinctBy { it.date }
            .singleOrNull()
            ?.date
    }

    private fun hasTrustedPaymentNoticeContext(lines: List<IndexedLine>): Boolean {
        val normalizedText = lines.joinToString(" ") { it.text.normalizedForMatch() }
        return PAYMENT_NOTICE_CONTEXT_WORDS.any(normalizedText::contains)
    }

    private fun firstDateIn(text: String): LocalDate? =
        DATE_CANDIDATE.findAll(text)
            .mapNotNull { parseDate(it.value) }
            .firstOrNull()

    private fun findRelativeDueTerms(text: String): List<RelativeDueTerm> {
        val normalized = text.normalizedForMatch()
        return RELATIVE_TERM_PATTERNS
            .flatMap { pattern ->
                pattern.regex.findAll(normalized).mapNotNull { match ->
                    val days = match.groupValues.getOrNull(pattern.daysGroupIndex)
                        ?.toIntOrNull()
                        ?: return@mapNotNull null
                    if (days !in SUPPORTED_RELATIVE_DAYS) return@mapNotNull null
                    RelativeDueTerm(
                        days = days,
                        sourceText = match.value
                    )
                }.toList()
            }
            .distinctBy { "${it.days}|${it.sourceText}" }
    }

    private fun String.normalizedForMatch(): String =
        Normalizer.normalize(lowercase(), Normalizer.Form.NFD)
            .replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "")
            .replace('\u0142', 'l')
            .replace(Regex("[^\\p{L}\\p{N}]+"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()

    private fun String.toIndexedLines(): List<IndexedLine> {
        val result = mutableListOf<IndexedLine>()
        var start = 0
        splitToSequence('\n').forEach { line ->
            result += IndexedLine(startOffset = start, endOffset = start + line.length, text = line)
            start += line.length + 1
        }
        return result.ifEmpty { listOf(IndexedLine(0, length, this)) }
    }

    private fun List<IndexedLine>.indexOfLine(offset: Int): Int? =
        indexOfFirst { offset in it.startOffset..it.endOffset }
            .takeIf { it >= 0 }

    private fun List<IndexedLine>.windowAround(index: Int): List<IndexedLine> {
        val start = (index - CONTEXT_LINE_RADIUS).coerceAtLeast(0)
        val end = (index + CONTEXT_LINE_RADIUS).coerceAtMost(lastIndex)
        return subList(start, end + 1)
    }

    private data class IndexedLine(
        val startOffset: Int,
        val endOffset: Int,
        val text: String
    )

    private data class RawDateCandidate(
        val startOffset: Int,
        val endOffset: Int,
        val sourceText: String,
        val dueDate: LocalDate
    )

    private data class RelativeDueTerm(
        val days: Int,
        val sourceText: String
    )

    private data class BaseDateCandidate(
        val date: LocalDate,
        val label: String,
        val lineIndex: Int
    )

    private data class ScoredCandidate(
        val candidate: DocumentDueDateCandidate,
        val score: Float
    )

    private data class RelativeTermPattern(
        val regex: Regex,
        val daysGroupIndex: Int = 1
    )

    private companion object {
        const val MIN_WINNER_SCORE = 7f
        const val MIN_SCORE_GAP = 3f
        const val MAX_SCORE = 12f
        const val CONTEXT_LINE_RADIUS = 2
        const val BASE_DATE_LOOKAHEAD_LINES = 2
        const val RELATIVE_TERM_CONFIDENCE = 0.82f

        val EURO_DATE = Regex("\\s*(\\d{1,2})[-/.](\\d{1,2})[-/.](20\\d{2})\\s*")
        val DATE_CANDIDATE = Regex("\\b\\d{1,4}[-/.]\\d{1,2}[-/.]\\d{1,4}\\b")
        val ISO_DATE_ONLY = Regex("\\d{4}-\\d{2}-\\d{2}")
        val ISO_FORMATTERS = listOf(
            DateTimeFormatter.ISO_DATE,
            DateTimeFormatter.ofPattern("yyyy-M-d")
        )
        val SUPPORTED_RELATIVE_DAYS = setOf(7, 14, 30, 45, 60)
        val RELATIVE_TERM_PATTERNS = listOf(
            RelativeTermPattern(Regex("\\bnet\\s*(7|14|30|45|60)\\b")),
            RelativeTermPattern(Regex("\\bdue\\s+within\\s+(7|14|30|45|60)\\s+days\\b")),
            RelativeTermPattern(Regex("\\bwithin\\s+(7|14|30|45|60)\\s+days\\b")),
            RelativeTermPattern(Regex("\\bplatne\\s+w\\s+ciagu\\s+(7|14|30|45|60)\\s+dni\\b")),
            RelativeTermPattern(Regex("\\bzaplata\\s+w\\s+ciagu\\s+(7|14|30|45|60)\\s+dni\\b")),
            RelativeTermPattern(Regex("\\btermin\\s+platnosci\\s+(7|14|30|45|60)\\s+dni\\b")),
            RelativeTermPattern(Regex("\\bplatne\\s+w\\s+terminie\\s+(7|14|30|45|60)\\s+dni\\b")),
            RelativeTermPattern(Regex("\\bzahlbar\\s+innerhalb\\s+von\\s+(7|14|30|45|60)\\s+tagen\\b")),
            RelativeTermPattern(Regex("\\bzahlbar\\s+innerhalb\\s+(7|14|30|45|60)\\s+tagen\\b")),
            RelativeTermPattern(Regex("\\binnerhalb\\s+von\\s+(7|14|30|45|60)\\s+tagen\\b")),
            RelativeTermPattern(Regex("\\bzahlungsziel\\s+(7|14|30|45|60)\\s+tage\\b")),
            RelativeTermPattern(Regex("\\b(7|14|30|45|60)\\s+tage\\s+netto\\b")),
            RelativeTermPattern(Regex("\\bbinnen\\s+(7|14|30|45|60)\\s+dagen\\b"))
        )
        val AMOUNT_HINT = Regex("\\b\\d+[,.]\\d{2}\\b|\\b(?:pln|eur|usd|gbp|chf|zl|eur)\\b")

        val STRONG_DUE_PHRASES = listOf(
            "termin platnosci",
            "termin zaplaty",
            "data platnosci",
            "prosimy o zaplate do",
            "naleznosc do zaplaty",
            "wezwanie do zaplaty",
            "payment due date",
            "payment due",
            "due date",
            "payment terms",
            "payment is due",
            "invoice is due",
            "invoice is overdue",
            "payable upon receipt",
            "pay by",
            "payable by",
            "nie pozniej",
            "zahlungsfrist",
            "bis spatestens",
            "bis spaetestens",
            "bitte bezahlen",
            "rechnung bis",
            "zahlung bis",
            "zahlbar bis",
            "fallig am",
            "faellig am",
            "falligkeitsdatum",
            "zahlungsziel",
            "mahnung",
            "plazo de pago",
            "fecha de vencimiento",
            "pago pendiente",
            "pago vencido",
            "pagar antes de",
            "vence el",
            "prazo de pagamento",
            "data de vencimento",
            "pagamento devido",
            "fatura vencida",
            "pagar ate",
            "delai de paiement",
            "date d echeance",
            "conditions de paiement",
            "facture impayee",
            "paiement en retard",
            "a payer avant le",
            "termine di pagamento",
            "termini di pagamento",
            "scadenza del pagamento",
            "fattura scaduta",
            "pagamento in ritardo",
            "da pagare entro il",
            "betalingstermijn",
            "vervaldatum",
            "betalingsvoorwaarden",
            "factuur vervaldatum",
            "achterstallige betaling",
            "betaal voor"
        )
        val DUE_WORDS = listOf(
            "termin",
            "deadline",
            "due",
            "fallig",
            "faellig",
            "zahlbar",
            "vencimiento",
            "vencido",
            "vencida",
            "vencimento",
            "echeance",
            "scadenza",
            "vervaldatum"
        )
        val PAYMENT_WORDS = listOf(
            "platnosc",
            "platnosci",
            "zaplaty",
            "zaplacic",
            "payment",
            "payable",
            "zahlung",
            "zahlen",
            "pagamento",
            "pago",
            "paiement",
            "pagare",
            "betaling",
            "betaal"
        )
        val INVOICE_CONTEXT_WORDS = listOf(
            "faktura",
            "rachunek",
            "rechnung",
            "invoice",
            "factura",
            "fatura",
            "facture",
            "fattura",
            "factuur"
        )
        val REJECT_LABELS = listOf(
            "data wystawienia",
            "data sprzedazy",
            "invoice date",
            "date issued",
            "issue date",
            "date of issue",
            "rechnungsdatum",
            "ausstellungsdatum",
            "leistungsdatum"
        )
        val TRUSTED_BASE_DATE_LABELS = listOf(
            "invoice date",
            "date issued",
            "issue date",
            "data wystawienia",
            "rechnungsdatum",
            "ausstellungsdatum"
        )
        val PAYMENT_NOTICE_BASE_DATE_LABELS = listOf(
            "datum"
        )
        val PAYMENT_NOTICE_CONTEXT_WORDS = listOf(
            "zahlungsaufforderung",
            "tatvorwurf",
            "kontrollentgelt",
            "vertragsstrafe",
            "verwarnung",
            "bussgeldstelle",
            "bußgeldstelle",
            "ordnungswidrigkeit",
            "aktenzeichen",
            "kennzeichen",
            "parken ohne parkscheibe"
        )
        val REJECT_BASE_DATE_LABELS = listOf(
            "service date",
            "delivery date",
            "scan date",
            "leistungsdatum",
            "lieferdatum",
            "data sprzedazy"
        )
    }
}
