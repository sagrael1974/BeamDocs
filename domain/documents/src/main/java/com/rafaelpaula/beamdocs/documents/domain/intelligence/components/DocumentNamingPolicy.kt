package com.rafaelpaula.beamdocs.documents.domain.intelligence.components

import com.rafaelpaula.beamdocs.documents.domain.naming.SuggestedNameBasis
import java.util.Locale

/** The chosen base of a suggested name and its rendered text. */
internal data class NameChoice(
    val basis: SuggestedNameBasis,
    val text: String
)

/**
 * Product rules for suggested document names (Supersedes 2026-09-26, OCR naming
 * quality).
 *
 * A proposal is exactly one of: a concrete, safe document title; a trusted,
 * safe issuer; a trusted generic type label; or no suggestion. The first
 * candidate that fits [MAX_SUGGESTED_NAME_LENGTH] code points wins. Nothing is
 * appended to it except, in Detailed mode, a validated document number. It
 * never carries a category label, an automatically added date, or a
 * placeholder such as `Scan`.
 *
 * Callers pass only candidates that already passed their own gates, so one
 * order serves every confidence level: more confidence can only add
 * candidates, never replace a better one.
 */
internal object DocumentNamingPolicy {

    const val MAX_SUGGESTED_NAME_LENGTH = 50

    /**
     * A concrete title is admitted only at or above this semantic confidence
     * (initial value from the plan, slice 4; tune it only on the tuning split).
     */
    const val MIN_TITLE_CONFIDENCE = 0.75f

    /**
     * An issuer is rendered only at or above this confidence of its own, so a
     * confident document type cannot carry an uncertain issuer (slice 4). An
     * unanchored name in the header clears it; a line further down does not.
     */
    const val MIN_ISSUER_CONFIDENCE = 0.65f
    const val SEGMENT_SEPARATOR = " · "

    fun choose(
        concreteTitle: String?,
        issuer: String?,
        genericTypeLabel: String?
    ): NameChoice? =
        concreteTitle?.let(::normalizeName)?.takeIf(::fits)
            ?.let { NameChoice(SuggestedNameBasis.CONCRETE_TITLE, it) }
            ?: issuer?.let(::longestFittingIssuer)
                ?.let { NameChoice(SuggestedNameBasis.ISSUER, it) }
            ?: genericTypeLabel?.let(::normalizeName)?.takeIf(::fits)
                ?.let { NameChoice(SuggestedNameBasis.GENERIC_TYPE, it) }

    /** Appends [suffix] to [base] when the result still fits; otherwise null. */
    fun appendIfFits(base: String, suffix: String): String? =
        "$base$SEGMENT_SEPARATOR$suffix".takeIf(::fits)

    /**
     * True when a shortened issuer must not end on [word]: a conjunction,
     * preposition or article (PL/DE/EN), or a bare symbol such as `&`. A full,
     * unshortened issuer keeps its own spelling.
     */
    fun isDanglingIssuerEnd(word: String): Boolean =
        word.endsWith(',') ||
            word.none(Char::isLetterOrDigit) ||
            word.lowercase(Locale.ROOT) in danglingIssuerWords

    /**
     * The longest whole-word prefix of [issuer] that fits and does not end on a
     * connector. Nothing is cut inside a word or a surrogate pair.
     */
    private fun longestFittingIssuer(issuer: String): String? {
        val words = normalizeName(issuer).split(' ').filter { it.isNotBlank() }
        return (words.size downTo 1)
            .asSequence()
            .filter { count -> count == words.size || !isDanglingIssuerEnd(words[count - 1]) }
            .map { count -> words.take(count).joinToString(" ") }
            .firstOrNull(::fits)
    }

    private fun fits(value: String): Boolean =
        value.isNotBlank() && value.codePointCount(0, value.length) <= MAX_SUGGESTED_NAME_LENGTH

    private fun normalizeName(value: String): String {
        return value
            .replace(Regex("\\s+"), " ")
            .replace(Regex("(?i)(\\p{L})(20\\d{2}[-/.]\\d{1,2}[-/.]\\d{1,2})"), "$1 $2")
            .replace(Regex("\\b(20\\d{2})[-/.](\\d{1,2})[-/.](\\d{1,2})\\b")) {
                "%s-%02d-%02d".format(
                    Locale.US,
                    it.groupValues[1],
                    it.groupValues[2].toInt(),
                    it.groupValues[3].toInt()
                )
            }
            .trim()
    }

    private val danglingIssuerWords = setOf(
        // Polish
        "i", "oraz", "a", "lub", "albo", "w", "we", "z", "ze", "o", "dla", "na", "do", "od", "przy", "pod",
        // German
        "und", "u.", "oder", "für", "fur", "von", "vom", "zu", "zum", "zur", "mit", "bei", "im", "in", "am",
        "an", "auf", "aus", "der", "die", "das", "des", "dem", "den",
        // English
        "and", "or", "of", "for", "the", "at", "by", "to", "on"
    )
}
