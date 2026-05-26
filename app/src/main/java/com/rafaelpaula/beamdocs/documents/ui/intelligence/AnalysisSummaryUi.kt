package com.rafaelpaula.beamdocs.documents.ui.intelligence

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.rafaelpaula.beamdocs.R
import com.rafaelpaula.beamdocs.documents.domain.intelligence.DocumentType
import com.rafaelpaula.beamdocs.documents.domain.intelligence.RecognitionThresholds
import com.rafaelpaula.beamdocs.documents.ui.detail.DocumentDetailUiModel

data class AnalysisSummaryUiModel(
    val prefixRes: Int,
    val parts: List<String>
)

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
