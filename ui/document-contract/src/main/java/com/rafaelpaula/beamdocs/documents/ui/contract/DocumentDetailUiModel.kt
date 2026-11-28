package com.rafaelpaula.beamdocs.documents.ui.contract

import com.rafaelpaula.beamdocs.documents.domain.naming.StandaloneTitleSuggestion
import com.rafaelpaula.beamdocs.core.artifact.DocumentPdfRef
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentDate
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentItem
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentNameSource
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentReminder
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentReminderOption
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentReminderSource
import com.rafaelpaula.beamdocs.documents.domain.ocr.OcrStatus
import com.rafaelpaula.beamdocs.documents.domain.repository.CommittedPageLayout
import com.rafaelpaula.beamdocs.documents.domain.classifier.DocumentCategoryKeys
import com.rafaelpaula.beamdocs.documents.domain.intelligence.DocumentDueDateCandidate
import com.rafaelpaula.beamdocs.documents.domain.naming.DocumentDisplayNameResolver
import com.rafaelpaula.beamdocs.documents.domain.naming.PrivacySafetyBand
import com.rafaelpaula.beamdocs.documents.domain.naming.SourceNamingPolicy
import com.rafaelpaula.beamdocs.core.file.DisplayNameFormatter
import java.text.SimpleDateFormat
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException
import java.time.format.FormatStyle
import java.util.*

/**
 * UI representation of a document for the detail screen.
 * All formatting happens here – Composables receive ready-to-display strings.
 */
data class DocumentDetailUiModel(
    val id: Long,
    val fileName: String,
    val nameSource: DocumentNameSource = DocumentNameSource.USER,
    val displayName: String,      // fileName without .pdf, title-cased – for TopAppBar
    /** The name as stored, before the title casing of [displayName]. Saving compares against it. */
    val storedName: String = displayName,
    val fallbackDisplayName: String = displayName,
    val formattedDate: String,
    /**
     * The document's own date as the information sheet shows it, or `null` when OCR is not done or
     * the date is missing or invalid. It is never replaced by [formattedDate].
     */
    val formattedDocumentDate: String? = null,
    val pageCount: Int,
    val formattedFileSize: String? = null,
    val thumbnailUri: String?,
    val fileUri: String,
    /**
     * The resolved path of the document's PDF, or `null` when the artifact has no readable file.
     * Anything that opens or renders the file uses this, never [fileUri] — see
     * [DocumentItem.pdfPath].
     */
    val pdfPath: String? = null,
    /**
     * The document's artifact reference, or `null` when the document has no registered artifact.
     * Storage-facing work that must not name a file takes this instead of [pdfPath] — see
     * [DocumentItem.pdfRef].
     */
    val pdfRef: DocumentPdfRef? = null,
    val ocrStatus: OcrStatus,
    val extractedText: String?,
    val ocrLayoutJson: String? = null,
    /** The displayed page order of the revision shown, for the OCR coverage notice (page tools R3c). */
    val ocrPageLayout: CommittedPageLayout = CommittedPageLayout.Source,
    val folderId: Long? = null,
    val folderName: String? = null,
    val category: String? = null,
    val categoryLabel: Int? = null,
    val suggestedName: String? = null,
    /** [suggestedName] is a qualified title without a recognized type: manual review only (slice 4d). */
    val isStandaloneTitleSuggestion: Boolean = false,
    val learnedTitleProposal: String? = null,
    val canAutoPrefillLearnedTitle: Boolean = false,
    /** The remembered or preferred folder: the learning signal. An alias match is not one. */
    val preferredFolderId: Long? = null,
    /** The existing folder Smart suggests, shown under this name. */
    val preferredFolderName: String? = null,
    /** The ID of the folder [preferredFolderName] names, for every source including an alias. */
    val suggestedFolderId: Long? = null,
    /** Stable key for a high-confidence Smart proposal to create a new folder. */
    val proposedNewFolderCategoryKey: String? = null,
    val preferredFolderMemoryRuleId: String? = null,
    val requiresSignature: Boolean = false,
    val sourceType: String = "scan",
    val analysisType: String? = null,
    val analysisIssuer: String? = null,
    val analysisDate: String? = null,
    val analysisConfidence: Float? = null,
    val analysisSignalFingerprint: String? = null,
    val hasCorrectionMemoryForIssuer: Boolean = false,
    val ignoredSmartFingerprintKeys: Set<String> = emptySet(),
    val acceptedSmartFingerprintKeys: Set<String> = emptySet(),
    val namingFinalPrivacyBand: PrivacySafetyBand? = null,
    val namingSuppressedFieldCount: Int = 0,
    val isFavorite: Boolean = false,
    val dueDateCandidate: DocumentDueDateCandidate? = null,
    val reminder: DocumentDetailReminderUiModel? = null,
    val canCreateA4Copy: Boolean = false,
    val isPending: Boolean = false,
    /** A Fill and sign save left the original behind, so Detail can show it (revision > 0). */
    val hasOriginal: Boolean = false
) {
    /** False for an import: Smart proposes only its folder, never a name ([SourceNamingPolicy]). */
    val allowsNameSuggestion: Boolean
        get() = SourceNamingPolicy.allowsNameSuggestion(sourceType)
}

