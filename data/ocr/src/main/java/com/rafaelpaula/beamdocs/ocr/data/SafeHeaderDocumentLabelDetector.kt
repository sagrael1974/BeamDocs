package com.rafaelpaula.beamdocs.ocr.data

import com.rafaelpaula.beamdocs.documents.domain.intelligence.DocumentType
import java.text.Normalizer
import java.util.Locale

internal object SafeHeaderDocumentLabelDetector {

    data class SafeHeaderLabel(
        val label: String
    )

    fun detect(rawHeaderText: String, documentType: DocumentType): SafeHeaderLabel? {
        val lines = rawHeaderText
            .lines()
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .take(MAX_HEADER_LINES)

        if (lines.isEmpty()) return null

        val normalizedLines = lines.map(::normalizeForMatching)
        return when (documentType) {
            DocumentType.MEDICAL -> detectMedicalLabel(normalizedLines)
            else -> null
        }
    }

    private fun detectMedicalLabel(lines: List<String>): SafeHeaderLabel? {
        lines.forEach { line ->
            if (NEGATIVE_REFERRAL_CONTEXT.any(line::contains)) return@forEach
            MEDICAL_REFERRAL_RULES.firstOrNull { rule -> rule.matches(line) }?.let { rule ->
                return SafeHeaderLabel(rule.safeLabel)
            }
        }
        return null
    }

    private fun normalizeForMatching(value: String): String =
        Normalizer.normalize(value, Normalizer.Form.NFD)
            .replace(Regex("\\p{Mn}+"), "")
            .lowercase(Locale.US)
            .replace(Regex("\\s+"), " ")
            .trim()

    private data class HeaderLabelRule(
        val safeLabel: String,
        val patterns: List<Regex>
    ) {
        fun matches(line: String): Boolean = patterns.any { it.containsMatchIn(line) }
    }

    private const val MAX_HEADER_LINES = 8

    private val NEGATIVE_REFERRAL_CONTEXT = listOf(
        "skierowanie: brak",
        "skierowania: brak",
        "no referral",
        "referral: none",
        "referral none",
        "keine uberweisung",
        "ohne uberweisung"
    )

    private val MEDICAL_REFERRAL_RULES = listOf(
        HeaderLabelRule(
            safeLabel = "Skierowanie",
            patterns = listOf(
                Regex("""\be?skierowanie\b"""),
                Regex("""\bskierowanie\s+do\b""")
            )
        ),
        HeaderLabelRule(
            safeLabel = "Referral",
            patterns = listOf(
                Regex("""\bmedical\s+referral\b"""),
                Regex("""\breferral\s+(form|letter|request)\b""")
            )
        ),
        HeaderLabelRule(
            safeLabel = "Uberweisung",
            patterns = listOf(
                Regex("""\buberweisung\b"""),
                Regex("""\buberweisungsschein\b""")
            )
        ),
        HeaderLabelRule(
            safeLabel = "Ordonnance",
            patterns = listOf(
                Regex("""\bordonnance\b""")
            )
        ),
        HeaderLabelRule(
            safeLabel = "Remision",
            patterns = listOf(
                Regex("""\bremision\b""")
            )
        ),
        HeaderLabelRule(
            safeLabel = "Impegnativa",
            patterns = listOf(
                Regex("""\bimpegnativa\b""")
            )
        )
    )
}
