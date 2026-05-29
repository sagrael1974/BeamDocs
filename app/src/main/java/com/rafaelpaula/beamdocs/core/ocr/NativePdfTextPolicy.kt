package com.rafaelpaula.beamdocs.core.ocr

object NativePdfTextPolicy {
    private const val MIN_DOCUMENT_TEXT_CHARS = 80
    private const val MIN_DOCUMENT_WORDS = 8
    private const val MIN_PAGE_TEXT_CHARS = 24
    private const val MIN_PAGE_WORDS = 3

    fun isUsable(pageTexts: List<String>): Boolean {
        if (pageTexts.isEmpty()) return false
        if (pageTexts.any { !isPageUsable(it) }) return false

        val documentText = pageTexts.joinToString(" ")
        return documentText.count(Char::isLetterOrDigit) >= MIN_DOCUMENT_TEXT_CHARS &&
            wordCount(documentText) >= MIN_DOCUMENT_WORDS
    }

    private fun isPageUsable(text: String): Boolean =
        text.count(Char::isLetterOrDigit) >= MIN_PAGE_TEXT_CHARS &&
            wordCount(text) >= MIN_PAGE_WORDS

    private fun wordCount(text: String): Int =
        text.split(Regex("\\s+")).count { token -> token.any(Char::isLetterOrDigit) }
}