private val dateFormatter = SimpleDateFormat("dd MMM yyyy, HH:mm", Locale.getDefault())
private val fallbackNameFormatter = DateTimeFormatter.ISO_LOCAL_DATE
private val reminderDateFormatter = DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM)

fun DocumentItem.toDetailUiModel(
    today: LocalDate,
    preferredFolderName: String? = null,
    preferredFolderId: Long? = null,
    suggestedFolderId: Long? = null,
    preferredFolderMemoryRuleId: String? = null,
    proposedNewFolderCategoryKey: String? = null,
    learnedTitleProposal: String? = null,
    canAutoPrefillLearnedTitle: Boolean = false,
    folderName: String? = null,
    ocrLayoutJson: String? = null,
    ocrPageLayout: CommittedPageLayout = CommittedPageLayout.Source,
    dueDateCandidate: DocumentDueDateCandidate? = null,
    reminder: DocumentReminder? = null,
    canCreateA4Copy: Boolean = false,
    hasCorrectionMemoryForIssuer: Boolean = false,
    ignoredSmartFingerprintKeys: Set<String> = emptySet(),
    acceptedSmartFingerprintKeys: Set<String> = emptySet()
): DocumentDetailUiModel {
    val smartReady = ocrStatus == OcrStatus.DONE
    val safeCategory = category.takeIf { smartReady }
    val fallbackDisplayName = scanFallbackDisplayName(createdAt)
    val storedName = DisplayNameFormatter.fromPdfFileName(fileName).ifBlank { fallbackDisplayName }
    return DocumentDetailUiModel(
        id = id,
        fileName = fileName,
        nameSource = nameSource,
        displayName = DocumentDisplayNameResolver.storedTitle(storedName, nameSource),
        storedName = storedName,
        fallbackDisplayName = fallbackDisplayName,
        formattedDate = dateFormatter.format(Date(createdAt)),
        formattedDocumentDate = analysisDate.takeIf { smartReady }?.let(::formatDocumentDate),
        pageCount = pageCount,
        formattedFileSize = fileSizeBytes?.takeIf { it >= 0L }?.formatFileSize(),
        thumbnailUri = thumbnailUri,
        fileUri = "",
        pdfPath = currentPdfPath,
        pdfRef = currentPdfArtifact,
        ocrStatus = ocrStatus,
        extractedText = extractedText,
        ocrLayoutJson = ocrLayoutJson,
        ocrPageLayout = ocrPageLayout,
        folderId = folderId,
        folderName = folderName,
        category = safeCategory,
        categoryLabel = getCategoryLabel(safeCategory),
        suggestedName = suggestedName.takeIf { smartReady },
        isStandaloneTitleSuggestion = StandaloneTitleSuggestion.isStoredOn(this),
        learnedTitleProposal = learnedTitleProposal.takeIf { smartReady },
        canAutoPrefillLearnedTitle = canAutoPrefillLearnedTitle && smartReady,
        preferredFolderId = preferredFolderId.takeIf { smartReady },
        preferredFolderName = preferredFolderName.takeIf { smartReady },
        suggestedFolderId = suggestedFolderId.takeIf { smartReady },
        proposedNewFolderCategoryKey = proposedNewFolderCategoryKey.takeIf { smartReady },
        preferredFolderMemoryRuleId = preferredFolderMemoryRuleId.takeIf { smartReady },
        requiresSignature = requiresSignature,
        sourceType = sourceType,
        analysisType = analysisType.takeIf { smartReady },
        analysisIssuer = analysisIssuer.takeIf { smartReady },
        analysisDate = analysisDate.takeIf { smartReady },
        analysisConfidence = analysisConfidence.takeIf { smartReady },
        analysisSignalFingerprint = analysisSignalFingerprint.takeIf { smartReady },
        hasCorrectionMemoryForIssuer = hasCorrectionMemoryForIssuer && smartReady,
        ignoredSmartFingerprintKeys = if (smartReady) ignoredSmartFingerprintKeys else emptySet(),
        acceptedSmartFingerprintKeys = if (smartReady) acceptedSmartFingerprintKeys else emptySet(),
        namingFinalPrivacyBand = namingFinalPrivacyBand.takeIf { smartReady },
        namingSuppressedFieldCount = namingSuppressedFieldCount.takeIf { smartReady } ?: 0,
        isFavorite = isFavorite,
        dueDateCandidate = dueDateCandidate.takeIf { smartReady },
        reminder = reminder?.toDetailReminderUiModel(today),
        canCreateA4Copy = canCreateA4Copy,
        isPending = isPending,
        hasOriginal = revision > 0
    )
}

