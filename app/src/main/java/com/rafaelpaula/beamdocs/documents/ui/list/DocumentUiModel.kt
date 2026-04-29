package com.rafaelpaula.beamdocs.documents.ui.list

import com.rafaelpaula.beamdocs.documents.domain.model.DocumentItem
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
    val formattedDate: String,
    val pageCount: Int,
    val thumbnailUri: String?
)

private val dateFormatter = SimpleDateFormat("dd MMM yyyy, HH:mm", Locale.getDefault())

fun DocumentItem.toUiModel(): DocumentUiModel = DocumentUiModel(
    id = id,
    fileName = fileName,
    displayName = fileName.removeSuffix(".pdf"),
    formattedDate = dateFormatter.format(Date(createdAt)),
    pageCount = pageCount,
    thumbnailUri = thumbnailUri
)
