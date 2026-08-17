package com.rafaelpaula.beamdocs.documents.ui.detail

import com.rafaelpaula.beamdocs.documents.domain.ocr.PreSaveHeaderRecognitionResult
import javax.inject.Inject

/**
 * Detail actions that require the document PDF resolved by the data layer.
 *
 * The caller supplies [pdfPath] only after the dual-read adapter has resolved the stored document
 * artifact. This keeps the transitional column value out of feature code until slice 4E can make
 * [com.rafaelpaula.beamdocs.core.artifact.DocumentPdfRef] the direct storage input.
 */
class DocumentPdfCommands @Inject constructor(
    private val createA4Copy: CreateA4CopyUseCase,
    private val recognizeFinalHeader: FinalPreSaveHeaderRecognitionUseCase
) {
    suspend fun createA4Copy(documentId: Long): CreateA4CopyResult = createA4Copy(documentId)

    suspend fun recognizePreSaveHeader(
        pdfPath: String,
        createdAtMillis: Long
    ): PreSaveHeaderRecognitionResult = recognizeFinalHeader(pdfPath, createdAtMillis)
}