/** The list's document-date predicate: an invalid ISO date is no date at all. */
private fun formatDocumentDate(analysisDate: String): String? =
    DocumentDate.parseEpochMillis(analysisDate)?.let { epochMillis ->
        DocumentDayFormat.format(
            day = Instant.ofEpochMilli(epochMillis).atZone(ZoneOffset.UTC).toLocalDate(),
            locale = Locale.getDefault()
        )
    }

private fun Long.formatFileSize(): String {
    val units = arrayOf("B", "KB", "MB", "GB")
    var value = this.toDouble()
    var unitIndex = 0
    while (value >= 1024.0 && unitIndex < units.lastIndex) {
        value /= 1024.0
        unitIndex += 1
    }
    return when (unitIndex) {
        0 -> "${this} ${units[unitIndex]}"
        else -> String.format(Locale.getDefault(), "%.1f %s", value, units[unitIndex])
    }
}

data class DocumentDetailReminderUiModel(
    val reminderId: String,
    val dueDateIso: String,
    val formattedDueDate: String,
    /** Stored local `HH:mm`, or null when the reminder uses the default 09:00. */
    val reminderTimeIso: String?,
    val reminderOption: DocumentReminderOption,
    val source: DocumentReminderSource,
    val createdAt: Long,
    val status: DocumentDetailReminderStatus
)

enum class DocumentDetailReminderStatus {
    Scheduled,
    Overdue
}

fun documentDetailReminderStatus(
    dueDateIso: String,
    today: LocalDate
): DocumentDetailReminderStatus? =
    try {
        if (LocalDate.parse(dueDateIso).isBefore(today)) {
            DocumentDetailReminderStatus.Overdue
        } else {
            DocumentDetailReminderStatus.Scheduled
        }
    } catch (_: DateTimeParseException) {
        null
    }

private fun DocumentReminder.toDetailReminderUiModel(today: LocalDate): DocumentDetailReminderUiModel? {
    val dueDate = try {
        LocalDate.parse(dueDate)
    } catch (_: DateTimeParseException) {
        return null
    }
    return DocumentDetailReminderUiModel(
        reminderId = reminderId,
        dueDateIso = this.dueDate,
        formattedDueDate = dueDate.format(reminderDateFormatter),
        reminderTimeIso = reminderTime,
        reminderOption = reminderOption,
        source = source,
        createdAt = createdAt,
        status = documentDetailReminderStatus(this.dueDate, today) ?: return null
    )
}

private fun scanFallbackDisplayName(createdAt: Long): String {
    val date = Instant.ofEpochMilli(createdAt)
        .atZone(ZoneId.systemDefault())
        .toLocalDate()
        .format(fallbackNameFormatter)
    return "Scan $date"
}

private fun getCategoryLabel(key: String?): Int? {
    return when (key) {
        DocumentCategoryKeys.INVOICE -> com.rafaelpaula.beamdocs.core.ui.R.string.category_invoice
        DocumentCategoryKeys.CONTRACT -> com.rafaelpaula.beamdocs.core.ui.R.string.category_contract
        DocumentCategoryKeys.RECEIPT -> com.rafaelpaula.beamdocs.core.ui.R.string.category_receipt
        DocumentCategoryKeys.TAX -> com.rafaelpaula.beamdocs.core.ui.R.string.category_tax
        DocumentCategoryKeys.NOTE -> com.rafaelpaula.beamdocs.core.ui.R.string.category_note
        DocumentCategoryKeys.MEDICAL -> com.rafaelpaula.beamdocs.core.ui.R.string.category_medical
        DocumentCategoryKeys.BANK -> com.rafaelpaula.beamdocs.core.ui.R.string.category_bank
        DocumentCategoryKeys.INSURANCE -> com.rafaelpaula.beamdocs.core.ui.R.string.category_insurance
        DocumentCategoryKeys.OFFICIAL_LETTER -> com.rafaelpaula.beamdocs.core.ui.R.string.category_official_letter
        DocumentCategoryKeys.CAR -> com.rafaelpaula.beamdocs.core.ui.R.string.category_car
        DocumentCategoryKeys.WORK -> com.rafaelpaula.beamdocs.core.ui.R.string.category_work
        DocumentCategoryKeys.OTHER -> com.rafaelpaula.beamdocs.core.ui.R.string.category_other
        else -> null
    }
}
