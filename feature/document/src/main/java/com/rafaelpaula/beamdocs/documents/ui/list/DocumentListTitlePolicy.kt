package com.rafaelpaula.beamdocs.documents.ui.list

import com.rafaelpaula.beamdocs.documents.domain.intelligence.RecognitionThresholds
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentNameSource
import com.rafaelpaula.beamdocs.documents.domain.model.OcrStatus
import com.rafaelpaula.beamdocs.documents.domain.naming.PrivacySafetyBand
import java.util.Locale

object DocumentListTitlePolicy {
    fun resolveTitle(
        displayName: String,
        suggestedName: String?,
        nameSource: DocumentNameSource,
        ocrStatus: OcrStatus,
        analysisConfidence: Float?,
        namingFinalPrivacyBand: PrivacySafetyBand?
    ): String {
        if (nameSource != DocumentNameSource.GENERATED) {
            return displayName
        }

        val safeSuggestedName = suggestedName?.trim().orEmpty()
        val canUseSuggestedName = ocrStatus == OcrStatus.DONE &&
            RecognitionThresholds.isDetected(analysisConfidence) &&
            namingFinalPrivacyBand == PrivacySafetyBand.HIGH &&
            safeSuggestedName.isNotEmpty() &&
            safeSuggestedName != displayName

        val resolvedTitle = if (canUseSuggestedName) safeSuggestedName else displayName
        return normalizeGeneratedTitleCasing(resolvedTitle)
    }

    private fun normalizeGeneratedTitleCasing(title: String): String {
        val trimmed = title.trim()
        if (trimmed.isEmpty()) return trimmed

        val letters = trimmed.filter { it.isLetter() }
        if (letters.isEmpty()) return trimmed

        val locale = Locale.getDefault()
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
