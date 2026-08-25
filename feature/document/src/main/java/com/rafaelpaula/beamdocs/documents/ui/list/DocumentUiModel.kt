package com.rafaelpaula.beamdocs.documents.ui.list

import com.rafaelpaula.beamdocs.documents.domain.model.DocumentItem
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentDate
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentNameSource
import com.rafaelpaula.beamdocs.documents.domain.model.OcrStatus
import com.rafaelpaula.beamdocs.core.file.DisplayNameFormatter
import com.rafaelpaula.beamdocs.documents.domain.naming.PrivacySafetyBand
import com.rafaelpaula.beamdocs.documents.ui.contract.CategoryLabelMapper
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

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
    val formattedDocumentDate: String? = null,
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
    val thumbnailRef: String? = null,
    /** Changes when the readable copy behind [thumbnailUri] was resolved again. See ResolvedThumbnail. */
    val thumbnailGeneration: Int = 0
)

private val dateFormatter = SimpleDateFormat("d. MMM yyyy", Locale.getDefault())
private val documentDateFormatter = SimpleDateFormat("d. MMM yyyy", Locale.getDefault()).apply {
    timeZone = TimeZone.getTimeZone("UTC")
}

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
        formattedDocumentDate = DocumentDate.parseEpochMillis(analysisDate)?.let {
            documentDateFormatter.format(Date(it))
        },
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
    return CategoryLabelMapper.labelResForKey(key)
}
