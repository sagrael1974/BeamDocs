package com.rafaelpaula.beamdocs.documents.ui.list

import com.rafaelpaula.beamdocs.documents.domain.model.DocumentItem
import com.rafaelpaula.beamdocs.documents.domain.model.OcrStatus
import com.rafaelpaula.beamdocs.core.file.DisplayNameFormatter
import com.rafaelpaula.beamdocs.documents.ui.mapper.CategoryLabelMapper
import java.text.SimpleDateFormat
import java.util.*

/**
 * UI representation of a document.
 * All formatting is done here – Composables never touch raw data types.
 */
data class DocumentUiModel(
    val id: Long,
    val fileName: String,
    val displayName: String,      // fileName without .pdf – used in UI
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
    val requiresSignature: Boolean = false,
    val isSignedCopy: Boolean = false,
    val sourceType: String = "scan"
)

private val dateFormatter = SimpleDateFormat("d. MMM yyyy", Locale.getDefault())

fun DocumentItem.toUiModel(): DocumentUiModel = DocumentUiModel(
    id = id,
    fileName = fileName,
    displayName = DisplayNameFormatter.fromPdfFileName(fileName),
    createdAtMillis = createdAt,
    formattedDate = dateFormatter.format(Date(createdAt)),
    pageCount = pageCount,
    thumbnailUri = thumbnailUri,
    fileUri = fileUri,
    formattedSize = formatFileSize(fileUri),
    ocrStatus = ocrStatus,
    extractedText = extractedText,
    folderId = folderId,
    category = category,
    categoryLabel = getCategoryLabel(category),
    suggestedName = suggestedName,
    requiresSignature = requiresSignature,
    isSignedCopy = signatureSourceDocumentId != null,
    sourceType = sourceType
)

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

private fun formatFileSize(path: String): String {
    val file = java.io.File(path)
    if (!file.exists()) return "0 B"
    val bytes = file.length()
    return when {
        bytes >= 1024 * 1024 -> "%.1f MB".format(bytes / (1024f * 1024f))
        bytes >= 1024 -> "%.0f KB".format(bytes / 1024f)
        else -> "$bytes B"
    }
}
