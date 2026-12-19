package com.rafaelpaula.beamdocs.documents.ui.list

/**
 * The one owner of "where does the query match" (szukaj-b P5), on [DocumentSearchMatcher]'s
 * normalization. Pure Kotlin: no Compose, no Android types, no logging.
 */
object DocumentSearchMatchFinder {

    /**
     * The match of one found document, or `null` when nothing is shown: no query word in the title
     * and none missing from the title found in the text (a folder or category match only).
     * [tokens] are [DocumentSearchMatcher.queryTokens].
     */
    fun find(title: String, text: String?, tokens: List<String>): DocumentSearchMatch? {
        if (tokens.isEmpty()) return null
        val titleIndex = NormalizedTextIndex.of(title)
        val titleTokens = tokens.filter { titleIndex?.normalized?.contains(it) == true }
        val titleHighlights = titleIndex?.let { index -> mergedRanges(titleTokens.flatMap { index.occurrences(it) }) }
            .orEmpty()
        val missing = tokens.filterNot { DocumentSearchMatcher.normalize(title).contains(it) }
        val textLine = text?.let { textLineOf(it, missing) }
        if (titleHighlights.isEmpty() && textLine == null) return null
        return DocumentSearchMatch(titleHighlights = titleHighlights, textLine = textLine)
    }

    /**
     * The line for the query words missing from the title: at the earliest occurrence in [text] of
     * any of them, each of their occurrences inside the line highlighted. `null` when none is found.
     */
    internal fun textLineOf(text: String, missingTokens: List<String>): DocumentSearchTextLine? {
        if (missingTokens.isEmpty()) return null
        val index = NormalizedTextIndex.of(text) ?: return null
        val occurrences = mergedRanges(missingTokens.flatMap { index.occurrences(it) })
        val anchor = occurrences.firstOrNull() ?: return null
        val windowStart = windowStartBefore(text, anchor.start, index.trimmedStart)
        val windowEnd = windowEndAfter(text, maxOf(anchor.end, anchor.start + LineMaxChars), anchor.end, index.trimmedEnd)
        return collapsedLine(
            text = text,
            from = windowStart,
            to = windowEnd,
            ranges = occurrences.filter { it.start >= windowStart && it.end <= windowEnd },
            cutBefore = windowStart > index.trimmedStart,
            cutAfter = windowEnd < index.trimmedEnd
        )
    }

    /** At most [ContextBeforeChars] before the match, never inside a word. */
    private fun windowStartBefore(text: String, anchor: Int, trimmedStart: Int): Int {
        val earliest = maxOf(trimmedStart, anchor - ContextBeforeChars)
        if (earliest == trimmedStart) return trimmedStart
        var start = earliest
        while (start < anchor && !text[start - 1].isWhitespace()) start++
        while (start < anchor && text[start].isWhitespace()) start++
        return start
    }

    /** About [limit]: at a space shortly before it, else at the whole character at [limit]. */
    private fun windowEndAfter(text: String, limit: Int, matchEnd: Int, trimmedEnd: Int): Int {
        if (limit >= trimmedEnd) return trimmedEnd
        val floor = maxOf(matchEnd, limit - WordCutSlack)
        var end = limit
        while (end > floor && !text[end].isWhitespace()) end--
        if (!text[end].isWhitespace()) return NormalizedTextIndex.unitEnd(text, limit, trimmedEnd)
        while (end > matchEnd && text[end - 1].isWhitespace()) end--
        return end
    }

    private fun collapsedLine(
        text: String,
        from: Int,
        to: Int,
        ranges: List<DocumentSearchRange>,
        cutBefore: Boolean,
        cutAfter: Boolean
    ): DocumentSearchTextLine {
        val out = StringBuilder()
        if (cutBefore) out.append(DocumentSearchTextLine.Ellipsis)
        val position = IntArray(to - from + 1)
        for (i in from until to) {
            position[i - from] = out.length
            val c = text[i]
            if (c.isWhitespace()) {
                if (out.isNotEmpty() && out.last() != ' ') out.append(' ')
            } else {
                out.append(c)
            }
        }
        position[to - from] = out.length
        if (cutAfter) out.append(DocumentSearchTextLine.Ellipsis)
        val highlights = ranges.map { DocumentSearchRange(position[it.start - from], position[it.end - from]) }
        return DocumentSearchTextLine(text = out.toString(), highlights = highlights, matchStart = highlights.first().start)
    }

    /** Sorted, overlapping and touching ranges joined. */
    internal fun mergedRanges(ranges: List<DocumentSearchRange>): List<DocumentSearchRange> {
        val merged = mutableListOf<DocumentSearchRange>()
        for (range in ranges.sortedBy { it.start }) {
            val last = merged.lastOrNull()
            if (last != null && range.start <= last.end) {
                merged[merged.lastIndex] = DocumentSearchRange(last.start, maxOf(last.end, range.end))
            } else {
                merged += range
            }
        }
        return merged
    }

    /** Characters kept before the match before the card drops words. */
    internal const val ContextBeforeChars = 48

