package com.rafaelpaula.beamdocs.documents.ui.detail

import com.rafaelpaula.beamdocs.core.artifact.DocumentPdfRef
import com.rafaelpaula.beamdocs.documents.domain.ocr.PreSaveHeaderRecognitionResult
import com.rafaelpaula.beamdocs.documents.domain.ocr.PreSaveHeaderRecognizer
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentPdfAccess
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentPdfPurpose
import javax.inject.Inject

/**
 * Detail actions that require the document PDF resolved by the data layer.
 *
 * Header recognition takes the document's [DocumentPdfRef]; the recogniser owns the readable copy,
 * so no path crosses this boundary and no feature-side adapter stands between the two.
 *
 * Sharing the original hands the share sheet a path, as ordinary sharing does; the data layer
 * picks the file for [DocumentPdfPurpose.ORIGINAL_SHARE] at the moment of the share.
 */
class DocumentPdfCommands @Inject constructor(
    private val createA4Copy: CreateA4CopyUseCase,
    private val preSaveHeaderRecognizer: PreSaveHeaderRecognizer,
    private val pdfAccess: DocumentPdfAccess
) {
    suspend fun createA4Copy(documentId: Long): CreateA4CopyResult = createA4Copy(documentId)

    suspend fun originalSharePath(documentId: Long): String? =
        pdfAccess.pdfPath(documentId, DocumentPdfPurpose.ORIGINAL_SHARE)

    suspend fun recognizePreSaveHeader(
        pdfRef: DocumentPdfRef,
        createdAtMillis: Long
    ): PreSaveHeaderRecognitionResult = preSaveHeaderRecognizer.recognize(pdfRef, createdAtMillis)
}
