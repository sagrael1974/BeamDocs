package com.rafaelpaula.beamdocs.documents.ui.list

import com.rafaelpaula.beamdocs.documents.domain.intelligence.RecognitionThresholds
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentNameSource
import com.rafaelpaula.beamdocs.documents.domain.model.OcrStatus
import com.rafaelpaula.beamdocs.documents.domain.naming.PrivacySafetyBand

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

        return if (canUseSuggestedName) safeSuggestedName else displayName
    }
}
