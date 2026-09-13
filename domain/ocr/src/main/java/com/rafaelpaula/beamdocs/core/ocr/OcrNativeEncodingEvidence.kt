package com.rafaelpaula.beamdocs.core.ocr

/**
 * Evidence that a page's text layer maps glyphs to the wrong characters (design plan §3, Slice 16d).
 *
 * A damaged word is a whitespace token that holds U+FFFD, or a non-ASCII symbol, number sign or
 * lone quote/bracket between two cased letters in a token of at least [MIN_WORD_LETTERS] letters -
 * the shape a wrong single-byte code page leaves (`M¸nchen`, `Gl‰ubiger`, `MÃ¼nchen`, `wÅ‚asny`).
 * One damaged word proves nothing, so a page is suspect only when damage repeats: at least
 * [MIN_DAMAGED_WORDS] words and at least one per [WORDS_PER_DAMAGED_WORD] words.
 *
 * Deliberately not evidence: ASCII punctuation (markers, URLs, `Lehrer:innen`), letters of any
 * script including combining marks and ligatures, uncased scripts (CJK, Arabic, Hebrew) and their
 * punctuation, apostrophe-like joiners, paired quotes inside one token, digits with symbols
 * (`x²`, `5 ‰`), short tokens (`H₂O`) and private-use characters. A wrong mapping from one letter
 * to another letter (`œ` for `ś`) is not detectable here and stays accepted.
 */
internal object OcrNativeEncodingEvidence {

    fun isSuspect(text: String): Boolean {
        val tokens = text.split(Whitespace)
        val words = tokens.count { token -> token.any(Char::isLetterOrDigit) }
        val damagedWords = tokens.count(::isDamaged)
        return damagedWords >= MIN_DAMAGED_WORDS && damagedWords * WORDS_PER_DAMAGED_WORD >= words
    }

    private fun isDamaged(token: String): Boolean {
        if (REPLACEMENT_CHARACTER in token) return true
        if (token.count(Char::isLetter) < MIN_WORD_LETTERS) return false
        val loneQuote = token.count { it.category in QuoteAndBracketCategories } == 1
        return (1 until token.length - 1).any { index ->
            val symbol = token[index]
            isForeignSymbol(symbol, loneQuote) &&
                token[index - 1].isCasedLetter() &&
                token[index + 1].isCasedLetter()
        }
    }

    private fun isForeignSymbol(char: Char, loneQuote: Boolean): Boolean = when {
        char.code < ASCII_LIMIT || char in IntraWordJoiners -> false
        char.category in QuoteAndBracketCategories -> loneQuote
        else -> char.category in SymbolCategories
    }

    private fun Char.isCasedLetter(): Boolean = isUpperCase() || isLowerCase()

    private val Whitespace = Regex("\\s+")

    private val SymbolCategories = setOf(
        CharCategory.MATH_SYMBOL,
        CharCategory.CURRENCY_SYMBOL,
        CharCategory.MODIFIER_SYMBOL,
        CharCategory.OTHER_SYMBOL,
        CharCategory.OTHER_NUMBER,
        CharCategory.OTHER_PUNCTUATION
    )

    private val QuoteAndBracketCategories = setOf(
        CharCategory.INITIAL_QUOTE_PUNCTUATION,
        CharCategory.FINAL_QUOTE_PUNCTUATION,
        CharCategory.START_PUNCTUATION,
        CharCategory.END_PUNCTUATION
    )

    /** Non-ASCII characters that legitimately join letters: apostrophes, primes, the acute typed as one, middle dots. */
    private val IntraWordJoiners = setOf('’', '‘', '‛', '′', '´', '·', '‧')

    private const val REPLACEMENT_CHARACTER = '�'
    private const val ASCII_LIMIT = 0x80
    private const val MIN_WORD_LETTERS = 4
    private const val MIN_DAMAGED_WORDS = 3
    private const val WORDS_PER_DAMAGED_WORD = 100
}
