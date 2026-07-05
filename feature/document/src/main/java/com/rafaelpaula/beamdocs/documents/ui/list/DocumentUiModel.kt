package com.rafaelpaula.beamdocs.documents.ui.list

import com.rafaelpaula.beamdocs.documents.domain.model.DocumentItem
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentNameSource
import com.rafaelpaula.beamdocs.documents.domain.model.OcrStatus
import com.rafaelpaula.beamdocs.core.file.DisplayNameFormatter
import com.rafaelpaula.beamdocs.documents.domain.naming.PrivacySafetyBand
import com.rafaelpaula.beamdocs.documents.ui.mapper.CategoryLabelMapper
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * UI representation of a document.
 * All formatting is done here – Composables never touch raw data types.
 */
data class DocumentUiModel(
    val id: Long,
    val fileName: String,
    val displayName: String,      // fileName without .pdf – used in UI
    val listTitle: String = displayName,
    val createdAtMillis: Long = 0L,
    val formattedDate: String,
    val pageCount: Int,
    val thumbnailUri: String?,
    val fileUri: String,
    val formattedSize: String,
    val ocrStatus: OcrStatus,
    val extractedText: String?,
    val folderId: Long? = null,
    val folderName: String? = null,
    val category: String? = null,
    val categoryLabel: Int? = null, // String resource ID
    val suggestedName: String? = null,
    val nameSource: DocumentNameSource = DocumentNameSource.USER,
    val analysisConfidence: Float? = null,
    val namingFinalPrivacyBand: PrivacySafetyBand? = null,
    val requiresSignature: Boolean = false,
    val isSignedCopy: Boolean = false,
    val isFavorite: Boolean = false,
    val sourceType: String = "scan",
    val thumbnailRef: String? = null
)

private val dateFormatter = SimpleDateFormat("d. MMM yyyy", Locale.getDefault())

fun DocumentItem.toUiModel(): DocumentUiModel {
    val displayName = DisplayNameFormatter.fromPdfFileName(fileName)
    return DocumentUiModel(
        id = id,
        fileName = fileName,
        displayName = displayName,
        listTitle = DocumentListTitlePolicy.resolveTitle(
            displayName = displayName,
            suggestedName = suggestedName,
            nameSource = nameSource,
            ocrStatus = ocrStatus,
            analysisConfidence = analysisConfidence,
            namingFinalPrivacyBand = namingFinalPrivacyBand
        ),
        createdAtMillis = createdAt,
        formattedDate = dateFormatter.format(Date(createdAt)),
        pageCount = pageCount,
        thumbnailUri = thumbnailUri,
        thumbnailRef = thumbnailRef,
        fileUri = fileUri,
        formattedSize = "",
        ocrStatus = ocrStatus,
        extractedText = extractedText,
        folderId = folderId,
        category = category,
        categoryLabel = getCategoryLabel(category),
        suggestedName = suggestedName,
        nameSource = nameSource,
        analysisConfidence = analysisConfidence,
        namingFinalPrivacyBand = namingFinalPrivacyBand,
        requiresSignature = requiresSignature,
        isSignedCopy = signatureSourceDocumentId != null,
        isFavorite = isFavorite,
        sourceType = sourceType
    )
}

private fun getCategoryLabel(key: String?): Int? {
    return when (key) {
        "invoice" -> com.rafaelpaula.beamdocs.core.ui.R.string.category_invoice
        "contract" -> com.rafaelpaula.beamdocs.core.ui.R.string.category_contract
        "receipt" -> com.rafaelpaula.beamdocs.core.ui.R.string.category_receipt
        "tax" -> com.rafaelpaula.beamdocs.core.ui.R.string.category_tax
        "note" -> com.rafaelpaula.beamdocs.core.ui.R.string.category_note
        "medical" -> com.rafaelpaula.beamdocs.core.ui.R.string.category_medical
        "bank" -> com.rafaelpaula.beamdocs.core.ui.R.string.category_bank
        "other" -> com.rafaelpaula.beamdocs.core.ui.R.string.category_other
        else -> null
    }
}
