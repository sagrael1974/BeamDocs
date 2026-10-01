package com.rafaelpaula.beamdocs.documents.domain.naming

import com.rafaelpaula.beamdocs.documents.domain.model.DocumentItem
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentNameSource
import java.util.Locale

/**
 * The one title a saved document goes by: the list shows it and a shared copy carries it.
 *
 * It is always the stored name, whatever the `nameSource`: a Smart suggestion becomes the title only
 * once the user accepts it, which renames the document (Supersedes 2026-10-01, Project Memory).
 * Detail keeps offering an unaccepted suggestion. Every title starts with a capital letter
 * ([TitleFirstLetter]). This is presentation only: nothing here renames the document or writes to
 * Room.
 */
object DocumentDisplayNameResolver {

    /**
     * [displayName] is the stored file name as the list shows it (`DisplayNameFormatter` in
     * `:core:storage`, which this JVM module cannot reach); the casing rule comes from [document].
     */
    fun resolve(document: DocumentItem, displayName: String): String =
        storedTitle(displayName, document.nameSource)

    /**
     * The stored name with the casing its [nameSource] calls for: the list, Detail, the viewer and
     * the rename dialog all show this, so their casing matches.
     */
    fun storedTitle(displayName: String, nameSource: DocumentNameSource): String {
        val locale = Locale.getDefault()
        val trimmed = displayName.trim()
        val cased = if (nameSource == DocumentNameSource.GENERATED) {
            normalizeGeneratedTitleCasing(trimmed, locale)
        } else {
            trimmed
        }
        return TitleFirstLetter.apply(cased, locale)
    }

    private fun normalizeGeneratedTitleCasing(trimmed: String, locale: Locale): String {
        if (trimmed.isEmpty()) return trimmed

        val letters = trimmed.filter { it.isLetter() }
        if (letters.isEmpty()) return trimmed

        val shouldNormalize = letters.all { it.isUpperCase() } || letters.all { it.isLowerCase() }
        if (!shouldNormalize) return trimmed

        val lowerCased = trimmed.lowercase(locale)
        val firstLetterIndex = lowerCased.indexOfFirst { it.isLetter() }
        if (firstLetterIndex == -1) return lowerCased

        val firstLetter = lowerCased[firstLetterIndex].titlecase(locale)
        return buildString(lowerCased.length + firstLetter.length) {
            append(lowerCased.substring(0, firstLetterIndex))
            append(firstLetter)
            append(lowerCased.substring(firstLetterIndex + 1))
        }
    }
}