    /** The line's bound from the match start; a single card line never shows more. */
    internal const val LineMaxChars = 160

    /** How far back from the bound a space may end the line before a long word is cut instead. */
    private const val WordCutSlack = 40
}

/**
 * [DocumentSearchMatcher.normalize] of an original text, built character by character so each
 * normalized character knows the original characters it came from. [of] returns `null` when the
 * build does not equal the matcher's whole-text normalization, so a position is never guessed.
 */
internal class NormalizedTextIndex private constructor(
    val normalized: String,
    private val originalStart: IntArray,
    private val originalEnd: IntArray,
    val trimmedStart: Int,
    val trimmedEnd: Int
) {
    /** Every occurrence of [token], overlapping ones included, as ranges of the original text. */
    fun occurrences(token: String): List<DocumentSearchRange> = normalizedOffsets(token).map { offset ->
        DocumentSearchRange(originalStart[offset], originalEnd[offset + token.length - 1])
    }

    /** Every occurrence of [token] as offsets of [normalized]. */
    fun normalizedOffsets(token: String): List<Int> {
        if (token.isEmpty()) return emptyList()
        val offsets = mutableListOf<Int>()
        var offset = normalized.indexOf(token)
        while (offset >= 0) {
            offsets += offset
            offset = normalized.indexOf(token, offset + 1)
        }
        return offsets
    }

    override fun toString(): String = "[normalized-text-index length=${normalized.length}]"

    companion object {
        fun of(original: String): NormalizedTextIndex? {
            var start = 0
            var end = original.length
            // The same characters as `DocumentSearchMatcher.normalize`'s `trim()` (Char.isWhitespace).
            while (start < end && original[start].isWhitespace()) start++
            while (end > start && original[end - 1].isWhitespace()) end--
            val out = StringBuilder()
            val starts = ArrayList<Int>()
            val ends = ArrayList<Int>()
            var i = start
            while (i < end) {
                val unitEnd = unitEnd(original, i, end)
                val piece = foldedUnit(original, i, unitEnd, start, end)
                repeat(piece.length) {
                    starts += i
                    ends += unitEnd
                }
                out.append(piece)
                i = unitEnd
            }
            val normalized = out.toString()
            if (normalized != DocumentSearchMatcher.normalize(original)) return null
            return NormalizedTextIndex(normalized, starts.toIntArray(), ends.toIntArray(), start, end)
        }

        /** The end of the character at [index]: one code point and the combining marks after it. */
        fun unitEnd(text: String, index: Int, limit: Int): Int {
            var end = index + Character.charCount(text.codePointAt(index))
            while (end < limit && isCombining(text.codePointAt(end))) {
                end += Character.charCount(text.codePointAt(end))
            }
            return minOf(end, limit)
        }

        private fun isCombining(codePoint: Int): Boolean =
            when (Character.getType(codePoint).toByte()) {
                Character.NON_SPACING_MARK,
                Character.ENCLOSING_MARK,
                Character.COMBINING_SPACING_MARK -> true
                else -> false
            }

        private fun foldedUnit(text: String, from: Int, to: Int, trimmedStart: Int, trimmedEnd: Int): String {
            val c = text[from]
            if (to == from + 1 && c.code < 0x80) return c.lowercaseChar().toString()
            val lower = if (c == CapitalSigma && to == from + 1) {
                if (isFinalSigma(text, from, trimmedStart, trimmedEnd)) "ς" else "σ"
            } else {
                text.substring(from, to).lowercase()
            }
            return DocumentSearchMatcher.fold(lower)
        }

        /** Java's final-sigma condition, which the whole-text `lowercase()` applies. */
        private fun isFinalSigma(text: String, index: Int, trimmedStart: Int, trimmedEnd: Int): Boolean {
            var before = index
            var casedBefore = false
            while (before > trimmedStart) {
                val codePoint = text.codePointBefore(before)
                before -= Character.charCount(codePoint)
                if (!isCaseIgnorable(codePoint)) {
                    casedBefore = isCased(codePoint)
                    break
                }
            }
            if (!casedBefore) return false
            var after = index + 1
            while (after < trimmedEnd) {
                val codePoint = text.codePointAt(after)
                after += Character.charCount(codePoint)
                if (!isCaseIgnorable(codePoint)) return !isCased(codePoint)
            }
            return true
        }

        private fun isCased(codePoint: Int): Boolean =
            Character.isUpperCase(codePoint) || Character.isLowerCase(codePoint) || Character.isTitleCase(codePoint)

        private fun isCaseIgnorable(codePoint: Int): Boolean =
            when (Character.getType(codePoint).toByte()) {
                Character.NON_SPACING_MARK,
                Character.ENCLOSING_MARK,
                Character.FORMAT,
                Character.MODIFIER_LETTER,
                Character.MODIFIER_SYMBOL -> true
                else -> codePoint == '\''.code || codePoint == '.'.code || codePoint == ':'.code ||
                    codePoint == 0x2019
            }

        private const val CapitalSigma = 'Σ'
    }
}
