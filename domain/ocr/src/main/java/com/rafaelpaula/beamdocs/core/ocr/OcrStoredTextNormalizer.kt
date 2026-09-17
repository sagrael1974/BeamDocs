package com.rafaelpaula.beamdocs.core.ocr

/**
 * Normalizes extracted text for the stored `extractedText` column without flattening it. Lines and
 * the blank line between paragraphs are what makes the recognized text readable, so they survive:
 * only line endings, trailing whitespace and runs of blank lines are normalized. Nothing is added,
 * reordered or rewritten, and spacing inside a line is left exactly as extracted.
 *
 * The result is the same shape the viewer's flat-text fallback and the line-aware readers - due
 * date detection above all - already expect: single `\n` between the lines of a paragraph, one
 * blank line between paragraphs, no leading or trailing blank line.
 */
object OcrStoredTextNormalizer {

    fun normalize(rawText: String): String {
        if (rawText.isEmpty()) return ""

        val normalized = StringBuilder()
        var pendingBlankLine = false

        rawText
            .replace("\r\n", "\n")
            .replace('\r', '\n')
            .splitToSequence('\n')
            .forEach { rawLine ->
                val line = rawLine.trimEnd()
                if (line.isEmpty()) {
                    if (normalized.isNotEmpty()) {
                        pendingBlankLine = true
                    }
                    return@forEach
                }
                if (normalized.isNotEmpty()) {
                    normalized.append('\n')
                    if (pendingBlankLine) {
                        normalized.append('\n')
                    }
                }
                pendingBlankLine = false
                normalized.append(line)
            }

        return normalized.toString()
    }
}
