package com.rafaelpaula.beamdocs.documents.ui.list

import com.rafaelpaula.beamdocs.documents.domain.model.DocumentItem
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentDate
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentNameSource
import com.rafaelpaula.beamdocs.documents.domain.ocr.OcrStatus
import com.rafaelpaula.beamdocs.core.file.DisplayNameFormatter
import com.rafaelpaula.beamdocs.documents.domain.naming.DocumentDisplayNameResolver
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
    /**
     * The document date as the start of its day in UTC, as [DocumentDate.parseEpochMillis] gives it;
     * null exactly when [formattedDocumentDate] is. Read it as a UTC day, never in a local zone.
     */
    val documentDateMillis: Long? = null,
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
    val isFavorite: Boolean = false,
    val sourceType: String = "scan",
    val thumbnailRef: String? = null,
    /** Changes when the readable copy behind [thumbnailUri] was resolved again. See ResolvedThumbnail. */
    val thumbnailGeneration: Int = 0
) {
    /**
     * Ids, flags and counts only: never the recognised text, a title or name, a folder, a category or
     * a path, so a log or an assertion message that prints a document leaks nothing (P5-AC5).
     */
    override fun toString(): String =
        "DocumentUiModel(id=$id, pageCount=$pageCount, ocrStatus=$ocrStatus, hasText=${extractedText != null}, " +
            "folderId=$folderId, isFavorite=$isFavorite, requiresSignature=$requiresSignature)"
}

/**
 * A `SimpleDateFormat` freezes the locale it was built with. A language change no longer
 * restarts the process - the activity handles the configuration change in place - so a formatter
 * held for the lifetime of the process has to notice that the default locale moved, or it keeps
 * printing month names in the language the user just left.
 */
private class LocaleAwareDateFormat(
    private val pattern: String,
    private val timeZone: TimeZone? = null
) {
    private var locale: Locale? = null
    private var delegate: SimpleDateFormat? = null

    /** Synchronized because `SimpleDateFormat` is not thread safe and this instance is shared. */
    @Synchronized
    fun format(date: Date): String {
        val current = Locale.getDefault()
        val formatter = delegate?.takeIf { locale == current } ?: SimpleDateFormat(pattern, current)
            .also { rebuilt ->
                timeZone?.let { rebuilt.timeZone = it }
                locale = current
                delegate = rebuilt
            }
        return formatter.format(date)
    }
}

private val dateFormatter = LocaleAwareDateFormat("d. MMM yyyy")
private val documentDateFormatter = LocaleAwareDateFormat(
    pattern = "d. MMM yyyy",
    timeZone = TimeZone.getTimeZone("UTC")
)

fun DocumentItem.toUiModel(): DocumentUiModel {
    val displayName = DisplayNameFormatter.fromPdfFileName(fileName)
    return DocumentUiModel(
        id = id,
        fileName = fileName,
        displayName = displayName,
        listTitle = DocumentDisplayNameResolver.resolve(this, displayName),
        createdAtMillis = createdAt,
        formattedDate = dateFormatter.format(Date(createdAt)),
        formattedDocumentDate = DocumentDate.parseEpochMillis(analysisDate)?.let {
            documentDateFormatter.format(Date(it))
        },
        documentDateMillis = DocumentDate.parseEpochMillis(analysisDate),
        pageCount = pageCount,
        thumbnailUri = thumbnailUri,
        thumbnailRef = thumbnailRef,
        fileUri = "",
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
        isFavorite = isFavorite,
        sourceType = sourceType
    )
}

private fun getCategoryLabel(key: String?): Int? {
    return CategoryLabelMapper.labelResForKey(key)
}
