package com.rafaelpaula.beamdocs.documents.domain.model

import com.rafaelpaula.beamdocs.documents.domain.naming.SuggestedNameBasis
import com.rafaelpaula.beamdocs.core.artifact.DocumentPdfRef
import com.rafaelpaula.beamdocs.documents.domain.naming.PrivacySafetyBand
import com.rafaelpaula.beamdocs.documents.domain.ocr.OcrStatus

/**
 * Domain model for a scanned document.
 * Decoupled from the Room entity.
 */
data class DocumentItem(
    val id: Long,
    val fileName: String,
    private val fileUri: String = "",
    val thumbnailUri: String?,
    val createdAt: Long,
    val pageCount: Int,
    val fileSizeBytes: Long? = null,
    val thumbnailRef: String? = null,
    val extractedText: String? = null,
    val ocrStatus: OcrStatus = OcrStatus.NONE,
    val folderId: Long? = null,
    val category: String? = null,
    val suggestedName: String? = null,
    val requiresSignature: Boolean = false,
    val sourceType: String = SOURCE_TYPE_SCAN,
    val analysisType: String? = null,
    /** Who chose [analysisType] and [category]; a `USER` type travels in a `.bdbak` (BK2a). */
    val typeSource: DocumentTypeSource = DocumentTypeSource.AUTO,
    val analysisIssuer: String? = null,
    val analysisDate: String? = null,
    val analysisConfidence: Float? = null,
    val analysisSignalFingerprint: String? = null,
    val namingFinalPrivacyBand: PrivacySafetyBand? = null,
    /** The source [suggestedName] came from; null when unknown (older rows). */
    val suggestedNameBasis: SuggestedNameBasis? = null,
    val namingSuppressedFieldCount: Int = 0,
    val isFavorite: Boolean = false,
    val isPending: Boolean = false,
    val isFileAvailable: Boolean = true,
    val nameSource: DocumentNameSource = DocumentNameSource.USER,
    /**
     * How many times Fill and sign saved this document; 0 while its current PDF is the original.
     * The one fact Detail offers the original by. No edited or signed status derives from it.
     */
    val revision: Long = 0,
    /**
     * The file this document's PDF currently lives at, already resolved by the data layer
     * (slice 4C): a legacy column value passes through, a registry ref resolves through its
     * pending back-reference, and anything else resolves to `null`.
     *
     * Only the single-document reads populate it — [DocumentQueries.getDocument],
     * [DocumentQueries.getDocumentSnapshot] and [DocumentQueries.getDocumentFlow] — because
     * resolving a whole list would mean one lookup per row once the columns hold refs. It is `null`
     * on list items for that reason, and `null` on a single document whose artifact no longer has a
     * legacy locator; in the latter case [isFileAvailable] is `false` as well, so a consumer that
     * needs a path must treat `null` as "file unavailable" rather than fall back to [fileUri].
     */
    private val pdfPath: String? = null,
    /**
     * The artifact this document's PDF is, as opposed to the file it currently lives at.
     *
     * A consumer that only has to *identify* the PDF — pre-save header recognition, the A4 copy
     * writer — takes this and hands it back to a data-layer contract, so it never sees a path at
     * all. A consumer that genuinely renders the file itself still takes [pdfPath].
     *
     * Populated by the same single-document reads as [pdfPath], and for the same reason: resolving
     * a whole list would mean one lookup per row. It is `null` on list items, and `null` on a
     * document whose column holds nothing readable — never a fallback to [fileUri].
     */
    private val pdfRef: DocumentPdfRef? = null
) {
    /** Resolved current-view adapter value; source access requires DocumentPdfAccess and a purpose. */
    val currentPdfPath: String? get() = pdfPath
    val currentPdfArtifact: DocumentPdfRef? get() = pdfRef
}

const val SOURCE_TYPE_SCAN = "scan"
const val SOURCE_TYPE_IMPORT = "import"
const val SOURCE_TYPE_RESTORE = "restore"

/**
 * Every `sourceType` a `.bdbak` format v4 archive may carry (BK3): the values the app has ever
 * written. The archive reader refuses any other value, and the export writes [SOURCE_TYPE_RESTORE]
 * in its place. Adding a value here is a format change: it needs a format bump, because an older
 * v4 reader would refuse an archive that holds it.
 */
val BDBAK_V4_SOURCE_TYPES: Set<String> = setOf(SOURCE_TYPE_SCAN, SOURCE_TYPE_IMPORT, SOURCE_TYPE_RESTORE)
