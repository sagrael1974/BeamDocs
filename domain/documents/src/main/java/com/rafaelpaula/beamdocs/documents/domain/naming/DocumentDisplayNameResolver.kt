package com.rafaelpaula.beamdocs.documents.domain.naming

import com.rafaelpaula.beamdocs.documents.domain.intelligence.RecognitionThresholds
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentItem
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentNameSource
import com.rafaelpaula.beamdocs.documents.domain.model.OcrStatus
import java.util.Locale

/**
 * The one title a saved document goes by: the list shows it and a shared copy carries it.
 *
 * A `GENERATED` name may show a safe Smart suggestion; `USER` and `SMART_APPLIED` names are shown
 * as stored. Every title starts with a capital letter ([TitleFirstLetter]). This is presentation
 * only: nothing here renames the document or writes to Room.
 */
object DocumentDisplayNameResolver {

    /**
     * [displayName] is the stored file name as the list shows it (`DisplayNameFormatter` in
     * `:core:storage`, which this JVM module cannot reach); every other input comes from [document].
     */
    fun resolve(document: DocumentItem, displayName: String): String =
        resolve(
            displayName = displayName,
            suggestedName = document.suggestedName,
            nameSource = document.nameSource,
            ocrStatus = document.ocrStatus,
            analysisConfidence = document.analysisConfidence,
            namingFinalPrivacyBand = document.namingFinalPrivacyBand
        )

    fun resolve(
        displayName: String,
        suggestedName: String?,
        nameSource: DocumentNameSource,
        ocrStatus: OcrStatus,
        analysisConfidence: Float?,
        namingFinalPrivacyBand: PrivacySafetyBand?
    ): String {
        if (nameSource != DocumentNameSource.GENERATED) {
            return storedTitle(displayName, nameSource)
        }

        val safeSuggestedName = suggestedName?.trim().orEmpty()
        val canUseSuggestedName = ocrStatus == OcrStatus.DONE &&
            RecognitionThresholds.isDetected(analysisConfidence) &&
            namingFinalPrivacyBand == PrivacySafetyBand.HIGH &&
            safeSuggestedName.isNotEmpty() &&
            safeSuggestedName != displayName

        val resolvedTitle = if (canUseSuggestedName) safeSuggestedName else displayName
        return storedTitle(resolvedTitle, nameSource)
    }

    /**
     * The stored name with the title casing [resolve] applies, but never a Smart suggestion: Detail,
     * the viewer and the rename dialog show this, so their casing matches the list.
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
