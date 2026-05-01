package com.rafaelpaula.beamdocs.documents.ui.detail

import com.rafaelpaula.beamdocs.documents.domain.model.DocumentItem
import com.rafaelpaula.beamdocs.documents.domain.model.OcrStatus
import java.text.SimpleDateFormat
import java.util.*

/**
 * UI representation of a document for the detail screen.
 * All formatting happens here – Composables receive ready-to-display strings.
 */
data class DocumentDetailUiModel(
    val id: Long,
    val fileName: String,
    val displayName: String,      // fileName without .pdf – for TopAppBar
    val formattedDate: String,
    val pageCount: Int,
    val thumbnailUri: String?,
    val fileUri: String,
    val ocrStatus: OcrStatus,
    val extractedText: String?
)

private val dateFormatter = SimpleDateFormat("dd MMM yyyy, HH:mm", Locale.getDefault())

fun DocumentItem.toDetailUiModel(): DocumentDetailUiModel = DocumentDetailUiModel(
    id = id,
    fileName = fileName,
    displayName = fileName.removeSuffix(".pdf"),
    formattedDate = dateFormatter.format(Date(createdAt)),
    pageCount = pageCount,
    thumbnailUri = thumbnailUri,
    fileUri = fileUri,
    ocrStatus = ocrStatus,
    extractedText = extractedText
)
