package com.rafaelpaula.beamdocs.testutils.common.quality

import java.text.Normalizer
import java.util.Locale

/**
 * Comparison key from the plan: NFKC, `lowercase(Locale.ROOT)`, collapsed whitespace, trim.
 * Accents are kept; this is not full Unicode case folding.
 */
object QualityMatchKey {
    private val whitespace = Regex("\\s+")

    fun of(value: String): String =
        Normalizer.normalize(value, Normalizer.Form.NFKC)
            .lowercase(Locale.ROOT)
            .replace(whitespace, " ")
            .trim()

    fun same(left: String?, right: String?): Boolean =
        left != null && right != null && of(left) == of(right)

    fun contains(haystack: String, needle: String): Boolean =
        of(needle).isNotEmpty() && of(haystack).contains(of(needle))
}
