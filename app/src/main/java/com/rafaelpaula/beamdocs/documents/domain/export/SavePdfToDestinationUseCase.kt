package com.rafaelpaula.beamdocs.documents.domain.export

import com.rafaelpaula.beamdocs.core.file.ReadablePdfPurpose
import com.rafaelpaula.beamdocs.core.file.SecureDocumentStore
import com.rafaelpaula.beamdocs.core.privacy.OperationalUri
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentsRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import javax.inject.Inject

class SavePdfToDestinationUseCase @Inject constructor(
    private val documentsRepository: DocumentsRepository,
    private val documentStore: SecureDocumentStore,
    private val destinationWriter: PdfDestinationWriter
) {
    suspend operator fun invoke(
        documentId: Long,
        destination: OperationalUri
    ): SavePdfToDestinationResult = withContext(Dispatchers.IO) {
        val document = documentsRepository.getDocument(documentId)
            ?: return@withContext SavePdfToDestinationResult.DocumentMissing
        // The resolved path, never the stored column: after slice 4E the column holds a ref, and
        // handing that to the store would export nothing. No path means the same outcome the caller
        // already handles for a file it cannot read.
        val pdfPath = document.pdfPath
            ?: return@withContext SavePdfToDestinationResult.SourceUnavailable

        documentStore.withReadablePdfSuspending(pdfPath, ReadablePdfPurpose.EXPORT) { readablePdf ->
            if (!readablePdf.exists() || !readablePdf.isFile || !readablePdf.canRead()) {
                return@withReadablePdfSuspending SavePdfToDestinationResult.SourceUnavailable
            }
            destinationWriter.writePdf(destination, readablePdf)
        } ?: SavePdfToDestinationResult.SourceUnavailable
    }

    companion object {
        const val DEFAULT_EXPORT_FILE_NAME = "beamdocs-export.pdf"
        const val PDF_MIME_TYPE = "application/pdf"
    }
}

interface PdfDestinationWriter {
    fun writePdf(destination: OperationalUri, sourcePdf: File): SavePdfToDestinationResult
}

sealed interface SavePdfToDestinationResult {
    data object Success : SavePdfToDestinationResult
    data object DocumentMissing : SavePdfToDestinationResult
    data object SourceUnavailable : SavePdfToDestinationResult
    data object WriteFailed : SavePdfToDestinationResult
}
