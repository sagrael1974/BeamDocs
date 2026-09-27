package com.rafaelpaula.beamdocs.documents.ui.contract

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.documents.domain.intelligence.DocumentType
import com.rafaelpaula.beamdocs.documents.domain.intelligence.RecognitionThresholds
import com.rafaelpaula.beamdocs.documents.domain.model.OcrStatus
import com.rafaelpaula.beamdocs.documents.domain.naming.PrivacySafetyBand

data class AnalysisSummaryUiModel(
    val prefixRes: Int,
    val parts: List<String>
)

enum class SmartRecognitionUiStrength {
    HIGH,
    MEDIUM
}

sealed interface SmartRecognitionUiState {
    data class Suggestion(
        val typeLabel: String,
        val strength: SmartRecognitionUiStrength
    ) : SmartRecognitionUiState

    data object NoStrongSuggestion : SmartRecognitionUiState
}

data class SmartSuggestionGate(
    val showSmartSuggestion: Boolean,
    val canAutoPrefill: Boolean,
    val showFreeHint: Boolean
)

sealed interface SmartNamePrivacyUiState {
    data object KeptPrivate : SmartNamePrivacyUiState
}

object AnalysisSummaryUi {

    @Composable
    fun rememberSummary(document: DocumentDetailUiModel): AnalysisSummaryUiModel? {
        val type = document.analysisType?.let(::documentTypeForName)
        val typeLabel = type?.let { stringResource(getTypeLabelRes(it)) }
        return buildSummary(
            confidence = document.analysisConfidence,
            issuer = document.analysisIssuer,
            typeLabel = typeLabel,
            date = document.analysisDate,
        )
    }

    @Composable
    fun rememberRecognitionState(
        document: DocumentDetailUiModel,
        hasUserFacingSmartSuggestion: Boolean
    ): SmartRecognitionUiState? {
        val type = document.analysisType?.let(::documentTypeForName)
        val typeLabel = type?.let { stringResource(getTypeLabelRes(it)) }
        return buildRecognitionState(
            ocrStatus = document.ocrStatus,
            confidence = document.analysisConfidence,
            typeLabel = typeLabel,
            hasUserFacingSmartSuggestion = hasUserFacingSmartSuggestion
        )
    }

    fun buildSummary(
        confidence: Float?,
        issuer: String?,
        typeLabel: String?,
        date: String?
    ): AnalysisSummaryUiModel? {
        val safeConfidence = confidence ?: 0f
        if (!RecognitionThresholds.isVisible(safeConfidence)) return null

        val prefixRes = if (RecognitionThresholds.isDetected(safeConfidence)) {
            R.string.analysis_detected_prefix
        } else {
            R.string.analysis_possible_prefix
        }

        val parts = mutableListOf<String>()
        issuer?.takeIf { it.isNotBlank() }?.let { parts.add(it) }
        typeLabel?.takeIf { it.isNotBlank() }?.let { parts.add(it) }
        date?.takeIf { it.isNotBlank() }?.let { parts.add(it) }

        if (parts.isEmpty()) return null

        return AnalysisSummaryUiModel(prefixRes, parts)
    }

    fun buildRecognitionState(
        ocrStatus: OcrStatus,
        confidence: Float?,
        typeLabel: String?,
        hasUserFacingSmartSuggestion: Boolean
    ): SmartRecognitionUiState? {
        if (ocrStatus != OcrStatus.DONE) return null
        if (!hasUserFacingSmartSuggestion) {
            return SmartRecognitionUiState.NoStrongSuggestion
        }
        val label = typeLabel?.takeIf { it.isNotBlank() } ?: return SmartRecognitionUiState.NoStrongSuggestion
        val strength = if (RecognitionThresholds.isDetected(confidence)) {
            SmartRecognitionUiStrength.HIGH
        } else {
            SmartRecognitionUiStrength.MEDIUM
        }
        return SmartRecognitionUiState.Suggestion(
            typeLabel = label,
            strength = strength
        )
    }

