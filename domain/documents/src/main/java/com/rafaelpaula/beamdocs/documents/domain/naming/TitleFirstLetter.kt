package com.rafaelpaula.beamdocs.documents.domain.naming

import java.util.Locale

/**
 * Every document title starts with a capital letter. The one implementation: saving a name and
 * showing one both call it.
 *
 * When the first word that contains letters has only lowercase letters, its first letter is
 * title-cased. A word with any other letter keeps its casing (`iPhone`, `eBay`), and the rest of
 * the title never changes.
 */
object TitleFirstLetter {

    fun apply(title: String, locale: Locale): String {
        var wordStart = 0
        while (wordStart < title.length) {
            val wordEnd = title.indexOfFirstFrom(wordStart) { it.isWhitespace() }
            val firstLetter = (wordStart until wordEnd).firstOrNull { title[it].isLetter() }
            if (firstLetter != null) {
                val onlyLowercase = (wordStart until wordEnd)
                    .all { !title[it].isLetter() || title[it].isLowerCase() }
                if (!onlyLowercase) return title
                return title.substring(0, firstLetter) +
                    title[firstLetter].titlecase(locale) +
                    title.substring(firstLetter + 1)
            }
            wordStart = wordEnd + 1
        }
        return title
    }

    private inline fun String.indexOfFirstFrom(start: Int, predicate: (Char) -> Boolean): Int =
        (start until length).firstOrNull { predicate(this[it]) } ?: length
}
