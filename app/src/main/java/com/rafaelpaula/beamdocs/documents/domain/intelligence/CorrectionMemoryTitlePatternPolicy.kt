package com.rafaelpaula.beamdocs.documents.domain.intelligence

import java.text.Normalizer
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object CorrectionMemoryTitlePatternPolicy {
    const val VERSION_PREFIX = "TITLE_PATTERN_V1"
    const val TOKEN_DATE = "DATE"
    const val TOKEN_MONTH_YEAR = "MONTH_YEAR"

    private val genericTitleTokens = mapOf(
        "MANDAT" to TOKEN_DATE,
        "FAKTURA" to TOKEN_DATE,
        "INVOICE" to TOKEN_DATE,
        "RACHUNEK" to TOKEN_DATE,
        "RECEIPT" to TOKEN_DATE,
        "UMOWA" to TOKEN_DATE,
        "CONTRACT" to TOKEN_DATE,
        "PISMO" to TOKEN_DATE,
        "LETTER" to TOKEN_DATE,
        "DECYZJA" to TOKEN_DATE,
        "BESCHEID" to TOKEN_DATE,
        "RECHNUNG" to TOKEN_DATE,
        "KONTOAUSZUG" to TOKEN_MONTH_YEAR,
        "BANK STATEMENT" to TOKEN_MONTH_YEAR,
        "STATEMENT" to TOKEN_MONTH_YEAR
    )
    private val displayAcronyms = setOf("ZTM", "AOK", "DHL", "IKEA")

    private val dateRegex = Regex("\\b\\d{4}[-/.]\\d{1,2}[-/.]\\d{1,2}\\b|\\b\\d{1,2}[-/.]\\d{1,2}[-/.]\\d{2,4}\\b")
    private val monthYearRegex = Regex("\\b\\d{4}[-/.]\\d{1,2}\\b|\\b\\d{1,2}[-/.]\\d{4}\\b")
    private val referenceLikeNumberRegex = Regex("\\b[A-Z]{0,6}\\d{3,}[A-Z0-9/-]*\\b")

    fun targetKeyForTitle(title: String?): String {
        val normalized = normalizeTitleForPattern(title)
        val token = normalized
            ?.takeUnless { hasCompletenessSignal(title.orEmpty()) }
            ?.takeIf { it.split(" ").size <= 2 }
            ?.let(genericTitleTokens::get)

        return if (normalized != null && token != null) {
            "$VERSION_PREFIX|$normalized|$token"
        } else {
            CorrectionMemoryKeyNormalizer.normalizeTitlePattern(title)
        }
    }

    fun suggestedTitleForTargetKey(
        targetKey: String,
        analysisDate: String?,
        createdAtMillis: Long?
    ): String {
        val parts = targetKey.split("|")
        if (parts.size != 3 || parts[0] != VERSION_PREFIX) {
            return targetKey.toDisplayTitle()
        }

        val base = parts[1].toDisplayTitle()
        val date = bestTitleDate(parts[2], analysisDate, createdAtMillis) ?: return base
        return "$base $date"
    }

    fun userVisibleTitleForTargetKey(targetKey: String): String {
        val parts = targetKey.split("|")
        return if (parts.size == 3 && parts[0] == VERSION_PREFIX) {
            parts[1].toDisplayTitle()
        } else {
            targetKey.toDisplayTitle()
        }
    }

    fun isVersionedPatternKey(targetKey: String): Boolean =
        targetKey.startsWith("$VERSION_PREFIX|")

    private fun bestTitleDate(token: String, analysisDate: String?, createdAtMillis: Long?): String? {
        val safeAnalysisDate = analysisDate?.trim()?.takeIf { it.isNotBlank() }
        return when {
            token == TOKEN_MONTH_YEAR && safeAnalysisDate?.matches(Regex("\\d{4}-\\d{2}-\\d{2}")) == true ->
                safeAnalysisDate.take(7)
            token == TOKEN_MONTH_YEAR && safeAnalysisDate?.matches(Regex("\\d{4}-\\d{2}")) == true ->
                safeAnalysisDate
            token == TOKEN_DATE && safeAnalysisDate?.matches(Regex("\\d{4}-\\d{2}-\\d{2}")) == true ->
                safeAnalysisDate
            token == TOKEN_DATE && safeAnalysisDate?.matches(Regex("\\d{4}-\\d{2}")) == true ->
                safeAnalysisDate
            token == TOKEN_MONTH_YEAR ->
                createdAtMillis?.let { SimpleDateFormat("yyyy-MM", Locale.US).format(Date(it)) }
            else ->
                createdAtMillis?.let { SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(it)) }
        }
    }

    private fun hasCompletenessSignal(title: String): Boolean {
        val normalized = normalizeTitleForPattern(title) ?: return false
        return dateRegex.containsMatchIn(title) ||
            monthYearRegex.containsMatchIn(title) ||
            referenceLikeNumberRegex.containsMatchIn(normalized)
    }

    private fun normalizeTitleForPattern(title: String?): String? {
        val normalized = title
            ?.trim()
            ?.uppercase(Locale.ROOT)
            ?.removeDiacritics()
            ?.replace(Regex("[^A-Z0-9 ]"), " ")
            ?.replace(Regex("\\s+"), " ")
            ?.trim()
            ?: return null
        return normalized.takeIf { it.isNotBlank() }
    }

    private fun String.toDisplayTitle(): String =
        lowercase(Locale.ROOT)
            .split(" ")
            .filter { it.isNotBlank() }
            .joinToString(" ") { token ->
                val uppercase = token.uppercase(Locale.ROOT)
                if (uppercase in displayAcronyms) {
                    uppercase
                } else {
                    token.replaceFirstChar { first -> first.titlecase(Locale.ROOT) }
                }
            }

    private fun String.removeDiacritics(): String {
        val normalized = Normalizer.normalize(this, Normalizer.Form.NFD)
        return normalized.replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "")
            .replace("\u0141", "L")
            .replace("\u0142", "l")
    }
}