    fun buildSuggestionGate(
        ocrStatus: OcrStatus,
        confidence: Float?,
        hasAnalysisSummary: Boolean,
        suggestedName: String?,
        currentName: String,
        hasCategoryLabel: Boolean,
        isStandaloneTitle: Boolean = false
    ): SmartSuggestionGate {
        val safeConfidence = confidence ?: 0f
        val ocrDone = ocrStatus == OcrStatus.DONE
        val visibleAnalysis = ocrDone &&
            hasAnalysisSummary &&
            RecognitionThresholds.isVisible(safeConfidence)
        val hasActionableName = suggestedName?.takeIf {
            it.isNotBlank() && it != currentName
        } != null

        // Slice 4d: a qualified title without a type is shown for review although there is no
        // type summary. It opens nothing else: auto-prefill and the free hint still need analysis.
        val standaloneName = ocrDone && isStandaloneTitle && hasActionableName
        return SmartSuggestionGate(
            showSmartSuggestion = (visibleAnalysis && (hasActionableName || hasCategoryLabel)) || standaloneName,
            canAutoPrefill = visibleAnalysis &&
                RecognitionThresholds.isDetected(safeConfidence) &&
                hasActionableName,
            showFreeHint = visibleAnalysis && hasCategoryLabel
        )
    }

    fun buildNamePrivacyState(
        document: DocumentDetailUiModel,
        suggestionGate: SmartSuggestionGate,
        learnedTitleProposal: String?
    ): SmartNamePrivacyUiState? =
        buildNamePrivacyState(
            ocrStatus = document.ocrStatus,
            finalPrivacyBand = document.namingFinalPrivacyBand,
            suppressedFieldCount = document.namingSuppressedFieldCount,
            hasAnalysisSummary = buildSummary(
                confidence = document.analysisConfidence,
                issuer = document.analysisIssuer,
                typeLabel = document.analysisType,
                date = document.analysisDate
            ) != null,
            hasVisibleSmartSuggestion = suggestionGate.showSmartSuggestion,
            hasLearnedTitleProposal = !learnedTitleProposal.isNullOrBlank()
        )

    fun buildNamePrivacyState(
        ocrStatus: OcrStatus,
        finalPrivacyBand: PrivacySafetyBand?,
        suppressedFieldCount: Int,
        hasAnalysisSummary: Boolean,
        hasVisibleSmartSuggestion: Boolean,
        hasLearnedTitleProposal: Boolean
    ): SmartNamePrivacyUiState? {
        if (ocrStatus != OcrStatus.DONE) return null
        if (!hasAnalysisSummary) return null
        if (hasVisibleSmartSuggestion || hasLearnedTitleProposal) return null
        if (finalPrivacyBand != PrivacySafetyBand.HIGH) return null
        if (suppressedFieldCount <= 0) return null
        return SmartNamePrivacyUiState.KeptPrivate
    }

    private fun getTypeLabelRes(type: DocumentType): Int {
        return when (type) {
            DocumentType.INVOICE -> R.string.analysis_type_invoice
            DocumentType.RECEIPT -> R.string.analysis_type_receipt
            DocumentType.CONTRACT -> R.string.analysis_type_contract
            DocumentType.INSURANCE -> R.string.analysis_type_insurance
            DocumentType.OFFICIAL_LETTER -> R.string.analysis_type_official_letter
            DocumentType.MEDICAL -> R.string.analysis_type_medical
            DocumentType.BANK -> R.string.analysis_type_bank
            DocumentType.TAX -> R.string.analysis_type_tax
            DocumentType.CAR -> R.string.analysis_type_car
            DocumentType.WORK -> R.string.analysis_type_work
            DocumentType.HOUSING_FEES -> R.string.analysis_type_housing_fees
            DocumentType.NOTE -> R.string.analysis_type_note
            DocumentType.OTHER -> R.string.analysis_type_other
        }
    }

    private fun documentTypeForName(typeName: String): DocumentType? =
        DocumentType.entries.find { it.name == typeName }
}
