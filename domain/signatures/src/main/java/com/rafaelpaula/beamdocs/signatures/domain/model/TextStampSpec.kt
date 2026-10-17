package com.rafaelpaula.beamdocs.signatures.domain.model

/**
 * What a text stamp may say (Fill and Sign Lite contract). The only implementation of the rule:
 * the text dialog normalizes input through it, and the save use case refuses text it would not
 * have produced.
 */
object TextStampSpec {
    const val MAX_CODE_POINTS = 80

    /** The one check mark the MVP offers; it is drawn by the same text renderer as any text. */
    const val CHECK_MARK = "✓"

    /**
     * A single line: pasted CR/LF become spaces, only the ends are trimmed (inner spaces stay), and
     * the result is cut to [MAX_CODE_POINTS] code points without splitting a surrogate pair.
     */
    fun normalize(raw: String): String {
        val singleLine = raw.replace("\r\n", " ").replace('\r', ' ').replace('\n', ' ').trim()
        return capLength(singleLine).trimEnd()
    }

    /**
     * Cuts [raw] to [MAX_CODE_POINTS] code points without splitting a surrogate pair and without
     * trimming, so a text field can apply the limit while the user is still typing.
     */
    fun capLength(raw: String): String {
        if (raw.codePointCount(0, raw.length) <= MAX_CODE_POINTS) return raw
        return raw.substring(0, raw.offsetByCodePoints(0, MAX_CODE_POINTS))
    }

    /** True when [text] is non-empty and already in the form [normalize] produces. */
    fun isPlaceable(text: String): Boolean = text.isNotEmpty() && normalize(text) == text
}
